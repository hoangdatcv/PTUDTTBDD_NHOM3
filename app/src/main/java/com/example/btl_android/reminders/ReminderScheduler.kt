package com.example.btl_android.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.btl_android.appointment.AppointmentRepository
import com.example.btl_android.data.AppDatabase
import com.example.btl_android.history.MedicalHistoryRepository
import com.example.btl_android.medication.MedicationDose
import com.example.btl_android.medication.MedicationEntity
import com.example.btl_android.medication.MedicationReminderRepository
import com.example.btl_android.medication.MedicationReminderSettings
import com.example.btl_android.medication.MedicationRepository
import com.example.btl_android.profile.ProfileRepository
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object ReminderScheduler {
    internal const val ACTION_REMIND = "com.example.btl_android.ACTION_HEALTH_REMINDER"
    private const val EXPECTED = "expected"
    private const val EPOCH_DAY = "epoch_day"
    private const val APPOINTMENT_LEAD_MILLIS = 30 * 60 * 1000L
    private const val LATE_WINDOW_MILLIS = 30 * 60 * 1000L
    private val lock = Mutex()
    private val visitHistoryUri = Uri.parse("health-reminders://visit-history")

    fun needsNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED

    fun canScheduleExactly(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java)
            .canScheduleExactAlarms()

    suspend fun refresh(context: Context, takenDose: MedicationDose? = null) = withContext(Dispatchers.IO) {
        lock.withLock {
            val service = Service(context.applicationContext)
            takenDose?.let(service::dismissTakenDose)
            service.refresh()
        }
    }

    internal suspend fun deliver(context: Context, intent: Intent) = lock.withLock {
        Service(context.applicationContext).deliver(intent)
    }

    private class Service(private val context: Context) {
        private val alarms = context.getSystemService(AlarmManager::class.java)
        private val db = AppDatabase.getInstance(context)
        private val medications = MedicationRepository(db.medicationDao())
        private val appointments = AppointmentRepository(db.appointmentDao())
        private val profile = ProfileRepository(db.profileDao())
        private val history = MedicalHistoryRepository(db.medicalHistoryDao())
        private val preferences = MedicationReminderRepository(context)
        private val notifications = ReminderNotifications(context)

        private suspend fun enabled(): Boolean =
            profile.get().notificationsEnabled &&
                !needsNotificationPermission(context) &&
                NotificationManagerCompat.from(context).areNotificationsEnabled()

        fun dismissTakenDose(dose: MedicationDose) {
            for (phase in Phase.entries) {
                val slot = Slot(dose.medication.id, dose.minuteOfDay, phase)
                notifications.dismiss(slot.notificationKey(dose.date.toEpochDay()))
            }
        }

        suspend fun refresh() {
            val now = System.currentTimeMillis()
            updateVisitHistory(now)
            val zone = ZoneId.systemDefault()
            val enabled = enabled()
            val settings = preferences.settings.first()
            val deliveries = preferences.deliveries()

            medications.all().forEach { item ->
                item.times.forEach { time ->
                    Phase.entries.forEach { phase ->
                        val slot = Slot(item.medication.id, time.minuteOfDay, phase)
                        if (enabled && (phase == Phase.ADVANCE || settings.repeat)) {
                            scheduleMedication(item.medication, slot, settings, deliveries[slot.key], now, zone)
                        } else {
                            cancel(slot.uri)
                        }
                    }
                }
            }
            appointments.upcomingReminders(now).forEach { appointment ->
                val uri = appointmentUri(appointment.id)
                if (enabled && deliveries[appointmentKey(appointment.id)] != appointment.startsAt) {
                    schedule(uri, appointment.startsAt - APPOINTMENT_LEAD_MILLIS, now)
                } else {
                    cancel(uri)
                }
            }
        }

        private suspend fun updateVisitHistory(now: Long) {
            history.archiveDueAppointments(now)
            val next = history.nextUnarchivedAppointment()
            if (next == null) cancel(visitHistoryUri) else schedule(visitHistoryUri, next, now)
        }

        private suspend fun scheduleMedication(
            medication: MedicationEntity,
            slot: Slot,
            settings: MedicationReminderSettings,
            lastDeliveredDay: Long?,
            now: Long,
            zone: ZoneId
        ) {
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()
            var day = maxOf(medication.startEpochDay, today)
            if (lastDeliveredDay != null) day = maxOf(day, lastDeliveredDay + 1)

            while (medication.isActiveOn(day)) {
                val doseAt = doseAt(day, slot.minuteOfDay, zone)
                val expected = triggerAt(doseAt, slot.phase, settings)
                if (
                    isRelevant(now, doseAt, slot.phase, settings) &&
                    !medications.isTaken(slot.medicationId, slot.minuteOfDay, day)
                ) {
                    schedule(slot.uri, expected, now, day)
                    return
                }
                day++
            }
            cancel(slot.uri)
        }

        suspend fun deliver(intent: Intent) {
            val uri = intent.data ?: return
            val now = System.currentTimeMillis()
            val expected = intent.getLongExtra(EXPECTED, Long.MAX_VALUE)
            if (now < expected) return
            if (uri == visitHistoryUri) {
                updateVisitHistory(now)
                return
            }
            if (!enabled()) return
            val delivered = preferences.deliveries()
            val paths = uri.pathSegments
            val id = paths.firstOrNull()?.toLongOrNull() ?: return

            when (uri.host) {
                "medication" -> {
                    val minute = paths.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..1439 } ?: return
                    val phase = Phase.entries.firstOrNull { it.name == paths.getOrNull(2) } ?: return
                    val slot = Slot(id, minute, phase)
                    val day = intent.getLongExtra(EPOCH_DAY, Long.MIN_VALUE)
                    if (day == Long.MIN_VALUE) return
                    val medication = medications.find(id) ?: return
                    val settings = preferences.settings.first()
                    val zone = ZoneId.systemDefault()
                    val doseAt = doseAt(day, minute, zone)
                    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()

                    if (
                        medication.isActiveOn(day) && today <= (medication.endEpochDay ?: Long.MAX_VALUE) &&
                        (delivered[slot.key] ?: Long.MIN_VALUE) < day &&
                        (phase == Phase.ADVANCE || settings.repeat) &&
                        expected == triggerAt(doseAt, phase, settings) &&
                        isRelevant(now, doseAt, phase, settings) &&
                        !medications.isTaken(id, minute, day)
                    ) {
                        if (notifications.medication(
                                slot.notificationKey(day), medication, minute, settings, phase == Phase.REPEAT
                            )
                        ) {
                            preferences.recordDelivery(slot.key, day)
                            // Schedule the next day for this same slot after recording delivery.
                            scheduleMedication(medication, slot, settings, day, now, zone)
                        }
                    } else if (phase == Phase.ADVANCE || settings.repeat) {
                        scheduleMedication(medication, slot, settings, delivered[slot.key], now, zone)
                    }
                }
                "appointment" -> {
                    val appointment = appointments.upcomingReminders(now)
                        .firstOrNull { it.id == id } ?: return
                    val key = appointmentKey(id)
                    if (expected == appointment.startsAt - APPOINTMENT_LEAD_MILLIS &&
                        delivered[key] != appointment.startsAt
                    ) {
                        if (notifications.appointment(key, appointment)) {
                            preferences.recordDelivery(key, appointment.startsAt)
                        }
                    }
                }
            }
        }

        @SuppressLint("ScheduleExactAlarm")
        private fun schedule(uri: Uri, expected: Long, now: Long, day: Long? = null) {
            val intent = alarmIntent(uri)
                .putExtra(EXPECTED, expected)
            day?.let { intent.putExtra(EPOCH_DAY, it) }
            val pending = PendingIntent.getBroadcast(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val at = maxOf(expected, now + 500)
            if (canScheduleExactly(context)) {
                try {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                    return
                } catch (_: SecurityException) {
                    // Exact access may be revoked between the permission check and the call.
                }
            }
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }

        private fun cancel(uri: Uri) {
            val pending = PendingIntent.getBroadcast(
                context, 0, alarmIntent(uri), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            ) ?: return
            alarms.cancel(pending)
            pending.cancel()
        }

        private fun alarmIntent(uri: Uri) = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_REMIND)
            .setData(uri)
    }

    private fun doseAt(day: Long, minuteOfDay: Int, zone: ZoneId): Long =
        LocalDate.ofEpochDay(day)
            .atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    private fun triggerAt(doseAt: Long, phase: Phase, settings: MedicationReminderSettings): Long =
        if (phase == Phase.ADVANCE) doseAt - settings.leadMinutes * 60_000L else doseAt

    private fun isRelevant(now: Long, doseAt: Long, phase: Phase, settings: MedicationReminderSettings): Boolean {
        val deadline = if (phase == Phase.ADVANCE && settings.repeat) doseAt - 1
        else doseAt + LATE_WINDOW_MILLIS
        return now <= deadline
    }

    private enum class Phase { ADVANCE, REPEAT }

    private data class Slot(val medicationId: Long, val minuteOfDay: Int, val phase: Phase) {
        val key get() = "med_${medicationId}_${minuteOfDay}_${phase.name}"
        val uri get() = Uri.parse("health-reminders://medication/$medicationId/$minuteOfDay/${phase.name}")
        fun notificationKey(day: Long) = "$key/$day"
    }

    private fun appointmentUri(id: Long) = Uri.parse("health-reminders://appointment/$id")
    private fun appointmentKey(id: Long) = "appointment_$id"
}

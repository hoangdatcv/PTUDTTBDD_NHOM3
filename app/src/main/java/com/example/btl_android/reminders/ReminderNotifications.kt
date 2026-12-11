package com.example.btl_android.reminders

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.btl_android.MainActivity
import com.example.btl_android.R
import com.example.btl_android.appointment.AppointmentEntity
import com.example.btl_android.medication.MedicationEntity
import com.example.btl_android.medication.MedicationReminderSettings
import com.example.btl_android.medication.formatMedicationTime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal class ReminderNotifications(private val context: Context) {
    fun medication(
        key: String,
        medication: MedicationEntity,
        minuteOfDay: Int,
        settings: MedicationReminderSettings,
        repeated: Boolean,
    ): Boolean {
        val title = if (repeated) "Đến giờ uống thuốc" else "Nhắc uống thuốc"
        val body = "${formatMedicationTime(minuteOfDay)} · ${medication.name} · ${medication.dosage}"
        return post(key, "medication", "Uống thuốc", title, body, settings.sound, settings.vibration)
    }

    fun appointment(key: String, appointment: AppointmentEntity): Boolean {
        val starts = Instant.ofEpochMilli(appointment.startsAt)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy"))
        val body = "${appointment.specialty} · ${appointment.clinic}\n$starts"
        return post(key, "appointment", "Lịch khám", "Nhắc lịch khám", body, sound = true, vibrate = true)
    }

    fun dismiss(key: String) {
        NotificationManagerCompat.from(context).cancel(key, NOTIFICATION_ID)
    }

    @SuppressLint("MissingPermission")
    private fun post(
        key: String,
        channel: String,
        channelName: String,
        title: String,
        body: String,
        sound: Boolean,
        vibrate: Boolean,
    ): Boolean {
        if (ReminderScheduler.needsNotificationPermission(context)) return false
        val tone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM).takeIf { sound }
        val deliveryChannel = createChannel(channel, channelName, tone, vibrate)
        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, deliveryChannel)
            .setSmallIcon(R.drawable.ic_health_bell)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        if (sound) {
            notification.setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .addAction(R.drawable.ic_health_bell, context.getText(R.string.reminder_dismiss), dismissIntent(key))
        }
        if (Build.VERSION.SDK_INT >= 26 && sound) {
            notification.setTimeoutAfter(RING_TIMEOUT_MILLIS)
        }
        if (Build.VERSION.SDK_INT < 26) {
            notification.setSound(tone, AudioManager.STREAM_ALARM)
            if (vibrate) notification.setDefaults(NotificationCompat.DEFAULT_VIBRATE)
        }

        val built = notification.build()
        if (Build.VERSION.SDK_INT >= 26 && sound) {
            built.flags = built.flags or NotificationCompat.FLAG_INSISTENT
        }
        return try {
            NotificationManagerCompat.from(context).notify(key, NOTIFICATION_ID, built)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun dismissIntent(key: String): PendingIntent {
        val uri = Uri.Builder().scheme("health-reminders").authority("dismiss").appendPath(key).build()
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_DISMISS).setData(uri)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun createChannel(type: String, name: String, tone: Uri?, vibrate: Boolean): String {
        val id = if (tone == null) "${type}_sound_false_vibrate_$vibrate"
        else "${type}_alarm_vibrate_$vibrate"
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val soundLabel = if (tone == null) "im lặng" else "chuông báo thức"
            val vibrationLabel = if (vibrate) "rung" else "tắt rung"
            val importance = if (tone == null) NotificationManager.IMPORTANCE_DEFAULT
            else NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(id, "$name ($soundLabel, $vibrationLabel)", importance)
            channel.enableVibration(vibrate)
            val audio = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
            channel.setSound(tone, audio)
            manager.createNotificationChannel(channel)
        }
        return id
    }

    companion object {
        const val ACTION_DISMISS = "com.example.btl_android.DISMISS_HEALTH_REMINDER"
        private const val NOTIFICATION_ID = 0
        private const val RING_TIMEOUT_MILLIS = 60_000L
    }
}

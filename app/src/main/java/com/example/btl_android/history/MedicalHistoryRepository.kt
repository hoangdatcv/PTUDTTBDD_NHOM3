package com.example.btl_android.history

import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

class MedicalHistoryRepository(private val dao: MedicalHistoryDao) {
    val records = dao.observeAll()

    fun observeDetails(id: Long) = dao.observeDetails(id)

    suspend fun nextUnarchivedAppointment() = dao.nextUnarchivedAppointment()

    suspend fun saveDiagnosis(id: Long, diagnosis: String) = dao.updateDiagnosis(id, diagnosis.trim()) == 1

    suspend fun archiveDueAppointments(nowMillis: Long) {
        val zone = ZoneId.systemDefault()
        val due = dao.dueAppointments(nowMillis)
        if (due.isEmpty()) return
        dao.insertPastAppointments(due.map { appointment ->
            MedicalHistoryEntity(
                visitedOn = Instant.ofEpochMilli(appointment.startsAt).atZone(zone).toLocalDate().toEpochDay(),
                clinic = appointment.clinic,
                diagnosis = "",
                appointmentId = appointment.id,
                startsAt = appointment.startsAt,
                specialty = appointment.specialty,
                doctor = appointment.doctor,
                reason = appointment.reason,
                notes = appointment.notes,
                reminderEnabled = appointment.reminderEnabled,
            )
        })
    }

    suspend fun archiveAppointmentsAsTheyBecomeDue() {
        dao.observeNextUnarchivedAppointment().distinctUntilChanged().collectLatest { startsAt ->
            if (startsAt == null) return@collectLatest
            var now = System.currentTimeMillis()
            while (now < startsAt) {
                delay((startsAt - now).coerceAtMost(30_000L))
                now = System.currentTimeMillis()
            }
            archiveDueAppointments(now)
        }
    }
}

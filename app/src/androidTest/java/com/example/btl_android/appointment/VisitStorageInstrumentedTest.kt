package com.example.btl_android.appointment

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.btl_android.data.AppDatabase
import com.example.btl_android.history.MedicalHistoryEntity
import com.example.btl_android.history.MedicalHistoryRepository
import com.example.btl_android.medication.MedicationEntity
import com.example.btl_android.medication.MedicationRepository
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VisitStorageInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun savedVisitsSurviveReopenAndOnlyUpcomingEnabledRemindersAreReturned() = runBlocking {
        val name = "visit-test-${UUID.randomUUID()}.db"
        val now = 2_000_000_000_000L
        val appointment = AppointmentEntity(
            specialty = "Tim mạch",
            doctor = "Nguyễn An",
            clinic = "Phòng khám Minh An",
            startsAt = now,
            reason = "Tái khám",
            notes = "",
            reminderEnabled = true,
        )
        val record = MedicalHistoryEntity(
            visitedOn = 21_000,
            clinic = appointment.clinic,
            diagnosis = "Tăng huyết áp",
            tests = "Điện tâm đồ",
        )

        try {
            val (appointmentId, recordId) = withDatabase(name) {
                appointmentDao().insert(appointment.copy(startsAt = now - 1))
                appointmentDao().insert(appointment.copy(startsAt = now + 60_000, reminderEnabled = false))
                val futureId = appointmentDao().insert(appointment.copy(startsAt = now + 120_000))
                futureId to medicalHistoryDao().insert(record)
            }
            withDatabase(name) {
                assertEquals(3, appointmentDao().observeAll().first().size)
                assertEquals(
                    listOf(appointment.copy(id = appointmentId, startsAt = now + 120_000)),
                    appointmentDao().upcomingReminders(now),
                )
                assertEquals(listOf(record.copy(id = recordId)), medicalHistoryDao().observeAll().first())
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun appointmentAppearsInHistoryAtItsDueTimeAndStaysLinkedToFollowUp() = runBlocking {
        val name = "archive-test-${UUID.randomUUID()}.db"
        try {
            withDatabase(name) {
                val now = System.currentTimeMillis()
                val appointment = AppointmentEntity(
                    specialty = "Nội tổng quát",
                    doctor = "Bác sĩ Lê",
                    clinic = "Phòng khám Bình An",
                    startsAt = now + 1_000,
                    reason = "Khám định kỳ",
                    notes = "Mang giấy xét nghiệm cũ",
                    reminderEnabled = true,
                )
                val appointmentId = appointmentDao().insert(appointment)
                val repository = MedicalHistoryRepository(medicalHistoryDao())
                repository.archiveDueAppointments(appointment.startsAt - 1)
                assertTrue(repository.records.first().isEmpty())

                val observer = launch { repository.archiveAppointmentsAsTheyBecomeDue() }
                val visit = try {
                    withTimeout(8_000) { repository.records.first { it.isNotEmpty() }.single() }
                } finally {
                    observer.cancel()
                }

                listOf(
                    async { repository.archiveDueAppointments(appointment.startsAt) },
                    async { repository.archiveDueAppointments(appointment.startsAt + 1) },
                ).awaitAll()
                assertEquals(appointmentId, visit.appointmentId)
                assertEquals(appointment.startsAt, visit.startsAt)
                assertEquals(appointment.specialty, visit.specialty)
                assertEquals(appointment.doctor, visit.doctor)
                assertEquals(appointment.clinic, visit.clinic)
                assertEquals(appointment.reason, visit.reason)
                assertEquals(appointment.notes, visit.notes)
                assertEquals(appointment.reminderEnabled, visit.reminderEnabled)
                assertTrue(repository.saveDiagnosis(visit.id, "  Kết quả kiểm tra  "))

                val followUp = appointment.copy(startsAt = now + 86_400_000, sourceVisitId = visit.id)
                val followUpId = appointmentDao().insert(followUp)
                val medications = MedicationRepository(medicationDao())
                medications.add(
                    MedicationEntity(
                        name = "Thuốc thử",
                        dosage = "1 mg",
                        pillsPerDose = 1.0,
                        startEpochDay = visit.visitedOn,
                        note = "",
                        endEpochDay = visit.visitedOn,
                        sourceVisitId = visit.id,
                    ),
                    listOf(480),
                )

                repository.archiveDueAppointments(now + 2_000)
                assertEquals(1, repository.records.first().size)
                val detail = requireNotNull(repository.observeDetails(visit.id).first())
                assertEquals("Kết quả kiểm tra", detail.record.diagnosis)
                assertEquals("Thuốc thử", detail.medications.single().name)
                assertEquals(followUp.copy(id = followUpId), detail.followUps.single())
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private suspend fun <T> withDatabase(name: String, block: suspend AppDatabase.() -> T): T {
        val database = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        return try {
            database.block()
        } finally {
            database.close()
        }
    }
}

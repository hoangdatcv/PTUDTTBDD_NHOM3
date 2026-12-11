package com.example.btl_android.medication

import java.time.LocalDate
import kotlinx.coroutines.flow.combine

data class MedicationDose(
    val medication: MedicationEntity,
    val minuteOfDay: Int,
    val date: LocalDate,
    val taken: Boolean
)

class MedicationRepository(private val dao: MedicationDao) {
    suspend fun all() = dao.all()

    suspend fun find(id: Long) = dao.findMedication(id)

    suspend fun isTaken(id: Long, minute: Int, day: Long): Boolean =
        dao.isTaken(id, minute, day) == true

    fun observeDoses(date: LocalDate) = combine(
        dao.observeActive(date.toEpochDay()),
        dao.observeIntakes(date.toEpochDay())
    ) { medications, intakes ->
        val statuses = intakes.associateBy { it.medicationId to it.minuteOfDay }
        medications.flatMap { item ->
            item.times.map { time ->
                MedicationDose(
                    medication = item.medication,
                    minuteOfDay = time.minuteOfDay,
                    date = date,
                    taken = statuses[item.medication.id to time.minuteOfDay]?.taken == true
                )
            }
        }.sortedBy { it.minuteOfDay }
    }

    suspend fun add(medication: MedicationEntity, minutes: List<Int>) {
        dao.addMedication(medication, minutes)
    }

    suspend fun updateIntake(dose: MedicationDose, taken: Boolean) {
        dao.saveIntake(
            MedicationIntakeEntity(
                medicationId = dose.medication.id,
                minuteOfDay = dose.minuteOfDay,
                epochDay = dose.date.toEpochDay(),
                taken = taken
            )
        )
    }
}

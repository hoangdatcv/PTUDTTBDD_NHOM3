package com.example.btl_android.medication

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class MedicationWithTimes(
    @Embedded val medication: MedicationEntity,
    @Relation(parentColumn = "id", entityColumn = "medicationId")
    val times: List<MedicationTimeEntity>
)

@Dao
abstract class MedicationDao {
    @Transaction
    @Query(
        """
        SELECT * FROM medications
        WHERE startEpochDay <= :day AND (endEpochDay IS NULL OR endEpochDay >= :day)
        ORDER BY id
        """
    )
    abstract fun observeActive(day: Long): Flow<List<MedicationWithTimes>>

    @Transaction
    @Query("SELECT * FROM medications ORDER BY id")
    abstract suspend fun all(): List<MedicationWithTimes>

    @Query("SELECT * FROM medications WHERE id = :id")
    abstract suspend fun findMedication(id: Long): MedicationEntity?

    @Query("SELECT * FROM medication_intakes WHERE epochDay = :day")
    abstract fun observeIntakes(day: Long): Flow<List<MedicationIntakeEntity>>

    @Query("SELECT taken FROM medication_intakes WHERE medicationId = :id AND minuteOfDay = :minute AND epochDay = :day")
    abstract suspend fun isTaken(id: Long, minute: Int, day: Long): Boolean?

    @Insert
    abstract suspend fun insertMedication(medication: MedicationEntity): Long

    @Insert
    abstract suspend fun insertTimes(times: List<MedicationTimeEntity>)

    @Transaction
    open suspend fun addMedication(medication: MedicationEntity, minutes: List<Int>) {
        val id = insertMedication(medication)
        insertTimes(minutes.map { MedicationTimeEntity(id, it) })
    }

    @Upsert
    abstract suspend fun saveIntake(intake: MedicationIntakeEntity)
}

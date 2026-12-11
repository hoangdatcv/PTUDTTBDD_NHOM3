package com.example.btl_android.history

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.example.btl_android.appointment.AppointmentEntity
import com.example.btl_android.medication.MedicationEntity
import kotlinx.coroutines.flow.Flow

data class MedicalVisitDetails(
    @Embedded val record: MedicalHistoryEntity,
    @Relation(parentColumn = "id", entityColumn = "sourceVisitId")
    val medications: List<MedicationEntity>,
    @Relation(parentColumn = "id", entityColumn = "sourceVisitId")
    val followUps: List<AppointmentEntity>,
)

@Dao
interface MedicalHistoryDao {
    @Query("SELECT * FROM medical_history ORDER BY visitedOn DESC, startsAt DESC, id DESC")
    fun observeAll(): Flow<List<MedicalHistoryEntity>>

    @Transaction
    @Query("SELECT * FROM medical_history WHERE id = :id")
    fun observeDetails(id: Long): Flow<MedicalVisitDetails?>

    @Query(NEXT_UNARCHIVED_APPOINTMENT)
    fun observeNextUnarchivedAppointment(): Flow<Long?>

    @Query(NEXT_UNARCHIVED_APPOINTMENT)
    suspend fun nextUnarchivedAppointment(): Long?

    @Query(
        """
        SELECT a.* FROM appointments AS a
        WHERE a.startsAt <= :nowMillis
            AND NOT EXISTS (SELECT 1 FROM medical_history WHERE appointmentId = a.id)
        ORDER BY a.startsAt, a.id
        """
    )
    suspend fun dueAppointments(nowMillis: Long): List<AppointmentEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPastAppointments(records: List<MedicalHistoryEntity>)

    @Insert
    suspend fun insert(record: MedicalHistoryEntity): Long

    @Query("UPDATE medical_history SET diagnosis = :diagnosis WHERE id = :id")
    suspend fun updateDiagnosis(id: Long, diagnosis: String): Int
}

private const val NEXT_UNARCHIVED_APPOINTMENT = """
    SELECT MIN(a.startsAt) FROM appointments AS a
    WHERE NOT EXISTS (SELECT 1 FROM medical_history WHERE appointmentId = a.id)
"""

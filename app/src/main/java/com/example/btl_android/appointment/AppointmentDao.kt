package com.example.btl_android.appointment

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppointmentDao {
    @Query("SELECT * FROM appointments ORDER BY startsAt, id")
    fun observeAll(): Flow<List<AppointmentEntity>>

    @Insert
    suspend fun insert(appointment: AppointmentEntity): Long

    @Query(
        "SELECT * FROM appointments WHERE reminderEnabled = 1 AND startsAt > :afterMillis " +
            "ORDER BY startsAt, id"
    )
    suspend fun upcomingReminders(afterMillis: Long): List<AppointmentEntity>
}

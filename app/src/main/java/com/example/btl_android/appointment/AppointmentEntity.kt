package com.example.btl_android.appointment

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "appointments", indices = [Index("startsAt"), Index("sourceVisitId")])
data class AppointmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val specialty: String,
    val doctor: String,
    val clinic: String,
    val startsAt: Long,
    val reason: String,
    val notes: String,
    val reminderEnabled: Boolean,
    val sourceVisitId: Long? = null,
)

package com.example.btl_android.history

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "medical_history",
    indices = [Index("visitedOn"), Index(value = ["appointmentId"], unique = true)]
)
data class MedicalHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val visitedOn: Long,
    val clinic: String,
    val diagnosis: String,
    val prescription: String = "",
    val tests: String = "",
    val followUp: String = "",
    val appointmentId: Long? = null,
    val startsAt: Long? = null,
    val specialty: String? = null,
    val doctor: String? = null,
    val reason: String? = null,
    val notes: String? = null,
    val reminderEnabled: Boolean? = null,
)

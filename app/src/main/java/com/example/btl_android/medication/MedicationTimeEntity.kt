package com.example.btl_android.medication

import androidx.room.Entity
import androidx.room.ForeignKey

@Entity(
    tableName = "medication_times",
    primaryKeys = ["medicationId", "minuteOfDay"],
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class MedicationTimeEntity(
    val medicationId: Long,
    val minuteOfDay: Int
)

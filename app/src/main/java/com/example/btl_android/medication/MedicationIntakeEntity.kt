package com.example.btl_android.medication

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "medication_intakes",
    primaryKeys = ["medicationId", "minuteOfDay", "epochDay"],
    indices = [Index("epochDay")],
    foreignKeys = [
        ForeignKey(
            entity = MedicationTimeEntity::class,
            parentColumns = ["medicationId", "minuteOfDay"],
            childColumns = ["medicationId", "minuteOfDay"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class MedicationIntakeEntity(
    val medicationId: Long,
    val minuteOfDay: Int,
    val epochDay: Long,
    val taken: Boolean
)

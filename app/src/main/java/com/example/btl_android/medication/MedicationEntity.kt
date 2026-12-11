package com.example.btl_android.medication

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "medications", indices = [Index("sourceVisitId")])
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dosage: String,
    val pillsPerDose: Double,
    val startEpochDay: Long,
    val note: String,
    val endEpochDay: Long? = null,
    val sourceVisitId: Long? = null
) {
    internal fun isActiveOn(day: Long): Boolean =
        day >= startEpochDay && day <= (endEpochDay ?: Long.MAX_VALUE)
}

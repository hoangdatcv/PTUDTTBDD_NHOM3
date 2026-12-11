package com.example.btl_android.metrics

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "health_metrics", indices = [Index("measuredAt")])
data class HealthMetricEntity(
    val measuredAt: Long,
    val heartRate: Int?,
    val systolic: Int?,
    val diastolic: Int?,
    val glucose: Double?,
    val weight: Double?,
    val sleepHours: Double?,
    val notes: String,
    @PrimaryKey(autoGenerate = true) val id: Long = 0
)

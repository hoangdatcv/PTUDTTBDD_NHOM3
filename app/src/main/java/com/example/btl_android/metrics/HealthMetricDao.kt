package com.example.btl_android.metrics

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class LatestHealthMetrics(
    val heartRate: Int?,
    val systolic: Int?,
    val diastolic: Int?,
    val weight: Double?,
    val measuredAt: Long?
)

@Dao
interface HealthMetricDao {
    @Query(
        """
        SELECT
          (SELECT heartRate FROM health_metrics WHERE heartRate IS NOT NULL
            ORDER BY measuredAt DESC, id DESC LIMIT 1) AS heartRate,
          (SELECT systolic FROM health_metrics WHERE systolic IS NOT NULL
            ORDER BY measuredAt DESC, id DESC LIMIT 1) AS systolic,
          (SELECT diastolic FROM health_metrics WHERE systolic IS NOT NULL
            ORDER BY measuredAt DESC, id DESC LIMIT 1) AS diastolic,
          (SELECT weight FROM health_metrics WHERE weight IS NOT NULL
            ORDER BY measuredAt DESC, id DESC LIMIT 1) AS weight,
          (SELECT MAX(measuredAt) FROM health_metrics) AS measuredAt
        """
    )
    fun observeLatest(): Flow<LatestHealthMetrics>

    @Query("SELECT * FROM health_metrics ORDER BY measuredAt, id")
    fun observeHistory(): Flow<List<HealthMetricEntity>>

    @Insert
    suspend fun insert(metric: HealthMetricEntity)
}

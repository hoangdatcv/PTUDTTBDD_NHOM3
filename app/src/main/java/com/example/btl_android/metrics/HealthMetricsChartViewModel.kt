package com.example.btl_android.metrics

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.btl_android.R
import com.example.btl_android.data.AppDatabase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

internal enum class MetricSeries(@get:StringRes val label: Int, @get:StringRes val unit: Int) {
    HEART_RATE(R.string.metric_heart, R.string.metric_bpm),
    BLOOD_PRESSURE(R.string.metric_pressure, R.string.metric_mmhg),
    GLUCOSE(R.string.metric_glucose, R.string.metric_mgdl),
    WEIGHT(R.string.metric_weight, R.string.metric_kg),
    SLEEP(R.string.metric_sleep, R.string.metric_hours);

    fun points(readings: List<HealthMetricEntity>): List<MetricPoint> = readings.mapNotNull { reading ->
        val value = when (this) {
            HEART_RATE -> reading.heartRate?.toDouble()
            BLOOD_PRESSURE -> reading.systolic?.toDouble()
            GLUCOSE -> reading.glucose
            WEIGHT -> reading.weight
            SLEEP -> reading.sleepHours
        } ?: return@mapNotNull null
        val secondary = if (this == BLOOD_PRESSURE) reading.diastolic?.toDouble() else null
        MetricPoint(reading.id, reading.measuredAt, value, secondary, reading.notes)
    }
}

internal data class MetricPoint(
    val id: Long,
    val measuredAt: Long,
    val primary: Double,
    val secondary: Double?,
    val notes: String,
)

internal data class MetricsChart(
    val metric: MetricSeries,
    val points: List<MetricPoint> = emptyList(),
    val index: Int = -1,
)

class HealthMetricsChartViewModel(
    application: Application,
    private val state: SavedStateHandle,
) : AndroidViewModel(application) {
    private val repository = HealthMetricsRepository(AppDatabase.getInstance(application).healthMetricDao())
    private val activeMetric = state.getStateFlow(METRIC, MetricSeries.HEART_RATE.name)
    private val activePoint = state.getStateFlow<Long?>(POINT, null)
    private val points = combine(activeMetric, repository.readings) { name, readings ->
        val metric = MetricSeries.valueOf(name)
        metric to metric.points(readings)
    }
    internal val chart = combine(points, activePoint) { (metric, values), id ->
        val index = values.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: values.lastIndex
        MetricsChart(metric, values, index)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MetricsChart(MetricSeries.HEART_RATE))

    internal fun selectMetric(metric: MetricSeries) {
        state[METRIC] = metric.name
    }

    internal fun selectPoint(id: Long) {
        state[POINT] = id
    }

    private companion object {
        const val METRIC = "chartMetric"
        const val POINT = "chartPoint"
    }
}

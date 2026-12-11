package com.example.btl_android.metrics

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.btl_android.data.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class MetricField { HEART_RATE, BLOOD_PRESSURE, GLUCOSE, WEIGHT, SLEEP }

data class HealthMetricsDraft(
    val heartRate: String,
    val bloodPressure: String,
    val glucose: String,
    val weight: String,
    val sleep: String,
    val notes: String
)

data class MetricSaveState(
    val saving: Boolean = false,
    val saved: Boolean = false,
    val errors: Map<MetricField, String> = emptyMap(),
    val message: String? = null
)

class HealthMetricsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HealthMetricsRepository(AppDatabase.getInstance(application).healthMetricDao())
    val latest = repository.latest

    private val _saveState = MutableStateFlow(MetricSaveState())
    val saveState = _saveState.asStateFlow()

    fun save(draft: HealthMetricsDraft) {
        if (_saveState.value.saving || _saveState.value.saved) return
        val errors = mutableMapOf<MetricField, String>()
        val heartRate = draft.heartRate.trim().toIntOrNull()?.takeIf { it > 0 }
        if (draft.heartRate.isNotBlank() && heartRate == null) {
            errors[MetricField.HEART_RATE] = "Nhập số nguyên lớn hơn 0."
        }

        val pressure = draft.bloodPressure.trim().split('/')
        val systolic = pressure.getOrNull(0)?.trim()?.toIntOrNull()
        val diastolic = pressure.getOrNull(1)?.trim()?.toIntOrNull()
        if (draft.bloodPressure.isNotBlank() &&
            (pressure.size != 2 || systolic == null || diastolic == null || diastolic <= 0 || systolic <= diastolic)
        ) {
            errors[MetricField.BLOOD_PRESSURE] = "Nhập huyết áp theo dạng 120/80."
        }

        val glucose = positiveDecimal(draft.glucose)
        if (draft.glucose.isNotBlank() && glucose == null) {
            errors[MetricField.GLUCOSE] = "Nhập số lớn hơn 0."
        }
        val weight = positiveDecimal(draft.weight)
        if (draft.weight.isNotBlank() && weight == null) {
            errors[MetricField.WEIGHT] = "Nhập số lớn hơn 0."
        }
        val sleep = parseDecimal(draft.sleep)?.takeIf { it in 0.0..24.0 }
        if (draft.sleep.isNotBlank() && sleep == null) {
            errors[MetricField.SLEEP] = "Nhập số giờ từ 0 đến 24."
        }

        if (errors.isNotEmpty()) {
            _saveState.value = MetricSaveState(errors = errors)
            return
        }
        if (listOf(heartRate, systolic, glucose, weight, sleep).all { it == null }) {
            _saveState.value = MetricSaveState(message = "Hãy nhập ít nhất một chỉ số sức khỏe.")
            return
        }

        _saveState.value = MetricSaveState(saving = true)
        viewModelScope.launch {
            try {
                repository.save(
                    HealthMetricEntity(
                        measuredAt = System.currentTimeMillis(),
                        heartRate = heartRate,
                        systolic = systolic,
                        diastolic = diastolic,
                        glucose = glucose,
                        weight = weight,
                        sleepHours = sleep,
                        notes = draft.notes.trim()
                    )
                )
                _saveState.value = MetricSaveState(saved = true)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _saveState.value = MetricSaveState(message = "Chưa thể lưu chỉ số. Vui lòng thử lại.")
            }
        }
    }

    private fun parseDecimal(raw: String): Double? =
        raw.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    private fun positiveDecimal(raw: String): Double? = parseDecimal(raw)?.takeIf { it > 0 }
}

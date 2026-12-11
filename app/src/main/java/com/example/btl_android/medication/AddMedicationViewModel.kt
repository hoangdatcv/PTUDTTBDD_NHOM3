package com.example.btl_android.medication

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.btl_android.data.AppDatabase
import com.example.btl_android.history.SOURCE_VISIT_ARG
import com.example.btl_android.reminders.ReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal const val MEDICATION_START_DATE_RESULT = "medicationStartDate"

class AddMedicationViewModel(
    application: Application,
    private val state: SavedStateHandle
) : AndroidViewModel(application) {
    private val repository = MedicationRepository(AppDatabase.getInstance(application).medicationDao())
    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState = _saveState.asStateFlow()
    val minutes = state.getStateFlow("minutes", intArrayOf(-1))
    val startDay = state.getStateFlow("startDay", LocalDate.now().toEpochDay())
    val endDay = state.getStateFlow<Long?>("endDay", null)

    fun changeDoseCount(count: Int) {
        if (count !in 1..24 || count == minutes.value.size) return
        state["minutes"] = IntArray(count) { index -> minutes.value.getOrElse(index) { -1 } }
    }

    fun changeTime(index: Int, minute: Int) {
        state["minutes"] = minutes.value.copyOf().also { times -> times[index] = minute }
    }

    fun changeDate(date: LocalDate) {
        state["startDay"] = date.toEpochDay()
    }

    fun changeEndDate(date: LocalDate?) {
        state["endDay"] = date?.toEpochDay()
    }

    fun save(name: String, dosage: String, pillsText: String, note: String) {
        if (_saveState.value is SaveState.Saving || _saveState.value is SaveState.Saved) return
        val pills = pillsText.trim().replace(',', '.').toDoubleOrNull()
        val times = minutes.value.toList()
        val end = endDay.value
        when {
            name.isBlank() -> return invalid(Field.NAME, "Nhập tên thuốc.")
            dosage.isBlank() -> return invalid(Field.DOSAGE, "Nhập liều lượng.")
            pills == null || !pills.isFinite() || pills <= 0 ->
                return invalid(Field.PILLS, "Nhập số viên lớn hơn 0.")
            times.any { it !in 0..1439 } ->
                return invalid(Field.TIMES, "Chọn giờ cho đủ ${times.size} lần uống.")
            times.distinct().size != times.size ->
                return invalid(Field.TIMES, "Giờ uống phải khác nhau.")
            end != null && end < startDay.value ->
                return invalid(Field.END_DATE, "Ngày kết thúc phải từ ngày bắt đầu trở đi.")
        }

        val medication = MedicationEntity(
            name = name.trim(),
            dosage = dosage.trim(),
            pillsPerDose = pills,
            startEpochDay = startDay.value,
            note = note.trim(),
            endEpochDay = end,
            sourceVisitId = state.get<Long>(SOURCE_VISIT_ARG)
        )
        _saveState.value = SaveState.Saving
        viewModelScope.launch {
            try {
                repository.add(medication, times)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                invalid(null, "Không thể lưu thuốc. Vui lòng thử lại.")
                return@launch
            }
            try {
                ReminderScheduler.refresh(getApplication())
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("HealthReminders", "Không thể đặt nhắc thuốc", error)
            }
            _saveState.value = SaveState.Saved(medication.startEpochDay)
        }
    }

    private fun invalid(field: Field?, message: String) {
        _saveState.value = SaveState.Error(field, message)
    }

    enum class Field { NAME, DOSAGE, PILLS, TIMES, END_DATE }

    sealed interface SaveState {
        data object Idle : SaveState
        data object Saving : SaveState
        data class Saved(val startDay: Long) : SaveState
        class Error(val field: Field?, val message: String) : SaveState
    }
}

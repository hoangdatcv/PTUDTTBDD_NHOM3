package com.example.btl_android.medication

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.btl_android.data.AppDatabase
import com.example.btl_android.reminders.ReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

data class MedicationDay(
    val date: LocalDate,
    val doses: List<MedicationDose> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

class MedicationScheduleViewModel(
    application: Application,
    private val state: SavedStateHandle
) : AndroidViewModel(application) {
    private val repository = MedicationRepository(AppDatabase.getInstance(application).medicationDao())
    private val selectedDay = state.getStateFlow("selectedDay", LocalDate.now().toEpochDay())
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages = _messages.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val schedule = selectedDay.flatMapLatest { epochDay ->
        val date = LocalDate.ofEpochDay(epochDay)
        repository.observeDoses(date)
            .map { doses -> MedicationDay(date, doses) }
            .onStart { emit(MedicationDay(date, loading = true)) }
            .catch { emit(MedicationDay(date, error = "Không thể tải lịch uống thuốc.")) }
    }

    fun select(date: LocalDate) {
        state["selectedDay"] = date.toEpochDay()
    }

    fun moveWeek(amount: Long) {
        select(LocalDate.ofEpochDay(selectedDay.value).plusWeeks(amount))
    }

    fun setTaken(dose: MedicationDose, taken: Boolean) {
        viewModelScope.launch {
            try {
                repository.updateIntake(dose, taken)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _messages.emit("Không thể cập nhật trạng thái uống thuốc.")
                return@launch
            }
            try {
                ReminderScheduler.refresh(getApplication(), takenDose = dose.takeIf { taken })
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("HealthReminders", "Không thể cập nhật nhắc thuốc", error)
            }
        }
    }
}

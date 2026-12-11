package com.example.btl_android.appointment

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.btl_android.history.SOURCE_VISIT_ARG
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NewAppointmentViewModel(
    private val repository: AppointmentRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    val selectedDate = savedState.getStateFlow<Long?>(DATE, null)
    val selectedTime = savedState.getStateFlow<Int?>(TIME, null)
    var permissionRequested = false

    private val _saveState = MutableStateFlow<AppointmentSaveState>(AppointmentSaveState.Editing)
    val saveState = _saveState.asStateFlow()

    fun setDate(date: LocalDate) {
        savedState[DATE] = date.toEpochDay()
    }

    fun setTime(time: LocalTime) {
        savedState[TIME] = time.toSecondOfDay()
    }

    fun save(draft: AppointmentDraft) {
        if (_saveState.value == AppointmentSaveState.Saving || _saveState.value is AppointmentSaveState.Saved) {
            return
        }
        val specialty = draft.specialty.trim()
        val doctor = draft.doctor.trim()
        val clinic = draft.clinic.trim()
        val reason = draft.reason.trim()
        val date = selectedDate.value?.let(LocalDate::ofEpochDay)
        val time = selectedTime.value?.let { LocalTime.ofSecondOfDay(it.toLong()) }
        val error = when {
            specialty.isEmpty() -> "Vui lòng nhập chuyên khoa."
            doctor.isEmpty() -> "Vui lòng nhập tên bác sĩ."
            clinic.isEmpty() -> "Vui lòng nhập cơ sở khám."
            date == null -> "Vui lòng chọn ngày khám."
            time == null -> "Vui lòng chọn giờ khám."
            reason.isEmpty() -> "Vui lòng nhập lý do đi khám."
            else -> null
        }
        if (error != null) {
            _saveState.value = AppointmentSaveState.Error(error)
            return
        }
        val startsAt = requireNotNull(date).atTime(requireNotNull(time))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (startsAt <= System.currentTimeMillis()) {
            _saveState.value = AppointmentSaveState.Error("Ngày giờ khám phải ở trong tương lai.")
            return
        }

        _saveState.value = AppointmentSaveState.Saving
        viewModelScope.launch {
            try {
                repository.add(
                    AppointmentEntity(
                        specialty = specialty,
                        doctor = doctor,
                        clinic = clinic,
                        startsAt = startsAt,
                        reason = reason,
                        notes = draft.notes.trim(),
                        reminderEnabled = draft.reminderEnabled,
                        sourceVisitId = savedState.get<Long>(SOURCE_VISIT_ARG),
                    )
                )
                _saveState.value = AppointmentSaveState.Saved(date, draft.reminderEnabled)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _saveState.value = AppointmentSaveState.Error("Chưa lưu được lịch khám. Vui lòng thử lại.")
            }
        }
    }

    private companion object {
        const val DATE = "newAppointmentDate"
        const val TIME = "newAppointmentTime"
    }
}

data class AppointmentDraft(
    val specialty: String,
    val doctor: String,
    val clinic: String,
    val reason: String,
    val notes: String,
    val reminderEnabled: Boolean,
)

sealed interface AppointmentSaveState {
    data object Editing : AppointmentSaveState
    data object Saving : AppointmentSaveState
    data class Error(val message: String) : AppointmentSaveState
    data class Saved(val date: LocalDate, val reminderEnabled: Boolean) : AppointmentSaveState
}

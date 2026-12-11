package com.example.btl_android.medication

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.btl_android.reminders.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MedicationReminderViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MedicationReminderRepository(application)
    private val _settings = MutableStateFlow<MedicationReminderSettings?>(null)
    val settings = _settings.asStateFlow()
    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState = _saveState.asStateFlow()
    var permissionRequested = false

    init {
        viewModelScope.launch {
            try {
                _settings.value = repository.settings.first()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _saveState.value = SaveState.Error("Không thể tải cài đặt nhắc thuốc.")
            }
        }
    }

    fun update(transform: (MedicationReminderSettings) -> MedicationReminderSettings) {
        _settings.update { current -> current?.let(transform) }
    }

    fun save() {
        val draft = _settings.value ?: return
        if (_saveState.value is SaveState.Saving || _saveState.value is SaveState.Saved) return
        _saveState.value = SaveState.Saving
        viewModelScope.launch {
            try {
                repository.save(draft)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _saveState.value = SaveState.Error("Không thể lưu cài đặt. Vui lòng thử lại.")
                return@launch
            }
            refreshReminders()
            _saveState.value = SaveState.Saved
        }
    }

    suspend fun refreshReminders() {
        try {
            ReminderScheduler.refresh(getApplication())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w("HealthReminders", "Không thể cập nhật nhắc thuốc", error)
        }
    }

    sealed interface SaveState {
        data object Idle : SaveState
        data object Saving : SaveState
        data object Saved : SaveState
        data class Error(val message: String) : SaveState
    }
}

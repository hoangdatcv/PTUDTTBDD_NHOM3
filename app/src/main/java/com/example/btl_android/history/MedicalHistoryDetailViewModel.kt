package com.example.btl_android.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.btl_android.R
import com.example.btl_android.data.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class MedicalHistoryDetailViewModel(
    application: Application,
    private val state: SavedStateHandle,
) : AndroidViewModel(application) {
    private val repository = MedicalHistoryRepository(AppDatabase.getInstance(application).medicalHistoryDao())
    private val id = requireNotNull(state.get<Long>(VISIT_ID_ARG))
    val details = repository.observeDetails(id).catch { emit(null) }
    val diagnosisDraft = state.getStateFlow<String?>(DIAGNOSIS, null)
    private val _saving = MutableStateFlow(false)
    val saving = _saving.asStateFlow()
    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val messages = _messages.asSharedFlow()

    fun editDiagnosis(value: String) {
        state[DIAGNOSIS] = value
    }

    fun saveDiagnosis() {
        val diagnosis = diagnosisDraft.value?.trim().orEmpty()
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            try {
                if (repository.saveDiagnosis(id, diagnosis)) {
                    state[DIAGNOSIS] = diagnosis
                    _messages.emit(R.string.history_saved_diagnosis)
                } else {
                    _messages.emit(R.string.history_cannot_save)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _messages.emit(R.string.history_cannot_save)
            } finally {
                _saving.value = false
            }
        }
    }

    private companion object {
        const val DIAGNOSIS = "diagnosisDraft"
    }
}

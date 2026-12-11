package com.example.btl_android.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class MedicalHistoryViewModel(
    repository: MedicalHistoryRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    val query = savedState.getStateFlow(QUERY, "")

    val history = combine(repository.records, query) { records, query ->
        val search = query.trim().searchKey()
        val matchingRecords = if (search.isBlank()) records else records.filter { record ->
            search in record.diagnosis.searchKey() || search in record.clinic.searchKey()
        }
        MedicalHistoryState(query, matchingRecords)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        MedicalHistoryState(query.value, emptyList()),
    )

    fun search(query: String) {
        savedState[QUERY] = query
    }

    private fun String.searchKey(): String =
        Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(diacritics, "")
            .replace('đ', 'd')

    private companion object {
        const val QUERY = "medicalHistoryQuery"
        val diacritics = Regex("\\p{M}+")
    }
}

data class MedicalHistoryState(val query: String, val records: List<MedicalHistoryEntity>)

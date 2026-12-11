package com.example.btl_android.history

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.SoftwareKeyboardControllerCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.btl_android.MainActivity
import com.example.btl_android.R
import com.example.btl_android.data.AppDatabase
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

class MedicalHistoryFragment : Fragment(R.layout.fragment_medical_history) {
    private val model: MedicalHistoryViewModel by viewModels {
        viewModelFactory {
            initializer {
                val repository = MedicalHistoryRepository(AppDatabase.getInstance(requireContext()).medicalHistoryDao())
                MedicalHistoryViewModel(repository, createSavedStateHandle())
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val search = view.findViewById<TextInputEditText>(R.id.history_query)
        val empty = view.findViewById<TextView>(R.id.history_empty)
        val list = view.findViewById<LinearLayout>(R.id.history_list)
        search.setText(model.query.value)
        search.doAfterTextChanged { model.search(it?.toString().orEmpty()) }
        search.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_SEARCH) return@setOnEditorActionListener false
            SoftwareKeyboardControllerCompat(search).hide()
            true
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.history.collect { (query, records) ->
                    empty.isVisible = records.isEmpty()
                    empty.setText(if (query.isBlank()) R.string.history_empty else R.string.history_no_match)
                    list.removeAllViews()
                    records.forEach { record -> list.addView(recordView(list, record)) }
                }
            }
        }
    }

    private fun recordView(list: LinearLayout, record: MedicalHistoryEntity): View {
        val row = layoutInflater.inflate(R.layout.item_medical_history, list, false)
        val navigator = (requireActivity() as MainActivity).navigator
        val date = record.displayDate()
        row.findViewById<TextView>(R.id.history_date).text = date
        row.findViewById<TextView>(R.id.history_clinic).text =
            record.clinic.ifBlank { getString(R.string.history_clinic_missing) }
        row.findViewById<TextView>(R.id.history_diagnosis).text =
            record.diagnosis.takeIf(String::isNotBlank)?.let { getString(R.string.history_diagnosis_label, it) }
                ?: getString(R.string.history_diagnosis_missing)
        row.findViewById<View>(R.id.history_details).apply {
            setOnClickListener { navigator.openVisit(record.id) }
            ViewCompat.replaceAccessibilityAction(
                this, AccessibilityActionCompat.ACTION_CLICK, getString(R.string.history_open_detail, date)
            ) { host, _ -> host.performClick() }
        }
        row.findViewById<View>(R.id.history_prescription).setOnClickListener {
            navigator.scheduleVisitMedication(record.id)
        }
        row.findViewById<View>(R.id.history_tests).setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.history_tests)
                .setMessage(record.tests.ifBlank { getString(R.string.history_no_tests) })
                .setPositiveButton("Đóng", null)
                .show()
        }
        row.findViewById<View>(R.id.history_follow_up).setOnClickListener {
            navigator.scheduleFollowUp(record)
        }
        return row
    }
}

package com.example.btl_android.history

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.SoftwareKeyboardControllerCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.btl_android.MainActivity
import com.example.btl_android.R
import com.example.btl_android.medication.formatMedicationDate
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import java.time.LocalDate
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MedicalHistoryDetailFragment : Fragment(R.layout.fragment_medical_history_detail) {
    private val model: MedicalHistoryDetailViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val content = view.findViewById<View>(R.id.history_detail_content)
        val unavailable = view.findViewById<View>(R.id.history_detail_unavailable)
        val diagnosis = view.findViewById<TextInputEditText>(R.id.history_detail_diagnosis)
        val save = view.findViewById<View>(R.id.history_save_diagnosis)
        val scheduleMedication = view.findViewById<View>(R.id.history_add_medication)
        val scheduleFollowUp = view.findViewById<View>(R.id.history_add_follow_up)
        val navigator = (requireActivity() as MainActivity).navigator
        var renderingDiagnosis = false

        diagnosis.doAfterTextChanged {
            if (!renderingDiagnosis) model.editDiagnosis(it?.toString().orEmpty())
        }
        save.setOnClickListener {
            SoftwareKeyboardControllerCompat(diagnosis).hide()
            model.saveDiagnosis()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    model.details.collect { details ->
                        content.isVisible = details != null
                        unavailable.isVisible = details == null
                        if (details == null) return@collect
                        val visit = details.record
                        renderVisit(content, details)
                        if (model.diagnosisDraft.value == null) model.editDiagnosis(visit.diagnosis)
                        scheduleMedication.setOnClickListener { navigator.scheduleVisitMedication(visit.id) }
                        scheduleFollowUp.setOnClickListener { navigator.scheduleFollowUp(visit) }
                    }
                }
                launch {
                    combine(model.diagnosisDraft, model.saving) { draft, saving -> draft to saving }
                        .collect { (draft, saving) ->
                            if (draft != null && draft != diagnosis.text.toString()) {
                                renderingDiagnosis = true
                                diagnosis.setText(draft)
                                diagnosis.setSelection(draft.length)
                                renderingDiagnosis = false
                            }
                            diagnosis.isEnabled = !saving
                            save.isEnabled = draft != null && !saving
                        }
                }
                launch {
                    model.messages.collect { Snackbar.make(view, it, Snackbar.LENGTH_SHORT).show() }
                }
            }
        }
    }

    private fun renderVisit(view: View, details: MedicalVisitDetails) {
        val visit = details.record
        view.findViewById<TextView>(R.id.history_detail_date).text = visit.displayDate()
        view.findViewById<TextView>(R.id.history_detail_clinic).text =
            visit.clinic.ifBlank { getString(R.string.history_clinic_missing) }
        view.setOptionalText(R.id.history_detail_specialty, visit.specialty?.let { getString(R.string.history_specialty, it) })
        view.setOptionalText(R.id.history_detail_doctor, visit.doctor?.let { getString(R.string.history_doctor, it) })
        view.setOptionalText(R.id.history_detail_reason, visit.reason?.let { getString(R.string.history_reason, it) })
        view.setOptionalText(R.id.history_detail_notes, visit.notes?.let {
            getString(R.string.history_notes, it.ifBlank { getString(R.string.history_notes_empty) })
        })
        view.setOptionalText(R.id.history_detail_reminder, visit.reminderEnabled?.let {
            getString(if (it) R.string.history_reminder_on else R.string.history_reminder_off)
        })

        val medicationLines = details.medications.sortedBy { it.startEpochDay }.map { medication ->
            val start = formatMedicationDate(LocalDate.ofEpochDay(medication.startEpochDay))
            val end = medication.endEpochDay?.let { formatMedicationDate(LocalDate.ofEpochDay(it)) }
            val dates = if (end == null) start else "$start – $end"
            "${medication.name} · ${medication.dosage} · $dates"
        }
        val followUpLines = details.followUps.sortedBy { it.startsAt }.map {
            "${formatVisitTime(it.startsAt)} · ${it.clinic}"
        }
        view.setOptionalText(R.id.history_detail_medications,
            (listOf(visit.prescription) + medicationLines).filter(String::isNotBlank)
                .takeIf { it.isNotEmpty() }?.let { getString(R.string.history_medication_list, it.joinToString("\n")) })
        view.setOptionalText(R.id.history_detail_follow_ups,
            (listOf(visit.followUp) + followUpLines).filter(String::isNotBlank)
                .takeIf { it.isNotEmpty() }?.let { getString(R.string.history_follow_up_list, it.joinToString("\n")) })
    }

    private fun View.setOptionalText(id: Int, value: String?) {
        findViewById<TextView>(id).apply {
            isVisible = !value.isNullOrBlank()
            text = value
        }
    }
}

package com.example.btl_android.medication

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.btl_android.R
import com.google.android.material.button.MaterialButton
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.launch

class AddMedicationFragment : Fragment(R.layout.fragment_add_medication) {
    private val viewModel: AddMedicationViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val name = view.findViewById<EditText>(R.id.medication_name)
        val dosage = view.findViewById<EditText>(R.id.medication_dosage)
        val pills = view.findViewById<EditText>(R.id.medication_pills)
        val note = view.findViewById<EditText>(R.id.medication_note)
        val count = view.findViewById<Spinner>(R.id.medication_count)
        val times = view.findViewById<LinearLayout>(R.id.medication_time_fields)
        val start = view.findViewById<MaterialButton>(R.id.medication_start)
        val end = view.findViewById<MaterialButton>(R.id.medication_end)
        val error = view.findViewById<TextView>(R.id.medication_form_error)
        val save = view.findViewById<MaterialButton>(R.id.save_medication)
        val cancel = view.findViewById<MaterialButton>(R.id.cancel_medication)

        count.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            (1..24).map { "$it lần" }
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        count.setSelection(viewModel.minutes.value.size - 1)
        count.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, item: View?, position: Int, id: Long) {
                viewModel.changeDoseCount(position + 1)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        start.setOnClickListener {
            val date = LocalDate.ofEpochDay(viewModel.startDay.value)
            DatePickerDialog(requireContext(), { _, year, month, day ->
                viewModel.changeDate(LocalDate.of(year, month + 1, day))
            }, date.year, date.monthValue - 1, date.dayOfMonth).show()
        }

        end.setOnClickListener {
            val first = LocalDate.ofEpochDay(viewModel.startDay.value)
            val initial = viewModel.endDay.value?.let(LocalDate::ofEpochDay)?.coerceAtLeast(first) ?: first
            val picker = DatePickerDialog(requireContext(), { _, year, month, day ->
                viewModel.changeEndDate(LocalDate.of(year, month + 1, day))
            }, initial.year, initial.monthValue - 1, initial.dayOfMonth)
            picker.datePicker.minDate = first.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            picker.setButton(
                android.content.DialogInterface.BUTTON_NEUTRAL,
                getString(R.string.medication_no_end_date)
            ) { _, _ -> viewModel.changeEndDate(null) }
            picker.show()
        }

        save.setOnClickListener {
            viewModel.changeDoseCount(count.selectedItemPosition + 1)
            name.error = null
            dosage.error = null
            pills.error = null
            error.isVisible = false
            viewModel.save(name.text.toString(), dosage.text.toString(), pills.text.toString(), note.text.toString())
        }
        cancel.setOnClickListener { findNavController().popBackStack() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.minutes.collect { renderTimes(times, it) } }
                launch {
                    viewModel.startDay.collect { day ->
                        start.text = formatMedicationDate(LocalDate.ofEpochDay(day))
                    }
                }
                launch {
                    viewModel.endDay.collect { day ->
                        end.text = day?.let { formatMedicationDate(LocalDate.ofEpochDay(it)) }
                            ?: getString(R.string.medication_no_end_date)
                    }
                }
                launch {
                    viewModel.saveState.collect { state ->
                        val saving = state is AddMedicationViewModel.SaveState.Saving
                        save.isEnabled = !saving
                        cancel.isEnabled = !saving
                        when (state) {
                            is AddMedicationViewModel.SaveState.Saved -> {
                                val nav = findNavController()
                                val previous = nav.previousBackStackEntry
                                if (previous?.destination?.id == R.id.medication_schedule) {
                                    previous.savedStateHandle[MEDICATION_START_DATE_RESULT] = state.startDay
                                } else {
                                    Toast.makeText(requireContext(), R.string.medication_saved, Toast.LENGTH_SHORT).show()
                                }
                                nav.popBackStack()
                            }
                            is AddMedicationViewModel.SaveState.Error -> {
                                val field = when (state.field) {
                                    AddMedicationViewModel.Field.NAME -> name
                                    AddMedicationViewModel.Field.DOSAGE -> dosage
                                    AddMedicationViewModel.Field.PILLS -> pills
                                    else -> null
                                }
                                if (field == null) {
                                    error.text = state.message
                                    error.isVisible = true
                                    (view as ScrollView).smoothScrollTo(0, error.bottom)
                                } else {
                                    field.error = state.message
                                    field.requestFocus()
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun renderTimes(container: LinearLayout, times: IntArray) {
        val context = requireContext()
        container.removeAllViews()
        val blue = ContextCompat.getColor(context, R.color.health_blue)
        val border = ContextCompat.getColor(context, R.color.health_border)

        times.forEachIndexed { index, minute ->
            val label = if (times.size == 1) "Giờ uống" else "Giờ uống ${index + 1}"
            val row = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(10)
                }
            }
            row.addView(TextView(context).apply {
                text = label
                textSize = 14f
                setTextColor(ContextCompat.getColor(context, R.color.health_ink))
                setPaddingRelative(0, 0, dp(8), 0)
                val icon = ContextCompat.getDrawable(context, R.drawable.ic_health_clock)?.mutate()
                icon?.setTint(blue)
                setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
                compoundDrawablePadding = dp(8)
            }, LinearLayout.LayoutParams(0, -2, 0.43f))
            row.addView(MaterialButton(context).apply {
                text = if (minute < 0) "Chọn giờ" else formatMedicationTime(minute)
                contentDescription = "$label, $text"
                isAllCaps = false
                minHeight = dp(48)
                setTextColor(blue)
                backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.health_white))
                strokeColor = ColorStateList.valueOf(border)
                strokeWidth = dp(1)
                cornerRadius = dp(10)
                setIconResource(R.drawable.ic_health_clock)
                iconTint = ColorStateList.valueOf(blue)
                iconSize = dp(18)
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_END
                setOnClickListener { showTimePicker(index, minute) }
            }, LinearLayout.LayoutParams(0, -2, 0.57f))
            container.addView(row)
        }
    }

    private fun showTimePicker(index: Int, minute: Int) {
        val now = LocalTime.now()
        val hour = if (minute < 0) now.hour else minute / 60
        val minuteOfHour = if (minute < 0) now.minute else minute % 60
        TimePickerDialog(requireContext(), { _, selectedHour, selectedMinute ->
            viewModel.changeTime(index, selectedHour * 60 + selectedMinute)
        }, hour, minuteOfHour, true).show()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
}

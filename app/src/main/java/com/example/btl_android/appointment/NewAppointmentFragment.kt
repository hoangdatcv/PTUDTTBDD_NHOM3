package com.example.btl_android.appointment

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.findNavController
import com.example.btl_android.MainActivity
import com.example.btl_android.R
import com.example.btl_android.data.AppDatabase
import com.example.btl_android.history.CLINIC_ARG
import com.example.btl_android.history.DOCTOR_ARG
import com.example.btl_android.history.SOURCE_VISIT_ARG
import com.example.btl_android.history.SPECIALTY_ARG
import com.example.btl_android.reminders.ReminderPermission
import com.example.btl_android.reminders.ReminderScheduler
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class NewAppointmentFragment : Fragment(R.layout.fragment_new_appointment) {
    private val model: NewAppointmentViewModel by viewModels {
        viewModelFactory {
            initializer {
                val repository = AppointmentRepository(AppDatabase.getInstance(requireContext()).appointmentDao())
                NewAppointmentViewModel(repository, createSavedStateHandle())
            }
        }
    }

    private var finishing = false
    private val askNotifications = ReminderPermission(this) { granted ->
        val saved = model.saveState.value as? AppointmentSaveState.Saved ?: return@ReminderPermission
        if (!granted) {
            Toast.makeText(requireContext(), "Chưa cấp quyền thông báo nhắc lịch.", Toast.LENGTH_SHORT).show()
        }
        finishSaving(saved)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val saveButton = view.findViewById<MaterialButton>(R.id.new_appointment_save)
        val cancelButton = view.findViewById<MaterialButton>(R.id.new_appointment_cancel)
        val dateButton = view.findViewById<MaterialButton>(R.id.new_appointment_date)
        val timeButton = view.findViewById<MaterialButton>(R.id.new_appointment_time)
        val errorLabel = view.findViewById<TextView>(R.id.new_appointment_error)
        arguments?.takeIf { it.containsKey(SOURCE_VISIT_ARG) }?.let { prefill ->
            if (savedInstanceState == null) {
                view.findViewById<TextInputEditText>(R.id.new_appointment_specialty).setText(prefill.getString(SPECIALTY_ARG))
                view.findViewById<TextInputEditText>(R.id.new_appointment_doctor).setText(prefill.getString(DOCTOR_ARG))
                view.findViewById<TextInputEditText>(R.id.new_appointment_clinic).setText(prefill.getString(CLINIC_ARG))
                view.findViewById<TextInputEditText>(R.id.new_appointment_reason).setText(R.string.history_follow_up)
            }
        }
        dateButton.setOnClickListener { chooseDate() }
        timeButton.setOnClickListener { chooseTime() }
        cancelButton.setOnClickListener { (requireActivity() as MainActivity).navigator.back() }
        saveButton.setOnClickListener {
            model.save(AppointmentDraft(
                specialty = view.input(R.id.new_appointment_specialty),
                doctor = view.input(R.id.new_appointment_doctor),
                clinic = view.input(R.id.new_appointment_clinic),
                reason = view.input(R.id.new_appointment_reason),
                notes = view.input(R.id.new_appointment_notes),
                reminderEnabled = view.findViewById<MaterialSwitch>(R.id.new_appointment_reminder).isChecked,
            ))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    model.selectedDate.collect {
                        dateButton.text = it?.let { day -> "Ngày khám: ${LocalDate.ofEpochDay(day).format(dateFormat)}" }
                            ?: "Chọn ngày khám"
                    }
                }
                launch {
                    model.selectedTime.collect {
                        timeButton.text = it?.let { seconds ->
                            "Giờ khám: ${LocalTime.ofSecondOfDay(seconds.toLong()).format(timeFormat)}"
                        } ?: "Chọn giờ khám"
                    }
                }
                launch {
                    model.saveState.collect { state ->
                        val canEdit = state is AppointmentSaveState.Editing || state is AppointmentSaveState.Error
                        saveButton.isEnabled = canEdit
                        cancelButton.isEnabled = canEdit
                        errorLabel.isVisible = state is AppointmentSaveState.Error
                        if (state is AppointmentSaveState.Error) errorLabel.text = state.message
                        if (state is AppointmentSaveState.Saved && !model.permissionRequested) {
                            if (state.reminderEnabled && ReminderScheduler.needsNotificationPermission(requireContext())) {
                                model.permissionRequested = true
                                askNotifications.request()
                            } else {
                                finishSaving(state)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun chooseDate() {
        val today = LocalDate.now()
        val initial = model.selectedDate.value?.let(LocalDate::ofEpochDay) ?: today
        val picker = DatePickerDialog(requireContext(), { _, year, month, day ->
            model.setDate(LocalDate.of(year, month + 1, day))
        }, initial.year, initial.monthValue - 1, initial.dayOfMonth)
        picker.datePicker.minDate = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        picker.show()
    }

    private fun chooseTime() {
        val initial = model.selectedTime.value?.let { LocalTime.ofSecondOfDay(it.toLong()) } ?: LocalTime.now()
        TimePickerDialog(requireContext(), { _, hour, minute ->
            model.setTime(LocalTime.of(hour, minute))
        }, initial.hour, initial.minute, true).show()
    }

    private fun finishSaving(state: AppointmentSaveState.Saved) {
        if (finishing) return
        finishing = true
        lifecycleScope.launch {
            try {
                ReminderScheduler.refresh(requireContext().applicationContext)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Could not refresh appointment scheduling", error)
            }
            lifecycle.withResumed {
                if (findNavController().previousBackStackEntry?.destination?.id == R.id.appointment_calendar) {
                    val result = Bundle().apply { putLong(APPOINTMENT_SAVED_DAY, state.date.toEpochDay()) }
                    parentFragmentManager.setFragmentResult(APPOINTMENT_SAVED_RESULT, result)
                }
                Toast.makeText(requireContext(), "Đã lưu lịch khám cá nhân", Toast.LENGTH_SHORT).show()
                (requireActivity() as MainActivity).navigator.back()
            }
        }
    }

    private fun View.input(id: Int) = findViewById<TextInputEditText>(id).text?.toString().orEmpty()

    private companion object {
        const val TAG = "NewAppointment"
        val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)
        val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    }
}

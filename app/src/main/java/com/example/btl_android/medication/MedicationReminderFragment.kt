package com.example.btl_android.medication

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.btl_android.R
import com.example.btl_android.reminders.ReminderPermission
import com.example.btl_android.reminders.ReminderScheduler
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.launch

class MedicationReminderFragment : Fragment(R.layout.fragment_medication_reminder) {
    private val viewModel: MedicationReminderViewModel by viewModels()
    private val offsets = mapOf(
        R.id.reminder_offset_5 to 5,
        R.id.reminder_offset_10 to 10,
        R.id.reminder_offset_15 to 15,
        R.id.reminder_offset_30 to 30
    )
    private val requestNotificationPermission = ReminderPermission(this) { granted ->
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.refreshReminders()
            if (!granted) {
                Toast.makeText(
                    requireContext(),
                    "Đã lưu cài đặt. Hãy bật quyền thông báo để nhận nhắc thuốc.",
                    Toast.LENGTH_LONG
                ).show()
            }
            findNavController().popBackStack()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val offset = view.findViewById<RadioGroup>(R.id.medication_reminder_offset)
        val vibration = view.findViewById<MaterialSwitch>(R.id.medication_reminder_vibration)
        val sound = view.findViewById<MaterialSwitch>(R.id.medication_reminder_sound)
        val repeat = view.findViewById<MaterialSwitch>(R.id.medication_reminder_repeat)
        val save = view.findViewById<View>(R.id.medication_reminder_save)
        val cancel = view.findViewById<View>(R.id.medication_reminder_cancel)
        val error = view.findViewById<TextView>(R.id.medication_reminder_error)

        offset.setOnCheckedChangeListener { _, id ->
            offsets[id]?.let { minutes -> viewModel.update { it.copy(leadMinutes = minutes) } }
        }
        vibration.setOnCheckedChangeListener { _, checked -> viewModel.update { it.copy(vibration = checked) } }
        sound.setOnCheckedChangeListener { _, checked -> viewModel.update { it.copy(sound = checked) } }
        repeat.setOnCheckedChangeListener { _, checked -> viewModel.update { it.copy(repeat = checked) } }
        save.setOnClickListener { viewModel.save() }
        cancel.setOnClickListener { findNavController().popBackStack() }

        view.findViewById<View>(R.id.medication_exact_access).setOnClickListener {
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    startActivity(Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:${requireContext().packageName}")
                    ))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(requireContext(), "Không thể mở cài đặt báo thức.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.settings.collect { settings ->
                        if (settings != null) {
                            offsets.entries.firstOrNull { it.value == settings.leadMinutes }?.let {
                                offset.check(it.key)
                            }
                            vibration.isChecked = settings.vibration
                            sound.isChecked = settings.sound
                            repeat.isChecked = settings.repeat
                        }
                        save.isEnabled = settings != null && viewModel.saveState.value !is MedicationReminderViewModel.SaveState.Saving
                    }
                }
                launch {
                    viewModel.saveState.collect { state ->
                        val saving = state is MedicationReminderViewModel.SaveState.Saving
                        save.isEnabled = !saving && viewModel.settings.value != null
                        cancel.isEnabled = !saving
                        error.isVisible = state is MedicationReminderViewModel.SaveState.Error
                        when (state) {
                            is MedicationReminderViewModel.SaveState.Error -> error.text = state.message
                            MedicationReminderViewModel.SaveState.Saved -> finishSave()
                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val show = !ReminderScheduler.canScheduleExactly(requireContext())
        requireView().findViewById<View>(R.id.medication_exact_explanation).isVisible = show
        requireView().findViewById<View>(R.id.medication_exact_access).isVisible = show
    }

    private fun finishSave() {
        if (viewModel.permissionRequested) return
        if (Build.VERSION.SDK_INT >= 33 && ReminderScheduler.needsNotificationPermission(requireContext())) {
            viewModel.permissionRequested = true
            requestNotificationPermission.request()
        } else {
            findNavController().popBackStack()
        }
    }
}

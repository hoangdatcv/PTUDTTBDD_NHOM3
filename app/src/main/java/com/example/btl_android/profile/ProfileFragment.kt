package com.example.btl_android.profile

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.btl_android.R
import com.example.btl_android.data.AppDatabase
import com.example.btl_android.reminders.ReminderPermission
import com.example.btl_android.reminders.ReminderScheduler
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.launch

class ProfileFragment : Fragment(R.layout.fragment_profile) {
    private val viewModel: ProfileViewModel by viewModels {
        val context = requireContext().applicationContext
        viewModelFactory {
            initializer {
                ProfileViewModel(ProfileRepository(AppDatabase.getInstance(context).profileDao())) {
                    ReminderScheduler.refresh(context)
                }
            }
        }
    }

    private val requestNotificationPermission = ReminderPermission(this) { granted ->
        if (granted) viewModel.onNotificationPermissionGranted()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val form = view.findViewById<View>(R.id.profile_form)
        val progress = view.findViewById<View>(R.id.profile_progress)
        val retry = view.findViewById<View>(R.id.profile_retry)
        val emptyMessage = view.findViewById<View>(R.id.profile_empty_message)
        val save = view.findViewById<View>(R.id.profile_save)
        val notifications = view.findViewById<MaterialSwitch>(R.id.profile_notifications)
        val fields = listOf(
            Field(R.id.profile_name, ProfileEntity::fullName) { copy(fullName = it) },
            Field(R.id.profile_birth_date, ProfileEntity::birthDate) { copy(birthDate = it) },
            Field(R.id.profile_gender, ProfileEntity::gender) { copy(gender = it) },
            Field(R.id.profile_phone, ProfileEntity::phone) { copy(phone = it) },
            Field(R.id.profile_email, ProfileEntity::email) { copy(email = it) },
            Field(R.id.profile_emergency_name, ProfileEntity::emergencyName) { copy(emergencyName = it) },
            Field(R.id.profile_emergency_phone, ProfileEntity::emergencyPhone) { copy(emergencyPhone = it) },
            Field(R.id.profile_insurance_number, ProfileEntity::insuranceNumber) { copy(insuranceNumber = it) },
            Field(R.id.profile_insurance_validity, ProfileEntity::insuranceValidity) { copy(insuranceValidity = it) }
        ).associateWith { view.findViewById<EditText>(it.id) }

        var rendering = false
        for ((field, input) in fields) {
            input.doAfterTextChanged { text ->
                if (!rendering) viewModel.edit { field.update(this, text?.toString().orEmpty()) }
            }
        }
        notifications.setOnCheckedChangeListener { _, enabled ->
            if (!rendering) viewModel.edit { copy(notificationsEnabled = enabled) }
        }
        retry.setOnClickListener { viewModel.load() }
        save.setOnClickListener { viewModel.save() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect { state ->
                        form.isVisible = state.profile != null
                        progress.isVisible = state.profile == null && !state.loadFailed
                        retry.isVisible = state.loadFailed
                        save.isEnabled = !state.saving
                        val profile = state.profile ?: return@collect
                        emptyMessage.isVisible = fields.keys.all { it.value(profile).isBlank() }
                        rendering = true
                        for ((field, input) in fields) {
                            val text = field.value(profile)
                            if (input.text.toString() != text) input.setText(text)
                            input.isEnabled = !state.saving
                        }
                        notifications.isChecked = profile.notificationsEnabled
                        notifications.isEnabled = !state.saving
                        rendering = false
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is ProfileEvent.Saved -> {
                                val message = if (event.remindersUpdated) "Đã lưu hồ sơ cá nhân"
                                else "Đã lưu hồ sơ. Không thể cập nhật lịch nhắc."
                                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                                if (event.enabledNotifications &&
                                    ReminderScheduler.needsNotificationPermission(requireContext())
                                ) {
                                    requestNotificationPermission.request()
                                }
                            }
                            is ProfileEvent.InvalidField -> {
                                val id = when (event.field) {
                                    ProfileEvent.Field.BIRTH_DATE -> R.id.profile_birth_date
                                    ProfileEvent.Field.EMAIL -> R.id.profile_email
                                }
                                view.findViewById<EditText>(id).apply {
                                    requestFocus()
                                    error = event.message
                                }
                            }
                            is ProfileEvent.Error -> {
                                Toast.makeText(requireContext(), event.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        }
    }

    private data class Field(
        val id: Int,
        val value: (ProfileEntity) -> String,
        val update: ProfileEntity.(String) -> ProfileEntity
    )
}

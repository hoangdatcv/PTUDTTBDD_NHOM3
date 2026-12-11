package com.example.btl_android.profile

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

data class ProfileUiState(
    val profile: ProfileEntity? = null,
    val saving: Boolean = false,
    val loadFailed: Boolean = false
)

sealed interface ProfileEvent {
    data class Saved(val enabledNotifications: Boolean, val remindersUpdated: Boolean) : ProfileEvent
    data class InvalidField(val field: Field, val message: String) : ProfileEvent
    data class Error(val message: String) : ProfileEvent

    enum class Field { BIRTH_DATE, EMAIL }
}

class ProfileViewModel(
    private val repository: ProfileRepository,
    private val updateReminders: suspend () -> Unit
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state = _state.asStateFlow()

    private val _events = Channel<ProfileEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var savedNotificationsEnabled = true

    init {
        load()
    }

    fun load() {
        _state.value = ProfileUiState()
        viewModelScope.launch {
            try {
                val profile = repository.get()
                savedNotificationsEnabled = profile.notificationsEnabled
                _state.value = ProfileUiState(profile)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.value = ProfileUiState(loadFailed = true)
            }
        }
    }

    fun edit(update: ProfileEntity.() -> ProfileEntity) {
        val current = _state.value
        val profile = current.profile ?: return
        if (!current.saving) _state.value = current.copy(profile = profile.update())
    }

    fun save() {
        val current = _state.value
        val profile = current.profile?.trimmed() ?: return
        if (current.saving) return

        validationError(profile)?.let {
            _events.trySend(it)
            return
        }
        _state.value = current.copy(saving = true)
        viewModelScope.launch {
            try {
                repository.save(profile)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.value = current
                _events.send(ProfileEvent.Error("Không thể lưu hồ sơ. Vui lòng thử lại."))
                return@launch
            }

            val notificationsChanged = savedNotificationsEnabled != profile.notificationsEnabled
            savedNotificationsEnabled = profile.notificationsEnabled
            val remindersUpdated = !notificationsChanged || refreshReminders()
            _state.value = ProfileUiState(profile)
            _events.send(ProfileEvent.Saved(notificationsChanged && profile.notificationsEnabled, remindersUpdated))
        }
    }

    fun onNotificationPermissionGranted() {
        viewModelScope.launch {
            if (!refreshReminders()) {
                _events.send(ProfileEvent.Error("Không thể cập nhật lịch nhắc."))
            }
        }
    }

    private suspend fun refreshReminders(): Boolean = try {
        updateReminders()
        true
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        false
    }

    private fun validationError(profile: ProfileEntity): ProfileEvent.InvalidField? {
        if (profile.birthDate.isNotEmpty()) {
            val birthDate = runCatching { LocalDate.parse(profile.birthDate, birthDateFormat) }.getOrNull()
            if (birthDate == null || birthDate.isAfter(LocalDate.now())) {
                return ProfileEvent.InvalidField(
                    ProfileEvent.Field.BIRTH_DATE,
                    "Nhập ngày sinh hợp lệ theo định dạng dd/MM/yyyy."
                )
            }
        }
        if (profile.email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(profile.email).matches()) {
            return ProfileEvent.InvalidField(ProfileEvent.Field.EMAIL, "Nhập địa chỉ email hợp lệ.")
        }
        return null
    }

    private fun ProfileEntity.trimmed() = copy(
        fullName = fullName.trim(),
        birthDate = birthDate.trim(),
        gender = gender.trim(),
        phone = phone.trim(),
        email = email.trim(),
        emergencyName = emergencyName.trim(),
        emergencyPhone = emergencyPhone.trim(),
        insuranceNumber = insuranceNumber.trim(),
        insuranceValidity = insuranceValidity.trim()
    )

    companion object {
        private val birthDateFormat = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)
    }
}

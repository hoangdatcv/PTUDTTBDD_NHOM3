package com.example.btl_android.medication

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.medicationReminderStore by preferencesDataStore("medication_reminders")

data class MedicationReminderSettings(
    val leadMinutes: Int = 10,
    val vibration: Boolean = true,
    val sound: Boolean = true,
    val repeat: Boolean = false
)

class MedicationReminderRepository(context: Context) {
    private val store = context.applicationContext.medicationReminderStore

    val settings = store.data.map { preferences ->
        MedicationReminderSettings(
            leadMinutes = preferences[LEAD_MINUTES] ?: 10,
            vibration = preferences[VIBRATION] ?: true,
            sound = preferences[SOUND] ?: true,
            repeat = preferences[REPEAT] ?: false
        )
    }

    suspend fun save(settings: MedicationReminderSettings) {
        store.edit { preferences ->
            preferences[LEAD_MINUTES] = settings.leadMinutes
            preferences[VIBRATION] = settings.vibration
            preferences[SOUND] = settings.sound
            preferences[REPEAT] = settings.repeat
        }
    }

    internal suspend fun deliveries(): Map<String, Long> = buildMap {
        store.data.first().asMap().forEach { (key, value) ->
            if (key.name.startsWith(DELIVERY_PREFIX) && value is Long) {
                put(key.name.removePrefix(DELIVERY_PREFIX), value)
            }
        }
    }

    internal suspend fun recordDelivery(key: String, time: Long) {
        store.edit { preferences ->
            preferences[longPreferencesKey(DELIVERY_PREFIX + key)] = time
        }
    }

    private companion object {
        const val DELIVERY_PREFIX = "delivery_"

        val LEAD_MINUTES = intPreferencesKey("lead_minutes")
        val VIBRATION = booleanPreferencesKey("vibration")
        val SOUND = booleanPreferencesKey("sound")
        val REPEAT = booleanPreferencesKey("repeat")
    }
}

package com.autospanish.app.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "autospanish_settings")

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val DARK_MODE_OVERRIDE = intPreferencesKey("dark_mode_override")
        val MODELS_DOWNLOADED = booleanPreferencesKey("mlkit_models_downloaded")
        val SPANISH_FIRST = booleanPreferencesKey("spanish_first")
        val STARTER_PACK_SEEDED = booleanPreferencesKey("starter_pack_seeded")
        val ONLINE_LOOKUP_ENABLED = booleanPreferencesKey("online_lookup_enabled")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    }

    val darkModeOverride: Flow<Int> = context.dataStore.data.map { it[Keys.DARK_MODE_OVERRIDE] ?: 0 }
    val modelsDownloaded: Flow<Boolean> = context.dataStore.data.map { it[Keys.MODELS_DOWNLOADED] ?: false }
    val spanishFirst: Flow<Boolean> = context.dataStore.data.map { it[Keys.SPANISH_FIRST] ?: true }
    val onlineLookupEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.ONLINE_LOOKUP_ENABLED] ?: false }
    val reminderEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.REMINDER_ENABLED] ?: false }
    val reminderHour: Flow<Int> = context.dataStore.data.map { it[Keys.REMINDER_HOUR] ?: 9 }
    val reminderMinute: Flow<Int> = context.dataStore.data.map { it[Keys.REMINDER_MINUTE] ?: 0 }

    suspend fun isStarterPackSeeded(): Boolean =
        context.dataStore.data.map { it[Keys.STARTER_PACK_SEEDED] ?: false }.first()

    suspend fun setStarterPackSeeded(seeded: Boolean) {
        context.dataStore.edit { it[Keys.STARTER_PACK_SEEDED] = seeded }
    }

    suspend fun setDarkModeOverride(value: Int) {
        context.dataStore.edit { it[Keys.DARK_MODE_OVERRIDE] = value }
    }

    suspend fun setModelsDownloaded(value: Boolean) {
        context.dataStore.edit { it[Keys.MODELS_DOWNLOADED] = value }
    }

    suspend fun setSpanishFirst(value: Boolean) {
        context.dataStore.edit { it[Keys.SPANISH_FIRST] = value }
    }

    suspend fun setOnlineLookupEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.ONLINE_LOOKUP_ENABLED] = value }
    }

    suspend fun setReminderEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.REMINDER_ENABLED] = value }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }
}

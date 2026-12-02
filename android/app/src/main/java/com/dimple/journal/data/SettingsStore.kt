package com.dimple.journal.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dimpleSettings: DataStore<Preferences> by preferencesDataStore(name = "dimple_settings")

data class AppSettings(
    val themeMode: Int = ThemeMode.SYSTEM,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
)

object ThemeMode {
    const val SYSTEM = 0
    const val LIGHT = 1
    const val DARK = 2
}

class SettingsStore(private val context: Context) {

    val flow: Flow<AppSettings> = context.dimpleSettings.data.map { prefs ->
        AppSettings(
            themeMode = (prefs[KEY_THEME] ?: ThemeMode.SYSTEM).coerceIn(0, 2),
            reminderEnabled = prefs[KEY_REMINDER] ?: false,
            reminderHour = (prefs[KEY_HOUR] ?: 20).coerceIn(0, 23),
            reminderMinute = (prefs[KEY_MINUTE] ?: 0).coerceIn(0, 59),
        )
    }

    suspend fun setThemeMode(mode: Int) {
        context.dimpleSettings.edit { it[KEY_THEME] = mode.coerceIn(0, 2) }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.dimpleSettings.edit { it[KEY_REMINDER] = enabled }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.dimpleSettings.edit {
            it[KEY_HOUR] = hour.coerceIn(0, 23)
            it[KEY_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    private companion object {
        val KEY_THEME = intPreferencesKey("theme_mode")
        val KEY_REMINDER = booleanPreferencesKey("reminder_enabled")
        val KEY_HOUR = intPreferencesKey("reminder_hour")
        val KEY_MINUTE = intPreferencesKey("reminder_minute")
    }
}

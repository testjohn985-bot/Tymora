package com.cadence.tasks.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cadence.tasks.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cadence_settings")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val defaultSnoozeMinutes: Int = 10,
    val defaultSoundEnabled: Boolean = true,
    val defaultVibrationEnabled: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val DEFAULT_SNOOZE = intPreferencesKey("default_snooze_minutes")
        val DEFAULT_SOUND = booleanPreferencesKey("default_sound_enabled")
        val DEFAULT_VIBRATION = booleanPreferencesKey("default_vibration_enabled")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.SYSTEM)
        } ?: ThemeMode.SYSTEM
        UserSettings(
            themeMode = theme,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            defaultSnoozeMinutes = (prefs[Keys.DEFAULT_SNOOZE] ?: 10).coerceIn(1, 240),
            defaultSoundEnabled = prefs[Keys.DEFAULT_SOUND] ?: true,
            defaultVibrationEnabled = prefs[Keys.DEFAULT_VIBRATION] ?: true
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_SNOOZE] = minutes.coerceIn(1, 240) }
    }

    suspend fun setDefaultSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_SOUND] = enabled }
    }

    suspend fun setDefaultVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_VIBRATION] = enabled }
    }

    suspend fun applyBackupSettings(settings: UserSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = settings.useDynamicColor
            prefs[Keys.DEFAULT_SNOOZE] = settings.defaultSnoozeMinutes.coerceIn(1, 240)
            prefs[Keys.DEFAULT_SOUND] = settings.defaultSoundEnabled
            prefs[Keys.DEFAULT_VIBRATION] = settings.defaultVibrationEnabled
        }
    }
}

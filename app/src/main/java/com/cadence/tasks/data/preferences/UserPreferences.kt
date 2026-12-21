package com.cadence.tasks.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cadence.tasks.data.model.AppColorTheme
import com.cadence.tasks.data.model.CompletedCleanupDuration
import com.cadence.tasks.data.model.PersistentNotificationBehavior
import com.cadence.tasks.data.model.PersistentNotificationScope
import com.cadence.tasks.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cadence_settings")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorTheme: AppColorTheme = AppColorTheme.DEFAULT,
    val useDynamicColor: Boolean = false,
    val defaultSnoozeMinutes: Int = 10,
    val defaultSoundEnabled: Boolean = true,
    val defaultVibrationEnabled: Boolean = true,
    val defaultAlarmSoundUri: String? = null,
    val defaultAlarmSoundTitle: String = "System default alarm",
    val persistentNotificationsEnabled: Boolean = false,
    val persistentNotificationScope: PersistentNotificationScope = PersistentNotificationScope.ALL_TASKS,
    val persistentNotificationBehavior: PersistentNotificationBehavior = PersistentNotificationBehavior.STICKY_ONGOING,
    val autoCleanupEnabled: Boolean = false,
    val completedCleanupDuration: CompletedCleanupDuration = CompletedCleanupDuration.THIRTY_DAYS
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_THEME = stringPreferencesKey("app_color_theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val DEFAULT_SNOOZE = intPreferencesKey("default_snooze_minutes")
        val DEFAULT_SOUND = booleanPreferencesKey("default_sound_enabled")
        val DEFAULT_VIBRATION = booleanPreferencesKey("default_vibration_enabled")
        val DEFAULT_ALARM_URI = stringPreferencesKey("default_alarm_sound_uri")
        val DEFAULT_ALARM_TITLE = stringPreferencesKey("default_alarm_sound_title")
        val PERSISTENT_NOTIF_ENABLED = booleanPreferencesKey("persistent_notifications_enabled")
        val PERSISTENT_NOTIF_SCOPE = stringPreferencesKey("persistent_notification_scope")
        val PERSISTENT_NOTIF_BEHAVIOR = stringPreferencesKey("persistent_notification_behavior")
        val AUTO_CLEANUP_ENABLED = booleanPreferencesKey("auto_cleanup_enabled")
        val COMPLETED_CLEANUP_DURATION = stringPreferencesKey("completed_cleanup_duration")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.SYSTEM)
        } ?: ThemeMode.SYSTEM
        val colorTheme = prefs[Keys.COLOR_THEME]?.let {
            runCatching { AppColorTheme.valueOf(it) }.getOrDefault(AppColorTheme.DEFAULT)
        } ?: AppColorTheme.DEFAULT
        val persistentScope = prefs[Keys.PERSISTENT_NOTIF_SCOPE]?.let {
            runCatching { PersistentNotificationScope.valueOf(it) }
                .getOrDefault(PersistentNotificationScope.ALL_TASKS)
        } ?: PersistentNotificationScope.ALL_TASKS
        val persistentBehavior = prefs[Keys.PERSISTENT_NOTIF_BEHAVIOR]?.let {
            runCatching { PersistentNotificationBehavior.valueOf(it) }
                .getOrDefault(PersistentNotificationBehavior.STICKY_ONGOING)
        } ?: PersistentNotificationBehavior.STICKY_ONGOING
        val cleanupDuration = prefs[Keys.COMPLETED_CLEANUP_DURATION]?.let {
            runCatching { CompletedCleanupDuration.valueOf(it) }
                .getOrDefault(CompletedCleanupDuration.THIRTY_DAYS)
        } ?: CompletedCleanupDuration.THIRTY_DAYS

        UserSettings(
            themeMode = theme,
            colorTheme = colorTheme,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            defaultSnoozeMinutes = (prefs[Keys.DEFAULT_SNOOZE] ?: 10).coerceIn(1, 240),
            defaultSoundEnabled = prefs[Keys.DEFAULT_SOUND] ?: true,
            defaultVibrationEnabled = prefs[Keys.DEFAULT_VIBRATION] ?: true,
            defaultAlarmSoundUri = prefs[Keys.DEFAULT_ALARM_URI],
            defaultAlarmSoundTitle = prefs[Keys.DEFAULT_ALARM_TITLE] ?: "System default alarm",
            persistentNotificationsEnabled = prefs[Keys.PERSISTENT_NOTIF_ENABLED] ?: false,
            persistentNotificationScope = persistentScope,
            persistentNotificationBehavior = persistentBehavior,
            autoCleanupEnabled = prefs[Keys.AUTO_CLEANUP_ENABLED] ?: false,
            completedCleanupDuration = cleanupDuration
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setColorTheme(theme: AppColorTheme) {
        context.dataStore.edit { prefs ->
            prefs[Keys.COLOR_THEME] = theme.name
            prefs[Keys.DYNAMIC_COLOR] = false
        }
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

    suspend fun setDefaultAlarmSound(uri: String?, title: String) {
        context.dataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.DEFAULT_ALARM_URI)
                prefs[Keys.DEFAULT_ALARM_TITLE] = "System default alarm"
            } else {
                prefs[Keys.DEFAULT_ALARM_URI] = uri
                prefs[Keys.DEFAULT_ALARM_TITLE] = title
            }
        }
    }

    suspend fun setPersistentNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PERSISTENT_NOTIF_ENABLED] = enabled }
    }

    suspend fun setPersistentNotificationScope(scope: PersistentNotificationScope) {
        context.dataStore.edit { it[Keys.PERSISTENT_NOTIF_SCOPE] = scope.name }
    }

    suspend fun setPersistentNotificationBehavior(behavior: PersistentNotificationBehavior) {
        context.dataStore.edit { it[Keys.PERSISTENT_NOTIF_BEHAVIOR] = behavior.name }
    }

    suspend fun setAutoCleanupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CLEANUP_ENABLED] = enabled }
    }

    suspend fun setCompletedCleanupDuration(duration: CompletedCleanupDuration) {
        context.dataStore.edit { it[Keys.COMPLETED_CLEANUP_DURATION] = duration.name }
    }

    suspend fun applyBackupSettings(settings: UserSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.COLOR_THEME] = settings.colorTheme.name
            prefs[Keys.DYNAMIC_COLOR] = settings.useDynamicColor
            prefs[Keys.DEFAULT_SNOOZE] = settings.defaultSnoozeMinutes.coerceIn(1, 240)
            prefs[Keys.DEFAULT_SOUND] = settings.defaultSoundEnabled
            prefs[Keys.DEFAULT_VIBRATION] = settings.defaultVibrationEnabled
            prefs[Keys.PERSISTENT_NOTIF_ENABLED] = settings.persistentNotificationsEnabled
            prefs[Keys.PERSISTENT_NOTIF_SCOPE] = settings.persistentNotificationScope.name
            prefs[Keys.PERSISTENT_NOTIF_BEHAVIOR] = settings.persistentNotificationBehavior.name
            prefs[Keys.AUTO_CLEANUP_ENABLED] = settings.autoCleanupEnabled
            prefs[Keys.COMPLETED_CLEANUP_DURATION] = settings.completedCleanupDuration.name
            if (settings.defaultAlarmSoundUri.isNullOrBlank()) {
                prefs.remove(Keys.DEFAULT_ALARM_URI)
                prefs[Keys.DEFAULT_ALARM_TITLE] = "System default alarm"
            } else {
                prefs[Keys.DEFAULT_ALARM_URI] = settings.defaultAlarmSoundUri
                prefs[Keys.DEFAULT_ALARM_TITLE] = settings.defaultAlarmSoundTitle
            }
        }
    }
}


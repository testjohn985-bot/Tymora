package com.cadence.tasks

import android.app.Application
import com.cadence.tasks.alarm.AlarmScheduler
import com.cadence.tasks.alarm.NotificationHelper
import com.cadence.tasks.data.backup.BackupManager
import com.cadence.tasks.data.cleanup.CompletedCleanupScheduler
import com.cadence.tasks.data.local.CadenceDatabase
import com.cadence.tasks.data.preferences.UserPreferencesRepository
import com.cadence.tasks.data.repository.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val database: CadenceDatabase by lazy {
        CadenceDatabase.getInstance(application)
    }

    val preferences: UserPreferencesRepository by lazy {
        UserPreferencesRepository(application)
    }

    val alarmScheduler: AlarmScheduler by lazy {
        AlarmScheduler(application)
    }

    val repository: TaskRepository by lazy {
        TaskRepository(
            context = application,
            dao = database.cadenceDao(),
            alarmScheduler = alarmScheduler,
            preferences = preferences
        )
    }

    val backupManager: BackupManager by lazy {
        BackupManager(
            context = application,
            dao = database.cadenceDao(),
            preferences = preferences,
            repository = repository
        )
    }
}

class CadenceApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createNotificationChannels(this)
        appScope.launch {
            runCatching {
                val settings = container.preferences.getSettingsOnce()
                CompletedCleanupScheduler.syncSchedule(
                    context = this@CadenceApplication,
                    enabled = settings.autoCleanupEnabled,
                    duration = settings.completedCleanupDuration
                )
                if (settings.autoCleanupEnabled && settings.completedCleanupDuration.retentionMillis != null) {
                    container.repository.cleanupExpiredCompletedItems()
                }
            }
        }
    }
}

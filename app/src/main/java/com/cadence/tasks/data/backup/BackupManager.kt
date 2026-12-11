package com.cadence.tasks.data.backup

import com.cadence.tasks.data.local.CadenceDao
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.CompletionHistoryEntity
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.ThemeMode
import com.cadence.tasks.data.preferences.UserPreferencesRepository
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.data.repository.TaskRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CadenceBackup(
    val schemaVersion: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val categories: List<BackupCategory> = emptyList(),
    val tasks: List<BackupTask> = emptyList(),
    val history: List<BackupHistory> = emptyList(),
    val preferences: BackupPreferences = BackupPreferences()
)

@Serializable
data class BackupCategory(
    val id: Long,
    val name: String,
    val colorHex: Long,
    val sortOrder: Int = 0
)

@Serializable
data class BackupSubtask(
    val title: String,
    val isDone: Boolean = false,
    val sortOrder: Int = 0
)

@Serializable
data class BackupTask(
    val title: String,
    val notes: String = "",
    val dueAtMillis: Long? = null,
    val reminderMode: ReminderMode = ReminderMode.NONE,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val customSoundUri: String? = null,
    val customSoundTitle: String? = null,
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val recurrenceInterval: Int = 1,
    val recurrenceDaysMask: Int = 0,
    val priority: Priority = Priority.MEDIUM,
    val categoryId: Long? = null,
    val tagsCsv: String = "",
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val snoozedUntilMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val subtasks: List<BackupSubtask> = emptyList()
)

@Serializable
data class BackupHistory(
    val title: String,
    val categoryName: String,
    val priority: Priority = Priority.MEDIUM,
    val completedAtMillis: Long
)

@Serializable
data class BackupPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val defaultSnoozeMinutes: Int = 10,
    val defaultSoundEnabled: Boolean = true,
    val defaultVibrationEnabled: Boolean = true,
    val defaultAlarmSoundUri: String? = null,
    val defaultAlarmSoundTitle: String = "System default alarm"
)

data class RestoreSummary(
    val categoriesRestored: Int,
    val tasksRestored: Int,
    val historyRestored: Int
)

class BackupManager(
    private val dao: CadenceDao,
    private val preferences: UserPreferencesRepository,
    private val repository: TaskRepository
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(): String {
        val categories = dao.getAllCategoriesOnce()
        val tasks = dao.getAllTasksWithDetailsOnce()
        val history = dao.getAllCompletionHistoryOnce()
        val settings = preferences.getSettingsOnce()

        val payload = CadenceBackup(
            schemaVersion = 2,
            exportedAtMillis = System.currentTimeMillis(),
            categories = categories.map {
                BackupCategory(
                    id = it.id,
                    name = it.name,
                    colorHex = it.colorHex,
                    sortOrder = it.sortOrder
                )
            },
            tasks = tasks.map { details ->
                val t = details.task
                BackupTask(
                    title = t.title,
                    notes = t.notes,
                    dueAtMillis = t.dueAtMillis,
                    reminderMode = t.reminderMode,
                    soundEnabled = t.soundEnabled,
                    vibrationEnabled = t.vibrationEnabled,
                    customSoundUri = t.customSoundUri,
                    customSoundTitle = t.customSoundTitle,
                    recurrenceType = t.recurrenceType,
                    recurrenceInterval = t.recurrenceInterval,
                    recurrenceDaysMask = t.recurrenceDaysMask,
                    priority = t.priority,
                    categoryId = t.categoryId,
                    tagsCsv = t.tagsCsv,
                    isCompleted = t.isCompleted,
                    completedAtMillis = t.completedAtMillis,
                    snoozedUntilMillis = t.snoozedUntilMillis,
                    createdAtMillis = t.createdAtMillis,
                    updatedAtMillis = t.updatedAtMillis,
                    subtasks = details.sortedSubtasks.map { s ->
                        BackupSubtask(
                            title = s.title,
                            isDone = s.isDone,
                            sortOrder = s.sortOrder
                        )
                    }
                )
            },
            history = history.map {
                BackupHistory(
                    title = it.title,
                    categoryName = it.categoryName,
                    priority = it.priority,
                    completedAtMillis = it.completedAtMillis
                )
            },
            preferences = BackupPreferences(
                themeMode = settings.themeMode,
                useDynamicColor = settings.useDynamicColor,
                defaultSnoozeMinutes = settings.defaultSnoozeMinutes,
                defaultSoundEnabled = settings.defaultSoundEnabled,
                defaultVibrationEnabled = settings.defaultVibrationEnabled,
                defaultAlarmSoundUri = settings.defaultAlarmSoundUri,
                defaultAlarmSoundTitle = settings.defaultAlarmSoundTitle
            )
        )
        return json.encodeToString(payload)
    }

    suspend fun importJson(rawJson: String, replaceExisting: Boolean): Result<RestoreSummary> {
        return runCatching {
            val backup = json.decodeFromString<CadenceBackup>(rawJson)

            if (replaceExisting) {
                val existingTasks = dao.getAllTasksWithDetailsOnce()
                existingTasks.forEach { repository.alarmScheduler.cancelTask(it.task.id) }
                dao.deleteAllTasks()
                dao.deleteAllCategories()
                dao.clearCompletionHistory()
            }

            val existingCategories = dao.getAllCategoriesOnce()
            val categoryIdMap = mutableMapOf<Long, Long>()

            backup.categories.forEach { cat ->
                val match = existingCategories.firstOrNull {
                    it.name.equals(cat.name, ignoreCase = true)
                }
                val newId = if (match != null && !replaceExisting) {
                    match.id
                } else {
                    dao.insertCategory(
                        CategoryEntity(
                            name = cat.name,
                            colorHex = cat.colorHex,
                            sortOrder = cat.sortOrder
                        )
                    )
                }
                categoryIdMap[cat.id] = newId
            }

            backup.tasks.forEach { bt ->
                val mappedCategoryId = bt.categoryId?.let { categoryIdMap[it] }
                val insertedTaskId = dao.insertTask(
                    TaskEntity(
                        title = bt.title,
                        notes = bt.notes,
                        dueAtMillis = bt.dueAtMillis,
                        reminderMode = bt.reminderMode,
                        soundEnabled = bt.soundEnabled,
                        vibrationEnabled = bt.vibrationEnabled,
                        customSoundUri = bt.customSoundUri,
                        customSoundTitle = bt.customSoundTitle,
                        recurrenceType = bt.recurrenceType,
                        recurrenceInterval = bt.recurrenceInterval,
                        recurrenceDaysMask = bt.recurrenceDaysMask,
                        priority = bt.priority,
                        categoryId = mappedCategoryId,
                        tagsCsv = bt.tagsCsv,
                        isCompleted = bt.isCompleted,
                        completedAtMillis = bt.completedAtMillis,
                        snoozedUntilMillis = bt.snoozedUntilMillis,
                        createdAtMillis = bt.createdAtMillis,
                        updatedAtMillis = bt.updatedAtMillis
                    )
                )
                if (bt.subtasks.isNotEmpty()) {
                    dao.insertSubtasks(
                        bt.subtasks.mapIndexed { idx, sub ->
                            SubtaskEntity(
                                taskId = insertedTaskId,
                                title = sub.title,
                                isDone = sub.isDone,
                                sortOrder = idx
                            )
                        }
                    )
                }
            }

            if (backup.history.isNotEmpty()) {
                dao.insertCompletionHistories(
                    backup.history.map {
                        CompletionHistoryEntity(
                            taskId = null,
                            title = it.title,
                            categoryName = it.categoryName,
                            priority = it.priority,
                            completedAtMillis = it.completedAtMillis
                        )
                    }
                )
            }

            preferences.applyBackupSettings(
                UserSettings(
                    themeMode = backup.preferences.themeMode,
                    useDynamicColor = backup.preferences.useDynamicColor,
                    defaultSnoozeMinutes = backup.preferences.defaultSnoozeMinutes,
                    defaultSoundEnabled = backup.preferences.defaultSoundEnabled,
                    defaultVibrationEnabled = backup.preferences.defaultVibrationEnabled,
                    defaultAlarmSoundUri = backup.preferences.defaultAlarmSoundUri,
                    defaultAlarmSoundTitle = backup.preferences.defaultAlarmSoundTitle
                )
            )

            repository.rescheduleAllActiveReminders()

            RestoreSummary(
                categoriesRestored = backup.categories.size,
                tasksRestored = backup.tasks.size,
                historyRestored = backup.history.size
            )
        }
    }
}

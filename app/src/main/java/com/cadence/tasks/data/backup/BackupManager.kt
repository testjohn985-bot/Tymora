package com.cadence.tasks.data.backup

import com.cadence.tasks.data.local.CadenceDao
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.CompletionHistoryEntity
import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.IdeaCategory
import com.cadence.tasks.data.model.PersistentNotificationBehavior
import com.cadence.tasks.data.model.PersistentNotificationScope
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.SavedContentType
import com.cadence.tasks.data.model.ThemeMode
import com.cadence.tasks.data.preferences.UserPreferencesRepository
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.data.repository.TaskRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CadenceBackup(
    val schemaVersion: Int = 4,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val categories: List<BackupCategory> = emptyList(),
    val tasks: List<BackupTask> = emptyList(),
    val history: List<BackupHistory> = emptyList(),
    val people: List<BackupPerson> = emptyList(),
    val events: List<BackupEvent> = emptyList(),
    val ideasMemory: List<BackupIdeaMemory> = emptyList(),
    val savedItems: List<BackupSavedItem> = emptyList(),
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
    val id: Long = 0,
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
data class BackupPerson(
    val id: Long = 0,
    val name: String,
    val relationship: String = "Friend",
    val birthMonth: Int? = null,
    val birthDay: Int? = null,
    val birthYear: Int? = null,
    val profilePictureUri: String? = null,
    val notes: String = "",
    val giftIdeas: String = "",
    val advanceReminderDays: Int = 0,
    val reminderTimeHour: Int = 9,
    val reminderTimeMinute: Int = 0,
    val reminderMode: ReminderMode = ReminderMode.NOTIFICATION,
    val customSoundUri: String? = null,
    val customSoundTitle: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class BackupEvent(
    val id: Long = 0,
    val title: String,
    val eventType: EventType = EventType.SPECIAL_OCCASION,
    val personId: Long? = null,
    val eventDateMillis: Long,
    val hasTime: Boolean = false,
    val description: String = "",
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val reminderMode: ReminderMode = ReminderMode.NOTIFICATION,
    val advanceReminderDays: Int = 0,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val customSoundUri: String? = null,
    val customSoundTitle: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class BackupPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val defaultSnoozeMinutes: Int = 10,
    val defaultSoundEnabled: Boolean = true,
    val defaultVibrationEnabled: Boolean = true,
    val defaultAlarmSoundUri: String? = null,
    val defaultAlarmSoundTitle: String = "System default alarm",
    val persistentNotificationsEnabled: Boolean = false,
    val persistentNotificationScope: PersistentNotificationScope = PersistentNotificationScope.ALL_TASKS,
    val persistentNotificationBehavior: PersistentNotificationBehavior = PersistentNotificationBehavior.STICKY_ONGOING
)

@Serializable
data class BackupIdeaMemory(
    val title: String,
    val content: String = "",
    val entryType: IdeaCategory = IdeaCategory.IDEA,
    val folderName: String = "General",
    val tagsCsv: String = "",
    val isPinned: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class BackupSavedItem(
    val title: String,
    val url: String = "",
    val note: String = "",
    val sharedText: String = "",
    val contentType: SavedContentType = SavedContentType.OTHER,
    val categoryName: String = "General",
    val tagsCsv: String = "",
    val isPinned: Boolean = false,
    val isViewed: Boolean = false,
    val linkedTaskId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class RestoreSummary(
    val categoriesRestored: Int,
    val tasksRestored: Int,
    val historyRestored: Int,
    val peopleRestored: Int = 0,
    val eventsRestored: Int = 0,
    val ideasRestored: Int = 0,
    val savedItemsRestored: Int = 0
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
        val people = dao.getAllPeopleOnce()
        val events = dao.getAllEventsOnce()
        val ideas = dao.getAllIdeasOnce()
        val savedItems = dao.getAllSavedItemsOnce()
        val settings = preferences.getSettingsOnce()

        val payload = CadenceBackup(
            schemaVersion = 4,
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
                    id = t.id,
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
            people = people.map {
                BackupPerson(
                    id = it.id,
                    name = it.name,
                    relationship = it.relationship,
                    birthMonth = it.birthMonth,
                    birthDay = it.birthDay,
                    birthYear = it.birthYear,
                    profilePictureUri = it.profilePictureUri,
                    notes = it.notes,
                    giftIdeas = it.giftIdeas,
                    advanceReminderDays = it.advanceReminderDays,
                    reminderTimeHour = it.reminderTimeHour,
                    reminderTimeMinute = it.reminderTimeMinute,
                    reminderMode = it.reminderMode,
                    customSoundUri = it.customSoundUri,
                    customSoundTitle = it.customSoundTitle,
                    createdAtMillis = it.createdAtMillis
                )
            },
            events = events.map {
                BackupEvent(
                    id = it.id,
                    title = it.title,
                    eventType = it.eventType,
                    personId = it.personId,
                    eventDateMillis = it.eventDateMillis,
                    hasTime = it.hasTime,
                    description = it.description,
                    recurrenceType = it.recurrenceType,
                    reminderMode = it.reminderMode,
                    advanceReminderDays = it.advanceReminderDays,
                    soundEnabled = it.soundEnabled,
                    vibrationEnabled = it.vibrationEnabled,
                    customSoundUri = it.customSoundUri,
                    customSoundTitle = it.customSoundTitle,
                    createdAtMillis = it.createdAtMillis
                )
            },
            ideasMemory = ideas.map {
                BackupIdeaMemory(
                    title = it.title,
                    content = it.content,
                    entryType = it.entryType,
                    folderName = it.folderName,
                    tagsCsv = it.tagsCsv,
                    isPinned = it.isPinned,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            },
            savedItems = savedItems.map {
                BackupSavedItem(
                    title = it.title,
                    url = it.url,
                    note = it.note,
                    sharedText = it.sharedText,
                    contentType = it.contentType,
                    categoryName = it.categoryName,
                    tagsCsv = it.tagsCsv,
                    isPinned = it.isPinned,
                    isViewed = it.isViewed,
                    linkedTaskId = it.linkedTaskId,
                    createdAtMillis = it.createdAtMillis,
                    updatedAtMillis = it.updatedAtMillis
                )
            },
            preferences = BackupPreferences(
                themeMode = settings.themeMode,
                useDynamicColor = settings.useDynamicColor,
                defaultSnoozeMinutes = settings.defaultSnoozeMinutes,
                defaultSoundEnabled = settings.defaultSoundEnabled,
                defaultVibrationEnabled = settings.defaultVibrationEnabled,
                defaultAlarmSoundUri = settings.defaultAlarmSoundUri,
                defaultAlarmSoundTitle = settings.defaultAlarmSoundTitle,
                persistentNotificationsEnabled = settings.persistentNotificationsEnabled,
                persistentNotificationScope = settings.persistentNotificationScope,
                persistentNotificationBehavior = settings.persistentNotificationBehavior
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
                val existingPeople = dao.getAllPeopleOnce()
                existingPeople.forEach { repository.alarmScheduler.cancelPersonBirthday(it.id) }
                val existingEvents = dao.getAllEventsOnce()
                existingEvents.forEach { repository.alarmScheduler.cancelEvent(it.id) }

                dao.deleteAllSavedItems()
                dao.deleteAllIdeas()
                dao.deleteAllTasks()
                dao.deleteAllCategories()
                dao.clearCompletionHistory()
                dao.deleteAllEvents()
                dao.deleteAllPeople()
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

            val personIdMap = mutableMapOf<Long, Long>()
            backup.people.forEach { bp ->
                val newPersonId = dao.insertPerson(
                    PersonEntity(
                        name = bp.name,
                        relationship = bp.relationship,
                        birthMonth = bp.birthMonth,
                        birthDay = bp.birthDay,
                        birthYear = bp.birthYear,
                        profilePictureUri = bp.profilePictureUri,
                        notes = bp.notes,
                        giftIdeas = bp.giftIdeas,
                        advanceReminderDays = bp.advanceReminderDays,
                        reminderTimeHour = bp.reminderTimeHour,
                        reminderTimeMinute = bp.reminderTimeMinute,
                        reminderMode = bp.reminderMode,
                        customSoundUri = bp.customSoundUri,
                        customSoundTitle = bp.customSoundTitle,
                        createdAtMillis = bp.createdAtMillis
                    )
                )
                if (bp.id != 0L) {
                    personIdMap[bp.id] = newPersonId
                }
            }

            backup.events.forEach { be ->
                val mappedPersonId = be.personId?.let { personIdMap[it] }
                dao.insertEvent(
                    EventEntity(
                        title = be.title,
                        eventType = be.eventType,
                        personId = mappedPersonId,
                        eventDateMillis = be.eventDateMillis,
                        hasTime = be.hasTime,
                        description = be.description,
                        recurrenceType = be.recurrenceType,
                        reminderMode = be.reminderMode,
                        advanceReminderDays = be.advanceReminderDays,
                        soundEnabled = be.soundEnabled,
                        vibrationEnabled = be.vibrationEnabled,
                        customSoundUri = be.customSoundUri,
                        customSoundTitle = be.customSoundTitle,
                        createdAtMillis = be.createdAtMillis
                    )
                )
            }

            val taskIdMap = mutableMapOf<Long, Long>()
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
                if (bt.id != 0L) {
                    taskIdMap[bt.id] = insertedTaskId
                }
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

            backup.ideasMemory.forEach { bi ->
                dao.insertIdea(
                    IdeaMemoryEntity(
                        title = bi.title,
                        content = bi.content,
                        entryType = bi.entryType,
                        folderName = bi.folderName,
                        tagsCsv = bi.tagsCsv,
                        isPinned = bi.isPinned,
                        createdAtMillis = bi.createdAtMillis,
                        updatedAtMillis = bi.updatedAtMillis
                    )
                )
            }

            backup.savedItems.forEach { bs ->
                val mappedTaskId = bs.linkedTaskId?.let { taskIdMap[it] }
                dao.insertSavedItem(
                    SavedItemEntity(
                        title = bs.title,
                        url = bs.url,
                        note = bs.note,
                        sharedText = bs.sharedText,
                        contentType = bs.contentType,
                        categoryName = bs.categoryName,
                        tagsCsv = bs.tagsCsv,
                        isPinned = bs.isPinned,
                        isViewed = bs.isViewed,
                        linkedTaskId = mappedTaskId,
                        createdAtMillis = bs.createdAtMillis,
                        updatedAtMillis = bs.updatedAtMillis
                    )
                )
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
                    defaultAlarmSoundTitle = backup.preferences.defaultAlarmSoundTitle,
                    persistentNotificationsEnabled = backup.preferences.persistentNotificationsEnabled,
                    persistentNotificationScope = backup.preferences.persistentNotificationScope,
                    persistentNotificationBehavior = backup.preferences.persistentNotificationBehavior
                )
            )

            repository.rescheduleAllActiveReminders()

            RestoreSummary(
                categoriesRestored = backup.categories.size,
                tasksRestored = backup.tasks.size,
                historyRestored = backup.history.size,
                peopleRestored = backup.people.size,
                eventsRestored = backup.events.size,
                ideasRestored = backup.ideasMemory.size,
                savedItemsRestored = backup.savedItems.size
            )
        }
    }
}

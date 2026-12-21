package com.cadence.tasks.data.repository

import android.content.Context
import com.cadence.tasks.alarm.AlarmScheduler
import com.cadence.tasks.alarm.NotificationHelper
import com.cadence.tasks.data.local.CadenceDao
import com.cadence.tasks.data.local.CategoryEntity
import com.cadence.tasks.data.local.CompletionHistoryEntity
import com.cadence.tasks.data.local.SubtaskEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.EventWithPerson
import com.cadence.tasks.data.local.IdeaAttachmentEntity
import com.cadence.tasks.data.local.IdeaAttachmentHelper
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.model.CompletedCleanupDuration
import com.cadence.tasks.data.model.IdeaCategory
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.SavedContentType
import com.cadence.tasks.data.preferences.UserPreferencesRepository
import com.cadence.tasks.domain.RecurrenceCalculator
import com.cadence.tasks.domain.SaveAnythingParser
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class VoiceRecordingUsage(
    val count: Int,
    val titles: List<String>
)

data class CleanupResult(
    val deletedTasksCount: Int = 0,
    val deletedHistoryCount: Int = 0
)

class TaskRepository(
    private val context: Context,
    private val dao: CadenceDao,
    val alarmScheduler: AlarmScheduler,
    private val preferences: UserPreferencesRepository
) {
    val tasksFlow: Flow<List<TaskWithDetails>> = dao.observeAllTasksWithDetails()
    val categoriesFlow: Flow<List<CategoryEntity>> = dao.observeAllCategories()
    val historyFlow: Flow<List<CompletionHistoryEntity>> = dao.observeCompletionHistory()
    val peopleFlow: Flow<List<PersonEntity>> = dao.observeAllPeople()
    val eventsFlow: Flow<List<EventWithPerson>> = dao.observeAllEventsWithPerson()
    val voiceRecordingsFlow: Flow<List<VoiceRecordingEntity>> = dao.observeAllVoiceRecordings()
    val ideasFlow: Flow<List<IdeaMemoryEntity>> = dao.observeAllIdeas()
    val ideaAttachmentsFlow: Flow<List<IdeaAttachmentEntity>> = dao.observeAllIdeaAttachments()
    val savedItemsFlow: Flow<List<SavedItemEntity>> = dao.observeAllSavedItems()

    fun observeTask(taskId: Long): Flow<TaskWithDetails?> = dao.observeTaskWithDetails(taskId)

    suspend fun getTaskByIdOnce(taskId: Long): TaskWithDetails? = dao.getTaskWithDetailsById(taskId)

    suspend fun saveTask(task: TaskEntity, subtasks: List<SubtaskEntity>): Long {
        val now = System.currentTimeMillis()
        val toSave = task.copy(updatedAtMillis = now)
        val savedId = if (toSave.id == 0L) {
            dao.insertTask(toSave)
        } else {
            dao.updateTask(toSave)
            toSave.id
        }

        dao.deleteSubtasksForTask(savedId)
        if (subtasks.isNotEmpty()) {
            val normalized = subtasks.mapIndexed { index, sub ->
                sub.copy(id = 0L, taskId = savedId, sortOrder = index)
            }
            dao.insertSubtasks(normalized)
        }

        val finalTask = toSave.copy(id = savedId)
        alarmScheduler.scheduleTask(finalTask)
        val settings = preferences.getSettingsOnce()
        dao.getTaskWithDetailsById(savedId)?.let { details ->
            val linkedSaved = dao.getSavedItemByLinkedTaskId(savedId)
            NotificationHelper.syncActiveTaskNotification(context, details, settings, linkedSaved)
        }
        notifyWidgetsChanged()
        return savedId
    }

    suspend fun deleteTask(taskId: Long) {
        alarmScheduler.cancelTask(taskId)
        NotificationHelper.cancelTaskNotification(context, taskId)
        dao.deleteTaskById(taskId)
        notifyWidgetsChanged()
    }

    suspend fun toggleSubtask(subtask: SubtaskEntity) {
        dao.updateSubtask(subtask.copy(isDone = !subtask.isDone))
        val settings = preferences.getSettingsOnce()
        dao.getTaskWithDetailsById(subtask.taskId)?.let { details ->
            val linkedSaved = dao.getSavedItemByLinkedTaskId(subtask.taskId)
            NotificationHelper.syncActiveTaskNotification(context, details, settings, linkedSaved)
        }
    }

    suspend fun completeTask(taskId: Long) {
        val details = dao.getTaskWithDetailsById(taskId) ?: return
        val task = details.task
        val now = System.currentTimeMillis()

        dao.insertCompletionHistory(
            CompletionHistoryEntity(
                taskId = task.id,
                title = task.title,
                categoryName = details.category?.name ?: "Uncategorized",
                priority = task.priority,
                completedAtMillis = now
            )
        )

        if (task.recurrenceType != RecurrenceType.NONE && task.dueAtMillis != null) {
            val nextDue = RecurrenceCalculator.computeNextOccurrenceMillis(
                currentDueMillis = task.dueAtMillis,
                type = task.recurrenceType,
                interval = task.recurrenceInterval,
                daysMask = task.recurrenceDaysMask,
                referenceNowMillis = now
            )
            val updated = task.copy(
                dueAtMillis = nextDue ?: task.dueAtMillis,
                snoozedUntilMillis = null,
                isCompleted = false,
                completedAtMillis = now,
                updatedAtMillis = now
            )
            dao.updateTask(updated)
            dao.resetSubtasksForTask(task.id)
            NotificationHelper.cancelTaskNotification(context, task.id)
            alarmScheduler.scheduleTask(updated)
        } else {
            val updated = task.copy(
                isCompleted = true,
                completedAtMillis = now,
                snoozedUntilMillis = null,
                updatedAtMillis = now
            )
            dao.updateTask(updated)
            alarmScheduler.cancelTask(task.id)
            NotificationHelper.cancelTaskNotification(context, task.id)
            val settings = preferences.getSettingsOnce()
            if (settings.autoCleanupEnabled && settings.completedCleanupDuration == CompletedCleanupDuration.IMMEDIATELY) {
                cleanupExpiredCompletedItems(overrideNowMillis = now)
            }
        }
        notifyWidgetsChanged()
    }

    suspend fun reopenTask(taskId: Long) {
        val details = dao.getTaskWithDetailsById(taskId) ?: return
        val updated = details.task.copy(
            isCompleted = false,
            completedAtMillis = null,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.updateTask(updated)
        alarmScheduler.scheduleTask(updated)
        notifyWidgetsChanged()
    }

    suspend fun snoozeTask(taskId: Long, minutes: Int) {
        val details = dao.getTaskWithDetailsById(taskId) ?: return
        val safeMinutes = minutes.coerceIn(1, 240)
        val snoozedUntil = System.currentTimeMillis() + safeMinutes * 60_000L
        val updated = details.task.copy(
            snoozedUntilMillis = snoozedUntil,
            isCompleted = false,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.updateTask(updated)
        NotificationHelper.cancelTaskNotification(context, taskId)
        alarmScheduler.scheduleTask(updated)
        notifyWidgetsChanged()
    }

    suspend fun clearSnooze(taskId: Long) {
        val details = dao.getTaskWithDetailsById(taskId) ?: return
        val updated = details.task.copy(
            snoozedUntilMillis = null,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.updateTask(updated)
        alarmScheduler.scheduleTask(updated)
    }

    suspend fun rescheduleTaskToToday(taskId: Long) {
        val details = dao.getTaskWithDetailsById(taskId) ?: return
        val task = details.task
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val now = System.currentTimeMillis()

        val preservedTime = task.dueAtMillis?.let {
            Instant.ofEpochMilli(it).atZone(zone).toLocalTime()
        } ?: LocalTime.of(9, 0)

        var newDueMillis = today.atTime(preservedTime).atZone(zone).toInstant().toEpochMilli()
        if (newDueMillis <= now) {
            val nextHour = LocalTime.now(zone).plusHours(1).withMinute(0).withSecond(0).withNano(0)
            val fallbackTime = if (nextHour.isBefore(LocalTime.now(zone))) LocalTime.of(23, 45) else nextHour
            newDueMillis = today.atTime(fallbackTime).atZone(zone).toInstant().toEpochMilli()
        }

        val updated = task.copy(
            dueAtMillis = newDueMillis,
            snoozedUntilMillis = null,
            isCompleted = false,
            completedAtMillis = null,
            updatedAtMillis = now
        )
        dao.updateTask(updated)
        NotificationHelper.cancelTaskNotification(context, taskId)
        alarmScheduler.scheduleTask(updated)
        notifyWidgetsChanged()
    }

    suspend fun resyncActiveNotifications() {
        val settings = preferences.getSettingsOnce()
        val allDetails = dao.getAllTasksWithDetailsOnce()
        val savedByTask = dao.getAllSavedItemsOnce()
            .mapNotNull { item -> item.linkedTaskId?.let { it to item } }
            .toMap()
        allDetails.forEach { details ->
            NotificationHelper.syncActiveTaskNotification(
                context = context,
                details = details,
                settings = settings,
                linkedSavedItem = savedByTask[details.task.id]
            )
        }
    }

    suspend fun saveCategory(category: CategoryEntity): Long {
        return if (category.id == 0L) {
            dao.insertCategory(category)
        } else {
            dao.updateCategory(category)
            category.id
        }
    }

    suspend fun countTasksInCategory(categoryId: Long): Int = dao.countTasksInCategory(categoryId)

    suspend fun deleteCategory(categoryId: Long) {
        dao.deleteCategoryById(categoryId)
    }

    suspend fun deleteCategorySafe(categoryId: Long, moveToPersonal: Boolean) {
        if (moveToPersonal) {
            val allCats = dao.getAllCategoriesOnce()
            val target = allCats.firstOrNull { it.id != categoryId && it.name.equals("Personal", ignoreCase = true) }
                ?: allCats.firstOrNull { it.id != categoryId }
            dao.reassignTasksCategory(categoryId, target?.id)
        } else {
            dao.reassignTasksCategory(categoryId, null)
        }
        dao.deleteCategoryById(categoryId)
    }

    suspend fun deleteHistoryEntry(historyId: Long) {
        dao.deleteCompletionHistoryById(historyId)
    }

    suspend fun clearHistory() {
        dao.clearCompletionHistory()
    }

    suspend fun cleanupExpiredCompletedItems(
        overrideNowMillis: Long = System.currentTimeMillis()
    ): CleanupResult {
        val settings = preferences.getSettingsOnce()
        if (!settings.autoCleanupEnabled) return CleanupResult()
        val retentionMillis = settings.completedCleanupDuration.retentionMillis ?: return CleanupResult()
        val cutoffMillis = (overrideNowMillis - retentionMillis).coerceAtLeast(0L)

        // Never touches incomplete tasks, upcoming reminders, or active recurring tasks (isCompleted = 0).
        // Subtasks cascade cleanly via ForeignKey.CASCADE; saved_items.linkedTaskId uses SET_NULL.
        val expiredTaskIds = dao.getExpiredCompletedTaskIds(cutoffMillis)
        expiredTaskIds.forEach { taskId ->
            alarmScheduler.cancelTask(taskId)
            NotificationHelper.cancelTaskNotification(context, taskId)
        }
        val deletedTasks = dao.deleteExpiredCompletedTasks(cutoffMillis)
        val deletedHistory = dao.deleteExpiredCompletionHistory(cutoffMillis)
        if (deletedTasks > 0) {
            notifyWidgetsChanged()
        }
        return CleanupResult(
            deletedTasksCount = deletedTasks,
            deletedHistoryCount = deletedHistory
        )
    }

    suspend fun getPersonById(personId: Long): PersonEntity? = dao.getPersonById(personId)

    suspend fun savePerson(person: PersonEntity): Long {
        val savedId = if (person.id == 0L) {
            dao.insertPerson(person)
        } else {
            dao.updatePerson(person)
            person.id
        }
        val finalPerson = person.copy(id = savedId)
        alarmScheduler.schedulePersonBirthday(finalPerson)
        notifyWidgetsChanged()
        return savedId
    }

    suspend fun deletePerson(personId: Long) {
        alarmScheduler.cancelPersonBirthday(personId)
        NotificationHelper.cancelBirthdayNotification(context, personId)
        dao.deletePersonById(personId)
        notifyWidgetsChanged()
    }

    suspend fun getEventWithPersonById(eventId: Long): EventWithPerson? = dao.getEventWithPersonById(eventId)

    suspend fun saveEvent(event: EventEntity): Long {
        val savedId = if (event.id == 0L) {
            dao.insertEvent(event)
        } else {
            dao.updateEvent(event)
            event.id
        }
        val finalEvent = event.copy(id = savedId)
        alarmScheduler.scheduleEvent(finalEvent)
        notifyWidgetsChanged()
        return savedId
    }

    suspend fun deleteEvent(eventId: Long) {
        alarmScheduler.cancelEvent(eventId)
        NotificationHelper.cancelEventNotification(context, eventId)
        dao.deleteEventById(eventId)
        notifyWidgetsChanged()
    }

    suspend fun saveVoiceRecording(recording: VoiceRecordingEntity): Long {
        return if (recording.id == 0L) {
            dao.insertVoiceRecording(recording)
        } else {
            dao.updateVoiceRecording(recording)
            recording.id
        }
    }

    suspend fun renameVoiceRecording(recording: VoiceRecordingEntity, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        val updated = recording.copy(title = trimmed)
        dao.updateVoiceRecording(updated)

        val uriStr = recording.uriString()
        dao.getAllTasksWithDetailsOnce().forEach { details ->
            if (details.task.customSoundUri == uriStr) {
                dao.updateTask(details.task.copy(customSoundTitle = trimmed))
            }
        }
        dao.getAllPeopleOnce().forEach { person ->
            if (person.customSoundUri == uriStr) {
                dao.updatePerson(person.copy(customSoundTitle = trimmed))
            }
        }
        dao.getAllEventsOnce().forEach { event ->
            if (event.customSoundUri == uriStr) {
                dao.updateEvent(event.copy(customSoundTitle = trimmed))
            }
        }
    }

    suspend fun getVoiceRecordingUsage(recording: VoiceRecordingEntity): VoiceRecordingUsage {
        val uriStr = recording.uriString()
        val titles = mutableListOf<String>()

        dao.getAllTasksWithDetailsOnce().forEach { details ->
            if (!details.task.isCompleted && details.task.customSoundUri == uriStr) {
                titles.add("Task: ${details.task.title}")
            }
        }
        dao.getAllPeopleOnce().forEach { person ->
            if (person.customSoundUri == uriStr) {
                titles.add("Birthday: ${person.name}")
            }
        }
        dao.getAllEventsOnce().forEach { event ->
            if (event.customSoundUri == uriStr) {
                titles.add("Event: ${event.title}")
            }
        }
        return VoiceRecordingUsage(count = titles.size, titles = titles)
    }

    suspend fun deleteVoiceRecording(recording: VoiceRecordingEntity) {
        val uriStr = recording.uriString()
        dao.getAllTasksWithDetailsOnce().forEach { details ->
            if (details.task.customSoundUri == uriStr) {
                dao.updateTask(details.task.copy(customSoundUri = null, customSoundTitle = null))
            }
        }
        dao.getAllPeopleOnce().forEach { person ->
            if (person.customSoundUri == uriStr) {
                dao.updatePerson(person.copy(customSoundUri = null, customSoundTitle = null))
            }
        }
        dao.getAllEventsOnce().forEach { event ->
            if (event.customSoundUri == uriStr) {
                dao.updateEvent(event.copy(customSoundUri = null, customSoundTitle = null))
            }
        }

        dao.deleteVoiceRecordingById(recording.id)
        runCatching {
            val file = File(recording.filePath)
            if (file.exists()) file.delete()
        }
    }

    suspend fun rescheduleAllActiveReminders() {
        val activeTasks = dao.getActiveScheduledTasks()
        val allPeople = dao.getAllPeopleOnce()
        val allEvents = dao.getAllEventsOnce()
        alarmScheduler.rescheduleAll(activeTasks, allPeople, allEvents)
        val allTaskDetails = dao.getAllTasksWithDetailsOnce()
        val savedByTask = dao.getAllSavedItemsOnce()
            .mapNotNull { item -> item.linkedTaskId?.let { it to item } }
            .toMap()
        val settings = preferences.getSettingsOnce()
        NotificationHelper.restorePersistentNotificationsOnBoot(context, allTaskDetails, settings, savedByTask)
        notifyWidgetsChanged()
    }

    // =========================================================================
    // Ideas & Memory (Personal Knowledge Space — never creates reminders/alarms)
    // =========================================================================

    suspend fun saveIdea(idea: IdeaMemoryEntity): Long {
        val now = System.currentTimeMillis()
        val normalized = idea.copy(
            title = idea.title.trim(),
            content = idea.content.trim(),
            folderName = idea.folderName.trim().ifBlank { "General" },
            createdAtMillis = if (idea.id == 0L) now else idea.createdAtMillis,
            updatedAtMillis = now
        )
        return if (normalized.id == 0L) {
            dao.insertIdea(normalized)
        } else {
            dao.updateIdea(normalized)
            normalized.id
        }
    }

    suspend fun saveIdeaWithAttachments(
        idea: IdeaMemoryEntity,
        pendingAttachments: List<IdeaAttachmentEntity>,
        removedAttachmentIds: List<Long>
    ): Long {
        val savedId = saveIdea(idea)

        removedAttachmentIds.distinct().forEach { attachId ->
            val existing = dao.getIdeaAttachmentById(attachId)
            if (existing != null) {
                dao.deleteIdeaAttachmentById(attachId)
                deleteAttachmentFilesIfUnreferenced(existing)
            }
        }

        pendingAttachments.forEach { pending ->
            val sig = pending.contentSignature
            val isDuplicate = sig.isNotBlank() && dao.countDuplicateAttachment(savedId, sig) > 0
            if (isDuplicate) {
                deleteAttachmentFilesIfUnreferenced(pending)
            } else {
                dao.insertIdeaAttachment(pending.copy(id = 0L, ideaId = savedId))
            }
        }

        return savedId
    }

    suspend fun removeIdeaAttachment(attachment: IdeaAttachmentEntity) {
        dao.deleteIdeaAttachmentById(attachment.id)
        deleteAttachmentFilesIfUnreferenced(attachment)
    }

    suspend fun addIdeaAttachments(ideaId: Long, attachments: List<IdeaAttachmentEntity>) {
        attachments.forEach { att ->
            val sig = att.contentSignature
            val isDuplicate = sig.isNotBlank() && dao.countDuplicateAttachment(ideaId, sig) > 0
            if (isDuplicate) {
                deleteAttachmentFilesIfUnreferenced(att)
            } else {
                dao.insertIdeaAttachment(att.copy(id = 0L, ideaId = ideaId))
            }
        }
    }

    suspend fun replaceIdeaAttachment(
        oldAttachment: IdeaAttachmentEntity,
        newAttachment: IdeaAttachmentEntity
    ): Long {
        val insertedId = dao.insertIdeaAttachment(
            newAttachment.copy(
                id = 0L,
                ideaId = oldAttachment.ideaId
            )
        )
        if (oldAttachment.id != 0L) {
            dao.deleteIdeaAttachmentById(oldAttachment.id)
            deleteAttachmentFilesIfUnreferenced(oldAttachment)
        }
        return insertedId
    }

    private suspend fun deleteAttachmentFilesIfUnreferenced(attachment: IdeaAttachmentEntity) {
        attachment.localPath?.let { path ->
            if (dao.countOtherReferencesToLocalPath(path, attachment.id) == 0) {
                IdeaAttachmentHelper.deleteFileIfManaged(context, path)
            }
        }
        attachment.thumbnailPath?.let { path ->
            if (dao.countOtherReferencesToThumbPath(path, attachment.id) == 0) {
                IdeaAttachmentHelper.deleteFileIfManaged(context, path)
            }
        }
    }

    suspend fun toggleIdeaPinned(idea: IdeaMemoryEntity) {
        dao.updateIdea(idea.copy(isPinned = !idea.isPinned, updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun deleteIdea(ideaId: Long) {
        val attachments = dao.getAttachmentsForIdeaOnce(ideaId)
        dao.deleteIdeaById(ideaId)
        attachments.forEach { attachment ->
            deleteAttachmentFilesIfUnreferenced(attachment)
        }
    }

    // =========================================================================
    // Save Anything (Universal Save Library + Optional Linked Reminders)
    // =========================================================================

    suspend fun getSavedItemById(itemId: Long): SavedItemEntity? = dao.getSavedItemById(itemId)

    suspend fun getSavedItemByLinkedTaskId(taskId: Long): SavedItemEntity? =
        dao.getSavedItemByLinkedTaskId(taskId)

    suspend fun saveSavedItemWithOptionalReminder(
        item: SavedItemEntity,
        reminderAtMillis: Long?,
        reminderMode: ReminderMode,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean
    ): Long {
        val now = System.currentTimeMillis()
        val wantsReminder = reminderAtMillis != null && reminderMode != ReminderMode.NONE

        val newLinkedTaskId: Long? = if (wantsReminder) {
            val existingTask = item.linkedTaskId?.let { dao.getTaskWithDetailsById(it)?.task }
            val reminderNotes = buildString {
                if (item.url.isNotBlank()) append(item.url.trim())
                if (item.note.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(item.note.trim())
                } else if (item.sharedText.isNotBlank() && isEmpty()) {
                    append(item.sharedText.trim())
                }
            }
            val task = TaskEntity(
                id = existingTask?.id ?: 0L,
                title = item.title.trim().ifBlank { "Saved Item" },
                notes = reminderNotes,
                dueAtMillis = reminderAtMillis,
                reminderMode = reminderMode,
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled,
                customSoundUri = existingTask?.customSoundUri,
                customSoundTitle = existingTask?.customSoundTitle,
                priority = existingTask?.priority ?: Priority.MEDIUM,
                tagsCsv = "Saved,Reminder",
                isCompleted = false,
                completedAtMillis = null,
                snoozedUntilMillis = null,
                createdAtMillis = existingTask?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
            saveTask(task, emptyList())
        } else {
            item.linkedTaskId?.let { oldTaskId ->
                deleteTask(oldTaskId)
            }
            null
        }

        val normalized = item.copy(
            title = item.title.trim().ifBlank { SaveAnythingParser.fallbackTitle(item.url, item.contentType) },
            url = item.url.trim(),
            note = item.note.trim(),
            sharedText = item.sharedText.trim(),
            categoryName = item.categoryName.trim().ifBlank { "General" },
            linkedTaskId = newLinkedTaskId,
            createdAtMillis = if (item.id == 0L) now else item.createdAtMillis,
            updatedAtMillis = now
        )

        return if (normalized.id == 0L) {
            dao.insertSavedItem(normalized)
        } else {
            dao.updateSavedItem(normalized)
            normalized.id
        }
    }

    suspend fun cancelSavedItemReminder(item: SavedItemEntity) {
        item.linkedTaskId?.let { taskId ->
            deleteTask(taskId)
        }
        dao.updateSavedItem(
            item.copy(
                linkedTaskId = null,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleSavedItemPinned(item: SavedItemEntity) {
        dao.updateSavedItem(item.copy(isPinned = !item.isPinned, updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun toggleSavedItemViewed(item: SavedItemEntity) {
        dao.updateSavedItem(item.copy(isViewed = !item.isViewed, updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun deleteSavedItem(item: SavedItemEntity, deleteLinkedReminder: Boolean) {
        if (deleteLinkedReminder && item.linkedTaskId != null) {
            deleteTask(item.linkedTaskId)
        }
        dao.deleteSavedItemById(item.id)
        item.thumbnailPath?.let { path ->
            runCatching {
                val file = File(path)
                val mediaDir = File(context.filesDir, "saved_media")
                if (file.exists() && file.canonicalPath.startsWith(mediaDir.canonicalPath)) {
                    file.delete()
                }
            }
        }
    }

    suspend fun copySavedItemToIdea(
        item: SavedItemEntity,
        removeFromSaved: Boolean = false,
        deleteLinkedReminder: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val combinedContent = buildString {
            if (item.url.isNotBlank()) append(item.url.trim())
            if (item.note.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                append(item.note.trim())
            }
            if (item.sharedText.isNotBlank() && item.sharedText.trim() != item.note.trim()) {
                if (isNotEmpty()) append("\n\n")
                append(item.sharedText.trim())
            }
        }
        val ideaId = dao.insertIdea(
            IdeaMemoryEntity(
                title = item.title.trim(),
                content = combinedContent,
                entryType = when (item.contentType) {
                    SavedContentType.QUOTE, SavedContentType.TEXT -> IdeaCategory.REMEMBER
                    SavedContentType.NOTE -> IdeaCategory.NOTE
                    else -> IdeaCategory.IDEA
                },
                folderName = item.categoryName.ifBlank { "General" },
                tagsCsv = item.tagsCsv,
                isPinned = false,
                sourceSavedItemId = item.id,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        if (removeFromSaved) {
            deleteSavedItem(item, deleteLinkedReminder = deleteLinkedReminder)
        }
        return ideaId
    }

    suspend fun copyIdeaToSavedItem(
        idea: IdeaMemoryEntity,
        removeFromIdeas: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val parsed = SaveAnythingParser.parseTextOrUrl(
            subject = idea.title,
            rawText = idea.content
        )
        val savedId = dao.insertSavedItem(
            SavedItemEntity(
                title = idea.title.trim(),
                url = parsed.url,
                note = parsed.note.ifBlank { idea.content.trim() },
                sharedText = "",
                contentType = if (parsed.url.isNotBlank()) parsed.contentType else SavedContentType.NOTE,
                categoryName = idea.folderName.ifBlank { "General" },
                tagsCsv = idea.tagsCsv,
                isPinned = false,
                isViewed = false,
                linkedTaskId = null,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        if (removeFromIdeas) {
            deleteIdea(idea.id)
        }
        return savedId
    }

    private fun notifyWidgetsChanged() {
        com.cadence.tasks.widget.TymoraWidgetUpdater.updateAllWidgetsAsync(context)
    }
}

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
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.VoiceRecordingEntity
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.preferences.UserPreferencesRepository
import com.cadence.tasks.domain.RecurrenceCalculator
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
            NotificationHelper.syncActiveTaskNotification(context, details, settings)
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
            NotificationHelper.syncActiveTaskNotification(context, details, settings)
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
        allDetails.forEach { details ->
            NotificationHelper.syncActiveTaskNotification(context, details, settings)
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

    suspend fun deleteCategory(categoryId: Long) {
        dao.deleteCategoryById(categoryId)
    }

    suspend fun deleteHistoryEntry(historyId: Long) {
        dao.deleteCompletionHistoryById(historyId)
    }

    suspend fun clearHistory() {
        dao.clearCompletionHistory()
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
        val settings = preferences.getSettingsOnce()
        NotificationHelper.restorePersistentNotificationsOnBoot(context, allTaskDetails, settings)
        notifyWidgetsChanged()
    }

    private fun notifyWidgetsChanged() {
        com.cadence.tasks.widget.TymoraWidgetUpdater.updateAllWidgetsAsync(context)
    }
}

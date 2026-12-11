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
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.domain.RecurrenceCalculator
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val context: Context,
    private val dao: CadenceDao,
    val alarmScheduler: AlarmScheduler
) {
    val tasksFlow: Flow<List<TaskWithDetails>> = dao.observeAllTasksWithDetails()
    val categoriesFlow: Flow<List<CategoryEntity>> = dao.observeAllCategories()
    val historyFlow: Flow<List<CompletionHistoryEntity>> = dao.observeCompletionHistory()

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
        return savedId
    }

    suspend fun deleteTask(taskId: Long) {
        alarmScheduler.cancelTask(taskId)
        NotificationHelper.cancelTaskNotification(context, taskId)
        dao.deleteTaskById(taskId)
    }

    suspend fun toggleSubtask(subtask: SubtaskEntity) {
        dao.updateSubtask(subtask.copy(isDone = !subtask.isDone))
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

    suspend fun rescheduleAllActiveReminders() {
        val activeTasks = dao.getActiveScheduledTasks()
        alarmScheduler.rescheduleAll(activeTasks)
    }
}

package com.cadence.tasks.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CadenceDao {

    @Transaction
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, COALESCE(snoozedUntilMillis, dueAtMillis, 9223372036854775807) ASC, id DESC")
    fun observeAllTasksWithDetails(): Flow<List<TaskWithDetails>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    fun observeTaskWithDetails(taskId: Long): Flow<TaskWithDetails?>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun getTaskWithDetailsById(taskId: Long): TaskWithDetails?

    @Transaction
    @Query("SELECT * FROM tasks ORDER BY id ASC")
    suspend fun getAllTasksWithDetailsOnce(): List<TaskWithDetails>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND reminderMode != 'NONE' AND COALESCE(snoozedUntilMillis, dueAtMillis) IS NOT NULL")
    suspend fun getActiveScheduledTasks(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    // Subtasks
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtask(subtask: SubtaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtasks(subtasks: List<SubtaskEntity>)

    @Update
    suspend fun updateSubtask(subtask: SubtaskEntity)

    @Query("DELETE FROM subtasks WHERE id = :subtaskId")
    suspend fun deleteSubtaskById(subtaskId: Long)

    @Query("DELETE FROM subtasks WHERE taskId = :taskId")
    suspend fun deleteSubtasksForTask(taskId: Long)

    @Query("UPDATE subtasks SET isDone = 0 WHERE taskId = :taskId")
    suspend fun resetSubtasksForTask(taskId: Long)

    // Categories
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :categoryId")
    suspend fun getCategoryById(categoryId: Long): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :categoryId")
    suspend fun deleteCategoryById(categoryId: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    // Completion History
    @Query("SELECT * FROM completion_history ORDER BY completedAtMillis DESC")
    fun observeCompletionHistory(): Flow<List<CompletionHistoryEntity>>

    @Query("SELECT * FROM completion_history ORDER BY completedAtMillis DESC")
    suspend fun getAllCompletionHistoryOnce(): List<CompletionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletionHistory(entry: CompletionHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletionHistories(entries: List<CompletionHistoryEntity>)

    @Query("DELETE FROM completion_history WHERE id = :historyId")
    suspend fun deleteCompletionHistoryById(historyId: Long)

    @Query("DELETE FROM completion_history")
    suspend fun clearCompletionHistory()
}

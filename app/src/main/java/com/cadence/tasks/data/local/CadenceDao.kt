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

    @Query("SELECT id FROM tasks WHERE isCompleted = 1 AND completedAtMillis IS NOT NULL AND completedAtMillis <= :cutoffMillis")
    suspend fun getExpiredCompletedTaskIds(cutoffMillis: Long): List<Long>

    @Query("DELETE FROM tasks WHERE isCompleted = 1 AND completedAtMillis IS NOT NULL AND completedAtMillis <= :cutoffMillis")
    suspend fun deleteExpiredCompletedTasks(cutoffMillis: Long): Int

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

    @Query("UPDATE tasks SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun reassignTasksCategory(oldCategoryId: Long, newCategoryId: Long?)

    @Query("SELECT COUNT(*) FROM tasks WHERE categoryId = :categoryId")
    suspend fun countTasksInCategory(categoryId: Long): Int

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

    @Query("DELETE FROM completion_history WHERE completedAtMillis <= :cutoffMillis")
    suspend fun deleteExpiredCompletionHistory(cutoffMillis: Long): Int

    @Query("DELETE FROM completion_history")
    suspend fun clearCompletionHistory()

    // People & Birthdays
    @Query("SELECT * FROM people ORDER BY name ASC")
    fun observeAllPeople(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people ORDER BY name ASC")
    suspend fun getAllPeopleOnce(): List<PersonEntity>

    @Query("SELECT * FROM people WHERE id = :personId")
    suspend fun getPersonById(personId: Long): PersonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPerson(person: PersonEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeople(people: List<PersonEntity>)

    @Update
    suspend fun updatePerson(person: PersonEntity)

    @Query("DELETE FROM people WHERE id = :personId")
    suspend fun deletePersonById(personId: Long)

    @Query("DELETE FROM people")
    suspend fun deleteAllPeople()

    // Important Events
    @Transaction
    @Query("SELECT * FROM events ORDER BY eventDateMillis ASC")
    fun observeAllEventsWithPerson(): Flow<List<EventWithPerson>>

    @Transaction
    @Query("SELECT * FROM events ORDER BY eventDateMillis ASC")
    suspend fun getAllEventsWithPersonOnce(): List<EventWithPerson>

    @Query("SELECT * FROM events ORDER BY eventDateMillis ASC")
    suspend fun getAllEventsOnce(): List<EventEntity>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :eventId")
    suspend fun getEventWithPersonById(eventId: Long): EventWithPerson?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<EventEntity>)

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :eventId")
    suspend fun deleteEventById(eventId: Long)

    @Query("DELETE FROM events")
    suspend fun deleteAllEvents()

    // Voice Recordings
    @Query("SELECT * FROM voice_recordings ORDER BY createdAtMillis DESC")
    fun observeAllVoiceRecordings(): Flow<List<VoiceRecordingEntity>>

    @Query("SELECT * FROM voice_recordings ORDER BY createdAtMillis DESC")
    suspend fun getAllVoiceRecordingsOnce(): List<VoiceRecordingEntity>

    @Query("SELECT * FROM voice_recordings WHERE id = :recordingId")
    suspend fun getVoiceRecordingById(recordingId: Long): VoiceRecordingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoiceRecording(recording: VoiceRecordingEntity): Long

    @Update
    suspend fun updateVoiceRecording(recording: VoiceRecordingEntity)

    @Query("DELETE FROM voice_recordings WHERE id = :recordingId")
    suspend fun deleteVoiceRecordingById(recordingId: Long)

    @Query("DELETE FROM voice_recordings")
    suspend fun deleteAllVoiceRecordings()

    @Query("SELECT COUNT(*) FROM ideas_memory")
    suspend fun countIdeas(): Int

    @Query("SELECT COUNT(*) FROM saved_items")
    suspend fun countSavedItems(): Int

    // Ideas & Memory (Personal Knowledge Space — no reminders/alarms)
    @Query("SELECT * FROM ideas_memory ORDER BY isPinned DESC, updatedAtMillis DESC")
    fun observeAllIdeas(): Flow<List<IdeaMemoryEntity>>

    @Query("SELECT * FROM ideas_memory ORDER BY isPinned DESC, updatedAtMillis DESC")
    suspend fun getAllIdeasOnce(): List<IdeaMemoryEntity>

    @Query("SELECT * FROM ideas_memory WHERE id = :ideaId")
    suspend fun getIdeaById(ideaId: Long): IdeaMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIdea(idea: IdeaMemoryEntity): Long

    @Update
    suspend fun updateIdea(idea: IdeaMemoryEntity)

    @Query("DELETE FROM ideas_memory WHERE id = :ideaId")
    suspend fun deleteIdeaById(ideaId: Long)

    @Query("DELETE FROM ideas_memory")
    suspend fun deleteAllIdeas()

    // Save Anything (Universal Save Library)
    @Query("SELECT * FROM saved_items ORDER BY isPinned DESC, createdAtMillis DESC")
    fun observeAllSavedItems(): Flow<List<SavedItemEntity>>

    @Query("SELECT * FROM saved_items ORDER BY isPinned DESC, createdAtMillis DESC")
    suspend fun getAllSavedItemsOnce(): List<SavedItemEntity>

    @Query("SELECT * FROM saved_items WHERE id = :itemId")
    suspend fun getSavedItemById(itemId: Long): SavedItemEntity?

    @Query("SELECT * FROM saved_items WHERE linkedTaskId = :taskId LIMIT 1")
    suspend fun getSavedItemByLinkedTaskId(taskId: Long): SavedItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedItem(item: SavedItemEntity): Long

    @Update
    suspend fun updateSavedItem(item: SavedItemEntity)

    @Query("DELETE FROM saved_items WHERE id = :itemId")
    suspend fun deleteSavedItemById(itemId: Long)

    @Query("DELETE FROM saved_items")
    suspend fun deleteAllSavedItems()

    // Idea & Memory Attachments
    @Query("SELECT * FROM idea_attachments ORDER BY createdAtMillis ASC, id ASC")
    fun observeAllIdeaAttachments(): Flow<List<IdeaAttachmentEntity>>

    @Query("SELECT * FROM idea_attachments WHERE ideaId = :ideaId ORDER BY createdAtMillis ASC, id ASC")
    fun observeAttachmentsForIdea(ideaId: Long): Flow<List<IdeaAttachmentEntity>>

    @Query("SELECT * FROM idea_attachments ORDER BY createdAtMillis ASC, id ASC")
    suspend fun getAllIdeaAttachmentsOnce(): List<IdeaAttachmentEntity>

    @Query("SELECT * FROM idea_attachments WHERE ideaId = :ideaId ORDER BY createdAtMillis ASC, id ASC")
    suspend fun getAttachmentsForIdeaOnce(ideaId: Long): List<IdeaAttachmentEntity>

    @Query("SELECT * FROM idea_attachments WHERE id = :attachmentId")
    suspend fun getIdeaAttachmentById(attachmentId: Long): IdeaAttachmentEntity?

    @Query("SELECT COUNT(*) FROM idea_attachments WHERE ideaId = :ideaId AND contentSignature = :signature")
    suspend fun countDuplicateAttachment(ideaId: Long, signature: String): Int

    @Query("SELECT COUNT(*) FROM idea_attachments WHERE localPath = :path AND id != :excludeId")
    suspend fun countOtherReferencesToLocalPath(path: String, excludeId: Long): Int

    @Query("SELECT COUNT(*) FROM idea_attachments WHERE thumbnailPath = :path AND id != :excludeId")
    suspend fun countOtherReferencesToThumbPath(path: String, excludeId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIdeaAttachment(attachment: IdeaAttachmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIdeaAttachments(attachments: List<IdeaAttachmentEntity>)

    @Query("DELETE FROM idea_attachments WHERE id = :attachmentId")
    suspend fun deleteIdeaAttachmentById(attachmentId: Long)

    @Query("DELETE FROM idea_attachments WHERE ideaId = :ideaId")
    suspend fun deleteAttachmentsForIdea(ideaId: Long)

    @Query("DELETE FROM idea_attachments")
    suspend fun deleteAllIdeaAttachments()
}


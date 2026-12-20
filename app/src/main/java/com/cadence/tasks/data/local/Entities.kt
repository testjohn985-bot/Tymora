package com.cadence.tasks.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.cadence.tasks.data.model.AttachmentType
import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.IdeaCategory
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.SavedContentType

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val colorHex: Long,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("categoryId"), Index("dueAtMillis"), Index("isCompleted")]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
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
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun tagList(): List<String> =
        tagsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun effectiveTriggerMillis(): Long? = snoozedUntilMillis ?: dueAtMillis
}

@Entity(
    tableName = "subtasks",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId")]
)
data class SubtaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val taskId: Long,
    val title: String,
    val isDone: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "completion_history",
    indices = [Index("completedAtMillis")]
)
data class CompletionHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val taskId: Long? = null,
    val title: String,
    val categoryName: String,
    val priority: Priority,
    val completedAtMillis: Long
)

data class TaskWithDetails(
    @Embedded val task: TaskEntity,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "taskId"
    )
    val subtasks: List<SubtaskEntity>
) {
    val sortedSubtasks: List<SubtaskEntity>
        get() = subtasks.sortedBy { it.sortOrder }
}

@Entity(
    tableName = "people",
    indices = [Index("name")]
)
data class PersonEntity(
    @PrimaryKey(autoGenerate = true)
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
) {
    val hasBirthday: Boolean
        get() = birthMonth != null && birthDay != null
}

@Entity(
    tableName = "events",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("eventDateMillis"), Index("personId")]
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true)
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

data class EventWithPerson(
    @Embedded val event: EventEntity,
    @Relation(
        parentColumn = "personId",
        entityColumn = "id"
    )
    val person: PersonEntity?
)

@Entity(
    tableName = "voice_recordings",
    indices = [Index("createdAtMillis")]
)
data class VoiceRecordingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val filePath: String,
    val durationMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun uriString(): String = android.net.Uri.fromFile(java.io.File(filePath)).toString()
}

@Entity(
    tableName = "ideas_memory",
    indices = [Index("isPinned"), Index("updatedAtMillis"), Index("folderName")]
)
data class IdeaMemoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val content: String = "",
    val entryType: IdeaCategory = IdeaCategory.IDEA,
    val folderName: String = "General",
    val tagsCsv: String = "",
    val isPinned: Boolean = false,
    val sourceSavedItemId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun tagList(): List<String> =
        tagsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
}

@Entity(
    tableName = "saved_items",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedTaskId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("isPinned"),
        Index("contentType"),
        Index("createdAtMillis"),
        Index("linkedTaskId")
    ]
)
data class SavedItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val url: String = "",
    val note: String = "",
    val sharedText: String = "",
    val contentType: SavedContentType = SavedContentType.OTHER,
    val categoryName: String = "General",
    val tagsCsv: String = "",
    val thumbnailPath: String? = null,
    val isPinned: Boolean = false,
    val isViewed: Boolean = false,
    val linkedTaskId: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun tagList(): List<String> =
        tagsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
}

@Entity(
    tableName = "idea_attachments",
    foreignKeys = [
        ForeignKey(
            entity = IdeaMemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["ideaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("ideaId"),
        Index("attachmentType"),
        Index(value = ["ideaId", "contentSignature"])
    ]
)
data class IdeaAttachmentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val ideaId: Long,
    val attachmentType: AttachmentType,
    val fileName: String,
    val fileExtension: String = "",
    val mimeType: String = "application/octet-stream",
    val fileSizeBytes: Long = 0L,
    val localPath: String? = null,
    val sourceUri: String? = null,
    val thumbnailPath: String? = null,
    val durationMillis: Long = 0L,
    val isManagedLocally: Boolean = true,
    val contentSignature: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)



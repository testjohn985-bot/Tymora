package com.cadence.tasks.data.local

import androidx.room.TypeConverter
import com.cadence.tasks.data.model.AttachmentType
import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.IdeaCategory
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.SavedContentType

class Converters {
    @TypeConverter
    fun fromReminderMode(value: ReminderMode): String = value.name

    @TypeConverter
    fun toReminderMode(value: String): ReminderMode =
        runCatching { ReminderMode.valueOf(value) }.getOrDefault(ReminderMode.NONE)

    @TypeConverter
    fun fromRecurrenceType(value: RecurrenceType): String = value.name

    @TypeConverter
    fun toRecurrenceType(value: String): RecurrenceType =
        runCatching { RecurrenceType.valueOf(value) }.getOrDefault(RecurrenceType.NONE)

    @TypeConverter
    fun fromPriority(value: Priority): String = value.name

    @TypeConverter
    fun toPriority(value: String): Priority =
        runCatching { Priority.valueOf(value) }.getOrDefault(Priority.MEDIUM)

    @TypeConverter
    fun fromEventType(value: EventType): String = value.name

    @TypeConverter
    fun toEventType(value: String): EventType =
        runCatching { EventType.valueOf(value) }.getOrDefault(EventType.SPECIAL_OCCASION)

    @TypeConverter
    fun fromIdeaCategory(value: IdeaCategory): String = value.name

    @TypeConverter
    fun toIdeaCategory(value: String): IdeaCategory =
        runCatching { IdeaCategory.valueOf(value) }.getOrDefault(IdeaCategory.IDEA)

    @TypeConverter
    fun fromSavedContentType(value: SavedContentType): String = value.name

    @TypeConverter
    fun toSavedContentType(value: String): SavedContentType =
        runCatching { SavedContentType.valueOf(value) }.getOrDefault(SavedContentType.OTHER)

    @TypeConverter
    fun fromAttachmentType(value: AttachmentType): String = value.name

    @TypeConverter
    fun toAttachmentType(value: String): AttachmentType =
        runCatching { AttachmentType.valueOf(value) }.getOrDefault(AttachmentType.DOCUMENT)
}

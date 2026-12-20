package com.cadence.tasks.importfeature

import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.IdeaMemoryEntity
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.IdeaCategory
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.model.SavedContentType
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.data.repository.TaskRepository
import com.cadence.tasks.domain.SaveAnythingParser
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class SmartImportSummary(
    val remindersSaved: Int = 0,
    val tasksSaved: Int = 0,
    val eventsSaved: Int = 0,
    val birthdaysSaved: Int = 0,
    val peopleSaved: Int = 0,
    val ideasSaved: Int = 0,
    val savedItemsSaved: Int = 0,
    val skippedDuplicates: Int = 0
) {
    val totalSaved: Int
        get() = remindersSaved + tasksSaved + eventsSaved + birthdaysSaved + peopleSaved + ideasSaved + savedItemsSaved
}

object SmartImportSaver {

    suspend fun saveConfirmedItems(
        candidates: List<SmartImportCandidate>,
        defaultReminderConfig: SmartImportReminderConfig,
        repository: TaskRepository,
        userSettings: UserSettings
    ): SmartImportSummary {
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        var remindersSaved = 0
        var tasksSaved = 0
        var eventsSaved = 0
        var birthdaysSaved = 0
        var peopleSaved = 0
        var ideasSaved = 0
        var savedItemsSaved = 0
        var skippedDuplicates = 0

        for (item in candidates) {
            if (!item.isSelected || item.title.isBlank()) continue
            if (item.isSkippedAsDuplicate) {
                skippedDuplicates++
                continue
            }

            val effectiveReminder = item.reminderConfig ?: defaultReminderConfig
            val leadMillis = effectiveReminder.leadMinutes().let { mins ->
                if (mins > 0) mins * 60_000L else 0L
            }
            val baseLocalTime = item.time ?: LocalTime.of(9, 0)
            val baseMillis = item.date?.atTime(baseLocalTime)?.atZone(zone)?.toInstant()?.toEpochMilli()

            when (item.selectedCategory) {
                SmartImportItemCategory.REMINDER -> {
                    val triggerMillis = if (baseMillis != null && effectiveReminder.timing != SmartImportReminderTiming.NONE) {
                        val candidateTrigger = baseMillis - leadMillis
                        if (candidateTrigger > now || baseMillis <= now) candidateTrigger else now + 60_000L
                    } else {
                        baseMillis
                    }

                    val notesWithSchedule = buildString {
                        if (item.description.isNotBlank()) append(item.description.trim())
                        if (baseMillis != null && leadMillis > 0L) {
                            if (isNotEmpty()) append("\n")
                            val formattedDate = item.date!!.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
                            val formattedTime = baseLocalTime.format(DateTimeFormatter.ofPattern("h:mm a"))
                            append("Scheduled for $formattedDate at $formattedTime")
                        }
                    }

                    val reminderMode = if (triggerMillis != null && effectiveReminder.timing != SmartImportReminderTiming.NONE) {
                        ReminderMode.NOTIFICATION
                    } else {
                        ReminderMode.NONE
                    }

                    repository.saveTask(
                        TaskEntity(
                            title = item.title.trim(),
                            notes = notesWithSchedule,
                            dueAtMillis = triggerMillis,
                            reminderMode = reminderMode,
                            soundEnabled = userSettings.defaultSoundEnabled,
                            vibrationEnabled = userSettings.defaultVibrationEnabled,
                            priority = item.priority,
                            tagsCsv = "Reminder"
                        ),
                        emptyList()
                    )
                    remindersSaved++
                }

                SmartImportItemCategory.TASK -> {
                    val wantsReminder = !item.isCompleted &&
                        baseMillis != null &&
                        effectiveReminder.timing != SmartImportReminderTiming.NONE

                    val taskReminderMode = if (wantsReminder && leadMillis == 0L) {
                        ReminderMode.NOTIFICATION
                    } else {
                        ReminderMode.NONE
                    }

                    repository.saveTask(
                        TaskEntity(
                            title = item.title.trim(),
                            notes = item.description.trim(),
                            dueAtMillis = baseMillis,
                            reminderMode = taskReminderMode,
                            soundEnabled = userSettings.defaultSoundEnabled,
                            vibrationEnabled = userSettings.defaultVibrationEnabled,
                            priority = item.priority,
                            isCompleted = item.isCompleted,
                            completedAtMillis = if (item.isCompleted) now else null
                        ),
                        emptyList()
                    )

                    // If user chose an advance reminder (e.g., 1 day before deadline), create a companion reminder alert
                    if (wantsReminder && leadMillis > 0L && baseMillis != null) {
                        val advanceTrigger = (baseMillis - leadMillis).let { trig ->
                            if (trig > now || baseMillis <= now) trig else now + 60_000L
                        }
                        val formattedDate = item.date!!.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
                        val formattedTime = baseLocalTime.format(DateTimeFormatter.ofPattern("h:mm a"))
                        repository.saveTask(
                            TaskEntity(
                                title = "Reminder: ${item.title.trim()}",
                                notes = "Due $formattedDate at $formattedTime (${effectiveReminder.describe()})",
                                dueAtMillis = advanceTrigger,
                                reminderMode = ReminderMode.NOTIFICATION,
                                soundEnabled = userSettings.defaultSoundEnabled,
                                vibrationEnabled = userSettings.defaultVibrationEnabled,
                                priority = item.priority,
                                tagsCsv = "Reminder"
                            ),
                            emptyList()
                        )
                    }
                    tasksSaved++
                }

                SmartImportItemCategory.EVENT -> {
                    val eventDate = item.date ?: java.time.LocalDate.now(zone)
                    val eventMillis = eventDate.atTime(baseLocalTime).atZone(zone).toInstant().toEpochMilli()
                    val reminderMode = if (effectiveReminder.timing == SmartImportReminderTiming.NONE) {
                        ReminderMode.NONE
                    } else {
                        ReminderMode.NOTIFICATION
                    }
                    val advanceDays = effectiveReminder.advanceDays()

                    repository.saveEvent(
                        EventEntity(
                            title = item.title.trim(),
                            eventType = item.eventType,
                            eventDateMillis = eventMillis,
                            hasTime = item.time != null,
                            description = item.description.trim(),
                            recurrenceType = if (item.eventType == EventType.ANNIVERSARY) RecurrenceType.YEARLY else RecurrenceType.NONE,
                            reminderMode = reminderMode,
                            advanceReminderDays = advanceDays,
                            soundEnabled = userSettings.defaultSoundEnabled,
                            vibrationEnabled = userSettings.defaultVibrationEnabled
                        )
                    )

                    // For sub-day custom timings (e.g., 30 minutes / 2 hours before an event), schedule a precision reminder
                    if (effectiveReminder.timing == SmartImportReminderTiming.CUSTOM &&
                        advanceDays == 0 &&
                        leadMillis > 0L
                    ) {
                        val subDayTrigger = eventMillis - leadMillis
                        if (subDayTrigger > now) {
                            repository.saveTask(
                                TaskEntity(
                                    title = "Upcoming Event: ${item.title.trim()}",
                                    notes = "${item.eventType.label} (${effectiveReminder.describe()})",
                                    dueAtMillis = subDayTrigger,
                                    reminderMode = ReminderMode.NOTIFICATION,
                                    soundEnabled = userSettings.defaultSoundEnabled,
                                    vibrationEnabled = userSettings.defaultVibrationEnabled,
                                    tagsCsv = "Reminder"
                                ),
                                emptyList()
                            )
                        }
                    }
                    eventsSaved++
                }

                SmartImportItemCategory.BIRTHDAY -> {
                    val reminderMode = if (item.date == null || effectiveReminder.timing == SmartImportReminderTiming.NONE) {
                        ReminderMode.NONE
                    } else {
                        ReminderMode.NOTIFICATION
                    }
                    repository.savePerson(
                        PersonEntity(
                            name = item.title.trim(),
                            relationship = item.relationship.ifBlank { "Friend" },
                            birthMonth = item.date?.monthValue,
                            birthDay = item.date?.dayOfMonth,
                            birthYear = item.birthYear,
                            notes = item.description.trim(),
                            giftIdeas = item.giftIdeas.trim(),
                            advanceReminderDays = effectiveReminder.advanceDays(),
                            reminderTimeHour = item.time?.hour ?: 9,
                            reminderTimeMinute = item.time?.minute ?: 0,
                            reminderMode = reminderMode
                        )
                    )
                    birthdaysSaved++
                }

                SmartImportItemCategory.PERSON -> {
                    val hasBirthday = item.date != null
                    val reminderMode = if (hasBirthday && effectiveReminder.timing != SmartImportReminderTiming.NONE) {
                        ReminderMode.NOTIFICATION
                    } else {
                        ReminderMode.NONE
                    }
                    repository.savePerson(
                        PersonEntity(
                            name = item.title.trim(),
                            relationship = item.relationship.ifBlank { "Friend" },
                            birthMonth = item.date?.monthValue,
                            birthDay = item.date?.dayOfMonth,
                            birthYear = item.birthYear,
                            notes = item.description.trim(),
                            giftIdeas = item.giftIdeas.trim(),
                            advanceReminderDays = if (hasBirthday) effectiveReminder.advanceDays() else 0,
                            reminderTimeHour = item.time?.hour ?: 9,
                            reminderTimeMinute = item.time?.minute ?: 0,
                            reminderMode = reminderMode
                        )
                    )
                    peopleSaved++
                }

                SmartImportItemCategory.IDEA -> {
                    repository.saveIdea(
                        IdeaMemoryEntity(
                            title = item.title.trim(),
                            content = item.description.trim(),
                            entryType = IdeaCategory.IDEA,
                            folderName = "Smart Import",
                            tagsCsv = "Imported"
                        )
                    )
                    ideasSaved++
                }

                SmartImportItemCategory.SAVED_ITEM -> {
                    val parsed = SaveAnythingParser.parseTextOrUrl(
                        subject = item.title.trim(),
                        rawText = item.description.trim()
                    )
                    repository.saveSavedItemWithOptionalReminder(
                        item = SavedItemEntity(
                            title = item.title.trim(),
                            url = parsed.url,
                            note = item.description.trim(),
                            contentType = if (parsed.url.isNotBlank()) parsed.contentType else SavedContentType.NOTE,
                            categoryName = "Smart Import",
                            tagsCsv = "Imported"
                        ),
                        reminderAtMillis = null,
                        reminderMode = ReminderMode.NONE,
                        soundEnabled = userSettings.defaultSoundEnabled,
                        vibrationEnabled = userSettings.defaultVibrationEnabled
                    )
                    savedItemsSaved++
                }
            }
        }

        return SmartImportSummary(
            remindersSaved = remindersSaved,
            tasksSaved = tasksSaved,
            eventsSaved = eventsSaved,
            birthdaysSaved = birthdaysSaved,
            peopleSaved = peopleSaved,
            ideasSaved = ideasSaved,
            savedItemsSaved = savedItemsSaved,
            skippedDuplicates = skippedDuplicates
        )
    }
}

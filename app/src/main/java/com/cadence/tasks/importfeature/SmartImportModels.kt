package com.cadence.tasks.importfeature

import com.cadence.tasks.data.model.EventType
import com.cadence.tasks.data.model.Priority
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

enum class SmartImportDestination(val label: String, val description: String) {
    AUTO_DETECT("Auto Detect", "Automatically classify each item"),
    REMINDER("Reminders", "Save all as scheduled reminders"),
    TASK("To-Do Lists", "Save all as tasks with deadlines"),
    EVENT("Events", "Save all as calendar events"),
    BIRTHDAY("Birthdays", "Save all as tracked birthdays"),
    PERSON("People", "Save all into People directory"),
    IDEA("Ideas", "Save all to Ideas & Memory"),
    SAVED_ITEM("Saved Items", "Save all to Saved Items library")
}

enum class SmartImportItemCategory(val label: String) {
    REMINDER("Reminder"),
    TASK("Task"),
    EVENT("Event"),
    BIRTHDAY("Birthday"),
    PERSON("Person"),
    IDEA("Idea"),
    SAVED_ITEM("Saved Item")
}

enum class SmartImportReminderTiming(val label: String, val shortLabel: String) {
    EXACT("At exact date & time", "At time"),
    ONE_DAY_BEFORE("1 day before", "1d before"),
    TWO_DAYS_BEFORE("2 days before", "2d before"),
    ONE_WEEK_BEFORE("1 week before", "1w before"),
    CUSTOM("Custom timing", "Custom"),
    NONE("No reminder", "No reminder")
}

enum class CustomReminderUnit(val label: String) {
    MINUTES("minutes before"),
    HOURS("hours before"),
    DAYS("days before")
}

enum class DuplicateResolution(val label: String) {
    SKIP("Skip duplicate"),
    IMPORT_ANYWAY("Import anyway")
}

data class SmartImportReminderConfig(
    val timing: SmartImportReminderTiming = SmartImportReminderTiming.EXACT,
    val customAmount: Int = 30,
    val customUnit: CustomReminderUnit = CustomReminderUnit.MINUTES
) {
    fun describe(): String = when (timing) {
        SmartImportReminderTiming.EXACT -> "At exact date & time"
        SmartImportReminderTiming.ONE_DAY_BEFORE -> "1 day before"
        SmartImportReminderTiming.TWO_DAYS_BEFORE -> "2 days before"
        SmartImportReminderTiming.ONE_WEEK_BEFORE -> "1 week before"
        SmartImportReminderTiming.CUSTOM -> "$customAmount ${customUnit.label}"
        SmartImportReminderTiming.NONE -> "No reminder"
    }

    fun leadMinutes(): Long = when (timing) {
        SmartImportReminderTiming.EXACT -> 0L
        SmartImportReminderTiming.ONE_DAY_BEFORE -> 24L * 60L
        SmartImportReminderTiming.TWO_DAYS_BEFORE -> 48L * 60L
        SmartImportReminderTiming.ONE_WEEK_BEFORE -> 7L * 24L * 60L
        SmartImportReminderTiming.CUSTOM -> when (customUnit) {
            CustomReminderUnit.MINUTES -> customAmount.coerceAtLeast(1).toLong()
            CustomReminderUnit.HOURS -> customAmount.coerceAtLeast(1).toLong() * 60L
            CustomReminderUnit.DAYS -> customAmount.coerceAtLeast(1).toLong() * 24L * 60L
        }
        SmartImportReminderTiming.NONE -> -1L
    }

    fun advanceDays(): Int = when (timing) {
        SmartImportReminderTiming.EXACT -> 0
        SmartImportReminderTiming.ONE_DAY_BEFORE -> 1
        SmartImportReminderTiming.TWO_DAYS_BEFORE -> 2
        SmartImportReminderTiming.ONE_WEEK_BEFORE -> 7
        SmartImportReminderTiming.CUSTOM -> when (customUnit) {
            CustomReminderUnit.DAYS -> customAmount.coerceIn(0, 365)
            CustomReminderUnit.HOURS -> (customAmount / 24).coerceIn(0, 365)
            CustomReminderUnit.MINUTES -> 0
        }
        SmartImportReminderTiming.NONE -> 0
    }
}

data class SmartImportCandidate(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val birthYear: Int? = null,
    val suggestedCategory: SmartImportItemCategory,
    val selectedCategory: SmartImportItemCategory = suggestedCategory,
    val priority: Priority = Priority.MEDIUM,
    val eventType: EventType = EventType.SPECIAL_OCCASION,
    val relationship: String = "Friend",
    val giftIdeas: String = "",
    val isCompleted: Boolean = false,
    val isSelected: Boolean = true,
    val needsReview: Boolean = false,
    val reviewReasons: List<String> = emptyList(),
    val reminderConfig: SmartImportReminderConfig? = null,
    val possibleDuplicateReason: String? = null,
    val duplicateResolution: DuplicateResolution = DuplicateResolution.SKIP,
    val sourceSnippet: String = ""
) {
    val isSkippedAsDuplicate: Boolean
        get() = possibleDuplicateReason != null && duplicateResolution == DuplicateResolution.SKIP

    val willBeImported: Boolean
        get() = isSelected && !isSkippedAsDuplicate && title.isNotBlank()
}

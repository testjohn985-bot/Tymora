package com.cadence.tasks.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ReminderMode {
    NONE,
    NOTIFICATION,
    ALARM
}

@Serializable
enum class RecurrenceType {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
    CUSTOM
}

@Serializable
enum class Priority(val level: Int, val label: String) {
    LOW(1, "Low"),
    MEDIUM(2, "Medium"),
    HIGH(3, "High"),
    URGENT(4, "Urgent")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class EventType(val label: String) {
    ANNIVERSARY("Anniversary"),
    SPECIAL_OCCASION("Special Occasion"),
    MEETING("Meeting"),
    FAMILY("Family Event"),
    MILESTONE("Personal Milestone"),
    CUSTOM("Custom Event")
}

@Serializable
enum class PersistentNotificationScope(val label: String) {
    ALL_TASKS("All tasks with reminders"),
    IMPORTANT_ONLY("Important tasks only (High / Urgent / Alarm)")
}

@Serializable
enum class PersistentNotificationBehavior(val label: String) {
    STICKY_ONGOING("Pinned until completed (ongoing)"),
    RETAIN_ON_TAP("Dismissible, stays when tapped")
}

enum class WidgetContentMode(val label: String) {
    ALL("Tasks, Reminders & Events"),
    TASKS_AND_REMINDERS("Tasks & Reminders"),
    TASKS_ONLY("Tasks Only"),
    REMINDERS_ONLY("Reminders Only"),
    BIRTHDAYS_EVENTS("Birthdays & Events"),
    MEMORY("Ideas & Saved")
}

enum class WidgetTimeScope(val label: String) {
    TODAY("Today"),
    UPCOMING("Today & Upcoming")
}

enum class WidgetThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    TRANSPARENT("Transparent")
}

enum class WidgetLayoutDensity(val label: String) {
    DETAILED("Detailed"),
    COMPACT("Compact")
}

@Serializable
enum class IdeaCategory(val label: String) {
    IDEA("Idea"),
    NOTE("Personal Note"),
    IMPORTANT_INFO("Important Info"),
    REMEMBER("To Remember"),
    PLAN("Future Plan"),
    THOUGHT("Random Thought")
}

@Serializable
enum class SavedContentType(val label: String) {
    YOUTUBE("YouTube"),
    INSTAGRAM("Instagram"),
    WEBSITE("Website"),
    IMAGE("Image"),
    TEXT("Text"),
    QUOTE("Quote"),
    NOTE("Note"),
    OTHER("Other")
}

@Serializable
enum class AttachmentType(val label: String) {
    PHOTO("Photo"),
    VIDEO("Video"),
    AUDIO("Audio"),
    DOCUMENT("Document")
}


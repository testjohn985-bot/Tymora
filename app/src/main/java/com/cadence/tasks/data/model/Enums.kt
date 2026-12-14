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

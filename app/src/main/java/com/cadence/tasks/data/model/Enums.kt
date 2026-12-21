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
enum class AppColorTheme(
    val label: String,
    val primaryPreviewHex: Long,
    val secondaryPreviewHex: Long,
    val darkPrimaryPreviewHex: Long
) {
    DEFAULT("Default Tymora", 0xFF685688, 0xFF645B71, 0xFFD0BFEB),
    BLUE("Blue", 0xFF1D4ED8, 0xFF475569, 0xFF93C5FD),
    GREEN("Green", 0xFF15803D, 0xFF4B6355, 0xFF86EFAC),
    PURPLE("Purple", 0xFF7C3AED, 0xFF6B5B85, 0xFFC4B5FD),
    PINK("Pink", 0xFFBE185D, 0xFF755264, 0xFFF9A8D4),
    ORANGE("Orange", 0xFFC2410C, 0xFF74584B, 0xFFFDBA74),
    TEAL("Teal", 0xFF0F766E, 0xFF4A6363, 0xFF5EEAD4),
    RED("Red", 0xFFB91C1C, 0xFF775656, 0xFFFCA5A5)
}

@Serializable
enum class CompletedCleanupDuration(val label: String, val retentionDays: Long?) {
    NEVER("Never automatically delete", null),
    IMMEDIATELY("Immediately after completion", 0L),
    ONE_DAY("After 1 day", 1L),
    THREE_DAYS("After 3 days", 3L),
    SEVEN_DAYS("After 7 days", 7L),
    FOURTEEN_DAYS("After 14 days", 14L),
    THIRTY_DAYS("After 30 days", 30L),
    SIXTY_DAYS("After 60 days", 60L),
    NINETY_DAYS("After 90 days", 90L);

    val retentionMillis: Long?
        get() = retentionDays?.let { it * 24L * 60L * 60L * 1000L }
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


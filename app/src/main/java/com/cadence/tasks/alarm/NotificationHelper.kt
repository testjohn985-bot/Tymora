package com.cadence.tasks.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cadence.tasks.MainActivity
import com.cadence.tasks.R
import com.cadence.tasks.data.local.EventEntity
import com.cadence.tasks.data.local.PersonEntity
import com.cadence.tasks.data.local.SavedItemEntity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.local.TaskWithDetails
import com.cadence.tasks.data.model.PersistentNotificationBehavior
import com.cadence.tasks.data.model.PersistentNotificationScope
import com.cadence.tasks.data.model.Priority
import com.cadence.tasks.data.model.RecurrenceType
import com.cadence.tasks.data.model.ReminderMode
import com.cadence.tasks.data.preferences.UserSettings
import com.cadence.tasks.domain.OccasionCalculator
import com.cadence.tasks.widget.TymoraWidgetUpdater
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object NotificationHelper {

    const val CHANNEL_REMINDER_SOUND_VIB = "cadence_reminder_sv"
    const val CHANNEL_REMINDER_SOUND_ONLY = "cadence_reminder_s"
    const val CHANNEL_REMINDER_VIB_ONLY = "cadence_reminder_v"
    const val CHANNEL_REMINDER_SILENT = "cadence_reminder_silent"
    const val CHANNEL_ALARM_RINGING = "cadence_alarm_ringing"
    const val CHANNEL_OCCASION_BIRTHDAYS = "tymora_birthdays"
    const val CHANNEL_OCCASION_EVENTS = "tymora_events"

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_SAVED_ITEM_ID = "extra_saved_item_id"
    const val EXTRA_LAUNCH_SAVED_URL = "extra_launch_saved_url"

    private const val GROUP_TASKS = "com.cadence.tasks.GROUP_TASKS"
    private const val GROUP_REMINDERS = "com.cadence.tasks.GROUP_REMINDERS"
    private const val GROUP_OCCASIONS = "com.cadence.tasks.GROUP_OCCASIONS"

    fun createNotificationChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val defaultNotificationSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notificationAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channels = listOf(
            NotificationChannel(
                CHANNEL_REMINDER_SOUND_VIB,
                "Task & Reminder Alerts (Sound & Vibration)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled task and reminder notifications with sound and vibration"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                setSound(defaultNotificationSound, notificationAudioAttrs)
            },
            NotificationChannel(
                CHANNEL_REMINDER_SOUND_ONLY,
                "Task & Reminder Alerts (Sound Only)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled task and reminder notifications with sound only"
                enableVibration(false)
                setSound(defaultNotificationSound, notificationAudioAttrs)
            },
            NotificationChannel(
                CHANNEL_REMINDER_VIB_ONLY,
                "Task & Reminder Alerts (Vibration Only)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled task and reminder notifications with vibration only"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                setSound(null, null)
            },
            NotificationChannel(
                CHANNEL_REMINDER_SILENT,
                "Task & Reminder Alerts (Silent)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Silent scheduled task notifications and quiet updates"
                enableVibration(false)
                setSound(null, null)
            },
            NotificationChannel(
                CHANNEL_OCCASION_BIRTHDAYS,
                "Birthdays & Celebrations",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Birthday reminders and advance gift alerts"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 200, 120, 200)
                setSound(defaultNotificationSound, notificationAudioAttrs)
            },
            NotificationChannel(
                CHANNEL_OCCASION_EVENTS,
                "Events & Milestones",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Important event, anniversary, and milestone reminders"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                setSound(defaultNotificationSound, notificationAudioAttrs)
            },
            NotificationChannel(
                CHANNEL_ALARM_RINGING,
                "Task Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Full-screen continuous alarms for critical tasks"
                enableVibration(false)
                setSound(null, null) // Handled continuously by AlarmForegroundService MediaPlayer
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )

        manager.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun channelIdFor(soundEnabled: Boolean, vibrationEnabled: Boolean): String {
        return when {
            soundEnabled && vibrationEnabled -> CHANNEL_REMINDER_SOUND_VIB
            soundEnabled -> CHANNEL_REMINDER_SOUND_ONLY
            vibrationEnabled -> CHANNEL_REMINDER_VIB_ONLY
            else -> CHANNEL_REMINDER_SILENT
        }
    }

    fun isGeneralReminder(task: TaskEntity): Boolean {
        return task.tagList().any { it.equals("Reminder", ignoreCase = true) }
    }

    fun isPersistentEligible(task: TaskEntity, settings: UserSettings): Boolean {
        if (!settings.persistentNotificationsEnabled) return false
        if (task.isCompleted || task.reminderMode == ReminderMode.NONE) return false
        return when (settings.persistentNotificationScope) {
            PersistentNotificationScope.ALL_TASKS -> true
            PersistentNotificationScope.IMPORTANT_ONLY -> {
                task.priority == Priority.HIGH ||
                    task.priority == Priority.URGENT ||
                    task.reminderMode == ReminderMode.ALARM
            }
        }
    }

    fun isTaskNotificationActive(context: Context, taskId: Long): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val targetId = reminderNotificationId(taskId)
        return manager.activeNotifications.any { it.id == targetId }
    }

    fun showReminderNotification(
        context: Context,
        details: TaskWithDetails,
        settings: UserSettings,
        silentUpdate: Boolean = false,
        linkedSavedItem: SavedItemEntity? = null
    ) {
        if (!hasNotificationPermission(context)) return

        val task = details.task
        val taskId = task.id
        val notifId = reminderNotificationId(taskId)
        val persistent = isPersistentEligible(task, settings)
        val ongoing = persistent && settings.persistentNotificationBehavior == PersistentNotificationBehavior.STICKY_ONGOING
        val generalReminder = isGeneralReminder(task)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TASK_ID, taskId)
            putExtra(EXTRA_TASK_ID, taskId)
            linkedSavedItem?.let {
                putExtra(EXTRA_SAVED_ITEM_ID, it.id)
                putExtra(EXTRA_LAUNCH_SAVED_URL, false)
            }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (taskId * 10 + 1).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_COMPLETE_TASK
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        val completePendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId * 10 + 2).toInt(),
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SNOOZE_TASK
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
            putExtra(ReminderReceiver.EXTRA_SNOOZE_MINUTES, settings.defaultSnoozeMinutes)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId * 10 + 3).toInt(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hasCustomSound = !task.customSoundUri.isNullOrBlank()
        val channelId = when {
            silentUpdate -> CHANNEL_REMINDER_SILENT
            hasCustomSound && task.soundEnabled -> channelIdFor(soundEnabled = false, vibrationEnabled = task.vibrationEnabled)
            else -> channelIdFor(task.soundEnabled, task.vibrationEnabled)
        }

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val triggerMillis = task.effectiveTriggerMillis()
        val dateTimeLabel = if (triggerMillis != null) {
            val zdt = Instant.ofEpochMilli(triggerMillis).atZone(zone)
            val dateStr = when (zdt.toLocalDate()) {
                today -> "Today"
                today.plusDays(1) -> "Tomorrow"
                else -> zdt.format(DateTimeFormatter.ofPattern("MMM d"))
            }
            val timeStr = zdt.format(DateTimeFormatter.ofPattern("h:mm a"))
            if (task.snoozedUntilMillis != null) "Snoozed · $dateStr, $timeStr" else "$dateStr · $timeStr"
        } else {
            "Scheduled reminder"
        }

        val typeLabel = when {
            linkedSavedItem != null -> "Saved ${linkedSavedItem.contentType.label}"
            generalReminder -> "General Reminder"
            else -> "Task Reminder"
        }
        val subText = buildString {
            append(typeLabel)
            details.category?.let { append(" · ${it.name}") }
            if (task.recurrenceType != RecurrenceType.NONE) append(" · Recurring")
            if (persistent) append(" · Pinned")
        }

        val summaryLine = buildString {
            append(dateTimeLabel)
            if (!generalReminder || task.priority != Priority.MEDIUM) {
                append(" · ${task.priority.label} priority")
            }
        }

        val checklistDone = details.subtasks.count { it.isDone }
        val checklistTotal = details.subtasks.size
        val expandedText = buildString {
            append(summaryLine)
            if (checklistTotal > 0) {
                append("\nChecklist: $checklistDone/$checklistTotal completed")
            }
            if (task.notes.isNotBlank()) {
                append("\n${task.notes.trim()}")
            }
        }

        val openSavedPendingIntent = linkedSavedItem?.let { saved ->
            val savedIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_SAVED_ITEM_ID, saved.id)
                putExtra(EXTRA_LAUNCH_SAVED_URL, saved.url.isNotBlank())
            }
            PendingIntent.getActivity(
                context,
                (taskId * 10 + 9).toInt(),
                savedIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setSubText(subText)
            .setContentTitle(task.title)
            .setContentText(
                if (task.notes.isNotBlank()) "$dateTimeLabel — ${task.notes.trim()}" else summaryLine
            )
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setPriority(
                if (task.priority == Priority.URGENT || task.priority == Priority.HIGH) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setGroup(if (generalReminder) GROUP_REMINDERS else GROUP_TASKS)
            .setAutoCancel(!persistent)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(silentUpdate)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Complete", completePendingIntent)
            .addAction(0, "Snooze ${settings.defaultSnoozeMinutes}m", snoozePendingIntent)

        if (openSavedPendingIntent != null && linkedSavedItem != null) {
            val actionLabel = if (linkedSavedItem.url.isNotBlank()) "Open Link" else "Open Saved"
            builder.addAction(0, actionLabel, openSavedPendingIntent)
        } else {
            builder.addAction(0, "Open", contentPendingIntent)
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }

    fun showReminderNotification(
        context: Context,
        task: TaskEntity,
        defaultSnoozeMinutes: Int
    ) {
        showReminderNotification(
            context = context,
            details = TaskWithDetails(task = task, category = null, subtasks = emptyList()),
            settings = UserSettings(defaultSnoozeMinutes = defaultSnoozeMinutes),
            silentUpdate = false
        )
    }

    fun syncActiveTaskNotification(
        context: Context,
        details: TaskWithDetails,
        settings: UserSettings,
        linkedSavedItem: SavedItemEntity? = null
    ) {
        if (!isTaskNotificationActive(context, details.task.id)) return
        val task = details.task
        val now = System.currentTimeMillis()
        val trigger = task.effectiveTriggerMillis()

        val shouldCancel = task.isCompleted ||
            task.reminderMode == ReminderMode.NONE ||
            (trigger != null && trigger > now + 5_000L)

        if (shouldCancel) {
            cancelTaskNotification(context, task.id)
        } else {
            showReminderNotification(
                context = context,
                details = details,
                settings = settings,
                silentUpdate = true,
                linkedSavedItem = linkedSavedItem
            )
        }
    }

    fun restorePersistentNotificationsOnBoot(
        context: Context,
        tasks: List<TaskWithDetails>,
        settings: UserSettings,
        savedItemsByTaskId: Map<Long, SavedItemEntity> = emptyMap()
    ) {
        if (!settings.persistentNotificationsEnabled || !hasNotificationPermission(context)) return
        val now = System.currentTimeMillis()
        tasks.forEach { details ->
            val task = details.task
            val trigger = task.effectiveTriggerMillis()
            if (isPersistentEligible(task, settings) && trigger != null && trigger <= now) {
                showReminderNotification(
                    context = context,
                    details = details,
                    settings = settings,
                    silentUpdate = true,
                    linkedSavedItem = savedItemsByTaskId[task.id]
                )
            }
        }
    }

    fun buildAlarmForegroundNotification(
        context: Context,
        taskId: Long,
        taskTitle: String,
        snoozeMinutes: Int,
        isOccasion: Boolean = false
    ): Notification {
        val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
            putExtra(AlarmActivity.EXTRA_TASK_ID, taskId)
            putExtra(AlarmActivity.EXTRA_TASK_TITLE, taskTitle)
            putExtra(AlarmActivity.EXTRA_IS_OCCASION, isOccasion)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            (taskId * 100 + 1).toInt(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_DISMISS_ALARM
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId * 100 + 2).toInt(),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ALARM_RINGING)
            .setSmallIcon(R.drawable.ic_notification)
            .setSubText(if (isOccasion) "Occasion Alarm" else "Task Alarm")
            .setContentTitle(if (isOccasion) "Tymora Occasion: $taskTitle" else "Tymora Alarm: $taskTitle")
            .setContentText("Tap to open, snooze, or dismiss alarm")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .addAction(0, "Dismiss", dismissPendingIntent)

        if (!isOccasion) {
            val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_SNOOZE_TASK
                putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
                putExtra(ReminderReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            }
            val snoozePendingIntent = PendingIntent.getBroadcast(
                context,
                (taskId * 100 + 3).toInt(),
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Snooze ${snoozeMinutes}m", snoozePendingIntent)
        }

        return builder.build()
    }

    fun buildVoicePlaybackNotification(
        context: Context,
        taskId: Long,
        title: String
    ): Notification {
        val stopIntent = Intent(context, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_STOP_ALARM
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            (taskId * 100 + 4).toInt(),
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_REMINDER_SILENT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Playing Voice Reminder")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .addAction(0, "Stop", stopPendingIntent)
            .build()
    }

    fun showBirthdayNotification(
        context: Context,
        person: PersonEntity,
        isAdvance: Boolean,
        daysRemaining: Long
    ) {
        if (!hasNotificationPermission(context)) return

        val notifId = birthdayNotificationId(person.id, isAdvance)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(TymoraWidgetUpdater.EXTRA_OPEN_TAB, "people")
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (person.id * 10 + 7).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (!person.customSoundUri.isNullOrBlank()) {
            CHANNEL_REMINDER_VIB_ONLY
        } else {
            CHANNEL_OCCASION_BIRTHDAYS
        }

        val zone = ZoneId.systemDefault()
        val nextDate = if (person.birthMonth != null && person.birthDay != null) {
            OccasionCalculator.nextBirthdayDate(person.birthMonth, person.birthDay, LocalDate.now(zone))
        } else LocalDate.now(zone)
        val dateText = nextDate.format(DateTimeFormatter.ofPattern("MMM d"))
        val timeText = String.format("%d:%02d %s",
            when {
                person.reminderTimeHour == 0 -> 12
                person.reminderTimeHour > 12 -> person.reminderTimeHour - 12
                else -> person.reminderTimeHour
            },
            person.reminderTimeMinute,
            if (person.reminderTimeHour >= 12) "PM" else "AM"
        )

        val title = if (isAdvance) {
            "🎂 Upcoming Birthday: ${person.name}"
        } else {
            "🎉 Today is ${person.name}'s Birthday!"
        }

        val turningAge = if (person.birthYear != null) {
            OccasionCalculator.turningAge(person.birthYear, nextDate)
        } else null
        val ageInfo = if (turningAge != null) "Turning $turningAge · " else ""

        val subtitle = if (isAdvance) {
            "${ageInfo}${person.relationship} · $dateText (in $daysRemaining days)"
        } else {
            "${ageInfo}${person.relationship} · $dateText · $timeText"
        }

        val fullBody = buildString {
            append(subtitle)
            if (person.giftIdeas.isNotBlank()) {
                append("\n🎁 Gift ideas: ${person.giftIdeas}")
            }
            if (person.notes.isNotBlank()) {
                append("\n📝 ${person.notes}")
            }
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setSubText("Birthday")
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setGroup(GROUP_OCCASIONS)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Open People", contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    fun showEventNotification(
        context: Context,
        event: EventEntity,
        personName: String?,
        isAdvance: Boolean,
        daysRemaining: Long
    ) {
        if (!hasNotificationPermission(context)) return

        val notifId = eventNotificationId(event.id, isAdvance)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(TymoraWidgetUpdater.EXTRA_OPEN_TAB, "people")
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (event.id * 10 + 8).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (!event.customSoundUri.isNullOrBlank() && event.soundEnabled) {
            channelIdFor(soundEnabled = false, vibrationEnabled = event.vibrationEnabled)
        } else if (event.soundEnabled && event.vibrationEnabled) {
            CHANNEL_OCCASION_EVENTS
        } else {
            channelIdFor(event.soundEnabled, event.vibrationEnabled)
        }

        val zone = ZoneId.systemDefault()
        val origDate = Instant.ofEpochMilli(event.eventDateMillis).atZone(zone).toLocalDate()
        val nextDate = OccasionCalculator.nextEventDate(origDate, event.recurrenceType)
        val dateStr = nextDate.format(DateTimeFormatter.ofPattern("MMM d"))
        val timeStr = if (event.hasTime) {
            Instant.ofEpochMilli(event.eventDateMillis).atZone(zone).toLocalTime()
                .format(DateTimeFormatter.ofPattern("h:mm a"))
        } else {
            "All day"
        }

        val title = if (isAdvance) {
            "📅 Upcoming: ${event.title} (in $daysRemaining days)"
        } else {
            "✨ Today: ${event.title}"
        }

        val subtitle = buildString {
            append(event.eventType.label)
            if (!personName.isNullOrBlank()) {
                append(" · With $personName")
            }
            append(" · $dateStr · $timeStr")
        }

        val body = if (event.description.isNotBlank()) {
            "$subtitle\n${event.description}"
        } else subtitle

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setSubText("Event · ${event.eventType.label}")
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setGroup(GROUP_OCCASIONS)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Open Events", contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    fun cancelTaskNotification(context: Context, taskId: Long) {
        NotificationManagerCompat.from(context).cancel(reminderNotificationId(taskId))
        NotificationManagerCompat.from(context).cancel(alarmNotificationId(taskId))
    }

    fun cancelBirthdayNotification(context: Context, personId: Long) {
        NotificationManagerCompat.from(context).cancel(birthdayNotificationId(personId, false))
        NotificationManagerCompat.from(context).cancel(birthdayNotificationId(personId, true))
    }

    fun cancelEventNotification(context: Context, eventId: Long) {
        NotificationManagerCompat.from(context).cancel(eventNotificationId(eventId, false))
        NotificationManagerCompat.from(context).cancel(eventNotificationId(eventId, true))
    }

    fun reminderNotificationId(taskId: Long): Int = (10_000 + taskId).toInt()
    fun alarmNotificationId(taskId: Long): Int = (50_000 + taskId).toInt()
    fun birthdayNotificationId(personId: Long, isAdvance: Boolean): Int =
        if (isAdvance) (75_000 + personId).toInt() else (70_000 + personId).toInt()

    fun eventNotificationId(eventId: Long, isAdvance: Boolean): Int =
        if (isAdvance) (85_000 + eventId).toInt() else (80_000 + eventId).toInt()
}

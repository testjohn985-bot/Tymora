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
import com.cadence.tasks.data.local.TaskEntity

object NotificationHelper {

    const val CHANNEL_REMINDER_SOUND_VIB = "cadence_reminder_sv"
    const val CHANNEL_REMINDER_SOUND_ONLY = "cadence_reminder_s"
    const val CHANNEL_REMINDER_VIB_ONLY = "cadence_reminder_v"
    const val CHANNEL_REMINDER_SILENT = "cadence_reminder_silent"
    const val CHANNEL_ALARM_RINGING = "cadence_alarm_ringing"

    const val EXTRA_TASK_ID = "extra_task_id"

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
                "Task Reminders (Sound & Vibration)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled task notifications with sound and vibration"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                setSound(defaultNotificationSound, notificationAudioAttrs)
            },
            NotificationChannel(
                CHANNEL_REMINDER_SOUND_ONLY,
                "Task Reminders (Sound Only)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled task notifications with sound only"
                enableVibration(false)
                setSound(defaultNotificationSound, notificationAudioAttrs)
            },
            NotificationChannel(
                CHANNEL_REMINDER_VIB_ONLY,
                "Task Reminders (Vibration Only)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled task notifications with vibration only"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 150, 250)
                setSound(null, null)
            },
            NotificationChannel(
                CHANNEL_REMINDER_SILENT,
                "Task Reminders (Silent)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Silent scheduled task notifications"
                enableVibration(false)
                setSound(null, null)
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

    fun showReminderNotification(
        context: Context,
        task: TaskEntity,
        defaultSnoozeMinutes: Int
    ) {
        if (!hasNotificationPermission(context)) return

        val taskId = task.id
        val notifId = reminderNotificationId(taskId)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_TASK_ID, taskId)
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
            putExtra(ReminderReceiver.EXTRA_SNOOZE_MINUTES, defaultSnoozeMinutes)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId * 10 + 3).toInt(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_DISMISS_REMINDER
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            (taskId * 10 + 4).toInt(),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hasCustomSound = !task.customSoundUri.isNullOrBlank()
        val channelId = if (hasCustomSound && task.soundEnabled) {
            channelIdFor(soundEnabled = false, vibrationEnabled = task.vibrationEnabled)
        } else {
            channelIdFor(task.soundEnabled, task.vibrationEnabled)
        }
        val bodyText = task.notes.ifBlank { "Priority: ${task.priority.label}" }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(task.title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Complete", completePendingIntent)
            .addAction(0, "Snooze ${defaultSnoozeMinutes}m", snoozePendingIntent)
            .addAction(0, "Dismiss", dismissPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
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
            .setContentTitle(if (isOccasion) "Tymora Occasion: $taskTitle" else "Tymora Alarm: $taskTitle")
            .setContentText("Tap to open or dismiss alarm")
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
        person: com.cadence.tasks.data.local.PersonEntity,
        isAdvance: Boolean,
        daysRemaining: Long
    ) {
        if (!hasNotificationPermission(context)) return

        val notifId = birthdayNotificationId(person.id, isAdvance)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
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
            CHANNEL_REMINDER_SOUND_VIB
        }
        val title = if (isAdvance) {
            "🎂 Upcoming Birthday: ${person.name}"
        } else {
            "🎉 Today is ${person.name}'s Birthday!"
        }

        val ageInfo = if (person.birthYear != null && person.birthMonth != null && person.birthDay != null) {
            val nextDate = com.cadence.tasks.domain.OccasionCalculator.nextBirthdayDate(person.birthMonth, person.birthDay)
            val turningAge = com.cadence.tasks.domain.OccasionCalculator.turningAge(person.birthYear, nextDate)
            if (turningAge != null) "Turning $turningAge · " else ""
        } else ""

        val subtitle = if (isAdvance) {
            "${ageInfo}${person.relationship} · In $daysRemaining days"
        } else {
            "${ageInfo}${person.relationship}"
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
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    fun showEventNotification(
        context: Context,
        event: com.cadence.tasks.data.local.EventEntity,
        personName: String?,
        isAdvance: Boolean,
        daysRemaining: Long
    ) {
        if (!hasNotificationPermission(context)) return

        val notifId = eventNotificationId(event.id, isAdvance)
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (event.id * 10 + 8).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (!event.customSoundUri.isNullOrBlank() && event.soundEnabled) {
            channelIdFor(soundEnabled = false, vibrationEnabled = event.vibrationEnabled)
        } else {
            channelIdFor(event.soundEnabled, event.vibrationEnabled)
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
        }

        val body = if (event.description.isNotBlank()) {
            "$subtitle\n${event.description}"
        } else subtitle

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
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
    fun birthdayNotificationId(personId: Long, isAdvance: Boolean): Int = if (isAdvance) (75_000 + personId).toInt() else (70_000 + personId).toInt()
    fun eventNotificationId(eventId: Long, isAdvance: Boolean): Int = if (isAdvance) (85_000 + eventId).toInt() else (80_000 + eventId).toInt()
}

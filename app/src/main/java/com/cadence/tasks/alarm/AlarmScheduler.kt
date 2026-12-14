package com.cadence.tasks.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.cadence.tasks.MainActivity
import com.cadence.tasks.data.local.TaskEntity
import com.cadence.tasks.data.model.ReminderMode

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleTask(task: TaskEntity) {
        cancelTask(task.id)
        if (task.isCompleted || task.reminderMode == ReminderMode.NONE) return
        val triggerAtMillis = task.effectiveTriggerMillis() ?: return
        val now = System.currentTimeMillis()
        if (triggerAtMillis <= now - 5_000L) return

        val triggerIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderReceiver.EXTRA_TASK_ID, task.id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            task.id.toInt(),
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val safeTrigger = maxOf(triggerAtMillis, now + 500L)

        try {
            when (task.reminderMode) {
                ReminderMode.ALARM -> {
                    val showAppIntent = PendingIntent.getActivity(
                        context,
                        (task.id + 100_000).toInt(),
                        Intent(context, MainActivity::class.java).apply {
                            putExtra(NotificationHelper.EXTRA_TASK_ID, task.id)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    if (canScheduleExactAlarms()) {
                        alarmManager.setAlarmClock(
                            AlarmManager.AlarmClockInfo(safeTrigger, showAppIntent),
                            pendingIntent
                        )
                    } else {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            safeTrigger,
                            pendingIntent
                        )
                    }
                }
                ReminderMode.NOTIFICATION -> {
                    if (canScheduleExactAlarms()) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            safeTrigger,
                            pendingIntent
                        )
                    } else {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            safeTrigger,
                            pendingIntent
                        )
                    }
                }
                ReminderMode.NONE -> Unit
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                safeTrigger,
                pendingIntent
            )
        }
    }

    fun cancelTask(taskId: Long) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun rescheduleAll(
        tasks: List<TaskEntity>,
        people: List<com.cadence.tasks.data.local.PersonEntity> = emptyList(),
        events: List<com.cadence.tasks.data.local.EventEntity> = emptyList()
    ) {
        tasks.forEach { scheduleTask(it) }
        people.forEach { schedulePersonBirthday(it) }
        events.forEach { scheduleEvent(it) }
    }

    fun schedulePersonBirthday(person: com.cadence.tasks.data.local.PersonEntity) {
        cancelPersonBirthday(person.id)
        if (!person.hasBirthday || person.birthMonth == null || person.birthDay == null) return
        if (person.reminderMode == ReminderMode.NONE) return

        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val nextDate = com.cadence.tasks.domain.OccasionCalculator.nextBirthdayDate(person.birthMonth, person.birthDay, today)
        val now = System.currentTimeMillis()

        // 1. On-day reminder
        val onDayDateTime = nextDate.atTime(person.reminderTimeHour, person.reminderTimeMinute)
        val onDayMillis = onDayDateTime.atZone(zone).toInstant().toEpochMilli()
        if (onDayMillis > now) {
            scheduleBirthdayAlarm(person.id, onDayMillis, isAdvance = false, mode = person.reminderMode)
        }

        // 2. Advance reminder
        if (person.advanceReminderDays > 0) {
            val advanceDate = nextDate.minusDays(person.advanceReminderDays.toLong())
            val advanceDateTime = advanceDate.atTime(person.reminderTimeHour, person.reminderTimeMinute)
            val advanceMillis = advanceDateTime.atZone(zone).toInstant().toEpochMilli()
            if (advanceMillis > now) {
                scheduleBirthdayAlarm(person.id, advanceMillis, isAdvance = true, mode = person.reminderMode)
            }
        }
    }

    private fun scheduleBirthdayAlarm(personId: Long, triggerMillis: Long, isAdvance: Boolean, mode: ReminderMode) {
        val requestCode = if (isAdvance) (220_000 + personId).toInt() else (200_000 + personId).toInt()
        val triggerIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_BIRTHDAY
            putExtra(ReminderReceiver.EXTRA_PERSON_ID, personId)
            putExtra(ReminderReceiver.EXTRA_IS_ADVANCE, isAdvance)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val safeTrigger = maxOf(triggerMillis, System.currentTimeMillis() + 500L)
        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
        }
    }

    fun cancelPersonBirthday(personId: Long) {
        val onDayIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_BIRTHDAY
        }
        val p1 = PendingIntent.getBroadcast(
            context,
            (200_000 + personId).toInt(),
            onDayIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (p1 != null) {
            alarmManager.cancel(p1)
            p1.cancel()
        }

        val p2 = PendingIntent.getBroadcast(
            context,
            (220_000 + personId).toInt(),
            onDayIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (p2 != null) {
            alarmManager.cancel(p2)
            p2.cancel()
        }
    }

    fun scheduleEvent(event: com.cadence.tasks.data.local.EventEntity) {
        cancelEvent(event.id)
        if (event.reminderMode == ReminderMode.NONE) return

        val zone = java.time.ZoneId.systemDefault()
        val eventInstant = java.time.Instant.ofEpochMilli(event.eventDateMillis)
        val originalDate = eventInstant.atZone(zone).toLocalDate()
        val nextDate = com.cadence.tasks.domain.OccasionCalculator.nextEventDate(
            eventDate = originalDate,
            recurrenceType = event.recurrenceType
        )

        val localTime = if (event.hasTime) {
            eventInstant.atZone(zone).toLocalTime()
        } else {
            java.time.LocalTime.of(9, 0)
        }

        val now = System.currentTimeMillis()
        val onDayMillis = nextDate.atTime(localTime).atZone(zone).toInstant().toEpochMilli()
        if (onDayMillis > now) {
            scheduleEventAlarm(event.id, onDayMillis, isAdvance = false, mode = event.reminderMode)
        }

        if (event.advanceReminderDays > 0) {
            val advanceDate = nextDate.minusDays(event.advanceReminderDays.toLong())
            val advanceMillis = advanceDate.atTime(localTime).atZone(zone).toInstant().toEpochMilli()
            if (advanceMillis > now) {
                scheduleEventAlarm(event.id, advanceMillis, isAdvance = true, mode = event.reminderMode)
            }
        }
    }

    private fun scheduleEventAlarm(eventId: Long, triggerMillis: Long, isAdvance: Boolean, mode: ReminderMode) {
        val requestCode = if (isAdvance) (320_000 + eventId).toInt() else (300_000 + eventId).toInt()
        val triggerIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_EVENT
            putExtra(ReminderReceiver.EXTRA_EVENT_ID, eventId)
            putExtra(ReminderReceiver.EXTRA_IS_ADVANCE, isAdvance)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val safeTrigger = maxOf(triggerMillis, System.currentTimeMillis() + 500L)
        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
        }
    }

    fun cancelEvent(eventId: Long) {
        val eventIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_EVENT
        }
        val p1 = PendingIntent.getBroadcast(
            context,
            (300_000 + eventId).toInt(),
            eventIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (p1 != null) {
            alarmManager.cancel(p1)
            p1.cancel()
        }

        val p2 = PendingIntent.getBroadcast(
            context,
            (320_000 + eventId).toInt(),
            eventIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (p2 != null) {
            alarmManager.cancel(p2)
            p2.cancel()
        }
    }
}

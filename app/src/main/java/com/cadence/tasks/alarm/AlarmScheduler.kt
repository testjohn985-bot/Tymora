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

    fun rescheduleAll(tasks: List<TaskEntity>) {
        tasks.forEach { scheduleTask(it) }
    }
}

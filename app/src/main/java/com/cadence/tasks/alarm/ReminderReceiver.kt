package com.cadence.tasks.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.cadence.tasks.CadenceApplication
import com.cadence.tasks.data.model.ReminderMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return

        val pendingResult = goAsync()
        val app = context.applicationContext as CadenceApplication
        val repository = app.container.repository
        val preferences = app.container.preferences

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_TRIGGER_REMINDER -> {
                        val details = repository.getTaskByIdOnce(taskId) ?: return@launch
                        val task = details.task
                        if (task.isCompleted || task.reminderMode == ReminderMode.NONE) return@launch

                        val settings = preferences.getSettingsOnce()
                        when (task.reminderMode) {
                            ReminderMode.NOTIFICATION -> {
                                NotificationHelper.showReminderNotification(
                                    context = context,
                                    task = task,
                                    defaultSnoozeMinutes = settings.defaultSnoozeMinutes
                                )
                            }
                            ReminderMode.ALARM -> {
                                val effectiveSoundUri = task.customSoundUri ?: settings.defaultAlarmSoundUri
                                val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                                    this.action = AlarmForegroundService.ACTION_START_ALARM
                                    putExtra(AlarmForegroundService.EXTRA_TASK_ID, task.id)
                                    putExtra(AlarmForegroundService.EXTRA_TASK_TITLE, task.title)
                                    putExtra(AlarmForegroundService.EXTRA_SOUND_ENABLED, task.soundEnabled)
                                    putExtra(AlarmForegroundService.EXTRA_VIBRATION_ENABLED, task.vibrationEnabled)
                                    putExtra(AlarmForegroundService.EXTRA_SNOOZE_MINUTES, settings.defaultSnoozeMinutes)
                                    putExtra(AlarmForegroundService.EXTRA_CUSTOM_SOUND_URI, effectiveSoundUri)
                                }
                                ContextCompat.startForegroundService(context, serviceIntent)
                            }
                            ReminderMode.NONE -> Unit
                        }
                    }
                    ACTION_COMPLETE_TASK -> {
                        AlarmForegroundService.stop(context)
                        NotificationHelper.cancelTaskNotification(context, taskId)
                        repository.completeTask(taskId)
                    }
                    ACTION_SNOOZE_TASK -> {
                        val minutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 10)
                        AlarmForegroundService.stop(context)
                        NotificationHelper.cancelTaskNotification(context, taskId)
                        repository.snoozeTask(taskId, minutes)
                    }
                    ACTION_DISMISS_REMINDER -> {
                        NotificationHelper.cancelTaskNotification(context, taskId)
                    }
                    ACTION_DISMISS_ALARM -> {
                        AlarmForegroundService.stop(context)
                        NotificationHelper.cancelTaskNotification(context, taskId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.cadence.tasks.ACTION_TRIGGER_REMINDER"
        const val ACTION_COMPLETE_TASK = "com.cadence.tasks.ACTION_COMPLETE_TASK"
        const val ACTION_SNOOZE_TASK = "com.cadence.tasks.ACTION_SNOOZE_TASK"
        const val ACTION_DISMISS_REMINDER = "com.cadence.tasks.ACTION_DISMISS_REMINDER"
        const val ACTION_DISMISS_ALARM = "com.cadence.tasks.ACTION_DISMISS_ALARM"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}

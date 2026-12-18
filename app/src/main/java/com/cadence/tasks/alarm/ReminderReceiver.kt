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
        if (taskId <= 0L && action != ACTION_TRIGGER_BIRTHDAY && action != ACTION_TRIGGER_EVENT) return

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
                        val linkedSavedItem = repository.getSavedItemByLinkedTaskId(task.id)
                        when (task.reminderMode) {
                            ReminderMode.NOTIFICATION -> {
                                NotificationHelper.showReminderNotification(
                                    context = context,
                                    details = details,
                                    settings = settings,
                                    silentUpdate = false,
                                    linkedSavedItem = linkedSavedItem
                                )
                                if (task.soundEnabled && !task.customSoundUri.isNullOrBlank()) {
                                    val voiceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                                        this.action = AlarmForegroundService.ACTION_PLAY_VOICE_ONCE
                                        putExtra(AlarmForegroundService.EXTRA_TASK_ID, task.id)
                                        putExtra(AlarmForegroundService.EXTRA_TASK_TITLE, task.title)
                                        putExtra(AlarmForegroundService.EXTRA_SOUND_ENABLED, true)
                                        putExtra(AlarmForegroundService.EXTRA_VIBRATION_ENABLED, false)
                                        putExtra(AlarmForegroundService.EXTRA_CUSTOM_SOUND_URI, task.customSoundUri)
                                    }
                                    ContextCompat.startForegroundService(context, voiceIntent)
                                }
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
                                    putExtra(AlarmForegroundService.EXTRA_IS_OCCASION, false)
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
                        AlarmForegroundService.stop(context)
                        NotificationHelper.cancelTaskNotification(context, taskId)
                    }
                    ACTION_DISMISS_ALARM -> {
                        AlarmForegroundService.stop(context)
                        NotificationHelper.cancelTaskNotification(context, taskId)
                    }
                    ACTION_TRIGGER_BIRTHDAY -> {
                        val personId = intent.getLongExtra(EXTRA_PERSON_ID, -1L)
                        val isAdvance = intent.getBooleanExtra(EXTRA_IS_ADVANCE, false)
                        if (personId > 0L) {
                            val person = repository.getPersonById(personId) ?: return@launch
                            if (person.reminderMode == ReminderMode.NONE) return@launch
                            val daysRemaining = if (isAdvance) person.advanceReminderDays.toLong() else 0L
                            val settings = preferences.getSettingsOnce()
                            val title = if (isAdvance) "Upcoming: ${person.name}'s Birthday" else "Today: ${person.name}'s Birthday!"
                            if (person.reminderMode == ReminderMode.ALARM) {
                                val effectiveSoundUri = person.customSoundUri ?: settings.defaultAlarmSoundUri
                                val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                                    this.action = AlarmForegroundService.ACTION_START_ALARM
                                    putExtra(AlarmForegroundService.EXTRA_TASK_ID, 70_000L + person.id)
                                    putExtra(AlarmForegroundService.EXTRA_TASK_TITLE, title)
                                    putExtra(AlarmForegroundService.EXTRA_SOUND_ENABLED, true)
                                    putExtra(AlarmForegroundService.EXTRA_VIBRATION_ENABLED, true)
                                    putExtra(AlarmForegroundService.EXTRA_SNOOZE_MINUTES, settings.defaultSnoozeMinutes)
                                    putExtra(AlarmForegroundService.EXTRA_CUSTOM_SOUND_URI, effectiveSoundUri)
                                    putExtra(AlarmForegroundService.EXTRA_IS_OCCASION, true)
                                }
                                ContextCompat.startForegroundService(context, serviceIntent)
                            } else {
                                NotificationHelper.showBirthdayNotification(context, person, isAdvance, daysRemaining)
                                if (!person.customSoundUri.isNullOrBlank()) {
                                    val voiceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                                        this.action = AlarmForegroundService.ACTION_PLAY_VOICE_ONCE
                                        putExtra(AlarmForegroundService.EXTRA_TASK_ID, 70_000L + person.id)
                                        putExtra(AlarmForegroundService.EXTRA_TASK_TITLE, title)
                                        putExtra(AlarmForegroundService.EXTRA_SOUND_ENABLED, true)
                                        putExtra(AlarmForegroundService.EXTRA_VIBRATION_ENABLED, false)
                                        putExtra(AlarmForegroundService.EXTRA_CUSTOM_SOUND_URI, person.customSoundUri)
                                    }
                                    ContextCompat.startForegroundService(context, voiceIntent)
                                }
                            }
                            // Reschedule for next year or next advance occurrence
                            app.container.alarmScheduler.schedulePersonBirthday(person)
                        }
                    }
                    ACTION_TRIGGER_EVENT -> {
                        val eventId = intent.getLongExtra(EXTRA_EVENT_ID, -1L)
                        val isAdvance = intent.getBooleanExtra(EXTRA_IS_ADVANCE, false)
                        if (eventId > 0L) {
                            val eventWithPerson = repository.getEventWithPersonById(eventId) ?: return@launch
                            val event = eventWithPerson.event
                            if (event.reminderMode == ReminderMode.NONE) return@launch
                            val daysRemaining = if (isAdvance) event.advanceReminderDays.toLong() else 0L
                            val settings = preferences.getSettingsOnce()
                            val title = if (isAdvance) "Upcoming: ${event.title}" else "Today: ${event.title}"
                            if (event.reminderMode == ReminderMode.ALARM) {
                                val effectiveSoundUri = event.customSoundUri ?: settings.defaultAlarmSoundUri
                                val serviceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                                    this.action = AlarmForegroundService.ACTION_START_ALARM
                                    putExtra(AlarmForegroundService.EXTRA_TASK_ID, 80_000L + event.id)
                                    putExtra(AlarmForegroundService.EXTRA_TASK_TITLE, title)
                                    putExtra(AlarmForegroundService.EXTRA_SOUND_ENABLED, event.soundEnabled)
                                    putExtra(AlarmForegroundService.EXTRA_VIBRATION_ENABLED, event.vibrationEnabled)
                                    putExtra(AlarmForegroundService.EXTRA_SNOOZE_MINUTES, settings.defaultSnoozeMinutes)
                                    putExtra(AlarmForegroundService.EXTRA_CUSTOM_SOUND_URI, effectiveSoundUri)
                                    putExtra(AlarmForegroundService.EXTRA_IS_OCCASION, true)
                                }
                                ContextCompat.startForegroundService(context, serviceIntent)
                            } else {
                                NotificationHelper.showEventNotification(context, event, eventWithPerson.person?.name, isAdvance, daysRemaining)
                                if (event.soundEnabled && !event.customSoundUri.isNullOrBlank()) {
                                    val voiceIntent = Intent(context, AlarmForegroundService::class.java).apply {
                                        this.action = AlarmForegroundService.ACTION_PLAY_VOICE_ONCE
                                        putExtra(AlarmForegroundService.EXTRA_TASK_ID, 80_000L + event.id)
                                        putExtra(AlarmForegroundService.EXTRA_TASK_TITLE, title)
                                        putExtra(AlarmForegroundService.EXTRA_SOUND_ENABLED, true)
                                        putExtra(AlarmForegroundService.EXTRA_VIBRATION_ENABLED, false)
                                        putExtra(AlarmForegroundService.EXTRA_CUSTOM_SOUND_URI, event.customSoundUri)
                                    }
                                    ContextCompat.startForegroundService(context, voiceIntent)
                                }
                            }
                            if (event.recurrenceType != com.cadence.tasks.data.model.RecurrenceType.NONE) {
                                app.container.alarmScheduler.scheduleEvent(event)
                            }
                        }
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
        const val ACTION_TRIGGER_BIRTHDAY = "com.cadence.tasks.ACTION_TRIGGER_BIRTHDAY"
        const val ACTION_TRIGGER_EVENT = "com.cadence.tasks.ACTION_TRIGGER_EVENT"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_PERSON_ID = "extra_person_id"
        const val EXTRA_EVENT_ID = "extra_event_id"
        const val EXTRA_IS_ADVANCE = "extra_is_advance"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}

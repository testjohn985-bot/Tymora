# Tymora — Native Android Task & Reminder App

Tymora ("Remember. Plan. Do.") is an offline-first personal task manager and reminder app written in **Kotlin** and **Jetpack Compose (Material 3)**.

## Features

- **Tasks & Checklists**: To-do lists, multi-line notes, subtasks with progress indicators, priorities, custom categories, and tags.
- **Three Task Modes**:
  1. **Task Only**: No scheduled reminder.
  2. **Notification**: Scheduled Android notification (`AlarmManager`) with configurable sound and vibration, plus Complete / Snooze / Dismiss notification actions.
  3. **Alarm**: Full-screen alarm over lock screen (`AlarmForegroundService` + `AlarmActivity`) that rings continuously until dismissed, completed, or snoozed.
- **Personalized Alarm Sounds**: Choose any audio/MP3 file from your phone or any system alarm tone, both as an app default in Settings and per task, with live preview.
- **Recurring Tasks**: Daily, Weekly, Monthly, and Custom intervals or selected weekdays.
- **Snooze**: 5, 10, 15, 30 minutes, or any custom duration (1–240 minutes).
- **Calendar**: Month, Week, and Day views.
- **Progress Dashboard**: Daily completion bar, streak counter, 7-day activity chart, category breakdown, and completed history.
- **Offline Storage & Backup**: Local Room SQLite database with JSON export and restore.
- **Reboot Recovery**: `BootReceiver` automatically reschedules active reminders and alarms after device restart or timezone changes.

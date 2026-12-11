# Cadence — Native Android Task & Reminder App

Cadence is an offline-first personal task manager and reminder app written in **Kotlin** and **Jetpack Compose (Material 3)**.

## What is included

- **Tasks & Checklists**: To-do lists, multi-line notes, subtasks with progress indicators, priorities, custom categories, and tags.
- **Three Task Modes**:
  1. **Task Only**: No scheduled reminder.
  2. **Notification**: Scheduled Android notification (`AlarmManager`) with configurable sound and vibration, plus Complete / Snooze / Dismiss notification actions.
  3. **Alarm**: Full-screen alarm over lock screen (`AlarmForegroundService` + `AlarmActivity`) that rings continuously until dismissed, completed, or snoozed.
- **Recurring Tasks**: Daily, Weekly, Monthly, and Custom intervals or selected weekdays.
- **Snooze**: 5, 10, 15, 30 minutes, or any custom duration (1–240 minutes).
- **Calendar**: Month, Week, and Day views.
- **Progress Dashboard**: Daily completion bar, streak counter, 7-day activity chart, category breakdown, and completed history.
- **Offline Storage & Backup**: Local Room SQLite database with JSON export and restore.
- **Reboot Recovery**: `BootReceiver` automatically reschedules active reminders and alarms after device restart or timezone changes.

## Building the APK automatically on GitHub

This repository includes `.github/workflows/build-apk.yml`, which automatically builds `app-debug.apk` on GitHub's cloud servers using JDK 17, Android SDK, and Gradle 8.10.2.

# Tymora — Native Android Task, Reminder & Smart Import App

**Tymora** (*"Remember. Plan. Do."*) is a privacy-first, 100% offline personal planner, reminder, occasion tracker, and alarm app built in **Kotlin** and **Jetpack Compose (Material 3)**.

> **Latest Release:** `v2.1.0` (`Tymora-v2.1.0.apk`) — updates in place over previous versions while preserving all saved tasks, checklists, people, birthdays, events, voice recordings, ideas, and saved items.

---

## Complete Feature Overview (v1.0.0 → v2.1.0)

### 1. Ideas & Memory — Personal Knowledge Space *(v2.1.0)*
- **Personal Memory Notebook**: Capture **Ideas**, **Personal Notes**, **Important Information**, **Things to Remember**, **Early Plans**, and **Random Thoughts** without automatically creating tasks, reminders, or alarms.
- **Organise & Search**: Group entries in custom **Folders** and **Tags**, pin important entries, use the top Quick Capture bar, and search instantly across titles, notes, folders, and tags.
- **Manual Conversions Only**: Copy or move an entry to **Save Anything**, or convert an idea into a **Task / Reminder** only when you explicitly choose to.

### 2. Save Anything — Universal "Save for Later" Library *(v2.1.0)*
- **Share Sheet & Manual Input**: Save links from **YouTube** (videos & Shorts), **Instagram** (Reels & posts), websites/articles, local images, quotes, and notes directly inside Tymora or via Android's native **Share** menu (`ACTION_SEND`).
- **Smart Local Parsing & Offline Media**: Automatically extracts URLs, fallback titles, shared captions, and content types locally without external logins or cloud uploads, and saves picked/shared images privately on-device.
- **Optional Linked Reminders**: Defaults to **Save only (no reminder)**, or pick **Remind me later** presets / a **Custom date & time** powered by Tymora's reminder engine—notifications include an **Open Link** action and let you edit, cancel, or choose whether to keep/delete linked reminders when deleting a saved item.

### 3. Smart Import — Universal Offline Image-to-Information Import *(v2.0.0)*
- **100% On-Device OCR (Google ML Kit)**: Scan screenshots, photos, exam timetables, birthday lists, event schedules, to-do notes, reminder lists, and college notices completely offline—zero cloud uploads and no API keys.
- **Multi-Image Selection & Previews**: Pick one or multiple images from your Gallery or Files with thumbnail previews before scanning.
- **Auto Detect & Category Routing**: Automatically classifies extracted items or lets you route them into **Reminders**, **To-Do Lists / Tasks**, **Events**, **Birthdays**, or **People**.
- **Review, Edit & Duplicate Detection**: Edit titles, descriptions, dates, times, priorities, event types, relationships, and completion status; skip or override detected duplicates; and add missing items manually before confirming.
- **Flexible Reminder Timing**: Configure a default timing (`At exact date & time`, `1 day before`, `2 days before`, `1 week before`, `Custom timing`, or `No reminder`) or customize per item.

### 4. My Day Dashboard *(v1.1.0+)*
- **Daily Overview**: Automatically organizes **Overdue Tasks** (with one-tap *Move to Today*), **Today's Reminders**, **Today's Tasks**, **Upcoming Birthdays & Events** in chronological order, **Tomorrow's Preview**, and **Completed Today**.
- **Daily Progress Card**: Animated completion bar with live counts for Remaining, Completed, and Overdue items.

### 5. Tasks, Checklists & Quick Add
- **Rich Task Management**: Multi-line notes, interactive subtasks/checklists with progress indicators, priorities (`Low`, `Medium`, `High`), custom color categories, search, and tag/mode filters.
- **Quick Add Sheet**: Fast modal sheet to create a **Task**, **Reminder**, **Event**, or **Idea**, or jump straight to **Save Link / Media** and **Smart Import**.
- **Recurring Schedules**: Daily, Weekly, Monthly, and Custom intervals or specific weekdays.

### 6. Intelligent & Persistent Notifications *(v1.1.0+)*
- **Context-Aware Channels**: Separate notification handling for Task reminders, General reminders, Birthdays, and Events, complete with **Complete**, **Snooze**, and **Open / Open Link** actions plus duplicate prevention.
- **Keep Notifications Until Completed**: Optional setting with customizable scope and persistence style so active task notifications remain available in the shade until marked completed (tapping or dismissing never falsely completes a task).

### 7. Continuous Alarms & Personal Voice Alerts
- **Three Alert Modes**: Choose **Task Only**, **Notification**, or full-screen **Continuous Alarm** (`AlarmForegroundService` + `AlarmActivity`) that rings over the lock screen until dismissed, snoozed, or completed.
- **In-App Voice Recorder & Sound Picker**: Record, preview, rename, and manage personal voice recordings in Settings or Task/Event editors, or pick any audio/MP3 file or system alarm tone.
- **Flexible Snooze**: Quick 5, 10, 15, or 30-minute snooze options, or any custom duration (1–240 minutes).

### 8. People, Birthdays & Important Events
- **People & Birthdays**: Save profiles with photos, relationships, gift ideas, notes, leap-day & unknown-year birthdays, live turning-age badges, and countdown cards.
- **Events & Occasions**: Track anniversaries, meetings, family occasions, milestones, and custom events with yearly/custom recurrence and advance reminders (`1 day`, `2 days`, `1 week`, or custom days before).

### 9. Customisable Home-Screen Widgets *(v1.1.0+)*
- **Small, Medium & Large Widgets**: Pin Tymora widgets to your Android home screen and configure each widget independently via the built-in customizer.
- **Per-Widget Options**: Choose **Content Filter** (All, Tasks, Reminders, Birthdays & Events), **Time Scope** (Today vs. Upcoming), **Theme** (Dark, Light, Transparent), and **Layout** (Compact or Detailed), with Quick Add and tap-to-open shortcuts.

### 10. Calendar, Progress & Offline Backup
- **Calendar Views**: Month, Week, and Day views uniting tasks, reminders, birthdays, and events.
- **Progress Analytics**: Daily completion bar, streak counter, 7-day activity chart, category breakdown, and completion history.
- **Offline Room Database & JSON Backup**: Stored 100% locally in Room SQLite (`CadenceDatabase` v5) with automatic schema migrations, portable JSON Export / Restore (*Merge* or *Replace All*, schema v4), Material 3 Light/Dark/Wallpaper Dynamic themes, and automatic `BootReceiver` alarm rescheduling after device restarts.

---

## Installing or Updating Tymora

1. Open the **Releases** section of this repository and download **`Tymora-v2.1.0.apk`** from **Tymora v2.1.0** (or download the `tymora-android-apk` artifact from the latest green **Actions** run).
2. Transfer the APK to your Android phone and tap it to **Install** or **Update**.
3. Updating in place preserves all your existing offline tasks, people, events, ideas, saved items, settings, and voice recordings.

---

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3 (Dynamic Color, Light/Dark themes)
- **Persistence**: Room SQLite (`CadenceDatabase` v5) + DataStore Preferences
- **Background & Alerts**: `AlarmManager`, `AlarmForegroundService`, `NotificationManager`, `BootReceiver`
- **On-Device OCR**: Google ML Kit Text Recognition (`com.google.mlkit:text-recognition:16.0.1`)
- **Build**: Gradle 8.10.2 · Compile SDK 35 · Min SDK 26

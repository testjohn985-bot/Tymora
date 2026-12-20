# Tymora — Complete Feature Inventory

> Source-code-verified inventory of every feature in **Tymora v2.1.0** (`com.cadence.tasks`). Cross-referenced with [TYMORA_MASTER_SPEC.md](./TYMORA_MASTER_SPEC.md) and [TYMORA_SCREEN_INVENTORY.md](./TYMORA_SCREEN_INVENTORY.md).

**Status Key:** `Fully implemented` | `Partially implemented` | `Planned but not implemented` | `Experimental`

---

## 1. Tasks & Checklists

### 1.1 Task Management (CRUD)
- **Status:** `Fully implemented`
- **Purpose:** Create, view, edit, complete, uncomplete, duplicate-free reschedule, and delete actionable tasks with optional due date/time, reminder mode, priority, category, tags, and notes.
- **Access:** `Tasks → My Day`, `Tasks → All Tasks`, `Calendar`, `Quick Add` FAB, notification `Open` action, widget item click.
- **Actions:** Create task, edit task, toggle complete/incomplete, inline subtask toggle, snooze task, delete task, create category inline (`+ New`).
- **Inputs:** `title` (required to save), `notes`, `dueAtMillis?`, `reminderMode` (`NONE`/`NOTIFICATION`/`ALARM`), `soundEnabled`, `vibrationEnabled`, `customSoundUri?`/`customSoundTitle?`, `recurrenceType`/`recurrenceInterval`/`recurrenceDaysMask`, `priority` (`LOW`/`MEDIUM`/`HIGH`/`URGENT`), `categoryId?`, `tagsCsv`, subtasks list.
- **Outputs / Behavior:** Persists to Room `tasks` & `subtasks`; schedules/cancels `AlarmManager`; inserts into `completion_history` upon completion; refreshes home-screen widgets via `TymoraWidgetUpdater`.
- **Edge Cases:** Blank title prevents saving; deleting a task cascades to `subtasks` and sets `saved_items.linkedTaskId = NULL`; completing a task clears `snoozedUntilMillis`.
- **Related Screens / Components:** `MyDayScreen`, `TasksScreen`, `CalendarScreen`, `TaskEditorSheet`, `TaskCard`, `QuickAddDialog`.
- **Related Settings:** Default snooze minutes, default sound/vibration, default alarm sound, persistent notifications.
- **Dependencies:** `CadenceDao`, `TaskRepository`, `AlarmScheduler`, `TymoraWidgetUpdater`.

### 1.2 Checklists / Subtasks
- **Status:** `Fully implemented`
- **Purpose:** Break tasks into checkable sub-steps.
- **Access:** Displayed on `TaskCard` (inline checkboxes + progress counter) and managed inside `TaskEditorSheet`.
- **Actions:** Add subtask, edit subtask title, toggle done/undone, delete subtask.
- **Inputs:** Subtask `title`, `isDone`, ordered by `sortOrder`.
- **Outputs / Behavior:** Saved atomically with parent task (`subtasks.taskId` FK `ON DELETE CASCADE`). When a recurring task completes and rolls forward, subtasks reset to `isDone = false`.
- **Edge Cases:** Empty subtask text is ignored/trimmed.

### 1.3 Recurring Tasks
- **Status:** `Fully implemented`
- **Purpose:** Automatically reschedule repeating tasks on completion.
- **Access:** `TaskEditorSheet` recurrence selector.
- **Actions:** Select `NONE`, `DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY`, or `CUSTOM`; set `recurrenceInterval` and weekday bitmask (`recurrenceDaysMask`).
- **Inputs:** `RecurrenceType`, interval integer, 7-bit day mask.
- **Outputs / Behavior:** `RecurrenceCalculator` computes the next occurrence when the user completes the task, logs completion to `completion_history`, resets completion state, updates `dueAtMillis`, and reschedules the reminder/alarm.
- **Edge Cases:** Preserves time-of-day across DST/month-end boundaries as handled by `RecurrenceCalculator`.

### 1.4 Categories & Color Swatches
- **Status:** `Fully implemented`
- **Purpose:** Organize tasks with color-coded labels.
- **Access:** `Settings → Categories`, inline `+ New` in `TaskEditorSheet`, filter chips/sheet in `TasksScreen`.
- **Actions:** Create category, edit category name/color, delete category.
- **Inputs:** `name`, `colorHex` chosen from 8 preset swatches (`#3559E0`, `#0F766E`, `#15803D`, `#D97706`, `#DC2626`, `#7C3AED`, `#DB2777`, `#475569`).
- **Outputs / Behavior:** Default seed creates 4 categories on initial DB creation: `Personal`, `Work`, `Health`, `Errands`. Deleting a category sets `tasks.categoryId = NULL` (`ON DELETE SET NULL`).

### 1.5 Task Search, Filter & Sort (`All Tasks`)
- **Status:** `Fully implemented`
- **Purpose:** Quickly locate and slice tasks across the entire backlog.
- **Access:** `Tasks → All Tasks`.
- **Actions:** Live text search (title, notes, tags), filter by status (active/completed/all/overdue/today/upcoming), category, priority, reminder mode, and clear filters.
- **Inputs:** Search query string, filter selections in horizontal chip row and Filter bottom sheet.
- **Outputs / Behavior:** Reactive in-memory filtering of `StateFlow` task list with empty-state messaging when no tasks match.

---

## 2. Quick Add

### 2.1 Quick Add Modal Hub
- **Status:** `Partially implemented`
- **Purpose:** Fast single-tap creation sheet accessible from almost every tab and from home-screen widgets.
- **Access:** Floating **+** button on `Tasks`, `Calendar`, and `People` tabs; **+** button on widgets (`EXTRA_OPEN_QUICK_ADD`).
- **Actions:** Switch between `Task`, `Reminder`, `Event`, `Idea` modes; tap **Save Link / Media** (switches to `LIBRARY` sub-tab 1 and opens `SaveAnythingSheet`); tap **Smart Import** (opens full-screen `SmartImportScreen`).
- **Inputs:** Title, optional notes/content, quick date chips, quick time chips, reminder mode/sound picker (`SoundPickerControl`), category/folder/type chips depending on mode.
- **Outputs / Behavior:** Persists task, reminder-task, event, or idea; shows confirmation snackbar for ideas (`"Saved to Ideas & Memory"`).
- **Edge Cases / Gaps:** In `REMINDER` mode, date choices are limited to `Today` / `Tomorrow` (no `Next Week` chip, unlike `TASK` / `EVENT`), and times are fixed presets (`9:00 AM`, `2:00 PM`, `6:00 PM`, `8:00 PM` with no custom time picker).
- **Related Screens:** `QuickAddDialog`, `MainActivity`.

---

## 3. Reminders, Alarms & Voice Alerts

### 3.1 Standard Reminder Notifications
- **Status:** `Fully implemented`
- **Purpose:** Timely heads-up notifications for tasks, linked saved items, birthdays, and events.
- **Access:** Triggered by `AlarmManager` via `ReminderReceiver`.
- **Actions:** `Complete`, `Snooze <defaultSnoozeMinutes>m`, `Open` (or `Open Link` / `Open Saved` when linked to a `SavedItemEntity`), `Open People` (birthdays), `Open Events` (events).
- **Inputs:** Task/person/event reminder settings (`soundEnabled`, `vibrationEnabled`, `customSoundUri`).
- **Outputs / Behavior:** Selects one of 4 reminder channels (`cadence_reminder_sv`, `cadence_reminder_s`, `cadence_reminder_v`, `cadence_reminder_silent`), plus `tymora_birthdays` and `tymora_events`.
- **Dependencies:** `AlarmScheduler`, `ReminderReceiver`, `NotificationHelper`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`.

### 3.2 Continuous Full-Screen Alarms
- **Status:** `Fully implemented`
- **Purpose:** High-priority looping alarms that wake the screen and display over the lock screen.
- **Access:** Tasks set to `ReminderMode.ALARM` (also supported conceptually for people/events; see edge cases below).
- **Actions:** `5m` / `10m` / `15m` / `30m` / `Custom (1–240 min)` snooze, `Dismiss`, `Complete` (non-occasion items only).
- **Inputs:** Custom or default alarm ringtone URI or Personal Voice Alert file path, vibration toggle.
- **Outputs / Behavior:** `AlarmScheduler` schedules tasks via `setAlarmClock`. At trigger time, `AlarmForegroundService` (`mediaPlayback`) loops audio and launches `AlarmActivity` (`showOnLockScreen`, `turnScreenOn`, `excludeFromRecents`).
- **Edge Cases / Gaps:**
  - `AlarmScheduler.schedulePersonBirthday` and `scheduleEvent` always call `setExactAndAllowWhileIdle` rather than `setAlarmClock` even when `reminderMode == ALARM`.
  - `AlarmActivity` calls `CadenceTheme` with default params (`SYSTEM`, `useDynamicColor = false`) rather than reading DataStore.
- **Dependencies:** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK`, `VIBRATE`, `SCHEDULE_EXACT_ALARM`.

### 3.3 Personal Voice Alerts
- **Status:** `Fully implemented`
- **Purpose:** Record and attach custom spoken reminders (up to 60 seconds) as notification/alarm sounds.
- **Access:** `SoundPickerControl` (inside `TaskEditorSheet`, `QuickAddDialog`, `PersonEditorSheet`, `EventEditorSheet`) and **Settings → Default Alarm Sound / Voice Recordings**.
- **Actions:** Record audio, stop recording (auto-stops at 60s), preview playback (with `Stop` notification action), save with title, rename existing recording, select recording, delete recording with safe usage check.
- **Inputs:** Microphone audio (`MediaRecorder`, MPEG-4/AAC, 64 kbps, 44.1 kHz, max 60,000 ms), recording title.
- **Outputs / Behavior:** Saved under `filesDir/voice_recordings/tymora_voice_<ts>.m4a` and indexed in `voice_recordings` table. Deleting checks referencing tasks/people/events and displays up to 4 linked reminder titles before confirmation. Unsaved drafts are deleted on sheet dispose.
- **Dependencies:** `RECORD_AUDIO` (runtime permission requested only when recording).

### 3.4 Snooze Dialog & Custom Snooze
- **Status:** `Fully implemented`
- **Purpose:** Postpone a task reminder/alarm from inside the app or from a ringing alarm.
- **Access:** Snooze action on `TaskCard` / `My Day`, notification `Snooze` action, or `AlarmActivity`.
- **Actions:** Choose quick presets or enter custom minutes (`1–240`).
- **Outputs / Behavior:** Updates `snoozedUntilMillis`, cancels current notification/alarm, schedules new trigger via `AlarmScheduler`, refreshes widgets.

### 3.5 Persistent Notifications
- **Status:** `Fully implemented`
- **Purpose:** Keep active reminder notifications visible until explicitly completed so important tasks aren't accidentally swiped away.
- **Access:** **Settings → Persistent Notifications**.
- **Actions:** Toggle enabled; select Scope (`ALL_TASKS`: *"All tasks with reminders"* vs. `IMPORTANT_ONLY`: *"Important tasks only (High / Urgent / Alarm)"*); select Behavior (`STICKY_ONGOING`: *"Pinned until completed (ongoing)"* vs. `RETAIN_ON_TAP`: *"Dismissible, stays when tapped"*).
- **Outputs / Behavior:** Persisted in DataStore `cadence_settings` and evaluated when posting/updating task notifications in `NotificationHelper` and `ReminderReceiver`.

### 3.6 Reboot & Time-Change Recovery
- **Status:** `Fully implemented`
- **Purpose:** Ensure alarms survive device restarts, app updates, clock/timezone edits, and exact-alarm permission grants.
- **Access:** Automatic system broadcast (`BootReceiver`).
- **Actions:** Reschedules all pending task, birthday, and event triggers on `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`.

---

## 4. People, Birthdays & Important Events

### 4.1 People & Birthdays
- **Status:** `Partially implemented`
- **Purpose:** Track friends/family birthdays, calculated upcoming ages, notes, gift ideas, avatars, and on-day + advance reminders.
- **Access:** `People → People & Birthdays`, `My Day` (upcoming list), `Calendar` (selected day).
- **Actions:** Add/edit/delete person, pick local avatar image, set birth month/day/optional year, record relationship/notes/gift ideas, configure advance reminder days, reminder time, reminder mode, and custom sound/voice alert.
- **Inputs:** `name`, `relationship` (default `"Friend"`), `birthMonth?`, `birthDay?`, `birthYear?`, `profilePictureUri?`, `notes`, `giftIdeas`, `advanceReminderDays`, `reminderTimeHour` (default `9`), `reminderTimeMinute` (default `0`), `reminderMode`, `customSoundUri?`/`customSoundTitle?`.
- **Outputs / Behavior:** Avatars copied locally to `filesDir/person_avatars/avatar_<ts>.jpg` (JPEG q82). `OccasionCalculator` computes days remaining and turning age. Schedules on-day (`200_000 + id`) and advance (`220_000 + id`) triggers.
- **Edge Cases / Gaps:**
  - `PersonEditorSheet` deletes immediately with **no confirmation dialog**.
  - Uses `+1 hr` time stepper (no minute selector or Material `TimePicker`).
  - `NotificationHelper.showBirthdayNotification` uses `CHANNEL_REMINDER_VIB_ONLY` whenever `customSoundUri` is non-blank; `PersonEntity` lacks `soundEnabled`/`vibrationEnabled` toggles.
  - `ALARM` mode uses `setExactAndAllowWhileIdle`, not `setAlarmClock`.
  - `UpcomingBanner` `SuggestionChip`s in `PeopleEventsScreen` have empty `onClick = {}` (non-interactive).

### 4.2 Important Events
- **Status:** `Partially implemented`
- **Purpose:** Track anniversaries, special occasions, meetings, family events, milestones, and custom events with optional link to a `Person`.
- **Access:** `People → Important Events`, `My Day`, `Calendar`, `Quick Add → Event`.
- **Actions:** Add/edit/delete event, choose `EventType`, optionally link to a person, set date & optional time, choose recurrence, configure advance reminder days, reminder mode, and custom sound/voice alert.
- **Inputs:** `title`, `eventType`, `personId?`, `eventDateMillis`, `hasTime`, `description`, `recurrenceType`, `reminderMode`, `advanceReminderDays`, `soundEnabled`, `vibrationEnabled`, `customSoundUri?`/`customSoundTitle?`.
- **Outputs / Behavior:** Persists to `events` (`personId` FK `ON DELETE SET NULL`). Schedules on-day (`300_000 + id`) and advance (`320_000 + id`) triggers.
- **Edge Cases / Gaps:**
  - `EventEditorSheet` holds `soundEnabled`/`vibrationEnabled` state initialized from entity/default `true`, but renders **no UI toggles** for them.
  - Deletes immediately with **no confirmation dialog**.
  - Uses `◀/▶` date steppers and `+1 hr` time stepper instead of Material `DatePickerDialog` / `TimePicker`.
  - `ALARM` mode uses `setExactAndAllowWhileIdle`, not `setAlarmClock`.

---

## 5. Calendar, My Day & Progress

### 5.1 Unified Calendar (`Day`, `Week`, `Month`)
- **Status:** `Partially implemented`
- **Purpose:** Visualize schedule density and inspect tasks, birthdays, and events by date.
- **Access:** Bottom nav **Calendar** tab.
- **Actions:** Switch segmented view (`Day` / `Week` / `Month`, default `MONTH`), step previous/next day/week/month, jump to today, select date, add task on selected date, toggle/edit/snooze tasks, open/edit people & events.
- **Outputs / Behavior:** Day detail panel merges tasks, birthdays, and events occurring on the selected date.
- **Edge Cases / Gaps:** Indicator dots inside `MonthGrid` and `WeekStrip` reflect active incomplete tasks (`tasksByDate`) **only** — birthdays and events do not display dots on the calendar grid cells.

### 5.2 My Day Dashboard
- **Status:** `Fully implemented`
- **Purpose:** Action-oriented daily home screen summarizing overdue work, today's tasks, completion progress, and upcoming occasions.
- **Access:** Default landing tab (**Tasks → My Day**).
- **Actions:** Complete/snooze/edit tasks, toggle subtasks, quick-add task, view upcoming birthdays & events, tap quick navigation/actions.
- **Outputs / Behavior:** Displays greeting/date header, daily summary stats, sections for Overdue, Due Today, Completed Today, and Upcoming Birthdays & Events (capped at `.take(6)`).
- **Edge Cases:** `Completed Today` count uses `maxOf(completedTodayTasks.size, completedTodayHistoryCount)` (differs slightly from `ProgressScreen`, which counts `completion_history` rows only).

### 5.3 Progress, Streaks & Completion History
- **Status:** `Fully implemented`
- **Purpose:** Lightweight personal analytics showing completion momentum without cloud tracking.
- **Access:** **Tasks → Progress**.
- **Actions:** Read-only inspection of stats, weekly trend, category distribution, and recent history log.
- **Outputs / Behavior:** Displays completion rate, current streak, best streak, 7-day trend chart, top categories breakdown (capped at `.take(5)`), and chronological `completion_history` entries.

---

## 6. Library: Ideas & Memory + Save Anything

### 6.1 Ideas & Memory (No-Reminder Vault)
- **Status:** `Fully implemented`
- **Purpose:** Capture thoughts, plans, personal notes, and important information without forcing dates or reminders.
- **Access:** **Library → Ideas & Memory** (FAB opens `IdeaEditorSheet`); `Quick Add → Idea`.
- **Actions:** Create/edit/delete (with confirmation), pin/unpin, search text/tags, filter by `IdeaCategory` and folder, copy content, convert/copy to Task (`TaskEditorSheet` prefilled).
- **Inputs:** `title`, `content`, `entryType` (`IDEA`, `NOTE`, `IMPORTANT_INFO`, `REMEMBER`, `PLAN`, `THOUGHT`), `folderName` (default `"General"`), `tagsCsv`, `isPinned`.
- **Outputs / Behavior:** Persists to `ideas_memory`; pinned items sort first. Supports optional `sourceSavedItemId` provenance when moved from Save Anything.

### 6.2 Save Anything (Offline Link, Media & Text Vault)
- **Status:** `Partially implemented`
- **Purpose:** Save YouTube videos, Instagram posts/reels, websites, images, quotes, and snippets locally, optionally with a reminder.
- **Access:** **Library → Save Anything** (FAB opens `SaveAnythingSheet`), `Quick Add → Save Link / Media`, Android Share Sheet.
- **Actions:** Create/edit/delete (with option to also delete linked task), auto-parse pasted URL/text (`SaveAnythingParser`), attach/copy local thumbnail (`filesDir/saved_media/`), pin/unpin, mark viewed/unviewed, search & filter by `SavedContentType`/category/pinned/unviewed, open external URL (`ACTION_VIEW`), convert to Task, move/copy to Ideas & Memory (with confirmation), add/edit/cancel linked reminder.
- **Inputs:** `title`, `url`, `note`, `sharedText`, `contentType`, `categoryName` (default `"General"`), `tagsCsv`, `thumbnailPath?`, `isPinned`, `isViewed`, plus optional linked reminder (`reminderAtMillis`, `reminderMode`, `soundEnabled`, `vibrationEnabled`).
- **Outputs / Behavior:** Persists to `saved_items`; local images compressed to JPEG quality 86 (max 1280px). Adding a reminder creates/updates a linked `TaskEntity` (`saved_items.linkedTaskId` FK `ON DELETE SET NULL`).
- **Edge Cases / Gaps:**
  - Linked reminder UI inside `SaveAnythingSheet` lacks `SoundPickerControl` (cannot pick a Personal Voice Alert directly there).
  - Hardcoded light pastel badge colors for YouTube and Instagram in `SaveAnythingScreen` do not adapt in dark mode.
  - No online scraping/fetching of webpage metadata or YouTube thumbnails (100% offline).

### 6.3 Android Share Sheet Integration
- **Status:** `Partially implemented`
- **Purpose:** Send links, text, quotes, or images from any Android app directly into Tymora.
- **Access:** System Share menu → **Tymora** (`ACTION_SEND` `text/plain`, `ACTION_SEND` `image/*`, `ACTION_SEND_MULTIPLE` `image/*`).
- **Outputs / Behavior:** `MainActivity` parses shared intent via `SaveAnythingParser.parseTextOrUrl(...)`, switches to **Library → Save Anything**, and opens `SaveAnythingSheet` pre-populated with parsed fields.
- **Edge Cases / Gaps:** `extractImageUri()` handles `ACTION_SEND_MULTIPLE` by taking only `firstOrNull()` — subsequent images in a multi-image share are ignored.

---

## 7. Smart Import (Offline OCR)

### 7.1 Smart Import 3-Step Pipeline
- **Status:** `Fully implemented`
- **Purpose:** Extract tasks, reminders, events, and birthdays from screenshots/photos (e.g., exam timetables, flyers, schedules) using offline ML Kit OCR.
- **Access:** `Quick Add → Smart Import`, **Settings → Smart Import**, or `EXTRA_OPEN_TAB = "smart_import"`.
- **Actions:**
  - Step 1 (`SELECT_IMAGES`): Pick one or multiple images, remove selected image, trigger extraction.
  - Step 2 (`REVIEW_AND_CONFIGURE`): Edit extracted items, toggle include/exclude, change destination (`AUTO_DETECT`, `REMINDER`, `TASK`, `EVENT`, `BIRTHDAY`, `PERSON`), edit date/time via Material pickers, configure default reminder settings, review duplicate warnings.
  - Step 3 (`COMPLETED`): View import summary counts and return to dashboard.
- **Outputs / Behavior:** `SmartImportOcr` (ML Kit Latin) → `SmartImportParser` → `SmartImportDuplicateDetector` → `SmartImportSaver` writes approved entities to Room and schedules alarms.
- **Edge Cases / Gaps:** Does not offer `Ideas & Memory` or `Save Anything` as import destinations.

---

## 8. Home-Screen Widgets

### 8.1 Small, Medium & Large Widgets + Configurator
- **Status:** `Fully implemented`
- **Purpose:** Glanceable offline home-screen access to today's/upcoming tasks, reminders, birthdays, and events.
- **Access:** Android launcher widget picker (Small `110×110dp`, Medium `250×110dp`, Large `250×250dp`, all resizable & reconfigurable) and widget gear icon (`TymoraWidgetConfigActivity`).
- **Actions:** Choose **Content Mode** (`ALL`, `TASKS_AND_REMINDERS`, `TASKS_ONLY`, `REMINDERS_ONLY`, `BIRTHDAYS_EVENTS`), **Time Scope** (`TODAY` / `UPCOMING`), **Theme** (`DARK` / `LIGHT` / `TRANSPARENT`), **Density** (`DETAILED` / `COMPACT`). From widget: open app/item, Quick Add (`+`), force Refresh, open Settings/Config.
- **Outputs / Behavior:** Updates automatically every 30 min (`updatePeriodMillis = 1800000`), on app data changes, and on `TIME_SET`/`TIMEZONE_CHANGED`/`DATE_CHANGED`.
- **Edge Cases / Gaps:** `TymoraWidgetConfigActivity` uses default `CadenceTheme` params (`SYSTEM`, `useDynamicColor = false`).

---

## 9. Settings, Appearance & Backup

### 9.1 Appearance (Theme & Dynamic Color)
- **Status:** `Partially implemented`
- **Purpose:** Customize light/dark mode and Android 12+ Material You dynamic colors.
- **Access:** **Settings → Appearance**.
- **Actions:** Select `ThemeMode` (`SYSTEM`, `LIGHT`, `DARK`), toggle `Use dynamic color` (Android 12+).
- **Edge Cases / Gaps:** Applied in `MainActivity`; not yet read by `AlarmActivity` or `TymoraWidgetConfigActivity`.

### 9.2 Reminder & Alarm Defaults
- **Status:** `Fully implemented`
- **Purpose:** Set global defaults for new tasks/reminders and notification snooze.
- **Access:** **Settings → Reminders & Alarms**.
- **Actions:** Set default snooze minutes (`1–240`, default `10`), toggle default sound (`true`), toggle default vibration (`true`), pick default alarm sound or Personal Voice Alert (`SoundPickerControl`).

### 9.3 Permissions Health
- **Status:** `Fully implemented`
- **Purpose:** Monitor OS permissions required for reliable alarms and notifications.
- **Access:** **Settings → Permissions**.
- **Actions:** View live status for `POST_NOTIFICATIONS` (Android 13+) and `SCHEDULE_EXACT_ALARM` (Android 12+); tap buttons to request permission or open system settings.

### 9.4 Offline JSON Backup & Restore
- **Status:** `Partially implemented`
- **Purpose:** Export and restore local Tymora data without any cloud service.
- **Access:** **Settings → Backup & Restore**.
- **Actions:** Export `tymora-backup-YYYYMMDD.json`; import JSON with mode selection (`Merge` vs. `Replace`).
- **Outputs / Behavior:** `BackupManager` schema v4 exports/imports `categories`, `tasks` (with `subtasks`), `history`, `people`, `events`, `ideasMemory`, `savedItems`, and `preferences`. Replace mode cancels existing task/person/event alarms, clears the 7 exported tables, inserts & remaps foreign keys (`categoryId`, `personId`, `linkedTaskId`), resets `history.taskId = null`, applies preferences, and reschedules alarms.
- **Edge Cases / Gaps:**
  - Does **not** back up `voice_recordings` table or `.m4a` files, `saved_media` thumbnails, `person_avatars` files, `ideas_memory.sourceSavedItemId`, or `tymora_widget_prefs`.
  - Replace mode does not wipe `voice_recordings`.
  - `SettingsScreen` description copy is outdated (omits people, events, ideasMemory, savedItems).
  - Restore snackbar in `MainActivity` omits counts for categories, people, events, and history.

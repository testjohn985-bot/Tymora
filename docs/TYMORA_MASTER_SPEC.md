# Tymora — Master Application Specification

> **Document Purpose:** Source-code-verified baseline specification of the existing **Tymora** native Android application (`v2.1.0`) prepared for UI/UX redesign and refinement (e.g., in Google Stitch). Every detail in this package reflects the actual implementation in `android-app/` without inventing features or relying solely on README summaries.
>
> **Companion Documents:**
> - [TYMORA_FEATURE_INVENTORY.md](./TYMORA_FEATURE_INVENTORY.md) — Detailed feature-by-feature inventory
> - [TYMORA_SCREEN_INVENTORY.md](./TYMORA_SCREEN_INVENTORY.md) — Every screen, sub-tab, Activity, sheet, dialog, menu, notification, and widget layout
> - [TYMORA_NAVIGATION_FLOW.md](./TYMORA_NAVIGATION_FLOW.md) — Complete navigation architecture, intents, deep links, and Mermaid flowchart
> - [TYMORA_TECHNICAL_ARCHITECTURE.md](./TYMORA_TECHNICAL_ARCHITECTURE.md) — Stack, packages, Room v5 schema, DataStore, backup schema, alarm/notification system, OCR pipeline, widgets, and permissions
> - [TYMORA_UI_UX_SPEC.md](./TYMORA_UI_UX_SPEC.md) — Exact light/dark/dynamic color tokens, typography, spacing, radii, cards, icons, reusable components, and widget styling

---

## 1. App Identity & Snapshot

| Field | Value (Verified from Source) |
| --- | --- |
| **App Name** | Tymora |
| **Tagline** | *"Remember. Plan. Do."* |
| **Package / Application ID** | `com.cadence.tasks` (debug suffix `.debug`, `versionNameSuffix "-debug"`) |
| **Version** | `2.1.0` (`versionCode = ciVersionCode ?: 3`) |
| **Platform** | Native Android (Kotlin + Jetpack Compose + Material 3) |
| **Min / Target / Compile SDK** | Min `26` (Android 8.0) / Target `35` (Android 15) / Compile `35` |
| **Network Model** | **100% Offline** — No `INTERNET` permission declared in `AndroidManifest.xml` |
| **Backend / Accounts** | None (no login, no cloud sync, no analytics, no telemetry) |
| **Database** | Room `2.6.1`, database name `cadence_database`, schema version `5` (9 tables) |
| **Preferences** | Jetpack DataStore (`cadence_settings`) + SharedPreferences (`tymora_widget_prefs`) |
| **On-Device AI/ML** | Google ML Kit Text Recognition (`16.0.1`, Latin script, offline) for Smart Import |
| **Entry Point** | `com.cadence.tasks.MainActivity` (`launchMode="singleTop"`) |

---

## 2. Executive Summary

Tymora is an offline-first personal productivity, memory, and life-tracking Android app built around five top-level tabs:

1. **Tasks** — Sub-divided into **My Day** (daily focus dashboard), **All Tasks** (searchable/filterable master list), and **Progress** (completion metrics, streaks, category breakdown, recent history).
2. **Calendar** — Unified **Day**, **Week**, and **Month** views aggregating tasks, birthdays, and important events.
3. **People** — Sub-divided into **People & Birthdays** (contacts, birth dates, avatars, gift ideas, birthday reminders) and **Important Events** (anniversaries, family events, milestones, meetings, custom events).
4. **Library** — Sub-divided into **Ideas & Memory** (no-reminder personal notes, ideas, important info, thoughts, folders, tags, pinning) and **Save Anything** (offline bookmarking/vault for YouTube, Instagram, websites, images, quotes, shared text, optional reminders, Android Share Sheet target).
5. **Settings** — Appearance (theme & dynamic color), reminder/alarm defaults, persistent notifications, voice alert library, permissions health, category management, Smart Import shortcut, and offline JSON backup/restore.

In addition to the main app, Tymora includes:
- A **Quick Add** hub (modal sheet) for fast creation of Tasks, Reminders, Events, Ideas, or launching Save Anything / Smart Import.
- **Smart Import** — A full-screen 3-step offline OCR flow converting screenshots/photos (timetables, event flyers, birthday notes, schedules) into structured tasks, reminders, events, or people.
- **Full-Screen Continuous Alarms** (`AlarmActivity` + `AlarmForegroundService`) with wake/lock-screen display, custom sounds or **Personal Voice Alerts** (in-app AAC recorder), snooze, dismiss, and complete actions.
- **Persistent Notifications** — Optional ongoing/sticky reminder notifications tied to user scope and behavior settings.
- **Three Resizable Home-Screen Widgets** (Small, Medium, Large) with per-widget configuration (`TymoraWidgetConfigActivity`).
- **Offline JSON Backup & Restore** (`BackupManager` schema v4).

---

## 3. Master Feature Status Matrix

Categorization strictly uses: **Fully implemented**, **Partially implemented**, **Planned but not implemented**, or **Experimental**.

| Feature | Status | Key Notes |
| --- | --- | --- |
| Tasks (CRUD, priorities, notes, due date/time, tags) | **Fully implemented** | Room-backed with full editor sheet & Quick Add. |
| Checklists / Subtasks | **Fully implemented** | Inline toggle in `TaskCard`, add/reorder-order/toggle/delete in `TaskEditorSheet`. |
| Recurring Tasks (`DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY`, `CUSTOM`) | **Fully implemented** | Weekday bitmask for custom/weekly; auto-generates next occurrence on completion (`RecurrenceCalculator`). |
| Categories & Color Swatches | **Fully implemented** | 4 seeded defaults (`Personal`, `Work`, `Health`, `Errands`), 8 swatch colors, create/edit/delete. |
| Task Search, Filter & Sort (`All Tasks`) | **Fully implemented** | Search title/notes/tags; filter chips + bottom sheet for completion/category/priority/reminder mode. |
| Quick Add Modal | **Partially implemented** | Supports `Task`, `Reminder`, `Event`, `Idea`, plus buttons to launch `Save Link / Media` and `Smart Import`. **Gap:** `Reminder` date chips only offer `Today`/`Tomorrow` (no `Next Week`) and fixed time presets (no custom time picker). |
| Standard Reminder Notifications | **Fully implemented** | 4 notification channels (sound/vib matrix) with `Complete`, `Snooze`, `Open` (or `Open Link` / `Open Saved`). |
| Continuous Alarms (`AlarmActivity` + Foreground Service) | **Fully implemented** | Uses `setAlarmClock` for tasks; shows over lock screen with snooze presets + custom snooze (1–240 min), Dismiss, Complete. |
| Personal Voice Alerts (Record, Library, Safe Delete) | **Fully implemented** | MPEG-4/AAC (max 60s), preview playback, rename, usage-check dialog listing up to 4 linked reminders before deletion. |
| People & Birthdays | **Partially implemented** | Full CRUD, local avatar copy, gift ideas, advance reminder days, next-age calculation. **Gaps:** Alarm mode still schedules with `setExactAndAllowWhileIdle` (not `setAlarmClock`); custom sound triggers `CHANNEL_REMINDER_VIB_ONLY`; simple `+1 hr` time stepper instead of `TimePicker`; immediate delete without confirmation dialog. |
| Important Events | **Partially implemented** | Full CRUD, event types, optional link to a `Person`, recurrence, advance reminder. **Gaps:** Same `setExactAndAllowWhileIdle` behavior for alarm mode; `soundEnabled`/`vibrationEnabled` fields exist in state/DB but have NO UI toggles in `EventEditorSheet`; simple `+1 hr` stepper; immediate delete without confirmation. |
| Calendar (`Day` / `Week` / `Month`) | **Partially implemented** | All three views display tasks, birthdays, and events when a date is selected. **Gap:** Indicator dots on `MonthGrid` and `WeekStrip` render only for active incomplete tasks, not for birthdays or events. |
| My Day Dashboard | **Fully implemented** | Greeting, summary metrics, Overdue, Due Today, Upcoming Today, Completed Today, Upcoming Birthdays & Events (capped at `.take(6)`), quick actions. |
| Progress, Streaks & History | **Fully implemented** | Completion rate, current/best streak, weekly trend bars, category breakdown (`.take(5)`), recent history log. Minor discrepancy: `My Day` counts `maxOf(completedTodayTasks.size, completedTodayHistoryCount)`, whereas `Progress` counts history records only. |
| Ideas & Memory (No-Reminder Vault) | **Fully implemented** | 6 entry types (`IdeaCategory`), folders, tags, pinning, search/filters, Move/Copy to Task, duplicate/delete confirmation. |
| Save Anything (Link/Media/Quote/Text Vault) | **Partially implemented** | Platform detection (`YouTube`, `Instagram`, `Website`, `Image`, `Text`, `Quote`, `Note`, `Other`), local thumbnail saving, pinning, viewed state, optional linked reminder/task, Convert to Task, Move to Ideas. **Gaps:** Linked reminder panel lacks `SoundPickerControl` (no custom voice note picker directly in sheet); YouTube/Instagram badges use hardcoded light pastel colors even in dark mode. |
| Android Share Sheet Integration (`SEND` / `SEND_MULTIPLE`) | **Partially implemented** | Accepts `text/plain`, `image/*`, `SEND_MULTIPLE image/*` directly into `SaveAnythingSheet`. **Gap:** `extractImageUri()` reads only `firstOrNull()` for `SEND_MULTIPLE` (only the first shared image is captured). |
| Smart Import & Offline OCR (ML Kit) | **Fully implemented** | 3-step full-screen flow (`SELECT_IMAGES` → `REVIEW_AND_CONFIGURE` → `COMPLETED`), batch parsing, duplicate detection, editable cards, per-item reminder/date/time overrides. **Note:** Cannot import directly into `Ideas & Memory` or `Save Anything`. |
| Persistent Notifications | **Fully implemented** | Toggleable in Settings with scope (`ALL_TASKS` / `IMPORTANT_ONLY`) and behavior (`STICKY_ONGOING` / `RETAIN_ON_TAP`). |
| Home-Screen Widgets (`Small`, `Medium`, `Large`) | **Fully implemented** | 3 resizable AppWidget providers, 3 themes (`DARK`/`LIGHT`/`TRANSPARENT`), 5 content modes, 2 scopes (`TODAY`/`UPCOMING`), 2 densities (`DETAILED`/`COMPACT`), interactive refresh/add/settings/open intents. |
| Dark Mode & Dynamic Color | **Partially implemented** | `SYSTEM`, `LIGHT`, `DARK` + Android 12+ dynamic color in `MainActivity`. **Gap:** `AlarmActivity` and `TymoraWidgetConfigActivity` invoke `CadenceTheme` with default params (`SYSTEM`, `useDynamicColor = false`) instead of reading DataStore settings. |
| Permissions Health Dashboard | **Fully implemented** | Live status for `POST_NOTIFICATIONS` (Android 13+) and `SCHEDULE_EXACT_ALARM` (Android 12+) with direct request/settings buttons. |
| Offline JSON Backup & Restore (Schema v4) | **Partially implemented** | Exports/imports 7 tables + preferences (`Merge` or `Replace`). **Gaps:** Does not export/restore `voice_recordings` table or `.m4a` files, thumbnail/avatar image files, `ideas_memory.sourceSavedItemId`, or widget preferences (`tymora_widget_prefs`); `Replace` mode does not clear `voice_recordings`. Outdated helper copy in `SettingsScreen`. |
| Unused Compose Navigation dependency | **Planned but not implemented** (Legacy/Unused) | `androidx.navigation:navigation-compose:2.8.5` is declared in `app/build.gradle.kts` but never used; navigation is pure state-driven in `MainActivity.kt`. |
| Cloud Sync / User Accounts / Online Link Previews | **Planned but not implemented** (Not present) | Intentionally offline; no `INTERNET` permission, no auth, no remote metadata/thumbnail scraping for URLs. |

---

## 4. Core Behavioral Overview

- **Reminders vs. Alarms:**
  - `NONE`: Saved without scheduling any `AlarmManager` trigger.
  - `NOTIFICATION`: Fires a standard notification using one of 4 channels (`cadence_reminder_sv`, `cadence_reminder_s`, `cadence_reminder_v`, `cadence_reminder_silent`) based on `soundEnabled` and `vibrationEnabled`. Supports inline `Complete`, `Snooze`, and `Open` (or `Open Link` / `Open Saved` for linked saved items).
  - `ALARM`: For tasks, uses `AlarmManager.setAlarmClock` to launch `AlarmForegroundService` + full-screen `AlarmActivity` over lock screen with continuous looping audio (system default alarm, chosen URI, or Personal Voice Alert). *(People/Events currently use `setExactAndAllowWhileIdle` instead of `setAlarmClock`.)*
- **Recurring Tasks:** Completing a recurring task logs completion in `completion_history`, computes the next trigger timestamp via `RecurrenceCalculator`, resets `isCompleted = false` (and subtasks `isDone = false`), clears `snoozedUntilMillis`, updates `dueAtMillis`, and reschedules the alarm/notification.
- **Save Anything Reminders:** A saved item does **not** have its own alarm columns. Adding a reminder creates/updates a linked `TaskEntity` referenced via `saved_items.linkedTaskId` (`ON DELETE SET NULL`). Notification taps respect `EXTRA_LAUNCH_SAVED_URL` to either open the external URL via `ACTION_VIEW` or open `SaveAnythingSheet`.
- **Smart Import:** Uses ML Kit Latin OCR entirely on-device across one or more selected images, splits lines/blocks into structured drafts (`TASK`, `REMINDER`, `EVENT`, `BIRTHDAY`, `PERSON`, or `AUTO_DETECT`), runs duplicate detection against existing tasks/people/events, lets users edit/filter/configure reminder defaults, and commits accepted items via `SmartImportSaver`.
- **Device Reboot & Time Changes:** `BootReceiver` listens for `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` to reschedule all active task, birthday, and event alarms.
- **Widget Sync:** Data mutations and `ACTION_REFRESH_WIDGETS` / `TIME_SET` / `TIMEZONE_CHANGED` / `DATE_CHANGED` trigger `TymoraWidgetUpdater` to redraw all placed Small, Medium, and Large widgets.

---

## 5. Data, Privacy & Backup Summary

- **100% Local Storage:** All structured data resides in Room (`cadence_database` v5, 9 tables). Preferences reside in DataStore (`cadence_settings`) and SharedPreferences (`tymora_widget_prefs`). Binary assets live in app-internal storage:
  - `filesDir/voice_recordings/tymora_voice_<ts>.m4a`
  - `filesDir/saved_media/saved_<ts>.jpg`
  - `filesDir/person_avatars/avatar_<ts>.jpg`
- **No Sensitive Network Permissions:** No `INTERNET`, no contacts permission, no SMS/call permissions. `RECORD_AUDIO` is requested only on demand when the user records a voice alert.
- **Backup (`tymora-backup-YYYYMMDD.json`):** Written via Android Storage Access Framework (`CreateDocument` / `OpenDocument`). Schema v4 JSON includes `categories`, `tasks` (with nested `subtasks`), `history`, `people`, `events`, `ideasMemory`, `savedItems`, and `preferences`. Binary files (voice notes, avatars, saved thumbnails), `voice_recordings` metadata, `ideas_memory.sourceSavedItemId`, and widget configs are currently **not** included.

---

## 6. Realistic User Journeys (Source-Verified)

### Journey 1 — Creating a Task with Subtasks & Priority
1. On **Tasks → My Day** (or **All Tasks**, **Calendar**, **People**), tap the floating **+** button.
2. Quick Add opens on **Task** (or tap directly inside **My Day** / **All Tasks** to open the full `TaskEditorSheet`).
3. In `TaskEditorSheet`, enter a title and optional notes, pick a **Priority** (`LOW` / `MEDIUM` / `HIGH` / `URGENT`), assign a **Category** (or tap `+ New` to create one with a swatch color), add comma-separated **Tags**, and add checklist items in **Subtasks**.
4. Tap **Save Task**. The task appears immediately in `All Tasks` (and `My Day` if due today or overdue), and widgets refresh.

### Journey 2 — Creating a Continuous Alarm Reminder with a Voice Alert
1. Open `TaskEditorSheet` (new or existing task).
2. Set a **Due Date** and **Due Time** via Material `DatePickerDialog` and `TimePicker`.
3. Select **Reminder Mode → Alarm** (continuous alarm).
4. In `SoundPickerControl`, tap **Record Voice Alert** (`VoiceRecorderSheet`). Grant `RECORD_AUDIO` if prompted, record up to 60 seconds, optionally preview playback and name the recording, then tap **Save**.
5. Select the saved voice recording as the task's custom sound, ensure **Sound** / **Vibration** toggles match preference, and save.
6. At trigger time, `AlarmScheduler.setAlarmClock` starts `AlarmForegroundService` and displays `AlarmActivity` over the lock screen. The user can tap **Snooze** (`5m`/`10m`/`15m`/`30m`/custom `1–240m`), **Dismiss**, or **Complete**.

### Journey 3 — Saving an Idea Without a Reminder
1. From **Library → Ideas & Memory**, tap the **+** FAB (or open Quick Add from another tab and select the **Idea** tab).
2. Enter a **Title** and **Content**, choose an `IdeaCategory` (`Idea`, `Personal Note`, `Important Info`, `To Remember`, `Future Plan`, `Random Thought`), pick/type a **Folder** (default `"General"`), add optional tags, and optionally toggle **Pin**.
3. Save. The entry persists in `ideas_memory` with zero alarms or due dates. Later, the user can search/filter by type/folder, pin/unpin, copy text, or choose **Convert to Task** from the overflow menu.

### Journey 4 — Saving a YouTube Link via Android Share Sheet
1. In the YouTube app, tap **Share → Tymora**.
2. `MainActivity` receives `ACTION_SEND` (`text/plain`), runs `SaveAnythingParser.parseTextOrUrl(...)`, detects `SavedContentType.YOUTUBE`, extracts the URL/title/shared text, switches to **Library → Save Anything**, and opens `SaveAnythingSheet` pre-filled.
3. The user optionally edits the title, category, tags, or note, optionally enables **Add Reminder** (creating a linked `TaskEntity` with notification or alarm), and taps **Save**.
4. The item appears in `Save Anything` with its YouTube badge, quick **Open** external link button, **Pin**, **Mark Viewed**, **Convert to Task**, and **Move to Ideas** actions.

### Journey 5 — Adding a Birthday with Advance Reminder & Gift Ideas
1. Go to **People → People & Birthdays** and tap **+**.
2. In `PersonEditorSheet`, enter the **Name**, choose/type **Relationship** (default `"Friend"`), set **Birth Month / Day** (and optional **Birth Year** for automatic age calculation).
3. Optionally pick a local **Profile Photo** (copied to `filesDir/person_avatars/`), jot down **Notes** and **Gift Ideas**.
4. Configure **Advance Reminder Days**, **Reminder Time** (hour stepper), **Reminder Mode**, and optional **Custom Sound / Voice Alert**.
5. Tap **Save**. `OccasionCalculator` computes days until next birthday, `AlarmScheduler` schedules both on-day and advance triggers, and the person appears in **People & Birthdays**, **My Day** (if upcoming within window), **Calendar** (when that date is selected), and widgets configured for `BIRTHDAYS_EVENTS`.

### Journey 6 — Importing an Exam Timetable Using Smart Import
1. Open **Quick Add → Smart Import** (or **Settings → Smart Import**).
2. **Step 1 (`SELECT_IMAGES`):** Pick one or more timetable screenshots from the gallery (uses Android photo picker / document picker).
3. Tap **Extract & Review**. ML Kit OCR processes images offline (`SmartImportOcr`), parses rows/dates/times (`SmartImportParser`), and flags duplicates against existing records (`SmartImportDuplicateDetector`).
4. **Step 2 (`REVIEW_AND_CONFIGURE`):** Inspect each detected item, toggle include/exclude checkboxes, change destination (`AUTO_DETECT` / `TASK` / `REMINDER` / `EVENT` / `BIRTHDAY` / `PERSON`), edit title/date/time/notes, or apply bulk reminder defaults.
5. Tap **Import Selected**. `SmartImportSaver` writes approved entities to Room and schedules alarms.
6. **Step 3 (`COMPLETED`):** Review summary counts and return to the app.

### Journey 7 — Completing a Task Through a Persistent Notification
1. In **Settings → Reminders & Notifications**, enable **Persistent Notifications**, choose **Scope** (`All tasks with reminders` or `Important tasks only`), and choose **Behavior** (`Pinned until completed` or `Dismissible, stays when tapped`).
2. When a task reminder fires, it stays pinned in the notification shade.
3. Without opening the app, tap the **Complete** action directly on the notification.
4. `ReminderReceiver` marks the task completed (or advances it to the next occurrence if recurring), records completion history, dismisses the notification, cancels any pending alarm, and triggers `TymoraWidgetUpdater`.

### Journey 8 — Using a Home-Screen Widget
1. Long-press the Android home screen → **Widgets → Tymora** → choose **Small**, **Medium**, or **Large**.
2. `TymoraWidgetConfigActivity` launches automatically (or later via the widget's **Settings** gear icon).
3. Select **Content Mode** (e.g., `ALL`, `TASKS_AND_REMINDERS`, `TASKS_ONLY`, `REMINDERS_ONLY`, `BIRTHDAYS_EVENTS`), **Time Scope** (`TODAY` or `UPCOMING`), **Theme** (`DARK`, `LIGHT`, `TRANSPARENT`), and **Density** (`DETAILED` or `COMPACT`), then tap **Save Widget**.
4. From the home screen, the user can view live counts/progress, tap an item to open it directly in Tymora (`MainActivity` with deep-link extra), tap **+** to launch Quick Add, tap **Refresh** to force redraw, or tap **Settings** to reconfigure the widget.

---

## 7. Redesign Guardrails & Verified Source Quirks

When redesigning Tymora in Google Stitch or another tool, **do not lose any existing feature**, and explicitly decide whether to fix or preserve these 18 verified implementation quirks:

1. **Unused `navigation-compose:2.8.5`** dependency in Gradle; app uses pure state-driven navigation.
2. **Theme mismatch on secondary Activities:** `AlarmActivity` and `TymoraWidgetConfigActivity` do not read DataStore theme/dynamic-color preferences (always `SYSTEM`, `useDynamicColor = false`).
3. **Birthday/Event Alarm scheduling:** `AlarmScheduler.schedulePersonBirthday` and `scheduleEvent` always call `setExactAndAllowWhileIdle` instead of `setAlarmClock` even when `reminderMode == ALARM`.
4. **Birthday custom sound channel:** `NotificationHelper.showBirthdayNotification` routes to `CHANNEL_REMINDER_VIB_ONLY` whenever `customSoundUri` is non-blank (and `PersonEntity` has no `soundEnabled`/`vibrationEnabled` fields).
5. **Date/time picker inconsistency:** `EventEditorSheet` and `PersonEditorSheet` use `◀/▶` steppers and `+1 hr` increment buttons instead of Material `DatePickerDialog` / `TimePicker`.
6. **Hidden Event sound/vibration toggles:** `EventEditorSheet` holds `soundEnabled`/`vibrationEnabled` state from entity/default `true`, but renders **no switches** for them.
7. **Multi-image Share limitation:** `MainActivity.extractImageUri()` reads only `firstOrNull()` on `ACTION_SEND_MULTIPLE`.
8. **My Day upcoming occasions cap:** Capped at `.take(6)`.
9. **Progress vs. My Day completed-today count:** `My Day` uses `maxOf(completedTodayTasks.size, completedTodayHistoryCount)`, whereas `Progress` uses `history.count` only; `categoryBreakdown` is capped at `.take(5)`.
10. **Smart Import destinations:** Supports `AUTO_DETECT`, `REMINDER`, `TASK`, `EVENT`, `BIRTHDAY`, `PERSON` — cannot import directly into `Ideas & Memory` or `Save Anything`.
11. **Non-interactive UpcomingBanner chips:** In `PeopleEventsScreen`, `UpcomingBanner` renders `SuggestionChip`s with empty `onClick = {}`.
12. **No Voice Alert picker in `SaveAnythingSheet`:** Supports `Notification`/`Continuous Alarm`, `Sound`, `Vibration`, but omits `SoundPickerControl`.
13. **Quick Add `REMINDER` constraints:** Offers only `Today`/`Tomorrow` (no `Next Week`) and fixed time presets (`9:00 AM`, `2:00 PM`, `6:00 PM`, `8:00 PM`).
14. **Missing delete confirmation dialogs:** `PersonEditorSheet` and `EventEditorSheet` delete immediately on tap (unlike `IdeaEditorSheet`, `SaveAnythingSheet`, `VoiceRecorderSheet`).
15. **Incomplete restore snackbar:** `MainActivity` backup import snackbar summarizes tasks, ideas, and saved items, omitting categories, people, events, and history counts.
16. **Outdated Settings backup copy:** Description mentions *"tasks, checklists, categories, history, and preferences"*, omitting people, events, ideasMemory, and savedItems that are actually backed up.
17. **Calendar dots limitation:** `MonthGrid` and `WeekStrip` render dots for active incomplete tasks only — birthdays and events appear in the selected-day list below but have no indicator dots.
18. **Backup gaps:** `BackupManager` v4 omits `voice_recordings` table + `.m4a` audio files, `saved_media`/`person_avatars` image files, `ideas_memory.sourceSavedItemId`, and `tymora_widget_prefs`. `Replace` mode does not delete `voice_recordings`.
19. **Hardcoded pastel badge colors in dark mode:** `SaveAnythingScreen` YouTube (`#FEE2E2`/`#991B1B`) and Instagram (`#F3E8FF`/`#6B21A8`) badges do not adapt to dark mode.
20. **Voice recorder hard cap:** `MediaRecorder.setMaxDuration(60_000)` (60 seconds), unsaved drafts deleted on dispose.

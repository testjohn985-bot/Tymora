# Tymora — Screen & UI Surface Inventory

> Complete source-code-verified catalog of every Activity, screen, sub-tab, full-screen overlay, modal bottom sheet, dialog, overflow menu, notification surface, and widget layout in **Tymora v2.1.0** (`com.cadence.tasks`).

---

## 1. Activities

### 1.1 `MainActivity`
- **File:** `MainActivity.kt`
- **Purpose:** Single-activity host for the Compose app, state-driven navigation shell, modal sheet/dialog coordinator, Share Sheet receiver, SAF backup launchers, and runtime permission requester.
- **Chrome:** Material 3 `Scaffold` with `SnackbarHost`, 5-item bottom `NavigationBar` (`Tasks`, `Calendar`, `People`, `Library`, `Settings`), and context-aware floating action button (`Icons.Rounded.Add`, hidden on `Settings`).
- **Sub-Tabs:**
  - Under `TASKS`: `SecondaryTabRow` (`My Day`, `All Tasks`, `Progress`).
  - Under `LIBRARY`: `SecondaryTabRow` (`Ideas & Memory`, `Save Anything`).
- **Special Behavior:** When `showSmartImport == true`, `SmartImportScreen` replaces the entire `Scaffold` (full-screen overlay with `BackHandler`).

### 1.2 `AlarmActivity`
- **File:** `alarm/AlarmActivity.kt`
- **Purpose:** Full-screen ringing alarm UI displayed over the lock screen (`showOnLockScreen`, `turnScreenOn`, `excludeFromRecents`).
- **Layout & Sections:** Pulsing/accent alarm icon, alarm label/title, optional time/category context, quick snooze chip/button row (`5m`, `10m`, `15m`, `30m`, `Custom`), primary **Dismiss** button, and **Complete** button (shown for non-occasion alarms only).
- **Dialogs:** Custom Snooze input dialog (`1–240` minutes).
- **Note:** Uses `CadenceTheme` with default params (`SYSTEM`, `useDynamicColor = false`) rather than DataStore theme preferences.

### 1.3 `TymoraWidgetConfigActivity`
- **File:** `widget/TymoraWidgetConfigActivity.kt`
- **Purpose:** Configuration screen launched automatically when adding a Tymora widget or tapping its gear icon (`APPWIDGET_CONFIGURE`).
- **Layout & Sections:** Title/preview header, **Content Mode** selector (`ALL`, `TASKS_AND_REMINDERS`, `TASKS_ONLY`, `REMINDERS_ONLY`, `BIRTHDAYS_EVENTS`), **Time Scope** (`TODAY` / `UPCOMING`), **Theme** (`DARK` / `LIGHT` / `TRANSPARENT`), **Density** (`DETAILED` / `COMPACT`), and **Save Widget** button.
- **Exit Points:** Sets `RESULT_OK` with `EXTRA_APPWIDGET_ID` and triggers `TymoraWidgetUpdater`; Cancel/Back exits with `RESULT_CANCELED`.
- **Note:** Uses `CadenceTheme` with default params (`SYSTEM`, `useDynamicColor = false`).

---

## 2. Primary Screens (Inside `MainActivity`)

### 2.1 `MyDayScreen` (**Tasks → My Day**)
- **File:** `ui/screens/MyDayScreen.kt` (960 lines)
- **Purpose:** Daily focus dashboard and default app start screen.
- **Layout Structure:** Scrollable `LazyColumn` featuring:
  1. Greeting / today's date header.
  2. Daily summary metrics card (due today, overdue, completed today, progress).
  3. **Overdue** tasks section (when non-empty).
  4. **Due Today / Upcoming Today** tasks section using `TaskCard`.
  5. **Upcoming Birthdays & Events** section (capped at `.take(6)`).
  6. **Completed Today** collapsible/summary section.
- **Controls:** Task checkboxes, inline subtask checkboxes, snooze button, tap card to edit, tap birthday/event card to edit, quick-add actions.
- **Empty State:** Friendly all-clear message when no active tasks are due today or overdue.
- **Entry / Exit:** Default tab `AppTab.TASKS`, sub-tab `0`. Exits to `TaskEditorSheet`, `SnoozeDialog`, `PersonEditorSheet`, `EventEditorSheet`, or `QuickAddDialog` (via FAB).

### 2.2 `TasksScreen` (**Tasks → All Tasks**)
- **File:** `ui/screens/TasksScreen.kt` (388 lines)
- **Purpose:** Searchable, filterable backlog of all tasks.
- **Layout Structure:**
  1. Search input bar with clear button.
  2. Horizontal scrollable filter chips + **Filters** button opening an internal modal filter bottom sheet.
  3. Scrollable list of `TaskCard`s.
- **Internal Bottom Sheet:** Task Filter sheet (status, category, priority, reminder mode, reset/clear filters).
- **Empty State:** Differentiates between no tasks created yet vs. no tasks matching current search/filters.
- **Entry / Exit:** `AppTab.TASKS`, sub-tab `1`. Opens `TaskEditorSheet`, `SnoozeDialog`, `QuickAddDialog`.

### 2.3 `ProgressScreen` (**Tasks → Progress**)
- **File:** `ui/screens/ProgressScreen.kt` (339 lines)
- **Purpose:** Offline productivity metrics, streaks, trends, and completion log.
- **Layout Structure:** Scrollable `LazyColumn` containing:
  1. Summary KPI cards (completion rate, current streak, best streak, completed today).
  2. 7-day weekly activity bar/trend card.
  3. Category breakdown card (top `.take(5)` categories with proportional bars).
  4. Recent `completion_history` timeline rows.
- **Empty State:** Clean zero-state copy when no completions have been logged yet.
- **Note:** `Completed Today` derives from `completion_history` count only (unlike `MyDayScreen`, which takes `maxOf(completedTodayTasks.size, completedTodayHistoryCount)`).

### 2.4 `CalendarScreen` (**Calendar**)
- **File:** `ui/screens/CalendarScreen.kt` (473 lines)
- **Purpose:** Unified date-centric schedule view for tasks, birthdays, and events.
- **Layout Structure:**
  1. `SingleChoiceSegmentedButtonRow` (`Day`, `Week`, `Month` — default `MONTH`).
  2. Navigation header (previous/next period, current month/week/day label, Today jump control).
  3. `MonthGrid`, `WeekStrip`, or Day header view.
  4. Selected-day agenda list grouping tasks (`TaskCard`), birthdays, and important events.
- **Controls:** Date cell taps, segmented toggle, add task for selected date (`editorInitialDate` pre-filled).
- **Known Visual Gap:** Indicator dots in `MonthGrid` and `WeekStrip` render only for active incomplete tasks (`tasksByDate`), not birthdays or events.
- **Empty State:** Empty agenda message for the selected date.

### 2.5 `PeopleEventsScreen` (**People**)
- **File:** `ui/screens/PeopleEventsScreen.kt` (684 lines)
- **Purpose:** Manage people/birthdays and important events in one hub.
- **Layout Structure:**
  1. Internal `SecondaryTabRow`:
     - `0`: `"People & Birthdays (${people.size})"` (`Icons.Rounded.Cake`)
     - `1`: `"Important Events (${events.size})"` (`Icons.Rounded.Event`)
  2. Search/filter controls and optional `UpcomingBanner` (displays non-interactive `SuggestionChip`s — `onClick = {}`).
  3. Cards showing avatar/initial, relationship, countdown badge, turning age (for birthdays), event type badge, reminder indicator, and tap-to-edit.
- **Empty States:** Distinct empty states for no people added and no events added.
- **Entry / Exit:** `AppTab.PEOPLE` (`EXTRA_OPEN_TAB = "people"`). Opens `PersonEditorSheet`, `EventEditorSheet`, or `QuickAddDialog` (via FAB).

### 2.6 `IdeasMemoryScreen` (**Library → Ideas & Memory**)
- **File:** `ui/screens/IdeasMemoryScreen.kt` (565 lines)
- **Purpose:** No-reminder vault for ideas, personal notes, important info, thoughts, and plans.
- **Layout Structure:**
  1. Search bar.
  2. Filter chip row (`All`, `Pinned`, `IdeaCategory` types, and folder chips).
  3. List of `IdeaMemoryCard`s (pinned sorted first) showing title, content preview, type chip, folder label, tags, pin toggle icon, and overflow menu.
- **Overflow Menu (`IdeaMemoryCard`):** `Edit`, `Pin` / `Unpin`, `Copy Text`, `Convert to Task`, `Delete`.
- **Confirmation Dialogs:** Delete idea confirmation dialog.
- **Empty State:** Dedicated empty state for blank vault vs. filtered search.
- **Entry / Exit:** `AppTab.LIBRARY`, sub-tab `0` (`EXTRA_OPEN_TAB = "ideas"`). FAB opens `IdeaEditorSheet`.

### 2.7 `SaveAnythingScreen` (**Library → Save Anything**)
- **File:** `ui/screens/SaveAnythingScreen.kt` (761 lines)
- **Purpose:** Offline bookmark/vault screen for YouTube, Instagram, websites, images, quotes, and shared text.
- **Layout Structure:**
  1. Search bar.
  2. Filter chip row (`All`, `Pinned`, `Unviewed`, `SavedContentType` filters, category filters).
  3. List of `SavedItemCard`s showing thumbnail preview (if present), platform/content-type badge, title, URL/snippet preview, category, tags, linked reminder pill (if `linkedTaskId != null`), viewed/pinned indicators, quick open-link button, and overflow menu.
- **Overflow Menu (`SavedItemCard`):** `Open Link` (when valid URL), `Edit / Reminder`, `Pin` / `Unpin`, `Mark Viewed` / `Mark Unviewed`, `Copy Link / Text`, `Convert to Task`, `Move to Ideas`, `Delete`.
- **Confirmation Dialogs:** Move to Ideas confirmation dialog; Delete saved item dialog (with checkbox/option to also delete linked reminder task).
- **Known Visual Note:** YouTube (`#FEE2E2`/`#991B1B`) and Instagram (`#F3E8FF`/`#6B21A8`) badges use hardcoded light pastel colors even in dark mode.
- **Entry / Exit:** `AppTab.LIBRARY`, sub-tab `1` (`EXTRA_OPEN_TAB = "saved"` or `"save_anything"`, or Share Sheet). FAB opens `SaveAnythingSheet`.

### 2.8 `SettingsScreen` (**Settings**)
- **File:** `ui/screens/SettingsScreen.kt` (570 lines)
- **Purpose:** Global preferences, voice library, permissions, categories, Smart Import shortcut, and backup/restore.
- **Sections:**
  1. **Appearance:** Theme selector (`System default`, `Light`, `Dark`) + `Use dynamic color` toggle (Android 12+).
  2. **Reminders & Alarms:** Default snooze duration (dialog with presets + custom `1–240`), default sound toggle, default vibration toggle, default alarm sound (`SoundPickerControl` with voice recording library).
  3. **Persistent Notifications:** Master toggle, Scope (`ALL_TASKS` / `IMPORTANT_ONLY`), Behavior (`STICKY_ONGOING` / `RETAIN_ON_TAP`).
  4. **Permissions Health:** Status rows for `POST_NOTIFICATIONS` and `SCHEDULE_EXACT_ALARM` with request/settings buttons.
  5. **Categories:** List of existing categories with color dots, edit/delete actions, and add-category dialog.
  6. **Tools / Smart Import:** Button launching `SmartImportScreen`.
  7. **Backup & Restore:** **Export Backup** (JSON) and **Import Backup** (opens Restore Mode dialog: `Merge` vs. `Replace`). *(Note: helper copy currently mentions "tasks, checklists, categories, history, and preferences" and does not mention people, events, ideasMemory, or savedItems.)*
- **Dialogs:** `NewCategoryDialog` / edit category dialog, Custom Default Snooze dialog, Restore Mode confirmation dialog (`Merge` vs. `Replace`), Voice Recording rename/delete dialogs (via `SoundPickerControl`/`VoiceRecorderSheet`).

### 2.9 `SmartImportScreen` (Full-Screen Overlay)
- **File:** `ui/screens/SmartImportScreen.kt` (1513 lines)
- **Purpose:** 3-step offline OCR import flow replacing the main `Scaffold`.
- **Steps:**
  1. **`SELECT_IMAGES`:** Empty dropzone/CTA to choose one or multiple images from gallery/documents, thumbnail strip with remove button, **Extract & Review** CTA.
  2. **`REVIEW_AND_CONFIGURE`:** Summary bar (detected count, selected count, duplicates flagged), bulk reminder default controls (mode, sound/vib, default time), list of editable candidate cards with include checkbox, destination selector (`AUTO_DETECT`, `REMINDER`, `TASK`, `EVENT`, `BIRTHDAY`, `PERSON`), inline edit dialog / per-item reminder dialog, duplicate warning badge, Material `DatePickerDialog` and `TimePicker`, and **Import Selected** CTA.
  3. **`COMPLETED`:** Success icon, breakdown of imported counts, and **Done** button returning to previous tab.
- **Loading / Error States:** OCR progress indicator during extraction; inline error banner if no text found or extraction fails.
- **Back Behavior:** Handled via `BackHandler` to step back or close overlay.

---

## 3. Modal Bottom Sheets

| Sheet | File | Purpose & Key Controls |
| --- | --- | --- |
| `QuickAddDialog` | `ui/components/QuickAddDialog.kt` (546 lines) | Multi-mode quick creator (`Task`, `Reminder`, `Event`, `Idea`), quick date/time chips, `SoundPickerControl`, plus launch buttons for **Save Link / Media** and **Smart Import**. *(Gap: `REMINDER` mode has only `Today`/`Tomorrow` and 4 fixed times.)* |
| `TaskEditorSheet` | `ui/components/TaskEditorSheet.kt` (750 lines) | Full task editor: title, notes, Material `DatePickerDialog` & `TimePicker`, Reminder Mode (`NONE`/`NOTIFICATION`/`ALARM`), Sound/Vibration toggles, `SoundPickerControl`, Recurrence selector (type/interval/weekday mask), Priority chips, Category selector + inline `+ New` category dialog, Tags CSV, Subtasks checklist editor, Save & Delete actions. |
| `IdeaEditorSheet` | `ui/components/IdeaEditorSheet.kt` (411 lines) | Create/edit no-reminder entry: title, content, `IdeaCategory` chips, folder picker/input, tags CSV, pin toggle, Save & Delete (with confirmation dialog). |
| `SaveAnythingSheet` | `ui/components/SaveAnythingSheet.kt` (978 lines) | Create/edit saved item or handle incoming Share Sheet: URL/text auto-parse button (`SaveAnythingParser`), `SavedContentType` chips, title, URL, note, sharedText, category picker/input, tags CSV, local thumbnail picker/preview/remove, pin/viewed toggles, optional linked reminder section (`DatePickerDialog`, `TimePicker`, `Notification`/`Continuous Alarm`, `Sound`, `Vibration`, Cancel Reminder — **no `SoundPickerControl`**), Open Link button, Delete (with optional "also delete linked reminder" toggle). |
| `PersonEditorSheet` | `ui/components/PersonEditorSheet.kt` (553 lines) | Create/edit person & birthday: local avatar picker/remove, name, relationship, `◀/▶` birth month/day & optional year steppers, notes, gift ideas, advance reminder days, `+1 hr` time stepper, Reminder Mode, `SoundPickerControl`, Save & immediate Delete (**no confirmation dialog**). |
| `EventEditorSheet` | `ui/components/EventEditorSheet.kt` (500 lines) | Create/edit important event: title, `EventType` chips, optional linked `Person` selector, `◀/▶` date stepper, `hasTime` toggle + `+1 hr` stepper, description, recurrence selector, advance reminder days, Reminder Mode, `SoundPickerControl`, Save & immediate Delete (**no confirmation dialog**; **no UI switches for `soundEnabled`/`vibrationEnabled`**). |
| `VoiceRecorderSheet` | `ui/components/VoiceRecorderSheet.kt` (662 lines) | Record personal voice alerts (max 60s), waveform/timer indicator, preview playback, title input, saved voice clips list with select, play/stop, rename, and safe delete. |
| Task Filter Sheet | Inside `TasksScreen.kt` | Filter tasks by status, category, priority, and reminder mode. |

---

## 4. Dialogs & Popups

| Dialog | Location | Trigger & Behavior |
| --- | --- | --- |
| `SnoozeDialog` | `ui/components/SnoozeDialog.kt` (87 lines) | Triggered from task snooze buttons; quick presets + custom minutes (`1–240`). |
| Custom Snooze Dialog | `AlarmActivity.kt`, `SettingsScreen.kt` | Numeric input validated to `1–240` minutes. |
| `NewCategoryDialog` / Edit Category | `TaskEditorSheet.kt`, `SettingsScreen.kt` | Category name input + 8 color swatches. |
| Delete Idea Confirmation | `IdeasMemoryScreen.kt`, `IdeaEditorSheet.kt` | Confirms permanent deletion of an `IdeaMemoryEntity`. |
| Delete Saved Item Confirmation | `SaveAnythingScreen.kt`, `SaveAnythingSheet.kt` | Confirms deletion with option to also delete linked reminder task. |
| Move to Ideas Confirmation | `SaveAnythingScreen.kt` | Confirms copying/moving saved item content into `Ideas & Memory`. |
| Rename Voice Recording Dialog | `VoiceRecorderSheet.kt` / `SoundPickerControl.kt` | Renames an existing `VoiceRecordingEntity`. |
| Voice Recording In-Use Delete Warning | `VoiceRecorderSheet.kt` / `SoundPickerControl.kt` | Shows count and up to 4 referencing reminder titles before confirming deletion. |
| Restore Mode Dialog | `SettingsScreen.kt` | Lets user pick `Merge` vs. `Replace` when importing a JSON backup. |
| Material `DatePickerDialog` & `TimePicker` | `TaskEditorSheet.kt`, `SaveAnythingSheet.kt`, `SmartImportScreen.kt` | Standard Material 3 date/time pickers. |
| Per-Item Reminder & Custom Timing Dialogs | `SmartImportScreen.kt` | Override reminder mode, date, time, or sound per extracted OCR item. |

---

## 5. Notification Surfaces

| Surface | Channel ID | Actions & Behavior |
| --- | --- | --- |
| Task / Saved Item Reminder | `cadence_reminder_sv`, `cadence_reminder_s`, `cadence_reminder_v`, `cadence_reminder_silent` | `Complete`, `Snooze <X>m`, `Open` (or `Open Link` / `Open Saved` for linked saved items). Respects persistent notification settings (`ongoing` or `retain on tap`). |
| Ringing Alarm Foreground Notification | `cadence_alarm_ringing` | `VISIBILITY_PUBLIC`, silent channel (audio played by service), full-screen intent to `AlarmActivity`, actions: `Dismiss`, plus `Snooze <X>m` (non-occasion only). |
| Birthday Notification (on-day / advance) | `tymora_birthdays` (or `cadence_reminder_v` when `customSoundUri` set) | `Open People` action deep-linking to `People` tab. |
| Event Notification (on-day / advance) | `tymora_events` | `Open Events` action deep-linking to `People` tab. |
| Voice Alert Playback Notification | (playback notification) | `Stop` button to halt preview playback. |

---

## 6. Home-Screen Widget Layouts

| Layout XML | Widget Size (`minWidth × minHeight`) | Contents |
| --- | --- | --- |
| `widget_small.xml` | `110dp × 110dp` (resizable) | Header icon/title, today's summary count/progress bar, 1–2 compact lines or top upcoming item, quick add (`+`) & settings/refresh icons. |
| `widget_medium.xml` | `250dp × 110dp` (resizable) | Header with title, count/progress, refresh/add/settings buttons, scrollable/stacked card list of top tasks/reminders/occasions styled by selected theme & density. |
| `widget_large.xml` | `250dp × 250dp` (resizable) | Full header + progress bar + action buttons, larger stacked list of items/occasions with density toggle (`DETAILED`/`COMPACT`) and optional occasion header styling. |

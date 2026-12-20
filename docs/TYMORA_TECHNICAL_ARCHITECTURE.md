# Tymora — Technical Architecture Specification

> Source-code-verified technical architecture of **Tymora v2.1.0** (`com.cadence.tasks`). Cross-referenced with [TYMORA_MASTER_SPEC.md](./TYMORA_MASTER_SPEC.md). No secrets, signing credentials, tokens, or personal information are included.

---

## 1. Tech Stack & Build Configuration

| Component | Version / Value |
| --- | --- |
| **Language** | Kotlin `2.0.21` (JVM target `17`) |
| **UI Framework** | Jetpack Compose (BOM `2024.12.01`: `ui`, `ui-graphics`, `ui-tooling-preview`, `material3`, `material-icons-extended`) |
| **Android Gradle Plugin** | `8.7.3` |
| **Gradle Wrapper** | `8.10.2` |
| **Annotation Processing** | KSP `2.0.21-1.0.28` |
| **SDK Versions** | `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35` |
| **App ID / Namespace** | `com.cadence.tasks` (debug: `.debug`, `-debug`) |
| **Version** | `versionName = "2.1.0"`, `versionCode = ciVersionCode ?: 3` |
| **Minification** | `isMinifyEnabled = false` on release |
| **Signing** | Release signing reads environment variables (`TYMORA_KEYSTORE_PATH`, etc.), falling back to debug signing when unset |
| **ProGuard Rules** | Keeps `kotlinx.serialization` annotations, `Companion`, serializers, and `com.cadence.tasks.**$$serializer` |

### Key Dependencies (`app/build.gradle.kts`)
- `androidx.core:core-ktx:1.15.0`
- `androidx.lifecycle:lifecycle-runtime-ktx/compose/viewmodel-compose:2.8.7`
- `androidx.activity:activity-compose:1.9.3`
- `androidx.navigation:navigation-compose:2.8.5` *(declared in Gradle but unused — pure state-driven navigation)*
- `androidx.room:room-runtime/ktx/compiler:2.6.1`
- `androidx.datastore:datastore-preferences:1.1.1`
- `org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3`
- `com.google.mlkit:text-recognition:16.0.1` (offline Latin OCR)

---

## 2. Package & File Structure (`android-app/app/src/main/java/com/cadence/tasks/`)

```text
com.cadence.tasks/
├── CadenceApplication.kt           # Manual DI container (AppContainer) + notification channel init
├── MainActivity.kt                 # Single-activity host, state-driven nav, share intents, modal sheets
├── alarm/
│   ├── AlarmActivity.kt            # Lock-screen full-screen alarm UI
│   ├── AlarmForegroundService.kt   # Looping audio playback foreground service (mediaPlayback)
│   ├── AlarmScheduler.kt           # AlarmManager scheduling & cancellation
│   ├── BootReceiver.kt             # Reboot/update/time/timezone/permission recovery receiver
│   ├── NotificationHelper.kt       # 7 notification channels & notification builders
│   └── ReminderReceiver.kt         # Broadcast receiver for triggers & inline notification actions
├── data/
│   ├── backup/
│   │   └── BackupManager.kt        # Offline JSON export/import (schemaVersion = 4)
│   ├── local/
│   │   ├── CadenceDao.kt           # Room DAO queries & reactive Flows
│   │   ├── CadenceDatabase.kt      # Room DB v5 & migrations 1->2..4->5
│   │   ├── Converters.kt           # Enum/Type converters
│   │   └── Entities.kt             # 9 Room @Entity classes
│   ├── model/
│   │   └── Enums.kt                # 13 domain & UI enums
│   ├── preferences/
│   │   └── UserPreferences.kt      # DataStore (cadence_settings) repository
│   └── repository/
│       └── TaskRepository.kt       # Coordination layer between DAO, AlarmScheduler, widgets
├── domain/
│   ├── OccasionCalculator.kt       # Next birthday/event date, countdown, turning age
│   ├── RecurrenceCalculator.kt     # Next due date for recurring tasks/events
│   └── SaveAnythingParser.kt       # Offline URL/platform/title/text classifier
├── importfeature/
│   ├── SmartImportModels.kt        # Candidate draft & destination models
│   ├── SmartImportOcr.kt           # ML Kit Latin text recognizer wrapper
│   ├── SmartImportParser.kt        # Heuristic schedule/timetable/occasion parser
│   ├── SmartImportDuplicateDetector.kt # Duplicate detection against DB records
│   └── SmartImportSaver.kt         # Persists approved drafts & schedules alarms
├── ui/
│   ├── components/                 # 10 reusable sheets, dialogs, and controls
│   │   ├── EventEditorSheet.kt
│   │   ├── IdeaEditorSheet.kt
│   │   ├── PersonEditorSheet.kt
│   │   ├── QuickAddDialog.kt
│   │   ├── SaveAnythingSheet.kt
│   │   ├── SnoozeDialog.kt
│   │   ├── SoundPickerControl.kt
│   │   ├── TaskCard.kt
│   │   ├── TaskEditorSheet.kt
│   │   └── VoiceRecorderSheet.kt
│   ├── screens/                    # 9 screens
│   │   ├── CalendarScreen.kt
│   │   ├── IdeasMemoryScreen.kt
│   │   ├── MyDayScreen.kt
│   │   ├── PeopleEventsScreen.kt
│   │   ├── ProgressScreen.kt
│   │   ├── SaveAnythingScreen.kt
│   │   ├── SettingsScreen.kt
│   │   ├── SmartImportScreen.kt
│   │   └── TasksScreen.kt
│   ├── theme/
│   │   └── Theme.kt                # Light/Dark/Dynamic Material 3 theme & typography
│   └── viewmodel/
│       └── MainViewModel.kt        # Central MVVM StateFlow store & action dispatcher
└── widget/
    ├── TymoraWidgetConfigActivity.kt
    ├── TymoraWidgetProviders.kt    # Small, Medium, Large AppWidgetProviders
    ├── TymoraWidgetUpdater.kt      # RemoteViews builder & broadcast updater
    └── WidgetPreferences.kt        # SharedPreferences (tymora_widget_prefs)
```

---

## 3. Architecture & State Management

- **Pattern:** Single-activity MVVM with manual dependency injection (`CadenceApplication.AppContainer`).
- **Reactive State:** `MainViewModel` exposes Room `Flow`s converted to `StateFlow` (tasks with subtasks, categories, completion history, people, events, voice recordings, ideas & memory, saved items, `UserSettings`, permission status).
- **UI State:** `MainActivity` owns ephemeral navigation and modal states (active tab/sub-tab, sheet open flags, editing entities, incoming share drafts, snackbar state).

---

## 4. Database Schema — Room v5 (`cadence_database`, `exportSchema = false`)

### 4.1 Tables (9 Entities)

| Table | Primary Key | Key Columns | Foreign Keys & Indices |
| --- | --- | --- | --- |
| `categories` | `id` | `name`, `colorHex` (`Long`), `sortOrder` (`Int`) | Seeded defaults: `Personal` (`0xFF3559E0`), `Work` (`0xFF0F766E`), `Health` (`0xFF15803D`), `Errands` (`0xFFD97706`) |
| `tasks` | `id` | `title`, `notes`, `dueAtMillis?`, `reminderMode`, `soundEnabled`, `vibrationEnabled`, `customSoundUri?`, `customSoundTitle?`, `recurrenceType`, `recurrenceInterval`, `recurrenceDaysMask`, `priority`, `categoryId?`, `tagsCsv`, `isCompleted`, `completedAtMillis?`, `snoozedUntilMillis?`, `createdAtMillis`, `updatedAtMillis` | FK: `categoryId → categories.id (SET_NULL)`. Indices: `categoryId`, `dueAtMillis`, `isCompleted` |
| `subtasks` | `id` | `taskId`, `title`, `isDone`, `sortOrder` | FK: `taskId → tasks.id (CASCADE)`. Index: `taskId` |
| `completion_history` | `id` | `taskId?`, `title`, `categoryName`, `priority`, `completedAtMillis` | Index: `completedAtMillis` |
| `people` | `id` | `name`, `relationship` (`"Friend"`), `birthMonth?`, `birthDay?`, `birthYear?`, `profilePictureUri?`, `notes`, `giftIdeas`, `advanceReminderDays`, `reminderTimeHour` (`9`), `reminderTimeMinute` (`0`), `reminderMode` (`NOTIFICATION`), `customSoundUri?`, `customSoundTitle?`, `createdAtMillis` | Index: `name` |
| `events` | `id` | `title`, `eventType` (`SPECIAL_OCCASION`), `personId?`, `eventDateMillis`, `hasTime`, `description`, `recurrenceType`, `reminderMode`, `advanceReminderDays`, `soundEnabled`, `vibrationEnabled`, `customSoundUri?`, `customSoundTitle?`, `createdAtMillis` | FK: `personId → people.id (SET_NULL)`. Indices: `eventDateMillis`, `personId` |
| `voice_recordings` | `id` | `title`, `filePath`, `durationMillis`, `createdAtMillis` | Index: `createdAtMillis` |
| `ideas_memory` | `id` | `title`, `content`, `entryType` (`IDEA`), `folderName` (`"General"`), `tagsCsv`, `isPinned`, `sourceSavedItemId?`, `createdAtMillis`, `updatedAtMillis` | Indices: `isPinned`, `updatedAtMillis`, `folderName` |
| `saved_items` | `id` | `title`, `url`, `note`, `sharedText`, `contentType` (`OTHER`), `categoryName` (`"General"`), `tagsCsv`, `thumbnailPath?`, `isPinned`, `isViewed`, `linkedTaskId?`, `createdAtMillis`, `updatedAtMillis` | FK: `linkedTaskId → tasks.id (SET_NULL)`. Indices: `isPinned`, `contentType`, `createdAtMillis`, `linkedTaskId` |

### 4.2 Migrations
- `MIGRATION_1_2`: Adds `customSoundUri` and `customSoundTitle` to `tasks`.
- `MIGRATION_2_3`: Creates `people` and `events`.
- `MIGRATION_3_4`: Creates `voice_recordings`.
- `MIGRATION_4_5`: Creates `ideas_memory` and `saved_items`.

### 4.3 Domain & UI Enums (`Enums.kt`)
- `ReminderMode`: `NONE`, `NOTIFICATION`, `ALARM`
- `RecurrenceType`: `NONE`, `DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY`, `CUSTOM`
- `Priority`: `LOW(1)`, `MEDIUM(2)`, `HIGH(3)`, `URGENT(4)`
- `ThemeMode`: `SYSTEM`, `LIGHT`, `DARK`
- `EventType`: `ANNIVERSARY`, `SPECIAL_OCCASION`, `MEETING`, `FAMILY`, `MILESTONE`, `CUSTOM`
- `PersistentNotificationScope`: `ALL_TASKS`, `IMPORTANT_ONLY`
- `PersistentNotificationBehavior`: `STICKY_ONGOING`, `RETAIN_ON_TAP`
- `WidgetContentMode`: `ALL`, `TASKS_AND_REMINDERS`, `TASKS_ONLY`, `REMINDERS_ONLY`, `BIRTHDAYS_EVENTS`
- `WidgetTimeScope`: `TODAY`, `UPCOMING`
- `WidgetThemeMode`: `DARK`, `LIGHT`, `TRANSPARENT`
- `WidgetLayoutDensity`: `DETAILED`, `COMPACT`
- `IdeaCategory`: `IDEA`, `NOTE`, `IMPORTANT_INFO`, `REMEMBER`, `PLAN`, `THOUGHT`
- `SavedContentType`: `YOUTUBE`, `INSTAGRAM`, `WEBSITE`, `IMAGE`, `TEXT`, `QUOTE`, `NOTE`, `OTHER`

---

## 5. Preferences & Local File Storage

### 5.1 DataStore (`cadence_settings`)
Keys in `UserPreferences.kt`:
- `theme_mode` (`SYSTEM`)
- `use_dynamic_color` (`false`)
- `default_snooze_minutes` (`10`, coerced `1..240`)
- `default_sound_enabled` (`true`)
- `default_vibration_enabled` (`true`)
- `default_alarm_sound_uri` (`null`)
- `default_alarm_sound_title` (`"System default alarm"`)
- `persistent_notifications_enabled` (`false`)
- `persistent_notification_scope` (`ALL_TASKS`)
- `persistent_notification_behavior` (`STICKY_ONGOING`)

### 5.2 Widget SharedPreferences (`tymora_widget_prefs`)
Stores `default_*` and `widget_${appWidgetId}_*` for `content`, `scope`, `theme`, `density`. Defaults: `ALL`, `TODAY`, `DARK`, `DETAILED`.

### 5.3 Internal File Storage Directories
- `filesDir/voice_recordings/tymora_voice_<ts>.m4a` (MPEG-4/AAC, 64 kbps, 44.1 kHz, max 60 s)
- `filesDir/saved_media/saved_<ts>.jpg` (JPEG quality 86, max dimension 1280px)
- `filesDir/person_avatars/avatar_<ts>.jpg` (JPEG quality 82)

---

## 6. Backup & Restore (`BackupManager.kt`, `schemaVersion = 4`)

- **Serialization:** `kotlinx.serialization.json` (`prettyPrint = true`, `ignoreUnknownKeys = true`, `encodeDefaults = true`).
- **Included Sections:** `categories`, `tasks` (nested `subtasks`), `history`, `people`, `events`, `ideasMemory`, `savedItems`, `preferences`.
- **Replace Mode Flow:** Cancels task/person/event alarms → deletes the 7 exported tables → inserts restored rows while remapping `categoryId`, `personId`, and `linkedTaskId` (`history.taskId` reset to `null`) → applies preferences → reschedules active alarms.
- **Explicit Gaps:**
  - Does **not** export/restore `voice_recordings` table or `.m4a` audio files (and Replace mode does not clear `voice_recordings`).
  - Does **not** export/restore `saved_items.thumbnailPath` or `person_avatars` image files (raw URI/path strings are copied as-is).
  - Does **not** export `ideas_memory.sourceSavedItemId`.
  - Does **not** export `tymora_widget_prefs`.

---

## 7. Notifications, Alarms & Channels

### 7.1 Notification Channels (7)
| Channel ID | Importance | Behavior |
| --- | --- | --- |
| `cadence_reminder_sv` | HIGH | Sound + vibration `[0,250,150,250]` |
| `cadence_reminder_s` | HIGH | Sound only |
| `cadence_reminder_v` | HIGH | Vibration only |
| `cadence_reminder_silent` | DEFAULT | Silent |
| `tymora_birthdays` | HIGH | Vibration `[0,200,120,200]` *(Note: custom sound URI currently routes to `cadence_reminder_v`)* |
| `tymora_events` | HIGH | Vibration `[0,250,150,250]` |
| `cadence_alarm_ringing` | HIGH | Sound `null` (service plays audio), `VISIBILITY_PUBLIC` |

### 7.2 Notification IDs & `AlarmManager` Request Codes
| Entity / Trigger | Notification ID | Alarm Request Code | Scheduling API |
| --- | --- | --- | --- |
| Task reminder | `10_000 + taskId` | `taskId` (showApp: `taskId + 100_000`) | `setExactAndAllowWhileIdle` |
| Task alarm | `50_000 + taskId` | `taskId` (showApp: `taskId + 100_000`) | `setAlarmClock` |
| Birthday (on-day / advance) | `70_000 + id` / `75_000 + id` | `200_000 + id` / `220_000 + id` | `setExactAndAllowWhileIdle` *(even for `ALARM`)* |
| Event (on-day / advance) | `80_000 + id` / `85_000 + id` | `300_000 + id` / `320_000 + id` | `setExactAndAllowWhileIdle` *(even for `ALARM`)* |

---

## 8. Android Manifest Components & Permissions

### 8.1 Components
- `MainActivity` (`exported=true`, `singleTop`, `adjustResize`; intents: `MAIN/LAUNCHER`, `SEND text/plain`, `SEND image/*`, `SEND_MULTIPLE image/*`)
- `AlarmActivity` (`exported=false`, `excludeFromRecents=true`, `singleTop`, `showOnLockScreen=true`, `turnScreenOn=true`)
- `AlarmForegroundService` (`exported=false`, `foregroundServiceType=mediaPlayback`)
- `ReminderReceiver` (`exported=false`)
- `BootReceiver` (`exported=true`; `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`)
- `TymoraSmallWidgetProvider`, `TymoraMediumWidgetProvider`, `TymoraLargeWidgetProvider` (`exported=true`; `APPWIDGET_UPDATE`, `ACTION_REFRESH_WIDGETS`, `TIME_SET`, `TIMEZONE_CHANGED`, `DATE_CHANGED`)
- `TymoraWidgetConfigActivity` (`exported=true`; `APPWIDGET_CONFIGURE`)

### 8.2 Declared Permissions (9 — Explicitly **NO `INTERNET`**)
1. `POST_NOTIFICATIONS` (Android 13+)
2. `SCHEDULE_EXACT_ALARM` (Android 12+)
3. `VIBRATE`
4. `WAKE_LOCK`
5. `FOREGROUND_SERVICE`
6. `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
7. `USE_FULL_SCREEN_INTENT`
8. `RECEIVE_BOOT_COMPLETED`
9. `RECORD_AUDIO` (runtime, requested only when recording a voice alert)

---

## 9. External Services & APIs
- **None (Network).** Tymora makes zero HTTP calls and has no remote API keys, servers, or analytics.
- **On-Device SDK:** Google ML Kit Text Recognition (`16.0.1`) runs locally inside `SmartImportOcr.kt`.

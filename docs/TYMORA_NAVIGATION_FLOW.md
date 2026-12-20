# Tymora — Navigation Architecture & Flow

> Source-code-verified navigation graph for **Tymora v2.1.0** (`com.cadence.tasks`). Cross-referenced with [TYMORA_SCREEN_INVENTORY.md](./TYMORA_SCREEN_INVENTORY.md) and [TYMORA_TECHNICAL_ARCHITECTURE.md](./TYMORA_TECHNICAL_ARCHITECTURE.md).

---

## 1. Architecture Pattern

- **State-Driven Navigation (No NavHost):** Although `androidx.navigation:navigation-compose:2.8.5` is declared in `app/build.gradle.kts`, it is **unused**. All navigation inside `MainActivity.kt` is managed via Compose state variables (`currentTab`, `tasksSubTabIndex`, `librarySubTabIndex`, `showSmartImport`, and modal boolean/nullable entity states).
- **Single-Top Launch Mode:** `MainActivity` uses `android:launchMode="singleTop"`, handling both cold-start intents and `onNewIntent(intent)` for Share Sheet, notification taps, and widget taps.
- **No Notification Trampolines:** Notifications and widgets use `PendingIntent.getActivity(...)` targeting `MainActivity` directly to comply with Android 12+ restrictions.

---

## 2. Main Navigation Structure

### 2.1 Bottom `NavigationBar` (`AppTab` Enum)

| Index | Enum | Label | Icon (`Icons.Rounded.*`) | Nested Sub-Navigation | FAB Action |
| --- | --- | --- | --- | --- | --- |
| 0 | `TASKS` | `Tasks` | `CheckCircle` | `SecondaryTabRow`: `0 = My Day`, `1 = All Tasks`, `2 = Progress` | Opens `QuickAddDialog` |
| 1 | `CALENDAR` | `Calendar` | `CalendarMonth` | `SingleChoiceSegmentedButtonRow`: `Day`, `Week`, `Month` (default `MONTH`) | Opens `QuickAddDialog` |
| 2 | `PEOPLE` | `People` | `Cake` | Internal `SecondaryTabRow`: `0 = People & Birthdays`, `1 = Important Events` | Opens `QuickAddDialog` |
| 3 | `LIBRARY` | `Library` | `Bookmarks` | `SecondaryTabRow`: `0 = Ideas & Memory`, `1 = Save Anything` | Sub-tab `0` → `IdeaEditorSheet`; Sub-tab `1` → `SaveAnythingSheet` |
| 4 | `SETTINGS` | `Settings` | `Settings` | None | Hidden |

### 2.2 Full-Screen Overlay
- **`SmartImportScreen`** replaces the entire `Scaffold` when `showSmartImport == true`.
- Internal 3-step state machine: `SELECT_IMAGES` → `REVIEW_AND_CONFIGURE` → `COMPLETED`.
- Triggered from `QuickAddDialog`, `SettingsScreen`, or `EXTRA_OPEN_TAB = "smart_import"`.

### 2.3 Back Button Behavior
- **`SmartImportScreen`:** `BackHandler` returns from `REVIEW_AND_CONFIGURE` to `SELECT_IMAGES`, or dismisses the overlay back to the active tab.
- **Modal Sheets & Dialogs:** Dismiss the topmost sheet/dialog first, resetting any draft/prefill state (e.g., `taskPrefillTitle`, `taskPrefillNotes`, `incomingShareDraft`).
- **Top-Level Tabs:** Uses standard Android activity back behavior (no custom cross-tab back stack).

---

## 3. Cross-Feature Routing & Deep Links

### 3.1 `QuickAddDialog` Routing
- `Task` / `Reminder` tab → saves directly as `TaskEntity`.
- `Event` tab → saves directly as `EventEntity`.
- `Idea` tab → saves directly as `IdeaMemoryEntity` + snackbar `"Saved to Ideas & Memory"`.
- **Save Link / Media** button → closes Quick Add, sets `currentTab = LIBRARY`, `librarySubTabIndex = 1`, opens `SaveAnythingSheet`.
- **Smart Import** button → closes Quick Add, sets `showSmartImport = true`.

### 3.2 `EXTRA_OPEN_TAB` Intent Extra Values
Handled by `MainActivity`:
- `"tasks"` → `AppTab.TASKS`
- `"my_day"` → `AppTab.TASKS`, sub-tab `0`
- `"progress"` → `AppTab.TASKS`, sub-tab `2`
- `"calendar"` → `AppTab.CALENDAR`
- `"people"` → `AppTab.PEOPLE`
- `"ideas"` → `AppTab.LIBRARY`, sub-tab `0`
- `"saved"` / `"save_anything"` → `AppTab.LIBRARY`, sub-tab `1`
- `"settings"` → `AppTab.SETTINGS`
- `"smart_import"` → opens `SmartImportScreen` overlay

### 3.3 Item Deep-Link Extras
| Extra Key | Source | Action in `MainActivity` |
| --- | --- | --- |
| `EXTRA_OPEN_TASK_ID` / `NotificationHelper.EXTRA_TASK_ID` | Notifications, Widgets | Opens `TaskEditorSheet` for the matching task |
| `NotificationHelper.EXTRA_SAVED_ITEM_ID` + `EXTRA_LAUNCH_SAVED_URL` | Saved-item reminder notification | Switches to `LIBRARY` sub-tab `1`; if flag `true` and valid web URL, launches external browser/app via `ACTION_VIEW`, otherwise opens `SaveAnythingSheet` |
| `TymoraWidgetUpdater.EXTRA_OPEN_QUICK_ADD` | Widget `+` button | Opens `QuickAddDialog` |

### 3.4 Android Share Sheet Intents
- `ACTION_SEND` (`text/plain`) → `SaveAnythingParser.parseTextOrUrl(...)` → switches to `LIBRARY` sub-tab `1` → opens `SaveAnythingSheet` with `incomingShareDraft`.
- `ACTION_SEND` (`image/*`) → copies image URI into draft → opens `SaveAnythingSheet`.
- `ACTION_SEND_MULTIPLE` (`image/*`) → `extractImageUri()` reads `firstOrNull()` only → opens `SaveAnythingSheet`.

### 3.5 Secondary Entry Flows
- **Widget Setup / Reconfigure:** Launcher widget picker or widget gear icon → `TymoraWidgetConfigActivity` (`APPWIDGET_CONFIGURE`).
- **Ringing Alarm:** `AlarmScheduler` → `ReminderReceiver` → `AlarmForegroundService` → full-screen `AlarmActivity` (`showOnLockScreen`, `turnScreenOn`).

---

## 4. Mermaid Navigation Flowchart

```mermaid
flowchart TD
    %% External Entry Points
    EXT_LAUNCH["Launcher Icon"] --> MAIN["MainActivity (Scaffold + Bottom Nav)"]
    EXT_SHARE["Android Share Sheet<br/>SEND text/plain, image/*, SEND_MULTIPLE*"] --> PARSE["SaveAnythingParser"]
    PARSE --> LIB_SAVED
    PARSE --> SHEET_SAVED["SaveAnythingSheet (prefilled)"]
    EXT_NOTIF["Notification Tap<br/>Open / Open Link / Open People / Open Events"] --> MAIN
    EXT_WIDGET["Home-Screen Widgets<br/>Small / Medium / Large"] --> MAIN
    EXT_WIDGET_CFG["Widget Picker / Gear Icon"] --> W_CFG["TymoraWidgetConfigActivity"]
    EXT_ALARM["AlarmManager Trigger"] --> R_RCV["ReminderReceiver"]
    R_RCV --> A_SVC["AlarmForegroundService"]
    A_SVC --> A_ACT["AlarmActivity (Lock Screen)"]

    %% Bottom Navigation Tabs
    MAIN --> TAB_TASKS["Tab: Tasks"]
    MAIN --> TAB_CAL["Tab: Calendar"]
    MAIN --> TAB_PEOPLE["Tab: People"]
    MAIN --> TAB_LIB["Tab: Library"]
    MAIN --> TAB_SET["Tab: Settings"]

    %% Tasks Sub-tabs
    TAB_TASKS --> T_MYDAY["Sub-tab 0: My Day"]
    TAB_TASKS --> T_ALL["Sub-tab 1: All Tasks"]
    TAB_TASKS --> T_PROG["Sub-tab 2: Progress"]
    T_ALL --> SHEET_FILTER["Task Filter Bottom Sheet"]

    %% Calendar Modes
    TAB_CAL --> C_DAY["Day View"]
    TAB_CAL --> C_WEEK["Week View"]
    TAB_CAL --> C_MONTH["Month View (Default)"]

    %% People Sub-tabs
    TAB_PEOPLE --> P_PEOPLE["Sub-tab 0: People & Birthdays"]
    TAB_PEOPLE --> P_EVENTS["Sub-tab 1: Important Events"]

    %% Library Sub-tabs
    TAB_LIB --> LIB_IDEAS["Sub-tab 0: Ideas & Memory"]
    TAB_LIB --> LIB_SAVED["Sub-tab 1: Save Anything"]

    %% FAB & Quick Add
    TAB_TASKS -. FAB + .-> SHEET_QA["QuickAddDialog"]
    TAB_CAL -. FAB + .-> SHEET_QA
    TAB_PEOPLE -. FAB + .-> SHEET_QA
    EXT_WIDGET -. EXTRA_OPEN_QUICK_ADD .-> SHEET_QA
    LIB_IDEAS -. FAB + .-> SHEET_IDEA["IdeaEditorSheet"]
    LIB_SAVED -. FAB + .-> SHEET_SAVED

    SHEET_QA --> QA_MODES["Modes: Task | Reminder | Event | Idea"]
    SHEET_QA -->|Save Link / Media| SHEET_SAVED
    SHEET_QA -->|Smart Import| OVERLAY_SI

    %% Smart Import Full-Screen Overlay
    TAB_SET -->|Smart Import| OVERLAY_SI["SmartImportScreen (Full-Screen Overlay)"]
    OVERLAY_SI --> SI_1["Step 1: SELECT_IMAGES"]
    SI_1 --> SI_2["Step 2: REVIEW_AND_CONFIGURE"]
    SI_2 --> SI_3["Step 3: COMPLETED"]
    SI_3 -->|Done| MAIN

    %% Editors & Secondary Sheets
    T_MYDAY --> SHEET_TASK["TaskEditorSheet"]
    T_ALL --> SHEET_TASK
    C_DAY & C_WEEK & C_MONTH --> SHEET_TASK
    LIB_IDEAS -->|Convert to Task| SHEET_TASK
    LIB_SAVED -->|Convert to Task| SHEET_TASK
    LIB_SAVED -->|Move to Ideas| DLG_MOVE["Move to Ideas Dialog"]
    LIB_SAVED -->|Open Link| EXT_BROWSER["External App (ACTION_VIEW)"]

    T_MYDAY & T_ALL & C_DAY & C_WEEK & C_MONTH --> DLG_SNOOZE["SnoozeDialog"]

    T_MYDAY & C_DAY & C_WEEK & C_MONTH & P_PEOPLE --> SHEET_PERSON["PersonEditorSheet"]
    T_MYDAY & C_DAY & C_WEEK & C_MONTH & P_EVENTS --> SHEET_EVENT["EventEditorSheet"]

    SHEET_TASK & SHEET_QA & SHEET_PERSON & SHEET_EVENT & TAB_SET --> SOUND_CTRL["SoundPickerControl"]
    SOUND_CTRL --> SHEET_VOICE["VoiceRecorderSheet"]

    TAB_SET --> DLG_CAT["New / Edit Category Dialog"]
    TAB_SET --> DLG_BACKUP["Restore Mode Dialog (Merge / Replace)"]
    SHEET_TASK --> DLG_CAT
    A_ACT --> DLG_ASNOOZE["Custom Snooze Dialog (1-240m)"]
```

*\*Note: `ACTION_SEND_MULTIPLE` currently extracts only `firstOrNull()` from the shared image list.*

# Tymora — Existing UI/UX Design System Specification

> Exact source-code-verified visual tokens, typography, spacing, components, and widget styles extracted from `ui/theme/Theme.kt`, `res/values/colors.xml`, `res/drawable/widget_*.xml`, `res/xml/widget_*_info.xml`, and UI screens/components of **Tymora v2.1.0**.

---

## 1. Color System

### 1.1 Light Mode (`LightColors` in `Theme.kt`)
| Token | Hex | Role |
| --- | --- | --- |
| `primary` | `#3559E0` | Primary actions, active tabs, accent highlights |
| `onPrimary` | `#FFFFFF` | Text/icons on primary |
| `primaryContainer` | `#DEE4FF` | Selected chips, FAB/icon containers |
| `onPrimaryContainer` | `#001453` | Content on primaryContainer |
| `secondary` | `#0F766E` | Supporting accents, positive/teal states |
| `onSecondary` | `#FFFFFF` | Text/icons on secondary |
| `secondaryContainer` | `#CCFBF1` | Secondary tinted surfaces |
| `onSecondaryContainer` | `#042F2E` | Content on secondaryContainer |
| `tertiary` | `#D97706` | Amber accents, warnings, highlights |
| `onTertiary` | `#FFFFFF` | Text/icons on tertiary |
| `tertiaryContainer` | `#FEF3C7` | Warm warning/highlight containers |
| `onTertiaryContainer` | `#451A03` | Content on tertiaryContainer |
| `error` | `#DC2626` | Overdue, urgent, delete actions |
| `onError` | `#FFFFFF` | Text/icons on error |
| `errorContainer` | `#FEE2E2` | Error tinted banners/badges |
| `onErrorContainer` | `#7F1D1D` | Content on errorContainer |
| `background` | `#F8FAFC` | Main screen background |
| `onBackground` | `#0F172A` | Primary body/title text |
| `surface` | `#FFFFFF` | Cards, sheets, navigation bar |
| `onSurface` | `#0F172A` | Primary text on cards/sheets |
| `surfaceVariant` | `#F1F5F9` | Subtle grouped surfaces, wells |
| `onSurfaceVariant` | `#475569` | Secondary labels, captions, icons |
| `outline` | `#CBD5E1` | Borders, dividers, outlined controls |
| `outlineVariant` | `#E2E8F0` | Hairline card borders, subtle separators |

### 1.2 Dark Mode (`DarkColors` in `Theme.kt`)
| Token | Hex | Role |
| --- | --- | --- |
| `primary` | `#BAC7FF` | Primary actions, active accents |
| `onPrimary` | `#002584` | Text/icons on primary |
| `primaryContainer` | `#1A3BB8` | Selected chips, containers |
| `onPrimaryContainer` | `#DEE4FF` | Content on primaryContainer |
| `secondary` | `#5EEAD4` | Supporting teal accent |
| `onSecondary` | `#003731` | Text/icons on secondary |
| `secondaryContainer` | `#0F524C` | Secondary tinted surfaces |
| `onSecondaryContainer` | `#CCFBF1` | Content on secondaryContainer |
| `tertiary` | `#FBBF24` | Amber highlights, warnings |
| `onTertiary` | `#451A03` | Text/icons on tertiary |
| `tertiaryContainer` | `#78350F` | Warm dark badge/banner fill |
| `onTertiaryContainer` | `#FEF3C7` | Content on tertiaryContainer |
| `error` | `#FCA5A5` | Overdue, urgent, delete |
| `onError` | `#7F1D1D` | Text/icons on error |
| `errorContainer` | `#991B1B` | Error container fill |
| `onErrorContainer` | `#FEE2E2` | Content on errorContainer |
| `background` | `#0B111A` | Deep slate app canvas |
| `onBackground` | `#F1F5F9` | Primary text |
| `surface` | `#111926` | Cards, sheets, bottom nav |
| `onSurface` | `#F1F5F9` | Primary text on surfaces |
| `surfaceVariant` | `#1E293B` | Subtle nested fills |
| `onSurfaceVariant` | `#94A3B8` | Muted/secondary text |
| `outline` | `#334155` | Borders, input outlines |
| `outlineVariant` | `#1E293B` | Hairline separators |

### 1.3 Dynamic Color & Special Hardcoded Colors
- **Dynamic Color (Android 12+):** Opt-in toggle (`use_dynamic_color`, default `false`). When enabled, `MainActivity` applies Material You `dynamicLightColorScheme` / `dynamicDarkColorScheme`.
- **Launcher Icon Background (`res/values/colors.xml`):** `#020113`.
- **Category Swatch Palette (`TaskEditorSheet.kt`):** `#3559E0` (Indigo), `#0F766E` (Teal), `#15803D` (Green), `#D97706` (Amber), `#DC2626` (Red), `#7C3AED` (Violet), `#DB2777` (Pink), `#475569` (Slate).
- **Hardcoded Platform Badges (`SaveAnythingScreen.kt`):**
  - **YouTube:** bg `#FEE2E2`, fg `#991B1B`
  - **Instagram:** bg `#F3E8FF`, fg `#6B21A8`
- **Known Theme Inconsistencies (Redesign Opportunities):**
  - `AlarmActivity` and `TymoraWidgetConfigActivity` invoke `CadenceTheme` with default params (`SYSTEM`, `useDynamicColor = false`) instead of reading DataStore.
  - `SaveAnythingScreen` YouTube/Instagram pastel badges stay light even in dark mode.

---

## 2. Typography (`CadenceTypography` in `Theme.kt`)

Uses the platform default sans-serif typeface with customized Material 3 scale roles (unspecified roles inherit Material 3 defaults):

| Style | Weight | Size | Line Height | Typical Usage |
| --- | --- | --- | --- | --- |
| `headlineMedium` | Bold | `26sp` | `32sp` | Screen greetings, prominent KPI numbers |
| `titleLarge` | SemiBold | `20sp` | `26sp` | Sheet headers, section banners |
| `titleMedium` | SemiBold | `16sp` | `22sp` | Card titles, dialog headers |
| `bodyLarge` | Normal | `15sp` | `22sp` | Primary body copy, task notes, idea text |
| `bodyMedium` | Normal | `14sp` | `20sp` | Descriptions, secondary card rows |
| `labelMedium` | Medium | `12sp` | `16sp` | Chips, metadata badges, timestamps |

---

## 3. Spacing, Layout & Corner Radii

- **Screen Padding:** Standard horizontal gutters `16dp`; vertical list padding with generous bottom clearance for the floating action button.
- **Section & Card Rhythm:** `12dp`–`16dp` vertical spacing between sections; `8dp`–`12dp` gaps between sibling cards; `12dp`–`16dp` internal card padding; `6dp`–`8dp` inline chip/icon gaps.
- **Corner Radii (Observed Across Components):**
  - **Bottom Sheets / Major Containers:** `18dp`–`20dp` (Material 3 `ModalBottomSheet` defaults + widget outer frame `20dp`).
  - **Primary Cards:** `14dp`–`16dp`.
  - **Nested Cards / Wells / Inputs:** `10dp`–`12dp` (widget inner cards `10dp`).
  - **Chips / Badges / Icon Boxes:** `6dp`–`8dp`.
  - **Progress Bars:** `4dp` (widget progress track/fill `4dp`).
- **Layout Patterns:** Single-column scrollable `LazyColumn` feeds; horizontal `LazyRow` filter chip bars; top `SecondaryTabRow` for sub-sections (`Tasks`, `Library`, `People`); `SingleChoiceSegmentedButtonRow` for Calendar view switching; modal bottom sheets for full creation/editing workflows; full-screen overlay for multi-step `SmartImportScreen`.

---

## 4. Icons (`Icons.Rounded.*`)

Tymora uses **Material Symbols / Icons Rounded** exclusively across the Compose UI, including:
- **Bottom Nav:** `CheckCircle` (`Tasks`), `CalendarMonth` (`Calendar`), `Cake` (`People`), `Bookmarks` (`Library`), `Settings` (`Settings`).
- **Sub-tabs / Primary Actions:** `Add` (FAB), `Cake` (`People & Birthdays`), `Event` (`Important Events`), `PushPin`, `Notifications`, `Alarm`, `Mic`, `Search`, `FilterList`, `Delete`, `Edit`, `OpenInNew`, `ContentCopy`, `Check`.
- **Widget & Notification Drawables:** `ic_notification.xml`, `ic_widget_add.xml`, `ic_widget_check_circle.xml`, `ic_widget_refresh.xml`, `ic_widget_settings.xml`.

---

## 5. Reusable UI Components Catalog

| Component | Purpose | Visual Style Notes |
| --- | --- | --- |
| `TaskCard` | Displays task, due time, reminder/alarm indicator, recurrence badge, priority indicator, category dot, tags, inline subtasks, snooze & complete actions. | Rounded card (`ElevatedCard`/`OutlinedCard` aesthetic), completion checkbox, strikethrough styling on completed tasks, error tint for overdue times. |
| `SoundPickerControl` | Shared audio/voice picker used in `TaskEditorSheet`, `QuickAddDialog`, `PersonEditorSheet`, `EventEditorSheet`, `SettingsScreen`. | Displays selected sound title, quick reset/default, preview button, and trigger for `VoiceRecorderSheet`. |
| `VoiceRecorderSheet` | In-app voice alert studio (record up to 60s, preview, rename, safe delete). | Elapsed timer, record/stop CTA, list of saved `.m4a` clips with play/rename/delete actions. |
| `QuickAddDialog` | Fast multi-mode creation sheet (`Task`, `Reminder`, `Event`, `Idea`) + jumps to `Save Anything` & `Smart Import`. | Mode tabs, compact fields, chip-based quick scheduling. |
| `TaskEditorSheet` / `IdeaEditorSheet` / `SaveAnythingSheet` / `PersonEditorSheet` / `EventEditorSheet` | Full CRUD modal bottom sheets. | Scrollable body, pinned/clear Save action, secondary Delete action. |
| `SnoozeDialog` | Quick preset snooze selector (`5m`, `10m`, `15m`, `30m`, etc. + custom). | Compact modal dialog. |

---

## 6. Home-Screen Widget Design Tokens

### 6.1 Dimensions & Behavior (`res/xml/widget_*_info.xml`)
| Provider | `minWidth` | `minHeight` | `updatePeriodMillis` | `resizeMode` | `widgetFeatures` |
| --- | --- | --- | --- | --- | --- |
| Small | `110dp` | `110dp` | `1800000` (30 min) | `horizontal \| vertical` | `reconfigurable` |
| Medium | `250dp` | `110dp` | `1800000` (30 min) | `horizontal \| vertical` | `reconfigurable` |
| Large | `250dp` | `250dp` | `1800000` (30 min) | `horizontal \| vertical` | `reconfigurable` |

### 6.2 Widget Drawables & Color Palettes
- **Outer Frame:** `20dp` corner radius, `1dp` stroke.
- **Inner Item Cards:** `10dp` corner radius.
- **Progress Bar (`widget_progress_drawable.xml`):** `4dp` corner radius, track `#3394A3B8`, fill `#0EA5E9`.

| Token | `DARK` Theme | `LIGHT` Theme | `TRANSPARENT` Theme |
| --- | --- | --- | --- |
| Outer background | `#0F172A` | `#F8FAFC` | `#990F172A` |
| Outer stroke | `#334155` | `#CBD5E1` | `#66E2E8F0` |
| Inner card fill | `#1E293B` | `#E2E8F0` | `#550F172A` |
| Primary text | `#F8FAFC` / `#F1F5F9` | `#0F172A` | `#F8FAFC` |
| Secondary text | `#94A3B8` / `#CBD5E1` | `#475569` | `#94A3B8` |
| Accent | `#38BDF8` | `#0284C7` | `#38BDF8` |
| Occasion header | `#A78BFA` | — *(uses accent/primary)* | — *(uses accent/primary)* |

# Tymora — Native Android Task, Reminder, Ideas & Smart Import App

**Tymora** (*"Remember. Plan. Do."*) is a privacy-first, 100% offline personal planner, reminder, occasion tracker, alarm, and knowledge app built in **Kotlin** and **Jetpack Compose (Material 3)**.

> **Release Status:**
> - **Latest released version:** `v2.3.0` (`Tymora-v2.3.0.apk` on GitHub Releases)
> - **Prepared in this source tree (not yet published):** `v2.4.0` (`Tymora-v2.4.0.apk`) — adds automatic completed-items cleanup (WorkManager), 8 customizable Light/Dark colour themes, Quick Add custom time selection, and screenshot gallery preparation. Updates in place over `v2.3.0` and earlier releases while preserving all saved tasks, checklists, people, birthdays, events, voice recordings, ideas, attachments, and saved items (Room `v6`, zero schema migration needed).

---

## Navigation Structure

- **Bottom navigation (4 tabs):** **My Day**, **Tasks**, **Remember** (*Ideas*, *Saved*, *People*), and **Calendar**.
- **Settings:** Accessible via the top-right Settings icon on **My Day**.
- **Quick Add & Shortcuts:** Fast creation sheet plus widget deep links and Android Share Sheet entry points.

---

## Complete Feature Overview (v1.0.0 → v2.4.0)

### 1. Ideas & Memory — Personal Knowledge Space & Attachments *(v2.1.0, upgraded in v2.2.0 & v2.3.0)*
- **Personal Memory Notebook:** Capture **Ideas**, **Personal Notes**, **Important Information**, **Things to Remember**, **Early Plans**, and **Random Thoughts** without automatically creating tasks, reminders, or alarms.
- **Compact Capture, Expandable Search & Scroll-Responsive Header *(v2.3.0)*:** Features a compact Quick Add input bar (alongside `+ New Entry`), a compact Search icon button that reveals a space-efficient search field on tap, and a direction-aware scroll-responsive header that hides on upward scroll and immediately reveals on downward swipe.
- **Organise & Search:** Group entries in custom **Folders** and **Tags**, pin important entries, and search across titles, notes, folders, and tags.
- **Media & File Attachments *(exclusive to Ideas & Memory)*:**
  - Attach multiple **Photos**, **Videos**, **Audio** files, and **Documents** (`PDF`, `DOC`, `DOCX`, `TXT`, `XLS`, `XLSX`, `PPT`, `PPTX`, and other accessible file types) using Android's native Photo Picker and Storage Access Framework (SAF).
  - Compact attachment rows with thumbnails for photos and videos.
  - Built-in attachment preview, **in-app audio and video playback**, **sibling attachment switching** within the same idea, **Replace File**, and offline **Scan Text (OCR)** on compatible attachments.
  - Existing attachments are preserved when editing an idea unless explicitly removed.
  - Attachments cannot be created in Tasks, Reminders, Saved Items, Events, or People.
- **Manual Conversions Only:** Copy or move an entry to **Save Anything**, or convert an idea into a **Task / Reminder** only when you explicitly choose to.

### 2. Save Anything — Universal "Save for Later" Library *(v2.1.0, upgraded in v2.2.0 & v2.3.0)*
- **Share Sheet & Manual Input:** Save links from **YouTube** (videos & Shorts), **Instagram** (Reels & posts), websites/articles, images, quotes, and notes directly inside Tymora or via Android's native **Share** menu (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`).
- **Compact Capture, Expandable Search & Scroll-Responsive Header *(v2.3.0)*:** Uses a compact Quick Add input bar (keeping `+ Save` intact), an expandable Search icon button, and the same direction-aware scroll-responsive header behavior across filters and content.
- **Destination Selector *(v2.2.0)*:** Choose whether shared content is routed to **Saved Items**, **Ideas**, or **Tasks** directly from the share/save flow.
- **Smart Local Parsing & Offline Media:** Extracts URLs, fallback titles, shared captions, and content types locally without external logins or cloud uploads, and saves managed thumbnails privately in `filesDir/saved_media/`.
- **Optional Linked Reminders:** Defaults to **Save only (no reminder)**, or pick **Remind me later** presets / a **Custom date & time** powered by Tymora's reminder engine—notifications include an **Open Link** action and let you edit, cancel, or choose whether to keep/delete linked reminders when deleting a saved item.

### 3. Smart Import — Universal Offline Image, Camera & PDF Import *(v2.0.0, upgraded in v2.2.0)*
- **100% On-Device OCR (Google ML Kit):** Scan screenshots, photos, exam timetables, birthday lists, event schedules, to-do notes, reminder lists, and notices completely offline—zero cloud uploads, no `INTERNET` permission, and no API keys.
- **Camera, Image & PDF Input *(v2.2.0)*:** Capture directly with the camera, pick one or multiple images from Gallery/Files, or import PDFs with previews before scanning.
- **6 Destinations *(v2.2.0)*:** Route extracted items into **Tasks**, **Reminders**, **Events**, **Birthdays**, **Ideas**, or **Saved Items** (plus People support).
- **Review, Edit & Duplicate Detection:** Edit titles, descriptions, dates, times, priorities, event types, relationships, and completion status; skip or override detected duplicates; add missing items manually; and configure default or per-item reminder timing.

### 4. My Day Dashboard *(v1.1.0+)*
- **Daily Overview:** Organizes **Overdue Tasks** (with one-tap *Move to Today*), **Today's Reminders**, **Today's Tasks**, **Upcoming Birthdays & Events** in chronological order, **Tomorrow's Preview**, and **Completed Today**.
- **Daily Progress Card:** Animated completion bar with live counts for Remaining, Completed, and Overdue items.

### 5. Tasks, Checklists, Quick Add Custom Time & Cleanup *(upgraded in v2.4.0)*
- **Rich Task Management:** Multi-line notes, interactive subtasks/checklists with progress indicators, priorities (`Low`, `Medium`, `High`, `Urgent`), custom color categories, search, and tag/mode filters.
- **Quick Add Sheet with Custom Time *(v2.4.0)*:** Fast modal sheet to create a **Task**, **Reminder**, **Event**, or **Idea**, or jump straight to **Save Link / Media** and **Smart Import**. Tasks (with a due date), Reminders, and Events now support **any exact hour and minute** via a Material 3 **Custom Time** picker that automatically respects your device's **12-hour or 24-hour** format—alongside quick presets—without modifying your selected date.
- **Completed Items Cleanup *(v2.4.0)*:** Configurable automatic cleanup inside **Settings → Completed Items Cleanup** backed by offline **WorkManager** scheduling. Choose **Never automatically delete**, **Immediately after completion**, or **1, 3, 7, 14, 30, 60, or 90 days**. Only completed tasks/reminders (and their subtasks) plus expired completion history are removed—active, pending, upcoming, incomplete items, future recurring occurrences, ideas, saved items, people, and events are never deleted.
- **Recurring Schedules:** Daily, Weekly, Monthly, and Custom intervals or specific weekdays.

### 6. Intelligent & Persistent Notifications *(v1.1.0+)*
- **Context-Aware Channels:** Separate notification handling for Task reminders, General reminders, Birthdays, and Events, with **Complete**, **Snooze**, and **Open / Open Link** actions plus duplicate prevention.
- **Keep Notifications Until Completed:** Optional setting with customizable scope and persistence style so active task notifications remain available until marked completed.

### 7. Continuous Alarms & Personal Voice Alerts
- **Three Alert Modes:** Choose **Task Only**, **Notification**, or full-screen **Continuous Alarm** (`AlarmForegroundService` + `AlarmActivity`) that rings over the lock screen until dismissed, snoozed, or completed.
- **In-App Voice Recorder & Sound Picker:** Record, preview, rename, and manage personal voice recordings (`filesDir/voice_recordings/`, stored with millisecond precision `durationMillis`), or pick any audio/MP3 file or system alarm tone.
- **Flexible Snooze:** Quick 5, 10, 15, or 30-minute snooze options, or any custom duration (1–240 minutes).

### 8. People, Birthdays & Important Events *(upgraded in v2.3.0)*
- **Compact Header & Expandable Search *(v2.3.0)*:** Replaces the full-width search bar with a compact Search icon button and wraps the heading, `Smart Import` / Add controls, sub-tabs, and event-type chips in a direction-aware scroll-responsive header.
- **People & Birthdays:** Save profiles with optional avatars (`filesDir/person_avatars/`), relationships, gift ideas, notes, leap-day & unknown-year birthdays, live turning-age badges, and countdown cards.
- **Events & Occasions:** Track anniversaries, meetings, family occasions, milestones, and custom events with yearly/custom recurrence and advance reminders (`1 day`, `2 days`, `1 week`, or custom days before).

### 9. Customisable Home-Screen Widgets *(v1.1.0+, upgraded in v2.2.0)*
- **Small, Medium & Large Widgets:** Pin Tymora widgets to your Android home screen and configure each widget independently via the built-in customizer.
- **Per-Widget Options:** Choose **Content Filter** (*All*, *Tasks*, *Reminders*, *Birthdays & Events*, and **Memory**), **Time Scope** (*Today* vs. *Upcoming*), **Theme** (*Dark*, *Light*, *Transparent*), and **Layout** (*Compact* or *Detailed*), with Quick Add and tap-to-open shortcuts.

### 10. Calendar, Progress & Complete ZIP Backup / Restore *(upgraded in v2.2.0 & v2.3.0)*
- **Compact Calendar & Default Day View *(v2.3.0)*:** Opens on **Day** view by default while preserving your selected date and smooth switching to **Week** and **Month** views. Tighter Month and Week grids leave more room for tasks, reminders, and events, with direction-aware scroll-responsive headers across all three modes.
- **Progress Analytics:** Daily completion bar, streak counter, 7-day activity chart, category breakdown, and completion history.
- **Offline Room Database & ZIP Backup (Schema v6):**
  - Stored 100% locally in Room SQLite (`CadenceDatabase` v6) with safe migrations (`v1 → v6`) and DataStore Preferences.
  - Exports/restores portable **ZIP archives** containing `backup.json` plus managed local media: `voice_recordings/` (`.m4a`), `idea_attachments/` + thumbnails, `saved_media/` thumbnails, and `person_avatars/` profile pictures.
  - Preserves `ideas_memory.sourceSavedItemId`, `saved_items.linkedTaskId`, `events.personId`, `voice_recordings` sound URI remapping, and widget preferences.
  - Preserves external `content://` and `http(s)://` URIs untouched, handles missing files safely, and enforces canonical path-traversal guards during extraction.
  - Maintains backward compatibility with legacy JSON backups (`ignoreUnknownKeys = true` with default values for newer fields).
  - Supports **Replace All** and **safe Merge restore** with exact composite deduplication across all 9 collections (voice recordings, categories, people, events, tasks & subtasks, saved items, ideas & memory, idea attachments, and completion history).
  - **Customizable Colour Themes *(v2.4.0)*:** Choose from 8 coordinated Light & Dark palettes inside **Settings → Colour Theme** — **Default Tymora**, **Blue**, **Green**, **Purple**, **Pink**, **Orange**, **Teal**, and **Red** — with colour swatches, full app-wide Material 3 theming, persistence across restarts, and Wallpaper Dynamic Color support on Android 12+.
  - Automatic `BootReceiver` alarm rescheduling after device restarts.

---

## Screenshots

The responsive screenshot gallery structure is prepared under [`assets/screenshots/`](assets/screenshots/README.md). No fabricated or stock images are included; once you capture actual screenshots from Tymora on Android and place them in `assets/screenshots/` using the filenames below, uncomment the `<img>` tags in this table to display the full Light & Dark Mode gallery.

| Screen | Light Mode | Dark Mode | Caption |
| :--- | :--- | :--- | :--- |
| **My Day / Dashboard** | `assets/screenshots/my-day-light.png` <!-- <img src="assets/screenshots/my-day-light.png" width="220" alt="My Day Dashboard (Light Mode)" /> --> | `assets/screenshots/my-day-dark.png` <!-- <img src="assets/screenshots/my-day-dark.png" width="220" alt="My Day Dashboard (Dark Mode)" /> --> | Daily overview with overdue rescheduling, today's schedule, birthdays, events & progress. |
| **Tasks & Checklists** | `assets/screenshots/tasks-light.png` <!-- <img src="assets/screenshots/tasks-light.png" width="220" alt="Tasks and Checklists (Light Mode)" /> --> | `assets/screenshots/tasks-dark.png` <!-- <img src="assets/screenshots/tasks-dark.png" width="220" alt="Tasks and Checklists (Dark Mode)" /> --> | Task list with subtasks, priorities, categories, tags, and Quick Add custom time. |
| **Reminders** | `assets/screenshots/reminders-light.png` <!-- <img src="assets/screenshots/reminders-light.png" width="220" alt="Reminders (Light Mode)" /> --> | `assets/screenshots/reminders-dark.png` <!-- <img src="assets/screenshots/reminders-dark.png" width="220" alt="Reminders (Dark Mode)" /> --> | Timed notifications, continuous alarms, snooze controls, and voice alerts. |
| **Ideas & Memory** | `assets/screenshots/ideas-memory-light.png` <!-- <img src="assets/screenshots/ideas-memory-light.png" width="220" alt="Ideas & Memory (Light Mode)" /> --> | `assets/screenshots/ideas-memory-dark.png` <!-- <img src="assets/screenshots/ideas-memory-dark.png" width="220" alt="Ideas & Memory (Dark Mode)" /> --> | Personal notebook with folders, tags, compact Quick Add, and 4-type media attachments. |
| **People & Birthdays** | `assets/screenshots/people-birthdays-light.png` <!-- <img src="assets/screenshots/people-birthdays-light.png" width="220" alt="People & Birthdays (Light Mode)" /> --> | `assets/screenshots/people-birthdays-dark.png` <!-- <img src="assets/screenshots/people-birthdays-dark.png" width="220" alt="People & Birthdays (Dark Mode)" /> --> | Profiles, avatars, gift ideas, turning-age badges, and birthday countdowns. |
| **Events** | `assets/screenshots/events-light.png` <!-- <img src="assets/screenshots/events-light.png" width="220" alt="Events (Light Mode)" /> --> | `assets/screenshots/events-dark.png` <!-- <img src="assets/screenshots/events-dark.png" width="220" alt="Events (Dark Mode)" /> --> | Anniversaries, meetings, milestones, and recurring occasions with advance alerts. |
| **Smart Import** | `assets/screenshots/smart-import-light.png` <!-- <img src="assets/screenshots/smart-import-light.png" width="220" alt="Smart Import (Light Mode)" /> --> | `assets/screenshots/smart-import-dark.png` <!-- <img src="assets/screenshots/smart-import-dark.png" width="220" alt="Smart Import (Dark Mode)" /> --> | Offline Camera, Image, and PDF OCR routing items to 6 destinations. |
| **Save Anything** | `assets/screenshots/save-anything-light.png` <!-- <img src="assets/screenshots/save-anything-light.png" width="220" alt="Save Anything (Light Mode)" /> --> | `assets/screenshots/save-anything-dark.png` <!-- <img src="assets/screenshots/save-anything-dark.png" width="220" alt="Save Anything (Dark Mode)" /> --> | Save links, quotes, media, and notes via Share Sheet with optional reminders. |
| **Settings** | `assets/screenshots/settings-light.png` <!-- <img src="assets/screenshots/settings-light.png" width="220" alt="Settings (Light Mode)" /> --> | `assets/screenshots/settings-dark.png` <!-- <img src="assets/screenshots/settings-dark.png" width="220" alt="Settings (Dark Mode)" /> --> | Appearance, Completed Items Cleanup, defaults, persistent alerts, and ZIP backups. |
| **Colour Theme Selection** | `assets/screenshots/colour-theme-light.png` <!-- <img src="assets/screenshots/colour-theme-light.png" width="220" alt="Colour Theme Selection (Light Mode)" /> --> | `assets/screenshots/colour-theme-dark.png` <!-- <img src="assets/screenshots/colour-theme-dark.png" width="220" alt="Colour Theme Selection (Dark Mode)" /> --> | 8 customizable coordinated palettes with live Light & Dark previews. |

See [`assets/screenshots/README.md`](assets/screenshots/README.md) for capture guidelines and activation steps.

---

## Installing or Updating Tymora

1. Open the **Releases** section of this repository to download the latest published APK (currently **`Tymora-v2.3.0.apk`** until **`v2.4.0`** is built and published via GitHub Actions).
2. Transfer the APK to your Android phone and tap it to **Install** or **Update**.
3. Updating in place preserves all your existing offline tasks, people, events, ideas, attachments, saved items, settings, and voice recordings.

---

## Building with GitHub Actions

This repository includes `.github/workflows/build-apk.yml`, which builds the signed release APK (`Tymora-v2.4.0.apk`) on push to `main`/`master` or manual `workflow_dispatch` using `gradle/actions/setup-gradle@v4` (Gradle `8.10.2`), JDK `17`, and repository signing secrets (`TYMORA_KEYSTORE_BASE64`, `TYMORA_KEYSTORE_PASSWORD`, `TYMORA_KEY_ALIAS`, `TYMORA_KEY_PASSWORD`).

---

## Tech Stack

- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose + Material 3 (Dynamic Color, Light/Dark themes)
- **Persistence:** Room SQLite (`CadenceDatabase` v6) + DataStore Preferences + `kotlinx-serialization-json`
- **Background & Alerts:** `AlarmManager`, `AlarmForegroundService`, `NotificationManager`, `BootReceiver`
- **On-Device OCR:** Google ML Kit Text Recognition (`com.google.mlkit:text-recognition:16.0.1`)
- **Build:** Gradle 8.10.2 · AGP 8.7.3 · Compile SDK 35 · Target SDK 35 · Min SDK 26
- **Package / Application ID:** `com.cadence.tasks`
- **Network Access:** None (zero `INTERNET` permission in `AndroidManifest.xml`)

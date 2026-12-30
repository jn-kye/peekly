# Peekly — Architecture & Technical Specification

- **App Name:** Peekly
- **Package Name:** `com.peekly.app`

## Project Goals & Constraints

- **Scope:** Personal-first native Android productivity and weekly planner app unifying daily execution, 7-day visual time-blocking, unscheduled backlog capture, life-area categorization, personal goals, voice-assisted scheduling, and an interactive home-screen widget.
- **Cost Target:** **100% cost-free** for personal use:
  - Storage: local SQLite via **Room** (no cloud DB/hosting costs).
  - External calendars: read-only Android **`CalendarProvider`** (no backend sync or OAuth servers).
  - Speech-to-text: on-device Android **`SpeechRecognizer`**.
  - Voice scheduling AI: **Google AI Studio Gemini API free tier** (`gemini-2.5-flash`) using a personal API key stored locally, paired with an offline deterministic parser fallback.
- **Future Scalability:** Core domain and UI depend only on clean abstraction interfaces (`PlanRepository`, `LlmClient`, `ExternalCalendarSource`, `VoiceSchedulingEngine`) so cloud sync, a backend API proxy, auth, or Play Store distribution can be added later without rewriting business logic or screens.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language & SDK | Kotlin, **`minSdk 31`** (Android 12+) |
| UI & Navigation | Jetpack Compose, type-safe Navigation Compose |
| Architecture | Single-module Clean Architecture + MVVM / UDF (`StateFlow`) |
| DI | Hilt |
| Local Persistence | Room (SQLite), Jetpack DataStore + Android Keystore encryption (API key) |
| Networking | Ktor Client + Kotlinx Serialization (Gemini structured JSON) |
| Home-Screen Widget | Jetpack Glance (`SizeMode.Responsive`, `PreferencesGlanceStateDefinition`) |
| Date/Time | `java.time` (`LocalDate`, `LocalTime`, `LocalDateTime`) |
| Background & Alarms | `AlarmManager` (`setExactAndAllowWhileIdle`), `WorkManager`, `BroadcastReceiver` |

---

## Package Structure (Single-Module `:app`)

```text
app/src/main/java/<package>/
├── data/            # Room DB/DAOs/entities, CalendarProviderDataSource, DataStore, SAF backup, repo impls
├── domain/          # Pure Kotlin models, interfaces, RecurrenceProjector, FreeSlotCalculator, PriorityRanker, use cases
├── ui/
│   ├── designsystem/ # Apple HIG-inspired Compose theme, colors, typography, shapes, reusable components
│   ├── dashboard/    # Today + Tomorrow + Carry-Over triage tray
│   ├── weekly/       # Switchable 3-Day hourly timeline / 7-Day overview + pull-up Backlog tray
│   ├── backlog/      # Unscheduled inbox + quick capture
│   ├── goals/        # Lightweight personal goals + linked task progress
│   ├── voice/        # Voice capture + editable Confirmation Sheet
│   └── settings/     # Categories, calendar picker, Gemini API key, reminders/briefings, JSON backup
├── widget/          # Two-Zone Responsive GlanceAppWidget, state def, ActionCallbacks, WidgetUpdater
├── voice/           # SpeechRecognizer wrapper, GeminiLlmClient, OfflineRuleVoiceParser
└── notifications/   # AlarmScheduler, ReminderReceiver, NotificationActionReceiver, BootCompletedReceiver, DailyBriefingWorker
```

---

## Database Schema (Room + Read-Only External Calendar)

| Table / Source | Key Columns & Notes |
|---|---|
| `CategoryEntity` | `id`, `name`, `colorArgb`, `iconKey`, `sortOrder`, `isDefault`. Pre-seeded: *Academics, Extracurriculars/Orgs, Personal Dev, Hobbies, Errands, Misc*. |
| `GoalEntity` | `id`, `title`, `description`, `categoryId` (FK), `targetDate?`, `isArchived`, `createdAt`. Progress (`done / total`) is computed reactively from linked `PlanItemEntity` rows. |
| `PlanItemEntity` | `id`, `type` (`TASK` \| `EVENT`), `title`, `notes`, `categoryId` (FK), `goalId?` (FK), `priority` (`LOW` \| `MEDIUM` \| `HIGH` \| `URGENT`), `scheduledDate?`, `startTime?`, `durationMinutes?`, `deadline?`, `isCompleted`, `completedAt?`, `recurrenceRule?`, `reminderOffsetMinutes?`, `createdAt`, `updatedAt`. **Unscheduled Backlog = `scheduledDate == null`.** |
| `SubtaskEntity` | `id`, `parentItemId` (FK `CASCADE`), `title`, `isCompleted`, `sortOrder`. |
| `ItemOccurrenceEntity` | `id`, `masterItemId` (FK `CASCADE`), `originalDate`, `overrideDate?`, `overrideStartTime?`, `overrideDurationMinutes?`, `isCompleted`, `isSkipped`. Sparse overrides/completions for recurring rules. |
| `ExternalCalendarEvent` *(non-table)* | Read-only model queried live from `CalendarContract.Instances` (`READ_CALENDAR`, filtered by user-selected calendar IDs in Settings). Merged into the schedule inside `ScheduleRepository`; never duplicated into Room. |

---

## Core Subsystems

### 1. Recurrence Projection (`RecurrenceProjector`)
- Supports **Daily, Days-of-Week, Weekly, Biweekly, Monthly** with an optional end date.
- Master rules are projected lazily on-the-fly for any requested date window (Today, 7-Day view, Widget, Free-Slot scan) and merged with `ItemOccurrenceEntity` overrides.

### 2. Carry-Over Triage
- Zero midnight database mutation jobs (immune to OEM battery killers and powered-off devices).
- Backed by a reactive Room query: `type = TASK AND recurrenceRule IS NULL AND isCompleted = false AND scheduledDate < today`.
- Displayed in a compact **Carry-Over** tray at the top of Today’s dashboard with 1-tap actions: *Do Today*, *Push to Tomorrow*, *Send to Backlog*, or *Reschedule*. Recurring routines expire cleanly at midnight.

### 3. Hybrid Voice-Assisted Scheduling
1. Capture speech on-device via Android **`SpeechRecognizer`**.
2. Compute open 7-day time blocks via **`FreeSlotCalculator`**.
3. Route through **`VoiceSchedulingEngine`**:
   - **Online:** `GeminiLlmClient` sends transcript + Categories + compact free slots to **`gemini-2.5-flash`** with strict JSON Schema structured output (extracts single/multiple tasks, infers category/priority/deadline, suggests non-conflicting slots).
   - **Offline:** `OfflineRuleVoiceParser` handles local date/time keywords and falls back to direct Backlog capture.
4. Always display an **editable Confirmation Sheet** before writing anything to Room.
5. Personal Gemini API key is configured in Settings and encrypted at rest using **Android Keystore + DataStore**.

### 4. Interactive Two-Zone Glance Widget
- Built with **Jetpack Glance (`SizeMode.Responsive`)** and `PreferencesGlanceStateDefinition` for in-place state updates without launching the app.
- **Top Zone:** 7 selectable day columns showing proportional color-coded mini-block density bars.
- **Bottom Zone:** Scrollable `LazyColumn` of the selected day's time blocks and tasks with full readable titles, category color accents, 1-tap completion checkboxes, tap-to-open deep links, and header Quick-Add / Mic buttons.
- Refreshed automatically on Room mutations and via a lightweight midnight `WorkManager` rollover tick.

### 5. Notifications & Exact Reminders
- **`AlarmScheduler`** uses `AlarmManager.setExactAndAllowWhileIdle` for time-block and deadline reminders (gracefully degrades if exact-alarm permission is revoked).
- **`BootCompletedReceiver`** restores upcoming alarms from Room after reboot.
- **`NotificationActionReceiver`** supports inline notification-shade actions (*Mark Done*, *Snooze 15m*).
- **`DailyBriefingWorker`** delivers configurable Morning Briefing and Evening Plan Nudge notifications.

### 6. Local Backup
- JSON export/import via Android **Storage Access Framework (SAF)** in Settings so local data can be backed up or migrated easily.

---

## Phased Implementation Roadmap

1. **Phase 1 — Core Foundation:** Gradle/Hilt setup, Room schema + pre-seeded categories, `RecurrenceProjector`, HIG design tokens, Today/Tomorrow Dashboard + Carry-Over tray + Backlog + Goals CRUD.
2. **Phase 2 — Weekly Planner & External Calendar:** Read-only `CalendarProvider` overlay, switchable 3-Day Hourly Timeline / 7-Day Overview, and pull-up Backlog drag-and-drop (15/30-min snap + 1-tap Schedule fallback).
3. **Phase 3 — Glance Widget & Notifications:** Two-Zone Responsive Glance widget, `AlarmScheduler` with Done/Snooze actions, `BootCompletedReceiver`, and Daily Briefings.
4. **Phase 4 — Hybrid Voice Scheduling & Polish:** `SpeechRecognizer`, `FreeSlotCalculator`, `GeminiLlmClient` structured JSON integration, `OfflineRuleVoiceParser`, editable Confirmation Sheet, and SAF JSON backup/restore.

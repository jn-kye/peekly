# Peekly

A calm, offline-first, cost-free native Android personal productivity and weekly planner app built with **Kotlin**, **Jetpack Compose**, and **Jetpack Glance**.

## Features

- **Today Dashboard** — Personalized Morning Sky / Twilight greeting, inline 7-day strip, calm color-tinted time blocks, flexible tasks, and reactive morning Carry-Over triage.
- **Interactive Weekly Planner** — Switchable 3-Day hourly drag/resize timeline and 7-Day overview with a pull-up Backlog tray and 1-tap quick-schedule.
- **Backlog & Goals** — Capture unscheduled tasks and track personal goals with reactive progress across life areas (Academics, Orgs, Personal Dev, Hobbies, Errands, Misc).
- **Hybrid Voice Scheduling** — On-device speech input parsed with an optional encrypted **Gemini 2.5 Flash** API key (stored via Android Keystore AES-256-GCM) and automatic offline rule-based fallback.
- **Home-Screen Widget** — Responsive two-zone **Jetpack Glance** widget with a 7-day visual density strip, in-place day switching, and direct task completion toggles.
- **External Calendar Overlay** — Optional read-only integration with device calendars via `CalendarProvider`.
- **Reminders & Briefings** — Exact `AlarmManager` task reminders with Done/Snooze actions, reboot restoration, and scheduled Morning/Evening briefings via `WorkManager`.
- **Privacy & Control** — Full JSON backup/restore via Storage Access Framework and a **Delete all data** reset option in Settings.

## Preview

| Onboarding (Clear Sky) | Daily Mood & Widget | Weekly Planner |
| :---: | :---: | :---: |
| ![Onboarding](docs/mockups/peekly_onboarding_v3.png) | ![Daily Mood](docs/mockups/peekly_mood_v3.png) | ![Weekly Planner](docs/mockups/peekly_weekly_planner.png) |

## Tech Stack

- **UI:** Jetpack Compose, Material 3, Navigation Compose, Jetpack Glance (`minSdk 31`, `compileSdk 35`, `targetSdk 35`)
- **Architecture:** Single-module Clean Architecture + MVVM + Hilt
- **Storage:** Room (SQLite), Preferences DataStore, Android Keystore (AES-256-GCM)
- **Background:** `AlarmManager`, `WorkManager`, `java.time`
- **Build:** Gradle 8.10.2, AGP 8.7.3, Kotlin 2.1.0, KSP

## Build & Test

Requires **JDK 17** and **Android SDK API 35**.

```bash
./gradlew testDebugUnitTest assembleDebug
```

> **Note:** On Windows inside a OneDrive-synced folder, `build.gradle.kts` automatically redirects Gradle build outputs to `%LOCALAPPDATA%\Android\builds\peekly` to avoid file-locking issues.

# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Primary user is the solo creator—a student/busy individual managing academics, extracurricular and organization commitments, personal development, hobbies, errands, and miscellaneous responsibilities. May expand to broader students and busy individuals if scaled later.

## Product Purpose

Reduce the mental effort of remembering and organizing responsibilities by giving a clear, non-overwhelming overview of Today, Tomorrow, the next 7 days, unscheduled backlog tasks, and personal goals in one place.

## Positioning

Combines zero-friction voice and manual backlog capture, tactile 7-day visual time-blocking, and an interactive 7-day home-screen widget—fully offline-first and 100% cost-free.

## Operating Context

Native Android phone daily use: quick morning check-ins, carry-over triage, one-handed or drag-and-drop weekly time-blocking, rapid voice capture on the go, home-screen at-a-glance widget interaction, and read-only overlay of existing synced device calendars.

## Capabilities and Constraints

- Native Android (`minSdk 31`, Kotlin, Jetpack Compose, Room, Hilt, Jetpack Glance, Ktor + Kotlinx Serialization, DataStore + Android Keystore, `AlarmManager`/`WorkManager`).
- 100% cost-free for personal use: local Room DB, read-only `CalendarProvider`, on-device `SpeechRecognizer`, Gemini API free tier with personal encrypted key plus offline deterministic parser fallback.
- Clean domain abstractions (`PlanRepository`, `LlmClient`, `ExternalCalendarSource`, `VoiceSchedulingEngine`) so cloud sync, backend proxies, or public release can be added later without rewriting domain or UI.
- Undecided / deferred: public distribution strategy, monetization/multi-user backend, and tablet-specific layout.

## Brand Commitments

- App name: **Peekly** (`com.peekly.app`).
- User-pinned UI aesthetic: Apple Human Interface Guidelines (Apple HIG) adapted cleanly for native Android.

## Evidence on Hand

- Reference docs: `docs/apple-hig.md`, `docs/architecture.md`, and `docs/ui-design-hig.md`.
- Phase 1 non-UI domain and data foundation under `app/src/main/java/com/peekly/app/`.
- No live emulator build yet (Android SDK is not installed on this workstation yet).

## Product Principles

1. **Calm clarity over density** — Never overwhelm the user with excess text, redundant metadata, or competing controls.
2. **Glanceable first** — Today, Tomorrow, and the 7-day load must be readable in under two seconds.
3. **Frictionless capture, intentional scheduling** — Capture instantly into the backlog and schedule when ready.
4. **Progressive disclosure** — Show only what is needed now; tuck secondary actions and details behind clean taps.
5. **Reliable offline & cost-free** — Core planning works instantaneously without internet or paid services.

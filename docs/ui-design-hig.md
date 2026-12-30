# UI Design System — Apple HIG for Native Android (Compose)

Translates the principles in [apple-hig.md](./apple-hig.md) into concrete tokens, components, and screen patterns for Jetpack Compose (Material 3 primitives styled with HIG aesthetics).

---

## 1. Core Principles

- **Clarity:** Strong typographic hierarchy, crisp labels, legible contrast in Light and Dark modes, and instant recognition of priority, deadlines, and today’s load.
- **Deference:** Calm, neutral grouped backgrounds and minimal chrome so your tasks, goals, and color-coded weekly time blocks stay the focus.
- **Depth:** Subtle layered surfaces, translucent frosted bars, hairline separators, and spring-based transitions communicate hierarchy without heavy drop shadows.

### Calm & Low-Text Rules
- **No nested cards:** Time blocks sit directly on the canvas with soft category tints—never wrapped inside an outer card container.
- **No left-side stripe bars:** Use soft category background tints with **hue-matched text and timestamps** (never gray text on tinted surfaces); use a subtle leading dot on untinted white/dark rows.
- **No noise copy:** Skip uppercase section eyebrows/kickers, subtitle stat counts, repeated category names when color already signals the category, and helper captions (*"Drag to any slot"*, *"Tap any day…"*).
- **Progressive disclosure:** Keep **Tomorrow** collapsed to a single quiet row on Today (`Tomorrow · 2 ›`), show 1 primary action on Carry-Over (`+ Today`, tap row for Tomorrow/Backlog), and keep Goal cards to title + progress bar + `4/10` (target date lives inside the detail view).

---

## 2. Color System (Light & Dark)

### Neutral Surfaces & Hairlines
| Token | Light Mode | Dark Mode | Usage |
|---|---|---|---|
| `backgroundCanvas` | `#F2F2F7` | `#000000` | Inset grouped screen background |
| `surfacePrimary` | `#FFFFFF` | `#1C1C1E` | Elevated cards, grouped list rows, sheets |
| `surfaceSecondary` | `#F9F9FB` | `#2C2C2E` | Subtle pressed states, input fields, chips |
| `separatorHairline` | `#E5E5EA` | `#38383A` | `0.5dp` row dividers and subtle card strokes |
| `labelPrimary` | `#000000` | `#FFFFFF` | Titles, body text |
| `labelSecondary` | `#6C6C70` | `#98989F` | Times, metadata, subtitles |

### Semantic Accents
| Token | Light | Dark | Usage |
|---|---|---|---|
| `accentBlue` | `#007AFF` | `#0A84FF` | Primary actions, active tab, selected day, current-time line |
| `semanticGreen` | `#34C759` | `#30D158` | Completed tasks, goal progress |
| `semanticOrange` | `#FF9500` | `#FF9F0A` | Approaching deadlines, medium/high warnings |
| `semanticRed` | `#FF3B30` | `#FF453A` | Overdue items, urgent priority, destructive actions |

### Life-Area Category Palette
Time blocks use a soft tinted background (~14–18% alpha) with a crisp `3dp` leading vertical accent bar and high-contrast label text so dense weeks stay calm and scannable:
- **Academics:** Indigo (`#5856D6` / `#5E5CE6`)
- **Extracurriculars / Orgs:** Teal (`#30B0C7` / `#40C8E0`)
- **Personal Dev:** Mint/Green (`#34C759` / `#30D158`)
- **Hobbies:** Pink (`#FF2D55` / `#FF375F`)
- **Errands:** Orange (`#FF9500` / `#FF9F0A`)
- **Misc:** Slate (`#8E8E93` / `#98989F`)

*(All category colors remain user-customizable in Settings.)*

---

## 3. Typography

- **Typeface:** Clean neo-grotesque sans (Inter or Android system sans).
- **Tabular Numerals:** Apply `fontFeatureSettings = "tnum"` on all times, durations, dates, progress counts, and timeline hour labels so columns align cleanly.

| Role | Size / Line Height | Weight | Usage |
|---|---|---|---|
| Large Title | `34sp / 41sp` | Bold | Top-level tab header (collapses on scroll to Headline `17sp` SemiBold) |
| Title 2 | `22sp / 28sp` | Bold | Sheet titles, day section headers |
| Title 3 | `20sp / 25sp` | SemiBold | Carry-Over header, empty state titles |
| Headline | `17sp / 22sp` | SemiBold | Collapsed top bar, card titles, primary row labels |
| Body | `17sp / 22sp` | Regular | Primary task titles & inputs |
| Subheadline | `15sp / 20sp` | Regular | Secondary metadata, backlog notes, tomorrow preview |
| Footnote | `13sp / 18sp` | Regular | Time ranges, deadline tags, goal counters |
| Caption | `11sp / 13sp` | Medium | Widget day labels, mini-block labels, tab labels |

---

## 4. Materials, Shapes & Motion

- **Shapes (Continuous Rounded Feel):**
  - `8dp` — time blocks & compact pills
  - `12dp` — buttons, text inputs, segmented controls
  - `16dp` — inset grouped cards & Carry-Over tray
  - `22dp` — modal bottom sheets, pull-up Backlog tray & home-screen widget
- **Elevation & Separators:** Prefer `0.5dp` `separatorHairline` dividers and surface value shifts over drop shadows.
- **Materials:** Subtle translucent frosted top/bottom navigation bars (`RenderEffect` blur on API 31+ with clean translucent alpha fallback so scroll content stays hinted beneath).
- **Motion & Haptics:** Spring-driven animations for sheet reveals, checkbox fills, and drag-and-drop settling. Trigger subtle haptic ticks on 15/30-min timeline snaps, task completion, and day switches.
- **Accessibility:** Minimum `48dp` interactive touch targets, support for Android font scaling, semantic content descriptions for checkboxes/time blocks, and status cues that combine icon/text with color.

---

## 5. Navigation & Screen Map

### Bottom Tab Bar (4 Focused Tabs)
1. **Today**
   - Collapsing Large Title (`Today` + date subtitle)
   - **Carry-Over Tray** (only shown when unfinished past non-recurring tasks exist; 1-tap *Today / Tomorrow / Backlog / Reschedule*)
   - Ordered Today timeline & flexible tasks
   - Compact **Tomorrow Preview** card at bottom
2. **Week**
   - Segmented control toggle: **3-Day** (default hourly grid, thumb-friendly drag-and-drop with 15/30-min snap & resize) vs **7-Day** (full-week overview)
   - Read-only external calendar events rendered in muted hatched/outlined blocks
   - **Pull-Up Backlog Tray** at bottom for dragging unscheduled items directly onto a day header or hourly slot (plus 1-tap *"Schedule…"* fallback)
3. **Backlog**
   - Unscheduled capture inbox filterable by life-area category & priority
   - **Goals** section showing active personal goals with reactive progress bars (`done / total`) and target dates
4. **Settings**
   - Life-Area Categories (name, color, icon)
   - External Calendar overlay picker (`CalendarProvider`)
   - Voice Scheduling (encrypted Gemini API key + status indicator)
   - Reminders & Daily Briefings (default offset, Morning/Evening nudges)
   - Data Backup (JSON Export / Import via SAF)

### Persistent Quick-Add & Modal Sheets
- Compact floating **Quick-Add + Voice Mic** action control accessible on Today, Week, and Backlog.
- **Task / Event Editor Sheet** (inset grouped form: type toggle, title, category, optional goal, priority, schedule/time/duration, deadline, recurrence, reminder, subtasks).
- **Voice Confirmation Sheet** (displays parsed task(s), inferred category/priority/deadline, suggested open slot with editable fields before saving to Room).

---

## 6. Home-Screen Widget Visual Spec

Applying Apple HIG widget principles (glanceable, minimal chrome, matching system Light/Dark):
- **Container:** `22dp` rounded surface (`#FFFFFF` / `#1C1C1E`), subtle header with current month/week + compact **Quick-Add** & **Mic** icon buttons.
- **Top Zone (7-Day Visual Strip):** 7 selectable day columns showing weekday/date + proportional color-coded vertical mini-block bars. Selected day highlighted with a soft tinted pill (`accentBlue` tint).
- **Bottom Zone (Selected Day List):** Clean inset rows for the selected day's time blocks and flexible tasks showing category accent bar, full readable title, tabular time range, and 1-tap circular checkbox. Tapping a block deep-links straight into that item in the app.

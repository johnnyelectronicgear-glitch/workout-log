# Changelog

All notable changes to LIFT are recorded here, newest first.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and LIFT uses
[semantic versioning](https://semver.org/): MAJOR.MINOR.PATCH.

Each version's `versionName` and `versionCode` live in [`tool/lighttool.toml`](tool/lighttool.toml).
The Tool Manager refuses to install a lower `versionCode` than the one on the phone, so it
must go up by one with every build you install.

## [Unreleased]

## [0.6.2] - 2026-12-21 (versionCode 11)

The rest of the December plan: 0.6.1 and 0.6.2 ship together in this one build.

### Added (planned as 0.6.1)
- **Built-in exercise list** of about 150 lifts, tagged by main muscle, helper muscles, movement
  and equipment. Your exercise names are matched to it (plurals and short forms like "DB" are
  fine); every exercise in your MAPS files matches. An exercise that isn't in the list can be
  given its main muscle from the pencil menu (Muscles).
- **Swap exercise** (pencil menu): picks from similar exercises (same movement and main muscle
  first) or a name you type, for today only or kept in the program. "Back to …" undoes a swap.
- **Progression nudges.** Each exercise shows a suggestion such as "Try 190 × 8" with the
  reason, from your last session's reps, rep range and RIR (double progression, 5 lb steps).
  Tap it to fill the sets you haven't done yet. Deload sessions are ignored.
- **Deload week** (program pencil menu): for 7 days every workout you start is 35% lighter,
  at the bottom of its rep range, with half the sets rounded up. The program's week count
  pauses, so it ends a week later. Deload workouts are marked in the log and history and don't
  count for PRs or progression. "End deload week early" cancels it.
- **Skip and swap a workout.** SKIP on the home screen moves today's scheduled workout to the
  next training day and slides the rest of the schedule forward. "Swap today's workout" does a
  different one today, and the scheduled one stays next up.
- **Supersets.** Exercises labelled A1, A2 (pencil menu, or the new `superset` CSV column) are
  done together: NEXT goes A1 → A2 → back to A1 until the sets are done, and the rest timer only
  starts after A2. "(superset A)" in exercise names, as in MAPS Phase III, turns into A1/A2
  labels automatically.

### Added (planned as 0.6.2)
- **Weekly volume** on the home screen: front and back body outlines, with the muscles you
  trained this week shaded and the selected one filled in, plus sets per muscle. Each done set
  counts 1 for the main muscle and 0.5 for each helper. Arrows step through earlier weeks.
- **Easier-to-read CSVs.** Exports put a blank row and a heading line (`# MAPS · Day 1 · Mon`,
  `# Week 2 · Day 1 · Mon 2026-12-14`) between workouts. Import skips blank rows and `#` lines,
  so files still round-trip. New columns: `superset` (programs) and `deload` (log).

### Changed
- Exercise screen bottom bar: ‹ previous · ADD SET · next ›.
- Exercise history buttons are LOG · PRS · 1RM (SESSIONS and RECORDS were cut off).
- The workout screen's ADD EXERCISE is now a + icon (it was cut off).

## [0.6.0] - 2026-12-19 (versionCode 10)

First of three releases from the December feature plan (0.6.1 and 0.6.2 follow).

### Added
- **Rest timer.** Marking a set done starts a countdown at the top of the exercise, with
  −15, +30 and SKIP. Compound lifts rest 3:00 and everything else 1:30 by default; change any
  exercise from its pencil menu (Rest time). When rest is over the phone buzzes and Workout Log
  comes forward, even with the screen off. The first time, the phone may ask to allow
  notifications: allow it, or the buzz can't wake the screen. New `alerts` capability.
- **Settings switches:** rest timer on/off, rest timer buzz on/off (the timer still counts down
  silently), warm-up sets on/off, and "Last time from: any program / this program only".
- **Warm-up sets** above the working sets: 40% × 8, 60% × 5, 80% × 3 of set 1's weight,
  rounded to 5 lbs. On for compound lifts; each exercise has its own switch in the pencil menu.
  Tap a warm-up to tick it off. Warm-ups don't count for records.
- **Personal records and estimated 1RM.** Heaviest weight, best estimated 1RM
  (weight × (1 + (reps + RIR) / 30), up to 12 reps to failure) and most reps at each weight,
  from sets marked done. A set that beats one shows **PR** in its # column, and the Finish
  screen lists the new PRs.
- **Exercise history page** ("History & records" on each exercise): every session, the records,
  or the estimated 1RM per session with a bar trend.

### Changed
- **RIR only.** The RPE/RIR switch is gone. On first launch, program exercises switch to RIR and
  their RPE numbers are blanked, because RPE can't be turned into RIR. Logged workouts keep the
  RPE they were recorded with, but RPE isn't used for 1RM estimates. Imported programs are
  always RIR (RPE numbers in a file are dropped). See D-020.

## [0.5.0] - 2026-12-16 (versionCode 9)

The project is now **Workout Log** everywhere. Versions up to 0.4.3 were called LIFT.

### Changed
- **New tool id: `com.johnnyelectronicgear.workoutlog`** (was `com.johnnyelectronicgear.lift`).
  The phone sees this as a new tool, so **move your data with export/import** once; see
  [Moving from LIFT](docs/workout-log/INSTALLING.md#moving-from-lift-versions-before-050).
- Code renamed: package `com.johnnyelectronicgear.workoutlog`, `AppData`, `AppRepository`,
  `AppScreen`, `AppPage`, `APP_VERSION`; data file `workout-log-data.json`.
- Docs moved to `docs/workout-log/`, the workflow to `.github/workflows/build.yml`, and every
  link points at the `workout-log` repository. See D-019.

## [0.4.3] - 2026-12-16 (versionCode 8)

Fixes from the first real workout with the app.

### Changed
- **Straight sets reworked.** Entering a weight or reps on set 1 copies *that* number down to
  the sets not marked done/failed yet. Range and RPE/RIR are never copied. Every later set can be
  edited on its own (for a missed lift), and editing it never changes the other sets. See D-017.
- Imported programs keep each set's numbers exactly as in the CSV.

### Added
- **NEXT ›** on the exercise screen jumps to the workout's next exercise. BACK still returns to
  the workout.
- **Clear exercise** in the exercise's pencil menu, with a confirmation: blanks weight, reps,
  RPE/RIR, done marks and today's note for every set. The sets and rep ranges stay.
- **Today's note** on each exercise. It's saved with that day's logged workout (shown in the log
  entry, the `note` column of workout-log.csv and workout-log.md) and cleared for next time.
- **Last time** on the exercise screen: the sets and note from the most recent logged session
  of an exercise with the same name, from any program.

## [0.4.2] - 2026-12-16 (versionCode 7)

### Changed
- **Edit one number at a time.** In an exercise's set table, tap a weight, reps, range or
  RPE/RIR value and the keyboard opens for just that number (titled, for example, "Set 2 ·
  Weight (lbs)"). No more full set screen for a quick change. With straight sets on, the change
  applies to every set. See D-015.
- Tap the set **#** to open the full set screen, which is where DELETE SET lives now.
- Tapping the done box still cycles · → ✓ → ✕.

## [0.4.1] - 2026-12-16 (versionCode 6)

### Changed
- **Renamed to "Workout Log"** on the phone, in the Tool Manager, in Settings and in the
  Markdown exports. The tool id (`com.johnnyelectronicgear.lift`), the code and this repository
  keep the LIFT name, so it installs over 0.4.0 and keeps your data. See D-014.
- The APK is now named `Workout-Log-<version>.apk`.

### Added
- A **Make active program** row at the top of a program's screen (it was only in the pencil
  menu before).
- The build checks that `label` in lighttool.toml matches `APP_NAME` in Version.kt.

## [0.4.0] - 2026-12-16 (versionCode 5)

Programs that run for a set number of weeks, and a cleaner home screen.

### Added
- **Program length in weeks.** Open a program and tap *Length* (or *Set length* in its pencil
  menu). The week count starts with the first workout you log in it, and counts calendar weeks
  (Monday to Sunday). Home, the programs list and the program show "Week 2 of 3".
- **Program complete.** After the last week, home shows a *Program complete* card. **NEXT
  PROGRAM** makes the next program in your list active and starts it at week 1. If it was the
  last one, **RESTART** runs it again.
- **Restart from week 1** and **Move up / down in list** in a program's pencil menu. The list
  order decides which program comes next.
- **Settings screen**, from the gear at the top right of home. It shows your data totals, how
  export and import work, a *Refresh export files* button, and the version near the bottom.
- `weeks` column in programs.csv (export and import).

### Changed
- The home screen no longer shows the "LIFT" title or the version number. The version is in
  Settings.
- CSV files waiting in the Import folder are imported in name order, so "Phase I, II, III"
  arrive in that order in the programs list.

## [0.3.0] - 2026-12-15 (versionCode 4)

A visual overhaul: make the next workout obvious, and make screens easier to scan.

### Changed
- **Home:** the next (or in-progress) workout is a large framed card with the workout name in
  big type, program, size, last-done date and its first few exercises. An in-progress workout
  shows a progress bar. The whole card is tappable.
- **Lines everywhere:** a strong rule under the top bar and under each section heading, a light
  rule between list rows, and a rule above the bottom buttons.
- **List rows** show a **›** when they open something, plus a short value on the right
  (sets done "2/4", "ACTIVE" program, "NEXT" workout, "1 this wk").
- **Breadcrumbs** under the title (for example "Hypertrophy Block › Upper A") on workout,
  exercise, set, schedule and log-entry screens.
- **Sets as a table** (# · weight · reps · range · RPE/RIR · done), like the original
  mockup. Done is a filled box with ✓, failed is an outlined box with ✕. It's used in both
  the exercise screen and log entries.
- **Progress bars** for sets done, on the workout, exercise, finish and log-entry screens.
- **Workout log list** is grouped by month, with a heading per month.

### Added
- Human-friendly docs: this changelog, a LIFT README, and architecture, decision, release,
  install and CSV-format notes in [`docs/lift/`](docs/lift).
- The build no longer runs for documentation-only changes.

## [0.2.0] - 2026-12-15 (versionCode 3)

Feedback from the first week on the phone: starting a workout was confusing.

### Added
- **Home screen built around "what's next".** It shows the workout in progress with
  **RESUME**, or the next workout from the active program with **START**.
- **Active program**, chosen from a program's pencil menu (the first program created is
  active by default).
- **Weekday schedule** per workout (pencil menu, then *Set days*). The home screen shows
  today's workout, or "Rest day · next up Thursday". Workouts without days fall back to
  rotating in order.
- **Quick workout**: a workout without a program, logged as "Quick workout".
- **Calendar view for the workout log**, with a dot under each day trained, alongside the
  existing list view (top-right button switches between them).
- **Version number in the header** ("LIFT 0.2.0").
- *Stop without logging* for a workout in progress.
- A `days` column in `programs.csv`, which round-trips through import.

### Changed
- The program list moved from the home screen to its own **Programs** screen.
- Marking a set done now starts that workout if nothing else is in progress.
- The APK now ships only 64-bit ARM native libraries: **26 MB to 11 MB**.

## [0.1.1] - 2026-12-15 (versionCode 2)

### Changed
- Built as a minified release APK, the same way Light's build server does: **83 MB to 26 MB**.

## [0.1.0] - 2026-12-15 (versionCode 1)

First version on the phone, rebuilt from the summer 2025 HTML mockup.

### Added
- Programs, then workouts, then exercises, then sets. Each set has weight, reps, a rep range, RPE or RIR, and
  a done / failed / not-done mark.
- Straight sets: every set copies set 1.
- Reorder, rename and delete for programs, workouts and exercises.
- *Finish workout* copies the workout into a dated log entry and clears the marks.
- Read-only log entries, with delete.
- Data saved on the phone as JSON.
- Tool Manager integration: **Export** (`programs.csv`, `workout-log.csv`, plus Markdown
  versions) and **Import** (upload a CSV in the same format).
- GitHub Actions workflow that builds the APK and publishes it as the `latest` release.

[0.5.0]: https://github.com/johnnyelectronicgear-glitch/workout-log/compare/2799d06...14cbfd9
[0.4.3]: https://github.com/johnnyelectronicgear-glitch/workout-log/compare/05f9c2f...93d57a9
[0.4.2]: https://github.com/johnnyelectronicgear-glitch/workout-log/compare/afa3ec0...05f9c2f
[0.4.1]: https://github.com/johnnyelectronicgear-glitch/workout-log/compare/0e55ebf...afa3ec0
[0.4.0]: https://github.com/johnnyelectronicgear-glitch/workout-log/compare/c6a58e2...0e55ebf
[0.3.0]: https://github.com/johnnyelectronicgear-glitch/workout-log/compare/8fa2b3e...c6a58e2
[0.2.0]: https://github.com/johnnyelectronicgear-glitch/workout-log/compare/d634dd0...8fa2b3e
[0.1.1]: https://github.com/johnnyelectronicgear-glitch/workout-log/compare/0a2e479...d634dd0
[0.1.0]: https://github.com/johnnyelectronicgear-glitch/workout-log/commit/0a2e479

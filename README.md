# Workout Log

A simple, offline workout logger for the **Light Phone III**. (Until 0.5.0 it was called "LIFT".)

Workout Log runs as a Light "tool". You set up programs made of workouts, the workouts hold exercises
and sets, and the home screen tells you what's next. You log sets at the gym, then finish the
workout to save it to a log you can browse as a calendar or a list. Everything stays on the
phone. Programs and history can be exported to CSV or Markdown, and imported from CSV, through
Light's Tool Manager.

> **Status:** personal-use tool, under active development. It isn't in Light's public Tool
> Library yet. See [CHANGELOG.md](CHANGELOG.md) for what's in each version.

## What it does (0.6.2)

- **Home screen built around "what's next".** A big boxed card shows the workout to do today
  (or the one in progress, with a progress bar), its first few exercises, and one START or
  RESUME button. Rest days say so and show what's coming up.
- **Programs with a weekday schedule.** Give each workout its days (Mon, Thu…). One program is
  *active*; next up follows its schedule, or the rotation if no days are set.
- **Programs that run for a set number of weeks.** Home shows "Week 2 of 3". When the weeks are
  up, one button moves you to the next program in your list (handy for phased programs).
- **Quick workout** for a one-off session that isn't part of any program.
- **Logging at the gym.** Each exercise shows its sets as a table (weight, reps, rep range,
  RIR, done). Tap any number to change just that number, tap the box to mark the set done
  or failed, and finish the workout to save it to the log. NEXT moves to the next exercise,
  each exercise takes a note for the day, and you see last time's sets and note.
- **Rest timer** that starts when you mark a set done and buzzes when rest is over (3:00 for
  compound lifts, 1:30 otherwise, adjustable). Switch it, or just the buzz, off in Settings.
- **Warm-up sets** worked out from your first set (40/60/80%), on for compound lifts.
- **Personal records and estimated 1RM** per exercise, with a PR mark when you beat one, and an
  **exercise history page** (sessions, records, 1RM trend).
- **Progression nudges** ("Try 190 × 8") from your last session's reps and RIR, **deload weeks**,
  **skip or swap** a scheduled workout, **supersets** (A1/A2), and **exercise swaps** from a built-in
  list of about 150 exercises.
- **Weekly volume** per muscle on front and back body outlines.
- **Workout log** as a month calendar (a dot under each day you trained) or a list grouped by month.
- **Clear navigation.** Lines separate the bars and sections, rows have a › arrow, deeper screens
  show where you are (Program › Workout). The home screen has no title; the version is in Settings (gear icon).
- **Export and import.** Programs and history are written as CSV and Markdown to the tool's
  Export folder; CSVs dropped in its Import folder are merged in. See the [CSV format](docs/workout-log/CSV_FORMAT.md).

---

## Where things are

This repository is a **fork of Light's SDK** ([lightphone/light-sdk](https://github.com/lightphone/light-sdk)).
Light builds community tools from a fork like this, so the SDK sources stay here unchanged and
Workout Log lives in the `tool/` module.

| Path | What it is |
| --- | --- |
| [`tool/src/main/kotlin/com/johnnyelectronicgear/workoutlog/`](tool/src/main/kotlin/com/johnnyelectronicgear/workoutlog) | **All of Workout Log's code** |
| [`tool/src/test/kotlin/…/workoutlog/`](tool/src/test/kotlin/com/johnnyelectronicgear/workoutlog) | Unit tests (CSV import/export, next-up logic) |
| [`tool/lighttool.toml`](tool/lighttool.toml) | Tool id, name, **version**, permissions |
| [`.github/workflows/build.yml`](.github/workflows/build.yml) | Builds the APK on every push to `main` |
| [`CHANGELOG.md`](CHANGELOG.md) | What changed in each version |
| [`docs/workout-log/`](docs/workout-log) | Workout Log's own docs: architecture, decisions, releasing, CSV format |
| [`LIGHT_SDK_README.md`](LIGHT_SDK_README.md), `sdk/`, `plugin/`, `docs/` … | Light's SDK, unchanged from upstream |

## Documentation

- [**Installing & updating on the phone**](docs/workout-log/INSTALLING.md): for the person using it.
- [**Architecture**](docs/workout-log/ARCHITECTURE.md): how the code is organized and how data flows.
- [**Decisions**](docs/workout-log/DECISIONS.md): why things are the way they are, one entry per choice.
- [**Releasing**](docs/workout-log/RELEASING.md): bumping the version, the build pipeline, syncing with Light's SDK.
- [**CSV format**](docs/workout-log/CSV_FORMAT.md): the export and import file format.

## Quick start for a developer

You don't need a phone to work on the code, but you do need one (or Light's emulator) to try it.

1. Install [Android Studio](https://developer.android.com/studio) and open this repository's root folder.
2. Pick the **`tool`** run configuration. The code is in the folder listed above.
3. Run the unit tests: `./gradlew :tool:testDebugUnitTest -DlightSdk.toolOnly=true`
4. Build an APK: `./gradlew :tool:assembleRelease -DlightSdk.toolOnly=true`
   (output in `tool/build/outputs/apk/release/`).
5. Or just push to `main`. GitHub Actions builds it and publishes the APK as the
   [`latest` release](../../releases/tag/latest).

Light restricts which Android APIs and libraries a tool may use (no `Context`, no reflection,
an allow-list of dependencies). The build fails with a clear message if you cross a line. See
[LIGHT_SDK_README.md](LIGHT_SDK_README.md).

## License

MIT, same as Light's SDK. See [LICENSE](LICENSE).

# Workout Log architecture

A map of the code for whoever picks it up next. Every file mentioned is in
`tool/src/main/kotlin/com/johnnyelectronicgear/workoutlog/` unless the path says otherwise.

## The big picture

```
 ┌─────────────── Light Phone III (LightOS) ───────────────┐
 │                                                          │
 │   Screens (Compose)  ──reads──▶  AppRepository          │
 │   HomeScreen, ...    ◀─StateFlow─  (in-memory AppData)  │
 │        │  user taps                   │                  │
 │        └──── repo.addSet(...) ────────┤                  │
 │                                       ▼ after each change│
 │                     files/workout-log-data.json   (the data)    │
 │                     files/shared/exports/* (CSV + .md)   │
 │                     files/shared/import/*  (uploaded CSV)│
 │                                       ▲                  │
 └───────────────────────────────────────┼──────────────────┘
                                         │ USB, browser
                              Tool Manager web page on a computer
```

- **One source of truth.** `AppRepository` holds the whole data set (`AppData`) in a
  `StateFlow`. Screens collect it and redraw when it changes. There are no per-screen copies.
- **Every change is a pure function** `AppData -> AppData` passed to `update { }`. The new
  value is published right away, then written to disk in the background.
- **No network, no permissions.** `lighttool.toml` asks for nothing.

## Files

| File | Role |
| --- | --- |
| `Model.kt` | The data classes (`AppData`, `Program`, `Workout`, `Exercise`, `WorkoutSet`, `LogEntry`, `ActiveSession`), all `@Serializable`. Also small pure helpers such as `nextUp()` (what the home screen suggests), `weekOn()`/`weekLabel()` (program length) and `programAfter()`, `describe()` (formatting a set) and `syncedToFirstSet()` (straight sets). |
| `AppRepository.kt` | The store. Loads and saves JSON, holds every mutation (add/rename/delete, sets, sessions, finish workout), writes exports and processes imports. A singleton per process. |
| `Exports.kt` | Turns `AppData` into `programs.csv`, `workout-log.csv`, `programs.md` and `workout-log.md`. |
| `Imports.kt` | Parses an uploaded CSV and merges it into `AppData`. Pure function, unit-tested. |
| `ToolEntryPoint.kt` | `@EntryPoint` for the SDK. Declares the **Export** and **Import** folders that the Tool Manager shows, and receives the rest timer's alert (`onAlert`). |
| `Version.kt` | `APP_VERSION` and `APP_NAME`, shown in Settings. CI checks that they match `versionName` and `label` in `lighttool.toml`. |
| `Training.kt` | Pure training logic (0.6.0): compound guess, rest-time defaults and parsing, warm-up sets, estimated 1RM, `records()`, `prsInSession()`, `prSummary()` and `history()`. Unit-tested. |
| `Library.kt` | The built-in exercise list (`ExerciseLibrary`), `Muscle`/`Movement`/`Equipment`, name matching (`matchLibrary`, `infoFor`) and `similarExercises` for swaps. See D-023. |
| `Coaching.kt` | Pure logic for 0.6.1/0.6.2: rep ranges, progression (`suggestNext`), deload (`deloaded`), supersets (`nextAfter`, `restsAfter`, `supersetsFromNames`) and `weeklyVolume`. Unit-tested in `CoachingTest.kt`. |
| `VolumeScreen.kt` | Weekly volume: front/back body outlines drawn on a Compose `Canvas`, and sets per muscle. |
| `RestTimer.kt` | The rest timer: in-memory countdown, the Light alert that ends it, the buzz, and the `RestTimerBar` composable. See D-022. |
| `HistoryScreen.kt` | `ExerciseHistoryScreen`: sessions, records, and estimated 1RM trend for one exercise name. |
| `Ui.kt` | Shared building blocks: `AppScreen` (base class with `repo`, `askText`, `confirm`, `chooseOption`, `startRestAfterSet`), `AppPage` (top bar, breadcrumb, scroll area, bottom bar, message overlay), `Rule`, `ListRow`, `SectionLabel`, `HeroCard`, `SetTable`, `SetProgress` and date helpers. See D-011 for the visual rules. |
| `CommonScreens.kt` | `ConfirmScreen` (returns true/false) and `OptionsScreen` (returns the picked index). |
| `HomeScreen.kt` | `@InitialScreen`. No title; a gear at the top right opens Settings. A big bordered `HeroCard` shows the in-progress workout (with a set progress bar) or next up from the active program, plus a preview of its first exercises, with START/RESUME, or a "Program complete" card with NEXT PROGRAM/RESTART once the program's weeks are up. Below it: other workouts, quick workout, and a "Your training" section (log with this week's count, programs). Also runs pending imports when shown. |
| `ProgramsScreen.kt`, `ProgramScreen.kt` | Program list, and one program's length and workouts, with its options (active, length, restart, move, rename, delete). |
| `SettingsScreen.kt` | Workout switches (rest timer, buzz, warm-ups, last-time scope), data totals, export/import notes, refresh exports, and the version at the bottom. |
| `WorkoutScreen.kt` | One workout's exercises. START or FINISH, plus the pencil menu (Set days, rename, stop, delete). |
| `ExerciseScreen.kt` | One exercise's sets. Tap a number to edit just that field (`editField`), tap # for the set screen, tap the mark to cycle done/failed. NEXT swaps to the next exercise in place (`exerciseId` is screen state). Also the rest timer bar, warm-ups, PR marks, today's note, *Last time* (`lastTime()`, scoped by Settings), History & records, and the pencil menu (rest time, warm-ups, straight sets, Clear exercise). |
| `SetScreen.kt` | All of one set's fields, its done mark, and DELETE SET. Opened from the # column. |
| `DaysScreen.kt` | Weekday picker for a workout's schedule. |
| `LogScreens.kt` | `FinishScreen`, `LogScreen` (calendar by default, or a list grouped by month) with the `MonthCalendar` composable, and `LogEntryScreen`. |

## Data model

```
AppData
├── programs: [Program]
│     ├── id, name, quick (hidden holder for Quick workouts)
│     ├── weeks?, startedOn?, deloads [dates], scheduleShift, skippedOn?   (0.6.1)
│     └── workouts: [Workout]
│           ├── id, name, days [1=Mon … 7=Sun], deloadBackup? (0.6.1)
│           └── exercises: [Exercise]
│                 ├── id, name, intensityType (RIR; RPE only in old log entries), straightSets
│                 ├── restSeconds?, warmups?, warmupsDone   (0.6.0; null = default for compounds)
│                 ├── superset ("A1"), swappedFrom?   (0.6.1)
│                 └── sets: [WorkoutSet]  weight?, reps?, repRange, intensity?, status (NONE|DONE|FAILED)
├── log: [LogEntry]          newest date first; a *copy* of the workout at finish time
├── activeProgramId?         which program the home screen follows
├── session?                 the workout in progress (programId, workoutId, startedOn)
├── settings                 restTimer, restBuzz, warmups, lastTimeSameProgram (0.6.0)
├── rirOnly                  true once programs were switched to RIR (0.6.0 migration)
├── customExercises          exercises you tagged yourself (0.6.1)
├── supersetsTagged          true once "(superset A)" names became A1/A2 (0.6.1 migration)
└── nextId                   one counter for every id
```

**Templates vs. history.** A `Workout` inside a program is the *template*. You edit it, and its
done/failed marks track the current session. Finishing copies it into a `LogEntry` and clears
the marks, so later edits to the template never change history.

**Compatibility.** The JSON is read with `ignoreUnknownKeys` and every new field has a
default. Data written by an older version therefore loads in a newer one. Keep it that way:
**never rename or remove a serialized field without a migration.**

## Navigation

The SDK has its own back stack (`navigateTo` / `goBack`). Android activities and system back
aren't used. Screens that return a value (Confirm, Options, Finish) are `AppScreen<T>`, and
the caller passes a `resultCallback`. The callback only runs when a result was actually
returned, so pressing back on a confirm screen does nothing.

## Light SDK constraints to know about

- No `Context`, `Activity`, `Intent`, reflection or `.java` class access in tool code. The
  build plugin and lint rules reject them (see `plugin/.../LightSdkPlugin.kt`). File access
  goes through `lightContext.filesDir` and `lightContext.fileShare`.
- Only allow-listed libraries. Workout Log uses nothing beyond what `:sdk:client` already exposes
  (Compose, coroutines, kotlinx-serialization).
- The screen is 1080 × 1240. Use Light's components (`LightTopBar`, `LightBottomBar`, which allows
  at most 3 text buttons, `LightText`, `LightTextField`, `LightScrollView`) and grid units
  (`1f.gridUnitsAsDp()`), not raw dp.
- Text entry: `editText(...)` (wrapped by `askText`) opens Light's keyboard full screen.

## Tests

`tool/src/test/.../CoachingTest.kt` covers the exercise list matching, swaps, progression, deload, skip, supersets, weekly volume and the CSV layout. `TrainingTest.kt` covers rest times, warm-ups, estimated 1RM, records and PR badges, last-time scope and the RIR migration. `CsvRoundTripTest.kt` covers CSV export/import round
trips, re-import behaviour, hand-written CSVs, straight-set syncing, the next-up schedule and
rotation, and hiding Quick workouts from exports. UI code has no automated tests and is
checked on the phone.

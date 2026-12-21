# Decision log

Short records of choices that aren't obvious from the code: what was decided, why, and what
was given up. Newest first. Add an entry when you make a choice someone might later question.

---

### D-026 · CSV layout: blank rows and "#" heading lines (2026-12-21)
**Decision:** Exports keep one row per set and the same columns, and add a blank row plus a
`# …` line in the first column before each workout. Import skips blank rows and any row whose
first filled cell starts with `#`.
**Why:** Johnny's complaint was that rows ran together in a spreadsheet; he wanted layout only,
still one file per kind. A `#` line survives Excel and Sheets and is easy to skip.

### D-025 · Deload, skip and swap change how the schedule is read, not the templates (2026-12-21)
**Decision:** A deload is a start date on the program (7 days). Starting a workout in that window
stores the workout's exercises in `deloadBackup` and lightens them (35% off, bottom of range,
half the sets rounded up); finishing or stopping puts the backup back. Skips and swaps add to
`Program.scheduleShift`, which maps each weekly training slot to the workout `shift` slots
earlier; a skip also marks today as skipped.
**Why:** Templates keep your real numbers, so nothing has to be "un-deloaded" by hand, and a
shift counter makes "slide everything forward" one number instead of rewriting weekdays.
**Cost:** A skip only applies to programs with weekdays set (a rotation has nothing to slide).

### D-024 · Progression = double progression with RIR (2026-12-21)
**Decision:** Suggestions come from the last two non-deload sessions: all sets at the top of the
range → +5 lbs and back to the bottom (hold if all at 0 RIR); in range at 3+ RIR → +5 lbs; in
range → +1 rep; below range → hold, twice → about 10% less. Only a suggestion, tap to apply.
**Why:** Modelled on MacroFactor-style double progression, which Johnny wanted in a realistic form.

### D-023 · Built-in exercise list with fuzzy name matching (2026-12-21)
**Decision:** About 150 exercises in `Library.kt`, matched to your names by words after evening
out plurals and short forms, with a 0.5 similarity threshold. Your own tags (`customExercises`)
win over the list. Superset notes in names are ignored when comparing names.
**Why:** Swaps, the body map and rest defaults need tags, and retyping MAPS names to match an
exact list would be a chore. A test checks that every MAPS exercise matches.

### D-022 · Rest timer uses a Light alert and our own buzz (2026-12-19)
**Decision:** The rest timer schedules a Light alert (`capabilities = ["alerts"]`) for the end of
rest. `ToolEntryPoint.onAlert` buzzes with `LightVibrationUsage.Alarm` (which works with the
screen off) and dismisses the alert at once. The countdown itself lives in memory
(`RestTimer`). With the buzz switched off, no alert is scheduled.
**Why:** An alert is the only SDK way to wake the phone at a set time. The SDK's alert
notification is silent, so the tool buzzes itself. Dismissing right away stops LightOS from
bringing the tool back every time the screen turns off.
**Cost:** Needs the notification permission (asked once). If the process is killed the on-screen
countdown is lost, but the alert still fires.

### D-021 · PRs and estimated 1RM (2026-12-19)
**Decision:** Three records per exercise name, from sets marked done: heaviest weight, best
estimated 1RM, most reps at each weight. Estimated 1RM is Epley with RIR added to reps
(weight × (1 + (reps + RIR) / 30)), skipped past 12 reps to failure. No PR badges the first time
an exercise is done, and a rep PR only counts at a weight lifted before.
**Why:** Epley with reps-to-failure is the usual RIR-aware estimate (it's what MacroFactor-style
apps describe), and above ~12 reps estimates get unreliable. Without the first-time rule every
set of a new exercise would be a "PR".

### D-020 · RIR only (2026-12-19)
**Decision:** Effort is logged as RIR only. A one-time migration (`AppData.rirOnly`) switches
program exercises to RIR and blanks their RPE numbers. The log keeps RPE where it was recorded.
**Why:** Johnny's call: one scale keeps things simple, and RPE can't honestly be converted to RIR.
**Cost:** Old RPE numbers stay in history but don't feed 1RM estimates or (0.6.1) progression.

### D-019 · Full rename to Workout Log, new tool id (2026-12-16)
**Decision:** Everything is renamed: tool id `com.johnnyelectronicgear.workoutlog`, Kotlin
package, class names (`AppData`, `AppRepository`, ...), docs folder, workflow and the GitHub
repository (`workout-log`). Older changelog and decision entries keep the name LIFT as history.
**Why:** Johnny officially renamed the project and preferred a clean break while it's early.
**Cost:** A new tool id is a new tool on the phone, so data moves over once with the existing
CSV export/import (see INSTALLING.md). Supersedes D-014.

### D-018 · Notes are per session; "last time" matches by exercise name across programs (2026-12-16)
**Decision:** Each exercise has a note that lives only for the current session: it's copied into
the log when the workout is finished, then cleared. The exercise screen shows the newest logged
session of an exercise with the same name (case-insensitive), from any program.
**Why:** Johnny wants to see last session's sets, weights and notes. Matching across programs means
Phase II's squats show what was done in Phase I. Same-program-only is a small change if
preferred.

### D-017 · Straight sets copy down only from set 1, only weight/reps, only to unfinished sets (2026-12-16)
**Decision:** With straight sets on, a weight or reps entry on set 1 is copied to the later sets
still marked "not done". Range and RPE/RIR aren't copied. Other sets are never locked.
**Why:** After the first workout: set 1 setting the rest is handy, but a missed lift on set 3
must be recordable without touching the others, and finished sets must keep what was done.
Replaces the old rule (later sets mirrored set 1 entirely and couldn't be edited).

### D-015 · Set table cells edit a single field (2026-12-16)
**Decision:** Each number in the set table is its own tap target that opens the keyboard for
that field only. The # column opens the full set screen. Straight sets edit set 1, so all sets
follow.
**Why:** Johnny's feedback: changing one number (say, reps after a set) shouldn't mean opening
a form for the whole row. Light's keyboard has no number-only mode, so the keyboard is
the same; only the round trip got shorter.

### D-014 · App renamed "Workout Log"; code and tool id stay LIFT (2026-12-16) · superseded by D-019
**Decision:** The name people see is "Workout Log" (`label` in lighttool.toml and `APP_NAME` in
Version.kt, checked equal by CI). The tool id, Kotlin package, repository and data file keep
"lift".
**Why:** Johnny's request. Changing the tool id would make the phone treat it as a different
tool: a second install with none of the existing programs or log.

### D-013 · Version and app name live in Settings, not on home (2026-12-16)
**Decision:** The home screen's top bar has no title, only a gear that opens Settings. Settings
shows "LIFT / Version X.Y.Z" in small type at the bottom.
**Why:** Johnny's request. Home is for today's workout; the name and version are rarely needed.

### D-012 · Program length counts calendar weeks from the first logged workout (2026-12-16)
**Decision:** A program has an optional `weeks`. Its run starts on the first workout logged in
it (`startedOn`), and week N is the Nth Monday-to-Sunday week from then. After the last week,
home offers NEXT PROGRAM (the next one in list order, started fresh) or RESTART.
**Why:** Johnny runs phased programs (MAPS Anabolic, 3 weeks per phase). Starting on the first
workout, not on import or "make active", means setting things up early doesn't eat into week 1.
Calendar weeks line up with the weekday schedule. Moving on is a button press, not automatic,
so a missed week never switches programs behind his back.
**Not done:** no automatic switch and no deload/repeat logic. Workouts can still be started
from a finished program.

### D-011 · Visual language: rules, framed hero card, table for sets (2026-12-15)
**Decision:** Strong 2 px rules frame the top bar and section headings, and light rules separate
rows. The home screen's next workout is a 2 px framed card with the name in Light's *Subtitle*
size. Sets are a table, with a filled box for done.
**Why:** Feedback after a week of use: the next workout didn't stand out, and screens blurred
together. Everything still uses Light's own type scale, black and white, and grid units, so it
looks native to LightOS. The extra structure comes from lines and size, not color.
**Where:** `Rule`, `HeroCard`, `SetTable`, `SetProgress` and `ListRow(trailing)` in `Ui.kt`.

### D-010 · Ship only arm64 native libraries (2026-12-15)
**Decision:** `abiFilters = arm64-v8a` in `tool/build.gradle.kts`.
**Why:** The Light Phone III is 64-bit ARM. The SDK pulls in a QR scanner with native libraries
for four CPU types, and LIFT doesn't use the scanner. This took the APK from 26 MB to 11 MB.
**Trade-off:** LIFT won't run on an x86 Android emulator. Remove the filter temporarily if you
need one.

### D-009 · Build a minified *release* APK in CI (2026-12-15)
**Decision:** CI runs `:tool:assembleRelease`, not `assembleDebug`.
**Why:** Light's own build server uses `assembleRelease`, so testing the same variant catches
shrinker (R8) problems early. It also took the APK from 83 MB to 26 MB.
**Note:** Both variants are signed with the SDK's public development key (see D-004).

### D-008 · Next-up follows a weekday schedule, with rotation as fallback (2026-12-15)
**Decision:** Each workout can have weekdays. The home screen shows today's workout, or the
next scheduled day. If no workout in the program has days, it rotates in program order after
the last one logged.
**Why:** Johnny trains on fixed weekdays. Rotation keeps the app useful for programs that
haven't been scheduled.

### D-007 · Quick workouts live in a hidden program (2026-12-15)
**Decision:** A program flagged `quick = true` holds quick workouts. They're removed when
finished or stopped, and the program is hidden from lists and exports.
**Why:** It reuses every existing workout, exercise and set screen and repository function
unchanged. The alternative, a parallel "ad-hoc workout" type, would have duplicated them.

### D-006 · Log entries are copies, not references (2026-12-15)
**Decision:** Finishing a workout stores a full copy of its exercises and sets in the log.
**Why:** Templates change over time (weights go up). History has to show what was actually
done that day. Entries from 0.2.0 on also store `programId`/`workoutId` so the next-up logic
can match them even after a rename.

### D-005 · One JSON file, not a database (2026-12-15)
**Decision:** All data is a single `lift-data.json`, written atomically (temp file, then
rename) after every change.
**Why:** The data is small, a few hundred KB even after years. It's a tree
(program → workout → exercise → set), which maps directly to JSON. A plain file is easy to
inspect and back up. Room (SQLite) is allowed by the SDK but would add schema and migration
work for no real benefit at this size.
**Revisit if:** the log grows large enough that saving gets slow (thousands of sessions).

### D-004 · Sideload with Light's development signing key (2026-12-15)
**Decision:** Builds are signed with `sdk/keys/lightsdk-dev.jks`, and the phone trusts it through
the Tool Manager's *Developer Keys* (`docs/sideloading/light_debug_signing_key.txt`).
**Why:** It's the documented path and needs no secret keys in the repo or CI.
**Risk:** The key is public, so the phone will trust *any* APK signed with it. Only install
APKs you built or trust. Publishing to Light's Tool Library would have Light sign it instead.

### D-003 · Import and export through the Tool Manager (2026-12-15)
**Decision:** Export with a read-only folder of CSV and Markdown files kept up to date on every
change. Import by uploading a CSV that LIFT merges the next time the home screen opens.
**Why:** It's the SDK's supported way to move files between phone and computer, with no
internet and no permissions. CSV opens in any spreadsheet, and Markdown reads well anywhere.
Import uses the same columns as export, so a file can round-trip.

### D-002 · Build in GitHub Actions; Johnny doesn't run Android Studio (2026-12-13)
**Decision:** Every push to `main` builds the APK and republishes the `latest` GitHub release.
**Why:** The owner wanted to test and use the tool without maintaining a local Android build
setup.

### D-001 · Fork of Light's SDK, tool in `tool/` (2026-12-13)
**Decision:** The repository is a fork of `lightphone/light-sdk`, and LIFT replaces the sample
in `tool/`.
**Why:** Light's README recommends this layout, and its build server expects
`gradle.properties`, `tool/lighttool.toml`, `tool/build.gradle.kts` and `tool/src/main/` in
these places. It also makes pulling SDK updates a normal `git merge` (see RELEASING.md).
The SDK's own release and PR workflows were deleted because they'd try to publish the SDK.

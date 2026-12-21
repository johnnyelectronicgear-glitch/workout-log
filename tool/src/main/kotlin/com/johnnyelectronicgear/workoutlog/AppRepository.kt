package com.johnnyelectronicgear.workoutlog

import android.util.Log
import com.thelightphone.sdk.LightFileShare
import com.thelightphone.sdk.SealedLightContext
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

/**
 * Holds all of Workout Log's data in memory and saves it to a JSON file in the tool's private storage
 * after every change. Nothing leaves the phone.
 */
class AppRepository private constructor(
    private val file: File,
    private val fileShare: LightFileShare,
) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveLock = Mutex()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    init {
        // 0.6.0: programs switch to RIR only, once
        if (!_data.value.rirOnly) update { it.migratedToRirOnly() }
        // 0.6.1: "(superset A)" in names becomes A1/A2 labels, once
        if (!_data.value.supersetsTagged) update { it.migratedSupersets() }
    }

    private fun load(): AppData = try {
        if (file.exists()) json.decodeFromString(AppData.serializer(), file.readText()) else AppData()
    } catch (e: Exception) {
        Log.e(TAG, "Could not read saved data, keeping a backup and starting fresh", e)
        file.copyTo(File(file.parentFile, "$FILE_NAME.broken"), overwrite = true)
        AppData()
    }

    private fun update(transform: (AppData) -> AppData) {
        val newData = synchronized(this) {
            transform(_data.value).also { _data.value = it }
        }
        saveScope.launch {
            saveLock.withLock {
                // only write the newest state; skip if a later change already superseded this one
                if (_data.value !== newData) return@withLock
                val tmp = File(file.parentFile, "$FILE_NAME.tmp")
                tmp.writeText(json.encodeToString(AppData.serializer(), newData))
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText())
                    tmp.delete()
                }
                writeExports(newData)
            }
        }
    }

    /** refreshes the CSV / Markdown files that the Tool Manager offers for download */
    private fun writeExports(data: AppData) {
        try {
            Exports.files(data).forEach { (name, content) ->
                fileShare.write("${Exports.DIR}/$name") { it.write(content) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Could not write export files", e)
        }
    }

    /** imports every CSV waiting in the Tool Manager import folder; returns a summary or null */
    fun importPending(): String? {
        // sorted by name, so "Phase I", "Phase II", "Phase III" land in the programs list in order
        val files = fileShare.list(Imports.DIR).filter { it.isFile }.sortedBy { it.name.lowercase() }
        if (files.isEmpty()) return null
        val messages = mutableListOf<String>()
        files.forEach { f ->
            val path = "${Imports.DIR}/${f.name}"
            val text = fileShare.read(path) { it.readText() }
            if (text != null) {
                var summary = ""
                update { d ->
                    val result = Imports.importCsv(d, text)
                    summary = result.summary
                    result.data
                }
                messages += "${f.name}: $summary"
            }
            fileShare.delete(path)
        }
        return messages.joinToString("\n")
    }

    /** writes the export files once, e.g. on first launch before anything changed */
    fun refreshExports() {
        saveScope.launch {
            saveLock.withLock { writeExports(_data.value) }
        }
    }

    // ── lookups ──────────────────────────────────────────────────────

    fun program(programId: Long): Program? = _data.value.programs.find { it.id == programId }

    fun workout(programId: Long, workoutId: Long): Workout? =
        program(programId)?.workouts?.find { it.id == workoutId }

    fun exercise(programId: Long, workoutId: Long, exerciseId: Long): Exercise? =
        workout(programId, workoutId)?.exercises?.find { it.id == exerciseId }

    // ── settings ─────────────────────────────────────────────────────

    fun updateSettings(transform: (Settings) -> Settings) = update { it.copy(settings = transform(it.settings)) }

    // ── programs ─────────────────────────────────────────────────────

    fun addProgram(name: String) = update { d ->
        d.copy(
            programs = d.programs + Program(d.nextId, name),
            nextId = d.nextId + 1,
            // the first program becomes the active one
            activeProgramId = d.activeProgramId ?: d.nextId,
        )
    }

    fun setActiveProgram(programId: Long) = update { it.copy(activeProgramId = programId) }

    /** makes [programId] active and starts it fresh from week 1 */
    fun startProgramFresh(programId: Long) = update { d ->
        d.copy(
            activeProgramId = programId,
            programs = d.programs.map { if (it.id == programId) it.freshRun() else it },
        )
    }

    fun setProgramWeeks(programId: Long, weeks: Int?) = updateProgram(programId) { it.copy(weeks = weeks) }

    fun restartProgram(programId: Long) = updateProgram(programId) { it.freshRun() }

    /** moves a program up (-1) or down (+1) in the list; the order decides what comes next */
    fun moveProgram(programId: Long, direction: Int) = update { d ->
        val visible = d.visiblePrograms.toMutableList()
        val i = visible.indexOfFirst { it.id == programId }
        val j = i + direction
        if (i < 0 || j !in visible.indices) return@update d
        visible[i] = visible[j].also { visible[j] = visible[i] }
        d.copy(programs = visible + d.programs.filter { it.quick })
    }

    fun renameProgram(programId: Long, name: String) = updateProgram(programId) { it.copy(name = name) }

    fun deleteProgram(programId: Long) = update { d ->
        d.copy(
            programs = d.programs.filterNot { it.id == programId },
            activeProgramId = d.activeProgramId.takeUnless { it == programId },
            session = d.session.takeUnless { it?.programId == programId },
        )
    }

    private fun updateProgram(programId: Long, transform: (Program) -> Program) = update { d ->
        d.copy(programs = d.programs.map { if (it.id == programId) transform(it) else it })
    }

    // ── workouts ─────────────────────────────────────────────────────

    fun addWorkout(programId: Long, name: String) = update { d ->
        d.copy(
            programs = d.programs.map { p ->
                if (p.id == programId) p.copy(workouts = p.workouts + Workout(d.nextId, name)) else p
            },
            nextId = d.nextId + 1,
        )
    }

    fun renameWorkout(programId: Long, workoutId: Long, name: String) =
        updateWorkout(programId, workoutId) { it.copy(name = name) }

    fun setWorkoutDays(programId: Long, workoutId: Long, days: List<Int>) =
        updateWorkout(programId, workoutId) { it.copy(days = days.distinct().sorted()) }

    fun deleteWorkout(programId: Long, workoutId: Long) = update { d ->
        d.copy(
            programs = d.programs.map { p ->
                if (p.id == programId) p.copy(workouts = p.workouts.filterNot { it.id == workoutId }) else p
            },
            session = d.session.takeUnless { it?.programId == programId && it.workoutId == workoutId },
        )
    }

    // ── sessions (the workout being done right now) ──────────────────

    /** starts a workout; in a deload week its numbers are lightened for today (0.6.1) */
    fun startSession(programId: Long, workoutId: Long) = update { d ->
        val today = java.time.LocalDate.now()
        val program = d.programs.find { it.id == programId }
        val deload = program != null && !program.quick && program.activeDeload(today) != null
        d.copy(
            session = ActiveSession(programId, workoutId, todayIso()),
            programs = if (!deload) d.programs else d.programs.map { p ->
                if (p.id != programId) p
                else p.copy(
                    workouts = p.workouts.map { w ->
                        if (w.id != workoutId || w.deloadBackup != null) w
                        else w.copy(
                            deloadBackup = w.exercises,
                            exercises = w.exercises.map { it.deloaded(d.stepFor(it.name)) },
                        )
                    },
                )
            },
        )
    }

    // ── deload, skip and swap (0.6.1) ────────────────────────────────

    fun startDeload(programId: Long) = updateProgram(programId) { p ->
        p.copy(deloads = p.deloads + todayIso())
    }

    /** ends a running deload early: it no longer counts as a paused week */
    fun endDeload(programId: Long) = updateProgram(programId) { p ->
        val active = p.activeDeload(java.time.LocalDate.now())?.toString()
        p.copy(deloads = p.deloads.filterNot { it == active })
    }

    /** today's scheduled workout moves to the next training day; the rest slide forward */
    fun skipToday(programId: Long) = updateProgram(programId) { p ->
        p.copy(scheduleShift = p.scheduleShift + 1, skippedOn = todayIso())
    }

    /**
     * Does [workoutId] today instead of today's scheduled workout, which stays next up. With no
     * schedule (rotation) it just starts the workout.
     */
    fun swapToday(programId: Long, workoutId: Long, replacesScheduled: Boolean) {
        if (replacesScheduled) updateProgram(programId) { p -> p.copy(scheduleShift = p.scheduleShift + 1) }
        startSession(programId, workoutId)
    }

    /** stops the current workout without logging it and clears its done marks */
    fun cancelSession() = update { d ->
        val s = d.session ?: return@update d
        d.copy(
            programs = d.programs.mapNotNull { p ->
                if (p.id != s.programId) p
                else p.copy(
                    workouts = p.workouts.mapNotNull { w ->
                        when {
                            w.id != s.workoutId -> w
                            p.quick -> null // a quick workout only exists while it's being done
                            else -> w.clearedMarks()
                        }
                    },
                )
            },
            session = null,
        )
    }

    /** creates an empty quick workout, starts it, and returns (programId, workoutId) */
    fun startQuickWorkout(): Pair<Long, Long> {
        var ids = 0L to 0L
        update { d ->
            var nextId = d.nextId
            val existing = d.programs.find { it.quick }
            val quickProgram = existing ?: Program(nextId++, QUICK_NAME, quick = true)
            val workout = Workout(nextId++, QUICK_NAME)
            ids = quickProgram.id to workout.id
            val updated = quickProgram.copy(workouts = quickProgram.workouts + workout)
            d.copy(
                programs = if (existing == null) d.programs + updated
                else d.programs.map { if (it.id == updated.id) updated else it },
                nextId = nextId,
                session = ActiveSession(updated.id, workout.id, todayIso()),
            )
        }
        return ids
    }

    private fun updateWorkout(programId: Long, workoutId: Long, transform: (Workout) -> Workout) =
        updateProgram(programId) { p ->
            p.copy(workouts = p.workouts.map { if (it.id == workoutId) transform(it) else it })
        }

    // ── exercises ────────────────────────────────────────────────────

    /** adds an exercise with one empty set and returns its id */
    fun addExercise(programId: Long, workoutId: Long, name: String): Long {
        var newId = 0L
        update { d ->
            newId = d.nextId
            val exercise = Exercise(id = newId, name = name, sets = listOf(WorkoutSet(repRange = "8-12")))
            d.copy(
                programs = d.programs.map { p ->
                    if (p.id != programId) p
                    else p.copy(
                        workouts = p.workouts.map { w ->
                            if (w.id == workoutId) w.copy(exercises = w.exercises + exercise) else w
                        },
                    )
                },
                nextId = d.nextId + 1,
            )
        }
        return newId
    }

    fun updateExercise(
        programId: Long,
        workoutId: Long,
        exerciseId: Long,
        transform: (Exercise) -> Exercise,
    ) = updateWorkout(programId, workoutId) { w ->
        w.copy(exercises = w.exercises.map { if (it.id == exerciseId) transform(it) else it })
    }

    fun deleteExercise(programId: Long, workoutId: Long, exerciseId: Long) =
        updateWorkout(programId, workoutId) { w ->
            w.copy(exercises = w.exercises.filterNot { it.id == exerciseId })
        }

    /** moves an exercise one place up (-1) or down (+1) */
    fun moveExercise(programId: Long, workoutId: Long, exerciseId: Long, direction: Int) =
        updateWorkout(programId, workoutId) { w ->
            val list = w.exercises.toMutableList()
            val from = list.indexOfFirst { it.id == exerciseId }
            val to = from + direction
            if (from < 0 || to !in list.indices) return@updateWorkout w
            list.add(to, list.removeAt(from))
            w.copy(exercises = list)
        }

    // ── sets ─────────────────────────────────────────────────────────

    fun addSet(programId: Long, workoutId: Long, exerciseId: Long) =
        updateExercise(programId, workoutId, exerciseId) { ex ->
            val template = if (ex.straightSets) ex.sets.firstOrNull() else ex.sets.lastOrNull()
            val newSet = template?.copy(status = SetStatus.NONE) ?: WorkoutSet(repRange = "8-12")
            ex.copy(sets = ex.sets + newSet)
        }

    fun updateSet(
        programId: Long,
        workoutId: Long,
        exerciseId: Long,
        index: Int,
        transform: (WorkoutSet) -> WorkoutSet,
    ) = updateExercise(programId, workoutId, exerciseId) { ex ->
        val before = ex.sets.getOrNull(index)
        val updated = ex.copy(sets = ex.sets.mapIndexed { i, s -> if (i == index) transform(s) else s })
        val after = updated.sets.getOrNull(index)
        // straight sets: only an edit to set 1 copies down, and only the field that changed
        if (index == 0 && before != null && after != null) {
            updated.copiedDownFromFirstSet(weight = before.weight != after.weight, reps = before.reps != after.reps)
        } else {
            updated
        }
    }

    fun setSuperset(programId: Long, workoutId: Long, exerciseId: Long, label: String) =
        updateExercise(programId, workoutId, exerciseId) { it.copy(superset = label.trim().uppercase()) }

    /** fills a progression suggestion into the sets not done yet */
    fun applySuggestion(programId: Long, workoutId: Long, exerciseId: Long, s: Suggestion) =
        updateExercise(programId, workoutId, exerciseId) { it.withSuggestion(s) }

    /**
     * Swaps an exercise for [newName]. Today only keeps the program's name in `swappedFrom`, and
     * the name goes back when the workout is finished or stopped.
     */
    fun swapExercise(programId: Long, workoutId: Long, exerciseId: Long, newName: String, permanent: Boolean) =
        updateExercise(programId, workoutId, exerciseId) { ex ->
            if (permanent) ex.copy(name = newName, swappedFrom = null)
            else ex.copy(name = newName, swappedFrom = ex.swappedFrom ?: ex.name)
        }

    /** tags an exercise that isn't in the built-in list with its main muscle */
    fun tagExercise(name: String, muscle: Muscle) = update { d ->
        val info = ExerciseInfo(
            name = baseExerciseName(name),
            primary = muscle,
            equipment = guessEquipment(name),
            compound = isCompoundName(name),
        )
        d.copy(customExercises = d.customExercises.filterNot { sameExercise(it.name, name) } + info)
    }

    fun setRestSeconds(programId: Long, workoutId: Long, exerciseId: Long, seconds: Int?) =
        updateExercise(programId, workoutId, exerciseId) { it.copy(restSeconds = seconds) }

    fun setWarmups(programId: Long, workoutId: Long, exerciseId: Long, on: Boolean) =
        updateExercise(programId, workoutId, exerciseId) { it.copy(warmups = on) }

    /** ticks a warm-up set off, or back on */
    fun toggleWarmup(programId: Long, workoutId: Long, exerciseId: Long, index: Int) {
        updateExercise(programId, workoutId, exerciseId) { ex ->
            val done = if (index in ex.warmupsDone) ex.warmupsDone - index else ex.warmupsDone + index
            ex.copy(warmupsDone = done.sorted())
        }
        if (_data.value.session == null) startSession(programId, workoutId)
    }

    fun setExerciseNote(programId: Long, workoutId: Long, exerciseId: Long, note: String) =
        updateExercise(programId, workoutId, exerciseId) { it.copy(note = note) }

    fun clearExercise(programId: Long, workoutId: Long, exerciseId: Long) =
        updateExercise(programId, workoutId, exerciseId) { it.cleared() }

    /** marking a set starts the workout if nothing is in progress; returns the set's new mark */
    fun cycleSetStatus(programId: Long, workoutId: Long, exerciseId: Long, index: Int): SetStatus? {
        updateExercise(programId, workoutId, exerciseId) { ex ->
            ex.copy(sets = ex.sets.mapIndexed { i, s -> if (i == index) s.copy(status = s.status.next()) else s })
        }
        if (_data.value.session == null) startSession(programId, workoutId)
        return exercise(programId, workoutId, exerciseId)?.sets?.getOrNull(index)?.status
    }

    fun deleteSet(programId: Long, workoutId: Long, exerciseId: Long, index: Int) =
        updateExercise(programId, workoutId, exerciseId) { ex ->
            ex.copy(sets = ex.sets.filterIndexed { i, _ -> i != index })
        }

    // ── log ──────────────────────────────────────────────────────────

    /**
     * Saves a copy of the workout (with each set's done/failed mark) to the log, then clears the
     * marks so the workout is ready for next time.
     */
    fun completeWorkout(programId: Long, workoutId: Long, date: String) = update { d ->
        val program = d.programs.find { it.id == programId } ?: return@update d
        val workout = program.workouts.find { it.id == workoutId } ?: return@update d
        val entry = LogEntry(
            id = d.nextId,
            date = date,
            programName = program.name,
            workoutName = workout.name,
            exercises = workout.exercises.map { it.copy(swappedFrom = null) },
            programId = programId.takeUnless { program.quick },
            workoutId = workoutId.takeUnless { program.quick },
            deload = workout.deloadBackup != null,
        )
        // newest date first; same-day entries keep the latest on top
        val insertAt = d.log.indexOfFirst { it.date <= date }.let { if (it < 0) d.log.size else it }
        val newLog = d.log.toMutableList().apply { add(insertAt, entry) }
        d.copy(
            programs = d.programs.map { p ->
                if (p.id != programId) p
                else p.copy(
                    // the first workout logged starts the program's week count
                    startedOn = p.startedOn ?: date.takeUnless { p.quick },
                    workouts = p.workouts.mapNotNull { w ->
                        when {
                            w.id != workoutId -> w
                            p.quick -> null
                            else -> w.clearedMarks()
                        }
                    },
                )
            },
            log = newLog,
            nextId = d.nextId + 1,
            session = d.session.takeUnless { it?.programId == programId && it.workoutId == workoutId },
        )
    }

    fun deleteLogEntry(entryId: Long) = update { d ->
        d.copy(log = d.log.filterNot { it.id == entryId })
    }

    companion object {
        private const val TAG = "AppRepository"
        private const val FILE_NAME = "workout-log-data.json"
        const val QUICK_NAME = "Quick workout"

        @Volatile
        private var instance: AppRepository? = null

        fun get(context: SealedLightContext): AppRepository =
            instance ?: synchronized(this) {
                instance ?: AppRepository(File(context.filesDir, FILE_NAME), context.fileShare)
                    .also { instance = it }
            }
    }
}

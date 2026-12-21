package com.johnnyelectronicgear.workoutlog

import kotlin.math.roundToInt

// ── compound lifts, rest times and warm-ups (0.6.0) ──────────────────

/**
 * Words that mark a compound (multi-joint) lift. Until the built-in exercise list arrives in
 * 0.6.1 this is how Workout Log decides the default rest time and whether warm-ups are on.
 */
private val COMPOUND_WORDS = listOf(
    "squat", "deadlift", "bench", "press", "row", "pull-up", "pullup", "pull up", "chin",
    "dip", "pulldown", "pull-down", "lunge", "hip thrust", "clean", "snatch", "rdl", "good morning", "step-up", "step up",
)

/** words that make an exercise isolation even when a compound word appears (e.g. "leg press" stays compound) */
private val ISOLATION_WORDS = listOf("pushdown", "push-down", "pressdown", "press-down", "kickback", "fly", "flye", "raise", "curl")

fun isCompoundName(name: String): Boolean {
    val n = name.lowercase()
    if (ISOLATION_WORDS.any { it in n }) return false
    return COMPOUND_WORDS.any { it in n }
}

const val COMPOUND_REST_SECONDS = 180
const val OTHER_REST_SECONDS = 90

/** compound by the built-in list when the name is in it, else by the name's words */
fun Exercise.isCompound(): Boolean = matchLibrary(name)?.compound ?: isCompoundName(name)

/** this exercise's rest time: its own setting, else 3:00 for compounds and 1:30 for the rest */
fun Exercise.restSecondsOrDefault(): Int =
    restSeconds ?: if (isCompound()) COMPOUND_REST_SECONDS else OTHER_REST_SECONDS

/** warm-ups on for this exercise: its own switch, else on for compounds only */
fun Exercise.warmupsOn(): Boolean = warmups ?: isCompound()

/** 90 -> "1:30" */
fun formatSeconds(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/** "1:30", "90", "2" (minutes when 5 or less) -> seconds; null if it can't be read */
fun parseRestTime(text: String): Int? {
    val t = text.trim()
    if (t.isEmpty()) return null
    if (":" in t) {
        val parts = t.split(":")
        if (parts.size != 2) return null
        val m = parts[0].trim().ifEmpty { "0" }.toIntOrNull() ?: return null
        val s = parts[1].trim().toIntOrNull() ?: return null
        if (m < 0 || s !in 0..59) return null
        return m * 60 + s
    }
    val n = t.toNumberOrNull() ?: return null
    if (n < 0) return null
    // "3" or "1.5" means minutes; "90" means seconds
    return if (n <= 5) (n * 60).roundToInt() else n.roundToInt()
}

data class WarmupSet(val weight: Double, val reps: Int)

/** 40% x 8, 60% x 5, 80% x 3 of the first working set */
private val WARMUP_STEPS = listOf(0.4 to 8, 0.6 to 5, 0.8 to 3)

/** rounds to the nearest 5 lb (a 2.5 lb plate per side, or the next dumbbell) */
fun roundToStep(weight: Double, step: Double = 5.0): Double = (weight / step).roundToInt() * step

/**
 * Warm-up sets worked out from the first working set's weight. Empty when there's no weight,
 * or it's too light to need any. Steps that round to the same weight, or up to the working
 * weight, are dropped.
 */
fun warmupSets(workWeight: Double?): List<WarmupSet> {
    if (workWeight == null || workWeight < 20.0) return emptyList()
    val out = mutableListOf<WarmupSet>()
    for ((pct, reps) in WARMUP_STEPS) {
        val w = roundToStep(workWeight * pct)
        if (w <= 0.0 || w >= workWeight) continue
        if (out.any { it.weight == w }) continue
        out += WarmupSet(w, reps)
    }
    return out
}

/** the weight warm-ups are worked out from: the first set that has one */
fun Exercise.workingWeight(): Double? = sets.firstNotNullOfOrNull { it.weight?.takeIf { w -> w > 0 } }

// ── estimated 1RM and personal records (0.6.0) ───────────────────────

/** Above this many reps to failure (reps + RIR) the 1RM estimate isn't trustworthy. */
const val E1RM_MAX_REPS = 12

/**
 * Epley estimated one-rep max with reps left in the tank counted in:
 * 200 x 8 at 2 RIR is 10 reps to failure, 200 x (1 + 10/30) = 266.7.
 * Null when the set has no weight or reps, or is past [E1RM_MAX_REPS] reps to failure.
 */
fun estimatedOneRepMax(weight: Double?, reps: Int?, rir: Double?): Double? {
    if (weight == null || reps == null || weight <= 0 || reps <= 0) return null
    val toFailure = reps + (rir?.coerceAtLeast(0.0) ?: 0.0)
    if (toFailure > E1RM_MAX_REPS) return null
    if (toFailure <= 1.0) return weight
    return weight * (1 + toFailure / 30.0)
}

/** RIR counts only for exercises logged in RIR; old RPE numbers aren't converted */
fun WorkoutSet.rir(type: IntensityType): Double? = if (type == IntensityType.RIR) intensity else null

fun WorkoutSet.e1rm(type: IntensityType): Double? = estimatedOneRepMax(weight, reps, rir(type))

/** a record and the date it was set */
data class Record<T>(val value: T, val date: String)

data class ExerciseRecords(
    val heaviest: Record<Double>? = null,
    val bestE1rm: Record<Double>? = null,
    /** most reps done at each weight */
    val repsAtWeight: Map<Double, Record<Int>> = emptyMap(),
) {
    val isEmpty: Boolean get() = heaviest == null && bestE1rm == null && repsAtWeight.isEmpty()
}

/** same exercise name, ignoring case and a "(superset A)" note */
fun sameExercise(a: String, b: String): Boolean =
    baseExerciseName(a).equals(baseExerciseName(b), ignoreCase = true)

/** sets marked done, with a weight and reps, that count toward records */
private fun Exercise.recordSets(): List<WorkoutSet> =
    sets.filter { it.status == SetStatus.DONE && (it.weight ?: 0.0) > 0 && (it.reps ?: 0) > 0 }

/** The three records for an exercise, from every logged session with that name. */
fun AppData.records(exerciseName: String): ExerciseRecords {
    var heaviest: Record<Double>? = null
    var best: Record<Double>? = null
    val reps = mutableMapOf<Double, Record<Int>>()
    // oldest first, so a tie keeps the date it was first reached
    for (entry in log.asReversed()) {
        if (entry.deload) continue
        for (ex in entry.exercises) {
            if (!sameExercise(ex.name, exerciseName)) continue
            for (s in ex.recordSets()) {
                val w = s.weight!!
                val r = s.reps!!
                if (heaviest == null || w > heaviest.value) heaviest = Record(w, entry.date)
                s.e1rm(ex.intensityType)?.let { e -> if (best == null || e > best!!.value) best = Record(e, entry.date) }
                val prev = reps[w]
                if (prev == null || r > prev.value) reps[w] = Record(r, entry.date)
            }
        }
    }
    return ExerciseRecords(heaviest, best, reps)
}

enum class PrKind(val label: String) { HEAVIEST("heaviest weight"), E1RM("best estimated 1RM"), REPS("most reps at this weight") }

data class SetPr(val setIndex: Int, val kinds: List<PrKind>)

/**
 * Which of today's done sets beat the logged records. Nothing counts as a PR the first time an
 * exercise is done, and "most reps" only counts at a weight you've lifted before. Later sets
 * today are compared with earlier ones too, so only a real improvement gets the badge.
 */
fun prsInSession(records: ExerciseRecords, ex: Exercise): List<SetPr> {
    if (records.isEmpty) return emptyList()
    var heaviest = records.heaviest?.value
    var best = records.bestE1rm?.value
    val reps = records.repsAtWeight.mapValues { it.value.value }.toMutableMap()
    val out = mutableListOf<SetPr>()
    ex.sets.forEachIndexed { i, s ->
        if (s.status != SetStatus.DONE) return@forEachIndexed
        val w = s.weight ?: return@forEachIndexed
        val r = s.reps ?: return@forEachIndexed
        if (w <= 0 || r <= 0) return@forEachIndexed
        val kinds = mutableListOf<PrKind>()
        if (heaviest != null && w > heaviest!!) kinds += PrKind.HEAVIEST
        val e = s.e1rm(ex.intensityType)
        if (e != null && best != null && e > best!! + 0.05) kinds += PrKind.E1RM
        val prevReps = reps[w]
        if (prevReps != null && r > prevReps) kinds += PrKind.REPS
        if (kinds.isNotEmpty()) out += SetPr(i, kinds)
        if (heaviest == null || w > heaviest!!) heaviest = w
        if (e != null && (best == null || e > best!!)) best = e
        if (prevReps == null || r > prevReps) reps[w] = r
    }
    return out
}

/** e.g. "Bench Press: heaviest weight 205, best estimated 1RM 251" for the finish screen */
fun AppData.prSummary(workout: Workout): List<String> = workout.exercises.mapNotNull { ex ->
    val prs = prsInSession(records(ex.name), ex)
    if (prs.isEmpty()) return@mapNotNull null
    val kinds = prs.flatMap { it.kinds }.distinct()
    val parts = kinds.map { kind ->
        when (kind) {
            PrKind.HEAVIEST -> "heaviest ${ex.sets[prs.last { PrKind.HEAVIEST in it.kinds }.setIndex].weight!!.trimmed()}"
            PrKind.E1RM -> {
                val bestSet = prs.filter { PrKind.E1RM in it.kinds }
                    .maxOf { ex.sets[it.setIndex].e1rm(ex.intensityType) ?: 0.0 }
                "est. 1RM ${bestSet.roundToInt()}"
            }
            PrKind.REPS -> "rep PR"
        }
    }
    "${ex.name}: ${parts.joinToString(", ")}"
}

/** one logged session of an exercise, for the history page */
data class ExerciseSession(val entry: LogEntry, val exercise: Exercise) {
    /** best estimated 1RM of the session's done sets, if any */
    val bestE1rm: Double? get() = exercise.sets
        .filter { it.status == SetStatus.DONE }
        .mapNotNull { it.e1rm(exercise.intensityType) }
        .maxOrNull()
}

/** every logged session of an exercise, newest first */
fun AppData.history(exerciseName: String): List<ExerciseSession> = log.flatMap { entry ->
    entry.exercises.filter { sameExercise(it.name, exerciseName) }.map { ExerciseSession(entry, it) }
}

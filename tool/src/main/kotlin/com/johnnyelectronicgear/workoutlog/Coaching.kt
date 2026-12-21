package com.johnnyelectronicgear.workoutlog

import kotlin.math.ceil
import kotlin.math.roundToInt

// ── rep ranges ───────────────────────────────────────────────────────

/** "8-12", "8–12", "8 to 12" -> 8..12; "10" -> 10..10; anything else -> null */
fun parseRepRange(text: String): IntRange? {
    val nums = Regex("""\d+""").findAll(text).map { it.value.toInt() }.toList()
    return when {
        nums.isEmpty() -> null
        nums.size == 1 -> nums[0]..nums[0]
        nums[0] <= nums[1] -> nums[0]..nums[1]
        else -> nums[1]..nums[0]
    }.takeIf { it == null || it.first > 0 }
}

/** the rep range of an exercise: the first set that has one */
fun Exercise.repRange(): IntRange? = sets.firstNotNullOfOrNull { parseRepRange(it.repRange) }

// ── progression nudges (0.6.1) ───────────────────────────────────────

data class Suggestion(val weight: Double?, val reps: Int, val reason: String) {
    val label: String get() = if (weight != null) "Try ${weight.trimmed()} × $reps" else "Try $reps reps"
}

/** how much an exercise's weight goes up by: 5 lbs for everything at your gym (0.6.1) */
fun AppData.stepFor(name: String): Double = (infoFor(name)?.equipment ?: guessEquipment(name)).step

/**
 * Double progression with RIR, from your last two sessions of an exercise (newest first,
 * deloads already left out). Null when there's nothing to go on: no rep range, or no set
 * marked done with weight and reps last time.
 *
 * - Every set at the top of the range: add a step and go back to the bottom, unless every set
 *   was at 0 RIR (then hold).
 * - In range with 3+ RIR on every set: too easy, add a step.
 * - In range otherwise: same weight, one more rep.
 * - Below the range: same weight. Two sessions running: about 10% less.
 */
fun suggestNext(sessions: List<Exercise>, range: IntRange?, step: Double): Suggestion? {
    val last = sessions.firstOrNull() ?: return null
    val r = range ?: last.repRange() ?: return null
    val sets = last.sets.filter { it.status == SetStatus.DONE && it.reps != null && (it.weight ?: 0.0) > 0 }
    if (sets.isEmpty()) return null
    val weight = sets.maxOf { it.weight!! }
    val top = sets.filter { it.weight == weight }
    val reps = top.map { it.reps!! }
    val rirs = top.mapNotNull { it.rir(last.intensityType) }
    val allRir = rirs.size == top.size

    return when {
        reps.all { it >= r.last } && allRir && rirs.all { it <= 0.0 } ->
            Suggestion(weight, r.last, "Top of the range at 0 RIR: stay here until it gets easier")
        reps.all { it >= r.last } ->
            Suggestion(weight + step, r.first, "Hit ${r.last} on every set: add ${step.trimmed()} lbs")
        reps.all { it >= r.first } && allRir && rirs.all { it >= 3.0 } ->
            Suggestion(weight + step, reps.min(), "3+ reps left on every set: add ${step.trimmed()} lbs")
        reps.all { it >= r.first } ->
            Suggestion(weight, (reps.min() + 1).coerceAtMost(r.last), "In range: same weight, one more rep")
        else -> {
            val before = sessions.getOrNull(1)
            val beforeBelow = before != null && before.sets
                .filter { it.status == SetStatus.DONE && it.reps != null && (it.weight ?: 0.0) >= weight }
                .let { s -> s.isNotEmpty() && s.any { it.reps!! < r.first } }
            if (beforeBelow) {
                Suggestion(roundToStep(weight * 0.9, step), r.first, "Below ${r.first} reps twice: drop about 10%")
            } else {
                Suggestion(weight, r.first, "Below the range: same weight, aim for ${r.first}")
            }
        }
    }
}

/** the nudge for an exercise in a program, from the log */
fun AppData.suggestionFor(ex: Exercise): Suggestion? {
    val sessions = log.filterNot { it.deload }.flatMap { e -> e.exercises.filter { sameExercise(it.name, ex.name) } }
    return suggestNext(sessions.take(2), ex.repRange(), stepFor(ex.name))
}

/** puts a suggestion into the sets not marked done or failed yet */
fun Exercise.withSuggestion(s: Suggestion): Exercise = copy(
    sets = sets.map { set ->
        if (set.status != SetStatus.NONE) set
        else set.copy(weight = s.weight ?: set.weight, reps = s.reps)
    },
)

// ── deload week (0.6.1) ──────────────────────────────────────────────

const val DELOAD_WEIGHT_FACTOR = 0.65 // 35% lighter

/** how many sets a deload keeps: half, rounded up (1 -> 1, 2 -> 1, 3 -> 2, 5 -> 3) */
fun deloadSetCount(sets: Int): Int = if (sets <= 1) sets else ceil(sets / 2.0).toInt()

/** an exercise as done in a deload week: 35% lighter, bottom of the range, half the sets */
fun Exercise.deloaded(step: Double = 5.0): Exercise {
    val bottom = repRange()?.first
    val keep = deloadSetCount(sets.size)
    return copy(
        sets = sets.take(keep).map { s ->
            s.copy(
                weight = s.weight?.let { w -> roundToStep(w * DELOAD_WEIGHT_FACTOR, step).coerceAtLeast(0.0) },
                reps = bottom ?: s.reps,
                intensity = null,
            )
        },
        warmupsDone = emptyList(),
    )
}

// ── supersets (0.6.1) ────────────────────────────────────────────────

/** "A1" -> 'A'; blank -> null */
val Exercise.supersetLetter: Char? get() = superset.trim().firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() }

/** the exercises done together with [ex] (itself included), in workout order; just [ex] if none */
fun Workout.supersetOf(ex: Exercise): List<Exercise> {
    val letter = ex.supersetLetter ?: return listOf(ex)
    return exercises.filter { it.supersetLetter == letter }
}

/** the rest timer only runs after the last exercise of a superset */
fun Workout.restsAfter(ex: Exercise): Boolean = supersetOf(ex).last().id == ex.id

/**
 * Where NEXT goes from [ex]: within a superset to its next exercise, and from its last one back
 * to the first exercise that still has sets to do. Out of a finished superset (or a normal
 * exercise) to the next exercise after it. Null at the end of the workout.
 */
fun Workout.nextAfter(ex: Exercise): Exercise? {
    val group = supersetOf(ex)
    if (group.size > 1) {
        val i = group.indexOfFirst { it.id == ex.id }
        if (i < group.lastIndex) return group[i + 1]
        group.firstOrNull { g -> g.sets.any { it.status == SetStatus.NONE } }?.let { return it }
        val lastIndex = exercises.indexOfFirst { it.id == group.last().id }
        return exercises.getOrNull(lastIndex + 1)
    }
    val i = exercises.indexOfFirst { it.id == ex.id }
    return exercises.getOrNull(i + 1)
}

/** PREVIOUS: the exercise above in the list, or null at the top */
fun Workout.previousBefore(ex: Exercise): Exercise? {
    val i = exercises.indexOfFirst { it.id == ex.id }
    return if (i > 0) exercises[i - 1] else null
}

private val SUPERSET_NOTE = Regex("""\(\s*superset\s+([a-z])\d?\s*\)""", RegexOption.IGNORE_CASE)

/**
 * Turns "(superset A)" written in exercise names (like the MAPS files) into labels: the first
 * such exercise in a workout becomes A1, the next A2, and the note leaves the name.
 */
fun Workout.supersetsFromNames(): Workout {
    val counts = mutableMapOf<Char, Int>()
    return copy(
        exercises = exercises.map { ex ->
            val m = SUPERSET_NOTE.find(ex.name) ?: return@map ex
            val letter = m.groupValues[1].uppercase().first()
            val n = (counts[letter] ?: 0) + 1
            counts[letter] = n
            ex.copy(name = baseExerciseName(ex.name), superset = ex.superset.ifBlank { "$letter$n" })
        },
    )
}

/** one-time 0.6.1 step: superset notes in program exercise names become A1/A2 labels */
fun AppData.migratedSupersets(): AppData {
    if (supersetsTagged) return this
    return copy(
        programs = programs.map { p -> p.copy(workouts = p.workouts.map { it.supersetsFromNames() }) },
        supersetsTagged = true,
    )
}

// ── weekly volume (0.6.2) ────────────────────────────────────────────

/**
 * Sets per muscle in the week starting [monday]: each done set gives 1 to the exercise's main
 * muscle and 0.5 to each helper. Exercises the app can't tag are counted under [untagged].
 */
data class WeeklyVolume(val sets: Map<Muscle, Double>, val untagged: Map<String, Int>)

fun AppData.weeklyVolume(monday: java.time.LocalDate): WeeklyVolume {
    val from = monday.toString()
    val to = monday.plusDays(6).toString()
    val sets = mutableMapOf<Muscle, Double>()
    val untagged = mutableMapOf<String, Int>()
    log.filter { it.date in from..to }.forEach { entry ->
        entry.exercises.forEach { ex ->
            val done = ex.sets.count { it.status == SetStatus.DONE }
            if (done == 0) return@forEach
            val info = infoFor(ex.name)
            if (info == null) {
                val key = baseExerciseName(ex.name)
                untagged[key] = (untagged[key] ?: 0) + done
                return@forEach
            }
            sets[info.primary] = (sets[info.primary] ?: 0.0) + done
            info.helpers.filter { it != info.primary }.forEach { m -> sets[m] = (sets[m] ?: 0.0) + done * 0.5 }
        }
    }
    return WeeklyVolume(sets, untagged)
}

/** 9.5 -> "9.5", 12.0 -> "12" */
fun Double.setsLabel(): String = if (this % 1.0 == 0.0) roundToInt().toString() else toString()

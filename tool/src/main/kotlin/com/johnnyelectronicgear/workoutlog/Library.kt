package com.johnnyelectronicgear.workoutlog

import com.johnnyelectronicgear.workoutlog.Equipment.BARBELL
import com.johnnyelectronicgear.workoutlog.Equipment.BODYWEIGHT
import com.johnnyelectronicgear.workoutlog.Equipment.CABLE
import com.johnnyelectronicgear.workoutlog.Equipment.DUMBBELL
import com.johnnyelectronicgear.workoutlog.Equipment.KETTLEBELL
import com.johnnyelectronicgear.workoutlog.Equipment.MACHINE
import com.johnnyelectronicgear.workoutlog.Movement.CALF_RAISE
import com.johnnyelectronicgear.workoutlog.Movement.CORE
import com.johnnyelectronicgear.workoutlog.Movement.CURL
import com.johnnyelectronicgear.workoutlog.Movement.FLY
import com.johnnyelectronicgear.workoutlog.Movement.HINGE
import com.johnnyelectronicgear.workoutlog.Movement.HORIZONTAL_PULL
import com.johnnyelectronicgear.workoutlog.Movement.HORIZONTAL_PUSH
import com.johnnyelectronicgear.workoutlog.Movement.INCLINE_PUSH
import com.johnnyelectronicgear.workoutlog.Movement.LATERAL_RAISE
import com.johnnyelectronicgear.workoutlog.Movement.LEG_CURL
import com.johnnyelectronicgear.workoutlog.Movement.LEG_EXTENSION
import com.johnnyelectronicgear.workoutlog.Movement.LUNGE
import com.johnnyelectronicgear.workoutlog.Movement.OTHER
import com.johnnyelectronicgear.workoutlog.Movement.PULLOVER
import com.johnnyelectronicgear.workoutlog.Movement.REAR_DELT
import com.johnnyelectronicgear.workoutlog.Movement.SHRUG
import com.johnnyelectronicgear.workoutlog.Movement.SQUAT
import com.johnnyelectronicgear.workoutlog.Movement.TRICEP_EXTENSION
import com.johnnyelectronicgear.workoutlog.Movement.VERTICAL_PULL
import com.johnnyelectronicgear.workoutlog.Movement.VERTICAL_PUSH
import com.johnnyelectronicgear.workoutlog.Muscle.ABS
import com.johnnyelectronicgear.workoutlog.Muscle.ADDUCTORS
import com.johnnyelectronicgear.workoutlog.Muscle.BICEPS
import com.johnnyelectronicgear.workoutlog.Muscle.CALVES
import com.johnnyelectronicgear.workoutlog.Muscle.CHEST
import com.johnnyelectronicgear.workoutlog.Muscle.FOREARMS
import com.johnnyelectronicgear.workoutlog.Muscle.FRONT_DELTS
import com.johnnyelectronicgear.workoutlog.Muscle.GLUTES
import com.johnnyelectronicgear.workoutlog.Muscle.HAMSTRINGS
import com.johnnyelectronicgear.workoutlog.Muscle.LATS
import com.johnnyelectronicgear.workoutlog.Muscle.LOWER_BACK
import com.johnnyelectronicgear.workoutlog.Muscle.OBLIQUES
import com.johnnyelectronicgear.workoutlog.Muscle.QUADS
import com.johnnyelectronicgear.workoutlog.Muscle.REAR_DELTS
import com.johnnyelectronicgear.workoutlog.Muscle.SIDE_DELTS
import com.johnnyelectronicgear.workoutlog.Muscle.TRAPS
import com.johnnyelectronicgear.workoutlog.Muscle.TRICEPS
import com.johnnyelectronicgear.workoutlog.Muscle.UPPER_BACK
import kotlinx.serialization.Serializable

/** The muscle groups the body map and weekly volume use (0.6.1). */
@Serializable
enum class Muscle(val label: String) {
    CHEST("Chest"),
    FRONT_DELTS("Front delts"),
    SIDE_DELTS("Side delts"),
    REAR_DELTS("Rear delts"),
    BICEPS("Biceps"),
    TRICEPS("Triceps"),
    FOREARMS("Forearms"),
    ABS("Abs"),
    OBLIQUES("Obliques"),
    TRAPS("Traps"),
    LATS("Lats"),
    UPPER_BACK("Upper back"),
    LOWER_BACK("Lower back"),
    GLUTES("Glutes"),
    QUADS("Quads"),
    HAMSTRINGS("Hamstrings"),
    ADDUCTORS("Adductors"),
    CALVES("Calves"),
}

@Serializable
enum class Movement(val label: String) {
    SQUAT("Squat"),
    HINGE("Hinge"),
    LUNGE("Lunge"),
    HORIZONTAL_PUSH("Flat press"),
    INCLINE_PUSH("Incline press"),
    VERTICAL_PUSH("Overhead press"),
    HORIZONTAL_PULL("Row"),
    VERTICAL_PULL("Pull-up / pulldown"),
    FLY("Fly"),
    PULLOVER("Pullover"),
    LATERAL_RAISE("Lateral raise"),
    REAR_DELT("Rear delt"),
    SHRUG("Shrug"),
    CURL("Curl"),
    TRICEP_EXTENSION("Triceps"),
    LEG_CURL("Leg curl"),
    LEG_EXTENSION("Leg extension"),
    CALF_RAISE("Calf raise"),
    CORE("Core"),
    OTHER("Other"),
}

@Serializable
enum class Equipment(val label: String, /** the smallest jump in weight, in lbs */ val step: Double) {
    BARBELL("Barbell", 5.0), // a 2.5 lb plate per side
    DUMBBELL("Dumbbell", 5.0),
    CABLE("Cable", 5.0),
    MACHINE("Machine", 5.0),
    KETTLEBELL("Kettlebell", 5.0),
    BODYWEIGHT("Bodyweight", 5.0), // added weight, e.g. on a dip belt
}

/** One exercise's tags: what it trains and how. Built in, or tagged by you. */
@Serializable
data class ExerciseInfo(
    val name: String,
    val primary: Muscle,
    val helpers: List<Muscle> = emptyList(),
    val movement: Movement = OTHER,
    val equipment: Equipment = MACHINE,
    val compound: Boolean = false,
)

private fun e(
    name: String,
    primary: Muscle,
    movement: Movement,
    equipment: Equipment,
    compound: Boolean,
    vararg helpers: Muscle,
) = ExerciseInfo(name, primary, helpers.toList(), movement, equipment, compound)

/**
 * The built-in exercise list (0.6.1): about 150 common lifts, tagged by main muscle, helper
 * muscles, movement and equipment. Used for swaps, rest and warm-up defaults, progression
 * steps and the weekly volume body map.
 */
object ExerciseLibrary {
    val all: List<ExerciseInfo> = listOf(
        // ── chest ──
        e("Barbell Bench Press", CHEST, HORIZONTAL_PUSH, BARBELL, true, FRONT_DELTS, TRICEPS),
        e("Close-Grip Bench Press", TRICEPS, HORIZONTAL_PUSH, BARBELL, true, CHEST, FRONT_DELTS),
        e("Paused Bench Press", CHEST, HORIZONTAL_PUSH, BARBELL, true, FRONT_DELTS, TRICEPS),
        e("Floor Press", CHEST, HORIZONTAL_PUSH, BARBELL, true, TRICEPS, FRONT_DELTS),
        e("Dumbbell Bench Press", CHEST, HORIZONTAL_PUSH, DUMBBELL, true, FRONT_DELTS, TRICEPS),
        e("Flat Dumbbell Chest Press", CHEST, HORIZONTAL_PUSH, DUMBBELL, true, FRONT_DELTS, TRICEPS),
        e("Machine Chest Press", CHEST, HORIZONTAL_PUSH, MACHINE, true, FRONT_DELTS, TRICEPS),
        e("Cable Chest Press", CHEST, HORIZONTAL_PUSH, CABLE, true, FRONT_DELTS, TRICEPS),
        e("Smith Machine Bench Press", CHEST, HORIZONTAL_PUSH, MACHINE, true, FRONT_DELTS, TRICEPS),
        e("Push-Up", CHEST, HORIZONTAL_PUSH, BODYWEIGHT, true, FRONT_DELTS, TRICEPS, ABS),
        e("Decline Bench Press", CHEST, HORIZONTAL_PUSH, BARBELL, true, TRICEPS, FRONT_DELTS),
        e("Decline Dumbbell Press", CHEST, HORIZONTAL_PUSH, DUMBBELL, true, TRICEPS, FRONT_DELTS),
        e("Incline Barbell Bench Press", CHEST, INCLINE_PUSH, BARBELL, true, FRONT_DELTS, TRICEPS),
        e("Incline Barbell Chest Press", CHEST, INCLINE_PUSH, BARBELL, true, FRONT_DELTS, TRICEPS),
        e("Incline Dumbbell Press", CHEST, INCLINE_PUSH, DUMBBELL, true, FRONT_DELTS, TRICEPS),
        e("Incline Machine Press", CHEST, INCLINE_PUSH, MACHINE, true, FRONT_DELTS, TRICEPS),
        e("Incline Smith Machine Press", CHEST, INCLINE_PUSH, MACHINE, true, FRONT_DELTS, TRICEPS),
        e("Low-to-High Cable Press", CHEST, INCLINE_PUSH, CABLE, true, FRONT_DELTS, TRICEPS),
        e("Dumbbell Fly", CHEST, FLY, DUMBBELL, false, FRONT_DELTS),
        e("Incline Dumbbell Fly", CHEST, FLY, DUMBBELL, false, FRONT_DELTS),
        e("Cable Crossover", CHEST, FLY, CABLE, false, FRONT_DELTS),
        e("Cable Fly", CHEST, FLY, CABLE, false, FRONT_DELTS),
        e("Low-to-High Cable Fly", CHEST, FLY, CABLE, false, FRONT_DELTS),
        e("Pec Deck", CHEST, FLY, MACHINE, false, FRONT_DELTS),
        e("Machine Fly", CHEST, FLY, MACHINE, false, FRONT_DELTS),
        e("Dips", CHEST, HORIZONTAL_PUSH, BODYWEIGHT, true, TRICEPS, FRONT_DELTS),
        e("Weighted Dips", CHEST, HORIZONTAL_PUSH, BODYWEIGHT, true, TRICEPS, FRONT_DELTS),
        e("Machine Dip", CHEST, HORIZONTAL_PUSH, MACHINE, true, TRICEPS, FRONT_DELTS),
        e("Dumbbell Pullover", LATS, PULLOVER, DUMBBELL, false, CHEST, TRICEPS),
        e("Cable Pullover", LATS, PULLOVER, CABLE, false, TRICEPS),

        // ── shoulders ──
        e("Overhead Press", FRONT_DELTS, VERTICAL_PUSH, BARBELL, true, SIDE_DELTS, TRICEPS, TRAPS),
        e("Standing Overhead Barbell Press", FRONT_DELTS, VERTICAL_PUSH, BARBELL, true, SIDE_DELTS, TRICEPS, TRAPS),
        e("Seated Barbell Shoulder Press", FRONT_DELTS, VERTICAL_PUSH, BARBELL, true, SIDE_DELTS, TRICEPS),
        e("Barbell Behind Neck Shoulder Press", FRONT_DELTS, VERTICAL_PUSH, BARBELL, true, SIDE_DELTS, TRICEPS, TRAPS),
        e("Push Press", FRONT_DELTS, VERTICAL_PUSH, BARBELL, true, SIDE_DELTS, TRICEPS, QUADS),
        e("Dumbbell Shoulder Press", FRONT_DELTS, VERTICAL_PUSH, DUMBBELL, true, SIDE_DELTS, TRICEPS),
        e("Arnold Press", FRONT_DELTS, VERTICAL_PUSH, DUMBBELL, true, SIDE_DELTS, TRICEPS),
        e("Machine Shoulder Press", FRONT_DELTS, VERTICAL_PUSH, MACHINE, true, SIDE_DELTS, TRICEPS),
        e("Smith Machine Shoulder Press", FRONT_DELTS, VERTICAL_PUSH, MACHINE, true, SIDE_DELTS, TRICEPS),
        e("Landmine Press", FRONT_DELTS, VERTICAL_PUSH, BARBELL, true, CHEST, TRICEPS),
        e("Pike Push-Up", FRONT_DELTS, VERTICAL_PUSH, BODYWEIGHT, true, TRICEPS),
        e("Dumbbell Lateral Raise", SIDE_DELTS, LATERAL_RAISE, DUMBBELL, false, TRAPS),
        e("Lateral Raise", SIDE_DELTS, LATERAL_RAISE, DUMBBELL, false, TRAPS),
        e("Cable Lateral Raise", SIDE_DELTS, LATERAL_RAISE, CABLE, false, TRAPS),
        e("Machine Lateral Raise", SIDE_DELTS, LATERAL_RAISE, MACHINE, false, TRAPS),
        e("Barbell Upright Row", SIDE_DELTS, LATERAL_RAISE, BARBELL, true, TRAPS, BICEPS),
        e("Cable Upright Row", SIDE_DELTS, LATERAL_RAISE, CABLE, true, TRAPS, BICEPS),
        e("Dumbbell Upright Row", SIDE_DELTS, LATERAL_RAISE, DUMBBELL, true, TRAPS, BICEPS),
        e("Front Raise", FRONT_DELTS, LATERAL_RAISE, DUMBBELL, false),
        e("Cable Front Raise", FRONT_DELTS, LATERAL_RAISE, CABLE, false),
        e("Rear Delt Fly", REAR_DELTS, REAR_DELT, DUMBBELL, false, UPPER_BACK),
        e("Cable Rear Delt Fly", REAR_DELTS, REAR_DELT, CABLE, false, UPPER_BACK),
        e("Reverse Pec Deck", REAR_DELTS, REAR_DELT, MACHINE, false, UPPER_BACK),
        e("Face Pull", REAR_DELTS, REAR_DELT, CABLE, false, UPPER_BACK, TRAPS),
        e("Band Pull-Apart", REAR_DELTS, REAR_DELT, CABLE, false, UPPER_BACK),

        // ── back ──
        e("Pull-Up", LATS, VERTICAL_PULL, BODYWEIGHT, true, BICEPS, UPPER_BACK),
        e("Weighted Pull-Up", LATS, VERTICAL_PULL, BODYWEIGHT, true, BICEPS, UPPER_BACK),
        e("Chin-Up", LATS, VERTICAL_PULL, BODYWEIGHT, true, BICEPS, UPPER_BACK),
        e("Weighted Chin-Up", LATS, VERTICAL_PULL, BODYWEIGHT, true, BICEPS, UPPER_BACK),
        e("Assisted Pull-Up", LATS, VERTICAL_PULL, MACHINE, true, BICEPS, UPPER_BACK),
        e("Lat Pulldown", LATS, VERTICAL_PULL, CABLE, true, BICEPS, UPPER_BACK),
        e("Close-Grip Pulldown", LATS, VERTICAL_PULL, CABLE, true, BICEPS, UPPER_BACK),
        e("Single-Arm Cable Pulldown", LATS, VERTICAL_PULL, CABLE, true, BICEPS),
        e("Machine Pulldown", LATS, VERTICAL_PULL, MACHINE, true, BICEPS, UPPER_BACK),
        e("Straight-Arm Pulldown", LATS, PULLOVER, CABLE, false, TRICEPS),
        e("Barbell Row", UPPER_BACK, HORIZONTAL_PULL, BARBELL, true, LATS, BICEPS, REAR_DELTS, LOWER_BACK),
        e("Pendlay Row", UPPER_BACK, HORIZONTAL_PULL, BARBELL, true, LATS, BICEPS, REAR_DELTS, LOWER_BACK),
        e("T-Bar Row", UPPER_BACK, HORIZONTAL_PULL, BARBELL, true, LATS, BICEPS, REAR_DELTS),
        e("Dumbbell Row", LATS, HORIZONTAL_PULL, DUMBBELL, true, UPPER_BACK, BICEPS, REAR_DELTS),
        e("Chest-Supported Dumbbell Row", UPPER_BACK, HORIZONTAL_PULL, DUMBBELL, true, LATS, BICEPS, REAR_DELTS),
        e("Seal Row", UPPER_BACK, HORIZONTAL_PULL, BARBELL, true, LATS, BICEPS, REAR_DELTS),
        e("Seated Cable Row", UPPER_BACK, HORIZONTAL_PULL, CABLE, true, LATS, BICEPS, REAR_DELTS),
        e("Cable Row", UPPER_BACK, HORIZONTAL_PULL, CABLE, true, LATS, BICEPS, REAR_DELTS),
        e("Machine Row", UPPER_BACK, HORIZONTAL_PULL, MACHINE, true, LATS, BICEPS, REAR_DELTS),
        e("Inverted Row", UPPER_BACK, HORIZONTAL_PULL, BODYWEIGHT, true, LATS, BICEPS, REAR_DELTS),
        e("Barbell Shrug", TRAPS, SHRUG, BARBELL, false, FOREARMS),
        e("Standing Dumbbell Shrug", TRAPS, SHRUG, DUMBBELL, false, FOREARMS),
        e("Seated Dumbbell Shrug", TRAPS, SHRUG, DUMBBELL, false, FOREARMS),
        e("Cable Shrug", TRAPS, SHRUG, CABLE, false, FOREARMS),
        e("Machine Shrug", TRAPS, SHRUG, MACHINE, false, FOREARMS),
        e("Back Extension", LOWER_BACK, HINGE, BODYWEIGHT, false, GLUTES, HAMSTRINGS),

        // ── arms ──
        e("Barbell Curl", BICEPS, CURL, BARBELL, false, FOREARMS),
        e("EZ-Bar Curl", BICEPS, CURL, BARBELL, false, FOREARMS),
        e("Dumbbell Curl", BICEPS, CURL, DUMBBELL, false, FOREARMS),
        e("Dumbbell Supinating Curl", BICEPS, CURL, DUMBBELL, false, FOREARMS),
        e("Incline Dumbbell Curl", BICEPS, CURL, DUMBBELL, false, FOREARMS),
        e("Hammer Curl", BICEPS, CURL, DUMBBELL, false, FOREARMS),
        e("Dumbbell Hammer Curl", BICEPS, CURL, DUMBBELL, false, FOREARMS),
        e("Hammer Cable Curl", BICEPS, CURL, CABLE, false, FOREARMS),
        e("Cable Curl", BICEPS, CURL, CABLE, false, FOREARMS),
        e("Preacher Curl", BICEPS, CURL, BARBELL, false, FOREARMS),
        e("Machine Preacher Curl", BICEPS, CURL, MACHINE, false, FOREARMS),
        e("Concentration Curl", BICEPS, CURL, DUMBBELL, false, FOREARMS),
        e("Spider Curl", BICEPS, CURL, DUMBBELL, false, FOREARMS),
        e("Reverse Curl", FOREARMS, CURL, BARBELL, false, BICEPS),
        e("Wrist Curl", FOREARMS, CURL, DUMBBELL, false),
        e("Reverse Wrist Curl", FOREARMS, CURL, DUMBBELL, false),
        e("Farmer's Carry", FOREARMS, OTHER, DUMBBELL, true, TRAPS, ABS, OBLIQUES),
        e("Tricep Pressdown", TRICEPS, TRICEP_EXTENSION, CABLE, false),
        e("Rope Tricep Pressdown", TRICEPS, TRICEP_EXTENSION, CABLE, false),
        e("Overhead Cable Tricep Extension", TRICEPS, TRICEP_EXTENSION, CABLE, false),
        e("Dumbbell Overhead Tricep Extension", TRICEPS, TRICEP_EXTENSION, DUMBBELL, false),
        e("Barbell Skull Crusher", TRICEPS, TRICEP_EXTENSION, BARBELL, false),
        e("Dumbbell Skull Crusher", TRICEPS, TRICEP_EXTENSION, DUMBBELL, false),
        e("Dumbbell Kickback", TRICEPS, TRICEP_EXTENSION, DUMBBELL, false),
        e("Machine Tricep Extension", TRICEPS, TRICEP_EXTENSION, MACHINE, false),
        e("Bench Dips", TRICEPS, TRICEP_EXTENSION, BODYWEIGHT, true, CHEST, FRONT_DELTS),
        e("Diamond Push-Up", TRICEPS, HORIZONTAL_PUSH, BODYWEIGHT, true, CHEST, FRONT_DELTS),

        // ── legs ──
        e("Back Squat", QUADS, SQUAT, BARBELL, true, GLUTES, ADDUCTORS, LOWER_BACK),
        e("Barbell Squat", QUADS, SQUAT, BARBELL, true, GLUTES, ADDUCTORS, LOWER_BACK),
        e("Front Squat", QUADS, SQUAT, BARBELL, true, GLUTES, ABS, UPPER_BACK),
        e("Box Squat", QUADS, SQUAT, BARBELL, true, GLUTES, HAMSTRINGS, ADDUCTORS),
        e("Pause Squat", QUADS, SQUAT, BARBELL, true, GLUTES, ADDUCTORS, LOWER_BACK),
        e("Safety Bar Squat", QUADS, SQUAT, BARBELL, true, GLUTES, UPPER_BACK),
        e("Goblet Squat", QUADS, SQUAT, DUMBBELL, true, GLUTES, ADDUCTORS),
        e("Hack Squat", QUADS, SQUAT, MACHINE, true, GLUTES),
        e("Smith Machine Squat", QUADS, SQUAT, MACHINE, true, GLUTES),
        e("Leg Press", QUADS, SQUAT, MACHINE, true, GLUTES, ADDUCTORS),
        e("Pendulum Squat", QUADS, SQUAT, MACHINE, true, GLUTES),
        e("Belt Squat", QUADS, SQUAT, MACHINE, true, GLUTES, ADDUCTORS),
        e("Sissy Squat", QUADS, LEG_EXTENSION, BODYWEIGHT, false),
        e("Leg Extension", QUADS, LEG_EXTENSION, MACHINE, false),
        e("Bulgarian Split Squat", QUADS, LUNGE, DUMBBELL, true, GLUTES, ADDUCTORS),
        e("Walking Lunge", QUADS, LUNGE, DUMBBELL, true, GLUTES, ADDUCTORS),
        e("Barbell Lunge", QUADS, LUNGE, BARBELL, true, GLUTES, ADDUCTORS),
        e("Reverse Lunge", GLUTES, LUNGE, DUMBBELL, true, QUADS, ADDUCTORS),
        e("Step-Up", QUADS, LUNGE, DUMBBELL, true, GLUTES),
        e("Deadlift", HAMSTRINGS, HINGE, BARBELL, true, GLUTES, LOWER_BACK, TRAPS, FOREARMS, QUADS),
        e("Barbell Deadlift", HAMSTRINGS, HINGE, BARBELL, true, GLUTES, LOWER_BACK, TRAPS, FOREARMS, QUADS),
        e("Sumo Deadlift", GLUTES, HINGE, BARBELL, true, HAMSTRINGS, ADDUCTORS, QUADS, LOWER_BACK, TRAPS),
        e("Trap Bar Deadlift", QUADS, HINGE, BARBELL, true, GLUTES, HAMSTRINGS, LOWER_BACK, TRAPS),
        e("Romanian Deadlift", HAMSTRINGS, HINGE, BARBELL, true, GLUTES, LOWER_BACK),
        e("Dumbbell Romanian Deadlift", HAMSTRINGS, HINGE, DUMBBELL, true, GLUTES, LOWER_BACK),
        e("Stiff-Leg Deadlift", HAMSTRINGS, HINGE, BARBELL, true, GLUTES, LOWER_BACK),
        e("Good Morning", HAMSTRINGS, HINGE, BARBELL, true, GLUTES, LOWER_BACK),
        e("Kettlebell Swing", GLUTES, HINGE, KETTLEBELL, true, HAMSTRINGS, LOWER_BACK),
        e("Hip Thrust", GLUTES, HINGE, BARBELL, true, HAMSTRINGS),
        e("Glute Bridge", GLUTES, HINGE, BARBELL, true, HAMSTRINGS),
        e("Cable Pull-Through", GLUTES, HINGE, CABLE, false, HAMSTRINGS),
        e("Lying Leg Curl", HAMSTRINGS, LEG_CURL, MACHINE, false, CALVES),
        e("Seated Leg Curl", HAMSTRINGS, LEG_CURL, MACHINE, false),
        e("Nordic Curl", HAMSTRINGS, LEG_CURL, BODYWEIGHT, false),
        e("Glute-Ham Raise", HAMSTRINGS, LEG_CURL, BODYWEIGHT, false, GLUTES),
        e("Hip Adduction", ADDUCTORS, OTHER, MACHINE, false),
        e("Hip Abduction", GLUTES, OTHER, MACHINE, false),
        e("Standing Calf Raise", CALVES, CALF_RAISE, MACHINE, false),
        e("Seated Calf Raise", CALVES, CALF_RAISE, MACHINE, false),
        e("Leg Press Calf Raise", CALVES, CALF_RAISE, MACHINE, false),
        e("Single-Leg Calf Raise", CALVES, CALF_RAISE, DUMBBELL, false),

        // ── core ──
        e("Decline Sit-Up", ABS, CORE, BODYWEIGHT, false, OBLIQUES),
        e("Weighted Decline Sit-Up", ABS, CORE, BODYWEIGHT, false, OBLIQUES),
        e("Hanging Leg Raise", ABS, CORE, BODYWEIGHT, false, OBLIQUES),
        e("Captain's Chair Leg Raise", ABS, CORE, BODYWEIGHT, false, OBLIQUES),
        e("Cable Crunch", ABS, CORE, CABLE, false, OBLIQUES),
        e("Crunch", ABS, CORE, BODYWEIGHT, false),
        e("Ab Wheel Rollout", ABS, CORE, BODYWEIGHT, false, OBLIQUES, LATS),
        e("Plank", ABS, CORE, BODYWEIGHT, false, OBLIQUES),
        e("Russian Twist", OBLIQUES, CORE, BODYWEIGHT, false, ABS),
        e("Cable Woodchop", OBLIQUES, CORE, CABLE, false, ABS),
        e("Pallof Press", OBLIQUES, CORE, CABLE, false, ABS),
        e("Side Plank", OBLIQUES, CORE, BODYWEIGHT, false, ABS),
    )

    /** muscles in the order the pickers show them */
    val muscles: List<Muscle> = Muscle.entries
}

// ── matching your exercise names to the list ─────────────────────────

private val WORD_FIXES = mapOf(
    "db" to "dumbbell", "dumbbells" to "dumbbell", "bb" to "barbell", "ez" to "ez",
    "flyes" to "fly", "flye" to "fly", "flys" to "fly", "flies" to "fly",
    "presses" to "press", "pushdown" to "pressdown", "pushdowns" to "pressdown",
    "crossovers" to "crossover", "pulldowns" to "pulldown", "pullovers" to "pullover",
    "rdl" to "romanian", "ohp" to "overhead",
    "tricep" to "tricep", "triceps" to "tricep", "bicep" to "bicep", "biceps" to "bicep",
    "situp" to "sit", "situps" to "sit", "pullup" to "pull", "pullups" to "pull",
    "chinup" to "chin", "chinups" to "chin", "pushup" to "push", "pushups" to "push",
)

/** words that don't help tell exercises apart */
private val FILLER = setOf("the", "a", "with", "and", "on", "of", "to", "touch", "go", "competition", "comp", "up", "ups")

/** "Dumbbell Rows (superset A)" -> {dumbbell, row} */
fun nameWords(name: String): Set<String> =
    baseExerciseName(name).lowercase()
        .replace("'", "")
        .split(Regex("[^a-z0-9]+"))
        .filter { it.isNotEmpty() }
        .map { w ->
            WORD_FIXES[w] ?: when {
                w.endsWith("ss") -> w
                w.endsWith("es") && w.length > 4 && w.dropLast(2).endsWith("ch") -> w.dropLast(2)
                w.endsWith("s") && w.length > 3 -> w.dropLast(1)
                else -> w
            }
        }
        .filterNot { it in FILLER }
        .toSet()

private val matchCache = java.util.concurrent.ConcurrentHashMap<String, Any>()
private object NoMatch

/**
 * The built-in exercise that best matches [name], or null. Words are compared after plurals and
 * common short forms are evened out, so "Dumbbell Rows" finds "Dumbbell Row" and
 * "Rope Tricep Pressdowns" finds "Rope Tricep Pressdown".
 */
fun matchLibrary(name: String): ExerciseInfo? {
    val key = name.trim().lowercase()
    if (key.isEmpty()) return null
    val cached = matchCache[key]
    if (cached != null) return cached as? ExerciseInfo
    val words = nameWords(name)
    var best: ExerciseInfo? = null
    var bestScore = 0.0
    for (info in ExerciseLibrary.all) {
        val lib = nameWords(info.name)
        if (lib.isEmpty()) continue
        val common = words.intersect(lib).size
        if (common == 0) continue
        val union = words.union(lib).size
        var score = common.toDouble() / union
        // every word of the list's name is in yours ("Weighted Pull-Ups" has "pull"): strong hint
        if (lib.all { it in words }) score += 0.3
        if (score > bestScore) {
            bestScore = score
            best = info
        }
    }
    val result = best?.takeIf { bestScore >= 0.5 }
    matchCache[key] = result ?: NoMatch
    return result
}

/** "Barbell Curls (superset B)" -> "Barbell Curls" */
fun baseExerciseName(name: String): String =
    name.replace(Regex("""\s*\(\s*superset\s+[a-z]\d?\s*\)""", RegexOption.IGNORE_CASE), "").trim()

/** guesses equipment from the words of a name, for exercises not in the list */
fun guessEquipment(name: String): Equipment {
    val w = nameWords(name)
    return when {
        "barbell" in w || "bar" in w || "ez" in w -> BARBELL
        "dumbbell" in w -> DUMBBELL
        "cable" in w || "rope" in w -> CABLE
        "kettlebell" in w -> KETTLEBELL
        "bodyweight" in w || "weighted" in w -> BODYWEIGHT
        else -> MACHINE
    }
}

/** Tags for an exercise name: ones you set first, then the built-in list. */
fun AppData.infoFor(name: String): ExerciseInfo? =
    customExercises.firstOrNull { sameExercise(it.name, name) } ?: matchLibrary(name)

/**
 * Exercises to swap [name] for: same movement and main muscle first, then the same main
 * muscle, then the same movement. Never the exercise itself.
 */
fun AppData.similarExercises(name: String, limit: Int = 8): List<ExerciseInfo> {
    val info = infoFor(name) ?: return emptyList()
    val self = nameWords(name)
    val pool = (customExercises + ExerciseLibrary.all)
        .filterNot { nameWords(it.name) == self || it.name.equals(info.name, ignoreCase = true) }
        .distinctBy { it.name.lowercase() }
    val sameBoth = pool.filter { it.movement == info.movement && it.primary == info.primary && info.movement != OTHER }
    val sameMuscle = pool.filter { it.primary == info.primary } - sameBoth.toSet()
    val sameMove = pool.filter { it.movement == info.movement && info.movement != OTHER } - sameBoth.toSet() - sameMuscle.toSet()
    return (sameBoth + sameMuscle + sameMove).take(limit)
}

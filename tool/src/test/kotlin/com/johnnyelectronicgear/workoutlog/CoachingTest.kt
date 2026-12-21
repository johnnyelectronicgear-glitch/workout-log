package com.johnnyelectronicgear.workoutlog

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoachingTest {

    private fun done(w: Double, r: Int, rir: Double? = null, range: String = "8-12") =
        WorkoutSet(w, r, range, rir, SetStatus.DONE)

    private fun ex(name: String, vararg sets: WorkoutSet, id: Long = 1, superset: String = "") =
        Exercise(id = id, name = name, sets = sets.toList(), superset = superset)

    @Test
    fun everyMapsExerciseIsInTheList() {
        val names = listOf(
            "Arnold Presses", "Back Squat", "Barbell Behind Neck Shoulder Press", "Barbell Bench Press",
            "Barbell Curls (superset A)", "Barbell Deadlifts (touch and go)", "Barbell Rows", "Barbell Shrugs",
            "Barbell Skull Crushers", "Barbell Squats", "Barbell Upright Rows", "Bench Dips (superset B)",
            "Bodyweight Chin-Ups", "Bodyweight Decline Sit-Ups", "Box Squats", "Cable Chest Presses",
            "Cable Crossovers", "Cable Lateral Raise", "Cable Rear Delt Flyes", "Cable Rows", "Chin-Ups",
            "Competition Bench Press", "Decline Sit-Ups", "Dips (superset A)", "Dumbbell Hammer Curls",
            "Dumbbell Overhead Tricep Extension", "Dumbbell Pullovers", "Dumbbell Rows",
            "Dumbbell Shoulder Press", "Dumbbell Skull Crushers (superset A)", "Dumbbell Supinating Curls",
            "Flat Dumbbell Chest Press", "Good Mornings", "Hammer Cable Curls (superset B)",
            "Hammer Curls (superset A)", "Hanging Leg Raises", "Incline Barbell Chest Press", "Incline DB Press",
            "Incline Flyes", "Lateral Raises", "Lying Leg Curls", "Overhead Press", "Pulldowns",
            "Rear Delt Flyes", "Reverse Curls (superset B)", "Romanian Deadlift",
            "Rope Tricep Pressdowns (superset B)", "Seated Calf Raises", "Seated Dumbbell Shrugs",
            "Sissy Squats", "Standing Calf Raises", "Standing Dumbbell Shrugs", "Standing Overhead Barbell Press",
            "Tricep Pressdowns", "Weighted Decline Sit-Ups", "Weighted Dips", "Weighted Pull-Ups",
        )
        val missing = names.filter { matchLibrary(it) == null }
        assertTrue(missing.isEmpty(), "not matched: $missing")
        assertEquals(Muscle.LATS, matchLibrary("Dumbbell Rows")!!.primary)
        assertEquals("Rope Tricep Pressdown", matchLibrary("Rope Tricep Pressdowns (superset B)")!!.name)
        assertEquals(Muscle.CALVES, matchLibrary("Seated Calf Raises")!!.primary)
        assertEquals(Muscle.LATS, matchLibrary("Pulldowns")!!.primary)
        assertNull(matchLibrary("Zercher Carry Thing"))
    }

    @Test
    fun similarExercisesForSwaps() {
        val similar = AppData().similarExercises("Barbell Bench Press").map { it.name }
        assertTrue(similar.first() in listOf("Dumbbell Bench Press", "Paused Bench Press", "Floor Press", "Flat Dumbbell Chest Press", "Machine Chest Press", "Cable Chest Press", "Smith Machine Bench Press", "Push-Up", "Decline Bench Press", "Decline Dumbbell Press", "Dips", "Weighted Dips", "Machine Dip"), similar.toString())
        assertFalse("Barbell Bench Press" in similar)
        val tagged = AppData(customExercises = listOf(ExerciseInfo("Zercher Carry", Muscle.ABS)))
        assertEquals(Muscle.ABS, tagged.infoFor("zercher carry")!!.primary)
        assertTrue(tagged.similarExercises("Zercher Carry").isNotEmpty())
    }

    @Test
    fun repRanges() {
        assertEquals(8..12, parseRepRange("8-12"))
        assertEquals(12..15, parseRepRange("12–15"))
        assertEquals(10..10, parseRepRange("10"))
        assertNull(parseRepRange(""))
    }

    @Test
    fun progressionRules() {
        // top of range on every set with reps left: add a step, back to the bottom
        val top = ex("Bench", done(185.0, 12, 2.0), done(185.0, 12, 1.0))
        assertEquals(Suggestion(190.0, 8, ""), suggestNext(listOf(top), 8..12, 5.0)!!.copy(reason = ""))
        // top of range at 0 RIR: hold
        val limit = ex("Bench", done(185.0, 12, 0.0), done(185.0, 12, 0.0))
        assertEquals(185.0, suggestNext(listOf(limit), 8..12, 5.0)!!.weight)
        // in range: one more rep
        val mid = ex("Bench", done(185.0, 10, 1.0), done(185.0, 9, 1.0))
        assertEquals(Suggestion(185.0, 10, ""), suggestNext(listOf(mid), 8..12, 5.0)!!.copy(reason = ""))
        // in range but easy: add a step
        val easy = ex("Bench", done(185.0, 9, 3.0), done(185.0, 9, 4.0))
        assertEquals(190.0, suggestNext(listOf(easy), 8..12, 5.0)!!.weight)
        // below the range once: hold; twice: about 10% less
        val low = ex("Bench", done(185.0, 7, 0.0), done(185.0, 6, 0.0))
        assertEquals(Suggestion(185.0, 8, ""), suggestNext(listOf(low), 8..12, 5.0)!!.copy(reason = ""))
        assertEquals(165.0, suggestNext(listOf(low, low), 8..12, 5.0)!!.weight)
        // nothing done: no suggestion
        assertNull(suggestNext(listOf(ex("Bench", WorkoutSet(185.0, 10, "8-12"))), 8..12, 5.0))
    }

    @Test
    fun suggestionSkipsDeloadsAndFillsSets() {
        val data = AppData(
            log = listOf(
                LogEntry(2, "2026-12-14", "P", "W", listOf(ex("Row", done(100.0, 6))), deload = true),
                LogEntry(1, "2026-12-07", "P", "W", listOf(ex("Row", done(150.0, 12, 2.0), done(150.0, 12, 2.0)))),
            ),
        )
        val template = ex("Row", WorkoutSet(150.0, 12, "8-12"), WorkoutSet(150.0, 12, "8-12", status = SetStatus.DONE))
        val s = data.suggestionFor(template)!!
        assertEquals(155.0, s.weight)
        val filled = template.withSuggestion(s)
        assertEquals(155.0, filled.sets[0].weight)
        assertEquals(8, filled.sets[0].reps)
        assertEquals(150.0, filled.sets[1].weight) // already done: left alone
    }

    @Test
    fun deloadHalvesSetsAndLightens() {
        assertEquals(listOf(1, 1, 2, 2, 3), (1..5).map { deloadSetCount(it) })
        val squat = ex("Squat", *Array(5) { WorkoutSet(225.0, 10, "8-12", 2.0) })
        val d = squat.deloaded()
        assertEquals(3, d.sets.size)
        assertEquals(145.0, d.sets[0].weight) // 225 x 0.65 = 146.25 -> 145
        assertEquals(8, d.sets[0].reps)
        assertNull(d.sets[0].intensity)
    }

    @Test
    fun deloadPausesTheWeekCount() {
        val p = Program(1, "P", weeks = 3, startedOn = "2026-12-01", deloads = listOf("2026-12-08"))
        val during = LocalDate.parse("2026-12-10")
        assertNotNull(p.activeDeload(during))
        assertTrue(p.weekLabel(during)!!.startsWith("Deload week"))
        // after the deload the count resumes one week behind the calendar
        assertEquals(2, p.weekOn(LocalDate.parse("2026-12-16")).week)
        assertNull(p.activeDeload(LocalDate.parse("2026-12-16")))
    }

    @Test
    fun skipSlidesTheSchedule() {
        val a = Workout(1, "A", days = listOf(1))
        val b = Workout(2, "B", days = listOf(3))
        val c = Workout(3, "C", days = listOf(5))
        val monday = LocalDate.parse("2026-12-14")
        val program = Program(10, "P", listOf(a, b, c))
        assertEquals("A", AppData().nextUp(program, monday)!!.workout.name)
        // skip Monday: A moves to Wednesday, B to Friday, C to next Monday
        val skipped = program.copy(scheduleShift = 1, skippedOn = monday.toString())
        val next = AppData().nextUp(skipped, monday)!!
        assertEquals("A", next.workout.name)
        assertEquals("Wednesday", next.whenLabel)
        assertEquals("B", skipped.workoutsOn(monday.plusDays(4)).single().name)
        assertEquals("C", skipped.workoutsOn(monday.plusDays(7)).single().name)
        assertTrue(skipped.isRestDay(monday))
    }

    @Test
    fun supersetsFromMapsNames() {
        val w = Workout(
            1, "Day 1",
            listOf(
                ex("Cable Rows", id = 1),
                ex("Dumbbell Supinating Curls (superset A)", id = 2),
                ex("Dumbbell Overhead Tricep Extension (superset A)", id = 3),
                ex("Hammer Cable Curls (superset B)", id = 4),
                ex("Rope Tricep Pressdowns (superset B)", id = 5),
            ),
        ).supersetsFromNames()
        assertEquals(listOf("", "A1", "A2", "B1", "B2"), w.exercises.map { it.superset })
        assertEquals("Dumbbell Supinating Curls", w.exercises[1].name)
        assertTrue(sameExercise("Barbell Curls (superset B)", "barbell curls"))
    }

    @Test
    fun nextFollowsSupersetsAndRestComesAfterThePair() {
        val a1 = ex("Curl", WorkoutSet(status = SetStatus.DONE), WorkoutSet(), id = 2, superset = "A1")
        val a2 = ex("Pressdown", WorkoutSet(status = SetStatus.DONE), WorkoutSet(), id = 3, superset = "A2")
        val w = Workout(1, "W", listOf(ex("Row", id = 1), a1, a2, ex("Raise", id = 4)))
        assertEquals(2L, w.nextAfter(w.exercises[0])!!.id)
        assertEquals(3L, w.nextAfter(a1)!!.id)
        assertEquals(2L, w.nextAfter(a2)!!.id) // back to A1 for the next round
        assertFalse(w.restsAfter(a1))
        assertTrue(w.restsAfter(a2))
        val finished = w.copy(exercises = w.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(status = SetStatus.DONE) }) })
        assertEquals(4L, finished.nextAfter(finished.exercises[2])!!.id) // pair done: move on
        assertEquals(1L, w.previousBefore(a1)!!.id)
        assertNull(w.previousBefore(w.exercises[0]))
    }

    @Test
    fun weeklyVolumeGivesHelpersHalf() {
        val data = AppData(
            log = listOf(
                LogEntry(1, "2026-12-15", "P", "W", listOf(ex("Barbell Bench Press", done(185.0, 8), done(185.0, 8), WorkoutSet(185.0, 8)))),
                LogEntry(2, "2026-12-08", "P", "W", listOf(ex("Barbell Bench Press", done(185.0, 8)))), // last week
                LogEntry(3, "2026-12-16", "P", "W", listOf(ex("Mystery Move", done(10.0, 10)))),
            ),
        )
        val v = data.weeklyVolume(LocalDate.parse("2026-12-14"))
        assertEquals(2.0, v.sets[Muscle.CHEST])
        assertEquals(1.0, v.sets[Muscle.TRICEPS])
        assertEquals(1.0, v.sets[Muscle.FRONT_DELTS])
        assertEquals(mapOf("Mystery Move" to 1), v.untagged)
    }

    @Test
    fun csvHasBlankRowsAndHeadingsAndStillImports() {
        val data = AppData(
            programs = listOf(
                Program(
                    1, "MAPS", startedOn = "2026-12-07",
                    workouts = listOf(
                        Workout(2, "Day 1", listOf(ex("Curl", WorkoutSet(30.0, 10, "8-12"), id = 3, superset = "A1")), days = listOf(1)),
                        Workout(4, "Day 2", listOf(ex("Squat", WorkoutSet(225.0, 5, "4-6"), id = 5))),
                    ),
                ),
            ),
            log = listOf(
                LogEntry(6, "2026-12-14", "MAPS", "Day 1", listOf(ex("Curl", done(30.0, 10))), programId = 1, workoutId = 2, deload = true),
            ),
        )
        val programs = Exports.programsCsv(data)
        val lines = programs.split("\r\n")
        assertEquals("# MAPS · Day 1 · Mon", lines[1])
        assertEquals("", lines[3])
        assertEquals("# MAPS · Day 2", lines[4])
        val log = Exports.logCsv(data)
        assertTrue(log.split("\r\n")[1] == "# Week 2 · Day 1 · Mon 2026-12-14 · deload", log)

        val back = Imports.importCsv(AppData(), programs).data
        assertEquals(2, back.programs[0].workouts.size)
        assertEquals("A1", back.programs[0].workouts[0].exercises[0].superset)
        val logBack = Imports.importCsv(AppData(), log).data
        assertEquals(1, logBack.log.size)
        assertTrue(logBack.log[0].deload)
    }
}

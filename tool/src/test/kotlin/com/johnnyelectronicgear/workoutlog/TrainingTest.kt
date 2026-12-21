package com.johnnyelectronicgear.workoutlog

import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrainingTest {

    private fun ex(name: String, vararg sets: WorkoutSet, type: IntensityType = IntensityType.RIR) =
        Exercise(id = 1, name = name, intensityType = type, sets = sets.toList())

    private fun done(w: Double, r: Int, rir: Double? = null) = WorkoutSet(w, r, "8-12", rir, SetStatus.DONE)

    private fun entry(id: Long, date: String, vararg exercises: Exercise, programId: Long? = 10) = LogEntry(
        id = id, date = date, programName = "P", workoutName = "W", exercises = exercises.toList(), programId = programId,
    )

    @Test
    fun compoundsGetLongerRest() {
        assertTrue(isCompoundName("Barbell Squats"))
        assertTrue(isCompoundName("Incline Barbell Chest Press"))
        assertTrue(isCompoundName("Lat Pulldown"))
        assertFalse(isCompoundName("Tricep Pressdown"))
        assertFalse(isCompoundName("Cable Rear Delt Flyes"))
        assertFalse(isCompoundName("Seated Dumbbell Shrugs"))
        assertEquals(180, ex("Deadlift").restSecondsOrDefault())
        assertEquals(90, ex("Lateral Raise").restSecondsOrDefault())
        assertEquals(120, ex("Deadlift").copy(restSeconds = 120).restSecondsOrDefault())
    }

    @Test
    fun restTimeParsing() {
        assertEquals(90, parseRestTime("1:30"))
        assertEquals(180, parseRestTime("3"))
        assertEquals(90, parseRestTime("1.5"))
        assertEquals(75, parseRestTime("75"))
        assertNull(parseRestTime("abc"))
        assertNull(parseRestTime("1:75"))
        assertEquals("1:05", formatSeconds(65))
    }

    @Test
    fun warmupsFromFirstWorkingSet() {
        assertEquals(
            listOf(WarmupSet(90.0, 8), WarmupSet(135.0, 5), WarmupSet(180.0, 3)),
            warmupSets(225.0),
        )
        // light weights: steps that round to the same weight are dropped
        assertEquals(listOf(WarmupSet(10.0, 8), WarmupSet(15.0, 3)), warmupSets(20.0))
        assertTrue(warmupSets(null).isEmpty())
        assertTrue(warmupSets(10.0).isEmpty())
    }

    @Test
    fun estimatedOneRepMaxCountsRir() {
        assertEquals(267, estimatedOneRepMax(200.0, 8, 2.0)!!.roundToInt())
        assertEquals(253, estimatedOneRepMax(200.0, 8, null)!!.roundToInt())
        assertEquals(200.0, estimatedOneRepMax(200.0, 1, 0.0))
        assertNull(estimatedOneRepMax(100.0, 12, 2.0)) // 14 reps to failure: too far out
        assertNull(estimatedOneRepMax(null, 5, 1.0))
        // old RPE numbers are not read as RIR
        assertEquals(253, done(200.0, 8, 8.0).e1rm(IntensityType.RPE)!!.roundToInt())
    }

    @Test
    fun recordsAndPrBadges() {
        val data = AppData(
            log = listOf(
                entry(2, "2026-12-10", ex("Bench Press", done(185.0, 8, 2.0), done(185.0, 7, 1.0))),
                entry(1, "2026-12-07", ex("Bench Press", done(180.0, 8, 2.0), WorkoutSet(200.0, 3, status = SetStatus.FAILED))),
            ),
        )
        val rec = data.records("bench press")
        assertEquals(185.0, rec.heaviest!!.value) // the failed 200 doesn't count
        assertEquals("2026-12-10", rec.heaviest!!.date)
        assertEquals(8, rec.repsAtWeight[185.0]!!.value)

        val today = ex(
            "Bench Press",
            done(185.0, 9, 2.0), // rep PR at 185 and e1RM PR
            done(190.0, 5, 1.0), // heaviest
            done(185.0, 8, 1.0), // nothing new
            WorkoutSet(195.0, 5), // not done yet
        )
        val prs = prsInSession(rec, today)
        assertEquals(listOf(0, 1), prs.map { it.setIndex })
        assertTrue(PrKind.REPS in prs[0].kinds && PrKind.E1RM in prs[0].kinds)
        assertEquals(listOf(PrKind.HEAVIEST), prs[1].kinds)

        // the first time an exercise is done nothing is a PR
        assertTrue(prsInSession(data.records("Squat"), ex("Squat", done(225.0, 5))).isEmpty())
    }

    @Test
    fun lastTimeCanStayInTheSameProgram() {
        val program = Program(10, "MAPS")
        val data = AppData(
            log = listOf(
                entry(2, "2026-12-10", ex("Curl", done(30.0, 10)), programId = 99),
                entry(1, "2026-12-07", ex("Curl", done(25.0, 10)), programId = 10),
            ),
        )
        assertEquals(2, data.lastTime("Curl", program)!!.first.id)
        val scoped = data.copy(settings = Settings(lastTimeSameProgram = true))
        assertEquals(1, scoped.lastTime("Curl", program)!!.first.id)
    }

    @Test
    fun programsSwitchToRirOnce() {
        val data = AppData(
            programs = listOf(
                Program(
                    1, "P",
                    listOf(Workout(2, "W", listOf(ex("Row", WorkoutSet(100.0, 8, "8-12", 8.0), type = IntensityType.RPE)))),
                ),
            ),
            log = listOf(entry(3, "2026-12-01", ex("Row", done(100.0, 8, 8.0), type = IntensityType.RPE))),
        )
        val migrated = data.migratedToRirOnly()
        val row = migrated.programs[0].workouts[0].exercises[0]
        assertEquals(IntensityType.RIR, row.intensityType)
        assertNull(row.sets[0].intensity)
        assertEquals(100.0, row.sets[0].weight)
        assertEquals(IntensityType.RPE, migrated.log[0].exercises[0].intensityType) // log untouched
        assertTrue(migrated.rirOnly)
    }

    @Test
    fun importedProgramsAreRir() {
        val csv = "program,workout,exercise,intensity_type,set,weight,reps,rep_range,intensity\n" +
            "P,Day 1,Squat,RPE,1,225,5,4-6,8\n"
        val result = Imports.importCsv(AppData(rirOnly = true), csv)
        val squat = result.data.programs[0].workouts[0].exercises[0]
        assertEquals(IntensityType.RIR, squat.intensityType)
        assertNull(squat.sets[0].intensity)
    }
}

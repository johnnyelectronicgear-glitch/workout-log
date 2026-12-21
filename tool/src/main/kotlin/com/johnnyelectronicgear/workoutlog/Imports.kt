package com.johnnyelectronicgear.workoutlog

/**
 * Reads CSV files uploaded through the Tool Manager's import folder.
 *
 * - A file with the programs.csv columns adds programs and workouts. A workout that already
 *   exists (same program and workout name) has its exercises replaced by the file's.
 * - A file with a `date` column (the workout-log.csv columns) adds entries to the workout log,
 *   skipping any date + program + workout already in the log.
 *
 * Column names are matched case-insensitively and columns can be in any order. Only `program`,
 * `workout` and `exercise` are required.
 */
object Imports {
    const val DIR = "import"

    class Result(val data: AppData, val summary: String)

    fun importCsv(data: AppData, text: String): Result {
        // blank rows and "# Week 1 · Day 1" heading lines (0.6.2 exports) are skipped
        val rows = parseCsv(text.removePrefix("﻿"))
            .filter { row -> row.any { it.isNotBlank() } }
            .filterNot { row -> row.firstOrNull { it.isNotBlank() }?.trim()?.startsWith("#") == true }
        if (rows.isEmpty()) return Result(data, "file was empty")
        val header = rows.first().map { it.trim().lowercase().replace(' ', '_') }
        val missing = listOf("program", "workout", "exercise").filter { it !in header }
        if (missing.isNotEmpty()) {
            return Result(data, "skipped, missing column(s): ${missing.joinToString()}")
        }
        val records = rows.drop(1).map { cells ->
            header.indices.associate { i -> header[i] to (cells.getOrNull(i)?.trim() ?: "") }
        }
        return if ("date" in header) importLog(data, records) else importPrograms(data, records)
    }

    // ── programs ─────────────────────────────────────────────────────

    private fun importPrograms(start: AppData, records: List<Map<String, String>>): Result {
        var data = start
        var nextId = data.nextId
        var newWorkouts = 0
        var replacedWorkouts = 0

        val byProgram = records.filter { it.v("program").isNotBlank() && it.v("workout").isNotBlank() }
            .groupBy { it.v("program") }

        val programs = data.programs.toMutableList()
        byProgram.forEach { (programName, programRows) ->
            var programIndex = programs.indexOfFirst { !it.quick && it.name.equals(programName, ignoreCase = true) }
            if (programIndex < 0) {
                programs += Program(nextId++, programName)
                programIndex = programs.lastIndex
            }
            val workouts = programs[programIndex].workouts.toMutableList()
            programRows.groupBy { it.v("workout") }.forEach { (workoutName, workoutRows) ->
                val exercises = workoutRows.groupBy { it.v("exercise") }.map { (exerciseName, exRows) ->
                    // programs are RIR only from 0.6.0; RPE numbers in a file are dropped
                    exerciseFrom(nextId++, exerciseName, exRows).asRir()
                }.let { Workout(0, workoutName, it).supersetsFromNames().exercises }
                val days = parseDays(workoutRows.firstOrNull { it.v("days").isNotBlank() }?.v("days"))
                val existing = workouts.indexOfFirst { it.name.equals(workoutName, ignoreCase = true) }
                if (existing >= 0) {
                    workouts[existing] = workouts[existing].copy(
                        exercises = exercises,
                        days = days ?: workouts[existing].days,
                    )
                    replacedWorkouts++
                } else {
                    workouts += Workout(nextId++, workoutName, exercises, days.orEmpty())
                    newWorkouts++
                }
            }
            val weeks = programRows.firstNotNullOfOrNull { it.v("weeks").toIntOrNull()?.takeIf { w -> w > 0 } }
            programs[programIndex] = programs[programIndex].copy(
                workouts = workouts,
                weeks = weeks ?: programs[programIndex].weeks,
            )
        }
        data = data.copy(programs = programs, nextId = nextId)

        val parts = mutableListOf<String>()
        if (newWorkouts > 0) parts += "added ${plural(newWorkouts, "workout")}"
        if (replacedWorkouts > 0) parts += "updated ${plural(replacedWorkouts, "workout")}"
        return Result(data, parts.joinToString(", ").ifEmpty { "nothing to import" })
    }

    // ── workout log ──────────────────────────────────────────────────

    private val DATE = Regex("""\d{4}-\d{2}-\d{2}""")

    private fun importLog(start: AppData, records: List<Map<String, String>>): Result {
        var nextId = start.nextId
        val log = start.log.toMutableList()
        var added = 0
        var skipped = 0

        records.filter { DATE.matches(it.v("date")) }
            .groupBy { Triple(it.v("date"), it.v("program"), it.v("workout")) }
            .forEach { (key, rows) ->
                val (date, program, workout) = key
                val duplicate = log.any {
                    it.date == date &&
                        it.programName.equals(program, ignoreCase = true) &&
                        it.workoutName.equals(workout, ignoreCase = true)
                }
                if (duplicate) {
                    skipped++
                    return@forEach
                }
                val exercises = rows.groupBy { it.v("exercise") }.map { (name, exRows) ->
                    exerciseFrom(nextId++, name, exRows)
                }
                val deload = rows.any { it.v("deload").lowercase() in setOf("yes", "y", "true", "1") }
                log += LogEntry(nextId++, date, program, workout, exercises, deload = deload)
                added++
            }

        log.sortByDescending { it.date }
        val parts = mutableListOf("added ${plural(added, "logged workout")}")
        if (skipped > 0) parts += "skipped $skipped already in the log"
        return Result(start.copy(log = log, nextId = nextId), parts.joinToString(", "))
    }

    // ── shared ───────────────────────────────────────────────────────

    private fun Map<String, String>.v(key: String) = this[key].orEmpty()

    private fun exerciseFrom(id: Long, name: String, rows: List<Map<String, String>>): Exercise {
        val first = rows.first()
        // RIR unless the file says RPE (older logged workouts)
        val type = if (first.v("intensity_type").equals("RPE", ignoreCase = true)) IntensityType.RPE
        else IntensityType.RIR
        val straight = first.v("straight_sets").lowercase() in setOf("yes", "y", "true", "1", "on")
        val sets = rows
            .sortedBy { it.v("set").toIntOrNull() ?: Int.MAX_VALUE }
            .map { r ->
                WorkoutSet(
                    weight = r.v("weight").toNumberOrNull(),
                    reps = r.v("reps").toNumberOrNull()?.toInt(),
                    repRange = r.v("rep_range"),
                    intensity = r.v("intensity").toNumberOrNull(),
                    status = statusFrom(r.v("status")),
                )
            }
            // a row with no set details at all just names the exercise
            .filterNot { it.weight == null && it.reps == null && it.repRange.isBlank() && it.intensity == null && rows.size > 1 }
            .ifEmpty { listOf(WorkoutSet()) }
        val note = rows.firstNotNullOfOrNull { it.v("note").takeIf { n -> n.isNotBlank() } }.orEmpty()
        val superset = first.v("superset").trim().uppercase()
        return Exercise(
            id = id, name = name, intensityType = type, straightSets = straight, sets = sets, note = note,
            superset = superset,
        )
    }

    /** "Mon, Thu" / "monday thursday" -> [1, 4]; null when the cell is empty */
    private fun parseDays(text: String?): List<Int>? {
        if (text.isNullOrBlank()) return null
        val names = listOf("mo", "tu", "we", "th", "fr", "sa", "su")
        return text.lowercase().split(Regex("[^a-z]+"))
            .mapNotNull { word -> names.indexOfFirst { word.startsWith(it) }.takeIf { it >= 0 }?.plus(1) }
            .distinct().sorted()
    }

    private fun statusFrom(value: String): SetStatus = when (value.trim().lowercase()) {
        "done", "yes", "y", "true", "1", "✓" -> SetStatus.DONE
        "failed", "fail", "x", "✕" -> SetStatus.FAILED
        else -> SetStatus.NONE
    }

    /** RFC 4180 CSV: quoted fields, doubled quotes, newlines inside quotes */
    fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == ',' -> { row += field.toString(); field.clear() }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && text.getOrNull(i + 1) == '\n') i++
                    row += field.toString(); field.clear()
                    rows += row; row = mutableListOf()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row += field.toString()
            rows += row
        }
        return rows
    }
}

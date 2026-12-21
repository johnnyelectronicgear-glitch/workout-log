package com.johnnyelectronicgear.workoutlog

/**
 * Builds the files offered for download in the Tool Manager. Both CSVs can be uploaded again
 * through the import folder (see [Imports]).
 */
object Exports {
    const val DIR = "exports"

    val PROGRAM_COLUMNS = listOf(
        "program", "workout", "exercise", "superset", "intensity_type", "straight_sets",
        "set", "weight", "reps", "rep_range", "intensity", "days", "weeks",
    )
    val LOG_COLUMNS = listOf(
        "date", "program", "workout", "exercise", "intensity_type",
        "set", "weight", "reps", "rep_range", "intensity", "status", "note", "deload",
    )

    fun files(data: AppData): Map<String, String> = mapOf(
        "programs.csv" to programsCsv(data),
        "workout-log.csv" to logCsv(data),
        "programs.md" to programsMarkdown(data),
        "workout-log.md" to logMarkdown(data),
    )

    /**
     * One row per set. From 0.6.2 a blank row and a "# Program · Workout · days" line separate
     * the workouts so the file is easy to read in a spreadsheet; import skips both.
     */
    fun programsCsv(data: AppData): String = buildString {
        appendCsvRow(PROGRAM_COLUMNS)
        data.visiblePrograms.forEach { p ->
            p.workouts.forEach { w ->
                appendSeparator(listOfNotNull(p.name, w.name, w.daysLabel().ifEmpty { null }).joinToString(" · "))
                w.exercises.forEach { ex ->
                    ex.sets.forEachIndexed { i, s ->
                        appendCsvRow(
                            listOf(
                                p.name, w.name, ex.name, ex.superset, ex.intensityType.name,
                                if (ex.straightSets) "yes" else "no",
                                (i + 1).toString(), s.weight?.trimmed().orEmpty(),
                                s.reps?.toString().orEmpty(), s.repRange,
                                s.intensity?.trimmed().orEmpty(), w.daysLabel(),
                                p.weeks?.toString().orEmpty(),
                            ),
                        )
                    }
                }
            }
        }
    }

    /** One row per set, with a blank row and a "# Week 2 · Day 1 · Mon 2026-12-14" line per workout. */
    fun logCsv(data: AppData): String = buildString {
        appendCsvRow(LOG_COLUMNS)
        data.log.forEach { e ->
            appendSeparator(data.logHeading(e))
            e.exercises.forEach { ex ->
                ex.sets.forEachIndexed { i, s ->
                    appendCsvRow(
                        listOf(
                            e.date, e.programName, e.workoutName, ex.name, ex.intensityType.name,
                            (i + 1).toString(), s.weight?.trimmed().orEmpty(),
                            s.reps?.toString().orEmpty(), s.repRange,
                            s.intensity?.trimmed().orEmpty(), s.status.name.lowercase(),
                            if (i == 0) ex.note else "",
                            if (e.deload) "yes" else "",
                        ),
                    )
                }
            }
        }
    }

    fun programsMarkdown(data: AppData): String = buildString {
        appendLine("# $APP_NAME: programs")
        appendLine()
        if (data.visiblePrograms.isEmpty()) appendLine("_No programs yet._")
        data.visiblePrograms.forEach { p ->
            appendLine("## ${p.name}")
            appendLine()
            p.weeks?.let {
                appendLine("_${plural(it, "week")}_")
                appendLine()
            }
            p.workouts.forEach { w ->
                appendLine("### ${w.name}")
                appendLine()
                if (w.days.isNotEmpty()) {
                    appendLine("_${w.daysLabel()}_")
                    appendLine()
                }
                w.exercises.forEach { ex -> appendExercise(ex, withStatus = false) }
            }
        }
    }

    fun logMarkdown(data: AppData): String = buildString {
        appendLine("# $APP_NAME")
        appendLine()
        if (data.log.isEmpty()) appendLine("_No completed workouts yet._")
        data.log.forEach { e ->
            appendLine("## ${e.date} · ${e.workoutName}")
            appendLine()
            appendLine("${e.programName} · ${e.doneCount()}/${e.setCount()} sets done")
            appendLine()
            e.exercises.forEach { ex -> appendExercise(ex, withStatus = true) }
        }
    }

    private fun StringBuilder.appendExercise(ex: Exercise, withStatus: Boolean) {
        appendLine("**${ex.name.ifBlank { "Unnamed exercise" }}**")
        appendLine()
        val header = mutableListOf("Set", "Weight", "Reps", "Range", ex.intensityType.name)
        if (withStatus) header += "Done?"
        appendLine("| ${header.joinToString(" | ")} |")
        appendLine("|${header.joinToString("|") { "---" }}|")
        ex.sets.forEachIndexed { i, s ->
            val cells = mutableListOf(
                (i + 1).toString(), s.weight?.trimmed() ?: "", s.reps?.toString() ?: "",
                s.repRange, s.intensity?.trimmed() ?: "",
            )
            if (withStatus) cells += s.status.symbol()
            appendLine("| ${cells.joinToString(" | ") { it.replace("|", "\\|") }} |")
        }
        appendLine()
        if (withStatus && ex.note.isNotBlank()) {
            appendLine("> ${ex.note}")
            appendLine()
        }
    }

    /** a blank row (except right after the header), then "# heading" in the first column */
    private fun StringBuilder.appendSeparator(heading: String) {
        // more than the header row written already: separate from the workout above
        if (lastIndexOf("\r\n", length - 3) >= 0) append("\r\n")
        appendCsvRow(listOf("# $heading"))
    }

    private fun StringBuilder.appendCsvRow(cells: List<String>) {
        append(cells.joinToString(",") { csvEscape(it) })
        append("\r\n")
    }

    private fun csvEscape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value
}

/** "Week 2 · Day 1 · Mon 2026-12-14", with "deload" when it was one; the week only when known */
fun AppData.logHeading(e: LogEntry): String {
    val date = runCatching { java.time.LocalDate.parse(e.date) }.getOrNull()
    val program = programs.find { it.id == e.programId }
    val week = if (date != null && program?.startedOn != null && e.date >= program.startedOn) {
        program.weekOn(date).week
    } else null
    val day = date?.dayOfWeek?.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.US)
    return listOfNotNull(
        week?.let { "Week $it" },
        e.workoutName,
        listOfNotNull(day, e.date).joinToString(" "),
        "deload".takeIf { e.deload },
    ).joinToString(" · ")
}

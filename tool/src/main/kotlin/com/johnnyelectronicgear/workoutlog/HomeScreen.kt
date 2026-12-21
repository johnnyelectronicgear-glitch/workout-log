package com.johnnyelectronicgear.workoutlog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.gridUnitsAsDp
import androidx.compose.foundation.layout.padding
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "What am I doing today?": the workout in progress, or the next workout from the active
 * program, with one button to start it.
 */
@InitialScreen
class HomeScreen(sealedActivity: SealedLightActivity) : AppScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        var message by remember { mutableStateOf<String?>(null) }
        val today = LocalDate.now()

        // pick up any CSV uploaded through the Tool Manager since we were last on screen
        LaunchedEffect(Unit) {
            val summary = withContext(Dispatchers.IO) {
                repo.refreshExports()
                repo.importPending()
            }
            if (summary != null) message = "Imported\n\n$summary"
        }

        val session = data.session
        val sessionProgram = session?.let { s -> data.programs.find { it.id == s.programId } }
        val sessionWorkout = session?.let { s -> sessionProgram?.workouts?.find { it.id == s.workoutId } }
        val active = data.activeProgram
        val finished = active?.weekOn(today)?.finished == true
        val following = active?.let { data.programAfter(it) }
        val next = active?.takeUnless { finished }?.let { data.nextUp(it, today) }

        // SKIP only makes sense for a workout scheduled today (0.6.1)
        val canSkip = session == null && active != null && next != null &&
            next.whenLabel == "Today" && active.workouts.any { it.days.isNotEmpty() }

        val bottom: LightBarButton? = when {
            session != null && sessionWorkout != null -> LightBarButton.Text(text = "RESUME", onClick = {
                openWorkout(session.programId, session.workoutId)
            })
            active != null && finished && following != null -> LightBarButton.Text(text = "NEXT PROGRAM", onClick = {
                repo.startProgramFresh(following.id)
            })
            active != null && finished -> LightBarButton.Text(text = "RESTART", onClick = {
                repo.restartProgram(active.id)
            })
            active != null && next != null -> LightBarButton.Text(text = "START", onClick = {
                start(active.id, next.workout.id)
            })
            else -> null
        }

        AppPage(
            // no title on the home screen (0.4.0); the version lives in Settings
            title = null,
            onBack = null,
            rightButton = LightBarButton.LightIcon(
                icon = com.thelightphone.sdk.ui.LightIcons.SETTINGS,
                onClick = { navigateTo(screenFactory = { SettingsScreen(it) }) },
            ),
            bottomItems = listOfNotNull(
                if (canSkip) LightBarButton.Text(text = "SKIP", onClick = { skip(active!!, next!!.workout) }) else null,
                bottom,
            ),
            message = message,
            onDismissMessage = { message = null },
        ) {
            when {
                sessionWorkout != null && sessionProgram != null -> {
                    HeroCard(
                        label = "In progress",
                        title = sessionWorkout.name,
                        lines = listOfNotNull(sessionProgram.name.takeUnless { sessionProgram.quick }),
                        onClick = { openWorkout(sessionProgram.id, sessionWorkout.id) },
                    ) {
                        SetProgress(sessionWorkout.doneCount(), sessionWorkout.setCount())
                        ExercisePreview(sessionWorkout)
                    }
                }

                active != null && finished -> {
                    HeroCard(
                        label = "Program complete",
                        title = active.name,
                        lines = listOfNotNull(
                            "All ${plural(active.weeks ?: 0, "week")} done",
                            following?.let { "Up next: ${it.name}" }
                                ?: "Tap RESTART to run it again, or pick another program",
                        ),
                        onClick = { navigateTo(screenFactory = { ProgramScreen(it, active.id) }) },
                    )
                }

                active != null && next != null -> {
                    val label = when {
                        active.isRestDay(today) -> "Rest day · next up ${next.whenLabel.lowercase()}"
                        else -> "Next up · ${next.whenLabel.lowercase()}"
                    }
                    HeroCard(
                        label = label,
                        title = next.workout.name,
                        lines = listOfNotNull(
                            active.name,
                            active.weekLabel(today),
                            "${plural(next.workout.exercises.size, "exercise")} · ${plural(next.workout.setCount(), "set")}",
                            data.lastDone(next.workout)?.let { "Last done ${prettyDate(it)}" },
                        ),
                        onClick = { openWorkout(active.id, next.workout.id) },
                    ) {
                        ExercisePreview(next.workout)
                    }
                    if (active.workouts.size > 1) {
                        ListRow(
                            title = if (canSkip) "Swap today's workout" else "Other workouts",
                            detail = if (canSkip) "Do a different one today; ${next.workout.name} stays next up"
                            else "Start a different one from ${active.name}",
                            onClick = { pickOtherWorkout(active, replacing = next.workout.takeIf { canSkip }) },
                        )
                    }
                }

                active != null -> {
                    HeroCard(
                        label = "Next up",
                        title = "No workouts yet",
                        lines = listOf("Tap to add one to ${active.name}"),
                        onClick = { navigateTo(screenFactory = { ProgramScreen(it, active.id) }) },
                    )
                }

                else -> {
                    HeroCard(
                        label = "Welcome",
                        title = "Set up a program",
                        lines = listOf(
                            if (data.visiblePrograms.isEmpty()) "Tap here to create your first program, or start a quick workout below."
                            else "Tap here, open a program, and choose Make active program from its pencil menu.",
                        ),
                        onClick = { navigateTo(screenFactory = { ProgramsScreen(it) }) },
                    )
                }
            }

            if (sessionWorkout == null) {
                ListRow(
                    title = "Quick workout",
                    detail = "Log a session without a program",
                    onClick = {
                        val (programId, workoutId) = repo.startQuickWorkout()
                        openWorkout(programId, workoutId)
                    },
                )
            }

            SectionLabel("Your training")
            val weekStart = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).toString()
            val thisWeek = data.log.count { it.date >= weekStart && it.date <= today.toString() }
            ListRow(
                title = "Workout log",
                detail = data.log.firstOrNull()?.let { "Last: ${it.workoutName}, ${prettyDate(it.date)}" }
                    ?: "No completed workouts yet",
                trailing = if (data.log.isEmpty()) null else "$thisWeek this wk",
                onClick = { navigateTo(screenFactory = { LogScreen(it) }) },
            )
            val monday = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            val volume = data.weeklyVolume(monday)
            ListRow(
                title = "Weekly volume",
                detail = volume.sets.maxByOrNull { it.value }
                    ?.let { (m, n) -> "Most: ${m.label}, ${n.setsLabel()} sets this week" }
                    ?: "Sets per muscle, on a body map",
                onClick = { navigateTo(screenFactory = { VolumeScreen(it) }) },
            )
            ListRow(
                title = "Programs",
                detail = active?.let { a ->
                    listOfNotNull("Active: ${a.name}", a.weekLabel(today)?.takeIf { a.startedOn != null }).joinToString(" · ")
                } ?: "None active",
                trailing = data.visiblePrograms.size.toString(),
                onClick = { navigateTo(screenFactory = { ProgramsScreen(it) }) },
            )
        }
    }

    private fun openWorkout(programId: Long, workoutId: Long) {
        navigateTo(screenFactory = { WorkoutScreen(it, programId, workoutId) })
    }

    private fun start(programId: Long, workoutId: Long) {
        repo.startSession(programId, workoutId)
        openWorkout(programId, workoutId)
    }

    /** another workout today; when it replaces today's scheduled one, that one stays next up */
    private fun pickOtherWorkout(program: Program, replacing: Workout?) {
        val choices = program.workouts.filter { it.id != replacing?.id }
        val labels = choices.map { w ->
            if (w.days.isEmpty()) w.name else "${w.name} (${w.daysLabel()})"
        }
        chooseOption(if (replacing != null) "Do which workout today?" else "Start which workout?", labels) { i ->
            val w = choices[i]
            repo.swapToday(program.id, w.id, replacesScheduled = replacing != null)
            openWorkout(program.id, w.id)
        }
    }

    private fun skip(program: Program, workout: Workout) {
        confirm(
            "Skip ${workout.name} today?\n\nIt moves to your next training day, and the rest of the " +
                "schedule slides forward one day. Nothing is dropped.",
            "SKIP",
        ) { repo.skipToday(program.id) }
    }
}

/** the first few exercises of a workout, one per line, for the home card */
@androidx.compose.runtime.Composable
private fun ExercisePreview(workout: Workout) {
    if (workout.exercises.isEmpty()) return
    androidx.compose.foundation.layout.Column(
        modifier = androidx.compose.ui.Modifier.padding(top = 0.5f.gridUnitsAsDp()),
    ) {
        Rule()
        workout.exercises.take(4).forEach { ex ->
            com.thelightphone.sdk.ui.LightText(
                text = "${if (ex.sets.isNotEmpty() && ex.doneCount() == ex.sets.size) "✓" else "·"}  " +
                    "${ex.name}  ${ex.sets.size}×${ex.sets.firstOrNull()?.reps ?: "–"}",
                variant = com.thelightphone.sdk.ui.LightTextVariant.Detail,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = androidx.compose.ui.Modifier.padding(top = 0.2f.gridUnitsAsDp()),
            )
        }
        if (workout.exercises.size > 4) {
            com.thelightphone.sdk.ui.LightText(
                text = "+ ${workout.exercises.size - 4} more",
                variant = com.thelightphone.sdk.ui.LightTextVariant.Detail,
                lighten = true,
            )
        }
    }
}

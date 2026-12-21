package com.johnnyelectronicgear.workoutlog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons

class WorkoutScreen(
    sealedActivity: SealedLightActivity,
    private val programId: Long,
    private val workoutId: Long,
) : AppScreen<Unit>(sealedActivity) {

    private var pendingMessage by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val program = data.programs.find { it.id == programId }
        val workout = program?.workouts?.find { it.id == workoutId }
        if (program == null || workout == null) {
            AppPage(title = "Workout", onBack = { goBack() }) { EmptyNote("This workout was deleted.") }
            return
        }

        val inSession = data.session?.let { it.programId == programId && it.workoutId == workoutId } == true

        AppPage(
            title = workout.name,
            onBack = { goBack() },
            breadcrumb = if (program.quick) "Quick workout" else program.name,
            rightButton = LightBarButton.LightIcon(
                icon = LightIcons.PENCIL,
                onClick = { showOptions(program, workout, inSession) },
            ),
            bottomItems = listOf(
                // an icon, because "ADD EXERCISE" didn't fit next to START (0.6.1)
                LightBarButton.LightIcon(icon = LightIcons.ADD, onClick = {
                    askText("Exercise name", "") { name ->
                        if (name.isNotEmpty()) {
                            val id = repo.addExercise(programId, workoutId, name)
                            navigateTo(screenFactory = { ExerciseScreen(it, programId, workoutId, id) })
                        }
                    }
                }),
                if (inSession) {
                    LightBarButton.Text(text = "FINISH", enabled = workout.exercises.isNotEmpty(), onClick = {
                        navigateTo(
                            screenFactory = { FinishScreen(it, programId, workoutId) },
                            resultCallback = { saved ->
                                if (saved && program.quick) goBack()
                                else if (saved) pendingMessage = "Saved to your workout log."
                            },
                        )
                    })
                } else {
                    LightBarButton.Text(text = "START", onClick = { start() })
                },
            ),
            message = pendingMessage,
            onDismissMessage = { pendingMessage = null },
        ) {
            if (workout.deloadBackup != null) {
                EmptyNote("Deload week: today's weights are 35% lighter, reps at the bottom of the range, half the sets.")
            }
            if (inSession) {
                SectionLabel("In progress")
                SetProgress(workout.doneCount(), workout.setCount())
            } else if (workout.days.isNotEmpty()) {
                EmptyNote("Scheduled ${workout.daysLabel()}. Tap START when you begin.")
            } else {
                EmptyNote("Tap START when you begin.")
            }
            SectionLabel("Exercises")
            if (workout.exercises.isEmpty()) {
                EmptyNote("No exercises yet. Tap + to add one.")
            }
            workout.exercises.forEach { ex ->
                ListRow(
                    title = listOfNotNull(ex.superset.ifBlank { null }, ex.name.ifBlank { "Unnamed exercise" }).joinToString(" · "),
                    detail = exerciseSummary(ex),
                    trailing = if (ex.sets.isEmpty()) null else "${ex.doneCount()}/${ex.sets.size}",
                    onClick = { navigateTo(screenFactory = { ExerciseScreen(it, programId, workoutId, ex.id) }) },
                )
            }
        }
    }

    private fun start() {
        val current = repo.data.value.session
        if (current == null) {
            repo.startSession(programId, workoutId)
            return
        }
        val currentName = repo.data.value.programs.find { it.id == current.programId }
            ?.workouts?.find { it.id == current.workoutId }?.name ?: "another workout"
        confirm(
            "\"$currentName\" is still in progress.\n\nStop it without logging and start this one?",
            "START",
        ) {
            repo.cancelSession()
            repo.startSession(programId, workoutId)
        }
    }

    private fun showOptions(program: Program, workout: Workout, inSession: Boolean) {
        val options = listOfNotNull(
            "Stop without logging".takeIf { inSession },
            "Set days".takeUnless { program.quick },
            "Rename workout",
            "Delete workout".takeUnless { program.quick },
        )
        chooseOption(workout.name, options) { choice ->
            when (options[choice]) {
                "Stop without logging" -> confirm(
                    "Stop \"${workout.name}\" without saving it to the log?\n\nIts done marks are cleared.",
                    "STOP",
                ) {
                    repo.cancelSession()
                    if (program.quick) goBack()
                }
                "Set days" -> navigateTo(screenFactory = { DaysScreen(it, programId, workoutId) })
                "Rename workout" -> askText("Workout name", workout.name) { name ->
                    if (name.isNotEmpty()) repo.renameWorkout(programId, workoutId, name)
                }
                "Delete workout" -> confirm("Delete \"${workout.name}\"?\n\nYour workout log is kept.", "DELETE") {
                    repo.deleteWorkout(programId, workoutId)
                    goBack()
                }
            }
        }
    }
}

/** e.g. "4 sets · 2 done · 185 × 7 (6-8) RPE 8" */
fun exerciseSummary(ex: Exercise): String {
    val parts = mutableListOf(plural(ex.sets.size, "set"))
    ex.sets.firstOrNull()?.let { parts += it.describe(ex.intensityType) }
    return parts.joinToString(" · ")
}

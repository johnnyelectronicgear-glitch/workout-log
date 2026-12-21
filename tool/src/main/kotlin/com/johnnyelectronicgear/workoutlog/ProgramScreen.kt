package com.johnnyelectronicgear.workoutlog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons

class ProgramScreen(
    sealedActivity: SealedLightActivity,
    private val programId: Long,
) : AppScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val program = data.programs.find { it.id == programId }
        if (program == null) {
            // deleted
            AppPage(title = "Program", onBack = { goBack() }) { EmptyNote("This program was deleted.") }
            return
        }

        AppPage(
            title = program.name,
            onBack = { goBack() },
            rightButton = LightBarButton.LightIcon(
                icon = LightIcons.PENCIL,
                onClick = { showOptions(program) },
            ),
            bottomItems = listOf(
                LightBarButton.Text(text = "NEW WORKOUT", onClick = {
                    askText("Workout name", "") { name ->
                        if (name.isNotEmpty()) repo.addWorkout(programId, name)
                    }
                }),
            ),
        ) {
            val nextId = if (program.id == data.activeProgramId) data.nextUp(program, java.time.LocalDate.now())?.workout?.id else null
            if (program.id == data.activeProgramId) EmptyNote("This is your active program. The home screen follows it.")
            if (program.id != data.activeProgramId) {
                ListRow(
                    title = "Make active program",
                    detail = "The home screen will suggest workouts from this program",
                    onClick = { repo.setActiveProgram(programId) },
                )
            }
            ListRow(
                title = "Length",
                detail = program.weekLabel(java.time.LocalDate.now())
                    ?: "No set length. Tap to run it for a number of weeks.",
                trailing = program.weeks?.let { plural(it, "wk") },
                onClick = { askWeeks(program) },
            )
            SectionLabel("Workouts")
            if (program.workouts.isEmpty()) {
                EmptyNote("No workouts yet. Tap NEW WORKOUT to add one.")
            }
            program.workouts.forEach { w ->
                ListRow(
                    title = w.name,
                    detail = listOfNotNull(
                        w.daysLabel().ifEmpty { null },
                        plural(w.exercises.size, "exercise"),
                        plural(w.setCount(), "set"),
                    ).joinToString(" · "),
                    trailing = if (w.id == nextId) "NEXT" else null,
                    onClick = { navigateTo(screenFactory = { WorkoutScreen(it, programId, w.id) }) },
                )
            }
        }
    }

    private fun showOptions(program: Program) {
        val isActive = repo.data.value.activeProgramId == program.id
        val list = repo.data.value.visiblePrograms
        val index = list.indexOfFirst { it.id == program.id }
        val deloading = program.activeDeload(java.time.LocalDate.now()) != null
        val options = listOfNotNull(
            "Make active program".takeUnless { isActive },
            if (deloading) "End deload week early" else "Start deload week",
            "Set length (weeks)",
            "Restart from week 1".takeIf { program.startedOn != null },
            "Move up in list".takeIf { index > 0 },
            "Move down in list".takeIf { index in 0 until list.lastIndex },
            "Rename program",
            "Delete program",
        )
        chooseOption(program.name, options) { choice ->
            when (options[choice]) {
                "Make active program" -> repo.setActiveProgram(programId)
                "Set length (weeks)" -> askWeeks(program)
                "Start deload week" -> confirm(
                    "Start a deload week for \"${program.name}\" today?\n\nFor 7 days, each workout you " +
                        "start is 35% lighter, at the bottom of its rep range, with half the sets " +
                        "(rounded up). The week count pauses, so the program ends a week later. " +
                        "Deload workouts don't count for PRs or progression.",
                    "DELOAD",
                ) { repo.startDeload(programId) }
                "End deload week early" -> repo.endDeload(programId)
                "Restart from week 1" -> confirm(
                    "Restart \"${program.name}\" from week 1?\n\nThe week count starts again with " +
                        "your next workout. Your log is kept.",
                    "RESTART",
                ) { repo.restartProgram(programId) }
                "Move up in list" -> repo.moveProgram(programId, -1)
                "Move down in list" -> repo.moveProgram(programId, +1)
                "Rename program" -> askText("Program name", program.name) { name ->
                    if (name.isNotEmpty()) repo.renameProgram(programId, name)
                }
                "Delete program" -> confirm(
                    "Delete \"${program.name}\" and its ${plural(program.workouts.size, "workout")}?\n\n" +
                        "Your workout log is kept.",
                    "DELETE",
                ) {
                    repo.deleteProgram(programId)
                    goBack()
                }
            }
        }
    }

    private fun askWeeks(program: Program) {
        askText("Weeks (blank = no limit)", program.weeks?.toString().orEmpty(), autoCapitalize = false) { text ->
            val weeks = text.toIntOrNull()?.takeIf { it in 1..104 }
            if (text.isEmpty() || weeks != null) repo.setProgramWeeks(programId, weeks)
        }
    }
}

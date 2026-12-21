package com.johnnyelectronicgear.workoutlog

import android.Manifest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.rememberPermissionRequestLauncher
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import kotlin.math.roundToInt

/**
 * One exercise and its sets. Tap a number to edit just that field; tap the mark on the right
 * to cycle it: · (not done) → ✓ (done) → ✕ (failed). NEXT moves to the workout's next exercise
 * in place, so BACK still returns to the workout. Shows today's note and what was logged for
 * this exercise last time.
 *
 * 0.6.0: marking a set done starts the rest timer (bar at the top), warm-up sets show above the
 * working sets, sets that beat a record show "PR", and HISTORY opens the exercise's history.
 */
private var askedForNotifications = false

class ExerciseScreen(
    sealedActivity: SealedLightActivity,
    private val programId: Long,
    private val workoutId: Long,
    firstExerciseId: Long,
) : AppScreen<Unit>(sealedActivity) {

    /** which exercise is showing; NEXT changes it without stacking another screen */
    private var exerciseId by mutableStateOf(firstExerciseId)

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val program = data.programs.find { it.id == programId }
        val workout = program?.workouts?.find { it.id == workoutId }
        val ex = workout?.exercises?.find { it.id == exerciseId }
        if (workout == null || ex == null) {
            AppPage(title = "Exercise", onBack = { goBack() }) { EmptyNote("This exercise was deleted.") }
            return
        }
        val position = workout.exercises.indexOfFirst { it.id == exerciseId }
        val settings = data.settings
        val notifications = lightContext.notifications

        // the buzz needs permission to post its alert; ask once per launch
        val notificationsLauncher = rememberPermissionRequestLauncher(Manifest.permission.POST_NOTIFICATIONS)
        LaunchedEffect(notificationsLauncher, settings.restTimer, settings.restBuzz) {
            if (notificationsLauncher == null || askedForNotifications) return@LaunchedEffect
            if (!settings.restTimer || !settings.restBuzz) return@LaunchedEffect
            if (notifications.canPostNotifications()) return@LaunchedEffect
            askedForNotifications = true
            notificationsLauncher.launch()
        }

        AppPage(
            title = ex.name.ifBlank { "Exercise" },
            onBack = { goBack() },
            breadcrumb = listOfNotNull(
                program?.name?.takeUnless { program.quick },
                workout.name,
                ex.superset.ifBlank { null }?.let { "Superset $it" },
            ).joinToString(" › "),
            rightButton = LightBarButton.LightIcon(
                icon = LightIcons.PENCIL,
                onClick = { showOptions(ex, position, workout.exercises.size) },
            ),
            // ‹ previous · ADD SET · next › (0.6.1); NEXT follows supersets
            bottomItems = run {
                val prev = workout.previousBefore(ex)
                val next = workout.nextAfter(ex)
                listOf(
                    LightBarButton.LightIcon(
                        icon = LightIcons.BACK,
                        enabled = prev != null,
                        onClick = { prev?.let { exerciseId = it.id } },
                    ),
                    LightBarButton.Text(text = "ADD SET", onClick = {
                        repo.addSet(programId, workoutId, exerciseId)
                    }),
                    LightBarButton.LightIcon(
                        icon = LightIcons.ARROW_RIGHT,
                        enabled = next != null,
                        onClick = { next?.let { exerciseId = it.id } },
                    ),
                )
            },
        ) {
            RestTimerBar(notifications)
            SetProgress(ex.doneCount(), ex.sets.size)
            LightText(
                text = listOfNotNull(
                    ex.intensityType.name,
                    "straight sets ${if (ex.straightSets) "on" else "off"}",
                    "rest ${formatSeconds(ex.restSecondsOrDefault())}".takeIf { settings.restTimer },
                    "lbs",
                ).joinToString(" · "),
                variant = LightTextVariant.Detail,
                lighten = true,
            )

            val deloadToday = workout.deloadBackup != null
            if (deloadToday) {
                EmptyNote("Deload week: 35% lighter, bottom of the rep range, half the sets.")
            } else {
                data.suggestionFor(ex)?.let { s ->
                    ListRow(
                        title = s.label,
                        detail = "${s.reason}. Tap to fill in the sets not done yet.",
                        onClick = { repo.applySuggestion(programId, workoutId, exerciseId, s) },
                    )
                }
            }
            val group = workout.supersetOf(ex)
            if (group.size > 1) {
                EmptyNote(
                    "Superset: " + group.joinToString(" → ") { "${it.superset} ${it.name}" } +
                        ". Rest comes after ${group.last().superset}.",
                )
            }

            if (settings.warmups && ex.warmupsOn()) {
                val warmups = warmupSets(ex.workingWeight())
                SectionLabel("Warm-up")
                if (warmups.isEmpty()) {
                    EmptyNote("Warm-ups show here once set 1 has a weight of 20 lbs or more.")
                }
                warmups.forEachIndexed { i, w ->
                    ListRow(
                        title = "${w.weight.trimmed()} × ${w.reps}",
                        trailing = if (i in ex.warmupsDone) "✓" else "·",
                        onClick = { repo.toggleWarmup(programId, workoutId, exerciseId, i) },
                    )
                }
                SectionLabel("Working sets")
            }

            if (ex.sets.isEmpty()) {
                EmptyNote("No sets. Tap ADD SET.")
            } else {
                val prs = prsInSession(data.records(ex.name), ex)
                SetTable(
                    sets = ex.sets,
                    type = ex.intensityType,
                    onEditField = { i, field -> editField(ex, i, field) },
                    onOpenSet = { i -> navigateTo(screenFactory = { SetScreen(it, programId, workoutId, exerciseId, i) }) },
                    onToggleStatus = { i ->
                        val status = repo.cycleSetStatus(programId, workoutId, exerciseId, i)
                        // in a superset, rest only after its last exercise
                        if (status == SetStatus.DONE && workout.restsAfter(ex)) startRestAfterSet(ex)
                    },
                    prSets = prs.map { it.setIndex }.toSet(),
                )
                prs.forEach { pr ->
                    EmptyNote("PR on set ${pr.setIndex + 1}: ${pr.kinds.joinToString(", ") { it.label }}")
                }
                EmptyNote("Tap a number to change just that number. Tap the box to mark the set done, failed, or clear. Tap the set # to delete it.")
            }
            if (ex.straightSets && ex.sets.size > 1) {
                EmptyNote("Straight sets: weight or reps entered on set 1 copy down to the sets not done yet. Other sets can be changed on their own.")
            }

            SectionLabel("Today's note")
            ListRow(
                title = ex.note.ifBlank { "Add a note" },
                detail = if (ex.note.isBlank()) "Saved with today's workout only" else null,
                onClick = {
                    askText("Note for ${ex.name.ifBlank { "this exercise" }}", ex.note) { text ->
                        repo.setExerciseNote(programId, workoutId, exerciseId, text)
                    }
                },
            )

            ListRow(
                title = "History & records",
                detail = data.records(ex.name).bestE1rm?.let { "Best estimated 1RM ${it.value.roundToInt()}" }
                    ?: "Past sessions and personal records",
                onClick = { navigateTo(screenFactory = { ExerciseHistoryScreen(it, ex.name) }) },
            )

            val last = data.lastTime(ex.name, program)
            if (last != null) {
                val (entry, lastEx) = last
                SectionLabel("Last time · ${prettyDate(entry.date)}")
                LightText(
                    text = listOf(entry.workoutName, entry.programName).distinct().joinToString(" · "),
                    variant = LightTextVariant.Detail,
                    lighten = true,
                )
                SetTable(
                    sets = lastEx.sets,
                    type = lastEx.intensityType,
                    onEditField = null,
                    onOpenSet = null,
                    onToggleStatus = null,
                )
                if (lastEx.note.isNotBlank()) EmptyNote("Note: ${lastEx.note}")
            }
        }
    }

    /** opens the keyboard for one number of one set; straight sets edit set 1 (all sets follow) */
    private fun editField(ex: Exercise, index: Int, field: SetField) {
        val target = index
        val set = ex.sets.getOrNull(target) ?: return
        val name = if (field == SetField.INTENSITY) ex.intensityType.name else field.label
        val unit = if (field == SetField.WEIGHT) " (lbs)" else ""
        val copiesDown = ex.straightSets && index == 0 && ex.sets.size > 1 &&
            (field == SetField.WEIGHT || field == SetField.REPS)
        val title = "Set ${index + 1} · $name$unit" + if (copiesDown) " (copies down)" else ""
        val current = when (field) {
            SetField.WEIGHT -> set.weight?.trimmed()
            SetField.REPS -> set.reps?.toString()
            SetField.RANGE -> set.repRange
            SetField.INTENSITY -> set.intensity?.trimmed()
        }.orEmpty()
        askText(title, current, autoCapitalize = false) { text ->
            repo.updateSet(programId, workoutId, exerciseId, target) { s ->
                when (field) {
                    SetField.WEIGHT -> s.copy(weight = text.toNumberOrNull())
                    SetField.REPS -> s.copy(reps = text.toNumberOrNull()?.toInt())
                    SetField.RANGE -> s.copy(repRange = text)
                    SetField.INTENSITY -> s.copy(intensity = text.toNumberOrNull())
                }
            }
        }
    }

    private fun showOptions(ex: Exercise, position: Int, count: Int) {
        val restOption = "Rest time (${formatSeconds(ex.restSecondsOrDefault())})"
        val warmupOption = "Turn warm-ups ${if (ex.warmupsOn()) "off" else "on"}"
        val data = repo.data.value
        val info = data.infoFor(ex.name)
        val supersetOption = "Superset (${ex.superset.ifBlank { "none" }})"
        val musclesOption = "Muscles (${info?.primary?.label ?: "not set"})"
        val undoSwap = ex.swappedFrom?.let { "Back to ${it}" }
        val options = mutableListOf(
            "Swap exercise",
            "Rename exercise",
            "Turn straight sets ${if (ex.straightSets) "off" else "on"}",
            restOption,
            warmupOption,
            supersetOption,
            musclesOption,
        )
        if (undoSwap != null) options.add(1, undoSwap)
        val moveUp = position > 0
        val moveDown = position < count - 1
        if (moveUp) options += "Move up"
        if (moveDown) options += "Move down"
        options += "Clear exercise"
        options += "Delete exercise"

        chooseOption(ex.name.ifBlank { "Exercise" }, options) { choice ->
            when (options[choice]) {
                "Rename exercise" -> askText("Exercise name", ex.name) { name ->
                    if (name.isNotEmpty()) {
                        repo.updateExercise(programId, workoutId, exerciseId) { it.copy(name = name) }
                    }
                }
                restOption -> askText(
                    "Rest after each set (m:ss, blank = default)",
                    ex.restSeconds?.let { formatSeconds(it) }.orEmpty(),
                    autoCapitalize = false,
                ) { text ->
                    if (text.isBlank()) repo.setRestSeconds(programId, workoutId, exerciseId, null)
                    else parseRestTime(text)?.let { repo.setRestSeconds(programId, workoutId, exerciseId, it) }
                }
                warmupOption -> repo.setWarmups(programId, workoutId, exerciseId, !ex.warmupsOn())
                "Swap exercise" -> swap(ex)
                undoSwap -> repo.swapExercise(programId, workoutId, exerciseId, ex.swappedFrom!!, permanent = true)
                supersetOption -> askText(
                    "Superset label, like A1 or A2 (blank = none)",
                    ex.superset,
                    autoCapitalize = true,
                ) { text -> repo.setSuperset(programId, workoutId, exerciseId, text) }
                musclesOption -> if (info != null && data.customExercises.none { sameExercise(it.name, ex.name) }) {
                    chooseOption(
                        ex.name,
                        listOf(
                            "Main: ${info.primary.label}",
                            "Helpers: ${info.helpers.joinToString { it.label }.ifEmpty { "none" }}",
                            "${info.equipment.label} · ${info.movement.label}",
                            "Change main muscle",
                        ),
                    ) { c -> if (c == 3) tagMuscle(ex.name) }
                } else {
                    tagMuscle(ex.name)
                }
                "Move up" -> repo.moveExercise(programId, workoutId, exerciseId, -1)
                "Move down" -> repo.moveExercise(programId, workoutId, exerciseId, +1)
                "Clear exercise" -> confirm(
                    "Clear \"${ex.name}\"?\n\nBlanks the weight, reps, ${ex.intensityType.name} and done " +
                        "marks of all ${plural(ex.sets.size, "set")}, and today's note. The sets and rep ranges stay.",
                    "CLEAR",
                ) { repo.clearExercise(programId, workoutId, exerciseId) }
                "Delete exercise" -> confirm("Delete \"${ex.name}\" and its sets?", "DELETE") {
                    repo.deleteExercise(programId, workoutId, exerciseId)
                    goBack()
                }
                else -> if (options[choice].startsWith("Turn straight sets")) {
                    repo.updateExercise(programId, workoutId, exerciseId) {
                        it.copy(straightSets = !it.straightSets).copiedDownFromFirstSet()
                    }
                }
            }
        }
    }

    /** asks which similar exercise to swap to, then whether it's for today or for good */
    private fun swap(ex: Exercise) {
        val data = repo.data.value
        val similar = data.similarExercises(ex.name)
        if (similar.isEmpty()) {
            confirm(
                "\"${ex.name}\" isn't in the built-in exercise list yet, so there's nothing to compare " +
                    "it with.\n\nSet its main muscle first, then swap.",
                "SET MUSCLE",
            ) { tagMuscle(ex.name) }
            return
        }
        val labels = similar.map { "${it.name} (${it.equipment.label.lowercase()})" } + "Type a name"
        chooseOption("Swap ${ex.name} for", labels) { i ->
            if (i == similar.size) {
                askText("Exercise name", "") { name -> if (name.isNotEmpty()) swapScope(name) }
            } else {
                swapScope(similar[i].name)
            }
        }
    }

    private fun swapScope(newName: String) {
        val options = listOf("Today only", "Keep in program")
        chooseOption("Swap to $newName", options) { i ->
            repo.swapExercise(programId, workoutId, exerciseId, newName, permanent = i == 1)
        }
    }

    /** picks the main muscle for an exercise that isn't in the built-in list */
    private fun tagMuscle(name: String) {
        val muscles = ExerciseLibrary.muscles
        chooseOption("Main muscle for $name", muscles.map { it.label }) { i ->
            repo.tagExercise(name, muscles[i])
        }
    }
}

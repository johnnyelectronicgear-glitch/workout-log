package com.johnnyelectronicgear.workoutlog

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.gridUnitsAsDp

/** Edit one set's weight, reps, rep range and RIR, and its done mark. */
class SetScreen(
    sealedActivity: SealedLightActivity,
    private val programId: Long,
    private val workoutId: Long,
    private val exerciseId: Long,
    private val index: Int,
) : AppScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val ex = data.programs.find { it.id == programId }?.workouts?.find { it.id == workoutId }
            ?.exercises?.find { it.id == exerciseId }
        val set = ex?.sets?.getOrNull(index)
        if (ex == null || set == null) {
            AppPage(title = "Set", onBack = { goBack() }) { EmptyNote("This set was deleted.") }
            return
        }
        val locked = false
        val type = ex.intensityType.name

        AppPage(
            title = "Set ${index + 1} of ${ex.sets.size}",
            onBack = { goBack() },
            breadcrumb = ex.name.ifBlank { "Exercise" },
            bottomItems = listOf(
                LightBarButton.Text(text = "DELETE SET", onClick = {
                    repo.deleteSet(programId, workoutId, exerciseId, index)
                    goBack()
                }),
            ),
        ) {
            SectionLabel("Numbers")
            if (ex.straightSets && index == 0 && ex.sets.size > 1) EmptyNote("Straight sets: weight and reps you enter here copy down to the sets not done yet.")

            Field("Weight", set.weight?.trimmed().orEmpty(), "lbs", locked) { text ->
                update { it.copy(weight = text.toNumberOrNull()) }
            }
            Field("Reps", set.reps?.toString().orEmpty(), "reps done", locked) { text ->
                update { it.copy(reps = text.toNumberOrNull()?.toInt()) }
            }
            Field("Rep range", set.repRange, "e.g. 6-8", locked) { text ->
                update { it.copy(repRange = text) }
            }
            Field(type, set.intensity?.trimmed().orEmpty(), if (type == "RPE") "1-10" else "reps left", locked) { text ->
                update { it.copy(intensity = text.toNumberOrNull()) }
            }

            SectionLabel("Done?")
            ListRow(
                title = when (set.status) {
                    SetStatus.NONE -> "·  Not done"
                    SetStatus.DONE -> "✓  Done"
                    SetStatus.FAILED -> "✕  Failed"
                },
                detail = "Tap to change",
                onClick = {
                    if (repo.cycleSetStatus(programId, workoutId, exerciseId, index) == SetStatus.DONE) startRestAfterSet(ex)
                },
            )
        }
    }

    @Composable
    private fun Field(label: String, value: String, placeholder: String, locked: Boolean, onSave: (String) -> Unit) {
        LightTextField(
            label = "$label:",
            value = value,
            placeholder = placeholder,
            onClick = {
                if (!locked) askText(label, value, autoCapitalize = false, onDone = onSave)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 1f.gridUnitsAsDp(), bottom = 0.5f.gridUnitsAsDp()),
        )
    }

    private fun update(transform: (WorkoutSet) -> WorkoutSet) =
        repo.updateSet(programId, workoutId, exerciseId, index, transform)
}

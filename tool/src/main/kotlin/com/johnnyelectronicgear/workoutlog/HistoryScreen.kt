package com.johnnyelectronicgear.workoutlog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import kotlin.math.roundToInt

/**
 * Everything logged for one exercise, across all programs (0.6.0). The bottom bar switches
 * between three views: every session, the personal records, and the estimated 1RM per session.
 */
class ExerciseHistoryScreen(
    sealedActivity: SealedLightActivity,
    private val exerciseName: String,
) : AppScreen<Unit>(sealedActivity) {

    private enum class View { SESSIONS, RECORDS, E1RM }

    private var view by mutableStateOf(View.SESSIONS)

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val sessions = data.history(exerciseName)

        AppPage(
            title = exerciseName.ifBlank { "Exercise" },
            onBack = { goBack() },
            breadcrumb = "History · ${plural(sessions.size, "session")}",
            bottomItems = listOf(
                // short labels: three text buttons only fit about four letters each (0.6.1)
                LightBarButton.Text(text = "LOG", enabled = view != View.SESSIONS, onClick = { view = View.SESSIONS }),
                LightBarButton.Text(text = "PRS", enabled = view != View.RECORDS, onClick = { view = View.RECORDS }),
                LightBarButton.Text(text = "1RM", enabled = view != View.E1RM, onClick = { view = View.E1RM }),
            ),
        ) {
            if (sessions.isEmpty()) {
                EmptyNote("Nothing logged for this exercise yet. Finish a workout with it and it shows up here.")
                return@AppPage
            }
            when (view) {
                View.SESSIONS -> Sessions(sessions)
                View.RECORDS -> Records(data.records(exerciseName))
                View.E1RM -> E1rmTrend(sessions)
            }
        }
    }

    @Composable
    private fun Sessions(sessions: List<ExerciseSession>) {
        sessions.forEach { s ->
            SectionLabel(prettyDate(s.entry.date) + if (s.entry.deload) " · deload" else "")
            LightText(
                text = listOf(s.entry.workoutName, s.entry.programName).distinct().joinToString(" · "),
                variant = LightTextVariant.Detail,
                lighten = true,
            )
            SetTable(
                sets = s.exercise.sets,
                type = s.exercise.intensityType,
                onEditField = null,
                onOpenSet = null,
                onToggleStatus = null,
            )
            if (s.exercise.note.isNotBlank()) EmptyNote("Note: ${s.exercise.note}")
        }
    }

    @Composable
    private fun Records(records: ExerciseRecords) {
        SectionLabel("Personal records")
        if (records.isEmpty) {
            EmptyNote("No sets marked done with a weight and reps yet.")
            return
        }
        records.heaviest?.let {
            ListRow(title = "Heaviest weight: ${it.value.trimmed()} lbs", detail = prettyDate(it.date))
        }
        records.bestE1rm?.let {
            ListRow(title = "Best estimated 1RM: ${it.value.roundToInt()} lbs", detail = prettyDate(it.date))
        }
        SectionLabel("Most reps at each weight")
        records.repsAtWeight.entries.sortedByDescending { it.key }.forEach { (weight, rec) ->
            ListRow(
                title = "${weight.trimmed()} lbs × ${rec.value}",
                detail = prettyDate(rec.date),
            )
        }
        EmptyNote(
            "Only sets marked done count. Estimated 1RM = weight × (1 + (reps + RIR) / 30), " +
                "left out past $E1RM_MAX_REPS reps to failure.",
        )
    }

    @Composable
    private fun E1rmTrend(sessions: List<ExerciseSession>) {
        val points = sessions.mapNotNull { s -> s.bestE1rm?.let { s.entry.date to it } }
        SectionLabel("Estimated 1RM, newest first")
        if (points.isEmpty()) {
            EmptyNote("No sets yet that give an estimate: they need a weight, reps, and $E1RM_MAX_REPS or fewer reps to failure.")
            return
        }
        val max = points.maxOf { it.second }
        val min = points.minOf { it.second }
        // bars start a little below the lowest value so changes are visible
        val floor = (min * 0.9).coerceAtMost(max - 1.0)
        points.forEach { (date, value) ->
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 0.4f.gridUnitsAsDp())) {
                LightText(
                    text = "${value.roundToInt()} lbs · ${prettyDate(date)}",
                    variant = LightTextVariant.Detail,
                )
                val fraction = ((value - floor) / (max - floor)).toFloat().coerceIn(0.05f, 1f)
                Box(
                    modifier = Modifier
                        .padding(top = 0.2f.gridUnitsAsDp())
                        .fillMaxWidth(fraction)
                        .height(6.dp)
                        .background(LightThemeTokens.colors.content),
                )
            }
        }
        val first = points.last().second
        val latest = points.first().second
        val change = (latest - first).roundToInt()
        EmptyNote(
            "Since ${prettyDate(points.last().first)}: " +
                (if (change >= 0) "+$change" else "$change") + " lbs",
        )
    }
}

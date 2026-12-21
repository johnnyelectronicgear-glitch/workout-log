package com.johnnyelectronicgear.workoutlog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Weekly volume (0.6.2): sets per muscle for one Monday-to-Sunday week, on front and back body
 * outlines. Tap a muscle in the list to fill it in on the outlines. Muscles you trained that
 * week are shaded; the selected one is solid.
 */
class VolumeScreen(sealedActivity: SealedLightActivity) : AppScreen<Unit>(sealedActivity) {

    private var monday by mutableStateOf(LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)))
    private var selected by mutableStateOf<Muscle?>(null)

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val volume = data.weeklyVolume(monday)
        val thisWeek = LocalDate.now().with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        val shown = selected ?: volume.sets.maxByOrNull { it.value }?.key

        AppPage(
            title = "Weekly volume",
            onBack = { goBack() },
            breadcrumb = if (monday == thisWeek) "This week" else "Week of ${monday.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))}",
            bottomItems = listOf(
                LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { monday = monday.minusWeeks(1) }),
                LightBarButton.Text(text = "TODAY", enabled = monday != thisWeek, onClick = { monday = thisWeek }),
                LightBarButton.LightIcon(
                    icon = LightIcons.ARROW_RIGHT,
                    enabled = monday.isBefore(thisWeek),
                    onClick = { monday = monday.plusWeeks(1) },
                ),
            ),
        ) {
            BodyMap(trained = volume.sets.filterValues { it > 0 }.keys, selected = shown)
            LightText(
                text = shown?.let { "${it.label}: ${(volume.sets[it] ?: 0.0).setsLabel()} sets" } ?: "No sets logged this week",
                variant = LightTextVariant.Copy,
                align = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 0.4f.gridUnitsAsDp()),
            )

            SectionLabel("Sets per muscle")
            Muscle.entries.forEach { m ->
                val n = volume.sets[m] ?: 0.0
                ListRow(
                    title = (if (m == shown) "● " else "") + m.label,
                    trailing = n.setsLabel(),
                    onClick = { selected = m },
                )
            }
            EmptyNote("Each set marked done counts 1 for the exercise's main muscle and 0.5 for each helper muscle.")
            if (volume.untagged.isNotEmpty()) {
                EmptyNote(
                    "Not counted (not in the exercise list): " +
                        volume.untagged.keys.joinToString(", ") +
                        ". Set their main muscle from the exercise's pencil menu → Muscles.",
                )
            }
        }
    }
}

/** an oval or rounded box on a 100 × 180 grid, for one part of a muscle */
private data class Part(val muscle: Muscle?, val x: Float, val y: Float, val w: Float, val h: Float, val oval: Boolean = true)

private fun mirrored(m: Muscle, x: Float, y: Float, w: Float, h: Float, oval: Boolean = true) =
    listOf(Part(m, x, y, w, h, oval), Part(m, 100f - x - w, y, w, h, oval))

private val FRONT: List<Part> =
    listOf(Part(Muscle.TRAPS, 40f, 23f, 20f, 6f)) +
        mirrored(Muscle.SIDE_DELTS, 19f, 31f, 7f, 11f) +
        mirrored(Muscle.FRONT_DELTS, 25f, 29f, 11f, 12f) +
        mirrored(Muscle.CHEST, 36f, 31f, 14f, 15f, oval = false) +
        mirrored(Muscle.BICEPS, 21f, 44f, 10f, 18f) +
        mirrored(Muscle.FOREARMS, 18f, 64f, 10f, 22f) +
        listOf(Part(Muscle.ABS, 43f, 48f, 14f, 30f, oval = false)) +
        mirrored(Muscle.OBLIQUES, 36f, 50f, 7f, 25f) +
        mirrored(Muscle.QUADS, 33f, 86f, 14f, 40f) +
        mirrored(Muscle.ADDUCTORS, 45.5f, 88f, 4.5f, 24f) +
        mirrored(Muscle.CALVES, 35f, 132f, 10f, 34f)

private val BACK: List<Part> =
    listOf(Part(Muscle.TRAPS, 39f, 21f, 22f, 16f)) +
        mirrored(Muscle.SIDE_DELTS, 19f, 31f, 7f, 11f) +
        mirrored(Muscle.REAR_DELTS, 25f, 29f, 11f, 12f) +
        listOf(Part(Muscle.UPPER_BACK, 37f, 37f, 26f, 11f, oval = false)) +
        mirrored(Muscle.LATS, 32f, 47f, 12f, 22f) +
        listOf(Part(Muscle.LOWER_BACK, 43f, 66f, 14f, 14f, oval = false)) +
        mirrored(Muscle.TRICEPS, 21f, 44f, 10f, 18f) +
        mirrored(Muscle.FOREARMS, 18f, 64f, 10f, 22f) +
        mirrored(Muscle.GLUTES, 36f, 80f, 14f, 15f) +
        mirrored(Muscle.HAMSTRINGS, 34f, 96f, 13f, 34f) +
        mirrored(Muscle.CALVES, 35f, 132f, 11f, 32f)

/** Front and back outlines side by side. */
@Composable
fun BodyMap(trained: Set<Muscle>, selected: Muscle?) {
    val colors = LightThemeTokens.colors
    val ink = colors.content
    val shade = colors.contentSecondary.copy(alpha = 0.4f)
    Row(modifier = Modifier.fillMaxWidth().padding(top = 0.6f.gridUnitsAsDp())) {
        listOf("FRONT" to FRONT, "BACK" to BACK).forEach { (label, parts) ->
            Column(modifier = Modifier.weight(1f)) {
                Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(100f / 180f)) {
                    drawFigure(parts, trained, selected, ink, shade)
                }
                LightText(
                    text = label,
                    variant = LightTextVariant.Detail,
                    lighten = true,
                    align = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun DrawScope.drawFigure(parts: List<Part>, trained: Set<Muscle>, selected: Muscle?, ink: Color, shade: Color) {
    val sx = size.width / 100f
    val sy = size.height / 180f
    val stroke = Stroke(width = 1.5f * sx.coerceAtLeast(1f))
    // head and neck
    drawCircle(ink, radius = 8f * sx, center = Offset(50f * sx, 11f * sy), style = stroke)
    drawRect(ink, topLeft = Offset(46f * sx, 19f * sy), size = Size(8f * sx, 4f * sy), style = stroke)
    parts.forEach { p ->
        val topLeft = Offset(p.x * sx, p.y * sy)
        val size = Size(p.w * sx, p.h * sy)
        val fill = when (p.muscle) {
            null -> null
            selected -> ink
            in trained -> shade
            else -> null
        }
        if (p.oval) {
            if (fill != null) drawOval(fill, topLeft, size)
            drawOval(ink, topLeft, size, style = stroke)
        } else {
            val r = CornerRadius(3f * sx, 3f * sx)
            if (fill != null) drawRoundRect(fill, topLeft, size, r)
            drawRoundRect(ink, topLeft, size, r, style = stroke)
        }
    }
}

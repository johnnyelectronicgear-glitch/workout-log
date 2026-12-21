package com.johnnyelectronicgear.workoutlog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightFullscreenModal
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightProgressBar
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Base for every Workout Log screen: gives access to the shared data store. */
abstract class AppScreen<T>(sealedActivity: SealedLightActivity) : SimpleLightScreen<T>(sealedActivity) {
    protected val repo: AppRepository by lazy { AppRepository.get(lightContext) }

    init {
        // lets a rest-timer alert buzz, including one that woke the tool up (0.6.0)
        RestTimer.attach(sealedActivity.vibrator)
    }

    /** starts the rest timer after a set is marked done, if timers are on in Settings */
    protected fun startRestAfterSet(ex: Exercise) {
        val settings = repo.data.value.settings
        if (!settings.restTimer) return
        RestTimer.start(lightContext.notifications, ex.restSecondsOrDefault(), ex.name, settings.restBuzz)
    }

    /** asks for a line of text with the Light keyboard; [onDone] only runs if they submit */
    protected fun askText(
        title: String,
        current: String,
        autoCapitalize: Boolean = true,
        onDone: (String) -> Unit,
    ) {
        editText(
            title = title,
            text = current,
            singleLine = true,
            autoCapitalize = autoCapitalize,
            submitLabel = "SAVE",
        ) { result ->
            if (result is com.thelightphone.sdk.textentry.LightTextEditResult.Submitted) {
                onDone(result.text.trim())
            }
        }
    }

    protected fun confirm(message: String, confirmLabel: String, onConfirm: () -> Unit) {
        navigateTo(
            screenFactory = { ConfirmScreen(it, message, confirmLabel) },
            resultCallback = { ok -> if (ok) onConfirm() },
        )
    }

    protected fun chooseOption(title: String, options: List<String>, onChoice: (Int) -> Unit) {
        navigateTo(
            screenFactory = { OptionsScreen(it, title, options) },
            resultCallback = { index -> onChoice(index) },
        )
    }
}

/**
 * Standard Workout Log page: top bar, optional breadcrumb, scrolling body, optional bottom bar,
 * optional message overlay. Thin rules separate the bars from the content.
 */
@Composable
fun AppPage(
    /** null leaves the middle of the top bar empty (the home screen) */
    title: String?,
    onBack: (() -> Unit)?,
    rightButton: LightBarButton? = null,
    bottomItems: List<LightBarButton?> = emptyList(),
    breadcrumb: String? = null,
    message: String? = null,
    onDismissMessage: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val themeColors by LightThemeController.colors.collectAsState()
    LightTheme(colors = themeColors) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    leftButton = onBack?.let { LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = it) },
                    center = title?.let { LightTopBarCenter.Text(it) },
                    rightButton = rightButton,
                )
                if (breadcrumb != null) {
                    LightText(
                        text = breadcrumb,
                        variant = LightTextVariant.Detail,
                        lighten = true,
                        align = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 1f.gridUnitsAsDp())
                            .padding(bottom = 0.3f.gridUnitsAsDp()),
                    )
                }
                Rule(strong = true, modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp()))
                LightScrollView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 1f.gridUnitsAsDp()),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(end = 0.5f.gridUnitsAsDp(), bottom = 1f.gridUnitsAsDp())) {
                        content()
                    }
                }
                if (bottomItems.isNotEmpty()) {
                    Rule(modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp()))
                    LightBottomBar(bottomItems)
                }
            }
            if (message != null) {
                LightFullscreenModal(message = message, onClose = onDismissMessage)
            }
        }
    }
}

/** A horizontal line. Strong rules frame sections; light ones separate rows. */
@Composable
fun Rule(strong: Boolean = false, modifier: Modifier = Modifier) {
    val colors = LightThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (strong) 2.dp else 1.dp)
            .background(if (strong) colors.content else colors.contentSecondary.copy(alpha = 0.45f)),
    )
}

/**
 * A tappable list row: title, optional second line, optional short value on the right
 * (e.g. "2/4"), a › when it opens something, and a light rule underneath.
 */
@Composable
fun ListRow(
    title: String,
    detail: String? = null,
    trailing: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { m -> if (onClick != null) m.lightClickable(onClick = onClick) else m }
            .padding(vertical = 0.55f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            LightText(
                text = title,
                variant = LightTextVariant.Copy,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!detail.isNullOrBlank()) {
                LightText(
                    text = detail,
                    variant = LightTextVariant.Detail,
                    lighten = true,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!trailing.isNullOrBlank()) {
            LightText(
                text = trailing,
                variant = LightTextVariant.Detail,
                lighten = true,
                modifier = Modifier.padding(start = 0.5f.gridUnitsAsDp()),
            )
        }
        if (onClick != null) {
            LightText(
                text = "›",
                variant = LightTextVariant.Heading,
                lighten = true,
                modifier = Modifier.padding(start = 0.5f.gridUnitsAsDp()),
            )
        }
    }
    Rule()
}

/** Small capitals heading with a strong rule under it. */
@Composable
fun SectionLabel(text: String) {
    LightText(
        text = text.uppercase(),
        variant = LightTextVariant.Detail,
        lighten = true,
        modifier = Modifier.padding(top = 1.2f.gridUnitsAsDp(), bottom = 0.2f.gridUnitsAsDp()),
    )
    Rule(strong = true)
}

@Composable
fun EmptyNote(text: String) {
    LightText(
        text = text,
        variant = LightTextVariant.Detail,
        lighten = true,
        modifier = Modifier.padding(vertical = 0.6f.gridUnitsAsDp()),
    )
}

/** "5 / 14 sets done" with a bar underneath. */
@Composable
fun SetProgress(done: Int, total: Int) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 0.5f.gridUnitsAsDp())) {
        LightText(
            text = "$done / $total sets done",
            variant = LightTextVariant.Detail,
            modifier = Modifier.padding(bottom = 0.3f.gridUnitsAsDp()),
        )
        LightProgressBar(LightThemeTokens.colors, if (total == 0) 0f else done.toFloat() / total)
    }
}

/**
 * The big framed card at the top of the home screen: a small label ("NEXT UP · TODAY"),
 * the workout name in large type, and a few lines of detail.
 */
@Composable
fun HeroCard(
    label: String,
    title: String,
    lines: List<String>,
    onClick: (() -> Unit)?,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = LightThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 0.8f.gridUnitsAsDp(), bottom = 0.4f.gridUnitsAsDp())
            .border(2.dp, colors.content)
            .let { m -> if (onClick != null) m.lightClickable(onClick = onClick) else m }
            .padding(horizontal = 0.8f.gridUnitsAsDp(), vertical = 0.7f.gridUnitsAsDp()),
    ) {
        LightText(text = label.uppercase(), variant = LightTextVariant.Detail, lighten = true)
        LightText(
            text = title,
            variant = LightTextVariant.Subtitle,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 0.3f.gridUnitsAsDp()),
        )
        lines.forEach { line ->
            LightText(text = line, variant = LightTextVariant.Detail, lighten = true, maxLines = 2)
        }
        footer()
    }
}

@Composable
private fun RowScope.Cell(
    text: String,
    weight: Float,
    header: Boolean = false,
    dim: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    LightText(
        text = text,
        variant = if (header) LightTextVariant.Superfine else LightTextVariant.Copy,
        lighten = header || dim,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .weight(weight)
            .let { m -> if (onClick != null) m.lightClickable(onClick = onClick) else m }
            .padding(vertical = if (header) 0.dp else 0.6f.gridUnitsAsDp()),
    )
}

/** the numbers in a set that can be edited one at a time from the set table */
enum class SetField(val label: String) { WEIGHT("Weight"), REPS("Reps"), RANGE("Rep range"), INTENSITY("") }

/**
 * Sets as a table: # · WEIGHT · REPS · RANGE · RIR · done mark.
 * Each number is its own tap target, so you edit one field at a time (0.4.2). Tap # for the
 * whole set (and DELETE SET); tap the mark column to cycle · → ✓ → ✕.
 */
@Composable
fun SetTable(
    sets: List<WorkoutSet>,
    type: IntensityType,
    onEditField: ((Int, SetField) -> Unit)?,
    onOpenSet: ((Int) -> Unit)?,
    onToggleStatus: ((Int) -> Unit)?,
    /** sets that beat a personal record; their # shows "PR" (0.6.0) */
    prSets: Set<Int> = emptySet(),
) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 0.6f.gridUnitsAsDp(), bottom = 0.2f.gridUnitsAsDp())) {
        Cell("#", 1.2f, header = true)
        Cell("WEIGHT", 3f, header = true)
        Cell("REPS", 2.2f, header = true)
        Cell("RANGE", 3f, header = true)
        Cell(type.name, 2f, header = true)
        LightText(
            text = "DONE",
            variant = LightTextVariant.Superfine,
            lighten = true,
            align = TextAlign.Center,
            modifier = Modifier.weight(2.4f),
        )
    }
    Rule(strong = true)
    sets.forEachIndexed { i, set ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(modifier = Modifier.weight(11.4f)) {
                fun edit(field: SetField): (() -> Unit)? = onEditField?.let { f -> { f(i, field) } }
                val isPr = i in prSets
                Cell(if (isPr) "PR" else "${i + 1}", 1.2f, dim = !isPr, onClick = onOpenSet?.let { f -> { f(i) } })
                Cell(set.weight?.trimmed() ?: "–", 3f, onClick = edit(SetField.WEIGHT))
                Cell(set.reps?.toString() ?: "–", 2.2f, onClick = edit(SetField.REPS))
                Cell(set.repRange.ifBlank { "–" }, 3f, onClick = edit(SetField.RANGE))
                Cell(set.intensity?.trimmed() ?: "–", 2f, onClick = edit(SetField.INTENSITY))
            }
            Box(
                modifier = Modifier
                    .weight(2.4f)
                    .let { m -> if (onToggleStatus != null) m.lightClickable { onToggleStatus(i) } else m }
                    .padding(vertical = 0.3f.gridUnitsAsDp()),
                contentAlignment = Alignment.Center,
            ) {
                val mark = set.status.symbol()
                if (set.status == SetStatus.DONE) {
                    // filled box for done, like the mockup
                    Box(
                        modifier = Modifier
                            .size(1.8f.gridUnitsAsDp())
                            .background(LightThemeTokens.colors.content),
                        contentAlignment = Alignment.Center,
                    ) {
                        LightText(text = mark, variant = LightTextVariant.Copy, color = LightThemeTokens.colors.background)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(1.8f.gridUnitsAsDp())
                            .border(1.dp, LightThemeTokens.colors.contentSecondary),
                        contentAlignment = Alignment.Center,
                    ) {
                        LightText(text = mark, variant = LightTextVariant.Copy, lighten = set.status == SetStatus.NONE)
                    }
                }
            }
        }
        Rule()
    }
}

fun todayIso(): String = LocalDate.now().toString()

/** "2026-12-15" -> "Tue, Dec 15 2026"; anything unparseable is shown as-is */
fun prettyDate(iso: String): String = try {
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE, MMM d yyyy", Locale.US))
} catch (e: Exception) {
    iso
}

fun isValidDate(text: String): Boolean = try {
    LocalDate.parse(text.trim()); true
} catch (e: Exception) {
    false
}

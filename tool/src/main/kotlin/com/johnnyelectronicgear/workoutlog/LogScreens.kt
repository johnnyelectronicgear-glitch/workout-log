package com.johnnyelectronicgear.workoutlog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.lightClickable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.gridUnitsAsDp

/** Confirms finishing a workout and picks the date. Returns true once saved to the log. */
class FinishScreen(
    sealedActivity: SealedLightActivity,
    private val programId: Long,
    private val workoutId: Long,
) : AppScreen<Boolean>(sealedActivity) {

    private var date by mutableStateOf(todayIso())
    private var error by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val workout = data.programs.find { it.id == programId }?.workouts?.find { it.id == workoutId }
        if (workout == null) {
            AppPage(title = "Finish", onBack = { goBack(false) }) { EmptyNote("This workout was deleted.") }
            return
        }

        AppPage(
            title = "Finish workout",
            onBack = { goBack(false) },
            bottomItems = listOf(
                LightBarButton.Text(text = "SAVE TO LOG", onClick = {
                    repo.completeWorkout(programId, workoutId, date)
                    goBack(true)
                }),
            ),
            message = error,
            onDismissMessage = { error = null },
        ) {
            LightText(
                text = workout.name,
                variant = LightTextVariant.Copy,
                modifier = Modifier.padding(top = 1f.gridUnitsAsDp()),
            )
            SetProgress(workout.doneCount(), workout.setCount())
            LightTextField(
                label = "Date:",
                value = prettyDate(date),
                placeholder = "yyyy-mm-dd",
                onClick = {
                    askText("Date (yyyy-mm-dd)", date, autoCapitalize = false) { text ->
                        if (isValidDate(text)) date = text.trim()
                        else error = "\"$text\" isn't a date $APP_NAME understands.\n\nUse year-month-day, like ${todayIso()}."
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 1f.gridUnitsAsDp(), end = 1f.gridUnitsAsDp()),
            )
            val prs = data.prSummary(workout)
            if (prs.isNotEmpty()) {
                SectionLabel("New PRs")
                prs.forEach { line -> EmptyNote(line) }
            }
            EmptyNote("Saving copies this workout into your log and clears the done marks for next time.")
        }
    }
}

/** The workout log, as a newest-first list or a month calendar with a dot on each workout day. */
class LogScreen(sealedActivity: SealedLightActivity) : AppScreen<Unit>(sealedActivity) {

    private var calendar by mutableStateOf(true)
    private var month by mutableStateOf(YearMonth.now())

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        AppPage(
            title = "Workout log",
            onBack = { goBack() },
            rightButton = LightBarButton.Text(
                text = if (calendar) "LIST" else "MONTH",
                onClick = { calendar = !calendar },
            ),
            bottomItems = if (calendar) listOf(
                LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { month = month.minusMonths(1) }),
                LightBarButton.Text(text = "TODAY", onClick = { month = YearMonth.now() }),
                LightBarButton.LightIcon(icon = LightIcons.ARROW_RIGHT, onClick = { month = month.plusMonths(1) }),
            ) else emptyList(),
        ) {
            if (calendar) {
                val byDate = data.log.groupBy { it.date }
                MonthCalendar(
                    month = month,
                    today = LocalDate.now(),
                    hasEntry = { day -> byDate.containsKey(day.toString()) },
                    onDayClick = { day -> openDay(byDate[day.toString()].orEmpty()) },
                )
                val inMonth = data.log.filter { it.date.startsWith(month.toString()) }
                SectionLabel("${plural(inMonth.size, "workout")} in ${month.month.getDisplayName(TextStyle.FULL, Locale.US)}")
                inMonth.forEach { entry -> EntryRow(entry) }
            } else {
                if (data.log.isEmpty()) EmptyNote("No completed workouts yet. Finish a workout to log it.")
                data.log.groupBy { it.date.take(7) }.forEach { (ym, entries) ->
                    val label = try {
                        val m = YearMonth.parse(ym)
                        "${m.month.getDisplayName(TextStyle.FULL, Locale.US)} ${m.year}"
                    } catch (e: Exception) {
                        ym
                    }
                    SectionLabel("$label · ${plural(entries.size, "workout")}")
                    entries.forEach { entry -> EntryRow(entry) }
                }
            }
        }
    }

    @Composable
    private fun EntryRow(entry: LogEntry) {
        ListRow(
            title = entry.workoutName,
            detail = "${prettyDate(entry.date)} · ${entry.programName}",
            trailing = "${entry.doneCount()}/${entry.setCount()}",
            onClick = { navigateTo(screenFactory = { LogEntryScreen(it, entry.id) }) },
        )
    }

    private fun openDay(entries: List<LogEntry>) {
        when (entries.size) {
            0 -> Unit
            1 -> navigateTo(screenFactory = { LogEntryScreen(it, entries[0].id) })
            else -> chooseOption(prettyDate(entries[0].date), entries.map { it.workoutName }) { i ->
                navigateTo(screenFactory = { LogEntryScreen(it, entries[i].id) })
            }
        }
    }
}

/** Sunday-first month grid. Days with a workout get a dot underneath; today is underlined. */
@Composable
fun MonthCalendar(
    month: YearMonth,
    today: LocalDate,
    hasEntry: (LocalDate) -> Boolean,
    onDayClick: (LocalDate) -> Unit,
) {
    val content = LightThemeTokens.colors.content
    Column(modifier = Modifier.fillMaxWidth().padding(end = 1f.gridUnitsAsDp())) {
        LightText(
            text = "${month.month.getDisplayName(TextStyle.FULL, Locale.US)} ${month.year}",
            variant = LightTextVariant.Copy,
            align = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 0.5f.gridUnitsAsDp()),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                LightText(
                    text = d,
                    variant = LightTextVariant.Fine,
                    lighten = true,
                    align = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Rule(strong = true, modifier = Modifier.padding(top = 0.2f.gridUnitsAsDp(), bottom = 0.3f.gridUnitsAsDp()))
        val first = month.atDay(1)
        val leading = first.dayOfWeek.value % 7 // Sunday = 0
        val cells = leading + month.lengthOfMonth()
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val dayNumber = r * 7 + c - leading + 1
                    Box(
                        modifier = Modifier.weight(1f).height(2.2f.gridUnitsAsDp()),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        if (dayNumber in 1..month.lengthOfMonth()) {
                            val date = month.atDay(dayNumber)
                            val logged = hasEntry(date)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let { m -> if (logged) m.lightClickable { onDayClick(date) } else m },
                            ) {
                                LightText(
                                    text = dayNumber.toString(),
                                    variant = LightTextVariant.Detail,
                                    align = TextAlign.Center,
                                    underline = date == today,
                                    lighten = date.isAfter(today),
                                )
                                if (logged) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 0.1f.gridUnitsAsDp())
                                            .size(0.3f.gridUnitsAsDp())
                                            .background(content, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Read-only view of one logged workout. */
class LogEntryScreen(
    sealedActivity: SealedLightActivity,
    private val entryId: Long,
) : AppScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val data by repo.data.collectAsState()
        val entry = data.log.find { it.id == entryId }
        if (entry == null) {
            AppPage(title = "Log", onBack = { goBack() }) { EmptyNote("This log entry was deleted.") }
            return
        }
        AppPage(
            title = entry.workoutName,
            onBack = { goBack() },
            breadcrumb = "${prettyDate(entry.date)} · ${entry.programName}",
            rightButton = LightBarButton.LightIcon(icon = LightIcons.TRASH, onClick = {
                confirm("Delete this log entry from ${prettyDate(entry.date)}?", "DELETE") {
                    repo.deleteLogEntry(entryId)
                    goBack()
                }
            }),
        ) {
            SetProgress(entry.doneCount(), entry.setCount())
            if (entry.exercises.isEmpty()) EmptyNote("No exercises recorded.")
            entry.exercises.forEach { ex ->
                SectionLabel(ex.name.ifBlank { "Unnamed exercise" })
                SetTable(
                    sets = ex.sets,
                    type = ex.intensityType,
                    onEditField = null,
                    onOpenSet = null,
                    onToggleStatus = null,
                )
                if (ex.note.isNotBlank()) EmptyNote("Note: ${ex.note}")
            }
        }
    }
}

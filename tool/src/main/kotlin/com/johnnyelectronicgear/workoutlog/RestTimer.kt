package com.johnnyelectronicgear.workoutlog

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.LightAlert
import com.thelightphone.sdk.LightNotifications
import com.thelightphone.sdk.LightVibrationUsage
import com.thelightphone.sdk.LightVibrationWaveform
import com.thelightphone.sdk.LightVibrator
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import com.thelightphone.sdk.vibrationAmplitudesOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Duration.Companion.milliseconds

/**
 * The rest timer (0.6.0). One runs at a time. It counts down on screen, and when the buzz is on
 * it also schedules a Light alert, which wakes the phone, brings Workout Log forward and buzzes
 * when rest is over, even with the screen off.
 */
object RestTimer {
    private const val TAG = "RestTimer"
    const val ALERT_ID = "rest-timer"

    data class State(
        val endsAtMillis: Long,
        val totalSeconds: Int,
        /** the exercise it's resting after */
        val label: String,
        /** an alert is scheduled for the end */
        val buzz: Boolean,
    )

    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()

    /** set by every screen, so an alert that arrives can buzz */
    @Volatile
    var vibrator: LightVibrator? = null

    /** an alert that arrived before any screen had a vibrator (the tool was asleep) */
    @Volatile
    private var pending: LightAlert? = null

    fun start(notifications: LightNotifications, seconds: Int, label: String, buzz: Boolean) {
        if (seconds <= 0) {
            stop(notifications)
            return
        }
        val endsAt = System.currentTimeMillis() + seconds * 1000L
        val scheduled = buzz && schedule(notifications, endsAt, label)
        if (!scheduled) cancelAlert(notifications)
        _state.value = State(endsAt, seconds, label, scheduled)
    }

    /** adds (or with a negative number takes off) time from the running timer */
    fun add(notifications: LightNotifications, seconds: Int) {
        val s = _state.value ?: return
        val endsAt = (s.endsAtMillis + seconds * 1000L).coerceAtLeast(System.currentTimeMillis())
        val scheduled = s.buzz && schedule(notifications, endsAt, s.label)
        _state.value = s.copy(endsAtMillis = endsAt, totalSeconds = (s.totalSeconds + seconds).coerceAtLeast(1), buzz = scheduled)
    }

    /** the buzz was turned off in Settings: a running timer keeps counting, silently */
    fun silence(notifications: LightNotifications) {
        cancelAlert(notifications)
        _state.value = _state.value?.copy(buzz = false)
    }

    fun stop(notifications: LightNotifications) {
        cancelAlert(notifications)
        _state.value = null
    }

    private fun schedule(notifications: LightNotifications, endsAt: Long, label: String): Boolean = try {
        notifications.schedule(
            id = ALERT_ID,
            triggerAtMillis = endsAt,
            title = "Rest over",
            text = label.ifBlank { "Time for your next set" },
        )
        true
    } catch (e: Exception) {
        // e.g. exact alarms not allowed: the timer still counts down on screen, just silently
        Log.e(TAG, "Could not schedule the rest alert", e)
        false
    }

    private fun cancelAlert(notifications: LightNotifications) {
        runCatching { notifications.cancel(ALERT_ID) }
    }

    /** called from [ToolEntryPoint.onAlert] when rest is over */
    fun onAlert(alert: LightAlert) {
        val v = vibrator
        if (v == null) {
            pending = alert
        } else {
            buzz(v)
            alert.dismiss()
        }
    }

    /** a screen appeared: buzz for an alert that arrived while the tool was asleep */
    fun attach(v: LightVibrator) {
        vibrator = v
        pending?.let { alert ->
            pending = null
            buzz(v)
            alert.dismiss()
        }
    }

    private fun buzz(v: LightVibrator) {
        runCatching {
            v.vibrate(
                LightVibrationWaveform(
                    durations = listOf(0, 400, 200, 400, 200, 600).map { it.milliseconds },
                    amplitudes = vibrationAmplitudesOf(0, 255, 0, 255, 0, 255),
                ),
                LightVibrationUsage.Alarm,
            )
        }.onFailure { Log.e(TAG, "Could not buzz", it) }
    }
}

/**
 * The countdown bar shown at the top of an exercise while resting: "REST 1:42" with a bar that
 * empties, and -15 / +30 / SKIP. Shows "Rest over" when it reaches zero until you tap it away.
 */
@Composable
fun RestTimerBar(notifications: LightNotifications) {
    val state by RestTimer.state.collectAsState()
    val s = state ?: return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.endsAtMillis) {
        while (true) {
            now = System.currentTimeMillis()
            if (now >= s.endsAtMillis) break
            delay(250)
        }
    }
    val remainingMs = (s.endsAtMillis - now).coerceAtLeast(0)
    val remaining = ((remainingMs + 999) / 1000).toInt()
    val colors = LightThemeTokens.colors

    Column(modifier = Modifier.fillMaxWidth().padding(top = 0.6f.gridUnitsAsDp(), bottom = 0.2f.gridUnitsAsDp())) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LightText(
                text = if (remaining > 0) "REST ${formatSeconds(remaining)}" else "REST OVER",
                variant = LightTextVariant.Copy,
                modifier = Modifier.weight(1f),
            )
            if (remaining > 0) {
                TimerButton("−15") { RestTimer.add(notifications, -15) }
                TimerButton("+30") { RestTimer.add(notifications, 30) }
                TimerButton("SKIP") { RestTimer.stop(notifications) }
            } else {
                TimerButton("OK") { RestTimer.stop(notifications) }
            }
        }
        val fraction = if (s.totalSeconds <= 0) 0f
        else (remainingMs / (s.totalSeconds * 1000f)).coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 0.3f.gridUnitsAsDp())
                .height(4.dp)
                .background(colors.contentSecondary.copy(alpha = 0.35f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(4.dp)
                    .background(colors.content),
            )
        }
    }
}

@Composable
private fun TimerButton(text: String, onClick: () -> Unit) {
    LightText(
        text = text,
        variant = LightTextVariant.Detail,
        modifier = Modifier
            .lightClickable(onClick = onClick)
            .padding(horizontal = 0.6f.gridUnitsAsDp(), vertical = 0.3f.gridUnitsAsDp()),
    )
}

package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.time.Duration

/**
 * A short duration in whole minutes, the one way focus mode, time limits and home write a length (#279): "25 min",
 * "2 h", "1 h 30 min"; in German "25 Min.", "2 Std.", "1 Std. 30 Min.". Below 0 counts as 0.
 */
@Composable
fun shortDuration(minutes: Int): String {
    val whole = minutes.coerceAtLeast(0)
    val hours = whole / 60
    return when {
        hours == 0 -> stringResource(R.string.duration_minutes, whole)
        whole % 60 == 0 -> stringResource(R.string.duration_hours, hours)
        else -> stringResource(R.string.duration_hours_minutes, hours, whole % 60)
    }
}

/** [duration] as [shortDuration] writes it: whole minutes, rounded down unless [roundUp]. */
@Composable
fun shortDuration(
    duration: Duration,
    roundUp: Boolean = false,
): String = shortDuration(wholeMinutes(duration, roundUp))

/**
 * The whole minutes of [duration], never below 0: rounded down, or up with [roundUp], so what is left of a limit
 * never reads as nothing while some seconds are.
 */
fun wholeMinutes(
    duration: Duration,
    roundUp: Boolean = false,
): Int {
    val seconds = duration.seconds.coerceAtLeast(0)
    return (if (roundUp) (seconds + 59) / 60 else seconds / 60).toInt()
}

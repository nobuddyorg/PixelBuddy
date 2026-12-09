package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.AlarmManager
import android.content.Context
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** The next alarm as home shows it (#272). */
internal object AlarmTime {
    /** How long before it rings an alarm shows: from the evening before for one in the morning. */
    val SHOWN_BEFORE: Duration = Duration.ofHours(12)

    /** When [alarm] rings, as home's clock says it, or null while it is further off than [SHOWN_BEFORE] or past. */
    fun of(
        alarm: Instant?,
        now: Instant,
        zone: ZoneId,
        is24Hour: Boolean,
    ): String? {
        if (alarm == null || alarm < now || Duration.between(now, alarm) > SHOWN_BEFORE) return null
        return HeaderFormat.clock(alarm.atZone(zone).toLocalTime(), is24Hour)
    }
}

/**
 * The next alarm any app set with Android's alarm clock (the clock app, but also a calendar or reminder app), so
 * neutrally "Alarm"; Android gives it without a permission. Read when home shows and with the minute, nothing in the
 * background.
 */
internal fun Context.nextAlarm(): Instant? =
    getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime?.let(Instant::ofEpochMilli)

/** "► Alarm 06:30" under the date; tapping it opens the alarms, a long press [onLongClick]: the clock's settings. */
@Composable
internal fun AlarmLine(
    time: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Where the line sits, like the clock above it. */
    align: Alignment.Horizontal = Alignment.Start,
) {
    Box(
        contentAlignment =
            when (align) {
                Alignment.CenterHorizontally -> Alignment.Center
                Alignment.End -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            },
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_alarm_open),
                    onLongClickLabel = stringResource(R.string.home_open_its_settings),
                    onLongClick = onLongClick,
                    onClick = onClick,
                ),
    ) {
        BasicText(
            "► " + stringResource(R.string.home_alarm, time),
            style = PixelText.small.copy(color = PixelBuddyTheme.style.text),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

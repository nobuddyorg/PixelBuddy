package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.ClockFace
import io.github.nobuddyorg.pixelbuddy.core.designsystem.HpBar
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelClock
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.headerLineSpace
import io.github.nobuddyorg.pixelbuddy.core.designsystem.spaced
import java.time.LocalDateTime

/**
 * Home header: big pixel clock and the info line (date, battery as HP bar, weather slot for #11).
 * Tapping the clock opens the alarms, a long press [onClockLongClick]: its settings (#105). Tapping the date opens the
 * calendar, tapping the battery [onBatteryClick]: its usage (#89). [clockHeight] and [clockShadow] come from the
 * settings, the colours from the theme (#110).
 */
@Composable
fun HomeHeader(
    now: LocalDateTime,
    is24Hour: Boolean,
    battery: BatteryState?,
    onClockClick: () -> Unit,
    onDateClick: () -> Unit,
    modifier: Modifier = Modifier,
    clockHeight: Dp = 72.dp,
    clockShadow: Boolean = true,
    /** Left (start), centred or right (end): the clock and the info line. */
    align: Alignment.Horizontal = Alignment.Start,
    /** Tapping the battery; null leaves it untappable. */
    onBatteryClick: (() -> Unit)? = null,
    /** A long press on the clock; null leaves it to nothing. */
    onClockLongClick: (() -> Unit)? = null,
    /**
     * From the clock's bottom to the top of the date's letters, as it shows; 0: they touch, the date's touch target
     * then reaching up over the clock's. Null: the date's touch target right under the clock.
     */
    clockGap: Dp? = null,
    weather: (@Composable () -> Unit)? = null,
) {
    val locale = LocalConfiguration.current.locales[0]
    val clockText = HeaderFormat.clock(now.toLocalTime(), is24Hour)
    val small = PixelText.small
    // Full width, so the clock can sit left, centred or right in it.
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = align) {
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier =
                Modifier.combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_open_alarms),
                    onLongClickLabel = stringResource(R.string.home_open_its_settings),
                    onLongClick = onClockLongClick,
                    onClick = onClockClick,
                ),
        ) {
            // AM or PM first: a clock too wide for what is left gets smaller pixels instead (#110).
            PixelClock(
                text = clockText,
                height = clockHeight,
                shadow = if (clockShadow) PixelBuddyColors.Shadow else null,
                contentDescription = clockText,
                modifier = Modifier.weight(1f, fill = false),
                time = now.toLocalTime(),
            )
            // An analog clock needs no AM or PM.
            if (!is24Hour && PixelBuddyTheme.style.clockFace != ClockFace.Analog) {
                Spacer(Modifier.width(8.dp))
                BasicText(HeaderFormat.amPm(now.toLocalTime(), locale), style = small)
            }
        }
        val lineSpace = headerLineSpace(small)
        // The date, the battery and the weather are small with 48 dp touch targets, centred in this row.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = if (clockGap != null) Modifier.spaced(top = clockGap - lineSpace.aboveLetters) else Modifier,
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.home_open_calendar),
                            onClick = onDateClick,
                        ),
            ) {
                BasicText(
                    text = HeaderFormat.date(now.toLocalDate(), locale),
                    style = small.copy(color = PixelBuddyTheme.style.text),
                )
            }
            if (battery != null) BatteryIndicator(battery, small, onBatteryClick)
            weather?.invoke()
        }
    }
}

/** The HP bar and the percentage; with [onClick] one 48 dp touch target, the bolt included. */
@Composable
private fun BatteryIndicator(
    battery: BatteryState,
    style: TextStyle,
    onClick: (() -> Unit)?,
) {
    val locale = LocalConfiguration.current.locales[0]
    val percent = HeaderFormat.percent(battery.level, locale)
    val description =
        when {
            battery.full -> stringResource(R.string.home_battery_full)
            battery.charging -> stringResource(R.string.home_battery_charging, percent)
            else -> stringResource(R.string.home_battery, percent)
        }
    val openLabel = stringResource(R.string.home_open_battery)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
            if (onClick == null) {
                Modifier.clearAndSetSemantics { contentDescription = description }
            } else {
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onClick)
                    .clearAndSetSemantics {
                        contentDescription = description
                        role = Role.Button
                        onClick(label = openLabel) {
                            onClick()
                            true
                        }
                    }
            },
    ) {
        HpBar(battery)
        BasicText(
            HeaderFormat.narrowSpaces(percent),
            style =
                if (battery.isLow) {
                    style.copy(
                        color = PixelBuddyColors.HpLow,
                    )
                } else {
                    style.copy(color = PixelBuddyTheme.style.text)
                },
        )
    }
}

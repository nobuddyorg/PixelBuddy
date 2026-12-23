package io.github.nobuddyorg.pixelbuddy.feature.home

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
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarEvent
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** When an event is, as home says it (#27). */
internal sealed interface EventTime {
    /** All day, today or tomorrow. */
    data class AllDay(
        val tomorrow: Boolean,
    ) : EventTime

    /** Already running: until [end]. */
    data class Until(
        val end: String,
    ) : EventTime

    /** Starts at [begin], today or tomorrow. */
    data class At(
        val begin: String,
        val tomorrow: Boolean,
    ) : EventTime

    companion object {
        fun of(
            event: CalendarEvent,
            now: Instant,
            zone: ZoneId,
            is24Hour: Boolean,
            locale: Locale = Locale.getDefault(),
        ): EventTime {
            val today = now.atZone(zone).toLocalDate()
            val begin = event.begin.atZone(zone)
            val tomorrow = begin.toLocalDate().isAfter(today)
            return when {
                event.allDay -> AllDay(tomorrow)
                event.begin <= now -> Until(end(event.end.atZone(zone), today, is24Hour, locale))
                else -> At(HeaderFormat.clock(begin.toLocalTime(), is24Hour), tomorrow)
            }
        }

        /**
         * When a running event ends, as a focus says it: the time if that is [today], with the short weekday within a
         * week, else with the date. One that runs until midnight or into the coming night reads as today's.
         */
        private fun end(
            end: ZonedDateTime,
            today: LocalDate,
            is24Hour: Boolean,
            locale: Locale,
        ): String {
            val time = HeaderFormat.clock(end.toLocalTime(), is24Hour)
            val days = ChronoUnit.DAYS.between(today, end.toLocalDate())
            return when {
                days <= 0 || (days == 1L && end.toLocalTime() < NIGHT_ENDS) -> time
                days < WEEK_DAYS -> end.format(DateTimeFormatter.ofPattern("EEE", locale)) + " " + time
                else -> end.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)) + " " + time
            }
        }

        private val NIGHT_ENDS = LocalTime.of(6, 0)
        private const val WEEK_DAYS = 7
    }
}

/**
 * The next calendar event under the date, e.g. "► 14:00 Dentist"; tapping it opens the event, a long press
 * [onLongClick]: its settings (#105).
 */
@Composable
internal fun EventLine(
    event: CalendarEvent,
    time: EventTime,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Where the line sits, like the clock above it. */
    align: Alignment.Horizontal = Alignment.Start,
    onLongClick: (() -> Unit)? = null,
) {
    val title = event.title.ifBlank { stringResource(R.string.home_event_untitled) }
    val text =
        when (time) {
            is EventTime.AllDay -> {
                stringResource(
                    if (time.tomorrow) R.string.home_event_all_day_tomorrow else R.string.home_event_all_day,
                    title,
                )
            }

            is EventTime.Until -> {
                stringResource(R.string.home_event_until, time.end, title)
            }

            is EventTime.At -> {
                stringResource(
                    if (time.tomorrow) R.string.home_event_tomorrow else R.string.home_event_today,
                    time.begin,
                    title,
                )
            }
        }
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
                    onClickLabel = stringResource(R.string.home_event_open),
                    onLongClickLabel = stringResource(R.string.home_open_its_settings),
                    onLongClick = onLongClick,
                    onClick = onClick,
                ),
    ) {
        BasicText(
            "► $text",
            style = PixelText.small.copy(color = PixelBuddyTheme.style.text),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

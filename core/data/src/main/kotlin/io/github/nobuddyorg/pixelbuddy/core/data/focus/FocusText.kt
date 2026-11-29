package io.github.nobuddyorg.pixelbuddy.core.data.focus

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** How home and the settings write the times of a focus (#95), in the phone's language and 12/24 h clock. */
object FocusText {
    /** [time] as home's clock shows it: `17:30`, or `5:30 PM` on the 12-hour clock. */
    fun time(
        time: LocalTime,
        is24Hour: Boolean,
        locale: Locale,
    ): String =
        if (is24Hour) {
            time.format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT))
        } else {
            time.format(DateTimeFormatter.ofPattern("h:mm", Locale.ROOT)) + " " +
                time.format(DateTimeFormatter.ofPattern("a", locale))
        }

    /**
     * When a focus ends, seen at [now]: the time if that is today, with the short weekday within a week (`Tue 07:00`),
     * else with the date, as a weekday alone would read as the coming one.
     */
    fun until(
        end: Instant,
        now: Instant,
        zone: ZoneId,
        is24Hour: Boolean,
        locale: Locale,
    ): String {
        val at = end.atZone(zone)
        val days = ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), at.toLocalDate())
        val time = time(at.toLocalTime(), is24Hour, locale)
        return when {
            days <= 0 -> time
            days < WEEK_DAYS -> at.format(DateTimeFormatter.ofPattern("EEE", locale)) + " " + time
            else -> at.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)) + " " + time
        }
    }

    /** [minutes] left as hours and minutes, for the pixel countdown on home: `0:42`, `1:05`. */
    fun countdown(minutes: Long): String {
        val left = minutes.coerceAtLeast(0)
        return "${left / 60}:" + (left % 60).toString().padStart(2, '0')
    }

    private const val WEEK_DAYS = 7
}

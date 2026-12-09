package io.github.nobuddyorg.pixelbuddy.core.data.calendar

import android.content.Intent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CalendarSettings
import kotlinx.coroutines.flow.Flow
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** One occurrence of a calendar event (#27). Read from the phone's calendar, kept in memory only. */
data class CalendarEvent(
    val eventId: Long,
    val calendarId: Long,
    val title: String,
    val begin: Instant,
    val end: Instant,
    val allDay: Boolean,
)

/** A calendar on the phone, to choose which ones home shows. */
data class CalendarInfo(
    val id: Long,
    val name: String,
    val account: String,
    val color: Int,
)

/** The phone's calendars, through the opt-in calendar permission (#27). */
interface CalendarSource {
    /** Whether the calendar permission is granted. */
    fun hasAccess(): Boolean

    /** The calendars Android shows, by name. */
    suspend fun calendars(): List<CalendarInfo>

    /**
     * Events overlapping [from] until [from] + [LOOK_AHEAD], and a day around that; empty without access. Wide enough
     * for the end of tomorrow wherever the phone is, also across a change of daylight saving time.
     */
    suspend fun events(from: Instant): List<CalendarEvent>

    /** Emits whenever the calendar may have changed; listens only while collected. */
    fun changes(): Flow<Unit>

    /** Opens [event] in the calendar app. */
    fun openIntent(event: CalendarEvent): Intent

    companion object {
        /** The longest home looks ahead: from just after midnight to the end of tomorrow (#272). */
        val LOOK_AHEAD: Duration = Duration.ofDays(2)
    }
}

/**
 * The event home shows at [now]: the next one that hasn't ended, from the chosen calendars, starting today or tomorrow
 * in [zone] (#272), so home can always say "today" or "tomorrow"; all-day events, which begin at the local midnight,
 * only if [settings] say so. A running event counts until it ends.
 */
fun nextEvent(
    events: List<CalendarEvent>,
    now: Instant,
    settings: CalendarSettings,
    zone: ZoneId = ZoneId.systemDefault(),
): CalendarEvent? {
    val endOfTomorrow =
        now
            .atZone(zone)
            .toLocalDate()
            .plusDays(2)
            .atStartOfDay(zone)
            .toInstant()
    return events
        .asSequence()
        .filter { settings.calendars == null || it.calendarId in settings.calendars }
        .filter { settings.allDay || !it.allDay }
        .filter { it.end > now && it.begin < endOfTomorrow }
        .sortedWith(compareBy({ it.begin }, { !it.allDay }, { it.title }))
        .firstOrNull()
}

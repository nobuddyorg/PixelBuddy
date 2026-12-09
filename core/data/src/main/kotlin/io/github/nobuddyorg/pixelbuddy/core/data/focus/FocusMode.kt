package io.github.nobuddyorg.pixelbuddy.core.data.focus

import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSchedule
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSession
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** A focus that is on (#95): the chosen apps are paused from [start] until [end]. Not stored, see [FocusMode.at]. */
data class RunningFocus(
    val start: Instant,
    val end: Instant,
) {
    /** Whole minutes left at [now], rounded up, as the countdown on home shows them; 0 once it is over. */
    fun minutesLeft(now: Instant): Long {
        val left = Duration.between(now, end).toMillis()
        return if (left <= 0) 0 else (left + MINUTE_MILLIS - 1) / MINUTE_MILLIS
    }

    /**
     * How many of the countdown's [blocks] are still full at [now], by the time left: all at the start, at least one
     * until the very end, none after it.
     */
    fun blocksLeft(
        now: Instant,
        blocks: Int,
    ): Int {
        val total = Duration.between(start, end).toMillis()
        val left = Duration.between(now, end).toMillis()
        if (left <= 0 || total <= 0) return 0
        return ((left * blocks + total - 1) / total).toInt().coerceIn(1, blocks)
    }
}

/**
 * Focus mode (#95) as a pure function of the settings and the time: no alarm, no service, nothing runs in between.
 * Home asks [at] while it is visible, at every minute tick and whenever it shows again. A focus that is over is
 * simply no longer on; nothing is written when it ends.
 */
object FocusMode {
    /** The lengths offered for a focus started by hand, in minutes. */
    val DURATIONS: List<Int> = listOf(25, 60, 120, 240)

    const val DEFAULT_MINUTES: Int = 60

    /** The longest focus started by hand, whatever a file says: a damaged one can't pause apps for days. */
    const val MAX_MINUTES: Int = 12 * 60

    const val MAX_SCHEDULES: Int = 3

    /** Schedules are set in steps of this many minutes. */
    const val STEP_MINUTES: Int = 30

    /** The wait before a focus ends early: long enough to think twice, short enough not to annoy. */
    val END_DELAY: Duration = Duration.ofSeconds(10)

    /** How far ahead schedules make a running focus longer: a week without a break is far enough to say when. */
    internal const val LOOKAHEAD_DAYS: Long = 7

    private const val LAST_MINUTE = 24 * 60 - 1

    /**
     * The focus that is on at [now] in [zone], or null. Times that overlap or follow each other (schedules, the one
     * started by hand) are one focus, so it says when the apps really come back. Never on while no apps are chosen.
     */
    fun at(
        settings: FocusSettings,
        now: Instant,
        zone: ZoneId,
    ): RunningFocus? {
        if (settings.apps.isEmpty()) return null
        val times =
            buildList {
                // One whose start lies ahead (the clock was set back) doesn't hold now: it can't keep apps paused.
                settings.session?.let { add(it.time) }
                settings.schedules
                    .filter { it.enabled }
                    .forEach { addAll(windows(it, now, zone, settings.scheduleOffUntil)) }
            }.filter { it.end > it.start }.sortedBy { it.start }
        val merged = mutableListOf<RunningFocus>()
        times.forEach { time ->
            val last = merged.lastOrNull()
            if (last != null && time.start <= last.end) {
                if (time.end > last.end) merged[merged.lastIndex] = last.copy(end = time.end)
            } else {
                merged += time
            }
        }
        return merged.firstOrNull { it.start <= now && now < it.end }
    }

    /**
     * [schedule]'s times from yesterday (a night that is still on) to [LOOKAHEAD_DAYS] ahead, on the wall clock of
     * [zone]: a time that doesn't exist on the day the clocks go forward moves on with them. None before [offUntil].
     */
    private fun windows(
        schedule: FocusSchedule,
        now: Instant,
        zone: ZoneId,
        offUntil: Long?,
    ): List<RunningFocus> {
        val days = schedule.days.filterTo(HashSet()) { it in 1..7 }
        val from = schedule.start.coerceIn(0, LAST_MINUTE)
        val to = schedule.end.coerceIn(0, LAST_MINUTE)
        val begins = LocalTime.ofSecondOfDay(from * 60L)
        val ends = LocalTime.ofSecondOfDay(to * 60L)
        val rest = offUntil?.let(Instant::ofEpochMilli)
        val today = now.atZone(zone).toLocalDate()
        return (-1L..LOOKAHEAD_DAYS).mapNotNull { offset ->
            val date = today.plusDays(offset)
            if (date.dayOfWeek.value !in days) return@mapNotNull null
            val start = ZonedDateTime.of(date, begins, zone).toInstant()
            // Ending at or before its start, it ends the next day: a whole day if both are the same.
            val end = ZonedDateTime.of(if (to <= from) date.plusDays(1) else date, ends, zone).toInstant()
            when {
                rest == null -> RunningFocus(start, end)
                end <= rest -> null
                else -> RunningFocus(maxOf(start, rest), end)
            }
        }
    }

    /**
     * [settings] with a focus of [minutes] started by hand at [now], at most [MAX_MINUTES]. It ends on a whole minute,
     * so it ends with a minute tick on home. The length is offered first the next time.
     */
    fun start(
        settings: FocusSettings,
        now: Instant,
        minutes: Int,
    ): FocusSettings {
        val length = minutes.coerceIn(1, MAX_MINUTES).toLong()
        val end = now.plus(Duration.ofMinutes(length)).truncatedTo(ChronoUnit.MINUTES)
        val session = FocusSession(now.toEpochMilli(), end.toEpochMilli())
        return settings.copy(session = session, minutes = duration(minutes))
    }

    /**
     * Ends the focus that is on at [now] (after the wait on home): the one started by hand is gone, and schedules rest
     * until it would have ended, so it doesn't start again at once. A rest that lasts longer stays: a schedule ended
     * before doesn't come back when a short focus started by hand in its time ends early too. Later schedules start as
     * always. Unchanged if no focus is on.
     */
    fun endEarly(
        settings: FocusSettings,
        now: Instant,
        zone: ZoneId,
    ): FocusSettings {
        val running = at(settings, now, zone) ?: return settings
        val rest = maxOf(settings.scheduleOffUntil ?: Long.MIN_VALUE, running.end.toEpochMilli())
        return settings.copy(session = null, scheduleOffUntil = rest)
    }

    /** [minutes] if it is one of the [DURATIONS], else the [DEFAULT_MINUTES]. */
    fun duration(minutes: Int): Int = minutes.takeIf { it in DURATIONS } ?: DEFAULT_MINUTES
}

/** Never longer than [FocusMode.MAX_MINUTES], whatever a file says (#226). */
private val FocusSession.time: RunningFocus
    get() =
        RunningFocus(
            Instant.ofEpochMilli(startedAt),
            Instant.ofEpochMilli(minOf(endsAt, startedAt + FocusMode.MAX_MINUTES * MINUTE_MILLIS)),
        )

private const val MINUTE_MILLIS = 60_000L

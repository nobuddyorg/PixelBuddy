package io.github.nobuddyorg.pixelbuddy.core.data.focus

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSchedule
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSession
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Focus mode (#95): whether a focus is on, worked out from the settings and the time. */
class FocusModeTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val feed = AppKey("pkg.feed", "pkg.feed.Main", 0)
    private val withApps = FocusSettings(apps = setOf(feed))

    /** [text] (`2026-11-30T10:00`, a Monday) on Berlin's wall clock. */
    private fun at(text: String): Instant = LocalDateTime.parse(text).atZone(berlin).toInstant()

    private fun session(
        from: String,
        to: String,
    ) = FocusSession(at(from).toEpochMilli(), at(to).toEpochMilli())

    private fun FocusSettings.on(time: String): RunningFocus? = FocusMode.at(this, at(time), berlin)

    private fun focus(
        from: String,
        to: String,
    ) = RunningFocus(at(from), at(to))

    /** Monday to Friday, 9:00 to 17:00. */
    private val workdays = FocusSchedule()

    @Test
    fun `without apps a focus never starts, even with a session or a schedule`() {
        val settings =
            FocusSettings(session = session("2026-11-30T09:00", "2026-11-30T12:00"), schedules = listOf(workdays))

        assertNull(settings.on("2026-11-30T10:00"))
        assertNull(FocusSettings().on("2026-11-30T10:00"))
    }

    @Test
    fun `a focus started by hand runs until its end, cut to the whole minute, at most 12 hours`() {
        val now = at("2026-11-30T10:03").plusSeconds(27)

        val started = FocusMode.start(withApps, now, minutes = 60)

        assertEquals(
            focus("2026-11-30T10:03", "2026-11-30T11:03").copy(start = now),
            FocusMode.at(started, now, berlin),
        )
        assertEquals(60, started.minutes)
        // Its length comes first the next time; a length not offered falls back.
        assertEquals(25, FocusMode.start(withApps, now, 25).minutes)
        val long = FocusMode.start(withApps, now, minutes = 24 * 60)
        assertEquals(FocusMode.DEFAULT_MINUTES, long.minutes)
        assertEquals(at("2026-11-30T22:03"), Instant.ofEpochMilli(long.session!!.endsAt))
        assertEquals(at("2026-11-30T10:04"), Instant.ofEpochMilli(FocusMode.start(withApps, now, 0).session!!.endsAt))
    }

    @Test
    fun `a stored focus longer than the longest one ends after the longest one, whatever the file says (#226)`() {
        val settings = withApps.copy(session = session("2026-11-30T08:00", "2026-12-02T08:00"))

        assertEquals(focus("2026-11-30T08:00", "2026-11-30T20:00"), settings.on("2026-11-30T19:59"))
        assertNull(settings.on("2026-11-30T20:00"))
    }

    @Test
    fun `a focus that is over or starts later, the clock set back, is off`() {
        val settings = withApps.copy(session = session("2026-11-30T09:00", "2026-11-30T10:00"))

        assertEquals(focus("2026-11-30T09:00", "2026-11-30T10:00"), settings.on("2026-11-30T09:59"))
        assertNull(settings.on("2026-11-30T10:00"))
        assertNull(settings.on("2026-11-30T08:59"))
        // Ending before it starts, from a damaged file.
        assertNull(withApps.copy(session = session("2026-11-30T10:00", "2026-11-30T09:00")).on("2026-11-30T09:30"))
    }

    @Test
    fun `a schedule is on during its time, only on its days, and never while switched off`() {
        val settings = withApps.copy(schedules = listOf(workdays))

        assertEquals(focus("2026-11-30T09:00", "2026-11-30T17:00"), settings.on("2026-11-30T09:00"))
        assertEquals(focus("2026-12-04T09:00", "2026-12-04T17:00"), settings.on("2026-12-04T16:59"))
        assertNull(settings.on("2026-11-30T08:59"))
        assertNull(settings.on("2026-11-30T17:00"))
        // Saturday.
        assertNull(settings.on("2026-12-05T12:00"))
        assertNull(withApps.copy(schedules = listOf(workdays.copy(enabled = false))).on("2026-11-30T12:00"))
        assertNull(withApps.copy(schedules = listOf(workdays.copy(days = emptySet()))).on("2026-11-30T12:00"))
    }

    @Test
    fun `a night belongs to the day it starts`() {
        val mondayNight =
            withApps.copy(
                schedules = listOf(FocusSchedule(days = setOf(1), start = 22 * 60, end = 7 * 60)),
            )

        assertEquals(focus("2026-11-30T22:00", "2026-12-01T07:00"), mondayNight.on("2026-12-01T03:00"))
        assertEquals(focus("2026-11-30T22:00", "2026-12-01T07:00"), mondayNight.on("2026-11-30T23:00"))
        // Monday morning is Sunday's night.
        assertNull(mondayNight.on("2026-11-30T03:00"))
    }

    @Test
    fun `a schedule that ends when it starts is a whole day`() {
        val settings = withApps.copy(schedules = listOf(FocusSchedule(days = setOf(1), start = 8 * 60, end = 8 * 60)))

        assertEquals(focus("2026-11-30T08:00", "2026-12-01T08:00"), settings.on("2026-12-01T07:59"))
        assertNull(settings.on("2026-12-01T08:00"))
    }

    @Test
    fun `times that overlap or follow each other are one focus, until the last one ends`() {
        val settings =
            withApps.copy(
                schedules =
                    listOf(
                        FocusSchedule(days = setOf(1), start = 9 * 60, end = 12 * 60),
                        FocusSchedule(days = setOf(1), start = 12 * 60, end = 13 * 60),
                        FocusSchedule(days = setOf(1), start = 15 * 60, end = 16 * 60),
                    ),
                session = session("2026-11-30T12:30", "2026-11-30T14:30"),
            )

        assertEquals(focus("2026-11-30T09:00", "2026-11-30T14:30"), settings.on("2026-11-30T10:00"))
        assertEquals(focus("2026-11-30T09:00", "2026-11-30T14:30"), settings.on("2026-11-30T14:00"))
        assertNull(settings.on("2026-11-30T14:30"))
        assertEquals(focus("2026-11-30T15:00", "2026-11-30T16:00"), settings.on("2026-11-30T15:00"))
    }

    @Test
    fun `a focus every day all day says when it ends a week ahead`() {
        val always = withApps.copy(schedules = listOf(FocusSchedule(days = (1..7).toSet(), start = 0, end = 0)))

        assertEquals(focus("2026-11-29T00:00", "2026-12-08T00:00"), always.on("2026-11-30T10:00"))
    }

    @Test
    fun `ending early ends the whole focus and rests the schedules until then, the next ones start as always`() {
        val settings =
            withApps.copy(
                schedules = listOf(workdays),
                session = session("2026-11-30T16:00", "2026-11-30T18:00"),
            )
        val now = at("2026-11-30T10:00")

        val ended = FocusMode.endEarly(settings, now, berlin)

        assertNull(ended.session)
        assertEquals(at("2026-11-30T18:00").toEpochMilli(), ended.scheduleOffUntil)
        assertNull(FocusMode.at(ended, now, berlin))
        assertNull(ended.on("2026-11-30T16:30"))
        assertEquals(focus("2026-12-01T09:00", "2026-12-01T17:00"), ended.on("2026-12-01T09:00"))
        // A new one can be started at once.
        val again = FocusMode.start(ended, now, 25)
        assertEquals(focus("2026-11-30T10:00", "2026-11-30T10:25"), FocusMode.at(again, now, berlin))
    }

    @Test
    fun `ending a short focus early in a schedule that was ended before keeps the schedule off`() {
        val settings = withApps.copy(schedules = listOf(workdays))
        val ended = FocusMode.endEarly(settings, at("2026-11-30T10:00"), berlin)
        val started = FocusMode.start(ended, at("2026-11-30T10:05"), 25)
        assertEquals(focus("2026-11-30T10:05", "2026-11-30T10:30"), started.on("2026-11-30T10:10"))

        val again = FocusMode.endEarly(started, at("2026-11-30T10:10"), berlin)

        assertEquals(at("2026-11-30T17:00").toEpochMilli(), again.scheduleOffUntil)
        assertNull(again.on("2026-11-30T10:30"))
        assertNull(again.on("2026-11-30T16:59"))
        assertEquals(focus("2026-12-01T09:00", "2026-12-01T17:00"), again.on("2026-12-01T09:00"))
    }

    @Test
    fun `a schedule that started before the rest ends starts with its end`() {
        val settings =
            withApps.copy(
                schedules = listOf(FocusSchedule(days = setOf(1), start = 9 * 60, end = 17 * 60)),
                scheduleOffUntil = at("2026-11-30T12:00").toEpochMilli(),
            )

        assertNull(settings.on("2026-11-30T11:59"))
        assertEquals(focus("2026-11-30T12:00", "2026-11-30T17:00"), settings.on("2026-11-30T12:00"))
    }

    @Test
    fun `ending early with no focus on changes nothing`() {
        val settings = withApps.copy(schedules = listOf(workdays))

        assertEquals(settings, FocusMode.endEarly(settings, at("2026-11-30T08:00"), berlin))
        assertEquals(FocusSettings(), FocusMode.endEarly(FocusSettings(), at("2026-11-30T08:00"), berlin))
    }

    @Test
    fun `values out of range from a damaged file are ignored or brought into range`() {
        val settings =
            withApps.copy(schedules = listOf(FocusSchedule(days = setOf(0, 1, 8), start = -5, end = 2000)))

        // From midnight to 23:59, on Monday only.
        assertEquals(focus("2026-11-30T00:00", "2026-11-30T23:59"), settings.on("2026-11-30T12:00"))
        assertNull(settings.on("2026-12-01T12:00"))
        assertNull(settings.on("2026-11-29T12:00"))
    }

    @Test
    fun `schedules keep their wall-clock times when the clocks change`() {
        // Sunday 29 March 2026 the clocks go from 2:00 to 3:00, Sunday 25 October from 3:00 back to 2:00.
        val sundays = withApps.copy(schedules = listOf(FocusSchedule(days = setOf(7), start = 60, end = 5 * 60)))

        val spring = assertNotNull(sundays.on("2026-03-29T04:00"))
        assertEquals(at("2026-03-29T05:00"), spring.end)
        assertEquals(Duration.ofHours(3), Duration.between(spring.start, spring.end))
        val autumn = assertNotNull(sundays.on("2026-10-25T04:00"))
        assertEquals(Duration.ofHours(5), Duration.between(autumn.start, autumn.end))
        // A start the clocks skip moves on with them.
        val skipped =
            withApps.copy(schedules = listOf(FocusSchedule(days = setOf(7), start = 2 * 60 + 30, end = 4 * 60)))
        assertEquals(Instant.parse("2026-03-29T01:30:00Z"), assertNotNull(skipped.on("2026-03-29T03:45")).start)
    }

    @Test
    fun `the minutes and blocks left count down, one block stays until the end`() {
        val running = focus("2026-11-30T10:00", "2026-11-30T11:00")

        assertEquals(60, running.minutesLeft(at("2026-11-30T10:00")))
        assertEquals(42, running.minutesLeft(at("2026-11-30T10:18").plusMillis(1)))
        assertEquals(1, running.minutesLeft(at("2026-11-30T10:59")))
        assertEquals(0, running.minutesLeft(at("2026-11-30T11:00")))
        assertEquals(10, running.blocksLeft(at("2026-11-30T10:00"), 10))
        assertEquals(5, running.blocksLeft(at("2026-11-30T10:30"), 10))
        assertEquals(1, running.blocksLeft(at("2026-11-30T10:59"), 10))
        assertEquals(0, running.blocksLeft(at("2026-11-30T11:00"), 10))
        // A focus that started before its schedule's rest ended is still full at its start.
        assertEquals(10, running.blocksLeft(at("2026-11-30T09:00"), 10))
    }

    @Test
    fun `durations offered`() {
        assertEquals(listOf(25, 60, 120, 240), FocusMode.DURATIONS)
        assertEquals(120, FocusMode.duration(120))
        assertEquals(60, FocusMode.duration(45))
    }
}

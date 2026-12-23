package io.github.nobuddyorg.pixelbuddy.core.data.usage

import io.github.nobuddyorg.pixelbuddy.core.data.usage.UsageEvent.Kind
import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals

/** When the phone was used, from Android's usage events, for the calm world (#101). */
class PhoneUseTest {
    /** 10:00 in UTC; the window runs from here for two hours. */
    private val from = Instant.parse("2026-11-30T10:00:00Z")
    private val to = from.plus(Duration.ofHours(2))

    private fun at(minutes: Long): Instant = from.plus(Duration.ofMinutes(minutes))

    private fun event(
        minutes: Long,
        kind: Kind,
        app: String = "maps",
        screen: String? = "Main",
    ) = UsageEvent(at(minutes).toEpochMilli(), app, screen, kind)

    private fun resumed(
        minutes: Long,
        app: String = "maps",
        screen: String = "Main",
    ) = event(minutes, Kind.Resumed, app, screen)

    private fun paused(
        minutes: Long,
        app: String = "maps",
        screen: String = "Main",
    ) = event(minutes, Kind.Paused, app, screen)

    private fun system(
        minutes: Long,
        kind: Kind,
    ) = event(minutes, kind, "android", null)

    private fun use(
        vararg events: UsageEvent,
        ignore: Set<String> = setOf("pixelbuddy"),
        to: Instant = this.to,
    ) = PhoneUse.of(events.asSequence(), ignore, from, to)

    private fun span(
        start: Long,
        end: Long,
    ) = UseSpan(at(start), at(end))

    @Test
    fun `stretches of different apps merge, split screen counts once`() {
        val use = use(resumed(0), resumed(5, "chat"), paused(10), paused(20, "chat"), resumed(30), paused(40))

        assertEquals(listOf(span(0, 20), span(30, 40)), use.spans)
        assertEquals(Duration.ofMinutes(30), use.inApps(from))
        // One right after the other is one stretch too.
        assertEquals(listOf(span(0, 20)), use(resumed(0), paused(10), resumed(10, "chat"), paused(20, "chat")).spans)
    }

    @Test
    fun `PixelBuddy itself never counts`() {
        val use = use(resumed(0, "pixelbuddy"), paused(30, "pixelbuddy"), resumed(30), paused(35))

        assertEquals(listOf(span(30, 35)), use.spans)
    }

    @Test
    fun `two screens of one app count once, until the last one leaves`() {
        val use = use(resumed(0), resumed(5, screen = "Map"), paused(10), paused(15, screen = "Map"))

        assertEquals(listOf(span(0, 15)), use.spans)
    }

    @Test
    fun `an app that opens the same kind of screen again counts on past the first one's late stop`() {
        fun stopped(minutes: Long) = UsageEvent(at(minutes).plusSeconds(1).toEpochMilli(), "maps", "Main", Kind.Stopped)

        assertEquals(listOf(span(0, 31)), use(resumed(0), paused(1), resumed(1), stopped(1), paused(31)).spans)
        // And back again: this time the second one's stop is late.
        assertEquals(
            listOf(span(0, 9)),
            use(resumed(0), paused(1), resumed(1), stopped(1), paused(2), resumed(2), stopped(2), paused(9)).spans,
        )
    }

    @Test
    fun `an app open at the start counts from the start, but not after the screen went off`() {
        assertEquals(listOf(span(0, 12)), use(paused(12)).spans)
        // Its stop after the pause doesn't count it again.
        assertEquals(listOf(span(0, 12)), use(paused(12), paused(13)).spans)

        assertEquals(emptyList(), use(system(5, Kind.ScreenOff), paused(12)).spans)
    }

    @Test
    fun `the screen going off ends every app`() {
        val use = use(resumed(0), resumed(3, "chat"), system(7, Kind.ScreenOff), paused(8), paused(8, "chat"))

        assertEquals(listOf(span(0, 7)), use.spans)
        // Once it is on again, an app that comes to the front counts anew.
        assertEquals(
            listOf(span(0, 7), span(20, 25)),
            use(resumed(0), system(7, Kind.ScreenOff), paused(8), resumed(20), paused(25)).spans,
        )
    }

    @Test
    fun `a shutdown ends everything, the time until the startup doesn't count`() {
        val use = use(resumed(0), system(10, Kind.Shutdown), system(60, Kind.Startup), paused(70))

        // Seen before, its pause after the restart is the end of a stretch it never began again.
        assertEquals(listOf(span(0, 10)), use.spans)
        // One first seen after the restart was open since it.
        assertEquals(listOf(span(60, 70)), use(system(60, Kind.Startup), paused(70)).spans)
        // A startup without a shutdown cuts the app off without counting the unknown time.
        assertEquals(emptyList(), use(resumed(0), system(60, Kind.Startup)).spans)
    }

    @Test
    fun `an app still open counts until the end`() {
        assertEquals(listOf(span(100, 120)), use(resumed(100)).spans)
        assertEquals(Duration.ofMinutes(20), use(resumed(100)).inApps(from))
    }

    @Test
    fun `unlocks are counted in the window only`() {
        val use =
            use(
                system(-5, Kind.Unlocked),
                system(1, Kind.Unlocked),
                system(50, Kind.Unlocked),
                system(119, Kind.Unlocked),
                system(130, Kind.Unlocked),
            )

        assertEquals(listOf(at(1), at(50), at(119)), use.unlocks)
        assertEquals(3, use.unlocksBetween(from))
        assertEquals(2, use.unlocksBetween(at(50)))
        assertEquals(1, use.unlocksBetween(at(0), at(49)))
        // Unlocks alone are no time in apps.
        assertEquals(emptyList(), use.spans)
    }

    @Test
    fun `the time in apps is cut to the window asked for`() {
        val use = use(resumed(10), paused(40))

        assertEquals(Duration.ofMinutes(10), use.inApps(at(20), at(30)))
        assertEquals(Duration.ofMinutes(10), use.inApps(at(30), at(60)))
        assertEquals(Duration.ofMinutes(5), use.inApps(at(0), at(15)))
        assertEquals(Duration.ZERO, use.inApps(at(50), at(60)))
        assertEquals(Duration.ZERO, use.inApps(at(30), at(20)))
    }

    @Test
    fun `a clock set back never gives negative time`() {
        // Out of order, and before the window.
        val use = use(resumed(30), paused(20), resumed(-50, "chat"), paused(-40, "chat"), resumed(-10), paused(5))

        assertEquals(listOf(span(0, 5)), use.spans)
        assertEquals(Duration.ofMinutes(5), use.inApps(from))
        // An empty or reversed window reads nothing.
        assertEquals(PhoneUse(from, from), use(resumed(0), to = from))
        assertEquals(Duration.ZERO, use(resumed(0), to = from.minusSeconds(60)).inApps(from))
    }
}

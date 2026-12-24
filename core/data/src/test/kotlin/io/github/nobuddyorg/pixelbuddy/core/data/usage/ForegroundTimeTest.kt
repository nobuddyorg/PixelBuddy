package io.github.nobuddyorg.pixelbuddy.core.data.usage

import io.github.nobuddyorg.pixelbuddy.core.data.usage.UsageEvent.Kind
import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals

/** Today's time in the foreground from Android's usage events (#97). */
class ForegroundTimeTest {
    private val midnight = Instant.parse("2026-11-28T23:00:00Z")
    private val now = midnight.plus(Duration.ofHours(10))

    private fun at(minutes: Long) = midnight.plus(Duration.ofMinutes(minutes)).toEpochMilli()

    private fun resumed(
        minutes: Long,
        app: String = "maps",
        screen: String = "Main",
    ) = UsageEvent(at(minutes), app, screen, Kind.Resumed)

    private fun paused(
        minutes: Long,
        app: String = "maps",
        screen: String = "Main",
    ) = UsageEvent(at(minutes), app, screen, Kind.Paused)

    /** A screen's stop, which Android reports [seconds] after the full minute. */
    private fun stopped(
        minutes: Long,
        seconds: Long = 1,
        screen: String = "Main",
    ) = UsageEvent(at(minutes) + seconds * 1000, "maps", screen, Kind.Stopped)

    private fun time(
        vararg events: UsageEvent,
        packages: Set<String> = setOf("maps", "chat"),
        to: Instant = now,
    ) = foregroundTime(events.asSequence(), packages, midnight, to)

    private fun minutes(vararg pairs: Pair<String, Long>) = pairs.associate { (app, m) -> app to Duration.ofMinutes(m) }

    @Test
    fun `the times from coming to the front to leaving it add up per app`() {
        val used =
            time(
                resumed(60),
                paused(70),
                resumed(75, "chat"),
                paused(80, "chat"),
                resumed(120),
                paused(125),
            )

        assertEquals(minutes("maps" to 15, "chat" to 5), used)
    }

    @Test
    fun `an app open at midnight counts from midnight`() {
        assertEquals(minutes("maps" to 20), time(paused(20)))
        // Its stop after the pause doesn't count it twice.
        assertEquals(minutes("maps" to 20), time(paused(20), UsageEvent(at(21), "maps", "Main", Kind.Paused)))
        assertEquals(minutes("maps" to 20), time(paused(20), stopped(20)))
    }

    @Test
    fun `an app still open counts until now`() {
        assertEquals(minutes("maps" to 600 - 590), time(resumed(590)))
        assertEquals(minutes("maps" to 30), time(resumed(10), to = midnight.plus(Duration.ofMinutes(40))))
    }

    @Test
    fun `two screens of one app at the front count once`() {
        val used =
            time(
                resumed(10, screen = "Main"),
                resumed(12, screen = "Video"),
                paused(20, screen = "Main"),
                paused(30, screen = "Video"),
            )

        assertEquals(minutes("maps" to 20), used)
        // Moving from one screen to the next leaves no gap worth counting.
        assertEquals(
            minutes("maps" to 20),
            time(resumed(10), paused(15), resumed(15, screen = "Route"), paused(30, screen = "Route")),
        )
    }

    @Test
    fun `an app that opens the same kind of screen again counts on past the first one's late stop`() {
        // A post opened from a post: Android names both by the same class.
        assertEquals(minutes("maps" to 31), time(resumed(0), paused(1), resumed(1), stopped(1), paused(31)))
        // And back again: this time the second one's stop is late.
        assertEquals(
            minutes("maps" to 9),
            time(resumed(0), paused(1), resumed(1), stopped(1), paused(2), resumed(2), stopped(2), paused(9)),
        )
        // Other screens stop late too, and end nothing.
        assertEquals(
            minutes("maps" to 9),
            time(resumed(0), paused(1), resumed(1, screen = "Route"), stopped(1), paused(9, screen = "Route")),
        )
    }

    @Test
    fun `an app that died at the front counts until its stop`() {
        assertEquals(minutes("maps" to 5), time(resumed(0), stopped(5, seconds = 0)))
        // Paused by a dialog before, without a stop, then resumed: the stop later is its own.
        assertEquals(minutes("maps" to 8), time(resumed(0), paused(2), resumed(2), stopped(8, seconds = 0)))
        // Up to half a minute after it was resumed the stop could be another screen's.
        assertEquals(
            Duration.ofMinutes(2).plusSeconds(31),
            time(resumed(0), paused(2), resumed(2), stopped(2, seconds = 31))["maps"],
        )
        assertEquals(minutes("maps" to 9), time(resumed(0), paused(2), resumed(2), stopped(2, seconds = 30), paused(9)))
    }

    @Test
    fun `a shutdown ends every open app there`() {
        val used =
            time(
                resumed(10),
                resumed(20, "chat"),
                UsageEvent(at(30), "android", null, Kind.Shutdown),
                UsageEvent(at(300), "android", null, Kind.Startup),
                resumed(400),
                paused(410),
            )

        assertEquals(minutes("maps" to 30, "chat" to 10), used)
    }

    @Test
    fun `after a startup without a shutdown the night doesn't count`() {
        // The battery ran out with Maps open: its time ends with its last event.
        val used =
            time(
                resumed(10),
                UsageEvent(at(400), "android", null, Kind.Startup),
                paused(405, "chat"),
                resumed(420),
                paused(425),
            )

        // Chat's pause after the startup counts from the startup, not from midnight.
        assertEquals(minutes("maps" to 5, "chat" to 5), used)
    }

    @Test
    fun `the calm world's events change nothing for the limits (#101)`() {
        // The time limits never ask for them: the apps at the front pause with the screen anyway.
        val used =
            time(
                UsageEvent(at(9), "android", null, Kind.Unlocked),
                resumed(10),
                UsageEvent(at(15), "android", null, Kind.ScreenOff),
                paused(20),
            )

        assertEquals(minutes("maps" to 10), used)
    }

    @Test
    fun `other apps and apps not used today are left out`() {
        val used = time(resumed(10, "game"), paused(50, "game"), resumed(60), paused(61), packages = setOf("maps", "x"))

        assertEquals(minutes("maps" to 1), used)
        assertEquals(emptyMap(), time())
        // A pause of a screen that never came to the front changes nothing.
        assertEquals(minutes("maps" to 5), time(resumed(10), paused(15), paused(16, screen = "Other")))
    }

    @Test
    fun `clock changes never give negative time, and nothing counts outside the day`() {
        val used =
            time(
                // Before midnight, set back, and past now.
                UsageEvent(at(-30), "maps", "Main", Kind.Resumed),
                UsageEvent(at(10), "maps", "Main", Kind.Paused),
                resumed(100, "chat"),
                paused(90, "chat"),
                resumed(590),
                paused(700),
            )

        assertEquals(minutes("maps" to 10 + 10), used)
        assertEquals(emptyMap(), foregroundTime(sequenceOf(resumed(1)), setOf("maps"), midnight, midnight))
    }
}

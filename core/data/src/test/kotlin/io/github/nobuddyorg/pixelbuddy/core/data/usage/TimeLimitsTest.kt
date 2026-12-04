package io.github.nobuddyorg.pixelbuddy.core.data.usage

import app.cash.turbine.test
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppLimit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TimeLimitSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The day and the limits (#97): when today starts, where an app stands, when home reads again. */
class TimeLimitsTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val maps = AppKey("pkg.maps", "pkg.maps.Main", 0)
    private val chat = AppKey("pkg.chat", "pkg.chat.Main", 0)

    // The day

    @Test
    fun `today starts at local midnight, also on the days the clocks change`() {
        assertEquals(
            Instant.parse("2026-11-28T23:00:00Z"),
            startOfDay(Instant.parse("2026-11-29T10:15:00Z"), berlin),
        )
        // Clocks forward on 29 March, back on 25 October: midnight itself is there on both days.
        assertEquals(Instant.parse("2026-03-28T23:00:00Z"), startOfDay(Instant.parse("2026-03-29T12:00:00Z"), berlin))
        assertEquals(Instant.parse("2026-10-24T22:00:00Z"), startOfDay(Instant.parse("2026-10-25T12:00:00Z"), berlin))
        // Just before midnight it is still the old day.
        assertEquals(Instant.parse("2026-11-27T23:00:00Z"), startOfDay(Instant.parse("2026-11-28T22:59:59Z"), berlin))
    }

    @Test
    fun `where a clock change skips midnight, the day starts at its first hour`() {
        // Chile goes from 0:00 to 1:00 on 6 September 2026: the day starts at 1:00, which is 4:00 UTC.
        val santiago = ZoneId.of("America/Santiago")

        assertEquals(Instant.parse("2026-09-06T04:00:00Z"), startOfDay(Instant.parse("2026-09-06T12:00:00Z"), santiago))
    }

    @Test
    fun `the next day comes after 24 hours, 23 or 25 on the days the clocks change, and never at once`() {
        assertEquals(Duration.ofHours(24), untilNextDay(Instant.parse("2026-11-28T23:00:00Z"), berlin))
        assertEquals(Duration.ofHours(23), untilNextDay(Instant.parse("2026-03-28T23:00:00Z"), berlin))
        assertEquals(Duration.ofHours(25), untilNextDay(Instant.parse("2026-10-24T22:00:00Z"), berlin))
        assertEquals(Duration.ofMinutes(30), untilNextDay(Instant.parse("2026-11-29T22:30:00Z"), berlin))
        assertEquals(Duration.ofSeconds(1), untilNextDay(Instant.parse("2026-11-29T22:59:59.999Z"), berlin))
    }

    // Where an app stands

    private fun state(
        usedMinutes: Long,
        limitMinutes: Long = 40,
    ) = LimitState(Duration.ofMinutes(usedMinutes), Duration.ofMinutes(limitMinutes))

    @Test
    fun `the last quarter is near the limit, used up at it, and what is left drains with the time`() {
        assertEquals(1f, state(0).left)
        assertEquals(0.5f, state(20).left)
        assertEquals(0f, state(60).left)
        assertFalse(state(29).low)
        assertTrue(state(30).low)
        assertFalse(state(39).reached)
        assertTrue(state(40).reached)
        assertTrue(state(90).reached)
    }

    @Test
    fun `what is left goes from all to nothing, never below`() {
        assertEquals(1f, state(0).left)
        assertEquals(0.25f, state(30).left)
        assertEquals(0f, state(40).left)
        assertEquals(0f, state(90).left)
        assertEquals(Duration.ofMinutes(10), state(30).remaining)
        assertEquals(Duration.ZERO, state(90).remaining)
        assertEquals(0f, LimitState(Duration.ZERO, Duration.ZERO).left)
    }

    @Test
    fun `every app with a limit gets its state, an app not used today has used nothing`() {
        val settings = TimeLimitSettings(enabled = true, limits = listOf(AppLimit(maps, 30), AppLimit(chat, 60)))

        val states = settings.states(mapOf("pkg.maps" to Duration.ofMinutes(20), "pkg.other" to Duration.ofHours(1)))

        assertEquals(
            mapOf(
                maps to LimitState(Duration.ofMinutes(20), Duration.ofMinutes(30)),
                chat to LimitState(Duration.ZERO, Duration.ofMinutes(60)),
            ),
            states,
        )
    }

    @Test
    fun `while time limits are off no app has a state`() {
        val settings = TimeLimitSettings(enabled = false, limits = listOf(AppLimit(maps, 30)))

        assertEquals(emptyMap(), settings.states(mapOf("pkg.maps" to Duration.ofHours(2))))
    }

    @Test
    fun `limits from a damaged file stay between a minute and a day, and the first one counts`() {
        assertEquals(Duration.ofMinutes(1), AppLimit(maps, 0).limit)
        assertEquals(Duration.ofMinutes(1), AppLimit(maps, -5).limit)
        assertEquals(Duration.ofHours(24), AppLimit(maps, 10_000).limit)
        val twice = TimeLimitSettings(enabled = true, limits = listOf(AppLimit(maps, 30), AppLimit(maps, 90)))
        assertEquals(Duration.ofMinutes(30), twice.states(emptyMap()).getValue(maps).limit)
    }

    @Test
    fun `asking is the default reaction at the limit`() {
        assertEquals(LimitAction.Ask, TimeLimitSettings().atLimit)
        assertFalse(TimeLimitSettings().enabled)
    }

    // When home reads again

    @Test
    fun `home reads at once, at every midnight and whenever the time or zone is set`() =
        runTest {
            // The phone's clock, moved along with the test's.
            var clock = Instant.parse("2026-11-29T21:00:00Z")
            var zone = berlin
            val changes = MutableSharedFlow<Unit>()
            val ticks = todayTicks(changes, now = { clock }, zone = { zone })

            ticks.test {
                awaitItem()
                // Two hours to midnight in Berlin.
                delay(Duration.ofHours(2).toMillis() - 1)
                expectNoEvents()
                clock = clock.plus(Duration.ofHours(2))
                delay(2)
                awaitItem()
                // And the next one a day later.
                clock = clock.plus(Duration.ofHours(24))
                delay(Duration.ofHours(24).toMillis())
                awaitItem()
                // A flight to New York: read now, and next at New York's midnight, six hours after Berlin's.
                zone = ZoneId.of("America/New_York")
                changes.emit(Unit)
                awaitItem()
                delay(Duration.ofHours(6).toMillis() - 1)
                expectNoEvents()
                clock = clock.plus(Duration.ofHours(6))
                delay(2)
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
        }
}

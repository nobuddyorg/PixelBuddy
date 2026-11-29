package io.github.nobuddyorg.pixelbuddy.core.data.sky

import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.math.abs
import kotlin.math.min
import kotlin.test.assertTrue

class MoonPhaseTest {
    /** How far [phase] is from [target] around the cycle, 0 to 0.5. */
    private fun distance(
        phase: Double,
        target: Double,
    ): Double = abs(phase - target).let { min(it, 1 - it) }

    // Reference times: the moon phases of 2026 in UTC (timeanddate.com).

    @Test
    fun `the new moons of 2026 are within a day`() {
        listOf(
            "2026-01-18T19:52:00Z",
            "2026-02-17T12:01:00Z",
            "2026-03-19T01:23:00Z",
            "2026-04-17T11:51:00Z",
            "2026-05-16T20:01:00Z",
            "2026-06-15T02:54:00Z",
            "2026-07-14T09:43:00Z",
            "2026-08-12T17:36:00Z",
            "2026-09-11T03:27:00Z",
            "2026-10-10T15:50:00Z",
            "2026-11-09T07:02:00Z",
            "2026-12-09T00:51:00Z",
        ).forEach {
            val phase = MoonPhase.at(Instant.parse(it))
            assertTrue(distance(phase, 0.0) <= DAY, "new moon $it: phase $phase")
        }
    }

    @Test
    fun `the full moons of 2026 are within a day`() {
        listOf(
            "2026-01-03T10:02:00Z",
            "2026-02-01T22:09:00Z",
            "2026-03-03T11:37:00Z",
            "2026-04-02T02:11:00Z",
            "2026-05-01T17:23:00Z",
            "2026-05-31T08:45:00Z",
            "2026-06-29T23:56:00Z",
            "2026-07-29T14:35:00Z",
            "2026-08-28T04:18:00Z",
            "2026-09-26T16:49:00Z",
            "2026-10-26T04:11:00Z",
            "2026-11-24T14:53:00Z",
            "2026-12-24T01:28:00Z",
        ).forEach {
            val phase = MoonPhase.at(Instant.parse(it))
            assertTrue(distance(phase, 0.5) <= DAY, "full moon $it: phase $phase")
        }
    }

    @Test
    fun `the phase grows through a month and stays in 0 until 1`() {
        // From a day after the new moon of 9 November 2026 to a day before the next one.
        val start = Instant.parse("2026-11-10T12:00:00Z")
        val phases = (0 until 28).map { MoonPhase.at(start.plus(Duration.ofDays(it.toLong()))) }

        assertTrue(phases.all { it >= 0 && it < 1 }, phases.toString())
        assertTrue(phases.zipWithNext().all { (a, b) -> b > a }, phases.toString())
        // Also before the reference new moon.
        assertTrue(MoonPhase.at(Instant.parse("1999-12-24T00:00:00Z")) in 0.0..1.0)
    }

    private companion object {
        /** A day of the moon's cycle. */
        const val DAY = 1 / MoonPhase.SYNODIC_MONTH_DAYS
    }
}

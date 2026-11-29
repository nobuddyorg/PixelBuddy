package io.github.nobuddyorg.pixelbuddy.core.data.sky

import java.time.Duration
import java.time.Instant

/**
 * The moon's phase for the moving sky (#81), offline from the time like [SunPosition]: 0 is the new moon, 0.25 the
 * first quarter, 0.5 the full moon and 0.75 the last quarter. It counts mean synodic months from the new moon of
 * 6 January 2000; the real moon is within about a day of that, close enough for a moon of a few pixels.
 */
object MoonPhase {
    /** Days from one new moon to the next, on average. */
    const val SYNODIC_MONTH_DAYS: Double = 29.530588853

    /** The phase at [time], 0 until 1. */
    fun at(time: Instant): Double {
        val days = Duration.between(NEW_MOON, time).toMillis() / MILLIS_PER_DAY
        return (days / SYNODIC_MONTH_DAYS).mod(1.0)
    }

    private val NEW_MOON: Instant = Instant.parse("2000-01-06T18:14:00Z")
    private const val MILLIS_PER_DAY = 86_400_000.0
}

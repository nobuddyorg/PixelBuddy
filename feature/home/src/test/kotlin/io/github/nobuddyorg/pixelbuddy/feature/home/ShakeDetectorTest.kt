package io.github.nobuddyorg.pixelbuddy.feature.home

import org.junit.Test
import kotlin.test.assertEquals

class ShakeDetectorTest {
    private val g = 9.81f
    private val ms = 1_000_000L

    /** Readings every 20 ms from [startMs] for [lengthMs], [force] times gravity along x, else resting on a table. */
    private fun ShakeDetector.feed(
        vararg jolts: Pair<Long, Long>,
        force: Float = 3f,
    ): Int {
        var shakes = 0
        val until = jolts.maxOf { it.first + it.second } + 200
        for (t in 0..until step 20) {
            val jolt = jolts.any { (start, length) -> t in start until start + length }
            val x = if (jolt) force * g else 0f
            if (onReading(t * ms, x, 0f, if (jolt) 0f else g)) shakes++
        }
        return shakes
    }

    @Test
    fun `three jolts within a second are a shake`() {
        assertEquals(1, ShakeDetector().feed(0L to 60L, 300L to 60L, 600L to 60L))
    }

    @Test
    fun `resting, walking about or a slow wobble is no shake`() {
        assertEquals(0, ShakeDetector().feed(0L to 60L, 300L to 60L, 600L to 60L, force = 1.5f))
        // Two jolts and a third too late.
        assertEquals(0, ShakeDetector().feed(0L to 60L, 600L to 60L, 1_400L to 60L))
    }

    @Test
    fun `one long jolt counts once, not as a shake`() {
        assertEquals(0, ShakeDetector().feed(0L to 90L))
    }

    @Test
    fun `shaking on, the next shake counts only after a quiet while`() {
        val jolts = (0 until 16).map { it * 250L to 60L }.toTypedArray()
        // 4 s of jolts: one shake at once, the next one after the quiet 2 s.
        assertEquals(2, ShakeDetector().feed(*jolts))
    }
}

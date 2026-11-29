package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.unit.dp
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RailTest {
    private val entries = Rail.entries(setOf("A", "B", "M", "S", "#"))

    @Test
    fun `the rail has favorites, A to Z and other`() {
        assertEquals(28, Rail.KEYS.size)
        assertEquals(listOf("★", "A", "B"), Rail.KEYS.take(3))
        assertEquals(listOf("Z", "#"), Rail.KEYS.takeLast(2))
    }

    @Test
    fun `only letters with apps are active, favorites always`() {
        assertEquals(listOf("★", "A", "B", "M", "S", "#"), entries.filter { it.active }.map { it.key })
    }

    @Test
    fun `positions map to equal cells and are clamped`() {
        // 28 cells of 10 px.
        assertEquals(0, Rail.indexAt(0f, 280f, 28))
        assertEquals(0, Rail.indexAt(9.9f, 280f, 28))
        assertEquals(1, Rail.indexAt(10f, 280f, 28))
        assertEquals(19, Rail.indexAt(195f, 280f, 28))
        assertEquals(27, Rail.indexAt(279f, 280f, 28))
        assertEquals(0, Rail.indexAt(-50f, 280f, 28))
        assertEquals(27, Rail.indexAt(5000f, 280f, 28))
        assertEquals(0, Rail.indexAt(10f, 0f, 28))
        assertEquals(0, Rail.indexAt(10f, 280f, 0))
    }

    @Test
    fun `inactive letters are skipped to the nearest active one`() {
        fun key(letter: String) = entries[Rail.nearestActive(Rail.KEYS.indexOf(letter), entries)!!].key

        assertEquals("S", key("S"))
        assertEquals("S", key("R"))
        assertEquals("S", key("T"))
        assertEquals("M", key("N"))
        // P is 3 from M and 3 from S: the one above wins.
        assertEquals("M", key("P"))
        assertEquals("#", key("Y"))
        assertEquals("B", key("C"))
    }

    @Test
    fun `without any active entry nothing is selected`() {
        val none = Rail.KEYS.map { RailEntry(it, active = false) }

        assertNull(Rail.nearestActive(5, none))
        assertNull(Rail.nearestActive(0, emptyList()))
    }

    @Test
    fun `the wave is stepped and flat with reduced motion`() {
        assertEquals(2f, Rail.waveScale(0))
        assertEquals(1.5f, Rail.waveScale(1))
        assertEquals(1.5f, Rail.waveScale(-1))
        assertEquals(1.25f, Rail.waveScale(-2))
        assertEquals(1f, Rail.waveScale(3))
        assertEquals(1f, Rail.waveScale(-20))
        assertTrue((-10..10).all { Rail.waveScale(it, reducedMotion = true) == 1f })
    }

    @Test
    fun `wherever the finger is, only the selected letter is at the largest size`() {
        // 28 cells of 10 px; the finger at every tenth of a cell, also on letters without apps (#113).
        (0 until 2800).map { it / 10f }.forEach { y ->
            val selected = Rail.nearestActive(Rail.indexAt(y, 280f, entries.size), entries)!!
            val scales = entries.indices.map { Rail.waveScale(it - selected) }

            assertEquals(1, scales.count { it == scales.max() }, "at $y: $scales")
            assertEquals(selected, scales.indexOf(scales.max()), "at $y")
            // Its neighbours step down from it, the same above and below.
            if (selected in 2 until entries.size - 2) {
                assertEquals(scales[selected - 1], scales[selected + 1])
                assertTrue(scales[selected - 2] < scales[selected - 1])
            }
        }
    }

    @Test
    fun `the letters reach half into the back strip, never closer than 4 dp to the edge`() {
        // 3-button navigation: no strip, the letters 4 dp from the edge as before.
        assertEquals(4.dp, Rail.lettersInset(0.dp))
        assertEquals(4.dp, Rail.lettersInset(20.dp))
        // Gesture navigation: the letters' centres on the strip's inner edge, 20 dp closer to the edge than beside it.
        assertEquals(10.dp, Rail.lettersInset(30.dp))
        assertEquals(28.dp, Rail.lettersInset(48.dp))
        assertEquals(Rail.WIDTH / 2, 48.dp - Rail.lettersInset(48.dp))
    }

    @Test
    fun `the rail bends towards the finger in a smooth curve of whole steps`() {
        assertEquals(60f, Rail.bend(0f, pull = 60f, step = 2f))
        // Less further away, the same above and below, nothing from BEND_CELLS on.
        val curve = (0..6).map { Rail.bend(it.toFloat(), pull = 60f, step = 2f) }
        assertEquals(curve.sortedDescending(), curve)
        assertEquals(curve, (0..6).map { Rail.bend(-it.toFloat(), pull = 60f, step = 2f) })
        assertEquals(0f, Rail.bend(Rail.BEND_CELLS, pull = 60f, step = 2f))
        assertTrue(curve.all { it % 2f == 0f })
        // No pull, no bend; without a step it isn't rounded.
        assertEquals(0f, Rail.bend(0f, pull = 0f, step = 2f))
        assertEquals(45f, Rail.bend(2f, pull = 60f, step = 0f), 0.01f)
    }

    @Test
    fun `a touch beside the letters is a scrub once it moves up or down, sideways goes to Back`() {
        fun move(
            dx: Float,
            dy: Float,
        ) = Rail.edgeMove(dx, dy, slop = 8f)

        // Within the slop it hasn't decided.
        assertNull(move(0f, 5f))
        assertNull(move(3f, 3f))
        assertNull(move(-8f, 8f))
        assertEquals(EdgeMove.Scrub, move(0f, 9f))
        assertEquals(EdgeMove.Scrub, move(0f, -9f))
        assertEquals(EdgeMove.Sideways, move(9f, 0f))
        assertEquals(EdgeMove.Sideways, move(-9f, 3f))
        assertEquals(EdgeMove.Sideways, move(-20f, 12f))
        // A tie counts as up or down: the rail wins it.
        assertEquals(EdgeMove.Scrub, move(9f, 9f))
        assertEquals(EdgeMove.Scrub, move(-12f, -20f))
    }
}

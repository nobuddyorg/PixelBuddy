package io.github.nobuddyorg.pixelbuddy.feature.home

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
        assertEquals(2f, Rail.waveScale(0f))
        assertEquals(2f, Rail.waveScale(-0.9f))
        assertEquals(1.5f, Rail.waveScale(1.2f))
        assertEquals(1.25f, Rail.waveScale(-2.5f))
        assertEquals(1f, Rail.waveScale(3f))
        assertTrue((-10..10).all { Rail.waveScale(it / 2f, reducedMotion = true) == 1f })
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

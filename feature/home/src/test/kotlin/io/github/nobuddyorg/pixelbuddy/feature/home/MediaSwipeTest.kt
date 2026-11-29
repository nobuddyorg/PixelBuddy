package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.unit.Velocity
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MediaSwipeTest {
    private val width = 900f
    private val fast = 1500f

    private fun stops(
        offset: Float,
        x: Float,
        y: Float = 0f,
    ) = MediaSwipe.stops(offset, Velocity(x, y), width = width, minVelocity = fast)

    @Test
    fun `past a third of the width either way the swipe stops the player, short of it not`() {
        assertTrue(stops(offset = -301f, x = 0f))
        assertTrue(stops(offset = 301f, x = 0f))
        assertFalse(stops(offset = -299f, x = 0f))
        assertFalse(stops(offset = 299f, x = 0f))
        assertFalse(stops(offset = 0f, x = 0f))
        // Drifting back slowly is still a swipe aside.
        assertTrue(stops(offset = -400f, x = 1000f))
        assertTrue(stops(offset = 400f, x = -1000f))
    }

    @Test
    fun `a quick flick stops too, but only in the direction it was dragged`() {
        assertTrue(stops(offset = -60f, x = -2000f))
        assertTrue(stops(offset = 60f, x = 2000f))
        // Dragged out and flicked back: the finger changed its mind.
        assertFalse(stops(offset = -60f, x = 2000f))
        assertFalse(stops(offset = 60f, x = -2000f))
        // Too slow.
        assertFalse(stops(offset = -60f, x = -1000f))
        assertFalse(stops(offset = 0f, x = -2000f))
    }

    @Test
    fun `flicked back, it doesn't stop even past the threshold`() {
        assertFalse(stops(offset = -400f, x = 2000f))
        assertFalse(stops(offset = 400f, x = -2000f))
        assertFalse(stops(offset = -900f, x = 2000f, y = 3000f))
    }

    @Test
    fun `a flick more up or down than sideways doesn't stop, short of the threshold`() {
        assertFalse(stops(offset = 60f, x = 2000f, y = -3000f))
        assertFalse(stops(offset = -60f, x = -2000f, y = 3000f))
        assertTrue(stops(offset = 60f, x = 2000f, y = -1000f))
        // Past the threshold the distance decides.
        assertTrue(stops(offset = 400f, x = 2000f, y = -3000f))
    }

    @Test
    fun `the row fades as it moves aside, half gone at the threshold`() {
        assertEquals(1f, MediaSwipe.alpha(0f, width))
        assertEquals(0.5f, MediaSwipe.alpha(-300f, width), 0.0001f)
        assertEquals(0.5f, MediaSwipe.alpha(300f, width), 0.0001f)
        assertEquals(0f, MediaSwipe.alpha(-600f, width))
        assertEquals(0f, MediaSwipe.alpha(-2000f, width))
        // Not measured yet: fully there.
        assertEquals(1f, MediaSwipe.alpha(100f, 0f))
    }
}

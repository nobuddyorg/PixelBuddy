package io.github.nobuddyorg.pixelbuddy.feature.home

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MediaSwipeTest {
    private val width = 900f
    private val fast = 1500f

    @Test
    fun `past a third of the width either way the swipe stops the player, short of it not`() {
        assertTrue(MediaSwipe.stops(offset = -301f, velocity = 0f, width = width, minVelocity = fast))
        assertTrue(MediaSwipe.stops(offset = 301f, velocity = 0f, width = width, minVelocity = fast))
        assertFalse(MediaSwipe.stops(offset = -299f, velocity = 0f, width = width, minVelocity = fast))
        assertFalse(MediaSwipe.stops(offset = 299f, velocity = 0f, width = width, minVelocity = fast))
        assertFalse(MediaSwipe.stops(offset = 0f, velocity = 0f, width = width, minVelocity = fast))
    }

    @Test
    fun `a quick flick stops too, but only in the direction it was dragged`() {
        assertTrue(MediaSwipe.stops(offset = -60f, velocity = -2000f, width = width, minVelocity = fast))
        assertTrue(MediaSwipe.stops(offset = 60f, velocity = 2000f, width = width, minVelocity = fast))
        // Dragged out and flicked back: the finger changed its mind.
        assertFalse(MediaSwipe.stops(offset = -60f, velocity = 2000f, width = width, minVelocity = fast))
        assertFalse(MediaSwipe.stops(offset = 60f, velocity = -2000f, width = width, minVelocity = fast))
        // Too slow.
        assertFalse(MediaSwipe.stops(offset = -60f, velocity = -1000f, width = width, minVelocity = fast))
        assertFalse(MediaSwipe.stops(offset = 0f, velocity = -2000f, width = width, minVelocity = fast))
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

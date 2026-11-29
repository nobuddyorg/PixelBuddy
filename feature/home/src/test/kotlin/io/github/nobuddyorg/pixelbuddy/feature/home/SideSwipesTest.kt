package io.github.nobuddyorg.pixelbuddy.feature.home

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SideSwipesTest {
    private val threshold = 100f
    private val quick = 1500f

    private fun end(
        distance: Float,
        velocity: Float = 0f,
    ) = SideSwipes.end(distance, velocity, threshold, quick)

    @Test
    fun `a swipe past the distance acts on its side`() {
        assertEquals(SideSwipe.Left, end(-150f))
        assertEquals(SideSwipe.Right, end(150f))
    }

    @Test
    fun `a short swipe does nothing unless it is flicked the same way`() {
        assertEquals(SideSwipe.None, end(-50f))
        assertEquals(SideSwipe.None, end(50f, velocity = 400f))
        assertEquals(SideSwipe.Left, end(-50f, velocity = -2000f))
        assertEquals(SideSwipe.Right, end(50f, velocity = 2000f))
        // Flicked back: nothing.
        assertEquals(SideSwipe.None, end(50f, velocity = -2000f))
    }

    @Test
    fun `swipes from the strips by the screen edges are Back's`() {
        assertTrue(SideSwipes.fromEdge(x = 10f, width = 1000f, left = 30f, right = 30f))
        assertTrue(SideSwipes.fromEdge(x = 990f, width = 1000f, left = 30f, right = 30f))
        assertFalse(SideSwipes.fromEdge(x = 40f, width = 1000f, left = 30f, right = 30f))
        assertFalse(SideSwipes.fromEdge(x = 960f, width = 1000f, left = 30f, right = 30f))
        // Without gesture navigation there are no strips.
        assertFalse(SideSwipes.fromEdge(x = 0f, width = 1000f, left = 0f, right = 0f))
    }
}

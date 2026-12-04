package io.github.nobuddyorg.pixelbuddy.feature.home

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where the pixel pet may walk on home's bottom row (#94). */
class PetLaneTest {
    @Test
    fun `with Search it walks before the label, keeping a gap`() {
        // A 1000 px row, 80 px margins, the label 300 px in its middle: it starts at 350.
        val lane = PetLane.width(row = 1_000, margin = 80, label = 300, gap = 20)

        assertEquals(350 - 20 - 80, lane)
        // From the margin, its far end stays before the label, whatever the sizes.
        listOf(200, 300, 500).forEach { label ->
            listOf(600, 1_000, 2_400).forEach { row ->
                val width = PetLane.width(row, 80, label, 20)
                assertTrue(width == 0 || 80 + width <= (row - label) / 2 - 20, "$row, $label")
            }
        }
    }

    @Test
    fun `without Search the whole row is free, up to the other margin`() {
        assertEquals(1_000 - 2 * 80, PetLane.width(row = 1_000, margin = 80, label = null, gap = 20))
    }

    @Test
    fun `its span is the usual lane from its side, mirrored at the end`() {
        // A 1000 px row, 80 px margins, the label 300 px in its middle: free from 80 to 330 and from 670 to 920.
        assertEquals(PetLane.Span(80, 250), PetLane.span(row = 1_000, margin = 80, label = 300, gap = 20))
        val atEnd = PetLane.span(row = 1_000, margin = 80, label = 300, gap = 20, fromEnd = true)
        assertEquals(PetLane.Span(670, 250), atEnd)
        assertEquals(920, atEnd.end)
        // Without Search, the whole row up to the other margin, from either side.
        listOf(false, true).forEach { fromEnd ->
            assertEquals(PetLane.Span(80, 840), PetLane.span(1_000, 80, null, 20, fromEnd))
        }
    }

    @Test
    fun `edges set by hand replace the usual ends, also across the label`() {
        // Its own start, the usual far end before the label.
        assertEquals(PetLane.Span(20, 310), PetLane.span(1_000, 80, 300, 20, startEdge = 20))
        // From the start right across the row.
        assertEquals(PetLane.Span(0, 1_000), PetLane.span(1_000, 80, 300, 20, startEdge = 0, endEdge = 0))
        // At the end: the edge at the end replaces the margin there.
        assertEquals(PetLane.Span(670, 300), PetLane.span(1_000, 80, 300, 20, fromEnd = true, endEdge = 30))
        // Edges that cross leave no room: never less than nothing.
        assertEquals(0, PetLane.span(1_000, 80, 300, 20, startEdge = 700, endEdge = 400).width)
    }

    @Test
    fun `a lane is never less than nothing`() {
        assertEquals(0, PetLane.width(row = 300, margin = 80, label = 280, gap = 20))
        assertEquals(0, PetLane.width(row = 100, margin = 80, label = null, gap = 20))
    }

    @Test
    fun `it stands only where all of it fits, in whole pixels of its own`() {
        // A 126 px pet of 7 px pixels in a 400 px lane: up to 274 px in, 39 whole pixels.
        assertEquals(39, PetLane.room(lane = 400, pet = 126, pixel = 7))
        assertTrue(39 * 7 + 126 <= 400)
        assertEquals(0, PetLane.room(lane = 100, pet = 126, pixel = 7))
        assertEquals(0, PetLane.room(lane = 0, pet = 126, pixel = 7))
    }

    @Test
    fun `a lane narrower than two pets is no room for a walk`() {
        assertFalse(PetLane.walks(lane = 251, pet = 126))
        assertTrue(PetLane.walks(lane = 252, pet = 126))
        assertFalse(PetLane.walks(lane = 0, pet = 0))
    }
}

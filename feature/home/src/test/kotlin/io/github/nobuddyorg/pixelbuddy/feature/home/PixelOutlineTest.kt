package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PixelOutlineTest {
    // A 48 dp icon at 420 dpi, snapped to its 24 px grid, with a 2 dp line and gap: 5 px each.
    private val icon = Size(120f, 120f)
    private val line = 5f
    private val out = 10f

    /** The cells of a frame, one per line-sized square: where it is drawn. */
    private fun cells(rects: List<Rect>): List<Pair<Int, Int>> =
        rects.flatMap { rect ->
            val columns = (rect.width / line).toInt()
            val rows = (rect.height / line).toInt()
            (0 until columns).flatMap { x ->
                (0 until rows).map { y ->
                    ((rect.left + out) / line).toInt() + x to ((rect.top + out) / line).toInt() + y
                }
            }
        }

    @Test
    fun `a rounded corner is a pixel circle one line thick, the same both ways`() {
        val corner = PixelFrame.corner(8)

        assertEquals(listOf(5..7, 3..4, 2..2, 1..1, 1..1, 0..0, 0..0, 0..0), corner)
        // Mirrored across the diagonal: column by column it is the same as row by row.
        val cells = corner.flatMapIndexed { row, columns -> columns.map { it to row } }.toSet()
        assertEquals(cells, cells.map { (x, y) -> y to x }.toSet())
        // Without gaps: each row touches the one above, also corner to corner.
        corner.zipWithNext { above, below -> assertTrue(below.last >= above.first - 1, "$above, $below") }
    }

    @Test
    fun `a corner of one line is square, and none is no corner`() {
        assertEquals(listOf(0..0), PixelFrame.corner(1))
        assertEquals(emptyList(), PixelFrame.corner(0))
        // Every size makes a closed curve from the top edge to the side.
        (1..20).forEach { size ->
            val corner = PixelFrame.corner(size)
            assertEquals(size - 1, corner.first().last, "size $size")
            assertEquals(0, corner.last().first, "size $size")
        }
    }

    @Test
    fun `the square frame is the plain frame of before`() {
        val rects = PixelFrame.rects(icon, line, out, rounded = false)

        assertEquals(
            listOf(
                Rect(Offset(-10f, -10f), Size(140f, 5f)),
                Rect(Offset(-10f, 125f), Size(140f, 5f)),
                Rect(Offset(-10f, -5f), Size(5f, 130f)),
                Rect(Offset(125f, -5f), Size(5f, 130f)),
            ),
            rects,
        )
    }

    @Test
    fun `the rounded frame runs parallel to the icon's plate, without overlaps and symmetric`() {
        val rects = PixelFrame.rects(icon, line, out, rounded = true)
        val cells = cells(rects)

        // Nothing is drawn twice, so a see-through shadow stays even.
        assertEquals(cells.size, cells.toSet().size)
        // 28 lines wide and high: the same left and right, top and bottom.
        val set = cells.toSet()
        assertEquals(set, set.map { (x, y) -> 27 - x to y }.toSet())
        assertEquals(set, set.map { (x, y) -> x to 27 - y }.toSet())
        // The outer corner is cut off, the middle of each side is straight.
        assertFalse(0 to 0 in set)
        assertTrue(0 to 14 in set && 14 to 0 in set && 27 to 14 in set && 14 to 27 in set)
        // Its corners have the plate's centres: a quarter of the icon (30 px) plus the frame (10 px), 8 lines.
        assertEquals(5 to 0, set.filter { it.second == 0 }.minBy { it.first })
        // Every cell is as far from the plate (a quarter of the icon round) as the straight sides: past the gap,
        // within the frame.
        cells.forEach { (x, y) ->
            val distance = plateDistance(Offset((x + 0.5f) * line - out, (y + 0.5f) * line - out), radius = 30f)
            assertTrue(distance in line..out, "cell $x, $y is $distance px from the plate")
        }
    }

    /** How far [point] is from the icon's plate: a square of [icon] with corners of [radius]. */
    private fun plateDistance(
        point: Offset,
        radius: Float,
    ): Float {
        val nearest =
            Offset(
                point.x.coerceIn(radius, icon.width - radius),
                point.y.coerceIn(
                    radius,
                    icon.height - radius,
                ),
            )
        return (point - nearest).getDistance() - radius
    }

    @Test
    fun `a small or wide frame stays closed`() {
        listOf(Size(36f, 36f), Size(200f, 60f), Size(1f, 1f)).forEach { size ->
            val rects = PixelFrame.rects(size, 2f, 4f, rounded = true)
            assertTrue(rects.all { it.width >= 0f && it.height >= 0f }, "$size: $rects")
            val area = rects.sumOf { (it.width * it.height).toDouble() }
            // At least the four straight sides' worth, never more than the whole frame.
            assertTrue(area > 0.0 && area <= ((size.width + 8) * (size.height + 8)).toDouble(), "$size")
            assertTrue(abs(rects.minOf { it.left } + 4f) < 0.001f, "$size")
        }
    }
}

package io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class RegionsTest {
    private val size = 64
    private val params = OutlineParams(workSize = size)

    /** The weak border of a picture of two halves, [contrast] apart in lightness, with [labels]. */
    private fun weakBorder(
        contrast: Double,
        labels: (x: Int, y: Int) -> Int = { x, _ -> if (x < size / 2) 1 else 2 },
    ): Double {
        val lab =
            arrayOf(
                DoubleArray(size * size) { if (it % size < size / 2) 40.0 else 40.0 + contrast },
                DoubleArray(size * size),
                DoubleArray(size * size),
            )
        return Regions(size, lab, params).weakBorder(IntArray(size * size) { labels(it % size, it / size) })
    }

    @Test
    fun `an icon with strong edges keeps the usual border`() = assertEquals(params.weakBorder, weakBorder(80.0))

    @Test
    fun `little contrast lowers it to half of the strongest edges, but not to noise`() {
        // the gradient beside an edge is half of the edge
        assertEquals(10.0, weakBorder(40.0), 1e-9)
        assertEquals(5.0, weakBorder(20.0), 1e-9)
        assertEquals(4.0, weakBorder(6.0), 1e-9)
    }

    @Test
    fun `borders with the background or too short for a stroke don't lower it`() {
        assertEquals(params.weakBorder, weakBorder(20.0) { x, _ -> if (x < size / 2) 0 else 1 })
        val short =
            weakBorder(20.0) { x, y ->
                if (y >= 10) {
                    0
                } else if (x < size / 2) {
                    1
                } else {
                    2
                }
            }
        assertEquals(params.weakBorder, short)
    }
}

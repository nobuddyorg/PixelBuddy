package io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline

import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.assertEquals

class BackgroundTest {
    private val size = 48
    private val everywhere = BooleanArray(size * size) { true }

    /** Lab planes with the given lightness, without colour. */
    private fun grey(lightness: (x: Int, y: Int) -> Double): Array<DoubleArray> =
        arrayOf(
            DoubleArray(size * size) { lightness(it % size, it / size) },
            DoubleArray(size * size),
            DoubleArray(size * size),
        )

    private fun edge(solid: BooleanArray): IntArray =
        solid.indices
            .filter { solid[it] && (it % size in setOf(0, size - 1) || it / size in setOf(0, size - 1)) }
            .toIntArray()

    /** Checks that exactly the pixels for which [drawn] is true are not background. */
    private fun assertDrawn(
        lab: Array<DoubleArray>,
        solid: BooleanArray = everywhere,
        step: Double = Background.STEP,
        drawn: (x: Int, y: Int) -> Boolean,
    ) {
        val background = Background.find(lab, size, solid, edge(solid), step)
        for (i in background.indices) {
            assertEquals(drawn(i % size, i / size), !background[i], "at ${i % size}, ${i / size}")
        }
    }

    private fun inSquare(
        x: Int,
        y: Int,
    ) = x in 16..31 && y in 12..27

    @Test
    fun `one colour with a square on it`() =
        assertDrawn(grey { x, y -> if (inSquare(x, y)) 80.0 else 40.0 }) { x, y -> inSquare(x, y) }

    @Test
    fun `a gradient is one background up to its ends, across and down`() {
        // from 20 to 67: its ends are further from the middle than a step
        assertDrawn(grey { x, y -> if (inSquare(x, y)) 95.0 else 20.0 + x }) { x, y -> inSquare(x, y) }
        assertDrawn(grey { x, y -> if (inSquare(x, y)) 95.0 else 20.0 + y }) { x, y -> inSquare(x, y) }
        assertDrawn(grey { x, y -> if (inSquare(x, y)) 95.0 else 67.0 - x }) { x, y -> inSquare(x, y) }
    }

    @Test
    fun `the hole of a ring is background only in the background's colour`() {
        fun radius(
            x: Int,
            y: Int,
        ) = hypot(x - 24.0, y - 24.0)

        fun ring(hole: Double) =
            grey { x, y ->
                when {
                    radius(x, y) < 8 -> hole + x / 2.0
                    radius(x, y) < 14 -> 95.0
                    else -> 20.0 + x / 2.0
                }
            }
        assertDrawn(ring(hole = 20.0)) { x, y -> radius(x, y) >= 8 && radius(x, y) < 14 }
        assertDrawn(ring(hole = 50.0)) { x, y -> radius(x, y) < 14 }
    }

    @Test
    fun `a smaller step finds less contrast`() {
        val lab = grey { x, y -> if (inSquare(x, y)) 46.0 else 40.0 }
        assertDrawn(lab) { _, _ -> false }
        assertDrawn(lab, step = 4.0) { x, y -> inSquare(x, y) }
    }

    @Test
    fun `transparent pixels are background whatever their colour`() {
        val solid = BooleanArray(size * size) { !inSquare(it % size, it / size) }
        assertDrawn(grey { x, y -> if (inSquare(x, y)) 0.0 else 60.0 }, solid) { _, _ -> false }
    }

    @Test
    fun `a shape that reaches the edge is drawn, not background`() =
        assertDrawn(grey { x, _ -> if (abs(x - 24) < 5) 90.0 else 30.0 }) { x, _ -> abs(x - 24) < 5 }
}

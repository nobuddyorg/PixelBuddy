package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import kotlin.math.roundToInt

/**
 * A pixel frame [OutlineLine] wide, [OutlineGap] outside the content, in [color] over a dark drop shadow one line
 * down and right, like the text's: so it shows on every sky, also red on the orange bottom of Dusk (#93). [rounded]
 * corners run parallel to the pixel-rounded plate of the icons (#112), else they are square. Whole pixels and plain
 * rectangles, so the edges stay crisp. It draws outside the content and changes no layout.
 */
internal fun Modifier.pixelOutline(
    color: Color,
    rounded: Boolean = true,
): Modifier =
    drawWithCache {
        val line = OutlineLine.roundToPx().coerceAtLeast(1).toFloat()
        val out = OutlineGap.roundToPx() + line
        val rects = PixelFrame.rects(size, line, out, rounded)
        val shadow = Offset(line, line)
        onDrawBehind {
            rects.forEach { drawRect(PixelBuddyColors.Shadow, it.topLeft + shadow, it.size) }
            rects.forEach { drawRect(color, it.topLeft, it.size) }
        }
    }

/** The rectangles of a [pixelOutline]. Pure, so the shape is tested without drawing. */
internal object PixelFrame {
    /**
     * A frame [line] thick whose outer edge is [out] outside content of [size], as rectangles that don't overlap.
     * [rounded]: its corners are pixel circles around the same centres as the corners of the icons' plate, a quarter
     * of the icon (as the pixel engine's mask), so the frame runs parallel to them.
     */
    fun rects(
        size: Size,
        line: Float,
        out: Float,
        rounded: Boolean,
    ): List<Rect> {
        val left = -out
        val top = -out
        val width = size.width + 2 * out
        val height = size.height + 2 * out
        // The corner's radius in lines, no more than half the frame.
        val cells =
            if (rounded) {
                ((size.minDimension / 4 + out) / line).roundToInt().coerceAtMost((minOf(width, height) / line / 2).toInt())
            } else {
                0
            }
        val edge = cells * line
        // Square corners belong to the top and bottom lines; the sides start below them.
        val side = maxOf(cells, 1) * line
        val rects =
            mutableListOf(
                Rect(Offset(left + edge, top), Size(width - 2 * edge, line)),
                Rect(Offset(left + edge, top + height - line), Size(width - 2 * edge, line)),
                Rect(Offset(left, top + side), Size(line, height - 2 * side)),
                Rect(Offset(left + width - line, top + side), Size(line, height - 2 * side)),
            )
        corner(cells).forEachIndexed { row, columns ->
            val x = columns.first * line
            val w = (columns.last - columns.first + 1) * line
            val y = row * line
            rects += Rect(Offset(left + x, top + y), Size(w, line))
            rects += Rect(Offset(left + width - x - w, top + y), Size(w, line))
            rects += Rect(Offset(left + x, top + height - y - line), Size(w, line))
            rects += Rect(Offset(left + width - x - w, top + height - y - line), Size(w, line))
        }
        return rects
    }

    /**
     * The top left corner of a rounded frame, [cells] lines wide and high, from its outer corner: for each row, the
     * columns the line goes through. A pixel circle of radius [cells], one line thick and without gaps, like a curve in
     * pixel art: the cells inside the circle with a neighbour outside it, up or left.
     */
    fun corner(cells: Int): List<IntRange> {
        // The first column inside the circle in each row; whole rows from cells on.
        val starts =
            (0 until cells).map { row ->
                (0 until cells).firstOrNull { column -> inside(column, row, cells) } ?: cells
            }
        return starts.mapIndexed { row, start ->
            val above = if (row == 0) cells else starts[row - 1]
            start..maxOf(start, above - 1)
        }
    }

    /** Whether the centre of the cell at [column] and [row] is within the circle of radius [cells] in the corner. */
    private fun inside(
        column: Int,
        row: Int,
        cells: Int,
    ): Boolean {
        val dx = cells - column - 0.5f
        val dy = cells - row - 0.5f
        return dx * dx + dy * dy <= cells.toFloat() * cells
    }
}

private val OutlineLine = 2.dp
private val OutlineGap = 2.dp

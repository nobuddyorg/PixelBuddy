package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors

/**
 * A pixel frame [OutlineLine] wide, [OutlineGap] outside the content, in [color] over a dark drop shadow one line
 * down and right, like the text's: so it shows on every sky, also red on the orange bottom of Dusk (#93). Whole
 * pixels and plain rectangles, so the edges stay crisp. It draws outside the content and changes no layout.
 */
internal fun Modifier.pixelOutline(color: Color): Modifier =
    drawBehind {
        val line = OutlineLine.roundToPx().coerceAtLeast(1).toFloat()
        val out = OutlineGap.roundToPx() + line
        frame(PixelBuddyColors.Shadow, out, line, shift = line)
        frame(color, out, line, shift = 0f)
    }

/** A frame [line] thick whose outer edge is [out] outside the content, moved [shift] down and right. */
private fun DrawScope.frame(
    color: Color,
    out: Float,
    line: Float,
    shift: Float,
) {
    val left = shift - out
    val top = shift - out
    val width = size.width + 2 * out
    val height = size.height + 2 * out
    val side = Size(line, height - 2 * line)
    drawRect(color, Offset(left, top), Size(width, line))
    drawRect(color, Offset(left, top + height - line), Size(width, line))
    drawRect(color, Offset(left, top + line), side)
    drawRect(color, Offset(left + width - line, top + line), side)
}

private val OutlineLine = 2.dp
private val OutlineGap = 2.dp

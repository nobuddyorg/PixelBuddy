package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/** Battery as a game HP bar. */
@Immutable
data class BatteryState(
    /** 0..100 */
    val level: Int,
    val charging: Boolean,
    /** Plugged in and fully charged. */
    val full: Boolean = false,
) {
    init {
        require(level in 0..100) { "level must be 0..100, was $level" }
    }

    /**
     * Filled segments out of [SEGMENTS], each a quarter: the nearest number of them, so 51 % shows two and only
     * nearly full shows all four. Any charge above 0 shows at least one.
     */
    val segments: Int get() = if (level == 0) 0 else (level * SEGMENTS / 100.0).roundToInt().coerceIn(1, SEGMENTS)

    /** Below 15 % and not charging. */
    val isLow: Boolean get() = level < LOW_LEVEL && !charging

    companion object {
        const val SEGMENTS = 4
        const val LOW_LEVEL = 15
    }
}

/**
 * HP bar for [battery]: frame, four segments, a lightning bolt while charging, green when full, red when low. [smooth]
 * draws a plain battery instead, filled as far as the level, with the same colours.
 */
@Composable
fun HpBar(
    battery: BatteryState,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    color: Color = PixelBuddyColors.Text,
    accent: Color = PixelBuddyTheme.style.accent,
    smooth: Boolean = PixelBuddyTheme.style.smoothSymbols,
) {
    if (smooth) {
        SmoothBattery(battery, height, color, accent, modifier)
        return
    }
    val density = LocalDensity.current
    val cellPx = max(1, (with(density) { height.toPx() } / ROWS).toInt())
    val columns = (if (battery.charging || battery.full) BOLT_COLUMNS + 1 else 0) + BAR_COLUMNS
    val segmentColor =
        when {
            battery.full -> PixelBuddyColors.HpFull
            battery.isLow -> PixelBuddyColors.HpLow
            else -> color
        }
    Canvas(
        modifier.size(with(density) { (columns * cellPx).toDp() }, with(density) { (ROWS * cellPx).toDp() }),
    ) {
        val cell = cellPx.toFloat()
        var x0 = 0
        if (battery.charging || battery.full) {
            BOLT.forEachIndexed { y, row ->
                row.forEachIndexed { x, c -> if (c == '#') pixel(x, y, cell, accent) }
            }
            x0 = BOLT_COLUMNS + 1
        }
        val frame = if (battery.isLow) PixelBuddyColors.HpLow else color
        // Frame: 1 pixel border around 4 segments of 3 pixels with 1 pixel gaps, plus a 1 pixel cap.
        for (x in 0 until BAR_COLUMNS - 1) {
            pixel(x0 + x, 0, cell, frame)
            pixel(x0 + x, ROWS - 1, cell, frame)
        }
        for (y in 0 until ROWS) {
            pixel(x0, y, cell, frame)
            pixel(x0 + BAR_COLUMNS - 2, y, cell, frame)
        }
        for (y in 2 until ROWS - 2) pixel(x0 + BAR_COLUMNS - 1, y, cell, frame)
        repeat(battery.segments) { s ->
            val sx = x0 + 2 + s * (SEGMENT_WIDTH + 1)
            for (x in sx until sx + SEGMENT_WIDTH) for (y in 2 until ROWS - 2) pixel(x, y, cell, segmentColor)
        }
    }
}

/** A rounded battery outline with a cap, filled to the level; a bolt before it while charging or full. */
@Composable
private fun SmoothBattery(
    battery: BatteryState,
    height: Dp,
    color: Color,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val bolt = battery.charging || battery.full
    val width = height * (SMOOTH_WIDTH + if (bolt) SMOOTH_BOLT_WIDTH + SMOOTH_GAP else 0f)
    val frame = if (battery.isLow) PixelBuddyColors.HpLow else color
    val fill =
        when {
            battery.full -> PixelBuddyColors.HpFull
            battery.isLow -> PixelBuddyColors.HpLow
            else -> color
        }
    Canvas(modifier.size(width, height)) {
        val h = size.height
        var x0 = 0f
        if (bolt) {
            val w = h * SMOOTH_BOLT_WIDTH
            val path =
                Path().apply {
                    moveTo(w * 0.62f, 0f)
                    lineTo(w * 0.05f, h * 0.58f)
                    lineTo(w * 0.45f, h * 0.58f)
                    lineTo(w * 0.32f, h)
                    lineTo(w * 0.95f, h * 0.40f)
                    lineTo(w * 0.55f, h * 0.40f)
                    close()
                }
            drawPath(path, accent)
            x0 = w + h * SMOOTH_GAP
        }
        val stroke = h / 9f
        val capWidth = h * 0.12f
        val bodyWidth = h * SMOOTH_WIDTH - capWidth - stroke / 2
        drawRoundRect(
            frame,
            topLeft = Offset(x0 + stroke / 2, stroke / 2),
            size = Size(bodyWidth - stroke / 2, h - stroke),
            cornerRadius = CornerRadius(h * 0.22f),
            style = Stroke(stroke),
        )
        drawRoundRect(
            frame,
            topLeft = Offset(x0 + bodyWidth + stroke / 2, h * 0.32f),
            size = Size(capWidth, h * 0.36f),
            cornerRadius = CornerRadius(capWidth / 2),
        )
        if (battery.level > 0) {
            val inset = stroke * 2
            val inner = bodyWidth - stroke / 2 - 2 * inset + stroke
            // Any charge shows at least a sliver.
            val filled = max(inner * battery.level / 100f, inner * 0.08f)
            drawRoundRect(
                fill,
                topLeft = Offset(x0 + inset, inset),
                size = Size(filled, h - 2 * inset),
                cornerRadius = CornerRadius(h * 0.1f),
            )
        }
    }
}

private fun DrawScope.pixel(
    x: Int,
    y: Int,
    cell: Float,
    color: Color,
) = drawRect(color, Offset(x * cell, y * cell), Size(cell, cell))

/** The smooth battery's width, its bolt's and the gap between, in heights. */
private const val SMOOTH_WIDTH = 2.1f
private const val SMOOTH_BOLT_WIDTH = 0.6f
private const val SMOOTH_GAP = 0.25f

private const val ROWS = 7
private const val SEGMENT_WIDTH = 3

/** Border + gap + 4 × (3 + 1 gap) + border + cap. */
private const val BAR_COLUMNS = 1 + 1 + BatteryState.SEGMENTS * (SEGMENT_WIDTH + 1) + 1 + 1
private const val BOLT_COLUMNS = 4
private val BOLT = listOf("..#.", ".##.", "####", ".##.", ".#..", "#...", "....")

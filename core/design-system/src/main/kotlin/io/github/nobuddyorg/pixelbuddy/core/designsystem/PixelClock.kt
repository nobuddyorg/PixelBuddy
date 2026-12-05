package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Big clock drawn from [PixelGlyphs] as whole physical pixels, with a 1-glyph-pixel drop shadow.
 * [height] is a maximum: the glyph pixel size is rounded down so every pixel has the same size. It never gets wider
 * than it may be either: then its pixels get smaller, so a big clock stays on the screen (#110). A null [shadow]
 * leaves the shadow out (its space stays, so the clock doesn't move). In the theme's clock colour (#110) unless
 * another is given.
 */
@Composable
fun PixelClock(
    text: String,
    modifier: Modifier = Modifier,
    height: Dp = 72.dp,
    color: Color = PixelBuddyTheme.style.clock,
    shadow: Color? = PixelBuddyColors.Shadow,
    contentDescription: String = text,
) {
    if (!PixelBuddyTheme.style.pixelFont) {
        SmoothClock(text, modifier, height, color, shadow, contentDescription)
        return
    }
    val glyphs = remember(text) { PixelGlyphs.layout(text) }
    // Glyph columns and rows plus one each for the shadow.
    val columns = glyphs.width + 1
    val rows = glyphs.height + 1
    Spacer(
        modifier =
            modifier
                .layout { measurable, constraints ->
                    val byHeight = clockCellPx(height.toPx(), rows)
                    val byWidth = if (constraints.hasBoundedWidth) constraints.maxWidth / columns else byHeight
                    val cell = max(1, min(byHeight, byWidth))
                    val placeable = measurable.measure(Constraints.fixed(columns * cell, rows * cell))
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }.semantics { this.contentDescription = contentDescription }
                .drawBehind {
                    val cell = size.height / rows
                    val pixel = Size(cell, cell)
                    if (shadow != null) {
                        glyphs.pixels.forEach { (x, y) ->
                            drawRect(shadow, Offset((x + 1) * cell, (y + 1) * cell), pixel)
                        }
                    }
                    glyphs.pixels.forEach { (x, y) -> drawRect(color, Offset(x * cell, y * cell), pixel) }
                },
    )
}

/**
 * The clock in the phone's own font, light and as high as the pixel clock would be: the digits fill [height], and
 * the text gets smaller rather than wider than it may be. A soft shadow instead of the pixel one.
 */
@Composable
private fun SmoothClock(
    text: String,
    modifier: Modifier,
    height: Dp,
    color: Color,
    shadow: Color?,
    contentDescription: String,
) {
    val density = LocalDensity.current
    val size = with(density) { (height * SMOOTH_CLOCK_EM).toSp() }
    val offset = density.density
    BasicText(
        text = text,
        modifier = modifier.height(height).semantics { this.contentDescription = contentDescription },
        style =
            TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Light,
                fontSize = size,
                lineHeight = with(density) { height.toSp() },
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                color = color,
                shadow = shadow?.let { Shadow(it, Offset(offset, offset), blurRadius = 2 * offset) },
            ),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = with(density) { 12.dp.toSp() }, maxFontSize = size),
    )
}

/** The font size of the smooth clock in its height: digits are about 0.71 em high, so they nearly fill it. */
private const val SMOOTH_CLOCK_EM = 1.25f

/** The size of one glyph pixel of a clock [heightPx] high with [rows] glyph rows: whole physical pixels, at least 1. */
private fun clockCellPx(
    heightPx: Float,
    rows: Int,
): Int = max(1, (heightPx / rows).toInt())

/**
 * The whole dp heights in [range] at which the [PixelClock] is a different size at [density], one per size, the one
 * in the middle of those that give it: steps of a clock size setting that all show (#110). Its pixels are whole
 * physical pixels, so neighbouring heights often draw the same clock.
 */
fun crispClockHeights(
    range: IntRange,
    density: Float,
): List<Int> {
    val rows = PixelGlyphs.HEIGHT + 1
    return range
        .groupBy { clockCellPx(it * density, rows) }
        .map { (cell, heights) -> heights.minBy { abs(it * density - (cell + 0.5f) * rows) } }
}

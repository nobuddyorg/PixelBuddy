package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** How the big clock looks. */
enum class ClockFace {
    /** Digits of whole pixels, the retro look. */
    Pixel,

    /** Slim digits in the phone's own font. */
    Slim,

    /** A minimal analog clock: a thin ring, ticks and two hands. Where only digits make sense, [Slim]. */
    Analog,
}

/**
 * Big clock in [face]: with [ClockFace.Pixel] drawn from [PixelGlyphs] as whole physical pixels, with a 1-glyph-pixel
 * drop shadow; [ClockFace.Slim] in the phone's font; [ClockFace.Analog] shows [time], 1.5 × [height] across, or slim
 * digits without a [time] (e.g. a countdown).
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
    time: LocalTime? = null,
    face: ClockFace = PixelBuddyTheme.style.clockFace,
) {
    if (face == ClockFace.Analog && time != null) {
        AnalogClock(time, height * ANALOG_SCALE, color, shadow, contentDescription, modifier)
        return
    }
    if (face != ClockFace.Pixel) {
        SmoothClock(text, height, color, shadow, contentDescription, modifier)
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
    height: Dp,
    color: Color,
    shadow: Color?,
    contentDescription: String,
    modifier: Modifier = Modifier,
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

/**
 * A minimal analog clock [size] across showing [time]: a thin ring, 12 ticks (longer at 12, 3, 6 and 9), the hour and
 * minute hands with round ends and a dot in the accent colour in the middle. The [shadow] falls a little down and right,
 * like the digits'.
 */
@Composable
private fun AnalogClock(
    time: LocalTime,
    size: Dp,
    color: Color,
    shadow: Color?,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val accent = PixelBuddyTheme.style.accent
    Canvas(modifier.size(size).semantics { this.contentDescription = contentDescription }) {
        val radius = this.size.minDimension / 2
        val unit = radius / ANALOG_UNITS
        val centre = center
        val minuteAngle = (time.minute + time.second / 60f) * 6f
        val hourAngle = (time.hour % 12 + time.minute / 60f) * 30f

        fun point(
            angle: Float,
            length: Float,
        ): Offset {
            val rad = Math.toRadians(angle.toDouble() - 90.0)
            return centre + Offset((cos(rad) * length).toFloat(), (sin(rad) * length).toFloat())
        }

        fun face(
            ink: Color,
            shift: Offset,
        ) {
            drawCircle(ink, radius - unit, centre + shift, style = Stroke(unit))
            for (tick in 0 until 12) {
                val long = tick % 3 == 0
                val angle = tick * 30f
                drawLine(
                    ink,
                    point(angle, radius - unit * (if (long) 6f else 4f)) + shift,
                    point(angle, radius - unit * 2.5f) + shift,
                    strokeWidth = if (long) unit * 1.5f else unit,
                    cap = StrokeCap.Round,
                )
            }
            drawLine(ink, centre + shift, point(hourAngle, radius * 0.5f) + shift, unit * 3f, StrokeCap.Round)
            drawLine(ink, centre + shift, point(minuteAngle, radius * 0.75f) + shift, unit * 2f, StrokeCap.Round)
        }
        if (shadow != null) face(shadow, Offset(unit, unit))
        face(color, Offset.Zero)
        drawCircle(accent, unit * 2.5f, centre)
    }
}

/** The analog clock's size in the digits' height. */
private const val ANALOG_SCALE = 1.5f

/** The analog clock's line width is its radius / [ANALOG_UNITS]. */
private const val ANALOG_UNITS = 40f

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

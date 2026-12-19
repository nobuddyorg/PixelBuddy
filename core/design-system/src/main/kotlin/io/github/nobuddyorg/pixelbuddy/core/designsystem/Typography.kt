package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Departure Mono (SIL OFL 1.1, see assets/licenses/departure_mono_OFL.txt). */
val PixelFont: FontFamily = FontFamily(Font(R.font.departure_mono))

/**
 * Reads [PixelFont] into Android's font cache; called off the main thread at a cold start, so the first text drawn
 * finds the font there instead of reading and parsing the file on the main thread.
 */
fun preloadPixelFont(context: Context) {
    ResourcesCompat.getFont(context, R.font.departure_mono)
}

/** The font of PixelBuddy's text: [PixelFont], or the phone's own while the theme's [PixelBuddyStyle.pixelFont] is off. */
val ThemeFont: FontFamily
    @Composable @ReadOnlyComposable
    get() = if (PixelBuddyTheme.style.pixelFont) PixelFont else FontFamily.Default

/** Departure Mono is pixel-perfect at multiples of this size in physical pixels. */
const val PIXEL_FONT_GRID_PX = 11

/**
 * Pure helper behind [pixelTextSize]: the multiple of [PIXEL_FONT_GRID_PX] closest to [sp] at the given density
 * and font scale, as an sp value. The user's font scale is respected, then snapped to the font's pixel grid.
 */
fun snapToPixelGrid(
    sp: Float,
    density: Float,
    fontScale: Float,
): Float {
    val targetPx = sp * density * fontScale
    val multiple = max(1, (targetPx / PIXEL_FONT_GRID_PX).roundToInt())
    return multiple * PIXEL_FONT_GRID_PX / (density * fontScale)
}

/**
 * The whole sp values in [range] that Departure Mono shows at different crisp sizes on this screen
 * ([snapToPixelGrid]), one per size, the one nearest to it: steps of a size setting that all show (#110). Neighbouring
 * sp values often snap to the same size, so a step of 1 sp would often change nothing.
 */
fun crispTextSizes(
    range: IntRange,
    density: Float,
    fontScale: Float,
): List<Int> =
    range
        .groupBy { snapToPixelGrid(it.toFloat(), density, fontScale) }
        .map { (crisp, values) -> values.minBy { abs(it - crisp) } }

/** A text size near [sp] that renders Departure Mono crisply on this screen. */
@Composable
@ReadOnlyComposable
fun pixelTextSize(sp: Float): TextUnit {
    val density = LocalDensity.current
    return snapToPixelGrid(sp, density.density, density.fontScale).sp
}

/**
 * Text styles in the pixel font, scaled by [PixelBuddyStyle.textScale] unless not [scaled] (text with a size setting
 * of its own), with a one-font-pixel drop shadow. In the theme's text colours (#110) unless another is given. In the
 * phone's own font instead while the theme says so: sizes as they are, and a soft one-dp shadow.
 */
object PixelText {
    @Composable
    @ReadOnlyComposable
    fun style(
        sp: Float,
        color: Color = PixelBuddyTheme.style.text,
        scaled: Boolean = true,
    ): TextStyle {
        val wanted = if (scaled) sp * PixelBuddyTheme.style.textScale else sp
        val density = LocalDensity.current
        if (!PixelBuddyTheme.style.pixelFont) {
            val offset = density.density
            return TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = wanted.sp,
                color = color,
                shadow = Shadow(PixelBuddyColors.Shadow, Offset(offset, offset), blurRadius = 2 * offset),
            )
        }
        val size = pixelTextSize(wanted)
        // One font pixel: the snapped size is a whole number of them, PIXEL_FONT_GRID_PX each.
        val fontPixel = size.value * density.density * density.fontScale / PIXEL_FONT_GRID_PX
        return TextStyle(
            fontFamily = PixelFont,
            fontSize = size,
            color = color,
            // A dark drop shadow keeps light text readable on the bright end of the sky (#15).
            shadow = Shadow(PixelBuddyColors.Shadow, Offset(fontPixel, fontPixel), blurRadius = 0f),
        )
    }

    /** App names in lists. */
    val body: TextStyle
        @Composable @ReadOnlyComposable
        get() = style(20f)

    /** Secondary lines, info line. */
    val small: TextStyle
        @Composable @ReadOnlyComposable
        get() = style(14f, PixelBuddyTheme.style.textMuted)

    val title: TextStyle
        @Composable @ReadOnlyComposable
        get() = style(26f)
}

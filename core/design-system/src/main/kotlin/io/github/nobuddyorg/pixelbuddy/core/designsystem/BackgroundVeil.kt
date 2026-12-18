package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt

/**
 * The background further back (#346): one rect of the sky's darkest [color] over the whole background, at the
 * [strength]'s [Veil.alpha]. Draw it right after the background, before the text: the sky, its world, the moving sky,
 * a picture or the phone's wallpaper fade, the app names, the clock and the pet stay as they are. At full strength it
 * draws nothing; else one drawRect a frame, no layer and no bitmap.
 */
@Composable
fun BackgroundVeil(
    modifier: Modifier = Modifier,
    strength: Float = PixelBuddyTheme.style.backgroundStrength,
    color: Color = Veil.colorOf(PixelBuddyTheme.style.sky),
) {
    val alpha = Veil.alpha(strength)
    if (alpha <= 0f) return
    Spacer(modifier.drawBehind { drawRect(color, alpha = alpha) })
}

/** How the veil over the background (#346) is drawn, on home as [BackgroundVeil] and on the wallpaper by [blend]. */
object Veil {
    /** The veil's opacity at [strength] (1 full, 0 none): the background shows [strength], the veil the rest. */
    fun alpha(strength: Float): Float = 1f - strength.coerceIn(0f, 1f)

    /** The color the background fades toward: the darkest of the sky, its top, behind the clock. */
    fun colorOf(sky: List<Color>): Color = sky.firstOrNull() ?: PixelBuddyColors.Navy

    /**
     * [pixels] (ARGB, opaque) faded toward [color] as [BackgroundVeil] draws it over them at [strength], so a
     * wallpaper set from the sky looks like home. Nothing changes at full strength.
     */
    fun blend(
        pixels: IntArray,
        color: Color,
        strength: Float,
    ) {
        val alpha = alpha(strength)
        if (alpha <= 0f) return
        val veil = color.toArgb()
        val keep = 1f - alpha
        val red = (veil shr 16 and 0xFF) * alpha
        val green = (veil shr 8 and 0xFF) * alpha
        val blue = (veil and 0xFF) * alpha
        for (i in pixels.indices) {
            val pixel = pixels[i]
            val r = ((pixel shr 16 and 0xFF) * keep + red).roundToInt()
            val g = ((pixel shr 8 and 0xFF) * keep + green).roundToInt()
            val b = ((pixel and 0xFF) * keep + blue).roundToInt()
            pixels[i] = (pixel and -0x1000000) or (r shl 16) or (g shl 8) or b
        }
    }
}

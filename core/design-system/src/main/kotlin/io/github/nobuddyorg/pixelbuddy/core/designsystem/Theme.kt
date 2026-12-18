package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

@Immutable
data class PixelBuddyStyle(
    val accent: Color = PixelBuddyColors.DefaultAccent,
    /** Faint CRT scanlines over the background; off by default. */
    val scanlines: Boolean = false,
    /** Sky gradient, top to bottom. */
    val sky: List<Color> = PixelBuddyColors.Sky,
    /** Dithered bands (pixel look) or a smooth gradient. */
    val dithering: Boolean = true,
    /** Text in the pixel font, or in the phone's own font (smooth, sizes not snapped to the pixel grid). */
    val pixelFont: Boolean = true,
    /** How the big [PixelClock] looks: pixel digits, slim digits or analog. */
    val clockFace: ClockFace = ClockFace.Pixel,
    /** The battery and weather symbols drawn smooth instead of in whole pixels. */
    val smoothSymbols: Boolean = false,
    /** Round corners on menus, dialogs, fields, buttons, dots and frames instead of square ones (see [PixelShapes]). */
    val roundCorners: Boolean = false,
    /** Factor for [PixelText] sizes, on top of the system font size. */
    val textScale: Float = 1f,
    /** The colour of [PixelText], and of [PixelText.small]'s quieter lines (#110). */
    val text: Color = PixelBuddyColors.Text,
    val textMuted: Color = PixelBuddyColors.TextMuted,
    /** The big [PixelClock]'s colour (#110). */
    val clock: Color = PixelBuddyColors.Text,
    /**
     * What moves over the sky on home (#81); null while that is off. Only home and its preview draw it, with
     * [MovingSky]: [DitheredSky] and the wallpaper stay still.
     */
    val movingSky: SkyScene? = null,
    /**
     * The retro world over the sky (#303); null without one. Home draws it with [Backdrop] while it shows the sky,
     * the wallpaper as its still picture.
     */
    val backdrop: BackdropScene? = null,
    /**
     * A picture of the user's own or the phone's wallpaper instead of the sky, drawn by [HomeBackground]; null shows
     * the sky.
     */
    val background: BackgroundLook? = null,
    /**
     * How strongly home's whole background shows (#346), 1 for full: below it [BackgroundVeil] fades the sky, its
     * world, the moving sky, a picture or the phone's wallpaper toward the sky's darkest color, and the wallpaper set
     * from the sky ([SkyImage.render]) the same.
     */
    val backgroundStrength: Float = 1f,
)

/**
 * The user's own background, ready for the screen: [image] in the screen's shape, scaled up without smoothing when
 * [retro] (then it has few big pixels), drawn [dim] darker (0..1). Without an [image] it is the phone's wallpaper
 * (#266), which the window shows behind home: only the dimming (and the scanlines) are drawn over it.
 */
@Immutable
class BackgroundLook(
    val image: ImageBitmap?,
    val retro: Boolean,
    val dim: Float,
)

private val LocalPixelBuddyStyle = staticCompositionLocalOf { PixelBuddyStyle() }

/** Provides the user's style (accent colour, sky, scanlines, text size and colours) to all PixelBuddy components. */
@Composable
fun PixelBuddyTheme(
    style: PixelBuddyStyle = PixelBuddyStyle(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalPixelBuddyStyle provides style, content = content)
}

object PixelBuddyTheme {
    val style: PixelBuddyStyle
        @Composable @ReadOnlyComposable
        get() = LocalPixelBuddyStyle.current
}

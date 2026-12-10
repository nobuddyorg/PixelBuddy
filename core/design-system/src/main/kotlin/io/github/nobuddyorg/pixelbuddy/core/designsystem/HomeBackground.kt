package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * Home's background: the user's own picture where one is set ([PixelBuddyStyle.background]), else the [DitheredSky].
 * The picture fills the space like a cropped photo, centred; a retro one keeps its big pixels sharp. It is darkened as
 * chosen, so light text stays readable, and gets the theme's scanlines too. A background without a picture is the
 * phone's wallpaper (#266), shown by the window behind: then only the dimming and the scanlines are drawn.
 */
@Composable
fun HomeBackground(
    modifier: Modifier = Modifier,
    picture: BackgroundLook? = PixelBuddyTheme.style.background,
    scanlines: Boolean = PixelBuddyTheme.style.scanlines,
) {
    if (picture == null) {
        DitheredSky(modifier)
        return
    }
    Spacer(
        modifier.drawBehind {
            picture.image?.let { image ->
                val scale = maxOf(size.width / image.width, size.height / image.height)
                val srcWidth = (size.width / scale).roundToInt().coerceIn(1, image.width)
                val srcHeight = (size.height / scale).roundToInt().coerceIn(1, image.height)
                drawImage(
                    image,
                    srcOffset = IntOffset((image.width - srcWidth) / 2, (image.height - srcHeight) / 2),
                    srcSize = IntSize(srcWidth, srcHeight),
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = if (picture.retro) FilterQuality.None else FilterQuality.Medium,
                )
            }
            if (picture.dim > 0f) drawRect(Color.Black.copy(alpha = picture.dim.coerceIn(0f, 1f)))
            if (scanlines) {
                val block = SkyImage.blockPx(SkyImage.PixelSize.toPx()).toFloat()
                var y = 0f
                while (y < size.height) {
                    drawRect(SkyImage.Scanline, topLeft = Offset(0f, y), size = Size(size.width, block))
                    y += block * 2f
                }
            }
        },
    )
}

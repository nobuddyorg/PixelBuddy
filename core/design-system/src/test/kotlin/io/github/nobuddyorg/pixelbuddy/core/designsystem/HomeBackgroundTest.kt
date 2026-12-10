package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Home's background with the phone's wallpaper (#266): the window shows the wallpaper behind home, so home draws only
 * the dimming and the scanlines over it, never a sky. Here a green box stands in for the wallpaper.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class HomeBackgroundTest {
    @get:Rule
    val compose = createComposeRule()

    private fun drawnOverWallpaper(
        dim: Float,
        scanlines: Boolean,
    ): Bitmap {
        compose.setContent {
            Box(Modifier.size(60.dp).background(Wallpaper)) {
                HomeBackground(
                    Modifier.size(60.dp),
                    picture = BackgroundLook(image = null, retro = false, dim = dim),
                    scanlines = scanlines,
                )
            }
        }
        return compose.onRoot().captureToImage().asAndroidBitmap()
    }

    private fun Bitmap.colours(): Set<Int> {
        val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        return pixels.toSet()
    }

    @Test
    fun `the phone's wallpaper is only darkened, with no sky over it`() {
        val image = drawnOverWallpaper(dim = 0.5f, scanlines = false)

        // Half of the green is left everywhere: nothing opaque was drawn.
        assertEquals(setOf(Color(0f, 0.5f, 0f).toArgb()), image.colours().map { it.roughly() }.toSet())
    }

    @Test
    fun `the scanlines go over the darkened wallpaper too`() {
        val image = drawnOverWallpaper(dim = 0.5f, scanlines = true)

        val colours = image.colours()
        assertEquals(2, colours.size, "darkened green, and darkened green under a scanline")
        // Every pixel still shows the wallpaper's green.
        assertTrue(colours.all { android.graphics.Color.green(it) > 0 && android.graphics.Color.red(it) == 0 })
    }

    /** Rounded to the nearest of 0, 0.5 and 1 per channel, as blending rounds differently. */
    private fun Int.roughly(): Int {
        fun channel(value: Int): Float = (value / 255f * 2).let { kotlin.math.round(it) / 2 }
        return Color(
            channel(android.graphics.Color.red(this)),
            channel(android.graphics.Color.green(this)),
            channel(android.graphics.Color.blue(this)),
        ).toArgb()
    }

    private companion object {
        val Wallpaper = Color(0xFF00FF00)
    }
}

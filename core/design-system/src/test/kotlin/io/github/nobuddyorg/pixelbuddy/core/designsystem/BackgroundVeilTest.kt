package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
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
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The background further back (#346): the veil over home's background and the wallpaper set from the sky, at a few
 * of the slider's strengths.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class BackgroundVeilTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the veil covers what the background doesn't show, none at full strength`() {
        assertEquals(0f, Veil.alpha(1f))
        assertEquals(0.5f, Veil.alpha(0.5f), 0.001f)
        assertEquals(0.75f, Veil.alpha(0.25f), 0.001f)
        // Out of range: never more than the whole background, never a veil of more than all of it.
        assertEquals(0f, Veil.alpha(1.5f))
        assertEquals(1f, Veil.alpha(-1f))
    }

    @Test
    fun `the background fades toward the sky's darkest color, its top`() {
        assertEquals(PixelBuddyColors.Navy, Veil.colorOf(PixelBuddyColors.Sky))
        assertEquals(Color.Red, Veil.colorOf(listOf(Color.Red, Color.Blue)))
        assertEquals(PixelBuddyColors.Navy, Veil.colorOf(emptyList()))
    }

    /** The strength the veil is drawn at; the content is set once a test, so this changes it. */
    private var shown by mutableFloatStateOf(1f)
    private var contentSet = false

    /** One pixel of [Under], drawn under [BackgroundVeil] at [strength] in a veil of [Veiled]. */
    private fun veiled(strength: Float): Int {
        shown = strength
        if (!contentSet) {
            compose.setContent {
                Box(Modifier.size(20.dp).background(Under)) {
                    BackgroundVeil(Modifier.size(20.dp), strength = shown, color = Veiled)
                }
            }
            contentSet = true
        }
        val image: Bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        return image.getPixel(image.width / 2, image.height / 2)
    }

    @Test
    fun `at full strength nothing is drawn over the background`() {
        assertEquals(Under.toArgb(), veiled(1f))
    }

    @Test
    fun `at half strength the background shows half, the veil the rest`() {
        assertClose(blended(0.5f), veiled(0.5f))
    }

    @Test
    fun `at the faintest step the background still shows`() {
        val faint = veiled(0.25f)

        assertClose(blended(0.25f), faint)
        assertTrue(android.graphics.Color.green(faint) > 40, "a quarter of the green is left")
    }

    @Test
    fun `the wallpaper is faded as home's veil fades the background`() {
        listOf(1f, 0.75f, 0.5f, 0.25f).forEach { strength ->
            val pixels = intArrayOf(Under.toArgb())
            Veil.blend(pixels, Veiled, strength)
            assertClose(veiled(strength), pixels[0], tolerance = 2)
        }
    }

    @Test
    fun `the sky rendered for the wallpaper follows the strength, and is as before at full`() {
        val colors = PixelBuddyColors.Sky

        fun render(strength: Float): IntArray {
            val bitmap = SkyImage.render(40, 80, 1f, colors, dithering = true, scanlines = true, strength = strength)
            return IntArray(40 * 80).also { bitmap.getPixels(it, 0, 40, 0, 0, 40, 80) }
        }
        val full = render(1f)
        val faint = render(0.25f)

        val before = SkyImage.render(40, 80, 1f, colors, dithering = true, scanlines = true)
        assertTrue(full.contentEquals(IntArray(40 * 80).also { before.getPixels(it, 0, 40, 0, 0, 40, 80) }))
        val expected = full.copyOf().also { Veil.blend(it, Veil.colorOf(colors), 0.25f) }
        assertTrue(expected.contentEquals(faint))
        // The bottom's orange is still warmer than the veil: faint, not gone.
        val bottom = faint.last()
        assertTrue(android.graphics.Color.red(bottom) > android.graphics.Color.red(PixelBuddyColors.Navy.toArgb()) + 30)
    }

    /** [Under] with a veil of [Veiled] over it at [strength], channel by channel. */
    private fun blended(strength: Float): Int {
        val alpha = Veil.alpha(strength)
        return Color(
            red = Under.red * (1 - alpha) + Veiled.red * alpha,
            green = Under.green * (1 - alpha) + Veiled.green * alpha,
            blue = Under.blue * (1 - alpha) + Veiled.blue * alpha,
        ).toArgb()
    }

    private fun assertClose(
        expected: Int,
        actual: Int,
        tolerance: Int = 2,
    ) {
        val channels =
            listOf<
                (
                    Int,
                ) -> Int,
            >(android.graphics.Color::red, android.graphics.Color::green, android.graphics.Color::blue)
        assertTrue(
            channels.all { abs(it(expected) - it(actual)) <= tolerance },
            "expected ${Integer.toHexString(expected)}, was ${Integer.toHexString(actual)}",
        )
    }

    private companion object {
        val Under = Color(0xFF20E040)
        val Veiled = Color(0xFF101030)
    }
}

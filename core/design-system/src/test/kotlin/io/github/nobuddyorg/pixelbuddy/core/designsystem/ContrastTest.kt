package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertTrue

/** WCAG contrast of the colours text is drawn in (#15): 4.5:1 for normal text. */
class ContrastTest {
    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun assertReadable(
        text: Color,
        background: Color,
        name: String,
    ) {
        val ratio = contrast(text, background)
        assertTrue(ratio >= 4.5f, "$name: contrast $ratio is below 4.5")
    }

    @Test
    fun `text on the dark background is readable`() {
        assertReadable(PixelBuddyColors.Text, PixelBuddyColors.Navy, "text")
        assertReadable(PixelBuddyColors.TextMuted, PixelBuddyColors.Navy, "muted text")
        assertReadable(PixelBuddyColors.HpLow, PixelBuddyColors.Navy, "low battery")
        assertReadable(PixelBuddyColors.HpFull, PixelBuddyColors.Navy, "full battery")
    }

    @Test
    fun `accent colours are readable on the dark background`() {
        listOf(
            PixelBuddyColors.Orange,
            Color(0xFFFF6FAE),
            Color(0xFFFFD23F),
            Color(0xFF7CE38B),
            Color(0xFF4FD6E8),
            Color(0xFFB69CFF),
        ).forEach { assertReadable(it, PixelBuddyColors.Navy, "accent $it") }
    }

    @Test
    fun `last used outline colours are readable on the dark sky and the text shadow`() {
        // The colours of the outline and the "Last used" mark (#93), as in the settings' LastAppOutline.
        listOf(
            Color(0xFFFF4D5E),
            Color(0xFFFFD23F),
            Color(0xFF4FD6E8),
            Color(0xFFF2EEFF),
        ).forEach {
            assertReadable(it, PixelBuddyColors.Navy, "outline $it")
            assertReadable(it, PixelBuddyColors.Shadow, "outline $it on its shadow")
        }
    }

    @Test
    fun `sprites of the moving sky keep text readable`() {
        // Every sprite that can pass behind text (#81); only the moon is brighter, in its strip without text.
        (listOf(SkySprites.StarDim, SkySprites.StarBright) + SkySprites.Tail).forEach {
            assertReadable(PixelBuddyColors.Text, it, "star $it")
        }
        // Clouds take the sky's colour at their row, over every kind of sky: dark, bright, grey, warm.
        val skies =
            PixelBuddyColors.Sky +
                listOf(Color(0xFF14275C), Color(0xFF4F8FBF), Color(0xFF6A6A78), Color(0xFFE8865A), Color.White)
        skies.forEach { sky ->
            SkyTime.entries.forEach { time ->
                listOf(false, true).forEach { overcast ->
                    val (body, shade) = SkySprites.cloudColors(sky, time, overcast)
                    assertReadable(PixelBuddyColors.Text, body, "cloud over $sky, $time, overcast $overcast")
                    assertReadable(PixelBuddyColors.Text, shade, "cloud underside over $sky, $time")
                }
            }
        }
    }

    @Test
    fun `text-safe colours only ever get darker, and keep their hue`() {
        val dark = Color(0xFF202848)
        assertTrue(SkySprites.textSafe(dark) == dark)
        listOf(Color.White, Color(0xFFFF8A3D), Color(0xFF8A8A96), Color(0xFF7CE38B)).forEach {
            val safe = SkySprites.textSafe(it)
            assertTrue(safe.luminance() <= SkySprites.TEXT_SAFE_LUMINANCE, "$it")
            assertTrue(safe.luminance() > SkySprites.TEXT_SAFE_LUMINANCE - 0.01f, "$it: darker than needed")
            assertTrue(safe.red <= it.red && safe.green <= it.green && safe.blue <= it.blue, "$it")
            // The same mix of red, green and blue.
            assertTrue(abs(safe.green / safe.red - it.green / it.red) < 0.02f, "$it")
        }
        // Clouds are lighter than the dark sky they drift over, so they show.
        val (body, shade) = SkySprites.cloudColors(PixelBuddyColors.Navy, SkyTime.Night, overcast = false)
        assertTrue(body.luminance() > shade.luminance() && shade.luminance() > PixelBuddyColors.Navy.luminance())
    }

    @Test
    fun `the bright end of the sky needs the text shadow`() {
        // Light text alone is too faint on the orange at the bottom of the default sky ...
        assertTrue(contrast(PixelBuddyColors.Text, PixelBuddyColors.Orange) < 4.5f)
        // ... so every letter has a dark drop shadow, which it stands out against.
        assertReadable(PixelBuddyColors.Text, PixelBuddyColors.Shadow, "text on its shadow")
        assertReadable(PixelBuddyColors.TextMuted, PixelBuddyColors.Shadow, "muted text on its shadow")
    }
}

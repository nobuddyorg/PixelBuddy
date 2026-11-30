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
    fun `the day's storm and dark clouds keep text readable (#101)`() {
        listOf(SkySprites.StormCloud, SkySprites.StormCloudShade, SkySprites.Raindrop).forEach {
            assertReadable(PixelBuddyColors.Text, it, "storm $it")
        }
        SkySprites.palette(SkySprite.StormCloud, 0, PixelBuddyColors.Orange).forEach {
            assertReadable(PixelBuddyColors.Text, it, "storm cloud $it")
        }
        val skies = PixelBuddyColors.Sky + listOf(Color(0xFF14275C), Color(0xFF4F8FBF), Color(0xFFE8865A), Color.White)
        skies.forEach { sky ->
            SkyTime.entries.forEach { time ->
                val (body, shade) = SkySprites.cloudColors(sky, time, overcast = true, dark = true)
                assertReadable(PixelBuddyColors.Text, body, "dark cloud over $sky, $time")
                assertReadable(PixelBuddyColors.Text, shade, "dark cloud underside over $sky, $time")
            }
        }
        // Darker than the grey of overcast weather over the same upper sky, so a busy half hour looks busier.
        val sky = Color(0xFF14275C)
        val grey = SkySprites.cloudColors(sky, SkyTime.Day, overcast = true).first
        assertTrue(
            SkySprites.cloudColors(sky, SkyTime.Day, overcast = true, dark = true).first.luminance() < grey.luminance(),
        )
    }

    @Test
    fun `the lively sky's sprites keep text readable, in every accent colour`() {
        // Birds, the weather, the seasons, the aurora and the saucer with its beam (#81): no exception for the saucer.
        val fixed =
            listOf(SkySprites.Bird, SkySprites.Raindrop, SkySprites.UfoBeam) + SkySprites.Leaves + SkySprites.Aurora
        fixed.forEach { assertReadable(PixelBuddyColors.Text, it, "sprite $it") }
        val accents =
            listOf(
                PixelBuddyColors.Orange,
                Color(0xFFFF6FAE),
                Color(0xFFFFD23F),
                Color(0xFF7CE38B),
                Color(0xFF4FD6E8),
                Color(0xFFB69CFF),
                Color.White,
            )
        val sprites =
            listOf(
                SkySprite.Bird,
                SkySprite.Balloon,
                SkySprite.Blimp,
                SkySprite.PaperPlane,
                SkySprite.Ufo,
                SkySprite.Beam,
            )
        accents.forEach { accent ->
            sprites.forEach { sprite ->
                listOf(0, 1).forEach { level ->
                    SkySprites.palette(sprite, level, accent).forEach {
                        assertReadable(PixelBuddyColors.Text, it, "$sprite in $accent: $it")
                    }
                }
            }
        }
    }

    @Test
    fun `veils over the sky are never brighter than the sky there or the text-safe limit`() {
        // Fog, the rainbow and a lightning flash (#81), over dark, bright, grey and warm skies.
        val skies =
            PixelBuddyColors.Sky +
                listOf(Color(0xFF0B0E24), Color(0xFF14275C), Color(0xFF4F8FBF), Color(0xFF6A6A78), Color.White)
        skies.forEach { sky ->
            val limit = maxOf(sky.luminance(), SkySprites.TEXT_SAFE_LUMINANCE) + 0.001f
            assertTrue(SkySprites.fogColor(sky).luminance() <= limit, "fog over $sky")
            // Snow and fireflies too: light where the sky is, never lighter than it.
            assertTrue(SkySprites.snowColor(sky).luminance() <= limit, "snow over $sky")
            listOf(1, 2).forEach { level ->
                assertTrue(SkySprites.fireflyColor(level, sky).luminance() <= limit, "firefly $level over $sky")
            }
            SkySprites.RainbowBands.indices.forEach { band ->
                assertTrue(SkySprites.rainbowColor(band, sky).luminance() <= limit, "band $band over $sky")
            }
            val alpha = SkySprites.flashAlpha(sky)
            assertTrue(alpha in 0f..SkySprites.FLASH_ALPHA, "flash over $sky: $alpha")
            assertTrue(SkySprites.mix(sky, Color.White, alpha).luminance() <= limit, "flash over $sky")
        }
        // The dark night sky gets the whole flash, a sky that is bright already none.
        assertTrue(SkySprites.flashAlpha(Color(0xFF0B0E24)) == SkySprites.FLASH_ALPHA)
        // Colours have 8 bits a channel: a veil too faint to change one is no flash.
        assertTrue(SkySprites.flashAlpha(PixelBuddyColors.Orange) < 0.01f)
        // A veil still shows: the fog, snow and fireflies are lighter than the dark sky they lie over.
        val navy = PixelBuddyColors.Navy.luminance()
        assertTrue(SkySprites.fogColor(PixelBuddyColors.Navy).luminance() > navy)
        assertTrue(SkySprites.snowColor(PixelBuddyColors.Navy).luminance() > navy)
        assertTrue(SkySprites.fireflyColor(1, PixelBuddyColors.Navy).luminance() > navy)
        assertTrue(
            SkySprites.fireflyColor(2, PixelBuddyColors.Navy).luminance() >
                SkySprites.fireflyColor(1, PixelBuddyColors.Navy).luminance(),
        )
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

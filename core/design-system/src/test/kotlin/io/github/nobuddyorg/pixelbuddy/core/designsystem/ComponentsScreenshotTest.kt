package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertContentEquals

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class ComponentsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `sky without scanlines`() {
        compose.setContent { DitheredSky(Modifier.size(200.dp, 300.dp), scanlines = false) }
        compose.onRoot().captureRoboImage("DitheredSky.png")
    }

    @Test
    fun `sky with scanlines`() {
        compose.setContent { DitheredSky(Modifier.size(200.dp, 300.dp), scanlines = true) }
        compose.onRoot().captureRoboImage("DitheredSky_scanlines.png")
    }

    @Test
    fun `sky from the theme, smooth`() {
        val forest = listOf(Color(0xFF0E1A14), Color(0xFF1F3B2A), Color(0xFF3E6B3F), Color(0xFF6E9A4A))
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(sky = forest, dithering = false)) {
                DitheredSky(Modifier.size(200.dp, 300.dp))
            }
        }
        compose.onRoot().captureRoboImage("DitheredSky_smooth.png")
    }

    @Test
    fun `the wallpaper image matches the sky on screen`() {
        val image = SkyImage.render(30, 40, density = 2f, PixelBuddyColors.Sky, dithering = true, scanlines = true)
        val expected =
            Dither.skyPixels(
                30,
                40,
                block = 3,
                stops = PixelBuddyColors.Sky.map { it.toArgb() }.toIntArray(),
                scanline = SkyImage.Scanline.toArgb(),
            )
        val actual = IntArray(30 * 40).also { image.getPixels(it, 0, 30, 0, 0, 30, 40) }
        assertContentEquals(expected, actual)
    }

    @Test
    fun `clock without shadow and text in the user's size`() {
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(textScale = 1.2f)) {
                Column(Modifier.background(PixelBuddyColors.Navy).padding(16.dp)) {
                    PixelClock("12:34", height = 56.dp, shadow = null)
                    BasicText("Signal", style = PixelText.body)
                }
            }
        }
        compose.onRoot().captureRoboImage("Components_clock_no_shadow.png")
    }

    @Test
    fun `text has a drop shadow of one whole font pixel`() {
        var style: androidx.compose.ui.text.TextStyle? = null
        var fontPx = 0f
        compose.setContent {
            style = PixelText.body
            fontPx = with(androidx.compose.ui.platform.LocalDensity.current) { PixelText.body.fontSize.toPx() }
        }
        compose.waitForIdle()

        val shadow = style!!.shadow!!
        val fontPixel = fontPx / PIXEL_FONT_GRID_PX
        kotlin.test.assertEquals(fontPixel, shadow.offset.x, absoluteTolerance = 0.01f)
        kotlin.test.assertEquals(fontPixel, shadow.offset.y, absoluteTolerance = 0.01f)
        kotlin.test.assertEquals(PixelBuddyColors.Shadow, shadow.color)
        kotlin.test.assertEquals(0f, shadow.blurRadius)
    }

    @Test
    fun `hp bar states and clock`() {
        compose.setContent {
            PixelBuddyTheme {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.background(PixelBuddyColors.Navy).padding(16.dp),
                ) {
                    PixelClock("0123456789", height = 40.dp)
                    HpBar(BatteryState(0, charging = false))
                    HpBar(BatteryState(9, charging = false))
                    HpBar(BatteryState(58, charging = false))
                    HpBar(BatteryState(40, charging = true))
                    HpBar(BatteryState(100, charging = false, full = true))
                }
            }
        }
        compose.onRoot().captureRoboImage("Components.png")
    }

    /** The moving sky (#81) over [colors] at [step], a fixed frame; 12 dp left free at the top, like a status bar. */
    @Composable
    private fun SkyWithSprites(
        scene: SkyScene,
        colors: List<Color>,
        step: Long,
        size: DpSize = DpSize(200.dp, 300.dp),
        moonBand: Dp = 32.dp,
        topInset: Dp = 12.dp,
    ) {
        Box(Modifier.size(size)) {
            DitheredSky(Modifier.fillMaxSize(), colors = colors, scanlines = false)
            MovingSky(
                scene,
                Modifier.fillMaxSize(),
                paused = true,
                topInset = topInset,
                moonBand = moonBand,
                colors = colors,
                state = remember { MovingSkyState(step) },
            )
        }
    }

    @Test
    fun `moving sky at night, calm`() {
        compose.setContent { SkyWithSprites(SkyScene(moonPhase = 0.3f, seed = 1), NightSky, step = 600) }
        compose.onRoot().captureRoboImage("MovingSky_night_calm.png")
    }

    @Test
    fun `moving sky at night, lively, with a shooting star`() {
        val scene = SkyScene(moonPhase = 0.55f, lively = true, seed = 2)
        // A step in the middle of a shooting star's flight, with its whole tail.
        val step =
            (0L until 100_000L).first { s ->
                SkyMotion.frame(scene, s, SkyArea(132, 197)).sprites.count { it.sprite == SkySprite.ShootingStar } ==
                    SkyMotion.TAIL + 1
            } + 2
        compose.setContent { SkyWithSprites(scene, NightSky, step = step) }
        compose.onRoot().captureRoboImage("MovingSky_night_lively.png")
    }

    @Test
    fun `moving sky by day when it is cloudy`() {
        compose.setContent {
            SkyWithSprites(SkyScene(time = SkyTime.Day, weather = SkyWeather.Cloudy, seed = 3), DaySky, step = 900)
        }
        compose.onRoot().captureRoboImage("MovingSky_day_cloudy.png")
    }

    @Test
    fun `the moon's looks through a month, north and south`() {
        compose.setContent {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(false, true).forEach { southern ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (0 until 8).forEach { i ->
                            SkyWithSprites(
                                SkyScene(moonPhase = i / 8f, southern = southern, clouds = false),
                                listOf(Color.Black, Color.Black),
                                step = 0,
                                size = DpSize(40.dp, 40.dp),
                                moonBand = 40.dp,
                                topInset = 0.dp,
                            )
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("MovingSky_moon_phases.png")
    }

    @Test
    fun `accent colour is configurable`() {
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(accent = PixelBuddyColors.HpFull)) {
                Column(Modifier.fillMaxSize().background(PixelBuddyColors.Navy)) {
                    HpBar(BatteryState(40, charging = true), height = 24.dp)
                }
            }
        }
        compose.onRoot().captureRoboImage("HpBar_green_accent.png")
    }
}

/** The sky of a night, as the settings' Night gradient. */
private val NightSky = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))

/** The sky of a day that follows the sun. */
private val DaySky = listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF))

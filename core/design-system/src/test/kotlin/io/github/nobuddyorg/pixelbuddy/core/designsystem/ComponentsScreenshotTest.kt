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
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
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
    fun `the clock faces, and a countdown stays digits with the analog face`() {
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(accent = PixelBuddyColors.DefaultAccent)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.background(PixelBuddyColors.Navy).padding(16.dp),
                ) {
                    ClockFace.entries.forEach { face ->
                        PixelClock("21:09", height = 56.dp, time = java.time.LocalTime.of(21, 9), face = face)
                    }
                    PixelClock("0:25", height = 40.dp, face = ClockFace.Analog)
                }
            }
        }
        compose.onNodeWithContentDescription("0:25").assertExists()
        compose.onRoot().captureRoboImage("Components_clock_faces.png")
    }

    @Test
    fun `the clock face comes from the theme`() {
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(clockFace = ClockFace.Analog)) {
                Box(Modifier.background(PixelBuddyColors.Navy)) {
                    PixelClock("10:10", height = 48.dp, time = java.time.LocalTime.of(10, 10))
                }
            }
        }
        // 1.5 × the digits' height across.
        compose.onNodeWithContentDescription("10:10").assertWidthIsEqualTo(72.dp).assertHeightIsEqualTo(72.dp)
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

    @Test
    fun `smooth battery states, also from the theme`() {
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(smoothSymbols = true)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.background(PixelBuddyColors.Navy).padding(16.dp),
                ) {
                    HpBar(BatteryState(0, charging = false))
                    HpBar(BatteryState(9, charging = false))
                    HpBar(BatteryState(58, charging = false))
                    HpBar(BatteryState(40, charging = true))
                    HpBar(BatteryState(100, charging = false, full = true))
                    HpBar(BatteryState(40, charging = true), height = 24.dp)
                }
            }
        }
        compose.onRoot().captureRoboImage("Components_smooth_battery.png")
    }

    /**
     * The moving sky (#81) over [colors] at [step], a fixed frame; 12 dp left free at the top, like a status bar. A
     * rainbow is all there already.
     */
    @Composable
    private fun SkyWithSprites(
        scene: SkyScene,
        colors: List<Color>,
        step: Long,
        size: DpSize = DpSize(200.dp, 300.dp),
        moonBand: Dp = 32.dp,
        topInset: Dp = 12.dp,
        scanlines: Boolean = false,
    ) {
        Box(Modifier.size(size)) {
            DitheredSky(Modifier.fillMaxSize(), colors = colors, scanlines = scanlines)
            MovingSky(
                scene,
                Modifier.fillMaxSize(),
                paused = true,
                topInset = topInset,
                moonBand = moonBand,
                colors = colors,
                scanlines = scanlines,
                state = remember { MovingSkyState(step).apply { rainbowSince(scene, step - SkyMotion.RAINBOW_FADE) } },
            )
        }
    }

    /** The sky of [SkyWithSprites] in sky pixels: 132 × 197, the top 8 rows free, the moon's strip below them. */
    private val shotArea = SkyArea(width = 132, height = 197, top = 8, moonBand = 20, visibleWidth = 131)

    /** The first step at which the frame of [scene] in the screenshots' sky has what [wanted] asks for. */
    private fun stepWith(
        scene: SkyScene,
        wanted: (SkyFrame) -> Boolean,
    ): Long = (0L until 2_000_000L).first { wanted(SkyMotion.frame(scene, it, shotArea)) }

    /** Whether all of [sprite] is in the sky, none of it cut off at an edge. */
    private fun PlacedSprite.whole() = x >= 0 && x + sprite.width <= shotArea.visibleWidth

    @Test
    fun `moving sky by day with a flock of birds and a balloon`() {
        val scene = SkyScene(time = SkyTime.Day, season = SkySeason.Spring, lively = true, seed = 4)
        val step =
            stepWith(scene) { frame ->
                val birds = frame.sprites.filter { it.sprite == SkySprite.Bird }
                birds.size >= 4 && birds.all { it.whole() } &&
                    frame.sprites.any { it.sprite == SkySprite.Balloon && it.whole() }
            }
        compose.setContent { SkyWithSprites(scene, DaySky, step = step) }
        compose.onRoot().captureRoboImage("MovingSky_day_birds_balloon.png")
    }

    @Test
    fun `moving sky by day with a blimp and a paper plane`() {
        val scene = SkyScene(time = SkyTime.Day, season = SkySeason.Spring, lively = true, clouds = false, seed = 4)
        val blimp = stepWith(scene) { frame -> frame.sprites.any { it.sprite == SkySprite.Blimp && it.whole() } }
        val plane = stepWith(scene) { frame -> frame.sprites.any { it.sprite == SkySprite.PaperPlane && it.whole() } }
        compose.setContent {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SkyWithSprites(scene, DaySky, step = blimp, size = DpSize(200.dp, 150.dp))
                SkyWithSprites(scene, DaySky, step = plane, size = DpSize(200.dp, 150.dp))
            }
        }
        compose.onRoot().captureRoboImage("MovingSky_day_blimp_plane.png")
    }

    @Test
    fun `moving sky at night with the saucer and its beam`() {
        val scene = SkyScene(moonPhase = 0.8f, season = SkySeason.Spring, lively = true, seed = 6)
        val step =
            stepWith(scene) { frame ->
                frame.sprites.any { it.sprite == SkySprite.Beam && it.level == SkyMotion.BEAM_LEVELS } &&
                    frame.sprites.any { it.sprite == SkySprite.Ufo && it.whole() }
            }
        compose.setContent { SkyWithSprites(scene, NightSky, step = step, scanlines = true) }
        compose.onRoot().captureRoboImage("MovingSky_night_ufo.png")
    }

    @Test
    fun `moving sky in the rain`() {
        compose.setContent {
            SkyWithSprites(SkyScene(time = SkyTime.Day, weather = SkyWeather.Rain, lively = true), DaySky, step = 300)
        }
        compose.onRoot().captureRoboImage("MovingSky_rain.png")
    }

    @Test
    fun `moving sky in a thunderstorm, at a lightning flash`() {
        val scene = SkyScene(weather = SkyWeather.Thunder, lively = true, seed = 11)
        val step = stepWith(scene) { it.flash }
        compose.setContent { SkyWithSprites(scene, NightSky, step = step) }
        compose.onRoot().captureRoboImage("MovingSky_thunder_flash.png")
    }

    @Test
    fun `moving sky with a rainbow after the rain`() {
        val scene =
            SkyScene(
                time = SkyTime.Day,
                weather = SkyWeather.PartlyCloudy,
                rainJustStopped = true,
                lively = true,
                seed = 3,
            )
        compose.setContent { SkyWithSprites(scene, DaySky, step = 900) }
        compose.onRoot().captureRoboImage("MovingSky_rainbow.png")
    }

    @Test
    fun `moving sky on a winter night with snowflakes and an aurora`() {
        val aurora = (0..100).first { SkyMotion.auroraNight(SkyScene(season = SkySeason.Winter, seed = it)) }
        val scene = SkyScene(moonPhase = 0.45f, season = SkySeason.Winter, lively = true, seed = aurora)
        compose.setContent { SkyWithSprites(scene, NightSky, step = 600) }
        compose.onRoot().captureRoboImage("MovingSky_winter_aurora_snow.png")
    }

    @Test
    fun `moving sky in the fog`() {
        compose.setContent {
            SkyWithSprites(
                SkyScene(time = SkyTime.Day, weather = SkyWeather.Fog, lively = true, seed = 2),
                DaySky,
                step = 600,
            )
        }
        compose.onRoot().captureRoboImage("MovingSky_fog.png")
    }

    @Test
    fun `moving sky on a summer evening with fireflies`() {
        val scene = SkyScene(time = SkyTime.Dusk, season = SkySeason.Summer, lively = true, seed = 3)
        val step = stepWith(scene) { frame -> frame.sprites.count { it.sprite == SkySprite.Firefly } >= 5 }
        compose.setContent { SkyWithSprites(scene, PixelBuddyColors.Sky, step = step) }
        compose.onRoot().captureRoboImage("MovingSky_fireflies.png")
    }

    @Test
    fun `moving sky on an autumn day with falling leaves`() {
        val scene = SkyScene(time = SkyTime.Day, season = SkySeason.Autumn, lively = true, birds = false, seed = 5)
        compose.setContent { SkyWithSprites(scene, DaySky, step = 400) }
        compose.onRoot().captureRoboImage("MovingSky_autumn_leaves.png")
    }

    @Test
    fun `moving sky at night, calm`() {
        compose.setContent { SkyWithSprites(SkyScene(moonPhase = 0.3f, seed = 1), NightSky, step = 600) }
        compose.onRoot().captureRoboImage("MovingSky_night_calm.png")
    }

    @Test
    fun `moving sky at night, lively, with a shooting star`() {
        // In spring: the seasons' elements have screenshots of their own.
        val scene = SkyScene(moonPhase = 0.55f, season = SkySeason.Spring, lively = true, seed = 2)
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
    fun `the day on the sky - calm, busy, a limit near and a calm evening (#101)`() {
        // Home with only "Reacts to your day" on: one still picture each, no moving sky of its own.
        val skies =
            listOf(
                Triple(SkyTime.Day, SkyHabit(0), DaySky),
                Triple(SkyTime.Day, SkyHabit(3), DaySky),
                Triple(SkyTime.Day, SkyHabit(1, storm = true), DaySky),
                Triple(SkyTime.Night, SkyHabit(0, starry = true), NightSky),
            )
        compose.setContent {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                skies.forEach { (time, habit, colors) ->
                    val scene =
                        SkyScene(time = time, clouds = false, nightSky = false, seed = 1, habit = habit, still = true)
                    SkyWithSprites(scene, colors, step = 0, size = DpSize(100.dp, 140.dp), moonBand = 16.dp)
                }
            }
        }
        compose.onRoot().captureRoboImage("MovingSky_habits.png")
    }

    @Test
    fun `the storm cloud of a limit near, over the calm moving sky by day (#101)`() {
        val scene = SkyScene(time = SkyTime.Day, seed = 4, habit = SkyHabit(1, storm = true))
        // Where it has drifted to the middle, its rain on the way down.
        val middle = shotArea.width / 3..shotArea.width / 2
        val step =
            stepWith(scene) { frame -> frame.sprites.any { it.sprite == SkySprite.StormCloud && it.x in middle } }
        compose.setContent { SkyWithSprites(scene, DaySky, step = step) }
        compose.onRoot().captureRoboImage("MovingSky_storm.png")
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
    fun `the pixel pet's frames, on a dark and on the orange sky (#94)`() = petFrames(PetLook.Critter, "PixelPet.png")

    @Test
    fun `the pup's frames (#323)`() = petFrames(PetLook.Pup, "PixelPet_pup.png")

    @Test
    fun `the bunny's frames (#323)`() = petFrames(PetLook.Bunny, "PixelPet_bunny.png")

    @Test
    fun `the robot's frames (#323)`() = petFrames(PetLook.Robot, "PixelPet_robot.png")

    @Test
    fun `the slime's frames (#323)`() = petFrames(PetLook.Slime, "PixelPet_slime.png")

    @Test
    fun `the baby dragon's frames (#325)`() = petFrames(PetLook.BabyDragon, "PixelPet_baby_dragon.png")

    @Test
    fun `the ghost's frames (#325)`() = petFrames(PetLook.Ghost, "PixelPet_ghost.png")

    @Test
    fun `the owl's frames (#325)`() = petFrames(PetLook.Owl, "PixelPet_owl.png")

    @Test
    fun `the frog's frames (#325)`() = petFrames(PetLook.Frog, "PixelPet_frog.png")

    @Test
    fun `the penguin's frames (#325)`() = petFrames(PetLook.Penguin, "PixelPet_penguin.png")

    @Test
    fun `the hamster's frames (#325)`() = petFrames(PetLook.Hamster, "PixelPet_hamster.png")

    @Test
    fun `the crab's frames (#325)`() = petFrames(PetLook.Crab, "PixelPet_crab.png")

    @Test
    fun `the octopus's frames (#325)`() = petFrames(PetLook.Octopus, "PixelPet_octopus.png")

    /** Every frame of [look], in Ember and Snow, the two that come closest to a sky: the outline keeps them apart. */
    private fun petFrames(
        look: PetLook,
        name: String,
    ) {
        val ember = PetColors(Color(0xFFFF8A3D), Color(0xFFFFC27A))
        val snow = PetColors(Color(0xFFF2EEFF), Color(0xFFB4ADCF))
        compose.setContent {
            Column {
                listOf(PixelBuddyColors.Navy to ember, PixelBuddyColors.Orange to ember, PixelBuddyColors.Navy to snow)
                    .forEach { (sky, colors) ->
                        Column(Modifier.background(sky).padding(4.dp)) {
                            PetFrame.entries.chunked(PET_FRAMES_PER_ROW).forEach { frames ->
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    frames.forEach { frame ->
                                        PixelPet(frame = { frame }, colors = colors, look = look)
                                    }
                                }
                            }
                        }
                    }
            }
        }
        compose.onRoot().captureRoboImage(name)
    }

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings with the pet - treat, brush, ball and bath, on a dark and on the orange sky`() =
        petProps(PetLook.Critter, "PixelPet_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the pup (#323)`() = petProps(PetLook.Pup, "PixelPet_pup_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the bunny (#323)`() = petProps(PetLook.Bunny, "PixelPet_bunny_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the robot (#323)`() = petProps(PetLook.Robot, "PixelPet_robot_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the slime (#323)`() = petProps(PetLook.Slime, "PixelPet_slime_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the baby dragon (#325)`() =
        petProps(PetLook.BabyDragon, "PixelPet_baby_dragon_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the ghost (#325)`() = petProps(PetLook.Ghost, "PixelPet_ghost_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the owl (#325)`() = petProps(PetLook.Owl, "PixelPet_owl_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the frog (#325)`() = petProps(PetLook.Frog, "PixelPet_frog_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the penguin (#325)`() = petProps(PetLook.Penguin, "PixelPet_penguin_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the hamster (#325)`() = petProps(PetLook.Hamster, "PixelPet_hamster_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the crab (#325)`() = petProps(PetLook.Crab, "PixelPet_crab_props.png")

    @Test
    @Config(qualifiers = PROPS_SCREEN)
    fun `what a care brings, with the octopus (#325)`() = petProps(PetLook.Octopus, "PixelPet_octopus_props.png")

    /** [look] with what each care brings, as its script places it. */
    private fun petProps(
        look: PetLook,
        name: String,
    ) {
        val ember = PetColors(Color(0xFFFF8A3D), Color(0xFFFFC27A))
        val snow = PetColors(Color(0xFFF2EEFF), Color(0xFFB4ADCF))
        // Each as its script places it: by its side, at its mouth, by its cheek, over its ears, in front, on its head.
        val scenes =
            listOf(
                PetFrame.Look to listOf(PetPropAt(PetProp.Drumstick, 11, 3)),
                PetFrame.Munch to listOf(PetPropAt(PetProp.DrumstickHeld, 4, 9)),
                PetFrame.MunchDown to listOf(PetPropAt(PetProp.DrumstickBitten, 8, 9)),
                PetFrame.Munch to listOf(PetPropAt(PetProp.Bone, 8, 9)),
                PetFrame.LookUp to listOf(PetPropAt(PetProp.BoneTurned, 16, -4)),
                PetFrame.Purr to listOf(PetPropAt(PetProp.Brush, 3, 0, onHead = true)),
                PetFrame.Happy to listOf(PetPropAt(PetProp.Sparkle, 1, -1)),
                PetFrame.Happy to listOf(PetPropAt(PetProp.SparkleOther, 1, -1)),
                PetFrame.Look to listOf(PetPropAt(PetProp.Ball, 15, 10)),
                PetFrame.Look to listOf(PetPropAt(PetProp.BallQuarter, 15, 4)),
                PetFrame.Look to listOf(PetPropAt(PetProp.BallFlat, 14, 12)),
                PetFrame.Walk to listOf(PetPropAt(PetProp.BallHeld, 4, 8)),
                PetFrame.WalkStep to listOf(PetPropAt(PetProp.BallHeld, 4, 8)),
                PetFrame.LookAbove to listOf(PetPropAt(PetProp.BallHalf, 4, -9, onHead = true)),
                PetFrame.Purr to listOf(PetPropAt(PetProp.BallFlat, 3, -1, onHead = true)),
                PetFrame.LookAbove to listOf(PetPropAt(PetProp.BallThreeQuarters, 4, -6, onHead = true)),
                PetFrame.Happy to listOf(PetPropAt(PetProp.Ball, 4, -4, onHead = true)),
                PetFrame.Squint to listOf(PetPropAt(PetProp.Drop, 2, -4), PetPropAt(PetProp.Drop, 7, -1)),
                PetFrame.LookAbove to
                    listOf(PetPropAt(PetProp.BottleSqueezed, 3, -11), PetPropAt(PetProp.Blob, 5, -2)),
                PetFrame.LookAbove to listOf(PetPropAt(PetProp.Bottle, 3, -11)),
                PetFrame.Happy to listOf(PetPropAt(PetProp.Foam, 0, 0), PetPropAt(PetProp.Bubble, 3, -5)),
                PetFrame.Squint to listOf(PetPropAt(PetProp.FoamOther, 0, 0), PetPropAt(PetProp.Bubble, 8, -3)),
                PetFrame.Squint to listOf(PetPropAt(PetProp.FoamLittle, 0, 0), PetPropAt(PetProp.Drop, 5, -4)),
                PetFrame.Squint to listOf(PetPropAt(PetProp.Splash, -4, 2)),
                PetFrame.Blink to listOf(PetPropAt(PetProp.SplashOther, -4, 2)),
                PetFrame.Sleep to listOf(PetPropAt(PetProp.Blanket, 0, 10)),
                PetFrame.Grin to
                    listOf(
                        PetPropAt(PetProp.Toothbrush, -3, 9),
                        PetPropAt(PetProp.Froth, 9, 9),
                        PetPropAt(PetProp.Bubble, 12, 4),
                    ),
                PetFrame.Chew to listOf(PetPropAt(PetProp.Glass, 7, 8)),
            )
        compose.setContent {
            Column {
                listOf(PixelBuddyColors.Navy to ember, PixelBuddyColors.Orange to ember, PixelBuddyColors.Navy to snow)
                    .forEach { (sky, colors) ->
                        Column(
                            Modifier.background(sky).padding(start = 4.dp, top = 40.dp, end = 24.dp, bottom = 4.dp),
                        ) {
                            scenes.chunked(PET_FRAMES_PER_ROW).forEach { row ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                                    modifier = Modifier.padding(top = 36.dp),
                                ) {
                                    row.forEach { (frame, props) ->
                                        PixelPet(frame = { frame }, colors = colors, props = { props }, look = look)
                                    }
                                }
                            }
                        }
                    }
            }
        }
        compose.onRoot().captureRoboImage(name)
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

/** Six pets at their size on home side by side fit the S24's width. */
private const val PET_FRAMES_PER_ROW = 6

/** Tall enough for all three skies of what a care brings, the Snow one too. */
private const val PROPS_SCREEN = "w411dp-h1440dp-420dpi"

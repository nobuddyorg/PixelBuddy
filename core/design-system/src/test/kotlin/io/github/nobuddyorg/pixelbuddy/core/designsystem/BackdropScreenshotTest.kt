package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The worlds behind home (#303) on a whole phone screen, over the sky as home has it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class BackdropScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Composable
    private fun World(
        scene: BackdropScene,
        colors: List<Color> = PixelBuddyColors.Sky,
        step: Long = 0,
        scanlines: Boolean = false,
    ) {
        Box(Modifier.fillMaxSize()) {
            DitheredSky(Modifier.fillMaxSize(), colors = colors, scanlines = scanlines)
            Backdrop(
                scene,
                Modifier.fillMaxSize(),
                paused = true,
                colors = colors,
                scanlines = scanlines,
                startStep = step,
            )
        }
    }

    /** The first step at which [world]'s frame on this screen (274 × 594 sky pixels) has what [wanted] asks for. */
    private fun stepWith(
        world: BackdropWorld,
        motion: BackdropMotion,
        colors: List<Color>,
        wanted: (BackdropFrame) -> Boolean,
    ): Long {
        val art = BackdropWorlds.art(world, BackdropArea.of(274, 594), BackdropTones(colors, dithering = true))
        return (0L until 100_000L).first { wanted(art.frame(it, motion)) }
    }

    @Test
    fun `pirate island at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.PirateIsland)) }
        compose.onRoot().captureRoboImage("Backdrop_pirate_island.png")
    }

    @Test
    fun `pirate island at night, lively`() {
        compose.setContent {
            World(
                BackdropScene(BackdropWorld.PirateIsland, BackdropMotion.Lively),
                NightSky,
                step = 5,
                scanlines = true,
            )
        }
        compose.onRoot().captureRoboImage("Backdrop_pirate_island_night.png")
    }

    @Test
    fun `pirate island by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.PirateIsland, BackdropMotion.Calm), DaySky, step = 3) }
        compose.onRoot().captureRoboImage("Backdrop_pirate_island_day.png")
    }

    @Test
    fun `tentacle cartoon at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.TentacleCartoon)) }
        compose.onRoot().captureRoboImage("Backdrop_tentacle_cartoon.png")
    }

    @Test
    fun `tentacle cartoon at night, waving, with smoke`() {
        val step =
            stepWith(BackdropWorld.TentacleCartoon, BackdropMotion.Lively, NightSky) { frame ->
                frame.pictures.size >= 5 && curled(frame)
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.TentacleCartoon, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_tentacle_cartoon_night.png")
    }

    /** The tentacle is out with its tip curled right round: so far down that its top rows are clear. */
    private fun curled(frame: BackdropFrame): Boolean {
        val tentacle = frame.pictures.first().picture
        return tentacle.width == TENTACLE &&
            (0 until CURLED).all { y -> (0 until tentacle.width).all { tentacle[it, y] == 0 } }
    }

    @Test
    fun `tentacle cartoon by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.TentacleCartoon), DaySky) }
        compose.onRoot().captureRoboImage("Backdrop_tentacle_cartoon_day.png")
    }

    @Test
    fun `noir city at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.NoirCity)) }
        compose.onRoot().captureRoboImage("Backdrop_noir_city.png")
    }

    @Test
    fun `noir city at night, lively, with lightning and a car`() {
        val step =
            stepWith(BackdropWorld.NoirCity, BackdropMotion.Lively, NightSky) { frame ->
                val bolt = frame.pictures.any { it.after == NOIR_FAR && it.picture.width <= NOIR_BOLT_WIDTH }
                // The car, besides the one lamp, on the street past the office.
                val car =
                    frame.pictures
                        .filter { it.after == NOIR_STREET }
                        .drop(1)
                        .firstOrNull()
                bolt && car != null && car.x in NOIR_CAR_FROM..NOIR_CAR_TO
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.NoirCity, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_noir_city_night.png")
    }

    @Test
    fun `noir city by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.NoirCity, BackdropMotion.Calm), DaySky, step = 3) }
        compose.onRoot().captureRoboImage("Backdrop_noir_city_day.png")
    }

    @Test
    fun `haunted mansion at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.HauntedMansion)) }
        compose.onRoot().captureRoboImage("Backdrop_haunted_mansion.png")
    }

    @Test
    fun `haunted mansion at night, lively, with the ghost and bats`() {
        val step =
            stepWith(BackdropWorld.HauntedMansion, BackdropMotion.Lively, NightSky) { frame ->
                val ghost =
                    frame.pictures.firstOrNull {
                        it.picture.width == GHOST_WIDTH &&
                            it.picture.height == GHOST_HEIGHT
                    }
                val bats = frame.pictures.count { it.picture.width == BAT_WIDTH && it.picture.height == BAT_HEIGHT }
                ghost != null && ghost.x in GHOST_FROM..GHOST_TO && bats == BATS
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.HauntedMansion, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_haunted_mansion_night.png")
    }

    @Test
    fun `haunted mansion by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.HauntedMansion, BackdropMotion.Calm), DaySky, step = 3) }
        compose.onRoot().captureRoboImage("Backdrop_haunted_mansion_day.png")
    }

    private companion object {
        const val TENTACLE = 32

        /** A tentacle curled right round leaves this many of its picture's top rows clear. */
        const val CURLED = 8

        /** The noir city's street layer, and where its car is well in sight on this screen. */
        const val NOIR_STREET = 1

        /** The noir city's far skyline, which the lightning lights, and its bolts' width. */
        const val NOIR_FAR = 0
        const val NOIR_BOLT_WIDTH = 11
        const val NOIR_CAR_FROM = 50
        const val NOIR_CAR_TO = 90

        /** The haunted mansion's ghost and bats, and where the ghost is well in sight on the slope. */
        const val GHOST_WIDTH = 9
        const val GHOST_HEIGHT = 10
        const val GHOST_FROM = 50
        const val GHOST_TO = 70
        const val BAT_WIDTH = 7
        const val BAT_HEIGHT = 3
        const val BATS = 3
        val NightSky = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))
        val DaySky = listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF))
    }
}

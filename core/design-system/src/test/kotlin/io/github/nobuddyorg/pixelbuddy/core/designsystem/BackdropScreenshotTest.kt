package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
        // Built in the first frame, so the picture has it.
        CompositionLocalProvider(LocalBackdropBuilds provides BackdropBuilds.Now) {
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
    fun `tentacle cartoon at night, bouncing up between the houses, with smoke`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.TentacleCartoon,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as TentacleCartoon
        // Well up out of the knoll and curled over, while the chimneys puff.
        val step =
            (0L until 100_000L).first { step ->
                val frame = art.frame(step, BackdropMotion.Lively)
                val tentacle = frame.pictures.firstOrNull { it.picture in art.tentacleLooks }
                tentacle != null &&
                    tentacle.after == TENTACLE_HILLS &&
                    tentacle.picture.height >= TENTACLE_TALL &&
                    tentacle.picture.width * 2 >= tentacle.picture.height &&
                    frame.pictures.count { it.picture in art.smokeLooks } >= SMOKE_PUFFS
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.TentacleCartoon, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_tentacle_cartoon_night.png")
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
        val art =
            BackdropWorlds.art(
                BackdropWorld.HauntedMansion,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as HauntedMansion
        val step =
            (0L until 100_000L).first { step ->
                val frame = art.frame(step, BackdropMotion.Lively)
                val ghost = frame.pictures.firstOrNull { it.picture in art.ghostLooks }
                val bats = frame.pictures.count { it.picture in art.batLooks }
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

    @Test
    fun `forest at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.Forest)) }
        compose.onRoot().captureRoboImage("Backdrop_forest.png")
    }

    @Test
    fun `forest at night, lively, with falling leaves and fireflies`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.Forest,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as Forest
        val step =
            (0L until 100_000L).first { step ->
                val frame = art.frame(step, BackdropMotion.Lively)
                // Leaves well out of the canopy, and fireflies glowing.
                val leaves = frame.pictures.count { it.picture in art.leafLooks && it.y in LEAVES_FROM..LEAVES_TO }
                val fireflies = frame.pictures.count { it.picture in art.fireflyLooks.drop(2) }
                leaves >= 2 && fireflies >= FIREFLIES
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.Forest, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_forest_night.png")
    }

    @Test
    fun `forest by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.Forest, BackdropMotion.Calm), DaySky, step = 3) }
        compose.onRoot().captureRoboImage("Backdrop_forest_day.png")
    }

    @Test
    fun `mine at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.Mine)) }
        compose.onRoot().captureRoboImage("Backdrop_mine.png")
    }

    @Test
    fun `mine at night, lively, with the cart out and sparks flying`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.Mine,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as Mine
        val parked =
            art
                .frame(0, BackdropMotion.Still)
                .pictures
                .first { it.picture in art.cartLooks }
                .x
        // The cart rolled out of the tunnel and on past where it stands, while the forge throws up its sparks.
        val step =
            (0L until 100_000L).first { step ->
                val frame = art.frame(step, BackdropMotion.Lively)
                val cart = frame.pictures.firstOrNull { it.picture in art.cartLooks }
                cart != null &&
                    cart.x - parked in CART_FROM..CART_TO &&
                    frame.pictures.count { it.picture in art.sparkLooks } >= SPARKS
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.Mine, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_mine_night.png")
    }

    @Test
    fun `mine by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.Mine, BackdropMotion.Calm), DaySky, step = 3) }
        compose.onRoot().captureRoboImage("Backdrop_mine_day.png")
    }

    @Test
    fun `lava castle at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.LavaCastle)) }
        compose.onRoot().captureRoboImage("Backdrop_lava_castle.png")
    }

    @Test
    fun `lava castle at night, lively, with the dragon crossing and embers rising`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.LavaCastle,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as LavaCastle
        // The dragon well in sight in the gap right of the castle, its wings up, while embers rise off the lake.
        val step =
            (0L until 100_000L).first { step ->
                val frame = art.frame(step, BackdropMotion.Lively)
                val dragon = frame.pictures.firstOrNull { it.picture in art.dragonLooks }
                dragon != null &&
                    dragon.x in DRAGON_FROM..DRAGON_TO &&
                    dragon.picture === art.dragonLooks[0] &&
                    frame.pictures.count { it.picture in art.emberLooks } >= EMBERS
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.LavaCastle, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_lava_castle_night.png")
    }

    @Test
    fun `lava castle by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.LavaCastle, BackdropMotion.Calm), DaySky, step = 3) }
        compose.onRoot().captureRoboImage("Backdrop_lava_castle_day.png")
    }

    @Test
    fun `sunken city at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.SunkenCity)) }
        compose.onRoot().captureRoboImage("Backdrop_sunken_city.png")
    }

    @Test
    fun `sunken city at night, lively, with a school of fish crossing and bubbles rising`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.SunkenCity,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as SunkenCity
        // The school well in sight over the broken arch, swimming right, while bubbles rise.
        val step =
            (0L until 100_000L).first { step ->
                val frame = art.frame(step, BackdropMotion.Lively)
                val leader = frame.pictures.firstOrNull { it.picture in art.fishLooks }
                leader != null &&
                    leader.x in SCHOOL_FROM..SCHOOL_TO &&
                    leader.picture in art.fishLooks.take(2) &&
                    frame.pictures.count { it.picture in art.bubbleLooks } >= BUBBLES
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.SunkenCity, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_sunken_city_night.png")
    }

    @Test
    fun `sunken city by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.SunkenCity, BackdropMotion.Calm), DaySky, step = 3) }
        compose.onRoot().captureRoboImage("Backdrop_sunken_city_day.png")
    }

    @Test
    fun `desert at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.Desert)) }
        compose.onRoot().captureRoboImage("Backdrop_desert.png")
    }

    @Test
    fun `desert at night, lively, with sand blowing off the crests and the worm out of the sand`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.Desert,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as Desert
        // The worm at its highest, far off, while wisps of sand stream off the near crests.
        val highest = art.wormLooks[art.wormLooks.size / 2]
        val step =
            (0L until 100_000L).first { step ->
                val pictures = art.frame(step, BackdropMotion.Lively).pictures
                pictures.any { it.picture === highest } && pictures.count { it.picture in art.sandLooks } >= WORM_WISPS
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.Desert, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_desert_night.png")
    }

    @Test
    fun `desert by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.Desert, BackdropMotion.Calm), DaySky, step = 3) }
        compose.onRoot().captureRoboImage("Backdrop_desert_day.png")
    }

    @Test
    fun `synthwave highway at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.SynthwaveHighway)) }
        compose.onRoot().captureRoboImage("Backdrop_synthwave_highway.png")
    }

    @Test
    fun `synthwave highway at night, lively, with a car's tail lights receding and the grid on its way`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.SynthwaveHighway,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as SynthwaveHighway
        // The tail lights well up the road, still a pair, while the grid's rows are halfway between two looks' ends.
        val step =
            (0L until 100_000L).first { step ->
                val frame = art.frame(step, BackdropMotion.Lively)
                val lights = frame.pictures.filter { it.picture in art.lightLooks }
                val ground = frame.pictures.first { it.picture in art.groundLooks }
                lights.size == 2 &&
                    lights[0].y - art.horizon in LIGHTS_FROM..LIGHTS_TO &&
                    art.groundLooks.indexOf(ground.picture) == art.groundLooks.size / 2
            }
        compose.setContent {
            World(
                BackdropScene(BackdropWorld.SynthwaveHighway, BackdropMotion.Lively),
                NightSky,
                step,
                scanlines = true,
            )
        }
        compose.onRoot().captureRoboImage("Backdrop_synthwave_highway_night.png")
    }

    @Test
    fun `synthwave highway by day`() {
        compose.setContent {
            World(BackdropScene(BackdropWorld.SynthwaveHighway, BackdropMotion.Calm), DaySky, step = 3)
        }
        compose.onRoot().captureRoboImage("Backdrop_synthwave_highway_day.png")
    }

    @Test
    fun `space at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.Space)) }
        compose.onRoot().captureRoboImage("Backdrop_space.png")
    }

    @Test
    fun `space at night, lively, with the saucer crossing and a shooting star`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.Space,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as Space
        // The saucer well in sight left of the planet while a shooting star streaks, whole with its tail.
        val step =
            (0L until 100_000L).first { step ->
                val pictures = art.frame(step, BackdropMotion.Lively).pictures
                pictures.any { it.picture in art.saucerLooks && it.x in SAUCER_FROM..SAUCER_TO } &&
                    pictures.any { it.picture === art.shootLooks[1] }
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.Space, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_space_night.png")
    }

    @Test
    fun `space by day`() {
        compose.setContent { World(BackdropScene(BackdropWorld.Space, BackdropMotion.Calm), DaySky, step = 3) }
        compose.onRoot().captureRoboImage("Backdrop_space_day.png")
    }

    @Test
    fun `arabian nights at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.ArabianNights)) }
        compose.onRoot().captureRoboImage("Backdrop_arabian_nights.png")
    }

    @Test
    fun `arabian nights at night, lively, the genie risen from its lamp and the flying carpet over the city`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.ArabianNights,
                BackdropArea.of(274, 594),
                BackdropTones(NightSky, dithering = true),
            ) as ArabianNights
        // The genie hovering over its lamp, all of it formed, while the carpet passes over the city on the right.
        val hovering = art.genieLooks.takeLast(GENIE_HOVERS)
        val carpets = art.carpetLooks + art.carpetLooksBack
        val step =
            (0L until 100_000L).first { step ->
                val pictures = art.frame(step, BackdropMotion.Lively).pictures
                pictures.any { it.picture in hovering } &&
                    pictures.any { it.picture in carpets && it.x in CARPET_FROM..CARPET_TO }
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.ArabianNights, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_arabian_nights_night.png")
    }

    @Test
    fun `arabian nights by day, lively, with birds crossing and a puff from the oil lamp`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.ArabianNights,
                BackdropArea.of(274, 594),
                BackdropTones(DaySky, dithering = true),
            ) as ArabianNights
        val step =
            (0L until 100_000L).first { step ->
                val pictures = art.frame(step, BackdropMotion.Lively).pictures
                pictures.any { it.picture in art.flockLooks && it.x in FLOCK_FROM..FLOCK_TO } &&
                    pictures.any { it.picture === art.puffLooks[2] }
            }
        compose.setContent { World(BackdropScene(BackdropWorld.ArabianNights, BackdropMotion.Lively), DaySky, step) }
        compose.onRoot().captureRoboImage("Backdrop_arabian_nights_day.png")
    }

    @Test
    fun `arabian nights by day, lively, the genie hovering over its lamp`() {
        val art =
            BackdropWorlds.art(
                BackdropWorld.ArabianNights,
                BackdropArea.of(274, 594),
                BackdropTones(DaySky, dithering = true),
            ) as ArabianNights
        // By day the genie is smoke and cloth in daylight: his outline and billows must still read over the terrace.
        val hovering = art.genieLooks.takeLast(GENIE_HOVERS)
        val step =
            (0L until 100_000L).first { step ->
                art.frame(step, BackdropMotion.Lively).pictures.any { it.picture in hovering }
            }
        compose.setContent { World(BackdropScene(BackdropWorld.ArabianNights, BackdropMotion.Lively), DaySky, step) }
        compose.onRoot().captureRoboImage("Backdrop_arabian_nights_day_genie.png")
    }

    @Test
    fun `mushroom land at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.MushroomLand)) }
        compose.onRoot().captureRoboImage("Backdrop_mushroom_land.png")
    }

    @Test
    fun `mushroom land at night, lively, with the critter hopping along the ledge and fireflies out`() {
        val step =
            mushroomStep(NightSky) { frame ->
                val along = ledgeX + CRITTER_IN until CRITTER_TO
                frame.pictures.any { it.picture in critterLooks && it.x in along } &&
                    frame.pictures.count { it.picture in fireflyLooks } >= FIREFLIES
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.MushroomLand, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_mushroom_land_night.png")
    }

    @Test
    fun `mushroom land by day, lively, the hero bumping the golden block from below as the coin pops out`() {
        val step =
            mushroomStep(DaySky) { frame ->
                val block = frame.pictures.single { it.picture === goldBlock }
                frame.pictures.any { it.picture in heroLooks && it.y == block.y + goldBlock.height - 1 } &&
                    frame.pictures.any { it.picture in coinLooks && it.y < goldAt.second - COIN_OUT }
            }
        compose.setContent { World(BackdropScene(BackdropWorld.MushroomLand, BackdropMotion.Lively), DaySky, step) }
        compose.onRoot().captureRoboImage("Backdrop_mushroom_land_day.png")
    }

    /**
     * The first lively step at which mushroom land on this screen has what [wanted] asks for, by its own sprites. The
     * screen's 1079 × 2339 pixels in whole sky pixels of 4 (1.5 dp at 420 dpi, rounded) are 270 × 585 sky pixels.
     */
    private fun mushroomStep(
        colors: List<Color>,
        wanted: MushroomLand.(BackdropFrame) -> Boolean,
    ): Long {
        val area = BackdropArea.of(SCREEN_WIDTH, SCREEN_HEIGHT)
        val tones = BackdropTones(colors, dithering = true)
        val art = BackdropWorlds.art(BackdropWorld.MushroomLand, area, tones) as MushroomLand
        return (0L until 100_000L).first { art.wanted(art.frame(it, BackdropMotion.Lively)) }
    }

    private companion object {
        /** How far below the horizon the highway's tail lights are, well up the road, still a pair. */
        const val LIGHTS_FROM = 14
        const val LIGHTS_TO = 24

        /** The tentacle cartoon's near hills, the tentacle comes up behind; how tall it is when it is well out. */
        const val TENTACLE_HILLS = 2
        const val TENTACLE_TALL = 36

        /** Enough smoke puffs in the air to see them rise. */
        const val SMOKE_PUFFS = 3

        /** The noir city's street layer, and where its car is well in sight on this screen. */
        const val NOIR_STREET = 1

        /** The noir city's far skyline, which the lightning lights, and its bolts' width. */
        const val NOIR_FAR = 0
        const val NOIR_BOLT_WIDTH = 11
        const val NOIR_CAR_FROM = 50
        const val NOIR_CAR_TO = 90

        /** Where the haunted mansion's ghost is well in sight on the slope, with all its bats out. */
        const val GHOST_FROM = 50
        const val GHOST_TO = 70
        const val BATS = 3

        /** The rows where the forest's falling leaves are well out of the canopy on this screen; fireflies glowing. */
        const val LEAVES_FROM = 190
        const val LEAVES_TO = 240
        const val FIREFLIES = 3

        /** How far past where it stands the mine's cart is rolling, well out in the open; sparks flying. */
        const val CART_FROM = 8
        const val CART_TO = 20
        const val SPARKS = 5

        /** Where the lava castle's dragon is well in sight right of the castle on this screen; embers rising. */
        const val DRAGON_FROM = 85
        const val DRAGON_TO = 105
        const val EMBERS = 6

        /** Where the sunken city's school of fish is well in sight over the broken arch; bubbles rising. */
        const val SCHOOL_FROM = 40
        const val SCHOOL_TO = 60
        const val BUBBLES = 3

        /** Where space's saucer is well in sight on this screen, left of the planet. */
        const val SAUCER_FROM = 20
        const val SAUCER_TO = 60

        /** Where arabian nights' carpet is in sight over the city right of its genie, its flock over the city. */
        const val CARPET_FROM = 75
        const val CARPET_TO = 105
        const val GENIE_HOVERS = 3
        const val FLOCK_FROM = 60
        const val FLOCK_TO = 110

        /** Where mushroom land's critter is well along its ledge; how far its coin is out over the golden block. */
        const val CRITTER_IN = 6
        const val CRITTER_TO = 124
        const val COIN_OUT = 4

        /** This screen in sky pixels, as the backdrop sizes it. */
        const val SCREEN_WIDTH = 270
        const val SCREEN_HEIGHT = 585

        /** Enough wisps of sand in the air in the desert to see them blow, while the worm is out. */
        const val WORM_WISPS = 2
        val NightSky = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))
        val DaySky = listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF))
    }
}

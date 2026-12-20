package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
        surprise: BackdropSurprise? = null,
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
                    state = remember { BackdropState(step).also { it.surprise = surprise } },
                )
            }
        }
    }

    /**
     * The first lively step at which [world] on this screen, under [colors], has what [wanted] asks for, by its own
     * sprites. The screen's 1079 × 2339 pixels in whole sky pixels of 4 (1.5 dp at 420 dpi, rounded) are 270 × 585 sky
     * pixels, the area the backdrop sizes its world for (#332).
     */
    private inline fun <reified A : WorldArt> stepWith(
        world: BackdropWorld,
        colors: List<Color>,
        wanted: A.(BackdropFrame) -> Boolean,
    ): Long {
        val area = BackdropArea.of(SCREEN_WIDTH, SCREEN_HEIGHT)
        val art = BackdropWorlds.art(world, area, BackdropTones(colors, dithering = true)) as A
        return (0L until SEARCHED).first { art.wanted(art.frame(it, BackdropMotion.Lively)) }
    }

    /**
     * The step into [world]'s surprise [index], asked for (#332), at which, lively on this screen under [colors], its
     * frame has what [wanted] asks for.
     */
    private inline fun <reified A : WorldArt> momentOf(
        world: BackdropWorld,
        colors: List<Color>,
        index: Int,
        wanted: A.(BackdropFrame) -> Boolean,
    ): Long {
        val area = BackdropArea.of(SCREEN_WIDTH, SCREEN_HEIGHT)
        val art = BackdropWorlds.art(world, area, BackdropTones(colors, dithering = true)) as A
        val asked = BackdropSurprise(index, SURPRISE_AT)
        return (0L until art.surpriseSteps(index)).first {
            art.wanted(art.frame(SURPRISE_AT + it, BackdropMotion.Lively, asked))
        }
    }

    /** [world], lively at night, [moment] steps into its surprise [index], asked for (#332). */
    private fun surprise(
        world: BackdropWorld,
        index: Int,
        moment: Long,
        name: String,
    ) {
        compose.setContent {
            World(
                BackdropScene(world, BackdropMotion.Lively),
                NightSky,
                SURPRISE_AT + moment,
                scanlines = true,
                surprise = BackdropSurprise(index, SURPRISE_AT),
            )
        }
        compose.onRoot().captureRoboImage(name)
    }

    @Test
    fun `tentacle cartoon's surprise, the toilet popped in, crackling (#332)`() {
        val moment =
            momentOf<TentacleCartoon>(BackdropWorld.TentacleCartoon, NightSky, 0) { frame ->
                frame.pictures.any { it.picture === toiletLook } &&
                    frame.pictures.any { it.picture === toiletFlashLooks[0] }
            }
        surprise(BackdropWorld.TentacleCartoon, 0, moment, "Backdrop_tentacle_cartoon_toilet.png")
    }

    @Test
    fun `noir city's surprise, the flying car between the towers (#332)`() {
        val moment =
            momentOf<NoirCity>(BackdropWorld.NoirCity, NightSky, 0) { frame ->
                frame.pictures.any { it.picture in flyingCarLooks && it.x in FLYER_FROM..FLYER_TO }
            }
        surprise(BackdropWorld.NoirCity, 0, moment, "Backdrop_noir_city_flying_car.png")
    }

    @Test
    fun `noir city's surprise, the skeleton tipping its hat under the lamp (#332)`() {
        val moment =
            momentOf<NoirCity>(BackdropWorld.NoirCity, NightSky, 1) { frame ->
                frame.pictures.any { it.picture === skeletonLooks[3] }
            }
        surprise(BackdropWorld.NoirCity, 1, moment, "Backdrop_noir_city_skeleton.png")
    }

    @Test
    fun `haunted mansion's surprise, the meteor streaking down (#332)`() {
        val moment =
            momentOf<HauntedMansion>(BackdropWorld.HauntedMansion, NightSky, 0) { frame ->
                frame.pictures.count { it.picture === meteorLook } == 1
            } + METEOR_ON
        surprise(BackdropWorld.HauntedMansion, 0, moment, "Backdrop_haunted_mansion_meteor.png")
    }

    @Test
    fun `haunted mansion's surprise, the meteor's flash behind the hill (#332)`() {
        val moment =
            momentOf<HauntedMansion>(BackdropWorld.HauntedMansion, NightSky, 0) { frame ->
                frame.pictures.any { it.picture === meteorFlashLooks[1] }
            }
        surprise(BackdropWorld.HauntedMansion, 0, moment, "Backdrop_haunted_mansion_meteor_flash.png")
    }

    @Test
    fun `mine's surprise, the critters marching along the jib (#332)`() {
        val moment =
            momentOf<Mine>(BackdropWorld.Mine, NightSky, 0) { frame ->
                frame.pictures.count { it.picture in critterLooks } >= CRITTERS_OUT
            }
        surprise(BackdropWorld.Mine, 0, moment, "Backdrop_mine_critters.png")
    }

    @Test
    fun `mine's surprise, the last critter floating down under its umbrella (#332)`() {
        val moment =
            momentOf<Mine>(BackdropWorld.Mine, NightSky, 0) { frame ->
                frame.pictures.any { it.picture === critterLooks.last() }
            } + FLOAT_ON
        surprise(BackdropWorld.Mine, 0, moment, "Backdrop_mine_umbrella.png")
    }

    @Test
    fun `mine's surprise, the dwarf raising his pick (#332)`() {
        val moment =
            momentOf<Mine>(BackdropWorld.Mine, NightSky, 1) { frame ->
                frame.pictures.any { it.picture === dwarfLooks[2] }
            }
        surprise(BackdropWorld.Mine, 1, moment, "Backdrop_mine_dwarf.png")
    }

    @Test
    fun `lava castle's surprise, the dragon on the tower breathing fire (#332)`() {
        val moment =
            momentOf<LavaCastle>(BackdropWorld.LavaCastle, NightSky, 0) { frame ->
                // Its longest blast.
                frame.pictures.any { it.picture === fireLooks[FIRE_BLAST] }
            }
        surprise(BackdropWorld.LavaCastle, 0, moment, "Backdrop_lava_castle_dragon.png")
    }

    @Test
    fun `lava castle's surprise, the tiny princess waving from the tower (#332)`() {
        val moment =
            momentOf<LavaCastle>(BackdropWorld.LavaCastle, NightSky, 1) { frame ->
                // Her arm up.
                frame.pictures.any { it.picture === princessLooks[1] }
            }
        surprise(BackdropWorld.LavaCastle, 1, moment, "Backdrop_lava_castle_princess.png")
    }

    @Test
    fun `lava castle's surprise, a blob of lava at the top of its leap (#332)`() {
        val moment =
            momentOf<LavaCastle>(BackdropWorld.LavaCastle, NightSky, 2) { frame ->
                frame.pictures.any { it.picture === leapLooks[LEAP_ROUND] }
            }
        surprise(BackdropWorld.LavaCastle, 2, moment, "Backdrop_lava_castle_leap.png")
    }

    @Test
    fun `sunken city's surprise, the diver stopped on the sand, facing us (#332)`() {
        val moment =
            momentOf<SunkenCity>(BackdropWorld.SunkenCity, NightSky, 0) { frame ->
                frame.pictures.any { it.picture === diverLooks[2] }
            } + DIVER_STANDS
        surprise(BackdropWorld.SunkenCity, 0, moment, "Backdrop_sunken_city_diver.png")
    }

    @Test
    fun `sunken city's surprise, the chest opened a crack, a glint of gold (#332)`() {
        val moment =
            momentOf<SunkenCity>(BackdropWorld.SunkenCity, NightSky, 1) { frame ->
                frame.pictures.any { it.picture in glintLooks } &&
                    frame.pictures.count { it.picture in gushLooks } >= GUSHES
            }
        surprise(BackdropWorld.SunkenCity, 1, moment, "Backdrop_sunken_city_chest.png")
    }

    @Test
    fun `desert's surprise, the mummy waving from the pyramid's door (#332)`() {
        val moment =
            momentOf<Desert>(BackdropWorld.Desert, NightSky, 0) { frame ->
                frame.pictures.any { it.picture === mummyLooks[MUMMY_WAVES] }
            }
        surprise(BackdropWorld.Desert, 0, moment, "Backdrop_desert_mummy.png")
    }

    @Test
    fun `desert's surprise, the caravan of camels crossing the sand (#332)`() {
        val moment =
            momentOf<Desert>(BackdropWorld.Desert, NightSky, 1) { frame ->
                // All of them in sight, the first already on the left, under home's app names.
                val camels = frame.pictures.filter { it.picture in camelLooks }
                camels.count { it.x >= 0 && it.x + it.picture.width <= area.width } == CAMELS &&
                    camels.minOf { it.x } < area.width / 3
            }
        surprise(BackdropWorld.Desert, 1, moment, "Backdrop_desert_caravan.png")
    }

    @Test
    fun `synthwave highway's surprise, the sports car racing off on its line of light (#332)`() {
        val moment =
            momentOf<SynthwaveHighway>(BackdropWorld.SynthwaveHighway, NightSky, 0) { frame ->
                frame.pictures.any { it.picture === sportsCarLooks[CAR_FAR] }
            }
        surprise(BackdropWorld.SynthwaveHighway, 0, moment, "Backdrop_synthwave_highway_sports_car.png")
    }

    @Test
    fun `space's surprise, the ship shooting the rock to pieces (#332)`() {
        val moment =
            momentOf<Space>(BackdropWorld.Space, NightSky, 0) { frame ->
                frame.pictures.any { it.picture === burstLooks.last() }
            }
        surprise(BackdropWorld.Space, 0, moment, "Backdrop_space_ship.png")
    }

    @Test
    fun `space's surprise, the astronaut tumbling round the planet (#332)`() {
        surprise(BackdropWorld.Space, 1, ASTRONAUT_AT, "Backdrop_space_astronaut.png")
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
        // Well up out of the knoll and curled over, while the chimneys puff.
        val step =
            stepWith<TentacleCartoon>(BackdropWorld.TentacleCartoon, NightSky) { frame ->
                val tentacle = frame.pictures.firstOrNull { it.picture in tentacleLooks }
                tentacle != null &&
                    tentacle.after == TENTACLE_HILLS &&
                    tentacle.picture.height >= TENTACLE_TALL &&
                    tentacle.picture.width * 2 >= tentacle.picture.height &&
                    frame.pictures.count { it.picture in smokeLooks } >= SMOKE_PUFFS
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
            stepWith<NoirCity>(BackdropWorld.NoirCity, NightSky) { frame ->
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
            stepWith<HauntedMansion>(BackdropWorld.HauntedMansion, NightSky) { frame ->
                val ghost = frame.pictures.firstOrNull { it.picture in ghostLooks }
                val bats = frame.pictures.count { it.picture in batLooks }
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
        val step =
            stepWith<Forest>(BackdropWorld.Forest, NightSky) { frame ->
                // Leaves well out of the canopy, and fireflies glowing.
                val leaves = frame.pictures.count { it.picture in leafLooks && it.y in LEAVES_FROM..LEAVES_TO }
                val fireflies = frame.pictures.count { it.picture in fireflyLooks.drop(2) }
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
    fun `forest's surprise, the adventurer holding the sword up in a beam of moonlight (#332)`() {
        val moment =
            momentOf<Forest>(BackdropWorld.Forest, NightSky, 0) { frame ->
                frame.pictures.any { it.picture === beamLooks.last() }
            }
        surprise(BackdropWorld.Forest, 0, moment, "Backdrop_forest_sword.png")
    }

    @Test
    fun `mine at dusk, still`() {
        compose.setContent { World(BackdropScene(BackdropWorld.Mine)) }
        compose.onRoot().captureRoboImage("Backdrop_mine.png")
    }

    @Test
    fun `mine at night, lively, with the cart out and sparks flying`() {
        // The cart rolled out of the tunnel and on past where it stands, while the forge throws up its sparks.
        val step =
            stepWith<Mine>(BackdropWorld.Mine, NightSky) { frame ->
                val cart = frame.pictures.firstOrNull { it.picture in cartLooks }
                cart != null &&
                    frame.pictures.count { it.picture in sparkLooks } >= SPARKS &&
                    cart.x -
                    this
                        .frame(0, BackdropMotion.Still)
                        .pictures
                        .first { it.picture in cartLooks }
                        .x in
                    CART_FROM..CART_TO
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
        // The dragon well in sight in the gap right of the castle, its wings up, while embers rise off the lake.
        val step =
            stepWith<LavaCastle>(BackdropWorld.LavaCastle, NightSky) { frame ->
                val dragon = frame.pictures.firstOrNull { it.picture in dragonLooks }
                dragon != null &&
                    dragon.x in DRAGON_FROM..DRAGON_TO &&
                    dragon.picture === dragonLooks[0] &&
                    frame.pictures.count { it.picture in emberLooks } >= EMBERS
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
        // The school well in sight over the broken arch, swimming right, while bubbles rise.
        val step =
            stepWith<SunkenCity>(BackdropWorld.SunkenCity, NightSky) { frame ->
                val leader = frame.pictures.firstOrNull { it.picture in fishLooks }
                leader != null &&
                    leader.x in SCHOOL_FROM..SCHOOL_TO &&
                    leader.picture in fishLooks.take(2) &&
                    frame.pictures.count { it.picture in bubbleLooks } >= BUBBLES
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
        // The worm at its highest, far off, while wisps of sand stream off the near crests.
        val step =
            stepWith<Desert>(BackdropWorld.Desert, NightSky) { frame ->
                val highest = wormLooks[wormLooks.size / 2]
                frame.pictures.any { it.picture === highest } &&
                    frame.pictures.count { it.picture in sandLooks } >= WORM_WISPS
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
        // The tail lights well up the road, still a pair, while the grid's rows are halfway between two looks' ends.
        val step =
            stepWith<SynthwaveHighway>(BackdropWorld.SynthwaveHighway, NightSky) { frame ->
                val lights = frame.pictures.filter { it.picture in lightLooks }
                val ground = frame.pictures.first { it.picture in groundLooks }
                lights.size == 2 &&
                    lights[0].y - horizon in LIGHTS_FROM..LIGHTS_TO &&
                    groundLooks.indexOf(ground.picture) == groundLooks.size / 2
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
        // The saucer well in sight left of the planet while a shooting star streaks, whole with its tail.
        val step =
            stepWith<Space>(BackdropWorld.Space, NightSky) { frame ->
                frame.pictures.any { it.picture in saucerLooks && it.x in SAUCER_FROM..SAUCER_TO } &&
                    frame.pictures.any { it.picture === shootLooks[1] }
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
        // The genie hovering over its lamp, all of it formed, while the carpet passes over the city on the right.
        val step =
            stepWith<ArabianNights>(BackdropWorld.ArabianNights, NightSky) { frame ->
                val carpets = carpetLooks + carpetLooksBack
                frame.pictures.any { it.picture in genieLooks.takeLast(GENIE_HOVERS) } &&
                    frame.pictures.any { it.picture in carpets && it.x in CARPET_FROM..CARPET_TO }
            }
        compose.setContent {
            World(BackdropScene(BackdropWorld.ArabianNights, BackdropMotion.Lively), NightSky, step, scanlines = true)
        }
        compose.onRoot().captureRoboImage("Backdrop_arabian_nights_night.png")
    }

    @Test
    fun `arabian nights by day, lively, with birds crossing and a puff from the oil lamp`() {
        val step =
            stepWith<ArabianNights>(BackdropWorld.ArabianNights, DaySky) { frame ->
                frame.pictures.any { it.picture in flockLooks && it.x in FLOCK_FROM..FLOCK_TO } &&
                    frame.pictures.any { it.picture === puffLooks[2] }
            }
        compose.setContent { World(BackdropScene(BackdropWorld.ArabianNights, BackdropMotion.Lively), DaySky, step) }
        compose.onRoot().captureRoboImage("Backdrop_arabian_nights_day.png")
    }

    @Test
    fun `arabian nights by day, lively, the genie hovering over its lamp`() {
        // By day the genie is smoke and cloth in daylight: his outline and billows must still read over the terrace.
        val step =
            stepWith<ArabianNights>(BackdropWorld.ArabianNights, DaySky) { frame ->
                frame.pictures.any { it.picture in genieLooks.takeLast(GENIE_HOVERS) }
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
            stepWith<MushroomLand>(BackdropWorld.MushroomLand, NightSky) { frame ->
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
            stepWith<MushroomLand>(BackdropWorld.MushroomLand, DaySky) { frame ->
                val block = frame.pictures.single { it.picture === goldBlock }
                frame.pictures.any { it.picture in heroLooks && it.y == block.y + goldBlock.height - 1 } &&
                    frame.pictures.any { it.picture in coinLooks && it.y < goldAt.second - COIN_OUT }
            }
        compose.setContent { World(BackdropScene(BackdropWorld.MushroomLand, BackdropMotion.Lively), DaySky, step) }
        compose.onRoot().captureRoboImage("Backdrop_mushroom_land_day.png")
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

        /**
         * When the surprises (#332) are asked for in their pictures; where the noir city's flying car is well in sight
         * between the towers, out from behind the office; a few steps into the meteor's streak; the critters out on the
         * jib; a few steps into the last critter's float.
         */
        const val SURPRISE_AT = 1_000L
        const val FLYER_FROM = 62
        const val FLYER_TO = 74
        const val METEOR_ON = 6
        const val CRITTERS_OUT = 3
        const val FLOAT_ON = 16

        /**
         * A few steps into the sunken city's diver standing, facing us; bubbles out of the chest; the mummy's first
         * wave; the desert's camels, all four of them; the sports car well down the road; the astronaut half way
         * round, in front of the planet; the lava castle's dragon's longest blast of fire and its blob of lava round
         * at the top of its leap.
         */
        const val DIVER_STANDS = 8
        const val GUSHES = 3
        const val MUMMY_WAVES = 6
        const val CAMELS = 4
        const val FIRE_BLAST = 2
        const val LEAP_ROUND = 3
        const val CAR_FAR = 5
        const val ASTRONAUT_AT = 160L

        /** This screen in sky pixels, as the backdrop sizes it; how many steps are searched for a moment. */
        const val SCREEN_WIDTH = 270
        const val SCREEN_HEIGHT = 585
        const val SEARCHED = 100_000L

        /** Enough wisps of sand in the air in the desert to see them blow, while the worm is out. */
        const val WORM_WISPS = 2
        val NightSky = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))
        val DaySky = listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF))
    }
}

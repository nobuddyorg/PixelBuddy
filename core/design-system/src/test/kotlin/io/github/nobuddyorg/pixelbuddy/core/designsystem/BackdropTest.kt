package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The worlds behind home (#303) as plain pixels: what they show, how they move, and that text stays readable. */
class BackdropTest {
    /** A phone's screen in world pixels: 411 × 891 dp at 1.5 dp a sky pixel, two sky pixels a world pixel. */
    private val phone = BackdropArea.of(274, 594)
    private val skies = listOf(PixelBuddyColors.Sky, NightSky, DaySky, MonoSky)

    /** The worlds drawn so far: the haunted mansion's art comes in its own pass (#307). */
    private val worlds = BackdropWorld.entries - BackdropWorld.HauntedMansion

    private fun art(
        world: BackdropWorld,
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = BackdropWorlds.art(world, area, BackdropTones(sky, dithering))

    private fun picture(
        world: BackdropWorld,
        step: Long,
        motion: BackdropMotion,
        sky: List<Color> = PixelBuddyColors.Sky,
    ): Picture = art(world, sky).let { it.compose(it.frame(step, motion)) }

    /** The steps of a few minutes of a world, at the moving sky's eight steps a second. */
    private val minutes = 0L until 3_000L

    @Test
    fun `every colour of every world is dark enough for home's text, under any sky`() {
        worlds.forEach { world ->
            skies.forEach { sky ->
                val art = art(world, sky)
                val colors =
                    art.layers.flatMap { it.picture.colors } +
                        listOf(0L, 200L, 1_000L, 2_000L).flatMap { step ->
                            BackdropMotion.entries.flatMap { motion ->
                                art.frame(step, motion).pictures.flatMap { it.picture.colors }
                            }
                        }
                colors.toSet().forEach { argb ->
                    assertTrue(
                        Color(argb).luminance() <= SkySprites.TEXT_SAFE_LUMINANCE + EPSILON,
                        "$world: ${Integer.toHexString(argb)}",
                    )
                }
            }
        }
    }

    @Test
    fun `a world keeps to the lower part of the screen, below the clock and the favorites' first rows`() {
        worlds.forEach { world ->
            minutes.forEach { step ->
                val shown = picture(world, step, BackdropMotion.Lively)
                val top = shown.pixels.indexOfFirst { it != 0 } / phone.width
                assertTrue(top > phone.height / 2, "$world at $step reaches row $top")
            }
        }
    }

    @Test
    fun `still, a world is one picture`() {
        worlds.forEach { world ->
            val first = picture(world, 0, BackdropMotion.Still)
            listOf(1L, 77L, 1_000L, 54_321L).forEach { step ->
                assertContentEquals(first.pixels, picture(world, step, BackdropMotion.Still).pixels, "$world")
            }
        }
    }

    @Test
    fun `calm, a world moves, but its layers stay where they are`() {
        worlds.forEach { world ->
            val art = art(world)
            val pictures =
                minutes
                    .map {
                        art
                            .compose(
                                art.frame(it, BackdropMotion.Calm),
                            ).pixels
                            .contentHashCode()
                    }.toSet()
            assertTrue(pictures.size > 3, "$world")
            assertTrue(minutes.all { step -> art.frame(step, BackdropMotion.Calm).shifts.all { it == 0 } }, "$world")
        }
    }

    @Test
    fun `lively, its far layers drift, the near ones faster, and come round again`() {
        worlds.forEach { world ->
            val art = art(world)
            val drifting = art.layers.indices.filter { art.layers[it].drift > 0 }
            assertTrue(drifting.isNotEmpty(), "$world")
            drifting.forEach { layer ->
                val shifts = minutes.map { art.frame(it, BackdropMotion.Lively).shifts[layer] }
                assertTrue(shifts.toSet().size > 10, "$world, layer $layer")
                assertTrue(shifts.all { it in 0 until phone.width }, "$world, layer $layer")
            }
            assertTrue(art.layers.any { it.drift == 0 }, "$world keeps its foreground")
        }
    }

    @Test
    fun `lively shows more than calm`() {
        worlds.forEach { world ->
            val art = art(world)
            val calm = minutes.sumOf { art.frame(it, BackdropMotion.Calm).pictures.size }
            val lively = minutes.sumOf { art.frame(it, BackdropMotion.Lively).pictures.size }
            assertTrue(lively > calm, "$world: $lively, calm $calm")
        }
    }

    @Test
    fun `the tentacle peeks out, hides again and comes out elsewhere`() {
        val art = art(BackdropWorld.TentacleCartoon)
        // It comes up behind the houses: the one picture over the near hills.
        val tentacle = { step: Long -> art.frame(step, BackdropMotion.Calm).pictures.firstOrNull { it.after == 1 } }
        val hidden = minutes.filter { tentacle(it) == null }
        assertTrue(hidden.isNotEmpty() && hidden.size < minutes.count(), "${hidden.size}")
        val spots = minutes.mapNotNull { tentacle(it)?.x }.toSet()
        assertTrue(spots.size >= 2, "$spots")
        // It rises: from a little out to all out.
        val heights = minutes.mapNotNull { tentacle(it)?.y }.toSet()
        assertTrue(heights.size > 5, "$heights")
    }

    @Test
    fun `in the noir city rain falls while calm, in thin streaks that move`() {
        val art = art(BackdropWorld.NoirCity)
        // The rain lies over everything: the pictures over the front layer.
        val rain = { step: Long -> art.frame(step, BackdropMotion.Calm).pictures.filter { it.after == NOIR_FRONT } }
        assertTrue(minutes.count { rain(it).isNotEmpty() } > minutes.count() * 9 / 10)
        assertTrue(minutes.all { step -> rain(step).all { it.picture.width <= 3 && it.picture.height <= 4 } })
        // Sparse: no curtain over the app list.
        assertTrue(minutes.all { rain(it).size < MAX_DROPS }, "${minutes.maxOf { rain(it).size }}")
        val places = minutes.flatMap { step -> rain(step).map { it.x to it.y } }.toSet()
        assertTrue(places.size > 100, "${places.size}")
        assertTrue(art.frame(0, BackdropMotion.Still).pictures.none { it.after == NOIR_FRONT })
    }

    @Test
    fun `in the noir city the street lamp flickers now and then`() {
        val art = art(BackdropWorld.NoirCity, NightSky)
        val lamp = { step: Long, motion: BackdropMotion ->
            art
                .frame(step, motion)
                .pictures
                .first { it.after == NOIR_STREET }
                .picture
        }
        val bright = lamp(0, BackdropMotion.Still)
        val low = minutes.count { lamp(it, BackdropMotion.Calm) !== bright }
        assertTrue(low in 1 until minutes.count() / 20, "$low")
        assertTrue(minutes.all { lamp(it, BackdropMotion.Still) === bright })
    }

    @Test
    fun `in the noir city a car drives by and lightning flashes only while lively`() {
        val art = art(BackdropWorld.NoirCity, NightSky)
        val lamps = art.frame(0, BackdropMotion.Still).pictures.count { it.after == NOIR_STREET }
        // The car drives along the street: the picture there besides the lamps.
        val car = { motion: BackdropMotion ->
            minutes.mapNotNull { step ->
                art
                    .frame(step, motion)
                    .pictures
                    .filter { it.after == NOIR_STREET }
                    .drop(lamps)
                    .firstOrNull()
                    ?.x
            }
        }
        assertTrue(car(BackdropMotion.Lively).toSet().size > phone.width / 2)
        assertTrue(car(BackdropMotion.Calm).isEmpty())
        // The lightning: a bolt behind the skyline and the skyline lit, now and then, briefly.
        val flashes = { motion: BackdropMotion ->
            minutes.count { step ->
                art.frame(step, motion).pictures.any {
                    it.after == BackdropLayer.BEFORE_ALL || it.after == NOIR_FAR
                }
            }
        }
        assertTrue(flashes(BackdropMotion.Lively) in 1 until minutes.count() / 50, "${flashes(BackdropMotion.Lively)}")
        assertEquals(0, flashes(BackdropMotion.Calm))
    }

    @Test
    fun `nothing in the noir city's drifting skyline is dithered, so it comes round without a seam`() {
        val dithered = art(BackdropWorld.NoirCity, dithering = true)
        val smooth = art(BackdropWorld.NoirCity, dithering = false)
        val drifting = dithered.layers.indexOfFirst { it.drift > 0 }
        assertContentEquals(dithered.layers[drifting].picture.pixels, smooth.layers[drifting].picture.pixels)
    }

    @Test
    fun `the noir city's neon sign is lit at night and at dusk, off by day`() {
        val neon = SkySprites.textSafe(Color(0xFFFF4A8C)).toArgb()
        assertTrue(neon in picture(BackdropWorld.NoirCity, 0, BackdropMotion.Still, NightSky).colors)
        assertTrue(neon in picture(BackdropWorld.NoirCity, 0, BackdropMotion.Still).colors)
        assertFalse(neon in picture(BackdropWorld.NoirCity, 0, BackdropMotion.Still, DaySky).colors)
        assertFalse(neon in picture(BackdropWorld.NoirCity, 0, BackdropMotion.Still, MonoSky).colors)
    }

    @Test
    fun `nothing moves in the noir city's quiet bottom`() {
        val art = art(BackdropWorld.NoirCity)
        val quiet = phone.height - phone.height * QUIET_PERCENT / 100
        minutes.forEach { step ->
            art.frame(step, BackdropMotion.Lively).pictures.forEach {
                assertTrue(it.y + it.picture.height <= quiet, "at $step: ${it.y} + ${it.picture.height}")
            }
        }
    }

    @Test
    fun `the noir city's office window is lit in the settings' swatches too`() {
        val window = SkySprites.textSafe(Color(0xFFFFC870)).toArgb()
        listOf(BackdropArea(16, 35), BackdropArea(48, 104)).forEach { area ->
            val art = art(BackdropWorld.NoirCity, NightSky, area)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            assertTrue(window in still.colors, "$area")
            val top = still.pixels.indexOfFirst { it != 0 } / area.width
            assertTrue(top > area.height / 2, "$area reaches row $top")
        }
    }

    @Test
    fun `at night the windows and lanterns are lit, by day they aren't`() {
        worlds.forEach { world ->
            val night = picture(world, 0, BackdropMotion.Still, NightSky).colors
            val day = picture(world, 0, BackdropMotion.Still, DaySky).colors
            val lamp =
                SkySprites.textSafe(
                    Color(
                        when (world) {
                            BackdropWorld.PirateIsland -> 0xFFFFB24C
                            BackdropWorld.NoirCity -> 0xFFFFC870
                            else -> 0xFFFFE27A
                        },
                    ),
                )
            assertTrue(lamp.toArgb() in night, "$world at night")
            assertFalse(lamp.toArgb() in day, "$world by day")
        }
    }

    @Test
    fun `a world fits small previews too`() {
        worlds.forEach { world ->
            listOf(BackdropArea(16, 35), BackdropArea(48, 100), BackdropArea(400, 300)).forEach { area ->
                BackdropMotion.entries.forEach { motion ->
                    val art = art(world, area = area)
                    minutes.step(37).forEach { step -> art.compose(art.frame(step, motion)) }
                }
            }
        }
    }

    @Test
    fun `smooth, the gradients have no dithered pattern`() {
        val dithered = art(BackdropWorld.PirateIsland, dithering = true).layers[1].picture
        val smooth = art(BackdropWorld.PirateIsland, dithering = false).layers[1].picture
        // The dithered sea's bands meet in rows of two colours; the smooth one has one per row.
        val colours = { sea: Picture, row: Int -> (0 until sea.width).map { sea[it, row] }.toSet().size }
        assertTrue((0 until dithered.height).any { colours(dithered, it) == 2 })
        assertTrue((0 until smooth.height).all { colours(smooth, it) == 1 })
    }

    @Test
    fun `the wallpaper gets the world's still picture over the sky, in the sky's pixels`() {
        val width = 300
        val height = 600
        val block = 3
        val sky = Dither.skyPixels(width, height, block, PixelBuddyColors.Sky.map { it.toArgb() }.toIntArray())
        val world = sky.copyOf()
        BackdropImage.paint(world, width, height, block, BackdropWorld.PirateIsland, PixelBuddyColors.Sky, true, null)

        val changed = world.indices.filter { world[it] != sky[it] }
        assertTrue(changed.isNotEmpty())
        // Only in the lower part, and in whole world pixels: blocks of 2 × 2 sky pixels.
        assertTrue(changed.all { it / width > height / 2 })
        val unit = block * BackdropArea.SCALE
        changed.forEach { i ->
            val x = i % width
            val y = i / width
            assertEquals(world[(y - y % unit) * width + x - x % unit], world[i])
        }
    }

    private companion object {
        const val EPSILON = 0.001f

        /** The noir city's layers: the far skyline, the street and the front. */
        const val NOIR_FAR = 0
        const val NOIR_STREET = 1
        const val NOIR_FRONT = 2
        const val MAX_DROPS = 30

        /** The bottom part of the screen kept quiet, for the app list. */
        const val QUIET_PERCENT = 12
        val NightSky = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))
        val DaySky = listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF))
        val MonoSky = listOf(Color(0xFF101014), Color(0xFF26262E), Color(0xFF44444F), Color(0xFF6A6A78))
    }
}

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

    private val worlds = BackdropWorld.entries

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
        assertTrue(minutes.all { step -> rain(step).all { it.picture.width <= 3 && it.picture.height <= 6 } })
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
    fun `by day no light in the noir city flickers and no lightning flashes`() {
        val art = art(BackdropWorld.NoirCity, DaySky)
        val still = art.frame(0, BackdropMotion.Still).pictures.filter { it.after == NOIR_STREET }
        minutes.forEach { step ->
            val calm = art.frame(step, BackdropMotion.Calm).pictures.filter { it.after == NOIR_STREET }
            assertTrue(still.indices.all { calm[it].picture === still[it].picture }, "at $step")
            val lively = art.frame(step, BackdropMotion.Lively).pictures
            assertTrue(lively.none { it.after == BackdropLayer.BEFORE_ALL || it.after == NOIR_FAR }, "at $step")
        }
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
    fun `the noir city's drifting skyline comes round the width without a seam`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            val art = art(BackdropWorld.NoirCity, NightSky, area)
            val layer = art.layers.first { it.drift > 0 }.picture
            val width = area.width
            val shifted = { shift: Int ->
                Picture(width, layer.height).also {
                    it.draw(layer, shift, 0)
                    if (shift != 0) it.draw(layer, shift - width, 0)
                }
            }
            val start = shifted(0)
            // Shifted by all but a column, the picture's right edge lies just left of its left edge, in sight.
            val round = shifted(width - 1)
            val bottom = layer.height - 1
            assertEquals(start[width - 1, bottom], round[width - 2, bottom], "$area")
            assertEquals(start[0, bottom], round[width - 1, bottom], "$area")
            assertTrue(round[width - 2, bottom] != 0 && round[width - 1, bottom] != 0, "$area")
            // The two columns either side of the seam differ no more than any two neighbours elsewhere do.
            val differ = { picture: Picture, x: Int ->
                (0 until picture.height).count {
                    picture[x, it] !=
                        picture[x + 1, it]
                }
            }
            val elsewhere = (0 until width - 1).maxOf { differ(start, it) }
            assertTrue(differ(round, width - 2) <= elsewhere, "$area: ${differ(round, width - 2)} > $elsewhere")
        }
    }

    @Test
    fun `the noir city fits any size, all of it in the lower half, still and lively`() {
        val widths = listOf(16, 30, 48, 60, 75, 89, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 65, 70, 75, 80, 85, 90, 97, 104, 137, 180, 297, 300)
        val firstRows = java.util.IdentityHashMap<Picture, Int>()
        val firstRow = { picture: Picture ->
            firstRows.getOrPut(picture) {
                picture.pixels.indexOfFirst { it != 0 }.let { if (it < 0) picture.height else it / picture.width }
            }
        }
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                val art = art(BackdropWorld.NoirCity, NightSky, area)
                val still = art.compose(art.frame(0, BackdropMotion.Still))
                val top = still.pixels.indexOfFirst { it != 0 } / width
                assertTrue(top > height / 2, "$area reaches row $top")
                for (step in 0L until SIZE_STEPS) {
                    art.frame(step, BackdropMotion.Lively).pictures.forEach {
                        val row = it.y + firstRow(it.picture)
                        assertTrue(row > height / 2, "$area at $step: a picture reaches row $row")
                    }
                }
            }
        }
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

    /** The haunted mansion's wisps of fog: long, low pictures over the hill. */
    private fun wisps(frame: BackdropFrame) =
        frame.pictures.filter { it.after == HAUNTED_HILL && it.picture.height <= 3 && it.picture.width > 5 }

    @Test
    fun `in the haunted mansion low wisps of fog drift over the slope while calm, not while still`() {
        val art = art(BackdropWorld.HauntedMansion)
        val still = wisps(art.frame(0, BackdropMotion.Still))
        assertTrue(still.size >= 2, "${still.size}")
        val places = minutes.flatMap { step -> wisps(art.frame(step, BackdropMotion.Calm)).map { it.x } }.toSet()
        assertTrue(places.size > phone.width / 2, "${places.size}")
        // They drift slowly: a pixel at a time, never more.
        minutes.drop(1).forEach { step ->
            val before = wisps(art.frame(step - 1, BackdropMotion.Calm)).map { it.x }
            val now = wisps(art.frame(step, BackdropMotion.Calm)).map { it.x }
            before.zip(now).forEach { (a, b) -> assertTrue(a - b in 0..1 || b - a > phone.width / 2, "at $step") }
        }
        // Low: below the mansion's foot and above the quiet bottom.
        val quiet = phone.height - phone.height * QUIET_PERCENT / 100
        minutes.forEach { step ->
            wisps(art.frame(step, BackdropMotion.Calm)).forEach { assertTrue(it.y + it.picture.height <= quiet) }
        }
        minutes.step(97).forEach { step ->
            assertEquals(still.map { it.x }, wisps(art.frame(step, BackdropMotion.Still)).map { it.x })
        }
    }

    @Test
    fun `in the haunted mansion the candle flickers while calm, not while still`() {
        val art = art(BackdropWorld.HauntedMansion, NightSky)
        val window = { step: Long, motion: BackdropMotion ->
            art
                .frame(step, motion)
                .pictures
                .first { it.after == HAUNTED_HILL }
        }
        val bright = window(0, BackdropMotion.Still)
        val looks = minutes.map { window(it, BackdropMotion.Calm).picture }
        assertTrue(looks.toSet().size >= 3, "${looks.toSet().size}")
        // Mostly bright, guttering now and then.
        assertTrue(
            looks.count { it === bright.picture } > minutes.count() / 3,
            "${looks.count { it === bright.picture }}",
        )
        assertTrue(
            minutes.all {
                window(it, BackdropMotion.Calm).x == bright.x &&
                    window(it, BackdropMotion.Calm).y == bright.y
            },
        )
        assertTrue(minutes.all { window(it, BackdropMotion.Still).picture === bright.picture })
    }

    @Test
    fun `in the haunted mansion bats, the ghost and lightning come only while lively`() {
        val art = art(BackdropWorld.HauntedMansion, NightSky)
        val bats = { motion: BackdropMotion ->
            minutes.count { step ->
                art
                    .frame(
                        step,
                        motion,
                    ).pictures
                    .any { it.picture.width == BAT_WIDTH && it.picture.height == BAT_HEIGHT }
            }
        }
        val ghosts = { motion: BackdropMotion ->
            minutes.mapNotNull { step ->
                art
                    .frame(step, motion)
                    .pictures
                    .firstOrNull { it.picture.width == GHOST_WIDTH && it.picture.height == GHOST_HEIGHT }
                    ?.x
            }
        }
        val flashes = { motion: BackdropMotion ->
            minutes.count { step -> art.frame(step, motion).pictures.any { it.after == HAUNTED_FAR } }
        }
        assertTrue(bats(BackdropMotion.Lively) > 0)
        assertTrue(ghosts(BackdropMotion.Lively).toSet().size > phone.width / 2)
        assertTrue(flashes(BackdropMotion.Lively) in 1 until minutes.count() / 50, "${flashes(BackdropMotion.Lively)}")
        listOf(BackdropMotion.Calm, BackdropMotion.Still).forEach { motion ->
            assertEquals(0, bats(motion), "$motion")
            assertTrue(ghosts(motion).isEmpty(), "$motion")
            assertEquals(0, flashes(motion), "$motion")
        }
        // No bats by day; the ghost still drifts by.
        val day = art(BackdropWorld.HauntedMansion, DaySky)
        assertTrue(
            minutes.none { step ->
                day.frame(step, BackdropMotion.Lively).pictures.any {
                    it.picture.width == BAT_WIDTH && it.picture.height == BAT_HEIGHT
                }
            },
        )
    }

    @Test
    fun `the haunted mansion's lightning only makes things paler, and only for a moment`() {
        val art = art(BackdropWorld.HauntedMansion, NightSky)
        val flashing =
            minutes.filter { step ->
                art.frame(step, BackdropMotion.Lively).pictures.any {
                    it.after ==
                        HAUNTED_FAR
                }
            }
        // A flash is a few steps: never a second in a row.
        var run = 1
        val longest =
            flashing.zipWithNext().maxOf { (a, b) ->
                run = if (b == a + 1) run + 1 else 1
                run
            }
        assertTrue(longest < STEPS_A_SECOND, "$longest")
        val step = flashing.first()
        val dark = art.compose(art.frame(step - 1, BackdropMotion.Lively))
        val lit = art.compose(art.frame(step, BackdropMotion.Lively))
        var paler = 0
        dark.pixels.indices.forEach { i ->
            if (dark.pixels[i] != 0 && lit.pixels[i] != dark.pixels[i]) {
                val before = Color(dark.pixels[i]).luminance()
                val after = Color(lit.pixels[i]).luminance()
                if (after > before) paler++
            }
        }
        assertTrue(paler > phone.width * 10, "$paler")
    }

    @Test
    fun `nothing in the haunted mansion's drifting far hills is dithered, so they come round without a seam`() {
        val dithered = art(BackdropWorld.HauntedMansion, dithering = true)
        val smooth = art(BackdropWorld.HauntedMansion, dithering = false)
        val drifting = dithered.layers.indexOfFirst { it.drift > 0 }
        assertContentEquals(dithered.layers[drifting].picture.pixels, smooth.layers[drifting].picture.pixels)
    }

    @Test
    fun `nothing moves in the haunted mansion's quiet bottom`() {
        val art = art(BackdropWorld.HauntedMansion, NightSky)
        val quiet = phone.height - phone.height * QUIET_PERCENT / 100
        val still = art.compose(art.frame(0, BackdropMotion.Still))
        minutes.forEach { step ->
            val shown = art.compose(art.frame(step, BackdropMotion.Lively))
            for (y in quiet until phone.height) {
                for (x in 0 until phone.width) assertEquals(still[x, y], shown[x, y], "at $step: $x, $y")
            }
        }
    }

    @Test
    fun `the haunted mansion's candle is lit in the settings' swatches too`() {
        val candle = SkySprites.textSafe(Color(0xFFFFD27A)).toArgb()
        listOf(BackdropArea(16, 35), BackdropArea(48, 104), BackdropArea(400, 300)).forEach { area ->
            val art = art(BackdropWorld.HauntedMansion, NightSky, area)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            assertTrue(candle in still.colors, "$area")
            val top =
                minutes.step(7).minOf { step ->
                    art.compose(art.frame(step, BackdropMotion.Lively)).pixels.indexOfFirst { it != 0 } / area.width
                }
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
                            BackdropWorld.HauntedMansion -> 0xFFFFD27A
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

        /** Enough steps to see a few strikes of lightning, a car pass each way and many puffs of smoke. */
        const val SIZE_STEPS = 2_400L

        /** The haunted mansion's layers: the far hills and the hill with the mansion; its bats' and ghost's sizes. */
        const val HAUNTED_FAR = 0
        const val HAUNTED_HILL = 1
        const val BAT_WIDTH = 7
        const val BAT_HEIGHT = 3
        const val GHOST_WIDTH = 9
        const val GHOST_HEIGHT = 10
        const val STEPS_A_SECOND = 8

        /** The bottom part of the screen kept quiet, for the app list. */
        const val QUIET_PERCENT = 12
        val NightSky = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))
        val DaySky = listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF))
        val MonoSky = listOf(Color(0xFF101014), Color(0xFF26262E), Color(0xFF44444F), Color(0xFF6A6A78))
    }
}

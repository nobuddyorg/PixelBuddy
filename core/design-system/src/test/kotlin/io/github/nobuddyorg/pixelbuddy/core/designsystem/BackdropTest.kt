package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Test
import kotlin.math.abs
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
            val art = art(world)
            minutes.forEach { step ->
                val shown = art.compose(art.frame(step, BackdropMotion.Lively))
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
    fun `nothing on our own roof in the noir city stands in the street`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            val art = art(BackdropWorld.NoirCity, NightSky, area)
            val front = art.layers[NOIR_FRONT]
            val parapet = area.height - maxOf(3, Math.round(area.height * QUIET_PERCENT / 100f))
            // Right of the office, whose wall stands at the left, the front layer is our parapet and nothing over it.
            val office = (0 until area.width).first { x -> front.picture[x, parapet - 1 - front.y] == 0 }
            // The office's cornice reaches a pixel past its wall.
            for (x in office + 1 until area.width) {
                for (y in 0 until front.picture.height) {
                    if (front.picture[x, y] != 0) assertTrue(front.y + y >= parapet, "$area: at $x, ${front.y + y}")
                }
            }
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

    private fun haunted(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
    ) = art(BackdropWorld.HauntedMansion, sky, area) as HauntedMansion

    /** The haunted mansion's wisps of mist in [frame]. */
    private fun HauntedMansion.wisps(frame: BackdropFrame) = frame.pictures.filter { it.picture in wispPictures }

    /** The haunted mansion's ghost in [frame], if it is out. */
    private fun HauntedMansion.ghost(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in ghostLooks }

    /** The haunted mansion's bats in [frame]. */
    private fun HauntedMansion.bats(frame: BackdropFrame) = frame.pictures.filter { it.picture in batLooks }

    /** The haunted mansion's candle window in [frame]. */
    private fun HauntedMansion.window(frame: BackdropFrame) = frame.pictures.first { it.picture in windowLooks }

    /** Whether lightning lights the haunted mansion in [frame]: a flash over its far hills. */
    private fun flashing(frame: BackdropFrame) = frame.pictures.any { it.after == HAUNTED_FAR }

    @Test
    fun `in the haunted mansion thin wisps of mist drift over the slope while calm, not while still`() {
        val art = haunted()
        val still = art.wisps(art.frame(0, BackdropMotion.Still))
        assertTrue(still.size >= 3, "${still.size}")
        // Thin, broken streaks, of different lengths and at uneven heights.
        still.forEach { wisp ->
            assertTrue(wisp.picture.height <= 2, "${wisp.picture.height}")
            val low = wisp.picture.height - 1
            assertTrue((1 until wisp.picture.width - 1).any { wisp.picture[it, low] == 0 }, "no gaps")
        }
        assertTrue(still.map { it.picture.width }.toSet().size > 1)
        assertTrue(
            still
                .map { it.y }
                .sorted()
                .zipWithNext { a, b -> b - a }
                .toSet()
                .size > 1,
        )
        val places = minutes.flatMap { step -> art.wisps(art.frame(step, BackdropMotion.Calm)).map { it.x } }.toSet()
        assertTrue(places.size > phone.width / 2, "${places.size}")
        // They drift slowly: a pixel at a time, never more.
        minutes.drop(1).forEach { step ->
            val before = art.wisps(art.frame(step - 1, BackdropMotion.Calm)).map { it.x }
            val now = art.wisps(art.frame(step, BackdropMotion.Calm)).map { it.x }
            before.zip(now).forEach { (a, b) -> assertTrue(a - b in 0..1 || b - a > phone.width / 2, "at $step") }
        }
        // Low: above the quiet bottom.
        val quiet = phone.height - phone.height * QUIET_PERCENT / 100
        minutes.forEach { step ->
            art.wisps(art.frame(step, BackdropMotion.Calm)).forEach { assertTrue(it.y + it.picture.height <= quiet) }
        }
        minutes.step(97).forEach { step ->
            assertEquals(still.map { it.x }, art.wisps(art.frame(step, BackdropMotion.Still)).map { it.x })
        }
    }

    @Test
    fun `in the haunted mansion the candle flickers while calm, not while still`() {
        val art = haunted(NightSky)
        val bright = art.window(art.frame(0, BackdropMotion.Still))
        val windows = minutes.map { art.window(art.frame(it, BackdropMotion.Calm)) }
        val looks = windows.map { it.picture }
        assertTrue(looks.toSet().size >= 3, "${looks.toSet().size}")
        // Mostly bright, guttering now and then.
        assertTrue(
            looks.count { it === bright.picture } > minutes.count() / 3,
            "${looks.count { it === bright.picture }}",
        )
        assertTrue(windows.all { it.x == bright.x && it.y == bright.y })
        assertTrue(minutes.all { art.window(art.frame(it, BackdropMotion.Still)).picture === bright.picture })
    }

    @Test
    fun `in the haunted mansion bats, the ghost and lightning come only while lively`() {
        val art = haunted(NightSky)
        val bats = { motion: BackdropMotion -> minutes.count { art.bats(art.frame(it, motion)).isNotEmpty() } }
        val ghosts = { motion: BackdropMotion -> minutes.mapNotNull { art.ghost(art.frame(it, motion))?.x } }
        val flashes = { motion: BackdropMotion -> minutes.count { flashing(art.frame(it, motion)) } }
        assertTrue(bats(BackdropMotion.Lively) > 0)
        assertTrue(ghosts(BackdropMotion.Lively).toSet().size > phone.width / 2)
        assertTrue(flashes(BackdropMotion.Lively) in 1 until minutes.count() / 50, "${flashes(BackdropMotion.Lively)}")
        listOf(BackdropMotion.Calm, BackdropMotion.Still).forEach { motion ->
            assertEquals(0, bats(motion), "$motion")
            assertTrue(ghosts(motion).isEmpty(), "$motion")
            assertEquals(0, flashes(motion), "$motion")
        }
    }

    @Test
    fun `by day nothing in the haunted mansion flashes or flickers, and no ghost or bats come out`() {
        val art = haunted(DaySky)
        val still = art.frame(0, BackdropMotion.Still).pictures
        minutes.forEach { step ->
            BackdropMotion.entries.forEach { motion ->
                val frame = art.frame(step, motion)
                assertFalse(flashing(frame), "$motion at $step")
                assertTrue(frame.pictures.none { it.after == HAUNTED_FRONT }, "$motion at $step")
                assertTrue(art.ghost(frame) == null && art.bats(frame).isEmpty(), "$motion at $step")
                assertTrue(art.window(frame).picture === art.window(art.frame(0, BackdropMotion.Still)).picture)
                assertEquals(still.size, frame.pictures.size, "$motion at $step")
            }
        }
    }

    @Test
    fun `the haunted mansion's bats flit each their own way, all over the sky above the roofs`() {
        val art = haunted(NightSky)
        val flights = minutes.map { art.bats(art.frame(it, BackdropMotion.Lively)) }.filter { it.size == BATS }
        assertTrue(flights.isNotEmpty())
        // Not in a line: their heights differ, and how far apart they are changes as they go.
        assertTrue(flights.any { bats -> bats.map { it.y }.toSet().size == BATS })
        assertTrue(flights.map { bats -> bats[1].x - bats[0].x }.toSet().size > BATS)
        // They rise and dip over all their room, not skidding along its top or bottom.
        val rows = minutes.flatMap { step -> art.bats(art.frame(step, BackdropMotion.Lively)).map { it.y } }
        val lowest = rows.max()
        val highest = rows.min()
        assertTrue(lowest - highest > BATS * 2, "$highest to $lowest")
        assertTrue(rows.count { it == lowest } < rows.size / 10, "${rows.count { it == lowest }} of ${rows.size}")
        assertTrue(rows.count { it == highest } < rows.size / 10, "${rows.count { it == highest }} of ${rows.size}")
        // Their wings flap through three looks; lit along their tops, they show against the night sky.
        assertEquals(
            3,
            minutes
                .flatMap { s ->
                    art.bats(art.frame(s, BackdropMotion.Lively))
                }.map { it.picture }
                .toSet()
                .size,
        )
        assertTrue(art.batLooks.all { it.colors.size == 2 })
    }

    @Test
    fun `the haunted mansion's ghost leans the way it goes and trails a waving tail`() {
        val art = haunted(NightSky)
        val seen =
            minutes.mapNotNull { step -> art.ghost(art.frame(step, BackdropMotion.Lively))?.let { step to it } }
        assertTrue(seen.size > phone.width, "${seen.size}")
        // Its tail waves: it takes several looks as it goes; going one way it is the other way round.
        assertTrue(seen.map { it.second.picture }.toSet().size >= 3)
        assertTrue(art.ghostLooks.size == art.ghostLooks.toSet().size)
        // It moves on smoothly: never more than a pixel a step, bobbing a row at most.
        seen.zipWithNext().forEach { (a, b) ->
            if (b.first == a.first + 1) {
                assertTrue(abs(b.second.x - a.second.x) <= 1, "at ${b.first}")
                assertTrue(abs(b.second.y - a.second.y) <= 1, "at ${b.first}")
            }
        }
    }

    @Test
    fun `the haunted mansion's lightning lights the mansion clearly, only for a moment, and a bolt only at night`() {
        val art = haunted(NightSky)
        val flashing = minutes.filter { flashing(art.frame(it, BackdropMotion.Lively)) }
        // A flash is a few steps: never a second in a row.
        var run = 1
        val longest =
            flashing.zipWithNext().maxOf { (a, b) ->
                run = if (b == a + 1) run + 1 else 1
                run
            }
        assertTrue(longest < STEPS_A_SECOND, "$longest")
        val step = flashing.first()
        val frame = art.frame(step, BackdropMotion.Lively)
        // The same moment without the lightning: the flashes are as wide as the screen, the bolt over the far hills.
        val unlit = frame.pictures.filter { it.after != HAUNTED_FAR && it.picture.width < phone.width }
        val dark = art.compose(BackdropFrame(frame.shifts, unlit))
        val lit = art.compose(frame)
        var paler = 0
        var darker = 0
        var gain = 0f
        dark.pixels.indices.forEach { i ->
            if (dark.pixels[i] != 0 && lit.pixels[i] != dark.pixels[i]) {
                val before = Color(dark.pixels[i]).luminance()
                val after = Color(lit.pixels[i]).luminance()
                // At most as bright as text allows: what was so already stays about as bright.
                if (after > before + EPSILON) {
                    paler++
                } else if (after < before - EPSILON) {
                    darker++
                }
                gain += after - before
            }
        }
        assertEquals(0, darker)
        assertTrue(paler > phone.width * 20, "$paler")
        // Clearly: on average a good deal brighter, as bright as text allows at most.
        assertTrue(gain / paler > 0.02f, "${gain / paler}")
        // A bolt comes down behind the mansion now and then: on a dark night, not at dusk.
        val bolt = { sky: List<Color> ->
            val strikes = haunted(sky)
            minutes.any { s ->
                strikes.frame(s, BackdropMotion.Lively).pictures.any {
                    it.after == HAUNTED_FAR && it.picture.width < phone.width
                }
            }
        }
        assertTrue(bolt(NightSky))
        assertFalse(bolt(PixelBuddyColors.Sky))
    }

    @Test
    fun `nothing in the haunted mansion's drifting far hills is dithered, so they come round without a seam`() {
        val dithered = art(BackdropWorld.HauntedMansion, dithering = true)
        val smooth = art(BackdropWorld.HauntedMansion, dithering = false)
        val drifting = dithered.layers.indexOfFirst { it.drift > 0 }
        assertContentEquals(dithered.layers[drifting].picture.pixels, smooth.layers[drifting].picture.pixels)
    }

    @Test
    fun `the haunted mansion's drifting far hills come round the width without a seam`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            val art = haunted(NightSky, area)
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
            for (y in 0 until layer.height) {
                assertEquals(start[width - 1, y], round[width - 2, y], "$area, row $y")
                assertEquals(start[0, y], round[width - 1, y], "$area, row $y")
            }
            // The two columns either side of the seam differ no more than any two neighbours elsewhere do.
            val differ = { picture: Picture, x: Int ->
                (0 until picture.height).count {
                    picture[x, it] !=
                        picture[x + 1, it]
                }
            }
            val elsewhere = (0 until width - 1).maxOf { differ(start, it) }
            assertTrue(differ(round, width - 2) <= elsewhere, "$area: ${differ(round, width - 2)} > $elsewhere")
            // And where it starts, its top comes on smoothly from where it ends.
            val top = { x: Int -> (0 until layer.height).first { start[x, it] != 0 } }
            assertTrue(abs(top(0) - top(width - 1)) <= 2, "$area: ${top(0)} and ${top(width - 1)}")
        }
    }

    @Test
    fun `nothing moves in the haunted mansion's quiet bottom`() {
        val art = haunted(NightSky)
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
    fun `the haunted mansion fits any size, all of it in the lower half, still and lively`() {
        val widths = listOf(16, 30, 48, 60, 75, 89, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 65, 70, 75, 80, 85, 90, 97, 104, 137, 180, 200, 297, 300)
        val firstRows = java.util.IdentityHashMap<Picture, Int>()
        val firstRow = { picture: Picture ->
            firstRows.getOrPut(picture) {
                picture.pixels.indexOfFirst { it != 0 }.let { if (it < 0) picture.height else it / picture.width }
            }
        }
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                run {
                    val art = haunted(NightSky, area)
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
    }

    @Test
    fun `the haunted mansion's candle is lit in the settings' swatches too`() {
        val candle = SkySprites.textSafe(Color(0xFFFFD27A)).toArgb()
        listOf(BackdropArea(16, 35), BackdropArea(48, 104), BackdropArea(400, 300)).forEach { area ->
            val art = haunted(NightSky, area)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            assertTrue(candle in still.colors, "$area")
        }
    }

    private fun forest(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.Forest, sky, area, dithering) as Forest

    /** The forest's moon in [frame], if it is up. */
    private fun Forest.moon(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in moonLooks }

    /** The forest's fireflies in [frame]. */
    private fun Forest.fireflies(frame: BackdropFrame) = frame.pictures.filter { it.picture in fireflyLooks }

    /** The forest's falling leaves in [frame]. */
    private fun Forest.leaves(frame: BackdropFrame) = frame.pictures.filter { it.picture in leafLooks }

    /** The forest's motes of dust in [frame]. */
    private fun Forest.motes(frame: BackdropFrame) = frame.pictures.filter { it.picture in moteLooks }

    /** Whether one of these lies within [reach] columns of [placed], and [placed] the [rows] below it. */
    private fun List<PlacedPicture>.near(
        placed: PlacedPicture,
        reach: Int,
        rows: IntRange,
    ) = any { abs(it.x - placed.x) <= reach && placed.y - it.y in rows }

    @Test
    fun `in the forest fireflies wander and glow at dusk and at night while calm, not while still`() {
        listOf(PixelBuddyColors.Sky, NightSky).forEach { sky ->
            val art = forest(sky)
            val seen = minutes.map { art.fireflies(art.frame(it, BackdropMotion.Calm)) }
            assertTrue(seen.count { it.isNotEmpty() } > minutes.count() / 2, "${seen.count { it.isNotEmpty() }}")
            // They glow up and fade through all their looks, here and there between the trunks.
            assertEquals(
                art.fireflyLooks.size,
                seen
                    .flatten()
                    .map { it.picture }
                    .toSet()
                    .size,
            )
            assertTrue(
                seen
                    .flatten()
                    .map { it.x }
                    .toSet()
                    .size > phone.width / 3,
            )
            assertTrue(
                seen
                    .flatten()
                    .map { it.y }
                    .toSet()
                    .size > 10,
            )
            // None pops up or goes out bright: each comes and goes as a faint speck and wanders a pixel at most.
            seen.zipWithNext().forEachIndexed { step, (before, now) ->
                now.filter { it.picture !== art.fireflyLooks[0] }.forEach {
                    assertTrue(before.near(it, 1, -1..1), "$sky at ${step + 1}: one comes from nowhere")
                }
                before.filter { it.picture !== art.fireflyLooks[0] }.forEach {
                    assertTrue(now.near(it, 1, -1..1), "$sky at ${step + 1}: one goes out bright")
                }
            }
            assertTrue(minutes.all { art.fireflies(art.frame(it, BackdropMotion.Still)).isEmpty() })
            assertTrue(minutes.any { art.fireflies(art.frame(it, BackdropMotion.Lively)).isNotEmpty() })
        }
    }

    @Test
    fun `in the forest the moon's halo breathes slowly while calm, on a dark night only`() {
        val art = forest(NightSky)
        assertTrue(art.moonLooks.size >= 3)
        val still = art.moon(art.frame(0, BackdropMotion.Still))!!
        assertEquals(BackdropLayer.BEFORE_ALL, still.after)
        assertTrue(minutes.all { art.moon(art.frame(it, BackdropMotion.Still))!!.picture === still.picture })
        val looks = minutes.map { art.moon(art.frame(it, BackdropMotion.Calm))!! }
        assertEquals(art.moonLooks.size, looks.map { it.picture }.toSet().size)
        assertTrue(looks.all { it.x == still.x && it.y == still.y })
        // Softly: a look at a time, and it holds each for a while.
        val breaths = looks.map { art.moonLooks.indexOf(it.picture) }
        breaths.zipWithNext().forEach { (a, b) -> assertTrue(abs(a - b) <= 1, "$a to $b") }
        assertTrue(breaths.zipWithNext().count { (a, b) -> a != b } < minutes.count() / 4)
        // The disc stays as it is; the halo round it brightens.
        val faint = art.moonLooks.first()
        val bright = art.moonLooks.last()
        val middle = faint.width / 2
        assertEquals(faint[middle, middle], bright[middle, middle])
        val light = { look: Picture -> look.pixels.sumOf { Color(it).luminance().toDouble() } }
        assertTrue(light(bright) > light(faint))
        listOf(PixelBuddyColors.Sky, DaySky, MonoSky).forEach { sky ->
            val unlit = forest(sky)
            assertTrue(unlit.moonLooks.isEmpty(), "$sky")
            assertTrue(BackdropMotion.entries.all { unlit.moon(unlit.frame(0, it)) == null })
        }
    }

    @Test
    fun `in the forest leaves tumble down and the rows of trees drift, only while lively`() {
        val art = forest()
        val falling = minutes.map { art.leaves(art.frame(it, BackdropMotion.Lively)) }
        assertTrue(falling.count { it.isNotEmpty() } > minutes.count() / 4, "${falling.count { it.isNotEmpty() }}")
        // They tumble through their looks, down and sideways.
        assertEquals(
            art.leafLooks.size,
            falling
                .flatten()
                .map { it.picture }
                .toSet()
                .size,
        )
        assertTrue(
            falling
                .flatten()
                .map { it.x }
                .toSet()
                .size > phone.width / 3,
        )
        listOf(BackdropMotion.Calm, BackdropMotion.Still).forEach { motion ->
            assertTrue(minutes.all { art.leaves(art.frame(it, motion)).isEmpty() }, "$motion")
            assertTrue(minutes.all { step -> art.frame(step, motion).shifts.all { it == 0 } }, "$motion")
        }
        // The firs drift slower than the big trees; the far wood, with the sun's light on it, and the front stay put.
        val drifts = art.layers.map { it.drift }
        assertEquals(listOf(0, 0), listOf(drifts.first(), drifts.last()), "$drifts")
        assertTrue(drifts[FOREST_FIRS] > drifts[FOREST_TREES] && drifts[FOREST_TREES] > 0, "$drifts")
    }

    @Test
    fun `the forest's sun rays stay whole while the trees drift, the motes in them`() {
        listOf(DaySky, PixelBuddyColors.Sky).forEach { sky ->
            val art = forest(sky)
            val sunlight = art.sunlight
            assertTrue(sunlight.isNotEmpty(), "$sky")
            // The sun's light lies on the far wood, which stays put, never on a drifting row.
            art.layers.filter { it.drift > 0 }.forEach { layer ->
                assertTrue(layer.picture.colors.none { it in sunlight }, "$sky")
            }
            // As the rows drift in front, every sunlit pixel in sight lies in its shaft: no ray breaks into pieces.
            var lit = 0
            minutes.step(SHAFT_EVERY).forEach { step ->
                val frame = art.frame(step, BackdropMotion.Lively)
                val shown = art.compose(frame)
                for (y in 0 until phone.height) {
                    for (x in 0 until phone.width) {
                        if (shown[x, y] in sunlight) {
                            assertTrue(art.inShaft(x, y), "$sky at $step: $x, $y")
                            lit++
                        }
                    }
                }
                // The motes float in the rays, wherever the trees are.
                art.motes(frame).forEach { mote -> assertTrue(art.inShaft(mote.x, mote.y), "$sky at $step") }
            }
            assertTrue(lit > 0, "$sky")
        }
        assertTrue(forest(NightSky).sunlight.isEmpty())
    }

    @Test
    fun `the forest's moon stands in clear sky, and no drifting row of trees ever reaches up to it`() {
        listOf(
            phone,
            BackdropArea(400, 300),
            BackdropArea(297, 137),
            BackdropArea(137, 97),
            BackdropArea(75, 80),
            BackdropArea(48, 104),
        ).forEach { area ->
            val art = forest(NightSky, area)
            val moon = art.moon(art.frame(0, BackdropMotion.Calm))!!
            val bottom = moon.y + (moon.picture.pixels.indexOfLast { it != 0 } / moon.picture.width)
            // A drifting row is as wide as the screen, so at any shift its highest pixel is where it is at none.
            art.layers.filter { it.drift > 0 }.forEach { layer ->
                val highest = layer.y + layer.picture.pixels.indexOfFirst { it != 0 } / layer.picture.width
                assertTrue(highest > bottom, "$area: a drifting row reaches row $highest, the moon down to $bottom")
            }
        }
    }

    @Test
    fun `at night the moon catches only a few edges of the forest's crowns, no outline round every tree`() {
        val art = forest(NightSky)
        assertTrue(art.rimColors.isNotEmpty())
        var edges = 0
        var rims = 0
        art.layers.forEach { layer ->
            val picture = layer.picture
            for (y in 0 until picture.height) {
                for (x in 0 until picture.width) {
                    if (picture[x, y] == 0) continue
                    val edge =
                        listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (a, b) ->
                            picture[a, b] == 0
                        }
                    if (!edge) continue
                    edges++
                    if (picture[x, y] in art.rimColors) rims++
                }
            }
        }
        assertTrue(rims > 0)
        assertTrue(rims.toFloat() / edges < MAX_RIM_SHARE, "$rims of $edges edges")
        listOf(PixelBuddyColors.Sky, DaySky, MonoSky).forEach { assertTrue(forest(it).rimColors.isEmpty()) }
    }

    @Test
    fun `the forest lies back behind the list, muted and soft, under any sky`() {
        val saturation = { argb: Int ->
            val high = maxOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
            val low = minOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
            if (high == 0) 0f else (high - low).toFloat() / high
        }
        skies.forEach { sky ->
            val art = forest(sky)
            val scenery = art.layers.flatMap { layer -> layer.picture.pixels.filter { it != 0 } }
            val muted = scenery.map(saturation).average()
            assertTrue(muted < FOREST_SATURATION, "$sky: $muted")
            val lights = scenery.map { Color(it).luminance().toDouble() }
            val mean = lights.average()
            val spread = kotlin.math.sqrt(lights.map { (it - mean) * (it - mean) }.average())
            assertTrue(spread < FOREST_SPREAD, "$sky: $spread")
        }
    }

    @Test
    fun `the forest's far wood has a rolling skyline with clearings, no flat line`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            val far = forest(DaySky, area).layers.first().picture
            val tops = (0 until far.width).map { x -> (0 until far.height).first { far[x, it] != 0 } }
            assertTrue(tops.toSet().size >= MIN_SKYLINE_ROWS, "$area: ${tops.toSet().size}")
            assertTrue(tops.max() - tops.min() >= MIN_SKYLINE_ROWS, "$area: ${tops.min()} to ${tops.max()}")
            var run = 1
            val longest =
                tops.zipWithNext().maxOf { (a, b) ->
                    run = if (a == b) run + 1 else 1
                    run
                }
            assertTrue(longest < area.width / 4, "$area: $longest columns flat")
        }
    }

    @Test
    fun `the forest's leaves come loose hidden in the canopy and land behind the moss`() {
        val art = forest()
        val frames = minutes.map { art.frame(it, BackdropMotion.Lively) }
        val hidden = { frame: BackdropFrame, leaf: PlacedPicture ->
            val without = BackdropFrame(frame.shifts, frame.pictures.filter { it !== leaf })
            assertContentEquals(art.compose(without).pixels, art.compose(frame).pixels)
        }
        var comings = 0
        var goings = 0
        frames.zipWithNext().forEach { (before, now) ->
            val earlier = art.leaves(before)
            val later = art.leaves(now)
            // A leaf falls a row at most a step, a little sideways: one that wasn't there just now has come loose.
            later.filter { !earlier.near(it, 2, 0..1) }.forEach {
                hidden(now, it)
                comings++
            }
            earlier.filter { leaf -> later.none { abs(it.x - leaf.x) <= 2 && it.y - leaf.y in 0..1 } }.forEach {
                hidden(before, it)
                goings++
            }
        }
        assertTrue(comings > 0 && goings > 0, "$comings, $goings")
    }

    @Test
    fun `by day nothing in the forest glows or flickers, no moon or fireflies, and the lantern is out`() {
        val art = forest(DaySky)
        val lantern = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()
        assertTrue(art.layers.none { lantern in it.picture.colors })
        minutes.forEach { step ->
            BackdropMotion.entries.forEach { motion ->
                val frame = art.frame(step, motion)
                assertTrue(art.moon(frame) == null && art.fireflies(frame).isEmpty(), "$motion at $step")
            }
        }
    }

    @Test
    fun `by day motes of dust float down the forest's sun rays while calm, never at dusk or at night`() {
        val art = forest(DaySky)
        val frames = minutes.map { art.frame(it, BackdropMotion.Calm) }
        val motes = frames.map { art.motes(it) }
        assertTrue(motes.all { it.isNotEmpty() })
        assertEquals(
            art.moteLooks.size,
            motes
                .flatten()
                .map { it.picture }
                .toSet()
                .size,
        )
        // Slowly, a row at most a step: one comes faintly into the light and goes behind the big trees' ground.
        var comings = 0
        var goings = 0
        minutes.drop(1).forEach { step ->
            val before = motes[(step - 1).toInt()]
            val now = motes[step.toInt()]
            now.filter { !before.near(it, 2, 0..1) }.forEach {
                assertTrue(it.picture === art.moteLooks.first(), "at $step")
                comings++
            }
            before.filter { mote -> now.none { abs(it.x - mote.x) <= 2 && it.y - mote.y in 0..1 } }.forEach { mote ->
                val frame = frames[(step - 1).toInt()]
                val without = BackdropFrame(frame.shifts, frame.pictures.filter { it !== mote })
                assertContentEquals(art.compose(without).pixels, art.compose(frame).pixels, "at $step")
                goings++
            }
        }
        assertTrue(comings > 0 && goings > 0, "$comings, $goings")
        assertTrue(minutes.all { art.motes(art.frame(it, BackdropMotion.Still)).isEmpty() })
        listOf(PixelBuddyColors.Sky, NightSky).forEach { sky ->
            val dark = forest(sky)
            assertTrue(minutes.all { dark.motes(dark.frame(it, BackdropMotion.Calm)).isEmpty() }, "$sky")
        }
    }

    @Test
    fun `nothing in the forest's drifting rows of trees is dithered, so they come round without a seam`() {
        skies.forEach { sky ->
            val dithered = forest(sky, dithering = true)
            val smooth = forest(sky, dithering = false)
            dithered.layers.indices.filter { dithered.layers[it].drift > 0 }.forEach { layer ->
                assertContentEquals(dithered.layers[layer].picture.pixels, smooth.layers[layer].picture.pixels)
            }
        }
    }

    @Test
    fun `the forest's drifting rows of trees come round the width without a seam`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            listOf(NightSky, DaySky).forEach { sky ->
                val art = forest(sky, area)
                art.layers.filter { it.drift > 0 }.forEach { drifting ->
                    val layer = drifting.picture
                    val width = area.width
                    val shifted = { shift: Int ->
                        Picture(width, layer.height).also {
                            it.draw(layer, shift, 0)
                            if (shift != 0) it.draw(layer, shift - width, 0)
                        }
                    }
                    val start = shifted(0)
                    // Shifted by all but a column, the picture's right edge lies just left of its left edge.
                    val round = shifted(width - 1)
                    for (y in 0 until layer.height) {
                        assertEquals(start[width - 1, y], round[width - 2, y], "$area, row $y")
                        assertEquals(start[0, y], round[width - 1, y], "$area, row $y")
                    }
                    // Nothing is cut off at the seam: about as few shapes start or end between its two columns as
                    // between any two elsewhere. (A tree may happen to stand at it: its trunk's and crown's edges
                    // are no cut, but may fall together there.)
                    val edges = { picture: Picture, x: Int ->
                        (0 until picture.height).count { (picture[x, it] == 0) != (picture[x + 1, it] == 0) }
                    }
                    val elsewhere = (0 until width - 1).maxOf { edges(start, it) }
                    val seam = edges(round, width - 2)
                    assertTrue(seam <= elsewhere * SEAM_SLACK, "$area: $seam > $elsewhere")
                    // And the treetops run on over the seam as they do anywhere else.
                    val top = { x: Int -> (0 until layer.height).firstOrNull { start[x, it] != 0 } ?: layer.height }
                    val steepest = (0 until width - 1).maxOf { abs(top(it) - top(it + 1)) }
                    assertTrue(abs(top(0) - top(width - 1)) <= steepest, "$area: ${top(0)} and ${top(width - 1)}")
                }
            }
        }
    }

    @Test
    fun `nothing moves in the forest's quiet bottom`() {
        listOf(NightSky, DaySky).forEach { sky ->
            val art = forest(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            minutes.forEach { step ->
                val shown = art.compose(art.frame(step, BackdropMotion.Lively))
                for (y in quiet until phone.height) {
                    for (x in 0 until phone.width) assertEquals(still[x, y], shown[x, y], "at $step: $x, $y")
                }
            }
        }
    }

    @Test
    fun `the forest fits any size, all of it in the lower half, still and lively`() {
        val widths = listOf(16, 30, 48, 60, 75, 89, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 65, 70, 75, 80, 85, 90, 97, 104, 137, 180, 200, 297, 300)
        val firstRows = java.util.IdentityHashMap<Picture, Int>()
        val firstRow = { picture: Picture ->
            firstRows.getOrPut(picture) {
                picture.pixels.indexOfFirst { it != 0 }.let { if (it < 0) picture.height else it / picture.width }
            }
        }
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(NightSky, DaySky).forEach { sky ->
                    val art = forest(sky, area)
                    val still = art.compose(art.frame(0, BackdropMotion.Still))
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: the ground and the trees all across.
                    val ground = (0 until width).count { x -> still[x, height - 1] != 0 }
                    assertEquals(width, ground, "$area")
                    for (step in 0L until SIZE_STEPS) {
                        art.frame(step, BackdropMotion.Lively).pictures.forEach {
                            val row = it.y + firstRow(it.picture)
                            assertTrue(row > height / 2, "$area at $step: a picture reaches row $row")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `the forest's lantern is lit in the settings' swatches too`() {
        val lantern = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()
        listOf(BackdropArea(16, 35), BackdropArea(48, 104), BackdropArea(400, 300)).forEach { area ->
            val art = forest(NightSky, area)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            assertTrue(lantern in still.colors, "$area")
        }
    }

    private fun tentacle(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.TentacleCartoon, sky, area, dithering) as TentacleCartoon

    /** Each tentacle cartoon's tentacle pictures, as a set: there are many of them. */
    private val tentacleSets = java.util.IdentityHashMap<TentacleCartoon, Set<Picture>>()

    /** The tentacle in [frame], if it is out. */
    private fun TentacleCartoon.tentacle(frame: BackdropFrame): PlacedPicture? {
        val looks = tentacleSets.getOrPut(this) { tentacleLooks.toHashSet() }
        return frame.pictures.firstOrNull { it.picture in looks }
    }

    /** Where [placed]'s foot stands: the middle of its last row, and that row. */
    private fun foot(placed: PlacedPicture): Pair<Int, Int> {
        val picture = placed.picture
        val row = picture.height - 1
        val drawn = (0 until picture.width).filter { picture[it, row] != 0 }
        return placed.x + (drawn.first() + drawn.last()) / 2 to placed.y + row
    }

    /** How wide [placed]'s foot is: its last row, drawn. */
    private fun footWidth(placed: PlacedPicture) =
        placed.picture.let { picture -> (0 until picture.width).count { picture[it, picture.height - 1] != 0 } }

    /** The tentacle's peeks over [steps]: each a run of the steps it is out, with it as it is at each. */
    private fun TentacleCartoon.peeks(
        steps: LongRange,
        motion: BackdropMotion,
    ): List<List<PlacedPicture>> {
        val peeks = mutableListOf<MutableList<PlacedPicture>>()
        var out = false
        steps.forEach { step ->
            val placed = tentacle(frame(step, motion))
            if (placed != null) {
                if (!out) peeks += mutableListOf<PlacedPicture>()
                peeks.last() += placed
            }
            out = placed != null
        }
        // The first and the last may be cut off by the range.
        return peeks.drop(1).dropLast(1)
    }

    /** The washing on the tentacle cartoon's line in [frame]. */
    private fun TentacleCartoon.washing(frame: BackdropFrame) =
        frame.pictures.filter { placed -> washingLooks.any { placed.picture in it } }

    private fun TentacleCartoon.looksOf(
        frame: BackdropFrame,
        looks: List<Picture>,
    ) = frame.pictures.filter { it.picture in looks }

    @Test
    fun `the tentacle peeks out of the manhole and the alleys in turn, never from the same spot twice running`() {
        val art = tentacle()
        val peeks = art.peeks(0L until PEEK_STEPS, BackdropMotion.Calm)
        assertTrue(peeks.size > 10, "${peeks.size} peeks")
        // Each peek stays at its spot: its foot doesn't slide, and it comes up behind the same layer.
        val spots =
            peeks.map { peek ->
                val feet = peek.map { foot(it) }
                assertTrue(feet.all { (x, y) -> abs(x - feet[0].first) <= 1 && y == feet[0].second }, "$feet")
                assertTrue(peek.all { it.after == peek[0].after })
                Triple(feet[0].first, feet[0].second, peek[0].after)
            }
        // Spots a few pixels apart are one: the foot's middle moves a pixel with the pose.
        val distinct = mutableListOf<Triple<Int, Int, Int>>()
        val which =
            spots.map { spot ->
                distinct.indexOfFirst { abs(it.first - spot.first) <= 2 && it.second == spot.second }.takeIf { it >= 0 }
                    ?: distinct.size.also { distinct += spot }
            }
        assertTrue(distinct.size >= 3, "$distinct")
        which.zipWithNext().forEach { (a, b) -> assertTrue(a != b, "the same spot twice running: $which") }
        // Every spot comes round again and again, in an order of its own each time.
        assertTrue(
            which
                .groupingBy { it }
                .eachCount()
                .values
                .all { it >= 2 },
            "$which",
        )
        assertTrue(
            which
                .windowed(distinct.size)
                .map { it }
                .toSet()
                .size > 2,
            "$which",
        )
        // Up out of the manhole in front, and from behind the pavement in the alleys between the houses.
        assertEquals(setOf(TENTACLE_TOWN, TENTACLE_FRONT), distinct.map { it.third }.toSet())
        // All along the row of houses, not bunched up.
        assertTrue(distinct.maxOf { it.first } - distinct.minOf { it.first } > phone.width / 3, "$distinct")
    }

    @Test
    fun `the tentacle rises out of the ground smoothly, pose by pose, and ducks back the same way`() {
        listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
            val art = tentacle()
            val peeks = art.peeks(0L until PEEK_STEPS, motion)
            val tallest = peeks.flatten().maxOf { it.picture.height }
            peeks.forEach { peek ->
                // It comes up from a stub and goes back down to one: it never pops in or out tall.
                assertTrue(peek.first().picture.height < tallest / 4, "$motion: ${peek.first().picture.height}")
                assertTrue(peek.last().picture.height < tallest / 4, "$motion: ${peek.last().picture.height}")
                // While calm, a pose at a time: its top moves a few rows a step at most.
                if (motion == BackdropMotion.Calm) {
                    peek.zipWithNext().forEach { (a, b) ->
                        assertTrue(abs(a.y - b.y) <= CALM_RISE, "$motion: ${a.y} to ${b.y}")
                    }
                }
                // And it holds no pose for long: it is always on the move.
                assertTrue(peek.map { it.picture }.toSet().size > peek.size / 3, "$motion")
            }
        }
    }

    @Test
    fun `lively, the tentacle is bolder, stretching taller and thinner and squashing fatter than calm`() {
        val art = tentacle()
        val calm = art.peeks(0L until PEEK_STEPS, BackdropMotion.Calm).flatten()
        val lively = art.peeks(0L until PEEK_STEPS, BackdropMotion.Lively).flatten()
        assertTrue(lively.maxOf { it.picture.height } > calm.maxOf { it.picture.height })
        assertTrue(lively.maxOf { footWidth(it) } > calm.maxOf { footWidth(it) })
        assertTrue(lively.minOf { footWidth(it) } < calm.minOf { footWidth(it) })
        // It's out more of the time, too, and in more poses.
        assertTrue(lively.size > calm.size, "${lively.size}, calm ${calm.size}")
        assertTrue(lively.map { it.picture }.toSet().size > calm.map { it.picture }.toSet().size)
        // And it stands tall: a good part of the room between the houses' feet and the middle of the screen.
        assertTrue(lively.maxOf { it.picture.height } > phone.height / 5)
    }

    @Test
    fun `the tentacle peeks only now and then, a surprise, and most of the time the town is quiet`() {
        val art = tentacle()
        mapOf(BackdropMotion.Calm to CALM_OUT, BackdropMotion.Lively to LIVELY_OUT).forEach { (motion, most) ->
            val out = (0L until PEEK_STEPS).count { art.tentacle(art.frame(it, motion)) != null }
            assertTrue(out in 1 until (PEEK_STEPS * most).toInt(), "$motion: out $out of $PEEK_STEPS")
        }
    }

    @Test
    fun `lively, the tentacle peeks boldly out of the alleys too, from behind the pavement`() {
        val art = tentacle()
        val peeks = art.peeks(0L until PEEK_STEPS, BackdropMotion.Lively)
        val alleys = peeks.filter { peek -> peek.all { it.after == TENTACLE_TOWN } }
        assertTrue(alleys.size > peeks.size / 3, "${alleys.size} of ${peeks.size}")
        // As tall, as stretched and as squashed as anywhere.
        val tallest = peeks.flatten().maxOf { it.picture.height }
        alleys.forEach { peek -> assertTrue(peek.maxOf { it.picture.height } >= tallest * 3 / 4) }
        // Its foot behind the pavement's top edge, between two houses: no house's wall is in front of it.
        alleys.flatten().forEach { placed ->
            val (x, row) = foot(placed)
            val town = art.layers[TENTACLE_TOWN]
            assertEquals(0, town.picture[x, row - 2 - town.y], "at $x")
        }
    }

    @Test
    fun `a still tentacle cartoon draws one tentacle picture, calm and lively draw their poses when they first peek`() {
        val art = tentacle()
        minutes.forEach { art.frame(it, BackdropMotion.Still) }
        art.compose(art.frame(0, BackdropMotion.Still))
        assertEquals(1, art.tentacleDrawn)
        // Calm, its calm poses, once: a good many, for smooth peeks, but not many more.
        (0L until PEEK_STEPS).forEach { art.frame(it, BackdropMotion.Calm) }
        val calm = art.tentacleDrawn
        assertTrue(calm in MIN_CALM_POSES..MAX_CALM_POSES, "$calm")
        (0L until PEEK_STEPS).forEach { art.frame(it, BackdropMotion.Calm) }
        assertEquals(calm, art.tentacleDrawn)
        (0L until PEEK_STEPS).forEach { art.frame(it, BackdropMotion.Lively) }
        assertTrue(art.tentacleDrawn in calm + 1..MAX_POSES, "${art.tentacleDrawn}")
        assertEquals(art.tentacleDrawn, art.tentacleLooks.size)
    }

    @Test
    fun `the town lies back behind the list, muted and outlined softly in its own colours, the tentacle the boldest`() {
        val saturation = { argb: Int ->
            val high = maxOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
            val low = minOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
            if (high == 0) 0f else (high - low).toFloat() / high
        }
        val chroma = { argb: Int ->
            maxOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF) -
                minOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
        }
        skies.forEach { sky ->
            val art = tentacle(sky)
            val town = art.layers[TENTACLE_TOWN].picture
            val houses = town.pixels.filter { it != 0 }
            val tentacle = art.tentacleLooks.flatMap { look -> look.pixels.filter { it != 0 } }
            assertTrue(houses.map(saturation).average() < HOUSE_SATURATION, "$sky: ${houses.map(saturation).average()}")
            val muted = houses.map(chroma).average() / tentacle.map(chroma).average()
            assertTrue(muted < HOUSE_CHROMA, "$sky: the houses are $muted as colourful as the tentacle")
            // The houses' outlines, on top of their roofs: in their own colours, none near black.
            val outlines =
                (0 until town.width).mapNotNull { x ->
                    (0 until town.height).firstOrNull { town[x, it] != 0 }?.let { town[x, it] }
                }
            assertTrue(outlines.toSet().size >= OUTLINE_COLOURS, "$sky: ${outlines.toSet().size}")
            outlines.forEach {
                assertTrue(
                    Color(it).luminance() > OUTLINE_LUMINANCE,
                    "$sky: ${Integer.toHexString(it)}",
                )
            }
        }
    }

    @Test
    fun `still, the tentacle is up out of the manhole in a good pose`() {
        val art = tentacle()
        val still = art.frame(0, BackdropMotion.Still)
        val up = art.tentacle(still)!!
        assertEquals(TENTACLE_FRONT, up.after)
        // All the way out: as tall as it stands at its tallest while calm.
        val calm = art.peeks(0L until PEEK_STEPS, BackdropMotion.Calm).flatten()
        assertTrue(up.picture.height >= calm.maxOf { it.picture.height } * 3 / 4, "${up.picture.height}")
        // The manhole's lip goes over its foot, after it.
        val lip = still.pictures.last()
        assertTrue(lip !== up && lip.after == TENTACLE_FRONT)
        assertTrue(foot(up).second in lip.y until lip.y + lip.picture.height)
    }

    @Test
    fun `the tentacle's foot is always hidden, behind the pavement or in the manhole`() {
        val art = tentacle()
        listOf(
            BackdropMotion.Still to (0L..0L),
            BackdropMotion.Calm to (0L until PEEK_STEPS),
            BackdropMotion.Lively to (0L until PEEK_STEPS),
        ).forEach { (motion, steps) ->
            (steps step FOOT_EVERY).forEach { step ->
                val frame = art.frame(step, motion)
                val up = art.tentacle(frame) ?: return@forEach
                val without = BackdropFrame(frame.shifts, frame.pictures.filter { it !== up })
                val shown = art.compose(frame)
                val bare = art.compose(without)
                val (_, row) = foot(up)
                for (x in up.x until up.x + up.picture.width) {
                    if (x in 0 until phone.width) assertEquals(bare[x, row], shown[x, row], "$motion at $step: $x")
                }
            }
        }
    }

    @Test
    fun `the tentacle is a warm coral, never purple or green, under any sky`() {
        skies.forEach { sky ->
            val art = tentacle(sky)
            art.tentacleLooks
                .flatMap { it.colors }
                .toSet()
                .forEach { argb ->
                    val r = argb shr 16 and 0xFF
                    val g = argb shr 8 and 0xFF
                    val b = argb and 0xFF
                    // Its outline is dark and may be anything; its body is red before it is green or blue.
                    if (Color(argb).luminance() > OUTLINE_LUMINANCE) {
                        assertTrue(r > g && r > b, "$sky: ${Integer.toHexString(argb)}")
                    }
                }
        }
    }

    @Test
    fun `while calm the weathervane swings and the mailbox boings, while still neither moves`() {
        val art = tentacle()
        val calm = minutes.map { art.frame(it, BackdropMotion.Calm) }
        val still = minutes.map { art.frame(it, BackdropMotion.Still) }
        listOf(art.vaneLooks, art.mailboxLooks).forEach { looks ->
            assertTrue(calm.all { art.looksOf(it, looks).size == 1 })
            assertTrue(calm.map { art.looksOf(it, looks)[0].picture }.toSet().size >= 3)
            assertEquals(1, still.map { art.looksOf(it, looks)[0].picture }.toSet().size)
        }
        // The vane swings gently, a look at a time; the mailbox mostly rests and boings now and then.
        val turns = calm.map { art.vaneLooks.indexOf(art.looksOf(it, art.vaneLooks)[0].picture) }
        turns.zipWithNext().forEach { (a, b) -> assertTrue(abs(a - b) <= 1, "$a to $b") }
        val rest = still[0].let { art.looksOf(it, art.mailboxLooks)[0].picture }
        val resting = calm.count { art.looksOf(it, art.mailboxLooks)[0].picture === rest }
        assertTrue(resting > minutes.count() / 2, "$resting")
        // The lamp and the washing keep still while calm.
        assertEquals(1, calm.map { art.looksOf(it, art.lampLooks)[0].picture }.toSet().size)
        assertTrue(
            calm.all { frame ->
                art.washing(frame).all { washed ->
                    art.washingLooks.any {
                        washed.picture ===
                            it[0]
                    }
                }
            },
        )
    }

    @Test
    fun `lively, the lamp sways, the washing flaps and the chimneys puff smoke rings that rise`() {
        val art = tentacle()
        val lively = minutes.map { art.frame(it, BackdropMotion.Lively) }
        assertTrue(lively.map { art.looksOf(it, art.lampLooks)[0].picture }.toSet().size >= 3)
        art.washingLooks.forEach { piece ->
            assertEquals(
                piece.size,
                lively
                    .flatMap { art.looksOf(it, piece) }
                    .map { it.picture }
                    .toSet()
                    .size,
            )
        }
        val rings = lively.map { art.looksOf(it, art.smokeLooks) }
        assertTrue(rings.all { it.isNotEmpty() })
        assertEquals(
            art.smokeLooks.size,
            rings
                .flatten()
                .map { it.picture }
                .toSet()
                .size,
        )
        // A ring rises as it grows: the bigger ones are higher.
        val heights =
            art.smokeLooks.map { look ->
                rings
                    .flatten()
                    .filter { it.picture === look }
                    .map { it.y }
                    .average()
            }
        heights.zipWithNext().forEach { (a, b) -> assertTrue(b < a + SMOKE_SLACK, "$heights") }
        listOf(BackdropMotion.Calm, BackdropMotion.Still).forEach { motion ->
            assertTrue(minutes.all { art.looksOf(art.frame(it, motion), art.smokeLooks).isEmpty() }, "$motion")
        }
    }

    @Test
    fun `at night a crooked moon and twinkling stars come out over the roofs, and the windows are lit`() {
        val art = tentacle(NightSky)
        assertEquals(1, art.moonLooks.size)
        val calm = minutes.map { art.frame(it, BackdropMotion.Calm) }
        calm.forEach { frame ->
            val sky = art.looksOf(frame, art.moonLooks + art.starLooks)
            assertTrue(sky.size > 3 && sky.all { it.after == BackdropLayer.BEFORE_ALL })
            assertTrue(sky.all { it.y > phone.height / 2 })
        }
        // The stars twinkle now and then while calm, never while still.
        val stars = calm.flatMap { art.looksOf(it, art.starLooks) }
        val twinkles = stars.count { it.picture === art.starLooks[1] }
        assertTrue(twinkles in 1 until stars.size / 2, "$twinkles of ${stars.size}")
        assertTrue(
            minutes.all { step ->
                art.looksOf(art.frame(step, BackdropMotion.Still), art.starLooks).all {
                    it.picture ===
                        art.starLooks[0]
                }
            },
        )
        val window = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()
        assertTrue(window in art.layers[TENTACLE_TOWN].picture.colors)
    }

    @Test
    fun `by day nothing in the tentacle cartoon is lit or twinkles, and no moon or stars come out`() {
        val lamp = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()
        val glow = SkySprites.textSafe(Color(0xFFF08A3A)).toArgb()
        listOf(DaySky, MonoSky).forEach { sky ->
            val art = tentacle(sky)
            assertTrue(art.moonLooks.isEmpty() && art.starLooks.isEmpty(), "$sky")
            assertTrue(art.layers.none { lamp in it.picture.colors || glow in it.picture.colors }, "$sky")
            minutes.step(SKY_EVERY).forEach { step ->
                BackdropMotion.entries.forEach { motion ->
                    val frame = art.frame(step, motion)
                    assertTrue(frame.pictures.none { it.after == BackdropLayer.BEFORE_ALL }, "$sky, $motion at $step")
                    assertTrue(frame.pictures.none { lamp in it.picture.colors }, "$sky, $motion at $step")
                }
            }
        }
        // At dusk the windows are lit, but the moon and stars wait for the dark.
        val dusk = tentacle()
        assertTrue(dusk.moonLooks.isEmpty() && dusk.starLooks.isEmpty())
        assertTrue(lamp in dusk.layers[TENTACLE_TOWN].picture.colors)
    }

    @Test
    fun `nothing in the tentacle cartoon's drifting far roofs is dithered, so they come round without a seam`() {
        skies.forEach { sky ->
            val dithered = tentacle(sky, dithering = true)
            val smooth = tentacle(sky, dithering = false)
            val drifting = dithered.layers.indices.filter { dithered.layers[it].drift > 0 }
            assertEquals(listOf(0), drifting, "$sky")
            assertContentEquals(dithered.layers[0].picture.pixels, smooth.layers[0].picture.pixels, "$sky")
        }
    }

    @Test
    fun `the tentacle cartoon's drifting far roofs come round the width without a seam`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            listOf(NightSky, DaySky).forEach { sky ->
                val art = tentacle(sky, area)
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
                for (y in 0 until layer.height) {
                    assertEquals(start[width - 1, y], round[width - 2, y], "$area, row $y")
                    assertEquals(start[0, y], round[width - 1, y], "$area, row $y")
                }
                // Nothing is cut off at the seam: about as few shapes start or end there as between any two columns.
                val edges = { picture: Picture, x: Int ->
                    (0 until picture.height).count { (picture[x, it] == 0) != (picture[x + 1, it] == 0) }
                }
                val elsewhere = (0 until width - 1).maxOf { edges(start, it) }
                val seam = edges(round, width - 2)
                assertTrue(seam <= elsewhere * SEAM_SLACK, "$area: $seam > $elsewhere")
                // And the roofs' tops run on over the seam as they do anywhere else.
                val top = { x: Int -> (0 until layer.height).firstOrNull { start[x, it] != 0 } ?: layer.height }
                val steepest = (0 until width - 1).maxOf { abs(top(it) - top(it + 1)) }
                assertTrue(abs(top(0) - top(width - 1)) <= steepest, "$area: ${top(0)} and ${top(width - 1)}")
            }
        }
    }

    @Test
    fun `nothing moves in the tentacle cartoon's quiet bottom`() {
        listOf(NightSky, DaySky).forEach { sky ->
            val art = tentacle(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            BackdropMotion.entries.forEach { motion ->
                minutes.forEach { step ->
                    val shown = art.compose(art.frame(step, motion))
                    for (y in quiet until phone.height) {
                        for (x in 0 until phone.width) {
                            assertEquals(still[x, y], shown[x, y], "$motion at $step: $x, $y")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `the tentacle cartoon fits any size, all of it in the lower half, and the tentacle always peeks`() {
        val widths = listOf(16, 30, 48, 60, 75, 89, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 65, 70, 75, 80, 85, 90, 97, 104, 137, 180, 200, 297, 300)
        val firstRows = java.util.IdentityHashMap<Picture, Int>()
        val firstRow = { picture: Picture ->
            firstRows.getOrPut(picture) {
                picture.pixels.indexOfFirst { it != 0 }.let { if (it < 0) picture.height else it / picture.width }
            }
        }
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(NightSky, DaySky).forEach { sky ->
                    val art = tentacle(sky, area)
                    val frame = art.frame(0, BackdropMotion.Still)
                    val still = art.compose(frame)
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: the ground all across, and the tentacle up and in sight, its foot on the screen.
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    val up = art.tentacle(frame)
                    assertTrue(up != null && foot(up).first in 0 until width, "$area")
                    assertTrue(up.picture.height > 3, "$area")
                    val spots = mutableSetOf<Pair<Int, Int>>()
                    for (step in 0L until SIZE_STEPS) {
                        val lively = art.frame(step, BackdropMotion.Lively)
                        lively.pictures.forEach {
                            val row = it.y + firstRow(it.picture)
                            assertTrue(row > height / 2, "$area at $step: a picture reaches row $row")
                        }
                        art.tentacle(lively)?.let { spots += foot(it) }
                    }
                    // It comes out at more than one spot, at any size.
                    // (A spot in the square may lie just in front of an alley's: it is lower.)
                    val apart = spots.any { (x, y) -> spots.any { abs(it.first - x) > 2 || it.second != y } }
                    assertTrue(apart, "$area: $spots")
                }
            }
        }
    }

    @Test
    fun `the tentacle cartoon's windows are lit in the settings' swatches too`() {
        val window = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()
        listOf(BackdropArea(16, 35), BackdropArea(48, 104), BackdropArea(400, 300)).forEach { area ->
            val art = tentacle(NightSky, area)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            assertTrue(window in still.colors, "$area")
        }
    }

    private fun mine(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.Mine, sky, area, dithering) as Mine

    /** The mine's lanterns in [frame], left to right. */
    private fun Mine.lanterns(frame: BackdropFrame) =
        frame.pictures.filter { it.picture in lanternLooks }.sortedBy { it.x }

    /** The mine's forge's fire in [frame]. */
    private fun Mine.fire(frame: BackdropFrame) = frame.pictures.first { it.picture in forgeLooks }

    /** The sparks over the mine's forge in [frame]. */
    private fun Mine.sparks(frame: BackdropFrame) = frame.pictures.filter { it.picture in sparkLooks }

    /** The puffs of smoke over the mine's forge in [frame]. */
    private fun Mine.smoke(frame: BackdropFrame) = frame.pictures.filter { it.picture in smokeLooks }

    /** The mine's cart in [frame], if it is in sight. */
    private fun Mine.cart(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in cartLooks }

    @Test
    fun `in the mine the lanterns and the forge flicker softly at dusk and at night while calm, not while still`() {
        listOf(PixelBuddyColors.Sky, NightSky).forEach { sky ->
            val art = mine(sky)
            val still = art.frame(0, BackdropMotion.Still)
            val posts = art.lanterns(still)
            assertTrue(posts.size >= 2, "$sky: ${posts.size}")
            // Each light has its looks, brightest first; still, each burns at its brightest.
            val levels = art.lanternLooks.size / posts.size
            assertTrue(levels >= 3, "$levels")
            assertEquals(levels, art.forgeLooks.size)
            val level = { placed: PlacedPicture -> art.lanternLooks.indexOf(placed.picture) % levels }
            minutes.forEach { step ->
                val frame = art.frame(step, BackdropMotion.Still)
                assertTrue(art.lanterns(frame).all { level(it) == 0 }, "$sky at $step")
                assertTrue(art.fire(frame).picture === art.forgeLooks[0], "$sky at $step")
            }
            listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                val frames = minutes.map { art.frame(it, motion) }
                // Every lantern stays where it hangs and goes through all its looks, a look at a time, now and then.
                posts.indices.forEach { i ->
                    val looks = frames.map { art.lanterns(it)[i] }
                    assertTrue(looks.all { it.x == posts[i].x && it.y == posts[i].y }, "$sky, $motion")
                    val burning = looks.map(level)
                    assertEquals(levels, burning.toSet().size, "$sky, $motion, lantern $i")
                    burning.zipWithNext().forEach { (a, b) -> assertTrue(abs(a - b) <= 1, "$sky, $motion: $a to $b") }
                    assertTrue(burning.count { it == 0 } > minutes.count() / 3, "$sky, $motion: mostly bright")
                    assertTrue(burning.zipWithNext().count { (a, b) -> a != b } < minutes.count() / 4)
                }
                // The lanterns flicker each in its own time.
                val first = frames.map { level(art.lanterns(it)[0]) }
                val second = frames.map { level(art.lanterns(it)[1]) }
                assertTrue(first != second, "$sky, $motion")
                // The forge's fire breathes the same way, a little livelier.
                val fire = frames.map { art.forgeLooks.indexOf(art.fire(it).picture) }
                assertEquals(art.forgeLooks.size, fire.toSet().size, "$sky, $motion")
                fire.zipWithNext().forEach { (a, b) -> assertTrue(abs(a - b) <= 1, "$sky, $motion: fire $a to $b") }
                assertTrue(fire.zipWithNext().count { (a, b) -> a != b } < minutes.count() / 3)
            }
        }
    }

    @Test
    fun `by day nothing in the mine is lit or flickers and no sparks fly, the forge only smokes`() {
        val art = mine(DaySky)
        val lights =
            listOf(MINE_LAMP, 0xFFFFC070, 0xFFFFE6A0).map { SkySprites.textSafe(Color(it)).toArgb() }
        assertTrue(art.layers.none { layer -> lights.any { it in layer.picture.colors } })
        assertTrue(art.sparkLooks.isEmpty())
        // One look for each light: nothing to flicker.
        val posts = art.lanterns(art.frame(0, BackdropMotion.Still))
        assertEquals(posts.size, art.lanternLooks.size)
        assertEquals(1, art.forgeLooks.size)
        minutes.forEach { step ->
            BackdropMotion.entries.forEach { motion ->
                val frame = art.frame(step, motion)
                val colors = frame.pictures.flatMap { it.picture.colors }.toSet()
                assertTrue(lights.none { it in colors }, "$motion at $step")
                assertTrue(art.sparks(frame).isEmpty(), "$motion at $step")
            }
        }
    }

    @Test
    fun `in the mine sparks rise from the forge's chimney at dusk and at night while calm, more while lively`() {
        listOf(PixelBuddyColors.Sky, NightSky).forEach { sky ->
            val art = mine(sky)
            assertTrue(art.smokeLooks.isEmpty())
            val calm = minutes.map { art.sparks(art.frame(it, BackdropMotion.Calm)) }
            val lively = minutes.map { art.sparks(art.frame(it, BackdropMotion.Lively)) }
            assertTrue(calm.count { it.isNotEmpty() } > minutes.count() / 2, "$sky: ${calm.count { it.isNotEmpty() }}")
            assertTrue(lively.sumOf { it.size } > calm.sumOf { it.size } * 3 / 2, "$sky")
            assertTrue(minutes.all { art.sparks(art.frame(it, BackdropMotion.Still)).isEmpty() }, "$sky")
            listOf(calm, lively).forEach { seen ->
                // They fade through all their looks over the forge, rising well up the rock.
                assertEquals(
                    art.sparkLooks.size,
                    seen
                        .flatten()
                        .map { it.picture }
                        .toSet()
                        .size,
                    "$sky",
                )
                val fire = art.fire(art.frame(0, BackdropMotion.Still))
                val chimney = seen.flatten().filter { it.picture === art.sparkLooks[0] }.maxOf { it.y }
                assertTrue(seen.flatten().all { it.y <= chimney && abs(it.x - fire.x - fire.picture.width / 2) < 20 })
                assertTrue(chimney - seen.flatten().minOf { it.y } >= MIN_SPARK_RISE, "$sky")
                // Steadily: each comes out of the chimney bright, rises a row at most a step, drifts a little and
                // fades a look at a time, and goes out at its faintest, never mid-air.
                val look = { placed: PlacedPicture -> art.sparkLooks.indexOf(placed.picture) }
                val faintest = art.sparkLooks.size - 1
                seen.zipWithNext().forEachIndexed { step, (before, now) ->
                    val follows = { earlier: PlacedPicture, later: PlacedPicture ->
                        abs(later.x - earlier.x) <= 2 && earlier.y - later.y in 0..1 &&
                            look(later) - look(earlier) in 0..1
                    }
                    now.filter { look(it) != 0 }.forEach { spark ->
                        assertTrue(before.any { follows(it, spark) }, "$sky at ${step + 1}: one comes from nowhere")
                    }
                    now.filter { look(it) == 0 && before.none { b -> follows(b, it) } }.forEach {
                        assertEquals(chimney, it.y, "$sky at ${step + 1}: one comes out of the rock")
                    }
                    before.filter { look(it) != faintest }.forEach { spark ->
                        assertTrue(now.any { follows(spark, it) }, "$sky at ${step + 1}: one goes out bright")
                    }
                }
            }
        }
    }

    @Test
    fun `by day puffs of smoke rise from the mine's forge while calm, more while lively, never at dusk or at night`() {
        val art = mine(DaySky)
        val calm = minutes.map { art.smoke(art.frame(it, BackdropMotion.Calm)) }
        val lively = minutes.map { art.smoke(art.frame(it, BackdropMotion.Lively)) }
        assertTrue(calm.count { it.isNotEmpty() } > minutes.count() / 2)
        assertTrue(lively.sumOf { it.size } > calm.sumOf { it.size })
        assertEquals(
            art.smokeLooks.size,
            calm
                .flatten()
                .map { it.picture }
                .toSet()
                .size,
        )
        assertTrue(minutes.all { art.smoke(art.frame(it, BackdropMotion.Still)).isEmpty() })
        // Slowly: a row at most a step, and a puff grows from small.
        calm.zipWithNext().forEachIndexed { step, (before, now) ->
            now.filter { it.picture !== art.smokeLooks[0] }.forEach { puff ->
                assertTrue(
                    before.any { abs(it.x - puff.x) <= 2 && abs(it.y - puff.y) <= 2 },
                    "at ${step + 1}: a puff comes from nowhere",
                )
            }
        }
        listOf(PixelBuddyColors.Sky, NightSky).forEach { sky ->
            val dark = mine(sky)
            assertTrue(minutes.all { dark.smoke(dark.frame(it, BackdropMotion.Lively)).isEmpty() }, "$sky")
        }
    }

    @Test
    fun `in the mine the cart rolls into the tunnel, out and across and back, only while lively and smoothly`() {
        skies.forEach { sky ->
            val art = mine(sky)
            val parked = art.cart(art.frame(0, BackdropMotion.Still))!!
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                minutes.forEach { step ->
                    val cart = art.cart(art.frame(step, motion))
                    assertTrue(cart?.picture === parked.picture && cart.x == parked.x && cart.y == parked.y, "$motion")
                }
            }
            val carts = minutes.map { art.cart(art.frame(it, BackdropMotion.Lively)) }
            assertTrue(carts.filterNotNull().all { it.y == parked.y }, "$sky: on the rails")
            val xs = carts.filterNotNull().map { it.x }.toSet()
            assertTrue(xs.size > phone.width / 4 && xs.max() - xs.min() > phone.width / 2, "$sky: ${xs.size}")
            // It rolls up to the tunnel's back wall, darker in there, and right out of sight on the right.
            val deepest = carts.filterNotNull().minBy { it.x }
            assertTrue(deepest.x < parked.x - parked.picture.width, "$sky")
            val light = { look: Picture -> look.pixels.sumOf { Color(it).luminance().toDouble() } }
            assertTrue(light(deepest.picture) < light(parked.picture), "$sky")
            assertTrue(carts.any { it == null }, "$sky")
            assertTrue(xs.max() >= phone.width - 1, "$sky")
            // Never faster than 3 pixels a step, gathering and losing speed a pixel a step: no jumps or jolts.
            var speeds = 0
            carts.windowed(3).forEach { (a, b, c) ->
                if (a != null && b != null) {
                    assertTrue(abs(b.x - a.x) <= 3, "$sky: ${a.x} to ${b.x}")
                    if (c != null) assertTrue(abs((c.x - b.x) - (b.x - a.x)) <= 1, "$sky: ${a.x}, ${b.x}, ${c.x}")
                    if (abs(b.x - a.x) >= 2) speeds++
                }
                // Out of sight, it went off the right edge and comes back there.
                if (a != null && b == null) assertTrue(a.x >= phone.width - 3, "$sky: gone at ${a.x}")
                if (a == null && b != null) assertTrue(b.x >= phone.width - 3, "$sky: back at ${b.x}")
            }
            assertTrue(speeds > 0, "$sky")
            // It stands a good while by the gate and in the tunnel's mouth.
            assertTrue(carts.count { it?.x == parked.x } > minutes.count() / 5, "$sky")
            assertTrue(carts.count { it?.x == deepest.x } > 30, "$sky")
        }
    }

    @Test
    fun `the mine's rock is no wall, with no rows of ruled lines, and its crest is broken`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            skies.forEach { sky ->
                val rock = mine(sky, area).rock
                val tops = (0 until area.width).map { x -> (0 until area.height).first { rock[x, it] != 0 } }
                val bottom = (0 until area.height).last { y -> (0 until area.width).any { rock[it, y] != 0 } }
                // No ruled lines: no long run of pixels darker than those over and under them, as mortar or a
                // stratum's edge drawn straight would be; nor a row mostly of the rock's darkest colour.
                val darkest = rock.colors.minBy { Color(it).luminance() }
                for (y in tops.min() + 1 until bottom) {
                    var run = 0
                    var longest = 0
                    for (x in 0 until area.width) {
                        val here = rock[x, y]
                        val line =
                            here != 0 && rock[x, y - 1] != 0 && rock[x, y + 1] != 0 &&
                                Color(here).luminance() < Color(rock[x, y - 1]).luminance() &&
                                Color(here).luminance() < Color(rock[x, y + 1]).luminance()
                        run = if (line) run + 1 else 0
                        longest = maxOf(longest, run)
                    }
                    assertTrue(longest <= MAX_ROCK_LINE, "$area, $sky: a line $longest long at row $y")
                    val row = (0 until area.width).map { rock[it, y] }.filter { it != 0 }
                    assertTrue(row.count { it == darkest } <= row.size * MAX_DARK_SHARE, "$area, $sky: row $y")
                }
                // The crest goes up and down: bumps and notches, no long level stretch, no regular steps.
                val level =
                    tops
                        .zipWithNext()
                        .fold(0 to 0) { (run, most), (a, b) ->
                            if (a == b) (run + 1) to maxOf(most, run + 1) else 0 to most
                        }.second
                assertTrue(level < area.width / 10, "$area: level for $level columns")
                val turns =
                    tops.zipWithNext { a, b -> b - a }.filter { it != 0 }.zipWithNext().count { (a, b) ->
                        a * b <
                            0
                    }
                assertTrue(turns > area.width / 12, "$area: $turns")
                // Under the sky, about two thirds of the way down the screen, with a saddle lower than its top.
                val high = tops.sorted()[area.width / 10]
                assertTrue(high in (area.height * CREST_FROM).toInt()..(area.height * CREST_TO).toInt(), "$area: $high")
                assertTrue(tops.max() - high > (area.height - high) / 4, "$area: no saddle")
            }
        }
    }

    @Test
    fun `the mine's mountains are ranges of uneven jagged summits, no pyramids`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
                val art = mine(sky, area)
                art.layers.filter { it.drift > 0 }.forEachIndexed { i, layer ->
                    val picture = layer.picture
                    val width = area.width
                    // The skyline round the width, higher up as a larger number.
                    val skyline =
                        (0 until width).map { x ->
                            picture.height -
                                (0 until picture.height).first { picture[x, it] != 0 }
                        }
                    val at = { x: Int -> skyline[x.mod(width)] }
                    // Summits: the highest within a few columns either way, standing well over the land round them.
                    val summits =
                        (0 until width).filter { x ->
                            (1..SUMMIT_REACH).all { at(x - it) < at(x) && at(x + it) <= at(x) } &&
                                minOf(at(x - SUMMIT_REACH * 2), at(x + SUMMIT_REACH * 2)) < at(x) - 2
                        }
                    assertTrue(summits.size >= 2, "$area, $sky, range $i: ${summits.size} summits")
                    assertTrue(summits.map(at).toSet().size >= 2, "$area, $sky, range $i: all as high")
                    // Each flank its own: down to the left not as down to the right.
                    summits.forEach { x ->
                        val left = (1..FLANK).map { at(x) - at(x - it) }
                        val right = (1..FLANK).map { at(x) - at(x + it) }
                        assertTrue(left != right, "$area, $sky, range $i: a symmetric summit at $x")
                    }
                    val differ =
                        summits.sumOf { x -> (1..FLANK).sumOf { abs((at(x) - at(x - it)) - (at(x) - at(x + it))) } }
                    assertTrue(differ >= summits.size * FLANK / 2, "$area, $sky, range $i: $differ")
                    // And no straight flanks: their steepness changes on the way down.
                    summits.forEach { x ->
                        val drops = (1..FLANK).map { at(x + it - 1) - at(x + it) }
                        assertTrue(drops.toSet().size > 1, "$area, $sky, range $i: a ruled flank at $x")
                    }
                }
            }
        }
    }

    @Test
    fun `the mine's far mountains are hazier and lighter than the near ones, with snow only up on their tops`() {
        skies.forEach { sky ->
            val art = mine(sky)
            val light = { picture: Picture ->
                picture.pixels
                    .filter { it != 0 }
                    .map { Color(it).luminance() }
                    .average()
            }
            val far = light(art.layers[0].picture)
            val near = light(art.layers[1].picture)
            assertTrue(far > near, "$sky: $far, $near")
        }
        // Snow lies on the far tops and down their gullies, never as a cap over a whole range: on a moonlit night it
        // is the brightest of them.
        val picture = mine(NightSky).layers[0].picture
        val snow = picture.colors.maxBy { Color(it).luminance() }
        val snowy = (0 until picture.width).count { x -> (0 until picture.height).any { picture[x, it] == snow } }
        assertTrue(snowy in 1 until picture.width / 3, "snow over $snowy columns")
    }

    @Test
    fun `the mine's cart rolls into the tunnel behind the portal's post, never over it`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(48, 104)).forEach { area ->
            listOf(PixelBuddyColors.Sky, NightSky).forEach { sky ->
                val art = mine(sky, area)
                val still = art.compose(art.frame(0, BackdropMotion.Still))
                val parked = art.cart(art.frame(0, BackdropMotion.Still))!!
                val rows = parked.y until parked.y + parked.picture.height
                var behind = 0
                (0L until CART_STEPS).forEach { step ->
                    val frame = art.frame(step, BackdropMotion.Lively)
                    val cart = art.cart(frame) ?: return@forEach
                    if (cart.x + cart.picture.width <= art.jambColumns.first || cart.x > art.jambColumns.last) {
                        return@forEach
                    }
                    behind++
                    val shown = art.compose(frame)
                    art.jambColumns.forEach { x ->
                        rows.forEach { y -> assertEquals(still[x, y], shown[x, y], "$area, $sky at $step: $x, $y") }
                    }
                }
                assertTrue(behind > 0, "$area, $sky")
            }
        }
    }

    @Test
    fun `the mine lies back behind the list, muted and hazy, only its lights glowing`() {
        val saturation = { argb: Int ->
            val high = maxOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
            val low = minOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
            if (high == 0) 0f else (high - low).toFloat() / high
        }
        skies.forEach { sky ->
            val art = mine(sky)
            val scenery = art.layers.flatMap { layer -> layer.picture.pixels.filter { it != 0 } }
            val all = scenery.map(saturation).average()
            assertTrue(all < MINE_SATURATION, "$sky: $all")
            // The far range hazy, the sky only warming it a little: at dusk too it stays back.
            val far =
                art.layers[0]
                    .picture.pixels
                    .filter { it != 0 }
                    .map(saturation)
                    .average()
            assertTrue(far < FAR_SATURATION, "$sky: the far range $far")
            val rock = art.rock.pixels.filter { it != 0 }
            val muted = rock.map(saturation).average()
            assertTrue(muted < ROCK_SATURATION, "$sky: the rock $muted")
            // Soft: the rock's tones lie close together, and next to each other differ little: no busy pattern.
            val lights = rock.map { Color(it).luminance().toDouble() }
            val mean = lights.average()
            val spread = kotlin.math.sqrt(lights.map { (it - mean) * (it - mean) }.average())
            assertTrue(spread < ROCK_SPREAD, "$sky: $spread")
            val picture = art.rock
            val steps =
                (0 until picture.height).flatMap { y ->
                    (0 until picture.width - 1).mapNotNull { x ->
                        if (picture[x, y] == 0 || picture[x + 1, y] == 0) {
                            null
                        } else {
                            abs(Color(picture[x, y]).luminance() - Color(picture[x + 1, y]).luminance()).toDouble()
                        }
                    }
                }
            assertTrue(steps.average() < ROCK_BUSY, "$sky: ${steps.average()}")
            // Nothing in the scenery is brighter than the lanterns' glass, at dusk and at night.
            if (sky != DaySky && sky != MonoSky) {
                val lantern = Color(MINE_LAMP_ARGB).luminance()
                assertTrue(scenery.all { Color(it).luminance() <= lantern + EPSILON }, "$sky")
            }
        }
    }

    @Test
    fun `nothing in the mine's drifting peaks and ridge is dithered, so they come round without a seam`() {
        skies.forEach { sky ->
            val dithered = mine(sky, dithering = true)
            val smooth = mine(sky, dithering = false)
            assertEquals(2, dithered.layers.count { it.drift > 0 })
            dithered.layers.indices.filter { dithered.layers[it].drift > 0 }.forEach { layer ->
                assertContentEquals(dithered.layers[layer].picture.pixels, smooth.layers[layer].picture.pixels)
            }
        }
    }

    @Test
    fun `the mine's drifting peaks and ridge come round the width without a seam, and the rock stays put`() {
        val drifts = mine().layers.map { it.drift }
        assertEquals(0, drifts.last())
        drifts.dropLast(1).zipWithNext().forEach { (far, near) -> assertTrue(far > near && near > 0, "$drifts") }
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            listOf(NightSky, DaySky).forEach { sky ->
                val art = mine(sky, area)
                art.layers.filter { it.drift > 0 }.forEach { drifting ->
                    val layer = drifting.picture
                    val width = area.width
                    val shifted = { shift: Int ->
                        Picture(width, layer.height).also {
                            it.draw(layer, shift, 0)
                            if (shift != 0) it.draw(layer, shift - width, 0)
                        }
                    }
                    val start = shifted(0)
                    // Shifted by all but a column, the picture's right edge lies just left of its left edge.
                    val round = shifted(width - 1)
                    for (y in 0 until layer.height) {
                        assertEquals(start[width - 1, y], round[width - 2, y], "$area, row $y")
                        assertEquals(start[0, y], round[width - 1, y], "$area, row $y")
                    }
                    // Nothing is cut off at the seam.
                    val edges = { picture: Picture, x: Int ->
                        (0 until picture.height).count { (picture[x, it] == 0) != (picture[x + 1, it] == 0) }
                    }
                    val elsewhere = (0 until width - 1).maxOf { edges(start, it) }
                    val seam = edges(round, width - 2)
                    assertTrue(seam <= elsewhere * SEAM_SLACK, "$area: $seam > $elsewhere")
                    // The skyline runs on over the seam as it does anywhere else.
                    val top = { x: Int -> (0 until layer.height).firstOrNull { start[x, it] != 0 } ?: layer.height }
                    val steepest = (0 until width - 1).maxOf { abs(top(it) - top(it + 1)) }
                    assertTrue(abs(top(0) - top(width - 1)) <= steepest, "$area: ${top(0)} and ${top(width - 1)}")
                    // And the colours across the seam are ones found side by side elsewhere.
                    val pairs =
                        (0 until width - 1).flatMap { x ->
                            (0 until layer.height).map {
                                start[x, it] to
                                    start[x + 1, it]
                            }
                        }
                    val across = (0 until layer.height).map { start[width - 1, it] to start[0, it] }
                    assertTrue(pairs.toSet().containsAll(across), "$area: a colour breaks at the seam")
                }
            }
        }
    }

    @Test
    fun `nothing moves in the mine's quiet bottom`() {
        listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
            val art = mine(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            minutes.forEach { step ->
                listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                    val shown = art.compose(art.frame(step, motion))
                    for (y in quiet until phone.height) {
                        for (x in 0 until phone.width) {
                            assertEquals(still[x, y], shown[x, y], "$sky, $motion at $step: $x, $y")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `the mine fits any size, all of it in the lower half, still and lively`() {
        val widths = listOf(16, 30, 48, 60, 75, 89, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 65, 70, 75, 80, 85, 90, 97, 104, 137, 180, 200, 297, 300)
        val firstRows = java.util.IdentityHashMap<Picture, Int>()
        val firstRow = { picture: Picture ->
            firstRows.getOrPut(picture) {
                picture.pixels.indexOfFirst { it != 0 }.let { if (it < 0) picture.height else it / picture.width }
            }
        }
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(NightSky, DaySky).forEach { sky ->
                    val art = mine(sky, area)
                    val still = art.compose(art.frame(0, BackdropMotion.Still))
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: the ground all across, and the rock over most of it.
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    val rock = height - height * QUIET_PERCENT / 100 - 4
                    assertTrue((0 until width).count { x -> still[x, rock] != 0 } > width * 3 / 4, "$area")
                    // Lit at night by a lantern at least, whatever the size.
                    if (sky == NightSky) assertTrue(MINE_LAMP_ARGB in still.colors, "$area")
                    for (step in 0L until SIZE_STEPS) {
                        val frame = art.frame(step, BackdropMotion.Lively)
                        frame.pictures.forEach {
                            val row = it.y + firstRow(it.picture)
                            assertTrue(row > height / 2, "$area at $step: a picture reaches row $row")
                        }
                        if (step % MINE_COMPOSE_EVERY == 0L) art.compose(frame)
                    }
                }
            }
        }
    }

    @Test
    fun `the mine's lanterns are lit in the settings' swatches too, and at dusk`() {
        listOf(BackdropArea(16, 35), BackdropArea(48, 104), BackdropArea(400, 300), phone).forEach { area ->
            listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
                val art = mine(sky, area)
                val still = art.compose(art.frame(0, BackdropMotion.Still))
                assertTrue(MINE_LAMP_ARGB in still.colors, "$area, $sky")
            }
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
                            BackdropWorld.Mine -> MINE_LAMP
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

        /** The haunted mansion's layers: the far hills, the hill with the mansion and the front; its bats. */
        const val HAUNTED_FAR = 0
        const val HAUNTED_FRONT = 2
        const val BATS = 3
        const val STEPS_A_SECOND = 8

        /** The tentacle cartoon's layers the tentacle comes up behind: the houses, and the square with the manhole. */
        const val TENTACLE_TOWN = 1
        const val TENTACLE_FRONT = 2

        /** Long enough for the tentacle to peek a good many times, calm and lively. */
        const val PEEK_STEPS = 20_000L

        /** How many rows the tentacle's top may move in a step while calm. */
        const val CALM_RISE = 8
        const val FOOT_EVERY = 3L
        const val SKY_EVERY = 7L
        const val SMOKE_SLACK = 0.5

        /** The tentacle's outline and the houses' are brighter than this: not near black, as the old ink was. */
        const val OUTLINE_LUMINANCE = 0.014f
        const val OUTLINE_COLOURS = 4

        /** The houses' mean saturation stays under this, and their colour under this share of the tentacle's. */
        const val HOUSE_SATURATION = 0.58
        const val HOUSE_CHROMA = 0.7

        /** The tentacle is out less than this share of the time, calm and lively. */
        const val CALM_OUT = 0.2
        const val LIVELY_OUT = 0.4

        /** At most this many tentacle pictures for the calm peeks, and for them all. */
        const val MIN_CALM_POSES = 60
        const val MAX_CALM_POSES = 250
        const val MAX_POSES = 500

        /** The mine's lanterns' light; how far its sparks rise at least; every how many steps a size is drawn. */
        const val MINE_LAMP = 0xFFFFCC66
        val MINE_LAMP_ARGB = SkySprites.textSafe(Color(MINE_LAMP)).toArgb()
        const val MIN_SPARK_RISE = 12

        /** The longest ruled line the mine's rock may have; how much of a row its darkest colour may fill. */
        const val MAX_ROCK_LINE = 12
        const val MAX_DARK_SHARE = 0.3f

        /** Where down the screen the mine's crest stands; how far a summit's flanks are compared. */
        const val CREST_FROM = 0.58f
        const val CREST_TO = 0.68f
        const val SUMMIT_REACH = 3
        const val FLANK = 6
        const val CART_STEPS = 1_800L

        /** How colourful the mine's scenery and its rock may be on average, and how far apart the rock's tones lie. */
        const val MINE_SATURATION = 0.5
        const val ROCK_SATURATION = 0.34
        const val FAR_SATURATION = 0.42
        const val ROCK_SPREAD = 0.035
        const val ROCK_BUSY = 0.006
        const val MINE_COMPOSE_EVERY = 97L

        /** The bottom part of the screen kept quiet, for the app list. */
        const val QUIET_PERCENT = 12

        /** The forest's drifting rows: the firs and the big trees; every how many steps the rays are looked at. */
        const val FOREST_FIRS = 1
        const val FOREST_TREES = 2
        const val SHAFT_EVERY = 61L

        /** At most this share of the forest's edges catch the moon at night. */
        const val MAX_RIM_SHARE = 0.12f

        /** How colourful the forest's scenery may be on average, and how far apart its tones may lie. */
        const val FOREST_SATURATION = 0.4
        const val FOREST_SPREAD = 0.045

        /** The far wood's skyline stands at this many rows at least, and rises and falls by as many. */
        const val MIN_SKYLINE_ROWS = 8

        /** How many times as many edges a drifting layer may have at its seam as between any two columns elsewhere. */
        const val SEAM_SLACK = 1.25f
        val NightSky = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))
        val DaySky = listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF))
        val MonoSky = listOf(Color(0xFF101014), Color(0xFF26262E), Color(0xFF44444F), Color(0xFF6A6A78))
    }
}

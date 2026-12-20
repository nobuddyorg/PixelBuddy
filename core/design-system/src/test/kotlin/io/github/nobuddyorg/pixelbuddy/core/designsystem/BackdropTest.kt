package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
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

    /** The steps of a quarter of an hour, long enough for a rare surprise to come a few times. */
    private val surprises = 0L until 7_200L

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

    /** The lightness (CIE L*, 0 to 100) of [argb], as the eye sees it: how far apart two colours look in light. */
    private fun lightness(argb: Int): Float {
        val y = Color(argb).luminance()
        return if (y > LSTAR_KNEE) 116f * Math.cbrt(y.toDouble()).toFloat() - 16f else LSTAR_SLOPE * y
    }

    /**
     * How busy [art] is at [step] behind home's app names: in the rows the names reach down to when there are
     * many, the share of the pixels left of the names' end and of those right of it that are an edge, a pixel whose
     * lightness differs from its right or lower neighbour's by more than [EDGE_STEP]. The world is drawn over its
     * [sky]'s smooth gradient, so the sky's own bands are no edge but a hill's outline against it is.
     */
    private fun busy(
        art: WorldArt,
        sky: List<Color>,
        step: Long,
        motion: BackdropMotion,
    ): Pair<Float, Float> {
        val world = art.compose(art.frame(step, motion))
        val stops = sky.map { it.toArgb() }.toIntArray()
        val w = world.width
        val shade =
            FloatArray(world.pixels.size) { i ->
                val own = world.pixels[i]
                lightness(if (own != 0) own else Dither.interpolate(stops, (i / w).toFloat() / (world.height - 1)))
            }
        val split = (w * NAMES_END).toInt()
        var left = 0
        var right = 0
        val rows = (world.height * NAMES_FROM).toInt() until (world.height * NAMES_TO).toInt()
        val columns = (w * EDGE_MARGIN).toInt() until w - (w * EDGE_MARGIN).toInt()
        rows.forEach { y ->
            columns.forEach { x ->
                val here = shade[y * w + x]
                val edge =
                    abs(here - shade[y * w + x + 1]) > EDGE_STEP || abs(here - shade[(y + 1) * w + x]) > EDGE_STEP
                if (edge && x < split) left++
                if (edge && x >= split) right++
            }
        }
        val leftCount = rows.count() * (split - columns.first)
        val rightCount = rows.count() * (columns.last + 1 - split)
        return left.toFloat() / leftCount to right.toFloat() / rightCount
    }

    @Test
    fun `each world keeps its left, behind home's icons and app names, no busier than its right`() {
        // Home's icons and names take the left of the screen: the world's landmarks stand on the right, the left
        // shows only quiet land, sea or sky. Over a few minutes of each world, still at dusk, calm by day and lively at
        // night, the left must have no more edges than the right, give or take a little for worlds busy all across.
        worlds.forEach { world ->
            var left = 0f
            var right = 0f
            listOf(
                PixelBuddyColors.Sky to BackdropMotion.Still,
                DaySky to BackdropMotion.Calm,
                NightSky to BackdropMotion.Lively,
            ).forEach { (sky, motion) ->
                val art = art(world, sky, dithering = false)
                CALM_STEPS.forEach { step ->
                    val (l, r) = busy(art, sky, step, motion)
                    left += l
                    right += r
                }
            }
            val frames = CALM_STEPS.count() * 3
            assertTrue(
                left / frames <= right / frames * CALM_RATIO + CALM_SLACK,
                "$world: ${left / frames} of its left an edge, ${right / frames} of its right",
            )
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
    fun `lively, no world's land drifts, only the clouds and space's far stars do, and they come round again`() {
        val sky =
            mapOf(
                BackdropWorld.PirateIsland to listOf(PIRATE_CLOUDS),
                BackdropWorld.TentacleCartoon to listOf(TENTACLE_CLOUDS),
                BackdropWorld.Space to listOf(SPACE_STARS),
                BackdropWorld.MushroomLand to listOf(MUSHROOM_CLOUDS),
            )
        worlds.forEach { world ->
            val art = art(world)
            val drifting = sky[world].orEmpty()
            assertEquals(drifting, art.layers.indices.filter { art.layers[it].drift > 0 }, "$world")
            art.layers.indices.forEach { layer ->
                val shifts = minutes.map { art.frame(it, BackdropMotion.Lively).shifts[layer] }
                if (layer in drifting) {
                    assertTrue(shifts.toSet().size > 10, "$world, layer $layer")
                    assertTrue(shifts.all { it in 0 until phone.width }, "$world, layer $layer")
                } else {
                    assertTrue(shifts.all { it == 0 }, "$world, layer $layer stands still")
                }
            }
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
        val art = art(BackdropWorld.NoirCity, DaySky) as NoirCity
        val still = art.frame(0, BackdropMotion.Still).pictures.filter { it.after == NOIR_STREET }
        minutes.forEach { step ->
            val calm = art.frame(step, BackdropMotion.Calm).pictures.filter { it.after == NOIR_STREET }
            assertTrue(still.indices.all { calm[it].picture === still[it].picture }, "at $step")
            val lively = art.frame(step, BackdropMotion.Lively).pictures
            // The flying car, its rare surprise (#332), glides there by day too.
            val far = lively.filter { it.picture !in art.flyingCarLooks }
            assertTrue(far.none { it.after == BackdropLayer.BEFORE_ALL || it.after == NOIR_FAR }, "at $step")
        }
    }

    @Test
    fun `in the noir city a car drives by and lightning flashes only while lively`() {
        val art = art(BackdropWorld.NoirCity, NightSky) as NoirCity
        val lamps = art.frame(0, BackdropMotion.Still).pictures.count { it.after == NOIR_STREET }
        // The car drives along the street: the picture there besides the lamps.
        val car = { motion: BackdropMotion ->
            minutes.mapNotNull { step ->
                art
                    .frame(step, motion)
                    .pictures
                    .filter { it.after == NOIR_STREET && it.picture !in art.skeletonLooks }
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
                    (it.after == BackdropLayer.BEFORE_ALL || it.after == NOIR_FAR) && it.picture !in art.flyingCarLooks
                }
            }
        }
        assertTrue(flashes(BackdropMotion.Lively) in 1 until minutes.count() / 50, "${flashes(BackdropMotion.Lively)}")
        assertEquals(0, flashes(BackdropMotion.Calm))
    }

    @Test
    fun `nothing on our own roof in the noir city stands in the street`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            val art = art(BackdropWorld.NoirCity, NightSky, area)
            val front = art.layers[NOIR_FRONT]
            val parapet = area.height - maxOf(3, Math.round(area.height * QUIET_PERCENT / 100f))
            // Left of the office, whose wall stands at the right, the front layer is our parapet and nothing over it.
            val office = (area.width - 1 downTo 0).first { x -> front.picture[x, parapet - 1 - front.y] == 0 }
            // The office's cornice reaches a pixel past its wall.
            for (x in 0 until office) {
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

    /** The haunted mansion's crows in [frame]. */
    private fun HauntedMansion.crows(frame: BackdropFrame) = frame.pictures.filter { it.picture in crowLooks }

    /** The haunted mansion's other windows lit in [frame], with or without a figure passing. */
    private fun HauntedMansion.lights(frame: BackdropFrame) =
        frame.pictures.filter { it.picture in windowLights || it.picture in figureLooks }

    /** Where the haunted mansion's other windows are lit in each of [steps] with [motion]. */
    private fun HauntedMansion.litSpots(
        steps: LongProgression,
        motion: BackdropMotion,
    ) = steps.map { s -> lights(frame(s, motion)).map { it.x to it.y }.toSet() }

    /** Whether [placed] is the haunted mansion's meteor or its flash, its rare surprise (#332). */
    private fun HauntedMansion.meteor(placed: PlacedPicture) =
        placed.picture === meteorLook || placed.picture in meteorFlashLooks

    /** Whether lightning lights the haunted mansion in [frame]: a flash over its far hills, as wide as the screen. */
    private fun flashing(frame: BackdropFrame) =
        frame.pictures.any { it.after == HAUNTED_FAR && it.picture.width >= phone.width }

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
                // Nothing else comes, but the crows while lively and, rarely, the meteor, its surprise (#332).
                val others = frame.pictures.count { it.picture !in art.crowLooks && !art.meteor(it) }
                assertEquals(still.size, others, "$motion at $step")
            }
        }
    }

    @Test
    fun `by day now and then a few crows fly across the haunted mansion's far hills, only while lively`() {
        val art = haunted(DaySky)
        listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
            assertTrue(minutes.all { art.crows(art.frame(it, motion)).isEmpty() }, "$motion")
        }
        val seen = minutes.map { art.crows(art.frame(it, BackdropMotion.Lively)) }
        // Now and then: in sight a good while, out of it some of the time.
        val shown = seen.count { it.isNotEmpty() }
        assertTrue(shown in phone.width until minutes.count() * 9 / 10, "$shown")
        assertTrue(seen.any { it.size == CROWS })
        assertTrue(
            seen
                .flatten()
                .map { it.x }
                .toSet()
                .size > phone.width / 2,
        )
        seen.flatten().forEach {
            // Far off: over the far hills, behind the hill and the mansion, in the lower half; small and dark.
            assertEquals(HAUNTED_FAR, it.after)
            assertTrue(it.y > phone.height / 2, "at ${it.y}")
            assertTrue(it.picture.width <= MAX_CROW_WIDE && it.picture.colors.size == 1)
        }
        // They flap through three looks and come in and go out at the sides, never pop up in the sky.
        assertEquals(
            3,
            seen
                .flatten()
                .map { it.picture }
                .toSet()
                .size,
        )
        seen.zipWithNext().forEach { (a, b) ->
            if (a.isEmpty() && b.isNotEmpty()) {
                assertTrue(b.all { it.x + it.picture.width <= 0 || it.x >= phone.width }, "${b.map { it.x }}")
            }
        }
        // At dusk and at night no crows: the bats are out then.
        listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val dark = haunted(sky)
            assertTrue(minutes.all { dark.crows(dark.frame(it, BackdropMotion.Lively)).isEmpty() }, "$sky")
        }
    }

    @Test
    fun `at dusk and at night the haunted mansion's other windows light up and go dark now and then while calm`() {
        listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val art = haunted(sky)
            assertTrue(art.otherWindows.size >= 4, "$sky: ${art.otherWindows.size}")
            val lit = art.litSpots(minutes, BackdropMotion.Calm)
            // In the windows' own places, in more than a few of them over the minutes.
            assertTrue(lit.flatten().all { it in art.otherWindows }, "$sky")
            assertTrue(lit.flatten().toSet().size >= 3, "$sky: ${lit.flatten().toSet()}")
            // Lit a good part of the time, and changing slowly: a light stays a while.
            assertTrue(lit.count { it.isNotEmpty() } > minutes.count() / 4, "$sky")
            val changes = lit.zipWithNext().count { (a, b) -> a != b }
            assertTrue(changes in 4 until minutes.count() / 50, "$sky: $changes")
            // Their candles flicker softly: two looks, never a figure while calm.
            val looks = minutes.flatMap { s -> art.lights(art.frame(s, BackdropMotion.Calm)).map { it.picture } }
            assertTrue(looks.toSet().size > lit.flatten().toSet().size, "$sky")
            assertTrue(looks.none { it in art.figureLooks }, "$sky")
        }
        // By day none of them is lit.
        val day = haunted(DaySky)
        BackdropMotion.entries.forEach { motion ->
            assertTrue(minutes.all { day.lights(day.frame(it, motion)).isEmpty() }, "$motion")
        }
    }

    @Test
    fun `at most two of the haunted mansion's other windows are lit at once, each its own, and none while still`() {
        listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val art = haunted(sky)
            listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                minutes.forEach { step ->
                    val lit = art.lights(art.frame(step, motion))
                    assertTrue(lit.size <= MAX_LIT_WINDOWS, "$sky, $motion at $step: ${lit.size}")
                    assertEquals(lit.size, lit.map { it.x to it.y }.toSet().size, "$sky, $motion at $step")
                }
            }
            // Still: one picture, only the candle's window lit.
            assertTrue(
                listOf(0L, 77L, 1_000L, 54_321L).all { art.lights(art.frame(it, BackdropMotion.Still)).isEmpty() },
            )
        }
    }

    @Test
    fun `lively, the haunted mansion's windows change more often, and now and then a figure passes across a lit one`() {
        val art = haunted(NightSky)
        val changes = { motion: BackdropMotion ->
            art.litSpots(minutes, motion).zipWithNext().count { (a, b) -> a != b }
        }
        assertTrue(changes(BackdropMotion.Lively) > changes(BackdropMotion.Calm) * 3 / 2)
        val figures =
            minutes.map { s -> art.frame(s, BackdropMotion.Lively).pictures.filter { it.picture in art.figureLooks } }
        val passing = figures.flatten()
        assertTrue(passing.isNotEmpty())
        // In a lit window, walking across it: from one look to the next, a column at a time.
        assertTrue(passing.all { it.x to it.y in art.otherWindows })
        assertTrue(
            passing.map { it.picture }.toSet().size >= MIN_FIGURE_LOOKS,
            "${passing.map { it.picture }.toSet().size}",
        )
        val dark = passing.flatMap { it.picture.colors }.minBy { Color(it).luminance() }
        assertTrue(Color(dark).luminance() < Color(art.windowLights[0].colors.first()).luminance() / 2)
        // Not every time a window is lit.
        assertTrue(
            figures.count { it.isNotEmpty() } <
                art.litSpots(minutes, BackdropMotion.Lively).count { it.isNotEmpty() } / 2,
        )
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
                    it.after == HAUNTED_FAR && it.picture.width < phone.width && !strikes.meteor(it)
                }
            }
        }
        assertTrue(bolt(NightSky))
        assertFalse(bolt(PixelBuddyColors.Sky))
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
    fun `in the forest the moon's halo breathes slowly while calm, at dusk only`() {
        val art = forest(PixelBuddyColors.Sky)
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
        listOf(NightSky, DaySky, MonoSky).forEach { sky ->
            val unlit = forest(sky)
            assertTrue(unlit.moonLooks.isEmpty(), "$sky")
            assertTrue(BackdropMotion.entries.all { unlit.moon(unlit.frame(0, it)) == null })
        }
    }

    @Test
    fun `in the forest leaves tumble down only while lively, and the trees stand still`() {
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
        }
        // No row of trees drifts, lively or not.
        assertTrue(art.layers.all { it.drift == 0 })
        BackdropMotion.entries.forEach { motion ->
            assertTrue(minutes.all { step -> art.frame(step, motion).shifts.all { it == 0 } }, "$motion")
        }
    }

    @Test
    fun `the forest's sun rays stay whole, the motes in them`() {
        val art = forest(DaySky)
        val sunlight = art.sunlight
        assertTrue(sunlight.isNotEmpty())
        // The sun's light is on no row of trees itself: the rays are their own and stay put.
        art.layers.forEach { layer -> assertTrue(layer.picture.colors.none { it in sunlight }) }
        val lit = { frame: BackdropFrame ->
            val shown = art.compose(frame)
            (0 until phone.height).sumOf { y -> (0 until phone.width).count { x -> shown[x, y] in sunlight } }
        }
        val still = lit(art.frame(0, BackdropMotion.Still))
        assertTrue(still > 0)
        // Lively, with leaves falling, every sunlit pixel in sight lies in its ray: none breaks into pieces.
        minutes.step(SHAFT_EVERY).forEach { step ->
            val frame = art.frame(step, BackdropMotion.Lively)
            val shown = art.compose(frame)
            for (y in 0 until phone.height) {
                for (x in 0 until phone.width) {
                    if (shown[x, y] in sunlight) assertTrue(art.inShaft(x, y), "at $step: $x, $y")
                }
            }
            // As much light as at rest, give or take what the leaves and the motes cover.
            assertTrue(lit(frame) > still * 3 / 4, "at $step: ${lit(frame)} of $still")
            // The motes float in the rays.
            art.motes(frame).forEach { mote -> assertTrue(art.inShaft(mote.x, mote.y), "at $step") }
        }
        listOf(PixelBuddyColors.Sky, NightSky).forEach { assertTrue(forest(it).sunlight.isEmpty(), "$it") }
    }

    @Test
    fun `never two moons, the forest's own moon rises only at dusk, when the moving sky draws none`() {
        // The moving sky draws the real moon at the top of the screen at night only, never at dawn, by day or at dusk.
        SkyTime.entries.forEach { time ->
            val shows = SkyElement.Moon in SkyMotion.elements(SkyScene(time = time))
            assertEquals(time == SkyTime.Night, shows, "$time")
        }
        // A night's skies, a dark one and an almost black one, are dark to the worlds: no world draws a moon of its
        // own under them, as the forest's dusk moon stays away.
        val blackNight = listOf(Color(0xFF000000), Color(0xFF03040C), Color(0xFF070A1C), Color(0xFF0D1230))
        listOf(NightSky, blackNight).forEach { sky ->
            assertTrue(BackdropTones(sky, true).dark)
            val art = forest(sky)
            assertTrue(art.moonLooks.isEmpty())
            BackdropMotion.entries.forEach { motion ->
                assertTrue(minutes.step(97).all { art.moon(art.frame(it, motion)) == null }, "$motion")
            }
        }
        // At dusk the sky has none, and the forest's own stands behind its trees, its halo round it.
        assertFalse(BackdropTones(PixelBuddyColors.Sky, true).dark)
        val dusk = forest(PixelBuddyColors.Sky)
        BackdropMotion.entries.forEach { motion -> assertTrue(dusk.moon(dusk.frame(0, motion)) != null, "$motion") }
    }

    @Test
    fun `no crown ever crosses the forest's moon`() {
        listOf(
            phone,
            BackdropArea(400, 300),
            BackdropArea(297, 137),
            BackdropArea(137, 97),
            BackdropArea(90, 200),
            BackdropArea(75, 80),
            BackdropArea(48, 104),
        ).forEach { area ->
            val art = forest(PixelBuddyColors.Sky, area)
            val moon = art.moon(art.frame(0, BackdropMotion.Calm))!!
            val middle = moon.y + moon.picture.height / 2
            art.layers.forEachIndexed { index, layer ->
                assertEquals(0, layer.drift, "$area")
                val picture = layer.picture
                if (index <= FOREST_FIRS) {
                    // The moon's foot sinks behind the far wood and the firs, which reach nowhere over its middle.
                    val highest = layer.y + picture.pixels.indexOfFirst { it != 0 } / picture.width
                    assertTrue(highest > middle, "$area: a row of trees reaches row $highest, over $middle")
                } else {
                    // The big trees and the front leave the moon clear.
                    for (y in 0 until moon.picture.height) {
                        for (x in 0 until moon.picture.width) {
                            if (moon.picture[x, y] == 0) continue
                            val covered = picture[moon.x + x, moon.y + y - layer.y] != 0
                            assertFalse(covered, "$area: a row covers the moon at ${moon.x + x}, ${moon.y + y}")
                        }
                    }
                }
            }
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

    /** The forest's sword in [frame]: in its stone or in the adventurer's hands. */
    private fun Forest.sword(frame: BackdropFrame) =
        frame.pictures.single { it.picture === sword || it.picture === swordRaised }

    /** The forest's adventurer in [frame], if he is there. */
    private fun Forest.adventurer(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in adventurerLooks }

    @Test
    fun `a sword stands in a mossy stone in the middle of the forest's floor, in the still picture too`() {
        listOf(NightSky, DaySky, PixelBuddyColors.Sky).forEach { sky ->
            val art = forest(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            BackdropMotion.entries.forEach { motion ->
                val placed = art.sword(art.frame(0, motion))
                assertTrue(placed.picture === art.sword, "$motion")
                // Roughly in the middle, on the floor, over the quiet bottom.
                val middle = placed.x + placed.picture.width / 2
                assertTrue(abs(middle - phone.width / 2) <= phone.width / 10, "at $middle")
                assertTrue(placed.y > phone.height / 2 && placed.y + placed.picture.height <= quiet, "at ${placed.y}")
            }
            // In the still picture: its steel and its leather grip show over the stone.
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            val shows = art.sword.colors.filter { it in still.colors }
            assertTrue(shows.size >= SWORD_COLORS, "${shows.size}")
            // Plain steel and brown leather by day: no blue or purple in its hilt.
            if (sky == DaySky) {
                art.sword.colors.forEach {
                    val c = Color(it)
                    assertTrue(c.blue <= maxOf(c.red, c.green) + COLOR_SLACK, Integer.toHexString(it))
                }
            }
        }
        // On the settings' small previews too, only not on the smallest.
        listOf(BackdropArea(60, 80), BackdropArea(89, 104), BackdropArea(400, 300)).forEach { area ->
            val art = forest(DaySky, area)
            assertTrue(art.frame(0, BackdropMotion.Still).pictures.any { it.picture === art.sword }, "$area")
        }
    }

    @Test
    fun `very rarely, only while lively, an adventurer pulls the forest's sword out, holds it high and puts it back`() {
        val art = forest(NightSky)
        listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
            assertTrue(RARE_STEPS.none { art.adventurer(art.frame(it, motion)) != null }, "$motion")
        }
        val frames = RARE_STEPS.map { art.frame(it, BackdropMotion.Lively) }
        val seen = frames.map { art.adventurer(it) }
        val visits = seen.zipWithNext().count { (a, b) -> a == null && b != null }
        assertTrue(visits in RARE_VISITS, "$visits visits")
        assertTrue(seen.count { it != null } < seen.size / RARE_SHARE, "${seen.count { it != null }} steps")
        val rest = art.sword(art.frame(0, BackdropMotion.Still))
        val quiet = phone.height - phone.height * QUIET_PERCENT / 100
        frames.forEachIndexed { i, frame ->
            val sword = art.sword(frame)
            val adventurer = seen[i]
            if (adventurer == null) {
                // The sword is back in its stone whenever he is not there.
                assertTrue(sword.picture === art.sword && sword.x == rest.x && sword.y == rest.y, "at $i")
            } else {
                // On the floor, over the quiet bottom, below the middle of the screen.
                assertEquals(quiet, maxOf(quiet, adventurer.y + adventurer.picture.height))
                assertTrue(adventurer.y > phone.height / 2 && sword.y > phone.height / 2, "at $i")
            }
        }
        // Each visit: out of the stone, held up point first with a glint, and back in.
        val held = frames.filter { frame -> frame.pictures.any { it.picture === art.swordRaised } }
        assertTrue(held.isNotEmpty())
        assertTrue(held.any { frame -> frame.pictures.any { it.picture in art.glints } })
        assertTrue(art.glints.all { glint -> held.any { frame -> frame.pictures.any { it.picture === glint } } })
        // Held up, it stands in a beam of light from above: only then, behind him and the sword, in the lower half,
        // falling on the blade; thin as it comes and goes, full in between.
        frames.forEachIndexed { i, frame ->
            val beam = frame.pictures.indexOfFirst { it.picture in art.beamLooks }
            val raised = frame.pictures.indexOfFirst { it.picture === art.swordRaised }
            assertEquals(raised >= 0, beam >= 0, "at $i")
            if (beam >= 0) {
                val him = frame.pictures.indexOfFirst { it.picture in art.adventurerLooks }
                assertTrue(beam < him && beam < raised, "at $i")
                val b = frame.pictures[beam]
                val s = frame.pictures[raised]
                assertTrue(b.y > phone.height / 2 && b.y < s.y, "at $i: ${b.y}")
                val onBlade =
                    (s.y until s.y + s.picture.height).any { y ->
                        (s.x until s.x + s.picture.width).any { x -> b.picture[x - b.x, y - b.y] != 0 }
                    }
                assertTrue(onBlade, "at $i")
            }
        }
        assertTrue(art.beamLooks.all { look -> held.any { frame -> frame.pictures.any { it.picture === look } } })
        assertTrue(frames.any { art.sword(it).picture === art.sword && art.sword(it).y < rest.y })
        // He comes from behind the trunk on the left and goes back behind it: hidden when he comes and goes.
        seen.zipWithNext().forEachIndexed { i, (a, b) ->
            val him =
                if (a == null) {
                    b
                } else if (b == null) {
                    a
                } else {
                    null
                }
            if (him != null) {
                val frame = if (a == null) frames[i + 1] else frames[i]
                val without = BackdropFrame(frame.shifts, frame.pictures.filter { it !== him })
                assertContentEquals(art.compose(without).pixels, art.compose(frame).pixels, "at $i")
            }
        }
        // Never on the small previews.
        val small = forest(NightSky, BackdropArea(75, 90))
        assertTrue(RARE_STEPS.none { small.adventurer(small.frame(it, BackdropMotion.Lively)) != null })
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

    /** How many rows of the tentacle [placed] stand out over the knoll at its foot. */
    private fun TentacleCartoon.out(placed: PlacedPicture) = max(0, ground(foot(placed).first) - placed.y)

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

    /** The topmost drawn row of [layer] at column [x], on the screen; the screen's height where it has none. */
    private fun topOf(
        layer: BackdropLayer,
        x: Int,
    ) = (0 until layer.picture.height).firstOrNull { layer.picture[x, it] != 0 }?.let { it + layer.y } ?: phone.height

    private fun red(argb: Int) = argb shr 16 and 0xFF

    private fun green(argb: Int) = argb shr 8 and 0xFF

    private fun blue(argb: Int) = argb and 0xFF

    @Test
    fun `the tentacle peeks out of the knoll between the houses in turn, never from the same spot twice running`() {
        val art = tentacle()
        val peeks = art.peeks(0L until PEEK_STEPS, BackdropMotion.Calm)
        assertTrue(peeks.size > 10, "${peeks.size} peeks")
        // Each peek stays at its spot: its foot doesn't slide, and it comes up behind the houses and the knoll.
        val spots =
            peeks.map { peek ->
                val feet = peek.map { foot(it).first }
                assertTrue(feet.all { abs(it - feet[0]) <= 1 }, "$feet")
                assertTrue(peek.all { it.after == TENTACLE_HILLS })
                feet[0]
            }
        // Spots a few pixels apart are one: the foot's middle moves a pixel with the pose.
        val distinct = mutableListOf<Int>()
        val which =
            spots.map { spot ->
                distinct.indexOfFirst { abs(it - spot) <= 2 }.takeIf { it >= 0 }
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
        assertTrue(which.windowed(distinct.size).toSet().size > 2, "$which")
        // All along the row of houses, not bunched up.
        assertTrue(distinct.max() - distinct.min() > phone.width / 3, "$distinct")
    }

    @Test
    fun `the tentacle shoots up out of the knoll and ducks back, never popping in or out`() {
        listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
            val art = tentacle()
            val peeks = art.peeks(0L until PEEK_STEPS, motion)
            val tallest = peeks.flatten().maxOf { art.out(it) }
            peeks.forEach { peek ->
                // It comes up from a stub and goes back down to one.
                assertTrue(art.out(peek.first()) < tallest / 3, "$motion: ${art.out(peek.first())} of $tallest")
                assertTrue(art.out(peek.last()) < tallest / 4, "$motion: ${art.out(peek.last())} of $tallest")
                // While calm, smoothly: its top moves a part of its height a step at most.
                if (motion == BackdropMotion.Calm) {
                    peek.zipWithNext().forEach { (a, b) ->
                        assertTrue(abs(a.y - b.y) <= tallest / 3, "$motion: ${a.y} to ${b.y}")
                    }
                }
                // And it holds still for a moment at most: it is always on the move, if only bobbing.
                var held = 0
                var longest = 0
                peek.zipWithNext().forEach { (a, b) ->
                    held = if (a.picture === b.picture && a.y == b.y) held + 1 else 0
                    longest = max(longest, held)
                }
                assertTrue(longest < MAX_HOLD, "$motion: held $longest steps")
            }
        }
    }

    @Test
    fun `the tentacle stretches as it shoots up and squashes as it lands, lively more than calm`() {
        val art = tentacle()
        val calm = art.peeks(0L until PEEK_STEPS, BackdropMotion.Calm)
        val lively = art.peeks(0L until PEEK_STEPS, BackdropMotion.Lively)
        // Thin while it shoots up, fat as it lands: its foot narrower early on than just after it is up.
        (calm + lively).forEach { peek ->
            assertTrue(footWidth(peek[2]) < peek.maxOf { footWidth(it) }, "${peek.map { footWidth(it) }}")
        }
        val calmFlat = calm.flatten()
        val livelyFlat = lively.flatten()
        assertTrue(livelyFlat.maxOf { it.picture.height } > calmFlat.maxOf { it.picture.height })
        assertTrue(livelyFlat.maxOf { footWidth(it) } > calmFlat.maxOf { footWidth(it) })
        assertTrue(livelyFlat.minOf { footWidth(it) } < calmFlat.minOf { footWidth(it) })
        // It's out more of the time, too, and in more poses.
        assertTrue(livelyFlat.size > calmFlat.size, "${livelyFlat.size}, calm ${calmFlat.size}")
        assertTrue(livelyFlat.map { it.picture }.toSet().size > calmFlat.map { it.picture }.toSet().size)
    }

    @Test
    fun `the tentacle peeks only now and then, and most of the time the village is quiet`() {
        val art = tentacle()
        val shares =
            listOf(BackdropMotion.Calm, BackdropMotion.Lively).map { motion ->
                (0L until PEEK_STEPS).count { art.tentacle(art.frame(it, motion)) != null }.toDouble() / PEEK_STEPS
            }
        assertTrue(shares[0] in CALM_LEAST..CALM_OUT, "calm: out ${shares[0]} of the time")
        assertTrue(shares[1] in shares[0]..LIVELY_OUT, "lively: out ${shares[1]} of the time")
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
    fun `a tentacle cartoon prepared for its motion has drawn its poses, so no frame draws one`() {
        val art = tentacle()
        art.prepare(BackdropMotion.Still)
        assertEquals(1, art.tentacleDrawn)
        listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
            art.prepare(motion)
            val prepared = art.tentacleDrawn
            assertTrue(prepared > 1, "$motion")
            (0L until PEEK_STEPS).forEach { art.frame(it, motion) }
            assertEquals(prepared, art.tentacleDrawn, "$motion")
        }
    }

    @Test
    fun `a haunted mansion prepared for a lively night has its lightning, other worlds need nothing`() {
        val small = BackdropArea(PREPARED_WIDTH, PREPARED_HEIGHT)
        val night = art(BackdropWorld.HauntedMansion, NightSky, small)
        night.prepare(BackdropMotion.Lively)
        // Every strike of a few minutes is drawn from what prepare made: the frames match an art never prepared.
        val fresh = art(BackdropWorld.HauntedMansion, NightSky, small)
        minutes.forEach { step ->
            assertContentEquals(
                fresh.compose(fresh.frame(step, BackdropMotion.Lively)).pixels,
                night.compose(night.frame(step, BackdropMotion.Lively)).pixels,
            )
        }
        worlds.forEach { world -> BackdropMotion.entries.forEach { art(world).prepare(it) } }
    }

    @Test
    fun `the village lies back behind the list, muted and outlined in its own colours, the tentacle the boldest`() {
        val saturation = { argb: Int ->
            val high = maxOf(red(argb), green(argb), blue(argb))
            val low = minOf(red(argb), green(argb), blue(argb))
            if (high == 0) 0f else (high - low).toFloat() / high
        }
        val chroma = { argb: Int ->
            maxOf(red(argb), green(argb), blue(argb)) - minOf(red(argb), green(argb), blue(argb))
        }
        skies.forEach { sky ->
            val art = tentacle(sky)
            val town = art.layers[TENTACLE_TOWN].picture
            // Its lit windows are meant to catch the eye: the rest of it.
            val lit = setOf(0xFFFFE27A, 0xFFF0A048).map { SkySprites.textSafe(Color(it)).toArgb() }
            val houses = town.pixels.filter { it != 0 && it !in lit }
            val tentacle = art.tentacleLooks.flatMap { look -> look.pixels.filter { it != 0 } }
            assertTrue(houses.map(saturation).average() < HOUSE_SATURATION, "$sky: ${houses.map(saturation).average()}")
            val muted = houses.map(chroma).average() / tentacle.map(chroma).average()
            assertTrue(muted < HOUSE_CHROMA, "$sky: the houses are $muted as colourful as the tentacle")
            // The outlines on top of the roofs, chimneys and the tree: darker shades of their own fills, each its fill
            // with every channel darkened alike, never one ink, and none near black.
            val fills = town.colors
            val outlines =
                (0 until town.width).mapNotNull { x ->
                    (0 until town.height).firstOrNull { town[x, it] != 0 }?.let { town[x, it] }
                }
            val shades = outlines.filter { ink -> fills.any { isShade(ink, it) } }
            assertTrue(shades.size >= outlines.size * SHADE_SHARE, "$sky: ${shades.size} of ${outlines.size}")
            assertTrue(shades.toSet().size >= OUTLINE_COLOURS, "$sky: ${shades.toSet()}")
            outlines.forEach {
                assertTrue(red(it) + green(it) + blue(it) >= MIN_OUTLINE, "$sky: ${Integer.toHexString(it)}")
            }
        }
    }

    /** Whether [ink] is [fill] darkened, every channel alike, by a factor between [INK] and [MAX_INK]. */
    private fun isShade(
        ink: Int,
        fill: Int,
    ): Boolean {
        val channels = listOf(::red, ::green, ::blue)
        val brightest = channels.maxBy { it(fill) }
        if (ink == fill || brightest(fill) == 0) return false
        val factor = brightest(ink).toFloat() / brightest(fill)
        return factor in INK - INK_SLACK / brightest(fill)..MAX_INK + INK_SLACK / brightest(fill) &&
            channels.all { abs(it(fill) * factor - it(ink)) <= INK_SLACK }
    }

    @Test
    fun `still, the tentacle is all out of the knoll beside the middle house, curled over`() {
        val art = tentacle()
        val still = art.frame(0, BackdropMotion.Still)
        val up = art.tentacle(still)!!
        assertEquals(TENTACLE_HILLS, up.after)
        // All the way out: about as tall as it stands most of the time while calm.
        val calm = art.peeks(0L until PEEK_STEPS, BackdropMotion.Calm).flatten().map { art.out(it) }
        val usual =
            calm
                .groupingBy { it }
                .eachCount()
                .maxBy { it.value }
                .key
        assertTrue(art.out(up) >= usual * 3 / 4, "${art.out(up)}, calm mostly $usual")
        assertTrue(foot(up).first in phone.width / 2 until phone.width * 4 / 5, "${foot(up)}")
        // Curled over: its tip hangs out a few columns past its foot.
        val picture = up.picture
        val footFrom = (0 until picture.width).first { picture[it, picture.height - 1] != 0 }
        val leftmost = (0 until picture.width).first { x -> (0 until picture.height).any { picture[x, it] != 0 } }
        assertTrue(leftmost <= footFrom - CURL_OVER, "tip from $leftmost, foot from $footFrom")
    }

    @Test
    fun `the tentacle's foot is always hidden behind the knoll`() {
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
    fun `the tentacle is a warm coral, never purple, green or yellow, and has no face, under any sky`() {
        skies.forEach { sky ->
            val art = tentacle(sky)
            art.tentacleLooks
                .flatMap { it.colors }
                .toSet()
                .forEach { argb ->
                    // All of it, its outline and its suckers too: red before green or blue, and no yellow.
                    val r = red(argb)
                    assertTrue(r > green(argb) && r > blue(argb), "$sky: ${Integer.toHexString(argb)}")
                    assertTrue(green(argb) < r * NOT_YELLOW, "$sky: ${Integer.toHexString(argb)}")
                }
            // Its colours are its body's, belly's, suckers' and their outlines': nothing like eyes or a mouth.
            assertTrue(
                art.tentacleLooks
                    .flatMap { it.colors }
                    .toSet()
                    .size <= TENTACLE_COLOURS,
                "$sky",
            )
        }
    }

    @Test
    fun `the washing sways while calm and flaps while lively, and the chimneys puff smoke only while lively`() {
        val art = tentacle()
        val still = minutes.map { art.frame(it, BackdropMotion.Still) }
        val calm = minutes.map { art.frame(it, BackdropMotion.Calm) }
        val lively = minutes.map { art.frame(it, BackdropMotion.Lively) }
        assertEquals(3, art.washingLooks.size)
        art.washingLooks.forEach { piece ->
            val looks = { frames: List<BackdropFrame> ->
                frames.flatMap { art.looksOf(it, piece) }.map { it.picture }.toSet()
            }
            assertEquals(setOf(piece[0]), looks(still))
            assertTrue(looks(calm).size >= 2)
            assertEquals(piece.toSet(), looks(lively))
        }
        assertTrue(calm.all { art.washing(it).size == 3 })
        val puffs = lively.map { art.looksOf(it, art.smokeLooks) }
        assertTrue(puffs.all { it.isNotEmpty() })
        assertEquals(art.smokeLooks.toSet(), puffs.flatten().map { it.picture }.toSet())
        // A puff rises as it grows: the later ones are higher.
        val heights =
            art.smokeLooks.map { look ->
                puffs
                    .flatten()
                    .filter { it.picture === look }
                    .map { it.y }
                    .average()
            }
        heights.zipWithNext().forEach { (a, b) -> assertTrue(b < a + SMOKE_SLACK, "$heights") }
        (still + calm).forEach { frame -> assertTrue(art.looksOf(frame, art.smokeLooks).isEmpty()) }
    }

    @Test
    fun `at dusk a low sun glows just above the far hills, behind the streaks of cloud`() {
        val art = tentacle()
        assertEquals(1, art.sunLooks.size)
        val sun = art.sunLooks[0]
        val placed =
            BackdropMotion.entries.flatMap { motion ->
                listOf(0L, 77L, 1_000L).map { step -> art.looksOf(art.frame(step, motion), art.sunLooks).single() }
            }
        // Behind everything, in one place: the clouds drift in front of it, before the hills.
        assertTrue(placed.all { it.after == BackdropLayer.BEFORE_ALL && it.x == placed[0].x && it.y == placed[0].y })
        val (x, y) = placed[0].x to placed[0].y
        assertTrue(y > phone.height / 2, "$y")
        // Low over the far hills: its middle above them, its foot close over them.
        val middle = x + sun.width / 2
        val far = topOf(art.layers[TENTACLE_FAR], middle)
        assertTrue(y + sun.height / 2 < far, "sun $y to ${y + sun.height}, hills $far")
        assertTrue(y + sun.height >= far - SUN_GAP, "sun $y to ${y + sun.height}, hills $far")
        // A warm disc in a glow, brighter than the sky round its top.
        val disc = sun[sun.width / 2, sun.height / 2]
        assertTrue(red(disc) > 2 * blue(disc) && red(disc) > green(disc), Integer.toHexString(disc))
        assertTrue(sun.colors.size >= SUN_COLOURS, "${sun.colors.size}")
        val stops = PixelBuddyColors.Sky.map { it.toArgb() }.toIntArray()
        val sky = Color(Dither.interpolate(stops, y.toFloat() / phone.height))
        assertTrue(Color(disc).luminance() > sky.luminance(), "${Color(disc).luminance()}, sky ${sky.luminance()}")
        // A streak of cloud crosses it.
        val clouds = art.layers[TENTACLE_CLOUDS]
        assertTrue(
            (0 until sun.height).any { row ->
                (0 until sun.width).any { column ->
                    sun[column, row] != 0 && clouds.picture[x + column, y + row - clouds.y] != 0
                }
            },
        )
        // By day and at night no sun, nothing behind the layers at all.
        listOf(DaySky, NightSky, MonoSky).forEach { other ->
            val day = tentacle(other)
            assertTrue(day.sunLooks.isEmpty(), "$other")
            assertTrue(
                BackdropMotion.entries.all { motion ->
                    day.frame(0, motion).pictures.none { it.after == BackdropLayer.BEFORE_ALL }
                },
            )
        }
    }

    @Test
    fun `long streaks of cloud lie low over the horizon, lit from below at dusk, pale by day and dark at night`() {
        skies.forEach { sky ->
            val art = tentacle(sky)
            val clouds = art.layers[TENTACLE_CLOUDS]
            val picture = clouds.picture
            assertTrue(clouds.drift > 0 && art.layers[TENTACLE_FAR].drift == 0, "$sky: they drift, the hills not")
            // Low over the far hills, in the lower half.
            assertTrue(clouds.y > phone.height / 2 && clouds.y + picture.height < art.horizon, "$sky")
            // Long and thin: runs of a quarter of the width along a row, few rows in any column.
            val longest =
                (0 until picture.height).maxOf { row ->
                    var run = 0
                    var most = 0
                    for (column in 0 until picture.width) {
                        run = if (picture[column, row] != 0) run + 1 else 0
                        most = max(most, run)
                    }
                    most
                }
            assertTrue(longest >= phone.width / 4, "$sky: $longest")
            // Each streak's columns, top to bottom: a few rows deep at most.
            val runs =
                (0 until picture.width).flatMap { column ->
                    val rows = (0 until picture.height).filter { picture[column, it] != 0 }
                    rows
                        .fold(mutableListOf<MutableList<Int>>()) { runs, row ->
                            if (runs.isEmpty() || runs.last().last() != row - 1) {
                                runs += mutableListOf(row)
                            } else {
                                runs.last() += row
                            }
                            runs
                        }.map { run -> column to run }
                }
            val deepest = runs.maxOf { it.second.size }
            assertTrue(deepest <= MAX_CLOUD_ROWS, "$sky: $deepest rows")
            val streaks =
                runs
                    .filter { it.second.size >= 3 }
                    .map { (column, run) -> picture[column, run.first()] to picture[column, run.last()] }
            assertTrue(streaks.isNotEmpty(), "$sky")
            val stops = sky.map { it.toArgb() }.toIntArray()
            when (sky) {
                // At dusk lit from below by the sun: warm underneath, cool on top.
                PixelBuddyColors.Sky -> {
                    streaks.forEach { (top, under) ->
                        assertTrue(
                            red(under) - blue(under) > red(top) - blue(top),
                            "${Integer.toHexString(top)}, ${Integer.toHexString(under)}",
                        )
                    }
                }

                // At night darker than the sky they lie on, but for a faint moonlit rim on top.
                NightSky -> {
                    val behind = { row: Int ->
                        Color(Dither.interpolate(stops, (clouds.y + row).toFloat() / phone.height)).luminance()
                    }
                    runs.forEach { (column, run) ->
                        val under = picture[column, run.last()]
                        assertTrue(Color(under).luminance() < behind(run.last()), "$column, ${run.last()}")
                    }
                    val drawn = runs.flatMap { (column, run) -> run.map { column to it } }
                    val darker = drawn.count { (column, row) -> Color(picture[column, row]).luminance() < behind(row) }
                    assertTrue(darker > drawn.size * 2 / 3, "$darker of ${drawn.size}")
                }

                // By day pale, and lit from above: whiter on top, and no darker.
                else -> {
                    val saturation = { argb: Int ->
                        val high = maxOf(red(argb), green(argb), blue(argb))
                        if (high == 0) 0f else (high - minOf(red(argb), green(argb), blue(argb))).toFloat() / high
                    }
                    streaks.forEach { (top, under) ->
                        val shown = "$sky: ${Integer.toHexString(top)}, ${Integer.toHexString(under)}"
                        assertTrue(saturation(top) <= saturation(under) + PALE_SLACK, shown)
                        assertTrue(Color(top).luminance() >= Color(under).luminance() - PALE_SLACK, shown)
                    }
                }
            }
        }
    }

    @Test
    fun `a big round knoll bulges up under the houses, like a little planet's horizon`() {
        listOf(phone, BackdropArea(160, 300), BackdropArea(200, 150), BackdropArea(48, 104)).forEach { area ->
            val art = tentacle(area = area)
            val ground = (0 until area.width).map { art.ground(it) }
            // Highest in the middle, falling away to both sides.
            val top = ground.indexOf(ground.min())
            assertTrue(abs(top + ground.lastIndexOf(ground.min()) - area.width) < area.width / 4, "$area: $top")
            assertTrue(ground.first() - ground.min() >= MIN_KNOLL * area.height / phone.height, "$area: $ground")
            assertTrue(ground.last() - ground.min() >= MIN_KNOLL * area.height / phone.height, "$area: $ground")
            // Round all over: no dip, no bump, no kink.
            for (x in KNOLL_SPAN until area.width - KNOLL_SPAN) {
                assertTrue(2 * ground[x] <= ground[x - KNOLL_SPAN] + ground[x + KNOLL_SPAN] + 1, "$area at $x: $ground")
            }
        }
    }

    @Test
    fun `chunky bushes and a boulder stand at the knoll's edges`() {
        skies.forEach { sky ->
            val art = tentacle(sky)
            val meadow = art.layers[TENTACLE_MEADOW]
            // Something stands up off the knoll at both edges.
            listOf(0 until EDGE, phone.width - EDGE until phone.width).forEach { columns ->
                assertTrue(
                    columns.any { x ->
                        (meadow.y until art.ground(x) - EDGE).any { meadow.picture[x, it - meadow.y] != 0 }
                    },
                    "$sky: $columns",
                )
            }
        }
    }

    @Test
    fun `nothing in the tentacle cartoon's drifting clouds is dithered, so they have no seam`() {
        skies.forEach { sky ->
            val dithered = tentacle(sky, dithering = true)
            val smooth = tentacle(sky, dithering = false)
            val drifting = dithered.layers.indices.filter { dithered.layers[it].drift > 0 }
            assertEquals(listOf(TENTACLE_CLOUDS), drifting, "$sky")
            val layer = TENTACLE_CLOUDS
            assertContentEquals(dithered.layers[layer].picture.pixels, smooth.layers[layer].picture.pixels, "$sky")
        }
    }

    @Test
    fun `the tentacle cartoon's drifting clouds come round the width without a seam`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            listOf(NightSky, DaySky, PixelBuddyColors.Sky).forEach { sky ->
                val art = tentacle(sky, area)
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
                    // Shifted by all but a column, the picture's right edge lies just left of its left edge, in sight.
                    val round = shifted(width - 1)
                    for (y in 0 until layer.height) {
                        assertEquals(start[width - 1, y], round[width - 2, y], "$area, row $y")
                        assertEquals(start[0, y], round[width - 1, y], "$area, row $y")
                    }
                    // Nothing is cut off at the seam: about as few shapes start or end there as anywhere else.
                    val edges = { picture: Picture, x: Int ->
                        (0 until picture.height).count { (picture[x, it] == 0) != (picture[x + 1, it] == 0) }
                    }
                    val elsewhere = (0 until width - 1).maxOf { edges(start, it) }
                    val seam = edges(round, width - 2)
                    assertTrue(seam <= elsewhere * SEAM_SLACK, "$area: $seam > $elsewhere")
                }
            }
        }
    }

    @Test
    fun `nothing moves in the tentacle cartoon's quiet bottom`() {
        listOf(NightSky, DaySky, PixelBuddyColors.Sky).forEach { sky ->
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
                listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
                    val art = tentacle(sky, area)
                    val frame = art.frame(0, BackdropMotion.Still)
                    val still = art.compose(frame)
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: the ground all across, and the tentacle up and in sight, its foot on the screen.
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    val up = art.tentacle(frame)
                    assertTrue(up != null && foot(up).first in 0 until width, "$area")
                    assertTrue(art.out(up) >= if (height < TINY) 2 else 4, "$area: ${art.out(up)} out")
                    val spots = mutableSetOf<Int>()
                    for (step in 0L until SIZE_STEPS) {
                        val lively = art.frame(step, BackdropMotion.Lively)
                        lively.pictures.forEach {
                            val row = it.y + firstRow(it.picture)
                            assertTrue(row > height / 2, "$area at $step: a picture reaches row $row")
                        }
                        art.tentacle(lively)?.let { spots += foot(it).first }
                    }
                    // It comes out at more than one spot, at any size.
                    assertTrue(spots.max() - spots.min() > 2, "$area: $spots")
                }
            }
        }
    }

    @Test
    fun `by day nothing in the tentacle cartoon is lit, and at dusk the windows are`() {
        val lamp = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()
        listOf(DaySky, MonoSky).forEach { sky ->
            val art = tentacle(sky)
            assertTrue(art.layers.none { lamp in it.picture.colors }, "$sky")
            BackdropMotion.entries.forEach { motion ->
                minutes.step(SKY_EVERY).forEach { step ->
                    assertTrue(art.frame(step, motion).pictures.none { lamp in it.picture.colors }, "$sky, $motion")
                }
            }
        }
        assertTrue(lamp in tentacle().layers[TENTACLE_TOWN].picture.colors)
        assertTrue(lamp in tentacle(NightSky).layers[TENTACLE_TOWN].picture.colors)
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
                // The far range and the ridge, the first two layers.
                art.layers.take(2).forEachIndexed { i, layer ->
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

    private fun lava(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.LavaCastle, sky, area, dithering) as LavaCastle

    /** The embers over the lava castle's lake in [frame]. */
    private fun LavaCastle.embers(frame: BackdropFrame) = frame.pictures.filter { it.picture in emberLooks }

    /** The lava castle's dragon in [frame], if it is in sight. */
    private fun LavaCastle.dragon(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in dragonLooks }

    /** The lava castle's lake in [frame]. */
    private fun LavaCastle.lava(frame: BackdropFrame) = frame.pictures.first { it.picture in lavaLooks }

    /** The saturation of [argb]: 0 grey, 1 a pure colour. */
    private fun saturation(argb: Int): Float {
        val high = maxOf(red(argb), green(argb), blue(argb))
        val low = minOf(red(argb), green(argb), blue(argb))
        return if (high == 0) 0f else (high - low).toFloat() / high
    }

    @Test
    fun `in the lava castle embers rise from the lake and fade while calm, more while lively, never while still`() {
        skies.forEach { sky ->
            val art = lava(sky)
            assertTrue(minutes.all { art.embers(art.frame(it, BackdropMotion.Still)).isEmpty() }, "$sky")
            val calm = minutes.map { art.embers(art.frame(it, BackdropMotion.Calm)) }
            val lively = minutes.map { art.embers(art.frame(it, BackdropMotion.Lively)) }
            assertTrue(calm.count { it.isNotEmpty() } > minutes.count() / 2, "$sky: ${calm.count { it.isNotEmpty() }}")
            assertTrue(lively.sumOf { it.size } > calm.sumOf { it.size } * 3 / 2, "$sky")
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            listOf(calm, lively).forEach { seen ->
                assertEquals(
                    art.emberLooks.size,
                    seen
                        .flatten()
                        .map { it.picture }
                        .toSet()
                        .size,
                    "$sky",
                )
                // Above the quiet bottom and below the clock; well up from the lake.
                seen.flatten().forEach {
                    assertTrue(it.y > phone.height / 2 && it.y + it.picture.height <= quiet, "$sky: at ${it.y}")
                }
                assertTrue(art.lake.first - seen.flatten().minOf { it.y } >= MIN_EMBER_RISE, "$sky")
                // Steadily: each comes up at a vent on the lake, rises a row at most a step, sways a little and fades
                // a look at a time, and goes out at its faintest, never mid-air.
                val look = { placed: PlacedPicture -> art.emberLooks.indexOf(placed.picture) }
                val faintest = art.emberLooks.size - 1
                val follows = { earlier: PlacedPicture, later: PlacedPicture ->
                    abs(later.x - earlier.x) <= 2 && earlier.y - later.y in 0..1 && look(later) - look(earlier) in 0..1
                }
                seen.zipWithNext().forEachIndexed { step, (before, now) ->
                    now.filter { look(it) != 0 }.forEach { ember ->
                        assertTrue(before.any { follows(it, ember) }, "$sky at ${step + 1}: one comes from nowhere")
                    }
                    now.filter { look(it) == 0 && before.none { b -> follows(b, it) } }.forEach {
                        assertTrue((it.x to it.y) in art.vents, "$sky at ${step + 1}: one comes up off the lake")
                    }
                    before.filter { look(it) != faintest }.forEach { ember ->
                        assertTrue(now.any { follows(ember, it) }, "$sky at ${step + 1}: one goes out bright")
                    }
                }
            }
            // The vents are lake in sight: in front of the crag, behind the rocks in front.
            assertTrue(art.vents.isNotEmpty())
            art.vents.forEach { (x, y) ->
                assertTrue(y in art.lake, "$sky: a vent at row $y")
                assertEquals(0, art.cragAndCastle[x, y], "$sky: a vent under the crag at $x, $y")
                assertEquals(0, art.rocksInFront[x, y], "$sky: a vent under the rocks at $x, $y")
            }
        }
    }

    @Test
    fun `the lava castle's dragon crosses far off now and then, only while lively, small and behind the near peaks`() {
        skies.forEach { sky ->
            val art = lava(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(minutes.all { art.dragon(art.frame(it, motion)) == null }, "$sky, $motion")
            }
            val flights = minutes.map { art.dragon(art.frame(it, BackdropMotion.Lively)) }
            val seen = flights.filterNotNull()
            // Now and then: in sight a good while, out of it most of the time.
            assertTrue(seen.size in phone.width until minutes.count() / 2, "$sky: ${seen.size}")
            assertTrue(seen.map { it.x }.toSet().size > phone.width / 2, "$sky")
            // Small, far off: over the far peaks only, under the near ones and the castle, and above them all.
            val near = art.layers[LAVA_NEAR]
            val castleWidth = art.castlePicture.width
            seen.forEach {
                assertEquals(LAVA_FAR, it.after, "$sky")
                assertTrue(it.picture.width <= castleWidth / 2 && it.picture.height <= MAX_DRAGON_TALL, "$sky")
                assertTrue(it.y > phone.height / 2 && it.y + it.picture.height <= near.y, "$sky: at ${it.y}")
            }
            // It flaps its wings, and flies on smoothly, a pixel a step at most, rising and falling a little.
            assertTrue(seen.map { it.picture }.toSet().size >= 3, "$sky")
            flights.zipWithNext().forEach { (a, b) ->
                if (a != null && b != null) {
                    val centre = { p: PlacedPicture -> p.x + p.picture.width / 2 }
                    assertTrue(abs(centre(b) - centre(a)) <= 1 && abs(b.y - a.y) <= 1, "$sky: ${a.x}, ${b.x}")
                }
                // It comes in and goes out at the sides, never pops up in the sky.
                if (a == null && b != null) assertTrue(b.x + b.picture.width <= 0 || b.x >= phone.width, "$sky")
            }
        }
    }

    @Test
    fun `the lava castle's peaks are ranges of uneven jagged summits, no pyramids, and so is its crag`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
                val art = lava(sky, area)
                listOf(art.layers[LAVA_FAR], art.layers[LAVA_NEAR]).forEachIndexed { i, layer ->
                    val picture = layer.picture
                    val width = area.width
                    // The skyline round the width, higher up as a larger number.
                    val skyline =
                        (0 until width).map { x ->
                            picture.height - (0 until picture.height).first { picture[x, it] != 0 }
                        }
                    val at = { x: Int -> skyline[x.mod(width)] }
                    val summits =
                        (0 until width).filter { x ->
                            (1..SUMMIT_REACH).all { at(x - it) < at(x) && at(x + it) <= at(x) } &&
                                minOf(at(x - SUMMIT_REACH * 2), at(x + SUMMIT_REACH * 2)) < at(x) - 2
                        }
                    assertTrue(summits.size >= 2, "$area, $sky, range $i: ${summits.size} summits")
                    assertTrue(summits.map(at).toSet().size >= 2, "$area, $sky, range $i: all as high")
                    summits.forEach { x ->
                        val left = (1..FLANK).map { at(x) - at(x - it) }
                        val right = (1..FLANK).map { at(x) - at(x + it) }
                        assertTrue(left != right, "$area, $sky, range $i: a symmetric summit at $x")
                        val drops = (1..FLANK).map { at(x + it - 1) - at(x + it) }
                        assertTrue(drops.toSet().size > 1, "$area, $sky, range $i: a ruled flank at $x")
                    }
                }
                // The crag: a second spire on its shoulder, its flanks unlike each other and never ruled straight.
                val crag = art.cragAndCastle
                val (castleX, _) = art.castleAt
                val castleEnd = castleX + art.castlePicture.width
                val tops = (0 until area.width).map { x -> (0 until area.height).firstOrNull { crag[x, it] != 0 } }
                val left = (castleX - 1 downTo 0).map { tops[it] }.takeWhile { it != null }.map { it!! }
                val right = (castleEnd until area.width).map { tops[it] }.takeWhile { it != null }.map { it!! }
                assertTrue(left.size >= FLANK && right.size >= FLANK, "$area")
                val steps = { flank: List<Int> -> flank.zipWithNext { a, b -> b - a } }
                assertTrue(steps(left) != steps(right), "$area: symmetric")
                listOf(left, right).forEach { flank ->
                    flank.windowed(FLANK).forEach { run ->
                        assertTrue(run.zipWithNext { a, b -> b - a }.toSet().size > 1, "$area, $sky: a ruled flank")
                    }
                }
                val spire = (1 until right.size - 1).any { right[it] < right[it - 1] && right[it] <= right[it + 1] }
                assertTrue(spire, "$area, $sky: no second spire")
            }
        }
    }

    @Test
    fun `the lava castle lies back behind the list, muted and hazy, only the lava, embers and windows glowing`() {
        skies.forEach { sky ->
            val art = lava(sky)
            val scenery = art.layers.flatMap { layer -> layer.picture.pixels.filter { it != 0 } }
            val all = scenery.map(::saturation).average()
            assertTrue(all < LAVA_SATURATION, "$sky: $all")
            // The far peaks hazy, lighter and greyer than the near ones: at dusk too they stay back.
            val far =
                art.layers[LAVA_FAR]
                    .picture.pixels
                    .filter { it != 0 }
            val near =
                art.layers[LAVA_NEAR]
                    .picture.pixels
                    .filter { it != 0 }
            assertTrue(far.map(::saturation).average() < LAVA_FAR_SATURATION, "$sky: the far peaks")
            val light = { pixels: List<Int> -> pixels.map { Color(it).luminance() }.average() }
            assertTrue(light(far) > light(near), "$sky: ${light(far)}, ${light(near)}")
            // Only a little of it glows: the colourful pixels are few, and at night the rock is far darker than
            // the lava's hottest seams.
            val colourful = scenery.count { saturation(it) > GLOW_SATURATION }
            assertTrue(colourful < scenery.size * MAX_GLOWING_SHARE, "$sky: $colourful of ${scenery.size}")
            if (sky == NightSky) {
                val hottest = art.emberLooks[0].colors.maxOf { Color(it).luminance() }
                assertTrue(light(scenery) < hottest * NIGHT_ROCK_SHARE, "$sky: ${light(scenery)}, $hottest")
            }
        }
    }

    @Test
    fun `the lava castle's lake is a thin band over the quiet bottom, mostly crust, its glow pulsing slowly`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            skies.forEach { sky ->
                val art = lava(sky, area)
                val quiet = area.height - Math.round(area.height * QUIET_PERCENT / 100f)
                assertTrue(art.lake.first > area.height / 2 && art.lake.last < quiet, "$area: ${art.lake}")
                assertTrue(art.lake.count() <= area.height * MAX_LAKE_SHARE, "$area: ${art.lake.count()} rows")
                val molten = art.emberLooks.flatMap { it.colors }.toSet()
                art.lavaLooks.forEach { look ->
                    assertEquals(art.lake.count(), look.height)
                    assertTrue(look.pixels.count { it in molten } < look.pixels.size * MAX_MOLTEN_SHARE, "$area, $sky")
                }
                // The hotter looks have more molten seams.
                val seams = art.lavaLooks.map { look -> look.pixels.count { it in molten } }
                assertEquals(seams.sorted(), seams, "$area, $sky")
                assertTrue(seams.last() > seams.first(), "$area, $sky")
                // It lies on the lake's rows, in front of the near peaks and behind the crag; nothing else is molten.
                val still = art.frame(0, BackdropMotion.Still)
                assertEquals(art.lake.first, art.lava(still).y)
                assertEquals(LAVA_NEAR, art.lava(still).after)
                val shown = art.compose(still)
                for (y in 0 until area.height) {
                    for (x in 0 until area.width) {
                        if (shown[x, y] in molten) assertTrue(y in art.lake, "$area, $sky: molten at $x, $y")
                    }
                }
            }
        }
        val art = lava(NightSky)
        val middle = art.lava(art.frame(0, BackdropMotion.Still)).picture
        assertTrue(minutes.all { art.lava(art.frame(it, BackdropMotion.Still)).picture === middle })
        listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
            val looks = minutes.map { art.lavaLooks.indexOf(art.lava(art.frame(it, motion)).picture) }
            assertEquals(art.lavaLooks.size, looks.toSet().size, "$motion")
            looks.zipWithNext().forEach { (a, b) -> assertTrue(abs(a - b) <= 1, "$motion: $a to $b") }
            // Slowly: a look lasts a second or more on average.
            val changes = looks.zipWithNext().count { (a, b) -> a != b }
            assertTrue(changes in 1 until minutes.count() / STEPS_A_SECOND, "$motion: $changes")
        }
    }

    @Test
    fun `the lava castle stands on its crag, which stands in the lake, and nothing floats`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104), BackdropArea(16, 35))
            .forEach { area ->
                val art = lava(NightSky, area)
                val crag = art.cragAndCastle
                val castle = art.castlePicture
                val (castleX, castleY) = art.castleAt
                assertTrue(castleY > area.height / 2, "$area")
                // Under every column of the castle, right under its lowest stone, the crag's rock.
                for (column in 0 until castle.width) {
                    val lowest = (castle.height - 1 downTo 0).firstOrNull { castle[column, it] != 0 } ?: continue
                    val x = castleX + column
                    if (x !in 0 until area.width) continue
                    assertTrue(crag[x, castleY + lowest + 1] != 0, "$area: the castle floats at column $column")
                }
                // The crag's every column reaches down into the lake, so the lava before its foot lies in front.
                for (x in 0 until area.width) {
                    val rows = (0 until area.height).filter { crag[x, it] != 0 }
                    if (rows.isEmpty()) continue
                    assertTrue(rows.last() in art.lake, "$area: the crag ends at ${rows.last()} in column $x")
                    assertEquals(rows.last() - rows.first() + 1, rows.size, "$area: a hole in the crag at $x")
                }
                // The rocks in front reach the bottom in every column, with no holes.
                for (x in 0 until area.width) {
                    val rows = (0 until area.height).filter { art.rocksInFront[x, it] != 0 }
                    assertEquals(area.height - 1, rows.last(), "$area: column $x")
                    assertEquals(rows.last() - rows.first() + 1, rows.size, "$area: a hole in the rocks at $x")
                }
                // The embers rise over the crag but behind the rocks in front.
                val lively = (0L until SIZE_STEPS step 7).flatMap { art.embers(art.frame(it, BackdropMotion.Lively)) }
                assertTrue(lively.all { it.after == LAVA_CRAG }, "$area")
            }
    }

    @Test
    fun `nothing moves in the lava castle's quiet bottom`() {
        listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
            val art = lava(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            minutes.step(3).forEach { step ->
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
    fun `the lava castle fits any size, all of it in the lower half, still and lively`() {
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
                    val art = lava(sky, area)
                    val still = art.compose(art.frame(0, BackdropMotion.Still))
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: the rocks in front all across, the lake and the crag.
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    assertTrue(art.lake.count() >= 2, "$area")
                    assertTrue(art.cragAndCastle.pixels.any { it != 0 }, "$area")
                    if (sky == NightSky) assertTrue(LAVA_WINDOW_ARGB in still.colors, "$area")
                    for (step in 0L until SIZE_STEPS step 3) {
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
    fun `the lava castle's windows are lit in the settings' swatches too, and at dusk`() {
        listOf(BackdropArea(16, 35), BackdropArea(48, 104), BackdropArea(400, 300), phone).forEach { area ->
            listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
                val art = lava(sky, area)
                val still = art.compose(art.frame(0, BackdropMotion.Still))
                assertTrue(LAVA_WINDOW_ARGB in still.colors, "$area, $sky")
            }
        }
    }

    private fun sunken(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.SunkenCity, sky, area, dithering) as SunkenCity

    /** The bubbles rising in the sunken city in [frame]. */
    private fun SunkenCity.bubbles(frame: BackdropFrame) = frame.pictures.filter { it.picture in bubbleLooks }

    /** The sunken city's fish in [frame], the school's leader first. */
    private fun SunkenCity.fish(frame: BackdropFrame) = frame.pictures.filter { it.picture in fishLooks }

    /** The sunken city's water, with its shafts, in [frame]. */
    private fun SunkenCity.water(frame: BackdropFrame) = frame.pictures.first { it.picture in shaftLooks }

    /** The sunken city's seaweed in [frame], in the order of [SunkenCity.weedLooks]. */
    private fun SunkenCity.weeds(frame: BackdropFrame) =
        weedLooks.map { looks -> frame.pictures.first { it.picture in looks } }

    @Test
    fun `in the sunken city bubbles rise from cracks in the sand and pop under the surface, never while still`() {
        skies.forEach { sky ->
            val art = sunken(sky)
            assertTrue(minutes.all { art.bubbles(art.frame(it, BackdropMotion.Still)).isEmpty() }, "$sky")
            val calm = minutes.map { art.bubbles(art.frame(it, BackdropMotion.Calm)) }
            val lively = minutes.map { art.bubbles(art.frame(it, BackdropMotion.Lively)) }
            assertTrue(calm.count { it.isNotEmpty() } > minutes.count() / 2, "$sky: ${calm.count { it.isNotEmpty() }}")
            assertTrue(lively.sumOf { it.size } > calm.sumOf { it.size } * 3 / 2, "$sky")
            val bottom = { placed: PlacedPicture -> placed.y + placed.picture.height - 1 }
            val look = { placed: PlacedPicture -> art.bubbleLooks.indexOf(placed.picture) }
            listOf(calm, lively).forEach { seen ->
                assertEquals(
                    art.bubbleLooks.size,
                    seen
                        .flatten()
                        .map { it.picture }
                        .toSet()
                        .size,
                    "$sky",
                )
                // In the water, in front of the ruins: under the surface, over the sand, out of the quiet bottom.
                seen.flatten().forEach {
                    assertEquals(SUNKEN_NEAR, it.after, "$sky")
                    assertTrue(it.y >= art.popRow && bottom(it) < art.quiet, "$sky: at ${it.y}")
                    assertTrue(bottom(it) < art.floorTop[it.x.coerceIn(0, phone.width - 1)], "$sky: in the sand")
                }
                // Each comes up at a crack in the sand, rises a row a step at most, wobbles a little and grows, and
                // pops only near the surface, far up from where it came.
                val follows = { earlier: PlacedPicture, later: PlacedPicture ->
                    abs(later.x - earlier.x) <= 1 && bottom(earlier) - bottom(later) in 0..1 &&
                        look(later) - look(earlier) in 0..1
                }
                seen.zipWithNext().forEachIndexed { step, (before, now) ->
                    now.filter { new -> before.none { follows(it, new) } }.forEach {
                        assertEquals(0, look(it), "$sky at ${step + 1}: one comes from nowhere")
                        assertTrue((it.x to it.y) in art.vents, "$sky at ${step + 1}: one comes up off a crack")
                    }
                    before.filter { old -> now.none { follows(old, it) } }.forEach {
                        assertTrue(it.y <= art.popRow + 1, "$sky at ${step + 1}: one pops at row ${it.y}")
                    }
                }
            }
            // The cracks are open sand, nothing on them.
            assertTrue(art.vents.size >= 2, "$sky")
            art.vents.forEach { (x, y) ->
                assertEquals(art.floorTop[x] - 1, y, "$sky")
                assertEquals(0, art.ruins[x, y], "$sky: a crack under the ruins at $x")
            }
        }
    }

    @Test
    fun `the sunken city's fish cross now and then, only while lively, small and behind the near ruins`() {
        skies.forEach { sky ->
            val art = sunken(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(minutes.all { art.fish(art.frame(it, motion)).isEmpty() }, "$sky, $motion")
            }
            val schools = minutes.map { art.fish(art.frame(it, BackdropMotion.Lively)) }
            val shown = { school: List<PlacedPicture> ->
                school.filter { it.x + it.picture.width > 0 && it.x < phone.width }
            }
            // Now and then: in sight a good while, out of it most of the time.
            val inSight = schools.count { shown(it).isNotEmpty() }
            assertTrue(inSight in phone.width until minutes.count() / 2, "$sky: $inSight")
            // A small school of small fish, swimming with their tails flicking, behind the near ruins, in open water
            // over the sand.
            assertTrue(schools.maxOf { it.size } in MIN_SCHOOL..MAX_SCHOOL, "$sky")
            val lowestSand = art.floorTop.min()
            schools.flatten().forEach {
                assertEquals(SUNKEN_MID, it.after, "$sky")
                assertTrue(it.picture.width <= MAX_FISH_WIDE && it.picture.height <= MAX_FISH_TALL, "$sky")
                assertTrue(it.y > art.surface && it.y + it.picture.height < lowestSand, "$sky: at ${it.y}")
            }
            // Smoothly: each fish a pixel a step at most either way; the school comes in and goes out at the sides.
            schools.zipWithNext().forEach { (a, b) ->
                if (a.isNotEmpty() && b.isNotEmpty()) {
                    assertEquals(a.size, b.size, "$sky")
                    a.zip(b).forEach { (f, g) -> assertTrue(abs(g.x - f.x) <= 1 && abs(g.y - f.y) <= 1, "$sky") }
                }
                if (a.isEmpty() && b.isNotEmpty()) assertTrue(shown(b).isEmpty(), "$sky: a school pops up")
                if (a.isNotEmpty() && b.isEmpty()) assertTrue(shown(a).isEmpty(), "$sky: a school vanishes")
            }
        }
        // Both ways in turn.
        val art = sunken()
        val ways = (0L until SUNKEN_STEPS).mapNotNull { art.fish(art.frame(it, BackdropMotion.Lively)).firstOrNull() }
        assertEquals(art.fishLooks.size, ways.map { it.picture }.toSet().size)
    }

    @Test
    fun `the sunken city's light shafts stay whole, slanting down from the surface`() {
        skies.forEach { sky ->
            val art = sunken(sky)
            val light = art.shaftLight
            // Only the water has the shafts' light, no layer.
            art.layers.forEach { layer -> assertFalse(light in layer.picture.colors, "$sky") }
            (art.bubbleLooks + art.fishLooks + art.weedLooks.flatten()).forEach {
                assertFalse(light in it.colors, "$sky")
            }
            val lit = { picture: Picture ->
                (art.surface + 1 until phone.height).sumOf { y ->
                    (0 until phone.width).count { picture[it, y] == light }
                }
            }
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            assertTrue(lit(still) > phone.width, "$sky: ${lit(still)}")
            minutes.step(SHAFT_EVERY).forEach { step ->
                val frame = art.frame(step, BackdropMotion.Lively)
                // The water lies under everything and stays put; lively, it sways as it does calm.
                val water = art.water(frame)
                assertEquals(BackdropLayer.BEFORE_ALL, water.after)
                assertEquals(0, water.x)
                assertTrue(water.picture === art.water(art.frame(step, BackdropMotion.Calm)).picture, "$sky at $step")
                val look = art.shaftLooks.indexOf(water.picture)
                val shown = art.compose(frame)
                for (y in art.surface + 1 until phone.height) {
                    for (x in 0 until phone.width) {
                        if (shown[x, y] == light) assertTrue(art.inShaft(x, y, look), "$sky at $step: $x, $y")
                    }
                }
                assertTrue(lit(shown) > lit(still) / 2, "$sky at $step")
            }
            // They slant down to the right from the surface, as the light comes from the upper left.
            val top = art.surface + 2
            val low = top + SHAFT_DROP
            val inTop = (0 until phone.width).filter { art.inShaft(it, top, art.shaftLook(0, BackdropMotion.Still)) }
            val inLow = (0 until phone.width).filter { art.inShaft(it, low, art.shaftLook(0, BackdropMotion.Still)) }
            assertTrue(inTop.isNotEmpty() && inLow.isNotEmpty(), "$sky")
            val overlap = { shift: Int -> inTop.count { it + shift in inLow } }
            assertTrue(overlap(SHAFT_DROP / 3) > overlap(0), "$sky")
        }
        // Calm, they sway slowly to and fro, a look at a time; still, they hold still.
        val art = sunken()
        assertEquals(1, minutes.map { art.water(art.frame(it, BackdropMotion.Still)).picture }.toSet().size)
        val looks = minutes.map { art.shaftLooks.indexOf(art.water(art.frame(it, BackdropMotion.Calm)).picture) }
        assertTrue(looks.toSet().size >= 3, "$looks")
        looks.zipWithNext().forEach { (a, b) -> assertTrue(abs(a - b) <= 1, "$a to $b") }
        assertTrue(looks.zipWithNext().count { (a, b) -> a != b } < minutes.count() / STEPS_A_SECOND)
    }

    @Test
    fun `the sunken city's pillars stand on the sand, its arches meet them, and nothing floats`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104), BackdropArea(16, 35))
            .forEach { area ->
                val art = sunken(NightSky, area)
                val ruins = art.ruins
                // Every pillar's base lies down in the sand.
                assertTrue(art.pillarFeet.isNotEmpty(), "$area")
                art.pillarFeet.forEach { (columns, foot) ->
                    columns.forEach { x -> if (x in 0 until area.width) assertTrue(foot >= art.floorTop[x], "$area") }
                }
                // Every piece of the ruins, arches and lantern with the pillars they stand on, rests on the sand.
                val seen = BooleanArray(area.width * area.height)
                for (start in seen.indices) {
                    if (seen[start] || ruins.pixels[start] == 0) continue
                    var grounded = false
                    val stack = ArrayDeque(listOf(start))
                    seen[start] = true
                    while (stack.isNotEmpty()) {
                        val i = stack.removeLast()
                        val x = i % area.width
                        val y = i / area.width
                        if (y >= art.floorTop[x] - 1) grounded = true
                        listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { (nx, ny) ->
                            val j = ny * area.width + nx
                            val inside = nx in 0 until area.width && ny in 0 until area.height
                            if (inside && !seen[j] && ruins[nx, ny] != 0) {
                                seen[j] = true
                                stack.add(j)
                            }
                        }
                    }
                    assertTrue(grounded, "$area: a piece floats at ${start % area.width}, ${start / area.width}")
                }
                // The lantern stands on its stump.
                val (lx, ly) = art.lanternAt
                assertTrue(ruins[lx + 2, ly + LANTERN_TALL] != 0, "$area")
                // The seaweed grows out of the sand, its root on the sand's top, however it sways.
                val roots = art.weedRoots
                assertTrue(roots.isNotEmpty(), "$area")
                minutes.step(SKY_EVERY).forEach { step ->
                    art.weeds(art.frame(step, BackdropMotion.Calm)).forEachIndexed { i, placed ->
                        val (x, row) = roots[i]
                        val picture = placed.picture
                        assertEquals(row, placed.y + picture.height - 1, "$area")
                        assertTrue(picture[x - placed.x, picture.height - 1] != 0, "$area: a seaweed off its root")
                        assertEquals(SUNKEN_NEAR, placed.after)
                    }
                }
            }
    }

    @Test
    fun `the sunken city lies back behind the list, muted and hazed into the water, only its lights glowing`() {
        skies.forEach { sky ->
            val art = sunken(sky)
            val scenery = art.layers.flatMap { layer -> layer.picture.pixels.filter { it != 0 } }
            val all = scenery.map(::saturation).average()
            assertTrue(all < SUNKEN_SATURATION, "$sky: $all")
            val water = art.shaftLooks.flatMap { look -> look.pixels.filter { it != 0 } }
            assertTrue(water.map(::saturation).average() < SUNKEN_WATER_SATURATION, "$sky: the water")
            // The far ruins lost in the water more than the dunes, the dunes more than the near ruins.
            val mean = { pixels: List<Int> ->
                Triple(pixels.map(::red).average(), pixels.map(::green).average(), pixels.map(::blue).average())
            }
            val sea = mean(water)
            val off = { pixels: List<Int> ->
                val (r, g, b) = mean(pixels)
                abs(r - sea.first) + abs(g - sea.second) + abs(b - sea.third)
            }
            val layer = { index: Int ->
                art.layers[index]
                    .picture.pixels
                    .filter { it != 0 }
            }
            val far = off(layer(SUNKEN_FAR))
            val mid = off(layer(SUNKEN_MID))
            val near = off(layer(SUNKEN_NEAR))
            assertTrue(far < mid && mid < near, "$sky: $far, $mid, $near")
            // Few colours, and only a few pixels glow.
            val shown = art.compose(art.frame(0, BackdropMotion.Still))
            assertTrue(shown.colors.size <= MAX_SUNKEN_COLOURS, "$sky: ${shown.colors.size}")
            val pixels = shown.pixels.filter { it != 0 }
            assertTrue(pixels.count { saturation(it) > GLOW_SATURATION } < pixels.size * MAX_SUNKEN_GLOWING, "$sky")
        }
    }

    @Test
    fun `the sunken city's seaweed sways slowly while calm, and stands straight while still`() {
        val art = sunken(DaySky)
        val still = art.weeds(art.frame(0, BackdropMotion.Still)).map { it.picture }
        minutes.step(SKY_EVERY).forEach { step ->
            assertEquals(still, art.weeds(art.frame(step, BackdropMotion.Still)).map { it.picture })
        }
        art.weedLooks.forEachIndexed { i, looks ->
            assertTrue(still[i] === looks[looks.size / 2])
            val seen = minutes.map { looks.indexOf(art.weeds(art.frame(it, BackdropMotion.Calm))[i].picture) }
            assertTrue(seen.toSet().size >= 3, "seaweed $i: $seen")
            seen.zipWithNext().forEach { (a, b) -> assertTrue(abs(a - b) <= 1, "seaweed $i: $a to $b") }
            assertTrue(seen.zipWithNext().count { (a, b) -> a != b } < minutes.count() / STEPS_A_SECOND, "seaweed $i")
        }
    }

    @Test
    fun `nothing moves in the sunken city's quiet bottom`() {
        listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
            val art = sunken(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            assertTrue(art.quiet <= quiet + 1, "$sky: ${art.quiet}")
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            minutes.step(3).forEach { step ->
                listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                    val shown = art.compose(art.frame(step, motion))
                    val quietPart = { picture: Picture ->
                        picture.pixels.copyOfRange(art.quiet * phone.width, picture.pixels.size)
                    }
                    assertContentEquals(quietPart(still), quietPart(shown), "$sky, $motion at $step")
                }
            }
        }
    }

    @Test
    fun `the sunken city fits any size, all of it in the lower half, still and lively`() {
        val widths = listOf(16, 30, 48, 60, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 70, 85, 104, 137, 200, 300)
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(NightSky, DaySky).forEach { sky ->
                    val art = sunken(sky, area)
                    val still = art.compose(art.frame(0, BackdropMotion.Still))
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: the sand all across, the water over it and the lantern.
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    assertTrue(art.floorTop.all { it > art.surface + 2 && it < art.quiet }, "$area")
                    if (sky == NightSky) assertTrue(SUNKEN_LAMP_ARGB in still.colors, "$area")
                    for (step in 0L until SIZE_STEPS step 5) {
                        val frame = art.frame(step, BackdropMotion.Lively)
                        frame.pictures.forEach {
                            assertTrue(it.y > height / 2, "$area at $step: a picture reaches row ${it.y}")
                        }
                        if (step % MINE_COMPOSE_EVERY == 0L) art.compose(frame)
                    }
                }
            }
        }
    }

    @Test
    fun `the sunken city's lantern is lit in the settings' swatches too, and at dusk`() {
        listOf(BackdropArea(16, 35), BackdropArea(48, 104), BackdropArea(400, 300), phone).forEach { area ->
            listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
                val art = sunken(sky, area)
                val still = art.compose(art.frame(0, BackdropMotion.Still))
                assertTrue(SUNKEN_LAMP_ARGB in still.colors, "$area, $sky")
            }
            val day = sunken(DaySky, area)
            assertFalse(SUNKEN_LAMP_ARGB in day.compose(day.frame(0, BackdropMotion.Still)).colors, "$area by day")
        }
    }

    private fun desert(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.Desert, sky, area, dithering) as Desert

    /** The desert's sun in [frame], if it is up. */
    private fun Desert.sun(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in sunLooks }

    /** The heat wavering over the desert's horizon in [frame], if any. */
    private fun Desert.shimmer(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in shimmerLooks }

    /** The wisps of sand blowing in the desert in [frame]. */
    private fun Desert.wisps(frame: BackdropFrame) = frame.pictures.filter { it.picture in sandLooks }

    /** The desert camp's flickering fire in [frame], if any. */
    private fun Desert.fire(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in campLooks }

    /** The top row of [picture] in each column, or its height where the column is empty. */
    private fun skyline(picture: Picture) =
        IntArray(picture.width) { x -> (0 until picture.height).firstOrNull { picture[x, it] != 0 } ?: picture.height }

    @Test
    fun `in the desert the sun's glare breathes slowly and the heat wavers, only while calm or lively`() {
        listOf(PixelBuddyColors.Sky, DaySky, MonoSky).forEach { sky ->
            val art = desert(sky)
            assertEquals(DESERT_GLARE_LOOKS, art.sunLooks.size, "$sky")
            assertTrue(art.shimmerLooks.isNotEmpty(), "$sky")
            // Still: the sun in its middle look, no heat.
            val middle = art.sunLooks[art.sunLooks.size / 2]
            minutes.step(SKY_EVERY).forEach { step ->
                val still = art.frame(step, BackdropMotion.Still)
                assertTrue(art.sun(still)?.picture === middle, "$sky at $step")
                assertEquals(null, art.shimmer(still), "$sky at $step")
            }
            listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                val frames = minutes.map { art.frame(it, motion) }
                // The glare swells and fades through all its looks, a look at a time and slowly, the sun staying put.
                val suns = frames.map { art.sun(it)!! }
                assertEquals(1, suns.map { it.x to it.y }.toSet().size, "$sky, $motion")
                assertTrue(suns.all { it.after == BackdropLayer.BEFORE_ALL }, "$sky, $motion: behind the dunes")
                val looks = suns.map { art.sunLooks.indexOf(it.picture) }
                assertEquals(art.sunLooks.size, looks.toSet().size, "$sky, $motion")
                looks.zipWithNext().forEach { (a, b) -> assertTrue(abs(a - b) <= 1, "$sky, $motion: $a to $b") }
                val changes = looks.zipWithNext().count { (a, b) -> a != b }
                assertTrue(changes < minutes.count() / STEPS_A_SECOND / 2, "$sky, $motion: $changes changes")
                // The heat wavers all the time, in the air just over the horizon, behind the far land.
                val heat = frames.map { art.shimmer(it)!! }
                assertTrue(heat.map { it.picture }.toSet().size >= 3, "$sky, $motion")
                heat.forEach {
                    assertEquals(BackdropLayer.BEFORE_ALL, it.after)
                    assertEquals(art.shimmerRows.first, it.y)
                    assertTrue(it.y + it.picture.height <= art.horizon, "$sky, $motion")
                }
                // Thin streaks: a few pixels of the rows, each look a little different from the last.
                art.shimmerLooks.forEach { look ->
                    val lit = look.pixels.count { it != 0 }
                    assertTrue(lit > 0 && lit < look.pixels.size * MAX_SHIMMER_SHARE, "$sky: $lit")
                }
            }
            // The sun is the brightest of the scenery's colours, and it glows: a warm light, at dusk a strong one.
            val disc = middle[middle.width / 2, middle.height / 2]
            val brightest = art.layers.flatMap { it.picture.colors }.maxOf { Color(it).luminance() }
            assertTrue(Color(disc).luminance() >= brightest - EPSILON, "$sky: ${Integer.toHexString(disc)}")
            assertTrue(red(disc) > blue(disc), "$sky: ${Integer.toHexString(disc)}")
            if (sky == PixelBuddyColors.Sky) assertTrue(saturation(disc) > GLOW_SATURATION, Integer.toHexString(disc))
        }
        // At night no sun and no heat: the sky has its own moon.
        val night = desert(NightSky)
        assertTrue(night.sunLooks.isEmpty() && night.shimmerLooks.isEmpty(), "a sun or heat at night")
        minutes.step(SKY_EVERY).forEach { step ->
            BackdropMotion.entries.forEach { motion ->
                val frame = night.frame(step, motion)
                assertEquals(null, night.sun(frame))
                assertEquals(null, night.shimmer(frame))
            }
        }
    }

    @Test
    fun `at dusk the desert's sun stands low on the horizon, half behind the far land`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            val art = desert(PixelBuddyColors.Sky, area)
            val sun = art.sun(art.frame(0, BackdropMotion.Still))!!
            val picture = sun.picture
            val middle = sun.y + picture.height / 2
            assertTrue(sun.y > area.height / 2, "$area")
            assertTrue(middle in art.horizon - picture.height / 2 until art.horizon, "$area: at $middle")
            // Big: a good share of the room under the sky, and the far land covers some of it.
            val room = art.quiet - area.height / 2 - lowered(area)
            assertTrue(picture.height * MIN_SUN_SHARE_OF_ROOM >= room, "$area: ${picture.height} of $room")
            val shown = art.compose(art.frame(0, BackdropMotion.Still))
            val all = picture.pixels.count { it != 0 }
            val seen =
                (0 until picture.height).sumOf { y ->
                    (0 until picture.width).count { x ->
                        picture[x, y] != 0 && shown[sun.x + x, sun.y + y] == picture[x, y]
                    }
                }
            assertTrue(seen in all / 4 until all * 9 / 10, "$area: $seen of $all")
        }
    }

    @Test
    fun `in the desert sand blows off the near dunes' crests, downwind, only while lively`() {
        skies.forEach { sky ->
            val art = desert(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(minutes.all { art.wisps(art.frame(it, motion)).isEmpty() }, "$sky, $motion")
            }
            val seen = minutes.map { art.wisps(art.frame(it, BackdropMotion.Lively)) }
            assertTrue(seen.count { it.isNotEmpty() } > minutes.count() / 2, "$sky")
            assertEquals(
                art.sandLooks.size,
                seen
                    .flatten()
                    .map { it.picture }
                    .toSet()
                    .size,
                "$sky",
            )
            // Thin: one row, a few pixels; in front of the near sand, above the quiet bottom.
            seen.flatten().forEach {
                assertEquals(DESERT_NEAR, it.after)
                assertEquals(1, it.picture.height)
                assertTrue(it.picture.width <= MAX_WISP_WIDE, "$sky")
                assertTrue(it.y > phone.height / 2 && it.y < art.quiet, "$sky: at ${it.y}")
            }
            // Each comes off a crest, just over it, and streams on downwind to the right, sinking a little and
            // fading a look at a time; it goes out at its faintest, never mid-air.
            val look = { placed: PlacedPicture -> art.sandLooks.indexOf(placed.picture) }
            val follows = { earlier: PlacedPicture, later: PlacedPicture ->
                later.x - earlier.x in 0..1 && later.y - earlier.y in 0..1 && look(later) - look(earlier) in 0..1
            }
            val starts = art.crests.map { (x, y) -> x + 1 to y }
            seen.zipWithNext().forEachIndexed { step, (before, now) ->
                now.filter { new -> before.none { follows(it, new) } }.forEach {
                    assertEquals(0, look(it), "$sky at ${step + 1}: one comes from nowhere")
                    assertTrue((it.x to it.y) in starts, "$sky at ${step + 1}: one starts off a crest")
                }
                before.filter { old -> now.none { follows(old, it) } }.forEach {
                    assertEquals(art.sandLooks.size - 1, look(it), "$sky at ${step + 1}: one goes out bright")
                }
            }
            // The crests are the near dunes' tops: sand right under them, and lower on either side.
            assertTrue(art.crests.size >= 2, "$sky")
            val tops = skyline(art.nearLand)
            art.crests.forEach { (x, y) ->
                assertEquals(0, art.nearLand[x, y], "$sky")
                assertEquals(y + 1, tops[x], "$sky")
                assertTrue(tops[x - CREST_REACH] >= tops[x] && tops[x + CREST_REACH] > tops[x], "$sky: no crest at $x")
            }
        }
    }

    @Test
    fun `the desert's dunes have sharp crests, a gentle lit windward slope and a steep slip face in shadow`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
                val art = desert(sky, area)
                listOf(art.backLand to DESERT_BACK, art.midLand to DESERT_MID).forEach { (land, layer) ->
                    val tops = skyline(land)
                    val at = { x: Int -> -tops[x.mod(area.width)] }
                    // A summit: the last column of a top, nothing higher for a while either side, a fall after it.
                    val summits =
                        (0 until area.width).filter { x ->
                            (1..CREST_REACH * 2).all { at(x - it) <= at(x) && at(x + it) < at(x) } &&
                                at(x + CREST_REACH) < at(x) - 1
                        }
                    assertTrue(summits.isNotEmpty(), "$area, $sky, layer $layer: no crests")
                    summits.forEach { x ->
                        val windward = at(x) - at(x - CREST_REACH)
                        val lee = at(x) - at(x + CREST_REACH)
                        assertTrue(lee > windward, "$area, $sky, layer $layer: at $x, $windward and $lee")
                    }
                }
                // The near dunes likewise, at the crests the sand blows off; lit on their windward side, in shadow on
                // their slip face, a few rows down.
                val tops = skyline(art.nearLand)
                art.crests.forEach { (x, y) ->
                    val windward = tops[x - CREST_REACH] - tops[x]
                    val lee = tops[x + CREST_REACH] - tops[x]
                    assertTrue(lee > windward && windward >= 0, "$area, $sky: near crest at $x, $windward and $lee")
                    val lit = Color(art.nearLand[x - LIT_SIDE, y + SHADE_DOWN]).luminance()
                    val shade = Color(art.nearLand[x + 1, y + SHADE_DOWN]).luminance()
                    assertTrue(lit > shade, "$area, $sky: near crest at $x, lit $lit and shade $shade")
                }
            }
        }
    }

    @Test
    fun `the desert's pyramids stand far off in a group, each with a lit face and one in shadow, behind a ridge`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104), BackdropArea(16, 35))
            .forEach { area ->
                skies.forEach { sky ->
                    val art = desert(sky, area)
                    val room = art.quiet - area.height / 2
                    val small = area == BackdropArea(16, 35)
                    // Three of different sizes, two on the smallest preview.
                    assertEquals(if (small) 2 else 3, art.pyramids.size, "$area")
                    assertEquals(
                        art.pyramids.size,
                        art.pyramids
                            .map { it.height }
                            .toSet()
                            .size,
                        "$area",
                    )
                    val colors = art.pyramids.flatMap { it.colors }.toSet()
                    art.pyramids.forEachIndexed { i, pyramid ->
                        val (px, py) = art.pyramidsAt[i]
                        // Small and far: well under the room and the width.
                        assertTrue(pyramid.height <= max(3f, room * MAX_PYRAMID_SHARE), "$area: ${pyramid.height}")
                        assertTrue(pyramid.width <= max(5f, area.width * MAX_PYRAMID_WIDE), "$area: ${pyramid.width}")
                        // Standing just behind the horizon, on the far plain.
                        assertTrue(py + pyramid.height - 1 in art.horizon..art.horizon + 2, "$area, pyramid $i")
                        for (x in px until px + pyramid.width) {
                            assertTrue(art.farLand[x, py + pyramid.height] != 0, "$area, $sky: floats at $x")
                        }
                        // A lit face on the left and a face in shadow on the right, every row from the third down.
                        if (pyramid.height >= 3) {
                            for (r in 2 until pyramid.height) {
                                val row = (0 until pyramid.width).map { pyramid[it, r] }.filter { it != 0 }
                                val left = Color(row.first()).luminance()
                                val right = Color(row.last()).luminance()
                                assertTrue(left > right, "$area, $sky, pyramid $i, row $r: $left and $right")
                            }
                        }
                    }
                    // In the far land; none of their stone in the rows of dunes before them.
                    listOf(DESERT_BACK, DESERT_MID, DESERT_NEAR).forEach { layer ->
                        assertTrue(
                            art.layers[layer]
                                .picture.colors
                                .none { it in colors },
                            "$area, $sky, layer $layer",
                        )
                    }
                    // Partly behind the ridge in front: of the biggest's stones some are hidden, most show.
                    val big = art.pyramids.indices.maxBy { art.pyramids[it].height }
                    val (bx, by) = art.pyramidsAt[big]
                    val pyramid = art.pyramids[big]
                    val all = pyramid.pixels.count { it != 0 }
                    val shown =
                        (0 until pyramid.height).sumOf { y ->
                            (0 until pyramid.width).count { x ->
                                pyramid[x, y] != 0 && art.farLand[bx + x, by + y] == pyramid[x, y]
                            }
                        }
                    assertTrue(shown in all / 2..all, "$area, $sky: $shown of $all show")
                    if (!small) assertTrue(shown < all, "$area, $sky: the biggest stands on the ridge")
                    // The rows of dunes before them never rise over more than their feet, in any column.
                    val feet = art.pyramidsAt.indices.minOf { art.pyramidsAt[it].second + art.pyramids[it].height / 2 }
                    listOf(art.backLand, art.midLand, art.nearLand).forEach { land ->
                        assertTrue(skyline(land).all { it > feet }, "$area, $sky")
                    }
                    // Hazed: their faces closer in light than the near sand's sun and shadow.
                    val range = { all: Collection<Int> ->
                        all.maxOf { Color(it).luminance() } - all.minOf { Color(it).luminance() }
                    }
                    val near = art.layers[DESERT_NEAR].picture.colors
                    assertTrue(range(colors) < range(near), "$area, $sky: ${range(colors)}, ${range(near)}")
                }
            }
    }

    @Test
    fun `the desert lies back, the far rows palest and lowest in contrast, only the sun and the fire glowing`() {
        skies.forEach { sky ->
            val art = desert(sky)
            val scenery = art.layers.flatMap { layer -> layer.picture.pixels.filter { it != 0 } }
            val all = scenery.map(::saturation).average()
            assertTrue(all < DESERT_SATURATION, "$sky: $all")
            val fire =
                setOf(DESERT_LAMP_ARGB) + art.campLooks.flatMap { it.colors } +
                    listOf(art.campAt!!.let { (x, y) -> art.farLand[x, y - 1] })
            val layer = { index: Int ->
                art.layers[index]
                    .picture.pixels
                    .filter { it != 0 && it !in fire }
            }
            // The far rows the palest: lighter than the middle row and, while the sun is up, greyer than the near sand
            // (at night the distance takes the sky's blue).
            val light = { index: Int -> layer(index).map { Color(it).luminance() }.average() }
            val (far, back, mid) = (0 until 3).map(light)
            assertTrue(far > mid && back > mid, "$sky: $far, $back, $mid")
            val colour = { index: Int -> layer(index).map(::saturation).average() }
            val near = colour(DESERT_NEAR)
            if (sky != NightSky) {
                assertTrue(colour(DESERT_FAR) < near && colour(DESERT_BACK) < near, "$sky: greyer far off")
            }
            // The far rows the lowest in contrast, the near sand the highest.
            val spread = { index: Int ->
                val lights = layer(index).map { Color(it).luminance() }
                val mean = lights.average()
                lights.map { abs(it - mean) }.average()
            }
            val (farSpread, backSpread, midSpread, nearSpread) = (0 until 4).map(spread)
            assertTrue(
                backSpread < midSpread && midSpread < nearSpread && farSpread < nearSpread,
                "$sky: $farSpread, $backSpread, $midSpread, $nearSpread",
            )
            val farSaturation = (layer(DESERT_FAR) + layer(DESERT_BACK)).map(::saturation).average()
            assertTrue(farSaturation < DESERT_FAR_SATURATION, "$sky: the far rows at $farSaturation")
            // Few colours, and only a few pixels glow.
            val shown = art.compose(art.frame(0, BackdropMotion.Still))
            assertTrue(shown.colors.size <= MAX_DESERT_COLOURS, "$sky: ${shown.colors.size}")
            val pixels = scenery.size
            assertTrue(scenery.count { saturation(it) > GLOW_SATURATION } < pixels * MAX_DESERT_GLOWING, "$sky")
            // Low: the far horizon is well down the screen, a wide sky over it.
            assertTrue(art.horizon > phone.height * MIN_HORIZON, "$sky: ${art.horizon}")
        }
    }

    @Test
    fun `nothing in the desert floats, the camp's fire sits on the sand at a pyramid's foot`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104), BackdropArea(16, 35))
            .forEach { area ->
                val art = desert(NightSky, area)
                // Every piece of every layer hangs together with the sand at the bottom.
                listOf(art.farLand, art.backLand, art.midLand, art.nearLand).forEachIndexed { index, land ->
                    val seen = BooleanArray(area.width * area.height)
                    val stack = ArrayDeque<Int>()
                    for (x in 0 until area.width) {
                        val i = (area.height - 1) * area.width + x
                        assertTrue(land.pixels[i] != 0, "$area, layer $index: no sand at the bottom of $x")
                        seen[i] = true
                        stack.add(i)
                    }
                    while (stack.isNotEmpty()) {
                        val i = stack.removeLast()
                        val x = i % area.width
                        val y = i / area.width
                        listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { (nx, ny) ->
                            val j = ny * area.width + nx
                            if (nx in 0 until area.width && ny in 0 until area.height && !seen[j] &&
                                land[nx, ny] != 0
                            ) {
                                seen[j] = true
                                stack.add(j)
                            }
                        }
                    }
                    land.pixels.indices.forEach { i ->
                        if (land.pixels[i] != 0) {
                            assertTrue(seen[i], "$area, layer $index: floats at ${i % area.width}, ${i / area.width}")
                        }
                    }
                }
                // The fire: on the sand, just left of the nearest pyramid, and nowhere else.
                val (fireX, fireY) = art.campAt!!
                val lit =
                    (0 until area.height)
                        .flatMap { y -> (0 until area.width).map { it to y } }
                        .filter { (x, y) -> art.farLand[x, y] == DESERT_LAMP_ARGB }
                assertEquals(listOf(fireX to fireY), lit, "$area")
                assertTrue(art.farLand[fireX, fireY + 1] != 0, "$area: the fire floats")
                // Just beside a pyramid's foot: right of the one furthest right, or else left of the nearest.
                val feet =
                    art.pyramids.indices.flatMap { i ->
                        val left = art.pyramidsAt[i].first
                        listOf(left - fireX, fireX - (left + art.pyramids[i].width - 1))
                    }
                assertTrue(feet.any { it in 1..CAMP_REACH }, "$area: the fire at $fireX")
                assertTrue(fireY in art.horizon - CAMP_REACH..art.horizon + 1, "$area: the fire at row $fireY")
            }
    }

    @Test
    fun `the desert camp's tent and fire keep clear of the sun's disc and glow, on every screen`() {
        val widths = listOf(16, 30, 48, 60, 90, 137, 170, 200, 297, 400)
        val heights = listOf(35, 60, 104, 137, 200, 297, 300)
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(PixelBuddyColors.Sky, DaySky).forEach { sky ->
                    val art = desert(sky, area)
                    val fire = art.campAt
                    if (fire == null) {
                        assertTrue(art.campColumns.isEmpty(), "$area")
                    } else {
                        assertTrue(fire.first in art.campColumns, "$area")
                    }
                    // Only where the sun leaves no room at all is there no camp: a phone's and a tablet's have one.
                    if (width >= 48 && height >= 104) assertTrue(fire != null, "$area")
                    assertTrue(art.campColumns.none { it in art.sunColumns }, "$area: ${art.campColumns}")
                    assertTrue(art.campColumns.first >= 0 && art.campColumns.last < width, "$area")
                    // The sun, where it shows, is no wider than its columns.
                    art.sunLooks.forEach { look ->
                        assertTrue(art.sunAt.first >= art.sunColumns.first, "$area")
                        assertTrue(art.sunAt.first + look.width - 1 <= art.sunColumns.last, "$area")
                    }
                }
            }
        }
        // At dusk on a phone none of the tent's or the fire's pixels lies in the sun's picture.
        val art = desert()
        val still = art.frame(0, BackdropMotion.Calm)
        val sun = still.pictures.first { it.picture in art.sunLooks }
        val camp = art.campColumns
        assertTrue(camp.first > sun.x + sun.picture.width || camp.last < sun.x, "$camp")
    }

    @Test
    fun `the desert camp's fire flickers softly at dusk and at night while calm, and is out by day`() {
        listOf(PixelBuddyColors.Sky, NightSky).forEach { sky ->
            val art = desert(sky)
            assertTrue(minutes.all { art.fire(art.frame(it, BackdropMotion.Still)) == null }, "$sky")
            listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                val looks = minutes.map { art.campLooks.indexOf(art.fire(art.frame(it, motion))!!.picture) }
                assertEquals(art.campLooks.size, looks.toSet().size, "$sky, $motion")
                // Mostly at its brightest, which is how it stands still.
                assertTrue(looks.count { it == art.campLooks.size - 1 } > minutes.count() * 2 / 3, "$sky, $motion")
            }
            // It lies right over the fire, over the far land, under the rows of dunes before it.
            val placed = art.fire(art.frame(0, BackdropMotion.Calm))!!
            assertEquals(art.campAt, placed.x to placed.y)
            assertEquals(DESERT_FAR, placed.after)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            assertEquals(DESERT_LAMP_ARGB, still[placed.x, placed.y], "$sky")
        }
        val day = desert(DaySky)
        assertTrue(day.campLooks.isEmpty())
        assertFalse(DESERT_LAMP_ARGB in day.compose(day.frame(0, BackdropMotion.Calm)).colors)
    }

    @Test
    fun `nothing moves in the desert's quiet bottom`() {
        listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
            val art = desert(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            assertTrue(art.quiet <= quiet + 1, "$sky: ${art.quiet}")
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            val quietPart = { picture: Picture ->
                picture.pixels.copyOfRange(art.quiet * phone.width, picture.pixels.size)
            }
            minutes.step(3).forEach { step ->
                listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                    val shown = art.compose(art.frame(step, motion))
                    assertContentEquals(quietPart(still), quietPart(shown), "$sky, $motion at $step")
                }
            }
        }
    }

    @Test
    fun `the desert fits any size, all of it in the lower half, still and lively`() {
        val widths = listOf(16, 30, 48, 60, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 70, 85, 104, 137, 200, 300)
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(NightSky, DaySky, PixelBuddyColors.Sky).forEach { sky ->
                    val art = desert(sky, area)
                    val still = art.compose(art.frame(0, BackdropMotion.Still))
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: sand all across the bottom, the horizon over the ground.
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    assertTrue(art.horizon < art.ground && art.ground < art.quiet, "$area")
                    // The fire burns at night, wherever the sun leaves room for the camp.
                    if (sky == NightSky && art.campAt != null) assertTrue(DESERT_LAMP_ARGB in still.colors, "$area")
                    for (step in 0L until SIZE_STEPS step 5) {
                        val frame = art.frame(step, BackdropMotion.Lively)
                        frame.pictures.forEach {
                            assertTrue(it.y > height / 2, "$area at $step: a picture reaches row ${it.y}")
                        }
                        if (step % MINE_COMPOSE_EVERY == 0L) art.compose(frame)
                    }
                }
            }
        }
    }

    /** The desert's worm and the trail it leaves in [frame]. */
    private fun Desert.worm(frame: BackdropFrame) =
        frame.pictures.filter { it.picture in wormLooks || it.picture in trailLooks }

    @Test
    fun `in the lively desert a worm now and then arcs out of the far sand, never while calm or still`() {
        skies.forEach { sky ->
            val art = desert(sky)
            assertEquals(WORM_LOOKS, art.wormLooks.size, "$sky")
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(minutes.all { art.worm(art.frame(it, motion)).isEmpty() }, "$sky, $motion")
            }
            val seen = minutes.map { art.worm(art.frame(it, BackdropMotion.Lively)) }
            val out = seen.map { placed -> placed.any { it.picture in art.wormLooks } }
            // A rare event: out for a few seconds at a time, with half a minute to a minute between.
            assertTrue(out.any { it } && out.count { it } < minutes.count() / WORM_RARE, "$sky: ${out.count { it }}")
            val starts = out.indices.filter { out[it] && (it == 0 || !out[it - 1]) }
            val ends = out.indices.filter { out[it] && (it == out.size - 1 || !out[it + 1]) }
            assertTrue(starts.size >= 2, "$sky: ${starts.size} times")
            starts.zip(ends).forEach { (from, to) ->
                assertTrue(to - from + 1 in WORM_FEW_SECONDS, "$sky: out from $from to $to")
            }
            starts.zipWithNext().forEach { (a, b) -> assertTrue(b - a in WORM_BETWEEN, "$sky: at $a and $b") }
            // It rises a look at a time and sinks again, and its humps stay two or three.
            val looks = seen.map { placed -> placed.firstOrNull { it.picture in art.wormLooks }?.picture }
            looks.map { it?.let(art.wormLooks::indexOf) }.zipWithNext().forEach { (a, b) ->
                if (a != null && b != null) assertTrue(b - a in 0..1, "$sky: $a to $b")
            }
            val highest = art.wormLooks[art.wormLooks.size / 2]
            val columns = (0 until highest.width).map { x -> (0 until highest.height).any { highest[x, it] != 0 } }
            val humps = columns.indices.count { columns[it] && (it == 0 || !columns[it - 1]) }
            assertTrue(humps in 2..3, "$sky: $humps humps")
        }
        // Tiny previews have none.
        val tiny = desert(area = BackdropArea(16, 35))
        assertTrue(tiny.wormLooks.isEmpty())
        assertTrue(minutes.all { tiny.worm(tiny.frame(it, BackdropMotion.Lively)).isEmpty() })
    }

    @Test
    fun `the desert's worm stays far off in the sand, clear of the pyramids and the camp, and muted`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            skies.forEach { sky ->
                val art = desert(sky, area)
                val placed = minutes.flatMap { art.worm(art.frame(it, BackdropMotion.Lively)) }
                // A short landscape screen has no room for it; a phone and a tablet have.
                if (area == BackdropArea(297, 137) && art.wormLooks.isEmpty()) return@forEach
                assertTrue(placed.isNotEmpty(), "$area, $sky")
                // Behind the near dunes: over the far row of dunes, under the middle row, which hides its lower body.
                assertTrue(placed.all { it.after == DESERT_BACK }, "$area, $sky")
                val pyramids =
                    art.pyramids.indices.map { i ->
                        val (px, py) = art.pyramidsAt[i]
                        Rect(px, py, art.pyramids[i].width, art.pyramids[i].height)
                    }
                val (fireX, fireY) = art.campAt!!
                val camp = Rect(fireX - CAMP_WIDE, fireY - CAMP_TALL, CAMP_WIDE * 2, CAMP_TALL + 1)
                placed.forEach {
                    val box = Rect(it.x, it.y, it.picture.width, it.picture.height)
                    // In the dune band: under the horizon, over the near dunes' feet, just over the row it rises from.
                    assertTrue(it.y > art.horizon + 2, "$area, $sky: at row ${it.y}")
                    assertEquals(art.wormBase, it.y + it.picture.height, "$area, $sky")
                    assertTrue(art.wormBase < art.ground, "$area, $sky")
                    assertTrue(it.x >= 0 && it.x + it.picture.width <= area.width, "$area, $sky: at ${it.x}")
                    (pyramids + camp).forEach { other -> assertFalse(box.meets(other), "$area, $sky: over $other") }
                }
                // Under the worm the sand it comes up from.
                val highest = art.wormLooks[WORM_LOOKS / 2]
                val out =
                    minutes.first { step ->
                        art.frame(step, BackdropMotion.Lively).pictures.any { it.picture === highest }
                    }
                val shown = art.compose(art.frame(out, BackdropMotion.Lively))
                assertTrue((0 until area.width).all { shown[it, art.wormBase] != 0 }, "$area, $sky")
                // Muted: as dark as text needs, no brighter than the far sand, little colour.
                val colors = (art.wormLooks + art.trailLooks).flatMap { it.colors }.toSet()
                val far =
                    art.layers[DESERT_BACK]
                        .picture.colors
                        .maxOf { Color(it).luminance() }
                colors.forEach {
                    assertTrue(Color(it).luminance() <= TEXT_SAFE + EPSILON, "$area, $sky")
                    assertTrue(Color(it).luminance() <= far + EPSILON, "$area, $sky: brighter than the sand")
                    assertTrue(saturation(it) < DESERT_FAR_SATURATION, "$area, $sky: ${Integer.toHexString(it)}")
                }
            }
        }
    }

    /** A box of [width] × [height] with its top left corner at [x], [y]. */
    private data class Rect(
        val x: Int,
        val y: Int,
        val width: Int,
        val height: Int,
    ) {
        fun meets(other: Rect) =
            x < other.x + other.width && other.x < x + width && y < other.y + other.height && other.y < y + height
    }

    @Test
    fun `the desert camp's fire is lit in the settings' swatches too, and at dusk`() {
        listOf(BackdropArea(16, 35), BackdropArea(48, 104), BackdropArea(400, 300), phone).forEach { area ->
            listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
                val art = desert(sky, area)
                assertTrue(DESERT_LAMP_ARGB in art.compose(art.frame(0, BackdropMotion.Still)).colors, "$area, $sky")
            }
            val day = desert(DaySky, area)
            assertFalse(DESERT_LAMP_ARGB in day.compose(day.frame(0, BackdropMotion.Still)).colors, "$area by day")
        }
    }

    private fun highway(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.SynthwaveHighway, sky, area, dithering) as SynthwaveHighway

    /** The highway's sun in [frame], if it is up. */
    private fun SynthwaveHighway.sun(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in sunLooks }

    /** The highway's ground with the grid's rows and the road's dashes in [frame]. */
    private fun SynthwaveHighway.ground(frame: BackdropFrame) = frame.pictures.first { it.picture in groundLooks }

    /** A car's tail lights on the highway in [frame]. */
    private fun SynthwaveHighway.lights(frame: BackdropFrame) = frame.pictures.filter { it.picture in lightLooks }

    /** An oncoming car's headlights on the highway in [frame]. */
    private fun SynthwaveHighway.headlights(frame: BackdropFrame) = frame.pictures.filter { it.picture in headLooks }

    /** The rows of [look] with a grid row in them, outside the road, from the horizon down. */
    private fun SynthwaveHighway.gridRows(look: Picture) = (0 until look.height).filter { look[0, it] != 0 }

    /** The rows of [look] with a dash of the road's middle in them. */
    private fun SynthwaveHighway.dashRows(look: Picture) = (0 until look.height).filter { look[vanish, it] != 0 }

    @Test
    fun `on the highway the grid's rows and the road's dashes run towards you while calm, round without a seam`() {
        skies.forEach { sky ->
            val art = highway(sky)
            // Still: the first look, all the time.
            minutes.step(SKY_EVERY).forEach { step ->
                val ground = art.ground(art.frame(step, BackdropMotion.Still))
                assertTrue(ground.picture === art.groundLooks[0], "$sky at $step")
                assertEquals(0 to art.horizon, ground.x to ground.y)
                assertEquals(SYNTH_NEAR, ground.after)
            }
            listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                // All the looks, one after the other, the last leading into the first again; slowly.
                val looks = minutes.map { art.groundLooks.indexOf(art.ground(art.frame(it, motion)).picture) }
                assertEquals(art.groundLooks.size, looks.toSet().size, "$sky, $motion")
                looks.zipWithNext().forEach { (a, b) ->
                    assertTrue(b == a || b == (a + 1) % art.groundLooks.size, "$sky, $motion: $a to $b")
                }
                val changes = looks.zipWithNext().count { (a, b) -> a != b }
                assertTrue(changes <= minutes.count() / 2, "$sky, $motion: $changes changes")
            }
            // From one look to the next, and from the last to the first, every row of the grid and every dash in the
            // nearer half of the ground comes a little nearer, never further off: towards you.
            val looks = art.groundLooks
            looks.indices.forEach { i ->
                val now = looks[i]
                val next = looks[(i + 1) % looks.size]
                listOf(art.gridRows(now) to art.gridRows(next), art.dashRows(now) to art.dashRows(next))
                    .forEach { (before, after) ->
                        assertTrue(before != after, "$sky: look $i doesn't move")
                        after.filter { it > now.height / 2 }.forEach { row ->
                            assertTrue(before.any { row - it in 0..MAX_ROW_STEP }, "$sky: look $i, row $row")
                        }
                    }
            }
            // The grid's rows closer and closer towards the horizon; all of them over the quiet bottom.
            val rows = art.gridRows(looks[0])
            assertTrue(rows.size >= MIN_GRID_ROWS, "$sky: ${rows.size} rows")
            val gaps = rows.zipWithNext { a, b -> b - a }
            gaps.zipWithNext().forEach { (far, near) -> assertTrue(far <= near + 1, "$sky: $gaps") }
            looks.forEach { assertTrue(art.horizon + it.height <= art.quiet) }
        }
    }

    @Test
    fun `the highway's road and grid run to one vanishing point on the horizon, under the sun`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
                val art = highway(sky, area, dithering = false)
                val land = art.nearLand
                // The ground and all on it mirror each other about the vanishing column, the rows of the grid and the
                // dashes too (but for the dithering's pattern, left out here).
                val pictures = listOf(land to art.horizon) + art.groundLooks.map { it to 0 }
                pictures.forEach { (picture, from) ->
                    for (y in from until picture.height) {
                        for (o in 1..minOf(art.vanish, area.width - 1 - art.vanish)) {
                            assertEquals(picture[art.vanish - o, y], picture[art.vanish + o, y], "$area at $o, $y")
                        }
                    }
                }
                // The road widens evenly downwards from a point on the horizon.
                val widths = (art.horizon + 1 until area.height).map { art.roadHalf(it - art.horizon) }
                assertEquals(0, art.roadHalf(0))
                widths.zipWithNext().forEach { (a, b) -> assertTrue(b - a in 0..1, "$area: $widths") }
                assertTrue(widths.last() >= 2, "$area")
                // Every line of the grid runs to the vanishing point: where a row has a run of the grid's pixels, how
                // far out its middle lies for how far down the row is, is the same for many rows, one value a line.
                val grid = art.gridTones.filter { it != 0 }.toSet()
                val slopes =
                    (art.horizon + MIN_LINE_DOWN until art.quiet)
                        .flatMap { y ->
                            val d = (y - art.horizon).toFloat()
                            (art.vanish until area.width)
                                .filter { land[it, y] in grid && land[it - 1, y] !in grid }
                                .map { x ->
                                    val run = (x until area.width).takeWhile { land[it, y] in grid }
                                    ((run.first() + run.last()) / 2f - art.vanish) / d to y
                                }
                        }.sortedBy { it.first }
                val lines = mutableListOf(mutableListOf<Pair<Float, Int>>())
                slopes.forEach { s ->
                    val last = lines.last().lastOrNull()
                    if (last != null && s.first - last.first > LINE_GAP) lines += mutableListOf<Pair<Float, Int>>()
                    lines.last() += s
                }
                val deep = art.quiet - art.horizon >= MIN_LINE_DOWN * 2
                if (deep) assertTrue(lines.size >= 2, "$area, $sky: ${lines.size} lines")
                lines.filter { deep && it.isNotEmpty() }.forEach { line ->
                    assertTrue(line.map { it.second }.toSet().size >= MIN_LINE_ROWS, "$area, $sky: a stray line $line")
                }
                // The sun stands right over the vanishing point, its foot on the horizon.
                art.sun(art.frame(0, BackdropMotion.Still))?.let { sun ->
                    assertEquals(art.vanish, sun.x + sun.picture.width / 2, "$area")
                    assertEquals(art.horizon, sun.y + sun.picture.height, "$area")
                }
            }
        }
    }

    @Test
    fun `the highway's sun is a big half disc, warm at its top, magenta at its foot, cut by widening gaps`() {
        listOf(PixelBuddyColors.Sky, DaySky, MonoSky).forEach { sky ->
            val art = highway(sky)
            assertEquals(1, art.sunLooks.size, "$sky")
            val sun = art.sunLooks.single()
            // It stays put whatever moves, behind the ridges.
            BackdropMotion.entries.forEach { motion ->
                val placed = minutes.step(SKY_EVERY).map { art.sun(art.frame(it, motion))!! }
                assertEquals(1, placed.map { it.x to it.y }.toSet().size, "$sky, $motion")
                assertTrue(placed.all { it.after == SYNTH_FAR && it.picture === sun }, "$sky, $motion")
                // Its glow round it, behind the far ridge, right where it is.
                val glows =
                    minutes.step(SKY_EVERY).map { step ->
                        art.frame(step, motion).pictures.single { it.picture in art.sunGlowLooks }
                    }
                assertTrue(
                    glows.all {
                        it.after == BackdropLayer.BEFORE_ALL && it.x == placed[0].x &&
                            it.y == placed[0].y
                    },
                )
            }
            // Big: a good share of the width; a half disc, wider than tall.
            assertTrue(sun.width >= phone.width / SUN_WIDTH_SHARE, "$sky: ${sun.width}")
            assertTrue(sun.height < sun.width, "$sky")
            // Down its middle: warm yellow at the top, magenta at the foot; the gaps only in its lower half, wider
            // further down.
            val middle = sun.width / 2
            val column = (0 until sun.height).map { sun[middle, it] }
            val disc = column.indexOfFirst { it != 0 && column.drop(column.indexOf(it)).take(3).all { c -> c != 0 } }
            val topColor = column[disc + 1]
            val footColor = column.last { it != 0 }
            assertTrue(
                red(topColor) > blue(topColor) && green(topColor) > blue(topColor),
                Integer.toHexString(topColor),
            )
            assertTrue(blue(footColor) > blue(topColor) && green(footColor) < green(topColor), "$sky")
            val gaps = (disc until sun.height).filter { column[it] == 0 }
            assertTrue(gaps.size >= MIN_SUN_GAPS, "$sky: $gaps")
            assertTrue(gaps.all { it > disc + (sun.height - disc) / 3 }, "$sky: $gaps")
            val runs = mutableListOf<Int>()
            gaps.forEachIndexed { i, row -> if (i > 0 && gaps[i - 1] == row - 1) runs[runs.size - 1]++ else runs += 1 }
            runs.zipWithNext().forEach { (a, b) -> assertTrue(b >= a, "$sky: $runs") }
            assertTrue(runs.last() > runs.first(), "$sky: $runs")
            // A gap runs right across the disc, the sky showing through.
            gaps.forEach { row ->
                assertTrue((middle - sun.width / 4..middle + sun.width / 4).all { sun[it, row] == 0 }, "$sky at $row")
            }
            // Partly behind the ridges: most of it shows, not all.
            val placed = art.sun(art.frame(0, BackdropMotion.Still))!!
            val shown = art.compose(art.frame(0, BackdropMotion.Still))
            val all = sun.pixels.count { it != 0 }
            val seen =
                (0 until sun.height).sumOf { y ->
                    (0 until sun.width).count { x -> sun[x, y] != 0 && shown[placed.x + x, placed.y + y] == sun[x, y] }
                }
            assertTrue(seen in all / 2 until all, "$sky: $seen of $all")
        }
        // By day it is paler than at dusk.
        val dusk = highway().sunLooks.single()
        val day = highway(DaySky).sunLooks.single()
        val colour = { p: Picture ->
            p.pixels
                .filter { it != 0 }
                .map(::saturation)
                .average()
        }
        assertTrue(colour(day) < colour(dusk), "${colour(day)} and ${colour(dusk)}")
        // At night no sun: the sky has its own moon.
        val night = highway(NightSky)
        assertTrue(night.sunLooks.isEmpty())
        BackdropMotion.entries.forEach { assertEquals(null, night.sun(night.frame(0, it))) }
    }

    @Test
    fun `on the highway a car's tail lights pass now and then and recede into the distance, only while lively`() {
        skies.forEach { sky ->
            val art = highway(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(minutes.all { art.lights(art.frame(it, motion)).isEmpty() }, "$sky, $motion")
            }
            val seen = (0L until CAR_STEPS).map { art.lights(art.frame(it, BackdropMotion.Lively)) }
            val shown = seen.count { it.isNotEmpty() }
            assertTrue(shown in CAR_STEPS / 10 until CAR_STEPS * 7 / 10, "$sky: $shown")
            seen.flatten().forEach {
                // Small red lights on the road, under the palms, over the quiet bottom.
                assertEquals(SYNTH_NEAR, it.after)
                assertTrue(it.picture.width <= 2 && it.picture.height == 1, "$sky")
                val argb = it.picture[0, 0]
                assertTrue(red(argb) > green(argb) * 2 && red(argb) > blue(argb) * 2, Integer.toHexString(argb))
                assertTrue(it.y > art.horizon && it.y < art.quiet, "$sky: at ${it.y}")
                val d = it.y - art.horizon
                assertTrue(abs(it.x - art.vanish) <= art.roadHalf(d) + 1, "$sky: off the road at ${it.x}, ${it.y}")
            }
            // Each pass: a pair of lights, right of the middle, drawing together and up towards the horizon.
            var pass = mutableListOf<List<PlacedPicture>>()
            val passes = mutableListOf<List<List<PlacedPicture>>>()
            seen.forEach { lights ->
                if (lights.isEmpty()) {
                    if (pass.isNotEmpty()) passes += pass
                    pass = mutableListOf()
                } else {
                    pass += lights
                }
            }
            assertTrue(passes.size >= 2, "$sky: ${passes.size} passes")
            passes.forEach { frames ->
                val rows = frames.map { it.first().y }
                // How far apart, between their inner edges.
                val apart =
                    frames.map { lights ->
                        if (lights.size == 1) 0 else lights[1].x - lights[0].x - lights[0].picture.width
                    }
                assertTrue(frames.first().size == 2 && apart.first() >= MIN_LIGHTS_APART, "$sky: $apart")
                rows.zipWithNext().forEach { (a, b) -> assertTrue(b <= a, "$sky: $rows") }
                apart.zipWithNext().forEach { (a, b) -> assertTrue(b <= a, "$sky: $apart") }
                assertTrue(rows.last() - art.horizon <= CAR_GONE_ROWS, "$sky: gone at ${rows.last()}")
                assertTrue(frames.all { lights -> lights.all { it.y == lights[0].y } }, "$sky: level")
                assertTrue(frames.all { lights -> lights.sumOf { it.x } >= art.vanish * lights.size }, "$sky: lane")
            }
        }
    }

    @Test
    fun `on the highway an oncoming car's headlights come up the left lane now and then, only while lively`() {
        skies.forEach { sky ->
            val art = highway(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(minutes.all { art.headlights(art.frame(it, motion)).isEmpty() }, "$sky, $motion")
            }
            val seen = (0L until CAR_STEPS).map { art.headlights(art.frame(it, BackdropMotion.Lively)) }
            val shown = seen.count { it.isNotEmpty() }
            assertTrue(shown in CAR_STEPS / 10 until CAR_STEPS * 7 / 10, "$sky: $shown")
            seen.flatten().forEach {
                // Small pale lights on the road, under the palms, over the quiet bottom.
                assertEquals(SYNTH_NEAR, it.after)
                assertTrue(it.picture.width <= 2 && it.picture.height == 1, "$sky")
                val argb = it.picture[0, 0]
                assertTrue(blue(argb) * 2 > red(argb) && green(argb) * 2 > red(argb), Integer.toHexString(argb))
                assertTrue(it.y > art.horizon && it.y < art.quiet, "$sky: at ${it.y}")
                val d = it.y - art.horizon
                assertTrue(abs(it.x - art.vanish) <= art.roadHalf(d) + 1, "$sky: off the road at ${it.x}, ${it.y}")
            }
            // Each pass: one dim light far off, then a pair left of the middle, parting and coming down towards us.
            var pass = mutableListOf<List<PlacedPicture>>()
            val passes = mutableListOf<List<List<PlacedPicture>>>()
            seen.forEach { lights ->
                if (lights.isEmpty()) {
                    if (pass.isNotEmpty()) passes += pass
                    pass = mutableListOf()
                } else {
                    pass += lights
                }
            }
            assertTrue(passes.size >= 2, "$sky: ${passes.size} passes")
            passes.forEach { frames ->
                val rows = frames.map { it.first().y }
                val apart =
                    frames.map { lights ->
                        if (lights.size == 1) 0 else lights[1].x - lights[0].x - lights[0].picture.width
                    }
                assertTrue(rows.first() - art.horizon <= CAR_GONE_ROWS, "$sky: comes at ${rows.first()}")
                assertTrue(frames.last().size == 2 && apart.last() >= MIN_LIGHTS_APART, "$sky: $apart")
                rows.zipWithNext().forEach { (a, b) -> assertTrue(b >= a, "$sky: $rows") }
                apart.zipWithNext().forEach { (a, b) -> assertTrue(b >= a, "$sky: $apart") }
                assertTrue(frames.all { lights -> lights.all { it.y == lights[0].y } }, "$sky: level")
                assertTrue(frames.all { lights -> lights.sumOf { it.x } <= art.vanish * lights.size }, "$sky: lane")
            }
        }
    }

    @Test
    fun `the highway's mountains are uneven ridges, the far one paler, the near one rimmed, low round the road`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            skies.forEach { sky ->
                val art = highway(sky, area)
                listOf(art.farTall to true, art.nearTall to false).forEach { (tall, round) ->
                    val at = { x: Int -> if (round) tall[x.mod(area.width)] else tall[x.coerceIn(0, area.width - 1)] }
                    // Summits: higher than all within a few columns either side.
                    val summits =
                        (0 until area.width).filter { x ->
                            (1..RIDGE_REACH).all { at(x - it) < at(x) && at(x + it) <= at(x) }
                        }
                    assertTrue(summits.size >= MIN_SUMMITS, "$area, $sky: ${summits.size} summits")
                    // Of uneven heights, unevenly spaced: no row of pyramids.
                    assertTrue(summits.map { at(it) }.toSet().size >= MIN_SUMMITS - 1, "$area, $sky")
                    val spacings = summits.zipWithNext { a, b -> b - a }.toSet()
                    assertTrue(spacings.size >= 2, "$area, $sky: $spacings")
                    // Low round the road, high to either side.
                    val middle = at(art.vanish)
                    assertTrue(middle * 2 < tall.max(), "$area, $sky: $middle of ${tall.max()}")
                }
                // The near ridge lower than the far one, standing in front of it on the horizon.
                assertTrue(art.nearTall.max() < art.farTall.max(), "$area")
                // The far one paler, the near one darker with its crest a thin glowing line.
                val light = { picture: Picture, tall: IntArray ->
                    (0 until area.width)
                        .filter { tall[it] > 2 }
                        .map { Color(picture[it, art.horizon - 1]).luminance() }
                        .average()
                }
                assertTrue(light(art.farLand, art.farTall) > light(art.nearLand, art.nearTall), "$area, $sky")
                (0 until area.width).filter { art.nearTall[it] > 0 }.forEach { x ->
                    assertEquals(art.nearRim, art.nearLand[x, art.horizon - art.nearTall[x]], "$area, $sky at $x")
                }
                val rim = Color(art.nearRim).luminance()
                assertTrue(rim > light(art.nearLand, art.nearTall), "$area, $sky")
                assertTrue(art.horizon - art.farTall.max() > area.height / 2, "$area")
            }
        }
    }

    @Test
    fun `the highway's far ridge never hides the sun`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137)).forEach { area ->
            listOf(PixelBuddyColors.Sky, DaySky, MonoSky).forEach { sky ->
                val art = highway(sky, area)
                val sun = art.sunLooks.single()
                val (sx, sy) = art.sunAt
                // Each pixel of the disc and its bars shows, but where the near ridge or a palm stands in front of it.
                minutes.step(SHAFT_EVERY).forEach { step ->
                    val frame = art.frame(step, BackdropMotion.Lively)
                    val shown = art.compose(frame)
                    for (y in 0 until sun.height) {
                        for (x in 0 until sun.width) {
                            if (sun[x, y] == 0) continue
                            val (wx, wy) = sx + x to sy + y
                            val inFront = art.nearLand[wx, wy] != 0 || art.palmLand[wx, wy] != 0
                            assertTrue(
                                inFront || shown[wx, wy] == sun[x, y],
                                "$area, $sky at $step: hidden at $wx, $wy",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `the highway's palms line the road, a few a side, smaller further off, full-crowned dark silhouettes`() {
        listOf(phone, BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(48, 104)).forEach { area ->
            listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
                val art = highway(sky, area)
                // Two or three on either side of the road.
                val sides = art.palmFeet.groupBy { it.first > art.vanish }
                assertEquals(setOf(false, true), sides.keys, "$area")
                sides.values.forEach { assertTrue(it.size in 2..MAX_PALMS_A_SIDE, "$area: ${it.size} a side") }
                art.palms.forEachIndexed { i, palm ->
                    val (fx, fy) = art.palmFeet[i]
                    val (px, py) = art.palmsAt[i]
                    val d = fy - art.horizon
                    // Its foot on the ground, its lowest pixel, over the quiet bottom.
                    assertTrue(fy in art.horizon + 1 until art.quiet, "$area, palm $i at $fy")
                    assertEquals(fy, py + palm.height - 1, "$area, palm $i")
                    assertTrue(palm[fx - px, palm.height - 1] != 0, "$area, palm $i: no foot")
                    assertTrue(art.nearLand[fx, fy + 1] != 0, "$area, palm $i floats")
                    // Just off the road's edge, as far out as the others for how far off it is: they line the road,
                    // receding to the vanishing point.
                    val off = abs(fx - art.vanish) - art.roadHalf(d)
                    assertTrue(off in 1..max(2, d * ROADSIDE / 100), "$area, palm $i: $off off the road")
                    val slope = abs(fx - art.vanish).toFloat() / d
                    val (nx, ny) = art.palmFeet.last()
                    val line = abs(nx - art.vanish).toFloat() / (ny - art.horizon)
                    assertTrue(abs(slope - line) * d <= 1.5f, "$area, palm $i out of line: $slope, not $line")
                    // One dark silhouette and a rim at most, all of a piece, darker than the sky behind its crown.
                    assertTrue(palm.colors.size <= 2, "$area, palm $i: ${palm.colors.size} colours")
                    assertTrue(connected(palm), "$area, palm $i is in pieces")
                    // Never too big: behind the list, under the sky.
                    assertTrue(palm.height <= (art.quiet - area.height / 2) / 2, "$area, palm $i: ${palm.height}")
                    assertTrue(py > area.height / 2, "$area, palm $i")
                    if (palm.height < OUTLINED_PALM) return@forEachIndexed
                    // A palm's outline: a slim trunk, at most two pixels at its foot, alone in the lower part (the
                    // fronds droop but never reach the ground) and a full crown on top, much wider than the trunk.
                    val rowWidth = { y: Int -> (0 until palm.width).count { palm[it, y] != 0 } }
                    assertTrue(rowWidth(palm.height - 1) <= 2, "$area, palm $i: a trunk ${rowWidth(palm.height - 1)}")
                    for (y in palm.height * 3 / 5 until palm.height) {
                        assertTrue(rowWidth(y) <= 2, "$area, palm $i: something by the trunk at row $y")
                    }
                    val crown = (0 until palm.height / 3).maxOf(rowWidth)
                    assertTrue(crown >= palm.height * CROWN_SHARE / 100, "$area, palm $i: a crown $crown wide")
                    // Full, feathered fronds: the crown's rows are mostly filled, not a few thin lines.
                    val crownRows = (0 until palm.height / 3)
                    val filled = crownRows.sumOf(rowWidth)
                    assertTrue(filled >= crownRows.count() * crown / 3, "$area, palm $i: a thin crown")
                }
                // The further off (the higher its foot), the smaller.
                val byRow = art.palms.indices.sortedBy { art.palmFeet[it].second }
                byRow.zipWithNext().forEach { (far, near) ->
                    assertTrue(art.palms[far].height <= art.palms[near].height, "$area, $sky")
                }
                assertTrue(art.palms[byRow.first()].height < art.palms[byRow.last()].height, "$area")
            }
        }
    }

    /** Whether all of [picture]'s pixels hang together, a pixel touching the next one at least at a corner. */
    private fun connected(picture: Picture): Boolean {
        val all = picture.pixels.indices.filter { picture.pixels[it] != 0 }
        if (all.isEmpty()) return true
        val seen = mutableSetOf(all.first())
        val stack = ArrayDeque(listOf(all.first()))
        while (stack.isNotEmpty()) {
            val i = stack.removeLast()
            val x = i % picture.width
            val y = i / picture.width
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val nx = x + dx
                    val ny = y + dy
                    val j = ny * picture.width + nx
                    if (picture[nx, ny] != 0 && seen.add(j)) stack.add(j)
                }
            }
        }
        return seen.size == all.size
    }

    @Test
    fun `the highway lies back behind the list, muted, low and calm, only its neon, sun and lights glowing`() {
        skies.forEach { sky ->
            val art = highway(sky)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            val scenery = art.layers.flatMap { layer -> layer.picture.pixels.filter { it != 0 } }
            val all = scenery.map(::saturation).average()
            assertTrue(all < SYNTH_SATURATION, "$sky: $all")
            assertTrue(still.colors.size <= MAX_SYNTH_COLOURS, "$sky: ${still.colors.size}")
            // The grid restrained: its lines cover not a third of the ground, and are no brighter than the sun.
            val grid = art.gridTones.filter { it != 0 }
            val gridPixels = still.pixels.count { it in grid }
            val ground = (art.horizon until art.quiet).sumOf { y -> (0 until phone.width).count { still[it, y] != 0 } }
            assertTrue(gridPixels < ground * MAX_GRID_SHARE, "$sky: $gridPixels of $ground")
            art.sunLooks.firstOrNull()?.let { sun ->
                val brightest = sun.pixels.filter { it != 0 }.maxOf { Color(it).luminance() }
                assertTrue(grid.all { Color(it).luminance() <= brightest }, "$sky")
            }
            // Low: the horizon well down the screen, a wide sky over it.
            assertTrue(art.horizon > phone.height * MIN_HORIZON, "$sky: ${art.horizon}")
        }
        // At night the grid is dimmer than at dusk.
        val light = { sky: List<Color> -> highway(sky).gridTones.last().let { Color(it).luminance() } }
        assertTrue(
            light(NightSky) < light(PixelBuddyColors.Sky),
            "${light(NightSky)} and ${light(PixelBuddyColors.Sky)}",
        )
    }

    @Test
    fun `nothing moves in the highway's quiet bottom`() {
        listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
            val art = highway(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            assertTrue(art.quiet <= quiet + 1, "$sky: ${art.quiet}")
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            val quietPart = { picture: Picture ->
                picture.pixels.copyOfRange(art.quiet * phone.width, picture.pixels.size)
            }
            // Plain ground: no grid there, only the road's darker band.
            assertTrue(quietPart(still).toSet().size <= QUIET_COLOURS, "$sky")
            minutes.step(3).forEach { step ->
                listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                    val shown = art.compose(art.frame(step, motion))
                    assertContentEquals(quietPart(still), quietPart(shown), "$sky, $motion at $step")
                }
            }
        }
    }

    @Test
    fun `the highway fits any size, all of it in the lower half, still and lively`() {
        val widths = listOf(16, 30, 48, 60, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 70, 85, 104, 137, 200, 300)
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(NightSky, DaySky, PixelBuddyColors.Sky).forEach { sky ->
                    val art = highway(sky, area)
                    val still = art.compose(art.frame(0, BackdropMotion.Still))
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: ground all across the bottom, the horizon over the quiet bottom.
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    assertTrue(art.horizon < art.quiet, "$area")
                    for (step in 0L until SIZE_STEPS step 5) {
                        val frame = art.frame(step, BackdropMotion.Lively)
                        frame.pictures.forEach {
                            assertTrue(it.y > height / 2, "$area at $step: a picture reaches row ${it.y}")
                        }
                        if (step % MINE_COMPOSE_EVERY == 0L) art.compose(frame)
                    }
                }
            }
        }
    }

    @Test
    fun `the highway's dashes are lit at dusk and at night, in the settings' swatches too, and painted by day`() {
        listOf(BackdropArea(48, 104), BackdropArea(400, 300), phone).forEach { area ->
            listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
                val art = highway(sky, area)
                assertTrue(SYNTH_LAMP_ARGB in art.compose(art.frame(0, BackdropMotion.Still)).colors, "$area, $sky")
            }
            val day = highway(DaySky, area)
            assertFalse(SYNTH_LAMP_ARGB in day.compose(day.frame(0, BackdropMotion.Still)).colors, "$area by day")
        }
    }

    private fun space(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.Space, sky, area, dithering) as Space

    /** The drifting middle and near stars in [frame]. */
    private fun Space.starLayers(frame: BackdropFrame) =
        frame.pictures.filter { it.picture === midStars || it.picture === nearStars }

    /** The planet's turning face in [frame], if it turns. */
    private fun Space.face(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in faceLooks }

    /** The asteroids in [frame]. */
    private fun Space.rocks(frame: BackdropFrame) = frame.pictures.filter { it.picture in rockLooks }

    /** The saucer in [frame], if it is crossing. */
    private fun Space.saucer(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in saucerLooks }

    /** The shooting stars in [frame]. */
    private fun Space.shootingStars(frame: BackdropFrame) = frame.pictures.filter { it.picture in shootLooks }

    /** The middle of [picture]'s pixels that [which] picks: its column and row. */
    private fun middleOf(
        picture: Picture,
        which: (Int) -> Boolean,
    ): Pair<Double, Double> {
        val at = picture.pixels.indices.filter { picture.pixels[it] != 0 && which(picture.pixels[it]) }
        return at.map { it % picture.width }.average() to at.map { it / picture.width }.average()
    }

    @Test
    fun `in space the middle and near stars drift left while calm, the near ones faster, round the width`() {
        skies.forEach { sky ->
            val art = space(sky)
            // Still: where they stand, one picture each.
            minutes.step(SKY_EVERY).forEach { step ->
                val stars = art.starLayers(art.frame(step, BackdropMotion.Still))
                assertEquals(listOf(0, 0), stars.map { it.x }, "$sky at $step")
            }
            listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                val shifts = { stars: Picture ->
                    minutes.map { step ->
                        val placed = art.starLayers(art.frame(step, motion)).filter { it.picture === stars }
                        // Two copies side by side while drifted, so the layer covers the width all the time.
                        if (placed.size == 2) assertEquals(placed[0].x - phone.width, placed[1].x, "$sky, $motion")
                        assertTrue(placed.all { it.after == SPACE_STARS && it.y == art.starTop })
                        placed[0].x
                    }
                }
                val mid = shifts(art.midStars)
                val near = shifts(art.nearStars)
                listOf(mid, near).forEach { xs ->
                    // A pixel to the left at a time, round the width.
                    xs.zipWithNext().forEach { (a, b) ->
                        assertTrue(b == a || b == (a - 1).mod(phone.width), "$sky, $motion: $a to $b")
                    }
                }
                val moves = { xs: List<Int> -> xs.zipWithNext().count { (a, b) -> a != b } }
                assertTrue(moves(near) > moves(mid) && moves(mid) > 0, "$sky, $motion: ${moves(near)}, ${moves(mid)}")
                assertTrue(moves(near) < minutes.count() / MIN_STAR_STEPS, "$sky, $motion: ${moves(near)}")
            }
            assertTrue(listOf(art.farStars, art.midStars, art.nearStars).all { it.width == phone.width })
        }
    }

    @Test
    fun `space's far stars drift only while lively, slowest, and the nebula and the planet stay put`() {
        val art = space(NightSky)
        val drifts = art.layers.map { it.drift }
        assertEquals(listOf(0, drifts[SPACE_STARS], 0), drifts)
        assertTrue(art.layers[SPACE_STARS].picture === art.farStars)
        listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
            assertTrue(minutes.all { step -> art.frame(step, motion).shifts.all { it == 0 } }, "$motion")
        }
        val far = minutes.map { art.frame(it, BackdropMotion.Lively).shifts[SPACE_STARS] }
        val mid =
            minutes.map { step ->
                art.starLayers(art.frame(step, BackdropMotion.Lively)).first { it.picture === art.midStars }.x
            }
        val moves = { xs: List<Int> -> xs.zipWithNext().count { (a, b) -> a != b } }
        assertTrue(moves(far) in 1 until moves(mid), "${moves(far)}, ${moves(mid)}")
    }

    @Test
    fun `space's stars thin out upwards and stay over the quiet bottom, most at night, few or none by day`() {
        val counts =
            listOf(NightSky, PixelBuddyColors.Sky, DaySky).associateWith { sky ->
                val art = space(sky)
                val layers = listOf(art.farStars, art.midStars, art.nearStars)
                layers.forEach { stars -> assertTrue(art.starTop + stars.height <= art.quiet, "$sky") }
                val rows = { from: Float, to: Float ->
                    layers.sumOf { stars ->
                        val first = (stars.height * from).toInt()
                        val last = (stars.height * to).toInt()
                        (first until last).sumOf { y -> (0 until stars.width).count { stars[it, y] != 0 } }
                    }
                }
                val upper = rows(0f, THIRD)
                val lower = rows(2 * THIRD, 1f)
                if (sky != DaySky) assertTrue(upper * 2 < lower, "$sky: $upper over $lower")
                layers.sumOf { stars -> stars.pixels.count { it != 0 } }
            }
        assertTrue(counts.getValue(NightSky) > counts.getValue(PixelBuddyColors.Sky), "$counts")
        assertTrue(counts.getValue(DaySky) * DAY_FEWER < counts.getValue(NightSky), "$counts")
        // Every star shows: lighter than what lies around it.
        listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val art = space(sky)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            art.nearStars.pixels.indices
                .filter { art.nearStars.pixels[it] != 0 }
                .forEach { i ->
                    val x = i % phone.width
                    val y = i / phone.width + art.starTop
                    if (still[x, y] != art.nearStars.pixels[i]) return@forEach
                    val star = Color(still[x, y]).luminance()
                    val around = Color(art.backdrop[x, y - 1].takeIf { it != 0 } ?: still[x, y]).luminance()
                    assertTrue(star >= around - STAR_SLACK, "$sky: a star at $x, $y")
                }
        }
    }

    @Test
    fun `a few of space's stars twinkle while calm, only now and then, and stand steady while still`() {
        listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val art = space(sky)
            assertTrue(art.twinkles.size in 1..MAX_TWINKLES, "$sky: ${art.twinkles.size}")
            val looks = { motion: BackdropMotion ->
                minutes.map { step ->
                    art.frame(step, motion).pictures.mapNotNull { placed ->
                        art.twinkleLooks
                            .flatten()
                            .indexOfFirst { it === placed.picture }
                            .takeIf { it >= 0 }
                    }
                }
            }
            assertTrue(looks(BackdropMotion.Still).flatten().all { it % 3 == 1 }, "$sky")
            val calm = looks(BackdropMotion.Calm).flatten()
            assertEquals(setOf(0, 1, 2), calm.map { it % 3 }.toSet(), "$sky")
            assertTrue(calm.count { it % 3 != 1 } < calm.size / 4, "$sky: twinkles too often")
            // Small: a pixel, or a cross of five.
            art.twinkleLooks.flatten().forEach { assertTrue(it.width <= 3 && it.height <= 3) }
        }
    }

    @Test
    fun `space's planet turns slowly while calm, round and round without a seam, and stands still while still`() {
        listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
            val art = space(sky)
            assertTrue(minutes.all { art.face(art.frame(it, BackdropMotion.Still)) == null }, "$sky")
            listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                val looks = minutes.map { art.faceLooks.indexOf(art.face(art.frame(it, motion))!!.picture) }
                looks.zipWithNext().forEach { (a, b) ->
                    assertTrue(b == a || b == (a + 1) % art.faceLooks.size, "$sky, $motion: $a to $b")
                }
                // Slowly: a look every two seconds or so, the whole turn in a few minutes.
                val changes = looks.zipWithNext().count { (a, b) -> a != b }
                assertTrue(changes in 1..minutes.count() / MIN_TURN_STEPS, "$sky, $motion: $changes")
                val placed = art.face(art.frame(0, motion))!!
                assertEquals(art.faceAt, placed.x to placed.y)
                assertEquals(SPACE_PLANET, placed.after)
            }
            // Each look moves on a little from the one before, the first from the last as well.
            val faces = art.faceLooks
            val changed =
                faces.indices.map { i ->
                    val a = faces[i].pixels
                    val b = faces[(i + 1) % faces.size].pixels
                    a.indices.count { a[it] != b[it] }.toFloat() / a.count { it != 0 }
                }
            assertTrue(changed.all { it > 0f && it < MAX_TURN_CHANGE }, "$sky: ${changed.max()}")
            // Still, the planet shows its first look.
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            val (left, top) = art.faceAt
            faces[0].pixels.indices.filter { faces[0].pixels[it] != 0 }.forEach { i ->
                assertEquals(faces[0].pixels[i], still[left + i % faces[0].width, top + i / faces[0].width], "$sky")
            }
            // It turns in its light only: its night side, its ring and the sky round it stay as they are.
            val night = art.planetTones[0][0]
            assertTrue(faces.all { face -> face.pixels.none { it == night || it in art.ringTones } }, "$sky")
        }
    }

    @Test
    fun `space's planet is lit from the upper left, banded, and stands big and low on the right`() {
        skies.forEach { sky ->
            val art = space(sky)
            val land = art.planetLand
            val r = art.radius
            val disc =
                Picture(land.width, land.height).also { out ->
                    for (y in art.planetY - r..art.planetY + r) {
                        for (x in art.planetX - r..art.planetX + r) {
                            val dx = x - art.planetX
                            val dy = y - art.planetY
                            if (dx * dx + dy * dy <= r * r && land[x, y] !in art.ringTones) out[x, y] = land[x, y]
                        }
                    }
                }
            val lit = art.planetTones.map { it[it.size - 1] }.toSet()
            val (litX, litY) = middleOf(disc) { it in lit }
            val (darkX, darkY) = middleOf(disc) { it == art.planetTones[0][0] }
            assertTrue(litX < art.planetX && litY < art.planetY, "$sky: lit at $litX, $litY")
            assertTrue(darkX > art.planetX && darkY > litY, "$sky: dark at $darkX, $darkY")
            // Bands: the lit side has belts as well as light zones, and the spot shows on some looks.
            val shown = disc.colors
            assertTrue(art.planetTones[0][3] in shown && art.planetTones[1][3] in shown, "$sky")
            assertTrue(art.faceLooks.any { face -> face.colors.any { c -> art.planetTones[2].contains(c) } }, "$sky")
            assertTrue(
                art.planetTones
                    .flatMap { it.toList() }
                    .toSet()
                    .size <= MAX_PLANET_COLOURS,
            )
            // Big and low on the right of the screen, all of it over the quiet bottom.
            assertTrue(art.radius * 2 >= phone.width * PLANET_WIDTH_SHARE, "$sky: ${art.radius}")
            assertTrue(art.planetX > phone.width / 2 && art.planetY > phone.height * PLANET_LOW, "$sky")
            assertTrue(art.planetY + art.radius < art.quiet, "$sky")
        }
    }

    @Test
    fun `space's ring passes behind the planet at the back and in front at the front, the planet's shadow on it`() {
        skies.forEach { sky ->
            val art = space(sky)
            val land = art.planetLand
            val r = art.radius
            val ring = { x: Int, y: Int -> land[x, y] in art.ringTones }
            val inDisc = { x: Int, y: Int ->
                val dx = x - art.planetX
                val dy = y - art.planetY
                dx * dx + dy * dy <= (r - 1) * (r - 1)
            }
            val cells = (0 until phone.height).flatMap { y -> (0 until phone.width).map { it to y } }
            val ringed = cells.filter { (x, y) -> ring(x, y) }
            // Over the planet only its front, the lower half; out beside it its back too, higher up.
            val over = ringed.filter { (x, y) -> inDisc(x, y) }
            assertTrue(over.isNotEmpty() && over.all { (_, y) -> y > art.planetY }, "$sky: the ring over the planet")
            val beside = ringed.filter { (x, y) -> !inDisc(x, y) }
            assertTrue(beside.any { (x, _) -> x < art.planetX - r * 3 / 2 }, "$sky: no ring left of the planet")
            assertTrue(beside.any { (x, _) -> x > art.planetX + r + 1 }, "$sky: no ring right of the planet")
            assertTrue(beside.any { (_, y) -> y < art.planetY - r / 4 }, "$sky: no ring at the back")
            // Tilted: its left end higher than its right.
            val left = ringed.minBy { it.first }
            val right = beside.filter { it.first in art.planetX + r..art.planetX + r * 3 / 2 }.map { it.second }
            assertTrue(left.second < right.average(), "$sky: $left and ${right.average()}")
            // The planet's shadow lies on the ring away from the light: right of the planet, where it passes behind.
            val shade = art.ringTones.filterIndexed { i, _ -> i % 2 == 1 }.toSet()
            val shaded = ringed.filter { (x, y) -> land[x, y] in shade }
            assertTrue(shaded.isNotEmpty() && shaded.all { (x, _) -> x > art.planetX }, "$sky: ${shaded.size}")
            assertTrue(ringed.size > shaded.size * SHADOW_SHARE, "$sky")
        }
    }

    @Test
    fun `space's asteroids are small lumpy rocks lit from the upper left, the far ones smaller, dimmer and slower`() {
        skies.forEach { sky ->
            val art = space(sky)
            val looks = art.rockLooks
            assertTrue(looks.size in MIN_ROCKS..MAX_ROCKS, "$sky: ${looks.size}")
            val sizes = looks.map { look -> look.pixels.count { it != 0 } }
            sizes.zipWithNext().forEach { (near, far) -> assertTrue(near > far, "$sky: $sizes") }
            assertTrue(art.rocksSlow.zipWithNext().all { (a, b) -> a < b }, "${art.rocksSlow}")
            assertEquals(listOf(true, true, false, false), art.rocksNear)
            val light = { look: Picture ->
                look.pixels
                    .filter { it != 0 }
                    .map { Color(it).luminance() }
                    .average()
            }
            assertTrue(light(looks.first()) > light(looks.last()), "$sky: the far rocks are no dimmer")
            looks.forEach { look ->
                assertTrue(look.width <= MAX_ROCK_WIDE && look.height <= MAX_ROCK_WIDE, "$sky")
                // Lumpy, not round: its edge lies at uneven distances from its middle.
                val (mx, my) = middleOf(look) { true }
                val edge =
                    look.pixels.indices.filter { i ->
                        val x = i % look.width
                        val y = i / look.width
                        look.pixels[i] != 0 &&
                            listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (a, b) -> look[a, b] == 0 }
                    }
                val reach =
                    edge.map { i ->
                        val dx = i % look.width - mx
                        val dy = i / look.width - my
                        kotlin.math.sqrt(dx * dx + dy * dy)
                    }
                if (look.width >= LUMPY_FROM) assertTrue(reach.max() > reach.min() * LUMPY, "$sky: round")
                // Lit up left, dark down right.
                val brightest = look.colors.maxBy { Color(it).luminance() }
                val darkest = look.colors.minBy { Color(it).luminance() }
                val (litX, litY) = middleOf(look) { it == brightest }
                val (darkX, darkY) = middleOf(look) { it == darkest }
                assertTrue(litX < darkX && litY < darkY, "$sky: lit at $litX, $litY, dark at $darkX, $darkY")
                assertTrue(look.colors.size in 3..ROCK_COLOURS, "$sky")
            }
            // The near ones in front of the planet, the far ones behind it; they drift while calm, never while still.
            minutes.step(SKY_EVERY).forEach { step ->
                listOf(BackdropMotion.Still, BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                    val rocks = art.rocks(art.frame(step, motion))
                    assertEquals(looks.size, rocks.size)
                    rocks.forEach { placed ->
                        val near = art.rocksNear[looks.indexOf(placed.picture)]
                        assertEquals(if (near) SPACE_PLANET else SPACE_STARS, placed.after, "$sky")
                        assertTrue(placed.y > art.top && placed.y + placed.picture.height <= art.quiet, "$sky")
                    }
                }
            }
            val xs = { motion: BackdropMotion -> minutes.map { art.rocks(art.frame(it, motion)).map { r -> r.x } } }
            assertEquals(1, xs(BackdropMotion.Still).toSet().size)
            val calm = xs(BackdropMotion.Calm)
            calm.zipWithNext().forEach { (a, b) ->
                a.indices.forEach { i -> assertTrue(b[i] == a[i] || b[i] == a[i] - 1 || b[i] > a[i] + 2, "$sky") }
            }
            assertTrue(calm.toSet().size > MIN_ROCK_MOVES, "$sky")
        }
        assertTrue(space(area = BackdropArea(16, 35)).rockLooks.isEmpty())
    }

    @Test
    fun `in lively space a small saucer crosses above the planet now and then, never while calm or still`() {
        skies.forEach { sky ->
            val art = space(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(minutes.all { art.saucer(art.frame(it, motion)) == null }, "$sky, $motion")
            }
            val steps = 0L until SAUCER_STEPS
            val seen = steps.map { art.saucer(art.frame(it, BackdropMotion.Lively)) }
            val out = seen.map { it != null }
            assertTrue(out.count { it } < steps.count() / 2, "$sky: out ${out.count { it }}")
            val starts = out.indices.filter { out[it] && (it == 0 || !out[it - 1]) }
            assertTrue(starts.size >= MIN_SAUCERS, "$sky: ${starts.size}")
            // About every 40 to 70 seconds.
            starts.zipWithNext().forEach { (a, b) -> assertTrue(b - a in SAUCER_BETWEEN, "$sky: at $a and $b") }
            // Small and muted, its beacon blinking, high over the planet and its ring, in front of everything.
            val ringTop = (0 until phone.height).first { y -> (0 until phone.width).any { art.planetLand[it, y] != 0 } }
            art.saucerLooks.forEach { look ->
                assertTrue(look.width <= MAX_SAUCER_WIDE && look.height <= MAX_SAUCER_TALL, "$sky")
                val colourful = look.colors.count { saturation(it) > GLOW_SATURATION }
                assertTrue(colourful <= 1, "$sky: $colourful colourful colours")
            }
            assertEquals(
                2,
                seen
                    .filterNotNull()
                    .map { it.picture }
                    .toSet()
                    .size,
                "$sky: no blinking",
            )
            seen.filterNotNull().forEach {
                assertTrue(it.y > art.top && it.y + it.picture.height < ringTop, "$sky: at ${it.y}")
                assertEquals(SPACE_PLANET, it.after)
            }
            // Across the whole screen, a pixel a step, one way.
            starts.filter { it + phone.width * 2 < steps.count() }.forEach { start ->
                val pass = seen.drop(start).takeWhile { it != null }.map { it!!.x }
                assertTrue(pass.zipWithNext().all { (a, b) -> abs(b - a) == 1 }, "$sky")
                assertTrue(
                    pass
                        .zipWithNext()
                        .map { (a, b) -> b - a }
                        .toSet()
                        .size == 1,
                    "$sky",
                )
                assertTrue(listOf(pass.first(), pass.last()).sorted().let { (a, b) -> a < 0 && b >= phone.width - 1 })
            }
        }
        assertTrue(space(area = BackdropArea(16, 35)).saucerLooks.isEmpty())
    }

    @Test
    fun `in lively space a shooting star streaks down now and then, rarely and briefly, never by day`() {
        listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val art = space(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(minutes.all { art.shootingStars(art.frame(it, motion)).isEmpty() }, "$sky, $motion")
            }
            val steps = 0L until SHOOT_STEPS
            val seen = steps.map { art.shootingStars(art.frame(it, BackdropMotion.Lively)) }
            val out = seen.map { it.isNotEmpty() }
            assertTrue(out.count { it } in 1 until steps.count() / SHOOT_RARE, "$sky: ${out.count { it }}")
            val starts = out.indices.filter { out[it] && (it == 0 || !out[it - 1]) }
            assertTrue(starts.size >= MIN_SHOOTS, "$sky: ${starts.size}")
            starts.filter { it + MAX_SHOOT_STEPS * 2 < steps.count() }.forEach { start ->
                val streak = seen.drop(start).takeWhile { it.isNotEmpty() }.map { it.single() }
                assertTrue(streak.size <= MAX_SHOOT_STEPS, "$sky: ${streak.size} steps")
                // Down to the left, flaring up and fading out, behind the planet, high in the room.
                streak.zipWithNext().forEach { (a, b) -> assertTrue(b.x < a.x && b.y > a.y, "$sky") }
                assertEquals(0, art.shootLooks.indexOf(streak.first().picture))
                assertEquals(art.shootLooks.size - 1, art.shootLooks.indexOf(streak.last().picture))
                streak.forEach {
                    assertEquals(SPACE_STARS, it.after)
                    assertTrue(it.y > art.top && it.y + it.picture.height < art.planetY, "$sky")
                }
            }
            art.shootLooks.forEach { assertTrue(it.width <= MAX_SHOOT_WIDE && it.height <= MAX_SHOOT_WIDE / 2) }
        }
        val day = space(DaySky)
        assertTrue(day.shootLooks.isEmpty())
        assertTrue((0L until SHOOT_STEPS).all { day.shootingStars(day.frame(it, BackdropMotion.Lively)).isEmpty() })
    }

    @Test
    fun `space lies back behind the list, muted, in few colours, the sky showing through its haze`() {
        skies.forEach { sky ->
            val art = space(sky)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            // Its planet and rocks muted; the haze takes the sky's own colour.
            val scenery = (listOf(art.planetLand) + art.rockLooks).flatMap { it.pixels.filter { c -> c != 0 } }
            val all = scenery.map(::saturation).average()
            assertTrue(all < SPACE_SATURATION, "$sky: $all")
            assertTrue(still.colors.size <= MAX_SPACE_COLOURS, "$sky: ${still.colors.size}")
            // The upper part of the room mostly bare sky, hardly anything at its top.
            val room = art.quiet - art.top
            val share = { from: Int, to: Int ->
                val cells = (from until to).sumOf { y -> (0 until phone.width).count { still[it, y] != 0 } }
                cells.toFloat() / ((to - from) * phone.width)
            }
            val topShare = share(art.top, art.top + room / 8)
            assertTrue(topShare < MAX_TOP_SHARE, "$sky: $topShare")
            assertTrue(share(art.top, art.top + room / 2) < MAX_UPPER_SHARE, "$sky")
            // The haze lies over the sky as a veil: dithered into it, so the sky shows between its pixels.
            val haze = art.backdrop
            val rows = (art.top until art.quiet).filter { y -> (0 until phone.width).any { haze[it, y] != 0 } }
            assertTrue(rows.any { y -> (0 until phone.width).count { haze[it, y] == 0 } > phone.width / 4 }, "$sky")
        }
        // By day the planet is pale, hazed into the sky: less contrast than at night.
        val spread = { sky: List<Color> ->
            val art = space(sky)
            val lights =
                art.planetLand.pixels
                    .filter { it != 0 }
                    .map { Color(it).luminance() }
            lights.max() - lights.min()
        }
        assertTrue(spread(DaySky) < spread(NightSky), "${spread(DaySky)} and ${spread(NightSky)}")
    }

    @Test
    fun `nothing moves in space's quiet bottom, the deep dust fills it`() {
        listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
            val art = space(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            assertTrue(art.quiet <= quiet + 1, "$sky: ${art.quiet}")
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            val quietPart = { picture: Picture ->
                picture.pixels.copyOfRange(art.quiet * phone.width, picture.pixels.size)
            }
            assertTrue(quietPart(still).all { it != 0 }, "$sky: the dust has gaps")
            minutes.step(3).forEach { step ->
                listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                    val shown = art.compose(art.frame(step, motion))
                    assertContentEquals(quietPart(still), quietPart(shown), "$sky, $motion at $step")
                }
            }
        }
    }

    @Test
    fun `smooth, space's haze and dust have no dithered pattern`() {
        val pattern = { dithering: Boolean ->
            val haze = space(NightSky, dithering = dithering).backdrop
            (0 until haze.height).sumOf { y ->
                (1 until haze.width - 1).count { x ->
                    haze[x, y] != 0 && haze[x - 1, y] == haze[x + 1, y] && haze[x, y] != haze[x - 1, y]
                }
            }
        }
        assertTrue(pattern(false) * DITHER_LESS < pattern(true), "${pattern(false)} and ${pattern(true)}")
    }

    @Test
    fun `space fits any size, all of it in the lower half, still and lively`() {
        val widths = listOf(16, 30, 48, 60, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 70, 85, 104, 137, 200, 300)
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(NightSky, DaySky, PixelBuddyColors.Sky).forEach { sky ->
                    val art = space(sky, area)
                    art.prepare(BackdropMotion.Lively)
                    val still = art.compose(art.frame(0, BackdropMotion.Still))
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: the dust all across the bottom, the planet over it.
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    assertTrue(art.planetLand.pixels.any { it != 0 }, "$area: no planet")
                    if (sky == NightSky) assertTrue(SPACE_LAMP_ARGB in still.colors, "$area")
                    for (step in 0L until SIZE_STEPS step 5) {
                        val frame = art.frame(step, BackdropMotion.Lively)
                        frame.pictures.forEach {
                            assertTrue(it.y > height / 2, "$area at $step: a picture reaches row ${it.y}")
                        }
                        if (step % MINE_COMPOSE_EVERY == 0L) art.compose(frame)
                    }
                }
            }
        }
    }

    @Test
    fun `space's warm star is lit in the settings' swatches too, and at dusk, never by day`() {
        listOf(BackdropArea(16, 35), BackdropArea(48, 104), BackdropArea(400, 300), phone).forEach { area ->
            listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
                val art = space(sky, area)
                val still = art.compose(art.frame(0, BackdropMotion.Still))
                assertEquals(SPACE_LAMP_ARGB, still[art.warmStar.first, art.warmStar.second], "$area, $sky")
                assertEquals(1, still.pixels.count { it == SPACE_LAMP_ARGB }, "$area, $sky")
            }
            val day = space(DaySky, area)
            assertFalse(SPACE_LAMP_ARGB in day.compose(day.frame(0, BackdropMotion.Calm)).colors, "$area by day")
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

    private fun pirate(sky: List<Color> = PixelBuddyColors.Sky) = art(BackdropWorld.PirateIsland, sky) as PirateIsland

    /** The pirate island's skiff in [frame], if it is out. */
    private fun PirateIsland.skiff(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in skiffLooks }

    /** The pirate island's three-headed monkey in [frame], if it is peeking. */
    private fun PirateIsland.monkey(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in monkeyLooks }

    @Test
    fun `very rarely, only while lively, a three-headed monkey peeks over the pirate island's hill and ducks away`() {
        skies.forEach { sky ->
            val art = pirate(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(RARE_STEPS.none { art.monkey(art.frame(it, motion)) != null }, "$sky, $motion")
            }
            val seen = RARE_STEPS.map { art.monkey(art.frame(it, BackdropMotion.Lively)) }
            val placed = seen.filterNotNull()
            // Rare: a few times in the hour, a few seconds each time.
            val visits = seen.zipWithNext().count { (a, b) -> a == null && b != null }
            assertTrue(visits in RARE_VISITS, "$visits visits")
            assertTrue(placed.size < seen.size / RARE_SHARE, "${placed.size} steps")
            // Behind the hill in front, in the lower half; up a row at a time, its heads turning each their own way.
            placed.forEach {
                assertEquals(PIRATE_CLOUDS, it.after)
                assertTrue(it.y > phone.height / 2, "at ${it.y}")
            }
            seen.zipWithNext().forEach { (a, b) -> if (a != null && b != null) assertTrue(abs(b.y - a.y) <= 1) }
            assertEquals(art.monkeyLooks.size, placed.map { it.picture }.toSet().size)
            assertEquals(1, placed.map { it.x }.toSet().size)
            // It comes up from behind the hill and ducks away behind it: its first rows hidden or only peeking out;
            // all the way up, its three heads show whole.
            val from = RARE_STEPS.first { seen[it.toInt()] != null }
            val visit = (from until RARE_STEPS.last).takeWhile { seen[it.toInt()] != null }
            val showing =
                visit.map { step ->
                    val frame = art.frame(step, BackdropMotion.Lively)
                    val shown = art.compose(frame)
                    val without =
                        art.compose(
                            BackdropFrame(frame.shifts, frame.pictures.filter { it.picture !in art.monkeyLooks }),
                        )
                    shown.pixels.indices.count { shown.pixels[it] != without.pixels[it] }
                }
            assertTrue(showing.first() <= MONKEY_PEEK, "${showing.first()} pixels")
            assertTrue(showing.max() >= MONKEY_HEADS * MONKEY_FACE, "${showing.max()} pixels")
        }
        // Not on small screens, where the hill has no bushes.
        val small = art(BackdropWorld.PirateIsland, NightSky, BackdropArea(48, 104)) as PirateIsland
        assertTrue(RARE_STEPS.none { small.monkey(small.frame(it, BackdropMotion.Lively)) != null })
    }

    @Test
    fun `the three-headed monkey has three heads, each looking its own way`() {
        val art = pirate(DaySky)
        art.monkeyLooks.forEach { look ->
            // Its heads stand apart, its outline between them, and their eyes are not all alike.
            val outline = look[0, 2]
            val fur = (0 until look.width).map { look[it, 2] != 0 && look[it, 2] != outline }
            val heads = fur.indices.count { fur[it] && (it == 0 || !fur[it - 1]) }
            assertEquals(MONKEY_HEADS, heads, "$fur")
            // Big enough to see at a glance: each head five pixels wide.
            assertTrue(fur.count { it } >= MONKEY_HEADS * 5)
        }
        assertTrue(art.monkeyLooks.zipWithNext().all { (a, b) -> !a.pixels.contentEquals(b.pixels) })
    }

    @Test
    fun `the pirate island's ripples stand still, whatever the motion`() {
        skies.forEach { sky ->
            val art = pirate(sky)
            BackdropMotion.entries.forEach { motion ->
                minutes.forEach { step ->
                    val ripples = art.frame(step, motion).pictures.single { it.picture === art.rippling }
                    assertEquals(0 to art.horizon, ripples.x to ripples.y, "$sky, $motion at $step")
                }
            }
        }
    }

    @Test
    fun `by day the sun's glitter lies on the pirate island's water as one pale path, shimmering while calm`() {
        val art = pirate(DaySky)
        val sea = art.layers[PIRATE_SEA]
        val looks = art.paths
        val left =
            art
                .frame(0, BackdropMotion.Still)
                .pictures
                .single { it.picture === looks[0] }
                .x
        assertEquals(looks.size, looks.map { it.pixels.contentHashCode() }.toSet().size, "each look its own")
        looks.forEach { look ->
            val lit = (0 until look.height).filter { y -> (0 until look.width).any { look[it, y] != 0 } }
            // Dashes on every other row, down past half the sea: one path, not scattered dots.
            assertTrue(lit.all { it % 2 == 1 }, "$lit")
            assertTrue(lit.size >= look.height / 5 && lit.last() >= look.height / 2, "$lit of ${look.height}")
            val dashes =
                lit.sumOf { y ->
                    (0 until look.width).count { x -> look[x, y] != 0 && (x == 0 || look[x - 1, y] == 0) }
                }
            assertTrue(dashes >= lit.size, "$dashes dashes on ${lit.size} rows")
            // Widening towards the shore.
            val span = { y: Int -> (0 until look.width).filter { look[it, y] != 0 }.let { it.max() - it.min() + 1 } }
            assertTrue(span(lit.last()) > span(lit.first()), "${span(lit.first())} to ${span(lit.last())}")
            // Pale daylight, a touch of blue, lighter than the sea it lies on.
            look.colors.forEach { argb ->
                assertTrue(blue(argb) >= red(argb) && red(argb) > blue(argb) * 2 / 3, Integer.toHexString(argb))
            }
            lit.forEach { y ->
                (0 until look.width).filter { look[it, y] != 0 }.forEach { x ->
                    val water = Color(sea.picture[left + x, art.horizon + y - sea.y]).luminance()
                    assertTrue(Color(look[x, y]).luminance() > water + EPSILON, "at $x, $y")
                }
            }
        }
        // Calm, it shimmers through its looks in one place; still, it keeps the first.
        val placed = minutes.map { s -> art.frame(s, BackdropMotion.Calm).pictures.single { it.picture in looks } }
        assertEquals(looks.size, placed.map { it.picture }.toSet().size)
        assertEquals(1, placed.map { it.x to it.y }.toSet().size)
        assertTrue(minutes.all { s -> art.frame(s, BackdropMotion.Still).pictures.any { it.picture === looks[0] } })
    }

    @Test
    fun `on a dark night a skiff is rowed across the pirate island's bay now and then, only while lively`() {
        val art = pirate(NightSky)
        listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
            assertTrue(minutes.all { art.skiff(art.frame(it, motion)) == null }, "$motion")
        }
        val seen = (0L until SKIFF_STEPS).map { art.skiff(art.frame(it, BackdropMotion.Lively)) }
        val placed = seen.filterNotNull()
        // Now and then: in sight a good while, out of it some of the time.
        assertTrue(placed.size in SKIFF_STEPS / 4 until SKIFF_STEPS * 9 / 10, "${placed.size}")
        // Out on the bay, under the ship on the sea, in the lower half.
        placed.forEach {
            assertEquals(PIRATE_SEA, it.after)
            assertTrue(it.y > phone.height / 2 && it.y + it.picture.height > art.horizon, "at ${it.y}")
        }
        // Slowly, a pixel a step at most, both ways; it comes in and goes out at the sides, rowing as it goes.
        seen.zipWithNext().forEach { (a, b) ->
            if (a != null && b != null) assertTrue(abs(b.x - a.x) <= 1 && a.y == b.y, "${a.x}, ${b.x}")
            if (a == null && b != null) assertTrue(b.x + b.picture.width <= 0 || b.x >= phone.width, "${b.x}")
        }
        assertTrue(placed.map { it.picture }.toSet().size >= 4, "both ways, rowing")
        // Its lantern is lit.
        val lantern = SkySprites.textSafe(Color(0xFFFFB24C)).toArgb()
        assertTrue(art.skiffLooks.all { lantern in it.colors })
        // Never by day or at dusk: the gulls fly then.
        listOf(DaySky, PixelBuddyColors.Sky).forEach { sky ->
            val lit = pirate(sky)
            assertTrue((0L until SKIFF_STEPS).all { lit.skiff(lit.frame(it, BackdropMotion.Lively)) == null }, "$sky")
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

    private fun arabian(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.ArabianNights, sky, area, dithering) as ArabianNights

    /** Arabian nights' moving pictures in [frame] that are one of [looks]. */
    private fun ArabianNights.placed(
        frame: BackdropFrame,
        looks: List<Picture>,
    ) = frame.pictures.firstOrNull { it.picture in looks }

    /** Arabian nights' flying carpet in [frame], whichever way it glides. */
    private fun ArabianNights.carpet(frame: BackdropFrame) = placed(frame, carpetLooks + carpetLooksBack)

    /** The first and last rows of [picture] with anything in them, and how many pixels each row has. */
    private fun rows(picture: Picture) =
        (0 until picture.height).map { y -> (0 until picture.width).count { picture[it, y] != 0 } }

    @Test
    fun `arabian nights stands back to front, dunes and wall, palace, city, terrace, and nothing drifts`() {
        skies.forEach { sky ->
            val art = arabian(sky)
            assertEquals(ARABIAN_LAYERS, art.layers.size, "$sky")
            assertTrue(art.layers.all { it.drift == 0 }, "$sky")
            // The wall's top under the palace's minarets and domes, the city's roofs under it, the parapet lower down.
            val first = { picture: Picture -> picture.pixels.indexOfFirst { it != 0 } / phone.width }
            val palaceTop = first(art.palace)
            assertTrue(palaceTop < art.wallTop - (art.quiet - art.top) / 4, "$sky: $palaceTop and ${art.wallTop}")
            assertTrue(art.wallTop < first(art.city) && first(art.city) < art.parapet, "$sky")
            assertTrue(art.top < art.wallTop && art.parapet < art.floor && art.floor < art.quiet, "$sky")
            // The palace stands in the middle, left of the palm; the far dunes and wall reach right across.
            assertTrue(art.palaceX in phone.width / 3..phone.width * 3 / 4, "${art.palaceX}")
            assertTrue(art.crownAt.first > phone.width * 3 / 4)
            assertTrue((0 until phone.width).all { x -> art.farLand[x, art.wallTop] != 0 }, "$sky")
            // The terrace's parapet runs right across, its coping lit: lighter than its face.
            val near = art.nearLand
            assertTrue((0 until phone.width).count { x -> near[x, art.parapet] != 0 } > phone.width * 9 / 10)
            val most = { y: Int ->
                (0 until phone.width)
                    .map { near[it, y] }
                    .groupingBy { it }
                    .eachCount()
                    .maxBy { it.value }
                    .key
            }
            val coping = most(art.parapet)
            val face = most(art.parapet + 2)
            assertTrue(Color(coping).luminance() > Color(face).luminance(), "$sky")
        }
    }

    @Test
    fun `arabian nights' great dome is an onion lit from the left, outlined on its shaded side`() {
        skies.forEach { sky ->
            val art = arabian(sky)
            val palace = art.palace
            // Down the palace's middle: the finial, the dome swelling out and drawing in again at its foot.
            val runs =
                (0 until phone.height).mapNotNull { y ->
                    if (palace[art.palaceX, y] == 0) return@mapNotNull null
                    var left = art.palaceX
                    var right = art.palaceX
                    while (palace[left - 1, y] != 0 && art.palaceX - left < DOME_REACH) left--
                    while (palace[right + 1, y] != 0 && right - art.palaceX < DOME_REACH) right++
                    Triple(y, left, right)
                }
            val widths = runs.map { it.third - it.second + 1 }
            val belly = widths.indexOf(widths.take(DOME_ROWS).max())
            assertTrue(belly > widths.size / 8, "$sky: belly at $belly")
            // Its point is narrow, its belly wide, and it narrows again below the belly: an onion, not a cone.
            assertTrue(widths.first() <= 3 && widths[belly] >= MIN_DOME_WIDE, "$sky: $widths")
            assertTrue((belly until belly + DOME_FOOT).any { widths[it] < widths[belly] }, "$sky: $widths")
            // Lit from the left: its left half lighter than its right, its right edge its darkest.
            val (y, left, right) = runs[belly]
            val light = { from: Int, to: Int -> (from..to).map { Color(palace[it, y]).luminance() }.average() }
            assertTrue(light(left, art.palaceX - 1) > light(art.palaceX + 1, right), "$sky")
            val darkest = (left..right).minOf { Color(palace[it, y]).luminance() }
            assertTrue(Color(palace[right, y]).luminance() <= darkest + EPSILON)
        }
    }

    @Test
    fun `at dusk a crescent moon and stars stand over arabian nights, by night stars only, by day neither`() {
        // At dusk a crescent, lit on its left, its middle bitten away, low over the city, clear of the minarets.
        val dusk = arabian()
        val (mx, my) = dusk.moonAt
        assertTrue(dusk.skyLand[mx - MOON_LEFT, my] != 0)
        assertEquals(0, dusk.skyLand[mx, my])
        assertTrue(my - MOON_REACH > dusk.top && my + MOON_REACH < dusk.wallTop, "$my")
        val palace = dusk.palace
        for (y in my - MOON_REACH..my + MOON_REACH) {
            for (x in mx - MOON_REACH..mx + MOON_REACH) assertEquals(0, palace[x, y], "the moon behind the palace")
        }
        // By night the moving sky shows the real moon: here only the stars, more of them than at dusk.
        val night = arabian(NightSky)
        val moonPart = { art: ArabianNights ->
            (my - MOON_REACH..my + MOON_REACH).sumOf { y ->
                (mx - MOON_REACH..mx + MOON_REACH).count { art.skyLand[it, y] != 0 }
            }
        }
        assertTrue(moonPart(night) <= 2, "${moonPart(night)}")
        val stars = { sky: List<Color> -> arabian(sky).let { it.skyLand.pixels.count { c -> c != 0 } } }
        assertTrue(stars(NightSky) > stars(PixelBuddyColors.Sky) - moonPart(dusk))
        val day = arabian(DaySky)
        assertTrue(day.skyLand.pixels.all { it == 0 })
        assertTrue(day.twinkleLooks.isEmpty())
    }

    @Test
    fun `arabian nights' stars gather low over the land and thin out upwards, few where the list is`() {
        val art = arabian(NightSky)
        val sky = art.skyLand
        val twinkles = art.twinkleLooks[0]
        val third = (art.wallTop - art.top) / 3
        val stars = { from: Int ->
            (from until from + third).sumOf { y ->
                (0 until phone.width).count { x ->
                    sky[x, y] != 0 || twinkles[x, y - art.twinkleAt] != 0
                }
            }
        }
        val high = stars(art.top)
        val middle = stars(art.top + third)
        val low = stars(art.top + 2 * third)
        assertTrue(high < middle && middle < low, "$high, $middle, $low")
        assertTrue(high * STARS_THINNER <= low, "$high, $low")
    }

    @Test
    fun `arabian nights' domes carry a gold bulb and a plain spike, nothing across it`() {
        skies.forEach { sky ->
            val art = arabian(sky)
            val palace = art.palace
            val point = art.domePoint
            // The bulb: three wide, on the two rows over the dome's point.
            for (y in point - 2 until point) {
                assertTrue((-1..1).all { palace[art.palaceX + it, y] != 0 }, "$sky: bulb at $y")
            }
            // Over it only the spike: nothing left or right of the pole, up to its tip.
            val tip = (0 until point - 2).first { palace[art.palaceX, it] != 0 }
            assertTrue(tip < point - 2, "$sky")
            for (y in tip until point - 2) {
                assertTrue(palace[art.palaceX, y] != 0, "$sky: spike at $y")
                assertEquals(0, palace[art.palaceX - 1, y], "$sky: left of the pole at $y")
                assertEquals(0, palace[art.palaceX + 1, y], "$sky: right of the pole at $y")
            }
        }
    }

    @Test
    fun `on a small screen arabian nights' lamp still stands on the parapet, but no genie comes out`() {
        val small = BackdropArea(SMALL_WIDE, SMALL_HIGH)
        listOf(NightSky, DaySky).forEach { sky ->
            val art = arabian(sky, small)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            val (lampX, lampY) = art.oilLampAt
            val lamp = art.oilLamp
            assertTrue(lamp.width < art.genieWide && lamp.pixels.count { it != 0 } >= MINI_LAMP_PIXELS, "$sky")
            for (y in 0 until lamp.height) {
                for (x in 0 until lamp.width) {
                    if (lamp[x, y] != 0) assertEquals(lamp[x, y], still[lampX + x, lampY + y], "$sky")
                }
            }
            assertTrue(lampY > small.height / 2 && lampY + lamp.height <= art.floor, "$sky")
            assertTrue(art.genieLooks.isEmpty() && art.glintLooks.isEmpty(), "$sky")
        }
    }

    @Test
    fun `arabian nights' genie rises behind all that is nearer, and none of it stands in front of the genie or lamp`() {
        val art = arabian(NightSky)
        val step =
            (0L until GENIE_STEPS).first { s ->
                art.placed(art.frame(s, BackdropMotion.Lively), art.genieLooks.takeLast(GENIE_HOVERS)) != null
            }
        val pictures = art.frame(step, BackdropMotion.Lively).pictures
        val genie = pictures.indexOfFirst { it.picture in art.genieLooks }
        val lanterns = pictures.indexOfFirst { it.picture in art.lanternLooks }
        val fringe = pictures.indexOfFirst { it.picture in art.fringeLooks }
        val smoke = pictures.indexOfFirst { it.picture in art.smokeLooks }
        // The lamp stands on the parapet, farther than the brazier, the stall and its lanterns: drawn before them.
        assertTrue(genie in 0 until minOf(lanterns, fringe, smoke), "$genie, $lanterns, $fringe, $smoke")
        assertEquals(ARABIAN_NEAR, pictures[genie].after)
        // Nothing nearer stands where the genie is but the brazier's thin smoke: no pole, lanterns or awning.
        val shown = art.compose(art.frame(step, BackdropMotion.Lively))
        val placed = pictures[genie]
        val smokePlaced = pictures[smoke]
        var covered = 0
        for (y in 0 until placed.picture.height) {
            for (x in 0 until placed.picture.width) {
                val c = placed.picture[x, y]
                val inSmoke = smokePlaced.picture[placed.x + x - smokePlaced.x, placed.y + y - smokePlaced.y] != 0
                if (c != 0 && !inSmoke) {
                    assertEquals(c, shown[placed.x + x, placed.y + y], "$x, $y")
                    covered++
                }
            }
        }
        assertTrue(covered > placed.picture.pixels.count { it != 0 } / 2)
        // The lamp, in the still picture too, shows whole: no pole in front of it.
        val still = art.compose(art.frame(0, BackdropMotion.Still))
        val (lampX, lampY) = art.oilLampAt
        for (y in 0 until art.oilLamp.height) {
            for (x in 0 until art.oilLamp.width) {
                if (art.oilLamp[x, y] != 0) assertEquals(art.oilLamp[x, y], still[lampX + x, lampY + y], "$x, $y")
            }
        }
    }

    @Test
    fun `arabian nights' stars twinkle at night while calm, now and then, and hold still while still`() {
        val art = arabian(NightSky)
        assertEquals(ARABIAN_TWINKLES, art.twinkleLooks.size)
        val look = { step: Long, motion: BackdropMotion ->
            art.twinkleLooks.indexOf(art.placed(art.frame(step, motion), art.twinkleLooks)!!.picture)
        }
        assertTrue(minutes.all { look(it, BackdropMotion.Still) == 0 })
        val calm = minutes.map { look(it, BackdropMotion.Calm) }
        assertEquals(ARABIAN_TWINKLES, calm.toSet().size)
        assertTrue(calm.count { it == 0 } > minutes.count() / 2, "${calm.count { it == 0 }}")
        assertTrue(art.placed(art.frame(0, BackdropMotion.Calm), art.twinkleLooks)!!.after == ARABIAN_SKY)
    }

    @Test
    fun `arabian nights' lanterns flicker at dusk and at night while calm, unlit and steady by day`() {
        listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val art = arabian(sky)
            val looks = art.lanternLooks
            assertEquals(ARABIAN_LANTERN_LOOKS, looks.size, "$sky")
            val placed = { step: Long, motion: BackdropMotion -> art.placed(art.frame(step, motion), looks)!! }
            assertTrue(minutes.all { placed(it, BackdropMotion.Still).picture === looks[0] }, "$sky")
            val calm = minutes.map { looks.indexOf(placed(it, BackdropMotion.Calm).picture) }
            assertEquals(looks.size, calm.toSet().size, "$sky")
            // Mostly bright, as they stand still; dimmer only for a moment now and then.
            assertTrue(calm.count { it == 0 } > minutes.count() * 2 / 3, "$sky: ${calm.count { it == 0 }}")
            // Lit as the windows are, small lanterns hanging from the awning's front, over the terrace floor.
            assertTrue(ARABIAN_LAMP_ARGB in looks[0].colors, "$sky")
            val p = placed(0, BackdropMotion.Calm)
            assertEquals(ARABIAN_NEAR, p.after)
            assertTrue(p.y + p.picture.height <= art.floor && p.picture.height <= MAX_LANTERN_ROWS, "$sky: ${p.y}")
            val lit = rows(p.picture).count { it > 0 }
            assertTrue(lit >= ARABIAN_LANTERN_TALL, "$sky: $lit")
        }
        val day = arabian(DaySky)
        assertEquals(1, day.lanternLooks.size)
        assertFalse(ARABIAN_LAMP_ARGB in day.lanternLooks[0].colors)
        // Coloured glass by day: more than one hue.
        assertTrue(day.lanternLooks[0].colors.size >= ARABIAN_GLASSES)
    }

    @Test
    fun `arabian nights' awning stirs in gusts while calm and hangs still while still`() {
        skies.forEach { sky ->
            val art = arabian(sky)
            val fringe = { step: Long, motion: BackdropMotion ->
                art.placed(art.frame(step, motion), art.fringeLooks)!!
            }
            assertTrue(minutes.all { fringe(it, BackdropMotion.Still).picture === art.fringeLooks[0] }, "$sky")
            val calm = minutes.map { fringe(it, BackdropMotion.Calm) }
            val stirring = calm.count { it.picture !== art.fringeLooks[0] }
            assertTrue(stirring in minutes.count() / 5 until minutes.count() * 2 / 3, "$sky: $stirring")
            assertEquals(art.fringeLooks.size, calm.map { it.picture }.toSet().size, "$sky")
            // In one place, a thin fringe under the awning, above the floor.
            assertEquals(1, calm.map { it.x to it.y }.toSet().size)
            assertTrue(art.fringeLooks.all { it.height <= MAX_FRINGE_ROWS })
            assertTrue(calm[0].y < art.floor)
        }
    }

    @Test
    fun `smoke rises from arabian nights' brazier while calm, thinning out, and holds while still`() {
        skies.forEach { sky ->
            val art = arabian(sky)
            val smoke = { step: Long, motion: BackdropMotion -> art.placed(art.frame(step, motion), art.smokeLooks)!! }
            assertTrue(minutes.all { smoke(it, BackdropMotion.Still).picture === art.smokeLooks[0] }, "$sky")
            val calm = minutes.map { smoke(it, BackdropMotion.Calm) }
            assertEquals(art.smokeLooks.size, calm.map { it.picture }.toSet().size, "$sky")
            // Over the brazier, rising from it; thicker low down than high up.
            val placed = calm[0]
            assertTrue(art.brazierAt.first in placed.x until placed.x + placed.picture.width, "$sky")
            assertTrue(placed.y + placed.picture.height <= art.brazierAt.second && placed.y > art.wallTop, "$sky")
            val counts = art.smokeLooks.map(::rows)
            val quarter = art.smokeLooks[0].height / 4
            val low = counts.sumOf { it.takeLast(quarter).sum() }
            val high = counts.sumOf { it.take(quarter).sum() }
            assertTrue(low > high, "$sky: $low low, $high high")
        }
    }

    @Test
    fun `in lively arabian nights a flying carpet glides across now and then, never while calm or still`() {
        skies.forEach { sky ->
            val art = arabian(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue((0L until CARPET_STEPS).all { art.carpet(art.frame(it, motion)) == null }, "$sky, $motion")
            }
            val seen = (0L until CARPET_STEPS).map { art.carpet(art.frame(it, BackdropMotion.Lively)) }
            val out = seen.count { it != null }
            assertTrue(out in CARPET_STEPS / 10 until CARPET_STEPS / 3, "$sky: $out")
            // Gliding slowly, both ways; in and out at the sides; over the city wall, in the sky.
            seen.zipWithNext().forEach { (a, b) ->
                if (a != null && b != null) assertTrue(abs(b.x - a.x) <= 1 && abs(b.y - a.y) <= 1, "${a.x}, ${b.x}")
                if (a == null && b != null) assertTrue(b.x + b.picture.width <= 1 || b.x >= phone.width - 1, "${b.x}")
            }
            val placed = seen.filterNotNull()
            assertTrue(placed.any { it.picture in art.carpetLooks } && placed.any { it.picture in art.carpetLooksBack })
            placed.forEach { assertTrue(it.y > phone.height / 2 && it.y + it.picture.height < art.wallTop, "${it.y}") }
            // Small: a carpet with a rider, a ripple running through it.
            art.carpetLooks.forEach { assertTrue(it.width <= MAX_CARPET_WIDE && it.height <= MAX_CARPET_TALL) }
            assertEquals(
                art.carpetLooks.size,
                art.carpetLooks
                    .map { it.pixels.contentHashCode() }
                    .toSet()
                    .size,
            )
        }
        assertTrue(arabian(area = BackdropArea(16, 35)).carpetLooks.isEmpty())
    }

    @Test
    fun `in lively arabian nights birds cross by day and at dusk, bats at night, never while calm or still`() {
        skies.forEach { sky ->
            val art = arabian(sky)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(minutes.all { art.placed(art.frame(it, motion), art.flockLooks) == null }, "$sky, $motion")
            }
            val seen = (0L until CARPET_STEPS).map { art.placed(art.frame(it, BackdropMotion.Lively), art.flockLooks) }
            val out = seen.count { it != null }
            assertTrue(out in CARPET_STEPS / 10 until CARPET_STEPS / 3, "$sky: $out")
            // Right to left, a pixel a step, their wings beating; high over the wall, behind the palace.
            seen.zipWithNext().forEach { (a, b) -> if (a != null && b != null) assertEquals(a.x - 1, b.x) }
            val placed = seen.filterNotNull()
            assertTrue(placed.map { it.picture }.toSet().size == art.flockLooks.size, sky.toString())
            placed.forEach {
                assertEquals(ARABIAN_FAR, it.after)
                assertTrue(it.y > phone.height / 2 && it.y + it.picture.height < art.wallTop)
            }
        }
        // The bats' wings are broader than the birds'.
        val wings = { sky: List<Color> -> arabian(sky).flockLooks.sumOf { look -> look.pixels.count { it != 0 } } }
        assertTrue(wings(NightSky) > wings(DaySky))
    }

    @Test
    fun `in lively arabian nights a puff of smoke rises from the oil lamp now and then, never while calm or still`() {
        val art = arabian()
        listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
            assertTrue(minutes.all { art.placed(art.frame(it, motion), art.puffLooks) == null }, "$motion")
        }
        val seen = minutes.map { art.placed(art.frame(it, BackdropMotion.Lively), art.puffLooks) }
        val out = seen.count { it != null }
        assertTrue(out in 1 until minutes.count() / 4, "$out")
        // Over the lamp on the parapet, each puff a look at a time, rising.
        val starts = seen.indices.filter { seen[it] != null && (it == 0 || seen[it - 1] == null) }
        assertTrue(starts.size >= 3, "${starts.size}")
        seen.filterNotNull().forEach {
            val onLamp = abs(it.x - art.lampAt.first) <= 2 && it.y + it.picture.height <= art.lampAt.second
            assertTrue(onLamp, "${it.x}, ${it.y}")
        }
        starts.forEach { assertTrue(seen[it]!!.picture === art.puffLooks[0]) }
    }

    @Test
    fun `in lively arabian nights the genie rises from the oil lamp rarely, never while calm or still`() {
        skies.forEach { sky ->
            val art = arabian(sky)
            // The lamp stands on the parapet in the still picture, above the quiet bottom, in every motion.
            val (lampX, lampY) = art.oilLampAt
            val lamp = art.oilLamp
            assertTrue(lampY > art.top && lampY + lamp.height <= art.floor, "$sky: $lampY")
            BackdropMotion.entries.forEach { motion ->
                val shown = art.compose(art.frame(0, motion))
                for (y in 0 until lamp.height) {
                    for (x in 0 until lamp.width) {
                        if (lamp[x, y] != 0) assertEquals(lamp[x, y], shown[lampX + x, lampY + y], "$sky, $motion")
                    }
                }
            }
            val genie = { frame: BackdropFrame -> art.placed(frame, art.glintLooks + art.genieLooks) }
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue((0L until GENIE_STEPS).all { genie(art.frame(it, motion)) == null }, "$sky, $motion")
            }
            // Rarely: a few seconds now and then; the lamp glints, the smoke pours out, the genie forms and hovers.
            val seen = (0L until GENIE_STEPS).map { genie(art.frame(it, BackdropMotion.Lively)) }
            val out = seen.count { it != null }
            val starts = seen.indices.filter { seen[it] != null && (it == 0 || seen[it - 1] == null) }
            assertTrue(starts.size >= 2 && out < GENIE_STEPS / GENIE_RARE, "$sky: ${starts.size} times, $out steps")
            starts.forEach { start ->
                val shows = seen.drop(start).takeWhile { it != null }.map { it!!.picture }
                assertTrue(shows.size in GENIE_LEAST..GENIE_MOST, "$sky: ${shows.size}")
                assertTrue(shows.first() in art.glintLooks && shows.containsAll(art.genieLooks), "$sky")
            }
            // The glint on the lamp; the genie over it, rising from its spout, in the lower half; a puff never with it.
            seen.filterNotNull().forEach {
                val (tipX, tipY) = art.lampAt
                if (it.picture in art.glintLooks) {
                    assertTrue(it.x >= lampX - GLINT_REACH && it.x + it.picture.width <= lampX + lamp.width, "$sky")
                    assertTrue(it.y >= lampY - GLINT_REACH && it.y + it.picture.height <= lampY + lamp.height, "$sky")
                } else {
                    assertTrue(tipX in it.x until it.x + it.picture.width, "$sky: ${it.x}")
                    // Its tail on the spout, while it hovers bobbing a pixel at most.
                    assertTrue(tipY - (it.y + it.picture.height - 1) in 0..1, "$sky")
                    assertTrue(it.y > phone.height / 2, "$sky: ${it.y}")
                }
            }
            seen.indices.filter { seen[it] != null }.forEach { step ->
                assertTrue(art.placed(art.frame(step.toLong(), BackdropMotion.Lively), art.puffLooks) == null, "$sky")
            }
            // Easy to see: mostly a bright blue, blue well over red, and rimmed all round in a dark edge, so it stands
            // out from the warm city and the night sky alike (but where its tail meets the spout, at its foot).
            art.genieLooks.forEach { look ->
                val shown = look.pixels.filter { it != 0 }
                assertTrue(shown.count { blue(it) > red(it) + GENIE_BLUER } > shown.size / 2, "$sky")
                for (y in 0 until look.height) {
                    for (x in 0 until look.width) {
                        val edge =
                            OUTLINE_AROUND.any { (dx, dy) ->
                                x + dx in 0 until look.width && y + dy in 0 until look.height &&
                                    look[x + dx, y + dy] == 0
                            }
                        if (look[x, y] != 0 && edge) assertTrue(lightness(look[x, y]) < GENIE_RIM, "$sky: $x, $y")
                    }
                }
            }
        }
        assertTrue(arabian(area = BackdropArea(16, 35)).genieLooks.isEmpty())
    }

    @Test
    fun `arabian nights lies back behind the list, few of its pixels glowing, its far parts paler in contrast`() {
        skies.forEach { sky ->
            val art = arabian(sky)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            assertTrue(still.colors.size <= MAX_ARABIAN_COLOURS, "$sky: ${still.colors.size}")
            val room = (art.top until phone.height).sumOf { y -> (0 until phone.width).count { still[it, y] != 0 } }
            val glowing = still.pixels.count { it == ARABIAN_LAMP_ARGB }
            assertTrue(glowing < room * MAX_ARABIAN_GLOWING, "$sky: $glowing")
            // The far dunes and wall spread over fewer tones of light than the terrace in front.
            val spread = { picture: Picture ->
                picture.pixels
                    .filter { it != 0 }
                    .map { Color(it).luminance() }
                    .let { it.max() - it.min() }
            }
            assertTrue(spread(art.farLand) < spread(art.nearLand), "$sky")
        }
    }

    @Test
    fun `nothing moves in arabian nights' quiet bottom, the terrace floor fills it`() {
        listOf(PixelBuddyColors.Sky, NightSky, DaySky).forEach { sky ->
            val art = arabian(sky)
            val quiet = phone.height - phone.height * QUIET_PERCENT / 100
            assertTrue(art.quiet <= quiet + 1, "$sky: ${art.quiet}")
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            val quietPart = { picture: Picture ->
                picture.pixels.copyOfRange(art.quiet * phone.width, picture.pixels.size)
            }
            assertTrue(quietPart(still).all { it != 0 }, "$sky")
            minutes.step(3).forEach { step ->
                listOf(BackdropMotion.Calm, BackdropMotion.Lively).forEach { motion ->
                    val shown = art.compose(art.frame(step, motion))
                    assertContentEquals(quietPart(still), quietPart(shown), "$sky, $motion at $step")
                }
            }
        }
    }

    @Test
    fun `smooth, arabian nights' floor has no dithered pattern`() {
        val pattern = { dithering: Boolean ->
            val floor = arabian(NightSky, dithering = dithering)
            val near = floor.nearLand
            (floor.quiet until phone.height).sumOf { y ->
                (1 until phone.width - 1).count { x ->
                    near[x - 1, y] == near[x + 1, y] && near[x, y] != near[x - 1, y]
                }
            }
        }
        assertTrue(pattern(false) * DITHER_LESS < pattern(true), "${pattern(false)} and ${pattern(true)}")
    }

    @Test
    fun `arabian nights fits any size, all of it in the lower half, still and lively, its windows lit at night`() {
        val widths = listOf(16, 30, 48, 60, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 70, 85, 104, 137, 200, 300)
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(NightSky, DaySky, PixelBuddyColors.Sky).forEach { sky ->
                    val art = arabian(sky, area)
                    val still = art.compose(art.frame(0, BackdropMotion.Still))
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    if (sky == NightSky) assertTrue(ARABIAN_LAMP_ARGB in still.colors, "$area")
                    for (step in 0L until SIZE_STEPS step 5) {
                        val frame = art.frame(step, BackdropMotion.Lively)
                        frame.pictures.forEach {
                            val first = rows(it.picture).indexOfFirst { n -> n > 0 }
                            assertTrue(
                                first < 0 || it.y + first > height / 2,
                                "$area at $step: a picture reaches ${it.y}",
                            )
                        }
                        if (step % MINE_COMPOSE_EVERY == 0L) art.compose(frame)
                    }
                }
            }
        }
    }

    private fun mushroom(
        sky: List<Color> = PixelBuddyColors.Sky,
        area: BackdropArea = phone,
        dithering: Boolean = true,
    ) = art(BackdropWorld.MushroomLand, sky, area, dithering) as MushroomLand

    /** Mushroom land's flowers in [frame], left to right. */
    private fun MushroomLand.flowers(frame: BackdropFrame) =
        frame.pictures.filter { placed -> flowerLooks.any { placed.picture in it } }.sortedBy { it.x }

    private fun MushroomLand.smoke(frame: BackdropFrame) = frame.pictures.filter { it.picture in smokeLooks }

    private fun MushroomLand.sparkle(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in sparkleLooks }

    private fun MushroomLand.coin(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in coinLooks }

    private fun MushroomLand.critter(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in critterLooks }

    private fun MushroomLand.hero(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture in heroLooks }

    private fun MushroomLand.door(frame: BackdropFrame) = frame.pictures.firstOrNull { it.picture === openDoor }

    private fun MushroomLand.birds(frame: BackdropFrame) = frame.pictures.filter { it.picture in birdLooks }

    private fun MushroomLand.fireflies(frame: BackdropFrame) = frame.pictures.filter { it.picture in fireflyLooks }

    private fun MushroomLand.block(frame: BackdropFrame) = frame.pictures.single { it.picture === goldBlock }

    /** [argb] darkened for an outline, as mushroom land does it. */
    private fun inked(argb: Int): Int =
        (0xFF shl 24) or ((red(argb) * MUSHROOM_INK).toInt() shl 16) or ((green(argb) * MUSHROOM_INK).toInt() shl 8) or
            (blue(argb) * MUSHROOM_INK).toInt()

    @Test
    fun `mushroom land's sprites are outlined all round in darker shades of their own colours`() {
        skies.forEach { sky ->
            val art = mushroom(sky)
            val sprites =
                listOf(art.cottage, art.goldBlock) + art.toadstools.map { it.second } + art.coinLooks +
                    art.critterLooks + art.heroLooks + art.flowerLooks.flatten()
            sprites.forEach { sprite ->
                val colours = sprite.colors
                var edges = 0
                for (y in 0 until sprite.height) {
                    for (x in 0 until sprite.width) {
                        val argb = sprite[x, y]
                        val edge =
                            sprite[x - 1, y] == 0 || sprite[x + 1, y] == 0 || sprite[x, y - 1] == 0 ||
                                sprite[x, y + 1] == 0
                        if (argb == 0 || !edge) continue
                        edges++
                        val hex = Integer.toHexString(argb)
                        assertTrue(colours.any { it != argb && inked(it) == argb }, "$sky: $hex")
                    }
                }
                assertTrue(edges > 0)
            }
        }
    }

    @Test
    fun `mushroom land's toadstools stand in different heights and colours, its sprites small`() {
        val art = mushroom(DaySky)
        val toadstools = art.toadstools.map { it.second }
        assertTrue(toadstools.size >= MIN_TOADSTOOLS, "${toadstools.size}")
        assertTrue(toadstools.map { it.height }.toSet().size == toadstools.size, "${toadstools.map { it.height }}")
        // The tallest is a giant, taller than the cottage, the shortest a little one.
        assertTrue(toadstools.maxOf { it.height } > art.cottage.height)
        assertTrue(toadstools.minOf { it.height } < art.cottage.height / 2)
        // Each cap's own hue: its commonest colour in its top rows.
        val hues =
            toadstools.map { toadstool ->
                val rows = 0 until toadstool.height / 4 + 2
                val cap = rows.flatMap { y -> (0 until toadstool.width).map { toadstool[it, y] } }
                val argb =
                    cap
                        .filter { it != 0 }
                        .groupingBy { it }
                        .eachCount()
                        .maxBy { it.value }
                        .key
                val hsb = java.awt.Color.RGBtoHSB(red(argb), green(argb), blue(argb), null)
                (hsb[0] * HUES).roundToInt() % HUES
            }
        assertTrue(hues.toSet().size >= MIN_CAP_HUES, "$hues")
        // Small sprites, each set of looks the same size.
        listOf(art.critterLooks, art.heroLooks, art.flowerLooks.flatten(), art.birdLooks).forEach { looks ->
            assertTrue(looks.all { it.width <= MAX_SPRITE && it.height <= MAX_SPRITE })
        }
        assertEquals(
            1,
            art.heroLooks
                .map { it.width to it.height }
                .toSet()
                .size,
        )
        art.flowerLooks.forEach { looks -> assertEquals(1, looks.map { it.width to it.height }.toSet().size) }
        // The coin spins: face on, turning and edge on, narrower each time, as tall.
        assertEquals(art.coinLooks.map { it.width }.sortedDescending(), art.coinLooks.map { it.width })
        assertEquals(
            1,
            art.coinLooks
                .map { it.height }
                .toSet()
                .size,
        )
        assertTrue(
            art.coinLooks
                .map { it.width }
                .toSet()
                .size == art.coinLooks.size,
        )
        // The critter and the hero look both ways: going the other way their shapes are mirrored, but still lit from
        // the left, their lit edge on the left.
        listOf(art.critterLooks, art.heroLooks).forEach { looks ->
            val half = looks.size / 2
            (0 until half).forEach { i ->
                val mirrored = looks[i].mirrored()
                val turned = looks[half + i]
                assertContentEquals(mirrored.pixels.map { it != 0 }, turned.pixels.map { it != 0 })
                assertEquals(looks[i].colors, turned.colors)
                // Where they differ from a plain mirror, the lit tone lies further left than the mirror has it.
                val changed = turned.pixels.indices.filter { turned.pixels[it] != mirrored.pixels[it] }
                val lit = changed.map { turned.pixels[it] }.maxBy { Color(it).luminance() }
                val litAt = { p: Picture ->
                    p.pixels.indices
                        .filter { p.pixels[it] == lit }
                        .map { it % p.width }
                        .average()
                }
                assertTrue(litAt(turned) < litAt(mirrored), "lit from the left")
            }
        }
    }

    @Test
    fun `still, mushroom land holds one moment, the flowers upright and none of its extras`() {
        listOf(DaySky, NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val art = mushroom(sky)
            val first = art.frame(0, BackdropMotion.Still)
            assertTrue(art.flowers(first).size >= 2, "$sky")
            assertTrue(art.smoke(first).isNotEmpty(), "$sky: the chimney smokes in the still picture too")
            minutes.step(SKY_EVERY).forEach { step ->
                val frame = art.frame(step, BackdropMotion.Still)
                assertTrue(art.flowers(frame).all { placed -> art.flowerLooks.any { it[0] === placed.picture } })
                assertEquals(art.goldAt.first - 1 to art.goldAt.second - 1, art.block(frame).let { it.x to it.y })
                assertTrue(art.sparkle(frame) == null && art.coin(frame) == null && art.critter(frame) == null, "$sky")
                assertTrue(art.birds(frame).isEmpty() && art.fireflies(frame).isEmpty(), "$sky")
                assertTrue(art.hero(frame) == null && art.door(frame) == null, "$sky")
            }
        }
    }

    @Test
    fun `calm, mushroom land's flowers sway, the chimney smokes and the golden block glints now and then`() {
        listOf(DaySky, NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val art = mushroom(sky)
            val frames = minutes.map { art.frame(it, BackdropMotion.Calm) }
            // Each flower sways where it stands, through all its looks.
            val flowers = frames.map { art.flowers(it) }
            assertEquals(1, flowers.map { list -> list.map { it.x to it.y } }.toSet().size, "$sky")
            flowers.first().indices.forEach { i ->
                assertEquals(3, flowers.map { it[i].picture }.toSet().size, "$sky: flower $i")
            }
            // The smoke rises: its puffs go up a row at a time, growing, and drift downwind.
            val puffs = frames.map { art.smoke(it) }
            assertTrue(puffs.all { it.size == puffs[0].size } && puffs[0].isNotEmpty(), "$sky")
            assertTrue(
                puffs
                    .flatten()
                    .map { it.y }
                    .toSet()
                    .size > MIN_SMOKE_ROWS,
                "$sky",
            )
            assertTrue(
                puffs
                    .flatten()
                    .map { it.picture }
                    .toSet()
                    .size >= 3,
                "$sky",
            )
            // A sparkle now and then, on the block's top corners.
            val sparkles = frames.mapNotNull { art.sparkle(it) }
            assertTrue(sparkles.size in minutes.count() / 20..minutes.count() / 2, "$sky: ${sparkles.size}")
            assertEquals(art.sparkleLooks.toSet(), sparkles.map { it.picture }.toSet())
            sparkles.forEach { assertTrue(abs(it.y + it.picture.height / 2 - art.goldAt.second) <= 1, "$sky") }
            // None of the lively extras.
            assertTrue(frames.all { art.coin(it) == null && art.critter(it) == null && art.birds(it).isEmpty() })
            assertTrue(frames.all { art.hero(it) == null && art.door(it) == null })
        }
    }

    @Test
    fun `from dusk fireflies wander and blink over mushroom land's grass while calm, never by day`() {
        listOf(NightSky, PixelBuddyColors.Sky).forEach { sky ->
            val art = mushroom(sky)
            val seen = minutes.map { art.fireflies(art.frame(it, BackdropMotion.Calm)) }
            assertTrue(seen.count { it.isNotEmpty() } > minutes.count() / 2, "$sky")
            assertTrue(
                seen
                    .flatten()
                    .map { it.x to it.y }
                    .toSet()
                    .size > MIN_FIREFLY_SPOTS,
                "$sky: they wander",
            )
            assertEquals(art.fireflyLooks.toSet(), seen.flatten().map { it.picture }.toSet(), "$sky: they blink")
            seen.flatten().forEach { assertTrue(it.y > art.top && it.y + it.picture.height <= art.ground, "$sky") }
        }
        val day = mushroom(DaySky)
        BackdropMotion.entries.forEach { motion ->
            assertTrue(minutes.all { day.fireflies(day.frame(it, motion)).isEmpty() }, "$motion")
        }
    }

    @Test
    fun `lively, now and then a coin pops out of mushroom land's golden block and falls back in, only while lively`() {
        listOf(phone, BackdropArea(SMALL_WIDTH, SMALL_HEIGHT)).forEach { area ->
            val art = mushroom(DaySky, area)
            val rest = art.goldAt.second - 1
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(
                    surprises.step(SKY_EVERY).all {
                        art.coin(art.frame(it, motion)) == null && art.block(art.frame(it, motion)).y == rest
                    },
                )
            }
            val frames = surprises.map { art.frame(it, BackdropMotion.Lively) }
            val coins = frames.map { art.coin(it) }
            assertTrue(coins.count { it != null } in surprises.count() / 400..surprises.count() / 20, "$area")
            // Each time it comes out of the block, rises well over it, and goes back in; behind the block, which bumps.
            var flights = 0
            coins.indices.forEach { i ->
                val coin = coins[i] ?: return@forEach
                val pictures = frames[i].pictures
                assertTrue(pictures.indexOf(coin) < pictures.indexOf(art.block(frames[i])), "behind the block")
                if (i == 0 || coins[i - 1] == null) {
                    flights++
                    assertTrue(coin.y + coin.picture.height > art.goldAt.second, "out of the block")
                    assertTrue(art.block(frames[i]).y < rest, "the block bumps")
                    val flight = coins.drop(i).takeWhile { it != null }.filterNotNull()
                    assertTrue(flight.minOf { it.y } + flight[0].picture.height < art.goldAt.second - MIN_COIN_RISE)
                    assertTrue(flight.last().y + flight.last().picture.height > art.goldAt.second, "back in")
                    assertEquals(art.coinLooks.toSet(), flight.map { it.picture }.toSet(), "it spins")
                }
            }
            assertTrue(flights >= 2, "$area: $flights")
            assertTrue(frames.any { art.block(it).y == rest })
        }
    }

    @Test
    fun `lively, the surprise - mushroom land's hero walks out, bumps the golden block from below and walks home`() {
        val art = mushroom(DaySky)
        assertTrue(art.hasHero)
        val rest = art.goldAt.second - 1
        val frames = surprises.map { art.frame(it, BackdropMotion.Lively) }
        val heroes = frames.map { art.hero(it) }
        val out = heroes.count { it != null }
        assertTrue(out in surprises.count() / 100..surprises.count() / 4, "$out")
        var outings = 0
        heroes.indices.forEach { i ->
            val hero = heroes[i]
            val centre = hero?.let { it.x + it.picture.width / 2 }
            val door = art.door(frames[i])
            // The door stands open only while the hero is by it, coming out or going in.
            if (door != null && centre != null) {
                assertTrue(abs(centre - (door.x + door.picture.width / 2)) < door.picture.width, "$centre")
            }
            if (hero == null) return@forEach
            // On the ground, or in the air under the golden block, never higher than the block's foot.
            assertTrue(hero.y + hero.picture.height - 1 <= art.ground, "${hero.y}")
            assertTrue(hero.y >= art.block(frames[i]).y + art.goldBlock.height - 1, "${hero.y}")
            if (hero.y + hero.picture.height - 1 < art.ground) {
                assertTrue(centre!! in art.goldAt.first until art.goldAt.first + art.goldBlock.width, "$centre")
            }
            // A pixel a step at most along; out of the door and back in, both ways.
            val before = heroes.getOrNull(i - 1)
            if (before != null) assertTrue(abs(before.x - hero.x) <= 1)
            if (i > 0 && before == null) {
                outings++
                assertTrue(art.door(frames[i]) != null, "out of the door")
            }
            if (i < heroes.lastIndex && heroes[i + 1] == null) assertTrue(art.door(frames[i]) != null, "back in")
        }
        assertTrue(outings >= 2, "$outings")
        // It bumps the block: its top on the block's foot as the coin comes out, riding the bump up with it.
        val bumps = frames.indices.filter { it > 0 && art.coin(frames[it]) != null && art.coin(frames[it - 1]) == null }
        assertTrue(bumps.size >= 2, "$bumps")
        bumps.forEach { i ->
            (i until i + BUMP_STEPS).forEach { at ->
                val block = art.block(frames[at])
                assertTrue(block.y < rest, "the block bumps up")
                assertEquals(block.y + art.goldBlock.height - 1, heroes[at]!!.y)
            }
        }
        // Standing and striding both ways; jumping only going right, towards the block. The critter keeps away then.
        assertTrue(frames.indices.none { heroes[it] != null && art.critter(frames[it]) != null })
        assertEquals(
            art.heroLooks.size - 1,
            heroes
                .filterNotNull()
                .map { it.picture }
                .toSet()
                .size,
        )
        // Only while lively, and on small screens just the coin.
        listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
            assertTrue(surprises.step(SKY_EVERY).all { art.hero(art.frame(it, motion)) == null }, "$motion")
        }
        val small = mushroom(DaySky, BackdropArea(SMALL_WIDTH, SMALL_HEIGHT))
        assertTrue(!small.hasHero && surprises.all { small.hero(small.frame(it, BackdropMotion.Lively)) == null })
    }

    @Test
    fun `lively, now and then a critter hops along mushroom land's ledge from the right edge and back`() {
        val art = mushroom(NightSky)
        assertTrue(art.hasLedge)
        listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
            assertTrue(minutes.all { art.critter(art.frame(it, motion)) == null }, "$motion")
        }
        val seen = (0L until CRITTER_STEPS).map { art.critter(art.frame(it, BackdropMotion.Lively)) }
        val placed = seen.filterNotNull()
        assertTrue(placed.size in CRITTER_STEPS / 20 until CRITTER_STEPS / 2, "${placed.size}")
        // On the ledge, never past its left end, hopping a few rows up at most.
        placed.forEach {
            val foot = it.y + it.picture.height - 1
            assertTrue(foot in art.ledgeY - MUSHROOM_TURF - MAX_HOP..art.ledgeY - MUSHROOM_TURF, "foot at $foot")
            assertTrue(it.x >= art.ledgeX - 1, "at ${it.x}")
        }
        assertTrue(placed.map { it.y }.toSet().size > 2, "it hops")
        // A pixel a step at most; it comes in and goes out at the right edge, both ways round.
        seen.zipWithNext().forEach { (a, b) ->
            if (a != null && b != null) assertTrue(abs(b.x - a.x) <= 1, "${a.x}, ${b.x}")
            if (a == null && b != null) assertTrue(b.x >= phone.width, "${b.x}")
            if (a != null && b == null) assertTrue(a.x >= phone.width - 1, "${a.x}")
        }
        assertEquals(art.critterLooks.toSet(), placed.map { it.picture }.toSet())
    }

    @Test
    fun `on a wide screen mushroom land's rare events still run their whole course, never starting over midway`() {
        val art = mushroom(DaySky, BackdropArea(WIDE_WIDTH, phone.height))
        assertTrue(art.hasHero && art.hasLedge)
        val frames = (0L until WIDE_STEPS).map { art.frame(it, BackdropMotion.Lively) }
        val critters = frames.map { art.critter(it)?.x }
        val heroes = frames.map { art.hero(it)?.x }
        val birds = frames.map { art.birds(it).map { b -> b.x } }
        frames.indices.drop(1).forEach { i ->
            // A pixel a step at most; the critter leaves at the right edge, the birds out of sight.
            val (c0, c1) = critters[i - 1] to critters[i]
            if (c0 != null && c1 != null) assertTrue(abs(c1 - c0) <= 1, "critter at $i: $c0, $c1")
            if (c0 != null && c1 == null) assertTrue(c0 >= WIDE_WIDTH - 1, "critter gone at $c0")
            val (h0, h1) = heroes[i - 1] to heroes[i]
            if (h0 != null && h1 != null) assertTrue(abs(h1 - h0) <= 1, "hero at $i: $h0, $h1")
            val (b0, b1) = birds[i - 1] to birds[i]
            if (b0.isNotEmpty() && b1.isNotEmpty()) assertTrue(abs(b1.min() - b0.min()) <= 1, "birds at $i")
            if (b0.isNotEmpty() && b1.isEmpty()) assertTrue(b0.all { it < 0 || it >= WIDE_WIDTH }, "birds gone at $b0")
        }
        assertTrue(critters.any { it != null } && heroes.any { it != null } && birds.any { it.isNotEmpty() })
    }

    @Test
    fun `lively, birds cross mushroom land's sky now and then by day and at dusk, never on a dark night`() {
        listOf(DaySky, PixelBuddyColors.Sky).forEach { sky ->
            val art = mushroom(sky)
            assertTrue(minutes.all { art.birds(art.frame(it, BackdropMotion.Calm)).isEmpty() }, "$sky")
            val seen = minutes.map { art.birds(art.frame(it, BackdropMotion.Lively)) }
            assertTrue(seen.count { it.isNotEmpty() } in minutes.count() / 10..minutes.count() * 3 / 4, "$sky")
            // Behind the hills, high over them, and crossing.
            seen.flatten().forEach {
                assertEquals(MUSHROOM_FAR, it.after)
                assertTrue(it.y > art.top && it.y < art.ground - MIN_BIRD_HEIGHT, "$sky: ${it.y}")
            }
            assertTrue(
                seen
                    .flatten()
                    .map { it.x }
                    .toSet()
                    .size > phone.width / 2,
                "$sky",
            )
        }
        val night = mushroom(NightSky)
        assertTrue(minutes.all { night.birds(night.frame(it, BackdropMotion.Lively)).isEmpty() })
    }

    @Test
    fun `mushroom land's clouds are not dithered, so they come round without a seam`() {
        skies.forEach { sky ->
            val dithered = mushroom(sky, dithering = true).layers[MUSHROOM_CLOUDS].picture
            val smooth = mushroom(sky, dithering = false).layers[MUSHROOM_CLOUDS].picture
            assertContentEquals(smooth.pixels, dithered.pixels, "$sky")
            // Some cloud reaches over the right edge and on at the left.
            assertTrue((0 until dithered.height).any { dithered[0, it] != 0 || dithered[dithered.width - 1, it] != 0 })
        }
    }

    @Test
    fun `mushroom land lies back behind the list, its quiet bottom dark, plain and still`() {
        skies.forEach { sky ->
            val art = mushroom(sky)
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            val quiet = (art.quiet until phone.height).flatMap { y -> (0 until phone.width).map { still[it, y] } }
            assertTrue(quiet.map { Color(it).luminance() }.average() < MAX_QUIET_LIGHT, "$sky")
            assertTrue(quiet.toSet().size <= MAX_QUIET_COLOURS, "$sky: ${quiet.toSet().size}")
            val scenery = art.layers.flatMap { layer -> layer.picture.pixels.filter { it != 0 } }
            assertTrue(scenery.map(::saturation).average() < MUSHROOM_SATURATION, "$sky")
            // Behind the app list, the middle band of the screen, few colours.
            val band =
                (phone.height * BAND_FROM / 100 until phone.height * BAND_TO / 100).flatMap { y ->
                    (0 until phone.width).map { still[it, y] }.filter { it != 0 }
                }
            assertTrue(band.toSet().size <= MAX_MUSHROOM_BAND_COLOURS, "$sky: ${band.toSet().size}")
            BackdropMotion.entries.forEach { motion ->
                minutes.step(SKY_EVERY).forEach { step ->
                    val shown = art.compose(art.frame(step, motion))
                    for (y in art.quiet until phone.height) {
                        for (x in 0 until phone.width) {
                            assertEquals(still[x, y], shown[x, y], "$motion at $step: $x, $y")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `mushroom land fits any size, all of it in the lower half, its windows lit at night and at dusk`() {
        val widths = listOf(16, 30, 48, 60, 90, 137, 200, 297, 400)
        val heights = listOf(35, 60, 70, 85, 104, 137, 200, 300)
        widths.forEach { width ->
            heights.forEach { height ->
                val area = BackdropArea(width, height)
                listOf(NightSky, DaySky, PixelBuddyColors.Sky).forEach { sky ->
                    val art = mushroom(sky, area)
                    val still = art.compose(art.frame(0, BackdropMotion.Still))
                    val top = still.pixels.indexOfFirst { it != 0 } / width
                    assertTrue(top > height / 2, "$area reaches row $top")
                    // Not bare: the grass all across, the cottage on it.
                    assertEquals(width, (0 until width).count { x -> still[x, height - 1] != 0 }, "$area")
                    assertEquals(sky != DaySky, MUSHROOM_LAMP_ARGB in still.colors, "$area, $sky")
                    for (step in 0L until SIZE_STEPS step 5) {
                        val frame = art.frame(step, BackdropMotion.Lively)
                        frame.pictures.forEach {
                            val first = it.picture.pixels.indexOfFirst { p -> p != 0 } / it.picture.width
                            assertTrue(it.y + first > height / 2, "$area at $step: a picture reaches ${it.y + first}")
                        }
                        if (step % MINE_COMPOSE_EVERY == 0L) art.compose(frame)
                    }
                }
            }
        }
    }

    /** How many rows lower the worlds stand over their 8% quiet bottom than over the 12% one they kept before. */
    private fun lowered(area: BackdropArea) =
        maxOf(3, Math.round(area.height * 0.12f)) - maxOf(3, Math.round(area.height * QUIET_PERCENT / 100f))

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
        const val CROWS = 3
        const val MAX_LIT_WINDOWS = 2
        const val MIN_FIGURE_LOOKS = 3
        const val MAX_CROW_WIDE = 9
        const val STEPS_A_SECOND = 8

        /** The pirate island's layers: the sea, the second, and its clouds, the third; long enough for two skiffs. */
        const val PIRATE_SEA = 1
        const val PIRATE_CLOUDS = 2
        const val SKIFF_STEPS = 4_000L

        /** The tentacle cartoon's layers: the clouds, the far hills, the near hills, the village and the knoll. */
        const val TENTACLE_CLOUDS = 0
        const val TENTACLE_FAR = 1
        const val TENTACLE_HILLS = 2
        const val TENTACLE_TOWN = 3
        const val TENTACLE_MEADOW = 4

        /** Long enough for the tentacle to peek a good many times, calm and lively. */
        const val PEEK_STEPS = 20_000L
        const val PREPARED_WIDTH = 60
        const val PREPARED_HEIGHT = 120
        const val FOOT_EVERY = 3L
        const val SKY_EVERY = 7L
        const val SMOKE_SLACK = 0.5

        /** The outlines are their fills' colours this much darker, give or take rounding; never near black. */
        const val INK = 0.62f
        const val INK_SLACK = 1.5f
        const val SHADE_SHARE = 0.8
        const val MAX_INK = 0.85f
        const val MIN_OUTLINE = 48
        const val OUTLINE_COLOURS = 4

        /** The houses' mean saturation stays under this, and their colour under this share of the tentacle's. */
        const val HOUSE_SATURATION = 0.58
        const val HOUSE_CHROMA = 0.7

        /** The share of the time the tentacle is out, calm and lively. */
        const val CALM_LEAST = 0.1
        const val CALM_OUT = 0.2
        const val LIVELY_OUT = 0.4

        /** How many tentacle pictures there are for the calm peeks, and for them all. */
        const val MIN_CALM_POSES = 24
        const val MAX_CALM_POSES = 150
        const val MAX_POSES = 300

        /** The tentacle's green stays under this share of its red; it has no more colours than these. */
        const val NOT_YELLOW = 0.75f
        const val TENTACLE_COLOURS = 12

        /** How close over the far hills the sun's foot is, and how many colours its disc and glow have at least. */
        const val SUN_GAP = 3
        const val SUN_COLOURS = 4
        const val MAX_CLOUD_ROWS = 8
        const val PALE_SLACK = 0.01f

        /** How high the knoll rises at least on a phone, over how many columns it is round; the edges' width. */
        const val MIN_KNOLL = 8
        const val KNOLL_SPAN = 4
        const val EDGE = 6

        /** How many columns the still tentacle's tip hangs out past its foot. */
        const val CURL_OVER = 3

        /** Below this height the tentacle has room for no more than a curl of its tip. */
        const val TINY = 60

        /** How many steps running the tentacle may hold quite still while it is out. */
        const val MAX_HOLD = 24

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
        const val QUIET_PERCENT = 8

        /**
         * Home's names: the rows they reach down to with many favorites, from the world's top, and where they end
         * across; the margins left out at either edge. A step in lightness that is an edge, and CIE L*'s knee and slope
         * below it. How many edges a world's left may have for each of its right's, give or take a little (a share of
         * the pixels) for worlds busy all across; the steps it is looked at.
         */
        const val NAMES_FROM = 0.5f
        const val NAMES_TO = 0.78f
        const val NAMES_END = 0.55f
        const val EDGE_MARGIN = 0.03f
        const val EDGE_STEP = 6f
        const val LSTAR_KNEE = 0.008856f
        const val LSTAR_SLOPE = 903.3f
        const val CALM_RATIO = 1f
        const val CALM_SLACK = 0.02f
        val CALM_STEPS = 0L until 3_000L step 100

        /** An hour of a world, at eight steps a second: the rarest things come a few times in it, briefly. */
        val RARE_STEPS = 0L until 28_800L
        val RARE_VISITS = 6..20
        const val RARE_SHARE = 20

        /** The three-headed monkey shows no more pixels than this as it first comes up; its three heads, each so big. */
        const val MONKEY_PEEK = 12
        const val MONKEY_HEADS = 3
        const val MONKEY_FACE = 25

        /** The sword's colours that show over its stone in the still picture, and how much bluer than grey it may be. */
        const val SWORD_COLORS = 4
        const val COLOR_SLACK = 0.03f

        /** The lava castle's layers: the far peaks, the near peaks and the crag with the castle. */
        const val LAVA_FAR = 0
        const val LAVA_NEAR = 1
        const val LAVA_CRAG = 2

        /** How far its embers rise at least, how tall its dragon is at most, its lit windows' colour. */
        const val MIN_EMBER_RISE = 10
        const val MAX_DRAGON_TALL = 8
        val LAVA_WINDOW_ARGB = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()

        /** How colourful the lava castle's scenery and its far peaks may be on average; how much of it may glow. */
        const val LAVA_SATURATION = 0.35
        const val LAVA_FAR_SATURATION = 0.35
        const val GLOW_SATURATION = 0.5f
        const val MAX_GLOWING_SHARE = 0.08f

        /** At night the rock is on average no brighter than this share of the lava's hottest seams. */
        const val NIGHT_ROCK_SHARE = 0.5f

        /** The lake's rows at most, as a share of the screen's; the molten share of it at most. */
        const val MAX_LAKE_SHARE = 0.06f
        const val MAX_MOLTEN_SHARE = 0.45f

        /** The sunken city's layers: the far ruins, the dunes and the near ruins with the sand. */
        const val SUNKEN_FAR = 0
        const val SUNKEN_MID = 1
        const val SUNKEN_NEAR = 2

        /** The sunken city's school of fish: how many, how big each; how far down its shafts are looked at. */
        const val MIN_SCHOOL = 4
        const val MAX_SCHOOL = 8
        const val MAX_FISH_WIDE = 6
        const val MAX_FISH_TALL = 3
        const val SUNKEN_STEPS = 4_000L
        const val SHAFT_DROP = 30
        const val LANTERN_TALL = 5

        /** How colourful the sunken city may be on average, how many colours it has, how much of it may glow. */
        const val SUNKEN_SATURATION = 0.3
        const val SUNKEN_WATER_SATURATION = 0.45
        const val MAX_SUNKEN_COLOURS = 64
        const val MAX_SUNKEN_GLOWING = 0.01f
        val SUNKEN_LAMP_ARGB = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()

        /** The desert's layers: the far land with the pyramids, the far and middle rows of dunes, the near sand. */
        const val DESERT_FAR = 0
        const val DESERT_BACK = 1
        const val DESERT_MID = 2
        const val DESERT_NEAR = 3

        /** The desert's sun: its glare's looks, and at least a third of the room under the sky tall with its glow. */
        const val DESERT_GLARE_LOOKS = 5
        const val MIN_SUN_SHARE_OF_ROOM = 3

        /** At most this share of the heat's rows is lit, and a wisp of sand is at most this wide. */
        const val MAX_SHIMMER_SHARE = 0.2f
        const val MAX_WISP_WIDE = 7

        /** How far either side of a crest the dunes' slopes are measured; where their lit and shaded sides are. */
        const val CREST_REACH = 3
        const val LIT_SIDE = 5
        const val SHADE_DOWN = 4

        /** Each pyramid at most this share of the room and of the width. */
        const val MAX_PYRAMID_SHARE = 0.2f
        const val MAX_PYRAMID_WIDE = 0.25f

        /** The camp's fire at most this far left of the nearest pyramid. */
        const val CAMP_REACH = 4

        /** The desert's worm: its looks; out at most this share of the time, for a few seconds, this far apart. */
        const val WORM_LOOKS = 10
        const val WORM_RARE = 10
        val WORM_FEW_SECONDS = 16..48
        val WORM_BETWEEN = 200..560

        /** The camp round its fire: the tent left of it. */
        const val CAMP_WIDE = 5
        const val CAMP_TALL = 2

        /** As bright as anything under home's text may be. */
        const val TEXT_SAFE = 0.15f

        /** How muted the desert is, its far rows more, how many colours it has and how few pixels glow. */
        const val DESERT_SATURATION = 0.38
        const val DESERT_FAR_SATURATION = 0.4
        const val MAX_DESERT_COLOURS = 64
        const val MAX_DESERT_GLOWING = 0.01f

        /** The desert's far horizon at least this far down the screen. */
        const val MIN_HORIZON = 0.6f
        val DESERT_LAMP_ARGB = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()

        /** The synthwave highway's layers: the far ridge, the near land with the road, the palms. */
        const val SYNTH_FAR = 0
        const val SYNTH_NEAR = 1

        /** How far a row of its grid comes at most from one look to the next; how many rows of it show at least. */
        const val MAX_ROW_STEP = 3
        const val MIN_GRID_ROWS = 5

        /** How far down its grid's lines are measured from, how far apart they are at least, and over how many rows. */
        const val MIN_LINE_DOWN = 20
        const val LINE_GAP = 0.15f
        const val MIN_LINE_ROWS = 4

        /** Its sun at least this share of the width, with this many gap rows at least. */
        const val SUN_WIDTH_SHARE = 4
        const val MIN_SUN_GAPS = 4

        /** Enough steps for a few cars; their lights this far apart at least when they come; gone this near the sky. */
        const val CAR_STEPS = 4_000L
        const val MIN_LIGHTS_APART = 6
        const val CAR_GONE_ROWS = 3

        /** Its ridges' summits: how far either side nothing is higher, how many at least. */
        const val RIDGE_REACH = 2
        const val MIN_SUMMITS = 4

        /** Its palms: how many a side at most, how far off the road (in hundredths of how far down), their outline. */
        const val MAX_PALMS_A_SIDE = 3
        const val ROADSIDE = 20
        const val OUTLINED_PALM = 20
        const val CROWN_SHARE = 60

        /** How muted it is, how many colours it has, how much of the ground its grid covers, its quiet bottom's colours. */
        const val SYNTH_SATURATION = 0.4
        const val MAX_SYNTH_COLOURS = 64
        const val MAX_GRID_SHARE = 0.3f
        const val QUIET_COLOURS = 4
        val SYNTH_LAMP_ARGB = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()

        /** Space's layers: the nebula and the dust, the far stars, the planet. */
        const val SPACE_STARS = 1
        const val SPACE_PLANET = 2

        /** Its near stars move no more often than every this many steps, its planet's face likewise. */
        const val MIN_STAR_STEPS = 8
        const val MIN_TURN_STEPS = 8
        const val THIRD = 1f / 3
        const val DAY_FEWER = 3
        const val STAR_SLACK = 0.01f
        const val MAX_TWINKLES = 3

        /** From one look of the turning face to the next at most this share of its pixels changes. */
        const val MAX_TURN_CHANGE = 0.35f
        const val MAX_PLANET_COLOURS = 12

        /** Its planet at least this share of the width across, its middle at least this far down the screen. */
        const val PLANET_WIDTH_SHARE = 0.4f
        const val PLANET_LOW = 0.7f

        /** At most a part in this many of the ring lies in the planet's shadow. */
        const val SHADOW_SHARE = 4

        /** Its asteroids: how many, how wide at most, how lumpy from what width, how many colours, how often moved. */
        const val MIN_ROCKS = 3
        const val MAX_ROCKS = 5
        const val MAX_ROCK_WIDE = 11
        const val LUMPY_FROM = 6
        const val LUMPY = 1.25f
        const val ROCK_COLOURS = 5
        const val MIN_ROCK_MOVES = 20

        /** Its saucer: enough steps for many passes, how many at least, steps between them (40 to 70 s), its size. */
        const val SAUCER_STEPS = 6_000L
        const val MIN_SAUCERS = 8
        val SAUCER_BETWEEN = 320..560
        const val MAX_SAUCER_WIDE = 13
        const val MAX_SAUCER_TALL = 6

        /** Its shooting stars: enough steps for a few, out at most a part in this many, how long, how big. */
        const val SHOOT_STEPS = 12_000L
        const val SHOOT_RARE = 50
        const val MIN_SHOOTS = 5
        const val MAX_SHOOT_STEPS = 8
        const val MAX_SHOOT_WIDE = 12

        /** How muted its planet and rocks are, how many colours it has, how bare its room's top and upper half are. */
        const val SPACE_SATURATION = 0.45
        const val MAX_SPACE_COLOURS = 96
        const val MAX_TOP_SHARE = 0.1f
        const val MAX_UPPER_SHARE = 0.5f

        /** Smooth, its haze has at most a part in this many of the dithered one's patterned pixels. */
        const val DITHER_LESS = 4
        val SPACE_LAMP_ARGB = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()

        /** Arabian nights' layers: the sky, the far dunes and wall, the palace, the city, the terrace. */
        const val ARABIAN_LAYERS = 5
        const val ARABIAN_SKY = 0
        const val ARABIAN_FAR = 1
        const val ARABIAN_NEAR = 4

        /** How far either side of its middle its dome is looked for, over how many rows its belly; its foot. */
        const val DOME_REACH = 16
        const val DOME_ROWS = 30
        const val DOME_FOOT = 12
        const val MIN_DOME_WIDE = 15

        /** Its moon: how far left of its middle it is lit, how far it reaches. */
        const val MOON_LEFT = 4
        const val MOON_REACH = 6

        /** Its stars' and lanterns' looks; how tall a lantern is at least, the string at most; the glass's colours. */
        const val ARABIAN_TWINKLES = 3
        const val ARABIAN_LANTERN_LOOKS = 4
        const val ARABIAN_LANTERN_TALL = 7
        const val MAX_LANTERN_ROWS = 32
        const val ARABIAN_GLASSES = 6
        const val MAX_FRINGE_ROWS = 3

        /** Enough steps for a few carpets and flocks; the carpet's size at most. */
        const val CARPET_STEPS = 6_000L

        /** Over how many steps arabian nights' genie is watched; it is out less than one in [GENIE_RARE] of them. */
        const val GENIE_STEPS = 12_000L
        const val GENIE_RARE = 20
        const val GENIE_LEAST = 24
        const val GENIE_MOST = 100

        /** How much bluer than red most of arabian nights' genie is; how dark (L*) its rim is at most. */
        const val GENIE_BLUER = 24
        const val GENIE_RIM = 12f
        val OUTLINE_AROUND = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)
        const val GLINT_REACH = 3
        const val GENIE_HOVERS = 3
        const val STARS_THINNER = 2
        const val SMALL_WIDE = 297
        const val SMALL_HIGH = 137
        const val MINI_LAMP_PIXELS = 25
        const val MAX_CARPET_WIDE = 16
        const val MAX_CARPET_TALL = 10

        /** How many colours it has at most (the lamp's own gold among them), and how much of it glows. */
        const val MAX_ARABIAN_COLOURS = 86
        const val MAX_ARABIAN_GLOWING = 0.01f
        val ARABIAN_LAMP_ARGB = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()

        /** The forest's firs, the second layer; every how many steps its rays (and the like) are looked at. */
        const val FOREST_FIRS = 1
        const val SHAFT_EVERY = 61L

        /** Mushroom land's layers: its drifting clouds, the far hills the birds fly over. */
        const val MUSHROOM_CLOUDS = 0
        const val MUSHROOM_FAR = 1
        const val MUSHROOM_INK = 0.55f
        const val MUSHROOM_TURF = 2
        const val MIN_TOADSTOOLS = 4
        const val HUES = 12
        const val MIN_CAP_HUES = 3
        const val MAX_SPRITE = 13
        const val MIN_SMOKE_ROWS = 8
        const val MIN_FIREFLY_SPOTS = 20
        const val MIN_COIN_RISE = 4

        /** How many steps the golden block bumps up, mushroom land's hero riding it. */
        const val BUMP_STEPS = 3

        /** A wide screen, and long enough there for each of mushroom land's rare events to come. */
        const val WIDE_WIDTH = 300
        const val WIDE_STEPS = 12_000L

        /** At most this many colours in mushroom land's band behind the app list. */
        const val MAX_MUSHROOM_BAND_COLOURS = 140
        const val BAND_FROM = 55
        const val BAND_TO = 86

        /** A small screen: mushroom land has no room for its hero there, just the coin. */
        const val SMALL_WIDTH = 75
        const val SMALL_HEIGHT = 137
        const val CRITTER_STEPS = 2_400L
        const val MAX_HOP = 4
        const val MIN_BIRD_HEIGHT = 30

        /** Mushroom land's quiet bottom: how light on average and how many colours at most; how muted all of it. */
        const val MAX_QUIET_LIGHT = 0.05
        const val MAX_QUIET_COLOURS = 10
        const val MUSHROOM_SATURATION = 0.50
        val MUSHROOM_LAMP_ARGB = SkySprites.textSafe(Color(0xFFFFE27A)).toArgb()

        /** How many times as many edges a drifting layer may have at its seam as between any two columns elsewhere. */
        const val SEAM_SLACK = 1.25f
        val NightSky = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))
        val DaySky = listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF))
        val MonoSky = listOf(Color(0xFF101014), Color(0xFF26262E), Color(0xFF44444F), Color(0xFF6A6A78))
    }
}

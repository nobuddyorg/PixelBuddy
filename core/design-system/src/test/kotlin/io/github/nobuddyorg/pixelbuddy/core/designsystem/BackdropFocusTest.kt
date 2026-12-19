package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Each world's landmark focus (#337), which the world picker's cards show: it lies where the world has its detail, and
 * a card's part of the screen shows all of it, sharp, on the screen.
 */
class BackdropFocusTest {
    /** Phones' screens in world pixels: a tall one, a common one and a short, wide one. */
    private val phones = listOf(BackdropArea.of(274, 594), BackdropArea.of(240, 520), BackdropArea.of(300, 540))

    private val skies =
        listOf(
            PixelBuddyColors.Sky,
            listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF)),
            listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8)),
        )

    /**
     * Which pixels of [art]'s still picture over its [sky]'s smooth gradient are an edge: a pixel whose colour differs
     * clearly from its right or lower neighbour's.
     */
    private fun edges(
        art: WorldArt,
        sky: List<Color>,
    ): Array<BooleanArray> {
        val world = art.compose(art.frame(0, BackdropMotion.Still))
        val stops = sky.map { it.toArgb() }.toIntArray()
        val w = world.width
        val h = world.height
        val shown =
            IntArray(w * h) { i ->
                world.pixels[i].takeIf { it != 0 } ?: Dither.interpolate(stops, (i / w).toFloat() / (h - 1))
            }

        fun differ(
            a: Int,
            b: Int,
        ) = (0..2).sumOf { abs((a shr (it * 8) and 0xFF) - (b shr (it * 8) and 0xFF)) } > EDGE_STEP
        return Array(h) { y ->
            BooleanArray(w) { x ->
                val here = shown[y * w + x]
                (x + 1 < w && differ(here, shown[y * w + x + 1])) || (y + 1 < h && differ(here, shown[(y + 1) * w + x]))
            }
        }
    }

    private fun share(
        edges: Array<BooleanArray>,
        rows: IntRange,
        columns: IntRange,
    ): Float = rows.sumOf { y -> columns.count { x -> edges[y][x] } }.toFloat() / (rows.count() * columns.count())

    @Test
    fun `each world's focus holds more detail than the lower half it stands in`() {
        BackdropWorld.entries.forEach { world ->
            phones.forEach { area ->
                skies.forEach { sky ->
                    val art = BackdropWorlds.art(world, area, BackdropTones(sky, dithering = false))
                    val edges = edges(art, sky)
                    val focus = art.focus
                    val rows = (focus.top * area.height).toInt() until (focus.bottom * area.height).toInt()
                    val columns = (focus.left * area.width).toInt() until (focus.right * area.width).toInt()
                    // Against the lower half, where the worlds are: the empty sky above would make anything look busy.
                    val inFocus = share(edges, rows, columns)
                    val average = share(edges, area.height / 2 until area.height, 0 until area.width)
                    assertTrue(
                        inFocus > average * MORE_DETAIL,
                        "$world on $area: ${"%.3f".format(
                            inFocus,
                        )} of its focus an edge, ${"%.3f".format(average)} on average",
                    )
                }
            }
        }
    }

    @Test
    fun `each world's focus lies in its lower half, where the worlds are`() {
        BackdropWorld.entries.forEach { world ->
            val focus = BackdropWorlds.art(world, phones[0], BackdropTones(PixelBuddyColors.Sky, true)).focus
            assertTrue(focus.top >= 0.4f, "$world: $focus")
            assertTrue(
                focus.right - focus.left >= MIN_SHARE && focus.bottom - focus.top >= MIN_SHARE / 2,
                "$world: $focus",
            )
        }
    }

    @Test
    fun `a card shows all of the focus, enlarged a whole number of times, and only what is on the screen`() {
        val screen = IntSize(274 * 2, 594 * 2)
        val area = BackdropArea.of(screen.width, screen.height)
        val focus = BackdropFocus(0.5f, 0.6f, 0.9f, 0.8f)
        listOf(IntSize(420, 336), IntSize(300, 300), IntSize(1000, 800), IntSize(60, 48)).forEach { card ->
            val frame = CropFrame.of(focus, area, screen, card)
            val scale = BackdropArea.SCALE
            assertTrue(frame.zoom >= 1)
            assertTrue(
                frame.width * frame.zoom >= card.width && frame.height * frame.zoom >= card.height,
                "$card: $frame",
            )
            assertTrue(frame.x >= 0 && frame.y >= 0, "$card: $frame")
            assertTrue(
                frame.x + frame.width <= screen.width && frame.y + frame.height <= screen.height,
                "$card: $frame",
            )
            // All of the focus where the card is big enough for it at least once.
            if (frame.zoom > 1 || card.width >= (focus.right - focus.left) * area.width * scale) {
                assertTrue(frame.x <= focus.left * area.width * scale + 1, "$card: $frame")
                assertTrue(frame.x + frame.width >= focus.right * area.width * scale - 1, "$card: $frame")
                assertTrue(frame.y <= focus.top * area.height * scale + 1, "$card: $frame")
                assertTrue(frame.y + frame.height >= focus.bottom * area.height * scale - 1, "$card: $frame")
            }
        }
    }

    @Test
    fun `a card wider than the screen shows all of its width, and a tiny one a sky pixel`() {
        val screen = IntSize(20, 40)
        val area = BackdropArea.of(screen.width, screen.height)
        val wide = CropFrame.of(BackdropFocus.LowerRight, area, screen, IntSize(2000, 100))
        assertEquals(0, wide.x)
        assertEquals(screen.width, wide.width)
        val tiny = CropFrame.of(BackdropFocus.LowerRight, area, screen, IntSize(1, 1))
        assertEquals(1, tiny.width * tiny.height)
        assertTrue(tiny.x in 0 until screen.width && tiny.y in 0 until screen.height)
    }

    @Test
    fun `a card's picture is the world over the sky, as the wallpaper has it`() {
        val screen = IntSize(240, 520)
        val area = BackdropArea.of(screen.width, screen.height)
        val key = CropKey(BackdropWorld.HauntedMansion, screen, IntSize(300, 240), PixelBuddyColors.Sky, true, null)
        val art = BackdropWorlds.art(key.world, area, BackdropTones(key.colors, key.dithering))
        val still = art.compose(art.frame(0, BackdropMotion.Still))
        val frame = CropFrame.of(art.focus, area, screen, key.card)
        val pixels = BackdropCrops.cropPixels(still, frame, key, screen)
        val sky = Dither.verticalGradient(screen.width, screen.height, key.colors.map { it.toArgb() }.toIntArray())
        for (i in pixels.indices) {
            val x = frame.x + i % frame.width
            val y = frame.y + i / frame.width
            val world = still[x / BackdropArea.SCALE, y / BackdropArea.SCALE]
            assertEquals(if (world != 0) world else sky[y * screen.width + x], pixels[i], "at $x, $y")
        }
    }

    private companion object {
        const val EDGE_STEP = 24
        const val MORE_DETAIL = 1.1f
        const val MIN_SHARE = 0.2f
    }
}

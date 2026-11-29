package io.github.nobuddyorg.pixelbuddy.core.designsystem

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The moving sky's sprites (#81): the moon's phases and the clouds' shapes. */
class SkySpritesTest {
    private val size = SkySprites.MOON_SIZE
    private val middle = SkySprites.MOON_RADIUS

    /** Columns left (negative) or right of the middle that have a lit pixel. */
    private fun litColumns(pixels: IntArray): Set<Int> =
        pixels.indices.filter { pixels[it] == SkySprites.LIT }.mapTo(HashSet()) { it % size - middle }

    private fun disc(pixels: IntArray) = pixels.indices.filter { pixels[it] != SkySprites.CLEAR }.toSet()

    @Test
    fun `the new moon has no light, the full moon is lit all over`() {
        val new = SkySprites.moonPixels(0f)
        val full = SkySprites.moonPixels(0.5f)

        assertTrue(new.none { it == SkySprites.LIT })
        assertEquals(disc(new), disc(full))
        assertTrue(disc(full).all { full[it] == SkySprites.LIT })
        // Round: as wide as high, the middle row across the whole sprite, the corners outside.
        assertEquals(size * size, new.size)
        assertEquals(size, (0 until size).count { new[middle * size + it] != SkySprites.CLEAR })
        assertEquals(SkySprites.CLEAR, new[0])
    }

    @Test
    fun `in the north the first quarter is lit on the right, the last quarter on the left`() {
        assertEquals((1..middle).toSet(), litColumns(SkySprites.moonPixels(0.25f)))
        assertEquals((-middle..-1).toSet(), litColumns(SkySprites.moonPixels(0.75f)))
    }

    @Test
    fun `in the south the light is on the other side`() {
        assertEquals((-middle..-1).toSet(), litColumns(SkySprites.moonPixels(0.25f, southern = true)))
        assertEquals((1..middle).toSet(), litColumns(SkySprites.moonPixels(0.75f, southern = true)))
    }

    @Test
    fun `waning looks mirror the waxing ones, and the light grows until the full moon`() {
        (1 until SkySprites.MOON_LOOKS / 2).forEach { look ->
            val waxing = SkySprites.moonPixels(look.toFloat() / SkySprites.MOON_LOOKS)
            val waning = SkySprites.moonPixels(1 - look.toFloat() / SkySprites.MOON_LOOKS)
            assertEquals(litColumns(waxing).map { -it }.toSet(), litColumns(waning), "look $look")
        }
        val lit =
            (0..SkySprites.MOON_LOOKS / 2).map { look ->
                SkySprites.moonPixels(look.toFloat() / SkySprites.MOON_LOOKS).count { it == SkySprites.LIT }
            }
        assertEquals(lit.sorted(), lit)
        // A crescent shows a few days after the new moon.
        assertTrue(lit[2] in 1..30, "$lit")
    }

    @Test
    fun `cloud shapes are as big as their sprites, with a body and a shaded underside`() {
        listOf(SkySprite.LargeCloud, SkySprite.MediumCloud, SkySprite.SmallCloud).forEach { cloud ->
            val pixels = SkySprites.cloudPixels(cloud)
            assertEquals(cloud.width * cloud.height, pixels.size, "$cloud")
            assertEquals(setOf(SkySprites.CLEAR, SkySprites.BODY, SkySprites.SHADE), pixels.toSet(), "$cloud")
            // The underside is the bottom row.
            val bottom = pixels.copyOfRange(pixels.size - cloud.width, pixels.size)
            assertTrue(bottom.none { it == SkySprites.BODY }, "$cloud")
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `only clouds have a cloud shape`() {
        SkySprites.cloudPixels(SkySprite.Moon)
    }

    // Step 2 (#81)

    private val drawn =
        listOf(SkySprite.Bird, SkySprite.Balloon, SkySprite.Blimp, SkySprite.PaperPlane, SkySprite.Ufo, SkySprite.Beam)

    @Test
    fun `every sprite's shape is as big as the sprite, with a colour for each of its pixels`() {
        drawn.forEach { sprite ->
            listOf(0, 1, SkyMotion.BEAM_LEVELS).forEach { level ->
                val pixels = SkySprites.pixels(sprite, level)
                val palette = SkySprites.palette(sprite, level, PixelBuddyColors.Orange)
                assertEquals(sprite.width * sprite.height, pixels.size, "$sprite")
                assertTrue(pixels.all { it in 0..palette.size }, "$sprite at $level")
                assertTrue(pixels.any { it != SkySprites.CLEAR } || sprite == SkySprite.Beam, "$sprite at $level")
            }
        }
        // The bird flaps: two looks.
        assertTrue(!SkySprites.pixels(SkySprite.Bird, 0).contentEquals(SkySprites.pixels(SkySprite.Bird, 1)))
    }

    @Test
    fun `the saucer's lights take turns`() {
        val first = SkySprites.palette(SkySprite.Ufo, 0, PixelBuddyColors.Orange)
        val second = SkySprites.palette(SkySprite.Ufo, 1, PixelBuddyColors.Orange)

        assertEquals(SkySprites.UfoLight, first[3])
        assertEquals(SkySprites.UfoBody, first[4])
        assertEquals(SkySprites.UfoBody, second[3])
        assertEquals(SkySprites.UfoLight, second[4])
    }

    @Test
    fun `the beam is a cone that widens downwards, a faint veil at most`() {
        val beam = SkySprites.pixels(SkySprite.Beam, SkyMotion.BEAM_LEVELS)
        val widths = (0 until SkySprite.Beam.height).map { y -> (0 until 7).count { beam[y * 7 + it] != 0 } }

        assertEquals(widths.sorted(), widths)
        assertTrue(widths.first() < widths.last())
        assertTrue(SkyMotion.BEAM_LEVELS * SkySprites.BEAM_ALPHA <= 0.25f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `clouds and the moon have no shape of the others`() {
        SkySprites.pixels(SkySprite.LargeCloud, 0)
    }

    @Test
    fun `the aurora is faint, repeats across and is green below, teal above`() {
        val width = 120
        val height = 60
        val aurora = SkySprites.auroraPixels(width, height)

        assertEquals(setOf(0, 1, 2), aurora.toSet())
        assertTrue(aurora.count { it != 0 } < aurora.size / 4, "faint: ${aurora.count { it != 0 }}")

        fun meanRow(color: Int) =
            aurora.indices
                .filter { aurora[it] == color }
                .map { it / width }
                .average()
        assertTrue(meanRow(1) > meanRow(2), "green is lower down")

        // Its waves fit the width, so it moves round without a seam: the last columns lead into the first ones like
        // any others into their neighbours (4 apart, for the same dither).
        fun column(x: Int) = (0 until height).count { aurora[it * width + x] != 0 }
        val steps = (0 until width - 4).map { kotlin.math.abs(column(it + 4) - column(it)) }
        (width - 4 until width).forEach { x ->
            assertTrue(kotlin.math.abs(column((x + 4) % width) - column(x)) <= steps.max(), "column $x")
        }
    }

    @Test
    fun `fog is thickest in its middle and thin at its edges`() {
        val fog = SkySprites.fogPixels(90, 20)

        // In pairs of rows: ordered dithering lights the even rows first.
        fun rows(y: Int) = (0 until 90).count { fog[y * 90 + it] != 0 || fog[(y + 1) * 90 + it] != 0 }
        val thickness = (0 until 20 step 2).map(::rows)
        assertTrue(rows(10) > rows(2) && rows(10) > rows(16), "$thickness")
        assertTrue(rows(0) <= rows(10) / 3 && rows(18) <= rows(10) / 3, "$thickness")
        assertTrue(fog.count { it != 0 } < fog.size / 2)
    }

    @Test
    fun `the rainbow is an arc in the lower sky, red outside, never above the free rows`() {
        val area = SkyArea(width = 270, height = 585, top = 14, moonBand = 21)
        val arc = SkySprites.rainbow(area)

        assertTrue(arc.y >= area.top && arc.y + arc.height <= area.height)
        assertTrue(arc.x >= 0 && arc.x + arc.width <= area.width)
        assertTrue(arc.y > area.height / 2, "in the lower sky: ${arc.y}")
        assertEquals((0..SkySprites.RainbowBands.size).toSet(), arc.pixels.toSet())
        // Down a column: red outside comes first, violet inside last.
        listOf(arc.width / 4, arc.width / 2, arc.width * 3 / 4).forEach { column ->
            val bands = (0 until arc.height).map { arc.pixels[it * arc.width + column] }.filter { it != 0 }
            assertTrue(bands.first() <= 2 && bands.last() >= SkySprites.RainbowBands.size - 1, "$column: $bands")
            assertEquals(bands.sorted(), bands)
        }
        // A short sky keeps it low: its radius is at most 60 % of the height.
        val short = SkySprites.rainbow(SkyArea(width = 120, height = 60))
        assertTrue(short.y >= 60 - 60 * 0.6f - 1, "${short.y}")
        // No room, no rainbow.
        assertEquals(0, SkySprites.rainbow(SkyArea(width = 10, height = 10, top = 10)).pixels.size)
    }
}

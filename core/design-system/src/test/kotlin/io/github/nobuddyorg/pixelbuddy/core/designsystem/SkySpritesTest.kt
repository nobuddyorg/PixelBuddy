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
}

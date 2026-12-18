package io.github.nobuddyorg.pixelbuddy.feature.home

import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchRiseTest {
    private fun of(
        look: PixelBuddyStyle,
        reducedMotion: Boolean = false,
    ) = SearchRise.of(look.pixelFont, look.dithering, look.smoothSymbols, look.roundCorners, reducedMotion)

    // The looks "How retro?" sets (RetroLevel): Retro is all pixels, Mixed the phone's font, Clean nothing retro.
    private val retro = PixelBuddyStyle()
    private val mixed = PixelBuddyStyle(pixelFont = false)
    private val clean = PixelBuddyStyle(pixelFont = false, dithering = false, smoothSymbols = true, roundCorners = true)

    @Test
    fun `each look of How retro gets its own rise`() {
        assertEquals(SearchRise.Pixel, of(retro))
        assertEquals(SearchRise.Mixed, of(mixed))
        assertEquals(SearchRise.Smooth, of(clean))
    }

    @Test
    fun `an own mix goes by the pixel font first, then by most of the rest`() {
        assertEquals(SearchRise.Pixel, of(clean.copy(pixelFont = true)))
        assertEquals(SearchRise.Mixed, of(mixed.copy(roundCorners = true)))
        assertEquals(SearchRise.Smooth, of(mixed.copy(roundCorners = true, smoothSymbols = true)))
        assertEquals(SearchRise.Smooth, of(clean.copy(dithering = true)))
    }

    @Test
    fun `with animations turned off every look only fades`() {
        listOf(retro, mixed, clean).forEach { look ->
            val rise = of(look, reducedMotion = true)
            assertEquals(SearchRise.Still, rise)
            assertFalse(rise.moves)
            assertEquals(0, rise.sparks)
            assertFalse(rise.sweep)
        }
    }

    @Test
    fun `only the pixel looks rise in blocks with sparks, only the clean one shrinks home`() {
        assertTrue(SearchRise.Pixel.blocks && SearchRise.Pixel.sweep && SearchRise.Pixel.stepped)
        assertTrue(SearchRise.Mixed.blocks && !SearchRise.Mixed.sweep && !SearchRise.Mixed.stepped)
        assertTrue(SearchRise.Pixel.sparks > SearchRise.Mixed.sparks)
        assertTrue(SearchRise.Mixed.sparks > 0)
        assertFalse(SearchRise.Smooth.blocks)
        assertEquals(0, SearchRise.Smooth.sparks)
        assertEquals(listOf(SearchRise.Smooth), SearchRise.entries.filter { it.shrinks })
    }

    @Test
    fun `the sparks are the same each time, spread over the columns and inside them`() {
        val columns = 35
        val spots = (0 until SearchRise.Pixel.sparks).map { WallSparks.column(it, columns) }
        assertEquals(spots, (0 until SearchRise.Pixel.sparks).map { WallSparks.column(it, columns) })
        spots.forEach { assertTrue(it in 0 until columns) }
        // Not bunched up: they come from many columns, left and right.
        assertTrue(spots.toSet().size >= SearchRise.Pixel.sparks / 2, "columns $spots")
        assertTrue(spots.any { it < columns / 3 } && spots.any { it > 2 * columns / 3 }, "columns $spots")
        (0 until 100).forEach { assertTrue(WallSparks.third(it) in 0..2) }
        assertEquals(0, WallSparks.column(3, 1))
    }

    @Test
    fun `sparks fly up and fade, start again from the edge, and are gone at rest`() {
        for (i in 0 until SearchRise.Pixel.sparks) {
            assertEquals(0f, WallSparks.alpha(i, 0f), "spark $i at rest")
            assertEquals(0f, WallSparks.alpha(i, 1f), "spark $i on the search")
            val lives = (0..200).map { WallSparks.life(i, it / 200f) }
            lives.forEach { assertTrue(it in 0f..1f, "spark $i at $it") }
            // It starts again at least once while the wall rises: its life drops back.
            assertTrue(lives.zipWithNext().any { (a, b) -> b < a }, "spark $i never starts again")
            (0..200).forEach { step ->
                val cover = step / 200f
                assertEquals((1f - WallSparks.life(i, cover)) * WallSparks.rising(cover), WallSparks.alpha(i, cover))
            }
        }
        // Mid-rise most of them show.
        assertTrue((0 until SearchRise.Pixel.sparks).count { WallSparks.alpha(it, 0.4f) > 0.1f } > 5)
    }

    @Test
    fun `the edge's effects come in quickly as the wall moves and go before it covers everything`() {
        assertEquals(0f, WallSparks.rising(0f))
        assertEquals(1f, WallSparks.rising(0.1f))
        assertEquals(1f, WallSparks.rising(0.8f))
        assertEquals(0f, WallSparks.rising(1f))
        assertEquals(0f, WallSparks.rising(-1f))
        assertEquals(0f, WallSparks.rising(2f))
    }

    @Test
    fun `the edge is lit from the first block on and dims only near the top`() {
        assertEquals(1f, WallSparks.lit(0f))
        assertEquals(1f, WallSparks.lit(0.01f))
        assertEquals(1f, WallSparks.lit(0.9f))
        assertTrue(WallSparks.lit(0.96f) in 0.1f..0.9f)
        assertEquals(0f, WallSparks.lit(1f))
        val lit = (0..50).map { WallSparks.lit(it / 50f) }
        assertEquals(lit.sortedDescending(), lit)
    }

    @Test
    fun `the glow along the bottom flickers as the finger moves, the same for the same step`() {
        val one = (0 until 35).map { WallSparks.flicker(it, 3) }
        assertEquals(one, (0 until 35).map { WallSparks.flicker(it, 3) })
        assertTrue(one != (0 until 35).map { WallSparks.flicker(it, 4) })
        one.forEach { assertTrue(it in 0f..1f) }
        assertTrue(one.max() - one.min() > 0.5f)
    }
}

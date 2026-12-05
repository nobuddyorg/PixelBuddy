package io.github.nobuddyorg.pixelbuddy.core.pixelengine

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PictureRendererTest {
    /** A horizontal grey ramp, half transparent: a picture's colours, with alpha a background never shows. */
    private val ramp =
        PixelImage(16, 4, IntArray(64) { i -> Argb.of(128, (i % 16) * 16, (i % 16) * 16, (i % 16) * 16) })

    @Test
    fun `a picture in a fixed palette uses only its colours and is opaque`() {
        val palette = Palette.Fixed("bw", listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt()))
        val out = PictureRenderer.render(ramp, palette, dithering = false)
        assertEquals(16, out.width)
        assertEquals(4, out.height)
        assertTrue(out.pixels.all { it == 0xFF000000.toInt() || it == 0xFFFFFFFF.toInt() })
        // dark on the left, light on the right
        assertEquals(0xFF000000.toInt(), out[0, 0])
        assertEquals(0xFFFFFFFF.toInt(), out[15, 0])
    }

    @Test
    fun `dithering mixes the two colours in the middle`() {
        val palette = Palette.Fixed("bw", listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt()))
        val plain = PictureRenderer.render(ramp, palette, dithering = false)
        val dithered = PictureRenderer.render(ramp, palette, dithering = true)
        assertNotEquals(plain, dithered)
        val middle = (0 until 4).map { y -> dithered[8, y] }.toSet()
        assertEquals(2, middle.size)
    }

    @Test
    fun `an adaptive palette keeps at most its number of colours`() {
        val colourful = PixelImage(16, 16, IntArray(256) { Argb.of(255, it, 255 - it, (it * 7) and 255) })
        val out = PictureRenderer.render(colourful, Palette.Adaptive(8), dithering = false)
        assertTrue(out.pixels.toSet().size <= 8)
        assertTrue(out.pixels.all { Argb.alpha(it) == 255 })
    }

    @Test
    fun `the same picture always gives the same result`() {
        val palette = Palette.MonochromeTint(0xFFE8E8F0.toInt(), 5)
        assertEquals(
            PictureRenderer.render(ramp, palette, dithering = true),
            PictureRenderer.render(ramp, palette, dithering = true),
        )
    }
}

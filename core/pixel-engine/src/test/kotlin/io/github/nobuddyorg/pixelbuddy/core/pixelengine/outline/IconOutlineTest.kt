package io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline

import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Fixtures
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.PixelImage
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The outline on synthetic icons, first written as the tests of the Python prototype of #29 (removed in #263). */
class IconOutlineTest {
    private fun Outline.outer() = contours.filter { it.outer }

    private fun Outline.inner() = contours.filterNot { it.outer }

    private fun PixelImage.maxAlpha() = pixels.maxOf { it ushr 24 }

    @Test
    fun `same input gives identical output`() {
        val icon = Synth.logo()
        assertEquals(IconOutline.render(IconOutline.trace(icon), 160), IconOutline.render(IconOutline.trace(icon), 160))
    }

    @Test
    fun `transparent input gives transparent output`() {
        val outline = IconOutline.trace(Synth.transparent())
        assertEquals(emptyList(), outline.contours)
        assertEquals(0, IconOutline.render(outline, 120).maxAlpha())
    }

    @Test
    fun `alpha only where strokes and glow are`() {
        val image = IconOutline.render(IconOutline.trace(Synth.circleInSquare()), 200, OutlineColours.Single)
        for (y in 0 until 6) for (x in 0 until 6) assertEquals(0, image[x, y] ushr 24, "corner pixel $x,$y")
        assertTrue(image.maxAlpha() > 200)
    }

    @Test
    fun `circle in a square has the outer and one internal contour`() {
        val outline = IconOutline.trace(Synth.circleInSquare())
        assertEquals(1, outline.outer().size)
        assertEquals(1, outline.inner().size)
        assertTrue(outline.inner().single().closed)
    }

    @Test
    fun `a smooth gradient has no internal contour`() {
        val outline = IconOutline.trace(Synth.gradientDisc())
        assertEquals(1, outline.outer().size)
        assertEquals(emptyList(), outline.inner())
    }

    @Test
    fun `two nearby parallel edges become one stroke`() {
        assertEquals(1, IconOutline.trace(Synth.parallelEdges()).inner().size)
    }

    @Test
    fun `a white glyph on a plate is outlined in the plate colour`() {
        val outline = IconOutline.trace(Synth.plateWithGlyph())
        assertTrue(outline.onPlate)
        val plate = outline.plateColour!!
        assertTrue(plate[2] > plate[0], "blue plate")
        assertTrue(outline.contours.isNotEmpty())
    }

    @Test
    fun `opaque icons use the border as the background`() {
        assertEquals(1, IconOutline.trace(Synth.opaqueIcon()).outer().size)
    }

    @Test
    fun `a gradient behind an opaque icon is background, and gives its colour to a light glyph`() {
        val light = IconOutline.trace(Synth.ringOnGradient())
        val dark = IconOutline.trace(Synth.ringOnGradient(dark = true))
        for (outline in listOf(light, dark)) {
            // the ring and its hole, nothing along the gradient
            assertEquals(2, outline.contours.size, "${outline.contours}")
            assertTrue(outline.contours.all { it.outer && it.closed && it.length < 0.9 * 192 * 2 })
        }
        assertTrue(light.plateColour!!.let { it[2] > it[0] }, "blue plate")
        assertFalse(dark.onPlate)
    }

    @Test
    fun `little contrast or opacity leaves no icon blank`() {
        val flat = IconOutline.trace(Synth.flat())
        assertEquals(1, flat.contours.size)
        assertTrue(flat.contours.single().length > 3.5 * 192, "the whole square")
        val faint = IconOutline.trace(Synth.discOnPlate(0x1B1B26, 0x2C2C38, opaque = true))
        assertTrue(faint.contours.single().length < 0.5 * 3.14 * 192, "the disc")
        assertEquals(1, IconOutline.trace(Synth.translucent(Synth.gradientDisc(), 0.4)).contours.size)
    }

    @Test
    fun `shapes of little contrast on a plate are found`() {
        // dark on dark, a darker tone, a lighter tone
        for ((plate, glyph) in listOf(0x15151F to 0x3A3A55, 0x1E88E5 to 0x135894, 0xE53935 to 0xF3A5A3)) {
            val outline = IconOutline.trace(Synth.discOnPlate(plate, glyph))
            assertEquals(1, outline.outer().size)
            assertEquals(1, outline.inner().size, "%06x on %06x".format(glyph, plate))
        }
    }

    @Test
    fun `a white layer takes the colour of the plate in the full icon`() {
        val icon = Synth.discOnPlate(0, 0xFFFFFF)
        val white = IntArray(icon.pixels.size) { if (icon.pixels[it] == -1) -1 else 0 }
        val layer = PixelImage(icon.width, icon.height, white)
        val outline = IconOutline.trace(layer, colours = Synth.discOnPlate(0x43A047, 0xFFFFFF, opaque = true))
        val plate = outline.plateColour!!
        assertTrue(plate[1] > plate[0] && plate[1] > plate[2], "green plate")
    }

    @Test
    fun `a glyph cut out of a full layer is outlined, not the layer`() {
        val ring = Synth.cutOutRing(plate = 0xFFFFFF)
        val shown = Synth.cutOutRing(plate = 0x202020, hole = 0xE53935 or (0xFF shl 24))
        for (layer in listOf(ring, Synth.cutOutRing(plate = 0x202020))) {
            val outline = IconOutline.trace(layer, colours = shown)
            assertEquals(2, outline.contours.size, "the ring's two edges: ${outline.contours}")
            assertTrue(outline.contours.all { c -> c.xs.all { it in 20.0..172.0 } }, "no frame around the layer")
            val image = IconOutline.render(outline, 144, glow = false)
            val strokes = image.pixels.filter { it ushr 24 > 200 }
            assertTrue(strokes.isNotEmpty() && strokes.all { (it shr 16 and 0xFF) > 2 * (it and 0xFF) }, "in red")
        }
    }

    @Test
    fun `a card with a light sign on it keeps its silhouette`() {
        val outline = IconOutline.trace(Synth.cardWithDisc())
        assertFalse(outline.onPlate)
        assertEquals(1, outline.outer().size)
        assertEquals(1, outline.inner().size)
    }

    @Test
    fun `beside a light glyph a coloured detail counts, its shadow does not`() {
        val glyph = Synth.discOnPlate(0x43A047, 0xFFFFFF)

        fun withBand(colour: Int) =
            IconOutline.trace(
                PixelImage(
                    glyph.width,
                    glyph.height,
                    IntArray(glyph.pixels.size) {
                        // a band under the disc, on the plate only
                        if (it / glyph.width in 142..156 && it % glyph.width in 60..132) colour else glyph.pixels[it]
                    },
                ),
            )
        val shadow = withBand(0xFF2A652D.toInt())
        assertTrue(shadow.onPlate)
        assertEquals(1, shadow.contours.size)
        val detail = withBand(0xFFFFD600.toInt())
        assertFalse(detail.onPlate)
        assertEquals(2, detail.inner().size, "the disc and the band")
    }

    @Test
    fun `dark details on a light glyph are outlined too, whether the plate has corners or not`() {
        for (opaque in listOf(true, false)) {
            val disc = Synth.discOnPlate(0x43A047, 0xFFFFFF, opaque)
            val face =
                IntArray(disc.pixels.size) {
                    val eye = hypot(abs(it % 192 - 96.0) - 15, it / 192 - 88.0) < 6
                    if (eye) 0xFF202020.toInt() else disc.pixels[it]
                }
            val outline = IconOutline.trace(PixelImage(192, 192, face))
            assertTrue(outline.onPlate)
            assertEquals(3, outline.contours.size, "the disc and two eyes, opaque: $opaque")
        }
    }

    @Test
    fun `a dark shape across the whole picture has no hole where it hides the background`() {
        // where the bars cross, there is no background in the same row or column to compare with
        val cross =
            IntArray(192 * 192) {
                if (it % 192 in 72..119 || it / 192 in 72..119) 0xFF000000.toInt() else 0xFFFFD600.toInt()
            }
        val outline = IconOutline.trace(PixelImage(192, 192, cross))
        assertEquals(1, outline.labels[96 * 192 + 96])
        // the picture's edge cuts the outline into one stroke around the whole cross
        assertEquals(1, outline.contours.size, "${outline.contours}")
    }

    @Test
    fun `non-square, small and large inputs`() {
        val square = Synth.circleInSquare(200)
        val wide = PixelImage(160, 200, IntArray(160 * 200) { square[it % 160 + 20, it / 160] })
        for (icon in listOf(wide, Synth.circleInSquare(48), Synth.circleInSquare(1024))) {
            assertEquals(1, IconOutline.trace(icon).outer().size, "$icon")
        }
        assertEquals(64, WorkImage.of(wide, 64).size)
    }

    @Test
    fun `outer strokes are at least as thick as internal ones`() {
        val p = OutlineParams()
        assertTrue(p.outerWidth >= p.innerWidth)
    }

    @Test
    fun `dominant colour`() {
        val image = WorkImage.of(Synth.circleInSquare(), 96)
        val colour = Colouring.dominantColour(image, BooleanArray(image.alpha.size) { image.alpha[it] > 0.5 })
        // the orange plate covers more than the blue disc
        assertTrue(colour[0] > 0.8, colour.contentToString())
        assertTrue(colour[2] < 0.4, colour.contentToString())
    }

    @ParameterizedTest
    @EnumSource(OutlineColours::class)
    fun `all colour modes render`(mode: OutlineColours) {
        val image = IconOutline.render(IconOutline.trace(Synth.logo()), 120, mode)
        assertEquals(120, image.width)
        assertTrue(image.maxAlpha() > 200)
    }

    @Test
    fun `the logo keeps its internal details`() {
        val outline = IconOutline.trace(Synth.logo())
        assertTrue(outline.inner().size >= 5, "${outline.contours}")
        assertTrue(outline.outer().isNotEmpty())
        assertTrue(outline.contours.zipWithNext().all { (a, b) -> a.length >= b.length }, "longest first")
    }

    @Test
    fun `contours stay inside the work area and render inside the padding`() {
        val outline = IconOutline.trace(Synth.circleInSquare())
        val size = outline.params.workSize.toDouble()
        outline.contours.forEach { c ->
            (0 until c.size).forEach { assertTrue(c.x(it) in 0.0..size && c.y(it) in 0.0..size) }
        }
        val image = IconOutline.render(outline, 100, glow = false)
        // without glow nothing reaches the outer 5 % (padding is 10 %)
        for (i in 0 until 100) {
            assertEquals(0, image[i, 0] ushr 24)
            assertEquals(0, image[0, i] ushr 24)
        }
    }

    @Test
    fun `glow adds soft alpha around the strokes`() {
        val outline = IconOutline.trace(Synth.gradientDisc())
        val plain = IconOutline.render(outline, 120, glow = false)
        val glowing = IconOutline.render(outline, 120)
        assertTrue(glowing.pixels.count { it ushr 24 > 0 } > plain.pixels.count { it ushr 24 > 0 })
        // the glow is tinted, never white: the halo outside the stroke keeps the stroke's hue
        val halo = glowing.pixels.filterIndexed { i, c -> c ushr 24 in 10..80 && plain.pixels[i] == 0 }
        assertTrue(halo.isNotEmpty())
        assertTrue(halo.all { (it shr 16 and 0xFF) > (it and 0xFF) || (it shr 8 and 0xFF) < 230 })
    }

    @Test
    fun `single colour strokes are one colour`() {
        val outline = IconOutline.trace(Synth.logo())
        val colours = Colouring.colours(outline, OutlineColours.Single, outline.params)
        val distinct = colours.flatMap { c -> c.r.indices.map { Triple(c.r[it], c.g[it], c.b[it]) } }.toSet()
        assertEquals(1, distinct.size)
    }

    @Test
    fun `sampled colours follow the icon, sweep differs`() {
        val outline = IconOutline.trace(Synth.circleInSquare())
        val sampled = Colouring.colours(outline, OutlineColours.Sampled, outline.params)
        val inner = outline.contours.indexOfFirst { !it.outer }
        // the internal border takes the colour of the smaller region: the blue disc
        assertTrue(sampled[inner].b.average() > sampled[inner].r.average())
        val outer = outline.contours.indexOfFirst { it.outer }
        assertTrue(sampled[outer].r.average() > sampled[outer].b.average(), "orange plate")
        val sweep = Colouring.colours(outline, OutlineColours.Sweep, outline.params)
        assertNotEquals(sampled[outer].r.toList(), sweep[outer].r.toList())
    }

    @Test
    fun `a plate glyph uses the plate colour in every mode`() {
        val outline = IconOutline.trace(Synth.plateWithGlyph())
        OutlineColours.entries.forEach { mode ->
            val c = Colouring.colours(outline, mode, outline.params).first()
            assertTrue(c.b[0] > c.r[0], "$mode")
        }
    }

    @Test
    fun `params are validated`() {
        assertFailsWith<IllegalArgumentException> { OutlineParams(workSize = 8) }
        assertFailsWith<IllegalArgumentException> { OutlineParams(clusters = 0) }
        assertFailsWith<IllegalArgumentException> { OutlineParams(outerWidth = 0.0) }
        assertFailsWith<IllegalArgumentException> { OutlineParams(padding = 0.5) }
        assertFailsWith<IllegalArgumentException> { IconOutline.render(IconOutline.trace(Synth.transparent()), 0) }
    }

    @Test
    fun `a smaller work size still finds the same structure`() {
        val outline = IconOutline.trace(Synth.circleInSquare(), OutlineParams(workSize = 96))
        assertEquals(1, outline.outer().size)
        assertEquals(1, outline.inner().size)
        assertEquals(
            "OutlineContour(outer, ${outline.outer()[0].size} points, closed=true)",
            outline.outer()[0].toString(),
        )
    }

    private val record = System.getProperty("pixelengine.record") == "true"

    @ParameterizedTest
    @EnumSource(OutlineColours::class)
    fun `outlines match their golden images`(mode: OutlineColours) {
        listOf("circle_in_square", "logo", "plate_with_glyph", "opaque_icon").forEach { name ->
            val output = IconOutline.render(IconOutline.trace(Synth.all.getValue(name)()), 144, mode)
            val golden = File("src/test/resources/golden/outline/${name}_${mode.name}.png")
            if (record) {
                Fixtures.writePng(output, golden)
            } else {
                assertTrue(golden.isFile, "missing golden $golden; record with -Dpixelengine.record=true")
                assertEquals(Fixtures.readPng(golden), output, "$name $mode differs")
            }
        }
    }

    /** Patchworks of random colours (up to 220 strokes): far more regions and junctions than the golden images have. */
    @Test
    fun `busy pictures keep their output`() {
        val expected =
            listOf(
                listOf(2044880186, 1075406397, 982441150, 776462618),
                listOf(-1814392500, 354509048, 39884952, -384956101),
                listOf(1655907335, 372828625, 2046097522, 578259816),
                listOf(45896352, 1454240236, 741596784, -2026717950),
                listOf(-542362595, 1219311383, -102449058, -1164290804),
                listOf(1758783749, 750241785, 1156102771, 1457389361),
            )
        val actual =
            expected.indices.map { seed ->
                val outline = IconOutline.trace(patchwork(seed))
                val logo = IconOutline.trace(Synth.logo(192), colours = patchwork(seed))
                OutlineColours.entries.map { IconOutline.render(outline, 144, it).hashCode() } +
                    IconOutline.render(logo, 144).hashCode()
            }
        assertEquals(expected, actual)
    }

    private fun patchwork(seed: Int): PixelImage {
        val random = Random(seed)
        val cells = 6 + 6 * seed
        val palette = IntArray(4 + seed) { if (it == 0) 0 else random.nextInt() or (0xFF shl 24) }
        val grid = IntArray(cells * cells) { palette[random.nextInt(palette.size)] }
        return PixelImage(
            192,
            192,
            IntArray(192 * 192) { grid[it / 192 * cells / 192 * cells + it % 192 * cells / 192] },
        )
    }

    // Timing test, not run under mutation testing (excludedGroups in build.gradle.kts). The real budget is on the
    // phone (#29: about 20 ms per icon); this only catches big regressions on the build machine.
    @Test
    @Tag("performance")
    fun `tracing and rendering an icon stays fast`() {
        val icons =
            listOf(Synth.logo(192), Synth.circleInSquare(192), Synth.gradientDisc(192), Synth.parallelEdges(192))
        repeat(3) { icons.forEach { IconOutline.render(IconOutline.trace(it), 144) } }
        val times = icons.map { icon -> Fixtures.fastestMs(RUNS) { IconOutline.render(IconOutline.trace(icon), 144) } }
        val perIconMs = times.average()
        println("Outline icons: %.1f ms per icon (trace + render at 144 px)".format(perIconMs))
        assertTrue(perIconMs < 250, "took $perIconMs ms per icon")
    }

    private companion object {
        const val RUNS = 8
    }
}

package io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline

import io.github.nobuddyorg.pixelbuddy.core.pixelengine.PixelImage
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Automatic neon outline icons (#29): an app icon becomes smooth, consistently thick strokes with a soft tinted
 * glow. Geometry ([trace]) and rendering ([render]) are separate, so one traced outline can be rendered in every
 * colour mode and size. Deterministic; ported from the Python prototype of #29 (removed in #263, in git history).
 *
 * The pipeline:
 * 1. **Source:** alpha mask; opaque icons get their background, also a gradient, from the border. "White glyph on a
 *    plate" icons outline the glyph and take the colour from the plate. A picture in which nothing is found is
 *    looked at again for less contrast, then taken whole, so an icon is practically never blank.
 * 2. **Segmentation:** fine colour clusters in Lab. Specks (anti-aliased edge pixels) join their most similar
 *    neighbour first; then neighbouring regions are merged agglomeratively while less than 30 % of their shared
 *    border is a strong edge (judged away from junctions, and by less in an icon of little contrast). Thin slivers
 *    fold into a neighbour, so two nearby parallel edges become one stroke.
 * 3. **Contours:** every region border is traced once along the crack edges between pixels; one border, one stroke.
 * 4. **Smoothing and cleanup:** Gaussian smoothing along the arc length with pinned chain ends, so T-junctions stay
 *    joined; short internal contours and near-parallel duplicates are dropped.
 * 5. **Colour** (separate from geometry): `sampled` takes colours from the icon along the contour, a border between
 *    two regions the smaller region's (the detail); `sweep` is a hue sweep through the icon's main colours along the
 *    direction in which they sit, its stops spread evenly over the icon; `single` is the dominant brand colour.
 * 6. **Rendering** (separate again): analytic anti-aliased capsules at the target size, outer strokes thicker than
 *    inner ones, a bright core and the wide tinted glow as three box blurs (never white).
 *
 * Known limits: photographic, 3D or gradient-heavy icons give weak internal contours (the fallback is the outer
 * silhouette); wordmarks lose legibility at launcher size.
 */
public object IconOutline {
    /**
     * Finds the silhouette and the important internal borders of [source] (any size, transparent or opaque). The
     * stroke colours come from [colours] if given: another picture of the same icon, aligned with [source], such as
     * the full icon when [source] is its monochrome layer. A light glyph on a plate there still gives the plate
     * colour.
     */
    public fun trace(
        source: PixelImage,
        params: OutlineParams = OutlineParams(),
        colours: PixelImage? = null,
    ): Outline {
        val image = WorkImage.of(source, params.workSize)
        val lab = Primitives.lab(image.rgb)
        val foreground = Segmentation.foreground(image, lab)
        val plate = Segmentation.plateGlyph(image, lab, foreground)
        val found =
            find(image, plate?.glyph ?: foreground.mask, params, single = plate?.isPlain == true)
                // a full plate with the glyph cut out of it: what shows through from the picture below is the drawing
                ?: colours?.takeIf { foreground.behind != null }?.let {
                    find(image, BooleanArray(image.alpha.size) { image.alpha[it] <= 0.5 }, params, single = true)
                }
                // rather than a blank icon: look for less contrast, then take the whole picture
                ?: find(image, Segmentation.foreground(image, lab, faint = true).mask, params)
                ?: find(image, BooleanArray(image.alpha.size) { image.alpha[it] > PAINTED }, params)
                ?: Found(foreground.mask, IntArray(image.alpha.size), emptyList())
        val mask = found.mask
        if (colours == null) return Outline(params, image, mask, found.labels, plate?.colour, found.contours)
        val colourImage = WorkImage.of(colours, params.workSize)
        val plateColour = plate?.colour ?: Segmentation.plateColour(colourImage)
        // sample only where the colour picture has paint, unless that leaves nothing
        val painted = BooleanArray(mask.size) { mask[it] && colourImage.alpha[it] > 0.5 }
        val colourMask = if (painted.any { it }) painted else mask
        return Outline(params, colourImage, colourMask, found.labels, plateColour, found.contours)
    }

    private class Found(
        val mask: BooleanArray,
        val labels: IntArray,
        val contours: List<OutlineContour>,
    )

    /** The strokes of what [mask] covers, a [single] region or segmented; null if there are none. */
    private fun find(
        image: WorkImage,
        mask: BooleanArray,
        params: OutlineParams,
        single: Boolean = false,
    ): Found? {
        val labels =
            if (single) IntArray(mask.size) { if (mask[it]) 1 else 0 } else Segmentation.segment(image, mask, params)
        val sigma = params.smooth * params.workSize
        val traced = Contours.trace(labels, image.size).map { Contours.smooth(it, sigma) }
        val contours = Contours.cleanup(traced, image.size, params)
        return if (contours.isEmpty()) null else Found(mask, labels, contours)
    }

    /** Opacity from which a pixel counts when nothing else is found. */
    private const val PAINTED = 0.05

    /**
     * Renders [outline] as a transparent [size] px image: anti-aliased strokes with round joins and caps, a bright
     * core and, with [glow], tinted halo layers.
     */
    public fun render(
        outline: Outline,
        size: Int,
        colours: OutlineColours = OutlineColours.Sampled,
        glow: Boolean = true,
    ): PixelImage {
        require(size > 0) { "size must be positive, was $size" }
        val p = outline.params
        val strokeColours = Colouring.colours(outline, colours, p)
        val scale = size * (1 - 2 * p.padding) / outline.image.size
        val offset = size * p.padding
        val stroke = Layer(size)
        val core = Layer(size)
        outline.contours.forEachIndexed { k, c ->
            val base = (if (c.outer) p.outerWidth else p.innerWidth) * size
            val xs = DoubleArray(c.size) { c.xs[it] * scale + offset }
            val ys = DoubleArray(c.size) { c.ys[it] * scale + offset }
            stroke.draw(xs, ys, c.closed, strokeColours[k], max(1.0, base), 0.0)
            core.draw(xs, ys, c.closed, strokeColours[k], max(0.5, base * p.core), p.coreWhiten)
        }
        val out = Canvas(size)
        if (glow) {
            val premultiplied = Array(3) { ch -> DoubleArray(size * size) { stroke.coverage[it] * stroke.rgb[ch][it] } }
            val scratch = DoubleArray(size * size)
            for (layer in p.glow) {
                val sigma = p.outerWidth * size * layer.radius / 2
                val alpha = Primitives.fastBlur(stroke.coverage, size, sigma, scratch)
                val (red, green, blue) = premultiplied.map { Primitives.fastBlur(it, size, sigma, scratch) }
                for (i in alpha.indices) {
                    val a = alpha[i]
                    if (a <= 0) continue
                    val colourAlpha = max(a, 1e-6)
                    out.over(
                        i,
                        (a * GLOW_GAIN).coerceAtMost(1.0) * layer.opacity,
                        (red[i] / colourAlpha).coerceIn(0.0, 1.0),
                        (green[i] / colourAlpha).coerceIn(0.0, 1.0),
                        (blue[i] / colourAlpha).coerceIn(0.0, 1.0),
                    )
                }
            }
        }
        out.over(stroke)
        out.over(core)
        return out.toImage()
    }

    /** Glow alpha gain: a blurred thin stroke is faint, this keeps the halo visible near the stroke. */
    private const val GLOW_GAIN = 1.8
}

/** A traced icon: the contours plus what colouring needs. */
public class Outline internal constructor(
    internal val params: OutlineParams,
    internal val image: WorkImage,
    internal val mask: BooleanArray,
    internal val labels: IntArray,
    internal val plateColour: DoubleArray?,
    /** Strokes, longest first; points are in work pixels (0..[OutlineParams.workSize]). */
    public val contours: List<OutlineContour>,
) {
    /** The icon was a light glyph on a uniform plate: the glyph is outlined in the plate colour. */
    public val onPlate: Boolean get() = plateColour != null
}

/** Coverage and colour of one stroke layer; overlapping strokes keep the higher coverage. */
private class Layer(
    private val size: Int,
) {
    val coverage = DoubleArray(size * size)
    val rgb = Array(3) { DoubleArray(size * size) }

    fun draw(
        xs: DoubleArray,
        ys: DoubleArray,
        closed: Boolean,
        colours: StrokeColours,
        width: Double,
        whiten: Double,
    ) {
        val n = xs.size
        val segments =
            if (n == 1) {
                1
            } else if (closed) {
                n
            } else {
                n - 1
            }
        for (i in 0 until segments) {
            val j = if (n == 1) 0 else (i + 1) % n
            capsule(xs[i], ys[i], xs[j], ys[j], width / 2, colours, i, j, whiten)
        }
    }

    /** An anti-aliased segment with round caps; consecutive capsules give round joins. */
    private fun capsule(
        x0: Double,
        y0: Double,
        x1: Double,
        y1: Double,
        half: Double,
        colours: StrokeColours,
        i: Int,
        j: Int,
        whiten: Double,
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val length2 = dx * dx + dy * dy
        val left = max(0, floor(min(x0, x1) - half - 1).toInt())
        val right = min(size - 1, ceil(max(x0, x1) + half + 1).toInt())
        val top = max(0, floor(min(y0, y1) - half - 1).toInt())
        val bottom = min(size - 1, ceil(max(y0, y1) + half + 1).toInt())
        // a little more than where the coverage reaches 0, so rounding never decides
        val reach2 = (half + 0.5) * (half + 0.5) + 1e-6
        val (red, green, blue) = rgb
        for (py in top..bottom) {
            val cy = py + 0.5
            for (px in left..right) {
                val index = py * size + px
                // most pixels are covered by the capsule before already
                val covered = coverage[index]
                if (covered >= 1) continue
                val cx = px + 0.5
                val t = if (length2 > 0) (((cx - x0) * dx + (cy - y0) * dy) / length2).coerceIn(0.0, 1.0) else 0.0
                val ex = cx - (x0 + t * dx)
                val ey = cy - (y0 + t * dy)
                val distance2 = ex * ex + ey * ey
                if (distance2 > reach2) continue
                val cover = (half - sqrt(distance2) + 0.5).coerceIn(0.0, 1.0)
                if (cover <= covered) continue
                coverage[index] = cover
                red[index] = mix(colours.r[i], colours.r[j], t, whiten)
                green[index] = mix(colours.g[i], colours.g[j], t, whiten)
                blue[index] = mix(colours.b[i], colours.b[j], t, whiten)
            }
        }
    }

    private fun mix(
        a: Double,
        b: Double,
        t: Double,
        whiten: Double,
    ): Double = (a + t * (b - a)) * (1 - whiten) + whiten
}

/** Premultiplied source-over compositing. */
private class Canvas(
    private val size: Int,
) {
    private val alpha = DoubleArray(size * size)
    private val red = DoubleArray(size * size)
    private val green = DoubleArray(size * size)
    private val blue = DoubleArray(size * size)

    fun over(
        i: Int,
        a: Double,
        r: Double,
        g: Double,
        b: Double,
    ) {
        red[i] = r * a + red[i] * (1 - a)
        green[i] = g * a + green[i] * (1 - a)
        blue[i] = b * a + blue[i] * (1 - a)
        alpha[i] = a + alpha[i] * (1 - a)
    }

    fun over(layer: Layer) {
        val (r, g, b) = layer.rgb
        for (i in alpha.indices) {
            val a = layer.coverage[i]
            if (a > 0) over(i, a, r[i], g[i], b[i])
        }
    }

    fun toImage(): PixelImage =
        PixelImage(
            size,
            size,
            IntArray(size * size) { i ->
                val a = (alpha[i] * 255).roundToInt()
                if (a == 0) {
                    0
                } else {
                    (a shl 24) or (channel(red, i) shl 16) or (channel(green, i) shl 8) or channel(blue, i)
                }
            },
        )

    private fun channel(
        plane: DoubleArray,
        i: Int,
    ): Int = (plane[i] / alpha[i] * 255).roundToInt().coerceIn(0, 255)
}

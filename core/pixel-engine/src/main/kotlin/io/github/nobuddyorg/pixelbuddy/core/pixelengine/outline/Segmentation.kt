package io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Source selection and segmentation into regions whose borders become strokes (steps 1 and 2 of the prototype):
 * fine colour clusters in Lab, then regions with a weak shared border are merged, tiny and thin ones folded into
 * a neighbour. Region 0 is the background.
 */
internal object Segmentation {
    /**
     * What is drawn: the [mask], and for a fully opaque picture the pixels of the background [behind] it, null for one
     * with transparent surroundings.
     */
    class Foreground(
        val mask: BooleanArray,
        val behind: IntArray? = null,
    )

    /**
     * Alpha mask; fully opaque icons get their background from the border instead. [faint] looks for less contrast,
     * for a picture in which nothing is found otherwise.
     */
    fun foreground(
        image: WorkImage,
        lab: Array<DoubleArray>,
        faint: Boolean = false,
    ): Foreground {
        val alpha = image.alpha
        val border = borderIndices(image.size)
        if (border.sumOf { alpha[it] } / border.size < OPAQUE_BORDER) {
            val threshold = alphaThreshold(alpha)
            return Foreground(BooleanArray(alpha.size) { alpha[it] > threshold })
        }
        val solid = BooleanArray(alpha.size) { alpha[it] > SOLID }
        val edge = border.filter { solid[it] }.toIntArray()
        val step = if (faint) Background.STEP / 3 else Background.STEP
        val background = Background.find(lab, image.size, solid, edge, step)
        return Foreground(
            BooleanArray(solid.size) { !background[it] },
            Primitives.indices(BooleanArray(solid.size) { background[it] && solid[it] }),
        )
    }

    /**
     * Half opaque, which leaves shadows out. Art that is translucent as a whole would vanish with them, so there it
     * is half of its own opacity.
     */
    private fun alphaThreshold(alpha: DoubleArray): Double {
        var painted = 0
        var opaque = 0
        for (a in alpha) {
            if (a > SOLID / 4) painted++
            if (a >= 1) opaque++
        }
        // the opacity that a tenth of the painted pixels reach: mostly full
        val top = painted * 9 / 10
        if (opaque >= painted - top) return SOLID
        val sorted = DoubleArray(painted)
        var n = 0
        for (a in alpha) if (a > SOLID / 4) sorted[n++] = a
        sorted.sort()
        return min(SOLID, sorted[top] / 2)
    }

    /** From this mean border opacity on a picture is a full square, without transparent surroundings. */
    private const val OPAQUE_BORDER = 0.9
    private const val SOLID = 0.5

    /** Top row, bottom row, left column, right column. */
    private fun borderIndices(size: Int): IntArray {
        val last = size - 1
        return IntArray(4 * size) { i ->
            val j = i % size
            when (i / size) {
                0 -> j
                1 -> last * size + j
                2 -> j * size
                else -> j * size + last
            }
        }
    }

    /** A light [glyph] on a plate of one [colour] (RGB). [isPlain] if nothing else, like a clock's hands, is on it. */
    class Plate(
        val glyph: BooleanArray,
        val colour: DoubleArray,
        val isPlain: Boolean = true,
    )

    /** For "white glyph on a uniform plate" icons: the glyph mask and the plate colour (RGB), otherwise null. */
    fun plateGlyph(
        image: WorkImage,
        lab: Array<DoubleArray>,
        foreground: Foreground,
    ): Plate? {
        val mask = foreground.mask
        // without enough light pixels there is no glyph, whatever the plate
        val light = BooleanArray(mask.size) { mask[it] && isLight(lab, it) }
        val lights = light.count { it }
        if (lights == 0) return null
        if (foreground.behind != null) {
            val colour = medians(image.rgb, foreground.behind)
            val plate = DoubleArray(3)
            Primitives.lab(colour[0], colour[1], colour[2], plate)
            if (hypot(plate[1], plate[2]) <= 10) return null
            return withoutShade(image, mask, light, colour)
        }
        val inside = Primitives.indices(mask)
        if (lights.toDouble() / inside.size <= 0.03 || !plateShaped(mask, inside, image.size)) return null
        val plate = medians(lab, inside)
        val nearPlate = BooleanArray(mask.size) { mask[it] && Background.distance(lab, it, plate) < 12 }
        val glyph = BooleanArray(mask.size) { light[it] && !nearPlate[it] }
        val share = glyph.count { it }.toDouble() / inside.size
        val plateShare = nearPlate.count { it }.toDouble() / inside.size
        if (plateShare <= 0.5 || share <= 0.03 || share >= 0.45 || hypot(plate[1], plate[2]) <= 10) return null
        val colour = medians(image.rgb, Primitives.indices(nearPlate))
        // a coloured detail next to the light glyph is part of the icon too: then it is no plate glyph
        val depth = Primitives.distance(mask, image.size)
        val rim = Primitives.indices(BooleanArray(mask.size) { depth[it] >= 3 && depth[it] < 4 })
        if (rim.isEmpty()) return Plate(glyph, colour) // a tiny icon
        val behind = Background.find(lab, image.size, mask, rim, Background.STEP)
        val drawn = BooleanArray(mask.size) { depth[it] >= 3 && !behind[it] }
        return if (withoutShade(image, drawn, light, colour) != null) Plate(glyph, colour) else null
    }

    /** The plate colour (RGB) of [image], if it is a light glyph on a plate. */
    fun plateColour(image: WorkImage): DoubleArray? {
        val lab = Primitives.lab(image.rgb)
        // most of the work is finding the background, in vain without anything light
        for (i in image.alpha.indices) {
            if (isLight(lab, i)) return plateGlyph(image, lab, foreground(image, lab))?.colour
        }
        return null
    }

    /** A light grey, or white. */
    private fun isLight(
        lab: Array<DoubleArray>,
        i: Int,
    ): Boolean = lab[0][i] > 82 && hypot(lab[1][i], lab[2][i]) < 14

    /** The median of each of [planes] over [pixels]. */
    private fun medians(
        planes: Array<DoubleArray>,
        pixels: IntArray,
    ) = DoubleArray(3) { c -> Primitives.median(DoubleArray(pixels.size) { planes[c][pixels[it]] }) }

    /**
     * The [light] glyph [drawn] on [plate] (RGB) without its shadow, the plate's own colour but darker; null if
     * much else is drawn there too.
     */
    private fun withoutShade(
        image: WorkImage,
        drawn: BooleanArray,
        light: BooleanArray,
        plate: DoubleArray,
    ): Plate? {
        val (red, green, blue) = image.rgb
        val square = plate[0] * plate[0] + plate[1] * plate[1] + plate[2] * plate[2]

        fun shade(i: Int): Boolean {
            val k = (red[i] * plate[0] + green[i] * plate[1] + blue[i] * plate[2]) / square
            return k in 0.3..1.0 &&
                abs(red[i] - k * plate[0]) < 0.08 &&
                abs(green[i] - k * plate[1]) < 0.08 &&
                abs(blue[i] - k * plate[2]) < 0.08
        }
        // soft edges mix the colours: only the inside of a shape counts
        val depth = Primitives.distance(drawn, image.size)
        var solid = 0
        var lit = 0
        for (i in depth.indices) {
            if (depth[i] < 2 || shade(i)) continue
            solid++
            if (light[i]) lit++
        }
        if (lit == 0 || lit < 0.9 * solid) return null
        val glyph = BooleanArray(drawn.size) { drawn[it] && !shade(it) }
        // a detail is thicker than the soft edges and the noise, which aren't light either
        val isPlain =
            lit == solid ||
                Primitives.distance(BooleanArray(glyph.size) { glyph[it] && !light[it] }, image.size).none { it >= 3 }
        return Plate(glyph, plate, isPlain)
    }

    /**
     * A plate is about as wide as high, fills its box and is the same turned by 180 degrees (a circle, a squircle, a
     * square). Anything else, a speech bubble or a folder with a light sign on it, is a shape to outline itself.
     */
    private fun plateShaped(
        mask: BooleanArray,
        inside: IntArray,
        size: Int,
    ): Boolean {
        val top = inside.first() / size
        val bottom = inside.last() / size
        var left = size
        var right = 0
        for (i in inside) {
            left = min(left, i % size)
            right = max(right, i % size)
        }
        val width = right - left + 1.0
        val height = bottom - top + 1.0
        if (min(width, height) / max(width, height) <= 0.9 || inside.size / (width * height) <= 0.74) return false
        // the last pixel of the box is the first one turned
        val turned = (top + bottom) * size + left + right
        return inside.count { mask[turned - it] } > 0.97 * inside.size
    }

    fun segment(
        image: WorkImage,
        mask: BooleanArray,
        p: OutlineParams,
    ): IntArray {
        val size = image.size
        val inside = Primitives.indices(mask)
        if (inside.isEmpty()) return IntArray(mask.size)
        val lab = Primitives.lab(blurred(image, 0.8))
        val points = Array(3) { c -> DoubleArray(inside.size) { lab[c][inside[it]] } }
        val assignment = Primitives.kmeans(points, p.clusters).assignment
        val clusters = IntArray(mask.size)
        inside.forEachIndexed { i, pixel -> clusters[pixel] = assignment[i] + 1 }
        val regions = Regions(size, lab, p)
        val minArea = max(4.0, p.minRegion * inside.size)
        var labels = regions.foldSpecks(Primitives.components(clusters, size), minArea)
        val weakBorder = regions.weakBorder(labels)
        labels = regions.mergeWeak(labels, weakBorder)
        labels = regions.foldSmallAndThin(labels, minArea)
        return regions.mergeWeak(labels, weakBorder)
    }

    /** The colours blurred by [sigma], without what is transparent: that has no colour to mix into the icon's edge. */
    private fun blurred(
        image: WorkImage,
        sigma: Double,
    ): Array<DoubleArray> {
        val size = image.size
        val scratch = DoubleArray(size * size)
        if (image.alpha.all { it == 1.0 }) return Array(3) { Primitives.blur(image.rgb[it], size, sigma, scratch) }
        val alpha = Primitives.blur(image.alpha, size, sigma, scratch)
        val premultiplied = DoubleArray(size * size)
        return Array(3) { c ->
            for (i in premultiplied.indices) premultiplied[i] = image.rgb[c][i] * image.alpha[i]
            val plane = Primitives.blur(premultiplied, size, sigma, scratch)
            for (i in plane.indices) plane[i] = if (alpha[i] > 1e-6) plane[i] / alpha[i] else 0.0
            plane
        }
    }
}

/** Region merging on a label map of the picture [lab]. */
internal class Regions(
    private val size: Int,
    private val lab: Array<DoubleArray>,
    private val p: OutlineParams,
) {
    /** The Lab gradient per pixel, 0 until asked for: few pixels ever are. */
    private val gradients = DoubleArray(size * size)

    /**
     * Tiny regions (mostly anti-aliased edge pixels) join their most similar neighbour by colour. Done before
     * comparing borders, so specks don't hide how strong the edge between two big regions is.
     */
    fun foldSpecks(
        start: IntArray,
        minArea: Double,
    ): IntArray {
        var labels = start
        repeat(8) {
            val areas = areas(labels)
            val specks = smallestFirst(areas) { areas[it] < minArea }
            if (specks.isEmpty()) return labels
            val colours = Colours(labels, areas)
            val borders = Borders()
            forEachPair(labels) { a, b, _, _ -> if (a != 0 && b != 0) borders.indexOf(pair(a, b)) }
            val neighbours = Neighbours(borders, areas.size)
            val parent = IntArray(areas.size) { it }
            var folded = false
            for (region in specks) {
                var target = -1
                var best = 0.0
                neighbours.forEach(region) { other, _ ->
                    if (parent[other] == other && areas[other] >= areas[region]) {
                        val d = colours.distance(other, region)
                        if (target < 0 || d < best || (d == best && other < target)) {
                            target = other
                            best = d
                        }
                    }
                }
                if (target < 0) continue
                parent[region] = target
                folded = true
            }
            if (!folded) return labels
            labels = relabel(labels, parent)
        }
        return labels
    }

    /**
     * Agglomerative: repeatedly merges the pair whose whole shared border has the smallest share of strong edge,
     * while that share is below 30 %. An edge is strong from [weakBorder] on. Re-evaluating merged regions avoids
     * chains through smooth gradients.
     */
    fun mergeWeak(
        labels: IntArray,
        weakBorder: Double,
    ): IntArray {
        val borders = borders(labels, weakBorder)
        val parent = IntArray(labels.max() + 1) { it }
        // the border of the region being merged into, by the region on its other side
        val borderTo = IntArray(parent.size) { -1 }
        var merged = false
        while (true) {
            val best = borders.weakest()
            if (best < 0) break
            val a = first(borders.keys[best])
            val b = second(borders.keys[best])
            parent[b] = a
            merged = true
            borders.remove(best)
            for (i in 0 until borders.count) {
                val other = borders.other(i, a)
                if (other >= 0) borderTo[other] = i
            }
            // backwards, so the border moved into a removed one's place has been seen
            for (i in borders.count - 1 downTo 0) {
                val other = borders.other(i, b)
                if (other < 0) continue
                val same = borderTo[other]
                if (same < 0) {
                    borders.keys[i] = pair(a, other)
                } else {
                    borders.add(from = i, to = same)
                    borders.remove(i)
                    // the last border moved to i
                    val moved = if (i < borders.count) borders.other(i, a) else -1
                    if (moved >= 0 && borderTo[moved] == borders.count) borderTo[moved] = i
                }
            }
            borderTo.fill(-1)
        }
        return if (merged) relabel(labels, parent) else labels
    }

    /**
     * The gradient from which an edge between two regions counts: [OutlineParams.weakBorder], less in an icon whose
     * strongest inner edges are weak themselves (dark on dark, pastel on pastel, a tone on its plate): half of their
     * strength, but never so little that shading and noise count.
     */
    fun weakBorder(labels: IntArray): Double {
        // the strength that a stroke long enough to be kept has all along
        val length = (4 * p.minContour * size).toInt()
        var edges = DoubleArray(1024)
        var n = 0
        var strong = 0
        forEachPair(labels) { a, b, i, j ->
            if (a != 0 && b != 0) {
                val edge = max(gradient(i), gradient(j))
                if (edge >= 2 * p.weakBorder && ++strong > length) return p.weakBorder
                if (n == edges.size) edges = edges.copyOf(2 * n)
                edges[n++] = edge
            }
        }
        if (n <= length) return p.weakBorder
        edges.sort(0, n)
        return (edges[n - 1 - length] / 2).coerceIn(min(MIN_BORDER, p.weakBorder), p.weakBorder)
    }

    /**
     * Tiny regions and thin slivers join the neighbour they share the longest border with, of several about as long
     * the most similar one: the soft pixels of an edge then go to the side they belong to, and the border stays on it.
     */
    fun foldSmallAndThin(
        start: IntArray,
        minArea: Double,
    ): IntArray {
        var labels = start
        val thin = p.thin * size
        repeat(6) {
            val areas = areas(labels)
            val inner = BooleanArray(labels.size) { labels[it] != 0 }
            val borders = Borders()
            forEachPair(labels) { a, b, i, j ->
                inner[i] = false
                inner[j] = false
                borders.lengthen(pair(a, b))
            }
            val depth = Primitives.distance(inner, size)
            val thickness = DoubleArray(areas.size)
            for (i in labels.indices) if (depth[i] > thickness[labels[i]]) thickness[labels[i]] = depth[i]
            val neighbours = Neighbours(borders, areas.size)
            val parent = IntArray(areas.size) { it }
            var folded = false
            val colours by lazy(LazyThreadSafetyMode.NONE) { Colours(labels, areas) }
            for (region in smallestFirst(areas) { areas[it] < minArea || 2 * thickness[it] + 1 < thin }) {
                var longest = 0
                neighbours.forEach(region) { other, border ->
                    if (other != 0 && parent[other] == other) longest = max(longest, borders.length[border])
                }
                if (longest == 0) continue
                var target = -1
                neighbours.forEach(region) { other, border ->
                    if (other != 0 && parent[other] == other && borders.length[border] >= 0.8 * longest &&
                        (target < 0 || colours.closer(other, target, region))
                    ) {
                        target = other
                    }
                }
                parent[region] = target
                folded = true
            }
            if (!folded) return labels
            labels = relabel(labels, parent)
        }
        return labels
    }

    private fun areas(labels: IntArray): IntArray {
        val areas = IntArray(labels.max() + 1)
        for (l in labels) areas[l]++
        return areas
    }

    /** The mean colour of every region of [labels], which have these [areas]. */
    private inner class Colours(
        labels: IntArray,
        private val areas: IntArray,
    ) {
        private val sums = lab.map { sums(labels, it, areas.size) }

        /** The squared distance between the colours of [a] and [b]. */
        fun distance(
            a: Int,
            b: Int,
        ): Double {
            var distance = 0.0
            for (sum in sums) {
                val d = sum[a] / areas[a] - sum[b] / areas[b]
                distance += d * d
            }
            return distance
        }

        /** Whether [a] is more like [region] than [b] is; of equally similar ones the first. */
        fun closer(
            a: Int,
            b: Int,
            region: Int,
        ): Boolean {
            val difference = distance(a, region) - distance(b, region)
            return difference < 0 || (difference == 0.0 && a < b)
        }
    }

    /** The sum of [plane] over each region. */
    private fun sums(
        labels: IntArray,
        plane: DoubleArray,
        regions: Int,
    ): DoubleArray {
        val sums = DoubleArray(regions)
        var region = 0
        var sum = 0.0
        for (i in labels.indices) {
            if (labels[i] != region) {
                sums[region] = sum
                region = labels[i]
                sum = sums[region]
            }
            sum += plane[i]
        }
        sums[region] = sum
        return sums
    }

    /** The regions (not the background) that [match], by area, then by number. */
    private inline fun smallestFirst(
        areas: IntArray,
        match: (Int) -> Boolean,
    ): IntArray {
        val keys = LongArray(areas.size)
        var n = 0
        for (region in 1 until areas.size) {
            if (areas[region] > 0 && match(region)) keys[n++] = (areas[region].toLong() shl 32) or region.toLong()
        }
        keys.sort(0, n)
        return IntArray(n) { keys[it].toInt() }
    }

    /**
     * The borders of neighbouring regions (background included) with their length, strong-edge length and judged
     * length. Border pixels near a junction with a third region are not judged: other edges meet there.
     */
    private fun borders(
        labels: IntArray,
        weakBorder: Double,
    ): Borders {
        // only pixels on a border are ever asked
        val junction = ByteArray(labels.size)

        fun nearJunction(i: Int): Boolean {
            if (junction[i] == UNKNOWN) junction[i] = if (nearJunction(labels, i)) YES else NO
            return junction[i] == YES
        }
        val borders = Borders()
        forEachPair(labels) { a, b, i, j ->
            val border = borders.lengthen(pair(a, b))
            // a border with the background is never merged, so it needs no judging
            if (a != 0 && b != 0 && !nearJunction(i) && !nearJunction(j)) {
                borders.judge(border, gradient(i) > weakBorder || gradient(j) > weakBorder)
            }
        }
        return borders
    }

    /** The strength of the Lab gradient at pixel [i]. */
    private fun gradient(i: Int): Double {
        if (gradients[i] == 0.0) {
            var sum = 0.0
            for (plane in lab) {
                val s = Primitives.sobel(plane, size, i)
                sum += s * s
            }
            gradients[i] = sqrt(sum) / 8
        }
        return gradients[i]
    }

    /** At least three different labels (background included) within [radius] of pixel [i]. */
    fun nearJunction(
        labels: IntArray,
        i: Int,
        radius: Int = 2,
    ): Boolean {
        val x = i % size
        val y = i / size
        val first = labels[i]
        var second = first
        for (py in max(y - radius, 0)..min(y + radius, size - 1)) {
            for (j in py * size + max(x - radius, 0)..py * size + min(x + radius, size - 1)) {
                val v = labels[j]
                if (v == first || v == second) continue
                if (second != first) return true
                second = v
            }
        }
        return false
    }

    /** Calls [action] for every horizontally or vertically adjacent pixel pair with different labels. */
    private inline fun forEachPair(
        labels: IntArray,
        action: (a: Int, b: Int, i: Int, j: Int) -> Unit,
    ) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val i = y * size + x
                val label = labels[i]
                if (x + 1 < size && label != labels[i + 1]) action(label, labels[i + 1], i, i + 1)
                if (y + 1 < size && label != labels[i + size]) action(label, labels[i + size], i, i + size)
            }
        }
    }

    companion object {
        private const val MIN_BORDER = 4.0
        private const val UNKNOWN: Byte = 0
        private const val NO: Byte = 1
        private const val YES: Byte = 2

        fun pair(
            a: Int,
            b: Int,
        ): Long = (min(a, b).toLong() shl 32) or max(a, b).toLong()

        fun first(key: Long): Int = (key ushr 32).toInt()

        fun second(key: Long): Int = key.toInt()

        /** Applies the merges in [parent] (itself if none) and numbers the regions 1.. again; the background stays 0. */
        fun relabel(
            labels: IntArray,
            parent: IntArray,
        ): IntArray {
            val root =
                IntArray(parent.size) {
                    var a = it
                    while (parent[a] != a) a = parent[a]
                    a
                }
            val used = BooleanArray(parent.size)
            for (l in labels) used[root[l]] = true
            val compact = IntArray(parent.size)
            var next = 1
            for (r in 1 until parent.size) if (used[r]) compact[r] = next++
            return IntArray(labels.size) { compact[root[labels[it]]] }
        }
    }
}

/** The borders between regions, by [Regions.pair], each with three lengths in pixels. An open-addressing map. */
internal class Borders {
    var count = 0
        private set
    var keys = LongArray(INITIAL)
        private set
    var length = IntArray(INITIAL)
        private set

    /** Of [judged], the length on a strong edge. */
    private var strong = IntArray(INITIAL)
    private var judged = IntArray(INITIAL)

    /** Border + 1 by hash; 0 is free. */
    private var table = IntArray(4 * INITIAL)
    private var last = 0

    /** The border with [key], added if it's new. Only before the first [remove]. */
    fun indexOf(key: Long): Int {
        if (last < count && keys[last] == key) return last
        var slot = slot(key)
        while (table[slot] != 0) {
            last = table[slot] - 1
            if (keys[last] == key) return last
            slot = (slot + 1) and (table.size - 1)
        }
        if (count == keys.size) {
            grow()
            return indexOf(key)
        }
        table[slot] = count + 1
        keys[count] = key
        last = count++
        return last
    }

    /** One more pixel of the border with [key], which is returned. */
    fun lengthen(key: Long): Int {
        val i = indexOf(key)
        length[i]++
        return i
    }

    /** One more pixel of border [i] is judged. */
    fun judge(
        i: Int,
        isStrong: Boolean,
    ) {
        judged[i]++
        if (isStrong) strong[i]++
    }

    private fun slot(key: Long): Int = ((key * HASH) ushr 32).toInt() and (table.size - 1)

    private fun grow() {
        keys = keys.copyOf(2 * count)
        length = length.copyOf(2 * count)
        strong = strong.copyOf(2 * count)
        judged = judged.copyOf(2 * count)
        table = IntArray(2 * table.size)
        for (i in 0 until count) {
            var slot = slot(keys[i])
            while (table[slot] != 0) slot = (slot + 1) and (table.size - 1)
            table[slot] = i + 1
        }
    }

    /** The region on the other side of border [i] of [region], or -1 if it isn't one of its borders. */
    fun other(
        i: Int,
        region: Int,
    ): Int {
        val a = Regions.first(keys[i])
        val b = Regions.second(keys[i])
        return if (a == region) {
            b
        } else if (b == region) {
            a
        } else {
            -1
        }
    }

    /** Adds the lengths of one border to another's. */
    fun add(
        from: Int,
        to: Int,
    ) {
        length[to] += length[from]
        strong[to] += strong[from]
        judged[to] += judged[from]
    }

    /** Removes border [i]; the last one takes its place. */
    fun remove(i: Int) {
        count--
        keys[i] = keys[count]
        length[i] = length[count]
        strong[i] = strong[count]
        judged[i] = judged[count]
    }

    /** The share of strong edge along border [i]; short ones count as strong. */
    fun strongShare(i: Int): Double = if (judged[i] >= 3) strong[i].toDouble() / judged[i] else 1.0

    /** The border (not with the background) with the smallest share of strong edge below [WEAK_SHARE], or -1. */
    fun weakest(): Int {
        var best = -1
        var bestShare = WEAK_SHARE
        for (i in 0 until count) {
            val share = strongShare(i)
            if (Regions.first(keys[i]) == 0 || share >= WEAK_SHARE) continue
            if (best < 0 || share < bestShare || (share == bestShare && keys[i] < keys[best])) {
                best = i
                bestShare = share
            }
        }
        return best
    }

    private companion object {
        const val INITIAL = 64
        const val WEAK_SHARE = 0.3

        /** 2^64 / golden ratio, odd: spreads neighbouring region numbers. */
        const val HASH = -0x61c8864680b583ebL
    }
}

/** The borders of each region, of [regions] in total. */
private class Neighbours(
    private val borders: Borders,
    regions: Int,
) {
    /** Where each region's borders start in [list]; the next region's start is its end. */
    private val starts = IntArray(regions + 1)
    private val list = IntArray(2 * borders.count)

    init {
        for (i in 0 until borders.count) {
            starts[Regions.first(borders.keys[i])]++
            starts[Regions.second(borders.keys[i])]++
        }
        for (r in 1..regions) starts[r] += starts[r - 1]
        for (i in 0 until borders.count) {
            list[--starts[Regions.first(borders.keys[i])]] = i
            list[--starts[Regions.second(borders.keys[i])]] = i
        }
    }

    /** Calls [action] with every neighbour of [region] and their shared border. */
    inline fun forEach(
        region: Int,
        action: (other: Int, border: Int) -> Unit,
    ) {
        for (i in starts[region] until starts[region + 1]) action(borders.other(list[i], region), list[i])
    }
}

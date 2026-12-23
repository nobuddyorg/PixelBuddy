package io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline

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
    /** Alpha mask; fully opaque icons get their background estimated from the border instead. */
    fun foreground(
        image: WorkImage,
        lab: Array<DoubleArray>,
    ): BooleanArray {
        val border = borderIndices(image.size)
        if (border.sumOf { image.alpha[it] } / border.size < 0.9) {
            return BooleanArray(image.alpha.size) { image.alpha[it] > 0.5 }
        }
        val background = DoubleArray(3) { c -> Primitives.median(DoubleArray(border.size) { lab[c][border[it]] }) }
        return BooleanArray(image.alpha.size) { distance(lab, it, background) > 12 }
    }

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

    class Plate(
        val glyph: BooleanArray,
        val colour: DoubleArray,
    )

    /** For "white glyph on a uniform plate" icons: the glyph mask and the plate colour (RGB), otherwise null. */
    fun plateGlyph(
        image: WorkImage,
        lab: Array<DoubleArray>,
        mask: BooleanArray,
    ): Plate? {
        // light, grey pixels: without enough of them there is no glyph, whatever the plate
        val light = BooleanArray(mask.size) { mask[it] && lab[0][it] > 82 && hypot(lab[1][it], lab[2][it]) < 14 }
        val inside = Primitives.indices(mask)
        if (inside.isEmpty() || light.count { it }.toDouble() / inside.size <= 0.03) return null
        val plate = DoubleArray(3) { c -> Primitives.median(DoubleArray(inside.size) { lab[c][inside[it]] }) }
        val nearPlate = BooleanArray(mask.size) { mask[it] && distance(lab, it, plate) < 12 }
        val glyph = BooleanArray(mask.size) { light[it] && !nearPlate[it] }
        val share = glyph.count { it }.toDouble() / inside.size
        val plateShare = nearPlate.count { it }.toDouble() / inside.size
        if (plateShare <= 0.5 || share <= 0.03 || share >= 0.45 || hypot(plate[1], plate[2]) <= 10) return null
        val plated = Primitives.indices(nearPlate)
        val colour = DoubleArray(3) { c -> Primitives.median(DoubleArray(plated.size) { image.rgb[c][plated[it]] }) }
        return Plate(glyph, colour)
    }

    private fun distance(
        lab: Array<DoubleArray>,
        i: Int,
        to: DoubleArray,
    ): Double {
        val l = lab[0][i] - to[0]
        val a = lab[1][i] - to[1]
        val b = lab[2][i] - to[2]
        return sqrt(l * l + a * a + b * b)
    }

    fun segment(
        image: WorkImage,
        mask: BooleanArray,
        p: OutlineParams,
    ): IntArray {
        val size = image.size
        val inside = Primitives.indices(mask)
        if (inside.isEmpty()) return IntArray(mask.size)
        val lab = Primitives.lab(Array(3) { Primitives.blur(image.rgb[it], size, 0.8) })
        val points = Array(3) { c -> DoubleArray(inside.size) { lab[c][inside[it]] } }
        val assignment = Primitives.kmeans(points, p.clusters).assignment
        val clusters = IntArray(mask.size)
        inside.forEachIndexed { i, pixel -> clusters[pixel] = assignment[i] + 1 }
        val regions = Regions(size, lab, p)
        val minArea = max(4.0, p.minRegion * inside.size)
        var labels = Primitives.components(clusters, size)
        labels = regions.foldSpecks(labels, minArea)
        labels = regions.mergeWeak(labels)
        labels = regions.foldSmallAndThin(labels, minArea)
        return regions.mergeWeak(labels)
    }
}

/** Region merging on a label map of the picture [lab]. */
internal class Regions(
    private val size: Int,
    private val lab: Array<DoubleArray>,
    private val p: OutlineParams,
) {
    /** Per pixel: the Lab gradient there is a strong edge; [UNKNOWN] until asked, few pixels ever are. */
    private val strong = ByteArray(size * size)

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
            val sums = lab.map { sums(labels, it, areas.size) }

            fun colourDistance(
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
                        val d = colourDistance(other, region)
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
     * while that share is below 30 %. Re-evaluating merged regions avoids chains through smooth gradients.
     */
    fun mergeWeak(labels: IntArray): IntArray {
        val borders = borders(labels)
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

    /** Tiny regions and thin slivers join the neighbour they share the longest border with. */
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
            for (region in smallestFirst(areas) { areas[it] < minArea || 2 * thickness[it] + 1 < thin }) {
                var target = -1
                var longest = 0
                neighbours.forEach(region) { other, border ->
                    val length = borders.length[border]
                    if (other != 0 && parent[other] == other &&
                        (length > longest || (length == longest && other > target))
                    ) {
                        target = other
                        longest = length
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

    private fun areas(labels: IntArray): IntArray {
        val areas = IntArray(labels.max() + 1)
        for (l in labels) areas[l]++
        return areas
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
    private fun borders(labels: IntArray): Borders {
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
                borders.judge(border, isStrong(i) || isStrong(j))
            }
        }
        return borders
    }

    private fun isStrong(i: Int): Boolean {
        if (strong[i] == UNKNOWN) {
            var sum = 0.0
            for (plane in lab) {
                val s = Primitives.sobel(plane, size, i)
                sum += s * s
            }
            strong[i] = if (sqrt(sum) / 8 > p.weakBorder) YES else NO
        }
        return strong[i] == YES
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

package io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline

import kotlin.math.cbrt
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Image primitives on square planes (`size * size` values, row by row): Lab conversion, Gaussian blur, Sobel,
 * connected components, distance transform and k-means. Ported from the Python prototype of #29 (removed in #263).
 */
internal object Primitives {
    /** sRGB 0..1 to CIE Lab (D65), written to [out]. */
    fun lab(
        r: Double,
        g: Double,
        b: Double,
        out: DoubleArray,
    ) {
        val lr = linear(r)
        val lg = linear(g)
        val lb = linear(b)
        val fx = labF((0.4124 * lr + 0.3576 * lg + 0.1805 * lb) / 0.95047)
        val fy = labF(0.2126 * lr + 0.7152 * lg + 0.0722 * lb)
        val fz = labF((0.0193 * lr + 0.1192 * lg + 0.9505 * lb) / 1.08883)
        out[0] = 116 * fy - 16
        out[1] = 500 * (fx - fy)
        out[2] = 200 * (fy - fz)
    }

    /** Lab planes of three RGB planes. A pixel like the one before it (flat areas) keeps that one's values. */
    fun lab(rgb: Array<DoubleArray>): Array<DoubleArray> {
        val (red, green, blue) = rgb
        val lightness = DoubleArray(red.size)
        val a = DoubleArray(red.size)
        val b = DoubleArray(red.size)
        val tmp = DoubleArray(3)
        for (i in red.indices) {
            if (i == 0 || red[i] != red[i - 1] || green[i] != green[i - 1] || blue[i] != blue[i - 1]) {
                lab(red[i], green[i], blue[i], tmp)
            }
            lightness[i] = tmp[0]
            a[i] = tmp[1]
            b[i] = tmp[2]
        }
        return arrayOf(lightness, a, b)
    }

    /** sRGB to linear, from a table with linear interpolation (`pow` per pixel is slow on phones). */
    private fun linear(c: Double): Double {
        val t = c.coerceIn(0.0, 1.0) * LINEAR_STEPS
        val i = t.toInt().coerceAtMost(LINEAR_STEPS - 1)
        return LINEAR[i] + (t - i) * (LINEAR[i + 1] - LINEAR[i])
    }

    private const val LINEAR_STEPS = 1024
    private val LINEAR =
        DoubleArray(LINEAR_STEPS + 1) {
            val c = it.toDouble() / LINEAR_STEPS
            if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }

    private fun labF(t: Double): Double = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116

    /** Normalised Gaussian weights for offsets `-radius..radius`. */
    fun kernel(
        sigma: Double,
        radius: Int = max(1, (3 * sigma).roundToInt()),
    ): DoubleArray {
        val k = DoubleArray(2 * radius + 1) { i -> (i - radius).toDouble().let { exp(-it * it / (2 * sigma * sigma)) } }
        val sum = k.sum()
        for (i in k.indices) k[i] /= sum
        return k
    }

    /** Separable Gaussian blur, edges clamped. [scratch] is overwritten; several blurs can share it. */
    fun blur(
        plane: DoubleArray,
        size: Int,
        sigma: Double,
        scratch: DoubleArray = DoubleArray(plane.size),
    ): DoubleArray {
        if (sigma <= 0) return plane.copyOf()
        val k = kernel(sigma)
        val r = k.size / 2
        val line = DoubleArray(size + 2 * r)
        // a whole row at a time, for the columns too: along the memory
        scratch.fill(0.0)
        for (y in 0 until size) {
            val row = y * size
            line.fill(plane[row], 0, r)
            plane.copyInto(line, r, row, row + size)
            line.fill(plane[row + size - 1], r + size)
            for (j in k.indices) {
                val weight = k[j]
                for (x in 0 until size) scratch[row + x] += weight * line[x + j]
            }
        }
        val out = DoubleArray(plane.size)
        for (y in 0 until size) {
            val row = y * size
            for (j in k.indices) {
                val weight = k[j]
                val from = (y + j - r).coerceIn(0, size - 1) * size
                for (x in 0 until size) out[row + x] += weight * scratch[from + x]
            }
        }
        return out
    }

    /**
     * Gaussian approximated by three box blurs (running sums, so the cost doesn't grow with [sigma]); edges clamped.
     * Used for the wide glow, where the exact kernel would be slow and the difference is invisible. [scratch] is
     * overwritten; several blurs can share it.
     */
    fun fastBlur(
        plane: DoubleArray,
        size: Int,
        sigma: Double,
        scratch: DoubleArray = DoubleArray(plane.size),
    ): DoubleArray {
        if (sigma <= 0) return plane.copyOf()
        // box widths for three passes (Kovesi): the variances add up to sigma^2
        val ideal = sqrt(12 * sigma * sigma / BOXES + 1)
        var lower = ideal.toInt()
        if (lower % 2 == 0) lower--
        val upper = lower + 2
        val m =
            ((12 * sigma * sigma - BOXES * lower * lower - 4 * BOXES * lower - 3 * BOXES) / (-4 * lower - 4))
                .roundToInt()
        val out = DoubleArray(plane.size)
        var current = plane
        for (pass in 0 until BOXES) {
            val radius = ((if (pass < m) lower else upper) - 1) / 2
            if (radius <= 0) continue
            boxRows(current, scratch, size, radius)
            boxColumns(scratch, out, size, radius)
            current = out
        }
        return current
    }

    private const val BOXES = 3

    /** Box blur of [radius] along the rows of [plane], into [out]. */
    private fun boxRows(
        plane: DoubleArray,
        out: DoubleArray,
        size: Int,
        radius: Int,
    ) {
        val scale = 1.0 / (2 * radius + 1)
        for (row in plane.indices step size) {
            val last = row + size - 1
            var sum = 0.0
            for (i in row - radius..row + radius) sum += plane[min(max(i, row), last)]
            // the middle, where neither end is clamped, on its own
            val left = min(row + radius, last)
            val right = max(left, last - radius)
            for (i in row until left) {
                out[i] = sum * scale
                sum += plane[min(i + radius + 1, last)] - plane[row]
            }
            for (i in left until right) {
                out[i] = sum * scale
                sum += plane[i + radius + 1] - plane[i - radius]
            }
            for (i in right..last) {
                out[i] = sum * scale
                sum += plane[last] - plane[max(i - radius, row)]
            }
        }
    }

    /** Box blur of [radius] along the columns of [plane], into [out]: a running sum per column, row after row. */
    private fun boxColumns(
        plane: DoubleArray,
        out: DoubleArray,
        size: Int,
        radius: Int,
    ) {
        val scale = 1.0 / (2 * radius + 1)
        val sums = DoubleArray(size)
        for (i in -radius..radius) {
            val row = i.coerceIn(0, size - 1) * size
            for (x in 0 until size) sums[x] += plane[row + x]
        }
        for (y in 0 until size) {
            val row = y * size
            val entering = min(y + radius + 1, size - 1) * size
            val leaving = max(y - radius, 0) * size
            for (x in 0 until size) {
                val sum = sums[x]
                out[row + x] = sum * scale
                sums[x] = sum + (plane[entering + x] - plane[leaving + x])
            }
        }
    }

    /** Sobel gradient magnitude of [plane] at pixel [i], edges clamped. */
    fun sobel(
        plane: DoubleArray,
        size: Int,
        i: Int,
    ): Double {
        val x = i % size
        val row = i - x
        val above = if (row > 0) row - size else row
        val below = if (row < plane.size - size) row + size else row
        val left = if (x > 0) x - 1 else x
        val right = if (x < size - 1) x + 1 else x
        val gx =
            plane[above + right] + 2 * plane[row + right] + plane[below + right] -
                (plane[above + left] + 2 * plane[row + left] + plane[below + left])
        val gy =
            plane[below + left] + 2 * plane[below + x] + plane[below + right] -
                (plane[above + left] + 2 * plane[above + x] + plane[above + right])
        return sqrt(gx * gx + gy * gy)
    }

    /** 4-connected components of equal values; 0 stays 0 (background), components are numbered from 1. */
    fun components(
        values: IntArray,
        size: Int,
    ): IntArray {
        val out = IntArray(values.size)
        val queue = IntArray(values.size)
        var next = 1
        for (start in values.indices) {
            if (values[start] == 0 || out[start] != 0) continue
            val value = values[start]
            out[start] = next
            var head = 0
            var tail = 0
            queue[tail++] = start
            while (head < tail) {
                val i = queue[head++]
                val x = i % size
                val y = i / size
                for (d in 0 until 4) {
                    val j =
                        when (d) {
                            0 -> if (y > 0) i - size else -1
                            1 -> if (y < size - 1) i + size else -1
                            2 -> if (x > 0) i - 1 else -1
                            else -> if (x < size - 1) i + 1 else -1
                        }
                    if (j >= 0 && out[j] == 0 && values[j] == value) {
                        out[j] = next
                        queue[tail++] = j
                    }
                }
            }
            next++
        }
        return out
    }

    /** Chamfer (3-4) distance in pixels from each `true` pixel to the nearest `false` pixel or the border. */
    fun distance(
        mask: BooleanArray,
        size: Int,
    ): DoubleArray {
        // a border of zeros around the image, so no pixel has to check for the edge
        val w = size + 2
        val d = IntArray(w * w)
        for (y in 0 until size) {
            for (x in 0 until size) if (mask[y * size + x]) d[(y + 1) * w + x + 1] = FAR
        }
        for (y in 1..size) {
            for (i in y * w + 1..y * w + size) {
                if (d[i] == 0) continue
                d[i] = min(d[i], min(min(d[i - w], d[i - 1]) + 3, min(d[i - w - 1], d[i - w + 1]) + 4))
            }
        }
        for (y in size downTo 1) {
            for (i in y * w + size downTo y * w + 1) {
                if (d[i] == 0) continue
                d[i] = min(d[i], min(min(d[i + w], d[i + 1]) + 3, min(d[i + w + 1], d[i + w - 1]) + 4))
            }
        }
        val out = DoubleArray(mask.size)
        for (y in 0 until size) {
            for (x in 0 until size) out[y * size + x] = d[(y + 1) * w + x + 1] / 3.0
        }
        return out
    }

    private const val FAR = 1_000_000_000

    class Clusters(
        val centres: Array<DoubleArray>,
        val assignment: IntArray,
    )

    /**
     * Deterministic weighted k-means with k-means++ initialisation and a fixed seed. [points] holds one array per
     * dimension, at most three. Centres are fitted on at most [sample] evenly spaced points, then every point is
     * assigned. Stops before [iterations] once no point changes its cluster.
     */
    fun kmeans(
        points: Array<DoubleArray>,
        k: Int,
        weights: DoubleArray? = null,
        iterations: Int = 12,
        seed: Int = 7,
        sample: Int = 4096,
    ): Clusters {
        val all = points[0].size
        val stride = max(1, all / sample)
        val n = (all + stride - 1) / stride
        val planes = Array(3) { d -> points.getOrNull(d) ?: DoubleArray(all) }
        val fit = Array(3) { d -> DoubleArray(n) { planes[d][it * stride] } }
        val (x, y, z) = fit
        val w = DoubleArray(n) { weights?.get(it * stride) ?: 1.0 }
        val random = Random(seed)
        val centres = Centres(min(k, n))
        var chosen = 0
        for (i in 1 until n) if (w[i] > w[chosen]) chosen = i
        val nearest = DoubleArray(n) { Double.MAX_VALUE }
        while (true) {
            centres.add(x[chosen], y[chosen], z[chosen])
            for (i in 0 until n) nearest[i] = min(nearest[i], centres.distance(centres.count - 1, x[i], y[i], z[i]))
            if (centres.count >= min(k, n)) break
            var total = 0.0
            for (i in 0 until n) total += nearest[i] * w[i]
            if (total == 0.0) break
            var target = random.nextDouble() * total
            for (i in 0 until n) {
                val p = nearest[i] * w[i]
                if (p <= 0) continue
                chosen = i
                target -= p
                if (target < 0) break
            }
        }
        val assignment = IntArray(n)
        val sums = Array(3) { DoubleArray(centres.count) }
        val totals = DoubleArray(centres.count)
        for (iteration in 0 until iterations) {
            // the same clusters give the same centres again
            if (!centres.assign(fit, assignment) && iteration > 0) break
            totals.fill(0.0)
            for (i in 0 until n) totals[assignment[i]] += w[i]
            for (d in 0 until 3) {
                val sum = sums[d]
                val values = fit[d]
                sum.fill(0.0)
                for (i in 0 until n) sum[assignment[i]] += values[i] * w[i]
            }
            for (c in 0 until centres.count) {
                val total = totals[c]
                if (total > 0) centres.set(c, sums[0][c] / total, sums[1][c] / total, sums[2][c] / total)
            }
        }
        val result = IntArray(all)
        centres.assign(planes, result)
        return Clusters(Array(centres.count) { centres.get(it, points.size) }, result)
    }

    /** The cluster centres of [kmeans], one array per dimension. */
    private class Centres(
        capacity: Int,
    ) {
        private val xs = DoubleArray(capacity)
        private val ys = DoubleArray(capacity)
        private val zs = DoubleArray(capacity)
        var count = 0
            private set

        fun add(
            x: Double,
            y: Double,
            z: Double,
        ) = set(count++, x, y, z)

        fun set(
            c: Int,
            x: Double,
            y: Double,
            z: Double,
        ) {
            xs[c] = x
            ys[c] = y
            zs[c] = z
        }

        fun get(
            c: Int,
            dimensions: Int,
        ): DoubleArray = doubleArrayOf(xs[c], ys[c], zs[c]).copyOf(dimensions)

        /** Squared distance of a point to centre [c]. */
        fun distance(
            c: Int,
            x: Double,
            y: Double,
            z: Double,
        ): Double {
            val dx = x - xs[c]
            val dy = y - ys[c]
            val dz = z - zs[c]
            return dx * dx + dy * dy + dz * dz
        }

        /**
         * Writes the nearest centre of every point into [out], the first of equally near ones; true if one changed.
         * It starts from the centre [out] has, so most others are ruled out by their first coordinate.
         */
        fun assign(
            points: Array<DoubleArray>,
            out: IntArray,
        ): Boolean {
            val (px, py, pz) = points
            var changed = false
            for (i in out.indices) {
                val x = px[i]
                val y = py[i]
                val z = pz[i]
                val best =
                    if (i > 0 && x == px[i - 1] && y == py[i - 1] && z == pz[i - 1]) {
                        out[i - 1]
                    } else {
                        nearest(x, y, z, out[i])
                    }
                if (best != out[i]) {
                    out[i] = best
                    changed = true
                }
            }
            return changed
        }

        private fun nearest(
            x: Double,
            y: Double,
            z: Double,
            start: Int,
        ): Int {
            var best = start
            var bestDistance = distance(start, x, y, z)
            for (c in 0 until count) {
                val dx = x - xs[c]
                var d = dx * dx
                if (d > bestDistance) continue
                val dy = y - ys[c]
                d += dy * dy
                if (d > bestDistance) continue
                val dz = z - zs[c]
                d += dz * dz
                if (d < bestDistance || (d == bestDistance && c < best)) {
                    best = c
                    bestDistance = d
                }
            }
            return best
        }
    }

    /** Indices of the `true` entries. */
    fun indices(mask: BooleanArray): IntArray {
        val out = IntArray(mask.count { it })
        var next = 0
        for (i in mask.indices) if (mask[i]) out[next++] = i
        return out
    }

    /** Median of [values] (mean of the two middle ones for an even count), which end up in another order. */
    fun median(values: DoubleArray): Double {
        // quickselect: narrows down to the part with the middle instead of sorting it all
        val mid = values.size / 2
        var from = 0
        var to = values.size - 1
        while (from < to) {
            val pivot = values[mid]
            var i = from
            var j = to
            while (i <= j) {
                while (values[i] < pivot) i++
                while (values[j] > pivot) j--
                if (i > j) break
                val swapped = values[i]
                values[i++] = values[j]
                values[j--] = swapped
            }
            if (j < mid) from = i
            if (i > mid) to = j
        }
        if (values.size % 2 == 1) return values[mid]
        var below = values[0]
        for (i in 1 until mid) below = max(below, values[i])
        return (below + values[mid]) / 2
    }
}

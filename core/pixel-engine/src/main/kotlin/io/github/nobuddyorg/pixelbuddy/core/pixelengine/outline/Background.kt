package io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline

import kotlin.math.sqrt

/** Finds what is behind the drawing in an opaque picture: one colour or a gradient, also with a little noise. */
internal object Background {
    /** A step in Lab from the background to something drawn on it. */
    const val STEP = 12.0

    /** How much the colour of a background gradient may change from one pixel to the next. */
    private const val FOLLOW = 1.0

    /**
     * The background is everything reached from [edge] without a [step] in colour, plus what is not [solid]. The
     * reference colour follows the (smoothed) picture slowly on the way, so a gradient is one background, not a stroke
     * where it leaves its median colour. What it can't reach but has the colour of the background around it (the hole
     * of a ring) belongs to it too.
     */
    fun find(
        lab: Array<DoubleArray>,
        size: Int,
        solid: BooleanArray,
        edge: IntArray,
        step: Double,
    ): BooleanArray {
        val start = DoubleArray(3) { c -> Primitives.median(DoubleArray(edge.size) { lab[c][edge[it]] }) }
        val scratch = DoubleArray(solid.size)
        val references = References(lab, Array(3) { Primitives.blur(lab[it], size, 1.2, scratch) }, size)
        val background = BooleanArray(solid.size) { !solid[it] }
        val queue = IntArray(solid.size)
        var tail = 0
        val closest = edge.minBy { distance(lab, it, start) }
        for (i in edge) {
            if (background[i] || (i != closest && distance(lab, i, start) >= step)) continue
            background[i] = true
            references.start(i, smooth = distance(references.smooth, i, start) < step)
            queue[tail++] = i
        }
        var head = 0
        val colour = DoubleArray(3)
        while (head < tail) {
            val from = queue[head++]
            references.read(from, colour)
            forEachNeighbour(from, size) { i ->
                if (!background[i]) {
                    val difference = distance(lab, i, colour)
                    if (difference < step) {
                        background[i] = true
                        // only a slope is followed: at the soft edge of a shape the colour would drift to the shape's
                        val follow = difference < step / 4 && distance(references.smooth, i, colour) < FOLLOW
                        references.set(i, from, follow)
                        queue[tail++] = i
                    }
                }
            }
        }
        addHoles(background, solid, references, step)
        return background
    }

    /** The background's colour at every pixel reached: an index into the picture itself, not three more planes. */
    private class References(
        val lab: Array<DoubleArray>,
        val smooth: Array<DoubleArray>,
        val size: Int,
    ) {
        /** The pixel of [smooth] with the colour, or the inverse of the one of [lab]. */
        private val source = IntArray(size * size)

        fun start(
            i: Int,
            smooth: Boolean,
        ) {
            source[i] = if (smooth) i else i.inv()
        }

        fun set(
            i: Int,
            from: Int,
            follow: Boolean,
        ) {
            source[i] = if (follow) i else source[from]
        }

        fun read(
            i: Int,
            out: DoubleArray,
        ) {
            val at = source[i]
            for (c in 0 until 3) out[c] = if (at >= 0) smooth[c][at] else lab[c][at.inv()]
        }
    }

    /**
     * Adds the pixels with about the colour the background has around them: the mean of the straight lines between the
     * background pixels left and right and those above and below, the nearer ones counting more.
     */
    private fun addHoles(
        background: BooleanArray,
        solid: BooleanArray,
        references: References,
        step: Double,
    ) {
        val size = references.size
        // the nearest background pixels before each pixel, -1 without one; those after it are found on the way back
        val left = IntArray(solid.size)
        val above = IntArray(solid.size)
        for (i in solid.indices) {
            left[i] = if (i % size == 0) -1 else nearest(i - 1, left, background, solid)
            above[i] = if (i < size) -1 else nearest(i - size, above, background, solid)
        }
        val below = IntArray(size) { -1 }
        var right = -1
        val mean = WeightedMean(references)
        for (i in solid.indices.reversed()) {
            val x = i % size
            if (x == size - 1) right = -1
            if (!background[i]) {
                mean.clear()
                mean.add(left[i], i - left[i])
                mean.add(right, right - i)
                mean.add(above[i], (i - above[i]) / size)
                mean.add(below[x], (below[x] - i) / size)
                background[i] = mean.isKnown && distance(references.lab, i, mean.value()) < step
            } else if (solid[i]) {
                right = i
                below[x] = i
            }
        }
    }

    private fun nearest(
        before: Int,
        nearest: IntArray,
        background: BooleanArray,
        solid: BooleanArray,
    ): Int = if (background[before] && solid[before]) before else nearest[before]

    /** The mean colour of background pixels, by how near they are. */
    private class WeightedMean(
        private val references: References,
    ) {
        private val sums = DoubleArray(3)
        private val colour = DoubleArray(3)
        private var weights = 0.0

        val isKnown: Boolean get() = weights > 0

        fun clear() {
            sums.fill(0.0)
            weights = 0.0
        }

        /** Nothing for a [pixel] of -1. */
        fun add(
            pixel: Int,
            distance: Int,
        ) {
            if (pixel < 0) return
            val weight = 1.0 / distance
            references.read(pixel, colour)
            for (c in 0 until 3) sums[c] += weight * colour[c]
            weights += weight
        }

        fun value(): DoubleArray {
            for (c in 0 until 3) colour[c] = sums[c] / weights
            return colour
        }
    }

    private inline fun forEachNeighbour(
        i: Int,
        size: Int,
        action: (Int) -> Unit,
    ) {
        val x = i % size
        if (i >= size) action(i - size)
        if (i < size * (size - 1)) action(i + size)
        if (x > 0) action(i - 1)
        if (x < size - 1) action(i + 1)
    }

    /** The distance in colour from pixel [i] of [lab] to [colour]. */
    fun distance(
        lab: Array<DoubleArray>,
        i: Int,
        colour: DoubleArray,
    ): Double {
        val l = lab[0][i] - colour[0]
        val a = lab[1][i] - colour[1]
        val b = lab[2][i] - colour[2]
        return sqrt(l * l + a * a + b * b)
    }
}

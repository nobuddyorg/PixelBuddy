package io.github.nobuddyorg.pixelbuddy.feature.home

/**
 * How the search rises over home, fitting the look (#352): in the pixel look a wall of blocks with a lit skyline, pixel
 * sparks flying off it and scanlines sweeping ahead of it, home lifting in steps of the pixel grid; in the clean look a
 * smooth curtain with a soft glowing edge, home easing up and shrinking a little; in between ([Mixed]) the blocks and a
 * few sparks, home lifting smoothly. With animations turned off ([Still]) the backdrop only fades in. Pure, so it is
 * tested without drawing.
 */
internal enum class SearchRise(
    /** The wall rises in blocks with a ragged skyline; else as a straight curtain. */
    val blocks: Boolean,
    /** How many pixel sparks fly up off the edge at most. */
    val sparks: Int,
    /** Scanlines sweep just ahead of the edge, like a picture tube's beam. */
    val sweep: Boolean,
    /** Home lifts in steps of the pixel grid instead of smoothly. */
    val stepped: Boolean,
    /** Home shrinks a little as it lifts. */
    val shrinks: Boolean,
    /** Anything moves: home lifts, the search rises, the edge glows. Else the backdrop and the search only fade. */
    val moves: Boolean,
) {
    Pixel(blocks = true, sparks = 20, sweep = true, stepped = true, shrinks = false, moves = true),
    Mixed(blocks = true, sparks = 10, sweep = false, stepped = false, shrinks = false, moves = true),
    Smooth(blocks = false, sparks = 0, sweep = false, stepped = false, shrinks = true, moves = true),
    Still(blocks = false, sparks = 0, sweep = false, stepped = false, shrinks = false, moves = false),
    ;

    companion object {
        /**
         * The rise for a look: [Still] with animations turned off; [Pixel] with the pixel font, as in "How retro?"
         * Retro; [Smooth] once most of the rest is smooth (round corners, smooth symbols, no dithering), as in Clean;
         * else [Mixed].
         */
        fun of(
            pixelFont: Boolean,
            dithering: Boolean,
            smoothSymbols: Boolean,
            roundCorners: Boolean,
            reducedMotion: Boolean,
        ): SearchRise {
            val pixels = (if (dithering) 1 else 0) + (if (smoothSymbols) 0 else 1) + (if (roundCorners) 0 else 1)
            return when {
                reducedMotion -> Still
                pixelFont -> Pixel
                pixels >= 2 -> Mixed
                else -> Smooth
            }
        }
    }
}

/**
 * The pixel sparks that fly up off the rising wall (#352) and the flicker along the bottom while a pull starts. Each
 * spark has a fixed column, start and speed from a hash of its number, no random numbers: the same rise always looks
 * the same, and a frame needs nothing new. Pure, so it is tested without drawing.
 */
internal object WallSparks {
    /** How many times the quickest spark flies up while the wall rises over the whole screen. */
    const val LAPS = 4f

    /** Which of [columns] spark [i] flies up from. */
    fun column(
        i: Int,
        columns: Int,
    ): Int = (hash(i, 1) * columns).toInt().coerceIn(0, (columns - 1).coerceAtLeast(0))

    /** Where in its column spark [i] is, in thirds of a block: 0, 1 or 2. */
    fun third(i: Int): Int = (hash(i, 2) * 3).toInt().coerceIn(0, 2)

    /**
     * How far spark [i] has flown at [cover], 0 (on the edge) to 1 (gone): it flies up and fades, and then starts
     * again from the edge, [LAPS] times while the wall rises (half that for the slowest).
     */
    fun life(
        i: Int,
        cover: Float,
    ): Float {
        val speed = 0.5f + 0.5f * hash(i, 3)
        val t = cover.coerceIn(0f, 1f) * LAPS * speed + hash(i, 4)
        return t - t.toInt()
    }

    /** How bright spark [i] is at [cover]: fading as it flies, and all of them only while the wall rises. */
    fun alpha(
        i: Int,
        cover: Float,
    ): Float = (1f - life(i, cover)) * rising(cover)

    /** Whether spark [i] is drawn in the lighter tint, not the accent: a few, so the sparks twinkle. */
    fun light(i: Int): Boolean = hash(i, 5) < 0.35f

    /**
     * How strong the effects at the edge are at [cover]: none at rest, quickly full once the wall moves, gone again as
     * it reaches the top, so nothing is left over the search.
     */
    fun rising(cover: Float): Float {
        val c = cover.coerceIn(0f, 1f)
        return minOf(1f, c * RISE_IN, (1f - c) * RISE_OUT)
    }

    /**
     * How strongly the edge itself is lit at [cover]: fully from the first block on, fading only as it nears the top,
     * so it doesn't stop as a lit band over the search when a pull holds it there.
     */
    fun lit(cover: Float): Float = ((1f - cover.coerceIn(0f, 1f)) * LIT_OUT).coerceAtMost(1f)

    /** A column's brightness, 0 to 1, along the bottom at a [step] of the pull: it changes as the finger moves. */
    fun flicker(
        column: Int,
        step: Int,
    ): Float = hash(column * 31 + step * 7919, 6)

    /** A number from 0 until 1, the same for the same [i] and [salt], well spread. */
    private fun hash(
        i: Int,
        salt: Int,
    ): Float {
        var x = i * -0x61c88647 + salt * 0x27d4eb2d
        x = (x xor (x ushr 15)) * 0x2c1b3c6d
        x = (x xor (x ushr 12)) * 0x297a2d39
        x = x xor (x ushr 15)
        return (x ushr 8) / (1 shl 24).toFloat()
    }

    private const val RISE_IN = 12f
    private const val RISE_OUT = 6f
    private const val LIT_OUT = 12f
}

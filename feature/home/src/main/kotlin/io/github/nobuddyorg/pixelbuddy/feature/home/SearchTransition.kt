package io.github.nobuddyorg.pixelbuddy.feature.home

import kotlin.math.roundToInt

/**
 * How the search covers home (#86, #87, #112): one progress, 0 (home) to 1 (search), for the blocks, home and the
 * search. It follows the finger while it pulls, then the rise. Pure, so it is tested without drawing.
 */
internal object SearchTransition {
    /** A pull covers the whole screen at this many swipe distances. */
    const val PULL_SPAN = 3f

    /** The blocks rise over the whole screen in this long at the slowest; from a pull, only the rest of the way. */
    const val REVEAL_MILLIS = 280

    /** The quickest the blocks rise over the whole screen, however fast the fling (#87). */
    const val FASTEST_REVEAL_MILLIS = 120

    /**
     * How far the blocks have risen for a pull of [px]: a third of the way at the swipe [threshold], so the rest rises
     * on release.
     */
    fun pullProgress(
        px: Float,
        threshold: Float,
    ): Float = (px / (threshold * PULL_SPAN)).coerceIn(0f, 1f)

    /** Home fades out as the search fades in: the two mirror each other (#86), so home is mostly gone early too. */
    fun homeAlpha(cover: Float): Float = 1f - searchAlpha(cover)

    /**
     * The search fades in on an ease-out curve, not evenly (#112): it shows early, half there at the swipe threshold
     * (a third of the way), and then completes quickly, so a pull shows at once what letting go opens.
     */
    fun searchAlpha(cover: Float): Float {
        val rest = 1f - cover.coerceIn(0f, 1f)
        return 1f - rest * rest
    }

    /**
     * How far below its place the search is at [cover], in px: [span] (the pull's whole way, [PULL_SPAN] swipe
     * distances) at 0, none at 1. So during a pull it rises exactly with the finger, and then on at the finger's
     * speed (#87, #112).
     */
    fun panelOffset(
        cover: Float,
        span: Float,
    ): Float = (1f - cover.coerceIn(0f, 1f)) * span

    /**
     * How long the blocks take from [from] to the top: at [speed] (cover per second, the finger's speed when it let
     * go), but no slower than the whole screen in [REVEAL_MILLIS] and no quicker than in [FASTEST_REVEAL_MILLIS]. So a
     * fling carries on as fast as it went, instead of a fixed time that ignores it (#87).
     */
    fun revealMillis(
        from: Float,
        speed: Float,
    ): Int {
        val rest = (1f - from).coerceIn(0f, 1f)
        val pace = speed.coerceIn(1000f / REVEAL_MILLIS, 1000f / FASTEST_REVEAL_MILLIS)
        return (rest / pace * 1000f).roundToInt()
    }

    /**
     * How a vertical swipe on home ends, with [distance] and [velocity] finger down positive (px, px/s): past the
     * [threshold], or quicker than [minVelocity] the same way, it acts. The header and the favorites use the same rule
     * (#87).
     */
    fun swipeEnd(
        distance: Float,
        velocity: Float,
        threshold: Float,
        minVelocity: Float,
    ): SwipeEnd =
        when {
            distance < -threshold || (distance < 0f && velocity < -minVelocity) -> SwipeEnd.Up
            distance > threshold || (distance > 0f && velocity > minVelocity) -> SwipeEnd.Down
            else -> SwipeEnd.None
        }
}

/** What a vertical swipe on home does when the finger lifts. */
internal enum class SwipeEnd { Up, Down, None }

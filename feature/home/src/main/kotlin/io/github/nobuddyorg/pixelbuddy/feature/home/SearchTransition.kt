package io.github.nobuddyorg.pixelbuddy.feature.home

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * How the search covers home (#86, #87, #112): one progress, 0 (home) to 1 (search), for the blocks, home and the
 * search. It follows the finger while it pulls, then the rise. The first stretch of a pull, up to the swipe threshold,
 * changes nothing on screen: a short swipe up leaves home as it was. At the threshold, with the click, home's lead
 * comes in ([leadTarget], #352), a nudge and a glow along the bottom, and the search only shows from there, once
 * letting go would open it. Pure, so it is tested without drawing.
 */
internal object SearchTransition {
    /** Past the swipe threshold, a pull covers the whole screen in this many swipe distances more. */
    const val PULL_SPAN = 3f

    /** The blocks rise over the whole screen in this long at the slowest; from a pull, only the rest of the way. */
    const val REVEAL_MILLIS = 280

    /** The quickest the blocks rise over the whole screen, however fast the fling (#87). */
    const val FASTEST_REVEAL_MILLIS = 120

    /** How much smaller home gets in the clean look once the search covers it (#352). */
    const val HOME_SHRINK = 0.06f

    /** Home's lead, its nudge and the glow along the bottom, takes this long to come in at the threshold (#352). */
    const val LEAD_MILLIS = 150

    /** The glow along the bottom is gone once the wall covers an eighth of the screen (#352). */
    private const val GLOW_FADE = 8f

    /**
     * How far a pull of [px] went past the swipe [threshold], which is as far as it moves anything on screen. The
     * threshold is the swipe distance (64 dp): well above the touch slop (8 dp), so a tap or a wobble never gets
     * there, and short enough that the search follows the finger soon after it starts.
     */
    fun pastThreshold(
        px: Float,
        threshold: Float,
    ): Float = (px - threshold).coerceAtLeast(0f)

    /**
     * How far the blocks have risen for a pull of [px]: not at all up to the swipe [threshold], then evenly with the
     * finger, the whole way [PULL_SPAN] swipe distances further on. A release before that lets the rest rise.
     */
    fun pullProgress(
        px: Float,
        threshold: Float,
    ): Float = (pastThreshold(px, threshold) / (threshold * PULL_SPAN)).coerceIn(0f, 1f)

    /**
     * Where home's lead heads for a pull of [px], 0 or 1 (#352): nothing short of the swipe [threshold], so a pull
     * looks like nothing happened until the click; from there all of it, which comes in over [LEAD_MILLIS] and goes
     * again if the pull goes back below the threshold. Nothing of the search shows before the threshold either.
     */
    fun leadTarget(
        px: Float,
        threshold: Float,
    ): Float = if (px >= threshold) 1f else 0f

    /**
     * How bright the glow along the bottom is once a pull reaches the threshold, 0 to 1 (#352): with home's [lead],
     * fading out quickly as the wall rises ([cover]) and its own lit edge takes over.
     */
    fun glow(
        lead: Float,
        cover: Float,
    ): Float = lead.coerceIn(0f, 1f) * (1f - cover.coerceIn(0f, 1f) * GLOW_FADE).coerceAtLeast(0f)

    /**
     * How far home is lifted, px (#86, #352). Short of the threshold not at all. At the threshold it gives a little,
     * like a rubber band, as home's [lead] comes in: up to [nudge], quickly at first, then less and less. Then it lifts
     * [lift] more as the wall rises ([cover]). The rubber band follows [cover] too, so the search opened by a tap
     * lifts home as smoothly. [rise] says how: in steps of [grid] for the pixel look, not at all with animations
     * turned off.
     */
    fun homeLift(
        rise: SearchRise,
        lead: Float,
        cover: Float,
        nudge: Float,
        lift: Float,
        grid: Float,
    ): Float {
        if (!rise.moves) return 0f
        val c = cover.coerceIn(0f, 1f)
        val give = 1f - maxOf(lead, c).coerceIn(0f, 1f)
        val px = (1f - give * give) * nudge + c * lift
        return if (rise.stepped && grid > 0f) floor(px / grid) * grid else px
    }

    /** How large home is as the wall rises ([cover]): it shrinks a little where [rise] says so, else stays. */
    fun homeScale(
        rise: SearchRise,
        cover: Float,
    ): Float = if (rise.shrinks) 1f - HOME_SHRINK * cover.coerceIn(0f, 1f) else 1f

    /** Home fades out as the search fades in: the two mirror each other (#86), so home is mostly gone early too. */
    fun homeAlpha(cover: Float): Float = 1f - searchAlpha(cover)

    /**
     * The search fades in on an ease-out curve, not evenly (#112): nothing before the swipe threshold, then it shows
     * early, more than half there a third of the way on, and completes quickly, so a pull shows soon what letting go
     * opens.
     */
    fun searchAlpha(cover: Float): Float {
        val rest = 1f - cover.coerceIn(0f, 1f)
        return 1f - rest * rest
    }

    /**
     * How far below its place the search is at [cover], in px: [span] (the pull's whole way past the threshold,
     * [PULL_SPAN] swipe distances) at 0, none at 1. So during a pull it rises exactly with the finger from the
     * threshold on, and then on at the finger's speed (#87, #112).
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

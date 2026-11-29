package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

/** One rail entry: [FAVORITES], `A`–`Z` or [AppSorter.OTHER_SECTION]. */
internal data class RailEntry(
    val key: String,
    val active: Boolean,
)

/** What a touch that started beside the letters, in the back-swipe strip by the screen edge, turned into (#84). */
internal enum class EdgeMove {
    /** Up or down first: it scrubs the rail. */
    Scrub,

    /** Sideways first: it is the system's Back, not the rail's. */
    Sideways,
}

internal object Rail {
    /** The rail's first entry: back to the favorites. */
    const val FAVORITES: String = "★"

    val KEYS: List<String> = listOf(FAVORITES) + ('A'..'Z').map(Char::toString) + AppSorter.OTHER_SECTION

    /** All entries; letters without apps are inactive. */
    fun entries(sections: Set<String>): List<RailEntry> = KEYS.map { RailEntry(it, it == FAVORITES || it in sections) }

    /** The entry under [y] on a rail of [height] with [count] equal cells, clamped to the rail. */
    fun indexAt(
        y: Float,
        height: Float,
        count: Int,
    ): Int {
        if (count <= 0 || height <= 0f) return 0
        return floor(y / (height / count)).toInt().coerceIn(0, count - 1)
    }

    /** The active entry nearest to [index]; on a tie the one above. Null if none is active. */
    fun nearestActive(
        index: Int,
        entries: List<RailEntry>,
    ): Int? {
        if (entries.isEmpty()) return null
        for (distance in 0..entries.size) {
            val above = index - distance
            val below = index + distance
            if (above in entries.indices && entries[above].active) return above
            if (below in entries.indices && entries[below].active) return below
        }
        return null
    }

    /**
     * Magnification of an entry [cells] entries away from the selected one: a stepped wave (×2, ×1.5, ×1.25) like
     * pixel sprites, flat without motion. In whole entries from the selection, so only the selected letter is at
     * the largest size: measured from the finger, the letter under it and its neighbour on the finger's side were
     * both less than a cell away, and both at ×2 (#113).
     */
    fun waveScale(
        cells: Int,
        reducedMotion: Boolean = false,
    ): Float =
        when {
            reducedMotion -> 1f
            cells == 0 -> 2f
            abs(cells) == 1 -> 1.5f
            abs(cells) == 2 -> 1.25f
            else -> 1f
        }

    /**
     * How far from home's edge the letters end, with the system's Back strip [backStrip] wide over home there (#112):
     * their centres on the strip's inner edge, so half of each letter reaches into it and the letters sit by the edge,
     * but never closer than [MIN_INSET]. The strip is 0 wherever none lies over home, as with 3-button navigation. A
     * touch that starts in the strip selects only once it moves up or down or lifts, as beside the letters (#84): a
     * sideways swipe there stays Back, and once a touch moved up or down first, the system's Back lets go of it, so
     * the finger can still move left (#69).
     */
    fun lettersInset(backStrip: Dp): Dp = maxOf(MIN_INSET, backStrip - WIDTH / 2)

    /** The width of the letters' column. */
    val WIDTH: Dp = 40.dp

    /** The letters keep at least this far from home's edge. */
    val MIN_INSET: Dp = 4.dp

    /** How many cells above and below the finger the rail bends. */
    const val BEND_CELLS = 6f

    /**
     * How far (px, to the left) an entry [distance] cells from the finger moves while the finger is [pull] px left
     * of the rail: the whole [pull] at the finger, less further away, nothing from [BEND_CELLS] on (a smooth
     * curve), in whole [step]s like pixels.
     */
    fun bend(
        distance: Float,
        pull: Float,
        step: Float,
    ): Float {
        if (pull <= 0f || abs(distance) >= BEND_CELLS) return 0f
        val curve = (1f + cos(PI.toFloat() * distance / BEND_CELLS)) / 2f
        val px = pull * curve
        return if (step > 0f) (px / step).roundToInt() * step else px
    }

    /**
     * What a touch beside the letters is after moving [dx] and [dy] px (#84): a scrub once it went further up or down
     * than [slop], and at least as far as sideways; sideways once it went further sideways than [slop] and than up or
     * down; null while it hasn't decided.
     */
    fun edgeMove(
        dx: Float,
        dy: Float,
        slop: Float,
    ): EdgeMove? =
        when {
            abs(dy) > slop && abs(dy) >= abs(dx) -> EdgeMove.Scrub
            abs(dx) > slop && abs(dx) > abs(dy) -> EdgeMove.Sideways
            else -> null
        }
}

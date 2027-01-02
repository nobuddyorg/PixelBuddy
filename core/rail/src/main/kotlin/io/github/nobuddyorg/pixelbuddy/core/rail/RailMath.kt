package io.github.nobuddyorg.pixelbuddy.core.rail

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.ListSection
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailCurve
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PIXEL_FONT_GRID_PX
import io.github.nobuddyorg.pixelbuddy.core.designsystem.snapToPixelGrid
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

/** One rail entry: [Rail.FAVORITES], [Rail.GROUPS], `A`–`Z` or [AppSorter.OTHER_SECTION]. */
data class RailEntry(
    val key: String,
    val active: Boolean,
)

/**
 * Where the rail's entries are ([Rail.block]): [count] entries [pitch] px apart from [top], in px from the rail's top,
 * with letters [letterPx] in size.
 */
internal data class RailBlock(
    val top: Int,
    val pitch: Int,
    val count: Int,
    val letterPx: Int,
) {
    val height: Int get() = pitch * count
}

/**
 * Where the rail has an entry for the groups (#91): above the letters or below them, where the list of all apps has
 * them. None while there are none to show, or they sit A–Z among the apps: their letters lead there.
 */
enum class GroupsOnRail {
    None,
    Top,
    Bottom,
    ;

    companion object {
        /** Where the groups' section is among the list's [sections], in their order. */
        fun of(sections: List<String>): GroupsOnRail =
            when (Rail.GROUPS) {
                sections.firstOrNull() -> Top
                sections.lastOrNull() -> Bottom
                else -> None
            }
    }
}

/** What a touch that started beside the letters, in the back-swipe strip by the screen edge, turned into (#84). */
internal enum class EdgeMove {
    /** Up or down first: it scrubs the rail. */
    Scrub,

    /** Sideways first: it is the system's Back, not the rail's. */
    Sideways,
}

object Rail {
    /** The rail's first entry: back to the favorites. */
    const val FAVORITES: String = "★"

    /**
     * The groups' entry above or below the letters (#91), named like their section: a square, as the pixel font has no
     * folder.
     */
    const val GROUPS: String = ListSection.GROUPS

    val KEYS: List<String> = listOf(FAVORITES) + ('A'..'Z').map(Char::toString) + AppSorter.OTHER_SECTION

    /** The keys with [groups] where the list has them: right below ★ at the top, or after # at the bottom (#91). */
    fun keys(groups: GroupsOnRail = GroupsOnRail.None): List<String> =
        when (groups) {
            GroupsOnRail.None -> KEYS
            GroupsOnRail.Top -> listOf(FAVORITES, GROUPS) + KEYS.drop(1)
            GroupsOnRail.Bottom -> KEYS + GROUPS
        }

    /**
     * The entries for apps in [sections]: letters without apps are inactive, or left out [onlyWithApps], like
     * Niagara's; # too while every app starts with a letter. ★ always stays, and so does the groups' entry while
     * [groups] give them one (#91): it is only there while they show. Without [favorites], beside the settings' lists
     * (#385), it is the letters alone.
     */
    fun entries(
        sections: Set<String>,
        onlyWithApps: Boolean = false,
        groups: GroupsOnRail = GroupsOnRail.None,
        favorites: Boolean = true,
    ): List<RailEntry> =
        keys(groups)
            .filter { favorites || it != FAVORITES }
            .map { RailEntry(it, it == FAVORITES || it == GROUPS || it in sections) }
            .filter { it.active || !onlyWithApps }

    /**
     * The section the rail marks in the list of all apps as it scrolls (#254): the [picked] letter while its section's
     * start is on screen ([onScreen], by row index), else the last section that starts at or above the list's
     * [firstVisible] row, else [picked]. [sectionStarts] is where each section starts, in the list's order.
     */
    fun visibleSection(
        sectionStarts: Map<String, Int>,
        picked: String,
        firstVisible: () -> Int,
        onScreen: (Int) -> Boolean,
    ): String {
        val start = sectionStarts[picked]
        if (start != null && onScreen(start)) return picked
        val first = firstVisible()
        return sectionStarts.entries.lastOrNull { it.value <= first }?.key ?: picked
    }

    /**
     * The entry under [y] in a block [height] px tall of [count] equal cells, clamped to it: a drag that leaves the
     * block above or below stays on its first or last entry.
     */
    internal fun indexAt(
        y: Float,
        height: Float,
        count: Int,
    ): Int {
        if (count <= 0 || height <= 0f) return 0
        return floor(y / (height / count)).toInt().coerceIn(0, count - 1)
    }

    /** The active entry nearest to [index]; on a tie the one above. Null if none is active. */
    internal fun nearestActive(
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
    internal fun waveScale(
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
     * Where [count] entries go on a rail [height] px tall, with letters [letterPx] in size (a multiple of [grid], the
     * pixel font's grid). Like Niagara's letters, they don't spread over the whole height: they sit one letter size
     * apart, so the capitals (8 of the font's 11 pixels) nearly touch, in a block that ends [bottomGap] above the
     * rail's end, low where the thumb reaches. The rail above it stays free.
     *
     * Where that block doesn't fit below [topGap], the entries first move closer, down to touching (a capital and its
     * one-pixel shadow), so the block stays where the thumb reaches. Then it moves down into the bottom gap, as far as
     * [topGap] from the end: the letters have a column of their own, beside ▲ Search, so that space is theirs. Only
     * then do the letters shrink, a font pixel at a time, so they stay crisp and each size looks different for as long
     * as it can. They never get smaller than [minLetterPx] (also a multiple of [grid]), or than [letterPx] if that is
     * smaller: from there, as on a phone held sideways, the entries move closer still and the letters overlap a
     * little, like on the old rail spread over the height. Crowded, but readable.
     */
    internal fun block(
        height: Int,
        count: Int,
        letterPx: Int,
        minLetterPx: Int,
        topGap: Int,
        bottomGap: Int,
        grid: Int = PIXEL_FONT_GRID_PX,
    ): RailBlock {
        // With the whole bottom gap, and with the bottom gap down to the top one.
        val space = height - topGap - bottomGap
        val most = (height - 2 * topGap).coerceAtLeast(0)
        val floor = minOf(letterPx, minLetterPx).coerceAtLeast(grid)
        var size = letterPx.coerceAtLeast(grid)
        while (size > floor && count * touching(size, grid) > most) size -= grid
        // A letter size apart; else closer, above the whole bottom gap; else touching, in less of it; else closer.
        val pitch =
            if (count > 0) {
                minOf(size, maxOf(space / count, minOf(touching(size, grid), most / count))).coerceAtLeast(1)
            } else {
                size
            }
        val blockHeight = pitch * count
        // As low as the bottom gap lets it; where that is too low, right below the top gap.
        val top = maxOf(minOf(topGap, height - blockHeight), height - bottomGap - blockHeight).coerceAtLeast(0)
        return RailBlock(top, pitch, count.coerceAtLeast(0), size)
    }

    /** The pitch at which letters of [size] touch: a capital and its shadow, one font pixel below it. */
    private fun touching(
        size: Int,
        grid: Int,
    ): Int = size / grid * (CAP_PIXELS + 1)

    /** The letters' size on screen in px for [sp]: on the pixel font's grid, like all pixel text ([snapToPixelGrid]). */
    internal fun letterPx(
        sp: Float,
        density: Float,
        fontScale: Float,
    ): Int = (snapToPixelGrid(sp, density, fontScale) * density * fontScale).roundToInt()

    /** Between the rail's top and its block at least: a little room under the header. */
    internal val TOP_GAP: Dp = 8.dp

    /**
     * Between the block's last entry and home's bottom: above ▲ Search (48 dp) and still where the thumb reaches.
     * Niagara's letters end about 9 % of the screen above its bottom edge; this and the navigation bar come close.
     * A block that needs the room takes it, down to [TOP_GAP] ([block]).
     */
    internal val BOTTOM_GAP: Dp = 64.dp

    /** How tall the pixel font's capitals are, in its pixels (Departure Mono: 400 of 550 units, 11 pixels). */
    private const val CAP_PIXELS = 8

    /**
     * How far (px, to the left) each step of the wave moves the letters, for letters [letterPx] in size: one and a half
     * letters. At the block's tight pitch the grown letters reach into each other's height, so each sits that much
     * further left than the smaller one next to it, clear of it and its shadow.
     */
    internal fun waveShift(letterPx: Int): Float = letterPx * WAVE_SHIFT

    private const val WAVE_SHIFT = 1.5f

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

    /** The letters keep at least this far from home's edge: their centres 30 dp in, like Niagara's. */
    val MIN_INSET: Dp = 10.dp

    /**
     * How far (px, to the left) an entry [distance] cells from the finger moves while the finger is [pull] px left
     * of the rail: the whole [pull] at the finger, less further away, nothing from [cells] on ([RailCurve.cells], a
     * smooth curve), in whole [step]s like pixels.
     */
    internal fun bend(
        distance: Float,
        pull: Float,
        step: Float,
        cells: Float = RailCurve.Medium.cells,
    ): Float {
        if (pull <= 0f || abs(distance) >= cells) return 0f
        val curve = (1f + cos(PI.toFloat() * distance / cells)) / 2f
        val px = pull * curve
        return if (step > 0f) (px / step).roundToInt() * step else px
    }

    /**
     * What a touch beside the letters is after moving [dx] and [dy] px (#84): a scrub once it went further up or down
     * than [slop], and at least as far as sideways; sideways once it went further sideways than [slop] and than up or
     * down; null while it hasn't decided.
     */
    internal fun edgeMove(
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

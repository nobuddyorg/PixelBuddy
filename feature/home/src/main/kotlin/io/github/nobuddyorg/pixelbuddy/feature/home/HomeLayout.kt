package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeLook

/**
 * Home's spacing: the defaults, or the exact values from Settings → Advanced (#110). The favorites, the list of all
 * apps, the search and reordering share it, so they line up with each other and with the header.
 */
@Immutable
data class HomeLayout(
    /** Left and right of the header, the lists and the search. */
    val sideMargin: Dp = HomeLook.SIDE_MARGIN_DP.dp,
    /** Between two app rows: half of it above a row and half below, so the touch targets have no gaps between them. */
    val rowGap: Dp = HomeLook.ROW_GAP_DP.dp,
    /** Between an icon and its name. */
    val iconGap: Dp = HomeLook.ICON_GAP_DP.dp,
    /** Above the header, below the status bar: the moving sky's moon is there (#81). */
    val headerTop: Dp = HomeLook.HEADER_TOP_DP.dp,
    /** Below the header, above the favorites. */
    val headerBottom: Dp = HomeLook.HEADER_BOTTOM_DP.dp,
    /** At the top of the lists, inside them: rows scroll through it. */
    val listTop: Dp = LIST_TOP,
) {
    /**
     * Up to [by] less space between the header and the lists: from [headerBottom] first, then from [listTop]. For a
     * negative space below the media controls (MediaLook.GAP_BOTTOM_DP), which pulls the favorites up to them.
     */
    fun pulledUp(by: Dp): HomeLayout {
        if (by <= 0.dp) return this
        val fromHeader = by.coerceAtMost(headerBottom)
        return copy(
            headerBottom = headerBottom - fromHeader,
            listTop = (listTop - (by - fromHeader)).coerceAtLeast(0.dp),
        )
    }

    companion object {
        val LIST_TOP: Dp = 8.dp
    }
}

/** Home's spacing as [this] look has it. */
fun HomeLook.layout(): HomeLayout =
    HomeLayout(
        sideMargin = sideMarginDp.dp,
        rowGap = rowGapDp.dp,
        iconGap = iconGapDp.dp,
        headerTop = headerTopDp.dp,
        headerBottom = headerBottomDp.dp,
    )

package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.rail.AlphabetRail
import io.github.nobuddyorg.pixelbuddy.core.rail.Rail
import io.github.nobuddyorg.pixelbuddy.core.rail.RailEntry
import io.github.nobuddyorg.pixelbuddy.core.rail.RailOptions

/**
 * The rail's selected entry in [this] view (#254): ★ on the favorites, the [section] the list of all apps shows there,
 * none in the search. [section] is only read in the list of all apps.
 */
internal fun HomeView.railSelection(section: () -> String): String =
    when (this) {
        HomeView.Favorites -> Rail.FAVORITES
        HomeView.AllApps -> section()
        HomeView.Search -> ""
    }

/**
 * Home's [AlphabetRail] in [view] (#254). It reads [visibleSection] itself, so a new section scrolling to the top of
 * the list of all apps recomposes the rail, not all of home. In the list of all apps the letters stay, whatever
 * [RailOptions.onlyWhileTouched] says: it was opened from them, and they are its index.
 */
@Composable
internal fun RailHost(
    entries: List<RailEntry>,
    view: HomeView,
    visibleSection: State<String>,
    onSelect: (String) -> Unit,
    options: RailOptions,
    edgeTouch: Dp,
    backStrip: Dp,
    modifier: Modifier = Modifier,
) {
    AlphabetRail(
        entries = entries,
        selected = view.railSelection { visibleSection.value },
        onSelect = onSelect,
        modifier = modifier,
        letterSp = options.letterSp,
        onlyWhileTouched = options.onlyWhileTouched && view != HomeView.AllApps,
        edgeTouch = edgeTouch,
        backStrip = backStrip,
        curve = options.curve,
        distance = options.distanceDp.dp,
    )
}

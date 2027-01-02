package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppListEntry
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.rail.AlphabetRail
import io.github.nobuddyorg.pixelbuddy.core.rail.Rail
import io.github.nobuddyorg.pixelbuddy.core.rail.railOptions
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Home's alphabet beside the settings' long lists of apps (#385): touching or dragging it goes to that letter's apps.

/** From this many apps on, a list has the alphabet beside it: about what no longer fits on a phone's screen at once. */
internal const val MIN_INDEXED_APPS = 15

/** Where each letter's apps start on a scrolling page: its [IndexedApps] tell, the alphabet beside it asks. */
@Stable
internal class AppIndex {
    /** The letters with apps. */
    var letters by mutableStateOf(emptySet<String>())

    /** What scrolls, which the rows' places are measured in. */
    var content: LayoutCoordinates? = null

    /** The first row of each letter. */
    val rows = mutableStateMapOf<String, LayoutCoordinates>()

    /** How far down the page each letter starts, px, in that order. */
    fun starts(): Map<String, Int> {
        val page = content?.takeIf { it.isAttached } ?: return emptyMap()
        return rows
            .filter { (letter, row) -> letter in letters && row.isAttached }
            .map { (letter, row) -> letter to page.localPositionOf(row, Offset.Zero).y.roundToInt() }
            .sortedBy { it.second }
            .toMap()
    }
}

/**
 * A scrolling page; [indexed], with the alphabet beside it for its [IndexedApps], which fill in the index the [content]
 * gets. Rows end before the letters then, so neither covers the other.
 */
@Composable
internal fun IndexedPage(
    indexed: Boolean,
    appearance: Appearance,
    scroll: ScrollState,
    content: @Composable ColumnScope.(AppIndex) -> Unit,
) {
    val index = remember { AppIndex() }
    val scope = rememberCoroutineScope()
    var picked by rememberSaveable { mutableStateOf("") }
    val section by remember(scroll) {
        derivedStateOf {
            val top = scroll.value
            Rail.visibleSection(index.starts(), picked, { top }) { it in top..top + scroll.viewportSize }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .padding(end = if (indexed) railRoom() else 0.dp)
                .verticalScroll(scroll)
                .onPlaced { index.content = it },
        ) { content(index) }
        if (indexed) {
            SettingsRail(index.letters, section, appearance) { letter ->
                picked = letter
                index.starts()[letter]?.let { top -> scope.launch { scroll.scrollTo(top) } }
            }
        }
    }
}

/**
 * A list of [apps] of its own, sorted by name, that loads lazily, below the rows [first] adds: with many apps, with the
 * alphabet beside it like an [IndexedPage].
 */
@Composable
internal fun IndexedAppList(
    apps: List<LauncherApp>,
    appearance: Appearance,
    modifier: Modifier = Modifier,
    first: LazyListScope.() -> Unit = {},
    rows: LazyListScope.() -> Unit,
) {
    val indexed = apps.size >= MIN_INDEXED_APPS
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    // By the app's place among the apps; the rows above them come on top.
    val starts by rememberUpdatedState(
        remember(apps, locale) {
            val sorter = AppSorter(locale)
            apps.withIndex().groupBy({ sorter.sectionOf(it.value.label) }, { it.index }).mapValues { it.value.first() }
        },
    )
    val count by rememberUpdatedState(apps.size)

    fun above() = (list.layoutInfo.totalItemsCount - count).coerceAtLeast(0)
    var picked by rememberSaveable { mutableStateOf("") }
    val section by remember(list) {
        derivedStateOf {
            val above = above()
            Rail.visibleSection(starts, picked, { list.firstVisibleItemIndex - above }) { place ->
                list.layoutInfo.visibleItemsInfo.any { it.index == place + above }
            }
        }
    }
    Box(modifier) {
        LazyColumn(Modifier.fillMaxWidth().padding(end = if (indexed) railRoom() else 0.dp), state = list) {
            first()
            rows()
        }
        if (indexed) {
            SettingsRail(starts.keys, section, appearance) { letter ->
                picked = letter
                starts[letter]?.let { place -> scope.launch { list.scrollToItem(above() + place) } }
            }
        }
    }
}

/**
 * Every one of [apps] as a [row] on a scrolling page: those [chosen] as the page opens first, then the others A–Z. Fixed
 * once per visit, also across a rotation: a switch doesn't move its row, so the next tap lands where the finger is.
 */
@Composable
internal fun ChosenFirstApps(
    apps: List<LauncherApp>,
    chosen: Collection<AppKey>,
    index: AppIndex,
    row: @Composable (LauncherApp) -> Unit,
) {
    val chosenFirst = rememberSaveable { ArrayList(chosen.map { it.id }) }
    val locale = LocalConfiguration.current.locales[0]
    val (first, others) =
        remember(apps, locale, chosenFirst) {
            val ids = chosenFirst.toSet()
            AppSorter(locale).sort(apps).partition { it.app.key.id in ids }
        }
    IndexedApps(first, others, index, row)
}

/**
 * The apps of a scrolling page, each as a [row]: [first] out of the alphabet, then the [others] A–Z. Beside them the
 * alphabet goes to a letter among the others; where only one of the [first] has it, there.
 */
@Composable
internal fun IndexedApps(
    first: List<AppListEntry>,
    others: List<AppListEntry>,
    index: AppIndex,
    row: @Composable (LauncherApp) -> Unit,
) {
    val starts =
        remember(first, others) {
            (others + first).distinctBy { it.section }.associate { it.app.key to it.section }
        }
    SideEffect { index.letters = starts.values.toSet() }
    (first + others).forEach { (app) ->
        key(app.key) {
            val letter = starts[app.key]
            Column(if (letter != null) Modifier.onPlaced { index.rows[letter] = it } else Modifier) {
                row(app)
            }
        }
    }
}

/**
 * Home's alphabet by the screen's edge, past the padding of the settings' frame, as the user has it on home. Without ★,
 * which leads to the favorites there, and always shown, as beside home's list of all apps.
 */
@Composable
private fun BoxScope.SettingsRail(
    letters: Set<String>,
    selected: String,
    appearance: Appearance,
    onSelect: (String) -> Unit,
) {
    if (letters.isEmpty()) return
    val options = remember(appearance) { appearance.railOptions }
    AlphabetRail(
        entries =
            remember(letters, options) {
                Rail.entries(letters, onlyWithApps = options.onlyLettersWithApps, favorites = false)
            },
        selected = selected,
        onSelect = onSelect,
        letterSp = options.letterSp,
        edgeTouch = Rail.lettersInset(backStrip()),
        backStrip = backStrip(),
        curve = options.curve,
        distance = options.distanceDp.dp,
        modifier = Modifier.align(Alignment.TopEnd).offset(x = FramePadding),
    )
}

/** What the rows leave free for the letters, inside the frame's padding. */
@Composable
private fun railRoom(): Dp = (Rail.lettersInset(backStrip()) + Rail.WIDTH - FramePadding).coerceAtLeast(0.dp)

/** How far gesture navigation's Back reaches in from the edge where the letters are. */
@Composable
private fun backStrip(): Dp =
    WindowInsets.systemGestures
        .exclude(WindowInsets.safeDrawing)
        .asPaddingValues()
        .calculateEndPadding(LocalLayoutDirection.current)

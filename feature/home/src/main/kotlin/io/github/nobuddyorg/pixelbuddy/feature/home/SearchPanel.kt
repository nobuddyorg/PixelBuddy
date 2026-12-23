package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppListEntry
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PanelBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.hardShadow
import io.github.nobuddyorg.pixelbuddy.core.search.AppSearch
import io.github.nobuddyorg.pixelbuddy.core.search.MatchKind

/** Row ids of the apps a query found start with this. */
internal const val RESULT_ROW = "result/"

/** A search result row: [highlight] are the matched characters of the label, [top] marks the Enter target. */
internal typealias SearchEntry = @Composable (
    rowId: String,
    app: LauncherApp,
    highlight: List<IntRange>,
    top: Boolean,
) -> Unit

/**
 * Search: a field that takes the keyboard focus once [active] and the results below it, ranked by [AppSearch].
 * Without a query it shows the [mostUsed] apps under their heading, so the full list isn't there twice (the rail has
 * it); while those are off, every app is listed under its section, as [browse] lists them (with the groups, #91). A
 * query looks through all apps either way, those in groups too. Below the apps come the [moreResults] for the query
 * (groups, shortcuts, contacts, settings pages), each kind under its heading. Enter (Go) opens the top result; with
 * nothing found it searches the web, if [onWebSearch] is given, which also adds a line for that at the end. Below it,
 * a line for each app in [searchIn] hands the query to that app's own search. Without a query there is no top result:
 * Enter does nothing.
 */
@Composable
internal fun SearchPanel(
    apps: List<AppListEntry>,
    onLaunch: (LauncherApp) -> Unit,
    entry: SearchEntry,
    modifier: Modifier = Modifier,
    onWebSearch: ((String) -> Unit)? = null,
    /** Apps whose own search is offered for a query, below the web search: the map, Play Store, YouTube, Spotify. */
    searchIn: List<SearchIn> = emptyList(),
    onSearchIn: (SearchIn, String) -> Unit = { _, _ -> },
    /** Hidden apps: not listed, but found when typed. */
    hidden: List<AppListEntry> = emptyList(),
    /** What else the query finds; may load in the background and fill in later. */
    moreResults: @Composable (query: String) -> List<SearchHit> = { emptyList() },
    /** After a [SearchHit] was opened, e.g. to close the search. */
    onHitOpened: (SearchHit) -> Unit = {},
    /**
     * Off while a pull only shows it fading in (#86): no keyboard, and nothing loaded for [moreResults], until the
     * search opens.
     */
    active: Boolean = true,
    /** Home's margins and gaps (#110), so the results line up with the favorites. */
    layout: HomeLayout = HomeLayout(),
    /**
     * The most used apps, most used first, shown while nothing is typed; empty until one was counted, which a hint
     * says. Null while they are off: then every app shows.
     */
    mostUsed: List<LauncherApp>? = null,
    /** Every app while nothing is typed and the most used apps are off, like the list of all apps (#91). */
    browse: (LazyListScope.() -> Unit)? = null,
) {
    val state = rememberTextFieldState()
    val query = state.text.toString()
    // The names are prepared once, not per keystroke. A renamed app is found by its own name too (#99).
    val index = remember(apps, hidden) { AppSearch.index(apps + hidden, { it.app.aliases }) { it.app.label } }
    val results =
        remember(index, query) {
            if (query.isBlank()) {
                null
            } else {
                // One typo is forgiven when nothing else matched (#273).
                index.search(query, typos = true)
            }
        }
    // What Enter opens, and so what is marked. A guess at a typo isn't opened blindly: Enter then takes the first other
    // result or searches the web, as without it (#273).
    val topApp = results?.firstOrNull { it.match.kind != MatchKind.Typo }
    // Always called while open, so what it loads (e.g. the shortcuts) stays while the query is cleared and retyped;
    // not before, so a pull that springs back loads nothing (#86).
    val hits = if (active) moreResults(query.trim()) else emptyList()
    val openHit: (SearchHit) -> Unit = { hit ->
        hit.open()
        onHitOpened(hit)
    }
    // A lazy list keeps its first row in place by key: with another query, or results that load later, better ones
    // would land above it, out of sight. So another query starts at the top, and a list at the top stays there.
    val list = rememberLazyListState()
    var listed by rememberSaveable { mutableStateOf(query) }
    DisposableEffect(query, results, hits.map { it.key }) {
        val atTop = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0
        if (listed != query || atTop) list.requestScrollToItem(0)
        listed = query
        onDispose {}
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(active) { if (active) focus.requestFocus() }
    val hint = stringResource(R.string.home_search_hint)

    Column(modifier.fillMaxSize().padding(horizontal = layout.sideMargin)) {
        BasicText(
            stringResource(R.string.home_search).uppercase(),
            style = PixelText.small.copy(color = PixelBuddyTheme.style.accent),
            modifier = Modifier.padding(top = 32.dp, bottom = 8.dp).semantics { heading() },
        )
        BasicTextField(
            state = state,
            textStyle = PixelText.body,
            cursorBrush = SolidColor(PixelBuddyTheme.style.accent),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Go,
                ),
            onKeyboardAction = {
                when {
                    topApp != null -> onLaunch(topApp.item.app)
                    hits.isNotEmpty() -> openHit(hits.first())
                    results != null && onWebSearch != null -> onWebSearch(query.trim())
                }
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .semantics { contentDescription = hint },
            decorator = { field ->
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier =
                        Modifier
                            .hardShadow(PixelShapes.large, PixelBuddyColors.Shadow, 4.dp)
                            .background(PanelBackground, PixelShapes.large)
                            .border(4.dp, PixelBuddyColors.Text, PixelShapes.large)
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp),
                ) {
                    if (state.text.isEmpty()) {
                        BasicText(
                            hint,
                            style = PixelText.body.copy(color = PixelBuddyTheme.style.textMuted),
                        )
                    }
                    field()
                }
            },
        )
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            when {
                results == null && mostUsed != null -> {
                    item(key = "most-used") { SectionLabel(stringResource(R.string.home_search_most_used).uppercase()) }
                    items(mostUsed, key = { "used/" + it.key.id }) { app ->
                        entry("used/" + app.key.id, app, emptyList(), false)
                    }
                    // Nothing counted yet: a calm hint, not the full list. No apps yet means they are still loading.
                    if (mostUsed.isEmpty() && apps.isNotEmpty()) {
                        item(key = "most-used-hint") {
                            BasicText(
                                stringResource(R.string.home_search_most_used_hint),
                                style = PixelText.small,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }

                results == null && browse != null -> {
                    browse()
                }

                results == null -> {
                    apps.groupBy { it.section }.forEach { (section, group) ->
                        item(key = "section/$section") { SectionLabel(section) }
                        items(
                            group,
                            key = { "app/" + it.app.key.id },
                        ) { entry("app/" + it.app.key.id, it.app, emptyList(), false) }
                    }
                }

                results.isEmpty() && hits.isEmpty() -> {
                    item(key = "empty") {
                        BasicText(
                            stringResource(R.string.home_search_empty),
                            style = PixelText.small,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                }

                else -> {
                    items(results, key = { RESULT_ROW + it.item.app.key.id }) { result ->
                        val app = result.item.app
                        // Found by its own name: nothing of the name shown to mark.
                        val highlight = if (result.alias == null) result.match.ranges else emptyList()
                        entry(RESULT_ROW + app.key.id, app, highlight, result === topApp)
                    }
                }
            }
            if (results != null) {
                hits.groupBy { it.kind }.toSortedMap().forEach { (kind, group) ->
                    item(key = "hits/$kind") { SectionLabel(stringResource(kind.heading).uppercase()) }
                    items(group, key = { "hit/" + it.key }) { hit ->
                        SearchHitRow(
                            hit,
                            onOpen = { openHit(hit) },
                            top = topApp == null && hit === hits.first(),
                            layout = layout,
                        )
                    }
                }
            }
            if (results != null && onWebSearch != null) {
                item(key = "web") {
                    QuerySearchRow(stringResource(R.string.home_search_web, query.trim())) { onWebSearch(query.trim()) }
                }
            }
            if (results != null) {
                items(searchIn, key = { "search-in/" + it.name }) { target ->
                    QuerySearchRow(stringResource(target.line, query.trim())) { onSearchIn(target, query.trim()) }
                }
            }
        }
    }
}

/** "► Search the web for "x"", or an app's own search: hands the query on. */
@Composable
private fun QuerySearchRow(
    text: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp),
    ) {
        BasicText(
            "► $text",
            style = PixelText.small.copy(color = PixelBuddyTheme.style.accent),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The app's own name while the user calls it something else (#99). */
private val LauncherApp.aliases: List<String>
    get() = if (isRenamed) listOf(originalLabel) else emptyList()

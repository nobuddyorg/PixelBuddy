package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.contacts.Contact
import io.github.nobuddyorg.pixelbuddy.core.data.contacts.ContactSource
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelSymbol
import io.github.nobuddyorg.pixelbuddy.core.search.AppSearch
import kotlinx.coroutines.delay

/** Where the search's other results (#69) come from, and how they open. */
internal class SearchSources(
    val gestures: Gestures,
    val apps: List<LauncherApp>,
    val loadShortcuts: suspend (List<LauncherApp>) -> AppShortcuts,
    val openShortcut: (AppShortcut) -> Unit,
    val contacts: ContactSource?,
    val openIntent: (Intent) -> Unit,
    val onOpenSettings: () -> Unit,
    val iconSize: Dp,
    val appIcon: @Composable (LauncherApp) -> Unit,
    val shortcutIcon: @Composable (AppShortcut) -> Unit,
)

/**
 * Shortcuts, contacts and settings pages matching [query], as turned on in the gestures settings. Shortcuts are
 * read once per opening of the search, contacts per query (shortly after typing stops).
 */
@Composable
internal fun moreSearchResults(
    query: String,
    sources: SearchSources,
): List<SearchHit> {
    val gestures = sources.gestures
    val shortcuts by produceState(emptyList(), sources.apps, gestures.searchShortcuts) {
        value =
            if (gestures.searchShortcuts) {
                (sources.loadShortcuts(sources.apps) as? AppShortcuts.Available)?.shortcuts.orEmpty()
            } else {
                emptyList()
            }
    }
    val contacts by produceState(emptyList(), query, gestures.searchContacts, sources.contacts) {
        val source = sources.contacts
        if (query.isBlank() || !gestures.searchContacts || source == null || !source.hasAccess()) {
            value = emptyList()
            return@produceState
        }
        // Not on every keystroke.
        delay(CONTACT_DELAY_MS)
        value = source.search(query)
    }
    val pages = rememberSettingsPages(sources)
    // Their labels are prepared once, not per keystroke, and ranked once per query, not again as the contacts arrive.
    val shortcutIndex = remember(shortcuts) { AppSearch.index(shortcuts) { it.label } }
    val pageIndex = remember(pages) { AppSearch.index(pages, { it.keywords }) { it.label } }
    if (query.isBlank()) return emptyList()

    val rankedShortcuts = remember(shortcutIndex, query) { rankShortcuts(shortcutIndex, query) }
    val rankedContacts = remember(contacts, query) { rankContacts(contacts, query) }
    val hits = mutableListOf<SearchHit>()
    rankedShortcuts.forEach { (shortcut, highlight) ->
        hits +=
            SearchHit(
                key = "shortcut/" + shortcut.key,
                kind = HitKind.Shortcut,
                label = shortcut.label,
                detail = shortcut.app.label,
                highlight = highlight,
                icon = { sources.shortcutIcon(shortcut) },
                app = shortcut.app.key,
                open = { sources.openShortcut(shortcut) },
            )
    }
    rankedContacts.forEach { (contact, highlight) ->
        hits +=
            SearchHit(
                key = "contact/" + contact.id,
                kind = HitKind.Contact,
                label = contact.name,
                highlight = highlight,
                icon = { PixelSymbol(PersonSymbol, sources.iconSize) },
                open = { sources.contacts?.let { sources.openIntent(it.openIntent(contact)) } },
            )
    }
    if (gestures.searchSettings) {
        val rankedPages = remember(pageIndex, query) { searchWithAliases(pageIndex, query).take(MAX_PAGES) }
        rankedPages.forEach { (page, highlight) ->
            hits +=
                SearchHit(
                    key = "setting/" + page.id,
                    kind = HitKind.Setting,
                    label = page.label,
                    highlight = highlight,
                    icon = page.icon,
                    open = page.open,
                )
        }
    }
    return hits
}

/** A settings page ready to search: its texts read, its icon and how it opens. */
private class SearchablePage(
    val id: String,
    val label: String,
    val keywords: List<String>,
    val icon: @Composable () -> Unit,
    val open: () -> Unit,
)

@Composable
private fun rememberSettingsPages(sources: SearchSources): List<SearchablePage> {
    val resources = LocalResources.current
    val ownPackage = LocalContext.current.packageName
    val settingsApp = sources.apps.firstOrNull { it.component.packageName == SETTINGS_PACKAGE && it.isMainProfile }
    val ownApp = sources.apps.firstOrNull { it.component.packageName == ownPackage && it.isMainProfile }
    return remember(resources, settingsApp, ownApp, sources.iconSize) {
        val systemIcon: @Composable () -> Unit =
            settingsApp?.let { app -> { sources.appIcon(app) } } ?: { PixelSymbol(GearSymbol, sources.iconSize) }
        val ownIcon: @Composable () -> Unit =
            ownApp?.let { app -> { sources.appIcon(app) } } ?: { PixelSymbol(GearSymbol, sources.iconSize) }
        val own =
            SearchablePage(
                id = "pixelbuddy",
                label = resources.getString(R.string.page_pixelbuddy),
                keywords = AppSearch.keywords(resources.getString(R.string.page_pixelbuddy_keywords)),
                icon = ownIcon,
                open = sources.onOpenSettings,
            )
        listOf(own) +
            SystemPages.filter { Build.VERSION.SDK_INT >= it.minSdk }.map { page ->
                SearchablePage(
                    id = page.action,
                    label = resources.getString(page.label),
                    keywords = AppSearch.keywords(resources.getString(page.keywords)),
                    icon = systemIcon,
                    open = { sources.openIntent(Intent(page.action)) },
                )
            }
    }
}

/** The [shortcuts] matching [query] by their label, best first, at most [MAX_SHORTCUTS]. */
internal fun rankShortcuts(
    shortcuts: AppSearch.Index<AppShortcut>,
    query: String,
): List<Pair<AppShortcut, List<IntRange>>> =
    shortcuts.search(query).take(MAX_SHORTCUTS).map { it.item to it.match.ranges }

/**
 * The contacts to show of those the provider found for [query], at most [MAX_CONTACTS]: those whose name matches the
 * way apps do first (highlighted), then the rest (e.g. a nickname matched) in the provider's order.
 */
internal fun rankContacts(
    contacts: List<Contact>,
    query: String,
): List<Pair<Contact, List<IntRange>>> {
    val matched = AppSearch.search(contacts, query) { it.name }
    val keys = matched.mapTo(HashSet()) { it.item.id }
    val others = contacts.filter { it.id !in keys }
    return (matched.map { it.item to it.match.ranges } + others.map { it to emptyList() }).take(MAX_CONTACTS)
}

private const val SETTINGS_PACKAGE = "com.android.settings"
private const val CONTACT_DELAY_MS = 150L
private const val MAX_SHORTCUTS = 5
private const val MAX_CONTACTS = 5
private const val MAX_PAGES = 4

package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.NotificationAccess
import io.github.nobuddyorg.pixelbuddy.core.search.AppSearch

/** The groups of the main page (#105), in this order, each under its [title]. */
internal enum class SettingsSection(
    @param:StringRes val title: Int,
) {
    /** How home looks. */
    Look(R.string.section_look),

    /** What home shows besides the clock. */
    Home(R.string.section_home),

    /** What home does: gestures, the search, focus mode (#95), time limits (#97) and cartridges (#102). */
    Behaviour(R.string.section_behaviour),

    /** Everything around PixelBuddy itself. */
    More(R.string.section_more),
}

/**
 * A row of the main page (#105): it opens [page], under [section], with the page's title and a [summary] of what is
 * set. [offered] leaves it out where the feature isn't there at all (no widgets, calendar or notification access).
 * The settings search finds the page by its title and [keywords] (comma-separated, in the phone's language), each of
 * [settings] (the titles of the settings on the page) and each of [subPages] by its own title.
 */
internal class SettingsEntry(
    val page: SettingsPage,
    val section: SettingsSection,
    @param:StringRes val keywords: Int,
    val settings: List<Int> = emptyList(),
    val subPages: List<SettingsPage> = emptyList(),
    val offered: (SettingsState) -> Boolean = { true },
    val summary: @Composable (SettingsState) -> String,
)

/**
 * Every row of the main page, in order (#105). A new page's [SettingsEntry] (its row, section and what the search finds
 * there) is written next to the page itself (#257) and listed here. Pages that open from a page (pickers, the icon
 * editor) have that page as their parent instead.
 */
internal val SettingsMenu: List<SettingsEntry> =
    listOf(
        appearanceEntry,
        wallpaperEntry,
        worldEntry,
        clockEntry,
        iconsEntry,
        advancedEntry,
        appsEntry,
        groupsEntry,
        widgetEntry,
        weatherEntry,
        calendarEntry,
        notificationsEntry,
        gesturesEntry,
        searchEntry,
        launchPauseEntry,
        focusEntry,
        timeLimitsEntry,
        cartridgesEntry,
        backupEntry,
        aboutEntry,
    )

/**
 * A row at the top of the main page that does something instead of opening a page: while PixelBuddy isn't the home
 * app, making it one. It shows its [title] and [summary]; the settings search finds it by its title and [keywords] like
 * a page, and a tap on what it found does the same [action].
 */
internal data class MainPageAction(
    @param:StringRes val title: Int,
    @param:StringRes val summary: Int,
    @param:StringRes val keywords: Int,
    val action: SettingsAction,
)

/** The titles of the settings on the main page itself, beside its rows (#258): the search finds them there. */
internal val mainPageSettings: List<Int> = listOf(R.string.retro_level)

/** The [MainPageAction]s for [state]: the offer to become the home app while PixelBuddy isn't it. */
internal fun mainPageActions(state: SettingsState): List<MainPageAction> =
    listOfNotNull(
        MainPageAction(
            title = R.string.settings_make_home_app,
            summary = R.string.settings_make_home_app_summary,
            keywords = R.string.keywords_home_app,
            action = SettingsAction.MakeHomeApp,
        ).takeIf { state.isDefaultHome == false },
        MainPageAction(
            title = R.string.settings_other_home_app,
            summary = R.string.settings_other_home_app_summary,
            keywords = R.string.keywords_home_app,
            action = SettingsAction.UseAnotherHomeApp,
        ).takeIf { state.isDefaultHome == true },
    )

/**
 * Something the settings search finds (#105): [label], or one of its [aliases], opens [page]; [path] says where. A row
 * of the main page that does something does that [action] instead.
 */
internal class SettingsSearchItem(
    val label: String,
    val aliases: List<String>,
    val path: String,
    val page: SettingsPage,
    val action: SettingsAction = SettingsAction.Navigate(page),
)

/**
 * What the settings search can find in [entries] and [actions], in the language of [resources]: each page by its
 * title and keywords (its path is its section), the settings and sub-pages on it by their titles (their path is
 * section and page), each action on the main page by its title and keywords and each of [mainSettings] by its title
 * (their path is the main page).
 */
internal fun searchItems(
    entries: List<SettingsEntry>,
    resources: Resources,
    actions: List<MainPageAction> = emptyList(),
    mainSettings: List<Int> = emptyList(),
): List<SettingsSearchItem> {
    val main = resources.getString(SettingsPage.Main.title)
    return mainSettings.map { SettingsSearchItem(resources.getString(it), emptyList(), main, SettingsPage.Main) } +
        actions.map { row ->
            SettingsSearchItem(
                resources.getString(row.title),
                resources.keywords(row.keywords),
                main,
                SettingsPage.Main,
                row.action,
            )
        } +
        entries.flatMap { entry ->
            val section = resources.getString(entry.section.title)
            val title = resources.getString(entry.page.title)
            val path = "$section · $title"
            listOf(SettingsSearchItem(title, resources.keywords(entry.keywords), section, entry.page)) +
                entry.settings.map { SettingsSearchItem(resources.getString(it), emptyList(), path, entry.page) } +
                entry.subPages.map { SettingsSearchItem(resources.getString(it.title), emptyList(), path, it) }
        }
}

/** The comma-separated words of [keywords]. */
private fun Resources.keywords(
    @StringRes keywords: Int,
): List<String> = AppSearch.keywords(getString(keywords))

/**
 * [items] matching [query] like apps do on home (accents, word starts, initials), best first; nothing for a blank
 * query.
 */
internal fun searchSettings(
    items: List<SettingsSearchItem>,
    query: String,
): List<SettingsSearchItem> = AppSearch.search(items, query, { it.aliases }) { it.label }.map { it.item }

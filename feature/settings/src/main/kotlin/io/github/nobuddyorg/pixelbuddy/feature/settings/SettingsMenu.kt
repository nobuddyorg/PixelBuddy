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
 * Every row of the main page, in order (#105). The one place a new page goes: its row, section and what the search
 * finds there. Pages that open from a page (pickers, the icon editor) have that page as their parent instead.
 */
internal val SettingsMenu: List<SettingsEntry> =
    listOf(
        SettingsEntry(
            page = SettingsPage.Appearance,
            section = SettingsSection.Look,
            keywords = R.string.keywords_appearance,
            settings = listOf(R.string.accent_title, R.string.scanlines),
        ) { state ->
            val appearance = state.settings.appearance
            listOfNotNull(
                stringResource(appearance.accent.label),
                stringResource(R.string.scanlines).takeIf { appearance.scanlines },
            ).joinToString(" · ")
        },
        SettingsEntry(
            page = SettingsPage.Wallpaper,
            section = SettingsSection.Look,
            keywords = R.string.keywords_wallpaper,
            settings =
                listOf(
                    R.string.background_title,
                    R.string.background_retro,
                    R.string.sky_title,
                    R.string.sky_follows_sun,
                    R.string.sky_dark_nights,
                    R.string.sky_steps,
                    R.string.dithering,
                    R.string.wallpaper_set,
                    R.string.wallpaper_sync,
                ),
        ) { state ->
            val appearance = state.settings.appearance
            when {
                appearance.background.phoneWallpaper -> stringResource(R.string.background_phone_wallpaper)
                appearance.background.image != null -> stringResource(R.string.background_picture)
                appearance.skyFollowsSun -> stringResource(R.string.sky_follows_sun)
                else -> stringResource(appearance.sky.label)
            }
        },
        SettingsEntry(
            page = SettingsPage.World,
            section = SettingsSection.Look,
            keywords = R.string.keywords_world,
            settings =
                listOf(
                    R.string.moving_sky_title,
                    R.string.world_enabled,
                    R.string.moving_sky_mode,
                    R.string.moving_sky_clouds,
                    R.string.moving_sky_night,
                    R.string.pet_show,
                    R.string.world_habits,
                    R.string.world_goal,
                    R.string.world_details,
                    R.string.world_week,
                    R.string.pet_finds,
                    R.string.pet_dizzy,
                    R.string.pet_dizzy_after,
                    R.string.pet_place,
                    R.string.pet_side,
                    R.string.pet_size,
                    R.string.pet_lift,
                    R.string.pet_edge_left,
                    R.string.pet_edge_right,
                    R.string.world_notifications,
                ),
        ) { state -> worldSummary(state.settings, state.usageAccess) },
        SettingsEntry(
            page = SettingsPage.Clock,
            section = SettingsSection.Look,
            keywords = R.string.keywords_clock,
            settings =
                listOf(
                    R.string.clock_style,
                    R.string.font,
                    R.string.corners,
                    R.string.clock_format,
                    R.string.clock_shadow,
                    R.string.clock_next_alarm,
                    R.string.clock_position,
                    R.string.clock_size,
                    R.string.text_size,
                    R.string.icon_size,
                    R.string.info_size,
                    R.string.favorite_labels,
                    R.string.last_app,
                    R.string.last_app_outline,
                    R.string.last_app_outline_shape,
                    R.string.symbols,
                    R.string.rail_size,
                    R.string.rail_only_while_touched,
                    R.string.rail_only_letters_with_apps,
                ),
        ) { state -> clockFormatLabel(state.settings.appearance.clockFormat, state.systemIs24Hour) },
        SettingsEntry(
            page = SettingsPage.Icons,
            section = SettingsSection.Look,
            keywords = R.string.keywords_icons,
            settings = listOf(R.string.icons_style_all, R.string.icons_single_apps),
        ) { state ->
            val style = iconStyleName(state.settings.iconStyle)
            val own = state.settings.iconOverrides.size
            if (own == 0) style else pluralStringResource(R.plurals.icons_summary_own, own, style, own)
        },
        SettingsEntry(
            page = SettingsPage.Advanced,
            section = SettingsSection.Look,
            keywords = R.string.keywords_advanced,
            // The sizes have the titles of their steps on Clock & typography: the search finds them there, and this
            // page by its keywords.
            settings =
                listOf(
                    R.string.advanced_side_margin,
                    R.string.advanced_row_gap,
                    R.string.advanced_icon_gap,
                    R.string.advanced_header_top,
                    R.string.advanced_clock_gap,
                    R.string.advanced_cartridge_gap_top,
                    R.string.advanced_cartridge_gap_bottom,
                    R.string.advanced_header_bottom,
                    R.string.advanced_text_colour,
                    R.string.advanced_secondary_colour,
                    R.string.advanced_clock_colour,
                    R.string.advanced_reset,
                ),
        ) { state ->
            val count = state.settings.appearance.advanced.count
            if (count == 0) {
                stringResource(R.string.advanced_summary_off)
            } else {
                pluralStringResource(R.plurals.advanced_summary, count, count)
            }
        },
        SettingsEntry(
            page = SettingsPage.Apps,
            section = SettingsSection.Home,
            keywords = R.string.keywords_apps,
            settings = listOf(R.string.favorites_title, R.string.settings_hidden_apps, R.string.settings_renamed_apps),
        ) { state -> stringResource(R.string.settings_apps_summary, state.favorites.size, state.hiddenApps.size) },
        SettingsEntry(
            page = SettingsPage.Groups,
            section = SettingsSection.Home,
            keywords = R.string.keywords_groups,
            settings = listOf(R.string.groups_placement, R.string.groups_apps_in_list),
        ) { state -> groupsSummary(state.settings.groups) },
        SettingsEntry(
            page = SettingsPage.Widget,
            section = SettingsSection.Home,
            keywords = R.string.keywords_widget,
            settings = listOf(R.string.widget_below, R.string.widget_height),
            offered = { it.widget != null },
        ) { state -> state.widget?.label ?: stringResource(R.string.widget_none) },
        SettingsEntry(
            page = SettingsPage.Weather,
            section = SettingsSection.Home,
            keywords = R.string.keywords_weather,
            settings =
                listOf(R.string.weather_show, R.string.weather_location, R.string.weather_unit, R.string.weather_tap),
        ) { state ->
            stringResource(
                when {
                    !state.settings.weather.enabled -> R.string.weather_off

                    // Said here as well as on the page (#105), like the notification access (#100).
                    state.weather.missingLocation -> R.string.weather_summary_no_access

                    // Back from the place page without a place (#235).
                    !state.settings.weather.hasLocation -> R.string.weather_summary_no_place

                    else -> R.string.weather_on
                },
            )
        },
        SettingsEntry(
            page = SettingsPage.Calendar,
            section = SettingsSection.Home,
            keywords = R.string.keywords_calendar,
            settings = listOf(R.string.calendar_next_event, R.string.calendar_all_day, R.string.calendar_calendars),
            offered = { it.calendars != null },
        ) { state ->
            stringResource(
                when {
                    !state.settings.calendar.enabled -> R.string.calendar_summary_off

                    // Said here as well as on the page (#105), like the notification access (#100).
                    !state.calendarAccess -> R.string.calendar_summary_no_access

                    else -> R.string.calendar_summary_on
                },
            )
        },
        SettingsEntry(
            page = SettingsPage.Notifications,
            section = SettingsSection.Home,
            keywords = R.string.keywords_notifications,
            settings =
                listOf(
                    R.string.notification_dots,
                    R.string.notification_dots_ignore_silent,
                    R.string.media_controls,
                    R.string.media_look,
                    R.string.notification_access_title,
                ),
            offered = { it.notificationAccess != null },
        ) { state ->
            val missing = state.notificationAccess == NotificationAccess.NotGranted
            stringResource(
                when {
                    !state.settings.notifications.needsAccess -> R.string.notifications_summary_off

                    // Never a silent failure: said here too, besides home and the page (#100).
                    missing -> R.string.notifications_summary_no_access

                    else -> R.string.notifications_summary_on
                },
            )
        },
        SettingsEntry(
            page = SettingsPage.Gestures,
            section = SettingsSection.Behaviour,
            keywords = R.string.keywords_gestures,
            settings =
                listOf(
                    R.string.gesture_swipe_up,
                    R.string.gesture_swipe_down,
                    R.string.gesture_swipe_left,
                    R.string.gesture_swipe_right,
                    R.string.gesture_double_tap,
                    R.string.gesture_triple_tap,
                    R.string.gesture_long_press,
                    R.string.search_vibration,
                    R.string.lock_service_title,
                ),
        ) { stringResource(R.string.settings_gestures_summary) },
        SettingsEntry(
            page = SettingsPage.Search,
            section = SettingsSection.Behaviour,
            keywords = R.string.keywords_search,
            settings =
                listOf(
                    R.string.search_button,
                    R.string.search_most_used,
                    R.string.search_hidden,
                    R.string.search_shortcuts,
                    R.string.search_settings,
                    R.string.search_contacts,
                    R.string.web_search,
                    R.string.search_maps,
                    R.string.search_play_store,
                    R.string.search_youtube,
                    R.string.search_spotify,
                ),
        ) { stringResource(R.string.settings_search_summary) },
        SettingsEntry(
            page = SettingsPage.LaunchPause,
            section = SettingsSection.Behaviour,
            keywords = R.string.keywords_launch_pause,
            settings = listOf(R.string.launch_pause_length),
        ) { state -> launchPauseSummary(state.settings.launchPause) },
        SettingsEntry(
            page = SettingsPage.Focus,
            section = SettingsSection.Behaviour,
            keywords = R.string.keywords_focus,
            settings =
                listOf(
                    R.string.focus_apps_choose,
                    R.string.focus_duration,
                    R.string.focus_behavior,
                    R.string.focus_start,
                ),
            subPages = listOf(SettingsPage.FocusApps, SettingsPage.FocusSchedules),
        ) { state -> focusSummary(state.settings.focus, state.focusUntil) },
        SettingsEntry(
            page = SettingsPage.TimeLimits,
            section = SettingsSection.Behaviour,
            keywords = R.string.keywords_time_limits,
            settings = listOf(R.string.time_limits_enabled, R.string.time_limits_at_limit, R.string.usage_access_title),
            offered = { it.usageAccess != null },
        ) { state -> timeLimitsSummary(state.settings.timeLimits, state.usageAccess == true) },
        SettingsEntry(
            page = SettingsPage.Cartridges,
            section = SettingsSection.Behaviour,
            keywords = R.string.keywords_cartridges,
            settings = listOf(R.string.cartridges_new, R.string.cartridges_on_home),
        ) { state -> cartridgesSummary(state.settings.cartridges) },
        SettingsEntry(
            page = SettingsPage.Backup,
            section = SettingsSection.More,
            keywords = R.string.keywords_backup,
            settings = listOf(R.string.backup_export, R.string.backup_import),
        ) { stringResource(R.string.backup_summary) },
        SettingsEntry(
            page = SettingsPage.About,
            section = SettingsSection.More,
            keywords = R.string.keywords_about,
            settings =
                listOf(
                    R.string.source_code,
                    R.string.privacy,
                    R.string.coffee_title,
                    R.string.weather_attribution,
                    R.string.settings_run_setup,
                ),
            subPages = listOf(SettingsPage.Licenses, SettingsPage.CrashReports),
        ) { state -> stringResource(R.string.settings_about_summary, state.appVersion) },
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

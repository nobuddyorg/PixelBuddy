package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarInfo
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReport
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeShop
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeStatus
import io.github.nobuddyorg.pixelbuddy.core.data.icons.RenderTimings
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.NotificationAccess
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CalendarSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockPosition
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconSize
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppOutline
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppOutlineShape
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LaunchPauseSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PauseLength
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailSize
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SizeStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SkySteps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WidgetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetProvider
import io.github.nobuddyorg.pixelbuddy.core.designsystem.DitheredSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelClock
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

private typealias Update = ((Settings) -> Settings) -> Unit

private fun Update.appearance(change: (Appearance) -> Appearance) = this { it.copy(appearance = change(it.appearance)) }

private fun Update.gestures(change: (Gestures) -> Gestures) = this { it.copy(gestures = change(it.gestures)) }

/** The next value of an enum, wrapping around: for rows that cycle through their options. */
private inline fun <reified T : Enum<T>> T.next(): T = enumValues<T>().let { it[(ordinal + 1) % it.size] }

/**
 * The main page (#105): the search, and while nothing is typed in it every page in its section ([SettingsMenu]), with
 * a summary of what is set there. Above them, the rows that do something right away ([mainPageActions]).
 */
@Composable
internal fun MainPage(
    state: SettingsState,
    onAction: (SettingsAction) -> Unit,
) {
    val offered = SettingsMenu.filter { it.offered(state) }
    val actions = mainPageActions(state)
    SettingsSearch(
        initial = state.query,
        entries = offered,
        onQuery = { onAction(SettingsAction.Search(it)) },
        onOpen = onAction,
        actions = actions,
    ) {
        // Above the sections: while PixelBuddy isn't the home app, that comes first.
        actions.forEach { row ->
            ListRow(
                title = stringResource(row.title),
                subtitle = stringResource(row.summary),
                onClick = { onAction(row.action) },
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        SettingsSection.entries.forEach { section ->
            val rows = offered.filter { it.section == section }
            if (rows.isEmpty()) return@forEach
            SectionHeader(stringResource(section.title))
            rows.forEach { entry ->
                ListRow(
                    title = stringResource(entry.page.title),
                    subtitle = entry.summary(state),
                    onClick = { onAction(SettingsAction.Navigate(entry.page)) },
                )
            }
        }
    }
}

/** The accent and the scanlines; the moving sky lives with the pixel world now (#101). */
@Composable
internal fun AppearancePage(
    appearance: Appearance,
    update: Update,
) {
    SectionHeader(stringResource(R.string.accent_title))
    SwatchRow(
        options = Accent.entries,
        selected = appearance.accent,
        color = { Color(it.argb) },
        label = { stringResource(it.label) },
        onSelect = { accent -> update.appearance { it.copy(accent = accent) } },
    )
    Spacer(Modifier.height(8.dp))
    ToggleRow(
        title = stringResource(R.string.scanlines),
        subtitle = stringResource(R.string.scanlines_summary),
        checked = appearance.scanlines,
        onChange = { on -> update.appearance { it.copy(scanlines = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
}

@Composable
internal fun ClockPage(
    appearance: Appearance,
    systemIs24Hour: Boolean,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    val is24Hour =
        when (appearance.clockFormat) {
            ClockFormat.System -> systemIs24Hour
            ClockFormat.TwelveHour -> false
            ClockFormat.TwentyFourHour -> true
        }
    val look = appearance.look
    val advanced = appearance.advanced
    SectionHeader(stringResource(R.string.preview))
    PixelClock(
        text = if (is24Hour) "21:09" else "9:09",
        height = look.clockHeightDp.dp,
        color = Color(look.clockArgb),
        shadow = if (appearance.clockShadow) PixelBuddyColors.Shadow else null,
    )
    Spacer(Modifier.height(16.dp))
    ListRow(
        title = stringResource(R.string.clock_format),
        subtitle = clockFormatLabel(appearance.clockFormat, systemIs24Hour),
        onClick = { update.appearance { it.copy(clockFormat = it.clockFormat.next()) } },
    )
    ToggleRow(
        title = stringResource(R.string.clock_shadow),
        checked = appearance.clockShadow,
        onChange = { on -> update.appearance { it.copy(clockShadow = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    ChoiceRow(
        label = stringResource(R.string.clock_position),
        options = ClockPosition.entries,
        selected = appearance.clockPosition,
        text = {
            stringResource(
                when (it) {
                    ClockPosition.Start -> R.string.clock_position_left
                    ClockPosition.Center -> R.string.clock_position_center
                    ClockPosition.End -> R.string.clock_position_right
                },
            )
        },
        onSelect = { position -> update.appearance { it.copy(clockPosition = position) } },
    )
    // A step an exact value replaces (#110) says so, and a tap opens Advanced, where that value is: changing the step
    // would do nothing on home, and come back unseen once the value is automatic again.
    val openAdvanced = { onAction(SettingsAction.Navigate(SettingsPage.Advanced)) }
    ListRow(
        title = stringResource(R.string.clock_size),
        subtitle = exactOr(advanced.clockHeightDp?.let { "${look.clockHeightDp} dp" }, appearance.clockSize.label),
        onClick =
            stepOr(advanced.clockHeightDp, openAdvanced) {
                update.appearance { it.copy(clockSize = it.clockSize.next()) }
            },
    )
    ListRow(
        title = stringResource(R.string.text_size),
        subtitle =
            exactOr(advanced.textSp?.let { "${look.textSp} sp" }, appearance.textSize.label) + " · " +
                stringResource(R.string.text_size_summary),
        onClick =
            stepOr(advanced.textSp, openAdvanced) {
                update.appearance { it.copy(textSize = it.textSize.next()) }
            },
    )
    ListRow(
        title = stringResource(R.string.icon_size),
        subtitle = exactOr(advanced.iconDp?.let { "${look.iconDp} dp" }, appearance.iconSize.label),
        onClick =
            stepOr(advanced.iconDp, openAdvanced) {
                update.appearance { it.copy(iconSize = it.iconSize.next()) }
            },
    )
    ListRow(
        title = stringResource(R.string.info_size),
        subtitle = exactOr(advanced.infoSp?.let { "${look.infoSp} sp" }, appearance.infoSize.label),
        onClick =
            stepOr(advanced.infoSp, openAdvanced) {
                update.appearance { it.copy(infoSize = it.infoSize.next()) }
            },
    )
    ToggleRow(
        title = stringResource(R.string.favorite_labels),
        subtitle = stringResource(R.string.favorite_labels_summary),
        checked = appearance.favoriteLabels,
        onChange = { on -> update.appearance { it.copy(favoriteLabels = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    ListRow(
        title = stringResource(R.string.last_app),
        subtitle = stringResource(appearance.lastApp.label),
        onClick = { update.appearance { it.copy(lastApp = it.lastApp.next()) } },
    )
    // Only while home marks the last started app at all (#93).
    if (appearance.lastApp != LastAppPlacement.Off) {
        ChoiceRow(
            label = stringResource(R.string.last_app_outline),
            options = LastAppOutline.entries,
            selected = appearance.lastAppOutline,
            text = { stringResource(it.label) },
            onSelect = { outline -> update.appearance { it.copy(lastAppOutline = outline) } },
        )
        // Rounded like the icons' plate, or square (#112); nothing to shape without an outline.
        if (appearance.lastAppOutline != LastAppOutline.Off) {
            ChoiceRow(
                label = stringResource(R.string.last_app_outline_shape),
                options = LastAppOutlineShape.entries,
                selected = appearance.lastAppOutlineShape,
                text = { stringResource(it.label) },
                onSelect = { shape -> update.appearance { it.copy(lastAppOutlineShape = shape) } },
            )
        }
    }
    ListRow(
        title = stringResource(R.string.rail_size),
        subtitle = exactOr(advanced.railSp?.let { "${look.railSp.roundToInt()} sp" }, appearance.railSize.label),
        onClick =
            stepOr(advanced.railSp, openAdvanced) {
                update.appearance { it.copy(railSize = it.railSize.next()) }
            },
    )
    ToggleRow(
        title = stringResource(R.string.rail_only_while_touched),
        subtitle = stringResource(R.string.rail_only_while_touched_summary),
        checked = appearance.railOnlyWhileTouched,
        onChange = { on -> update.appearance { it.copy(railOnlyWhileTouched = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    ToggleRow(
        title = stringResource(R.string.rail_only_letters_with_apps),
        subtitle = stringResource(R.string.rail_only_letters_with_apps_summary),
        checked = appearance.railOnlyLettersWithApps,
        onChange = { on -> update.appearance { it.copy(railOnlyLettersWithApps = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
}

/** What a tap on a step's row does: [openAdvanced] while an [exact] value replaces the step (#110), else [next]. */
private fun stepOr(
    exact: Int?,
    openAdvanced: () -> Unit,
    next: () -> Unit,
): () -> Unit = if (exact != null) openAdvanced else next

/** "Exactly [exact] (Advanced)" while an exact value replaces a step (#110), else the [step]'s name. */
@Composable
@ReadOnlyComposable
private fun exactOr(
    exact: String?,
    step: Int,
): String = if (exact != null) stringResource(R.string.advanced_exact, exact) else stringResource(step)

/**
 * All app icons (#105): the style of all of them, which opens the editor, and every app, those with their own icon
 * first (#14); a tap opens the editor for that app.
 */
@Composable
internal fun IconsPage(
    apps: List<LauncherApp>,
    settings: Settings,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        ListRow(
            title = stringResource(R.string.icons_style_all),
            subtitle = iconStyleName(settings.iconStyle),
            onClick = { onAction(SettingsAction.Navigate(SettingsPage.IconStyle)) },
        )
        SectionHeader(stringResource(R.string.icons_single_apps))
        BasicText(stringResource(R.string.icons_single_apps_text), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        val (own, others) = apps.partition { settings.iconOverrideFor(it.key) != null }
        (own + others).forEach { app ->
            val override = settings.iconOverrideFor(app.key)
            ListRow(
                title = app.displayLabel(),
                subtitle =
                    if (override == null) {
                        stringResource(R.string.icons_app_global)
                    } else {
                        stringResource(R.string.icons_app_own) + " · " + iconStyleName(override.style)
                    },
                onClick = { onAction(SettingsAction.EditAppIcon(app)) },
            )
        }
    }
}

/** Favorites, hidden apps and, while there are any, the [renamed] apps (#99), each back to its own name with a tap. */
@Composable
internal fun AppsPage(
    favorites: List<LauncherApp>,
    hiddenApps: List<LauncherApp>,
    update: Update,
    renamed: List<LauncherApp> = emptyList(),
) {
    SectionHeader(stringResource(R.string.favorites_title))
    if (favorites.isEmpty()) {
        BasicText(stringResource(R.string.favorites_empty), style = BodyStyle)
    }
    // The stored favorites can hold apps not shown here (#148): moves count in the shown ones.
    val shownKeys = favorites.map { it.key }
    favorites.forEachIndexed { index, app ->
        val label = app.displayLabel()
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 56.dp)) {
            BasicText(label, style = BodyStyle, maxLines = 1, modifier = Modifier.weight(1f))
            if (index > 0) {
                IconButton("▲", stringResource(R.string.favorite_up, label)) {
                    update { it.withFavoriteMoved(app.key, -1, shownKeys) }
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
            if (index < favorites.lastIndex) {
                IconButton("▼", stringResource(R.string.favorite_down, label)) {
                    update { it.withFavoriteMoved(app.key, 1, shownKeys) }
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
            IconButton("✕", stringResource(R.string.favorite_remove, label)) { update { it.withoutFavorite(app.key) } }
        }
    }

    SectionHeader(stringResource(R.string.settings_hidden_apps))
    if (hiddenApps.isEmpty()) {
        BasicText(stringResource(R.string.settings_hidden_apps_empty), style = BodyStyle)
    } else {
        val showAgain = stringResource(R.string.settings_hidden_app_show)
        hiddenApps.forEach { app ->
            ListRow(title = app.displayLabel(), subtitle = showAgain, onClick = { update { it.withShown(app.key) } })
        }
    }

    // Renaming is in the long-press menu on home: nothing to explain while no app has a name of its own.
    if (renamed.isNotEmpty()) {
        SectionHeader(stringResource(R.string.settings_renamed_apps))
        renamed.forEach { app ->
            ListRow(
                title = app.displayLabel(),
                subtitle = stringResource(R.string.settings_renamed_app_reset, app.originalLabel),
                onClick = { update { it.withLabel(app.key, null) } },
            )
        }
    }
}

@Composable
internal fun LauncherApp.displayLabel(): String =
    if (isMainProfile) label else stringResource(R.string.settings_work_app, label)

/** A 48 dp button showing a single [symbol]; [description] is what TalkBack reads. */
@Composable
internal fun IconButton(
    symbol: String,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
    ) {
        BasicText(symbol, style = BodyStyle)
    }
}

/**
 * What the gestures do. "Lock" is offered only if [lockServiceOn] isn't null (locking is available at all); while a
 * gesture locks, the page explains the lock service and, while it is off, offers turning it on. Cycling a row onto
 * "Open an app" opens the app picker (#96); the row then names the app, one of [apps]. Tapping a row that opens an
 * app opens the picker again, so the app can be changed, also once it is gone; its "Nothing" goes on in the cycle.
 * Below them, the click as a swipe up gets far enough to open the search, the one gesture that pulls something in.
 * While the swipe up does something else, the row stays, so the settings search finds it, and says why it does nothing.
 */
@Composable
internal fun GesturesPage(
    gestures: Gestures,
    lockServiceOn: Boolean?,
    apps: List<LauncherApp>,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    @Composable
    fun GestureRow(gesture: Gesture) =
        ListRow(
            title = stringResource(gesture.title),
            subtitle = gestures.label(gesture, apps),
            onClick = {
                val action = gestures.action(gesture)
                val next = action.nextGesture(canLock = lockServiceOn != null)
                // An app is chosen first; until then the gesture stays as it was. With an app already, another can
                // be chosen without going round the whole cycle.
                if (action == GestureAction.App || next == GestureAction.App) {
                    onAction(SettingsAction.ChooseGestureApp(gesture))
                } else {
                    update.gestures { it.with(gesture, next) }
                }
            },
        )

    Spacer(Modifier.height(16.dp))
    GestureRow(Gesture.SwipeUp)
    GestureRow(Gesture.SwipeDown)
    GestureRow(Gesture.SwipeLeft)
    GestureRow(Gesture.SwipeRight)
    GestureRow(Gesture.DoubleTap)
    if (gestures.effectiveLongPress == gestures.longPress) {
        GestureRow(Gesture.LongPress)
    } else {
        // Without a swipe to the settings, the long press is the way there: not changeable.
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(vertical = 8.dp)
                .semantics(true) {},
        ) {
            BasicText(stringResource(R.string.gesture_long_press), style = BodyStyle)
            BasicText(
                stringResource(GestureAction.Settings.label) + " · " +
                    stringResource(R.string.gesture_long_press_forced),
                style = MutedStyle,
            )
        }
    }
    ToggleRow(
        title = stringResource(R.string.search_vibration),
        subtitle =
            stringResource(
                // Only a swipe up pulls the search in: set to something else, nothing gets that far to click.
                if (gestures.swipeUp == GestureAction.Search) {
                    R.string.search_vibration_summary
                } else {
                    R.string.search_vibration_unused
                },
            ),
        checked = gestures.searchVibration,
        onChange = { on -> update.gestures { it.copy(searchVibration = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    if (gestures.usesLock && lockServiceOn != null) {
        LockServiceInfo(on = lockServiceOn, onTurnOn = { onAction(SettingsAction.TurnOnLockService) })
    }
}

/**
 * What the search on home finds besides apps (#69), what it shows before anything is typed (the most used apps), and
 * its "▲ Search" button (#90); a page of its own since #105, not among the gestures, where it was hard to find.
 * Contacts ask for their permission first. Turning the most used apps off deletes their counts at once: the app
 * watches the setting itself, so an import that turns them off does too.
 */
@Composable
internal fun SearchPage(
    gestures: Gestures,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    ToggleRow(
        title = stringResource(R.string.search_button),
        subtitle =
            stringResource(
                // Turned off, but no gesture opens the search: it stays, so the search can be reached (#90).
                if (!gestures.searchButton && gestures.showsSearchButton) {
                    R.string.search_button_forced
                } else {
                    R.string.search_button_summary
                },
            ),
        checked = gestures.searchButton,
        onChange = { on -> update.gestures { it.copy(searchButton = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    ToggleRow(
        title = stringResource(R.string.search_most_used),
        subtitle = stringResource(R.string.search_most_used_summary),
        checked = gestures.searchMostUsed,
        onChange = { on -> update.gestures { it.copy(searchMostUsed = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    ToggleRow(
        title = stringResource(R.string.search_shortcuts),
        subtitle = stringResource(R.string.search_shortcuts_summary),
        checked = gestures.searchShortcuts,
        onChange = { on -> update.gestures { it.copy(searchShortcuts = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    ToggleRow(
        title = stringResource(R.string.search_settings),
        subtitle = stringResource(R.string.search_settings_summary),
        checked = gestures.searchSettings,
        onChange = { on -> update.gestures { it.copy(searchSettings = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    ToggleRow(
        title = stringResource(R.string.search_contacts),
        subtitle = stringResource(R.string.search_contacts_summary),
        checked = gestures.searchContacts,
        onChange = { on ->
            if (on) {
                onAction(SettingsAction.EnableContactSearch)
            } else {
                update.gestures { it.copy(searchContacts = false) }
            }
        },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    ToggleRow(
        title = stringResource(R.string.web_search),
        subtitle = stringResource(R.string.web_search_summary),
        checked = gestures.webSearch,
        onChange = { on -> update.gestures { it.copy(webSearch = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
}

/** "Off" while no app has a pause before it opens (#98), else how many have one and how long it is. */
@Composable
internal fun launchPauseSummary(pause: LaunchPauseSettings): String =
    if (pause.apps.isEmpty()) {
        stringResource(R.string.launch_pause_summary_off)
    } else {
        pluralStringResource(R.plurals.launch_pause_summary, pause.apps.size, pause.apps.size, pause.length.seconds)
    }

/**
 * The pause before chosen apps open from home (#98): what it does and where it doesn't apply, how long it is, and
 * every [apps] as a switch, hidden ones too. Those with a pause when the page opens come first; a switch doesn't
 * move its row, so the next tap lands where the finger is. The long-press menu on home switches it too.
 */
@Composable
internal fun LaunchPausePage(
    pause: LaunchPauseSettings,
    apps: List<LauncherApp>,
    update: Update,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.launch_pause_explanation), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        BasicText(stringResource(R.string.launch_pause_only_here), style = MutedStyle)
        ChoiceRow(
            label = stringResource(R.string.launch_pause_length),
            options = PauseLength.entries,
            selected = pause.length,
            text = { stringResource(R.string.launch_pause_seconds, it.seconds) },
            onSelect = { length -> update { it.copy(launchPause = it.launchPause.copy(length = length)) } },
        )
        SectionHeader(stringResource(R.string.launch_pause_apps))
        // Fixed once per visit, also across a rotation: chosen apps only move up the next time.
        val chosenFirst = rememberSaveable { ArrayList(pause.apps.map { it.id }) }
        val locale = LocalConfiguration.current.locales[0]
        val sorted =
            remember(apps, locale, chosenFirst) {
                val first = chosenFirst.toSet()
                // As in the app list: hidden ones sort among the others.
                AppSorter(locale).sort(apps).map { it.app }.sortedBy { it.key.id !in first }
            }
        sorted.forEach { app ->
            key(app.key) {
                ToggleRow(
                    title = app.displayLabel(),
                    checked = app.key in pause.apps,
                    onChange = { on -> update { it.withLaunchPause(app.key, on) } },
                    on = stringResource(R.string.toggle_on),
                    off = stringResource(R.string.toggle_off),
                )
            }
        }
    }
}

/**
 * Opt-in features that need the notification access (#24): what they show, what the access means, and while it
 * isn't granted how to grant it, with the steps for [restrictedSettings] (#100). Turning a feature on without the
 * access explains it in a dialog first (see [SettingsAction.SetNotificationDots]).
 */
@Composable
internal fun NotificationsPage(
    notifications: NotificationSettings,
    access: NotificationAccess?,
    restrictedSettings: Boolean,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    ToggleRow(
        title = stringResource(R.string.notification_dots),
        subtitle = stringResource(R.string.notification_dots_summary),
        checked = notifications.dots,
        onChange = { on -> onAction(SettingsAction.SetNotificationDots(on)) },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    if (notifications.dots) {
        ToggleRow(
            title = stringResource(R.string.notification_dots_ignore_silent),
            subtitle = stringResource(R.string.notification_dots_ignore_silent_summary),
            checked = notifications.ignoreSilent,
            onChange = { on -> update { it.copy(notifications = it.notifications.copy(ignoreSilent = on)) } },
            on = stringResource(R.string.toggle_on),
            off = stringResource(R.string.toggle_off),
        )
    }
    ToggleRow(
        title = stringResource(R.string.media_controls),
        subtitle = stringResource(R.string.media_controls_summary),
        checked = notifications.media,
        onChange = { on -> onAction(SettingsAction.SetMediaControls(on)) },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    if (notifications.media) {
        BasicText(stringResource(R.string.media_controls_note), style = MutedStyle)
    }
    if (notifications.needsAccess && access != null) {
        // Media controls need only the grant: without the dots, a listener that isn't connected changes nothing.
        val shown =
            when {
                access == NotificationAccess.Disconnected && !notifications.dots -> NotificationAccess.Connected
                else -> access
            }
        NotificationAccessInfo(shown, restrictedSettings, onAction)
    }
}

/**
 * The notification access (#24, #100): granted, granted but not connected, or not granted, what it means, and the
 * way to allow it; for [restrictedSettings], also the way through App info.
 */
@Composable
private fun NotificationAccessInfo(
    access: NotificationAccess,
    restrictedSettings: Boolean,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        SectionHeader(stringResource(R.string.notification_access_title))
        val granted = access == NotificationAccess.Connected
        BasicText(
            stringResource(
                when (access) {
                    NotificationAccess.Connected -> R.string.notification_access_on
                    NotificationAccess.Disconnected -> R.string.notification_access_disconnected
                    NotificationAccess.NotGranted -> R.string.notification_access_off
                },
            ),
            style = BodyStyle.copy(color = if (granted) PixelBuddyTheme.style.accent else BodyStyle.color),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(Modifier.height(8.dp))
        BasicText(stringResource(R.string.notification_access_explanation), style = MutedStyle)
        when (access) {
            NotificationAccess.Connected -> {}

            NotificationAccess.Disconnected -> {
                Spacer(Modifier.height(8.dp))
                BasicText(stringResource(R.string.notification_access_disconnected_help), style = MutedStyle)
                TextButton(
                    stringResource(R.string.notification_access_open),
                    { onAction(SettingsAction.AllowNotificationAccess) },
                )
            }

            NotificationAccess.NotGranted -> {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    stringResource(R.string.notification_access_allow),
                    { onAction(SettingsAction.AllowNotificationAccess) },
                )
                // Only where Android restricts it: an APK install on Android 13+ (#100).
                if (restrictedSettings) {
                    BasicText(stringResource(R.string.notification_access_restricted), style = MutedStyle)
                    TextButton(
                        stringResource(R.string.notification_access_app_info),
                        { onAction(SettingsAction.OpenAppInfo) },
                    )
                }
            }
        }
    }
}

/** The widget slot (#26): which widget, where, how tall; add, change or remove it. */
@Composable
internal fun WidgetPage(
    widget: WidgetSettings,
    ui: WidgetUi,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        val label = ui.label
        when {
            widget.id == null -> {
                BasicText(stringResource(R.string.widget_explain), style = MutedStyle)
            }

            label == null -> {
                BasicText(stringResource(R.string.widget_gone), style = BodyStyle)
            }

            else -> {
                BasicText(label, style = BodyStyle)
            }
        }
        ui.message?.let {
            BasicText(
                stringResource(it),
                style = MutedStyle,
                modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            stringResource(if (widget.id == null) R.string.widget_add else R.string.widget_change),
            { onAction(SettingsAction.Navigate(SettingsPage.WidgetPicker)) },
        )
        if (widget.id == null) return@Column
        TextButton(stringResource(R.string.widget_remove), { onAction(SettingsAction.RemoveWidget) })
        if (label == null) return@Column
        ToggleRow(
            title = stringResource(R.string.widget_below),
            subtitle = stringResource(R.string.widget_below_summary),
            checked = widget.below,
            onChange = { on -> update { it.copy(widget = it.widget.copy(below = on)) } },
            on = stringResource(R.string.toggle_on),
            off = stringResource(R.string.toggle_off),
        )
        val heights = ui.heights
        if (heights != null && heights.resizable) {
            // Steps of 8 dp: the pixel grid of home.
            val height = (widget.heightDp ?: heights.default).coerceIn(heights.min, heights.max)
            PixelSlider(
                label = stringResource(R.string.widget_height),
                value = height / HEIGHT_STEP,
                range = (heights.min + HEIGHT_STEP - 1) / HEIGHT_STEP..heights.max / HEIGHT_STEP,
                valueText = "${height / HEIGHT_STEP * HEIGHT_STEP} dp",
                onChange = { steps -> update { it.copy(widget = it.widget.copy(heightDp = steps * HEIGHT_STEP)) } },
            )
        }
    }
}

private const val HEIGHT_STEP = 8

/** Every widget the apps offer, by app; picking one adds it. */
@Composable
internal fun WidgetPickerPage(
    providers: List<WidgetProvider>,
    onAction: (SettingsAction) -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    if (providers.isEmpty()) {
        BasicText(stringResource(R.string.widget_no_providers), style = MutedStyle)
    }
    providers.forEach { provider ->
        ListRow(
            title = provider.label,
            subtitle = provider.appLabel,
            onClick = { onAction(SettingsAction.AddWidget(provider)) },
        )
    }
}

/**
 * The next calendar event on home (#27): on/off (asking for the calendar permission when turned on), all-day events,
 * and which calendars. On without [access], it says so and asks again (#105).
 */
@Composable
internal fun CalendarPage(
    calendar: CalendarSettings,
    calendars: List<CalendarInfo>,
    denied: Boolean,
    access: Boolean,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    ToggleRow(
        title = stringResource(R.string.calendar_next_event),
        subtitle = stringResource(R.string.calendar_next_event_summary),
        checked = calendar.enabled,
        onChange = { on ->
            if (on) {
                onAction(SettingsAction.EnableCalendar)
            } else {
                update { it.copy(calendar = it.calendar.copy(enabled = false)) }
            }
        },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    if (denied) {
        BasicText(
            stringResource(R.string.calendar_denied),
            style = MutedStyle,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    } else if (calendar.enabled && !access) {
        // Taken back in Android's settings, or never given on this phone (an imported backup): never a silent
        // failure, like the notification access (#100).
        BasicText(
            stringResource(R.string.calendar_no_access),
            style = MutedStyle,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        TextButton(stringResource(R.string.calendar_allow), { onAction(SettingsAction.EnableCalendar) })
    }
    if (!calendar.enabled) return
    ToggleRow(
        title = stringResource(R.string.calendar_all_day),
        subtitle = stringResource(R.string.calendar_all_day_summary),
        checked = calendar.allDay,
        onChange = { on -> update { it.copy(calendar = it.calendar.copy(allDay = on)) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    if (calendars.isEmpty()) return
    SectionHeader(stringResource(R.string.calendar_calendars))
    calendars.forEach { info ->
        val chosen = calendar.calendars
        val shown = chosen == null || info.id in chosen
        ToggleRow(
            title = info.name,
            subtitle = info.account,
            checked = shown,
            onChange = { on ->
                update { settings ->
                    val current = settings.calendar.calendars ?: calendars.mapTo(HashSet()) { it.id }
                    val chosen = if (on) current + info.id else current - info.id
                    // Every calendar chosen is the same as all, which also takes in calendars added later.
                    val stored = chosen.takeUnless { it.containsAll(calendars.map(CalendarInfo::id)) }
                    settings.copy(calendar = settings.calendar.copy(calendars = stored))
                }
            },
            on = stringResource(R.string.toggle_on),
            off = stringResource(R.string.toggle_off),
        )
    }
}

/** What the lock service is and does (#16), and while it is off how to turn it on. */
@Composable
private fun LockServiceInfo(
    on: Boolean,
    onTurnOn: () -> Unit,
) {
    Column {
        SectionHeader(stringResource(R.string.lock_service_title))
        BasicText(
            stringResource(if (on) R.string.lock_service_on else R.string.lock_service_off),
            style = BodyStyle.copy(color = if (on) PixelBuddyTheme.style.accent else BodyStyle.color),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(Modifier.height(8.dp))
        BasicText(stringResource(R.string.lock_service_explanation), style = MutedStyle)
        if (!on) {
            Spacer(Modifier.height(8.dp))
            TextButton(stringResource(R.string.lock_service_turn_on), onTurnOn)
            BasicText(stringResource(R.string.lock_service_restricted), style = MutedStyle)
        }
    }
}

/**
 * Choosing the app [gesture] opens (#96) from [apps], or nothing: the way on in the cycle without an app. Back
 * leaves the gesture as it was.
 */
@Composable
internal fun GestureAppContent(
    gesture: Gesture,
    apps: List<LauncherApp>,
    onPick: (LauncherApp?) -> Unit,
    onBack: () -> Unit,
) {
    AppPickerContent(stringResource(gesture.title), apps, onPick, onBack) {
        item { ListRow(title = stringResource(R.string.gesture_nothing), subtitle = "", onClick = { onPick(null) }) }
        item { SectionHeader(stringResource(R.string.gesture_app)) }
    }
}

/** What [gesture] does, as its row says: an app by its name (#96), or that its app is missing. */
@Composable
private fun Gestures.label(
    gesture: Gesture,
    apps: List<LauncherApp>,
): String {
    val action = action(gesture)
    if (action != GestureAction.App) return stringResource(action.label)
    val app = app(gesture)?.let { key -> apps.firstOrNull { it.key == key } }
    return if (app != null) {
        stringResource(R.string.gesture_app_named, app.displayLabel())
    } else {
        stringResource(R.string.gesture_app_missing)
    }
}

/** The next gesture action to cycle to; [GestureAction.Lock] only if locking is available. */
private fun GestureAction.nextGesture(canLock: Boolean): GestureAction {
    val next = next()
    return if (next == GestureAction.Lock && !canLock) next.next() else next
}

/**
 * Sky, dithering and the wallpaper. The sky is one of the fixed [Sky] gradients or follows the sun (#28), from the
 * weather's place if [hasWeatherPlace], else from the time zone.
 */
@Composable
internal fun WallpaperPage(
    appearance: Appearance,
    status: WallpaperStatus,
    update: Update,
    onAction: (SettingsAction) -> Unit,
    hasWeatherPlace: Boolean = false,
) {
    SectionHeader(stringResource(R.string.sky_title))
    ToggleRow(
        title = stringResource(R.string.sky_follows_sun),
        subtitle =
            stringResource(
                if (hasWeatherPlace) R.string.sky_follows_sun_place else R.string.sky_follows_sun_zone,
            ),
        checked = appearance.skyFollowsSun,
        onChange = { on -> update.appearance { it.copy(skyFollowsSun = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
    if (appearance.skyFollowsSun) {
        SkyPhaseStrip(appearance)
        ChoiceRow(
            label = stringResource(R.string.sky_steps),
            options = SkySteps.entries,
            selected = appearance.skySteps,
            text = { stringResource(if (it == SkySteps.Four) R.string.sky_steps_four else R.string.sky_steps_eight) },
            onSelect = { steps -> update.appearance { it.copy(skySteps = steps) } },
        )
        ToggleRow(
            title = stringResource(R.string.sky_dark_nights),
            subtitle = stringResource(R.string.sky_dark_nights_summary),
            checked = appearance.darkNights,
            onChange = { on -> update.appearance { it.copy(darkNights = on) } },
            on = stringResource(R.string.toggle_on),
            off = stringResource(R.string.toggle_off),
        )
    } else {
        SwatchRow(
            options = Sky.entries,
            selected = appearance.sky,
            color = { Color(it.stops.last()) },
            label = { stringResource(it.label) },
            onSelect = { sky -> update.appearance { it.copy(sky = sky) } },
            swatch = { sky ->
                DitheredSky(
                    colors = sky.stops.map { Color(it) },
                    dithering = appearance.dithering,
                    scanlines = false,
                    modifier = Modifier.size(width = 32.dp, height = 72.dp),
                )
            },
        )
    }
    ToggleRow(
        title = stringResource(R.string.dithering),
        subtitle = stringResource(R.string.dithering_summary),
        checked = appearance.dithering,
        onChange = { on -> update.appearance { it.copy(dithering = on) } },
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )

    SectionHeader(stringResource(R.string.wallpaper_set))
    Row {
        // The wallpaper exactly as it will look: sky, dithering and scanlines from the theme.
        DitheredSky(
            modifier =
                Modifier
                    .size(width = 96.dp, height = 200.dp)
                    .border(2.dp, PixelBuddyColors.TextMuted),
        )
        Column(Modifier.padding(start = 16.dp).widthIn(max = 240.dp)) {
            BasicText(stringResource(R.string.wallpaper_explain), style = MutedStyle)
            WallpaperTarget.entries.forEach { target ->
                TextButton(stringResource(target.label), { onAction(SettingsAction.SetWallpaper(target)) })
            }
        }
    }
    ChoiceRow(
        label = stringResource(R.string.wallpaper_sync),
        options = WallpaperSync.entries,
        selected = appearance.wallpaperSync,
        text = { stringResource(it.label) },
        onSelect = { sync -> update.appearance { it.copy(wallpaperSync = sync) } },
    )
    BasicText(stringResource(R.string.wallpaper_sync_summary), style = MutedStyle)
    val message =
        when (status) {
            WallpaperStatus.Idle -> null
            WallpaperStatus.Working -> R.string.wallpaper_working
            WallpaperStatus.Done -> R.string.wallpaper_done
            WallpaperStatus.Failed -> R.string.wallpaper_failed
            WallpaperStatus.NotAllowed -> R.string.wallpaper_not_allowed
        }
    if (message != null) {
        BasicText(
            stringResource(message),
            style = BodyStyle,
            modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
internal fun BackupPage(
    message: Int?,
    hasGoogleDrive: Boolean,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.backup_text), style = BodyStyle)
        Spacer(Modifier.height(8.dp))
        TextButton(stringResource(R.string.backup_export), { onAction(SettingsAction.ExportSettings) })
        TextButton(stringResource(R.string.backup_import), { onAction(SettingsAction.ImportSettings) })
        if (hasGoogleDrive) {
            TextButton(stringResource(R.string.backup_export_drive), { onAction(SettingsAction.ExportToDrive) })
            TextButton(stringResource(R.string.backup_import_drive), { onAction(SettingsAction.ImportFromDrive) })
            BasicText(stringResource(R.string.backup_drive_hint), style = MutedStyle)
        }
        Spacer(Modifier.height(8.dp))
        BasicText(stringResource(R.string.backup_switch_versions), style = MutedStyle)
        if (message != null) {
            BasicText(
                stringResource(message),
                style = BodyStyle,
                modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
internal fun AboutPage(
    state: SettingsState,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.settings_version, state.appVersion), style = BodyStyle)
        Spacer(Modifier.height(8.dp))
        ListRow(
            title = stringResource(R.string.source_code),
            subtitle = stringResource(R.string.source_code_link),
            onClick = { onAction(SettingsAction.OpenSource) },
        )
        ListRow(
            title = stringResource(R.string.privacy),
            subtitle = stringResource(R.string.privacy_summary),
            onClick = { onAction(SettingsAction.OpenPrivacy) },
        )
        state.coffee?.let { coffee ->
            ListRow(
                title = stringResource(R.string.coffee_title),
                subtitle =
                    when (coffee) {
                        is CoffeeUi.Link -> coffee.label
                        is CoffeeUi.Shop -> stringResource(R.string.coffee_through_play)
                    },
                onClick = { onAction(SettingsAction.OpenCoffee) },
            )
        }
        ListRow(
            title = stringResource(R.string.licenses),
            subtitle = stringResource(R.string.licenses_summary),
            onClick = { onAction(SettingsAction.Navigate(SettingsPage.Licenses)) },
        )
        WeatherAttribution(onClick = { onAction(SettingsAction.Weather(WeatherAction.OpenAttribution)) })
        ListRow(
            title = stringResource(R.string.crash_reports_title),
            subtitle =
                if (state.reports.isEmpty()) {
                    stringResource(R.string.crash_reports_empty)
                } else {
                    stringResource(R.string.crash_reports_count, state.reports.size)
                },
            onClick = { onAction(SettingsAction.Navigate(SettingsPage.CrashReports)) },
        )
        // Rarely needed, so here rather than on the main page (#105).
        if (state.canRunSetup) {
            ListRow(
                title = stringResource(R.string.settings_run_setup),
                subtitle = stringResource(R.string.settings_run_setup_summary),
                onClick = { onAction(SettingsAction.RunSetup) },
            )
        }
        IconTimings(state.neonTimings, state.pixelTimings)
    }
}

/** Render times of the icons on this phone (#29), so the budget can be checked without tools. */
@Composable
private fun IconTimings(
    neon: RenderTimings.Summary?,
    pixel: RenderTimings.Summary?,
) {
    if (neon == null && pixel == null) return
    Column(Modifier.padding(vertical = 8.dp).semantics(true) {}) {
        BasicText(stringResource(R.string.icon_timings), style = BodyStyle)
        listOfNotNull(
            neon?.let { R.plurals.icon_timings_neon to it },
            pixel?.let { R.plurals.icon_timings_pixels to it },
        ).forEach { (text, t) ->
            BasicText(pluralStringResource(text, t.count, t.medianMs, t.p90Ms, t.count), style = MutedStyle)
        }
    }
}

/** Coffees from Google Play (#77), each bought as often as someone likes. */
@Composable
internal fun CoffeePage(
    shop: CoffeeShop,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.coffee_text), style = BodyStyle)
        Spacer(Modifier.height(8.dp))
        shop.coffees.forEach { coffee ->
            TextButton(
                stringResource(R.string.coffee_buy, coffee.name, coffee.price),
                { onAction(SettingsAction.BuyCoffee(coffee)) },
            )
        }
        val message =
            when (shop.status) {
                CoffeeStatus.Loading -> R.string.coffee_loading
                CoffeeStatus.Ready -> null
                CoffeeStatus.Unavailable -> R.string.coffee_unavailable
                CoffeeStatus.Pending -> R.string.coffee_pending
                CoffeeStatus.Thanks -> R.string.coffee_thanks
                CoffeeStatus.Failed -> R.string.coffee_failed
            }
        if (message != null) {
            BasicText(
                stringResource(message),
                style = BodyStyle,
                modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
internal fun LicensesPage(fontLicense: String?) {
    Spacer(Modifier.height(16.dp))

    @Composable
    fun Entry(
        name: String,
        license: String,
    ) = Column(Modifier.padding(vertical = 8.dp).semantics(true) {}) {
        BasicText(name, style = BodyStyle)
        BasicText(license, style = MutedStyle)
    }

    Entry(stringResource(R.string.license_font), stringResource(R.string.license_font_name))
    Entry(stringResource(R.string.weather_attribution), stringResource(R.string.weather_attribution_licence))
    Entry(stringResource(R.string.license_libraries), stringResource(R.string.license_apache))
    if (fontLicense != null) {
        SectionHeader(stringResource(R.string.license_font_text))
        BasicText(
            fontLicense,
            style = MutedStyle.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp),
        )
    }
}

@Composable
internal fun CrashReportsPage(
    reports: List<CrashReport>,
    zone: ZoneId,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        val locale = LocalConfiguration.current.locales[0]
        val timeFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(locale).withZone(zone)
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.crash_reports_privacy), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        if (reports.isEmpty()) {
            BasicText(stringResource(R.string.crash_reports_empty), style = BodyStyle)
            return@Column
        }
        reports.forEach { report ->
            ListRow(
                title = timeFormat.format(report.time),
                subtitle = report.summary,
                onClick = { onAction(SettingsAction.OpenReport(report.id)) },
            )
        }
        TextButton(stringResource(R.string.crash_reports_delete_all), { onAction(SettingsAction.DeleteAllReports) })
    }
}

@Composable
internal fun clockFormatLabel(
    format: ClockFormat,
    systemIs24Hour: Boolean,
): String =
    when (format) {
        ClockFormat.System -> {
            stringResource(
                R.string.clock_format_system,
                stringResource(if (systemIs24Hour) R.string.clock_format_24 else R.string.clock_format_12),
            )
        }

        ClockFormat.TwelveHour -> {
            stringResource(R.string.clock_format_12)
        }

        ClockFormat.TwentyFourHour -> {
            stringResource(R.string.clock_format_24)
        }
    }

@Composable
internal fun iconStyleName(setting: IconStyleSetting): String {
    val preset = stringResource(setting.basePreset.label)
    return if (setting.custom == null) preset else stringResource(R.string.icons_custom, preset)
}

internal val Accent.label: Int
    get() =
        when (this) {
            Accent.Orange -> R.string.accent_orange
            Accent.Pink -> R.string.accent_pink
            Accent.Yellow -> R.string.accent_yellow
            Accent.Green -> R.string.accent_green
            Accent.Cyan -> R.string.accent_cyan
            Accent.Lavender -> R.string.accent_lavender
        }

/** The day's skies from night to night, as a preview of what following the sun looks like with these settings. */
@Composable
private fun SkyPhaseStrip(appearance: Appearance) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.clearAndSetSemantics {},
        ) {
            SkyPhase.day(fourSteps = appearance.skySteps == SkySteps.Four).forEach { phase ->
                DitheredSky(
                    colors = phase.stops(appearance.darkNights).map { Color(it) },
                    dithering = appearance.dithering,
                    scanlines = false,
                    modifier = Modifier.size(width = 24.dp, height = 72.dp),
                )
            }
        }
        BasicText(stringResource(R.string.sky_phases), style = MutedStyle, modifier = Modifier.padding(top = 4.dp))
    }
}

internal val Sky.label: Int
    get() =
        when (this) {
            Sky.Dusk -> R.string.sky_dusk
            Sky.Night -> R.string.sky_night
            Sky.Dawn -> R.string.sky_dawn
            Sky.Forest -> R.string.sky_forest
            Sky.Ocean -> R.string.sky_ocean
            Sky.Mono -> R.string.sky_mono
        }

private val LastAppOutline.label: Int
    get() =
        when (this) {
            LastAppOutline.Off -> R.string.last_app_outline_off
            LastAppOutline.Red -> R.string.last_app_outline_red
            LastAppOutline.Yellow -> R.string.last_app_outline_yellow
            LastAppOutline.Cyan -> R.string.last_app_outline_cyan
            LastAppOutline.White -> R.string.last_app_outline_white
        }

private val LastAppOutlineShape.label: Int
    get() =
        when (this) {
            LastAppOutlineShape.Rounded -> R.string.last_app_outline_rounded
            LastAppOutlineShape.Square -> R.string.last_app_outline_square
        }

private val LastAppPlacement.label: Int
    get() =
        when (this) {
            LastAppPlacement.Off -> R.string.last_app_off
            LastAppPlacement.Top -> R.string.last_app_top
            LastAppPlacement.Bottom -> R.string.last_app_bottom
        }

internal val RailSize.label: Int
    get() =
        when (this) {
            RailSize.Small -> R.string.size_small
            RailSize.Medium -> R.string.size_medium
            RailSize.Large -> R.string.size_large
            RailSize.ExtraLarge -> R.string.size_extra_large
        }

internal val IconSize.label: Int
    get() =
        when (this) {
            IconSize.Small -> R.string.size_small
            IconSize.Medium -> R.string.size_medium
            IconSize.Large -> R.string.size_large
        }

internal val SizeStep.label: Int
    get() =
        when (this) {
            SizeStep.ExtraSmall -> R.string.size_extra_small
            SizeStep.Small -> R.string.size_small
            SizeStep.Medium -> R.string.size_medium
            SizeStep.Large -> R.string.size_large
        }

private val GestureAction.label: Int
    get() =
        when (this) {
            GestureAction.Nothing -> R.string.gesture_nothing
            GestureAction.Search -> R.string.gesture_search
            GestureAction.AllApps -> R.string.gesture_all_apps
            GestureAction.Notifications -> R.string.gesture_notifications
            GestureAction.Settings -> R.string.gesture_settings
            GestureAction.Lock -> R.string.gesture_lock
            GestureAction.App -> R.string.gesture_app
        }

internal val Gesture.title: Int
    get() =
        when (this) {
            Gesture.SwipeUp -> R.string.gesture_swipe_up
            Gesture.SwipeDown -> R.string.gesture_swipe_down
            Gesture.SwipeLeft -> R.string.gesture_swipe_left
            Gesture.SwipeRight -> R.string.gesture_swipe_right
            Gesture.DoubleTap -> R.string.gesture_double_tap
            Gesture.LongPress -> R.string.gesture_long_press
        }

private val WallpaperSync.label: Int
    get() =
        when (this) {
            WallpaperSync.Off -> R.string.wallpaper_sync_off
            WallpaperSync.Home -> R.string.wallpaper_home
            WallpaperSync.Lock -> R.string.wallpaper_lock
            WallpaperSync.Both -> R.string.wallpaper_both
        }

internal val IconPreset.label: Int
    get() =
        when (this) {
            IconPreset.EightBit -> R.string.icon_preset_eight_bit
            IconPreset.SixteenBit -> R.string.icon_preset_sixteen_bit
            IconPreset.Pocket -> R.string.icon_preset_pocket
            IconPreset.Neon -> R.string.icon_preset_neon
            IconPreset.Mono -> R.string.icon_preset_mono
            IconPreset.NeonLines -> R.string.icon_preset_neon_lines
            IconPreset.NeonSingle -> R.string.icon_preset_neon_single
        }

private val WallpaperTarget.label: Int
    get() =
        when (this) {
            WallpaperTarget.Home -> R.string.wallpaper_home
            WallpaperTarget.Lock -> R.string.wallpaper_lock
            WallpaperTarget.Both -> R.string.wallpaper_both
        }

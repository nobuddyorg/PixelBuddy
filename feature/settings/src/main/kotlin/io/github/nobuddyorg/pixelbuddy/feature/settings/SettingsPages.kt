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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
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
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppListEntry
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.Profile
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarInfo
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReport
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeShop
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeStatus
import io.github.nobuddyorg.pixelbuddy.core.data.icons.RenderTimings
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.NotificationAccess
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppFont
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundPicture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundSource
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CalendarSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockPosition
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockStyle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Corners
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconSize
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppOutline
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppOutlineShape
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LaunchPauseSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PauseLength
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailCurve
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailSize
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RetroLevel
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RetroPalette
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SizeStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SkySteps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SymbolStyle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WidgetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.allowedWith
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetProvider
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundVeil
import io.github.nobuddyorg.pixelbuddy.core.designsystem.ClockFace
import io.github.nobuddyorg.pixelbuddy.core.designsystem.DitheredSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.HomeBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelClock
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.clipRound
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import io.github.nobuddyorg.pixelbuddy.core.designsystem.Backdrop as BackdropView

internal typealias Update = ((Settings) -> Settings) -> Unit

internal fun Update.appearance(change: (Appearance) -> Appearance) =
    this {
        it.copy(appearance = change(it.appearance))
    }

internal fun Update.gestures(change: (Gestures) -> Gestures) = this { it.copy(gestures = change(it.gestures)) }

/** The next value of an enum, wrapping around: for rows that cycle through their options. */
internal inline fun <reified T : Enum<T>> T.next(): T = enumValues<T>().let { it[(ordinal + 1) % it.size] }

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
        RetroLevelRow(state.settings) { level -> onAction(SettingsAction.Update(level::applyTo)) }
        SettingsSection.entries.forEach { section ->
            val rows = offered.filter { it.section == section }
            if (rows.isEmpty()) return@forEach
            SectionHeader(stringResource(section.title))
            rows.forEach { entry ->
                ListRow(
                    onClickLabel = openLabel(),
                    title = stringResource(entry.page.title),
                    subtitle = entry.summary(state),
                    onClick = { onAction(SettingsAction.Navigate(entry.page)) },
                )
            }
        }
    }
}

/** "How retro?": one tap for the whole look, or none chosen while the settings are an own mix. */
@Composable
private fun RetroLevelRow(
    settings: Settings,
    onChoose: (RetroLevel) -> Unit,
) {
    val level = RetroLevel.of(settings)
    // None selected for an own mix.
    ChoiceRow<RetroLevel?>(
        label = stringResource(R.string.retro_level),
        options = RetroLevel.entries,
        selected = level,
        text = { stringResource(checkNotNull(it).label) },
        onSelect = { it?.let(onChoose) },
        modifier = Modifier.padding(top = 16.dp),
    )
    val own = if (level == null) " " + stringResource(R.string.retro_level_own) else ""
    BasicText(stringResource(R.string.retro_level_summary) + own, style = MutedStyle)
}

internal val RetroLevel.label: Int
    get() =
        when (this) {
            RetroLevel.Retro -> R.string.retro_level_retro
            RetroLevel.Mixed -> R.string.retro_level_mixed
            RetroLevel.Clean -> R.string.retro_level_clean
        }

internal val RetroLevel.summary: Int
    get() =
        when (this) {
            RetroLevel.Retro -> R.string.retro_level_retro_summary
            RetroLevel.Mixed -> R.string.retro_level_mixed_summary
            RetroLevel.Clean -> R.string.retro_level_clean_summary
        }

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val appearanceEntry: SettingsEntry =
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
    )
}

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val clockEntry: SettingsEntry =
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
                R.string.rail_curve,
                R.string.rail_distance,
                R.string.rail_only_while_touched,
                R.string.rail_only_letters_with_apps,
            ),
    ) { state -> clockFormatLabel(state.settings.appearance.clockFormat, state.systemIs24Hour) }

@Composable
internal fun ClockPage(
    appearance: Appearance,
    systemIs24Hour: Boolean,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    val is24Hour = appearance.clockFormat.is24Hour(systemIs24Hour)
    val look = appearance.look
    val advanced = appearance.advanced
    SectionHeader(stringResource(R.string.preview))
    PixelClock(
        text = if (is24Hour) "21:09" else "9:09",
        height = look.clockHeightDp.dp,
        color = Color(look.clockArgb),
        shadow = if (appearance.clockShadow) PixelBuddyColors.Shadow else null,
        time = ClockPreviewTime,
        face = appearance.clockStyle.face,
    )
    Spacer(Modifier.height(16.dp))
    ChoiceRow(
        label = stringResource(R.string.clock_style),
        options = ClockStyle.entries,
        selected = appearance.clockStyle,
        text = { stringResource(it.label) },
        onSelect = { style -> update.appearance { it.copy(clockStyle = style) } },
    )
    ChoiceRow(
        label = stringResource(R.string.font),
        options = AppFont.entries,
        selected = appearance.font,
        text = { stringResource(if (it == AppFont.Pixel) R.string.font_pixel else R.string.font_phone) },
        onSelect = { font -> update.appearance { it.copy(font = font) } },
    )
    BasicText(stringResource(R.string.font_summary), style = MutedStyle)
    ChoiceRow(
        label = stringResource(R.string.symbols),
        options = SymbolStyle.entries,
        selected = appearance.symbols,
        text = { stringResource(if (it == SymbolStyle.Pixel) R.string.symbols_pixel else R.string.symbols_smooth) },
        onSelect = { symbols -> update.appearance { it.copy(symbols = symbols) } },
    )
    ChoiceRow(
        label = stringResource(R.string.corners),
        options = Corners.entries,
        selected = appearance.corners,
        text = { stringResource(if (it == Corners.Square) R.string.corners_square else R.string.corners_round) },
        onSelect = { corners -> update.appearance { it.copy(corners = corners) } },
    )
    BasicText(stringResource(R.string.corners_summary), style = MutedStyle)
    ListRow(
        onClickLabel = changeLabel(),
        title = stringResource(R.string.clock_format),
        subtitle = clockFormatLabel(appearance.clockFormat, systemIs24Hour),
        onClick = { update.appearance { it.copy(clockFormat = it.clockFormat.next()) } },
    )
    ToggleRow(
        title = stringResource(R.string.clock_shadow),
        checked = appearance.clockShadow,
        onChange = { on -> update.appearance { it.copy(clockShadow = on) } },
    )
    ToggleRow(
        title = stringResource(R.string.clock_next_alarm),
        subtitle = stringResource(R.string.clock_next_alarm_summary),
        checked = appearance.nextAlarm,
        onChange = { on -> update.appearance { it.copy(nextAlarm = on) } },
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
        onClickLabel = changeLabel(),
        title = stringResource(R.string.clock_size),
        subtitle = exactOr(advanced.clockHeightDp?.let { "${look.clockHeightDp} dp" }, appearance.clockSize.label),
        onClick =
            stepOr(advanced.clockHeightDp, openAdvanced) {
                update.appearance { it.copy(clockSize = it.clockSize.next()) }
            },
    )
    ListRow(
        onClickLabel = changeLabel(),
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
        onClickLabel = changeLabel(),
        title = stringResource(R.string.icon_size),
        subtitle = exactOr(advanced.iconDp?.let { "${look.iconDp} dp" }, appearance.iconSize.label),
        onClick =
            stepOr(advanced.iconDp, openAdvanced) {
                update.appearance { it.copy(iconSize = it.iconSize.next()) }
            },
    )
    ListRow(
        onClickLabel = changeLabel(),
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
    )
    ListRow(
        onClickLabel = changeLabel(),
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
        onClickLabel = changeLabel(),
        title = stringResource(R.string.rail_size),
        subtitle = exactOr(advanced.railSp?.let { "${look.railSp.roundToInt()} sp" }, appearance.railSize.label),
        onClick =
            stepOr(advanced.railSp, openAdvanced) {
                update.appearance { it.copy(railSize = it.railSize.next()) }
            },
    )
    ChoiceRow(
        label = stringResource(R.string.rail_curve),
        options = RailCurve.entries,
        selected = appearance.railCurve,
        text = { stringResource(it.label) },
        onSelect = { curve -> update.appearance { it.copy(railCurve = curve) } },
    )
    PixelSlider(
        label = stringResource(R.string.rail_distance),
        value = look.railDistanceDp / RAIL_DISTANCE_STEP,
        range = 0..HomeLook.RAIL_DISTANCE.last / RAIL_DISTANCE_STEP,
        valueText = "${look.railDistanceDp} dp",
        onChange = { steps -> update.appearance { it.copy(railDistanceDp = steps * RAIL_DISTANCE_STEP) } },
    )
    BasicText(stringResource(R.string.rail_distance_summary), style = MutedStyle)
    ToggleRow(
        title = stringResource(R.string.rail_only_while_touched),
        subtitle = stringResource(R.string.rail_only_while_touched_summary),
        checked = appearance.railOnlyWhileTouched,
        onChange = { on -> update.appearance { it.copy(railOnlyWhileTouched = on) } },
    )
    ToggleRow(
        title = stringResource(R.string.rail_only_letters_with_apps),
        subtitle = stringResource(R.string.rail_only_letters_with_apps_summary),
        checked = appearance.railOnlyLettersWithApps,
        onChange = { on -> update.appearance { it.copy(railOnlyLettersWithApps = on) } },
    )
}

/** The steps of the rail's distance from the finger, in dp: small ones, but seen. */
private const val RAIL_DISTANCE_STEP = 4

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

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val iconsEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.Icons,
        section = SettingsSection.Look,
        keywords = R.string.keywords_icons,
        settings = listOf(R.string.icons_style_all, R.string.icons_single_apps),
    ) { state ->
        val style = iconStyleName(state.settings.iconStyle)
        val own = state.settings.iconOverrides.size
        if (own == 0) style else pluralStringResource(R.plurals.icons_summary_own, own, style, own)
    }

/**
 * All app icons (#105): the style of all of them, which opens the editor, and every app, those with their own icon
 * first (#14); a tap opens the editor for that app.
 */
@Composable
internal fun IconsPage(
    apps: List<LauncherApp>,
    index: AppIndex,
    settings: Settings,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        ListRow(
            onClickLabel = openLabel(),
            title = stringResource(R.string.icons_style_all),
            subtitle = iconStyleName(settings.iconStyle),
            onClick = { onAction(SettingsAction.Navigate(SettingsPage.IconStyle)) },
        )
        SectionHeader(stringResource(R.string.icons_single_apps))
        BasicText(stringResource(R.string.icons_single_apps_text), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        val locale = LocalConfiguration.current.locales[0]
        val (own, others) =
            remember(apps, locale, settings) {
                val sorter = AppSorter(locale)
                apps
                    .map { AppListEntry(it, sorter.sectionOf(it.label)) }
                    .partition { settings.iconOverrideFor(it.app.key) != null }
            }
        IndexedApps(own, others, index) { app ->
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

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val appsEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.Apps,
        section = SettingsSection.Home,
        keywords = R.string.keywords_apps,
        settings = listOf(R.string.favorites_title, R.string.settings_hidden_apps, R.string.settings_renamed_apps),
    ) { state -> stringResource(R.string.settings_apps_summary, state.favorites.size, state.hiddenApps.size) }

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
            MoveButtons(label, index, favorites.size) { offset ->
                update { it.withFavoriteMoved(app.key, offset, shownKeys) }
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
    when (profile) {
        Profile.Main -> label
        Profile.Work -> stringResource(R.string.settings_work_app, label)
        Profile.Clone -> stringResource(R.string.settings_clone_app, label)
        Profile.Other -> stringResource(R.string.settings_other_profile_app, label)
    }

/** ▲ and ▼ for the row [index] of [count], called [label]: each moves it by one place, and is left out at its end. */
@Composable
internal fun MoveButtons(
    label: String,
    index: Int,
    count: Int,
    onMove: (offset: Int) -> Unit,
) {
    if (index > 0) {
        IconButton("▲", stringResource(R.string.favorite_up, label)) { onMove(-1) }
    } else {
        Spacer(Modifier.size(48.dp))
    }
    if (index < count - 1) {
        IconButton("▼", stringResource(R.string.favorite_down, label)) { onMove(1) }
    } else {
        Spacer(Modifier.size(48.dp))
    }
}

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

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val gesturesEntry: SettingsEntry =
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
                R.string.button_enabled,
                R.string.gesture_button_tap,
                R.string.gesture_button_swipe_up,
                R.string.gesture_button_long_press,
                R.string.button_icon,
                R.string.button_side,
                R.string.button_from_letters,
                R.string.button_from_edge,
                R.string.button_from_bottom,
            ),
        subPages = listOf(SettingsPage.FloatingButton),
    ) { stringResource(R.string.settings_gestures_summary) }

/**
 * What the gestures do. A tap on one opens the page with everything it can do ([GestureChoiceContent]); its row names
 * the app, one of [apps] (#96), or the group, one of [groups] (#382), it opens. While a gesture needs the lock service
 * and [lockServiceOn] isn't null (this build has one), the page explains it and, while it is off, offers turning it on.
 * Below them, the floating button (#382), and the click as a swipe up gets far enough to open the search, the one
 * gesture that pulls something in. While the swipe up does something else, the row stays, so the settings search finds
 * it, and says why it does nothing.
 */
@Composable
internal fun GesturesPage(
    gestures: Gestures,
    lockServiceOn: Boolean?,
    apps: List<LauncherApp>,
    groups: GroupSettings,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    @Composable
    fun GestureRow(gesture: Gesture) = GestureRow(gesture, gestures, apps, groups, onAction)

    Spacer(Modifier.height(16.dp))
    GestureRow(Gesture.SwipeUp)
    GestureRow(Gesture.SwipeDown)
    GestureRow(Gesture.SwipeLeft)
    GestureRow(Gesture.SwipeRight)
    GestureRow(Gesture.DoubleTap)
    GestureRow(Gesture.TripleTap)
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
    ListRow(
        title = stringResource(SettingsPage.FloatingButton.title),
        subtitle =
            if (gestures.button.enabled) {
                gestures.label(Gesture.ButtonTap, apps, groups)
            } else {
                stringResource(R.string.button_off)
            },
        onClick = { onAction(SettingsAction.Navigate(SettingsPage.FloatingButton)) },
    )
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
    )
    if (gestures.needsLockService && lockServiceOn != null) {
        LockServiceInfo(on = lockServiceOn, onTurnOn = { onAction(SettingsAction.TurnOnLockService) })
    }
}

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val searchEntry: SettingsEntry =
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
    ) { stringResource(R.string.settings_search_summary) }

/**
 * What the search on home finds besides apps (#69), what it shows before anything is typed (the most used apps), and
 * its "▲ Search" button (#90); a page of its own since #105, not among the gestures, where it was hard to find.
 * Contacts ask for their permission first. Turning the most used apps off deletes their counts at once: the app
 * watches the setting itself, so an import that turns them off does too.
 */
@Composable
internal fun SearchPage(
    gestures: Gestures,
    contactsDenied: Boolean,
    contactsAccess: Boolean,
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
    )
    ToggleRow(
        title = stringResource(R.string.search_most_used),
        subtitle = stringResource(R.string.search_most_used_summary),
        checked = gestures.searchMostUsed,
        onChange = { on -> update.gestures { it.copy(searchMostUsed = on) } },
    )
    ToggleRow(
        title = stringResource(R.string.search_hidden),
        subtitle = stringResource(R.string.search_hidden_summary),
        checked = gestures.searchHidden,
        onChange = { on -> update.gestures { it.copy(searchHidden = on) } },
    )
    ToggleRow(
        title = stringResource(R.string.search_shortcuts),
        subtitle = stringResource(R.string.search_shortcuts_summary),
        checked = gestures.searchShortcuts,
        onChange = { on -> update.gestures { it.copy(searchShortcuts = on) } },
    )
    ToggleRow(
        title = stringResource(R.string.search_settings),
        subtitle = stringResource(R.string.search_settings_summary),
        checked = gestures.searchSettings,
        onChange = { on -> update.gestures { it.copy(searchSettings = on) } },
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
    )
    // Like the calendar's (#235): a no is said, and so is an access taken back while the contacts are on.
    if (contactsDenied) {
        BasicText(
            stringResource(R.string.search_contacts_denied),
            style = MutedStyle,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    } else if (gestures.searchContacts && !contactsAccess) {
        BasicText(
            stringResource(R.string.search_contacts_no_access),
            style = MutedStyle,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        TextButton(stringResource(R.string.search_contacts_allow), { onAction(SettingsAction.EnableContactSearch) })
    }
    ToggleRow(
        title = stringResource(R.string.web_search),
        subtitle = stringResource(R.string.web_search_summary),
        checked = gestures.webSearch,
        onChange = { on -> update.gestures { it.copy(webSearch = on) } },
    )
    ToggleRow(
        title = stringResource(R.string.search_maps),
        subtitle = stringResource(R.string.search_maps_summary),
        checked = gestures.searchMaps,
        onChange = { on -> update.gestures { it.copy(searchMaps = on) } },
    )
    ToggleRow(
        title = stringResource(R.string.search_play_store),
        subtitle = stringResource(R.string.search_in_app_summary),
        checked = gestures.searchPlayStore,
        onChange = { on -> update.gestures { it.copy(searchPlayStore = on) } },
    )
    ToggleRow(
        title = stringResource(R.string.search_youtube),
        subtitle = stringResource(R.string.search_in_app_summary),
        checked = gestures.searchYouTube,
        onChange = { on -> update.gestures { it.copy(searchYouTube = on) } },
    )
    ToggleRow(
        title = stringResource(R.string.search_spotify),
        subtitle = stringResource(R.string.search_in_app_summary),
        checked = gestures.searchSpotify,
        onChange = { on -> update.gestures { it.copy(searchSpotify = on) } },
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

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val launchPauseEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.LaunchPause,
        section = SettingsSection.Behaviour,
        keywords = R.string.keywords_launch_pause,
        settings = listOf(R.string.launch_pause_length),
    ) { state -> launchPauseSummary(state.settings.launchPause) }

/**
 * The pause before chosen apps open from home (#98): what it does and where it doesn't apply, how long it is, and
 * every [apps] as a switch, hidden ones too. Those with a pause when the page opens come first; a switch doesn't
 * move its row, so the next tap lands where the finger is. The long-press menu on home switches it too.
 */
@Composable
internal fun LaunchPausePage(
    pause: LaunchPauseSettings,
    apps: List<LauncherApp>,
    index: AppIndex,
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
        ChosenFirstApps(apps, pause.apps, index) { app ->
            ToggleRow(
                title = app.displayLabel(),
                checked = app.key in pause.apps,
                onChange = { on -> update { it.withLaunchPause(app.key, on) } },
            )
        }
    }
}

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val notificationsEntry: SettingsEntry =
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
    }

/**
 * Opt-in features that need the notification access (#24): what they show, what the access means, and while it
 * isn't granted how to grant it, with the steps for [restrictedSettings] (#100). With the media controls on, at the
 * end their size and spacing ([MediaLookSection]), shown with the [appearance]. Turning a feature on without the
 * access explains it in a dialog first (see [SettingsAction.SetNotificationDots]).
 */
@Composable
internal fun NotificationsPage(
    notifications: NotificationSettings,
    access: NotificationAccess?,
    restrictedSettings: Boolean,
    update: Update,
    onAction: (SettingsAction) -> Unit,
    appearance: Appearance = Appearance(),
) {
    Spacer(Modifier.height(16.dp))
    ToggleRow(
        title = stringResource(R.string.notification_dots),
        subtitle = stringResource(R.string.notification_dots_summary),
        checked = notifications.dots,
        onChange = { on -> onAction(SettingsAction.SetNotificationDots(on)) },
    )
    if (notifications.dots) {
        ToggleRow(
            title = stringResource(R.string.notification_dots_ignore_silent),
            subtitle = stringResource(R.string.notification_dots_ignore_silent_summary),
            checked = notifications.ignoreSilent,
            onChange = { on -> update { it.copy(notifications = it.notifications.copy(ignoreSilent = on)) } },
        )
    }
    ToggleRow(
        title = stringResource(R.string.media_controls),
        subtitle = stringResource(R.string.media_controls_summary),
        checked = notifications.media,
        onChange = { on -> onAction(SettingsAction.SetMediaControls(on)) },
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
    // Last: the access matters more than the sizes.
    if (notifications.media) MediaLookSection(notifications.mediaLook, appearance, update)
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

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val calendarEntry: SettingsEntry =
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
        )
    }
}

/** What the lock service is and does (#16), and while it is off how to turn it on. */
@Composable
internal fun LockServiceInfo(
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

/** A gesture's row: what it does; a tap opens the page to choose something else. */
@Composable
internal fun GestureRow(
    gesture: Gesture,
    gestures: Gestures,
    apps: List<LauncherApp>,
    groups: GroupSettings,
    onAction: (SettingsAction) -> Unit,
) = ListRow(
    onClickLabel = changeLabel(),
    title = stringResource(gesture.title),
    subtitle = gestures.label(gesture, apps, groups),
    onClick = { onAction(SettingsAction.ChooseGesture(gesture)) },
)

/**
 * Everything [gesture] can do (#382): the actions in sections, those of the lock service only if this build has one ([canLock]),
 * then, if there are any, all groups or one of them as a pop-up, then the [apps] (#96). Each is one tap away; Back
 * leaves the gesture as it was.
 */
@Composable
internal fun GestureChoiceContent(
    gesture: Gesture,
    gestures: Gestures,
    canLock: Boolean,
    groups: GroupSettings,
    apps: List<LauncherApp>,
    appearance: Appearance,
    onPick: (GestureAction, AppKey?, String?) -> Unit,
    onBack: () -> Unit,
) {
    val current = gestures.action(gesture)
    val actions =
        GestureAction.entries.filter {
            it != GestureAction.Group && it != GestureAction.App && (canLock || !it.needsLockService)
        }
    AppPickerContent(
        title = stringResource(gesture.title),
        apps = apps,
        appearance = appearance,
        onPick = { app -> onPick(GestureAction.App, app.key, null) },
        onBack = onBack,
        chosen = { app -> app.key == gestures.app(gesture) },
    ) {
        actions.groupBy { it.section }.forEach { (section, inSection) ->
            if (section != null) item { SectionHeader(stringResource(section)) }
            items(inSection) { action ->
                OptionRow(
                    title = stringResource(action.label),
                    selected = action == current,
                    onClick = { onPick(action, null, null) },
                )
            }
        }
        if (groups.groups.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.gesture_group)) }
            val group = gestures.group(gesture)
            items(listOf(null) + groups.groups) { offered ->
                OptionRow(
                    title = offered?.name ?: stringResource(R.string.gesture_group_all),
                    selected = current == GestureAction.Group && group == offered?.id,
                    onClick = { onPick(GestureAction.Group, null, offered?.id) },
                )
            }
        }
        item { SectionHeader(stringResource(R.string.gesture_app)) }
    }
}

/** What [gesture] does, with the name of the app, one of [apps], or the group, one of [groups], it opens. */
@Composable
internal fun Gestures.label(
    gesture: Gesture,
    apps: List<LauncherApp>,
    groups: GroupSettings,
): String =
    when (val action = action(gesture)) {
        GestureAction.App -> {
            val app = app(gesture)?.let { key -> apps.firstOrNull { it.key == key } }
            if (app != null) {
                stringResource(R.string.gesture_app_named, app.displayLabel())
            } else {
                stringResource(R.string.gesture_app_missing)
            }
        }

        GestureAction.Group -> {
            val id = group(gesture)
            val group = groups.groups.firstOrNull { it.id == id }
            when {
                group != null -> stringResource(R.string.gesture_app_named, group.name)
                id == null -> stringResource(R.string.gesture_group_all)
                else -> stringResource(R.string.gesture_group_missing)
            }
        }

        else -> {
            stringResource(action.label)
        }
    }

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val wallpaperEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.Wallpaper,
        section = SettingsSection.Look,
        keywords = R.string.keywords_wallpaper,
        settings =
            listOf(
                R.string.background_title,
                R.string.background_retro,
                R.string.background_strength,
                R.string.sky_title,
                R.string.backdrop_title,
                R.string.backdrop_of_the_day,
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
    }

/**
 * Sky, dithering and the wallpaper. The sky is one of the fixed [Sky] gradients or follows the sun (#28), from the
 * weather's place if [hasWeatherPlace], else from the time zone. The previews show [today]'s world with the world of
 * the day (#329), the phone's date without one, and home's background at its strength (#346).
 */
@Composable
internal fun WallpaperPage(
    appearance: Appearance,
    status: WallpaperStatus,
    update: Update,
    onAction: (SettingsAction) -> Unit,
    hasWeatherPlace: Boolean = false,
    background: BackgroundUi = BackgroundUi(),
    today: LocalDate? = null,
) {
    val shown = appearance.backdropOn(today ?: LocalDate.now())
    val strength = appearance.backgroundShare
    if (background.available) {
        BackgroundSection(appearance.background, strength, background.problem, update, onAction)
    } else {
        SectionHeader(stringResource(R.string.background_title))
    }
    BackgroundStrengthRow(appearance, shown, update)
    SectionHeader(stringResource(R.string.sky_title))
    when (appearance.background.source) {
        BackgroundSource.Sky -> {}

        BackgroundSource.Picture -> {
            BasicText(stringResource(R.string.background_sky_wallpaper), style = MutedStyle)
        }

        BackgroundSource.PhoneWallpaper -> {
            BasicText(stringResource(R.string.background_sky_phone_wallpaper), style = MutedStyle)
        }
    }
    ToggleRow(
        title = stringResource(R.string.sky_follows_sun),
        subtitle =
            stringResource(
                if (hasWeatherPlace) R.string.sky_follows_sun_place else R.string.sky_follows_sun_zone,
            ),
        checked = appearance.skyFollowsSun,
        onChange = { on -> update.appearance { it.copy(skyFollowsSun = on) } },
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
    )
    BackdropSection(appearance, shown, background, update, onAction)

    SectionHeader(stringResource(R.string.wallpaper_set))
    Row {
        // The wallpaper exactly as it will look: sky, its world, dithering and scanlines from the theme, at the
        // background's strength (#346).
        SkyPreview(
            shown,
            strength = strength,
            modifier =
                Modifier
                    .size(width = 96.dp, height = 200.dp)
                    .clipRound(PixelShapes.large)
                    .border(2.dp, PixelBuddyColors.TextMuted, PixelShapes.large),
        )
        Column(Modifier.padding(start = 16.dp).widthIn(max = 240.dp)) {
            BasicText(stringResource(R.string.wallpaper_explain), style = MutedStyle)
            WallpaperTarget.entries.forEach { target ->
                TextButton(stringResource(target.label), { onAction(SettingsAction.SetWallpaper(target)) })
            }
            // Right under the buttons, where it was tapped: below the sync row it can be off screen.
            val message =
                when (status) {
                    WallpaperStatus.Idle -> null
                    WallpaperStatus.Working -> R.string.wallpaper_working
                    WallpaperStatus.Done -> R.string.wallpaper_done
                    WallpaperStatus.Failed -> R.string.wallpaper_failed
                    WallpaperStatus.NotAllowed -> R.string.wallpaper_not_allowed
                }
            if (message != null) {
                // Scrolled into view once it shows: on a long page it can be below the button just tapped.
                val seen = remember { BringIntoViewRequester() }
                LaunchedEffect(message) { seen.bringIntoView() }
                BasicText(
                    stringResource(message),
                    style = BodyStyle,
                    modifier =
                        Modifier
                            .padding(top = 8.dp)
                            .bringIntoViewRequester(seen)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
    // While home shows the phone's wallpaper, the sky can't be kept on the home screen (#266): it would replace it.
    val phoneWallpaper = appearance.background.phoneWallpaper
    ChoiceRow(
        label = stringResource(R.string.wallpaper_sync),
        options = WallpaperSync.entries.filter { it.allowedWith(appearance.background) == it },
        selected = appearance.allowedWallpaperSync,
        text = { stringResource(it.label) },
        onSelect = { sync -> update.appearance { it.copy(wallpaperSync = sync).withAllowedSync() } },
    )
    BasicText(stringResource(R.string.wallpaper_sync_summary), style = MutedStyle)
    if (phoneWallpaper) BasicText(stringResource(R.string.wallpaper_sync_phone_wallpaper), style = MutedStyle)
}

/**
 * The retro worlds over the sky (#303): none, or one of them, as cards with a still picture of each world's landmark
 * over the sky as it is now (#337); a tap shows the world full size, where it is chosen. They move as the moving sky
 * does, which the text says; with a picture or the phone's wallpaper on home, they only show with the sky on the
 * wallpaper. Or the world of the day (#329): today's world, [shown], with its name, and the worlds that take part, each
 * a card with a checkbox.
 */
@Composable
private fun BackdropSection(
    appearance: Appearance,
    shown: Backdrop,
    background: BackgroundUi,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    SectionHeader(stringResource(R.string.backdrop_title))
    BasicText(stringResource(R.string.backdrop_explain), style = MutedStyle)
    if (appearance.background.source != BackgroundSource.Sky) {
        BasicText(stringResource(R.string.backdrop_with_picture), style = MutedStyle)
    }
    ToggleRow(
        title = stringResource(R.string.backdrop_of_the_day),
        subtitle = stringResource(R.string.backdrop_of_the_day_summary),
        checked = appearance.backdropOfTheDay,
        onChange = { on -> update.appearance { it.copy(backdropOfTheDay = on) } },
    )
    if (appearance.backdropOfTheDay) {
        // Today's world with its name, then the worlds taking part.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            Box(
                Modifier
                    .width(TodayCardWidth)
                    .clipRound(PixelShapes.large)
                    .border(2.dp, MutedTextColor, PixelShapes.large)
                    .clearAndSetSemantics {},
            ) { WorldCardPicture(shown, appearance) }
            BasicText(
                stringResource(R.string.backdrop_today, stringResource(shown.label)),
                style = BodyStyle,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
        WorldOfTheDayCards(appearance, update)
        if (appearance.backdropsOfTheDay.size == 1) {
            BasicText(stringResource(R.string.backdrop_of_the_day_last), style = MutedStyle)
        }
    } else {
        WorldPicker(appearance, background, update, onAction)
    }
}

private val TodayCardWidth = 120.dp

/**
 * The sky as the theme has it with [backdrop]'s world still over it, for the previews; at the background's [strength]
 * where it shows home or the wallpaper (#346), full for the choices.
 */
@Composable
internal fun SkyPreview(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    strength: Float = 1f,
) {
    Box(modifier) {
        DitheredSky(Modifier.matchParentSize())
        backdrop.world?.let { world -> BackdropView(BackdropScene(world), Modifier.matchParentSize()) }
        BackgroundVeil(Modifier.matchParentSize(), strength)
    }
}

internal val Backdrop.label: Int
    get() =
        when (this) {
            Backdrop.None -> R.string.backdrop_none
            Backdrop.PirateIsland -> R.string.backdrop_pirate_island
            Backdrop.TentacleCartoon -> R.string.backdrop_tentacle_cartoon
            Backdrop.NoirCity -> R.string.backdrop_noir_city
            Backdrop.HauntedMansion -> R.string.backdrop_haunted_mansion
            Backdrop.Forest -> R.string.backdrop_forest
            Backdrop.Mine -> R.string.backdrop_mine
            Backdrop.LavaCastle -> R.string.backdrop_lava_castle
            Backdrop.SunkenCity -> R.string.backdrop_sunken_city
            Backdrop.Desert -> R.string.backdrop_desert
            Backdrop.SynthwaveHighway -> R.string.backdrop_synthwave_highway
            Backdrop.Space -> R.string.backdrop_space
            Backdrop.ArabianNights -> R.string.backdrop_arabian_nights
            Backdrop.MushroomLand -> R.string.backdrop_mushroom_land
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

/** The background section's state: whether a picture can be chosen here, and why the last one couldn't be used. */
data class BackgroundUi(
    val available: Boolean = false,
    val problem: Int? = null,
)

/**
 * A picture of your own instead of the sky on home: chosen with the photo picker, darkened so the text stays readable,
 * and made retro if wanted, with its pixels and colours. A preview shows it as home does; the sky stays the
 * wallpaper's. Or the phone's own wallpaper (#266), darkened at least a little; it has no preview here, as only home's
 * window shows it.
 */
@Composable
private fun BackgroundSection(
    picture: BackgroundPicture,
    strength: Float,
    problem: Int?,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    val change: ((BackgroundPicture) -> BackgroundPicture) -> Unit = { edit ->
        update.appearance { it.copy(background = edit(it.background)) }
    }
    SectionHeader(stringResource(R.string.background_title))
    ChoiceRow(
        label = stringResource(R.string.background_home),
        options = BackgroundSource.entries,
        selected = picture.source,
        text = { stringResource(it.label) },
        onSelect = { source ->
            when {
                source == picture.source -> {}

                // The picture comes first: only a picked one makes it the background.
                source == BackgroundSource.Picture && picture.image == null -> {
                    onAction(SettingsAction.PickBackground)
                }

                else -> {
                    update.appearance { it.withBackgroundSource(source) }
                }
            }
        },
    )
    problem?.let {
        BasicText(
            stringResource(it),
            style = MutedStyle,
            modifier =
                Modifier.semantics {
                    liveRegion =
                        LiveRegionMode.Polite
                },
        )
    }
    if (picture.source == BackgroundSource.PhoneWallpaper) {
        BasicText(stringResource(R.string.background_phone_wallpaper_explain), style = MutedStyle)
        DimSlider(picture, BackgroundPicture.WALLPAPER_DIM, change)
        return
    }
    if (picture.image == null) {
        BasicText(stringResource(R.string.background_explain), style = MutedStyle)
        return
    }
    Row(Modifier.padding(vertical = 8.dp)) {
        Box(
            Modifier
                .size(width = 96.dp, height = 200.dp)
                .clipRound(PixelShapes.large)
                .border(2.dp, PixelBuddyColors.TextMuted, PixelShapes.large)
                .clearAndSetSemantics {},
        ) {
            HomeBackground(Modifier.matchParentSize())
            // At the background's strength, as home shows it (#346).
            BackgroundVeil(Modifier.matchParentSize(), strength)
        }
        Column(Modifier.padding(start = 16.dp).widthIn(max = 240.dp)) {
            BasicText(stringResource(R.string.background_explain), style = MutedStyle)
            TextButton(stringResource(R.string.background_choose_other), { onAction(SettingsAction.PickBackground) })
        }
    }
    DimSlider(picture, BackgroundPicture.DIM, change)
    ToggleRow(
        title = stringResource(R.string.background_retro),
        subtitle = stringResource(R.string.background_retro_summary),
        checked = picture.retro,
        onChange = { on -> change { it.copy(retro = on) } },
    )
    if (!picture.retro) return
    ChoiceRow(
        label = stringResource(R.string.background_pixels),
        options = BackgroundPicture.WIDTHS,
        selected = picture.width,
        text = { "$it" },
        onSelect = { width -> change { it.copy(retroWidth = width) } },
    )
    ChoiceRow(
        label = stringResource(R.string.background_colours),
        options = RetroPalette.entries,
        selected = picture.retroPalette,
        text = { stringResource(it.label) },
        onSelect = { palette -> change { it.copy(retroPalette = palette) } },
    )
    ToggleRow(
        title = stringResource(R.string.dithering),
        subtitle = stringResource(R.string.background_dithering_summary),
        checked = picture.retroDithering,
        onChange = { on -> change { it.copy(retroDithering = on) } },
    )
}

/** How much darker home's background is drawn, in [range]. */
@Composable
private fun DimSlider(
    picture: BackgroundPicture,
    range: IntRange,
    change: ((BackgroundPicture) -> BackgroundPicture) -> Unit,
) {
    val dim = picture.dim
    PixelSlider(
        label = stringResource(R.string.background_dim),
        value = dim / DIM_STEP,
        range = range.first / DIM_STEP..range.last / DIM_STEP,
        valueText = "$dim %",
        onChange = { step -> change { it.copy(dimPercent = step * DIM_STEP) } },
    )
}

private val BackgroundSource.label: Int
    get() =
        when (this) {
            BackgroundSource.Sky -> R.string.background_sky
            BackgroundSource.Picture -> R.string.background_picture
            BackgroundSource.PhoneWallpaper -> R.string.background_phone_wallpaper
        }

/** The time the clock previews show: the analog face needs one. */
internal val ClockPreviewTime: LocalTime = LocalTime.of(21, 9)

/** How [ClockStyle] draws in the design system. */
internal val ClockStyle.face: ClockFace
    get() =
        when (this) {
            ClockStyle.Pixel -> ClockFace.Pixel
            ClockStyle.Slim -> ClockFace.Slim
            ClockStyle.Analog -> ClockFace.Analog
        }

private val ClockStyle.label: Int
    get() =
        when (this) {
            ClockStyle.Pixel -> R.string.clock_style_pixel
            ClockStyle.Slim -> R.string.clock_style_slim
            ClockStyle.Analog -> R.string.clock_style_analog
        }

/** The dim slider's step in percent. */
private const val DIM_STEP = 10

private val RetroPalette.label: Int
    get() =
        when (this) {
            RetroPalette.Own -> R.string.background_palette_own
            RetroPalette.Retro16 -> R.string.palette_retro16
            RetroPalette.Pocket -> R.string.palette_pocket
            RetroPalette.Neon -> R.string.palette_neon
            RetroPalette.Mono -> R.string.palette_mono
        }

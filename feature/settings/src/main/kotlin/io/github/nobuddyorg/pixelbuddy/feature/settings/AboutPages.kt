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

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val aboutEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.About,
        section = SettingsSection.More,
        keywords = R.string.keywords_about,
        settings =
            listOf(
                R.string.source_code,
                R.string.privacy,
                R.string.legal_notice,
                R.string.coffee_title,
                R.string.weather_attribution,
                R.string.settings_run_setup,
            ),
        subPages = listOf(SettingsPage.Licenses, SettingsPage.CrashReports),
    ) { state -> stringResource(R.string.settings_about_summary, state.appVersion) }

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
        ListRow(
            title = stringResource(R.string.legal_notice),
            subtitle = stringResource(R.string.legal_notice_link),
            onClick = { onAction(SettingsAction.OpenLegalNotice) },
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
            onClickLabel = openLabel(),
            title = stringResource(R.string.licenses),
            subtitle = stringResource(R.string.licenses_summary),
            onClick = { onAction(SettingsAction.Navigate(SettingsPage.Licenses)) },
        )
        WeatherAttribution(onClick = { onAction(SettingsAction.Weather(WeatherAction.OpenAttribution)) })
        ListRow(
            onClickLabel = openLabel(),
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
internal fun IconTimings(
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
                CoffeeStatus.Unconfirmed -> R.string.coffee_unconfirmed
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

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
internal val widgetEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.Widget,
        section = SettingsSection.Home,
        keywords = R.string.keywords_widget,
        settings = listOf(R.string.widget_below, R.string.widget_height),
        offered = { it.widget != null },
    ) { state -> state.widget?.label ?: stringResource(R.string.widget_none) }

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
        if (label != null && ui.canSetUpAgain) {
            TextButton(stringResource(R.string.widget_setup_again), { onAction(SettingsAction.SetUpWidgetAgain) })
        }
        TextButton(stringResource(R.string.widget_remove), { onAction(SettingsAction.RemoveWidget) })
        if (label == null) return@Column
        ToggleRow(
            title = stringResource(R.string.widget_below),
            subtitle = stringResource(R.string.widget_below_summary),
            checked = widget.below,
            onChange = { on -> update { it.copy(widget = it.widget.copy(below = on)) } },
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

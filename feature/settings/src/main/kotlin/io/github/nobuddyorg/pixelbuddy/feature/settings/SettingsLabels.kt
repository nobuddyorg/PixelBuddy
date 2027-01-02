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
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailCurve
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

internal val LastAppOutline.label: Int
    get() =
        when (this) {
            LastAppOutline.Off -> R.string.last_app_outline_off
            LastAppOutline.Red -> R.string.last_app_outline_red
            LastAppOutline.Yellow -> R.string.last_app_outline_yellow
            LastAppOutline.Cyan -> R.string.last_app_outline_cyan
            LastAppOutline.White -> R.string.last_app_outline_white
        }

internal val LastAppOutlineShape.label: Int
    get() =
        when (this) {
            LastAppOutlineShape.Rounded -> R.string.last_app_outline_rounded
            LastAppOutlineShape.Square -> R.string.last_app_outline_square
        }

internal val LastAppPlacement.label: Int
    get() =
        when (this) {
            LastAppPlacement.Off -> R.string.last_app_off
            LastAppPlacement.Top -> R.string.last_app_top
            LastAppPlacement.Bottom -> R.string.last_app_bottom
        }

internal val RailCurve.label: Int
    get() =
        when (this) {
            RailCurve.Off -> R.string.rail_curve_off
            RailCurve.Gentle -> R.string.rail_curve_gentle
            RailCurve.Medium -> R.string.rail_curve_medium
            RailCurve.Strong -> R.string.rail_curve_strong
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

internal val GestureAction.label: Int
    get() =
        when (this) {
            GestureAction.Nothing -> R.string.gesture_nothing
            GestureAction.Search -> R.string.gesture_search
            GestureAction.AllApps -> R.string.gesture_all_apps
            GestureAction.Notifications -> R.string.gesture_notifications
            GestureAction.QuickSettings -> R.string.gesture_quick_settings
            GestureAction.Settings -> R.string.gesture_settings
            GestureAction.Lock -> R.string.gesture_lock
            GestureAction.PowerMenu -> R.string.gesture_power_menu
            GestureAction.Screenshot -> R.string.gesture_screenshot
            GestureAction.Cartridges -> R.string.gesture_cartridges
            GestureAction.Recents -> R.string.gesture_recents
            GestureAction.Flashlight -> R.string.gesture_flashlight
            GestureAction.PlayPause -> R.string.gesture_play_pause
            GestureAction.NextTrack -> R.string.gesture_next_track
            GestureAction.Volume -> R.string.gesture_volume
            GestureAction.Internet -> R.string.gesture_internet
            GestureAction.Camera -> R.string.gesture_camera
            GestureAction.Alarms -> R.string.gesture_alarms
            GestureAction.Timers -> R.string.gesture_timers
            GestureAction.Assistant -> R.string.gesture_assistant
            GestureAction.Focus -> R.string.gesture_focus
            GestureAction.NextCartridge -> R.string.gesture_next_cartridge
            GestureAction.Surprise -> R.string.gesture_surprise
            GestureAction.Group -> R.string.gesture_group
            GestureAction.App -> R.string.gesture_app
        }

/** The heading [GestureChoiceContent] lists it under (#382); null for the first ones, and a group or an app, listed below. */
internal val GestureAction.section: Int?
    get() =
        when (this) {
            GestureAction.Nothing, GestureAction.Group, GestureAction.App -> {
                null
            }

            GestureAction.Search,
            GestureAction.AllApps,
            GestureAction.Settings,
            GestureAction.Focus,
            GestureAction.Cartridges,
            GestureAction.NextCartridge,
            GestureAction.Surprise,
            -> {
                R.string.gesture_section_home
            }

            GestureAction.Notifications,
            GestureAction.QuickSettings,
            GestureAction.Lock,
            GestureAction.PowerMenu,
            GestureAction.Screenshot,
            GestureAction.Recents,
            GestureAction.Flashlight,
            GestureAction.PlayPause,
            GestureAction.NextTrack,
            GestureAction.Volume,
            GestureAction.Internet,
            -> {
                R.string.gesture_section_phone
            }

            GestureAction.Camera, GestureAction.Alarms, GestureAction.Timers, GestureAction.Assistant -> {
                R.string.gesture_section_apps
            }
        }

internal val Gesture.title: Int
    get() =
        when (this) {
            Gesture.SwipeUp -> R.string.gesture_swipe_up
            Gesture.SwipeDown -> R.string.gesture_swipe_down
            Gesture.SwipeLeft -> R.string.gesture_swipe_left
            Gesture.SwipeRight -> R.string.gesture_swipe_right
            Gesture.DoubleTap -> R.string.gesture_double_tap
            Gesture.TripleTap -> R.string.gesture_triple_tap
            Gesture.LongPress -> R.string.gesture_long_press
            Gesture.ButtonTap -> R.string.gesture_button_tap
            Gesture.ButtonSwipeUp -> R.string.gesture_button_swipe_up
            Gesture.ButtonLongPress -> R.string.gesture_button_long_press
        }

internal val WallpaperSync.label: Int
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
            IconPreset.Original -> R.string.icon_preset_original
        }

internal val WallpaperTarget.label: Int
    get() =
        when (this) {
            WallpaperTarget.Home -> R.string.wallpaper_home
            WallpaperTarget.Lock -> R.string.wallpaper_lock
            WallpaperTarget.Both -> R.string.wallpaper_both
        }

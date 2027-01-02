package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ButtonIcon
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ButtonSide
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeButton
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PanelBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelPicture

/**
 * The round floating button on home (#382): one switch, then what a tap, a swipe up and a long press on it do, its icon
 * (the one of what a tap does, until another is picked) and where it is: left or right, and how far from there and from
 * the bottom. Left and right are the screen's: right to left they swap, like the letters. While it does something only
 * the lock service can and this build has one ([lockServiceOn] isn't null), the page explains it as the gestures' does.
 */
@Composable
internal fun FloatingButtonPage(
    gestures: Gestures,
    lockServiceOn: Boolean?,
    apps: List<LauncherApp>,
    groups: GroupSettings,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    val button = gestures.button
    val change: ((HomeButton) -> HomeButton) -> Unit = { edit -> update.gestures { it.copy(button = edit(it.button)) } }
    Spacer(Modifier.height(16.dp))
    ToggleRow(
        title = stringResource(R.string.button_enabled),
        subtitle = stringResource(R.string.button_enabled_summary),
        checked = button.enabled,
        onChange = { on -> change { it.copy(enabled = on) } },
    )
    if (!button.enabled) return
    listOf(Gesture.ButtonTap, Gesture.ButtonSwipeUp, Gesture.ButtonLongPress).forEach { gesture ->
        GestureRow(gesture, gestures, apps, groups, onAction)
    }
    BasicText(stringResource(R.string.button_icon), style = BodyStyle)
    BasicText(
        stringResource(if (button.icon == null) R.string.button_icon_auto else R.string.button_icon_own),
        style = MutedStyle,
    )
    val accent = PixelBuddyTheme.style.accent
    SwatchRow(
        options = ButtonIcon.entries,
        selected = button.shownIcon,
        color = { accent },
        label = { stringResource(it.label) },
        // The tap's own icon again: from then on it changes with what a tap does.
        onSelect = { icon ->
            change { now -> now.copy(icon = icon.takeIf { it != ButtonIcon.of(now.tap.action) }) }
        },
        swatch = { icon ->
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(36.dp)
                        .background(PanelBackground, CircleShape)
                        .border(2.dp, PixelBuddyColors.Text, CircleShape),
            ) { PixelPicture(icon.pixels, 16.dp, accent) }
        },
    )
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    ChoiceRow(
        label = stringResource(R.string.button_side),
        options = if (rtl) ButtonSide.entries.reversed() else ButtonSide.entries,
        selected = button.side,
        text = { side ->
            val left = (side == ButtonSide.Start) != rtl
            stringResource(if (left) R.string.button_side_left else R.string.button_side_right)
        },
        onSelect = { side -> change { it.copy(side = side) } },
    )
    DistanceSlider(
        // The letters are at the end: from there the button keeps off them, whatever is set.
        label =
            stringResource(
                if (button.side == ButtonSide.End) R.string.button_from_letters else R.string.button_from_edge,
            ),
        dp = button.sideDp,
        max = HomeButton.MAX_SIDE_DP,
        onChange = { dp -> change { it.copy(sideDp = dp) } },
    )
    DistanceSlider(
        label = stringResource(R.string.button_from_bottom),
        dp = button.bottomDp,
        max = HomeButton.MAX_BOTTOM_DP,
        onChange = { dp -> change { it.copy(bottomDp = dp) } },
    )
    BasicText(stringResource(R.string.button_from_bottom_summary), style = MutedStyle)
    if (gestures.needsLockService && lockServiceOn != null) {
        LockServiceInfo(on = lockServiceOn, onTurnOn = { onAction(SettingsAction.TurnOnLockService) })
    }
}

/** How far the button is from something, in steps of home's pixel grid. */
@Composable
private fun DistanceSlider(
    label: String,
    dp: Int,
    max: Int,
    onChange: (Int) -> Unit,
) = PixelSlider(
    label = label,
    value = dp.coerceIn(0, max) / DISTANCE_STEP,
    range = 0..max / DISTANCE_STEP,
    valueText = "$dp dp",
    onChange = { steps -> onChange(steps * DISTANCE_STEP) },
)

private const val DISTANCE_STEP = 8

/** The name TalkBack reads for one of the button's icons. */
private val ButtonIcon.label: Int
    get() =
        when (this) {
            ButtonIcon.Dot -> R.string.button_icon_dot
            ButtonIcon.Search -> R.string.gesture_search
            ButtonIcon.Lines -> R.string.gesture_all_apps
            ButtonIcon.Bell -> R.string.gesture_notifications
            ButtonIcon.Sliders -> R.string.gesture_quick_settings
            ButtonIcon.Gear -> R.string.gesture_settings
            ButtonIcon.Lock -> R.string.gesture_lock
            ButtonIcon.Power -> R.string.gesture_power_menu
            ButtonIcon.Camera -> R.string.gesture_camera
            ButtonIcon.Frame -> R.string.gesture_screenshot
            ButtonIcon.Stack -> R.string.gesture_recents
            ButtonIcon.Torch -> R.string.gesture_flashlight
            ButtonIcon.Play -> R.string.gesture_play_pause
            ButtonIcon.Skip -> R.string.gesture_next_track
            ButtonIcon.Speaker -> R.string.gesture_volume
            ButtonIcon.Waves -> R.string.gesture_internet
            ButtonIcon.Clock -> R.string.gesture_alarms
            ButtonIcon.Hourglass -> R.string.gesture_timers
            ButtonIcon.Microphone -> R.string.gesture_assistant
            ButtonIcon.Moon -> R.string.gesture_focus
            ButtonIcon.Swap -> R.string.gesture_next_cartridge
            ButtonIcon.Cartridge -> R.string.gesture_cartridges
            ButtonIcon.Sparkle -> R.string.gesture_surprise
            ButtonIcon.Tiles -> R.string.gesture_group
            ButtonIcon.Window -> R.string.gesture_app
            ButtonIcon.Heart -> R.string.button_icon_heart
            ButtonIcon.Paw -> R.string.button_icon_paw
        }

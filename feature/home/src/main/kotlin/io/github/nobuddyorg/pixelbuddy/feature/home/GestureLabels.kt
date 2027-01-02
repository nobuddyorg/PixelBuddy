package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures

/** What [gesture] does, as TalkBack says it on the floating button (#382); null if it does nothing. */
@Composable
internal fun Gestures.actionLabel(
    gesture: Gesture,
    home: HomeApps,
): String? =
    when (action(gesture)) {
        GestureAction.Nothing -> {
            null
        }

        GestureAction.Search -> {
            stringResource(R.string.home_search)
        }

        GestureAction.AllApps -> {
            stringResource(R.string.home_action_all_apps)
        }

        GestureAction.Notifications -> {
            stringResource(R.string.home_action_notifications)
        }

        GestureAction.QuickSettings -> {
            stringResource(R.string.home_action_quick_settings)
        }

        GestureAction.Settings -> {
            stringResource(R.string.home_open_settings)
        }

        GestureAction.Lock -> {
            stringResource(R.string.home_lock_screen)
        }

        GestureAction.PowerMenu -> {
            stringResource(R.string.home_action_power_menu)
        }

        GestureAction.Screenshot -> {
            stringResource(R.string.home_action_screenshot)
        }

        GestureAction.Cartridges -> {
            stringResource(R.string.home_cartridge_switch)
        }

        GestureAction.Recents -> {
            stringResource(R.string.home_action_recents)
        }

        GestureAction.Flashlight -> {
            stringResource(R.string.home_action_flashlight)
        }

        GestureAction.PlayPause -> {
            stringResource(R.string.home_action_play_pause)
        }

        GestureAction.NextTrack -> {
            stringResource(R.string.home_action_next_track)
        }

        GestureAction.Volume -> {
            stringResource(R.string.home_action_volume)
        }

        GestureAction.Internet -> {
            stringResource(R.string.home_action_internet)
        }

        GestureAction.Camera -> {
            stringResource(R.string.home_action_camera)
        }

        GestureAction.Alarms -> {
            stringResource(R.string.home_action_alarms)
        }

        GestureAction.Timers -> {
            stringResource(R.string.home_action_timers)
        }

        GestureAction.Assistant -> {
            stringResource(R.string.home_action_assistant)
        }

        GestureAction.Focus -> {
            stringResource(R.string.home_action_focus)
        }

        GestureAction.NextCartridge -> {
            stringResource(R.string.home_action_next_cartridge)
        }

        GestureAction.Surprise -> {
            stringResource(R.string.home_action_surprise)
        }

        GestureAction.Group -> {
            val id = group(gesture)
            val name = if (id == null) null else home.groups.firstOrNull { it.id == id }?.name
            when {
                name != null -> stringResource(R.string.home_action_open, name)
                id == null -> stringResource(R.string.home_groups)
                else -> stringResource(R.string.home_action_group)
            }
        }

        GestureAction.App -> {
            val key = app(gesture)
            val app = (home.apps + home.hidden).firstOrNull { it.app.key == key }?.app
            if (app != null) {
                stringResource(R.string.home_action_open, app.label)
            } else {
                stringResource(R.string.home_action_app)
            }
        }
    }

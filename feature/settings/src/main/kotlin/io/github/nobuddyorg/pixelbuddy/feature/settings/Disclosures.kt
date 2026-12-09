package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings

/**
 * An access that Android gives only in its own settings: the lock service (#16), the notification access (#24) and
 * the usage access, for the time limits (#97) or the pixel world (#101), each saying what it reads for. Before those
 * settings open, PixelBuddy says what the access can read and what it does with it, and asks (#75: Google Play wants
 * this prominent disclosure). Only "Agree" opens them; "No, thanks", Back or a tap outside open nothing: a switch
 * that asked is off again ([AccessSwitch]), a button that asked stays, to ask again. Precise location for a
 * cartridge's Wi-Fi or place (#102) is asked the same way, before Android's own question.
 */
internal enum class Disclosure {
    LockService,
    NotificationAccess,

    /** The usage access for the pixel world's sky (#101). */
    WorldUsageAccess,
    UsageAccess,

    /** Precise location, for a cartridge's Wi-Fi name or place (#102): "Agree" goes on to Android's question. */
    CartridgeWifi,
}

/**
 * A switch that asks for its access when turned on (#240): "No, thanks", Back or a tap outside turn it [off] again, so
 * a clear no leaves nothing on that can't work. Asked from an "Allow ..." button, a no changes nothing.
 */
internal enum class AccessSwitch(
    val off: (Settings) -> Settings,
) {
    NotificationDots({ it.copy(notifications = it.notifications.copy(dots = false)) }),
    MediaControls({ it.copy(notifications = it.notifications.copy(media = false)) }),
    TimeLimits({ it.copy(timeLimits = it.timeLimits.copy(enabled = false)) }),
    WorldHabits({ it.copy(world = it.world.copy(habits = false)) }),
}

/** The question for [disclosure], on its own: what the access reads and what PixelBuddy does with it (#75). */
@Composable
internal fun DisclosureDialog(
    disclosure: Disclosure,
    onAgree: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
) = ConfirmDialog(
    title = stringResource(disclosure.title),
    text = stringResource(disclosure.text),
    confirm = stringResource(disclosure.agree),
    cancel = stringResource(R.string.access_dialog_decline),
    onConfirm = onAgree,
    onCancel = onDecline,
    modifier = modifier,
)

private val Disclosure.title: Int
    get() =
        when (this) {
            Disclosure.LockService -> R.string.lock_service_dialog_title
            Disclosure.NotificationAccess -> R.string.notification_access_dialog_title
            Disclosure.UsageAccess, Disclosure.WorldUsageAccess -> R.string.usage_access_dialog_title
            Disclosure.CartridgeWifi -> R.string.cartridge_wifi_dialog_title
        }

private val Disclosure.text: Int
    get() =
        when (this) {
            Disclosure.LockService -> R.string.lock_service_dialog_text
            Disclosure.NotificationAccess -> R.string.notification_access_dialog_text
            Disclosure.UsageAccess -> R.string.usage_access_dialog_text
            Disclosure.WorldUsageAccess -> R.string.world_usage_dialog_text
            Disclosure.CartridgeWifi -> R.string.cartridge_wifi_dialog_text
        }

/** What "Agree" does: open Android's settings, or ask Android's own question about a permission. */
internal val Disclosure.agree: Int
    get() = if (this == Disclosure.CartridgeWifi) R.string.cartridge_wifi_dialog_agree else R.string.access_dialog_agree

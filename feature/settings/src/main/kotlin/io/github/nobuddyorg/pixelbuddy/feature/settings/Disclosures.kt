package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

/**
 * An access that Android gives only in its own settings: the lock service (#16), the notification access (#24) and
 * the usage access, for the time limits (#97) or the pixel world (#101), each saying what it reads for. Before those
 * settings open, PixelBuddy says what the access can read and what it does with it, and asks (#75: Google Play wants
 * this prominent disclosure). Only "Agree" opens them; "No, thanks", Back or a tap outside open nothing, and the button
 * that asked stays, to ask again.
 */
internal enum class Disclosure {
    LockService,
    NotificationAccess,

    /** The usage access for the pixel world's sky (#101). */
    WorldUsageAccess,
    UsageAccess,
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
    confirm = stringResource(R.string.access_dialog_agree),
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
        }

private val Disclosure.text: Int
    get() =
        when (this) {
            Disclosure.LockService -> R.string.lock_service_dialog_text
            Disclosure.NotificationAccess -> R.string.notification_access_dialog_text
            Disclosure.UsageAccess -> R.string.usage_access_dialog_text
            Disclosure.WorldUsageAccess -> R.string.world_usage_dialog_text
        }

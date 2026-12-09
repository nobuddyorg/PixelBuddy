package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.NotificationAccess
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.ReconnectGrace
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.access
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.connectAgain
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** What home says about an access that is missing, so a feature never fails silently (#100). */
internal enum class AccessHint {
    /** The notification access isn't granted. */
    Missing,

    /** It is granted, but Android doesn't connect it. */
    Disconnected,

    /** Time limits are on without the usage access (#97). */
    UsageMissing,

    /** A change couldn't be stored, above all on full storage (#227); a tap opens the phone's storage settings. */
    StorageFull,
}

/**
 * The hint for [settings] with [access]: media controls need only the grant, the dots also the listener connected.
 * A granted access that isn't connected counts only once Android had a while to connect it again ([waited]).
 */
internal fun accessHint(
    settings: NotificationSettings,
    access: NotificationAccess,
    waited: Boolean,
): AccessHint? =
    when {
        !settings.needsAccess -> null
        access == NotificationAccess.NotGranted -> AccessHint.Missing
        access == NotificationAccess.Disconnected && settings.dots && waited -> AccessHint.Disconnected
        else -> null
    }

/**
 * The [AccessHint] while home is resumed. Each time home shows it asks Android whether the access is granted, and
 * asks it to connect a listener that isn't connected again (#92): at once, and if that didn't work after
 * [ReconnectGrace], once more by force ([connectAgain]). Only if that didn't work either after another grace does it
 * say so, so a normal reconnect never flickers; a hint already showing stays while it's still not connected, so the
 * app list doesn't jump each time home shows. Nothing runs while home is hidden.
 */
@Composable
internal fun rememberAccessHint(
    notifications: AppNotifications?,
    settings: NotificationSettings,
): State<AccessHint?> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState<AccessHint?>(null, notifications, settings, lifecycle) {
        if (notifications == null || !settings.needsAccess) {
            value = null
            return@produceState
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // The force is the last resort: at most once each time home shows.
            var forced = false
            notifications.connected.collectLatest {
                val access = notifications.access()
                value = accessHint(settings, access, waited = value == AccessHint.Disconnected)
                if (access == NotificationAccess.Disconnected && settings.dots) {
                    if (notifications.connectAgain(mayForce = !forced)) {
                        forced = true
                        delay(ReconnectGrace.toMillis())
                    }
                    value = accessHint(settings, notifications.access(), waited = true)
                }
            }
        }
    }
}

/**
 * "► Notification access missing: tap to allow" under the date, in place of the media controls that can't show
 * without it; tapping it opens the settings' notification page, which explains the access and how to allow it. For
 * the time limits' usage access (#97), their page.
 */
@Composable
internal fun AccessHintLine(
    hint: AccessHint,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Where the line sits, like the clock above it. */
    align: Alignment.Horizontal = Alignment.Start,
) {
    val text =
        stringResource(
            when (hint) {
                AccessHint.Missing -> R.string.home_access_missing
                AccessHint.Disconnected -> R.string.home_access_disconnected
                AccessHint.UsageMissing -> R.string.home_usage_access_missing
                AccessHint.StorageFull -> R.string.home_storage_full
            },
        )
    val label =
        stringResource(
            when (hint) {
                AccessHint.Missing, AccessHint.Disconnected -> R.string.home_access_open
                AccessHint.UsageMissing -> R.string.home_usage_access_open
                AccessHint.StorageFull -> R.string.home_storage_open
            },
        )
    val (boxAlign, textAlign) =
        when (align) {
            Alignment.CenterHorizontally -> Alignment.Center to TextAlign.Center
            Alignment.End -> Alignment.CenterEnd to TextAlign.End
            else -> Alignment.CenterStart to TextAlign.Start
        }
    Box(
        contentAlignment = boxAlign,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = label,
                    onClick = onClick,
                ),
    ) {
        BasicText(
            "► $text",
            // On a narrow screen or with large text it wraps, lined up like the clock.
            style = PixelText.small.copy(color = PixelBuddyTheme.style.accent, textAlign = textAlign),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

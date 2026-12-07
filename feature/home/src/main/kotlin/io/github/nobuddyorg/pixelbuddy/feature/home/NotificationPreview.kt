package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText

/** What the user does with a notification on home (#24). */
sealed interface NotificationAction {
    val key: String

    /** Opens it from the menu of [app], so like the app itself only after its pause, if it has one (#98). */
    data class Open(
        override val key: String,
        val app: LauncherApp,
    ) : NotificationAction

    data class Dismiss(
        override val key: String,
    ) : NotificationAction
}

/**
 * The pixel dot on the icon of an app with notifications (#92). Only drawn: tapping the icon still opens the app,
 * the long press shows the newest notification in the menu, and TalkBack reads the count with the app's name. A dark
 * frame around it, so it stands out on icons in the accent colour, on the bright end of the sky and on the last
 * app's outline (#93).
 */
@Composable
internal fun NotificationDot(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(DotFrame).background(PixelBuddyColors.Shadow, PixelShapes.dot),
    ) {
        Box(Modifier.size(DotSize).background(PixelBuddyTheme.style.accent, PixelShapes.dot))
    }
}

/**
 * The newest of [app]'s [notifications], at the top of its long-press menu (#92): tap opens it, ✕ dismisses it (if
 * it can be), "+N more" says how many there are besides. The text is only on screen: nothing of it is kept.
 */
@Composable
internal fun NotificationPreview(
    app: LauncherApp,
    notifications: List<AppNotification>,
    onAction: (NotificationAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latest = notifications.firstOrNull() ?: return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_notification_open),
                ) { onAction(NotificationAction.Open(latest.key, app)) }
                // Lined up with the menu's title and entries.
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        ) {
            if (latest.title.isNotBlank()) {
                BasicText(
                    latest.title,
                    style = PixelText.small.copy(color = PixelBuddyTheme.style.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (latest.text.isNotBlank()) {
                BasicText(latest.text, style = PixelText.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (notifications.size > 1) {
                BasicText(
                    pluralStringResource(
                        R.plurals.home_notifications_more,
                        notifications.size - 1,
                        notifications.size - 1,
                    ),
                    style = PixelText.small.copy(color = PixelBuddyTheme.style.accent),
                )
            }
        }
        if (latest.clearable) {
            val dismiss = stringResource(R.string.home_notification_dismiss)
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button) { onAction(NotificationAction.Dismiss(latest.key)) }
                        .semantics { contentDescription = dismiss },
            ) {
                BasicText("✕", style = PixelText.body.copy(color = PixelBuddyTheme.style.text))
            }
        }
    }
}

private val DotSize = 8.dp

/** The dot with its dark frame, 1 dp on every side. */
private val DotFrame = 10.dp

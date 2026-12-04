package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TimeLimitSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.usage.LimitState
import io.github.nobuddyorg.pixelbuddy.core.data.usage.states
import io.github.nobuddyorg.pixelbuddy.core.data.usage.todayTicks
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import java.time.Duration

/**
 * What home knows about the daily limits (#97): where each app with one stands today, and whether the usage access
 * they need is missing, so home can say so (#100).
 */
internal data class Limits(
    val states: Map<AppKey, LimitState> = emptyMap(),
    val accessMissing: Boolean = false,
)

/**
 * The [Limits] while home is visible: read when it shows, at every local midnight and when the time or the time zone
 * is set, so a new day starts with all the time again, wherever the phone is. Only the apps with a limit are read,
 * through [source]; while time limits are off, nothing is read at all, and without limits only whether the access is
 * there. Nothing runs while home is hidden.
 */
@Composable
internal fun rememberLimits(
    source: AppUsage?,
    settings: TimeLimitSettings,
): State<Limits> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(Limits(), source, settings, lifecycle) {
        if (source == null || !settings.enabled) {
            value = Limits()
            return@produceState
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!source.hasAccess()) {
                value = Limits(accessMissing = true)
                return@repeatOnLifecycle
            }
            val packages = settings.limits.mapTo(HashSet()) { it.app.packageName }
            if (packages.isEmpty()) {
                value = Limits()
                return@repeatOnLifecycle
            }
            todayTicks(timeChanges(context)).collect {
                val usage = source.usageToday(packages)
                // Also none while the phone is still locked after a restart: only a missing access is said.
                val missing = usage == null && !source.hasAccess()
                value = Limits(usage?.let(settings::states).orEmpty(), accessMissing = missing)
            }
        }
    }
}

/**
 * The icon fading with the day's time (#97): its colour drains smoothly as the limit is used, from full colour while
 * the app wasn't used today to grey once the time is up ([IconFade]). No bar and nothing see-through: only the colour,
 * on the icon alone, not its row, so its name stays readable and the outline (#93) and the dot (#92) keep theirs.
 */
internal fun Modifier.fadedBy(state: LimitState): Modifier =
    drawWithCache {
        val layer =
            obtainGraphicsLayer().apply {
                colorFilter =
                    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(IconFade.saturation(state)) })
            }
        onDrawWithContent {
            layer.record { this@onDrawWithContent.drawContent() }
            drawLayer(layer)
        }
    }

/** How much colour an icon with a limit keeps (#97). Pure, so it is tested without drawing. */
internal object IconFade {
    /**
     * The icon's saturation for [state]: what is [LimitState.left] of the time, 1 (full colour, nothing used) to 0
     * (grey, the time is up), in between all the way, so it drains a little with each minute.
     */
    fun saturation(state: LimitState): Float = state.left

    /** Whether the icon is drawn faded at all: not while nothing of its time is used, so most icons stay as they are. */
    fun fades(state: LimitState): Boolean = state.left < 1f
}

/** A short duration: "8 min", "2 h", "1 h 30 min"; whole minutes, down unless [roundUp]. */
@Composable
internal fun durationText(
    duration: Duration,
    roundUp: Boolean = false,
): String {
    val seconds = duration.seconds.coerceAtLeast(0)
    val minutes = (if (roundUp) (seconds + 59) / 60 else seconds / 60).toInt()
    val hours = minutes / 60
    return when {
        hours == 0 -> stringResource(R.string.home_duration_minutes, minutes)
        minutes % 60 == 0 -> stringResource(R.string.home_duration_hours, hours)
        else -> stringResource(R.string.home_duration_hours_minutes, hours, minutes % 60)
    }
}

/**
 * What TalkBack says about an app's limit (#97), while its icon fades with it: "8 min of 30 min left today", or that
 * the daily limit is reached. What is left is rounded up, so it never says nothing is left while something is.
 */
@Composable
internal fun limitDescription(state: LimitState): String? =
    when {
        !IconFade.fades(state) -> {
            null
        }

        state.reached -> {
            stringResource(R.string.home_limit_reached)
        }

        else -> {
            val left = durationText(state.remaining, roundUp = true)
            stringResource(R.string.home_limit_left, left, durationText(state.limit))
        }
    }

/** An app whose time is up, to open after "Open anyway" with [open] (#97), as it was asked for. */
internal class PendingLimit(
    val app: LauncherApp,
    val state: LimitState,
    val open: () -> Unit,
)

/**
 * "Time's up for [app]" before an app whose daily limit is reached opens from home (#97), in the look of its menu:
 * today's time against its limit, "► Open anyway" ([onOpen]) and "► Not now". Back, a tap outside, Not now and
 * leaving home end it with [onDismiss]; it asks again next time, that is its point.
 */
@Composable
internal fun LimitDialog(
    app: LauncherApp,
    state: LimitState,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(R.string.home_limit_title, app.label)
    // Nothing waits while nobody looks, like the pause before opening (#98).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onDismiss() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .padding(end = ShadowOffset, bottom = ShadowOffset)
                    .drawBehind {
                        val offset = ShadowOffset.toPx()
                        drawRect(PixelBuddyColors.Shadow, topLeft = Offset(offset, offset), size = size)
                    }.background(MenuBackground)
                    .border(3.dp, PixelBuddyColors.Text)
                    .semantics { paneTitle = title }
                    .padding(vertical = 8.dp),
        ) {
            BasicText(
                text = title,
                style = PixelText.body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            BasicText(
                text = stringResource(R.string.home_limit_text, durationText(state.used), durationText(state.limit)),
                style = PixelText.small,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
            MenuItem(stringResource(R.string.home_limit_open), maxLines = 2, onClick = onOpen)
            MenuItem(
                stringResource(R.string.home_limit_cancel),
                color = PixelBuddyColors.Text,
                maxLines = 2,
                onClick = onDismiss,
            )
        }
    }
}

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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import kotlin.math.ceil
import kotlin.math.roundToInt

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
 * A thin time bar inside the bottom of an app's icon (#97), drained like the battery's HP bar as the day's time goes:
 * light while there is time, red in the last quarter, an empty dark track once it is up. Within the icon's plate,
 * clear of its rounded corners, so the outline around it (#93) and the dot on its corner (#92) stay as they are. Whole
 * pixels and plain rectangles; it draws over the content and changes no layout.
 */
internal fun Modifier.timeLeftBar(state: LimitState): Modifier =
    drawWithContent {
        drawContent()
        val (track, fill) = TimeBar.rects(size, state.left)
        drawRect(TrackColor, track.topLeft, track.size)
        fill?.let { drawRect(if (state.low) PixelBuddyColors.HpLow else PixelBuddyColors.Text, it.topLeft, it.size) }
    }

/** The rectangles of a [timeLeftBar]. Pure, so the shape is tested without drawing. */
internal object TimeBar {
    /**
     * For an icon of [size] with [left] of its time (1 to 0): the dark track, three sixteenths of the icon in from
     * each side and an eighth up from the bottom, above the plate's rounded corners, and the fill inside it, at least a
     * pixel while any time is left, none once it is up. In whole pixels.
     */
    fun rects(
        size: Size,
        left: Float,
    ): Pair<Rect, Rect?> {
        val side = size.minDimension
        val inset = (side * 3 / 16).roundToInt().toFloat()
        val bottom = (side / 8).roundToInt().toFloat()
        val height = (side / 12).roundToInt().coerceAtLeast(3).toFloat()
        val border = (height / 5).roundToInt().coerceAtLeast(1).toFloat()
        val track = Rect(Offset(inset, size.height - bottom - height), Size(size.width - 2 * inset, height))
        val inner = track.width - 2 * border
        val width = ceil(inner * left.coerceIn(0f, 1f))
        val fill =
            if (width <= 0f || inner <= 0f) {
                null
            } else {
                Rect(Offset(track.left + border, track.top + border), Size(width, height - 2 * border))
            }
        return track to fill
    }
}

/**
 * The icon greyed out (#97): no colour and half see-through, so an app whose time is up looks put away. On the icon
 * alone, not its row, so its name stays readable.
 */
internal fun Modifier.greyedOut(): Modifier =
    drawWithCache {
        val layer =
            obtainGraphicsLayer().apply {
                colorFilter = Greyscale
                alpha = GREYED_ALPHA
            }
        onDrawWithContent {
            layer.record { this@onDrawWithContent.drawContent() }
            drawLayer(layer)
        }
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
 * What TalkBack says about an app's limit (#97), while its icon shows it: "8 min of 30 min left today", or that the
 * daily limit is reached. What is left is rounded up, so it never says nothing is left while something is.
 */
@Composable
internal fun limitDescription(state: LimitState): String? =
    when {
        !state.shown -> {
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

private val TrackColor = PixelBuddyColors.Shadow.copy(alpha = 0.85f)
private val Greyscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
private const val GREYED_ALPHA = 0.5f

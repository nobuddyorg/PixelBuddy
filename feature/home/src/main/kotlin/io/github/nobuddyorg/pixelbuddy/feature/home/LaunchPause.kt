package io.github.nobuddyorg.pixelbuddy.feature.home

import android.os.PowerManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelClock
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * An app to open once the pause before it is over (#98): [launch] opens it as it was asked for, from a tapped icon,
 * Enter in the search, a shortcut, the weather or a gesture (#96). It gets the pause's icon to open out of: by then
 * that is the one on screen, the tapped one is behind the pause or gone with the search.
 */
internal class PendingLaunch(
    val app: LauncherApp,
    val launch: (LaunchFrom?) -> Unit,
)

/**
 * The pause before [app] opens (#98): a calm screen over home with a pixel disc breathing around the app's [icon],
 * "Take a breath." and the [seconds] counting down. After them, "► Open" opens the app with [onOpen], from where
 * the icon is; nothing opens by itself. "◄ Cancel" and Back end it at any time with [onCancel]: the app was let go.
 * Leaving home ends it with [onLeave]: the screen went off or the user went elsewhere, which isn't letting the app go
 * (#101). With animations turned off or the battery saver on, the disc stands still. TalkBack reads it as a pane and
 * says once when the app can be opened, not every second.
 */
@Composable
internal fun LaunchPause(
    app: LauncherApp,
    seconds: Int,
    icon: @Composable () -> Unit,
    onOpen: (LaunchFrom?) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onLeave: () -> Unit = onCancel,
) {
    var left by remember(app) { mutableIntStateOf(seconds) }
    LaunchedEffect(app) {
        while (left > 0) {
            delay(SECOND_MILLIS)
            left--
        }
    }
    val ready = left == 0
    val reducedMotion = rememberReducedMotion()
    val powerSave = rememberPowerSave()
    val still = reducedMotion || powerSave
    val radius = remember { mutableIntStateOf(if (still) Breath.STILL_BLOCKS else Breath.blocks(0)) }
    LaunchedEffect(still) { if (!still) breathe(radius) }
    val cancel by rememberUpdatedState(onCancel)
    val leave by rememberUpdatedState(onLeave)
    BackHandler { cancel() }
    // Leaving home (screen off, another app) ends the pause: nothing waits while nobody looks.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { leave() }
    val title = stringResource(R.string.home_pause_title, app.label)
    // Where the icon is, so the app can open out of it.
    var iconBounds by remember { mutableStateOf<IntRect?>(null) }
    val accent = PixelBuddyTheme.style.accent
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .fillMaxSize()
                .background(PauseBackground)
                // Home below takes no touches while the pause covers it.
                .pointerInput(Unit) { detectTapGestures {} }
                .semantics { paneTitle = title },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            // Scrolls only where it doesn't fit, e.g. with the largest font on a small screen.
            modifier =
                Modifier
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(BreathSize).breathingDisc({ radius.intValue }, accent),
            ) {
                Box(Modifier.onGloballyPositioned { iconBounds = it.boundsInWindow().roundToIntRect() }) { icon() }
            }
            Spacer(Modifier.height(24.dp))
            BasicText(
                app.label,
                style = PixelText.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            // Changes once, when the app can be opened: that is what TalkBack says.
            BasicText(
                stringResource(if (ready) R.string.home_pause_ready else R.string.home_pause_breathe),
                style = PixelText.small.copy(textAlign = TextAlign.Center),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Spacer(Modifier.height(16.dp))
            // As high as the button that takes the countdown's place, so nothing moves.
            Box(contentAlignment = Alignment.Center, modifier = Modifier.heightIn(min = 56.dp)) {
                if (ready) {
                    PauseButton(
                        text = "► " + stringResource(R.string.home_pause_open, shortName(app.label)),
                        color = accent,
                        onClick = { onOpen(iconBounds?.let(::LaunchFrom)) },
                        description = stringResource(R.string.home_pause_open, app.label),
                    )
                } else {
                    PixelClock(
                        text = left.toString(),
                        height = CountdownHeight,
                        contentDescription = pluralStringResource(R.plurals.home_pause_seconds_left, left, left),
                    )
                }
            }
            PauseButton("◄ " + stringResource(R.string.home_pause_cancel), PixelBuddyTheme.style.text, onClick = cancel)
        }
    }
}

/**
 * A centred text button with at least a 48 dp touch target; with the largest fonts, its text wraps. TalkBack reads
 * [description] instead of the text, if there is one.
 */
@Composable
private fun PauseButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    description: String? = null,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .widthIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
                .padding(horizontal = 16.dp),
    ) {
        BasicText(text, style = PixelText.body.copy(color = color, textAlign = TextAlign.Center))
    }
}

/**
 * [label] cut to [OPEN_NAME_MAX] characters, for "Open …": its end, the verb in German, always shows. Not between
 * the halves of an emoji.
 */
internal fun shortName(label: String): String {
    if (label.length <= OPEN_NAME_MAX) return label
    val end = OPEN_NAME_MAX - 1 - if (label[OPEN_NAME_MAX - 2].isHighSurrogate()) 1 else 0
    return label.take(end).trimEnd() + "…"
}

/** Sets [radius] as the breath goes, a few steps a second; an infinite animation, which tests leave still. */
private suspend fun breathe(radius: MutableIntState) {
    val start = withInfiniteAnimationFrameMillis { it }
    while (true) {
        delay(Breath.STEP_MILLIS)
        radius.intValue = withInfiniteAnimationFrameMillis { Breath.blocks(it - start) }
    }
}

/** Whether the battery saver is on, read once: a pause is over in seconds. */
@Composable
private fun rememberPowerSave(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.getSystemService<PowerManager>()?.isPowerSaveMode == true }
}

/**
 * The disc behind the icon: [radius] cells of [BreathCell] in whole screen pixels, faint inside, its edge in
 * [color]. Read while drawing only, so a step of the breath redraws it and nothing else.
 */
private fun Modifier.breathingDisc(
    radius: () -> Int,
    color: Color,
): Modifier =
    drawBehind {
        val cell = BreathCell.roundToPx().toFloat()
        // The middle cell's corner, on a whole pixel.
        val left = floor((size.width - cell) / 2)
        val top = floor((size.height - cell) / 2)
        val fill = color.copy(alpha = FILL_ALPHA)
        val edge = color.copy(alpha = EDGE_ALPHA)

        fun cells(
            paint: Color,
            row: Int,
            from: Int,
            to: Int,
        ) = drawRect(paint, Offset(left + from * cell, top + row * cell), Size((to - from + 1) * cell, cell))
        Breath.rows(radius()).forEach { row ->
            if (row.edge == 0) {
                cells(edge, row.y, -row.half, row.half)
            } else {
                cells(edge, row.y, -row.half, -row.edge)
                cells(fill, row.y, -row.edge + 1, row.edge - 1)
                cells(edge, row.y, row.edge, row.half)
            }
        }
    }

/** One row [y] of a pixel disc: cells from -[half] to [half]; those from [edge] outwards (both sides) are its edge. */
internal data class DiscRow(
    val y: Int,
    val half: Int,
    val edge: Int,
)

/** The breathing disc of the [LaunchPause] (#98), in whole cells: pure, so it can be tested. */
internal object Breath {
    /** Around the largest icon (56 dp, so 7 cells across half of it), with room to breathe. */
    const val MIN_BLOCKS = 9
    const val MAX_BLOCKS = 23

    /** The disc with animations off: halfway. */
    const val STILL_BLOCKS = (MIN_BLOCKS + MAX_BLOCKS) / 2

    /** One breath, in and out: calm, and the default pause is about one breath in. */
    const val BREATH_MILLIS = 8_000L

    /** A shape that grows by whole cells needs only a few steps a second. */
    const val STEP_MILLIS = 125L

    /** The disc's radius in cells, [elapsedMillis] into the breath: in, then out, slow at both ends. */
    fun blocks(elapsedMillis: Long): Int {
        val phase = elapsedMillis.mod(BREATH_MILLIS).toDouble() / BREATH_MILLIS
        val size = (1 - cos(2 * PI * phase)) / 2
        return MIN_BLOCKS + (size * (MAX_BLOCKS - MIN_BLOCKS)).roundToInt()
    }

    /** The rows of a pixel disc of [radius] cells, top to bottom; a cell is edge if a neighbour is outside. */
    fun rows(radius: Int): List<DiscRow> {
        // Out to radius + ½, so the disc is round, not a diamond with flat ends.
        fun halfAt(y: Int): Int =
            if (y !in
                -radius..radius
            ) {
                -1
            } else {
                sqrt((radius + 0.5).let { it * it } - y * y).toInt()
            }
        return (-radius..radius).map { y ->
            val half = halfAt(y)
            val inner = minOf(halfAt(y - 1), halfAt(y + 1))
            DiscRow(y, half, edge = if (inner >= half) half else inner + 1)
        }
    }
}

private const val SECOND_MILLIS = 1_000L

/** Short enough for "► Open …" in at most two lines of the body font, also in German. */
private const val OPEN_NAME_MAX = 16
private const val FILL_ALPHA = 0.14f
private const val EDGE_ALPHA = 0.7f
private val BreathCell = 4.dp
private val BreathSize = BreathCell * (Breath.MAX_BLOCKS * 2 + 1)
private val CountdownHeight = 40.dp

/** Almost opaque: home is only a shadow behind the pause. */
private val PauseBackground = PixelBuddyColors.Navy.copy(alpha = 0.96f)

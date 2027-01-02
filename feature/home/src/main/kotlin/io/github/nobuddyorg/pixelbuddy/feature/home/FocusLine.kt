package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusText
import io.github.nobuddyorg.pixelbuddy.core.data.focus.RunningFocus
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelClock
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.pixelPanel
import kotlinx.coroutines.delay
import java.time.Instant
import kotlin.math.max

/**
 * A paused app tapped while a focus is on and "Ask first" is chosen (#95): [open] opens it all the same, past the
 * focus. [until] is when the focus ends, as it was when asked.
 */
internal class FocusQuestion(
    val app: LauncherApp,
    val until: String,
    val open: () -> Unit,
)

/**
 * The focus countdown under the date (#95): a bar of pixel blocks that empties as the focus goes by, the time left in
 * pixel digits and until when, like "▮▮▮▯ 0:42 Focus until 17:30". A tap offers ending it early ([FocusPanel]), a long
 * press [onLongClick]: its settings. TalkBack reads it as one button, with the minutes left.
 */
@Composable
internal fun FocusLine(
    focus: RunningFocus,
    now: Instant,
    until: String,
    pausedApps: Int,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
    /** Where the line sits, like the clock above it. */
    align: Alignment.Horizontal = Alignment.Start,
    onLongClick: (() -> Unit)? = null,
    /** Changes whenever Home is pressed: that closes the panel, like any other view. */
    resetKey: Int = 0,
) {
    var open by remember(resetKey) { mutableStateOf(false) }
    val minutes = focus.minutesLeft(now).toInt()
    val description = pluralStringResource(R.plurals.home_focus_description, minutes, until, minutes)
    val endLabel = stringResource(R.string.home_focus_end_early)
    val settingsLabel = stringResource(R.string.home_open_its_settings)
    // The digits grow with the text next to them: its size on home and the phone's font size.
    val scale = PixelBuddyTheme.style.textScale * LocalDensity.current.fontScale
    val text = PixelBuddyTheme.style.text
    Box(
        contentAlignment =
            when (align) {
                Alignment.CenterHorizontally -> Alignment.Center
                Alignment.End -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            },
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .combinedClickable(onLongClick = onLongClick, onClick = { open = true })
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick(label = endLabel) {
                        open = true
                        true
                    }
                    if (onLongClick != null) {
                        onLongClick(label = settingsLabel) {
                            onLongClick()
                            true
                        }
                    }
                },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocusBar(full = focus.blocksLeft(now, BLOCKS), blocks = BLOCKS)
            PixelClock(text = FocusText.countdown(minutes.toLong()), height = CountdownHeight * scale, color = text)
            BasicText(
                stringResource(R.string.home_focus_until, until),
                style = PixelText.small.copy(color = text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (open) FocusPanel(until, pausedApps, onEnd = onEnd, onDismiss = { open = false })
    }
}

/**
 * Ending a focus early (#95), in the look of an app's menu: how many apps are paused until when, "End focus" and
 * "Keep focusing". "End focus" waits [FocusMode.END_DELAY] first, counting down, so an impulse can pass; then [onEnd]
 * ends it. "Keep focusing", Back, a tap outside and leaving home close it without ending anything ([onDismiss]).
 * TalkBack isn't told every second: the seconds are read when touched.
 */
@Composable
internal fun FocusPanel(
    until: String,
    pausedApps: Int,
    onEnd: () -> Unit,
    onDismiss: () -> Unit,
    /** Where it opens; by its countdown, or in the middle when a gesture asks (#382). */
    position: PopupPositionProvider = BelowOrAboveAnchor,
) {
    val seconds = FocusMode.END_DELAY.seconds.toInt()
    var ending by remember { mutableStateOf(false) }
    var left by remember { mutableIntStateOf(seconds) }
    val end by rememberUpdatedState(onEnd)
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(ending) {
        if (!ending) return@LaunchedEffect
        while (left > 0) {
            delay(SECOND_MILLIS)
            left--
        }
        end()
        dismiss()
    }
    // Leaving home (screen off, another app) closes it: nothing ends while nobody looks.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { dismiss() }
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        FocusPanelContent(until, pausedApps, left.takeIf { ending }, onEnd = { ending = true }, onKeep = onDismiss)
    }
}

/** What [FocusPanel] shows: while it waits, the seconds [left] before the focus ends, else "End focus". */
@Composable
internal fun FocusPanelContent(
    until: String,
    pausedApps: Int,
    left: Int?,
    onEnd: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.home_focus_title)
    val text = PixelBuddyTheme.style.text
    Column(modifier.focusPanel(title, PixelShapes.large)) {
        BasicText(title, style = PixelText.small, maxLines = 1, modifier = PanelPadding)
        if (left != null) {
            BasicText(
                stringResource(R.string.home_focus_ending, left),
                style = PixelText.small.copy(color = text),
                modifier = PanelPadding,
            )
            FocusBar(full = left, blocks = FocusMode.END_DELAY.seconds.toInt(), modifier = BarPadding)
            MenuItem(stringResource(R.string.home_focus_keep), onClick = onKeep)
        } else {
            BasicText(
                pluralStringResource(R.plurals.home_focus_paused_count, pausedApps, pausedApps, until),
                style = PixelText.small.copy(color = text),
                // Wraps within the panel instead of widening it.
                modifier = PanelPadding.widthIn(max = PanelTextWidth),
            )
            MenuItem(stringResource(R.string.home_focus_end), onClick = onEnd)
            MenuItem(stringResource(R.string.home_focus_keep), color = text, onClick = onKeep)
        }
    }
}

/**
 * The question before a paused app opens while a focus is on, with "Ask first" (#95): "Signal is paused until 17:30.
 * Open it anyway?" in the middle of home. "Keep focusing" comes first, the calm way; it, Back, a tap outside and
 * leaving home open nothing ([onKeep]).
 */
@Composable
internal fun FocusAsk(
    question: FocusQuestion,
    onOpen: () -> Unit,
    onKeep: () -> Unit,
) {
    val keep by rememberUpdatedState(onKeep)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { keep() }
    Popup(alignment = Alignment.Center, onDismissRequest = onKeep, properties = PopupProperties(focusable = true)) {
        FocusAskContent(question, onOpen, onKeep)
    }
}

/** What [FocusAsk] shows. */
@Composable
internal fun FocusAskContent(
    question: FocusQuestion,
    onOpen: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.home_focus_title)
    Column(modifier.focusPanel(title, PixelShapes.large)) {
        BasicText(title, style = PixelText.small, maxLines = 1, modifier = PanelPadding)
        BasicText(
            stringResource(R.string.home_focus_ask, question.app.label, question.until),
            style = PixelText.small.copy(color = PixelBuddyTheme.style.text),
            modifier = PanelPadding.widthIn(max = PanelTextWidth),
        )
        MenuItem(stringResource(R.string.home_focus_keep), onClick = onKeep)
        MenuItem(
            stringResource(R.string.home_focus_open_anyway),
            color = PixelBuddyTheme.style.text,
            onClick = onOpen,
        )
    }
}

/** The panels' look: an app's menu, a pane for TalkBack named [title]. */
private fun Modifier.focusPanel(
    title: String,
    shape: Shape,
): Modifier =
    pixelPanel(shape)
        .semantics { paneTitle = title }
        .widthIn(min = 220.dp)
        .width(IntrinsicSize.Max)
        .padding(vertical = 8.dp)

/**
 * [blocks] pixel blocks in a row, the first [full] of them lit, in whole screen pixels like the battery's HP bar: the
 * time a focus has left, or the seconds before it ends.
 */
@Composable
internal fun FocusBar(
    full: Int,
    blocks: Int,
    modifier: Modifier = Modifier,
    color: Color = PixelBuddyTheme.style.accent,
) {
    val density = LocalDensity.current
    val cell = max(1, (with(density) { BarHeight.toPx() } / BAR_ROWS).toInt())
    val columns = blocks * BLOCK_COLUMNS + blocks - 1
    val empty = PixelBuddyTheme.style.textMuted.copy(alpha = EMPTY_ALPHA)
    Canvas(modifier.size(with(density) { (columns * cell).toDp() }, with(density) { (BAR_ROWS * cell).toDp() })) {
        val px = cell.toFloat()
        repeat(blocks) { block ->
            drawRect(
                if (block < full) color else empty,
                topLeft = Offset(block * (BLOCK_COLUMNS + 1) * px, px),
                size = Size(BLOCK_COLUMNS * px, (BAR_ROWS - 2) * px),
            )
        }
    }
}

/**
 * How a paused app's icon looks while a focus is on (#95): without colour and dimmed, so it is still found but no
 * longer calls. Only while drawing: nothing is measured or rendered again.
 */
internal fun Modifier.pausedLook(): Modifier =
    graphicsLayer { alpha = PAUSED_ALPHA }.drawWithCache {
        val greyscale = Paint().apply { colorFilter = Greyscale }
        onDrawWithContent {
            drawIntoCanvas { canvas ->
                canvas.saveLayer(size.toRect(), greyscale)
                drawContent()
                canvas.restore()
            }
        }
    }

private val Greyscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
private const val PAUSED_ALPHA = 0.5f

/** The countdown's bar: one block for each tenth of the focus. */
private const val BLOCKS = 10
private const val BLOCK_COLUMNS = 2

/** Rows like the HP bar's, the blocks without its frame. */
private const val BAR_ROWS = 7
private val BarHeight = 12.dp
private const val EMPTY_ALPHA = 0.4f
private val CountdownHeight: Dp = 16.dp
private val PanelPadding = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
private val BarPadding = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
private val PanelTextWidth = 260.dp
private const val SECOND_MILLIS = 1_000L

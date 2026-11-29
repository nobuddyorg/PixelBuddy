package io.github.nobuddyorg.pixelbuddy.feature.home

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import kotlin.math.roundToInt

/**
 * The alphabet rail: ★ (favorites), A–Z and #. Touching or dragging selects the entry under the finger (skipping
 * letters without apps) through [onSelect]; while dragging, the selected entry and its neighbours grow in a stepped
 * wave, a pixel speech bubble shows the letter and every change ticks. Lifting keeps the selection. Its touch area can
 * reach past the letters to the screen edge ([edgeTouch]).
 *
 * Drag positions are only read in the draw and layout phases, so a drag redraws the rail without recomposing it;
 * only a letter change recomposes.
 */
@Composable
internal fun AlphabetRail(
    entries: List<RailEntry>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Letter size in sp: a setting of its own, not scaled with the text. */
    letterSp: Float = DEFAULT_LETTER_SP,
    /** The letters show only while the rail is touched; the rail still answers touches where it is. */
    onlyWhileTouched: Boolean = false,
    /**
     * How far past the letters, towards the screen edge, the rail still answers touches (#84). The letters stay where
     * they are; a touch there selects once it moves up or down or lifts, and a sideways swipe is left to the system's
     * Back.
     */
    edgeTouch: Dp = 0.dp,
    /**
     * How far the system's Back strip reaches over the rail, in from its outer edge (#112). The letters may reach
     * into it; a touch that starts there is handled like one beside the letters, so a swipe in from the edge stays
     * Back.
     */
    backStrip: Dp = 0.dp,
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val currentEntries by rememberUpdatedState(entries)
    val select by rememberUpdatedState(onSelect)
    var height by remember { mutableIntStateOf(0) }
    val fingerY = remember { mutableFloatStateOf(0f) }
    // The finger's x on the rail: negative left of it, where the letters bend towards it.
    val fingerX = remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    // Where the selected entry is: the top of the wave (#113). Read while drawing only.
    val dragIndex = remember { mutableIntStateOf(-1) }

    val railLabel = stringResource(R.string.home_rail)
    val actions =
        entries.filter { it.active }.map { entry ->
            val label =
                if (entry.key == Rail.FAVORITES) {
                    stringResource(R.string.home_rail_favorites)
                } else {
                    stringResource(R.string.home_rail_letter, entry.key)
                }
            CustomAccessibilityAction(label) {
                onSelect(entry.key)
                true
            }
        }
    val selectedLabel =
        if (selected == Rail.FAVORITES) stringResource(R.string.home_rail_favorites) else selected
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(
        modifier.width(Rail.WIDTH + edgeTouch).fillMaxHeight().pointerInput(edgeTouch, backStrip, rtl) {
            // Where the letters are in this box; the strip by the screen edge is the rest.
            val railStart = if (rtl) edgeTouch.toPx() else 0f
            val railEnd = railStart + Rail.WIDTH.toPx()
            val strip = backStrip.toPx()

            // Beside the letters, or in the system's Back strip, also on the letters' outer half (#112).
            fun byEdge(x: Float): Boolean {
                val inStrip = if (rtl) x < strip else x > size.width - strip
                return x !in railStart..railEnd || inStrip
            }

            fun update(position: Offset) {
                val y = position.y
                fingerY.floatValue = y
                fingerX.floatValue = position.x - railStart
                val list = currentEntries
                val index = Rail.nearestActive(Rail.indexAt(y, size.height.toFloat(), list.size), list) ?: return
                val key = list[index].key
                dragIndex.intValue = index
                if (key != dragKey) {
                    if (dragKey != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    dragKey = key
                    select(key)
                }
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                dragKey = null
                var at = down.position
                if (byEdge(down.position.x)) {
                    // In the back-swipe strip by the screen edge (#84, #112): nothing is selected on down, so a swipe
                    // in from the edge stays the system's Back and doesn't flash the list of all apps.
                    while (true) {
                        val change =
                            awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                        if (!change.pressed) {
                            // A lift is a tap; a cancel (the system took the touch for Back) comes consumed: nothing.
                            if (change.changedToUp()) update(down.position)
                            change.consume()
                            return@awaitEachGesture
                        }
                        change.consume()
                        val moved = change.position - down.position
                        val move = Rail.edgeMove(moved.x, moved.y, viewConfiguration.touchSlop)
                        if (move == EdgeMove.Sideways) {
                            consumeUntilUp(down.id)
                            return@awaitEachGesture
                        }
                        if (move == EdgeMove.Scrub) {
                            at = change.position
                            break
                        }
                    }
                }
                dragging = true
                update(at)
                do {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    change.consume()
                    update(change.position)
                } while (true)
                dragging = false
            }
        },
    ) {
        // The letters, where they always were; the strip beside them only takes touches.
        Box(Modifier.align(Alignment.TopStart).width(Rail.WIDTH).fillMaxHeight()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .onSizeChanged { height = it.height }
                        .clearAndSetSemantics {
                            contentDescription = railLabel
                            stateDescription = selectedLabel
                            customActions = actions
                        },
            ) {
                entries.forEachIndexed { index, entry ->
                    val color =
                        when {
                            entry.key == selected -> PixelBuddyTheme.style.accent
                            entry.active -> PixelBuddyTheme.style.text
                            else -> PixelBuddyTheme.style.text.copy(alpha = 0.4f)
                        }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .graphicsLayer {
                                    alpha = if (onlyWhileTouched && !dragging) 0f else 1f
                                    if (!dragging || reducedMotion) return@graphicsLayer
                                    val cell = if (entries.isEmpty()) 1f else height.toFloat() / entries.size
                                    val distance = (fingerY.floatValue / cell) - (index + 0.5f)
                                    // Stepped from the selected entry, the only one at the largest size (#113); the
                                    // bend follows the finger smoothly.
                                    val scale = Rail.waveScale(index - dragIndex.intValue)
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(1f, 0.5f)
                                    // A little bend always; more, up to MaxBend, as the finger moves left of the rail.
                                    val pull = (BaseBend.toPx() - fingerX.floatValue).coerceIn(0f, MaxBend.toPx())
                                    translationX =
                                        -(scale - 1f) * WaveShift.toPx() - Rail.bend(distance, pull, BendStep.toPx())
                                },
                    ) {
                        // Letters without apps are faded; without their drop shadow, which stays dark and made them
                        // look like dark smudges instead of faded letters.
                        val style = PixelText.style(letterSp, color, scaled = false).copy(textAlign = TextAlign.Center)
                        BasicText(entry.key, style = if (entry.active) style else style.copy(shadow = null))
                    }
                }
            }
            if (dragging) {
                val key = dragKey
                if (key != null) SpeechBubble(key, fingerY = { fingerY.floatValue }, fingerX = { fingerX.floatValue })
            }
        }
    }
}

/**
 * Takes the rest of [pointer]'s gesture until it lifts, so nothing else on home acts on a swipe the rail left to the
 * system (#84).
 */
private suspend fun AwaitPointerEventScope.consumeUntilUp(pointer: PointerId) {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == pointer } ?: return
        change.consume()
        if (!change.pressed) return
    }
}

/** A pixel speech bubble left of the rail (and of the finger) at the finger's height, pointing at the rail. */
@Composable
private fun SpeechBubble(
    key: String,
    fingerY: () -> Float,
    fingerX: () -> Float,
) {
    val density = LocalDensity.current
    val side = with(density) { BubbleSize.roundToPx() }
    val gap = with(density) { (BubbleGap + WaveShift).roundToPx() }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                // Wider than the rail: lay out at full size from the rail's top left corner, then move left.
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .offset {
                    val x = minOf(-side - gap, (fingerX() - side - gap).roundToInt())
                    IntOffset(x, (fingerY() - side / 2f).roundToInt())
                }.size(BubbleSize)
                .drawBehind {
                    val step = 4.dp.toPx()
                    drawRect(PixelBuddyColors.Shadow, topLeft = Offset(step, step), size = size)
                    // Stepped pointer towards the rail.
                    val midY = size.height / 2f
                    drawRect(PixelBuddyColors.Text, Offset(size.width, midY - 1.5f * step), size.copy(step, 3 * step))
                    drawRect(PixelBuddyColors.Text, Offset(size.width + step, midY - step / 2f), size.copy(step, step))
                }.background(PixelBuddyColors.Navy)
                .border(4.dp, PixelBuddyColors.Text),
    ) {
        BasicText(key, style = PixelText.style(36f, PixelBuddyTheme.style.accent))
    }
}

/** True if the user turned animations off (developer options or accessibility "remove animations"). */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

internal const val DEFAULT_LETTER_SP = 12f
private val WaveShift = 16.dp
private val BubbleSize = 64.dp
private val BubbleGap = 20.dp

/** The bend at the finger while it is on the rail, and at most as it moves left of it. */
private val BaseBend = 12.dp
private val MaxBend = 72.dp
private val BendStep = 2.dp

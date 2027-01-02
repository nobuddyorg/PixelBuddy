package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PanelBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelPicture
import kotlin.math.abs
import kotlin.math.roundToInt

/** One of the floating button's gestures (#382): what it does, [label] for TalkBack, and doing it. */
internal class ButtonAction(
    val label: String,
    val perform: () -> Unit,
)

/**
 * The floating button (#382): the one round thing on home, so it stands out from the square pixels, with [pixels] or an
 * app's own icon ([appIcon]) in it. A tap, a swipe up and a long press do what was chosen for each, null for nothing;
 * like home's own swipes, one acts when the finger lifts, and the button follows it a little. TalkBack reads what a tap
 * does, or [name] if that is nothing, and offers the other two. It fills its parent and sits at [spot] in it.
 */
@Composable
internal fun FloatingButton(
    spot: ButtonSpot,
    name: String,
    pixels: List<String>,
    tap: ButtonAction?,
    swipeUp: ButtonAction?,
    longPress: ButtonAction?,
    modifier: Modifier = Modifier,
    appIcon: (@Composable () -> Unit)? = null,
) {
    val accent = PixelBuddyTheme.style.accent
    val haptics = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val lift = remember { mutableFloatStateOf(0f) }
    val onTap by rememberUpdatedState(tap)
    val onSwipeUp by rememberUpdatedState(swipeUp)
    val onLongPress by rememberUpdatedState(longPress)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .layout { measurable, constraints ->
                    // Only the button itself takes touches: the rest of the parent stays home's.
                    val button = measurable.measure(Constraints())
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val y = constraints.maxHeight - button.height - spot.bottom
                        button.placeRelative(spot.start, y.coerceAtLeast(0))
                    }
                }.semantics(mergeDescendants = true) {
                    testTag = FLOATING_BUTTON_TAG
                    role = Role.Button
                    contentDescription = tap?.label ?: name
                    tap?.let { action ->
                        onClick {
                            action.perform()
                            true
                        }
                    }
                    longPress?.let { action ->
                        onLongClick(action.label) {
                            action.perform()
                            true
                        }
                    }
                    swipeUp?.let { action ->
                        customActions =
                            listOf(
                                CustomAccessibilityAction(action.label) {
                                    action.perform()
                                    true
                                },
                            )
                    }
                }
                // Attached for good, like every detector on home (#295): what it does is read as it goes. Outside the
                // offset: where the finger is must not be measured from a button that moves with it.
                .pointerInput(Unit) {
                    val swipe = ButtonSwipe.toPx()
                    val quick = SwipeVelocity.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        pressed = true
                        val tracker = VelocityTracker()
                        tracker.addPointerInputChange(down)
                        var moved = false
                        var held = false
                        var now = down.uptimeMillis
                        try {
                            while (true) {
                                val left = viewConfiguration.longPressTimeoutMillis - (now - down.uptimeMillis)
                                val event =
                                    try {
                                        if (moved || held || onLongPress == null) {
                                            awaitPointerEvent()
                                        } else {
                                            withTimeout(left.coerceAtLeast(1)) { awaitPointerEvent() }
                                        }
                                    } catch (_: PointerEventTimeoutCancellationException) {
                                        held = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPress?.perform?.invoke()
                                        continue
                                    }
                                // Taken by something else, as by the search opening: it ends here.
                                val change = event.changes.firstOrNull { it.id == down.id && !it.isConsumed } ?: break
                                tracker.addPointerInputChange(change)
                                now = change.uptimeMillis
                                val moves = change.position - down.position
                                if (moves.getDistance() > viewConfiguration.touchSlop) moved = true
                                change.consume()
                                if (!held) lift.floatValue = -moves.y
                                if (change.pressed) continue
                                val speed = tracker.calculateVelocity().y
                                val up = SearchTransition.swipeEnd(moves.y, speed, swipe, quick) == SwipeEnd.Up
                                when {
                                    held -> Unit
                                    !moved -> onTap?.perform?.invoke()
                                    up && abs(moves.y) > abs(moves.x) -> onSwipeUp?.perform?.invoke()
                                }
                                break
                            }
                        } finally {
                            pressed = false
                            lift.floatValue = 0f
                        }
                    }
                }.offset { IntOffset(0, -lift.floatValue.coerceIn(0f, ButtonLift.toPx()).roundToInt()) }
                .size(ButtonSize)
                .background(if (pressed) accent else PanelBackground, CircleShape)
                .border(2.dp, PixelBuddyColors.Text, CircleShape),
    ) {
        if (appIcon != null) {
            appIcon()
        } else {
            PixelPicture(pixels, ButtonIconSize, if (pressed) PanelBackground else accent)
        }
    }
}

/**
 * Where the floating button is (#382), in pixels of home's list with the row below it: [start] from the row's start and
 * [bottom] from its bottom. [clear] is what the favorites need to keep free at their end, so the last one can scroll out
 * from under the button. [petFrom] and [petTo] are where the pet's lane may start and end beside it.
 */
internal data class ButtonSpot(
    val start: Int,
    val bottom: Int,
    val clear: Int = 0,
    val petFrom: Int = 0,
    val petTo: Int = Int.MAX_VALUE,
) {
    /** The pet's [lane] up to the button. */
    fun beside(lane: PetLane.Span): PetLane.Span {
        val from = lane.start.coerceAtLeast(petFrom)
        return PetLane.Span(from, (lane.end.coerceAtMost(petTo) - from).coerceAtLeast(0))
    }

    companion object {
        /**
         * The spot for a button of [size] pixels, [side] from the end ([atEnd]) or the start of a [row] that wide, and
         * [bottom] above its bottom. The row below the list is [bar] high: there the button may be beside "▲ Search",
         * [label] wide in its middle (null without it), and beside the pet, which stands at the row's end or start
         * ([petAtEnd], null without one). Where it would cover one of them, it goes above the row, whatever [bottom]
         * says. At least [gap] stays free between them. [rowHeight] is an app's row: with that much room below the
         * button, the last favorite shows there and the list needs no space of its own.
         */
        fun of(
            row: Int,
            bar: Int,
            label: Int?,
            petAtEnd: Boolean?,
            size: Int,
            atEnd: Boolean,
            side: Int,
            bottom: Int,
            gap: Int,
            rowHeight: Int,
        ): ButtonSpot {
            val last = (row - size).coerceAtLeast(0)
            val start = (if (atEnd) last - side else side).coerceIn(0, last)
            val end = start + size
            val onLabel = label != null && start < (row + label) / 2 + gap && end > (row - label) / 2 - gap
            val inBar = bottom < bar
            val lifted = inBar && (onLabel || petAtEnd == atEnd)
            val y = if (lifted) bar else bottom
            val room = y - bar
            return ButtonSpot(
                start = start,
                bottom = y,
                clear = if (room < rowHeight) (room + size).coerceAtLeast(0) else 0,
                petFrom = if (inBar && !lifted && !atEnd) end + gap else 0,
                petTo = if (inBar && !lifted && atEnd) start - gap else Int.MAX_VALUE,
            )
        }
    }
}

/** For tests: its name is what a tap does. */
internal const val FLOATING_BUTTON_TAG = "floating-button"

/** As high as "▲ Search", so it fits beside it, and large enough to hit. */
internal val ButtonSize: Dp = 48.dp

/** Three dp for each of the icon's pixels. */
internal val ButtonIconSize: Dp = 24.dp

/** How far a swipe up on the button has to go: less than on home, as the finger starts on a small thing. */
private val ButtonSwipe = 32.dp

/** How far the button follows such a swipe. */
private val ButtonLift = 12.dp

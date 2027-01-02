package io.github.nobuddyorg.pixelbuddy.core.rail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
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
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailCurve
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailSize
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.hardShadow
import io.github.nobuddyorg.pixelbuddy.core.designsystem.rememberReducedMotion
import kotlin.math.roundToInt

/**
 * The alphabet rail on home and beside the settings' long lists of apps (#385): ★ (favorites), A–Z and #, and ■ for
 * the groups while the list has them above or below the letters (#91). Touching or dragging selects the entry under
 * the finger (skipping letters without apps) through [onSelect]; while dragging, the selected entry and its neighbours
 * grow in a stepped wave, a pixel speech bubble shows the letter and every change ticks. Lifting keeps the selection.
 * Its touch area can reach past the letters to the screen edge ([edgeTouch]).
 *
 * Like Niagara's, the entries don't spread over the rail's height: they sit close together in a block low on it, in
 * the thumb's reach ([Rail.block]). A touch above or below the block is home's; a drag that started on it goes on
 * selecting past its ends.
 *
 * Drag positions are only read in the draw and layout phases, so a drag redraws the rail without recomposing it;
 * only a letter change recomposes.
 */
@Composable
fun AlphabetRail(
    entries: List<RailEntry>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Letter size in sp: a setting of its own, not scaled with the text. Smaller where the block wouldn't fit, down to
     * [MIN_LETTER_SP].
     */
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
    /** How the letters bow out around the finger, and how far they keep from it (#386). */
    curve: RailCurve = RailCurve.Medium,
    distance: Dp = HomeLook.RAIL_DISTANCE_DP.dp,
) {
    BoxWithConstraints(modifier.width(Rail.WIDTH + edgeTouch).fillMaxHeight()) {
        val density = LocalDensity.current
        val height = constraints.maxHeight
        val block =
            remember(height, entries.size, letterSp, density) {
                Rail.block(
                    height = height,
                    count = entries.size,
                    letterPx = Rail.letterPx(letterSp, density.density, density.fontScale),
                    minLetterPx = Rail.letterPx(MIN_LETTER_SP, density.density, density.fontScale),
                    topGap = with(density) { Rail.TOP_GAP.roundToPx() },
                    bottomGap = with(density) { Rail.BOTTOM_GAP.roundToPx() },
                )
            }
        LetterBlock(
            entries = entries,
            block = block,
            selected = selected,
            onSelect = onSelect,
            onlyWhileTouched = onlyWhileTouched,
            edgeTouch = edgeTouch,
            backStrip = backStrip,
            curve = curve,
            distance = distance,
            modifier = Modifier.offset { IntOffset(0, block.top) },
        )
    }
}

/** The rail's [entries] as laid out in [block]: the letters and their touch area, which is the block's height only. */
@Composable
private fun LetterBlock(
    entries: List<RailEntry>,
    block: RailBlock,
    selected: String,
    onSelect: (String) -> Unit,
    onlyWhileTouched: Boolean,
    edgeTouch: Dp,
    backStrip: Dp,
    curve: RailCurve,
    distance: Dp,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val currentEntries by rememberUpdatedState(entries)
    val select by rememberUpdatedState(onSelect)
    val fingerY = remember { mutableFloatStateOf(0f) }
    // The finger's x on the rail, from its edge towards the screen's: negative beyond its other edge, in the list,
    // where the letters bend towards it. Left of it, or right of it right to left (#156).
    val fingerX = remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    // Where the selected entry is: the top of the wave (#113). Read while drawing only.
    val dragIndex = remember { mutableIntStateOf(-1) }

    val railLabel = stringResource(R.string.rail)
    // TalkBack says what ★ and ■ stand for, not the symbols (#91).
    val favoritesLabel = stringResource(R.string.rail_favorites)
    val groupsLabel = stringResource(R.string.rail_groups)
    val actions =
        entries.filter { it.active }.map { entry ->
            val label =
                when (entry.key) {
                    Rail.FAVORITES -> favoritesLabel
                    Rail.GROUPS -> groupsLabel
                    else -> stringResource(R.string.rail_letter, entry.key)
                }
            CustomAccessibilityAction(label) {
                onSelect(entry.key)
                true
            }
        }
    val selectedLabel =
        when (selected) {
            Rail.FAVORITES -> favoritesLabel
            Rail.GROUPS -> groupsLabel
            else -> selected
        }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val pitch = with(density) { block.pitch.toDp() }
    val blockHeight = with(density) { block.height.toDp() }
    // The letters' size, maybe smaller than asked so the block fits: in sp, as PixelText takes it.
    val letterSp = block.letterPx / (density.density * density.fontScale)
    val waveShift = Rail.waveShift(block.letterPx)
    val baseBend = with(density) { distance.toPx() }
    val maxBend = with(density) { MaxBend.toPx() }
    val bendStep = with(density) { BendStep.toPx() }

    // As far as the letters keep from the finger always; more, up to MaxBend, as it moves left of the rail.
    fun pull() = (baseBend - fingerX.floatValue).coerceIn(0f, maxBend)

    // Left of the grown letter, whatever its size: half a letter covers its half width at twice the size. Without
    // motion the letters neither grow nor bend, so the bubble stays by their column.
    val bubbleGap = with(density) { BubbleGap.toPx() } + block.letterPx / 2f + if (reducedMotion) 0f else waveShift

    // How far the selected letter bends towards the finger. Where the letters stay in line, only the bubble keeps the
    // distance (#386): what is asked for beyond the usual one, which its gap covers.
    val usual = with(density) { HomeLook.RAIL_DISTANCE_DP.dp.toPx() }

    fun selectedBend() =
        if (reducedMotion || curve == RailCurve.Off) {
            (baseBend - maxOf(usual, fingerX.floatValue)).coerceAtLeast(0f)
        } else {
            Rail.bend(0f, pull(), bendStep, curve.cells)
        }

    // The centres of the first and last entries.
    val firstCentre = block.pitch / 2f
    val lastCentre = maxOf(firstCentre, block.height - firstCentre)

    // Keyed only by where the letters sit, which no touch changes; the entries and what a letter does are read as the
    // finger moves. A letter that opens the list of all apps changes home under the finger, not this detector (#295).
    Box(
        modifier.width(Rail.WIDTH + edgeTouch).height(blockHeight).pointerInput(edgeTouch, backStrip, rtl) {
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
                fingerX.floatValue = if (rtl) railEnd - position.x else position.x - railStart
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
                    // The selected letter sits on a dark plate (#153): low on the rail the sky is as orange as the
                    // default accent, and the selection mustn't rely on colour alone. Not ★: the favorites are
                    // home itself, high up on the dark sky.
                    val plated = entry.key == selected && entry.key != Rail.FAVORITES
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(pitch)
                                .graphicsLayer {
                                    alpha = if (onlyWhileTouched && !dragging) 0f else 1f
                                    if (!dragging || reducedMotion) return@graphicsLayer
                                    val cells = (fingerY.floatValue / block.pitch) - (index + 0.5f)
                                    // Stepped from the selected entry, the only one at the largest size (#113); the
                                    // bend follows the finger smoothly.
                                    val scale = Rail.waveScale(index - dragIndex.intValue)
                                    scaleX = scale
                                    scaleY = scale
                                    // Growing and bending into the list, away from the screen's edge: right to left
                                    // that is the other way (#156); the layer's numbers aren't mirrored.
                                    transformOrigin = TransformOrigin(if (rtl) 0f else 1f, 0.5f)
                                    val bend = Rail.bend(cells, pull(), bendStep, curve.cells)
                                    val shift = (scale - 1f) * waveShift + bend
                                    translationX = if (rtl) shift else -shift
                                }.then(if (plated) Modifier.drawBehind { drawPlate() } else Modifier),
                    ) {
                        // Letters without apps are faded; without their drop shadow, which stays dark and made them
                        // look like dark smudges instead of faded letters.
                        val style = PixelText.style(letterSp, color, scaled = false).copy(textAlign = TextAlign.Center)
                        // A line of the font is taller than a letter: it may reach into the neighbours' cells. Its
                        // capitals are in its middle, so they sit in the middle of their cell.
                        BasicText(
                            entry.key,
                            style = if (entry.active) style else style.copy(shadow = null),
                            modifier = Modifier.wrapContentHeight(unbounded = true),
                        )
                    }
                }
            }
            if (dragging) {
                val key = dragKey
                if (key != null) {
                    // Left of the selected letter, also as it bends towards the finger, and left of the finger. At
                    // the finger's height, but not past the letters: it shows the entry that is selected.
                    SpeechBubble(
                        key = key,
                        left = { bubbleGap + maxOf(selectedBend(), -fingerX.floatValue) },
                        y = { fingerY.floatValue.coerceIn(firstCentre, lastCentre) },
                        rtl = rtl,
                    )
                }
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

/**
 * A pixel speech bubble centred [y] px down the rail, pointing at it, [left] px left of the letters: towards the list,
 * so right of them right to left ([rtl], #156), where the offset is mirrored and the pointer drawn on its other side.
 */
@Composable
private fun SpeechBubble(
    key: String,
    left: () -> Float,
    y: () -> Float,
    rtl: Boolean = false,
) {
    val density = LocalDensity.current
    val side = with(density) { BubbleSize.roundToPx() }
    val shape = PixelShapes.large
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                // Wider than the rail: lay out at full size from the rail's top left corner, then move left.
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .offset {
                    IntOffset(-side - left().roundToInt(), (y() - side / 2f).roundToInt())
                }.size(BubbleSize)
                .hardShadow(shape, PixelBuddyColors.Shadow, 4.dp)
                .drawBehind {
                    val step = 4.dp.toPx()
                    // Stepped pointer towards the rail.
                    val midY = size.height / 2f
                    val near = if (rtl) -step else size.width
                    val far = if (rtl) -2 * step else size.width + step
                    drawRect(PixelBuddyColors.Text, Offset(near, midY - 1.5f * step), size.copy(step, 3 * step))
                    drawRect(PixelBuddyColors.Text, Offset(far, midY - step / 2f), size.copy(step, step))
                }.background(PixelBuddyColors.Navy, shape)
                .border(4.dp, PixelBuddyColors.Text, shape),
    ) {
        // As big as at the normal font size, whatever text size and font scale (#157): the bubble is a magnifier of
        // a fixed size, and a scaled letter spilled over its border at the largest font.
        val letter = PixelText.style(BUBBLE_LETTER_SP / density.fontScale, PixelBuddyTheme.style.accent, scaled = false)
        BasicText(key, style = letter)
    }
}

/** The letters' size without a setting: Medium, like in the settings. */
val DEFAULT_LETTER_SP: Float = RailSize.Medium.sp

/**
 * As small as the letters get where the block doesn't fit, as on a phone held sideways: Small, the size the old rail
 * had, crowded there but readable. Smaller only if asked for.
 */
val MIN_LETTER_SP: Float = RailSize.Small.sp

private val BubbleSize = 64.dp
private const val BUBBLE_LETTER_SP = 36f
private val BubbleGap = 12.dp

/** The bend at the finger at most, as it moves left of the rail; on the rail it is the chosen distance (#386). */
private val MaxBend = HomeLook.RAIL_DISTANCE.last.dp
private val BendStep = 2.dp

/** The dark plate behind section labels and the rail's selected letter, readable on any sky (#153). */
val SectionPlate: Color = PixelBuddyColors.Shadow.copy(alpha = 0.85f)

/** A square plate as tall as the letter's cell, a little wider, in its middle; for the selected letter (#153). */
private fun DrawScope.drawPlate() {
    val width = minOf(size.width, size.height + PLATE_EXTRA_WIDTH.toPx())
    drawRect(SectionPlate, topLeft = Offset((size.width - width) / 2f, 0f), size = Size(width, size.height))
}

private val PLATE_EXTRA_WIDTH = 4.dp

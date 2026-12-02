package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaAction
import io.github.nobuddyorg.pixelbuddy.core.data.media.NowPlaying
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The album art in the media row, for tests: it has no text of its own. */
internal const val MEDIA_ART_TAG = "media-art"

/**
 * What is playing (#25), below the info line: pixelated [art], title, artist and the controls. Skip buttons only
 * when the player offers them.
 *
 * Swiped aside, either way, it goes at once and [onHide] hides it until something new plays (#103); the music isn't
 * touched. It follows the finger and springs back if let go too early or flicked back (see [MediaSwipe]). Only
 * sideways: swipes up and down on it still reach home (search, shade). TalkBack has "Hide" for it. A long press
 * beside the buttons [onLongClick]: its settings (#105), instead of home's long press.
 */
@Composable
internal fun MediaRow(
    nowPlaying: NowPlaying,
    art: ImageBitmap?,
    onAction: (MediaAction) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val description =
        listOf(nowPlaying.title, nowPlaying.artist).filter { it.isNotBlank() }.joinToString(", ")
    val hideLabel = stringResource(R.string.home_media_hide)
    val settingsLabel = stringResource(R.string.home_open_its_settings)
    val longClick by rememberUpdatedState(onLongClick)
    val haptics = LocalHapticFeedback.current
    // Gone in the same frame, without waiting for the data to follow; anything new shows again.
    var hidden by remember(nowPlaying) { mutableStateOf(false) }
    val hide by rememberUpdatedState {
        hidden = true
        onHide()
    }
    // How far the row is pulled aside, px.
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    if (hidden) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                // Outside the layer: the touch area stays put while the row moves with the finger.
                .swipeAside(offset, scope) { hide() }
                .then(
                    if (onLongClick != null) {
                        Modifier.longPress {
                            // Felt like the long press on the clock, the weather, the next event and the apps
                            // (combinedClickable's own), which this detector doesn't give by itself.
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            longClick?.invoke()
                        }
                    } else {
                        Modifier
                    },
                ).graphicsLayer {
                    translationX = offset.value
                    alpha = MediaSwipe.alpha(offset.value, size.width)
                },
    ) {
        Box(Modifier.size(ArtSize)) {
            art?.let {
                Image(
                    it,
                    contentDescription = null,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(ArtSize).testTag(MEDIA_ART_TAG),
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    customActions =
                        listOf(
                            CustomAccessibilityAction(hideLabel) {
                                hide()
                                true
                            },
                        )
                    if (onLongClick != null) {
                        onLongClick(label = settingsLabel) {
                            onLongClick()
                            true
                        }
                    }
                },
        ) {
            BasicText(
                nowPlaying.title,
                style = PixelText.small.copy(color = PixelBuddyTheme.style.text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (nowPlaying.artist.isNotBlank()) {
                BasicText(nowPlaying.artist, style = PixelText.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (nowPlaying.canSkipPrevious) {
            ControlButton(PREVIOUS, stringResource(R.string.home_media_previous)) { onAction(MediaAction.Previous) }
        }
        ControlButton(
            if (nowPlaying.playing) PAUSE else PLAY,
            stringResource(if (nowPlaying.playing) R.string.home_media_pause else R.string.home_media_play),
        ) { onAction(MediaAction.PlayPause) }
        if (nowPlaying.canSkipNext) {
            ControlButton(NEXT, stringResource(R.string.home_media_next)) { onAction(MediaAction.Next) }
        }
    }
}

/**
 * Drags the row sideways with the finger, [offset] in px. Let go when [MediaSwipe.hides], it calls [onHide] and is
 * back in place for whatever shows next; otherwise it springs back. Locked to sideways, so a swipe up or down is
 * left to home. The tracker gets the down and the up too, as on home (#87).
 */
private fun Modifier.swipeAside(
    offset: Animatable<Float, AnimationVector1D>,
    scope: CoroutineScope,
    onHide: () -> Unit,
): Modifier =
    pointerInput(offset) {
        val tracker = VelocityTracker()
        val minVelocity = SwipeVelocity.toPx()
        detectDragGestures(
            orientationLock = Orientation.Horizontal,
            onDragStart = { down, _, _ ->
                tracker.resetTracking()
                tracker.addPointerInputChange(down)
            },
            onDragEnd = { up ->
                tracker.addPointerInputChange(up)
                val velocity = tracker.calculateVelocity()
                if (MediaSwipe.hides(offset.value, velocity, size.width.toFloat(), minVelocity)) {
                    onHide()
                    scope.launch { offset.snapTo(0f) }
                } else {
                    scope.launch { offset.animateTo(0f) }
                }
            },
            onDragCancel = { scope.launch { offset.animateTo(0f) } },
        ) { change, dragAmount ->
            change.consume()
            tracker.addPointerInputChange(change)
            // In the same frame as the finger, not one behind (#87).
            scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.snapTo(offset.value + dragAmount.x) }
        }
    }

/**
 * [onLongPress] on a long press that isn't on a button (they take their touches first). The press is taken, so home's
 * own long press (the settings) doesn't fire as well, and so is a tap. Drags still reach the swipe aside and home's
 * swipes up and down, which don't wait for an untaken press.
 */
private fun Modifier.longPress(onLongPress: () -> Unit): Modifier =
    pointerInput(Unit) {
        detectTapGestures(
            // Any press handler takes the press.
            onPress = {},
            onLongPress = { onLongPress() },
        )
    }

/** The media row's swipe aside (#103). Pure, so it is tested without drawing. */
internal object MediaSwipe {
    /** A swipe let go past this share of the row's width hides it. */
    const val THRESHOLD = 1f / 3

    /**
     * Whether a swipe let go at [offset] (px, right positive) with [velocity] (px/s) hides the row: past the
     * [THRESHOLD] of the row's [width] either way, or flicked quicker than [minVelocity] the way it was dragged and
     * more sideways than up or down. A third of the width, so a slip of the finger doesn't hide it until the next
     * track. Flicked back that quick, it never hides, however far out: the finger changed its mind, as with a
     * notification.
     */
    fun hides(
        offset: Float,
        velocity: Velocity,
        width: Float,
        minVelocity: Float,
    ): Boolean {
        val quick = abs(velocity.x) > minVelocity
        val outward = offset * velocity.x > 0f
        val flungBack = quick && offset * velocity.x < 0f
        val flicked = quick && outward && abs(velocity.x) > abs(velocity.y)
        return !flungBack && (abs(offset) > width * THRESHOLD || flicked)
    }

    /** The row fades as it moves aside: half gone at the threshold, so letting go there looks like what it does. */
    fun alpha(
        offset: Float,
        width: Float,
    ): Float = if (width <= 0f) 1f else (1f - abs(offset) / (2 * THRESHOLD * width)).coerceIn(0f, 1f)
}

/** A control drawn as pixel art from [glyph] (rows of '#'), so it matches the font and never becomes an emoji. */
@Composable
private fun ControlButton(
    glyph: List<String>,
    label: String,
    onClick: () -> Unit,
) {
    val accent = PixelBuddyTheme.style.accent
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
    ) {
        Canvas(Modifier.size(GlyphPixel * glyph.first().length, GlyphPixel * glyph.size)) {
            // Whole screen pixels, so no seams show between the glyph's pixels.
            val pixel = GlyphPixel.toPx().roundToInt().toFloat()
            for (shadow in listOf(true, false)) {
                val shift = if (shadow) (pixel / 2).roundToInt().toFloat() else 0f
                glyph.forEachIndexed { y, row ->
                    row.forEachIndexed { x, c ->
                        if (c == '#') {
                            drawRect(
                                color = if (shadow) PixelBuddyColors.Shadow else accent,
                                topLeft = Offset(x * pixel + shift, y * pixel + shift),
                                size = Size(pixel, pixel),
                            )
                        }
                    }
                }
            }
        }
    }
}

private val ArtSize = 40.dp
private val GlyphPixel = 2.dp

private val PLAY =
    listOf(
        "#....",
        "##...",
        "###..",
        "####.",
        "#####",
        "####.",
        "###..",
        "##...",
        "#....",
    )
private val PAUSE =
    listOf(
        "##.##",
        "##.##",
        "##.##",
        "##.##",
        "##.##",
        "##.##",
        "##.##",
        "##.##",
        "##.##",
    )
private val NEXT =
    listOf(
        "#.....#",
        "##....#",
        "###...#",
        "####..#",
        "#####.#",
        "####..#",
        "###...#",
        "##....#",
        "#.....#",
    )
private val PREVIOUS = NEXT.map { it.reversed() }

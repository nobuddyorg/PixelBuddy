package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaAction
import io.github.nobuddyorg.pixelbuddy.core.data.media.NowPlaying
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MediaLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MediaGlyph
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MediaGlyphs
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The album art in the media row, for tests: it has no text of its own. */
internal const val MEDIA_ART_TAG = "media-art"

/**
 * What is playing (#25), below the info line: pixelated [art], title, artist and the controls. Skip buttons only
 * when the player offers them.
 *
 * Swiped aside, either way, it goes at once and [onHide] hides it until something new plays (#103); the music isn't
 * touched. It follows the finger and springs back if let go too early or flicked back (see [MediaSwipe]). Only
 * sideways: swipes up and down on it still reach home (search, shade). TalkBack has "Hide" for it. A long press
 * beside the buttons [onLongClick]: its settings (#105), instead of home's long press. Sizes and the space above and
 * below as the [look] has them, both as they show: from the text of the header line above, to [below]. The buttons'
 * touch targets reach past the row, above and below, without taking space.
 *
 * [below] is what shows as empty under the row but belongs to what follows: null for another line of the header (its
 * text in a 48 dp touch target), or the space down to the first favorite's icon ([HomeLayout.aboveFirstIcon]).
 */
@Composable
internal fun MediaRow(
    nowPlaying: NowPlaying,
    art: ImageBitmap?,
    onAction: (MediaAction) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    look: MediaLook = MediaLook(),
    below: Dp? = null,
) {
    val artSize = look.art.dp
    val lineSpace = headerLineSpace()
    val buttonHeight = look.button.dp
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
                .spaced(
                    top = look.gapTop.dp - lineSpace.belowText,
                    bottom = look.gapBottom.dp - (below ?: lineSpace.aboveText),
                )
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
        // Without a cover its place stays, but takes no height: the row is as tall as what shows.
        Box(Modifier.width(artSize).then(if (art != null) Modifier.height(artSize) else Modifier)) {
            art?.let {
                Image(
                    it,
                    contentDescription = null,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.size(artSize).clip(PixelShapes.small).testTag(MEDIA_ART_TAG),
                )
            }
        }
        val style = PixelBuddyTheme.style
        val textStyle = look.text?.let { sp -> style.copy(textScale = sp / HomeLook.SMALL_SP) } ?: style
        PixelBuddyTheme(textStyle) {
            // Two lines are taller than a small cover, mostly with the space in their lines: the cover sets the row's
            // height, so the space above and below counts from it.
            MediaText(
                nowPlaying,
                description,
                hideLabel,
                settingsLabel,
                hide,
                onLongClick,
                Modifier.then(if (art != null) Modifier.tallAs(artSize) else Modifier),
            )
        }
        if (nowPlaying.canSkipPrevious) {
            ControlButton(MediaGlyphs.PREVIOUS, buttonHeight, stringResource(R.string.home_media_previous)) {
                onAction(MediaAction.Previous)
            }
        }
        ControlButton(
            if (nowPlaying.playing) MediaGlyphs.PAUSE else MediaGlyphs.PLAY,
            buttonHeight,
            stringResource(if (nowPlaying.playing) R.string.home_media_pause else R.string.home_media_play),
        ) { onAction(MediaAction.PlayPause) }
        if (nowPlaying.canSkipNext) {
            ControlButton(MediaGlyphs.NEXT, buttonHeight, stringResource(R.string.home_media_next)) {
                onAction(MediaAction.Next)
            }
        }
    }
}

/** Where a line of the header shows its text in its 48 dp touch target, centred: the empty space above and below it. */
private class LineSpace(
    val aboveText: Dp,
    val belowText: Dp,
)

/** For a line of [PixelText.small], like the date's: below the text counts from the letters' baseline. */
@Composable
private fun headerLineSpace(): LineSpace {
    val small = PixelText.small
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(small, density) {
        val line = measurer.measure("Ag", small)
        with(density) {
            val around = ((48.dp - line.size.height.toDp()) / 2).coerceAtLeast(0.dp)
            LineSpace(aboveText = around, belowText = around + (line.size.height - line.lastBaseline).toDp())
        }
    }
}

/**
 * [top] above and [bottom] below, like padding; below 0 it takes space instead, so what is around comes closer, even
 * over the row's edges.
 */
private fun Modifier.spaced(
    top: Dp,
    bottom: Dp,
): Modifier =
    layout { measurable, constraints ->
        val topPx = top.roundToPx()
        val bottomPx = bottom.roundToPx()
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        val height = (placeable.height + topPx + bottomPx).coerceAtLeast(0)
        layout(placeable.width, constraints.constrainHeight(height)) { placeable.place(0, topPx) }
    }

/**
 * Takes at most [height] in the row, centred on what it measures: a touch target that reaches past the row's edges,
 * or text lines whose own space does.
 */
private fun Modifier.tallAs(height: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        val shown = minOf(placeable.height, height.roundToPx())
        layout(placeable.width, shown) { placeable.place(0, (shown - placeable.height) / 2) }
    }

/** Title and artist, one node for TalkBack with "Hide" and, given [onLongClick], the settings. */
@Composable
private fun RowScope.MediaText(
    nowPlaying: NowPlaying,
    description: String,
    hideLabel: String,
    settingsLabel: String,
    hide: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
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

/**
 * A control drawn as pixel art from [glyph] (see [MediaGlyphs]), [height] high; the touch target is at least 48 dp
 * and grows with it.
 */
@Composable
private fun ControlButton(
    glyph: List<String>,
    height: Dp,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .tallAs(height)
                .size(maxOf(48.dp, height + 12.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
    ) {
        MediaGlyph(glyph, height)
    }
}

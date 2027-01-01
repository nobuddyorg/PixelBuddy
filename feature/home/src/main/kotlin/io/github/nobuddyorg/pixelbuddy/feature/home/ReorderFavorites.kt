package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeFavorite
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText

/** The list order after moving the entry at [from] one place [by] (−1 up, +1 down), clamped to the list. */
internal fun <T> List<T>.moved(
    from: Int,
    by: Int,
): List<T> {
    val to = (from + by).coerceIn(0, lastIndex)
    if (from !in indices || to == from) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

/**
 * The favorites while they are being reordered (#69): each row has a grip; dragging it moves the app, the shortcut
 * (#265) or the group, the others make room. [onMove] gets the favorite and how many places it moved when the finger lifts. TalkBack
 * moves one with the grip's actions instead.
 */
@Composable
internal fun ReorderFavorites(
    favorites: List<HomeFavorite>,
    icon: @Composable (HomeFavorite) -> Unit,
    onMove: (HomeFavorite, Int) -> Unit,
    modifier: Modifier = Modifier,
    /** The favorites' margins and gaps (#110), so they stay where they were. */
    layout: HomeLayout = HomeLayout(),
) {
    // The order shown while dragging; stored when the finger lifts. One state for the whole session: a grip's gesture
    // keeps the state it started with, so a new one per stored order left a second drag of a row writing into the
    // old one (#232).
    var order by remember { mutableStateOf(favorites) }
    var dragged by remember { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()

    /**
     * Shows [new] without scrolling: a lazy list keeps its first visible row, found by its key, at the top, so a list
     * longer than the screen would follow a row that moves from or to there, away from the finger. It only scrolls as
     * far as the row that moved to [to] needs to be in sight: out of it, the row and its drag would end.
     */
    fun show(
        new: List<HomeFavorite>,
        to: Int? = null,
    ) {
        if (new == order) return
        val scroll = if (to == null) 0 else list.scrollToShow(to)
        list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset + scroll)
        order = new
    }
    // A new stored order (after a drop, or from elsewhere) shows unless a row is lifted; after a drop it is the one
    // already shown.
    LaunchedEffect(favorites) { if (dragged == null) show(favorites) }
    var start by remember { mutableIntStateOf(0) }
    val offset = remember { mutableFloatStateOf(0f) }
    val move by rememberUpdatedState(onMove)

    fun finish() {
        val key = dragged ?: return
        val end = order.indexOfFirst { it.id == key }
        val app = order.getOrNull(end)
        if (app != null && end != start) move(app, end - start)
        dragged = null
        offset.floatValue = 0f
    }

    val upLabel = stringResource(R.string.home_menu_move_up)
    val downLabel = stringResource(R.string.home_menu_move_down)
    LazyColumn(
        state = list,
        contentPadding = PaddingValues(start = layout.sideMargin, end = 8.dp, top = ListTop, bottom = 8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        itemsIndexed(order, key = { _, app -> "reorder/" + app.id }) { index, app ->
            var rowHeight by remember { mutableIntStateOf(1) }
            val lifted = app.id == dragged
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(layout.iconGap),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .onSizeChanged { rowHeight = it.height }
                        .zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer { translationY = if (lifted) offset.floatValue else 0f }
                        .then(
                            if (lifted) {
                                Modifier.background(
                                    PixelBuddyTheme.style.accent.copy(alpha = LIFTED_ALPHA),
                                    PixelShapes.small,
                                )
                            } else {
                                Modifier
                            },
                        ).padding(vertical = layout.rowGap / 2),
            ) {
                icon(app)
                val label = app.shownLabel()
                // On one line, ending in "…" if it is too long, as in the other rows (#114).
                BasicText(
                    label,
                    style = PixelText.body,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val grip = stringResource(R.string.home_reorder_grip, label)
                Grip(
                    Modifier
                        .clearAndSetSemantics {
                            contentDescription = grip
                            customActions =
                                listOfNotNull(
                                    CustomAccessibilityAction(upLabel) {
                                        show(order.moved(index, -1), to = index - 1)
                                        move(app, -1)
                                        true
                                    }.takeIf { index > 0 },
                                    CustomAccessibilityAction(downLabel) {
                                        show(order.moved(index, 1), to = index + 1)
                                        move(app, 1)
                                        true
                                    }.takeIf { index < order.lastIndex },
                                )
                        }
                        // Keyed by the row's favorite, which a drag only moves: as rows swap under the finger, the
                        // row and its detector stay, and the drag goes on past several of them (#295).
                        .pointerInput(app.id) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dragged = app.id
                                    start = order.indexOfFirst { it.id == app.id }
                                    offset.floatValue = 0f
                                },
                                onDragEnd = { finish() },
                                onDragCancel = { finish() },
                                onVerticalDrag = { change, dy ->
                                    change.consume()
                                    offset.floatValue += dy
                                    val at = order.indexOfFirst { it.id == app.id }
                                    val half = rowHeight / 2f
                                    // Past half a row the app swaps places with its neighbour.
                                    if (offset.floatValue > half && at < order.lastIndex) {
                                        show(order.moved(at, 1), to = at + 1)
                                        offset.floatValue -= rowHeight
                                    } else if (offset.floatValue < -half && at > 0) {
                                        show(order.moved(at, -1), to = at - 1)
                                        offset.floatValue += rowHeight
                                    }
                                },
                            )
                        },
                )
            }
        }
    }
}

/** How far the list has to scroll, px, to show all of the row at [index]; every row is as high, with its one line. */
private fun LazyListState.scrollToShow(index: Int): Int {
    val height = layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return 0
    val above = (index - firstVisibleItemIndex) * height - firstVisibleItemScrollOffset
    val below = above + height - (layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding)
    return if (above < 0) above else below.coerceAtLeast(0)
}

/** Three pixel bars to grab, in a 48 dp touch target. */
@Composable
private fun Grip(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(48.dp)
            .drawBehind {
                val bar = 4.dp.toPx()
                val width = 24.dp.toPx()
                val left = (size.width - width) / 2f
                val top = (size.height - 5 * bar) / 2f
                for (i in 0 until 3) {
                    drawRect(
                        PixelBuddyColors.Text,
                        topLeft = Offset(left, top + 2 * i * bar),
                        size = Size(width, bar),
                    )
                }
            },
    )
}

private const val LIFTED_ALPHA = 0.16f

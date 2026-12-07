package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp

/**
 * Where a line of the header shows its letters: in a 48 dp touch target, the line of text centred in it. The space
 * set around the header's parts counts from what shows, so these are the empty parts above and below the letters.
 */
class LineSpace(
    /** From the touch target's top to the top of a capital letter. */
    val aboveLetters: Dp,
    /** From the letters' baseline to the touch target's bottom. */
    val belowLetters: Dp,
)

/** [LineSpace] for a line of [style], like the date's. */
@Composable
fun headerLineSpace(style: TextStyle): LineSpace {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(style, density) {
        val line = measurer.measure("H", style)
        // The capital's outline; nothing to measure (a font without outlines) counts from the line's top.
        val ink = line.getPathForRange(0, 1).getBounds()
        val capTop = if (ink.isEmpty) 0f else ink.top.coerceIn(0f, line.lastBaseline)
        with(density) {
            val around = ((48.dp - line.size.height.toDp()) / 2).coerceAtLeast(0.dp)
            LineSpace(
                aboveLetters = around + capTop.toDp(),
                belowLetters = around + (line.size.height - line.lastBaseline).toDp(),
            )
        }
    }
}

/**
 * [top] above and [bottom] below, like padding; below 0 it takes space instead, so what is around comes closer, even
 * over the edges of what it holds. Taking more than all its height, it can't be shorter than nothing: given [end], it
 * says there where it would have ended, above its top, for a parent that can end there instead ([endAt]).
 */
fun Modifier.spaced(
    top: Dp,
    bottom: Dp = 0.dp,
    end: HorizontalAlignmentLine? = null,
): Modifier =
    layout { measurable, constraints ->
        val topPx = top.roundToPx()
        val bottomPx = bottom.roundToPx()
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        val wanted = placeable.height + topPx + bottomPx
        val lines: Map<AlignmentLine, Int> = if (end != null && wanted < 0) mapOf(end to wanted) else emptyMap()
        layout(placeable.width, constraints.constrainHeight(wanted.coerceAtLeast(0)), lines) {
            placeable.place(0, topPx)
        }
    }

/** Ends where a child said it would ([spaced] with this [end]), if that is above its own end. */
fun Modifier.endAt(end: HorizontalAlignmentLine): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val at = placeable[end]
        val height = if (at == AlignmentLine.Unspecified) placeable.height else at.coerceIn(0, placeable.height)
        layout(placeable.width, constraints.constrainHeight(height)) { placeable.place(0, 0) }
    }

package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.constrainHeight

/**
 * Where a line of the header ends that takes more space than it has height ([spaced][io.github.nobuddyorg.pixelbuddy
 * .core.designsystem.spaced] with this line): above its top, so what follows comes up over it. Only [HeaderLines]
 * reads it.
 */
internal val LineEnd = HorizontalAlignmentLine { a, b -> minOf(a, b) }

/**
 * The clock and the lines under it, one under the other like a column, each as tall as it says: a line whose space
 * takes more than its height ([LineEnd]) pulls what follows up by that much, over its own touch target and the one
 * above it. If they end above their top, they say so ([HeaderEnd]), so the header ends there too.
 */
@Composable
internal fun HeaderLines(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable () -> Unit,
) = Layout(content, modifier) { measurables, constraints ->
    val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
    var y = 0
    val tops =
        placeables.map { placeable ->
            val top = y
            val end = placeable[LineEnd]
            y += if (end == AlignmentLine.Unspecified) placeable.height else end
            top
        }
    val width =
        if (constraints.hasBoundedWidth) constraints.maxWidth else placeables.maxOfOrNull { it.width } ?: 0
    val lines: Map<AlignmentLine, Int> = if (y < 0) mapOf(HeaderEnd to y) else emptyMap()
    layout(width, constraints.constrainHeight(y.coerceAtLeast(0)), lines) {
        placeables.forEachIndexed { i, placeable ->
            placeable.place(horizontalAlignment.align(placeable.width, width, layoutDirection), tops[i])
        }
    }
}

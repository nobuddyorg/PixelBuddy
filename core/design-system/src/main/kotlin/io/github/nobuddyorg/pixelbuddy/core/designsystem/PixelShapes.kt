package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The corners of PixelBuddy's frames: square in the pixel look, round with [PixelBuddyStyle.roundCorners] (Clean,
 * or chosen on its own). A frame's border, background and hard shadow take the same shape, so they stay in line.
 */
object PixelShapes {
    /** Menus, dialogs, bubbles, fields and previews. */
    val large: Shape
        @Composable @ReadOnlyComposable
        get() = if (PixelBuddyTheme.style.roundCorners) Large else RectangleShape

    /** Buttons, chips, swatches, rows lifted or marked, plates of symbols. */
    val small: Shape
        @Composable @ReadOnlyComposable
        get() = if (PixelBuddyTheme.style.roundCorners) Small else RectangleShape

    /** Dots: round as a whole. */
    val dot: Shape
        @Composable @ReadOnlyComposable
        get() = if (PixelBuddyTheme.style.roundCorners) CircleShape else RectangleShape

    private val Large = RoundedCornerShape(16.dp)
    private val Small = RoundedCornerShape(8.dp)
}

/** A hard [color] shadow [offset] to the bottom right, in [shape], behind a frame of the same shape. */
fun Modifier.hardShadow(
    shape: Shape,
    color: Color,
    offset: Dp,
): Modifier =
    drawBehind {
        val shift = offset.toPx()
        translate(shift, shift) { drawOutline(shape.createOutline(size, layoutDirection, this), color) }
    }

/** Clips to [shape] when it is round; with square corners nothing is clipped, as before there were round ones. */
fun Modifier.clipRound(shape: Shape): Modifier = if (shape == RectangleShape) this else clip(shape)

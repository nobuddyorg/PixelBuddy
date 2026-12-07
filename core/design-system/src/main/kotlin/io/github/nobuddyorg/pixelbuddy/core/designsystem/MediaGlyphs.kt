package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/** The media controls' symbols (#25) as rows of '#', so they match the pixel font and never become an emoji. */
object MediaGlyphs {
    /** How many pixels high every symbol is. */
    const val HEIGHT: Int = 9

    val PLAY: List<String> =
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
    val PAUSE: List<String> = List(HEIGHT) { "##.##" }
    val NEXT: List<String> =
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
    val PREVIOUS: List<String> = NEXT.map { it.reversed() }
}

/**
 * [glyph] (rows of '#', see [MediaGlyphs]) [height] high, in the accent colour with the drop shadow. Its pixels are
 * whole screen pixels, so no seams show between them.
 */
@Composable
fun MediaGlyph(
    glyph: List<String>,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val accent = PixelBuddyTheme.style.accent
    val cell = height / glyph.size
    Canvas(modifier.size(cell * glyph.first().length, height)) {
        val pixel =
            cell
                .toPx()
                .roundToInt()
                .coerceAtLeast(1)
                .toFloat()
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

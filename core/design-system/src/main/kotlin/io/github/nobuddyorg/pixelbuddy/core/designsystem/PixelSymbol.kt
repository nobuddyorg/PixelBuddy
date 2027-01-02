package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A small pixel picture of [rows] (`X` for a pixel, e.g. 8 × 8) in the accent colour on a dark plate with an accent
 * frame, [size] wide and high: for what has no icon of its own, like the search's settings pages and contacts, or an
 * app group (#91) on home and in the settings.
 */
@Composable
fun PixelSymbol(
    rows: List<String>,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val accent = PixelBuddyTheme.style.accent
    Box(
        modifier
            .size(size)
            .background(PixelBuddyColors.Navy, PixelShapes.small)
            .border(2.dp, accent, PixelShapes.small)
            .drawBehind {
                val cell = this.size.width / (rows.size + 4)
                rows.forEachIndexed { y, row ->
                    row.forEachIndexed { x, c ->
                        if (c == 'X') {
                            drawRect(accent, Offset((x + 2) * cell, (y + 2) * cell), Size(cell, cell))
                        }
                    }
                }
            },
    )
}

/** Only the pixels of such a picture, in [color] on whatever is below, [size] wide and high (#382). */
@Composable
fun PixelPicture(
    rows: List<String>,
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.size(size).drawBehind {
            // On whole screen pixels, so no seams show between them.
            fun edge(cell: Int) = (cell * this.size.width / rows.size).roundToInt().toFloat()
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, c ->
                    val at = Offset(edge(x), edge(y))
                    if (c == 'X') drawRect(color, at, Size(edge(x + 1) - at.x, edge(y + 1) - at.y))
                }
            }
        },
    )
}

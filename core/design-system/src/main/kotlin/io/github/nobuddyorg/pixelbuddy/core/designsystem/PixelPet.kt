package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * The pet's colours (#94): its [body] and [shade] come from the colour chosen for it; the [outline], the [eye] and the
 * [light] of the eyes' shine, the "z" and the bolt are the same for all, dark and light like home's text and its
 * shadow, so it shows on every sky.
 */
@Immutable
data class PetColors(
    val body: Color,
    val shade: Color,
    val outline: Color = PixelBuddyColors.Shadow,
    val eye: Color = PixelBuddyColors.Shadow,
    val light: Color = PixelBuddyColors.Text,
)

/** The pet's size on home and in the settings' preview: its pixels are whole physical pixels, so it is at most this. */
val PetSize: Dp = 48.dp

/**
 * The pet (#94) as [PetSprites] draws it, in whole physical pixels and at most [size] wide and high. [frame] is read
 * while drawing only, in a layer of its own: a new frame redraws these few pixels and recomposes nothing. Only a
 * picture: TalkBack learns what it is from the caller.
 */
@Composable
fun PixelPet(
    frame: () -> PetFrame,
    colors: PetColors,
    modifier: Modifier = Modifier,
    size: Dp = PetSize,
) {
    val density = LocalDensity.current
    val cell = max(1, (with(density) { size.toPx() } / PetSprites.SIZE).toInt())
    Spacer(
        modifier
            .size(with(density) { (cell * PetSprites.SIZE).toDp() })
            .graphicsLayer {}
            .drawWithCache {
                // Each frame's pixels as runs of one colour along a row, worked out once it first shows.
                val runs = HashMap<PetFrame, List<PetRun>>()
                val pixel = cell.toFloat()
                onDrawBehind {
                    val shown = frame()
                    runs.getOrPut(shown) { petRuns(PetSprites.rows(shown), colors) }.forEach { run ->
                        drawRect(run.color, Offset(run.x * pixel, run.y * pixel), Size(run.length * pixel, pixel))
                    }
                }
            },
    )
}

/** [length] pixels of [color] from column [x] in row [y]. */
private class PetRun(
    val color: Color,
    val x: Int,
    val y: Int,
    val length: Int,
)

private fun petRuns(
    rows: List<String>,
    colors: PetColors,
): List<PetRun> =
    buildList {
        rows.forEachIndexed { y, row ->
            var x = 0
            while (x < row.length) {
                val c = row[x]
                var end = x + 1
                while (end < row.length && row[end] == c) end++
                colors.of(c)?.let { add(PetRun(it, x, y, end - x)) }
                x = end
            }
        }
    }

private fun PetColors.of(pixel: Char): Color? =
    when (pixel) {
        'o' -> outline
        'b' -> body
        's' -> shade
        'e' -> eye
        'w', 'z' -> light
        else -> null
    }

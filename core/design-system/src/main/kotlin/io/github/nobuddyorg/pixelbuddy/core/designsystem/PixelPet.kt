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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * The pet's colours (#94): its [body] and [shade] come from the colour chosen for it; the [outline], the [eye] and the
 * [light] of the eyes' shine, the "z" and the bolt are the same for all, dark and light like home's text and its
 * shadow, so it shows on every sky. So is the [treat]: the meat of the drumstick it is fed, the band of its ball and
 * its shampoo, and the [water] it is washed with.
 */
@Immutable
data class PetColors(
    val body: Color,
    val shade: Color,
    val outline: Color = PixelBuddyColors.Shadow,
    val eye: Color = PixelBuddyColors.Shadow,
    val light: Color = PixelBuddyColors.Text,
    val treat: Color = PixelBuddyColors.Dusk,
    val water: Color = PetWater,
    /** The soil it buries an acorn in, and the heart that pops up in a play ([PetPlays]). */
    val soil: Color = PetSoil,
    val heart: Color = PixelBuddyColors.HpLow,
) {
    /** A skin's [body] and [shade] colours as ARGB, as the settings store them (#181). */
    constructor(body: Int, shade: Int) : this(Color(body), Color(shade))
}

/** The water the pet is washed with: a light blue that shows on the night sky and on the orange one. */
private val PetWater = Color(0xFF6EC6FF)

/** A warm brown soil, outlined like the pet. */
private val PetSoil = Color(0xFF9A6A42)

/** The pet's size on home and in the settings' preview: its pixels are whole physical pixels, so it is at most this. */
val PetSize: Dp = 48.dp

/** How many physical pixels one of the pet's pixels is, drawn at most [size] wide: a whole number, at least one. */
fun Density.petPixel(size: Dp = PetSize): Int = max(1, (size.toPx() / PetSprites.SIZE).toInt())

/**
 * The pet (#94) as [PetSprites] draws it, of the kind [look] (#323), in whole physical pixels and at most [size] wide
 * and high. [frame] is read while drawing only, in a layer of its own: a new frame redraws these few pixels and
 * recomposes nothing. So is [mirrored]: then it faces left, turned about the middle of the critter, so it stays where
 * it stands and only its tail swaps sides. [props] are the things a care brings, a ball or a brush, drawn over it
 * where each is (at its mouth and on its head wherever those are on its kind, [PetSprites.propDrop]); they turn
 * around with it and may lie outside its picture, which takes no room for them. So does the [find] it plays with
 * ([PetPlays]), in its own colours, under the props. Only a picture: TalkBack learns what it is from the caller.
 */
@Composable
fun PixelPet(
    frame: () -> PetFrame,
    colors: PetColors,
    modifier: Modifier = Modifier,
    size: Dp = PetSize,
    mirrored: () -> Boolean = { false },
    props: () -> List<PetPropAt> = { emptyList() },
    look: PetLook = PetLook.Critter,
    find: () -> PetFindAt? = { null },
) {
    val density = LocalDensity.current
    val cell = density.petPixel(size)
    Spacer(
        modifier
            .size(with(density) { (cell * PetSprites.SIZE).toDp() })
            .graphicsLayer {}
            .drawWithCache {
                // Each frame's pixels as runs of one colour along a row, worked out once it first shows.
                val runs = HashMap<PetFrame, List<PetRun>>()
                val propRuns = HashMap<PetProp, List<PetRun>>()
                val findRuns = HashMap<Pair<FindLook, Int>, List<PetRun>>()
                val pixel = cell.toFloat()
                onDrawBehind {
                    val shown = frame()
                    val flip = if (mirrored()) -1f else 1f
                    scale(flip, 1f, pivot = Offset(CRITTER_MIDDLE * pixel, 0f)) {
                        runs.getOrPut(shown) { petRuns(PetSprites.rows(look, shown), colors) }.forEach { run ->
                            drawRect(run.color, Offset(run.x * pixel, run.y * pixel), Size(run.length * pixel, pixel))
                        }
                        find()?.let { at ->
                            // Sunk into the ground, the rows below it are hidden.
                            val y = at.y + at.sunk + PetSprites.findDrop(look, shown, at)
                            val shownRows = FindSprites.SIZE - at.sunk
                            val turned = at.look to at.turn.mod(4)
                            findRuns.getOrPut(turned) { findRuns(at.look, at.turn) }.forEach { run ->
                                if (run.y < shownRows) {
                                    drawRect(
                                        run.color,
                                        Offset((at.x + run.x) * pixel, (y + run.y) * pixel),
                                        Size(run.length * pixel, pixel),
                                    )
                                }
                            }
                        }
                        props().forEach { at ->
                            val y = at.y + PetSprites.propDrop(look, shown, at)
                            propRuns.getOrPut(at.prop) { petRuns(PetSprites.rows(at.prop), colors) }.forEach { run ->
                                drawRect(
                                    run.color,
                                    Offset((at.x + run.x) * pixel, (y + run.y) * pixel),
                                    Size(run.length * pixel, pixel),
                                )
                            }
                        }
                    }
                }
            },
    )
}

/** The middle of the critter, between its columns 1 and 12, which a mirrored pet turns about; every kind's too. */
private const val CRITTER_MIDDLE = 7f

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

/** [look]'s picture turned [quarters] quarter turns, in its own colours. */
private fun findRuns(
    look: FindLook,
    quarters: Int,
): List<PetRun> =
    buildList {
        FindSprites.rows(look, quarters).forEachIndexed { y, row ->
            var x = 0
            while (x < row.length) {
                val c = row[x]
                var end = x + 1
                while (end < row.length && row[end] == c) end++
                FindSprites.color(look, c)?.let { add(PetRun(Color(it), x, y, end - x)) }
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
        'm' -> treat
        'a' -> water
        'd' -> soil
        'h' -> heart
        else -> null
    }

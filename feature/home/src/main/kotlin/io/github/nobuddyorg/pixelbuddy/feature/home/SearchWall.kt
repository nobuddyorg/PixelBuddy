package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The search's backdrop rising from the bottom behind home as [cover] goes from 0 to 1, drawn as [rise] says (#86,
 * #352): in [color], which it is all over once it covers everything, its edge lit in [accent] at full strength and a
 * short lighter trail just under it, so it reads over any sky, world or picture. Once a pull reaches the threshold,
 * the bottom glows first as home's [lead] comes in; short of it, nothing shows. Full rows are one rectangle each, columns one each: a frame draws a few hundred
 * rectangles at most, and makes nothing new.
 */
internal fun Modifier.searchWall(
    rise: SearchRise,
    cover: () -> Float,
    lead: () -> Float,
    color: Color,
    accent: Color,
): Modifier =
    drawWithCache {
        val side = BlockSize.toPx()
        val columns = ceil(size.width / side).toInt()
        val rows = ceil(size.height / side).toInt()
        val light = mix(accent, Color.White, LIGHT)
        // The smooth look's soft glows, made once per size: each frame only moves them.
        val glowHeight = GlowHeight.toPx()
        val glow = Brush.verticalGradient(listOf(accent.copy(alpha = 0f), accent), 0f, glowHeight)
        val trailHeight = TrailHeight.toPx()
        val trail = Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0f)), 0f, trailHeight)
        val wall = Wall(side, columns, rows, light, glowHeight, glow, trailHeight, trail)
        onDrawBehind {
            val p = cover().coerceIn(0f, 1f)
            leadGlow(rise, wall, accent, lead(), p)
            when {
                p <= 0f -> Unit
                p >= 1f -> drawRect(color)
                !rise.moves -> drawRect(color, alpha = p)
                rise.blocks -> blocks(rise, wall, p, color, accent)
                else -> curtain(wall, p, color, accent)
            }
        }
    }

/** What the wall draws with, for one size: made once, not each frame. */
private class Wall(
    val side: Float,
    val columns: Int,
    val rows: Int,
    val light: Color,
    val glowHeight: Float,
    val glow: Brush,
    val trailHeight: Float,
    val trail: Brush,
)

/**
 * The glow along the bottom as home's [lead] comes in at the threshold (#352). In blocks: a low flickering skyline
 * of thirds of a block, growing and changing its pattern as it comes in, then still. Smooth: a soft glow that grows
 * over a light line.
 */
private fun DrawScope.leadGlow(
    rise: SearchRise,
    wall: Wall,
    accent: Color,
    lead: Float,
    cover: Float,
) {
    val glow = SearchTransition.glow(lead, cover)
    if (glow <= 0f) return
    if (rise.blocks) {
        val third = wall.side / 3f
        val step = (lead * FLICKER_STEPS).toInt()
        for (column in 0 until wall.columns) {
            val flicker = WallSparks.flicker(column, step)
            val height = third * ceil(lead * (LEAD_LOW + flicker * LEAD_THIRDS))
            val alpha = glow * (LEAD_DIM + (1f - LEAD_DIM) * flicker)
            val top = size.height - height
            drawRect(
                accent.copy(alpha = alpha),
                topLeft = Offset(column * wall.side, top),
                size = Size(wall.side, height),
            )
            // A lighter cap, so it shows also where the sky is the accent's colour, like the default sky's orange.
            drawRect(
                wall.light.copy(alpha = alpha),
                topLeft = Offset(column * wall.side, top),
                size = Size(wall.side, third),
            )
        }
    } else {
        // Without animations it doesn't grow: it is there at its full height.
        val height = wall.glowHeight * (if (rise.moves) 0.5f + 0.5f * lead else 1f)
        translate(top = size.height - height) {
            // The brush is made for one height: scaled from the top, it fills this one.
            scale(scaleX = 1f, scaleY = height / wall.glowHeight, pivot = Offset.Zero) {
                drawRect(wall.glow, size = Size(size.width, wall.glowHeight), alpha = glow * LEAD_GLOW)
            }
        }
        drawRect(
            wall.light.copy(alpha = glow),
            topLeft = Offset(0f, size.height - EdgeLine.toPx()),
            size = Size(size.width, EdgeLine.toPx()),
        )
    }
}

/**
 * The pixel look (#352): blocks in [PixelDissolve]'s ragged skyline, each column's top block lit in the accent with a
 * lighter cap, a short trail of accent blocks below it, sparks flying up off it and, where [SearchRise.sweep],
 * scanlines just ahead of it.
 */
private fun DrawScope.blocks(
    rise: SearchRise,
    wall: Wall,
    p: Float,
    color: Color,
    accent: Color,
) {
    val side = wall.side
    val third = side / 3f
    val rows = wall.rows
    val rising = WallSparks.rising(p)
    val lit = WallSparks.lit(p)
    val body = mix(color, accent, BODY_TINT * (1f - p))
    val edge = mix(body, accent, lit)
    val cap = mix(body, wall.light, lit)
    val solid = PixelDissolve.solidRows(rows, p)
    val solidTop = size.height - solid * side
    if (solid > 0) drawRect(body, topLeft = Offset(0f, solidTop), size = Size(size.width, size.height - solidTop))
    if (rise.sweep && rising > 0f) {
        // Scanlines from a little above the highest column down into the skyline; the columns then cover their part.
        val top = size.height - PixelDissolve.touchedRows(rows, p) * side
        val gap = ScanGap.toPx()
        val line = ScanLine.toPx().coerceAtLeast(1f)
        val band = SWEEP_LINES * gap
        var y = top - band
        while (y < solidTop) {
            val fade = ((y - (top - band)) / band).coerceIn(0f, 1f)
            drawRect(accent.copy(alpha = SWEEP_ALPHA * fade * rising), Offset(0f, y), Size(size.width, line))
            y += gap
        }
    }
    val cell = Size(side, side)
    for (column in 0 until wall.columns) {
        val height = PixelDissolve.columnRows(column, rows, p)
        if (height <= 0) continue
        val x = column * side
        val top = size.height - height * side
        if (height > solid) drawRect(body, topLeft = Offset(x, top), size = Size(side, (height - solid) * side))
        for (k in 1..TRAIL.size) {
            if (height - 1 - k < 0) break
            drawRect(mix(body, accent, TRAIL[k - 1] * lit), topLeft = Offset(x, top + k * side), size = cell)
        }
        drawRect(edge, topLeft = Offset(x, top), size = cell)
        drawRect(cap, topLeft = Offset(x, top), size = Size(side, third))
    }
    if (rising <= 0f) return
    val flight = SparkRise.toPx()
    val spark = Size(third, third)
    for (i in 0 until rise.sparks) {
        val alpha = WallSparks.alpha(i, p)
        if (alpha <= 0f) continue
        val column = WallSparks.column(i, wall.columns)
        val top = size.height - PixelDissolve.columnRows(column, rows, p) * side
        // On the pixel grid: a third of a block.
        val up = floor(WallSparks.life(i, p) * flight / third) * third + third
        drawRect(
            (if (WallSparks.light(i)) wall.light else accent).copy(alpha = alpha),
            topLeft = Offset(column * side + WallSparks.third(i) * third, top - up),
            size = spark,
        )
    }
}

/**
 * The clean look (#352): a straight curtain, a soft glow above its edge and a lighter trail below, the edge itself a
 * thin bright line.
 */
private fun DrawScope.curtain(
    wall: Wall,
    p: Float,
    color: Color,
    accent: Color,
) {
    val edge = size.height * (1f - p)
    val rising = WallSparks.rising(p)
    val lit = WallSparks.lit(p)
    drawRect(
        mix(color, accent, BODY_TINT * (1f - p)),
        topLeft = Offset(0f, edge),
        size =
            Size(
                size.width,
                size.height - edge,
            ),
    )
    translate(top = edge) {
        drawRect(wall.trail, size = Size(size.width, wall.trailHeight), alpha = CURTAIN_TRAIL * lit)
    }
    translate(top = edge - wall.glowHeight) {
        drawRect(wall.glow, size = Size(size.width, wall.glowHeight), alpha = CURTAIN_GLOW * rising)
    }
    val line = EdgeLine.toPx()
    drawRect(accent.copy(alpha = lit), topLeft = Offset(0f, edge - line / 2f), size = Size(size.width, line))
    drawRect(
        wall.light.copy(alpha = rising),
        topLeft = Offset(0f, edge - line / 4f),
        size = Size(size.width, line / 2f),
    )
}

/** [a] a [fraction] of the way to [b], keeping [a]'s alpha: a tint, made without anything new. */
internal fun mix(
    a: Color,
    b: Color,
    fraction: Float,
): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha,
    )
}

private val BlockSize = 12.dp

/** How high the soft glows reach, above the curtain and along the bottom. */
private val GlowHeight = 28.dp

/** How far the lighter trail under the curtain's edge reaches. */
private val TrailHeight = 40.dp

/** The curtain's edge line, and the line along the bottom while a pull starts. */
private val EdgeLine = 3.dp

/** How high a spark flies above its column before it is gone. */
private val SparkRise = 84.dp

/** The scanlines ahead of the blocks: one this thick every [ScanGap]. */
private val ScanLine = 1.dp
private val ScanGap = 3.dp

/** How many scanlines lie above the highest column, fading out upwards. */
private const val SWEEP_LINES = 10
private const val SWEEP_ALPHA = 0.45f

/** The trail under each column's top block: how much accent each block below it gets. */
private val TRAIL = floatArrayOf(0.55f, 0.32f, 0.16f)

/** How much accent the whole wall gets while it starts to rise, none once it covers everything. */
private const val BODY_TINT = 0.12f

/** How far the top blocks' cap and the lighter sparks are towards white. */
private const val LIGHT = 0.55f

/** The glow along the bottom: how many times its pattern changes as it comes in. */
private const val FLICKER_STEPS = 24f

/** The glow along the bottom at the threshold: this many thirds of a block high, up to [LEAD_THIRDS] more. */
private const val LEAD_LOW = 2f
private const val LEAD_THIRDS = 4f

/** The dimmest column of the glow along the bottom, against the brightest. */
private const val LEAD_DIM = 0.5f

/** How strong the smooth glow along the bottom gets. */
private const val LEAD_GLOW = 0.6f

/** How strong the curtain's glow above and trail below its edge are. */
private const val CURTAIN_GLOW = 0.5f
private const val CURTAIN_TRAIL = 0.55f

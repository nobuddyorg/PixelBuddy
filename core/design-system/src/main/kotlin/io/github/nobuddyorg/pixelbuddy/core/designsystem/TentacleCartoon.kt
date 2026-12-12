package io.github.nobuddyorg.pixelbuddy.core.designsystem

import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.NEAR
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The tentacle cartoon (#305), as the zany point-and-click cartoons of the early nineties have it: a crooked little
 * town square of our own, where every house is made of rubber and caught mid-wobble.
 *
 * A row of warped houses stands along a wavy pavement: leaning, bulging, pinched and twisted, under floppy hats,
 * onion domes and sagging gables, with kinked and corkscrew chimneys, crooked windows of every size and bulging
 * doors. The town lies back behind home's list: its candy colours muted and a little lost in the sky, each shape
 * outlined only round its silhouette, in a dark shade of its own colour. Hazy little houses with crooked pitched roofs
 * stand far behind. In front lies a cobbled square with an open manhole (its lid propped on edge beside it), a
 * question-mark street lamp, a squiggly fence, a lollipop tree and a corkscrew tree; a weathervane turns on the onion
 * dome, washing hangs on a line between the first two houses and a mailbox on a spring stands in the alley below it.
 * At night the windows and the lantern are lit, and a crooked moon and stars come out.
 *
 * The star is the tentacle, the one thing in full colour: big, rubbery, coral with a pale belly and round suckers on
 * its inner side, outlined in dark coral. It comes up out of the manhole or from behind the pavement in the alleys,
 * and all its personality is in its pose. It is a surprise: most of the time it is away.
 *
 * - Still: one picture, the tentacle up out of the manhole in an S, its tip curled right round.
 * - Calm: the tentacle peeks from one spot after another, never the same one twice running: its tip looks one way
 *   and the other, it stretches up, settles, leans to look round, does a double take and ducks away, every pose
 *   blended smoothly into the next. The weathervane swings and the mailbox boings on its spring now and then.
 * - Lively: bolder peeks: it pops up stretched thin, squashes and bounces, waves, stretches up tall, curls right over
 *   and waves goodbye. The lamp sways, the washing flaps, the chimneys puff smoke rings and the far roofs drift by.
 *
 * Every picture is drawn once, and a frame only places them: the town and the still tentacle at construction, the
 * calm and the lively poses the first time the tentacle peeks that way.
 */
internal class TentacleCartoon(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    private val width = area.width
    private val height = area.height

    // ---- Rows ----

    /** The first row of the quiet bottom, kept plain for the app list. */
    private val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The first row the world may use: just below the middle of the screen. */
    private val top: Int = height / 2 + 1

    /** The pavement's back edge: the houses stand on it, and the tentacle comes up from behind it between them. */
    private val street: Int = quiet - max(MIN_STREET, ((quiet - top) * STREET_SHARE).roundToInt())

    /** The pavement's back edge at column [x]: it rolls up and down a little, as nothing here is level. */
    private fun streetAt(x: Int): Int =
        if (tiny || small) street else street + (STREET_WAVE * scale * sin(2 * PI * x / STREET_PERIOD + 1)).roundToInt()

    /** The rows above the pavement, for the houses, the tentacle, the moon and the stars. */
    private val room: Int = max(1, street - top)

    /** How big the town is drawn: 1 on a phone, less where there is less room. */
    private val scale: Float = (room.toFloat() / FULL_ROOM).coerceAtMost(1f)

    /** The smallest previews get one little house; small ones a few houses and no props. */
    private val tiny = width < TINY_WIDTH || room < TINY_ROOM
    private val small = !tiny && (width < SMALL_WIDTH || room < SMALL_ROOM)

    /** [full] pixels as big as the room allows, at least [least]. */
    private fun sized(
        full: Float,
        least: Int = 1,
    ): Int = max(least, (full * scale).roundToInt())

    // ---- Colours ----

    /**
     * [argb] in the town's paint: its candy colour muted, so the town lies back behind home's list, and by day and at
     * dusk as the world's light makes it, [haze] far off; on a dark night in the cartoon's night paint, as cel painters
     * do a night: deep and blue, but each colour keeping its hue. Never brighter than home's text allows.
     */
    private fun paint(
        argb: Long,
        haze: Float = MIDDLE,
        night: List<Float> = NIGHT,
    ): Int {
        // The night's blue makes every colour bolder: it mutes them more.
        val muted = muted(argb, if (tones.dark) NIGHT_MUTE else MUTE)
        return if (tones.dark) tones.glow(nightPaint(muted, night), 1f, 1 - haze) else tones.scenery(muted, haze)
    }

    /**
     * [argb] in the tentacle's paint: the one thing in full colour, near, and in a light of its own, so the day doesn't
     * dull its coral to brown; on a dark night less dark than the town.
     */
    private fun starPaint(argb: Long): Int =
        tones.glow(if (tones.dark) nightPaint(argb, STAR_NIGHT) else argb, 1f, 1 - NEAR)

    /** [argb] with [amount] of its colour gone grey. */
    private fun muted(
        argb: Long,
        amount: Float,
    ): Long {
        val r = (argb shr RED and MAX_CHANNEL.toLong()).toFloat()
        val g = (argb shr GREEN and MAX_CHANNEL.toLong()).toFloat()
        val b = (argb and MAX_CHANNEL.toLong()).toFloat()
        val grey = r * LUMA_R + g * LUMA_G + b * LUMA_B

        fun channel(c: Float): Long = (c + (grey - c) * amount).roundToInt().coerceIn(0, MAX_CHANNEL).toLong()
        return OPAQUE or (channel(r) shl RED) or (channel(g) shl GREEN) or channel(b)
    }

    /** The outline of a shape painted [argb]: a dark shade of the same colour, a little lost in the sky. */
    private fun edge(argb: Int): Int =
        edges.getOrPut(argb) {
            fun channel(shift: Int): Long = ((argb shr shift and MAX_CHANNEL) * EDGE_DARK).roundToInt().toLong()
            tones.glow(OPAQUE or (channel(RED) shl RED) or (channel(GREEN) shl GREEN) or channel(0), 1f, 1 - EDGE_SKY)
        }

    private val edges = HashMap<Int, Int>()

    /** The tentacle's outline: a dark shade of its coral, none of the sky in it. */
    private fun starEdge(argb: Int): Int =
        starEdges.getOrPut(argb) {
            fun channel(shift: Int): Int = ((argb shr shift and MAX_CHANNEL) * EDGE_DARK).roundToInt()
            OPAQUE.toInt() or (channel(RED) shl RED) or (channel(GREEN) shl GREEN) or channel(0)
        }

    private val starEdges = HashMap<Int, Int>()

    /** [argb] as the night paints it: each channel times its [gains], blue lifted a little. */
    private fun nightPaint(
        argb: Long,
        gains: List<Float>,
    ): Long {
        fun channel(
            shift: Int,
            gain: Float,
            lift: Int,
        ): Long = min(MAX_CHANNEL, ((argb shr shift and MAX_CHANNEL.toLong()) * gain).roundToInt() + lift).toLong()
        return OPAQUE or (channel(RED, gains[0], 0) shl RED) or (channel(GREEN, gains[1], 0) shl GREEN) or
            channel(0, gains[2], NIGHT_LIFT)
    }

    /** A surface's three tones: in the light, as it is, and in the shade. */
    private class Shades(
        val lit: Int,
        val base: Int,
        val shade: Int,
    )

    /** [argb]'s [Shades], [haze] far off. */
    private fun shades(
        argb: Long,
        haze: Float = MIDDLE,
        night: List<Float> = NIGHT,
    ): Shades =
        Shades(paint(times(argb, LIT), haze, night), paint(argb, haze, night), paint(times(argb, SHADE), haze, night))

    /** [argb]'s [Shades] in the tentacle's paint. */
    private fun starShades(argb: Long): Shades =
        Shades(starPaint(times(argb, LIT)), starPaint(argb), starPaint(times(argb, SHADE)))

    /** [argb] with its channels [gain] times as bright, at most full. */
    private fun times(
        argb: Long,
        gain: Float,
    ): Long {
        fun channel(shift: Int): Long =
            min(MAX_CHANNEL, ((argb shr shift and MAX_CHANNEL.toLong()) * gain).roundToInt()).toLong()
        return OPAQUE or (channel(RED) shl RED) or (channel(GREEN) shl GREEN) or channel(0)
    }

    /** The far roofs, half lost in the sky, and their windows, lit at night. */
    private val far = paint(FAR_FILL, FAR_HAZE)
    private val farLit = paint(FAR_LIT, FAR_HAZE)
    private val farEdge = edge(far)
    private val farWindow = tones.lamp(LIGHT, FAR_FILL)
    private val trim = shades(TRIM)
    private val glass = paint(GLASS)
    private val glint = paint(GLINT)

    /** A window's light at night and at dusk, and its warmer glow low in it; by day dark glass. */
    private val light = tones.lamp(LIGHT, GLASS)
    private val glow = tones.lamp(GLOW, GLASS)
    private val pavement = shades(PAVEMENT)
    private val cobble = shades(COBBLE)

    /** The cobbles, a few of them a little warmer or cooler than the rest. */
    private val cobbles = listOf(cobble, cobble, shades(COBBLE_WARM), cobble, shades(COBBLE_COOL))
    private val gap = paint(COBBLE_GAP)
    private val ground = paint(GROUND)
    private val hole = edge(paint(COBBLE_GAP))
    private val metal = shades(METAL)
    private val leafy = shades(LEAF)
    private val candy = shades(CANDY)
    private val bark = paint(BARK)
    private val smoke = paint(SMOKE)
    private val smokeShade = paint(SMOKE_SHADE)
    private val moon = tones.lamp(MOON, MOON)
    private val moonShade = tones.lamp(MOON_SHADE, MOON_SHADE)
    private val star = tones.lamp(STAR, STAR)
    private val mail = shades(MAIL)
    private val flag = paint(FLAG)

    // The tentacle: coral, lit on the left, deeper in the shade, with a paler belly and pale suckers. It is the star,
    // so the night darkens it less than the town.
    private val body = starShades(BODY)
    private val belly = starShades(BELLY)
    private val sucker = starPaint(SUCKER)
    private val suckerRim = starPaint(SUCKER_RIM)

    // ---- Drawing helpers ----

    /** Points along a line, and how thick a tube along it is at each. */
    private class Spine(
        val xs: FloatArray,
        val ys: FloatArray,
        val rs: FloatArray,
    )

    /**
     * A spine from [x], [y], [length] pixels long, at [angle] of how far along it is (0 to 1; 0 is up, more is to the
     * right), as thick as [radius] there.
     */
    private fun spine(
        x: Float,
        y: Float,
        length: Float,
        angle: (Float) -> Float,
        radius: (Float) -> Float,
    ): Spine {
        val n = max(2, (length * SAMPLES).roundToInt())
        val xs = FloatArray(n + 1)
        val ys = FloatArray(n + 1)
        val rs = FloatArray(n + 1)
        var px = x
        var py = y
        for (i in 0..n) {
            val t = i.toFloat() / n
            xs[i] = px
            ys[i] = py
            rs[i] = radius(t)
            val a = angle(t)
            px += sin(a) * length / n
            py -= cos(a) * length / n
        }
        return Spine(xs, ys, rs)
    }

    /**
     * A rubbery tube along [spine] in [out]: discs stamped along it, each pixel coloured by [color] of how far along
     * the spine it lies (0 to 1), how far across (-1 on the left going along, 1 on the right) and which way from the
     * spine it faces on screen (a unit offset). Only the pixels [keep] allows.
     */
    private fun tube(
        out: Picture,
        spine: Spine,
        keep: (Int, Int) -> Boolean = { _, _ -> true },
        color: (Float, Float, Float, Float) -> Int,
    ) = fill(out, spine, owners(out.width, out.height, spine, keep), false, color)

    /** Which disc of a spine each pixel of a box from [x0], [y0], [w] × [h], lies deepest in, or -1 for none. */
    private class Owners(
        val x0: Int,
        val y0: Int,
        val w: Int,
        val h: Int,
        val of: IntArray,
    ) {
        /** Whether a disc holds the pixel at [x], [y]. */
        fun on(
            x: Int,
            y: Int,
        ): Boolean = x - x0 in 0 until w && y - y0 in 0 until h && of[(y - y0) * w + x - x0] >= 0
    }

    /**
     * Which of [spine]'s discs each pixel of a [width] × [height] picture lies deepest in: the disc whose edge it is
     * furthest inside. Only over the box the discs cover.
     */
    private fun owners(
        width: Int,
        height: Int,
        spine: Spine,
        keep: (Int, Int) -> Boolean = { _, _ -> true },
    ): Owners {
        var left = width
        var right = -1
        var high = height
        var low = -1
        for (i in spine.xs.indices) {
            val r = max(MIN_RADIUS, spine.rs[i])
            left = min(left, floor(spine.xs[i] - r - HALF).toInt())
            right = max(right, ceil(spine.xs[i] + r).toInt())
            high = min(high, floor(spine.ys[i] - r).toInt())
            low = max(low, ceil(spine.ys[i] + r).toInt())
        }
        val x0 = max(0, left)
        val y0 = max(0, high)
        val w = max(0, min(width - 1, right) - x0 + 1)
        val h = max(0, min(height - 1, low) - y0 + 1)
        val deepest = FloatArray(w * h)
        val owner = IntArray(w * h) { -1 }
        for (i in spine.xs.indices) {
            val r = max(MIN_RADIUS, spine.rs[i])
            val cx = spine.xs[i]
            val cy = spine.ys[i]
            for (py in max(y0, floor(cy - r).toInt())..min(y0 + h - 1, ceil(cy + r).toInt())) {
                val oy = py + HALF - cy
                if (oy * oy >= r * r) continue
                // Only the row's span inside the disc.
                val half = sqrt(r * r - oy * oy)
                for (px in max(x0, floor(cx - half - HALF).toInt())..min(x0 + w - 1, ceil(cx + half - HALF).toInt())) {
                    val ox = px + HALF - cx
                    val d2 = ox * ox + oy * oy
                    if (d2 >= r * r) continue
                    val depth = sqrt(d2) - r
                    val p = (py - y0) * w + px - x0
                    if (depth < deepest[p] && keep(px, py)) {
                        deepest[p] = depth
                        owner[p] = i
                    }
                }
            }
        }
        return Owners(x0, y0, w, h, owner)
    }

    /**
     * Colours the pixels of [out] that [owners] gives a disc of [spine], by [color] as [tube] has it; [mirrored], the
     * tube is drawn flipped left to right, as it would be along the spine's mirror image.
     */
    private fun fill(
        out: Picture,
        spine: Spine,
        owners: Owners,
        mirrored: Boolean,
        color: (Float, Float, Float, Float) -> Int,
    ) {
        val n = spine.xs.size
        val flip = if (mirrored) -1 else 1
        for (p in owners.of.indices) {
            val i = owners.of[p]
            if (i < 0) continue
            val px = owners.x0 + p % owners.w
            val py = owners.y0 + p / owners.w
            val a = max(0, i - 1)
            val b = min(n - 1, i + 1)
            var dx = spine.xs[b] - spine.xs[a]
            var dy = spine.ys[b] - spine.ys[a]
            val d = max(MIN_NORMAL, sqrt(dx * dx + dy * dy))
            dx /= d
            dy /= d
            val r = max(MIN_RADIUS, spine.rs[i])
            val ox = (px + HALF - spine.xs[i]) / r
            val oy = (py + HALF - spine.ys[i]) / r
            val across = (dx * oy - dy * ox).coerceIn(-1f, 1f)
            out[if (mirrored) out.width - 1 - px else px, py] =
                color(i.toFloat() / (n - 1), across * flip, ox * flip, oy)
        }
    }

    /** [shades] as the light from the upper left falls on a pixel facing [nx], [ny]. */
    private fun lit(
        shades: Shades,
        nx: Float,
        ny: Float,
    ): Int {
        val l = -nx * LIGHT_X - ny * LIGHT_Y
        return when {
            l > HIGHLIGHT -> shades.lit
            l < SHADOW -> shades.shade
            else -> shades.base
        }
    }

    /**
     * Rings everything drawn in [out] with its outline: every clear pixel that touches a drawn one, diagonals too, in
     * [edgeOf] that one's colour: by default its [edge].
     */
    private fun outline(
        out: Picture,
        edgeOf: (Int) -> Int = { edge(it) },
    ) {
        val w = out.width
        val h = out.height
        val drawn = out.pixels.copyOf()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val c = drawn[y * w + x]
                if (c == 0) continue
                for (ny in max(0, y - 1)..min(h - 1, y + 1)) {
                    for (nx in max(0, x - 1)..min(w - 1, x + 1)) {
                        if (drawn[ny * w + nx] == 0) out.pixels[ny * w + nx] = edgeOf(c)
                    }
                }
            }
        }
    }

    /** [picture] cut down to what is drawn in it, with the column and row it starts at. */
    private fun trimmed(picture: Picture): Triple<Int, Int, Picture> {
        var x0 = picture.width
        var y0 = picture.height
        var x1 = -1
        var y1 = -1
        for (y in 0 until picture.height) {
            for (x in 0 until picture.width) {
                if (picture[x, y] == 0) continue
                x0 = min(x0, x)
                y0 = min(y0, y)
                x1 = max(x1, x)
                y1 = max(y1, y)
            }
        }
        if (x1 < 0) return Triple(0, 0, Picture(1, 1))
        val out = Picture(x1 + 1 - x0, y1 + 1 - y0)
        for (y in y0..y1) for (x in x0..x1) out[x - x0, y - y0] = picture[x, y]
        return Triple(x0, y0, out)
    }

    /** [t] eased in and out between [from] and [to]: 0 before, 1 after. */
    private fun smooth(
        from: Float,
        to: Float,
        t: Float,
    ): Float {
        val c = ((t - from) / (to - from)).coerceIn(0f, 1f)
        return c * c * (3 - 2 * c)
    }

    // ---- The houses ----

    /** A house's shape for its [design] at the scale [s]: how its walls lean, bow and wobble row by row. */
    private class Shape(
        val design: Design,
        val s: Float,
    ) {
        val tall: Int = max(MIN_TALL, (design.tall * s).roundToInt())
        val roofTall: Int = max(2, (design.roofTall * s).roundToInt())
        val eave: Float = design.eave * s

        /** How far down the walls row [r] is: 0 at the eaves, 1 at the foot. */
        fun along(r: Int): Float = r.toFloat() / max(1, tall - 1)

        /** The walls' middle at row [r], from their foot's middle. */
        fun center(r: Int): Float {
            val v = along(r)
            return design.lean * s * (1 - v).pow(LEAN_CURVE) + design.wobble * s * sin(2 * PI.toFloat() * v)
        }

        /** Half the walls' width at row [r]. */
        fun half(r: Int): Float {
            val v = along(r)
            val straight = (design.crown + (design.foot - design.crown) * v) / 2 * s
            return max(1f, straight + design.bulge * s * sin(PI.toFloat() * v))
        }

        fun left(r: Int): Int = (center(r) - half(r)).roundToInt()

        fun right(r: Int): Int = (center(r) + half(r)).roundToInt() - 1

        /** The column [u] (0 to 1) across the walls at row [r]. */
        fun at(
            r: Int,
            u: Float,
        ): Float = center(r) - half(r) + 2 * half(r) * u

        /** How far the walls reach out left and right of their foot's middle, in any row. */
        val leftmost: Int = (0 until tall).minOf { left(it) }
        val rightmost: Int = (0 until tall).maxOf { right(it) }
    }

    /** A house where it stands: its picture, its corner, its shape and where its foot, chimney and roof are. */
    private class Building(
        val picture: Picture,
        val x: Int,
        val y: Int,
        val shape: Shape,
        val footX: Int,
        val footRow: Int,
        val chimney: Pair<Int, Int>?,
        val tip: Pair<Int, Int>,
    ) {
        /** The first row of its walls. */
        val wallTop: Int get() = footRow - shape.tall + 1

        fun leftAt(row: Int): Int = footX + shape.left(row - wallTop)

        fun rightAt(row: Int): Int = footX + shape.right(row - wallTop)

        val left: Int get() = footX + shape.left(shape.tall - 1)
        val right: Int get() = footX + shape.right(shape.tall - 1)
    }

    /**
     * A house of [shape] with its foot's middle at column [footX] and its walls' last row on [footRow]: its chimney
     * first, then its walls with their windows and door, then its roof over them, and its silhouette outlined: no
     * lines inside it, so it lies back behind home's list.
     */
    private fun building(
        shape: Shape,
        footX: Int,
        footRow: Int,
        seed: Int,
    ): Building {
        val d = shape.design
        val s = shape.s
        val margin = MARGIN + (shape.roofTall + d.stackTall * s + shape.eave).roundToInt()
        val canvasW = shape.rightmost - shape.leftmost + 2 * margin
        val canvasH = shape.tall + 2 * shape.roofTall + (d.stackTall * s).roundToInt() + 2 * MARGIN + SINK
        val mid = margin - shape.leftmost
        val foot = canvasH - MARGIN - SINK
        val wallTop = foot - shape.tall
        val walls = Picture(canvasW, canvasH)
        val wallTones = shades(d.wall)
        val litWide = max(1, (LIT_WALL * s).roundToInt())
        val shadeWide = max(1, (SHADE_WALL * s).roundToInt())
        // The walls go on down a few rows under the pavement, where it dips.
        for (r in 0 until shape.tall + SINK) {
            val y = wallTop + r
            val l = mid + shape.left(min(r, shape.tall - 1))
            val rr = mid + shape.right(min(r, shape.tall - 1))
            for (x in l..rr) {
                walls[x, y] =
                    when {
                        r < max(1, (EAVE_SHADOW * s).roundToInt()) -> wallTones.shade
                        x - l < litWide -> wallTones.lit
                        rr - x < shadeWide -> wallTones.shade
                        else -> wallTones.base
                    }
            }
        }
        if (!tiny && !small) bricks(walls, shape, mid, wallTop, wallTones, seed)
        windows(walls, shape, mid, wallTop, seed, wallTones)
        door(walls, shape, mid, wallTop)

        val roofPart = Picture(canvasW, canvasH)
        roof(roofPart, shape, mid + shape.center(0), wallTop, shape.half(0) + shape.eave)
        val tipRow = (0 until canvasH).first { y -> (0 until canvasW).any { roofPart[it, y] != 0 } }
        val tipColumns = (0 until canvasW).filter { roofPart[it, tipRow] != 0 }

        var chimneyTop: Pair<Int, Int>? = null
        val stack = Picture(canvasW, canvasH)
        if (d.stack != Stack.None && !tiny) {
            chimneyTop = chimney(stack, shape, mid + shape.center(0), wallTop)
        }

        val canvas = Picture(canvasW, canvasH)
        canvas.draw(stack, 0, 0)
        canvas.draw(walls, 0, 0)
        canvas.draw(roofPart, 0, 0)
        outline(canvas)
        val (cx, cy, picture) = trimmed(canvas)
        val dx = footX - mid
        val dy = footRow - (foot - 1)
        return Building(
            picture,
            cx + dx,
            cy + dy,
            shape,
            footX,
            footRow,
            chimneyTop?.let { (x, y) -> x + dx to y + dy },
            (tipColumns.first() + tipColumns.last()) / 2 + dx to tipRow + dy,
        )
    }

    /** A few patches of bare bricks on the walls, as cartoon houses have where their plaster has come off. */
    private fun bricks(
        walls: Picture,
        shape: Shape,
        mid: Int,
        wallTop: Int,
        tones: Shades,
        seed: Int,
    ) {
        repeat(BRICK_PATCHES) { k ->
            val v = BRICK_FROM + BRICK_SPAN * hash(PERCENT, seed.toLong(), k.toLong(), 1) / PERCENT
            val u = BRICK_FROM + BRICK_SPAN * hash(PERCENT, seed.toLong(), k.toLong(), 2) / PERCENT
            val r = (shape.tall * v).toInt()
            val x0 = (mid + shape.at(r, u)).roundToInt()
            BRICK.forEachIndexed { row, line ->
                line.forEachIndexed { col, c ->
                    val x = x0 + col
                    val y = wallTop + r + row
                    if (c != '.' && walls[x, y] == tones.base) walls[x, y] = if (c == 'b') tones.shade else tones.lit
                }
            }
        }
    }

    /**
     * The windows: each where its design has it, as big as the scale allows, skewed with the walls and tilted its own
     * way, so no two are alike. Most are lit at night; by day dark glass with a glint.
     */
    private fun windows(
        walls: Picture,
        shape: Shape,
        mid: Int,
        wallTop: Int,
        seed: Int,
        wallTones: Shades,
    ) {
        val list =
            when {
                tiny -> shape.design.windows.take(1)
                small -> shape.design.windows.take(2)
                else -> shape.design.windows
            }
        list.forEachIndexed { k, window ->
            val ww = max(2, (window.w * shape.s * WINDOW_SIZE).roundToInt())
            val wh = max(2, (window.h * shape.s * WINDOW_SIZE).roundToInt())
            val rc = (window.v * shape.tall).roundToInt()
            val r0 = (rc - wh / 2).coerceIn(1, max(1, shape.tall - wh - 1))
            val on = k == 0 || hash(DARK_WINDOWS, seed.toLong(), k.toLong()) != 0
            val framed = ww >= 3 && wh >= 3
            for (row in 0 until wh) {
                val r = r0 + row
                val xc = mid + shape.at(r, window.u) + window.tilt * (row - wh / 2f)
                val x0 = (xc - ww / 2f).roundToInt()
                for (col in 0 until ww) {
                    val edge = row == 0 || row == wh - 1 || col == 0 || col == ww - 1
                    val corner = (row == 0 || row == wh - 1) && (col == 0 || col == ww - 1)
                    val cut =
                        when (window.kind) {
                            Kind.Round -> corner
                            Kind.Arch -> corner && row == 0
                            Kind.Square -> false
                        }
                    if (cut && framed) continue
                    walls[x0 + col, wallTop + r] =
                        when {
                            // A soft frame in the walls' shade, no bars.
                            framed && edge -> wallTones.shade

                            on && (row >= wh * GLOW_FROM || col >= ww * GLOW_FROM) -> glow

                            on -> light

                            col == 1 && row == 1 -> glint

                            else -> glass
                        }
                }
            }
            // A sill under it, a little wider.
            if (framed && !small) {
                val r = r0 + wh
                val xc = mid + shape.at(r, window.u) + window.tilt * (wh / 2f)
                val x0 = (xc - ww / 2f).roundToInt()
                for (x in x0 - 1..x0 + ww) walls[x, wallTop + r] = if (x == x0 - 1) trim.lit else trim.base
            }
        }
    }

    /** The door at the walls' foot: round at the top, bulging out in the middle, with a knob. */
    private fun door(
        walls: Picture,
        shape: Shape,
        mid: Int,
        wallTop: Int,
    ) {
        val d = shape.design
        val dw = max(2, (d.doorWide * shape.s).roundToInt())
        val dh = max(3, (d.doorTall * shape.s).roundToInt())
        val color = shades(d.door)
        val framed = dw >= 4
        for (row in 0 until dh) {
            val r = shape.tall - dh + row
            val xc = mid + shape.at(r, d.doorAt)
            val bulge = if (framed && row > dh / 3 && row < dh - 2) 1 else 0
            val round = if (framed && row == 0) 1 else 0
            val x0 = (xc - dw / 2f).roundToInt() - bulge + round
            val x1 = (xc + dw / 2f).roundToInt() - 1 + bulge - round
            for (x in x0..x1) {
                walls[x, wallTop + r] =
                    when {
                        framed && (x == x0 || x == x1 || row == 0) -> color.shade
                        x == x0 + 1 -> color.lit
                        x == x1 - 1 && framed -> color.shade
                        framed && x == x1 - 2 && row == dh / 2 -> trim.lit
                        else -> color.base
                    }
            }
        }
    }

    /** The roof in [out] over walls whose top row is [wallTop], [half] wide either side of [cx]: its design's kind. */
    private fun roof(
        out: Picture,
        shape: Shape,
        cx: Float,
        wallTop: Int,
        half: Float,
    ) {
        val d = shape.design
        val tones = shades(d.roofColor)
        val droop = d.droop * shape.s
        // The eaves droop at their ends; nothing of the roof comes down below them.
        val eaves = { x: Int, y: Int ->
            val off = ((x + HALF - cx) / half).coerceIn(-1f, 1f)
            y <= wallTop + (droop * off * off).roundToInt()
        }
        when (d.roof) {
            Roof.Hat -> {
                val length = shape.roofTall * HAT_LENGTH
                val spine =
                    spine(
                        cx,
                        wallTop + 1f,
                        length,
                        { t -> d.flop * HAT_FLOP * smooth(HAT_BEND, 1f, t) },
                        { t -> TIP + (half - TIP) * (1 - t).pow(HAT_TAPER) },
                    )
                tube(out, spine, eaves) { t, across, nx, ny ->
                    val ring = (t * length).toInt() % SHINGLE == 0 && abs(across) < RING_ACROSS && t > 0
                    if (ring) tones.shade else lit(tones, nx, ny)
                }
            }

            Roof.Onion -> {
                // Row by row up from the eaves: it swells out into a bulb, pinches in and runs up to a point that
                // flicks over to one side.
                val tall = shape.roofTall
                for (k in 0..tall) {
                    val h = k.toFloat() / tall
                    val bulb =
                        if (h < ONION_POINT) {
                            ONION_BASE + ONION_BULGE * sin(PI.toFloat() * h / ONION_POINT)
                        } else {
                            ONION_BASE * ((1 - h) / (1 - ONION_POINT)).pow(ONION_SHARP)
                        }
                    val w = max(HALF, half * bulb)
                    val c = cx + d.flop * shape.s * ONION_FLICK * smooth(ONION_POINT, 1f, h).pow(2)
                    val y = wallTop + 1 - k
                    for (x in (c - w).roundToInt() until max((c - w).roundToInt() + 1, (c + w).roundToInt())) {
                        if (!eaves(x, y)) continue
                        val off = (x + HALF - c) / w
                        // Its gores: stripes curving up the bulb.
                        val gore = abs(abs(off) - GORE) < GORE_WIDE && h < ONION_POINT
                        out[x, y] =
                            when {
                                gore -> tones.shade
                                off < -GABLE_LIT -> tones.lit
                                off > GABLE_SHADE -> tones.shade
                                else -> tones.base
                            }
                    }
                }
            }

            Roof.Gable -> {
                val tall = shape.roofTall
                for (k in 0..tall) {
                    val h = k.toFloat() / tall
                    val w = half * (1 - h).pow(GABLE_SAG) + if (k < 2) CURL_UP else 0f
                    val c = cx + d.flop * shape.s * h.pow(GABLE_SKEW)
                    val y = wallTop + 1 - k
                    for (x in (c - w).roundToInt() until (c + w).roundToInt()) {
                        val off = (x + HALF - c) / max(1f, w)
                        out[x, y] =
                            when {
                                k % SHINGLE == SHINGLE - 1 && (x + k) % 2 == 0 -> tones.shade
                                off < -GABLE_LIT -> tones.lit
                                off > GABLE_SHADE -> tones.shade
                                else -> tones.base
                            }
                    }
                }
                // The eaves droop: their ends hang down a row or two.
                for (x in (cx - half).roundToInt() until (cx + half).roundToInt()) {
                    val off = (x + HALF - cx) / half
                    val hang = (droop * off * off).roundToInt()
                    for (y in wallTop + 2..wallTop + 1 + hang) out[x, y] = tones.shade
                }
            }
        }
    }

    /** A chimney in [out] rising out of the roof over walls with [cx] in their middle and their top row [wallTop]. */
    private fun chimney(
        out: Picture,
        shape: Shape,
        cx: Float,
        wallTop: Int,
    ): Pair<Int, Int> {
        val d = shape.design
        val s = shape.s
        val tones = shades(d.stackColor)
        val x = cx + (d.stackAt - HALF) * 2 * shape.half(0) * STACK_IN
        val y = wallTop - shape.roofTall * STACK_FROM
        val length = d.stackTall * s + shape.roofTall * STACK_FROM
        val r = max(MIN_STACK, STACK_RADIUS * s)
        val sign = if (d.flop < 0) -1f else 1f
        val spine =
            spine(
                x,
                y,
                length,
                { t ->
                    when (d.stack) {
                        Stack.Kinked -> sign * KINKS[min(KINKS.size - 1, (t * KINKS.size).toInt())]
                        else -> CORK * sin(2 * PI.toFloat() * CORK_TURNS * t)
                    }
                },
                { t -> if (t > POT) r + POT_LIP else r },
            )
        tube(out, spine) { t, _, nx, ny ->
            if ((t * length).toInt() % BAND == 0 && t < POT) tones.shade else lit(tones, nx, ny)
        }
        return spine.xs.last().roundToInt() to (spine.ys.last() - r - 1).roundToInt()
    }

    /** The houses, left to right, close together and the row of them in the middle of the screen. */
    private val buildings: List<Building> =
        run {
            val tinyDesign = DESIGNS[TINY_DESIGN]
            val s =
                if (tiny) {
                    // As tall as the room allows, and narrow enough to leave the tentacle room beside it.
                    val tall = (room - TINY_HEADROOM) / (tinyDesign.tall + tinyDesign.roofTall)
                    max(MIN_SCALE, min(tall, width * TINY_WIDE / tinyDesign.foot))
                } else {
                    scale
                }
            val order = if (tiny) listOf(TINY_DESIGN) else DESIGN_ORDER
            val alley = max(MIN_ALLEY, (ALLEY * s * if (small) SMALL_ALLEY else 1f).roundToInt())
            val most =
                if (tiny) {
                    1
                } else if (small) {
                    SMALL_HOUSES
                } else {
                    MAX_HOUSES
                }
            // The alley after the first house is wider, for the washing.
            val gap = { i: Int -> alley + if (i == 0 && !small) sized(WASHING_ALLEY) else 0 }
            // As many as fill the width, one after another.
            val row = mutableListOf<Shape>()
            var total = 0
            while (row.isEmpty() || (total < width && row.size < most)) {
                val shape = Shape(DESIGNS[order[row.size % order.size]], s)
                if (row.isNotEmpty()) total += gap(row.size - 1)
                row += shape
                total += shape.rightmost - shape.leftmost + 1
            }
            var cursor = if (tiny) (width * TINY_AT).roundToInt() - total / 2 else (width - total) / 2
            row.mapIndexed { i, shape ->
                val footX = cursor - shape.leftmost
                cursor = footX + shape.rightmost + 1 + gap(i)
                building(shape, footX, streetAt(footX) - 1, i)
            }
        }

    // ---- Where the tentacle comes up ----

    /** Where the tentacle comes up: its foot's column and row, the layer it is over, and which way it leans. */
    private class Spot(
        val x: Int,
        val ground: Int,
        val after: Int,
        val side: Int,
    )

    /** How long the tentacle is when it is all out, standing as it does. */
    private val reach: Int =
        if (tiny) {
            // A head taller than the little house, at most.
            val house = buildings.first().let { it.footRow - it.y }
            max(MIN_REACH, min((room - 1) / TALLEST, house * TINY_REACH).roundToInt())
        } else {
            max(MIN_REACH, ((room - REACH_ROOM) / TALLEST * TENTACLE_SHARE).roundToInt())
        }
    private val footRadius: Float = max(MIN_FOOT, reach * FOOT_SHARE)

    /** The open manhole in the square: its middle, half its width and half its height. */
    private val manhole: Boolean = !tiny && !small
    private val manholeX: Int = width / 2 + sized(MANHOLE_SHIFT)
    private val manholeY: Int =
        street + sized(SIDEWALK) + 1 + (quiet - street - sized(SIDEWALK)) * MANHOLE_DOWN / PERCENT
    private val manholeHalf: Int = sized(MANHOLE_HALF, 2)
    private val manholeTall: Int = sized(MANHOLE_TALL, 1)

    /** The lamp stands in the alley after the third house, in front of the far roofs, where its lantern shows. */
    private val lampX: Int? =
        if (small || tiny || buildings.size < LAMP_HOUSE + 2) {
            null
        } else {
            (buildings[LAMP_HOUSE].right + buildings[LAMP_HOUSE + 1].left + 1) / 2
        }

    /** The mailbox stands in the wide alley where the washing hangs, clear of the windows. */
    private val mailX: Int? =
        if (small || tiny || buildings.size < 2) null else (buildings[0].right + buildings[1].left + 1) / 2

    /**
     * The spots: up out of the manhole in the square, and from behind the pavement in the alleys between the houses
     * (or beside the one little house), leaning towards the middle. The first is the still picture's.
     */
    private val spots: List<Spot> =
        run {
            val alleys =
                buildings
                    .zipWithNext {
                        a,
                        b,
                        ->
                        (a.right + b.left + 1) / 2
                    }.filter { it != lampX && it != mailX && it in SPOT_EDGE..width - 1 - SPOT_EDGE }
                    .toMutableList()
            // With too few alleys (beside the one little house, say), beside the row of houses, either end.
            val beside = alleys.size + (if (manhole) 1 else 0) < 2
            if (beside) {
                alleys += min(width - 2, buildings.last().right + 2)
                alleys += max(1, buildings.first().left - 2)
            }
            val inside = alleys.filter { it in 1..width - 2 }.sortedBy { abs(it - width / 2) }.toMutableList()
            // Beside the houses, the spot with more room comes first, for the still picture.
            if (beside) inside.sortByDescending { min(it, width - 1 - it) }
            val behind =
                (if (beside) inside.distinct() else inside.take(MAX_ALLEYS).sorted()).map { x ->
                    // Its foot's last row hides behind the pavement all across, where the pavement dips lowest.
                    val span = ceil(footRadius * FATTEST).toInt() + 1
                    val ground = (x - span..x + span).maxOf { streetAt(it) } + 1
                    Spot(x, ground, TOWN_LAYER, if (x < width / 2) 1 else -1)
                }
            if (manhole) listOf(Spot(manholeX, manholeY, FRONT_LAYER, -1)) + behind else behind
        }

    // ---- The tentacle ----

    /** A pose of the tentacle, each number in steps fine enough to blend smoothly, coarse enough to draw each once. */
    private data class Pose(
        val length: Int,
        val girth: Int,
        val lean: Int,
        val bend: Int,
        val curl: Int,
        val wave: Int,
        val phase: Int,
    )

    /** A pose drawn: its picture and the column of its foot, which is on its last row. */
    private class Look(
        val picture: Picture,
        val footX: Int,
    )

    /** [key] for a spot leaning [side], in the pose's steps. */
    private fun pose(
        key: Key,
        side: Int,
    ): Pose {
        val wave = (key.wave * side * STEPS).roundToInt()
        return Pose(
            (key.out * reach).roundToInt(),
            (key.girth * STEPS).roundToInt(),
            (key.lean * side * STEPS).roundToInt(),
            (key.bend * side * STEPS).roundToInt(),
            (key.curl * side * STEPS).roundToInt(),
            wave,
            if (wave == 0) 0 else Math.floorMod((key.phase * PHASES).roundToInt(), PHASES),
        )
    }

    /**
     * The tentacle in [pose], and in its mirror image, drawn along a curved spine from its foot, cut off flat on its
     * last row, to its tip: thick at the foot and thin at the tip, coral and lit from the left, its pale belly on the
     * inner side of its curl with suckers along it, and all of it outlined in dark coral. The mirror image's light
     * still comes from the left.
     */
    private fun drawTentacle(pose: Pose): Pair<Look, Look> {
        val length = pose.length.toFloat()
        val r0 = footRadius * pose.girth / STEPS
        val lean = pose.lean / STEPS
        val bend = pose.bend / STEPS
        val curl = pose.curl / STEPS
        val wave = pose.wave / STEPS
        val phase = pose.phase.toFloat() / PHASES
        val angle = { t: Float ->
            val tip = if (t > CURL_FROM) ((t - CURL_FROM) / (1 - CURL_FROM)).pow(CURL_POWER) else 0f
            lean + bend * t + wave * t * sin(2 * PI.toFloat() * (phase - t * WAVE_LENGTH)) + curl * CURL_TURN * tip
        }
        val radius = { t: Float -> TIP_RADIUS + (r0 - TIP_RADIUS) * (1 - t).pow(TENTACLE_TAPER) }
        val dry = spine(0f, 0f, length, angle, radius)
        val left = dry.xs.indices.minOf { dry.xs[it] - dry.rs[it] }
        val right = dry.xs.indices.maxOf { dry.xs[it] + dry.rs[it] }
        val high = dry.xs.indices.minOf { dry.ys[it] - dry.rs[it] }
        val ox = -floor(left).toInt() + 2
        val w = ceil(right).toInt() + ox + 2
        val h = ceil(-high).toInt() + 2
        val spine =
            Spine(
                FloatArray(dry.xs.size) { dry.xs[it] + ox },
                FloatArray(dry.ys.size) { dry.ys[it] + h },
                dry.rs,
            )
        // Its inner side: the side its tip curls to, else the side it bends to.
        val inner =
            when {
                pose.curl != 0 -> sign(curl)
                pose.bend != 0 -> sign(bend)
                else -> 1f
            }
        val discs = thinned(spine)
        val owner = owners(w, h, discs)
        // The suckers go on in the same places on both, mirrored.
        val cups = ArrayList<Triple<Int, Int, Int>>()
        suckers(owner, spine, inner) { x, y, color -> cups += Triple(x, y, color) }
        return listOf(false, true)
            .map { mirrored ->
                val out = Picture(w, h)
                val side = if (mirrored) -inner else inner
                fill(out, discs, owner, mirrored) { _, across, nx, ny ->
                    if (across * side > BELLY_SIDE) lit(belly, nx, ny) else lit(body, nx, ny)
                }
                cups.forEach { (x, y, color) -> out[if (mirrored) w - 1 - x else x, y] = color }
                outline(out) { starEdge(it) }
                Look(out, if (mirrored) w - ox else ox)
            }.let { it[0] to it[1] }
    }

    /**
     * [spine] with fewer points where it is thick: each a fraction of its thickness on from the last, which draws the
     * same tube in a fraction of the time.
     */
    private fun thinned(spine: Spine): Spine {
        val keep = ArrayList<Int>()
        var since = 0f
        for (i in spine.xs.indices) {
            if (i > 0) since += hypot(spine.xs[i] - spine.xs[i - 1], spine.ys[i] - spine.ys[i - 1])
            if (i == 0 || i == spine.xs.lastIndex || since >= THIN * spine.rs[i]) {
                keep += i
                since = 0f
            }
        }
        return Spine(
            FloatArray(keep.size) { spine.xs[keep[it]] },
            FloatArray(keep.size) { spine.ys[keep[it]] },
            FloatArray(keep.size) { spine.rs[keep[it]] },
        )
    }

    /**
     * Suckers along the tentacle's inner side, well apart: round pale cups in a darker rim, smaller to the tip, on the
     * inner half only. Each pixel goes to [put], on the tentacle only: where [owners] has a disc.
     */
    private fun suckers(
        owners: Owners,
        spine: Spine,
        inner: Float,
        put: (Int, Int, Int) -> Unit,
    ) {
        val n = spine.xs.size
        var i = (n * SUCKERS_FROM).toInt()
        while (i < n * SUCKERS_TO) {
            val r = spine.rs[i]
            if (r < MIN_SUCKER) break
            val a = max(0, i - 1)
            val b = min(n - 1, i + 1)
            var dx = spine.xs[b] - spine.xs[a]
            var dy = spine.ys[b] - spine.ys[a]
            val d = max(MIN_NORMAL, sqrt(dx * dx + dy * dy))
            dx /= d
            dy /= d
            // Towards the inner side, across the spine.
            val ix = -dy * inner
            val iy = dx * inner
            val cx = spine.xs[i] + ix * r * SUCKER_AT
            val cy = spine.ys[i] + iy * r * SUCKER_AT
            val cup = max(MIN_CUP, r * SUCKER_SIZE)
            val ring = cup + RIM_WIDE
            for (y in floor(cy - ring).toInt()..ceil(cy + ring).toInt()) {
                for (x in floor(cx - ring).toInt()..ceil(cx + ring).toInt()) {
                    val ox = x + HALF - cx
                    val oy = y + HALF - cy
                    val far = sqrt(ox * ox + oy * oy)
                    // Not past the spine onto the outer half.
                    val across = (x + HALF - spine.xs[i]) * ix + (y + HALF - spine.ys[i]) * iy
                    if (far > ring || across < 0 || !owners.on(x, y)) continue
                    put(x, y, if (far <= cup) sucker else suckerRim)
                }
            }
            i += max(2, (r * SUCKER_SPACING * SAMPLES).roundToInt())
        }
    }

    /** How long a peek lasts, calm or lively, and how long one comes after the last. */
    private fun shown(lively: Boolean): Int = (if (lively) LIVELY else CALM).last().at

    private fun period(lively: Boolean): Int = shown(lively) + if (lively) LIVELY_AWAY else CALM_AWAY

    /** The pose [along] a peek, blended smoothly from one key pose to the next. */
    private fun keyAt(
        along: Int,
        lively: Boolean,
    ): Key {
        val keys = if (lively) LIVELY else CALM
        val k = keys.indexOfLast { it.at <= along }.coerceIn(0, keys.size - 2)
        val a = keys[k]
        val b = keys[k + 1]
        val t = ((along - a.at).toFloat() / (b.at - a.at)).coerceIn(0f, 1f)
        val e = t * t * (3 - 2 * t)

        fun mix(
            x: Float,
            y: Float,
        ) = x + (y - x) * e
        return Key(
            along,
            mix(a.out, b.out),
            mix(a.girth, b.girth),
            mix(a.lean, b.lean),
            mix(a.bend, b.bend),
            mix(a.curl, b.curl),
            mix(a.wave, b.wave),
            // The wave runs on steadily, not eased.
            a.phase + (b.phase - a.phase) * t,
        )
    }

    /** How many of the tentacle's pictures are drawn so far: one for the still picture, more once it moves. */
    var tentacleDrawn: Int = 0
        private set

    /** The still picture's pose, drawn at once: the only one a still world ever needs. */
    private val stillLook: Look = drawTentacle(pose(STILL, spots.first().side)).first.also { tentacleDrawn++ }

    /** Every pose of a calm or ([lively]) lively peek, each drawn once, so no step has to draw one. */
    private fun posesOf(lively: Boolean): Map<Pose, Look> {
        val wanted = LinkedHashSet<Pose>()
        spots.map { it.side }.distinct().forEach { side ->
            for (along in 0 until shown(lively)) wanted += pose(keyAt(along, lively), side)
        }
        val looks = HashMap<Pose, Look>()
        // Each pose and its mirror image are drawn together.
        wanted.filter { it.length >= 1 }.forEach { pose ->
            if (pose in looks) return@forEach
            val mirror = pose.copy(lean = -pose.lean, bend = -pose.bend, curl = -pose.curl, wave = -pose.wave)
            val (look, mirrored) = drawTentacle(pose)
            looks[pose] = look
            tentacleDrawn++
            if (mirror in wanted && mirror !in looks) {
                looks[mirror] = mirrored
                tentacleDrawn++
            }
        }
        return looks
    }

    /** The calm and the lively poses: drawn the first time the tentacle peeks that way, never for a still world. */
    private val calmLooks: Map<Pose, Look> by lazy { posesOf(false) }
    private val livelyLooks: Map<Pose, Look> by lazy { posesOf(true) }

    /** The tentacle's pictures, every pose of it, still, calm and lively. */
    val tentacleLooks: List<Picture> by lazy {
        (listOf(stillLook) + calmLooks.values + livelyLooks.values).map { it.picture }
    }

    /**
     * Which spot the peek of [cycle] comes from: every spot once in each round of them, in an order of its own, and
     * never the same spot twice running.
     */
    private fun spotOf(cycle: Long): Spot {
        val n = spots.size
        if (n < MIN_SHUFFLED) return spots[(cycle % n).toInt()]
        val round = cycle / n
        val order = shuffled(round)
        if (order[0] == shuffled(round - 1).last()) order[0] = order[1].also { order[1] = order[0] }
        return spots[order[(cycle % n).toInt()]]
    }

    /** The spots' indices in the order of [round]. */
    private fun shuffled(round: Long): IntArray {
        val order = IntArray(spots.size) { it }
        for (i in order.lastIndex downTo 1) {
            val j = hash(i + 1, round, i.toLong())
            order[i] = order[j].also { order[j] = order[i] }
        }
        return order
    }

    /** The tentacle at [step], if it is out, and its spot. */
    private fun tentacle(
        step: Long,
        motion: BackdropMotion,
    ): Pair<Spot, PlacedPicture>? {
        if (motion == BackdropMotion.Still) {
            val spot = spots.first()
            return spot to placed(stillLook, spot)
        }
        val lively = motion == BackdropMotion.Lively
        val along = (step % period(lively)).toInt()
        if (along >= shown(lively)) return null
        val spot = spotOf(step / period(lively))
        val pose = pose(keyAt(along, lively), spot.side)
        return (if (lively) livelyLooks else calmLooks)[pose]?.let { spot to placed(it, spot) }
    }

    private fun placed(
        look: Look,
        spot: Spot,
    ) = PlacedPicture(look.picture, spot.x - look.footX, spot.ground - look.picture.height + 1, spot.after)

    // ---- The layers ----

    override val layers: List<BackdropLayer>

    /** The manhole's front lip, cut from the square: it goes over the tentacle's foot as it comes up out of it. */
    private val lip: Picture
    private val lipX: Int = manholeX - manholeHalf - 2
    private val lipY: Int = manholeY

    init {
        val (farTop, farPicture) = farRoofs().cropped()
        val (townTop, town) = town().cropped()
        val front = front()
        lip = Picture(manholeHalf * 2 + 5, manholeTall + 3)
        for (y in 0 until lip.height) for (x in 0 until lip.width) lip[x, y] = front[lipX + x, lipY + y]
        val (frontTop, frontPicture) = front.cropped()
        layers =
            listOf(
                BackdropLayer(farTop, farPicture, FAR_DRIFT),
                BackdropLayer(townTop, town),
                BackdropLayer(frontTop, frontPicture),
            )
    }

    /** A far house: its middle, half its walls' width, its height, where its roof's ridge is and its kind. */
    private class FarHouse(
        val x: Int,
        val half: Int,
        val tall: Int,
        val ridge: Float,
        val kind: Int,
    )

    /**
     * Far off, a hazy row of crooked little houses: walls under pitched roofs with their ridges off to one side and a
     * sag in them, some steep as a hat, some with a chimney; one window each, lit at dusk and at night. No dithering,
     * and every shape comes round the width, so the row drifts without a seam.
     */
    private fun farRoofs(): Picture {
        val out = Picture(width, height)
        val base = street - sized(FAR_BASE)
        val count = max(1, width / max(MIN_FAR_GAP, sized(FAR_GAP)))
        val houses =
            List(count) { i ->
                val n = i.toLong()
                FarHouse(
                    (i * width / count + hash(max(1, sized(FAR_JITTER)), n, 1)) % width,
                    sized((FAR_HALF + hash(FAR_HALF_SPREAD, n, 2)).toFloat(), 2),
                    sized((FAR_TALL + hash(FAR_TALL_SPREAD, n, 3)).toFloat(), 3),
                    (hash(PERCENT, n, 5) - PERCENT / 2) * FAR_RIDGE / PERCENT,
                    hash(FAR_KINDS, n, 4),
                )
            }

        fun rise(
            house: FarHouse,
            dx: Int,
        ): Float {
            val steep = house.kind == FAR_STEEP
            val half = house.half * if (steep) FAR_STEEP_WALL else 1f
            val reach = half + FAR_EAVE
            if (abs(dx) > reach) return 0f
            val wall = house.tall * if (steep) FAR_STEEP_WALLS else FAR_WALLS
            val ridge = house.ridge * half
            // Each side of the roof slopes from the ridge down to its eave, sagging in the middle.
            val side = if (dx < ridge) reach + ridge else reach - ridge
            val along = (1 - abs(dx - ridge) / max(1f, side)).coerceIn(0f, 1f)
            val roof = (house.tall - wall) * (along - FAR_SAG * sin(PI.toFloat() * along))
            val chimney =
                if (house.kind == FAR_CHIMNEY && dx - ridge in half * FAR_STACK_AT..half * FAR_STACK_AT + FAR_STACK) {
                    (house.tall - wall) * FAR_STACK_TALL
                } else {
                    0f
                }
            return wall + max(roof, chimney)
        }

        fun topAt(x: Int): Int {
            var best = base
            houses.forEach { house ->
                val dx = Math.floorMod(x - house.x + width / 2, width) - width / 2
                val rise = rise(house, dx)
                if (rise > 0) best = min(best, base - rise.roundToInt())
            }
            return best
        }
        val tops = IntArray(width) { topAt(it) }
        for (x in 0 until width) {
            for (y in tops[x] until quiet) out[x, y] = far
            // The top edge outlined, and down the sides where the next column is lower.
            val l = tops[Math.floorMod(x - 1, width)]
            val r = tops[(x + 1) % width]
            for (y in tops[x] until max(tops[x] + 1, max(l, r))) out[x, y] = farEdge
            if (l >= tops[x] && r >= tops[x]) out[x, tops[x] + 1] = farLit
        }
        // A window in each house's walls, lit at dusk and at night; by day none.
        if (!tiny && tones.night) {
            houses.forEach { house ->
                val wx = Math.floorMod(house.x + (house.ridge * house.half).roundToInt(), width)
                val wy = base - (house.tall * FAR_WINDOW_UP).roundToInt()
                if (out[wx, wy] == far && out[wx, wy - 1] == far) {
                    out[wx, wy] = farWindow
                    out[wx, wy - 1] = farWindow
                }
            }
        }
        return out
    }

    /** The town: its houses, left to right. */
    private fun town(): Picture {
        val out = Picture(width, height)
        buildings.forEach { out.draw(it.picture, it.x, it.y) }
        return out
    }

    /**
     * The front: the crooked pavement the houses stand on, the cobbled square down to the bottom with the open
     * manhole, and on the pavement the squiggly fence and the lollipop and corkscrew trees.
     */
    private fun front(): Picture {
        val out = Picture(width, height)
        val walk = sized(SIDEWALK, 1)
        for (x in 0 until width) {
            val edge = streetAt(x)
            for (y in edge until height) {
                val k = y - edge
                out[x, y] =
                    when {
                        k == 0 -> pavement.lit
                        k < walk -> pavement.base
                        k == walk -> pavement.shade
                        else -> cobbleAt(x, y - edge + street, walk)
                    }
            }
            // Crooked slabs: their seams lean.
            if (!tiny) {
                for (k in 1 until walk) {
                    if (Math.floorMod(x + k * SLAB_LEAN, sized(SLAB, 3)) == 0) out[x, edge + k] = pavement.shade
                }
            }
        }
        if (manhole) manhole(out)
        if (!small && !tiny) props(out)
        return out
    }

    /** The square's cobbles at [x], [y]: rounded stones in wobbly rows, bigger nearer, darker towards the bottom. */
    private fun cobbleAt(
        x: Int,
        y: Int,
        walk: Int,
    ): Int {
        if (tiny || small) return if (y >= quiet) ground else cobble.shade
        // Rows of stones, taller nearer us.
        var row = 0
        var y0 = street + walk + 1
        var tall = sized(COBBLE_TALL, 2)
        while (y >= y0 + tall) {
            y0 += tall
            row++
            tall = min(sized(COBBLE_TALL_MAX, 2), tall + row % 2)
        }
        val wide = tall * 2 + 2
        val shift = row * wide / 2 + (sin(row * COBBLE_WOBBLE) * COBBLE_SWAY).roundToInt()
        val stone = Math.floorDiv(x + shift, wide)
        val cx = Math.floorMod(x + shift, wide)
        val cy = y - y0
        val last = tall - 1
        val corner = (cx == 0 || cx == wide - 2) && (cy == 0 || cy == last - 1)
        val tone = if (y >= quiet) null else cobbles[hash(cobbles.size, stone.toLong(), row.toLong())]
        return when {
            cy == last || cx == wide - 1 || corner -> gap
            tone == null -> ground
            cy == 0 || cx == 0 -> tone.lit
            cy == last - 1 || cx == wide - 2 -> tone.shade
            else -> tone.base
        }
    }

    /** The open manhole: a dark hole in a rim, lit on its far side. */
    private fun manhole(out: Picture) {
        val a = manholeHalf + HALF
        val b = manholeTall + HALF
        for (y in manholeY - manholeTall - 1..manholeY + manholeTall + 1) {
            for (x in manholeX - manholeHalf - 1..manholeX + manholeHalf + 1) {
                val ox = (x - manholeX) / a
                val oy = (y - manholeY) / b
                val d = ox * ox + oy * oy
                val ix = (x - manholeX) / (a - RIM)
                val iy = (y - manholeY) / max(HALF, b - 1)
                out[x, y] =
                    when {
                        d > 1 + RIM_OUT -> continue
                        d > 1 -> edge(metal.base)
                        ix * ix + iy * iy < 1 -> if (y >= manholeY) hole else ground
                        y < manholeY -> metal.shade
                        x < manholeX -> metal.lit
                        else -> metal.base
                    }
            }
        }
        cover(out, manholeX + manholeHalf + sized(COVER_GAP, 2), manholeY + manholeTall)
    }

    /**
     * The manhole's lid, propped on its edge beside it and leaning back a little: a tall thin oval, its face lit with a
     * bar across it and its thick rim in the shade, standing on row [base] with its near side at column [x].
     */
    private fun cover(
        out: Picture,
        x: Int,
        base: Int,
    ) {
        val part = Picture(width, height)
        val tall = manholeHalf * COVER_SIZE / PERCENT + HALF
        val wide = max(COVER_MIN_WIDE, tall * COVER_WIDE)
        val thick = sized(COVER_THICK, 1)
        val cy = base - tall
        val cx = x + wide
        for (y in (cy - tall).toInt() - 1..base) {
            // It leans back: its top a little further over than its foot.
            val lean = (base - y) * COVER_LEAN
            for (px in (cx - wide).toInt() - 1..(cx + wide + lean).toInt() + thick + 1) {
                val oy = (y + HALF - cy) / tall
                val face = (px + HALF - cx - lean) / wide
                val rim = (px + HALF - cx - lean - thick) / wide
                part[px, y] =
                    when {
                        face * face + oy * oy <= 1 -> {
                            when {
                                abs(oy) < COVER_BAR -> metal.shade
                                face < 0 -> metal.lit
                                else -> metal.base
                            }
                        }

                        rim * rim + oy * oy <= 1 -> {
                            metal.shade
                        }

                        else -> {
                            continue
                        }
                    }
            }
        }
        outline(part)
        out.draw(part, 0, 0)
    }

    /** The props on the pavement: a lollipop tree, a corkscrew tree and a squiggly fence, in front of the houses. */
    private fun props(out: Picture) {
        val tree = buildings.first().footX - sized(TREE_IN)
        lollipop(out, tree, streetAt(tree) + 1)
        val cork = buildings.last().footX + sized(TREE_IN)
        corkscrew(out, cork, streetAt(cork) + 1)
        if (buildings.size > LAMP_HOUSE + 1) {
            val house = buildings[LAMP_HOUSE + 1]
            fence(out, house.left + sized(FENCE_IN), house.right - sized(FENCE_OUT))
        }
    }

    /** A lollipop tree: a thin wavy trunk and a round crown with a candy swirl, its foot on row [base]. */
    private fun lollipop(
        out: Picture,
        x: Int,
        base: Int,
    ) {
        val part = Picture(width, height)
        val tall = sized(LOLLIPOP_TALL, 4)
        val r = sized(LOLLIPOP_RADIUS, 2).toFloat()
        val trunk =
            spine(x + HALF, base.toFloat(), tall.toFloat(), { t -> TRUNK_WAVE * sin(2 * PI.toFloat() * t) }, { TRUNK })
        tube(part, trunk) { _, _, _, _ -> bark }
        val cx = trunk.xs.last()
        val cy = trunk.ys.last() - r + 1
        for (y in (cy - r).toInt() - 1..(cy + r).toInt() + 1) {
            for (px in (cx - r).toInt() - 1..(cx + r).toInt() + 1) {
                val dx = px + HALF - cx
                val dy = y + HALF - cy
                val d = sqrt(dx * dx + dy * dy)
                if (d > r) continue
                // The swirl: an arm winding out from the middle.
                val turn = atan2(dy, dx) / (2 * PI.toFloat()) + d / SWIRL
                val swirl = Math.floorMod((turn * SWIRL_STEPS).roundToInt(), SWIRL_STEPS) < SWIRL_STEPS * SWIRL_ARM
                part[px, y] = if (swirl) candy.shade else lit(candy, dx / r, dy / r)
            }
        }
        outline(part)
        out.draw(part, 0, 0)
    }

    /** A corkscrew tree: three balls of leaves, each smaller, twisting up a trunk, its foot on row [base]. */
    private fun corkscrew(
        out: Picture,
        x: Int,
        base: Int,
    ) {
        val part = Picture(width, height)
        val tall = sized(CORKSCREW_TALL, 6)
        val trunk =
            spine(
                x + HALF,
                base.toFloat(),
                tall.toFloat(),
                { t -> CORKSCREW_LEAN * sin(3 * PI.toFloat() * t) },
                { TRUNK },
            )
        tube(part, trunk) { _, _, _, _ -> bark }
        BALLS.forEachIndexed { k, (along, size) ->
            val i = (along * (trunk.xs.size - 1)).toInt()
            val r = max(MIN_BALL, size * scale)
            val cx = trunk.xs[i] + (if (k % 2 == 0) -1 else 1) * r * BALL_SHIFT
            val cy = trunk.ys[i]
            for (y in (cy - r).toInt() - 1..(cy + r).toInt() + 1) {
                for (px in (cx - r).toInt() - 1..(cx + r).toInt() + 1) {
                    val dx = px + HALF - cx
                    val dy = y + HALF - cy
                    if (dx * dx + dy * dy <= r * r) part[px, y] = lit(leafy, dx / r, dy / r)
                }
            }
        }
        outline(part)
        out.draw(part, 0, 0)
    }

    /** A squiggly fence from [from] to [to]: pickets of every height, leaning this way and that, on a wavy rail. */
    private fun fence(
        out: Picture,
        from: Int,
        to: Int,
    ) {
        val part = Picture(width, height)
        val tall = sized(FENCE_TALL, 3)
        for (x in from..to) {
            val base = streetAt(x) + 1
            val rail = base - tall / 2 + (sin(x * RAIL_WAVE) * RAIL_SWING).roundToInt()
            part[x, rail] = trim.base
            if ((x - from) % sized(PICKET_GAP, 2) == 0) {
                val lean = (hash(LEANS, x.toLong()) - 1) * PICKET_LEAN
                val picket =
                    spine(
                        x + HALF,
                        base + 1f,
                        tall + hash(LEANS, x.toLong(), 1).toFloat(),
                        { t -> lean * t },
                        { PICKET },
                    )
                tube(part, picket) { t, across, _, _ -> if (t > PICKET_TIP || across < 0) trim.lit else trim.base }
            }
        }
        outline(part)
        out.draw(part, 0, 0)
    }

    // ---- What moves ----

    /** Whether the props are drawn big: on a phone and bigger, not on a short, wide screen. */
    private val bigProps = scale >= BIG_PROPS

    /** The mailbox on its spring: squashed, at rest, stretched and stretched more; all as big, foot at the bottom. */
    val mailboxLooks: List<Picture> = SPRINGS.map { mailbox(sized(it.toFloat(), 2)) }

    private fun mailbox(coil: Int): Picture {
        val box =
            picture(
                mapOf(
                    'o' to edge(mail.base),
                    'L' to mail.lit,
                    'm' to mail.base,
                    'S' to mail.shade,
                    'f' to flag,
                    'k' to metal.lit,
                ),
                *if (bigProps) MAILBOX else SMALL_MAILBOX,
            )
        val out = Picture(box.width + 2, box.height + sized(SPRINGS.last().toFloat(), 2) + 2)
        val foot = out.height - 1
        val springX = box.width / 2f
        val spring =
            spine(
                springX,
                foot + 1f,
                coil.toFloat(),
                { t -> COIL * sign(sin(PI.toFloat() * t * coil / 2 + HALF)) },
                { SPRING },
            )
        tube(out, spring) { _, across, _, _ -> if (across < 0) metal.lit else metal.base }
        outline(out)
        out.draw(box, 0, foot - coil - box.height + 2)
        return out
    }

    /** The street lamp bent like a question mark, swaying from left to right; its lantern hangs from the hook. */
    val lampLooks: List<Picture> = List(SWAYS) { lamp((it - SWAYS / 2).toFloat() / (SWAYS / 2)) }

    /** The lamp swayed [sway] (-1 to 1); every look is as big, with its foot at the bottom middle. */
    private fun lamp(sway: Float): Picture {
        val length = sized(LAMP_POST, 8).toFloat()
        val out = Picture(sized(LAMP_WIDTH, 9), (length * LAMP_RISE).roundToInt())
        val post =
            spine(
                out.width / 2f - sized(LAMP_HOOK),
                out.height.toFloat(),
                length,
                { t -> sway * LAMP_SWAY * t * t + HOOK_TURN * smooth(HOOK_FROM, 1f, t) },
                { t -> if (t < LAMP_FOOT) max(1f, POST_FOOT * scale) else max(HALF, POST * scale) },
            )
        tube(out, post) { _, across, _, _ -> if (across < -HALF) metal.lit else metal.shade }
        outline(out)
        val lantern =
            picture(
                mapOf('o' to edge(metal.base), 'y' to light, 'g' to glow, 'c' to metal.base),
                *if (bigProps) LANTERN else SMALL_LANTERN,
            )
        out.draw(lantern, post.xs.last().roundToInt() - lantern.width / 2, post.ys.last().roundToInt())
        return out
    }

    /** The weathervane: an arrow on a pole turning in the wind, from pointing right to edge on to pointing left. */
    val vaneLooks: List<Picture> = List(VANE_LOOKS) { vane(cos(PI.toFloat() * it / (VANE_LOOKS - 1))) }

    /** The vane's arrow pointing [facing] (1 right, -1 left, 0 straight at us), with its feathers and its head. */
    private fun vane(facing: Float): Picture {
        val long = sized(VANE_REACH, 2)
        val pole = sized(VANE_POLE, 2)
        val out = Picture(long * 2 + 5, pole + 6)
        val mid = out.width / 2
        val arrow = 2
        for (y in arrow + 1 until out.height) out[mid, y] = metal.base
        val reach = (long * abs(facing)).roundToInt()
        val dir = if (facing >= 0) 1 else -1
        for (x in mid - reach..mid + reach) out[x, arrow] = metal.lit
        if (reach > 0) {
            // The head pointing the way it faces; the feathered tail the other way.
            out[mid + dir * reach, arrow - 1] = flag
            out[mid + dir * reach, arrow + 1] = flag
            out[mid + dir * (reach + 1), arrow] = flag
            out[mid - dir * reach, arrow - 1] = flag
            out[mid - dir * (reach - 1), arrow - 1] = flag
            out[mid - dir * reach, arrow + 1] = flag
        } else {
            out[mid, arrow - 1] = flag
            out[mid, arrow + 1] = flag
        }
        outline(out)
        return out
    }

    /** The washing's line between the first two houses: the rope, where it starts and where each piece hangs. */
    private class Laundry(
        val rope: Picture,
        val x: Int,
        val y: Int,
        val pegs: List<Pair<Int, Int>>,
    )

    /** The washing: a shirt, a sock and spotty shorts, each hanging, blown and blown more. */
    val washingLooks: List<List<Picture>> =
        WASHING.map { piece ->
            piece.map { rows ->
                picture(
                    mapOf(
                        'o' to edge(trim.shade),
                        'a' to mail.shade,
                        'A' to trim.lit,
                        'b' to leafy.base,
                        'B' to leafy.lit,
                        'c' to candy.base,
                        'C' to trim.base,
                    ),
                    *rows,
                )
            }
        }

    private val laundry: Laundry? =
        run {
            if (small || tiny || buildings.size < 2) return@run null
            val a = buildings[0]
            val b = buildings[1]
            val row = max(a.wallTop, b.wallTop) + sized(LINE_DOWN, 1)
            val x0 = a.rightAt(row) + 1
            val x1 = b.leftAt(row) - 1
            if (x1 - x0 < LINE_MIN || x0 < 0) return@run null
            val sag = sized(LINE_SAG, 1)
            val rope = Picture(x1 - x0 + 1, sag + 2)
            val dips =
                IntArray(rope.width) { x ->
                    val t = x.toFloat() / max(1, rope.width - 1)
                    (4 * t * (1 - t) * sag).roundToInt()
                }
            dips.forEachIndexed { x, dip -> rope[x, dip] = edge(trim.shade) }
            val pegs =
                WASHING.indices.map { k ->
                    val x = (rope.width * (k + 1)) / (WASHING.size + 1)
                    x0 + x - washingLooks[k][0].width / 2 to row + dips[x]
                }
            Laundry(rope, x0, row, pegs)
        }

    /** A smoke ring as it rises: small and round, wider, widest, then breaking up. */
    val smokeLooks: List<Picture> = RINGS.map { picture(mapOf('s' to smoke, 'S' to smokeShade), *it) }

    /** A crooked crescent moon, on a dark night only. */
    val moonLooks: List<Picture> = if (!tones.dark || tiny) emptyList() else listOf(crescent())

    private fun crescent(): Picture {
        val r = sized(MOON_RADIUS, 3).toFloat()
        val size = (r * 2).toInt() + 3
        val out = Picture(size, size)
        val c = size / 2f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = x + HALF - c
                val dy = y + HALF - c
                val ex = dx - r * MOON_CUT_X
                val ey = dy - r * MOON_CUT_Y
                val inside = dx * dx + dy * dy <= r * r
                val bitten = ex * ex + ey * ey <= r * r * MOON_CUT * MOON_CUT
                if (inside && !bitten) out[x, y] = if (dx + dy > r * MOON_SHADE_FROM) moonShade else moon
            }
        }
        outline(out)
        return out
    }

    /** A cartoon star, twinkling: big and small; on a dark night only. */
    val starLooks: List<Picture> =
        if (!tones.dark ||
            tiny
        ) {
            emptyList()
        } else {
            STARS.map { picture(mapOf('s' to star), *it) }
        }

    /** Where the stars are: here and there above the roofs. */
    private val starSpots: List<Pair<Int, Int>> =
        List(max(1, width / STAR_GAP)) { i ->
            val n = i.toLong()
            (i * STAR_GAP + hash(STAR_GAP, n, 1)) to top + hash(max(1, room * STAR_ROWS / PERCENT), n, 2)
        }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            if (moonLooks.isNotEmpty()) sky(step, calm)
            val out = tentacle(step, motion)
            out?.takeIf { it.first.after == TOWN_LAYER }?.let { add(it.second) }
            laundry?.let { washing(it, step, lively) }
            vane(step, calm)
            if (lively) smoke(step)
            props(step, calm, lively)
            out?.takeIf { it.first.after == FRONT_LAYER }?.let {
                add(it.second)
                add(PlacedPicture(lip, lipX, lipY, FRONT_LAYER))
            }
        }

    /** The moon and the stars over the roofs, the stars twinkling now and then. */
    private fun MutableList<PlacedPicture>.sky(
        step: Long,
        calm: Boolean,
    ) {
        val m = moonLooks[0]
        add(PlacedPicture(m, width * MOON_AT / PERCENT - m.width / 2, top + 1, BackdropLayer.BEFORE_ALL))
        starSpots.forEachIndexed { i, (x, y) ->
            val twinkle = calm && hash(TWINKLE, i.toLong(), step / TWINKLE_STEPS) == 0
            val look = starLooks[if (twinkle) 1 else 0]
            add(PlacedPicture(look, x - look.width / 2, y, BackdropLayer.BEFORE_ALL))
        }
    }

    /** The washing on its line, hanging still, or (lively) flapping in the wind, each piece a beat after the last. */
    private fun MutableList<PlacedPicture>.washing(
        laundry: Laundry,
        step: Long,
        lively: Boolean,
    ) {
        add(PlacedPicture(laundry.rope, laundry.x, laundry.y, TOWN_LAYER))
        laundry.pegs.forEachIndexed { k, (x, y) ->
            val looks = washingLooks[k]
            val flap =
                if (lively) {
                    (
                        (
                            sin(
                                2 * PI * (step + k * FLAP_LAG) / FLAP,
                            ) + 1
                        ) / 2 * (looks.size - 1)
                    ).roundToInt()
                } else {
                    0
                }
            add(PlacedPicture(looks[flap], x, y, TOWN_LAYER))
        }
    }

    /** The weathervane on the onion dome, swinging slowly back and forth. */
    private fun MutableList<PlacedPicture>.vane(
        step: Long,
        calm: Boolean,
    ) {
        if (small || tiny) return
        val house = buildings.firstOrNull { it.shape.design.roof == Roof.Onion } ?: return
        val swing = if (calm) (sin(2 * PI * step / VANE_PERIOD) + 1) / 2 else 0.0
        val look = vaneLooks[(swing * (VANE_LOOKS - 1)).roundToInt()]
        add(PlacedPicture(look, house.tip.first - look.width / 2, house.tip.second - look.height + 1, TOWN_LAYER))
    }

    /** Smoke rings puffing from each chimney, rising and drifting, growing and breaking up. */
    private fun MutableList<PlacedPicture>.smoke(step: Long) {
        buildings.forEachIndexed { i, house ->
            val (cx, cy) = house.chimney ?: return@forEachIndexed
            val since = step + i * RING_OFFSET
            repeat((RING_LIFE + RING_EVERY - 1) / RING_EVERY) { n ->
                val age = (since % RING_EVERY + n * RING_EVERY).toInt()
                if (age >= RING_LIFE) return@repeat
                val look = smokeLooks[age * smokeLooks.size / RING_LIFE]
                val sway = (sin(age * RING_SWAY) * RING_SWING).roundToInt()
                val x = cx + age / RING_DRIFT + sway - look.width / 2
                val y = cy - look.height - age / RING_CLIMB
                if (y > top) add(PlacedPicture(look, x, y, TOWN_LAYER))
            }
        }
    }

    /** The lamp and the mailbox on the pavement: the lamp swaying while lively, the mailbox boinging now and then. */
    private fun MutableList<PlacedPicture>.props(
        step: Long,
        calm: Boolean,
        lively: Boolean,
    ) {
        if (small || tiny || buildings.size < 2) return
        lampX?.let { x ->
            val sway =
                if (lively) ((sin(2 * PI * step / LAMP_PERIOD) + 1) / 2 * (SWAYS - 1)).roundToInt() else SWAYS / 2
            val lamp = lampLooks[sway]
            add(PlacedPicture(lamp, x - lamp.width / 2, streetAt(x) + 2 - lamp.height, FRONT_LAYER))
        }
        val boxX = mailX ?: return
        val bounce = if (calm) BOING[min(BOING.size - 1, (step % BOING_PERIOD).toInt() / BOING_STEPS)] else REST
        val box = mailboxLooks[bounce]
        add(PlacedPicture(box, boxX - box.width / 2, streetAt(boxX) + 2 - box.height, FRONT_LAYER))
    }

    /** A house's design at full size: its walls, roof, chimney, colours, door and windows. */
    private class Design(
        val foot: Float,
        val crown: Float,
        val tall: Float,
        val lean: Float,
        val bulge: Float,
        val wobble: Float,
        val roof: Roof,
        val roofTall: Float,
        val eave: Float,
        val flop: Float,
        val droop: Float,
        val stack: Stack,
        val stackAt: Float,
        val stackTall: Float,
        val wall: Long,
        val roofColor: Long,
        val stackColor: Long,
        val door: Long,
        val doorAt: Float,
        val doorWide: Float,
        val doorTall: Float,
        val windows: List<Window>,
    )

    /** A window: its middle across and down the walls (0 to 1), its size at full scale, its kind and its tilt. */
    private class Window(
        val u: Float,
        val v: Float,
        val w: Float,
        val h: Float,
        val kind: Kind,
        val tilt: Float,
    )

    private enum class Kind { Square, Round, Arch }

    private enum class Roof { Hat, Onion, Gable }

    private enum class Stack { None, Kinked, Corkscrew }

    /** A key pose of a peek, at step [at]: how far out (of its reach), how fat, how it leans, bends, curls and waves. */
    private class Key(
        val at: Int,
        val out: Float,
        val girth: Float,
        val lean: Float,
        val bend: Float,
        val curl: Float,
        val wave: Float = 0f,
        val phase: Float = 0f,
    )

    private companion object {
        // ---- Rows ----
        const val MIN_QUIET = 3
        const val QUIET_SHARE = 0.12f
        const val MIN_STREET = 2
        const val STREET_SHARE = 0.18f

        /** The rows above the pavement on a phone, where the town is drawn at full size. */
        const val FULL_ROOM = 125f
        const val TINY_WIDTH = 30
        const val TINY_ROOM = 16
        const val SMALL_WIDTH = 90
        const val SMALL_ROOM = 34

        // ---- Colours ----
        const val MAX_CHANNEL = 0xFF
        const val OPAQUE = 0xFF000000L
        const val RED = 16
        const val GREEN = 8

        /** The night paint: each channel this much as bright, blue lifted a little; the tentacle's less dark. */
        val NIGHT = listOf(0.42f, 0.42f, 0.62f)
        val STAR_NIGHT = listOf(0.95f, 0.68f, 0.72f)
        const val NIGHT_LIFT = 18

        /** A surface lit is this much brighter, in the shade this much darker. */
        const val LIT = 1.35f
        const val SHADE = 0.62f

        /** How much of its colour the town loses, and the weights of a colour's grey. */
        const val MUTE = 0.38f
        const val NIGHT_MUTE = 0.55f
        const val LUMA_R = 0.299f
        const val LUMA_G = 0.587f
        const val LUMA_B = 0.114f

        /** An outline is its fill this much as bright, with this much of the sky in it. */
        const val EDGE_DARK = 0.5f
        const val EDGE_SKY = 0.18f

        /** The far roofs are this much lost in the sky. */
        const val FAR_HAZE = 0.5f
        const val FAR_FILL = 0xFF7A58A0
        const val FAR_LIT = 0xFF9C7CC0
        const val LIGHT = 0xFFFFE27A
        const val GLOW = 0xFFF08A3A
        const val TRIM = 0xFFE8D0A0
        const val GLASS = 0xFF26304E
        const val GLINT = 0xFF6A88B8
        const val PAVEMENT = 0xFF7A6A96
        const val COBBLE = 0xFF5E4C72
        const val COBBLE_GAP = 0xFF2A1E36
        const val COBBLE_WARM = 0xFF6E4C6A
        const val COBBLE_COOL = 0xFF4E4C7A
        const val GROUND = 0xFF241A30
        const val METAL = 0xFF2E6070
        const val LEAF = 0xFF2A9A6A
        const val CANDY = 0xFFD0307A
        const val BARK = 0xFF5A3040
        const val SMOKE = 0xFFD8C8F0
        const val SMOKE_SHADE = 0xFFA090C8
        const val MOON = 0xFFFFF0A0
        const val MOON_SHADE = 0xFFE0B860
        const val STAR = 0xFFFFF4C0
        const val MAIL = 0xFF2A64D8
        const val FLAG = 0xFFE83A2A
        const val BODY = 0xFFA44034
        const val BELLY = 0xFFE07858
        const val SUCKER = 0xFFFFC8A0
        const val SUCKER_RIM = 0xFF8C2E26

        const val TEAL = 0xFF0E8C84
        const val MUSTARD = 0xFFC48418
        const val VIOLET = 0xFF4E3CD4
        const val MAGENTA = 0xFFBC2A7C
        const val BLUE = 0xFF2468C8

        // ---- Drawing ----
        const val SAMPLES = 2f
        const val HALF = 0.5f
        const val MIN_RADIUS = 0.55f
        const val MIN_NORMAL = 0.0001f
        const val LIGHT_X = 0.75f
        const val LIGHT_Y = 0.66f
        const val HIGHLIGHT = 0.45f
        const val SHADOW = -0.35f

        // ---- Houses ----
        const val MIN_TALL = 4
        const val LEAN_CURVE = 1.6f
        const val MARGIN = 4
        const val LIT_WALL = 2f
        const val SHADE_WALL = 3f
        const val EAVE_SHADOW = 2f
        const val BRICK_PATCHES = 2
        const val PERCENT = 100
        const val BRICK_FROM = 0.2f
        const val BRICK_SPAN = 0.55f
        val BRICK = listOf("lbb.lbb", ".lbb...")
        const val DARK_WINDOWS = 4
        const val WINDOW_SIZE = 1.3f
        const val GLOW_FROM = 0.6f

        const val HAT_LENGTH = 1.35f
        const val HAT_FLOP = 2.3f
        const val HAT_BEND = 0.35f
        const val TIP = 0.6f
        const val HAT_TAPER = 1.1f
        const val SHINGLE = 4
        const val RING_ACROSS = 0.8f
        const val ONION_FLICK = 3f
        const val ONION_POINT = 0.6f
        const val ONION_BASE = 0.85f
        const val ONION_BULGE = 0.45f
        const val ONION_SHARP = 1.6f
        const val GORE = 0.45f
        const val GORE_WIDE = 0.1f
        const val GABLE_SAG = 1.5f
        const val CURL_UP = 1f
        const val GABLE_SKEW = 1.3f
        const val GABLE_LIT = 0.4f
        const val GABLE_SHADE = 0.45f

        const val STACK_IN = 0.8f
        const val STACK_FROM = 0.45f
        const val MIN_STACK = 0.9f
        const val STACK_RADIUS = 1.8f
        const val CORK = 0.55f
        const val CORK_TURNS = 2.2f
        const val POT = 0.9f
        const val POT_LIP = 0.8f
        const val BAND = 3
        val KINKS = listOf(0.35f, -0.5f, 0.4f)

        const val MIN_SCALE = 0.05f
        const val TINY_AT = 0.36f
        const val SMALL_HOUSES = 3
        const val SMALL_ALLEY = 1.6f
        const val SINK = 4
        const val WASHING_ALLEY = 11f
        const val STREET_WAVE = 2.4
        const val STREET_PERIOD = 90.0
        const val TINY_HEADROOM = 2f
        const val TINY_DESIGN = 6
        const val TINY_WIDE = 0.6f
        const val TINY_REACH = 1.2f
        const val MIN_ALLEY = 2
        const val ALLEY = 7f
        const val MAX_HOUSES = 16
        val DESIGN_ORDER = listOf(0, 1, 2, 3, 4, 5)

        val DESIGNS =
            listOf(
                // A teal stilt of a tower under a floppy hat, with a corkscrew chimney.
                Design(
                    20f,
                    13f,
                    46f,
                    6f,
                    3f,
                    1.5f,
                    Roof.Hat,
                    24f,
                    3f,
                    1f,
                    2f,
                    Stack.Corkscrew,
                    0.25f,
                    10f,
                    TEAL,
                    MAGENTA,
                    MUSTARD,
                    VIOLET,
                    0.55f,
                    6f,
                    10f,
                    listOf(
                        Window(0.5f, 0.14f, 5f, 5f, Kind.Round, 0f),
                        Window(0.3f, 0.4f, 4f, 7f, Kind.Arch, -0.25f),
                        Window(0.62f, 0.64f, 6f, 5f, Kind.Square, -0.2f),
                    ),
                ),
                // A fat mustard shop squatting under a sagging gable, with a kinked chimney.
                Design(
                    34f,
                    28f,
                    30f,
                    -2f,
                    4f,
                    0f,
                    Roof.Gable,
                    17f,
                    4f,
                    -4f,
                    2f,
                    Stack.Kinked,
                    0.78f,
                    13f,
                    MUSTARD,
                    VIOLET,
                    MAGENTA,
                    MAGENTA,
                    0.74f,
                    8f,
                    13f,
                    listOf(
                        Window(0.3f, 0.62f, 11f, 8f, Kind.Square, 0.15f),
                        Window(0.62f, 0.22f, 4f, 6f, Kind.Arch, 0.3f),
                    ),
                ),
                // A violet house, top-heavy on a skinny foot, under an onion dome.
                Design(
                    16f,
                    30f,
                    40f,
                    3f,
                    -3f,
                    2f,
                    Roof.Onion,
                    22f,
                    2f,
                    -1f,
                    1f,
                    Stack.None,
                    0f,
                    0f,
                    VIOLET,
                    TEAL,
                    TEAL,
                    MUSTARD,
                    0.5f,
                    6f,
                    9f,
                    listOf(
                        Window(0.28f, 0.14f, 5f, 5f, Kind.Round, 0f),
                        Window(0.62f, 0.38f, 7f, 5f, Kind.Square, -0.15f),
                        Window(0.34f, 0.62f, 3f, 4f, Kind.Arch, 0.2f),
                    ),
                ),
                // A magenta house leaning the other way under a floppy hat, with a kinked chimney.
                Design(
                    26f,
                    18f,
                    38f,
                    -8f,
                    2f,
                    -2f,
                    Roof.Hat,
                    20f,
                    3f,
                    -1f,
                    2f,
                    Stack.Kinked,
                    0.7f,
                    9f,
                    MAGENTA,
                    MUSTARD,
                    TEAL,
                    TEAL,
                    0.4f,
                    7f,
                    11f,
                    listOf(
                        Window(0.35f, 0.18f, 4f, 4f, Kind.Square, 0.3f),
                        Window(0.32f, 0.44f, 5f, 5f, Kind.Round, 0f),
                        Window(0.7f, 0.58f, 5f, 7f, Kind.Arch, -0.2f),
                    ),
                ),
                // A blue barrel of a house under a skewed gable, with a corkscrew chimney.
                Design(
                    24f,
                    20f,
                    34f,
                    4f,
                    5f,
                    1f,
                    Roof.Gable,
                    20f,
                    3f,
                    5f,
                    2f,
                    Stack.Corkscrew,
                    0.3f,
                    12f,
                    BLUE,
                    MAGENTA,
                    MUSTARD,
                    MUSTARD,
                    0.6f,
                    6f,
                    10f,
                    listOf(
                        Window(0.3f, 0.2f, 5f, 6f, Kind.Arch, 0.2f),
                        Window(0.32f, 0.52f, 6f, 5f, Kind.Square, -0.3f),
                        Window(0.72f, 0.4f, 4f, 4f, Kind.Round, 0f),
                    ),
                ),
                // A twisty teal house under a violet onion, with a kinked chimney.
                Design(
                    22f,
                    24f,
                    42f,
                    -4f,
                    1f,
                    3f,
                    Roof.Onion,
                    18f,
                    2f,
                    1f,
                    1f,
                    Stack.Kinked,
                    0.75f,
                    10f,
                    TEAL,
                    VIOLET,
                    MAGENTA,
                    MAGENTA,
                    0.35f,
                    6f,
                    10f,
                    listOf(
                        Window(0.3f, 0.16f, 4f, 5f, Kind.Arch, -0.2f),
                        Window(0.28f, 0.46f, 5f, 6f, Kind.Square, 0.25f),
                        Window(0.7f, 0.34f, 5f, 5f, Kind.Round, 0f),
                    ),
                ),
                // For the smallest previews: a squat teal house with a big lit window under a floppy hat.
                Design(
                    48f,
                    36f,
                    32f,
                    4f,
                    3f,
                    0f,
                    Roof.Hat,
                    28f,
                    4f,
                    1.2f,
                    2f,
                    Stack.None,
                    0f,
                    0f,
                    TEAL,
                    MAGENTA,
                    MAGENTA,
                    VIOLET,
                    0.7f,
                    14f,
                    18f,
                    listOf(Window(0.3f, 0.45f, 12f, 12f, Kind.Square, 0f)),
                ),
            )

        // ---- The tentacle's spots ----
        const val MANHOLE_SHIFT = 8f
        const val MANHOLE_DOWN = 45
        const val MANHOLE_HALF = 14f
        const val MANHOLE_TALL = 4f
        const val COVER_GAP = 3f
        const val COVER_SIZE = 70
        const val COVER_THICK = 2f
        const val COVER_WIDE = 0.5f
        const val COVER_MIN_WIDE = 2f
        const val COVER_LEAN = 0.15f
        const val COVER_BAR = 0.14f
        const val SIDEWALK = 4f
        const val SPOT_EDGE = 3
        const val MAX_ALLEYS = 3
        const val TOWN_LAYER = 1
        const val FRONT_LAYER = 2

        // ---- The tentacle ----
        const val MIN_REACH = 4
        const val REACH_ROOM = 4

        /** The tallest the tentacle stretches, of its reach: so far it still keeps below the middle. */
        const val TALLEST = 1.3f

        /** The share of the room the tentacle stands in, all out: the star, but not over the whole town. */
        const val TENTACLE_SHARE = 0.8f

        /** The fattest the tentacle squashes, in its girth. */
        const val FATTEST = 1.25f
        const val MIN_FOOT = 1.2f
        const val FOOT_SHARE = 0.13f
        const val STEPS = 12f
        const val PHASES = 8
        const val CURL_FROM = 0.45f
        const val CURL_POWER = 2.2f
        const val CURL_TURN = 4.2f
        const val WAVE_LENGTH = 0.9f
        const val TIP_RADIUS = 0.7f
        const val TENTACLE_TAPER = 0.9f
        const val BELLY_SIDE = 0.4f

        /** How far apart the tentacle's discs are drawn, in its thickness there. */
        const val THIN = 0.3f

        /** The suckers: from and to how far along, where it is thick enough; how far apart, where and how big. */
        const val SUCKERS_FROM = 0.12f
        const val SUCKERS_TO = 0.85f
        const val MIN_SUCKER = 1.6f
        const val SUCKER_SPACING = 2.3f
        const val SUCKER_AT = 0.5f
        const val SUCKER_SIZE = 0.24f
        const val MIN_CUP = 0.6f
        const val RIM_WIDE = 0.9f
        const val MIN_SHUFFLED = 3
        const val CALM_AWAY = 1200
        const val LIVELY_AWAY = 500

        /** Out of the manhole, leaning over to the left with its tip curled right round. */
        val STILL = Key(0, 1f, 1f, -0.3f, 1.1f, 1.25f)

        /**
         * A calm peek: the tip comes up and looks one way and the other; then all of it, stretching up and settling;
         * it leans to look round one way and the other, does a double take, crouches and ducks away.
         */
        val CALM =
            listOf(
                Key(0, 0f, 1f, 0f, 0f, 1.2f),
                Key(14, 0.3f, 1.05f, 0.1f, 0.1f, 1.3f),
                Key(30, 0.3f, 1.05f, -0.25f, -0.1f, 1.1f),
                Key(44, 0.32f, 1.05f, 0.3f, 0.2f, 1.1f),
                Key(58, 1.1f, 0.88f, 0.05f, 0.05f, 0.55f),
                Key(66, 0.94f, 1.1f, 0.05f, 0.05f, 0.7f),
                Key(72, 1f, 1f, 0.05f, 0.1f, 0.75f),
                Key(92, 1f, 1f, 0.45f, 0.55f, 0.95f),
                Key(112, 1f, 1f, 0.45f, 0.6f, 1f),
                Key(130, 1f, 1f, -0.35f, -0.45f, 0.75f),
                Key(144, 1f, 1f, -0.35f, -0.5f, 0.8f),
                Key(150, 1f, 1f, 0.3f, 0.4f, 0.9f),
                Key(164, 1f, 1f, 0.3f, 0.45f, 0.9f),
                Key(172, 0.86f, 1.15f, 0f, 0.1f, 1.1f),
                Key(180, 0f, 1f, 0f, 0f, 1.3f),
            )

        /**
         * A lively peek: it pops up stretched thin, squashes and bounces, waves, stretches up tall, bounces on its
         * foot, curls right over leaning out, waves goodbye and zips down.
         */
        val LIVELY =
            listOf(
                Key(0, 0f, 1f, 0f, 0f, 0.4f),
                Key(6, 1.25f, 0.78f, 0f, 0f, 0.2f),
                Key(11, 0.82f, 1.25f, 0f, 0.05f, 0.6f),
                Key(16, 1.08f, 0.93f, 0f, 0.05f, 0.5f),
                Key(20, 1f, 1f, 0.1f, 0.15f, 0.7f),
                Key(28, 1f, 1f, 0.2f, 0.2f, 0.6f, 0.5f, 0f),
                Key(76, 1f, 1f, 0.2f, 0.2f, 0.6f, 0.6f, 4f),
                Key(84, 1f, 1f, 0.1f, 0.1f, 0.5f, 0f, 4f),
                Key(98, 1.3f, 0.76f, 0.05f, 0f, 0.15f),
                Key(112, 1.3f, 0.76f, -0.1f, 0f, 0.25f, 0.25f, 1f),
                Key(120, 0.8f, 1.25f, 0f, 0.1f, 0.8f),
                Key(127, 1.15f, 0.88f, 0f, 0.1f, 0.7f),
                Key(134, 0.82f, 1.22f, 0f, 0.1f, 0.8f),
                Key(141, 1.12f, 0.9f, 0f, 0.1f, 0.7f),
                Key(148, 0.88f, 1.15f, 0f, 0.1f, 0.8f),
                Key(154, 1f, 1f, 0.15f, 0.2f, 0.9f),
                Key(170, 1f, 1f, 0.55f, 0.7f, 1.4f),
                Key(190, 1f, 1f, 0.55f, 0.75f, 1.5f),
                Key(200, 1f, 1f, -0.2f, -0.2f, 0.8f, 0.4f, 0f),
                Key(216, 1f, 1f, -0.2f, -0.2f, 0.8f, 0.4f, 2f),
                Key(222, 0.8f, 1.2f, 0f, 0f, 1f),
                Key(228, 0f, 1f, 0f, 0f, 1.2f),
            )

        // ---- The far roofs ----
        const val FAR_BASE = 6f
        const val MIN_FAR_GAP = 6
        const val FAR_GAP = 20f
        const val FAR_JITTER = 6f
        const val FAR_HALF = 5
        const val FAR_HALF_SPREAD = 4
        const val FAR_TALL = 13
        const val FAR_TALL_SPREAD = 12
        const val FAR_KINDS = 3
        const val FAR_STEEP = 1
        const val FAR_CHIMNEY = 2
        const val FAR_RIDGE = 0.8f
        const val FAR_EAVE = 1
        const val FAR_WALLS = 0.5f
        const val FAR_STEEP_WALLS = 0.35f
        const val FAR_STEEP_WALL = 0.75f
        const val FAR_SAG = 0.12f
        const val FAR_STACK_AT = 0.3f
        const val FAR_STACK = 2
        const val FAR_STACK_TALL = 0.75f
        const val FAR_WINDOW_UP = 0.25f
        const val FAR_DRIFT = 24

        // ---- The front ----
        const val SLAB_LEAN = 1
        const val SLAB = 7f
        const val COBBLE_TALL = 3f
        const val COBBLE_TALL_MAX = 6f
        const val COBBLE_WOBBLE = 1.7f
        const val COBBLE_SWAY = 2f
        const val RIM = 1.5f
        const val RIM_OUT = 0.35f
        const val TREE_IN = 4f
        const val FENCE_IN = 3f
        const val FENCE_OUT = 3f
        const val LOLLIPOP_TALL = 24f
        const val LOLLIPOP_RADIUS = 8f
        const val TRUNK_WAVE = 0.25f
        const val TRUNK = 0.8f
        const val SWIRL = 3.2f
        const val SWIRL_STEPS = 12
        const val SWIRL_ARM = 0.35f
        const val CORKSCREW_TALL = 28f
        const val CORKSCREW_LEAN = 0.3f
        val BALLS = listOf(0.45f to 7f, 0.72f to 5.5f, 0.95f to 4f)
        const val MIN_BALL = 1.5f
        const val BALL_SHIFT = 0.35f
        const val FENCE_TALL = 9f
        const val RAIL_WAVE = 0.6f
        const val RAIL_SWING = 1.2f
        const val PICKET_GAP = 3f
        const val PICKET_LEAN = 0.25f
        const val PICKET = 0.6f
        const val PICKET_TIP = 0.85f
        const val LEANS = 3

        // ---- What moves ----

        /** From this scale up, the props are drawn in their big looks. */
        const val BIG_PROPS = 0.7f
        val SPRINGS = listOf(5, 8, 11, 13)
        const val REST = 1
        const val COIL = 1.1f
        const val SPRING = 0.6f
        val MAILBOX =
            arrayOf(
                "..ooooooo..ooo",
                ".oLLmmmmSo.ofo",
                "oLmmmmmmmSoofo",
                "oLooooooomSoko",
                "oLmmmmmmmSooko",
                "oLmmmmmmmSooko",
                "oLmmmmmmmSoooo",
                "oooooooooooo..",
            )
        val SMALL_MAILBOX = arrayOf(".ooo.o", "oLmSof", "oLmSoo", "ooooo.")
        val BOING = listOf(1, 0, 0, 3, 3, 2, 1, 0, 1, 2, 2, 1, 1)
        const val BOING_STEPS = 2
        const val BOING_PERIOD = 200L

        const val SWAYS = 5
        const val LAMP_WIDTH = 26f
        const val LAMP_POST = 58f
        const val LAMP_RISE = 0.78f
        const val LAMP_HOOK = 4f
        const val LAMP_SWAY = 0.5f
        const val HOOK_TURN = 3.7f
        const val HOOK_FROM = 0.62f
        const val LAMP_FOOT = 0.06f
        const val POST_FOOT = 2.2f
        const val POST = 1.1f
        val LANTERN =
            arrayOf("...o...", "..ooo..", ".occco.", "oyyyyyo", "oyyyygo", "oyyyggo", ".occco.", "..ooo..")
        val SMALL_LANTERN = arrayOf(".o.", "oyo", "ogo", ".o.")
        const val LAMP_HOUSE = 2
        const val LAMP_PERIOD = 28

        const val VANE_LOOKS = 5
        const val VANE_REACH = 6f
        const val VANE_POLE = 6f
        const val VANE_PERIOD = 90

        const val LINE_DOWN = 3f
        const val LINE_MIN = 8
        const val LINE_SAG = 3f
        const val FLAP = 10.0
        const val FLAP_LAG = 3

        /** The washing: a striped shirt, a sock and spotty shorts, each hanging, blown and blown more. */
        val WASHING =
            listOf(
                listOf(
                    arrayOf("ooooooo.", "oaAaAao.", "ooaAaoo.", ".oaAao..", ".oaAao..", ".ooooo.."),
                    arrayOf("ooooooo.", "oaAaAao.", ".ooaAaoo", "..oaAao.", "..oaAao.", "..ooooo."),
                    arrayOf("oooooooo", "oaAaAaAo", ".ooaAaAo", "..oooooo", "........", "........"),
                ),
                listOf(
                    arrayOf("oooo..", "oBbo..", "oBbo..", "oBbooo", "oBbbbo", "oooooo"),
                    arrayOf("oooo..", "oBbo..", ".oBbo.", ".oBboo", "..oBbo", "..oooo"),
                    arrayOf("oooooo", "oBbbbo", "oooobo", "...ooo", "......", "......"),
                ),
                listOf(
                    arrayOf("ooooooo.", "ocCccco.", "occcCco.", "oCcocco.", "ooo.ooo."),
                    arrayOf("ooooooo.", "ocCccco.", ".occcCco", ".oCcocco", ".ooo.ooo"),
                    arrayOf("oooooooo", "ocCcccCo", ".occcCco", "..oooooo", "........"),
                ),
            )

        val RINGS =
            listOf(
                arrayOf(".s.", "s.s", ".S."),
                arrayOf(".ss.", "s..s", ".SS."),
                arrayOf(".sss.", "s...s", "S...S", ".SSS."),
                arrayOf(".ss.s.", "s....s", "S....S", ".S.SS."),
                arrayOf("..s...", "s.....", ".....S", "..S..."),
            )
        const val RING_OFFSET = 17
        const val RING_LIFE = 64
        const val RING_EVERY = 20
        const val RING_SWAY = 0.25
        const val RING_SWING = 1.5
        const val RING_DRIFT = 5
        const val RING_CLIMB = 3

        const val MOON_RADIUS = 6f
        const val MOON_CUT = 0.85f
        const val MOON_CUT_X = 0.55f
        const val MOON_CUT_Y = -0.4f
        const val MOON_SHADE_FROM = 0.4f
        const val MOON_AT = 80
        val STARS =
            listOf(
                arrayOf("...s...", "...s...", "..sss..", "sssssss", "..sss..", "...s...", "...s..."),
                arrayOf(".......", ".......", "...s...", "..sss..", "...s...", ".......", "......."),
            )
        const val STAR_GAP = 26
        const val STAR_ROWS = 35
        const val TWINKLE = 5
        const val TWINKLE_STEPS = 6L
    }
}

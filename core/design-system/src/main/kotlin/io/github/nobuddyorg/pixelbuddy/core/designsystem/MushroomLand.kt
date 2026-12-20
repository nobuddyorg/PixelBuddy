package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.NEAR
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mushroom land (#327), as the bright levels of side-scrolling platformers have it: puffy clouds over far round hills,
 * a small castle of towers with pointed roofs on the farthest of them, then rolling green hills with round tops, and in
 * front giant spotted toadstools of different heights and colours, a toadstool cottage with a round door, round windows
 * and a smoking chimney, a golden block floating alone and a ledge of mossy stones running in from the right, and grass
 * with tufts and flowers along the front over the earth of the quiet bottom. Everything is lit from the upper left and
 * outlined in a darker shade of its own colour. Only low toadstools stand on the left, behind home's app names; the
 * tall ones, the cottage, the golden block and the ledge stand from the middle rightwards. Our own drawing: no game's
 * characters, items, castles or art.
 *
 * - Still: one picture, the chimney's smoke at one moment.
 * - Calm: the flowers sway, the chimney smokes, now and then a sparkle glints on the golden block, and from dusk
 *   fireflies wander and blink over the grass.
 * - Lively: the clouds drift; now and then a little sprout-topped puff hops along the ledge and back, and by day
 *   and at dusk birds cross. Rarely, the surprise: a little hooded hero walks out of the cottage, jumps and bumps the
 *   golden block from below, and a coin pops out, spins and falls back in (on small screens just the coin).
 *
 * Every picture is drawn once at construction; a frame only places them.
 */
internal class MushroomLand(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the giant toadstools and the golden block. */
    override val focus: BackdropFocus = BackdropFocus(0.4f, 0.68f, 0.95f, 0.9f)

    private val width = area.width
    private val height = area.height

    // ---- Rows and sizes ----

    /** The first row of the quiet bottom: only still earth, for the app list. */
    val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The first row the world may use: just below the middle of the screen. */
    val top: Int = height / 2 + 1 + lowered(QUIET_SHARE, MIN_QUIET)

    private val room: Int = max(1, quiet - top)

    /** The grass's top, a little over the quiet bottom. */
    val ground: Int = quiet - (room / GROUND_SHARE).coerceIn(1, GROUND_UP)

    /** How big the scene is drawn: 1 on a phone, less where there is less room. */
    private val scale: Float = ((ground - top).toFloat() / FULL_ROOM).coerceAtMost(1f)

    /** The scene keeps to [MAX_SCENE] columns in the middle of a wide screen; the hills and the grass go on. */
    private val sceneWide = min(width, MAX_SCENE)
    private val sceneLeft = (width - sceneWide) / 2

    /** The smallest previews get the hills, the cottage and a toadstool only; small screens no castle or ledge. */
    private val tiny = sceneWide < TINY_WIDTH || room < TINY_ROOM
    private val small = !tiny && (sceneWide < SMALL_WIDTH || room < SMALL_ROOM)

    /** [full] pixels as big as the room allows, at least [least]. */
    private fun sized(
        full: Int,
        least: Int = 1,
    ): Int = max(least, (full * scale).roundToInt())

    /** The column [at] (0 to 1) across the scene. */
    private fun across(at: Float): Int = sceneLeft + (at * sceneWide).roundToInt()

    // ---- Colours ----

    /** [argb] as the world's light makes it, [haze] far off. */
    private fun tone(
        argb: Long,
        haze: Float = NEAR,
    ): Int = tones.scenery(argb, haze)

    /** A lit edge: [tone] by day and at dusk; on a dark night touched by the moon's cool light, so the shapes read. */
    private fun lit(
        argb: Long,
        haze: Float = NEAR,
    ): Int =
        if (tones.dark) {
            SkySprites.textSafe(SkySprites.mix(Color(tone(argb, haze)), Color(MOON), MOONLIGHT)).toArgb()
        } else {
            tone(argb, haze)
        }

    /** A surface's tones: [shine] where the sun catches it, [lit] towards the upper left, [body], [shade] away. */
    private class Paint(
        val shine: Int,
        val lit: Int,
        val body: Int,
        val shade: Int,
    )

    private fun paint(
        colors: LongArray,
        haze: Float = NEAR,
    ): Paint = Paint(lit(colors[0], haze), lit(colors[1], haze), tone(colors[2], haze), tone(colors[3], haze))

    /** The clouds: white, at dusk pink and lit warm by the low sun. */
    private val cloudPaint = paint(if (tones.warm && !tones.dark) DUSK_CLOUD else CLOUD, CLOUD_HAZE)

    /** The far haze: thinner at dusk, so the far hills keep their green in the warm light. */
    private val farHaze = if (tones.warm && !tones.dark) DUSK_FAR_HAZE else FAR_HAZE
    private val farPaint = paint(FAR_HILL, farHaze)
    private val farMist = tone(FAR_HILL[1], MIST_HAZE)
    private val castleStone = paint(CASTLE_STONE, farHaze)
    private val castleRoof = paint(CASTLE_ROOF, farHaze)
    private val castleWindow = tones.lamp(LAMP, CASTLE_STONE[3])
    private val flag = tone(FLAG, farHaze)
    private val hillPaints = listOf(paint(BACK_HILL, MIDDLE), paint(HILL, HILL_HAZE))
    private val grass = paint(GRASS)
    private val soil = SOIL.map { tone(it) }
    private val pebble = paint(PEBBLE)
    private val stem = paint(STEM)
    private val gill = tone(GILL)
    private val gillLit = tone(GILL_LIT)
    private val stone = paint(STONE)
    private val mortar = tone(MORTAR)
    private val gold = paint(GOLD)
    private val gem = paint(GEM)
    private val wall = paint(WALL)
    private val wood = paint(WOOD)
    private val chimneyStone = paint(CHIMNEY)
    private val window = tones.lamp(LAMP, GLASS)
    private val windowGlow = tones.lamp(LAMP_GLOW, GLASS_SHADE)
    private val doorway = tones.lamp(LAMP_GLOW, DOORWAY)
    private val smoke = paint(SMOKE, SMOKE_HAZE)
    private val spark = SkySprites.textSafe(Color(SPARK)).toArgb()
    private val sparkDim = tone(SPARK_DIM)
    private val bird = tone(BIRD, MIDDLE)
    private val firefly = SkySprites.textSafe(Color(FIREFLY)).toArgb()
    private val fireflyGlow = tones.lamp(FIREFLY_GLOW, GRASS[2])

    /** A toadstool's cap: its paint and its spots, lit and shaded. */
    private class Cap(
        val paint: Paint,
        val spot: Int,
        val spotShade: Int,
    )

    private fun cap(colors: LongArray): Cap =
        Cap(paint(colors), lit(mixed(colors[4], colors[2])), tone(mixed(colors[5], colors[3])))

    /** [spot] mixed [SPOT_MIX] of the way towards the cap's [body], so the spots lie quiet on it. */
    private fun mixed(
        spot: Long,
        body: Long,
    ): Long = SkySprites.mix(Color(spot), Color(body), SPOT_MIX).toArgb().toLong() and 0xFFFFFFFFL

    private val redCap = cap(RED_CAP)

    // ---- Drawing ----

    /** The 4 × 4 ordered dithering's threshold at [x], [y], -0.5 to 0.5; 0 without dithering. */
    private fun threshold(
        x: Int,
        y: Int,
    ): Float = if (tones.dithering) (BAYER[y and 3][x and 3] + 0.5f) / BAYER_CELLS - 0.5f else 0f

    /** The tone for a surface lit [light] (-1 away from the sun to 1 facing it), at [x], [y] for the dithering. */
    private fun Paint.at(
        light: Float,
        x: Int,
        y: Int,
        dithered: Boolean = true,
    ): Int {
        val l = if (dithered) light + threshold(x, y) * DITHER_SPREAD else light
        return when {
            l > LIT_AT -> lit
            l > SHADE_AT -> body
            else -> shade
        }
    }

    /** How a dome's point [u] across (-1 to 1) and [v] up (0 at its foot, 1 on top) faces the sun on the upper left. */
    private fun light(
        u: Float,
        v: Float,
    ): Float = -u * SUN_X + v * SUN_Y

    /**
     * This picture with an outline round it: each clear pixel next to one drawn gets the darkest of those drawn
     * neighbours, darkened, so every shape has a bold edge in a shade of its own colour. Pictures leave a clear pixel
     * round their drawing for it.
     */
    private fun Picture.outlined(): Picture {
        val out = Picture(this.width, this.height, pixels.copyOf())
        for (y in 0 until this.height) {
            for (x in 0 until this.width) {
                if (this[x, y] != 0) continue
                var darkest = 0
                for (n in intArrayOf(this[x - 1, y], this[x + 1, y], this[x, y - 1], this[x, y + 1])) {
                    if (n != 0 && (darkest == 0 || sum(n) < sum(darkest))) darkest = n
                }
                if (darkest != 0) out[x, y] = scaled(darkest, INK)
            }
        }
        return out
    }

    private fun sum(argb: Int): Int = (argb shr 16 and 0xFF) + (argb shr 8 and 0xFF) + (argb and 0xFF)

    /** [argb] with its channels times [factor]: a darker shade of the same colour. */
    private fun scaled(
        argb: Int,
        factor: Float,
    ): Int =
        (0xFF shl 24) or ((argb shr 16 and 0xFF) * factor).toInt().shl(16) or
            ((argb shr 8 and 0xFF) * factor).toInt().shl(8) or ((argb and 0xFF) * factor).toInt()

    /** Fills a disc round [cx], [cy] of [r] in [out] with [color] where [where] allows. */
    private inline fun disc(
        out: Picture,
        cx: Float,
        cy: Float,
        r: Float,
        color: (Int, Int) -> Int,
    ) {
        for (y in (cy - r).toInt() - 1..(cy + r).toInt() + 1) {
            for (x in (cx - r).toInt() - 1..(cx + r).toInt() + 1) {
                val dx = x + 0.5f - cx
                val dy = y + 0.5f - cy
                if (dx * dx + dy * dy <= r * r) {
                    val c = color(x, y)
                    if (c != 0) out[x, y] = c
                }
            }
        }
    }

    /** Whether a stem has a fibre at [x], [y]: short streaks down it here and there. */
    private fun fibre(
        x: Int,
        y: Int,
    ): Boolean = hash(FIBRES, x.toLong(), (y / FIBRE).toLong()) == 0

    /** This tone of [paint], or its shade where a fibre runs down a stem at [x], [y]. */
    private fun Int.fibred(
        paint: Paint,
        x: Int,
        y: Int,
    ): Int = if (this == paint.body && fibre(x, y)) paint.shade else this

    /** This picture with a clear pixel all round, for its outline. */
    private fun Picture.padded(): Picture = Picture(width + 2, height + 2).also { it.draw(this, 1, 1) }

    // ---- Toadstools ----

    /** A spot on a cap: [u] across (-1 to 1), [v] up (0 to 1) and its radius [r] in pixels. */
    private class Spot(
        val u: Float,
        val v: Float,
        val r: Float,
    )

    /**
     * A toadstool: a domed [cap] [capWide] across and [capHigh] high with [spots], lit on its upper left with a shine,
     * its rim curling under and gills beneath, on a stem [stemWide] across and [stemHigh] long that flares at its foot,
     * with a skirt round it if [ring]. Outlined.
     */
    private fun toadstool(
        cap: Cap,
        capWide: Int,
        capHigh: Int,
        stemWide: Int,
        stemHigh: Int,
        spots: List<Spot>,
        ring: Boolean = false,
    ): Picture {
        val out = Picture(capWide + 2, capHigh + stemHigh + 2)
        val cx = out.width / 2f
        val stemTop = capHigh + 1
        val foot = out.height - 1
        drawStem(out, cx, stemTop, foot, stemWide)
        if (ring && stemHigh > RING_FROM) {
            val y = stemTop + stemHigh / RING_AT
            val half = stemWide / 2f + 1
            for (x in (cx - half).toInt()..(cx + half - 0.5f).toInt()) {
                val u = (x + 0.5f - cx) / half
                out[x, y] = stem.at(light(u, 1f), x, y)
                out[x, y + 1] = if (u > 0) stem.shade else stem.body
            }
        }
        // The gills under the cap: a dark band with light ribs, narrower than the cap.
        val gillHalf = capWide / 2f - 2
        for (x in (cx - gillHalf).toInt() until (cx + gillHalf).toInt()) {
            if (abs(x + 0.5f - cx) > stemWide / 2f) out[x, stemTop] = if (x % 2 == 0) gillLit else gill
        }
        dome(out, cap, cx, capHigh, capWide / 2f, spots)
        return out.outlined()
    }

    /** A stem from [from] down to [to] round [cx], [wide] across and flaring at its foot, shaded under the cap. */
    private fun drawStem(
        out: Picture,
        cx: Float,
        from: Int,
        to: Int,
        wide: Int,
    ) {
        val rows = max(1, to - from)
        for (y in from until to) {
            val t = (y - from).toFloat() / rows
            val flare = if (t > FOOT_FROM) (t - FOOT_FROM) / (1 - FOOT_FROM) * FOOT_FLARE else 0f
            val half = wide / 2f + flare
            for (x in (cx - half).roundToInt() until (cx + half).roundToInt()) {
                val u = (x + 0.5f - cx) / half
                out[x, y] =
                    when {
                        y < from + CAP_SHADOW -> if (u < -STEM_EDGE) stem.body else stem.shade
                        else -> stem.at(-u * STEM_LIGHT, x, y, dithered = false).fibred(stem, x, y)
                    }
            }
        }
    }

    /**
     * A cap as a half dome on row [foot] round [cx], [half] wide each side and [high] high, its lowest row a dark rim,
     * a shine on its upper left and [spots].
     */
    private fun dome(
        out: Picture,
        cap: Cap,
        cx: Float,
        foot: Int,
        half: Float,
        spots: List<Spot>,
        high: Int = foot,
    ) {
        val top = foot - high + 1
        for (y in top..foot) {
            val v = (foot + 1 - (y + 0.5f)) / high
            for (x in (cx - half).toInt() - 1..(cx + half).toInt()) {
                val u = (x + 0.5f - cx) / half
                if (u * u + v * v > 1f) continue
                val l = light(u, v)
                val su = u + SHINE_U
                val sv = v - SHINE_V
                out[x, y] =
                    when {
                        y == foot -> cap.paint.shade
                        su * su + sv * sv * SHINE_FLAT < SHINE_SIZE -> cap.paint.shine
                        else -> cap.paint.at(l, x, y)
                    }
            }
        }
        spots.forEach { s ->
            val sx = cx + s.u * half
            val sy = foot + 1 - s.v * high
            disc(out, sx, sy, max(SPOT_LEAST, s.r * scale)) { x, y ->
                val u = (x + 0.5f - cx) / half
                val v = (foot + 1 - (y + 0.5f)) / high
                when {
                    y >= foot || u * u + v * v > 1f || out[x, y] == 0 -> 0
                    light(u, v) < SPOT_SHADE_AT -> cap.spotShade
                    x + 0.5f - sx + y + 0.5f - sy > s.r * SPOT_EDGE -> cap.spotShade
                    else -> cap.spot
                }
            }
        }
    }

    // ---- The cottage ----

    /**
     * The cottage's picture; where its chimney's top is in it, and its door's foot, and the door's rows.
     */
    private class Cottage(
        val picture: Picture,
        val chimney: Pair<Int, Int>,
        val door: Pair<Int, Int>,
        val doorRows: Array<String>,
    )

    /** A little lantern on the wall by the door, there only when it is lit. */
    private val lantern: Picture =
        picture(mapOf('d' to scaled(wood.shade, INK), 'y' to window, 'g' to windowGlow), ".d.", "dyd", "dgd", ".d.")

    /**
     * The toadstool cottage: a wide red cap with cream spots for its roof, a little stone chimney poking out of it, a
     * round attic window in it; under it a fat cream wall with a round-topped door, a round window with a box of
     * flowers. Its windows are lit at night. Outlined.
     */
    private val built: Cottage = cottage()
    val cottage: Picture = built.picture

    private fun cottage(): Cottage {
        var chimneyAt = 0 to 0
        var doorAt = 0 to 0
        var doorRows = SMALL_DOOR
        val capWide = sized(COTTAGE_CAP_WIDE, TINY_CAP_WIDE)
        val capHigh = sized(COTTAGE_CAP_HIGH, TINY_CAP_HIGH)
        val wallWide = sized(COTTAGE_WALL_WIDE, TINY_WALL_WIDE)
        val wallHigh = sized(COTTAGE_WALL_HIGH, TINY_WALL_HIGH)
        val chimneyUp = if (tiny) 0 else sized(CHIMNEY_UP, 2)
        val out = Picture(capWide + 2, chimneyUp + capHigh + wallHigh + 2)
        val cx = out.width / 2f
        val capFoot = chimneyUp + capHigh
        val wallTop = capFoot + 1
        val foot = out.height - 1
        // The wall: a fat stem, wider at its foot.
        for (y in wallTop until foot) {
            val t = (y - wallTop).toFloat() / max(1, foot - wallTop)
            val half = wallWide / 2f + t * WALL_FLARE
            for (x in (cx - half).roundToInt() until (cx + half).roundToInt()) {
                val u = (x + 0.5f - cx) / half
                out[x, y] =
                    when {
                        y < wallTop + CAP_SHADOW -> wall.shade
                        else -> wall.at(-u * STEM_LIGHT, x, y, dithered = false).fibred(wall, x, y)
                    }
            }
        }
        if (!tiny) {
            val doorX = (cx + wallWide * DOOR_AT).roundToInt()
            val full = wallHigh >= DOOR.size + 2
            doorRows = if (full) DOOR else SMALL_DOOR
            doorAt = doorX to foot - 1
            door(out, doorX, foot - 1, doorRows)
            if (full && tones.night) out.draw(lantern, doorX + LANTERN_AFTER, foot - LANTERN_UP)
            val r = if (full) WINDOW_R else SMALL_WINDOW_R
            roundWindow(out, cx - wallWide * WINDOW_AT, wallTop + wallHigh * WINDOW_DOWN, r, box = full)
        } else {
            for (x in cx.toInt() - 1..cx.toInt()) out[x, wallTop + wallHigh / 2] = window
        }
        // The chimney, before the cap, which hides its foot.
        if (!tiny) {
            val x = (cx + capWide * CHIMNEY_AT).roundToInt()
            val chimneyTop = 1
            for (y in chimneyTop until capFoot - capHigh / 2) {
                for (dx in 0 until CHIMNEY_WIDE) {
                    out[x + dx, y] =
                        when {
                            y == chimneyTop -> chimneyStone.lit
                            dx == 0 -> chimneyStone.lit
                            dx == CHIMNEY_WIDE - 1 -> chimneyStone.shade
                            (y + (if ((y / 2) % 2 == 0) 0 else 1) + dx) % CHIMNEY_BRICK == 0 -> chimneyStone.shade
                            else -> chimneyStone.body
                        }
                }
            }
            out[x - 1, chimneyTop] = chimneyStone.lit
            out[x + CHIMNEY_WIDE, chimneyTop] = chimneyStone.shade
            chimneyAt = x + CHIMNEY_WIDE / 2 to chimneyTop
        }
        val spots = if (tiny) TINY_COTTAGE_SPOTS else COTTAGE_SPOTS
        dome(out, redCap, cx, capFoot, capWide / 2f, spots, capHigh)
        // The cap's underside, shading the wall's top.
        val under = capWide / 2f - 1
        for (x in (cx - under).toInt() until (cx + under).toInt()) {
            if (out[x, wallTop] == 0 || abs(x + 0.5f - cx) > wallWide / 2f - 1) out[x, wallTop] = gill
        }
        if (!tiny && capHigh >= COTTAGE_CAP_HIGH / 2 + 2) {
            roundWindow(out, cx - capWide * ATTIC_AT, capFoot - capHigh * ATTIC_UP, ATTIC_R, box = false)
        }
        return Cottage(out.outlined(), chimneyAt, doorAt, doorRows)
    }

    /** A round-topped door of planks with a brass knob, framed in dark wood, its foot on [foot] round [x]. */
    private fun door(
        out: Picture,
        x: Int,
        foot: Int,
        rows: Array<String>,
    ) {
        val door =
            picture(
                mapOf(
                    'f' to wood.shade,
                    'L' to wood.lit,
                    'w' to wood.body,
                    'd' to scaled(wood.shade, INK),
                    'k' to gold.lit,
                ),
                *rows,
            )
        out.draw(door, x - door.width / 2, foot - door.height + 1)
    }

    /** A round window round [cx], [cy] of radius [r], framed in wood, with a cross of glazing bars and maybe a box. */
    private fun roundWindow(
        out: Picture,
        cx: Float,
        cy: Float,
        r: Float,
        box: Boolean,
    ) {
        val x0 = cx.roundToInt()
        val y0 = cy.roundToInt()
        disc(out, x0 + 0.5f, y0 + 0.5f, r + 1) { _, _ -> wood.shade }
        disc(out, x0 + 0.5f, y0 + 0.5f, r) { x, y ->
            when {
                x == x0 || y == y0 -> wood.body
                x < x0 && y < y0 && !tones.night -> windowGlow
                else -> window
            }
        }
        if (box) {
            val y = y0 + r.toInt() + 2
            for (x in x0 - BOX_HALF..x0 + BOX_HALF) {
                out[x, y] = if (x == x0 - BOX_HALF) wood.lit else wood.body
                out[x, y - 1] = BOX_FLOWERS[(x - x0 + BOX_HALF) % BOX_FLOWERS.size].let { tone(it) }
            }
        }
    }

    // ---- Where things are ----

    private val cottageX = across(COTTAGE_AT) - cottage.width / 2
    private val cottageY = ground - cottage.height + 1

    /** The chimney's top on the screen, where the smoke comes out. */
    private val chimney = cottageX + built.chimney.first to cottageY + built.chimney.second

    private val blockSize = if (small) SMALL_BLOCK else BLOCK

    /** The golden block floating alone; and the stone ledge from the right edge. */
    private val blocksY = ground - sized(BLOCKS_UP, blockSize * 2)
    private val hasBlocks = !tiny && blocksY - blockSize > top + COIN_HIGH / 2
    val goldAt: Pair<Int, Int> = across(BLOCKS_AT) - blockSize / 2 to blocksY
    val ledgeY: Int = ground - sized(LEDGE_UP, blockSize * 3)
    val ledgeX: Int = across(LEDGE_AT)
    val hasLedge: Boolean =
        !tiny && !small && width - ledgeX >= blockSize * MIN_LEDGE_BLOCKS && ledgeY - TURF - CRITTER_ROOM > top

    // ---- The pictures ----

    /** The golden block: a bevelled gold frame with a glint in its corner and a cut gem in the middle. Outlined. */
    val goldBlock: Picture = goldBlock(blockSize)

    private fun goldBlock(size: Int): Picture {
        val out = Picture(size + 2, size + 2)
        val mid = (size + 1) / 2f + 0.5f
        for (y in 1..size) {
            for (x in 1..size) {
                out[x, y] =
                    when {
                        y == 1 || x == 1 -> gold.lit
                        y == size || x == size -> gold.shade
                        x == 2 && y == 2 -> gold.shine
                        else -> gold.body
                    }
            }
        }
        disc(out, mid, mid, size * GEM_SHARE) { x, y ->
            val d = abs(x + 0.5f - mid) + abs(y + 0.5f - mid)
            when {
                d > size * GEM_SHARE -> 0
                x + 0.5f < mid && y + 0.5f < mid -> gem.lit
                x + 0.5f > mid && y + 0.5f > mid -> gem.shade
                else -> gem.body
            }
        }
        out[mid.toInt() - 1, mid.toInt() - 1] = gem.shine
        return out.outlined()
    }

    /**
     * Mossy stones [wide] across and [size] high in two courses: stones of uneven length, each lit along its top and
     * left, set in dark mortar. Not outlined.
     */
    private fun stones(
        out: Picture,
        x0: Int,
        y0: Int,
        wide: Int,
        size: Int,
    ) {
        listOf(0 until size / 2, size / 2 until size).forEachIndexed { course, rows ->
            var start = -hash(STONE_LONGEST, course.toLong(), STONE_SEED)
            var n = 0L
            while (start < wide) {
                val end = start + STONE_SHORTEST + hash(STONE_LONGEST - STONE_SHORTEST + 1, course.toLong(), n++)
                for (col in max(0, start) until min(wide, end)) {
                    for (row in rows) {
                        out[x0 + col, y0 + row] =
                            when {
                                row == rows.last || col == end - 1 -> mortar
                                row == rows.first || col == start -> stone.lit
                                row == rows.last - 1 || col == end - 2 -> stone.shade
                                else -> stone.body
                            }
                    }
                }
                start = end
            }
        }
    }

    /** A puffy cloud of [bumps] (centre across 0 to 1, radius), lit on its upper left, shaded underneath. Outlined. */
    private fun cloud(bumps: List<Pair<Float, Float>>): Picture {
        val r = bumps.maxOf { it.second }
        val wide = (bumps.maxOf { it.first * CLOUD_WIDE + it.second } + 2).toInt()
        val high = (r * 2).toInt()
        val out = Picture(wide + 2, high + 2)
        val base = high
        bumps.forEach { (at, radius) ->
            val cx = 1 + at * CLOUD_WIDE
            val cy = base - radius + 1
            disc(out, cx, cy + 0.5f, radius) { x, y ->
                val u = (x + 0.5f - cx) / radius
                val v = (cy - y) / radius
                when {
                    y >= base - 1 -> cloudPaint.shade
                    light(u, v) > CLOUD_LIT -> cloudPaint.lit
                    else -> cloudPaint.body
                }
            }
        }
        // Flat underneath.
        for (x in 0 until out.width) {
            for (y in base + 1 until out.height) out[x, y] = 0
        }
        return out
    }

    private val clouds = CLOUDS.map { cloud(it) }

    /** The cloud band's rows. */
    private val cloudTop = top + 2
    private val cloudRows = max(1, min(CLOUD_ROWS, (ground - top) / 3))

    /** Clouds spread round the width, as they come round again when they drift. Not dithered: they have no seam. */
    private fun cloudLayer(): Picture {
        val out = Picture(width, cloudRows + clouds.maxOf { it.height })
        if (tiny) return out
        val count = max(1, width / CLOUD_SPACE)
        repeat(count) { i ->
            val cloud = clouds[i % clouds.size]
            // The first one half over the left edge, so one comes round.
            val x = width * i / count + hash(CLOUD_JITTER, i.toLong()) - CLOUD_JITTER / 2 - cloud.width / 2
            val y = hash(cloudRows, i.toLong(), 1)
            for (row in 0 until cloud.height) {
                for (col in 0 until cloud.width) {
                    val argb = cloud[col, row]
                    if (argb != 0) out[Math.floorMod(x + col, width), y + row] = argb
                }
            }
        }
        return out
    }

    /**
     * A hill [radius] round on top whose sides go [up] rows straight down, in [paint]: lit along its rim on the upper
     * left, shaded on the right and darker towards its foot. With a clear pixel round it for an outline.
     */
    private fun hill(
        radius: Int,
        up: Int,
        paint: Paint,
    ): Picture {
        val out = Picture(radius * 2 + 3, up + radius + 2)
        val cx = out.width / 2f
        for (x in 0 until out.width) {
            val u = (x + 0.5f - cx) / radius
            if (abs(u) > 1f) continue
            val y0 = 1 + (radius - sqrt(1 - u * u) * radius).roundToInt()
            for (y in y0 until out.height) {
                val v = ((1 + radius - y).toFloat() / radius).coerceIn(0f, 1f)
                val deep = (y - 1 - radius).toFloat() / max(1, up)
                out[x, y] =
                    when {
                        y < y0 + RIM && u < RIM_TO -> paint.shine
                        else -> paint.at(light(u, v) - deep.coerceAtLeast(0f) * HILL_DEEPEN, x, y)
                    }
            }
        }
        return out
    }

    /** Where a hill [at] across the scene stands, and again a scene's width to either side, as far as the screen. */
    private fun repeats(at: Float): List<Int> {
        val first = across(at)
        return (-((first + sceneWide - 1) / sceneWide)..(width - first) / sceneWide + 1).map { first + it * sceneWide }
    }

    /** The far hills: big round domes in the haze, misty at their feet, and the castle on one of them. */
    private fun farLayer(): Picture {
        val out = Picture(width, height)
        FAR_HILLS.forEachIndexed { i, (at, r, up) ->
            val hill = hill(sized(r.toInt(), 3), sized(up, 2), farPaint)
            repeats(at).forEach { cx ->
                val x0 = cx - hill.width / 2
                out.draw(hill, x0, ground - hill.height + 1)
                if (i == CASTLE_HILL && cx == across(at) && !tiny && !small) {
                    out.draw(castle, cx - castle.width / 2 + 1, ground - hill.height + CASTLE_SINK - castle.height)
                } else if (!tiny && !small) {
                    // A round tree or two on its shoulders.
                    val radius = sized(r.toInt(), 3)
                    FAR_TREES[i % FAR_TREES.size].forEach { u ->
                        val y = ground - hill.height + 2 + (radius - sqrt(1 - u * u) * radius).roundToInt()
                        out.draw(farTree, cx + (u * radius).roundToInt() - 2, y - farTree.height + 2)
                    }
                }
            }
        }
        // A mist at their feet, thickening downwards.
        val mistTop = ground - sized(MIST_UP, 2)
        for (y in mistTop until ground) {
            val t = (y - mistTop).toFloat() / (ground - mistTop)
            for (x in 0 until width) {
                if (out[x, y] != 0 && t + threshold(x, y) * MIST_DITHER > MIST_FROM) out[x, y] = farMist
            }
        }
        return out
    }

    /** A small round tree far off. */
    private val farTree: Picture =
        picture(
            mapOf(
                'l' to farPaint.lit,
                'b' to farPaint.shade,
                's' to scaled(farPaint.shade, TREE_SHADE),
                't' to scaled(farPaint.shade, INK),
            ),
            ".lbb.",
            "lbbbb",
            "lbbbs",
            ".bss.",
            "..t..",
            "..t..",
        )

    /** A small far castle: a tall round keep and two turrets with pointed roofs, a wall between them and a flag. */
    private val castle: Picture =
        picture(
            mapOf(
                'f' to flag,
                'p' to castleStone.shade,
                'R' to castleRoof.lit,
                'r' to castleRoof.body,
                'q' to castleRoof.shade,
                'S' to castleStone.lit,
                's' to castleStone.body,
                'd' to castleStone.shade,
                'w' to castleWindow,
            ),
            ".........pff.......",
            ".........pf........",
            ".........p.........",
            "........Rrq........",
            "........Rrq........",
            ".......RRrqq.......",
            ".......RRrqq.......",
            "..Rq...RRrrq...Rq..",
            "..Rq..RRRrrqq..Rq..",
            ".RRqq..SssSd..RRqq.",
            ".RRqq..SswSd..RRqq.",
            ".SsSd..SssSd..SsSd.",
            ".SwSd.SSsssdd.SwSd.",
            ".SsSdS.S.s.d.dSsSd.",
            ".SsSdSssssssddSsSd.",
            ".SsSdSsssssdddSsSd.",
            ".SsSdSssddsdddSsSd.",
            ".SsSdSssddsdddSsSd.",
        )

    /** The near hills: green domes with round tops in two rows, lit on their upper left, outlined. */
    private fun hillLayer(): Picture {
        val out = Picture(width, height)
        HILLS.forEachIndexed { row, hills ->
            hills.forEach { (at, r, up) ->
                val hill = hill(sized(r.toInt(), 3), sized(up, 2), hillPaints[row])
                repeats(at).forEach { cx -> out.draw(hill, cx - hill.width / 2, ground - hill.height + 2) }
            }
        }
        return out
    }

    /** The toadstools standing in the scene, as drawn, back to front, each with its foot's middle column. */
    val toadstools: List<Pair<Int, Picture>> =
        when {
            tiny -> TOADSTOOLS.take(1)
            small -> TOADSTOOLS.take(SMALL_TOADSTOOLS)
            else -> TOADSTOOLS
        }.map { t ->
            across(t.at) to
                toadstool(
                    CAPS[t.cap].let(::cap),
                    sized(t.capWide, MIN_CAP),
                    sized(t.capHigh, MIN_CAP / 2),
                    sized(t.stemWide, 2),
                    sized(t.stemHigh, 2),
                    t.spots,
                    t.ring,
                )
        }

    /** The scene: toadstools, the stone ledge and the cottage, then the grass and the earth. */
    private fun sceneLayer(): Picture {
        val out = Picture(width, height)
        toadstools.forEach { (x, picture) -> out.draw(picture, x - picture.width / 2, ground - picture.height + 2) }
        if (hasLedge) {
            val ledge = Picture(width - ledgeX + 2, blockSize + TURF + 2)
            stones(ledge, 1, 1 + TURF, ledge.width - 2, blockSize)
            // A turf of grass along its top, hanging over its edge in tufts.
            for (x in 1 until ledge.width) {
                ledge[x, 1] = if (hash(TURF_TUFTS, x.toLong()) == 0) grass.lit else grass.body
                ledge[x, 2] = if (hash(2, x.toLong(), 1) == 0) grass.body else grass.shade
                if (hash(TURF_DRIPS, x.toLong(), 2) == 0) ledge[x, 3] = grass.shade
            }
            out.draw(ledge.outlined(), ledgeX - 1, ledgeY - TURF - 1)
        }
        out.draw(cottage, cottageX, cottageY)
        groundRows(out)
        return out
    }

    /**
     * The grass along the front, its top in soft scallops with blades and tufts, its lip hanging over the earth; under
     * it the earth darkening to the bottom, a few pebbles near its top and none down in the quiet bottom.
     */
    private fun groundRows(out: Picture) {
        for (x in 0 until width) {
            val bump = if (x % GRASS_BUMP == 0) 0 else 1
            val lip = GRASS_ROWS + if (hash(LIPS, x.toLong()) == 0) 1 else 0
            out[x, ground - 1 - bump] = scaled(grass.lit, INK)
            for (y in ground - bump until height) {
                val depth = y - ground
                out[x, y] =
                    when {
                        depth <= 0 -> {
                            grass.lit
                        }

                        depth < lip && depth == 1 && hash(GRASS_SPECKS, x.toLong(), 4) == 0 -> {
                            grass.lit
                        }

                        depth < lip -> {
                            grass.body
                        }

                        depth == lip -> {
                            grass.shade
                        }

                        depth == lip + 1 -> {
                            soil[soil.size - 1]
                        }

                        else -> {
                            val t = (y - ground - lip).toFloat() / max(1, height - ground - lip)
                            val band = (t * (soil.size - 2) + threshold(x, y) * SOIL_DITHER).roundToInt()
                            soil[band.coerceIn(0, soil.size - 2)]
                        }
                    }
            }
            if (!tiny && hash(BLADES, x.toLong(), 3) == 0) {
                out[x, ground - 2 - bump] = grass.lit
                out[x, ground - 3 - bump] = scaled(grass.lit, INK)
                out[x - 1, ground - 2 - bump] = scaled(grass.lit, INK)
                out[x + 1, ground - 2 - bump] = scaled(grass.lit, INK)
            }
        }
        if (tiny) return
        var x = hash(PEBBLE_GAP, 7)
        while (x < width) {
            val y = ground + GRASS_ROWS + PEBBLE_DOWN + hash(PEBBLE_ROWS, x.toLong())
            if (y + 2 < quiet + PEBBLE_QUIET) {
                out[x + 1, y] = pebble.lit
                out[x + 2, y] = pebble.body
                out[x, y + 1] = pebble.lit
                out[x + 1, y + 1] = pebble.body
                out[x + 2, y + 1] = pebble.body
                out[x + 3, y + 1] = pebble.shade
                for (dx in 0..3) out[x + dx, y + 2] = soil[soil.size - 1]
            }
            x += PEBBLE_GAP / 2 + hash(PEBBLE_GAP, x.toLong(), 1)
        }
    }

    override val layers: List<BackdropLayer> =
        listOf(
            BackdropLayer(cloudTop, cloudLayer(), drift = CLOUD_DRIFT),
            farLayer().cropped().let { (y, picture) -> BackdropLayer(y, picture) },
            hillLayer().cropped().let { (y, picture) -> BackdropLayer(y, picture) },
            sceneLayer().cropped().let { (y, picture) -> BackdropLayer(y, picture) },
        )

    // ---- What moves ----

    /** A flower's looks: upright, leaning right and leaning left as the breeze sways it. Outlined. */
    private fun flower(
        petal: Long,
        heart: Long,
    ): List<Picture> =
        listOf(0, 1, -1).map { lean ->
            val out = Picture(FLOWER_WIDE + 4, FLOWER_HIGH + 2)
            val stemX = out.width / 2
            val head = 1
            for (y in head + 2 until out.height - 1) {
                val t = (out.height - 1 - y).toFloat() / (out.height - head - 3)
                out[stemX + (lean * t * t).roundToInt(), y] = grass.body
            }
            out[stemX - 1, out.height - 3] = grass.lit
            val hx = stemX + lean
            val p = lit(petal)
            val ps = tone(petal)
            out[hx, head] = p
            out[hx - 1, head + 1] = p
            out[hx + 1, head + 1] = ps
            out[hx, head + 2] = ps
            out[hx, head + 1] = lit(heart)
            out.outlined()
        }

    val flowerLooks: List<List<Picture>> = FLOWERS.map { (petal, heart) -> flower(petal, heart) }

    /** The flowers along the front, where they stand: never in front of the cottage's door. */
    private val flowerSpots: List<Pair<Int, Int>> =
        if (tiny) {
            emptyList()
        } else {
            val count = max(2, sceneWide / FLOWER_SPACE)
            (0 until count).mapNotNull { i ->
                val x = across((i + 0.5f) / count) + hash(FLOWER_JITTER, i.toLong()) - FLOWER_JITTER / 2
                val door = cottageX + cottage.width / 2
                if (abs(x - door) < FLOWER_CLEAR) null else x to i
            }
        }

    /** The smoke: a puff growing and thinning out as it rises. */
    val smokeLooks: List<Picture> =
        (if (tones.dithering) SMOKE_PUFFS_LOOKS else SMOKE_PUFFS_LOOKS.dropLast(1)).map { rows ->
            picture(mapOf('l' to smoke.lit, 'b' to smoke.body, 's' to smoke.shade), *rows.toTypedArray())
        }

    /** A sparkle glinting: a dot, a small cross and a star with long arms. */
    val sparkleLooks: List<Picture> =
        listOf(
            picture(mapOf('w' to spark), "w"),
            picture(mapOf('w' to spark, 'd' to sparkDim), ".d.", "dwd", ".d."),
            picture(mapOf('w' to spark, 'd' to sparkDim), "..d..", "..w..", "dwwwd", "..w..", "..d.."),
        )

    /** A coin spinning: face on, turning, edge on, turning. Outlined. */
    val coinLooks: List<Picture> =
        listOf(COIN_FACE, COIN_TURN, COIN_EDGE).map { rows ->
            picture(
                mapOf('S' to gold.shine, 'L' to gold.lit, 'b' to gold.body, 'd' to gold.shade),
                *rows.toTypedArray(),
            ).padded().outlined()
        }

    /**
     * [looks] as [draw] draws their rows facing one way, then the other: each row mirrored and [lit] and [shade]
     * swapped, so the light still comes from the upper left.
     */
    private fun facingBoth(
        looks: List<List<String>>,
        lit: Char,
        shade: Char,
        draw: (List<String>) -> Picture,
    ): List<Picture> {
        val swap = { c: Char ->
            if (c == lit) {
                shade
            } else if (c == shade) {
                lit
            } else {
                c
            }
        }
        val turned = looks.map { rows -> rows.map { row -> row.reversed().map(swap).joinToString("") } }
        return (looks + turned).map(draw)
    }

    /**
     * The critter that hops along the ledge: a round cream puff with a green sprout on its head, small dark eyes and
     * pink cheeks, crouching to hop and stretched in the air; going left, then going right. Outlined.
     */
    val critterLooks: List<Picture> =
        facingBoth(listOf(CRITTER_SIT, CRITTER_HOP), 'h', 'B') { rows ->
            picture(
                mapOf(
                    'g' to grass.lit,
                    'G' to grass.body,
                    'b' to tone(CRITTER[0]),
                    'B' to tone(CRITTER[1]),
                    'e' to tone(CRITTER[2]),
                    'c' to tone(CRITTER[3]),
                    'h' to lit(CRITTER[4]),
                ),
                *rows.toTypedArray(),
            ).padded().outlined()
        }

    /**
     * The little hero of the surprise: a round adventurer in a slate-blue hooded cloak with a mustard scarf and a pack
     * on its back; standing, striding and jumping hood first with its arms out; going right, then going left. Outlined.
     */
    val heroLooks: List<Picture> =
        facingBoth(listOf(HERO_STAND, HERO_WALK, HERO_JUMP), 'h', 'O') { rows ->
            picture(
                mapOf(
                    'h' to lit(HERO_HOOD[0]),
                    'o' to tone(HERO_HOOD[1]),
                    'O' to tone(HERO_HOOD[2]),
                    'f' to lit(HERO_FACE),
                    'e' to tone(CRITTER[2]),
                    's' to tone(HERO_SCARF[0]),
                    'S' to tone(HERO_SCARF[1]),
                    'c' to tone(CRITTER[3]),
                    'p' to tone(WOOD[1]),
                    'P' to tone(WOOD[2]),
                    'b' to tone(HERO_BOOT),
                ),
                *rows.toTypedArray(),
            ).padded().outlined()
        }

    /** The cottage's door standing open, dark inside; lit at night. */
    val openDoor: Picture =
        picture(
            mapOf('f' to wood.shade, 'L' to doorway, 'w' to doorway, 'd' to doorway, 'k' to doorway),
            *built.doorRows,
        )

    /** How many hops the critter takes along the ledge, and how long it is out; how long the birds take to cross. */
    private val critterHops = (width - ledgeX) / HOP
    private val critterSteps = critterHops * HOP_STEPS * 2 + CRITTER_REST
    private val birdSteps = (width + BIRD_MARGIN * 2) * BIRD_SLOW.toInt()

    /**
     * Each rare event's period, long enough on a wide screen for it to finish before the next can start; the birds,
     * slow to cross a wide screen, out at most half the time.
     */
    private val birdPeriod = max(BIRD_PERIOD, birdSteps * 2L)
    private val critterPeriod = max(CRITTER_PERIOD, critterSteps + BIRD_MARGIN * 4L)

    /** Where the hero comes out of the door and where it stands under the golden block, the rows it jumps. */
    private val doorX = cottageX + built.door.first
    private val underBlock = goldAt.first + blockSize / 2
    private val heroJump = ground - heroLooks[0].height + 1 - (goldAt.second + blockSize)
    val hasHero: Boolean = hasBlocks && !small && heroJump >= HERO_LEAST_JUMP && underBlock > doorX + DOOR_CLEAR

    /** How long the hero's surprise lasts: out of the door, to the block, the jump, watching the coin, and back in. */
    private val walk = underBlock - doorX
    private val surpriseLength =
        if (hasHero) HERO_OPEN * 2 + walk * 2 + HERO_WAIT + HERO_ARC.size + HERO_WATCH else COIN_STEPS
    private val surprisePeriod = max(SURPRISE_PERIOD, surpriseLength + BIRD_MARGIN * 4L)

    /** The surprises (#332): the golden block's, the hero's jump and the coin, or the coin alone. */
    override val surprises: Int get() = if (hasBlocks) 1 else 0

    override fun surpriseSteps(index: Int): Int = surpriseLength

    /** How far into the surprise [step] is: negative or past its end when there is none. */
    private fun surpriseAge(step: Long): Long = step - startOf(step, surprisePeriod, surpriseLength, SURPRISE_SEED)

    /** Whether an event from [start] for [length] steps keeps clear of the surprise, the critter staying in then. */
    private fun clearOfSurprise(
        start: Long,
        length: Int,
    ): Boolean =
        !hasBlocks ||
            listOf(start, start + length).none { step ->
                val surprise = step - surpriseAge(step)
                start < surprise + surpriseLength && surprise < start + length
            }

    /** A bird with its wings up and down. */
    val birdLooks: List<Picture> =
        listOf(
            picture(mapOf('b' to bird), "b...b", ".b.b.", "..b.."),
            picture(mapOf('b' to bird), ".....", ".bbb.", "b...b"),
        )

    /** A firefly: a bright dot in its glow, and the dot alone as it dims. */
    val fireflyLooks: List<Picture> =
        listOf(
            picture(mapOf('w' to firefly, 'g' to fireflyGlow), ".g.", "gwg", ".g."),
            picture(mapOf('g' to fireflyGlow), "g"),
        )

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            if (lively && !tones.dark && !tiny) birds(step, startOf(step, birdPeriod, birdSteps, BIRD_SEED))
            if (!tiny) smoke(if (calm) step else SMOKE_STILL)
            if (hasBlocks) {
                val age =
                    when {
                        surprise != null -> surprise.age(GOLDEN_BLOCK, step)
                        lively -> surpriseAge(step)
                        else -> -1L
                    }
                val coinAge = if (hasHero) age - (HERO_OPEN + walk + HERO_WAIT + HERO_HIT) else age
                val bump = if (coinAge in BLOCK_BUMP.indices) BLOCK_BUMP[coinAge.toInt()] else 0
                coin(coinAge)
                add(PlacedPicture(goldBlock, goldAt.first - 1, goldAt.second - 1 - bump, SCENE))
                if (calm) sparkle(step)
                if (hasHero) hero(age)
            }
            if (lively && hasLedge) {
                val start = startOf(step, critterPeriod, critterSteps, CRITTER_SEED)
                if (clearOfSurprise(start, critterSteps)) critter(step - start)
            }
            flowerSpots.forEach { (x, i) ->
                val looks = flowerLooks[i % flowerLooks.size]
                val look = if (calm) SWAY[((step / SWAY_STEPS + i) % SWAY.size).toInt()] else 0
                add(PlacedPicture(looks[look], x - looks[0].width / 2, ground - looks[0].height + 1, SCENE))
            }
            if (calm && tones.night && !tiny) fireflies(step)
        }

    /** Puffs of smoke rising from the chimney, growing and leaning downwind, three at a time. */
    private fun MutableList<PlacedPicture>.smoke(step: Long) {
        val life = min(SMOKE_LIFE, chimney.second - top - smokeLooks.last().height - 1)
        if (life < SMOKE_LOOKS_MIN) return
        repeat(SMOKE_PUFFS) { i ->
            val age = ((step / SMOKE_SLOW + i * life / SMOKE_PUFFS) % life).toInt()
            val look = smokeLooks[min(smokeLooks.size - 1, age * smokeLooks.size / life)]
            val x = chimney.first + age / SMOKE_WIND - look.width / 2
            add(PlacedPicture(look, x, chimney.second - 1 - age - look.height / 2, SCENE))
        }
    }

    /**
     * When a rare event of [length] steps starts in the [period] round [step]: somewhere in it, by the hash of which
     * one it is, and over before the next. Each event is drawn from its age, so it can be started at any step.
     */
    private fun startOf(
        step: Long,
        period: Long,
        length: Int,
        seed: Long,
    ): Long {
        val cycle = step / period
        return cycle * period + hash(max(1, (period - length).toInt()), cycle, seed)
    }

    /** A coin, [age] steps out of the golden block: it pops out, spinning, and falls back in. */
    private fun MutableList<PlacedPicture>.coin(age: Long) {
        if (age !in 0 until COIN_STEPS) return
        val since = age.toInt()
        val t = since.toFloat() / COIN_STEPS
        val up = (COIN_HIGH * 4 * t * (1 - t)).roundToInt()
        val look = coinLooks[COIN_SPIN[(since / COIN_SPIN_STEPS) % COIN_SPIN.size]]
        add(PlacedPicture(look, goldAt.first + (blockSize - look.width) / 2, goldAt.second - up, SCENE))
    }

    /**
     * The surprise, [age] steps in: the cottage's door opens and the hero walks out to the golden block, jumps and
     * bumps it from below, so the coin pops out; it lands, watches the coin fall back in and walks home.
     */
    private fun MutableList<PlacedPicture>.hero(age: Long) {
        if (age !in 0 until surpriseLength) return
        val a = age.toInt()
        val jumpAt = HERO_OPEN + walk + HERO_WAIT
        val homeAt = jumpAt + HERO_ARC.size + HERO_WATCH
        val out = a - HERO_OPEN
        val home = a - homeAt
        val (x, look) =
            when {
                out < 0 || home >= walk -> doorX to -1
                out < walk -> doorX + out to (if (out / HERO_STRIDE % 2 == 0) 1 else 0)
                a < homeAt -> underBlock to (if (a - jumpAt in 1 until HERO_ARC.size - 1) 2 else 0)
                else -> underBlock - home to (if (home / HERO_STRIDE % 2 == 0) 1 else 0) + heroLooks.size / 2
            }
        if (abs(x - doorX) < DOOR_CLEAR) {
            val foot = cottageY + built.door.second
            add(PlacedPicture(openDoor, doorX - openDoor.width / 2, foot - openDoor.height + 1, SCENE))
        }
        if (look < 0) return
        val hit = a - jumpAt - HERO_HIT
        val bump = if (hit in BLOCK_BUMP.indices) BLOCK_BUMP[hit] else 0
        val up = if (a - jumpAt in HERO_ARC.indices) (HERO_ARC[a - jumpAt] * heroJump).roundToInt() + bump else 0
        val picture = heroLooks[look]
        add(PlacedPicture(picture, x - picture.width / 2, ground - picture.height + 1 - up, SCENE))
    }

    /** Now and then a sparkle glints at a corner of the golden block. */
    private fun MutableList<PlacedPicture>.sparkle(step: Long) {
        val since = (step % SPARK_PERIOD).toInt()
        val glint = since / SPARK_STEPS
        if (glint >= SPARK_GLINT.size) return
        val look = sparkleLooks[SPARK_GLINT[glint]]
        val corner = hash(2, step / SPARK_PERIOD)
        val x = goldAt.first + if (corner == 0) 0 else blockSize - 1
        add(PlacedPicture(look, x - look.width / 2, goldAt.second - look.height / 2, SCENE))
    }

    /**
     * Now and then the critter comes in hopping along the ledge from the right edge, stops at its end, looks about and
     * hops back out.
     */
    private fun MutableList<PlacedPicture>.critter(age: Long) {
        if (age !in 0 until critterSteps) return
        val since = age.toInt()
        val from = width + 1
        val going = critterHops * HOP_STEPS
        val hops = critterHops
        val (hop, left) =
            when {
                since < going -> since to true
                since < going + CRITTER_REST -> -1 to true
                else -> since - going - CRITTER_REST to false
            }
        val sit = critterLooks[0]
        val x: Int
        val up: Int
        val look: Int
        if (hop < 0) {
            x = from - hops * HOP
            up = 0
            look = if ((since - going) / CRITTER_TURN % 2 == 0) 0 else 2
        } else {
            val n = hop / HOP_STEPS
            val within = hop % HOP_STEPS
            val along = n * HOP + within * HOP / HOP_STEPS
            x = if (left) from - along else from - hops * HOP + along
            up = HOP_ARC[within]
            look = (if (up > 0) 1 else 0) + if (left) 0 else 2
        }
        add(PlacedPicture(critterLooks[look], x, ledgeY - TURF - sit.height + 1 - up, SCENE))
    }

    /** Now and then a few birds cross high over the hills, from either side; not on a dark night. */
    private fun MutableList<PlacedPicture>.birds(
        step: Long,
        start: Long,
    ) {
        if (step - start !in 0 until birdSteps) return
        val cycle = start / birdPeriod
        val along = ((step - start) / BIRD_SLOW).toInt()
        val leftToRight = cycle % 2 == 0L
        val lead = if (leftToRight) along - BIRD_MARGIN else width + BIRD_MARGIN - along
        val y = cloudTop + cloudRows + hash(BIRD_SPREAD, cycle)
        FLOCK.forEachIndexed { i, (back, down) ->
            val x = if (leftToRight) lead - back else lead + back
            val wing = (step / BIRD_FLAP + i) % 2
            add(PlacedPicture(birdLooks[wing.toInt()], x, y + down, FAR_LAYER))
        }
    }

    /** From dusk, fireflies wander slowly over the grass and blink. */
    private fun MutableList<PlacedPicture>.fireflies(step: Long) {
        val count = max(2, sceneWide / FIREFLY_SPACE)
        val high = min(FIREFLY_HIGH, ground - top - FIREFLY_LOW - FIREFLY_REACH_Y.toInt())
        repeat(count) { i ->
            val seed = i.toLong()
            val bx = sceneLeft + hash(sceneWide, seed, 1)
            val by = ground - FIREFLY_LOW - hash(max(1, high), seed, 2)
            val phase = hash(FIREFLY_PHASE, seed, 3)
            val t = (step + phase).toFloat()
            val x = bx + (sin(t / FIREFLY_WANDER_X) * FIREFLY_REACH_X).roundToInt()
            val y = by + (sin(t / FIREFLY_WANDER_Y) * FIREFLY_REACH_Y).roundToInt()
            val blink = ((step + phase) / FIREFLY_BLINK % FIREFLY_CYCLE).toInt()
            if (blink < FIREFLY_ON) {
                val look = fireflyLooks[if (blink == 0 || blink == FIREFLY_ON - 1) 1 else 0]
                add(PlacedPicture(look, x - look.width / 2, max(top + 1, y - look.height / 2), SCENE))
            }
        }
    }

    /** A toadstool of the scene: [cap] colour (0 red, 1 teal, 2 gold, 3 pink), its sizes, spots and where it stands. */
    private class Toadstool(
        val at: Float,
        val cap: Int,
        val capWide: Int,
        val capHigh: Int,
        val stemWide: Int,
        val stemHigh: Int,
        val spots: List<Spot>,
        val ring: Boolean = false,
    )

    private companion object {
        val BAYER = Dither.bayerMatrix(4)
        const val BAYER_CELLS = 16f
        const val DITHER_SPREAD = 0.12f

        const val QUIET_SHARE = 0.08f
        const val MIN_QUIET = 3
        const val GROUND_SHARE = 14
        const val GROUND_UP = 8
        const val FULL_ROOM = 104
        const val MAX_SCENE = 180
        const val TINY_WIDTH = 30
        const val TINY_ROOM = 20
        const val SMALL_WIDTH = 90
        const val SMALL_ROOM = 60

        /** The light: from the upper left. */
        const val SUN_X = 0.6f
        const val SUN_Y = 0.8f
        const val LIT_AT = 0.55f
        const val SHADE_AT = -0.05f
        const val INK = 0.55f
        const val MOON = 0xFF8C9CD8
        const val MOONLIGHT = 0.14f

        /** A cap's shine: where on it, its size and how flat. */
        const val SHINE_U = 0.42f
        const val SHINE_V = 0.66f
        const val SHINE_SIZE = 0.025f
        const val SHINE_FLAT = 2.5f
        const val SPOT_SHADE_AT = -0.2f
        const val SPOT_EDGE = 0.7f
        const val SPOT_MIX = 0.4f
        const val SPOT_LEAST = 0.8f
        const val FIBRES = 9
        const val FIBRE = 3
        const val CAP_SHADOW = 2
        const val STEM_EDGE = 0.6f
        const val STEM_LIGHT = 1f
        const val FOOT_FROM = 0.8f
        const val FOOT_FLARE = 1.5f
        const val RING_FROM = 12
        const val RING_AT = 4
        const val MIN_CAP = 6

        const val COTTAGE_AT = 0.5f
        const val COTTAGE_CAP_WIDE = 40
        const val COTTAGE_CAP_HIGH = 17
        const val COTTAGE_WALL_WIDE = 24
        const val COTTAGE_WALL_HIGH = 19
        const val TINY_CAP_WIDE = 12
        const val TINY_CAP_HIGH = 5
        const val TINY_WALL_WIDE = 7
        const val TINY_WALL_HIGH = 5
        const val WALL_FLARE = 2f
        const val CHIMNEY_UP = 5
        const val CHIMNEY_AT = 0.2f
        const val CHIMNEY_WIDE = 4
        const val CHIMNEY_BRICK = 3
        const val DOOR_AT = 0.14f
        val SMALL_DOOR = arrayOf(".fff.", "fLwdf", "fLwdf", "fLwkf", "fLwdf")
        const val SMALL_WINDOW_R = 1.5f
        const val LANTERN_AFTER = 5
        const val LANTERN_UP = 10
        val DOOR =
            arrayOf(
                "...fff...",
                ".ffLwwff.",
                ".fLwdwwf.",
                "fLwdwwdwf",
                "fLwdwwdwf",
                "fLwdwwdwf",
                "fLwdwwdwf",
                "fLwdwwkwf",
                "fLwdwwdwf",
                "fLwdwwdwf",
                "fLwdwwdwf",
                "fLwdwwdwf",
            )
        const val WINDOW_AT = 0.24f
        const val WINDOW_DOWN = 0.35f
        const val WINDOW_R = 2.6f
        const val ATTIC_AT = 0.16f
        const val ATTIC_UP = 0.45f
        const val ATTIC_R = 1.6f
        const val BOX_HALF = 3

        val COTTAGE_SPOTS =
            listOf(
                Spot(-0.62f, 0.38f, 2.6f),
                Spot(-0.2f, 0.8f, 2.2f),
                Spot(0.32f, 0.62f, 3f),
                Spot(0.78f, 0.22f, 2f),
                Spot(-0.95f, 0.08f, 1.5f),
            )
        val TINY_COTTAGE_SPOTS = listOf(Spot(-0.4f, 0.5f, 1.2f), Spot(0.45f, 0.45f, 1.2f))

        val TOADSTOOLS =
            listOf(
                Toadstool(
                    0.82f,
                    1,
                    26,
                    11,
                    6,
                    32,
                    listOf(Spot(-0.55f, 0.5f, 2.2f), Spot(0.05f, 0.78f, 2f), Spot(0.55f, 0.4f, 2.4f)),
                    ring = true,
                ),
                Toadstool(
                    0.95f,
                    3,
                    24,
                    10,
                    5,
                    52,
                    listOf(Spot(-0.45f, 0.55f, 2f), Spot(0.3f, 0.7f, 1.6f), Spot(0.7f, 0.25f, 1.6f)),
                    ring = true,
                ),
                Toadstool(
                    0.27f,
                    2,
                    20,
                    9,
                    6,
                    9,
                    listOf(Spot(-0.4f, 0.6f, 1.8f), Spot(0.35f, 0.5f, 2f)),
                ),
                Toadstool(0.07f, 0, 9, 5, 3, 5, listOf(Spot(-0.3f, 0.5f, 1f))),
            )
        const val SMALL_TOADSTOOLS = 3

        /** The far hills: across, radius and how far their sides go up above the grass; the castle's hill. */
        val FAR_HILLS =
            listOf(
                Triple(0.06f, 21f, 30),
                Triple(0.32f, 18f, 38),
                Triple(0.56f, 16f, 44),
                Triple(0.8f, 19f, 34),
            )
        const val CASTLE_HILL = 2
        const val TREE_SHADE = 0.82f

        /** Where the far hills have trees, across from their middles (-1 to 1), hill by hill. */
        val FAR_TREES = listOf(listOf(-0.5f), listOf(0.45f), listOf(), listOf(0.55f))
        const val CASTLE_SINK = 3
        const val MIST_FROM = 0.5f
        const val MIST_DITHER = 0.8f
        const val MIST_UP = 26
        const val RIM = 2
        const val RIM_TO = -0.15f

        /** The near hills, two rows of them: across, radius and how far their sides go up. */
        val HILLS =
            listOf(
                listOf(Triple(0.22f, 14f, 22), Triple(0.62f, 11f, 26), Triple(0.88f, 13f, 20)),
                listOf(Triple(0.04f, 16f, 10), Triple(0.44f, 13f, 14), Triple(0.76f, 15f, 6)),
            )
        const val HILL_DEEPEN = 0.5f

        const val BLOCK = 8
        const val SMALL_BLOCK = 6
        const val BLOCKS_AT = 0.66f
        const val BLOCKS_UP = 46
        const val LEDGE_AT = 0.77f
        const val LEDGE_UP = 28
        const val MIN_LEDGE_BLOCKS = 3
        const val TURF = 2
        const val TURF_TUFTS = 3
        const val TURF_DRIPS = 4
        const val GEM_SHARE = 0.28f
        const val STONE_SHORTEST = 4
        const val STONE_LONGEST = 8
        const val STONE_SEED = 7L

        const val CLOUD_WIDE = 20f
        const val CLOUD_ROWS = 22
        const val CLOUD_SPACE = 56
        const val CLOUD_JITTER = 12
        const val CLOUD_DRIFT = 24
        const val CLOUD_LIT = 0.45f
        val CLOUDS =
            listOf(
                listOf(0.1f to 3f, 0.35f to 5f, 0.62f to 4f, 0.85f to 3f),
                listOf(0.1f to 2.5f, 0.4f to 4f, 0.7f to 3f),
                listOf(0.1f to 3f, 0.3f to 4.5f, 0.55f to 6f, 0.8f to 4f, 1f to 3f),
            )

        const val GRASS_ROWS = 4
        const val GRASS_BUMP = 6
        const val GRASS_SPECKS = 5
        const val LIPS = 4
        const val BLADES = 7
        const val SOIL_DITHER = 0.8f
        const val PEBBLE_GAP = 16
        const val PEBBLE_ROWS = 6
        const val PEBBLE_DOWN = 3
        const val PEBBLE_QUIET = 5

        const val FLOWER_WIDE = 3
        const val FLOWER_HIGH = 7
        const val FLOWER_SPACE = 26
        const val FLOWER_JITTER = 6
        const val FLOWER_CLEAR = 8
        const val SWAY_STEPS = 6L
        val SWAY = intArrayOf(0, 1, 0, 2)

        const val SMOKE_LIFE = 18
        const val SMOKE_SLOW = 3L
        const val SMOKE_WIND = 4
        const val SMOKE_PUFFS = 3
        const val SMOKE_STILL = 20L
        const val SMOKE_LOOKS_MIN = 4
        val SMOKE_PUFFS_LOOKS =
            listOf(
                listOf("lb", "bs"),
                listOf(".lb.", "llbb", "lbbs", ".bs."),
                listOf(".llb.", "llbbb", "lbbbs", "lbbss", ".bss."),
                listOf(".l.b.", "l.b.b", ".b.s.", "b.s.s", ".s.s."),
            )

        const val SPARK_PERIOD = 40
        const val SPARK_STEPS = 2
        val SPARK_GLINT = intArrayOf(0, 1, 2, 1, 0)

        const val SURPRISE_PERIOD = 2_400L
        const val SURPRISE_SEED = 41L

        /** The surprise the golden block's is (#332). */
        const val GOLDEN_BLOCK = 0
        const val COIN_STEPS = 16
        const val COIN_HIGH = 14
        const val COIN_SPIN_STEPS = 2
        val COIN_SPIN = intArrayOf(0, 1, 2, 1)
        val BLOCK_BUMP = intArrayOf(1, 2, 1)
        val COIN_FACE = listOf(".LL.", "LSbd", "Lbbd", "Lbbd", "Lbbd", ".dd.")
        val COIN_TURN = listOf(".L.", "LSd", "Lbd", "Lbd", "Lbd", ".d.")
        val COIN_EDGE = listOf("L", "b", "b", "b", "b", "d")

        const val CRITTER_PERIOD = 1_200L
        const val CRITTER_SEED = 43L
        const val CRITTER_ROOM = 14
        const val CRITTER_REST = 24
        const val CRITTER_TURN = 8
        const val HOP = 4
        const val HOP_STEPS = 6
        val HOP_ARC = intArrayOf(0, 2, 3, 3, 2, 0)
        val CRITTER_SIT =
            listOf(
                "...gG..",
                "....G..",
                ".hbbbb.",
                "hbbbbbB",
                "bebbebB",
                "bcbbbcB",
                ".BBBBB.",
            )
        val CRITTER_HOP =
            listOf(
                "..gG...",
                "...G...",
                "..hbb..",
                ".hbbbB.",
                ".ebbeB.",
                ".cbbcB.",
                ".bbbbB.",
                "..B.B..",
            )

        const val HERO_OPEN = 3
        const val HERO_STRIDE = 2
        const val HERO_WAIT = 4
        const val HERO_WATCH = 14
        const val HERO_LEAST_JUMP = 8
        const val DOOR_CLEAR = 8

        /**
         * How high the hero is through its jump, as a share of the way up to the block, which it hits at [HERO_HIT] and
         * rides up as it bumps; it springs up quick and floats down slower, watching the coin.
         */
        val HERO_ARC = floatArrayOf(0f, 0.44f, 0.75f, 0.94f, 1f, 1f, 1f, 0.9f, 0.74f, 0.52f, 0.28f, 0f)
        const val HERO_HIT = 4
        val HERO_STAND =
            listOf(
                "...hho...",
                "..hoooO..",
                ".hooffff.",
                ".hoffeff.",
                ".hofffcf.",
                "..OssssS.",
                ".pooooOO.",
                "ppoooooO.",
                ".PooooOO.",
                "...b..b..",
                "...bb.bb.",
            )
        val HERO_WALK = HERO_STAND.dropLast(2) + listOf("..b...b..", ".bb...bb.")
        val HERO_JUMP =
            listOf(
                "...hho...",
                "..hoooO..",
                ".hooffff.",
                ".hoffeff.",
                ".hofffcf.",
                ".oOssssSo",
                "opooooOOo",
                "ppoooooO.",
                ".PooooOO.",
                "..bb.bb..",
                ".........",
            )

        const val BIRD_PERIOD = 600L
        const val BIRD_SEED = 47L
        const val BIRD_SLOW = 2L
        const val BIRD_MARGIN = 16
        const val BIRD_SPREAD = 10
        const val BIRD_FLAP = 3L
        val FLOCK = listOf(0 to 0, 7 to 3, 12 to -1)

        const val FIREFLY_SPACE = 24
        const val FIREFLY_HIGH = 34
        const val FIREFLY_LOW = 6
        const val FIREFLY_PHASE = 997
        const val FIREFLY_WANDER_X = 23f
        const val FIREFLY_WANDER_Y = 11f
        const val FIREFLY_REACH_X = 6f
        const val FIREFLY_REACH_Y = 3f
        const val FIREFLY_BLINK = 3L
        const val FIREFLY_CYCLE = 14
        const val FIREFLY_ON = 7

        /** The layers the moving pictures lie on. */
        const val FAR_LAYER = 1
        const val SCENE = 3

        // The colours, before the light and the haze: shine, lit, body, shade (and a cap's spots, lit and shaded).
        val CLOUD = longArrayOf(0xFFD8E2F4, 0xFFB8C6E4, 0xFF94A6CC, 0xFF7080AC)
        val DUSK_CLOUD = longArrayOf(0xFFF8C8A8, 0xFFE8A498, 0xFFB884A4, 0xFF866A9C)
        const val CLOUD_HAZE = 0.3f
        val FAR_HILL = longArrayOf(0xFF9AD8B4, 0xFF7CC4A4, 0xFF62AA94, 0xFF4E9084)
        const val FAR_HAZE = 0.3f
        const val DUSK_FAR_HAZE = 0.24f
        const val MIST_HAZE = 0.62f
        val CASTLE_STONE = longArrayOf(0xFFD0C8D8, 0xFFC4BCD0, 0xFF9E96B4, 0xFF7C7498)
        val CASTLE_ROOF = longArrayOf(0xFF6A8CE0, 0xFF5A7CD0, 0xFF4A62B0, 0xFF3A4C90)
        const val FLAG = 0xFFF0B83C
        val BACK_HILL = longArrayOf(0xFF64B060, 0xFF58A458, 0xFF448C4C, 0xFF347440)
        val HILL = longArrayOf(0xFF5CAC4C, 0xFF50A048, 0xFF3C8840, 0xFF2C6E38)
        const val HILL_HAZE = 0.22f
        val GRASS = longArrayOf(0xFF74C04C, 0xFF62B044, 0xFF48943A, 0xFF2E6E2E)
        val SOIL = listOf(0xFF6E4428, 0xFF52321E, 0xFF3C2416, 0xFF2C1A10, 0xFF1E120C)
        val PEBBLE = longArrayOf(0xFFB08458, 0xFFA07A50, 0xFF805C3C, 0xFF5C4028)
        val STEM = longArrayOf(0xFFCCC0A8, 0xFFB8AC94, 0xFF9C907A, 0xFF7A6E5E)
        const val GILL = 0xFF6A5A4C
        const val GILL_LIT = 0xFF8A7866
        val RED_CAP = longArrayOf(0xFFF08868, 0xFFE05038, 0xFFC0342A, 0xFF8C2220, 0xFFC8BEAC, 0xFF9C9080)
        val TEAL_CAP = longArrayOf(0xFF80D8D0, 0xFF38A8B0, 0xFF248898, 0xFF185E70, 0xFFC0D8D0, 0xFF8CA8A8)
        val GOLD_CAP = longArrayOf(0xFFF0C070, 0xFFE09830, 0xFFC07820, 0xFF8A5214, 0xFFD8CCA8, 0xFFA89870)
        val PINK_CAP = longArrayOf(0xFFF0A0C8, 0xFFD45C9C, 0xFFB04080, 0xFF7E2C60, 0xFFD8C4D0, 0xFFA890A4)
        val CAPS = listOf(RED_CAP, TEAL_CAP, GOLD_CAP, PINK_CAP)
        val STONE = longArrayOf(0xFFAEB69C, 0xFF9AA28A, 0xFF7E866E, 0xFF5E6652)
        const val MORTAR = 0xFF3C4234
        val GOLD = longArrayOf(0xFFF8D878, 0xFFE8B040, 0xFFC88C24, 0xFF8E5C14)
        val GEM = longArrayOf(0xFFB8F8F0, 0xFF60D8D0, 0xFF30A8B0, 0xFF1C7080)
        val WALL = longArrayOf(0xFFD0C4A8, 0xFFC0B498, 0xFFA49880, 0xFF7E7262)
        val WOOD = longArrayOf(0xFFB07040, 0xFF9A6038, 0xFF7A4628, 0xFF4E2A18)
        val CHIMNEY = longArrayOf(0xFFA8A0A8, 0xFF948C98, 0xFF746C7C, 0xFF545060)
        const val LAMP = 0xFFFFE27A
        const val LAMP_GLOW = 0xFFF0A048
        const val GLASS = 0xFF3A5878
        const val GLASS_SHADE = 0xFF6888A8
        val BOX_FLOWERS = listOf(0xFFE05068, 0xFF62B044, 0xFFF0C040, 0xFF62B044)
        val FLOWERS =
            listOf(
                0xFFF0C838 to 0xFFE07828,
                0xFFE86898 to 0xFFF0D060,
                0xFFE8E8F4 to 0xFFF0C040,
                0xFF7890F0 to 0xFFF0E070,
            )
        val SMOKE = longArrayOf(0xFFD8D8E0, 0xFFC8C8D4, 0xFFA8A8B8, 0xFF8888A0)
        const val SMOKE_HAZE = 0.25f
        const val SPARK = 0xFFFFF8D0
        const val SPARK_DIM = 0xFFF0D070
        const val BIRD = 0xFF2A3048
        const val FIREFLY = 0xFFF0FF90
        const val FIREFLY_GLOW = 0xFF98B048
        val HERO_HOOD = longArrayOf(0xFF94AACC, 0xFF6A80A8, 0xFF4C5E84)
        const val HERO_FACE = 0xFFF0C8A0
        val HERO_SCARF = longArrayOf(0xFFD8A848, 0xFFA87C30)
        const val HERO_BOOT = 0xFF4A3428
        const val DOORWAY = 0xFF2A1A14
        val CRITTER = longArrayOf(0xFFF0A080, 0xFFC0705A, 0xFF201418, 0xFFD85068, 0xFFF8C8A8)
    }
}

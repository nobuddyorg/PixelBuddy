package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.NEAR
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The lava castle (#310), as the last level of a classic game has it: far off a hazy range of jagged peaks and a
 * darker one nearer, their feet warm with the glow of a lava lake; out of the lake rises a crag of dark rock, one
 * mass lit from the upper left with a few broken strata and a second spire on its shoulder, and on its top the ruin
 * of a castle: a keep with its top broken off, a curtain wall with a breach and a dark gate, a small tower with gaps
 * in its battlements, a window of each lit faintly at dusk and at night, rubble at its foot. The lake is a thin band
 * of dark crust with molten seams, dithered, and the rock above it catches its glow; dark rocks in front frame it and
 * keep the bottom quiet for the app list. All of it muted and hazy, so it lies back behind the list: only the lava,
 * the embers and the lit windows glow.
 *
 * - Still: one picture.
 * - Calm: the lava's glow pulses slowly; embers rise from the lake on the heat, sway and fade.
 * - Lively: more embers; now and then a dragon crosses far off, a small silhouette flapping its wings, behind the
 *   near peaks and the castle. The peaks stand still. Rarely, on a big screen, a surprise (#332): a princess comes
 *   up behind the tower's battlements, waves, blows a heart and goes down again.
 *
 * Every picture is drawn once at construction; a frame only places them. Our own drawing: no game's castle, dragon,
 * characters or art.
 */
internal class LavaCastle(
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

    /** The rows from [top] down to the quiet bottom. */
    private val room: Int = max(1, quiet - top)

    /** The smallest previews get the crag and a small ruin only; the big ruin needs room. */
    private val tiny = width < TINY_WIDTH || room < TINY_ROOM
    private val big = !tiny && room >= BIG_ROOM && width >= BIG_WIDTH

    /** The lava lake's rows: a thin band just over the quiet bottom. */
    private val lakeTall = max(2, (room * LAKE_SHARE).roundToInt())

    /** The lake's rows, from its far shore down to the rocks in front. */
    val lake: IntRange = (quiet - lakeTall) until quiet
    private val lakeTop = lake.first

    /** The scene keeps to [MAX_SCENE] columns in the middle of a wide screen; the peaks and the lake go on. */
    private val sceneWide = min(width, MAX_SCENE)
    private val sceneLeft = (width - sceneWide) / 2

    /** The column [at] (0 to 1) across the scene. */
    private fun across(at: Float): Int = sceneLeft + (at * sceneWide).roundToInt()

    // ---- Colours ----

    private fun scenery(
        argb: Long,
        haze: Float = NEAR,
    ): Int = tones.scenery(argb, haze)

    /** A light of its own (the lava, an ember), as bright as text allows, by day and by night. */
    private fun glowing(argb: Long): Int = SkySprites.textSafe(Color(argb)).toArgb()

    private val mixCache = HashMap<Long, Int>()

    /** [argb] with [amount] (in hundredths) of [light] mixed in, as bright as text allows at most. */
    private fun warmed(
        argb: Int,
        light: Int,
        amount: Int,
    ): Int {
        if (amount <= 0) return argb
        val key = (argb.toLong() shl 32) or ((light and 0xFFFFFF).toLong() shl 8) or amount.toLong()
        return mixCache.getOrPut(key) {
            SkySprites.textSafe(SkySprites.mix(Color(argb), Color(light), amount / PERCENT)).toArgb()
        }
    }

    /**
     * [argb] with its colour damped: what the sky's haze gives it past [MUTE_FROM] saturation is mostly taken back
     * towards grey, so a sunset or a blue day only tints the rock a little.
     */
    private fun muted(
        argb: Int,
        keepShare: Float = MUTE_KEEP,
    ): Int {
        val r = argb shr 16 and 0xFF
        val g = argb shr 8 and 0xFF
        val b = argb and 0xFF
        val high = maxOf(r, g, b)
        val low = minOf(r, g, b)
        val saturation = if (high == 0) 0f else (high - low).toFloat() / high
        if (saturation <= MUTE_FROM) return argb
        val keep = (MUTE_FROM + (saturation - MUTE_FROM) * keepShare) / saturation
        val grey = (r + g + b) / 3f
        val damp = { c: Int -> (grey + (c - grey) * keep).roundToInt().coerceIn(0, 0xFF) }
        return SkySprites.textSafe(Color(damp(r), damp(g), damp(b))).toArgb()
    }

    /** The lava's glow on the rock round the lake: stronger at dusk and at night, when there is less other light. */
    private val heat = glowing(HEAT_LIGHT)
    private val glowStrength =
        when {
            tones.dark -> NIGHT_GLOW
            tones.night -> DUSK_GLOW
            else -> DAY_GLOW
        }

    /** A range of peaks' tones: its lit, half-lit and shaded flanks, its hazy foot. */
    private class Range(
        val lit: Int,
        val half: Int,
        val shade: Int,
        val foot: Int,
    )

    private val farRange =
        Range(
            muted(scenery(0xFF8C8290, FAR_HAZE), FAR_KEEP),
            muted(scenery(0xFF7A7082, FAR_HAZE), FAR_KEEP),
            muted(scenery(0xFF686074, FAR_HAZE), FAR_KEEP),
            muted(scenery(0xFF746A7A, FAR_HAZE + FOOT_HAZING), FAR_KEEP),
        )
    private val nearRange =
        Range(
            muted(scenery(0xFF625660, NEAR_HAZE)),
            muted(scenery(0xFF52474F, NEAR_HAZE)),
            muted(scenery(0xFF433940, NEAR_HAZE)),
            muted(scenery(0xFF4A3F46, NEAR_HAZE + FOOT_HAZING)),
        )

    /** The crag's rock from lit to deep shade. */
    private val rock =
        listOf(0xFF6A5E62, 0xFF584D53, 0xFF483E45, 0xFF3A3238, 0xFF2E282D).map { muted(scenery(it)) }

    /** The castle's dressed stone: lit, plain, shaded, its joints, and its dark openings. */
    private val stoneLit = muted(scenery(0xFF877C7A))
    private val stone = muted(scenery(0xFF706664))
    private val stoneShade = muted(scenery(0xFF574E50))
    private val joint = muted(scenery(0xFF4A4244))
    private val opening = scenery(0xFF141012)

    /** A lit window, and the dim light on the sill under it; unlit by day. */
    private val window = tones.lamp(WINDOW_LIGHT, 0xFF141012)
    private val windowDim = tones.lamp(0xFF8A4A2C, 0xFF574E50)

    /** The rocks in front: dark, and quiet behind the list. */
    private val ledgeTones = listOf(0xFF2E272B, 0xFF262024, 0xFF1E191C).map { muted(scenery(it)) }

    /** The lake: its crust, far and near, and its molten seams from dull to hot. */
    private val crustFar = scenery(0xFF3A2422)
    private val crust = scenery(0xFF2A1A1A)
    private val crustLit = warmed(crust, heat, CRUST_WARMTH)
    private val molten =
        listOf(glowing(0xFF6A3026), glowing(0xFF94462C), glowing(0xFFBA6838), glowing(0xFFD89256))

    // ---- Noise ----

    /** Smooth noise along [x], 0 to 1, from [cells] values round the width: it comes round without a seam. */
    private fun loop(
        x: Float,
        cells: Int,
        seed: Long,
    ): Float {
        val c = max(1, cells)
        val pos = (x / width * c).mod(c.toFloat())
        val i = pos.toInt().coerceIn(0, c - 1)
        val f = pos - i
        val a = hash(NOISE, seed, i.toLong()) / NOISE.toFloat()
        val b = hash(NOISE, seed, ((i + 1) % c).toLong()) / NOISE.toFloat()
        return a + (b - a) * f * f * (3 - 2 * f)
    }

    /** Sharp-crested noise along [x], 0 to 1, round the width: its tops are peaks, each flank its own steepness. */
    private fun ridged(
        x: Float,
        cells: Int,
        seed: Long,
    ): Float = 1f - abs(2 * loop(x, cells, seed) - 1)

    /** Smooth noise at [x], [y], 0 to 1, from values [cw] × [ch] pixels apart. */
    private fun field(
        x: Float,
        y: Float,
        cw: Int,
        ch: Int,
        seed: Long,
    ): Float {
        val fx = x / cw + FIELD_OFFSET
        val fy = y / ch + FIELD_OFFSET
        val ix = fx.toInt()
        val iy = fy.toInt()
        val tx = (fx - ix).let { it * it * (3 - 2 * it) }
        val ty = (fy - iy).let { it * it * (3 - 2 * it) }
        val v = { a: Int, b: Int -> hash(NOISE, seed, a.toLong(), b.toLong()) / NOISE.toFloat() }
        val upper = v(ix, iy) + (v(ix + 1, iy) - v(ix, iy)) * tx
        val lower = v(ix, iy + 1) + (v(ix + 1, iy + 1) - v(ix, iy + 1)) * tx
        return upper + (lower - upper) * ty
    }

    /** The ordered dithering's threshold at [x], [y], 0 to 1, as the sky has it. */
    private fun threshold(
        x: Int,
        y: Int,
    ): Float = (BAYER[y and 3][x and 3] + 0.5f) / BAYER_CELLS

    // ---- The peaks ----

    /**
     * A range of peaks round the whole width, standing on [base] and [most] rows high at most: jagged summits of
     * uneven heights, each flank its own steepness, shoulders and spurs on them; lit from the left, so a shadow runs
     * down from each summit to the right. Its valleys keep [floorShare] of its height. Its foot is warm with the
     * lake's glow, in ragged steps: no dithering, so it comes round the width without a seam.
     */
    private fun range(
        base: Int,
        most: Int,
        cells: Int,
        seed: Long,
        floorShare: Float,
        colors: Range,
    ): Picture {
        val out = Picture(width, height)
        val broad =
            FloatArray(width) { x ->
                val at = x.toFloat()
                RANGE_BIG * ridged(at, cells, seed) + RANGE_MID * ridged(at, cells * SHOULDERS, seed + 1) +
                    RANGE_SMALL * ridged(at, cells * SPURS, seed + 2)
            }
        val sky =
            IntArray(width) { x ->
                val fine = RANGE_FINE * (loop(x.toFloat(), cells * JAGS, seed + 3) - 0.5f)
                val rise = floorShare + (1 - floorShare) * (broad[x] + fine).coerceIn(0f, 1f)
                base - (most * rise).roundToInt() + hash(3, seed, x.toLong() / 2, 4) - 1
            }
        val slope = FloatArray(width) { x -> broad[(x + SLOPE_SPAN) % width] - broad[(x - SLOPE_SPAN).mod(width)] }
        val glowReach = max(2, (most * GLOW_REACH).roundToInt())
        for (x in 0 until width) {
            val deep = (most * FOOT_HAZE).roundToInt() + hash(FOOT_RAGGED, seed, x.toLong() / 2, 5)
            val leaning = SPUR_LEAN + SPUR_SWAY * loop(x.toFloat(), cells * SPURS, seed + 6)
            val ragged = ((loop(x.toFloat(), cells * GLOW_WAVES, seed + 8) - 0.5f) * GLOW_RAG).roundToInt()
            for (y in max(0, sky[x]) until min(height, base + 1)) {
                val d = y - sky[x]
                val s = slope[(x - (d * leaning).toInt()).mod(width)]
                val color =
                    when {
                        d > deep -> colors.foot
                        s > HALF_LIT -> colors.lit
                        s > -HALF_LIT -> colors.half
                        else -> colors.shade
                    }
                // The glow: a few steps, the nearest the lake the warmest, their edges ragged.
                val step = (GLOW_STEPS - (base - y + ragged) * GLOW_STEPS / glowReach).coerceIn(0, GLOW_STEPS)
                out[x, y] = warmed(color, heat, (glowStrength * step / GLOW_STEPS * PERCENT).roundToInt())
            }
        }
        return out
    }

    // ---- The castle ----

    private val castleRows =
        if (big) {
            listOf(
                "..#...........................",
                "..##.#........................",
                ".#####........................",
                ".######.......................",
                ".#######.............#.#...#..",
                ".########............#######..",
                ".########............#######..",
                ".###k####............#######..",
                ".###k####............###w###..",
                ".#########.#.......#.###w###..",
                ".#############....##########..",
                ".##############..###########..",
                ".###############.###########..",
                ".###ww######################..",
                ".###ww######################..",
                ".#######################k###..",
                ".#######################k###..",
                ".###########################..",
                ".############kk#############..",
                ".###########kkkk#############.",
                "############kkkk##############",
                "############kkkk##############",
                "############kkkk##############",
                "############kkkk##############",
            )
        } else {
            listOf(
                "..#..........",
                ".##.#........",
                ".####....#.#.",
                ".#w##....###.",
                ".####.#..#k#.",
                ".######.#####",
                "#####kk######",
                "#####kk######",
            )
        }

    /** The castle's parts, by their columns: the keep, the wall (set back, so a little darker) and the tower. */
    private val blocks: List<IntRange> = if (big) listOf(1..8, 9..20, 21..27) else listOf(1..4, 5..8, 9..12)

    /** Whether the castle's stone at [x], [y] lies on a joint: a course every few rows, its joints staggered. */
    private fun joints(
        x: Int,
        y: Int,
    ): Boolean {
        if (!big) return false
        val course = y % COURSE == COURSE - 1
        val upright = (x + (y / COURSE) * 2) % BLOCK_WIDE == 0
        return (course || upright) && hash(CRUMBLE, x.toLong(), y.toLong()) != 0
    }

    /**
     * The castle: dressed stone lit from the left, each part lit on its left side and shaded on its right, with a
     * course of joints every few rows, broken here and there where the stone has crumbled.
     */
    private val castle: Picture =
        run {
            val rows = castleRows
            val w = rows[0].length
            val h = rows.size
            require(rows.all { it.length == w }) { "every row of the castle must be as wide as the first" }
            val out = Picture(w, h)
            val solid = { x: Int, y: Int -> x in 0 until w && y in 0 until h && rows[y][x] != '.' }
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val c = rows[y][x]
                    if (c == '.') continue
                    val block = blocks.firstOrNull { x in it }
                    out[x, y] =
                        when {
                            c == 'k' -> opening
                            c == 'w' -> window
                            !solid(x, y - 1) || !solid(x - 1, y) -> stoneLit
                            !solid(x + 1, y) || block == null -> stoneShade
                            block == blocks[1] -> if (joints(x, y)) joint else stoneShade
                            x - block.first < 2 -> stoneLit
                            block.last - x < 1 -> stoneShade
                            joints(x, y) -> joint
                            else -> stone
                        }
                }
            }
            // The lit windows' dim light on the sill under them.
            for (y in 0 until h - 1) {
                for (x in 0 until w) {
                    if (rows[y][x] == 'w' && rows[y + 1][x] == '#') out[x, y + 1] = windowDim
                }
            }
            out
        }

    // ---- The crag ----

    /** The castle's left column, the crag's top under it and the castle's top row. */
    private val castleX = across(CASTLE_AT) - castle.width / 2
    private val plateau = max(top + castle.height, top + (room * PLATEAU_SHARE).roundToInt())
    private val castleY = plateau - castle.height + 1

    /** Where the crag stands in the lake: the lava before its foot lies in front of it. */
    private val foot = lakeTop + max(1, lakeTall * FOOT_SHARE / SHARES)

    /** How far the crag falls from its top to its foot, and how wide its flanks are for that. */
    private val drop = max(2, foot - plateau)
    private val spread = (drop.toFloat() / FULL_DROP).coerceIn(MIN_SPREAD, MAX_SPREAD) * FLANK_SPREAD

    /**
     * The crag's top in each column, or [NONE] where it is not: steep under the castle and spreading towards its foot,
     * a notch and a second spire on its right shoulder, its line broken by bumps and jags at every scale.
     */
    private val crest: IntArray =
        IntArray(width) { x ->
            val dx: Float
            val points: List<Pair<Float, Float>>
            when {
                x < castleX -> {
                    dx = (castleX - x) / spread
                    points = LEFT_FLANK
                }

                x >= castleX + castle.width -> {
                    dx = (x - castleX - castle.width + 1) / spread
                    points = RIGHT_FLANK
                }

                else -> {
                    return@IntArray plateau
                }
            }
            if (dx > points.last().first) return@IntArray NONE
            val after = points.indexOfFirst { it.first >= dx }.coerceAtLeast(1)
            val (u0, h0) = points[after - 1]
            val (u1, h1) = points[after]
            val t = ((dx - u0) / (u1 - u0)).coerceIn(0f, 1f)
            val fall = (h0 + (h1 - h0) * t) / FULL_DROP * drop
            val rough =
                if (tiny) {
                    0f
                } else {
                    val calm = (dx / CALM_NEAR_CASTLE).coerceAtMost(1f)
                    ROUGH
                        .sumOf { (cells, rows) ->
                            ((field(x.toFloat(), 0f, cells, 1, cells.toLong()) - 0.5f) * 2 * rows).toDouble()
                        }.toFloat() * calm * sqrt(drop / FULL_DROP) +
                        // And a pixel's jag here and there, so no stretch of it runs ruled straight.
                        hash(2, x.toLong(), CREST_JAG_SEED) * calm
                }
            min(foot - 1, max(plateau, plateau + (fall + rough).roundToInt()))
        }

    /** The crag: one dark mass rising out of the lake, its flanks lit and shaded, a few broken strata, warm below. */
    private fun crag(out: Picture) {
        val levels = IntArray(width * height) { -1 }
        // The crag's top, smoothed: where it rises to the right, it faces the light from the left.
        val surface = { x: Int -> crest.getOrElse(x) { NONE }.coerceAtMost(foot).toFloat() }
        val smooth =
            FloatArray(
                width,
            ) { x -> (-SMOOTH..SMOOTH).sumOf { surface(x + it).toDouble() }.toFloat() / (SMOOTH * 2 + 1) }
        val at = { x: Int -> smooth.getOrElse(x) { foot.toFloat() } }
        val facing = FloatArray(width) { x -> at(x - SLOPE_SPAN) - at(x + SLOPE_SPAN) }
        for (x in 0 until width) {
            if (crest[x] == NONE) continue
            val bottom = foot + hash(2, x.toLong() / 2, 3)
            for (y in crest[x] until bottom) {
                val d = y - crest[x]
                // Below the top a column takes the light of one up to its left: shadows lean down to the right.
                val lean = (d * CRAG_LEAN).toInt()
                val f = facing[(x - lean).coerceIn(0, width - 1)]
                var level =
                    when {
                        d == 0 && f >= 0 -> 0
                        f > FACING -> 1
                        f > -FACING -> 2
                        else -> 3
                    }
                // Its planes: a step lighter or darker here and there, in soft patches.
                val plane = field(x.toFloat() + d * CRAG_LEAN, y.toFloat(), PLANE_WIDE, PLANE_TALL, 4)
                if (plane > PLANE_LIGHT && level > 0) level--
                if (plane < PLANE_DARK && level < rock.size - 2) level++
                // Deep down, it falls into shadow.
                if (d > (bottom - crest[x]) * DEEP_SHARE && level < rock.size - 1) level++
                levels[y * width + x] = level
            }
        }
        if (!tiny) strata(levels)
        val reach = max(2, (drop * CRAG_GLOW).roundToInt())
        for (y in 0 until height) {
            for (x in 0 until width) {
                val l = levels[y * width + x]
                if (l < 0) continue
                out[x, y] = warmed(rock[l], heat, glowAt(x, y, foot, reach))
            }
        }
        // Rubble at the castle's foot, fallen from its walls.
        if (!tiny) {
            RUBBLE.forEach { (along, size) ->
                val x = if (along < 0) castleX + along else castleX + castle.width - 1 + along
                for (i in 0 until size) {
                    val c = crest.getOrElse(x + i) { NONE }
                    if (c != NONE) out[x + i, c - 1] = if (i == 0) stoneLit else stone
                }
            }
        }
    }

    /**
     * How much of the lava's glow lies on rock at [x], [y], [reach] rows at most above [lake], in hundredths: in a
     * few steps, the nearest the warmest, their edges ragged and, where dithering, a fringe dithered between them.
     */
    private fun glowAt(
        x: Int,
        y: Int,
        lake: Int,
        reach: Int,
    ): Int {
        val near = 1f - (lake - y).toFloat() / reach
        if (near <= 0f) return 0
        val ragged = (field(x.toFloat(), y.toFloat(), GLOW_RAGGED, 2, 12) - 0.5f) * GLOW_JITTER
        val fringe = if (tones.dithering) (threshold(x, y) - 0.5f) * GLOW_FRINGE else 0f
        val step = ((near + ragged + fringe) * GLOW_STEPS).toInt().coerceIn(0, GLOW_STEPS)
        return (glowStrength * step / GLOW_STEPS * PERCENT).roundToInt()
    }

    /** A few broken strata in the crag's [levels]: short dark seams, dipping a little, with gaps. */
    private fun strata(levels: IntArray) {
        val left = castleX - (spread * LEFT_FLANK.last().first).toInt()
        val wide = castle.width + (spread * (LEFT_FLANK.last().first + RIGHT_FLANK.last().first)).toInt()
        repeat(STRATA) { k ->
            val n = k.toLong()
            val x0 = left + hash(max(1, wide), n, 5)
            val y0 = plateau + drop / STRATA_ROWS + hash(max(1, drop * 2 / 3), n, 6)
            val length = STRATA_LENGTH + hash(STRATA_LENGTH, n, 7)
            val dip = if (hash(2, n, 8) == 0) 1 else -1
            for (i in 0 until length) {
                if (hash(STRATA_GAPS, n, i.toLong(), 9) == 0) continue
                val x = x0 + i
                val y = y0 + dip * i / STRATA_DIP
                if (x !in 0 until width || y !in 0 until height) continue
                val l = levels[y * width + x]
                if (l >= 0 && y > crest[x] + 1) levels[y * width + x] = min(rock.size - 1, l + 2)
            }
        }
    }

    // ---- The rocks in front ----

    /** The rocks' top in each column: low across, a jagged outcrop on the left, a smaller one on the right. */
    private val ledgeTop: IntArray =
        IntArray(width) { x ->
            val u = (x + 0.5f) / width
            val bump = (field(x.toFloat(), 0f, LEDGE_WAVE, 1, 8) * LEDGE_BUMPS).roundToInt()
            val outcrop =
                when {
                    u < LEFT_OUTCROP -> (1 - u / LEFT_OUTCROP).let { it * (2 - it) } * LEFT_RISE
                    u > RIGHT_OUTCROP -> ((u - RIGHT_OUTCROP) / (1 - RIGHT_OUTCROP)).let { it * (2 - it) } * RIGHT_RISE
                    else -> 0f
                }
            val rough =
                if (outcrop > 0 && !tiny) {
                    (field(x.toFloat(), 0f, OUTCROP_CELL, 1, 9) - 0.5f) * OUTCROP_JAGS
                } else {
                    0f
                }
            quiet - 1 - bump - (outcrop * lakeTall + rough * outcrop).roundToInt().coerceAtLeast(0)
        }

    /** The rocks in front: dark and calm, darkening downwards, their top edge catching the lake's glow. */
    private fun ledge(out: Picture) {
        val shades = Picture(1, height)
        shades.gradient(0, quiet, height, ledgeTones[1], ledgeTones[2], tones.dithering)
        for (x in 0 until width) {
            for (y in max(top, ledgeTop[x]) until height) {
                val d = y - ledgeTop[x]
                out[x, y] =
                    when {
                        d == 0 -> warmed(ledgeTones[0], heat, (glowStrength * RIM * PERCENT).roundToInt())
                        d == 1 && hash(2, x.toLong(), 13) == 0 -> ledgeTones[0]
                        y < quiet -> ledgeTones[1]
                        else -> shades[0, y]
                    }
            }
        }
    }

    // ---- The layers, made once ----

    /** This picture with nothing over [top]. */
    private fun Picture.keptLow(): Picture =
        also { for (y in 0 until min(top, height)) for (x in 0 until width) this[x, y] = 0 }

    /** The crag and the castle on it, the whole height of the area. */
    val cragAndCastle: Picture =
        Picture(width, height).also {
            crag(it)
            it.draw(castle, castleX, castleY)
            it.keptLow()
        }

    /** The rocks in front, the whole height of the area. */
    val rocksInFront: Picture = Picture(width, height).also { ledge(it) }.keptLow()

    /** Where the castle stands: its left column and top row; and its picture. */
    val castleAt: Pair<Int, Int> get() = castleX to castleY
    val castlePicture: Picture get() = castle

    override val layers: List<BackdropLayer>

    init {
        val base = lakeTop + 1
        val (farTop, far) =
            range(
                base,
                ((base - top) * FAR_TALL).roundToInt(),
                max(1, width / FAR_CELL),
                FAR_SEED,
                FAR_FLOOR,
                farRange,
            ).keptLow().cropped()
        val (nearTop, near) =
            range(
                base,
                ((base - top) * NEAR_TALL).roundToInt(),
                max(1, width / NEAR_CELL),
                NEAR_SEED,
                NEAR_FLOOR,
                nearRange,
            ).keptLow().cropped()
        val (cragTop, crag) = cragAndCastle.cropped()
        val (frontTop, front) = rocksInFront.cropped()
        layers =
            listOf(
                BackdropLayer(farTop, far),
                BackdropLayer(nearTop, near),
                BackdropLayer(cragTop, crag),
                BackdropLayer(frontTop, front),
            )
    }

    // ---- What moves ----

    /**
     * The lake in its looks, from its dullest to its hottest: dark crust with molten seams, short and close far off,
     * longer and fewer near, and a thin glowing line along its far shore; the seams widen and warm a step a look.
     * Still, it shows its middle look.
     */
    val lavaLooks: List<Picture>

    init {
        // How hot each pixel of the lake is, the far rows hotter; the seams are its hottest [MOLTEN_SHARE], at any
        // size, in the middle look.
        val heats =
            FloatArray(width * lakeTall) { i ->
                val r = i / width
                val t = r.toFloat() / (lakeTall - 1)
                val cw = (LAVA_FAR_CELL + (LAVA_NEAR_CELL - LAVA_FAR_CELL) * t).roundToInt()
                field((i % width).toFloat(), r * LAVA_ROW, cw, 1, 11) + (1 - t) * LAVA_FAR_HEAT
            }
        val seam = heats.sortedArray()[((heats.size - 1) * (1 - MOLTEN_SHARE)).roundToInt()]
        lavaLooks =
            List(LAVA_LOOKS) { look ->
                Picture(width, lakeTall).also { out ->
                    for (r in 0 until lakeTall) {
                        val far = r < lakeTall / 2
                        for (x in 0 until width) {
                            val hot = heats[r * width + x] - seam + (look - LAVA_LOOKS / 2) * LAVA_PULSE
                            out[x, r] =
                                when {
                                    r == 0 && hot > 0 -> molten[1]

                                    r == 0 -> if (threshold(x, r) < LAVA_SEAM) molten[0] else crustLit

                                    hot > LAVA_HOT -> molten[3]

                                    hot > LAVA_MID -> molten[2]

                                    hot > LAVA_DIM -> molten[1]

                                    hot > 0 -> molten[0]

                                    hot > -LAVA_EDGE &&
                                        (
                                            !tones.dithering || threshold(
                                                x,
                                                r,
                                            ) < (hot + LAVA_EDGE) / LAVA_EDGE
                                        ) -> crustLit

                                    far -> crustFar

                                    else -> crust
                                }
                        }
                    }
                }
            }
    }

    /** An ember as it rises and fades: a bright speck with a tail, a dimmer one, a glowing speck, a dim one. */
    val emberLooks: List<Picture> =
        run {
            val colors = mapOf('a' to molten[3], 'b' to molten[2], 'c' to molten[1], 'd' to molten[0])
            listOf(listOf("a", "c"), listOf("b", "d"), listOf("b"), listOf("c"), listOf("d")).map {
                picture(colors, *it.toTypedArray())
            }
        }

    /** Where an ember may come up: lake pixels in sight, in front of the crag and behind the rocks in front. */
    val vents: List<Pair<Int, Int>> =
        (lakeTop + 1 until min(quiet - 1, lakeTop + 1 + max(1, lakeTall / 2))).flatMap { y ->
            (0 until width).filter { x -> cragAndCastle[x, y] == 0 && rocksInFront[x, y] == 0 }.map { it to y }
        }

    /** How far an ember rises at most. */
    private val emberRise = max(2, (room * EMBER_RISE).roundToInt())

    /** The dragon, facing right with its wings up, level and down, and the same facing left. */
    val dragonLooks: List<Picture> =
        run {
            val colors =
                mapOf('D' to muted(scenery(DRAGON, DRAGON_HAZE)), 'd' to muted(scenery(DRAGON_WING, DRAGON_HAZE)))
            val right = DRAGON_POSES.map { picture(colors, *it.toTypedArray()) }
            right + right.map { it.mirrored() }
        }

    /** The rows the dragon flies in: high over the peaks, well below the clock. */
    private val dragonRows = top + DRAGON_CLEAR until max(top + DRAGON_CLEAR + 1, top + (room * DRAGON_BAND).toInt())

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            if (lively && !tiny) dragon(step)
            add(PlacedPicture(lavaLooks[if (calm) pulse(step) else LAVA_LOOKS / 2], 0, lakeTop, NEAR_LAYER))
            if (calm && !tiny) embers(step, if (lively) LIVELY_EMBERS else CALM_EMBERS)
            princess(surpriseAt(step, surprise, lively, SURPRISE_PERIOD, SURPRISE_SEED).age(PRINCESS, step))
        }

    // ---- The surprise (#332) ----

    /** Its surprise, only where the castle is big enough for its tower's window: the princess waving. */
    override val surprises: Int get() = if (big) 1 else 0

    override fun surpriseSteps(index: Int): Int = PRINCESS_STEPS.toInt()

    /** How the princess is lit: by day as the world's light makes her, at dusk and at night by the lava's glow. */
    private fun glowLit(argb: Long): Int = if (tones.night) glowing(argb) else scenery(argb)

    /**
     * A princess of our own over the tower's battlements, from her crown to her shoulders, outlined dark so she reads
     * against the sky: a gold crown, auburn hair, a pink dress; coming up (her crown, then her head), with her arm
     * down, and waving it out and in. Last, the little heart she blows.
     */
    val princessLooks: List<Picture> =
        run {
            val colors =
                mapOf(
                    'y' to glowLit(0xFFFFC830),
                    'h' to glowLit(0xFFA04A24),
                    'f' to glowLit(0xFFF4C8A4),
                    'a' to glowLit(0xFFF4C8A4),
                    'e' to scenery(0xFF1C1010),
                    'm' to glowLit(0xFFA02838),
                    'd' to glowLit(0xFFF070B0),
                )
            val outline = scenery(PRINCESS_OUTLINE)
            val figures =
                listOf(PRINCESS_DOWN, PRINCESS_OUT, PRINCESS_IN).map { rows ->
                    // Outlined, but not under her: she stands on the battlements, behind them.
                    picture(colors, *rows.toTypedArray()).outlined(outline).let { it.rows(0, it.height - 1) }
                }
            val down = figures[0]
            PRINCESS_COMING.map { down.rows(0, it) } + figures +
                picture(mapOf('r' to glowLit(0xFFE8385A)), *HEART.toTypedArray()).outlined(outline)
        }

    /** The princess's looks: coming up, her arm down, waving out and in, and the heart. */
    private val princessDown = PRINCESS_COMING.size
    private val heart = princessLooks.last()

    /** The row her feet are hidden on: the tower's battlements; and her left column, the tower's middle under her. */
    private val battlements = castleY + TOWER_TOP
    private val princessX = castleX + TOWER_MIDDLE - (princessLooks[princessDown].width - PRINCESS_ARM) / 2

    /**
     * The princess's moment [t] steps in, if it is on: she comes up behind the tower's battlements, crown first, waves,
     * blows a heart that floats up and away, and goes down again. Never up into the upper half.
     */
    private fun MutableList<PlacedPicture>.princess(t: Long) {
        if (!big || t !in 0 until PRINCESS_STEPS) return
        val from = min(t, PRINCESS_STEPS - 1 - t)
        val coming = PRINCESS_COMING.size * PRINCESS_RISE
        val look =
            when {
                from < coming -> (from / PRINCESS_RISE).toInt()
                from < coming + PRINCESS_PAUSE -> princessDown
                else -> princessDown + 1 + ((t / WAVE_STEPS) % 2).toInt()
            }
        val figure = princessLooks[look]
        val y = battlements - figure.height
        if (y > height / 2) add(PlacedPicture(figure, princessX, y, CRAG_LAYER))
        val blown = t - HEART_FROM
        if (blown in 0 until HEART_RISE * HEART_SLOW) {
            val heartY = y - heart.height + HEART_DOWN - (blown / HEART_SLOW).toInt()
            val heartX = princessX + figure.width - PRINCESS_ARM + (blown / HEART_DRIFT).toInt()
            if (heartY > height / 2) add(PlacedPicture(heart, heartX, heartY, CRAG_LAYER))
        }
    }

    /** The lava's look at [step]: it warms and cools slowly, a look at a time. */
    private fun pulse(step: Long): Int {
        val wave = sin(2 * PI * step / PULSE_STEPS) + PULSE_RIPPLE * sin(2 * PI * step / PULSE_RIPPLE_STEPS)
        val v = ((wave / (1 + PULSE_RIPPLE) + 1) / 2 * LAVA_LOOKS).toInt()
        return v.coerceIn(0, LAVA_LOOKS - 1)
    }

    /** Embers rising from the lake, [count] at most at a time: each rises on the heat, sways and fades out. */
    private fun MutableList<PlacedPicture>.embers(
        step: Long,
        count: Int,
    ) {
        if (vents.isEmpty()) return
        repeat(count) { i ->
            val n = i.toLong()
            val period = EMBER_PERIOD + hash(EMBER_PERIOD, n, 1)
            val shifted = step + hash(period, n, 2)
            val t = shifted % period
            val life = min(emberRise * EMBER_SLOW, EMBER_LIFE + hash(EMBER_LIFE_SPREAD, n, 3)).toLong()
            if (t >= life) return@repeat
            val rise = shifted / period
            val (x0, y0) = vents[hash(vents.size, n, rise, 4)]
            // It comes up just at its vent, then sways about it.
            val sway = (sin(2 * PI * t / (EMBER_SWAY + hash(EMBER_SWAY, n, 5)) + n) - sin(n.toDouble())) * EMBER_SWING
            val wind = t / EMBER_DRIFT * (if (hash(2, n, rise, 6) == 0) 1 else -1)
            val look = emberLooks[min(emberLooks.size - 1, (t * emberLooks.size / life).toInt())]
            add(PlacedPicture(look, x0 + (sway + wind).roundToInt(), y0 - (t / EMBER_SLOW).toInt(), CRAG_LAYER))
        }
    }

    /** Now and then the dragon crosses far off, from either side, rising and falling a little as it flaps. */
    private fun MutableList<PlacedPicture>.dragon(step: Long) {
        val span = width + DRAGON_MARGIN * 2
        val period = max(DRAGON_PERIOD, span * DRAGON_SLOW + DRAGON_REST)
        val cycle = step / period
        val along = (step % period).toInt()
        if (along >= span * DRAGON_SLOW) return
        val leftToRight = cycle % 2 == 0L
        val moved = along / DRAGON_SLOW
        val x = if (leftToRight) moved - DRAGON_MARGIN else width + DRAGON_MARGIN - moved
        val bob = (sin(2 * PI * along / DRAGON_BOB) * DRAGON_BOB_ROWS).roundToInt()
        val y = dragonRows.first + hash(dragonRows.count(), cycle, 1) + bob
        val pose = DRAGON_BEATS[(along / DRAGON_FLAP) % DRAGON_BEATS.size]
        val look = dragonLooks[pose + if (leftToRight) 0 else DRAGON_POSES.size]
        add(PlacedPicture(look, x - look.width / 2, max(top, y), FAR_LAYER))
    }

    private companion object {
        const val QUIET_SHARE = 0.12f
        const val MIN_QUIET = 3
        const val PERCENT = 100f
        const val NOISE = 1000
        const val FIELD_OFFSET = 1000f
        const val BAYER_CELLS = 16f
        val BAYER = Dither.bayerMatrix(4)

        /** No crag in this column. */
        const val NONE = Int.MAX_VALUE

        const val TINY_WIDTH = 30
        const val TINY_ROOM = 18
        const val BIG_WIDTH = 60
        const val BIG_ROOM = 70

        /** The scene keeps to this many columns in the middle of a wide screen. */
        const val MAX_SCENE = 160

        /** The lake's share of the rows over the quiet bottom. */
        const val LAKE_SHARE = 0.11f

        /** How the sky's colour is damped on the scenery: from what saturation, and how much of the rest stays. */
        const val MUTE_FROM = 0.18f
        const val MUTE_KEEP = 0.35f
        const val FAR_KEEP = 0.1f
        const val FAR_HAZE = 0.5f
        const val NEAR_HAZE = 0.26f
        const val FOOT_HAZING = 0.12f

        /** The lava's glow on the rock, and its strength at night, at dusk and by day, in shares of its colour. */
        const val HEAT_LIGHT = 0xFFC8582AL
        const val NIGHT_GLOW = 0.36f
        const val DUSK_GLOW = 0.32f
        const val DAY_GLOW = 0.2f
        const val GLOW_STEPS = 3
        const val GLOW_REACH = 0.3f
        const val CRAG_GLOW = 0.28f
        const val GLOW_RAGGED = 3
        const val GLOW_WAVES = 9
        const val GLOW_RAG = 3f
        const val GLOW_JITTER = 0.3f
        const val GLOW_FRINGE = 0.12f
        const val CRUST_WARMTH = 18
        const val RIM = 0.6f

        const val WINDOW_LIGHT = 0xFFFFE27AL

        /** The ranges: how tall, their cells, the share of their height their valleys keep, and their seeds. */
        const val FAR_TALL = 0.5f
        const val NEAR_TALL = 0.28f
        const val FAR_CELL = 40
        const val NEAR_CELL = 30
        const val FAR_FLOOR = 0.2f
        const val NEAR_FLOOR = 0.25f
        const val FAR_SEED = 31L
        const val NEAR_SEED = 47L
        const val RANGE_BIG = 0.62f
        const val RANGE_MID = 0.26f
        const val RANGE_SMALL = 0.12f
        const val RANGE_FINE = 0.14f
        const val SHOULDERS = 2
        const val SPURS = 5
        const val JAGS = 13
        const val SLOPE_SPAN = 2
        const val HALF_LIT = 0.07f
        const val SPUR_LEAN = 0.25f
        const val SPUR_SWAY = 0.3f
        const val FOOT_HAZE = 0.55f
        const val FOOT_RAGGED = 3

        /** The castle: across the scene, how far down its foot stands, and its stone's courses. */
        const val CASTLE_AT = 0.6f
        const val PLATEAU_SHARE = 0.47f
        const val COURSE = 3
        const val BLOCK_WIDE = 4
        const val CRUMBLE = 4

        /** The crag's foot in the lake, in [SHARES] of its rows from the far shore. */
        const val FOOT_SHARE = 2
        const val SHARES = 5

        /** The crag's flanks, out from the castle (columns, rows down) for a fall of [FULL_DROP] rows. */
        const val FULL_DROP = 54f
        const val MIN_SPREAD = 0.55f
        const val MAX_SPREAD = 1.1f
        const val FLANK_SPREAD = 0.7f
        val LEFT_FLANK =
            listOf(
                0f to 0f,
                2f to 3f,
                4f to 9f,
                6f to 14f,
                8f to 9f,
                9f to 10f,
                11f to 19f,
                13f to 26f,
                16f to 32f,
                19f to 35f,
                23f to 41f,
                28f to 47f,
                36f to 54f,
            )
        val RIGHT_FLANK =
            listOf(
                0f to 0f,
                2f to 2f,
                4f to 7f,
                6f to 14f,
                8f to 11f,
                11f to 4f,
                12f to 5f,
                14f to 11f,
                17f to 18f,
                21f to 21f,
                25f to 27f,
                30f to 36f,
                36f to 46f,
                44f to 54f,
            )

        /** The crag's line broken at three scales: cells and rows either way; smooth for a few columns by the castle. */
        val ROUGH = listOf(11 to 4.5f, 5 to 2f, 2 to 1f)
        const val CALM_NEAR_CASTLE = 3f
        const val CREST_JAG_SEED = 21L
        const val SMOOTH = 2
        const val CRAG_LEAN = 0.35f
        const val FACING = 1.5f
        const val PLANE_WIDE = 7
        const val PLANE_TALL = 5
        const val PLANE_LIGHT = 0.72f
        const val PLANE_DARK = 0.25f
        const val DEEP_SHARE = 0.7f
        const val STRATA = 6
        const val STRATA_ROWS = 6
        const val STRATA_LENGTH = 6
        const val STRATA_GAPS = 4
        const val STRATA_DIP = 4

        /** Fallen stones at the castle's foot: columns out from its side (negative: left), and how many. */
        val RUBBLE = listOf(-2 to 2, -5 to 1, 1 to 2, 4 to 1)

        /** The rocks in front: their bumps, outcrops on either side, and their tones. */
        const val LEDGE_WAVE = 6
        const val LEDGE_BUMPS = 2f
        const val LEFT_OUTCROP = 0.2f
        const val LEFT_RISE = 0.9f
        const val RIGHT_OUTCROP = 0.85f
        const val RIGHT_RISE = 0.45f
        const val OUTCROP_JAGS = 5f
        const val OUTCROP_CELL = 5

        /** The lava: its looks, its cells far and near, and where its seams lie. */
        const val LAVA_LOOKS = 5
        const val LAVA_FAR_CELL = 4
        const val LAVA_NEAR_CELL = 9
        const val LAVA_ROW = 0.9f
        const val LAVA_PULSE = 0.025f
        const val LAVA_FAR_HEAT = 0.2f
        const val MOLTEN_SHARE = 0.22f
        const val LAVA_HOT = 0.27f
        const val LAVA_MID = 0.17f
        const val LAVA_DIM = 0.08f
        const val LAVA_EDGE = 0.1f
        const val LAVA_SEAM = 0.5f
        const val PULSE_STEPS = 160.0
        const val PULSE_RIPPLE = 0.3
        const val PULSE_RIPPLE_STEPS = 67.0

        /** Embers: how many at a time, how often and how long, how slowly they rise and how far, how they sway. */
        const val CALM_EMBERS = 5
        const val LIVELY_EMBERS = 10
        const val EMBER_PERIOD = 70
        const val EMBER_LIFE = 40
        const val EMBER_LIFE_SPREAD = 24
        const val EMBER_SLOW = 2
        const val EMBER_RISE = 0.3f
        const val EMBER_SWAY = 16
        const val EMBER_SWING = 1.0
        const val EMBER_DRIFT = 18.0

        /** The dragon: its colours, how far its rows lie under [top], how often it comes and how fast it flies. */
        const val DRAGON = 0xFF2A2026L
        const val DRAGON_WING = 0xFF3A2E36L
        const val DRAGON_HAZE = 0.3f
        const val DRAGON_CLEAR = 3
        const val DRAGON_BAND = 0.22f
        const val DRAGON_PERIOD = 1_400
        const val DRAGON_REST = 200
        const val DRAGON_MARGIN = 12
        const val DRAGON_SLOW = 2
        const val DRAGON_FLAP = 3
        const val DRAGON_BOB = 40
        const val DRAGON_BOB_ROWS = 1.5

        /** Its wings' beat: up, level, down, level. */
        val DRAGON_BEATS = listOf(0, 1, 2, 1)
        val DRAGON_POSES =
            listOf(
                listOf(
                    "..d..d........",
                    "..dd.dd.......",
                    "...ddddd......",
                    "....dddd...DD.",
                    "....DDDD..DDDD",
                    "..DDDDDDDDD...",
                    "DD............",
                    "..............",
                ),
                listOf(
                    "..............",
                    "..............",
                    "..dddddddd....",
                    "...dddddd..DD.",
                    "....DDDD..DDDD",
                    "..DDDDDDDDD...",
                    "DD............",
                    "..............",
                ),
                listOf(
                    "..............",
                    "..............",
                    "..............",
                    "...........DD.",
                    "....DDDD..DDDD",
                    "..DDDDDDDDD...",
                    "DD..dddddd....",
                    "......dd.d....",
                ),
            )

        /**
         * The surprise (#332): its index, how often it comes while lively (a few times an hour) and when in that time,
         * how long it lasts; the steps each look takes as the princess comes up, how long she waits before waving, a
         * wave's steps; when the heart is blown, how many rows it floats up, a row every how many steps, a column out
         * every how many, how far down from her top it starts.
         */
        const val PRINCESS = 0
        const val SURPRISE_PERIOD = 4_800L
        const val SURPRISE_SEED = 48L
        const val PRINCESS_STEPS = 104L
        const val PRINCESS_RISE = 3L
        const val PRINCESS_PAUSE = 6L
        const val WAVE_STEPS = 3L
        const val HEART_FROM = 36L
        const val HEART_RISE = 10
        const val HEART_SLOW = 3
        const val HEART_DRIFT = 8
        const val HEART_DOWN = 4

        /** The tower in the big castle: the row of its battlements, its middle column. */
        const val TOWER_TOP = 4
        const val TOWER_MIDDLE = 24

        /** The princess: her outline; how many rows of her show as she comes up; the columns her waving arm takes. */
        const val PRINCESS_OUTLINE = 0xFF120A0EL
        val PRINCESS_COMING = listOf(4, 7)
        const val PRINCESS_ARM = 3

        /** The princess: her crown, her hair, her face, her shoulders; her arm down, waving out, waving in. */
        val PRINCESS_DOWN =
            listOf(
                ".y.y.y....",
                ".yyyyy....",
                "hhhhhhh...",
                "hfefefh...",
                "hfffffh...",
                "hhfmfhh...",
                "hhdddhh...",
                "hdddddh...",
            )
        val PRINCESS_OUT =
            listOf(
                ".y.y.y....",
                ".yyyyy....",
                "hhhhhhh..a",
                "hfefefh..a",
                "hfffffh.d.",
                "hhfmfhhd..",
                "hhdddhd...",
                "hdddddh...",
            )
        val PRINCESS_IN =
            listOf(
                ".y.y.y....",
                ".yyyyy..a.",
                "hhhhhhh.a.",
                "hfefefh.d.",
                "hfffffhd..",
                "hhfmfhhd..",
                "hhdddhd...",
                "hdddddh...",
            )

        /** The heart she blows. */
        val HEART = listOf(".r.r.", "rrrrr", ".rrr.", "..r..")

        /** The layers the moving pictures lie over: the far peaks, the near peaks and the crag. */
        const val FAR_LAYER = 0
        const val NEAR_LAYER = 1
        const val CRAG_LAYER = 2
    }
}

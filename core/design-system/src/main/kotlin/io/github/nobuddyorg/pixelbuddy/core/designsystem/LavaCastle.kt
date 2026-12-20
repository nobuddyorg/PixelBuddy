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
 *   near peaks and the castle. The peaks stand still. Rarely, on a big screen, a surprise (#332): a dragon flies in
 *   from the right, lands on the tower, breathes a short burst of fire and flies off; or the castle's tiny princess
 *   comes up onto the tower and waves; or a blob of lava leaps out of the lake in an arc and splashes back.
 *
 * Every picture is drawn once at construction; a frame only places them. Our own drawing: no game's castle, dragon,
 * characters or art.
 */
internal class LavaCastle(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the castle ruin on its crag over the lava. */
    override val focus: BackdropFocus = BackdropFocus(0.35f, 0.63f, 0.9f, 0.89f)

    private val width = area.width
    private val height = area.height

    // ---- Rows ----

    /** The first row of the quiet bottom, kept plain for the app list. */
    private val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The first row the world may use: just below the middle of the screen. */
    private val top: Int = height / 2 + 1 + lowered(QUIET_SHARE, MIN_QUIET)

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
            val playing = surpriseAt(step, surprise, lively, SURPRISE_PERIOD, SURPRISE_SEED)
            landing(playing.age(LANDING, step))
            princess(playing.age(PRINCESS, step))
            leaping(playing.age(LEAP, step))
        }

    // ---- The surprises (#332) ----

    /**
     * Its surprises, only where the castle is big enough for its tower: a dragon landing on the tower, the princess
     * waving from it, and a blob of lava leaping out of the lake, where there is lava in sight right of the names.
     */
    override val surprises: Int get() =
        if (!big) {
            0
        } else if (leap == null) {
            LEAP
        } else {
            LEAP + 1
        }

    override fun surpriseSteps(index: Int): Int =
        when (index) {
            LANDING -> landingSteps
            PRINCESS -> PRINCESS_STEPS.toInt()
            else -> LEAP_STEPS
        }

    /** How a figure is lit: by day as the world's light makes it, at dusk and at night by the lava's glow. */
    private fun glowLit(argb: Long): Int = if (tones.night) glowing(argb) else scenery(argb)

    /** The dark edge round the dragon and the princess, so they read against any sky. */
    private val figureEdge = scenery(FIGURE_EDGE)

    /**
     * The dragon that lands on the tower, our own: a dark beast with a horned head, a long tail, leathery wings lit
     * red underneath by the lava, a pale belly and a glowing eye, all of it edged dark. Flying to the right, its wings
     * up, level and down; perched with its wings folded; then all of it the same facing left.
     */
    val landingLooks: List<Picture> =
        run {
            val colors =
                mapOf(
                    'D' to scenery(LANDING_BODY),
                    'w' to glowLit(LANDING_WING),
                    'b' to glowLit(LANDING_BELLY),
                    'h' to scenery(LANDING_HORN),
                    'e' to glowing(LANDING_EYE),
                )
            val flying = LANDING_FLYING.map { picture(colors, *it.toTypedArray()).outlined(figureEdge) }
            // Perched, its feet on the stone: no edge under them.
            val perched =
                picture(colors, *LANDING_PERCHED.toTypedArray()).outlined(figureEdge).let { it.rows(0, it.height - 1) }
            val right = flying + perched
            right + right.map { it.mirrored() }
        }

    /** The fire it breathes, to the right: a puff, a tongue, a long blast, and its last flickers. */
    val fireLooks: List<Picture> =
        run {
            val colors = mapOf('y' to molten[3], 'o' to molten[2], 'r' to molten[1])
            FIRE.map { picture(colors, *it.toTypedArray()) }
        }

    /** Where the dragon perches, feet on the tower's battlements: its left column facing right and left; its top. */
    private val perchedRight = landingLooks[LANDING_FLYING.size]
    private val perchRightX = castleX + TOWER_MIDDLE - PERCH_FEET
    private val perchLeftX = castleX + TOWER_MIDDLE - (perchedRight.width - 1 - PERCH_FEET)
    private val perchY = castleY + TOWER_TOP - perchedRight.height + 1

    /** Where it flies in from: off the right edge, a little over the tower; how long the way in and out takes. */
    private val flyFrom = width
    private val flyHigh = max(top, perchY - LANDING_DIVE)
    private val flyInSteps = max(1, (flyFrom - perchLeftX) * LANDING_SLOW)
    private val flyOutSteps = max(1, (width - perchRightX) * LANDING_SLOW)
    private val perchSteps = LANDING_REST + LANDING_TURN + FIRE_ORDER.size * FIRE_STEPS + LANDING_REST
    private val landingSteps = flyInSteps + perchSteps + flyOutSteps

    /**
     * The dragon's moment [t] steps in, if it is on: it flies in from the right, flapping, and glides down onto the
     * tower; perched, it looks over the castle, turns round, breathes a short burst of fire out to the right, and
     * flies off up to the right, flapping. Never up into the upper half.
     */
    private fun MutableList<PlacedPicture>.landing(t: Long) {
        if (!big || t !in 0 until landingSteps) return
        val flap = LANDING_BEATS[((t / LANDING_FLAP) % LANDING_BEATS.size).toInt()]
        val left = LANDING_FLYING.size + 1
        val at = t.toInt()
        when {
            at < flyInSteps -> {
                // Gliding in: level at first, dropping onto the tower at the end.
                val u = at.toFloat() / flyInSteps
                val look = landingLooks[left + flap]
                val x = flyFrom + ((perchLeftX - flyFrom) * u).roundToInt()
                val y = flyHigh + ((perchY - flyHigh) * u * u).roundToInt() - (look.height - perchedRight.height)
                add(PlacedPicture(look, x, max(top, y), CRAG_LAYER))
            }

            at < flyInSteps + perchSteps -> {
                val sat = at - flyInSteps
                val turned = sat >= LANDING_REST
                if (turned) {
                    add(PlacedPicture(perchedRight, perchRightX, perchY, CRAG_LAYER))
                } else {
                    add(PlacedPicture(landingLooks[left + LANDING_FLYING.size], perchLeftX, perchY, CRAG_LAYER))
                }
                val fire = (sat - LANDING_REST - LANDING_TURN) / FIRE_STEPS
                if (fire in FIRE_ORDER.indices) {
                    val look = fireLooks[FIRE_ORDER[fire]]
                    val y = perchY + SNOUT_ROW - look.height / 2
                    add(PlacedPicture(look, perchRightX + perchedRight.width - 1, y, CRAG_LAYER))
                }
            }

            else -> {
                // Off up to the right, flapping.
                val out = (at - flyInSteps - perchSteps) / LANDING_SLOW
                val look = landingLooks[flap]
                val y = perchY - (look.height - perchedRight.height) - out / LANDING_CLIMB
                add(PlacedPicture(look, perchRightX + out, max(top, y), CRAG_LAYER))
            }
        }
    }

    /**
     * The princess of the castle, our own and as small as its tower makes her: a gold crown, a face, a pink dress,
     * edged dark so she reads against any sky; her arm down, waving it up and out; then her top rows only.
     */
    val princessLooks: List<Picture> =
        run {
            val colors =
                mapOf(
                    'y' to glowLit(0xFFFFC830),
                    'f' to glowLit(0xFFF4C8A4),
                    'a' to glowLit(0xFFF4C8A4),
                    'd' to glowLit(0xFFF070B0),
                )
            // On the battlements: no edge under her. Then her top rows, as she comes up.
            val figures =
                listOf(PRINCESS_DOWN, PRINCESS_UP, PRINCESS_OUT).map { rows ->
                    picture(colors, *rows.toTypedArray()).outlined(figureEdge).let { it.rows(0, it.height - 1) }
                }
            figures + (1 until figures[0].height).map { figures[0].rows(0, it) }
        }

    /** Where the princess stands: on the tower's battlements, over its middle. */
    private val princessX = castleX + TOWER_MIDDLE - PRINCESS_MIDDLE
    private val princessFeet = castleY + TOWER_TOP

    /**
     * The princess's moment [t] steps in, if it is on: she comes up onto the tower's battlements a row at a time,
     * waves for a while, and goes down again. Never up into the upper half.
     */
    private fun MutableList<PlacedPicture>.princess(t: Long) {
        if (!big || t !in 0 until PRINCESS_STEPS) return
        val from = min(t, PRINCESS_STEPS - 1 - t)
        val down = princessLooks[0]
        val shown = min(down.height.toLong(), 1 + from / PRINCESS_RISE).toInt()
        val look =
            when {
                shown < down.height -> {
                    princessLooks[PRINCESS_FIGURES + shown - 1]
                }

                from >= down.height * PRINCESS_RISE + PRINCESS_PAUSE -> {
                    princessLooks[1 + ((t / WAVE_STEPS) % 2).toInt()]
                }

                else -> {
                    down
                }
            }
        val y = princessFeet - look.height + 1
        if (y > height / 2) add(PlacedPicture(look, princessX, y, CRAG_LAYER))
    }

    /**
     * The leaping lava, a molten blob of it lit hottest on its upper left: the lake swelling, rising stretched, round
     * at the top of its arc, falling stretched, its splash, and the ring it leaves widening on the lake.
     */
    val leapLooks: List<Picture> =
        run {
            val colors = mapOf('a' to molten[3], 'b' to molten[2], 'c' to molten[1], 'd' to molten[0])
            LEAP_LOOKS.map { picture(colors, *it.toTypedArray()) }
        }

    /**
     * Where the blob leaps: from lava in sight in front of the crag, right of the names, to lava a few columns further
     * right on the same row; the row of the lake it leaps from. None where the lake shows no such stretch.
     */
    private val leap: Pair<Int, Int>? =
        run {
            val from = across(LEAP_FROM)
            // A stretch of lava a little wider than the splash at both ends.
            val wide = { lava: Set<Int>, x: Int -> (x - LEAP_EDGE..x + LEAP_EDGE).all { it in lava } }
            vents
                .groupBy({ it.second }, { it.first })
                .flatMap { (y, xs) ->
                    val lava = xs.toSet()
                    xs
                        .filter { it >= width * LEAP_RIGHT_OF && wide(lava, it) && wide(lava, it + LEAP_REACH) }
                        .map { it to y }
                }.minByOrNull { (x, y) -> abs(x - from) * height + y }
        }

    /** The blob's moment [t] steps in, if it is on: the lake swells, it leaps in an arc, splashes back and rings. */
    private fun MutableList<PlacedPicture>.leaping(t: Long) {
        val (x0, lakeRow) = leap ?: return
        if (!big || t !in 0 until LEAP_STEPS) return
        val at = t.toInt()
        val flying = at - LEAP_SWELL * 2
        val landed = flying - LEAP_FLIGHT
        val (look, x, foot) =
            when {
                flying < 0 -> {
                    Triple(leapLooks[at / LEAP_SWELL], x0, lakeRow)
                }

                landed < 0 -> {
                    val u = flying.toFloat() / (LEAP_FLIGHT - 1)
                    val look =
                        leapLooks[
                            if (u < LEAP_TURN) {
                                2
                            } else if (u > 1 - LEAP_TURN) {
                                4
                            } else {
                                3
                            },
                        ]
                    val y = lakeRow - (LEAP_HIGH * 4 * u * (1 - u)).roundToInt()
                    Triple(look, x0 + (LEAP_REACH * u).roundToInt(), y)
                }

                else -> {
                    val look = leapLooks[min(leapLooks.size - 1, LEAP_SPLASH + landed / LEAP_RING)]
                    Triple(look, x0 + LEAP_REACH, lakeRow)
                }
            }
        add(PlacedPicture(look, x - look.width / 2, foot - look.height + 1, CRAG_LAYER))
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
        const val QUIET_SHARE = 0.08f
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
         * The surprises (#332): their indices, how often one comes while lively (a few times an hour) and when in that
         * time.
         */
        const val LANDING = 0
        const val PRINCESS = 1
        const val LEAP = 2
        const val SURPRISE_PERIOD = 3_600L
        const val SURPRISE_SEED = 52L

        /** The tower in the big castle: the row of its battlements, its middle column. */
        const val TOWER_TOP = 4
        const val TOWER_MIDDLE = 24

        /** The dark edge round the dragon and the princess. */
        const val FIGURE_EDGE = 0xFF120A0EL

        /** The landing dragon: its body, its wings, its belly, its horns, its eye. */
        const val LANDING_BODY = 0xFF30242AL
        const val LANDING_WING = 0xFF7A2E26L
        const val LANDING_BELLY = 0xFF9A6A48L
        const val LANDING_HORN = 0xFFC8B898L
        const val LANDING_EYE = 0xFFFFD040L

        /**
         * The landing dragon: the steps a column of its flight takes; how far over the tower it flies in; how long it
         * sits before and after turning round; the steps a wing beat's look takes, its beat; how many columns it
         * flies off for a row it climbs; the column of its feet and the row of its snout, perched facing right.
         */
        const val LANDING_SLOW = 1
        const val LANDING_DIVE = 12
        const val LANDING_REST = 8
        const val LANDING_TURN = 4
        const val LANDING_FLAP = 2L
        val LANDING_BEATS = listOf(0, 1, 2, 1)
        const val LANDING_CLIMB = 2
        const val PERCH_FEET = 7
        const val SNOUT_ROW = 3

        /** The landing dragon facing right: flying with its wings up, level and down. */
        val LANDING_FLYING =
            listOf(
                listOf(
                    "....w..........",
                    "....ww.........",
                    ".....ww....h.h.",
                    ".....www...DDD.",
                    "......www.DDeDD",
                    "DD....DDDDDD...",
                    ".DDDDDDDDbb....",
                    "......D..D.....",
                    "...............",
                ),
                listOf(
                    "...............",
                    "...............",
                    "...........h.h.",
                    "...........DDD.",
                    "..wwwwwww.DDeDD",
                    "DD...wwwDDDD...",
                    ".DDDDDDDDbb....",
                    "......D..D.....",
                    "...............",
                ),
                listOf(
                    "...............",
                    "...............",
                    "...........h.h.",
                    "...........DDD.",
                    "..........DDeDD",
                    "DD....DDDDDD...",
                    ".DDDDwwDDbb....",
                    "....wwww.D.....",
                    "...www.........",
                ),
            )

        /** The landing dragon facing right, perched: its wing folded up, its tail hanging down behind it. */
        val LANDING_PERCHED =
            listOf(
                ".w.......h.h.",
                ".ww......DDD.",
                ".www....DDeDD",
                "..www..DDD...",
                "..wwwwDDD....",
                "...wDDDDbb...",
                "..DDDDDDbb...",
                ".DD.DDDDDb...",
                "DD..DD..DD...",
                "D...D...D....",
            )

        /** Its fire: a puff, a tongue, a blast, the last flickers; the order they come in and the steps each takes. */
        val FIRE =
            listOf(
                listOf("o.", "yo", "o."),
                listOf("..o..", "yyoor", "..o.."),
                listOf("....o.r..", "..ooyoor.", "yyyyyyoor", "..ooyoor.", "....o.r.."),
                listOf("......r..", "....r.o.r", "..r.oo.r.", "....r.o.r", "......r.."),
            )
        val FIRE_ORDER = listOf(0, 1, 2, 1, 2, 2, 3)
        const val FIRE_STEPS = 2

        /**
         * The princess: how long she is out, the steps a row of her takes to come up, how long she waits before
         * waving, a wave's steps; her looks standing (her arm down, up, out) before her rows; her middle column.
         */
        const val PRINCESS_STEPS = 72L
        const val PRINCESS_RISE = 3L
        const val PRINCESS_PAUSE = 6L
        const val WAVE_STEPS = 3L
        const val PRINCESS_FIGURES = 3
        const val PRINCESS_MIDDLE = 2

        /** The princess: her crown, her face, her dress; her arm down, waving up, waving out. */
        val PRINCESS_DOWN = listOf(".y..", ".f..", "ddd.", "ddd.")
        val PRINCESS_UP = listOf(".y.a", ".f.a", "ddd.", "ddd.")
        val PRINCESS_OUT = listOf(".y..", ".f..", "ddda", "ddd.")

        /**
         * The leaping lava: where across the scene it would rather leap, and right of which part of the width; how
         * many columns it leaps and how much lava it needs round where it leaves and lands; the steps each swell of
         * the lake takes, its flight's steps, the share of it rising and falling stretched, how high it leaps; its
         * splash's look, the steps each look of the splash and the ring takes; how long it all takes.
         */
        const val LEAP_FROM = 0.7f
        const val LEAP_RIGHT_OF = 0.45f
        const val LEAP_REACH = 10
        const val LEAP_EDGE = 4
        const val LEAP_SWELL = 4
        const val LEAP_FLIGHT = 22
        const val LEAP_TURN = 0.3f
        const val LEAP_HIGH = 14
        const val LEAP_SPLASH = 5
        const val LEAP_RING = 3
        const val LEAP_STEPS = LEAP_SWELL * 2 + LEAP_FLIGHT + LEAP_RING * 3

        /** The leaping lava: the lake swelling, the blob rising, round, falling, its splash, its ring widening. */
        val LEAP_LOOKS =
            listOf(
                listOf("cbabc"),
                listOf(".bab.", "cbaac"),
                listOf(".aa.", "aaab", "aabc", "abbc", ".bc."),
                listOf(".aab.", "aaabc", "aabbc", ".bcc."),
                listOf("..d.", ".bc.", "aabc", "abbc", ".bc."),
                listOf("b.....b", ".c.a.c.", "..bab.."),
                listOf("c.ddd.c"),
                listOf("d.......d"),
            )

        /** The layers the moving pictures lie over: the far peaks, the near peaks and the crag. */
        const val FAR_LAYER = 0
        const val NEAR_LAYER = 1
        const val CRAG_LAYER = 2
    }
}

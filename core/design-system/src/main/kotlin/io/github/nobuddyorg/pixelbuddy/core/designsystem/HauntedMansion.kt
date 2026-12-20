package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.NEAR
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The haunted mansion (#307), as the hills of classic horror adventures have them: far off, hazy hills with a dead
 * forest on them; on a round hill in the middle a crooked mansion of many gables with a tower, a hanging shutter and a
 * candle in one window; a bare, twisted tree beside it and a big one in front, a little graveyard of upright stones
 * behind a crooked iron fence with an open gate where the path comes down. On a dark night an unseen moon catches the
 * roofs' edges, the hill's rim, the stones and the fence. Calm, thin wisps of mist drift over the slope and the candle
 * flickers, and at dusk and at night now and then another window lights up, its candle flickering, stays lit a while
 * and goes dark, two at most at a time; still, only the candle's window is lit. Lively, the windows light up and go
 * dark more often and now and then a dark figure passes across a lit one; bats flit over the roofs at dusk and at
 * night, now and then lightning lights up the mansion and the hill and a little ghost drifts by trailing its wispy
 * tail; by day now and then a few crows fly across far off, behind the hill. The hills stand still. Rarely, not on
 * small screens, a surprise (#332): a glowing green meteor streaks down behind the hill and flashes. Our own drawing:
 * the mansion, the ghost and all the rest are no game's or film's.
 */
internal class HauntedMansion(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the mansion on its hill. */
    override val focus: BackdropFocus = BackdropFocus(0.4f, 0.6f, 0.92f, 0.84f)

    private val width = area.width
    private val height = area.height

    /** The first row of the quiet bottom, kept plain for the app list. */
    private val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The rows the world has: below the middle of the screen, above the quiet bottom. */
    private val room = quiet - 1 - height / 2 - lowered(QUIET_SHARE, MIN_QUIET)

    /** Where there is little room the mansion is a little house on a knoll, or a simpler mansion. */
    private val tiny = width < TINY_WIDTH || room < SMALL_HOUSE.size + SMALL_MIN_RISE + 1
    private val small = !tiny && (width < SMALL_WIDTH || room < BIG_HOUSE.size + MIN_RISE + 2)

    // ---- Colours ----

    /**
     * [argb] as the world's light makes it, [haze] far off; on a dark night [moon] instead, as an unseen moon lights
     * the edges that face it, the stones and the mist.
     */
    private fun moonlit(
        argb: Long,
        moon: Long,
        haze: Float = NEAR,
    ): Int = if (tones.dark) tones.lamp(moon, argb) else tones.scenery(argb, haze)

    private val outline = tones.scenery(0xFF16121C)
    private val wall = tones.scenery(0xFF3E3650)
    private val wallShade = tones.scenery(0xFF302A40)
    private val wallLit = moonlit(0xFF554A66, 0xFF424860)
    private val roof = tones.scenery(0xFF2A2436)
    private val roofLit = moonlit(0xFF40384E, 0xFF4A5070)
    private val shingles = tones.scenery(0xFF40384E)
    private val pane = tones.scenery(0xFF1C1826)
    private val glint = moonlit(0xFF4C4C68, 0xFF4E5678)
    private val boards = tones.scenery(0xFF4C3C34)
    private val trim = moonlit(0xFF6A6078, 0xFF424860)
    private val door = tones.scenery(0xFF241A22)
    private val stone = tones.scenery(0xFF56525E)
    private val stoneLit = moonlit(0xFF76727E, 0xFF6A7290)
    private val stoneShade = tones.scenery(0xFF3A3640)
    private val candle = tones.lamp(0xFFFFD27A, 0xFF1C1826)
    private val candleGlow = tones.lamp(0xFFE08A3A, 0xFF1C1826)
    private val candleLow = tones.lamp(0xFF9A4A24, 0xFF1C1826)
    private val farHill = tones.scenery(0xFF44385A, FAR)
    private val farHillLit = moonlit(0xFF56486C, 0xFF343A58, FAR)
    private val rim = moonlit(0xFF6E6A50, 0xFF4A5268)
    private val grassBands =
        listOf(
            tones.scenery(0xFF434634),
            tones.scenery(0xFF35392C),
            tones.scenery(0xFF2A2E25),
            tones.scenery(0xFF20231E),
        )
    private val path = moonlit(0xFF6C6256, 0xFF3C4052)
    private val pathShade = moonlit(0xFF524A44, 0xFF2C3040)
    private val bark = tones.scenery(0xFF1E1A1E)
    private val barkLit = moonlit(0xFF3C3438, 0xFF383C52)
    private val iron = tones.scenery(0xFF141218)
    private val ironLit = moonlit(0xFF4A4658, 0xFF56607E)
    private val fog = moonlit(0xFF8C8A9C, 0xFF5A6078, MISTY)
    private val fogThin = moonlit(0xFF6A6876, 0xFF3E4460, MISTY)
    private val ghost = tones.lamp(0xFFE8ECFF, 0xFFC4C8DC)
    private val ghostShade = tones.lamp(0xFF9CA4D0, 0xFF9498B0)
    private val bat = tones.scenery(0xFF121016)
    private val batEdge = moonlit(0xFF2A2630, 0xFF4C5272)
    private val crow = tones.scenery(0xFF141218, MIDDLE)
    private val figure = tones.scenery(0xFF0C0A10)

    /** A lightning bolt: pale, cold and no brighter than text allows. */
    private val boltLight = tones.lamp(0xFFD8E0FF, 0xFFC8CCE4)

    // ---- The mansion ----

    /** A mansion drawn from [rows]: its picture, its candle window's box and the column of its door. */
    private class House(
        val picture: Picture,
        val rows: List<String>,
    ) {
        private fun lit(c: Char) = c == 'y' || c == 'Y'

        val windowY: Int = rows.indexOfFirst { row -> row.any(::lit) }
        val windowX: Int = rows[windowY].indexOfFirst(::lit)
        val windowWidth: Int = rows[windowY].indexOfLast(::lit) + 1 - windowX
        val windowHeight: Int = rows.indexOfLast { row -> row.any(::lit) } + 1 - windowY

        /** The middle of the door, or of the house if it has none. */
        val door: Int =
            rows.flatMap { row -> row.indices.filter { row[it] == 'd' } }.let { columns ->
                if (columns.isEmpty()) rows[0].length / 2 else (columns.min() + columns.max()) / 2
            }
    }

    private val houseRows =
        edges(
            if (tiny) {
                TINY_HOUSE
            } else if (small) {
                SMALL_HOUSE
            } else {
                BIG_HOUSE
            },
        )

    /**
     * [rows] with the roofs' lit pixels ('r') that lie inside a roof, its courses of shingles, as 'q': only those at
     * its edges, by the sky, catch the moon.
     */
    private fun edges(rows: List<String>): List<String> =
        rows.mapIndexed { y, row ->
            String(
                CharArray(row.length) { x ->
                    val clear = { dx: Int, dy: Int ->
                        rows.getOrNull(y - dy)?.getOrNull(x - dx)?.let { it == '.' }
                            ?: true
                    }
                    val edge = clear(1, 0) || clear(2, 0) || clear(0, 1) || clear(0, 2) || clear(1, 1)
                    if (row[x] == 'r' && !edge) 'q' else row[x]
                },
            )
        }

    private val house: House =
        House(
            picture(
                mapOf(
                    'o' to outline,
                    'W' to wall,
                    'w' to wallShade,
                    'L' to wallLit,
                    'R' to roof,
                    'r' to roofLit,
                    'q' to shingles,
                    'p' to pane,
                    'g' to glint,
                    'b' to boards,
                    't' to trim,
                    'd' to door,
                    's' to stone,
                    'S' to stoneShade,
                    'y' to candle,
                    'Y' to candleGlow,
                ),
                *houseRows.toTypedArray(),
            ),
            houseRows,
        )

    // ---- Where things are ----

    /** The column [at] (0 to 1) across the scene: the width, but on a wide screen it keeps together in the middle. */
    private fun across(at: Float): Int = (width / 2f + (at - 0.5f) * min(width, MAX_SCENE)).roundToInt()

    /** How high the hill rises over the quiet bottom: as high as the room above the mansion allows. */
    private val rise: Int =
        when {
            tiny -> (room - house.picture.height).coerceIn(1, TINY_RISE)
            small -> (room - house.picture.height - SMALL_SKY_ROOM).coerceIn(SMALL_MIN_RISE, SMALL_RISE)
            else -> (room - house.picture.height - SKY_ROOM).coerceIn(MIN_RISE, MAX_RISE)
        }

    /** The hill's crest, where the mansion stands. */
    private val crest = quiet - rise
    private val houseX = across(if (tiny) TINY_HOUSE_AT else HOUSE_AT) - house.picture.width / 2
    private val houseY = crest - house.picture.height + FOUNDATION
    private val middle = houseX + house.picture.width / 2

    /** The hill's top rounds off this many columns either side of its middle, under the mansion; then its slopes. */
    private val crown = max(1, house.picture.width / 2 - CROWN_IN)
    private val crownDrop =
        if (tiny) {
            0
        } else if (small) {
            1
        } else {
            CROWN_DROP
        }

    /**
     * How far the hill's slopes reach out from its crown, left and right: as far as it is high allows for a round hill,
     * farther on the left; where the screen is narrow they go on past its edges.
     */
    private val leftSlope = max(MIN_SLOPE, (rise * LEFT_SLOPE).roundToInt())
    private val rightSlope = max(MIN_SLOPE, (rise * RIGHT_SLOPE).roundToInt())

    /** The hill's foot is a little over the quiet bottom. */
    private val foot = min(FOOT, rise / 3)

    /**
     * The hill's first row at column [x]: a gentle crown under the mansion, round shoulders, long slopes that ease out
     * at its foot; beyond it, on a wide screen, the ground swells a little.
     */
    private fun surface(x: Int): Int {
        val d = abs(x - middle)
        val round = min(1f, d.toFloat() / crown).let { it * it } * crownDrop
        val off = d - crown
        if (off <= 0) return crest + round.roundToInt()
        val t = (off.toFloat() / if (x < middle) leftSlope else rightSlope).coerceAtMost(1f)
        val fall = t * t * (3 - 2 * t)
        val bumps = if (tiny) 0f else BUMPS * sin(x * BUMP_WAVE) * t * (1 - t) * 4
        val swell = if (tiny || small) 0f else SWELL * (1 - cos(x * SWELL_WAVE)) / 2 * t * t * t * t
        return crest + (round + (rise - foot - round) * fall + bumps - swell).roundToInt()
    }

    /** The fence's foot at column [x]: partway from the hill's rim down to the quiet bottom, so it curves round it. */
    private fun fenceBase(x: Int): Int = surface(x) + ((quiet - 1 - surface(x)) * FENCE_DEPTH).roundToInt()

    /** The fence's top at column [x], its posts' round tops left out. */
    private fun fenceTop(x: Int): Int = fenceBase(x) - if (small) SMALL_FENCE else FENCE

    /** The door's column, and the gate's below it: the path winds down from one to the other. */
    private val doorX = houseX + house.door
    private val gateX = doorX - if (small) SMALL_GATE_SHIFT else GATE_SHIFT

    /** The big tree in front, and the one beside the mansion. */
    private val treeX = across(TREE_AT)
    private val sideTreeX = min(width - 2, houseX + house.picture.width + SIDE_TREE_GAP)

    /** On a wide screen, beyond the scene in the middle: more dead trees out on the swells. */
    private val outerTrees: List<Int> =
        if (tiny || small) {
            emptyList()
        } else {
            val left = across(0f)
            val right = across(1f)
            (left - OUTER_FIRST downTo OUTER_EDGE step OUTER_GAP).toList() +
                (right + OUTER_FIRST until width - OUTER_EDGE step OUTER_GAP).toList()
        }

    // ---- Pictures, made once ----

    /**
     * A bare, twisted tree [size] rows tall, with its foot in the middle of the picture's bottom row: a thick trunk
     * with a flared root that leans by [lean] (radians, right is positive) and twists as it rises, then forks again
     * and again, each bough going on and a thinner one curling off to the side, lit along its left.
     */
    private fun deadTree(
        size: Int,
        lean: Float,
        seed: Long,
    ): Picture {
        val out = Picture(size * 2 + 1, size + 1)
        val thick = max(1f, size / TRUNK_SHARE)
        val depth = if (size < SMALL_TREE_SIZE) BOUGH_DEPTH - 1 else BOUGH_DEPTH
        bough(out, size.toFloat(), size + 1f, lean, size * TRUNK_LENGTH, thick, depth, seed, 0f)
        // The root flares out over the ground.
        val roots = (thick / 2).roundToInt() + 1
        for (k in 1..roots) {
            out[size - k - thick.toInt() / 2, size] = if (k == roots) bark else barkLit
            out[size + k + (thick.toInt() - 1) / 2, size] = bark
        }
        return out
    }

    /**
     * One bough of a dead tree from [x], [y] at [angle] (0 is up), [length] long and [thick] at its start, tapering;
     * it twists a little every few pixels, curls by [curl] each, and [depth] times over forks at its end.
     */
    private fun bough(
        out: Picture,
        x: Float,
        y: Float,
        angle: Float,
        length: Float,
        thick: Float,
        depth: Int,
        seed: Long,
        curl: Float,
    ) {
        var px = x
        var py = y
        var a = angle
        val steps = max(1, length.roundToInt())
        for (i in 0 until steps) {
            if (i % KINK == 0) a += (hash(TWISTS, seed, i.toLong()) - TWISTS / 2) * TWIST
            a = (a + curl).coerceIn(-MAX_ANGLE, MAX_ANGLE)
            px += sin(a)
            py -= cos(a)
            stroke(out, px, py, thick * (1 - TAPER * i / steps), a)
        }
        if (depth <= 0) return
        val side = if (hash(2, seed, 1) == 0) -1 else 1
        val fork = FORK + hash(FORKS, seed, 2) * FORK_STEP
        val on = thick * THINNER
        bough(out, px, py, a - side * BEND, length * GOES_ON, on, depth - 1, seed * PRIME + 1, -side * CURL)
        bough(out, px, py, a + side * fork, length * FORKS_OFF, on * THINNER, depth - 1, seed * PRIME + 2, side * CURL)
    }

    /** A dab of bark [thick] pixels across the bough's way at [angle], lit on its left. */
    private fun stroke(
        out: Picture,
        x: Float,
        y: Float,
        thick: Float,
        angle: Float,
    ) {
        val n = max(1, thick.roundToInt())
        val across = abs(sin(angle)) < STEEP
        val cx = x.roundToInt()
        val cy = y.roundToInt()
        for (k in 0 until n) {
            val d = k - (n - 1) / 2
            val color = if (k == 0 && n > 2) barkLit else bark
            if (across) out[cx + d, cy] = color else out[cx, cy + d] = color
        }
    }

    private val graveColors: Map<Char, Int> = mapOf('o' to outline, 'L' to stoneLit, 's' to stone, 'S' to stoneShade)

    /** The gravestones: round-topped headstones, a cross, a slim obelisk and one that leans a little. */
    private val graves: List<Picture> = GRAVES.map { picture(graveColors, *it.toTypedArray()) }
    private val smallGraves: List<Picture> = SMALL_GRAVES.map { picture(graveColors, *it.toTypedArray()) }

    /** The dead trees on the far hills: three little ones. */
    private val farTrees: List<Picture> = FAR_TREES.map { picture(mapOf('t' to farHill), *it.toTypedArray()) }

    // ---- The layers ----

    /** The far hills' first row. */
    private val farY: Int
    override val layers: List<BackdropLayer>

    init {
        val (farTop, far) = farHills().cropped()
        val (hillTop, hill) = hill().cropped()
        val (frontTop, front) = front().cropped()
        farY = farTop
        layers =
            listOf(
                BackdropLayer(farTop, far),
                BackdropLayer(hillTop, hill),
                BackdropLayer(frontTop, front),
            )
    }

    /**
     * Hazy hills far off, lit along their tops, with a dead forest on them: little bare trees here and there. No
     * dithering, and every shape comes round the width without a seam.
     */
    private fun farHills(): Picture {
        val out = Picture(width, height)
        val base = crest + if (tiny) 1 else FAR_BELOW
        val farRise =
            if (tiny) {
                2
            } else if (small) {
                SMALL_FAR_RISE
            } else {
                FAR_RISE
            }
        val tops =
            IntArray(width) { x ->
                val t = 2 * PI * x / width
                val wave = FAR_SHAPE[0] * sin(t * FAR_WAVES[0] + 1) + FAR_SHAPE[1] * sin(t * FAR_WAVES[1] + 2)
                base - (farRise * (FAR_LOW + wave)).roundToInt()
            }
        for (x in 0 until width) {
            for (y in tops[x] until quiet) out[x, y] = farHill
            val rising = tops[(x + 1) % width] <= tops[x]
            if (rising) out[x, tops[x]] = farHillLit
        }
        if (!tiny) {
            val count = max(1, width / if (small) SMALL_FAR_TREE_GAP else FAR_TREE_GAP)
            repeat(count) { i ->
                val tree = farTrees[hash(farTrees.size, i.toLong(), 1)]
                val x = (i * width / count + hash(FAR_TREE_JITTER, i.toLong(), 2)) % width
                val y = tops[(x + tree.width / 2) % width] - tree.height + 1
                out.draw(tree, x, y)
                out.draw(tree, x - width, y)
            }
        }
        return out
    }

    /**
     * The hill: a rim of dead grass, then bands down to the dark foot, the path, the mansion on its stone footing, a
     * tree beside it and, on a wide screen, more out on the swells.
     */
    private fun hill(): Picture {
        val out = Picture(width, height)
        val seams =
            if (tiny) {
                TINY_BANDS
            } else if (small) {
                SMALL_BANDS
            } else {
                BANDS
            }
        for (x in 0 until width) {
            val top = surface(x)
            out[x, top] = rim
            var from = top + 1
            seams.forEachIndexed { i, depth ->
                val to = top + depth
                for (y in from until to) out[x, y] = grassBands[i]
                if (tones.dithering) {
                    out.gradient(x, to - 1, to + 2, grassBands[i], grassBands[i + 1], dithering = true)
                    from = to + 2
                } else {
                    from = to
                }
            }
            for (y in from until height) out[x, y] = grassBands.last()
            if (!tiny && hash(TUFTS, x.toLong()) == 0) out[x, top - 1] = rim
        }
        if (!tiny) path(out)
        if (!tiny) {
            val size = if (small) SMALL_SIDE_TREE else SIDE_TREE
            val tree = deadTree(size, SIDE_LEAN, SIDE_SEED)
            out.draw(tree, sideTreeX - tree.width / 2, surface(sideTreeX) + 1 - tree.height)
        }
        outerTrees.forEachIndexed { i, x ->
            val size = OUTER_TREE + hash(OUTER_TREE_SPREAD, i.toLong(), 1)
            val seed = OUTER_SEEDS[i % OUTER_SEEDS.size]
            val lean = (hash(LEANS, i.toLong(), 2) - 1) * OUTER_LEAN
            val tree = deadTree(size, lean, seed)
            out.draw(tree, x - tree.width / 2, surface(x) + 1 - tree.height)
        }
        footing(out)
        out.draw(house.picture, houseX, houseY)
        return out
    }

    /** Under the mansion the crown rounds off: its stone footing shows down to the grass, deeper at its ends. */
    private fun footing(out: Picture) {
        val bottom = houseY + house.picture.height
        for (column in 0 until house.picture.width) {
            if (house.picture[column, house.picture.height - 1] == 0) continue
            val x = houseX + column
            for (y in bottom..surface(x)) out[x, y] = if (y == bottom) stoneShade else stone
        }
    }

    /** The path from the door down to the gate: narrow up at the house, wider near us, winding a little. */
    private fun path(out: Picture) {
        val top = surface(doorX) + 1
        val bottom = fenceBase(gateX) + PATH_PAST
        for (y in top until bottom) {
            val t = (y - top).toFloat() / max(1, bottom - 1 - top)
            val bend = sin(t * PI).toFloat() * if (small) SMALL_PATH_BEND else PATH_BEND
            val center = doorX + (gateX - doorX) * (t * t * (3 - 2 * t)) - bend
            val wide = if (small) SMALL_PATH_WIDE else PATH_WIDE
            val half = (PATH_NARROW + (wide - PATH_NARROW) * t) / 2
            val left = (center - half).roundToInt()
            val right = (center + half).roundToInt()
            for (x in left..right) {
                if (y > surface(x)) out[x, y] = if (x == right || x == left) pathShade else path
            }
        }
    }

    /** The front: the graveyard's stones, the crooked fence with its gate, and a big dead tree on the left. */
    private fun front(): Picture {
        val out = Picture(width, height)
        if (!tiny) gravestones(out)
        if (!tiny) fence(out)
        if (tiny) return out
        val size =
            if (small) {
                min(SMALL_TREE, room - TREE_UP - 1)
            } else {
                (room * TREE_SHARE).roundToInt().coerceIn(MIN_TREE, MAX_TREE)
            }
        val tree = deadTree(size, TREE_LEAN, TREE_SEED)
        out.draw(tree, treeX - tree.width / 2, quiet - TREE_UP - tree.height + 1)
        return out
    }

    /**
     * The graveyard: upright stones in a row just behind the fence and a few more in a row behind them, left of the
     * path and right of it under the tower. The back row first, so the front one stands before it.
     */
    private fun gravestones(out: Picture) {
        val stones = if (small) smallGraves else graves
        val gap = if (small) SMALL_GRAVE_GAP else GRAVE_GAP
        val back = if (small) SMALL_BACK_ROW else BACK_ROW
        val plots =
            listOf(
                treeX + GRAVES_AFTER_TREE until gateX - GRAVES_BEFORE_GATE,
                gateX + GRAVES_AFTER_GATE until min(width - 1, middle + crown),
            )
        val rows = mutableListOf<Triple<Picture, Int, Int>>()
        plots.forEachIndexed { p, plot ->
            val count = (plot.last + 1 - plot.first) / gap
            repeat(max(0, count)) { k ->
                val seed = p * PLOT_SEED + k.toLong()
                val at = plot.first + k * gap
                val stone = stones[hash(stones.size, seed, 3)]
                val x = at + hash(2, seed, 4)
                val foot = fenceTop(x + stone.width / 2) - GRAVE_ABOVE_FENCE
                rows += Triple(stone, x, foot)
                // Behind every other one, another a row further back, half a stone along.
                if (hash(BACK_CHANCE, seed, 5) == 0) {
                    val other = stones[hash(stones.size, seed, 6)]
                    val bx = at + gap / 2 + 1
                    if (bx + other.width <
                        plot.last + 1
                    ) {
                        rows += Triple(other, bx, fenceTop(bx) - GRAVE_ABOVE_FENCE - back)
                    }
                }
            }
        }
        rows.sortedBy { it.third }.forEach { (stone, x, foot) ->
            val ground = (x until x + stone.width).maxOf { surface(it) }
            if (foot >= ground + GRAVE_ON_GROUND) out.draw(stone, x, foot - stone.height + 1)
        }
    }

    /**
     * The iron fence along the slope, curving round the hill and on across the ground: pickets with spear tips, some
     * leaning, a few gone, on two rails that sag, posts with round tops now and then, and an open gate where the path
     * comes through.
     */
    private fun fence(out: Picture) {
        val tall = if (small) SMALL_FENCE else FENCE
        val gate = (gateX - GATE_HALF)..(gateX + GATE_HALF)
        for (x in 0 until width) {
            if (x in gate) continue
            val base = fenceBase(x)
            out[x, base - 1] = iron
            if (small) {
                if (x % 2 == 0) out[x, base - 2] = iron
                if (x % 2 == 0) out[x, base - SMALL_FENCE] = ironLit
                continue
            }
            val sag = (sin(x * SAG_WAVE) * SAG).roundToInt().coerceAtLeast(0)
            out[x, base - tall + 2 + sag] = iron
            val ends = x == gate.first - 1 || x == gate.last + 1
            val post = ends || (x - gateX).mod(POST_GAP) == 0
            when {
                post -> {
                    for (y in base - tall - 1..base) out[x, y] = iron
                    out[x, base - tall - 2] = ironLit
                    out[x - 1, base - tall - 1] = iron
                    out[x + 1, base - tall - 1] = iron
                }

                x % 2 == 0 && hash(MISSING, x.toLong()) != 0 -> {
                    val lean = hash(LEANS, x.toLong(), 1) - 1
                    for (y in base - tall + 2..base) out[x, y] = iron
                    out[x + lean, base - tall + 1] = iron
                    out[x + lean, base - tall] = ironLit
                }

                else -> {}
            }
        }
    }

    // ---- Lightning ----

    /**
     * The far hills, the hill with the mansion and the front, as lightning lights them, weaker and stronger: only the
     * pixels it changes, each picture with the row it starts on. Made ahead for a lively night, else the first time
     * lightning strikes.
     */
    private val flashes: List<List<Pair<Int, Picture>>> by lazy {
        FLASH_GAINS.map { gain ->
            // As bright as daylight and then some, however dark the night.
            val boost = gain / tones.daylight
            layers.mapIndexed { i, layer ->
                if (i ==
                    FAR_LAYER
                ) {
                    lit(layer, 1 + (boost - 1) * FAR_FLASH, far = true)
                } else {
                    lit(layer, boost, far = false)
                }
            }
        }
    }

    /**
     * [argb] as lightning lights it, [boost] times as bright and a little colder, never darker, at most as bright as
     * text allows.
     */
    private fun flashed(
        argb: Int,
        boost: Float,
    ): Int {
        val channels = listOf(RED, GREEN, 0)
        val raised = channels.associateWith { (argb shr it and MAX_CHANNEL) * boost * FLASH_TINT.getValue(it) }
        // Past full brightness all its channels are held back alike, so it keeps its hue.
        val hold = min(1f, MAX_CHANNEL / max(1f, raised.values.max()))

        fun channel(shift: Int): Int = max(argb shr shift and MAX_CHANNEL, (raised.getValue(shift) * hold).roundToInt())
        val cold =
            (MAX_CHANNEL.toLong() shl ALPHA) or
                (channel(RED).toLong() shl RED) or (channel(GREEN).toLong() shl GREEN) or channel(0).toLong()
        return tones.lamp(cold, cold)
    }

    /**
     * [layer] as lightning lights it, [boost] times as bright: the mansion and what stands on the hill fully, then
     * less in bands down its slope, so the dark foot and the quiet bottom stay as they are; the [far] hills along
     * their tops. The candle stays as it is. Only the rows the light reaches, only the pixels it changes.
     */
    private fun lit(
        layer: BackdropLayer,
        boost: Float,
        far: Boolean,
    ): Pair<Int, Picture> {
        val picture = layer.picture
        val reach = if (far) picture.height else (0 until width).maxOf { surface(it) } + FLASH_REACH - layer.y
        val rows = max(1, min(picture.height, min(reach, quiet - layer.y)))
        val keep = setOf(candle, candleGlow, candleLow)
        val tops =
            IntArray(if (far) width else 0) { x -> (0 until picture.height).firstOrNull { picture[x, it] != 0 } ?: 0 }
        val colors = HashMap<Long, Int>()
        val out = Picture(width, rows)
        for (row in 0 until rows) {
            val y = layer.y + row
            for (x in 0 until width) {
                val argb = picture.pixels[row * width + x]
                if (argb == 0 || argb in keep) continue
                val depth = if (far) row - tops[x] else max(0, y - surface(x) - FLASH_RIM)
                val fade = FLASH_FADES.getOrNull(depth / if (far) FAR_FLASH_BAND else FLASH_BAND) ?: continue
                val bright = 1 + (boost - 1) * fade
                out[x, row] =
                    colors.getOrPut((argb.toLong() shl BITS) or bright.toRawBits().toLong()) {
                        flashed(argb, bright)
                    }
            }
        }
        return layer.y to out
    }

    /** Where a bolt comes down from: as high as the lower half allows. */
    private val boltTop = height / 2 + 2

    /** A few lightning bolts, two pixels thick, zigzagging down behind the mansion and the hill. */
    private val bolts: List<Picture> by lazy {
        val rows = max(1, crest - boltTop)
        List(BOLTS) { n ->
            val out = Picture(BOLT_WIDTH, rows)
            var x = BOLT_WIDTH / 2 - 1
            var lean = if (hash(2, n.toLong()) == 0) -1 else 1
            var y = 0
            var kink = 0
            while (y < rows) {
                val run = BOLT_RUN + hash(BOLT_RUN, n.toLong(), kink.toLong())
                for (k in 0 until run) {
                    if (y >= rows) break
                    out[x, y] = boltLight
                    out[x + 1, y] = boltLight
                    if (k % 2 == 1) x = (x + lean).coerceIn(0, BOLT_WIDTH - 2)
                    y++
                }
                // A thin fork off its first kink.
                if (kink == 0) {
                    var fx = x
                    for (f in 0 until BOLT_FORK) {
                        fx = (fx - lean).coerceIn(0, BOLT_WIDTH - 1)
                        out[fx, y + f] = boltLight
                    }
                }
                lean = -lean
                kink++
            }
            out
        }
    }

    /** Where a bolt may come down: behind the mansion, so only its top shows over the roofs. */
    private val boltXs: List<Int> =
        BOLT_BEHIND
            .map { houseX + house.picture.width * it / SHARES - BOLT_WIDTH / 2 }
            .filter { it in 0..width - BOLT_WIDTH }

    // ---- What moves ----

    /** The candle's light, from its brightest down to its lowest. */
    private val flames = listOf(candle, candleGlow, candleLow)

    /** The candle's window in [LOOKS] looks: the light lower, in more of its pixels each time, as the flame gutters. */
    val windowLooks: List<Picture> =
        List(LOOKS) { look ->
            val out = Picture(house.windowWidth, house.windowHeight)
            for (y in 0 until house.windowHeight) {
                for (x in 0 until house.windowWidth) {
                    val c = house.rows[house.windowY + y][house.windowX + x]
                    val rank =
                        when (c) {
                            'y' -> 0
                            'Y' -> 1
                            else -> continue
                        }
                    val lower = if (hash(LOOKS, x.toLong(), y.toLong()) < look) 1 else 0
                    out[x, y] = flames[min(flames.size - 1, rank + lower + look / (LOOKS - 1))]
                }
            }
            out
        }

    /** One of the mansion's other windows, by the box of its panes: where it is in the house, and how it looks lit. */
    private class LitWindow(
        val x: Int,
        val y: Int,
        /** Lit bright, and lower as its candle gutters. */
        val looks: List<Picture>,
        /** Lit, with a dark figure in it at each column from just left of it to just right of it. */
        val passing: List<Picture>,
    )

    /**
     * The panes ('p', 'g') of the mansion's windows, each window a group of them side by side or one over another;
     * two such groups, one over the other with a bar between, are one window.
     */
    private fun windowBoxes(): List<List<Pair<Int, Int>>> {
        val pane = { x: Int, y: Int -> houseRows.getOrNull(y)?.getOrNull(x).let { it == 'p' || it == 'g' } }
        val seen = HashSet<Pair<Int, Int>>()
        val boxes = mutableListOf<List<Pair<Int, Int>>>()
        for (y in houseRows.indices) {
            for (x in houseRows[y].indices) {
                if (!pane(x, y) || (x to y) in seen) continue
                val group = mutableListOf<Pair<Int, Int>>()
                val open = ArrayDeque(listOf(x to y))
                seen += x to y
                while (open.isNotEmpty()) {
                    val (px, py) = open.removeFirst()
                    group += px to py
                    listOf(px + 1 to py, px - 1 to py, px to py + 1, px to py - 1).forEach { next ->
                        if (pane(next.first, next.second) && seen.add(next)) open += next
                    }
                }
                val over =
                    boxes.indexOfFirst { other ->
                        other.minOf { it.first } == group.minOf { it.first } &&
                            other.maxOf { it.first } == group.maxOf { it.first } &&
                            other.maxOf { it.second } + 2 == group.minOf { it.second }
                    }
                if (over >= 0) boxes[over] = boxes[over] + group else boxes += group
            }
        }
        return boxes
    }

    /**
     * The other windows as they look lit, made once: candlelight, brighter low down where the candle stands, darker
     * at the top; a lower look as it gutters; and a dark figure passing across. Not on a tiny mansion.
     */
    private val litWindows: List<LitWindow> =
        if (tiny) {
            emptyList()
        } else {
            windowBoxes().map { panes ->
                val left = panes.minOf { it.first }
                val top = panes.minOf { it.second }
                val wide = panes.maxOf { it.first } - left + 1
                val tall = panes.maxOf { it.second } - top + 1
                val lit = { low: Int, figureAt: Int? ->
                    Picture(wide, tall).also { out ->
                        panes.forEach { (px, py) ->
                            val x = px - left
                            val y = py - top
                            // A figure: its body the window's height, its head clear of the top row of a tall one.
                            val dark = x == figureAt && (tall < 3 || y > 0)
                            val rank = (if (y * 2 >= tall) 0 else 1) + low
                            out[x, y] = if (dark) figure else flames[min(flames.size - 1, rank)]
                        }
                    }
                }
                LitWindow(
                    houseX + left,
                    houseY + top,
                    listOf(lit(0, null), lit(1, null)),
                    (-1..wide).map { lit(0, it) },
                )
            }
        }

    /** Every look of the other windows lit, as the moving parts place them. */
    val windowLights: List<Picture> = litWindows.flatMap { it.looks }

    /** Every look of a figure passing across a lit window. */
    val figureLooks: List<Picture> = litWindows.flatMap { it.passing }

    /** Where each of the other windows is: its top left in the scene. */
    val otherWindows: List<Pair<Int, Int>> = litWindows.map { it.x to it.y }

    /**
     * At dusk and at night, while calm or lively, now and then one of the other windows lights up, its candle
     * flickering, stays lit for a while and goes dark again; [LIGHTS] at most at a time, each in a window of its own.
     * Lively they change more often, and now and then a dark figure passes across a lit window.
     */
    private fun MutableList<PlacedPicture>.windowLights(
        step: Long,
        lively: Boolean,
    ) {
        if (litWindows.isEmpty()) return
        val period = if (lively) LIVELY_LIGHT_PERIOD else CALM_LIGHT_PERIOD
        val taken = mutableListOf<Int>()
        repeat(LIGHTS) { slot ->
            val n = slot.toLong()
            val at = step + period * slot / LIGHTS
            val cycle = at / period
            val t = at % period
            val on = period * LIGHT_SHARE / PERCENT + hash((period / 4).toInt(), cycle, n, 1)
            if (t >= on) return@repeat
            val index = hash(litWindows.size, cycle, n, 2)
            if (index in taken) return@repeat
            taken += index
            val window = litWindows[index]
            val passing = lively && hash(PERCENT, cycle, n, 3) < FIGURE_SHARE
            val walked = ((t - on / 3) / FIGURE_STEPS).toInt()
            val look =
                if (passing && t >= on / 3 && walked in window.passing.indices) {
                    window.passing[walked]
                } else {
                    window.looks[if (flicker(step + slot * LIGHT_PHASE) >= 2) 1 else 0]
                }
            add(PlacedPicture(look, window.x, window.y, HILL))
        }
    }

    /** How low the candle burns at [step]: mostly bright, now and then guttering, never jumping more than a look. */
    private fun flicker(step: Long): Int {
        val t = step / FLICKER_SLOW
        val v = FLICKER_WAVES.sumOf { (speed, size) -> sin(t * speed) * size }
        return FLICKER_LEVELS.count { v > it }
    }

    /** A wisp of mist low over the slope, and how it drifts. */
    private class Wisp(
        val picture: Picture,
        val y: Int,
        val start: Int,
        val speed: Int,
    )

    /**
     * The wisps of mist: thin streaks broken by gaps, a few shorter ones over their middles, of all lengths and at
     * uneven heights between the mansion's foot and the quiet bottom.
     */
    private val wisps: List<Wisp> =
        run {
            val count =
                when {
                    tiny -> 1
                    small -> 2
                    else -> max(WISPS, width / WISP_SPACE)
                }
            val top = crest - if (tiny) 1 else WISP_ABOVE
            val bottom = quiet - WISP_BELOW
            val lane = max(1, (bottom - top) / count)
            List(count) { i ->
                val n = i.toLong()
                val length =
                    when {
                        tiny -> TINY_WISP
                        small -> SMALL_WISP + hash(SMALL_WISP, n)
                        else -> WISP_MIN + hash(WISP_SPREAD, n)
                    }
                val rows = if (tiny || length < WISP_TWO_ROWS) 1 else 2
                val out = Picture(length, rows)
                streaks(out, rows - 1, 0, length, n, STREAK_MIN, STREAK_SPREAD) { x ->
                    if (sin(PI * (x + 0.5) / length) > WISP_ENDS) fog else fogThin
                }
                if (rows == 2) {
                    val from = length / 4 + hash(length / 4, n, 8)
                    streaks(out, 0, from, from + length / 3, n + PLOT_SEED, TOP_STREAK, TOP_STREAK) { fogThin }
                }
                // In its own lane, but not evenly: anywhere in it.
                val y = top + (i * lane + hash(lane, n, 7)).coerceAtMost(bottom - top) - rows + 1
                Wisp(out, max(top, y), hash(width + length, n, 2), WISP_SPEED + hash(WISP_SPEEDS, n, 3))
            }
        }

    /** Streaks of mist on [row] of [out] from [from] until [to]: [shortest] and up to [spread] longer, gaps between. */
    private fun streaks(
        out: Picture,
        row: Int,
        from: Int,
        to: Int,
        seed: Long,
        shortest: Int,
        spread: Int,
        color: (Int) -> Int,
    ) {
        var x = from
        var k = 0L
        while (x < to) {
            val streak = shortest + hash(spread, seed, k, 1)
            for (s in x until min(to, x + streak)) out[s, row] = color(s)
            x += streak + 1
            k++
        }
    }

    /** The wisps' pictures, as the moving parts place them. */
    val wispPictures: List<Picture> = wisps.map { it.picture }

    /** A bat in three looks as it flaps: wings up, out and down; lit along their tops by the moon. */
    val batLooks: List<Picture> = BAT_LOOKS.map { picture(mapOf('b' to bat, 'l' to batEdge), *it.toTypedArray()) }

    /** A crow far off in three looks as it flaps: wings up, out and down; a plain dark shape. */
    val crowLooks: List<Picture> = CROW_LOOKS.map { picture(mapOf('b' to crow), *it.toTypedArray()) }

    /** The ghost going right, leaning into its way, its wispy tail waving behind in three looks; going left mirrored. */
    private val ghostsRight: List<Picture> =
        GHOST_TAILS.map { tail ->
            picture(mapOf('g' to ghost, 'G' to ghostShade, 'k' to pane), *(GHOST_BODY + tail).toTypedArray())
        }
    private val ghostsLeft = ghostsRight.map { it.mirrored() }
    val ghostLooks: List<Picture> = ghostsRight + ghostsLeft

    /** Lightning's pictures, made ahead for a lively night: they are many and big. */
    override fun prepare(motion: BackdropMotion) {
        if (motion == BackdropMotion.Lively && tones.night) {
            flashes
            bolts
        }
    }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            if (lively && tones.night) lightning(step)
            val look = if (calm && tones.night) flicker(step) else 0
            add(PlacedPicture(windowLooks[look], houseX + house.windowX, houseY + house.windowY, HILL))
            if (calm && tones.night) windowLights(step, lively)
            if (lively && tones.night && !tiny) ghost(step)
            wisps.forEach { wisp ->
                val span = width + wisp.picture.width
                val moved = if (calm) step / wisp.speed else 0L
                val x = ((wisp.start - moved) % span + span) % span - wisp.picture.width
                add(PlacedPicture(wisp.picture, x.toInt(), wisp.y, HILL))
            }
            if (lively && tones.night && !tiny) bats(step)
            if (lively && !tones.night && !tiny) crows(step)
            meteor(surpriseAt(step, surprise, lively, SURPRISE_PERIOD, SURPRISE_SEED).age(METEOR, step))
        }

    // ---- The surprise (#332) ----

    /** Its surprise, not on small screens: a glowing green meteor streaks down behind the mansion with a flash. */
    override val surprises: Int get() = if (tiny || small) 0 else 1

    override fun surpriseSteps(index: Int): Int = METEOR_STEPS

    private val meteorCore = SkySprites.textSafe(Color(0xFFE8FFD0)).toArgb()
    private val meteorGlow = SkySprites.textSafe(Color(0xFF8CFF70)).toArgb()
    private val meteorTail = SkySprites.textSafe(Color(0xFF4CC850)).toArgb()
    private val meteorFaint = SkySprites.textSafe(Color(0xFF2C7A3C)).toArgb()

    /**
     * The meteor as it streaks down to the left, steeply: a glowing white-green head and a long green tail up behind
     * it, thinning out.
     */
    val meteorLook: Picture =
        Picture(METEOR_TAIL / 2 + 3, METEOR_TAIL + 3).also { out ->
            val headX = 1
            val headY = out.height - 2
            for (k in METEOR_TAIL downTo 1) {
                val color =
                    when {
                        k > METEOR_TAIL * 2 / 3 -> meteorFaint
                        k > METEOR_TAIL / 3 -> meteorTail
                        else -> meteorGlow
                    }
                val x = headX + (k + 1) / 2
                val y = headY - k
                if (k > METEOR_TAIL * 2 / 3 && k % 2 == 0) continue
                out[x, y] = color
                if (k <= METEOR_TAIL / 3) out[x + 1, y] = meteorTail
            }
            for ((dx, dy) in listOf(0 to -1, -1 to 0, 1 to 0, 0 to 1)) out[headX + dx, headY + dy] = meteorGlow
            out[headX, headY] = meteorCore
        }

    /** The flash where it comes down, behind the mansion: a burst growing, at its brightest, and fading out. */
    val meteorFlashLooks: List<Picture> =
        listOf(FLASH_SMALL, FLASH_BIG, FLASH_FADING).map { radius ->
            val size = radius * 2 + 1
            Picture(size, size).also { out ->
                for (y in 0 until size) {
                    for (x in 0 until size) {
                        val dx = x - radius
                        val dy = y - radius
                        val d2 = dx * dx + dy * dy
                        // A disc of glow, its edge dithered, its middle bright, and rays along the axes.
                        val ray = (dx == 0 || dy == 0) && d2 <= radius * radius
                        when {
                            radius != FLASH_FADING && d2 <= (radius / 3) * (radius / 3) -> out[x, y] = meteorCore
                            d2 <= (radius / 2) * (radius / 2) -> out[x, y] = meteorGlow
                            ray -> out[x, y] = meteorTail
                            d2 <= radius * radius && (x + y) % 2 == 0 -> out[x, y] = meteorFaint
                        }
                    }
                }
            }
        }

    /** Where it comes down: just right of the mansion, low behind the hill's crest, so its flash shows round it. */
    private val impactX = min(width - FLASH_BIG, houseX + house.picture.width + IMPACT_OUT)
    private val impactY = crest

    /** How far it falls in sight: from below the middle of the screen down to behind the mansion. */
    private val fall = max(1, min(METEOR_FALL, impactY - (height / 2 + 1) - meteorLook.height))

    /**
     * The meteor [t] steps after it appeared, if it did: it streaks down steeply from the upper right to behind the
     * mansion, hidden by it as it comes down, and there it flashes green, the flash fading out.
     */
    private fun MutableList<PlacedPicture>.meteor(t: Long) {
        if (t !in 0 until METEOR_STEPS) return
        if (t < STREAK_STEPS) {
            val down = (fall * (t + 1) / STREAK_STEPS).toInt()
            val headX = impactX + (fall - down) / 2
            val headY = impactY - fall + down
            add(PlacedPicture(meteorLook, headX - 1, headY - meteorLook.height + 2, FAR_LAYER))
            return
        }
        val since = (t - STREAK_STEPS).toInt()
        val look = meteorFlashLooks[METEOR_FLASH[min(since / FLASH_STEP, METEOR_FLASH.size - 1)]]
        add(PlacedPicture(look, impactX - look.width / 2, impactY - look.height / 2, FAR_LAYER))
    }

    /** Now and then lightning: the mansion and the hill light up, twice, and a bolt comes down behind on a dark night. */
    private fun MutableList<PlacedPicture>.lightning(step: Long) {
        val cycle = step / STRIKE_PERIOD
        val at = (step % STRIKE_PERIOD).toInt() - hash(STRIKE_PERIOD.toInt() - STRIKE.length, cycle)
        if (at !in STRIKE.indices || STRIKE[at] == '.') return
        val lit = flashes[if (STRIKE[at] == '1') 0 else 1]
        lit[FAR_LAYER].let { (top, far) -> add(PlacedPicture(far, 0, top, FAR_LAYER)) }
        if (STRIKE[at] == 'B' && tones.dark && boltXs.isNotEmpty()) {
            add(PlacedPicture(bolts[hash(BOLTS, cycle, 1)], boltXs[hash(boltXs.size, cycle, 2)], boltTop, FAR_LAYER))
        }
        lit[HILL].let { (y, picture) -> add(PlacedPicture(picture, 0, y, HILL)) }
        lit[FRONT].let { (y, picture) -> add(PlacedPicture(picture, 0, y, FRONT)) }
    }

    /** How often the ghost comes by and the bats fly over: on a wide screen no sooner than they are across. */
    private val ghostPeriod = max(GHOST_PERIOD, (width + ghostsRight[0].width) * GHOST_SLOW * 2L)
    private val batPeriod =
        max(
            BAT_PERIOD,
            (width + BAT_MARGIN * 2 + BAT_FLOCK.maxOf { it[0] }) * BAT_SPEED * 2L / BAT_FLOCK.minOf { it[1] },
        )

    private val crowPeriod =
        max(
            CROW_PERIOD,
            (width + CROW_MARGIN * 2 + CROW_FLOCK.maxOf { it.first }) * CROW_SLOW.toLong(),
        )

    /** The ghost's row: floating over the slope above the graveyard. */
    private val ghostY = crest + min(GHOST_DOWN, rise - 1) - ghostsRight[0].height

    /** Now and then a little ghost drifts across the slope, bobbing and swaying as it goes, one way or the other. */
    private fun MutableList<PlacedPicture>.ghost(step: Long) {
        val cycle = step / ghostPeriod
        val along = ((step % ghostPeriod) / GHOST_SLOW).toInt()
        val look = ghostsRight[0]
        if (along >= width + look.width) return
        val tail = TAIL_WAVE[(step / TAIL_STEPS % TAIL_WAVE.size).toInt()]
        val bob = sin(2 * PI * step / BOB_STEPS) * BOB + sin(2 * PI * step / SWAY_STEPS) * SWAY
        val y = ghostY + bob.roundToInt()
        if (cycle % 2 == 0L) {
            add(PlacedPicture(ghostsRight[tail], along - look.width, y, HILL))
        } else {
            add(PlacedPicture(ghostsLeft[tail], width - along, y, HILL))
        }
    }

    /**
     * Now and then a few bats flit over the mansion's roofs, each at its own speed, rising and dipping on its own
     * and fluttering this way and that, flapping; at dusk and at night.
     */
    private fun MutableList<PlacedPicture>.bats(step: Long) {
        val cycle = step / batPeriod
        val along = step % batPeriod
        val look = batLooks[0]
        val high = height / 2 + 2
        val low = houseY - look.height - 1
        val swoop = (low - high) / 2 - BAT_JITTER
        if (swoop < 1) return
        val level = (low + high) / 2
        val leftToRight = cycle % 2 == 0L
        BAT_FLOCK.forEachIndexed { i, (behind, speed, flit, flap) ->
            val n = i.toLong()
            val surge = sin(2 * PI * (step + i * BAT_PHASE) / BAT_SURGE) * BAT_SURGE_SIZE
            val travelled = (along * speed / BAT_SPEED).toInt() - behind + surge.roundToInt()
            val x = if (leftToRight) travelled - BAT_MARGIN else width + BAT_MARGIN - travelled - look.width
            if (x < -look.width || x > width) return@forEachIndexed
            val rising = sin(2 * PI * (step + i * BAT_PHASE) / flit) * swoop
            val jitter = hash(BAT_JITTER * 2 + 1, n, step / BAT_JITTER_STEPS) - BAT_JITTER
            val y = level + rising.roundToInt() + jitter
            val wings = BAT_FLAPS[((step + i * BAT_PHASE) / flap % BAT_FLAPS.size).toInt()]
            add(PlacedPicture(batLooks[wings], x, y, FRONT))
        }
    }

    /**
     * By day, now and then a few crows fly across far off, one way or the other, flapping, rising and falling a
     * little: about as high as the mansion's roofs, behind it and the trees.
     */
    private fun MutableList<PlacedPicture>.crows(step: Long) {
        val cycle = step / crowPeriod
        val along = ((step % crowPeriod) / CROW_SLOW).toInt()
        val look = crowLooks[0]
        val high = height / 2 + 2
        val level = max(high + CROW_BOB - CROW_FLOCK.minOf { it.second }, (high + houseY - look.height) / 2)
        val leftToRight = cycle % 2 == 0L
        CROW_FLOCK.forEachIndexed { i, (behind, down) ->
            val travelled = along - behind
            val x = if (leftToRight) travelled - CROW_MARGIN else width + CROW_MARGIN - travelled - look.width
            if (x < -look.width || x > width) return@forEachIndexed
            val bob = sin(2 * PI * (step + i * CROW_PHASE) / CROW_BOB_STEPS) * CROW_BOB
            val wings = CROW_FLAPS[((step / CROW_FLAP + i) % CROW_FLAPS.size).toInt()]
            add(PlacedPicture(crowLooks[wings], x, level + down + bob.roundToInt(), FAR_LAYER))
        }
    }

    private companion object {
        const val TINY_WIDTH = 30

        /** The mist takes on this much of the horizon's colour, so it lies over the slope like a veil. */
        const val MISTY = 0.4f
        const val SMALL_WIDTH = 90

        const val QUIET_SHARE = 0.08f
        const val MIN_QUIET = 3

        /** The scene keeps to this many columns in the middle of a wide screen. */
        const val MAX_SCENE = 200

        /** Rows kept clear above the mansion's tower, for the bats. */
        const val SKY_ROOM = 12
        const val SMALL_SKY_ROOM = 4
        const val MIN_RISE = 12
        const val MAX_RISE = 40
        const val SMALL_MIN_RISE = 3
        const val SMALL_RISE = 13
        const val TINY_RISE = 4
        const val HOUSE_AT = 0.66f
        const val TINY_HOUSE_AT = 0.55f

        /** The mansion's foundation rows sink into the hill. */
        const val FOUNDATION = 1

        /** The crown: the slopes begin this many columns in from the mansion's ends, the top this much lower there. */
        const val CROWN_IN = 4
        const val CROWN_DROP = 2
        const val MIN_SLOPE = 6

        /** The slopes reach out this many times as far as the hill is high. */
        const val LEFT_SLOPE = 1.7f
        const val RIGHT_SLOPE = 1.35f
        const val SHARES = 5
        const val FOOT = 4
        const val BUMPS = 1.2f
        const val BUMP_WAVE = 0.31f

        /** Out beyond the hill the ground swells this many rows, this often. */
        const val SWELL = 4f
        const val SWELL_WAVE = 0.07f
        const val FENCE_DEPTH = 0.8f
        const val GATE_SHIFT = 7
        const val SMALL_GATE_SHIFT = 3
        const val GATE_HALF = 3

        /** The hill's bands: how deep under its rim each of the next begins. */
        val BANDS = listOf(4, 12, 24)
        val SMALL_BANDS = listOf(2, 6, 10)
        val TINY_BANDS = listOf(1, 3, 5)
        const val TUFTS = 4

        const val PATH_PAST = 3
        const val PATH_BEND = 3f
        const val SMALL_PATH_BEND = 0.5f
        const val PATH_NARROW = 1.5f
        const val PATH_WIDE = 6f
        const val SMALL_PATH_WIDE = 3f

        // The dead trees.
        const val TRUNK_SHARE = 11f
        const val TRUNK_LENGTH = 0.42f
        const val BOUGH_DEPTH = 5
        const val SMALL_TREE_SIZE = 30
        const val KINK = 2
        const val TWISTS = 5
        const val TWIST = 0.16f
        const val TAPER = 0.35f
        const val MAX_ANGLE = 1.25f
        const val PRIME = 31L

        /** At a fork the bough goes on, bending a little, and a thinner one forks off further to the side. */
        const val BEND = 0.25f
        const val FORK = 0.55f
        const val FORKS = 4
        const val FORK_STEP = 0.12f
        const val GOES_ON = 0.72f
        const val FORKS_OFF = 0.58f
        const val THINNER = 0.68f
        const val CURL = 0.02f
        const val STEEP = 0.7f
        const val TREE_AT = 0.05f
        const val TREE_LEAN = -0.12f
        const val TREE_SEED = 3L
        const val TREE_SHARE = 0.7f
        const val MIN_TREE = 30
        const val MAX_TREE = 78
        const val SMALL_TREE = 26
        const val TREE_UP = 3
        const val SIDE_TREE = 30
        const val SMALL_SIDE_TREE = 14
        const val SIDE_TREE_GAP = 8
        const val SIDE_LEAN = -0.15f
        const val SIDE_SEED = 1L

        /** The trees out on a wide screen's swells: how far out the first stands, how far apart, how tall. */
        const val OUTER_FIRST = 24
        const val OUTER_GAP = 64
        const val OUTER_EDGE = 8
        const val OUTER_TREE = 22
        const val OUTER_TREE_SPREAD = 12
        const val OUTER_LEAN = 0.15f
        val OUTER_SEEDS = listOf(1L, 3L)

        const val GRAVES_AFTER_TREE = 6
        const val GRAVES_BEFORE_GATE = 4
        const val GRAVES_AFTER_GATE = 6
        const val GRAVE_GAP = 12
        const val SMALL_GRAVE_GAP = 7
        const val BACK_ROW = 6
        const val SMALL_BACK_ROW = 3
        const val BACK_CHANCE = 2
        const val PLOT_SEED = 100L

        /** Rows between a gravestone's foot and the fence's top; a stone's foot is at least this far into the grass. */
        const val GRAVE_ABOVE_FENCE = 2
        const val GRAVE_ON_GROUND = 2
        const val FENCE = 7
        const val SMALL_FENCE = 3
        const val POST_GAP = 14
        const val SAG = 1.4f
        const val SAG_WAVE = 0.45f
        const val MISSING = 9
        const val LEANS = 3

        const val FAR_BELOW = 10
        const val FAR_RISE = 16
        const val SMALL_FAR_RISE = 6
        const val FAR_LOW = 0.55f
        val FAR_SHAPE = listOf(0.28, 0.17)
        val FAR_WAVES = listOf(2, 5)
        const val FAR_TREE_GAP = 9
        const val SMALL_FAR_TREE_GAP = 8
        const val FAR_TREE_JITTER = 5

        const val LOOKS = 4

        /**
         * The other windows: how many lit at most, how long a light's round is calm and lively, how much of it it is
         * lit at least, in percent; the candles' phases apart; in what share of the rounds a figure passes, in percent,
         * a column every this many steps.
         */
        const val LIGHTS = 2
        const val CALM_LIGHT_PERIOD = 720L
        const val LIVELY_LIGHT_PERIOD = 280L
        const val LIGHT_SHARE = 45
        const val LIGHT_PHASE = 53
        const val FIGURE_SHARE = 50
        const val FIGURE_STEPS = 6
        const val PERCENT = 100
        const val FLICKER_SLOW = 2.0
        val FLICKER_WAVES = listOf(0.9 to 0.45, 0.37 to 0.8, 0.13 to 0.6)
        val FLICKER_LEVELS = listOf(0.35, 0.95, 1.45)

        const val WISPS = 3
        const val WISP_SPACE = 24
        const val WISP_ABOVE = 2
        const val WISP_BELOW = 3
        const val WISP_MIN = 12
        const val WISP_SPREAD = 30
        const val WISP_TWO_ROWS = 20
        const val SMALL_WISP = 8
        const val TINY_WISP = 6
        const val WISP_ENDS = 0.5
        const val STREAK_MIN = 5
        const val STREAK_SPREAD = 9
        const val TOP_STREAK = 3
        const val WISP_SPEED = 5
        const val WISP_SPEEDS = 5

        const val STRIKE_PERIOD = 480L

        /** A strike: a strong flash with a bolt, a moment dark, again, then dimmer: '1' weak, '2' strong, 'B' bolt. */
        const val STRIKE = "B.B211"
        val FLASH_GAINS = listOf(0.85f, 1.1f)

        /** Lightning's light is cold: less red, more blue, by channel. */
        val FLASH_TINT = mapOf(RED to 0.85f, GREEN to 0.95f, 0 to 1.15f)

        /** The flash lights the hill fully this many rows down from its rim, then less in bands this many rows deep. */
        const val FLASH_RIM = 4
        const val FLASH_BAND = 6
        val FLASH_FADES = listOf(1f, 0.6f, 0.3f)
        const val FLASH_REACH = FLASH_RIM + FLASH_BAND * 3

        /** On the far hills the light reaches this many rows down from their top, in bands this deep. */
        const val FAR_FLASH_BAND = 6

        /** The far hills catch less of the light: this much of what the hill does. */
        const val FAR_FLASH = 0.55f
        const val MAX_CHANNEL = 0xFF
        const val ALPHA = 24
        const val RED = 16
        const val GREEN = 8
        const val BITS = 32

        const val BOLTS = 3
        const val BOLT_WIDTH = 7
        const val BOLT_RUN = 4
        const val BOLT_FORK = 4

        /** A bolt behind the mansion comes down these many [SHARES] of the way across it. */
        val BOLT_BEHIND = listOf(1, 2, 3)

        const val GHOST_PERIOD = 1_200L
        const val GHOST_SLOW = 3
        const val TAIL_STEPS = 3
        val TAIL_WAVE = listOf(0, 1, 2, 1)
        const val BOB_STEPS = 24
        const val BOB = 1.0
        const val SWAY_STEPS = 70
        const val SWAY = 2.0
        const val GHOST_DOWN = 12

        const val BAT_PERIOD = 360L
        const val BAT_MARGIN = 20

        /** A bat's speed is in pixels every this many steps. */
        const val BAT_SPEED = 4
        const val BAT_PHASE = 7
        const val BAT_SURGE = 23
        const val BAT_SURGE_SIZE = 3.0
        const val BAT_JITTER = 1
        const val BAT_JITTER_STEPS = 2

        /** The bats: how far behind the first each starts, its speed, how often it rises and dips, how fast it flaps. */
        val BAT_FLOCK = listOf(listOf(0, 4, 18, 2), listOf(10, 5, 13, 2), listOf(19, 3, 23, 3))

        /** The wings' looks in a flap: up, out, down, out. */
        val BAT_FLAPS = listOf(0, 1, 2, 1)

        /** The crows: how often they come, from how far beyond the edge, a pixel every how many steps. */
        const val CROW_PERIOD = 900L
        const val CROW_MARGIN = 12
        const val CROW_SLOW = 2
        const val CROW_PHASE = 9
        const val CROW_BOB = 1
        const val CROW_BOB_STEPS = 40
        const val CROW_FLAP = 3

        /** Each crow: how far behind the first it flies, and how much lower. */
        val CROW_FLOCK = listOf(0 to 0, 10 to 3, 17 to -2)
        val CROW_FLAPS = listOf(0, 1, 2, 1)
        val CROW_LOOKS =
            listOf(
                listOf("b.....b", ".b...b.", "..bbb..", "......."),
                listOf(".......", "bb...bb", "..bbb..", "......."),
                listOf(".......", ".......", ".bbbbb.", "b.....b"),
            )

        /**
         * The meteor (#332): its index, how often it comes while lively (a few times an hour) and when in that time;
         * how long it lasts and streaks, how long its tail is, how far it falls at most; how far right of the mansion
         * it comes down; its flash's looks in turn, each so many steps, and their sizes.
         */
        const val METEOR = 0
        const val SURPRISE_PERIOD = 4_800L
        const val SURPRISE_SEED = 46L
        const val STREAK_STEPS = 14
        const val FLASH_STEP = 3
        val METEOR_FLASH = listOf(0, 1, 1, 2, 1, 2, 2)
        val METEOR_STEPS = STREAK_STEPS + FLASH_STEP * METEOR_FLASH.size
        const val METEOR_TAIL = 14
        const val METEOR_FALL = 48
        const val IMPACT_OUT = 4
        const val FLASH_SMALL = 4
        const val FLASH_BIG = 8
        const val FLASH_FADING = 6

        /** The layers: the far hills, the hill with the mansion, the front. */
        const val FAR_LAYER = 0
        const val HILL = 1
        const val FRONT = 2

        val GRAVES =
            listOf(
                listOf(".ooo.", "oLsso", "oLsSo", "oLsSo", "oLsSo", "oLsSo", "oLsSo", "ooooo"),
                listOf("..o..", ".oLo.", "ooLoo", "oLLso", "ooLoo", ".oLo.", ".oso.", ".oSo.", ".ooo."),
                listOf(".oooo.", "oLLsSo", "oLssSo", "oLssSo", "oLssSo", "oLssSo", "oLssSo", "oooooo"),
                listOf("..o..", ".oLo.", ".oLo.", ".oLo.", ".oLo.", ".oLo.", "ooooo", "oLsSo", "ooooo"),
                listOf("..ooo.", ".oLsso", ".oLsSo", ".oLsSo", "oLsSo.", "oLsSo.", "oLsSo.", "ooooo."),
            )
        val SMALL_GRAVES =
            listOf(
                listOf(".o.", "oLo", "oso", "oso", "ooo"),
                listOf(".o.", "oLo", ".o.", ".o."),
            )

        val FAR_TREES =
            listOf(
                listOf("t...t", ".t.t.", "..t.t", "..t..", ".tt..", "..t.."),
                listOf("t.t..", ".t..t", ".t.t.", "..t..", "..t..", "..t.."),
                listOf(".t.", "t.t", ".t.", ".t."),
            )

        val BAT_LOOKS =
            listOf(
                listOf("l.........l", "bl.......lb", ".bl.b.b.lb.", "..bbbbbbb..", "....bbb....", ".....b....."),
                listOf("...........", "....b.b....", "lll.bbb.lll", "bbblbbblbbb", "b.b.bbb.b.b", ".....b....."),
                listOf("...........", "....b.b....", "...lbbbl...", ".llbbbbbll.", "lbb.bbb.bbl", "b...bbb...b"),
            )

        val GHOST_BODY =
            listOf(
                ".........gggg..",
                ".......ggggggg.",
                "......ggggggggg",
                "......gggkggkgg",
                ".....ggggkggkgg",
                ".....ggggggggGg",
                "....ggggggkgGGg",
                "....gggggggggG.",
                "...ggggggggGG..",
                "...gggggggGG...",
                "..ggggggGGG....",
            )
        val GHOST_TAILS =
            listOf(
                listOf("..gggGGG.......", ".ggGG..........", "gG.............", "..............."),
                listOf("..ggggGG.......", "gggGG..........", "...............", "..............."),
                listOf("..gggGGG.......", ".gGG...........", ".g.............", "..g............"),
            )

        val TINY_HOUSE =
            listOf(
                "........o..",
                "...o....o..",
                "..oRo..oRo.",
                ".oRRRo.oRo.",
                "oRRRRRooRRo",
                "ooooooooooo",
                ".oWpWpWoyWo",
                ".oWWWWWoWWo",
                ".oWWdWWoWWo",
                "ooooooooooo",
            )

        val SMALL_HOUSE =
            listOf(
                "......................o...",
                "...........o..........o...",
                "..........oro.........o...",
                "..........oro..ooo...oro..",
                ".........orRRo.owo..orRo..",
                "........orRoRRoowo..orRRo.",
                "........oropoRoowo.orRRRo.",
                ".......oroLpwoRowooooooooo",
                "...o..orRoooooRRoo.oLwwwo.",
                "..oro.orRRRRRRRRo..oLWWWo.",
                "..orooooooooooooooooLyyWo.",
                ".orRRooLwwwwwwwwwwwoLYYWo.",
                "orRRRRoLWpWWpWWpWWWoLWWWo.",
                "oooooooLWpWWpWWpWWWoLWWWo.",
                "oooooooLWWWWWWWWWWWoLWWWo.",
                "oLwwwwoLWWWWWWWWWWWoLppWo.",
                "oLWWWWoLWWWwwwwWWWWoLppWo.",
                "oLWpWWoLWpWWddWpWWWoLWWWo.",
                "oLWpWWoLWpWWddWpWWWoLWWWo.",
                ".oLWWWoLWWWWddWWWWWoLppWo.",
                ".oLWWWoLWWWWddWWWWWoLppWo.",
                ".oLWWWoLWWWWddWWWWWoLWWWo.",
                ".oooooooooooooooooooooooo.",
                "ssssssssssssssssssssssssss",
                "ssssssssssssssssssssssssss",
            )

        val BIG_HOUSE =
            listOf(
                ".....................................................o....",
                ".....................................................o....",
                ".....................o..............................oo....",
                ".....................oo............................oro....",
                "....................oro...........................orRo....",
                "...................orRRo..............oooooo.....orRRRo...",
                "...................orRRRo..............oLwo......orrrRo...",
                "..................orrorRro.............oLwo.....orRRRRo...",
                ".................orRRooRRo.............oLwo....orRRRRRRo..",
                ".......ooooo.....orRoLoRRRo........o...oLwo...orrrrrRrro..",
                "........owo.....orroLWworrro......oro..oLwo..orRRRRRRRRo..",
                "........owo....orRRoLWWwoRRRo....orRRo.oLwo.orRRRRRRRRRRo.",
                "........owo....orRoLooowwoRRooooooooooooooooorRrrrrRrrrro.",
                "........owo...orRoLopppowworrorRRoLpgorRRRRorRRRRRRRRRRRRo",
                "........owo..orRRoLopgpoWwoRRRorroLpporrrrorRRRRRRRRRRRRRR",
                "........owo..orRoLwooooowwwoRRRoRoooooRRRRRooooooooooooooo",
                ".........owoorroLWWWWWWWWWWworRroRRRRRRRRRRRRRoLwwwwwwo...",
                ".........owoorRoLWWWWWWWWWWwwoRRorrrRrrrrRrrrroLwwwwwwo...",
                ".........oworRoLwwWwwWwwwwWwwwoRRoRRRRRRRRRRRRoLWwwWwwo...",
                ".........oorroLWWWWWWWWWWWWWWworrroRRRRRRRRRRRoLWoooWWo...",
                ".....o...oorRoooooooooooooooooooRRRorrrRrrrrRroLoyyyoWo...",
                ".....oo..orRRRRRRRRRRRRRRRRRRRRRRRRoRRRRRRRRRRoLoyYyowo...",
                "....oro.oooooooooooooooooooooooooooooooooooooooLoooooWo...",
                "....orRo.owooLwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwo.oLoyYyoWo...",
                "...oroRRoowooLwwwwwwwwwwwwwwwwwwwwwwwwwwwwwwo.oLoYYYowo...",
                "..orrorRoowooLWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWooLWoooooo....",
                "..oroLoRRowooLWWoooWWWWWWWWoooWWWWWWoooWoobWooLWWWWWWo....",
                ".orRoLwoRRoooLwopppoWwwWwwopppoWwwWopppoobbwooLwWwwwwo....",
                ".oroLWworro.oLWopgpoWWWWWWopgpoWWWWopgpoobboooLWWWWWWo....",
                "oroLWWWwoRRooLWoooooWWWWWWoooooWWWWoooooWobbooLWWWWWWo....",
                "oroLwwwWoRRRoLwopppowWwwWwopppowWwwopppoWobbooLwoooWwo....",
                "roLWWWWWwoRroLWopppoWWWWWWopppoWWWWopppoWWobooLopppoWo....",
                "rooooooooooRoLWoooooWWWWWWoooooWWWWoooooWWooooLopgpoWo....",
                "oooooooooooooLwwWwwWwwWwwwwWwwWwwWwwwwWwwWwwooLoooooWo....",
                "oooooooooooooLWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWooLopppoWo....",
                "oLwwwwwwwwwooLWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWooLopppoWo....",
                "oLwwwwwwwwwooLWwwWwwWwwwwWwwWwwWwwwwWwwWwwWwooLooooowo....",
                "oLWWWWWWWWWooLWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWooLWWWWWWo....",
                "oLWWoooWWooooLWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWooLWWWWWWo....",
                ".oLopppoopppoLwWwwWwwwwWwwWwwWwwwwWwwWwwWwwwooLwWwwWwo....",
                ".oLopgpoopgpoooooooooooooooooooooooWWWWWWWWWooLWWWWWWo....",
                ".oLoooooooooorRRRRRRRRRRRRRRRRRRRRoWWWWWWWWWooLWoooWWo....",
                ".oLopppoopppoooooooooooooooooooooooowwWwwwwWooLopppowo....",
                ".oLopppoopppoLWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWooLopgpoWo....",
                ".oLoooooooooowwwwwwwwwwwwwwwwwwwwwwwWWWWWWWWoLWoooooo.....",
                ".oLWwwwwWwwWoLtwwwwddddwtWwwwooowtwwWwwwwWwwoLwopppoo.....",
                ".oLWWWWWWWWWoLtWWWWddddWtWWWopppotWWWWWWWWWWoLWopppoo.....",
                ".oLWWWWWWWWWoLtWWWWddddWtWWWopgpotWWWWWWWWWWoLWoooooo.....",
                ".oLwwwWwwWwwoLtwwWwddddWtwwwoooootWwwwwWwwWwoLwwwwWwo.....",
                "..oLWWWWWWWWoLtWWWWddddWtWWWopppotWWWWWWWWWWoLWWWWWWo.....",
                "..oLWWWWWWWWoLtWWWWddtdWtWWWopppotWWWWWWWWWWoLWWWWWWo.....",
                "..oLWwwWwwWwoLtWwwWddddwtwWwoooootwwwWwwWwwWoLwwWwwWo.....",
                "..oLWWWWWWWWoLtWWWWddddWtWWWWWWWWtWWWWWWWWWWoLWWWWWWo.....",
                "..oLWWWWWWWWoLtWWWWddddWtWWWWWWWWtWWWWWWWWWWoLWWWWWWo.....",
                "..ooooooooooootooooddddotooooooootooooooooooooooooooo.....",
                "ssssssssssssssssSSSSSSSSSSssssssssssssssssssssssssssssssss",
                "ssssssssssssssssssssssssssssssssssssssssssssssssssssssssss",
            )
    }
}

package io.github.nobuddyorg.pixelbuddy.core.designsystem

import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The haunted mansion (#307), as the hills of classic horror adventures have them: far off, hazy hills with a dead
 * forest on them; on a hill in the middle a crooked mansion of many gables with a tower, a hanging shutter and a
 * candle in one window; a bare, twisted tree beside it and a big one in front, gravestones on the slope, a crooked iron
 * fence round it with an open gate where the path comes down. Calm, low wisps of fog drift over the slope and the
 * candle flickers; lively, bats flit over the roofs at dusk and at night, now and then lightning lights up the mansion
 * and the hill for a moment, a little sheet ghost drifts by now and then and the far hills drift. Our own drawing: the
 * mansion, the ghost and all the rest are no game's or film's.
 */
internal class HauntedMansion(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    private val width = area.width
    private val height = area.height

    /** The smallest previews get a little house on a knoll; the settings' larger ones a simpler mansion. */
    private val tiny = width < TINY_WIDTH || height < TINY_HEIGHT
    private val small = !tiny && (width < SMALL_WIDTH || height < SMALL_HEIGHT)

    // ---- Colours ----

    private val outline = tones.scenery(0xFF16121C)
    private val wall = tones.scenery(0xFF3E3650)
    private val wallShade = tones.scenery(0xFF302A40)
    private val wallLit = tones.scenery(0xFF554A66)
    private val roof = tones.scenery(0xFF2A2436)
    private val roofLit = tones.scenery(0xFF40384E)
    private val pane = tones.scenery(0xFF1C1826)
    private val glint = tones.scenery(0xFF4C4C68)
    private val boards = tones.scenery(0xFF4C3C34)
    private val trim = tones.scenery(0xFF6A6078)
    private val door = tones.scenery(0xFF241A22)
    private val stone = tones.scenery(0xFF56525E)
    private val stoneLit = tones.scenery(0xFF76727E)
    private val stoneShade = tones.scenery(0xFF3A3640)
    private val candle = tones.lamp(0xFFFFD27A, 0xFF1C1826)
    private val candleGlow = tones.lamp(0xFFE08A3A, 0xFF1C1826)
    private val candleLow = tones.lamp(0xFF9A4A24, 0xFF1C1826)
    private val farHill = tones.scenery(0xFF44385A, FAR)
    private val farHillLit = tones.scenery(0xFF56486C, FAR)
    private val rim = tones.scenery(0xFF6E6A50)
    private val grassBands =
        listOf(
            tones.scenery(0xFF434634),
            tones.scenery(0xFF35392C),
            tones.scenery(0xFF2A2E25),
            tones.scenery(0xFF20231E),
        )
    private val path = tones.scenery(0xFF6C6256)
    private val pathShade = tones.scenery(0xFF524A44)
    private val bark = tones.scenery(0xFF1E1A1E)
    private val barkLit = tones.scenery(0xFF3C3438)
    private val iron = tones.scenery(0xFF141218)
    private val ironLit = tones.scenery(0xFF4A4658)
    private val fog = tones.scenery(0xFF8C8A9C, MIDDLE)
    private val fogThin = tones.scenery(0xFF6A6876, MIDDLE)
    private val ghost = tones.lamp(0xFFE8ECFF, 0xFFC4C8DC)
    private val ghostShade = tones.lamp(0xFFAEB4DC, 0xFF9498B0)
    private val bat = tones.scenery(0xFF121016)

    /** The cold light of a lightning flash that the mansion and the hill take on, at most as bright as text allows. */
    private val flashLight = tones.lamp(0xFFD4D8FF, 0xFFC8CCE4)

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
        if (tiny) {
            TINY_HOUSE
        } else if (small) {
            SMALL_HOUSE
        } else {
            BIG_HOUSE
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

    /** The first row of the quiet bottom, kept plain for the app list. */
    private val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The column [at] (0 to 1) across the scene: the width, but on a wide screen it keeps together in the middle. */
    private fun across(at: Float): Int = (width / 2f + (at - 0.5f) * min(width, MAX_SCENE)).roundToInt()

    /** How high the hill rises over the quiet bottom: as high as the room above the mansion allows. */
    private val rise: Int =
        when {
            tiny -> TINY_RISE
            small -> SMALL_RISE
            else -> (quiet - height / 2 - SKY_ROOM - house.picture.height).coerceIn(MIN_RISE, MAX_RISE)
        }

    /** The hill's crest, where the mansion stands. */
    private val crest = quiet - rise
    private val houseX = across(if (tiny) TINY_HOUSE_AT else HOUSE_AT) - house.picture.width / 2
    private val houseY = crest - house.picture.height + FOUNDATION
    private val plateau = house.picture.width / 2 + PLATEAU_MARGIN
    private val middle = houseX + house.picture.width / 2

    /** How far the hill's slopes reach out from its top, left and right: farther on the left, down to the edge. */
    private val leftSlope = max(MIN_SLOPE, min(MAX_SLOPE, middle - plateau))
    private val rightSlope = max(MIN_SLOPE, min(MAX_SLOPE * RIGHT_SHARE / SHARES, width - middle - plateau))

    /** The hill's foot is a little over the quiet bottom. */
    private val foot = min(FOOT, rise / 3)

    /** The hill's first row at column [x]: flat under the mansion, round shoulders, long slopes down to its foot. */
    private fun surface(x: Int): Int {
        val off = abs(x - middle) - plateau
        if (off <= 0) return crest
        val t = (off.toFloat() / if (x < middle) leftSlope else rightSlope).coerceAtMost(1f)
        // A shoulder that rounds off the top, then a slope that eases out at the foot.
        val fall = t * t * (3 - 2 * t)
        val bumps = if (tiny) 0f else BUMPS * sin(x * BUMP_WAVE) * t * (1 - t) * 4
        return crest + ((rise - foot) * fall + bumps).roundToInt()
    }

    /** The fence's foot at column [x]: partway from the hill's rim down to the quiet bottom, so it curves round it. */
    private fun fenceBase(x: Int): Int = surface(x) + ((quiet - 1 - surface(x)) * FENCE_DEPTH).roundToInt()

    /** The fence's top at column [x], its posts' round tops left out. */
    private fun fenceTop(x: Int): Int = fenceBase(x) - if (small) SMALL_FENCE else FENCE

    /** The door's column, and the gate's below it: the path winds down from one to the other. */
    private val doorX = houseX + house.door
    private val gateX = doorX - if (small) SMALL_GATE_SHIFT else GATE_SHIFT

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

    private val graveColors: Map<Char, Int>
        get() = mapOf('o' to outline, 'L' to stoneLit, 's' to stone, 'S' to stoneShade)

    /** The gravestones: round-topped ones, a cross, one leaning over, a small marker and a slim obelisk. */
    private val graves: List<Picture> = GRAVES.map { picture(graveColors, *it.toTypedArray()) }
    private val smallGraves: List<Picture> = SMALL_GRAVES.map { picture(graveColors, *it.toTypedArray()) }

    /** The dead trees on the far hills: three little ones. */
    private val farTrees: List<Picture> = FAR_TREES.map { picture(mapOf('t' to farHill), *it.toTypedArray()) }

    // ---- The layers ----

    /** The far hills' first row. */
    private val farY: Int
    override val layers: List<BackdropLayer>

    /** The far hills, the hill with the mansion and the front, as lightning lights them: brighter, then less so. */
    private val flashes: List<List<Picture>>

    init {
        val (farTop, far) = cropped(farHills())
        val (hillTop, hill) = cropped(hill())
        val (frontTop, front) = cropped(front())
        farY = farTop
        layers =
            listOf(
                BackdropLayer(farTop, far, FAR_DRIFT),
                BackdropLayer(hillTop, hill),
                BackdropLayer(frontTop, front),
            )
        flashes =
            FLASHES.map { amount ->
                layers.mapIndexed { i, layer ->
                    if (i == FAR_LAYER) lit(layer, amount * FAR_FLASH, reach = false) else lit(layer, amount, true)
                }
            }
    }

    /** [full], a picture as high as the area, cut down to its rows that have anything in them, and its first row. */
    private fun cropped(full: Picture): Pair<Int, Picture> {
        val first = full.pixels.indexOfFirst { it != 0 }.let { if (it < 0) height - 1 else it / width }
        val last = full.pixels.indexOfLast { it != 0 }.let { if (it < 0) height - 1 else it / width }
        return first to Picture(width, last + 1 - first, full.pixels.copyOfRange(first * width, (last + 1) * width))
    }

    /**
     * [layer]'s picture in a flash's cold light, [amount] of the way to it: where it [reach]es, the light lights the
     * mansion and what stands on the hill and fades out in bands down its slope, so the dark foot and the quiet bottom
     * stay dark. The candle stays as it is; what the light leaves as it was is clear, so only what changes is drawn
     * over the layer.
     */
    private fun lit(
        layer: BackdropLayer,
        amount: Float,
        reach: Boolean,
    ): Picture {
        val picture = layer.picture
        val keep = setOf(candle, candleGlow, candleLow)
        return Picture(
            picture.width,
            picture.height,
            IntArray(picture.pixels.size) { i ->
                val argb = picture.pixels[i]
                val y = layer.y + i / picture.width
                val band = if (reach) max(0, y - surface(i % picture.width) - FLASH_RIM) / FLASH_BAND else 0
                val fade = FLASH_FADES.getOrElse(band) { 0f }
                if (argb == 0 || argb in keep || fade <= 0f || y >= quiet) {
                    0
                } else {
                    Dither.interpolate(intArrayOf(argb, flashLight), amount * fade)
                }
            },
        )
    }

    /**
     * Hazy hills far off, lit along their tops, with a dead forest on them: little bare trees here and there. No
     * dithering, and every shape comes round the width, so they drift without a seam.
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

    /** The hill: a rim of dead grass, then bands down to the dark foot, the path, the mansion and a tree beside it. */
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
            val x = min(width - 2, houseX + house.picture.width + SIDE_TREE_GAP)
            val tree = deadTree(size, SIDE_LEAN, SIDE_SEED)
            out.draw(tree, x - tree.width / 2, surface(x) + 1 - tree.height)
        }
        out.draw(house.picture, houseX, houseY)
        return out
    }

    /** The path from the door down to the gate: narrow up at the house, wider near us, winding a little. */
    private fun path(out: Picture) {
        val top = crest + 1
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

    /** The front: gravestones on the slope, the crooked fence with its gate, and a big dead tree on the left. */
    private fun front(): Picture {
        val out = Picture(width, height)
        if (!tiny) gravestones(out)
        if (!tiny) fence(out)
        if (tiny) return out
        val size =
            when {
                small -> SMALL_TREE
                else -> ((quiet - height / 2) * TREE_SHARE).roundToInt().coerceIn(MIN_TREE, MAX_TREE)
            }
        val x = across(TREE_AT)
        val tree = deadTree(size, TREE_LEAN, TREE_SEED)
        out.draw(tree, x - tree.width / 2, quiet - TREE_UP - tree.height + 1)
        return out
    }

    /**
     * Gravestones on the slope between the rim and the fence: most left of the path, a few more right of it under the
     * tower; the higher ones first, so the nearer stand in front.
     */
    private fun gravestones(out: Picture) {
        val stones = if (small) smallGraves else graves
        val gap = if (small) SMALL_GRAVE_GAP else GRAVE_GAP
        val left = across(TREE_AT) + GRAVES_AFTER_TREE until gateX - GRAVES_BEFORE_GATE
        val right = gateX + GRAVES_AFTER_GATE until min(width - gap, middle + plateau)
        val spots =
            listOf(left, right).flatMap { range ->
                val count = (range.last + 1 - range.first) / gap
                List(max(0, count)) { range.first + it * (range.last + 1 - range.first) / count }
            }
        val placed =
            spots.mapIndexed { i, at ->
                val stone = stones[hash(stones.size, i.toLong(), 3)]
                val x = at + hash(max(1, gap - stone.width), i.toLong(), 4)
                val rim = surface(x + stone.width / 2)
                val room = fenceTop(x) - FENCE_ROOM - rim - stone.height
                Triple(stone, x, rim + 2 + if (room > 0) hash(room, i.toLong(), 5) else 0)
            }
        placed.sortedBy { it.third }.forEach { (stone, x, y) ->
            if (y + stone.height <= fenceTop(x) - 1) out.draw(stone, x, y)
        }
    }

    /**
     * The iron fence along the slope, curving round the hill: pickets with spear tips, some leaning, a few gone, on
     * two rails that sag, posts with round tops now and then, and an open gate where the path comes through.
     */
    private fun fence(out: Picture) {
        val tall = if (small) SMALL_FENCE else FENCE
        val gate = (gateX - GATE_HALF)..(gateX + GATE_HALF)
        val from = max(0, middle - plateau - leftSlope)
        val to = min(width - 1, middle + plateau + rightSlope)
        for (x in from..to) {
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
            val ends = x == from || x == to || x == gate.first - 1 || x == gate.last + 1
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

    // ---- What moves ----

    /** The candle's light, from its brightest down to its lowest. */
    private val flames = listOf(candle, candleGlow, candleLow)

    /** The candle's window in [LOOKS] looks: the light lower, in more of its pixels each time, as the flame gutters. */
    private val windowLooks: List<Picture> =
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

    /** How low the candle burns at [step]: mostly bright, now and then guttering, never jumping more than a look. */
    private fun flicker(step: Long): Int {
        val t = step / FLICKER_SLOW
        val v = FLICKER_WAVES.sumOf { (speed, size) -> sin(t * speed) * size }
        return FLICKER_LEVELS.count { v > it }
    }

    /** A wisp of fog: a long thin streak, thicker in its middle, low over the slope, and how it drifts. */
    private class Wisp(
        val picture: Picture,
        val y: Int,
        val start: Int,
        val speed: Int,
    )

    private val wisps: List<Wisp> =
        run {
            val count =
                when {
                    tiny -> 1
                    small -> 2
                    else -> max(2, width / WISP_SPACE)
                }
            val top = crest - if (tiny) 1 else WISP_ABOVE
            val bottom = quiet - WISP_BELOW
            List(count) { i ->
                val length =
                    when {
                        tiny -> TINY_WISP
                        small -> SMALL_WISP + hash(SMALL_WISP, i.toLong())
                        else -> WISP_MIN + hash(WISP_SPREAD, i.toLong())
                    }
                val rows =
                    when {
                        tiny -> 1
                        small -> 2
                        else -> WISP_ROWS + hash(2, i.toLong(), 1)
                    }
                val out = Picture(length, rows)
                for (x in 0 until length) {
                    // Thick in the middle, tapering to its ends, its top a little lumpy.
                    val along = sqrt(sin(PI * (x + 0.5) / length))
                    val lumps = 1 - LUMPS * (1 + sin(x * LUMP_WAVE + i)) / 2
                    val tall = max(1, (rows * along * lumps + WISP_ROUND).toInt())
                    for (k in 0 until tall) {
                        val thin = along < WISP_ENDS || (k == tall - 1 && tall > 1)
                        out[x, rows - 1 - k] = if (thin) fogThin else fog
                    }
                }
                val y = if (count == 1) bottom - out.height + 1 else top + i * (bottom - top - out.height) / (count - 1)
                Wisp(out, y, hash(width + length, i.toLong(), 2), WISP_SPEED + hash(WISP_SPEEDS, i.toLong(), 3))
            }
        }

    private val batUp = picture(mapOf('b' to bat), "bb...bb", ".bbbbb.", "...b...")
    private val batDown = picture(mapOf('b' to bat), "...b...", ".bbbbb.", "bb...bb")

    /** The ghost going right, its hem rippling in two looks; going left it is the other way round. */
    private val ghosts: List<Picture> =
        GHOST_HEMS.map { hem ->
            picture(mapOf('g' to ghost, 'G' to ghostShade, 'k' to pane), *(GHOST_BODY + hem).toTypedArray())
        }
    private val ghostsLeft = ghosts.map { it.mirrored() }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            if (lively) lightning(step)
            val look = if (calm && tones.night) flicker(step) else 0
            add(PlacedPicture(windowLooks[look], houseX + house.windowX, houseY + house.windowY, HILL))
            if (lively && !tiny) ghost(step)
            wisps.forEach { wisp ->
                val span = width + wisp.picture.width
                val moved = if (calm) step / wisp.speed else 0L
                val x = ((wisp.start - moved) % span + span) % span - wisp.picture.width
                add(PlacedPicture(wisp.picture, x.toInt(), wisp.y, HILL))
            }
            if (lively && tones.night && !tiny) bats(step)
        }

    /** Now and then lightning: everything lights up for a moment, twice, and dims again. */
    private fun MutableList<PlacedPicture>.lightning(step: Long) {
        val cycle = step / STRIKE_PERIOD
        val at = (step % STRIKE_PERIOD).toInt() - hash(STRIKE_PERIOD.toInt() - STRIKE.length, cycle)
        if (at !in STRIKE.indices || STRIKE[at] == '.') return
        val lit = flashes[STRIKE[at] - '1']
        val shift = (width - (step / FAR_DRIFT % width).toInt()) % width
        add(PlacedPicture(lit[FAR_LAYER], shift, farY, FAR_LAYER))
        if (shift != 0) add(PlacedPicture(lit[FAR_LAYER], shift - width, farY, FAR_LAYER))
        add(PlacedPicture(lit[HILL], 0, layers[HILL].y, HILL))
        add(PlacedPicture(lit[FRONT], 0, layers[FRONT].y, FRONT))
    }

    /** How often the ghost comes by and the bats fly over: on a wide screen no sooner than they are across. */
    private val ghostPeriod = max(GHOST_PERIOD, (width + ghosts[0].width) * GHOST_SLOW * 2L)
    private val batPeriod = max(BAT_PERIOD, (width + BAT_MARGIN * 2) * 2L)

    /** Now and then the little ghost drifts across the slope, bobbing as it goes, one way or the other. */
    private fun MutableList<PlacedPicture>.ghost(step: Long) {
        val cycle = step / ghostPeriod
        val along = ((step % ghostPeriod) / GHOST_SLOW).toInt()
        val picture = ghosts[0]
        if (along >= width + picture.width) return
        val hem = (step / HEM_STEPS % 2).toInt()
        val bob = (sin(2 * PI * step / BOB_STEPS) * BOB).roundToInt()
        val y = crest - picture.height + GHOST_DOWN + bob
        if (cycle % 2 == 0L) {
            add(PlacedPicture(ghosts[hem], along - picture.width, y, HILL))
        } else {
            add(PlacedPicture(ghostsLeft[hem], width - along, y, HILL))
        }
    }

    /** A few bats flitting over the mansion's roofs, each its own way, flapping; at dusk and at night. */
    private fun MutableList<PlacedPicture>.bats(step: Long) {
        val cycle = step / batPeriod
        val along = (step % batPeriod).toInt()
        val span = width + BAT_MARGIN * 2
        if (along >= span) return
        val leftToRight = cycle % 2 == 0L
        val low = houseY - batUp.height
        val high = height / 2 + 2
        if (low < high) return
        BAT_FLOCK.forEachIndexed { i, (behind, down) ->
            val x = if (leftToRight) along - BAT_MARGIN - behind else width + BAT_MARGIN - along + behind
            val flit = sin(2 * PI * (step + i * BAT_PHASE) / BAT_FLIT) * BAT_SWOOP
            val y = (low - BAT_SWOOP + down + flit.roundToInt()).coerceIn(high, low)
            val up = (step / 2 + i) % 2 == 0L
            add(PlacedPicture(if (up) batUp else batDown, x, y, FRONT))
        }
    }

    private companion object {
        const val TINY_WIDTH = 30
        const val TINY_HEIGHT = 60
        const val SMALL_WIDTH = 90
        const val SMALL_HEIGHT = 200

        const val QUIET_SHARE = 0.12f
        const val MIN_QUIET = 3

        /** The scene keeps to this many columns in the middle of a wide screen. */
        const val MAX_SCENE = 200

        /** Rows kept clear above the mansion's tower, for the bats. */
        const val SKY_ROOM = 12
        const val MIN_RISE = 12
        const val MAX_RISE = 40
        const val SMALL_RISE = 13
        const val TINY_RISE = 4
        const val HOUSE_AT = 0.6f
        const val TINY_HOUSE_AT = 0.55f

        /** The mansion's foundation rows sink into the hill. */
        const val FOUNDATION = 1
        const val PLATEAU_MARGIN = 4
        const val MIN_SLOPE = 6
        const val MAX_SLOPE = 70

        /** The right slope is this many [SHARES] of the left one at most. */
        const val RIGHT_SHARE = 3
        const val SHARES = 5
        const val FOOT = 4
        const val BUMPS = 1.2f
        const val BUMP_WAVE = 0.31f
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
        const val TREE_AT = 0.1f
        const val TREE_LEAN = 0.22f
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

        const val GRAVES_AFTER_TREE = 6
        const val GRAVES_BEFORE_GATE = 4
        const val GRAVES_AFTER_GATE = 6
        const val GRAVE_GAP = 8
        const val SMALL_GRAVE_GAP = 6

        /** Rows kept between a gravestone's foot and the fence's top. */
        const val FENCE_ROOM = 1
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
        const val FAR_DRIFT = 20

        const val LOOKS = 4
        const val FLICKER_SLOW = 2.0
        val FLICKER_WAVES = listOf(0.9 to 0.45, 0.37 to 0.8, 0.13 to 0.6)
        val FLICKER_LEVELS = listOf(0.35, 0.95, 1.45)

        const val WISP_SPACE = 24
        const val WISP_ABOVE = 2
        const val WISP_BELOW = 3
        const val WISP_MIN = 18
        const val WISP_SPREAD = 20
        const val SMALL_WISP = 8
        const val TINY_WISP = 6
        const val WISP_ENDS = 0.55
        const val WISP_ROWS = 2
        const val WISP_ROUND = 0.75
        const val LUMPS = 0.3
        const val LUMP_WAVE = 0.6
        const val WISP_SPEED = 5
        const val WISP_SPEEDS = 5

        const val STRIKE_PERIOD = 480L
        const val STRIKE = "2.2211"
        val FLASHES = listOf(0.22f, 0.45f)
        const val FAR_FLASH = 0.6f

        /** The flash lights the hill fully this many rows down from its rim, then less in bands this many rows deep. */
        const val FLASH_RIM = 3
        const val FLASH_BAND = 6
        val FLASH_FADES = listOf(1f, 0.6f, 0.3f)

        const val GHOST_PERIOD = 1_200L
        const val GHOST_SLOW = 3
        const val HEM_STEPS = 4
        const val BOB_STEPS = 24
        const val BOB = 1.5
        const val GHOST_DOWN = 9

        const val BAT_PERIOD = 360L
        const val BAT_MARGIN = 20
        const val BAT_FLIT = 18
        const val BAT_SWOOP = 4
        const val BAT_PHASE = 5

        /** The bats: how far behind the first each flies, and how much lower. */
        val BAT_FLOCK = listOf(0 to 0, 9 to 3, 15 to -2)

        /** The layers: the far hills, the hill with the mansion, the front. */
        const val FAR_LAYER = 0
        const val HILL = 1
        const val FRONT = 2

        val GRAVES =
            listOf(
                listOf(".ooo.", "oLsso", "oLsSo", "oLsSo", "oLsSo", "ooooo"),
                listOf("..o..", ".oLo.", "oLLso", ".oso.", ".oSo.", ".ooo."),
                listOf("..ooo.", ".oLsso", ".oLsSo", "oLsSo.", "oLsSo.", "ooooo."),
                listOf(".oo.", "oLso", "oooo"),
                listOf(".o.", "oLo", "oLo", "oLo", "oso", "ooo"),
            )
        val SMALL_GRAVES =
            listOf(
                listOf(".o.", "oso", "ooo"),
                listOf(".o.", "oso", ".o."),
            )

        val FAR_TREES =
            listOf(
                listOf("t...t", ".t.t.", "..t.t", "..t..", ".tt..", "..t.."),
                listOf("t.t..", ".t..t", ".t.t.", "..t..", "..t..", "..t.."),
                listOf(".t.", "t.t", ".t.", ".t."),
            )

        val GHOST_BODY =
            listOf(
                "...ggg...",
                ".ggggggg.",
                "gggggggGg",
                "ggggkgkGg",
                "ggggkgkGg",
                "gggggggGg",
                "gggggggGg",
                "ggggggGGg",
            )
        val GHOST_HEMS =
            listOf(
                listOf("gg.ggGGgg", "g...gg..g"),
                listOf("ggg.gGG.g", ".g...g..."),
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

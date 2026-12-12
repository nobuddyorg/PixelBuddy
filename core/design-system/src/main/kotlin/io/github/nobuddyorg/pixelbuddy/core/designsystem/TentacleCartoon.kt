package io.github.nobuddyorg.pixelbuddy.core.designsystem

import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The tentacle cartoon (#305), as the crooked lands of cartoon adventures have them: gumdrop hills far away with a
 * lone crooked tower on top, rolling purple hills with curly trees, and in front three leaning houses with floppy
 * roofs, bent chimneys and washing on a line, on a green knoll with a winding path down to us, a crooked fence, a
 * mailbox, a street lamp and curly bushes. Calm, a coral tentacle peeks out from behind a house or between them now
 * and then, bobs up, looks about and hides again, somewhere else each time; lively, it also waves the curl of its tip,
 * smoke puffs from the chimneys, the washing flaps and the hills drift. Our own drawing: the tentacle has no face,
 * and nothing is taken from a game.
 */
internal class TentacleCartoon(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    private val width = area.width
    private val height = area.height

    /** Where the near hills begin to rise. */
    val horizon: Int = height - max(MIN_LAND, (height * LAND_SHARE).roundToInt())
    private val land = height - horizon

    /** A small screen, such as the settings' previews: one little house, no fence or lamp. */
    private val small = width < SMALL_WIDTH || land < SMALL_LAND

    /** The meadow's first row where it is flat; it swells into a knoll under the houses. */
    private val meadowBase = height - max(MIN_MEADOW, (land * MEADOW_SHARE).roundToInt())

    // ---- Colours ----

    private val farHill = tones.scenery(0xFF7A5AA8, FAR)
    private val farHillLit = tones.scenery(0xFF9C7CC8, FAR)
    private val farHouse = tones.scenery(0xFF4E3876, FAR)
    private val farWindow = tones.lamp(0xFFE0A050, 0xFF4E3876)
    private val hillBands =
        listOf(
            tones.scenery(0xFF654797, MIDDLE),
            tones.scenery(0xFF553888, MIDDLE),
            tones.scenery(0xFF472E76, MIDDLE),
            tones.scenery(0xFF392561, MIDDLE),
        )
    private val hillRim = tones.scenery(0xFF775DA2, MIDDLE)
    private val outline = tones.scenery(0xFF1C1230)
    private val grassRim = tones.scenery(0xFF4D7038)
    private val grassBands =
        listOf(
            tones.scenery(0xFF376030),
            tones.scenery(0xFF2C5428),
            tones.scenery(0xFF234723),
            tones.scenery(0xFF1C3A1F),
        )
    private val tuft = tones.scenery(0xFF4D7038)
    private val flower = tones.scenery(0xFFFFE27A)
    private val flowerPink = tones.scenery(0xFFFF8AD0)
    private val path = tones.scenery(0xFF705D50)
    private val pathShade = tones.scenery(0xFF5E4B47)
    private val wood = tones.scenery(0xFF8A6A7A)
    private val woodLit = tones.scenery(0xFFB8A0A8)
    private val woodDark = tones.scenery(0xFF4E3850)
    private val leaf = tones.scenery(0xFF2D5836)
    private val leafLit = tones.scenery(0xFF4C7A40)
    private val leafDark = tones.scenery(0xFF16301F)
    private val window = tones.lamp(0xFFFFE27A, 0xFF2A2042)
    private val windowGlow = tones.lamp(0xFFF0A048, 0xFF3A2C58)
    private val glint = tones.scenery(0xFF6A6090)
    private val door = tones.scenery(0xFF3A2440)
    private val doorLit = tones.scenery(0xFF6A4060)
    private val lampLight = tones.lamp(0xFFFFE27A, 0xFF6A6090)
    private val metal = tones.scenery(0xFF3A3050)
    private val grassLamp = tones.lamp(0xFF2C3618, 0xFF376030)
    private val mail = tones.scenery(0xFF4C8AB0)
    private val mailFlag = tones.scenery(0xFFE04848)
    private val body = tones.scenery(0xFFB8443A)
    private val bodyLit = tones.scenery(0xFFD8604A)
    private val bodyShade = tones.scenery(0xFF7A2438)
    private val belly = tones.scenery(0xFFE8A088)
    private val bellyShade = tones.scenery(0xFFA85A54)
    private val sucker = tones.scenery(0xFF9A3C50)
    private val smoke = tones.scenery(0xFFDCCCF4, MIDDLE)
    private val smokeShade = tones.scenery(0xFFA898CC, MIDDLE)

    /** A house's walls and roof: [wall] lit on the left, shaded on the right. */
    private class Paint(
        val wall: Int,
        val wallLit: Int,
        val wallShade: Int,
        val roof: Int,
        val roofLit: Int,
        val roofShade: Int,
    )

    private val paints =
        listOf(
            Paint(
                tones.scenery(0xFF76658E),
                tones.scenery(0xFF877899),
                tones.scenery(0xFF584774),
                tones.scenery(0xFF6F3253),
                tones.scenery(0xFF8D4768),
                tones.scenery(0xFF4A1E3C),
            ),
            Paint(
                tones.scenery(0xFF4E7564),
                tones.scenery(0xFF668575),
                tones.scenery(0xFF32564C),
                tones.scenery(0xFF4D3985),
                tones.scenery(0xFF604E99),
                tones.scenery(0xFF2E2256),
            ),
            Paint(
                tones.scenery(0xFF7E6A41),
                tones.scenery(0xFF8D7D58),
                tones.scenery(0xFF614C2D),
                tones.scenery(0xFF245347),
                tones.scenery(0xFF366752),
                tones.scenery(0xFF193D35),
            ),
        )

    // ---- The ground ----

    /** The meadow's first row at column [x]: a knoll in the middle, gentle waves elsewhere. */
    private fun ground(x: Int): Int {
        val d = (x.toFloat() / width - KNOLL_AT) / KNOLL_HALF
        val knoll = min(KNOLL, land * KNOLL_SHARE) * exp(-d * d)
        val waves = min(GROUND_WAVE, land * WAVE_SHARE) * sin(2 * PI * GROUND_WAVES * x / width)
        return meadowBase - (knoll + waves).roundToInt()
    }

    // ---- The houses ----

    /** The column [at] (0 to 1) across the village: the width, but on a wide screen it keeps together in the middle. */
    private fun across(at: Float): Int = (width / 2f + (at - 0.5f) * min(width, MAX_VILLAGE)).roundToInt()

    /** A house drawn for the meadow: its picture, its top left corner, its chimney's top and its walls' columns. */
    private class House(
        val picture: Picture,
        val x: Int,
        val y: Int,
        val chimneyX: Int,
        val chimneyY: Int,
        val left: Int,
        val right: Int,
    )

    private val houses: List<House> =
        if (small) {
            listOf(littleHouse())
        } else {
            HOUSES.mapIndexed { i, shape -> house(shape, paints[i]) }
        }

    /**
     * A crooked house of [shape] in [paint]: walls that lean and bulge, a pointed roof whose tip bends over, a bent
     * chimney, windows lit at night and a round-topped door, all in a dark outline.
     */
    private fun house(
        shape: HouseShape,
        paint: Paint,
    ): House {
        val margin = 2 + abs(shape.lean) + abs(shape.tipLean) + shape.overhang
        val pictureWidth = shape.width + 2 * margin
        val top = shape.chimneyRise + 1
        val wallTop = top + shape.roof
        val pictureHeight = wallTop + shape.walls + 1
        val out = Picture(pictureWidth, pictureHeight)
        val middle = pictureWidth / 2f

        fun center(row: Int): Float {
            val t = 1f - row.toFloat() / max(1, shape.walls - 1)
            return middle + shape.lean * t.pow(LEAN_CURVE)
        }

        fun half(row: Int): Float {
            val t = row.toFloat() / max(1, shape.walls - 1)
            return shape.width / 2f * (1 - TAPER * (1 - t)) + shape.bulge * sin(PI.toFloat() * t)
        }

        // The walls: lit on the left, shaded on the right, a darker foot.
        for (row in 0 until shape.walls) {
            val left = (center(row) - half(row)).roundToInt()
            val right = (center(row) + half(row)).roundToInt() - 1
            for (x in left..right) {
                out[x, wallTop + row] =
                    when {
                        row >= shape.walls - 1 || row == 0 -> paint.wallShade
                        x == left -> paint.wallLit
                        x >= right - 1 -> paint.wallShade
                        else -> paint.wall
                    }
            }
        }
        // The roof: a witch's hat whose tip bends over, lit on its left slope, its eaves drooping at the ends.
        val ridge = center(0)
        var tipX = 0
        for (q in 0 until shape.roof) {
            val u = (q + 1).toFloat() / shape.roof
            val c = ridge + shape.tipLean * (1 - u).pow(TIP_CURVE)
            val h = (shape.width / 2f + shape.overhang) * u.pow(ROOF_CONCAVE)
            val left = (c - h).roundToInt()
            val right = max(left, (c + h).roundToInt() - 1)
            if (q == 0) tipX = (left + right) / 2
            for (x in left..right) {
                out[x, top + q] =
                    when {
                        x >= right && right > left -> paint.roofShade
                        x < c -> paint.roofLit
                        else -> paint.roof
                    }
            }
            if (q == shape.roof - 1) {
                out[left, top + q + 1] = paint.roofLit
                out[right, top + q + 1] = paint.roofShade
            }
        }
        // A bobble on the tip, or the tip flopping over the way it leans.
        val flop = if (shape.tipLean < 0) -1 else 1
        if (shape.bobble) {
            out[tipX - 1, top - 1] = paint.roofLit
            out[tipX, top - 1] = paint.roofShade
            out[tipX - 1, top - 2] = paint.roofLit
            out[tipX, top - 2] = paint.roofLit
        } else {
            out[tipX + flop, top - 1] = paint.roofLit
            out[tipX + 2 * flop, top - 1] = paint.roofLit
            out[tipX + 3 * flop, top] = paint.roofShade
        }
        // The chimney: up out of the right slope, bent where the shape says, with a wider cap.
        val chimneyFoot = (ridge + (shape.width / 2f) * CHIMNEY_AT).roundToInt()
        val chimneyBase = top + (shape.roof * CHIMNEY_ROOF).roundToInt()
        var cx = chimneyFoot
        val wide = shape.width >= WIDE_CHIMNEY
        val chimney = if (wide) 3 else 2
        for (y in chimneyBase downTo if (wide) 2 else 1) {
            val up = chimneyBase - y
            cx = chimneyFoot + shape.chimneyBend.getOrElse(up * shape.chimneyBend.size / max(1, chimneyBase)) { 0 }
            out[cx, y] = paint.wallLit
            if (wide) out[cx + 1, y] = paint.wall
            out[cx + chimney - 1, y] = paint.wallShade
        }
        for (x in cx - 1..cx + chimney) {
            out[x, 0] = paint.roofLit
            if (wide) out[x, 1] = if (x < cx + 2) paint.roof else paint.roofShade
        }
        // A patch where the plaster has come off and the bricks show.
        shape.bricks?.let { (across, down) ->
            val row = (shape.walls * down).roundToInt()
            val x = (center(row) - half(row) + 2 * half(row) * across).roundToInt()
            BRICKS.forEachIndexed { r, line ->
                line.forEachIndexed { c, char -> if (char == 'b') out[x + c, wallTop + row + r] = paint.wallShade }
            }
        }
        // Windows, upright in the leaning walls.
        shape.windows.forEachIndexed { i, (across, down, kind) ->
            val row = (shape.walls * down).roundToInt()
            val x = (center(row) - half(row) + 2 * half(row) * across).roundToInt() - kind.width / 2
            out.draw(windowPicture(kind), x, wallTop + row)
            if (i == shape.flowerBox) out.draw(flowerBox, x - 1, wallTop + row + kind.rows.size - 1)
        }
        // The door, round on top, with a knob.
        val doorRow = shape.walls - DOOR_HEIGHT - 1
        val doorX = (center(doorRow) - half(doorRow) + 2 * half(doorRow) * shape.door).roundToInt() - DOOR_WIDTH / 2
        for (r in 0 until DOOR_HEIGHT) {
            for (c in 0 until DOOR_WIDTH) {
                if (r == 0 && (c == 0 || c == DOOR_WIDTH - 1)) continue
                out[doorX + c, wallTop + doorRow + r] = if (c == 0) doorLit else door
            }
        }
        out[doorX + DOOR_WIDTH - 2, wallTop + doorRow + DOOR_HEIGHT / 2] = paint.wallLit
        outlined(out)
        val at = across(shape.at)
        val foot = (at - shape.width / 2 until at + shape.width / 2).maxOf { ground(it) }
        val x = at - pictureWidth / 2
        val y = foot + HOUSE_SINK - pictureHeight + 1
        return House(out, x, y, x + cx, y, x + margin, x + margin + shape.width)
    }

    /** The house for a small screen: a few pixels, drawn by hand, its top flopping over; too small for an outline. */
    private fun littleHouse(): House {
        val paint = paints[0]
        val drawn =
            picture(
                mapOf(
                    'R' to paint.roofLit,
                    'r' to paint.roof,
                    'c' to paint.wallShade,
                    'L' to paint.wallLit,
                    'w' to paint.wall,
                    'W' to paint.wallShade,
                    'y' to window,
                    'd' to door,
                ),
                *LITTLE_HOUSE.toTypedArray(),
            )
        val out = Picture(drawn.width + 2, drawn.height + 2)
        out.draw(drawn, 1, 1)
        val at = (width * LITTLE_HOUSE_AT).roundToInt()
        val x = at - out.width / 2
        val y = ground(at) - out.height + 2
        return House(out, x, y, x + LITTLE_CHIMNEY, y + 1, x + 1, x + out.width - 1)
    }

    /** A dark line round everything drawn in [out]: cartoon houses have one. */
    private fun outlined(out: Picture) {
        val filled = out.pixels.copyOf()

        fun isFilled(
            x: Int,
            y: Int,
        ) = x in 0 until out.width && y in 0 until out.height && filled[y * out.width + x] != 0
        for (y in 0 until out.height) {
            for (x in 0 until out.width) {
                if (isFilled(x, y)) continue
                if (isFilled(x - 1, y) || isFilled(x + 1, y) || isFilled(x, y - 1) || isFilled(x, y + 1)) {
                    out[x, y] = outline
                }
            }
        }
    }

    /** A box of flowers under a window. */
    private val flowerBox: Picture
        get() =
            picture(
                mapOf('p' to flowerPink, 'f' to flower, 'l' to leafLit, 'w' to woodDark),
                ".plfpl",
                "wwwwww",
            )

    /** A window of [kind]: warm light in a dark frame at night, dark glass with a glint by day. */
    private fun windowPicture(kind: WindowKind): Picture {
        val colors = mapOf('o' to outline, 'y' to window, 'g' to windowGlow, 'i' to glint)
        val rows = kind.rows.toMutableList()
        if (!tones.night) rows[1] = rows[1].replaceFirst('y', 'i')
        return picture(colors, *rows.toTypedArray())
    }

    // ---- The layers ----

    /** How high the far and the near hills rise over the horizon: less over a little land, so they stay hills. */
    private val farRise = min(FAR_RISE, land / 2)
    private val nearRise = min(NEAR_RISE, land / 4)

    private val villageTop = houses.minOf { it.y }

    /** A piece of washing on the line: its picture, its corner blown out by the breeze, and where it hangs. */
    private class Washing(
        val cloth: Picture,
        val flap: Picture,
        val x: Int,
        val y: Int,
    )

    /** The laundry line from the first house to the second, if there is room: its ends and its row at them. */
    private val line: Triple<Int, Int, Int>? =
        if (small) {
            null
        } else {
            val a = houses[0].right + 1
            val b = houses[1].left - 1
            if (b - a < LAUNDRY_MIN) null else Triple(a, b, min(ground(a), ground(b)) - LAUNDRY_HEIGHT)
        }

    /** The line's row at column [x], sagging in the middle. */
    private fun lineAt(x: Int): Int {
        val (a, b, y) = line ?: return 0
        val t = (x - a).toFloat() / (b - a)
        return y + (LAUNDRY_SAG * 4 * t * (1 - t)).roundToInt()
    }

    /** Two socks and a shirt on the line. */
    private val washing: List<Washing> =
        line?.let { (a, b) ->
            val sockColors = mapOf('a' to tones.scenery(0xFFF0E8D0), 'A' to tones.scenery(0xFFA89C90))
            val shirtColors = mapOf('a' to flowerPink, 'A' to tones.scenery(0xFFB0507C))
            val sock = picture(sockColors, "aA.", "aA.", "aAA") to picture(sockColors, "....", "....", "...A")
            val shirt =
                picture(shirtColors, "aa.aA", "aaaaA", ".aaA.", ".aaA.") to
                    picture(shirtColors, "......", "......", "....aA", "....A.")
            listOf(sock, shirt, sock).mapIndexed { i, (cloth, flap) ->
                val x = a + (b - a) * (i + 1) / (LAUNDRY + 1)
                Washing(cloth, flap, x - cloth.width / 2, lineAt(x) + 1)
            }
        } ?: emptyList()

    override val layers: List<BackdropLayer> =
        listOf(
            BackdropLayer(horizon - farRise, farHills(), FAR_DRIFT),
            BackdropLayer(horizon - nearRise, nearHills(), NEAR_DRIFT),
            BackdropLayer(villageTop, village()),
            BackdropLayer(meadowTop(), meadow()),
        )

    /** The height of round hills [bumps] at [x], up to [rise], across a width that comes round again. */
    private fun bumps(
        x: Int,
        bumps: List<Bump>,
        rise: Int,
    ): Float =
        bumps.maxOf { bump ->
            val raw = abs((x.toFloat() / width - bump.at) % 1f)
            val d = min(raw, 1 - raw) / bump.half
            if (d >= 1) 0f else rise * bump.top * (1 - d.pow(bump.round))
        }

    /** Gumdrop hills far away, hazy, lit along their left shoulders; a crooked house on the highest. */
    private fun farHills(): Picture {
        val out = Picture(width, height - horizon + farRise)
        val top = { x: Int -> farRise - bumps(x, FAR_BUMPS, farRise - 2).roundToInt() }
        for (x in 0 until width) {
            for (y in top(x) until out.height) out[x, y] = farHill
            // Lit where the hill rises to the right: its left shoulder, facing the light.
            if (top(x + 1) <= top(x)) out[x, top(x)] = farHillLit
            if (top(x + 1) < top(x) - 1) out[x, top(x) + 1] = farHillLit
        }
        if (!small) {
            val x = (width * FAR_HOUSE_AT).roundToInt()
            val house = picture(mapOf('h' to farHouse, 'y' to farWindow), *FAR_HOUSE.toTypedArray())
            out.draw(house, x - house.width / 2, top(x) - house.height + 3)
        }
        return out
    }

    /**
     * Rolling hills nearer, in flat bands that follow their tops, each with a narrow dithered seam to the next, a
     * light rim on top and curly trees.
     */
    private fun nearHills(): Picture {
        val out = Picture(width, height - horizon + nearRise)
        val tops = IntArray(width) { nearRise - bumps(it, NEAR_BUMPS, nearRise - 1).roundToInt() }
        for (x in 0 until width) {
            for (y in tops[x] until out.height) out[x, y] = banded(hillBands, HILL_BANDS, y - tops[x], x, y)
            out[x, tops[x]] = hillRim
        }
        if (!small) {
            HILL_TREES.forEachIndexed { i, at ->
                val x = (width * at).roundToInt()
                val tree = if (i % 2 == 0) hillTreeTall else hillTreeShort
                val y = tops[x.coerceIn(0, width - 1)] + 1 + hash(HILL_TREE_DROP, i.toLong())
                out.draw(tree, x - tree.width / 2, y - tree.height)
                out.draw(tree, x - tree.width / 2 - width, y - tree.height)
            }
            // Smaller ones down the slopes, so the hills look big.
            val slopeTree = picture(mapOf('L' to hillBands[0], 'l' to hillBands.last()), ".Ll.", "Llll", ".ll.", "..l.")
            SLOPE_TREES.forEach { (at, down) ->
                val x = (width * at).roundToInt()
                val y = tops[x.coerceIn(0, width - 1)] + down
                out.draw(slopeTree, x - 1, y - slopeTree.height)
                out.draw(slopeTree, x - 1 - width, y - slopeTree.height)
            }
        }
        return out
    }

    /** A round tree on a crooked trunk, and a tall curly one: dark shapes on the hills, lit on the left. */
    private val hillTreeTall: Picture
        get() =
            picture(
                mapOf('L' to hillRim, 'l' to hillBands[2]),
                "..L..",
                ".Ll..",
                ".Lll.",
                "Llll.",
                ".lll.",
                ".Llll",
                "Lllll",
                ".lll.",
                "..l..",
                "..l..",
            )
    private val hillTreeShort: Picture
        get() =
            picture(
                mapOf('L' to hillRim, 'l' to hillBands[2]),
                ".LLl.",
                "Lllll",
                "Lllll",
                ".lll.",
                "..l..",
                ".l...",
                ".l...",
            )

    /** The houses, a curly tree between them and the laundry line, on the meadow. */
    private fun village(): Picture {
        val out = Picture(width, height - villageTop)
        if (!small) {
            val x = (houses[1].right + houses[2].left) / 2
            val tree = curlyTree()
            out.draw(tree, x - tree.width / 2, ground(x) + 2 - tree.height - villageTop)
        }
        houses.forEach { out.draw(it.picture, it.x, it.y - villageTop) }
        laundry(out)
        return out
    }

    /** The laundry line and the washing on it. */
    private fun laundry(out: Picture) {
        val (a, b) = line ?: return
        for (x in a..b) out[x, lineAt(x) - villageTop] = wood
        washing.forEach { out.draw(it.cloth, it.x, it.y - villageTop) }
    }

    /** A tall thin tree with a round crown and a spiral in it. */
    private fun curlyTree(): Picture =
        picture(
            mapOf('H' to leafLit, 'L' to leaf, 'l' to leafDark, 't' to woodDark),
            "..HHLLL..",
            ".HLLllLL.",
            "HLLlLLlLl",
            "HLlLHlLll",
            "LLlLLLlLl",
            ".LLllllL.",
            "..lLLll..",
            "....t....",
            "....t....",
            "...t.....",
            "...t.....",
            "...t.....",
            "....t....",
            "....t....",
            "....t....",
            "...tt....",
        )

    /** Where the meadow's picture starts: high enough for the lamp post. */
    private fun meadowTop(): Int = (0 until width).minOf { ground(it) } - if (small) 2 else LAMP_POST.size

    /**
     * The meadow: a light rim along its wavy edge, flat bands darkening towards us with narrow dithered seams, a
     * winding path down from the middle house's door, tufts and a few flowers, a crooked fence and a street lamp.
     */
    private fun meadow(): Picture {
        val top = meadowTop()
        val out = Picture(width, height - top)
        val rows = height - meadowBase
        val edges = MEADOW_BANDS.map { (it * rows).roundToInt() }
        for (x in 0 until width) {
            val edge = ground(x)
            for (y in edge until height) out[x, y - top] = banded(grassBands, edges, y - edge, x, y)
            out[x, edge - top] = grassRim
        }
        if (!small) {
            winding(out, top)
            tufts(out, top)
            fence(out, top)
            lampPost(out, top)
            mailbox(out, top)
            val bush = spiralBush(BUSH_RADIUS)
            out.draw(bush, -bush.width / 3, height - bush.height + BUSH_SINK - top)
            val other = spiralBush(BUSH_RADIUS - 2).mirrored()
            out.draw(other, width - other.width * 2 / 3, height - other.height + BUSH_SINK - top)
        }
        return out
    }

    /** The path from the middle house's door down to the bottom, wider and swinging as it comes nearer. */
    private fun winding(
        out: Picture,
        top: Int,
    ) {
        val start = houses[1].left + (houses[1].right - houses[1].left) * HOUSES[1].door
        val from = ground(start.roundToInt())
        for (y in from until height) {
            val t = (y - from).toFloat() / max(1, height - from - 1)
            val c = start + PATH_SWING * sin(PI.toFloat() * PATH_TURNS * t) * t
            val half = 1 + (PATH_WIDEN * t * t)
            val left = (c - half).roundToInt()
            val right = (c + half).roundToInt()
            for (x in left..right) {
                out[x, y - top] = if (x == right || (x == left && y % 2 == 0)) pathShade else path
            }
            // Now and then a pebble.
            if (right - left > 2 && hash(PEBBLES, y.toLong()) == 0) {
                out[left + 1 + hash(right - left - 1, y.toLong(), 1), y - top] = pathShade
            }
        }
    }

    /** Little tufts along the meadow's edge and over it, and a few flowers. */
    private fun tufts(
        out: Picture,
        top: Int,
    ) {
        for (x in 0 until width) {
            if (hash(TUFTS, x.toLong()) == 0 && out[x, ground(x) - top] == grassRim) {
                out[x, ground(x) - 1 - top] = tuft
                out[x + 1, ground(x) - 2 - top] = tuft
            }
        }
        repeat(width / TUFT_SPACE) { i ->
            val x = hash(width, i.toLong(), 7)
            val y = ground(x) + 3 + hash(max(1, height - ground(x) - 4), i.toLong(), 8)
            val band = grassBands.indexOf(out[x, y - top])
            if (band > 0) {
                val blade = grassBands[band - 1]
                out[x, y - top] = blade
                out[x - 1, y - 1 - top] = blade
                out[x + 1, y - 1 - top] = blade
            }
        }
        // Flowers in little clumps of three, yellow and pink, where there is grass for them.
        repeat(width / FLOWER_SPACE) { i ->
            val x = hash(width, i.toLong(), 9)
            val y = ground(x) + 3 + hash(max(1, height - ground(x) - 5), i.toLong(), 10)
            val spots = listOf(x to y, x + 2 to y, x + 1 to y - 1, x + 1 to y + 1)
            if (spots.all { (a, b) -> out[a, b - top] in grassBands }) {
                val first = if (i % 2 == 0) flower else flowerPink
                val second = if (i % 2 == 0) flowerPink else flower
                out[x, y - top] = first
                out[x + 2, y - top] = first
                out[x + 1, y - 1 - top] = second
                out[x + 1, y + 1 - top] = tuft
            }
        }
    }

    /** A crooked fence on the left, its posts leaning this way and that, its rails sagging. */
    private fun fence(
        out: Picture,
        top: Int,
    ) {
        val end = houses[0].right - 2
        val posts = (max(FENCE_FROM, end - MAX_FENCE) until end step FENCE_GAP).toList()
        val base = { x: Int -> ground(x) + FENCE_DOWN }
        posts.zipWithNext().forEach { (a, b) ->
            for (x in a + 1 until b) {
                val t = (x - a).toFloat() / (b - a)
                val line = base(a) + ((base(b) - base(a)) * t).roundToInt() + (2 * t * (1 - t)).roundToInt()
                RAILS.forEach { up -> out[x, line - up - top] = wood }
                out[x, line - RAILS.last() + 1 - top] = woodDark
            }
        }
        posts.forEachIndexed { i, x ->
            val lean = hash(3, i.toLong(), 11) - 1
            for (r in 0 until FENCE_POST) {
                val px = x + if (r >= FENCE_POST * 2 / 3) lean else 0
                out[px, base(x) - r - top] = if (r == FENCE_POST - 1) woodLit else woodDark
            }
        }
    }

    /** A crooked street lamp beside the path; at night it glows and lights a pool of the meadow round its foot. */
    private fun lampPost(
        out: Picture,
        top: Int,
    ) {
        val x = across(LAMP_AT)
        val foot = ground(x) + LAMP_DOWN
        if (tones.night) {
            for (dy in -LAMP_POOL_ROWS..LAMP_POOL_ROWS) {
                for (dx in -LAMP_POOL..LAMP_POOL) {
                    val d = (dx.toFloat() / LAMP_POOL).pow(2) + (dy.toFloat() / LAMP_POOL_ROWS).pow(2)
                    val lit = if (tones.dithering) 1 - d > threshold(x + dx, foot + dy) * POOL_EDGE else d < 1
                    if (lit && out[x + dx, foot + dy - top] in grassBands) out[x + dx, foot + dy - top] = grassLamp
                }
            }
        }
        val post = picture(mapOf('m' to metal, 'y' to lampLight), *LAMP_POST.toTypedArray())
        out.draw(post, x - LAMP_STEM, foot - post.height + 1 - top)
    }

    /**
     * A round bush with a curl in it, as cartoon gardens have them: [radius] wide each way, flattened, lit on its top
     * left, a darker spiral line winding into its middle.
     */
    private fun spiralBush(radius: Int): Picture {
        val rows = (radius * BUSH_SQUASH).roundToInt() * 2 + 1
        val out = Picture(radius * 2 + 1, rows)
        val middle = rows / 2
        for (y in 0 until rows) {
            for (x in 0 until out.width) {
                val dx = (x - radius).toFloat()
                val dy = (y - middle) / BUSH_SQUASH
                val d = sqrt(dx * dx + dy * dy)
                if (d > radius + EDGE) continue
                val turn = (atan2(dy, dx) + PI.toFloat()) / (2 * PI.toFloat())
                val along = (d / SPIRAL_GAP - turn + 1) % 1f
                out[x, y] =
                    when {
                        d > radius - 1 && dx + dy < -radius * BUSH_LIT -> leafLit
                        d > radius - 1 && dx + dy > radius * BUSH_SHADE -> leafDark
                        d < radius - 1.5f && along < SPIRAL_LINE -> leafDark
                        else -> leaf
                    }
            }
        }
        return out
    }

    /** A leaning mailbox by the path, its flag up. */
    private fun mailbox(
        out: Picture,
        top: Int,
    ) {
        val x = across(MAILBOX_AT)
        val box = picture(mapOf('m' to mail, 'o' to outline, 'f' to mailFlag, 'w' to woodDark), *MAILBOX.toTypedArray())
        out.draw(box, x, ground(x) + MAILBOX_DOWN - box.height - top)
    }

    /**
     * The colour of [bands] [depth] rows down from where they start, the next band beginning at each of [edges]: flat
     * bands, each going over into the next in a seam of [SEAM_ROWS] dithered rows (else straight away).
     */
    private fun banded(
        bands: List<Int>,
        edges: List<Int>,
        depth: Int,
        x: Int,
        y: Int,
    ): Int {
        val band = edges.count { depth >= it }
        val next = edges.getOrNull(band) ?: return bands[band]
        val into = depth - (next - SEAM_ROWS)
        if (!tones.dithering || into < 0) return bands[band]
        return if ((into + 1f) / (SEAM_ROWS + 1) > threshold(x, y)) bands[band + 1] else bands[band]
    }

    /** The ordered dithering's threshold at [x], [y], as the sky has it. */
    private fun threshold(
        x: Int,
        y: Int,
    ): Float = (BAYER[y and 3][x and 3] + 0.5f) / BAYER_CELLS

    // ---- The tentacle ----

    /** How long the tentacle is when all out: shorter where there is less room. */
    private val reach = (land * REACH_SHARE).roundToInt().coerceIn(MIN_REACH, MAX_REACH)

    /** Where it comes out, and which way it leans there: beside a house's roof, or between two houses. */
    private val spots: List<Pair<Int, Int>> =
        if (small) {
            listOf(houses[0].right + 2 to 1, houses[0].left - 2 to -1)
        } else {
            listOf(
                houses[0].right - 3 to 1,
                (houses[0].right + houses[1].left) / 2 to 0,
                houses[1].left + 3 to -1,
                houses[1].right - 2 to 1,
                houses[2].left + 4 to -1,
            )
        }

    /** A pose: [lean] in halves, -4 to 4, and its tip curled [curl] (-3 to 3, the sign its side). */
    private data class Pose(
        val lean: Int,
        val curl: Int,
    )

    private val poses = HashMap<Pose, Picture>()

    private fun tentacle(pose: Pose): Picture = poses.getOrPut(pose) { drawTentacle(pose) }

    /**
     * The tentacle in [pose], drawn along a curved spine from its root to its tip: thick at the foot, thin at the
     * tip, coral on its back, lit on the left, with a pale belly with suckers on the side its tip curls to.
     */
    private fun drawTentacle(pose: Pose): Picture {
        val out = Picture(TENTACLE_WIDTH, reach + ROOT)
        val samples = (reach + ROOT) * SAMPLES_PER_ROW
        val length = (reach + ROOT).toFloat()
        val bend = pose.lean * LEAN_BEND / 2
        val sway = pose.lean * LEAN_SWAY / 2
        val curl = pose.curl * CURL_TURN
        val xs = FloatArray(samples + 1)
        val ys = FloatArray(samples + 1)
        val dx = FloatArray(samples + 1)
        val dy = FloatArray(samples + 1)
        val rs = FloatArray(samples + 1)
        var x = TENTACLE_WIDTH / 2f
        var y = length
        var angle = 0f
        val footRadius = (reach * FOOT_SHARE).coerceIn(MIN_FOOT, MAX_FOOT)
        for (i in 0..samples) {
            val t = i.toFloat() / samples
            val curling = if (t > CURL_FROM) 3 * (t - CURL_FROM).pow(2) / (1 - CURL_FROM).pow(3) else 0f
            val k = bend * 2 * (1 - t) + sway * 2 * t + curl * curling
            angle += k / samples
            xs[i] = x
            ys[i] = y
            dx[i] = sin(angle)
            dy[i] = -cos(angle)
            rs[i] = TIP_RADIUS + (footRadius - TIP_RADIUS) * (1 - t).pow(TAPER_POWER)
            x += dx[i] * length / samples
            y += dy[i] * length / samples
        }
        val bellySide = if (pose.curl > 0 || (pose.curl == 0 && pose.lean >= 0)) -1 else 1
        for (py in 0 until out.height) {
            for (px in 0 until out.width) {
                val cx = px + 0.5f
                val cy = py + 0.5f
                var best = -1
                var bestDepth = 0f
                for (i in 0..samples) {
                    val depth = sqrt((cx - xs[i]) * (cx - xs[i]) + (cy - ys[i]) * (cy - ys[i])) - rs[i]
                    if (depth < bestDepth) {
                        best = i
                        bestDepth = depth
                    }
                }
                if (best < 0) continue
                val nx = (cx - xs[best]) / max(rs[best], MIN_NORMAL)
                val ny = (cy - ys[best]) / max(rs[best], MIN_NORMAL)
                val side = (dx[best] * ny - dy[best] * nx) * bellySide
                val light = -nx * LIGHT_X - ny * LIGHT_Y
                out[px, py] =
                    when {
                        side > BELLY && light < SHADE -> bellyShade
                        side > BELLY -> belly
                        light > HIGHLIGHT -> bodyLit
                        light < SHADE -> bodyShade
                        else -> body
                    }
            }
        }
        // Suckers down the belly, one every few rows, while there is room for them.
        var i = ROOT * SAMPLES_PER_ROW
        while (i <= samples * SUCKERS_TO) {
            if (rs[i] >= MIN_SUCKER) {
                val nx = -dy[i] * bellySide
                val ny = dx[i] * bellySide
                val into = rs[i] * SUCKER_AT
                out[(xs[i] + nx * into).toInt(), (ys[i] + ny * into).toInt()] = sucker
            }
            i += SUCKER_SPACING * SAMPLES_PER_ROW
        }
        return out
    }

    /** The tentacle's moment in a cycle: rising with a little bounce, looking about, (lively) waving, sinking. */
    private fun peeking(
        step: Long,
        lively: Boolean,
    ): PlacedPicture? {
        val period = if (lively) LIVELY_PERIOD else CALM_PERIOD
        val cycle = step / period
        val along = (step % period).toInt()
        val shown = period - if (lively) LIVELY_HIDDEN else CALM_HIDDEN
        if (along >= shown) return null
        val (spot, lean) = spots[hash(spots.size, cycle)]
        val sinkFrom = shown - SINK
        val out =
            when {
                along < RISE -> {
                    val t = (along + 1).toFloat() / RISE - 1
                    // Eased out with an overshoot: up, a little too far, and back.
                    (reach * (1 + (BOUNCE + 1) * t * t * t + BOUNCE * t * t)).roundToInt()
                }

                along >= sinkFrom -> {
                    val t = (shown - along).toFloat() / SINK
                    (reach * t * t).roundToInt()
                }

                else -> {
                    reach + if ((along - RISE) / BOB_STEPS % 2 == 1) 1 else 0
                }
            }
        val side = if (lean < 0) -1 else 1
        val looking = (along - RISE).coerceAtLeast(0) / LOOK_STEPS
        val waving = lively && looking % 2 == 1

        // Where it leans in each look: about its spot's own way; while it waves (lively, every other look), that way.
        fun towards(look: Int): Int {
            if (lively && look % 2 == 1) return side
            val index = if (lively) look / 2 else look
            return (lean + LOOK[index % LOOK.size]).coerceIn(-2, 2)
        }
        val pose =
            if (along < RISE || along >= sinkFrom) {
                Pose(2 * lean, if (lean == 0) 1 else lean)
            } else {
                // A look turns from the last one over a few steps, through the pose halfway.
                val turning = looking > 0 && (along - RISE) % LOOK_STEPS < TURN_STEPS
                val halves = if (turning) towards(looking - 1) + towards(looking) else 2 * towards(looking)
                val curl =
                    when {
                        waving -> WAVE[(along / WAVE_STEPS) % WAVE.size] * side
                        towards(looking) < 0 -> -2
                        else -> 2
                    }
                Pose(halves, curl)
            }
        return placed(tentacle(pose), spot, out)
    }

    /** [picture] with its foot at column [x], [out] rows of it above the meadow there. */
    private fun placed(
        picture: Picture,
        x: Int,
        out: Int,
    ) = PlacedPicture(picture, x - picture.width / 2, ground(x) + 1 - out, HILLS_LAYER)

    override fun moving(
        step: Long,
        motion: BackdropMotion,
    ): List<PlacedPicture> =
        buildList {
            if (motion == BackdropMotion.Still) {
                // The world's picture: the tentacle all out beside the middle house, leaning out curiously.
                val (spot, lean) = spots[if (small) 0 else STILL_SPOT]
                add(placed(tentacle(Pose(lean * 4, lean * 2)), spot, reach))
                return@buildList
            }
            val lively = motion == BackdropMotion.Lively
            peeking(step, lively)?.let(::add)
            if (lively) {
                smoke(step)
                // Gusts now and then: the washing flaps, each piece a beat after the last.
                washing.forEachIndexed { i, piece ->
                    if (hash(FLAP_GUSTS, (step + i) / FLAP_STEPS) == 0) {
                        add(PlacedPicture(piece.flap, piece.x, piece.y, VILLAGE_LAYER))
                    }
                }
            }
        }

    /** A puff of smoke as it grows, round and lit on top, then thins out and breaks up. */
    private val puffs =
        listOf(
            listOf("ss", "sS"),
            listOf(".ss", "ssS", "SS."),
            listOf(".ss.", "sssS", "sSSS", ".SS."),
            listOf(".ss.", "sS.S", "S.S.", ".S.."),
            listOf("S.", ".S"),
        ).map { picture(mapOf('s' to smoke, 'S' to smokeShade), *it.toTypedArray()) }

    /** Puffs of smoke rising from each chimney, swaying a little, drifting to the right, growing and thinning out. */
    private fun MutableList<PlacedPicture>.smoke(step: Long) {
        houses.forEachIndexed { i, house ->
            val since = step + i * PUFF_OFFSET
            repeat((PUFF_LIFE + PUFF_EVERY - 1) / PUFF_EVERY) { n ->
                val age = (since % PUFF_EVERY + n * PUFF_EVERY).toInt()
                if (age >= PUFF_LIFE || age > since) return@repeat
                val picture = puffs[age * puffs.size / PUFF_LIFE]
                val sway = if (age / PUFF_SWAY % 2 == 1) 1 else 0
                val x = house.chimneyX + 1 + age / PUFF_DRIFT + sway - picture.width / 2
                val y = house.chimneyY - picture.height - age / PUFF_CLIMB
                add(PlacedPicture(picture, x, y, VILLAGE_LAYER))
            }
        }
    }

    /** A round hill: its middle across the width, half its width, its height (0 to 1) and how round its top is. */
    private class Bump(
        val at: Float,
        val half: Float,
        val top: Float,
        val round: Float,
    )

    /** A window's look: rows of its frame ('o'), its light ('y') and the warmer glow low in it ('g'). */
    private enum class WindowKind(
        vararg lines: String,
    ) {
        Square("oooo", "oyyo", "oygo", "oooo"),
        Round(".oo.", "oyyo", "oygo", ".oo."),
        Tall(".oo.", "oyyo", "oyyo", "oggo", "oooo"),
        Moon(".oo.", "oyoo", "oyo.", "oyoo", ".oo."),
        ;

        val rows: List<String> = lines.toList()
        val width: Int = lines[0].length
    }

    /**
     * A house standing at [at] across the width: [width] wide, [walls] and [roof] rows high, its top leaning by
     * [lean] and its roof's tip by [tipLean], its walls bulging by [bulge]; its chimney [chimneyRise] above the roof
     * and bent by [chimneyBend], bottom to top; windows at fractions across and down the wall, the one at index
     * [flowerBox] with flowers under it; the door at [door]; a [bobble] on its tip, else the tip flops over; a patch of
     * [bricks] showing at fractions across and down.
     */
    private class HouseShape(
        val at: Float,
        val width: Int,
        val walls: Int,
        val roof: Int,
        val lean: Int,
        val tipLean: Int,
        val bulge: Float,
        val overhang: Int,
        val chimneyRise: Int,
        val chimneyBend: List<Int>,
        val windows: List<Triple<Float, Float, WindowKind>>,
        val door: Float,
        val bobble: Boolean = false,
        val flowerBox: Int = -1,
        val bricks: Pair<Float, Float>? = null,
    )

    private companion object {
        const val LAND_SHARE = 0.24f

        /** The widest the village spreads, and its fence. */
        const val MAX_VILLAGE = 180
        const val MAX_FENCE = 36
        const val MIN_LAND = 14
        const val SMALL_WIDTH = 70
        const val SMALL_LAND = 40
        const val MEADOW_SHARE = 0.38f
        const val MIN_MEADOW = 5
        const val KNOLL = 4f
        const val KNOLL_SHARE = 0.06f
        const val WAVE_SHARE = 0.017f
        const val KNOLL_AT = 0.5f
        const val KNOLL_HALF = 0.3f
        const val GROUND_WAVE = 1.2f
        const val GROUND_WAVES = 3

        const val FAR_RISE = 34
        const val NEAR_RISE = 16
        const val SEAM_ROWS = 2

        /** How far down the near hills' bands begin: thin near the top, as the light catches them. */
        val HILL_BANDS = listOf(3, 9, 18)
        const val FAR_DRIFT = 14
        const val NEAR_DRIFT = 7
        const val BAYER_CELLS = 16f
        val BAYER = Dither.bayerMatrix(4)

        val FAR_BUMPS =
            listOf(
                Bump(0.08f, 0.16f, 0.55f, 2f),
                Bump(0.3f, 0.12f, 1f, 1.7f),
                Bump(0.48f, 0.14f, 0.5f, 2f),
                Bump(0.7f, 0.11f, 0.75f, 1.8f),
                Bump(0.9f, 0.14f, 0.45f, 2.2f),
            )
        val NEAR_BUMPS =
            listOf(
                Bump(0.15f, 0.3f, 0.9f, 2f),
                Bump(0.55f, 0.28f, 0.6f, 2.2f),
                Bump(0.85f, 0.25f, 1f, 1.8f),
            )
        const val FAR_HOUSE_AT = 0.3f
        val FAR_HOUSE =
            listOf(
                "h.....",
                ".h....",
                ".hh...",
                "..hh..",
                ".hhhh.",
                "..hh..",
                "..yh..",
                "..hh..",
                "..hh..",
                ".hhhh.",
                "hhhhhh",
            )
        val HILL_TREES = listOf(0.05f, 0.11f, 0.38f, 0.62f, 0.67f, 0.93f)

        /** Trees further down the near hills: across the width, and rows below the hilltop. */
        val SLOPE_TREES = listOf(0.21f to 9, 0.245f to 10, 0.47f to 7, 0.79f to 11, 0.83f to 9, 0.98f to 12)
        const val HILL_TREE_DROP = 4

        const val LEAN_CURVE = 1.5f
        const val TAPER = 0.12f
        const val ROOF_CONCAVE = 1.5f
        const val TIP_CURVE = 2.2f

        /** A house this wide or wider has a chimney three pixels wide with a deep cap. */
        const val WIDE_CHIMNEY = 12
        val BRICKS = listOf("bb.b", ".b.bb", "bb.b")
        const val CHIMNEY_AT = 0.45f
        const val CHIMNEY_ROOF = 0.55f
        const val DOOR_WIDTH = 4
        const val DOOR_HEIGHT = 6
        const val HOUSE_SINK = 2

        val HOUSES =
            listOf(
                HouseShape(
                    at = 0.2f,
                    width = 16,
                    walls = 23,
                    roof = 12,
                    lean = 3,
                    tipLean = -6,
                    bulge = 1f,
                    overhang = 3,
                    chimneyRise = 7,
                    chimneyBend = listOf(0, 0, 1, 1, 2, 2, 1),
                    windows =
                        listOf(
                            Triple(0.3f, 0.08f, WindowKind.Tall),
                            Triple(0.72f, 0.24f, WindowKind.Round),
                            Triple(0.32f, 0.45f, WindowKind.Square),
                        ),
                    door = 0.62f,
                    flowerBox = 2,
                    bricks = 0.6f to 0.4f,
                ),
                HouseShape(
                    at = 0.52f,
                    width = 24,
                    walls = 16,
                    roof = 13,
                    lean = -2,
                    tipLean = 7,
                    bulge = 1.5f,
                    overhang = 3,
                    chimneyRise = 5,
                    chimneyBend = listOf(0, 0, 0, -1, -1, 0),
                    windows =
                        listOf(
                            Triple(0.2f, 0.12f, WindowKind.Round),
                            Triple(0.8f, 0.3f, WindowKind.Square),
                        ),
                    door = 0.5f,
                    bobble = true,
                    flowerBox = 1,
                    bricks = 0.15f to 0.55f,
                ),
                HouseShape(
                    at = 0.84f,
                    width = 14,
                    walls = 18,
                    roof = 13,
                    lean = -3,
                    tipLean = -5,
                    bulge = 0.5f,
                    overhang = 2,
                    chimneyRise = 6,
                    chimneyBend = listOf(0, 0, 0, 1, 1, 1, 0, 0),
                    windows =
                        listOf(
                            Triple(0.5f, 0.1f, WindowKind.Moon),
                            Triple(0.5f, 0.42f, WindowKind.Square),
                        ),
                    door = 0.45f,
                    bricks = 0.2f to 0.75f,
                ),
            )
        const val LITTLE_HOUSE_AT = 0.36f
        const val LITTLE_CHIMNEY = 5
        val LITTLE_HOUSE =
            listOf(
                "RR.....",
                "..R..c.",
                "..RR.c.",
                ".RRrrr.",
                "RRRrrrr",
                ".LwywW.",
                ".LwwwW.",
                ".LwdwW.",
            )

        const val LAUNDRY_MIN = 8

        /** The pieces of washing on the line. */
        const val LAUNDRY = 3
        const val FLAP_STEPS = 4

        /** One beat in this many the breeze blows. */
        const val FLAP_GUSTS = 3
        const val LAUNDRY_HEIGHT = 13
        const val LAUNDRY_SAG = 2

        const val PATH_SWING = 9f
        const val PATH_TURNS = 1.2f
        const val PATH_WIDEN = 8f
        const val TUFTS = 7

        /** How far down the meadow's bands begin, in parts of the meadow's height. */
        val MEADOW_BANDS = listOf(0.2f, 0.45f, 0.75f)
        const val BUSH_RADIUS = 9
        const val BUSH_SQUASH = 0.7f
        const val BUSH_SINK = 4
        const val EDGE = 0.3f

        /** How far round a bush its lit rim (top left) and its shaded one (bottom right) reach. */
        const val BUSH_LIT = 0.5f
        const val BUSH_SHADE = 0.3f
        const val SPIRAL_GAP = 3f
        const val SPIRAL_LINE = 0.3f
        const val TUFT_SPACE = 6
        const val FLOWER_SPACE = 14
        const val PEBBLES = 3
        const val FENCE_FROM = 2
        const val FENCE_GAP = 5
        const val FENCE_POST = 7
        val RAILS = listOf(2, 5)
        const val FENCE_DOWN = 6
        const val LAMP_AT = 0.61f
        const val LAMP_DOWN = 13

        /** The lamp post's column in its picture; the pool of its light at night, half as wide and high. */
        const val LAMP_STEM = 2
        const val LAMP_POOL = 5
        const val LAMP_POOL_ROWS = 1
        const val POOL_EDGE = 0.8f
        val LAMP_POST =
            listOf(
                "..mmmm....",
                ".m....m...",
                ".m...mmm..",
                ".m..mmmmm.",
                ".m...yyy..",
                ".m...yyy..",
                ".m...mmm..",
                "..m...m...",
                "..m.......",
                "...m......",
                "...m......",
                "..m.......",
                "..m.......",
                "..m.......",
                ".mmm......",
            )
        const val MAILBOX_AT = 0.3f
        const val MAILBOX_DOWN = 10
        val MAILBOX =
            listOf(
                ".....f",
                ".oooof",
                "ommmmo",
                "ommmmo",
                ".oooo.",
                "..w...",
                "..w...",
                "...w..",
            )

        const val TENTACLE_WIDTH = 28
        const val ROOT = 3
        const val SAMPLES_PER_ROW = 4
        const val LEAN_BEND = -0.2f
        const val LEAN_SWAY = 0.55f
        const val CURL_TURN = 1.9f
        const val CURL_FROM = 0.5f
        const val FOOT_SHARE = 0.12f
        const val MIN_FOOT = 1.6f
        const val MAX_FOOT = 4.6f
        const val TIP_RADIUS = 0.5f
        const val TAPER_POWER = 0.6f
        const val MIN_NORMAL = 0.5f
        const val LIGHT_X = 0.7f
        const val LIGHT_Y = 0.7f
        const val HIGHLIGHT = 0.55f
        const val SHADE = -0.35f
        const val BELLY = 0.3f
        const val MIN_SUCKER = 1.4f
        const val SUCKER_AT = 0.6f
        const val SUCKER_SPACING = 3
        const val SUCKERS_TO = 0.85f
        const val REACH_SHARE = 0.6f
        const val MIN_REACH = 9
        const val MAX_REACH = 40
        const val STILL_SPOT = 2

        const val CALM_PERIOD = 240
        const val LIVELY_PERIOD = 160

        /** How long it stays hidden after each peek: calm, it is rarer. */
        const val CALM_HIDDEN = 90
        const val LIVELY_HIDDEN = 40
        const val RISE = 10
        const val SINK = 8
        const val BOUNCE = 1.6f
        const val BOB_STEPS = 7
        const val LOOK_STEPS = 16
        const val TURN_STEPS = 3
        const val WAVE_STEPS = 3
        val LOOK = listOf(0, 1, 0, -1)
        val WAVE = listOf(1, 2, 3, 2)

        const val PUFF_EVERY = 14
        const val PUFF_LIFE = 45
        const val PUFF_OFFSET = 7
        const val PUFF_DRIFT = 7
        const val PUFF_CLIMB = 3
        const val PUFF_SWAY = 5

        /** The tentacle rises behind the houses: over the hills, under the houses and the meadow. */
        const val HILLS_LAYER = 1
        const val VILLAGE_LAYER = 2
    }
}

package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The tentacle cartoon (#305), as the crooked lands of hand-drawn cartoon adventures have them, low under a big sky:
 * at dusk a low sun glows over gumdrop hills far away, long jagged streaks of cloud lit from below lie across it, and
 * a little crooked tower stands on the highest hill. Nearer, rolling purple hills with round trees, and in front a big
 * round knoll bulging up like a little planet, with three leaning houses on it under floppy roofs and bent chimneys,
 * washing on a line, a path winding down over it to us, a crooked fence, a mailbox, a street lamp, and chunky round
 * bushes and a boulder at its edges. By day the streaks are pale and there is no sun; at night they are dark.
 *
 * A coral-pink tentacle, outlined in a darker coral, with darker suckers along its inner side, peeks out of the ground
 * between the houses now and then: calm, it shoots up stretched thin, lands squashed, looks about and ducks away,
 * rarely and somewhere else each time, while the washing sways; lively, it comes out more often, bounces and waves the
 * curl of its tip, smoke puffs from the chimneys and the clouds drift; the hills stand still. Rarely, not on small
 * screens, a surprise (#332): lightning strikes and a portable toilet pops in on the knoll with a flash, crackles a
 * while, and vanishes again in another flash. Everything is outlined
 * in a darker shade of its own colour, never in black. Our own drawing: the tentacle has no face, and nothing is
 * taken from a game.
 */
internal class TentacleCartoon(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the crooked houses and the tentacle between them. */
    override val focus: BackdropFocus = BackdropFocus(0.4f, 0.62f, 0.95f, 0.85f)

    private val width = area.width
    private val height = area.height

    /** Where the near hills begin to rise. */
    val horizon: Int = height - max(MIN_LAND, (height * LAND_SHARE).roundToInt())
    private val land = height - horizon

    /** A small screen, such as the settings' previews: one little house, no fence or lamp. */
    private val small = width < SMALL_WIDTH || land < SMALL_LAND

    /** The meadow's first row at the knoll's foot. */
    private val meadowBase = height - max(MIN_MEADOW, (land * MEADOW_SHARE).roundToInt())

    /** The first row anything may reach: below the middle of the screen. */
    private val highest = height / 2 + 1

    /** The light of the hour: the warm light of dusk or dawn, with the sun low under the clouds. */
    private val dusk = tones.warm && !tones.dark

    // ---- Colours ----

    private val farHill = tones.scenery(0xFF7A5AA8, FAR)
    private val farHillLit = if (dusk) tones.scenery(0xFFB07AA8, FAR) else tones.scenery(0xFF9C7CC8, FAR)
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
    private val grassRim = tones.scenery(0xFF55783C)
    private val grassBands =
        listOf(
            tones.scenery(0xFF3A6532),
            tones.scenery(0xFF2E5729),
            tones.scenery(0xFF244A24),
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
    private val bush = tones.scenery(0xFF2F5C34)
    private val bushLit = tones.scenery(0xFF4F8044)
    private val bushShade = tones.scenery(0xFF1F4228)
    private val stone = tones.scenery(0xFF6E6684)
    private val stoneLit = tones.scenery(0xFF8C84A0)
    private val stoneShade = tones.scenery(0xFF4C4562)
    private val window = tones.lamp(0xFFFFE27A, 0xFF2A2042)
    private val windowGlow = tones.lamp(0xFFF0A048, 0xFF3A2C58)
    private val glint = tones.scenery(0xFF6A6090)
    private val door = tones.scenery(0xFF3A2440)
    private val doorLit = tones.scenery(0xFF6A4060)
    private val lampLight = tones.lamp(0xFFFFE27A, 0xFF6A6090)
    private val metal = tones.scenery(0xFF3A3050)
    private val grassLamp = tones.lamp(0xFF2C3618, 0xFF376030)
    private val mail = tones.scenery(0xFF4C7A9C)
    private val mailFlag = tones.scenery(0xFFC84848)

    // The tentacle: coral pink, rosier in the shade, with a paler salmon belly and darker coral suckers.
    private val body = tones.scenery(0xFFA5495D, CLEAR)
    private val bodyLit = tones.scenery(0xFFB9626B, CLEAR)
    private val bodyShade = tones.scenery(0xFF7C2945, CLEAR)
    private val belly = tones.scenery(0xFF9B6056, CLEAR)
    private val sucker = tones.scenery(0xFF83384A, CLEAR)
    private val suckerRim = tones.scenery(0xFF6A2238, CLEAR)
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

    // ---- Outlines ----

    // The poses are drawn on more than one thread.
    private val inks = ConcurrentHashMap<Int, Int>()

    /** The outline of a fill of [argb]: the same colour, much darker, but a dark fill's a little less, never black. */
    private fun ink(argb: Int): Int =
        inks.getOrPut(argb) {
            val weight = (argb shr 16 and 0xFF) + (argb shr 8 and 0xFF) + (argb and 0xFF)
            val darker = if (weight == 0) INK else (MIN_INK / weight).coerceIn(INK, MAX_INK)

            fun channel(shift: Int) = ((argb shr shift and 0xFF) * darker).roundToInt() shl shift
            (0xFF shl 24) or channel(16) or channel(8) or channel(0)
        }

    /**
     * A line round everything drawn in [out], each pixel of it in the darker shade ([ink]) of the darkest fill it
     * touches: cartoon shapes, and the tentacle, are outlined in their own colours.
     */
    private fun outlined(out: Picture) {
        val filled = out.pixels.copyOf()

        fun at(
            x: Int,
            y: Int,
        ) = if (x in 0 until out.width && y in 0 until out.height) filled[y * out.width + x] else 0

        fun weight(argb: Int) = (argb shr 16 and 0xFF) + (argb shr 8 and 0xFF) + (argb and 0xFF)
        for (y in 0 until out.height) {
            for (x in 0 until out.width) {
                if (at(x, y) != 0) continue
                // The darkest fill it touches, but none so dark that its shade would be black: then the lightest.
                var darkest = 0
                var lightest = 0
                for (argb in intArrayOf(at(x - 1, y), at(x + 1, y), at(x, y - 1), at(x, y + 1))) {
                    if (argb == 0) continue
                    if (weight(argb) >= MIN_INKED && (darkest == 0 || weight(argb) < weight(darkest))) darkest = argb
                    if (lightest == 0 || weight(argb) > weight(lightest)) lightest = argb
                }
                if (darkest == 0) darkest = lightest
                if (darkest != 0) out[x, y] = ink(darkest)
            }
        }
    }

    // ---- The ground ----

    /** The knoll: its half width across the village, and how high it bulges in the middle. */
    private val knollHalf = min(width, MAX_VILLAGE) * KNOLL_HALF
    private val knollRise = min(KNOLL_RISE, land * KNOLL_SHARE)

    /**
     * The meadow's first row at column [x]: a big round knoll bulging up in the middle like a little planet's horizon,
     * smoothly round over its whole width; beyond its foot, on a wide screen, gentle waves.
     */
    fun ground(x: Int): Int {
        val d = (x + HALF - width / 2f) / knollHalf
        val bulge = knollRise * (1 - d * d)
        val waves =
            if (abs(d) <= 1) {
                0f
            } else {
                min(GROUND_WAVE, land * WAVE_SHARE) * sin(2 * PI.toFloat() * (abs(d) - 1) * WAVES_PER_HALF)
            }
        return (meadowBase + knollRise * KNOLL_SINK - max(0f, bulge) - waves).roundToInt()
    }

    // ---- The houses ----

    /** The column [at] (0 to 1) across the village: the width, but on a wide screen it keeps together in the middle. */
    private fun across(at: Float): Int = (width / 2f + (at - 0.5f) * min(width, MAX_VILLAGE)).roundToInt()

    /** A house drawn for the meadow: its picture, its top left corner, its chimney's top, its walls' and door's columns. */
    private class House(
        val picture: Picture,
        val x: Int,
        val y: Int,
        val chimneyX: Int,
        val chimneyY: Int,
        val left: Int,
        val right: Int,
        val door: IntRange,
    )

    private val houses: List<House> =
        if (small) {
            listOf(littleHouse())
        } else {
            HOUSES.mapIndexed { i, shape -> house(shape, paints[i]) }
        }

    /**
     * A crooked house of [shape] in [paint]: walls that lean and bulge, a pointed roof whose tip bends over, a bent
     * chimney, windows lit at night and a round-topped door, all outlined in darker shades of their own colours. It
     * stands with its door's sill on the knoll, its walls reaching on down wherever the knoll falls away under them.
     */
    private fun house(
        shape: HouseShape,
        paint: Paint,
    ): House {
        val margin = 2 + abs(shape.lean) + abs(shape.tipLean) + shape.overhang
        val pictureWidth = shape.width + 2 * margin
        // A row over the chimney's cap for its outline.
        val top = shape.chimneyRise + 2
        val wallTop = top + shape.roof
        val middle = pictureWidth / 2f

        // Rows past the walls' own (where they reach on down) are as wide as their foot.
        fun along(row: Int): Float = min(row, shape.walls - 1).toFloat() / max(1, shape.walls - 1)

        fun center(row: Int): Float = middle + shape.lean * (1f - along(row)).pow(LEAN_CURVE)

        fun half(row: Int): Float =
            shape.width / 2f * (1 - TAPER * (1 - along(row))) + shape.bulge * sin(PI.toFloat() * along(row))

        fun column(
            row: Int,
            across: Float,
        ): Int = (center(row) - half(row) + 2 * half(row) * across).roundToInt()

        val doorRow = shape.walls - DOOR_HEIGHT - 1
        val doorX = column(doorRow, shape.door) - DOOR_WIDTH / 2
        val x = across(shape.at) - pictureWidth / 2
        val doorway = x + doorX until x + doorX + DOOR_WIDTH
        val sill = doorway.minOf { ground(it) }
        val lowest = (x + margin - 1..x + margin + shape.width).maxOf { ground(it) }
        val walls = shape.walls + max(0, lowest - sill)
        val out = Picture(pictureWidth, wallTop + walls + 1)

        // The walls: lit on the left, shaded on the right, a darker foot.
        for (row in 0 until walls) {
            val left = (center(row) - half(row)).roundToInt()
            val right = (center(row) + half(row)).roundToInt() - 1
            for (column in left..right) {
                out[column, wallTop + row] =
                    when {
                        row >= shape.walls - 1 || row == 0 -> paint.wallShade
                        column == left -> paint.wallLit
                        column >= right - 1 -> paint.wallShade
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
            for (column in left..right) {
                out[column, top + q] =
                    when {
                        column >= right && right > left -> paint.roofShade
                        column < c -> paint.roofLit
                        else -> paint.roof
                    }
            }
            if (q == shape.roof - 1) {
                out[left, top + q + 1] = paint.roofLit
                out[right, top + q + 1] = paint.roofShade
            }
        }
        // The chimney: up out of a slope, bent this way and that as the shape says, with a wider cap.
        val chimneyFoot = (ridge + (shape.width / 2f) * shape.chimneyAt).roundToInt()
        val chimneyBase = top + (shape.roof * CHIMNEY_ROOF).roundToInt()
        var cx = chimneyFoot
        val wide = shape.width >= WIDE_CHIMNEY
        val chimney = if (wide) 3 else 2
        for (y in chimneyBase downTo if (wide) 3 else 2) {
            val up = chimneyBase - y
            cx = chimneyFoot + shape.chimneyBend.getOrElse(up * shape.chimneyBend.size / max(1, chimneyBase)) { 0 }
            out[cx, y] = paint.wallLit
            if (wide) out[cx + 1, y] = paint.wall
            out[cx + chimney - 1, y] = paint.wallShade
        }
        for (column in cx - 1..cx + chimney) {
            out[column, 1] = paint.roofLit
            if (wide) out[column, 2] = if (column < cx + 2) paint.roof else paint.roofShade
        }
        // A bobble on the tip, or the tip flopping over the way it leans; over the chimney, so it always shows.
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
        // A patch where the plaster has come off and the bricks show.
        shape.bricks?.let { (across, down) ->
            val row = (shape.walls * down).roundToInt()
            val bx = column(row, across)
            BRICKS.forEachIndexed { r, line ->
                line.forEachIndexed { c, char -> if (char == 'b') out[bx + c, wallTop + row + r] = paint.wallShade }
            }
        }
        // Windows, upright in the leaning walls, framed in the wall's own dark.
        shape.windows.forEachIndexed { i, (across, down, kind) ->
            val row = (shape.walls * down).roundToInt()
            val wx = column(row, across) - kind.width / 2
            out.draw(windowPicture(kind, ink(paint.wallShade)), wx, wallTop + row)
            if (i == shape.flowerBox) out.draw(flowerBox, wx - 1, wallTop + row + kind.rows.size - 1)
        }
        // The door, round on top, with a knob.
        for (r in 0 until DOOR_HEIGHT) {
            for (c in 0 until DOOR_WIDTH) {
                if (r == 0 && (c == 0 || c == DOOR_WIDTH - 1)) continue
                out[doorX + c, wallTop + doorRow + r] = if (c == 0) doorLit else door
            }
        }
        out[doorX + DOOR_WIDTH - 2, wallTop + doorRow + DOOR_HEIGHT / 2] = paint.wallLit
        outlined(out)
        // The door's last row on the row above the meadow's rim.
        val y = sill + 1 - wallTop - shape.walls
        return House(out, x, y, x + cx, y + 1, x + margin, x + margin + shape.width, doorway)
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
        val y = (x + 1 until x + out.width - 1).maxOf { ground(it) } - out.height + 1
        return House(out, x, y, x + LITTLE_CHIMNEY, y + 1, x + 1, x + out.width - 1, IntRange.EMPTY)
    }

    /** A box of flowers under a window. */
    private val flowerBox: Picture
        get() =
            picture(
                mapOf('p' to flowerPink, 'f' to flower, 'l' to leafLit, 'w' to woodDark),
                ".plfpl",
                "wwwwww",
            )

    /** A window of [kind] in a [frame]: warm light at night, dark glass with a glint by day. */
    private fun windowPicture(
        kind: WindowKind,
        frame: Int,
    ): Picture {
        val colors = mapOf('o' to frame, 'y' to window, 'g' to windowGlow, 'i' to glint)
        val rows = kind.rows.toMutableList()
        if (!tones.night) rows[1] = rows[1].replaceFirst('y', 'i')
        return picture(colors, *rows.toTypedArray())
    }

    // ---- The sky's own: the low sun and the streaks of cloud ----

    /** The sun's radius, and its middle: low over the far hills, left of the middle, never above half the screen. */
    private val sunRadius = min(SUN_RADIUS, land * SUN_SHARE)
    private val sunGlow = max(1f, sunRadius * GLOW_SHARE)
    private val sunReach = ceil(sunRadius + sunGlow).toInt()
    private val sunX = (width * SUN_AT).roundToInt()
    private val sunY = horizon - (land * SUN_HIGH).roundToInt()

    /** At dusk the low sun with its glow, which the clouds and hills go over; by day and at night none. */
    val sunLooks: List<Picture> =
        if (dusk && sunRadius >= MIN_SUN && sunY - sunReach >= highest) listOf(sun()) else emptyList()

    /**
     * The sun: a flat disc as bright as text allows, its lower part redder, in a soft glow that warms the sky round it,
     * strong close to it and dithered away into the sky further out.
     */
    private fun sun(): Picture {
        val size = 2 * sunReach + 1
        val out = Picture(size, size)
        val top = textSafe(SUN_TOP)
        val low = textSafe(SUN_LOW)
        val glows = HashMap<Int, Int>()
        for (y in 0 until size) {
            val row = sunY - sunReach + y
            for (x in 0 until size) {
                val dx = x - sunReach.toFloat()
                val dy = y - sunReach.toFloat()
                val d = sqrt(dx * dx + dy * dy)
                if (d <= sunRadius) {
                    out[x, y] = if (dy > sunRadius * SUN_LOW_FROM) low else top
                } else if (d <= sunRadius + sunGlow) {
                    val near = (d - sunRadius) / sunGlow < NEAR_GLOW
                    // Further out, every other pixel of it: it fades into the sky.
                    if (!near && tones.dithering && (x + y) % 2 == 1) continue
                    val level = if (near) 1 else 0
                    out[x, y] =
                        glows.getOrPut(row * 2 + level) {
                            tones.glow(SUN_GLOW, row.toFloat() / height, if (near) GLOW_NEAR else GLOW_FAR)
                        }
                }
            }
        }
        return out
    }

    private fun textSafe(argb: Long): Int = tones.glow(argb, 1f, 1f)

    /** A streak of cloud's colours: its top, its middle, the band low in it and its underside. */
    private class CloudTones(
        val top: Int,
        val middle: Int,
        val lower: Int,
        val under: Int,
    )

    /**
     * The clouds' colours on [row], as the sky lights them there: at dusk purple on top, magenta, then pink and orange
     * underneath where the sun lights them from below; at night darker than the sky, a faint light on their tops; by
     * day pale, lit from above.
     */
    private fun cloudTones(row: Int): CloudTones {
        val at = row.toFloat() / height
        return when {
            dusk -> {
                CloudTones(
                    tones.glow(CLOUD_PURPLE, at, DUSK_TOP),
                    tones.glow(CLOUD_MAGENTA, at, DUSK_MIDDLE),
                    tones.glow(CLOUD_PINK, at, DUSK_LOWER),
                    tones.glow(CLOUD_LIT, at, DUSK_UNDER),
                )
            }

            tones.dark -> {
                CloudTones(
                    tones.glow(CLOUD_MOONLIT, at, NIGHT_TOP),
                    tones.glow(CLOUD_DARK, at, NIGHT_MIDDLE),
                    tones.glow(CLOUD_DARK, at, NIGHT_LOWER),
                    tones.glow(CLOUD_DARK, at, NIGHT_UNDER),
                )
            }

            else -> {
                CloudTones(
                    tones.glow(CLOUD_WHITE, at, DAY_TOP),
                    tones.glow(CLOUD_WHITE, at, DAY_MIDDLE),
                    tones.glow(CLOUD_WHITE, at, DAY_LOWER),
                    tones.glow(CLOUD_GREY, at, DAY_UNDER),
                )
            }
        }
    }

    /**
     * Long streaks of cloud low over the horizon, as the cartoons paint a sunset: flat underneath, lumpy on top, a
     * blunt head tapering into a long tail that breaks up into wisps. They come round the width as they drift, and
     * none is dithered, so no seam shows.
     */
    private fun clouds(): Picture {
        val out = Picture(width, height)
        STREAKS.forEachIndexed { i, streak ->
            val thick = max(MIN_THICK, (streak.thick * min(1f, land / FULL_LAND)).roundToInt())
            val base = horizon - (land * streak.high).roundToInt()
            // A small screen has room for every other one.
            if (base - thick - 1 < highest || (small && i % 2 == 0)) return@forEachIndexed
            val colors = cloudTones(base - thick / 2)
            val length = max(MIN_STREAK, (width * streak.length).roundToInt())
            val start = (width * streak.at).roundToInt()
            // Every other streak blows the other way: its head on the right, its tail on the left.
            val toLeft = i % 2 == 1
            for (k in 0 until length) {
                val t = (if (toLeft) length - 1 - k else k) / (length - 1f)
                val head = min(1f, t / HEAD).pow(HEAD_ROUND)
                val tail = (1 - t).pow(TAIL_THIN)
                val lumps = 1 + LUMPS * sin(2 * PI.toFloat() * k / LUMP_WIDTH + i * LUMP_PHASE)
                val tall = (thick * head * tail * lumps + TAIL_KEEP).toInt()
                val x = Math.floorMod(start + k, width)
                val bottom = base + (streak.slant * (k.toFloat() / length - HALF)).roundToInt()
                for (j in 0 until tall) {
                    out[x, bottom - j] =
                        when {
                            j == 0 && tall > 1 -> colors.under
                            j == 1 && tall > 3 -> colors.lower
                            j == tall - 1 && tall > 2 -> colors.top
                            else -> colors.middle
                        }
                }
            }
            // Its tail breaks up into broken wisps.
            val wisp = (length * WISP_SHARE).roundToInt()
            val end = if (toLeft) start else start + length - 1
            val row = base + (streak.slant * (if (toLeft) -HALF else HALF)).roundToInt()
            for (k in 1..wisp) {
                if (k % WISP_GAP == WISP_GAP - 1 || hash(WISP_BREAKS, i.toLong(), k.toLong()) == 0) continue
                out[Math.floorMod(end + if (toLeft) -k else k, width), row] = colors.middle
            }
        }
        return out
    }

    // ---- The layers ----

    /** How high the far and the near hills rise over the horizon: less over a little land, so they stay hills. */
    private val farRise = min(FAR_RISE, min(land / 2, horizon - highest))
    private val nearRise = min(NEAR_RISE, land / 4)

    /** Room over the far hills for the little tower on the highest. */
    private val towerRoom = if (small || horizon - farRise - FAR_HOUSE.size < highest) 0 else FAR_HOUSE.size

    /** Room over the near hills for the trees on their tops. */
    private val treeRoom = if (small) 0 else hillTreeTall.height

    private val villageTop = houses.minOf { it.y }

    /** The rows at the bottom kept quiet, for the app list over them: no flowers, tufts or pebbles. */
    private val quiet = height - (height * QUIET_SHARE).roundToInt()

    /** Where the bush on the left stands, partly off the screen. */
    private val leftBush = (width * LEFT_BUSH_AT).roundToInt()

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

    /** A piece of washing pegged on the line at [x], [y]: its picture blown aside by 0 to [MAX_BLOW] pixels at the hem. */
    private class Washing(
        val blown: List<Picture>,
        val x: Int,
        val y: Int,
    )

    /** Two socks and a shirt on the line. */
    private val washing: List<Washing> =
        line?.let { (a, b) ->
            val sock =
                picture(mapOf('a' to tones.scenery(0xFFF0E8D0), 'A' to tones.scenery(0xFFA89C90)), "aA.", "aA.", "aAA")
            val shirt =
                picture(
                    mapOf('a' to flowerPink, 'A' to tones.scenery(0xFFB0507C)),
                    "aa.aA",
                    "aaaaA",
                    ".aaA.",
                    ".aaA.",
                )
            listOf(sock, shirt, sock).mapIndexed { i, cloth ->
                val x = a + (b - a) * (i + 1) / (LAUNDRY + 1)
                Washing((0..MAX_BLOW).map { blownBy(cloth, it) }, x - cloth.width / 2, lineAt(x) + 1)
            }
        } ?: emptyList()

    /** The washing's pictures, piece by piece, from hanging still to blown furthest. */
    val washingLooks: List<List<Picture>> = washing.map { it.blown }

    /** [cloth] pegged by its top row, its rows further down blown further aside, its hem [by] pixels. */
    private fun blownBy(
        cloth: Picture,
        by: Int,
    ): Picture {
        val out = Picture(cloth.width + by, cloth.height)
        for (row in 0 until cloth.height) {
            val shift = (by * row.toFloat() / max(1, cloth.height - 1)).roundToInt()
            for (column in 0 until cloth.width) out[column + shift, row] = cloth[column, row]
        }
        return out
    }

    override val layers: List<BackdropLayer> =
        listOf(
            clouds().cropped().let { (top, picture) -> BackdropLayer(top, picture, CLOUD_DRIFT) },
            BackdropLayer(horizon - farRise - towerRoom, farHills()),
            BackdropLayer(horizon - nearRise - treeRoom, nearHills()),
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

    /**
     * Round gumdrop hills far away, wide enough that their outlines curve smoothly, hazy, their tops lit (at dusk all
     * along, against the low sun); a little crooked tower on the highest.
     */
    private fun farHills(): Picture {
        val out = Picture(width, height - horizon + farRise + towerRoom)
        val tops = IntArray(width + 1) { towerRoom + farRise - bumps(it, FAR_BUMPS, farRise - 2).roundToInt() }
        for (x in 0 until width) {
            for (y in tops[x] until out.height) out[x, y] = farHill
            // Lit where the hill rises to the right: its left shoulder, facing the light; at dusk its whole rim.
            if (dusk || tops[x + 1] <= tops[x]) out[x, tops[x]] = farHillLit
            if (tops[x + 1] < tops[x] - 1) out[x, tops[x] + 1] = farHillLit
        }
        if (towerRoom > 0) {
            val x = (width * FAR_HOUSE_AT).roundToInt()
            val house = picture(mapOf('h' to farHouse, 'y' to farWindow), *FAR_HOUSE.toTypedArray())
            out.draw(house, x - house.width / 2, tops[x] - house.height + FAR_HOUSE_SINK)
        }
        return out
    }

    /**
     * Rolling hills nearer, in flat bands that follow their tops, each with a narrow dithered seam to the next, a
     * light rim on top and round trees.
     */
    private fun nearHills(): Picture {
        val out = Picture(width, height - horizon + nearRise + treeRoom)
        val tops = IntArray(width) { treeRoom + nearRise - bumps(it, NEAR_BUMPS, nearRise - 1).roundToInt() }
        for (x in 0 until width) {
            for (y in tops[x] until out.height) {
                out[x, y] =
                    banded(hillBands, HILL_BANDS, y - tops[x], x, y, wraps = true)
            }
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
            SLOPE_TREES.forEach { (at, down) ->
                val x = (width * at).roundToInt()
                val y = tops[x.coerceIn(0, width - 1)] + down
                out.draw(slopeTree, x - 1, y - slopeTree.height)
                out.draw(slopeTree, x - 1 - width, y - slopeTree.height)
            }
        }
        return out
    }

    /** The colours of the trees on the hills: lit on the left, a light crown, its shade and the trunk. */
    private val hillTreeColors: Map<Char, Int>
        get() = mapOf('L' to hillBands[0], 'l' to hillBands[2], 'k' to hillBands[3], 't' to hillBands[3])

    /** A tall round tree and a short one on the hilltops; little round ones down the slopes. */
    private val hillTreeTall: Picture
        get() =
            picture(
                hillTreeColors,
                ".LLl.",
                "LLlll",
                "Llllk",
                "Llllk",
                "Lllkk",
                ".lkk.",
                "..t..",
                "..t..",
                ".t...",
            )
    private val hillTreeShort: Picture
        get() =
            picture(
                hillTreeColors,
                ".LLl.",
                "Llllk",
                "Lllkk",
                ".kkk.",
                "..t..",
                "..t..",
            )
    private val slopeTree: Picture
        get() =
            picture(
                hillTreeColors,
                ".Ll.",
                "Lllk",
                "Llkk",
                ".kk.",
                "..t.",
            )

    /** The houses, a curly tree beside them and the laundry line, on the knoll. */
    private fun village(): Picture {
        val out = Picture(width, height - villageTop)
        if (!small) {
            val tree = curlyTree()
            val x = houses[0].left - CURLY_TREE_GAP
            out.draw(tree, x - tree.width / 2, ground(x) + 2 - tree.height - villageTop)
        }
        houses.forEach { out.draw(it.picture, it.x, it.y - villageTop) }
        line?.let { (a, b) -> for (x in a..b) out[x, lineAt(x) - villageTop] = wood }
        return out
    }

    /** A tall thin tree with a round crown and a spiral in it, outlined in its own dark green. */
    private fun curlyTree(): Picture {
        val drawn =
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
        val out = Picture(drawn.width + 2, drawn.height + 1)
        out.draw(drawn, 1, 1)
        outlined(out)
        return out
    }

    /** Where the meadow's picture starts: high enough for the lamp post and the bushes at the edges. */
    private fun meadowTop(): Int =
        (0 until width).minOf { ground(it) } - if (small) BUSH_ROOM_SMALL else max(LAMP_POST.size, BUSH_ROOM)

    /**
     * The knoll: a light rim along its round top, flat bands darkening towards us with narrow dithered seams, a
     * winding path down from the middle house's door, tufts and a few flowers near the houses, a crooked fence, a
     * mailbox, a street lamp, and chunky bushes and a boulder at the edges; its bottom kept quiet.
     */
    private fun meadow(): Picture {
        val top = meadowTop()
        val out = Picture(width, height - top)
        val rows = height - meadowBase
        val edges = MEADOW_BANDS.map { (it * rows).roundToInt() }
        for (x in 0 until width) {
            val edge = ground(x)
            for (y in edge until height) out[x, y - top] = banded(grassBands, edges, y - edge, x, y, wraps = false)
            out[x, edge - top] = grassRim
        }
        if (!small) {
            winding(out, top)
            tufts(out, top)
            edges(out, top)
            fence(out, top)
            lampPost(out, top)
            mailbox(out, top)
        } else if (width >= MIN_BUSH_WIDTH) {
            val little = clump(LITTLE_BUSH, bush, bushLit, bushShade)
            val x = width - little.width / 2
            out.draw(little, x - little.width / 2, ground(x) + 1 - little.height - top)
        }
        return out
    }

    /** The path from the middle house's door down to the bottom, wider and swinging as it comes nearer, darker low down. */
    private fun winding(
        out: Picture,
        top: Int,
    ) {
        val start = (houses[1].door.first + houses[1].door.last) / 2f
        val from = ground(start.roundToInt())
        for (y in from until height) {
            val t = (y - from).toFloat() / max(1, height - from - 1)
            val c = start + PATH_SWING * sin(PI.toFloat() * PATH_TURNS * t) * t
            val half = 1 + (PATH_WIDEN * t * t)
            val left = (c - half).roundToInt()
            val right = (c + half).roundToInt()
            // Lower down it goes over into its shade, so the bottom stays quiet.
            val into = y - quiet
            for (x in left..right) {
                if (y < ground(x)) continue
                val shaded =
                    when {
                        into < 0 -> x == right || (x == left && y % 2 == 0)
                        into >= SEAM_ROWS || !tones.dithering -> true
                        else -> (into + 1f) / (SEAM_ROWS + 1) > threshold(x, y)
                    }
                out[x, y - top] = if (shaded) pathShade else path
            }
            // Now and then a pebble, near the houses.
            if (y < quiet && right - left > 2 && hash(PEBBLES, y.toLong()) == 0) {
                out[left + 1 + hash(right - left - 1, y.toLong(), 1), y - top] = pathShade
            }
        }
    }

    /** Little tufts along the knoll's edge and just under it, and a few flowers; none in front of a door. */
    private fun tufts(
        out: Picture,
        top: Int,
    ) {
        val doors = houses.map { it.door }
        for (x in 0 until width) {
            if (doors.any { x in it || x + 1 in it }) continue
            if (hash(TUFTS, x.toLong()) == 0 && out[x, ground(x) - top] == grassRim) {
                out[x, ground(x) - 1 - top] = tuft
                out[x + 1, ground(x) - 2 - top] = tuft
            }
        }
        repeat(width / TUFT_SPACE) { i ->
            val x = hash(width, i.toLong(), 7)
            val y = ground(x) + 3 + hash(NEAR_ROWS, i.toLong(), 8)
            val band = grassBands.indexOf(out[x, y - top])
            if (y < quiet && band > 0) {
                val blade = grassBands[band - 1]
                out[x, y - top] = blade
                out[x - 1, y - 1 - top] = blade
                out[x + 1, y - 1 - top] = blade
            }
        }
        // Flowers in little clumps of three, yellow and pink, where there is grass for them.
        repeat(width / FLOWER_SPACE) { i ->
            val x = hash(width, i.toLong(), 9)
            val y = ground(x) + 3 + hash(NEAR_ROWS, i.toLong(), 10)
            val spots = listOf(x to y, x + 2 to y, x + 1 to y - 1, x + 1 to y + 1)
            if (y < quiet && spots.all { (a, b) -> out[a, b - top] in grassBands }) {
                val first = if (i % 2 == 0) flower else flowerPink
                val second = if (i % 2 == 0) flowerPink else flower
                out[x, y - top] = first
                out[x + 2, y - top] = first
                out[x + 1, y - 1 - top] = second
                out[x + 1, y + 1 - top] = tuft
            }
        }
    }

    /** A round lump of a bush or a boulder: its middle, from the clump's foot in the middle, and its radius. */
    private class Lump(
        val x: Float,
        val y: Float,
        val r: Float,
    )

    /**
     * A chunky clump of round [lumps], as cartoons draw bushes and boulders: each lump lit on its top left and
     * shaded low on its right, so every one bulges on its own, all of it outlined in a darker [shade] of itself.
     */
    private fun clump(
        lumps: List<Lump>,
        fill: Int,
        lit: Int,
        shade: Int,
    ): Picture {
        val left = floor(lumps.minOf { it.x - it.r }).toInt() - 1
        val right = ceil(lumps.maxOf { it.x + it.r }).toInt() + 1
        val up = floor(lumps.minOf { it.y - it.r }).toInt() - 1
        val out = Picture(right - left + 1, -up + 1)
        for (py in 0 until out.height) {
            for (px in 0 until out.width) {
                val x = px + left + HALF
                val y = py + up + HALF
                // The lump the pixel lies deepest in shades it.
                var best: Lump? = null
                var depth = 0f
                for (lump in lumps) {
                    val inside = lump.r - sqrt((x - lump.x).pow(2) + (y - lump.y).pow(2))
                    if (inside > depth) {
                        depth = inside
                        best = lump
                    }
                }
                val lump = best ?: continue
                val nx = (x - lump.x) / lump.r
                val ny = (y - lump.y) / lump.r
                val light = -nx * LIGHT_X - ny * LIGHT_Y
                out[px, py] =
                    when {
                        light > CLUMP_LIT && depth < lump.r * CLUMP_RIM -> lit
                        light < CLUMP_SHADE -> shade
                        else -> fill
                    }
            }
        }
        outlined(out)
        return out
    }

    /** The bushes and the boulder at the knoll's edges, standing on it with their feet sunk in the grass. */
    private fun edges(
        out: Picture,
        top: Int,
    ) {
        fun footOf(
            picture: Picture,
            x: Int,
        ) = (max(0, x - picture.width / 2)..min(width - 1, x + picture.width / 2)).maxOf { ground(it) } + CLUMP_SINK

        fun place(
            picture: Picture,
            x: Int,
            foot: Int = footOf(picture, x),
        ) = out.draw(picture, x - picture.width / 2, foot - picture.height + 1 - top)
        // On the left a bush at the fence's end; in the corner on the right a boulder, a bush behind it.
        place(clump(LEFT_BUSH, bush, bushLit, bushShade), leftBush)
        val boulder = clump(BOULDER, stone, stoneLit, stoneShade)
        val bx = width - (width * BOULDER_IN).roundToInt()
        val boulderFoot = footOf(boulder, bx)
        place(clump(RIGHT_BUSH, bush, bushLit, bushShade), width - 1, boulderFoot - BEHIND)
        place(boulder, bx, boulderFoot)
        // A crack across the boulder's face.
        val crackY = boulderFoot - boulder.height / 2 - top
        CRACK.forEachIndexed { i, dy -> out[bx - CRACK.size / 2 + i, crackY + dy] = stoneShade }
    }

    /** A crooked fence on the left, from the bush, its posts leaning this way and that, its rails sagging. */
    private fun fence(
        out: Picture,
        top: Int,
    ) {
        val end = houses[0].right - 2
        val posts = (max(leftBush + FENCE_FROM, end - MAX_FENCE) until end step FENCE_GAP).toList()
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

    /** A leaning mailbox by the path, its flag up, on a post sunk in the knoll. */
    private fun mailbox(
        out: Picture,
        top: Int,
    ) {
        val x = across(MAILBOX_AT)
        val box =
            picture(
                mapOf('m' to mail, 'o' to ink(mail), 'f' to mailFlag, 'w' to woodDark),
                *MAILBOX.toTypedArray(),
            )
        out.draw(box, x, ground(x) + MAILBOX_DOWN - box.height - top)
    }

    /**
     * The colour of [bands] [depth] rows down from where they start, the next band beginning at each of [edges]: flat
     * bands, each going over into the next in a seam of [SEAM_ROWS] dithered rows (else straight away). In a layer
     * that [wraps] round the width, the dither's pattern comes round with it.
     */
    private fun banded(
        bands: List<Int>,
        edges: List<Int>,
        depth: Int,
        x: Int,
        y: Int,
        wraps: Boolean,
    ): Int {
        val band = edges.count { depth >= it }
        val next = edges.getOrNull(band) ?: return bands[band]
        val into = depth - (next - SEAM_ROWS)
        if (!tones.dithering || into < 0) return bands[band]
        val column = if (wraps) x * max(1, width / BAYER_SIZE) * BAYER_SIZE / width else x
        return if ((into + 1f) / (SEAM_ROWS + 1) > threshold(column, y)) bands[band + 1] else bands[band]
    }

    /** The ordered dithering's threshold at [x], [y], as the sky has it. */
    private fun threshold(
        x: Int,
        y: Int,
    ): Float = (BAYER[y and 3][x and 3] + 0.5f) / BAYER_CELLS

    // ---- The tentacle ----

    /** The lowest the knoll's rim lies under [x] and the columns round it: the tentacle's foot is hidden all across. */
    private fun under(x: Int): Int = (x - footSpan..x + footSpan).maxOf { ground(it) }

    /** How far to each side of the tentacle's foot the knoll hides it: on a tiny screen less, so it shows at all. */
    private val footSpan = min(FOOT_SPAN, max(1, width / FOOT_SPANS))

    /** How long the tentacle is when all out: shorter where there is less room, never up past half the screen. */
    private val reach =
        (land * REACH_SHARE)
            .roundToInt()
            .coerceIn(MIN_REACH, MAX_REACH)
            .coerceAtMost(((houses.minOf { ground(it.left) } - highest) * (1 - 2 * STRETCH)).toInt() - OVERSHOOT - 2)
            .coerceAtLeast(MIN_ROOM)

    /** Where the tentacle comes up, at column [x], and which way it leans there ([lean], -1 to 1). */
    private class Spot(
        val x: Int,
        val lean: Int,
    )

    /**
     * Out of the ground between the houses, and from behind the boulder beside the last one; never from behind a roof.
     * The first for the still picture.
     */
    private val spots: List<Spot> =
        if (small) {
            listOf(Spot(houses[0].right + 2, -1), Spot(houses[0].left - 2, 1))
        } else {
            listOf(
                Spot((houses[1].right + houses[2].left) / 2, -1),
                Spot((houses[0].right + houses[1].left) / 2, 0),
                Spot(houses[2].right + RIGHT_OF_HOUSE, -1),
            )
        }.map { Spot(it.x.coerceIn(SPOT_MARGIN, width - 1 - SPOT_MARGIN), it.lean) }

    /**
     * A pose: its [lean] in quarters (-8 to 8, right positive), its tip curled [curl] in halves (the sign its side),
     * and its [girth] (-2 stretched long and thin to 2 squashed short and fat).
     */
    private data class Pose(
        val lean: Int,
        val curl: Int,
        val girth: Int,
    )

    /** A pose drawn: its [picture], the column of its foot in it, and how many rows of it stand out of the ground. */
    private class Look(
        val picture: Picture,
        val foot: Int,
        val tall: Int,
    )

    private val drawn = AtomicInteger()

    /** How many of the tentacle's pictures are drawn so far: one for the still picture, more once it moves. */
    val tentacleDrawn: Int get() = drawn.get()

    /** Out of the ground beside the middle house, leaning back towards it with its tip curled over. */
    private val stillLook: Look = drawTentacle(Pose(STILL_LEAN, STILL_CURL, 0))

    /** Every pose of a calm or ([lively]) lively peek, each drawn once, so no step has to draw one. */
    private fun posesOf(lively: Boolean): Map<Pose, Look> {
        val wanted = LinkedHashSet<Pose>()
        spots.map { it.lean }.distinct().forEach { lean ->
            for (along in 0 until shown(lively)) wanted += poseAt(along, lean, lively)
        }
        return wanted.associateWith(::drawTentacle)
    }

    /**
     * The calm and the lively poses: drawn when the world is [prepare]d for them or else the first time the tentacle
     * peeks that way, never for a still world.
     */
    private val calmLooks: Map<Pose, Look> by lazy { posesOf(false) }
    private val livelyLooks: Map<Pose, Look> by lazy { posesOf(true) }

    override fun prepare(motion: BackdropMotion) {
        when (motion) {
            BackdropMotion.Still -> Unit
            BackdropMotion.Calm -> calmLooks
            BackdropMotion.Lively -> livelyLooks
        }
    }

    /** The tentacle's pictures, every pose of it, still, calm and lively. */
    val tentacleLooks: List<Picture> by lazy {
        (listOf(stillLook) + calmLooks.values + livelyLooks.values).map { it.picture }
    }

    /**
     * The tentacle in [pose], drawn along a curved spine from its root to its tip: thick at the foot, thin at the
     * tip, coral on its back, lit on the left, with a paler belly and darker suckers on the side its tip curls to, all
     * outlined in a darker coral. Stretched it is longer and thinner, squashed shorter and fatter. Discs along the
     * spine stamp it out; each pixel takes its shade from the one it is deepest in.
     */
    private fun drawTentacle(pose: Pose): Look {
        drawn.incrementAndGet()
        val girth = 1 + pose.girth * (if (pose.girth < 0) STRETCH else SQUASH)
        val length = reach / girth
        val total = length + ROOT
        val samples = max(2, (total * SAMPLES_PER_ROW).roundToInt())
        val lean = pose.lean / QUARTERS
        val bend = lean * LEAN_BEND
        val sway = lean * LEAN_SWAY
        val curl = pose.curl / HALVES * CURL_TURN
        val xs = FloatArray(samples + 1)
        val ys = FloatArray(samples + 1)
        val dx = FloatArray(samples + 1)
        val dy = FloatArray(samples + 1)
        val rs = FloatArray(samples + 1)
        var x = 0f
        var y = 0f
        var angle = 0f
        val footRadius = (reach * FOOT_SHARE).coerceIn(MIN_FOOT, MAX_FOOT) * girth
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
            x += dx[i] * total / samples
            y += dy[i] * total / samples
        }
        // The picture round it, a pixel to spare for the outline; its bottom is the root's.
        val left = floor((0..samples).minOf { xs[it] - rs[it] }).toInt() - 1
        val right = ceil((0..samples).maxOf { xs[it] + rs[it] }).toInt() + 1
        val up = floor((0..samples).minOf { ys[it] - rs[it] }).toInt() - 1
        val out = Picture(right - left + 1, -up)
        // Stamp the discs: each pixel keeps the sample it lies deepest inside.
        val deepest = FloatArray(out.width * out.height)
        val owner = IntArray(out.width * out.height) { -1 }
        for (i in 0..samples) {
            val r = rs[i]
            val cx = xs[i] - left
            val cy = ys[i] - up
            for (py in max(0, floor(cy - r).toInt())..min(out.height - 1, ceil(cy + r).toInt())) {
                for (px in max(0, floor(cx - r).toInt())..min(out.width - 1, ceil(cx + r).toInt())) {
                    val ox = px + HALF - cx
                    val oy = py + HALF - cy
                    val depth = sqrt(ox * ox + oy * oy) - r
                    val p = py * out.width + px
                    if (depth < deepest[p]) {
                        deepest[p] = depth
                        owner[p] = i
                    }
                }
            }
        }
        // The inner side of its curl: to the left (-1) as it curls left, else to the right.
        val bellySide = if (pose.curl < 0 || (pose.curl == 0 && pose.lean < 0)) -1 else 1
        for (p in owner.indices) {
            val i = owner[p]
            if (i < 0) continue
            val nx = (p % out.width + HALF - (xs[i] - left)) / max(rs[i], MIN_NORMAL)
            val ny = (p / out.width + HALF - (ys[i] - up)) / max(rs[i], MIN_NORMAL)
            val side = (dx[i] * ny - dy[i] * nx) * bellySide
            val light = -nx * LIGHT_X - ny * LIGHT_Y
            out.pixels[p] =
                when {
                    side > BELLY -> belly
                    light > HIGHLIGHT -> bodyLit
                    light < SHADE -> bodyShade
                    else -> body
                }
        }
        // Suckers down the belly, one every few rows while there is room: a darker dot with a darker lip under it.
        var i = ROOT * SAMPLES_PER_ROW
        while (i <= samples * SUCKERS_TO) {
            if (rs[i] >= MIN_SUCKER) {
                val nx = -dy[i] * bellySide
                val ny = dx[i] * bellySide
                val into = rs[i] * SUCKER_AT
                val sx = (xs[i] - left + nx * into).toInt()
                val sy = (ys[i] - up + ny * into).toInt()
                out[sx, sy] = sucker
                out[sx, sy + 1] = suckerRim
                if (rs[i] >= BIG_SUCKER) {
                    val inwards = sx + if (nx > 0) -1 else 1
                    out[inwards, sy] = sucker
                    out[inwards, sy + 1] = suckerRim
                }
            }
            i += SUCKER_SPACING * SAMPLES_PER_ROW
        }
        outlined(out)
        return Look(out, -left, length.roundToInt())
    }

    /** How long a peek lasts, and how long one comes after the last: calm, it is rarer. */
    private fun shown(lively: Boolean): Int = if (lively) LIVELY_SHOWN else CALM_SHOWN

    private fun period(lively: Boolean): Int = if (lively) LIVELY_PERIOD else CALM_PERIOD

    /** How many steps it takes to come up: lively, it shoots up quicker. */
    private fun rise(lively: Boolean): Int = if (lively) LIVELY_RISE else CALM_RISE

    /** A lean (-2 to 2) and a curl (in turns of [CURL_TURN], the sign its side) on the way to a pose. */
    private class Aim(
        val lean: Float,
        val curl: Float,
    ) {
        /** This, [t] (0 to 1) of the way to [other]. */
        fun towards(
            other: Aim,
            t: Float,
        ) = Aim(lean + (other.lean - lean) * t, curl + (other.curl - curl) * t)
    }

    /**
     * The tentacle's pose [along] a peek from a spot leaning [lean]: up nearly straight, then a look one way and
     * another (lively, every other look a wave of its tip), each turning smoothly into the next, and back down. Its
     * tip curls to its spot's side all the while, so its suckers stay on one side.
     */
    private fun poseAt(
        along: Int,
        lean: Int,
        lively: Boolean,
    ): Pose {
        val side = if (lean < 0) -1 else 1
        val rest = Aim(lean * REST_LEAN, side * REST_CURL)

        fun look(k: Int): Aim {
            if (lively && k % 2 == 1) {
                val wave = sin(2 * PI.toFloat() * along / WAVE_PERIOD)
                return Aim(side.toFloat(), side * (WAVE_CURL + WAVE_SWING * wave))
            }
            val index = if (lively) k / 2 else k
            return Aim((lean + LOOK[index % LOOK.size]).coerceIn(-2, 2).toFloat(), side * LOOK_CURL)
        }
        val held = along - rise(lively)
        var aim =
            if (held < 0) {
                rest
            } else {
                val k = held / LOOK_STEPS
                val from = if (k == 0) rest else look(k - 1)
                from.towards(look(k), ease((held % LOOK_STEPS + 1f) / TURN_STEPS))
            }
        val sinking = along - (shown(lively) - SINK)
        if (sinking >= 0) aim = aim.towards(rest, ease((sinking + 1f) / SINK))
        return Pose((aim.lean * QUARTERS).roundToInt(), (aim.curl * HALVES).roundToInt(), girthAt(along, lively))
    }

    /**
     * How stretched (below 0) or squashed (above) the tentacle is [along] a peek: it shoots up stretched thin, lands
     * squashed, crouches before it ducks away and stretches again going down. Lively, all of it more so, and it
     * bounces while it is out.
     */
    private fun girthAt(
        along: Int,
        lively: Boolean,
    ): Int {
        val entry = if (lively) LIVELY_ENTRY else CALM_ENTRY
        val exit = if (lively) LIVELY_EXIT else CALM_EXIT
        val left = shown(lively) - 1 - along
        return when {
            along < entry.size -> entry[along]
            left < exit.size -> exit[left]
            lively -> BOUNCE_GIRTH[(along - entry.size) / BOB_STEPS % BOUNCE_GIRTH.size]
            else -> 0
        }
    }

    /** [t] (clamped to 0 to 1) eased in and out. */
    private fun ease(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3 - 2 * c)
    }

    /** How much of a [tall] tentacle is out [along] a peek, in rows: up with a little bounce, a bob now and then, down. */
    private fun outAt(
        along: Int,
        tall: Int,
        lively: Boolean,
    ): Int {
        val shown = shown(lively)
        val rise = rise(lively)
        return when {
            along < rise -> {
                val t = (along + HALF) / rise - 1
                val bounce = if (lively) LIVELY_BOUNCE else CALM_BOUNCE
                // Eased out with an overshoot: up, a little too far, and back; never so far its root shows.
                min(tall + OVERSHOOT, (tall * (1 + (bounce + 1) * t * t * t + bounce * t * t)).roundToInt())
            }

            along >= shown - SINK -> {
                val t = (shown - along).toFloat() / SINK
                (tall * t * t).roundToInt()
            }

            else -> {
                tall + if (!lively && (along - rise) / BOB_STEPS % 2 == 1) 1 else 0
            }
        }.coerceAtLeast(0)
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
        if (order[0] == shuffled(round - 1).last()) {
            order[0] = order[1].also { order[1] = order[0] }
        }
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

    /** The tentacle's moment in a cycle: rising with a little bounce, looking about, (lively) waving, sinking. */
    private fun peeking(
        step: Long,
        lively: Boolean,
    ): PlacedPicture? {
        val period = period(lively)
        val along = (step % period).toInt()
        if (along >= shown(lively)) return null
        val spot = spotOf(step / period)
        val look = (if (lively) livelyLooks else calmLooks).getValue(poseAt(along, spot.lean, lively))
        return placed(look, spot.x, outAt(along, look.tall, lively))
    }

    /** [look] with its foot at column [x], [out] rows of it above the ground there; the rest hidden behind the knoll. */
    private fun placed(
        look: Look,
        x: Int,
        out: Int,
    ) = PlacedPicture(look.picture, x - look.foot, under(x) + ROOT + look.tall - out - look.picture.height + 1, HILLS)

    /** How far the breeze blows the washing at [step], piece [i] a beat after the last: gently, or (lively) more. */
    private fun blow(
        step: Long,
        i: Int,
        lively: Boolean,
    ): Int {
        val period = if (lively) LIVELY_BREEZE else CALM_BREEZE
        val wave = sin(2 * PI * (step + i * BREEZE_LAG) / period).toFloat()
        val blow = if (lively) 1 + LIVELY_GUST * wave else HALF + CALM_GUST * wave
        return blow.roundToInt().coerceIn(0, MAX_BLOW)
    }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            sunLooks.forEach { add(PlacedPicture(it, sunX - sunReach, sunY - sunReach, BackdropLayer.BEFORE_ALL)) }
            val lively = motion == BackdropMotion.Lively
            // Still, the toilet takes the tentacle's place while it is there; else it stands in front of it.
            val toilet = surpriseAt(step, surprise, lively, SURPRISE_PERIOD, SURPRISE_SEED).age(TOILET, step)
            if (motion == BackdropMotion.Still) {
                // The world's picture: the tentacle all out of the ground beside the middle house, curled over.
                if (toilet < 0) add(placed(stillLook, spots[0].x, stillLook.tall))
                washing.forEach { add(PlacedPicture(it.blown[0], it.x, it.y, VILLAGE)) }
                toilet(toilet)
                return@buildList
            }
            peeking(step, lively)?.let(::add)
            washing.forEachIndexed { i, piece ->
                add(PlacedPicture(piece.blown[blow(step, i, lively)], piece.x, piece.y, VILLAGE))
            }
            if (lively) smoke(step)
            toilet(toilet)
        }

    // ---- The surprise (#332) ----

    /** The toilet's surprise, not on small screens: a portable toilet pops in where the tentacle peeks, and out. */
    override val surprises: Int get() = if (small) 0 else 1

    override fun surpriseSteps(index: Int): Int = TOILET_STEPS

    /** [argb] in the world's light; on a dark night lifted a little towards [moon], so it reads against the dusk. */
    private fun moonlit(
        argb: Long,
        moon: Long,
    ): Int =
        if (tones.dark) {
            SkySprites.textSafe(SkySprites.mix(Color(tones.scenery(argb, CLEAR)), Color(moon), NIGHT_LIFT)).toArgb()
        } else {
            tones.scenery(argb, CLEAR)
        }

    private val toiletBlue = moonlit(0xFF3C74B4, 0xFF7A9CD0)
    private val toiletLit = moonlit(0xFF5A94CC, 0xFFA8C4EC)
    private val toiletShade = moonlit(0xFF2A5690, 0xFF5A76A8)
    private val toiletDoor = moonlit(0xFF34689E, 0xFF6A8CC0)
    private val toiletRoof = moonlit(0xFFC8D0DC, 0xFFDCE4F4)
    private val toiletRoofShade = moonlit(0xFF98A4B8, 0xFFB4C0D8)
    private val toiletVent = tones.scenery(0xFF1C2E4A, CLEAR)
    private val toiletHandle = tones.scenery(0xFFE0C060, CLEAR)
    private val flashCore = textSafe(0xFFFFFCE8)
    private val flashRing = textSafe(0xFFFFE08A)
    private val boltColor = textSafe(0xFFE8F0FF)

    /**
     * A portable toilet, our own cartoon one: a tall blue box with a pale domed roof, a vent pipe, a door with vent
     * slits and a handle, lit on the left and outlined in darker shades of its own colours, leaning a little.
     */
    val toiletLook: Picture =
        run {
            val body =
                picture(
                    mapOf(
                        'R' to toiletRoof,
                        'r' to toiletRoofShade,
                        'B' to toiletLit,
                        'b' to toiletBlue,
                        'd' to toiletShade,
                        'D' to toiletDoor,
                        'v' to toiletVent,
                        'h' to toiletHandle,
                    ),
                    *TOILET_ROWS.toTypedArray(),
                )
            Picture(body.width + 2, body.height + 2).also {
                it.draw(body, 1, 1)
                outlined(it)
            }
        }

    /** The flash it comes and goes in: a small burst, a big one with rays. */
    val toiletFlashLooks: List<Picture> =
        FLASHES.map { rows -> picture(mapOf('w' to flashCore, 'y' to flashRing), *rows.toTypedArray()) }

    /** The lightning that strikes as it comes and goes: a jagged bolt down onto it, two pixels thick here and there. */
    val toiletBolt: Picture =
        Picture(BOLT_WIDE, BOLT_ROWS).also { out ->
            var x = BOLT_WIDE / 2
            for (y in 0 until BOLT_ROWS) {
                out[x, y] = boltColor
                if (y % BOLT_RUN == BOLT_RUN - 1) {
                    val jog = if (y / BOLT_RUN % 2 == 0) 1 else -1
                    x = (x + jog * 2).coerceIn(0, BOLT_WIDE - 1)
                    out[x - jog, y] = boltColor
                    out[x, y] = boltColor
                }
            }
        }

    /** Where the toilet stands: on the knoll's rim at the tentacle's first spot, among the houses, over the quiet. */
    private val toiletX = spots[0].x - toiletLook.width / 2
    private val toiletY =
        min(
            quiet - toiletLook.height,
            (toiletX until toiletX + toiletLook.width).maxOf { ground(it) } + TOILET_SINK - toiletLook.height + 1,
        )

    /**
     * The toilet [t] steps after its surprise began, if it did: lightning strikes and it pops in with a flash, stands a
     * while, crackling now and then, then with another strike and flash it is gone, leaving a puff of smoke.
     */
    private fun MutableList<PlacedPicture>.toilet(t: Long) {
        if (t !in 0 until TOILET_STEPS) return
        val middle = toiletX + toiletLook.width / 2
        val flash = { look: Picture ->
            PlacedPicture(look, middle - look.width / 2, toiletY + toiletLook.height / 2 - look.height / 2, KNOLL)
        }
        val bolt = PlacedPicture(toiletBolt, middle - BOLT_WIDE / 2, toiletY - BOLT_ROWS + 1, KNOLL)
        val leaving = TOILET_STEPS - LEAVE_STEPS
        val there = t in ARRIVE until leaving + LEAVE_GONE
        if (there) add(PlacedPicture(toiletLook, toiletX, toiletY, KNOLL))
        when {
            t < ARRIVE + FLASH_STEPS || t in leaving until leaving + FLASH_STEPS + ARRIVE -> {
                val since = if (t < leaving) t else t - leaving
                if (since < ARRIVE + 1) add(bolt)
                val look = if (since in ARRIVE - 1..ARRIVE + 1) 1 else 0
                add(flash(toiletFlashLooks[look]))
            }

            t >= leaving + FLASH_STEPS + ARRIVE -> {
                val age = (t - leaving - FLASH_STEPS - ARRIVE).toInt()
                val left = TOILET_STEPS - leaving - FLASH_STEPS - ARRIVE
                val puff = smokeLooks[min(smokeLooks.size - 1, age * smokeLooks.size / left)]
                add(PlacedPicture(puff, middle - puff.width / 2, toiletY + toiletLook.height / 2 - age / 2, KNOLL))
            }

            (t / CRACKLE_STEPS) % CRACKLE_EVERY == 0L -> {
                // Now and then a crackle of the lightning still on it, at one side or the other.
                val side = if ((t / CRACKLE_STEPS / CRACKLE_EVERY) % 2 == 0L) -1 else toiletLook.width - 2
                add(PlacedPicture(toiletFlashLooks[0], toiletX + side - 2, toiletY + CRACKLE_DOWN, KNOLL))
            }
        }
    }

    /** A puff of smoke as it grows, round and lit on top, then thins out and breaks up. */
    val smokeLooks: List<Picture> =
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
                val picture = smokeLooks[age * smokeLooks.size / PUFF_LIFE]
                val sway = if (age / PUFF_SWAY % 2 == 1) 1 else 0
                val x = house.chimneyX + 1 + age / PUFF_DRIFT + sway - picture.width / 2
                val y = max(highest, house.chimneyY - picture.height - age / PUFF_CLIMB)
                add(PlacedPicture(picture, x, y, VILLAGE))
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

    /**
     * A streak of cloud: where it starts across the width, how far above the horizon its underside lies (in parts of
     * the land's height), how long it is (in parts of the width), how thick in the middle, and how far it slants down
     * to the right.
     */
    private class Streak(
        val at: Float,
        val high: Float,
        val length: Float,
        val thick: Int,
        val slant: Float,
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
     * [lean] and its roof's tip by [tipLean], its walls bulging by [bulge]; its chimney [chimneyRise] above the roof,
     * out of the roof at [chimneyAt] (-1 its left eave, 1 its right) and bent by [chimneyBend], bottom to top; windows
     * at fractions across and down the wall, the one at index [flowerBox] with flowers under it; the door at [door];
     * a [bobble] on its tip, else the tip flops over; a patch of [bricks] showing at fractions across and down.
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
        val chimneyAt: Float,
        val chimneyBend: List<Int>,
        val windows: List<Triple<Float, Float, WindowKind>>,
        val door: Float,
        val bobble: Boolean = false,
        val flowerBox: Int = -1,
        val bricks: Pair<Float, Float>? = null,
    )

    private companion object {
        const val LAND_SHARE = 0.24f
        const val HALF = 0.5f

        /** The widest the village spreads, and its fence. */
        const val MAX_VILLAGE = 180
        const val MAX_FENCE = 36
        const val MIN_LAND = 14
        const val SMALL_WIDTH = 70
        const val SMALL_LAND = 40
        const val MEADOW_SHARE = 0.38f
        const val MIN_MEADOW = 5

        /** The knoll: a bit wider than the village, as high as this, its foot this far (of its height) below the meadow. */
        const val KNOLL_HALF = 0.6f
        const val KNOLL_RISE = 16f
        const val KNOLL_SHARE = 0.22f
        const val KNOLL_SINK = 0.25f
        const val WAVE_SHARE = 0.017f
        const val GROUND_WAVE = 1.2f
        const val WAVES_PER_HALF = 1.5f

        /** Everything is outlined in its own colour this much darker. */
        const val INK = 0.62f

        /** No haze on the tentacle: it is the one bold thing in the village. */
        const val CLEAR = 0f

        /** The least an outline's channels add up to, so it is never black, and the least it darkens a dark fill. */
        const val MIN_INK = 80f
        const val MAX_INK = 0.85f

        /** The darkest fill (its channels summed) whose shade outlines it; darker ones take a lighter fill's. */
        const val MIN_INKED = 170

        /** The low sun: its radius, as big as a share of the land allows, how far across and how high over it. */
        const val SUN_RADIUS = 12f
        const val SUN_SHARE = 0.17f
        const val MIN_SUN = 3.5f
        const val SUN_AT = 0.37f
        const val SUN_HIGH = 0.64f

        /** Its lower part, from this far down from its middle, is redder; its glow, and how strong near it and further. */
        const val SUN_LOW_FROM = 0.3f
        const val GLOW_SHARE = 0.4f
        const val NEAR_GLOW = 0.45f
        const val GLOW_NEAR = 0.45f
        const val GLOW_FAR = 0.25f
        const val SUN_TOP = 0xFFFF9848L
        const val SUN_LOW = 0xFFFF6440L
        const val SUN_GLOW = 0xFFFFA050L

        /** The clouds' colours: how much of each is mixed into the sky they lie on, at dusk, at night and by day. */
        const val CLOUD_PURPLE = 0xFF26143EL
        const val CLOUD_MAGENTA = 0xFF5A2068L
        const val CLOUD_PINK = 0xFFC8508AL
        const val CLOUD_LIT = 0xFFFFA048L
        const val CLOUD_MOONLIT = 0xFF98A4D8L
        const val CLOUD_DARK = 0xFF0A0A1CL
        const val CLOUD_WHITE = 0xFFF4F6FFL
        const val CLOUD_GREY = 0xFF5A72A0L
        const val DUSK_TOP = 0.55f
        const val DUSK_MIDDLE = 0.5f
        const val DUSK_LOWER = 0.6f
        const val DUSK_UNDER = 0.85f
        const val NIGHT_TOP = 0.15f
        const val NIGHT_MIDDLE = 0.3f
        const val NIGHT_LOWER = 0.36f
        const val NIGHT_UNDER = 0.42f
        const val DAY_TOP = 0.35f
        const val DAY_MIDDLE = 0.22f
        const val DAY_LOWER = 0.16f
        const val DAY_UNDER = 0.3f

        /**
         * The streaks are this thick only over this much land, and at least this thick; how long and round their head
         * is, how thin their tail, how lumpy their top, how much of their tail breaks up into wisps.
         */
        const val FULL_LAND = 60f
        const val MIN_THICK = 2
        const val MIN_STREAK = 6
        const val HEAD = 0.12f
        const val HEAD_ROUND = 0.5f
        const val TAIL_THIN = 0.7f
        const val TAIL_KEEP = 0.6f
        const val LUMPS = 0.22f
        const val LUMP_WIDTH = 11f
        const val LUMP_PHASE = 1.7f
        const val WISP_SHARE = 0.25f
        const val WISP_GAP = 5
        const val WISP_BREAKS = 4
        val STREAKS =
            listOf(
                Streak(at = 0.56f, high = 1f, length = 0.34f, thick = 2, slant = 0f),
                Streak(at = 0.02f, high = 0.86f, length = 0.5f, thick = 5, slant = -1f),
                Streak(at = 0.47f, high = 0.72f, length = 0.56f, thick = 7, slant = 1f),
                Streak(at = 0.1f, high = 0.56f, length = 0.5f, thick = 6, slant = 0f),
                Streak(at = 0.6f, high = 0.44f, length = 0.48f, thick = 5, slant = 1f),
            )
        const val CLOUD_DRIFT = 28

        const val FAR_RISE = 30
        const val NEAR_RISE = 16
        const val SEAM_ROWS = 2

        /** How far down the near hills' bands begin: thin near the top, as the light catches them. */
        val HILL_BANDS = listOf(3, 9, 18)
        const val BAYER_SIZE = 4
        const val BAYER_CELLS = 16f
        val BAYER = Dither.bayerMatrix(BAYER_SIZE)

        val FAR_BUMPS =
            listOf(
                Bump(0.07f, 0.2f, 0.6f, 2f),
                Bump(0.3f, 0.2f, 1f, 2f),
                Bump(0.5f, 0.17f, 0.55f, 2f),
                Bump(0.71f, 0.18f, 0.8f, 2f),
                Bump(0.92f, 0.17f, 0.5f, 2f),
            )
        val NEAR_BUMPS =
            listOf(
                Bump(0.15f, 0.3f, 0.9f, 2f),
                Bump(0.55f, 0.28f, 0.6f, 2.2f),
                Bump(0.85f, 0.25f, 1f, 1.8f),
            )
        const val FAR_HOUSE_AT = 0.3f

        /** How deep the far tower stands in its hill. */
        const val FAR_HOUSE_SINK = 2
        val FAR_HOUSE =
            listOf(
                "h.....",
                ".h....",
                ".hh...",
                ".hhh..",
                "hhhhhh",
                ".hhhh.",
                ".hyhh.",
                ".hhhh.",
                ".hhhh.",
            )
        val HILL_TREES = listOf(0.05f, 0.11f, 0.38f, 0.62f, 0.67f, 0.93f)

        /** Trees further down the near hills: across the width, and rows below the hilltop. */
        val SLOPE_TREES = listOf(0.21f to 9, 0.245f to 10, 0.47f to 8, 0.79f to 10, 0.83f to 9, 0.98f to 10)
        const val HILL_TREE_DROP = 4

        const val LEAN_CURVE = 1.5f
        const val TAPER = 0.12f
        const val ROOF_CONCAVE = 1.5f
        const val TIP_CURVE = 2.2f

        /** A house this wide or wider has a chimney three pixels wide with a deep cap. */
        const val WIDE_CHIMNEY = 12
        val BRICKS = listOf("bb.b", ".b.bb", "bb.b")
        const val CHIMNEY_ROOF = 0.55f
        const val DOOR_WIDTH = 4
        const val DOOR_HEIGHT = 6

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
                    chimneyRise = 9,
                    chimneyAt = 0.45f,
                    chimneyBend = listOf(0, 0, 1, 2, 2, 1, 0, -1, -1),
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
                    chimneyRise = 6,
                    chimneyAt = -0.5f,
                    chimneyBend = listOf(0, 0, -1, -1, -2, -1),
                    windows =
                        listOf(
                            Triple(0.2f, 0.06f, WindowKind.Round),
                            Triple(0.8f, 0.34f, WindowKind.Square),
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
                    chimneyRise = 8,
                    chimneyAt = 0.45f,
                    chimneyBend = listOf(0, 0, 1, 1, 2, 1, 1, 0, 0),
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

        /** The curly tree stands this far left of the first house's walls. */
        const val CURLY_TREE_GAP = 8

        const val LAUNDRY_MIN = 8

        /** The pieces of washing on the line. */
        const val LAUNDRY = 3
        const val LAUNDRY_HEIGHT = 13
        const val LAUNDRY_SAG = 2

        /** The most the breeze blows a hem aside, and how long one sway of it takes, calm and lively. */
        const val MAX_BLOW = 2
        const val CALM_BREEZE = 56
        const val LIVELY_BREEZE = 24
        const val BREEZE_LAG = 5
        const val CALM_GUST = 0.7f
        const val LIVELY_GUST = 1.2f

        const val PATH_SWING = 9f
        const val PATH_TURNS = 1.2f
        const val PATH_WIDEN = 6f
        const val TUFTS = 7

        /** The bottom of the screen kept quiet, in parts of its height. */
        const val QUIET_SHARE = 0.12f

        /** How far under the meadow's rim the tufts and flowers grow. */
        const val NEAR_ROWS = 7

        /** How far down the meadow's bands begin, in parts of the meadow's height. */
        val MEADOW_BANDS = listOf(0.2f, 0.45f, 0.75f)

        /** The bushes and the boulder: their lumps, where they stand, how deep in the grass; their light and shade. */
        val LEFT_BUSH = listOf(Lump(-4f, -4f, 4.5f), Lump(2f, -6f, 5.5f), Lump(7f, -3.5f, 4f))
        val RIGHT_BUSH = listOf(Lump(-5f, -4f, 4.5f), Lump(1f, -7f, 6f), Lump(6f, -4f, 4.5f), Lump(-1f, -2.5f, 3f))
        val BOULDER = listOf(Lump(-3f, -4f, 4.5f), Lump(2.5f, -5f, 5f), Lump(5f, -2.5f, 3f))
        val LITTLE_BUSH = listOf(Lump(-1.5f, -2f, 2f), Lump(1.5f, -2.5f, 2.5f))
        val CRACK = listOf(0, 0, 1, 1, 2)
        const val LEFT_BUSH_AT = 0.03f

        /** How far behind the boulder the bush in the corner stands. */
        const val BEHIND = 3
        const val BOULDER_IN = 0.075f
        const val CLUMP_SINK = 2
        const val CLUMP_LIT = 0.35f
        const val CLUMP_RIM = 0.45f
        const val CLUMP_SHADE = -0.35f
        const val BUSH_ROOM = 16
        const val BUSH_ROOM_SMALL = 5
        const val MIN_BUSH_WIDTH = 30

        const val TUFT_SPACE = 8
        const val FLOWER_SPACE = 20
        const val PEBBLES = 4
        const val FENCE_FROM = 7
        const val FENCE_GAP = 5
        const val FENCE_POST = 7
        val RAILS = listOf(2, 5)
        const val FENCE_DOWN = 4
        const val LAMP_AT = 0.61f
        const val LAMP_DOWN = 9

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
        const val MAILBOX_DOWN = 7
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

        /** Rows of the tentacle under the meadow when it is all out: its root never shows. */
        const val ROOT = 5

        /** The tentacle's shortest, on the tiniest screen; its foot is hidden within a sixteenth of the width. */
        const val MIN_ROOM = 3
        const val FOOT_SPANS = 16

        /** The most it rises past all out as it bounces up: less than [ROOT], so its root stays under. */
        const val OVERSHOOT = 3

        /** Columns each side of its spot that its foot may cover. */
        const val FOOT_SPAN = 6
        const val SAMPLES_PER_ROW = 3
        const val QUARTERS = 4f
        const val HALVES = 2f
        const val LEAN_BEND = -0.2f
        const val LEAN_SWAY = 0.55f
        const val CURL_TURN = 1.9f
        const val CURL_FROM = 0.5f
        const val FOOT_SHARE = 0.14f
        const val MIN_FOOT = 1.6f
        const val MAX_FOOT = 5.5f
        const val TIP_RADIUS = 0.5f
        const val TAPER_POWER = 0.6f
        const val MIN_NORMAL = 0.5f
        const val LIGHT_X = 0.7f
        const val LIGHT_Y = 0.7f
        const val HIGHLIGHT = 0.55f
        const val SHADE = -0.35f
        const val BELLY = 0.15f
        const val MIN_SUCKER = 1.6f
        const val BIG_SUCKER = 3.5f
        const val SUCKER_AT = 0.55f
        const val SUCKER_SPACING = 3
        const val SUCKERS_TO = 0.8f
        const val REACH_SHARE = 0.6f
        const val MIN_REACH = 9
        const val MAX_REACH = 40

        /** How much thinner and longer a step of stretch makes it, and how much fatter and shorter one of squash. */
        const val STRETCH = 0.14f
        const val SQUASH = 0.12f

        /** Where it may come up beside the last house, in columns from its walls. */
        const val RIGHT_OF_HOUSE = 5
        const val SPOT_MARGIN = 2

        /** With fewer spots than this they simply take turns. */
        const val MIN_SHUFFLED = 3
        const val STILL_LEAN = -3
        const val STILL_CURL = -5

        /** How long a peek lasts, and how often one comes: calm, it is out about a sixth of the time. */
        const val CALM_SHOWN = 110
        const val CALM_PERIOD = 720
        const val LIVELY_SHOWN = 140
        const val LIVELY_PERIOD = 380
        const val CALM_RISE = 14
        const val LIVELY_RISE = 10
        const val SINK = 8

        /** How far it overshoots as it comes up, calm and lively. */
        const val CALM_BOUNCE = 1.2f
        const val LIVELY_BOUNCE = 1.6f
        const val BOB_STEPS = 7
        const val LOOK_STEPS = 16

        /** Its girth as it comes up, step by step, and as it goes down, from its last step back. */
        val CALM_ENTRY = listOf(-1, -1, -1, -1, -1, -1, -1, -1, -1, 0, 1, 1, 1, 1, 0)
        val LIVELY_ENTRY = listOf(-2, -2, -2, -2, -2, -1, 0, 1, 2, 2, 2, 1, 0)
        val CALM_EXIT = listOf(-1, -1, -1, -1, -1, -1, -1, 0, 1, 1, 1, 1, 0)
        val LIVELY_EXIT = listOf(-2, -2, -2, -2, -2, -2, -1, 0, 1, 2, 2, 2, 1, 0)

        /** Lively, its girth bob by bob: a little squash and stretch as it bounces. */
        val BOUNCE_GIRTH = listOf(0, 1, 0, -1)

        /** How many steps a look takes to turn into the next. */
        const val TURN_STEPS = 7
        val LOOK = listOf(0, 1, 0, -1)

        /** Its lean coming up and going down, in parts of its spot's; its curl then, while looking, and waving. */
        const val REST_LEAN = 0.5f
        const val REST_CURL = 1f
        const val LOOK_CURL = 2f
        const val WAVE_CURL = 2f
        const val WAVE_SWING = 1f
        const val WAVE_PERIOD = 12

        const val PUFF_EVERY = 14
        const val PUFF_LIFE = 45
        const val PUFF_OFFSET = 7
        const val PUFF_DRIFT = 7
        const val PUFF_CLIMB = 3
        const val PUFF_SWAY = 5

        /** The tentacle rises behind the houses: over the near hills, under the houses and the knoll. */
        const val HILLS = 2
        const val VILLAGE = 3

        /** The toilet stands in front, on the knoll among the houses. */
        const val KNOLL = 4

        /**
         * The toilet's surprise (#332): its index, how often it comes while lively (a few times an hour) and when in
         * that time; how long it lasts, the step it is there from, how long a flash lasts, when it leaves and is gone.
         */
        const val TOILET = 0
        const val SURPRISE_PERIOD = 4_800L
        const val SURPRISE_SEED = 43L
        const val TOILET_STEPS = 56
        const val ARRIVE = 2
        const val FLASH_STEPS = 3
        const val LEAVE_STEPS = 16
        const val LEAVE_GONE = 2
        const val CRACKLE_STEPS = 2L
        const val CRACKLE_EVERY = 7L
        const val CRACKLE_DOWN = 3

        /** How far its foot sinks into the knoll; its bolt's width, rows and runs between jogs. */
        const val TOILET_SINK = 1

        /** How far the toilet's colours are lifted towards the moon's light on a dark night. */
        const val NIGHT_LIFT = 0.45f
        const val BOLT_WIDE = 5
        const val BOLT_ROWS = 18
        const val BOLT_RUN = 4

        /**
         * The portable toilet: a pale domed roof with a vent pipe, the box lit on the left, the door with its vent
         * slits and handle.
         */
        val TOILET_ROWS =
            listOf(
                "......v..",
                "..RRRRvr.",
                ".RRRRRRrr",
                "rrrrrrrrr",
                "Bbbbbbbbd",
                "BbDDDDDbd",
                "BbDvvvDbd",
                "BbDDDDDbd",
                "BbDDDDDbd",
                "BbDDDDhbd",
                "BbDDDDDbd",
                "BbDDDDDbd",
                "BbDDDDDbd",
                "Bbbbbbbbd",
            )

        /** The flash: a small burst and a big one with rays. */
        val FLASHES =
            listOf(
                listOf("..y..", ".ywy.", "ywwwy", ".ywy.", "..y.."),
                listOf(
                    "y.....y.....y",
                    ".y....y....y.",
                    "..y..yyy..y..",
                    "...yywwwyy...",
                    "....ywwwy....",
                    "..yywwwwwyy..",
                    "yyywwwwwwwyyy",
                    "..yywwwwwyy..",
                    "....ywwwy....",
                    "...yywwwyy...",
                    "..y..yyy..y..",
                    ".y....y....y.",
                    "y.....y.....y",
                ),
            )
    }
}

package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The sunken city (#311), as the underwater level of a classic game has it: the sea's surface a wavy line across the
 * middle of the screen, the sky above it, and below it water that takes its colour from the sky and deepens towards the
 * floor. Far off on the sand stand the hazy outlines of a colonnade, a broken dome and a tower's stub; nearer, low
 * dunes with column stubs and fallen blocks. In front, on an uneven sand floor: two tall pillars whose arch has fallen
 * in the middle, a stub of it still reaching out from each, its stones lying between them; on the left, behind home's
 * app names, only a toppled pillar, its drums lying in a row by its stump and its capital beyond; on the right a small
 * arch on two pillars half buried in a dune; and a stone lantern on a stump, its crystal glowing at dusk and at night.
 * Sand has drifted against every foot, seaweed grows from the sand and rocks lie about. All of it muted and hazed into
 * the water, so it lies back behind the list: only the lantern and, on a dark night, the tips of some seaweed glow.
 *
 * - Still: one picture.
 * - Calm: light falls from the surface in slow, swaying shafts; the surface ripples; the seaweed sways; bubbles rise
 *   from cracks in the sand and pop under the surface.
 * - Lively: more bubbles; now and then a small school of fish crosses, behind the near ruins. The ruins and the dunes
 *   stand still. Rarely, not on small screens, a surprise (#332): a diver in an old brass helmet walks in along the
 *   sand from the right, turns to us letting out bubbles and walks back; or the treasure chest half sunk in the sand
 *   under the small arch rattles, lifts its lid a crack and lets out a gush of bubbles and a glint of gold. Both keep
 *   to the right, away from home's app names.
 *
 * The shafts are part of the water, a picture of its own behind everything. Every picture is drawn once at
 * construction; a frame only places them. Our own drawing: no game's city, characters or art, and no famous sunken
 * city.
 */
internal class SunkenCity(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the broken arches and pillars. */
    override val focus: BackdropFocus = BackdropFocus(0.45f, 0.73f, 0.95f, 0.9f)

    private val width = area.width
    private val height = area.height

    // ---- Rows and sizes ----

    /** The first row of the quiet bottom, plain sand for the app list. */
    val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The first row the world may use: just below the middle of the screen; the surface's crests lie on it. */
    private val top: Int = height / 2 + 1 + lowered(QUIET_SHARE, MIN_QUIET)

    /** The rows from [top] down to the quiet bottom. */
    private val room: Int = max(1, quiet - top)

    /** The surface's line, under its crests. */
    val surface: Int = top + 1

    /** How big the ruins are drawn: 1 on a phone, smaller on a small preview. */
    private val scale: Float = (room / FULL_ROOM).coerceIn(MIN_SCALE, MAX_SCALE)

    private fun sized(
        value: Int,
        least: Int = 1,
    ): Int = max(least, (value * scale).roundToInt())

    /** The ruins keep to [MAX_SCENE] columns in the middle of a wide screen; the sand and the dunes go on. */
    private val sceneWide = min(width, MAX_SCENE)
    private val sceneLeft = (width - sceneWide) / 2

    /** The column [at] (0 to 1) across the scene. */
    private fun across(at: Float): Int = sceneLeft + (at * sceneWide).roundToInt()

    /** The smallest previews get the lantern and a seaweed only; small ones the broken arch and the lantern. */
    private val tiny = width < TINY_WIDTH || room < TINY_ROOM
    private val small = !tiny && (sceneWide < SMALL_WIDTH || room < SMALL_ROOM)

    /** The sand's mean top. */
    private val floorBase = quiet - max(2, (room * FLOOR_SHARE).roundToInt())

    // ---- Colours ----

    /** Where the surface lies down the screen, 0 to 1: the sky's colour there tints the water. */
    private val surfaceAt = surface.toFloat() / height

    /**
     * The water from the light in the shafts and on the surface, through the water near the surface, down to the deep
     * water over the floor: the sky's colour at the surface with ever more of the deep sea's in it.
     */
    private val waterBands: List<Int> = WATER_DEPTHS.map { muted(tones.glow(DEEP_SEA, surfaceAt, it), WATER_KEEP) }

    /** The light in the shafts and on the surface: no other part of the city has this colour. */
    val shaftLight: Int get() = waterBands[0]

    private val mixCache = HashMap<Long, Int>()

    /** [argb] with [amount] (in hundredths) of [other] mixed in, as bright as text allows at most. */
    private fun mixed(
        argb: Int,
        other: Int,
        amount: Int,
    ): Int {
        val key = (argb.toLong() shl 32) or ((other and 0xFFFFFF).toLong() shl 8) or amount.toLong()
        return mixCache.getOrPut(key) {
            SkySprites.textSafe(SkySprites.mix(Color(argb), Color(other), amount / PERCENT)).toArgb()
        }
    }

    /**
     * [argb] under water: as the day's light has it, hazed [haze] (0 to 1) into the [water] the farther off it is,
     * its colour muted, so the sky only tints it.
     */
    private fun under(
        argb: Long,
        haze: Float,
        water: Int = waterBands[DEEP_BAND],
    ): Int = muted(mixed(tones.scenery(argb, 0f), water, (haze * PERCENT).roundToInt()))

    /**
     * [argb] with its colour damped: what it has past [MUTE_FROM] saturation is mostly taken back towards grey, so a
     * sunset or a blue day only tints the stone a little.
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

    /** The near stone from lit to its cracks: lit, light, plain, shaded, dark. */
    private val stone = STONE.map { under(it, NEAR_HAZE) }
    private val stoneLit = stone[0]
    private val stoneLight = stone[1]
    private val stonePlain = stone[2]
    private val stoneShade = stone[3]
    private val stoneDark = stone[4]

    /** Green weed grown on the stone low down. */
    private val algae = under(ALGAE, NEAR_HAZE)

    /** The sand: its lit crests, plain, its ripples' shade and its deep colour down in the quiet bottom. */
    private val sandLit = under(SAND_LIT, NEAR_HAZE)
    private val sand = under(SAND, NEAR_HAZE)
    private val sandShade = under(SAND_SHADE, NEAR_HAZE)
    private val sandDeep = under(SAND_DEEP, NEAR_HAZE)
    private val crack = under(CRACK, NEAR_HAZE)

    private val rockTones = ROCK.map { under(it, NEAR_HAZE) }

    /** The dunes and their ruins nearer and farther off: hazed into the water. */
    private val midSand = under(SAND_SHADE, MID_HAZE)
    private val midSandLit = under(SAND, MID_HAZE)
    private val midStone = STONE.map { under(it, MID_HAZE) }
    private val farSand = under(SAND_SHADE, FAR_HAZE, waterBands[2])
    private val farSandLit = under(SAND, FAR_HAZE, waterBands[2])
    private val farStone = under(STONE[2], FAR_HAZE, waterBands[2])
    private val farStoneLit = under(STONE[0], FAR_HAZE, waterBands[2])

    /** The seaweed: its stalks, its lit and shaded leaves; on a dark night the tips of some glow faintly. */
    private val weed = under(WEED, NEAR_HAZE)
    private val weedLit = under(WEED_LIT, NEAR_HAZE)
    private val weedDark = under(WEED_DARK, NEAR_HAZE)
    private val weedGlow = if (tones.dark) SkySprites.textSafe(Color(WEED_GLOW)).toArgb() else weedLit

    /** The lantern's crystal, lit at dusk and at night; the light on its posts; its glow on the water around. */
    private val lamp = tones.lamp(LAMP, LAMP_UNLIT)
    private val lampDim = tones.lamp(LAMP_DIM, STONE[2])
    private val lampHalo = if (tones.night) mixed(waterBands[DEEP_BAND], lamp, HALO_LIGHT) else 0

    /**
     * [argb] under water like the near ruins; on a dark night lifted a little towards [moon], so a small figure reads
     * against the dark water (#332).
     */
    private fun lifted(
        argb: Long,
        moon: Long,
    ): Int {
        val near = under(argb, NEAR_HAZE)
        return if (tones.dark) {
            SkySprites
                .textSafe(
                    SkySprites.mix(Color(near), Color(moon), NIGHT_LIFT),
                ).toArgb()
        } else {
            near
        }
    }

    /** The treasure chest (#332): its wood lit, plain and dark, its iron bands, its gold and the dark inside. */
    private val chestLit = lifted(CHEST_LIT, CHEST_LIT_MOON)
    private val chestWood = lifted(CHEST_WOOD, CHEST_WOOD_MOON)
    private val chestDark = lifted(CHEST_DARK, CHEST_DARK_MOON)
    private val chestIron = lifted(CHEST_IRON, CHEST_IRON_MOON)
    private val gold = SkySprites.textSafe(Color(GOLD)).toArgb()
    private val goldDeep = SkySprites.textSafe(Color(GOLD_DEEP)).toArgb()
    private val chestInside = under(CHEST_INSIDE, NEAR_HAZE)
    private val chestColors =
        mapOf(
            'S' to chestLit,
            'w' to chestWood,
            'd' to chestDark,
            'i' to chestIron,
            'Y' to gold,
            'y' to goldDeep,
            'k' to chestInside,
        )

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

    /** Smooth noise along [x], 0 to 1, from values [cell] columns apart. */
    private fun wave(
        x: Int,
        cell: Int,
        seed: Long,
    ): Float {
        val fx = x.toFloat() / cell + FIELD_OFFSET
        val i = fx.toInt()
        val t = (fx - i).let { it * it * (3 - 2 * it) }
        val a = hash(NOISE, seed, i.toLong()) / NOISE.toFloat()
        val b = hash(NOISE, seed, i + 1L) / NOISE.toFloat()
        return a + (b - a) * t
    }

    /** The ordered dithering's threshold at [x], [y], 0 to 1, as the sky has it. */
    private fun threshold(
        x: Int,
        y: Int,
    ): Float = (BAYER[y and 3][x and 3] + 0.5f) / BAYER_CELLS

    // ---- The floor ----

    /** The sand's top in each column before it drifted against the ruins: low dunes. */
    private val ground: IntArray =
        IntArray(width) { x ->
            val dunes =
                (wave(x, DUNE_CELL, 1) - 0.5f) * 2 * sized(DUNE_ROWS, 0) +
                    (wave(x, RIPPLE_CELL, 2) - 0.5f) * sized(DUNE_RIPPLE, 0)
            floorBase - dunes.roundToInt()
        }

    /** A column of stone standing on the sand: whole with its capital, broken off, or a stump with a flat top. */
    private class Pillar(
        val x: Int,
        val wide: Int,
        val tall: Int,
        val kind: Kind,
        val seed: Long,
        /** How high the sand has drifted against it. */
        val drift: Int,
    ) {
        enum class Kind { Whole, Broken, Stump }

        /** Its base's lowest row, a row down in the sand. */
        var foot: Int = 0

        /** Its top row. */
        val top: Int get() = foot - tall + 1
    }

    private val pillarWide = sized(PILLAR_WIDE, 3)
    private val thinWide = sized(THIN_WIDE, 3)

    /**
     * The two tall pillars, the arch between them broken in the middle: from the middle rightwards on a phone, away
     * from home's app names on the left; on the left of a small preview, which has no names over it.
     */
    private val tallPillar =
        Pillar(
            across(if (small) SMALL_TALL_AT else TALL_AT),
            pillarWide,
            sized(TALL),
            Pillar.Kind.Whole,
            1,
            sized(DRIFT, 1),
        )
    private val pairPillar =
        Pillar(
            tallPillar.x + pillarWide + min(sized(ARCH_SPAN, 4), max(4, sceneWide / 3)),
            pillarWide,
            sized(TALL),
            Pillar.Kind.Whole,
            2,
            sized(DRIFT, 1),
        )

    /** The toppled pillar's stump on the left: low, its drums lying in the sand, so the left stays quiet. */
    private val toppledStump =
        Pillar(across(TOPPLED_AT), pillarWide, sized(STUMP_TALL, 3), Pillar.Kind.Broken, 3, sized(DRIFT, 1))

    /** The small arch's two pillars, half buried in a dune on the right. */
    private val archLeft =
        Pillar(across(SMALL_ARCH_AT), thinWide, sized(SMALL_ARCH_TALL, 4), Pillar.Kind.Whole, 4, sized(DEEP_DRIFT, 1))
    private val archRight =
        Pillar(
            archLeft.x + thinWide + sized(SMALL_ARCH_SPAN, 4),
            thinWide,
            sized(SMALL_ARCH_TALL, 4),
            Pillar.Kind.Whole,
            5,
            sized(DEEP_DRIFT, 1),
        )

    /** The stump the lantern stands on. */
    private val lanternStump =
        Pillar(
            when {
                tiny -> width / 2 - 1
                small -> min(across(LANTERN_AT), width - LANTERN_MARGIN - thinWide)
                else -> across(LANTERN_AT)
            },
            thinWide,
            if (tiny) 2 else sized(LANTERN_TALL, 3),
            Pillar.Kind.Stump,
            6,
            if (tiny) 0 else 1,
        )

    private val pillars: List<Pillar> =
        when {
            tiny -> listOf(lanternStump)
            small -> listOf(tallPillar, pairPillar, lanternStump)
            else -> listOf(tallPillar, pairPillar, toppledStump, archLeft, archRight, lanternStump)
        }

    init {
        // Each stands with its base a row down in the sand; the small arch's two on one level, so it meets both.
        pillars.forEach { p ->
            p.foot = (p.x - 1..p.x + p.wide).maxOf { ground[it.coerceIn(0, width - 1)] } + 1
        }
        listOf(tallPillar to pairPillar, archLeft to archRight).forEach { (left, right) ->
            val level = max(left.foot, right.foot)
            left.foot = level
            right.foot = level
        }
    }

    /** The sand's top in each column: the dunes, with sand drifted against the pillars' feet. */
    val floorTop: IntArray =
        IntArray(width) { x ->
            val drifted =
                pillars.maxOfOrNull { p ->
                    val reach = sized(DRIFT_REACH, 2) + p.drift
                    val outside =
                        when {
                            x < p.x - 1 -> p.x - 1 - x
                            x > p.x + p.wide -> x - p.x - p.wide
                            else -> 0
                        }
                    if (outside >= reach) 0 else (p.drift * (1 - outside.toFloat() / reach).pow(2)).roundToInt()
                } ?: 0
            (ground[x] - drifted).coerceAtMost(quiet - 2)
        }

    // ---- The ruins ----

    /** The ruins alone, the whole height of the area: what stands and lies on the sand, before the sand covers it. */
    val ruins: Picture = Picture(width, height)

    /** A shaft's tones across its [wide] columns, lit from the left. */
    private fun shaftTones(wide: Int): List<Int> =
        when (wide) {
            3 -> listOf(stoneLit, stonePlain, stoneShade)
            4 -> listOf(stoneLit, stoneLight, stonePlain, stoneShade)
            else -> listOf(stoneLit, stoneLight) + List(wide - 3) { stonePlain } + stoneShade
        }

    /**
     * [p] on its base: a shaft lit from the left, a capital on top if it is whole, a jagged top if broken off, a
     * flat slab on a stump; chipped at its edges, a crack in it, weed grown on it low down.
     */
    private fun pillar(p: Pillar) {
        val out = ruins
        val baseRows = if (p.wide >= 4) 2 else 1
        val capRows = if (p.kind == Pillar.Kind.Whole) baseRows else 0
        val shaftTop = p.top + capRows
        val colours = shaftTones(p.wide)
        // The base, a column wider each side.
        for (r in 0 until baseRows) {
            val y = p.foot - r
            for (x in p.x - 1..p.x + p.wide) {
                out[x, y] =
                    when {
                        x == p.x + p.wide -> stoneShade
                        r == baseRows - 1 -> stoneLit
                        else -> stonePlain
                    }
            }
        }
        // The shaft; a broken one's top is jagged, falling away to the right.
        val shaftBottom = p.foot - baseRows
        for (c in 0 until p.wide) {
            val x = p.x + c
            val colTop =
                when (p.kind) {
                    Pillar.Kind.Broken -> shaftTop + c * BREAK_SLOPE / p.wide + hash(BREAK_JAG, p.seed, c.toLong())
                    else -> shaftTop
                }
            for (y in colTop..shaftBottom) {
                val fromTop = y - colTop
                val low = (shaftBottom - y).toFloat() / max(1, shaftBottom - shaftTop)
                out[x, y] =
                    when {
                        p.kind == Pillar.Kind.Broken && fromTop == 0 -> stoneLit

                        p.kind == Pillar.Kind.Whole && fromTop == 0 -> if (c == 0) stonePlain else stoneShade

                        c > 0 && c < p.wide - 1 && low < ALGAE_REACH &&
                            hash(ALGAE_CHANCE, p.seed, x.toLong(), y.toLong()) == 0 -> algae

                        else -> colours[c]
                    }
            }
        }
        // Chips off its edges.
        for (y in shaftTop + 2 until shaftBottom - 1) {
            if (hash(CHIP_CHANCE, p.seed, y.toLong(), 1) == 0) out[p.x, y] = 0
            if (hash(CHIP_CHANCE, p.seed, y.toLong(), 2) == 0) out[p.x + p.wide - 1, y] = 0
        }
        // A crack running down a little way.
        if (shaftBottom - shaftTop > CRACK_LEAST) {
            val start = shaftTop + 2 + hash(max(1, shaftBottom - shaftTop - CRACK_LEAST), p.seed, 3)
            repeat(CRACK_LENGTH) { i ->
                val x = p.x + 1 + (i / 2 + hash(2, p.seed, 4)).coerceAtMost(p.wide - 2)
                out[x, start + i] = stoneDark
            }
        }
        when (p.kind) {
            // The capital: a slab over a flared ring.
            Pillar.Kind.Whole -> {
                for (x in p.x - 1..p.x + p.wide) out[x, p.top] = if (x == p.x + p.wide) stoneShade else stoneLit
                if (capRows > 1) {
                    for (x in p.x until p.x + p.wide) {
                        out[x, p.top + 1] =
                            when (x) {
                                p.x -> stoneLight
                                p.x + p.wide - 1 -> stoneShade
                                else -> stonePlain
                            }
                    }
                }
            }

            // A slab on the stump, for the lantern to stand on.
            Pillar.Kind.Stump -> {
                for (x in p.x - 1..p.x + p.wide) out[x, p.top] = if (x == p.x + p.wide) stoneShade else stoneLit
            }

            Pillar.Kind.Broken -> {}
        }
    }

    /**
     * An arch of [VOUSSOIRS] stones springing from the capitals of [left] and [right], [thick] rings deep, with its
     * joints. Only the first [keepLeft] stones from its left foot and [keepRight] from its right still stand, a few
     * rings a stone more or less, so its broken ends are stepped; [gap] takes a stone out of its top.
     */
    private fun arch(
        left: Pillar,
        right: Pillar,
        thick: Int,
        keepLeft: Int,
        keepRight: Int,
        gap: Boolean,
        seed: Long,
    ) {
        val out = ruins
        val a = left.x + left.wide
        val span = right.x - a
        val centre = a + span / 2f
        val inner = span / 2f
        val outer = inner + thick
        val spring = left.top
        val laid = mutableListOf<Pair<Int, Int>>()
        for (y in spring - outer.toInt() - 1 until spring) {
            for (x in (centre - outer).toInt() - 1..(centre + outer).toInt() + 1) {
                val px = x + 0.5f - centre
                val py = spring - (y + 0.5f)
                val dist = sqrt(px * px + py * py)
                if (dist < inner || dist >= outer) continue
                val ring = (dist - inner).toInt().coerceIn(0, thick - 1)
                val angle = Math.toDegrees(atan2(py, px).toDouble()).toFloat()
                val stone = ((HALF_TURN - angle) / (HALF_TURN / VOUSSOIRS)).toInt().coerceIn(0, VOUSSOIRS - 1)
                val broken = keepLeft + keepRight < VOUSSOIRS
                val leftEnd = keepLeft + hash(2, seed, ring / 2L, 1)
                val rightEnd = VOUSSOIRS - keepRight - hash(2, seed, ring / 2L, 2)
                if (broken && stone >= leftEnd && stone < rightEnd) continue
                if (gap && ring == thick - 1 && stone == VOUSSOIRS / 2) continue
                val along = (HALF_TURN - angle) % (HALF_TURN / VOUSSOIRS)
                val joint = along * PI.toFloat() / HALF_TURN * dist < JOINT && ring > 0
                out[x, y] =
                    when {
                        joint -> if (ring == thick - 1) stonePlain else stoneShade
                        ring == thick - 1 -> if (angle > LIT_ANGLE) stoneLit else stonePlain
                        ring == 0 -> stoneShade
                        else -> stonePlain
                    }
                laid += x to y
            }
        }
        // No stone hangs on by a corner at its broken ends.
        laid.forEach { (x, y) ->
            if (out[x - 1, y] == 0 && out[x + 1, y] == 0 && out[x, y - 1] == 0 && out[x, y + 1] == 0) out[x, y] = 0
        }
    }

    /**
     * The bottom row of a stone lying on the sand over columns [x] to [x] + [wide] - 1: a row down in the sand where
     * it lies highest. The sand banks up under the rest of it, so it lies a row deep all along.
     */
    private fun restingOn(
        x: Int,
        wide: Int,
    ): Int {
        val columns = (x until x + wide).filter { it in 0 until width }
        if (columns.isEmpty()) return floorBase
        val bottom = columns.minOf { floorTop[it] } + 1
        columns.forEach { floorTop[it] = min(floorTop[it], bottom) }
        return bottom
    }

    /** The lowest sand under columns [x] to [x] + [wide] - 1: a boulder there sits on it, over the rest. */
    private fun sunkIn(
        x: Int,
        wide: Int,
    ): Int = (x until x + wide).maxOf { floorTop[it.coerceIn(0, width - 1)] }

    /** A drum of the toppled pillar lying on its side: lit on top, its cut end showing on the left. */
    private fun drum(
        x: Int,
        length: Int,
        seed: Long,
    ) {
        val out = ruins
        val tall = pillarWide
        val bottom = restingOn(x, length)
        for (c in 0 until length) {
            for (r in 0 until tall) {
                // Its corners rounded off.
                if ((c == 0 || c == length - 1) && (r == 0 || r == tall - 1)) continue
                out[x + c, bottom - tall + 1 + r] =
                    when {
                        c == 0 -> stoneLight
                        c == 1 -> stoneShade
                        r == 0 -> stoneLit
                        r == 1 && tall > 3 -> stoneLight
                        r == tall - 1 -> stoneShade
                        hash(DRUM_PITS, seed, c.toLong(), r.toLong()) == 0 -> stoneShade
                        else -> stonePlain
                    }
            }
        }
    }

    /** A block of stone lying on the sand, [wide] by [tall]: a fallen capital or a stone of the arch. */
    private fun block(
        x: Int,
        wide: Int,
        tall: Int,
    ) {
        val out = ruins
        val bottom = restingOn(x, wide)
        for (c in 0 until wide) {
            for (r in 0 until tall) {
                out[x + c, bottom - tall + 1 + r] =
                    when {
                        r == 0 -> if (c == wide - 1) stonePlain else stoneLit
                        c == wide - 1 -> stoneShade
                        tall > 2 && r == tall / 2 -> stoneShade
                        else -> stonePlain
                    }
            }
        }
    }

    /** The lantern on its stump: a little stone house with a cap, a crystal inside between its posts. */
    private val lantern: Picture =
        picture(
            mapOf('a' to stoneLit, 'b' to stonePlain, 'c' to stoneShade, 'g' to lampDim, 'L' to lamp),
            *LANTERN.toTypedArray(),
        )

    /** Where the lantern stands: its left column and top row; and its middle column, kept clear of seaweed. */
    val lanternAt: Pair<Int, Int> =
        (lanternStump.x + lanternStump.wide / 2 - lantern.width / 2) to (lanternStump.top - lantern.height)
    private val lanternMiddle = lanternAt.first + lantern.width / 2

    /** Where the chest's left column and top row are (#332); none on a small screen. */
    val chestAt: Pair<Int, Int>?

    init {
        pillars.forEach { pillar(it) }
        if (!tiny) {
            arch(tallPillar, pairPillar, sized(ARCH_THICK, 2), KEEP_LEFT, KEEP_RIGHT, false, 7)
            // The arch's stones, fallen on the sand between the pillars.
            val x = pairPillar.x
            block(x - sized(FALLEN_A, 2) - 1, sized(3, 2), 2)
            block(x - sized(FALLEN_B, 3) - 1, 2, 1)
            block(x - sized(FALLEN_C, 4) - 1, 2, 2)
        }
        if (!tiny && !small) {
            arch(archLeft, archRight, sized(SMALL_ARCH_THICK, 2), VOUSSOIRS, 0, true, 8)
            // The toppled pillar: its drums in a row by the stump, its capital beyond.
            var x = toppledStump.x + pillarWide + 2
            DRUMS.forEachIndexed { i, length ->
                drum(x, sized(length, 3), 9L + i)
                x += sized(length, 3) + 1 + i % 2
            }
            block(x + 1, pillarWide + 2, sized(3, 2))
        }
        chestAt =
            if (tiny || small) {
                null
            } else {
                // The chest, half sunk in the sand: its lid and the top of it out.
                val chest = picture(chestColors, *(CHEST_LID + CHEST_BODY).toTypedArray())
                val x = across(CHEST_AT) - chest.width / 2
                val y = restingOn(x, chest.width) + CHEST_SUNK - chest.height + 1
                ruins.draw(chest, x, y)
                x to y
            }
        ruins.draw(lantern, lanternAt.first, lanternAt.second)
    }

    /** Where the pillars stand, for the tests: each one's columns and its foot's row. */
    val pillarFeet: List<Pair<IntRange, Int>> get() = pillars.map { (it.x until it.x + it.wide) to it.foot }

    // ---- The near layer ----

    /** A boulder [wide] by [tall], lit on its upper left, resting on the sand. */
    private fun boulder(
        out: Picture,
        x: Int,
        wide: Int,
        tall: Int,
    ) {
        val bottom = sunkIn(x, wide)
        val cx = (wide - 1) / 2f
        for (c in 0 until wide) {
            for (r in 0 until tall) {
                val dx = (c - cx) / (wide / 2f)
                val dy = r.toFloat() / tall
                if (dx * dx + dy * dy > ROUND) continue
                out[x + c, bottom - r] =
                    when {
                        r == tall - 1 || (r >= tall / 2 && dx < 0f) -> rockTones[0]
                        dx > ROCK_SHADE || r == 0 -> rockTones[2]
                        else -> rockTones[1]
                    }
            }
        }
    }

    /** The cracks in the sand that bubbles come up from: just over the sand. */
    val vents: List<Pair<Int, Int>>

    /** The sand floor with the ruins on it and the sand drifted over their feet, the rocks, the lantern's glow. */
    val nearLayer: Picture =
        Picture(width, height).also { out ->
            out.draw(ruins, 0, 0)
            val deep = Picture(width, height)
            for (x in 0 until width) deep.gradient(x, quiet, height, sand, sandDeep, tones.dithering)
            for (x in 0 until width) {
                val rising = floorTop[(x + 1).coerceAtMost(width - 1)] < floorTop[(x - 1).coerceAtLeast(0)]
                for (y in floorTop[x] until height) {
                    out[x, y] =
                        when {
                            y >= quiet -> deep[x, y]
                            y == floorTop[x] -> if (rising || hash(LIT_CHANCE, x.toLong(), 5) != 0) sandLit else sand
                            ripple(x, y) -> sandShade
                            else -> sand
                        }
                }
            }
            if (!tiny) {
                BOULDERS.forEach { (at, size) ->
                    boulder(out, across(at), sized(size, 2), sized(size, 2) * 2 / 3)
                }
            }
            lanternGlow(out)
        }

    /** Ripples in the sand: short shaded dashes in rows, staggered, none in the quiet bottom. */
    private fun ripple(
        x: Int,
        y: Int,
    ): Boolean = y % RIPPLE_ROWS == 0 && (x + y * 3 + hash(RIPPLE_SHIFT, y.toLong(), 6)) % RIPPLE_GAP < RIPPLE_DASH

    /** At dusk and at night the lantern's light on the water round it: a dithered halo, thinner farther out. */
    private fun lanternGlow(out: Picture) {
        if (lampHalo == 0) return
        val (lx, ly) = lanternAt
        val cx = lx + lantern.width / 2
        val cy = ly + LANTERN_CRYSTAL
        for (y in cy - HALO_REACH..cy + HALO_REACH) {
            for (x in cx - HALO_REACH..cx + HALO_REACH) {
                if (y <= surface || out[x, y] != 0 || x !in 0 until width) continue
                val d = sqrt(((x - cx) * (x - cx) + (y - cy) * (y - cy)).toFloat()) / HALO_REACH
                if (d < 1f && (1 - d) * HALO_DENSITY > threshold(x, y)) out[x, y] = lampHalo
            }
        }
    }

    init {
        // Cracks in the sand by the rubble, between the drums, under the arches: wherever the sand is open.
        vents =
            VENTS
                .filter { (_, needs) ->
                    needs <=
                        if (tiny) {
                            0
                        } else if (small) {
                            1
                        } else {
                            2
                        }
                }.map { (at, _) -> if (tiny) width / 4 else across(at) }
                .filter { it in 0 until width && ruins[it, floorTop[it] - 1] == 0 && ruins[it, floorTop[it]] == 0 }
                .map { x ->
                    nearLayer[x, floorTop[x]] = crack
                    x to floorTop[x] - 1
                }
    }

    // ---- The far layers ----

    /** This picture with nothing over [top]. */
    private fun Picture.keptLow(): Picture =
        also { for (y in 0 until min(top, height)) for (x in 0 until width) this[x, y] = 0 }

    /** Sets [x], [y] of [out] round the width, so a shape over the edge comes in at the other side. */
    private fun wrapped(
        out: Picture,
        x: Int,
        y: Int,
        argb: Int,
    ) {
        out[x.mod(width), y] = argb
    }

    /**
     * Far off: a line of dunes and on it the hazy outlines of a colonnade with its lintel broken, a dome with a hole
     * in it and a tower's stub. Flat colours, round the width without a seam.
     */
    private fun farRuins(): Picture {
        val out = Picture(width, height)
        val base = floorBase - sized(FAR_UP, 3)
        val ridge =
            IntArray(width) { x ->
                base - (loop(x.toFloat(), max(1, width / FAR_DUNE_CELL), FAR_SEED) * sized(FAR_DUNE, 1)).roundToInt()
            }
        for (x in 0 until width) {
            for (y in ridge[x] until quiet) out[x, y] = if (y == ridge[x]) farSandLit else farSand
        }
        if (tiny) return out
        val count = max(1, width / FAR_GAP)
        repeat(count) { i ->
            val n = i.toLong()
            val x = i * width / count + hash(max(1, width / count / 3), n, 1)
            val foot = { wide: Int -> (x until x + wide).maxOf { ridge[it.mod(width)] } + 1 }
            when ((i + hash(FAR_KINDS, FAR_SEED, 2)) % FAR_KINDS) {
                0 -> colonnade(out, x, foot)
                1 -> dome(out, x, foot)
                else -> tower(out, x, foot, n)
            }
        }
        return out
    }

    /** A far colonnade: thin columns under a lintel that has broken off over the last, which is shorter. */
    private fun colonnade(
        out: Picture,
        x: Int,
        foot: (Int) -> Int,
    ) {
        val gap = sized(FAR_COLUMN_GAP, 3)
        val bottom = foot((FAR_COLUMNS - 1) * gap + 2)
        val tall = sized(FAR_COLUMN_TALL, 4)
        repeat(FAR_COLUMNS) { i ->
            val left = x + i * gap
            val colTop = bottom - tall + 1 + if (i == FAR_COLUMNS - 1) tall / 3 else 0
            for (y in colTop..bottom) {
                wrapped(out, left, y, farStoneLit)
                wrapped(out, left + 1, y, farStone)
            }
        }
        // The lintel over all but the last column, ragged where it broke.
        val lintelEnd = x + (FAR_COLUMNS - 2) * gap + 2 + sized(2)
        for (c in x - 1..lintelEnd) {
            wrapped(out, c, bottom - tall, farStone)
            if (c < lintelEnd - 1) wrapped(out, c, bottom - tall - 1, farStoneLit)
        }
    }

    /** A far dome on its drum, a hole broken in its right side. */
    private fun dome(
        out: Picture,
        x: Int,
        foot: (Int) -> Int,
    ) {
        val radius = sized(FAR_DOME, 3)
        val wide = radius * 2 + 1
        val bottom = foot(wide)
        val drumTop = bottom - sized(FAR_DRUM, 2) + 1
        for (y in drumTop..bottom) for (c in 0 until wide) wrapped(out, x + c, y, farStone)
        for (y in drumTop - radius - 1 until drumTop) {
            for (c in 0 until wide) {
                val dx = c - radius
                val dy = drumTop - y
                val dist = sqrt((dx * dx + dy * dy).toFloat())
                if (dist > radius + ROUNDING) continue
                val angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
                if (angle in HOLE_FROM..HOLE_TO && dist > radius - sized(2, 2)) continue
                wrapped(out, x + c, y, if (dx < 0 && dist > radius - 1.2f) farStoneLit else farStone)
            }
        }
    }

    /** A far tower's stub, broken off jagged. */
    private fun tower(
        out: Picture,
        x: Int,
        foot: (Int) -> Int,
        n: Long,
    ) {
        val wide = sized(FAR_TOWER_WIDE, 3)
        val bottom = foot(wide)
        val tall = sized(FAR_TOWER_TALL, 5)
        for (c in 0 until wide) {
            val colTop = bottom - tall + 1 + c * 2 / wide + hash(3, n, c.toLong(), 3)
            for (y in colTop..bottom) wrapped(out, x + c, y, if (c == 0) farStoneLit else farStone)
        }
    }

    /**
     * Nearer: low dunes with a few column stubs and fallen blocks on them, hazed into the water. Flat colours, round
     * the width without a seam.
     */
    private fun midDunes(): Picture {
        val out = Picture(width, height)
        val base = floorBase - sized(MID_UP, 2)
        val ridge =
            IntArray(width) { x ->
                base - (loop(x.toFloat(), max(1, width / MID_DUNE_CELL), MID_SEED) * sized(MID_DUNE, 1)).roundToInt()
            }
        for (x in 0 until width) {
            for (y in ridge[x] until quiet) out[x, y] = if (y == ridge[x]) midSandLit else midSand
        }
        if (tiny) return out
        val count = max(1, width / MID_GAP)
        repeat(count) { i ->
            val n = i.toLong()
            val x = i * width / count + hash(max(1, width / count / 2), n, 4)
            if (hash(3, n, 5) == 0) {
                // A fallen block.
                val wide = sized(MID_BLOCK, 3)
                val tall = sized(3, 2)
                val bottom = (x until x + wide).maxOf { ridge[it.mod(width)] } + 1
                for (c in 0 until wide) {
                    for (r in 0 until tall) {
                        wrapped(
                            out,
                            x + c,
                            bottom - r,
                            if (r ==
                                tall - 1
                            ) {
                                midStone[0]
                            } else {
                                midStone[2]
                            },
                        )
                    }
                }
            } else {
                // A column's stub, broken off jagged, on its base.
                val wide = sized(MID_STUB_WIDE, 2)
                val bottom = (x - 1..x + wide).maxOf { ridge[it.mod(width)] } + 1
                val tall = sized(MID_STUB_TALL, 4) + hash(sized(MID_STUB_SPREAD, 1), n, 6)
                for (c in -1..wide) wrapped(out, x + c, bottom, midStone[2])
                for (c in 0 until wide) {
                    val colTop = bottom - tall + c + hash(2, n, c.toLong(), 7)
                    val tone =
                        when (c) {
                            0 -> midStone[1]
                            wide - 1 -> midStone[3]
                            else -> midStone[2]
                        }
                    for (y in colTop until bottom) wrapped(out, x + c, y, tone)
                }
            }
        }
        return out
    }

    override val layers: List<BackdropLayer>

    init {
        val (farTop, far) = farRuins().keptLow().cropped()
        val (midTop, mid) = midDunes().keptLow().cropped()
        val (nearTop, near) = Picture(width, height, nearLayer.pixels.copyOf()).keptLow().cropped()
        layers =
            listOf(
                BackdropLayer(farTop, far),
                BackdropLayer(midTop, mid),
                BackdropLayer(nearTop, near),
            )
    }

    // ---- The water ----

    /** A shaft of light from the surface: its left column at the surface, and how wide it is there. */
    private class Shaft(
        val x: Float,
        val wide: Float,
        val strength: Float,
    )

    /** The rows the water fills: from the surface's crests down to the lowest sand. */
    private val waterEnd = floorTop.max() + 1

    /** How deep the water is from the surface to the sand. */
    private val depth = max(1, floorBase - surface)

    /** The shafts, evenly over the width with a little jitter, slanting down to the right as the light comes. */
    private val shafts: List<Shaft> =
        run {
            val slant = depth / SHAFT_SLANT.toFloat()
            val gap = sized(SHAFT_GAP, SHAFT_LEAST_GAP)
            val count = max(1, ((width + slant) / gap).roundToInt())
            List(count) { i ->
                val n = i.toLong()
                Shaft(
                    i * (width + slant) / count - slant * SHAFT_LEAD + hash(max(1, gap / 2), n, 1),
                    sized(SHAFT_WIDE, 2) + hash(sized(SHAFT_SPREAD, 1), n, 2).toFloat(),
                    SHAFT_FAINTEST + (1 - SHAFT_FAINTEST) * hash(NOISE, n, 3) / NOISE,
                )
            }
        }

    /** How far the shafts have swayed in [look], at depth [share] (0 at the surface, 1 at the floor). */
    private fun sway(
        look: Int,
        share: Float,
    ): Float = (look - (SHAFT_LOOKS - 1) / 2f) * SWAY_PIXELS * (SWAY_TOP + share)

    /** How much light the shafts bring to [x], [y] in [look], 0 to 1: most at the top, less down and at their edges. */
    private fun light(
        x: Int,
        y: Int,
        look: Int,
    ): Float {
        val share = ((y - surface).toFloat() / depth).coerceIn(0f, 1f)
        val fade = (1 - share / SHAFT_REACH).coerceIn(0f, 1f)
        if (fade <= 0f) return 0f
        var most = 0f
        shafts.forEach { shaft ->
            val left = shaft.x + (y - surface) / SHAFT_SLANT.toFloat() + sway(look, share)
            val wide = shaft.wide + (y - surface) / SHAFT_WIDEN.toFloat()
            val u = (x + 0.5f - left) / wide
            if (u > 0f && u < 1f) most = max(most, sin(PI * u).toFloat() * shaft.strength)
        }
        return most * fade
    }

    /** Whether [x], [y] lies in one of the shafts in [look]. */
    fun inShaft(
        x: Int,
        y: Int,
        look: Int,
    ): Boolean = y > surface && light(x, y, look) > 0f

    /** Whether there is a crest on the surface over column [x] in [look]: they rock to and fro with the shafts. */
    private fun crest(
        x: Int,
        look: Int,
    ): Boolean {
        val phase = 2 * PI * x / CREST_WAVE + look * CREST_SHIFT + sin(2 * PI * x / (CREST_WAVE * CREST_LONG)) * 2
        return sin(phase) > CREST_HIGH
    }

    /**
     * The water in [look], the shafts swayed a little farther each look: the surface with its crests, then the water
     * deepening in dithered bands, lighter in the shafts.
     */
    private fun water(look: Int): Picture {
        val out = Picture(width, waterEnd - top)
        for (x in 0 until width) {
            if (crest(x, look)) out[x, 0] = shaftLight
            out[x, surface - top] = shaftLight
        }
        val light = FloatArray(width)
        for (y in surface + 1 until waterEnd) {
            val share = ((y - surface).toFloat() / depth).coerceIn(0f, 1f)
            val fade = (1 - share / SHAFT_REACH).coerceIn(0f, 1f)
            light.fill(0f)
            if (fade > 0f) {
                shafts.forEach { shaft ->
                    val left = shaft.x + (y - surface) / SHAFT_SLANT.toFloat() + sway(look, share)
                    val wide = shaft.wide + (y - surface) / SHAFT_WIDEN.toFloat()
                    for (x in max(0, left.toInt() - 1)..min(width - 1, (left + wide).toInt() + 1)) {
                        val u = (x + 0.5f - left) / wide
                        if (u > 0f && u < 1f) light[x] = max(light[x], sin(PI * u).toFloat() * shaft.strength * fade)
                    }
                }
            }
            val plain = 1 + share * (waterBands.size - 2)
            for (x in 0 until width) {
                val v = (plain - light[x] * SHAFT_GAIN).coerceIn(0f, waterBands.size - 1f)
                val band =
                    if (tones.dithering) {
                        val low = v.toInt()
                        if (v - low > threshold(x, y)) low + 1 else low
                    } else {
                        v.roundToInt()
                    }
                out[x, y - top] = waterBands[band.coerceIn(0, waterBands.size - 1)]
            }
        }
        return out
    }

    /** The water still: the shafts in the middle of their sway. */
    private val stillWater: Picture = water(SHAFT_LOOKS / 2)

    /** The water in its looks, from the shafts swayed farthest left to farthest right; made the first time asked. */
    val shaftLooks: List<Picture> by lazy {
        List(SHAFT_LOOKS) { look -> if (look == SHAFT_LOOKS / 2) stillWater else water(look) }
    }

    override fun prepare(motion: BackdropMotion) {
        if (motion != BackdropMotion.Still) shaftLooks
    }

    /** The water's look at [step]: still the middle one; else the shafts sway slowly to and fro, a look at a time. */
    fun shaftLook(
        step: Long,
        motion: BackdropMotion,
    ): Int {
        if (motion == BackdropMotion.Still) return SHAFT_LOOKS / 2
        val wave = sin(2 * PI * step / SWAY_STEPS) * SWAY_MAIN + sin(2 * PI * step / SWAY_RIPPLE_STEPS) * SWAY_RIPPLE
        return ((wave + 1) / 2 * (SHAFT_LOOKS - 1)).roundToInt().coerceIn(0, SHAFT_LOOKS - 1)
    }

    // ---- The seaweed ----

    /** A seaweed: its root's column, its looks from swayed left to swayed right, its root's column in them. */
    private class Weed(
        val x: Int,
        val looks: List<Picture>,
        val root: Int,
        val phase: Int,
    )

    /** How far a seaweed's top sways either way. */
    private val weedReach = sized(WEED_SWAY, 1) + 1

    /**
     * A seaweed of [stalks] stalks, [tall] rows high, in its [WEED_LOOKS] looks from swayed left to swayed right: each
     * stalk bends more the higher up, wavy, with leaves to either side; on a dark night its tip may glow.
     */
    private fun drawWeed(
        tall: Int,
        stalks: Int,
        glows: Boolean,
        seed: Long,
    ): List<Picture> {
        val wide = weedReach * 2 + stalks * 2 + 2
        val root = weedReach + 1
        return List(WEED_LOOKS) { look ->
            val bend = look * 2f / (WEED_LOOKS - 1) - 1
            Picture(wide, tall).also { out ->
                repeat(stalks) { s ->
                    val high =
                        max(
                            2,
                            if (s ==
                                0
                            ) {
                                tall
                            } else {
                                tall - sized(WEED_SHORTER, 2) * s - hash(3, seed, s.toLong())
                            },
                        )
                    val phase = hash(NOISE, seed, s.toLong(), 1) / NOISE.toFloat() * 2 * PI.toFloat()
                    var last = root + s * 2
                    for (r in 0 until high) {
                        val up = r.toFloat() / tall
                        val curl = sin(r * WEED_CURL + phase) * WEED_WAVE * min(1f, r / WEED_STRAIGHT)
                        val x = (root + s * 2 + bend * (weedReach - 1) * up.pow(WEED_BEND) + curl).roundToInt()
                        val y = tall - 1 - r
                        // No gap where it leans: a pixel in each column between.
                        while (r > 0 && last != x) {
                            last += if (x > last) 1 else -1
                            out[last, y + 1] = weed
                        }
                        last = x
                        val tip = r == high - 1
                        out[x, y] = if (tip) (if (glows && s == 0) weedGlow else weedLit) else weed
                        if (r > 1 && !tip && r % WEED_LEAF == 1) {
                            val side = if ((r / WEED_LEAF + s) % 2 == 0) -1 else 1
                            out[x + side, y] = if (side < 0) weedLit else weedDark
                        }
                    }
                }
            }
        }
    }

    private val weeds: List<Weed> =
        run {
            val spots =
                when {
                    tiny -> listOf(Triple(0f, TINY_WEED, 1))
                    small -> WEEDS.filterIndexed { i, _ -> i % 2 == 0 }
                    else -> WEEDS + extraWeeds()
                }
            spots
                .mapIndexed { i, (at, tall, stalks) ->
                    val x = if (tiny) width - 1 - width / TINY_WEED_IN else across(at)
                    Weed(
                        x,
                        drawWeed(sized(tall, 3), stalks, i % 2 == 0, 20L + i),
                        weedReach + 1,
                        hash(SWAY_SEEDS, i.toLong(), 21),
                    )
                }.filter { it.x in 0 until width && abs(it.x - lanternMiddle) > lantern.width / 2 + weedReach }
        }

    /** On a wide screen, seaweed out to the sides of the ruins too. */
    private fun extraWeeds(): List<Triple<Float, Int, Int>> {
        if (sceneLeft < EXTRA_WEED_ROOM) return emptyList()
        val left = (sceneLeft / 2f - sceneLeft) / sceneWide
        val right = (width - sceneLeft / 2f - sceneLeft) / sceneWide
        return listOf(Triple(left, EXTRA_WEED, 2), Triple(right, EXTRA_WEED - EXTRA_SHORTER, 1))
    }

    /** Every seaweed's looks, from swayed left to swayed right. */
    val weedLooks: List<List<Picture>> get() = weeds.map { it.looks }

    /** Where each seaweed's root is: its column and the sand's top row there. */
    val weedRoots: List<Pair<Int, Int>> get() = weeds.map { it.x to floorTop[it.x] }

    /** A seaweed's look at [step]: still, it stands straight; else it sways to and fro, a look at a time. */
    private fun weedLook(
        weed: Weed,
        step: Long,
        motion: BackdropMotion,
    ): Int {
        if (motion == BackdropMotion.Still) return WEED_LOOKS / 2
        val t = (step + weed.phase).toDouble()
        val wave = sin(2 * PI * t / WEED_STEPS) * WEED_MAIN + sin(2 * PI * t / WEED_RIPPLE) * WEED_FLUTTER
        return ((wave + 1) / 2 * (WEED_LOOKS - 1)).roundToInt().coerceIn(0, WEED_LOOKS - 1)
    }

    // ---- Bubbles and fish ----

    /** A bubble as it rises and grows: a dim speck, a brighter one, a little ring with a glint. */
    val bubbleLooks: List<Picture> =
        run {
            val rim = mixed(waterBands[1], BUBBLE_LIGHT, BUBBLE_RIM)
            val glint = mixed(waterBands[1], BUBBLE_LIGHT, BUBBLE_GLINT)
            val dim = mixed(waterBands[DEEP_BAND], BUBBLE_LIGHT, BUBBLE_DIM)
            val colors = mapOf('d' to dim, 'r' to rim, 'g' to glint)
            listOf(listOf("d"), listOf("r"), listOf("gr", "rr")).map { picture(colors, *it.toTypedArray()) }
        }

    /** The row a bubble pops on: just under the surface. */
    val popRow: Int = surface + 1

    /** How long a bubble takes to rise from the deepest crack and a while more: how often each comes up at most. */
    private val bubblePeriod =
        max(
            BUBBLE_PERIOD,
            ((vents.maxOfOrNull { it.second } ?: 0) - popRow) * BUBBLE_SLOW + BUBBLE_REST,
        )

    /** Bubbles from the [vents], [count] at most at a time: each rises, wobbling a little, and pops at the surface. */
    private fun MutableList<PlacedPicture>.bubbles(
        step: Long,
        count: Int,
    ) {
        if (vents.isEmpty()) return
        repeat(count) { i ->
            val n = i.toLong()
            val period = bubblePeriod + hash(bubblePeriod, n, 1)
            val shifted = step + hash(period, n, 2)
            val t = shifted % period
            val rise = shifted / period
            val (x0, y0) = vents[hash(vents.size, n, rise, 3)]
            val rows = y0 - popRow
            if (rows <= 0 || t >= rows.toLong() * BUBBLE_SLOW) return@repeat
            val up = (t / BUBBLE_SLOW).toInt()
            val wobble = (sin(2 * PI * t / (BUBBLE_WOBBLE + hash(BUBBLE_WOBBLE, n, 4))) * BUBBLE_SWING).roundToInt()
            val grown = up.toFloat() / rows
            val look =
                when {
                    grown < BUBBLE_SPECK -> 0
                    grown < BUBBLE_GROWN -> 1
                    else -> 2
                }
            val picture = bubbleLooks[look]
            add(PlacedPicture(picture, x0 + wobble, y0 - up - picture.height + 1, NEAR_LAYER))
        }
    }

    /** A fish facing right with its tail up and down, and the same facing left: a few pixels, silvery. */
    val fishLooks: List<Picture> =
        run {
            val back = under(FISH_BACK, FISH_HAZE)
            val colors = mapOf('B' to back, 'b' to under(FISH_BELLY, FISH_HAZE), 't' to back)
            val right = FISH.map { picture(colors, *it.toTypedArray()) }
            right + right.map { it.mirrored() }
        }

    /** The rows the school swims in: in open water over the far ruins, down past the tops of the near ones. */
    val fishRows: IntRange =
        (surface + (room * FISH_FROM).roundToInt()) until max(surface + 2, floorBase - (room * FISH_TO).roundToInt())

    /** How far the school reaches behind its leader. */
    private val schoolLength = SCHOOL.maxOf { it.first } + FISH_WIDE

    /** Now and then a small school of fish crosses from either side, behind the near ruins, its fish bobbing. */
    private fun MutableList<PlacedPicture>.fish(step: Long) {
        val span = width + schoolLength + FISH_MARGIN * 2
        val period = max(FISH_PERIOD, span * FISH_SLOW + FISH_REST)
        val cycle = step / period
        val along = (step % period).toInt()
        if (along >= span * FISH_SLOW) return
        val leftToRight = cycle % 2 == 0L
        val moved = along / FISH_SLOW
        val lead = if (leftToRight) moved - FISH_MARGIN else width + FISH_MARGIN - moved
        val row = fishRows.first + hash(max(1, fishRows.count()), cycle, 1)
        SCHOOL.forEachIndexed { i, (behind, below) ->
            val bob = (sin(2 * PI * (step + i * FISH_BOB / SCHOOL.size) / FISH_BOB) * FISH_BOB_ROWS).roundToInt()
            val tail = ((step / FISH_FLICK + i) % 2).toInt()
            val look = fishLooks[tail + if (leftToRight) 0 else FISH.size]
            val x = if (leftToRight) lead - behind - FISH_WIDE else lead + behind
            add(PlacedPicture(look, x, max(surface + 2, row + below + bob), MID_LAYER))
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
            val sea = if (calm) shaftLooks[shaftLook(step, motion)] else stillWater
            add(PlacedPicture(sea, 0, top, BackdropLayer.BEFORE_ALL))
            if (lively && !tiny) fish(step)
            // The chest lies under the seaweed, the diver walks in front of it.
            val playing = surpriseAt(step, surprise, lively, SURPRISE_PERIOD, SURPRISE_SEED)
            chest(playing.age(CHEST, step))
            weeds.forEach { weed ->
                val look = weed.looks[weedLook(weed, step, motion)]
                add(PlacedPicture(look, weed.x - weed.root, floorTop[weed.x] - look.height + 1, NEAR_LAYER))
            }
            if (calm) bubbles(step, if (lively) LIVELY_BUBBLES else CALM_BUBBLES)
            diver(playing.age(DIVER, step))
        }

    // ---- The surprises (#332) ----

    /** Its surprises, not on small screens: the diver walking across the sand, and the chest opening a crack. */
    override val surprises: Int get() = if (chestAt == null) 0 else 2

    override fun surpriseSteps(index: Int): Int = if (index == DIVER) walkSteps else chestSteps

    private val brass = lifted(BRASS, BRASS_MOON)
    private val brassLit = lifted(BRASS_LIT, BRASS_LIT_MOON)
    private val brassDark = lifted(BRASS_DARK, BRASS_DARK_MOON)
    private val faceplate = under(FACEPLATE, NEAR_HAZE)
    private val faceGlint = mixed(waterBands[1], BUBBLE_LIGHT, BUBBLE_GLINT)
    private val suit = lifted(SUIT, SUIT_MOON)
    private val suitShade = lifted(SUIT_SHADE, SUIT_SHADE_MOON)
    private val boot = lifted(BOOT, BOOT_MOON)

    private fun diverLook(rows: List<String>): Picture =
        picture(
            mapOf(
                'B' to brassLit,
                'b' to brass,
                'o' to brassDark,
                'w' to faceplate,
                'g' to faceGlint,
                'S' to suit,
                's' to suitShade,
                'K' to boot,
            ),
            *rows.toTypedArray(),
        )

    /**
     * A diver in an old brass helmet, our own: a round helmet with a small round window, a canvas suit, a weight belt
     * and heavy boots. Walking to the left, two strides; facing us, its window round; then walking back to the right.
     */
    val diverLooks: List<Picture> =
        listOf(DIVER_STRIDE_OPEN, DIVER_STRIDE_SHUT, DIVER_FRONT)
            .map { diverLook(it) }
            .let { it + it.take(2).map { look -> look.mirrored() } }

    /** A bubble the diver or the chest lets out, as it rises and grows: a speck, a dot, a little ring with a glint. */
    val gushLooks: List<Picture> =
        run {
            val rim = mixed(waterBands[1], BUBBLE_LIGHT, BUBBLE_GLINT)
            val glint = mixed(waterBands[1], BUBBLE_LIGHT, GUSH_GLINT)
            val colors = mapOf('r' to rim, 'g' to glint)
            listOf(
                listOf("r"),
                listOf("gr", "rr"),
                listOf(".g.", "r.r", ".r."),
            ).map { picture(colors, *it.toTypedArray()) }
        }

    /** Where the diver walks in from, where it stops, how long its walk takes there and back. */
    private val walkFrom = width + 1
    private val stopX = across(STOP_AT) - diverLooks[0].width / 2
    private val walkIn = max(0, walkFrom - stopX)
    private val walkSteps = walkIn * 2 * WALK_SLOW + STOP_STEPS

    /** The row the diver's boots stand on at [x]: the sand's top under them, where it is highest. */
    private fun standing(x: Int): Int =
        (x + 1 until x + diverLooks[0].width - 1).minOf { floorTop[it.coerceIn(0, width - 1)] }

    /**
     * The diver [t] steps after the surprise began, if it did: it walks in slowly along the sand from the right,
     * stops, turns to us and lets out a few bubbles, turns and walks back out to the right, away from home's app names.
     */
    private fun MutableList<PlacedPicture>.diver(t: Long) {
        if (t !in 0 until walkSteps) return
        val inSteps = walkIn * WALK_SLOW.toLong()
        val look: Picture
        val x: Int
        when {
            t < inSteps -> {
                look = diverLooks[((t / STRIDE_STEPS) % 2).toInt()]
                x = walkFrom - (t / WALK_SLOW).toInt()
            }

            t < inSteps + STOP_STEPS -> {
                look = diverLooks[FRONT_LOOK]
                x = stopX
            }

            else -> {
                val back = t - inSteps - STOP_STEPS
                look = diverLooks[BACK_LOOKS + ((back / STRIDE_STEPS) % 2).toInt()]
                x = stopX + (back / WALK_SLOW).toInt()
            }
        }
        val y = standing(x) - look.height + 1
        add(PlacedPicture(look, x, y, NEAR_LAYER))
        // Its bubbles, out of the valve on its helmet as it stands.
        val since = t - inSteps
        repeat(DIVER_BUBBLES) { i ->
            rising(since - i * DIVER_BUBBLE_EVERY, stopX + diverLooks[0].width / 2 + 1, y, i)
        }
    }

    /** A bubble let out [t] steps ago at [x], [y], if it was: it rises, wobbling and growing, and pops at the surface. */
    private fun MutableList<PlacedPicture>.rising(
        t: Long,
        x: Int,
        y: Int,
        n: Int,
    ) {
        // Up until its biggest look's top reaches the row where it pops, under the surface.
        val rows = y - popRow - gushLooks.last().height + 2
        if (t < 0 || t >= rows.toLong() * GUSH_SLOW) return
        val up = (t / GUSH_SLOW).toInt()
        val wobble = (sin(2 * PI * (t + n * GUSH_PHASE) / BUBBLE_WOBBLE) * BUBBLE_SWING).roundToInt()
        val look = gushLooks[min(gushLooks.size - 1, up * gushLooks.size * 2 / max(1, rows))]
        add(PlacedPicture(look, x + wobble - look.width / 2, y - up - look.height + 1, NEAR_LAYER))
    }

    /** The chest's lid shut, and lifted a pixel and two, the dark inside showing, and its gold. */
    val chestLooks: List<Picture> =
        listOf(CHEST_LID, CHEST_LID + CHEST_CRACK.take(1), CHEST_LID + CHEST_CRACK).map {
            picture(chestColors, *it.toTypedArray())
        }

    /** How long the chest's surprise lasts: until its last bubble has reached the surface, and a moment more. */
    private val chestSteps: Int =
        chestAt?.let { (_, y) -> (SHUT_AT + (y - 1 - popRow) * GUSH_SLOW).toInt() + CHEST_REST } ?: 0

    /** The glint of the gold: a small twinkle and a bigger one. */
    val glintLooks: List<Picture> =
        GLINTS.map { rows ->
            picture(mapOf('Y' to SkySprites.textSafe(Color(GLINT)).toArgb(), 'y' to gold), *rows.toTypedArray())
        }

    /**
     * The chest [t] steps after the surprise began, if it did: its lid rattles, lifts a crack, a gush of bubbles comes
     * out and the gold inside glints; then the lid drops shut, its bubbles rising on to the surface.
     */
    private fun MutableList<PlacedPicture>.chest(t: Long) {
        val (x, y) = chestAt ?: return
        if (t !in 0 until chestSteps) return
        // How far its lid is lifted, 0 shut; shut, it is drawn on all the same, over the chest the ruins have.
        val lifted =
            when {
                t < RATTLE_STEPS -> ((t / RATTLE_EVERY) % 2).toInt()
                t < SHUT_AT -> 2
                t < SHUT_AT + RATTLE_EVERY -> 1
                else -> 0
            }
        add(PlacedPicture(chestLooks[lifted], x, y - lifted, NEAR_LAYER))
        val middle = x + chestLooks[0].width / 2
        repeat(CHEST_BUBBLES) { i ->
            val at = RATTLE_STEPS + i * CHEST_BUBBLE_EVERY + hash(CHEST_BUBBLE_EVERY.toInt(), i.toLong(), CHEST_SEED)
            if (at < SHUT_AT) rising(t - at, middle - 3 + hash(7, i.toLong(), CHEST_SEED + 1), y - 1, i)
        }
        if (lifted == 2 && (t / GLINT_STEPS) % GLINT_EVERY < 2) {
            val glint = glintLooks[((t / GLINT_STEPS) % 2).toInt()]
            val gx = x + CHEST_GLINT_X - glint.width / 2
            add(PlacedPicture(glint, gx, y - 1 - glint.height / 2, NEAR_LAYER))
        }
    }

    private companion object {
        const val QUIET_SHARE = 0.08f
        const val MIN_QUIET = 3
        const val PERCENT = 100f
        const val NOISE = 1000
        const val FIELD_OFFSET = 1000f
        const val BAYER_CELLS = 16f
        val BAYER = Dither.bayerMatrix(4)
        const val HALF_TURN = 180f
        const val ROUND = 1.05f
        const val ROUNDING = 0.3f

        /** A phone's rows over the quiet bottom: the ruins are drawn at full size there. */
        const val FULL_ROOM = 112f
        const val MIN_SCALE = 0.3f
        const val MAX_SCALE = 1.15f

        const val TINY_WIDTH = 30
        const val TINY_ROOM = 18
        const val SMALL_WIDTH = 100
        const val SMALL_ROOM = 45

        /** The ruins keep to this many columns in the middle of a wide screen. */
        const val MAX_SCENE = 170

        /** The sand's share of the rows over the quiet bottom; its dunes, in rows either way, and their cells. */
        const val FLOOR_SHARE = 0.1f
        const val DUNE_ROWS = 3
        const val DUNE_RIPPLE = 2
        const val DUNE_CELL = 30
        const val RIPPLE_CELL = 7
        const val RIPPLE_ROWS = 3
        const val RIPPLE_GAP = 11
        const val RIPPLE_DASH = 3
        const val RIPPLE_SHIFT = 7
        const val LIT_CHANCE = 4

        /** The water, from the light in the shafts to the deep: how much of the deep sea is in the sky's colour. */
        const val DEEP_SEA = 0xFF0A2630L
        val WATER_DEPTHS = listOf(0.3f, 0.42f, 0.52f, 0.6f, 0.68f)
        const val DEEP_BAND = 3

        /** How the colour is damped: from what saturation, and how much of the rest stays. */
        const val MUTE_FROM = 0.16f
        const val MUTE_KEEP = 0.35f
        const val WATER_KEEP = 0.25f

        /** How far the near ruins, the dunes and the far ruins are hazed into the water. */
        const val NEAR_HAZE = 0.22f
        const val MID_HAZE = 0.45f
        const val FAR_HAZE = 0.66f

        /** Stone from lit to its cracks; weed on it; sand; rocks; seaweed. */
        val STONE = listOf(0xFFA59C88, 0xFF8E8676, 0xFF7A7366, 0xFF5E5950, 0xFF46433E)
        const val ALGAE = 0xFF5E7448L
        const val ALGAE_REACH = 0.3f
        const val ALGAE_CHANCE = 4
        const val SAND_LIT = 0xFFA89A76L
        const val SAND = 0xFF8E8264L
        const val SAND_SHADE = 0xFF766C54L
        const val SAND_DEEP = 0xFF5C5442L
        const val CRACK = 0xFF3E3A32L
        val ROCK = listOf(0xFF7E7E76, 0xFF65665F, 0xFF4E504B)
        const val ROCK_SHADE = 0.45f
        const val WEED = 0xFF4A6A3AL
        const val WEED_LIT = 0xFF64864AL
        const val WEED_DARK = 0xFF36502EL
        const val WEED_GLOW = 0xFF6EE8C4L

        /** The lantern's crystal lit and unlit, the light on its posts, and its glow on the water around. */
        const val LAMP = 0xFFFFE27AL
        const val LAMP_UNLIT = 0xFF6C7468L
        const val LAMP_DIM = 0xFF9A7A48L
        const val HALO_LIGHT = 30
        const val HALO_REACH = 4
        const val HALO_DENSITY = 0.8f
        const val LANTERN_CRYSTAL = 2
        val LANTERN = listOf("..a..", ".abc.", ".gLg.", ".gLg.", "abbbc")

        /** The pillars: how wide, how tall, where across the scene, how far apart, how much sand drifts on them. */
        const val PILLAR_WIDE = 5
        const val THIN_WIDE = 4
        const val TALL_AT = 0.42f
        const val SMALL_TALL_AT = 0.1f
        const val TALL = 38
        const val ARCH_SPAN = 20
        const val ARCH_THICK = 5
        const val KEEP_LEFT = 4
        const val KEEP_RIGHT = 2
        const val TOPPLED_AT = 0.04f
        const val STUMP_TALL = 8
        const val SMALL_ARCH_AT = 0.7f
        const val SMALL_ARCH_TALL = 20
        const val SMALL_ARCH_SPAN = 13
        const val SMALL_ARCH_THICK = 3
        const val LANTERN_AT = 0.93f
        const val LANTERN_TALL = 9
        const val LANTERN_MARGIN = 3
        const val DRIFT = 3
        const val DEEP_DRIFT = 5
        const val DRIFT_REACH = 6
        const val BREAK_SLOPE = 3
        const val BREAK_JAG = 3
        const val CHIP_CHANCE = 9
        const val CRACK_LEAST = 10
        const val CRACK_LENGTH = 4

        /** The arches: how ragged a broken one is, its stones, their joints, and where its top catches the light. */
        const val VOUSSOIRS = 9
        const val JOINT = 0.8f
        const val LIT_ANGLE = 40f

        /** The toppled pillar's drums, longest first; the arch's fallen stones, out to the left of its right pillar. */
        val DRUMS = listOf(8, 7, 6)
        const val DRUM_PITS = 9
        const val FALLEN_A = 5
        const val FALLEN_B = 9
        const val FALLEN_C = 15

        /** Boulders on the sand: where across the scene, and how big. */
        val BOULDERS = listOf(0.02f to 5, 0.69f to 3)

        /** Cracks bubbles come up from: where across the scene, and from what size on there is one (0 tiny). */
        val VENTS = listOf(0.27f to 1, 0.08f to 1, 0.52f to 2, 0.8f to 2, 0.25f to 0)

        /** The far ruins: how far up behind the sand, their dunes, how far apart, and their sizes. */
        const val FAR_UP = 20
        const val FAR_DUNE = 5
        const val FAR_DUNE_CELL = 40
        const val FAR_SEED = 31L
        const val FAR_GAP = 55
        const val FAR_KINDS = 3
        const val FAR_COLUMNS = 4
        const val FAR_COLUMN_GAP = 5
        const val FAR_COLUMN_TALL = 13
        const val FAR_DOME = 7
        const val FAR_DRUM = 3
        const val HOLE_FROM = 25.0
        const val HOLE_TO = 65.0
        const val FAR_TOWER_WIDE = 5
        const val FAR_TOWER_TALL = 17

        /** The dunes nearer, and the stubs and blocks on them. */
        const val MID_UP = 7
        const val MID_DUNE = 4
        const val MID_DUNE_CELL = 30
        const val MID_SEED = 47L
        const val MID_GAP = 42
        const val MID_BLOCK = 5
        const val MID_STUB_WIDE = 3
        const val MID_STUB_TALL = 7
        const val MID_STUB_SPREAD = 5

        /** The shafts: how far apart and how wide, how they slant and widen, how far down they reach, their light. */
        const val SHAFT_GAP = 40
        const val SHAFT_LEAST_GAP = 14
        const val SHAFT_WIDE = 6
        const val SHAFT_SPREAD = 5
        const val SHAFT_LEAD = 0.8f
        const val SHAFT_SLANT = 3
        const val SHAFT_WIDEN = 10
        const val SHAFT_REACH = 0.9f
        const val SHAFT_GAIN = 1.6f
        const val SHAFT_FAINTEST = 0.6f

        /** How the shafts sway: their looks, how far apart, and how slowly. */
        const val SHAFT_LOOKS = 7
        const val SWAY_PIXELS = 0.7f
        const val SWAY_TOP = 0.4f
        const val SWAY_STEPS = 260.0
        const val SWAY_RIPPLE_STEPS = 97.0
        const val SWAY_MAIN = 0.75
        const val SWAY_RIPPLE = 0.25

        /** The surface's crests: their waves' length, how they move per look, and how much of them is crest. */
        const val CREST_WAVE = 9.0
        const val CREST_LONG = 3.7
        const val CREST_SHIFT = 0.8
        const val CREST_HIGH = 0.55

        /** The seaweed: where across the scene, how tall, how many stalks; how it bends, curls and sways. */
        val WEEDS =
            listOf(
                Triple(0.04f, 24, 2),
                Triple(0.21f, 13, 1),
                Triple(0.35f, 17, 2),
                Triple(0.6f, 11, 1),
                Triple(0.8f, 19, 2),
                Triple(0.995f, 15, 1),
            )
        const val TINY_WEED = 8
        const val TINY_WEED_IN = 8
        const val EXTRA_WEED = 20
        const val EXTRA_SHORTER = 4
        const val EXTRA_WEED_ROOM = 20
        const val WEED_LOOKS = 7
        const val WEED_SWAY = 3
        const val WEED_SHORTER = 4
        const val WEED_CURL = 0.45f
        const val WEED_WAVE = 0.7f
        const val WEED_STRAIGHT = 4f
        const val WEED_BEND = 1.5f
        const val WEED_LEAF = 3
        const val WEED_STEPS = 200.0
        const val WEED_RIPPLE = 53.0
        const val WEED_MAIN = 0.8
        const val WEED_FLUTTER = 0.2
        const val SWAY_SEEDS = 1000

        /** Bubbles: how many at a time, how often, how slowly they rise, how they wobble and when they grow. */
        const val CALM_BUBBLES = 4
        const val LIVELY_BUBBLES = 9
        const val BUBBLE_PERIOD = 260
        const val BUBBLE_SLOW = 2
        const val BUBBLE_REST = 40
        const val BUBBLE_WOBBLE = 24
        const val BUBBLE_SWING = 0.8
        const val BUBBLE_SPECK = 0.25f
        const val BUBBLE_GROWN = 0.6f
        const val BUBBLE_LIGHT = 0xFFE8F4FF.toInt()
        const val BUBBLE_RIM = 45
        const val BUBBLE_GLINT = 80
        const val BUBBLE_DIM = 35

        /** The fish: colours, their shapes facing right, the school's places behind and below its leader. */
        const val FISH_BACK = 0xFF5E7684L
        const val FISH_BELLY = 0xFFB8C8CCL
        const val FISH_HAZE = 0.2f
        val FISH =
            listOf(
                listOf("t.BBB.", "ttbbbb", "t.bbb."),
                listOf("..BBB.", "ttbbbb", "..bbb."),
            )
        const val FISH_WIDE = 6
        val SCHOOL = listOf(0 to 0, 8 to -4, 7 to 4, 15 to 0, 17 to -6, 22 to 3)
        const val FISH_FROM = 0.3f
        const val FISH_TO = 0.32f
        const val FISH_PERIOD = 1_200
        const val FISH_REST = 300
        const val FISH_MARGIN = 6
        const val FISH_SLOW = 2
        const val FISH_FLICK = 3
        const val FISH_BOB = 48
        const val FISH_BOB_ROWS = 1.2

        /**
         * The surprises (#332): their indices, how often one comes while lively, each in turn (a few times an hour),
         * and when in that time; how far a dark night lifts their colours towards the moon's light.
         */
        const val DIVER = 0
        const val CHEST = 1
        const val SURPRISE_PERIOD = 4_400L
        const val SURPRISE_SEED = 45L
        const val NIGHT_LIFT = 0.4f

        /** The diver's colours: its brass helmet, the window in it, its canvas suit and boots; and in moonlight. */
        const val BRASS_LIT = 0xFFE0AE58L
        const val BRASS_LIT_MOON = 0xFFF0D090L
        const val BRASS = 0xFFB07C34L
        const val BRASS_MOON = 0xFFC8A060L
        const val BRASS_DARK = 0xFF6E4A22L
        const val BRASS_DARK_MOON = 0xFF7A6040L
        const val FACEPLATE = 0xFF1E3036L
        const val SUIT = 0xFFB4AE98L
        const val SUIT_MOON = 0xFFC8C8C0L
        const val SUIT_SHADE = 0xFF847E6CL
        const val SUIT_SHADE_MOON = 0xFF8E909AL
        const val BOOT = 0xFF3C3630L
        const val BOOT_MOON = 0xFF4A4C58L

        /**
         * How the diver walks: where it stops, as a share of the scene; steps a pixel, steps a stride; how long it
         * stands, and its looks there and walking back; its bubbles, how many and how far apart.
         */
        const val STOP_AT = 0.6f
        const val WALK_SLOW = 2
        const val STRIDE_STEPS = 6L
        const val STOP_STEPS = 48
        const val FRONT_LOOK = 2
        const val BACK_LOOKS = 3
        const val DIVER_BUBBLES = 4
        const val DIVER_BUBBLE_EVERY = 7L

        /** The bubbles: steps a pixel as they rise, their wobble's phase apart, and how bright a ring's glint. */
        const val GUSH_SLOW = 1
        const val GUSH_PHASE = 7
        const val GUSH_GLINT = 95

        /** The diver walking to the left, two strides, and facing us. */
        val DIVER_STRIDE_OPEN =
            listOf(
                "...obbo..",
                "..obBBbo.",
                ".obwwBBbo",
                ".owgwwBbo",
                ".owwwwBbo",
                "..obwbbo.",
                "...oooo..",
                "..sSSSSs.",
                ".SSSSSSSs",
                "..sSSSSs.",
                "..ooooo..",
                "..sSS.Ss.",
                "..sS..sS.",
                ".KKK..KKK",
            )
        val DIVER_STRIDE_SHUT =
            DIVER_STRIDE_OPEN.take(11) +
                listOf(
                    "...sSSs..",
                    "...sSSs..",
                    "..KKKKK..",
                )
        val DIVER_FRONT =
            listOf(
                "..obbbo..",
                ".obBBBbo.",
                "obBwwwBbo",
                "obwgwwwbo",
                "obwwwwwbo",
                "obBwwwbbo",
                ".obbbbbo.",
                "..ooooo..",
                ".sSSSSSs.",
                "sSSSSSSSs",
                "S.sSSSs.S",
                "..ooooo..",
                "..sS.Ss..",
                "..sS.Ss..",
                ".KKK.KKK.",
            )

        /** The chest: where across the scene, how far sunk in the sand; its wood, iron and gold, and in moonlight. */
        const val CHEST_AT = 0.77f
        const val CHEST_SUNK = 1
        const val CHEST_LIT = 0xFFA87844L
        const val CHEST_LIT_MOON = 0xFFB4A088L
        const val CHEST_WOOD = 0xFF7A5230L
        const val CHEST_WOOD_MOON = 0xFF8A7C6CL
        const val CHEST_DARK = 0xFF4A3220L
        const val CHEST_DARK_MOON = 0xFF5A5250L
        const val CHEST_IRON = 0xFF5A5C60L
        const val CHEST_IRON_MOON = 0xFF7A7E8AL
        const val CHEST_INSIDE = 0xFF141010L
        const val GOLD = 0xFFFFD050L
        const val GOLD_DEEP = 0xFFC8902CL
        const val GLINT = 0xFFFFF4C0L

        /**
         * The chest's surprise: how long it stays on once its bubbles are up; how long its lid rattles and how fast;
         * when it drops shut; its bubbles, how many and how far apart; how often the gold glints, and where.
         */
        const val CHEST_REST = 8
        const val RATTLE_STEPS = 12L
        const val RATTLE_EVERY = 3L
        const val SHUT_AT = 80L
        const val CHEST_BUBBLES = 8
        const val CHEST_BUBBLE_EVERY = 7L
        const val CHEST_SEED = 53L
        const val GLINT_STEPS = 3L
        const val GLINT_EVERY = 6L
        const val CHEST_GLINT_X = 7

        /** The chest: its lid with the iron rim and the hasp; its body with the lock; the crack, dark and gold. */
        val CHEST_LID =
            listOf(
                ".dwwwwwwwwd.",
                "dSSiSSSSiSSd",
                "iiiiiYYiiiii",
            )
        val CHEST_BODY =
            listOf(
                "dwwiwYYwiwwd",
                "dwwiwkkwiwwd",
                "dwwiwwwwiwwd",
                "dddddddddddd",
            )
        val CHEST_CRACK =
            listOf(
                "dkkYkkkkyYkd",
                "dkYyYkYYyYYd",
            )

        /** The gold's glint: a small twinkle and a bigger one. */
        val GLINTS =
            listOf(
                listOf(".y.", "yYy", ".y."),
                listOf("..y..", "..Y..", "yYYYy", "..Y..", "..y.."),
            )

        /** The layers the moving pictures lie over: the far ruins, the dunes and the near ruins. */
        const val MID_LAYER = 1
        const val NEAR_LAYER = 2
    }
}

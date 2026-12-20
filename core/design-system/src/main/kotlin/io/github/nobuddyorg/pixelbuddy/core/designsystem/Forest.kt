package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.NEAR
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The forest (#308), as the first level of a jump-and-run has it, with an elven air: far off a hazy line of round
 * treetops with a deeper wood below it, then a row of tall firs, then big round-crowned trees, and in front old trunks
 * with flaring roots and furrowed bark under a canopy that hangs vines; on the mossy ground mushrooms, ferns, a mossy
 * stone and an old stone arch with a lantern hanging in it and a rune on its keystone; in a little sunlit clearing in
 * the middle of the floor a plain sword stands in a mossy stone. At dusk a big moon rises behind the trees, as the
 * sky has none of its own then; on a dark night the sky's moon, high up, catches the trees' edges; by day the sun's
 * rays slant down through the far wood and the firs. Calm, fireflies drift
 * and glow at dusk and at night, the moon's halo breathes and by day motes of dust float down the rays; lively, leaves
 * come loose from the canopy and tumble down, and very rarely a small adventurer in a hooded cloak walks in, pulls the
 * sword out of its stone, holds it up high in a beam of light with a glint on its blade, puts it back and walks
 * off. The trees stand still, so the sun's rays keep their place on them and the big trees' crowns never cross the
 * moon.
 * Our own drawing: no game's or film's forest, characters or art.
 */
internal class Forest(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the mossy arch between the big trunks. */
    override val focus: BackdropFocus = BackdropFocus(0.45f, 0.7f, 0.95f, 0.89f)

    private val width = area.width
    private val height = area.height

    // ---- Rows ----

    /** Just below the middle of the screen: the moon rises from here, where it stood before the forest moved down. */
    private val skyTop: Int = height / 2 + 1

    /**
     * The first row of the quiet bottom, kept still and plain behind the search hint: thin, so the forest stands low
     * and little of it is bare soil.
     */
    private val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /**
     * The first row the world may use: just below the middle of the screen, and lower by as much as the quiet bottom
     * is thinner than it once was, so the whole forest moves down rather than growing taller.
     */
    private val top: Int =
        skyTop + lowered(QUIET_SHARE, MIN_QUIET)

    /** The mossy ground's top, a little over the quiet bottom. */
    private val floor: Int = quiet - ((quiet - top) / FLOOR_SHARE).coerceIn(1, FLOOR_UP)

    /** The rows the trees have, from [top] down to the ground. */
    private val room: Int = max(1, floor - top)

    /** How big the trees are drawn: 1 on a phone, less where there is less room. */
    private val scale: Float = (room.toFloat() / FULL_ROOM).coerceAtMost(1f)

    /** The smallest previews get a few shapes only; smaller screens a smaller arch and no stone or mushrooms. */
    private val tiny = width < TINY_WIDTH || room < TINY_ROOM
    private val small = !tiny && (width < SMALL_WIDTH || room < SMALL_ROOM)

    /** [full] pixels as big as the room allows, at least [least]. */
    private fun sized(
        full: Int,
        least: Int = 1,
    ): Int = max(least, (full * scale).roundToInt())

    /** The row [share] of the way down from [top] to the ground. */
    private fun row(share: Float): Int = top + (room * share).roundToInt()

    /** The column [at] (0 to 1) across the scene: the width, but on a wide screen it keeps together in the middle. */
    private fun across(at: Float): Int = (width / 2f + (at - 0.5f) * min(width, MAX_SCENE)).roundToInt()

    // ---- Colours ----

    /** Each colour of the scenery with what it was before the light and the haze: by day the rays brighten these. */
    private val raws = HashMap<Int, Pair<Long, Float>>()

    /** [argb] as the world's light makes it, [haze] far off: [BackdropTones.scenery], kept in [raws]. */
    private fun scenery(
        argb: Long,
        haze: Float = NEAR,
    ): Int = tones.scenery(argb, haze).also { raws.putIfAbsent(it, argb to haze) }

    /** [argb], as the world's light already makes it, in [gain] of the sun's light, if it is the scenery's. */
    private fun sunlit(
        argb: Int,
        gain: Float,
    ): Int? = raws[argb]?.let { (raw, haze) -> tones.scenery(mixed(raw, SUN, gain), haze) }

    /**
     * How much of the moon's light the edges catch on a dark night: all of it under a moonlit blue horizon, less under
     * a black one, so that the rims don't draw a bright wire round a scene gone nearly black.
     */
    private val moonlight =
        (Color(tones.glow(0xFF000000, 1f, 0f)).luminance() / MOONLIT_HORIZON).coerceIn(LEAST_MOONLIGHT, 1f)

    /**
     * [argb] as the world's light makes it, [haze] far off; on a dark night lit towards [moon], as the moon lights the
     * edges that face it.
     */
    private fun moonlit(
        argb: Long,
        moon: Long,
        haze: Float = NEAR,
    ): Int =
        if (tones.dark) {
            SkySprites.textSafe(SkySprites.mix(Color(scenery(argb, haze)), Color(moon), moonlight)).toArgb()
        } else {
            scenery(argb, haze)
        }

    /** A layer's leaves: their colour, the edges the light catches, their shaded undersides and the brightest tips. */
    private class Leaves(
        val body: Int,
        val lit: Int,
        val shade: Int,
        val tip: Int,
    )

    /** A layer's bark: its colour, its lit edge, its shaded edge and its furrows. */
    private class Bark(
        val body: Int,
        val lit: Int,
        val shade: Int,
        val furrow: Int,
    )

    private val farTree = scenery(FAR_TREE, FAR)
    private val farLit = moonlit(FAR_LIT, 0xFF3A4868, FAR)
    private val farDeep = scenery(FAR_DEEP, FAR_DEEP_HAZE)
    private val farDeepLit = moonlit(FAR_DEEP_LIT, 0xFF34405E, FAR_DEEP_HAZE)

    private val midLeaves =
        Leaves(
            scenery(0xFF2C4C3A, MIDDLE),
            moonlit(0xFF40684C, 0xFF34426A, MIDDLE),
            scenery(0xFF223E30, MIDDLE),
            moonlit(0xFF4C7A54, 0xFF3A4A74, MIDDLE),
        )
    private val midBark = scenery(0xFF3A342E, MIDDLE)
    private val midGround = scenery(0xFF2C4630, MIDDLE)
    private val midGroundLit = moonlit(0xFF3A5A3A, 0xFF2E3A58, MIDDLE)

    private val nearMidLeaves =
        Leaves(
            scenery(0xFF24422C, NEAR_MIDDLE),
            moonlit(0xFF36603A, 0xFF303C60, NEAR_MIDDLE),
            scenery(0xFF1A3222, NEAR_MIDDLE),
            moonlit(0xFF4A7844, 0xFF36446E, NEAR_MIDDLE),
        )
    private val nearMidBark =
        Bark(
            scenery(0xFF382C26, NEAR_MIDDLE),
            moonlit(0xFF504034, 0xFF363E5A, NEAR_MIDDLE),
            scenery(0xFF2A221E, NEAR_MIDDLE),
            scenery(0xFF241C18, NEAR_MIDDLE),
        )
    private val nearMidGround = scenery(0xFF263E26, NEAR_MIDDLE)
    private val nearMidGroundLit = moonlit(0xFF36562E, 0xFF323E5E, NEAR_MIDDLE)
    private val nearMidVine = scenery(0xFF2C562E, NEAR_MIDDLE)

    private val nearLeaves =
        Leaves(
            scenery(0xFF1C3824),
            moonlit(0xFF2E5634, 0xFF3C4A78),
            scenery(0xFF132A1A),
            moonlit(0xFF44723C, 0xFF4E5E8E),
        )
    private val nearBark =
        Bark(
            scenery(0xFF3C2E26),
            moonlit(0xFF5A4636, 0xFF464E6E),
            scenery(0xFF2A201A),
            scenery(0xFF1E1612),
        )
    private val knot = scenery(0xFF140E0C)
    private val moss = scenery(0xFF3A6430)
    private val mossLit = moonlit(0xFF56843A, 0xFF44587C)
    private val mossShade = scenery(0xFF2A4A24)
    private val soil = scenery(0xFF2C2218)
    private val soilDark = scenery(0xFF1C1610)
    private val vine = scenery(0xFF2C582C)
    private val vineLeaf = moonlit(0xFF467C36, 0xFF42587E)
    private val outline = scenery(0xFF141A12)
    private val stone = scenery(0xFF767E72)
    private val stoneLit = moonlit(0xFF9AA294, 0xFF6E7CA2)
    private val stoneShade = scenery(0xFF545A52)
    private val rune = tones.lamp(0xFF8CF0F0, 0xFF545A52)
    private val iron = scenery(0xFF2A2620)
    private val lantern = tones.lamp(LANTERN_LIGHT, 0xFF6A6A58)
    private val lanternWarm = tones.lamp(0xFFE0A040, 0xFF4E4E44)
    private val cap = scenery(0xFFA04830)
    private val capLit = moonlit(0xFFCC6E46, 0xFF7A6488)
    private val spot = moonlit(0xFFE8DCC0, 0xFF8890B4)
    private val stem = moonlit(0xFFD8CCB0, 0xFF6C7494)
    private val stemShade = scenery(0xFFA89C84)
    private val fern = scenery(0xFF367034)
    private val fernLit = moonlit(0xFF5A9244, 0xFF44608A)

    // Falling leaves stay a pale gold under the moon, so they show against the blue-green wood.
    private val leaf = moonlit(0xFFB4A43C, 0xFF7A765A)
    private val leafLit = moonlit(0xFFE4D26C, 0xFF9C9672)
    private val leafShade = moonlit(0xFF86762C, 0xFF54503C)
    private val fireflyCore = tones.lamp(0xFFF6FFB8, 0xFF000000)
    private val fireflyGlow = tones.lamp(0xFFB8E060, 0xFF000000)
    private val fireflyDim = tones.lamp(0xFF6A8A3A, 0xFF000000)

    // ---- Shapes ----

    /** Whether [x], [y] lies in a disc round [cx], [cy] of [radius]: a little fuller than a true circle. */
    private fun inDisc(
        x: Float,
        y: Float,
        cx: Float,
        cy: Float,
        radius: Float,
    ): Boolean {
        val dx = x - cx
        val dy = y - cy
        return dx * dx + dy * dy <= radius * radius + radius * ROUND
    }

    /** A clump of leaves: its middle, its radius, and the seed its ragged edge comes from. */
    private class Clump(
        val x: Float,
        val y: Float,
        val radius: Float,
        val seed: Long,
    )

    /** Whether [x], [y] lies in [clump], whose edge is ragged, as leaves are: a little in and out all round. */
    private fun inClump(
        x: Float,
        y: Float,
        clump: Clump,
    ): Boolean {
        val dx = x - clump.x
        val dy = y - clump.y
        val nicks = max(NICKS, (2 * PI * clump.radius / NICK).toInt())
        val nick = ((atan2(dy, dx) + PI) / (2 * PI) * nicks).toInt()
        val ragged = clump.radius + (hash(3, clump.seed, nick.toLong()) - 1) * RAGGED
        return dx * dx + dy * dy <= ragged * ragged + ragged * ROUND
    }

    /**
     * Clumps of leaves about [radius] across each way round [cx], [cy] of [out]: round a middle one, flatter
     * underneath, drawn from the bottom up so each clump's shaded underside lies over the one below it, the way a
     * tree's leaves layer; a few leaves glint on the clumps. Its outer edge is left to [rim].
     */
    private fun leafy(
        out: Picture,
        cx: Int,
        cy: Int,
        radius: Int,
        seed: Long,
        leaves: Leaves,
    ) {
        val c = radius + MARGIN
        val count = CLUMPS + radius / CLUMP_EVERY
        val turn = hash(CLUMP_TURNS, seed) * 2 * PI / CLUMP_TURNS / count
        val clumps =
            listOf(Clump(0f, 0f, radius * CORE, seed * PRIME)) +
                List(count) { k ->
                    val r = radius * (CLUMP + hash(CLUMP_SPREAD, seed, k.toLong()) / PERCENT)
                    val a = turn + 2 * PI * k / count
                    val d = radius - r
                    val dy = -cos(a).toFloat() * d
                    Clump(sin(a).toFloat() * d, if (dy > 0) dy * FLAT else dy, r, seed * PRIME + k + 1)
                }
        clumps.sortedByDescending { it.y }.forEach { clump ->
            val under = max(1f, clump.radius / UNDER_SHARE)
            for (dy in -c..c) {
                for (dx in -c..c) {
                    val px = dx.toFloat()
                    val py = dy.toFloat()
                    if (!inClump(px, py, clump)) continue
                    out[cx + dx, cy + dy] =
                        if (!inClump(px - under / 2, py + under, clump)) leaves.shade else leaves.body
                }
            }
            // A glint or two on its upper left.
            if (radius >= GLINT_RADIUS && !tones.dark) {
                val r = max(1, clump.radius.toInt())
                repeat(GLINTS) { g ->
                    val x = cx + (clump.x - clump.radius / 2).roundToInt() + hash(r, clump.seed, g.toLong())
                    val y = cy + (clump.y - clump.radius / 2).roundToInt() + hash(max(1, r / 2), clump.seed, g + 5L)
                    if (out[x, y] == leaves.body && out[x + 1, y] == leaves.body) {
                        out[x, y] = leaves.lit
                        out[x + 1, y] = leaves.lit
                    }
                }
            }
        }
    }

    /**
     * The outer edge of the leaves in [out]: along the top the light catches its tips, down the left it catches it a
     * little less, and its underside is in shade.
     */
    private fun rim(
        out: Picture,
        leaves: Leaves,
    ) {
        val filled = out.pixels.copyOf()
        val at = { x: Int, y: Int ->
            x in 0 until out.width && y in 0 until out.height && filled[y * out.width + x] != 0
        }
        for (y in 0 until out.height) {
            for (x in 0 until out.width) {
                if (!at(x, y)) continue
                when {
                    !at(x, y - 1) -> out[x, y] = leaves.tip
                    !at(x, y + 1) -> out[x, y] = leaves.shade
                    !at(x - 1, y) -> out[x, y] = leaves.lit
                }
            }
        }
    }

    /** A leafy crown about [radius] across each way, with its [rim]: [leafy] in a picture of its own. */
    private fun crown(
        radius: Int,
        seed: Long,
        leaves: Leaves,
    ): Picture {
        val size = (radius + MARGIN) * 2 + 1
        val out = Picture(size, size)
        leafy(out, size / 2, size / 2, radius, seed, leaves)
        rim(out, leaves)
        return out
    }

    /**
     * A trunk [thick] pixels across from [topY] down to [baseY] round column [cx] of [out]: lit on its left, shaded
     * on its right, furrowed, its foot flaring out.
     */
    private fun trunk(
        out: Picture,
        cx: Int,
        topY: Int,
        baseY: Int,
        thick: Int,
        bark: Bark,
        seed: Long,
    ) {
        val flare = max(1, thick)
        for (y in topY..baseY) {
            val t = ((y - (baseY - flare)).toFloat() / flare).coerceIn(0f, 1f)
            val w = thick + (t * t * thick * FLARE).roundToInt()
            val left = cx - w / 2
            for (x in left until left + w) {
                val column = (x - cx).toLong()
                val run = (y + hash(FURROW, seed, column)) / FURROW
                out[x, y] =
                    when {
                        x == left -> bark.lit
                        x == left + w - 1 && w > 1 -> bark.shade
                        w > 2 && hash(FURROWS, seed, column, run.toLong()) == 0 -> bark.furrow
                        else -> bark.body
                    }
            }
        }
    }

    /**
     * A fir [tall] rows from its tip to its foot, in the middle of the bottom row: tiers of boughs, each wider at its
     * foot, widening down to a skirt over a short trunk; lit along its left, shaded on its right and under each tier.
     */
    private fun fir(
        tall: Int,
        seed: Long,
        leaves: Leaves,
        bark: Int,
    ): Picture {
        val half = max(1, (tall * FIR_WIDTH).roundToInt())
        val stem = max(1, tall / FIR_STEM)
        val boughs = tall - stem
        val tier = max(2, (boughs / FIR_TIERS.toFloat()).roundToInt().coerceAtMost(FIR_MAX_TIER))
        val out = Picture(half * 2 + 3, tall)
        val cx = half + 1
        for (y in 0 until boughs) {
            val inTier = (y + tier - boughs % tier) % tier
            val cone = (y + 1f) / boughs * half
            val reach = (cone * (FIR_TIER_TOP + (1 - FIR_TIER_TOP) * (inTier + 1f) / tier)).roundToInt()
            val left = cx - reach - if (inTier == tier - 1 && hash(2, seed, y.toLong()) == 0) 1 else 0
            val right = cx + reach + if (inTier == tier - 1 && hash(2, seed, y + 1L) == 0) 1 else 0
            for (x in left..right) {
                out[x, y] =
                    when {
                        y == 0 -> leaves.tip
                        inTier == tier - 1 && x <= left + 1 -> leaves.lit
                        inTier == tier - 1 && x > cx - reach / 2 -> leaves.shade
                        x > cx + reach / 3 -> leaves.shade
                        else -> leaves.body
                    }
            }
        }
        val thick = max(1, half / FIR_TRUNK)
        for (y in boughs until tall) for (x in cx - thick / 2..cx + (thick - 1) / 2) out[x, y] = bark
        return out
    }

    /** A round treetop of the far wood: a dome [radius] high, its edge lit along its upper left. */
    private fun dome(
        radius: Int,
        body: Int,
        lit: Int,
    ): Picture {
        val out = Picture(radius * 2 + 1, radius + 1)
        val r = radius.toFloat()
        for (y in 0..radius) {
            for (x in 0..radius * 2) {
                val px = x.toFloat()
                val py = y.toFloat()
                if (!inDisc(px, py, r, r, r)) continue
                out[x, y] = if (!inDisc(px - 1, py - 1, r, r, r) && x <= radius) lit else body
            }
        }
        return out
    }

    /**
     * A big tree of a row behind: a trunk [tall] rows up to a crown of [radius] that hangs [vines] vines, a bough or
     * two reaching out from its trunk with leaves of their own, its foot in the middle of the bottom row.
     */
    private fun tree(
        radius: Int,
        thick: Int,
        tall: Int,
        seed: Long,
        vines: Int,
    ): Picture {
        val reach = radius + MARGIN
        val w = max(reach * 2 + 1, thick * 3 + 2)
        val out = Picture(w, reach + tall + 1)
        val foliage = Picture(w, out.height)
        val cx = w / 2
        trunk(out, cx, reach, out.height - 1, thick, nearMidBark, seed)
        leafy(foliage, cx, reach, radius, seed, nearMidLeaves)
        if (radius >= BOUGH_RADIUS) {
            repeat(BOUGHS) { b ->
                val side = if ((hash(2, seed) + b) % 2 == 0) -1 else 1
                val from = reach + radius / 2 + (tall * (BOUGH_FROM + BOUGH_STEP * b)).roundToInt()
                val long = (radius * BOUGH_LONG).roundToInt()
                var x = cx + side * (thick / 2)
                var y = from
                for (k in 1..long) {
                    x += side
                    if (k % 2 == 0) y--
                    out[x, y] = nearMidBark.body
                    out[x, y - 1] = nearMidBark.lit
                }
                leafy(foliage, x, y - 1, max(2, radius / BOUGH_LEAVES), seed + b + 1, nearMidLeaves)
            }
        }
        rim(foliage, nearMidLeaves)
        out.draw(foliage, 0, 0)
        repeat(vines) { k ->
            val x = cx - radius / 2 + hash(max(1, radius), seed, k.toLong(), 3)
            val from = reach + (radius * FLAT).roundToInt()
            val length = radius / 2 + hash(max(1, radius), seed, k.toLong(), 4)
            for (y in from until min(out.height - 2, from + length)) out[x, y] = nearMidVine
        }
        return out
    }

    /** [picture] into [out] with its top left at [x], [y], and again widths to the left and right: it comes round. */
    private fun wrapped(
        out: Picture,
        picture: Picture,
        x: Int,
        y: Int,
    ) {
        val at = x.mod(width)
        for (k in -WRAPS..WRAPS) out.draw(picture, at + k * width, y)
    }

    // ---- Where things are ----

    /** The far treeline's foot, and the deeper wood's lower down. */
    private val farBase = row(FAR_BASE)
    private val deepBase = farBase + ((floor - farBase) * DEEP_SHARE).roundToInt()

    /** The rows of trees' feet, farther ones higher up. */
    private val midBase = floor - sized(MID_UP)
    private val nearMidBase = floor - sized(NEAR_MID_UP)

    /** The moon's middle and radius: in the canopy's gap, its foot behind the far treeline. */
    private val moonRadius = sized(MOON_RADIUS, 2)
    private val haloWidth = sized(HALO, 1)
    private val moonX = across(MOON_AT)
    private val moonY = skyTop + moonRadius + haloWidth * 2

    /** A ray of sunlight: the column it starts from on its top row, and how wide it is. */
    private class Ray(
        val x: Int,
        val wide: Int,
    )

    /** The rows the rays fall over: from the far treeline's tallest top down to the big trees' ground. */
    private val rayTop = farBase - sized(FIR_MIN + FIR_SPREAD, 2)
    private val rayBottom = nearMidBase

    /** By day the rays, evenly spread over the width with a little jitter; none at dusk, at night or when tiny. */
    private val rays: List<Ray> =
        if (tones.night || tiny || rayBottom - rayTop < RAY_MIN_ROWS) {
            emptyList()
        } else {
            val count = max(1, width / sized(RAY_GAP, RAY_LEAST_GAP))
            List(count) { i ->
                val n = i.toLong()
                Ray(
                    i * width / count + hash(max(1, width / count / 2), n, 1),
                    sized(RAY_WIDE + hash(RAY_SPREAD, n, 2), 2),
                )
            }
        }

    /** The column [ray] covers first on row [y]: slanting down to the right, as the sun stands up on the left. */
    private fun rayX(
        ray: Ray,
        y: Int,
    ): Int = ray.x + (y - rayTop) / RAY_SLANT

    // ---- The layers ----

    /**
     * The far wood: a hazy line of round treetops and a few firs, a deeper row of treetops lower down, then one colour
     * down to the ground. No dithering, and every shape comes round the width without a seam.
     */
    private fun farWood(): Picture {
        val out = Picture(width, height)
        for (y in farBase..floor) for (x in 0 until width) out[x, y] = farTree
        val gap = sized(FAR_GAP, 2)
        val count = max(1, width / gap)
        val farLeaves = Leaves(farTree, farLit, farTree, farLit)
        repeat(count) { i ->
            val n = i.toLong()
            val x = i * width / count + hash(max(1, gap / 2), n, 1)
            val shape =
                if (hash(FIR_CHANCE, n, 2) == 0) {
                    fir(sized(FIR_MIN + hash(FIR_SPREAD, n, 3), 2), n, farLeaves, farTree)
                } else {
                    dome(sized(DOME_MIN + hash(DOME_SPREAD, n, 4), 1), farTree, farLit)
                }
            wrapped(out, shape, x - shape.width / 2, farBase - shape.height + 1)
        }
        if (!tiny) {
            val deepGap = sized(DEEP_GAP, 3)
            val deep = max(1, width / deepGap)
            repeat(deep) { i ->
                val n = i.toLong()
                val dome = dome(sized(DEEP_MIN + hash(DEEP_SPREAD, n, 6), 2), farDeep, farDeepLit)
                val x = i * width / deep + hash(max(1, deepGap / 2), n, 7)
                wrapped(out, dome, x - dome.width / 2, deepBase - dome.height + 1)
            }
            for (y in deepBase + 1..floor) for (x in 0 until width) out[x, y] = farDeep
        }
        return out
    }

    /** The sun's light on each colour, a step of it at a time: worked out once, kept for every frame. */
    private val shafts = HashMap<Long, Int?>()

    /**
     * By day the sun's [rays] brighten the pixels of [out], whose top is on row [rayTop], in slanting shafts: most at
     * their top, less down to their foot and at their edges. In steps of flat colour, no dither.
     */
    private fun shine(out: Picture) {
        rays.forEach { ray ->
            for (y in rayTop until rayBottom) {
                val band = (y - rayTop) * RAY_GAINS.size / (rayBottom - rayTop)
                val x0 = rayX(ray, y)
                for (k in 0 until ray.wide) {
                    val x = (x0 + k).mod(width)
                    val argb = out[x, y - rayTop]
                    if (argb == 0) continue
                    val edge = if (k == 0 || k == ray.wide - 1) 1 else 0
                    val gain = RAY_GAINS[min(RAY_GAINS.size - 1, band + edge)]
                    val key = (argb.toLong() shl RAY_KEY) or (band * 2L + edge)
                    shafts.getOrPut(key) { sunlit(argb, gain) }?.let { out[x, y - rayTop] = it }
                }
            }
        }
    }

    /**
     * The sun's rays over the far wood and the firs: only the pixels the light brightens, from [rayTop] down, drawn
     * over the firs. The trees stand still, so they are made once, the first time a frame shows them.
     */
    private val sunbeams: Picture by lazy {
        val rows = rayBottom - rayTop
        val farWood = layers[FAR_LAYER]
        val firRow = layers[MID_LAYER]
        val under =
            Picture(width, rows).also { out ->
                for (y in 0 until rows) {
                    for (x in 0 until width) {
                        val fir = firRow.picture[x, rayTop + y - firRow.y]
                        out[x, y] = if (fir != 0) fir else farWood.picture[x, rayTop + y - farWood.y]
                    }
                }
            }
        val lit = Picture(width, rows, under.pixels.copyOf()).also { shine(it) }
        val brightened = IntArray(lit.pixels.size) { if (lit.pixels[it] != under.pixels[it]) lit.pixels[it] else 0 }
        Picture(width, rows, brightened)
    }

    /** Whether [x], [y] lies in one of the sun's [rays], from their top down to the big trees' ground. */
    fun inShaft(
        x: Int,
        y: Int,
    ): Boolean = y in rayTop..rayBottom && rays.any { (x - rayX(it, y)).mod(width) < it.wide }

    /** A row of tall firs farther off, close together, on their own strip of ground. */
    private fun firs(): Picture {
        val out = Picture(width, height)
        strip(out, midBase, midGround, midGroundLit)
        val gap = sized(MID_GAP, TINY_MID_GAP)
        val count = max(1, width / gap)
        val highest = row(MID_TOP)
        // The taller ones first, so the shorter ones stand in front.
        (0 until count).sortedBy { hash(MID_SPREAD, it.toLong(), 2) }.reversed().forEach { i ->
            val n = i.toLong()
            val tall = midBase - highest - hash(max(1, sized(MID_SPREAD)), n, 2)
            val fir = fir(max(3, tall), n + MID_SEED, midLeaves, midBark)
            val x = i * width / count + hash(max(1, gap / 3), n, 3)
            wrapped(out, fir, x - fir.width / 2, midBase - fir.height + 1)
        }
        return out
    }

    /**
     * A row of big trees nearer: thick trunks up to wide crowns that hang a vine or two, bushes between them, on their
     * own ground; one of the gaps between them in front of the moon.
     */
    private fun bigTrees(): Picture {
        val out = Picture(width, height)
        strip(out, nearMidBase, nearMidGround, nearMidGroundLit)
        if (tiny) return out
        val gap = sized(NEAR_MID_GAP, NEAR_MID_LEAST_GAP)
        val count = max(1, width / gap)
        val crownRow = row(NEAR_MID_CROWN)
        val bushGap = sized(BUSH_GAP, BUSH_LEAST_GAP)
        repeat(max(1, width / bushGap)) { i ->
            val n = i.toLong()
            val bush = crown(sized(BUSH + hash(BUSH_SPREAD, n, 5), 2), n + BUSH_SEED, nearMidLeaves)
            val x = i * width / max(1, width / bushGap) + hash(max(1, bushGap / 2), n, 6)
            wrapped(out, bush, x - bush.width / 2, nearMidBase + 1 - bush.height * 2 / 3)
        }
        repeat(count) { i ->
            val n = i.toLong()
            val radius = sized(NEAR_MID_RADIUS + hash(NEAR_MID_SPREAD, n, 1), NEAR_MID_LEAST_RADIUS)
            val reach = radius + MARGIN
            // Never over the top row, however little room there is.
            val tall =
                min(nearMidBase - crownRow + hash(sized(NEAR_MID_JITTER, 1), n, 2), nearMidBase - top - reach)
                    .coerceAtLeast(1)
            val tree = tree(radius, sized(NEAR_MID_TRUNK, 2), tall, n + NEAR_MID_SEED, VINES)
            val x = moonX + width / count / 2 + i * width / count + hash(max(1, gap / 4), n, 3)
            val y = nearMidBase - tree.height + 1
            wrapped(out, tree, clearOfMoon(tree, x - tree.width / 2, y), y)
        }
        return out
    }

    /**
     * Where [tree], meant to have its top left at [x], [y], stands with nothing of it over the moon: moved a little
     * away from it, if it must. The same under every sky, so the trees stand where they do by day too.
     */
    private fun clearOfMoon(
        tree: Picture,
        x: Int,
        y: Int,
    ): Int {
        val outer = (moonRadius + haloWidth * 2).toFloat()
        val leaves =
            (0 until tree.height).flatMap { r -> (0 until tree.width).filter { tree[it, r] != 0 }.map { it to r } }
        val over = { at: Int ->
            leaves.any { (c, r) ->
                val dx = (at + c - moonX + width / 2).mod(width) - width / 2
                inDisc(dx.toFloat(), (y + r - moonY).toFloat(), 0f, 0f, outer)
            }
        }
        val away = if ((x + tree.width / 2 - moonX + width / 2).mod(width) >= width / 2) 1 else -1
        var at = x
        while (over(at) && abs(at - x) < width) at += away
        return at
    }

    /** A strip of ground from [base] down, a tuft here and there along its top. */
    private fun strip(
        out: Picture,
        base: Int,
        ground: Int,
        lit: Int,
    ) {
        for (x in 0 until width) {
            for (y in base..floor) out[x, y] = ground
            if (hash(TUFTS, x.toLong(), base.toLong()) == 0) {
                out[x, base - 1] = lit
                out[x, base] = lit
            }
        }
    }

    // ---- The front ----

    /** Where the old trunks in front stand, and how thick they are: two by the scene, more out on a wide screen. */
    private val nearTrunks: List<Pair<Int, Int>> =
        if (tiny) {
            emptyList()
        } else {
            val main = listOf(across(LEFT_TRUNK) to sized(LEFT_THICK, 3), across(RIGHT_TRUNK) to sized(RIGHT_THICK, 3))
            val outer =
                if (small) {
                    emptyList()
                } else {
                    (across(0f) - OUTER_FIRST downTo -OUTER_GAP / 2 step OUTER_GAP).toList() +
                        (across(1f) + OUTER_FIRST until width + OUTER_GAP / 2 step OUTER_GAP).toList()
                }
            main + outer.map { it to sized(OUTER_THICK, 3) }
        }

    /** A crown of the canopy over the trunks in front: its middle and radius. */
    private class Bough(
        val x: Int,
        val y: Int,
        val radius: Int,
    )

    /** The canopy: over each trunk in front a big crown, and two smaller ones either side of it, one lower. */
    private val canopy: List<Bough> =
        nearTrunks.flatMap { (x, thick) ->
            val big = sized(CANOPY_RADIUS + thick / 2, 3)
            val other = sized(CANOPY_RADIUS, 3)
            val side = if (x < moonX) 1 else -1
            listOf(
                Bough(x - side * big * 2 / 3, top + big + sized(CANOPY_DROP) / 2, sized(CANOPY_RADIUS - 2, 3)),
                Bough(x + side * big, top + other + sized(CANOPY_DROP), other),
                Bough(x, top + big + CANOPY_CLEAR, big),
            )
        }

    /** The arch's middle and half its opening, and how tall it is: as tall as the room allows. */
    private val archX = across(ARCH_AT)
    private val archHalf = if (small) SMALL_ARCH_HALF else ARCH_HALF
    private val archTall = min(if (small) SMALL_ARCH_TALL else ARCH_TALL, floor - row(ARCH_ROOM))

    // ---- The sword in the stone ----

    /** The sword's stone stands in a little clearing roughly in the middle of the floor; not on the smallest screens. */
    private val hasSword = !tiny
    private val swordX = across(if (small) SMALL_SWORD_AT else SWORD_AT)

    /** Only where there is room for him to come out from behind the trunk on the left does the adventurer come. */
    private val hasAdventurer = hasSword && !small && nearTrunks.isNotEmpty()

    private val steel = scenery(0xFF8E8E88)
    private val steelLit = scenery(0xFFB8B8B0)
    private val steelShade = scenery(0xFF5E5E58)
    private val leather = scenery(0xFF5E3A22)
    private val leatherLit = scenery(0xFF8A5832)
    private val glint = SkySprites.textSafe(Color(GLINT)).toArgb()
    private val cloak = scenery(0xFF6E5236)
    private val cloakShade = scenery(0xFF4A3624)
    private val skin = scenery(0xFFC89A74)
    private val skinShade = scenery(0xFF946A50)
    private val boot = scenery(0xFF2C2018)

    private val swordColors =
        mapOf(
            'o' to outline,
            'L' to steelLit,
            'P' to steel,
            'S' to steelShade,
            'g' to leather,
            'G' to leatherLit,
        )

    /** A plain knight's sword, its point down: a round pommel, a leather grip, a straight cross guard, the blade. */
    val sword: Picture = picture(swordColors, *SWORD.toTypedArray())

    /** The sword held up, its point up. */
    val swordRaised: Picture = picture(swordColors, *SWORD.reversed().toTypedArray())

    private val swordStone =
        picture(
            mapOf('o' to outline, 'L' to stoneLit, 's' to stone, 'S' to stoneShade, 'm' to moss, 'M' to mossLit),
            *SWORD_STONE.toTypedArray(),
        )

    private val stoneTop = floor - swordStone.height + 2

    /** Where the sword stands in its stone: its left column and top row. */
    private val swordY = stoneTop - SWORD_SHOWS
    private val swordLeft = swordX - sword.width / 2

    private val adventurerColors =
        mapOf('o' to outline, 'c' to cloak, 'C' to cloakShade, 'f' to skin, 'F' to skinShade, 'b' to boot)

    /**
     * A small adventurer in a brown hooded cloak: walking right in two looks, standing to face us, gripping, lifting
     * and holding up over his head with both arms; then walking left.
     */
    val adventurerLooks: List<Picture> =
        listOf(WALK_STRIDE, WALK_TOGETHER, FACING, GRIPPING, RAISING.drop(3), RAISING)
            .map { picture(adventurerColors, *it.toTypedArray()) }
            .let { looks -> looks + looks.take(2).map { it.mirrored() } }
    private val walking = adventurerLooks.take(2)
    private val walkingBack = adventurerLooks.takeLast(2)
    private val hands = picture(mapOf('f' to skin), "fff")

    /** The glint on the raised blade: a spark, then a little star. */
    val glints: List<Picture> =
        SWORD_GLINTS.map { picture(mapOf('x' to glint), *it.toTypedArray()) }

    /** Where the sword's point is while he holds it up high. */
    private val raisedY = swordY + SWORD_GRIP - PULL_ROWS - (SWORD.size - 1 - SWORD_GRIP)

    /** The light that falls on the sword held up: the sun's by day, warm at dusk, the moon's at night. */
    private val beamLight =
        SkySprites
            .textSafe(
                Color(
                    when {
                        tones.dark -> BEAM_MOON
                        tones.night -> BEAM_DUSK
                        else -> BEAM_SUN
                    },
                ),
            ).toArgb()

    /** The beam's top row and the column its left edge starts from: over the raised sword, in the lower half. */
    private val beamTop = max(top, raisedY - BEAM_TALL)
    private val beamLeft = swordX + Math.floorDiv(beamTop - raisedY, RAY_SLANT) - BEAM_HALF

    /**
     * A beam of light shining down through the trees onto the sword he holds up, slanting as the sun's rays do and
     * widening towards the ground, dithered into the air: first [BEAM_THIN] (as it comes and goes), then full.
     */
    val beamLooks: List<Picture> =
        if (!hasAdventurer) {
            emptyList()
        } else {
            val rows = floor - beamTop + 1
            val wide =
                Math.floorDiv(floor - raisedY, RAY_SLANT) - Math.floorDiv(beamTop - raisedY, RAY_SLANT) +
                    2 * BEAM_HALF + 1
            List(2) { look ->
                Picture(wide, rows).also { out ->
                    for (r in 0 until rows) {
                        val y = beamTop + r
                        val cx = swordX + Math.floorDiv(y - raisedY, RAY_SLANT) - beamLeft
                        val half = 1 + (BEAM_HALF - 1) * r / max(1, rows - 1)
                        for (dx in -half..half) {
                            val x = cx + dx
                            val dots = if (look == BEAM_THIN || abs(dx) == half) 4 else 2
                            if ((x + y).mod(dots) == 0) out[x, r] = beamLight
                        }
                    }
                }
            }
        }

    /** The sunlit clearing round the stone: brighter moss, in the sun by day and under the moon on a dark night. */
    private val clearingLit = if (tones.dark) moonlit(0xFF5E9040, 0xFF56688E) else sunlit(mossLit, CLEARING_SUN)
    private val clearing = if (tones.dark) mossLit else sunlit(moss, CLEARING_SUN * 2 / 3)

    /** The adventurer's way from behind the trunk on the left to the stone, and the steps his visit takes. */
    private val adventurerFrom = (nearTrunks.firstOrNull()?.first ?: 0) - WALK_STRIDE[0].length / 2
    private val adventurerTo = swordX - WALK_STRIDE[0].length / 2
    private val walkSteps = (max(0, adventurerTo - adventurerFrom) + PACE - 1) / PACE
    private val visitSteps = 2L * (walkSteps + TURN_STEPS + GRIP_STEPS + PULL_ROWS) + HOLD_STEPS

    /**
     * The front: the mossy ground down to the bottom, the old trunks and their canopy hanging vines, the arch with
     * its lantern, mushrooms, ferns and a mossy stone.
     */
    private fun front(): Picture {
        val out = Picture(width, height)
        ground(out)
        if (tiny) {
            out.draw(post, across(TINY_POST_AT) - post.width / 2, floor - post.height + 1)
            return out
        }
        nearTrunks.forEachIndexed { i, (x, thick) ->
            trunk(out, x, row(TRUNK_FROM), floor + 1, thick, nearBark, i + TRUNK_SEED)
            if (!small && i < 2) {
                val ky = row(KNOT_AT) + hash(sized(KNOT_SPREAD), i.toLong())
                for (dy in 0 until KNOT_TALL) out[x - thick / 4, ky + dy] = knot
                out[x - thick / 4 - 1, ky + 1] = knot
                out[x - thick / 4, ky - 1] = nearBark.lit
            }
            roots(out, x, thick, i.toLong())
        }
        if (archTall >= MIN_ARCH) arch(out)
        // The canopy's crowns are one mass of leaves: one edge round them all.
        val leaves = Picture(width, height)
        canopy.forEachIndexed { i, bough -> leafy(leaves, bough.x, bough.y, bough.radius, i + CANOPY_SEED, nearLeaves) }
        rim(leaves, nearLeaves)
        out.draw(leaves, 0, 0)
        vines(out)
        ferns(out)
        if (hasSword) out.draw(swordStone, swordX - swordStone.width / 2, stoneTop)
        if (!small) {
            val (lx, thick) = nearTrunks[0]
            out.draw(mushrooms, lx + thick / 2 + 2, floor - mushrooms.height + 2)
            out.draw(mossyStone, across(STONE_AT), floor - mossyStone.height + 2)
            val rx = nearTrunks[1].first - nearTrunks[1].second / 2
            out.draw(littleMushrooms, rx - littleMushrooms.width - 1, floor - littleMushrooms.height + 2)
        }
        return out
    }

    /** The ground: a mossy top with tufts, then soil darkening down to the bottom, plain in the quiet bottom. */
    private fun ground(out: Picture) {
        val band = if (tiny) 1 else MOSS_ROWS
        for (x in 0 until width) {
            val drip = hash(DRIPS, x.toLong())
            out[x, floor] = mossLit
            for (y in floor + 1..floor + band) out[x, y] = moss
            val under = floor + band + 1 + if (drip == 0) 1 else 0
            for (y in floor + band + 1 until under) out[x, y] = moss
            out[x, under] = mossShade
            out.gradient(x, under + 1, height, soil, soilDark, tones.dithering)
            if (!tiny && hash(TUFTS, x.toLong()) == 0) {
                out[x, floor - 1] = mossLit
                if (hash(2, x.toLong(), 1) == 0) out[x, floor - 2] = moss
            }
            val dx = abs(x - swordX)
            if (hasSword && dx <= CLEARING) {
                out[x, floor] = clearingLit ?: mossLit
                if (dx <= CLEARING - 2) out[x, floor + 1] = clearing ?: moss
                if (dx <= CLEARING / 2) out[x, floor + 2] = clearing ?: moss
            }
        }
    }

    /** Roots flaring out from a trunk's foot over the ground, mossy here and there along their tops. */
    private fun roots(
        out: Picture,
        x: Int,
        thick: Int,
        seed: Long,
    ) {
        listOf(-1, 1).forEach { side ->
            val reach = thick / 2 + sized(ROOT_REACH + hash(ROOT_SPREAD, seed, side.toLong()), 2)
            for (k in thick / 2..reach) {
                val y = floor - max(0, (reach - k) * 2 / max(1, reach - thick / 2))
                val px = x + side * k
                out[px, y] = nearBark.body
                out[px, y - 1] =
                    if (k % ROOT_MOSS == 0) {
                        moss
                    } else if (side < 0) {
                        nearBark.lit
                    } else {
                        nearBark.shade
                    }
            }
        }
    }

    /** Vines hanging from the canopy's underside, leaves along them, some of them long. */
    private fun vines(out: Picture) {
        canopy.forEachIndexed { i, bough ->
            val count = if (small) 1 else VINES_A_BOUGH
            repeat(count) { k ->
                val n = (i * PRIME + k).toLong()
                val vx = bough.x - bough.radius / 2 + hash(max(1, bough.radius), n, 1)
                val from = bough.y + (bough.radius * FLAT).roundToInt()
                val length = sized(VINE_MIN, 2) + hash(sized(VINE_SPREAD, 2), n, 2)
                val to = min(floor - sized(VINE_ABOVE_GROUND), from + length)
                for (vy in from until to) {
                    val sway = (sin((vy - from) * VINE_WAVE + n) * VINE_SWAY).roundToInt()
                    out[vx + sway, vy] = vine
                    if ((vy - from) % VINE_LEAF == 1) {
                        val side = if ((vy - from) / VINE_LEAF % 2 == 0) -1 else 1
                        out[vx + sway + side, vy] = vineLeaf
                    }
                }
            }
        }
    }

    /** Ferns beside the trunks and the arch. */
    private fun ferns(out: Picture) {
        val spots =
            nearTrunks.take(2).map { (x, thick) -> x + if (x < moonX) thick else -thick } + (archX + archHalf + 5)
        spots.forEachIndexed { i, x -> fern(out, x, floor + 1, sized(FERN, 3), i.toLong()) }
    }

    /** A fern at [x], [y]: fronds arching out from its foot and drooping, [size] long, leaflets along them. */
    private fun fern(
        out: Picture,
        x: Int,
        y: Int,
        size: Int,
        seed: Long,
    ) {
        FRONDS.forEachIndexed { f, angle ->
            val a = angle + (hash(FROND_JITTERS, seed, f.toLong()) - FROND_JITTERS / 2) * FROND_JITTER
            val steps = (size * (1f - abs(angle) * FROND_SHORTER)).roundToInt()
            val outward = if (a < 0) -1 else 1
            var px = x.toFloat()
            var py = y.toFloat()
            var dir = a
            for (s in 0 until steps) {
                dir += outward * FROND_CURL
                px += sin(dir)
                py -= cos(dir)
                val ix = px.roundToInt()
                val iy = py.roundToInt()
                out[ix, iy] = if (s > steps / 2) fernLit else fern
                if (s % 2 == 1 && s < steps - 1) out[ix + outward, iy - 1] = fern
            }
        }
    }

    /**
     * The old arch: two slim pillars rising into a pointed arch of pale stone, outlined, with a rune on its keystone
     * that glows at dusk and at night, ivy up one pillar, and a lantern hanging from its top on a chain.
     */
    private fun arch(out: Picture) {
        val half = archHalf
        val band = if (small) SMALL_ARCH_BAND else ARCH_BAND
        val radius = half * ARCH_POINT
        val left = archX - half
        val right = archX + half
        val rise = { grow: Int -> sqrt((radius + grow) * (radius + grow) - (radius - half) * (radius - half)) }
        val spring = floor - archTall + rise(band).roundToInt()

        // Inside the arch grown by [grow]: below its spring a box, above it between two arcs of [radius].
        fun inside(
            x: Int,
            y: Int,
            grow: Int,
        ): Boolean {
            if (x < left - grow || x > right + grow || y > floor) return false
            if (y >= spring) return true
            val r = radius + grow
            val a = x - (left + radius)
            val b = x - (right - radius)
            val dy = (y - spring).toFloat()
            return a * a + dy * dy <= r * r && b * b + dy * dy <= r * r
        }

        val solid = { x: Int, y: Int -> inside(x, y, band) && !inside(x, y, 0) }
        for (y in floor - archTall - 1..floor) {
            for (x in left - band - 1..right + band + 1) {
                val near = listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (a, b) -> solid(a, b) }
                if (!solid(x, y)) {
                    if (near) out[x, y] = outline
                    continue
                }
                out[x, y] =
                    when {
                        !inside(x - 1, y - 1, band) -> stoneLit
                        x > archX -> stoneShade
                        else -> stone
                    }
            }
        }
        // The keystone's rune, in the band at its top.
        val apex = spring - rise(0).roundToInt()
        out[archX, apex - band / 2 - 1] = rune
        // The lantern on its chain.
        val chain = max(1, archTall / LANTERN_DROP)
        for (y in apex..apex + chain) out[archX, y] = iron
        out.draw(hangingLantern, archX - hangingLantern.width / 2, apex + chain + 1)
        // Ivy winding up the left pillar.
        for (y in spring - band until floor) {
            val ivy = left - band + ((sin(y * IVY_WAVE) + 1) * band / 2).roundToInt()
            out[ivy, y] = vine
            if (y % 2 == 0) out[ivy - 1, y] = vineLeaf
        }
    }

    private val lanternColors = mapOf('f' to iron, 'y' to lantern, 'Y' to lanternWarm, 'o' to outline)
    private val hangingLantern = picture(lanternColors, *LANTERN.toTypedArray())
    private val post = picture(lanternColors, *POST.toTypedArray())

    private val mushroomColors =
        mapOf('o' to outline, 'R' to cap, 'r' to capLit, 'd' to spot, 'w' to stem, 'W' to stemShade)
    private val mushrooms = picture(mushroomColors, *MUSHROOMS.toTypedArray())
    private val littleMushrooms = picture(mushroomColors, *LITTLE_MUSHROOMS.toTypedArray())
    private val mossyStone =
        picture(
            mapOf('o' to outline, 'L' to stoneLit, 's' to stone, 'S' to stoneShade, 'm' to moss, 'M' to mossLit),
            *STONE.toTypedArray(),
        )

    // ---- The layers, made once ----

    /** This picture with nothing over [top]: on the smallest screens a leaf of a crown's ragged edge might be. */
    private fun Picture.keptLow(): Picture =
        also { for (y in 0 until min(top, height)) for (x in 0 until width) this[x, y] = 0 }

    override val layers: List<BackdropLayer>

    init {
        val (farTop, far) = farWood().keptLow().cropped()
        val (midTop, mid) = firs().keptLow().cropped()
        val (nearMidTop, nearMid) = bigTrees().keptLow().cropped()
        val (nearTop, near) = front().keptLow().cropped()
        layers =
            listOf(
                BackdropLayer(farTop, far),
                BackdropLayer(midTop, mid),
                BackdropLayer(nearMidTop, nearMid),
                BackdropLayer(nearTop, near),
            )
    }

    // ---- What moves ----

    /**
     * At dusk the moon in [HALOS] looks, its halo from faintest to brightest: a pale disc with a few darker seas and
     * its lower right a little darker, in two rings of glow over the sky. None by day, and none on a dark night, when
     * the moving sky draws the real moon in its phase at the top of the screen: never two moons.
     */
    val moonLooks: List<Picture> =
        if (tones.dark || !tones.warm) {
            emptyList()
        } else {
            val at = moonY.toFloat() / height
            val disc = tones.glow(MOON, at, 1f)
            val edge = tones.glow(MOON, at, MOON_EDGE)
            val sea = tones.glow(MOON, at, MOON_SEA)
            val r = moonRadius.toFloat()
            val outer = moonRadius + haloWidth * 2
            val size = outer * 2 + 1
            List(HALOS) { look ->
                val t = look.toFloat() / (HALOS - 1)
                val inner = tones.glow(MOON, at, HALO_INNER + HALO_BREATH * t)
                val far = tones.glow(MOON, at, HALO_OUTER + HALO_BREATH / 2 * t)
                val out = Picture(size, size)
                for (y in 0 until size) {
                    for (x in 0 until size) {
                        val dx = (x - outer).toFloat()
                        val dy = (y - outer).toFloat()
                        val seas = MOON_SEAS.any { (sx, sy, sr) -> inDisc(dx, dy, sx * r, sy * r, sr * r) }
                        out[x, y] =
                            when {
                                inDisc(dx, dy, 0f, 0f, r) -> {
                                    if (seas) {
                                        sea
                                    } else if (dx + dy > r * MOON_SHADE) {
                                        edge
                                    } else {
                                        disc
                                    }
                                }

                                inDisc(dx, dy, 0f, 0f, r + haloWidth) -> {
                                    inner
                                }

                                inDisc(dx, dy, 0f, 0f, r + haloWidth * 2) -> {
                                    far
                                }

                                else -> {
                                    0
                                }
                            }
                    }
                }
                out
            }
        }

    /** A firefly as it glows up: a faint speck, a brighter one, a glow round it, at its brightest. */
    val fireflyLooks: List<Picture> =
        FIREFLY.map { picture(mapOf('d' to fireflyDim, 'c' to fireflyCore, 'g' to fireflyGlow), *it.toTypedArray()) }

    /** A leaf as it tumbles: broad one way, turning, edge on, turning back. */
    val leafLooks: List<Picture> =
        LEAF.map { picture(mapOf('l' to leaf, 'L' to leafLit, 's' to leafShade), *it.toTypedArray()) }

    /** A mote of dust in a ray: just come into the light, lit, glinting. */
    val moteLooks: List<Picture> =
        listOf(mixed(FAR_TREE, SUN, MOTE_FAINT), SUN_DIM, SUN).map {
            picture(mapOf('m' to tones.scenery(it, FAR)), "m")
        }

    /**
     * The colours only the sun's rays paint: what their light makes of the far wood's and the firs' colours, but none
     * that anything else in the forest has as well. None without rays.
     */
    val sunlight: Set<Int> by lazy {
        val under = layers[FAR_LAYER].picture.colors + layers[MID_LAYER].picture.colors
        val lit = if (rays.isEmpty()) emptySet() else under.flatMap { c -> RAY_GAINS.mapNotNull { sunlit(c, it) } }
        val elsewhere = layers.flatMap { it.picture.colors } + (moteLooks + leafLooks).flatMap { it.colors }
        lit.toSet() - elsewhere.toSet()
    }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            if (moonLooks.isNotEmpty()) {
                val look = moonLooks[if (calm) breath(step) else HALOS / 2]
                add(PlacedPicture(look, moonX - look.width / 2, moonY - look.height / 2, BackdropLayer.BEFORE_ALL))
            }
            if (rays.isNotEmpty()) {
                add(PlacedPicture(sunbeams, 0, rayTop, MID_LAYER))
            }
            if (calm) motes(step)
            if (hasSword) {
                val visit =
                    when {
                        surprise != null -> surprise.age(ADVENTURER, step)
                        lively && hasAdventurer -> visitSince(step)
                        else -> -1L
                    }
                sword(visit)
            }
            if (lively && !tiny) leaves(step)
            if (calm && tones.night) fireflies(step)
        }

    /** How bright the moon's halo is at [step]: up and down again slowly, a look at a time. */
    private fun breath(step: Long): Int {
        val wave = (1 - cos(2 * PI * step / BREATH_STEPS)) / 2
        return (wave * (HALOS - 1)).roundToInt()
    }

    /** By day a few motes of dust float slowly down each ray, glinting now and then. */
    private fun MutableList<PlacedPicture>.motes(step: Long) {
        val rows = rayBottom - rayTop
        rays.forEachIndexed { i, ray ->
            repeat(MOTES) { m ->
                val n = (i * MOTES + m).toLong()
                val period = rows * MOTE_SLOW + hash(rows * MOTE_SLOW, n, 1)
                val t = (step + hash(period, n, 2)) % period
                // Down to the big trees' ground, behind which it goes.
                val fall = (t * (rows - RAY_FADE + 1) / period).toInt()
                val y = rayTop + RAY_FADE + fall
                val inside = 1 + hash(max(1, ray.wide - 2), n, 3)
                val sway = (sin(2 * PI * t / MOTE_SWAY + n) * (ray.wide / 2 - 1).coerceAtLeast(0)).roundToInt()
                val x = (rayX(ray, y) + (inside + sway).coerceIn(1, max(1, ray.wide - 2))).mod(width)
                val look =
                    when {
                        fall < MOTE_FAINT_ROWS -> 0
                        (t / MOTE_GLINT + n) % MOTE_GLINTS == 0L -> 2
                        else -> 1
                    }
                add(PlacedPicture(moteLooks[look], x, y, MID_LAYER))
            }
        }
    }

    /** The surprises (#332): the adventurer who pulls the sword, where he comes. */
    override val surprises: Int get() = if (hasAdventurer) 1 else 0

    override fun surpriseSteps(index: Int): Int = visitSteps.toInt()

    /** How many steps ago the adventurer last came by himself at [step], while lively: once in [ADVENTURER_PERIOD]. */
    private fun visitSince(step: Long): Long {
        val cycle = step / ADVENTURER_PERIOD
        return step % ADVENTURER_PERIOD - hash((ADVENTURER_PERIOD - visitSteps).toInt(), cycle, 7)
    }

    /**
     * The sword in its stone; very rarely, lively, an adventurer walks out from behind the trunk on the left, grips it,
     * pulls it out, holds it up high, point up, in a beam of light, its blade glinting, puts it back and walks away
     * behind the trunk again: [t] steps after he set out, if he is out. He and the sword are behind the stone, which
     * hides the blade's lower part and his feet.
     */
    private fun MutableList<PlacedPicture>.sword(t: Long) {
        if (!hasAdventurer || t !in 0 until visitSteps) {
            add(PlacedPicture(sword, swordLeft, swordY, NEAR_MID_LAYER))
            return
        }
        // The way back is the way there, backwards: he walks off the way he came.
        val leaving = t >= visitSteps / 2
        val u = (if (leaving) visitSteps - 1 - t else t).toInt()
        val standing = { look: Picture ->
            PlacedPicture(look, swordX - look.width / 2, floor - look.height + 1, NEAR_MID_LAYER)
        }
        val gripRow = swordY + SWORD_GRIP
        val handsAt = { row: Int -> PlacedPicture(hands, swordX - hands.width / 2, row, NEAR_MID_LAYER) }
        if (u < walkSteps) {
            val look = (if (leaving) walkingBack else walking)[u % 2]
            val x = min(adventurerTo, adventurerFrom + u * PACE)
            add(PlacedPicture(look, x, floor - look.height + 1, NEAR_MID_LAYER))
            add(PlacedPicture(sword, swordLeft, swordY, NEAR_MID_LAYER))
            return
        }
        val p = u - walkSteps
        when {
            p < TURN_STEPS -> {
                add(standing(adventurerLooks[FACING_LOOK]))
                add(PlacedPicture(sword, swordLeft, swordY, NEAR_MID_LAYER))
            }

            p < TURN_STEPS + GRIP_STEPS + PULL_ROWS -> {
                // Out of the stone a row a step: his arms go up with it.
                val k = max(0, p - TURN_STEPS - GRIP_STEPS + 1)
                val look =
                    when {
                        k <= PULL_ROWS / 4 -> GRIPPING_LOOK
                        k < PULL_ROWS -> LIFTING_LOOK
                        else -> RAISING_LOOK
                    }
                add(standing(adventurerLooks[look]))
                add(PlacedPicture(sword, swordLeft, swordY - k, NEAR_MID_LAYER))
                add(handsAt(gripRow - k))
            }

            else -> {
                // Held up high, point up, in a beam of light, a glint running up the blade now and then.
                val held = gripRow - PULL_ROWS
                val h = t - (visitSteps / 2 - HOLD_STEPS / 2)
                val thin = h < BEAM_FADE || h >= HOLD_STEPS - BEAM_FADE
                add(PlacedPicture(beamLooks[if (thin) BEAM_THIN else BEAM_FULL], beamLeft, beamTop, NEAR_MID_LAYER))
                add(standing(adventurerLooks[RAISING_LOOK]))
                add(PlacedPicture(swordRaised, swordLeft, raisedY, NEAR_MID_LAYER))
                add(handsAt(held))
                val glint = (h / GLINT_STEPS % (glints.size + 1)).toInt() - 1
                if (glint >= 0) {
                    val look = glints[glint]
                    add(
                        PlacedPicture(
                            look,
                            swordX - look.width / 2,
                            raisedY + GLINT_DOWN - look.height / 2,
                            NEAR_MID_LAYER,
                        ),
                    )
                }
            }
        }
    }

    /** Where leaves come loose: inside the canopy's crowns, a little below their middles. */
    private val leafStarts: List<Pair<Int, Int>> = canopy.map { it.x to it.y + it.radius / 3 }

    /**
     * Leaves come loose from the canopy now and then and tumble down, swaying, out over the trees, until they land
     * behind the moss.
     */
    private fun MutableList<PlacedPicture>.leaves(step: Long) {
        leafStarts.forEachIndexed { i, (x0, y0) ->
            val n = i.toLong()
            val period = LEAF_PERIOD + hash(LEAF_PERIOD.toInt(), n, 1)
            val t = (step + hash(period.toInt(), n, 2)) % period
            val y = y0 + (t / LEAF_FALL).toInt()
            if (y > floor + 1) return@forEachIndexed
            val wind = if (x0 < moonX) 1 else -1
            val sway = sin(2 * PI * t / LEAF_SWAY) * sized(LEAF_SWING, 2)
            val x = x0 + wind * (t / LEAF_DRIFT).toInt() + sway.roundToInt()
            val look = ((t / LEAF_TUMBLE) % leafLooks.size).toInt()
            add(PlacedPicture(leafLooks[look], x, y, NEAR_MID_LAYER))
        }
    }

    /** Fireflies wander slowly between the trunks, each glowing up and fading again now and then. */
    private fun MutableList<PlacedPicture>.fireflies(step: Long) {
        val count = max(1, width * room / FIREFLY_AREA)
        val high = row(FIREFLY_HIGH)
        val low = floor - FIREFLY_ABOVE_GROUND - 3
        if (low <= high) return
        repeat(count) { i ->
            val n = i.toLong()
            val period = FIREFLY_PERIOD + hash(FIREFLY_PERIOD, n, 1)
            val t = (step + hash(period, n, 2)) % period
            val glow = FIREFLY_GLOW.getOrNull((t / FIREFLY_STEP).toInt()) ?: return@repeat
            val wander = step.toDouble() / FIREFLY_SLOW + n * 2
            val x = (hash(width, n, 3) + sin(wander * WANDER_X) * FIREFLY_REACH * 2).roundToInt()
            val y =
                (high + hash(low - high, n, 4) + sin(wander * WANDER_Y + n) * FIREFLY_REACH)
                    .roundToInt()
                    .coerceIn(high, low)
            add(PlacedPicture(fireflyLooks[glow], x.mod(width) - 1, y, if (i % 2 == 0) NEAR_LAYER else NEAR_MID_LAYER))
        }
    }

    /** [a] mixed with [amount] of [b], channel by channel, both opaque ARGB. */
    private fun mixed(
        a: Long,
        b: Long,
        amount: Float,
    ): Long {
        fun channel(shift: Int) =
            ((a shr shift and 0xFF) * (1 - amount) + (b shr shift and 0xFF) * amount).roundToInt().toLong()
        return (0xFFL shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    private companion object {
        const val QUIET_SHARE = 0.08f
        const val MIN_QUIET = 3

        /** The ground's top is this share of the rows above the quiet bottom over it, this many at most. */
        const val FLOOR_SHARE = 14
        const val FLOOR_UP = 5

        /** A phone has this many rows for its trees: there they are drawn at full size. */
        const val FULL_ROOM = 107f
        const val TINY_WIDTH = 30
        const val TINY_ROOM = 20
        const val SMALL_WIDTH = 90
        const val SMALL_ROOM = 60

        /** The scene keeps to this many columns in the middle of a wide screen. */
        const val MAX_SCENE = 180

        const val NEAR_MIDDLE = 0.13f
        const val PERCENT = 100f
        const val PRIME = 31

        /** Circles of pixels are this much fuller than true ones, so they come out round. */
        const val ROUND = 0.8f
        const val MARGIN = 2
        const val CLUMPS = 5
        const val CLUMP_EVERY = 5
        const val CLUMP_TURNS = 7
        const val CORE = 0.62f
        const val CLUMP = 0.42f
        const val CLUMP_SPREAD = 14
        const val FLAT = 0.6f

        /** A clump's edge goes in and out by this much, every this many pixels round. */
        const val RAGGED = 0.7f
        const val NICK = 2.2f
        const val NICKS = 6

        /** A clump's shaded underside is this share of its radius deep, at least a pixel. */
        const val UNDER_SHARE = 4f
        const val GLINT_RADIUS = 6
        const val GLINTS = 2
        const val FURROWS = 5
        const val FURROW = 5
        const val FLARE = 1.2f
        const val WRAPS = 2

        const val FAR_TREE = 0xFF3E6258L
        const val FAR_LIT = 0xFF52786AL
        const val FAR_DEEP = 0xFF345446L
        const val FAR_DEEP_LIT = 0xFF446656L
        const val FAR_DEEP_HAZE = 0.3f
        const val FAR_BASE = 0.42f
        const val DEEP_SHARE = 0.4f
        const val FAR_GAP = 7
        const val FIR_CHANCE = 4
        const val FIR_MIN = 8
        const val FIR_SPREAD = 7
        const val DOME_MIN = 4
        const val DOME_SPREAD = 4
        const val DEEP_GAP = 10
        const val DEEP_MIN = 4
        const val DEEP_SPREAD = 4

        /** Firs are this wide for their height, their trunk this share of it. */
        const val FIR_WIDTH = 0.2f
        const val FIR_STEM = 20
        const val FIR_TRUNK = 3
        const val FIR_TIERS = 6
        const val FIR_MAX_TIER = 9

        /** A tier's top is this share of its foot's width. */
        const val FIR_TIER_TOP = 0.55f

        /** The sunlight in the rays, a little more of it at their top, less at their foot and their edges. */
        const val SUN = 0xFFE8F0B0L
        const val SUN_DIM = 0xFFB8C890L
        val RAY_GAINS = listOf(0.34f, 0.24f, 0.15f, 0.08f)
        const val RAY_KEY = 8
        const val RAY_MIN_ROWS = 8
        const val RAY_GAP = 46
        const val RAY_LEAST_GAP = 20
        const val RAY_WIDE = 6
        const val RAY_SPREAD = 4
        const val RAY_SLANT = 2
        const val RAY_FADE = 2

        const val MID_UP = 4
        const val MID_GAP = 15
        const val MID_TOP = 0.2f
        const val MID_SPREAD = 22
        const val MID_SEED = 20L
        const val TINY_MID_GAP = 5

        const val NEAR_MID_UP = 2
        const val NEAR_MID_GAP = 60
        const val NEAR_MID_LEAST_GAP = 40
        const val NEAR_MID_CROWN = 0.24f
        const val NEAR_MID_RADIUS = 12
        const val NEAR_MID_LEAST_RADIUS = 6
        const val NEAR_MID_SPREAD = 3
        const val NEAR_MID_JITTER = 14
        const val NEAR_MID_TRUNK = 5
        const val NEAR_MID_SEED = 40L
        const val VINES = 2

        /** A big tree's boughs: how many, from how far down its trunk, how long and how leafy for its crown. */
        const val BOUGHS = 2
        const val BOUGH_RADIUS = 5
        const val BOUGH_FROM = 0.18f
        const val BOUGH_STEP = 0.16f
        const val BOUGH_LONG = 0.55f
        const val BOUGH_LEAVES = 3
        const val BUSH = 5
        const val BUSH_SPREAD = 3
        const val BUSH_GAP = 22
        const val BUSH_LEAST_GAP = 10
        const val BUSH_SEED = 60L
        const val TUFTS = 3

        const val LEFT_TRUNK = 0.01f
        const val RIGHT_TRUNK = 0.96f
        const val LEFT_THICK = 12
        const val RIGHT_THICK = 10
        const val OUTER_THICK = 10
        const val OUTER_FIRST = 40
        const val OUTER_GAP = 90
        const val TRUNK_FROM = 0.1f
        const val TRUNK_SEED = 60L
        const val KNOT_AT = 0.45f
        const val KNOT_SPREAD = 20
        const val KNOT_TALL = 3
        const val CANOPY_RADIUS = 10
        const val CANOPY_DROP = 6

        /** The top crown's ragged edge stands this far out from its radius: so far below the top row it keeps. */
        const val CANOPY_CLEAR = 1
        const val CANOPY_SEED = 80L
        const val ROOT_REACH = 5
        const val ROOT_SPREAD = 4
        const val ROOT_MOSS = 3
        const val MOSS_ROWS = 3
        const val DRIPS = 3

        const val VINES_A_BOUGH = 2
        const val VINE_MIN = 10
        const val VINE_SPREAD = 26
        const val VINE_ABOVE_GROUND = 14
        const val VINE_WAVE = 0.35
        const val VINE_SWAY = 0.7
        const val VINE_LEAF = 3

        const val FERN = 11
        val FRONDS = listOf(-1.25f, -0.8f, -0.35f, 0.1f, 0.5f, 0.95f, 1.3f)
        const val FROND_JITTERS = 5
        const val FROND_JITTER = 0.08f
        const val FROND_SHORTER = 0.3f
        const val FROND_CURL = 0.07f

        const val ARCH_AT = 0.66f
        const val ARCH_HALF = 8
        const val SMALL_ARCH_HALF = 4
        const val ARCH_TALL = 36
        const val SMALL_ARCH_TALL = 18
        const val ARCH_ROOM = 0.45f
        const val MIN_ARCH = 10
        const val ARCH_BAND = 3
        const val SMALL_ARCH_BAND = 2
        const val ARCH_POINT = 1.5f
        const val LANTERN_DROP = 8
        const val IVY_WAVE = 0.6
        const val STONE_AT = 0.33f
        const val TINY_POST_AT = 0.7f
        const val LANTERN_LIGHT = 0xFFFFE27AL

        const val MOON_RADIUS = 11
        const val HALO = 3
        const val MOON_AT = 0.5f
        const val MOON = 0xFFFFC488L

        /** A horizon this bright (the "Night" gradient's) lights the edges with all of the moon's light. */
        const val MOONLIT_HORIZON = 0.1f
        const val LEAST_MOONLIGHT = 0.4f
        const val MOON_EDGE = 0.86f
        const val MOON_SEA = 0.74f
        const val MOON_SHADE = 0.7f

        /** The moon's seas: where on its disc and how big, in its radius. */
        val MOON_SEAS = listOf(Triple(-0.3f, -0.25f, 0.28f), Triple(0.2f, 0.15f, 0.22f), Triple(-0.1f, 0.45f, 0.16f))
        const val HALOS = 6
        const val HALO_INNER = 0.3f
        const val HALO_OUTER = 0.12f
        const val HALO_BREATH = 0.12f
        const val BREATH_STEPS = 96.0

        const val MOTES = 2
        const val MOTE_SLOW = 6
        const val MOTE_SWAY = 90
        const val MOTE_GLINT = 7
        const val MOTE_GLINTS = 3

        /** A mote comes faintly into the light, for this many rows: as much sun as on the far wood's colour. */
        const val MOTE_FAINT = 0.5f
        const val MOTE_FAINT_ROWS = 3

        const val LEAF_PERIOD = 520L
        const val LEAF_FALL = 3
        const val LEAF_SWAY = 70
        const val LEAF_SWING = 4
        const val LEAF_DRIFT = 9
        const val LEAF_TUMBLE = 6

        const val FIREFLY_AREA = 1800
        const val FIREFLY_HIGH = 0.45f
        const val FIREFLY_ABOVE_GROUND = 2
        const val FIREFLY_PERIOD = 120
        const val FIREFLY_STEP = 4

        /** A firefly's glow through one blink, a look every few steps: up, held, and down again; dark the rest. */
        val FIREFLY_GLOW = listOf(0, 1, 2, 3, 3, 3, 3, 2, 3, 3, 2, 1, 0)
        const val FIREFLY_SLOW = 40.0
        const val WANDER_X = 0.7
        const val WANDER_Y = 1.3
        const val FIREFLY_REACH = 3.0

        /** The sword in the stone: where across the scene, its rows over the stone, its grip's row, the clearing. */
        const val SWORD_AT = 0.49f
        const val SMALL_SWORD_AT = 0.4f
        const val SWORD_SHOWS = 7
        const val SWORD_GRIP = 3
        const val CLEARING = 9
        const val CLEARING_SUN = 0.5f
        const val GLINT = 0xFFFFF4C8L

        /**
         * The adventurer: once in so many steps, at a time of his own; pixels a step as he walks; steps to turn and
         * grip; rows he pulls the sword up, a row a step; steps he holds it up, a glint every so many; where the glint is.
         */
        const val ADVENTURER_PERIOD = 2_600L
        const val PACE = 2
        const val TURN_STEPS = 4
        const val GRIP_STEPS = 3
        const val PULL_ROWS = 9
        const val HOLD_STEPS = 24L
        const val GLINT_STEPS = 4L
        const val GLINT_DOWN = 3

        /**
         * The beam on the raised sword: how far above its point it starts, how wide it grows each side, its two looks,
         * how many steps it shows thin as he lifts the sword and before he puts it back; its light by day, at dusk
         * and at night.
         */
        const val BEAM_TALL = 40
        const val BEAM_HALF = 3
        const val BEAM_THIN = 0
        const val BEAM_FULL = 1
        const val BEAM_FADE = 3L
        const val BEAM_SUN = 0xFFFFF0B8L
        const val BEAM_DUSK = 0xFFFFC890L
        const val BEAM_MOON = 0xFFC8D8FFL
        const val FACING_LOOK = 2
        const val GRIPPING_LOOK = 3
        const val LIFTING_LOOK = 4
        const val RAISING_LOOK = 5

        /** A plain knight's sword, point down: round pommel, leather grip, straight cross guard, the blade. */
        val SWORD =
            listOf(
                "...ooo...",
                "..oLPSo..",
                "...ogo...",
                "...oGo...",
                ".ooogooo.",
                "oLPPPPPSo",
                ".oooLooo.",
                "...oLo...",
                "...oLo...",
                "...oLo...",
                "...oLo...",
                "...oLo...",
                "....o....",
            )

        /** The mossy stone the sword stands in. */
        val SWORD_STONE =
            listOf(
                "....mMMMm....",
                "..oMmmmmMso..",
                ".oLssmssmsSo.",
                "oLsssssssSSSo",
                "ooooooooooooo",
            )

        /** The adventurer, walking right: striding, then his feet together. */
        val WALK_STRIDE =
            listOf(
                "..ooo..",
                ".occco.",
                "occccco",
                "occcffo",
                "occcfFo",
                ".occcco",
                "occccCo",
                "occccCo",
                "occcfCo",
                "occccCo",
                ".occcCo",
                ".ob.bo.",
                ".oo.oo.",
            )
        val WALK_TOGETHER = WALK_STRIDE.take(8) + listOf("occccCo", "occccCo", ".occcCo", "..obo..", "..ooo..")

        /** The adventurer facing us: his hands at his sides, or up at the grip in front of him. */
        val FACING =
            listOf(
                "...ooo...",
                "..occco..",
                ".occccco.",
                ".ocfffco.",
                ".ocfFfco.",
                "..ocCco..",
                ".occcCCo.",
                "occccCCCo",
                "ofcccCCfo",
                "occccCCCo",
                ".occcCCo.",
                "..ob.bo..",
                "..oo.oo..",
            )
        val GRIPPING = FACING.mapIndexed { i, row -> if (i == 8) "occccCCCo" else row }

        /** The adventurer with both arms up over his head; without its top rows, lifting them. */
        val RAISING =
            listOf(
                "...oc.co...",
                "...oc.co...",
                "..oc...co..",
                ".oc.ooo.co.",
                ".ococccoco.",
                "ococccccoco",
                "ococfffcoco",
                "ococfFfcoco",
                "..occCcco..",
                "..occcCCo..",
                ".occccCCCo.",
                ".occccCCCo.",
                ".occccCCCo.",
                "..occcCCo..",
                "...ob.bo...",
                "...oo.oo...",
            )

        /** The glint on the raised blade: a spark, then a little star. */
        val SWORD_GLINTS = listOf(listOf("x"), listOf(".x.", "xxx", ".x."))

        /** The layers: the far wood, the firs, the big trees, the front. */
        const val FAR_LAYER = 0
        const val MID_LAYER = 1
        const val NEAR_MID_LAYER = 2
        const val NEAR_LAYER = 3

        /** The surprise the adventurer is (#332). */
        const val ADVENTURER = 0

        val LANTERN = listOf("..f..", ".fyf.", "fyyYf", "fyyYf", ".fYf.", "..f..")
        val POST = listOf(".f.", "fyf", ".f.", ".f.", ".f.")
        val MUSHROOMS =
            listOf(
                "..ooooo......",
                ".oRrrRRo.....",
                "oRrdRRdRo....",
                "oRRRRRRRo.ooo",
                "ooooooooooRro",
                "...owWo..oooo",
                "...owWo...oWo",
                "...owWo...owo",
            )
        val LITTLE_MUSHROOMS = listOf(".ooo.", "oRrRo", "ooooo", ".owo.", ".owo.")
        val STONE = listOf("...MMm....", "..oMmmsso.", ".oLssssSo.", "oLsssssSSo", "oooooooooo")
        val FIREFLY =
            listOf(
                listOf("...", ".d.", "..."),
                listOf("...", ".c.", "..."),
                listOf(".d.", "dcd", ".d."),
                listOf(".g.", "gcg", ".g."),
            )
        val LEAF =
            listOf(
                listOf("..ll", ".lLl", "lls.", "s..."),
                listOf("....", "llLl", ".ss.", "...."),
                listOf("s...", "lls.", ".lLl", "..ll"),
                listOf(".l..", ".Ll.", ".ls.", "..s."),
            )
    }
}

package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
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
 * The forest (#308), as the first level of a jump-and-run has it, with an elven air, lying back behind the app list:
 * muted and hazy, the farther the hazier. Far off a rolling wood of round treetops with clearings, fading into the haze
 * at its top; then a row of firs of all heights, then big round-crowned trees, and in front old trunks with flaring roots
 * and furrowed bark under a canopy that hangs vines; on the mossy ground mushrooms, ferns, a mossy stone and an old stone
 * arch with a lantern hanging in it. Only the lights glow: on a dark night a moon high in the clear sky between the
 * canopy's crowns, catching a few of their edges; by day the sun's rays slanting down over the far wood; at dusk the sun
 * sinking into the far wood's haze, its rays fanning out. Calm, fireflies drift and glow at dusk and at night, the moon's
 * halo breathes and by day motes of dust float down the rays; lively, leaves come loose from the canopy and tumble down,
 * and the firs and the big trees drift, the firs slower, while the far wood with the sun's light on it stays put.
 * Our own drawing: no game's or film's forest, characters or art.
 */
internal class Forest(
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

    /**
     * Each colour of the scenery with what it was before the light, the haze and the muting: the sun's light
     * brightens these where it falls.
     */
    private val raws = HashMap<Int, Pair<Long, Float>>()

    /**
     * [argb] as the world's light makes it, [haze] far off, and muted: a little greyer, so the forest lies back behind
     * the app list. On a dark night it is cooled and lifted a little towards the moon's blue, so the trees don't go
     * black. Kept in [raws].
     */
    private fun scenery(
        argb: Long,
        haze: Float = FRONT_HAZE,
    ): Int = shown(argb, haze).also { raws.putIfAbsent(it, argb to haze) }

    private fun shown(
        argb: Long,
        haze: Float,
    ): Int {
        val raw = if (tones.dark) mixed(argb, NIGHT_TINT, NIGHT_COOL) else argb
        val lit = Color(tones.scenery(raw, haze))
        val grey = lit.red * GREY_RED + lit.green * GREY_GREEN + lit.blue * GREY_BLUE
        return SkySprites.textSafe(SkySprites.mix(lit, Color(grey, grey, grey), MUTE)).toArgb()
    }

    /** [argb], as the world's light already makes it, in [gain] of [light], if it is the scenery's. */
    private fun sunlit(
        argb: Int,
        gain: Float,
        light: Long,
    ): Int? = raws[argb]?.let { (raw, haze) -> shown(mixed(raw, light, gain), haze) }

    /**
     * How much of the moon's light the crowns' edges catch on a dark night: all of it under a moonlit blue horizon,
     * less under a black one, so that the rims stay faint on a scene gone nearly black.
     */
    private val moonlight =
        (Color(tones.glow(0xFF000000, 1f, 0f)).luminance() / MOONLIT_HORIZON).coerceIn(LEAST_MOONLIGHT, 1f)

    /**
     * [argb] as the world's light makes it, [haze] far off; on a dark night lit towards [moon], as the moon lights a
     * crown's edge that faces it.
     */
    private fun moonlit(
        argb: Long,
        moon: Long,
        haze: Float = FRONT_HAZE,
    ): Int =
        if (tones.dark) {
            SkySprites.textSafe(SkySprites.mix(Color(scenery(argb, haze)), Color(moon), moonlight)).toArgb()
        } else {
            scenery(argb, haze)
        }

    /**
     * A layer's leaves: their colour, the edges the light catches by day, their shaded undersides, the brightest tips
     * by day, and on a dark night here and there an edge that faces the moon.
     */
    private class Leaves(
        val body: Int,
        val lit: Int,
        val shade: Int,
        val tip: Int,
        val rim: Int,
    )

    /** Leaves of [body], [lit] and so on; at night unlit but for the moon's [rim] on the edges facing it. */
    private fun leaves(
        body: Long,
        lit: Long,
        shade: Long,
        tip: Long,
        rim: Long,
        haze: Float,
    ): Leaves {
        val plain = scenery(body, haze)
        return Leaves(
            plain,
            if (tones.dark) plain else scenery(lit, haze),
            scenery(shade, haze),
            if (tones.dark) plain else scenery(tip, haze),
            moonlit(lit, rim, haze),
        )
    }

    /** A layer's bark: its colour, its lit edge, its shaded edge and its furrows. */
    private class Bark(
        val body: Int,
        val lit: Int,
        val shade: Int,
        val furrow: Int,
    )

    private val firLeaves =
        leaves(0xFF2E4C3C, 0xFF3E644C, 0xFF264232, 0xFF48704E, 0xFF2E4C3C, FIR_HAZE)
    private val firBark = scenery(0xFF3A342E, FIR_HAZE)
    private val firGround = scenery(0xFF2E4632, FIR_HAZE)

    private val treeLeaves =
        leaves(0xFF2A4630, 0xFF3A603E, 0xFF203A28, 0xFF4A7446, 0xFF4A5A86, TREE_HAZE)
    private val treeBark =
        Bark(
            scenery(0xFF3C302A, TREE_HAZE),
            scenery(0xFF4C3E34, TREE_HAZE),
            scenery(0xFF302622, TREE_HAZE),
            scenery(0xFF2A221E, TREE_HAZE),
        )
    private val treeGround = scenery(0xFF2A4028, TREE_HAZE)
    private val treeVine = scenery(0xFF30562F, TREE_HAZE)

    private val nearLeaves =
        leaves(0xFF223C28, 0xFF325636, 0xFF1A3220, 0xFF426A3E, 0xFF52628E, FRONT_HAZE)
    private val nearBark =
        Bark(
            scenery(0xFF3E322A),
            scenery(0xFF4E4034),
            scenery(0xFF30261F),
            scenery(0xFF261E18),
        )
    private val knot = scenery(0xFF221A15)
    private val moss = scenery(0xFF3C5E32)
    private val mossLit = scenery(0xFF4C7240)
    private val mossShade = scenery(0xFF2E4828)
    private val soil = scenery(0xFF30271E)
    private val soilDark = scenery(0xFF241D17)
    private val vine = scenery(0xFF30562E)
    private val vineLeaf = scenery(0xFF406C38)
    private val outline = scenery(0xFF262C22)
    private val stone = scenery(0xFF6E746A)
    private val stoneLit = scenery(0xFF84897E)
    private val stoneShade = scenery(0xFF575C53)
    private val rune = scenery(0xFF4E6466)
    private val iron = scenery(0xFF302C26)
    private val lantern = tones.lamp(LANTERN_LIGHT, 0xFF6A6A58)
    private val lanternWarm = tones.lamp(0xFFE0A040, 0xFF4E4E44)
    private val cap = scenery(0xFF8A5040)
    private val capLit = scenery(0xFFA4684E)
    private val spot = scenery(0xFFB8B09C)
    private val stem = scenery(0xFFB0A690)
    private val stemShade = scenery(0xFF8E8674)
    private val fern = scenery(0xFF386A36)
    private val fernLit = scenery(0xFF4E8040)

    // Falling leaves stay a pale gold under the moon, so they show against the blue-green wood.
    private val leaf = moonlit(0xFFA49A48, 0xFF7A765A)
    private val leafLit = moonlit(0xFFC4B868, 0xFF9C9672)
    private val leafShade = moonlit(0xFF7E7436, 0xFF54503C)
    private val fireflyCore = tones.lamp(0xFFF6FFB8, 0xFF000000)
    private val fireflyGlow = tones.lamp(0xFFB8E060, 0xFF000000)
    private val fireflyDim = tones.lamp(0xFF6A8A3A, 0xFF000000)

    /** The moon's light on the crowns' edges facing it, on a dark night; none else. */
    val rimColors: Set<Int> = if (tones.dark) setOf(treeLeaves.rim, nearLeaves.rim) else emptySet()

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
     * The outer edge of the leaves in [out]: by day along the top the light catches its tips, down the left it catches
     * it a little less; its underside is in shade. On a dark night only a few short runs of the edges that face the
     * moon catch its light: the top, and the side towards column [moon] where it is known; none where it doesn't
     * [catch] the moon at all, low down.
     */
    private fun rim(
        out: Picture,
        leaves: Leaves,
        moon: Int? = null,
        catch: Boolean = true,
    ) {
        val filled = out.pixels.copyOf()
        val at = { x: Int, y: Int ->
            x in 0 until out.width && y in 0 until out.height && filled[y * out.width + x] != 0
        }
        for (y in 0 until out.height) {
            for (x in 0 until out.width) {
                if (!at(x, y)) continue
                if (tones.dark) {
                    val side = moon?.let { if (it > x) 1 else -1 }
                    val facing = !at(x, y - 1) || (side != null && !at(x + side, y))
                    if (catch && facing && hash(RIM_EVERY, x.toLong() / 2, y.toLong()) == 0) {
                        out[x, y] = leaves.rim
                    } else if (!at(x, y + 1)) {
                        out[x, y] = leaves.shade
                    }
                    continue
                }
                when {
                    !at(x, y - 1) -> out[x, y] = leaves.tip
                    !at(x, y + 1) -> out[x, y] = leaves.shade
                    !at(x - 1, y) -> out[x, y] = leaves.lit
                }
            }
        }
    }

    /** A bush about [radius] across each way with its [rim], too low to catch the moon: [leafy] in its own picture. */
    private fun bush(
        radius: Int,
        seed: Long,
        leaves: Leaves,
    ): Picture {
        val size = (radius + MARGIN) * 2 + 1
        val out = Picture(size, size)
        leafy(out, size / 2, size / 2, radius, seed, leaves)
        rim(out, leaves, catch = false)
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
     * foot, widening down to a skirt over a short trunk; lit along its left by day, shaded on its right and under each
     * tier. Each fir has its own number of tiers, each tier its own height, so no two firs' tiers line up.
     */
    private fun fir(
        tall: Int,
        seed: Long,
        leaves: Leaves,
        bark: Int,
    ): Picture {
        val half = max(1, (tall * (FIR_WIDTH + hash(FIR_WIDTHS, seed, 7) / PERCENT)).roundToInt())
        val stem = max(1, tall / FIR_STEM)
        val boughs = tall - stem
        // Tiers from the tip down, each a little taller than the one above, give or take.
        val count = (FIR_TIERS - 1 + hash(3, seed, 8)).coerceAtMost(max(1, boughs / 2))
        val weights = List(count) { k -> 1f + k * FIR_TIER_GROW + hash(FIR_TIER_JITTER, seed, k.toLong(), 9) / PERCENT }
        val ends = weights.runningReduce { a, b -> a + b }.map { (it / weights.sum() * boughs).roundToInt() }
        val out = Picture(half * 2 + 3, tall)
        val cx = half + 1
        var start = 0
        ends.forEach { end ->
            val rows = max(1, end - start)
            for (y in start until min(end, boughs)) {
                val inTier = y - start
                val foot = inTier == rows - 1
                val cone = (y + 1f) / boughs * half
                val reach = (cone * (FIR_TIER_TOP + (1 - FIR_TIER_TOP) * (inTier + 1f) / rows)).roundToInt()
                val left = cx - reach - if (foot && hash(2, seed, y.toLong()) == 0) 1 else 0
                val right = cx + reach + if (foot && hash(2, seed, y + 1L) == 0) 1 else 0
                for (x in left..right) {
                    out[x, y] =
                        when {
                            y == 0 -> leaves.tip
                            foot && x <= left + 1 -> leaves.lit
                            foot && x > cx - reach / 2 -> leaves.shade
                            x > cx + reach / 3 -> leaves.shade
                            else -> leaves.body
                        }
                }
            }
            start = end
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
        trunk(out, cx, reach, out.height - 1, thick, treeBark, seed)
        leafy(foliage, cx, reach, radius, seed, treeLeaves)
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
                    out[x, y] = treeBark.body
                    out[x, y - 1] = treeBark.lit
                }
                leafy(foliage, x, y - 1, max(2, radius / BOUGH_LEAVES), seed + b + 1, treeLeaves)
            }
        }
        rim(foliage, treeLeaves)
        out.draw(foliage, 0, 0)
        repeat(vines) { k ->
            val x = cx - radius / 2 + hash(max(1, radius), seed, k.toLong(), 3)
            val from = reach + (radius * FLAT).roundToInt()
            val length = radius / 2 + hash(max(1, radius), seed, k.toLong(), 4)
            for (y in from until min(out.height - 2, from + length)) out[x, y] = treeVine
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

    /**
     * The moon's middle and radius, and its halo's width: high in the clear sky between the canopy's crowns. At dusk
     * the sun sets behind the far wood below it.
     */
    private val moonRadius = sized(MOON_RADIUS, 2)
    private val haloWidth = sized(HALO, 1)
    private val moonX = across(MOON_AT)
    private val moonY = top + moonRadius + haloWidth * 2

    /** The first row below the moon and its halo: the drifting rows of trees keep below it, so it is never hidden. */
    private val clear = moonY + moonRadius + haloWidth * 2 + 2

    /** The far wood's foot, and the deeper wood's lower down. */
    private val farBase = row(FAR_BASE)
    private val deepBase = farBase + ((floor - farBase) * DEEP_SHARE).roundToInt()

    /** The rows of trees' feet, farther ones higher up. */
    private val firBase = floor - sized(FIR_UP)
    private val treeBase = floor - sized(TREE_UP)

    /**
     * The far wood's skyline, column by column: rolling, higher here and lower there, with clearings where it drops
     * low and no tree stands.
     */
    private val skyline: IntArray =
        IntArray(width) { x ->
            val rise = sized(FAR_RISE, 2)
            farBase - (rolling(x) * rise).roundToInt()
        }

    /** A smooth rise and fall along the far wood, 0 to 1: two lengths of hills over each other. */
    private fun rolling(x: Int): Float {
        fun wave(
            length: Int,
            seed: Long,
        ): Float {
            val knot = x / length
            val t = (x % length).toFloat() / length
            val ease = (1 - cos(t * PI.toFloat())) / 2
            val a = hash(PERCENT.toInt(), seed, knot.toLong()) / PERCENT
            val b = hash(PERCENT.toInt(), seed, knot + 1L) / PERCENT
            return a + (b - a) * ease
        }
        val long = sized(FAR_HILLS, FAR_LEAST_HILLS)
        return (wave(long, 1) * (1 - FAR_RIPPLE) + wave(max(2, long / 3), 2) * FAR_RIPPLE).coerceIn(0f, 1f)
    }

    /** Whether the far wood has a clearing at column [x]: no tree on its skyline there. */
    private fun clearing(x: Int): Boolean = rolling(x) < FAR_CLEARING

    /**
     * Where the sun's light falls on the far wood: for each pixel the step of its light, 0 the brightest, or -1. By
     * day slanting rays from up on the left; at dusk the low sun's glow round where it sets behind the far wood, and
     * warm rays fanning down from there. None at night, nor when tiny.
     */
    private val shafts: IntArray = IntArray(width * height) { -1 }

    /** The light the sun brings: a pale noon's, or the warm light of dusk. */
    private val sun = if (tones.warm) DUSK_SUN else SUN

    /** A day's ray of sunlight: the column it starts from on its top row, and how wide it is. */
    private class Ray(
        val x: Int,
        val wide: Int,
    )

    /** The rows a day's rays fall over: from the far wood's highest top down to the big trees' ground. */
    private val rayTop = skyline.min() - sized(DOME_MIN + DOME_SPREAD, 2)
    private val rayBottom = treeBase

    /** By day the rays, spread over the width with a little jitter; none at dusk, at night, or when tiny. */
    private val rays: List<Ray> =
        if (tones.night || tiny || rayBottom - rayTop < RAY_MIN_ROWS) {
            emptyList()
        } else {
            // Each ray wholly on the screen, from its top to its foot.
            val wide = sized(RAY_WIDE + RAY_SPREAD, 2)
            val span = width - (rayBottom - rayTop) / RAY_SLANT - wide
            val count = if (span < 1) 0 else max(1, span / sized(RAY_GAP, RAY_LEAST_GAP))
            List(count) { i ->
                val n = i.toLong()
                Ray(
                    i * span / count + hash(max(1, span / count / 2), n, 1),
                    sized(RAY_WIDE + hash(RAY_SPREAD, n, 2), 2),
                )
            }
        }

    /** The column [ray] covers first on row [y]: slanting down to the right, as the sun stands up on the left. */
    private fun rayX(
        ray: Ray,
        y: Int,
    ): Int = ray.x + (y - rayTop) / RAY_SLANT

    /** At dusk the sun, low behind the far wood under the clear sky. */
    private val sunX = moonX
    private val sunY = skyline[sunX.coerceIn(0, width - 1)] + sized(SUN_DOWN)

    init {
        if (!tones.dark && !tiny) {
            if (!tones.warm) {
                rays.forEach { ray ->
                    for (y in max(top, rayTop)..rayBottom) {
                        val band = (y - rayTop) * RAY_BANDS / (rayBottom - rayTop)
                        val x0 = rayX(ray, y)
                        for (k in 0 until ray.wide) {
                            val edge = if (k == 0 || k == ray.wide - 1) 1 else 0
                            shine(x0 + k, y, RAY_FROM + min(RAY_BANDS - 1, band + edge))
                        }
                    }
                }
            } else {
                val disc = sized(SUN_RADIUS, 2).toFloat()
                val glow = sized(DUSK_GLOW, DUSK_LEAST_GLOW).toFloat()
                for (y in top..floor) {
                    for (x in 0 until width) {
                        val dx = (x - sunX).toFloat()
                        val dy = (y - sunY).toFloat()
                        val far = sqrt(dx * dx + dy * dy)
                        // The sun sinking into the haze, the glow round it in rings, then its rays fanning out.
                        when {
                            far <= disc -> {
                                shine(x, y, 0)
                            }

                            far < glow -> {
                                shine(x, y, 1 + ((far - disc) / (glow - disc) * DUSK_RINGS).toInt())
                            }

                            dy > 0 && DUSK_RAYS.any { abs(atan2(dx, dy) - it) < DUSK_RAY_WIDTH } -> {
                                shine(x, y, 1 + DUSK_RINGS + ((far - glow) / (floor - sunY + 1) * DUSK_FADE).toInt())
                            }
                        }
                    }
                }
            }
        }
    }

    /** Lets the sun's light fall on [x], [y] at step [gain] of [SUN_GAINS], unless a brighter one falls there already. */
    private fun shine(
        x: Int,
        y: Int,
        gain: Int,
    ) {
        if (x !in 0 until width || y !in 0 until height || gain >= SUN_GAINS.size) return
        val i = y * width + x
        if (shafts[i] < 0 || gain < shafts[i]) shafts[i] = gain
    }

    /** Whether the sun's light falls on [x], [y]: in a ray, or at dusk in the glow round the sun. */
    fun inShaft(
        x: Int,
        y: Int,
    ): Boolean = x in 0 until width && y in 0 until height && shafts[y * width + x] >= 0

    /** The colours the sun's light makes of the far wood's, by colour and step. */
    private val sunlitColours = HashMap<Long, Int>()

    /** The colours only the sun's light makes, of the far wood's: found nowhere else in the scenery. */
    val sunlight: Set<Int>

    // ---- The layers ----

    /**
     * The far wood, which stays put: a rolling skyline of round treetops, with clearings, its top fading
     * into the haze; a deeper row of treetops lower down, then one colour down to the ground. Where the sun's light
     * falls it is brighter, in flat steps.
     */
    private fun farWood(): Picture {
        // First the shapes, in codes: the wood and its lit edges, the deeper wood and its lit edges.
        val mask = Picture(width, height)
        for (x in 0 until width) for (y in skyline[x]..floor) mask[x, y] = BODY
        val gap = sized(FAR_GAP, 2)
        val count = max(1, width / gap)
        repeat(count) { i ->
            val n = i.toLong()
            val x = i * width / count + hash(max(1, gap / 2), n, 1)
            if (clearing(x.coerceIn(0, width - 1))) return@repeat
            val big = 0.5f + rolling(x.coerceIn(0, width - 1))
            val shape = dome(sized(((DOME_MIN + hash(DOME_SPREAD, n, 4)) * big).roundToInt(), 1), BODY, LIT)
            mask.draw(shape, x - shape.width / 2, skyline[x.coerceIn(0, width - 1)] - shape.height + 2)
        }
        if (!tiny) {
            val deepGap = sized(DEEP_GAP, 3)
            val deep = max(1, width / deepGap)
            repeat(deep) { i ->
                val n = i.toLong()
                val dome = dome(sized(DEEP_MIN + hash(DEEP_SPREAD, n, 6), 2), DEEP, DEEP_LIT)
                val x = i * width / deep + hash(max(1, deepGap / 2), n, 7)
                mask.draw(dome, x - dome.width / 2, deepBase - dome.height + 1 + hash(DEEP_JITTER, n, 8))
            }
            for (y in deepBase + 1..floor) for (x in 0 until width) mask[x, y] = DEEP
        }
        // Then the colours: the higher, the hazier, in a few flat steps up to the top.
        val highest = (0 until mask.pixels.size).firstOrNull { mask.pixels[it] != 0 }?.let { it / width } ?: farBase
        val steps = max(1, farBase - highest)
        val haze = { y: Int ->
            if (y >= farBase) farHaze else farHaze + FAR_FADE * ((farBase - y) * FAR_STEPS / steps + 1) / FAR_STEPS
        }
        val colours = HashMap<Pair<Int, Float>, Int>()
        val out = Picture(width, height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val code = mask[x, y]
                if (code == 0) continue
                val argb =
                    when (code) {
                        BODY -> colours.getOrPut(code to haze(y)) { farLeaves(haze(y)).body }
                        LIT -> colours.getOrPut(code to haze(y)) { farLeaves(haze(y)).lit }
                        DEEP -> colours.getOrPut(code to deepHaze) { scenery(FAR_DEEP, deepHaze) }
                        else -> colours.getOrPut(code to deepHaze) { deepLit }
                    }
                val gain = shafts[y * width + x]
                out[x, y] =
                    if (gain < 0) {
                        argb
                    } else {
                        sunlitColours.getOrPut((argb.toLong() shl GAIN_KEY) or gain.toLong()) {
                            sunlit(argb, SUN_GAINS[gain], sun) ?: argb
                        }
                    }
            }
        }
        return out
    }

    /**
     * How hazy the far wood is: at dusk a little less, as its haze would be as bright as text allows already, and the
     * setting sun's glow wants room to lighten it.
     */
    private val dusk = tones.warm && !tones.dark
    private val farHaze = if (dusk) DUSK_FAR_HAZE else FAR_HAZE
    private val deepHaze = if (dusk) DUSK_DEEP_HAZE else DEEP_HAZE
    private val deepLit = scenery(if (tones.dark) FAR_DEEP else FAR_DEEP_LIT, deepHaze)

    /** The far wood's leaves [haze] far off. */
    private fun farLeaves(haze: Float) = leaves(FAR_TREE, FAR_LIT, FAR_TREE, FAR_LIT, FAR_TREE, haze)

    /**
     * A row of tall firs farther off on their own strip of ground, of all heights, their feet a little up and down,
     * with gaps where the far wood shows through. Every shape comes round the width, with no dithering, so the row
     * drifts without a seam; none reaches up to the moon.
     */
    private fun firs(): Picture {
        val out = Picture(width, height)
        strip(out, firBase, firGround)
        val gap = sized(FIR_GAP, TINY_FIR_GAP)
        val count = max(1, width / gap)
        val rise = max(3, firBase - clear)
        // The taller ones first, so the shorter ones stand in front.
        val firs =
            (0 until count)
                .filter { hash(FIR_GAPS, it.toLong(), 1) != 0 }
                .map { i ->
                    val n = i.toLong()
                    val foot = firBase + hash(FIR_FEET, n, 4)
                    val tall = min((rise * (FIR_LEAST + hash(FIR_HEIGHTS, n, 2) / PERCENT)).roundToInt(), foot - clear)
                    Triple(i, foot, max(3, tall))
                }.sortedByDescending { it.third }
        firs.forEach { (i, foot, tall) ->
            val n = i.toLong()
            val fir = fir(tall, n + FIR_SEED, firLeaves, firBark)
            val x = i * width / count + hash(max(1, gap / 3), n, 3)
            wrapped(out, fir, x - fir.width / 2, foot - fir.height + 1)
        }
        return out
    }

    /**
     * A row of big trees nearer: thick trunks up to wide crowns that hang a vine or two, bushes between them, on their
     * own ground. None reaches up to the moon.
     */
    private fun bigTrees(): Picture {
        val out = Picture(width, height)
        strip(out, treeBase, treeGround)
        if (tiny) return out
        val gap = sized(TREE_GAP, TREE_LEAST_GAP)
        val count = max(1, width / gap)
        val crownRow = row(TREE_CROWN)
        val bushGap = sized(BUSH_GAP, BUSH_LEAST_GAP)
        repeat(max(1, width / bushGap)) { i ->
            val n = i.toLong()
            val bush = bush(sized(BUSH + hash(BUSH_SPREAD, n, 5), 2), n + BUSH_SEED, treeLeaves)
            val x = i * width / max(1, width / bushGap) + hash(max(1, bushGap / 2), n, 6)
            wrapped(out, bush, x - bush.width / 2, treeBase + 1 - bush.height * 2 / 3)
        }
        repeat(count) { i ->
            val n = i.toLong()
            val radius = sized(TREE_RADIUS + hash(TREE_SPREAD, n, 1), TREE_LEAST_RADIUS)
            val reach = radius + MARGIN
            val tall =
                min(treeBase - crownRow + hash(sized(TREE_JITTER, 1), n, 2), treeBase - clear - reach)
                    .coerceAtLeast(1)
            val tree = tree(radius, sized(TREE_TRUNK, 2), tall, n + TREE_SEED, VINES)
            val x = width / count / 2 + i * width / count + hash(max(1, gap / 4), n, 3)
            wrapped(out, tree, x - tree.width / 2, treeBase - tree.height + 1)
        }
        return out
    }

    /** A strip of ground from [base] down, a tuft of grass standing up from it here and there. */
    private fun strip(
        out: Picture,
        base: Int,
        ground: Int,
    ) {
        for (x in 0 until width) {
            for (y in base..floor) out[x, y] = ground
            if (hash(TUFTS, x.toLong(), base.toLong()) == 0) out[x, base - 1] = ground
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
        rim(leaves, nearLeaves, moonX)
        out.draw(leaves, 0, 0)
        vines(out)
        ferns(out)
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
        val wood = farWood().keptLow()
        val rows = listOf(firs().keptLow(), bigTrees().keptLow(), front().keptLow())
        val elsewhere = rows.flatMap { it.colors } + wood.pixels.filterIndexed { i, _ -> shafts[i] < 0 }
        sunlight = sunlitColours.values.toSet() - elsewhere.toSet()
        val (farTop, far) = wood.cropped()
        val (firsTop, firs) = rows[0].cropped()
        val (treesTop, trees) = rows[1].cropped()
        val (nearTop, near) = rows[2].cropped()
        layers =
            listOf(
                BackdropLayer(farTop, far),
                BackdropLayer(firsTop, firs, FIR_DRIFT),
                BackdropLayer(treesTop, trees, TREE_DRIFT),
                BackdropLayer(nearTop, near),
            )
    }

    // ---- What moves ----

    /**
     * On a dark night the moon in [HALOS] looks, its halo from faintest to brightest: a pale disc with a few darker
     * seas and its lower right a little darker, in two rings of glow over the sky. None at dusk or by day.
     */
    val moonLooks: List<Picture> =
        if (!tones.dark) {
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
            picture(mapOf('m' to tones.scenery(it, FAR_HAZE)), "m")
        }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            if (moonLooks.isNotEmpty()) {
                val look = moonLooks[if (calm) breath(step) else HALOS / 2]
                add(PlacedPicture(look, moonX - look.width / 2, moonY - look.height / 2, BackdropLayer.BEFORE_ALL))
            }
            if (calm) motes(step)
            if (lively && !tiny) leaves(step)
            if (calm && tones.night) fireflies(step)
        }

    /** How bright the moon's halo is at [step]: up and down again slowly, a look at a time. */
    private fun breath(step: Long): Int {
        val wave = (1 - cos(2 * PI * step / BREATH_STEPS)) / 2
        return (wave * (HALOS - 1)).roundToInt()
    }

    /**
     * By day a few motes of dust float slowly down each ray over the far wood, glinting now and then, and go on down
     * behind the trees.
     */
    private fun MutableList<PlacedPicture>.motes(step: Long) {
        val moteTop = max(rayTop, skyline.min())
        val rows = rayBottom - moteTop
        rays.forEachIndexed { i, ray ->
            repeat(MOTES) { m ->
                val n = (i * MOTES + m).toLong()
                val period = rows * MOTE_SLOW + hash(rows * MOTE_SLOW, n, 1)
                val t = (step + hash(period, n, 2)) % period
                // Down to the big trees' ground, behind which it goes.
                val fall = (t * (rows - RAY_FADE + 1) / period).toInt()
                val y = moteTop + RAY_FADE + fall
                val inside = 1 + hash(max(1, ray.wide - 2), n, 3)
                val sway = (sin(2 * PI * t / MOTE_SWAY + n) * (ray.wide / 2 - 1).coerceAtLeast(0)).roundToInt()
                val x = rayX(ray, y) + (inside + sway).coerceIn(1, max(1, ray.wide - 2))
                val look =
                    when {
                        fall < MOTE_FAINT_ROWS -> 0
                        (t / MOTE_GLINT + n) % MOTE_GLINTS == 0L -> 2
                        else -> 1
                    }
                add(PlacedPicture(moteLooks[look], x, y, FAR_LAYER))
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
            add(PlacedPicture(leafLooks[look], x, y, TREE_LAYER))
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
            add(PlacedPicture(fireflyLooks[glow], x.mod(width) - 1, y, if (i % 2 == 0) NEAR_LAYER else TREE_LAYER))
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
        const val QUIET_SHARE = 0.12f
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

        const val PERCENT = 100f
        const val PRIME = 31

        /** How hazy each row of trees is, the far wood's top fading this much more in so many steps. */
        const val FRONT_HAZE = 0.12f
        const val TREE_HAZE = 0.2f
        const val FIR_HAZE = 0.28f
        const val FAR_HAZE = 0.52f
        const val DEEP_HAZE = 0.44f
        const val DUSK_FAR_HAZE = 0.3f
        const val DUSK_DEEP_HAZE = 0.24f
        const val FAR_FADE = 0.25f
        const val FAR_STEPS = 3

        /** The scenery's colours are this much greyer, to lie back behind the list; at night cooler and lifted. */
        const val MUTE = 0.3f
        const val GREY_RED = 0.299f
        const val GREY_GREEN = 0.587f
        const val GREY_BLUE = 0.114f
        const val NIGHT_TINT = 0xFF6878A8L
        const val NIGHT_COOL = 0.3f

        /** At night one in this many short runs of a crown's edges facing the moon catches its light. */
        const val RIM_EVERY = 3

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
        const val FAR_BASE = 0.42f
        const val DEEP_SHARE = 0.4f
        const val DEEP_JITTER = 3
        const val FAR_GAP = 7
        const val DOME_MIN = 4
        const val DOME_SPREAD = 4
        const val DEEP_GAP = 10
        const val DEEP_MIN = 4
        const val DEEP_SPREAD = 4

        /** The far wood's skyline rises this far over its foot, in hills about so long, a ripple over them. */
        const val FAR_RISE = 22
        const val FAR_HILLS = 34
        const val FAR_LEAST_HILLS = 8
        const val FAR_RIPPLE = 0.3f

        /** Where the skyline is lower than this share of its rise, there is a clearing. */
        const val FAR_CLEARING = 0.28f

        /** The far wood's shapes in codes, before their colours: the wood and its lit edges, the deeper wood's. */
        const val BODY = 1
        const val LIT = 2
        const val DEEP = 3
        const val DEEP_LIT = 4

        /** Firs are this wide for their height and up to so many hundredths more, their trunk this share of it. */
        const val FIR_WIDTH = 0.2f
        const val FIR_WIDTHS = 6
        const val FIR_STEM = 20
        const val FIR_TRUNK = 3

        /** A fir has this many tiers, give or take one; each lower one a little taller, give or take. */
        const val FIR_TIERS = 6
        const val FIR_TIER_GROW = 0.15f
        const val FIR_TIER_JITTER = 40

        /** A tier's top is this share of its foot's width. */
        const val FIR_TIER_TOP = 0.55f

        /** The sun's light by day and at dusk, and how much of it falls on the far wood, step by step. */
        const val SUN = 0xFFE8F0B0L
        const val SUN_DIM = 0xFFB8C890L
        const val DUSK_SUN = 0xFFFFB060L
        val SUN_GAINS = listOf(0.8f, 0.5f, 0.34f, 0.22f, 0.14f, 0.08f)
        const val GAIN_KEY = 8

        /** A day's rays: in so many steps down, how far apart and how wide, slanting a column every so many rows. */
        const val RAY_BANDS = 4
        const val RAY_FROM = 2
        const val RAY_MIN_ROWS = 8
        const val RAY_GAP = 46
        const val RAY_LEAST_GAP = 20
        const val RAY_WIDE = 6
        const val RAY_SPREAD = 4
        const val RAY_SLANT = 2
        const val RAY_FADE = 2

        /** At dusk the sun sets so far below the skyline; its glow, in rings, and its rays fanning out, fading. */
        const val SUN_DOWN = 4
        const val SUN_RADIUS = 5
        const val DUSK_GLOW = 20
        const val DUSK_LEAST_GLOW = 5
        const val DUSK_RINGS = 2
        val DUSK_RAYS = listOf(-1.0f, -0.45f, 0.15f, 0.7f)
        const val DUSK_RAY_WIDTH = 0.06f
        const val DUSK_FADE = 3

        /** The firs: their foot, how far apart, how many gaps, their feet up and down, how tall, how fast they drift. */
        const val FIR_UP = 4
        const val FIR_GAP = 13
        const val TINY_FIR_GAP = 5
        const val FIR_GAPS = 6
        const val FIR_FEET = 3
        const val FIR_LEAST = 0.5f
        const val FIR_HEIGHTS = 50
        const val FIR_SEED = 20L
        const val FIR_DRIFT = 24

        /** The big trees: their foot, how far apart, where their crowns are, how big, how fast they drift. */
        const val TREE_UP = 2
        const val TREE_GAP = 60
        const val TREE_LEAST_GAP = 40
        const val TREE_CROWN = 0.3f
        const val TREE_RADIUS = 12
        const val TREE_LEAST_RADIUS = 6
        const val TREE_SPREAD = 3
        const val TREE_JITTER = 10
        const val TREE_TRUNK = 5
        const val TREE_SEED = 40L
        const val TREE_DRIFT = 10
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

        const val LEFT_TRUNK = 0.06f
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

        const val ARCH_AT = 0.62f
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

        const val MOON_RADIUS = 8
        const val HALO = 2
        const val MOON_AT = 0.5f
        const val MOON = 0xFFF6F0DCL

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

        /** The layers: the far wood, the firs, the big trees, the front. */
        const val FAR_LAYER = 0
        const val TREE_LAYER = 2
        const val NEAR_LAYER = 3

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

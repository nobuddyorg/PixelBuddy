package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The synthwave highway (#313): a straight road running to the horizon over a glowing grid, as a retro racer's night
 * drive has it. The grid's lines run out from one vanishing point on the horizon, its rows closer and closer towards
 * it; the road is a darker band with glowing edges and dashes down its middle, to the same point. Low behind the
 * horizon a hazy ridge of mountains and a darker, nearer one with a thin glowing rim, both low in the middle where the
 * road meets the sky; between them a big half sun, setting behind the near ridge, warm yellow at its top and magenta
 * at its foot, its lower half cut by gaps that widen downwards; the far ridge's haze lies behind it, so that ridge
 * never hides the sun. A few palms line the road on either side, just off its edge, receding to the
 * vanishing point, smaller and hazier the further off they are: dark silhouettes, each a curved trunk and a full
 * crown of feathered fronds. The
 * grid fades into the haze at the horizon and into the plain dark ground of the quiet bottom. The hour sets the light:
 * a glowing sun at dusk, a paler one under a day's sky, at night no sun (the sky has its own moon) and a dimmer grid.
 * Our own drawing: no game's road, car or art.
 *
 * - Still: one picture.
 * - Calm: the grid's rows and the road's dashes run slowly towards you, round and round without a seam.
 * - Lively: now and then a car's pair of tail lights passes along the road and recedes into the distance, and now
 *   and then an oncoming car's headlights come up the left lane out of the distance. The sun, the ridges, the ground
 *   and the palms stay put. Rarely, not on small screens, a surprise (#332): a silver wedge-shaped sports car stands in
 *   the right lane with its doors swung up like wings, swings them down and races off up the lane, leaving a straight
 *   glowing line of light on the road that hangs a moment and fades from its tail; the right lane keeps it right of
 *   the middle, away from home's app names. A car of our own, no real one's.
 *
 * Every picture is drawn once at construction; a frame only places them.
 */
internal class SynthwaveHighway(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the striped sun over the road and the palms. */
    override val focus: BackdropFocus = BackdropFocus(0.25f, 0.64f, 0.75f, 0.83f)

    private val width = area.width
    private val height = area.height

    // ---- Rows and columns ----

    /** The first row of the quiet bottom, plain dark ground for the app list. */
    val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The first row the world may use: just below the middle of the screen. */
    private val top: Int = height / 2 + 1 + lowered(QUIET_SHARE, MIN_QUIET)

    /** The rows from [top] down to the quiet bottom. */
    private val room: Int = max(1, quiet - top)

    /** The scene keeps to [MAX_SCENE] columns in the middle of a wide screen; the grid and the ridges go on. */
    private val sceneWide = min(width, MAX_SCENE)

    /** The smallest previews get the sun, the ridges and the grid; no palms or car. Small ones no surprise (#332). */
    private val tiny = sceneWide < TINY_WIDTH || room < TINY_ROOM
    private val small = !tiny && (sceneWide < SMALL_WIDTH || room < SMALL_ROOM)

    /** The horizon: the ground starts on it, the mountains stand on it. */
    val horizon: Int = top + max(2, (room * HORIZON_SHARE).roundToInt())

    /** The rows of ground from the horizon down to the quiet bottom. */
    private val span: Int = max(1, quiet - horizon)

    /** The vanishing point's column: the road and the grid's lines run to it, the sun stands over it. */
    val vanish: Int = width / 2

    /** How far out from the vanishing column a line [slope] out lies [d] rows below the horizon, in whole columns. */
    private fun out(
        slope: Float,
        d: Float,
    ): Int = (slope * d).roundToInt()

    /** The road's half width [d] rows below the horizon, its edge included. */
    fun roadHalf(d: Int): Int = out(ROAD_SLOPE, d.toFloat())

    // ---- Colours ----

    /** The light of the hour: the warm light of dusk or dawn; and the dark of night, with no sun. */
    private val dusk = tones.warm && !tones.dark
    private val sunUp = !tones.dark

    /** The hour's own tones of the ground, the road, the ridges and the palms. */
    private val hour: LongArray =
        when {
            tones.dark -> NIGHT_TONES
            dusk -> DUSK_TONES
            else -> DAY_TONES
        }

    /** The hour's neon: the grid's lines, the road's edges, the rims. */
    private val neon: LongArray =
        when {
            tones.dark -> NIGHT_NEON
            dusk -> DUSK_NEON
            else -> DAY_NEON
        }

    /** How strongly the neon shows over what it lies on: dim at night, soft by day. */
    private val glowShare: Float =
        when {
            tones.dark -> NIGHT_GLOW
            dusk -> DUSK_GLOW
            else -> DAY_GLOW
        }

    /** The sky's colour just over the horizon: what the distance hazes into. */
    private val skyAt: Color = Color(tones.glow(0xFF000000, horizon.toFloat() / height, 0f))

    /** [argb] as the hour's light makes it, hazed [haze] (0 near, 1 lost in it) into the sky over the horizon. */
    private fun hazed(
        argb: Long,
        haze: Float,
    ): Int = SkySprites.textSafe(SkySprites.mix(Color(tones.scenery(argb, 0f)), skyAt, haze)).toArgb()

    /** [base] with [amount] of the light [light] over it, as bright as text allows at most: a glow on it. */
    private fun lit(
        base: Int,
        light: Long,
        amount: Float,
    ): Int = SkySprites.textSafe(SkySprites.mix(Color(base), Color(light), amount)).toArgb()

    private val ground = hazed(hour[GROUND], GROUND_HAZE)
    private val groundDeep = hazed(hour[GROUND_DEEP], 0f)
    private val road = hazed(hour[ROAD], GROUND_HAZE)
    private val roadDeep = hazed(hour[ROAD_DEEP], 0f)

    /** The ground right at the horizon, lost in the haze. */
    private val horizonHaze = SkySprites.textSafe(SkySprites.mix(Color(ground), skyAt, HORIZON_HAZE)).toArgb()

    /** The grid's lines and the road's edges, from faint to full: index 0 is none. */
    val gridTones: IntArray =
        IntArray(LEVELS + 1) { if (it == 0) 0 else lit(ground, neon[GRID], glowShare * it / LEVELS) }
    val edgeTones: IntArray =
        IntArray(LEVELS + 1) { if (it == 0) 0 else lit(road, neon[EDGE], glowShare * it / LEVELS) }

    /** The dashes down the road's middle: lit at dusk and at night, painted by day; and the same far off. */
    private val dash = tones.lamp(DASH_LIGHT, DASH_PAINT)
    private val dashFar = SkySprites.textSafe(SkySprites.mix(Color(road), Color(dash), DASH_FAR)).toArgb()

    /** The ridges: the far one pale and hazy, the near one darker with a glowing rim. */
    private val farRidge = hazed(hour[FAR], FAR_HAZE)
    private val farRim = lit(farRidge, neon[RIM], glowShare * FAR_RIM)
    private val nearRidge = hazed(hour[NEAR], NEAR_HAZE)
    val nearRim: Int = lit(nearRidge, neon[RIM], glowShare * NEAR_RIM)

    /** A car's tail lights, bright and dim: their own light, by day and by night. */
    private val tailLight = SkySprites.textSafe(Color(TAIL_LIGHT)).toArgb()
    private val tailDim = SkySprites.textSafe(Color(TAIL_DIM)).toArgb()

    /** An oncoming car's headlights, bright and dim. */
    private val headLight = SkySprites.textSafe(Color(HEAD_LIGHT)).toArgb()
    private val headDim = SkySprites.textSafe(Color(HEAD_DIM)).toArgb()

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

    /** A ridge's line along [x], 0 to 1: big summits of uneven heights, shoulders and spurs on them. */
    private fun crest(
        x: Int,
        cells: Int,
        seed: Long,
    ): Float {
        val at = x.toFloat()
        return RIDGE_BIG * ridged(at, cells, seed) + RIDGE_MID * ridged(at, cells * SHOULDERS, seed + 1) +
            RIDGE_SMALL * ridged(at, cells * SPURS, seed + 2) + RIDGE_FINE * loop(at, cells * JAGS, seed + 3)
    }

    private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    /**
     * How strongly the grid shows [d] rows below the horizon, from 0 (not at all) to [LEVELS]: faint in the haze at
     * the horizon, strongest in the middle of the ground, gone again just over the quiet bottom.
     */
    fun level(d: Float): Int {
        val far = smooth((d - FADE_FROM) / (span * FADE_IN))
        val near = smooth((span - d) / (span * FADE_OUT))
        return (far * near * LEVELS).roundToInt().coerceIn(0, LEVELS)
    }

    // ---- The ridges ----

    /**
     * The far ridge's height over the horizon in each column: a range of uneven summits round the width, tallest far
     * to either side and low in the middle, where the road meets the sky.
     */
    val farTall: IntArray =
        IntArray(width) { x ->
            val most = room * FAR_TALL
            val turn = 2 * PI * (x - vanish) / width
            val reach = FAR_LOW + (1 - FAR_LOW) * (1 - cos(turn).toFloat()) / 2
            val rise = FAR_FLOOR + (1 - FAR_FLOOR) * crest(x, max(1, width / FAR_CELL), FAR_SEED)
            max(1, (most * reach * rise).roundToInt())
        }

    /** The near ridge's height over the horizon in each column: lower, with a wide valley round the road. */
    val nearTall: IntArray =
        IntArray(width) { x ->
            val most = room * NEAR_TALL
            val reach = NEAR_LOW + (1 - NEAR_LOW) * smooth(abs(x - vanish) / (sceneWide * VALLEY))
            val rise = NEAR_FLOOR + (1 - NEAR_FLOOR) * crest(x, max(1, width / NEAR_CELL), NEAR_SEED)
            max(0, (most * reach * rise).roundToInt())
        }

    /**
     * Draws a ridge [tall] over the horizon into [out] in [fill], with a thin [rim] along its crest: down each step of
     * the crest too, so the rim is one unbroken line. Where [round], the crest comes round the width.
     */
    private fun ridge(
        out: Picture,
        tall: IntArray,
        fill: Int,
        rim: Int,
        round: Boolean,
    ) {
        val crest = { x: Int ->
            val c = if (round) x.mod(width) else x.coerceIn(0, width - 1)
            horizon - tall[c]
        }
        for (x in 0 until width) {
            val y0 = crest(x)
            val rimTo = max(y0, max(crest(x - 1), crest(x + 1)) - 1)
            for (y in max(0, y0)..horizon) out[x, y] = if (y <= rimTo && y < horizon) rim else fill
        }
    }

    /** The far ridge, the whole height of the area: pale and flat, its crest a little lighter. */
    val farLand: Picture = Picture(width, height).also { ridge(it, farTall, farRidge, farRim, true) }

    // ---- The ground, the road and the near ridge ----

    /**
     * The near land, the whole height of the area: the near ridge with its glowing rim on the horizon; the ground
     * under it, hazy at the horizon, with the grid's lines running out from the vanishing point; the road over it to
     * the same point, its edges glowing; the quiet bottom plain and darkening downwards.
     */
    val nearLand: Picture =
        Picture(width, height).also { out ->
            ridge(out, nearTall, nearRidge, nearRim, false)
            // The ground: hazy at the horizon, darkening down the quiet bottom; the road the same, darker.
            val hazeRows = max(2, (span * HAZE_SHARE).roundToInt())
            for (x in 0 until width) {
                out.gradient(x, horizon, horizon + hazeRows, horizonHaze, ground, tones.dithering)
                for (y in horizon + hazeRows until quiet) out[x, y] = ground
                out.gradient(x, quiet, height, ground, groundDeep, tones.dithering)
            }
            val roadShades = Picture(width, height)
            for (x in 0 until width) {
                for (y in horizon until quiet) roadShades[x, y] = road
                roadShades.gradient(x, quiet, height, road, roadDeep, tones.dithering)
            }
            // The grid's lines out from the vanishing point, where they lie far enough apart to tell.
            for (y in horizon + 1 until quiet) {
                val d = (y - horizon).toFloat()
                val level = level(d)
                if (level == 0 || CELL_SLOPE * d < MIN_CELL) continue
                var k = 1
                while (true) {
                    val slope = ROAD_SLOPE + k * CELL_SLOPE
                    val from = out(slope, d - 0.5f)
                    // Lines lying nearly flat would only blur into the rows: the grid fades out to the sides.
                    if (from > width || slope > MAX_SLOPE) break
                    val to = max(from, out(slope, d + 0.5f) - 1)
                    for (o in from..to) {
                        out[vanish - o, y] = gridTones[level]
                        out[vanish + o, y] = gridTones[level]
                    }
                    k++
                }
            }
            // The road, its edges glowing as the grid does.
            for (y in horizon + 1 until height) {
                val d = y - horizon
                val half = roadHalf(d)
                val edge = if (y < quiet) edgeTones[level(d.toFloat())] else 0
                for (x in vanish - half..vanish + half) {
                    out[x, y] = if (abs(x - vanish) == half && half > 0 && edge != 0) edge else roadShades[x, y]
                }
            }
        }

    // ---- The palms ----

    /**
     * One frond from [x], [y] out [way] (-1: left), [length] long: it sets off [rise] (radians) up from level and
     * bends down by [bend] along its length, so it arches over and droops at its tip. Its spine tapers from [spine]
     * wide; if [leafy], leaflets hang off its underside, every other one short, so its lower edge is toothed.
     */
    private fun frond(
        canvas: Picture,
        x: Float,
        y: Float,
        way: Int,
        rise: Float,
        bend: Float,
        length: Float,
        spine: Float,
        leafy: Boolean,
        body: Int,
    ) {
        val steps = max(FROND_STEPS, (length * 2).roundToInt())
        var px = x
        var py = y
        for (i in 0..steps) {
            val s = i.toFloat() / steps
            val heading = rise - bend * s
            if (i > 0) {
                px += way * cos(heading) * length / steps
                py -= sin(heading) * length / steps
            }
            val cx = px.roundToInt()
            val cy = py.roundToInt()
            val wide = max(1, (spine * (1 - s)).roundToInt())
            for (j in 0 until wide) canvas[cx, cy + j] = body
            if (!leafy || s < LEAF_FROM) continue
            val leaf = (length * LEAF * sin(PI.toFloat() * min(1f, (s - LEAF_FROM) / (1 - LEAF_FROM)))).roundToInt()
            val hang = if ((s * length).roundToInt() % 2 == 1) min(leaf, 1) else leaf
            for (j in 1..hang) canvas[cx + way * ((j + 1) / 2), cy + wide - 1 + j] = body
        }
    }

    /**
     * A palm [tall] rows high, leaning [lean] of its height away from the road ([side] -1 left of it, 1 right): a slim
     * trunk curving up, tapering, and on it a crown of eight fronds (four on a tiny far one, where more would blur), each a
     * spine thick at the crown and tapering to its tip that arches out and droops, with short leaflets hanging off its
     * underside on a near one, a saw-toothed feather; a small cluster of coconuts under the crown. One dark silhouette in [body].
     * The picture, and where its foot is in it.
     */
    private fun palm(
        tall: Int,
        lean: Float,
        side: Int,
        body: Int,
        seed: Long,
    ): Pair<Picture, Pair<Int, Int>> {
        val canvas = Picture(tall * 2 + PALM_MARGIN * 2, tall + PALM_MARGIN * 2)
        val footX = canvas.width / 2
        val footY = canvas.height - PALM_MARGIN
        val trunk = max(2, (tall * TRUNK_SHARE).roundToInt())
        val leanBy = lean * tall * side
        for (i in 0..trunk) {
            val s = i.toFloat() / trunk
            val x = footX + leanBy * s * s
            val w = max(1, (tall * TRUNK_WIDE * (1 - TRUNK_TAPER * s)).roundToInt())
            val from = x.roundToInt() - (w - 1) / 2
            for (j in 0 until w) canvas[from + j, footY - i] = body
        }
        val crownX = footX + leanBy
        val crownY = (footY - trunk).toFloat()
        val spine = max(1f, tall * SPINE_WIDE)
        // The fronds, out to either side, the longest out where it leans: each rises from the crown, arches over and
        // droops at its tip.
        val fronds = if (tall >= FULL_CROWN) FRONDS else FRONDS.subList(1, FAR_FRONDS + 1)
        var f = 0
        for (way in listOf(side, -side)) {
            val reach = if (way == side) 1f else INNER_FRONDS
            for ((rise, bend, share) in fronds) {
                val jitter = (hash(JITTER * 2 + 1, seed, (f++).toLong()) - JITTER) * PI.toFloat() / HALF_TURN
                val up = rise * PI.toFloat() / HALF_TURN + jitter
                val down = bend * PI.toFloat() / HALF_TURN
                val length = tall * FROND * share * reach
                frond(canvas, crownX, crownY, way, up, down, length, spine, tall >= LEAFY, body)
            }
        }
        // The coconuts, a small dark cluster just under the crown.
        val nuts = max(0, (tall * NUTS).roundToInt())
        val nutX = crownX.roundToInt()
        val nutY = crownY.roundToInt() + nuts
        for (dy in -nuts..nuts) {
            for (dx in -nuts..nuts) if (dx * dx + dy * dy <= nuts * nuts) canvas[nutX + dx, nutY + dy] = body
        }
        // Cut down to what is drawn.
        var left = canvas.width
        var right = -1
        var upper = canvas.height
        var lower = -1
        for (y in 0 until canvas.height) {
            for (x in 0 until canvas.width) {
                if (canvas[x, y] != 0) {
                    left = min(left, x)
                    right = max(right, x)
                    upper = min(upper, y)
                    lower = max(lower, y)
                }
            }
        }
        val out = Picture(right - left + 1, lower - upper + 1)
        for (y in upper..lower) for (x in left..right) out[x - left, y - upper] = canvas[x, y]
        return out to ((footX - left) to (footY - upper))
    }

    /** The palms from the furthest to the nearest, and where each one's foot stands on the ground. */
    val palms: List<Picture>
    val palmFeet: List<Pair<Int, Int>>

    /** Where each palm's picture lies: its left column and top row. */
    val palmsAt: List<Pair<Int, Int>>

    /** The palms, the whole height of the area. */
    val palmLand: Picture

    init {
        val spots =
            if (tiny) {
                emptyList()
            } else {
                PALMS
                    .map { spot ->
                        val d = spot.depth * span
                        Triple(spot, d, (PALM_TALL * d).roundToInt())
                    }.filter { (_, _, tall) -> tall >= MIN_PALM }
                    .sortedBy { (_, d, _) -> d }
            }
        val drawn =
            spots.mapIndexed { i, (spot, d, tall) ->
                val haze = PALM_HAZE * (1 - spot.depth)
                val body = hazed(hour[PALM], haze)
                val (picture, foot) = palm(tall, spot.lean, spot.side, body, PALM_SEED + i)
                // Just off the road's edge, even where it rounds to the road's own column.
                val off = max(out(spot.out, d), roadHalf(d.roundToInt()) + 1)
                val feet = (vanish + spot.side * off) to (horizon + d.roundToInt())
                Triple(picture, feet, (feet.first - foot.first) to (feet.second - foot.second))
            }
        palms = drawn.map { it.first }
        palmFeet = drawn.map { it.second }
        palmsAt = drawn.map { it.third }
        palmLand =
            Picture(width, height).also { out ->
                palms.forEachIndexed { i, p -> out.draw(p, palmsAt[i].first, palmsAt[i].second) }
                for (y in 0 until min(top, height)) for (x in 0 until width) out[x, y] = 0
            }
    }

    override val layers: List<BackdropLayer>

    init {
        val (farTop, far) = farLand.cropped()
        val (nearTop, near) = nearLand.cropped()
        val (palmTop, palm) = palmLand.cropped()
        layers =
            listOf(
                BackdropLayer(farTop, far),
                BackdropLayer(nearTop, near),
                BackdropLayer(palmTop, palm),
            )
    }

    // ---- The sun ----

    private val sunRadius = min(SUN_RADIUS, room * SUN_SHARE)
    private val sunGlow = max(1f, sunRadius * GLOW_SHARE)
    private val sunReach = ceil(sunRadius + sunGlow).toInt()
    private val sunY = horizon - (sunRadius * SUN_LIFT).roundToInt()

    /** The rows of the sun's disc that are gaps, the sky showing through: they widen downwards. */
    val sunGaps: Set<Int> =
        buildSet {
            if (sunRadius < MIN_STRIPED) return@buildSet
            val from = sunY - (sunRadius * STRIPES_FROM).roundToInt()
            val rows = horizon - from
            val unit = sunRadius / SUN_RADIUS
            var y = from
            while (y < horizon) {
                val s = (y - from).toFloat() / rows
                y += max(1, ((BAR_FROM + (BAR_TO - BAR_FROM) * s) * unit).roundToInt())
                val gap = max(1, ((GAP_FROM + (GAP_TO - GAP_FROM) * s) * unit).roundToInt())
                // A gap cut short by the horizon would be thinner than the one before: the disc goes on there.
                if (y + gap <= horizon) for (g in 0 until gap) add(y + g)
                y += gap
            }
        }

    private val sunShows = sunUp && sunRadius >= MIN_SUN && sunY - sunReach > top

    /** The sun's disc, by day and at dusk; none at night or where there is no room for it. */
    val sunLooks: List<Picture> = if (sunShows) listOf(sun(disc = true)) else emptyList()

    /** The sun's glow round its disc over the sky, behind the far ridge; likewise. */
    val sunGlowLooks: List<Picture> = if (sunShows) listOf(sun(disc = false)) else emptyList()

    /** Where the sun's pictures lie: their left column and top row. Their foot is the row over the horizon. */
    val sunAt: Pair<Int, Int> get() = (vanish - sunReach) to (sunY - sunReach)

    /**
     * The sun: a half disc over the horizon, warm yellow at its top through orange to magenta at its foot, in bands
     * dithered into each other where the sky is; its lower half cut by [sunGaps]. Pale by day, the sky's colour mixed
     * in. Or, not the [disc], the faint glow round it over the sky, a step every few rows, dithered away further out.
     */
    private fun sun(disc: Boolean): Picture {
        val size = 2 * sunReach + 1
        val first = sunY - sunReach
        val out = Picture(size, horizon - first)
        val at = sunY.toFloat() / height
        val bands = SUN_BANDS.map { if (dusk) tones.glow(it, at, 1f) else tones.glow(it, at, DAY_SUN_SHARE) }
        val light = if (dusk) SUN_DUSK_GLOW else SUN_DAY_GLOW
        val glows = HashMap<Int, Int>()
        val discTop = sunY - sunRadius
        for (y in 0 until out.height) {
            val row = first + y
            val t = ((row - discTop) / (horizon - 1 - discTop)).coerceIn(0f, 1f) * (bands.size - 1)
            for (x in 0 until size) {
                val dx = x - sunReach.toFloat()
                val dy = row - sunY.toFloat()
                val d = sqrt(dx * dx + dy * dy)
                if (d <= sunRadius) {
                    if (!disc || row in sunGaps) continue
                    val threshold = if (tones.dithering) (BAYER[row and 3][x and 3] + 0.5f) / BAYER_CELLS - 0.5f else 0f
                    out[x, y] = bands[Dither.bandIndex(t, threshold, bands.size)]
                } else if (!disc && d <= sunRadius + sunGlow) {
                    val close = (d - sunRadius) / sunGlow < NEAR_GLOW
                    if (!close && tones.dithering && (x + row) % 2 == 1) continue
                    val level = if (close) 1 else 0
                    out[x, y] =
                        glows.getOrPut(row / GLOW_ROWS * 2 + level) {
                            val at = (row - row % GLOW_ROWS).toFloat() / height
                            tones.glow(light, at, if (close) GLOW_NEAR else GLOW_FAR)
                        }
                }
            }
        }
        return out
    }

    // ---- What moves ----

    /**
     * The ground's looks as the grid runs towards you, one period of it: the grid's rows across the ground, closer and
     * closer towards the horizon and faint there, and the road's dashes, both a little further on each look. The last
     * look leads into the first, so it comes round without a seam. Each covers the ground from the horizon down to the
     * quiet bottom; still, it shows the first.
     */
    val groundLooks: List<Picture> = List(LOOKS) { groundLook(it.toFloat() / LOOKS) }

    /** The ground's look with the grid [phase] (0 to 1) of a row on towards you. */
    private fun groundLook(phase: Float): Picture {
        val out = Picture(width, span)
        // A row u rows of the grid away lies reach / u rows below the horizon.
        val reach = ROWS_FROM * span
        var n = 1
        while (true) {
            val d = reach / (n - phase)
            n++
            if (d >= span) continue
            if (d < MIN_ROW) break
            val level = level(d)
            if (level == 0) continue
            val r = d.roundToInt()
            val half = roadHalf(r)
            for (x in 0 until width) if (abs(x - vanish) > half) out[x, r] = gridTones[level]
        }
        // The dashes, two to a row of the grid, wider near. Not on a ground of one row, as on a small preview: every
        // dash's far end lies on or below it there, so the search for the next never ended (#337).
        if (span < 2) return out
        var m = 1
        while (true) {
            val u = m * DASH_EVERY - phase
            m++
            if (u <= 0f) continue
            val near = reach / u
            val far = reach / (u + DASH_LONG)
            if (far >= span - 1) continue
            if (far - reach / (u + DASH_EVERY) < MIN_DASH_GAP) break
            val level = level((near + far) / 2)
            if (level == 0) continue
            val color = if (level >= DASH_BRIGHT) dash else dashFar
            for (r in far.roundToInt()..min(span - 1, near.roundToInt())) {
                val half = (r * DASH_WIDE).toInt()
                for (x in vanish - half..vanish + half) out[x, r] = color
            }
        }
        return out
    }

    /** A tail light near (two pixels wide), further off, and far off or just come into sight (dim). */
    val lightLooks: List<Picture> =
        listOf(
            Picture(2, 1).also { it.pixels.fill(tailLight) },
            Picture(1, 1).also { it.pixels.fill(tailLight) },
            Picture(1, 1).also { it.pixels.fill(tailDim) },
        )

    /** A headlight near (two pixels wide), further off, and far off or just about gone (dim). */
    val headLooks: List<Picture> =
        listOf(
            Picture(2, 1).also { it.pixels.fill(headLight) },
            Picture(1, 1).also { it.pixels.fill(headLight) },
            Picture(1, 1).also { it.pixels.fill(headDim) },
        )

    /** How far below the horizon a car comes into sight. */
    private val carFrom = span * CAR_FROM

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            // The glow behind the far ridge, the disc over it: the ridge never hides the sun.
            sunGlowLooks.firstOrNull()?.let {
                add(PlacedPicture(it, sunAt.first, sunAt.second, BackdropLayer.BEFORE_ALL))
            }
            sunLooks.firstOrNull()?.let { add(PlacedPicture(it, sunAt.first, sunAt.second, FAR_LAYER)) }
            val look = if (calm) ((step / LOOK_STEPS) % LOOKS).toInt() else 0
            add(PlacedPicture(groundLooks[look], 0, horizon, NEAR_LAYER))
            val lively = motion == BackdropMotion.Lively
            if (lively && !tiny) {
                tailLights(step)
                headlights(step)
            }
            sportsCar(surpriseAt(step, surprise, lively, SURPRISE_PERIOD, SURPRISE_SEED).age(SPORTS_CAR, step))
        }

    // ---- The surprise (#332) ----

    /** Its surprise, not on small screens: the sports car racing off, its light line behind it. */
    override val surprises: Int get() = if (tiny || small) 0 else 1

    override fun surpriseSteps(index: Int): Int = sportsCarSteps

    /** The sports car's silver: in the hour's light by day, with the neon's sheen on it at dusk and at night. */
    private fun silver(argb: Long): Int {
        val plain = hazed(argb, 0f)
        return if (tones.night) lit(plain, neon[RIM], SHEEN) else plain
    }

    private val body = silver(CAR_BODY)
    private val bodyLit = silver(CAR_LIT)
    private val bodyShade = silver(CAR_SHADE)
    private val glass = hazed(CAR_GLASS, 0f)
    private val glassLit = lit(glass, CAR_LIT, GLASS_SHINE)
    private val tyre = hazed(CAR_TYRE, 0f)

    /** The light line's core and its glow over the road. */
    private val lineCore = SkySprites.textSafe(Color(LINE_LIGHT)).toArgb()
    private val lineGlow = lit(road, LINE_LIGHT, LINE_GLOW)

    private fun car(rows: List<String>): Picture =
        picture(
            mapOf(
                'S' to bodyLit,
                's' to body,
                'd' to bodyShade,
                'g' to glass,
                'G' to glassLit,
                'T' to tailLight,
                't' to tailDim,
                'k' to tyre,
            ),
            *rows.toTypedArray(),
        )

    /**
     * A wedge-shaped sports car of the old future, seen from behind, our own and no real one's: low and wide, silver,
     * a dark rear window, a band of red tail light across its back. Near with its doors swung up like wings, halfway
     * down and shut, then smaller and smaller as it races off: no bigger than the right lane at any distance.
     */
    val sportsCarLooks: List<Picture> = SPORTS_CAR_ROWS.map { car(it) }

    /** How many rows the light line runs down one column at most: its looks are each a run of rows. */
    private val lineRun = ceil(1 / (ROAD_SLOPE * LANE)).toInt() + 1

    /**
     * The light line it leaves, one look for each run of rows it covers: near, a glowing core with its glow either
     * side; far off, where the road narrows, its core alone.
     */
    val lineLooks: List<Picture> =
        List(lineRun) { n ->
            Picture(3, n + 1).also {
                for (y in 0..n) {
                    it[0, y] = lineGlow
                    it[1, y] = lineCore
                    it[2, y] = lineGlow
                }
            }
        } + List(lineRun) { n -> Picture(1, n + 1).also { it.pixels.fill(lineCore) } }

    /** How far below the horizon the car stands at first: as near as the quiet bottom lets it. */
    private val carStart = span - 1

    /** The car's looks by how far they are: the near one shut (its doors swung up and halfway first), then smaller. */
    private val doorsUp = 0
    private val nearLook = 2

    /** How far below the horizon the car is [t] steps after it set off: speeding away, smaller and slower to the eye. */
    private fun raceRows(t: Long): Float = carStart / (1 + RACE_PULL * t * t)

    /** How long its race takes until it is out of sight, and the surprise's whole length. */
    private val raceSteps = ceil(sqrt((carStart / CAR_GONE - 1) / RACE_PULL)).toLong()
    private val raceFrom = DOORS_STEPS
    private val lineHangs = raceFrom + raceSteps + LINE_HANGS
    private val lineFades = ceil(sqrt((carStart / CAR_GONE - 1) / LINE_PULL)).toLong() + 1
    private val sportsCarSteps = (lineHangs + lineFades).toInt()

    /** The middle of the right lane [d] rows below the horizon. */
    private fun laneMiddle(d: Float): Int = vanish + out(ROAD_SLOPE * LANE, d)

    /**
     * The sports car [t] steps after its surprise began, if it did: it stands in the right lane near us with its doors
     * swung up, swings them down and races off up the right lane, ever smaller, leaving a straight glowing light line
     * behind it on the road. Once it is out of sight the line hangs a moment, then fades from its tail, the near end
     * first. The road's right lane lies right of its middle, away from home's app names on the left.
     */
    private fun MutableList<PlacedPicture>.sportsCar(t: Long) {
        if (t !in 0 until sportsCarSteps) return
        val race = t - raceFrom
        val head = if (race < 0) carStart.toFloat() else max(CAR_GONE, raceRows(min(race, raceSteps)))
        val tail =
            if (t < lineHangs) carStart.toFloat() else carStart / (1 + LINE_PULL * (t - lineHangs) * (t - lineHangs))
        if (race > 0 && tail > head) line(head.roundToInt(), tail.roundToInt())
        if (race > raceSteps) return
        val near = carLook(head) === sportsCarLooks[nearLook]
        val look =
            when {
                near && race < -DOORS_STEPS / 2 -> sportsCarLooks[doorsUp]
                near && race < -DOORS_STEPS / 4 -> sportsCarLooks[doorsUp + 1]
                else -> carLook(head)
            }
        val y = horizon + head.roundToInt()
        add(PlacedPicture(look, laneMiddle(head) - look.width / 2, y - look.height + 1, NEAR_LAYER))
    }

    /** The car's look [d] rows below the horizon: the biggest that fits there, so it is no wider than its lane. */
    private fun carLook(d: Float): Picture {
        val fits = d * CAR_SIZE
        return sportsCarLooks.drop(nearLook).firstOrNull { it.width <= fits } ?: sportsCarLooks.last()
    }

    /** The light line from [head] to [tail] rows below the horizon, down the right lane's middle, run by run. */
    private fun MutableList<PlacedPicture>.line(
        head: Int,
        tail: Int,
    ) {
        var from = head
        while (from <= tail) {
            val x = laneMiddle(from.toFloat())
            var to = from
            while (to < tail && laneMiddle(to + 1f) == x && to - from + 1 < lineRun) to++
            if (from >= LINE_GLOWS_FROM) {
                add(PlacedPicture(lineLooks[to - from], x - 1, horizon + from, NEAR_LAYER))
            } else {
                add(PlacedPicture(lineLooks[lineRun + to - from], x, horizon + from, NEAR_LAYER))
            }
            from = to + 1
        }
    }

    /**
     * Now and then a car overtakes and drives on ahead in the right lane: its pair of tail lights, drawing together
     * and slowing as they recede, a single dim light at last, then gone.
     */
    private fun MutableList<PlacedPicture>.tailLights(step: Long) {
        val cycle = step / CAR_PERIOD
        val t = step % CAR_PERIOD - hash(CAR_DELAY, cycle, CAR_SEED)
        if (t < 0) return
        val d = carFrom / (1 + t * CAR_SPEED)
        if (d < CAR_GONE) return
        lights(d, t < CAR_FADE || d < CAR_DIM, 1, lightLooks)
    }

    /** How many steps an oncoming car is in sight: as long as one going away. */
    private val oncomingSteps = ((carFrom / CAR_GONE - 1) / CAR_SPEED).toLong()

    /**
     * Now and then a car comes the other way in the left lane: its headlights come into sight far off as one dim
     * light, part and speed up as it nears, and are gone about where a car going away comes into sight.
     */
    private fun MutableList<PlacedPicture>.headlights(step: Long) {
        val cycle = step / ONCOMING_PERIOD
        val t = step % ONCOMING_PERIOD - hash(ONCOMING_DELAY, cycle, ONCOMING_SEED)
        if (t !in 0..oncomingSteps) return
        val left = oncomingSteps - t
        val d = carFrom / (1 + left * CAR_SPEED)
        lights(d, left < CAR_FADE || d < CAR_DIM, -1, headLooks)
    }

    /** A car's pair of lights [d] rows below the horizon in the lane on [side] (1 right, -1 left), as [looks]. */
    private fun MutableList<PlacedPicture>.lights(
        d: Float,
        dim: Boolean,
        side: Int,
        looks: List<Picture>,
    ) {
        val y = horizon + d.roundToInt()
        val middle = vanish + side * out(ROAD_SLOPE * LANE, d)
        val half = out(ROAD_SLOPE * CAR_WIDE / 2, d)
        if (half < 1) {
            add(PlacedPicture(looks[if (dim) DIM else SMALL], middle, y, NEAR_LAYER))
            return
        }
        val big = !dim && d >= CAR_BIG
        val look =
            looks[
                if (dim) {
                    DIM
                } else if (big) {
                    BIG
                } else {
                    SMALL
                },
            ]
        add(PlacedPicture(look, middle - half - look.width + 1, y, NEAR_LAYER))
        add(PlacedPicture(look, middle + half, y, NEAR_LAYER))
    }

    /** Where a palm stands: on which side of the road, how far off, how far out, how much it leans. */
    private class PalmSpot(
        val side: Int,
        val depth: Float,
        val out: Float,
        val lean: Float,
    )

    private companion object {
        const val QUIET_SHARE = 0.08f
        const val MIN_QUIET = 3
        const val NOISE = 1000
        const val BAYER_CELLS = 16f
        val BAYER = Dither.bayerMatrix(4)

        const val MAX_SCENE = 170
        const val TINY_WIDTH = 30
        const val TINY_ROOM = 20

        /** The horizon's row, as a share of the room under the sky. */
        const val HORIZON_SHARE = 0.38f

        /** The hour's tones: the ground and deep in the quiet bottom, the road likewise, the ridges, the palms. */
        const val GROUND = 0
        const val GROUND_DEEP = 1
        const val ROAD = 2
        const val ROAD_DEEP = 3
        const val FAR = 4
        const val NEAR = 5
        const val PALM = 6
        val DUSK_TONES = longArrayOf(0xFF40364F, 0xFF2A2436, 0xFF2C2636, 0xFF1E1A26, 0xFF8A7A9C, 0xFF3E3450, 0xFF201A2A)
        val DAY_TONES = longArrayOf(0xFF5E5A84, 0xFF3E3A5A, 0xFF46425E, 0xFF302C44, 0xFF9AA0C0, 0xFF545478, 0xFF2C2A40)
        val NIGHT_TONES =
            longArrayOf(0xFF6C6C90, 0xFF44445E, 0xFF505068, 0xFF34344A, 0xFF9096B8, 0xFF5A5A80, 0xFF30304A)

        /** The hour's neon: the grid's lines, the road's edges, the rims of the ridge and the palms. */
        const val GRID = 0
        const val EDGE = 1
        const val RIM = 2
        val DUSK_NEON = longArrayOf(0xFFE858B8, 0xFF4CD0F0, 0xFFFF8CA0)
        val DAY_NEON = longArrayOf(0xFFF0A0D8, 0xFFA0E0F8, 0xFFF8D0D8)
        val NIGHT_NEON = longArrayOf(0xFFB060FF, 0xFF40C8F0, 0xFF8C70FF)
        const val DUSK_GLOW = 0.4f
        const val DAY_GLOW = 0.3f
        const val NIGHT_GLOW = 0.36f

        /** How far the ground, the ridges and the palms are lost in the haze; the ground right at the horizon. */
        const val GROUND_HAZE = 0.05f
        const val FAR_HAZE = 0.5f
        const val NEAR_HAZE = 0.18f
        const val HORIZON_HAZE = 0.45f
        const val HAZE_SHARE = 0.06f
        const val PALM_HAZE = 0.5f

        /** How much of the neon is on the far ridge's crest and the near one's rim. */
        const val FAR_RIM = 0.4f
        const val NEAR_RIM = 1.2f

        /** The grid: the road's and a cell's slope out from the vanishing column, its rows, how it fades. */
        const val ROAD_SLOPE = 0.22f
        const val CELL_SLOPE = 0.34f
        const val MIN_CELL = 3.5f
        const val MAX_SLOPE = 2.2f
        const val ROWS_FROM = 2.5f
        const val MIN_ROW = 2f
        const val LEVELS = 4
        const val FADE_FROM = 1.5f
        const val FADE_IN = 0.32f
        const val FADE_OUT = 0.22f

        /** The ground's looks for one row of the grid, and how many steps each shows: a row every few seconds. */
        const val LOOKS = 16
        const val LOOK_STEPS = 2L

        /** The dashes: their light at night and paint by day, how many to a row of the grid, how long, how wide. */
        const val DASH_LIGHT = 0xFFFFE27AL
        const val DASH_PAINT = 0xFFD8D4E0L
        const val DASH_FAR = 0.55f
        const val DASH_BRIGHT = 2
        const val DASH_EVERY = 0.5f
        const val DASH_LONG = 0.22f
        const val DASH_WIDE = 0.018f
        const val MIN_DASH_GAP = 1.2f

        /** The ridges: how tall, how low in the middle, their valleys' floor, their cells and seeds. */
        const val FAR_TALL = 0.24f
        const val FAR_LOW = 0.18f
        const val FAR_FLOOR = 0.25f
        const val FAR_CELL = 34
        const val FAR_SEED = 131L
        const val NEAR_TALL = 0.14f
        const val NEAR_LOW = 0.12f
        const val NEAR_FLOOR = 0.2f
        const val NEAR_CELL = 26
        const val NEAR_SEED = 151L
        const val VALLEY = 0.32f
        const val RIDGE_BIG = 0.55f
        const val RIDGE_MID = 0.25f
        const val RIDGE_SMALL = 0.14f
        const val RIDGE_FINE = 0.08f
        const val JAGS = 13
        const val SHOULDERS = 2
        const val SPURS = 5

        /** The sun: its size, how far over the horizon its middle, its bands, its glow. */
        const val SUN_RADIUS = 22f
        const val SUN_SHARE = 0.2f
        const val MIN_SUN = 3f
        const val SUN_LIFT = 0.5f
        val SUN_BANDS = listOf(0xFFFFB86AL, 0xFFFF9A5AL, 0xFFFF7658L, 0xFFF0566EL, 0xFFD8468EL)
        const val DAY_SUN_SHARE = 0.55f
        const val SUN_DUSK_GLOW = 0xFFFF9C6CL
        const val SUN_DAY_GLOW = 0xFFFFF0D0L
        const val GLOW_SHARE = 0.16f
        const val NEAR_GLOW = 0.5f
        const val GLOW_NEAR = 0.3f
        const val GLOW_FAR = 0.15f
        const val GLOW_ROWS = 4

        /** The sun's gaps: from how far over its middle, its bars and gaps from first to last, for a full size sun. */
        const val MIN_STRIPED = 6f
        const val STRIPES_FROM = 0.45f
        const val BAR_FROM = 3.5f
        const val BAR_TO = 1.5f
        const val GAP_FROM = 1f
        const val GAP_TO = 2.6f

        /** The palms: how tall for how far off, how far out, the smallest drawn, their trunks, fronds and leaflets. */
        const val PALM_TALL = 0.9f
        const val PALM_OUT = 0.34f
        const val MIN_PALM = 5
        const val PALM_MARGIN = 4
        const val PALM_SEED = 211L
        const val TRUNK_SHARE = 0.72f
        const val TRUNK_WIDE = 0.04f
        const val TRUNK_TAPER = 0.5f
        const val SPINE_WIDE = 0.05f
        const val LEAF = 0.14f
        const val LEAF_FROM = 0.15f
        const val INNER_FRONDS = 0.88f
        const val FULL_CROWN = 12
        const val FAR_FRONDS = 2
        const val LEAFY = 22
        const val NUTS = 0.04f
        const val FROND = 0.55f
        const val FROND_STEPS = 4
        const val JITTER = 5
        const val HALF_TURN = 180f

        /** A palm's fronds to each side: how steeply they set off and how far they bend down (degrees), how long. */
        val FRONDS =
            listOf(
                Triple(85f, 70f, 0.55f),
                Triple(55f, 110f, 1f),
                Triple(20f, 90f, 0.9f),
                Triple(-10f, 60f, 0.7f),
            )

        /** The palms along the road, three a side, just off its edge, at uneven spacings. */
        val PALMS =
            listOf(
                PalmSpot(-1, 0.92f, PALM_OUT, 0.17f),
                PalmSpot(-1, 0.42f, PALM_OUT, 0.2f),
                PalmSpot(-1, 0.2f, PALM_OUT, 0.15f),
                PalmSpot(1, 0.62f, PALM_OUT, 0.19f),
                PalmSpot(1, 0.28f, PALM_OUT, 0.16f),
                PalmSpot(1, 0.14f, PALM_OUT, 0.2f),
            )

        /** The car: how often, how far it comes into sight and how fast it recedes, its lane and width, its looks. */
        const val CAR_PERIOD = 560L
        const val CAR_DELAY = 200
        const val CAR_SEED = 37L
        const val CAR_FROM = 0.86f
        const val CAR_SPEED = 0.1f
        const val CAR_GONE = 2f
        const val CAR_FADE = 3
        const val CAR_DIM = 6f
        const val CAR_BIG = 40f
        const val LANE = 0.5f
        const val CAR_WIDE = 0.55f
        const val TAIL_LIGHT = 0xFFFF2E44L
        const val TAIL_DIM = 0xFFA02838L

        /** The oncoming car: how often, its own seed, its headlights' looks. */
        const val ONCOMING_PERIOD = 760L
        const val ONCOMING_DELAY = 300
        const val ONCOMING_SEED = 53L
        const val HEAD_LIGHT = 0xFFFFF0C8L
        const val HEAD_DIM = 0xFFA89C7CL
        const val BIG = 0
        const val SMALL = 1
        const val DIM = 2

        /** Screens this narrow or this low get no surprise (#332). */
        const val SMALL_WIDTH = 100
        const val SMALL_ROOM = 45

        /**
         * The sports car's surprise (#332): its index, how often it comes while lively (a few times an hour) and when
         * in that time.
         */
        const val SPORTS_CAR = 0
        const val SURPRISE_PERIOD = 6_000L
        const val SURPRISE_SEED = 48L

        /** The sports car's colours: its silver lit, plain and shaded, the neon's sheen on it, its glass and tyres. */
        const val CAR_LIT = 0xFFE4E8F0L
        const val CAR_BODY = 0xFFB8BECCL
        const val CAR_SHADE = 0xFF7C8294L
        const val SHEEN = 0.25f
        const val CAR_GLASS = 0xFF262838L
        const val GLASS_SHINE = 0.3f
        const val CAR_TYRE = 0xFF141420L

        /** Its light line: the core's light and how much of it glows on the road either side. */
        const val LINE_LIGHT = 0xFF7AF4FFL
        const val LINE_GLOW = 0.45f
        const val LINE_GLOWS_FROM = 16

        /**
         * The race: how long it stands with its doors swinging down; how fast it pulls away; how big a look it takes
         * for how far off; how long the line hangs once the car is gone, and how fast it fades from its tail.
         */
        const val DOORS_STEPS = 24L
        const val RACE_PULL = 0.009f
        const val CAR_SIZE = 0.2f
        const val LINE_HANGS = 16L
        const val LINE_PULL = 0.08f

        /**
         * The sports car seen from behind: near with its doors swung up, halfway down and shut; then smaller and
         * smaller as it races off.
         */
        val SPORTS_CAR_ROWS =
            listOf(
                listOf(
                    "SS.........SS",
                    ".Ss.......sS.",
                    "..Ss.ddd.sS..",
                    "....dgggd....",
                    "..sSSSSSSSs..",
                    "SSSSSSSSSSSSS",
                    "TTTTsdddsTTTT",
                    "ddddddddddddd",
                    ".kk.......kk.",
                ),
                listOf(
                    ".............",
                    "..SSs...sSS..",
                    "...ssdddss...",
                    "....dgggd....",
                    "..sSSSSSSSs..",
                    "SSSSSSSSSSSSS",
                    "TTTTsdddsTTTT",
                    "ddddddddddddd",
                    ".kk.......kk.",
                ),
                listOf(
                    ".....ddd.....",
                    "....dgggd....",
                    "..sSSSSSSSs..",
                    "SSSSSSSSSSSSS",
                    "TTTTsdddsTTTT",
                    "ddddddddddddd",
                    ".kk.......kk.",
                ),
                listOf(
                    "....dd....",
                    "...dggd...",
                    ".sSSSSSSs.",
                    "SSSSSSSSSS",
                    "TTTsddsTTT",
                    "dddddddddd",
                    ".k......k.",
                ),
                listOf(
                    "...dd...",
                    "..dggd..",
                    "SSSSSSSS",
                    "TTTddTTT",
                    "dddddddd",
                    ".k....k.",
                ),
                listOf(
                    "..dd..",
                    ".sggs.",
                    "SSSSSS",
                    "TTddTT",
                    ".k..k.",
                ),
                listOf(
                    ".dd.",
                    "SSSS",
                    "TddT",
                ),
                listOf(
                    "sds",
                    "TdT",
                ),
                listOf(
                    "ss",
                    "TT",
                ),
            )

        /** The layers: the far ridge, the near land with the road, the palms. */
        const val FAR_LAYER = 0
        const val NEAR_LAYER = 1
    }
}

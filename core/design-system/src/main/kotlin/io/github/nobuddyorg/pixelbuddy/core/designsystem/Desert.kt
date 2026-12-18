package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The desert (#312): a sea of dunes under a wide sky. Far off on the horizon a group of three pyramids of different
 * sizes, each with a lit face and a face in shadow, hazed and muted, standing on the far plain behind a low ridge of
 * sand that hides their feet, a small camp with a fire at the foot of the one furthest right, clear of the sun. In
 * front of them the dunes recede in rows, each dune a sweeping crest with a sharp ridge line: its windward slope lit by
 * the low sun on the left, its slip face in shadow, the edge between them curving down from the crest; the nearest
 * dunes are big and rippled, the further rows lower and lost in the haze. The sand takes the hour's light: warm by
 * day, orange and rose at dusk, cool silver-blue at night. Low over the horizon a big sun, half behind the far land:
 * orange at dusk, pale by day, gone at night (the sky has its own moon). Our own drawing: no game's desert, no real
 * monument.
 *
 * - Still: one picture.
 * - Calm: the sun's glare breathes slowly; by day and at dusk the air over the horizon wavers with heat; the camp's
 *   fire flickers at dusk and at night.
 * - Lively: sand blows off the near dunes' crests in thin wisps, downwind to the right. The dunes, the pyramids and
 *   their ridge stay put. Now and then, far off behind the middle dunes, a bulge runs through the sand, a giant
 *   worm's dark, ridged back arcs out of it in a few humps, spraying sand, and sinks again, its wake settling after
 *   it.
 *
 * Rarely, not on small screens, a surprise (#332): a doorway shows in the big pyramid's face and a mummy peeks out of
 * it and waves; or a caravan of camels comes in at the right edge far off and walks slowly behind the ridge until it is
 * gone behind the big pyramid. Both keep to the right, away from home's app names.
 *
 * Every picture is drawn once at construction; a frame only places them.
 */
internal class Desert(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    private val width = area.width
    private val height = area.height

    // ---- Rows and sizes ----

    /** The first row of the quiet bottom, plain sand for the app list. */
    val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The first row the world may use: just below the middle of the screen. */
    private val top: Int = height / 2 + 1

    /** The rows from [top] down to the quiet bottom. */
    private val room: Int = max(1, quiet - top)

    /** The scene keeps to [MAX_SCENE] columns in the middle of a wide screen; the dunes go on. */
    private val sceneWide = min(width, MAX_SCENE)
    private val sceneLeft = (width - sceneWide) / 2

    /** The column [at] (0 to 1) across the scene. */
    private fun across(at: Float): Int = sceneLeft + (at * sceneWide).roundToInt()

    /** How big the sprites are drawn: 1 on a phone, smaller on a small screen. */
    private val scale: Float = min(room / FULL_ROOM, sceneWide / FULL_WIDTH).coerceIn(MIN_SCALE, MAX_SCALE)

    private fun sized(
        value: Int,
        least: Int = 1,
    ): Int = max(least, (value * scale).roundToInt())

    /** The smallest previews get two pyramids, the dunes and the fire only; small ones no surprise (#332). */
    private val tiny = sceneWide < TINY_WIDTH || room < TINY_ROOM
    private val small = !tiny && (sceneWide < SMALL_WIDTH || room < SMALL_ROOM)

    /** The far horizon: the far plain starts on it, the pyramids stand just behind it. */
    val horizon: Int = top + max(2, (room * HORIZON_SHARE).roundToInt())

    /** The row the caravan's feet walk on (#332): the far plain just behind the ridge, which hides their legs. */
    private val camelFeet: Int get() = horizon + CAMEL_SINK

    /** The foot of the low ridge of sand in front of the pyramids. */
    private val ridgeBase = horizon + max(1, (room * RIDGE_SHARE).roundToInt())

    /** The feet of the far row of dunes and of the middle row. */
    private val backBase = max(ridgeBase + 2, horizon + (room * BACK_SHARE).roundToInt())
    private val midBase = max(backBase + 2, horizon + (room * MID_SHARE).roundToInt())

    /** The feet of the near dunes, the flat sand in front of them. */
    val ground: Int = max(midBase + 1, quiet - max(1, (room * GROUND_SHARE).roundToInt()))

    // ---- Colours ----

    /** The light of the hour: the warm light of dusk or dawn; and the dark of night, with no sun. */
    private val dusk = tones.warm && !tones.dark
    private val sunUp = !tones.dark

    /** Where the far scenery meets the sky, 0 to 1 down the screen. */
    private val hazeAt = horizon.toFloat() / height

    /** The hour's own tones of sand and stone: warm sand by day, orange and rose at dusk, silver-blue at night. */
    private val hour: LongArray =
        when {
            tones.dark -> NIGHT_TONES
            dusk -> DUSK_TONES
            else -> DAY_TONES
        }

    /**
     * What the distance hazes into: by day and at dusk the pale, sun-bleached sand of the far desert with only a little
     * of the sky's colour at the horizon in it, so the distance grows paler and flatter, not blue; at night the sky's.
     */
    private val hazeColor: Color? =
        if (!sunUp) {
            null
        } else {
            val sky = Color(tones.glow(0xFF000000, hazeAt, 0f))
            SkySprites.mix(Color(tones.scenery(BLEACHED)), sky, if (dusk) DUSK_HAZE_SKY else DAY_HAZE_SKY)
        }

    /**
     * [argb] as the light makes it, darkened to [value] of that, hazed [haze] (0 near, 1 lost in it) into [hazeColor],
     * its colour damped: what it has past [MUTE_FROM] saturation is mostly taken back towards grey, [keepShare] of it
     * kept. The light is as bright as text allows, so the tones of one hue are told apart by [value].
     */
    private fun toned(
        argb: Long,
        haze: Float,
        keepShare: Float,
        value: Float = 1f,
    ): Int {
        val base = Color(tones.scenery(argb))
        val lit = Color(base.red * value, base.green * value, base.blue * value)
        val c =
            when {
                haze <= 0f -> lit.toArgb()
                hazeColor == null -> tones.glow(lit.toArgb().toLong() and 0xFFFFFFFFL, hazeAt, 1 - haze)
                else -> SkySprites.textSafe(SkySprites.mix(lit, hazeColor, haze)).toArgb()
            }
        val r = c shr 16 and 0xFF
        val g = c shr 8 and 0xFF
        val b = c and 0xFF
        val high = maxOf(r, g, b)
        val low = minOf(r, g, b)
        val saturation = if (high == 0) 0f else (high - low).toFloat() / high
        if (saturation <= MUTE_FROM) return c
        val keep = (MUTE_FROM + (saturation - MUTE_FROM) * keepShare) / saturation
        val grey = (r + g + b) / 3f
        val damp = { v: Int -> (grey + (v - grey) * keep).roundToInt().coerceIn(0, 0xFF) }
        return SkySprites.textSafe(Color(damp(r), damp(g), damp(b))).toArgb()
    }

    /**
     * A row of dunes' tones: the bright rim of its crests and ridge lines, its windward slope in the low sun, its
     * ripples, the darker sand of the troughs at its feet, its slip face in shadow, and the lighter shadow low on it.
     */
    private class Sand(
        val rim: Int,
        val lit: Int,
        val ripple: Int,
        val flat: Int,
        val shade: Int,
        val shadeLow: Int,
    )

    private fun sand(
        haze: Float,
        keepShare: Float,
    ) = Sand(
        toned(hour[LIGHT], haze, keepShare, RIM_VALUE),
        toned(hour[LIGHT], haze, keepShare, LIT_VALUE),
        toned(hour[LIGHT], haze, keepShare, RIPPLE_VALUE),
        toned(hour[LIGHT], haze, keepShare, TROUGH_VALUE),
        toned(hour[SHADOW], haze, keepShare, SHADE_VALUE),
        toned(hour[SHADOW], haze, keepShare, SHADE_LOW_VALUE),
    )

    private val ridgeSand = sand(RIDGE_HAZE, FAR_KEEP)
    private val backSand = sand(BACK_HAZE, FAR_KEEP)
    private val midSand = sand(MID_HAZE, MID_KEEP)
    private val nearSand = sand(0f, NEAR_KEEP)

    /** The sand deep in the quiet bottom. */
    private val sandDeep = toned(hour[DEEP], 0f, NEAR_KEEP)

    /** The pyramids' stone, far off: the lit face, a course on it, the face in shadow. */
    private val stoneLit = toned(hour[STONE_LIT], PYRAMID_HAZE, FAR_KEEP)
    private val stoneCourse = toned(hour[STONE_COURSE], PYRAMID_HAZE, FAR_KEEP)
    private val stoneShade = toned(hour[STONE_SHADE], PYRAMID_HAZE, FAR_KEEP)

    /** The camp's tent, far off. */
    private val tent = toned(TENT, RIDGE_HAZE, FAR_KEEP)

    /** The camp's fire and its flame's tip; lit at dusk and at night. */
    private val lamp = tones.lamp(LAMP, LAMP)
    private val flame = tones.lamp(FLAME, FLAME)

    /** The fire as it flickers, from dim to bright: the still one is the brightest. */
    private val flickers = listOf(tones.lamp(LAMP_LOW, LAMP), tones.lamp(LAMP_MID, LAMP), lamp)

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

    /** A number from 0 to 1 for [values]. */
    private fun unit(vararg values: Long): Float = hash(NOISE, *values) / NOISE.toFloat()

    // ---- The dunes ----

    /**
     * A dune: its crest at column [crest], [tall] rows over its foot on row [base]; its windward slope runs [wind]
     * columns to the left, gentle and swelling, its slip face [lee] columns to the right, steep.
     */
    private class Dune(
        val crest: Float,
        val tall: Float,
        val wind: Float,
        val lee: Float,
        val base: Int,
    )

    /** How high [dune] stands [dx] columns right of its crest, 0 to 1. */
    private fun rise(
        dune: Dune,
        dx: Float,
    ): Float =
        when {
            dx <= -dune.wind || dx >= dune.lee -> {
                0f
            }

            dx <= 0f -> {
                // Hollow at its foot, swelling up to the brink, and still rising there: the crest stays sharp.
                val t = 1 + dx / dune.wind
                val toe = t * t * (3 - 2 * t)
                val swell = 1 - (1 - t) * (1 - t)
                WIND_STRAIGHT * t + WIND_TOE * toe + (1 - WIND_STRAIGHT - WIND_TOE) * swell
            }

            else -> {
                (1 - dx / dune.lee).pow(LEE_CURVE)
            }
        }

    /**
     * Where [dune]'s ridge line runs [f] of the way down it (0 at its crest's height, 1 at its foot), in columns right
     * of its crest: from the crest it bows out a little over the windward slope, then sweeps down and away to the
     * right, an S. Right of it the slip face lies in shadow.
     */
    private fun ridgeLine(
        dune: Dune,
        f: Float,
    ): Float = dune.lee * SWEEP_LEE * f * f - dune.wind * SWEEP_WIND * sin(PI * f).toFloat() * (1 - f)

    /**
     * Draws [dune] into [out] over what is there, from its crest's line down to its foot: its windward slope lit with a
     * bright rim along the crest and the ridge line, ripples on it where [rippled], its slip face in shadow, lighter
     * low down, the two shadows blended by a dither where [blend]. Where [round], it comes round the width.
     */
    private fun drawDune(
        out: Picture,
        dune: Dune,
        colors: Sand,
        rippled: Boolean,
        round: Boolean,
        blend: Boolean,
        seed: Long,
    ) {
        val from = floor(dune.crest - dune.wind).toInt()
        val to = ceil(dune.crest + dune.lee).toInt()
        for (column in from..to) {
            val x = if (round) column.mod(width) else column
            if (x !in 0 until width) continue
            val dx = column + 0.5f - dune.crest
            val rows = (dune.tall * rise(dune, dx)).roundToInt()
            if (rows <= 0) continue
            val crestTop = dune.base - rows
            for (y in max(0, crestTop) until min(height, dune.base)) {
                val d = y - crestTop
                val f = ((y - dune.base + dune.tall) / dune.tall).coerceIn(0f, 1f)
                val edge = ridgeLine(dune, f)
                out[x, y] =
                    when {
                        dx > edge -> slipFace(colors, x, y, f, max(0f, dx) / dune.lee, blend)
                        dx > edge - RIDGE_LIGHT -> colors.rim
                        d == 0 -> colors.rim
                        trough(f, x, y, blend) -> colors.flat
                        rippled && ripple(x, d, seed) -> colors.ripple
                        else -> colors.lit
                    }
            }
        }
    }

    /**
     * Whether a windward slope [f] (0 at the crest's height, 1 at the foot) down lies in the trough at its foot, out of
     * the low sun: the lower part, blended into the lit slope by a dither where [blend] and the picture may be.
     */
    private fun trough(
        f: Float,
        x: Int,
        y: Int,
        blend: Boolean,
    ): Boolean =
        when {
            f >= TROUGH_FROM + TROUGH_BLEND / 2 -> true
            f < TROUGH_FROM - TROUGH_BLEND / 2 -> false
            blend && tones.dithering -> (x + y) % 2 == 0
            else -> f >= TROUGH_FROM
        }

    /**
     * A slip face's shadow [f] (0 at the crest's height, 1 at the foot) down it, [out] (0 to 1) of the way from the
     * crest to its end: darkest under the brink, lighter low down, where the sand round it lights it; the edge between
     * curving up away from the crest, dithered where [blend] and the picture may be.
     */
    private fun slipFace(
        colors: Sand,
        x: Int,
        y: Int,
        f: Float,
        out: Float,
        blend: Boolean,
    ): Int {
        val edge = SHADE_LOW_FROM - SHADE_LOW_CURVE * out * out
        return when {
            f >= edge + SHADE_BLEND -> colors.shadeLow
            f < edge -> colors.shade
            blend && tones.dithering -> if ((x + y) % 2 == 0) colors.shadeLow else colors.shade
            f >= edge + SHADE_BLEND / 2 -> colors.shadeLow
            else -> colors.shade
        }
    }

    /**
     * A row of [count] dunes round the width, their feet on [base] or, every other one, a little further back: crests
     * spread with a little jitter, heights between [least] and 1 of [tallest] but never over [ceiling], windward slopes
     * as long as the room each has, slip faces short. The further back first, so the nearer ones overlap them.
     */
    private fun duneRow(
        count: Int,
        base: Int,
        tallest: Float,
        least: Float,
        stagger: Float,
        ceiling: Int,
        seed: Long,
    ): List<Dune> {
        val n = max(1, count)
        val gap = width.toFloat() / n
        return List(n) { i ->
            val k = i.toLong()
            val crest = (i + CREST_FROM + unit(seed, k, 1) * CREST_JITTER) * gap
            val back = if (i % 2 == 1) (stagger * (1 + unit(seed, k, 5)) / 2).roundToInt() else 0
            val foot = max(ceiling + 1, base - back)
            val tall = min(foot - ceiling.toFloat(), max(1f, tallest * (least + (1 - least) * unit(seed, k, 2))))
            val wind = min(width * MAX_WIND_SHARE, gap * (WIND_FROM + WIND_SPREAD * unit(seed, k, 3)))
            val lee = max(2f, min(wind * LEE_SHARE, tall * (LEE_TALL + LEE_TALL_SPREAD * unit(seed, k, 4))))
            Dune(crest, tall, wind, lee, foot)
        }.sortedBy { it.base }
    }

    /** Ripples on a slope: short wavy dashes that follow its line, [d] rows down from its top. */
    private fun ripple(
        x: Int,
        d: Int,
        seed: Long,
    ): Boolean {
        if (d < 2) return false
        val wave = if (loop(x.toFloat(), max(1, width / RIPPLE_WAVE), seed) > 0.5f) 1 else 0
        if ((d + wave) % RIPPLE_GAP != 0) return false
        return hash(RIPPLE_DASH, x.toLong() / RIPPLE_RUN, d.toLong(), seed) != 0
    }

    /** Fills [out] with [color] from row [from] down. */
    private fun plain(
        out: Picture,
        from: Int,
        color: Int,
    ) {
        for (y in max(0, from) until height) for (x in 0 until width) out[x, y] = color
    }

    /** The first row of [out] in column [x] with anything in it. */
    private fun topOf(
        out: Picture,
        x: Int,
    ): Int = (0 until height).firstOrNull { out[x, it] != 0 } ?: height

    /** [out] with nothing over [top]. */
    private fun keepLow(out: Picture) {
        for (y in 0 until min(top, height)) for (x in 0 until width) out[x, y] = 0
    }

    // ---- Where the sun stands: the camp keeps clear of it ----

    private val sunRadius = min(SUN_RADIUS, room * SUN_SHARE)
    private val sunGlow = max(1f, sunRadius * GLOW_SHARE)
    private val sunReach = ceil(sunRadius + sunGlow * (1 + GLARE_SWING)).toInt()
    private val sunX = across(SUN_AT)

    /** The columns the sun's disc and glow may cover. */
    val sunColumns: IntRange = sunX - sunReach..sunX + sunReach

    // ---- The pyramids, their ridge and the camp ----

    /**
     * A pyramid [tall] rows high: straight, even flanks a little steeper than a right angle, seen a little from the
     * left, so its lit face on the left is the wider and the edge between its faces runs down right of its middle;
     * faint courses on the lit face of a big one.
     */
    private fun pyramid(tall: Int): Picture {
        val half = { r: Int -> floor((r + PYRAMID_APEX) * PYRAMID_SLOPE).toInt() }
        val middle = half(tall - 1)
        val out = Picture(middle * 2 + 1, tall)
        for (r in 0 until tall) {
            val edge = middle + floor(r * PYRAMID_LEAN).toInt()
            for (x in middle - half(r)..middle + half(r)) {
                val course =
                    tall >= COURSED && r >= 2 && r % COURSE_EVERY == 0 &&
                        hash(COURSE_GAPS, r.toLong(), x.toLong() / 2, 8) != 0
                out[x, r] =
                    when {
                        x > edge -> stoneShade
                        course -> stoneCourse
                        else -> stoneLit
                    }
            }
        }
        return out
    }

    /** The pyramids from the furthest to the nearest: where across the scene, how tall, how far behind the horizon. */
    private val group: List<Triple<Float, Int, Int>> =
        if (tiny) {
            listOf(Triple(BIG_AT, TINY_BIG, 1), Triple(SMALL_AT, TINY_SMALL, 1))
        } else {
            listOf(
                Triple(MEDIUM_AT, sized(MEDIUM_TALL, 3), 1),
                Triple(BIG_AT, sized(BIG_TALL, 4), 2),
                Triple(SMALL_AT, sized(SMALL_TALL, 2), 2),
            )
        }.map { (at, tall, sink) -> Triple(at, max(1, min(tall, horizon + sink - top - 1)), sink) }

    /** The pyramids, from the furthest to the nearest, and where each one's left column and top row lie. */
    val pyramids: List<Picture> = group.map { (_, tall, _) -> pyramid(tall) }
    val pyramidsAt: List<Pair<Int, Int>> =
        group.mapIndexed { i, (at, _, sink) ->
            val p = pyramids[i]
            (across(at) - p.width / 2) to (horizon + sink - p.height)
        }

    /**
     * Where the camp's fire is, which way its tent lies from it (1: right, -1: left) and how far its tent's far side
     * (0: no tent): out at the right foot of the pyramid furthest right, the tent beyond it, clear of the sun low on
     * the left; where there is no room for it there, close by that foot, or else at the left foot of the nearest, or
     * just the fire by that right foot. None where the sun leaves no room at all, as on the narrowest previews.
     */
    private val camp: Triple<Int, Int, Int>? =
        run {
            val rightmost = pyramidsAt.indices.maxBy { pyramidsAt[it].first + pyramids[it].width }
            val right = pyramidsAt[rightmost].first + pyramids[rightmost].width - 1
            val tent = if (tiny) 0 else TENT_OFF
            listOf(
                Triple(right + CAMP_OFF, 1, tent),
                Triple(right + 1, 1, tent),
                Triple(pyramidsAt.last().first - CAMP_OFF, -1, tent),
                Triple(right + 1, 1, 0),
            ).firstOrNull { place ->
                val columns = columns(place)
                columns.first >= 0 && columns.last < width && columns.none { it in sunColumns }
            }
        }

    /** The columns a camp at [place] takes: from its fire to its tent's far side. */
    private fun columns(place: Triple<Int, Int, Int>): IntRange {
        val (fire, side, tent) = place
        return minOf(fire, fire + side * tent)..maxOf(fire, fire + side * tent)
    }

    /** The camp's tent and fire: the columns they take; none without a camp. */
    val campColumns: IntRange = camp?.let { columns(it) } ?: IntRange.EMPTY

    /** The camp's fire: its column and the row of its embers, at a pyramid's foot; null without a camp. */
    val campAt: Pair<Int, Int>?

    /**
     * The far land, the whole height of the area: the far plain from the horizon, the pyramids standing on it, the low
     * ridge of sand in front that hides their feet, and the camp on the ridge at a pyramid's foot.
     */
    val farLand: Picture

    /**
     * What of the far land lies in front of the caravan (#332), which passes behind the big pyramid: the big and the
     * small pyramid, the ridge and the camp, as far down as the caravan reaches; and its top row. None on a small screen.
     */
    private val farFront: Picture?
    private val farFrontTop: Int

    /** The top of the ridge of sand in front of the pyramids, in each column. */
    private val ridgeTop: IntArray

    init {
        val out = Picture(width, height)
        plain(out, horizon, ridgeSand.flat)
        pyramids.forEachIndexed { i, p -> out.draw(p, pyramidsAt[i].first, pyramidsAt[i].second) }
        // The ridge hides no more than the feet of the biggest pyramid.
        val biggest = pyramids.maxOf { it.height }
        val ridgeTall =
            max(1f, min((ridgeBase - horizon) + max(1f, room * RIDGE_TALL), ridgeBase - horizon - 2 + biggest * FEET))
        val ridgeRow =
            duneRow(max(2, width / RIDGE_EVERY), ridgeBase, ridgeTall, RIDGE_LEAST, 0f, horizon - 2, FAR_SEED)
        // A drift right in front of the biggest pyramid: it stands in the sand, not on it.
        val drift =
            Dune(
                across(BIG_AT + DRIFT_AT).toFloat(),
                ridgeTall,
                sceneWide * DRIFT_WIND,
                ridgeTall * DRIFT_LEE,
                ridgeBase,
            )
        (ridgeRow + drift).forEach { drawDune(out, it, ridgeSand, false, true, false, FAR_SEED) }
        val ridge =
            Picture(width, height).also { r ->
                (ridgeRow + drift).forEach { drawDune(r, it, ridgeSand, false, true, false, FAR_SEED) }
            }
        ridgeTop = IntArray(width) { topOf(ridge, it) }
        // The camp at a pyramid's foot, clear of the sun: a fire on the sand and a tent beyond it.
        campAt =
            camp?.let { (fireX, side, tentReach) ->
                val fireY = topOf(out, fireX) - 1
                if (tentReach > 0) {
                    listOf(1, 2, 1).forEachIndexed { i, rows ->
                        val x = fireX + side * (TENT_OFF - i)
                        val foot = topOf(out, x)
                        for (k in 1..rows) out[x, foot - k] = tent
                    }
                }
                if (tones.night) {
                    out[fireX, fireY] = lamp
                    if (!tiny) out[fireX, fireY - 1] = flame
                }
                fireX to fireY
            }
        keepLow(out)
        farLand = out
        if (tiny || small) {
            farFront = null
            farFrontTop = 0
        } else {
            // The nearer pyramids and the ridge drawn again; the camp's tent and fire as the far land has them.
            val front = Picture(width, height)
            for (i in 1 until pyramids.size) front.draw(pyramids[i], pyramidsAt[i].first, pyramidsAt[i].second)
            front.draw(ridge, 0, 0)
            val (furthestX, furthestY) = pyramidsAt[0]
            for (x in campColumns) {
                for (y in top until horizon) {
                    val behind = pyramids[0][x - furthestX, y - furthestY] != 0
                    if (front[x, y] == 0 && out[x, y] != 0 && !behind) front[x, y] = out[x, y]
                }
            }
            keepLow(front)
            for (y in camelFeet + 1 until height) for (x in 0 until width) front[x, y] = 0
            val (frontTop, cut) = front.cropped()
            farFront = cut
            farFrontTop = frontTop
        }
    }

    // ---- The far and middle dunes ----

    /** The far row of dunes, the whole height of the area: low, hazy, never as high as the ridge's foot. */
    val backLand: Picture =
        Picture(width, height).also { out ->
            val tallest = max(1f, min(room * BACK_TALL, (backBase - ridgeBase - 1).toFloat()))
            val count = max(2, width / BACK_EVERY)
            val dunes = duneRow(count, backBase, tallest, BACK_LEAST, tallest * STAGGER, ridgeBase, BACK_SEED)
            plain(out, dunes.minOf { it.base }, backSand.flat)
            dunes.forEach { drawDune(out, it, backSand, false, true, false, BACK_SEED) }
            keepLow(out)
        }

    /** The middle row of dunes, the whole height of the area: bigger, overlapping the far row. */
    val midLand: Picture =
        Picture(width, height).also { out ->
            val tallest = max(1f, room * MID_TALL)
            val count = max(2, width / MID_EVERY)
            val dunes = duneRow(count, midBase, tallest, MID_LEAST, tallest * STAGGER, horizon + 1, MID_SEED)
            plain(out, dunes.minOf { it.base }, midSand.flat)
            dunes.forEach { drawDune(out, it, midSand, false, true, false, MID_SEED) }
            keepLow(out)
        }

    // ---- The near dunes ----

    /** The two big near dunes, the second further back: their crests are where the sand blows off. */
    private val nearDunes: List<Dune> =
        run {
            val tall = max(2f, room * NEAR_TALL)
            val second = max(2f, room * NEAR_SECOND_TALL)
            listOf(
                Dune(
                    across(NEAR_SECOND_AT).toFloat(),
                    second,
                    sceneWide * NEAR_SECOND_WIND,
                    second * NEAR_LEE,
                    ground - 1,
                ),
                Dune(across(NEAR_AT).toFloat(), tall, sceneWide * NEAR_WIND, tall * NEAR_LEE, ground),
            )
        }

    /**
     * The near sand, the whole height of the area: low dunes all across, the two big dunes rippled in front of them,
     * flat sand at their feet, and the quiet bottom darkening down.
     */
    val nearLand: Picture

    /** The near dunes' crests: where sand blows off them, a row over their top. */
    val crests: List<Pair<Int, Int>>

    init {
        val out = Picture(width, height)
        val flat =
            IntArray(width) { x ->
                ground - (loop(x.toFloat(), max(1, width / GROUND_WAVE), NEAR_SEED) * GROUND_SWELL).roundToInt()
            }
        for (x in 0 until width) for (y in flat[x] until height) out[x, y] = nearSand.flat
        val low = max(1f, room * NEAR_LOW_TALL)
        duneRow(max(2, width / NEAR_EVERY), ground, low, NEAR_LEAST, 0f, top, NEAR_SEED).forEach {
            drawDune(out, it, nearSand, !tiny, true, true, NEAR_SEED)
        }
        nearDunes.forEach { drawDune(out, it, nearSand, !tiny, false, true, NEAR_SEED + 1) }
        // Ripples on the flat sand, and the quiet bottom darkening down.
        for (x in 0 until width) {
            out.gradient(x, quiet, height, nearSand.flat, sandDeep, tones.dithering)
            if (tiny) continue
            for (y in ground + 1 until quiet) {
                if (out[x, y] == nearSand.flat && ripple(x, y - ground + 1, NEAR_SEED + 2)) out[x, y] = nearSand.ripple
            }
        }
        keepLow(out)
        nearLand = out
        crests =
            nearDunes
                .map { dune ->
                    // The crest's last column at its top, the slip face just after it.
                    val near = dune.crest.toInt()
                    (near - 2..near + 2).filter { it in 0 until width }.minWith(
                        compareBy<Int> { topOf(out, it) }.thenByDescending { it },
                    )
                }.filter { x -> x in CREST_MARGIN until width - CREST_MARGIN }
                .map { x -> x to topOf(out, x) - 1 }
                .filter { (_, y) -> y > top && y < quiet - 2 }
    }

    override val layers: List<BackdropLayer>

    init {
        val (farTop, far) = farLand.cropped()
        val (backTop, back) = backLand.cropped()
        val (midTop, mid) = midLand.cropped()
        val (nearTop, near) = nearLand.cropped()
        layers =
            listOf(
                BackdropLayer(farTop, far),
                BackdropLayer(backTop, back),
                BackdropLayer(midTop, mid),
                BackdropLayer(nearTop, near),
            )
    }

    // ---- The sun ----

    private val sunY = horizon - (sunRadius * SUN_HIGH).roundToInt()

    /** How much of its own light the day's sun has over the sky's: under a grey sky a paler, greyer sun. */
    private val daySunShare: Float =
        run {
            // The sky's own colour where the sun stands: none of the light mixed in.
            val sky = tones.glow(SUN_DAY, sunY.toFloat() / height, 0f)
            val high = maxOf(sky shr 16 and 0xFF, sky shr 8 and 0xFF, sky and 0xFF)
            val low = minOf(sky shr 16 and 0xFF, sky shr 8 and 0xFF, sky and 0xFF)
            val saturation = if (high == 0) 0f else (high - low).toFloat() / high
            if (saturation < GREY_SKY) SUN_GREY_SHARE else SUN_DAY_SHARE
        }

    /** The sun's looks as its glare breathes, from the faintest to the strongest; none at night or when too small. */
    val sunLooks: List<Picture> =
        if (sunUp && sunRadius >= MIN_SUN && sunY - sunReach > top) List(GLARE_LOOKS) { sun(it) } else emptyList()

    /** Where the sun's picture lies: its left column and top row. */
    val sunAt: Pair<Int, Int> get() = (sunX - sunReach) to (sunY - sunReach)

    /**
     * The sun in its [look]: a flat disc as bright as text allows, its lower part redder at dusk, in a glow over the sky
     * that reaches further and is a little stronger the stronger the look, dithered away into the sky further out.
     */
    private fun sun(look: Int): Picture {
        val size = 2 * sunReach + 1
        val out = Picture(size, size)
        val share = (look - (GLARE_LOOKS - 1) / 2f) / ((GLARE_LOOKS - 1) / 2f)
        val glow = sunGlow * (1 + GLARE_SWING * share)
        val near = GLOW_NEAR * (1 + GLARE_STRENGTH * share)
        val far = GLOW_FAR * (1 + GLARE_STRENGTH * share)
        val discAt = sunY.toFloat() / height
        val disc = if (dusk) tones.glow(SUN_DUSK, discAt, 1f) else tones.glow(SUN_DAY, discAt, daySunShare)
        val discLow = if (dusk) tones.glow(SUN_DUSK_LOW, discAt, 1f) else disc
        val light = if (dusk) SUN_DUSK_GLOW else SUN_DAY_GLOW
        val glows = HashMap<Int, Int>()
        for (y in 0 until size) {
            val row = sunY - sunReach + y
            for (x in 0 until size) {
                val dx = x - sunReach.toFloat()
                val dy = y - sunReach.toFloat()
                val d = sqrt(dx * dx + dy * dy)
                if (d <= sunRadius) {
                    out[x, y] = if (dy > sunRadius * SUN_LOW_FROM) discLow else disc
                } else if (d <= sunRadius + glow) {
                    val close = (d - sunRadius) / glow < NEAR_GLOW
                    // Further out, every other pixel of it: it fades into the sky.
                    if (!close && tones.dithering && (x + y) % 2 == 1) continue
                    val level = if (close) 1 else 0
                    out[x, y] =
                        glows.getOrPut(row * 2 + level) {
                            tones.glow(light, row.toFloat() / height, if (close) near else far)
                        }
                }
            }
        }
        return out
    }

    // ---- What moves ----

    /** The rows the heat wavers in: just over the horizon, in the air behind the pyramids and the ridge. */
    val shimmerRows: IntRange = (horizon - SHIMMER_ROWS)..(horizon - 1)

    /**
     * The heat's looks, by day and at dusk: thin streaks of the sky's light low over the horizon, as a mirage has them,
     * wavering to and fro and breaking up a little from one look to the next. None at night.
     */
    val shimmerLooks: List<Picture> =
        if (!sunUp || tiny) {
            emptyList()
        } else {
            val color = tones.glow(SHIMMER, horizon.toFloat() / height, SHIMMER_SHARE)
            val rows = shimmerRows.count()
            val streaks = max(2, width / SHIMMER_EVERY)
            List(SHIMMER_LOOKS) { look ->
                Picture(width, rows).also { out ->
                    repeat(streaks) { i ->
                        val n = i.toLong()
                        if (hash(SHIMMER_GAPS, n, look.toLong(), 23) == 0) return@repeat
                        val phase = 2 * PI * look / SHIMMER_LOOKS + n
                        val x0 = hash(width, n, 24) + (sin(phase) * SHIMMER_SWAY).roundToInt()
                        val length = SHIMMER_LENGTH + hash(SHIMMER_LENGTH, n, 25) + (sin(phase * 2)).roundToInt()
                        val row = hash(rows, n, 26)
                        for (x in x0 until x0 + length) out[x.mod(width), row] = color
                    }
                }
            }
        }

    /** The camp's fire as it flickers, from dim to bright; none by day. */
    val campLooks: List<Picture> =
        if (!tones.night ||
            camp == null
        ) {
            emptyList()
        } else {
            flickers.map { color -> Picture(1, 1).also { it.pixels.fill(color) } }
        }

    /** A wisp of blown sand as it streams off a crest: it lengthens, thins out and fades. */
    val sandLooks: List<Picture> =
        run {
            val light = Color(tones.scenery(WISP_LIGHT))
            val dust = { share: Float ->
                SkySprites.textSafe(SkySprites.mix(Color(nearSand.rim), light, share)).toArgb()
            }
            val colors = mapOf('a' to dust(WISP_BRIGHT), 'b' to dust(WISP_FAINT))
            listOf(
                "a",
                "ab",
                "aab",
                "aaab",
                "aabbb",
                "ab.abb",
                "a.b.b.b",
                "b.b..b",
                "b..b",
                "b",
            ).map { picture(colors, it) }
        }

    // ---- The worm ----

    /** The first row where the far row's sand lies all across, and the highest row the middle row reaches. */
    private val backPlain = (0 until height).firstOrNull { y -> (0 until width).all { backLand[it, y] != 0 } } ?: height
    private val midTop = (0 until height).firstOrNull { y -> (0 until width).any { midLand[it, y] != 0 } } ?: height

    /**
     * The row the worm comes up out of: in the far row's sand, a little under the middle row's highest crests, so
     * they hide its lower body where they rise.
     */
    val wormBase: Int = max(backPlain, midTop) + WORM_SINK

    private val wormLength = sized(WORM_LONG, 0)
    private val wormRise = sized(WORM_RISE, 0)
    private val wormThick = if (wormRise >= THICK_RISE) 2 else 1

    /** The worm's tones, hazed like the far row: its lit spine, its body, its dark rings; the sand it throws up. */
    private val wormSpine = toned(hour[LIGHT], WORM_HAZE, FAR_KEEP, SPINE_VALUE)
    private val wormBody = toned(hour[SHADOW], WORM_HAZE, FAR_KEEP, BODY_VALUE)
    private val wormDark = toned(hour[SHADOW], WORM_HAZE, FAR_KEEP, RING_VALUE)
    private val wormSand = toned(hour[LIGHT], WORM_HAZE, FAR_KEEP, RIM_VALUE)
    private val wormSandShade = toned(hour[SHADOW], WORM_HAZE, FAR_KEEP, SHADE_LOW_VALUE)

    /** Whether there is room for the worm: not on a small screen, and all of it under the horizon. */
    private val hasWorm =
        !tiny && wormLength >= MIN_WORM && wormRise >= MIN_WORM_RISE &&
            wormBase - wormRise - WORM_SPRAY - 1 > horizon + 2 && wormBase < ground - 1

    /**
     * The worm's looks as it comes up and sinks again: one long body under the sand arcing out of it in humps, the
     * middle one the highest, its back in rings, a lit ridge along its spine, sand spraying off it as it rises. Its
     * picture's last row lies just over [wormBase].
     */
    val wormLooks: List<Picture> = if (hasWorm) List(WORM_LOOKS) { worm(it) } else emptyList()

    private fun worm(look: Int): Picture {
        val tall = wormRise + WORM_SPRAY + 1
        val out = Picture(wormLength, tall)
        val up = sin(PI * (look + 0.5) / WORM_LOOKS).toFloat()
        for (u in 0 until wormLength) {
            val along = (u + 0.5f) / wormLength
            val arc = sin(PI * WORM_HUMPS * along).toFloat()
            val taper = HUMP_LOW + (1 - HUMP_LOW) * sin(PI * along).toFloat()
            val rise = (wormRise * up * arc * taper).roundToInt()
            if (rise < 1) continue
            val back = tall - rise
            val ring = (u / RING_WIDE) % 2 == 0
            for (k in 0 until min(wormThick, rise)) {
                out[u, back + k] =
                    when {
                        k == 0 -> if (ring) wormSpine else wormBody
                        else -> if (ring) wormBody else wormDark
                    }
            }
            // Sand spraying off its back as it rises.
            if (look < WORM_LOOKS / 2 && hash(SPRAY_ODDS, u.toLong(), look.toLong(), 42) == 0) {
                out[u, back - 1 - hash(WORM_SPRAY, u.toLong(), look.toLong(), 43)] = wormSand
            }
        }
        return out
    }

    /**
     * The trail the worm leaves in the sand: first the bulge that runs ahead of it, then its wake growing behind the
     * bulge, the wake whole, and settling again, fainter and fainter.
     */
    val trailLooks: List<Picture> =
        if (!hasWorm) {
            emptyList()
        } else {
            val bulge = picture(mapOf('r' to wormSand, 'l' to wormBody, 's' to wormSandShade), "..rr...", ".rrlss.")
            val wake = { length: Int, odds: Int ->
                Picture(length, 1).also { out ->
                    for (x in 0 until length) if (hash(odds, x.toLong() / 2, 44) == 0) out[x, 0] = wormSand
                }
            }
            listOf(bulge) +
                (1..WAKE_GROWS).map { wake(max(1, wormLength * it / WAKE_GROWS), 2) } +
                listOf(wake(wormLength, 3), wake(wormLength, 5))
        }

    /**
     * The worm at [step], while lively: every [WORM_PERIOD] steps or so, somewhere along the far row, a bulge runs
     * through the sand, the worm arcs out of it and sinks again, and its wake settles. Over the far row, under the
     * middle one.
     */
    private fun MutableList<PlacedPicture>.worm(step: Long) {
        if (wormLooks.isEmpty()) return
        val cycle = step / WORM_PERIOD
        val start = cycle * WORM_PERIOD + hash(WORM_SPREAD, cycle, 40)
        val t = step - start
        if (t !in 0L until WORM_EVENT) return
        val room = max(1, width - wormLength - (WORM_BREACH / WORM_SLOW).toInt() - 2 * WORM_MARGIN)
        val x0 = WORM_MARGIN + hash(room, cycle, 41)
        val wakeY = wormBase - 1
        val bulge = trailLooks[0]
        val whole = trailLooks[WAKE_GROWS]
        when {
            t < WORM_TRAIL -> {
                val bulgeX = x0 + (t * (wormLength - bulge.width) / WORM_TRAIL).toInt()
                // Its wake from where it set off, up to the bulge.
                val wake = (WAKE_GROWS downTo 1).map { trailLooks[it] }.firstOrNull { it.width <= bulgeX - x0 + 1 }
                if (wake != null) add(PlacedPicture(wake, x0, wakeY, BACK_LAYER))
                add(PlacedPicture(bulge, bulgeX, wormBase - bulge.height, BACK_LAYER))
            }

            t < WORM_TRAIL + WORM_BREACH -> {
                val into = t - WORM_TRAIL
                val look = wormLooks[(into * WORM_LOOKS / WORM_BREACH).toInt()]
                add(PlacedPicture(whole, x0, wakeY, BACK_LAYER))
                add(PlacedPicture(look, x0 + (into / WORM_SLOW).toInt(), wormBase - look.height, BACK_LAYER))
            }

            else -> {
                val settling = (t - WORM_TRAIL - WORM_BREACH) * 2 / WORM_SETTLE
                add(PlacedPicture(trailLooks[WAKE_GROWS + 1 + settling.toInt()], x0, wakeY, BACK_LAYER))
            }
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
            if (sunLooks.isNotEmpty()) {
                val look = sunLooks[if (calm) glare(step) else GLARE_LOOKS / 2]
                add(PlacedPicture(look, sunAt.first, sunAt.second, BackdropLayer.BEFORE_ALL))
            }
            if (calm && shimmerLooks.isNotEmpty()) {
                val look = shimmerLooks[((step / SHIMMER_STEPS) % SHIMMER_LOOKS).toInt()]
                add(PlacedPicture(look, 0, shimmerRows.first, BackdropLayer.BEFORE_ALL))
            }
            val playing = surpriseAt(step, surprise, lively, SURPRISE_PERIOD, SURPRISE_SEED)
            mummy(playing.age(MUMMY, step))
            caravan(playing.age(CARAVAN, step))
            if (calm && campLooks.isNotEmpty()) {
                campAt?.let { (x, y) -> add(PlacedPicture(campLooks[flicker(step)], x, y, FAR_LAYER)) }
            }
            if (lively) worm(step)
            if (lively) wisps(step)
        }

    // ---- The surprises (#332) ----

    /** Its surprises, not on small screens: the mummy peeking out of the big pyramid, and the caravan. */
    override val surprises: Int get() = if (farFront == null) 0 else 2

    override fun surpriseSteps(index: Int): Int = if (index == MUMMY) MUMMY_STEPS else caravanSteps

    /** The mummy's bandages: by day as the light makes them; at night pale in the moonlight, to stand out of the dark. */
    private fun bandaged(value: Float): Int =
        if (tones.dark) {
            val pale = SkySprites.mix(Color(BANDAGE), Color(MOONLIT), BANDAGE_MOONLIT)
            SkySprites.textSafe(Color(pale.red * value, pale.green * value, pale.blue * value)).toArgb()
        } else {
            toned(BANDAGE, MUMMY_HAZE, FAR_KEEP, value)
        }

    private val bandage = bandaged(1f)
    private val bandageShade = bandaged(BANDAGE_SHADE)
    private val doorway = toned(DOORWAY, MUMMY_HAZE, FAR_KEEP)
    private val eyes = SkySprites.textSafe(Color(EYES)).toArgb()

    /**
     * The mummy at the big pyramid's door, our own: a doorway's outline in the lit face, the stone sliding down into
     * the sand and the dark inside; two glowing eyes in it, the bandaged mummy standing in it, leaning out, waving.
     */
    val mummyLooks: List<Picture> =
        MUMMY_LOOKS.map { rows ->
            picture(
                mapOf(
                    's' to stoneLit,
                    'j' to stoneShade,
                    'k' to doorway,
                    'L' to bandage,
                    'l' to bandageShade,
                    'e' to eyes,
                ),
                *rows.toTypedArray(),
            )
        }

    /** Where the door's picture lies: on the big pyramid's lit face, a little left of its apex, just over the ridge. */
    private val doorAt: Pair<Int, Int> =
        run {
            val big = pyramids.indices.maxBy { pyramids[it].height }
            val (px, _) = pyramidsAt[big]
            val middle = px + pyramids[big].width / 2 - 1
            val left = middle - MUMMY_DOOR_MIDDLE
            val look = MUMMY_LOOKS[0]
            val bottom = (left until left + look[0].length).minOf { ridgeTop[it.coerceIn(0, width - 1)] } - 2
            left to bottom - look.size + 1
        }

    /**
     * The mummy [t] steps after the surprise began, if it did: a doorway shows in the big pyramid's face, its stone
     * slides down, two eyes glow in the dark, the mummy steps into the door, leans out and waves, and goes back in; the
     * stone slides up and the doorway is gone again.
     */
    private fun MutableList<PlacedPicture>.mummy(t: Long) {
        if (t !in 0 until MUMMY_STEPS) return
        val back = MUMMY_STEPS - 1 - t
        val look =
            when {
                t < MUMMY_OPENS || back < MUMMY_OPENS -> (min(t, back) * MUMMY_DOOR_LOOKS / MUMMY_OPENS).toInt()
                min(t, back) < MUMMY_OPENS + MUMMY_WAITS -> MUMMY_DOOR_LOOKS
                min(t, back) < MUMMY_OPENS + MUMMY_WAITS * 2 -> MUMMY_DOOR_LOOKS + 1
                min(t, back) < MUMMY_OPENS + MUMMY_WAITS * 3 -> MUMMY_DOOR_LOOKS + 2
                else -> MUMMY_DOOR_LOOKS + 3 + ((t / MUMMY_WAVE_STEPS) % 2).toInt()
            }
        add(PlacedPicture(mummyLooks[look], doorAt.first, doorAt.second, FAR_LAYER))
    }

    private val camel = toned(hour[SHADOW], CAMEL_HAZE, FAR_KEEP, CAMEL_VALUE)
    private val camelLit = toned(hour[SHADOW], CAMEL_HAZE, FAR_KEEP, CAMEL_LIT_VALUE)
    private val robe = toned(ROBE, CAMEL_HAZE, FAR_KEEP)
    private val load = toned(LOAD, CAMEL_HAZE, FAR_KEEP)

    /**
     * The caravan's camels, our own, walking to the left, far off and dark against the stone and the sky: one ridden
     * by someone in a robe, others laden; each in two strides.
     */
    val camelLooks: List<Picture> =
        listOf(CAMEL_RIDDEN, CAMEL_LADEN).flatMap { top ->
            listOf(CAMEL_STRIDE_OPEN, CAMEL_STRIDE_SHUT).map { legs ->
                picture(mapOf('c' to camel, 'C' to camelLit, 'r' to robe, 'w' to load), *(top + legs).toTypedArray())
            }
        }

    /** Where the caravan comes in at the right edge, and where it is gone behind the big pyramid's middle. */
    private val caravanFrom = width + 1
    private val caravanTo =
        pyramids.indices.maxBy { pyramids[it].height }.let { pyramidsAt[it].first + pyramids[it].width / 2 } -
            camelLooks[0].width / 2
    private val caravanSteps = (caravanFrom - caravanTo + CAMEL_GAP * (CAMELS - 1)) * CAMEL_SLOW

    /**
     * The caravan [t] steps after the surprise began, if it did: camels come in at the right edge one after the other,
     * the first one ridden, and walk slowly to the left along the far plain, their legs behind the ridge, in front of
     * the pyramid furthest off, until one by one they are gone behind the big pyramid: all on the right, away from
     * home's app names.
     */
    private fun MutableList<PlacedPicture>.caravan(t: Long) {
        val front = farFront ?: return
        if (t !in 0 until caravanSteps) return
        repeat(CAMELS) { i ->
            val x = caravanFrom - (t / CAMEL_SLOW).toInt() + i * CAMEL_GAP
            if (x in caravanTo..caravanFrom) {
                val stride = (((t + i * CAMEL_STRIDE / 2) / CAMEL_STRIDE) % 2).toInt()
                val look = camelLooks[(if (i == 0) 0 else 2) + stride]
                add(PlacedPicture(look, x, camelFeet - look.height + 1, FAR_LAYER))
            }
        }
        add(PlacedPicture(front, 0, farFrontTop, FAR_LAYER))
    }

    /** The glare's look at [step]: it swells and fades slowly, a look at a time. */
    private fun glare(step: Long): Int {
        val wave = sin(2 * PI * step / GLARE_STEPS)
        return ((wave + 1) / 2 * GLARE_LOOKS).toInt().coerceIn(0, GLARE_LOOKS - 1)
    }

    /** The fire at [step]: mostly bright, now and then dimmer for a moment. */
    private fun flicker(step: Long): Int =
        when (hash(FLICKER_ODDS, step / FLICKER_STEPS, 27)) {
            0 -> 0
            1, 2 -> 1
            else -> flickers.size - 1
        }

    /** Sand blowing off the near crests, a few wisps at a time: each streams downwind, sinks a little and fades. */
    private fun MutableList<PlacedPicture>.wisps(step: Long) {
        if (crests.isEmpty()) return
        repeat(WISPS) { i ->
            val n = i.toLong()
            val period = WISP_PERIOD + hash(WISP_PERIOD, n, 28)
            val shifted = step + hash(period, n, 29)
            val t = shifted % period
            if (t >= WISP_LIFE) return@repeat
            val (cx, cy) = crests[hash(crests.size, n, shifted / period, 30)]
            val look = sandLooks[(t * sandLooks.size / WISP_LIFE).toInt()]
            val along = (t / WISP_SLOW).toInt()
            add(PlacedPicture(look, cx + 1 + along, cy + along / WISP_SINK, NEAR_LAYER))
        }
    }

    private companion object {
        const val QUIET_SHARE = 0.12f
        const val MIN_QUIET = 3
        const val NOISE = 1000

        /** The scene's widest, and the room and width a phone has, at which the sprites are drawn full size. */
        const val MAX_SCENE = 170
        const val FULL_ROOM = 112f
        const val FULL_WIDTH = 137f
        const val MIN_SCALE = 0.3f
        const val MAX_SCALE = 1.2f
        const val TINY_WIDTH = 30
        const val TINY_ROOM = 20

        /** The rows, as shares of the room under the horizon: the ridge's foot, the far and middle rows', the ground. */
        const val HORIZON_SHARE = 0.36f
        const val RIDGE_SHARE = 0.035f
        const val BACK_SHARE = 0.17f
        const val MID_SHARE = 0.36f
        const val GROUND_SHARE = 0.08f

        /** The hour's hues: the sand in the light and in shadow, the stone's lit face, course and shadow, deep sand. */
        const val LIGHT = 0
        const val SHADOW = 1
        const val STONE_LIT = 2
        const val STONE_COURSE = 3
        const val STONE_SHADE = 4
        const val DEEP = 5
        val DAY_TONES = longArrayOf(0xFFF0CC90, 0xFF9C7460, 0xFFE4C490, 0xFFCCAA7C, 0xFF8E6E60, 0xFFA88058)
        val DUSK_TONES = longArrayOf(0xFFFFAC6C, 0xFF9C5068, 0xFFF4A474, 0xFFDC8C66, 0xFF8A4C66, 0xFFB06A50)
        val NIGHT_TONES = longArrayOf(0xFFC4D0F0, 0xFF55608C, 0xFFB0BCDC, 0xFF9CA8CC, 0xFF505A84, 0xFF7A86AC)

        /** How light each tone of the sand is, of its hue's: rim, lit slope, ripples, trough; shadow, lower shadow. */
        const val RIM_VALUE = 1f
        const val LIT_VALUE = 0.92f
        const val RIPPLE_VALUE = 0.85f
        const val TROUGH_VALUE = 0.8f
        const val SHADE_VALUE = 0.78f
        const val SHADE_LOW_VALUE = 0.95f

        /** How far each row is lost in the haze, and how much colour each keeps. */
        const val MUTE_FROM = 0.22f
        const val FAR_KEEP = 0.3f
        const val MID_KEEP = 0.45f
        const val NEAR_KEEP = 0.6f
        const val PYRAMID_HAZE = 0.5f
        const val RIDGE_HAZE = 0.45f
        const val BACK_HAZE = 0.36f
        const val MID_HAZE = 0.2f

        /** The pale, sun-bleached sand the distance hazes into, and how much of the sky's colour is in it. */
        const val BLEACHED = 0xFFD8C4A0L
        const val DAY_HAZE_SKY = 0.1f
        const val DUSK_HAZE_SKY = 0.35f

        /** The camp: its tent, its fire from dim to bright and its flame's tip. */
        const val TENT = 0xFF5A4038L
        const val LAMP = 0xFFFFE27AL
        const val LAMP_MID = 0xFFF0C860L
        const val LAMP_LOW = 0xFFD8A650L
        const val FLAME = 0xFFF09040L

        /** A dune's windward slope: its straight share, its hollow toe's, the rest a swell; its slip face's curve. */
        const val WIND_STRAIGHT = 0.25f
        const val WIND_TOE = 0.2f
        const val LEE_CURVE = 2.2f

        /** How a ridge line bows over the windward slope and sweeps out over the slip face; its lit edge's width. */
        const val SWEEP_WIND = 0.12f
        const val SWEEP_LEE = 0.3f
        const val RIDGE_LIGHT = 1f

        /** Where the lighter shadow starts down a slip face, higher further from the crest; how deep it is blended. */
        const val SHADE_LOW_FROM = 0.6f
        const val SHADE_LOW_CURVE = 0.3f
        const val SHADE_BLEND = 0.12f

        /** Where the trough starts down a windward slope, and how deep it is blended. */
        const val TROUGH_FROM = 0.7f
        const val TROUGH_BLEND = 0.12f

        /** A row of dunes: crests spread with jitter, the windward slopes' and slip faces' lengths. */
        const val CREST_FROM = 0.3f
        const val CREST_JITTER = 0.4f
        const val MAX_WIND_SHARE = 0.45f
        const val WIND_FROM = 0.9f
        const val WIND_SPREAD = 0.5f
        const val LEE_SHARE = 0.5f
        const val LEE_TALL = 2f
        const val LEE_TALL_SPREAD = 0.8f
        const val STAGGER = 0.45f

        /** Ripples: rows apart, how their line waves, their dashes. */
        const val RIPPLE_GAP = 3
        const val RIPPLE_WAVE = 9
        const val RIPPLE_RUN = 4
        const val RIPPLE_DASH = 3

        /** The pyramids: their flanks, the edge between their faces, their courses, and where each stands how tall. */
        const val PYRAMID_SLOPE = 0.8f
        const val PYRAMID_APEX = 0.6f
        const val PYRAMID_LEAN = 0.3f
        const val COURSED = 10
        const val COURSE_EVERY = 3
        const val COURSE_GAPS = 4
        const val BIG_AT = 0.68f
        const val BIG_TALL = 17
        const val MEDIUM_AT = 0.83f
        const val MEDIUM_TALL = 11
        const val SMALL_AT = 0.55f
        const val SMALL_TALL = 7
        const val TINY_BIG = 3
        const val TINY_SMALL = 2

        /** The ridge in front of the pyramids, and the drift right in front of the biggest. */
        const val RIDGE_EVERY = 28
        const val RIDGE_TALL = 0.03f
        const val RIDGE_LEAST = 0.45f
        const val DRIFT_AT = 0.06f
        const val DRIFT_WIND = 0.22f
        const val DRIFT_LEE = 2.2f
        const val FEET = 0.25f

        /** The camp: how far from a pyramid's foot its fire is, and how far beyond the fire its tent's far side. */
        const val CAMP_OFF = 3
        const val TENT_OFF = 4

        /** The far and middle rows: how tall, how many. */
        const val BACK_TALL = 0.1f
        const val BACK_EVERY = 34
        const val BACK_LEAST = 0.4f
        const val MID_TALL = 0.15f
        const val MID_EVERY = 44
        const val MID_LEAST = 0.5f

        /** The near dunes: the big one, the second one behind it, and the low ones all across. */
        const val NEAR_TALL = 0.27f
        const val NEAR_AT = 0.32f
        const val NEAR_WIND = 0.4f
        const val NEAR_LEE = 1.6f
        const val NEAR_SECOND_TALL = 0.17f
        const val NEAR_SECOND_AT = 0.82f
        const val NEAR_SECOND_WIND = 0.3f
        const val NEAR_LOW_TALL = 0.07f
        const val NEAR_EVERY = 60
        const val NEAR_LEAST = 0.5f
        const val GROUND_WAVE = 20
        const val GROUND_SWELL = 1.5f

        const val FAR_SEED = 61L
        const val BACK_SEED = 67L
        const val MID_SEED = 73L
        const val NEAR_SEED = 89L
        const val CREST_MARGIN = 4

        /** The sun: its size, where it stands, its colours and glow, its glare's looks and how slowly it breathes. */
        const val SUN_RADIUS = 13f
        const val SUN_SHARE = 0.11f
        const val MIN_SUN = 3f
        const val SUN_AT = 0.4f
        const val SUN_HIGH = 0.45f
        const val SUN_LOW_FROM = 0.25f
        const val SUN_DUSK = 0xFFFF9C4CL
        const val SUN_DUSK_LOW = 0xFFFF7044L
        const val SUN_DUSK_GLOW = 0xFFFFA858L
        const val SUN_DAY = 0xFFFFEAA8L
        const val SUN_DAY_SHARE = 0.9f
        const val SUN_GREY_SHARE = 0.55f
        const val GREY_SKY = 0.25f
        const val SUN_DAY_GLOW = 0xFFFFF0C0L
        const val GLOW_SHARE = 0.4f
        const val NEAR_GLOW = 0.45f
        const val GLOW_NEAR = 0.4f
        const val GLOW_FAR = 0.22f
        const val GLARE_LOOKS = 5
        const val GLARE_SWING = 0.3f
        const val GLARE_STRENGTH = 0.25f
        const val GLARE_STEPS = 240.0

        /** The heat: its colour, rows, streaks, looks and how fast it wavers. */
        const val SHIMMER = 0xFFFFF4E0L
        const val SHIMMER_SHARE = 0.3f
        const val SHIMMER_ROWS = 3
        const val SHIMMER_EVERY = 9
        const val SHIMMER_LOOKS = 6
        const val SHIMMER_GAPS = 4
        const val SHIMMER_SWAY = 1.5
        const val SHIMMER_LENGTH = 3
        const val SHIMMER_STEPS = 3

        /** The fire's flicker. */
        const val FLICKER_STEPS = 3
        const val FLICKER_ODDS = 12

        /** The wisps of sand: their colours, how many, how often, how long, how fast and how they sink. */
        const val WISP_LIGHT = 0xFFF4E0BCL
        const val WISP_BRIGHT = 0.5f
        const val WISP_FAINT = 0.25f
        const val WISPS = 4
        const val WISP_PERIOD = 60
        const val WISP_LIFE = 40
        const val WISP_SLOW = 2
        const val WISP_SINK = 6

        /**
         * The worm: how long, how high its humps rise and from how high its body is two rows thick, how many humps,
         * how low the end ones, its rings, how far under the middle row's crests it comes up, how hazy, how light its
         * spine, body and rings; its looks, its spray; the least it is drawn at.
         */
        const val WORM_LONG = 46
        const val WORM_RISE = 4
        const val THICK_RISE = 3
        const val WORM_HUMPS = 5
        const val HUMP_LOW = 0.55f
        const val RING_WIDE = 2
        const val WORM_SINK = 2
        const val WORM_HAZE = 0.3f
        const val SPINE_VALUE = 0.62f
        const val BODY_VALUE = 0.6f
        const val RING_VALUE = 0.42f
        const val WORM_LOOKS = 10
        const val WORM_SPRAY = 2
        const val SPRAY_ODDS = 3
        const val MIN_WORM = 16
        const val MIN_WORM_RISE = 3

        /**
         * When the worm comes: a period, the spread of its start within it, how long the bulge runs, the worm is out
         * and the wake settles, how slowly it moves on, how far from the edges, how the wake grows.
         */
        const val WORM_PERIOD = 360L
        const val WORM_SPREAD = 120
        const val WORM_TRAIL = 20L
        const val WORM_BREACH = 32L
        const val WORM_SETTLE = 12L
        const val WORM_EVENT = WORM_TRAIL + WORM_BREACH + WORM_SETTLE
        const val WORM_SLOW = 8L
        const val WORM_MARGIN = 4
        const val WAKE_GROWS = 3

        /** Screens this narrow or this low get no surprise (#332). */
        const val SMALL_WIDTH = 100
        const val SMALL_ROOM = 70

        /**
         * The surprises (#332): their indices, how often one comes while lively, each in turn (a few times an hour),
         * and when in that time.
         */
        const val MUMMY = 0
        const val CARAVAN = 1
        const val SURPRISE_PERIOD = 4_200L
        const val SURPRISE_SEED = 46L

        /** The mummy: its bandages, a shade of them, the dark doorway and its eye; how far it is hazed. */
        const val BANDAGE = 0xFFF0EAD2L
        const val BANDAGE_SHADE = 0.8f
        const val DOORWAY = 0xFF1C1612L
        const val EYES = 0xFFFFC850L
        const val MOONLIT = 0xFFB8C4E0L
        const val BANDAGE_MOONLIT = 0.3f
        const val MUMMY_HAZE = 0.25f

        /**
         * The mummy's timing: how long; the doorway opening, steps; how long it peeks and leans before it waves, and
         * how fast it waves; the doorway's looks, and the door's middle column in them.
         */
        const val MUMMY_STEPS = 150
        const val MUMMY_OPENS = 12L
        const val MUMMY_WAITS = 12L
        const val MUMMY_WAVE_STEPS = 4L
        const val MUMMY_DOOR_LOOKS = 3
        const val MUMMY_DOOR_MIDDLE = 6

        /**
         * The doorway: its outline, the stone half down and open; the mummy's eyes in the dark, the mummy standing in
         * the door, leaning out, waving.
         */
        val MUMMY_LOOKS =
            listOf(
                listOf(
                    "..........",
                    "....jjjjjj",
                    "....jssssj",
                    "....jssssj",
                    "....jssssj",
                    "....jssssj",
                    "....jssssj",
                    "....jssssj",
                ),
                listOf(
                    "..........",
                    "....jjjjjj",
                    "....jkkkkj",
                    "....jkkkkj",
                    "....jkkkkj",
                    "....jssssj",
                    "....jssssj",
                    "....jssssj",
                ),
                listOf(
                    "..........",
                    "....jjjjjj",
                    "....jkkkkj",
                    "....jkkkkj",
                    "....jkkkkj",
                    "....jkkkkj",
                    "....jkkkkj",
                    "....jkkkkj",
                ),
                listOf(
                    "..........",
                    "....jjjjjj",
                    "....jkkkkj",
                    "....jekekj",
                    "....jkkkkj",
                    "....jkkkkj",
                    "....jkkkkj",
                    "....jkkkkj",
                ),
                listOf(
                    "..........",
                    "....jjjjjj",
                    "....jLLLkj",
                    "....jeLekj",
                    "....jLLLkj",
                    "....jlLlkj",
                    "....jlLlkj",
                    "....jLkLkj",
                ),
                listOf(
                    "..........",
                    "...kjjjjjj",
                    "..kLLLkkkj",
                    "..keLekkkj",
                    "..kLLLLkkj",
                    "...kjlLlkj",
                    "....jlLlkj",
                    "....jLkLkj",
                ),
                listOf(
                    "kLk.......",
                    "kLkkjjjjjj",
                    "kLkLLLkkkj",
                    "kLkeLekkkj",
                    ".kLLLLLkkj",
                    "..kkjlLlkj",
                    "....jlLlkj",
                    "....jLkLkj",
                ),
                listOf(
                    "..........",
                    "k..kjjjjjj",
                    "LkkLLLkkkj",
                    "kLkeLekkkj",
                    ".kLLLLLkkj",
                    "..kkjlLlkj",
                    "....jlLlkj",
                    "....jLkLkj",
                ),
            )

        /** The caravan: its colours, how far hazed and how dark; how many camels, how far apart, how slow. */
        const val CAMEL_HAZE = 0.3f
        const val CAMEL_VALUE = 0.55f
        const val CAMEL_LIT_VALUE = 0.75f
        const val ROBE = 0xFFB04A3CL
        const val LOAD = 0xFFD8CCB0L
        const val CAMEL_SINK = 1
        const val CAMELS = 4
        const val CAMEL_GAP = 11
        const val CAMEL_SLOW = 3
        const val CAMEL_STRIDE = 6L

        /** A camel walking to the left: ridden or laden, then its legs in two strides. */
        val CAMEL_RIDDEN =
            listOf(
                "......rr..",
                ".....rrr..",
                "cc...rrC..",
                ".c..CCCCc.",
                ".c.CCcccc.",
                ".ccccccccc",
                "..cccccccc",
            )
        val CAMEL_LADEN =
            listOf(
                "..........",
                "..........",
                "cc....ww..",
                ".c..cwwwc.",
                ".c.CCcccc.",
                ".ccccccccc",
                "..cccccccc",
            )
        val CAMEL_STRIDE_OPEN = listOf("..c.c..c.c", "..c.c..c.c")
        val CAMEL_STRIDE_SHUT = listOf("...cc..cc.", "...cc..cc.")

        /** The layers: the far land with the pyramids, the far row, the middle row, the near sand. */
        const val FAR_LAYER = 0
        const val BACK_LAYER = 1
        const val NEAR_LAYER = 3
    }
}

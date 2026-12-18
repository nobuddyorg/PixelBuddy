package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deep space (#314), as a space shooter's backdrop has it: no ground, only the sky turning into space. Low on the right
 * a big ringed planet, lit from the upper left: a lit side and a side in shadow, a few soft bands of cloud and a dark
 * storm spot on it; its tilted ring passes behind it at the back and in front of it at the front, the planet's shadow
 * falls on the ring behind it and the ring's shadow lies across the planet. Over the sky a soft haze of nebula, tinted
 * by the hour, and three layers of stars: the far ones many and dim, the near ones few and a little brighter, one of
 * them warm at dusk and at night; they thin out upwards, where the list is. Lower down space deepens into a dark,
 * dithered band of dust that fills the quiet bottom. A few small lumpy asteroids lit from the same side, the far ones
 * behind the planet, the near ones in front of it. By day all of it is pale and faint, the planet hazed into the sky
 * and the stars gone; at night it has the most stars. Our own drawing: no game's planet, ship or art.
 *
 * - Still: one picture.
 * - Calm: the middle and near stars drift to the left, the near ones faster; a few stars twinkle; the planet turns
 *   slowly, its bands and spot moving across its face, round and round; the asteroids drift, the near ones faster.
 * - Lively: the far stars drift too, slowest; now and then a small saucer crosses above the planet, its beacon
 *   blinking, and now and then a shooting star streaks down.
 *
 * Every picture is drawn once at construction but the planet's turning looks, drawn once it is [prepare]d for motion
 * or else the first time they show; a frame only places them.
 */
internal class Space(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    private val width = area.width
    private val height = area.height

    // ---- Rows and sizes ----

    /** The first row of the quiet bottom: only the still band of dust, for the app list. */
    val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The first row the world may use: just below the middle of the screen. */
    val top: Int = height / 2 + 1

    /** The rows from [top] down to the quiet bottom. */
    private val room: Int = max(1, quiet - top)

    /** The scene keeps to [MAX_SCENE] columns in the middle of a wide screen; the stars and the dust go on. */
    private val sceneWide = min(width, MAX_SCENE)
    private val sceneLeft = (width - sceneWide) / 2

    /** The column [at] (0 to 1) across the scene, and the row [at] (0 to 1) down the room. */
    private fun across(at: Float): Int = sceneLeft + (at * sceneWide).roundToInt()

    private fun down(at: Float): Int = top + (at * room).roundToInt()

    /** The smallest previews get the planet, the dust and the stars only. */
    private val tiny = sceneWide < TINY_WIDTH || room < TINY_ROOM

    // ---- Colours ----

    /** The light of the hour: the warm light of dusk or dawn; a day's, all of it pale. */
    private val dusk = tones.warm && !tones.dark
    private val day = !tones.night

    /** The hour's own tones of the planet, its ring, the dust, the nebula and the rocks. */
    private val hour: LongArray =
        when {
            tones.dark -> NIGHT_TONES
            dusk -> DUSK_TONES
            else -> DAY_TONES
        }

    /** The 4 × 4 ordered dithering's threshold at [x], [y], -0.5 to 0.5; 0 without dithering. */
    private fun threshold(
        x: Int,
        y: Int,
    ): Float = if (tones.dithering) (BAYER[y and 3][x and 3] + 0.5f) / BAYER_CELLS - 0.5f else 0f

    /** Where row [y] lies down the sky's gradient, 0 to 1. */
    private fun at(y: Int): Float = ((y + 0.25f) / (height - 0.5f)).coerceIn(0f, 1f)

    /**
     * Over the sky at [at]: [veil] of the deep dust, and [share] of the light [light] over that, as bright as text
     * allows. Both lie over the sky as veils do, so the sky's colour shows through them.
     */
    private fun over(
        at: Float,
        veil: Float,
        light: Long,
        share: Float,
    ): Int {
        val amount = 1 - (1 - veil) * (1 - share)
        if (amount <= 0f) return tones.glow(BLACK, at, 0f)
        val deep = Color(hour[DEEP])
        val lit = Color(light)
        val d = veil * (1 - share) / amount
        val l = share / amount
        val mixed = Color(deep.red * d + lit.red * l, deep.green * d + lit.green * l, deep.blue * d + lit.blue * l)
        return tones.glow(mixed.toArgb().toLong() and ARGB, at, amount)
    }

    /** How far a shade lies from its light: by day half as far, so the scene is pale and soft. */
    private val contrast = if (day) DAY_CONTRAST else 1f

    /** [argb] darkened to [value] of its light, by day less so. */
    private fun valued(
        argb: Int,
        value: Float,
    ): Int {
        val c = Color(argb)
        val v = 1 - (1 - value) * contrast
        return Color(c.red * v, c.green * v, c.blue * v).toArgb()
    }

    private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    /** How thick the dust is at most over the sky, and the nebula's light. */
    private val dustMost = hour[DUST_MOST] / PERCENT
    private val nebulaMost = hour[NEBULA_MOST] / PERCENT

    // ---- Noise ----

    /** Smooth noise over the area, 0 to 1, from a lattice [cell] pixels apart. */
    private inner class Noise(
        private val cell: Float,
        seed: Long,
    ) {
        private val cols = (width / cell).toInt() + 3
        private val rows = (height / cell).toInt() + 3
        private val values = FloatArray(cols * rows) { hash(NOISE, seed, it.toLong()) / NOISE.toFloat() }

        operator fun get(
            x: Float,
            y: Float,
        ): Float {
            val gx = (x / cell).coerceIn(0f, cols - 2f)
            val gy = (y / cell).coerceIn(0f, rows - 2f)
            val ix = min(cols - 2, floor(gx).toInt())
            val iy = min(rows - 2, floor(gy).toInt())
            val fx = smooth(gx - ix)
            val fy = smooth(gy - iy)
            val i = iy * cols + ix
            val a = values[i] + (values[i + 1] - values[i]) * fx
            val b = values[i + cols] + (values[i + cols + 1] - values[i + cols]) * fx
            return a + (b - a) * fy
        }
    }

    // ---- The dust and the nebula ----

    private val dustFrom = down(DUST_FROM)

    /** The row the dust starts from in each column: its upper edge rolls slowly. */
    private val dustEdge =
        Noise(DUST_CELL, DUST_SEED).let { noise ->
            FloatArray(width) { x -> dustFrom + (noise[x.toFloat(), 0f] - 0.5f) * room * DUST_ROLL }
        }

    /** How much of the deep dust lies over the sky at [x], [y], 0 to 1 of its most. */
    private fun dust(
        x: Int,
        y: Int,
    ): Float {
        val from = dustEdge[x]
        return smooth((y - from) / max(1f, height - from) * DUST_RAMP)
    }

    /** The dust's mean in row [y], for what lies over it. */
    private fun dustRow(y: Int): Float = smooth((y - dustFrom).toFloat() / max(1, height - dustFrom) * DUST_RAMP)

    private val nebulaNoise = listOf(Noise(NEBULA_CELL, NEBULA_SEED), Noise(NEBULA_CELL / 2, NEBULA_SEED + 1))
    private val nebulaFine = Noise(NEBULA_CELL / NEBULA_FINE_CELL, NEBULA_SEED + 2)

    /**
     * How thick the nebula is at [x], [y], 0 to 1: a soft cloud along a band rising from the left of the scene to its
     * right, above the planet, thin at the top of the room.
     */
    private fun nebula(
        x: Int,
        y: Int,
    ): Float {
        val t = (y - top).toFloat() / room
        val along = ((x - sceneLeft).toFloat() / sceneWide).coerceIn(-NEBULA_OUT, 1 + NEBULA_OUT)
        val middle = NEBULA_LEFT + (NEBULA_RIGHT - NEBULA_LEFT) * along
        val off = (t - middle) / NEBULA_THICK
        val fade = smooth(t / NEBULA_FADE)
        val band = exp(-off * off) * fade
        // The cloud is no thicker than 1: too far off the band's middle none shows.
        if (band <= NEBULA_LOW) return 0f
        val fx = x.toFloat()
        val fy = y.toFloat()
        val cloud =
            NEBULA_BIG * nebulaNoise[0][fx, fy] + NEBULA_MID * nebulaNoise[1][fx, fy] +
                NEBULA_SMALL * nebulaFine[fx, fy]
        return smooth((cloud * band - NEBULA_LOW) / (NEBULA_HIGH - NEBULA_LOW))
    }

    /**
     * The far backdrop, the whole height of the area: the nebula's haze and, low down, the deep dust over the sky,
     * each in a few levels dithered into each other and into the sky, so the sky shows through. Clear where neither
     * lies. The nebula keeps out of the quiet bottom; the dust fills it.
     */
    val backdrop: Picture = drawBackdrop()

    private fun drawBackdrop(): Picture =
        Picture(width, height).also { out ->
            val levels = if (tones.dithering) DUST_LEVELS else SMOOTH_LEVELS
            val nebulaLevels = if (tones.dithering) NEBULA_LEVELS else SMOOTH_LEVELS
            val bands = SKY_BANDS - 1
            val places = if (tones.dithering) SKY_BANDS else height
            val colors = IntArray(places * (levels + 1) * (nebulaLevels + 1))
            for (y in top until height) {
                for (x in 0 until width) {
                    val thr = threshold(x, y)
                    val d = level(dust(x, y), levels, thr)
                    val n = if (y >= quiet) 0 else level(nebula(x, y), nebulaLevels, thr)
                    if (d == 0 && n == 0) continue
                    // With dithering, the sky's bands under it dithered as the sky has them.
                    val place = if (tones.dithering) Dither.bandIndex(at(y) * bands, thr, SKY_BANDS) else y
                    val key = (place * (levels + 1) + d) * (nebulaLevels + 1) + n
                    if (colors[key] == 0) {
                        val sky = if (tones.dithering) place.toFloat() / bands else at(y)
                        colors[key] = over(sky, dustMost * d / levels, hour[NEBULA], nebulaMost * n / nebulaLevels)
                    }
                    out[x, y] = colors[key]
                }
            }
        }

    /** [value] (0 to 1) as one of [levels] levels above none, pushed up or down by the dither [threshold]. */
    private fun level(
        value: Float,
        levels: Int,
        threshold: Float,
    ): Int = (value * levels + threshold).roundToInt().coerceIn(0, levels)

    // ---- The stars ----

    /** The rows the stars keep to: from the top of the room down to just over the quiet bottom. */
    private val starTop = top
    private val starRows = max(1, quiet - 1 - starTop)

    /** Where row [y]'s stars lie for their colour: the sky's band there and the dust's level, so they take few. */
    private fun starPlace(y: Int): Int =
        (at(y) * (SKY_BANDS - 1)).roundToInt() * (DUST_LEVELS + 1) + (dustRow(y) * DUST_LEVELS).roundToInt()

    /**
     * A star's colour in row [y], [share] of starlight over the sky's band and the dust's level there; 0 if it
     * wouldn't show.
     */
    private fun starColor(
        y: Int,
        share: Float,
    ): Int {
        val place = starPlace(y)
        val sky = place / (DUST_LEVELS + 1) / (SKY_BANDS - 1f)
        val veil = dustMost * (place % (DUST_LEVELS + 1)) / DUST_LEVELS
        val back = over(sky, veil, BLACK, 0f)
        val star = over(sky, veil, STARLIGHT, share)
        return if (Color(star).luminance() > Color(back).luminance() + STAR_CONTRAST) star else 0
    }

    /**
     * A layer of [count] stars of [share] light, where they show: more of them lower down, few near the top of the
     * room. As high as [starRows], its top on [starTop]; none where [kept] has a star of its own.
     */
    private fun stars(
        count: Int,
        share: Float,
        seed: Long,
        kept: List<Pair<Int, Int>> = emptyList(),
    ): Picture {
        val out = Picture(width, starRows)
        val colors = HashMap<Int, Int>()
        var made = 0
        var tries = 0L
        while (made < count && tries < count * TRIES) {
            val i = tries++
            val x = hash(width, seed, i, 1)
            val y = hash(starRows, seed, i, 2)
            // Thinner upwards: few stars near the top of the room, where the list's text is.
            val t = y.toFloat() / starRows
            if (hash(NOISE, seed, i, 3) / NOISE.toFloat() > STAR_THIN + (1 - STAR_THIN) * t) continue
            made++
            if (out[x, y] != 0 || kept.any { (kx, ky) -> abs(kx - x) <= 1 && abs(ky - starTop - y) <= 1 }) continue
            val color = colors.getOrPut(starPlace(y + starTop)) { starColor(y + starTop, share) }
            if (color != 0) out[x, y] = color
        }
        return out
    }

    private fun abs(value: Int): Int = if (value < 0) -value else value

    /** How many stars a layer has on this screen: [perThousand] of every thousand pixels, fewer by day and at dusk. */
    private fun starCount(perThousand: Float): Int {
        val share =
            when {
                day -> DAY_STARS
                dusk -> DUSK_STARS
                else -> 1f
            }
        return (width * starRows * perThousand / THOUSAND * share).roundToInt()
    }

    /** The near stars that twinkle: their column and row, where they show. */
    val twinkles: List<Pair<Int, Int>> =
        if (tiny) {
            emptyList()
        } else {
            List(TWINKLES) { i ->
                val x = hash(width, TWINKLE_SEED, i.toLong())
                val down = TWINKLE_FROM + TWINKLE_SPREAD * hash(NOISE, TWINKLE_SEED, i + TWINKLES.toLong()) / NOISE
                x to starTop + (starRows * down).roundToInt()
            }.filter { (_, y) -> starColor(y, NEAR_SHARE) != 0 }
        }

    /** The warm star, lit at dusk and at night: its column and row. */
    val warmStar: Pair<Int, Int> = across(WARM_AT) to starTop + (starRows * WARM_DOWN).roundToInt()

    /** The far stars, many and dim; they drift only while lively. */
    val farStars: Picture = stars(starCount(FAR_STARS), FAR_SHARE, FAR_SEED)

    /** The middle stars. */
    val midStars: Picture = stars(starCount(MID_STARS), MID_SHARE, MID_SEED)

    /** The near stars, few and a little brighter; the warm one among them at dusk and at night, lit like a lamp. */
    val nearStars: Picture =
        stars(starCount(NEAR_STARS), NEAR_SHARE, NEAR_SEED, twinkles + warmStar).also { out ->
            if (!day) out[warmStar.first, warmStar.second - starTop] = tones.lamp(WARM_LIGHT, WARM_LIGHT)
        }

    /** Each twinkling star's looks: dim, as it stands, and sparkling, a small cross of light round it. */
    val twinkleLooks: List<List<Picture>> =
        twinkles.map { (_, y) ->
            val star = starColor(y, NEAR_SHARE)
            val dim = starColor(y, MID_SHARE).takeIf { it != 0 } ?: star
            val arm = starColor(y, FAR_SHARE).takeIf { it != 0 } ?: dim
            listOf(
                Picture(1, 1).also { it.pixels.fill(dim) },
                Picture(1, 1).also { it.pixels.fill(star) },
                picture(mapOf('s' to star, 'a' to arm), ".a.", "asa", ".a."),
            )
        }

    // ---- The planet ----

    /** The planet's radius, and its middle: low on the right of the scene. */
    val radius: Int = max(MIN_RADIUS, min(room * PLANET_SHARE, sceneWide * PLANET_WIDE).roundToInt())
    val planetX: Int = across(PLANET_AT)
    val planetY: Int = down(PLANET_DOWN)

    private val r = radius + EDGE

    /** The ring's plane: its normal, towards us and up; the ring's long axis across the screen; the third way. */
    private val normal = floatArrayOf(cos(TILT) * sin(ROLL), -cos(TILT) * cos(ROLL), sin(TILT))
    private val axis = floatArrayOf(cos(ROLL), sin(ROLL), 0f)
    private val side =
        floatArrayOf(-normal[2] * axis[1], normal[2] * axis[0], normal[0] * axis[1] - normal[1] * axis[0])

    /** Where the light comes from: the upper left, a little in front. */
    private val light =
        run {
            val l = sqrt(LIGHT_X * LIGHT_X + LIGHT_Y * LIGHT_Y + LIGHT_Z * LIGHT_Z)
            floatArrayOf(LIGHT_X / l, LIGHT_Y / l, LIGHT_Z / l)
        }

    /** How far the ring reaches either way of the planet's middle, and up and down; the box round it all. */
    private val reachX = ceil(r * RING_TO).toInt() + 1
    private val reachY =
        max(radius + 1, ceil(r * RING_TO * sqrt(sin(ROLL) * sin(ROLL) + sin(TILT) * sin(TILT))).toInt() + 1)
    private val boxLeft = planetX - reachX
    private val boxTop = planetY - reachY
    private val boxWide = 2 * reachX + 1
    private val boxTall = 2 * reachY + 1

    /** Each pixel in the box: nothing, the planet or the ring; the planet's light there, or the ring's tone. */
    private val kinds = IntArray(boxWide * boxTall)
    private val lights = IntArray(boxWide * boxTall)

    /** A planet pixel's latitude (radians, from the ring's plane) and its longitude, in [LONGITUDES]. */
    private val latitudes = FloatArray(boxWide * boxTall)
    private val longitudes = IntArray(boxWide * boxTall)

    /** The ring's zone [distance] (in radii) from the planet's middle: none, the main ring or the outer one. */
    private fun ringZone(distance: Float): Int =
        when {
            distance < RING_MAIN || distance >= RING_TO -> NONE
            distance < RING_GAP -> MAIN
            distance < RING_OUTER -> NONE
            else -> OUTER
        }

    init {
        trace()
    }

    /**
     * Follows the line of sight through each pixel of the box: whether it meets the ring, beside the planet or in front
     * of it, or the planet; on the ring, whether it lies in the planet's shadow; on the planet, its light, the ring's
     * shadow across it included, and where on the planet the pixel lies.
     */
    private fun trace() {
        val l = light
        val towards = normal[0] * l[0] + normal[1] * l[1] + normal[2] * l[2]
        for (k in kinds.indices) {
            val x = boxLeft + k % boxWide
            val y = boxTop + k / boxWide
            val dx = (x - planetX).toFloat()
            val dy = (y - planetY).toFloat()
            val flat = dx * dx + dy * dy
            val disc = flat <= r * r
            val z = if (disc) sqrt(r * r - flat) else 0f
            // Where the line of sight meets the ring's plane, and how far from the middle that is.
            val ringZ = -(normal[0] * dx + normal[1] * dy) / normal[2]
            val zone = ringZone(sqrt(flat + ringZ * ringZ) / r)
            if (zone != NONE && (!disc || ringZ > z)) {
                // In the planet's shadow where the line to the light runs through the planet.
                val along = -(dx * l[0] + dy * l[1] + ringZ * l[2])
                val shade = along > 0 && flat + ringZ * ringZ - along * along < r * r
                kinds[k] = RING
                lights[k] = zone * 2 + if (shade) 1 else 0
            } else if (disc) {
                val nx = dx / r
                val ny = dy / r
                val nz = z / r
                var lit = (nx * l[0] + ny * l[1] + nz * l[2]) * (LIMB + (1 - LIMB) * nz)
                // In the ring's shadow where the line to the light runs through the ring.
                val t = -(normal[0] * dx + normal[1] * dy + normal[2] * z) / towards
                if (t > 0) {
                    val sx = dx + t * l[0]
                    val sy = dy + t * l[1]
                    val sz = z + t * l[2]
                    val shadow = ringZone(sqrt(sx * sx + sy * sy + sz * sz) / r)
                    if (shadow == MAIN || shadow == OUTER) lit -= RING_SHADOW
                }
                kinds[k] = DISC
                lights[k] =
                    Dither.bandIndex(
                        (lit - DARK_LIGHT) / (FULL_LIGHT - DARK_LIGHT) * (LEVELS - 1),
                        threshold(x, y),
                        LEVELS,
                    )
                latitudes[k] = asin((nx * normal[0] + ny * normal[1] + nz * normal[2]).coerceIn(-1f, 1f))
                val u = nx * axis[0] + ny * axis[1]
                val w = nx * side[0] + ny * side[1] + nz * side[2]
                longitudes[k] = ((atan2(w, u) / (2 * PI.toFloat()) + 1f) * LONGITUDES).toInt() % LONGITUDES
            }
        }
    }

    /** How the bands' edges wave round the planet, and how far each longitude is from the spot, in its widths. */
    private val waves =
        FloatArray(LONGITUDES) {
            val a = 2 * PI.toFloat() * it / LONGITUDES
            WAVE * sin(a * WAVES) + WAVE_SMALL * sin(a * WAVES_SMALL + WAVE_SEED)
        }
    private val spotAcross =
        FloatArray(LONGITUDES) {
            val d = ((it - SPOT_LONGITUDE + LONGITUDES * 3 / 2) % LONGITUDES - LONGITUDES / 2).toFloat()
            d / LONGITUDES * 2 * PI.toFloat() / SPOT_WIDE
        }

    /** The surface at the box's pixel [k] with the planet turned by [turn] longitudes: a zone, a belt or the spot. */
    private fun surface(
        k: Int,
        turn: Int,
    ): Int {
        val lat = latitudes[k]
        val lon = (longitudes[k] + turn) % LONGITUDES
        val wave = waves[lon]
        val sx = spotAcross[lon]
        val sy = (lat - SPOT_LATITUDE) / SPOT_TALL
        if (sx * sx + sy * sy < 1f) return SPOT
        var belt = (lat - POLE - wave) / BELT_EDGE
        for (i in BELTS.indices step 2) {
            belt =
                max(belt, min(lat - BELTS[i] - wave, BELTS[i + 1] + wave - lat) / BELT_EDGE)
        }
        val edge = threshold(boxLeft + k % boxWide, boxTop + k / boxWide)
        return if ((belt * 0.5f + 0.5f).coerceIn(0f, 1f) + edge > 0.5f) BELT else ZONE
    }

    /** Where down the screen the planet lies, for the sky behind it. */
    private val planetAt = at(planetY)

    /** How much of the planet is its own colour, the rest the sky's: by day it is hazed into the sky, pale. */
    private val planetShare = hour[PLANET_SHARE_OF] / PERCENT

    /** The planet's night side: dark against the sky. */
    private val nightSide = tones.glow(hour[NIGHT_SIDE], planetAt, planetShare)

    /** The planet's colours: for its zones, belts and spot, from its night side through shadow to fully lit. */
    val planetTones: List<IntArray> =
        listOf(ZONE_TONE, BELT_TONE, SPOT_TONE).mapIndexed { index, tone ->
            val lit = tones.glow(hour[tone], planetAt, planetShare)
            IntArray(LEVELS) { level ->
                if (level == 0) nightSide else valued(lit, SURFACE_VALUES[index] * LEVEL_VALUES[level])
            }
        }

    /**
     * The ring's colours, by its zone (none, the main ring, the outer one), each lit and in the planet's shadow, which
     * takes after the planet's night side.
     */
    val ringTones: IntArray =
        run {
            val lit = tones.glow(hour[RING_TONE], planetAt, planetShare)
            IntArray(OUTER * 2 + 2) { i ->
                val tone = valued(lit, if (i / 2 == OUTER) OUTER_VALUE else 1f)
                if (i % 2 == 0) tone else SkySprites.mix(Color(tone), Color(nightSide), RING_IN_SHADOW).toArgb()
            }
        }

    /** The planet or its ring at the box's pixel [k], turned by [turn]. */
    private fun planetPixel(
        k: Int,
        turn: Int,
    ): Int =
        when (kinds[k]) {
            RING -> ringTones[lights[k]]
            DISC -> planetTones[surface(k, turn)][lights[k]]
            else -> 0
        }

    /** The planet with its ring, the whole height of the area, as it stands. */
    val planetLand: Picture = drawPlanet()

    private fun drawPlanet(): Picture =
        Picture(width, height).also { out ->
            for (k in kinds.indices) {
                val y = boxTop + k / boxWide
                if (y in top until quiet) out[boxLeft + k % boxWide, y] = planetPixel(k, 0)
            }
        }

    /** The planet's face where it turns: its pixels in the light, not behind the ring, over the quiet bottom. */
    private val turning: List<Int> = turningPixels()

    private fun turningPixels(): List<Int> =
        kinds.indices.filter { k ->
            val x = boxLeft + k % boxWide
            val y = boxTop + k / boxWide
            kinds[k] == DISC && lights[k] > 0 && y in top until quiet && x in 0 until width
        }

    /** The box round the planet's turning face: its left column, top row, width and height. */
    private val faceLeft = turning.minOfOrNull { boxLeft + it % boxWide } ?: planetX
    private val faceTop = turning.minOfOrNull { boxTop + it / boxWide } ?: planetY
    private val faceWide = (turning.maxOfOrNull { boxLeft + it % boxWide } ?: planetX) - faceLeft + 1
    private val faceTall = (turning.maxOfOrNull { boxTop + it / boxWide } ?: planetY) - faceTop + 1

    /** Where the planet's turning looks lie: their left column and top row. */
    val faceAt: Pair<Int, Int> get() = faceLeft to faceTop

    /**
     * The planet's face as it turns, one turn of it: its bands' waves and its spot a little further on each look, the
     * last leading into the first, so it comes round without a seam. Only its pixels in the light: the night side, the
     * ring and the sky stay as the planet stands. Drawn the first time asked.
     */
    val faceLooks: List<Picture> by lazy {
        if (turning.isEmpty()) return@lazy emptyList()
        List(FACE_LOOKS) { look ->
            val turn = look * LONGITUDES / FACE_LOOKS
            Picture(faceWide, faceTall).also { out ->
                turning.forEach { k ->
                    out[boxLeft + k % boxWide - faceLeft, boxTop + k / boxWide - faceTop] = planetPixel(k, turn)
                }
            }
        }
    }

    override fun prepare(motion: BackdropMotion) {
        if (motion != BackdropMotion.Still) faceLooks
    }

    // ---- The asteroids ----

    /**
     * A lumpy rock [size] pixels across, lit from the upper left like the planet: its lit edge, its body, its side in
     * shadow and its dark edge there; hazed into the sky at row [y] by [haze] and darkened to [value]. A crater on a
     * big one.
     */
    private fun rock(
        size: Int,
        seed: Long,
        y: Int,
        haze: Float,
        value: Float,
    ): Picture {
        val lit = valued(tones.glow(hour[ROCK], at(y), (1 - haze) * planetShare), value)
        val colors = ROCK_VALUES.map { valued(lit, it) }
        val out = Picture(size + 2, size + 2)
        val middle = out.width / 2f
        val half = size / 2f
        val phases = FloatArray(LUMPS.size) { hash(NOISE, seed, it.toLong()) / NOISE.toFloat() * 2 * PI.toFloat() }
        val inside = { px: Int, py: Int ->
            val dx = px + 0.5f - middle
            val dy = py + 0.5f - middle
            val a = atan2(dy, dx)
            var reach = 1f
            LUMPS.forEachIndexed { i, (turns, depth) -> reach += depth * sin(turns * a + phases[i]) }
            dx * dx + dy * dy <= half * half * reach * reach
        }
        for (py in 0 until out.height) {
            for (px in 0 until out.width) {
                if (!inside(px, py)) continue
                val dx = (px + 0.5f - middle) / half
                val dy = (py + 0.5f - middle) / half
                val dz = sqrt(max(0f, 1 - dx * dx - dy * dy))
                val shine = dx * light[0] + dy * light[1] + dz * light[2]
                out[px, py] =
                    when {
                        // The edge away from the light dark, the edge towards it catching the light.
                        !inside(px + 1, py) || !inside(px, py + 1) -> {
                            if (shine < ROCK_RIM) colors[DARK_EDGE] else colors[BODY]
                        }

                        !inside(px - 1, py) || !inside(px, py - 1) -> {
                            if (shine > 0f) colors[LIT] else colors[BODY]
                        }

                        shine > ROCK_LIT -> {
                            colors[LIT]
                        }

                        shine > ROCK_SHADE -> {
                            colors[BODY]
                        }

                        else -> {
                            colors[SHADE]
                        }
                    }
            }
        }
        // A crater on a big one: a dark dip with its lower rim lit.
        if (size >= CRATER_SIZE) {
            val cx = middle.toInt() + hash(3, seed, 7) - 1
            val cy = middle.toInt() + hash(2, seed, 8) - 1
            if (out[cx, cy] != 0 && out[cx + 1, cy + 1] != 0) {
                out[cx, cy] = colors[SHADE]
                out[cx + 1, cy + 1] = colors[LIT]
            }
        }
        return out
    }

    /** An asteroid: its look, its row, where it stands still, how many steps it takes a pixel, and if it is near. */
    private class Rock(
        val look: Picture,
        val y: Int,
        val x: Int,
        val slow: Int,
        val near: Boolean,
    )

    private val rocks: List<Rock> =
        if (tiny) {
            emptyList()
        } else {
            val scale = (room / FULL_ROOM).coerceIn(MIN_SCALE, 1f)
            ROCKS.mapIndexed { i, spot ->
                val size = max(MIN_ROCK, (spot.size * scale).roundToInt())
                val y = min(down(spot.down), quiet - size - 2)
                Rock(rock(size, ROCK_SEED + i, y, spot.haze, spot.value), y, across(spot.at), spot.slow, spot.near)
            }
        }

    /** The asteroids' looks, the near ones first. */
    val rockLooks: List<Picture> get() = rocks.map { it.look }

    /** Whether each asteroid is near, in front of the planet; the far ones pass behind it. */
    val rocksNear: List<Boolean> get() = rocks.map { it.near }

    /** How many steps each asteroid takes to drift a pixel. */
    val rocksSlow: List<Int> get() = rocks.map { it.slow }

    /** Where [rock] is at [step]: drifting left round the width and a little past it, so it comes in from the right. */
    private fun rockX(
        rock: Rock,
        step: Long,
        motion: BackdropMotion,
    ): Int {
        if (motion == BackdropMotion.Still) return rock.x
        val span = width + rock.look.width
        return (((rock.x + rock.look.width - step / rock.slow) % span + span) % span).toInt() - rock.look.width
    }

    // ---- The saucer and the shooting stars ----

    /** The row the saucer crosses along: above the planet and its ring. */
    val saucerY: Int = down(SAUCER_DOWN)

    /** The saucer's two looks: its beacon lit, and dark. Small and muted, in the sky's haze. */
    val saucerLooks: List<Picture> =
        if (tiny) {
            emptyList()
        } else {
            val at = at(saucerY)
            val hull = tones.glow(SAUCER_HULL, at, SAUCER_SHARE)
            val dome = tones.glow(SAUCER_DOME, at, SAUCER_SHARE)
            val glass = valued(dome, SAUCER_GLASS)
            val beacon = SkySprites.textSafe(Color(SAUCER_BEACON)).toArgb()
            listOf(beacon, glass).map { lamp ->
                picture(
                    mapOf(
                        'b' to lamp,
                        'g' to dome,
                        'd' to glass,
                        'l' to hull,
                        'h' to valued(hull, SAUCER_BODY),
                        'u' to valued(hull, SAUCER_UNDER),
                    ),
                    ".....b.....",
                    "....gdd....",
                    "..lllhhhh..",
                    "lhhhhhhhhhu",
                    "..uuuuuuu..",
                )
            }
        }

    /** A shooting star as it streaks down to the left: flaring up, whole with its tail, fading, nearly gone. */
    val shootLooks: List<Picture> =
        if (tiny || day) {
            emptyList()
        } else {
            val y = down(SHOOT_DOWN)
            val colors =
                listOf(SHOOT_HEAD, SHOOT_TAIL, SHOOT_TAIL * 2 / 3, SHOOT_TAIL / 3).map {
                    starColor(y, it).takeIf { c -> c != 0 } ?: starColor(y, NEAR_SHARE)
                }
            val streak = { from: Int, to: Int ->
                // The head at the lower left, the tail up to the right of it, two columns a row.
                Picture(SHOOT_LONG * 2, SHOOT_LONG).also { out ->
                    for (k in from until to) {
                        val color = colors[min(colors.size - 1, k * colors.size / SHOOT_LONG)]
                        out[k * 2, SHOOT_LONG - 1 - k] = color
                        out[k * 2 + 1, SHOOT_LONG - 1 - k] = color
                    }
                }
            }
            listOf(streak(0, 2), streak(0, SHOOT_LONG), streak(2, SHOOT_LONG), streak(SHOOT_LONG / 2, SHOOT_LONG))
        }

    // ---- The layers ----

    override val layers: List<BackdropLayer>

    init {
        val (backTop, back) = backdrop.cropped()
        val (planetTop, planet) = planetLand.cropped()
        layers =
            listOf(
                BackdropLayer(backTop, back),
                BackdropLayer(starTop, farStars, FAR_DRIFT),
                BackdropLayer(planetTop, planet),
            )
    }

    // ---- What moves ----

    /** How far a layer drifting a pixel every [drift] steps has come at [step], as the far layers drift. */
    private fun shift(
        step: Long,
        drift: Int,
    ): Int = (width - (step / drift % width).toInt()) % width

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            val nearShift = if (calm) shift(step, NEAR_DRIFT) else 0
            drifting(midStars, if (calm) shift(step, MID_DRIFT) else 0)
            drifting(nearStars, nearShift)
            twinkles.forEachIndexed { i, (x, y) ->
                val picture = twinkleLooks[i][if (calm) twinkle(step, i) else STEADY]
                val off = picture.width / 2
                add(PlacedPicture(picture, (x + nearShift) % width - off, y - off, STAR_LAYER))
            }
            if (lively) shootingStar(step)
            rocks.filter { !it.near }.asReversed().forEach {
                add(PlacedPicture(it.look, rockX(it, step, motion), it.y, STAR_LAYER))
            }
            if (calm && faceLooks.isNotEmpty()) {
                add(
                    PlacedPicture(
                        faceLooks[((step / FACE_STEPS) % FACE_LOOKS).toInt()],
                        faceLeft,
                        faceTop,
                        PLANET_LAYER,
                    ),
                )
            }
            rocks.filter { it.near }.asReversed().forEach {
                add(PlacedPicture(it.look, rockX(it, step, motion), it.y, PLANET_LAYER))
            }
            if (lively) saucer(step)
        }

    /** A layer of stars drifted [shift] pixels, round the width. */
    private fun MutableList<PlacedPicture>.drifting(
        stars: Picture,
        shift: Int,
    ) {
        add(PlacedPicture(stars, shift, starTop, STAR_LAYER))
        if (shift != 0) add(PlacedPicture(stars, shift - width, starTop, STAR_LAYER))
    }

    /** Twinkling star [i]'s look at [step]: mostly steady, now and then dim or sparkling for a moment. */
    private fun twinkle(
        step: Long,
        i: Int,
    ): Int =
        when (hash(TWINKLE_ODDS, step / TWINKLE_STEPS, i.toLong(), TWINKLE_SEED)) {
            0 -> DIM
            1 -> SPARKLE
            else -> STEADY
        }

    /**
     * Now and then, about every [SAUCER_PERIOD] steps, a small saucer crosses the screen above the planet, one way or
     * the other, bobbing gently, its beacon blinking.
     */
    private fun MutableList<PlacedPicture>.saucer(step: Long) {
        if (saucerLooks.isEmpty()) return
        val cycle = step / SAUCER_PERIOD
        val t = step - cycle * SAUCER_PERIOD - hash(SAUCER_SPREAD, cycle, SAUCER_SEED)
        val wide = saucerLooks[0].width
        if (t < 0 || t >= (width + wide) * SAUCER_SLOW) return
        val along = (t / SAUCER_SLOW).toInt()
        val x = if (hash(2, cycle, SAUCER_SEED + 1) == 0) along - wide else width - along
        val bob = (sin(2 * PI * t / SAUCER_BOB) * BOB_REACH).roundToInt()
        val blink = if ((t / BLINK_STEPS) % BLINK_EVERY == 0L) 0 else 1
        add(PlacedPicture(saucerLooks[blink], x, saucerY + bob, PLANET_LAYER))
    }

    /** Now and then a shooting star streaks down to the left, high over the planet, flaring up and fading out. */
    private fun MutableList<PlacedPicture>.shootingStar(step: Long) {
        if (shootLooks.isEmpty()) return
        val cycle = step / SHOOT_PERIOD
        if (hash(SHOOT_ODDS, cycle, SHOOT_SEED) != 0) return
        val t = step - cycle * SHOOT_PERIOD - hash((SHOOT_PERIOD - SHOOT_LIFE).toInt(), cycle, SHOOT_SEED + 1)
        if (t !in 0 until SHOOT_LIFE) return
        val look =
            when {
                t < 1 -> 0
                t < SHOOT_LIFE - 2 -> 1
                t < SHOOT_LIFE - 1 -> 2
                else -> 3
            }
        val x = across(SHOOT_FROM) + hash(max(1, (sceneWide * SHOOT_SPREAD).toInt()), cycle, SHOOT_SEED + 2)
        val y = down(SHOOT_DOWN) + hash(max(1, (room * SHOOT_ROWS).toInt()), cycle, SHOOT_SEED + 3)
        add(
            PlacedPicture(
                shootLooks[look],
                x - (t * SHOOT_SPEED * 2).toInt(),
                y + (t * SHOOT_SPEED).toInt(),
                STAR_LAYER,
            ),
        )
    }

    /** Where an asteroid is: across the scene and down the room, how big, how hazy and light, how slow, if near. */
    private class RockSpot(
        val at: Float,
        val down: Float,
        val size: Int,
        val haze: Float,
        val value: Float,
        val slow: Int,
        val near: Boolean,
    )

    private companion object {
        const val QUIET_SHARE = 0.12f
        const val MIN_QUIET = 3
        const val NOISE = 1000
        const val BAYER_CELLS = 16f
        val BAYER = Dither.bayerMatrix(4)
        const val BLACK = 0xFF000000L
        const val ARGB = 0xFFFFFFFFL
        const val PERCENT = 100f
        const val DAY_CONTRAST = 0.5f
        const val THOUSAND = 1000f

        const val MAX_SCENE = 170
        const val TINY_WIDTH = 30
        const val TINY_ROOM = 20
        const val FULL_ROOM = 112f
        const val MIN_SCALE = 0.4f

        /**
         * The hour's tones: the planet's zones, belts and spot, its ring, its night side, the deep dust, the nebula's
         * light, the rocks; then, in percent, how much of its own colour the planet has, how thick the dust gets at
         * most and how much of the nebula's light it has at most.
         */
        const val ZONE_TONE = 0
        const val BELT_TONE = 1
        const val SPOT_TONE = 2
        const val RING_TONE = 3
        const val NIGHT_SIDE = 4
        const val DEEP = 5
        const val NEBULA = 6
        const val ROCK = 7
        const val PLANET_SHARE_OF = 8
        const val DUST_MOST = 9
        const val NEBULA_MOST = 10
        val DUSK_TONES =
            longArrayOf(
                0xFFF2CCA4,
                0xFFD89C84,
                0xFFB8706A,
                0xFFF0D6C0,
                0xFF2E2038,
                0xFF2A2430,
                0xFFD898B8,
                0xFFB09088,
                92,
                72,
                30,
            )
        val NIGHT_TONES =
            longArrayOf(
                0xFFCCD4EC,
                0xFFA2AAD2,
                0xFF8C88BE,
                0xFFD0D6EC,
                0xFF141830,
                0xFF080A1C,
                0xFF8C7CF0,
                0xFF9098B0,
                95,
                60,
                24,
            )
        val DAY_TONES =
            longArrayOf(
                0xFFE8EEF8,
                0xFFC8D2E6,
                0xFFB0B8D4,
                0xFFE4EAF6,
                0xFF1C2C54,
                0xFF142448,
                0xFFDCE6FF,
                0xFFA8B0C4,
                50,
                60,
                14,
            )

        /** The dust: where its edge lies down the room, how much it rolls and how fast it thickens; its levels. */
        const val DUST_FROM = 0.5f
        const val DUST_ROLL = 0.1f
        const val DUST_RAMP = 1.6f
        const val DUST_CELL = 24f
        const val DUST_SEED = 401L
        const val DUST_LEVELS = 6
        const val SMOOTH_LEVELS = 16
        const val SKY_BANDS = 12

        /** The nebula: its band's middle at the left and right of the scene, its thickness; its cloud's makeup. */
        const val NEBULA_LEFT = 0.5f
        const val NEBULA_RIGHT = 0.18f
        const val NEBULA_OUT = 0.2f
        const val NEBULA_THICK = 0.22f
        const val NEBULA_FADE = 0.18f
        const val NEBULA_CELL = 28f
        const val NEBULA_FINE_CELL = 5f
        const val NEBULA_SEED = 409L
        const val NEBULA_BIG = 0.6f
        const val NEBULA_MID = 0.3f
        const val NEBULA_SMALL = 0.1f
        const val NEBULA_LOW = 0.2f
        const val NEBULA_HIGH = 0.62f
        const val NEBULA_LEVELS = 3

        /** The stars: their light, how much of it each layer has, how many each has, how few at the top; drifts. */
        const val STARLIGHT = 0xFFF4F0FFL
        const val FAR_SHARE = 0.2f
        const val MID_SHARE = 0.32f
        const val NEAR_SHARE = 0.48f
        const val STAR_CONTRAST = 0.012f
        const val FAR_STARS = 9f
        const val MID_STARS = 3.2f
        const val NEAR_STARS = 1.2f
        const val DUSK_STARS = 0.75f
        const val DAY_STARS = 0.3f
        const val STAR_THIN = 0.2f
        const val TRIES = 4
        const val FAR_SEED = 421L
        const val MID_SEED = 431L
        const val NEAR_SEED = 433L
        const val FAR_DRIFT = 48
        const val MID_DRIFT = 28
        const val NEAR_DRIFT = 16

        /** The twinkling stars: how many, where down the stars' rows, how often they change and how rarely. */
        const val TWINKLES = 3
        const val TWINKLE_FROM = 0.06f
        const val TWINKLE_SPREAD = 0.24f
        const val TWINKLE_SEED = 439L
        const val TWINKLE_STEPS = 5
        const val TWINKLE_ODDS = 14
        const val DIM = 0
        const val STEADY = 1
        const val SPARKLE = 2

        /** The warm star: where it is, and its light. */
        const val WARM_AT = 0.16f
        const val WARM_DOWN = 0.12f
        const val WARM_LIGHT = 0xFFFFE27AL

        /** The planet: how big for the room and the scene, where it stands, its edge; its ring's tilt and roll. */
        const val PLANET_SHARE = 0.27f
        const val PLANET_WIDE = 0.21f
        const val MIN_RADIUS = 2
        const val PLANET_AT = 0.7f
        const val PLANET_DOWN = 0.66f
        const val EDGE = 0.45f
        val TILT = (21 * PI / 180).toFloat()
        val ROLL = (12 * PI / 180).toFloat()

        /** The light's way: from the upper left, a little in front. */
        const val LIGHT_X = -0.75f
        const val LIGHT_Y = -0.45f
        const val LIGHT_Z = 0.35f

        /** The ring's zones, in the planet's radii: the main ring, the gap, the outer ring. */
        const val RING_MAIN = 1.45f
        const val RING_GAP = 1.86f
        const val RING_OUTER = 1.95f
        const val RING_TO = 2.2f
        const val NONE = 0
        const val MAIN = 1
        const val OUTER = 2
        const val OUTER_VALUE = 0.82f
        const val RING_IN_SHADOW = 0.75f

        /** What a pixel round the planet is. */
        const val DISC = 1
        const val RING = 2

        /** The planet's light: its levels, the light at its night side's edge and full, its limb, the ring's shadow. */
        const val LEVELS = 4
        const val DARK_LIGHT = 0f
        const val FULL_LIGHT = 0.6f
        const val LIMB = 0.7f
        const val RING_SHADOW = 0.45f
        val LEVEL_VALUES = floatArrayOf(0f, 0.6f, 0.8f, 1f)

        /** The planet's surface: a zone, a belt, the spot, and how light each is. */
        const val ZONE = 0
        const val BELT = 1
        const val SPOT = 2
        val SURFACE_VALUES = floatArrayOf(0.92f, 0.8f, 0.68f)

        /** The belts' latitudes (radians, from and to), how their edges blur and wave, the polar hood; the spot. */
        val BELTS = floatArrayOf(-0.36f, -0.16f, 0.1f, 0.26f, 0.48f, 0.56f)
        const val POLE = 0.82f
        const val BELT_EDGE = 0.04f
        const val WAVE = 0.03f
        const val WAVES = 3
        const val WAVE_SMALL = 0.015f
        const val WAVES_SMALL = 7
        const val WAVE_SEED = 1.3f
        const val SPOT_LATITUDE = -0.27f
        const val SPOT_TALL = 0.07f
        const val SPOT_WIDE = 0.3f
        const val SPOT_LONGITUDE = 40

        /** The turning: the longitudes round the planet, its looks in a turn and how many steps each shows. */
        const val LONGITUDES = 360
        const val FACE_LOOKS = 120
        const val FACE_STEPS = 16L

        /** The rocks: their lumps (how many round, how deep), how they are lit, their tones; a crater; the smallest. */
        val LUMPS = listOf(2 to 0.16f, 3 to 0.12f, 5 to 0.07f)
        const val ROCK_LIT = 0.5f
        const val ROCK_SHADE = 0.05f
        const val ROCK_RIM = 0.3f
        val ROCK_VALUES = listOf(1f, 0.74f, 0.52f, 0.38f)
        const val LIT = 0
        const val BODY = 1
        const val SHADE = 2
        const val DARK_EDGE = 3
        const val CRATER_SIZE = 7
        const val MIN_ROCK = 3
        const val ROCK_SEED = 443L

        /** The asteroids, the near ones first, in front of the planet; the far ones behind it, smaller and dimmer. */
        val ROCKS =
            listOf(
                RockSpot(0.3f, 0.6f, 9, 0.1f, 1f, 7, true),
                RockSpot(0.85f, 0.9f, 7, 0.16f, 0.92f, 9, true),
                RockSpot(0.55f, 0.24f, 5, 0.35f, 0.82f, 13, false),
                RockSpot(0.12f, 0.42f, 4, 0.45f, 0.74f, 18, false),
            )

        /** The saucer: its row, its colours and how light each part is, how often it comes, how slow, its bob. */
        const val SAUCER_DOWN = 0.2f
        const val SAUCER_HULL = 0xFFB4B8C8L
        const val SAUCER_DOME = 0xFF90C8C0L
        const val SAUCER_BEACON = 0xFFFF8060L
        const val SAUCER_SHARE = 0.85f
        const val SAUCER_BODY = 0.8f
        const val SAUCER_UNDER = 0.52f
        const val SAUCER_GLASS = 0.75f
        const val SAUCER_PERIOD = 440L
        const val SAUCER_SPREAD = 120
        const val SAUCER_SEED = 449L
        const val SAUCER_SLOW = 1L
        const val SAUCER_BOB = 40.0
        const val BOB_REACH = 1.0
        const val BLINK_STEPS = 3L
        const val BLINK_EVERY = 3L

        /** The shooting stars: their light, length, how often and how rarely, how long and fast, where. */
        const val SHOOT_HEAD = 0.75f
        const val SHOOT_TAIL = 0.5f
        const val SHOOT_LONG = 6
        const val SHOOT_PERIOD = 240L
        const val SHOOT_ODDS = 2
        const val SHOOT_LIFE = 8L
        const val SHOOT_SPEED = 1
        const val SHOOT_SEED = 457L
        const val SHOOT_FROM = 0.3f
        const val SHOOT_SPREAD = 0.6f
        const val SHOOT_DOWN = 0.06f
        const val SHOOT_ROWS = 0.22f

        /** The layers: the nebula and the dust, the far stars, the planet. */
        const val STAR_LAYER = 1
        const val PLANET_LAYER = 2
    }
}

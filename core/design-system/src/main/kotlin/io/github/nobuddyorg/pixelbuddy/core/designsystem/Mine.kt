package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.NEAR
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The mine (#309), as the cave levels of classic games have it, with a dwarven air: far off a hazy range of jagged
 * mountains, snow on their highest tops and down their gullies, and a darker range nearer; in front a natural rock
 * face, one mass lit from the upper left and falling into shadow, hazier up towards the sky, with a crest broken by
 * notches and a saddle, a few broken strata, ledges, cracks, a vein of gold and a few gems in it, pines on its crags
 * and boulders and scree at its foot. All of it muted, so it lies back behind the app list. A gate of dressed stone
 * with a stepped top frames a timbered portal with a burnt rune on a sign over it, its dark tunnel going deep into the
 * rock; rails on sleepers run out of it, and a mine cart heaped with ore and a glint of gems stands on them under a jib
 * with a pulley and a bucket on a rope. Lanterns hang from posts; a barrel with a pick leaning on it stands by the
 * gate, and a small stone forge with a chimney, a bellows and an anvil on a stump glows warm by the rails. Wide screens
 * get a boarded-up old adit, more lanterns, crates and heaps of ore. At dusk and at night the lanterns and the forge
 * light up the rock round them; on a dark night an unseen moon catches the crags' edges. By day nothing is lit.
 *
 * - Still: one picture, the cart parked by the gate.
 * - Calm: the lanterns flicker softly and the forge's fire breathes, at dusk and at night only; sparks rise from the
 *   chimney, drift and fade (by day, when sparks would not show, puffs of smoke rise instead).
 * - Lively: more sparks; now and then the cart rolls back into the tunnel, in behind the portal's post, comes out
 *   again and rolls on across, and later comes back to stand by the gate. The mountains stand still. Rarely, on a big
 *   screen, a surprise (#332): a line of tiny critters marches along the jib and hops into its bucket, the last one
 *   floating down under an umbrella; or a dwarf with a pickaxe walks out of the tunnel.
 *
 * Every picture is drawn once at construction; a frame only places them. Our own drawing: no game's or film's mine,
 * characters or art.
 */
internal class Mine(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the gate, the mine cart and the forge. */
    override val focus: BackdropFocus = BackdropFocus(0.35f, 0.74f, 0.87f, 0.92f)

    private val width = area.width
    private val height = area.height

    // ---- Rows ----

    /** The first row of the quiet bottom, kept plain for the app list. */
    private val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The first row the world may use: just below the middle of the screen. */
    private val top: Int = height / 2 + 1 + lowered(QUIET_SHARE, MIN_QUIET)

    /** The ground's front edge: the sleepers lie in it, the rails run on them just over the quiet bottom. */
    private val floor: Int = quiet - 1
    private val rail: Int = floor - 1

    /** The rows above the ground, for the rock face. */
    private val room: Int = max(1, floor - top)

    /** The smallest previews get a rock with a dark doorway and a lantern; smaller screens smaller things. */
    private val tiny = width < TINY_WIDTH || room < TINY_ROOM
    private val big = !tiny && width >= BIG_WIDTH && room >= BIG_ROOM

    /** How big the gate and the rock's strata are drawn, by how much room there is. */
    private class Sizes(
        val mouthWide: Int,
        val mouthTall: Int,
        val post: Int,
        val lintel: Int,
        val overhang: Int,
        val mason: Int,
        val strip: Int,
        val band: Int,
        val bandSpread: Int,
    )

    private val sizes =
        when {
            big -> Sizes(17, 23, 3, 3, 2, 4, 4, 9, 6)
            tiny -> Sizes(3, min(5, max(3, room - 4)), 1, 1, 0, 0, 1, 4, 2)
            else -> Sizes(11, min(13, max(9, room - 10)), 2, 2, 1, 2, 2, 5, 3)
        }

    /** The ground's back edge, where the rock face stands: a strip of gravel lies in front of it. */
    private val back: Int = floor - sizes.strip

    /** The row things stand on: a little into the strip. */
    private val stand: Int = back + 1

    /** The scene keeps to [MAX_SCENE] columns in the middle of a wide screen; beyond it the rock and the track go on. */
    private val sceneWide = min(width, MAX_SCENE)
    private val sceneLeft = (width - sceneWide) / 2

    /** The column [at] (0 to 1, or beyond on a wide screen) across the scene. */
    private fun across(at: Float): Int = sceneLeft + (at * sceneWide).roundToInt()

    // ---- Colours ----

    /**
     * How much of the moon's light the edges catch on a dark night: all of it under a moonlit blue horizon, less under
     * a black one.
     */
    private val moonlight =
        (Color(tones.glow(0xFF000000, 1f, 0f)).luminance() / MOONLIT_HORIZON).coerceIn(LEAST_MOONLIGHT, 1f)

    /** [argb] as the world's light makes it, [haze] far off; on a dark night lit towards [moon] by an unseen moon. */
    private fun moonlit(
        argb: Long,
        moon: Long,
        haze: Float = NEAR,
    ): Int =
        if (tones.dark) {
            SkySprites.textSafe(SkySprites.mix(Color(tones.scenery(argb, haze)), Color(moon), moonlight)).toArgb()
        } else {
            tones.scenery(argb, haze)
        }

    private fun scenery(
        argb: Long,
        haze: Float = NEAR,
    ): Int = tones.scenery(argb, haze)

    private val outline = scenery(0xFF262024)
    private val rockRim = moonlit(ROCK_RIM, 0xFF56607E)
    private val stone = scenery(0xFF7E766E)
    private val stoneLit = moonlit(0xFFA0968A, 0xFF7480A4)
    private val stoneTop = scenery(0xFF928A80)
    private val stoneShade = scenery(0xFF5C5552)
    private val mortar = scenery(0xFF3A3436)
    private val wood = scenery(0xFF7C5434)
    private val woodLit = moonlit(0xFF9E6E44, 0xFF5C5A70)
    private val woodShade = scenery(0xFF583A24)
    private val woodDark = scenery(0xFF3A2618)
    private val plank = scenery(0xFFA8865A)
    private val plankLit = moonlit(0xFFC4A274, 0xFF6E7090)
    private val iron = scenery(0xFF4A4A54)
    private val ironLit = moonlit(0xFF8A8A98, 0xFF7882A8)
    private val ironDark = scenery(0xFF2A2A32)
    private val tunnelWall = scenery(0xFF2E2428)
    private val tunnelDeep = scenery(0xFF0E0A0C)
    private val tunnelSet = scenery(0xFF241A16)
    private val gravel = scenery(0xFF5A4C42)
    private val gravelLit = moonlit(0xFF706052, 0xFF4E5470)
    private val pebble = scenery(0xFF433830)
    private val earth = scenery(0xFF3A3029)
    private val earthDark = scenery(0xFF1E1918)
    private val ore = scenery(0xFF5E5650)
    private val oreLit = moonlit(0xFF8C8074, 0xFF6C7494)
    private val oreDark = scenery(0xFF3E3834)
    private val gold = scenery(0xFFC09030)
    private val goldLit = moonlit(0xFFE8C060, 0xFFB0B4C8)
    private val gem = scenery(0xFF3AB4A8)
    private val gemLit = moonlit(0xFF9AF0E4, 0xFFA8E0F0)
    private val ruby = scenery(0xFFB83A58)
    private val rubyLit = moonlit(0xFFF08AA0, 0xFFC0A0C8)
    private val rope = moonlit(0xFFB49A6C, 0xFF6C7088)
    private val soot = scenery(0xFF3C3434)
    private val furnace = scenery(0xFF6A605A)
    private val furnaceShade = scenery(0xFF4E4644)
    private val furnaceLit = moonlit(0xFF8A7E74, 0xFF606A8C)
    private val leather = scenery(0xFF5A3428)
    private val leatherLit = moonlit(0xFF7A4A36, 0xFF4E4E66)

    private val grass = scenery(0xFF46623A)
    private val grassLit = moonlit(0xFF62804A, 0xFF4A5A70)
    private val pine = scenery(0xFF2E4434)
    private val pineLit = moonlit(0xFF46603E, 0xFF3E4C66)

    /**
     * [argb] with its colour damped, for the far range: what the sky's haze gives it past [MUTE_FROM] saturation is
     * mostly taken back towards grey, so a sunset only warms it a little, a blue sky only cools it a little, and it
     * stays back.
     */
    private fun muted(argb: Int): Int {
        val r = argb shr 16 and 0xFF
        val g = argb shr 8 and 0xFF
        val b = argb and 0xFF
        val high = maxOf(r, g, b)
        val low = minOf(r, g, b)
        val saturation = if (high == 0) 0f else (high - low).toFloat() / high
        if (saturation <= MUTE_FROM) return argb
        val keep = (MUTE_FROM + (saturation - MUTE_FROM) * MUTE_KEEP) / saturation
        val grey = (r + g + b) / 3f
        val damp = { c: Int -> (grey + (c - grey) * keep).roundToInt().coerceIn(0, 0xFF) }
        return SkySprites.textSafe(Color(damp(r), damp(g), damp(b))).toArgb()
    }

    private val farLit = muted(moonlit(0xFF8E8A9A, 0xFF4E5880, FAR_HAZE))
    private val farHalf = muted(moonlit(0xFF7E7A8C, 0xFF444C72, FAR_HAZE))
    private val farShade = muted(moonlit(0xFF6E6A7E, 0xFF3A4266, FAR_HAZE))
    private val farFoot = muted(moonlit(0xFF76727E, 0xFF40486A, FAR_HAZE + FOOT_HAZING))
    private val farSnowLit = muted(moonlit(0xFFC8C8D6, 0xFF7480A8, FAR_HAZE))
    private val farSnowShade = muted(moonlit(0xFFA2A4B8, 0xFF5A6690, FAR_HAZE))

    private val nearLit = moonlit(0xFF686270, 0xFF3C4462, NEAR_HAZE)
    private val nearHalf = moonlit(0xFF5A5664, 0xFF343B58, NEAR_HAZE)
    private val nearShade = moonlit(0xFF4E4A58, 0xFF2C3250, NEAR_HAZE)
    private val nearFoot = moonlit(0xFF56525C, 0xFF30364E, NEAR_HAZE + FOOT_HAZING)

    /** A lantern's glass from its brightest pixel to its dimmest; unlit by day. */
    private val lanternLight =
        listOf(
            tones.lamp(LANTERN_LIGHT, 0xFF8C8270),
            tones.lamp(0xFFF0B050, 0xFF6E6658),
            tones.lamp(0xFFC07A30, 0xFF5A5448),
            tones.lamp(0xFF7A4420, 0xFF4A443C),
        )

    /** The forge's fire from its hottest pixel to its dimmest; by day dull coals. */
    private val fireLight =
        listOf(
            tones.lamp(FORGE_LIGHT, 0xFF7A4A34),
            tones.lamp(0xFFF08A34, 0xFF6A3C2C),
            tones.lamp(0xFFC04A22, 0xFF4E2E26),
            tones.lamp(0xFF7A2A18, 0xFF3A2622),
        )

    // ---- Light ----

    /**
     * A light of its own, a lantern or the forge's fire, round [x], [y]: it warms the surfaces within [reach] with
     * [strength] of its [color]; its glass pixels glow, each by its rank from its brightest (0) down in [colors].
     */
    private class Light(
        val x: Int,
        val y: Int,
        val reach: Int,
        val color: Long,
        val strength: Float,
        val colors: List<Int>,
    ) {
        val glass = mutableListOf<Triple<Int, Int, Int>>()
    }

    private val lights = mutableListOf<Light>()

    /** The lights' glass, by pixel: the glow on the surfaces round them leaves these alone. */
    private val glassAt = HashSet<Int>()

    /** [light]'s glass pixel at [x], [y], of [rank] (0 brightest), drawn into [out] at its brightest. */
    private fun glass(
        out: Picture,
        light: Light,
        x: Int,
        y: Int,
        rank: Int,
    ) {
        if (x !in 0 until width || y !in 0 until height) return
        light.glass += Triple(x, y, rank)
        glassAt += y * width + x
        out[x, y] = light.colors[min(rank, light.colors.size - 1)]
    }

    private val warmCache = HashMap<Long, Int>()

    /** [argb] warmed by [amount] (in hundredths) of light [i]'s colour, as bright as text allows at most. */
    private fun warmed(
        argb: Int,
        i: Int,
        amount: Int,
    ): Int =
        warmCache.getOrPut((argb.toLong() shl 16) or (i.toLong() shl 8) or amount.toLong()) {
            SkySprites.textSafe(SkySprites.mix(Color(argb), Color(lights[i].color), amount / PERCENT)).toArgb()
        }

    /** How much of [light]'s colour lies on a surface [d] pixels from it at [level] (0 brightest), in hundredths. */
    private fun warmth(
        light: Light,
        d: Float,
        level: Int,
    ): Int {
        val ring = GLOW_RINGS.indexOfFirst { d < light.reach * it }
        if (ring < 0) return 0
        val dusk = if (tones.dark) 1f else DUSK_GLOW
        return (light.strength * dusk * GLOW_AMOUNTS[ring] * LEVEL_GAINS[level] * PERCENT).roundToInt()
    }

    /** [argb] at [x], [y] warmed by the lights at [levels] round it: at dusk and at night, above the quiet bottom. */
    private fun warmedAt(
        argb: Int,
        x: Int,
        y: Int,
        levels: IntArray,
    ): Int {
        if (argb == 0 || !tones.night || y >= quiet) return argb
        var out = argb
        lights.forEachIndexed { i, light ->
            val dx = (x - light.x).toFloat()
            val dy = (y - light.y) * GLOW_FLAT
            val amount = warmth(light, sqrt(dx * dx + dy * dy), levels[i])
            if (amount > 0) out = warmed(out, i, amount)
        }
        return out
    }

    /**
     * [base] from [x0], [y0], [w] × [h] of it, with the lights at [levels] (0 brightest) warming the surfaces round
     * them and their glass glowing as bright as its level.
     */
    private fun lit(
        base: Picture,
        levels: IntArray,
        x0: Int,
        y0: Int,
        w: Int,
        h: Int,
    ): Picture {
        val out = Picture(w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val argb = base[x0 + x, y0 + y]
                val i = (y0 + y) * width + x0 + x
                out[x, y] = if (i in glassAt) argb else warmedAt(argb, x0 + x, y0 + y, levels)
            }
        }
        lights.forEachIndexed { i, light ->
            light.glass.forEach { (gx, gy, rank) ->
                out[gx - x0, gy - y0] = light.colors[min(light.colors.size - 1, rank + (levels[i] + 1) / 2)]
            }
        }
        return out
    }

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

    /** Smooth noise over the rock at [x], [y], 0 to 1, from values [cw] × [ch] pixels apart. */
    private fun field(
        x: Float,
        y: Float,
        cw: Int,
        ch: Int,
        seed: Long,
    ): Float {
        val fx = x / cw + FIELD_OFFSET
        val fy = y / ch + FIELD_OFFSET
        val ix = fx.toInt()
        val iy = fy.toInt()
        val tx = (fx - ix).let { it * it * (3 - 2 * it) }
        val ty = (fy - iy).let { it * it * (3 - 2 * it) }
        val v = { a: Int, b: Int -> hash(NOISE, seed, a.toLong(), b.toLong()) / NOISE.toFloat() }
        val upper = v(ix, iy) + (v(ix + 1, iy) - v(ix, iy)) * tx
        val lower = v(ix, iy + 1) + (v(ix + 1, iy + 1) - v(ix, iy + 1)) * tx
        return upper + (lower - upper) * ty
    }

    // ---- The far layers ----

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

    /** The colours of a range of mountains: its lit, half-lit and shaded flanks, its snow, its hazy foot. */
    private class Range(
        val lit: Int,
        val half: Int,
        val shade: Int,
        val foot: Int,
        val snowLit: Int?,
        val snowShade: Int?,
    )

    /**
     * A range of mountains round the whole width, standing on [base] and [most] rows high at most: jagged summits of
     * uneven heights with valleys between them, each flank its own steepness, shoulders and side ridges on them; lit
     * from the left, so a shadow runs down from each summit and spur to the right. Snow, if [colors] has any, only on
     * the highest tops and down the gullies under them.
     */
    private fun range(
        base: Int,
        most: Int,
        cells: Int,
        seed: Long,
        cut: Float,
        colors: Range,
    ): Picture {
        val out = Picture(width, height)
        val broad =
            FloatArray(width) { x ->
                val at = x.toFloat()
                RANGE_BIG * ridged(at, cells, seed) + RANGE_MID * ridged(at, cells * SHOULDERS, seed + 1) +
                    RANGE_SMALL * ridged(at, cells * SPURS, seed + 4)
            }
        val rise =
            FloatArray(width) { x ->
                val all =
                    broad[x] + RANGE_FINE * loop(x.toFloat(), cells * JAGS, seed + 2) +
                        NICK * (loop(x.toFloat(), cells * NICKS, seed + 7) - 0.5f)
                max(0f, all - cut) / (1 - cut)
            }
        val sky = IntArray(width) { x -> base - (most * rise[x]).roundToInt() }
        // How the flank under column x faces the light: the land rising to the right faces it.
        val slope = FloatArray(width) { x -> broad[(x + SLOPE_SPAN) % width] - broad[(x - SLOPE_SPAN).mod(width)] }
        val snowLine = base - (most * SNOW_LINE).roundToInt()
        val summit = base - (most * SUMMIT).roundToInt()
        // Deep down the flanks the light and shade even out, in a ragged line.
        val deep = { x: Int -> (most * FOOT_HAZE).roundToInt() + hash(FOOT_RAGGED, seed, x.toLong() / 2, 6) }
        for (x in 0 until width) {
            for (y in max(0, sky[x]) until floor) {
                val d = y - sky[x]
                // Below the crest a column takes the light of one up to its left: each summit's and each spur's
                // shadow leans down to the right, how far by how steep the land is there.
                val lean = (d * (SPUR_LEAN + SPUR_SWAY * loop(x.toFloat(), cells * SPURS, seed + 5))).toInt()
                val s = slope[(x - lean).mod(width)]
                val gully = loop(x + d * GULLY_LEAN, cells * GULLIES, seed + 3) > GULLY
                val snowy =
                    colors.snowLit != null &&
                        y < snowLine &&
                        ((d < 2 && sky[x] < summit) || (d >= 2 && gully && y < snowLine - hash(4, seed, x.toLong())))
                out[x, y] =
                    when {
                        snowy && s > 0 -> colors.snowLit
                        snowy -> colors.snowShade!!
                        d > deep(x) -> colors.foot
                        s > HALF_LIT -> colors.lit
                        s > -HALF_LIT -> colors.half
                        else -> colors.shade
                    }
            }
        }
        return out
    }

    /** The far mountains' foot. */
    private val peaksBase = floor - (room * PEAKS_BASE).roundToInt()

    /** Far off, hazy mountains over the whole width, coming round it without a seam. */
    private fun peaks(): Picture =
        range(
            peaksBase,
            ((peaksBase - top) * FAR_TALL).roundToInt(),
            max(1, width / FAR_CELL),
            FAR_SEED,
            FAR_CUT,
            Range(farLit, farHalf, farShade, farFoot, farSnowLit, farSnowShade),
        )

    /** A nearer, darker range, lower, in front of the far one. */
    private fun ridge(): Picture {
        val base = floor - (room * RIDGE_BASE).roundToInt()
        return range(
            base,
            ((base - top) * NEAR_TALL).roundToInt(),
            max(1, width / NEAR_CELL),
            NEAR_SEED,
            NEAR_CUT,
            Range(nearLit, nearHalf, nearShade, nearFoot, null, null),
        )
    }

    // ---- The rock face ----

    /** The rock's tones from lit to deep shade, in three hazes: at its foot, up its face, and at its top. */
    private val rockRamps: List<List<Int>> = ROCK_HAZES.map { haze -> ROCK.map { scenery(it, haze) } }

    /** The row the highest crag reaches; how tall the rock face stands there. */
    private val highest = max(top + CREST_CLEAR, (height * CREST_HIGH).roundToInt())
    private val faceTall = max(2, back - highest)

    /** The rock's shape across the scene: (where across, how much of [faceTall] it stands), wider screens beyond. */
    private val shape: List<Pair<Float, Float>> =
        run {
            val beyond =
                (1..SHAPES_BEYOND).map { k ->
                    k * SHAPE_STEP to
                        SHAPE_LOW + hash(SHAPE_SPREAD, k.toLong(), 1) / PERCENT
                }
            beyond.reversed().map { (u, h) -> SHAPE.first().first - u to h } + SHAPE +
                beyond.map { (u, h) -> SHAPE.last().first + u to h }
        }

    /** How much of [faceTall] the rock stands at [u] across the scene, eased between the shape's points. */
    private fun shapeAt(u: Float): Float {
        val after = shape.indexOfFirst { it.first > u }.coerceIn(1, shape.size - 1)
        val (u0, h0) = shape[after - 1]
        val (u1, h1) = shape[after]
        val t = ((u - u0) / (u1 - u0)).coerceIn(0f, 1f)
        return h0 + (h1 - h0) * t * t * (3 - 2 * t)
    }

    /**
     * The rock face's top in each column: a tall mass on the left falling to a saddle and rising again on the right,
     * its line broken by bumps, notches and a tooth or two, never ruled straight.
     */
    private val crest: IntArray =
        run {
            val out =
                IntArray(width) { x ->
                    val u = (x - sceneLeft).toFloat() / sceneWide
                    val sway = (field(x.toFloat(), 0f, CREST_WAVE, 1, 1) - 0.5f) * 2 * CREST_SWAY
                    val jag = hash(3, x.toLong() / 2, 2) - 1
                    back - (faceTall * (shapeAt(u) + sway)).roundToInt() + if (tiny) 0 else jag
                }
            if (!tiny) {
                // Notches cut into it, and here and there a tooth standing up.
                var x = hash(NOTCH_EVERY, 3)
                var k = 0L
                while (x < width) {
                    val wide = 1 + hash(NOTCH_WIDE, k, 4)
                    val deep = if (hash(3, k, 5) == 0) -(1 + hash(TOOTH, k, 6)) else 2 + hash(NOTCH_DEEP, k, 7)
                    for (c in x - wide..x + wide) {
                        if (c in 0 until width) out[c] += deep * (wide + 1 - abs(c - x)) / (wide + 1)
                    }
                    x += NOTCH_EVERY / 2 + hash(NOTCH_EVERY, k, 8)
                    k++
                }
            }
            // Kept between the first row the world may use and just above the gravel strip. On a short screen, as a
            // small preview, the strip lies higher than that first row plus its clearance: then the crest keeps to the
            // strip instead of asking for an empty range, which crashed small previews (#337).
            val lowest = back - 2
            for (x in 0 until width) out[x] = out[x].coerceIn(min(top + CREST_CLEAR, lowest), lowest)
            out
        }

    /** The rock's tone at each pixel, 0 lightest, while the face is drawn. */
    private class Tones(
        val width: Int,
        val height: Int,
    ) {
        val levels = IntArray(width * height) { -1 }

        operator fun get(
            x: Int,
            y: Int,
        ): Int = if (x in 0 until width && y in 0 until height) levels[y * width + x] else -1

        /** Darker by [by] (lighter if negative), where there is rock. */
        fun shift(
            x: Int,
            y: Int,
            by: Int,
        ) {
            val l = get(x, y)
            if (l >= 0) levels[y * width + x] = (l + by).coerceIn(0, ROCK.size - 1)
        }
    }

    /**
     * The rock face: one mass, lit from the upper left and falling into shadow towards its foot and the right, its
     * planes and runnels in a few soft tones, hazier up towards the sky; a few broken strata dipping this way and
     * that, ledges with a shadow under them, cracks; the crest catches the light; boulders and scree at its foot.
     */
    private fun rockFace(out: Picture) {
        val tones = Tones(width, height)
        // Across the scene into shadow; beyond it, on a wide screen, back and forth again.
        val along = { x: Int ->
            val u = abs((x - sceneLeft).toFloat() / sceneWide).mod(2f)
            if (u > 1) 2 - u else u
        }
        val grain = if (tiny) TINY_GRAIN else 1f
        for (x in 0 until width) {
            for (y in crest[x] until back) {
                val v = (y - highest).toFloat() / faceTall
                val fx = x.toFloat() * grain
                val fy = y.toFloat() * grain
                val light =
                    LIGHT_TOP - LIGHT_DOWN * v - LIGHT_ACROSS * along(x) +
                        MASSES * (field(fx, fy, MASS_WIDE, MASS_TALL, 11) - 0.5f) +
                        RUNNELS * (field(fx + fy / RUNNEL_SLANT, fy, RUNNEL_WIDE, RUNNEL_TALL, 12) - 0.5f) +
                        GRAIN * (field(fx, fy, GRAIN_WIDE, GRAIN_TALL, 13) - 0.5f) +
                        if (y - crest[x] < TOP_LIT) EDGE_LIGHT else 0f
                tones.levels[y * width + x] = LIGHTS.count { light < it }
            }
        }
        val vein = vein()
        if (!tiny) {
            strata(tones)
            ledges(tones)
            cracks(tones)
            vein.forEach { (x, y, _) -> tones.shift(x, y, 2) }
        }
        // The crags' sides: those facing left catch the light, those facing right are in shadow.
        for (x in 0 until width) {
            val c = crest[x]
            if (x > 0) for (y in c + 1 until crest[x - 1]) tones.shift(x, y, -2)
            if (x < width - 1) for (y in c + 1 until crest[x + 1]) tones.shift(x, y, 1)
        }
        // The foot in the rock's own shadow, a ragged line.
        val foot = if (big) FOOT else SMALL_FOOT
        for (x in 0 until width) {
            val from = back - foot - hash(3, x.toLong() / 3, 9)
            for (y in max(crest[x] + 1, from) until back) if (tones[x, y] < ROCK.size - 2) tones.shift(x, y, 1)
        }
        for (x in 0 until width) {
            for (y in crest[x] until back) {
                val up =
                    (y - highest).toFloat() / faceTall +
                        (field(x.toFloat(), y.toFloat(), HAZE_WIDE, HAZE_TALL, 14) - 0.5f) * HAZE_RAGGED
                val haze = HAZE_ROWS.count { up < it }
                out[x, y] = rockRamps[haze][tones[x, y]]
            }
            // The crest's rim: lit along its top, against the sky.
            out[x, crest[x]] = rockRim
        }
        scree(out)
        gems(out, vein)
        greenery(out)
    }

    /** A few strata, broken off here and there, each dipping its own way and bending a little as it goes. */
    private fun strata(tones: Tones) {
        val count = max(2, width / STRATA_EVERY)
        repeat(count) { i ->
            val n = i.toLong()
            var x = i * width / count + hash(STRATA_EVERY, n, 1) - STRATA_EVERY / 2
            val long = STRATA_SHORT + hash(STRATA_LONG, n, 2)
            var y = highest + faceTall / 5 + hash(max(1, faceTall * 3 / 5), n, 3).toFloat()
            var dip = (hash(STRATA_DIPS, n, 4) - STRATA_DIPS / 2) / STRATA_DIP
            repeat(long) { s ->
                val row = y.roundToInt()
                if (x in 0 until width && row > crest[x] + 2 && row < back - 3 &&
                    hash(STRATA_GAPS, n, s.toLong()) != 0
                ) {
                    tones.shift(x, row, 1)
                    if (hash(3, n, s.toLong(), 5) == 0) tones.shift(x, row - 1, -1)
                }
                if (s % STRATA_BEND == 0) dip += (hash(3, n, s.toLong(), 6) - 1) / STRATA_BENDING
                y += dip
                x++
            }
        }
    }

    /** Ledges: a lit lip and a shadow under it, deeper in the middle, the odd one overhanging. */
    private fun ledges(tones: Tones) {
        val count = max(1, width / LEDGE_EVERY)
        repeat(count) { i ->
            val n = i.toLong()
            val x0 = i * width / count + hash(LEDGE_EVERY, n, 1)
            val long = LEDGE_SHORT + hash(LEDGE_LONG, n, 2)
            val y0 = highest + faceTall / 4 + hash(max(1, faceTall / 2), n, 3)
            val dip = (hash(LEDGE_DIPS, n, 4) - LEDGE_DIPS / 2) / LEDGE_DIP
            val deep = 1 + hash(if (big) 3 else 2, n, 5)
            for (s in 0 until long) {
                val x = x0 + s
                val y = y0 + (s * dip).roundToInt()
                if (x !in 0 until width || y <= crest[x] + 1 || y >= back - 3) continue
                tones.shift(x, y, -2)
                val shadow = min(deep, min(s, long - 1 - s) / 2 + 1)
                for (d in 1..shadow) tones.shift(x, y + d, if (d == 1) 2 else 1)
            }
        }
    }

    /** Cracks running down from the crest, wandering, now and then forking; lit along their left edge. */
    private fun cracks(tones: Tones) {
        val count = max(1, width / CRACK_EVERY)
        repeat(count) { i ->
            val n = i.toLong()
            var x = i * width / count + hash(CRACK_EVERY / 2, n, 1)
            if (x !in 1 until width - 1) return@repeat
            var y = crest[x] + 1
            val length = (faceTall * (CRACK_LONG + hash(CRACK_SPREAD, n, 2) / PERCENT)).roundToInt()
            for (s in 0 until length) {
                if (y >= back - 2 || x !in 1 until width - 1) break
                tones.shift(x, y, 2)
                if (s % 2 == 0) tones.shift(x - 1, y, -1)
                if (hash(CRACK_FORKS, n, s.toLong(), 3) == 0) {
                    // A short fork off to one side.
                    val side = if (hash(2, n, s.toLong(), 4) == 0) -1 else 1
                    for (f in 1..FORK_LONG) tones.shift(x + side * f, y + f + f / 2, 1)
                }
                y++
                if (hash(CRACK_WANDER, n, s.toLong()) == 0) x += if (hash(2, n, s.toLong(), 1) == 0) -1 else 1
            }
        }
    }

    /** Boulders at the rock's foot, lit on their upper left, and scree round them; none before the gate. */
    private fun scree(out: Picture) {
        if (tiny) return
        val ramp = rockRamps[0]
        for (x in 0 until width) {
            if (x in gateLeft - 1..gateRight + 1) continue
            val tall = hash(SCREE_TALL, x.toLong() / 2, 1)
            for (d in 1..tall) {
                if (hash(3, x.toLong(), d.toLong(), 2) !=
                    0
                ) {
                    out[x, back - d] = ramp[3 + hash(3, x.toLong(), d.toLong(), 3)]
                }
            }
        }
        val every = if (big) BOULDER_EVERY else SMALL_BOULDER_EVERY
        var x = hash(every, 4)
        var k = 0L
        while (x < width) {
            val r = 1 + hash(if (big) BOULDER else SMALL_BOULDER, k, 5)
            if (x + r + 1 < gateLeft - 1 || x - r - 1 > gateRight + 1) {
                for (dy in -r..0) {
                    for (dx in -r - 1..r + 1) {
                        val e = dx * dx * r * r + dy * dy * (r + 1) * (r + 1)
                        if (e > r * r * (r + 1) * (r + 1)) continue
                        out[x + dx, back + dy] =
                            when {
                                dy == 0 -> ramp[6]
                                dx + dy < -r -> ramp[1]
                                dx - dy > r -> ramp[5]
                                else -> ramp[3]
                            }
                    }
                }
            }
            x += every / 2 + hash(every, k, 6)
            k++
        }
    }

    /** Tufts of grass on the crags' flat tops, and on a big screen a few small pines up there. */
    private fun greenery(out: Picture) {
        if (tiny) return
        for (x in 1 until width - 1) {
            val c = crest[x]
            if (crest[x - 1] != c || crest[x + 1] < c || hash(TUFTS, x.toLong()) != 0) continue
            out[x - 1, c] = grassLit
            out[x, c] = grassLit
            out[x + 1, c] = grass
            if (c - 1 > top) out[x, c - 1] = if (hash(2, x.toLong(), 1) == 0) grassLit else grass
        }
        if (!big) return
        PINES.forEachIndexed { i, at ->
            val x = across(at)
            if (x !in 2 until width - 2) return@forEachIndexed
            val foot = (x - 2..x + 2).maxOf { crest[it] }
            val tall = min(PINE_TALL + hash(PINE_SPREAD, i.toLong()), foot - top - 1)
            if (tall < PINE_LEAST) return@forEachIndexed
            for (y in 0 until tall) {
                val reach = if (y >= tall - 1) 0 else (y + 2) / 3 - if (y % 3 == 0) 1 else 0
                for (dx in -max(0, reach)..max(0, reach)) {
                    out[x + dx, foot - tall + 1 + y] = if (dx < 0 || y == 0) pineLit else pine
                }
            }
            out[x, foot] = woodShade
            out[x, foot + 1] = woodShade
        }
    }

    /** Where the vein winds through the rock: its pixels, and whether each is a fleck of gold, a bright one. */
    private fun vein(): List<Triple<Int, Int, Int>> {
        if (tiny) return emptyList()
        val x0 = across(VEIN_AT).coerceIn(0, width - 1)
        val long = if (big) VEIN_LONG else SMALL_VEIN_LONG
        val y0 = crest[x0] + (faceTall * VEIN_DOWN).roundToInt()
        return (0 until long).mapNotNull { s ->
            val x = x0 + s
            val y = y0 + (s * VEIN_DIP).roundToInt() + (sin(s / VEIN_WAVE) * VEIN_SWING).roundToInt()
            val kind =
                when {
                    hash(VEIN_FLECKS, s.toLong(), 1) == 0 -> 1
                    hash(VEIN_FLECKS * 3, s.toLong(), 2) == 0 -> 2
                    else -> 0
                }
            if (x !in 0 until width || y <= crest[x] + 1 || y >= back - 2 || inGate(x, y)) null else Triple(x, y, kind)
        }
    }

    /** Flecks of gold in the vein, and a few gems glinting in the rock. */
    private fun gems(
        out: Picture,
        vein: List<Triple<Int, Int, Int>>,
    ) {
        vein.forEach { (x, y, kind) -> if (kind > 0) out[x, y] = if (kind == 1) gold else goldLit }
        if (tiny) return
        GEMS.forEach { (at, down, red) ->
            val x = across(at)
            if (x !in 1 until width - 2) return@forEach
            val y = crest[x] + (faceTall * down).roundToInt()
            if (y >= back - 3 || y <= crest[x] + 1 || inGate(x, y) || inGate(x + 1, y)) return@forEach
            out[x, y] = if (red) ruby else gem
            out[x + 1, y] = if (red) ruby else gem
            out[x, y - 1] = if (red) rubyLit else gemLit
        }
    }

    // ---- The gate ----

    /** The gate's middle; its opening's edges and top; its timber's and stone's outer edges; its keystone's top. */
    private val gateX = across(if (tiny) TINY_GATE_AT else GATE_AT)
    private val mouthLeft = gateX - sizes.mouthWide / 2
    private val mouthRight = mouthLeft + sizes.mouthWide
    private val mouthTop = floor - sizes.mouthTall
    private val lintelTop = mouthTop - sizes.lintel
    private val gateLeft = mouthLeft - sizes.post - sizes.mason
    private val gateRight = mouthRight + sizes.post + sizes.mason
    private val shelf = lintelTop - sizes.mason
    private val gateTop = shelf - if (big) STEPS * STEP_TALL + KEYSTONE_UP else 0

    /** Whether [x], [y] lies in the gate, so cracks and veins keep off it. */
    private fun inGate(
        x: Int,
        y: Int,
    ): Boolean = x in gateLeft - 2..gateRight + 1 && y >= gateTop - 2

    /** How deep in the tunnel column [x] lies: 0 at its mouth's right edge, 1 a little short of its left edge. */
    private fun depth(x: Int): Float = ((mouthRight - x).toFloat() / (sizes.mouthWide * TUNNEL_FADE)).coerceIn(0f, 1f)

    private val tunnelCache = HashMap<Long, Int>()

    /** [argb] at column [x] as deep in the tunnel as it lies: darker in a few steps, gone in the dark at its back. */
    private fun inTunnel(
        argb: Int,
        x: Int,
    ): Int {
        if (x >= mouthRight || argb == 0) return argb
        if (x < mouthLeft) return 0
        val step = (depth(x) * FADE_STEPS).roundToInt()
        if (step >= FADE_STEPS) return 0
        if (step == 0) return argb
        return tunnelCache.getOrPut((argb.toLong() shl 8) or step.toLong()) {
            SkySprites.mix(Color(argb), Color(tunnelDeep), step.toFloat() / FADE_STEPS).toArgb()
        }
    }

    /**
     * The gate: a surround of dressed stone with a stepped top and a keystone with a rune; in it a timbered portal,
     * posts under a heavy lintel with braces in its corners, round a dark tunnel that goes deep into the rock.
     */
    private fun gate(out: Picture) {
        if (!tiny) masonry(out)
        tunnel(out)
        timber(out)
    }

    /** The dressed stone round the portal: courses of blocks, a stepped top and the keystone. */
    private fun masonry(out: Picture) {
        val steps = if (big) STEPS else 0
        val keyHalf = if (big) KEY_HALF else 0
        val solid = Array(gateRight - gateLeft) { BooleanArray(floor - gateTop) }
        for (y in gateTop until floor) {
            // The steps come in towards the top; the keystone stands over them in the middle.
            val inset = if (y >= shelf) 0 else min(steps, (shelf - y + STEP_TALL - 1) / STEP_TALL) * STEP_IN
            val key = y < shelf - steps * STEP_TALL
            for (x in gateLeft until gateRight) {
                val inKey = abs(x - gateX) <= keyHalf
                val inside = if (key) inKey else x >= gateLeft + inset && x < gateRight - inset
                if (!inside) continue
                solid[x - gateLeft][y - gateTop] = true
                out[x, y] = if (inKey && y < shelf) stone else stoneAt(x, y)
            }
        }
        val at = { x: Int, y: Int ->
            x in gateLeft until gateRight && y in gateTop until floor && solid[x - gateLeft][y - gateTop]
        }
        // Lit along the upper left, shaded on the right, outlined against the rock.
        for (y in gateTop - 1 until floor) {
            for (x in gateLeft - 1..gateRight) {
                if (at(x, y)) {
                    if (!at(x + 1, y)) {
                        out[x, y] = stoneShade
                    } else if (!at(x, y - 1) || !at(x - 1, y)) {
                        out[x, y] = stoneLit
                    }
                } else if (at(x + 1, y) || at(x - 1, y) || at(x, y + 1) || at(x, y - 1)) {
                    out[x, y] = outline
                }
            }
        }
    }

    /** The dressed stone at [x], [y]: blocks in courses, each course's joints between those of the one below. */
    private fun stoneAt(
        x: Int,
        y: Int,
    ): Int {
        val course = if (big) COURSE else SMALL_COURSE
        val block = if (big) BLOCK else SMALL_BLOCK
        val row = (floor - 1 - y) / course
        val inRow = (floor - 1 - y) % course
        val shift = if (row % 2 == 0) 0 else block / 2
        val inBlock = (x - gateLeft + shift).mod(block)
        return when {
            inRow == course - 1 -> mortar
            inBlock == 0 -> mortar
            inRow == course - 2 -> stoneTop
            inBlock == block - 1 -> stoneShade
            else -> stone
        }
    }

    /** The tunnel: its walls closing in, a timber set far inside, all of it dark and darker deeper in. */
    private fun tunnel(out: Picture) {
        val inset = if (big) TUNNEL_INSET else 1
        for (y in mouthTop until floor) {
            for (x in mouthLeft until mouthRight) {
                val fromLeft = x - mouthLeft
                val fromRight = mouthRight - 1 - x
                val fromTop = y - mouthTop
                val side = min(fromLeft, fromRight)
                out[x, y] =
                    when {
                        tiny -> tunnelDeep
                        min(side, fromTop) < inset -> if (fromTop < side) tunnelSet else tunnelWall
                        min(side, fromTop) == inset && big -> tunnelSet
                        else -> tunnelDeep
                    }
            }
        }
    }

    /** The timber: posts under a lintel that reaches past them, braces in the corners, iron bands with rivets. */
    private fun timber(out: Picture) {
        val p = sizes.post
        for (side in listOf(mouthLeft - p, mouthRight)) {
            for (y in lintelTop until floor) {
                for (dx in 0 until p) {
                    out[side + dx, y] =
                        when {
                            dx == 0 && p > 1 -> woodLit
                            dx == p - 1 && p > 1 -> woodShade
                            hash(KNOTS, side.toLong(), y.toLong()) == 0 -> woodShade
                            else -> wood
                        }
                }
                if (big && (floor - y) % BAND_EVERY == BAND_EVERY / 2) {
                    for (dx in 0 until p) out[side + dx, y] = if (dx == 1) ironLit else iron
                }
            }
        }
        val left = mouthLeft - p - sizes.overhang
        val right = mouthRight + p + sizes.overhang
        for (y in lintelTop until mouthTop) {
            for (x in left until right) {
                out[x, y] =
                    when {
                        (x == left || x == right - 1) && sizes.overhang > 0 -> woodDark
                        y == lintelTop && sizes.lintel > 1 -> woodLit
                        y == mouthTop - 1 && sizes.lintel > 1 -> woodShade
                        else -> wood
                    }
            }
        }
        if (big) {
            // Braces in the top corners.
            for (k in 0 until BRACE) {
                out[mouthLeft + k, mouthTop + BRACE - 1 - k] = woodShade
                out[mouthLeft + k, mouthTop + BRACE - 2 - k] = wood
                out[mouthRight - 1 - k, mouthTop + BRACE - 1 - k] = woodShade
                out[mouthRight - 1 - k, mouthTop + BRACE - 2 - k] = wood
            }
            sign(out)
        }
    }

    /** The sign on the lintel: a plank with a rune burnt in, nailed on. */
    private fun sign(out: Picture) {
        val s =
            picture(
                mapOf('o' to outline, 'w' to plank, 'W' to plankLit, 'd' to wood, 'r' to woodDark, 'n' to ironLit),
                *SIGN.toTypedArray(),
            )
        out.draw(s, gateX - s.width / 2, lintelTop - s.height - 1)
    }

    // ---- The props ----

    /** The cart: its tub heaped with ore and a gem or two, its wheels' spokes in two turns. */
    private val cartSprites: List<Picture> =
        if (tiny) {
            emptyList()
        } else {
            val colors =
                mapOf(
                    'o' to outline,
                    'w' to wood,
                    'W' to woodLit,
                    'd' to woodShade,
                    'i' to iron,
                    'I' to ironLit,
                    'r' to ore,
                    'R' to oreLit,
                    'q' to oreDark,
                    'g' to gem,
                    'G' to gemLit,
                    'v' to ruby,
                    'V' to rubyLit,
                    'x' to iron,
                )
            val rows = if (big) CART else SMALL_CART
            List(2) { turn ->
                val p = picture(colors, *rows.toTypedArray())
                rows.forEachIndexed { y, row ->
                    row.forEachIndexed { x, c -> if (c == 'x' && (x + y + turn) % 2 == 0) p[x, y] = ironLit }
                }
                p
            }
        }

    private val cartWide = cartSprites.firstOrNull()?.width ?: 0
    private val cartTall = cartSprites.firstOrNull()?.height ?: 0
    private val cartY = rail - cartTall

    /** Where the cart stands still: just right of the gate. */
    private val parked = gateRight + if (big) CART_GAP else SMALL_CART_GAP

    /** The jib over the cart: a beam out of the rock with a brace, a pulley at its end, a bucket on a rope. */
    private fun jib(out: Picture) {
        if (!big) return
        val beamY = lintelTop - JIB_UP
        val end = parked + cartWide / 2 + 1
        for (x in gateRight - 1..end + 1) {
            out[x, beamY] = woodLit
            out[x, beamY + 1] = wood
            out[x, beamY + 2] = woodShade
        }
        for (y in beamY..beamY + 2) out[end + 2, y] = woodDark
        for (k in 0 until JIB_BRACE) {
            out[gateRight + k, beamY + 2 + JIB_BRACE - k] = woodShade
            out[gateRight + k + 1, beamY + 2 + JIB_BRACE - k] = wood
        }
        val wheel =
            picture(mapOf('o' to outline, 'i' to iron, 'I' to ironLit, 'h' to ironDark), *PULLEY.toTypedArray())
        val wx = end - wheel.width / 2
        val wy = beamY + 3
        out.draw(wheel, wx, wy)
        // The rope over it: down to the bucket on its right, down its left to a cleat on the beam's brace.
        val bucket =
            picture(
                mapOf(
                    'o' to outline,
                    'w' to wood,
                    'W' to woodLit,
                    'd' to woodShade,
                    'i' to iron,
                    'r' to ore,
                    'R' to oreLit,
                ),
                *BUCKET.toTypedArray(),
            )
        val ropeX = wx + wheel.width - 1
        val bucketY = cartY - BUCKET_ABOVE - bucket.height
        for (y in wy + wheel.height / 2 until bucketY) out[ropeX, y] = rope
        out.draw(bucket, ropeX - bucket.width / 2, bucketY)
    }

    /** A lantern post at column [x]; its lantern hangs from an arm on the side [side] points to. */
    private fun lanternPost(
        out: Picture,
        x: Int,
        side: Int,
    ) {
        val tall =
            when {
                big -> POST_TALL
                tiny -> min(TINY_POST_TALL, room - 2)
                else -> min(SMALL_POST_TALL, room - 4)
            }
        val topY = stand - tall
        val thick = if (big) 2 else 1
        for (y in topY..stand) {
            for (dx in 0 until thick) out[x + dx, y] = if (dx == 0) woodLit else woodShade
        }
        if (tiny) {
            val light = Light(x, topY - 1, TINY_REACH, LANTERN_LIGHT, LANTERN_STRENGTH, lanternLight)
            lights += light
            glass(out, light, x, topY - 1, 0)
            return
        }
        val arm = if (big) ARM else SMALL_ARM
        val armX = if (side > 0) x + thick else x - arm
        for (dx in 0 until arm) out[armX + dx, topY] = woodLit
        val hangX = if (side > 0) x + thick + arm - 2 else x - arm + 1
        val rows = if (big) LANTERN else SMALL_LANTERN
        val lx = hangX - rows[0].length / 2
        val ly = topY + 1
        val reach = if (big) LANTERN_REACH else SMALL_REACH
        val light = Light(hangX, ly + rows.size / 2, reach, LANTERN_LIGHT, LANTERN_STRENGTH, lanternLight)
        lights += light
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { dx, c ->
                when (c) {
                    'o' -> out[lx + dx, ly + y] = ironDark
                    'k' -> out[lx + dx, ly + y] = iron
                    in '0'..'3' -> glass(out, light, lx + dx, ly + y, c - '0')
                }
            }
        }
    }

    /** The barrel by the gate, a pick leaning on it. */
    private fun barrel(
        out: Picture,
        x: Int,
    ) {
        val b =
            picture(
                mapOf('o' to outline, 'w' to wood, 'W' to woodLit, 'd' to woodShade, 'i' to iron, 'I' to ironLit),
                *(if (big) BARREL else SMALL_BARREL).toTypedArray(),
            )
        out.draw(b, x, stand - b.height + 1)
        if (!big) return
        val p =
            picture(
                mapOf('h' to wood, 'H' to woodLit, 'i' to iron, 'I' to ironLit, 'o' to outline),
                *PICK.toTypedArray(),
            )
        out.draw(p, x + b.width - PICK_OVER, stand - p.height + 1)
    }

    /** A crate of ore with a glint of gold. */
    private fun crate(
        out: Picture,
        x: Int,
    ) {
        val c =
            picture(
                mapOf(
                    'o' to outline,
                    'w' to wood,
                    'W' to woodLit,
                    'd' to woodShade,
                    'r' to ore,
                    'R' to oreLit,
                    'g' to gold,
                    'G' to goldLit,
                ),
                *CRATE.toTypedArray(),
            )
        out.draw(c, x, stand - c.height + 1)
    }

    /** The forge: its furnace's left edge and size, its chimney's middle, width and top. */
    private val forgeLeft = across(FORGE_AT)
    private val furnaceWide = if (big) FURNACE_WIDE else SMALL_FURNACE_WIDE
    private val furnaceTall = if (big) FURNACE_TALL else SMALL_FURNACE_TALL
    private val furnaceTop = stand - furnaceTall + 1
    private val chimneyWide = if (big) CHIMNEY_WIDE else SMALL_CHIMNEY_WIDE
    private val chimneyX = forgeLeft + furnaceWide / 2 + if (big) 2 else 1
    private val chimneyTop =
        max(top + if (big) SPARK_ROOM else SMALL_SPARK_ROOM, furnaceTop - if (big) CHIMNEY_TALL else SMALL_CHIMNEY_TALL)

    /**
     * The forge: a squat furnace of big stones with an arched mouth where the fire glows, soot over it, a chimney on
     * it whose top glows too, a bellows blowing into its side and an anvil on a stump beside it.
     */
    private fun forge(out: Picture) {
        val fireWide = if (big) FIRE_WIDE else SMALL_FIRE_WIDE
        val fireTall = if (big) FIRE_TALL else SMALL_FIRE_TALL
        val rise = furnaceTop - chimneyTop
        // Drawn on its own first, its top left at the forge's left edge and the chimney's top, then outlined.
        val local = Picture(furnaceWide, rise + furnaceTall)
        val fires = mutableListOf<Triple<Int, Int, Int>>()
        val cl = chimneyX - chimneyWide / 2 - forgeLeft
        val cr = cl + chimneyWide
        for (y in 0..rise) {
            for (x in cl until cr) {
                local[x, y] =
                    when {
                        x == cl -> furnaceLit
                        x == cr - 1 -> furnaceShade
                        big && y == HOOP -> iron
                        y <= 2 && hash(2, x.toLong(), y.toLong()) == 0 -> soot
                        else -> furnace
                    }
            }
        }
        for (x in cl - 1..cr) local[x, 0] = if (x == cr) furnaceShade else furnaceLit
        if (big) for (x in cl - 1..cr) local[x, 1] = if (x == cl - 1) furnaceLit else soot
        for (x in cl + 1 until cr - 1) fires += Triple(x, 0, if (x == chimneyX - forgeLeft) 2 else 3)
        val course = if (big) FURNACE_COURSE else SMALL_FURNACE_COURSE
        for (y in rise until rise + furnaceTall) {
            val inset = if (y == rise) 1 else 0
            val up = rise + furnaceTall - 1 - y
            val shift = if (up / course % 2 == 0) 0 else FURNACE_BLOCK / 2
            for (x in inset until furnaceWide - inset) {
                local[x, y] =
                    when {
                        y == rise -> furnaceLit
                        x == 0 -> furnaceLit
                        x == furnaceWide - 1 -> furnaceShade
                        big && up % course == course - 1 -> furnaceShade
                        big && (x + shift) % FURNACE_BLOCK == 0 -> furnaceShade
                        else -> furnace
                    }
            }
        }
        // The arched mouth, the fire in it: coals at the bottom, flames over them; a lintel stone and soot above.
        val fl = (furnaceWide - fireWide) / 2
        val fb = rise + furnaceTall - 1 - if (big) 2 else 1
        for (dy in 0 until fireTall) {
            for (dx in 0 until fireWide) {
                if (dy == fireTall - 1 && (dx == 0 || dx == fireWide - 1)) continue
                val rank =
                    when {
                        dy == 0 -> if (dx % 2 == 1) 0 else 1
                        dy == 1 -> if (dx % 3 == 1) 0 else 1
                        dy < fireTall - 1 -> if (dx % 2 == 0) 1 else 2
                        else -> 3
                    }
                local[fl + dx, fb - dy] = fireLight[rank]
                fires += Triple(fl + dx, fb - dy, rank)
            }
        }
        for (dx in -1..fireWide) local[fl + dx, fb - fireTall] = furnaceLit
        if (big) {
            for (dx in 1 until fireWide - 1) local[fl + dx, fb - fireTall - 1] = soot
            for (dx in 2 until fireWide - 2) local[fl + dx, fb - fireTall - 2] = soot
        }
        out.draw(local.outlined(outline), forgeLeft - 1, chimneyTop - 1)
        val reach = if (big) FORGE_REACH else SMALL_FORGE_REACH
        val light =
            Light(
                forgeLeft + fl + fireWide / 2,
                chimneyTop + fb - fireTall / 2,
                reach,
                FORGE_LIGHT,
                FORGE_STRENGTH,
                fireLight,
            )
        lights += light
        fires.forEach { (x, y, rank) -> glass(out, light, forgeLeft + x, chimneyTop + y, rank) }
        if (big) {
            bellows(out, forgeLeft, chimneyTop + fb - 1)
            anvil(out, forgeLeft + furnaceWide + ANVIL_GAP)
        } else {
            anvil(out, forgeLeft + furnaceWide + 1)
        }
    }

    /** The bellows, its nozzle in the furnace's left side at row [nozzleY], on a little trestle. */
    private fun bellows(
        out: Picture,
        furnaceLeft: Int,
        nozzleY: Int,
    ) {
        val b =
            picture(
                mapOf(
                    'o' to outline,
                    'w' to wood,
                    'W' to woodLit,
                    'd' to woodShade,
                    'l' to leather,
                    'L' to leatherLit,
                    'i' to iron,
                    'I' to ironLit,
                ),
                *BELLOWS.toTypedArray(),
            )
        val bx = furnaceLeft - b.width + 1
        val by = nozzleY - BELLOWS.indexOfFirst { it.endsWith("i") }
        for (y in by + b.height - 1..stand) {
            out[bx + 2, y] = woodShade
            out[bx + b.width - 4, y] = woodShade
        }
        out.draw(b, bx, by)
    }

    /** The anvil on its stump, at column [x]. */
    private fun anvil(
        out: Picture,
        x: Int,
    ) {
        val a =
            picture(
                mapOf(
                    'o' to outline,
                    'i' to iron,
                    'I' to ironLit,
                    'k' to ironDark,
                    'w' to wood,
                    'W' to woodLit,
                    'd' to woodShade,
                ),
                *(if (big) ANVIL else SMALL_ANVIL).toTypedArray(),
            )
        out.draw(a, x, stand - a.height + 1)
    }

    /**
     * On a wide screen, the world goes on beyond the scene: an old adit boarded up on the left, and along the rails
     * on the right more lantern posts, crates and heaps of ore.
     */
    private fun extras(out: Picture) {
        val gap = if (big) EXTRA_GAP else SMALL_EXTRA_GAP
        val leftAdit = sceneLeft - gap / 2
        if (leftAdit - sizes.mouthWide >= 2) adit(out, leftAdit)
        var x = across(1f) + gap / 2
        var n = 0L
        while (x < width - 4) {
            lanternPost(out, x, if (n % 2 == 0L) 1 else -1)
            if (big) {
                if (n % 2 == 0L) crate(out, x + EXTRA_PROP) else orePile(out, x - EXTRA_PROP - ORE_PILE[0].length)
            } else {
                orePile(out, x + 3)
            }
            x += gap + hash(gap / 3, n, 12)
            n++
        }
        if (big && leftAdit - sizes.mouthWide >= 2 && leftAdit + sizes.mouthWide < across(LEFT_POST_AT) - 4) {
            orePile(out, leftAdit + sizes.mouthWide / 2 + 3)
        }
    }

    /** An old adit at column [x]: a smaller timbered opening, boarded up with planks across it. */
    private fun adit(
        out: Picture,
        x: Int,
    ) {
        val wide = sizes.mouthWide - if (big) 6 else 4
        val tall = sizes.mouthTall - if (big) 8 else 4
        val left = x - wide / 2
        val p = max(1, sizes.post - 1)
        for (y in floor - tall until floor) for (dx in 0 until wide) out[left + dx, y] = tunnelDeep
        for (y in floor - tall - p until floor) {
            for (dx in 0 until p) {
                out[left - p + dx, y] = if (dx == 0) woodLit else wood
                out[left + wide + dx, y] = if (dx == p - 1) woodShade else wood
            }
        }
        for (y in floor - tall - p until floor - tall) {
            for (dx in -p - 1 until wide + p + 1) out[left + dx, y] = if (y == floor - tall - p) woodLit else wood
        }
        // Planks across it, a little crooked.
        val boards = if (big) 3 else 2
        repeat(boards) { b ->
            val y0 = floor - tall + 1 + b * tall / boards + hash(2, b.toLong())
            for (dx in -1..wide) {
                val y = y0 + (dx * (if (b % 2 == 0) 1 else -1)) / (wide + 2)
                out[left + dx, y] = plank
                if (big) out[left + dx, y + 1] = wood
            }
        }
    }

    /** A heap of ore with a gem in it, at column [x]. */
    private fun orePile(
        out: Picture,
        x: Int,
    ) {
        val pile =
            picture(
                mapOf('o' to outline, 'r' to ore, 'R' to oreLit, 'q' to oreDark, 'G' to gemLit, 'g' to gem),
                *(if (big) ORE_PILE else SMALL_ORE_PILE).toTypedArray(),
            )
        out.draw(pile, x, stand - pile.height + 1)
    }

    // ---- The ground and the track ----

    /** The ground: a strip of gravel in front of the rock, then dark earth down to the bottom. */
    private fun ground(out: Picture) {
        for (x in 0 until width) {
            for (y in back..floor) {
                out[x, y] =
                    when {
                        y == back -> gravelLit
                        hash(PEBBLES, x.toLong(), y.toLong()) == 0 -> pebble
                        hash(PEBBLES, x.toLong(), y.toLong(), 1) == 0 -> gravelLit
                        else -> gravel
                    }
            }
            out[x, floor + 1] = pebble
            out.gradient(x, floor + 2, height, earth, earthDark, tones.dithering)
        }
    }

    /** The track: sleepers with a rail on them, from deep in the tunnel out to the right edge. */
    private fun track(out: Picture) {
        val every = if (big) SLEEPER_EVERY else SMALL_SLEEPER_EVERY
        val wide = if (big) SLEEPER_WIDE else SMALL_SLEEPER_WIDE
        for (x in mouthLeft until width) {
            val at = (x - mouthLeft) % every
            val shown = { y: Int, argb: Int -> inTunnel(argb, x).let { if (it != 0) out[x, y] = it } }
            shown(rail, ironLit)
            if (at < wide) {
                shown(floor, if (at == 0) woodLit else wood)
                shown(floor + 1, woodDark)
            } else if (!tiny) {
                shown(floor, ironDark)
            }
        }
    }

    // ---- The layers, made once ----

    /** This picture with nothing over [top]. */
    private fun Picture.keptLow(): Picture =
        also { for (y in 0 until min(top, height)) for (x in 0 until width) this[x, y] = 0 }

    /** The rock face alone, as it stands behind the gate and all the rest: for seeing that it is no wall. */
    val rock: Picture = Picture(width, height).also { rockFace(it) }

    /** The front, its lights at their brightest but the surfaces round them not yet warmed. */
    private val unlit: Picture =
        Picture(width, height).also { out ->
            out.draw(rock, 0, 0)
            ground(out)
            gate(out)
            jib(out)
            if (tiny) {
                lanternPost(out, min(width - 2, gateRight + 2), 1)
            } else {
                barrel(out, across(BARREL_AT))
                lanternPost(out, across(LEFT_POST_AT), 1)
                lanternPost(out, across(RIGHT_POST_AT), -1)
                forge(out)
                extras(out)
            }
            track(out)
            out.keptLow()
        }

    // ---- The surprises' places (#332) ----

    /** The jib's beam: its top row and the column of its end; the rope's column and the bucket's top row under it. */
    private val beamY = lintelTop - JIB_UP
    private val beamEnd = parked + cartWide / 2 + 1
    private val ropeX = beamEnd - PULLEY[0].length / 2 + PULLEY[0].length - 1
    private val bucketTop = cartY - BUCKET_ABOVE - BUCKET.size

    /** Where the critters come out from behind the gate's side onto the beam: the columns the gate hides them in. */
    private val critterFrom = gateRight - CRITTER[0].length + 1

    /** The gate's side over the beam, to hide the critters behind as they come out. */
    private val gateSide: Picture

    /** The bucket's front from its rim down, to hide the critters behind as they drop into it. */
    private val bucketFront: Picture
    private val bucketLeft = ropeX - BUCKET[0].length / 2

    /** The portal's post and the stone beside it as tall as the dwarf, to hide him behind as he comes out. */
    private val doorpost: Picture
    private val doorpostTop = stand - DWARF_WALK.size + 1

    override val layers: List<BackdropLayer>

    /** The columns of the portal's right post and the stone beside it: the cart rolls in behind them. */
    val jambColumns: IntRange = mouthRight..gateRight

    /** The post and the stone in those columns, as high as the cart, to lie over it as it rolls into the tunnel. */
    private val jamb: Picture

    init {
        val (farTop, far) = peaks().keptLow().cropped()
        val (ridgeTop, near) = ridge().keptLow().cropped()
        val whole = lit(unlit, IntArray(lights.size), 0, 0, width, height)
        jamb = Picture(jambColumns.last - jambColumns.first + 1, max(1, rail - cartY))
        for (y in 0 until jamb.height) {
            for (x in 0 until jamb.width) jamb[x, y] = whole[jambColumns.first + x, cartY + y]
        }
        gateSide = Picture(CRITTER[0].length, CRITTER.size)
        for (y in 0 until gateSide.height) {
            for (x in 0 until gateSide.width) gateSide[x, y] = whole[critterFrom + x, beamY - CRITTER.size + y]
        }
        bucketFront = Picture(BUCKET[0].length, BUCKET.size - BUCKET_RIM)
        for (y in 0 until bucketFront.height) {
            for (x in 0 until bucketFront.width) {
                bucketFront[x, y] = whole[bucketLeft + x, bucketTop + BUCKET_RIM + y]
            }
        }
        doorpost = Picture(jambColumns.last - jambColumns.first + 1, stand - doorpostTop + 1)
        for (y in 0 until doorpost.height) {
            for (x in 0 until doorpost.width) doorpost[x, y] = whole[jambColumns.first + x, doorpostTop + y]
        }
        val (frontTop, front) = whole.cropped()
        layers =
            listOf(
                BackdropLayer(farTop, far),
                BackdropLayer(ridgeTop, near),
                BackdropLayer(frontTop, front),
            )
    }

    // ---- What moves ----

    /** Each light's box: its reach round it, above the quiet bottom. */
    private val boxes: List<IntArray> =
        lights.map { light ->
            val x0 = max(0, light.x - light.reach)
            val y0 = max(top, light.y - light.reach)
            val x1 = min(width, light.x + light.reach + 1)
            val y1 = min(quiet, light.y + light.reach + 1)
            intArrayOf(x0, y0, max(1, x1 - x0), max(1, y1 - y0))
        }

    /** Each light in its looks, brightest first: its glass and the rock round it as it burns lower; one by day. */
    private val lightLooks: List<List<Picture>> =
        lights.indices.map { i ->
            val (x0, y0, w, h) = boxes[i]
            List(if (tones.night) LEVELS else 1) { level ->
                val levels = IntArray(lights.size)
                levels[i] = level
                lit(unlit, levels, x0, y0, w, h)
            }
        }

    /** The lanterns' looks, all of them: for finding them in a frame. */
    val lanternLooks: List<Picture> = lightLooks.filterIndexed { i, _ -> lights[i].colors === lanternLight }.flatten()

    /** The forge's fire's looks, brightest first. */
    val forgeLooks: List<Picture> = lightLooks.filterIndexed { i, _ -> lights[i].colors === fireLight }.flatten()

    /**
     * At dusk and at night, a spark as it rises and fades: a bright streak with a glowing tail, a shorter one, a
     * glowing speck, a dim one. None by day, when the forge only smokes.
     */
    val sparkLooks: List<Picture> =
        if (tiny || !tones.night) {
            emptyList()
        } else {
            val colors =
                mapOf(
                    'a' to tones.lamp(SPARK_LIGHT, 0xFF000000),
                    'b' to tones.lamp(0xFFF0A040, 0xFF000000),
                    'c' to tones.lamp(0xFFB85A24, 0xFF000000),
                    'd' to tones.lamp(0xFF7A3A1E, 0xFF000000),
                )
            listOf(listOf("a", "b", "c"), listOf("b", "c"), listOf("b"), listOf("c"), listOf("d")).map {
                picture(colors, *it.toTypedArray())
            }
        }

    /** By day, a puff of the forge's smoke as it rises, grows and thins out. */
    val smokeLooks: List<Picture> =
        if (tiny || tones.night) {
            emptyList()
        } else {
            val colors =
                mapOf(
                    's' to scenery(0xFFB4ACA4, MIDDLE),
                    'S' to scenery(0xFFD0CAC2, MIDDLE),
                    't' to scenery(0xFF8E8884, MIDDLE),
                )
            SMOKE.map { picture(colors, *it.toTypedArray()) }
        }

    /** The columns from [from] to [to], [speed] pixels a step at most, picking up speed and slowing to stop. */
    private fun eased(
        from: Int,
        to: Int,
        speed: Int,
    ): IntArray {
        val sign = if (to >= from) 1 else -1
        val list = mutableListOf<Int>()
        var x = from
        var v = 0
        while (x != to) {
            val left = abs(to - x)
            // As fast as it may go and still slow down a pixel a step to stop just there.
            v = (min(speed, v + 1) downTo max(1, v - 1)).firstOrNull { it * (it + 1) / 2 <= left } ?: max(1, v - 1)
            x += sign * min(v, left)
            list += x
        }
        return list.toIntArray()
    }

    /** The cart's legs while lively: into the tunnel, out of it and across past the right edge, and back. */
    private val cartLegs: List<IntArray> =
        if (tiny) {
            emptyList()
        } else {
            listOf(
                eased(parked, mouthLeft, ROLL_SPEED),
                eased(mouthLeft, width, ACROSS_SPEED),
                eased(width, parked, ACROSS_SPEED),
            )
        }

    /** The cart's looks at each column it stands at: lit by the lights it passes, darker in the tunnel. */
    private val cartAt: Map<Int, Picture> =
        run {
            val columns =
                if (tiny) {
                    emptySet()
                } else {
                    (
                        listOf(
                            parked,
                        ) + cartLegs.flatMap { it.toList() }
                    ).filter { it < width }.toSet()
                }
            val levels = IntArray(lights.size)
            columns.associateWith { x ->
                val sprite = cartSprites[(x / 2).mod(2)]
                val out = Picture(sprite.width, sprite.height)
                for (y in 0 until sprite.height) {
                    for (dx in 0 until sprite.width) {
                        out[dx, y] = inTunnel(warmedAt(sprite[dx, y], x + dx, cartY + y, levels), x + dx)
                    }
                }
                out
            }
        }

    /** The cart's looks, all of them: for finding it in a frame. */
    val cartLooks: List<Picture> = cartAt.values.toList()

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            lightLooks.forEachIndexed { i, looks ->
                val look = if (calm && tones.night) flicker(step, i, lights[i].colors === fireLight) else 0
                add(PlacedPicture(looks[look], boxes[i][0], boxes[i][1], FRONT))
            }
            val playing = surpriseAt(step, surprise, lively, SURPRISE_PERIOD, SURPRISE_SEED)
            critters(playing.age(CRITTERS, step))
            cart(if (lively) cartColumn(step) else parked)
            dwarf(playing.age(DWARF, step))
            if (calm) sparks(step, if (lively) LIVELY_SPARKS else CALM_SPARKS)
            if (calm) smoke(step, if (lively) LIVELY_PUFFS else CALM_PUFFS)
        }

    // ---- The surprises (#332) ----

    /** Its surprises, only where the gate has its jib: the critters on the beam and the dwarf. */
    override val surprises: Int get() = if (big) 2 else 0

    override fun surpriseSteps(index: Int): Int = if (index == CRITTERS) marchSteps else dwarfSteps

    private val critterFur = moonlit(0xFFC87838, 0xFF8C8CB0)
    private val critterFurLit = moonlit(0xFFE89A58, 0xFFA0A0C0)
    private val critterFace = moonlit(0xFFF4E0B8, 0xFFC8CCE0)
    private val critterFeet = moonlit(0xFF4A2C1C, 0xFF5A5A78)
    private val umbrella = moonlit(0xFFD04050, 0xFFA06A90)
    private val umbrellaLit = moonlit(0xFFF07080, 0xFFB0A0C0)
    private val stick = scenery(0xFF5A4030)

    private val critterColors =
        mapOf(
            'o' to critterFur,
            'O' to critterFurLit,
            'f' to critterFace,
            'e' to outline,
            'k' to critterFeet,
            'u' to umbrella,
            'U' to umbrellaLit,
            's' to stick,
        )

    /**
     * A tiny critter of our own, a round fuzzy one with a pale face: two strides to the right, falling, and floating
     * down under an umbrella.
     */
    val critterLooks: List<Picture> =
        listOf(CRITTER, CRITTER.dropLast(1) + CRITTER_STRIDE, CRITTER_FALLING, FLOATING).map {
            picture(critterColors, *it.toTypedArray())
        }

    /** The critters' march: along the beam to over the bucket, the drops, the last one's float and walk off. */
    private val overBucket = ropeX - CRITTER[0].length / 2
    private val beamWalk = (overBucket - critterFrom) * MARCH_SLOW
    private val tipWalk = (beamEnd + 1 - overBucket) * MARCH_SLOW
    private val dropRows = bucketTop + BUCKET_RIM - (beamY - CRITTER.size)
    private val dropSteps = HOP_STEPS + (dropRows + 1) * DROP_SLOW
    private val floatTop = beamY - critterLooks[FLOAT].height
    private val floatRows = max(0, stand - critterLooks[FLOAT].height + 1 - floatTop)
    private val landX = beamEnd + LAND_OUT
    private val lastStarts = (CRITTER_COUNT - 1) * CRITTER_GAP * MARCH_SLOW
    private val marchSteps =
        lastStarts + beamWalk + tipWalk + floatRows * FLOAT_SLOW + (width + 1 - landX) * MARCH_SLOW

    /**
     * The critters [t] steps after the first came out, if they did: a line of them marches out from behind the gate
     * along the jib's beam, and over the bucket on the rope each hops down into it; the last, with no room left, walks
     * on to the beam's tip, opens an umbrella and floats down to the ground, and walks off.
     */
    private fun MutableList<PlacedPicture>.critters(t: Long) {
        if (t !in 0 until marchSteps) return
        val onBeam = beamY - CRITTER.size
        var dropping = false
        repeat(CRITTER_COUNT) { i ->
            val own = t - i * CRITTER_GAP * MARCH_SLOW
            val last = i == CRITTER_COUNT - 1
            if (own >= 0) critter(own, onBeam, last)
            if (!last && own - beamWalk in 0 until dropSteps) dropping = true
        }
        // They drop in behind the bucket's front.
        if (dropping) add(PlacedPicture(bucketFront, bucketLeft, bucketTop + BUCKET_RIM, FRONT))
        // They come out from behind the gate's side.
        if (t < lastStarts + CRITTER[0].length * MARCH_SLOW) {
            add(PlacedPicture(gateSide, critterFrom, onBeam, FRONT))
        }
    }

    /** One critter [own] steps after it came out on the beam's top [onBeam]; [last] floats down instead. */
    private fun MutableList<PlacedPicture>.critter(
        own: Long,
        onBeam: Int,
        last: Boolean,
    ) {
        val striding = critterLooks[((own / STRIDE) % 2).toInt()]
        val walk = if (last) beamWalk + tipWalk else beamWalk
        if (own < walk) {
            add(PlacedPicture(striding, critterFrom + (own / MARCH_SLOW).toInt(), onBeam, FRONT))
            return
        }
        val after = own - walk
        if (!last) {
            // A hop up, then down into the bucket a row a step, sinking behind its front till it is all behind it.
            if (after < HOP_STEPS) {
                add(PlacedPicture(critterLooks[FALL], overBucket, onBeam - 1, FRONT))
            } else if (after < dropSteps) {
                val down = ((after - HOP_STEPS) / DROP_SLOW).toInt()
                add(PlacedPicture(critterLooks[FALL], overBucket, onBeam + down, FRONT))
            }
            return
        }
        val floating = floatRows.toLong() * FLOAT_SLOW
        if (after < floating) {
            val down = (after / FLOAT_SLOW).toInt()
            val sway = ((after / FLOAT_SWAY) % 2).toInt()
            val x = beamEnd + (LAND_OUT * down) / max(1, floatRows) + sway - 1
            add(PlacedPicture(critterLooks[FLOAT], x, floatTop + down, FRONT))
        } else {
            val x = landX + ((after - floating) / MARCH_SLOW).toInt()
            add(PlacedPicture(striding, x, stand - CRITTER.size + 1, FRONT))
        }
    }

    private val beard = moonlit(0xFFD8D2C4, 0xFFB0B4C8)
    private val beardShade = scenery(0xFFA8A296)
    private val skin = moonlit(0xFFE8B08A, 0xFFB0A8B8)
    private val tunic = moonlit(0xFFA84838, 0xFF7A6A90)
    private val tunicLit = moonlit(0xFFC86048, 0xFF8A8AA8)
    private val belt = moonlit(0xFF4A3020, 0xFF5A5470)

    /** [argb] as deep in the tunnel's dark as its mouth: for the dwarf as he comes out of it. */
    private fun dimmed(argb: Int): Int =
        if (argb == 0) 0 else SkySprites.mix(Color(argb), Color(tunnelDeep), TUNNEL_DIM).toArgb()

    /**
     * A dwarf of our own: a round iron helmet, a long pale beard, a red tunic and a belt, a pickaxe held up in front:
     * two strides to the right, the pick raised high, and all three dim in the tunnel.
     */
    val dwarfLooks: List<Picture> =
        run {
            val colors =
                mapOf(
                    'h' to ironLit,
                    'H' to beard,
                    'i' to ironLit,
                    'w' to wood,
                    's' to skin,
                    'e' to outline,
                    'b' to beard,
                    'B' to beardShade,
                    'c' to tunic,
                    'C' to tunicLit,
                    'l' to belt,
                    'k' to woodDark,
                )
            val looks =
                listOf(DWARF_WALK, DWARF_WALK.dropLast(2) + DWARF_STRIDE, DWARF_RAISE).map {
                    picture(colors, *it.toTypedArray())
                }
            looks +
                looks.map { look ->
                    Picture(look.width, look.height, IntArray(look.pixels.size) { dimmed(look.pixels[it]) })
                }
        }

    /** How long the dwarf's walk lasts: out of the tunnel, a stop to raise his pick, and on off the right edge. */
    private val dwarfFrom = mouthLeft + 1
    private val dwarfStop = beamEnd + DWARF_STOP
    private val dwarfSteps = (width + 1 - dwarfFrom) * DWARF_SLOW + DWARF_PAUSE

    /**
     * The dwarf [t] steps after he set out, if he did: he walks out of the dark tunnel, in behind the portal's post and
     * in front of the cart, stops past it and raises his pick, and walks on off to the right.
     */
    private fun MutableList<PlacedPicture>.dwarf(t: Long) {
        if (t !in 0 until dwarfSteps) return
        val toStop = (dwarfStop - dwarfFrom).toLong() * DWARF_SLOW
        val walked =
            when {
                t < toStop -> t
                t < toStop + DWARF_PAUSE -> toStop
                else -> t - DWARF_PAUSE
            }
        val x = dwarfFrom + (walked / DWARF_SLOW).toInt()
        val pose =
            when {
                t in toStop + DWARF_PAUSE / 4 until toStop + DWARF_PAUSE * 3 / 4 -> 2
                t in toStop until toStop + DWARF_PAUSE -> 0
                else -> ((walked / STRIDE) % 2).toInt()
            }
        val dark = x + dwarfLooks[0].width / 2 < mouthRight
        val look = dwarfLooks[pose + if (dark) 3 else 0]
        add(PlacedPicture(look, x, stand - look.height + 1, FRONT))
        if (x + look.width > jambColumns.first && x <= jambColumns.last) {
            add(PlacedPicture(doorpost, jambColumns.first, doorpostTop, FRONT))
        }
    }

    /**
     * How low light [i] burns at [step]: mostly bright, now and then a look lower, never jumping more than a look; the
     * forge's fire breathes a little faster and lower than the lanterns.
     */
    private fun flicker(
        step: Long,
        i: Int,
        fire: Boolean,
    ): Int {
        val t = step.toDouble() / (if (fire) FIRE_SLOW else FLICKER_SLOW) + i * PHASE
        val v = FLICKER_WAVES.sumOf { (speed, size) -> sin(t * speed) * size }
        return (if (fire) FIRE_LEVELS else FLICKER_LEVELS).count { v > it }
    }

    /** Where the cart is at [step] while lively: parked a while, then in, out and across, away a while, and back. */
    private fun cartColumn(step: Long): Int? {
        var t = step % CART_PERIOD - CART_REST
        if (t < 0) return parked
        cartLegs.forEachIndexed { k, leg ->
            if (t < leg.size) return leg[t.toInt()]
            t -= leg.size
            if (t < CART_WAITS[k]) return leg.last()
            t -= CART_WAITS[k]
        }
        return parked
    }

    /** The cart at column [x], if it is in sight there. */
    private fun MutableList<PlacedPicture>.cart(x: Int?) {
        val look = x?.let { cartAt[it] } ?: return
        add(PlacedPicture(look, x, cartY, FRONT))
        // Rolling into the tunnel, it goes in behind the portal's post.
        if (x + look.width > jambColumns.first &&
            x <= jambColumns.last
        ) {
            add(PlacedPicture(jamb, jambColumns.first, cartY, FRONT))
        }
    }

    /** Sparks rising from the chimney, [count] at most at a time: each rises, drifts and fades out. */
    private fun MutableList<PlacedPicture>.sparks(
        step: Long,
        count: Int,
    ) {
        val rise = chimneyTop - top - SPARK_HEAD
        if (sparkLooks.isEmpty() || rise < 2) return
        repeat(count) { i ->
            val n = i.toLong()
            val period = SPARK_PERIOD + hash(SPARK_PERIOD, n, 1)
            val t = (step + hash(period, n, 2)) % period
            val life = min(rise * SPARK_SLOW, SPARK_LIFE + hash(SPARK_LIFE_SPREAD, n, 3))
            if (t >= life) return@repeat
            val sway = sin(2 * PI * t / (SPARK_SWAY + hash(SPARK_SWAY, n, 4)) + n) * SPARK_SWING
            val wind = t / SPARK_DRIFT * (if (hash(2, n, 5) == 0) 1 else -1)
            val x = chimneyX - 1 + hash(max(1, chimneyWide - 2), n, 6) + (sway + wind).roundToInt()
            val look = sparkLooks[min(sparkLooks.size - 1, (t * sparkLooks.size / life).toInt())]
            // Its head rises steadily, however long its tail.
            add(PlacedPicture(look, x, chimneyTop - SPARK_HEAD - (t / SPARK_SLOW).toInt(), FRONT))
        }
    }

    /** By day, puffs of smoke rising from the chimney, [count] at most at a time, drifting and thinning out. */
    private fun MutableList<PlacedPicture>.smoke(
        step: Long,
        count: Int,
    ) {
        val rise = chimneyTop - top - SMOKE_TALL
        if (smokeLooks.isEmpty() || rise < 2) return
        repeat(count) { i ->
            val n = i.toLong()
            val life = min(rise * SMOKE_SLOW, SMOKE_LIFE)
            val period = life + hash(SMOKE_WAIT, n, 1)
            val t = (step + i * period / count) % period
            if (t >= life) return@repeat
            val look = smokeLooks[min(smokeLooks.size - 1, (t * smokeLooks.size / life).toInt())]
            val sway = sin(2 * PI * t / SMOKE_SWAY + n) * SMOKE_SWING
            val x = chimneyX + (t / SMOKE_DRIFT).toInt() + sway.roundToInt() - look.width / 2
            add(PlacedPicture(look, x, chimneyTop - 1 - (t / SMOKE_SLOW).toInt() - look.height + 1, FRONT))
        }
    }

    private companion object {
        const val QUIET_SHARE = 0.08f
        const val MIN_QUIET = 3
        const val PERCENT = 100f

        const val TINY_WIDTH = 30
        const val TINY_ROOM = 18
        const val BIG_WIDTH = 100
        const val BIG_ROOM = 64

        /** The scene keeps to this many columns in the middle of a wide screen. */
        const val MAX_SCENE = 160

        /** A horizon this bright (the "Night" gradient's) lights the edges with all of the moon's light. */
        const val MOONLIT_HORIZON = 0.1f
        const val LEAST_MOONLIGHT = 0.4f

        const val LANTERN_LIGHT = 0xFFFFCC66L
        const val FORGE_LIGHT = 0xFFFFC070L
        const val SPARK_LIGHT = 0xFFFFE6A0L
        const val LANTERN_STRENGTH = 1f
        const val FORGE_STRENGTH = 1f

        /** At dusk the lights warm the rock this much less than at night. */
        const val DUSK_GLOW = 0.5f
        const val LANTERN_REACH = 11
        const val SMALL_REACH = 6
        const val TINY_REACH = 3
        const val FORGE_REACH = 16
        const val SMALL_FORGE_REACH = 9

        /** The glow round a light: rings out to these shares of its reach, each this much of its colour. */
        val GLOW_RINGS = listOf(0.34f, 0.62f, 1f)
        val GLOW_AMOUNTS = listOf(0.3f, 0.17f, 0.08f)

        /** The glow is a little flatter than round: rows count this much more than columns. */
        const val GLOW_FLAT = 1.25f

        /** A light's looks, and how much of its glow each has. */
        const val LEVELS = 3
        val LEVEL_GAINS = listOf(1f, 0.7f, 0.45f)
        const val FLICKER_SLOW = 12.0
        const val FIRE_SLOW = 7.0
        const val PHASE = 2.3
        val FLICKER_WAVES = listOf(1.0 to 0.5, 2.7 to 0.3, 5.3 to 0.2)
        val FLICKER_LEVELS = listOf(0.45, 0.75)
        val FIRE_LEVELS = listOf(0.2, 0.6)

        const val WRAPS = 2
        const val NOISE = 1000
        const val FIELD_OFFSET = 64f

        /** The mountains: sharp-crested noise in broad masses, shoulders on them and a jagged edge. */
        const val RANGE_BIG = 0.56f
        const val RANGE_MID = 0.26f
        const val RANGE_SMALL = 0.12f
        const val RANGE_FINE = 0.06f
        const val FAR_CUT = 0.3f
        const val NEAR_CUT = 0.05f
        const val SHOULDERS = 3
        const val SPURS = 7
        const val JAGS = 17
        const val NICKS = 47
        const val NICK = 0.05f
        const val SLOPE_SPAN = 2
        const val SPUR_LEAN = 0.3f
        const val SPUR_SWAY = 0.6f
        const val HALF_LIT = 0.02f
        const val GULLY_LEAN = 0.35f
        const val GULLIES = 17
        const val GULLY = 0.83f
        const val SNOW_LINE = 0.7f
        const val SUMMIT = 0.8f
        const val FOOT_HAZE = 0.5f
        const val FOOT_RAGGED = 4
        const val FAR_HAZE = 0.44f

        /** The far range keeps its colour up to this saturation, and this much of what the haze adds beyond it. */
        const val MUTE_FROM = 0.3f
        const val MUTE_KEEP = 0.2f
        const val NEAR_HAZE = 0.28f
        const val FOOT_HAZING = 0.12f
        const val PEAKS_BASE = 0.42f
        const val FAR_TALL = 0.95f
        const val FAR_CELL = 70
        const val FAR_SEED = 21L
        const val RIDGE_BASE = 0.38f
        const val NEAR_TALL = 0.7f
        const val NEAR_CELL = 38
        const val NEAR_SEED = 31L

        /** The rock from its lightest tone to its darkest; the crest's rim. */
        val ROCK =
            listOf(0xFF9C948AL, 0xFF878077L, 0xFF746D66L, 0xFF645E59L, 0xFF55504DL, 0xFF484342L, 0xFF3B3738L)
        const val ROCK_RIM = 0xFFA49C92L

        /** The rock's haze at its foot, up its face and at its top; where up the face (0 at its top) each starts. */
        val ROCK_HAZES = listOf(NEAR, 0.14f, 0.2f)
        val HAZE_ROWS = listOf(0.62f, 0.3f)
        const val HAZE_WIDE = 14
        const val HAZE_TALL = 6
        const val HAZE_RAGGED = 0.3f

        /** The light on the rock: down the face and across it, its masses, runnels and grain; its tones' bounds. */
        const val LIGHT_TOP = 0.74f
        const val LIGHT_DOWN = 0.3f
        const val LIGHT_ACROSS = 0.12f
        const val MASSES = 0.3f
        const val MASS_WIDE = 26
        const val MASS_TALL = 17
        const val RUNNELS = 0.18f
        const val RUNNEL_WIDE = 5
        const val RUNNEL_TALL = 15
        const val RUNNEL_SLANT = 3f
        const val GRAIN = 0.05f
        const val GRAIN_WIDE = 3
        const val GRAIN_TALL = 2
        const val TINY_GRAIN = 2.5f
        const val TOP_LIT = 2
        const val EDGE_LIGHT = 0.1f
        val LIGHTS = listOf(0.84f, 0.71f, 0.58f, 0.45f, 0.33f, 0.21f)

        /** The rock's shape: its crest is at most this far down the screen; how much of its height it stands. */
        const val CREST_HIGH = 0.64f
        val SHAPE =
            listOf(
                -0.2f to 0.7f,
                0.02f to 0.84f,
                0.16f to 0.94f,
                0.3f to 0.86f,
                0.44f to 0.8f,
                0.55f to 0.52f,
                0.63f to 0.36f,
                0.73f to 0.5f,
                0.87f to 0.76f,
                1.02f to 0.64f,
                1.2f to 0.82f,
            )
        const val SHAPES_BEYOND = 6
        const val SHAPE_STEP = 0.22f
        const val SHAPE_LOW = 0.38f
        const val SHAPE_SPREAD = 55
        const val CREST_WAVE = 11
        const val CREST_SWAY = 0.06f
        const val NOTCH_EVERY = 22
        const val NOTCH_WIDE = 3
        const val NOTCH_DEEP = 4
        const val TOOTH = 3
        const val CREST_CLEAR = 2

        const val STRATA_EVERY = 45
        const val STRATA_SHORT = 10
        const val STRATA_LONG = 26
        const val STRATA_DIPS = 9
        const val STRATA_DIP = 12f
        const val STRATA_GAPS = 4
        const val STRATA_BEND = 5
        const val STRATA_BENDING = 20f
        const val LEDGE_EVERY = 55
        const val LEDGE_SHORT = 7
        const val LEDGE_LONG = 13
        const val LEDGE_DIPS = 5
        const val LEDGE_DIP = 10f
        const val CRACK_EVERY = 29
        const val CRACK_LONG = 0.18f
        const val CRACK_SPREAD = 26
        const val CRACK_WANDER = 3
        const val CRACK_FORKS = 11
        const val FORK_LONG = 3
        const val FOOT = 5
        const val SMALL_FOOT = 3
        const val SCREE_TALL = 3
        const val BOULDER_EVERY = 26
        const val SMALL_BOULDER_EVERY = 18
        const val BOULDER = 3
        const val SMALL_BOULDER = 2
        const val TUFTS = 7

        /** Small pines up on the crags: where across, and how tall. */
        val PINES = listOf(0.2f, 0.47f, 0.93f, -0.3f, 1.3f)
        const val PINE_TALL = 9
        const val PINE_SPREAD = 5
        const val PINE_LEAST = 5
        const val VEIN_AT = 0.06f
        const val VEIN_DOWN = 0.3f
        const val VEIN_LONG = 26
        const val SMALL_VEIN_LONG = 12
        const val VEIN_DIP = 0.12f
        const val VEIN_WAVE = 4f
        const val VEIN_SWING = 1.2
        const val VEIN_FLECKS = 6

        /** The gems in the rock: where across, how far down from the crags, and whether red or teal. */
        val GEMS = listOf(Triple(0.08f, 0.45f, false), Triple(0.62f, 0.2f, true), Triple(0.86f, 0.12f, false))

        const val GATE_AT = 0.5f
        const val TINY_GATE_AT = 0.32f
        const val STEPS = 2
        const val STEP_TALL = 2
        const val STEP_IN = 3
        const val KEYSTONE_UP = 3
        const val KEY_HALF = 3
        const val COURSE = 4
        const val SMALL_COURSE = 3
        const val BLOCK = 7
        const val SMALL_BLOCK = 5
        const val TUNNEL_INSET = 3
        const val TUNNEL_FADE = 0.85f
        const val FADE_STEPS = 5
        const val BAND_EVERY = 7
        const val KNOTS = 9
        const val BRACE = 4

        const val CART_GAP = 3
        const val SMALL_CART_GAP = 2
        const val JIB_UP = 2
        const val JIB_BRACE = 5
        const val BUCKET_ABOVE = 3

        const val BARREL_AT = 0.1f
        const val PICK_OVER = 3
        const val LEFT_POST_AT = 0.03f
        const val RIGHT_POST_AT = 0.68f
        const val FORGE_AT = 0.76f
        const val EXTRA_GAP = 64
        const val SMALL_EXTRA_GAP = 44
        const val EXTRA_PROP = 6
        const val POST_TALL = 24
        const val SMALL_POST_TALL = 12
        const val TINY_POST_TALL = 4
        const val ARM = 4
        const val SMALL_ARM = 2

        const val FURNACE_WIDE = 17
        const val FURNACE_TALL = 13
        const val SMALL_FURNACE_WIDE = 9
        const val SMALL_FURNACE_TALL = 7
        const val CHIMNEY_WIDE = 5
        const val SMALL_CHIMNEY_WIDE = 3
        const val CHIMNEY_TALL = 13
        const val SMALL_CHIMNEY_TALL = 5
        const val FIRE_WIDE = 7
        const val FIRE_TALL = 5
        const val SMALL_FIRE_WIDE = 3
        const val SMALL_FIRE_TALL = 3
        const val ANVIL_GAP = 2
        const val HOOP = 3
        const val FURNACE_COURSE = 4
        const val SMALL_FURNACE_COURSE = 3
        const val FURNACE_BLOCK = 6

        /** Room over the chimney for the sparks to rise. */
        const val SPARK_ROOM = 12
        const val SMALL_SPARK_ROOM = 6

        const val PEBBLES = 9
        const val SLEEPER_EVERY = 6
        const val SLEEPER_WIDE = 4
        const val SMALL_SLEEPER_EVERY = 4
        const val SMALL_SLEEPER_WIDE = 2

        /** The front layer: the lights, the cart and the sparks go over it. */
        const val FRONT = 2

        /** The cart: how fast it rolls into the tunnel, and out and across; one round while lively. */
        const val ROLL_SPEED = 2
        const val ACROSS_SPEED = 3
        const val CART_PERIOD = 900L
        const val CART_REST = 200L

        /** After each leg the cart waits: hidden in the tunnel, away past the right edge, parked by the gate. */
        val CART_WAITS = listOf(90L, 160L, 0L)

        const val SPARK_HEAD = 3
        const val CALM_PUFFS = 2
        const val LIVELY_PUFFS = 4
        const val SMOKE_TALL = 3
        const val SMOKE_SLOW = 3
        const val SMOKE_LIFE = 48
        const val SMOKE_WAIT = 30
        const val SMOKE_SWAY = 40
        const val SMOKE_SWING = 1.2
        const val SMOKE_DRIFT = 10
        val SMOKE =
            listOf(
                listOf("S"),
                listOf("Ss"),
                listOf(".S.", "Sss"),
                listOf(".Ss.", "Ssss", ".ss."),
                listOf(".ts.", "tsst", ".tt."),
                listOf(".t..", "t.tt", ".t.."),
            )
        const val CALM_SPARKS = 5
        const val LIVELY_SPARKS = 11
        const val SPARK_PERIOD = 40
        const val SPARK_LIFE = 18
        const val SPARK_LIFE_SPREAD = 12
        const val SPARK_SLOW = 2
        const val SPARK_SWAY = 14
        const val SPARK_SWING = 1.3
        const val SPARK_DRIFT = 9

        val SIGN =
            listOf(
                "ooooooooooo",
                "oWWWWWWWWWo",
                "onwwwrwwwno",
                "owwwrwrwwdo",
                "owwrwrwrwdo",
                "owwwwrwwwdo",
                "ooooooooooo",
            )
        val PULLEY = listOf(".oo.", "oIio", "oihi", ".oo.")

        /**
         * The surprises (#332): their indices, how often one comes while lively, each in turn (a few times an hour),
         * and when in that time.
         */
        const val CRITTERS = 0
        const val DWARF = 1
        const val SURPRISE_PERIOD = 3_600L
        const val SURPRISE_SEED = 47L

        /**
         * The critters: how many, how far apart, steps a pixel, steps a stride, steps up in its hop and steps a row as
         * one drops, steps a row as the last floats and every how many it sways, how far out from the beam it lands;
         * their looks' indices.
         */
        const val CRITTER_COUNT = 4
        const val CRITTER_GAP = 6
        const val MARCH_SLOW = 2
        const val STRIDE = 4L
        const val HOP_STEPS = 2
        const val DROP_SLOW = 1
        const val BUCKET_RIM = 2
        const val FLOAT_SLOW = 3
        const val FLOAT_SWAY = 6L
        const val LAND_OUT = 5
        const val FALL = 2
        const val FLOAT = 3

        /** A tiny round critter facing right: its fuzz, its pale face and eye, its feet; another stride; hopping down. */
        val CRITTER = listOf(".OO.", "Oofe", "oooo", "k..k")
        val CRITTER_STRIDE = listOf(".kk.")
        val CRITTER_FALLING = listOf("kOOk", "Oofe", "oooo", ".kk.")

        /** The last critter under its umbrella, holding its stick. */
        val FLOATING =
            listOf(
                "..UUU..",
                ".UuuuU.",
                "uuuuuuu",
                "u..s..u",
                "...s...",
                "..OOs..",
                "..Oofe.",
                "..oooo.",
                "..k..k.",
            )

        /**
         * The dwarf: steps a pixel; how far past the jib's end he stops and for how long; how dim he is in the tunnel.
         * His looks facing right: walking with the pick held up in front, another stride, the pick raised high.
         */
        const val DWARF_SLOW = 2
        const val DWARF_STOP = 4
        const val DWARF_PAUSE = 32
        const val TUNNEL_DIM = 0.6f
        val DWARF_WALK =
            listOf(
                "...........",
                "......iii..",
                "..hhhi.w.i.",
                ".hHhhh.w...",
                ".hhhhhhw...",
                "..ssse.w...",
                "..bbbsbw...",
                ".CbbbbbsC..",
                ".cCbbbcwc..",
                ".cllllcw...",
                "..cc.cc....",
                ".kk...kk...",
            )
        val DWARF_STRIDE = listOf("...ccc.....", "...kkkk....")
        val DWARF_RAISE =
            listOf(
                "......iii..",
                ".....i.w.i.",
                "..hhh..w...",
                ".hHhhh.w...",
                ".hhhhhhw...",
                "..ssse.w...",
                "..bbbsbs...",
                ".CbbbbbC...",
                ".cCbbbcc...",
                ".cllllc....",
                "..cc.cc....",
                ".kk..kk....",
            )
        val BUCKET = listOf(".iii.", "i...i", "oRrRo", "oWwdo", "oWwdo", ".ooo.")
        val LANTERN = listOf("..k..", ".ooo.", "o212o", "o101o", "o212o", ".ooo.", "..o..")
        val SMALL_LANTERN = listOf(".o.", "o0o", "o1o", ".o.")
        val BARREL =
            listOf(
                ".ooooo.",
                "oWwwwdo",
                "oIiiiio",
                "oWwwwdo",
                "oWwwwdo",
                "oWwwwdo",
                "oIiiiio",
                "oWwwwdo",
                ".ooooo.",
            )
        val SMALL_BARREL = listOf(".ooo.", "oWwdo", "oIiio", "oWwdo", ".ooo.")
        val PICK =
            listOf(
                ".oIIIo...",
                "oIo.h.oi.",
                "Io..h..oi",
                "o...h...o",
                ".....h...",
                ".....h...",
                ".....h...",
                "......h..",
                "......h..",
                "......h..",
                ".......h.",
                ".......h.",
            )
        val ORE_PILE = listOf("....oRo...", "..oRrrGRo.", ".oRrqRrrqo", "oqrRrrqrRo")
        val SMALL_ORE_PILE = listOf(".oRo.", "oRrGo", "oqrRo")
        val CRATE = listOf("ooooooooo", "oRrgrRGro", "oWwwwwwdo", "owWwwwdwo", "oWwwwwwdo", "ooooooooo")
        val BELLOWS =
            listOf(
                "ww.oooo.....",
                "..oWWWWoo...",
                ".olLlLlLLoo.",
                ".olLlLlLLLii",
                ".olLlLlLLoo.",
                "..oddddoo...",
                "ww.oooo.....",
            )
        val ANVIL =
            listOf(
                "...oooooooo.",
                "oIIIIIIIIIIo",
                ".ooiiiiiiko.",
                "....oiiko...",
                "...oiiiiko..",
                "...oWwwwdo..",
                "...oWwwwdo..",
                "...owwwwdo..",
            )
        val SMALL_ANVIL = listOf("IIIIi", ".iik.", ".Wwd.", ".Wwd.")

        /** The cart, its wheels' hubs as x: their spokes turn as it rolls. */
        val CART =
            listOf(
                ".......oRGo.......",
                ".....oqRrRgRo.....",
                "...oqrRrRrrvVro...",
                ".ooIIIIIIIIIIIIoo.",
                ".oWwwwiwwwwiwwwdo.",
                "..oWwwiwwwwiwwdo..",
                "..oWwwiwwwwiwwdo..",
                "...oooooooooooo...",
                "...oxxo....oxxo...",
                "...oxxo....oxxo...",
                "....oo......oo....",
            )
        val SMALL_CART =
            listOf(
                "...RrG....",
                "oIIIIIIIIo",
                "oWwiwwiwdo",
                ".oWiwwido.",
                "..oooooo..",
                ".oxxooxxo.",
                "..oo..oo..",
            )
    }
}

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
 * The mine (#309), as the cave levels of classic games have it, with a dwarven air: far off hazy peaks and a nearer
 * rocky ridge; in front a craggy rock face of tilted strata, broken into blocks and split by cracks, with a vein of
 * gold and a few gems in it and pines on its crags. A gate of dressed stone with a stepped top frames a timbered
 * portal with a burnt rune on a sign over it, its dark tunnel going deep into the rock; rails on sleepers run out of
 * it, and a mine cart heaped with ore and a glint of gems stands on them under a jib with a pulley and a bucket on a
 * rope. Lanterns hang from posts; a barrel with a pick leaning on it stands by the gate, and a small stone forge with
 * a chimney, a bellows and an anvil on a stump glows warm by the rails. Wide screens get a boarded-up old adit, more
 * lanterns, crates and heaps of ore. At dusk and at night the lanterns and the forge light up the rock round them; on
 * a dark night an unseen moon catches the crags' edges. By day nothing is lit.
 *
 * - Still: one picture, the cart parked by the gate.
 * - Calm: the lanterns flicker softly and the forge's fire breathes, at dusk and at night only; sparks rise from the
 *   chimney, drift and fade (by day, when sparks would not show, puffs of smoke rise instead).
 * - Lively: more sparks; now and then the cart rolls back into the tunnel, comes out again and rolls on across, and
 *   later comes back to stand by the gate; the far peaks and the ridge drift.
 *
 * Every picture is drawn once at construction; a frame only places them. Our own drawing: no game's or film's mine,
 * characters or art.
 */
internal class Mine(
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

    private val outline = scenery(0xFF1A1418)
    private val rockLit = moonlit(0xFF9E8E7E, 0xFF6A7898)
    private val rockTop = moonlit(0xFF86786A, 0xFF2C3044)
    private val rockLight = scenery(0xFF76695E)
    private val rockBody = listOf(scenery(0xFF675A52), scenery(0xFF62564F))
    private val rockLow = scenery(0xFF554A46)
    private val rockShade = scenery(0xFF463C3C)
    private val rockDark = scenery(0xFF2A2226)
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

    private val farPeak = scenery(0xFF5C5672, FAR)
    private val farPeakLit = moonlit(0xFF706A88, 0xFF3E4668, FAR)
    private val farSnow = moonlit(0xFF9C9AB4, 0xFF5E6890, FAR)
    private val ridgeBody = scenery(0xFF4C4452, MIDDLE)
    private val ridgeLit = moonlit(0xFF62586A, 0xFF3A4060, MIDDLE)
    private val ridgeFir = scenery(0xFF2E3634, MIDDLE)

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

    /**
     * A peak [tall] rows high and [half] wide each way: its slopes jagged, lit on its left and shaded on its right,
     * snow on its top when it is tall enough.
     */
    private fun peak(
        tall: Int,
        half: Int,
        seed: Long,
        snow: Int?,
    ): Picture {
        val out = Picture(half * 2 + 1, tall)
        val snowLine = tall / SNOW_SHARE
        for (dx in -half..half) {
            val slope = 1f - abs(dx).toFloat() / (half + 1)
            val jag = if (abs(dx) > 1) hash(JAG, seed, (dx / 2).toLong()) - JAG / 2 else 0
            val h = (tall * slope).roundToInt() + jag
            for (y in max(0, tall - h) until tall) {
                val fromTop = y - (tall - h)
                out[dx + half, y] =
                    when {
                        snow != null && y < snowLine && fromTop < SNOW_DEPTH + hash(2, seed, dx.toLong(), 1) -> snow
                        dx <= 0 -> farPeakLit
                        else -> farPeak
                    }
            }
        }
        return out
    }

    /** The far peaks' foot. */
    private val peaksBase = floor - (room * PEAKS_BASE).roundToInt()

    /** Far off, hazy peaks over the whole width, all coming round it, so they drift without a seam. */
    private fun peaks(): Picture {
        val out = Picture(width, height)
        for (y in peaksBase until floor) for (x in 0 until width) out[x, y] = farPeak
        if (tiny) return out
        val gap = if (big) PEAK_GAP else SMALL_PEAK_GAP
        val count = max(1, width / gap)
        val most = peaksBase - top
        repeat(count) { i ->
            val n = i.toLong()
            val tall = max(2, (most * (PEAK_LOW + hash(PEAK_SPREAD, n, 1) / PERCENT)).roundToInt())
            val half = max(3, (tall * PEAK_WIDE).roundToInt() + hash(3, n, 2))
            val p = peak(tall, half, n, if (tall > most * SNOWY) farSnow else null)
            val x = i * width / count + hash(max(1, gap / 3), n, 3)
            wrapped(out, p, x - half, peaksBase - p.height + 1)
        }
        return out
    }

    /** A nearer rocky ridge, lower, rolling round the width in whole waves, a few firs on it. */
    private fun ridge(): Picture {
        val out = Picture(width, height)
        val baseRow = floor - (room * RIDGE_BASE).roundToInt()
        val waves = max(1, width / RIDGE_PERIOD)
        val swell = if (big) RIDGE_SWELL else SMALL_RIDGE_SWELL
        val crestOf =
            IntArray(width) { x ->
                val a = 2 * PI * x * waves / width
                baseRow - swell - (sin(a) * swell + sin(3 * a + 1) * swell / 3).roundToInt()
            }
        for (x in 0 until width) {
            for (y in crestOf[x] until floor) out[x, y] = ridgeBody
            out[x, crestOf[x]] = ridgeLit
        }
        if (!tiny) {
            val count = max(1, width / FIR_GAP)
            repeat(count) { i ->
                val n = i.toLong()
                val x = i * width / count + hash(FIR_GAP / 2, n, 1)
                val tall = (if (big) FIR_TALL else SMALL_FIR_TALL) + hash(FIR_SPREAD, n, 2)
                val half = tall / 3
                val fir = Picture(half * 2 + 1, tall)
                for (y in 0 until tall) {
                    val reach = (y + 1) * half / tall + if (y % 2 == 1) 0 else -1
                    for (dx in -max(0, reach)..max(0, reach)) fir[half + dx, y] = ridgeFir
                }
                val foot = (0 until fir.width).maxOf { dx -> crestOf[(x - half + dx).mod(width)] }
                wrapped(out, fir, x - half, foot - tall + 2)
            }
        }
        return out
    }

    // ---- The rock face ----

    /** How high, in rows over the ground, the rock face stands at column [x], before its crags. */
    private fun profile(x: Int): Float {
        val u = (x - sceneLeft).toFloat() / sceneWide
        val share =
            when {
                u < FACE_END -> {
                    FACE_HIGH + (sin(u * FACE_WAVE) * FACE_SWELL).toFloat()
                }

                u < SHOULDER_FROM -> {
                    val t = (u - FACE_END) / (SHOULDER_FROM - FACE_END)
                    FACE_HIGH + (sin(FACE_END * FACE_WAVE) * FACE_SWELL).toFloat() * (1 - t) +
                        (SHOULDER_HIGH - FACE_HIGH) * t
                }

                u < CRAG_FROM -> {
                    SHOULDER_HIGH
                }

                u < CRAG_TO -> {
                    SHOULDER_HIGH + (FAR_CRAG - SHOULDER_HIGH) * (u - CRAG_FROM) / (CRAG_TO - CRAG_FROM)
                }

                else -> {
                    FAR_CRAG
                }
            }
        return (back - top) * share
    }

    /**
     * The rock face's top in each column, tall on the left and a lower shoulder on the right: blocky crags with
     * flat or leaning tops, a narrow spire now and then, steep short drops between them.
     */
    private val crest: IntArray =
        run {
            val step = if (big) CRAG_STEP else SMALL_CRAG_STEP
            val points = mutableListOf<Pair<Int, Float>>()
            var x = -step * 3
            var k = 0L
            while (x < width + step * 3) {
                val spire = hash(SPIRE_CHANCE, k, 3) == 0
                val w = if (spire) SPIRE_WIDE + hash(2, k, 6) else step + hash(step, k, 1)
                val jitter = (hash(CRAG_JITTERS, k, 2) - CRAG_JITTERS / 2) * room * CRAG_JITTER
                val h = profile(x + w / 2) + jitter + if (spire) room * SPIRE else 0f
                points += x to h
                points += (x + w) to h + hash(3, k, 7) - 1
                x += w + 1 + hash(2, k, 4)
                k++
            }
            val highest = top + if (tiny) 0 else CREST_CLEAR
            IntArray(width) { c ->
                val after = points.indexOfFirst { it.first > c }
                val (x0, h0) = points[after - 1]
                val (x1, h1) = points[after]
                val h = h0 + (h1 - h0) * (c - x0) / (x1 - x0)
                (back - h).roundToInt().coerceIn(highest, back - 2)
            }
        }

    /** The strata's boundaries in tilted rows, from the ground up: band k lies from boundary k + 1 to k. */
    private val bands: IntArray =
        run {
            val list = mutableListOf<Int>()
            var t = floor + width / STRATA_SLOPE + sizes.band
            var k = 0L
            while (t > top - sizes.band * 2) {
                list += t
                t -= sizes.band + hash(sizes.bandSpread, k, 5)
                k++
            }
            list += t
            list.toIntArray()
        }

    /** Which band the tilted row [t] lies in, counting from the ground up. */
    private fun bandOf(t: Int): Int {
        var k = 0
        while (k < bands.size - 2 && t < bands[k + 1]) k++
        return k
    }

    /** How far the strata's lines step up or down at each column, a row at a time, so no ledge is ruled straight. */
    private val wobble: IntArray =
        run {
            val out = IntArray(width)
            var x = 0
            var at = 0
            var k = 0L
            while (x < width) {
                val run = WOBBLE_RUN + hash(WOBBLE_RUN, k, 10)
                for (c in x until min(width, x + run)) out[c] = at
                at = (at + hash(3, k, 11) - 1).coerceIn(-1, 1)
                x += run
                k++
            }
            out
        }

    /** The tilted row of [x], [y]: the strata dip a row every [STRATA_SLOPE] columns to the left. */
    private fun tilted(
        x: Int,
        y: Int,
    ): Int = y + x / STRATA_SLOPE + wobble[x]

    /** Where each of the rock's buttresses starts, from the left: deep fissures part them. */
    private val pillars: IntArray =
        run {
            val least = if (big) PILLAR else SMALL_PILLAR
            val list = mutableListOf<Int>()
            var x = -least - hash(least, 7)
            var k = 0L
            while (x < width + least) {
                list += x
                x += least + hash(least, k, 8)
                k++
            }
            list += x
            list.toIntArray()
        }

    /** The fissure starting buttress [p] at row [y]: a column that jogs a pixel now and then as it runs down. */
    private fun fissureX(
        p: Int,
        y: Int,
    ): Int = pillars[p] + hash(2, p.toLong(), (y / FISSURE_JOG).toLong())

    /** How far fissure [p] runs down from the crags. */
    private fun fissureLong(p: Int): Int =
        (room * (FISSURE_LONG + hash(FISSURE_SPREAD, p.toLong(), 9) / PERCENT)).roundToInt()

    /** [argb] a step or two darker, at the rock's foot. */
    private fun deeper(
        argb: Int,
        steps: Int,
    ): Int {
        val ramp = listOf(rockTop, rockLight, rockBody[0], rockLow, rockShade, rockDark)
        val at = if (argb == rockBody[1]) 2 else ramp.indexOf(argb)
        return if (at < 0) argb else ramp[min(ramp.size - 1, at + steps)]
    }

    /**
     * The rock face: buttresses parted by deep fissures, each lit down its left and shaded down its right, across
     * them ledges of tilted strata, each lit along its top and in shadow under the one over it; darker at its foot;
     * the crags' edges catch the light.
     */
    private fun rockFace(out: Picture) {
        val foot = if (big) FOOT else SMALL_FOOT
        var start = 0
        for (x in 0 until width) {
            while (pillars[start + 1] <= x) start++
            for (y in crest[x] until back) {
                val p = if (x < fissureX(start, y)) start - 1 else start
                val inPillar = x - fissureX(p, y)
                val pillarWide = fissureX(p + 1, y) - fissureX(p, y)
                val t = tilted(x, y)
                val k = bandOf(t)
                val bottom = bands[k] - 1
                val topRow = bands[k + 1]
                val below = y - crest[x]
                val color =
                    when {
                        inPillar == 0 && below < fissureLong(p) -> rockDark
                        t == bottom && hash(BEDDING_GAPS, (x / 4).toLong(), k.toLong()) != 0 -> rockDark
                        t == topRow -> rockTop
                        t == topRow + 1 && hash(LEDGE_LIPS, (x / 3).toLong(), k.toLong()) == 0 -> rockTop
                        inPillar <= LIT_SIDE && below < fissureLong(p) -> rockLight
                        inPillar >= pillarWide - SHADE_SIDE && below < fissureLong(p + 1) -> rockShade
                        t >= bottom - LOW_ROWS -> rockLow
                        hash(PITS, x.toLong(), y.toLong()) == 0 -> rockLow
                        else -> rockBody[hash(2, p.toLong(), k.toLong())]
                    }
                val up = back - y
                out[x, y] = if (up <= foot) deeper(color, if (up <= foot / 2) 2 else 1) else color
            }
        }
        // The crags' edges: their tops catch the light, as do the sides facing left; those facing right are shaded.
        for (x in 0 until width) {
            val c = crest[x]
            if (x > 0 && crest[x - 1] > c + 1) for (y in c until crest[x - 1]) out[x, y] = rockLit
            if (x < width - 1 && crest[x + 1] > c + 1) for (y in c + 1 until crest[x + 1]) out[x, y] = rockShade
            out[x, c] = rockLit
        }
        cracks(out)
        veins(out)
        greenery(out)
    }

    /** Tufts of grass on the crags' flat tops, and on a big screen a few small pines up there. */
    private fun greenery(out: Picture) {
        if (tiny) return
        for (x in 1 until width - 1) {
            val c = crest[x]
            if (crest[x - 1] != c || crest[x + 1] != c || hash(TUFTS, x.toLong()) != 0) continue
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

    /** Long cracks running down from the crags, lit along their left edge. */
    private fun cracks(out: Picture) {
        val count = max(1, width / CRACK_EVERY)
        repeat(count) { i ->
            val n = i.toLong()
            var x = i * width / count + hash(CRACK_EVERY / 2, n, 1)
            if (x !in 1 until width - 1) return@repeat
            var y = crest[x] + 1
            val length = (room * (CRACK_LONG + hash(CRACK_SPREAD, n, 2) / PERCENT)).roundToInt()
            for (s in 0 until length) {
                if (y >= back - 2 || inGate(x, y) || x !in 1 until width - 1) break
                out[x, y] = rockDark
                if (out[x - 1, y] != rockDark) out[x - 1, y] = rockTop
                y++
                if (hash(CRACK_WANDER, n, s.toLong()) == 0) x += if (hash(2, n, s.toLong(), 1) == 0) -1 else 1
            }
        }
    }

    /** A thin vein of gold winding through the rock, and a few gems glinting in it. */
    private fun veins(out: Picture) {
        if (tiny) return
        // Flecks of gold along one ledge's seam.
        val x0 = across(VEIN_AT).coerceIn(0, width - 1)
        val long = if (big) VEIN_LONG else SMALL_VEIN_LONG
        val k = bandOf(tilted(x0, crest[x0] + (room * VEIN_DOWN).roundToInt()))
        var x = x0
        var n = 0L
        while (x < x0 + long && x < width) {
            val y = bands[k] - 2 - x / STRATA_SLOPE - wobble[x]
            if (y > crest[x] + 1 && y < back - 2 && !inGate(x, y)) {
                out[x, y] = gold
                if (hash(2, n) == 0) out[x + 1, y] = gold
                out[x, y - 1] = if (hash(3, n, 1) == 0) goldLit else out[x, y - 1]
            }
            x += VEIN_GAP + hash(VEIN_GAP, n, 2)
            n++
        }
        GEMS.forEach { (at, down, red) ->
            val x = across(at)
            if (x !in 1 until width - 2) return@forEach
            val y = crest[x] + (room * down).roundToInt()
            if (y >= back - 3 || inGate(x, y) || inGate(x + 1, y)) return@forEach
            out[x, y] = if (red) ruby else gem
            out[x + 1, y] = if (red) ruby else gem
            out[x, y - 1] = if (red) rubyLit else gemLit
            out[x + 1, y + 1] = rockDark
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

    /** [this] with a pixel of [color] round it where it meets clear: one wider each way. */
    private fun Picture.outlined(color: Int): Picture {
        val out = Picture(width + 2, height + 2)
        for (y in -1..height) {
            for (x in -1..width) {
                if (this[x, y] != 0) {
                    out[x + 1, y + 1] = this[x, y]
                } else if (this[x - 1, y] != 0 || this[x + 1, y] != 0 || this[x, y - 1] != 0 || this[x, y + 1] != 0) {
                    out[x + 1, y + 1] = color
                }
            }
        }
        return out
    }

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

    /** The front, its lights at their brightest but the surfaces round them not yet warmed. */
    private val unlit: Picture =
        Picture(width, height).also { out ->
            rockFace(out)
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

    override val layers: List<BackdropLayer>

    init {
        val (farTop, far) = peaks().keptLow().cropped()
        val (ridgeTop, near) = ridge().keptLow().cropped()
        val (frontTop, front) = lit(unlit, IntArray(lights.size), 0, 0, width, height).cropped()
        layers =
            listOf(
                BackdropLayer(farTop, far, FAR_DRIFT),
                BackdropLayer(ridgeTop, near, RIDGE_DRIFT),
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
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            lightLooks.forEachIndexed { i, looks ->
                val look = if (calm && tones.night) flicker(step, i, lights[i].colors === fireLight) else 0
                add(PlacedPicture(looks[look], boxes[i][0], boxes[i][1], FRONT))
            }
            cart(if (lively) cartColumn(step) else parked)
            if (calm) sparks(step, if (lively) LIVELY_SPARKS else CALM_SPARKS)
            if (calm) smoke(step, if (lively) LIVELY_PUFFS else CALM_PUFFS)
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
        const val QUIET_SHARE = 0.12f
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
        const val PEAKS_BASE = 0.42f
        const val PEAK_GAP = 34
        const val SMALL_PEAK_GAP = 22
        const val PEAK_LOW = 0.45f
        const val PEAK_SPREAD = 50
        const val PEAK_WIDE = 0.9f
        const val SNOWY = 0.75f
        const val SNOW_SHARE = 3
        const val SNOW_DEPTH = 2
        const val JAG = 3
        const val FAR_DRIFT = 32

        const val RIDGE_BASE = 0.44f
        const val RIDGE_PERIOD = 70
        const val RIDGE_SWELL = 6
        const val SMALL_RIDGE_SWELL = 3
        const val FIR_GAP = 23
        const val FIR_TALL = 7
        const val SMALL_FIR_TALL = 4
        const val FIR_SPREAD = 4
        const val RIDGE_DRIFT = 16

        /** The rock face's height over the ground, a share of the room: the face, the shoulder, crags beyond. */
        const val FACE_HIGH = 0.72f
        const val FACE_END = 0.58f
        const val FACE_WAVE = 9.0
        const val FACE_SWELL = 0.05
        const val SHOULDER_FROM = 0.72f
        const val SHOULDER_HIGH = 0.4f
        const val CRAG_FROM = 1.12f
        const val CRAG_TO = 1.4f
        const val FAR_CRAG = 0.62f
        const val CRAG_STEP = 6
        const val SMALL_CRAG_STEP = 4
        const val CRAG_JITTERS = 7
        const val CRAG_JITTER = 0.025f
        const val SPIRE_CHANCE = 5
        const val SPIRE = 0.07f
        const val SPIRE_WIDE = 3
        const val LEDGE_CHANCE = 3
        const val CREST_CLEAR = 2

        const val STRATA_SLOPE = 7
        const val WOBBLE_RUN = 5
        const val TUFTS = 7

        /** Small pines up on the crags: where across, and how tall. */
        val PINES = listOf(0.2f, 0.47f, 0.93f, -0.3f, 1.3f)
        const val PINE_TALL = 9
        const val PINE_SPREAD = 5
        const val PINE_LEAST = 5
        const val PILLAR = 17
        const val SMALL_PILLAR = 9
        const val FISSURE_JOG = 5
        const val FOOT = 10
        const val SMALL_FOOT = 4
        const val FISSURE_LONG = 0.12f
        const val FISSURE_SPREAD = 55
        const val BEDDING_GAPS = 6
        const val LEDGE_LIPS = 3
        const val LIT_SIDE = 2
        const val SHADE_SIDE = 2
        const val LOW_ROWS = 2
        const val PITS = 41
        const val CRACK_EVERY = 31
        const val CRACK_LONG = 0.18f
        const val CRACK_SPREAD = 22
        const val CRACK_WANDER = 3
        const val VEIN_AT = 0.1f
        const val VEIN_DOWN = 0.22f
        const val VEIN_LONG = 30
        const val SMALL_VEIN_LONG = 12
        const val VEIN_GAP = 3

        /** The gems in the rock: where across, how far down from the crags, and whether red or teal. */
        val GEMS = listOf(Triple(0.08f, 0.45f, false), Triple(0.62f, 0.2f, true), Triple(0.86f, 0.12f, false))

        const val GATE_AT = 0.36f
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

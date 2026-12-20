package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Arabian nights (#328), as the old tales of the Thousand and One Nights have it: seen from a rooftop terrace, a
 * walled city of sand-coloured houses with flat roofs, arched windows and carved wooden oriels, a palace with onion
 * domes and two slim minarets over it, and dunes beyond the city wall. On the terrace, all on its right half so the
 * left behind home's app names stays quiet: a palm, a market stall under a striped awning with lanterns hanging from
 * its front, a brazier and, on the parapet, the oil lamp of the tale: brass, with a long spout and a curled
 * handle. Nothing nearer stands in front of the lamp, so its genie has the air over it to itself. The light comes from the left; at dusk and at night the windows, the lanterns and the
 * lamp's wick are lit, stars come out low over the land, and at dusk a crescent moon stands over the city (by night
 * the moving sky shows the real moon). Its shades lie close together, closest by night, so it stays quiet behind
 * the list. Our own drawing from the public-domain tales: no film's or game's characters, genie, palace or skyline.
 *
 * - Still: one picture.
 * - Calm: smoke rises from the brazier and the awning's fringe stirs in gusts; at dusk and at night the lanterns
 *   flicker and the stars twinkle.
 * - Lively: now and then a flying carpet glides across the sky, a puff of smoke rises from the oil lamp, and birds
 *   (by night bats) cross. Rarely the lamp glints, and smoke billows from its spout and swirls up into its genie, a
 *   figure of bright sky-blue magic over a tail of the same smoke, rimmed in deep navy, a violet turban and a sash
 *   at the waist, its arms open and palms up; it hovers some seconds, bobbing, over the parapet, then is
 *   smoke again, drawn back into the spout. It stays behind what is nearer: the brazier's smoke and the stall. The
 *   land stands still.
 *
 * Every picture is drawn once at construction; a frame only places them.
 */
internal class ArabianNights(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the palace with its onion domes. */
    override val focus: BackdropFocus = BackdropFocus(0.35f, 0.68f, 0.85f, 0.87f)

    private val width = area.width
    private val height = area.height

    // ---- Rows and sizes ----

    /** The first row of the quiet bottom: plain terrace floor for the app list. */
    val quiet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())

    /** The first row the world may use: just below the middle of the screen. */
    val top: Int = height / 2 + 1 + lowered(QUIET_SHARE, MIN_QUIET)
    private val room = max(1, quiet - top)

    /** The scene keeps to [MAX_SCENE] columns in the middle of a wide screen; the city and the terrace go on. */
    private val sceneWide = min(width, MAX_SCENE)
    private val sceneLeft = (width - sceneWide) / 2

    private fun across(at: Float): Int = sceneLeft + (at * sceneWide).roundToInt()

    private fun down(at: Float): Int = top + (at * room).roundToInt()

    /** How big the sprites are drawn: 1 on a phone, smaller on a small screen. */
    private val scale = min(room / FULL_ROOM, sceneWide / FULL_WIDTH).coerceIn(MIN_SCALE, MAX_SCALE)

    private fun sized(
        value: Int,
        least: Int = 1,
    ): Int = max(least, (value * scale).roundToInt())

    /** The smallest previews get the palace, the city and the palm only; small ones no stall wares or lanterns. */
    private val tiny = sceneWide < TINY_WIDTH || room < TINY_ROOM
    private val small = scale < SMALL_SCALE

    /** The top of the city wall, the foot of the palace, the top of our parapet and the terrace floor. */
    val wallTop: Int = down(WALL_AT)
    private val wallBase = wallTop + sized(WALL_TALL, 2)
    val palaceBase: Int = down(if (tiny) TINY_PALACE_AT else PALACE_AT)
    val parapet: Int = down(PARAPET_AT)
    val floor: Int = min(quiet - 1, parapet + sized(PARAPET_TALL, 2))

    // ---- Colours ----

    private val dusk = tones.warm && !tones.dark

    /** The sky's own colour [at] (0 the top of the screen, 1 the bottom). */
    private fun sky(at: Float): Color = Color(tones.glow(0xFF000000, at, 0f))

    /** What the distance hazes into: by day and at dusk the pale dust of the desert air, at night the sky. */
    private val hazeColor: Color =
        sky(wallTop.toFloat() / height).let { sky ->
            if (tones.dark) sky else SkySprites.mix(Color(tones.scenery(DUST)), sky, if (dusk) DUSK_DUST else DAY_DUST)
        }

    /** How far apart the shades of a material lie: least by night. */
    private val contrast =
        when {
            tones.dark -> NIGHT_CONTRAST
            dusk -> DUSK_CONTRAST
            else -> DAY_CONTRAST
        }

    /**
     * The light's tint on the faces turned to it, and the shadows':
     * warm and violet at dusk, silver and blue at night.
     */
    private val lightTint: Pair<Color, Float> =
        when {
            tones.dark -> Color(0xFFB0C0FF) to NIGHT_LIGHT
            dusk -> Color(0xFFFFA060) to DUSK_LIGHT
            else -> Color(0xFFFFE8C0) to DAY_LIGHT
        }
    private val shadeTint: Pair<Color, Float> =
        when {
            tones.dark -> Color(0xFF101848) to NIGHT_SHADE
            dusk -> Color(0xFF4A2868) to DUSK_SHADE
            else -> Color(0xFF3A3C78) to DAY_SHADE
        }

    /**
     * [argb] as the hour lights it, darkened to [shade] of that and hazed [haze] into the distance: the lighter tones
     * catch the light's tint, the darker ones the shadows'.
     */
    private fun tone(
        argb: Long,
        shade: Float = 1f,
        haze: Float = 0f,
    ): Int {
        // By night and at dusk the shades lie closer together: the scene goes quiet behind the list.
        val value = MID_VALUE + (shade - MID_VALUE) * contrast
        val base = Color(tones.scenery(argb))
        val (tint, amount) = if (value >= MID_VALUE) lightTint else shadeTint
        val tinted = SkySprites.mix(base, tint, amount * min(1f, abs(value - MID_VALUE) / (1 - MID_VALUE)))
        val lit = Color(tinted.red * value, tinted.green * value, tinted.blue * value)
        return SkySprites.textSafe(SkySprites.mix(lit, hazeColor, haze)).toArgb()
    }

    /** One material's tones from the light to the dark: lit, plain, shaded, dark, outline. */
    private class Tones(
        val lit: Int,
        val plain: Int,
        val shade: Int,
        val dark: Int,
        val ink: Int,
    )

    private fun tones(
        argb: Long,
        haze: Float,
    ) = Tones(
        tone(argb, 1f, haze),
        tone(argb, PLAIN, haze),
        tone(argb, SHADE, haze),
        tone(argb, DARK, haze),
        tone(argb, INK, haze),
    )

    private val wallFar = tones(SAND, WALL_HAZE)
    private val duneFar = tones(DUNE, DUNE_HAZE)
    private val duneNear = tones(DUNE, DUNE_HAZE * NEAR_DUNE_HAZE)
    private val plaster = tones(PLASTER, PALACE_HAZE)
    private val tile = tones(TILE, PALACE_HAZE)
    private val gold = tones(GOLD, PALACE_HAZE)
    private val houseBack = listOf(tones(HOUSES[0], BACK_HAZE))
    private val houseFront = HOUSES.map { tones(it, FRONT_HAZE) }
    private val terrace = tones(TERRACE, 0f)
    private val floorTones = tones(FLOOR, 0f)
    private val leaf = tones(LEAF, 0f)
    private val bark = tones(BARK, 0f)
    private val cloth = tones(CLOTH, 0f)
    private val linen = tones(LINEN, 0f)
    private val wood = tones(WOOD, 0f)
    private val brass = tones(BRASS, 0f)
    private val fruit = tone(FRUIT)
    private val rope = tone(WOOD, DARK)

    /** The lit windows and lanterns: as bright as text allows at dusk and at night, dark by day. */
    private val lamp = tones.lamp(LAMP, WINDOW)
    private val lampWarm = tones.lamp(LAMP_WARM, WINDOW)
    private val lampDim = tones.lamp(LAMP_DIM, WINDOW)

    /** The front houses' unlit windows, all one shade. */
    private val windowDark = houseFront[0].dark
    private val windowFar = if (tones.night) lampWarm else tone(WINDOW, 1f, PALACE_HAZE)
    private val flame = tones.lamp(FLAME, BRASS)
    private val glowDim = if (tones.night) tones.lamp(GLOW_DIM, WINDOW) else 0

    // ---- Noise and dithering ----

    private fun unit(vararg values: Long): Float = hash(NOISE, *values) / NOISE.toFloat()

    /** Smooth noise along [x], 0 to 1, a cell every [cell] columns. */
    private fun smooth(
        x: Float,
        cell: Int,
        seed: Long,
    ): Float {
        val pos = x / max(1, cell)
        val i = floor(pos).toLong()
        val f = pos - i
        val a = unit(seed, i)
        val b = unit(seed, i + 1)
        return a + (b - a) * f * f * (3 - 2 * f)
    }

    /** Whether the pixel at [x], [y] takes the second of two tones [share] (0 to 1) of the way: ordered dithering. */
    private fun dither(
        x: Int,
        y: Int,
        share: Float,
    ): Boolean = share > if (tones.dithering) (BAYER[y and 3][x and 3] + 0.5f) / BAYER_CELLS else 0.5f

    // ---- Drawing ----

    private fun Picture.fill(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        argb: Int,
    ) {
        for (row in y until y + h) for (column in x until x + w) this[column, row] = argb
    }

    /** An arched opening [w] wide and [h] tall with its top at [x], [y]: a rounded top over a plain opening. */
    private fun Picture.arch(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        argb: Int,
    ) {
        if (w <= 2) {
            fill(x, y, w, h, argb)
        } else {
            fill(x + 1, y, w - 2, 1, argb)
            fill(x, y + 1, w, h - 1, argb)
        }
    }

    /** Everything above the room cleared: the world keeps to the lower half. */
    private fun Picture.keepLow() = fill(0, 0, width, min(top, height), 0)

    /** An onion's half-width [t] of the way up (0 its foot, 1 its point), of its widest. */
    private fun onion(t: Float): Float {
        if (t < BELLY) return FOOT + (1 - FOOT) * sin(PI / 2 * t / BELLY).toFloat()
        val u = (t - BELLY) / (1 - BELLY) * (ONION.size - 1)
        val i = min(ONION.size - 2, u.toInt())
        return ONION[i] + (ONION[i + 1] - ONION[i]) * (u - i)
    }

    /**
     * An onion dome with its foot on row [foot] round column [cx], [half] columns each side at its widest and [tall]
     * rows high, in [colors]: lit from the upper left as a round thing is, with a glint, ribs where [ribbed], a gold
     * band at its foot and a gold [finial] on its point.
     */
    private fun Picture.dome(
        cx: Int,
        foot: Int,
        half: Int,
        tall: Int,
        colors: Tones,
        ribbed: Boolean,
        finial: Int,
    ) {
        for (r in 0 until tall) {
            val t = (r + 0.5f) / tall
            val w = half * onion(t)
            val reach = w.roundToInt()
            // How the surface leans up there: the neck faces the sky.
            val lean = ((onion(t - 0.5f / tall) - onion(t + 0.5f / tall)) * half).coerceIn(0f, 1.5f) / 1.5f * LEAN
            val y = foot - 1 - r
            for (dx in -reach..reach) {
                val n = if (reach == 0) 0f else (dx / (w + 0.5f)).coerceIn(-1f, 1f)
                val z = sqrt(max(0f, 1 - n * n))
                val light = (-n * LIGHT_X + lean * LIGHT_UP + z * (1 - lean) * LIGHT_Z)
                val x = cx + dx
                // Ribs along its meridians, closing in towards the point.
                val rib =
                    ribbed && reach >= RIB_FROM && abs(dx) < reach &&
                        meridian(n) != meridian((dx - 1) / (w + 0.5f))
                this[x, y] =
                    when {
                        dx == reach && reach > 1 -> colors.ink
                        light > GLINT && !rib && r > tall / 5 -> colors.lit
                        band(light, LIT_LIGHT, x, y) -> if (rib) colors.shade else colors.plain
                        band(light, SHADE_LIGHT, x, y) -> if (rib) colors.dark else colors.shade
                        else -> colors.dark
                    }
            }
        }
        val band = (half * FOOT).roundToInt()
        for (dx in -band..band) this[cx + dx, foot - 1] = if (dx > band / 3) gold.shade else gold.plain
        // The finial: on a big dome a gold bulb at its foot and a plain spike over it, else a short spike.
        val point = foot - tall - 1
        val bulb = if (finial >= FINIAL_BALL) 2 else 0
        for (k in 0 until bulb) {
            this[cx - 1, point - k] = gold.lit
            this[cx, point - k] = gold.plain
            this[cx + 1, point - k] = gold.shade
        }
        for (k in bulb until finial) this[cx, point - k] = gold.plain
    }

    private fun meridian(n: Float): Int = floor((n.coerceIn(-1f, 1f) + 1) * RIBS / 2).toInt()

    /** Whether [light] is over [edge], dithered across a narrow band where the picture may be. */
    private fun band(
        light: Float,
        edge: Float,
        x: Int,
        y: Int,
    ): Boolean = light > edge + BLEND || (light > edge - BLEND && !dither(x, y, (edge + BLEND - light) / (2 * BLEND)))

    /** A stepped parapet over row [y] from [x0] to [x1]: a row of small steps. */
    private fun Picture.steps(
        x0: Int,
        x1: Int,
        y: Int,
        colors: Tones,
    ) {
        for (x in x0..x1) {
            val k = (x - x0) % 4
            if (k != 3) this[x, y - 1] = if (k == 2) colors.plain else colors.lit
            if (k == 1) this[x, y - 2] = colors.lit
        }
    }

    /**
     * A block of the palace from [x0] to [x1], its top on row [y] and its foot on [palaceBase]: a lit plaster face, a
     * shaded strip on its right, a stepped parapet, a frieze of tiles under it and a row of [windows] arched windows,
     * lit at night.
     */
    private fun Picture.block(
        x0: Int,
        x1: Int,
        y: Int,
        windows: Int,
        archTall: Int,
    ) {
        val side = max(1, (x1 - x0) / SIDE_SHARE)
        for (x in x0..x1) {
            for (row in y until palaceBase) {
                this[x, row] =
                    when {
                        x == x1 -> plaster.dark
                        x > x1 - side -> plaster.shade
                        row == y -> plaster.lit
                        row == y + 2 && scale >= FRIEZE_SCALE -> tile.plain
                        row == y + 1 || row == y + 3 -> plaster.shade
                        else -> plaster.plain
                    }
            }
        }
        steps(x0, x1 - 1, y, plaster)
        if (windows <= 0) return
        val gap = (x1 - x0 + 1 - side).toFloat() / windows
        val aw = if (archTall >= ARCH_WIDE_FROM) 3 else 1
        repeat(windows) { i ->
            val wx = x0 + (gap * (i + 0.5f)).roundToInt() - aw / 2
            val wy = y + if (scale >= FRIEZE_SCALE) 5 else 2
            // The middle one brightest at night.
            val light = if (tones.night && i == windows / 2) lamp else windowFar
            if (aw == 3) {
                // A pointed arch: its tip a row over the opening, a shadow in its depth on the right.
                this[wx + 1, wy - 1] = plaster.dark
                arch(wx, wy, aw, archTall, light)
                fill(wx + aw - 1, wy + 1, 1, archTall - 1, if (tones.night) lampDim else plaster.ink)
                fill(wx, wy + archTall, aw, 1, plaster.lit)
            } else {
                arch(wx, wy, aw, archTall, light)
            }
        }
    }

    /** A slim minaret round [cx], its point [tall] rows over [palaceBase]: two balconies and a small onion cap. */
    private fun Picture.minaret(
        cx: Int,
        tall: Int,
    ) {
        val thick = tall >= BIG_MINARET
        val capTall = max(2, tall / CAP_SHARE)
        val finial = if (thick) FINIAL_MINARET else 1
        val capFoot = palaceBase - tall + capTall + finial
        val left = if (thick) -2 else -1
        val right = if (thick) 1 else 0
        for (row in capFoot until palaceBase) {
            for (dx in left..right) {
                this[cx + dx, row] =
                    when (dx) {
                        right -> plaster.shade
                        left -> plaster.lit
                        else -> plaster.plain
                    }
            }
        }
        // The balconies: a lit rail on dark corbels.
        listOf(BALCONY_LOW, BALCONY_HIGH).forEach { at ->
            val y = capFoot + ((palaceBase - capFoot) * at).roundToInt()
            for (dx in left - 1..right + 1) {
                this[cx + dx, y] = if (dx >= right) plaster.shade else plaster.lit
                if (dx in left..right) this[cx + dx, y + 1] = plaster.dark
                if (thick) this[cx + dx, y - 1] = if ((dx - left) % 2 == 0) plaster.plain else 0
            }
        }
        if (thick) {
            var y = capFoot + SLIT_EVERY / 2
            while (y < palaceBase - SLIT_EVERY / 2) {
                this[cx - 1, y] = plaster.shade
                this[cx - 1, y + 1] = plaster.shade
                y += SLIT_EVERY
            }
        }
        dome(cx, capFoot, if (thick) 3 else 1, capTall, tile, false, finial)
        if (thick) this[cx - 1, capFoot] = plaster.lit
    }

    // ---- The sky: the crescent moon and the stars ----

    /** Whether the stars and the moon show: at night and in the warm light of dusk and dawn. */
    private val starry = tones.night

    /** Where in the sky the stars take their light from: all of them alike, so few colours. */
    private val starAt = wallTop.toFloat() / height

    /** Whether the crescent shows: at dusk, when the moving sky shows no moon of its own. */
    private val moony = dusk && !tiny

    /** The crescent moon's middle and radius. */
    private val moonR = sized(MOON_R, 2)
    val moonAt: Pair<Int, Int> = across(MOON_X) to down(MOON_Y) + moonR

    /** The stars that twinkle. */
    private val twinklers: List<Pair<Int, Int>>

    /** The sky layer: the stars that stand still and the crescent moon. */
    val skyLand: Picture

    init {
        val out = Picture(width, height)
        val stars = ArrayList<Pair<Int, Int>>()
        if (starry && !tiny) {
            val count = width * (if (tones.dark) STARS else DUSK_STARS) / FULL_WIDTH.toInt()
            val low = max(top + 2, wallTop - sized(STAR_LOW))
            val many = max(1, count)
            repeat(many) { i ->
                val n = i.toLong()
                // More of them low over the land, few high up where the list's text is: each star
                // keeps its own slice of the curve, so the thinning holds on any width.
                val u = (i + unit(n, 3)) / many
                val y = low - (u.pow(STAR_BIAS) * (low - top - 1)).toInt()
                stars += hash(width, n, 4) to y
            }
        }
        twinklers = stars.filterIndexed { i, _ -> i % TWINKLE_EVERY == 0 }
        stars.forEachIndexed { i, (x, y) ->
            if (i % TWINKLE_EVERY != 0) out[x, y] = star(if (hash(3, i.toLong(), 5) == 0) STAR_BRIGHT else STAR_DIM)
        }
        // The crescent only at dusk: by night home's sky shows the real moon in its real phase.
        if (moony) {
            val (mx, my) = moonAt
            val at = my.toFloat() / height
            val light = tones.glow(MOON, at, MOON_SHARE)
            val edge = tones.glow(MOON, at, MOON_EDGE)
            val r = moonR + 0.3f
            val off = r * MOON_BITE
            for (y in my - moonR - 1..my + moonR + 1) {
                for (x in mx - moonR - 1..mx + moonR + 1) {
                    val dx = (x - mx).toFloat()
                    val dy = (y - my).toFloat()
                    val d = sqrt(dx * dx + dy * dy)
                    val bx = dx - off
                    val by = dy + off * MOON_TILT
                    val bite = sqrt(bx * bx + by * by)
                    if (d <= r && bite > r * MOON_BITE_R) {
                        out[x, y] = if (bite < r * MOON_BITE_R + 1f || d > r - 0.8f) edge else light
                    }
                }
            }
        }
        out.keepLow()
        skyLand = out
    }

    private fun star(share: Float): Int = tones.glow(STAR, starAt, share)

    /** The twinkling stars' looks: steady first, then two with some of them flaring into small crosses or fading. */
    val twinkleLooks: List<Picture> =
        if (twinklers.isEmpty()) {
            emptyList()
        } else {
            val minY = twinklers.minOf { it.second } - 1
            val maxY = twinklers.maxOf { it.second } + 1
            List(TWINKLE_LOOKS) { look ->
                Picture(width, maxY - minY + 1).also { out ->
                    twinklers.forEachIndexed { i, (x, y) ->
                        val r = y - minY
                        val flare = look > 0 && hash(TWINKLE_LOOKS, i.toLong(), 6) == look
                        val fade = look > 0 && !flare && hash(3, i.toLong(), look.toLong()) == 0
                        out[x, r] =
                            star(
                                if (fade) {
                                    STAR_FADE
                                } else if (flare) {
                                    STAR_FLARE
                                } else {
                                    STAR_BRIGHT
                                },
                            )
                        if (flare) {
                            val arm = star(STAR_DIM)
                            out[x - 1, r] = arm
                            out[x + 1, r] = arm
                            out[x, r - 1] = arm
                            out[x, r + 1] = arm
                        }
                    }
                }
            }
        }

    /** The row the twinkling stars' looks start on. */
    val twinkleAt: Int = (twinklers.minOfOrNull { it.second } ?: 0) - 1

    // ---- The far land: the dunes beyond the city wall, and the wall ----

    val farLand: Picture =
        Picture(width, height).also { out ->
            // Two rows of dunes, the further paler: rounded crests, lit on the left, in shadow on the right.
            listOf(DUNE_FAR_TALL, DUNE_NEAR_TALL).forEachIndexed { row, tall ->
                val colors = if (row == 0) duneFar else duneNear
                val rise = sized(tall, 2)
                val cell = max(4, sized(DUNE_CELL - row * DUNE_CELL / 3))
                val ridge = { x: Float -> wallTop - row - smooth(x, cell, 11L + row).pow(DUNE_SHARP) * rise }
                for (x in 0 until width) {
                    val crest = ridge(x.toFloat()).roundToInt()
                    val slope = ridge(x + 1f) - ridge(x - 1f)
                    for (y in crest until wallBase) {
                        out[x, y] =
                            when {
                                y == crest && slope <= 0f -> {
                                    colors.lit
                                }

                                slope > DUNE_LEE -> {
                                    colors.shade
                                }

                                else -> {
                                    colors.plain
                                }
                            }
                    }
                }
            }
            // The wall: merlons on its walk, a lit coping, a face darkening to its foot; towers now and then.
            val merlon = if (scale >= MERLON_SCALE) 3 else 1
            for (x in 0 until width) {
                // The wall's face goes on down behind the houses, so no sky shows between them.
                for (y in wallTop until floor) {
                    out[x, y] =
                        when {
                            y == wallTop -> wallFar.lit
                            y >= wallBase - 1 -> wallFar.shade
                            else -> wallFar.plain
                        }
                }
                if ((x / merlon) % 2 == 0) out[x, wallTop - 1] = wallFar.lit
            }
            val towerW = sized(TOWER_WIDE, 3)
            val towerUp = sized(TOWER_UP, 2)
            val every = max(towerW + 2, sized(TOWER_EVERY))
            var tx = hash(every, 7) - towerW
            while (tx < width) {
                for (side in 0 until towerW) {
                    val x = tx + side
                    for (y in wallTop - towerUp until wallBase) {
                        out[x, y] =
                            when {
                                side >= towerW - 2 && towerW > 3 -> wallFar.shade
                                side == towerW - 1 -> wallFar.shade
                                side == 0 -> wallFar.lit
                                y == wallTop - towerUp -> wallFar.lit
                                else -> wallFar.plain
                            }
                    }
                    if (side % 2 == 0) {
                        out[x, wallTop - towerUp - 1] = if (side < towerW - 2) wallFar.lit else wallFar.shade
                    }
                }
                if (towerUp >= 3) out[tx + towerW / 2 - 1, wallTop - towerUp + 2] = wallFar.ink
                tx += every + hash(max(1, every / 2), tx.toLong(), 8)
            }
            out.keepLow()
        }

    // ---- The palace ----

    /** The palace's middle. */
    val palaceX: Int = across(if (tiny) 0.5f else PALACE_X)

    /** The great dome: how tall, and the row of its point. */
    private val domeTall = if (tiny) TINY_DOME_TALL else sized(DOME_TALL)
    val domePoint: Int =
        if (tiny) {
            palaceBase - TINY_HALL - TINY_DOME_TALL
        } else {
            palaceBase - sized(MAIN_TALL) - sized(DRUM_TALL) - domeTall
        }

    /** How wide the genie is. */
    val genieWide: Int = GENIE_WIDE

    /** Where the palace's gate stands, and how wide it is. */
    private val gateW = sized(GATE_WIDE, 3) or 1

    val palace: Picture =
        Picture(width, height).also { out ->
            if (tiny) {
                out.tinyPalace()
                out.keepLow()
                return@also
            }
            val mainHalf = sized(MAIN_HALF)
            val mainTop = palaceBase - sized(MAIN_TALL)
            val wingTop = palaceBase - sized(WING_TALL)
            val wingW = sized(WING_WIDE)
            val minaretOff = mainHalf + wingW + sized(MINARET_GAP)
            // The minarets first: the wings stand in front of their feet.
            if (!tiny) {
                out.minaret(palaceX - minaretOff, sized(MINARET_TALL))
                out.minaret(palaceX + minaretOff, sized(MINARET_TALL) - sized(MINARET_STEP))
            }
            // The wings, each with a small dome on a drum.
            listOf(-1, 1).forEach { side ->
                val x0 = if (side < 0) palaceX - mainHalf - wingW else palaceX + mainHalf + 1
                out.block(x0, x0 + wingW - 1, wingTop, if (small) 1 else 2, sized(WING_ARCH))
                val cx = x0 + wingW / 2
                val drum = sized(SMALL_DRUM)
                val dHalf = sized(SMALL_DOME_HALF)
                for (y in wingTop - drum until wingTop) {
                    for (dx in -dHalf + 1..dHalf - 1) {
                        out[cx + dx, y] =
                            when (dx) {
                                dHalf - 1 -> plaster.shade
                                -dHalf + 1 -> plaster.lit
                                else -> plaster.plain
                            }
                    }
                }
                out.dome(cx, wingTop - drum, dHalf, sized(SMALL_DOME_TALL, 2), tile, false, sized(SMALL_FINIAL))
            }
            // The main hall: an arcade of pointed arches, a tall gate, a drum and the great dome.
            out.block(palaceX - mainHalf, palaceX + mainHalf, mainTop, if (small) 3 else MAIN_ARCHES, sized(MAIN_ARCH))
            val gateTop = mainTop + sized(GATE_FROM)
            for (y in gateTop - 2 until palaceBase) {
                if (small) break
                for (dx in -gateW / 2 - 1..gateW / 2 + 1) {
                    out[palaceX + dx, y] =
                        if (dx == gateW / 2 + 1) {
                            plaster.shade
                        } else if (y == gateTop - 2) {
                            gold.plain
                        } else {
                            plaster.lit
                        }
                }
            }
            out.arch(palaceX - gateW / 2, gateTop, gateW, palaceBase - gateTop, plaster.ink)
            out[palaceX, gateTop - 1] = plaster.ink
            // At night lamplight in the gate.
            if (tones.night) {
                val glow = sized(GATE_GLOW)
                out.fill(palaceX - gateW / 2 + 1, palaceBase - glow, max(1, gateW - 2), glow, lamp)
            }
            val drumHalf = sized(DRUM_HALF)
            val drumTall = sized(DRUM_TALL)
            for (y in mainTop - drumTall until mainTop) {
                for (dx in -drumHalf..drumHalf) {
                    out[palaceX + dx, y] =
                        when {
                            dx >= drumHalf - 1 -> plaster.shade
                            y == mainTop - drumTall -> plaster.lit
                            else -> plaster.plain
                        }
                }
            }
            if (drumTall >= 3) {
                for (dx in -drumHalf + 2 until drumHalf - 1 step 3) {
                    out.arch(palaceX + dx, mainTop - drumTall + 1, 1, drumTall - 2, windowFar)
                }
            }
            out.dome(
                palaceX,
                mainTop - drumTall,
                sized(DOME_HALF),
                domeTall,
                tile,
                scale >= RIB_SCALE,
                sized(DOME_FINIAL, 2),
            )
            out.keepLow()
        }

    /** The palace in the smallest previews: a low hall with its gate, the great dome over it, two slim minarets. */
    private fun Picture.tinyPalace() {
        val hallTop = palaceBase - TINY_HALL
        block(palaceX - TINY_HALF, palaceX + TINY_HALF, hallTop, 0, 1)
        this[palaceX, palaceBase - 1] = if (tones.night) lamp else plaster.ink
        dome(palaceX, hallTop, TINY_DOME_HALF, TINY_DOME_TALL, tile, false, 1)
        listOf(-1, 1).forEach { side ->
            val mx = palaceX + side * TINY_MINARET_OFF
            val face = if (side < 0) plaster.lit else plaster.shade
            for (y in palaceBase - TINY_MINARET until palaceBase) this[mx, y] = face
            this[mx, palaceBase - TINY_MINARET - 1] = tile.plain
        }
    }

    // ---- The city ----

    /**
     * A house from [x0], [w] wide, its roof on row [y], in [colors]: a lit face, a shaded side, a parapet, arched
     * windows lit at night; in the front row now and then a carved wooden oriel, on the roofs now and then a small
     * dome or a wind tower.
     */
    private fun Picture.house(
        x0: Int,
        w: Int,
        y: Int,
        colors: Tones,
        seed: Long,
        front: Boolean,
    ) {
        val side = max(1, w / HOUSE_SIDE)
        for (x in x0 until x0 + w) {
            for (row in y until floor) {
                this[x, row] =
                    when {
                        x >= x0 + w - side -> if (row == y) colors.plain else colors.shade
                        row == y -> colors.lit
                        else -> colors.plain
                    }
            }
        }
        // The parapet: a low lip round the flat roof, or a row of small merlons.
        when (hash(3, seed, 1)) {
            0 -> {
                for (x in x0 until x0 + w - side) this[x, y - 1] = colors.lit
            }

            1 -> {
                this[x0, y - 1] = colors.lit
                this[x0 + w - side - 1, y - 1] = colors.plain
            }
        }
        // The windows: arched, in a grid; at night some are lit.
        val ww = if (front && scale >= WIDE_WINDOW_SCALE) 2 else 1
        val wh = if (front) sized(4, 2) else sized(3, 2)
        val stepX = ww + sized(if (front) 5 else 4, 2)
        val stepY = wh + sized(5, 2)
        val inner = w - side - 2
        val cols = max(0, (inner + stepX - ww) / stepX)
        val oriel = front && w >= ORIEL_HOUSE && scale >= WIDE_WINDOW_SCALE && hash(2, seed, 7) == 0
        if (cols > 0) {
            val left = x0 + 1 + (inner - (cols * stepX - (stepX - ww))) / 2
            var row = y + sized(3, 2)
            var k = 0
            while (row + wh < parapet + 1) {
                for (c in 0 until cols) {
                    if (oriel && k == 0) continue
                    val lit = tones.night && hash(LIT_ODDS, seed, k.toLong(), c.toLong()) < LIT_SHARE
                    if (hash(3, seed, k.toLong(), c.toLong(), 3) == 0) continue
                    val wx = left + c * stepX
                    val glass = if (front) windowDark else colors.shade
                    arch(wx, row, ww, wh, if (lit) (if ((k + c) % 3 == 0) lamp else lampWarm) else glass)
                }
                row += stepY
                k++
            }
        }
        // A carved wooden oriel: a lattice box on brackets, its lattice glowing at night.
        if (oriel) {
            val ow = min(w - side - 2, ORIEL_WIDE)
            val ox = x0 + 1 + (w - side - 2 - ow) / 2
            val oy = y + 3
            for (dx in 0 until ow) {
                for (dy in 0 until ORIEL_TALL) {
                    val inside = dx in 1 until ow - 1 && dy in 1 until ORIEL_TALL - 1
                    val screen = inside && dx % 2 == 1
                    this[ox + dx, oy + dy] =
                        when {
                            dy == 0 -> wood.lit
                            screen -> if (tones.night && hash(2, seed, 8) == 0) lampDim else wood.dark
                            dx == ow - 1 -> wood.shade
                            else -> wood.plain
                        }
                }
                this[ox + dx, oy + ORIEL_TALL] = windowDark
            }
            this[ox, oy + ORIEL_TALL] = wood.shade
            this[ox + ow - 1, oy + ORIEL_TALL] = wood.shade
        }
        // On the roof now and then: a small dome, or a wind tower with a dark vent.
        when {
            !front && w >= DOME_HOUSE && hash(3, seed, 4) == 0 -> {
                val half = max(1, w / 4)
                val h = half + 1
                for (r in 0 until h) {
                    val reach = (half * sqrt(1 - (r.toFloat() / h).pow(2))).roundToInt()
                    for (dx in -reach..reach) {
                        this[x0 + w / 2 + dx, y - 1 - r] = if (dx > reach / 3) colors.shade else colors.lit
                    }
                }
            }

            w >= TOWER_HOUSE && hash(3, seed, 5) == 0 && scale >= MERLON_SCALE -> {
                val th = sized(5, 3)
                val tx = if (hash(2, seed, 6) == 0) x0 + 1 else x0 + w - side - 4
                fill(tx, y - th, 3, th, colors.plain)
                fill(tx + 2, y - th, 1, th, colors.shade)
                fill(tx, y - th, 3, 1, colors.lit)
                fill(tx + 1, y - th + 2, 1, 2, colors.ink)
            }
        }
    }

    /** A small palm among the houses: a curved trunk and a crown. */
    private fun Picture.smallPalm(
        cx: Int,
        foot: Int,
        tall: Int,
    ) {
        for (r in 0 until tall) {
            val x = cx + (r * r / (tall * 3f)).roundToInt()
            this[x, foot - r] = if (r % 2 == 0) bark.plain else bark.shade
        }
        crown(cx + (tall / 3f).roundToInt(), foot - tall, sized(SMALL_FROND, 3), leaf, false)
    }

    val city: Picture =
        Picture(width, height).also { out ->
            // In the smallest previews only a few houses at the sides, so the palace shows whole.
            (if (tiny) listOf(true) else listOf(false, true)).forEach { front ->
                val colors = if (front) houseFront else houseBack
                val rowTop = if (front) down(FRONT_AT) else down(BACK_AT)
                val vary = sized(if (front) FRONT_VARY else BACK_VARY)
                var x = -hash(sized(HOUSE_MIN), if (front) 1L else 0L)
                var i = 0L
                while (x < width) {
                    val seed = i + if (front) FRONT_SEED else 0
                    val w = sized(HOUSE_MIN + hash(HOUSE_SPREAD, seed, 9), 3)
                    // The houses before the palace's gate keep low, so it shows.
                    val nearGate = !front && abs(x + w / 2 - palaceX) < sized(GATE_CLEAR)
                    val rise = rowTop + hash(vary + 1, seed, 10)
                    val y = if (nearGate) max(rise, palaceBase + 1) else rise
                    val hidesPalace = tiny && x + w > palaceX - TINY_CLEAR && x <= palaceX + TINY_CLEAR
                    if (!hidesPalace) out.house(x, w, y, colors[hash(colors.size, seed, 11)], seed, front)
                    // Now and then a narrow alley between two houses.
                    x += w + (if (front && hash(4, seed, 12) == 0) 1 else 0)
                    i++
                }
                if (!front && !tiny) {
                    CITY_PALMS.forEach { at -> out.smallPalm(across(at), down(FRONT_AT) + 2, sized(CITY_PALM_TALL, 4)) }
                }
            }
            out.keepLow()
        }

    // ---- The terrace ----

    /**
     * A crown of fronds round [cx], [cy], the longest [reach] long: they arch out and droop, their leaflets hanging
     * from them, lit on the left; with [dates], a cluster of dates under it.
     */
    private fun Picture.crown(
        cx: Int,
        cy: Int,
        reach: Int,
        colors: Tones,
        dates: Boolean,
    ) {
        if (dates) for ((ox, oy) in DATES) this[cx + ox, cy + oy] = if (ox < 0) bark.plain else bark.dark
        FRONDS.forEach { (angle, length) ->
            val len = reach * length
            val a = angle * PI.toFloat() / 180
            val dx = cos(a)
            val dy = -sin(a)
            val leftward = dx < -0.2f
            val steps = (len * 2).roundToInt()
            for (k in 0..steps) {
                val s = k / 2f
                val f = s / len
                val px = (cx + dx * s).roundToInt()
                val py = (cy + dy * s + DROOP * len * f * f * abs(dx)).roundToInt()
                // Leaflets: hanging under the rib, longest in the middle of the frond.
                val hang = (sin(PI * f).toFloat() * LEAFLET * len / FROND_REACH).roundToInt()
                if (k % 2 == 0) {
                    for (h in 1..hang) {
                        val lx = px + (if (dx < 0) -h / 2 else h / 2)
                        if (this[lx, py + h] == 0) this[lx, py + h] = colors.shade
                    }
                    if (hang >= 2 && dy < 0.3f) {
                        this[px - (if (dx < 0) -1 else 1), py - 1] = if (leftward) colors.plain else colors.shade
                    }
                }
                this[px, py] =
                    when {
                        leftward -> colors.lit
                        f < 0.4f || dx < 0.2f -> colors.plain
                        else -> colors.shade
                    }
            }
        }
        this[cx, cy] = colors.shade
    }

    /** Where the palm on the terrace stands and where its crown is. */
    private val palmX = across(PALM_X)
    val crownAt: Pair<Int, Int> = (palmX + sized(PALM_LEAN)) to down(CROWN_AT)

    /** The awning: its left edge, its top and front rows. */
    private val awningX = across(AWNING_X)

    /** The stall ends short of the palm, which stands on the terrace beside it, not through its awning. */
    private val awningEnd = palmX - sized(PALM_GAP, 2)
    private val awningTop = down(AWNING_AT)
    private val awningFront = awningTop + sized(AWNING_DEEP, 2)

    /** The palm's trunk at row [y]: its left column; it is [TRUNK_REACH] columns wide at most, its shadow included. */
    private fun trunkX(y: Int): Int {
        val tall = floor + 1 - crownAt.second
        val t = (floor + 1 - y).toFloat() / max(1, tall)
        return palmX + (sized(PALM_LEAN) * t * t).roundToInt()
    }

    /** Where the brazier stands, and the tip of the oil lamp's spout, the lamp standing on the parapet. */
    val brazierAt: Pair<Int, Int> = across(BRAZIER_X) to floor + sized(BRAZIER_DOWN)
    private val lampRows = if (small) MINI_LAMP else OIL_LAMP
    private val lampTip = if (small) MINI_TIP else LAMP_TIP
    val lampAt: Pair<Int, Int> = across(LAMP_X) to parapet - lampRows.size + lampTip.second

    /** The lamp's top left corner: one more up and left for its outline. */
    val oilLampAt: Pair<Int, Int> = lampAt.first - lampTip.first - 1 to lampAt.second - lampTip.second - 1

    /** A ware on the stall: a jar, a basket of fruit, a brass plate, a rolled rug. */
    private fun ware(kind: Int): Picture =
        when (kind) {
            0 -> {
                picture(
                    mapOf('l' to brass.lit, 'p' to brass.plain, 's' to brass.shade, 'k' to wood.shade),
                    ".pk.",
                    "lpps",
                    "lpps",
                    ".ps.",
                )
            }

            1 -> {
                picture(mapOf('f' to fruit, 'w' to wood.lit, 'k' to wood.shade), ".f.f.", "fffff", "wwwkk")
            }

            2 -> {
                picture(mapOf('l' to brass.lit, 'p' to brass.plain, 's' to brass.shade), ".lps.", "lppps")
            }

            else -> {
                picture(
                    mapOf('r' to cloth.lit, 'p' to cloth.plain, 'd' to cloth.dark, 'g' to gold.lit),
                    "rpd",
                    "gpd",
                    "rpd",
                )
            }
        }

    private val brazier: Picture =
        picture(
            mapOf(
                'e' to if (tones.night) lamp else brass.dark,
                'c' to if (tones.night) flame else brass.ink,
                'r' to brass.lit,
                'b' to brass.plain,
                's' to brass.shade,
                'k' to brass.ink,
            ),
            "...e.e...",
            ".ccecccc.",
            "rrrbbbbss",
            ".rbbbbbs.",
            "..bbbss..",
            "..k...k..",
            ".k.....k.",
        )

    /**
     * The lamp's gold: a light of its own like the genie's, as bright as text allows, not the hour's muted tones, so
     * it shines against the sand-coloured parapet by day and by night; its outline a deep brown.
     */
    private val lampGold: Tones =
        SkySprites.textSafe(Color(LAMP_GOLD)).let { c ->
            val (lit, plain, shade, dark) = GLOW_STEPS.map { v -> Color(c.red * v, c.green * v, c.blue * v).toArgb() }
            Tones(lit, plain, shade, dark, LAMP_RIM.toInt())
        }

    /**
     * The oil lamp of the tale: a golden lamp with a long spout and a curled golden handle, a small one on a small
     * screen, rimmed in deep brown all round so it reads over the parapet; at dusk and at night its wick is lit.
     */
    val oilLamp: Picture =
        picture(
            mapOf(
                'f' to if (tones.night) lamp else 0,
                'o' to if (tones.night) lampWarm else lampGold.lit,
                'l' to lampGold.lit,
                'p' to lampGold.plain,
                's' to lampGold.shade,
                'd' to lampGold.dark,
                'k' to lampGold.ink,
            ),
            *lampRows.toTypedArray(),
        ).outlined(lampGold.ink, keep = if (tones.night) setOf(lamp) else emptySet())

    val nearLand: Picture =
        Picture(width, height).also { out ->
            // The floor: rows of tiles that widen towards us, then the quiet bottom darkening down.
            val joint = floorTones.shade
            for (x in 0 until width) {
                for (y in floor until quiet) {
                    val d = y - floor
                    val lean = (x - width / 2f) * (d + FLOOR_DEPTH) / FLOOR_LEAN
                    val across = floor((x - lean) / TILE_WIDE) != floor((x - 1 - lean) / TILE_WIDE)
                    out[x, y] = if (d in FLOOR_ROWS || across) joint else floorTones.plain
                }
                out.gradient(x, quiet, height, floorTones.plain, floorTones.dark, tones.dithering)
            }
            // The parapet: a lit coping, its face with arched openings the city shows through, a dark foot.
            for (x in 0 until width) {
                for (y in parapet until floor) {
                    out[x, y] =
                        when (y) {
                            parapet -> terrace.lit
                            floor - 1 -> terrace.dark
                            else -> terrace.plain
                        }
                }
            }
            // Its face carved with a row of small blind arches, their depth in shadow on the left, under the light.
            val panelTall = floor - parapet - 4
            if (panelTall >= 2) {
                val every = sized(PANEL_EVERY, 4)
                var x = every / 2
                while (x < width - 2) {
                    out.arch(x, parapet + 3, 3, panelTall, terrace.shade)
                    x += every
                }
            }
            if (!tiny) props(out)
            if (!tiny) palmTree(out)
            out.keepLow()
        }

    /** The palm on the terrace: a ringed trunk leaning a little right, its crown of fronds and dates. */
    private fun palmTree(out: Picture) {
        val (cx, cy) = crownAt
        val foot = floor + 1
        val tall = foot - cy
        for (r in 0..tall) {
            val t = r.toFloat() / max(1, tall)
            val x = palmX + (sized(PALM_LEAN) * t * t).roundToInt()
            val y = foot - r
            val thick = if (t < TRUNK_THIN && !small) 3 else 2
            // The stubs of old fronds: a dark ring now and then on its shaded side.
            val scar = r % TRUNK_RING == 0
            for (k in 0 until thick) {
                out[x + k, y] =
                    when {
                        k == thick - 1 -> if (scar) bark.dark else bark.shade
                        k == 0 -> bark.lit
                        else -> bark.plain
                    }
            }
            out[x + thick, y] = bark.dark
        }
        out.crown(cx + 1, cy, sized(FROND_REACH, 4), leaf, !small)
    }

    /** The awning and its stall, the brazier and the oil lamp. */
    private fun props(out: Picture) {
        // The stall in the awning's shade: a cloth hung at its back, the counter with its wares.
        val counterTop = floor - sized(COUNTER_UP)
        val counterFoot = floor + sized(COUNTER_DOWN)
        for (x in awningX + 2 until awningEnd) {
            for (y in awningFront until counterFoot) {
                out[x, y] =
                    when {
                        y < awningFront + 2 -> cloth.ink
                        y < counterTop -> cloth.dark
                        y == counterTop -> wood.lit
                        y == counterTop + 1 -> wood.shade
                        else -> cloth.shade
                    }
            }
        }
        if (!small) {
            var x = awningX + 4
            WARES.forEach { kind ->
                val p = ware(kind)
                if (x + p.width <= awningEnd - 2) out.draw(p, x, counterTop - p.height)
                x += p.width + 1
            }
        }
        // The awning: a striped cloth sloping down towards us, in the light.
        val stripe = max(2, sized(STRIPE))
        for (y in awningTop until awningFront) {
            val slant = ((awningFront - 1 - y) * AWNING_SLANT).roundToInt()
            for (x in awningX + slant until awningEnd) {
                val c = if (((x - awningX - slant / 2) / stripe) % 2 == 0) cloth else linen
                out[x, y] =
                    when {
                        x == awningX + slant -> c.shade
                        y == awningTop -> c.lit
                        else -> c.plain
                    }
            }
        }
        for (y in awningFront until counterFoot + 1) {
            out[awningX + 1, y] = wood.plain
            out[awningX + 2, y] = wood.ink
            if (awningEnd < width) out[awningEnd - 1, y] = wood.ink
        }
        if (!small) out.draw(brazier, brazierAt.first - brazier.width / 2, brazierAt.second - brazier.height + 1)
        out.draw(oilLamp, oilLampAt.first, oilLampAt.second)
    }

    // ---- What moves ----

    /**
     * Where the lanterns hang from the awning's front, one every [LANTERN_EVERY] columns from its left post to the
     * screen's edge, but none where the palm's trunk, nearer than the stall, would stand in front of it.
     */
    private val lanternsX: List<Int> =
        if (small || tiny) {
            emptyList()
        } else {
            generateSequence(awningX + LANTERN_FROM) { it + LANTERN_EVERY }
                .takeWhile { it < width - 2 }
                .filter { x ->
                    (awningFront..awningFront + LANTERN_TALL + CORDS.max()).all { y ->
                        val trunk = trunkX(y)
                        x + LANTERN_CLEAR < trunk || x - LANTERN_CLEAR > trunk + TRUNK_REACH
                    }
                }.toList()
        }

    /** The row each lantern's cord ends at: they hang at different lengths under the fringe. */
    private fun hangY(i: Int): Int = awningFront + FRINGE_TALL + CORDS[i % CORDS.size]

    private val lanternTop = awningFront - GLOW_REACH

    /** The lanterns as they flicker, the still look first, all bright; by day one look, unlit. */
    val lanternLooks: List<Picture> =
        if (lanternsX.isEmpty()) {
            emptyList()
        } else {
            val bottom = lanternsX.indices.maxOf { hangY(it) } + LANTERN_TALL + GLOW_REACH
            List(if (tones.night) LANTERN_LOOKS else 1) { look ->
                Picture(width, bottom - lanternTop).also { out ->
                    lanternsX.forEachIndexed { i, x ->
                        val level = if (look == 0) 2 else min(2, hash(3, i.toLong(), look.toLong(), 13))
                        val bright = look > 0 && hash(2, i.toLong(), look.toLong()) == 0
                        // The cord from the awning's front, behind the fringe.
                        for (y in awningFront until hangY(i)) out[x, y - lanternTop] = rope
                        lantern(out, x, hangY(i) - lanternTop, i, if (bright) 2 else level)
                    }
                }
            }
        }

    /**
     * A lantern hanging from row [y] at [x]: a pointed brass cap, a body of coloured glass, a brass foot and a tassel;
     * lit at [level] at night, its glow dithered into the air round it.
     */
    private fun lantern(
        out: Picture,
        x: Int,
        y: Int,
        i: Int,
        level: Int,
    ) {
        val big = i % 2 == 1
        val half = if (big) 2 else 1
        val glassTall = if (big) 3 else 2
        val mid = y + 3 + glassTall / 2
        if (tones.night && level > 0) {
            // A soft round glow in the air about it, smaller while it burns low.
            val reach = GLOW_REACH - 2 - (2 - level)
            for (dy in -reach..reach) {
                for (dx in -reach..reach) {
                    if (dx * dx + dy * dy <= reach * reach + 1) out[x + dx, mid + dy] = glowDim
                }
            }
        }
        val glass = if (tones.night) listOf(lampDim, lampWarm, lampWarm)[level] else tone(GLASSES[i % GLASSES.size])
        val glassSide = if (tones.night) lampDim else brass.shade
        val heart = if (tones.night && level == 2) lamp else glass
        out[x, y] = rope
        out[x, y + 1] = brass.plain
        for (dx in -half..half) out[x + dx, y + 2] = if (dx == half) brass.shade else brass.lit
        for (r in 0 until glassTall) {
            for (dx in -half..half) {
                out[x + dx, y + 3 + r] =
                    when {
                        abs(dx) == half && big -> brass.plain
                        dx == half -> glassSide
                        dx == 0 && r == glassTall / 2 -> heart
                        else -> glass
                    }
            }
        }
        for (dx in -half..half) out[x + dx, y + 3 + glassTall] = if (dx == half) brass.shade else brass.plain
        out[x, y + 4 + glassTall] = brass.shade
        out[x, y + 5 + glassTall] = if (big) brass.shade else 0
    }

    /** The awning's fringe as it stirs: scallops along its front edge, the still look first. */
    val fringeLooks: List<Picture> =
        if (tiny) {
            emptyList()
        } else {
            val w = awningEnd - awningX
            val stripe = max(2, sized(STRIPE))
            List(FRINGE_LOOKS) { look ->
                Picture(w, 3).also { out ->
                    for (x in 0 until w) {
                        val wave = if (look == 0) 0f else fringeWave(x, look)
                        val c = if ((x / stripe) % 2 == 0) cloth else linen
                        val scallop = if ((x % 4) in 1..2) 1 else 0
                        val drop =
                            scallop + (
                                if (wave > FRINGE_LIFT) {
                                    -1
                                } else if (wave < -FRINGE_LIFT) {
                                    1
                                } else {
                                    0
                                }
                            )
                        out[x, 0] = c.shade
                        if (drop >= 1) out[x, 1] = c.dark
                        if (drop >= 2) out[x, 2] = c.ink
                    }
                }
            }
        }

    /** The brazier's smoke as it rises: puffs that grow, drift right and thin out, in a cycle of looks. */
    private val smokeRise = sized(SMOKE_RISE, 4)
    val smokeLooks: List<Picture> =
        if (tiny || small) {
            emptyList()
        } else {
            val thick = tone(SMOKE, 1f, 0f)
            val thin = tone(SMOKE, SHADE, 0f)
            List(SMOKE_LOOKS) { look ->
                Picture(SMOKE_WIDE, smokeRise + 5).also { out ->
                    repeat(PUFFS) { i ->
                        val p = (look.toFloat() / SMOKE_LOOKS + i.toFloat() / PUFFS) % 1f
                        val y = smokeRise + 2 - (p * smokeRise).roundToInt()
                        val cx =
                            SMOKE_WIDE / 2 - 2 +
                                (p * p * SMOKE_DRIFT + sin(p * SMOKE_SWAY + i) * 0.8f).roundToInt()
                        val r = PUFF_FROM + p * PUFF_GROWS
                        // A round puff, light on its upper left and shaded on its lower right, thinning out higher up.
                        for (dy in -3..3) {
                            for (dx in -3..3) {
                                if (dx * dx + dy * dy > r * r + 0.3f) continue
                                // Thinning where the puff itself is, so its pixels do not crawl as it rises.
                                if (dither(dx + i * 5, dy, (p - SMOKE_THINS) / (1 - SMOKE_THINS))) continue
                                out[cx + dx, y + dy] = if (dx + dy > r * SMOKE_SHADOW) thin else thick
                            }
                        }
                    }
                }
            }
        }
    private val smokeAt = brazierAt.first - SMOKE_WIDE / 2 + 2 to brazierAt.second - brazier.height - smokeRise

    /** A puff from the oil lamp's spout: it rises a little, curls and is gone. */
    val puffLooks: List<Picture> =
        if (tiny || small) {
            emptyList()
        } else {
            val c = tone(SMOKE, PLAIN, PALACE_HAZE)
            val d = tone(SMOKE, SHADE, PALACE_HAZE)
            PUFF.map { rows ->
                picture(mapOf('a' to c, 'b' to d), *(List(PUFF_ROWS - rows.size) { "..." } + rows).toTypedArray())
            }
        }

    /** The lamp's glint: a small star, then a larger one, on its lit shoulder. */
    val glintLooks: List<Picture> =
        if (tiny || small) {
            emptyList()
        } else {
            val shine = if (tones.night) lamp else tone(SPARKLE)
            val ray = if (tones.night) lampWarm else gold.lit
            GLINTS.map { rows -> picture(mapOf('g' to shine, 'r' to ray), *rows.toTypedArray()) }
        }

    /**
     * The genie of the lamp, a figure of bright sky-blue magic, smoke below and a body above: smoke pouring from the
     * spout, the figure forming out of it, the figure with its violet turban, open arms and sash over a swirling
     * tail, and forming back into smoke. A light of its own, by day and by night, as bright as text allows, so blue
     * against the warm city that it stands out, and rimmed in deep navy all round, tail and all, so it reads over
     * the night sky and the palace walls alike.
     */
    val genieLooks: List<Picture> =
        if (tiny || small) {
            emptyList()
        } else {
            // As bright as text allows, its shades darker steps of that.
            val glows = { argb: Long ->
                val c = SkySprites.textSafe(Color(argb))
                val (lit, plain, shade, dark, ink) =
                    GLOW_STEPS.map { v -> Color(c.red * v, c.green * v, c.blue * v).toArgb() }
                Tones(lit, plain, shade, dark, ink)
            }
            val gleam = glows(GENIE_GLEAM)
            val light = glows(GENIE_LIGHT)
            val deep = glows(GENIE_DEEP)
            val cloth = glows(GENIE_CLOTH)
            // Its smoke: the same blue, lit on the left, shaded on the right.
            val smoke = Tones(gleam.lit, light.plain, deep.lit, deep.plain, GENIE_RIM.toInt())
            val colors =
                mapOf(
                    'L' to gleam.lit,
                    'P' to light.lit,
                    'S' to deep.lit,
                    'v' to cloth.lit,
                    'w' to cloth.plain,
                    'x' to cloth.shade,
                    'k' to smoke.ink,
                    'j' to if (tones.night) lamp else tone(TILE),
                )
            GENIE_LOOKS.map { (formed, tail, swirl) -> genieLook(colors, smoke, formed, tail, swirl) }
        }

    /**
     * One look of the genie: how much of the figure has [formed] (0 none, 1 all of it) out of the smoke, how much of
     * the tail rises from the spout (1 all of it), and how far round its swirl has turned.
     */
    private fun genieLook(
        colors: Map<Char, Int>,
        smoke: Tones,
        formed: Float,
        tail: Float,
        swirl: Float,
    ) = Picture(GENIE_WIDE, GENIE_TALL).also { out ->
        val body = GENIE.size
        // The tail: from the spout at the bottom, curling up into the figure, thinner towards the spout.
        val tailRows = GENIE_TALL - body + 2
        for (r in 0 until tailRows) {
            val u = r.toFloat() / (tailRows - 1)
            if (u > tail) continue
            val y = GENIE_TALL - 1 - r
            val sway = sin(u * PI * GENIE_TURNS + swirl * 2 * PI) * sin(u * PI) * GENIE_SWAY
            val cx = GENIE_FOOT + (GENIE_MIDDLE - GENIE_FOOT) * u + sway.toFloat()
            val half = TAIL_FROM + u * TAIL_GROWS
            for (x in (cx - half - 1).toInt()..(cx + half + 1).toInt()) {
                val d = x - cx
                if (abs(d) > half) continue
                out[x, y] =
                    if (d < -half / 2) {
                        smoke.lit
                    } else if (d > half / 2) {
                        smoke.shade
                    } else {
                        smoke.plain
                    }
            }
        }
        // The head of the rising smoke while it still pours out: a few small billows, lit on their upper left.
        if (tail < 1f) {
            val u = tail
            val cy = GENIE_TALL - 1 - (u * (tailRows - 1)).roundToInt()
            val sway = sin(u * PI * GENIE_TURNS + swirl * 2 * PI) * sin(u * PI) * GENIE_SWAY
            val cx = (GENIE_FOOT + (GENIE_MIDDLE - GENIE_FOOT) * u + sway.toFloat()).roundToInt()
            val r = 1f + u * BILLOW_GROWS
            BILLOWS.forEach { (ox, oy) ->
                val bx = cx + (ox * r).roundToInt()
                val by = cy + (oy * r).roundToInt()
                for (dy in -3..3) {
                    for (dx in -3..3) {
                        val d = dx * dx + dy * dy
                        if (d > r * r + 0.5f || out[bx + dx, by + dy] != 0) continue
                        out[bx + dx, by + dy] =
                            when {
                                dx + dy < -r / 2 -> smoke.lit
                                dx + dy > r / 2 -> smoke.shade
                                else -> smoke.plain
                            }
                    }
                }
            }
        }
        // The figure, forming from below: smoke first, then light.
        if (formed > 0f) genieFigure(out, colors, smoke, formed)
        // A dark rim round all of it, smoke and figure, so it stands out from the sky and the houses behind it.
        val drawn =
            (0 until GENIE_TALL).flatMap { y -> (0 until GENIE_WIDE).map { x -> x to y } }.filter { (x, y) ->
                out[x, y] != 0
            }
        drawn.forEach { (x, y) ->
            for ((dx, dy) in OUTLINE) if (out[x + dx, y + dy] == 0) out[x + dx, y + dy] = smoke.ink
        }
    }

    /** The genie's figure into [out], as much of it as has [formed], the rest of the way still [smoke]. */
    private fun genieFigure(
        out: Picture,
        colors: Map<Char, Int>,
        smoke: Tones,
        formed: Float,
    ) {
        val body = GENIE.size
        GENIE.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '.') return@forEachIndexed
                val scatter = if (tones.dithering) unit(x.toLong(), y.toLong(), 23) * (1 - GENIE_SWEEP) else 0f
                val order = (body - y).toFloat() / body * GENIE_SWEEP + scatter
                val color = colors.getValue(c)
                when {
                    order <= formed - GENIE_EDGE -> out[x, y] = color
                    order <= formed + GENIE_EDGE -> out[x, y] = if (c == 'v' || c == 'x') color else smoke.plain
                }
            }
        }
    }

    /** The flying carpet as it glides, a ripple running through it; a traveller sits on it. */
    val carpetLooks: List<Picture> =
        if (tiny) {
            emptyList()
        } else {
            val red = tone(CARPET, 1f, CARPET_HAZE)
            val redDark = tone(CARPET, SHADE, CARPET_HAZE)
            val border = tone(GOLD, PLAIN, CARPET_HAZE)
            val fringe = tone(LINEN, PLAIN, CARPET_HAZE)
            val robe = tone(ROBE, 1f, CARPET_HAZE)
            val robeDark = tone(ROBE, SHADE, CARPET_HAZE)
            val turban = tone(LINEN, 1f, CARPET_HAZE)
            val skin = tone(SKIN, 1f, CARPET_HAZE)
            List(CARPET_LOOKS) { look ->
                Picture(CARPET_WIDE + 2, CARPET_TALL).also { out ->
                    // A ripple runs back along it, stronger towards its trailing end on the left.
                    val lift = { x: Int ->
                        val wave = sin(2 * PI * (x / CARPET_WAVE - look / CARPET_LOOKS.toFloat())).toFloat()
                        (wave * RIPPLE * (1 - x.toFloat() / CARPET_WIDE)).roundToInt()
                    }
                    val deck = CARPET_TALL - 4
                    for (x in 0 until CARPET_WIDE) {
                        val y = deck + lift(x)
                        val end = x == 0 || x == CARPET_WIDE - 1
                        out[x + 1, y] =
                            if (end) {
                                border
                            } else if (x % 2 == 0) {
                                border
                            } else {
                                red
                            }
                        out[x + 1, y + 1] = if (end || x % 4 == 2) border else red
                        out[x + 1, y + 2] = redDark
                    }
                    for (k in 0..1) {
                        out[0, deck + 1 + k + lift(0)] = fringe
                        out[CARPET_WIDE + 1, deck + 1 + k + lift(CARPET_WIDE - 1)] = fringe
                    }
                    // The traveller, sitting cross-legged towards the back.
                    val sx = 4
                    val sy = deck + lift(sx - 1)
                    out[sx, sy - 1] = robeDark
                    out[sx + 1, sy - 1] = robe
                    out[sx + 2, sy - 1] = robeDark
                    out[sx, sy - 2] = robe
                    out[sx + 1, sy - 2] = robeDark
                    out[sx + 1, sy - 3] = skin
                    out[sx, sy - 4] = turban
                    out[sx + 1, sy - 4] = turban
                    out[sx + 1, sy - 5] = turban
                }
            }
        }

    /** The carpet's looks as it glides the other way, right to left. */
    val carpetLooksBack: List<Picture> = carpetLooks.map { it.mirrored() }

    /** Birds by day and at dusk, bats at night: a small flock as one picture, its wings beating from look to look. */
    val flockLooks: List<Picture> =
        if (tiny) {
            emptyList()
        } else {
            val bats = tones.dark
            val c = tone(if (bats) BAT else BIRD, 1f, PALACE_HAZE)
            val wings = if (bats) BAT_WINGS else BIRD_WINGS
            val places = if (bats) BAT_PLACES else BIRD_PLACES
            List(wings.size) { look ->
                Picture(FLOCK_WIDE, FLOCK_TALL).also { out ->
                    places.forEachIndexed { i, (px, py) ->
                        val w = wings[(look + i) % wings.size]
                        val jitter = if (bats) hash(2, look.toLong(), i.toLong(), 14) else 0
                        out.draw(picture(mapOf('k' to c), *w.toTypedArray()), px, py + jitter)
                    }
                }
            }
        }

    // ---- The layers ----

    override val layers: List<BackdropLayer> =
        listOf(skyLand, farLand, palace, city, nearLand).map { p ->
            val (y, cropped) = p.cropped()
            BackdropLayer(y, cropped)
        }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            if (twinkleLooks.isNotEmpty()) {
                add(PlacedPicture(twinkleLooks[if (calm) twinkle(step) else 0], 0, twinkleAt, SKY))
            }
            if (lively) flock(step)
            if (lively) carpet(step)
            val genie =
                when {
                    surprise != null -> surprise.age(GENIE_SURPRISE, step)
                    lively -> genieSince(step)
                    else -> -1L
                }
            // The lamp on the parapet, its puff and its genie, behind all that is nearer: the brazier's smoke, the
            // lanterns and the awning's fringe.
            if (lively && !genieOut(genie)) puff(step)
            genieAt(genie)
            if (smokeLooks.isNotEmpty()) {
                val look = if (calm) ((step / SMOKE_STEPS) % SMOKE_LOOKS).toInt() else 0
                add(PlacedPicture(smokeLooks[look], smokeAt.first, smokeAt.second, NEAR))
            }
            if (lanternLooks.isNotEmpty()) {
                val look = if (calm && lanternLooks.size > 1) flicker(step) else 0
                add(PlacedPicture(lanternLooks[look], 0, lanternTop, NEAR))
            }
            if (fringeLooks.isNotEmpty()) {
                add(PlacedPicture(fringeLooks[if (calm) stir(step) else 0], awningX, awningFront, NEAR))
            }
        }

    /** How far the fringe lifts or drops at [x] in its [look]th look, -1 to 1. */
    private fun fringeWave(
        x: Int,
        look: Int,
    ): Float = sin(2 * PI * (x / FRINGE_WAVE - look / FRINGE_LOOKS.toFloat())).toFloat()

    /** The stars at [step]: steady mostly, now and then some flare or fade. */
    private fun twinkle(step: Long): Int =
        hash(TWINKLE_ODDS, step / TWINKLE_STEPS, 15).let { if (it < TWINKLE_LOOKS) it else 0 }

    /** The lanterns at [step]: mostly bright, now and then some dimmer for a moment. */
    private fun flicker(step: Long): Int =
        hash(FLICKER_ODDS, step / FLICKER_STEPS, 16).let { if (it < LANTERN_LOOKS) it else 0 }

    /** The fringe at [step]: still mostly; a gust now and then runs through it for a few seconds. */
    private fun stir(step: Long): Int {
        val t = step % GUST_EVERY
        return if (t < GUST_LONG) 1 + ((t / STIR_STEPS) % (FRINGE_LOOKS - 1)).toInt() else 0
    }

    /** The carpet at [step], while lively: every [CARPET_PERIOD] steps or so it glides across, bobbing gently. */
    private fun MutableList<PlacedPicture>.carpet(step: Long) {
        val cycle = step / CARPET_PERIOD
        carpetAt(step - cycle * CARPET_PERIOD - hash(CARPET_SPREAD, cycle, 17), cycle)
    }

    /** The carpet [t] steps after it set out on its [cycle]th flight: which way and how high go with the [cycle]. */
    private fun MutableList<PlacedPicture>.carpetAt(
        t: Long,
        cycle: Long,
    ) {
        if (carpetLooks.isEmpty()) return
        val wide = carpetLooks[0].width
        if (t !in 0 until (width + wide) * CARPET_SLOW) return
        val along = (t / CARPET_SLOW).toInt()
        val rightward = cycle % 2 == 0L
        val look = ((t / CARPET_STEPS) % CARPET_LOOKS).toInt()
        val bob = (sin(2 * PI * t / BOB_STEPS) * BOB).roundToInt()
        val y = down(CARPET_LOW) - hash(max(1, sized(CARPET_SPAN)), cycle, 18) + bob
        if (rightward) {
            add(PlacedPicture(carpetLooks[look], -wide + along, y, PALACE))
        } else {
            add(PlacedPicture(carpetLooksBack[look], width - along, y, PALACE))
        }
    }

    /** The flock at [step], while lively: now and then it crosses the sky, right to left. */
    private fun MutableList<PlacedPicture>.flock(step: Long) {
        if (flockLooks.isEmpty()) return
        val cycle = step / FLOCK_PERIOD
        val t = step - cycle * FLOCK_PERIOD - hash(FLOCK_SPREAD, cycle, 19)
        if (t !in 0 until (width + FLOCK_WIDE).toLong()) return
        val y = down(FLOCK_LOW) - hash(max(1, sized(FLOCK_SPAN)), cycle, 20)
        add(PlacedPicture(flockLooks[((t / WING_STEPS) % flockLooks.size).toInt()], width - t.toInt(), y, FAR))
    }

    /** A puff from the oil lamp at [step], while lively: every [PUFF_PERIOD] steps or so. */
    private fun MutableList<PlacedPicture>.puff(step: Long) {
        if (puffLooks.isEmpty()) return
        val cycle = step / PUFF_PERIOD
        val t = step - cycle * PUFF_PERIOD - hash(PUFF_SPREAD, cycle, 21)
        if (t !in 0 until PUFF_LIFE) return
        val look = puffLooks[(t * puffLooks.size / PUFF_LIFE).toInt()]
        add(PlacedPicture(look, lampAt.first - 1, lampAt.second - look.height, NEAR))
    }

    /** The surprises (#332): the genie, where there is one. */
    override val surprises: Int get() = if (genieLooks.isEmpty()) 0 else 1

    override fun surpriseSteps(index: Int): Int = GENIE_TIMES.size * GENIE_STEPS

    /** How many steps ago the genie last started at [step]: it starts every [GENIE_PERIOD] steps or so. */
    private fun genieSince(step: Long): Long {
        val cycle = step / GENIE_PERIOD
        return step - cycle * GENIE_PERIOD - hash(GENIE_SPREAD, cycle, 22)
    }

    /** Whether the genie is out [since] steps after it started. */
    private fun genieOut(since: Long): Boolean =
        genieLooks.isNotEmpty() && since in 0 until GENIE_TIMES.size * GENIE_STEPS

    /**
     * The genie [since] steps after it started: the lamp glints, smoke pours from its spout and swirls up into the
     * genie, who hovers a moment, bobbing, then is smoke again, drawn back into the spout.
     */
    private fun MutableList<PlacedPicture>.genieAt(since: Long) {
        if (!genieOut(since)) return
        val t = since.toInt()
        val look = GENIE_TIMES[t / GENIE_STEPS]
        if (look < 0) {
            val glint = glintLooks[(t / GENIE_STEPS) % glintLooks.size]
            add(PlacedPicture(glint, lampAt.first + GLINT_AT.first, lampAt.second + GLINT_AT.second, NEAR))
        } else {
            val bob = if (look >= HOVER_LOOK) (t / GENIE_BOB) % 2 else 0
            add(PlacedPicture(genieLooks[look], lampAt.first - GENIE_FOOT, lampAt.second - GENIE_TALL + 1 - bob, NEAR))
        }
    }

    private companion object {
        const val QUIET_SHARE = 0.08f
        const val MIN_QUIET = 3
        const val NOISE = 1000
        val BAYER = Dither.bayerMatrix(4)
        const val BAYER_CELLS = 16f

        /** The scene's widest, and the room and width a phone has, at which the sprites are drawn full size. */
        const val MAX_SCENE = 170
        const val FULL_ROOM = 112f
        const val FULL_WIDTH = 137f
        const val MIN_SCALE = 0.3f
        const val MAX_SCALE = 1.2f
        const val SMALL_SCALE = 0.6f
        const val TINY_WIDTH = 30
        const val TINY_ROOM = 20

        /** The rows, as shares of the room: the wall's top, the palace's foot, the parapet. */
        const val WALL_AT = 0.42f
        const val WALL_TALL = 6
        const val PALACE_AT = 0.62f
        const val PARAPET_AT = 0.8f
        const val PARAPET_TALL = 8

        /** The layers. */
        const val SKY = 0
        const val FAR = 1
        const val PALACE = 2
        const val NEAR = 4

        /** The tones of a material, from the light to the outline; from [MID_VALUE] up they catch the light's tint. */
        const val PLAIN = 0.84f
        const val SHADE = 0.66f
        const val DARK = 0.48f
        const val INK = 0.32f
        const val MID_VALUE = 0.75f
        const val NIGHT_CONTRAST = 0.6f
        const val DUSK_CONTRAST = 0.75f
        const val DAY_CONTRAST = 0.8f
        const val NIGHT_LIGHT = 0.2f
        const val DUSK_LIGHT = 0.25f
        const val DAY_LIGHT = 0.12f
        const val NIGHT_SHADE = 0.35f
        const val DUSK_SHADE = 0.35f
        const val DAY_SHADE = 0.2f

        /** The desert's dust the distance hazes into, and how much of the sky is in it by day and at dusk. */
        const val DUST = 0xFFE8D0A8L
        const val DAY_DUST = 0.3f
        const val DUSK_DUST = 0.5f

        /** How far each part is lost in the haze. */
        const val WALL_HAZE = 0.5f
        const val DUNE_HAZE = 0.5f
        const val NEAR_DUNE_HAZE = 0.7f
        const val PALACE_HAZE = 0.28f
        const val BACK_HAZE = 0.3f
        const val FRONT_HAZE = 0.05f
        const val CARPET_HAZE = 0.12f

        /** The materials' colours by day. */
        const val SAND = 0xFFE2BA84L
        const val DUNE = 0xFFF0C88CL
        const val PLASTER = 0xFFF4E8D4L
        const val TILE = 0xFF30A4A0L
        const val GOLD = 0xFFF0C050L
        val HOUSES = longArrayOf(0xFFE8C08A, 0xFFD89C80)
        const val TERRACE = 0xFFDEB890L
        const val FLOOR = 0xFFB4846CL
        const val LEAF = 0xFF6A9A4CL
        const val BARK = 0xFFA07850L
        const val CLOTH = 0xFFC8383CL
        const val LINEN = 0xFFF2E6CCL
        const val WOOD = 0xFF8A5A38L
        const val BRASS = 0xFFDCA448L
        const val FRUIT = 0xFFF08A28L
        const val CARPET = 0xFFC02C40L
        const val ROBE = 0xFF3A6AAAL
        const val SKIN = 0xFFA06A44L
        const val SMOKE = 0xFFB8B0A8L
        const val BIRD = 0xFF2A2430L
        const val BAT = 0xFF14121CL
        val GLASSES = longArrayOf(0xFFC0443C, 0xFF3A9A8C, 0xFFD89A3A)

        /** The lights: windows and lanterns, warmer and dimmer ones, their glow; a window by day; a flame. */
        const val LAMP = 0xFFFFE27AL
        const val LAMP_WARM = 0xFFFFC05CL
        const val LAMP_DIM = 0xFFC07838L
        const val GLOW_DIM = 0xFF5A3A34L
        const val WINDOW = 0xFF3A2A30L
        const val FLAME = 0xFFF08A3AL
        const val GLOW_REACH = 4

        /** The moon: where, how big, its bite and tilt; its light and its rim over the sky. */
        const val MOON = 0xFFFFF2C8L
        const val MOON_X = 0.9f
        const val MOON_Y = 0.15f
        const val MOON_R = 5
        const val MOON_BITE = 0.5f
        const val MOON_BITE_R = 0.92f
        const val MOON_TILT = 0.7f
        const val MOON_SHARE = 0.9f
        const val MOON_EDGE = 0.65f

        /** The stars: how many on a phone at night and at dusk, how much they gather up high, their light. */
        const val STAR = 0xFFFFF4D8L
        const val STARS = 34
        const val DUSK_STARS = 8
        const val STAR_BIAS = 1.6f
        const val STAR_LOW = 6
        const val STAR_DIM = 0.35f
        const val STAR_BRIGHT = 0.6f
        const val STAR_FLARE = 0.9f
        const val STAR_FADE = 0.2f
        const val TWINKLE_EVERY = 4
        const val TWINKLE_LOOKS = 3
        const val TWINKLE_ODDS = 7
        const val TWINKLE_STEPS = 4L

        /** The far dunes: how tall, how wide, how sharp, where their lee side starts; the wall's merlons and towers. */
        const val DUNE_FAR_TALL = 13
        const val DUNE_NEAR_TALL = 8
        const val DUNE_CELL = 24
        const val DUNE_SHARP = 1.4f
        const val DUNE_LEE = 0.2f
        const val MERLON_SCALE = 0.7f
        const val TOWER_WIDE = 7
        const val TOWER_UP = 5
        const val TOWER_EVERY = 40

        /** The palace: its middle, the main hall, the wings, the domes, the minarets. */
        const val PALACE_X = 0.6f

        /** The palace in the smallest previews: where its foot is, its hall, dome and minarets, the room kept clear. */
        const val TINY_PALACE_AT = 0.8f
        const val TINY_HALL = 2
        const val TINY_HALF = 3
        const val TINY_DOME_HALF = 3
        const val TINY_DOME_TALL = 6
        const val TINY_MINARET = 7
        const val TINY_MINARET_OFF = 5
        const val TINY_CLEAR = 6
        const val MAIN_HALF = 15
        const val MAIN_TALL = 19
        const val MAIN_ARCHES = 5
        const val MAIN_ARCH = 6
        const val ARCH_WIDE_FROM = 4
        const val FRIEZE_SCALE = 0.7f
        const val GATE_WIDE = 5
        const val GATE_FROM = 7
        const val GATE_GLOW = 3
        const val SIDE_SHARE = 8
        const val WING_TALL = 13
        const val WING_WIDE = 11
        const val WING_ARCH = 4
        const val SMALL_DRUM = 2
        const val SMALL_DOME_HALF = 5
        const val SMALL_DOME_TALL = 9
        const val SMALL_FINIAL = 3
        const val DRUM_HALF = 8
        const val DRUM_TALL = 4
        const val DOME_HALF = 11
        const val DOME_TALL = 24
        const val DOME_FINIAL = 5
        const val FINIAL_BALL = 3
        const val MINARET_GAP = 4
        const val MINARET_TALL = 54
        const val MINARET_STEP = 5
        const val BIG_MINARET = 24
        const val CAP_SHARE = 8
        const val FINIAL_MINARET = 2
        const val BALCONY_LOW = 0.36f
        const val BALCONY_HIGH = 0.04f
        const val SLIT_EVERY = 7
        const val RIB_SCALE = 0.8f
        const val RIB_FROM = 5
        const val RIBS = 8

        /** An onion dome: how wide its foot is, where it is widest, how it narrows to its point; how it is lit. */
        const val FOOT = 0.72f
        const val BELLY = 0.3f
        val ONION = floatArrayOf(1f, 0.98f, 0.9f, 0.76f, 0.56f, 0.36f, 0.21f, 0.11f, 0.05f, 0f)
        const val LEAN = 0.6f
        const val LIGHT_X = 0.55f
        const val LIGHT_UP = 0.6f
        const val LIGHT_Z = 0.55f
        const val GLINT = 0.66f
        const val LIT_LIGHT = 0.4f
        const val SHADE_LIGHT = 0.04f
        const val BLEND = 0.06f

        /** The houses: where the rows' roofs are, how they vary, how wide; their sides, oriels, domes and towers. */
        const val BACK_AT = 0.5f
        const val BACK_VARY = 6
        const val FRONT_AT = 0.64f
        const val FRONT_VARY = 6
        const val FRONT_SEED = 100L
        const val HOUSE_MIN = 9
        const val HOUSE_SPREAD = 8
        const val HOUSE_SIDE = 5
        const val GATE_CLEAR = 9
        const val DOME_HOUSE = 10
        const val TOWER_HOUSE = 11
        const val ORIEL_HOUSE = 11
        const val ORIEL_WIDE = 7
        const val ORIEL_TALL = 5
        const val WIDE_WINDOW_SCALE = 0.8f
        const val LIT_ODDS = 10
        const val LIT_SHARE = 2

        /** The palms in the city: where, how tall, their fronds. */
        val CITY_PALMS = listOf(0.24f, 0.9f)
        const val CITY_PALM_TALL = 12
        const val SMALL_FROND = 7

        /**
         * The palm on the terrace: where, how it leans, where its crown is;
         * its fronds, as angle and length, and dates.
         */
        const val PALM_X = 0.9f
        const val PALM_LEAN = 7
        const val CROWN_AT = 0.26f
        const val TRUNK_THIN = 0.5f
        const val TRUNK_RING = 3
        const val FROND_REACH = 16
        const val DROOP = 0.7f
        const val LEAFLET = 3.4f
        val FRONDS =
            listOf(
                185f to 0.8f,
                165f to 1f,
                140f to 0.8f,
                112f to 0.55f,
                80f to 0.5f,
                52f to 0.75f,
                25f to 1f,
                3f to 0.95f,
                -25f to 0.6f,
                212f to 0.55f,
            )
        val DATES = listOf(-1 to 1, 0 to 2, 1 to 1, -1 to 2, 1 to 2, 0 to 3, 2 to 2)

        /** The awning: where, how deep, its slant and stripes; the stall's counter and wares. */
        const val AWNING_X = 0.69f
        const val AWNING_AT = 0.6f
        const val AWNING_DEEP = 6
        const val AWNING_SLANT = 0.7f
        const val PALM_GAP = 3
        const val STRIPE = 5
        const val COUNTER_UP = 6
        const val COUNTER_DOWN = 3
        val WARES = listOf(0, 1, 2, 3, 1, 0)

        /** The parapet's blind arches; the floor's tiles. */
        const val PANEL_EVERY = 11
        const val FLOOR_LEAN = 30f
        const val FLOOR_DEPTH = 6
        const val TILE_WIDE = 18f
        val FLOOR_ROWS = setOf(5)

        /**
         * The lanterns under the awning: the first so far right of its left edge, one every so many columns, each
         * so far clear of the palm's trunk (as wide as [TRUNK_REACH]); their cords' lengths under the fringe.
         */
        const val LANTERN_FROM = 5
        const val LANTERN_EVERY = 7
        const val LANTERN_CLEAR = 3
        const val TRUNK_REACH = 4
        const val FRINGE_TALL = 2
        val CORDS = listOf(1, 3, 2, 4)
        const val LANTERN_TALL = 9
        const val LANTERN_LOOKS = 4
        const val FLICKER_ODDS = 9
        const val FLICKER_STEPS = 3L

        /** The brazier and the oil lamp: where. */
        const val BRAZIER_X = 0.61f
        const val BRAZIER_DOWN = 6
        const val LAMP_X = 0.53f

        /** The fringe: its looks, its wave, its gusts. */
        const val FRINGE_LOOKS = 4
        const val FRINGE_WAVE = 9f
        const val FRINGE_LIFT = 0.5f
        const val STIR_STEPS = 4L
        const val GUST_EVERY = 72L
        const val GUST_LONG = 32L

        /** The smoke: how high it rises, how wide, its looks and puffs, how it drifts, grows and thins, how fast. */
        const val SMOKE_RISE = 20
        const val SMOKE_WIDE = 13
        const val SMOKE_LOOKS = 24
        const val PUFFS = 7
        const val SMOKE_DRIFT = 4f
        const val SMOKE_SWAY = 9f
        const val PUFF_FROM = 1.1f
        const val PUFF_GROWS = 1.9f
        const val SMOKE_THINS = 0.45f
        const val SMOKE_SHADOW = 0.4f
        const val SMOKE_STEPS = 3L

        /** The oil lamp's puff: its looks, how often, how long. */
        const val PUFF_ROWS = 8
        val PUFF =
            listOf(
                listOf(".a.", ".a."),
                listOf(".a.", "a..", ".a.", ".a."),
                listOf("aa.", "a.b", ".a.", "a..", ".b."),
                listOf(".ab", "a..", "..b", ".a.", "b..", "..."),
                listOf("b.b", ".b.", "...", "b..", "...", "...", "..."),
                listOf(".b.", "...", "..b", "...", "...", "...", "...", "..."),
            )
        const val PUFF_PERIOD = 240L
        const val PUFF_SPREAD = 120
        const val PUFF_LIFE = 30L

        /** The oil lamp, its spout's tip on it, and where on it it glints. */
        val OIL_LAMP =
            listOf(
                "....o..........",
                "...lpd.........",
                "..llppd.......f",
                ".ldddddd.....pk",
                "l.lpppppps..ps.",
                "l.lppppppppps..",
                ".llpppppppss...",
                "...ksssssss....",
                "....kspsk......",
                "...kkkkkkk.....",
            )
        val LAMP_TIP = 14 to 2
        val MINI_LAMP =
            listOf(
                "...o.....",
                "..lpd...f",
                ".ldddd.pk",
                "l.lppppps",
                ".llpppss.",
                "...kkkk..",
            )
        val MINI_TIP = 8 to 1
        val GLINT_AT = -12 to 0
        const val SPARKLE = 0xFFFFF0C8L
        val GLINTS =
            listOf(
                listOf(".....", "..r..", ".rgr.", "..r..", "....."),
                listOf("..r..", "..g..", "rgggr", "..g..", "..r.."),
            )

        /**
         * The genie: its blues (gleam, light, deep), its turban and sash, its rim; its figure over the tail, where its
         * middle is, where the tail meets the spout; how its tail grows and swirls; how it forms; its looks in turn
         * (pouring out, forming, hovering, back into smoke, -1 for the lamp's glint), each [GENIE_STEPS] long; how
         * often.
         */
        const val LAMP_GOLD = 0xFFFFC83CL
        const val LAMP_RIM = 0xFF2A1606L
        const val GENIE_GLEAM = 0xFF7FD3FFL
        const val GENIE_LIGHT = 0xFF3FA9F5L
        const val GENIE_DEEP = 0xFF1C5FA8L
        const val GENIE_CLOTH = 0xFFB070E8L
        const val GENIE_RIM = 0xFF08142EL
        val GLOW_STEPS = listOf(1f, 0.84f, 0.66f, 0.5f, 0.36f)
        val GENIE =
            listOf(
                ".........j.........",
                "........vjw........",
                "......vvwwwwx......",
                ".....vvwwwwwxx.....",
                ".....vwwwjwwwx.....",
                "......xxxxxxx......",
                "......LPPPPPS......",
                "......PkPPPkS......",
                "......LPPPPSS......",
                ".......PPSPS.......",
                "........PSS........",
                "......LPPPPSS......",
                ".L..LLPPPPPPPSS..S.",
                "LPS.LPPPPPPPPPS.LPS",
                ".LPLLPPPPPPPPPSLPS.",
                "..LPPPPPPPPPPPPPS..",
                "....LPPPPPPPPPS....",
                ".....SPPPPPPPS.....",
                "......xwwvwwx......",
                "......wwxwwxx......",
                "......PPPPPS.......",
                ".......PPPS........",
                ".......PPSS........",
            )
        const val GENIE_WIDE = 19
        const val GENIE_TALL = 36
        const val GENIE_MIDDLE = 9f
        const val GENIE_FOOT = 2
        const val GENIE_TURNS = 1.5
        const val GENIE_SWAY = 2.6
        const val TAIL_FROM = 1.5f
        const val TAIL_GROWS = 2.6f
        const val GENIE_SWEEP = 0.75f
        const val GENIE_EDGE = 0.18f
        val GENIE_LOOKS =
            listOf(
                Triple(0f, 0.3f, 0f),
                Triple(0f, 0.6f, 0f),
                Triple(0f, 0.9f, 0f),
                Triple(0.35f, 1f, 0f),
                Triple(0.7f, 1f, 0f),
                Triple(1f, 1f, 0f),
                Triple(1f, 1f, 1 / 3f),
                Triple(1f, 1f, 2 / 3f),
            )
        val GENIE_TIMES =
            listOf(-1, -1, -1, 0, 1, 2, 3, 4) + List(GENIE_HOVER) { HOVER_LOOK + it % 3 } + listOf(4, 3, 2, 1, 0, -1)
        const val GENIE_HOVER = 28
        const val HOVER_LOOK = 5
        const val GENIE_BOB = 8
        val BILLOWS = listOf(0f to 0f, -0.9f to 0.6f, 0.8f to 0.9f)
        const val BILLOW_GROWS = 1.6f
        val OUTLINE = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)
        const val GENIE_STEPS = 2
        const val GENIE_PERIOD = 2000L
        const val GENIE_SPREAD = 800

        /** The surprise the genie is (#332). */
        const val GENIE_SURPRISE = 0

        /** The carpet: its size, looks, how often, how slow, where. */
        const val CARPET_WIDE = 13
        const val CARPET_TALL = 10
        const val CARPET_WAVE = 12f
        const val RIPPLE = 1.4f
        const val CARPET_LOOKS = 4
        const val CARPET_STEPS = 3L
        const val CARPET_PERIOD = 1400L
        const val CARPET_SPREAD = 500
        const val CARPET_SLOW = 2L
        const val CARPET_LOW = 0.2f
        const val CARPET_SPAN = 10
        const val BOB_STEPS = 48.0
        const val BOB = 1.2

        /** The flock: its birds' and bats' wings and places, how big it is, how often, where. */
        val BIRD_WINGS =
            listOf(
                listOf("k...k", ".k.k.", "..k.."),
                listOf(".....", "kk.kk", "..k.."),
                listOf(".....", ".kkk.", "k.k.k"),
            )
        val BAT_WINGS =
            listOf(
                listOf("kk...kk", ".kkkkk.", "...k..."),
                listOf(".......", "kkkkkkk", ".k.k.k."),
                listOf(".......", ".kkkkk.", "kk.k.kk"),
            )
        val BIRD_PLACES = listOf(0 to 3, 6 to 0, 11 to 4, 15 to 1)
        val BAT_PLACES = listOf(0 to 2, 9 to 0, 16 to 3)
        const val FLOCK_WIDE = 24
        const val FLOCK_TALL = 8
        const val FLOCK_PERIOD = 800L
        const val FLOCK_SPREAD = 300
        const val FLOCK_LOW = 0.16f
        const val FLOCK_SPAN = 10
        const val WING_STEPS = 2L
    }
}

/**
 * This picture one pixel bigger all round, with an outline in [ink] round its shape: on every clear pixel outside it
 * that touches one of its coloured pixels. Not on the clear pixels it encloses, such as the hole in a handle's curl,
 * and not round its own [ink] or [keep] pixels (such as a flame), so a thin line drawn in ink stays thin.
 */
private fun Picture.outlined(
    ink: Int,
    keep: Set<Int> = emptySet(),
): Picture =
    Picture(width + 2, height + 2).also { out ->
        out.draw(this, 1, 1)
        // The clear pixels outside the shape: those reached from its border without crossing it.
        val outside = BooleanArray(out.width * out.height)
        val todo = ArrayDeque(listOf(0 to 0))
        outside[0] = true
        while (todo.isNotEmpty()) {
            val (x, y) = todo.removeFirst()
            listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { (nx, ny) ->
                val i = ny * out.width + nx
                if (nx in 0 until out.width && ny in 0 until out.height && !outside[i] && out[nx, ny] == 0) {
                    outside[i] = true
                    todo.addLast(nx to ny)
                }
            }
        }
        val coloured = { x: Int, y: Int -> this[x, y].let { it != 0 && it != ink && it !in keep } }
        for (y in -1..height) {
            for (x in -1..width) {
                val near = coloured(x - 1, y) || coloured(x + 1, y) || coloured(x, y - 1) || coloured(x, y + 1)
                if (outside[(y + 1) * out.width + x + 1] && near) out[x + 1, y + 1] = ink
            }
        }
    }

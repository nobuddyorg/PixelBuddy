package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The looks of the moving sky's sprites (#81), drawn from code in whole sky pixels: no image files, and every design
 * is our own, the saucer too. A sprite that can pass behind text is never brighter than [TEXT_SAFE_LUMINANCE], so
 * light text keeps a contrast of 4.5:1 over it. Only the moon is brighter: it stays in the strip above home's header,
 * where there is no text. What lies over the sky like a veil (fog, the rainbow, a lightning flash) is never brighter
 * than the sky there or that limit, whichever is brighter.
 */
internal object SkySprites {
    /** The moon's radius in sky pixels: a disc 11 pixels across. */
    const val MOON_RADIUS: Int = 5
    const val MOON_SIZE: Int = 2 * MOON_RADIUS + 1

    /** How many looks the moon has through a month, from new moon to new moon. */
    const val MOON_LOOKS: Int = 16

    /** The relative luminance a sprite behind text may have at most: 4.7:1 against [PixelBuddyColors.Text]. */
    const val TEXT_SAFE_LUMINANCE: Float = 0.15f

    val StarDim: Color = Color(0xFF3E4470)
    val StarBright: Color = Color(0xFF626894)

    /** A shooting star's tail behind its [StarBright] head, fading out. */
    val Tail: List<Color> = listOf(Color(0xFF575C88), Color(0xFF4A4F7C), Color(0xFF3E4470), Color(0xFF32375E))

    val MoonLit: Color = Color(0xFFCFCAB4)

    /** The moon's dark side, faintly lit by the earth, so a new moon is still a round shape. */
    val MoonShade: Color = Color(0xFF2A2F4F)

    /** A bird is a dark shape against the light sky of the day. */
    val Bird: Color = Color(0xFF1C1A2E)

    val Raindrop: Color = Color(0xFF4E5A80)

    /**
     * The storm cloud while a time limit is near (#101): slate grey with a darker underside, so it shows over the dark
     * top of the sky and stands dark against a bright one; its rain is [Raindrop], its snow [Snow].
     */
    val StormCloud: Color = Color(0xFF4A4C62)
    val StormCloudShade: Color = Color(0xFF2E3044)
    val Leaves: List<Color> = listOf(textSafe(Color(0xFFE07A2E)), textSafe(Color(0xFF9A5A2A)))

    /** Snow and a firefly's glow are as light as [notBrighter] lets them be over the sky where they are. */
    val Snow: Color = Color(0xFFF0F4FF)
    val FireflyGlow: Color = Color(0xFFD8F060)

    /** The aurora's green low down and its teal higher up: faint, well below [TEXT_SAFE_LUMINANCE]. */
    val Aurora: List<Color> = listOf(Color(0xFF1A6446), Color(0xFF1A5666))

    /** The saucer: its dome, its body, its underside and its lights. */
    val UfoDome: Color = textSafe(Color(0xFF8FF0E0))
    val UfoBody: Color = textSafe(Color(0xFFB0B4C8))
    val UfoUnderside: Color = Color(0xFF3A3E56)
    val UfoLight: Color = textSafe(Color(0xFFFFD060))
    val UfoBeam: Color = textSafe(Color(0xFFC0FFE0))

    /** The rainbow's bands from the outside in, mixed into the sky. */
    val RainbowBands: List<Color> =
        listOf(
            Color(0xFFFF4040),
            Color(0xFFFF9A30),
            Color(0xFFFFE040),
            Color(0xFF50D060),
            Color(0xFF4090FF),
            Color(0xFF6050E0),
            Color(0xFFB060E0),
        )

    /** The brightest a lightning flash makes the dark upper sky: a white veil this strong. */
    const val FLASH_ALPHA: Float = 0.12f

    /** Cloud pixels: none, body, the shaded underside. */
    const val CLEAR: Int = 0
    const val BODY: Int = 1
    const val SHADE: Int = 2

    /** The moon's pixels: outside the disc, its dark side, its lit side. */
    const val UNLIT: Int = 1
    const val LIT: Int = 2

    private val LargeCloud =
        cloud(
            "........XXXX............",
            ".....XXXXXXXX...XXX.....",
            "...XXXXXXXXXXXXXXXXXX...",
            "..XXXXXXXXXXXXXXXXXXXXX.",
            "XXXXXXXXXXXXXXXXXXXXXXXX",
            "XXXXXXXXXXXXXXXXXXXXXXXX",
            "oXXXXXXXXXXXXXXXXXXXXXXo",
            ".oooooooooooooooooooooo.",
        )
    private val MediumCloud =
        cloud(
            ".....XXXX......",
            "..XXXXXXXXXXX..",
            ".XXXXXXXXXXXXX.",
            "XXXXXXXXXXXXXXX",
            ".ooooooooooooo.",
        )
    private val SmallCloud =
        cloud(
            "..XXX....",
            ".XXXXXXX.",
            "ooooooooo",
        )

    /** Heavier and flatter than the large cloud, with a broad dark underside. */
    private val StormCloudPixels =
        cloud(
            "......XXXXX....XXXX.....",
            "...XXXXXXXXXXXXXXXXXX...",
            ".XXXXXXXXXXXXXXXXXXXXXX.",
            "XXXXXXXXXXXXXXXXXXXXXXXX",
            "XXXXXXXXXXXXXXXXXXXXXXXX",
            "oXXXXXXXXXXXXXXXXXXXXXXo",
            "oooooooooooooooooooooooo",
            ".oooooooooooooooooooooo.",
        )

    /** Wings up, wings down. */
    private val BirdUp = shape("X", "X.X", ".X.")
    private val BirdDown = shape("X", ".X.", "X.X")

    /** A hot-air balloon: its envelope, a stripe down the middle, the ropes and the basket. */
    private val Balloon =
        shape(
            "ABrk",
            "..AAA..",
            ".AABAA.",
            "AABBBAA",
            "AABBBAA",
            ".AABAA.",
            "..AAA..",
            "..r.r..",
            "..r.r..",
            "..kkk..",
        )

    /** A blimp heading right: its fins at the back, its body, the shaded underside and the gondola. */
    private val Blimp =
        shape(
            "FXog",
            "F...XXXXXXX...",
            "FFXXXXXXXXXXX.",
            ".XXXXXXXXXXXXX",
            "FFooooooooooo.",
            "F.....gg......",
        )

    /** A paper plane heading right: its wing and its fold below. */
    private val PaperPlane =
        shape(
            "Xo",
            "XX...",
            ".XXXX",
            "..oo.",
        )

    /** A plain saucer: a dome, the rim with two groups of lights that take turns, and the underside. */
    private val Ufo =
        shape(
            "dXoLM",
            "...ddd...",
            ".XXXXXXX.",
            "XLXXMXXLX",
            ".ooooooo.",
        )

    /** The beam's cone below the saucer; drawn faintly, see [BEAM_ALPHA]. */
    private val Beam =
        shape(
            "b",
            "..bbb..",
            "..bbb..",
            ".bbbbb.",
            ".bbbbb.",
            ".bbbbb.",
            "bbbbbbb",
            "bbbbbbb",
            "bbbbbbb",
        )

    /**
     * The pixels of [sprite] at [level] (see [PlacedSprite]), row by row: [CLEAR] or an index into its [palette].
     * Not for clouds or the moon, which have their own.
     */
    fun pixels(
        sprite: SkySprite,
        level: Int,
    ): IntArray =
        when (sprite) {
            SkySprite.Bird -> if (level == 0) BirdUp else BirdDown
            SkySprite.Balloon -> Balloon
            SkySprite.Blimp -> Blimp
            SkySprite.PaperPlane -> PaperPlane
            SkySprite.Ufo -> Ufo
            SkySprite.Beam -> Beam
            SkySprite.StormCloud -> StormCloudPixels
            else -> throw IllegalArgumentException("$sprite has no pixels of its own")
        }

    /**
     * The colours of [sprite]'s [pixels] at [level], from index 1 on; the balloon and the blimp's fins take the
     * [accent]. All of them [textSafe].
     */
    fun palette(
        sprite: SkySprite,
        level: Int,
        accent: Color,
    ): List<Color> =
        when (sprite) {
            SkySprite.Bird -> {
                listOf(Bird)
            }

            SkySprite.Balloon -> {
                val envelope = textSafe(accent)
                listOf(envelope, mix(envelope, Color.Black, DARKER), Color(0xFF2A2433), textSafe(Color(0xFFB07840)))
            }

            SkySprite.Blimp -> {
                val body = textSafe(Color(0xFFC8CCD8))
                listOf(textSafe(accent), body, mix(body, Color.Black, DARKER), Color(0xFF2A2840))
            }

            SkySprite.PaperPlane -> {
                val paper = textSafe(Color.White)
                listOf(paper, mix(paper, Color.Black, DARKER))
            }

            SkySprite.Ufo -> {
                // The two groups of lights take turns; an unlit one is the rim's colour.
                val (first, second) = if (level == 0) UfoLight to UfoBody else UfoBody to UfoLight
                listOf(UfoDome, UfoBody, UfoUnderside, first, second)
            }

            SkySprite.Beam -> {
                listOf(UfoBeam)
            }

            SkySprite.StormCloud -> {
                listOf(StormCloud, StormCloudShade)
            }

            else -> {
                throw IllegalArgumentException("$sprite has no palette of its own")
            }
        }

    /**
     * The aurora over [width] × [height] sky pixels, its top on the first row: [CLEAR] or 1 + an index into [Aurora].
     * Two curtains, dithered, that wave across and fade upwards; the pattern repeats every [width] pixels, so it
     * can move round.
     */
    fun auroraPixels(
        width: Int,
        height: Int,
    ): IntArray {
        val pixels = IntArray(width * height)
        val length = height * AURORA_LENGTH
        for (curtain in 0 until AURORA_CURTAINS) {
            val base = height * (AURORA_BASE + AURORA_STEP * curtain)
            val waves = curtain + 2
            for (x in 0 until width) {
                val across = x.toFloat() / width
                val bottom = base + height * AURORA_WAVE * sin(2 * PI * (waves * across + curtain / 3.0)).toFloat()
                // Brighter rays here and there along the curtain.
                val ray =
                    RAY_FLOOR + (1 - RAY_FLOOR) * (0.5f + 0.5f * sin(2 * PI * AURORA_RAYS * across + curtain).toFloat())
                for (y in 0 until height) {
                    val up = (bottom - y) / length
                    if (up < 0 || up >= 1) continue
                    if (!lit(x, y, AURORA_DENSITY * (1 - up) * ray)) continue
                    pixels[y * width + x] = if (up < AURORA_GREEN) 1 else 2
                }
            }
        }
        return pixels
    }

    /**
     * A band of fog over [width] × [height] sky pixels: [CLEAR] or 1, dithered. Thickest in its middle and thinning
     * out slowly towards its top and bottom, so it has no edge to see; those soft edges also rise and fall along it,
     * and it is thicker in some places than in others. The pattern repeats every [width] pixels, so it can drift
     * round.
     */
    fun fogPixels(
        width: Int,
        height: Int,
    ): IntArray =
        IntArray(width * height) { i ->
            val x = i % width
            val y = i / width
            val turn = 2 * PI * x / width
            // The middle wanders up and down a little along the band, so its soft edges aren't straight.
            val wander = FOG_WANDER * sin(FOG_EDGE_WAVES * turn + 1.3)
            val t = ((y + 0.5) / height + wander).coerceIn(0.0, 1.0)
            val across = sin(PI * t).let { it * it }.toFloat()
            val patches = 0.5 + 0.3 * sin(FOG_WAVES * turn) + 0.2 * sin(FOG_PATCH_WAVES * turn + 2.0)
            val along = FOG_FLOOR + (1 - FOG_FLOOR) * patches.toFloat()
            if (lit(x, y, FOG_DENSITY * across * along)) 1 else CLEAR
        }

    /** A fog pixel over [sky], the sky's colour at its row: a sky-tinted grey, [notBrighter] than the sky. */
    fun fogColor(sky: Color): Color = notBrighter(mix(sky, FOG, FOG_TINT), sky)

    /**
     * Where the rainbow lies in [area]: an arc of [RainbowBands] around a point below the lower left, dithered,
     * never above [SkyArea.top]. In its box at [Arc.x], [Arc.y], each pixel is [CLEAR] or 1 + its band.
     */
    fun rainbow(area: SkyArea): Arc {
        val radius = min(area.width * RAINBOW_RADIUS, area.height * RAINBOW_MAX_RADIUS)
        val centreX = area.width * RAINBOW_CENTRE
        val centreY = area.height + radius / RAINBOW_BELOW
        val left = max(0, floor(centreX - radius).toInt())
        val right = min(area.width, ceil(centreX + radius).toInt())
        val top = max(area.top, floor(centreY - radius).toInt())
        val width = max(0, right - left)
        val height = max(0, area.height - top)
        val bands = RainbowBands.size
        val pixels =
            IntArray(width * height) { i ->
                val x = left + i % width
                val y = top + i / width
                val inside = (radius - hypot(x + 0.5f - centreX, y + 0.5f - centreY)) / RAINBOW_BAND
                if (inside >= 0 && inside < bands && lit(x, y, RAINBOW_DENSITY)) 1 + inside.toInt() else CLEAR
            }
        return Arc(left, top, width, height, pixels)
    }

    /** The rainbow's box in the sky and its pixels, see [rainbow]. */
    class Arc(
        val x: Int,
        val y: Int,
        val width: Int,
        val height: Int,
        val pixels: IntArray,
    )

    /** A snowflake over [sky], the sky's colour at its row: whitish, [notBrighter] than the sky. */
    fun snowColor(sky: Color): Color = notBrighter(Snow, sky)

    /**
     * A firefly over [sky], the sky's colour at its row, glowing dim (1) or bright (2): yellowish green, [notBrighter]
     * than the sky, so over a bright evening sky it is a speck of another colour rather than a dark one.
     */
    fun fireflyColor(
        level: Int,
        sky: Color,
    ): Color {
        val glow = notBrighter(FireflyGlow, sky)
        return if (level >= 2) glow else mix(sky, glow, DIM_GLOW)
    }

    /** A pixel of [band] over [sky], the sky's colour at its row: a faint tint, [notBrighter] than the sky. */
    fun rainbowColor(
        band: Int,
        sky: Color,
    ): Color = notBrighter(mix(sky, RainbowBands[band], RAINBOW_TINT), sky)

    /**
     * How strong a lightning flash's white veil may be over [sky]: [FLASH_ALPHA] at most, less where that would make
     * the sky brighter than [notBrighter] allows, and none over a sky that is that bright already.
     */
    fun flashAlpha(sky: Color): Float {
        val limit = max(sky.luminance(), TEXT_SAFE_LUMINANCE)
        if (mix(sky, Color.White, FLASH_ALPHA).luminance() <= limit) return FLASH_ALPHA
        var low = 0f
        var high = FLASH_ALPHA
        repeat(SEARCH_STEPS) {
            val middle = (low + high) / 2
            if (mix(sky, Color.White, middle).luminance() <= limit) low = middle else high = middle
        }
        return low
    }

    /** Whether the pixel at [x], [y] of something [density] (0 to 1) thick shows: ordered dithering, like the sky. */
    private fun lit(
        x: Int,
        y: Int,
        density: Float,
    ): Boolean = BAYER[y % BAYER.size][x % BAYER.size] + 0.5f < density * BAYER.size * BAYER.size

    /** A cloud's pixels, row by row: [CLEAR], [BODY] or [SHADE]. */
    fun cloudPixels(sprite: SkySprite): IntArray =
        when (sprite) {
            SkySprite.LargeCloud -> LargeCloud
            SkySprite.MediumCloud -> MediumCloud
            SkySprite.SmallCloud -> SmallCloud
            else -> throw IllegalArgumentException("$sprite is no cloud")
        }

    /** Parses a cloud drawn as text: 'X' is its body, 'o' its shaded underside, '.' the sky behind it. */
    private fun cloud(vararg rows: String): IntArray = shape("Xo", *rows)

    /** Parses a sprite drawn as text: each of [colors] stands for its place in them plus 1, anything else is clear. */
    private fun shape(
        colors: String,
        vararg rows: String,
    ): IntArray {
        require(rows.all { it.length == rows[0].length }) { "every row must be as wide as the first" }
        return rows
            .joinToString("")
            .map { colors.indexOf(it) + 1 }
            .toIntArray()
    }

    /**
     * The moon at [phase] (0 new, 0.5 full) as [MOON_SIZE] × [MOON_SIZE] pixels: 0 outside the disc, [UNLIT] or
     * [LIT]. The lit part grows from the right while waxing and shrinks to the left while waning, as seen from the
     * north; from the south ([southern]) it is the other way round.
     */
    fun moonPixels(
        phase: Float,
        southern: Boolean = false,
    ): IntArray {
        val r = MOON_RADIUS
        // Out to radius + ½, so the disc is round, not a diamond.
        val outer = (r + 0.5) * (r + 0.5)
        val waxing = phase.mod(1f) < 0.5f
        // Where the light ends, as a share of the half-width from the middle: 1 at the new moon, -1 at the full moon.
        // From the nearer new moon, so waning looks are exact mirrors of the waxing ones.
        val k = cos(2 * PI * if (waxing) phase.mod(1f) else 1 - phase.mod(1f))
        return IntArray(MOON_SIZE * MOON_SIZE) { i ->
            val dy = i / MOON_SIZE - r
            val column = i % MOON_SIZE - r
            val dx = if (southern) -column else column
            when {
                dx * dx + dy * dy > outer -> CLEAR
                waxing && dx > k * sqrt(outer - dy * dy) -> LIT
                !waxing && dx < -k * sqrt(outer - dy * dy) -> LIT
                else -> UNLIT
            }
        }
    }

    /**
     * A cloud's body and underside over [sky], the sky's colour at its row: a light tint by day, a faint one at night,
     * a warm one at dawn and dusk, grey when it is [overcast], dark grey when it is [dark] (an overcast half hour,
     * #101). Both are [textSafe].
     */
    fun cloudColors(
        sky: Color,
        time: SkyTime,
        overcast: Boolean,
        dark: Boolean = false,
    ): Pair<Color, Color> {
        val (tint, amount) =
            when {
                dark -> DARK_GREY to if (time == SkyTime.Night) DARK_NIGHT_TINT else DARK_TINT
                overcast -> GREY to if (time == SkyTime.Night) NIGHT_TINT else OVERCAST_TINT
                time == SkyTime.Night -> LIGHT to NIGHT_TINT
                time == SkyTime.Day -> LIGHT to DAY_TINT
                else -> WARM to TWILIGHT_TINT
            }
        return textSafe(mix(sky, tint, amount)) to textSafe(mix(sky, tint, amount * SHADE_SHARE))
    }

    /**
     * [color] darkened just enough that light text stays readable over it ([TEXT_SAFE_LUMINANCE]); unchanged if it
     * is dark enough already. It keeps its hue, so a cloud stays the sky's colour, only lighter.
     */
    fun textSafe(color: Color): Color = darkened(color, TEXT_SAFE_LUMINANCE)

    /**
     * [color] darkened just enough that it is no brighter than [sky], the sky's colour where it lies, or than
     * [textSafe] allows, whichever is brighter: a veil over the sky never makes text there harder to read.
     */
    fun notBrighter(
        color: Color,
        sky: Color,
    ): Color = darkened(color, max(sky.luminance(), TEXT_SAFE_LUMINANCE))

    private fun darkened(
        color: Color,
        luminance: Float,
    ): Color {
        if (color.luminance() <= luminance) return color
        var low = 0f
        var high = 1f
        repeat(SEARCH_STEPS) {
            val middle = (low + high) / 2
            if (scaled(color, middle).luminance() <= luminance) low = middle else high = middle
        }
        return scaled(color, low)
    }

    private fun scaled(
        color: Color,
        factor: Float,
    ) = Color(color.red * factor, color.green * factor, color.blue * factor)

    /** [a] with [amount] (0 to 1) of [b] mixed in. */
    fun mix(
        a: Color,
        b: Color,
        amount: Float,
    ): Color =
        Color(
            a.red + (b.red - a.red) * amount,
            a.green + (b.green - a.green) * amount,
            a.blue + (b.blue - a.blue) * amount,
        )

    private val LIGHT = Color(0xFFF2F0FF)
    private val WARM = Color(0xFFFFC4AE)
    private val GREY = Color(0xFF8A8A96)

    /** An overcast half hour (#101): more of a duller grey than overcast weather, so it looks heavier. */
    private val DARK_GREY = Color(0xFF6A6A78)
    private const val DARK_TINT = 0.55f
    private const val DARK_NIGHT_TINT = 0.3f
    private const val DAY_TINT = 0.35f
    private const val TWILIGHT_TINT = 0.3f
    private const val NIGHT_TINT = 0.2f
    private const val OVERCAST_TINT = 0.45f

    /** The underside has half the body's tint. */
    private const val SHADE_SHARE = 0.5f
    private const val SEARCH_STEPS = 16

    /** A shade of a sprite's colour, for its darker parts. */
    private const val DARKER = 0.35f

    /** How opaque the beam is per level of its fade: a faint veil, at most a quarter. */
    const val BEAM_ALPHA: Float = 0.08f

    /** A dim firefly is half way from the sky to its glow. */
    private const val DIM_GLOW = 0.5f

    private const val AURORA_CURTAINS = 2
    private const val AURORA_BASE = 0.5f
    private const val AURORA_STEP = 0.35f
    private const val AURORA_WAVE = 0.15f
    private const val AURORA_LENGTH = 0.45f
    private const val AURORA_DENSITY = 0.3f
    private const val AURORA_GREEN = 0.35f
    private const val AURORA_RAYS = 11
    private const val RAY_FLOOR = 0.4f

    private val FOG = Color(0xFFA0A0B0)
    private const val FOG_TINT = 0.4f
    private const val FOG_DENSITY = 0.75f
    private const val FOG_FLOOR = 0.45f
    private const val FOG_WAVES = 3
    private const val FOG_PATCH_WAVES = 7
    private const val FOG_EDGE_WAVES = 2
    private const val FOG_WANDER = 0.06

    /** The rainbow's arc: its radius a share of the width, but low enough to stay in the lower sky. */
    private const val RAINBOW_RADIUS = 0.7f
    private const val RAINBOW_MAX_RADIUS = 0.6f
    private const val RAINBOW_CENTRE = 0.3f
    private const val RAINBOW_BELOW = 7f
    private const val RAINBOW_TINT = 0.4f

    /** Each band of the rainbow is this many sky pixels wide. */
    private const val RAINBOW_BAND = 2
    private const val RAINBOW_DENSITY = 0.75f

    private val BAYER = Dither.bayerMatrix(4)
}

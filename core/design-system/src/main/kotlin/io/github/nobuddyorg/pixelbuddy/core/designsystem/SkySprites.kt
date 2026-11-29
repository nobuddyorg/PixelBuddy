package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * The looks of the moving sky's sprites (#81), drawn from code in whole sky pixels: no image files, and every design
 * is our own. A sprite that can pass behind text is never brighter than [TEXT_SAFE_LUMINANCE], so light text keeps
 * a contrast of 4.5:1 over it. Only the moon is brighter: it stays in the strip above home's header, where there is
 * no text.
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

    /** A cloud's pixels, row by row: [CLEAR], [BODY] or [SHADE]. */
    fun cloudPixels(sprite: SkySprite): IntArray =
        when (sprite) {
            SkySprite.LargeCloud -> LargeCloud
            SkySprite.MediumCloud -> MediumCloud
            SkySprite.SmallCloud -> SmallCloud
            else -> throw IllegalArgumentException("$sprite is no cloud")
        }

    /** Parses a cloud drawn as text: 'X' is its body, 'o' its shaded underside, '.' the sky behind it. */
    private fun cloud(vararg rows: String): IntArray {
        require(rows.all { it.length == rows[0].length }) { "every row must be as wide as the first" }
        return rows
            .joinToString("")
            .map {
                when (it) {
                    'X' -> BODY
                    'o' -> SHADE
                    else -> CLEAR
                }
            }.toIntArray()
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
     * a warm one at dawn and dusk, grey when it is [overcast]. Both are [textSafe].
     */
    fun cloudColors(
        sky: Color,
        time: SkyTime,
        overcast: Boolean,
    ): Pair<Color, Color> {
        val (tint, amount) =
            when {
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
    fun textSafe(color: Color): Color {
        if (color.luminance() <= TEXT_SAFE_LUMINANCE) return color
        var low = 0f
        var high = 1f
        repeat(SEARCH_STEPS) {
            val middle = (low + high) / 2
            if (scaled(color, middle).luminance() <= TEXT_SAFE_LUMINANCE) low = middle else high = middle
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
    private const val DAY_TINT = 0.35f
    private const val TWILIGHT_TINT = 0.3f
    private const val NIGHT_TINT = 0.2f
    private const val OVERCAST_TINT = 0.45f

    /** The underside has half the body's tint. */
    private const val SHADE_SHARE = 0.5f
    private const val SEARCH_STEPS = 16
}

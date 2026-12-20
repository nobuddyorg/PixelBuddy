package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max
import kotlin.math.roundToInt

// The worlds behind home (#303) as plain pixels, so what they show is tested without drawing.

/**
 * The space a world fills, in its own pixels: each is [SCALE] × [SCALE] sky pixels, so its palms, houses and ship are
 * big enough to see on a phone while the sky keeps its fine dithering.
 */
internal data class BackdropArea(
    val width: Int,
    val height: Int,
) {
    companion object {
        const val SCALE: Int = 2

        /** The area over [skyWidth] × [skyHeight] sky pixels: whole world pixels, the last ones cut off if need be. */
        fun of(
            skyWidth: Int,
            skyHeight: Int,
        ): BackdropArea =
            BackdropArea(
                maxOf(1, (skyWidth + SCALE - 1) / SCALE),
                maxOf(
                    1,
                    (skyHeight + SCALE - 1) / SCALE,
                ),
            )
    }
}

/** [width] × [height] ARGB pixels, row by row; 0 is clear. Compared by identity: each is made once per world. */
internal class Picture(
    val width: Int,
    val height: Int,
    val pixels: IntArray = IntArray(width * height),
) {
    operator fun get(
        x: Int,
        y: Int,
    ): Int = if (x in 0 until width && y in 0 until height) pixels[y * width + x] else 0

    /** Sets a pixel; one outside is left out, so shapes may reach over the edges. */
    operator fun set(
        x: Int,
        y: Int,
        argb: Int,
    ) {
        if (x in 0 until width && y in 0 until height) pixels[y * width + x] = argb
    }

    /** [other] with its top left corner at [x], [y]; its clear pixels leave these. */
    fun draw(
        other: Picture,
        x: Int,
        y: Int,
    ) {
        for (row in 0 until other.height) {
            for (column in 0 until other.width) {
                val argb = other.pixels[row * other.width + column]
                if (argb != 0) this[x + column, y + row] = argb
            }
        }
    }

    /** This picture the other way round, left to right. */
    fun mirrored(): Picture =
        Picture(width, height, IntArray(pixels.size) { i -> pixels[i - i % width + width - 1 - i % width] })

    /** The colours in it, clear left out. */
    val colors: Set<Int> get() = pixels.filter { it != 0 }.toSet()

    /** Its rows from [from] until [until], as a picture of their own. */
    fun rows(
        from: Int,
        until: Int,
    ): Picture = Picture(width, until - from, pixels.copyOfRange(from * width, until * width))

    /** This picture with a pixel of [color] round it where it meets clear: one wider each way. */
    fun outlined(color: Int): Picture {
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
}

/**
 * This picture cut down to its rows that have anything in them, and the first of those rows: for a layer drawn as high
 * as the area, so the layer starts where its drawing does. An empty picture is cut down to its last row.
 */
internal fun Picture.cropped(): Pair<Int, Picture> {
    val first = pixels.indexOfFirst { it != 0 }.let { if (it < 0) height - 1 else it / width }
    val last = pixels.indexOfLast { it != 0 }.let { if (it < 0) height - 1 else it / width }
    return first to Picture(width, last + 1 - first, pixels.copyOfRange(first * width, (last + 1) * width))
}

/**
 * A picture from [rows] of characters, each one a colour of [colors]; any other character is clear. All rows are as
 * wide as the first.
 */
internal fun picture(
    colors: Map<Char, Int>,
    vararg rows: String,
): Picture {
    require(rows.all { it.length == rows[0].length }) { "every row must be as wide as the first" }
    return Picture(rows[0].length, rows.size, rows.joinToString("").map { colors[it] ?: 0 }.toIntArray())
}

/**
 * A part of a world: [picture] across the width with its top on row [y]. While lively it drifts a pixel to the left
 * every [drift] steps (0: never) and comes round again. Only sky layers, such as clouds and stars, drift: the land
 * stands still.
 */
internal class BackdropLayer(
    val y: Int,
    val picture: Picture,
    val drift: Int = 0,
) {
    companion object {
        /** For [PlacedPicture.after]: under all the layers, right on the sky. */
        const val BEFORE_ALL: Int = -1
    }
}

/** A moving [picture] at [x], [y], drawn over the layer at index [after] and under the next. */
internal class PlacedPicture(
    val picture: Picture,
    val x: Int,
    val y: Int,
    val after: Int,
)

/** One step of a world: how far each layer drifted, and its moving pictures, back to front. */
internal class BackdropFrame(
    val shifts: IntArray,
    val pictures: List<PlacedPicture>,
)

/**
 * A world's rare surprise asked for at once (#332), as by the gesture "Show a surprise": its [index]th, played from
 * step [start] whatever the motion, besides the ones it plays on its own now and then while lively.
 */
internal data class BackdropSurprise(
    val index: Int,
    val start: Long,
)

/**
 * How many steps into its [index]th surprise [step] is, if that is the surprise asked for; -1 else. A world draws each
 * surprise from its age, whether asked for or come by itself.
 */
internal fun BackdropSurprise?.age(
    index: Int,
    step: Long,
): Long = if (this != null && this.index == index) step - start else -1L

/**
 * Where a world's landmark stands (#337), as shares of its area from its left and top edges: the ship, the mansion, the
 * palace. The world picker's cards show this part of the world, so they can be told apart at a glance.
 */
internal data class BackdropFocus(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    init {
        require(left in 0f..1f && right in 0f..1f && left < right) { "the focus must lie across the area" }
        require(top in 0f..1f && bottom in 0f..1f && top < bottom) { "the focus must lie down the area" }
    }

    companion object {
        /** The lower right, where the worlds keep their landmarks clear of home's app names. */
        val LowerRight: BackdropFocus = BackdropFocus(0.45f, 0.6f, 1f, 0.9f)
    }
}

/** The quiet bottom's share of the height that all worlds kept before they stood lower. */
private const val THICK_QUIET = 0.12f

/** A world drawn for an [area]: its layers once, back to front, and what moves per step. */
internal abstract class WorldArt(
    val area: BackdropArea,
) {
    abstract val layers: List<BackdropLayer>

    /**
     * How many rows lower a world stands over a quiet bottom of [share] of its height, at least [least] rows, than over
     * the thicker one of [THICK_QUIET] all worlds once kept: it moves down whole, none of it grown.
     */
    protected fun lowered(
        share: Float,
        least: Int,
    ): Int =
        max(
            0,
            max(least, (area.height * THICK_QUIET).roundToInt()) - max(least, (area.height * share).roundToInt()),
        )

    /** Where its landmark stands (#337), for the world picker's cards. */
    open val focus: BackdropFocus get() = BackdropFocus.LowerRight

    /**
     * How many surprises this world can play on demand on its area (#332), each by its index: the rare things it plays
     * now and then while lively, such as the pirate island's three-headed monkey. None by default.
     */
    open val surprises: Int get() = 0

    /** How many steps its [index]th surprise lasts. */
    open fun surpriseSteps(index: Int): Int = 0

    /**
     * The surprise that plays at [step]: the one asked for ([surprise]), else while [lively] the world's own, one every
     * [period] steps at a time in it of its own by the hash of [seed], its surprises taking turns; null while none does.
     * Each lasts its [surpriseSteps], so it is over before the next.
     */
    protected fun surpriseAt(
        step: Long,
        surprise: BackdropSurprise?,
        lively: Boolean,
        period: Long,
        seed: Long,
    ): BackdropSurprise? {
        if (surprise != null) return surprise
        if (!lively || surprises == 0) return null
        val cycle = step / period
        val index = (cycle % surprises).toInt()
        val length = surpriseSteps(index)
        val start = cycle * period + hash(max(1, (period - length).toInt()), cycle, seed)
        return if (step - start in 0 until length) BackdropSurprise(index, start) else null
    }

    /**
     * What moves at [step] with [motion]; [BackdropMotion.Still] is the one still picture. [surprise] is the one asked
     * for (#332) while it plays, null else: the world draws it whatever the motion, and none of its own meanwhile.
     */
    protected abstract fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture>

    /**
     * Makes ahead what the frames with [motion] need, off the main thread, so no frame has to: for a world that makes
     * its poses the first time they show. Its frames may be asked for from another thread afterwards.
     */
    open fun prepare(motion: BackdropMotion) {}

    /** The frame at [step] with [motion], and with [surprise] (#332) while it plays. */
    fun frame(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise? = null,
    ): BackdropFrame {
        val shifts =
            IntArray(layers.size) { index ->
                val drift = layers[index].drift
                if (motion != BackdropMotion.Lively || drift <= 0) {
                    0
                } else {
                    (area.width - (step / drift % area.width).toInt()) % area.width
                }
            }
        val playing =
            surprise?.takeIf { it.index in 0 until surprises && step - it.start in 0 until surpriseSteps(it.index) }
        return BackdropFrame(shifts, moving(step, motion, playing))
    }

    /** [frame] as one picture of the whole area: for the wallpaper and the tests. */
    fun compose(frame: BackdropFrame): Picture {
        val out = Picture(area.width, area.height)
        frame.pictures.filter { it.after == BackdropLayer.BEFORE_ALL }.forEach { out.draw(it.picture, it.x, it.y) }
        layers.forEachIndexed { index, layer ->
            val shift = frame.shifts[index]
            out.draw(layer.picture, shift, layer.y)
            if (shift != 0) out.draw(layer.picture, shift - area.width, layer.y)
            frame.pictures.filter { it.after == index }.forEach { out.draw(it.picture, it.x, it.y) }
        }
        return out
    }
}

/**
 * A world's colours from the sky's [stops], top to bottom: by day its own, at night darker, all of them a little
 * hazy with the horizon's colour, more so the farther they are, and never brighter than [SkySprites.textSafe]. Its
 * windows and lanterns are lit at night and in the warm light of dawn and dusk ([night]), not under a day's blue or
 * green horizon. With [dithering] its gradients are dithered bands like the sky's, else smooth.
 */
internal class BackdropTones(
    stops: List<Color>,
    val dithering: Boolean,
) {
    private val horizon = stops.last()

    /** How much daylight is on the world: 1 under a bright horizon, down to [MIN_LIGHT] at night. */
    val daylight: Float = (horizon.luminance() / DAY_LUMINANCE).coerceIn(MIN_LIGHT, 1f)

    /** The horizon is dark: night, not the warm light of dusk. */
    val dark: Boolean = horizon.luminance() < NIGHT_LUMINANCE

    /** The horizon is warm: the light of dawn or dusk. */
    val warm: Boolean = horizon.red > horizon.blue + WARM

    val night: Boolean = dark || warm

    /** [argb] as the world's light and the haze [haze] (0 near, 1 lost in the horizon) make it. */
    fun scenery(
        argb: Long,
        haze: Float = NEAR,
    ): Int {
        val base = Color(argb)
        val light = daylight * BRIGHTNESS
        val lit = Color(base.red * light, base.green * light, base.blue * light)
        return SkySprites.textSafe(SkySprites.mix(lit, horizon, haze)).toArgb()
    }

    /** A light of its own, as bright as text allows: a window or a lantern; [scenery] of [unlit] by day. */
    fun lamp(
        argb: Long,
        unlit: Long,
    ): Int = if (night) SkySprites.textSafe(Color(argb)).toArgb() else scenery(unlit)

    private val skyStops = stops.map { it.toArgb() }.toIntArray()

    /**
     * A light's glow over the sky [at] (0 at the top of the screen, 1 at the bottom): [amount] of the light [argb] over
     * the sky's own colour there (0: just the sky), as bright as text allows. For a halo round a moon: it lightens the
     * sky it lies on, whatever its colours.
     */
    fun glow(
        argb: Long,
        at: Float,
        amount: Float,
    ): Int {
        val sky = Color(Dither.interpolate(skyStops, at))
        return SkySprites.textSafe(SkySprites.mix(sky, Color(argb), amount)).toArgb()
    }

    companion object {
        /** A horizon this bright is full day. */
        const val DAY_LUMINANCE: Float = 0.3f
        const val MIN_LIGHT: Float = 0.35f

        /** A horizon this dark is night: the "Night" gradient's is a little brighter than a day's sky at the top. */
        const val NIGHT_LUMINANCE: Float = 0.13f

        /** This much more red than blue on the horizon is the warm light of dawn or dusk. */
        const val WARM: Float = 0.2f

        /** The worlds are a little darker than their colours, as they lie behind home's text. */
        const val BRIGHTNESS: Float = 0.8f

        const val NEAR: Float = 0.08f
        const val MIDDLE: Float = 0.2f
        const val FAR: Float = 0.35f
    }
}

/** The 4 × 4 ordered dithering's thresholds, 0 to 1, as the sky has them. */
private val BAYER = Dither.bayerMatrix(4)

/**
 * Fills column [x] of this picture from row [top] to [bottom] (exclusive) with a gradient from [from] to [to]: two
 * colours dithered against each other where [dithering], else mixed row by row.
 */
internal fun Picture.gradient(
    x: Int,
    top: Int,
    bottom: Int,
    from: Int,
    to: Int,
    dithering: Boolean,
) {
    val rows = bottom - top
    if (rows <= 0) return
    for (y in top until bottom) {
        val t = if (rows == 1) 0f else (y - top).toFloat() / (rows - 1)
        this[x, y] =
            if (dithering) {
                val threshold = (BAYER[y and 3][x and 3] + 0.5f) / BAYER_CELLS
                if (t > threshold) to else from
            } else {
                Dither.interpolate(intArrayOf(from, to), t)
            }
    }
}

private const val BAYER_CELLS = 16f

/** A number from 0 until [bound] for [values]: the same every time, so a world looks the same every day. */
internal fun hash(
    bound: Int,
    vararg values: Long,
): Int {
    var h = 1125899906842597L
    values.forEach { h = 31 * h + it }
    h = h xor (h ushr 33)
    h *= -49064778989728563L
    h = h xor (h ushr 33)
    return ((h ushr 1) % bound).toInt()
}

/** Each world's art for an area and a sky. */
internal object BackdropWorlds {
    /**
     * The smallest area a world is drawn for as it is (#337). Its rows (the quiet bottom, the ground, the first row it
     * may use just below the middle) are laid out in whole pixels with a least size each; below this they no longer
     * fit and a world's drawing would reach past its own rows. A smaller area, such as a swatch of a few dp, gets the
     * world drawn a whole number of times bigger and shrunk to it: the same picture in fewer pixels, standing still.
     */
    const val MIN_WIDTH: Int = 8
    const val MIN_HEIGHT: Int = 12

    fun art(
        world: BackdropWorld,
        area: BackdropArea,
        tones: BackdropTones,
    ): WorldArt {
        if (area.width >= MIN_WIDTH && area.height >= MIN_HEIGHT) return drawn(world, area, tones)
        val times = maxOf(ceilDiv(MIN_WIDTH, area.width), ceilDiv(MIN_HEIGHT, area.height))
        return ShrunkWorld(area, drawn(world, BackdropArea(area.width * times, area.height * times), tones), times)
    }

    private fun ceilDiv(
        a: Int,
        b: Int,
    ): Int = (a + b - 1) / b

    /** [world] drawn as it is on [area], for an area of at least [MIN_WIDTH] × [MIN_HEIGHT]. */
    internal fun drawn(
        world: BackdropWorld,
        area: BackdropArea,
        tones: BackdropTones,
    ): WorldArt =
        when (world) {
            BackdropWorld.PirateIsland -> PirateIsland(area, tones)
            BackdropWorld.TentacleCartoon -> TentacleCartoon(area, tones)
            BackdropWorld.NoirCity -> NoirCity(area, tones)
            BackdropWorld.HauntedMansion -> HauntedMansion(area, tones)
            BackdropWorld.Forest -> Forest(area, tones)
            BackdropWorld.Mine -> Mine(area, tones)
            BackdropWorld.LavaCastle -> LavaCastle(area, tones)
            BackdropWorld.SunkenCity -> SunkenCity(area, tones)
            BackdropWorld.Desert -> Desert(area, tones)
            BackdropWorld.SynthwaveHighway -> SynthwaveHighway(area, tones)
            BackdropWorld.Space -> Space(area, tones)
            BackdropWorld.ArabianNights -> ArabianNights(area, tones)
            BackdropWorld.MushroomLand -> MushroomLand(area, tones)
        }
}

/**
 * A world on an area too small for it (#337): [big], drawn [times] as big, shrunk to [area], each pixel the one in the
 * middle of its square in the big picture. Its still picture only: no motion and no surprise at this size.
 */
internal class ShrunkWorld(
    area: BackdropArea,
    big: WorldArt,
    times: Int,
) : WorldArt(area) {
    override val focus: BackdropFocus = big.focus

    override val layers: List<BackdropLayer> =
        run {
            val still = big.compose(big.frame(0, BackdropMotion.Still))
            val small = Picture(area.width, area.height)
            for (y in 0 until area.height) {
                for (x in 0 until area.width) small[x, y] = still[x * times + times / 2, y * times + times / 2]
            }
            listOf(BackdropLayer(0, small))
        }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> = emptyList()
}

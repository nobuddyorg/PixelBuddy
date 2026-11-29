package io.github.nobuddyorg.pixelbuddy.core.designsystem

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What the moving sky can show (#81). */
internal enum class SkyElement { Clouds, Stars, Moon, ShootingStar, Satellite }

/** A sprite of the moving sky (#81), [width] × [height] sky pixels; [SkySprites] has their looks. */
internal enum class SkySprite(
    val width: Int,
    val height: Int,
) {
    Star(1, 1),
    Moon(SkySprites.MOON_SIZE, SkySprites.MOON_SIZE),
    LargeCloud(24, 8),
    MediumCloud(15, 5),
    SmallCloud(9, 3),
    ShootingStar(1, 1),
    Satellite(1, 1),
}

/**
 * The sky in sky pixels: [width] × [height], of which the [top] rows are kept free (the status bar). The moon stays
 * in the [moonBand] rows below them, where home has no text, and within the [visibleWidth] columns that are wholly
 * on the screen: the last of [width] can be cut off at the right edge.
 */
internal data class SkyArea(
    val width: Int,
    val height: Int,
    val top: Int = 0,
    val moonBand: Int = SkySprites.MOON_SIZE,
    val visibleWidth: Int = width,
)

/**
 * A [sprite] with its top left corner at [x], [y] (sky pixels). What [level] means depends on the sprite: a star is
 * dim (0), bright (1) or sparkling (2); the moon has one of [SkySprites.MOON_LOOKS] looks of its phase; a cloud is
 * drawn mirrored at 1; a shooting star's head is 0, its tail fades from 1 to [SkyMotion.TAIL].
 */
internal data class PlacedSprite(
    val sprite: SkySprite,
    val x: Int,
    val y: Int,
    val level: Int = 0,
)

/** The sprites of one step, back to front. */
internal data class SkyFrame(
    val sprites: List<PlacedSprite>,
)

/**
 * Which sprites the moving sky (#81) draws, and where, at a step: pure, so it is tested without drawing. Everything
 * moves in whole sky pixels; the stars always stand in the same places, the [SkyScene.seed] decides where clouds
 * start and when rare things pass. Nothing is drawn above [SkyArea.top].
 */
internal object SkyMotion {
    /** What [scene] shows: the night sky only when the weather is clear enough, its rare passers-by only if lively. */
    fun elements(scene: SkyScene): Set<SkyElement> =
        buildSet {
            if (scene.clouds) add(SkyElement.Clouds)
            val clear = scene.nightSky && !scene.overcast
            // At dawn and dusk a few dim stars, but no moon.
            if (clear && scene.time != SkyTime.Day) add(SkyElement.Stars)
            if (clear && scene.time == SkyTime.Night) {
                add(SkyElement.Moon)
                if (scene.lively) {
                    add(SkyElement.ShootingStar)
                    add(SkyElement.Satellite)
                }
            }
        }

    /**
     * The sprites of [scene] at [step] in [area]. A [still] sky (animations off, battery saver) has only the moon and
     * stars that don't twinkle, the same at every step.
     */
    fun frame(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        still: Boolean = false,
    ): SkyFrame {
        val shown = elements(scene)
        val sprites = ArrayList<PlacedSprite>(MAX_SPRITES)
        if (SkyElement.Stars in shown) stars(scene, step, area, still, sprites)
        if (SkyElement.Moon in shown) sprites += moon(scene, area)
        if (!still) {
            if (SkyElement.Satellite in shown) satellite(scene, step, area, sprites)
            if (SkyElement.ShootingStar in shown) shootingStar(scene, step, area, sprites)
            if (SkyElement.Clouds in shown) clouds(scene, step, area, sprites)
        }
        return SkyFrame(sprites)
    }

    private fun stars(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        still: Boolean,
        out: MutableList<PlacedSprite>,
    ) {
        val rows = (area.height * STAR_BAND).toInt() - area.top
        if (rows <= 0) return
        val twilight = scene.time != SkyTime.Night
        var count = if (scene.lively) LIVELY_STARS else CALM_STARS
        if (scene.weather == SkyWeather.PartlyCloudy) count /= 2
        if (twilight) count = min(count, TWILIGHT_STARS)
        for (i in 0 until count) {
            // Not from the seed: the same stars every night.
            val x = positive(hash(STAR_SEED, 1, i)) % area.width
            val y = area.top + positive(hash(STAR_SEED, 2, i)) % rows
            val level = if (still || twilight) 0 else twinkle(i, step, scene.lively)
            out += PlacedSprite(SkySprite.Star, x, y, level)
        }
    }

    /** Star [i] at [step]: bright for a few steps of its own period, a sparkle for every [SPARKLER_EVERY]th. */
    private fun twinkle(
        i: Int,
        step: Long,
        lively: Boolean,
    ): Int {
        val period = MIN_TWINKLE + positive(hash(STAR_SEED, 3, i)) % (MAX_TWINKLE - MIN_TWINKLE + 1)
        val offset = positive(hash(STAR_SEED, 4, i)) % period
        val bright = if (lively) LIVELY_BRIGHT else CALM_BRIGHT
        return when {
            (step + offset) % period >= bright -> 0
            i % SPARKLER_EVERY == 0 -> 2
            else -> 1
        }
    }

    private fun moon(
        scene: SkyScene,
        area: SkyArea,
    ): PlacedSprite {
        val size = SkySprite.Moon.width
        // Never into a cut off column, so the moon's lit edge always shows.
        val x = ((area.width * MOON_X).roundToInt() - size / 2).coerceIn(0, max(0, area.visibleWidth - size))
        val y = area.top + max(0, (area.moonBand - size) / 2)
        val look = (scene.moonPhase * SkySprites.MOON_LOOKS).roundToInt().mod(SkySprites.MOON_LOOKS)
        return PlacedSprite(SkySprite.Moon, x, y, look)
    }

    private fun clouds(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
    ) {
        val count =
            min(
                MAX_CLOUDS,
                (if (scene.lively) LIVELY_CLOUDS else CALM_CLOUDS) +
                    when {
                        scene.overcast -> 2
                        scene.weather == SkyWeather.PartlyCloudy -> 1
                        else -> 0
                    },
            )
        val bottom = (area.height * CLOUD_BAND).toInt()
        // The far, small ones first: the near ones pass in front of them.
        for (sprite in FAR_TO_NEAR) {
            for (i in 0 until count) {
                if (CLOUDS[i] != sprite) continue
                val rows = bottom - area.top - sprite.height
                val y = area.top + if (rows > 0) positive(hash(scene.seed, 5, i)) % rows else 0
                // In from the left, out on the right, and round again.
                val span = area.width + sprite.width
                val start = positive(hash(scene.seed, 6, i)) % span
                val x = ((start + step / stepsPerPixel(sprite)) % span).toInt() - sprite.width
                out += PlacedSprite(sprite, x, y, level = hash(scene.seed, 7, i) and 1)
            }
        }
    }

    /** Clouds drift a pixel every few steps; the bigger ones are nearer, so they drift faster. */
    internal fun stepsPerPixel(cloud: SkySprite): Int =
        when (cloud) {
            SkySprite.LargeCloud -> 3
            SkySprite.MediumCloud -> 5
            else -> 8
        }

    /** Now and then in a window of steps, a blinking pixel crosses the sky slowly from the left. */
    private fun satellite(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
    ) {
        val crossing = area.width * SATELLITE_STEPS_PER_PIXEL
        val window = max(SATELLITE_WINDOW, crossing + SATELLITE_WINDOW / 10)
        val k = (step / window).toInt()
        if (positive(hash(scene.seed, 8, k)) % SATELLITE_CHANCE != 0) return
        val t = step % window - positive(hash(scene.seed, 9, k)) % (window - crossing)
        if (t !in 0 until crossing || t % SATELLITE_BLINK >= SATELLITE_ON) return
        val rows = (area.height * SATELLITE_BAND).toInt() - area.top
        val y = area.top + if (rows > 0) positive(hash(scene.seed, 10, k)) % rows else 0
        out += PlacedSprite(SkySprite.Satellite, (t / SATELLITE_STEPS_PER_PIXEL).toInt(), y)
    }

    /** At most one per window of [SHOOTING_WINDOW] steps: a head and a fading tail, gone after [SHOOTING_STEPS]. */
    private fun shootingStar(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
    ) {
        val k = (step / SHOOTING_WINDOW).toInt()
        if (hash(scene.seed, 11, k) and 1 != 0) return
        val t =
            (
                step % SHOOTING_WINDOW - positive(
                    hash(scene.seed, 12, k),
                ) % (SHOOTING_WINDOW - SHOOTING_STEPS)
            ).toInt()
        if (t !in 0 until SHOOTING_STEPS) return
        // Two pixels across for one down, from the upper sky.
        val length = SHOOTING_SPEED * (SHOOTING_STEPS - 1)
        val rows = (area.height * SHOOTING_BAND).toInt() - area.top - length / 2
        val y0 = area.top + if (rows > 0) positive(hash(scene.seed, 13, k)) % rows else 0
        val columns = area.width - length
        val x0 = if (columns > 0) positive(hash(scene.seed, 14, k)) % columns else 0
        val rightwards = hash(scene.seed, 15, k) and 1 == 0
        val head = SHOOTING_SPEED * t
        for (i in 0..TAIL) {
            val along = head - i
            if (along < 0) break
            val x = if (rightwards) x0 + along else x0 + length - along
            out += PlacedSprite(SkySprite.ShootingStar, x, y0 + along / 2, level = i)
        }
    }

    /** A small integer mix (lowbias32): the same numbers for the same input, without [kotlin.random.Random]. */
    internal fun hash(
        seed: Int,
        salt: Int,
        index: Int,
    ): Int {
        var h = seed * -0x61C88647 + salt * 0x632BE5AB + index * 0x2C1B3C6D
        h = (h xor (h ushr 16)) * 0x7FEB352D
        h = (h xor (h ushr 15)) * -0x7B935975
        return h xor (h ushr 16)
    }

    private fun positive(hash: Int): Int = hash ushr 1

    /** The fading pixels behind a shooting star's head. */
    const val TAIL: Int = 4

    /** Steps from one possible shooting star to the next: 2 minutes at the normal speed. */
    const val SHOOTING_WINDOW: Int = 960

    /** How long a shooting star takes, 1.5 s at the normal speed. */
    const val SHOOTING_STEPS: Int = 12

    private const val SHOOTING_SPEED = 3
    private const val SHOOTING_BAND = 0.4f

    private const val SATELLITE_WINDOW = 2400
    private const val SATELLITE_CHANCE = 3
    private const val SATELLITE_STEPS_PER_PIXEL = 3
    private const val SATELLITE_BLINK = 6
    private const val SATELLITE_ON = 4
    private const val SATELLITE_BAND = 0.3f

    /** The stars' places; a constant, so they are the same every night. */
    private const val STAR_SEED = 0x5EED
    private const val CALM_STARS = 24
    private const val LIVELY_STARS = 40
    private const val TWILIGHT_STARS = 6
    private const val STAR_BAND = 0.5f

    /** A star twinkles once in 16 to 40 steps, for 4 steps (8 if lively), so it changes at most every 4 steps. */
    private const val MIN_TWINKLE = 16
    private const val MAX_TWINKLE = 40
    private const val CALM_BRIGHT = 4
    private const val LIVELY_BRIGHT = 8
    private const val SPARKLER_EVERY = 6

    /** The moon's middle, as a fraction of the width. */
    private const val MOON_X = 0.78f

    private const val CALM_CLOUDS = 2
    private const val LIVELY_CLOUDS = 3
    private const val MAX_CLOUDS = 5
    private const val CLOUD_BAND = 0.35f

    /** The clouds by number: one of each size first. */
    private val CLOUDS =
        arrayOf(
            SkySprite.LargeCloud,
            SkySprite.MediumCloud,
            SkySprite.SmallCloud,
            SkySprite.MediumCloud,
            SkySprite.SmallCloud,
        )
    private val FAR_TO_NEAR = arrayOf(SkySprite.SmallCloud, SkySprite.MediumCloud, SkySprite.LargeCloud)
    private const val MAX_SPRITES = LIVELY_STARS + MAX_CLOUDS + TAIL + 3
}

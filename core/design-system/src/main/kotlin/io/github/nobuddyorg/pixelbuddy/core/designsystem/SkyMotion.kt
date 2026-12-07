package io.github.nobuddyorg.pixelbuddy.core.designsystem

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What the moving sky can show (#81). */
internal enum class SkyElement {
    Clouds,
    Stars,
    Moon,
    ShootingStar,
    Satellite,
    Aurora,
    Birds,
    PasserBy,
    Ufo,
    Rain,
    Snow,
    Lightning,
    Rainbow,
    Fog,
    Leaves,
    Snowflakes,
    Fireflies,

    /** A dark cloud while a time limit is near (#101), rain or snow under it as the weather has it; never lightning. */
    StormCloud,
}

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
    Bird(3, 2),
    Balloon(7, 9),
    Blimp(14, 5),
    PaperPlane(5, 3),
    Ufo(9, 4),
    Beam(7, 8),
    Raindrop(1, 2),
    Snowflake(1, 1),
    Leaf(3, 2),
    Firefly(1, 1),
    StormCloud(24, 8),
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
 * dim (0), bright (1) or sparkling (2); the moon has one of [SkySprites.MOON_LOOKS] looks of its phase; a cloud, the
 * blimp and the paper plane are drawn mirrored at 1; a shooting star's head is 0, its tail fades from 1 to
 * [SkyMotion.TAIL]; a bird's wings are up (0) or down (1); the saucer's lights take turns (0, 1); its beam fades from
 * 1 to [SkyMotion.BEAM_LEVELS]; a leaf tumbles (bit 0) and is orange or brown (bit 1); a firefly glows dim (1) or
 * bright (2).
 */
internal data class PlacedSprite(
    val sprite: SkySprite,
    val x: Int,
    val y: Int,
    val level: Int = 0,
)

/**
 * The sprites of one step, back to front. Behind them a lightning [flash] lights the upper sky and the [aurora]
 * shimmers; in front of them lie the [fog] and the [rainbow].
 */
internal data class SkyFrame(
    val sprites: List<PlacedSprite>,
    /** How far the aurora's bands moved to the right, in sky pixels; null without an aurora. */
    val aurora: Int? = null,
    /** How far the fog moved to the right, in sky pixels; null without fog. */
    val fog: Int? = null,
    /** How far the rainbow has faded in: 0 is gone, [SkyMotion.RAINBOW_LEVELS] is all there. */
    val rainbow: Int = 0,
    /** A lightning flash lights the upper sky behind the sprites. */
    val flash: Boolean = false,
)

/**
 * The saucer at a step: its top left corner at [x], [y], its [lights] and its [beam] (0: none). Once tapped it is
 * [zipping] away.
 */
internal data class Saucer(
    val x: Int,
    val y: Int,
    val lights: Int,
    val beam: Int,
    val zipping: Boolean,
)

/**
 * Which sprites the moving sky (#81) draws, and where, at a step: pure, so it is tested without drawing. Everything
 * moves in whole sky pixels; the stars always stand in the same places, the [SkyScene.seed] decides where clouds
 * start and when rare things pass. Nothing is drawn above [SkyArea.top].
 */
internal object SkyMotion {
    /**
     * What [scene] shows: the night sky only when the weather is clear enough; its rare passers-by, the birds, the
     * saucer, the weather and the seasons only if lively, each with its own group. The day on the sky (#101) is
     * feedback, so its clouds, its storm and the stars of a calm evening show even with their groups turned off.
     */
    fun elements(scene: SkyScene): Set<SkyElement> =
        buildSet {
            val habit = scene.habit
            if ((scene.clouds || habit != null) && cloudCount(scene) > 0) add(SkyElement.Clouds)
            if (habit?.storm == true) add(SkyElement.StormCloud)
            val clear = scene.nightSky && !scene.overcast
            // At dawn and dusk a few dim stars, but no moon.
            if ((scene.nightSky || habit?.starry == true) && scene.starsCanShow) add(SkyElement.Stars)
            if (clear && scene.time == SkyTime.Night) {
                add(SkyElement.Moon)
                if (scene.lively) {
                    add(SkyElement.ShootingStar)
                    add(SkyElement.Satellite)
                    if (auroraNight(scene)) add(SkyElement.Aurora)
                }
            }
            if (!scene.lively) return@buildSet
            val dry = !scene.precipitation
            if (scene.birds && dry && scene.time != SkyTime.Night) {
                add(SkyElement.Birds)
                if (scene.time == SkyTime.Day) add(SkyElement.PasserBy)
            }
            if (scene.ufo && dry && scene.time == SkyTime.Night) add(SkyElement.Ufo)
            if (scene.weatherEffects) addWeather(scene)
            if (scene.seasons) addSeason(scene, dry)
        }

    /** Only from a fresh report: the real weather, no guesses. */
    private fun MutableSet<SkyElement>.addWeather(scene: SkyScene) {
        when (scene.weather) {
            SkyWeather.Rain, SkyWeather.Showers -> {
                add(SkyElement.Rain)
            }

            SkyWeather.Thunder -> {
                add(SkyElement.Rain)
                add(SkyElement.Lightning)
            }

            SkyWeather.Snow -> {
                add(SkyElement.Snow)
            }

            SkyWeather.Fog -> {
                add(SkyElement.Fog)
            }

            else -> {}
        }
        // A rainbow needs the sun and rain: sun and showers, or the sun just after the rain.
        val afterRain = scene.rainJustStopped && scene.weather in AFTER_RAIN
        if (scene.time == SkyTime.Day && (scene.weather == SkyWeather.Showers || afterRain)) add(SkyElement.Rainbow)
    }

    private fun MutableSet<SkyElement>.addSeason(
        scene: SkyScene,
        dry: Boolean,
    ) {
        when (scene.season) {
            SkySeason.Autumn -> {
                if (dry && scene.time != SkyTime.Night) add(SkyElement.Leaves)
            }

            // The real weather wins: snowflakes of the season only while the sky knows none.
            SkySeason.Winter -> {
                if (scene.weather == null) add(SkyElement.Snowflakes)
            }

            SkySeason.Summer -> {
                if (dry && scene.time in EVENING) add(SkyElement.Fireflies)
            }

            SkySeason.Spring -> {}
        }
    }

    /** An aurora shows on a third of the winter nights, and now and then on others. */
    internal fun auroraNight(scene: SkyScene): Boolean =
        positive(hash(scene.seed, AURORA_SALT, 0)) % (if (scene.season == SkySeason.Winter) 3 else 20) == 0

    /**
     * The sprites of [scene] at [step] in [area]. A [still] sky (animations off, battery saver, or a [SkyScene.still]
     * scene) has only the moon and stars that don't twinkle, the same at every step; with the day on it (#101) also
     * its clouds and its storm, standing where they are wholly in the sky. The saucer zips away from [ufoZip], the step
     * it was tapped at; the rainbow fades in or out [rainbowSince] its weather came or went.
     */
    fun frame(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        still: Boolean = false,
        ufoZip: Long = NO_ZIP,
        rainbowSince: Long = LONG_AGO,
    ): SkyFrame {
        val shown = elements(scene)
        val sprites = ArrayList<PlacedSprite>(MAX_SPRITES)
        if (SkyElement.Stars in shown) stars(scene, step, area, still, sprites)
        if (SkyElement.Moon in shown) sprites += moon(scene, area)
        if (still) {
            // The day's clouds tell how it went (#101), so they stay in a still sky; without it, #81 has none there.
            if (scene.habit != null) {
                if (SkyElement.Clouds in shown) clouds(scene, 0, area, sprites, still = true)
                if (SkyElement.StormCloud in shown) storm(scene, 0, area, sprites, still = true)
            }
            return SkyFrame(sprites)
        }
        if (SkyElement.Satellite in shown) satellite(scene, step, area, sprites)
        if (SkyElement.ShootingStar in shown) shootingStar(scene, step, area, sprites)
        if (SkyElement.Clouds in shown) clouds(scene, step, area, sprites)
        if (SkyElement.StormCloud in shown) storm(scene, step, area, sprites)
        if (SkyElement.Birds in shown) birds(scene, step, area, sprites)
        if (SkyElement.PasserBy in shown) passerBy(scene, step, area, sprites)
        if (SkyElement.Ufo in shown) {
            saucer(scene, step, area, ufoZip)?.takeIf { inside(it.x, SkySprite.Ufo, area) }?.let { ufo ->
                if (ufo.beam > 0) {
                    val x = ufo.x + (SkySprite.Ufo.width - SkySprite.Beam.width) / 2
                    sprites += PlacedSprite(SkySprite.Beam, x, ufo.y + SkySprite.Ufo.height, ufo.beam)
                }
                sprites += PlacedSprite(SkySprite.Ufo, ufo.x, ufo.y, ufo.lights)
            }
        }
        if (SkyElement.Rain in shown) rain(step, area, sprites)
        if (SkyElement.Snow in shown) snow(step, area, WEATHER_FLAKES, WEATHER_SNOW_STEPS, sprites)
        if (SkyElement.Snowflakes in shown) snow(step, area, SEASON_FLAKES, SEASON_SNOW_STEPS, sprites)
        if (SkyElement.Leaves in shown) leaves(scene, step, area, sprites)
        if (SkyElement.Fireflies in shown) fireflies(scene, step, area, sprites)
        return SkyFrame(
            sprites = sprites,
            aurora = if (SkyElement.Aurora in shown) (step / AURORA_STEPS_PER_PIXEL % area.width).toInt() else null,
            fog = if (SkyElement.Fog in shown) (step / FOG_STEPS_PER_PIXEL % area.width).toInt() else null,
            rainbow = rainbowLevel(SkyElement.Rainbow in shown, rainbowSince, step),
            flash = SkyElement.Lightning in shown && flash(scene, step),
        )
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
        val habit = scene.habit
        // A calm evening brings out all the stars, twinkling; after a busy one only a few dim ones show (#101).
        val dim = habit != null && !habit.starry
        var count =
            when {
                habit == null -> if (scene.lively) LIVELY_STARS else CALM_STARS
                habit.starry -> LIVELY_STARS
                else -> DIM_STARS
            }
        if (scene.weather == SkyWeather.PartlyCloudy) count /= 2
        if (twilight) count = min(count, TWILIGHT_STARS)
        for (i in 0 until count) {
            // Not from the seed: the same stars every night.
            val x = positive(hash(STAR_SEED, 1, i)) % area.width
            val y = area.top + positive(hash(STAR_SEED, 2, i)) % rows
            val level = if (still || twilight || dim) 0 else twinkle(i, step, scene.lively || habit != null)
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
        // Low in its strip, nearer home's clock than the status bar.
        val y = area.top + max(0, (area.moonBand - size) * MOON_DOWN / MOON_DOWN_OF)
        val look = (scene.moonPhase * SkySprites.MOON_LOOKS).roundToInt().mod(SkySprites.MOON_LOOKS)
        return PlacedSprite(SkySprite.Moon, x, y, look)
    }

    /**
     * How many clouds [scene] has: 2, or 3 if lively, or with the day on the sky (#101) from none for a calm half hour
     * up to 5 for a busy one; fresh weather adds 1 (partly cloudy, sun and showers) or 2 (overcast), at most 5. Without
     * the moving sky's own clouds, the day's alone.
     */
    internal fun cloudCount(scene: SkyScene): Int {
        val habit = scene.habit
        val base = if (habit != null) HABIT_CLOUDS[habit.clouds.coerceIn(0, HABIT_CLOUDS.lastIndex)] else 0
        if (!scene.clouds) return base
        val weather =
            when {
                scene.overcast -> 2
                scene.weather == SkyWeather.PartlyCloudy || scene.weather == SkyWeather.Showers -> 1
                else -> 0
            }
        val own =
            if (habit != null) {
                base
            } else if (scene.lively) {
                LIVELY_CLOUDS
            } else {
                CALM_CLOUDS
            }
        return min(MAX_CLOUDS, own + weather)
    }

    /**
     * How grey the clouds are: 0 light, 1 grey (overcast weather, or a cloudy half hour, #101), 2 dark grey (an
     * overcast half hour). Overcast weather is grey at least.
     */
    internal fun cloudShade(scene: SkyScene): Int {
        val clouds = scene.habit?.clouds ?: 0
        return when {
            clouds >= HABIT_DARK -> 2
            scene.overcast || clouds >= HABIT_GREY -> 1
            else -> 0
        }
    }

    /** In a [still] sky the clouds stand wholly in it, so the day they tell of (#101) shows in full. */
    private fun clouds(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
        still: Boolean = false,
    ) {
        val count = cloudCount(scene)
        val bottom = (area.height * CLOUD_BAND).toInt()
        // The far, small ones first: the near ones pass in front of them.
        for (sprite in FAR_TO_NEAR) {
            for (i in 0 until count) {
                if (CLOUDS[i] != sprite) continue
                val rows = bottom - area.top - sprite.height
                val y = area.top + if (rows > 0) positive(hash(scene.seed, 5, i)) % rows else 0
                // In from the left, out on the right, and round again.
                val span = area.width + sprite.width
                val start = positive(hash(scene.seed, 6, i))
                val x =
                    if (still) {
                        start % max(1, area.visibleWidth - sprite.width + 1)
                    } else {
                        ((start % span + step / stepsPerPixel(sprite)) % span).toInt() - sprite.width
                    }
                out += PlacedSprite(sprite, x, y, level = hash(scene.seed, 7, i) and 1)
            }
        }
    }

    /**
     * The storm cloud while a time limit is near (#101): one dark cloud below the moon's strip, drifting a pixel every
     * [STORM_STEPS_PER_PIXEL] steps like the far clouds. Under it falls what the weather on home says ([StormFall]): a
     * few short streaks of rain, slow snowflakes, or nothing while it is dry or there is no weather. No lightning, no
     * flash: it is a calm hint, not a warning. In a [still] sky it stands wholly in it, what falls where it starts.
     */
    private fun storm(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
        still: Boolean = false,
    ) {
        val cloud = SkySprite.StormCloud
        val y =
            row(hash(scene.seed, 90, 0), area.top + area.moonBand, (area.height * STORM_BAND).toInt() - cloud.height)
        val span = area.width + cloud.width
        val start = positive(hash(scene.seed, 91, 0))
        val x =
            if (still) {
                start % max(1, area.visibleWidth - cloud.width + 1)
            } else {
                ((start % span + step / STORM_STEPS_PER_PIXEL) % span).toInt() - cloud.width
            }
        out += PlacedSprite(cloud, x, y)
        val falls = stormFall(scene)
        if (falls == StormFall.Nothing) return
        for (i in 0 until STORM_DROPS) {
            val column = x + STORM_EDGE + positive(hash(PARTICLE_SEED, 92, i)) % (cloud.width - 2 * STORM_EDGE)
            val phase = positive(hash(PARTICLE_SEED, 93, i)) % STORM_FALL
            if (falls == StormFall.Snow) {
                // A pixel every few steps, swaying a pixel to the side and back like the other snow.
                val fall = if (still) phase else ((step / STORM_SNOW_STEPS + phase) % STORM_FALL).toInt()
                val sway = if (still) 0 else ((step / SNOW_SWAY + i) % 2).toInt()
                out += PlacedSprite(SkySprite.Snowflake, column + sway, y + cloud.height + 1 + fall)
            } else {
                val fall = if (still) phase else ((step + phase) % STORM_FALL).toInt()
                out += PlacedSprite(SkySprite.Raindrop, column, y + cloud.height + 1 + fall)
            }
        }
    }

    /** What falls from the storm cloud: what the weather on home says falls, else nothing. */
    internal fun stormFall(scene: SkyScene): StormFall =
        when (scene.weather) {
            SkyWeather.Rain, SkyWeather.Showers, SkyWeather.Thunder -> StormFall.Rain
            SkyWeather.Snow -> StormFall.Snow
            else -> StormFall.Nothing
        }

    /**
     * Clouds drift a pixel every few steps; the bigger ones are nearer, so they drift faster. Of the passers-by the
     * balloon is the slowest, the paper plane the fastest.
     */
    internal fun stepsPerPixel(sprite: SkySprite): Int =
        when (sprite) {
            SkySprite.LargeCloud -> 3
            SkySprite.MediumCloud -> 5
            SkySprite.Balloon -> 6
            SkySprite.Blimp -> 4
            SkySprite.PaperPlane -> 2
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

    /**
     * Now and then in a window of steps, a flock of 3 to 5 birds flies across, a pixel a step, flapping its wings
     * every 2 steps: the leader in front, the others behind it, above and below.
     */
    private fun birds(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
    ) {
        val bird = SkySprite.Bird
        val crossing = area.width + bird.width + FLOCK_RANKS * FLOCK_GAP
        val window = max(BIRD_WINDOW, crossing + BIRD_WINDOW / 10)
        val k = (step / window).toInt()
        if (hash(scene.seed, 20, k) and 1 != 0) return
        val t = step % window - positive(hash(scene.seed, 21, k)) % (window - crossing)
        if (t !in 0 until crossing) return
        val count = MIN_FLOCK + positive(hash(scene.seed, 22, k)) % (MAX_FLOCK - MIN_FLOCK + 1)
        val leftwards = hash(scene.seed, 23, k) and 1 != 0
        val y0 = row(hash(scene.seed, 24, k), area.top + FLOCK_RANKS * 2, (area.height * BIRD_BAND).toInt() - 6)
        for (i in 0 until count) {
            val rank = (i + 1) / 2
            val along = t.toInt() - bird.width - rank * FLOCK_GAP
            val x = if (leftwards) area.width - bird.width - along else along
            val y = y0 + rank * 2 * (if (i % 2 == 1) -1 else 1)
            if (inside(x, bird, area)) out += PlacedSprite(bird, x, y, level = ((t / 2 + i) % 2).toInt())
        }
    }

    /**
     * Now and then by day, at most one at a time: a hot-air balloon drifting and bobbing, a blimp, or a paper plane
     * gliding with little dips.
     */
    private fun passerBy(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
    ) {
        // The window fits the slowest of them, so one is gone before the next can come.
        val slowest = PASSERS_BY.maxOf { (area.width + it.width) * stepsPerPixel(it) }
        val window = max(PASSER_WINDOW, slowest + PASSER_WINDOW / 10)
        val k = (step / window).toInt()
        if (hash(scene.seed, 30, k) and 1 != 0) return
        val sprite = PASSERS_BY[positive(hash(scene.seed, 31, k)) % PASSERS_BY.size]
        val perPixel = stepsPerPixel(sprite)
        val crossing = (area.width + sprite.width) * perPixel
        val t = step % window - positive(hash(scene.seed, 32, k)) % (window - crossing)
        if (t !in 0 until crossing) return
        val leftwards = hash(scene.seed, 33, k) and 1 != 0
        val along = (t / perPixel).toInt() - sprite.width
        val x = if (leftwards) area.width - sprite.width - along else along
        val top = max(area.top + 1, (area.height * PASSER_TOP).toInt())
        val y0 = row(hash(scene.seed, 34, k), top, (area.height * PASSER_BAND).toInt() - sprite.height - 1)
        val dip =
            when (sprite) {
                SkySprite.Balloon -> (t / BALLOON_BOB % 2).toInt()
                SkySprite.PaperPlane -> (t / PLANE_DIP % 2).toInt()
                else -> 0
            }
        if (inside(x, sprite, area)) out += PlacedSprite(sprite, x, y0 + dip, level = if (leftwards) 1 else 0)
    }

    /**
     * The saucer at [step], or null while none is there: rarely at night it glides across, a pixel every 2 steps,
     * bobbing, its lights taking turns; once on its way it hovers and a faint beam fades in and out below it. Tapped
     * at [zip], it zips away up and on until it is out of the sky.
     */
    internal fun saucer(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        zip: Long = NO_ZIP,
    ): Saucer? {
        val ufo = SkySprite.Ufo
        val crossing = (area.width + ufo.width) * UFO_STEPS_PER_PIXEL + HOVER_STEPS
        val window = max(UFO_WINDOW, crossing + UFO_WINDOW / 10)
        val k = (step / window).toInt()
        if (positive(hash(scene.seed, 40, k)) % UFO_CHANCE != 0) return null
        val start = k.toLong() * window + positive(hash(scene.seed, 41, k)) % (window - crossing)
        val zipping = zip in start..step
        // Zipping, it goes on from where it was tapped.
        val t = (if (zipping) zip else step) - start
        if (t !in 0 until crossing) return null
        val hoverAt =
            (area.width / 4 + positive(hash(scene.seed, 42, k)) % max(1, area.width / 2) + ufo.width) *
                UFO_STEPS_PER_PIXEL
        val moved =
            when {
                t < hoverAt -> t
                t < hoverAt + HOVER_STEPS -> hoverAt.toLong()
                else -> t - HOVER_STEPS
            }
        val along = (moved / UFO_STEPS_PER_PIXEL).toInt() - ufo.width
        val leftwards = hash(scene.seed, 43, k) and 1 != 0
        // Below the moon's strip, with room for the beam.
        val bottom = (area.height * UFO_BAND).toInt() - ufo.height - SkySprite.Beam.height - 1
        var x = if (leftwards) area.width - ufo.width - along else along
        var y = row(hash(scene.seed, 44, k), area.top + area.moonBand, bottom) + (t / UFO_BOB % 2).toInt()
        val lights = (step / UFO_BLINK % 2).toInt()
        if (!zipping) {
            val hovering = (t - hoverAt).toInt()
            val beam = if (hovering in 0 until HOVER_STEPS) beamLevel(hovering) else 0
            return Saucer(x, y, lights, beam, zipping = false)
        }
        val away = (step - zip).toInt()
        x += away * if (leftwards) -ZIP_ACROSS else ZIP_ACROSS
        y -= away * ZIP_UP
        // Gone through the top or a side, never above the free rows.
        if (y < area.top || x >= area.width || x + ufo.width <= 0) return null
        return Saucer(x, y, lights, beam = 0, zipping = true)
    }

    /** The beam fades in over [BEAM_LEVELS] times 2 steps, stays, and fades out the same way: it never flickers. */
    private fun beamLevel(hovering: Int): Int =
        minOf(BEAM_LEVELS, hovering / 2 + 1, (HOVER_STEPS - 1 - hovering) / 2 + 1)

    /** Slanted drops, 2 pixels a step, over the whole sky; each lap of a drop starts in another column. */
    private fun rain(
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
    ) {
        val rows = area.height - area.top
        if (rows <= 0) return
        for (i in 0 until RAIN_DROPS) {
            val fall = positive(hash(PARTICLE_SEED, 60, i)) + RAIN_SPEED * step
            val lap = (fall / rows).toInt()
            val down = (fall % rows).toInt()
            val x = (positive(hash(lap, 61, i)) % area.width + down / RAIN_SLANT) % area.width
            out += PlacedSprite(SkySprite.Raindrop, x, area.top + down)
        }
    }

    /** [count] flakes falling a pixel every [stepsPerPixel] steps, swaying a pixel to the side and back. */
    private fun snow(
        step: Long,
        area: SkyArea,
        count: Int,
        stepsPerPixel: Int,
        out: MutableList<PlacedSprite>,
    ) {
        val rows = area.height - area.top
        if (rows <= 0) return
        for (i in 0 until count) {
            val fall = positive(hash(PARTICLE_SEED, 62, i)) + step / stepsPerPixel
            val lap = (fall / rows).toInt()
            val sway = ((step / SNOW_SWAY + i) % 2).toInt()
            val x = (positive(hash(lap, 63, i)) % area.width + sway) % area.width
            out += PlacedSprite(SkySprite.Snowflake, x, area.top + (fall % rows).toInt())
        }
    }

    /** A few leaves falling a pixel every 2 steps, zig-zagging and tumbling as they go. */
    private fun leaves(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
    ) {
        val leaf = SkySprite.Leaf
        val rows = area.height - area.top
        if (rows <= 0) return
        val count = MIN_LEAVES + positive(hash(scene.seed, 64, 0)) % (MAX_LEAVES - MIN_LEAVES + 1)
        for (i in 0 until count) {
            val fall = positive(hash(PARTICLE_SEED, 65, i)) + step / LEAF_STEPS
            val lap = (fall / rows).toInt()
            val zig = triangle(step / LEAF_ZIG + i * 3, LEAF_SWAY)
            val x = positive(hash(lap, 66, i)) % max(1, area.width - leaf.width - LEAF_SWAY) + zig
            val tumble = (step / LEAF_TUMBLE + i) % 2
            out += PlacedSprite(leaf, x, area.top + (fall % rows).toInt(), level = (tumble + 2 * (i % 2)).toInt())
        }
    }

    /** Fireflies in the lower half, wandering a little, each glowing up and down again now and then. */
    private fun fireflies(
        scene: SkyScene,
        step: Long,
        area: SkyArea,
        out: MutableList<PlacedSprite>,
    ) {
        val count = MIN_FIREFLIES + positive(hash(scene.seed, 70, 0)) % (MAX_FIREFLIES - MIN_FIREFLIES + 1)
        val top = max(area.top, area.height / 2)
        val rows = (area.height * FIREFLY_BAND).toInt() - top - FIREFLY_WANDER
        for (i in 0 until count) {
            val period = MIN_GLOW_PERIOD + positive(hash(scene.seed, 71, i)) % (MAX_GLOW_PERIOD - MIN_GLOW_PERIOD + 1)
            val glow = ((step + positive(hash(scene.seed, 72, i))) % period).toInt()
            // Dim, bright for twice as long, dim, then dark.
            val level =
                when (glow / GLOW_STEPS) {
                    0, 3 -> 1
                    1, 2 -> 2
                    else -> continue
                }
            val x0 = positive(hash(scene.seed, 73, i)) % max(1, area.width - FIREFLY_WANDER)
            val y0 = top + if (rows > 0) positive(hash(scene.seed, 74, i)) % rows else 0
            val x = x0 + triangle(step / FIREFLY_DRIFT + i * 5, FIREFLY_WANDER)
            val y = y0 + triangle(step / (FIREFLY_DRIFT + 8) + i * 3, FIREFLY_WANDER)
            out += PlacedSprite(SkySprite.Firefly, x, y, level)
        }
    }

    /**
     * Whether lightning lights the sky at [step]: at most once in a window of [FLASH_WINDOW] steps, for
     * [FLASH_STEPS], early in the window, so two flashes are at least 64 steps (8 s) apart. Far below the 3 flashes a
     * second that can be harmful.
     */
    private fun flash(
        scene: SkyScene,
        step: Long,
    ): Boolean {
        val k = (step / FLASH_WINDOW).toInt()
        if (hash(scene.seed, 80, k) and 1 != 0) return false
        return step % FLASH_WINDOW - positive(hash(scene.seed, 81, k)) % FLASH_LATEST in 0 until FLASH_STEPS
    }

    /**
     * How far the rainbow has faded in at [step], 0 to [RAINBOW_LEVELS]: in [since] its weather came while it lasts
     * ([on]), out since it went.
     */
    fun rainbowLevel(
        on: Boolean,
        since: Long,
        step: Long,
    ): Int {
        val passed = min(RAINBOW_FADE.toLong(), max(0, step - since)).toInt()
        return (if (on) passed else RAINBOW_FADE - passed) * RAINBOW_LEVELS / RAINBOW_FADE
    }

    /**
     * The new start of the rainbow's fade when its weather comes or goes at [step], after it last turned at [since]:
     * a fade not yet done turns back from where it is, without a jump.
     */
    fun rainbowTurn(
        since: Long,
        step: Long,
    ): Long = step - (RAINBOW_FADE - min(RAINBOW_FADE.toLong(), max(0, step - since)))

    /** Whether a [sprite] at column [x] shows at least in part: it comes in from beyond an edge. */
    private fun inside(
        x: Int,
        sprite: SkySprite,
        area: SkyArea,
    ) = x + sprite.width > 0 && x < area.width

    /** A row from [hash] in [first] until [last], or [first] if there is no room. */
    private fun row(
        hash: Int,
        first: Int,
        last: Int,
    ): Int = first + if (last > first) positive(hash) % (last - first) else 0

    /** 0 up to [amplitude] and back down, a step for each [n]. */
    private fun triangle(
        n: Long,
        amplitude: Int,
    ): Int {
        val p = (n % (2 * amplitude)).toInt()
        return if (p <= amplitude) p else 2 * amplitude - p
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

    /** No tap on the saucer yet. */
    const val NO_ZIP: Long = -1

    /** The rainbow's weather came or went long ago: all there, or all gone. */
    const val LONG_AGO: Long = Long.MIN_VALUE / 4

    /** The rainbow fades in and out over [RAINBOW_FADE] steps (5 s), in [RAINBOW_LEVELS] steps of brightness. */
    const val RAINBOW_FADE: Int = 40
    const val RAINBOW_LEVELS: Int = 8

    /** The saucer's beam fades through these levels. */
    const val BEAM_LEVELS: Int = 3

    /** Lightning: windows of 12 s at the normal speed, a flash of 2 steps in the first 32 steps of some. */
    const val FLASH_WINDOW: Int = 96
    const val FLASH_STEPS: Int = 2
    private const val FLASH_LATEST = 32

    /** How many drops and flakes: few, as each is drawn on its own. */
    const val RAIN_DROPS: Int = 24
    const val WEATHER_FLAKES: Int = 20
    const val SEASON_FLAKES: Int = 12
    private const val RAIN_SPEED = 2
    private const val RAIN_SLANT = 4
    private const val WEATHER_SNOW_STEPS = 2
    private const val SEASON_SNOW_STEPS = 3
    private const val SNOW_SWAY = 12

    /** The particles' places; a constant, the season and weather are what changes. */
    private const val PARTICLE_SEED = 0x5A1E

    private const val MIN_LEAVES = 3
    private const val MAX_LEAVES = 5
    private const val LEAF_STEPS = 2
    private const val LEAF_ZIG = 6
    private const val LEAF_SWAY = 3
    private const val LEAF_TUMBLE = 6

    private const val MIN_FIREFLIES = 6
    private const val MAX_FIREFLIES = 10
    private const val MIN_GLOW_PERIOD = 40
    private const val MAX_GLOW_PERIOD = 80
    private const val GLOW_STEPS = 4
    private const val FIREFLY_DRIFT = 16
    private const val FIREFLY_WANDER = 2
    private const val FIREFLY_BAND = 0.95f

    /** A flock now and then: windows of 3 minutes at the normal speed, half of them with one. */
    private const val BIRD_WINDOW = 1440
    private const val MIN_FLOCK = 3
    private const val MAX_FLOCK = 5
    private const val FLOCK_RANKS = 2
    private const val FLOCK_GAP = 4
    private const val BIRD_BAND = 0.4f

    /** A passer-by now and then: windows of 7.5 minutes at the normal speed, half of them with one. */
    private const val PASSER_WINDOW = 3600
    private const val PASSER_TOP = 0.15f
    private const val PASSER_BAND = 0.45f
    private const val BALLOON_BOB = 16
    private const val PLANE_DIP = 24
    private val PASSERS_BY = arrayOf(SkySprite.Balloon, SkySprite.Blimp, SkySprite.PaperPlane)

    /** The saucer: windows of 15 minutes at the normal speed, a third of them with one. */
    private const val UFO_WINDOW = 7200
    private const val UFO_CHANCE = 3
    private const val UFO_STEPS_PER_PIXEL = 2
    private const val UFO_BOB = 12
    private const val UFO_BLINK = 4
    private const val UFO_BAND = 0.3f
    private const val HOVER_STEPS = 36

    /** Tapped, it zips away: 4 pixels across and 2 up a step. */
    const val ZIP_ACROSS: Int = 4
    const val ZIP_UP: Int = 2

    private const val AURORA_SALT = 50
    private const val AURORA_STEPS_PER_PIXEL = 16
    private const val FOG_STEPS_PER_PIXEL = 8

    private val AFTER_RAIN = setOf(SkyWeather.Clear, SkyWeather.PartlyCloudy)
    private val EVENING = setOf(SkyTime.Dusk, SkyTime.Night)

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

    /** After a busy evening only a few dim stars (#101). */
    private const val DIM_STARS = 8
    private const val STAR_BAND = 0.5f

    /** A star twinkles once in 16 to 40 steps, for 4 steps (8 if lively), so it changes at most every 4 steps. */
    private const val MIN_TWINKLE = 16
    private const val MAX_TWINKLE = 40
    private const val CALM_BRIGHT = 4
    private const val LIVELY_BRIGHT = 8
    private const val SPARKLER_EVERY = 6

    /** The moon's middle, as a fraction of the width. */
    private const val MOON_X = 0.84f

    /** How far down its strip the moon is: 3/4 of the room the strip leaves it. */
    private const val MOON_DOWN = 3
    private const val MOON_DOWN_OF = 4

    private const val CALM_CLOUDS = 2
    private const val LIVELY_CLOUDS = 3
    private const val MAX_CLOUDS = 5
    private const val CLOUD_BAND = 0.35f

    /** The day's clouds (#101) by how busy the half hour was: clear, a few, cloudy, overcast. */
    private val HABIT_CLOUDS = intArrayOf(0, 2, 3, MAX_CLOUDS)
    private const val HABIT_GREY = 2
    private const val HABIT_DARK = 3

    /**
     * The storm cloud (#101): in the upper 30 %, a pixel every 8 steps; 6 drops or flakes falling 10 pixels and round
     * again, the flakes a pixel every 3 steps.
     */
    private const val STORM_BAND = 0.3f
    private const val STORM_STEPS_PER_PIXEL = 8
    private const val STORM_DROPS = 6
    private const val STORM_FALL = 10
    private const val STORM_EDGE = 2
    private const val STORM_SNOW_STEPS = 3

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
    private const val MAX_SPRITES =
        LIVELY_STARS + MAX_CLOUDS + TAIL + MAX_FLOCK + RAIN_DROPS + WEATHER_FLAKES + MAX_LEAVES + MAX_FIREFLIES + 6 +
            1 + STORM_DROPS
}

/** What falls from the storm cloud (#101), as the weather on home has it. */
internal enum class StormFall { Nothing, Rain, Snow }

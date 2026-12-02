package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

/**
 * What the moving sky on home shows (#81): the time of day, the moon, the weather and the user's choices. The app
 * builds it from the settings, the sun, the moon and the weather; it changes a few times a day at most, so nothing
 * that changes per step belongs in here.
 */
@Immutable
data class SkyScene(
    /** From the real sun, also over a fixed gradient: stars at night over the dark top of the "Dusk" sky. */
    val time: SkyTime = SkyTime.Night,
    /** 0 is the new moon, 0.25 the first quarter, 0.5 the full moon, 0.75 the last quarter. */
    val moonPhase: Float = 0.5f,
    /** South of the equator the moon's lit side is the other one. */
    val southern: Boolean = false,
    /** From a fresh weather report; null with the weather off or too old. */
    val weather: SkyWeather? = null,
    /** From the date and the hemisphere: leaves in autumn, snowflakes in winter, fireflies in summer. */
    val season: SkySeason = SkySeason.Summer,
    /**
     * Lively instead of calm: more clouds, livelier stars, shooting stars and a satellite; only lively, the groups
     * [birds], [ufo], [weatherEffects] and [seasons] show.
     */
    val lively: Boolean = false,
    /** Half the speed: a step every [SLOW_STEP_MILLIS] instead of every [STEP_MILLIS]. */
    val slow: Boolean = false,
    val clouds: Boolean = true,
    /** The moon and the stars; while [lively], also shooting stars, a satellite and now and then an aurora. */
    val nightSky: Boolean = true,
    /** A flock of birds now and then, and by day a rare balloon, blimp or paper plane. */
    val birds: Boolean = true,
    /** A rare saucer at night, which zips away when it is tapped. */
    val ufo: Boolean = true,
    /** Rain, snow, lightning, fog and a rainbow from the [weather]. */
    val weatherEffects: Boolean = true,
    /** Leaves, snowflakes or fireflies of the [season]. */
    val seasons: Boolean = true,
    /** The rain of the last report stopped less than an hour ago: by day a rainbow shows. */
    val rainJustStopped: Boolean = false,
    /** Where clouds start and when rare things pass; the app takes the day, so each day looks a little different. */
    val seed: Int = 0,
    /**
     * The day on the sky (#101): it decides the clouds, the stars and a storm cloud; null while the sky doesn't react
     * to the day, which leaves it as it was.
     */
    val habit: SkyHabit? = null,
    /**
     * Only the calm world's layer, without the moving sky (#81 off): one still picture of the [habit], no frame loop,
     * no moon.
     */
    val still: Boolean = false,
) {
    /** How long one step of the sky takes: whole sky pixels a few times a second, like an old game. */
    val stepMillis: Long get() = if (slow) SLOW_STEP_MILLIS else STEP_MILLIS

    /** Clouds, fog or precipitation cover the stars and the moon; sun and showers don't. */
    internal val overcast: Boolean
        get() = weather != null && weather !in OPEN_SKY

    /**
     * Whether stars can show at all: not by day, and not under [overcast] weather. "Your day" asks this too, so it
     * only says the stars are out where the sky draws them (#101).
     */
    val starsCanShow: Boolean
        get() = time != SkyTime.Day && !overcast

    /** Rain, showers, a thunderstorm or snow: no birds or passers-by, no leaves or fireflies. */
    internal val precipitation: Boolean
        get() = weather in PRECIPITATION

    companion object {
        const val STEP_MILLIS: Long = 125
        const val SLOW_STEP_MILLIS: Long = 250

        /**
         * The moon's [phase] (0 to 1) as the sky draws it: one of its looks through the month. A scene built a few
         * minutes later is then the same scene, so it doesn't build the theme and the sky's pictures anew (#164).
         */
        fun moonPhaseOf(phase: Double): Float =
            (phase * SkySprites.MOON_LOOKS).roundToInt().mod(SkySprites.MOON_LOOKS) / SkySprites.MOON_LOOKS.toFloat()

        private val OPEN_SKY = setOf(SkyWeather.Clear, SkyWeather.PartlyCloudy, SkyWeather.Showers)
        private val PRECIPITATION = setOf(SkyWeather.Rain, SkyWeather.Showers, SkyWeather.Thunder, SkyWeather.Snow)
    }
}

/**
 * What the day looks like on the sky (#101): [clouds] from 0 (clear) to 3 (overcast), a [storm] cloud while a time
 * limit is near, a [starry] night after a calm evening. It changes every few minutes at most, never per step.
 */
@Immutable
data class SkyHabit(
    val clouds: Int = 0,
    val storm: Boolean = false,
    val starry: Boolean = false,
)

/** The time of day for the moving sky (#81): what shows changes with it. */
enum class SkyTime { Night, Dawn, Day, Dusk }

/** The weather for the moving sky (#81), from the weather on home. */
enum class SkyWeather {
    Clear,
    PartlyCloudy,
    Cloudy,
    Fog,
    Rain,

    /** Sun and showers by day: rain falls, and a rainbow shows. */
    Showers,
    Snow,
    Thunder,
}

/** The season for the moving sky (#81). */
enum class SkySeason {
    Spring,
    Summer,
    Autumn,
    Winter,
    ;

    companion object {
        /**
         * The meteorological season of [month] (1 to 12): winter is December to February, and so on. South of the
         * equator ([southern]) it is the other way round.
         */
        fun of(
            month: Int,
            southern: Boolean,
        ): SkySeason {
            require(month in 1..12) { "month must be 1 to 12, was $month" }
            val north =
                when (month) {
                    12, 1, 2 -> Winter
                    in 3..5 -> Spring
                    in 6..8 -> Summer
                    else -> Autumn
                }
            return if (southern) entries[(north.ordinal + 2) % entries.size] else north
        }
    }
}

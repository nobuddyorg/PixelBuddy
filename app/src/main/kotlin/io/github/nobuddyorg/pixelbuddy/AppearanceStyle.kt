package io.github.nobuddyorg.pixelbuddy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppFont
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundPicture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundSource
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockStyle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Corners
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySpeed
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SkySteps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SymbolStyle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import io.github.nobuddyorg.pixelbuddy.core.data.sky.MoonPhase
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyLocation
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.ClockFace
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkySeason
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyWeather
import io.github.nobuddyorg.pixelbuddy.core.weather.Freshness
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherCondition
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherReport
import io.github.nobuddyorg.pixelbuddy.feature.settings.backdropScene
import io.github.nobuddyorg.pixelbuddy.feature.settings.rememberToday
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The design-system style for the user's [Appearance] settings; [phase] replaces the sky while it follows the sun,
 * [movingSky] is what moves over it on home (#81), and the world over it (#303), with the world of the day [today]'s
 * (#329), moves with it while the pixel world is on ([worldOn]). The text size and colours are the exact ones where
 * set (#110); the whole background shows at its chosen strength (#346).
 */
internal fun Appearance.toStyle(
    phase: SkyPhase? = null,
    movingSky: SkyScene? = null,
    picture: ImageBitmap? = null,
    worldOn: Boolean = false,
    today: LocalDate? = null,
): PixelBuddyStyle {
    val home = look
    return PixelBuddyStyle(
        accent = Color(accent.argb),
        scanlines = scanlines,
        sky = (phase?.stops(darkNights) ?: sky.stops.toList()).map { Color(it) },
        dithering = dithering,
        pixelFont = font == AppFont.Pixel,
        clockFace = clockStyle.face,
        smoothSymbols = symbols == SymbolStyle.Smooth,
        roundCorners = corners == Corners.Round,
        textScale = home.textScale,
        text = Color(home.textArgb),
        textMuted = Color(home.secondaryArgb),
        clock = Color(home.clockArgb),
        movingSky = movingSky,
        backdrop = backdropScene(worldOn, today),
        background =
            when (background.source) {
                BackgroundSource.Sky -> null

                BackgroundSource.Picture -> picture?.let { BackgroundLook(it, background.retro, background.dim / 100f) }

                // The window shows it behind home (#266): only the dimming is drawn.
                BackgroundSource.PhoneWallpaper -> BackgroundLook(null, retro = false, dim = background.dim / 100f)
            },
        backgroundStrength = backgroundShare,
    )
}

/**
 * What the moving sky shows (#81) at [now] in [place]; null while it is off. The time of day comes from the real sun
 * ([phase], one of all eight), also over a fixed gradient: with the sun 4° up it is day, so no stars show in a sunlit
 * sky. The weather only comes from a fresh [report] (the sky asks for none of its own); the [earlier] report tells
 * whether the rain just stopped, for a rainbow. The day is the seed, so each day's clouds start in other places.
 */
internal fun MovingSkySettings.scene(
    phase: SkyPhase,
    place: GeoPoint,
    now: Instant,
    zone: ZoneId,
    report: WeatherReport?,
    earlier: WeatherReport? = null,
): SkyScene? {
    if (mode == MovingSkyMode.Off) return null
    val southern = place.latitude < 0
    val day = now.atZone(zone).toLocalDate()
    return SkyScene(
        time =
            when (phase) {
                SkyPhase.Night -> SkyTime.Night

                SkyPhase.EarlyDawn, SkyPhase.Dawn -> SkyTime.Dawn

                // The sun is 4° to 10° up: daylight, and in the far north in winter it climbs no higher.
                SkyPhase.Morning, SkyPhase.Day, SkyPhase.Evening -> SkyTime.Day

                SkyPhase.Dusk, SkyPhase.LateDusk -> SkyTime.Dusk
            },
        moonPhase = SkyScene.moonPhaseOf(MoonPhase.at(now)),
        southern = southern,
        weather = report?.takeIf { Freshness.of(it, now) == Freshness.Fresh }?.skyWeather(),
        season = SkySeason.of(day.monthValue, southern),
        lively = mode == MovingSkyMode.Lively,
        slow = speed == MovingSkySpeed.Slow,
        clouds = clouds,
        nightSky = nightSky,
        birds = birds,
        ufo = ufo,
        weatherEffects = weatherEffects,
        seasons = seasons,
        rainJustStopped = rainJustStopped(earlier, report, now),
        seed = day.toEpochDay().toInt(),
    )
}

/**
 * The layer over the sky on home (#81, #101), or null. Nothing while the pixel world is off; the moving sky's scene
 * while that is on; with only "Reacts to your day" on, a still scene for the day on the sky: the time of day and the
 * day's seed, but no clouds, night sky or weather of its own, and no frame loop.
 */
internal fun skyScene(
    appearance: Appearance,
    world: WorldSettings,
    phase: SkyPhase,
    place: GeoPoint,
    now: Instant,
    zone: ZoneId,
    report: WeatherReport?,
    earlier: WeatherReport? = null,
): SkyScene? =
    when {
        !world.enabled -> {
            null
        }

        appearance.movingSky.mode != MovingSkyMode.Off -> {
            appearance.movingSky.scene(phase, place, now, zone, report, earlier)
        }

        world.habits -> {
            MovingSkySettings(MovingSkyMode.Calm)
                .scene(phase, place, now, zone, report = null)
                ?.copy(clouds = false, nightSky = false, still = true)
        }

        else -> {
            null
        }
    }

/** The report's weather as the moving sky knows it: light rain showers by day are sun and showers, for a rainbow. */
internal fun WeatherReport.skyWeather(): SkyWeather =
    when (condition) {
        WeatherCondition.ClearDay, WeatherCondition.ClearNight -> SkyWeather.Clear
        WeatherCondition.PartlyCloudy -> SkyWeather.PartlyCloudy
        WeatherCondition.Cloudy -> SkyWeather.Cloudy
        WeatherCondition.Fog -> SkyWeather.Fog
        WeatherCondition.Rain -> if (isDay && weatherCode in SHOWERS) SkyWeather.Showers else SkyWeather.Rain
        WeatherCondition.Snow -> SkyWeather.Snow
        WeatherCondition.Thunder -> SkyWeather.Thunder
    }

/**
 * Whether the rain of the [earlier] report stopped by the [current] one, fetched less than an hour before [now]: it
 * rained, showered or thundered, now it is clear or partly cloudy, and both reports are fresh.
 */
internal fun rainJustStopped(
    earlier: WeatherReport?,
    current: WeatherReport?,
    now: Instant,
): Boolean {
    if (earlier == null || current == null) return false
    if (Freshness.of(earlier, now) != Freshness.Fresh || Freshness.of(current, now) != Freshness.Fresh) return false
    if (Duration.between(current.fetchedAt, now) > AFTER_RAIN) return false
    return earlier.skyWeather() in RAIN && current.skyWeather() in DRY
}

/** WMO: slight and moderate rain showers; violent ones are no weather for a rainbow. */
private val SHOWERS = 80..81
private val RAIN = setOf(SkyWeather.Rain, SkyWeather.Showers, SkyWeather.Thunder)
private val DRY = setOf(SkyWeather.Clear, SkyWeather.PartlyCloudy)
private val AFTER_RAIN = Duration.ofHours(1)

/**
 * [PixelBuddyTheme] with the stored appearance, so every change applies at once. Until the settings are read only
 * the plain background shows, so the default look never flashes up. A sky that follows the sun (#28) and the moving
 * sky (#81) take their place from the weather (its [weatherReport] for an approximate location); the moving sky also
 * its weather, while that is on, and whether the rain just stopped, from the [earlierReport] before it. That one
 * lives as long as the app's process, so a recreated activity and the settings know it too. The pixel world (#101)
 * gates the moving sky, and with only "Reacts to your day" on gives the still scene of [skyScene]; until it is read
 * there is no scene, so a moving sky it switched off never shows for a moment. With none of them on, none of this
 * runs. With the world of the day (#329), the world over the sky is today's by the [clock], the next from midnight.
 */
@Composable
internal fun StoredAppearanceTheme(
    settings: SettingsRepository,
    weatherReport: StateFlow<WeatherReport?> = MutableStateFlow(null),
    earlierReport: StateFlow<WeatherReport?> = MutableStateFlow(null),
    backgrounds: BackgroundStore? = null,
    clock: Clock? = null,
    content: @Composable (Appearance) -> Unit,
) {
    val appearance by settings.appearance.collectAsStateWithLifecycle(initialValue = null)
    val world by settings.world.collectAsStateWithLifecycle(initialValue = null)
    val current = appearance
    if (current == null) {
        Box(Modifier.fillMaxSize().background(PixelBuddyColors.Navy))
        return
    }
    val picture = rememberBackground(current.background, backgrounds)
    // Something lies over the sky: the moving sky, or only the day on it (#101).
    val layer = world?.let { it.enabled && (current.movingSky.mode != MovingSkyMode.Off || it.habits) } == true
    // Until the pixel world is read, the world over the sky (#303) holds still.
    val worldOn = world?.enabled == true
    // Only with the world of the day does anything wait for midnight.
    val today = if (current.backdropOfTheDay) rememberToday(clock) else null
    val style =
        if (current.skyFollowsSun || layer) {
            val weather by settings.weather.collectAsStateWithLifecycle(initialValue = WeatherSettings())
            val report by weatherReport.collectAsStateWithLifecycle()
            val before by earlierReport.collectAsStateWithLifecycle()
            val zone = ZoneId.systemDefault()
            val near = weatherPlace(weather, report)
            val place = remember(near, zone) { SkyLocation.resolve(near, zone, Instant.now()) }
            // The moving sky needs all eight phases, so its stars go once the sun is 4° up; a gradient of four steps
            // still shows only four looks.
            val fourSteps = current.skySteps == SkySteps.Four
            val now = rememberSkyNow(place, fourSteps = !layer && (!current.skyFollowsSun || fourSteps))
            val forecast = report.takeIf { weather.enabled }
            val earlier = before.takeIf { weather.enabled }
            val scene =
                remember(current.movingSky, world, now, place, zone, forecast, earlier) {
                    world?.let { skyScene(current, it, now.phase, place, now.time, zone, forecast, earlier) }
                }
            val gradient = if (fourSteps) now.phase.main else now.phase
            current.toStyle(gradient.takeIf { current.skyFollowsSun }, scene, picture, worldOn, today)
        } else {
            current.toStyle(picture = picture, worldOn = worldOn, today = today)
        }
    PixelBuddyTheme(style) { content(current) }
}

/**
 * The user's own [picture] for this window from [backgrounds], rendered off the main thread; null without one. One
 * rendered before shows at once, so home doesn't flash the sky when it comes back.
 */
@Composable
private fun rememberBackground(
    picture: BackgroundPicture,
    backgrounds: BackgroundStore?,
): ImageBitmap? {
    if (backgrounds == null || picture.source != BackgroundSource.Picture) return null
    val window = LocalWindowInfo.current.containerSize
    val ready = remember(picture, window) { backgrounds.rendered(picture, window.width, window.height) }
    val image by produceState(ready?.asImageBitmap(), picture, window) {
        // Also when the picture changes: the state keeps the one before until this sets the new one.
        value =
            (ready ?: withContext(Dispatchers.Default) { backgrounds.render(picture, window.width, window.height) })
                ?.asImageBitmap()
    }
    return image
}

/** The weather's place for the sun: the chosen city, or where the last approximate-location weather was for. */
internal fun weatherPlace(
    weather: WeatherSettings,
    report: WeatherReport?,
): GeoPoint? =
    when {
        weather.approximateLocation -> report?.coordinates?.let { GeoPoint(it.latitude, it.longitude) }
        else -> weather.place?.let { GeoPoint(it.latitude, it.longitude) }
    }

/** The sky's [phase] and the [time] it was checked. */
private data class SkyNow(
    val phase: SkyPhase,
    val time: Instant,
)

/**
 * The sky's phase now, updated at each phase change (a few times a day) and at least once an hour while the screen is
 * visible, so the moon and an old weather report are caught up too: no background work, no animation.
 */
@Composable
private fun rememberSkyNow(
    place: GeoPoint,
    fourSteps: Boolean,
): SkyNow {
    var now by remember(place, fourSteps) {
        val time = Instant.now()
        mutableStateOf(SkyNow(SkyPhase.at(time, place, fourSteps), time))
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(place, fourSteps, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val time = Instant.now()
                now = SkyNow(SkyPhase.at(time, place, fourSteps), time)
                // At most an hour, so a changed clock or time zone is caught too.
                val next = SkyPhase.nextChange(time, place, fourSteps) ?: time.plus(MAX_WAIT)
                delay(Duration.between(time, next).coerceIn(MIN_WAIT, MAX_WAIT).toMillis())
            }
        }
    }
    return now
}

private val MIN_WAIT = Duration.ofSeconds(1)
private val MAX_WAIT = Duration.ofHours(1)

/** How [ClockStyle] draws in the design system. */
private val ClockStyle.face: ClockFace
    get() =
        when (this) {
            ClockStyle.Pixel -> ClockFace.Pixel
            ClockStyle.Slim -> ClockFace.Slim
            ClockStyle.Analog -> ClockFace.Analog
        }

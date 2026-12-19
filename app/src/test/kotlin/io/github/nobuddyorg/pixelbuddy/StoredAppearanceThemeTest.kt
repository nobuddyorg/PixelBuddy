package io.github.nobuddyorg.pixelbuddy

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SkySteps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyWeather
import io.github.nobuddyorg.pixelbuddy.core.weather.Coordinates
import io.github.nobuddyorg.pixelbuddy.core.weather.HttpGet
import io.github.nobuddyorg.pixelbuddy.core.weather.OpenMeteoClient
import io.github.nobuddyorg.pixelbuddy.core.weather.RefreshResult
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherCache
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherReport
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherRepository
import io.github.nobuddyorg.pixelbuddy.feature.settings.world
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The theme from the stored settings, here what it gives the moving sky (#81). */
@RunWith(AndroidJUnit4::class)
class StoredAppearanceThemeTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val job = Job()

    @After
    fun close() = job.cancel()

    private var style: PixelBuddyStyle? = null

    /** Bumped to throw the theme away and build it anew, as when its activity is recreated. */
    private var generation by mutableIntStateOf(0)

    private val rain =
        WeatherReport(9.0, 63, true, Coordinates(52.52, 13.41), Instant.now().minus(Duration.ofMinutes(10)))

    private fun show(
        settings: Settings,
        report: WeatherReport? = rain,
        reports: StateFlow<WeatherReport?> = MutableStateFlow(report),
        earlier: StateFlow<WeatherReport?> = MutableStateFlow(null),
    ) {
        showStored(settings, reports, earlier)
    }

    /** Like [show], with the store, to change the settings while the theme shows. */
    private fun showStored(
        settings: Settings,
        reports: StateFlow<WeatherReport?> = MutableStateFlow(rain),
        earlier: StateFlow<WeatherReport?> = MutableStateFlow(null),
    ): SettingsRepository {
        val repository = SettingsRepository.create(File(folder.root, "settings.json"), Dispatchers.IO + job)
        runBlocking { repository.update { settings } }
        compose.setContent {
            key(generation) {
                StoredAppearanceTheme(repository, reports, earlier) { style = PixelBuddyTheme.style }
            }
        }
        compose.waitUntil { style != null }
        return repository
    }

    private fun weatherOn(enabled: Boolean) =
        WeatherSettings(enabled = enabled, place = WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41))

    @Test
    fun `with the moving sky off the theme has none`() {
        show(Settings(weather = weatherOn(true)))

        compose.waitForIdle()
        assertNull(style?.movingSky)
    }

    @Test
    fun `with the moving sky on the theme carries its scene, with the weather while that is on`() {
        val lively = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Lively))
        show(Settings(appearance = lively, weather = weatherOn(true)))

        compose.waitUntil { style?.movingSky?.weather == SkyWeather.Rain }
        assertTrue(style?.movingSky?.lively == true)
    }

    @Test
    fun `with the moving sky on, a sky of four steps that follows the sun keeps its four looks`() {
        val appearance =
            Appearance(
                skyFollowsSun = true,
                skySteps = SkySteps.Four,
                movingSky = MovingSkySettings(MovingSkyMode.Calm),
            )

        // The moving sky follows all eight phases, the gradient only the four main ones; either side of a change.
        fun look() = SkyPhase.at(Instant.now(), GeoPoint(52.52, 13.41), fourSteps = true).stops.map { Color(it) }
        val before = look()
        show(Settings(appearance = appearance, weather = weatherOn(true)))

        compose.waitUntil { style?.movingSky != null }
        assertTrue(style?.sky in setOf(before, look()), "${style?.sky}")
    }

    @Test
    fun `a clear report after one with rain tells the moving sky the rain just stopped`() {
        val reports = MutableStateFlow<WeatherReport?>(rain)
        val earlier = MutableStateFlow<WeatherReport?>(null)
        val lively = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Lively))
        show(Settings(appearance = lively, weather = weatherOn(true)), reports = reports, earlier = earlier)
        compose.waitUntil { style?.movingSky?.weather == SkyWeather.Rain }
        assertFalse(style?.movingSky?.rainJustStopped == true)

        earlier.value = rain
        reports.value = rain.copy(weatherCode = 0, fetchedAt = Instant.now())

        compose.waitUntil { style?.movingSky?.rainJustStopped == true }
        assertEquals(SkyWeather.Clear, style?.movingSky?.weather)
    }

    @Test
    fun `the rain just stopped also for a theme built anew, as in a recreated activity`() {
        // The weather as the app has it: rain, then clear.
        val codes = listOf(63, 0).iterator()
        val weather =
            WeatherRepository(
                settings = flowOf(weatherOn(true)),
                client =
                    OpenMeteoClient(
                        HttpGet {
                            """{"current":{"temperature_2m":9.0,"weather_code":${codes.next()},"is_day":1}}"""
                        },
                    ),
                cache = WeatherCache(File(folder.root, "weather.json")),
                location = { null },
            )
        runBlocking { weather.refreshIfStale() }
        val lively = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Lively))
        show(
            Settings(appearance = lively, weather = weatherOn(true)),
            reports = weather.report,
            earlier = weather.earlier,
        )
        compose.waitUntil { style?.movingSky?.weather == SkyWeather.Rain }

        // Recreated while it rains, and again while the rainbow shows (e.g. the dark theme switched on).
        generation++
        assertIs<RefreshResult.Updated>(runBlocking { weather.refreshIfStale(force = true) })
        compose.waitUntil { style?.movingSky?.rainJustStopped == true }
        style = null
        generation++

        compose.waitUntil { style?.movingSky?.weather == SkyWeather.Clear }
        assertTrue(style?.movingSky?.rainJustStopped == true)
    }

    @Test
    fun `the pixel world switched off takes the moving sky away, and brings it back (#101)`() {
        val lively = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Lively))
        val repository = showStored(Settings(appearance = lively, world = WorldSettings(enabled = false)))

        compose.waitForIdle()
        assertNull(style?.movingSky)

        runBlocking { repository.update { it.copy(world = it.world.copy(enabled = true)) } }
        compose.waitUntil { style?.movingSky?.lively == true }
    }

    @Test
    fun `only reacting to the day gives the theme a still scene (#101)`() {
        show(Settings(world = WorldSettings(habits = true), weather = weatherOn(true)))

        compose.waitUntil { style?.movingSky != null }
        val scene = assertNotNull(style?.movingSky)
        assertTrue(scene.still)
        assertFalse(scene.clouds || scene.nightSky)
        assertNull(scene.weather)
    }

    @Test
    fun `with the weather off the moving sky has none of it`() {
        val calm = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Calm))
        show(Settings(appearance = calm, weather = weatherOn(false)))

        compose.waitUntil { style?.movingSky != null }
        compose.waitForIdle()
        assertNull(style?.movingSky?.weather)
    }

    @Test
    fun `with the world of the day the theme has today's world, and the next once the date changes (#329)`() {
        val day = LocalDate.of(2026, 12, 14)
        val zone = ZoneId.systemDefault()
        val clock = MutableClock(day.atTime(23, 0).atZone(zone).toInstant(), zone)
        val daily = Appearance(backdropOfTheDay = true)
        val repository = SettingsRepository.create(File(folder.root, "settings.json"), Dispatchers.IO + job)
        runBlocking { repository.update { Settings(appearance = daily) } }
        compose.setContent {
            StoredAppearanceTheme(repository, clock = clock) { style = PixelBuddyTheme.style }
        }

        compose.waitUntil(timeoutMillis = 5_000) { style?.backdrop?.world == daily.backdropOn(day).world }
        // Listening by now: the date is only looked at again when it is set, or at midnight.
        compose.waitForIdle()
        clock.instant = clock.instant.plus(Duration.ofHours(2))
        ApplicationProvider.getApplicationContext<Context>().sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))

        // Robolectric delivers the broadcast once the main looper is idled.
        compose.waitForIdle()
        compose.waitUntil(timeoutMillis = 5_000) { style?.backdrop?.world == daily.backdropOn(day.plusDays(1)).world }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the wallpaper set while home is out of sight has home's style at the same moment`() {
        // Much that depends on the time and the weather: the sun's phase, the moving sky with its rain, today's world.
        val appearance =
            Appearance(
                skyFollowsSun = true,
                skySteps = SkySteps.Four,
                darkNights = true,
                scanlines = true,
                dithering = false,
                backgroundStrength = 60,
                backdropOfTheDay = true,
                movingSky = MovingSkySettings(MovingSkyMode.Lively),
                wallpaperSync = WallpaperSync.Lock,
            )
        val settings = Settings(appearance = appearance, weather = weatherOn(true), setup = SetupStep.Done)
        // The weather as the app has it after a restart: only its last report, on the disk.
        val weather =
            WeatherRepository(
                settings = flowOf(weatherOn(true)),
                client = OpenMeteoClient(HttpGet { error("offline") }),
                cache = WeatherCache(File(folder.root, "weather.json")).also { it.write(rain) },
                location = { null },
            )
        val repository = showStored(settings, weather.report, weather.earlier)
        val app = ApplicationProvider.getApplicationContext<Context>()

        fun background() = runBlocking { WallpaperAlarm.update(app, repository, weather).style }
        val before = background()
        compose.waitUntil { style?.movingSky?.weather == SkyWeather.Rain }
        val after = background()

        // Either side of a change of the sun's phase or the date the test may run across.
        assertTrue(style in setOf(before, after), "$style")
        assertNotNull(before?.backdrop)
    }

    /** A clock that stands still at [instant] until a test moves it. */
    private class MutableClock(
        var instant: Instant,
        private val zone: ZoneId,
    ) : Clock() {
        override fun getZone(): ZoneId = zone

        override fun withZone(zone: ZoneId): Clock = MutableClock(instant, zone)

        override fun instant(): Instant = instant
    }
}

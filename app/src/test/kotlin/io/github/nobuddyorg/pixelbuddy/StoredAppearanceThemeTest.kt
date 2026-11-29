package io.github.nobuddyorg.pixelbuddy

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SkySteps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyWeather
import io.github.nobuddyorg.pixelbuddy.core.weather.Coordinates
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    private val rain =
        WeatherReport(9.0, 63, true, Coordinates(52.52, 13.41), Instant.now().minus(Duration.ofMinutes(10)))

    private fun show(
        settings: Settings,
        report: WeatherReport? = rain,
        reports: MutableStateFlow<WeatherReport?> = MutableStateFlow(report),
    ) {
        val repository = SettingsRepository.create(File(folder.root, "settings.json"), Dispatchers.IO + job)
        runBlocking { repository.update { settings } }
        compose.setContent {
            StoredAppearanceTheme(repository, reports) { style = PixelBuddyTheme.style }
        }
        compose.waitUntil { style != null }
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
        val lively = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Lively))
        show(Settings(appearance = lively, weather = weatherOn(true)), reports = reports)
        compose.waitUntil { style?.movingSky?.weather == SkyWeather.Rain }
        assertFalse(style?.movingSky?.rainJustStopped == true)

        reports.value = rain.copy(weatherCode = 0, fetchedAt = Instant.now())

        compose.waitUntil { style?.movingSky?.rainJustStopped == true }
        assertEquals(SkyWeather.Clear, style?.movingSky?.weather)
    }

    @Test
    fun `with the weather off the moving sky has none of it`() {
        val calm = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Calm))
        show(Settings(appearance = calm, weather = weatherOn(false)))

        compose.waitUntil { style?.movingSky != null }
        compose.waitForIdle()
        assertNull(style?.movingSky?.weather)
    }
}

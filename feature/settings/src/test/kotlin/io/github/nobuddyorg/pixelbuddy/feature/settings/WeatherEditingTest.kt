package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.saveable.SaverScope
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TemperatureUnit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The weather's settings and its location without Compose (#255). */
class WeatherEditingTest {
    private var settings = Settings()
    private val update: ((Settings) -> Settings) -> Unit = { settings = it(settings) }
    private val berlin = WeatherPlace("Berlin", latitude = 52.5, longitude = 13.4)

    @Test
    fun `turned on without a place, one is chosen first, but not with one or when turned off`() {
        val weather = WeatherEditing(update, locationAccess = false)

        assertTrue(weather.toggle(settings.weather))
        assertTrue(settings.weather.enabled)
        assertFalse(weather.toggle(settings.weather))
        assertFalse(settings.weather.enabled)

        settings = settings.copy(weather = WeatherSettings(place = berlin))
        assertFalse(weather.toggle(settings.weather))
        assertTrue(settings.weather.enabled)
    }

    @Test
    fun `a place picked turns the weather on there, not at the approximate location`() {
        settings = settings.copy(weather = WeatherSettings(approximateLocation = true))
        val weather = WeatherEditing(update, locationAccess = true)

        weather.pick(berlin)

        assertEquals(WeatherSettings(enabled = true, place = berlin), settings.weather)
    }

    @Test
    fun `the unit goes round, and the tap's app is set and cleared`() {
        val weather = WeatherEditing(update, locationAccess = true)
        val units =
            TemperatureUnit.entries.map {
                weather.cycleUnit()
                settings.weather.unit
            }
        assertEquals(TemperatureUnit.entries.drop(1) + TemperatureUnit.entries.first(), units)

        val maps = AppKey("com.maps", "com.maps.Main", userSerial = 0)
        weather.pickTapApp(maps)
        assertEquals(maps, settings.weather.tapApp)
        weather.pickTapApp(null)
        assertNull(settings.weather.tapApp)
    }

    @Test
    fun `the location allowed turns the weather on there, refused it is said until asked again`() {
        val weather = WeatherEditing(update, locationAccess = false)

        weather.locationRefused()
        assertTrue(weather.locationDenied)
        assertTrue(weather.options(settings.weather, null, false).locationDenied)
        weather.askAgain()
        assertFalse(weather.locationDenied)

        weather.locationGranted()
        assertTrue(weather.locationAccess)
        assertTrue(settings.weather.enabled)
        assertTrue(settings.weather.approximateLocation)

        // Taken back in Android's settings meanwhile: home misses the weather, and the page says so.
        weather.recheck(access = false)
        assertTrue(weather.options(settings.weather, null, false).missingLocation)
    }

    @Test
    fun `a recreation keeps the refusal and reads the permission anew`() {
        val weather = WeatherEditing(update, locationAccess = true)
        weather.locationRefused()

        val saver = WeatherEditing.saver(update, locationAccess = { false })
        val saved = assertNotNull(with(saver) { SaverScope { true }.save(weather) })
        val restored = assertNotNull(saver.restore(saved))

        assertTrue(restored.locationDenied)
        assertFalse(restored.locationAccess)
    }
}

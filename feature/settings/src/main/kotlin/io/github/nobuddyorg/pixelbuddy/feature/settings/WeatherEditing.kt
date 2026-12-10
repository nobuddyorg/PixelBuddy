package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TemperatureUnit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings

/**
 * The weather's settings and the approximate location they may use, out of the settings route (#255): whether the
 * location permission is there ([locationAccess], asked again whenever the settings show, #105) and whether it was
 * refused here ([locationDenied]). Changes go to [onUpdate]; which page shows, and asking Android, stay the route's.
 * The route creates it with [saver], so a refusal is still said after a recreation.
 */
internal class WeatherEditing(
    private val onUpdate: ((Settings) -> Settings) -> Unit,
    locationAccess: Boolean,
    locationDenied: Boolean = false,
) {
    /** Whether the approximate location may be read. */
    var locationAccess by mutableStateOf(locationAccess)
        private set

    /** Whether the location permission was refused when asked here; said until it is asked again. */
    var locationDenied by mutableStateOf(locationDenied)
        private set

    private fun update(change: (WeatherSettings) -> WeatherSettings) {
        onUpdate { it.copy(weather = change(it.weather)) }
    }

    /** Turns the weather on or off; true when it came on without a place, so one is chosen first. */
    fun toggle(weather: WeatherSettings): Boolean {
        val enable = !weather.enabled
        update { it.copy(enabled = enable) }
        return enable && !weather.hasLocation
    }

    /** The next temperature unit, after the last the first again. */
    fun cycleUnit() {
        update { it.copy(unit = TemperatureUnit.entries[(it.unit.ordinal + 1) % TemperatureUnit.entries.size]) }
    }

    /** The location is asked again, or a place chosen instead: the last refusal isn't said any more. */
    fun askAgain() {
        locationDenied = false
    }

    /** [place] picked: the weather comes on there, not at the approximate location. */
    fun pick(place: WeatherPlace) {
        update { it.copy(enabled = true, place = place, approximateLocation = false) }
    }

    /** The app a tap on the weather opens, or the forecast again (null). */
    fun pickTapApp(app: AppKey?) {
        update { it.copy(tapApp = app) }
    }

    /** The approximate location is allowed: the weather comes on there. */
    fun locationGranted() {
        locationAccess = true
        update { it.copy(enabled = true, approximateLocation = true) }
    }

    fun locationRefused() {
        locationDenied = true
    }

    /** Whether the permission is there now, e.g. back from Android's settings, where it can be taken back. */
    fun recheck(access: Boolean) {
        locationAccess = access
    }

    /** What the weather section shows of [weather]. */
    fun options(
        weather: WeatherSettings,
        tapAppLabel: String?,
        systemFahrenheit: Boolean,
    ) = WeatherOptions(weather, tapAppLabel, systemFahrenheit, locationAccess, locationDenied)

    companion object {
        /** Keeps the refusal; whether the permission is there is read anew, with [locationAccess]. */
        fun saver(
            onUpdate: ((Settings) -> Settings) -> Unit,
            locationAccess: () -> Boolean,
        ): Saver<WeatherEditing, Boolean> =
            Saver(save = { it.locationDenied }, restore = { WeatherEditing(onUpdate, locationAccess(), it) })
    }
}

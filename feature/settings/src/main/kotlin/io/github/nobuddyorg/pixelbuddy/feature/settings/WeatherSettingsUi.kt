package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TemperatureUnit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelFieldFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale
import kotlin.math.abs

/**
 * The weather settings as shown: [tapAppLabel] names the app a tap opens; [systemFahrenheit] is the region's unit.
 * [locationAccess] is whether the approximate location is allowed (#105): Android's settings can take it back, and an
 * imported backup can choose it without it. [locationDenied]: the user just said no to it.
 */
data class WeatherOptions(
    val settings: WeatherSettings = WeatherSettings(),
    val tapAppLabel: String? = null,
    val systemFahrenheit: Boolean = false,
    val locationAccess: Boolean = true,
    val locationDenied: Boolean = false,
) {
    /** On at the approximate location without the permission: home shows no weather. */
    val missingLocation: Boolean get() = settings.enabled && settings.approximateLocation && !locationAccess
}

/** Something the user changed in the weather section. */
sealed interface WeatherAction {
    data object Toggle : WeatherAction

    data object ChoosePlace : WeatherAction

    data object CycleUnit : WeatherAction

    data object ChooseTapApp : WeatherAction

    /** Asks for the approximate location again, once it is missing (#105). */
    data object AllowLocation : WeatherAction

    /** Opens Open-Meteo's site (data attribution). */
    data object OpenAttribution : WeatherAction
}

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val weatherEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.Weather,
        section = SettingsSection.Home,
        keywords = R.string.keywords_weather,
        settings =
            listOf(R.string.weather_show, R.string.weather_location, R.string.weather_unit, R.string.weather_tap),
    ) { state ->
        stringResource(
            when {
                !state.settings.weather.enabled -> R.string.weather_off

                // Said here as well as on the page (#105), like the notification access (#100).
                state.weather.missingLocation -> R.string.weather_summary_no_access

                // Back from the place page without a place (#235).
                !state.settings.weather.hasLocation -> R.string.weather_summary_no_place

                else -> R.string.weather_on
            },
        )
    }

/** The weather settings page. */
@Composable
internal fun WeatherSection(
    weather: WeatherOptions,
    onAction: (WeatherAction) -> Unit,
) {
    val settings = weather.settings
    // A switch with its state for TalkBack (#277); off, it says that nothing goes online.
    ToggleRow(
        title = stringResource(R.string.weather_show),
        checked = settings.enabled,
        onChange = { onAction(WeatherAction.Toggle) },
        subtitle = if (settings.enabled) "" else stringResource(R.string.weather_off),
    )
    if (!settings.enabled) return
    ListRow(
        onClickLabel = openLabel(),
        title = stringResource(R.string.weather_location),
        subtitle =
            when {
                settings.approximateLocation -> stringResource(R.string.weather_location_approximate)
                settings.place != null -> stringResource(R.string.weather_location_fixed, settings.place!!.display())
                else -> stringResource(R.string.weather_location_none)
            },
        onClick = { onAction(WeatherAction.ChoosePlace) },
    )
    if (weather.missingLocation) {
        // Never a silent failure, like the notification access (#100).
        BasicText(
            stringResource(
                if (weather.locationDenied) R.string.weather_location_denied else R.string.weather_location_no_access,
            ),
            style = MutedStyle,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (!weather.locationDenied) {
            TextButton(stringResource(R.string.weather_location_allow), { onAction(WeatherAction.AllowLocation) })
        }
    }
    val systemUnit = if (weather.systemFahrenheit) "°F" else "°C"
    ListRow(
        onClickLabel = changeLabel(),
        title = stringResource(R.string.weather_unit),
        subtitle =
            when (settings.unit) {
                TemperatureUnit.System -> stringResource(R.string.weather_unit_system, systemUnit)
                TemperatureUnit.Celsius -> "°C"
                TemperatureUnit.Fahrenheit -> "°F"
            },
        onClick = { onAction(WeatherAction.CycleUnit) },
    )
    ListRow(
        onClickLabel = openLabel(),
        title = stringResource(R.string.weather_tap),
        subtitle = weather.tapAppLabel ?: stringResource(R.string.weather_tap_refresh),
        onClick = { onAction(WeatherAction.ChooseTapApp) },
    )
}

/** The data attribution Open-Meteo's licence (CC BY 4.0) asks for. */
@Composable
internal fun WeatherAttribution(onClick: () -> Unit) {
    ListRow(
        title = stringResource(R.string.weather_attribution),
        subtitle = stringResource(R.string.weather_attribution_licence),
        onClick = onClick,
    )
}

/** The fixed place as the settings show it: its name, or for one saved where the phone was, its coordinates. */
@Composable
private fun WeatherPlace.display(): String =
    if (fromLocation) {
        stringResource(R.string.weather_place_here, coordinatesText(latitude, longitude))
    } else {
        listOfNotNull(name, region, country).distinct().joinToString(", ")
    }

/** Rounded coordinates as "52.5° N, 13.4° E", in the language's numbers and letters. */
@Composable
private fun coordinatesText(
    latitude: Double,
    longitude: Double,
): String {
    val number = { value: Double -> String.format(Locale.getDefault(), "%.1f", abs(value)) }
    return stringResource(
        R.string.weather_coordinates,
        number(latitude),
        stringResource(if (latitude < 0) R.string.weather_south else R.string.weather_north),
        number(longitude),
        stringResource(if (longitude < 0) R.string.weather_west else R.string.weather_east),
    )
}

/**
 * Choosing where the weather is for, [current]ly: fixed or dynamic. A fixed place is found by name (searched with
 * [search] once the user stops typing) or saved where the phone is now ([locateHere], once, after the coarse location
 * permission), and [onPick] keeps it. Dynamic follows the phone's approximate location: [onApproximate] asks for the
 * permission and keeps it; [message] says why it couldn't.
 */
@Composable
internal fun WeatherPlaceContent(
    search: suspend (String) -> List<WeatherPlace>,
    onPick: (WeatherPlace) -> Unit,
    onApproximate: () -> Unit,
    onBack: () -> Unit,
    message: String? = null,
    locateHere: suspend () -> WeatherPlace? = { null },
    current: WeatherSettings = WeatherSettings(),
) {
    BackHandler(onBack = onBack)
    var dynamic by rememberSaveable { mutableStateOf(current.approximateLocation) }
    Column {
        Title(stringResource(R.string.weather_location))
        TextButton(stringResource(R.string.action_back), onBack, color = TextColor, pointer = "◄")
        ChoiceRow(
            label = stringResource(R.string.weather_location_mode),
            options = listOf(false, true),
            selected = dynamic,
            text = { dynamicOption -> stringResource(dynamicOption.optionLabel) },
            onSelect = { dynamic = it },
        )
        if (dynamic) {
            DynamicLocation(inUse = current.enabled && current.approximateLocation, onApproximate, message)
        } else {
            FixedPlace(search, onPick, locateHere, current)
        }
    }
}

/** Dynamic: what it does, and the way to choose it, or that it is chosen ([inUse]). */
@Composable
private fun DynamicLocation(
    inUse: Boolean,
    onApproximate: () -> Unit,
    message: String?,
) {
    BasicText(stringResource(R.string.weather_location_dynamic_text), style = MutedStyle)
    if (inUse) {
        BasicText(
            stringResource(R.string.weather_location_in_use),
            style = BodyStyle,
            modifier = Modifier.padding(vertical = 12.dp),
        )
    } else {
        TextButton(stringResource(R.string.weather_location_use_approximate), onApproximate)
    }
    message?.let {
        BasicText(it, style = MutedStyle, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

/**
 * Fixed: the place kept from before, to use again; where the phone is now; and the name search. The keyboard comes
 * up for the search at once.
 */
@Composable
private fun FixedPlace(
    search: suspend (String) -> List<WeatherPlace>,
    onPick: (WeatherPlace) -> Unit,
    locateHere: suspend () -> WeatherPlace?,
    current: WeatherSettings,
) {
    val query = rememberTextFieldState()
    var results by remember { mutableStateOf<SearchState>(SearchState.Idle) }
    val text = query.text.toString().trim()
    // Counts the keyboard's Search presses after a failed search, each of which searches again; and the last one done.
    var retry by remember { mutableIntStateOf(0) }
    var retried by remember { mutableIntStateOf(0) }
    LaunchedEffect(text, retry) {
        if (text.length < 2) {
            results = SearchState.Idle
            return@LaunchedEffect
        }
        // Search once typing pauses: one request per name, not per keystroke. The Search key doesn't wait.
        if (retry == retried) delay(SEARCH_DELAY_MILLIS)
        retried = retry
        results = SearchState.Searching
        results =
            try {
                SearchState.Found(search(text))
            } catch (_: IOException) {
                SearchState.Failed
            }
    }
    val scope = rememberCoroutineScope()
    var here by remember { mutableStateOf(HereState.Idle) }
    val pick by rememberUpdatedState(onPick)
    val findHere =
        rememberApproximateLocation(
            onGranted = {
                here = HereState.Finding
                scope.launch {
                    val place = locateHere()
                    if (place != null) pick(place) else here = HereState.Failed
                }
            },
            onDenied = { here = HereState.Denied },
        )
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    val hint = stringResource(R.string.weather_search_hint)

    BasicText(stringResource(R.string.weather_location_fixed_text), style = MutedStyle)
    current.place?.let { saved ->
        val inUse = current.enabled && !current.approximateLocation
        ListRow(
            title = saved.display(),
            subtitle =
                stringResource(if (inUse) R.string.weather_location_in_use else R.string.weather_location_use_again),
            onClick = { onPick(saved) },
        )
    }
    BasicTextField(
        state = query,
        textStyle = BodyStyle,
        cursorBrush = SolidColor(PixelBuddyColors.Orange),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // Only after a failure: otherwise the name typed is searched, or about to be, already.
        onKeyboardAction = { if (results == SearchState.Failed) retry++ },
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .focusRequester(focus)
                .semantics { contentDescription = hint },
        decorator = { field ->
            PixelFieldFrame(field) { if (query.text.isEmpty()) BasicText(hint, style = MutedStyle) }
        },
    )
    if (here == HereState.Finding) {
        BasicText(
            stringResource(R.string.weather_location_finding),
            style = BodyStyle,
            modifier = Modifier.padding(vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
    } else {
        TextButton(stringResource(R.string.weather_location_here), findHere)
    }
    when (here) {
        HereState.Failed -> R.string.weather_location_here_failed
        HereState.Denied -> R.string.weather_location_denied
        else -> null
    }?.let {
        BasicText(
            stringResource(it),
            style = MutedStyle,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    when (val state = results) {
        SearchState.Idle -> {
            BasicText(stringResource(R.string.weather_search_privacy), style = MutedStyle)
        }

        SearchState.Searching -> {
            BasicText(stringResource(R.string.weather_searching), style = MutedStyle)
        }

        SearchState.Failed -> {
            BasicText(
                stringResource(R.string.weather_search_failed),
                style = MutedStyle,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        is SearchState.Found -> {
            if (state.places.isEmpty()) {
                BasicText(
                    stringResource(R.string.weather_search_empty),
                    style = MutedStyle,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            LazyColumn {
                items(state.places) { place ->
                    ListRow(
                        title = place.name,
                        subtitle = listOfNotNull(place.region, place.country).joinToString(", "),
                        onClick = { onPick(place) },
                    )
                }
            }
        }
    }
}

/** The chip for dynamic (true) or fixed (false). */
private val Boolean.optionLabel: Int
    get() = if (this) R.string.weather_location_dynamic_option else R.string.weather_location_fixed_option

/** Saving where the phone is now as the fixed place. */
private enum class HereState { Idle, Finding, Failed, Denied }

private sealed interface SearchState {
    data object Idle : SearchState

    data object Searching : SearchState

    data object Failed : SearchState

    data class Found(
        val places: List<WeatherPlace>,
    ) : SearchState
}

private const val SEARCH_DELAY_MILLIS = 400L

/** Choosing what a tap on the weather does: refresh it, or open one of [apps]. */
@Composable
internal fun WeatherTapAppContent(
    apps: List<LauncherApp>,
    appearance: Appearance,
    onPick: (LauncherApp?) -> Unit,
    onBack: () -> Unit,
) {
    AppPickerContent(stringResource(R.string.weather_tap), apps, appearance, onPick, onBack) {
        item {
            ListRow(
                title = stringResource(R.string.weather_tap_refresh),
                subtitle = stringResource(R.string.weather_tap_default),
                onClick = { onPick(null) },
            )
        }
    }
}

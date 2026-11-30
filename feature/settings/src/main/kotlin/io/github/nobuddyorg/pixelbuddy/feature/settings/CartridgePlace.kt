package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTriggers
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlaceSource
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import kotlinx.coroutines.launch

/**
 * A cartridge's place in its editor (#102): the last try to save where the phone is. What Android allows is the
 * Wi-Fi's ([location]): both need precise location, asked once for both.
 */
data class CartridgePlaceUi(
    /** What Android allows, shared with the Wi-Fi. */
    val location: CartridgeWifiUi = CartridgeWifiUi(),
    /** The cartridge whose place was last to be saved: what is missing shows there, also before it has a place. */
    val savingFor: String? = null,
    /** Finding where the phone is, for that cartridge. */
    val finding: Boolean = false,
    /** Why it wasn't saved; null if nothing went wrong. It goes when the settings show again. */
    val message: Int? = null,
)

/**
 * The place that puts [cartridge] in (#102), in its editor's section with its NFC tag and Wi-Fi: saving where the phone
 * is now, or the one saved with its radius and a way to remove it, and what keeps Android from telling where the phone
 * is, with the way to allow it. That shows once it matters: when the cartridge has a place, or one was to be saved. No
 * map: the place is where you stand.
 */
@Composable
internal fun CartridgePlaceSection(
    cartridge: Cartridge,
    place: CartridgePlaceUi,
    update: CartridgesUpdate,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        // A title like the Wi-Fi's above it: all are part of the section that puts the cartridge in by itself.
        BasicText(stringResource(R.string.cartridge_place), style = BodyStyle, modifier = Modifier.padding(top = 8.dp))
        BasicText(stringResource(R.string.cartridge_place_text), style = MutedStyle)
        // As home reads it: one from a file (#21) shows with the radius it counts with.
        val saved = cartridge.place?.clean()
        val saving = place.savingFor == cartridge.id
        if (saved != null) {
            BasicText(
                stringResource(R.string.cartridge_place_set, radiusText(saved.radiusMeters)),
                style = BodyStyle,
                modifier = Modifier.padding(top = 16.dp),
            )
            ChoiceRow(
                label = stringResource(R.string.cartridge_place_radius),
                options = CartridgePlace.RADII,
                selected = saved.radiusMeters,
                text = { radiusText(it) },
                onSelect = { meters -> update { it.withPlaceRadius(cartridge.id, meters) } },
            )
            TextButton(
                stringResource(R.string.cartridge_place_remove),
                { update { it.withPlace(cartridge.id, null) } },
            )
        } else {
            TextButton(
                stringResource(R.string.cartridge_place_here),
                { onAction(SettingsAction.SetCartridgePlace(cartridge.id)) },
                enabled = !(saving && place.finding),
            )
        }
        val block = if (saved != null || saving) place.location.block else null
        val message =
            when {
                block != null -> block.placeText
                saving && place.finding -> R.string.cartridge_place_finding
                saving -> place.message
                else -> null
            }
        if (message != null) {
            BasicText(
                stringResource(message),
                style = BodyStyle,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (block != null) TextButton(stringResource(block.button), { onAction(block.action) })
        BasicText(stringResource(R.string.cartridge_place_why), style = MutedStyle)
    }
}

/** "250 m" or "1 km". */
@Composable
private fun radiusText(meters: Int): String =
    if (meters < METERS_PER_KM) {
        stringResource(R.string.cartridge_place_meters, meters)
    } else {
        stringResource(R.string.cartridge_place_km, meters / METERS_PER_KM)
    }

private const val METERS_PER_KM = 1000

/** What keeps Android from telling where the phone is: the same as for the Wi-Fi's name, said for a place. */
private val WifiBlock.placeText: Int
    get() =
        when (this) {
            WifiBlock.Approximate -> R.string.cartridge_place_approximate
            WifiBlock.Denied -> R.string.cartridge_place_denied
            WifiBlock.NoLocation -> R.string.cartridge_place_needs_precise
            WifiBlock.LocationOff -> R.string.cartridge_place_location_off
        }

/** For the list of cartridges (#102): "Place" if [cartridge] goes in at its place, else null. */
@Composable
internal fun cartridgePlaceSummary(cartridge: Cartridge): String? =
    if (cartridge.place != null) stringResource(R.string.cartridge_place_short) else null

/** Saving where the phone is as a cartridge's place (#102), as [SettingsRoute] holds it. */
internal class CartridgePlaceFinder(
    /** Without what Android allows: [SettingsRoute] adds that from the Wi-Fi's. */
    val ui: CartridgePlaceUi,
    /** Starts saving the place of the cartridge with this id: what is missing shows there from now on. */
    val start: (String) -> Unit,
    /** Finds where the phone is and saves it as that cartridge's place; precise location is allowed and on. */
    val find: (String) -> Unit,
)

/**
 * Saving where the phone is as a cartridge's place (#102). A new fix first: a remembered one may be from the way here.
 * Only one at most [CartridgeTriggers.MAX_ACCURACY_METERS] off is saved, by [onSave]; otherwise the editor says so.
 * What the last try said goes whenever the settings show again. Null without [source]: places aren't offered.
 */
@Composable
internal fun rememberCartridgePlace(
    source: PlaceSource?,
    onSave: (id: String, point: GeoPoint) -> Unit,
): CartridgePlaceFinder? {
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val save by rememberUpdatedState(onSave)
    var ui by remember { mutableStateOf(CartridgePlaceUi()) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { ui = ui.copy(message = null) }
    }
    return source?.let { places ->
        CartridgePlaceFinder(
            ui = ui,
            start = { id -> ui = ui.copy(savingFor = id, message = null) },
            find = { id ->
                ui = ui.copy(savingFor = id, finding = true, message = null)
                scope.launch {
                    val fix =
                        (places.fresh() ?: places.remembered())
                            ?.takeIf { it.accuracyMeters <= CartridgeTriggers.MAX_ACCURACY_METERS }
                    if (fix != null) save(id, fix.point)
                    ui = ui.copy(finding = false, message = if (fix != null) null else R.string.cartridge_place_failed)
                }
            },
        )
    }
}

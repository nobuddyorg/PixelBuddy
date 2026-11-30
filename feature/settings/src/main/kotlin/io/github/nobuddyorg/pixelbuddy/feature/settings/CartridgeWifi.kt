package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.WifiReading
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.WifiSource
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import kotlinx.coroutines.launch

/**
 * A cartridge's Wi-Fi in its editor (#102): what Android lets PixelBuddy read, and the last try to add the Wi-Fi the
 * phone is on. Android tells an app the Wi-Fi's name only with precise location, and only while location is on.
 */
data class CartridgeWifiUi(
    /** Precise location is allowed. */
    val precise: Boolean = true,
    /** Only approximate location is allowed: App info can make it precise. */
    val approximate: Boolean = false,
    /** Location is on. */
    val locationOn: Boolean = true,
    /** Android said no to location: Android doesn't ask again, but App info can allow it. */
    val denied: Boolean = false,
    /** The cartridge a Wi-Fi was last to be added to: what is missing shows there, also before it has a Wi-Fi. */
    val addingTo: String? = null,
    /** Why that Wi-Fi wasn't added; null if nothing went wrong. It goes when the settings show again. */
    val message: Int? = null,
)

/**
 * The Wi-Fi networks that put [cartridge] in (#102), in its editor's section with its NFC tag and its place: each with
 * a way to remove it, adding the one the phone is on, and what keeps Android from telling its name, with the way to
 * allow it. That shows once it matters: when the cartridge has a Wi-Fi, or one was to be added.
 */
@Composable
internal fun CartridgeWifiSection(
    cartridge: Cartridge,
    wifi: CartridgeWifiUi,
    update: CartridgesUpdate,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        // A title like the NFC tag's above it and the place's below: all are part of the section that puts it in.
        BasicText(stringResource(R.string.cartridge_wifi), style = BodyStyle, modifier = Modifier.padding(top = 8.dp))
        BasicText(stringResource(R.string.cartridge_wifi_text), style = MutedStyle)
        cartridge.wifi.forEach { ssid ->
            key(ssid) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 56.dp)) {
                    BasicText(
                        ssid,
                        style = BodyStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton("✕", stringResource(R.string.cartridge_wifi_remove, ssid)) {
                        update { it.withoutWifi(cartridge.id, ssid) }
                    }
                }
            }
        }
        val full = cartridge.wifi.size >= Cartridge.MAX_WIFI
        TextButton(
            stringResource(R.string.cartridge_wifi_add),
            { onAction(SettingsAction.AddCartridgeWifi(cartridge.id)) },
            enabled = !full,
        )
        if (full) BasicText(stringResource(R.string.cartridge_wifi_full, Cartridge.MAX_WIFI), style = MutedStyle)
        val adding = wifi.addingTo == cartridge.id
        val block = if (cartridge.wifi.isNotEmpty() || adding) wifi.block else null
        val message = block?.text ?: wifi.message.takeIf { adding }
        if (message != null) {
            BasicText(
                stringResource(message),
                style = BodyStyle,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (block != null) TextButton(stringResource(block.button), { onAction(block.action) })
        BasicText(stringResource(R.string.cartridge_wifi_why), style = MutedStyle)
    }
}

/**
 * What keeps Android from telling the Wi-Fi's name (#102), and the way to allow it; a place needs the same
 * ([CartridgePlaceSection]).
 */
internal enum class WifiBlock(
    val text: Int,
    val button: Int,
    val action: SettingsAction,
) {
    Approximate(R.string.cartridge_wifi_approximate, R.string.cartridge_wifi_app_info, SettingsAction.OpenAppInfo),
    Denied(R.string.cartridge_wifi_denied, R.string.cartridge_wifi_app_info, SettingsAction.OpenAppInfo),
    NoLocation(R.string.cartridge_wifi_needs_precise, R.string.cartridge_wifi_allow, SettingsAction.AllowCartridgeWifi),
    LocationOff(
        R.string.cartridge_wifi_location_off,
        R.string.cartridge_wifi_location_on,
        SettingsAction.OpenLocationSettings,
    ),
}

internal val CartridgeWifiUi.block: WifiBlock?
    get() =
        when {
            precise -> if (locationOn) null else WifiBlock.LocationOff
            approximate -> WifiBlock.Approximate
            denied -> WifiBlock.Denied
            else -> WifiBlock.NoLocation
        }

/** For the list of cartridges (#102): "Wi-Fi" if [cartridge] goes in by its Wi-Fi, else null. */
@Composable
internal fun cartridgeWifiSummary(cartridge: Cartridge): String? =
    if (cartridge.wifi.isNotEmpty()) stringResource(R.string.cartridge_wifi_short) else null

/** The cartridge editor's Wi-Fi (#102), as [SettingsRoute] holds it: what it shows, and what its buttons do. */
internal class CartridgeWifi(
    val ui: CartridgeWifiUi,
    /** "Add the Wi-Fi you're on", for the cartridge with this id. */
    val add: (String) -> Unit,
    /** "Allow precise location": asks first, like [add] without it. */
    val allow: () -> Unit,
    /** "Agree" on PixelBuddy's question: Android's own question follows. */
    val agreed: () -> Unit,
    /**
     * Precise location for the place of the cartridge with this id (#102): true if where the phone is can be read now.
     * Without it, it is asked like for [add], and once Android allows it, the place goes on.
     */
    val askForPlace: (String) -> Boolean,
)

/**
 * Adding the Wi-Fi the phone is on to a cartridge (#102). What Android allows is asked again whenever the settings
 * show, e.g. back from App info, and what the last try said goes then: the user may have joined the Wi-Fi meanwhile.
 * Precise location is asked only when a Wi-Fi is added (or allowed from its line), after PixelBuddy has said why:
 * [onAskFirst] shows that question ([Disclosure.CartridgeWifi], #75), and [CartridgeWifi.agreed] goes on to Android's,
 * with the approximate location as Android wants them together. Then the Wi-Fi is read once, and [onAdd] adds it; it
 * says false if the cartridge has it already, so the editor says so rather than nothing. Without [source], no Wi-Fi is
 * read. A cartridge's place needs the same precise location and asks the same way ([CartridgeWifi.askForPlace]): once
 * Android allows it, [onPlaceAllowed] goes on with that cartridge's place.
 */
@Composable
internal fun rememberCartridgeWifi(
    source: WifiSource?,
    onAdd: (id: String, ssid: String) -> Boolean,
    onAskFirst: () -> Unit,
    onPlaceAllowed: (id: String) -> Unit = {},
): CartridgeWifi {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val add by rememberUpdatedState(onAdd)
    val askFirst by rememberUpdatedState(onAskFirst)
    val placeAllowed by rememberUpdatedState(onPlaceAllowed)
    var ui by remember { mutableStateOf(context.wifiAccess(CartridgeWifiUi())) }
    // The cartridge whose Wi-Fi, or whose place, waits for Android's answer, also across a rotation.
    var waiting by rememberSaveable { mutableStateOf<String?>(null) }
    var waitingPlace by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { ui = context.wifiAccess(ui).copy(message = null) }
    }

    fun read(id: String) {
        val wifi = source ?: return
        scope.launch {
            val message =
                when (val reading = wifi.current()) {
                    is WifiReading.Connected -> {
                        if (add(id, reading.ssid)) null else R.string.cartridge_wifi_already
                    }

                    WifiReading.NotConnected -> {
                        R.string.cartridge_wifi_not_connected
                    }

                    WifiReading.Unknown -> {
                        R.string.cartridge_wifi_unknown
                    }
                }
            ui = ui.copy(message = message)
        }
    }

    fun addTo(id: String) {
        ui = context.wifiAccess(ui).copy(addingTo = id, message = null)
        if (!ui.precise) {
            waiting = id
            waitingPlace = null
            askFirst()
        } else if (ui.locationOn) {
            // Off, the section says so, with the way to turn it on.
            read(id)
        }
    }

    fun askForPlace(id: String): Boolean {
        ui = context.wifiAccess(ui)
        if (!ui.precise) {
            waiting = null
            waitingPlace = id
            askFirst()
        }
        // Off, the place says so, with the way to turn it on.
        return ui.precise && ui.locationOn
    }

    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            val answer = context.wifiAccess(ui)
            val id = waiting
            val place = waitingPlace
            waiting = null
            waitingPlace = null
            ui = answer.copy(denied = !answer.precise && !answer.approximate)
            if (answer.precise && id != null) addTo(id)
            if (answer.precise && answer.locationOn && place != null) placeAllowed(place)
        }
    return CartridgeWifi(
        ui = ui,
        add = ::addTo,
        allow = {
            waiting = null
            waitingPlace = null
            askFirst()
        },
        agreed = {
            request.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        },
        askForPlace = ::askForPlace,
    )
}

/** [ui] with what Android allows now; once precise location is allowed, an earlier no is forgotten. */
private fun Context.wifiAccess(ui: CartridgeWifiUi): CartridgeWifiUi {
    val precise = hasPreciseLocation()
    return ui.copy(
        precise = precise,
        approximate = !precise && hasCoarseLocation(),
        locationOn = isLocationOn(),
        denied = ui.denied && !precise,
    )
}

/** Whether precise location is allowed, for a cartridge's Wi-Fi or place (#102). */
internal fun Context.hasPreciseLocation(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

/** Whether location is on: without it, Android doesn't tell the Wi-Fi's name or where the phone is either (#102). */
internal fun Context.isLocationOn(): Boolean =
    getSystemService(LocationManager::class.java)?.let(LocationManagerCompat::isLocationEnabled) == true

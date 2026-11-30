package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The Wi-Fi the phone is on, as far as Android tells (#102). */
sealed interface WifiReading {
    /** On the Wi-Fi called [ssid]. */
    data class Connected(
        val ssid: String,
    ) : WifiReading

    /** On no Wi-Fi. */
    data object NotConnected : WifiReading

    /** Android doesn't tell: no precise location, location off, or a Wi-Fi without a name. It changes nothing. */
    data object Unknown : WifiReading
}

/** The Wi-Fi the phone is on (#102), read only while it is collected: by home while it is on screen, and nowhere else. */
interface WifiSource {
    /** The Wi-Fi now, then each change, while collected; nothing is followed once collecting stops. */
    fun readings(): Flow<WifiReading>

    /** The Wi-Fi now: the first reading, or [WifiReading.Unknown] if none comes within 2 s. */
    suspend fun current(): WifiReading =
        withTimeoutOrNull(CURRENT_TIMEOUT_MILLIS) { readings().first() } ?: WifiReading.Unknown
}

/**
 * [WifiSource] on Android's network callbacks. One is registered only while [readings] is collected, so nothing runs
 * once home is out of sight, and nothing scans for networks. Android 12+ hands a callback the Wi-Fi's name only if it
 * asks for it and the app has precise location; Android 10 and 11 tell it through [WifiManager].
 */
class PlatformWifiSource(
    private val context: Context,
) : WifiSource {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val wifi = context.getSystemService(WifiManager::class.java)
    private val location = context.getSystemService(LocationManager::class.java)

    /** Android tells PixelBuddy the Wi-Fi's name: precise location is allowed and location is on. */
    private fun canRead(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED &&
            location != null &&
            LocationManagerCompat.isLocationEnabled(location)

    override fun readings(): Flow<WifiReading> =
        callbackFlow {
            val manager = connectivity
            if (manager == null || !canRead()) {
                // Android wouldn't tell the name: nothing to register.
                send(WifiReading.Unknown)
                awaitClose()
                return@callbackFlow
            }
            // The Wi-Fi networks the phone is on, with their names. The callbacks come on Android's own thread, the
            // check for none below on the collector's, so both look at them under one lock.
            val networks = LinkedHashMap<Network, String?>()
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        val name = nameIn(networkCapabilities)
                        synchronized(networks) {
                            networks[network] = name
                            trySend(readingOf(networks.values))
                        }
                    }

                    override fun onLost(network: Network) {
                        synchronized(networks) {
                            networks.remove(network)
                            trySend(readingOf(networks.values))
                        }
                    }
                }
            val registered = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) WithName(callback) else callback
            val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
            val onWifi =
                try {
                    val active = manager.getNetworkCapabilities(manager.activeNetwork)
                    manager.registerNetworkCallback(request, registered)
                    active?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                } catch (_: SecurityException) {
                    // Android 11 can refuse a callback by mistake ("Package android does not belong to …"). Then the
                    // Wi-Fi says nothing, rather than home failing each time it shows.
                    send(WifiReading.Unknown)
                    awaitClose()
                    return@callbackFlow
                }
            if (!onWifi) {
                // Android reports each Wi-Fi the phone is on right after registering, also one that isn't its default
                // network (no internet, a sign-in page, or too weak). Only if none comes within a moment is there none:
                // no callback would say so.
                launch {
                    delay(NONE_AFTER_MILLIS)
                    synchronized(networks) { if (networks.isEmpty()) trySend(WifiReading.NotConnected) }
                }
            }
            awaitClose { manager.unregisterNetworkCallback(registered) }
        }.distinctUntilChanged()

    /** The Wi-Fi's name in [capabilities] of one of its networks, if Android tells it. */
    private fun nameIn(capabilities: NetworkCapabilities): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ssidOf((capabilities.transportInfo as? WifiInfo)?.ssid)
        } else {
            connectedSsid()
        }

    // Android 10 and 11 only: a network's transport info holds its Wi-Fi from Android 12 on, which replaced this.
    @Suppress("DEPRECATION")
    private fun connectedSsid(): String? = ssidOf(wifi?.connectionInfo?.ssid)
}

/** Asks Android 12+ to hand [callback] the Wi-Fi's name, which it gives only to apps with precise location. */
@RequiresApi(Build.VERSION_CODES.S)
internal class WithName(
    private val callback: ConnectivityManager.NetworkCallback,
) : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
    override fun onCapabilitiesChanged(
        network: Network,
        networkCapabilities: NetworkCapabilities,
    ) = callback.onCapabilitiesChanged(network, networkCapabilities)

    override fun onLost(network: Network) = callback.onLost(network)
}

/** What the Wi-Fi networks the phone is on say, by their [names]: the first name Android told, if any. */
internal fun readingOf(names: Collection<String?>): WifiReading =
    when {
        names.isEmpty() -> WifiReading.NotConnected
        else -> names.firstNotNullOfOrNull { it }?.let(WifiReading::Connected) ?: WifiReading.Unknown
    }

/**
 * "Office" from Android's "\"Office\""; null for its "<unknown ssid>" and for a missing or empty name. A name that
 * isn't text comes as hex digits without quotes, and stays so.
 */
internal fun ssidOf(raw: String?): String? {
    if (raw == null || raw == UNKNOWN_SSID) return null
    val quoted = raw.length >= 2 && raw.startsWith('"') && raw.endsWith('"')
    return (if (quoted) raw.substring(1, raw.length - 1) else raw).ifEmpty { null }
}

/** What Android says instead of a name it doesn't tell. */
private const val UNKNOWN_SSID = "<unknown ssid>"

private const val CURRENT_TIMEOUT_MILLIS = 2_000L

/**
 * Android reports a Wi-Fi the phone is on within milliseconds of registering: after this long without one, there is
 * none. Long enough for a busy phone, short enough to say so at once.
 */
private const val NONE_AFTER_MILLIS = 1_000L

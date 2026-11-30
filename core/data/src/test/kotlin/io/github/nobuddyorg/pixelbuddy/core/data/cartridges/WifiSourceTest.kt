package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import android.Manifest
import android.app.Application
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowConnectivityManager
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.shadows.ShadowWifiInfo
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * The Wi-Fi the phone is on (#102): only with precise location and location on, followed only while collected, and
 * on Android 10 and 11 too.
 */
@OptIn(ExperimentalCoroutinesApi::class) // Virtual time (runCurrent, advanceTimeBy) is still experimental.
@RunWith(AndroidJUnit4::class)
class WifiSourceTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val callbacks get() = shadowOf(connectivity).networkCallbacks

    private fun allow(
        precise: Boolean = true,
        locationOn: Boolean = true,
    ) {
        if (precise) shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        shadowOf(app.getSystemService(LocationManager::class.java)).setLocationEnabled(locationOn)
    }

    /**
     * A network of [transport]; a Wi-Fi with its info, if [withInfo], named [ssid] (Android puts it in quotes) or
     * without a name, as Android hides it.
     */
    private fun capabilities(
        transport: Int = NetworkCapabilities.TRANSPORT_WIFI,
        ssid: String? = null,
        withInfo: Boolean = ssid != null,
    ): NetworkCapabilities {
        val capabilities = ShadowNetworkCapabilities.newInstance()
        shadowOf(capabilities).addTransportType(transport)
        if (withInfo) {
            val info = ShadowWifiInfo.newInstance()
            if (ssid != null) shadowOf(info).setSSID(ssid)
            shadowOf(capabilities).setTransportInfo(info)
        }
        return capabilities
    }

    /** The phone's network now, before anything is followed. */
    private fun activeIs(transport: Int) {
        shadowOf(connectivity).setNetworkCapabilities(connectivity.activeNetwork, capabilities(transport))
    }

    @Test
    fun `names come without Android's quotes, unknown and empty ones are none, others stay as they are`() {
        assertEquals("Office", ssidOf("\"Office\""))
        assertEquals("Café \"5G\"", ssidOf("\"Café \"5G\"\""))
        assertEquals("4f6666696365", ssidOf("4f6666696365"))
        assertNull(ssidOf("<unknown ssid>"))
        assertNull(ssidOf("\"\""))
        assertNull(ssidOf(""))
        assertNull(ssidOf(null))
    }

    @Test
    fun `several Wi-Fi networks say the first name Android told, none without a name`() {
        assertEquals(WifiReading.NotConnected, readingOf(emptyList()))
        assertEquals(WifiReading.Unknown, readingOf(listOf(null)))
        assertEquals(WifiReading.Connected("Office"), readingOf(listOf(null, "Office", "Lab")))
    }

    @Test
    fun `without precise location or with location off, the Wi-Fi is unknown and nothing is followed`() =
        runTest {
            val source = PlatformWifiSource(app)
            allow(precise = false)
            assertEquals(WifiReading.Unknown, source.readings().first())
            assertEquals(emptySet(), callbacks)

            allow(locationOn = false)
            assertEquals(WifiReading.Unknown, source.current())
            assertEquals(emptySet(), callbacks)
        }

    @Test
    fun `with them, the Wi-Fi is followed while collected, and nothing after`() =
        runTest {
            allow()
            activeIs(NetworkCapabilities.TRANSPORT_CELLULAR)
            val readings = mutableListOf<WifiReading>()
            val collecting =
                launch(UnconfinedTestDispatcher(testScheduler)) { PlatformWifiSource(app).readings().toList(readings) }
            runCurrent()
            val callback = callbacks.single()
            assertIs<WithName>(callback)
            // Android may still report a Wi-Fi: only a moment without one says there is none.
            advanceTimeBy(999)
            assertEquals(emptyList(), readings)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf<WifiReading>(WifiReading.NotConnected), readings)

            val office = ShadowNetwork.newInstance(7)
            callback.onCapabilitiesChanged(office, capabilities(ssid = "Office"))
            // A new signal strength, the same Wi-Fi: no new reading.
            callback.onCapabilitiesChanged(office, capabilities(ssid = "Office"))
            callback.onCapabilitiesChanged(office, capabilities(withInfo = true))
            callback.onLost(office)
            runCurrent()

            assertEquals(
                listOf(
                    WifiReading.NotConnected,
                    WifiReading.Connected("Office"),
                    WifiReading.Unknown,
                    WifiReading.NotConnected,
                ),
                readings,
            )
            collecting.cancel()
            runCurrent()
            assertEquals(emptySet(), callbacks)
        }

    @Test
    fun `a Wi-Fi that isn't the phone's default network is the one it is on`() =
        runTest {
            // E.g. a Wi-Fi without internet, or before its sign-in page: the phone keeps using mobile data.
            allow()
            activeIs(NetworkCapabilities.TRANSPORT_CELLULAR)
            val source = PlatformWifiSource(app)
            val office = ShadowNetwork.newInstance(5)
            val first = async(UnconfinedTestDispatcher(testScheduler)) { source.current() }
            runCurrent()
            callbacks.single().onCapabilitiesChanged(office, capabilities(ssid = "Office"))
            assertEquals(WifiReading.Connected("Office"), first.await())

            val readings = mutableListOf<WifiReading>()
            val collecting = launch(UnconfinedTestDispatcher(testScheduler)) { source.readings().toList(readings) }
            runCurrent()
            callbacks.single().onCapabilitiesChanged(office, capabilities(ssid = "Office"))
            advanceTimeBy(5_000)
            // Never "on no Wi-Fi" first.
            assertEquals(listOf<WifiReading>(WifiReading.Connected("Office")), readings)
            collecting.cancel()
        }

    @Test
    fun `on a Wi-Fi as it starts, the first reading is its name`() =
        runTest {
            allow()
            activeIs(NetworkCapabilities.TRANSPORT_WIFI)
            val source = PlatformWifiSource(app)
            val first = async(UnconfinedTestDispatcher(testScheduler)) { source.current() }
            runCurrent()

            // However long Android takes to report it, the phone is on a Wi-Fi.
            advanceTimeBy(1_500)
            callbacks.single().onCapabilitiesChanged(ShadowNetwork.newInstance(3), capabilities(ssid = "Home"))

            assertEquals(WifiReading.Connected("Home"), first.await())
            runCurrent()
            assertEquals(emptySet(), callbacks)
        }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun `on Android 10 and 11, the name is the Wi-Fi the phone is on, as Android's Wi-Fi tells it`() =
        runTest {
            allow()
            activeIs(NetworkCapabilities.TRANSPORT_WIFI)
            val info = ShadowWifiInfo.newInstance()
            shadowOf(info).setSSID("Office")
            shadowOf(app.getSystemService(WifiManager::class.java)).setConnectionInfo(info)
            val first = async(UnconfinedTestDispatcher(testScheduler)) { PlatformWifiSource(app).current() }
            runCurrent()

            val callback = callbacks.single()
            // Asking for the name in the callback needs Android 12.
            assertFalse(callback is WithName)
            // A network's capabilities hold no name there.
            callback.onCapabilitiesChanged(ShadowNetwork.newInstance(3), capabilities())

            assertEquals(WifiReading.Connected("Office"), first.await())
        }

    @Test
    @Config(shadows = [RefusingConnectivityManager::class])
    fun `a callback Android refuses by mistake leaves the Wi-Fi unknown`() =
        runTest {
            allow()
            val source = PlatformWifiSource(app)

            assertEquals(WifiReading.Unknown, source.current())
            assertEquals(listOf<WifiReading>(WifiReading.Unknown), source.readings().take(1).toList())
            assertEquals(emptySet(), callbacks)
        }
}

/** Android 11's mistake (#102): a network callback refused with "Package android does not belong to …". */
@Implements(ConnectivityManager::class)
class RefusingConnectivityManager : ShadowConnectivityManager() {
    @Implementation
    override fun registerNetworkCallback(
        request: NetworkRequest,
        networkCallback: ConnectivityManager.NetworkCallback,
    ): Unit = throw SecurityException("Package android does not belong to 10123")
}

package io.github.nobuddyorg.pixelbuddy

import android.Manifest
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.nfc.NfcAdapter
import android.os.SystemClock
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTag
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTriggerWatch
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.flowKey
import io.github.nobuddyorg.pixelbuddy.core.testing.flowLabel
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.shadows.ShadowToast
import org.robolectric.shadows.ShadowWifiInfo
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals

/**
 * Cartridges that go in by themselves (#102, #295), through the app's own wiring: the phone's Wi-Fi and where it is,
 * as Android reports them to the app, and an NFC tag held to it. Home must show what is in afterwards, and the rule
 * the settings state: "One you pick by hand stays until the next one goes in by itself."
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = FlowApp::class, qualifiers = S24)
class CartridgeTriggerFlowsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow = AppFlow(compose)

    private val connectivity = flow.app.getSystemService(ConnectivityManager::class.java)
    private val locations = flow.app.getSystemService(LocationManager::class.java)

    @Before
    fun allowPreciseLocation() {
        shadowOf(flow.app).grantPermissions(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )
        shadowOf(locations).setLocationEnabled(true)
        // Locations from minutes ago need a phone that has been on that long.
        SystemClock.setCurrentTimeMillis(TimeUnit.HOURS.toMillis(10))
        // On the mobile network as home comes on screen.
        shadowOf(connectivity).setNetworkCapabilities(connectivity.activeNetwork, capabilities(null))
    }

    // Work for the office's Wi-Fi or place, Night picked by hand: each brings its own favorites.
    private val work =
        Cartridge("00000000000000a1", "Work", CartridgeContent(apps = CartridgeApps(favorites = listOf(flowKey(6)))))
    private val night =
        Cartridge("00000000000000b2", "Night", CartridgeContent(apps = CartridgeApps(favorites = listOf(flowKey(9)))))

    private val usual = Settings(setup = SetupStep.Done, favorites = (1..3).map(::flowKey))

    private fun favorites() = (1..10).map(::flowLabel).filter { flow.shows(it) }

    /** Home shows [cartridge] in the slot (null: none) and its favorites, or the usual ones. */
    private fun homeShows(cartridge: Cartridge?): Boolean {
        val expected = (cartridge?.content?.apps?.favorites ?: usual.favorites).map { flowLabel(it.number) }
        return flow.shows(cartridge?.let { "Cartridge: ${it.name}" } ?: "No cartridge") && favorites() == expected
    }

    private val io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey.number get() =
        packageName.substringAfterLast("app").toInt()

    // The Wi-Fi, as Android tells it to the callback home registers.

    private val office = ShadowNetwork.newInstance(7)

    private fun capabilities(ssid: String?): NetworkCapabilities {
        val capabilities = ShadowNetworkCapabilities.newInstance()
        if (ssid == null) {
            shadowOf(capabilities).addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
        } else {
            shadowOf(capabilities).addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            shadowOf(capabilities).setTransportInfo(ShadowWifiInfo.newInstance().also { shadowOf(it).setSSID(ssid) })
        }
        return capabilities
    }

    private fun wifiCallback(): ConnectivityManager.NetworkCallback {
        flow.waitFor("home following the Wi-Fi") { shadowOf(connectivity).networkCallbacks.isNotEmpty() }
        return shadowOf(connectivity).networkCallbacks.single()
    }

    /** The phone joins the Wi-Fi [ssid], and stays on it long enough to count. */
    private fun join(ssid: String) {
        val callback = wifiCallback()
        compose.runOnUiThread { callback.onCapabilitiesChanged(office, capabilities(ssid)) }
        steady()
    }

    /** The phone leaves the Wi-Fi, for long enough to count. */
    private fun leave() {
        val callback = wifiCallback()
        compose.runOnUiThread { callback.onLost(office) }
        steady()
    }

    private fun steady() {
        compose.mainClock.advanceTimeBy(CartridgeTriggerWatch.STEADY.inWholeMilliseconds + 1_000)
        compose.waitForIdle()
    }

    private fun slot(choice: String) {
        val loaded = flow.stored.cartridges.current
        compose.onNodeWithContentDescription(loaded?.let { "Cartridge: ${it.label}" } ?: "No cartridge").performClick()
        compose.onNodeWithText("► $choice").performClick()
    }

    @Test
    fun `the office's Wi-Fi puts Work in and takes it out, but not one picked by hand meanwhile`() {
        flow.store {
            usual.copy(
                cartridges = CartridgeSettings(list = listOf(work.copy(wifi = listOf("Office")), night)),
            )
        }
        flow.openHome()
        steady()
        assertEquals(true, homeShows(null))

        join("Office")
        flow.waitFor("Work in by its Wi-Fi") { homeShows(work) }
        assertEquals(CartridgeCause.Wifi, flow.stored.cartridges.cause)
        // The settings say why it is in.
        compose.onNodeWithContentDescription("Cartridge: Work").performTouchInput { longClick() }
        flow.openSettings(checkNotNull(flow.startedFromHome()))
        flow.waitFor("the slot's page") { flow.showsText("Put in by its Wi-Fi") }
        flow.closeSettings()

        // Picked by hand: it stays as the phone leaves the Wi-Fi.
        slot("Night")
        flow.waitFor("Night in") { homeShows(night) }
        leave()
        assertEquals(true, homeShows(night))

        // Joining again is the newest change: Work again, and out with the Wi-Fi.
        join("Office")
        flow.waitFor("Work in again") { homeShows(work) }
        leave()
        flow.waitFor("the usual setup") { homeShows(null) }
        assertEquals(usual.favorites, flow.stored.favorites)
    }

    /** Where Android last saw the phone, a minute ago, 30 m off. */
    private fun at(
        latitude: Double,
        longitude: Double,
    ) {
        val location =
            Location(LocationManager.NETWORK_PROVIDER).apply {
                this.latitude = latitude
                this.longitude = longitude
                accuracy = 30f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() - TimeUnit.MINUTES.toNanos(1)
            }
        shadowOf(locations).simulateLocation(location)
    }

    @Test
    fun `arriving at the office puts Work in as home shows, the Wi-Fi goes first, leaving takes it out`() {
        val office = CartridgePlace(52.52, 13.405)
        flow.store {
            usual.copy(
                cartridges =
                    CartridgeSettings(
                        list = listOf(work.copy(place = office), night.copy(wifi = listOf("Home"))),
                    ),
            )
        }
        at(52.52, 13.405)
        flow.openHome()
        steady()
        flow.waitFor("Work in by its place") { homeShows(work) }
        assertEquals(CartridgeCause.Place, flow.stored.cartridges.cause)

        // At the office, on the Wi-Fi of Night: the Wi-Fi goes first.
        join("Home")
        flow.waitFor("Night in by its Wi-Fi") { homeShows(night) }
        // Off it, still at the office: Work again, by its place.
        leave()
        flow.waitFor("Work in by its place again") { homeShows(work) }

        // Away while the settings are open: out once home shows again.
        flow.openSettings()
        at(52.60, 13.405)
        flow.closeSettings()
        steady()
        flow.waitFor("the usual setup") { homeShows(null) }
    }

    @Test
    fun `an NFC tag held to the phone puts its cartridge in by hand, over one its Wi-Fi put in`() {
        flow.store {
            usual.copy(
                cartridges = CartridgeSettings(list = listOf(work.copy(wifi = listOf("Office")), night)),
            )
        }
        flow.openHome()
        steady()
        join("Office")
        flow.waitFor("Work in by its Wi-Fi") { homeShows(work) }

        val tag =
            Intent(NfcAdapter.ACTION_NDEF_DISCOVERED)
                .setType(CartridgeTag.MIME_TYPE)
                .putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, arrayOf(CartridgeTag.message(night.id, flow.app.packageName)))
        Robolectric.buildActivity(CartridgeTagActivity::class.java, tag).create()

        flow.waitFor("Night in by its tag") { homeShows(night) }
        flow.waitFor("the toast") { ShadowToast.getTextOfLatestToast() == "Night is in" }
        assertEquals(CartridgeCause.Manual, flow.stored.cartridges.cause)
        // Picked by hand: leaving the Wi-Fi leaves it in.
        leave()
        assertEquals(true, homeShows(night))
    }
}

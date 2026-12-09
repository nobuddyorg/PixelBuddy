package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.Manifest
import android.app.Application
import android.content.Intent
import android.location.LocationManager
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.WifiReading
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.WifiSource
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A cartridge's Wi-Fi in its editor (#102): adding the one the phone is on, and asking for precise location first. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class CartridgeWifiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private val work = Cartridge("00000000000000a1", "Work", CartridgeContent(look = CartridgeLook(sky = Sky.Ocean)))
    private val night = Cartridge("00000000000000b2", "Night")

    private val settings = MutableStateFlow(Settings(cartridges = CartridgeSettings(list = listOf(work, night))))

    private val cartridges get() = settings.value.cartridges

    /** The Wi-Fi the phone is on, as a test sets it. */
    private val wifi =
        object : WifiSource {
            val now = MutableStateFlow<WifiReading>(WifiReading.Connected("Office"))

            override fun readings(): Flow<WifiReading> = now
        }

    /** Android's permission question, answered with [granted]: what the user allows there. */
    private val android =
        object : ActivityResultRegistry() {
            val asked = mutableListOf<List<String>>()
            var granted = emptyList<String>()

            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                val permissions = (input as? Array<*>)?.map { it.toString() }.orEmpty()
                asked += permissions
                if (granted.isNotEmpty()) shadowOf(app).grantPermissions(*granted.toTypedArray())
                dispatchResult(requestCode, permissions.associateWith { it in granted })
            }
        }

    private fun locationOn(on: Boolean) =
        shadowOf(app.getSystemService(LocationManager::class.java)).setLocationEnabled(on)

    private fun showEditor(page: SettingsPage = SettingsPage.CartridgeEditor) {
        locationOn(true)
        compose.setContent {
            val owner =
                object : ActivityResultRegistryOwner {
                    override val activityResultRegistry = android
                }
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                SettingsRoute(
                    store = CrashReportStore(folder.root),
                    appVersion = "1.2.3",
                    settings = settings,
                    onUpdate = { change -> settings.value = change(settings.value) },
                    ioDispatcher = Dispatchers.Unconfined,
                    startPage = if (page == SettingsPage.CartridgeEditor) SettingsPage.Cartridges else page,
                    wifiSource = wifi,
                )
            }
        }
        if (page == SettingsPage.CartridgeEditor) compose.onNodeWithText("Work").performScrollTo().performClick()
    }

    private fun add() = compose.onNodeWithText("► Add the Wi-Fi you're on").performScrollTo().performClick()

    private val question get() = compose.onNodeWithText("Allow precise location?")

    private fun nextStartedActivity(): Intent? = shadowOf(app).nextStartedActivity

    @Test
    fun `with precise location, the Wi-Fi the phone is on is added at once`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        showEditor()

        add()

        assertEquals(listOf("Office"), cartridges.cartridge(work.id)?.wifi)
        question.assertDoesNotExist()
        assertEquals(emptyList(), android.asked)
        compose.onNodeWithText("Office").performScrollTo().assertIsDisplayed()
        // Only a change: no cartridge goes in from here, home does that.
        assertNull(cartridges.loaded)
    }

    @Test
    fun `without it, PixelBuddy says why first, then Android asks for precise and approximate location together`() {
        showEditor()

        add()
        question.assertIsDisplayed()
        compose.onNodeWithText("never in the background", substring = true).assertIsDisplayed()
        assertEquals(emptyList(), android.asked)

        android.granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        compose.onNodeWithText("► Agree and continue").performScrollTo().performClick()

        assertEquals(
            listOf(listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)),
            android.asked,
        )
        question.assertDoesNotExist()
        assertEquals(listOf("Office"), cartridges.cartridge(work.id)?.wifi)
    }

    @Test
    fun `No, thanks and Back ask Android nothing, and the way to allow it stays`() {
        showEditor()

        add()
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()
        question.assertDoesNotExist()
        compose
            .onNodeWithText("Android tells PixelBuddy the Wi-Fi's name only with precise location.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("► Allow precise location").performScrollTo().performClick()
        question.assertIsDisplayed()
        Espresso.pressBack()
        question.assertDoesNotExist()

        assertEquals(emptyList(), android.asked)
        assertEquals(emptyList(), cartridges.cartridge(work.id)?.wifi)
        // Still on the editor.
        compose.onNodeWithText("► Delete cartridge").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `only approximate location says why the name needs precise, and opens App info`() {
        showEditor()
        add()
        android.granted = listOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        compose.onNodeWithText("► Agree and continue").performScrollTo().performClick()

        assertEquals(emptyList(), cartridges.cartridge(work.id)?.wifi)
        compose
            .onNodeWithText("Only approximate location is allowed", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("► Open App info").performScrollTo().performClick()
        val opened = nextStartedActivity()
        assertEquals(ACTION_APPLICATION_DETAILS_SETTINGS, opened?.action)
        assertEquals(app.packageName, opened?.data?.schemeSpecificPart)
    }

    @Test
    fun `a no from Android points to App info, and allowed there, the Wi-Fi can be added`() {
        showEditor()
        add()
        compose.onNodeWithText("► Agree and continue").performScrollTo().performClick()

        compose.onNodeWithText("Location isn't allowed", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("► Open App info").performScrollTo().assertIsDisplayed()

        // Allowed in App info, then back.
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        compose.onNodeWithText("Location isn't allowed", substring = true).assertDoesNotExist()
        add()
        assertEquals(listOf("Office"), cartridges.cartridge(work.id)?.wifi)
    }

    @Test
    fun `not on a Wi-Fi, a hidden name and location off say what to do`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        showEditor()

        wifi.now.value = WifiReading.NotConnected
        add()
        compose
            .onNodeWithText("The phone isn't on a Wi-Fi. Connect to it first, then add it.")
            .performScrollTo()
            .assertIsDisplayed()

        wifi.now.value = WifiReading.Unknown
        add()
        compose
            .onNodeWithText("Android didn't tell the Wi-Fi's name. Try again in a moment.")
            .performScrollTo()
            .assertIsDisplayed()

        locationOn(false)
        wifi.now.value = WifiReading.Connected("Office")
        add()
        compose
            .onNodeWithText("Location is off, and without it Android doesn't tell the Wi-Fi's name.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("► Turn on location").performScrollTo().performClick()
        assertEquals(ACTION_LOCATION_SOURCE_SETTINGS, nextStartedActivity()?.action)
        assertEquals(emptyList(), cartridges.cartridge(work.id)?.wifi)
    }

    @Test
    fun `a Wi-Fi the cartridge has already says so, and what a try said goes once the settings show again`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        settings.value = settings.value.withCartridges { it.withWifi(work.id, "Office") }
        showEditor()

        add()
        compose.onNodeWithText("The Wi-Fi you're on is already here.").performScrollTo().assertIsDisplayed()
        assertEquals(listOf("Office"), cartridges.cartridge(work.id)?.wifi)

        wifi.now.value = WifiReading.NotConnected
        add()
        compose.onNodeWithText("The Wi-Fi you're on is already here.").assertDoesNotExist()
        val notOn = compose.onNodeWithText("The phone isn't on a Wi-Fi. Connect to it first, then add it.")
        notOn.performScrollTo().assertIsDisplayed()

        // Away to join the Wi-Fi, then back: what was true then may not be now.
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        notOn.assertDoesNotExist()
        compose.onNodeWithText("► Add the Wi-Fi you're on").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a Wi-Fi can be removed, and at four no more can be added`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        settings.value =
            settings.value.withCartridges { slot ->
                (1..Cartridge.MAX_WIFI).fold(slot) { it, n -> it.withWifi(work.id, "Net $n") }
            }
        showEditor()

        compose.onNodeWithText("► Add the Wi-Fi you're on").performScrollTo().assertIsNotEnabled()
        compose
            .onNodeWithText("That's the most Wi-Fi networks a cartridge keeps (4).")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Remove Net 2").performScrollTo().performClick()

        assertEquals(listOf("Net 1", "Net 3", "Net 4"), cartridges.cartridge(work.id)?.wifi)
        add()
        assertEquals(listOf("Net 1", "Net 3", "Net 4", "Office"), cartridges.cartridge(work.id)?.wifi)
    }

    @Test
    fun `the list says which cartridges go in by Wi-Fi, and the slot which one did`() {
        val now = Instant.parse("2026-11-30T10:00:00Z")
        settings.value =
            CartridgeSwitch.insert(
                settings.value.withCartridges { it.withWifi(work.id, "Office") },
                work.id,
                now,
                ZoneOffset.UTC,
                CartridgeCause.Wifi,
            )
        showEditor(SettingsPage.Cartridges)

        compose.onNodeWithText("Look · Wi-Fi").assertIsDisplayed()
        compose.onNodeWithText("Put in by its Wi-Fi").assertIsDisplayed()
        compose.onNodeWithText("► Eject").performClick()
        compose.onNodeWithText("Put in by its Wi-Fi").assertDoesNotExist()
    }

    @Test
    fun `the Wi-Fi section and its question are accessible`() {
        settings.value = settings.value.withCartridges { it.withWifi(work.id, "Office") }
        showEditor()
        compose.onNodeWithText("► Allow precise location").performScrollTo()
        compose.assertAccessible(48 * compose.density.density)
        add()
        compose.assertAccessible(48 * compose.density.density)
    }

    // Screenshots

    /** The editor with two Wi-Fi networks as [ui] says, at its end: [last] is the last button, in the test's language. */
    private fun showSection(
        ui: CartridgeWifiUi,
        last: String = "► Delete cartridge",
    ) {
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings =
                    settings.value.withCartridges {
                        it
                            .withWifi(
                                work.id,
                                "Office",
                            ).withWifi(work.id, "Office 5G")
                    },
                openCartridge = work.copy(wifi = listOf("Office", "Office 5G")),
                cartridgeWifi = ui,
            )
        compose.setContent { SettingsScreen(SettingsPage.CartridgeEditor, state, onAction = {}, zone = ZoneOffset.UTC) }
        compose.onNodeWithText(last).performScrollTo()
    }

    @Test
    fun `screenshot a cartridge's Wi-Fi`() {
        showSection(CartridgeWifiUi())
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_wifi.png")
    }

    @Test
    fun `screenshot a cartridge's Wi-Fi with only approximate location`() {
        showSection(CartridgeWifiUi(precise = false, approximate = true))
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_wifi_approximate.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot a cartridge's Wi-Fi in German`() {
        showSection(CartridgeWifiUi(precise = false, approximate = true), last = "► Kassette löschen")
        compose.onNodeWithText("WLAN").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Settings_de_cartridge_wifi.png")
    }

    @Test
    fun `screenshot the question before precise location`() {
        showEditor()
        add()
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_wifi_dialog.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the question before precise location in German`() {
        showEditor()
        compose.onNodeWithText("► Dein jetziges WLAN hinzufügen").performScrollTo().performClick()
        compose.onNodeWithText("Genauen Standort erlauben?").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_wifi_dialog_de.png")
    }
}

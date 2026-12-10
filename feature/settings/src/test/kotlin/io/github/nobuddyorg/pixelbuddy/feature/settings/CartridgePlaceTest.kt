package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.Manifest
import android.app.Application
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
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlaceFix
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlaceSource
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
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

/**
 * A cartridge's place in its editor (#102): saving where the phone is, its radius, and asking for precise location the
 * same way as for a Wi-Fi.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class CartridgePlaceTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private val work = Cartridge("00000000000000a1", "Work", CartridgeContent(look = CartridgeLook(sky = Sky.Ocean)))
    private val night = Cartridge("00000000000000b2", "Night")

    private val settings = MutableStateFlow(Settings(cartridges = CartridgeSettings(list = listOf(work, night))))

    private val cartridges get() = settings.value.cartridges

    /** Where the phone is, as a test sets it: a new fix, or one Android remembers. */
    private val places =
        object : PlaceSource {
            var fix: PlaceFix? = PlaceFix(GeoPoint(52.520_073_9, 13.404_954_2), 30f)
            var remembered: PlaceFix? = null

            /** Holds a new fix back until completed. */
            var finding: CompletableDeferred<Unit>? = null
            var fixes = 0

            override fun canRead() = true

            override fun remembered() = remembered

            override suspend fun fresh(): PlaceFix? {
                fixes++
                finding?.await()
                return fix
            }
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
                    placeSource = places,
                )
            }
        }
        if (page == SettingsPage.CartridgeEditor) compose.onNodeWithText("Work").performScrollTo().performClick()
    }

    private fun useHere() = compose.onNodeWithText("► Use where you are now").performScrollTo().performClick()

    private fun shows(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    private val question get() = compose.onNodeWithText("Allow precise location?")

    /** The office, as saved: to 4 decimals, about 11 m. */
    private val office = CartridgePlace(52.5201, 13.405)

    @Test
    fun `with precise location, where the phone is is saved, and its radius can be changed`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        showEditor()

        useHere()

        assertEquals(office, cartridges.cartridge(work.id)?.place)
        question.assertDoesNotExist()
        assertEquals(emptyList(), android.asked)
        shows("Within 250 m of the place you saved")
        // Only a change: no cartridge goes in from here, home does that.
        assertNull(cartridges.loaded)

        // The chips fully on screen: the button under them too.
        compose.onNodeWithText("► Remove place").performScrollTo()
        compose.onNodeWithText("1 km").performClick()
        assertEquals(office.copy(radiusMeters = 1000), cartridges.cartridge(work.id)?.place)
        shows("Within 1 km of the place you saved")
        compose.onNodeWithText("1 km").assertIsSelected()
        compose.onNodeWithText("► Remove place").performScrollTo()
        compose.onNodeWithText("100 m").performClick()
        assertEquals(100, cartridges.cartridge(work.id)?.place?.radiusMeters)
    }

    @Test
    fun `a place can be removed, and saved again`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        settings.value = settings.value.withCartridges { it.withPlace(work.id, office.copy(radiusMeters = 500)) }
        showEditor()

        shows("Within 500 m of the place you saved")
        compose.onNodeWithText("► Remove place").performScrollTo().performClick()

        assertNull(cartridges.cartridge(work.id)?.place)
        useHere()
        assertEquals(office, cartridges.cartridge(work.id)?.place)
    }

    @Test
    fun `a place from a file shows with the radius home counts with`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        // As from a file (#21): not cleaned up as it was saved.
        settings.value =
            settings.value.withCartridges { it.withCartridge(work.copy(place = office.copy(radiusMeters = 300))) }
        showEditor()

        shows("Within 250 m of the place you saved")
        compose.onNodeWithText("► Remove place").performScrollTo()
        compose.onNodeWithText("250 m").assertIsSelected()
    }

    @Test
    fun `while it looks, the page says so, and a fix nowhere near enough isn't saved`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val finding = CompletableDeferred<Unit>()
        places.finding = finding
        showEditor()

        useHere()
        shows("Finding where you are…")
        compose.onNodeWithText("► Use where you are now").assertIsNotEnabled()
        places.fix = places.fix?.copy(accuracyMeters = 800f)
        finding.complete(Unit)
        compose.waitForIdle()

        shows("Couldn't find where you are closely enough. Try again in a moment, outdoors or near a window.")
        compose.onNodeWithText("Finding where you are…").assertDoesNotExist()
        assertNull(cartridges.cartridge(work.id)?.place)
    }

    @Test
    fun `without a new fix, a location Android remembers is saved, and without either the page says so`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        places.fix = null
        showEditor()

        useHere()
        shows("Couldn't find where you are closely enough. Try again in a moment, outdoors or near a window.")

        places.remembered = PlaceFix(GeoPoint(52.52, 13.405), 120f)
        useHere()
        assertEquals(CartridgePlace(52.52, 13.405), cartridges.cartridge(work.id)?.place)
        // What a try said goes once the settings show again.
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        compose.onNodeWithText("Couldn't find", substring = true).assertDoesNotExist()
    }

    @Test
    fun `without precise location, PixelBuddy says why first, then Android asks, then the place is found`() {
        showEditor()

        useHere()
        question.assertIsDisplayed()
        compose.onNodeWithText("arrives at its place", substring = true).assertIsDisplayed()
        assertEquals(0, places.fixes)

        android.granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        compose.onNodeWithText("► Agree and continue").performScrollTo().performClick()

        assertEquals(
            listOf(listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)),
            android.asked,
        )
        question.assertDoesNotExist()
        compose.waitForIdle()
        assertEquals(office, cartridges.cartridge(work.id)?.place)
    }

    @Test
    fun `No, thanks asks Android nothing, and the way to allow it shows at the place`() {
        showEditor()

        useHere()
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()

        question.assertDoesNotExist()
        shows("A place needs precise location: approximate location can be kilometers off.")
        compose.onNodeWithText("► Allow precise location").performScrollTo().performClick()
        question.assertIsDisplayed()
        assertEquals(emptyList(), android.asked)
        assertEquals(0, places.fixes)
    }

    @Test
    fun `only approximate location, or none, says why a place needs precise, and opens App info`() {
        showEditor()
        useHere()
        android.granted = listOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        compose.onNodeWithText("► Agree and continue").performScrollTo().performClick()

        assertNull(cartridges.cartridge(work.id)?.place)
        shows(
            "Only approximate location is allowed, which can be kilometers off. In App info, turn on Permissions → " +
                "Location → Use precise location.",
        )
        compose.onNodeWithText("► Open App info").performScrollTo().performClick()
        val opened = shadowOf(app).nextStartedActivity
        assertEquals(ACTION_APPLICATION_DETAILS_SETTINGS, opened?.action)
        assertEquals(0, places.fixes)
    }

    @Test
    fun `a no from Android points to App info`() {
        showEditor()
        useHere()
        compose.onNodeWithText("► Agree and continue").performScrollTo().performClick()

        shows("Location isn't allowed. In App info, allow Permissions → Location, with Use precise location on.")
        compose.onNodeWithText("► Open App info").performScrollTo().assertIsDisplayed()
        assertEquals(0, places.fixes)
    }

    @Test
    fun `with location off, the page says so and opens Android's location settings`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        showEditor()
        locationOn(false)

        useHere()

        shows("Location is off, so PixelBuddy can't tell where you are.")
        compose.onNodeWithText("► Turn on location").performScrollTo().performClick()
        assertEquals(ACTION_LOCATION_SOURCE_SETTINGS, shadowOf(app).nextStartedActivity?.action)
        assertEquals(0, places.fixes)
        assertNull(cartridges.cartridge(work.id)?.place)
    }

    @Test
    fun `the list says which cartridges go in at their place, and the slot which one did`() {
        settings.value =
            CartridgeSwitch.insert(
                settings.value.withCartridges { it.withPlace(work.id, office) },
                work.id,
                Instant.parse("2026-11-30T10:00:00Z"),
                ZoneOffset.UTC,
                CartridgeCause.Place,
            )
        showEditor(SettingsPage.Cartridges)

        compose.onNodeWithText("Look · Place").assertIsDisplayed()
        compose.onNodeWithText("Put in by its place").assertIsDisplayed()
        compose.onNodeWithText("► Eject").performClick()
        compose.onNodeWithText("Put in by its place").assertDoesNotExist()
    }

    @Test
    fun `the place section is accessible`() {
        settings.value = settings.value.withCartridges { it.withPlace(work.id, office) }
        showEditor()
        compose.onNodeWithText("► Allow precise location").performScrollTo()
        compose.assertAccessible(48 * compose.density.density)
    }

    // Screenshots

    /**
     * The editor's Wi-Fi and place as [place] says, at the page's end, with Wi-Fi offered too: [last] is the last button,
     * in the test's language.
     */
    private fun showSection(
        place: CartridgePlace?,
        last: String = "► Delete cartridge",
    ) {
        val cartridge = work.copy(wifi = listOf("Office"), place = place)
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings = settings.value.withCartridges { it.withCartridge(cartridge) },
                openCartridge = cartridge,
                cartridgeWifi = CartridgeWifiUi(),
                cartridgePlace = CartridgePlaceUi(),
            )
        compose.setContent { SettingsScreen(SettingsPage.CartridgeEditor, state, onAction = {}, zone = ZoneOffset.UTC) }
        compose.onNodeWithText(last).performScrollTo()
    }

    @Test
    fun `screenshot a cartridge's place`() {
        showSection(office)
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_place.png")
    }

    @Test
    fun `screenshot a cartridge without a place`() {
        showSection(null)
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_place_none.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot a cartridge's place in German`() {
        showSection(office.copy(radiusMeters = 1000), last = "► Kassette löschen")
        compose.onNodeWithText("Im Umkreis von 1 km um den gespeicherten Ort").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Settings_de_cartridge_place.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot a cartridge without a place in German`() {
        showSection(null, last = "► Kassette löschen")
        compose.onNodeWithText("► Deinen jetzigen Ort verwenden").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Settings_de_cartridge_place_none.png")
    }
}

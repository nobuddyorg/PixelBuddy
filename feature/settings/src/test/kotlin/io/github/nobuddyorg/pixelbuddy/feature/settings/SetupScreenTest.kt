package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.home.HomeAppAccess
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RetroLevel
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class SetupScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val settings = MutableStateFlow(Settings())

    private val apps = listOf("Maps", "Signal", "Bahn", "Teams").map { launcherApp(it, work = it == "Teams") }

    private class FakeHomeApp(
        var isHome: Boolean,
    ) : HomeAppAccess {
        val roleDialog = Intent("test.REQUEST_HOME_ROLE")

        override fun isDefault() = isHome

        override fun requestIntents() = listOf(roleDialog)
    }

    private val berlin = WeatherPlace("Berlin", "Land Berlin", "Deutschland", 52.52, 13.41)

    /** Changing it starts the setup afresh, like a new process: only the stored settings are left. */
    private var process by mutableIntStateOf(0)

    private fun show(homeApp: HomeAppAccess = FakeHomeApp(isHome = false)) =
        compose.setContent {
            key(process) {
                SetupRoute(
                    settings = settings,
                    onUpdate = { change -> settings.value = change(settings.value) },
                    homeApp = homeApp,
                    apps = flowOf(apps),
                    searchPlaces = { listOf(berlin) },
                )
            }
        }

    /** System Back, once the screen shows the current step. */
    private fun back() {
        compose.waitForIdle()
        Espresso.pressBack()
        compose.waitForIdle()
    }

    private val step get() = settings.value.setup

    @Test
    fun `a new install starts with the home app`() {
        show()

        compose.onNodeWithText("SETUP · 1 OF 5").assertIsDisplayed()
        compose.onNodeWithText("► Make PixelBuddy the home app").assertIsDisplayed()
    }

    @Test
    fun `the home app step is skipped when PixelBuddy already is the home app`() {
        show(FakeHomeApp(isHome = true))

        compose.onNodeWithText("SETUP · 1 OF 4").assertIsDisplayed()
        compose.onNodeWithText("Favorites").assertIsDisplayed()
        assertEquals(SetupStep.Favorites, step)
        // There is no step to go back to.
        back()
        assertEquals(SetupStep.Favorites, step)
    }

    @Test
    fun `the home app is requested and the setup goes on once PixelBuddy is it`() {
        val homeApp = FakeHomeApp(isHome = false)
        show(homeApp)

        compose.onNodeWithText("► Make PixelBuddy the home app").performClick()
        val activity = shadowOf(compose.activity)
        val request = activity.nextStartedActivityForResult
        assertEquals(homeApp.roleDialog, request.intent)

        homeApp.isHome = true
        activity.receiveResult(request.intent, Activity.RESULT_OK, null)
        compose.waitForIdle()

        assertEquals(SetupStep.Favorites, step)
    }

    @Test
    fun `declining the home app explains how to change it later`() {
        show()

        compose.onNodeWithText("► Make PixelBuddy the home app").performClick()
        val activity = shadowOf(compose.activity)
        val request = activity.nextStartedActivityForResult
        activity.receiveResult(request.intent, Activity.RESULT_CANCELED, null)

        compose.onNodeWithText("You can change that later", substring = true).assertIsDisplayed()
        assertEquals(SetupStep.HomeApp, step)
        compose.onNodeWithText("► Not now").performClick()
        assertEquals(SetupStep.Favorites, step)
    }

    @Test
    fun `favorites are picked in order and can be unpicked`() {
        settings.value = Settings(setup = SetupStep.Favorites)
        show()

        compose.onNodeWithText("Signal").performClick()
        compose.onNodeWithText("Maps").performClick()
        compose.onNodeWithText("Teams (work)").performClick()
        assertEquals(listOf("Signal", "Maps", "Teams"), settings.value.favorites.map { key -> label(key) })
        compose.onNodeWithText("[2]").assertIsDisplayed()
        compose.onNodeWithText("Picked: 3").assertIsDisplayed()

        compose.onNodeWithText("Signal").performClick()
        assertEquals(listOf("Maps", "Teams"), settings.value.favorites.map { key -> label(key) })
        compose.onNodeWithText("Signal").assertIsOff()
        compose.onNodeWithText("Maps").assertIsOn()

        compose.onNodeWithText("► Next").performClick()
        assertEquals(SetupStep.Look, step)
    }

    private fun label(key: AppKey) = apps.single { it.key == key }.label

    @Test
    fun `Back goes to the step before`() {
        settings.value = Settings(setup = SetupStep.Weather)
        show()

        back()
        assertEquals(SetupStep.Look, step)
        back()
        assertEquals(SetupStep.Favorites, step)
        back()
        assertEquals(SetupStep.HomeApp, step)
    }

    @Test
    fun `a look is chosen at once and the setup goes on to the weather`() {
        settings.value = Settings(setup = SetupStep.Look)
        show()

        compose.onNodeWithText("Clean").performClick()

        assertEquals(SetupStep.Weather, step)
        assertEquals(RetroLevel.Clean, RetroLevel.of(settings.value))
        compose.onNodeWithText("No weather").assertIsDisplayed()
    }

    @Test
    fun `screenshot how retro`() {
        settings.value = Settings(setup = SetupStep.Look)
        show()
        compose.onRoot().captureRoboImage("Setup_look.png")
    }

    @Test
    fun `no weather goes on to how home works, with weather off (#276)`() {
        settings.value = Settings(setup = SetupStep.Weather)
        show()

        compose.onNodeWithText("No weather").performClick()

        assertEquals(SetupStep.HowItWorks, step)
        assertFalse(settings.value.weather.enabled)
    }

    @Test
    fun `a place goes on to how home works, with weather on (#276)`() {
        settings.value = Settings(setup = SetupStep.Weather)
        show()

        compose.onNodeWithText("Fixed place").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Berlin")
        compose.waitUntil(
            3_000,
        ) { compose.onAllNodesWithText("Land Berlin, Deutschland").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Land Berlin, Deutschland").performClick()

        assertEquals(SetupStep.HowItWorks, step)
        assertEquals(WeatherSettings(enabled = true, place = berlin), settings.value.weather)
    }

    @Test
    fun `Back from the place search returns to the weather step`() {
        settings.value = Settings(setup = SetupStep.Weather)
        show()

        compose.onNodeWithText("Fixed place").performClick()
        back()

        compose.onNodeWithText("No weather").assertIsDisplayed()
        assertEquals(SetupStep.Weather, step)
    }

    @Test
    fun `approximate location goes on to how home works once allowed (#276)`() {
        shadowOf(compose.activity.application).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        settings.value = Settings(setup = SetupStep.Weather)
        show()

        compose.onNodeWithText("Dynamic location").performClick()

        assertEquals(SetupStep.HowItWorks, step)
        assertTrue(settings.value.weather.enabled && settings.value.weather.approximateLocation)
    }

    @Test
    fun `the last step says how home works, as the gestures are set, and Done ends the setup (#276)`() {
        settings.value = Settings(setup = SetupStep.HowItWorks)
        show()

        compose.onNodeWithText("How home works").assertIsDisplayed()
        compose.onNodeWithText("• Swipe up: search apps, shortcuts and settings").assertIsDisplayed()
        compose.onNodeWithText("• Long press on empty space: these settings").assertIsDisplayed()
        settings.value = settings.value.copy(gestures = Gestures(swipeUp = GestureAction.Nothing))
        compose.onNodeWithText("• ▲ Search at the bottom: search apps, shortcuts and settings").assertIsDisplayed()
        compose.onNodeWithText("► Done").performClick()

        assertEquals(SetupStep.Done, step)
    }

    @Test
    fun `Keep as it is leaves an own look and goes on to the weather (#276)`() {
        val own =
            RetroLevel.Clean
                .applyTo(
                    Settings(),
                ).let { it.copy(appearance = it.appearance.copy(scanlines = true)) }
        settings.value = own.copy(setup = SetupStep.Look)
        show()

        compose.onNodeWithText("Keep as it is").performClick()

        assertEquals(SetupStep.Weather, step)
        assertEquals(own.copy(setup = SetupStep.Weather), settings.value)
    }

    @Test
    fun `screenshot how home works`() {
        settings.value = Settings(setup = SetupStep.HowItWorks)
        show()
        compose.onRoot().captureRoboImage("Setup_how.png")
    }

    @Test
    fun `skipping ends the setup from any step`() {
        show()

        compose.onNodeWithText("► Skip setup").performClick()

        assertEquals(SetupStep.Done, step)
        assertEquals(Settings(setup = SetupStep.Done), settings.value)
    }

    @Test
    fun `the setup goes on where it was after the process was killed`() {
        settings.value = Settings(setup = SetupStep.Favorites)
        show()
        compose.onNodeWithText("Bahn").performClick()
        compose.onNodeWithText("► Next").performClick()

        process++

        compose.onNodeWithText("SETUP · 3 OF 5").assertIsDisplayed()
        compose.onNodeWithText("How retro?").assertIsDisplayed()
        back()
        compose.onNodeWithText("Bahn").assertIsOn()
    }

    @Test
    fun `every setup step is accessible`() {
        show()
        SetupStep.entries.filter { it != SetupStep.Done }.forEach { step ->
            settings.value = settings.value.copy(setup = step)
            compose.waitForIdle()
            compose.assertAccessible(48 * compose.density.density)
        }
    }

    @Test
    fun `screenshot home app`() {
        show()
        compose.onRoot().captureRoboImage("Setup_home_app.png")
    }

    @Test
    fun `screenshot favorites`() {
        settings.value = Settings(setup = SetupStep.Favorites, favorites = listOf(apps[1].key, apps[0].key))
        show()
        compose.onRoot().captureRoboImage("Setup_favorites.png")
    }

    // The most common Android screen (360 × 800 dp, e.g. a Galaxy A with an HD+ screen): the first step's button shows
    // without scrolling.
    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `screenshot home app on the most common screen`() {
        show()
        compose.onNodeWithText("► Make PixelBuddy the home app").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Setup_home_app_360x800.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `screenshot favorites on the most common screen`() {
        settings.value = Settings(setup = SetupStep.Favorites, favorites = listOf(apps[1].key, apps[0].key))
        show()
        compose.onNodeWithText("Picked: 2").assertIsDisplayed()
        compose.onNodeWithText("► Next").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Setup_favorites_360x800.png")
    }

    @Test
    fun `screenshot weather`() {
        settings.value = Settings(setup = SetupStep.Weather)
        show()
        compose.onRoot().captureRoboImage("Setup_weather.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot German`() {
        settings.value = Settings(setup = SetupStep.Favorites, favorites = listOf(apps[2].key))
        show()
        compose.onNodeWithText("EINRICHTUNG · 2 VON 5").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Setup_de.png")
    }
}

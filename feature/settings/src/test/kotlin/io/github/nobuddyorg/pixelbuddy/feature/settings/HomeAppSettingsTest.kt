package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.home.HomeAppAccess
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The settings while PixelBuddy isn't the home app, and PixelBuddy's own row in its app list. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class HomeAppSettingsTest {
    // An activity of its own, for Android's answer and to move it to the background and back.
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val resources get() = ApplicationProvider.getApplicationContext<Application>().resources

    private class FakeHomeApp(
        var isHome: Boolean = false,
    ) : HomeAppAccess {
        val dialog = Intent("test.REQUEST_HOME_ROLE")
        val settings = Intent("test.DEFAULT_APPS_SETTINGS")

        override fun isDefault() = isHome

        override fun requestIntents() = listOf(dialog, settings)

        override fun changeIntents() = listOf(settings)
    }

    private val settings = MutableStateFlow(Settings())

    private fun showRoute(homeApp: HomeAppAccess? = FakeHomeApp()) =
        compose.setContent {
            SettingsRoute(
                store = CrashReportStore(folder.root),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                ioDispatcher = Dispatchers.Unconfined,
                homeApp = homeApp,
            )
        }

    private val row = "Make PixelBuddy your home app"

    private fun offered() = compose.onAllNodesWithText(row).fetchSemanticsNodes().isNotEmpty()

    private val activity get() = shadowOf(compose.activity)

    @Test
    fun `while PixelBuddy isn't the home app, the main page offers it first and asks Android`() {
        val homeApp = FakeHomeApp()
        showRoute(homeApp)

        compose.onNodeWithText("The Home button still opens another app").assertIsDisplayed()
        compose.onNodeWithText(row).performClick()

        assertEquals(homeApp.dialog, activity.nextStartedActivityForResult.intent)
    }

    @Test
    fun `back from the dialog without the role, the next tap opens Android's settings`() {
        val homeApp = FakeHomeApp()
        showRoute(homeApp)
        compose.onNodeWithText(row).performClick()
        activity.receiveResult(activity.nextStartedActivityForResult.intent, Activity.RESULT_CANCELED, null)

        compose.onNodeWithText(row).performClick()

        assertEquals(homeApp.settings, activity.nextStartedActivityForResult.intent)
    }

    @Test
    fun `back from the dialog as the home app, the row is gone`() {
        val homeApp = FakeHomeApp()
        showRoute(homeApp)
        compose.onNodeWithText(row).performClick()

        homeApp.isHome = true
        activity.receiveResult(activity.nextStartedActivityForResult.intent, Activity.RESULT_OK, null)

        compose.waitUntil { !offered() }
    }

    @Test
    fun `back from Android's settings as the home app, the row is gone`() {
        val homeApp = FakeHomeApp()
        showRoute(homeApp)
        assertTrue(offered())

        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        homeApp.isHome = true
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        compose.waitUntil { !offered() }
        compose.onNodeWithText("Colours & effects").assertIsDisplayed()
    }

    @Test
    fun `as the home app there is no such row`() {
        showRoute(FakeHomeApp(isHome = true))

        compose.onNodeWithText("Colours & effects").assertIsDisplayed()
        assertFalse(offered())
    }

    @Test
    fun `as the home app the main page offers another one, through Android's choice (#276)`() {
        val homeApp = FakeHomeApp(isHome = true)
        showRoute(homeApp)

        compose.onNodeWithText("Use another home app").performScrollTo().performClick()

        val started = activity.nextStartedActivityForResult.intent
        assertEquals(homeApp.settings, started)
        homeApp.isHome = false
        activity.receiveResult(started, Activity.RESULT_OK, null)
        compose.waitUntil { offered() }
        assertTrue(compose.onAllNodesWithText("Use another home app").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `where that isn't asked there is no such row`() {
        showRoute(homeApp = null)

        compose.onNodeWithText("Colours & effects").assertIsDisplayed()
        assertFalse(offered())
    }

    @Test
    fun `the search finds it by its words, and a tap there asks Android`() {
        val homeApp = FakeHomeApp()
        showRoute(homeApp)

        compose.onNode(hasSetTextAction()).performTextInput("launcher")
        compose.onNodeWithText("Colours & effects").assertDoesNotExist()
        compose.onNodeWithText(row).performClick()

        assertEquals(homeApp.dialog, activity.nextStartedActivityForResult.intent)
    }

    @Test
    fun `in the setup too, once the dialog came back without the role, the next tap opens Android's settings`() {
        val homeApp = FakeHomeApp()
        compose.setContent { SetupRoute(settings = settings, onUpdate = {}, homeApp = homeApp) }
        compose.onNodeWithText("► Make PixelBuddy the home app").performClick()
        assertEquals(homeApp.dialog, activity.nextStartedActivityForResult.intent)
        activity.receiveResult(homeApp.dialog, Activity.RESULT_CANCELED, null)

        compose.onNodeWithText("► Make PixelBuddy the home app").performClick()

        assertEquals(homeApp.settings, activity.nextStartedActivityForResult.intent)
    }

    private fun find(
        query: String,
        isDefaultHome: Boolean?,
    ): List<SettingsSearchItem> {
        val state = SettingsState(appVersion = "1.2.3", isDefaultHome = isDefaultHome)
        return searchSettings(searchItems(SettingsMenu, resources, mainPageActions(state)), query)
    }

    @Test
    fun `the search finds the row only while PixelBuddy isn't the home app`() {
        val found = find("default launcher", isDefaultHome = false).first()

        assertEquals(row, found.label)
        assertEquals("Settings", found.path)
        assertEquals(SettingsAction.MakeHomeApp, found.action)
        assertEquals(SettingsAction.MakeHomeApp, find("home app", isDefaultHome = false).first().action)
        assertTrue(find("default launcher", isDefaultHome = true).none { it.action == SettingsAction.MakeHomeApp })
        assertTrue(find("default launcher", isDefaultHome = null).none { it.action == SettingsAction.MakeHomeApp })
        assertEquals(SettingsAction.UseAnotherHomeApp, find("default launcher", isDefaultHome = true).first().action)
    }

    @Test
    @Config(qualifiers = "+de")
    fun `in German it is found by German words`() {
        assertEquals("PixelBuddy als Startbildschirm festlegen", find("Standard", isDefaultHome = false).first().label)
        assertTrue(find("Startbildschirm", isDefaultHome = false).any { it.action == SettingsAction.MakeHomeApp })
        assertEquals(SettingsAction.MakeHomeApp, find("Home-Taste", isDefaultHome = false).first().action)
    }

    @Test
    fun `the main page with the row is accessible`() {
        showRoute()

        compose.onNodeWithText(row).assertIsDisplayed()
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the main page with the row in German`() {
        showRoute()

        compose.onNodeWithText("PixelBuddy als Startbildschirm festlegen").assertIsDisplayed()
        compose.onNodeWithText("Die Home-Taste öffnet noch eine andere App").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Settings_de_Main_home_app.png")
    }

    // PixelBuddy's own row in the app list opens these settings: focus mode and time limits leave it out.

    /** [page] with Signal and PixelBuddy's own row in the app list, time limits on with the access. */
    private fun showWithOwnRow(page: SettingsPage) {
        val own = launcherApp("PixelBuddy", pkg = compose.activity.packageName)
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings = Settings().let { it.copy(timeLimits = it.timeLimits.copy(enabled = true)) },
                apps = listOf(own, launcherApp("Signal")),
                usageAccess = true,
            )
        compose.setContent { SettingsScreen(page, state, onAction = {}) }
    }

    @Test
    fun `focus mode can't pause PixelBuddy itself`() {
        showWithOwnRow(SettingsPage.FocusApps)

        compose.onNodeWithText("Signal").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("PixelBuddy").assertDoesNotExist()
    }

    @Test
    fun `time limits can't limit PixelBuddy itself`() {
        showWithOwnRow(SettingsPage.TimeLimits)

        compose.onNodeWithText("Signal").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("PixelBuddy").assertDoesNotExist()
    }
}

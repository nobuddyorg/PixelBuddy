package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.home.HomeAppAccess
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockPosition
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** The offer on home to become the home app, while PixelBuddy isn't it: e.g. opened from the phone's app list. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class HomeAppHintTest {
    // An activity of its own, for Android's answer and to move it to the background and back.
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Application get() = ApplicationProvider.getApplicationContext()

    private class FakeHomeApp(
        var isHome: Boolean = false,
    ) : HomeAppAccess {
        val dialog = Intent("test.REQUEST_HOME_ROLE")
        val settings = Intent("test.DEFAULT_APPS_SETTINGS")

        override fun isDefault() = isHome

        override fun requestIntents() = listOf(dialog, settings)
    }

    private val offer = "► Make PixelBuddy your home app"

    private fun offered() = compose.onAllNodesWithText(offer).fetchSemanticsNodes().isNotEmpty()

    private var resetKey by mutableIntStateOf(0)

    private fun show(homeApp: HomeAppAccess) =
        compose.setContent {
            val offer = rememberHomeAppOffer(homeApp, resetKey)
            Column(Modifier.background(PixelBuddyColors.Navy).padding(32.dp)) {
                offer?.let { HomeAppHintLine(it.onMake, it.onNotNow) }
            }
        }

    private val activity get() = shadowOf(compose.activity)

    @Test
    fun `while PixelBuddy isn't the home app, a tap asks Android with its dialog`() {
        val homeApp = FakeHomeApp()
        show(homeApp)

        compose.onNodeWithText(offer).performClick()

        assertEquals(homeApp.dialog, activity.nextStartedActivityForResult.intent)
    }

    @Test
    fun `as the home app, nothing shows`() {
        show(FakeHomeApp(isHome = true))

        assertFalse(offered())
    }

    @Test
    fun `back from the dialog as the home app, the offer is gone`() {
        val homeApp = FakeHomeApp()
        show(homeApp)
        compose.onNodeWithText(offer).performClick()
        val request = activity.nextStartedActivityForResult

        homeApp.isHome = true
        activity.receiveResult(request.intent, Activity.RESULT_OK, null)

        compose.waitUntil { !offered() }
    }

    @Test
    fun `back from the dialog without the role, the next tap opens Android's settings`() {
        val homeApp = FakeHomeApp()
        show(homeApp)
        compose.onNodeWithText(offer).performClick()
        val request = activity.nextStartedActivityForResult
        activity.receiveResult(request.intent, Activity.RESULT_CANCELED, null)

        // Still offered: after "Don't ask again" the dialog wouldn't show any more, the settings always do.
        compose.onNodeWithText(offer).performClick()

        assertEquals(homeApp.settings, activity.nextStartedActivityForResult.intent)
    }

    @Test
    fun `a screen the phone hasn't got is skipped`() {
        val homeApp = FakeHomeApp()
        val settingsApp = ComponentName("test.settings", "test.settings.DefaultApps")
        shadowOf(context.packageManager).apply {
            addActivityIfNotPresent(settingsApp)
            addIntentFilterForActivity(
                settingsApp,
                IntentFilter(homeApp.settings.action).apply { addCategory(Intent.CATEGORY_DEFAULT) },
            )
        }
        shadowOf(context).checkActivities(true)
        show(homeApp)

        compose.onNodeWithText(offer).performClick()

        assertEquals(homeApp.settings.action, activity.nextStartedActivityForResult.intent.action)
    }

    @Test
    fun `back from Android's settings as the home app, the offer is gone`() {
        val homeApp = FakeHomeApp()
        show(homeApp)
        compose.onNodeWithText(offer).assertIsDisplayed()

        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        homeApp.isHome = true
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        compose.waitUntil { !offered() }
    }

    @Test
    fun `Not now hides it until home opens again`() {
        show(FakeHomeApp())

        compose.onNodeWithText("Not now").performClick()
        compose.waitUntil { !offered() }
        assertNull(activity.nextStartedActivityForResult)

        resetKey++
        compose.waitUntil { offered() }
    }

    @Test
    fun `the offer is accessible`() {
        show(FakeHomeApp())

        compose.onNodeWithText(offer).assertIsDisplayed()
        compose.assertAccessible(48 * compose.density.density)
    }

    // On home, under the date, with the favorites.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private class FakeSource(
        private val apps: List<LauncherApp>,
    ) : AppSource {
        override fun loadApps() = apps

        override fun changes() = emptyFlow<Unit>()

        override fun start(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
            options: Bundle?,
        ) = Unit

        override fun showDetails(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
        ) = Unit

        override fun uninstall(
            packageName: String,
            user: UserHandle,
        ) = Unit

        override fun isRemoved(key: AppKey) = false
    }

    private fun showHome(clockPosition: ClockPosition = ClockPosition.Start) {
        val apps = listOf(launcherApp("Maps"), launcherApp("Signal"), launcherApp("Bahn"), launcherApp("Camera"))
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking { settings.update { it.copy(favorites = apps.map(LauncherApp::key)) } }
        compose.setContent {
            HomeRoute(
                AppRepository(FakeSource(apps), settings, dispatcher = TestIo),
                settings,
                FakeIcons.repository(folder.root),
                onOpenSettings = {},
                appearance = Appearance(clockFormat = ClockFormat.TwentyFourHour, clockPosition = clockPosition),
                homeApp = FakeHomeApp(),
                // Monday 30 November 2026, 21:45 in UTC.
                clock = MutableClock(Instant.parse("2026-11-30T21:45:00Z")),
            )
        }
        compose.waitUntil { compose.onAllNodesWithText("Signal").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `on home the offer sits under the date`() {
        showHome()

        compose.onNodeWithText(offer).assertIsDisplayed()
        compose.onNodeWithText("Not now").assertIsDisplayed()
    }

    @Test
    fun `Not now outlasts a search`() {
        showHome()
        compose.onNodeWithText("Not now").performClick()
        compose.waitUntil { !offered() }

        // The search covers home all the way, and the header leaves with it; then it closes again.
        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.waitForIdle()
        Espresso.pressBack()
        compose.waitUntil { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()

        assertFalse(offered())
    }

    @Test
    fun `screenshot home with the offer`() {
        showHome()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("HomeScreen_home_app_hint.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot home with the offer in German`() {
        showHome()

        compose.onNodeWithText("► Zum Startbildschirm machen").assertIsDisplayed()
        compose.onNodeWithText("Nicht jetzt").assertIsDisplayed()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("HomeScreen_home_app_hint_de.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the offer in German, centred like the clock`() {
        compose.setContent {
            Column(
                Modifier.background(PixelBuddyColors.Navy).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HomeHeader(
                    LocalDateTime.of(2026, 11, 30, 21, 45),
                    true,
                    BatteryState(58, charging = false),
                    {},
                    {},
                    align = Alignment.CenterHorizontally,
                )
                HomeAppHintLine(onMake = {}, onNotNow = {}, align = Alignment.CenterHorizontally)
            }
        }

        compose.onRoot().captureRoboImage("HomeHeader_home_app_hint_de.png")
    }
}

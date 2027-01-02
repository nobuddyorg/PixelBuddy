package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Looper
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppCategory
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSuggestion
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarEvent
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarInfo
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.NfcState
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReport
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Coffee
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeShop
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeStatus
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import io.github.nobuddyorg.pixelbuddy.core.data.icons.RenderTimings
import io.github.nobuddyorg.pixelbuddy.core.data.lock.ScreenLock
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaAction
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaPlayback
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.NotificationAccess
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppLabel
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundPicture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ButtonIcon
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ButtonSide
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CalendarSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSharing
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockPosition
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSchedule
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeButton
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconChoice
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconSize
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppOutline
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppOutlineShape
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySpeed
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PauseLength
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetKind
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSkin
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailCurve
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailSize
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ShareItem
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SizeStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SkySteps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TemperatureUnit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TimeLimitSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WidgetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.HomeWidgets
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetProvider
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.designsystem.LocalBackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppNotifications
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppUsage
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A cartridge with favorites and a look (#102), in the slot of the sample settings, so its pages show what it holds. */
private val sampleWork =
    Cartridge(
        "00000000000000a1",
        "Work",
        CartridgeContent(
            apps = CartridgeApps(favorites = listOf(launcherApp("Teams", work = true).key)),
            look = CartridgeLook(accent = Accent.Cyan, sky = Sky.Dawn),
        ),
    )

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = S24)
class SettingsScreenTest {
    // An activity of its own, to move it to the background and back (#100).
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private val store by lazy { CrashReportStore(folder.root) }

    private fun reportText(message: String) =
        "PixelBuddy crash report\nTime: x\n\njava.lang.IllegalStateException: $message\n\tat a.b.C.d(C.kt:1)\n"

    private val settings = MutableStateFlow(Settings())

    /** Apps the favorites can refer to; the favorites follow the settings like on the phone. */
    private var knownApps = emptyList<LauncherApp>()
    private val favorites = settings.map { s -> s.favorites.mapNotNull { key -> knownApps.find { it.key == key } } }
    private val hidden = MutableStateFlow(emptyList<LauncherApp>())
    private val searched = mutableListOf<String>()
    private var searchFailure: IOException? = null

    /** Where the phone is, as Android tells it; null if it can't. */
    private var here: WeatherPlace? = WeatherPlace.here(52.5, 13.4)
    private var located = 0

    private val berlin = WeatherPlace("Berlin", "Land Berlin", "Deutschland", 52.52, 13.41)

    private fun weather(change: (WeatherSettings) -> WeatherSettings) {
        settings.value = settings.value.copy(weather = change(settings.value.weather))
    }

    private fun showRoute(
        screenLock: ScreenLock? = null,
        appNotifications: AppNotifications? = null,
        restrictedSettings: Boolean = false,
        startPage: SettingsPage = SettingsPage.Main,
        mediaPlayback: MediaPlayback? = null,
        calendarSource: CalendarSource? = null,
        homeWidgets: HomeWidgets? = null,
        donations: Donations? = null,
        appUsage: AppUsage? = null,
        apps: List<LauncherApp> = listOf(launcherApp("Clock"), launcherApp("Teams", work = true)),
        setContent: (@Composable () -> Unit) -> Unit = compose::setContent,
    ) = setContent {
        Route(
            screenLock,
            appNotifications,
            restrictedSettings,
            startPage,
            mediaPlayback,
            calendarSource,
            homeWidgets,
            donations,
            appUsage,
            apps,
        )
    }

    @Composable
    private fun Route(
        screenLock: ScreenLock? = null,
        appNotifications: AppNotifications? = null,
        restrictedSettings: Boolean = false,
        startPage: SettingsPage = SettingsPage.Main,
        mediaPlayback: MediaPlayback? = null,
        calendarSource: CalendarSource? = null,
        homeWidgets: HomeWidgets? = null,
        donations: Donations? = null,
        appUsage: AppUsage? = null,
        apps: List<LauncherApp> = listOf(launcherApp("Clock"), launcherApp("Teams", work = true)),
    ) {
        SettingsRoute(
            store = store,
            appVersion = "1.2.3",
            settings = settings,
            onUpdate = { change -> settings.value = change(settings.value) },
            favoriteApps = favorites,
            hiddenApps = hidden,
            apps = flowOf(apps),
            searchPlaces = { name ->
                searched += name
                searchFailure?.let { throw it }
                listOf(berlin, WeatherPlace("Berlin", "New Hampshire", "USA", 44.47, -71.19))
            },
            locateHere = {
                located++
                here
            },
            ioDispatcher = Dispatchers.Unconfined,
            screenLock = screenLock,
            appNotifications = appNotifications,
            restrictedSettings = restrictedSettings,
            startPage = startPage,
            mediaPlayback = mediaPlayback,
            calendarSource = calendarSource,
            homeWidgets = homeWidgets,
            donations = donations,
            appUsage = appUsage,
        )
    }

    /** The phone's calendars; [access] is the calendar permission as Android has it. */
    private class FakeCalendar(
        var access: Boolean = true,
    ) : CalendarSource {
        override fun hasAccess() = access

        override suspend fun calendars() =
            listOf(CalendarInfo(1, "Family", "me@example.org", 0), CalendarInfo(2, "Work", "me@example.org", 0))

        override suspend fun events(from: Instant) = emptyList<CalendarEvent>()

        override fun changes() = emptyFlow<Unit>()

        override fun openIntent(event: CalendarEvent) = Intent()
    }

    /** Media controls that count how often they are told to show a hidden track again. */
    private class FakeMedia : MediaPlayback {
        var shown = 0

        override fun nowPlaying() = flowOf(null)

        override fun control(action: MediaAction) = Unit

        override fun hide() = Unit

        override fun show() {
            shown++
        }
    }

    private class FakeScreenLock(
        on: Boolean,
    ) : ScreenLock {
        override val available = MutableStateFlow(on)

        override fun lock() = available.value

        override fun openPowerMenu() = available.value

        override fun takeScreenshot() = available.value

        override fun openRecents() = available.value

        override fun settingsIntent() = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
    }

    /** Opens what [gesture] can do and picks [action]. */
    private fun chooseGesture(
        gesture: String,
        action: String,
    ) {
        compose.onNodeWithText(gesture).performScrollTo().performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(action) and isSelectable())
        compose.onNode(hasText(action) and isSelectable()).performClick()
    }

    private fun open(category: String) {
        compose.onNodeWithText(category).performScrollTo().performClick()
    }

    // Main page and navigation

    @Test
    fun `the main page lists every category in its section and Back returns to it`() {
        // With the usage stats, so time limits (#97) have their row next to focus mode's (#95).
        showRoute(appUsage = FakeAppUsage(granted = true))

        listOf(
            "LOOK",
            "Colors & effects",
            "Sky & wallpaper",
            "Pixel world",
            "Clock & typography",
            "App icons",
            "HOME SCREEN",
            "Favorites & hidden apps",
            "App groups",
            "Weather",
            "BEHAVIOR",
            "Gestures",
            "Search on home",
            "Wait before opening",
            "Focus mode",
            "Time limits",
            "Cartridges",
            "MORE",
            "Back up & move",
            "About",
        ).forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithText("Version 1.2.3 · Licenses · Crash reports").assertIsDisplayed()
        // In order, one after the other.
        val tops =
            listOf(
                "LOOK",
                "Sky & wallpaper",
                "Pixel world",
                "Clock & typography",
                "App icons",
                "HOME SCREEN",
                "Weather",
                "BEHAVIOR",
                "Wait before opening",
                "Focus mode",
                "Time limits",
                "Cartridges",
                "MORE",
                "About",
            ).map {
                compose
                    .onNodeWithText(it)
                    .fetchSemanticsNode()
                    .positionInRoot.y
            }
        assertEquals(tops.sorted(), tops)
        // Without their features, their rows are left out; the setup is in About now (#105).
        listOf("Widget", "Next event", "Notifications & media", "Run setup again").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }

        open("Gestures")
        compose.onNodeWithText("Swipe up").assertIsDisplayed()
        Espresso.pressBack()
        // Where the main page was scrolled to (#256).
        compose.onNodeWithText("Gestures").assertIsDisplayed()

        open("About")
        open("Licenses")
        compose.onNodeWithText("◄ Back").performClick()
        compose.onNodeWithText("Source code").assertIsDisplayed()
    }

    @Test
    fun `Back finds the main page scrolled as it was (#256)`() {
        showRoute()
        open("About")
        Espresso.pressBack()

        compose.onNodeWithText("About").assertIsDisplayed()
    }

    @Test
    fun `a page opened again from the main page starts at its top (#256)`() {
        showRoute()
        open("Clock & typography")
        compose.onNodeWithText("Alphabet letters on the side").performScrollTo()
        compose.onNodeWithText("◄ Back").assertIsNotDisplayed()
        Espresso.pressBack()
        open("Clock & typography")

        compose.onNodeWithText("◄ Back").assertIsDisplayed()
    }

    @Test
    fun `the setup can be run again`() {
        var runs = 0
        compose.setContent {
            SettingsRoute(
                store = store,
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = {},
                onRunSetup = { runs++ },
                ioDispatcher = Dispatchers.Unconfined,
            )
        }

        compose.onNodeWithText("About").performScrollTo().performClick()
        compose.onNodeWithText("Run setup again").performScrollTo().performClick()

        assertEquals(1, runs)
    }

    @Test
    fun `the sections are headings for TalkBack`() {
        showPage(SettingsPage.Main)

        listOf("LOOK", "HOME SCREEN", "BEHAVIOR", "MORE").forEach {
            compose
                .onNodeWithText(it)
                .performScrollTo()
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        }
    }

    // Settings search (#105)

    private val searchField get() = compose.onNode(hasSetTextAction())

    @Test
    fun `the search finds a setting and opens its page, Back returns to what it found and then empties it`() {
        showRoute()

        searchField.performTextInput("shadow")
        compose.onNodeWithText("LOOK").assertDoesNotExist()
        compose.onNodeWithText("Look · Clock & typography").assertIsDisplayed()
        compose.onNodeWithText("Clock shadow").performClick()

        compose.onNodeWithText("Clock format").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithText("Clock shadow").assertIsDisplayed()
        searchField.assert(hasText("shadow"))

        Espresso.pressBack()
        compose.onNodeWithText("LOOK").assertIsDisplayed()
        compose.onNodeWithText("Clock shadow").assertDoesNotExist()
    }

    // Across a configuration change (#250): what the settings remember is saved, not only kept in memory.

    @Test
    fun `the open page survives a rotation (#250)`() {
        val restoration = StateRestorationTester(compose)
        showRoute(setContent = restoration::setContent)
        open("Clock & typography")
        compose.onNodeWithText("Clock format").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Clock format").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithText("LOOK").assertIsDisplayed()
    }

    @Test
    fun `what was typed in the settings search survives a rotation (#250)`() {
        val restoration = StateRestorationTester(compose)
        showRoute(setContent = restoration::setContent)
        searchField.performTextInput("shadow")

        restoration.emulateSavedInstanceStateRestore()

        searchField.assert(hasText("shadow"))
        compose.onNodeWithText("Clock shadow").assertIsDisplayed()
    }

    @Test
    fun `the search finds pages by more words, sub-pages directly, and Enter opens the first`() {
        showRoute()

        searchField.performTextInput("crash")
        compose.onNodeWithText("Crash reports").assertIsDisplayed()
        compose.onNodeWithText("More · About").assertIsDisplayed()
        searchField.performImeAction()

        compose.onNodeWithText("Reports stay on this phone", substring = true).assertIsDisplayed()
        compose.onNodeWithText("◄ Back").performClick()
        compose.onNodeWithText("Source code").assertIsDisplayed()
    }

    @Test
    fun `the search says when it finds nothing, also for pages that aren't offered, and ✕ empties it`() {
        showRoute()

        searchField.performTextInput("appointment")
        compose.onNodeWithText("No setting found").assertIsDisplayed()

        compose.onNodeWithContentDescription("Clear the search").performClick()
        compose.onNodeWithText("No setting found").assertDoesNotExist()
        compose.onNodeWithText("LOOK").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear the search").assertDoesNotExist()
    }

    @Test
    fun `the search finds a page that is offered`() {
        showRoute(calendarSource = FakeCalendar())

        searchField.performTextInput("appointment")
        compose.onNodeWithText("Next event").performClick()

        compose.onNodeWithText("Next event under the date").assertIsDisplayed()
    }

    @Test
    fun `the search is accessible`() {
        showRoute()
        searchField.performTextInput("size")

        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot the search`() {
        showPage(SettingsPage.Main, sampleState.copy(query = "size"))
        compose.onNodeWithText("Clock size").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_search.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the search in German`() {
        showPage(SettingsPage.Main, sampleState.copy(query = "größe"))
        compose.onNodeWithText("Größe der Uhr").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Settings_de_Main_search.png")
    }

    // Appearance

    @Test
    fun `accent and scanlines apply at once`() {
        showRoute()
        open("Colors & effects")

        compose.onNodeWithContentDescription("Pink").performClick()
        assertEquals(Accent.Pink, settings.value.appearance.accent)
        compose.onNodeWithContentDescription("Pink").assertIsSelected()

        compose.onNodeWithText("Scanlines").performClick()
        assertTrue(settings.value.appearance.scanlines)
        compose.onNodeWithText("Scanlines").assertIsOn()
        // The switch says its state itself; "[ON]" is only shown, not said again (#157).
        compose.onNodeWithText("[ON]").assertDoesNotExist()
        compose.onNodeWithText("[ON]", useUnmergedTree = true).assertDoesNotExist()
    }

    // The moving sky (#81)

    private val movingSky get() = settings.value.appearance.movingSky

    @Test
    fun `the moving sky is off until chosen, then mode, speed and elements apply at once`() {
        showRoute()
        open("Pixel world")
        compose.onNodeWithText("The sky stays still.").performScrollTo().assertIsDisplayed()
        // Off: nothing more to set.
        compose.onNodeWithText("Speed").assertDoesNotExist()
        compose.onNodeWithText("Elements").assertDoesNotExist()

        compose.onNodeWithText("Calm").performScrollTo().performClick()
        assertEquals(MovingSkyMode.Calm, movingSky.mode)
        compose.onNodeWithText("Clouds, stars and the moon, slowly.").assertExists()
        compose.onNodeWithText("Slow").performScrollTo().performClick()
        assertEquals(MovingSkySpeed.Slow, movingSky.speed)

        // The elements are folded away until asked for.
        compose.onNodeWithText("Clouds").assertDoesNotExist()
        compose.onNodeWithText("Elements").performScrollTo().performClick()
        compose.onNodeWithText("Clouds").performScrollTo().performClick()
        assertEquals(MovingSkySettings(MovingSkyMode.Calm, MovingSkySpeed.Slow, clouds = false), movingSky)
        compose.onNodeWithText("The moon in its real phase and twinkling stars").assertExists()

        compose.onNodeWithText("Lively").performScrollTo().performClick()
        assertEquals(MovingSkyMode.Lively, movingSky.mode)
        compose
            .onNodeWithText(
                "The moon in its real phase, twinkling stars, shooting stars, a satellite and now and then an aurora",
            ).assertExists()
        compose.onNodeWithText("Night sky").performScrollTo().performClick()
        assertFalse(movingSky.nightSky)

        compose.onNodeWithText("Off").performScrollTo().performClick()
        assertEquals(MovingSkyMode.Off, movingSky.mode)
        compose.onNodeWithText("Speed").assertDoesNotExist()
    }

    @Test
    fun `lively lists every element, calm only the clouds and the night sky`() {
        showRoute()
        open("Pixel world")
        compose.onNodeWithText("Calm").performScrollTo().performClick()
        compose.onNodeWithText("Elements").performScrollTo().performClick()
        compose.onNodeWithText("Night sky").performScrollTo()
        listOf("Birds and passers-by", "UFO", "Weather", "Seasons").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }

        compose.onNodeWithText("Lively").performScrollTo().performClick()
        compose
            .onNodeWithText(
                "More clouds, birds, shooting stars, a rare UFO, the weather and the seasons.",
            ).assertExists()
        compose.onNodeWithText("Birds and passers-by").performScrollTo().performClick()
        compose.onNodeWithText("UFO").performScrollTo().performClick()
        compose.onNodeWithText("Weather").performScrollTo().performClick()
        compose.onNodeWithText("Seasons").performScrollTo().performClick()

        assertEquals(
            MovingSkySettings(
                MovingSkyMode.Lively,
                birds = false,
                ufo = false,
                weatherEffects = false,
                seasons = false,
            ),
            movingSky,
        )
        // The weather element waits for the weather on home, then says what it shows.
        val needsWeather = "Shows once the weather is on"
        compose.onNodeWithText(needsWeather).assertExists()
        settings.value = settings.value.copy(weather = WeatherSettings(enabled = true, place = berlin))
        compose.onNodeWithText("Rain, snow, lightning, fog and a rainbow from the weather on home").assertExists()
        compose.onNodeWithText(needsWeather).assertDoesNotExist()
        compose.onNodeWithText("UFO").performScrollTo().performClick()
        assertTrue(movingSky.ufo)
    }

    @Test
    fun `the main page names the moving sky while it is on, on the pixel world's row`() {
        showRoute()
        compose.onNodeWithText("Orange").assertIsDisplayed()
        compose.onNodeWithText("Nothing turned on yet").assertIsDisplayed()

        settings.value = Settings(appearance = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Calm)))

        // Since #101 the moving sky lives with the pixel world, no longer with the colours.
        compose.onNodeWithText("Orange").assertIsDisplayed()
        compose.onNodeWithText("Moving sky").assertIsDisplayed()
    }

    /** The pixel world's page with the moving sky in [mode] and its elements unfolded with a tap on [elements]. */
    private fun showMovingSky(
        mode: MovingSkyMode,
        elements: String = "Elements",
        last: String = "Night sky",
    ) {
        val appearance = sampleState.settings.appearance.copy(movingSky = MovingSkySettings(mode))
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(movingSky = SkyScene(moonPhase = 0.3f, seed = 1))) {
                SettingsScreen(
                    SettingsPage.World,
                    sampleState.copy(settings = sampleState.settings.copy(appearance = appearance)),
                    onAction = {},
                )
            }
        }
        compose.onNodeWithText(elements).performScrollTo().performClick()
        compose.onNodeWithText(last).performScrollTo()
    }

    @Test
    fun `the moving sky's settings are accessible`() {
        showMovingSky(MovingSkyMode.Lively)

        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot the moving sky`() {
        showMovingSky(MovingSkyMode.Calm)
        compose.onRoot().captureRoboImage("SettingsScreen_moving_sky.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the moving sky in German`() {
        showMovingSky(MovingSkyMode.Lively, elements = "Elemente", last = "Jahreszeiten")
        compose.onRoot().captureRoboImage("Settings_de_moving_sky.png")
    }

    @Test
    fun `screenshot the moving sky's lively elements`() {
        showMovingSky(MovingSkyMode.Lively, last = "Seasons")
        compose.onRoot().captureRoboImage("SettingsScreen_moving_sky_lively.png")
    }

    @Test
    fun `clock format, shadow and sizes`() {
        showRoute()
        open("Clock & typography")
        // Only while home marks the last started app (#93).
        compose.onNodeWithText("Outline of the last used app").assertDoesNotExist()

        compose.onNodeWithText("Like the phone", substring = true).performClick()
        assertEquals(ClockFormat.TwelveHour, settings.value.appearance.clockFormat)
        compose.onNodeWithContentDescription("9:09").assertIsDisplayed()
        compose.onNodeWithText("12 h").performClick()
        assertEquals(ClockFormat.TwentyFourHour, settings.value.appearance.clockFormat)
        compose.onNodeWithContentDescription("21:09").assertIsDisplayed()

        compose.onNodeWithText("Clock shadow").performClick()
        assertFalse(settings.value.appearance.clockShadow)

        // Scrolled to, a row may sit under the clock's preview, which a tap would hit instead: these click the row.
        compose.onNodeWithText("Center").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(ClockPosition.Center, settings.value.appearance.clockPosition)

        compose.onNodeWithText("Clock size").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(SizeStep.Large, settings.value.appearance.clockSize)
        compose.onNodeWithText("Text size on home").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Text size on home").performSemanticsAction(SemanticsActions.OnClick)
        // Medium → Large → Extra small: the steps go round.
        assertEquals(SizeStep.ExtraSmall, settings.value.appearance.textSize)

        compose.onNodeWithText("Icon size on home").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Icon size on home").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(IconSize.Small, settings.value.appearance.iconSize)

        compose
            .onNodeWithText(
                "Alphabet letters on the side",
            ).performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(RailSize.Large, settings.value.appearance.railSize)

        compose
            .onNodeWithText(
                "Text size under the clock",
            ).performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(SizeStep.Large, settings.value.appearance.infoSize)
        compose.onNodeWithText("Names of favorites").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertFalse(settings.value.appearance.favoriteLabels)
        compose
            .onNodeWithText(
                "Alphabet only while touched",
            ).performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(settings.value.appearance.railOnlyWhileTouched)
        compose
            .onNodeWithText(
                "Last used app",
            ).performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(LastAppPlacement.Top, settings.value.appearance.lastApp)
    }

    @Test
    fun `the alphabet's curve and its distance from the finger can be set (#386)`() {
        showRoute()
        searchField.performTextInput("curvature")
        compose.onNodeWithText("Clock & typography").performClick()

        compose.onNodeWithText("Alphabet curve").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Gentle").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(RailCurve.Gentle, settings.value.appearance.railCurve)
        compose
            .onNodeWithContentDescription("Alphabet distance from your finger")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(10f) }
        assertEquals(40, settings.value.appearance.railDistanceDp)
        compose.onNodeWithText("40 dp").assertExists()
    }

    @Test
    fun `the alphabet can leave out letters without apps, off by default`() {
        showRoute()
        searchField.performTextInput("letters with apps")
        compose.onNodeWithText("Only letters with apps").performClick()

        // On the page with the other alphabet settings.
        compose.onNodeWithText("Alphabet only while touched").assertExists()
        compose
            .onNodeWithText("Letters without apps are left out instead of faded")
            .performScrollTo()
            .assertIsDisplayed()
        assertFalse(settings.value.appearance.railOnlyLettersWithApps)
        compose.onNodeWithText("Only letters with apps").performClick()
        assertTrue(settings.value.appearance.railOnlyLettersWithApps)
        compose.onNodeWithText("Only letters with apps").performClick()
        assertFalse(settings.value.appearance.railOnlyLettersWithApps)
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the alphabet's options in German`() {
        showPage(
            SettingsPage.Clock,
            sampleState.copy(
                settings =
                    sampleState.settings.copy(
                        appearance = sampleState.settings.appearance.copy(railOnlyLettersWithApps = true),
                    ),
            ),
        )
        compose.onNodeWithText("Nur Buchstaben mit Apps").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Buchstaben ohne Apps fallen weg, statt blass zu erscheinen").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Settings_de_Clock_rail.png")
    }

    @Test
    fun `the last started app's outline can be coloured or turned off`() {
        settings.value = Settings(appearance = Appearance(lastApp = LastAppPlacement.Bottom))
        showRoute()
        open("Clock & typography")

        compose.onNodeWithText("Outline of the last used app").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Red").assertIsSelected()
        // A chip in a row that scrolls sideways, far down the page: its click action, not a tap at a guessed spot.
        compose.onNodeWithText("Yellow").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(LastAppOutline.Yellow, settings.value.appearance.lastAppOutline)
        // Rounded like the icons by default, or square (#112). The row after the chips brings them on screen.
        compose.onNodeWithText("Alphabet letters on the side").performScrollTo()
        compose.onNodeWithText("Shape of the outline").assertIsDisplayed()
        compose.onNodeWithText("Rounded").assertIsSelected()
        // The second "Square": the corners further up have one too.
        compose.onAllNodesWithText("Square")[1].performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(LastAppOutlineShape.Square, settings.value.appearance.lastAppOutlineShape)
        compose.onNodeWithText("Off").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(LastAppOutline.Off, settings.value.appearance.lastAppOutline)
        // No outline: nothing to shape.
        compose.onNodeWithText("Shape of the outline").assertDoesNotExist()
        compose.assertAccessible(48 * compose.density.density)

        // Home no longer marks the last started app: nothing to colour.
        compose.onNodeWithText("Last used app").performScrollTo().performClick()
        assertEquals(LastAppPlacement.Off, settings.value.appearance.lastApp)
        compose.onNodeWithText("Outline of the last used app").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the last started app's outline in German`() {
        showPage(
            SettingsPage.Clock,
            sampleState.copy(
                settings =
                    sampleState.settings.copy(
                        appearance = sampleState.settings.appearance.copy(lastApp = LastAppPlacement.Top),
                    ),
            ),
        )
        compose.onNodeWithText("Rahmen um die zuletzt genutzte App").performScrollTo().assertIsDisplayed()
        // The row after the shape's chips brings them and the colours on screen.
        compose.onNodeWithText("Buchstaben am Rand").performScrollTo()
        compose.onNodeWithText("Weiß").assertIsDisplayed()
        compose.onNodeWithText("Abgerundet").assertIsDisplayed()
        // The outline's, not the corners' further up.
        compose.onAllNodesWithText("Eckig")[1].assertIsDisplayed()
        compose.onRoot().captureRoboImage("Settings_de_Clock_last_app.png")
    }

    // Favorites and hidden apps

    @Test
    fun `favorites can be reordered and removed`() {
        knownApps = listOf(launcherApp("Maps"), launcherApp("Signal"), launcherApp("Bahn"))
        settings.value = Settings(favorites = knownApps.map { it.key })
        showRoute()
        open("Favorites & hidden apps")

        compose.onNodeWithContentDescription("Move Bahn up").performClick()
        assertEquals(listOf("Maps", "Bahn", "Signal"), settings.value.favorites.map { it.packageName.label() })
        compose.onNodeWithContentDescription("Move Maps down").performClick()
        assertEquals(listOf("Bahn", "Maps", "Signal"), settings.value.favorites.map { it.packageName.label() })
        compose.onNodeWithContentDescription("Remove Signal from favorites").performClick()
        assertEquals(listOf("Bahn", "Maps"), settings.value.favorites.map { it.packageName.label() })
    }

    private fun String.label() = removePrefix("pkg.").replaceFirstChar { it.uppercase() }

    @Test
    fun `the first favorite can't move up, the last can't move down`() {
        knownApps = listOf(launcherApp("Maps"), launcherApp("Signal"))
        settings.value = Settings(favorites = knownApps.map { it.key })
        showRoute()
        open("Favorites & hidden apps")

        compose.onNodeWithContentDescription("Move Maps up").assertDoesNotExist()
        compose.onNodeWithContentDescription("Move Signal down").assertDoesNotExist()
    }

    @Test
    fun `hidden apps are listed and can be shown again`() {
        val bloat = launcherApp("Bloat")
        val teams = launcherApp("Teams", work = true)
        settings.value = Settings(hidden = setOf(bloat.key, teams.key))
        hidden.value = listOf(bloat, teams)
        showRoute()
        compose.onNodeWithText("Favorites: 0 · Hidden: 2").assertIsDisplayed()
        open("Favorites & hidden apps")

        compose.onNodeWithText("Teams (work)").assertIsDisplayed()
        compose.onNodeWithText("Bloat").performClick()

        assertEquals(setOf(teams.key), settings.value.hidden)
    }

    @Test
    fun `no favorites and no hidden apps explain how to add them`() {
        showRoute()
        open("Favorites & hidden apps")

        compose.onNodeWithText("No favorites. Long-press an app on home to add one.").assertIsDisplayed()
        compose.onNodeWithText("No hidden apps. Long-press an app on home to hide it.").assertIsDisplayed()
        // Renaming is explained by the menu on home itself.
        compose.onNodeWithText("RENAMED APPS").assertDoesNotExist()
    }

    @Test
    fun `renamed apps are listed and get their own name back`() {
        val browser = launcherApp("Firefox").copy(label = "Browser")
        val junk = launcherApp("Bloat").copy(label = "Junk")
        settings.value =
            Settings(hidden = setOf(junk.key)).withLabel(browser.key, "Browser").withLabel(junk.key, "Junk")
        hidden.value = listOf(junk)
        showRoute(apps = listOf(browser, launcherApp("Maps")))
        open("Favorites & hidden apps")

        compose.onNodeWithText("RENAMED APPS").performScrollTo().assertIsDisplayed()
        // A hidden one too.
        compose.onNodeWithText("Tap to name it Bloat again").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Tap to name it Firefox again").performScrollTo().performClick()

        assertEquals(listOf(AppLabel(junk.key, "Junk")), settings.value.labels)
    }

    // Pause before opening (#98)

    @Test
    fun `the pause before opening is off until apps are chosen, which come first the next time`() {
        val maps = launcherApp("Maps")
        val teams = launcherApp("Teams", work = true)
        hidden.value = listOf(launcherApp("Bloat"))
        showRoute(apps = listOf(launcherApp("Clock"), maps, teams))

        compose.onNodeWithText("Wait before opening").performScrollTo().assertIsDisplayed()
        open("Wait before opening")
        compose
            .onNodeWithText("Only for apps you open in PixelBuddy", substring = true)
            .assertIsDisplayed()
        // A hidden app is opened from the search, so it can have a pause too; it sorts among the others.
        assertEquals(listOf("Bloat", "Clock", "Maps", "Teams (work)"), switchTitles())
        compose.onNodeWithText("Bloat").performScrollTo().assertIsOff()
        compose.onNodeWithText("Maps").performScrollTo().performClick()
        compose.onNodeWithText("Teams (work)").performScrollTo().performClick()

        assertEquals(setOf(maps.key, teams.key), settings.value.launchPause.apps)
        // A switched row stays where it is, so a second tap lands on it again.
        assertEquals(listOf("Bloat", "Clock", "Maps", "Teams (work)"), switchTitles())
        compose.onNodeWithText("Maps").assertIsOn()
        compose.onNodeWithText("Maps").performClick()
        assertEquals(setOf(teams.key), settings.value.launchPause.apps)
        compose.onNodeWithText("Maps").performClick()
        assertEquals(listOf("Bloat", "Clock", "Maps", "Teams (work)"), switchTitles())

        // Opened again, the chosen apps come first.
        Espresso.pressBack()
        open("Wait before opening")
        assertEquals(listOf("Maps", "Teams (work)", "Bloat", "Clock"), switchTitles())
        compose.onNodeWithText("Maps").performScrollTo().assertIsOn()
    }

    @Test
    fun `the pause is 5 seconds long until another length is chosen, and the main page says so`() {
        settings.value = Settings().withLaunchPause(launcherApp("Maps").key, on = true)
        showRoute(apps = listOf(launcherApp("Maps")))

        compose.onNodeWithText("1 app · 5 s").performScrollTo().assertIsDisplayed()
        open("Wait before opening")
        compose.onNodeWithText("5 s").assertIsSelected()
        compose.onNodeWithText("15 s").performClick()

        assertEquals(PauseLength.Fifteen, settings.value.launchPause.length)
        Espresso.pressBack()
        compose.onNodeWithText("1 app · 15 s").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `without apps the pause is off`() {
        showRoute()

        compose.onNodeWithText("Wait before opening").performScrollTo()
        assertEquals(
            listOf("Wait before opening", "Off"),
            compose
                .onNode(hasText("Wait before opening") and hasClickAction())
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .map { it.text },
        )
    }

    /** The titles of the switches on the page, top to bottom. */
    private fun switchTitles(): List<String> =
        compose
            .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].first().text }

    @Test
    fun `screenshot pause before opening`() {
        showPage(
            SettingsPage.LaunchPause,
            sampleState.copy(
                settings =
                    sampleState.settings
                        .withLaunchPause(launcherApp("Signal").key, on = true)
                        .withLaunchPause(launcherApp("Bloat").key, on = true),
                apps = listOf(launcherApp("Maps"), launcherApp("Signal"), launcherApp("Teams", work = true)),
            ),
        )
        compose.onRoot().captureRoboImage("SettingsScreen_launch_pause.png")
    }

    // Gestures

    @Test
    fun `a tap on a gesture lists everything it can do, one tap away (#382)`() {
        showRoute()
        open("Gestures")

        compose.onNodeWithText("Swipe up").performClick()
        // What it does now is marked; the lock service's actions aren't offered without one.
        compose.onNode(hasText("Search") and isSelectable()).assertIsSelected()
        listOf("Lock screen", "Power menu", "Screenshot").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithText("Quick settings").performClick()
        assertEquals(GestureAction.QuickSettings, settings.value.gestures.swipeUp)
        compose.onNodeWithText("Quick settings").assertIsDisplayed()

        chooseGesture("Swipe down", "Settings")
        assertEquals(GestureAction.Settings, settings.value.gestures.swipeDown)
        // A swipe opens the settings now, so the long press is free.
        chooseGesture("Long press on empty space", "Show a surprise")
        assertEquals(GestureAction.Surprise, settings.value.gestures.longPress)
        compose.onNodeWithText("Show a surprise").assertIsDisplayed()
    }

    @Test
    fun `what a gesture can do is in sections, home's own first (#382)`() {
        // In the order they are listed, each section in one piece.
        val sections = GestureAction.entries.map { it.section }
        assertEquals(
            listOf(
                null,
                R.string.gesture_section_home,
                R.string.gesture_section_phone,
                R.string.gesture_section_apps,
                null,
            ),
            sections.filterIndexed { i, section -> i == 0 || section != sections[i - 1] },
        )

        showRoute(FakeScreenLock(on = true), startPage = SettingsPage.Gestures)
        chooseGesture("Double tap on empty space", "Flashlight")
        assertEquals(GestureAction.Flashlight, settings.value.gestures.doubleTap)
        compose.onNodeWithText("Flashlight").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a gesture can open a group or all groups, named in its row (#382)`() {
        settings.value = Settings(groups = GroupSettings(listOf(AppGroup("g1", "Games"), AppGroup("g2", "Chats"))))
        showRoute()
        open("Gestures")

        chooseGesture("Swipe left", "Chats")
        assertEquals(GestureAction.Group, settings.value.gestures.swipeLeft)
        assertEquals("g2", settings.value.gestures.group(Gesture.SwipeLeft))
        compose.onNodeWithText("Open Chats").assertIsDisplayed()

        compose.onNodeWithText("Swipe left").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Chats") and isSelectable())
        compose.onNode(hasText("Chats") and isSelectable()).assertIsSelected()
        compose.onNodeWithText("All groups").performClick()
        assertNull(settings.value.gestures.group(Gesture.SwipeLeft))
        compose.onNodeWithText("All groups").assertIsDisplayed()

        // Deleted since: the row says so.
        settings.value =
            Settings(gestures = Gestures().with(Gesture.SwipeLeft, GestureAction.Group, group = "gone"))
        compose.onNodeWithText("Open a group · group missing").performClick()
        // Without groups there is none to choose: the apps follow the last action.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Open an app".uppercase()))
        compose.onNodeWithText("Open a group".uppercase()).assertDoesNotExist()
    }

    // The floating button (#382)

    @Test
    fun `the floating button is off until it is switched on, then its three gestures can be chosen`() {
        showRoute()
        open("Gestures")
        open("Floating button")
        compose.onNodeWithText("Tap the button").assertDoesNotExist()

        compose.onNodeWithText("Show on home").performClick()
        assertTrue(settings.value.gestures.button.enabled)
        chooseGesture("Tap the button", "Notifications")
        // Back on its own page, not on the other gestures'.
        compose.onNodeWithText("Show on home").assertExists()
        chooseGesture("Swipe up on the button", "Clock")
        compose.onNodeWithText("Long press on the button").performScrollTo().performClick()
        Espresso.pressBack()

        val gestures = settings.value.gestures
        assertEquals(GestureAction.Notifications, gestures.action(Gesture.ButtonTap))
        assertEquals(launcherApp("Clock").key, gestures.app(Gesture.ButtonSwipeUp))
        assertEquals(GestureAction.Settings, gestures.action(Gesture.ButtonLongPress))
        // Home's own are as they were.
        assertEquals(Gestures(), gestures.copy(button = HomeButton()))
    }

    @Test
    fun `the floating button's icon goes with its tap until another is picked`() {
        settings.value = Settings(gestures = Gestures(button = HomeButton(enabled = true)))
        showRoute(startPage = SettingsPage.FloatingButton)

        fun icon(name: String) = compose.onNode(hasContentDescription(name) and isSelectable())
        icon("All apps").assertIsSelected()

        icon("Heart").performScrollTo().performClick()
        assertEquals(ButtonIcon.Heart, settings.value.gestures.button.icon)
        // The one of what a tap does is the automatic one.
        icon("All apps").performScrollTo().performClick()
        assertNull(settings.value.gestures.button.icon)
    }

    @Test
    fun `the floating button moves to the other side and away from the edges`() {
        settings.value = Settings(gestures = Gestures(button = HomeButton(enabled = true)))
        showRoute(startPage = SettingsPage.FloatingButton)

        fun slide(
            label: String,
            step: Float,
        ) = compose
            .onNodeWithContentDescription(label)
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(step) }
        slide("Distance from the alphabet", 3f)
        slide("Distance from the bottom", 10f)
        compose.onNodeWithText("Left").performScrollTo().performClick()

        val button = settings.value.gestures.button
        assertEquals(ButtonSide.Start, button.side)
        assertEquals(24, button.sideDp)
        assertEquals(80, button.bottomDp)
        compose.onNodeWithText("Distance from the edge").assertExists()
    }

    @Test
    fun `the floating button's page explains the lock service once it needs it`() {
        settings.value = Settings(gestures = Gestures(button = HomeButton(enabled = true)))
        showRoute(FakeScreenLock(on = false), startPage = SettingsPage.FloatingButton)
        compose.onNodeWithText("Lock service".uppercase()).assertDoesNotExist()

        chooseGesture("Long press on the button", "Power menu")

        // Asked as soon as it is chosen; the choice stays, and the page still offers the service.
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertIsDisplayed()
        compose.onNodeWithText("► No, thanks").performClick()
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertDoesNotExist()
        assertEquals(GestureAction.PowerMenu, settings.value.gestures.button.longPress.action)
        compose.onNodeWithText("► Turn on in accessibility settings").performScrollTo().performClick()
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertIsDisplayed()
    }

    @Test
    fun `with the lock service on, an action of it is chosen without a question`() {
        showRoute(FakeScreenLock(on = true), startPage = SettingsPage.Gestures)

        chooseGesture("Double tap on empty space", "Lock screen")

        assertEquals(GestureAction.Lock, settings.value.gestures.doubleTap)
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertDoesNotExist()
    }

    @Test
    fun `screenshot the floating button's page`() {
        settings.value =
            Settings(
                gestures =
                    Gestures(button = HomeButton(enabled = true))
                        .with(Gesture.ButtonTap, GestureAction.Lock)
                        .with(Gesture.ButtonLongPress, GestureAction.PowerMenu),
            )
        showRoute(FakeScreenLock(on = true), startPage = SettingsPage.FloatingButton)
        compose.onRoot().captureRoboImage("SettingsScreen_floating_button.png")
    }

    // Opening an app by gesture (#96)

    @Test
    fun `every gesture has a row, the sideways swipes do nothing by default`() {
        showRoute()
        open("Gestures")

        listOf("Swipe up", "Swipe down", "Swipe left", "Swipe right", "Double tap on empty space").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("Triple tap on empty space").performScrollTo().assertIsDisplayed()
        assertEquals(GestureAction.Nothing, settings.value.gestures.tripleTap)
        compose.onNodeWithText("Long press on empty space").performScrollTo().assertIsDisplayed()
        assertEquals(GestureAction.Nothing, settings.value.gestures.swipeLeft)
        assertEquals(GestureAction.Nothing, settings.value.gestures.swipeRight)
    }

    @Test
    fun `a gesture opens the app picked for it, the row then names it`() {
        showRoute()
        open("Gestures")

        compose.onNodeWithText("Swipe left").performClick()
        // Below the actions, under the gesture's name; nothing changes before an app is picked.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Teams (work)"))
        compose.onNodeWithText("Open an app".uppercase()).assertIsDisplayed()
        assertEquals(GestureAction.Nothing, settings.value.gestures.swipeLeft)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Clock"))
        compose.onNodeWithText("Clock").performClick()

        assertEquals(GestureAction.App, settings.value.gestures.swipeLeft)
        assertEquals(launcherApp("Clock").key, settings.value.gestures.app(Gesture.SwipeLeft))
        compose.onNodeWithText("Open Clock").assertIsDisplayed()

        // Back keeps it.
        compose.onNodeWithText("Swipe left").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Clock"))
        compose.onNode(hasText("Clock") and isSelectable()).assertIsSelected()
        compose.onNodeWithText("◄ Back").performClick()
        assertEquals(launcherApp("Clock").key, settings.value.gestures.app(Gesture.SwipeLeft))
        compose.onNodeWithText("Open Clock").assertIsDisplayed()

        // Anything else lets go of the app.
        compose.onNodeWithText("Swipe left").performClick()
        compose.onNodeWithText("Nothing").performClick()
        assertEquals(GestureAction.Nothing, settings.value.gestures.swipeLeft)
        assertEquals(emptySet(), settings.value.gestures.appKeys)
    }

    @Test
    fun `a gesture whose app is gone opens the picker to choose another`() {
        settings.value =
            Settings(gestures = Gestures().with(Gesture.DoubleTap, GestureAction.App, launcherApp("Gone").key))
        showRoute()
        open("Gestures")

        compose.onNodeWithText("Open an app · app missing").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Clock"))
        compose.onNodeWithText("Clock").performClick()

        assertEquals(GestureAction.App, settings.value.gestures.doubleTap)
        assertEquals(launcherApp("Clock").key, settings.value.gestures.app(Gesture.DoubleTap))
        compose.onNodeWithText("Open Clock").assertIsDisplayed()
    }

    @Test
    fun `back from the app picker leaves the gesture as it was`() {
        settings.value = Settings(gestures = Gestures(swipeRight = GestureAction.Surprise))
        showRoute()
        open("Gestures")

        compose.onNodeWithText("Swipe right").performClick()
        compose.onNode(hasText("Show a surprise") and isSelectable()).assertIsSelected()
        compose.onNodeWithText("◄ Back").performClick()

        assertEquals(GestureAction.Surprise, settings.value.gestures.swipeRight)
        compose.onNodeWithText("Swipe right").assertIsDisplayed()
        compose.onNodeWithText("Swipe right").performClick()
        compose.onNode(hasText("Show a surprise") and isSelectable()).assertIsSelected()
        Espresso.pressBack()
        assertEquals(GestureAction.Surprise, settings.value.gestures.swipeRight)
        compose.onNodeWithText("Swipe right").assertIsDisplayed()
    }

    @Test
    fun `a gesture's app is named, also hidden or work apps, and missing when it is gone`() {
        val secret = launcherApp("Secret")
        hidden.value = listOf(secret)
        settings.value =
            Settings(
                gestures =
                    Gestures()
                        .with(Gesture.SwipeLeft, GestureAction.App, secret.key)
                        .with(Gesture.SwipeRight, GestureAction.App, launcherApp("Teams", work = true).key)
                        .with(Gesture.DoubleTap, GestureAction.App, launcherApp("Gone").key),
            )
        showRoute()
        open("Gestures")

        compose.onNodeWithText("Open Secret").assertIsDisplayed()
        compose.onNodeWithText("Open Teams (work)").assertIsDisplayed()
        compose.onNodeWithText("Open an app · app missing").assertIsDisplayed()
    }

    @Test
    fun `the search's sources can be switched, contacts after the permission`() {
        showRoute()
        open("Search on home")

        compose.onNodeWithText("Shortcuts in the search").performScrollTo().performClick()
        assertFalse(settings.value.gestures.searchShortcuts)
        compose.onNodeWithText("Settings in the search").performScrollTo().performClick()
        assertFalse(settings.value.gestures.searchSettings)

        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.READ_CONTACTS)
        compose.onNodeWithText("Contacts in the search").performScrollTo().performClick()
        compose.waitUntil { settings.value.gestures.searchContacts }
        compose.onNodeWithText("Contacts in the search").performClick()
        compose.waitUntil { !settings.value.gestures.searchContacts }
    }

    /** Android's answer to the permission the last tap asked for. */
    private fun permissionAnswer(granted: Boolean): WaitingResult {
        val request = shadowOf(compose.activity).lastRequestedPermission
        return WaitingResult(
            request.requestCode,
            Intent()
                .putExtra(
                    ActivityResultContracts.RequestMultiplePermissions.EXTRA_PERMISSIONS,
                    request.requestedPermissions,
                ).putExtra(
                    ActivityResultContracts.RequestMultiplePermissions.EXTRA_PERMISSION_GRANT_RESULTS,
                    IntArray(request.requestedPermissions.size) {
                        if (granted) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
                    },
                ),
        )
    }

    private fun answer(result: WaitingResult) {
        compose.runOnUiThread {
            compose.activity.activityResultRegistry.dispatchResult(result.requestCode, result.resultCode, result.data)
        }
        compose.waitForIdle()
    }

    @Test
    fun `contacts in the search say so when their access is refused (#235)`() {
        showRoute()
        open("Search on home")

        compose.onNodeWithText("Contacts in the search").performScrollTo().performClick()
        answer(permissionAnswer(granted = false))

        assertFalse(settings.value.gestures.searchContacts)
        compose
            .onNodeWithText(
                "Without access to your contacts the search finds none.",
                substring = true,
            ).assertIsDisplayed()
    }

    @Test
    fun `contacts in the search without their access say so and can be allowed again (#235)`() {
        // E.g. an imported backup, or the access taken back in Android's settings.
        settings.value = Settings(gestures = Gestures(searchContacts = true))
        showRoute()
        open("Search on home")
        val missing = "No access to your contacts, so the search finds none."
        compose.onNodeWithText(missing).performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("► Allow contacts access").performScrollTo().performClick()
        assertEquals(
            Manifest.permission.READ_CONTACTS,
            shadowOf(compose.activity).lastRequestedPermission.requestedPermissions.single(),
        )
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        leaveAndReturn()

        compose.onNodeWithText(missing).assertDoesNotExist()
        compose.onNodeWithText("Allow contacts access").assertDoesNotExist()
        assertTrue(settings.value.gestures.searchContacts)
    }

    @Test
    fun `the search button can be hidden while a gesture opens the search`() {
        showRoute()
        open("Search on home")
        val buttonOff = "Off: “◄ Back” in the list of all apps goes too; the gesture still opens the search"
        compose.onNodeWithText(buttonOff).performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Show “▲ Search” at the bottom").performScrollTo().performClick()
        assertFalse(settings.value.gestures.searchButton)

        // No gesture opens the search any more: home keeps the button, and the page says why (#90).
        settings.value = settings.value.copy(gestures = settings.value.gestures.copy(swipeUp = GestureAction.Nothing))
        compose.onNodeWithText("Shown anyway: no gesture opens the search").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Show “▲ Search” at the bottom").performClick()
        assertTrue(settings.value.gestures.searchButton)
        compose.onNodeWithText(buttonOff).assertIsDisplayed()
    }

    @Test
    fun `the most used apps in the search are on by default and can be switched off`() {
        showRoute()
        open("Search on home")
        assertTrue(settings.value.gestures.searchMostUsed)
        compose
            .onNodeWithText("Shown instead of all apps when the search opens. Counted on this phone only")
            .performScrollTo()
            .assertIsDisplayed()

        compose.onNodeWithText("Most used apps").performScrollTo().performClick()

        assertFalse(settings.value.gestures.searchMostUsed)
    }

    @Test
    fun `the click as a swipe up opens the search is on by default and can be switched off with the gestures`() {
        showRoute()
        open("Gestures")
        assertTrue(settings.value.gestures.searchVibration)

        compose.onNodeWithText("Vibrate when the search opens").performScrollTo().performClick()

        assertFalse(settings.value.gestures.searchVibration)
    }

    @Test
    fun `the click says it needs the swipe up to open the search`() {
        showRoute()
        open("Gestures")
        compose.onNodeWithText("One short click once a swipe up is far enough").performScrollTo().assertIsDisplayed()

        // Another swipe up pulls nothing in: the row stays, so the settings search finds it, and says why.
        settings.value = settings.value.copy(gestures = settings.value.gestures.copy(swipeUp = GestureAction.AllApps))
        compose.onNodeWithText("Only while swiping up opens the search").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("One short click once a swipe up is far enough").assertDoesNotExist()
        compose.onNodeWithText("Vibrate when the search opens").performClick()
        assertFalse(settings.value.gestures.searchVibration)
    }

    @Test
    fun `web search in the search can be switched off`() {
        showRoute()
        open("Search on home")
        assertTrue(settings.value.gestures.webSearch)

        compose.onNodeWithText("Web search").performScrollTo().performClick()

        assertFalse(settings.value.gestures.webSearch)
    }

    @Test
    fun `the map, the Play Store, YouTube and Spotify in the search can each be switched off`() {
        showRoute()
        open("Search on home")
        val gestures = { settings.value.gestures }
        assertTrue(gestures().searchPlayStore && gestures().searchYouTube && gestures().searchSpotify)

        compose.onNodeWithText("Search on YouTube").performScrollTo().performClick()
        assertFalse(gestures().searchYouTube)
        assertTrue(gestures().searchPlayStore && gestures().searchSpotify)

        compose.onNodeWithText("Search in the Play Store").performScrollTo().performClick()
        compose.onNodeWithText("Search on Spotify").performScrollTo().performClick()
        assertFalse(gestures().searchPlayStore || gestures().searchSpotify)

        assertTrue(gestures().searchMaps)
        compose.onNodeWithText("Search on the map").performScrollTo().performClick()
        assertFalse(gestures().searchMaps)
    }

    @Test
    fun `with locking available the gestures can lock, and the page explains the lock service`() {
        val lock = FakeScreenLock(on = false)
        showRoute(lock)
        open("Gestures")
        compose.onNodeWithText("Lock service".uppercase()).assertDoesNotExist()

        chooseGesture("Double tap on empty space", "Lock screen")
        assertEquals(GestureAction.Lock, settings.value.gestures.doubleTap)
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()
        compose
            .onNodeWithText(
                "Off: turn it on so your gestures can lock the screen, open the power menu or the recent apps and take screenshots.",
            ).performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("► Turn on in accessibility settings").performScrollTo().performClick()
        // Asked first (#75): Android's settings open only on "Agree".
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertIsDisplayed()
        assertNull(nextStartedActivity())
        compose.onNodeWithText("► Agree and open settings").performScrollTo().performClick()
        assertEquals(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS, nextStartedActivity()?.action)
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertDoesNotExist()

        lock.available.value = true
        compose
            .onNodeWithText(
                "On: your gestures can lock the screen, open the power menu or the recent apps and take screenshots.",
            ).assertIsDisplayed()
        compose.onNodeWithText("► Turn on in accessibility settings").assertDoesNotExist()

        // Anything else needs no service; the power menu and screenshots do (#382).
        chooseGesture("Double tap on empty space", "Switch cartridge")
        assertEquals(GestureAction.Cartridges, settings.value.gestures.doubleTap)
        compose.onNodeWithText("Lock service".uppercase()).assertDoesNotExist()
        chooseGesture("Double tap on empty space", "Power menu")
        compose.onNodeWithText("Lock service".uppercase()).assertExists()
        chooseGesture("Double tap on empty space", "Screenshot")
        compose.onNodeWithText("Lock service".uppercase()).assertExists()
        chooseGesture("Double tap on empty space", "Nothing")
        assertEquals(GestureAction.Nothing, settings.value.gestures.doubleTap)
        compose.onNodeWithText("Lock service".uppercase()).assertDoesNotExist()
    }

    @Test
    fun `without locking, a gesture that was set to lock does nothing and can be changed`() {
        settings.value = Settings(gestures = Gestures(doubleTap = GestureAction.Lock))
        showRoute(screenLock = null, startPage = SettingsPage.Gestures)
        compose.onNodeWithText("Lock screen").assertDoesNotExist()
        compose.onNodeWithText("Lock service".uppercase()).assertDoesNotExist()

        compose.onNodeWithText("Double tap on empty space").performClick()
        listOf("Lock screen", "Power menu", "Screenshot").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNode(hasText("Nothing") and isSelectable()).assertIsSelected()
        compose.onNodeWithText("Search").performClick()
        assertEquals(GestureAction.Search, settings.value.gestures.doubleTap)
    }

    @Test
    fun `the lock service's question can be declined in every way, and asked again`() {
        settings.value = Settings(gestures = Gestures(doubleTap = GestureAction.Lock))
        showRoute(FakeScreenLock(on = false), startPage = SettingsPage.Gestures)
        val turnOn = compose.onNodeWithText("► Turn on in accessibility settings")

        turnOn.performScrollTo().performClick()
        compose.onNodeWithText("It gets no accessibility events", substring = true).assertIsDisplayed()
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertDoesNotExist()
        // Back closes it, not the page under it.
        turnOn.performScrollTo().performClick()
        Espresso.pressBack()
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertDoesNotExist()
        turnOn.assertIsDisplayed()
        // A tap on the question itself is no answer; a tap outside it is "No, thanks".
        turnOn.performClick()
        compose.onNodeWithText("Turn on PixelBuddy lock?").performClick()
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertIsDisplayed()
        compose.onRoot().performTouchInput { click(Offset(10f, 10f)) }
        compose.onNodeWithText("Turn on PixelBuddy lock?").assertDoesNotExist()

        assertNull(nextStartedActivity())
        assertEquals(GestureAction.Lock, settings.value.gestures.doubleTap)
        turnOn.assertIsDisplayed()
    }

    @Test
    fun `the lock service's question closes once the service is on`() {
        settings.value = Settings(gestures = Gestures(doubleTap = GestureAction.Lock))
        val lock = FakeScreenLock(on = false)
        showRoute(lock, startPage = SettingsPage.Gestures)
        compose.onNodeWithText("► Turn on in accessibility settings").performScrollTo().performClick()

        // E.g. turned on straight in Android's settings.
        lock.available.value = true

        compose.onNodeWithText("Turn on PixelBuddy lock?").assertDoesNotExist()
        compose
            .onNodeWithText(
                "On: your gestures can lock the screen, open the power menu or the recent apps and take screenshots.",
            ).assertIsDisplayed()
        assertNull(nextStartedActivity())
    }

    /** Double tap locks, the lock service is off, and its button [turnOn], in the test's language, was tapped. */
    private fun showLockQuestion(turnOn: String) {
        settings.value = Settings(gestures = Gestures(doubleTap = GestureAction.Lock))
        showRoute(FakeScreenLock(on = false), startPage = SettingsPage.Gestures)
        compose.onNodeWithText("► $turnOn").performScrollTo().performClick()
    }

    @Test
    fun `screenshot the lock service's question`() {
        showLockQuestion("Turn on in accessibility settings")
        compose.onRoot().captureRoboImage("SettingsScreen_lock_service_dialog.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the lock service's question in German`() {
        showLockQuestion("In den Bedienungshilfen einschalten")
        compose.onNodeWithText("PixelBuddy-Sperre einschalten?").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_lock_service_dialog_de.png")
    }

    // Widget slot (#26)

    private val widgetManager = AppWidgetManager.getInstance(ApplicationProvider.getApplicationContext())

    private fun widgetInfo(
        label: String,
        configure: ComponentName? = null,
    ) = AppWidgetProviderInfo().apply {
        provider = ComponentName("org.example.clock", "org.example.clock.Widget")
        this.configure = configure
        minHeight = 200
        ReflectionHelpers.setField(
            this,
            "providerInfo",
            ActivityInfo().apply {
                packageName = "org.example.clock"
                name = "org.example.clock.Widget"
                nonLocalizedLabel = label
                applicationInfo =
                    ApplicationInfo().apply {
                        packageName = "org.example.clock"
                        uid = Process.myUid()
                    }
            },
        )
    }

    @Test
    fun `a widget is picked, bound and placed in the slot`() {
        widgetManager.install(widgetInfo("World clock"))
        shadowOf(widgetManager).setAllowedToBindAppWidgets(true)
        showRoute(homeWidgets = HomeWidgets(ApplicationProvider.getApplicationContext()))
        open("Widget")

        compose.onNodeWithText("► Add a widget").performClick()
        compose.onNodeWithText("World clock").performClick()

        assertNotNull(settings.value.widget.id)
        compose.onNodeWithText("Below the favorites").performClick()
        assertTrue(settings.value.widget.below)
        compose.onNodeWithText("► Remove the widget").performClick()
        assertNull(settings.value.widget.id)
    }

    @Test
    fun `a widget whose app is gone can be removed`() {
        settings.value = Settings(widget = WidgetSettings(id = 42))
        showRoute(homeWidgets = HomeWidgets(ApplicationProvider.getApplicationContext()))
        open("Widget")

        compose.onNodeWithText("The widget's app is gone. It shows again when the app is back.").assertIsDisplayed()
        compose.onNodeWithText("► Remove the widget").performClick()

        assertNull(settings.value.widget.id)
    }

    @Test
    fun `screenshot widget picker`() {
        showPage(
            SettingsPage.WidgetPicker,
            sampleState.copy(
                widget =
                    WidgetUi(
                        providers =
                            listOf(
                                WidgetProvider(
                                    ComponentName("a", "a.W"),
                                    Process.myUserHandle(),
                                    "World clock",
                                    "Clock",
                                ),
                                WidgetProvider(ComponentName("b", "b.W"), Process.myUserHandle(), "Note", "Notes"),
                            ),
                    ),
            ),
        )
        compose.onRoot().captureRoboImage("SettingsScreen_widget_picker.png")
    }

    // Next calendar event (#27)

    @Test
    fun `the next event asks for the calendar and then offers all-day events and calendars`() {
        shadowOf(
            ApplicationProvider.getApplicationContext<Application>(),
        ).grantPermissions(Manifest.permission.READ_CALENDAR)
        showRoute(calendarSource = FakeCalendar())
        open("Next event")

        compose.onNodeWithText("Next event under the date").performClick()
        assertTrue(settings.value.calendar.enabled)

        compose.onNodeWithText("All-day events").performClick()
        assertTrue(settings.value.calendar.allDay)
        compose.onNodeWithText("Work").performScrollTo().performClick()
        assertEquals(setOf(1L), settings.value.calendar.calendars)
        // Both chosen again is "all", which takes in calendars added later.
        compose.onNodeWithText("Work").performClick()
        assertNull(settings.value.calendar.calendars)

        compose.onNodeWithText("Next event under the date").performScrollTo().performClick()
        assertFalse(settings.value.calendar.enabled)
    }

    @Test
    fun `a refused calendar access is still explained after the activity was recreated (#234)`() {
        val calendar = FakeCalendar(access = false)
        val restoration = StateRestorationTester(compose)
        showRoute(calendarSource = calendar, setContent = restoration::setContent)
        open("Next event")
        val denied = "Without access to the calendar there is no event to show."

        compose.onNodeWithText("Next event under the date").performClick()
        compose.recreate(restoration, permissionAnswer(granted = false))

        compose.onNodeWithText(denied, substring = true).assertIsDisplayed()
        compose.recreate(restoration)
        compose.onNodeWithText(denied, substring = true).assertIsDisplayed()
        assertFalse(settings.value.calendar.enabled)
    }

    @Test
    fun `a calendar access taken back says so on its row and page, and can be allowed again (#105)`() {
        settings.value = Settings(calendar = CalendarSettings(enabled = true))
        val calendar = FakeCalendar()
        showRoute(calendarSource = calendar)
        compose.onNodeWithText("From your calendar").performScrollTo().assertIsDisplayed()

        // Taken back in Android's settings while PixelBuddy was away.
        calendar.access = false
        leaveAndReturn()
        compose.onNodeWithText("On, but no calendar access").performScrollTo().assertIsDisplayed()
        open("Next event")
        compose.onNodeWithText("No calendar access, so home shows no event.").assertIsDisplayed()

        shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)
        calendar.access = true
        compose.onNodeWithText("Allow calendar access", substring = true).performClick()

        compose.onNodeWithText("No calendar access, so home shows no event.").assertDoesNotExist()
        compose.onNodeWithText("Allow calendar access", substring = true).assertDoesNotExist()
        assertTrue(settings.value.calendar.enabled)
        Espresso.pressBack()
        compose.onNodeWithText("From your calendar").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `without the calendar access, the next event off says nothing about it`() {
        val calendar = FakeCalendar(access = false)
        showRoute(calendarSource = calendar, startPage = SettingsPage.Calendar)

        compose.onNodeWithText("No calendar access", substring = true).assertDoesNotExist()
        compose.onNodeWithText("◄ Back").performClick()
        compose.onNodeWithText("On, but no calendar access").assertDoesNotExist()
    }

    @Test
    fun `screenshot calendar without access`() {
        showPage(
            SettingsPage.Calendar,
            sampleState.copy(
                settings = sampleState.settings.copy(calendar = CalendarSettings(enabled = true)),
                calendarAccess = false,
            ),
        )
        compose.onRoot().captureRoboImage("SettingsScreen_calendar_no_access.png")
    }

    @Test
    fun `without a calendar the next event isn't offered`() {
        showRoute()

        compose.onNodeWithText("Next event").assertDoesNotExist()
    }

    @Test
    fun `screenshot calendar`() {
        showPage(
            SettingsPage.Calendar,
            sampleState.copy(
                settings = sampleState.settings.copy(calendar = CalendarSettings(enabled = true, calendars = setOf(1))),
                calendars =
                    listOf(
                        CalendarInfo(1, "Family", "me@example.org", 0),
                        CalendarInfo(2, "Work", "me@work.example", 0),
                    ),
            ),
        )
        compose.onRoot().captureRoboImage("SettingsScreen_calendar.png")
    }

    // Notifications (#24, #92, #100)

    private fun nextStartedActivity(): Intent? = shadowOf(app).nextStartedActivity

    @Test
    fun `notification dots are opt-in and explain the access they need first`() {
        val access = FakeAppNotifications(granted = false)
        showRoute(appNotifications = access)
        open("Notifications & media")
        compose.onNodeWithText("Notification access".uppercase()).assertDoesNotExist()

        compose.onNodeWithText("Notification dots").performClick()

        assertTrue(settings.value.notifications.dots)
        compose.onNodeWithText("Allow notification access?").assertIsDisplayed()
        // What the access reads and what PixelBuddy does with it (#75).
        compose.onNodeWithText("read every notification (app, title and text)", substring = true).assertIsDisplayed()
        assertNull(nextStartedActivity())
        compose.onNodeWithText("► Agree and open settings").performScrollTo().performClick()
        assertEquals(
            android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS,
            nextStartedActivity()?.action,
        )
        compose.onNodeWithText("Allow notification access?").assertDoesNotExist()
        compose.onNodeWithText("Not granted: Android asks once you allow it.").performScrollTo().assertIsDisplayed()

        access.granted = true
        access.connected.value = true
        compose.onNodeWithText("Granted").assertIsDisplayed()
        compose.onNodeWithText("► Allow notification access").assertDoesNotExist()
    }

    @Test
    fun `no thanks turns the feature off again, and allowing it later asks again (#240)`() {
        showRoute(appNotifications = FakeAppNotifications(granted = false))
        open("Notifications & media")

        compose.onNodeWithText("Notification dots").performClick()
        assertTrue(settings.value.notifications.dots)
        // Back is "No, thanks" too, on the same page.
        Espresso.pressBack()
        compose.onNodeWithText("Allow notification access?").assertDoesNotExist()
        compose.onNodeWithText("Notification dots").assertIsDisplayed()
        compose.onNodeWithText("Media controls").performClick()
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()

        assertFalse(settings.value.notifications.dots)
        assertFalse(settings.value.notifications.media)
        assertNull(nextStartedActivity())
        compose.onNodeWithText("Allow notification access?").assertDoesNotExist()
        // "Agree" keeps it on, also if Android's page is left without allowing.
        compose.onNodeWithText("Media controls").performClick()
        compose.onNodeWithText("► Agree and open settings").performScrollTo().performClick()
        assertTrue(settings.value.notifications.media)
        assertEquals(
            android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS,
            nextStartedActivity()?.action,
        )
        // The button asks the same question first (#75); a no there changes nothing.
        compose.onNodeWithText("► Allow notification access").performScrollTo().performClick()
        compose.onNodeWithText("Allow notification access?").assertIsDisplayed()
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()
        assertTrue(settings.value.notifications.media)
        assertNull(nextStartedActivity())
    }

    @Test
    fun `the notification access question closes once the access is granted`() {
        settings.value = Settings(notifications = NotificationSettings(dots = true))
        val access = FakeAppNotifications(granted = false)
        showRoute(appNotifications = access, startPage = SettingsPage.Notifications)
        compose.onNodeWithText("► Allow notification access").performScrollTo().performClick()
        compose.onNodeWithText("Allow notification access?").assertIsDisplayed()

        // E.g. allowed straight in Android's settings.
        access.granted = true
        access.connected.value = true

        compose.onNodeWithText("Allow notification access?").assertDoesNotExist()
        compose.onNodeWithText("Granted").assertIsDisplayed()
        assertNull(nextStartedActivity())
    }

    @Test
    fun `phones without the access page for one app get the list of all`() {
        // Only the list is there: the page for one app isn't.
        val list = ComponentName("com.android.settings", "com.android.settings.NotificationAccess")
        shadowOf(app.packageManager).apply {
            addActivityIfNotPresent(list)
            addIntentFilterForActivity(
                list,
                IntentFilter(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                },
            )
        }
        shadowOf(app).checkActivities(true)
        showRoute(appNotifications = FakeAppNotifications(granted = false))
        open("Notifications & media")
        compose.onNodeWithText("Notification dots").performClick()

        compose.onNodeWithText("► Agree and open settings").performScrollTo().performClick()

        assertEquals(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, nextStartedActivity()?.action)
    }

    @Test
    fun `media controls are opt-in too and need the same access`() {
        showRoute(appNotifications = FakeAppNotifications(granted = true))
        open("Notifications & media")

        compose.onNodeWithText("Media controls").performClick()

        assertTrue(settings.value.notifications.media)
        assertFalse(settings.value.notifications.dots)
        compose.onNodeWithText("Granted").assertIsDisplayed()
        // Granted: nothing to explain.
        compose.onNodeWithText("Allow notification access?").assertDoesNotExist()
    }

    @Test
    fun `the media note says why some players show nothing`() {
        showRoute(appNotifications = FakeAppNotifications(granted = true))
        open("Notifications & media")
        compose.onNodeWithText("some video apps", substring = true).assertDoesNotExist()

        compose.onNodeWithText("Media controls").performClick()

        compose.onNodeWithText("some video apps", substring = true).assertIsDisplayed()
    }

    @Test
    fun `media controls switched off and on again show a track swiped aside on home`() {
        settings.value = Settings(notifications = NotificationSettings(media = true))
        val media = FakeMedia()
        showRoute(appNotifications = FakeAppNotifications(granted = true), mediaPlayback = media)
        open("Notifications & media")

        compose.onNodeWithText("Media controls").performClick()
        assertFalse(settings.value.notifications.media)
        assertEquals(0, media.shown)
        compose.onNodeWithText("Media controls").performClick()

        assertTrue(settings.value.notifications.media)
        assertEquals(1, media.shown)
    }

    @Test
    fun `granted but not connected says so and connects again`() {
        settings.value = Settings(notifications = NotificationSettings(dots = true))
        val access = FakeAppNotifications(granted = true, connected = false)
        showRoute(appNotifications = access)
        open("Notifications & media")

        compose.onNodeWithText("Granted, but not connected yet.").assertIsDisplayed()
        compose.onNodeWithText("If this stays", substring = true).performScrollTo().assertIsDisplayed()
        // Granted already: Android's page opens without asking again.
        compose.onNodeWithText("► Open notification access").performScrollTo().performClick()
        assertEquals(
            android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS,
            nextStartedActivity()?.action,
        )
        compose.onNodeWithText("Allow notification access?").assertDoesNotExist()
        assertTrue(access.reconnects >= 1)

        access.connected.value = true
        compose.onNodeWithText("Granted").assertIsDisplayed()
    }

    /** Lets Android's and the settings' clocks run on by [seconds]. */
    private fun passSeconds(seconds: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))
        compose.mainClock.advanceTimeBy(seconds * 1_000)
    }

    /** The settings go to the background, e.g. under Android's notification access page, and show again. */
    private fun leaveAndReturn() {
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
    }

    @Test
    fun `allowed in Android's settings, coming back shows it granted, not connected yet`() {
        settings.value = Settings(notifications = NotificationSettings(dots = true))
        val access = FakeAppNotifications(granted = false)
        showRoute(appNotifications = access, startPage = SettingsPage.Notifications)
        compose.onNodeWithText("Not granted: Android asks once you allow it.").performScrollTo().assertIsDisplayed()

        // Allowed there, but Android hasn't connected the listener yet.
        access.granted = true
        leaveAndReturn()

        compose.onNodeWithText("Granted, but not connected yet.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Not granted: Android asks once you allow it.").assertDoesNotExist()
        assertEquals(1, access.reconnects)
    }

    @Test
    fun `a listener that stays disconnected is forced once each time the settings show`() {
        settings.value = Settings(notifications = NotificationSettings(dots = true))
        val access = FakeAppNotifications(granted = true, connected = false)
        showRoute(appNotifications = access, startPage = SettingsPage.Notifications)
        compose.waitUntil { access.reconnects == 1 }
        assertEquals(0, access.forced)

        passSeconds(6)
        compose.waitUntil { access.forced == 1 }
        // Not again while the settings stay, also with the dots off and on.
        compose.onNodeWithText("Notification dots").performClick()
        compose.onNodeWithText("Notification dots").performClick()
        compose.waitUntil { access.reconnects == 2 }
        passSeconds(30)
        assertEquals(1, access.forced)

        leaveAndReturn()
        compose.waitUntil { access.reconnects == 3 }
        passSeconds(6)
        compose.waitUntil { access.forced == 2 }
    }

    @Test
    fun `connected or without the grant, nothing is forced`() {
        settings.value = Settings(notifications = NotificationSettings(dots = true))
        val access = FakeAppNotifications(granted = false)
        showRoute(appNotifications = access, startPage = SettingsPage.Notifications)
        passSeconds(6)

        access.granted = true
        access.connected.value = true
        leaveAndReturn()
        passSeconds(6)

        assertEquals(0, access.reconnects)
        assertEquals(0, access.forced)
    }

    @Test
    fun `media controls alone don't need the listener connected`() {
        settings.value = Settings(notifications = NotificationSettings(media = true))
        showRoute(appNotifications = FakeAppNotifications(granted = true, connected = false))
        open("Notifications & media")

        compose.onNodeWithText("Granted").assertIsDisplayed()
        compose.onNodeWithText("Granted, but not connected yet.").assertDoesNotExist()
    }

    @Test
    fun `an APK on Android 13 and newer gets the steps for restricted settings and App info`() {
        settings.value = Settings(notifications = NotificationSettings(dots = true))
        showRoute(appNotifications = FakeAppNotifications(granted = false), restrictedSettings = true)
        open("Notifications & media")

        compose.onNodeWithText("restricted setting", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("► Open App info").performScrollTo().performClick()

        val intent = nextStartedActivity()
        assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent?.action)
        assertEquals("package:${app.packageName}", intent?.dataString)
    }

    @Test
    fun `without restricted settings there are no steps for them`() {
        settings.value = Settings(notifications = NotificationSettings(dots = true))
        showRoute(appNotifications = FakeAppNotifications(granted = false))
        open("Notifications & media")

        compose.onNodeWithText("► Allow notification access").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("restricted setting", substring = true).assertDoesNotExist()
        compose.onNodeWithText("► Open App info").assertDoesNotExist()
    }

    @Test
    fun `silent notifications can be ignored while the dots are on`() {
        showRoute(appNotifications = FakeAppNotifications(granted = true))
        open("Notifications & media")
        compose.onNodeWithText("Ignore silent notifications").assertDoesNotExist()

        compose.onNodeWithText("Notification dots").performClick()
        compose.onNodeWithText("Ignore silent notifications").performClick()

        assertTrue(settings.value.notifications.ignoreSilent)
        compose.onNodeWithText("Notification dots").performClick()
        compose.onNodeWithText("Ignore silent notifications").assertDoesNotExist()
    }

    @Test
    fun `the main page says when the access is missing`() {
        settings.value = Settings(notifications = NotificationSettings(dots = true))
        val access = FakeAppNotifications(granted = false)
        showRoute(appNotifications = access)

        compose.onNodeWithText("On, but notification access is missing").performScrollTo().assertIsDisplayed()

        access.granted = true
        access.connected.value = true
        compose.onNodeWithText("On, but notification access is missing").assertDoesNotExist()
    }

    @Test
    fun `the settings can open at the notification page`() {
        showRoute(appNotifications = FakeAppNotifications(granted = false), startPage = SettingsPage.Notifications)

        compose.onNodeWithText("Notification dots").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithText("Colors & effects").assertIsDisplayed()
    }

    @Test
    fun `without the notification access the page isn't offered`() {
        showRoute()

        compose.onNodeWithText("Notifications & media").assertDoesNotExist()
    }

    /** Both features on without the access, on an APK with restricted settings: everything the page can say. */
    private fun showNotificationsWithoutAccess() =
        showPage(
            SettingsPage.Notifications,
            sampleState.copy(
                settings = sampleState.settings.copy(notifications = NotificationSettings(dots = true, media = true)),
                notificationAccess = NotificationAccess.NotGranted,
                restrictedSettings = true,
            ),
        )

    @Test
    fun `screenshot notifications`() {
        showNotificationsWithoutAccess()

        compose.onRoot().captureRoboImage("SettingsScreen_notifications.png")
    }

    @Test
    fun `screenshot the steps for restricted settings, at the end of the notifications page`() {
        showNotificationsWithoutAccess()

        compose.onNodeWithText("► Open App info").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_notifications_restricted.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot notifications in German`() {
        showNotificationsWithoutAccess()

        compose.onRoot().captureRoboImage("SettingsScreen_notifications_de.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the steps for restricted settings in German`() {
        showNotificationsWithoutAccess()

        compose.onNodeWithText("► App-Info öffnen").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_notifications_restricted_de.png")
    }

    @Test
    fun `screenshot notification access not connected`() {
        showPage(
            SettingsPage.Notifications,
            sampleState.copy(
                settings = sampleState.settings.copy(notifications = NotificationSettings(dots = true)),
                notificationAccess = NotificationAccess.Disconnected,
            ),
        )
        compose.onRoot().captureRoboImage("SettingsScreen_notifications_disconnected.png")
    }

    @Test
    fun `screenshot notification access dialog`() {
        showRoute(appNotifications = FakeAppNotifications(granted = false), startPage = SettingsPage.Notifications)
        compose.onNodeWithText("Notification dots").performClick()

        compose.onNodeWithText("Allow notification access?").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_notification_access_dialog.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot notification access dialog in German`() {
        showRoute(appNotifications = FakeAppNotifications(granted = false), startPage = SettingsPage.Notifications)
        compose.onNodeWithText("Benachrichtigungspunkte").performClick()

        // Like the usage access: one word that long would break in the middle of the title.
        compose.onNodeWithText("Zugriff auf Benachrichtigungen erlauben?").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_notification_access_dialog_de.png")
    }

    @Test
    fun `the notification page and its dialog are accessible`() {
        showRoute(
            appNotifications = FakeAppNotifications(granted = false),
            restrictedSettings = true,
            startPage = SettingsPage.Notifications,
        )
        compose.onNodeWithText("Notification dots").performClick()
        compose.assertAccessible(48 * compose.density.density)

        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `without a swipe to the settings the long press keeps opening them`() {
        settings.value = Settings(gestures = Gestures(longPress = GestureAction.Search))
        showRoute()
        open("Gestures")

        compose.onNodeWithText("Settings · Opens the settings while no swipe does").assertIsDisplayed()
        compose.onNodeWithText("Long press on empty space").performClick()
        assertEquals(GestureAction.Search, settings.value.gestures.longPress)
    }

    // Time limits (#97)

    private fun timeLimits(change: (TimeLimitSettings) -> TimeLimitSettings) {
        settings.value = settings.value.copy(timeLimits = change(settings.value.timeLimits))
    }

    @Test
    fun `time limits are opt-in and explain the usage access they need first`() {
        showRoute(appUsage = FakeAppUsage(granted = false))
        compose.onNodeWithText("Time limits").performScrollTo().assertIsDisplayed()
        assertEquals(
            listOf("Time limits", "Off"),
            compose
                .onNode(hasText("Time limits") and hasClickAction())
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .map { it.text },
        )
        open("Time limits")
        compose.onNodeWithText("Usage access".uppercase()).assertDoesNotExist()
        compose.onNodeWithText("When the time is up").assertDoesNotExist()

        compose.onNodeWithText("Daily time limits").performClick()

        assertTrue(settings.value.timeLimits.enabled)
        compose.onNodeWithText("Allow usage access?").assertIsDisplayed()
        // What the access reads and what PixelBuddy does with it (#75).
        compose.onNodeWithText("With it, PixelBuddy can see when", substring = true).assertIsDisplayed()
        assertNull(nextStartedActivity())
        compose.onNodeWithText("► Agree and open settings").performScrollTo().performClick()
        val intent = nextStartedActivity()
        assertEquals(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS, intent?.action)
        assertEquals("package:pkg.self", intent?.dataString)
        compose.onNodeWithText("Allow usage access?").assertDoesNotExist()
        compose
            .onNodeWithText("Not granted: allow it for PixelBuddy in Android's settings.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `No, thanks turns them off again, and allowing the access later asks again (#240)`() {
        showRoute(appUsage = FakeAppUsage(granted = false), startPage = SettingsPage.TimeLimits)

        compose.onNodeWithText("Daily time limits").performClick()
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()

        assertFalse(settings.value.timeLimits.enabled)
        assertNull(nextStartedActivity())
        compose.onNodeWithText("Allow usage access?").assertDoesNotExist()
        // "Agree" keeps them on.
        compose.onNodeWithText("Daily time limits").performClick()
        compose.onNodeWithText("► Agree and open settings").performScrollTo().performClick()
        assertTrue(settings.value.timeLimits.enabled)
        assertEquals(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS, nextStartedActivity()?.action)
        // The button asks the same question first (#75); Back is "No, thanks" there too, and changes nothing.
        compose.onNodeWithText("► Allow usage access").performScrollTo().performClick()
        compose.onNodeWithText("Allow usage access?").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithText("Allow usage access?").assertDoesNotExist()
        compose.onNodeWithText("Daily time limits").assertIsDisplayed()
        assertTrue(settings.value.timeLimits.enabled)
        assertNull(nextStartedActivity())
    }

    @Test
    fun `the usage access question closes once the access is allowed`() {
        timeLimits { it.copy(enabled = true) }
        val usage = FakeAppUsage(granted = false)
        showRoute(appUsage = usage, startPage = SettingsPage.TimeLimits)
        compose.onNodeWithText("► Allow usage access").performScrollTo().performClick()
        compose.onNodeWithText("Allow usage access?").assertIsDisplayed()

        // E.g. allowed straight in Android's settings, and back.
        usage.granted = true
        leaveAndReturn()

        compose.onNodeWithText("Allow usage access?").assertDoesNotExist()
        compose.onNodeWithText("Granted").assertIsDisplayed()
        assertNull(nextStartedActivity())
    }

    @Test
    fun `phones without the usage access page for one app get the list of all`() {
        val list = ComponentName("com.android.settings", "com.android.settings.UsageAccess")
        shadowOf(app.packageManager).apply {
            addActivityIfNotPresent(list)
            addIntentFilterForActivity(
                list,
                IntentFilter(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                },
            )
        }
        shadowOf(app).checkActivities(true)
        timeLimits { it.copy(enabled = true) }
        showRoute(appUsage = FakeAppUsage(granted = false), startPage = SettingsPage.TimeLimits)

        compose.onNodeWithText("► Allow usage access").performScrollTo().performClick()
        compose.onNodeWithText("► Agree and open settings").performScrollTo().performClick()

        val intent = nextStartedActivity()
        assertEquals(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS, intent?.action)
        assertNull(intent?.data)
    }

    @Test
    fun `allowed in Android's settings, coming back shows it granted and today's use of each app`() {
        timeLimits { it.copy(enabled = true) }
        val usage = FakeAppUsage(granted = false, used = mapOf("pkg.clock" to Duration.ofMinutes(12)))
        showRoute(appUsage = usage, startPage = SettingsPage.TimeLimits)
        compose.onNodeWithText("Not granted", substring = true).assertIsDisplayed()
        compose.onNodeWithText("No limit").performScrollTo().assertIsDisplayed()
        assertEquals(0, usage.reads)

        usage.granted = true
        leaveAndReturn()

        compose.onNodeWithText("Granted").assertIsDisplayed()
        compose.onNodeWithText("► Allow usage access").assertDoesNotExist()
        compose.onNodeWithText("No limit · 12 min today").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a limit is set with the slider and taken away at its start`() {
        timeLimits { it.copy(enabled = true) }
        val clock = launcherApp("Clock")
        showRoute(
            appUsage = FakeAppUsage(granted = true, used = mapOf("pkg.clock" to Duration.ofMinutes(12))),
            startPage = SettingsPage.TimeLimits,
        )
        compose.onNodeWithContentDescription("Daily limit for Clock").assertDoesNotExist()

        compose.onNodeWithText("Clock").performScrollTo().performClick()
        val slider = compose.onNodeWithContentDescription("Daily limit for Clock")
        slider.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "No limit"))
        slider.performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(5f) }

        assertEquals(30, settings.value.timeLimitFor(clock.key)?.minutes)
        compose.onNodeWithText("30 min a day · 12 min today").assertIsDisplayed()
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(11f) }
        assertEquals(240, settings.value.timeLimitFor(clock.key)?.minutes)
        slider.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "4 h"))
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        assertNull(settings.value.timeLimitFor(clock.key))
        // Another tap folds the slider away.
        compose.onNodeWithText("Clock").performClick()
        compose.onNodeWithContentDescription("Daily limit for Clock").assertDoesNotExist()
    }

    @Test
    fun `apps with a limit come first, hidden ones are there too, work apps can't get one`() {
        val maps = launcherApp("Maps")
        hidden.value = listOf(launcherApp("Bloat"))
        settings.value =
            Settings()
                .withTimeLimit(maps.key, 25)
                .let { it.copy(timeLimits = it.timeLimits.copy(enabled = true)) }
        showRoute(
            appUsage = FakeAppUsage(granted = true),
            startPage = SettingsPage.TimeLimits,
            apps = listOf(launcherApp("Clock"), maps, launcherApp("Teams", work = true)),
        )

        // A length from a file that isn't a step of the slider shows as it is.
        compose.onNodeWithText("25 min a day · 0 min today").performScrollTo().assertIsDisplayed()
        val tops =
            listOf("Maps", "Bloat", "Clock").map {
                compose
                    .onNodeWithText(it)
                    .performScrollTo()
                    .fetchSemanticsNode()
                    .positionInRoot.y
            }
        assertEquals(tops.sorted(), tops)
        compose.onNodeWithText("Teams", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Apps in the work profile", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the reaction at the limit asks first by default and can be the grey icon alone`() {
        timeLimits { it.copy(enabled = true) }
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.TimeLimits)

        compose.onNodeWithText("Ask first").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Gray icon").performClick()

        assertEquals(LimitAction.Mark, settings.value.timeLimits.atLimit)
        compose.onNodeWithText("It can't stop an app that is already open", substring = true).assertExists()
        compose.onNodeWithText("Each day starts again at midnight", substring = true).assertExists()
    }

    @Test
    fun `today's use is read only while the page shows and time limits are on`() {
        val usage = FakeAppUsage(granted = true, used = mapOf("pkg.clock" to Duration.ofMinutes(12)))
        showRoute(appUsage = usage)
        open("Time limits")
        assertEquals(0, usage.reads)

        compose.onNodeWithText("Daily time limits").performClick()
        compose.waitUntil { usage.reads == 1 }
        compose.onNodeWithText("No limit · 12 min today").performScrollTo().assertIsDisplayed()
        Espresso.pressBack()
        leaveAndReturn()

        assertEquals(1, usage.reads)
    }

    @Test
    fun `with time limits off but the access still allowed the page says where to take it back`() {
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.TimeLimits)

        compose.onNodeWithText("Usage access is still allowed", substring = true).assertIsDisplayed()
        compose.onNodeWithText("► Open usage access").performClick()

        // Allowed already, to take it back: nothing to ask.
        compose.onNodeWithText("Allow usage access?").assertDoesNotExist()
        assertEquals(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS, nextStartedActivity()?.action)
    }

    @Test
    fun `an APK on Android 13 and newer gets the steps for restricted settings for the usage access too`() {
        timeLimits { it.copy(enabled = true) }
        showRoute(
            appUsage = FakeAppUsage(granted = false),
            restrictedSettings = true,
            startPage = SettingsPage.TimeLimits,
        )

        compose.onNodeWithText("restricted setting", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("► Open App info").performScrollTo().performClick()

        assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, nextStartedActivity()?.action)
    }

    @Test
    fun `the main page says what is set, and when the usage access is missing`() {
        val usage = FakeAppUsage(granted = false)
        settings.value =
            Settings()
                .withTimeLimit(launcherApp("Clock").key, 30)
                .withTimeLimit(launcherApp("Maps").key, 60)
                .let { it.copy(timeLimits = it.timeLimits.copy(enabled = true)) }
        showRoute(appUsage = usage)

        compose.onNodeWithText("On, but usage access is missing").performScrollTo().assertIsDisplayed()
        usage.granted = true
        leaveAndReturn()
        compose.onNodeWithText("2 apps with a limit").performScrollTo().assertIsDisplayed()
        timeLimits { it.copy(limits = emptyList()) }
        compose.onNodeWithText("On, no app has a limit yet").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `without the usage stats time limits aren't offered`() {
        showRoute()

        compose.onNodeWithText("Time limits").assertDoesNotExist()
    }

    @Test
    fun `the time limits page and its dialog are accessible`() {
        showRoute(
            appUsage = FakeAppUsage(granted = false),
            restrictedSettings = true,
            startPage = SettingsPage.TimeLimits,
        )
        compose.onNodeWithText("Daily time limits").performClick()
        compose.assertAccessible(48 * compose.density.density)

        // A no switches the limits off again (#240): the page, as it is then.
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()
        compose.onNodeWithText("Daily time limits").assertIsOff()
        compose.assertAccessible(48 * compose.density.density)
    }

    /**
     * Time limits on with two apps limited, one of them open with its slider, and today's use of each. Without the
     * access the route reads nothing, so there is no use of today either.
     */
    private fun showTimeLimits(access: Boolean) =
        showPage(
            SettingsPage.TimeLimits,
            sampleState.copy(
                settings =
                    sampleState.settings
                        .withTimeLimit(launcherApp("Signal").key, 30)
                        .withTimeLimit(launcherApp("Maps").key, 90)
                        .let { it.copy(timeLimits = it.timeLimits.copy(enabled = true)) },
                apps = sampleState.favorites,
                usageAccess = access,
                usageToday =
                    if (access) {
                        mapOf("pkg.signal" to Duration.ofMinutes(42), "pkg.maps" to Duration.ofMinutes(75))
                    } else {
                        null
                    },
            ),
        )

    @Test
    fun `screenshot time limits`() {
        showTimeLimits(access = true)
        compose.onRoot().captureRoboImage("SettingsScreen_time_limits.png")
    }

    @Test
    fun `screenshot time limits' apps, one slider open`() {
        showTimeLimits(access = true)
        // The apps, Signal's slider open.
        compose.onNodeWithText("Signal").performScrollTo().performClick()
        compose.onNodeWithText("Apps in the work profile", substring = true).performScrollTo()
        compose.onNodeWithContentDescription("Daily limit for Signal").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_time_limits_apps.png")
    }

    @Test
    fun `screenshot time limits without the usage access`() {
        showTimeLimits(access = false)
        compose.onRoot().captureRoboImage("SettingsScreen_time_limits_no_access.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot time limits in German`() {
        showTimeLimits(access = true)
        compose.onNodeWithText("Signal").performScrollTo().performClick()
        compose.onNodeWithText("Apps im Arbeitsprofil", substring = true).performScrollTo()
        compose.onNodeWithContentDescription("Tageslimit für Signal").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_time_limits_apps_de.png")
    }

    @Test
    fun `screenshot usage access dialog`() {
        showRoute(appUsage = FakeAppUsage(granted = false), startPage = SettingsPage.TimeLimits)
        compose.onNodeWithText("Daily time limits").performClick()

        compose.onNodeWithText("Allow usage access?").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_usage_access_dialog.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot usage access dialog in German`() {
        showRoute(appUsage = FakeAppUsage(granted = false), startPage = SettingsPage.TimeLimits)
        compose.onNodeWithText("Tägliche Zeitlimits").performClick()

        compose.onNodeWithText("Zugriff auf Nutzungsdaten erlauben?").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_usage_access_dialog_de.png")
    }

    // The pixel world (#101)

    private val world get() = settings.value.world

    @Test
    fun `the main page lists the pixel world after the sky, empty until something is on`() {
        showRoute(appUsage = FakeAppUsage(granted = true))

        compose.onNodeWithText("Pixel world").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Nothing turned on yet").assertIsDisplayed()
        val sky =
            compose
                .onNodeWithText("Sky & wallpaper")
                .fetchSemanticsNode()
                .positionInRoot.y
        val clock =
            compose
                .onNodeWithText("Clock & typography")
                .fetchSemanticsNode()
                .positionInRoot.y
        val pixelWorld =
            compose
                .onNodeWithText("Pixel world")
                .fetchSemanticsNode()
                .positionInRoot.y
        assertTrue(pixelWorld in sky..clock)

        settings.value =
            Settings(
                appearance = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Lively)),
                world = WorldSettings(habits = true),
            )
        compose.onNodeWithText("Moving sky · Reacts to your day").assertIsDisplayed()
        settings.value = settings.value.copy(world = WorldSettings(enabled = false, habits = true))
        compose.onNodeWithText("Moving sky · Reacts to your day").assertDoesNotExist()
    }

    @Test
    fun `the main page says when the sky reacts to the day without the usage access`() {
        settings.value = Settings(world = WorldSettings(habits = true))
        val usage = FakeAppUsage(granted = false)
        showRoute(appUsage = usage)

        compose.onNodeWithText("Reacts to your day · usage access missing").performScrollTo().assertIsDisplayed()
        usage.granted = true
        leaveAndReturn()
        compose.onNodeWithText("Reacts to your day").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the pixel world switch hides every part and keeps their choices`() {
        settings.value = Settings(appearance = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Calm)))
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.World)
        compose.onNodeWithText("Movement").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Show the pixel world").performClick()

        assertFalse(world.enabled)
        compose.onNodeWithText("reads nothing of your day", substring = true).assertIsDisplayed()
        compose.onNodeWithText("keep working", substring = true).assertIsDisplayed()
        listOf("Movement", "Your day in the sky".uppercase(), "Reacts to your day").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
        assertEquals(MovingSkyMode.Calm, settings.value.appearance.movingSky.mode)

        compose.onNodeWithText("Show the pixel world").performClick()
        assertTrue(world.enabled)
        compose.onNodeWithText("Clouds, stars and the moon, slowly.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `reacting to the day is off until chosen and explains the usage access first`() {
        showRoute(appUsage = FakeAppUsage(granted = false), startPage = SettingsPage.World)
        compose.onNodeWithText("Daily goal").assertDoesNotExist()

        // A no turns it off again (#240).
        compose.onNodeWithText("Reacts to your day").performScrollTo().performClick()
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()
        assertFalse(world.habits)

        compose.onNodeWithText("Reacts to your day").performScrollTo().performClick()

        assertTrue(world.habits)
        compose.onNodeWithText("Allow usage access?").assertIsDisplayed()
        compose.onNodeWithText("The pixel world needs Android's usage access", substring = true).assertIsDisplayed()
        compose.onNodeWithText("► Agree and open settings").performScrollTo().performClick()
        assertEquals(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS, nextStartedActivity()?.action)
        compose.onNodeWithText("Allow usage access?").assertDoesNotExist()

        // Still without it, the page says so and asks again; No, thanks keeps the sky reacting.
        compose.onNodeWithText("Not granted", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("► Allow usage access").performScrollTo().performClick()
        compose.onNodeWithText("The pixel world needs Android's usage access", substring = true).assertIsDisplayed()
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()
        compose.onNodeWithText("Allow usage access?").assertDoesNotExist()
        assertTrue(world.habits)
        assertNull(nextStartedActivity())
    }

    @Test
    fun `with the usage access the sky reacts without a question`() {
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.World)

        compose.onNodeWithText("Reacts to your day").performScrollTo().performClick()

        assertTrue(world.habits)
        compose.onNodeWithText("Allow usage access?").assertDoesNotExist()
        compose.onNodeWithText("Granted").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Reacts to your day").performScrollTo().performClick()
        assertFalse(world.habits)
        compose.onNodeWithText("Daily goal").assertDoesNotExist()
    }

    @Test
    fun `the daily goal moves in half hours, from half an hour to eight hours`() {
        settings.value = Settings(world = WorldSettings(habits = true))
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.World)
        val goal = compose.onNodeWithContentDescription("Daily goal")
        goal.performScrollTo().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "2 h"))

        goal.performSemanticsAction(SemanticsActions.SetProgress) { it(3f) }
        assertEquals(90, world.goalMinutes)
        goal.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1 h 30 min"))
        goal.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        assertEquals(30, world.goalMinutes)
        goal.performSemanticsAction(SemanticsActions.SetProgress) { it(99f) }
        assertEquals(480, world.goalMinutes)
    }

    @Test
    fun `notifications can add clouds, and say they need the dots`() {
        settings.value = Settings(world = WorldSettings(habits = true))
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.World)
        val needs = "Works while notification dots are on (Notifications & media)"
        compose.onNodeWithText(needs).performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Notifications add clouds").performClick()
        assertTrue(world.notifications)
        settings.value = settings.value.copy(notifications = NotificationSettings(dots = true))
        compose.onNodeWithText("Counts the notifications with a dot, never reads them").assertExists()
        compose.onNodeWithText(needs).assertDoesNotExist()
    }

    @Test
    fun `the details on tap are off until chosen, and only offered while the sky reacts`() {
        settings.value = Settings(world = WorldSettings(habits = true))
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.World)
        val details = "A tap on empty sky on home shows today's time in apps and unlocks"
        compose.onNodeWithText(details).performScrollTo().assertIsDisplayed()
        assertFalse(world.details)

        compose.onNodeWithText("Details on tap").performClick()
        assertTrue(world.details)
        compose.onNodeWithText("Details on tap").performClick()
        assertFalse(world.details)

        // Kept, but not offered, while the sky doesn't react: there would be nothing to show.
        compose.onNodeWithText("Details on tap").performClick()
        compose.onNodeWithText("Reacts to your day").performScrollTo().performClick()
        compose.onNodeWithText("Details on tap").assertDoesNotExist()
        assertTrue(world.details)
    }

    @Test
    fun `without the usage stats only the moving sky is offered`() {
        showRoute(startPage = SettingsPage.World)

        compose.onNodeWithText("Movement").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Reacts to your day").assertDoesNotExist()
    }

    @Test
    fun `time limits off say the access is still used while the pixel world reads it`() {
        settings.value = Settings(world = WorldSettings(habits = true))
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.TimeLimits)

        compose.onNodeWithText("the pixel world uses it", substring = true).assertIsDisplayed()
        compose.onNodeWithText("reads nothing while time limits are off", substring = true).assertDoesNotExist()
    }

    @Test
    fun `time limits on say what the pixel world reads of the access too, while it reads it`() {
        settings.value = Settings(world = WorldSettings(habits = true), timeLimits = TimeLimitSettings(enabled = true))
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.TimeLimits)

        compose.onNodeWithText("when the phone was unlocked", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("this page is on screen, and never", substring = true).assertDoesNotExist()

        // Without the world reacting, only the time limits' part.
        settings.value = settings.value.copy(world = WorldSettings(habits = false))
        compose.onNodeWithText("this page is on screen, and never", substring = true).assertIsDisplayed()
        compose.onNodeWithText("when the phone was unlocked", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the pixel world's page and its question are accessible`() {
        settings.value = Settings(world = WorldSettings(habits = true))
        showRoute(appUsage = FakeAppUsage(granted = false), restrictedSettings = true, startPage = SettingsPage.World)
        compose.assertAccessible(48 * compose.density.density)

        compose.onNodeWithText("► Allow usage access").performScrollTo().performClick()
        compose.onNodeWithText("Allow usage access?").assertIsDisplayed()
        compose.assertAccessible(48 * compose.density.density)
    }

    /** The pixel world's page as it is with the sky reacting and without the usage access. */
    private fun showWorld(world: WorldSettings = WorldSettings(habits = true)) =
        showPage(
            SettingsPage.World,
            sampleState.copy(settings = sampleState.settings.copy(world = world), usageAccess = false),
        )

    @Test
    fun `screenshot the pixel world`() {
        showWorld()
        compose.onRoot().captureRoboImage("SettingsScreen_world.png")
    }

    @Test
    fun `screenshot the pixel world's day, further down`() {
        showWorld()
        compose.onNodeWithText("► Allow usage access").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_world_day.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the pixel world in German`() {
        showWorld()
        compose.onNodeWithText("► Zugriff auf Nutzungsdaten erlauben").performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_world_day.png")
    }

    @Test
    fun `screenshot the pixel world off`() {
        showWorld(WorldSettings(enabled = false))
        compose.onRoot().captureRoboImage("SettingsScreen_world_off.png")
    }

    @Test
    fun `screenshot the pixel world's usage access question`() {
        showRoute(appUsage = FakeAppUsage(granted = false), startPage = SettingsPage.World)
        compose.onNodeWithText("Reacts to your day").performScrollTo().performClick()

        compose.onNodeWithText("Allow usage access?").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_world_access.png")
    }

    // The pixel pet (#94), on the pixel world's page

    private val pet get() = settings.value.pet

    @Test
    fun `the pixel pet is off until turned on, then its colour and name apply at once`() {
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.World)
        compose.onNodeWithText("Show the pixel pet").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Color").assertDoesNotExist()

        compose.onNodeWithText("Show the pixel pet").performClick()
        assertTrue(pet.enabled)
        compose.onNodeWithContentDescription("Plum").performScrollTo().performClick()
        assertEquals(PetSkin.Plum, pet.skin)
        compose.onNodeWithContentDescription("Plum").assertIsSelected()

        compose.onNode(hasSetTextAction()).performScrollTo()
        compose.mainClock.autoAdvance = false
        compose.onNode(hasSetTextAction()).performTextInput("Pixel")
        compose.mainClock.advanceTimeBy(100)
        // Not a write per letter.
        assertEquals("", pet.name)
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals("Pixel", pet.name)
        // At most 12 characters, so the name fits its bubble on home; Done stores it at once.
        compose.onNode(hasSetTextAction()).performTextInput(" the cat from next door")
        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals("Pixel the ca", pet.name)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("naps after a calm half hour", substring = true).performScrollTo().assertIsDisplayed()
        compose.assertAccessible(48 * compose.density.density)

        // Off, its choices stay for the next time.
        compose.onNodeWithText("Show the pixel pet").performScrollTo().performClick()
        assertEquals(PetSettings(enabled = false, skin = PetSkin.Plum, name = "Pixel the ca"), pet)
        compose.onNodeWithText("Color").assertDoesNotExist()
    }

    @Test
    fun `the pet's kind is picked above its colour, each in the colour chosen, stored at once (#323, #325)`() {
        settings.value = Settings(pet = PetSettings(enabled = true, skin = PetSkin.Mint))
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.World)
        compose.onNodeWithText("Kind").performScrollTo().assertIsDisplayed()
        assertEquals(PetKind.Critter, pet.kind)
        compose.onNodeWithContentDescription("Critter").assertIsSelected()
        // Above the colour.
        val kind = compose.onNodeWithText("Kind").fetchSemanticsNode().boundsInRoot
        val colour = compose.onNodeWithText("Color").fetchSemanticsNode().boundsInRoot
        assertTrue(kind.bottom <= colour.top, "$kind $colour")

        val names =
            listOf(
                "Pup",
                "Bunny",
                "Robot",
                "Slime",
                "Baby dragon",
                "Ghost",
                "Owl",
                "Frog",
                "Penguin",
                "Hamster",
                "Crab",
                "Octopus",
            )
        assertEquals(PetKind.entries.size - 1, names.size)
        names.zip(PetKind.entries.drop(1)).forEach { (name, kind) ->
            compose.onNodeWithContentDescription(name).performScrollTo().performClick()
            assertEquals(kind, pet.kind)
            compose.onNodeWithContentDescription(name).assertIsSelected()
            compose.onNodeWithContentDescription("Critter").assertIsNotSelected()
        }
        // All thirteen wrap onto a few lines, none cut off at the side.
        val width =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .boundsInRoot.width
        (names + "Critter").forEach { name ->
            val bounds = compose.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot
            assertTrue(bounds.left >= 0f && bounds.right <= width, "$name $bounds")
        }
        // The colour stays as it was, and a new colour keeps the kind.
        assertEquals(PetSkin.Mint, pet.skin)
        compose.onNodeWithContentDescription("Plum").performScrollTo().performClick()
        assertEquals(PetSettings(enabled = true, skin = PetSkin.Plum, kind = PetKind.Octopus), pet)
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot the pet's kinds, a pup chosen, in its colour (#323)`() {
        val pup = PetSettings(enabled = true, skin = PetSkin.Mint, kind = PetKind.Pup, name = "Pixel")
        showPage(SettingsPage.World, sampleState.copy(settings = sampleState.settings.copy(pet = pup)))
        compose.onNodeWithText("Name").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_pet_kind.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `the pet's kinds are named in German too (#323, #325)`() {
        settings.value = Settings(pet = PetSettings(enabled = true))
        showRoute(appUsage = FakeAppUsage(granted = true), startPage = SettingsPage.World)
        compose.onNodeWithText("Art").performScrollTo().assertIsDisplayed()
        listOf(
            "Kerlchen",
            "Welpe",
            "Häschen",
            "Roboter",
            "Schleim",
            "Drachenbaby",
            "Gespenst",
            "Eule",
            "Frosch",
            "Pinguin",
            "Hamster",
            "Krabbe",
            "Oktopus",
        ).forEach { name ->
            compose.onNodeWithContentDescription(name).assertExists()
        }
    }

    @Test
    fun `the main page names the pet on the pixel world's row, until the world is off`() {
        settings.value = Settings(pet = PetSettings(enabled = true, name = "Pixel"))
        showRoute(appUsage = FakeAppUsage(granted = true))

        compose.onNodeWithText("Pixel pet").performScrollTo().assertIsDisplayed()
        settings.value =
            settings.value.copy(appearance = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Calm)))
        compose.onNodeWithText("Moving sky · Pixel pet").performScrollTo().assertIsDisplayed()

        settings.value = settings.value.copy(world = WorldSettings(enabled = false))
        compose.onNodeWithText("Moving sky · Pixel pet").assertDoesNotExist()
        assertTrue(settings.value.pet.enabled)
    }

    @Test
    fun `without the usage stats the pet doesn't promise to follow the day`() {
        settings.value = Settings(pet = PetSettings(enabled = true))
        showRoute(startPage = SettingsPage.World)

        compose.onNodeWithText("No points, no streaks", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("naps after a calm half hour", substring = true).assertDoesNotExist()
    }

    /** The pixel world's page down to the end of its pet's section, a mint pet called Pixel. */
    private fun showPet(last: String) {
        val mint = PetSettings(enabled = true, skin = PetSkin.Mint, name = "Pixel")
        val state = sampleState.copy(settings = sampleState.settings.copy(pet = mint), usageAccess = true)
        showPage(SettingsPage.World, state)
        compose.onNodeWithText(last, substring = true).performScrollTo()
    }

    @Test
    fun `screenshot the pixel pet's settings`() {
        showPet("No points, no streaks")
        compose.onRoot().captureRoboImage("SettingsScreen_world_pet.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the pixel pet's settings in German`() {
        showPet("Keine Punkte, keine Tageszähler")
        compose.onRoot().captureRoboImage("Settings_de_world_pet.png")
    }

    // Wallpaper and background

    @Test
    fun `sky and dithering apply at once`() {
        showRoute()
        open("Sky & wallpaper")

        compose.onNodeWithContentDescription("Forest").performClick()
        assertEquals(Sky.Forest, settings.value.appearance.sky)
        compose.onNodeWithText("Dithering").performClick()
        assertFalse(settings.value.appearance.dithering)
    }

    @Test
    fun `a world over the sky is chosen with the sky, none until chosen (#303)`() {
        showRoute()
        open("Sky & wallpaper")
        assertEquals(Backdrop.None, settings.value.appearance.backdrop)

        // A world's card shows it full size first (#337), where it is chosen.
        compose.onNodeWithContentDescription("Pirate island").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Choose").performClick()
        assertEquals(Backdrop.PirateIsland, settings.value.appearance.backdrop)
        compose.onNodeWithContentDescription("Tentacle cartoon").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Choose").performClick()
        assertEquals(Backdrop.TentacleCartoon, settings.value.appearance.backdrop)
        compose.onNodeWithContentDescription("None").performScrollTo().performClick()
        assertEquals(Backdrop.None, settings.value.appearance.backdrop)
    }

    @Test
    fun `the settings search finds the worlds on the sky's page (#303)`() {
        showRoute()
        searchField.performTextInput("backdrop")
        compose.onNodeWithText("Backdrop").performClick()

        compose.onNodeWithContentDescription("Pirate island").assertExists()
    }

    @Test
    fun `screenshot the worlds over the sky`() {
        showPage(
            SettingsPage.Wallpaper,
            sampleState.copy(
                settings =
                    sampleState.settings.copy(
                        appearance = sampleState.settings.appearance.copy(backdrop = Backdrop.PirateIsland),
                    ),
            ),
        )
        compose.onNodeWithContentDescription("Tentacle cartoon").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_wallpaper_backdrop.png")
    }

    @Test
    fun `the background's strength goes from full down to a quarter in steps of five percent (#346)`() {
        showRoute()
        open("Sky & wallpaper")
        val strength = compose.onNodeWithContentDescription("Background strength")
        strength.performScrollTo().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "100 %"))
        assertEquals(100, settings.value.appearance.backgroundStrength)

        strength.performSemanticsAction(SemanticsActions.SetProgress) { it(10f) }
        assertEquals(50, settings.value.appearance.backgroundStrength)
        strength.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "50 %"))
        strength.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        assertEquals(25, settings.value.appearance.backgroundStrength)
        strength.performSemanticsAction(SemanticsActions.SetProgress) { it(99f) }
        assertEquals(100, settings.value.appearance.backgroundStrength)
    }

    @Test
    fun `the settings search finds the background's strength (#346)`() {
        showRoute()
        searchField.performTextInput("transparency")
        compose.onNodeWithText("Sky & wallpaper").performClick()

        compose.onNodeWithContentDescription("Background strength").assertExists()
    }

    @Test
    fun `screenshot the background at half strength in the settings (#346)`() {
        showPage(
            SettingsPage.Wallpaper,
            sampleState.copy(
                settings =
                    sampleState.settings.copy(
                        appearance =
                            sampleState.settings.appearance.copy(
                                backdrop = Backdrop.PirateIsland,
                                backgroundStrength = 50,
                            ),
                    ),
            ),
        )
        compose.onRoot().captureRoboImage("SettingsScreen_wallpaper_strength.png")
    }

    @Test
    fun `the sky can follow the sun instead of a fixed gradient`() {
        showRoute()
        open("Sky & wallpaper")
        compose
            .onNodeWithText(
                "From your time zone. Pick a weather place for exact times.",
            ).assertIsDisplayed()

        compose.onNodeWithText("Follows the sun").performClick()

        assertTrue(settings.value.appearance.skyFollowsSun)
        compose.onNodeWithText("Night → dawn → day → dusk", substring = true).assertIsDisplayed()
        // The fixed skies aren't offered while it follows the sun.
        compose.onNodeWithContentDescription("Forest").assertDoesNotExist()
        Espresso.pressBack()
        compose.onNodeWithText("Follows the sun").assertIsDisplayed()
    }

    @Test
    fun `with a weather place the sun follows that place`() {
        settings.value = Settings(weather = WeatherSettings(place = berlin))
        showRoute()
        open("Sky & wallpaper")

        compose
            .onNodeWithText("Sunrise and sunset at your weather place")
            .assertIsDisplayed()
    }

    @Test
    fun `the sky can become the lock screen wallpaper only`() {
        showRoute()
        open("Sky & wallpaper")

        compose.onNodeWithText("► Lock screen").performScrollTo().performClick()

        compose.onNodeWithText("Wallpaper set").assertIsDisplayed()
        val wallpapers = shadowOf(WallpaperManager.getInstance(app))
        assertNotNull(wallpapers.getBitmap(WallpaperManager.FLAG_LOCK))
        assertNull(wallpapers.getBitmap(WallpaperManager.FLAG_SYSTEM))
    }

    @Test
    fun `a sky that follows the sun can change four times a day and have dark nights`() {
        settings.value = settings.value.copy(appearance = settings.value.appearance.copy(skyFollowsSun = true))
        showRoute()
        open("Sky & wallpaper")

        compose.onNodeWithText("Changes per day").performScrollTo()
        compose.onNodeWithText("4").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Dark nights").performScrollTo().performClick()

        assertEquals(SkySteps.Four, settings.value.appearance.skySteps)
        assertTrue(settings.value.appearance.darkNights)
    }

    @Test
    fun `the wallpaper can be kept in sync with the sky`() {
        showRoute()
        open("Sky & wallpaper")
        assertEquals(WallpaperSync.Off, settings.value.appearance.wallpaperSync)

        compose.onNodeWithText("Keep in sync").performScrollTo()
        compose.onAllNodesWithText("Both")[0].performScrollTo().performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(WallpaperSync.Both, settings.value.appearance.wallpaperSync)
    }

    @Test
    fun `the sky can become the wallpaper of both screens`() {
        showRoute()
        open("Sky & wallpaper")

        compose.onNodeWithText("► Both").performScrollTo().performClick()

        val wallpapers = shadowOf(WallpaperManager.getInstance(app))
        val lock = assertNotNull(wallpapers.getBitmap(WallpaperManager.FLAG_LOCK))
        assertNotNull(wallpapers.getBitmap(WallpaperManager.FLAG_SYSTEM))
        // The exact screen size. (Robolectric ignores the size hint to Android, so that is checked on the phone.)
        val screen = app.resources.displayMetrics
        assertEquals(screen.widthPixels to screen.heightPixels, lock.width to lock.height)
    }

    @Test
    fun `a phone that doesn't allow wallpapers says so`() {
        shadowOf(WallpaperManager.getInstance(app)).setIsSetWallpaperAllowed(false)
        showRoute()
        open("Sky & wallpaper")

        compose.onNodeWithText("► Home screen").performScrollTo().performClick()

        compose.onNodeWithText("This phone doesn't allow changing the wallpaper").assertIsDisplayed()
    }

    // Weather

    @Test
    fun `weather is off by default and switching it on asks for a place`() {
        showRoute()
        compose.onNodeWithText("Off: no network access at all").assertIsDisplayed()
        open("Weather")

        compose.onNodeWithText("Weather on home").performClick()

        assertTrue(settings.value.weather.enabled)
        compose.onNodeWithText("City or postcode").assertIsDisplayed()
        compose.onNodeWithText("Only what you type is sent, to Open-Meteo.").assertIsDisplayed()
    }

    @Test
    fun `weather on home is a switch with its state (#277)`() {
        settings.value = Settings(weather = WeatherSettings(enabled = true, place = berlin))
        showRoute()
        open("Weather")

        compose.onNodeWithText("Weather on home").assertIsOn()
        compose.onNodeWithText("Weather on home").performClick()

        assertFalse(settings.value.weather.enabled)
        compose.onNodeWithText("Weather on home").assertIsOff()
        compose.onNodeWithText("Off: no network access at all").assertIsDisplayed()
    }

    @Test
    fun `settings rows are buttons that say what a tap does (#277)`() {
        showRoute()

        fun clickLabel(text: String) =
            compose
                .onNode(hasText(text) and hasClickAction())
                .performScrollTo()
                .fetchSemanticsNode()
                .config[SemanticsActions.OnClick]
                .label

        fun role(text: String) =
            compose.onNode(hasText(text) and hasClickAction()).fetchSemanticsNode().config[SemanticsProperties.Role]

        assertEquals("Open", clickLabel("Weather"))
        assertEquals(Role.Button, role("Weather"))
        open("Clock & typography")
        assertEquals("Change", clickLabel("Clock format"))
        assertEquals(Role.Button, role("Clock format"))
    }

    @Test
    fun `behind a question the page is out of TalkBack's reach, and back after it (#277)`() {
        showRoute(appUsage = FakeAppUsage(granted = false), startPage = SettingsPage.TimeLimits)

        compose.onNodeWithText("Daily time limits").performClick()
        compose.onNodeWithText("Allow usage access?").assertIsDisplayed()
        // The merged tree is the one TalkBack reads.
        compose.onAllNodesWithText("Daily time limits").assertCountEquals(0)
        compose.onNodeWithText("► No, thanks").performScrollTo().performClick()

        compose.onNodeWithText("Daily time limits").assertIsDisplayed()
    }

    @Test
    fun `weather on without a place says so on the main page (#235)`() {
        showRoute()
        open("Weather")
        compose.onNodeWithText("Weather on home").performClick()
        // Back from the place page and from the weather page without picking one.
        Espresso.pressBack()
        Espresso.pressBack()

        assertTrue(settings.value.weather.enabled)
        compose.onNodeWithText("On, but no place").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a place is found by name and picked`() {
        showRoute()
        open("Weather")
        compose.onNodeWithText("Weather on home").performClick()

        compose.onNode(hasSetTextAction()).performTextInput("Ber")
        compose.waitUntil(3_000) { compose.onAllNodesWithText("New Hampshire, USA").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Land Berlin, Deutschland").performClick()

        assertEquals(listOf("Ber"), searched)
        assertEquals(WeatherSettings(enabled = true, place = berlin), settings.value.weather)
        compose.onNodeWithText("Fixed: Berlin, Land Berlin, Deutschland").assertIsDisplayed()
    }

    @Test
    fun `a fixed place is saved where the phone is now, once the permission is there`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        showRoute()
        open("Weather")
        compose.onNodeWithText("Weather on home").performClick()

        // Fixed comes first: nothing follows the phone unless chosen.
        compose.onNodeWithText("Fixed").assertIsSelected()
        compose.onNodeWithText("Use where you are now", substring = true).performClick()

        compose.waitUntil(3_000) { settings.value.weather.place != null }
        assertEquals(1, located)
        assertEquals(WeatherSettings(enabled = true, place = WeatherPlace.here(52.5, 13.4)), settings.value.weather)
        compose.onNodeWithText("Fixed: Saved location (52.5° N, 13.4° E)").assertIsDisplayed()
    }

    @Test
    fun `where you are now says so when Android can't tell, and keeps the place`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        here = null
        weather { WeatherSettings(enabled = true, place = berlin) }
        showRoute()
        open("Weather")
        compose.onNodeWithText("Weather location").performClick()

        compose.onNodeWithText("Use where you are now", substring = true).performClick()

        val failed = "Couldn't find where you are. Try again in a moment, or search for a place."
        compose.waitUntil(3_000) { compose.onAllNodesWithText(failed).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(WeatherSettings(enabled = true, place = berlin), settings.value.weather)
    }

    @Test
    fun `where you are now asks nothing of Android without the permission`() {
        weather { WeatherSettings(enabled = true, place = berlin) }
        showRoute()
        open("Weather")
        compose.onNodeWithText("Weather location").performClick()

        compose.onNodeWithText("Use where you are now", substring = true).performClick()
        compose.waitForIdle()

        assertEquals(0, located)
        assertEquals(WeatherSettings(enabled = true, place = berlin), settings.value.weather)
    }

    @Test
    fun `dynamic shows as in use, and fixed offers the place kept from before`() {
        weather { WeatherSettings(enabled = true, place = berlin, approximateLocation = true) }
        showRoute()
        open("Weather")
        compose.onNodeWithText("Dynamic: follows the phone (rounded to about 10 km)").performClick()

        compose.onNodeWithText("Dynamic").assertIsSelected()
        compose.onNodeWithText("In use").assertIsDisplayed()
        compose.onNodeWithText("Fixed").performClick()
        compose.onNodeWithText("Tap to use it again").assertIsDisplayed()
        compose.onNodeWithText("Berlin, Land Berlin, Deutschland").performClick()

        assertEquals(WeatherSettings(enabled = true, place = berlin), settings.value.weather)
        compose.onNodeWithText("Fixed: Berlin, Land Berlin, Deutschland").assertIsDisplayed()
    }

    @Test
    fun `screenshot the weather location, fixed`() {
        weather { WeatherSettings(enabled = true, place = WeatherPlace.here(52.5, 13.4)) }
        showRoute(startPage = SettingsPage.WeatherPlace)
        compose.onNodeWithText("Saved location (52.5° N, 13.4° E)").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_weather_location_fixed.png")
    }

    @Test
    fun `screenshot the weather location, dynamic`() {
        weather { WeatherSettings(enabled = true, place = WeatherPlace.here(52.5, 13.4)) }
        showRoute(startPage = SettingsPage.WeatherPlace)
        compose.onNodeWithText("Dynamic").performClick()
        compose.onNodeWithText("Use dynamic location", substring = true).assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_weather_location_dynamic.png")
    }

    @Test
    fun `a failed search says so and one letter searches nothing`() {
        searchFailure = IOException("offline")
        weather { WeatherSettings(enabled = true) }
        showRoute()
        open("Weather")
        compose.onNodeWithText("Weather location").performClick()

        compose.onNode(hasSetTextAction()).performTextInput("B")
        compose.waitForIdle()
        assertEquals(emptyList(), searched)
        compose.onNode(hasSetTextAction()).performTextInput("e")
        val failed = "Couldn't search. Check the connection."
        compose.waitUntil(3_000) { compose.onAllNodesWithText(failed).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the Search key searches again after a failure, and only then`() {
        searchFailure = IOException("offline")
        weather { WeatherSettings(enabled = true) }
        showRoute()
        open("Weather")
        compose.onNodeWithText("Weather location").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Berlin")
        val failed = hasText("Couldn't search. Check the connection.")
        compose.waitUntil(3_000) { compose.onAllNodes(failed).fetchSemanticsNodes().isNotEmpty() }
        // TalkBack says how it went by itself.
        compose
            .onNode(failed)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))

        // The connection is back.
        searchFailure = null
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.waitUntil(3_000) { compose.onAllNodesWithText("New Hampshire, USA").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf("Berlin", "Berlin"), searched)

        // Found: the same name isn't asked for once more.
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals(listOf("Berlin", "Berlin"), searched)
    }

    @Test
    fun `after a failed search typing waits for its pause again, the Search key doesn't`() {
        searchFailure = IOException("offline")
        weather { WeatherSettings(enabled = true) }
        showRoute()
        open("Weather")
        compose.onNodeWithText("Weather location").performClick()
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("Be")
        compose.waitUntil(3_000) { searched.isNotEmpty() }
        compose.waitForIdle()

        // From here in steps shorter than the pause, which waitForIdle would skip.
        compose.mainClock.autoAdvance = false
        listOf("r", "l", "i", "n").forEach { letter ->
            field.performTextInput(letter)
            compose.mainClock.advanceTimeBy(100)
        }
        assertEquals(listOf("Be"), searched)

        field.performImeAction()
        compose.mainClock.advanceTimeBy(100)
        assertEquals(listOf("Be", "Berlin"), searched)

        // The name typed isn't searched once more when the pause would have been over.
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf("Be", "Berlin"), searched)
    }

    @Test
    fun `approximate location is used once the permission is there`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        weather { WeatherSettings(enabled = true, place = berlin) }
        showRoute()
        open("Weather")

        compose.onNodeWithText("Weather location").performClick()
        compose.onNodeWithText("Dynamic").performClick()
        compose.onNodeWithText("Use dynamic location", substring = true).performClick()

        assertTrue(settings.value.weather.approximateLocation)
        compose.onNodeWithText("Dynamic: follows the phone (rounded to about 10 km)").assertIsDisplayed()
    }

    @Test
    fun `the approximate location without its permission says so on its row and page, and can be allowed (#105)`() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        weather { WeatherSettings(enabled = true, approximateLocation = true) }
        showRoute()
        val missing = "No location access, so home shows no weather. Allow it, or choose a place."
        compose.onNodeWithText("On, but no location access").assertDoesNotExist()

        // Taken back in Android's settings while PixelBuddy was away.
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        leaveAndReturn()
        compose.onNodeWithText("On, but no location access").performScrollTo().assertIsDisplayed()
        open("Weather")
        compose.onNodeWithText(missing).assertIsDisplayed()

        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        compose.onNodeWithText("Allow location access", substring = true).performClick()

        compose.onNodeWithText(missing).assertDoesNotExist()
        assertTrue(settings.value.weather.approximateLocation)
        Espresso.pressBack()
        compose.onNodeWithText("On, but no location access").assertDoesNotExist()
    }

    @Test
    fun `a place by name needs no location permission`() {
        weather { WeatherSettings(enabled = true, place = berlin) }
        showRoute()

        compose.onNodeWithText("On, but no location access").assertDoesNotExist()
        open("Weather")
        compose.onNodeWithText("No location access", substring = true).assertDoesNotExist()
    }

    @Test
    fun `screenshot weather without location access`() {
        showPage(
            SettingsPage.Weather,
            sampleState.copy(
                weather =
                    WeatherOptions(
                        WeatherSettings(enabled = true, approximateLocation = true),
                        locationAccess = false,
                    ),
            ),
        )
        compose.onRoot().captureRoboImage("SettingsScreen_weather_no_access.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the calendar without access in German`() {
        showWithoutAccess(SettingsPage.Calendar)
        compose.onRoot().captureRoboImage("Settings_de_Calendar_no_access.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the weather without access in German`() {
        showWithoutAccess(SettingsPage.Weather)
        compose.onRoot().captureRoboImage("Settings_de_Weather_no_access.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the main page with missing permissions in German`() {
        showWithoutAccess(SettingsPage.Main)
        compose.onNodeWithText("An, aber kein Zugriff auf den Kalender").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("An, aber kein Zugriff auf den Standort").assertIsDisplayed()
        compose.onRoot().captureRoboImage("Settings_de_Main_no_access.png")
    }

    /** The calendar and the weather on, without their permissions. */
    private fun showWithoutAccess(page: SettingsPage) {
        val state =
            sampleState.copy(
                settings =
                    sampleState.settings.copy(
                        calendar = CalendarSettings(enabled = true),
                        weather = WeatherSettings(enabled = true, approximateLocation = true),
                    ),
                weather =
                    WeatherOptions(
                        WeatherSettings(enabled = true, approximateLocation = true),
                        locationAccess = false,
                    ),
                calendars = emptyList(),
                calendarAccess = false,
            )
        compose.setContent { SettingsScreen(page, state, onAction = {}, zone = ZoneOffset.UTC) }
    }

    @Test
    fun `the unit cycles through automatic, Celsius and Fahrenheit`() {
        weather { WeatherSettings(enabled = true, place = berlin) }
        showRoute()
        open("Weather")

        compose.onNodeWithText("Automatic", substring = true).performClick()
        assertEquals(TemperatureUnit.Celsius, settings.value.weather.unit)
        compose.onNodeWithText("°C").performClick()
        assertEquals(TemperatureUnit.Fahrenheit, settings.value.weather.unit)
        compose.onNodeWithText("°F").performClick()
        assertEquals(TemperatureUnit.System, settings.value.weather.unit)
    }

    @Test
    fun `a tap on the weather can open an app or refresh`() {
        weather { WeatherSettings(enabled = true, place = berlin) }
        showRoute()
        open("Weather")

        compose.onNodeWithText("Tap on the weather").performClick()
        compose.onNodeWithText("Teams (work)").assertIsDisplayed()
        compose.onNodeWithText("Clock").performClick()
        assertEquals(launcherApp("Clock").key, settings.value.weather.tapApp)
        compose.onNodeWithText("Clock").assertIsDisplayed()

        compose.onNodeWithText("Tap on the weather").performClick()
        compose.onNodeWithText("Refresh the weather").performClick()
        assertEquals(null, settings.value.weather.tapApp)
    }

    // About

    @Test
    fun `the weather data attribution links to Open-Meteo`() {
        showRoute()
        open("About")

        compose.onNodeWithText("Weather data by Open-Meteo.com").performClick()

        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://open-meteo.com/", intent.dataString)
    }

    @Test
    fun `the source code link opens the repository`() {
        showRoute()
        open("About")

        compose.onNodeWithText("Source code").performClick()

        assertEquals("https://github.com/nobuddyorg/PixelBuddy", shadowOf(app).nextStartedActivity.dataString)
    }

    @Test
    fun `the privacy policy opens PRIVACY_md`() {
        showRoute()
        open("About")

        // Named as Google Play wants it (#75).
        compose.onNodeWithText("Privacy policy").performScrollTo().performClick()

        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://github.com/nobuddyorg/PixelBuddy/blob/main/PRIVACY.md", intent.dataString)
    }

    @Test
    fun `the legal notice opens nobuddy_org's`() {
        showRoute()
        open("About")

        compose.onNodeWithText("Legal notice").performScrollTo().performClick()

        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://nobuddy.org/about", intent.dataString)
    }

    @Test
    fun `buy me a coffee opens the Buy Me a Coffee page in the GitHub build`() {
        showRoute(donations = Donations.buyMeACoffee("nobuddy"))
        open("About")

        compose.onNodeWithText("buymeacoffee.com/nobuddy").assertExists()
        compose.onNodeWithText("Buy me a coffee ☕").performScrollTo().performClick()

        val intent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://buymeacoffee.com/nobuddy", intent.dataString)
    }

    @Test
    fun `without a way to donate there is no coffee row`() {
        showRoute()
        open("About")

        compose.onNodeWithText("Buy me a coffee ☕").assertDoesNotExist()
    }

    /** Google Play's coffees without Google Play. */
    private class FakeShop : Donations.Shop {
        override val state = MutableStateFlow(CoffeeShop())
        var opened = 0
        val bought = mutableListOf<Coffee>()

        override fun open() {
            opened++
        }

        override fun buy(
            activity: Activity,
            coffee: Coffee,
        ) {
            bought += coffee
        }

        override fun close() {}
    }

    @Test
    fun `the Play build buys coffees through Google Play and says thank you`() {
        val shop = FakeShop()
        showRoute(donations = shop)
        open("About")

        compose.onNodeWithText("Through Google Play").assertExists()
        assertEquals(0, shop.opened)
        compose.onNodeWithText("Buy me a coffee ☕").performScrollTo().performClick()
        compose.onNodeWithText("Asking Google Play…").assertIsDisplayed()
        assertEquals(1, shop.opened)

        val small = Coffee("coffee_small", "Small coffee", "€1.99")
        shop.state.value =
            CoffeeShop(listOf(small, Coffee("coffee_large", "Large coffee", "€4.99")), CoffeeStatus.Ready)
        compose.onNodeWithText("► Large coffee · €4.99").assertIsDisplayed()
        compose.onNodeWithText("► Small coffee · €1.99").performClick()
        assertEquals(listOf(small), shop.bought)
        assertEquals(null, shadowOf(app).nextStartedActivity)

        shop.state.value = shop.state.value.copy(status = CoffeeStatus.Thanks)
        compose.onNodeWithText("Thank you for the coffee! ☕").assertIsDisplayed()
    }

    @Test
    fun `the coffee page says when Google Play has no coffees, waits for a payment or fails`() {
        val shop = FakeShop()
        showRoute(donations = shop)
        open("About")
        compose.onNodeWithText("Buy me a coffee ☕").performScrollTo().performClick()

        listOf(
            CoffeeStatus.Unavailable to "Google Play has no coffees right now.",
            CoffeeStatus.Pending to "Google Play is still waiting for the payment. Thank you already!",
            CoffeeStatus.Failed to "The purchase didn’t go through.",
            // Charged, but not consumed yet: not a failure (#241).
            CoffeeStatus.Unconfirmed to
                "Paid, but Google Play hasn’t confirmed it yet. PixelBuddy asks again later. Thank you!",
        ).forEach { (status, text) ->
            shop.state.value = CoffeeShop(status = status)
            compose.onNodeWithText(text).assertIsDisplayed()
        }
        compose.onNodeWithText("A coffee is a small thank-you", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the licences include the full font licence`() {
        showRoute()
        open("About")
        open("Licenses")

        compose.onNodeWithText("SIL Open Font License 1.1").assertIsDisplayed()
        compose.onNodeWithText("Apache License 2.0").assertIsDisplayed()
        compose.onNodeWithText("SIL OPEN FONT LICENSE Version 1.1", substring = true).performScrollTo()
    }

    @Test
    fun `about shows how long icons took to render on this phone`() {
        showPage(
            SettingsPage.About,
            sampleState.copy(
                neonTimings = RenderTimings.Summary(count = 87, medianMs = 14, p90Ms = 22),
                pixelTimings = RenderTimings.Summary(count = 3, medianMs = 1, p90Ms = 2),
            ),
        )
        compose.onNodeWithText("Icon rendering on this phone").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Neon lines: 14 ms median, 90 % within 22 ms (87 icons)").assertExists()
        compose.onNodeWithText("Pixels: 1 ms median, 90 % within 2 ms (3 icons)").assertExists()
    }

    // Crash reports

    private fun openCrashReports() {
        open("About")
        open("Crash reports")
    }

    @Test
    fun `empty state explains that nothing crashed`() {
        showRoute()
        open("About")

        compose.onNodeWithText("Version 1.2.3").assertIsDisplayed()
        compose.onNodeWithText("No crash reports. Nothing has crashed so far.").assertIsDisplayed()
    }

    @Test
    fun `opening a report shows its text and delete removes it`() {
        store.save(Instant.ofEpochMilli(1_000), reportText("first"))
        store.save(Instant.ofEpochMilli(2_000), reportText("second"))
        showRoute()
        compose.onNodeWithText("About").performScrollTo().performClick()
        compose.onNodeWithText("Saved: 2").assertIsDisplayed()
        openCrashReports()

        compose.onNodeWithText("java.lang.IllegalStateException: second").performClick()
        compose.onNodeWithText("Crash report").assertIsDisplayed()
        compose.onNodeWithText(reportText("second").trimEnd(), substring = true).assertIsDisplayed()

        compose.onNodeWithText("► Delete").performClick()

        compose.onNodeWithText("java.lang.IllegalStateException: first").assertIsDisplayed()
        assertEquals(listOf("java.lang.IllegalStateException: first"), store.list().map { it.summary })
    }

    @Test
    fun `back from a report returns to the list`() {
        store.save(Instant.ofEpochMilli(1_000), reportText("first"))
        showRoute()
        openCrashReports()

        compose.onNodeWithText("java.lang.IllegalStateException: first").performClick()
        compose.onNodeWithText("Crash report").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithText("Reports stay on this phone", substring = true).assertIsDisplayed()

        compose.onNodeWithText("java.lang.IllegalStateException: first").performClick()
        compose.onNodeWithText("◄ Back").performClick()
        compose.onNodeWithText("java.lang.IllegalStateException: first").assertIsDisplayed()
    }

    @Test
    fun `delete all removes every report`() {
        repeat(3) { store.save(Instant.ofEpochMilli(it * 1_000L), reportText("crash $it")) }
        showRoute()
        openCrashReports()

        compose.onNodeWithText("► Delete all").performClick()

        compose.onNodeWithText("No crash reports. Nothing has crashed so far.").assertIsDisplayed()
        assertEquals(emptyList(), store.list())
    }

    @Test
    fun `back with an open report closes it`() {
        val actions = mutableListOf<SettingsAction>()
        compose.setContent {
            SettingsScreen(
                SettingsPage.CrashReports,
                sampleState.copy(openReport = OpenCrashReport("crash-1.txt", "boom")),
                onAction = { actions += it },
            )
        }
        Espresso.pressBack()
        assertEquals(listOf<SettingsAction>(SettingsAction.CloseReport), actions)
    }

    // Screenshots

    private val sampleGroup =
        AppGroup("chats", "Chats", GroupIcon.Chat, listOf(launcherApp("Signal").key, launcherApp("Maps").key))

    private val sampleState =
        SettingsState(
            appVersion = "1.2.3",
            openCartridge = sampleWork,
            // A phone with NFC and Wi-Fi (#102), so the cartridge's editor shows its tag and its Wi-Fi, and the tag's
            // page is there.
            cartridgeNfc = CartridgeNfcUi(NfcState.On),
            cartridgeWifi = CartridgeWifiUi(),
            settings =
                Settings(
                    cartridges =
                        CartridgeSettings(
                            list =
                                listOf(
                                    sampleWork,
                                    Cartridge("00000000000000b2", "Nacht", CartridgeContent(look = CartridgeLook())),
                                ),
                            loaded = sampleWork.id,
                            applied = setOf("Apps", "Look"),
                        ),
                    appearance = Appearance(accent = Accent.Cyan, scanlines = true, sky = Sky.Dawn),
                    weather = WeatherSettings(enabled = true, place = berlin),
                    // Apps to pause and a schedule (#95), so its pages show what they hold.
                    focus = FocusSettings(apps = setOf(launcherApp("Signal").key), schedules = listOf(FocusSchedule())),
                    // Two groups (#91), one open, so their pages show what they hold.
                    groups = GroupSettings(listOf(sampleGroup, AppGroup("games", "Spiele", GroupIcon.Games))),
                ),
            openGroup = sampleGroup,
            // Two suggested groups (#91), to see their rows and "Add all".
            groupSuggestions =
                listOf(
                    GroupSuggestion(
                        AppCategory.Productivity,
                        "Productivity",
                        listOf(launcherApp("Teams", work = true).key, launcherApp("Bloat").key),
                    ),
                    GroupSuggestion(AppCategory.Social, "Communication", listOf(launcherApp("Signal").key)),
                ),
            favorites = listOf(launcherApp("Maps"), launcherApp("Signal"), launcherApp("Teams", work = true)),
            hiddenApps = listOf(launcherApp("Bloat")),
            reports =
                listOf(
                    CrashReport(
                        "crash-2.txt",
                        Instant.parse("2026-11-21T20:15:30Z"),
                        "java.lang.IllegalStateException: boom",
                    ),
                    CrashReport("crash-1.txt", Instant.parse("2026-11-20T08:01:02Z"), "java.lang.NullPointerException"),
                ),
        )

    private fun showPage(
        page: SettingsPage,
        state: SettingsState = sampleState,
    ) = setWorldsContent { SettingsScreen(page, state, onAction = {}, zone = ZoneOffset.UTC) }

    /** [content] with the worlds over the sky (#303) built in their first frame, so the pictures show them. */
    private fun setWorldsContent(content: @Composable () -> Unit) =
        compose.setContent {
            CompositionLocalProvider(
                LocalBackdropBuilds provides BackdropBuilds.Now,
                content = content,
            )
        }

    // Accessibility (#15): every page's controls have a name for TalkBack and a 48 dp touch target.

    @Test
    fun `every settings page is accessible`() {
        val pages =
            SettingsPage.entries - listOf(SettingsPage.IconStyle, SettingsPage.AppIconEditor) -
                listOf(SettingsPage.WeatherPlace, SettingsPage.WeatherTap, SettingsPage.GestureChoice)
        var page by mutableStateOf(SettingsPage.Main)
        // Time limits on without the usage access (#97): all their page can show.
        val limits = sampleState.settings.withTimeLimit(launcherApp("Maps").key, 45)
        val state =
            sampleState.copy(
                apps = sampleState.favorites,
                // And the sky reacting to the day (#101): all the pixel world's page can show.
                settings =
                    limits.copy(
                        timeLimits = limits.timeLimits.copy(enabled = true),
                        gestures = Gestures(button = HomeButton(enabled = true)),
                        world = WorldSettings(habits = true),
                    ),
                usageAccess = false,
                restrictedSettings = true,
            )
        compose.setContent { SettingsScreen(page, state, onAction = {}) }
        pages.forEach {
            page = it
            compose.waitForIdle()
            compose.assertAccessible(48 * compose.density.density)
        }
    }

    /**
     * Rows whose title isn't a setting to search for (#258): found by their page's keywords (the Advanced sizes have
     * the titles of their steps on Clock & typography), or not settings at all.
     */
    private val notIndexed =
        setOf(
            R.string.gesture_nothing,
            R.string.weather_tap_refresh,
            // The rows of one schedule's or one cartridge's editor: the search finds the page, not each item's parts.
            R.string.focus_schedule_start,
            R.string.focus_schedule_end,
            R.string.cartridge_part_apps,
            R.string.cartridge_part_look,
            R.string.cartridge_part_icons,
            R.string.cartridge_part_gestures,
            R.string.cartridge_part_focus,
            R.string.cartridge_part_limits,
            R.string.cartridge_part_rest,
        )

    /**
     * The titles of the rows each page draws (#258), with the rows that only show while something is on: the outline,
     * a retro picture, the sky following the sun, the time limits and the pixel world's parts. Only titles that are one
     * of the module's own strings: rows named by the user's data (apps, cartridges, schedules, reports) aren't settings
     * to search for. Neither are the [notIndexed] ones, nor a page's own title.
     */
    private fun drawnRows(): Map<SettingsPage, List<String>> {
        val pages =
            SettingsPage.entries - listOf(SettingsPage.IconStyle, SettingsPage.AppIconEditor) -
                listOf(SettingsPage.WeatherPlace, SettingsPage.WeatherTap, SettingsPage.GestureChoice)
        var page by mutableStateOf(SettingsPage.Main)
        val limits = sampleState.settings.withTimeLimit(launcherApp("Maps").key, 45)
        val state =
            sampleState.copy(
                apps = sampleState.favorites,
                settings =
                    limits.copy(
                        timeLimits = limits.timeLimits.copy(enabled = true),
                        gestures = Gestures(button = HomeButton(enabled = true)),
                        world = WorldSettings(habits = true, details = true, week = true),
                        appearance =
                            limits.appearance.copy(
                                lastApp = LastAppPlacement.Top,
                                skyFollowsSun = true,
                                background = BackgroundPicture(image = "photo", retro = true),
                            ),
                    ),
                usageAccess = false,
            )
        val resources = ApplicationProvider.getApplicationContext<Application>().resources
        val allowed = notIndexed.mapTo(HashSet()) { resources.getString(it) }
        val fixed =
            R.string::class.java.fields.mapTo(HashSet()) { field -> resources.getString(field.getInt(null)) }
        compose.setContent { SettingsScreen(page, state, onAction = {}) }
        return pages.associateWith { shown ->
            page = shown
            compose.waitForIdle()
            compose
                .onAllNodes(SemanticsMatcher.keyIsDefined(SettingTitle), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .map { it.config[SettingTitle] }
                .filter { it in fixed && it !in allowed && it != resources.getString(shown.title) }
                .distinct()
        }
    }

    @Test
    fun `the settings search finds every row the pages draw (#258)`() {
        val resources = ApplicationProvider.getApplicationContext<Application>().resources
        val items = searchItems(SettingsMenu, resources, mainPageActions(sampleState), mainPageSettings)
        // A row found anywhere is found: the sizes on Advanced are found under Clock & typography, for example.
        val indexed = items.mapTo(HashSet()) { it.label }
        val missing =
            drawnRows().flatMap { (shown, rows) -> rows.filter { it !in indexed }.map { "$shown: $it" } }
        assertEquals(emptyList(), missing.distinct())
    }

    /**
     * Rows indexed on another page's entry on purpose (#257): the sizes on Advanced have the titles of their steps on
     * Clock & typography, where the search finds them.
     */
    private val indexedElsewhere: Map<SettingsPage, SettingsPage> = mapOf(SettingsPage.Advanced to SettingsPage.Clock)

    @Test
    fun `every row a page draws is among the search ids of that page's own entry (#257)`() {
        val resources = ApplicationProvider.getApplicationContext<Application>().resources

        /** The main page's row a page is under: its own, or the one of the page it opens from. */
        fun entryOf(page: SettingsPage): SettingsEntry? {
            var at = page
            while (at != SettingsPage.Main) {
                SettingsMenu.firstOrNull { it.page == at }?.let { return it }
                at = at.parent
            }
            return null
        }

        fun idsOf(entry: SettingsEntry): Set<String> =
            (entry.settings + entry.subPages.map { it.title } + entry.page.title).mapTo(HashSet()) {
                resources.getString(it)
            }
        val missing =
            drawnRows().flatMap { (shown, rows) ->
                val entry = entryOf(shown) ?: return@flatMap emptyList()
                val ids =
                    idsOf(entry) + indexedElsewhere[shown]?.let { other -> entryOf(other)?.let(::idsOf) }.orEmpty()
                rows.filter { it !in ids }.map { "$shown (${entry.page}): $it" }
            }
        assertEquals(emptyList(), missing)
    }

    // German (#19): every page, to review the texts and catch layouts that break with longer words.
    @Test
    @Config(qualifiers = "+de")
    fun `screenshot every settings page in German`() {
        val pages =
            SettingsPage.entries - listOf(SettingsPage.IconStyle, SettingsPage.AppIconEditor) -
                listOf(SettingsPage.WeatherPlace, SettingsPage.WeatherTap, SettingsPage.GestureChoice)
        var page by mutableStateOf(SettingsPage.Main)
        val state =
            sampleState.copy(
                apps = sampleState.favorites,
                groupSuggestions =
                    sampleState.groupSuggestions.zip(listOf("Produktivität", "Kommunikation")) { suggestion, name ->
                        suggestion.copy(name = name)
                    },
                // A gesture that opens an app (#96), to see its name fit in German; time limits on, one app with a
                // limit, without the usage access (#97).
                settings =
                    sampleState.settings
                        .withTimeLimit(launcherApp("Maps").key, 90)
                        .let { it.copy(timeLimits = it.timeLimits.copy(enabled = true)) }
                        .copy(
                            gestures =
                                Gestures(button = HomeButton(enabled = true))
                                    .with(Gesture.SwipeLeft, GestureAction.App, launcherApp("Maps").key),
                            // The sky reacting to the day (#101), so the pixel world's page shows all its parts.
                            world = WorldSettings(habits = true),
                        ),
                usageAccess = false,
                // Sharing the cartridge and a file's preview (#336), so their pages show what they hold.
                cartridgeShare = CartridgeShareUi(CartridgeSharing.defaults(sampleWork.content)),
                cartridgePreview =
                    CartridgePreviewUi(
                        listOf(
                            PreviewedCartridge(
                                name = "Nacht",
                                addedAs = "Nacht (2)",
                                brings = listOf(ShareItem.Look, ShareItem.Pet),
                                appearance = Appearance(accent = Accent.Cyan, sky = Sky.Night),
                                iconStyle = IconStyleSetting(),
                                apps = sampleState.favorites,
                            ),
                        ),
                    ),
                neonTimings = RenderTimings.Summary(count = 87, medianMs = 14, p90Ms = 22),
                pixelTimings = RenderTimings.Summary(count = 1, medianMs = 1, p90Ms = 1),
                hasGoogleDrive = true,
                coffee =
                    CoffeeUi.Shop(
                        CoffeeShop(
                            listOf(
                                Coffee("coffee_small", "Kleiner Kaffee", "1,99 €"),
                                Coffee("coffee_large", "Großer Kaffee", "4,99 €"),
                            ),
                            CoffeeStatus.Thanks,
                        ),
                    ),
            )
        setWorldsContent { SettingsScreen(page, state, onAction = {}, zone = ZoneOffset.UTC) }
        pages.forEach {
            page = it
            compose.waitForIdle()
            // The main page is longer than the screen: past its search, so that its last behaviour rows show, focus
            // mode (#95), time limits (#97) and cartridges (#102).
            if (it == SettingsPage.Main) {
                val look =
                    compose
                        .onNodeWithText("AUSSEHEN")
                        .fetchSemanticsNode()
                        .positionInRoot.y
                val pastSearch = look - 16 * compose.density.density
                compose
                    .onNode(hasScrollAction() and hasAnyDescendant(hasText("AUSSEHEN")))
                    .performSemanticsAction(SemanticsActions.ScrollBy) { by -> by(0f, pastSearch) }
                compose.onNodeWithText("Kassetten").performScrollTo()
                compose.waitForIdle()
            }
            compose.onRoot().captureRoboImage("Settings_de_${it.name}.png")
        }
    }

    @Test
    fun `the weather place search is accessible`() {
        weather { WeatherSettings(enabled = true) }
        showRoute()
        open("Weather")
        compose.onNodeWithText("Weather location").performClick()

        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    @Config(fontScale = 2f)
    fun `the settings are accessible at the largest font size`() {
        showPage(SettingsPage.Main)
        compose.assertAccessible(48 * compose.density.density)
        compose.onRoot().captureRoboImage("SettingsScreen_font_2x.png")
    }

    @Test
    @Config(fontScale = 2f)
    fun `each access question scrolls and is accessible at the largest font size`() {
        var shown by mutableStateOf(Disclosure.LockService)
        // A new dialog for each, as in the settings, where one closes before the next can show.
        compose.setContent { key(shown) { DisclosureDialog(shown, onAgree = {}, onDecline = {}) } }
        Disclosure.entries.forEach {
            shown = it
            compose.waitForIdle()
            // Each ends with its two answers, out of sight at first: the question scrolls to them.
            compose.onNodeWithText("► No, thanks").assertIsNotDisplayed()
            compose.onNodeWithText("► " + app.getString(it.agree)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("► No, thanks").performScrollTo().assertIsDisplayed()
            compose.assertAccessible(48 * compose.density.density)
            if (it == Disclosure.UsageAccess) {
                compose.onRoot().captureRoboImage("SettingsScreen_usage_access_dialog_font_2x.png")
            }
        }
    }

    @Test
    fun `screenshot English`() {
        showPage(SettingsPage.Main)
        compose.onRoot().captureRoboImage("SettingsScreen_en.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot German`() {
        showPage(SettingsPage.Main)
        compose.onNodeWithText("Farben & Effekte").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_de.png")
    }

    @Test
    fun `screenshot appearance`() {
        showPage(SettingsPage.Appearance)
        compose.onRoot().captureRoboImage("SettingsScreen_appearance.png")
    }

    @Test
    fun `screenshot clock`() {
        showPage(SettingsPage.Clock)
        compose.onRoot().captureRoboImage("SettingsScreen_clock.png")
    }

    @Test
    fun `screenshot favorites and hidden apps`() {
        showPage(SettingsPage.Apps)
        compose.onRoot().captureRoboImage("SettingsScreen_apps.png")
    }

    private val renamedState =
        sampleState.copy(
            apps = listOf(launcherApp("Firefox").copy(label = "Browser"), launcherApp("Maps")),
            hiddenApps = listOf(launcherApp("Bloat"), launcherApp("Teams", work = true).copy(label = "Office chat")),
        )

    @Test
    fun `screenshot renamed apps`() {
        showPage(SettingsPage.Apps, renamedState)
        compose.onNodeWithText("RENAMED APPS").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_apps_renamed.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot renamed apps German`() {
        showPage(SettingsPage.Apps, renamedState)
        compose.onNodeWithText("UMBENANNTE APPS").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("Settings_de_Apps_renamed.png")
    }

    @Test
    fun `screenshot icons`() {
        val maps = launcherApp("Maps")
        showPage(
            SettingsPage.Icons,
            sampleState.copy(
                apps = sampleState.favorites,
                settings =
                    sampleState.settings.withIconOverride(
                        maps.key,
                        IconChoice(IconStyleSetting.of(IconPreset.NeonLines)),
                    ),
            ),
        )
        compose.onNodeWithText("Own icon · Neon lines").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_icons.png")
    }

    @Test
    fun `screenshot the search page`() {
        showPage(SettingsPage.Search)
        compose.onRoot().captureRoboImage("SettingsScreen_search_page.png")
    }

    @Test
    fun `screenshot gestures`() {
        showPage(SettingsPage.Gestures)
        compose.onRoot().captureRoboImage("SettingsScreen_gestures.png")
    }

    @Test
    fun `screenshot gestures with the lock service off`() {
        showPage(
            SettingsPage.Gestures,
            sampleState.copy(
                settings = sampleState.settings.copy(gestures = Gestures(doubleTap = GestureAction.Lock)),
                lockServiceOn = false,
            ),
        )
        // Below the six gestures: down to the end of the lock service's section.
        compose.onNodeWithText("There, open Installed apps", substring = true).performScrollTo()
        compose.onNodeWithText("LOCK SERVICE").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_gestures_lock.png")
    }

    @Test
    fun `screenshot gestures opening apps`() {
        showPage(
            SettingsPage.Gestures,
            sampleState.copy(
                apps = sampleState.favorites,
                settings =
                    sampleState.settings.copy(
                        gestures =
                            Gestures(swipeRight = GestureAction.Lock)
                                .with(Gesture.SwipeLeft, GestureAction.App, launcherApp("Maps").key)
                                .with(Gesture.DoubleTap, GestureAction.App, launcherApp("Teams", work = true).key),
                    ),
                lockServiceOn = true,
            ),
        )
        compose.onRoot().captureRoboImage("SettingsScreen_gestures_apps.png")
    }

    @Test
    fun `screenshot what a gesture can do`() {
        showRoute()
        open("Gestures")
        compose.onNodeWithText("Swipe right").performClick()

        compose.onRoot().captureRoboImage("SettingsScreen_gesture_choice.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot what a gesture can do in German`() {
        showRoute()
        open("Gesten")
        compose.onNodeWithText("Nach rechts wischen").performClick()

        compose.onNodeWithText("Bildschirm sperren").assertDoesNotExist()
        compose.onRoot().captureRoboImage("Settings_de_GestureChoice.png")
    }

    @Test
    fun `the page with what a gesture can do is accessible`() {
        showRoute()
        open("Gestures")
        compose.onNodeWithText("Swipe right").performClick()

        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot sky following the sun, every phase`() {
        showPage(
            SettingsPage.Wallpaper,
            sampleState.copy(
                settings =
                    sampleState.settings.copy(
                        appearance = sampleState.settings.appearance.copy(skyFollowsSun = true),
                    ),
            ),
        )
        compose.onRoot().captureRoboImage("SettingsScreen_wallpaper_sun.png")
    }

    @Test
    fun `screenshot wallpaper`() {
        showPage(SettingsPage.Wallpaper, sampleState.copy(wallpaper = WallpaperStatus.Done))
        compose.onRoot().captureRoboImage("SettingsScreen_wallpaper.png")
    }

    @Test
    fun `screenshot crash reports`() {
        showPage(SettingsPage.CrashReports)
        compose.onRoot().captureRoboImage("SettingsScreen_crash_reports.png")
    }
}

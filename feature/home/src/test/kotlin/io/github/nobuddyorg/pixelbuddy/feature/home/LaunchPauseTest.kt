package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.PowerManager
import android.os.UserHandle
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PauseLength
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TemperatureUnit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.weather.HttpGet
import io.github.nobuddyorg.pixelbuddy.core.weather.OpenMeteoClient
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherCache
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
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
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The pause before chosen apps open (#98). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class LaunchPauseTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val signal = app("Signal")
    private val maps = app("Maps")

    // The breathing disc, in whole cells.

    @Test
    fun `the disc breathes in and out between its sizes, slowly at both ends`() {
        val sizes = (0L..Breath.BREATH_MILLIS step Breath.STEP_MILLIS).map(Breath::blocks)

        assertEquals(Breath.MIN_BLOCKS, sizes.first())
        assertEquals(Breath.MAX_BLOCKS, Breath.blocks(Breath.BREATH_MILLIS / 2))
        assertEquals(Breath.MIN_BLOCKS, sizes.last())
        assertEquals(Breath.MIN_BLOCKS..Breath.MAX_BLOCKS, sizes.min()..sizes.max())
        // In, then out: one cell at most per step, never back and forth in between.
        sizes.zipWithNext().forEach { (a, b) -> assertTrue(abs(a - b) <= 1, "$a -> $b") }
        val half = sizes.size / 2
        assertEquals(sizes.take(half + 1), sizes.take(half + 1).sorted())
        assertEquals(Breath.blocks(1_234), Breath.blocks(1_234 + Breath.BREATH_MILLIS))
        assertEquals(Breath.blocks(0), Breath.blocks(-Breath.BREATH_MILLIS))
        assertTrue(Breath.STILL_BLOCKS in Breath.MIN_BLOCKS..Breath.MAX_BLOCKS)
    }

    @Test
    fun `the disc is round and symmetric, with a closed edge`() {
        val radius = 9

        val rows = Breath.rows(radius)

        assertEquals((-radius..radius).toList(), rows.map { it.y })
        assertEquals(rows.map { it.half }, rows.reversed().map { it.half })
        assertEquals(radius, rows.single { it.y == 0 }.half)
        // Not a diamond: the top and bottom rows are a few cells wide.
        assertEquals(3, rows.first().half)
        // The top and bottom rows are edge all along, the middle row only at its ends.
        assertEquals(0, rows.first().edge)
        assertEquals(radius, rows.single { it.y == 0 }.edge)
        // Every edge cell has a neighbour outside the disc, every cell inside it has none.
        val cells = rows.flatMap { row -> (-row.half..row.half).map { it to row.y } }.toSet()
        rows.forEach { row ->
            (-row.half..row.half).forEach { x ->
                val outside =
                    listOf(x - 1 to row.y, x + 1 to row.y, x to row.y - 1, x to row.y + 1).any { it !in cells }
                assertEquals(outside, abs(x) >= row.edge, "cell $x, ${row.y}")
            }
        }
    }

    @Test
    fun `long names are cut for the open button, not between the halves of an emoji`() {
        assertEquals("Signal", shortName("Signal"))
        assertEquals("x".repeat(16), shortName("x".repeat(16)))
        assertEquals("Sparkasse Banki…", shortName("Sparkasse Banking-App für Privat- und Firmenkunden"))
        assertEquals("Deutsche Bahn D…", shortName("Deutsche Bahn DB Navigator"))
        assertEquals("x".repeat(14) + "…", shortName("x".repeat(14) + "🚆 Zug"))
    }

    // The pause itself.

    private var opened = 0
    private var cancelled = 0
    private var left = 0

    /** The pause for [app] over home, which shows Maps only, so the app's name is the pause's alone. */
    private fun showPause(
        app: LauncherApp = signal,
        seconds: Int = 5,
        lifecycle: LifecycleOwner? = null,
        withIcon: Boolean = true,
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides (lifecycle ?: LocalLifecycleOwner.current)) {
                Box {
                    HomeScreen(
                        home = HomeApps(favorites = listOf(maps), apps = AppSorter(Locale.GERMANY).sort(listOf(maps))),
                        onAppClick = { _, _ -> },
                        onAppAction = {},
                        onOpenSettings = {},
                        icon = { AppIcon(it, icons, IconPreset.Default.style) },
                    )
                    LaunchPause(
                        app = app,
                        seconds = seconds,
                        icon = { if (withIcon) AppIcon(app, icons, IconPreset.Default.style) },
                        onOpen = { opened++ },
                        onCancel = { cancelled++ },
                        onLeave = { left++ },
                    )
                }
            }
        }
    }

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    @Test
    fun `the seconds count down, then the app can be opened, but doesn't open by itself`() {
        showPause()

        compose.onNode(hasPaneTitle("Pause before Signal")).assertIsDisplayed()
        compose.onNodeWithText("Take a breath.").assertIsDisplayed()
        compose.onNodeWithContentDescription("5 seconds left").assertIsDisplayed()
        compose.onNodeWithText("► Open Signal").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(4_500)
        compose.onNodeWithContentDescription("1 second left").assertIsDisplayed()
        compose.onNodeWithText("► Open Signal").assertDoesNotExist()

        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Ready when you are.").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(60_000)
        assertEquals(0, opened)
        compose.onNodeWithText("► Open Signal").performClick()

        assertEquals(1, opened)
        assertEquals(0, cancelled)
    }

    @Test
    fun `Cancel and Back end it at any time`() {
        showPause()

        compose.onNodeWithText("◄ Cancel").performClick()
        assertEquals(1, cancelled)
        Espresso.pressBack()
        assertEquals(2, cancelled)
        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("◄ Cancel").performClick()

        assertEquals(3, cancelled)
        assertEquals(0, opened)
    }

    @Test
    fun `leaving home ends it, which isn't letting the app go`() {
        val owner = TestLifecycle()
        showPause(lifecycle = owner)

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }

        compose.runOnIdle {
            assertEquals(1, left)
            assertEquals(0, cancelled)
        }
    }

    @Test
    fun `home below takes no taps while the pause covers it`() {
        val tapped = mutableListOf<LauncherApp>()
        compose.setContent {
            Box {
                HomeScreen(
                    home = HomeApps(favorites = listOf(maps), apps = AppSorter(Locale.GERMANY).sort(listOf(maps))),
                    onAppClick = { app, _ -> tapped += app },
                    onAppAction = {},
                    onOpenSettings = {},
                )
                LaunchPause(signal, 5, icon = {}, onOpen = {}, onCancel = {})
            }
        }

        // A tap on an app's row lands on the pause.
        compose.onAllNodesWithContentDescription("Maps")[0].performClick()

        assertEquals(emptyList(), tapped)
    }

    @Test
    fun `TalkBack hears the pause once it starts and once the app can be opened, not every second`() {
        showPause()

        val status = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        compose.onNodeWithText("Take a breath.").assert(status)
        // The seconds are read when touched, without a live region.
        compose
            .onNodeWithContentDescription("5 seconds left")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
        compose.assertAccessible(48 * compose.density.density)

        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("Ready when you are.").assert(status)
        compose.onNodeWithText("► Open Signal").assertHasClickAction()
        compose.assertAccessible(48 * compose.density.density)
    }

    /** The screen above the app's name: the disc and the icon, without the countdown. */
    private fun discPixels(): IntArray {
        val nameTop =
            compose
                .onNodeWithText("Signal")
                .fetchSemanticsNode()
                .boundsInRoot.top
                .toInt()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        return IntArray(image.width * nameTop).also { image.getPixels(it, 0, image.width, 0, 0, image.width, nameTop) }
    }

    @Test
    fun `the disc breathes in whole steps`() {
        // Infinite animations only run in tests while the clock is advanced by hand.
        compose.mainClock.autoAdvance = false
        showPause(withIcon = false)
        compose.mainClock.advanceTimeByFrame()
        val start = discPixels()

        compose.mainClock.advanceTimeBy(2_000)

        assertNotEquals(start.toList(), discPixels().toList())
    }

    @Test
    fun `with animations turned off the disc stands still`() {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        compose.mainClock.autoAdvance = false
        showPause(withIcon = false)
        compose.mainClock.advanceTimeByFrame()
        val start = discPixels()

        compose.mainClock.advanceTimeBy(2_000)

        assertEquals(start.toList(), discPixels().toList())
        // The seconds still count.
        compose.onNodeWithContentDescription("3 seconds left").assertExists()
    }

    @Test
    fun `with the battery saver on the disc stands still`() {
        shadowOf(context.getSystemService(PowerManager::class.java)).setIsPowerSaveMode(true)
        compose.mainClock.autoAdvance = false
        showPause(withIcon = false)
        compose.mainClock.advanceTimeByFrame()
        val start = discPixels()

        compose.mainClock.advanceTimeBy(2_000)

        assertEquals(start.toList(), discPixels().toList())
    }

    @Test
    fun `screenshot pause`() {
        compose.mainClock.autoAdvance = false
        showPause()
        // Two seconds into the breath in.
        compose.mainClock.advanceTimeBy(2_000)
        compose.onRoot().captureRoboImage("LaunchPause.png")
    }

    @Test
    fun `screenshot pause over, the app can be opened`() {
        showPause()
        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("► Open Signal").assertIsDisplayed()
        compose.onRoot().captureRoboImage("LaunchPause_ready.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot pause over in German, with a long name`() {
        val long = app("Sparkasse Banking-App für Privat- und Firmenkunden")
        showPause(long, seconds = 3)
        compose.mainClock.advanceTimeBy(3_500)
        compose.onNodeWithText("Wenn du so weit bist.").assertIsDisplayed()
        // TalkBack reads the whole name.
        compose
            .onNodeWithText("► Sparkasse Banki… öffnen")
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ContentDescription,
                    listOf("Sparkasse Banking-App für Privat- und Firmenkunden öffnen"),
                ),
            )
        compose.onRoot().captureRoboImage("LaunchPause_de.png")
    }

    @Test
    @Config(qualifiers = "w320dp-h693dp-560dpi", fontScale = 2f)
    fun `the pause fits a small screen with the largest font and display size`() {
        showPause()
        compose.mainClock.advanceTimeBy(5_500)

        compose.onNodeWithText("► Open Signal").assertIsDisplayed()
        compose.onNodeWithText("◄ Cancel").assertIsDisplayed()
        compose.assertAccessible(48 * compose.density.density)
        compose.onRoot().captureRoboImage("LaunchPause_font_2x.png")
    }

    // The long-press menu switches it.

    @Test
    fun `the menu gives an app a pause and takes it away again`() {
        val actions = mutableListOf<AppAction>()
        var pauses by mutableStateOf(emptySet<AppKey>())
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites = listOf(signal), apps = AppSorter(Locale.GERMANY).sort(listOf(signal))),
                onAppClick = { _, _ -> },
                onAppAction = { actions += it },
                onOpenSettings = {},
                launchPauses = pauses,
            )
        }

        compose.onAllNodesWithContentDescription("Signal")[0].performTouchInput { longClick() }
        compose.onNodeWithText("► No pause before opening").assertDoesNotExist()
        compose.onNodeWithText("► Pause before opening").performClick()
        pauses = setOf(signal.key)
        compose.onAllNodesWithContentDescription("Signal")[0].performTouchInput { longClick() }
        compose.onNodeWithText("► No pause before opening").performClick()

        assertEquals(
            listOf<AppAction>(
                AppAction.SetLaunchPause(signal, on = true),
                AppAction.SetLaunchPause(signal, on = false),
            ),
            actions,
        )
    }

    // Robolectric draws popup windows at the screen's corner, so only the menu itself is captured.
    @Test
    @Config(qualifiers = "+de")
    fun `screenshot menu of an app with a pause in German`() {
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites = listOf(signal), apps = AppSorter(Locale.GERMANY).sort(listOf(signal))),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                icon = { AppIcon(it, icons, IconPreset.Default.style) },
                launchPauses = setOf(signal.key),
            )
        }

        compose.onAllNodesWithContentDescription("Signal")[0].performTouchInput { longClick() }
        compose.onNodeWithText("► Keine Pause vor dem Öffnen").assertIsDisplayed()
        compose.onNode(hasPaneTitle("Signal")).captureRoboImage("AppMenu_pause_de.png")
    }

    // On home: every way PixelBuddy opens a chosen app goes through the pause.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private var resetKey by mutableIntStateOf(0)

    private fun showRoute(
        source: RecordingSource = RecordingSource(),
        length: PauseLength = PauseLength.Five,
        gestures: Gestures = Gestures(),
        /** With the notification dots on, and Maps and Signal as favorites (#92). */
        notifications: AppNotifications? = null,
        weather: (SettingsRepository) -> WeatherRepository? = { null },
    ): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), Dispatchers.IO + storeJob)
        runBlocking {
            settings.setLaunchPause(signal.key, on = true)
            settings.update { it.copy(launchPause = it.launchPause.copy(length = length), gestures = gestures) }
            if (notifications != null) {
                settings.update {
                    it.copy(favorites = listOf(maps.key, signal.key), notifications = NotificationSettings(dots = true))
                }
            }
        }
        val repository = AppRepository(source, settings)
        val forecast = weather(settings)
        compose.setContent {
            HomeRoute(
                repository,
                settings,
                icons,
                onOpenSettings = {},
                resetKey = resetKey,
                weather = forecast,
                appNotifications = notifications,
            )
        }
        compose.waitUntil { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        return settings
    }

    private fun openSearch() = compose.onNodeWithText("▲ SEARCH").performClick()

    private fun pauseShows() = compose.onAllNodesWithText("Take a breath.").fetchSemanticsNodes().isNotEmpty()

    private fun openAfterThePause() {
        compose.waitUntil { pauseShows() }
        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("► Open Signal").performClick()
    }

    @Test
    fun `a chosen app opens after the pause out of the pause's icon, others at once out of theirs`() {
        val source = RecordingSource()
        showRoute(source)
        openSearch()

        compose.onNodeWithContentDescription("Maps").performClick()
        assertEquals(listOf("Maps"), source.started)
        openSearch()
        compose.onNodeWithContentDescription("Signal").performClick()
        compose.waitUntil { pauseShows() }
        assertEquals(listOf("Maps"), source.started)
        // Home below is only the backdrop: TalkBack finds the pause alone.
        compose.onNode(hasPaneTitle("Home screen")).assertDoesNotExist()
        compose.onNodeWithText("▲ SEARCH").assertDoesNotExist()

        openAfterThePause()

        assertEquals(listOf("Maps", "Signal"), source.started)
        // Maps out of its row on the left; Signal out of the icon in the middle of the pause, not the gone row.
        val width =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .size.width
        assertTrue(assertNotNull(source.bounds.first()).centerX() < width / 4)
        val paused = assertNotNull(source.bounds.last())
        assertTrue(abs(paused.centerX() - width / 2) <= 2, "$paused in $width")
        compose.onNodeWithText("Take a breath.").assertDoesNotExist()
        compose.onNode(hasPaneTitle("Home screen")).assertExists()
    }

    @Test
    fun `Enter in the search pauses too`() {
        val source = RecordingSource()
        showRoute(source)
        openSearch()

        compose.onNode(hasSetTextAction()).performTextInput("sig")
        compose.onNode(hasSetTextAction()).performImeAction()
        openAfterThePause()

        assertEquals(listOf("Signal"), source.started)
        // No icon was tapped, but the pause's is there to open out of.
        assertNotNull(source.bounds.last())
    }

    @Test
    fun `the app's shortcuts pause too, from its menu and from the search, which is done then`() {
        val source = RecordingSource()
        showRoute(source)
        openSearch()

        compose.onNode(hasSetTextAction()).performTextInput("new mes")
        compose.waitUntil {
            compose.onAllNodesWithContentDescription("New message, Signal").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("New message, Signal").performClick()
        compose.waitUntil { pauseShows() }
        assertEquals(emptyList(), source.shortcuts)
        openAfterThePause()
        assertEquals(listOf("New message"), source.shortcuts)
        compose.onNodeWithText("▲ SEARCH").assertIsDisplayed()

        // From the menu of the app's row in the search.
        val fromMenu = {
            openSearch()
            compose.onNodeWithContentDescription("Signal").performTouchInput { longClick() }
            compose.waitUntil { compose.onAllNodesWithText("New message").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("New message").performClick()
            compose.waitUntil { pauseShows() }
        }
        fromMenu()
        assertEquals(listOf("New message"), source.shortcuts)
        openAfterThePause()
        assertEquals(listOf("New message", "New message"), source.shortcuts)
        // Cancelled, it is back on the favorites as well, not in the search with its keyboard.
        fromMenu()
        compose.onNodeWithText("◄ Cancel").performClick()
        compose.waitUntil { !pauseShows() }
        compose.onNodeWithText("▲ SEARCH").assertIsDisplayed()

        assertEquals(listOf("New message", "New message"), source.shortcuts)
        assertEquals(emptyList(), source.started)
    }

    /** One notification each for Maps and Signal, always connected; records which ones are opened. */
    private class FakeNotifications : AppNotifications {
        val opened = mutableListOf<String>()
        override val connected = MutableStateFlow(true)
        override val active =
            MutableStateFlow(
                listOf(app("Maps") to "Route ready", app("Signal") to "Ada").map { (app, title) ->
                    AppNotification(
                        key = "${app.label}/$title",
                        packageName = app.component.packageName,
                        user = app.user,
                        title = title,
                        text = "",
                        postedAt = 0,
                        clearable = true,
                    )
                },
            )

        override fun open(key: String): Boolean {
            opened += key
            return true
        }

        override fun dismiss(key: String) = Unit

        override fun settingsIntent() = Intent()
    }

    @Test
    fun `a notification opened from the app's menu waits for its pause, others open at once`() {
        val source = RecordingSource()
        val notifications = FakeNotifications()
        showRoute(source, notifications = notifications)
        val openFromMenu = { app: String, title: String ->
            compose.waitUntil {
                compose.onAllNodesWithContentDescription("$app, 1 notification").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("$app, 1 notification").performTouchInput { longClick() }
            compose.onNodeWithText(title).performClick()
        }

        // Maps has no pause: at once.
        openFromMenu("Maps", "Route ready")
        assertEquals(listOf("Maps/Route ready"), notifications.opened)

        openFromMenu("Signal", "Ada")
        compose.waitUntil { pauseShows() }
        assertEquals(listOf("Maps/Route ready"), notifications.opened)
        openAfterThePause()
        assertEquals(listOf("Maps/Route ready", "Signal/Ada"), notifications.opened)

        // Cancelled, it isn't opened.
        openFromMenu("Signal", "Ada")
        compose.waitUntil { pauseShows() }
        compose.onNodeWithText("◄ Cancel").performClick()
        compose.waitUntil { !pauseShows() }
        compose.mainClock.advanceTimeBy(10_000)
        assertEquals(listOf("Maps/Route ready", "Signal/Ada"), notifications.opened)
        // Only the notifications opened: home started no app itself.
        assertEquals(emptyList(), source.started)
    }

    @Test
    fun `the weather's app pauses too`() {
        val source = RecordingSource()
        showRoute(source) { settings ->
            val berlin = WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41)
            runBlocking {
                settings.updateWeather {
                    it.copy(enabled = true, place = berlin, unit = TemperatureUnit.Celsius, tapApp = signal.key)
                }
            }
            WeatherRepository(
                settings.weather,
                OpenMeteoClient(HttpGet { """{"current":{"temperature_2m":4.4,"weather_code":3,"is_day":1}}""" }),
                WeatherCache(File(folder.root, "w.json")),
                { null },
            )
        }

        compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription("Cloudy, 4 °C").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Cloudy, 4 °C").performClick()
        openAfterThePause()

        assertEquals(listOf("Signal"), source.started)
    }

    @Test
    fun `an app a gesture opens pauses too, and Cancel opens nothing`() {
        val source = RecordingSource()
        showRoute(
            source,
            gestures =
                Gestures()
                    .with(Gesture.SwipeLeft, GestureAction.App, signal.key)
                    .with(Gesture.DoubleTap, GestureAction.App, maps.key),
        )
        val swipeToSignal = {
            compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }
        }
        val doubleTapToMaps = {
            compose.onRoot().performTouchInput { doubleClick(Offset(width * 0.5f, height * 0.8f)) }
        }

        // Maps has no pause: its gesture opens it at once.
        doubleTapToMaps()
        assertEquals(listOf("Maps"), source.started)

        swipeToSignal()
        compose.waitUntil { pauseShows() }
        compose.onNode(hasPaneTitle("Pause before Signal")).assertIsDisplayed()
        assertEquals(listOf("Maps"), source.started)
        // Home's gestures below take nothing while the pause covers it.
        doubleTapToMaps()
        swipeToSignal()
        compose.onNodeWithText("◄ Cancel").performClick()
        compose.waitUntil { !pauseShows() }
        compose.mainClock.advanceTimeBy(10_000)
        assertEquals(listOf("Maps"), source.started)
        compose.onNodeWithText("▲ SEARCH").assertIsDisplayed()

        // Opened after the pause, out of the pause's icon: the gesture had none.
        swipeToSignal()
        openAfterThePause()
        assertEquals(listOf("Maps", "Signal"), source.started)
        assertEquals(null, source.bounds.first())
        assertNotNull(source.bounds.last())
    }

    @Test
    fun `Cancel, Back and Home return to home without opening anything`() {
        val source = RecordingSource()
        showRoute(source)

        listOf<() -> Unit>(
            { compose.onNodeWithText("◄ Cancel").performClick() },
            { Espresso.pressBack() },
            { resetKey++ },
        ).forEach { end ->
            openSearch()
            compose.onNodeWithContentDescription("Signal").performClick()
            compose.waitUntil { pauseShows() }
            end()
            compose.waitUntil { !pauseShows() }
            // Back on the favorites: the search is done.
            compose.onNodeWithText("▲ SEARCH").assertIsDisplayed()
        }
        compose.mainClock.advanceTimeBy(10_000)

        assertEquals(emptyList(), source.started)
    }

    @Test
    fun `the pause is as long as set`() {
        showRoute(length = PauseLength.Fifteen)
        openSearch()

        compose.onNodeWithContentDescription("Signal").performClick()
        compose.waitUntil { pauseShows() }
        compose.onNodeWithContentDescription("15 seconds left").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(14_500)
        compose.onNodeWithText("► Open Signal").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("► Open Signal").assertIsDisplayed()
    }

    @Test
    fun `the menu stores the pause`() {
        val settings = showRoute()
        openSearch()

        compose.onNodeWithContentDescription("Signal").performTouchInput { longClick() }
        compose.onNodeWithText("► No pause before opening").performClick()
        compose.waitUntil { runBlocking { settings.launchPause.first() }.apps.isEmpty() }
        compose.onNodeWithContentDescription("Maps").performTouchInput { longClick() }
        compose.onNodeWithText("► Pause before opening").performClick()

        compose.waitUntil { runBlocking { settings.launchPause.first() }.apps == setOf(maps.key) }
    }

    private class TestLifecycle : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }

    /** Records which apps and shortcuts were started; Signal has a shortcut. */
    private class RecordingSource : AppSource {
        val started = mutableListOf<String>()
        val bounds = mutableListOf<Rect?>()
        val shortcuts = mutableListOf<String>()

        override fun loadApps() = listOf(app("Maps"), app("Signal"))

        override fun changes() = emptyFlow<Unit>()

        override fun start(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
            options: Bundle?,
        ) {
            started += loadApps().single { it.component == component }.label
            bounds += sourceBounds
        }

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

        override fun shortcuts(app: LauncherApp): AppShortcuts =
            if (app.label == "Signal") {
                AppShortcuts.Available(listOf(AppShortcut(app, "new", "New message")))
            } else {
                AppShortcuts.Available(emptyList())
            }

        override fun startShortcut(
            shortcut: AppShortcut,
            sourceBounds: Rect?,
        ) {
            shortcuts += shortcut.label
        }
    }
}

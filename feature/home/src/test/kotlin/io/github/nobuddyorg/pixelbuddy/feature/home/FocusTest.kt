package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Process
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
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
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.focus.RunningFocus
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSchedule
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSession
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppSource
import io.github.nobuddyorg.pixelbuddy.core.testing.TestLifecycle
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Job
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
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Focus mode on home (#95): the countdown, ending it early, and the apps it pauses. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class FocusTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val maps = launcherApp("Maps")
    private val signal = launcherApp("Signal")

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    // The countdown, the panel and the question.

    // Monday 30 November 2026: a focus from 10:00 to 11:00, 18 minutes in.
    private val running = RunningFocus(Instant.parse("2026-11-30T10:00:00Z"), Instant.parse("2026-11-30T11:00:00Z"))
    private val at = Instant.parse("2026-11-30T10:18:00Z")

    private fun showLine(
        until: String = "11:00",
        onEnd: () -> Unit = {},
        onLongClick: (() -> Unit)? = null,
        lifecycle: LifecycleOwner? = null,
    ) = compose.setContent {
        CompositionLocalProvider(LocalLifecycleOwner provides (lifecycle ?: LocalLifecycleOwner.current)) {
            Column(Modifier.background(PixelBuddyColors.Navy).padding(32.dp)) {
                HomeHeader(LocalDateTime.of(2026, 11, 30, 10, 18), true, BatteryState(58, charging = false), {}, {})
                FocusLine(running, at, until, pausedApps = 3, onEnd = onEnd, onLongClick = onLongClick)
            }
        }
    }

    private fun line() = compose.onNodeWithContentDescription("Focus mode until 11:00, 42 minutes left")

    private fun panelShows() = compose.onAllNodes(hasPaneTitle("Focus mode")).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `the countdown shows the time left and until when, and reads as one button`() {
        var settings = 0
        showLine(onLongClick = { settings++ })

        line().assertIsDisplayed()
        val node = line().fetchSemanticsNode().config
        assertEquals("End focus early", node[SemanticsActions.OnClick].label)
        assertEquals("Open its settings", node[SemanticsActions.OnLongClick].label)
        line().performTouchInput { longClick() }
        assertEquals(1, settings)
        assertEquals(false, panelShows())
    }

    @Test
    fun `ending early waits ten seconds and can be called off`() {
        var ended = 0
        showLine(onEnd = { ended++ })

        line().performClick()
        compose.onNodeWithText("3 apps paused until 11:00").assertIsDisplayed()
        compose.onNodeWithText("► End focus").performClick()
        compose.onNodeWithText("Focus ends in 10 s").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(9_500)
        compose.onNodeWithText("Focus ends in 1 s").assertIsDisplayed()
        assertEquals(0, ended)
        compose.onNodeWithText("► Keep focusing").performClick()
        assertEquals(false, panelShows())
        compose.mainClock.advanceTimeBy(20_000)
        assertEquals(0, ended)

        line().performClick()
        compose.onNodeWithText("► End focus").performClick()
        compose.mainClock.advanceTimeBy(10_500)

        assertEquals(1, ended)
        assertEquals(false, panelShows())
    }

    @Test
    fun `Keep focusing, Back and leaving home end the wait without ending the focus`() {
        var ended = 0
        val owner = TestLifecycle()
        showLine(onEnd = { ended++ }, lifecycle = owner)
        val startEnding = {
            line().performClick()
            compose.onNodeWithText("► End focus").performClick()
        }

        line().performClick()
        compose.onNodeWithText("► Keep focusing").performClick()
        assertEquals(false, panelShows())
        startEnding()
        Espresso.pressBack()
        assertEquals(false, panelShows())
        startEnding()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.assertWhenIdle { !panelShows() }
        compose.mainClock.advanceTimeBy(20_000)

        assertEquals(0, ended)
    }

    @Test
    fun `the countdown, the panel and the question are accessible`() {
        showLine()
        compose.assertAccessible(48 * compose.density.density)
        line().performClick()
        compose.assertAccessible(48 * compose.density.density)
        compose.onNodeWithText("► End focus").performClick()
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `the question is accessible`() {
        showQuestion()
        compose.assertAccessible(48 * compose.density.density)
    }

    private var opened = 0
    private var kept = 0

    private fun showQuestion() =
        compose.setContent {
            FocusAsk(FocusQuestion(signal, "11:00") { opened++ }, onOpen = { opened += 10 }, onKeep = { kept++ })
        }

    @Test
    fun `the question opens the app only once it is confirmed`() {
        showQuestion()

        compose.onNode(hasPaneTitle("Focus mode")).assertIsDisplayed()
        compose.onNodeWithText("Signal is paused until 11:00. Open it anyway?").assertIsDisplayed()
        compose.onNodeWithText("► Keep focusing").performClick()
        assertEquals(1 to 0, kept to opened)
        Espresso.pressBack()
        assertEquals(2 to 0, kept to opened)
        compose.onNodeWithText("► Open anyway").performClick()

        assertEquals(2 to 10, kept to opened)
    }

    @Test
    fun `screenshot countdown`() {
        showLine()
        compose.onRoot().captureRoboImage("HomeHeader_focus.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot countdown in German, ending on another day`() {
        showLine(until = "Di. 07:00")
        compose.onNodeWithContentDescription("Fokusmodus bis Di. 07:00, noch 42 Minuten").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeHeader_focus_de.png")
    }

    // Robolectric doesn't draw popup windows where they are, so the panels' contents are captured on their own.
    private fun showPanel(content: @Composable () -> Unit) =
        compose.setContent { Box(Modifier.background(PixelBuddyColors.Navy).padding(16.dp)) { content() } }

    @Test
    fun `screenshot panel`() {
        showPanel { FocusPanelContent("11:00", pausedApps = 3, left = null, onEnd = {}, onKeep = {}) }
        compose.onNode(hasPaneTitle("Focus mode")).captureRoboImage("FocusPanel.png")
    }

    @Test
    fun `screenshot panel while it waits`() {
        showPanel { FocusPanelContent("11:00", pausedApps = 3, left = 7, onEnd = {}, onKeep = {}) }
        compose.onNodeWithText("Focus ends in 7 s").assertIsDisplayed()
        compose.onNode(hasPaneTitle("Focus mode")).captureRoboImage("FocusPanel_ending.png")
    }

    @Test
    fun `screenshot question`() {
        showPanel { FocusAskContent(FocusQuestion(signal, "11:00") {}, onOpen = {}, onKeep = {}) }
        compose.onNode(hasPaneTitle("Focus mode")).captureRoboImage("FocusAsk.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot panel and question in German`() {
        showPanel {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FocusPanelContent("Di. 07:00", pausedApps = 12, left = null, onEnd = {}, onKeep = {})
                FocusAskContent(FocusQuestion(signal, "Di. 07:00") {}, onOpen = {}, onKeep = {})
            }
        }
        compose.onNodeWithText("Signal ist bis Di. 07:00 pausiert. Trotzdem öffnen?").assertIsDisplayed()
        compose.onNodeWithText("12 Apps bis Di. 07:00 pausiert").assertIsDisplayed()
        compose.onRoot().captureRoboImage("FocusPanel_de.png")
    }

    // Paused apps on home.

    private val sorted = AppSorter(Locale.GERMANY).sort(listOf(maps, signal, launcherApp("Spotify")))

    private fun notification(
        app: LauncherApp,
        title: String,
    ) = AppNotification(
        key = "${app.label}/$title",
        packageName = app.component.packageName,
        user = app.user,
        title = title,
        text = "",
        postedAt = 0,
        clearable = true,
    )

    private fun showPaused(
        favorites: List<LauncherApp> = listOf(signal, maps),
        favoritesPaused: Boolean = false,
    ) = compose.setContent {
        HomeScreen(
            home = HomeApps(favorites = favorites, apps = sorted),
            onAppClick = { _, _ -> },
            onAppAction = {},
            onOpenSettings = {},
            icon = { AppIcon(it, icons, IconPreset.Default.style) },
            notifications = listOf(notification(signal, "Ada"), notification(maps, "Route ready")),
            marks = AppMarks(paused = setOf(signal.key), favoritesPaused = favoritesPaused),
        )
    }

    /** The colour a little inside the left edge of [description]'s icon, in the middle. */
    private fun iconColour(description: String): Color {
        val row = compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot
        val inside = with(compose.density) { 6.dp.toPx() }
        return compose
            .onRoot()
            .captureToImage()
            .toPixelMap()[(row.left + inside).toInt(), row.center.y.toInt()]
    }

    /** How far the colour is from a grey: 0 for none. */
    private val Color.saturation get() = maxOf(red, green, blue) - minOf(red, green, blue)

    @Test
    fun `paused apps are grey and marked, without their dot, and their menu still opens`() {
        showPaused()

        // No "1 notification": the dot would only call it back.
        compose.onNodeWithContentDescription("Signal, paused for focus").assertIsDisplayed()
        compose.onNodeWithContentDescription("Maps, 1 notification").assertIsDisplayed()
        compose.onNode(hasText("Signal") and hasText("Paused", substring = true)).assertIsDisplayed()
        // Grey, dimmed over the dark sky; Maps keeps its colour.
        val paused = iconColour("Signal, paused for focus").saturation
        val colourful = iconColour("Maps, 1 notification").saturation
        assertTrue(paused < 0.1f && colourful > 0.3f, "$paused, $colourful")
        compose.onNodeWithContentDescription("Signal, paused for focus").performTouchInput { longClick() }
        compose.onNode(hasPaneTitle("Signal")).assertIsDisplayed()
        // Nor its newest notification, which would open it past the focus.
        compose.onNodeWithText("Ada").assertDoesNotExist()
    }

    @Test
    fun `screenshot paused app`() {
        showPaused()
        compose.onRoot().captureRoboImage("HomeScreen_focus_paused.png")
    }

    @Test
    fun `when a focus hides every favorite, home says so instead of how to add them`() {
        showPaused(favorites = emptyList(), favoritesPaused = true)

        compose.onNodeWithText("Your favorites are paused while you focus.").assertIsDisplayed()
        compose.onNodeWithText("Long-press an app to add it to your favorites.").assertDoesNotExist()
    }

    // On home: every way PixelBuddy opens a paused app is held back.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    // Monday 30 November 2026, 10:00 in UTC.
    private val clock = MutableClock(Instant.parse("2026-11-30T10:00:00Z"))

    private var resetKey by mutableIntStateOf(0)

    private fun showRoute(
        focus: FocusSettings,
        source: FakeAppSource = focusApps(),
        favorites: List<LauncherApp> = listOf(maps, signal),
        gestures: Gestures = Gestures(),
        pauseBefore: Boolean = false,
        onSettingsAt: (HomeSettingsPage) -> Unit = {},
        clock: MutableClock = this.clock,
    ): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking {
            settings.update { it.copy(favorites = favorites.map(LauncherApp::key), gestures = gestures, focus = focus) }
            if (pauseBefore) settings.setLaunchPause(signal.key, on = true)
        }
        val repository = AppRepository(source, settings, dispatcher = TestIo)
        compose.setContent {
            HomeRoute(
                repository,
                settings,
                icons,
                onOpenSettings = {},
                resetKey = resetKey,
                appearance = Appearance(clockFormat = ClockFormat.TwentyFourHour),
                onOpenSettingsAt = onSettingsAt,
                clock = clock,
            )
        }
        compose.assertWhenIdle { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        return settings
    }

    /** Signal paused for an hour from now, as [behavior] says. */
    private fun focusing(behavior: FocusBehavior) =
        FocusMode.start(FocusSettings(apps = setOf(signal.key), behavior = behavior), clock.instant(), 60)

    private fun countdown(until: String = "11:00") =
        compose.onAllNodes(
            SemanticsMatcher("countdown until $until") { node ->
                node.config
                    .getOrNull(SemanticsProperties.ContentDescription)
                    ?.any { it.startsWith("Focus mode until $until") } == true
            },
        )

    private fun countdownShows(until: String = "11:00") = countdown(until).fetchSemanticsNodes().isNotEmpty()

    private fun openSearch() = compose.onNodeWithText("▲ SEARCH").performClick()

    private fun tick(time: String) {
        clock.instant = Instant.parse(time)
        context.sendBroadcast(Intent(Intent.ACTION_TIME_TICK))
    }

    @Test
    fun `a focus started in the hour the clocks go back is on (#151)`() {
        // Sunday 25 October 2026 in Berlin: 03:00 summer time becomes 02:00 again. 01:15 UTC is the second 02:15.
        val second = MutableClock(Instant.parse("2026-10-25T01:15:00Z"), ZoneId.of("Europe/Berlin"))
        val focus = FocusMode.start(FocusSettings(apps = setOf(signal.key)), second.instant(), 60)

        showRoute(focus, clock = second)

        assertTrue(countdownShows("03:15"))
        compose.onNodeWithContentDescription("Signal, paused for focus").assertIsDisplayed()
    }

    @Test
    fun `without apps to pause nothing changes, even with a focus started`() {
        val source = focusApps()
        showRoute(FocusMode.start(FocusSettings(), clock.instant(), 60), source)

        assertEquals(false, countdownShows())
        compose.onNodeWithContentDescription("Signal").performClick()

        assertEquals(listOf("Signal"), source.started)
    }

    @Test
    fun `greyed out, a paused app stays shut and says until when, the search stays`() {
        val source = focusApps()
        showRoute(focusing(FocusBehavior.GreyOut), source)

        assertTrue(countdownShows())
        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()
        compose.assertWhenIdle { ShadowToast.getTextOfLatestToast() == "Signal is paused until 11:00" }
        compose.onNodeWithContentDescription("Maps").performClick()
        assertEquals(listOf("Maps"), source.started)

        openSearch()
        compose.onNode(hasSetTextAction()).performTextInput("sig")
        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()
        compose.onNode(hasSetTextAction()).performImeAction()
        // What was typed stays: another app can be picked.
        compose.onNode(hasSetTextAction()).assertIsDisplayed()

        assertEquals(listOf("Maps"), source.started)
    }

    @Test
    fun `hidden, paused apps are gone from home, the list and the search`() {
        showRoute(focusing(FocusBehavior.Hide))

        assertTrue(countdownShows())
        compose.onAllNodesWithContentDescription("Signal").assertCountEquals(0)
        compose.onNodeWithContentDescription("Maps").assertIsDisplayed()
        openSearch()
        compose.onNodeWithContentDescription("Spotify").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Signal").assertCountEquals(0)
        compose.onNode(hasSetTextAction()).performTextInput("sig")
        compose.onAllNodesWithContentDescription("Signal").assertCountEquals(0)
        compose.onAllNodesWithText("New message").assertCountEquals(0)
    }

    @Test
    fun `hidden, every favorite paused, home says so`() {
        showRoute(focusing(FocusBehavior.Hide), favorites = listOf(signal))

        compose.onNodeWithText("Your favorites are paused while you focus.").assertIsDisplayed()
    }

    @Test
    fun `asking first, a paused app opens only once confirmed, then after its pause`() {
        val source = focusApps()
        showRoute(focusing(FocusBehavior.Ask), source, pauseBefore = true)
        val question = { compose.onAllNodes(hasPaneTitle("Focus mode")).fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()
        compose.assertWhenIdle { question() }
        compose.onNodeWithText("Signal is paused until 11:00. Open it anyway?").assertIsDisplayed()
        compose.onNodeWithText("► Keep focusing").performClick()
        compose.assertWhenIdle { !question() }
        assertEquals(emptyList(), source.started)

        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()
        compose.assertWhenIdle { question() }
        compose.onNodeWithText("► Open anyway").performClick()
        // Its pause before opening (#98) still comes, after the question.
        compose.assertWhenIdle { compose.onAllNodesWithText("Take a breath.").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList(), source.started)
        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("► Open Signal").performClick()

        assertEquals(listOf("Signal"), source.started)
    }

    @Test
    fun `asking first in the search, it stays while the question shows and is done once the app opens anyway`() {
        val source = focusApps()
        showRoute(focusing(FocusBehavior.Ask), source, pauseBefore = true)
        val question = { compose.onAllNodes(hasPaneTitle("Focus mode")).fetchSemanticsNodes().isNotEmpty() }
        val searching = { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }

        openSearch()
        compose.onNode(hasSetTextAction()).performTextInput("sig")
        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()
        compose.assertWhenIdle { question() }
        compose.onNodeWithText("► Keep focusing").performClick()
        compose.assertWhenIdle { !question() }
        // Kept shut, what was typed stays.
        assertTrue(searching())

        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()
        compose.assertWhenIdle { question() }
        compose.onNodeWithText("► Open anyway").performClick()
        // Done like after any app, also when its pause comes first (#98).
        compose.assertWhenIdle { !searching() }
        compose.assertWhenIdle { compose.onAllNodesWithText("Take a breath.").fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("► Open Signal").performClick()

        assertEquals(listOf("Signal"), source.started)
        compose.onNodeWithText("▲ SEARCH").assertIsDisplayed()
    }

    /** YouTube as Google ships it, so the search offers "Search YouTube for …" (#231). */
    private val youTube =
        LauncherApp(
            key = AppKey(YOUTUBE, "$YOUTUBE.Main", 0),
            label = "YouTube",
            component = ComponentName(YOUTUBE, "$YOUTUBE.Main"),
            user = Process.myUserHandle(),
            isMainProfile = true,
        )

    private fun pausingYouTube(behavior: FocusBehavior) =
        FocusMode.start(FocusSettings(apps = setOf(youTube.key), behavior = behavior), clock.instant(), 60)

    private fun searchYouTubeFor(query: String) {
        openSearch()
        compose.onNode(hasSetTextAction()).performTextInput(query)
        compose.onNodeWithText("► Search YouTube for “$query”").performClick()
    }

    /** The search handed to an app since the last call, by package: null for none. */
    private fun handedTo(): String? = shadowOf(context as Application).nextStartedActivity?.`package`

    @Test
    fun `asking first, YouTube's search line asks too, the search stays, and opens anyway once confirmed (#231)`() {
        showRoute(pausingYouTube(FocusBehavior.Ask), focusApps(youTube))
        val question = { compose.onAllNodes(hasPaneTitle("Focus mode")).fetchSemanticsNodes().isNotEmpty() }
        val searching = { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }

        searchYouTubeFor("lofi")
        compose.assertWhenIdle { question() }
        compose.onNodeWithText("YouTube is paused until 11:00. Open it anyway?").assertIsDisplayed()
        assertNull(handedTo())
        compose.onNodeWithText("► Keep focusing").performClick()
        compose.assertWhenIdle { !question() }
        assertTrue(searching())
        assertNull(handedTo())

        compose.onNodeWithText("► Search YouTube for “lofi”").performClick()
        compose.assertWhenIdle { question() }
        compose.onNodeWithText("► Open anyway").performClick()

        compose.assertWhenIdle { !searching() }
        assertEquals(YOUTUBE, handedTo())
    }

    @Test
    fun `greyed out, YouTube's search line stays shut and the search stays (#231)`() {
        showRoute(pausingYouTube(FocusBehavior.GreyOut), focusApps(youTube))

        searchYouTubeFor("lofi")
        compose.assertWhenIdle { ShadowToast.getTextOfLatestToast() == "YouTube is paused until 11:00" }

        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        assertNull(handedTo())
    }

    @Test
    fun `hidden by a focus, YouTube's search line isn't offered, hidden by hand it still is (#231)`() {
        val settings = showRoute(pausingYouTube(FocusBehavior.Hide), focusApps(youTube))
        openSearch()
        compose.onNode(hasSetTextAction()).performTextInput("lofi")
        compose.onAllNodesWithText("► Search YouTube for “lofi”").assertCountEquals(0)

        runBlocking {
            settings.updateFocus { FocusSettings() }
            settings.hide(youTube.key)
        }

        compose.assertWhenIdle {
            compose.onAllNodesWithText("► Search YouTube for “lofi”").fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** The phone's web search goes to YouTube here, standing in for a browser. */
    private fun webSearchStaysShut(behavior: FocusBehavior) {
        val filter = IntentFilter(Intent.ACTION_WEB_SEARCH).apply { addCategory(Intent.CATEGORY_DEFAULT) }
        shadowOf(context.packageManager).run {
            addActivityIfNotPresent(youTube.component)
            addIntentFilterForActivity(youTube.component, filter)
        }
        showRoute(pausingYouTube(behavior), focusApps(youTube))
        openSearch()
        compose.onNode(hasSetTextAction()).performTextInput("lofi")

        compose.onNodeWithText("► Search the web for “lofi”").performClick()

        compose.assertWhenIdle { ShadowToast.getTextOfLatestToast() == "YouTube is paused until 11:00" }
        assertNull(shadowOf(context as Application).nextStartedActivity)
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test
    fun `greyed out, the web search's app stays shut and the search stays (#231)`() =
        webSearchStaysShut(FocusBehavior.GreyOut)

    @Test
    fun `hidden by a focus, the web search's app stays shut too (#231)`() = webSearchStaysShut(FocusBehavior.Hide)

    @Test
    fun `a paused app's shortcut found by the search stays shut and the search stays (#95)`() {
        showRoute(focusing(FocusBehavior.GreyOut))
        openSearch()
        compose.onNode(hasSetTextAction()).performTextInput("new mess")
        val hit = hasContentDescription("New message, Signal")
        compose.assertWhenIdle { compose.onAllNodes(hit).fetchSemanticsNodes().isNotEmpty() }

        compose.onNode(hit).performClick()

        compose.assertWhenIdle { ShadowToast.getTextOfLatestToast() == "Signal is paused until 11:00" }
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test
    fun `without a focus YouTube's search line opens at once and ends the search (#231)`() {
        showRoute(FocusSettings(), focusApps(youTube))

        searchYouTubeFor("lofi")

        assertEquals(YOUTUBE, handedTo())
        compose.assertWhenIdle { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a paused app's shortcuts and gesture are held back too`() {
        val source = focusApps()
        val swipe = Gestures().with(Gesture.SwipeLeft, GestureAction.App, signal.key)
        showRoute(focusing(FocusBehavior.GreyOut), source, gestures = swipe)

        compose.onNodeWithContentDescription("Signal, paused for focus").performTouchInput { longClick() }
        compose.assertWhenIdle { compose.onAllNodesWithText("New message").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("New message").performClick()
        compose.assertWhenIdle { ShadowToast.getTextOfLatestToast() == "Signal is paused until 11:00" }
        ShadowToast.reset()
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }
        compose.assertWhenIdle { ShadowToast.getTextOfLatestToast() == "Signal is paused until 11:00" }
        assertEquals(emptyList(), source.started)
        assertEquals(emptyList(), source.startedShortcuts)
    }

    @Test
    fun `hidden by a focus, the app a gesture opens isn't missing, it is paused`() {
        val source = focusApps()
        showRoute(
            focusing(FocusBehavior.Hide),
            source,
            gestures = Gestures().with(Gesture.SwipeLeft, GestureAction.App, signal.key),
        )

        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }

        compose.assertWhenIdle { ShadowToast.getTextOfLatestToast() == "Signal is paused until 11:00" }
        assertEquals(emptyList(), source.started)
    }

    @Test
    fun `at the minute tick it ends, the apps come back and nothing is written`() {
        val focus = focusing(FocusBehavior.GreyOut)
        val settings = showRoute(focus)
        compose.onNodeWithContentDescription("Focus mode until 11:00, 60 minutes left").assertIsDisplayed()

        tick("2026-11-30T10:59:00Z")
        compose.onNodeWithContentDescription("Focus mode until 11:00, 1 minute left").assertIsDisplayed()
        tick("2026-11-30T11:00:00Z")
        compose.assertWhenIdle { !countdownShows() }

        compose.onNodeWithContentDescription("Signal").assertIsDisplayed()
        assertEquals(focus, runBlocking { settings.focus.first() })
    }

    @Test
    fun `a schedule starts a focus by itself at the minute tick`() {
        val schedule = FocusSchedule(days = setOf(1), start = 10 * 60 + 30, end = 12 * 60)
        showRoute(FocusSettings(apps = setOf(signal.key), schedules = listOf(schedule)))
        assertEquals(false, countdownShows("12:00"))

        tick("2026-11-30T10:30:00Z")

        compose.assertWhenIdle { countdownShows("12:00") }
        compose.onNodeWithContentDescription("Signal, paused for focus").assertIsDisplayed()
    }

    @Test
    fun `ending early on home waits, then frees the apps and rests the schedule until it ends`() {
        val schedule = FocusSchedule(days = setOf(1), start = 9 * 60, end = 17 * 60)
        val settings =
            showRoute(
                FocusSettings(
                    apps = setOf(signal.key),
                    schedules = listOf(schedule),
                    session = FocusSession(0, 1),
                ),
            )

        countdown("17:00").onFirst().performClick()
        compose.onNodeWithText("1 app paused until 17:00").assertIsDisplayed()
        compose.onNodeWithText("► End focus").performClick()
        compose.mainClock.advanceTimeBy(10_500)
        compose.assertWhenIdle { runBlocking { settings.focus.first() }.scheduleOffUntil != null }

        val ended = runBlocking { settings.focus.first() }
        assertNull(ended.session)
        assertEquals(Instant.parse("2026-11-30T17:00:00Z").toEpochMilli(), ended.scheduleOffUntil)
        compose.assertWhenIdle { !countdownShows("17:00") }
        compose.onNodeWithContentDescription("Signal").assertIsDisplayed()
    }

    @Test
    fun `a long press on the countdown opens its settings, Home closes its panel`() {
        val pages = mutableListOf<HomeSettingsPage>()
        showRoute(focusing(FocusBehavior.GreyOut), onSettingsAt = { pages += it })

        countdown().onFirst().performTouchInput { longClick() }
        assertEquals(listOf(HomeSettingsPage.Focus), pages)
        countdown().onFirst().performClick()
        compose.onNode(hasPaneTitle("Focus mode")).assertIsDisplayed()
        resetKey++
        compose.assertWhenIdle { compose.onAllNodes(hasPaneTitle("Focus mode")).fetchSemanticsNodes().isEmpty() }
    }

    /** Maps, Signal and Spotify, and [more]; records which apps and shortcuts were started. Signal has a shortcut. */
    private fun focusApps(vararg more: LauncherApp) =
        signalShortcutSource(listOf(launcherApp("Maps"), launcherApp("Signal"), launcherApp("Spotify")) + more)
}

private const val YOUTUBE = "com.google.android.youtube"

package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.Looper
import android.os.UserHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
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
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.usage.LimitState
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import kotlinx.coroutines.Dispatchers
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
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import androidx.compose.ui.geometry.Rect as BarRect

/** Daily time limits on home (#97): the time bar, the grey icon, what TalkBack hears, the question before opening. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class TimeLimitTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val maps = app("Maps")
    private val signal = app("Signal")
    private val firefox = app("Firefox")
    private val clock = app("Clock")

    private fun minutes(minutes: Long) = Duration.ofMinutes(minutes)

    private fun state(
        used: Duration,
        limit: Duration = minutes(30),
    ) = LimitState(used, limit)

    private fun hasState(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    private val noState = SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    // The time bar's shape.

    @Test
    fun `the time bar sits inside the icon, clear of its corners, in whole pixels`() {
        // A 48 dp icon on the S24.
        val (track, fill) = TimeBar.rects(Size(126f, 126f), left = 0.5f)

        assertEquals(BarRect(24f, 99f, 102f, 110f), track)
        // Half of the inside of the track's frame.
        assertEquals(BarRect(26f, 101f, 63f, 108f), fill)
    }

    @Test
    fun `the bar drains to an empty track, keeping a pixel while any time is left`() {
        val size = Size(126f, 126f)

        assertEquals(74f, assertNotNull(TimeBar.rects(size, 1f).second).width)
        assertEquals(1f, assertNotNull(TimeBar.rects(size, 0.001f).second).width)
        assertNull(TimeBar.rects(size, 0f).second)
        // A small icon still gets a bar of three pixels, a pixel of it fill.
        val (track, fill) = TimeBar.rects(Size(24f, 24f), 1f)
        assertEquals(3f, track.height)
        assertEquals(1f, assertNotNull(fill).height)
    }

    // On home: the time bar, the grey icon and what TalkBack hears.

    private fun showHome(
        limits: Map<AppKey, LimitState>,
        favorites: List<LauncherApp> = listOf(maps, signal, firefox, clock),
        icon: @Composable (LauncherApp) -> Unit = { AppIcon(it, icons, IconPreset.Default.style) },
        lastApp: LauncherApp? = null,
        notifications: List<AppNotification> = emptyList(),
        paused: Set<AppKey> = emptySet(),
    ) = compose.setContent {
        HomeScreen(
            home = HomeApps(favorites, AppSorter(Locale.GERMANY).sort(favorites + listOfNotNull(lastApp))),
            onAppClick = { _, _ -> },
            onAppAction = {},
            onOpenSettings = {},
            icon = icon,
            lastApp = lastApp,
            lastAppOnTop = true,
            lastAppOutline = PixelBuddyColors.HpLow,
            notifications = notifications,
            limits = limits,
            paused = paused,
        )
    }

    @Test
    fun `from half its limit an app tells TalkBack what is left, at the limit that it is reached`() {
        showHome(
            mapOf(
                maps.key to state(minutes(14)),
                signal.key to state(minutes(22)),
                firefox.key to state(minutes(31)),
            ),
        )

        compose.onNodeWithContentDescription("Maps").assert(noState)
        compose.onNodeWithContentDescription("Signal").assert(hasState("8 min of 30 min left today"))
        compose.onNodeWithContentDescription("Firefox").assert(hasState("Daily limit reached"))
        compose.onNodeWithContentDescription("Clock").assert(noState)
    }

    @Test
    fun `what is left is rounded up and long limits are said in hours`() {
        showHome(
            mapOf(
                // Half a minute left is still a minute, not none.
                maps.key to state(Duration.ofSeconds(29 * 60 + 30)),
                signal.key to state(minutes(60), limit = minutes(90)),
                firefox.key to state(minutes(60), limit = minutes(120)),
            ),
        )

        compose.onNodeWithContentDescription("Maps").assert(hasState("1 min of 30 min left today"))
        compose.onNodeWithContentDescription("Signal").assert(hasState("30 min of 1 h 30 min left today"))
        compose.onNodeWithContentDescription("Firefox").assert(hasState("1 h of 2 h left today"))
    }

    @Test
    fun `work apps never show a limit, Android keeps their use apart`() {
        val teams = app("Teams", work = true)
        showHome(mapOf(teams.key to state(minutes(40))), favorites = listOf(teams))

        compose.onNodeWithContentDescription("Teams, work profile").assert(noState)
    }

    /** A plain red square for each app's icon, so the bar and the grey are easy to tell apart. */
    private val redIcon: @Composable (LauncherApp) -> Unit = { app ->
        Box(Modifier.testTag(app.label).size(48.dp).background(Color.Red))
    }

    /** [label]'s icon as it shows, with what is drawn over it. */
    private fun iconPixels(label: String) =
        compose
            .onNodeWithTag(label, useUnmergedTree = true)
            .captureToImage()
            .toPixelMap()

    @Test
    fun `the bar shows from half the limit, red in the last quarter, the icon grey once the time is up`() {
        showHome(
            mapOf(
                maps.key to state(minutes(14)),
                signal.key to state(minutes(20)),
                firefox.key to state(minutes(25)),
                clock.key to state(minutes(30)),
            ),
            icon = redIcon,
        )

        // Below half: the icon as always.
        val below = iconPixels("Maps")
        assertEquals(Color.Red, below[63, 104])
        assertEquals(Color.Red, below[28, 104])
        // A third left: a light bar from the left, the dark track after it; the icon above is as always.
        val third = iconPixels("Signal")
        assertEquals(PixelBuddyColors.Text, third[28, 104])
        assertNotEquals(Color.Red, third[95, 104])
        assertTrue(third[95, 104].red < 0.2f, "${third[95, 104]}")
        assertEquals(Color.Red, third[63, 50])
        // The last quarter: red.
        assertEquals(PixelBuddyColors.HpLow, iconPixels("Firefox")[28, 104])
        // Up: no colour left, an empty dark track.
        val up = iconPixels("Clock")
        val middle = up[63, 50]
        assertTrue(middle.red < 0.4f && abs(middle.red - middle.green) < 0.1f, "$middle")
        assertNotEquals(PixelBuddyColors.Text, up[28, 104])
        assertTrue(up[28, 104].red < 0.2f, "${up[28, 104]}")
    }

    @Test
    fun `paused by a focus too, an app keeps its time bar and greys out only once (#95)`() {
        showHome(
            mapOf(
                maps.key to state(minutes(30)),
                signal.key to state(minutes(30)),
                firefox.key to state(minutes(20)),
            ),
            icon = redIcon,
            paused = setOf(signal.key, firefox.key),
        )

        // Up and paused: as grey as up alone, not faded twice.
        val up = iconPixels("Maps")[63, 50]
        val both = iconPixels("Signal")[63, 50]
        assertTrue(abs(up.red - both.red) < 0.05f && abs(up.green - both.green) < 0.05f, "$up $both")
        // Paused with time left: grey, and the bar over it in its own colour.
        val paused = iconPixels("Firefox")
        val middle = paused[63, 50]
        assertTrue(middle.red < 0.4f && abs(middle.red - middle.green) < 0.1f, "$middle")
        assertEquals(PixelBuddyColors.Text, paused[28, 104])
        // TalkBack hears both.
        compose.onNodeWithContentDescription("Signal, paused for focus").assert(hasState("Daily limit reached"))
        val tenLeft = hasState("10 min of 30 min left today")
        compose.onNodeWithContentDescription("Firefox, paused for focus").assert(tenLeft)
    }

    @Test
    fun `the marks are accessible`() {
        showHome(mapOf(signal.key to state(minutes(22)), firefox.key to state(minutes(31))))

        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot time limits on home`() {
        val spotify = app("Spotify")
        // Spotify, started last with its outline (#93), and Signal have a dot (#92) as well as a time bar.
        showHome(
            mapOf(
                spotify.key to state(minutes(20)),
                maps.key to state(minutes(15)),
                signal.key to state(minutes(26)),
                firefox.key to state(minutes(45)),
            ),
            lastApp = spotify,
            notifications = listOf(notification(spotify, "New episode"), notification(signal, "Ada")),
        )

        compose
            .onNodeWithContentDescription("Spotify, 1 notification, Last used")
            .assert(hasState("10 min of 30 min left today"))
        compose.onRoot().captureRoboImage("HomeScreen_time_limits.png")
    }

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

    // The question itself.

    private fun showDialog(app: LauncherApp = signal) =
        compose.setContent {
            Box {
                HomeScreen(
                    home = HomeApps(listOf(maps), AppSorter(Locale.GERMANY).sort(listOf(maps))),
                    onAppClick = { _, _ -> },
                    onAppAction = {},
                    onOpenSettings = {},
                    icon = { AppIcon(it, icons, IconPreset.Default.style) },
                )
                LimitDialog(app, state(minutes(42)), onOpen = {}, onDismiss = {})
            }
        }

    @Test
    fun `screenshot the question`() {
        showDialog()

        compose.onNode(hasPaneTitle("Time's up for Signal")).assertIsDisplayed()
        compose.onNodeWithText("Used today: 42 min of 30 min.").assertIsDisplayed()
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage("LimitDialog.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the question in German, with a long name`() {
        showDialog(app("Sparkasse Banking-App für Privat- und Firmenkunden"))

        compose
            .onNode(hasPaneTitle("Die Zeit ist um: Sparkasse Banking-App für Privat- und Firmenkunden"))
            .assertIsDisplayed()
        compose.onNodeWithText("► Trotzdem öffnen").assertIsDisplayed()
        compose.onNodeWithText("► Nicht jetzt").assertIsDisplayed()
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage("LimitDialog_de.png")
    }

    @Test
    @Config(qualifiers = "w320dp-h693dp-560dpi", fontScale = 2f)
    fun `the question fits a small screen with the largest font and display size`() {
        showDialog()

        compose.onNodeWithText("► Open anyway").assertIsDisplayed()
        compose.onNodeWithText("► Not now").assertIsDisplayed()
        compose.assertAccessible(48 * compose.density.density)
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage("LimitDialog_font_2x.png")
    }

    // On home with the stored settings: every way home opens an app past its limit asks first.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private var resetKey by mutableIntStateOf(0)

    private fun showRoute(
        usage: FakeUsage = FakeUsage(mapOf("pkg.signal" to minutes(31))),
        source: RecordingSource = RecordingSource(),
        enabled: Boolean = true,
        atLimit: LimitAction = LimitAction.Ask,
        pause: Boolean = false,
        gestures: Gestures = Gestures(),
        lifecycle: LifecycleOwner? = null,
        onOpenSettingsAt: (HomeSettingsPage) -> Unit = {},
        focus: FocusSettings = FocusSettings(),
        clock: Clock? = null,
    ): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), Dispatchers.IO + storeJob)
        runBlocking {
            settings.update { s ->
                val limited = s.withTimeLimit(signal.key, 30)
                limited.copy(
                    favorites = listOf(maps.key, signal.key),
                    timeLimits = limited.timeLimits.copy(enabled = enabled, atLimit = atLimit),
                    gestures = gestures,
                    focus = focus,
                )
            }
            if (pause) settings.setLaunchPause(signal.key, on = true)
        }
        val repository = AppRepository(source, settings)
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides (lifecycle ?: LocalLifecycleOwner.current)) {
                HomeRoute(
                    repository,
                    settings,
                    icons,
                    onOpenSettings = {},
                    resetKey = resetKey,
                    onOpenSettingsAt = onOpenSettingsAt,
                    appUsage = usage,
                    clock = clock,
                )
            }
        }
        compose.waitUntil { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        return settings
    }

    private fun asks() = compose.onAllNodes(hasPaneTitle("Time's up for Signal")).fetchSemanticsNodes().isNotEmpty()

    // Monday 30 November 2026, 10:00 in UTC, for focus mode (#95).
    private val focusClock = MutableClock(Instant.parse("2026-11-30T10:00:00Z"))

    /** Signal paused by a focus for an hour from now (#95), as [behavior] says. */
    private fun focusing(behavior: FocusBehavior) =
        FocusMode.start(FocusSettings(apps = setOf(signal.key), behavior = behavior), focusClock.instant(), 60)

    private fun focusAsks() = compose.onAllNodes(hasPaneTitle("Focus mode")).fetchSemanticsNodes().isNotEmpty()

    /** Waits until home knows Signal's time is up. */
    private fun waitForTheLimit() =
        compose.waitUntil {
            compose.onAllNodes(hasState("Daily limit reached")).fetchSemanticsNodes().isNotEmpty()
        }

    private fun tapSignal() = compose.onNodeWithContentDescription("Signal").performClick()

    @Test
    fun `at its limit an app asks first, Open anyway opens it out of its icon, the others don't`() {
        val source = RecordingSource()
        showRoute(source = source)
        waitForTheLimit()

        listOf<() -> Unit>(
            { compose.onNodeWithText("► Not now").performClick() },
            { Espresso.pressBack() },
            { resetKey++ },
        ).forEach { end ->
            tapSignal()
            compose.waitUntil { asks() }
            compose.onNodeWithText("Used today: 31 min of 30 min.").assertIsDisplayed()
            end()
            compose.waitUntil { !asks() }
        }
        assertEquals(emptyList(), source.started)

        tapSignal()
        compose.waitUntil { asks() }
        compose.onNodeWithText("► Open anyway").performClick()

        assertEquals(listOf("Signal"), source.started)
        assertNotNull(source.bounds.single())
        compose.waitUntil { !asks() }
        // An app without a limit opens at once.
        compose.onNodeWithContentDescription("Maps").performClick()
        assertEquals(listOf("Signal", "Maps"), source.started)
        // It asks again next time: that is its point.
        tapSignal()
        compose.waitUntil { asks() }
    }

    @Test
    fun `with the grey icon only it opens at once`() {
        val source = RecordingSource()
        showRoute(source = source, atLimit = LimitAction.Mark)
        waitForTheLimit()

        tapSignal()

        assertEquals(listOf("Signal"), source.started)
        assertFalse(asks())
    }

    @Test
    fun `below its limit it opens at once`() {
        val source = RecordingSource()
        showRoute(FakeUsage(mapOf("pkg.signal" to minutes(29))), source)
        compose.waitUntil {
            compose.onAllNodes(hasState("1 min of 30 min left today")).fetchSemanticsNodes().isNotEmpty()
        }

        tapSignal()

        assertEquals(listOf("Signal"), source.started)
    }

    @Test
    fun `the question comes before the pause, which follows Open anyway`() {
        val source = RecordingSource()
        showRoute(source = source, pause = true)
        waitForTheLimit()

        tapSignal()
        compose.waitUntil { asks() }
        compose.onNodeWithText("Take a breath.").assertDoesNotExist()
        compose.onNodeWithText("► Open anyway").performClick()
        compose.waitUntil { compose.onAllNodesWithText("Take a breath.").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(emptyList(), source.started)
        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("► Open Signal").performClick()

        assertEquals(listOf("Signal"), source.started)
    }

    @Test
    fun `paused by a focus that asks first, it asks once, past Open anyway straight to the pause (#95)`() {
        val source = RecordingSource()
        showRoute(source = source, pause = true, focus = focusing(FocusBehavior.Ask), clock = focusClock)
        waitForTheLimit()
        // Both show: TalkBack hears the focus with the name and the limit as its state.
        compose
            .onNodeWithContentDescription("Signal, paused for focus")
            .assert(hasState("Daily limit reached"))

        // Focus mode asks first; kept focusing, the limit doesn't ask after it.
        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()
        compose.waitUntil { focusAsks() }
        assertFalse(asks())
        compose.onNodeWithText("► Keep focusing").performClick()
        compose.waitUntil { !focusAsks() }
        assertFalse(asks())
        assertEquals(emptyList(), source.started)

        // Opened anyway past the focus, that was the one question: the pause before opening (#98) comes next.
        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()
        compose.waitUntil { focusAsks() }
        compose.onNodeWithText("► Open anyway").performClick()
        compose.waitUntil { compose.onAllNodesWithText("Take a breath.").fetchSemanticsNodes().isNotEmpty() }
        assertFalse(asks())
        assertEquals(emptyList(), source.started)
        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("► Open Signal").performClick()

        assertEquals(listOf("Signal"), source.started)
        assertFalse(asks())
    }

    @Test
    fun `kept shut by a focus, it never gets as far as its limit (#95)`() {
        val source = RecordingSource()
        showRoute(source = source, focus = focusing(FocusBehavior.GreyOut), clock = focusClock)
        waitForTheLimit()

        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()

        compose.waitUntil { ShadowToast.getTextOfLatestToast()?.startsWith("Signal is paused until 11:00") == true }
        assertFalse(asks())
        assertEquals(emptyList(), source.started)
        // Once the focus is over, its limit asks again.
        focusClock.instant = Instant.parse("2026-11-30T11:01:00Z")
        context.sendBroadcast(Intent(Intent.ACTION_TIME_TICK))
        compose.waitUntil {
            compose.onAllNodesWithContentDescription("Signal, paused for focus").fetchSemanticsNodes().isEmpty()
        }
        tapSignal()
        compose.waitUntil { asks() }
        assertEquals(emptyList(), source.started)
    }

    @Test
    fun `its gesture, Enter in the search and its shortcuts ask too`() {
        val source = RecordingSource()
        showRoute(source = source, gestures = Gestures().with(Gesture.SwipeLeft, GestureAction.App, signal.key))
        waitForTheLimit()

        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }
        compose.waitUntil { asks() }
        compose.onNodeWithText("► Not now").performClick()
        compose.waitUntil { !asks() }

        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("sig")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.waitUntil { asks() }
        compose.onNodeWithText("► Not now").performClick()
        compose.waitUntil { !asks() }

        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("new mes")
        compose.waitUntil {
            compose.onAllNodes(hasContentDescription("New message, Signal")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("New message, Signal").performClick()
        compose.waitUntil { asks() }
        assertEquals(emptyList(), source.shortcuts)
        compose.onNodeWithText("► Open anyway").performClick()

        assertEquals(listOf("New message"), source.shortcuts)
        assertEquals(emptyList(), source.started)
    }

    @Test
    fun `while time limits are off nothing is read and nothing asks`() {
        val usage = FakeUsage(mapOf("pkg.signal" to minutes(90)))
        val source = RecordingSource()
        showRoute(usage, source, enabled = false)

        tapSignal()
        compose.waitForIdle()

        assertEquals(listOf("Signal"), source.started)
        assertEquals(0, usage.checks)
        assertEquals(0, usage.reads)
        compose.onNodeWithContentDescription("Signal").assert(noState)
    }

    @Test
    fun `without the usage access home says so, its hint opens the time limits, and nothing asks`() {
        val usage = FakeUsage(mapOf("pkg.signal" to minutes(90)), granted = false)
        val source = RecordingSource()
        val opened = mutableListOf<HomeSettingsPage>()
        showRoute(usage, source, onOpenSettingsAt = { opened += it })

        compose.waitUntil {
            compose.onAllNodesWithText("► Usage access missing: tap to allow").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("► Usage access missing: tap to allow").performClick()
        assertEquals(listOf(HomeSettingsPage.TimeLimits), opened)
        assertEquals(0, usage.reads)

        tapSignal()
        assertEquals(listOf("Signal"), source.started)
    }

    @Test
    fun `usage is read only while home is visible, again when it shows and when the time zone is set`() {
        val usage = FakeUsage(mapOf("pkg.signal" to minutes(31)))
        val owner = TestLifecycle()
        showRoute(usage, lifecycle = owner)
        waitForTheLimit()
        assertEquals(1, usage.reads)

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        context.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
        compose.waitForIdle()
        assertEquals(1, usage.reads)

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil { usage.reads == 2 }
        // Once home listens again.
        compose.mainClock.advanceTimeBy(1_000)
        context.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
        shadowOf(Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(3, usage.reads)
        // Only the apps with a limit are read.
        assertEquals(setOf("pkg.signal"), usage.packages)
    }

    @Test
    fun `the question over home is accessible`() {
        showRoute()
        waitForTheLimit()

        tapSignal()
        compose.waitUntil { asks() }

        compose.assertAccessible(48 * compose.density.density)
    }

    /** The usage access as Android has it, [granted] or not, and today's [used] time by package; counts the reads. */
    private class FakeUsage(
        private val used: Map<String, Duration>,
        private val granted: Boolean = true,
    ) : AppUsage {
        var checks = 0
        var reads = 0
        var packages = emptySet<String>()

        override fun hasAccess(): Boolean {
            checks++
            return granted
        }

        override suspend fun usageToday(
            packages: Set<String>,
            now: Instant,
            zone: ZoneId,
        ): Map<String, Duration>? {
            reads++
            this.packages = packages
            return if (granted) used.filterKeys { it in packages } else null
        }

        override suspend fun phoneUse(
            from: Instant,
            now: Instant,
        ): PhoneUse? = null

        override fun settingsIntent() = Intent()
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

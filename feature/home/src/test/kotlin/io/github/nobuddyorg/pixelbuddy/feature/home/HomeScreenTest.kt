package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.format.DateFormat.is24HourFormat
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppListEntry
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppState
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.Profile
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarEvent
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarInfo
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarSource
import io.github.nobuddyorg.pixelbuddy.core.data.contacts.Contact
import io.github.nobuddyorg.pixelbuddy.core.data.contacts.ContactSource
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaAction
import io.github.nobuddyorg.pixelbuddy.core.data.media.NowPlaying
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CalendarSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockPosition
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppOutlineShape
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSkin
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailCurve
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailSize
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TemperatureUnit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.world.FindKind
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropWorld
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.LocalBackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MovingSkyState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetAnimation
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyHabit
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkySeason
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyWeather
import io.github.nobuddyorg.pixelbuddy.core.designsystem.petPixel
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.rail.DEFAULT_LETTER_SP
import io.github.nobuddyorg.pixelbuddy.core.rail.Rail
import io.github.nobuddyorg.pixelbuddy.core.rail.RailOptions
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppNotifications
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppSource
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import io.github.nobuddyorg.pixelbuddy.core.weather.HttpGet
import io.github.nobuddyorg.pixelbuddy.core.weather.OpenMeteoClient
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherCache
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherRepository
import kotlinx.coroutines.Job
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
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The default outline of the last started app (#93), as in the settings. */
private val OutlineRed = Color(0xFFFF4D5E)

/** Enough apps for the list of all apps to scroll: four per letter. */
private val manyApps: List<AppListEntry> =
    AppSorter(Locale.GERMANY).sort(
        ('A'..'Z').flatMap { letter ->
            listOf("a", "b", "c", "d").map { launcherApp("$letter app $it") }
        },
    )

private val sampleApps: List<AppListEntry> =
    AppSorter(Locale.GERMANY).sort(
        listOf(
            launcherApp("Firefox"),
            launcherApp("Signal"),
            launcherApp("Spotify"),
            launcherApp("Proton Mail"),
            launcherApp("Maps"),
            launcherApp("Ärzte"),
            launcherApp("Telefon"),
            launcherApp("Teams", work = true),
            launcherApp("1Password"),
        ),
    )

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = S24)
class HomeScreenTest {
    // An activity of its own, to move it to the background and back (#100).
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val favorites =
        listOf("Signal", "Firefox", "Maps").map { label ->
            sampleApps
                .first {
                    it.app.label == label
                }.app
        }

    private val actions = mutableListOf<AppAction>()

    /** Music for the controls below the date (#103). */
    private val song =
        NowPlaying(
            packageName = "org.example.music",
            title = "Chiptune Sunrise",
            artist = "The Pixels",
            playing = true,
            canSkipPrevious = true,
            canSkipNext = true,
            art = null,
        )

    private var resetKey by mutableIntStateOf(0)

    // How many rows show an app's icon right now, by label: on home, in the search, or both while one fades.
    private val iconRows = mutableMapOf<String, Int>()

    private fun iconsShown(label: String) = iconRows[label] ?: 0

    // The view Compose reads the window insets from.
    private var composeView: View? = null

    /** Something over home, like the pause before an app opens (#98). */
    private var covered by mutableStateOf(false)

    /** Replaces the moving sky's state while home shows, like going on at another step (#81). */
    private var skyState by mutableStateOf<MovingSkyState?>(null)

    /** Replaces the pixel pet while home shows, like turning it on in the settings (#94). */
    private var placeSlot by mutableStateOf(PetPlace())

    private var petSlot by mutableStateOf<(@Composable ((Int) -> PetLane.Span, Boolean) -> Unit)?>(null)

    /** Replaces the rail's letter size while home shows, like a new size in the settings. */
    private var railSp by mutableStateOf<Float?>(null)
    private var railCurve by mutableStateOf(RailCurve.Medium)
    private var railDistanceDp by mutableStateOf(12)

    private fun show(
        apps: List<AppListEntry> = sampleApps,
        favorites: List<LauncherApp> = emptyList(),
        hidden: List<AppListEntry> = emptyList(),
        onAppClick: (LauncherApp) -> Unit = {},
        onOpenSettings: () -> Unit = {},
        onSwipeDown: () -> Boolean = { false },
        gestures: Gestures = Gestures(),
        onLock: () -> Unit = {},
        onCartridges: () -> Unit = {},
        onMissingApp: (AppKey?) -> Unit = {},
        shortcuts: suspend (LauncherApp) -> AppShortcuts = { AppShortcuts.None },
        notifications: List<AppNotification> = emptyList(),
        onNotification: (NotificationAction) -> Unit = {},
        widget: (@Composable () -> Unit)? = null,
        widgetBelow: Boolean = false,
        onWebSearch: ((String) -> Unit)? = null,
        moreResults: @Composable (String) -> List<SearchHit> = { emptyList() },
        nowPlaying: NowPlaying? = null,
        onMedia: (MediaAction) -> Unit = {},
        onHideMedia: () -> Unit = {},
        movingSky: SkyScene? = null,
        movingSkyState: MovingSkyState = MovingSkyState(),
        backdrop: BackdropScene? = null,
        backdropState: BackdropState = BackdropState(),
        railLetterSp: Float = DEFAULT_LETTER_SP,
        railOnlyLettersWithApps: Boolean = false,
        mostUsed: List<LauncherApp>? = null,
        skyHabit: SkyHabit? = null,
        pet: (@Composable ((Int) -> PetLane.Span, Boolean) -> Unit)? = null,
        onSkyTap: (() -> Unit)? = null,
        direction: LayoutDirection? = null,
        petPlace: PetPlace? = null,
        roundCorners: Boolean = false,
        /** The rest of the look, such as the font and the dithering ("How retro?"); the sky and corners above win. */
        look: PixelBuddyStyle = PixelBuddyStyle(),
        /** How strongly the background shows (#346); full as before. */
        backgroundStrength: Float = 1f,
        /** Where home goes: the rule, or a [StateRestorationTester] to recreate it (#233). */
        setContent: (@Composable () -> Unit) -> Unit = compose::setContent,
        /** The real clock, date and battery above the favorites; most pictures leave them out (#247). */
        withHeader: Boolean = false,
    ) = setContent {
        val view = LocalView.current
        SideEffect { composeView = view }
        // The moving sky (#81) comes with the theme, like on the phone; a world (#303) is built in the first frame.
        CompositionLocalProvider(
            LocalLayoutDirection provides (direction ?: LocalLayoutDirection.current),
            LocalBackdropBuilds provides BackdropBuilds.Now,
        ) {
            PixelBuddyTheme(
                look.copy(
                    movingSky = movingSky ?: look.movingSky,
                    backdrop = backdrop ?: look.backdrop,
                    roundCorners = roundCorners || look.roundCorners,
                    backgroundStrength = backgroundStrength,
                ),
            ) {
                HomeScreen(
                    home = HomeApps(favorites, apps, hidden),
                    onAppClick = { app, _ -> onAppClick(app) },
                    onAppAction = { actions += it },
                    onOpenSettings = onOpenSettings,
                    resetKey = resetKey,
                    gestures = gestures,
                    onOpenNotifications = onSwipeDown,
                    onLock = onLock,
                    onCartridges = onCartridges,
                    onMissingApp = onMissingApp,
                    header = {
                        Column {
                            // Only where a test is about the header in home's layout (#247): HomeHeaderTest has its
                            // own pictures, and a change to it shouldn't change every picture of home.
                            if (withHeader) {
                                HomeHeader(
                                    LocalDateTime.of(2026, 11, 6, 21, 45),
                                    true,
                                    BatteryState(58, charging = false),
                                    {},
                                    {},
                                )
                            }
                            nowPlaying?.let { MediaRow(it, null, onMedia, onHideMedia) }
                        }
                    },
                    icon = { app ->
                        DisposableEffect(app.label) {
                            iconRows[app.label] = iconsShown(app.label) + 1
                            onDispose { iconRows[app.label] = iconsShown(app.label) - 1 }
                        }
                        AppIcon(app, icons, IconPreset.Default.style)
                    },
                    shortcuts = shortcuts,
                    shortcutIcon = { shortcut -> ShortcutIcon(shortcut, icons, IconPreset.Default.style) },
                    notifications = notifications,
                    onNotification = onNotification,
                    widget = widget,
                    widgetBelow = widgetBelow,
                    onWebSearch = onWebSearch,
                    moreResults = moreResults,
                    covered = covered,
                    movingSkyState = skyState ?: movingSkyState,
                    backdropState = backdropState,
                    mostUsed = mostUsed,
                    skyHabit = skyHabit,
                    pet = pet ?: petSlot,
                    petPlace = petPlace ?: placeSlot,
                    onSkyTap = onSkyTap,
                    rail =
                        RailOptions(
                            letterSp = railSp ?: railLetterSp,
                            onlyLettersWithApps = railOnlyLettersWithApps,
                            curve = railCurve,
                            distanceDp = railDistanceDp,
                        ),
                )
            }
        }
    }

    /**
     * Sends the window insets of [type] (and of the [more] types) to home, as the system does with gesture navigation,
     * 3-button navigation or the keyboard.
     */
    private fun dispatchInsets(
        type: Int,
        insets: Insets,
        vararg more: Pair<Int, Insets>,
    ) {
        val view = checkNotNull(composeView)
        val builder = WindowInsetsCompat.Builder().setInsets(type, insets)
        more.forEach { (other, otherInsets) -> builder.setInsets(other, otherInsets) }
        if (type == WindowInsetsCompat.Type.ime()) builder.setVisible(type, true)
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(view, builder.build()) }
        compose.waitForIdle()
    }

    private fun notification(
        app: String,
        title: String,
        text: String = "",
        clearable: Boolean = true,
        key: String = "$app/$title",
    ) = AppNotification(
        key = key,
        packageName = launcherApp(app).component.packageName,
        user = launcherApp(app).user,
        title = title,
        text = text,
        postedAt = 0,
        clearable = clearable,
    )

    private fun shortcutsOf(vararg labels: String): suspend (LauncherApp) -> AppShortcuts =
        { app -> AppShortcuts.Available(labels.mapIndexed { i, label -> AppShortcut(app, "s$i", label) }) }

    @Test
    fun `apps are listed in order`() {
        showAll()

        val labels =
            compose
                .onAllNodesWithContentDescription("", substring = true)
                .fetchSemanticsNodes()
                .mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.single() }
        val expected = sampleApps.map { it.app }.map { if (it.isMainProfile) it.label else "${it.label}, work profile" }
        // The header (clock, battery) has descriptions too; compare only the app rows.
        assertInOrder(expected, labels.filter { it in expected })
    }

    @Test
    fun `tapping an app opens it`() {
        val clicked = mutableListOf<LauncherApp>()
        show(onAppClick = { clicked += it })
        openSearch()

        compose.onNodeWithContentDescription("Signal").performClick()

        assertEquals(listOf("Signal"), clicked.map { it.label })
    }

    @Test
    fun `work apps are marked`() {
        showAll()

        compose.onNodeWithContentDescription("Teams, work profile").assertIsDisplayed()
    }

    @Test
    fun `a clone is marked as one, not as work (#268)`() {
        val clone = launcherApp("Chat", work = true).copy(profile = Profile.Clone)
        val other = launcherApp("Notes", work = true).copy(profile = Profile.Other)
        show(apps = listOf(AppListEntry(clone, "C"), AppListEntry(other, "N")))
        openSearch()

        compose.onNodeWithContentDescription("Chat, clone").assertIsDisplayed()
        compose.onNodeWithContentDescription("Notes, other profile").assertIsDisplayed()
        compose.onNodeWithText("Work", substring = true).assertDoesNotExist()
    }

    @Test
    fun `long press on empty space opens the settings`() {
        var opened = 0
        show(apps = emptyList(), onOpenSettings = { opened++ })

        compose.onRoot().performTouchInput { longClick() }

        assertEquals(1, opened)
    }

    @Test
    fun `gestures do what the settings say`() {
        var settingsOpened = 0
        var pulled = 0
        show(
            favorites = favorites,
            onOpenSettings = { settingsOpened++ },
            onSwipeDown = { pulled++ > -1 },
            gestures =
                Gestures(
                    swipeUp = GestureAction.Notifications,
                    swipeDown = GestureAction.Settings,
                    longPress = GestureAction.Search,
                ),
        )

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.2f, endY = height * 0.05f) }
        assertEquals(1, pulled)
        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.1f, endY = height * 0.4f) }
        assertEquals(1, settingsOpened)
        compose.onRoot().performTouchInput { longClick(Offset(width * 0.5f, height * 0.6f)) }
        searchField().assertIsFocused()
        assertEquals(1, settingsOpened)
    }

    @Test
    fun `gestures set to nothing do nothing, and the long press then still opens the settings`() {
        var settingsOpened = 0
        show(
            apps = emptyList(),
            onOpenSettings = { settingsOpened++ },
            gestures = Gestures(GestureAction.Nothing, GestureAction.Nothing, GestureAction.Nothing),
        )

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f) }
        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.7f) }
        searchField().assertDoesNotExist()
        assertEquals(0, settingsOpened)

        compose.onRoot().performTouchInput { longClick() }
        assertEquals(1, settingsOpened)
    }

    @Test
    fun `a double tap set to lock locks the screen`() {
        var locked = 0
        var settingsOpened = 0
        show(
            apps = emptyList(),
            onOpenSettings = { settingsOpened++ },
            onLock = { locked++ },
            gestures = Gestures(doubleTap = GestureAction.Lock),
        )

        compose.onRoot().performTouchInput { doubleClick() }

        assertEquals(1, locked)
        assertEquals(0, settingsOpened)
    }

    @Test
    fun `a double tap set to show a surprise plays one of the world's at once, even while it stands still`() {
        compose.mainClock.autoAdvance = false
        val state = BackdropState()
        show(
            apps = emptyList(),
            backdrop = BackdropScene(BackdropWorld.PirateIsland),
            backdropState = state,
            gestures = Gestures(doubleTap = GestureAction.Surprise),
        )
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(0L, state.step)

        compose.onRoot().performTouchInput { doubleClick() }
        // With the clock moved by hand, the tap's change is only sent on here; it reaches the world in the next frames.
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(1_000)

        // The still world steps on through its surprise, and stands still again once it is over.
        assertTrue(state.surprising)
        assertTrue(state.step > 0)
        compose.mainClock.advanceTimeBy(60_000)
        assertFalse(state.surprising)
    }

    @Test
    fun `a gesture set to show a surprise does nothing without a world`() {
        val state = BackdropState()
        show(apps = emptyList(), backdropState = state, gestures = Gestures(doubleTap = GestureAction.Surprise))
        compose.onRoot().performTouchInput { doubleClick() }
        compose.waitForIdle()
        assertEquals(0L, state.step)
        assertFalse(state.surprising)
    }

    @Test
    fun `with animations turned off a gesture set to show a surprise does nothing`() {
        Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val state = BackdropState()
        show(
            apps = emptyList(),
            backdrop = BackdropScene(BackdropWorld.PirateIsland),
            backdropState = state,
            gestures = Gestures(doubleTap = GestureAction.Surprise),
        )
        compose.onRoot().performTouchInput { doubleClick() }
        compose.waitForIdle()
        assertEquals(0L, state.step)
        assertFalse(state.surprising)
    }

    /** Three taps, each well within the double-tap timeout of the one before. */
    private fun tripleTap() =
        compose.onRoot().performTouchInput {
            click()
            advanceEventTime(100)
            click()
            advanceEventTime(100)
            click()
        }

    @Test
    fun `a triple tap set to switch cartridges lists them, a double tap still does its own`() {
        var listed = 0
        var locked = 0
        show(
            apps = emptyList(),
            onLock = { locked++ },
            onCartridges = { listed++ },
            gestures = Gestures(doubleTap = GestureAction.Lock, tripleTap = GestureAction.Cartridges),
        )

        tripleTap()
        compose.waitForIdle()
        assertEquals(1, listed)
        assertEquals(0, locked)

        // Two taps: once no third comes, the double tap's.
        compose.onRoot().performTouchInput { doubleClick() }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals(1, listed)
        assertEquals(1, locked)
    }

    @Test
    fun `with a triple tap a long press and a tap on the sky still do theirs`() {
        var settingsOpened = 0
        var listed = 0
        show(
            apps = emptyList(),
            onOpenSettings = { settingsOpened++ },
            onCartridges = { listed++ },
            gestures = Gestures(tripleTap = GestureAction.Cartridges),
        )

        compose.onRoot().performTouchInput { longClick() }
        assertEquals(1, settingsOpened)
        // Without a double tap two taps are just a tap, and nothing is listed.
        compose.onRoot().performTouchInput { doubleClick() }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals(0, listed)
        tripleTap()
        compose.waitForIdle()
        assertEquals(1, listed)
    }

    @Test
    fun `a swipe can lock the screen too`() {
        var locked = 0
        show(apps = emptyList(), onLock = { locked++ }, gestures = Gestures(swipeDown = GestureAction.Lock))

        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.7f) }

        assertEquals(1, locked)
    }

    @Test
    fun `without a double tap action a double tap does nothing`() {
        var locked = 0
        var settingsOpened = 0
        show(apps = emptyList(), onOpenSettings = { settingsOpened++ }, onLock = { locked++ })

        compose.onRoot().performTouchInput { doubleClick() }

        assertEquals(0, locked)
        assertEquals(0, settingsOpened)
        searchField().assertDoesNotExist()
    }

    @Test
    fun `accessibility services can lock when a gesture locks`() {
        var locked = 0
        show(onLock = { locked++ }, gestures = Gestures(doubleTap = GestureAction.Lock))

        val home = compose.onNode(hasPaneTitle("Home screen"))
        val lock =
            home
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .single { it.label == "Lock screen" }
        compose.runOnIdle { lock.action() }

        assertEquals(1, locked)
    }

    @Test
    fun `without a lock gesture there is no lock action`() {
        show()

        compose
            .onNode(hasPaneTitle("Home screen"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions))
    }

    @Test
    fun `settings can be opened with accessibility services`() {
        var opened = 0
        show(onOpenSettings = { opened++ })

        compose.onNode(hasPaneTitle("Home screen")).performSemanticsAction(SemanticsActions.OnLongClick)

        assertEquals(1, opened)
    }

    // Sideways swipes and opening an app by gesture (#96)

    private fun sample(label: String) = sampleApps.first { it.app.label == label }.app

    /** Swipes left and right open Maps. */
    private val sidewaysToMaps =
        Gestures()
            .with(Gesture.SwipeLeft, GestureAction.App, sample("Maps").key)
            .with(Gesture.SwipeRight, GestureAction.App, sample("Maps").key)

    @Test
    fun `sideways swipes do what the settings say`() {
        val opened = mutableListOf<String>()
        var locked = 0
        show(
            favorites = favorites,
            onAppClick = { opened += it.label },
            onLock = { locked++ },
            gestures =
                Gestures(
                    swipeRight = GestureAction.Lock,
                ).with(Gesture.SwipeLeft, GestureAction.App, sample("Maps").key),
        )

        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }
        assertEquals(listOf("Maps"), opened)
        compose.onRoot().performTouchInput { swipeRight(startX = width * 0.2f, endX = width * 0.7f) }
        assertEquals(1, locked)
        // A short one does nothing.
        compose.onRoot().performTouchInput {
            swipeLeft(
                startX = width * 0.5f,
                endX = width * 0.45f,
                durationMillis = 500,
            )
        }

        assertEquals(listOf("Maps"), opened)
        assertEquals(1, locked)
        searchField().assertDoesNotExist()
    }

    @Test
    fun `a sideways swipe across an app is the swipe, not a tap`() {
        val opened = mutableListOf<String>()
        show(favorites = favorites, onAppClick = { opened += it.label }, gestures = sidewaysToMaps)

        compose.onNodeWithContentDescription("Signal").performTouchInput { swipeLeft() }

        assertEquals(listOf("Maps"), opened)
    }

    @Test
    fun `without sideways swipes a sideways drag across an app is still a tap`() {
        val opened = mutableListOf<String>()
        show(favorites = favorites, onAppClick = { opened += it.label })

        compose.onNodeWithContentDescription("Signal").performTouchInput { swipeLeft() }

        assertEquals(listOf("Signal"), opened)
    }

    @Test
    fun `sideways swipes leave reordering the favorites alone`() {
        val opened = mutableListOf<String>()
        show(favorites = favorites, onAppClick = { opened += it.label }, gestures = sidewaysToMaps)
        openMenu("Signal")
        compose.onNodeWithText("Reorder favorites", substring = true).performClick()

        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }

        assertEquals(emptyList(), opened)
        compose.onNodeWithText("► DONE").assertIsDisplayed()
        compose.onNodeWithContentDescription("Move Signal").assertIsDisplayed()
    }

    @Test
    fun `every gesture can open an app, hidden ones too`() {
        val opened = mutableListOf<String>()
        val hiddenApp = sampleApps.first { it.app.label == "Telefon" }
        show(
            apps = sampleApps - hiddenApp,
            favorites = favorites,
            hidden = listOf(hiddenApp),
            onAppClick = { opened += it.label },
            gestures =
                Gestures(swipeUp = GestureAction.Settings)
                    .with(Gesture.SwipeDown, GestureAction.App, sample("Maps").key)
                    .with(Gesture.DoubleTap, GestureAction.App, sample("Signal").key)
                    .with(Gesture.LongPress, GestureAction.App, hiddenApp.app.key),
        )

        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.7f) }
        compose.onRoot().performTouchInput { doubleClick(Offset(width * 0.5f, height * 0.6f)) }
        compose.onRoot().performTouchInput { longClick(Offset(width * 0.5f, height * 0.6f)) }

        assertEquals(listOf("Maps", "Signal", "Telefon"), opened)
    }

    @Test
    fun `a gesture whose app is gone says so and opens nothing`() {
        val opened = mutableListOf<String>()
        var missing = 0
        show(
            favorites = favorites,
            onAppClick = { opened += it.label },
            onMissingApp = { missing++ },
            gestures =
                Gestures()
                    .with(Gesture.DoubleTap, GestureAction.App, AppKey("pkg.gone", "pkg.gone.Main", 0))
                    // Uninstalled: the gesture still opens an app, but none.
                    .with(Gesture.SwipeLeft, GestureAction.App),
        )

        compose.onRoot().performTouchInput { doubleClick(Offset(width * 0.5f, height * 0.6f)) }
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }

        assertEquals(2, missing)
        assertEquals(emptyList(), opened)
    }

    @Test
    fun `sideways swipes from the screen edges are left to Back`() {
        val opened = mutableListOf<String>()
        show(favorites = favorites, onAppClick = { opened += it.label }, gestures = sidewaysToMaps)
        val density = compose.density.density
        val strip = (30 * density).roundToInt()
        dispatchInsets(WindowInsetsCompat.Type.systemGestures(), Insets.of(strip, 0, strip, 0))

        // In from the left edge, and from the right edge above the rail: Back's.
        compose.onRoot().performTouchInput { swipeRight(startX = 10 * density, endX = width * 0.6f) }
        compose.onRoot().performTouchInput {
            swipe(Offset(width - 10 * density, height * 0.08f), Offset(width * 0.3f, height * 0.08f), 200)
        }
        assertEquals(emptyList(), opened)

        // Just beside the strips they are home's.
        compose.onRoot().performTouchInput { swipeRight(startX = 40 * density, endX = width * 0.6f) }
        compose.onRoot().performTouchInput {
            swipe(Offset(width - 40 * density, height * 0.08f), Offset(width * 0.3f, height * 0.08f), 200)
        }
        assertEquals(listOf("Maps", "Maps"), opened)
    }

    @Test
    fun `the rail keeps its own sideways drags`() {
        val opened = mutableListOf<String>()
        show(favorites = favorites, onAppClick = { opened += it.label }, gestures = sidewaysToMaps)

        // From ★, which keeps the favorites, far out to the left: the rail follows the finger, home doesn't swipe.
        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            val star = Offset(centerX, railY(Rail.FAVORITES))
            swipe(star, star - Offset(600f, 0f), 300)
        }

        assertEquals(emptyList(), opened)
        assertEquals(favorites.map { it.label }, appRowLabels())
    }

    @Test
    fun `on the music controls a sideways swipe still only hides them`() {
        val opened = mutableListOf<String>()
        var hidden = 0
        show(
            favorites = favorites,
            onAppClick = { opened += it.label },
            gestures = sidewaysToMaps,
            nowPlaying = song,
            onHideMedia = { hidden++ },
        )

        compose.onNodeWithContentDescription("Chiptune Sunrise, The Pixels").performTouchInput {
            swipe(Offset(right, centerY), Offset(right - 500f, centerY), durationMillis = 300)
        }

        assertEquals(1, hidden)
        assertEquals(emptyList(), opened)
        // Beside the controls, home has its swipe.
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }
        assertEquals(listOf("Maps"), opened)
    }

    @Test
    fun `sideways swipes count only on the favorites`() {
        val opened = mutableListOf<String>()
        // The swipe below runs over the header, so it has to be there.
        show(withHeader = true, favorites = favorites, onAppClick = { opened += it.label }, gestures = sidewaysToMaps)
        tapRail("M")
        backButton().assertIsDisplayed()

        // Over the header: in the list of all apps a sideways drag over an app is a tap, as it always was.
        compose.onRoot().performTouchInput {
            swipe(Offset(width * 0.7f, height * 0.08f), Offset(width * 0.2f, height * 0.08f), 200)
        }

        assertEquals(emptyList(), opened)
    }

    @Test
    fun `the route opens a gesture's app, or says it is gone`() {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking {
            settings.update {
                it.copy(
                    favorites = listOf(launcherApp("Maps").key),
                    gestures =
                        Gestures(searchButton = false)
                            .with(Gesture.DoubleTap, GestureAction.App, launcherApp("Maps").key)
                            .with(Gesture.SwipeLeft, GestureAction.App, launcherApp("Gone").key),
                )
            }
        }
        compose.setContent {
            HomeRoute(
                AppRepository(failingSource(), settings, dispatcher = TestIo),
                settings,
                icons,
                onOpenSettings = {},
            )
        }
        // Maps is there and the gestures are read: the swipe up opens the search, so "▲ Search" goes.
        compose.assertWhenIdle { compose.onAllNodesWithContentDescription("Maps").fetchSemanticsNodes().isNotEmpty() }
        compose.assertWhenIdle { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isEmpty() }

        compose.onRoot().performTouchInput { doubleClick(Offset(width * 0.5f, height * 0.6f)) }
        // The fake can't start apps.
        compose.assertWhenIdle { ShadowToast.getTextOfLatestToast() == "Couldn't open Maps" }
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }

        assertEquals(
            "The app for this gesture is missing. Choose one: Settings → Gestures",
            ShadowToast.getTextOfLatestToast(),
        )
    }

    // Hiding "▲ Search" (#90)

    @Test
    fun `without the search button a swipe still opens the search`() {
        show(favorites = favorites, gestures = Gestures(searchButton = false))

        searchButton().assertDoesNotExist()
        compose.onRoot().captureRoboImage("HomeScreen_no_search_button.png")
        // The list of all apps hides ◄ Back too; Android's Back returns.
        tapRail("M")
        compose.onNodeWithContentDescription("Maps").assertIsDisplayed()
        backButton().assertDoesNotExist()
        searchButton().assertDoesNotExist()
        Espresso.pressBack()
        assertEquals(favorites.map { it.label }, appRowLabels())

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f) }
        searchField().assertIsFocused()
    }

    // One picture per test (#247): the list of all apps without the search button.
    @Test
    fun `screenshot the list of all apps without the search button`() {
        show(favorites = favorites, gestures = Gestures(searchButton = false))

        tapRail("M")
        compose.onNodeWithContentDescription("Maps").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_no_search_button_list.png")
    }

    @Test
    fun `with the search button hidden TalkBack can still open the search`() {
        show(favorites = favorites, gestures = Gestures(searchButton = false, doubleTap = GestureAction.Lock))

        val actions =
            compose
                .onNode(hasPaneTitle("Home screen"))
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
        assertEquals(listOf("Lock screen", "Search"), actions.map { it.label })
        compose.runOnIdle { actions.single { it.label == "Search" }.action() }

        searchField().assertIsFocused()
    }

    @Test
    fun `while no gesture opens the search the button stays`() {
        show(favorites = favorites, gestures = Gestures(searchButton = false, swipeUp = GestureAction.Nothing))

        searchButton().assertIsDisplayed()
        compose
            .onNode(hasPaneTitle("Home screen"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions))
    }

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private fun showRoute(source: AppSource = failingSource()): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        val repository = AppRepository(source, settings, dispatcher = TestIo)
        compose.setContent { HomeRoute(repository, settings, icons, onOpenSettings = {}) }
        compose.assertWhenIdle { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        openSearch()
        return settings
    }

    private fun showWeather(enabled: Boolean): AtomicInteger {
        val calls = AtomicInteger()
        val http =
            HttpGet {
                calls.incrementAndGet()
                """{"current":{"temperature_2m":4.4,"weather_code":3,"is_day":1}}"""
            }
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        val berlin = WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41)
        runBlocking {
            settings.updateWeather { it.copy(enabled = enabled, place = berlin, unit = TemperatureUnit.Celsius) }
        }
        val weather =
            WeatherRepository(
                settings.weather,
                OpenMeteoClient(http),
                WeatherCache(File(folder.root, "w.json")),
                { null },
                io = TestIo,
            )
        compose.setContent {
            HomeRoute(AppRepository(twoApps(), settings, dispatcher = TestIo), settings, icons, onOpenSettings = {
            }, weather = weather)
        }
        compose.assertWhenIdle {
            hasApp(
                "Maps",
            ) || compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty()
        }
        return calls
    }

    @Test
    fun `weather shows in the header and a tap refreshes it`() {
        val calls = showWeather(enabled = true)

        compose.assertWhenIdle {
            compose.onAllNodesWithContentDescription("Cloudy, 4 °C").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, calls.get())
        compose.onNodeWithContentDescription("Cloudy, 4 °C").performClick()
        compose.assertWhenIdle { calls.get() == 2 }
    }

    @Test
    fun `weather off shows nothing and sends nothing`() {
        val calls = showWeather(enabled = false)

        // The weather and its store run on the test's thread (#248): once idle, a fetch would have happened.
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Cloudy, 4 °C").assertDoesNotExist()
        assertEquals(0, calls.get())
    }

    // Accessibility (#15): everything that can be used has a name for TalkBack and a 48 dp touch target.

    private fun assertAccessible() = compose.assertAccessible(48 * compose.density.density)

    @Test
    fun `home is accessible in every view`() {
        show(favorites = favorites)
        assertAccessible()

        tapRail("M")
        assertAccessible()
        openSearch()
        searchField().performTextInput("ma")
        assertAccessible()
    }

    @Test
    fun `the app menu is accessible`() {
        show(favorites = favorites)

        openMenu("Firefox")

        assertAccessible()
    }

    @Test
    @Config(fontScale = 2f)
    fun `home is accessible at the largest font size`() {
        show(favorites = favorites)

        assertAccessible()
        compose.onRoot().captureRoboImage("HomeScreen_font_2x.png")
    }

    @Test
    @Config(qualifiers = "w320dp-h693dp-560dpi")
    fun `home fits a small screen with the largest display size`() {
        show(favorites = favorites)

        assertAccessible()
        searchButton().assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_display_zoom.png")
    }

    @Test
    fun `a tapped app opens out of its icon, Enter in the search without one`() {
        val source = twoApps()
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        compose.setContent {
            HomeRoute(AppRepository(source, settings, dispatcher = TestIo), settings, icons, onOpenSettings = {})
        }
        compose.assertWhenIdle { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        openSearch()

        compose.onNodeWithContentDescription("Signal").performClick()
        val (bounds, options) = source.bounds.single() to source.options.single()
        // The icon: 48 dp at 420 dpi, snapped to whole pixels per icon pixel.
        assertEquals(120 to 120, bounds!!.width() to bounds.height())
        assertTrue(options != null && !options.isEmpty)

        openSearch()
        searchField().performTextInput("map")
        searchField().performImeAction()
        assertEquals(null to null, source.bounds.last() to source.options.last())
    }

    @Test
    fun `failed launch shows a message`() {
        showRoute()

        compose.onNodeWithContentDescription("Maps").performClick()

        assertEquals("Couldn't open Maps", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `home shows the favorites in their order`() {
        show(favorites = favorites)

        assertEquals(favorites.map { it.label }, appRowLabels())
        searchButton().assertIsDisplayed()
    }

    @Test
    fun `swiping up on the list opens the search with all apps and Back returns to the favorites`() {
        show(favorites = favorites)

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f) }

        searchField().assertIsFocused()
        assertEquals(sampleApps.take(5).map { it.app.label }, appRowLabels().take(5))
        searchButton().assertDoesNotExist()
        Espresso.pressBack()
        assertEquals(favorites.map { it.label }, appRowLabels())
    }

    @Test
    fun `swiping up on the header opens the search too`() {
        show(favorites = favorites)

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.2f, endY = height * 0.05f) }

        searchField().assertIsFocused()
    }

    @Test
    fun `on the music controls, swipes down and up still pull the shade and open the search`() {
        val media = mutableListOf<MediaAction>()
        var hidden = 0
        var pulled = 0
        show(
            favorites = favorites,
            onSwipeDown = { pulled++ > -1 },
            nowPlaying = song,
            onMedia = { media += it },
            onHideMedia = { hidden++ },
        )
        val controls = compose.onNodeWithContentDescription("Chiptune Sunrise, The Pixels")

        controls.performTouchInput { swipeDown(startY = centerY, endY = centerY + 300f) }
        assertEquals(1, pulled)
        controls.performTouchInput { swipeUp(startY = centerY, endY = centerY - 300f) }

        searchField().assertIsFocused()
        assertEquals(emptyList<MediaAction>(), media)
        assertEquals(0, hidden)
    }

    @Test
    fun `a sideways swipe on the music controls only hides them and opens nothing`() {
        val media = mutableListOf<MediaAction>()
        var hidden = 0
        var pulled = 0
        show(
            favorites = favorites,
            onSwipeDown = { pulled++ > -1 },
            nowPlaying = song,
            onMedia = { media += it },
            onHideMedia = { hidden++ },
        )

        compose.onNodeWithContentDescription("Chiptune Sunrise, The Pixels").performTouchInput {
            // A little up on the way: the swipe is sideways all the same.
            swipe(Offset(right, centerY), Offset(right - 500f, centerY - 60f), durationMillis = 300)
        }

        assertEquals(1, hidden)
        assertEquals(emptyList<MediaAction>(), media)
        compose.onNodeWithContentDescription("Chiptune Sunrise, The Pixels").assertDoesNotExist()
        assertEquals(0, pulled)
        searchField().assertDoesNotExist()
        assertEquals(favorites.map { it.label }, appRowLabels())
    }

    @Test
    fun `swiping down pulls the notification shade`() {
        var pulled = 0
        show(favorites = favorites, onSwipeDown = { pulled++ > -1 })

        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.7f) }

        assertEquals(1, pulled)
        searchField().assertDoesNotExist()
    }

    @Test
    fun `without the shade a swipe down opens the search`() {
        show(favorites = favorites, onSwipeDown = { false })

        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.1f, endY = height * 0.4f) }

        searchField().assertIsFocused()
    }

    @Test
    fun `search ranks matches per keystroke and highlights them`() {
        showSearch()

        searchField().performTextInput("p")
        assertEquals(listOf("Proton Mail", "1Password"), appRowLabels())
        searchField().performTextInput("m")
        assertEquals(listOf("Proton Mail"), appRowLabels())
        searchField().performTextClearance()
        searchField().performTextInput("arz")
        assertEquals(listOf("Ärzte"), appRowLabels())
        searchField().performTextInput("xyz")
        compose.onNodeWithText("No apps found").assertIsDisplayed()
    }

    @Test
    fun `Enter launches the top match and returns to the favorites`() {
        val launched = mutableListOf<String>()
        show(favorites = favorites, onAppClick = { launched += it.label })
        openSearch()

        searchField().performTextInput("sp")
        searchField().performImeAction()

        assertEquals(listOf("Spotify"), launched)
        searchField().assertDoesNotExist()
        assertEquals(favorites.map { it.label }, appRowLabels())
    }

    @Test
    fun `a typo still finds the app, but Enter then searches the web (#273)`() {
        val searched = mutableListOf<String>()
        val launched = mutableListOf<String>()
        show(onAppClick = { launched += it.label }, onWebSearch = { searched += it })
        openSearch()

        searchField().performTextInput("spotfy")
        assertEquals(listOf("Spotify"), appRowLabels())
        searchField().performImeAction()

        assertEquals(emptyList(), launched)
        assertEquals(listOf("spotfy"), searched)
    }

    @Test
    fun `archived, suspended, paused-profile and new apps say so after the name, also to TalkBack (#270)`() {
        val apps =
            AppSorter(Locale.GERMANY).sort(
                listOf(
                    launcherApp("Cloudy").copy(state = AppState.Archived),
                    launcherApp("Timed").copy(state = AppState.Suspended),
                    launcherApp("Mail", work = true).copy(state = AppState.ProfilePaused),
                    launcherApp("Fresh").copy(newUntil = Instant.now().plus(Duration.ofDays(1))),
                    launcherApp("Old").copy(newUntil = Instant.now().minus(Duration.ofDays(1))),
                ),
            )
        show(apps = apps)
        openSearch()

        compose.onNodeWithContentDescription("Cloudy, Archived").assertExists()
        compose.onNodeWithContentDescription("Timed, Paused by the phone").assertExists()
        compose
            .onNodeWithContentDescription(
                "Mail",
                substring = true,
            ).assertContentDescriptionContains("Work apps off", substring = true)
        compose.onNodeWithContentDescription("Fresh, New").assertExists()
        compose.onNodeWithContentDescription("Old").assertExists()
    }

    @Test
    fun `Enter without a match does nothing`() {
        val launched = mutableListOf<String>()
        show(onAppClick = { launched += it.label })
        openSearch()

        searchField().performImeAction()
        searchField().performTextInput("xyz")
        searchField().performImeAction()

        assertEquals(emptyList(), launched)
    }

    @Test
    fun `the search offers the web below the results, and Enter without a matching app uses it`() {
        val searched = mutableListOf<String>()
        val launched = mutableListOf<String>()
        show(onAppClick = { launched += it.label }, onWebSearch = { searched += it })
        openSearch()
        // Without a query there is nothing to search for.
        compose.onNodeWithText("Search the web", substring = true).assertDoesNotExist()

        searchField().performTextInput("sp")
        compose.onNodeWithText("► Search the web for “sp”").assertExists()
        // Enter still opens the matching app.
        searchField().performImeAction()
        assertEquals(listOf("Spotify"), launched)

        openSearch()
        searchField().performTextInput("pixel art ")
        compose.onNodeWithText("No apps found").assertIsDisplayed()
        searchField().performImeAction()
        assertEquals(listOf("pixel art"), searched)
        searchField().assertDoesNotExist()

        openSearch()
        searchField().performTextInput("weather")
        compose.onNodeWithText("► Search the web for “weather”").performClick()
        assertEquals(listOf("pixel art", "weather"), searched)
        assertEquals(listOf("Spotify"), launched)
    }

    private class FakeContacts(
        var access: Boolean = true,
    ) : ContactSource {
        val opened = mutableListOf<String>()

        override fun hasAccess() = access

        override suspend fun search(
            query: String,
            limit: Int,
        ) = listOf(Contact(1, "anna", "Anna Berg"), Contact(2, "tom", "Tom")).filter {
            it.name.contains(query, ignoreCase = true)
        }

        override fun openIntent(contact: Contact) = Intent("open." + contact.name)
    }

    private fun showWithSources(
        gestures: Gestures = Gestures(searchContacts = true),
        contacts: FakeContacts = FakeContacts(),
        opened: MutableList<String> = mutableListOf(),
    ) {
        val tab = AppShortcut(launcherApp("Firefox"), "tab", "New tab")
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites, sampleApps),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = { opened += "pixelbuddy" },
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                moreResults = { query ->
                    moreSearchResults(
                        query,
                        SearchSources(
                            gestures = gestures,
                            apps = sampleApps.map { it.app },
                            loadShortcuts = { AppShortcuts.Available(listOf(tab)) },
                            openShortcut = { opened += "shortcut " + it.label },
                            contacts = contacts,
                            openIntent = { opened += it.action.orEmpty() },
                            onOpenSettings = { opened += "pixelbuddy" },
                            iconSize = 48.dp,
                            appIcon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                            shortcutIcon = {},
                        ),
                    )
                },
            )
        }
        openSearch()
    }

    // One picture per test (#247): settings pages in the search.
    @Test
    fun `screenshot settings pages in the search`() {
        showWithSources(opened = mutableListOf())

        searchField().performTextInput("wlan")
        compose.onNodeWithText("SETTINGS").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_search_settings.png")
    }

    @Test
    fun `the search finds shortcuts, contacts and settings pages under their headings`() {
        val opened = mutableListOf<String>()
        showWithSources(opened = opened)

        searchField().performTextInput("new t")
        compose.onNodeWithText("SHORTCUTS").assertIsDisplayed()
        compose.onNodeWithContentDescription("New tab, Firefox").assertIsDisplayed()

        searchField().performTextClearance()
        searchField().performTextInput("ann")
        // Waits for the contacts' heading: the search asks for contacts after a 150 ms pause in typing, which neither
        // Compose's idle sync nor advancing the test's clock got past here (tried, #248).
        compose.waitUntil { compose.onAllNodesWithText("CONTACTS").fetchSemanticsNodes().isNotEmpty() }
        compose.onRoot().captureRoboImage("HomeScreen_search_contacts.png")
        compose.onNodeWithContentDescription("Anna Berg").performClick()
        assertEquals(listOf("open.Anna Berg"), opened)
        // Opening one closes the search.
        searchField().assertDoesNotExist()

        openSearch()
        searchField().performTextInput("wlan")
        compose.onNodeWithText("SETTINGS").assertIsDisplayed()
        // No app matches: Enter opens the first other result.
        searchField().performImeAction()
        assertEquals(listOf("open.Anna Berg", Settings.ACTION_WIFI_SETTINGS), opened)

        openSearch()
        searchField().performTextInput("pixelbuddy")
        compose.onNodeWithContentDescription("PixelBuddy settings").performClick()
        assertEquals("pixelbuddy", opened.last())

        // Also by what is in them, such as the cartridges (#102).
        openSearch()
        searchField().performTextInput("cartridge")
        compose.onNodeWithContentDescription("PixelBuddy settings").performClick()
        assertEquals(listOf("pixelbuddy", "pixelbuddy"), opened.takeLast(2))
    }

    @Test
    fun `turned off or without access, the search leaves them out`() {
        showWithSources(
            gestures = Gestures(searchShortcuts = false, searchSettings = false, searchContacts = true),
            contacts = FakeContacts(access = false),
        )

        searchField().performTextInput("new t")
        compose.onNodeWithText("SHORTCUTS").assertDoesNotExist()
        searchField().performTextClearance()
        searchField().performTextInput("ann")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("CONTACTS").assertDoesNotExist()
        searchField().performTextClearance()
        searchField().performTextInput("wlan")
        compose.onNodeWithText("SETTINGS").assertDoesNotExist()
        compose.onNodeWithText("No apps found").assertIsDisplayed()
    }

    @Test
    fun `without web search the search offers only apps`() {
        showSearch()
        searchField().performTextInput("xyz")
        compose.onNodeWithText("Search the web", substring = true).assertDoesNotExist()
    }

    @Test
    fun `an inactive search takes no focus and loads nothing until it opens`() {
        var active by mutableStateOf(false)
        var loads = 0
        compose.setContent {
            SearchPanel(
                apps = sampleApps,
                onLaunch = {},
                entry = { _, app, _, _ -> BasicText(app.label) },
                moreResults = {
                    loads++
                    emptyList()
                },
                active = active,
            )
        }

        searchField().assertIsNotFocused()
        assertEquals(0, loads)
        active = true

        searchField().assertIsFocused()
        assertTrue(loads > 0)
    }

    @Test
    fun `tapping a result launches it`() {
        val launched = mutableListOf<String>()
        show(onAppClick = { launched += it.label })
        openSearch()

        searchField().performTextInput("tel")
        compose.onNodeWithContentDescription("Telefon").performClick()

        assertEquals(listOf("Telefon"), launched)
    }

    // The most used apps while nothing is typed.

    private val mostUsed =
        listOf(launcherApp("Spotify"), launcherApp("Signal"), launcherApp("Teams", work = true), launcherApp("Maps"))

    @Test
    fun `without a query the search shows the most used apps under their heading, not every app`() {
        val launched = mutableListOf<String>()
        val proton = sampleApps.filter { it.app.label == "Proton Mail" }
        show(
            apps = sampleApps - proton.toSet(),
            hidden = proton,
            favorites = favorites,
            mostUsed = mostUsed,
            onAppClick = { launched += it.label },
        )
        openSearch()

        compose.onNodeWithText("MOST USED").assertIsDisplayed()
        assertEquals(listOf("Spotify", "Signal", "Teams", "Maps"), appRowLabels())
        // Nothing typed: no top result, Enter opens nothing.
        searchField().performImeAction()
        assertEquals(emptyList(), launched)

        // Typing looks through every app as before, a hidden one too.
        searchField().performTextInput("p")
        assertEquals(listOf("Proton Mail", "1Password"), appRowLabels())
        compose.onNodeWithText("MOST USED").assertDoesNotExist()
        searchField().performTextClearance()
        assertEquals(listOf("Spotify", "Signal", "Teams", "Maps"), appRowLabels())

        // A row is like any other: its menu, and a tap opens the app and ends the search.
        openMenu("Signal")
        compose.onNode(hasPaneTitle("Signal")).assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithContentDescription("Spotify").performClick()
        assertEquals(listOf("Spotify"), launched)
        searchField().assertDoesNotExist()
    }

    @Test
    fun `with nothing counted yet the search says where they will show, without every app`() {
        show(favorites = favorites, mostUsed = emptyList())
        openSearch()

        compose.onNodeWithText("MOST USED").assertIsDisplayed()
        compose.onNodeWithText("Apps you open often show up here.").assertIsDisplayed()
        assertEquals(emptyList(), appRowLabels())
        compose.onRoot().captureRoboImage("HomeScreen_search_most_used_empty.png")
    }

    @Test
    fun `no hint while the apps are still loading`() {
        compose.setContent {
            SearchPanel(apps = emptyList(), onLaunch = {}, entry = {
                _,
                app,
                _,
                _,
                ->
                BasicText(app.label)
            }, mostUsed = emptyList())
        }

        compose.onNodeWithText("MOST USED").assertIsDisplayed()
        compose.onNodeWithText("Apps you open often show up here.").assertDoesNotExist()
    }

    @Test
    fun `the most used apps are accessible`() {
        show(favorites = favorites, mostUsed = mostUsed)
        openSearch()

        compose.onNodeWithText("MOST USED").assert(isHeading())
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot most used apps`() {
        show(favorites = favorites, mostUsed = mostUsed, notifications = listOf(notification("Signal", "Ada")))
        openSearch()

        compose.onNodeWithContentDescription("Signal, 1 notification").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_search_most_used.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot most used apps German`() {
        show(favorites = favorites, mostUsed = mostUsed)
        compose.onNodeWithText("▲ SUCHEN").performClick()

        compose.onNodeWithText("MEIST GENUTZT").assertIsDisplayed()
        compose.onNodeWithContentDescription("Teams, Arbeitsprofil").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_search_most_used_de.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `the German hint fits`() {
        show(favorites = favorites, mostUsed = emptyList())
        compose.onNodeWithText("▲ SUCHEN").performClick()

        compose.onNodeWithText("Apps, die du oft öffnest, erscheinen hier.").assertIsDisplayed()
    }

    private val allLabels get() = sampleApps.map { it.app.label }

    private fun railState(letter: String) =
        compose
            .onNodeWithContentDescription("Alphabet")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, letter))

    private fun backButton() = compose.onNodeWithText("◄ BACK")

    /** The rows on screen are a run of [all] in its order; the list may be longer than the screen. */
    private fun assertInOrder(
        all: List<String>,
        shown: List<String>,
    ) {
        assertTrue(shown.size >= 5, "only $shown on screen")
        val start = all.indexOf(shown.first())
        assertEquals(all.subList(start, start + shown.size), shown)
    }

    @Test
    fun `a rail letter shows every app at that letter until Back or a tap elsewhere`() {
        show(favorites = favorites)

        tapRail("S")

        assertInOrder(allLabels, appRowLabels())
        compose.onNode(hasText("S") and isHeading()).assertIsDisplayed()
        railState("S")
        backButton().performClick()
        assertEquals(favorites.map { it.label }, appRowLabels())
        backButton().assertDoesNotExist()

        tapRail("S")
        compose.onRoot().performTouchInput { click(Offset(width / 2f, height * 0.15f)) }
        assertEquals(favorites.map { it.label }, appRowLabels())
    }

    @Test
    fun `swipes in the list of all apps scroll it and never open the search`() {
        show(favorites = favorites)
        tapRail("A")

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.2f) }
        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.8f) }

        searchField().assertDoesNotExist()
        // Still the list of all apps.
        backButton().assertIsDisplayed()
        compose.onNode(hasText("A") and isHeading()).assertExists()
    }

    @Test
    fun `letters without apps select the nearest letter`() {
        show()

        // No app starts with R; S is the nearest letter with apps.
        tapRail("R")

        railState("S")
        compose.onNode(hasText("S") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun `dragging along the rail follows the finger and lifting keeps the letter`() {
        show(favorites = favorites)

        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            down(Offset(centerX, railY("A")))
            moveTo(Offset(centerX, railY("F")))
        }
        railState("F")
        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            moveTo(Offset(centerX, railY("T")))
            up()
        }

        railState("T")
        assertInOrder(allLabels, appRowLabels())
    }

    @Test
    fun `Back and Home return to the favorites`() {
        show(favorites = favorites)

        tapRail("M")
        assertInOrder(allLabels, appRowLabels())
        Espresso.pressBack()
        assertEquals(favorites.map { it.label }, appRowLabels())

        tapRail("S")
        resetKey++
        compose.waitForIdle()
        assertEquals(favorites.map { it.label }, appRowLabels())
    }

    @Test
    fun `after Home the rail's letter still follows the list of all apps (#149)`() {
        show(withHeader = true, favorites = favorites)
        tapRail("S")
        railState("S")
        resetKey++
        compose.waitForIdle()

        tapRail("A")
        railState("A")
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.2f) }
        compose.waitForIdle()

        // The list moved on from A, and so did the rail, to a section on screen.
        val rail = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode()
        val letter = rail.config[SemanticsProperties.StateDescription]
        assertTrue(letter != "A", "the rail stayed on A")
        compose.onNode(hasText(letter) and isHeading()).assertExists()
    }

    @Test
    fun `the rail has an accessibility action per letter with apps`() {
        show(favorites = favorites)
        val rail = compose.onNodeWithContentDescription("Alphabet")
        val custom = rail.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        val actions = custom.map { it.label }

        assertEquals(
            listOf(
                "Favorites",
                "Apps with A",
                "Apps with F",
                "Apps with M",
                "Apps with P",
                "Apps with S",
                "Apps with T",
                "Apps with #",
            ),
            actions,
        )
        compose.runOnIdle { custom.first { it.label == "Apps with P" }.action() }
        compose.onNode(hasText("P") and isHeading()).assertIsDisplayed()
        railState("P")
    }

    // The rail at the screen edge (#84)

    @Test
    fun `the rail answers a tap at the very screen edge`() {
        show(favorites = favorites)
        val s = edgeOf("S")

        compose.onRoot().performTouchInput { click(s) }

        railState("S")
        compose.onNode(hasText("S") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun `a drag that starts at the screen edge scrubs the rail`() {
        show(favorites = favorites)
        val a = edgeOf("A")
        val cell = edgeOf("B").y - a.y

        compose.onRoot().performTouchInput {
            down(a)
            repeat(5) { moveBy(Offset(0f, cell)) }
        }
        railState("F")
        compose.onRoot().performTouchInput { up() }

        railState("F")
        compose.onNode(hasText("F") and isHeading()).assertIsDisplayed()
        searchField().assertDoesNotExist()
    }

    @Test
    fun `a sideways swipe from the screen edge is left to Back and selects nothing`() {
        show(favorites = favorites)
        val m = edgeOf("M")

        compose.onRoot().performTouchInput { down(m) }
        // Not on down: a swipe in from the edge is the system's Back, which mustn't flash the list of all apps.
        railState("Favorites")
        compose.onRoot().performTouchInput {
            repeat(3) { moveBy(Offset(-40f, 0f)) }
            up()
        }

        railState("Favorites")
        backButton().assertDoesNotExist()
        searchField().assertDoesNotExist()
        assertEquals(favorites.map { it.label }, appRowLabels())
    }

    @Test
    fun `a touch at the screen edge the system takes over selects nothing`() {
        show(favorites = favorites)
        val m = edgeOf("M")

        compose.onRoot().performTouchInput {
            down(m)
            cancel()
        }

        railState("Favorites")
        backButton().assertDoesNotExist()
    }

    @Test
    fun `with gesture navigation the letters reach half into the back strip and the edge still works`() {
        show(favorites = favorites)
        val density = compose.density.density
        dispatchInsets(WindowInsetsCompat.Type.systemGestures(), Insets.of(0, 0, (30 * density).roundToInt(), 0))

        // The letters' centres on the inner edge of the 30 dp strip, 10 dp from the screen edge (#112); before, they
        // kept 4 dp left of the strip.
        val rail = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot
        val width =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .size.width
        assertEquals(width - 10 * density, rail.right, 1f)
        assertEquals(width - 30 * density, rail.center.x, 1f)
        val s = edgeOf("S")
        compose.onRoot().performTouchInput { click(s) }

        railState("S")
    }

    @Test
    fun `on the letters' half in the back strip a touch waits as beside them, on the other half it selects at once`() {
        show(favorites = favorites)
        val density = compose.density.density
        dispatchInsets(WindowInsetsCompat.Type.systemGestures(), Insets.of(0, 0, (30 * density).roundToInt(), 0))
        val rail = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot

        fun at(
            key: String,
            x: Float = rail.right - 5 * density,
        ) = Offset(x, rail.top + (Rail.KEYS.indexOf(key) + 0.5f) * rail.height / Rail.KEYS.size)

        // On M's outer half, in the strip: not on down, and a sideways swipe from there is Back (#84, #112).
        compose.onRoot().performTouchInput { down(at("M")) }
        railState("Favorites")
        compose.onRoot().performTouchInput {
            repeat(3) { moveBy(Offset(-40f, 0f)) }
            up()
        }
        railState("Favorites")
        backButton().assertDoesNotExist()

        // Up or down first, it scrubs; a tap selects.
        val cell = at("B").y - at("A").y
        compose.onRoot().performTouchInput {
            down(at("A"))
            repeat(5) { moveBy(Offset(0f, cell)) }
        }
        railState("F")
        compose.onRoot().performTouchInput { up() }
        compose.onNode(hasText("F") and isHeading()).assertIsDisplayed()
        compose.onRoot().performTouchInput { click(at("S")) }
        railState("S")

        // On the letters' inner half, out of the strip, a touch selects on down, as always.
        backButton().performClick()
        compose.onRoot().performTouchInput { down(at("M", x = rail.left + 5 * density)) }
        railState("M")
        compose.onRoot().performTouchInput { up() }
    }

    @Test
    fun `with the navigation bar at the side the letters keep by it, and a touch on them selects at once`() {
        show(favorites = favorites)
        val density = compose.density.density
        // 3-button navigation in landscape: the bar on the right is the system's gesture strip too, and home already
        // keeps off it. No Back strip is over home.
        val bar = Insets.of(0, 0, (48 * density).roundToInt(), 0)
        dispatchInsets(WindowInsetsCompat.Type.navigationBars(), bar, WindowInsetsCompat.Type.systemGestures() to bar)

        // Their centres 30 dp from the bar, as from the screen edge; not 48 dp off it, as if a Back strip lay over home
        // (#112).
        val rail = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot
        val width =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .size.width
        assertEquals(width - (48 + 10) * density, rail.right, 1f)
        assertEquals(width - (48 + 30) * density, rail.center.x, 1f)
        // On the letters' outer half too, a touch selects on down: there is no Back to leave the touch to.
        val m =
            Offset(
                rail.right - 5 * density,
                rail.top + (Rail.KEYS.indexOf("M") + 0.5f) * rail.height / Rail.KEYS.size,
            )
        compose.onRoot().performTouchInput { down(m) }
        railState("M")
        compose.onRoot().performTouchInput { up() }
    }

    // The letters in a block low by the edge, like Niagara's

    private fun railBounds() = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot

    /** What TalkBack offers on the rail. */
    private fun railActions() =
        compose
            .onNodeWithContentDescription("Alphabet")
            .fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
            .map { it.label }

    private fun screenHeight() =
        compose
            .onRoot()
            .fetchSemanticsNode()
            .size.height

    /** The speech bubble beside the rail while it is dragged: [key] in it. */
    private fun bubble(key: String) = compose.onNode(hasText(key) and !isHeading()).fetchSemanticsNode().boundsInRoot

    /**
     * How tall F's capital shows on the rail, in px: 8 of the font's 11 pixels, so 8 px per font pixel. Without an app
     * with E or G, F's neighbours are faded: around it, only F is in the text colour. Its shadow is dark.
     */
    private fun railCapPx(): Int {
        val rail = railBounds()
        val pitch = rail.height / Rail.KEYS.size
        val centre = rail.top + (Rail.KEYS.indexOf("F") + 0.5f) * pitch
        val image = compose.onRoot().captureToImage().toPixelMap()
        val columns = rail.left.toInt() until rail.right.toInt()
        val rows =
            ((centre - 2.5f * pitch).toInt()..(centre + 2.5f * pitch).toInt()).filter { y ->
                columns.any { x -> image[x, y].let { it.red > 0.85f && it.green > 0.85f && it.blue > 0.85f } }
            }
        return rows.last() - rows.first() + 1
    }

    @Test
    fun `the letters sit close together low by the edge, in the thumb's reach and above the search`() {
        show(favorites = favorites)
        val density = compose.density.density
        val rail = railBounds()
        val search = searchButton().fetchSemanticsNode().boundsInRoot
        val width =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .size.width

        // 20 sp on the S24 are 55 px (5 px per font pixel): the entries sit that far apart, not spread over the height.
        assertEquals(28 * 55f, rail.height, 1f)
        // ★ starts below a quarter of the height; # ends 64 dp above home's bottom, clearly above ▲ Search.
        assertTrue(rail.top > screenHeight() * 0.25f, "★ at ${rail.top}")
        assertEquals(screenHeight() - 64 * density, rail.bottom, 1f)
        assertTrue(rail.bottom < search.top - 8 * density, "# ends at ${rail.bottom}, the search at ${search.top}")
        // Their centres 30 dp from the edge.
        assertEquals(width - 30 * density, rail.center.x, 1f)
    }

    @Test
    fun `above and below the letters the rail takes no touches, they are home's`() {
        var settings = 0
        show(favorites = favorites, onOpenSettings = { settings++ })
        val density = compose.density.density
        val rail = railBounds()
        val above = Offset(rail.center.x, rail.top - 40 * density)
        val below = Offset(rail.center.x, rail.bottom + 16 * density)

        compose.onRoot().performTouchInput { click(above) }
        compose.onRoot().performTouchInput { click(below) }
        railState("Favorites")
        backButton().assertDoesNotExist()
        // A long press there is one on home's empty space.
        compose.onRoot().performTouchInput { longClick(above) }
        assertEquals(1, settings)
    }

    @Test
    fun `a drag that leaves the letters above or below stays on the first or last entry`() {
        show(favorites = favorites)
        val density = compose.density.density
        val rail = railBounds()
        val pitch = rail.height / Rail.KEYS.size

        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            down(Offset(centerX, railY("M")))
            moveTo(Offset(centerX, -120 * density))
        }
        railState("Favorites")
        // The bubble stays by ★, not up by the finger over the favorites.
        assertEquals(rail.top + pitch / 2, bubble("★").center.y, 2f)
        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            moveTo(Offset(centerX, railY("F")))
        }
        railState("F")
        assertEquals(rail.top + (Rail.KEYS.indexOf("F") + 0.5f) * pitch, bubble("F").center.y, 2f)
        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            moveTo(Offset(centerX, height + 40 * density))
        }
        assertEquals(rail.bottom - pitch / 2, bubble("#").center.y, 2f)
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { up() }

        railState("#")
        compose.onNode(hasText("#") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun `with animations turned off the bubble shows by the letters, which neither grow nor bend`() {
        Settings.Global.putFloat(
            compose.activity.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f,
        )
        show(favorites = favorites)
        val density = compose.density.density
        val rail = railBounds()

        compose.onNodeWithContentDescription("Alphabet").performTouchInput { down(Offset(centerX, railY("M"))) }

        // 64 dp wide, 12 dp and half a letter (55 px) left of the letters' column: not as far as where grown letters
        // would be.
        val bubble = bubble("M")
        assertEquals(rail.left - (12 + 32) * density - 55 / 2f, bubble.center.x, 2f)
        assertEquals(rail.top + (Rail.KEYS.indexOf("M") + 0.5f) * rail.height / Rail.KEYS.size, bubble.center.y, 2f)
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { up() }
    }

    @Test
    fun `below the clock each rail size shows letters of a size of its own`() {
        show(withHeader = true, favorites = favorites)
        val density = compose.density.density

        val caps =
            RailSize.entries.map { size ->
                railSp = size.sp
                compose.waitForIdle()
                railCapPx()
            }

        // 3, 5, 6 and 7 px per font pixel. Large and Extra large don't fit 64 dp above the end: instead of shrinking to
        // the same size, their entries move closer, and Extra large also moves down beside ▲ Search.
        assertEquals(listOf(3, 5, 6, 7).map { it * 8 }, caps)
        val rail = railBounds()
        val clock = compose.onNodeWithContentDescription("21:45").fetchSemanticsNode().boundsInRoot
        assertTrue(rail.top > clock.bottom, "★ at ${rail.top}, the clock ends at ${clock.bottom}")
        assertTrue(rail.bottom <= screenHeight() - 8 * density + 1, "# ends at ${rail.bottom}")
        compose.onRoot().captureRoboImage("HomeScreen_rail_extra_large_clock.png")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-420dpi")
    fun `held sideways the letters keep a readable size and move closer together`() {
        show(withHeader = true, favorites = favorites)
        val density = compose.density.density
        val rail = railBounds()
        val clock = compose.onNodeWithContentDescription("21:45").fetchSemanticsNode().boundsInRoot

        // At least 12 sp, the old rail's size: 3 px per font pixel. The 28 entries fit between the clock and the end.
        assertTrue(railCapPx() >= 3 * 8, "capitals ${railCapPx()} px tall")
        assertTrue(rail.top > clock.bottom, "★ at ${rail.top}, the clock ends at ${clock.bottom}")
        assertTrue(rail.bottom <= screenHeight() - 8 * density + 1, "# ends at ${rail.bottom}")
        tapRail("S")
        railState("S")
    }

    @Test
    @Config(qualifiers = "w320dp-h693dp-560dpi")
    fun `the largest letters fit a small screen with the largest display size, lower, closer together and smaller`() {
        show(withHeader = true, favorites = favorites, railLetterSp = RailSize.ExtraLarge.sp)
        val density = compose.density.density
        val rail = railBounds()
        val clock = compose.onNodeWithContentDescription("21:45").fetchSemanticsNode().boundsInRoot
        val search = searchButton().fetchSemanticsNode().boundsInRoot

        // 30 sp would be 110 px (10 px per font pixel), 3080 px for the 28 entries: the block moves down beside
        // ▲ Search, in a column of its own, its entries closer and its letters smaller.
        assertTrue(rail.height < 28 * 110, "${rail.height}")
        assertTrue(railCapPx() < 10 * 8, "capitals ${railCapPx()} px tall")
        assertTrue(rail.top > clock.bottom, "★ at ${rail.top}, the clock ends at ${clock.bottom}")
        assertTrue(rail.bottom <= screenHeight() - 8 * density + 1, "# ends at ${rail.bottom}")
        assertTrue(search.right <= rail.left + 4 * density + 1, "the search ends at ${search.right}")
        tapRail("S")
        railState("S")
        compose.onRoot().captureRoboImage("HomeScreen_rail_extra_large_small_screen.png")
    }

    @Test
    fun `with only letters with apps the others are left out, and the block is shorter and as low as before`() {
        show(favorites = favorites, railOnlyLettersWithApps = true)
        val density = compose.density.density
        val shown = listOf(Rail.FAVORITES, "A", "F", "M", "P", "S", "T", "#")
        val rail = railBounds()

        assertEquals(shown.size * 55f, rail.height, 1f)
        assertEquals(screenHeight() - 64 * density, rail.bottom, 1f)
        // TalkBack offers the same letters as without the option.
        assertEquals(listOf("Favorites") + shown.drop(1).map { "Apps with $it" }, railActions())
        compose.onRoot().captureRoboImage("HomeScreen_rail_letters_with_apps.png")

        // Each entry is where it shows: M is the fourth.
        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            click(Offset(centerX, (shown.indexOf("M") + 0.5f) * height / shown.size))
        }
        railState("M")
        compose.onNode(hasText("M") and isHeading()).assertIsDisplayed()
    }

    @Test
    fun `with only letters with apps the rail follows apps that come and go`() {
        var apps by mutableStateOf(sampleApps)
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites, apps),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                rail = RailOptions(onlyLettersWithApps = true),
            )
        }
        // S is the sixth of ★, A, F, M, P, S, T and #.
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { click(Offset(centerX, height * 5.5f / 8)) }
        railState("S")
        assertEquals(8, railActions().size)

        // An app with B comes, 1Password goes: B shows, # doesn't; S stays selected.
        apps =
            AppSorter(
                Locale.GERMANY,
            ).sort(sampleApps.map { it.app }.filter { it.label != "1Password" } + launcherApp("Bahn"))
        compose.waitForIdle()

        assertEquals(listOf("Favorites") + "ABFMPST".map { "Apps with $it" }, railActions())
        railState("S")
    }

    // The keyboard and home (#85)

    @Test
    fun `the keyboard doesn't squeeze home, only the search makes room for it`() {
        show(favorites = favorites)
        val rail = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot
        val button = searchButton().fetchSemanticsNode().boundsInRoot
        val keyboard = (300 * compose.density.density).roundToInt()

        // The search's keyboard still up as home comes back, or rising as home fades out.
        dispatchInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard))

        assertEquals(rail, compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot)
        assertEquals(button, searchButton().fetchSemanticsNode().boundsInRoot)
        openSearch()
        val list = compose.onNode(hasScrollToIndexAction()).fetchSemanticsNode().boundsInRoot
        val height =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .size.height
        assertTrue(list.bottom <= height - keyboard + 0.5f, "the list ends at ${list.bottom}, under the keyboard")
    }

    @Test
    fun `a swipe up held on the list only opens the search when the finger lifts`() {
        show(favorites = favorites)

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(10) { moveBy(Offset(0f, -40f)) }
        }
        compose.mainClock.advanceTimeBy(2_000)
        searchField().assertDoesNotExist()

        compose.onRoot().performTouchInput { up() }
        searchField().assertIsFocused()
    }

    /** Compose measures a popup against the visible part of the display, which Robolectric takes from its size. */
    @Test
    fun `a menu opened over the keyboard gets the whole height once the keyboard is gone`() {
        show(favorites = favorites)
        openSearch()
        val display = shadowOf(checkNotNull(composeView).display)
        val height = checkNotNull(composeView).height
        val keyboard = height * 3 / 5

        fun appInfo() = compose.onNodeWithText("App info", substring = true).fetchSemanticsNode()

        fun inFull() = appInfo().boundsInRoot.height == appInfo().size.height.toFloat()

        display.setHeight(height - keyboard)
        dispatchInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard))
        openMenu(appRowLabels().first())
        assertFalse(inFull(), "the keyboard leaves room for the whole menu, so this shows nothing")

        // The menu has the focus now, so the keyboard goes.
        display.setHeight(height)
        dispatchInsets(WindowInsetsCompat.Type.ime(), Insets.NONE)
        assertTrue(inFull(), "the menu still scrolls, as low as above the keyboard")
    }

    @Test
    fun `a held pull fades the search in under the finger, without the keyboard`() {
        show(favorites = favorites)
        searchButton().assertIsDisplayed()

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(10) { moveBy(Offset(0f, -40f)) }
        }
        compose.mainClock.advanceTimeBy(500)

        compose.onNodeWithText("▲ LET GO").assertExists()
        // Past the swipe distance the search shows through home as it fades out (#86): its list is there, Ärzte is
        // no favorite.
        assertEquals(1, iconsShown("Ärzte"))
        // But it isn't open yet: no field for TalkBack, no focus, no keyboard.
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        compose.onRoot().captureRoboImage("HomeScreen_pulling.png")
        compose.onRoot().performTouchInput { up() }
        searchField().assertIsFocused()
        compose.onNodeWithText("▲ LET GO").assertDoesNotExist()
    }

    @Test
    fun `nothing for the search loads while a pull only shows it, and a pull that goes back takes it away`() {
        var loads = 0
        show(
            favorites = favorites,
            moreResults = {
                loads++
                emptyList()
            },
        )

        // Past the swipe distance (168 px) the search shows a little, then goes again as the finger goes back.
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(6) { moveBy(Offset(0f, -40f)) }
        }
        compose.waitForIdle()
        assertEquals(1, iconsShown("Ärzte"))
        compose.onRoot().performTouchInput {
            moveBy(Offset(0f, 120f))
            up()
        }
        compose.waitForIdle()
        assertEquals(0, iconsShown("Ärzte"))
        searchField().assertDoesNotExist()
        assertEquals(0, loads)

        // A long pull: still nothing loaded while held, only once the search opens.
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(10) { moveBy(Offset(0f, -40f)) }
        }
        assertEquals(0, loads)
        compose.onRoot().performTouchInput { up() }
        searchField().assertIsFocused()
        assertTrue(loads > 0)
    }

    @Test
    fun `a short pull leaves home as it is, to the pixel, and letting go too`() {
        show(favorites = favorites)
        val button = searchButton().fetchSemanticsNode().boundsInRoot
        val before = screenPixels()

        // 120 px, short of the swipe distance (64 dp, 168 px), slowly: no flick (#87).
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(3) { moveBy(Offset(0f, -40f), delayMillis = 100) }
        }
        compose.waitForIdle()

        // Nothing moves or lights before the click, as before #352: no nudge, no glow along the bottom, still
        // "SEARCH", not "LET GO", nothing of the search under it. Home looks exactly as at rest.
        compose.onNodeWithText("▲ SEARCH").assertExists()
        assertEquals(0, iconsShown("Ärzte"))
        assertEquals(button, searchButton().fetchSemanticsNode().boundsInRoot)
        assertEquals(before, screenPixels())
        compose.onRoot().performTouchInput {
            advanceEventTime(300)
            up()
        }
        compose.waitForIdle()
        // Let go: nothing to spring back, home is as it was, to the pixel.
        searchField().assertDoesNotExist()
        assertEquals(button, searchButton().fetchSemanticsNode().boundsInRoot)
        assertEquals(before, screenPixels())
    }

    @Test
    fun `at the threshold home's nudge comes in over a short time, and back below it goes again`() {
        showWithHaptics()

        // A favorite, not the button: that rises past the threshold on its own too (#86).
        fun top() =
            compose
                .onNodeWithContentDescription("Signal")
                .fetchSemanticsNode()
                .boundsInRoot.top
        val rest = top()
        val nudge = 16 * compose.density.density

        fun lifted() = rest - top()

        compose.mainClock.autoAdvance = false
        // Just past the threshold (168 px once the finger got past the slop), slowly: the click, and the search
        // barely covers.
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            moveBy(Offset(0f, -150f), delayMillis = 100)
            moveBy(Offset(0f, -70f), delayMillis = 100)
        }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(1, clicks.size)
        // Not at once: it starts low and grows frame by frame (#352), all of it well within a fifth of a second.
        val frames =
            (0 until 15).map {
                compose.mainClock.advanceTimeByFrame()
                lifted()
            }
        assertTrue(frames.first() < nudge, "lifted by ${frames.first()} at first")
        assertEquals(frames.sorted(), frames)
        assertTrue(frames.any { it > 3f && it < nudge - 3f }, "never on the way: $frames")
        compose.mainClock.advanceTimeBy(SearchTransition.LEAD_MILLIS.toLong())
        val full = lifted()
        assertTrue(full in nudge - 1f..nudge + 1f, "lifted by $full")

        // Back below the threshold, still held: it settles back, not jumping, and home is at rest again.
        compose.onRoot().performTouchInput { moveBy(Offset(0f, 60f), delayMillis = 100) }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        assertTrue(lifted() in 1f..full - 1f, "lifted by ${lifted()} right after")
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(0f, lifted())
        compose.mainClock.autoAdvance = true
        compose.onRoot().performTouchInput {
            advanceEventTime(300)
            up()
        }
        compose.waitForIdle()
        searchField().assertDoesNotExist()
    }

    @Test
    fun `past the swipe distance home lifts with the finger, and back below it the search doesn't open`() {
        show(favorites = favorites)
        val button = searchButton().fetchSemanticsNode().boundsInRoot

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(6) { moveBy(Offset(0f, -40f)) }
        }
        compose.waitForIdle()
        // 240 px, less the touch slop: some way past the distance, the button half of that up (#86), on top of home's
        // nudge, 16 dp, and its first steps up with the wall (#352).
        val lifted = compose.onNodeWithText("▲ LET GO").fetchSemanticsNode().boundsInRoot
        assertTrue(button.top - lifted.top in 50f..80f, "lifted by ${button.top - lifted.top}")

        // Back below the distance, and letting go there, the finger at rest: nothing opens.
        compose.onRoot().performTouchInput {
            moveBy(Offset(0f, 100f), delayMillis = 100)
            advanceEventTime(300)
            up()
        }
        compose.waitForIdle()
        searchField().assertDoesNotExist()
        assertEquals(button, searchButton().fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun `with animations turned off a pull leaves home where it is, only the button rises`() {
        Settings.Global.putFloat(compose.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        show(favorites = favorites)
        val button = searchButton().fetchSemanticsNode().boundsInRoot
        val signal = compose.onNodeWithContentDescription("Signal").fetchSemanticsNode().boundsInRoot

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(6) { moveBy(Offset(0f, -40f)) }
        }
        compose.waitForIdle()
        // Only the button's own half of the pull past the distance (#86): no nudge, no lift with the wall (#352).
        val lifted = compose.onNodeWithText("▲ LET GO").fetchSemanticsNode().boundsInRoot
        assertTrue(button.top - lifted.top in 10f..36f, "lifted by ${button.top - lifted.top}")
        assertEquals(signal, compose.onNodeWithContentDescription("Signal").fetchSemanticsNode().boundsInRoot)
        compose.onRoot().performTouchInput { up() }
        searchField().assertIsFocused()
    }

    /** Holds a pull of [px] past the touch slop from low on home: the search rises that far, to see it (#352). */
    private fun holdPull(px: Float) {
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.9f))
            // The touch slop, 8 dp, comes off the pull.
            var moved = -8 * compose.density.density
            while (moved < px) {
                val step = minOf(30f, px - moved)
                moveBy(Offset(0f, -step))
                moved += step
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `screenshot a pull just past the threshold, nudged and glowing along the bottom`() {
        show(favorites = favorites)
        val rest = screenPixels()

        // Short of the threshold home looks as at rest (#352).
        holdPull(150f)
        assertEquals(rest, screenPixels())
        compose.onNodeWithText("▲ SEARCH").assertExists()

        // Then on just past it: the click, and home's lead comes in.
        compose.onRoot().performTouchInput { moveBy(Offset(0f, -45f)) }
        compose.waitForIdle()
        compose.onNodeWithText("▲ LET GO").assertExists()
        compose.onRoot().captureRoboImage("HomeScreen_search_pull_start.png")
    }

    @Test
    fun `screenshot the search rising in blocks in the retro look`() {
        show(favorites = favorites)

        // A third of the way: 168 px to the threshold, then 504 px for all of it.
        holdPull(336f)

        compose.onRoot().captureRoboImage("HomeScreen_search_pull_retro.png")
    }

    @Test
    fun `screenshot the search rising in blocks in the mixed look`() {
        show(favorites = favorites, look = PixelBuddyStyle(pixelFont = false))

        holdPull(336f)

        compose.onRoot().captureRoboImage("HomeScreen_search_pull_mixed.png")
    }

    @Test
    fun `screenshot the search rising as a curtain in the clean look`() {
        show(
            favorites = favorites,
            look = PixelBuddyStyle(pixelFont = false, dithering = false, smoothSymbols = true, roundCorners = true),
        )

        holdPull(336f)

        compose.onRoot().captureRoboImage("HomeScreen_search_pull_clean.png")
    }

    @Test
    fun `a tap right after a pull that went back reaches home, nothing of the search is left`() {
        val clicked = mutableListOf<String>()
        show(favorites = favorites, onAppClick = { clicked += it.label })

        // Past the distance and back, slowly, resting before the finger lifts: no flick (#87).
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(6) { moveBy(Offset(0f, -40f), delayMillis = 100) }
            moveBy(Offset(0f, 120f), delayMillis = 100)
            advanceEventTime(300)
            up()
        }
        compose.waitForIdle()
        assertEquals(0, iconsShown("Ärzte"))
        compose.onNodeWithContentDescription("Signal").performClick()

        assertEquals(listOf("Signal"), clicked)
        searchField().assertDoesNotExist()
    }

    @Test
    fun `while the search rises, home takes no taps`() {
        val clicked = mutableListOf<String>()
        show(favorites = favorites, onAppClick = { clicked += it.label })
        val signal =
            compose
                .onNodeWithContentDescription("Signal")
                .fetchSemanticsNode()
                .boundsInRoot.center

        compose.mainClock.autoAdvance = false
        searchButton().performClick()
        compose.mainClock.advanceTimeBy(100)
        // Signal fades out there, under the finger; the search below doesn't get the tap either.
        compose.onRoot().performTouchInput { click(signal) }
        compose.mainClock.autoAdvance = true

        searchField().assertIsFocused()
        assertEquals(emptyList(), clicked)
    }

    @Test
    fun `opening the search fades home out while the blocks rise and the search fades in`() {
        show(favorites = favorites)

        compose.mainClock.autoAdvance = false
        searchButton().performClick()
        compose.mainClock.advanceTimeBy(200)
        compose.onRoot().captureRoboImage("HomeScreen_opening_search.png")
        compose.mainClock.autoAdvance = true

        searchField().assertIsFocused()
        // Faded out, home is gone: only the search is there, for TalkBack too.
        searchButton().assertDoesNotExist()
    }

    @Test
    fun `the last started app shows above or below the favorites, unless it is one`() {
        var onTop by mutableStateOf(true)
        var last by mutableStateOf(launcherApp("Spotify"))
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites, sampleApps),
                onAppClick = { _, _ -> },
                onAppAction = { actions += it },
                onOpenSettings = {},
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                marks = AppMarks(lastApp = last, lastAppOnTop = onTop, lastAppOutline = OutlineRed),
            )
        }
        assertEquals(listOf("Spotify", "Signal", "Firefox", "Maps"), appRowLabels())
        compose.onNode(hasText("Spotify") and hasText("Last used", substring = true)).assertIsDisplayed()
        // TalkBack says the badge too (#154).
        compose.onNodeWithContentDescription("Spotify, Last used").assertIsDisplayed()
        assertEquals(OutlineRed, colourLeftOfIcon("Spotify, Last used"))
        compose.onRoot().captureRoboImage("HomeScreen_last_app.png")

        onTop = false
        compose.waitForIdle()
        assertEquals(listOf("Signal", "Firefox", "Maps", "Spotify"), appRowLabels())

        // It can become a favorite from its menu.
        openMenu("Spotify, Last used")
        compose.onNodeWithText("Add to favorites", substring = true).performClick()
        assertEquals(listOf<AppAction>(AppAction.AddFavorite(launcherApp("Spotify"))), actions)

        last = launcherApp("Maps")
        compose.waitForIdle()
        assertEquals(listOf("Signal", "Firefox", "Maps"), appRowLabels())
    }

    // The outline of the last started app (#93)

    private var outlineShape by mutableStateOf(LastAppOutlineShape.Rounded)

    private fun showLastApp(
        last: LauncherApp,
        outline: Color?,
        favoriteLabels: Boolean = true,
        notifications: List<AppNotification> = emptyList(),
    ) = compose.setContent {
        HomeScreen(
            home = HomeApps(favorites, sampleApps),
            onAppClick = { _, _ -> },
            onAppAction = {},
            onOpenSettings = {},
            icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
            favoriteLabels = favoriteLabels,
            notifications = notifications,
            marks = AppMarks(lastApp = last, lastAppOutline = outline, lastAppOutlineShape = outlineShape),
        )
    }

    /** The colour at [x], [y] from the top left corner of [label]'s icon, in px. */
    private fun colourAtIcon(
        label: String,
        x: Float,
        y: Float,
    ): Color {
        val row = compose.onNodeWithContentDescription(label).fetchSemanticsNode().boundsInRoot
        val icon = with(compose.density) { iconSidePx(48.dp.toPx(), IconPreset.Default.style) }
        val top = row.center.y - icon / 2f
        return compose
            .onRoot()
            .captureToImage()
            .toPixelMap()[(row.left + x).toInt(), (top + y).toInt()]
    }

    /**
     * The colour just left of the icon of the row TalkBack calls [description] (e.g. "Spotify, Last used" for the last
     * app, #154), in the middle of where the outline's left side is.
     */
    private fun colourLeftOfIcon(description: String): Color {
        val row = compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot
        val outside = with(compose.density) { 3.dp.toPx() }
        return compose
            .onRoot()
            .captureToImage()
            .toPixelMap()[(row.left - outside).toInt(), row.center.y.toInt()]
    }

    @Test
    fun `screenshot last used outline off`() {
        showLastApp(launcherApp("Spotify"), outline = null)

        compose.onNode(hasText("Spotify") and hasText("Last used", substring = true)).assertIsDisplayed()
        assertNotEquals(OutlineRed, colourLeftOfIcon("Spotify, Last used"))
        compose.onRoot().captureRoboImage("HomeScreen_last_app_no_outline.png")
    }

    @Test
    fun `a favorite started last gets the outline, without a row of its own`() {
        showLastApp(launcherApp("Firefox"), outline = OutlineRed)

        assertEquals(favorites.map { it.label }, appRowLabels())
        compose.onNodeWithText("Last used", substring = true).assertDoesNotExist()
        assertEquals(OutlineRed, colourLeftOfIcon("Firefox"))
        assertNotEquals(OutlineRed, colourLeftOfIcon("Signal"))
        compose.onRoot().captureRoboImage("HomeScreen_last_app_favorite.png")
    }

    @Test
    fun `the outline's corners are rounded like the icon, or square`() {
        // Its top left corner, a line in from the frame's outer corner (2 dp line, 2 dp gap).
        val corner = with(compose.density) { -3.dp.toPx() }
        showLastApp(launcherApp("Firefox"), outline = OutlineRed)

        // Rounded by default, around the plate's corners (#112): nothing in the outer corner, the frame further in.
        assertNotEquals(OutlineRed, colourAtIcon("Firefox", corner, corner))
        assertEquals(OutlineRed, colourLeftOfIcon("Firefox"))

        outlineShape = LastAppOutlineShape.Square
        compose.waitForIdle()
        assertEquals(OutlineRed, colourAtIcon("Firefox", corner, corner))
        compose.onRoot().captureRoboImage("HomeScreen_last_app_square.png")
    }

    @Test
    fun `the outline also marks a favorite shown as an icon only`() {
        showLastApp(launcherApp("Firefox"), outline = OutlineRed, favoriteLabels = false)

        compose.onNodeWithText("Firefox").assertDoesNotExist()
        assertEquals(OutlineRed, colourLeftOfIcon("Firefox"))
    }

    @Test
    fun `only the favorites and the last app's own row are outlined, not the search or the list of all apps`() {
        showLastApp(launcherApp("Firefox"), outline = OutlineRed)

        tapRail("F")
        assertNotEquals(OutlineRed, colourLeftOfIcon("Firefox"))
        backButton().performClick()
        openSearch()
        assertNotEquals(OutlineRed, colourLeftOfIcon("Firefox"))
    }

    // Long names (#114)

    private val longApps =
        AppSorter(Locale.GERMANY).sort(
            listOf(
                launcherApp("Proton Authenticator"),
                launcherApp("Microsoft Authenticator"),
                launcherApp("Bundesagentur für Arbeit Jobsuche"),
                launcherApp("Unternehmensportal Verwaltung", work = true),
                launcherApp("Signal"),
            ),
        )

    /** How the text [text] (the name or the marks after it, unmerged) is laid out. */
    private fun layoutOf(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(text), useUnmergedTree = true).performSemanticsAction(
            SemanticsActions.GetTextLayoutResult,
        ) { it(results) }
        return results.single()
    }

    /** [name] is on one line, in full or ending in "…", never cut in the middle of a word. */
    private fun assertNameFits(name: String) {
        val layout = layoutOf(name)
        assertEquals(1, layout.lineCount, name)
        if (layout.hasVisualOverflow) assertTrue(layout.isLineEllipsized(0), "$name is cut without …")
    }

    /** The [marks] after a name show in full, on screen, and end before [end]. */
    private fun assertMarksShown(
        marks: String,
        end: Dp,
    ) {
        compose.onNode(hasText(marks), useUnmergedTree = true).assertIsDisplayed()
        val layout = layoutOf(marks)
        assertFalse(layout.hasVisualOverflow, marks)
        val right = compose.onNode(hasText(marks), useUnmergedTree = true).getBoundsInRoot().right
        assertTrue(right <= end, "$marks end at $right, after $end")
    }

    @Test
    fun `long names end in an ellipsis before their marks, which always show`() {
        compose.setContent {
            HomeScreen(
                home =
                    HomeApps(
                        listOf(
                            launcherApp("Proton Authenticator"),
                            launcherApp("Unternehmensportal Verwaltung", work = true),
                        ),
                        longApps,
                    ),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                marks =
                    AppMarks(
                        lastApp = launcherApp("Bundesagentur für Arbeit Jobsuche"),
                        lastAppOutline = OutlineRed,
                    ),
            )
        }

        // Before, a name wrapped at its first space and only that line showed: "Proton", without the marks.
        assertTrue(layoutOf("Proton Authenticator").getLineEnd(0, visibleEnd = true) > "Proton ".length)
        listOf("Proton Authenticator", "Unternehmensportal Verwaltung", "Bundesagentur für Arbeit Jobsuche").forEach {
            assertNameFits(it)
        }
        assertTrue(layoutOf("Bundesagentur für Arbeit Jobsuche").isLineEllipsized(0))
        val rail = compose.onNodeWithContentDescription("Alphabet").getBoundsInRoot().left
        assertMarksShown("  Last used", end = rail)
        assertMarksShown("  Work", end = rail)
        compose.onRoot().captureRoboImage("HomeScreen_long_names.png")
    }

    @Test
    fun `while reordering the favorites a long name ends in an ellipsis too`() {
        val long = launcherApp("Bundesagentur für Arbeit Jobsuche")
        show(apps = longApps, favorites = listOf(long, launcherApp("Signal")))

        openMenu(long.label)
        compose.onNodeWithText("Reorder favorites", substring = true).performClick()

        assertNameFits(long.label)
        assertTrue(layoutOf(long.label).isLineEllipsized(0))
        compose.onNodeWithContentDescription("Move ${long.label}").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "+de")
    fun `long names in the German search keep their marks and details`() {
        show(
            apps = longApps.filterNot { it.app.label.startsWith("Unternehmensportal") },
            hidden = longApps.filter { it.app.label.startsWith("Unternehmensportal") },
            moreResults = { query ->
                if (query.isEmpty()) {
                    emptyList()
                } else {
                    listOf(
                        SearchHit(
                            key = "jobsuche/new",
                            kind = HitKind.Shortcut,
                            label = "Neue Bewerbung anlegen und senden",
                            detail = "Bundesagentur für Arbeit Jobsuche",
                            open = {},
                        ),
                    )
                }
            },
        )
        compose.onNodeWithText("▲ SUCHEN").performClick()
        searchField().performTextInput("un")

        // A hidden app of the work profile: both marks after its name (#114), also in German.
        compose
            .onNodeWithContentDescription(
                "Unternehmensportal Verwaltung, Arbeitsprofil, Ausgeblendet",
            ).assertIsDisplayed()
        assertNameFits("Unternehmensportal Verwaltung")
        assertTrue(layoutOf("Unternehmensportal Verwaltung").isLineEllipsized(0))
        // Within the search's 32 dp margin.
        assertMarksShown("  Arbeit  Ausgeblendet", end = compose.onRoot().getBoundsInRoot().right - 32.dp)
        // A shortcut: its long label ends in "…", the app after it stays. Both too long: each gets half and ends in
        // "…".
        assertNameFits("Neue Bewerbung anlegen und senden")
        assertTrue(layoutOf("Neue Bewerbung anlegen und senden").isLineEllipsized(0))
        compose.onNode(hasText("  Bundesagentur für Arbeit Jobsuche"), useUnmergedTree = true).assertIsDisplayed()
        assertTrue(layoutOf("  Bundesagentur für Arbeit Jobsuche").isLineEllipsized(0))
        compose.onRoot().captureRoboImage("HomeScreen_long_names_de.png")
    }

    @Test
    fun `a short name leaves the marks after it all the room it doesn't need`() {
        show(
            moreResults = { query ->
                if (query.isEmpty()) {
                    emptyList()
                } else {
                    listOf(
                        SearchHit(
                            key = "authenticator/scan",
                            kind = HitKind.Shortcut,
                            label = "Scan",
                            detail = "Microsoft Authenticator",
                            open = {},
                        ),
                    )
                }
            },
        )
        openSearch()
        searchField().performTextInput("sc")

        // Before, the app got half the row however short the label: "Scan  Microsoft Auth…" with room left (#114).
        assertFalse(layoutOf("Scan").hasVisualOverflow)
        assertMarksShown("  Microsoft Authenticator", end = compose.onRoot().getBoundsInRoot().right - 32.dp)
    }

    // The list of all apps by gesture (#117)

    @Test
    fun `a gesture opens the list of all apps at the top, and the search button stays`() {
        show(favorites = favorites, gestures = Gestures(swipeUp = GestureAction.AllApps, searchButton = false))
        // Another way to the apps, not the search: "▲ Search" stays (#90).
        searchButton().assertIsDisplayed()
        // The list was left further down before.
        tapRail("T")
        backButton().performClick()

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f) }

        searchField().assertDoesNotExist()
        backButton().assertIsDisplayed()
        assertEquals(allLabels.take(appRowLabels().size), appRowLabels())
        compose.onNode(hasText("A") and isHeading()).assertIsDisplayed()
        railState("A")
        searchButton().assertIsDisplayed()
        backButton().performClick()
        assertEquals(favorites.map { it.label }, appRowLabels())
    }

    @Test
    fun `a double tap can open the list of all apps too`() {
        show(favorites = favorites, gestures = Gestures(doubleTap = GestureAction.AllApps))

        compose.onRoot().performTouchInput { doubleClick(Offset(width / 2f, height * 0.8f)) }

        backButton().assertIsDisplayed()
        railState("A")
    }

    // Reaching the search by swiping up (#112)

    private val clicks = mutableListOf<HapticFeedbackType>()

    /** Home with a fake for the haptics that keeps what it was asked for. */
    private fun showWithHaptics(gestures: Gestures = Gestures()) {
        val haptics =
            object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                    clicks += hapticFeedbackType
                }
            }
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                HomeScreen(
                    home = HomeApps(favorites, sampleApps),
                    onAppClick = { _, _ -> },
                    onAppAction = {},
                    onOpenSettings = {},
                    gestures = gestures,
                    // The shade opens: a swipe down doesn't fall back to the search.
                    onOpenNotifications = { true },
                )
            }
        }
    }

    @Test
    fun `one click like a key press once letting go opens the search, once per pull`() {
        showWithHaptics()

        // 120 px is short of the swipe distance (64 dp, 168 px): no click yet.
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(3) { moveBy(Offset(0f, -40f)) }
        }
        compose.waitForIdle()
        assertEquals(emptyList(), clicks)
        compose.onRoot().performTouchInput { repeat(3) { moveBy(Offset(0f, -40f)) } }
        compose.waitForIdle()
        assertEquals(listOf(HapticFeedbackType.VirtualKey), clicks)
        // Back and forth across the distance, and further up: nothing more; letting go opens the search.
        compose.onRoot().performTouchInput {
            repeat(2) {
                moveBy(Offset(0f, 80f))
                moveBy(Offset(0f, -80f))
            }
            repeat(3) { moveBy(Offset(0f, -40f)) }
            up()
        }
        searchField().assertIsFocused()
        assertEquals(listOf(HapticFeedbackType.VirtualKey), clicks)

        // The next pull clicks again.
        Espresso.pressBack()
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(8) { moveBy(Offset(0f, -40f)) }
            up()
        }
        searchField().assertIsFocused()
        assertEquals(listOf(HapticFeedbackType.VirtualKey, HapticFeedbackType.VirtualKey), clicks)
    }

    @Test
    fun `a quick flick that opens the search before the swipe distance clicks once too`() {
        showWithHaptics()

        compose.onRoot().performTouchInput {
            val start = Offset(centerX, height * 0.12f)
            swipeWithVelocity(start, start - Offset(0f, 100f), endVelocity = 4000f)
        }

        searchField().assertIsFocused()
        assertEquals(listOf(HapticFeedbackType.VirtualKey), clicks)
    }

    @Test
    fun `a short pull and a swipe down don't click, a pull that went back clicked as it got there`() {
        showWithHaptics()

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.2f, endY = height * 0.2f - 60f) }
        compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.6f) }
        assertEquals(emptyList(), clicks)

        // Past the distance and back, slowly, resting before the finger lifts: no flick (#87).
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(6) { moveBy(Offset(0f, -40f), delayMillis = 100) }
            moveBy(Offset(0f, 120f), delayMillis = 100)
            advanceEventTime(300)
            up()
        }

        searchField().assertDoesNotExist()
        assertEquals(listOf(HapticFeedbackType.VirtualKey), clicks)
    }

    @Test
    fun `with the vibration off the search opens the same way, without a click`() {
        showWithHaptics(Gestures(searchVibration = false))

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(3) { moveBy(Offset(0f, -40f)) }
        }
        compose.waitForIdle()
        // Still nothing changes short of the distance.
        compose.onNodeWithText("▲ SEARCH").assertIsDisplayed()
        compose.onRoot().performTouchInput {
            repeat(6) { moveBy(Offset(0f, -40f)) }
            up()
        }
        searchField().assertIsFocused()
        Espresso.pressBack()
        compose.onRoot().performTouchInput {
            val start = Offset(centerX, height * 0.12f)
            swipeWithVelocity(start, start - Offset(0f, 100f), endVelocity = 4000f)
        }
        searchField().assertIsFocused()

        assertEquals(emptyList(), clicks)
    }

    @Test
    fun `a swipe up that doesn't open the search doesn't click`() {
        showWithHaptics(Gestures(swipeUp = GestureAction.Nothing))

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(8) { moveBy(Offset(0f, -40f)) }
            up()
        }

        searchField().assertDoesNotExist()
        assertEquals(emptyList(), clicks)
    }

    @Test
    fun `favorites are reordered by dragging their grip`() {
        show(favorites = favorites)

        openMenu("Signal")
        compose.onNodeWithText("Reorder favorites", substring = true).performClick()
        searchButton().assertDoesNotExist()
        compose.onRoot().captureRoboImage("HomeScreen_reorder.png")

        // Signal's grip, down past Firefox.
        compose.onNodeWithContentDescription("Move Signal").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 22f)) }
            up()
        }
        assertEquals(listOf<AppAction>(AppAction.MoveFavorite(launcherApp("Signal"), 1)), actions)

        compose.onNodeWithText("► DONE").performClick()
        searchButton().assertIsDisplayed()
        compose.onNodeWithContentDescription("Move Signal").assertDoesNotExist()
    }

    @Test
    fun `Back ends reordering and shows the favorites as before (#233)`() {
        show(favorites = favorites)
        openMenu("Signal")
        compose.onNodeWithText("Reorder favorites", substring = true).performClick()
        // The menu's window has gone, so Back goes to home's.
        compose.onNodeWithText("Reorder favorites", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Move Signal").assertIsDisplayed()

        Espresso.pressBack()

        searchButton().assertIsDisplayed()
        compose.onNodeWithContentDescription("Move Signal").assertDoesNotExist()
    }

    @Test
    fun `Back from the list while reordering returns to reordering, a second Back ends it (#233)`() {
        show(favorites = favorites)
        openMenu("Signal")
        compose.onNodeWithText("Reorder favorites", substring = true).performClick()
        tapRail("M")
        compose.onNodeWithContentDescription("Proton Mail").assertIsDisplayed()

        Espresso.pressBack()
        compose.onNodeWithContentDescription("Move Signal").assertIsDisplayed()
        Espresso.pressBack()

        searchButton().assertIsDisplayed()
        compose.onNodeWithContentDescription("Move Signal").assertDoesNotExist()
    }

    @Test
    fun `the list of all apps stays where it was scrolled to across a rotation (#233)`() {
        val restoration = StateRestorationTester(compose)
        show(apps = manyApps, setContent = restoration::setContent)
        tapRail("W")
        compose.onNodeWithContentDescription("W app a").assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithContentDescription("W app a").assertIsDisplayed()
        compose.onNodeWithContentDescription("A app a").assertDoesNotExist()
    }

    @Test
    fun `a menu open in the list closes on a rotation, and the sky answers taps again (#233)`() {
        var days = 0
        val restoration = StateRestorationTester(compose)
        show(apps = manyApps, onSkyTap = { days++ }, setContent = restoration::setContent)
        tapRail("W")
        openMenu("W app c")
        compose.onNodeWithText("App info", substring = true).assertIsDisplayed()

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("App info", substring = true).assertDoesNotExist()
        Espresso.pressBack()
        searchButton().assertIsDisplayed()
        val size = compose.onRoot().fetchSemanticsNode().size
        compose.onRoot().performTouchInput { click(Offset(size.width * 0.77f, size.height * 0.12f)) }

        assertEquals(1, days)
    }

    @Test
    fun `TalkBack moves a favorite with the grip's actions`() {
        show(favorites = favorites)
        openMenu("Firefox")
        compose.onNodeWithText("Reorder favorites", substring = true).performClick()

        val grip = compose.onNodeWithContentDescription("Move Firefox")

        fun perform(label: String) =
            compose.runOnIdle {
                grip
                    .fetchSemanticsNode()
                    .config[SemanticsActions.CustomActions]
                    .first { it.label == label }
                    .action()
            }
        perform("Move up")
        perform("Move down")

        assertEquals(
            listOf<AppAction>(
                AppAction.MoveFavorite(launcherApp("Firefox"), -1),
                AppAction.MoveFavorite(launcherApp("Firefox"), 1),
            ),
            actions,
        )
        // The first one can't move up.
        compose
            .onNodeWithContentDescription("Move Signal")
            .assert(
                SemanticsMatcher("only down") { node ->
                    node.config[SemanticsActions.CustomActions].map { it.label } == listOf("Move down")
                },
            )
    }

    @Test
    fun `moving an entry keeps the others in order`() {
        val list = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "a", "c", "d"), list.moved(0, 1))
        assertEquals(listOf("a", "b", "d", "c"), list.moved(3, -1))
        assertEquals(list, list.moved(0, -1))
        assertEquals(list, list.moved(3, 1))
        assertEquals(list, list.moved(9, 1))
    }

    @Test
    fun `scrolling down a long list of favorites doesn't open the search on the way`() {
        val many = (0 until 40).map { launcherApp("App " + ('A' + it / 26) + ('A' + it % 26)) }
        show(apps = many.map { AppListEntry(it, "A") }, favorites = many)

        // One long swipe up: it scrolls to the end of the list and keeps going, and flicks off.
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.9f))
            repeat(80) { moveBy(Offset(0f, -60f)) }
            up()
        }
        compose.onNodeWithContentDescription(many.last().label).assertIsDisplayed()
        searchField().assertDoesNotExist()

        // A new swipe that starts at the end opens it.
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(10) { moveBy(Offset(0f, -40f)) }
            up()
        }
        searchField().assertIsFocused()
    }

    @Test
    fun `a held swipe up survives a trembling finger`() {
        show(favorites = favorites)

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(10) { moveBy(Offset(0f, -40f)) }
            // Holding still: the finger trembles a little, also downwards.
            repeat(5) {
                moveBy(Offset(0f, 2f))
                moveBy(Offset(0f, -1f))
            }
            up()
        }

        searchField().assertIsFocused()
    }

    @Test
    fun `a swipe up held on the header only opens the search when the finger lifts`() {
        show(favorites = favorites)

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.25f))
            repeat(10) { moveBy(Offset(0f, -25f)) }
        }
        compose.mainClock.advanceTimeBy(2_000)
        searchField().assertDoesNotExist()

        compose.onRoot().performTouchInput { up() }
        searchField().assertIsFocused()
    }

    @Test
    fun `a short swipe up springs back without opening the search`() {
        show(favorites = favorites)

        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.2f, endY = height * 0.2f - 20f) }

        searchField().assertDoesNotExist()
        searchButton().assertIsDisplayed()
    }

    // Fast flicks (#87). 100 px is less than the swipe distance (64 dp, 168 px): only the speed counts.

    @Test
    fun `a quick flick on the header opens the search`() {
        show(favorites = favorites)

        compose.onRoot().performTouchInput {
            val start = Offset(centerX, height * 0.12f)
            swipeWithVelocity(start, start - Offset(0f, 100f), endVelocity = 4000f)
        }

        searchField().assertIsFocused()
    }

    @Test
    fun `a quick flick past the end of the favorites opens the search`() {
        show(favorites = favorites)

        compose.onRoot().performTouchInput {
            val start = Offset(centerX, height * 0.6f)
            swipeWithVelocity(start, start - Offset(0f, 100f), endVelocity = 4000f)
        }

        searchField().assertIsFocused()
    }

    @Test
    fun `a quick flick down on the header pulls the shade`() {
        var pulled = 0
        show(favorites = favorites, onSwipeDown = { pulled++ > -1 })

        compose.onRoot().performTouchInput {
            val start = Offset(centerX, height * 0.06f)
            swipeWithVelocity(start, start + Offset(0f, 100f), endVelocity = 4000f)
        }

        assertEquals(1, pulled)
        searchField().assertDoesNotExist()
    }

    @Test
    fun `a quick flick on the header that rests before it lifts springs back`() {
        show(favorites = favorites)
        val button = searchButton().fetchSemanticsNode().boundsInRoot

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.12f))
            repeat(3) { moveBy(Offset(0f, -40f)) }
            // The finger rests: it has no speed left when it lifts.
            advanceEventTime(300)
            up()
        }

        searchField().assertDoesNotExist()
        assertEquals(button, searchButton().fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun `a quick flick down on the header that rests before it lifts doesn't pull the shade`() {
        var pulled = 0
        show(favorites = favorites, onSwipeDown = { pulled++ > -1 })

        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.06f))
            repeat(3) { moveBy(Offset(0f, 40f)) }
            advanceEventTime(300)
            up()
        }

        assertEquals(0, pulled)
    }

    @Test
    fun `after a quick flick the search rises at the finger's speed`() {
        show(favorites = favorites)

        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput {
            val start = Offset(centerX, height * 0.6f)
            swipeWithVelocity(start, start - Offset(0f, 100f), endVelocity = 4000f)
        }
        // At the default pace the rest of the rise takes about 230 ms; at the flick's speed about 110 ms.
        compose.mainClock.advanceTimeBy(200)

        // Home is gone: Signal's icon shows only in the search.
        assertEquals(1, iconsShown("Signal"))
        compose.mainClock.autoAdvance = true
        searchField().assertIsFocused()
    }

    // The fling speed is in dp, the same on every screen (#112).

    /**
     * A flick up on the header, steadily [dpPerSecond] quick from down to up. Its 60 ms are far short of the swipe
     * distance: only the speed counts.
     */
    private fun flickUp(dpPerSecond: Float) {
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.12f))
            // A move every 10 ms.
            repeat(6) { moveBy(Offset(0f, -dpPerSecond * density / 100f), delayMillis = 10) }
            up()
        }
    }

    /** Slower than 500 dp/s a flick springs back, quicker it opens the search. */
    private fun assertFlickSpeed() {
        show(favorites = favorites)

        flickUp(438f)
        searchField().assertDoesNotExist()
        searchButton().assertIsDisplayed()

        flickUp(533f)
        searchField().assertIsFocused()
    }

    @Test
    fun `a flick opens the search from 500 dp per second`() {
        // 533 dp/s is 1400 px/s here: it took 1500 px/s before.
        assertFlickSpeed()
    }

    @Test
    @Config(qualifiers = "+xhdpi")
    fun `on a screen of another density a flick takes as many dp per second`() {
        assertEquals(2f, compose.density.density)
        // 533 dp/s is only 1066 px/s here.
        assertFlickSpeed()
    }

    @Test
    fun `without favorites a hint explains how to add one`() {
        show()

        compose.onNodeWithText("Long-press an app to add it to your favorites.").assertIsDisplayed()
    }

    @Test
    fun `no hint while the apps are loading`() {
        show(apps = emptyList())

        compose.onNodeWithText("Long-press an app to add it to your favorites.").assertDoesNotExist()
    }

    @Test
    fun `long press opens the app menu and picking an entry closes it`() {
        showAll()

        compose.onNodeWithContentDescription("Signal").performTouchInput { longClick() }
        compose.onNodeWithText("Uninstall", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Add to favorites", substring = true).performClick()

        assertEquals(listOf<AppAction>(AppAction.AddFavorite(launcherApp("Signal"))), actions)
        compose.onNodeWithText("Add to favorites", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the menu opens the editor for the app's own icon`() {
        showAll()

        compose.onNodeWithContentDescription("Signal").performTouchInput { longClick() }
        compose.onNodeWithText("Edit icon", substring = true).performClick()

        assertEquals(listOf<AppAction>(AppAction.EditIcon(launcherApp("Signal"))), actions)
    }

    @Test
    fun `the menu is reachable with accessibility services`() {
        showAll()

        compose.onNodeWithContentDescription("Maps").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("App info", substring = true).performClick()
        compose.onNodeWithContentDescription("Maps").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Hide", substring = true).performClick()

        assertEquals(listOf(AppAction.AppInfo(launcherApp("Maps")), AppAction.Hide(launcherApp("Maps"))), actions)
    }

    @Test
    fun `favorites can be moved and removed from their menu`() {
        show(favorites = favorites)

        openMenu("Signal")
        compose.onNodeWithText("Move up", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Move down", substring = true).performClick()
        openMenu("Maps")
        compose.onNodeWithText("Move down", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Move up", substring = true).performClick()
        openMenu("Firefox")
        compose.onNodeWithText("Remove from favorites", substring = true).performClick()

        assertEquals(
            listOf(
                AppAction.MoveFavorite(launcherApp("Signal"), 1),
                AppAction.MoveFavorite(launcherApp("Maps"), -1),
                AppAction.RemoveFavorite(launcherApp("Firefox")),
            ),
            actions,
        )
    }

    @Test
    fun `system apps have no uninstall entry`() {
        val system = launcherApp("Telefon").copy(canUninstall = false)
        show(apps = listOf(AppListEntry(system, "T")))
        openSearch()

        openMenu("Telefon")

        compose.onNodeWithText("App info", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Uninstall", substring = true).assertDoesNotExist()
    }

    @Test
    fun `menu actions change the stored favorites and hidden apps`() {
        val settings = showRoute(source = twoApps())

        openMenu("Maps")
        compose.onNodeWithText("Add to favorites", substring = true).performClick()
        openMenu("Signal")
        compose.onNodeWithText("Hide", substring = true).performClick()
        compose.assertWhenIdle { !hasApp("Signal") }
        Espresso.pressBack()
        compose.assertWhenIdle { appRowLabels() == listOf("Maps") }

        assertEquals(
            "Signal hidden. The search still finds it; show it again from there or in the settings.",
            ShadowToast.getTextOfLatestToast(),
        )
        val stored = runBlocking { settings.settings.first() }
        assertEquals(listOf(launcherApp("Maps").key), stored.favorites)
        assertEquals(setOf(launcherApp("Signal").key), stored.hidden)

        // Hidden, but the search finds it, marked, and shows it again.
        openSearch()
        assertFalse(hasApp("Signal"))
        searchField().performTextInput("sig")
        compose.onNode(hasText("Signal") and hasText("Hidden", substring = true)).assertIsDisplayed()
        // TalkBack says it's hidden too (#154).
        compose.onNodeWithContentDescription("Signal, Hidden").assertIsDisplayed()
        openMenu("Signal, Hidden")
        compose.onNodeWithText("Hide", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Add to favorites", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Show again", substring = true).performClick()
        compose.assertWhenIdle { runBlocking { settings.settings.first() }.hidden.isEmpty() }
    }

    @Test
    fun `with hidden apps kept out of the search, a hidden app isn't found and the toast names the settings (#274)`() {
        val settings = showRoute(source = twoApps())
        runBlocking { settings.update { it.copy(gestures = it.gestures.copy(searchHidden = false)) } }

        openMenu("Signal")
        compose.onNodeWithText("Hide", substring = true).performClick()
        compose.assertWhenIdle { !hasApp("Signal") }
        assertEquals("Signal hidden. Show it again in the settings.", ShadowToast.getTextOfLatestToast())

        searchField().performTextInput("sig")
        compose.waitForIdle()
        assertFalse(hasApp("Signal"))
        compose.onNodeWithText("Hidden", substring = true).assertDoesNotExist()
    }

    @Test
    fun `with the alarm line on, home shows the next alarm under the date, and off it doesn't (#272)`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val at = Instant.now().plus(Duration.ofHours(3)).truncatedTo(ChronoUnit.MINUTES)
        val show = PendingIntent.getBroadcast(context, 0, Intent("show"), PendingIntent.FLAG_IMMUTABLE)
        context
            .getSystemService(AlarmManager::class.java)
            .setAlarmClock(AlarmManager.AlarmClockInfo(at.toEpochMilli(), show), show)
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        var appearance by mutableStateOf(Appearance(nextAlarm = true))
        compose.setContent {
            HomeRoute(
                AppRepository(twoApps(), settings, dispatcher = TestIo),
                settings,
                icons,
                onOpenSettings = {},
                appearance = appearance,
            )
        }

        val time = HeaderFormat.clock(at.atZone(ZoneId.systemDefault()).toLocalTime(), is24HourFormat(context))
        compose.assertWhenIdle { compose.onAllNodesWithText("► Alarm $time").fetchSemanticsNodes().isNotEmpty() }
        appearance = Appearance()
        compose.waitForIdle()
        compose.onNodeWithText("► Alarm", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the shade is pulled through the status bar service when it exists`() {
        assertTrue(expandNotificationShade(FakeStatusBar()))
        assertFalse(expandNotificationShade(Any()))
        assertFalse(expandNotificationShade(null))
        assertFalse(expandNotificationShade(FailingStatusBar()))
    }

    @Test
    fun `the quick settings are pulled the same way, or else the shade (#382)`() {
        val both = FakeQuickSettings()
        assertTrue(expandQuickSettings(both))
        assertEquals(listOf("settings"), both.pulled)

        val failing = FakeQuickSettings(fails = true)
        assertTrue(expandQuickSettings(failing))
        assertEquals(listOf("shade"), failing.pulled)

        assertTrue(expandQuickSettings(FakeStatusBar()))
        assertFalse(expandQuickSettings(FailingStatusBar()))
        assertFalse(expandQuickSettings(null))
    }

    @Test
    fun `menu opens below its row or above it near the bottom`() {
        val window = IntSize(1000, 2000)
        val menu = IntSize(400, 600)

        val below = BelowOrAboveAnchor.calculatePosition(IntRect(100, 200, 900, 300), window, LayoutDirection.Ltr, menu)
        val above =
            BelowOrAboveAnchor.calculatePosition(
                IntRect(100, 1800, 900, 1900),
                window,
                LayoutDirection.Ltr,
                menu,
            )
        val rtl = BelowOrAboveAnchor.calculatePosition(IntRect(100, 200, 900, 300), window, LayoutDirection.Rtl, menu)

        assertEquals(IntOffset(100, 300), below)
        assertEquals(IntOffset(100, 1200), above)
        assertEquals(IntOffset(500, 300), rtl)
    }

    private fun showAll() {
        show()
        openSearch()
    }

    private fun searchField() = compose.onNode(hasSetTextAction())

    private fun showSearch() {
        show()
        openSearch()
    }

    private fun searchButton() = compose.onNodeWithText("▲ SEARCH")

    private fun openSearch() {
        searchButton().performClick()
    }

    /** Centre of [key]'s cell on the rail, in the rail's coordinates. */
    private fun TouchInjectionScope.railY(key: String) = (Rail.KEYS.indexOf(key) + 0.5f) * height / Rail.KEYS.size

    private fun tapRail(key: String) {
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { click(Offset(centerX, railY(key))) }
    }

    /** [key]'s height on the rail at the very screen edge, beside the letters: in the back-swipe strip (#84). */
    private fun edgeOf(key: String): Offset {
        val rail = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot
        val width =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .size.width
        return Offset(width - 1f, rail.top + (Rail.KEYS.indexOf(key) + 0.5f) * rail.height / Rail.KEYS.size)
    }

    private fun openMenu(
        label: String,
        row: Int = 0,
    ) {
        compose.onAllNodesWithContentDescription(label)[row].performTouchInput { longClick() }
    }

    private fun appRowLabels(): List<String> {
        val apps = sampleApps.map { it.app.label }.toSet()
        return compose
            .onAllNodesWithContentDescription("", substring = true)
            .fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.single() }
            .map { it.removeSuffix(", Last used").removeSuffix(", Hidden").removeSuffix(", work profile") }
            .filter { it in apps }
    }

    private fun hasApp(label: String) =
        compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `icon size snaps to whole pixels per icon pixel`() {
        // S24: 48 dp = 126 px; 24 grid -> 5 px per icon pixel = 120 px.
        assertEquals(120, snappedIconPx(126f, 24))
        assertEquals(112, snappedIconPx(126f, 16))
        assertEquals(12, snappedIconPx(5f, 12))
    }

    @Test
    fun `screenshot English`() {
        show(favorites = favorites)

        compose.onNode(hasPaneTitle("Home screen")).assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_en.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot German`() {
        show()

        compose.onNode(hasPaneTitle("Startbildschirm")).assertIsDisplayed()
        compose.onNodeWithText("Halte eine App gedrückt, um sie zu den Favoriten hinzuzufügen.").assertIsDisplayed()
        compose.onNodeWithText("▲ SUCHEN").performClick()
        compose.onNodeWithContentDescription("Teams, Arbeitsprofil").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_de.png")
    }

    // Widget slot (#26)

    private fun widgetTop() =
        compose
            .onNodeWithText("WIDGET")
            .fetchSemanticsNode()
            .boundsInRoot.top

    private fun rowTop(label: String) =
        compose
            .onNodeWithContentDescription(label)
            .fetchSemanticsNode()
            .boundsInRoot.top

    @Test
    fun `the widget sits above the favorites, or below them`() {
        var below by mutableStateOf(false)
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites, sampleApps),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                widget = { BasicText("WIDGET") },
                widgetBelow = below,
            )
        }
        assertTrue(widgetTop() < rowTop("Signal"))

        below = true
        compose.waitForIdle()
        assertTrue(widgetTop() > rowTop("Maps"))
    }

    @Test
    fun `the widget shows only with the favorites`() {
        show(favorites = favorites, widget = { BasicText("WIDGET") })
        compose.onNodeWithText("WIDGET").assertIsDisplayed()

        openSearch()

        compose.onNodeWithText("WIDGET").assertDoesNotExist()
    }

    // Notification dots (#24, #92)

    @Test
    fun `apps with notifications get a dot and their menu shows the newest`() {
        val actions = mutableListOf<NotificationAction>()
        show(
            favorites = favorites,
            notifications =
                listOf(
                    notification("Firefox", "Download complete", "report.pdf"),
                    notification("Firefox", "Older"),
                ),
            onNotification = { actions += it },
        )
        openMenu("Firefox, 2 notifications")

        compose.onNodeWithText("Download complete").assertIsDisplayed()
        compose.onNodeWithText("report.pdf").assertIsDisplayed()
        compose.onNodeWithText("+1 more").assertIsDisplayed()
        // Above the menu's own entries, with the rename (#99).
        compose.onNodeWithText("Rename", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Download complete").performClick()

        assertEquals(
            listOf<NotificationAction>(NotificationAction.Open("Firefox/Download complete", launcherApp("Firefox"))),
            actions,
        )
        // Opening closes the menu.
        compose.onNodeWithText("Download complete").assertDoesNotExist()
        compose.onNode(hasPaneTitle("Firefox")).assertDoesNotExist()
    }

    @Test
    fun `a notification can be dismissed from the menu unless it is ongoing`() {
        val actions = mutableListOf<NotificationAction>()
        show(
            favorites = favorites,
            notifications =
                listOf(
                    notification("Firefox", "Done"),
                    notification("Signal", "Call", clearable = false),
                ),
            onNotification = { actions += it },
        )

        openMenu("Firefox, 1 notification")
        compose.onNodeWithContentDescription("Dismiss notification").performClick()
        assertEquals(listOf<NotificationAction>(NotificationAction.Dismiss("Firefox/Done")), actions)
        // Dismissing keeps the menu open, for the next one.
        compose.onNode(hasPaneTitle("Firefox")).assertExists()

        Espresso.pressBack()
        openMenu("Signal, 1 notification")
        compose.onNodeWithText("Call").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dismiss notification").assertDoesNotExist()
    }

    @Test
    fun `the notification comes before the app's shortcuts`() {
        show(
            favorites = favorites,
            shortcuts = shortcutsOf("New tab"),
            notifications = listOf(notification("Firefox", "Download complete")),
        )
        openMenu("Firefox, 1 notification")

        val notification = compose.onNodeWithText("Download complete").getBoundsInRoot()
        val shortcut = compose.onNodeWithText("New tab").getBoundsInRoot()
        assertTrue(notification.bottom <= shortcut.top)
    }

    @Test
    fun `tapping an app with a dot still opens it`() {
        val clicked = mutableListOf<LauncherApp>()
        show(
            favorites = favorites,
            onAppClick = { clicked += it },
            notifications = listOf(notification("Firefox", "Done")),
        )

        compose.onNodeWithContentDescription("Firefox, 1 notification").performClick()

        assertEquals(listOf("Firefox"), clicked.map { it.label })
        compose.onNode(hasPaneTitle("Firefox")).assertDoesNotExist()
    }

    @Test
    fun `without notifications there are no dots`() {
        show(favorites = favorites)

        compose.onAllNodesWithContentDescription("notification", substring = true).assertCountEquals(0)
        compose.onNodeWithContentDescription("Firefox").assertExists()
    }

    @Test
    fun `dots and the menu's notification are accessible`() {
        show(favorites = favorites, notifications = listOf(notification("Firefox", "Done", "report.pdf")))
        assertAccessible()

        openMenu("Firefox, 1 notification")

        assertAccessible()
    }

    @Test
    fun `screenshot notification dots`() {
        show(
            favorites = favorites,
            notifications =
                listOf(
                    notification("Firefox", "Download complete", "report.pdf · 2.4 MB"),
                    notification("Firefox", "Older"),
                    notification("Signal", "Ada", "See you at eight?"),
                ),
        )

        compose.onRoot().captureRoboImage("HomeScreen_notifications.png")
    }

    @Test
    fun `screenshot notification dot on the last app's outline`() {
        // The last app with its outline (#93), and a favorite without.
        showLastApp(
            launcherApp("Spotify"),
            outline = OutlineRed,
            notifications = listOf(notification("Spotify", "New episode"), notification("Signal", "Ada", "Hi!")),
        )
        compose.onNodeWithContentDescription("Spotify, 1 notification, Last used").assertExists()

        compose.onRoot().captureRoboImage("HomeScreen_notification_last_app.png")
    }

    // The picture shows the menu where it opens: below its row, or from the top if it is too tall for that.
    @Test
    fun `screenshot app menu with a notification`() {
        show(
            favorites = favorites,
            shortcuts = shortcutsOf("New tab", "New private tab"),
            notifications =
                listOf(
                    notification("Firefox", "Download complete", "report.pdf · 2.4 MB, saved to Downloads"),
                    notification("Firefox", "Older"),
                ),
        )

        openMenu("Firefox, 2 notifications")
        compose.onNodeWithText("New private tab").assertIsDisplayed()
        compose.onNode(hasPaneTitle("Firefox")).captureRoboImage("AppMenu_notification.png")
    }

    @Test
    fun `screenshot app menu with round corners`() {
        show(
            favorites = favorites,
            shortcuts = shortcutsOf("New tab", "New private tab"),
            notifications = listOf(notification("Firefox", "Download complete", "report.pdf · 2.4 MB")),
            roundCorners = true,
        )

        openMenu("Firefox, 1 notification")
        compose.onNodeWithText("New private tab").assertIsDisplayed()
        compose.onNode(hasPaneTitle("Firefox")).captureRoboImage("AppMenu_round.png")
    }

    // App shortcuts (#17)

    @Test
    fun `the menu lists the app's shortcuts first and starts the picked one`() {
        show(favorites = favorites, shortcuts = shortcutsOf("New tab", "New private tab"))

        openMenu("Firefox")
        compose.onNodeWithText("New private tab").assertIsDisplayed()
        compose.onNodeWithText("New tab").performClick()

        assertEquals(
            listOf<AppAction>(AppAction.OpenShortcut(AppShortcut(launcherApp("Firefox"), "s0", "New tab"))),
            actions,
        )
        assertEquals(launcherApp("Firefox"), actions.single().app)
        compose.onNodeWithText("New private tab").assertDoesNotExist()
    }

    @Test
    fun `a shortcut pinned to home has a remove button, the others don't (#265)`() {
        val firefox = launcherApp("Firefox")
        val chat = AppShortcut(firefox, "chat", "Chat with Anna", pinned = true)
        show(
            favorites = favorites,
            shortcuts = { AppShortcuts.Available(listOf(AppShortcut(firefox, "tab", "New tab"), chat)) },
        )

        openMenu("Firefox")
        compose.onNodeWithContentDescription("Remove New tab from home").assertDoesNotExist()
        compose.onNodeWithContentDescription("Remove Chat with Anna from home").assertHasClickAction().performClick()

        assertEquals(listOf<AppAction>(AppAction.RemoveShortcut(chat)), actions)
        compose.onNodeWithText("New tab").assertDoesNotExist()
    }

    @Test
    fun `without being the home app the menu says where shortcuts come from`() {
        show(favorites = favorites, shortcuts = { AppShortcuts.NeedsHomeApp })

        openMenu("Firefox")

        compose.onNodeWithText("App shortcuts show here while PixelBuddy is the home app.").assertIsDisplayed()
        compose.onNodeWithText("App info", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the menu with shortcuts is accessible`() {
        show(favorites = favorites, shortcuts = shortcutsOf("New tab", "New private tab"))

        openMenu("Firefox")

        assertAccessible()
    }

    @Test
    @Config(qualifiers = "w320dp-h693dp-560dpi", fontScale = 2f)
    fun `the longest menu scrolls on a small screen with the largest font and display size`() {
        // A favorite in the middle with the most shortcuts: every entry there is.
        show(favorites = favorites, shortcuts = shortcutsOf("New tab", "New private tab", "Scan QR code", "History"))

        openMenu("Firefox")
        compose.onNodeWithText("History").assertIsDisplayed()

        compose.onNodeWithText("► Uninstall").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `screenshot app menu with shortcuts`() {
        show(favorites = favorites, shortcuts = shortcutsOf("New tab", "New private tab", "Scan QR code"))

        openMenu("Firefox")
        compose.onNodeWithText("Scan QR code").assertIsDisplayed()
        compose.onNode(hasPaneTitle("Firefox")).captureRoboImage("AppMenu_shortcuts.png")
    }

    // The picture shows the menu where it opens: below its row, or from the top if it is too tall for that.
    @Test
    fun `screenshot app menu`() {
        show(favorites = favorites)

        openMenu("Firefox")
        compose.onNodeWithText("Move up", substring = true).assertIsDisplayed()
        compose.onNode(hasPaneTitle("Firefox")).captureRoboImage("AppMenu.png")
    }

    @Test
    fun `screenshot search`() {
        showSearch()
        searchField().performTextInput("ma")

        compose.onRoot().captureRoboImage("HomeScreen_search.png")
    }

    @Test
    fun `screenshot rail while dragging`() {
        show(favorites = favorites)

        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            down(Offset(centerX, railY("P")))
            moveTo(Offset(centerX, railY("S")))
        }

        compose.onRoot().captureRoboImage("HomeScreen_rail.png")
    }

    @Test
    fun `screenshot rail with a letter low on the sky selected, on its plate (#153)`() {
        show(favorites = favorites)

        tapRail("T")

        railState("T")
        compose.onRoot().captureRoboImage("HomeScreen_rail_selected_low.png")
    }

    @Test
    fun `right to left the rail grows and bends into the list, the bubble on its side (#156)`() {
        show(favorites = favorites, direction = LayoutDirection.Rtl)

        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            down(Offset(centerX, railY("F")))
            // Right of the rail, into the list, at M's height.
            moveTo(Offset(centerX + 200f, railY("M")))
        }
        railState("M")
        // The bubble's letter is on screen, right of the rail.
        val rail = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot
        val bubble = compose.onAllNodesWithText("M").fetchSemanticsNodes().map { it.boundsInRoot }
        assertTrue(bubble.any { it.left > rail.right }, "$bubble right of $rail")
        compose.onRoot().captureRoboImage("HomeScreen_rail_rtl.png")
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { up() }
    }

    @Test
    @Config(fontScale = 2f)
    fun `at the largest font the rail's bubble still holds its letter (#157)`() {
        show(favorites = favorites)

        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            down(Offset(centerX, railY("A")))
            moveTo(Offset(centerX, railY("S")))
        }

        val rail = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot
        val letters = compose.onAllNodesWithText("S").fetchSemanticsNodes().map { it.boundsInRoot }
        // The bubble's, next to the rail; the list's section header is further left.
        val bubble = letters.filter { it.right < rail.left }.maxBy { it.right }
        assertTrue(bubble.height <= with(compose.density) { 64.dp.toPx() } - 8, "letter $bubble in a 64 dp bubble")
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { up() }
    }

    @Test
    fun `TalkBack says the buttons' and menu items' words, not their glyphs (#157)`() {
        show(favorites = favorites)
        compose.onNodeWithContentDescription("Search").assertHasClickAction()
        tapRail("M")
        compose.onNodeWithContentDescription("Back").assertHasClickAction()

        openMenu("Maps")
        compose.onNodeWithContentDescription("App info").assertHasClickAction()
    }

    @Test
    fun `the letters and their bubble keep as far from the finger as the settings say (#386)`() {
        show(favorites = favorites)
        val density = compose.density.density
        val rail = compose.onNodeWithContentDescription("Alphabet")

        fun bubbleAt(
            curve: RailCurve,
            dp: Int,
        ): Float {
            railCurve = curve
            railDistanceDp = dp
            compose.waitForIdle()
            rail.performTouchInput { down(Offset(centerX, railY("M"))) }
            return bubble("M").center.x.also { rail.performTouchInput { up() } }
        }
        val usual = bubbleAt(RailCurve.Medium, 12)
        // Measured from the finger, which is 20 dp in on the letters: 28 dp further into the list, with any curve and
        // also without one.
        assertEquals(usual - 28 * density, bubbleAt(RailCurve.Medium, 48), 3f)
        assertEquals(usual - 28 * density, bubbleAt(RailCurve.Strong, 48), 3f)
        assertEquals(28 * density, bubbleAt(RailCurve.Off, 12) - bubbleAt(RailCurve.Off, 48), 3f)
        // At its farthest, with the largest letters, it is still on the screen.
        railSp = RailSize.ExtraLarge.sp
        assertTrue(bubbleAt(RailCurve.Strong, 72) - 32 * density >= 0f)
    }

    @Test
    fun `screenshot the rail's curves, farther from the finger (#386)`() {
        show(favorites = favorites)
        railDistanceDp = 56
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { down(Offset(centerX, railY("M"))) }
        listOf(RailCurve.Off, RailCurve.Gentle, RailCurve.Strong).forEach { curve ->
            railCurve = curve
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("HomeScreen_rail_curve_${curve.name.lowercase()}.png")
        }
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { up() }
    }

    @Test
    fun `the finger can move left of the rail, which bends towards it and keeps selecting`() {
        show(favorites = favorites)

        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            down(Offset(centerX, railY("F")))
            // Far left of the rail, at M's height.
            moveTo(Offset(centerX - 200f, railY("M")))
        }
        compose.onRoot().captureRoboImage("HomeScreen_rail_bent.png")
        compose.onNodeWithContentDescription("Alphabet").performTouchInput { up() }

        compose.onNodeWithText("M").assertIsDisplayed()
        compose.onNodeWithContentDescription("Maps").assertIsDisplayed()
    }

    @Test
    fun `screenshot rail only while touched`() {
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites, sampleApps),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                rail = RailOptions(onlyWhileTouched = true),
            )
        }
        compose.onRoot().captureRoboImage("HomeScreen_rail_hidden.png")
        // Still there for touch: it opens the letter.
        tapRail("S")
        compose.onNodeWithText("Signal").assertIsDisplayed()
    }

    @Test
    fun `the list of all apps shows the letters even when they only show while touched`() {
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites, sampleApps),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                rail = RailOptions(onlyWhileTouched = true),
            )
        }
        val hidden = railPixels()

        tapRail("S")
        compose.onNodeWithText("Signal").assertIsDisplayed()
        val shown = railPixels()
        compose.onRoot().captureRoboImage("HomeScreen_rail_hidden_list.png")

        // The letters are drawn now: many of the rail's pixels changed.
        val changed = hidden.indices.count { hidden[it] != shown[it] }
        assertTrue(changed > hidden.size / 50, "only $changed of ${hidden.size} rail pixels changed")

        // Back on home they hide again.
        Espresso.pressBack()
        assertEquals(favorites.map { it.label }, appRowLabels())
        assertEquals(hidden, railPixels())
    }

    @Test
    fun `with sideways swipes a drag along the rail from the favorites goes on in the list of all apps`() {
        // Like on the phone it broke on: swipe left opens an app, the letters show only while touched.
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites, sampleApps),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                gestures = Gestures(swipeLeft = GestureAction.App),
                rail = RailOptions(onlyWhileTouched = true),
            )
        }

        // The first letter opens the list of all apps under the finger; the drag goes on from there.
        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            down(Offset(centerX, railY("A")))
            moveTo(Offset(centerX, railY("F")))
        }
        railState("F")
        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            moveTo(Offset(centerX, railY("T")))
            up()
        }

        railState("T")
        assertInOrder(allLabels, appRowLabels())
    }

    // Gestures that change home while the finger is still down go on (#295): no detector comes off or restarts.

    /** Presses on the sky below the favorites and holds past a long press, without lifting. */
    private fun pressAndHoldOnSky() {
        compose.onRoot().performTouchInput {
            down(Offset(width * 0.5f, height * 0.6f))
            moveBy(Offset.Zero, delayMillis = viewConfiguration.longPressTimeoutMillis + 100)
        }
        compose.waitForIdle()
    }

    @Test
    fun `a long press that shows the list of all apps lets go there, the pet gone from under it`() {
        // Settings on a swipe, so the long press can do something else.
        show(
            favorites = favorites,
            gestures = Gestures(swipeDown = GestureAction.Settings, longPress = GestureAction.AllApps),
        )
        petSlot = pet()
        petNode().assertIsDisplayed()

        pressAndHoldOnSky()
        // The list replaced the favorites and the pet while the finger is down.
        backButton().assertIsDisplayed()
        petNode().assertDoesNotExist()
        compose.onRoot().performTouchInput { up() }

        // Lifting is the end of the long press, not a tap on the sky, which would go back to the favorites.
        compose.waitForIdle()
        backButton().assertIsDisplayed()
        assertInOrder(allLabels, appRowLabels())
    }

    @Test
    fun `a long press that opens the search leaves it open when the finger lifts`() {
        val clicked = mutableListOf<String>()
        show(
            favorites = favorites,
            onAppClick = { clicked += it.label },
            gestures = Gestures(swipeDown = GestureAction.Settings, longPress = GestureAction.Search),
        )

        // Home now covers the search fading in under the finger: it takes the touches, and lets the rest of this one go.
        pressAndHoldOnSky()
        searchField().assertExists()
        compose.onRoot().performTouchInput { up() }

        compose.waitForIdle()
        searchField().assertIsFocused()
        assertEquals(emptyList(), clicked)
    }

    @Test
    fun `a pull past the swipe distance, back below it and up again opens the search as the finger lifts`() {
        show(favorites = favorites)

        // Past the distance the search comes in under home, back below it goes again: the pull goes on through both.
        compose.onRoot().performTouchInput {
            down(Offset(centerX, height * 0.6f))
            repeat(6) { moveBy(Offset(0f, -40f), delayMillis = 50) }
        }
        compose.onNodeWithText("▲ LET GO").assertExists()
        compose.onRoot().performTouchInput { moveBy(Offset(0f, 200f), delayMillis = 50) }
        searchButton().assertExists()
        compose.onRoot().performTouchInput {
            repeat(6) { moveBy(Offset(0f, -40f), delayMillis = 50) }
            up()
        }

        compose.waitForIdle()
        searchField().assertIsFocused()
    }

    /** The pixels inside the alphabet rail's letter column, row by row. */
    private fun railPixels(): List<Color> {
        compose.waitForIdle()
        val rail = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot
        val image = compose.onRoot().captureToImage().toPixelMap()
        val letters = with(compose.density) { Rail.WIDTH.toPx() }
        val left = rail.left.toInt().coerceAtLeast(0)
        val right = minOf((rail.left + letters).toInt(), image.width)
        val top = rail.top.toInt().coerceAtLeast(0)
        val bottom = minOf(rail.bottom.toInt(), image.height)
        return buildList { for (y in top until bottom) for (x in left until right) add(image[x, y]) }
    }

    @Test
    fun `screenshot with the user's appearance`() {
        val style =
            PixelBuddyStyle(
                accent = Color(0xFFFF6FAE),
                scanlines = true,
                sky = listOf(Color(0xFF0E1A14), Color(0xFF1F3B2A), Color(0xFF3E6B3F), Color(0xFF6E9A4A)),
                textScale = 1.2f,
            )
        compose.setContent {
            PixelBuddyTheme(style) {
                HomeScreen(
                    home = HomeApps(favorites, sampleApps),
                    onAppClick = { _, _ -> },
                    onAppAction = {},
                    onOpenSettings = {},
                    header = {
                        HomeHeader(
                            LocalDateTime.of(2026, 11, 6, 21, 45),
                            true,
                            BatteryState(58, charging = false),
                            {},
                            {},
                            clockHeight = 96.dp,
                            clockShadow = false,
                        )
                    },
                    icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                )
            }
        }
        compose.onRoot().captureRoboImage("HomeScreen_appearance.png")
    }

    private fun showWithClock(position: ClockPosition) =
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites, sampleApps),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                header = {
                    HomeHeader(
                        LocalDateTime.of(2026, 11, 6, 21, 45),
                        true,
                        BatteryState(58, charging = false),
                        {},
                        {},
                        align = position.alignment,
                    )
                },
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
            )
        }

    @Test
    fun `the clock can sit in the middle`() {
        showWithClock(ClockPosition.Center)
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val clock = compose.onNodeWithContentDescription("21:45").fetchSemanticsNode().boundsInRoot
        assertTrue(kotlin.math.abs(clock.center.x - screen.center.x) < 8f, "clock at ${clock.center.x}")
        compose.onRoot().captureRoboImage("HomeScreen_clock_center.png")
    }

    @Test
    fun `the clock can sit on the right`() {
        showWithClock(ClockPosition.End)
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val clock = compose.onNodeWithContentDescription("21:45").fetchSemanticsNode().boundsInRoot
        // Right edge, inside the 32 dp padding.
        assertTrue(screen.right - clock.right < 40 * compose.density.density, "clock ends at ${clock.right}")
        // Away from the left edge (32 dp padding when on the left).
        assertTrue(clock.left > 64 * compose.density.density, "clock starts at ${clock.left}")
    }

    @Test
    fun `screenshot compact, with small icons and extra small text`() {
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(textScale = 0.7f)) {
                HomeScreen(
                    home = HomeApps(favorites, sampleApps),
                    onAppClick = { _, _ -> },
                    onAppAction = {},
                    onOpenSettings = {},
                    header = {
                        HomeHeader(
                            LocalDateTime.of(2026, 11, 6, 21, 45),
                            true,
                            BatteryState(58, charging = false),
                            {},
                            {},
                            clockHeight = 48.dp,
                        )
                    },
                    icon = { app -> AppIcon(app, icons, IconPreset.Default.style, size = 36.dp) },
                )
            }
        }
        // Rows still give every app a 48 dp touch target.
        compose.onAllNodesWithContentDescription("Maps")[0].assertHeightIsAtLeast(48.dp)
        compose.onRoot().captureRoboImage("HomeScreen_compact.png")
    }

    @Test
    fun `without names the favorites are icons, still named for TalkBack and in the list of all apps`() {
        compose.setContent {
            HomeScreen(
                home = HomeApps(favorites, sampleApps),
                onAppClick = { _, _ -> },
                onAppAction = {},
                onOpenSettings = {},
                icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                favoriteLabels = false,
            )
        }
        compose.onNodeWithText("Signal").assertDoesNotExist()
        compose.onNodeWithContentDescription("Signal").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeScreen_favorites_icons_only.png")

        tapRail("S")
        compose.onNodeWithText("Signal").assertIsDisplayed()
    }

    @Test
    fun `screenshot extra large rail letters, apart from small text`() {
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(textScale = 0.85f)) {
                HomeScreen(
                    home = HomeApps(favorites, sampleApps),
                    onAppClick = { _, _ -> },
                    onAppAction = {},
                    onOpenSettings = {},
                    icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                    rail = RailOptions(letterSp = RailSize.ExtraLarge.sp),
                )
            }
        }
        compose.onRoot().captureRoboImage("HomeScreen_rail_extra_large.png")
    }

    @Test
    fun `the route uses the clock format from the settings`() {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        compose.setContent {
            HomeRoute(
                AppRepository(failingSource(), settings, dispatcher = TestIo),
                settings,
                icons,
                onOpenSettings = {},
                appearance = Appearance(clockFormat = ClockFormat.TwentyFourHour),
            )
        }

        val clock = Regex("""\d{2}:\d{2}""")
        compose.assertWhenIdle {
            compose
                .onAllNodesWithContentDescription("", substring = true)
                .fetchSemanticsNodes()
                .any { node ->
                    node.config.getOrNull(SemanticsProperties.ContentDescription)?.any(clock::matches) ==
                        true
                }
        }
    }

    @Test
    fun `with media controls on, the route shows the music and passes on taps and the swipe aside`() {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking { settings.update { it.copy(notifications = NotificationSettings(media = true)) } }
        val media = FakeMedia(song)
        compose.setContent {
            HomeRoute(
                AppRepository(failingSource(), settings, dispatcher = TestIo),
                settings,
                icons,
                onOpenSettings = {},
                mediaPlayback = media,
            )
        }
        val track = "Chiptune Sunrise, The Pixels"
        compose.assertWhenIdle { compose.onAllNodesWithContentDescription(track).fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithContentDescription("Pause").performClick()
        compose.onNodeWithContentDescription(track).performTouchInput {
            swipe(Offset(right, centerY), Offset(right - 500f, centerY), durationMillis = 300)
        }

        assertEquals(listOf("PlayPause", "hide"), media.calls)
        compose.onNodeWithContentDescription(track).assertDoesNotExist()
    }

    @Test
    fun `album art that arrives after the title shows, a pause doesn't pixelate it again (#150)`() {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking { settings.update { it.copy(notifications = NotificationSettings(media = true)) } }
        val media = FakeMedia(song)
        compose.setContent {
            HomeRoute(
                AppRepository(failingSource(), settings, dispatcher = TestIo),
                settings,
                icons,
                onOpenSettings = {},
                mediaPlayback = media,
            )
        }
        val track = "Chiptune Sunrise, The Pixels"
        compose.assertWhenIdle { compose.onAllNodesWithContentDescription(track).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(MEDIA_ART_TAG).assertDoesNotExist()

        val cover =
            Bitmap
                .createBitmap(
                    32,
                    32,
                    Bitmap.Config.ARGB_8888,
                ).apply { eraseColor(android.graphics.Color.MAGENTA) }
        media.playing.value = song.copy(art = cover)
        compose.assertWhenIdle { compose.onAllNodesWithTag(MEDIA_ART_TAG).fetchSemanticsNodes().isNotEmpty() }

        // Paused: the same art, no new value to pixelate.
        media.playing.value = song.copy(art = cover, playing = false)
        compose.waitForIdle()
        compose.onNodeWithTag(MEDIA_ART_TAG).assertExists()
    }

    // The notification access on home (#92, #100)

    private fun showNotificationRoute(
        notificationSettings: NotificationSettings,
        access: FakeAppNotifications,
        onOpenSettingsAt: (HomeSettingsPage) -> Unit = {},
        onOpenSettings: () -> Unit = {},
    ) {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking {
            settings.update {
                it.copy(
                    favorites = listOf(launcherApp("Maps").key, launcherApp("Signal").key),
                    notifications = notificationSettings,
                )
            }
        }
        compose.setContent {
            HomeRoute(
                AppRepository(twoApps(), settings, dispatcher = TestIo),
                settings,
                icons,
                onOpenSettings = onOpenSettings,
                appNotifications = access,
                onOpenSettingsAt = onOpenSettingsAt,
            )
        }
        // The favorites show once the settings are read.
        compose.assertWhenIdle {
            compose.onAllNodesWithContentDescription("Signal", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun accessHints() = compose.onAllNodesWithText("Notification access", substring = true)

    private val disconnectedHint = "► Notification access not connected: tap to fix"

    /** Lets Android's and home's clocks run on by [seconds]. */
    private fun passSeconds(seconds: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))
        compose.mainClock.advanceTimeBy(seconds * 1_000)
    }

    /** Home goes to the background for a moment, e.g. under Android's settings, and shows again. */
    private fun leaveAndReturn() {
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
    }

    /** Dots on, granted but not connected: home asks, then forces, then says so (#92, #100). */
    private fun showDisconnectedHint(access: FakeAppNotifications) {
        showNotificationRoute(NotificationSettings(dots = true), access)
        compose.assertWhenIdle { access.reconnects == 1 }
        passSeconds(6)
        compose.assertWhenIdle { access.forced == 1 }
        passSeconds(6)
        compose.assertWhenIdle { accessHints().fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `media controls on without the access say so under the date and open its settings`() {
        val opened = mutableListOf<HomeSettingsPage>()
        showNotificationRoute(
            NotificationSettings(media = true),
            FakeAppNotifications(granted = false),
            { opened += it },
        )

        compose.assertWhenIdle { accessHints().fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("► Notification access missing: tap to allow").performClick()

        assertEquals(listOf(HomeSettingsPage.Notifications), opened)
    }

    /** A calendar with only [event], read like the phone's. */
    private class FakeCalendar(
        private val event: CalendarEvent,
    ) : CalendarSource {
        override fun hasAccess() = true

        override suspend fun calendars() = listOf(CalendarInfo(event.calendarId, "Family", "me@example.org", 0))

        override suspend fun events(from: Instant) = listOf(event)

        override fun changes() = emptyFlow<Unit>()

        override fun openIntent(event: CalendarEvent) = Intent()
    }

    @Test
    fun `a long press on the clock, weather, event or music opens its page, on empty space the settings (#105)`() {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking {
            settings.update {
                it.copy(
                    favorites = listOf(launcherApp("Maps").key, launcherApp("Signal").key),
                    notifications = NotificationSettings(media = true),
                    calendar = CalendarSettings(enabled = true),
                )
            }
            settings.updateWeather {
                it.copy(enabled = true, place = WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41))
            }
        }
        val weather =
            WeatherRepository(
                settings.weather,
                OpenMeteoClient(HttpGet { """{"current":{"temperature_2m":4.4,"weather_code":3,"is_day":1}}""" }),
                WeatherCache(File(folder.root, "w.json")),
                { null },
                io = TestIo,
            )
        val soon = Instant.now().plus(Duration.ofHours(1))
        val dentist = CalendarEvent(7, 1, "Dentist", soon, soon.plus(Duration.ofHours(1)), allDay = false)
        val opened = mutableListOf<HomeSettingsPage>()
        var settingsOpened = 0
        compose.setContent {
            HomeRoute(
                AppRepository(twoApps(), settings, dispatcher = TestIo),
                settings,
                icons,
                onOpenSettings = { settingsOpened++ },
                weather = weather,
                onOpenSettingsAt = { opened += it },
                mediaPlayback = FakeMedia(song),
                calendarSource = FakeCalendar(dentist),
            )
        }
        val track = "Chiptune Sunrise, The Pixels"
        compose.assertWhenIdle {
            listOf("Cloudy", track, "Signal").all {
                compose.onAllNodesWithContentDescription(it, substring = true).fetchSemanticsNodes().isNotEmpty()
            } && compose.onAllNodesWithText("Dentist", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        compose
            .onNode(
                SemanticsMatcher("opens the alarms") {
                    it.config.getOrNull(SemanticsActions.OnClick)?.label == "Open alarms"
                },
            ).performTouchInput { longClick() }
        compose.onNodeWithContentDescription("Cloudy", substring = true).performTouchInput { longClick() }
        compose.onNodeWithText("Dentist", substring = true).performTouchInput { longClick() }
        compose.onNodeWithContentDescription(track).performTouchInput { longClick() }

        assertEquals(
            listOf(
                HomeSettingsPage.Clock,
                HomeSettingsPage.Weather,
                HomeSettingsPage.NextEvent,
                HomeSettingsPage.Notifications,
            ),
            opened,
        )
        // None of them also opened the settings' main page; empty space still does.
        assertEquals(0, settingsOpened)
        compose.onRoot().performTouchInput { longClick(Offset(width * 0.5f, height * 0.6f)) }
        assertEquals(1, settingsOpened)
        assertEquals(4, opened.size)
    }

    @Test
    fun `with the access granted and connected there is no hint`() {
        val access = FakeAppNotifications(granted = true, notifications = listOf(notification("Signal", "Ada")))
        showNotificationRoute(NotificationSettings(dots = true, media = true), access)

        compose.assertWhenIdle {
            compose.onAllNodesWithContentDescription("Signal, 1 notification").fetchSemanticsNodes().isNotEmpty()
        }
        accessHints().assertCountEquals(0)
        assertEquals(0, access.reconnects)
    }

    @Test
    fun `a dropped listener is connected again when home shows, by force if needed, and said only if that fails`() {
        val access = FakeAppNotifications(granted = true, connected = false)
        showNotificationRoute(NotificationSettings(dots = true), access)

        compose.assertWhenIdle { access.reconnects == 1 }
        accessHints().assertCountEquals(0)
        assertEquals(0, access.forced)

        // Asking didn't work: forced once, and given the same time.
        passSeconds(6)
        compose.assertWhenIdle { access.forced == 1 }
        accessHints().assertCountEquals(0)
        passSeconds(6)
        compose.assertWhenIdle { accessHints().fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(disconnectedHint).assertIsDisplayed()
        assertEquals(1, access.forced)

        access.connected.value = true
        compose.assertWhenIdle { accessHints().fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `a forced reconnect that works says nothing`() {
        val access = FakeAppNotifications(granted = true, connected = false)
        showNotificationRoute(NotificationSettings(dots = true), access)
        passSeconds(6)
        compose.assertWhenIdle { access.forced == 1 }

        access.connected.value = true
        passSeconds(6)

        accessHints().assertCountEquals(0)
    }

    @Test
    fun `the hint stays while home shows again still not connected, which is asked and forced once more`() {
        val access = FakeAppNotifications(granted = true, connected = false)
        showDisconnectedHint(access)

        leaveAndReturn()

        // Asked again, with the hint still there: the app list doesn't jump.
        compose.assertWhenIdle { access.reconnects == 2 }
        compose.onNodeWithText(disconnectedHint).assertIsDisplayed()
        passSeconds(6)
        compose.assertWhenIdle { access.forced == 2 }
        compose.onNodeWithText(disconnectedHint).assertIsDisplayed()
        passSeconds(6)
        compose.onNodeWithText(disconnectedHint).assertIsDisplayed()
        assertEquals(2, access.forced)

        // Still checked each time: taken away meanwhile, it says so at once.
        access.granted = false
        leaveAndReturn()
        compose.onNodeWithText("► Notification access missing: tap to allow").assertIsDisplayed()
        assertEquals(2, access.reconnects)
    }

    @Test
    fun `the force runs at most once each time home shows`() {
        val access = FakeAppNotifications(granted = true, connected = false)
        showNotificationRoute(NotificationSettings(dots = true), access)
        passSeconds(6)
        compose.assertWhenIdle { access.forced == 1 }

        // Connected by it, then dropped again while home still shows: only asked.
        access.connected.value = true
        compose.waitForIdle()
        access.connected.value = false
        compose.assertWhenIdle { access.reconnects == 2 }
        passSeconds(6)
        compose.assertWhenIdle { accessHints().fetchSemanticsNodes().isNotEmpty() }
        passSeconds(30)
        assertEquals(1, access.forced)

        leaveAndReturn()
        passSeconds(6)
        compose.assertWhenIdle { access.forced == 2 }
    }

    @Test
    fun `allowed while home was away, the missing hint goes once home shows again`() {
        val access = FakeAppNotifications(granted = false)
        showNotificationRoute(NotificationSettings(dots = true), access)
        compose.assertWhenIdle { accessHints().fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("► Notification access missing: tap to allow").assertIsDisplayed()

        // Allowed in Android's settings, but Android hasn't connected the listener yet.
        access.granted = true
        leaveAndReturn()

        compose.assertWhenIdle { accessHints().fetchSemanticsNodes().isEmpty() }
        compose.assertWhenIdle { access.reconnects == 1 }
    }

    @Test
    fun `turning on the access later takes the hint away`() {
        val access = FakeAppNotifications(granted = false)
        showNotificationRoute(NotificationSettings(dots = true), access)
        compose.assertWhenIdle { accessHints().fetchSemanticsNodes().isNotEmpty() }

        access.granted = true
        access.connected.value = true

        compose.assertWhenIdle { accessHints().fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `silent notifications get no dot when they are ignored`() {
        val access =
            FakeAppNotifications(
                granted = true,
                notifications =
                    listOf(
                        notification("Maps", "Offline map updated").copy(silent = true),
                        notification("Signal", "Ada"),
                    ),
            )
        showNotificationRoute(NotificationSettings(dots = true, ignoreSilent = true), access)

        compose.assertWhenIdle {
            compose.onAllNodesWithContentDescription("Signal, 1 notification").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Maps").assertExists()
    }

    // The moving sky (#81)

    private val night = SkyScene(time = SkyTime.Night, lively = true, moonPhase = 0.3f, seed = 5)

    private fun screenPixels(): List<Int> {
        compose.mainClock.advanceTimeByFrame()
        return compose
            .onRoot()
            .captureToImage()
            .toPixelMap()
            .buffer
            .toList()
    }

    /** Whether the moving sky goes on for a second now. */
    private fun skyMoves(state: MovingSkyState): Boolean {
        // With the clock moved by hand, a change made between frames (a tap, Back) is only sent on here, and it
        // reaches the sky in the next frames.
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(300)
        val step = state.step
        compose.mainClock.advanceTimeBy(1_000)
        return state.step > step
    }

    @Test
    fun `without the moving sky home runs no frame loop and stays as it is`() {
        compose.mainClock.autoAdvance = false
        val state = MovingSkyState()
        show(favorites = favorites, movingSkyState = state)
        val before = screenPixels()

        compose.mainClock.advanceTimeBy(3_000)

        assertEquals(0, state.step)
        assertEquals(before, screenPixels())
    }

    @Test
    fun `the moving sky moves on the favorites`() {
        compose.mainClock.autoAdvance = false
        val state = MovingSkyState()
        show(favorites = favorites, movingSky = night, movingSkyState = state)
        val before = screenPixels()

        compose.mainClock.advanceTimeBy(3_000)

        assertTrue(state.step in 20L..24L, "${state.step} steps")
        assertNotEquals(before, screenPixels())
    }

    @Test
    fun `the moving sky stops under the search, the list of all apps and a menu, and goes on after them`() {
        compose.mainClock.autoAdvance = false
        val state = MovingSkyState()
        show(favorites = favorites, movingSky = night, movingSkyState = state)
        assertTrue(skyMoves(state))

        searchButton().performClick()
        assertFalse(skyMoves(state), "under the search")
        Espresso.pressBack()
        assertTrue(skyMoves(state), "back on the favorites")

        tapRail("M")
        assertFalse(skyMoves(state), "under the list of all apps")
        Espresso.pressBack()
        assertTrue(skyMoves(state), "back on the favorites")

        compose.onNodeWithContentDescription("Firefox").performSemanticsAction(SemanticsActions.OnLongClick)
        assertFalse(skyMoves(state), "under a menu")
    }

    @Test
    fun `the moving sky stops while something covers home, like the pause before an app opens`() {
        compose.mainClock.autoAdvance = false
        val state = MovingSkyState()
        show(favorites = favorites, movingSky = night, movingSkyState = state)
        assertTrue(skyMoves(state))

        Snapshot.withMutableSnapshot { covered = true }
        assertFalse(skyMoves(state))
        Snapshot.withMutableSnapshot { covered = false }
        assertTrue(skyMoves(state))
    }

    @Test
    fun `the moving sky takes no touches of its own and TalkBack doesn't see it`() {
        var settingsOpened = 0
        val opened = mutableListOf<String>()
        show(
            favorites = favorites,
            onAppClick = { opened += it.label },
            onOpenSettings = { settingsOpened++ },
            gestures = sidewaysToMaps,
            movingSky = night,
        )

        assertAccessible()
        compose.onRoot().performTouchInput { longClick(Offset(width * 0.78f, 20f)) }
        assertEquals(1, settingsOpened)
        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }
        compose.onNodeWithContentDescription("Signal").performClick()
        assertEquals(listOf("Maps", "Signal"), opened)
    }

    /** A spring night: no fireflies, so only the saucer is new. */
    private val ufoNight = SkyScene(time = SkyTime.Night, season = SkySeason.Spring, lively = true, seed = 6)

    /**
     * Home with the saucer of [ufoNight] gliding over empty space, right of the clock and above the favorites: the
     * sky's state and where the saucer is.
     */
    private fun showSaucer(
        onAppClick: (LauncherApp) -> Unit = {},
        onOpenSettings: () -> Unit = {},
        onLock: () -> Unit = {},
        gestures: Gestures = Gestures(),
        onSkyTap: (() -> Unit)? = null,
    ): Pair<MovingSkyState, androidx.compose.ui.geometry.Rect> {
        compose.mainClock.autoAdvance = false
        val probe = MovingSkyState()
        // Where the saucer flies depends on the room the header takes.
        show(
            withHeader = true,
            favorites = favorites,
            onAppClick = onAppClick,
            onOpenSettings = onOpenSettings,
            onLock = onLock,
            gestures = gestures,
            movingSky = ufoNight,
            movingSkyState = probe,
            onSkyTap = onSkyTap,
        )
        compose.mainClock.advanceTimeByFrame()
        val size = compose.onRoot().fetchSemanticsNode().size
        val empty =
            androidx.compose.ui.geometry
                .Rect(size.width * 0.7f, size.height * 0.06f, size.width * 0.84f, size.height * 0.19f)
        val step =
            (0L until 3_000_000L step 2).first { step ->
                probe.saucerAt(step)?.let { empty.contains(it.topLeft) && empty.contains(it.bottomRight) } == true
            }
        val state = MovingSkyState(initialStep = step)
        Snapshot.withMutableSnapshot { skyState = state }
        // Drawn once, the sky knows where its saucer is.
        screenPixels()
        return state to state.saucerAt()!!
    }

    @Test
    fun `tapping the saucer sends it away and does nothing else on home`() {
        var settingsOpened = 0
        val opened = mutableListOf<String>()
        val (state, saucer) = showSaucer(onAppClick = { opened += it.label }, onOpenSettings = { settingsOpened++ })

        // A tap beside it is an ordinary tap on empty space: the saucer flies on.
        compose.onRoot().performTouchInput { click(saucer.center - Offset(0f, saucer.height * 3)) }
        compose.mainClock.advanceTimeByFrame()
        assertNotNull(state.saucerAt())

        compose.onRoot().performTouchInput { click(saucer.center) }
        compose.mainClock.advanceTimeByFrame()

        assertNull(state.saucerAt(), "zipping away")
        assertEquals(favorites.map { it.label }, appRowLabels())
        assertEquals(emptyList(), opened)
        assertEquals(0, settingsOpened)
        // The sky goes on moving.
        assertTrue(skyMoves(state))
    }

    @Test
    fun `with something over the sky a tap where the saucer is does what it always did`() {
        val (state, saucer) = showSaucer()

        // The list of all apps lies over the sky: the tap goes back to the favorites, the saucer is left alone.
        tapRail("S")
        assertInOrder(allLabels, appRowLabels())
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeByFrame()
        compose.onRoot().performTouchInput { click(saucer.center) }
        compose.mainClock.advanceTimeByFrame()

        assertEquals(favorites.map { it.label }, appRowLabels())
        assertNotNull(state.saucerAt())
    }

    @Test
    fun `with a double tap that locks, two taps on the saucer still lock the screen`() {
        var locked = 0
        val (state, saucer) = showSaucer(onLock = { locked++ }, gestures = Gestures(doubleTap = GestureAction.Lock))

        compose.onRoot().performTouchInput { doubleClick(saucer.center) }
        compose.mainClock.advanceTimeByFrame()

        assertEquals(1, locked)
        assertNotNull(state.saucerAt())
    }

    @Test
    fun `the saucer takes its tap before Your day, a tap beside it opens it`() {
        var days = 0
        val (state, saucer) = showSaucer(onSkyTap = { days++ })

        compose.onRoot().performTouchInput { click(saucer.center) }
        compose.mainClock.advanceTimeByFrame()
        assertNull(state.saucerAt(), "zipping away")
        assertEquals(0, days)

        compose.onRoot().performTouchInput { click(saucer.center - Offset(0f, saucer.height * 3)) }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(1, days)
    }

    // "Your day" (#101) on a tap on empty sky.

    /** Empty sky under the favorites, as in the gesture tests. */
    private fun tapSky() = compose.onRoot().performTouchInput { click(Offset(width * 0.5f, height * 0.6f)) }

    @Test
    fun `a tap on empty sky opens Your day on the favorites, and nothing else`() {
        var days = 0
        var settingsOpened = 0
        val opened = mutableListOf<String>()
        show(
            favorites = favorites,
            onAppClick = { opened += it.label },
            onOpenSettings = { settingsOpened++ },
            onSkyTap = { days++ },
        )

        tapSky()

        assertEquals(1, days)
        assertEquals(emptyList(), opened)
        assertEquals(0, settingsOpened)
        assertEquals(favorites.map { it.label }, appRowLabels())
        // A tap on an app is still the app's.
        compose.onNodeWithContentDescription("Signal").performClick()
        assertEquals(listOf("Signal"), opened)
        assertEquals(1, days)
    }

    @Test
    fun `from the list of all apps a tap on the sky goes back to the favorites first`() {
        var days = 0
        show(favorites = favorites, onSkyTap = { days++ })
        tapRail("S")
        assertInOrder(allLabels, appRowLabels())

        compose.onRoot().performTouchInput { click(Offset(width / 2f, height * 0.15f)) }

        assertEquals(favorites.map { it.label }, appRowLabels())
        assertEquals(0, days)
        tapSky()
        assertEquals(1, days)
    }

    @Test
    fun `while the favorites are reordered or something covers home a tap on the sky opens nothing`() {
        var days = 0
        show(favorites = favorites, onSkyTap = { days++ })
        openMenu("Signal")
        compose.onNodeWithText("Reorder favorites", substring = true).performClick()

        tapSky()

        assertEquals(0, days)
        compose.onNodeWithText("► DONE").assertIsDisplayed().performClick()
        Snapshot.withMutableSnapshot { covered = true }
        tapSky()
        assertEquals(0, days)
        Snapshot.withMutableSnapshot { covered = false }
        tapSky()
        assertEquals(1, days)
    }

    @Test
    fun `a double tap keeps its gesture and a long press the settings, a single tap opens Your day`() {
        var days = 0
        var locked = 0
        var settingsOpened = 0
        show(
            favorites = favorites,
            gestures = Gestures(doubleTap = GestureAction.Lock),
            onLock = { locked++ },
            onOpenSettings = { settingsOpened++ },
            onSkyTap = { days++ },
        )

        compose.onRoot().performTouchInput { doubleClick(Offset(width * 0.5f, height * 0.6f)) }
        assertEquals(1, locked)
        compose.onRoot().performTouchInput { longClick(Offset(width * 0.5f, height * 0.6f)) }
        assertEquals(1, settingsOpened)
        assertEquals(0, days)

        // After the double tap's wait, as single taps are while a double tap has an action.
        tapSky()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals(1, days)
        assertEquals(1, locked)
    }

    @Test
    fun `TalkBack can open Your day, which empty sky can't offer it`() {
        var days = 0
        show(favorites = favorites, onSkyTap = { days++ })

        val action =
            compose
                .onNode(hasPaneTitle("Home screen"))
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .single { it.label == "Your day" }
        compose.runOnIdle { action.action() }

        assertEquals(1, days)
    }

    @Test
    fun `without Your day a tap on the sky does what it always did`() {
        show(favorites = favorites)

        tapSky()

        assertEquals(favorites.map { it.label }, appRowLabels())
        compose
            .onNode(hasPaneTitle("Home screen"))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions))
    }

    @Test
    fun `screenshot the saucer on home`() {
        showSaucer()

        compose.onRoot().captureRoboImage("HomeScreen_moving_sky_ufo.png")
    }

    @Test
    fun `screenshot a rainbow and birds on home after the rain`() {
        compose.mainClock.autoAdvance = false
        val day =
            SkyScene(
                time = SkyTime.Day,
                weather = SkyWeather.PartlyCloudy,
                rainJustStopped = true,
                season = SkySeason.Spring,
                lively = true,
                seed = 5,
            )
        show(favorites = favorites, movingSky = day, movingSkyState = MovingSkyState(initialStep = 1_000))
        // The rainbow fades in over 5 seconds.
        compose.mainClock.advanceTimeBy(6_000)

        compose.onRoot().captureRoboImage("HomeScreen_moving_sky_rainbow.png")
    }

    @Test
    fun `screenshot a world over the sky behind the favorites (#303)`() {
        show(favorites = favorites, backdrop = BackdropScene(BackdropWorld.PirateIsland), withHeader = true)

        compose.onRoot().captureRoboImage("HomeScreen_backdrop_pirate_island.png")
    }

    @Test
    fun `screenshot the tentacle cartoon on home at night, with the moving sky (#303)`() {
        show(
            favorites = favorites,
            movingSky = night,
            movingSkyState = MovingSkyState(initialStep = 600),
            backdrop = BackdropScene(BackdropWorld.TentacleCartoon),
        )

        compose.onRoot().captureRoboImage("HomeScreen_backdrop_tentacle_cartoon.png")
    }

    // The background further back (#346): the sky, its world and the moving sky fade, the names, clock and pet don't.

    @Test
    fun `screenshot home's background at full strength (#346)`() = screenshotStrength(1f, "full")

    @Test
    fun `screenshot home's background at half strength (#346)`() = screenshotStrength(0.5f, "half")

    @Test
    fun `screenshot home's background at its faintest strength (#346)`() = screenshotStrength(0.25f, "faint")

    private fun screenshotStrength(
        strength: Float,
        name: String,
    ) {
        show(
            favorites = favorites,
            movingSky = night,
            movingSkyState = MovingSkyState(initialStep = 600),
            backdrop = BackdropScene(BackdropWorld.PirateIsland),
            withHeader = true,
            backgroundStrength = strength,
        )
        petSlot = pet(PetMood.Happy, PetSkin.Ember)
        compose.onRoot().captureRoboImage("HomeScreen_background_strength_$name.png")
    }

    @Test
    fun `screenshot the moving sky on home at night`() {
        show(favorites = favorites, movingSky = night, movingSkyState = MovingSkyState(initialStep = 600))

        compose.onRoot().captureRoboImage("HomeScreen_moving_sky.png")
    }

    // The day on the sky (#101)

    @Test
    fun `screenshot a busy half hour on home, only the day on the sky`() {
        // "Reacts to your day" without the moving sky: one still picture, no frame loop.
        compose.mainClock.autoAdvance = false
        val state = MovingSkyState()
        val still = SkyScene(time = SkyTime.Day, clouds = false, nightSky = false, still = true, seed = 5)
        show(favorites = favorites, movingSky = still, movingSkyState = state, skyHabit = SkyHabit(3, storm = true))
        compose.mainClock.advanceTimeBy(3_000)
        assertEquals(0, state.step)

        compose.onRoot().captureRoboImage("HomeScreen_world_busy.png")
    }

    @Test
    fun `screenshot a calm evening on home, starry over the calm moving sky`() {
        val calm = SkyScene(time = SkyTime.Night, moonPhase = 0.3f, seed = 5)
        show(
            favorites = favorites,
            movingSky = calm,
            movingSkyState = MovingSkyState(initialStep = 600),
            skyHabit = SkyHabit(0, starry = true),
        )

        compose.onRoot().captureRoboImage("HomeScreen_world_starry.png")
    }

    // The pixel pet (#94)

    private fun pet(
        mood: PetMood = PetMood.Happy,
        skin: PetSkin = PetSkin.Ember,
    ): @Composable ((Int) -> PetLane.Span, Boolean) -> Unit =
        { lane, paused ->
            HomePet(mood, skin.petColors(), "Pixel", still = true, lane = lane, paused = paused)
        }

    private fun petNode() = compose.onNodeWithContentDescription("Pixel, your pixel pet")

    @Test
    fun `the pet sits with the favorites only - not in the list of all apps, while reordering or in the search`() {
        show(favorites = favorites, pet = pet())
        petNode().assertIsDisplayed()

        tapRail("M")
        petNode().assertDoesNotExist()
        compose.onNodeWithText("◄ BACK").performClick()
        petNode().assertIsDisplayed()

        openMenu("Signal")
        compose.onNodeWithText("Reorder favorites", substring = true).performClick()
        petNode().assertDoesNotExist()
        compose.onNodeWithText("► DONE").performClick()
        petNode().assertIsDisplayed()

        openSearch()
        petNode().assertDoesNotExist()
    }

    @Test
    fun `the pet stands under the icons, and Search stays where it is`() {
        show(favorites = favorites)
        val alone = searchButton().fetchSemanticsNode().boundsInRoot
        petSlot = pet()

        assertEquals(alone, searchButton().fetchSemanticsNode().boundsInRoot)
        // Centred under Signal's icon, on the same ground as the button.
        val pet = petNode().fetchSemanticsNode().boundsInRoot
        val icon = compose.onNodeWithText("Signal").fetchSemanticsNode().boundsInRoot
        assertEquals(icon.left, pet.left, 1f)
        assertEquals(alone.bottom, pet.bottom, 1f)
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `a tap on the pet says hello and doesn't open the search`() {
        show(favorites = favorites, pet = pet())

        petNode().performClick()

        compose.onNodeWithText("▲ SEARCH").assertIsDisplayed()
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test
    fun `without the search button the pet still has its place`() {
        show(favorites = favorites, gestures = Gestures(searchButton = false), pet = pet())

        petNode().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    private val petSpot = mutableIntStateOf(0)

    /** A pet that walks in the lane home gives it, standing [from] its pixels in. */
    private fun walkingPet(
        from: Int = 0,
        fromEnd: Boolean = false,
    ): @Composable ((Int) -> PetLane.Span, Boolean) -> Unit {
        petSpot.intValue = from
        return { lane, paused ->
            HomePet(
                PetMood.Happy,
                PetSkin.Ember.petColors(),
                "Pixel",
                still = false,
                lane = lane,
                fromEnd = fromEnd,
                spot = petSpot,
                paused = paused,
            )
        }
    }

    @Test
    fun `the pet walks before Search and never onto its label`() {
        compose.mainClock.autoAdvance = false
        show(favorites = favorites, pet = walkingPet(from = 10_000))
        compose.mainClock.advanceTimeByFrame()
        val label = compose.onNodeWithText("▲ SEARCH", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val icon = compose.onNodeWithText("Signal").fetchSemanticsNode().boundsInRoot

        // As far as it may go: still a gap before the label.
        val end = petNode().fetchSemanticsNode().boundsInRoot
        assertTrue(end.right <= label.left - 8 * compose.density.density + 0.5f, "$end, $label")
        assertTrue(end.left > icon.left)

        compose.mainClock.advanceTimeBy(8_000)

        val after = petNode().fetchSemanticsNode().boundsInRoot
        assertTrue(after.left < end.left && after.left >= icon.left - 0.5f, "$after")
        assertEquals(end.bottom, after.bottom, 0.5f)
    }

    @Test
    fun `without the search button it walks across the row, off the rail`() {
        compose.mainClock.autoAdvance = false
        show(favorites = favorites, gestures = Gestures(searchButton = false), pet = walkingPet(from = 10_000))
        compose.mainClock.advanceTimeByFrame()

        val end = petNode().fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        // Past the middle, and the rail's touch area (its letters and the strip by the edge) stays free.
        val rail = (Rail.WIDTH + Rail.MIN_INSET).value * compose.density.density
        assertTrue(end.left > screen.width / 2, "$end")
        assertTrue(end.right <= screen.right - rail, "$end")
    }

    @Test
    fun `right to left the pet walks in the mirrored lane, before Search`() {
        compose.mainClock.autoAdvance = false
        show(favorites = favorites, pet = walkingPet(from = 10_000), direction = LayoutDirection.Rtl)
        compose.mainClock.advanceTimeByFrame()
        val label = compose.onNodeWithText("▲ SEARCH", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val icon = compose.onNodeWithText("Signal").fetchSemanticsNode().boundsInRoot

        val end = petNode().fetchSemanticsNode().boundsInRoot
        assertTrue(end.left >= label.right, "$end, $label")
        assertTrue(end.right < icon.right)
    }

    @Test
    fun `placed at the end it walks after Search up to the margin`() {
        compose.mainClock.autoAdvance = false
        show(favorites = favorites, pet = walkingPet(fromEnd = true), petPlace = PetPlace(fromEnd = true))
        compose.mainClock.advanceTimeByFrame()
        val label = compose.onNodeWithText("▲ SEARCH", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot

        val first = petNode().fetchSemanticsNode().boundsInRoot
        assertTrue(first.left > label.right && first.right <= screen.right, "$first, $label")

        compose.mainClock.advanceTimeBy(8_000)

        val after = petNode().fetchSemanticsNode().boundsInRoot
        assertTrue(
            after.left < first.left && after.left >= label.right + 8 * compose.density.density - 0.5f,
            "$after, $first, $label",
        )
    }

    @Test
    fun `raised or lowered as chosen, it stays where it stands along the row`() {
        show(favorites = favorites, pet = pet())
        val usual = petNode().fetchSemanticsNode().boundsInRoot

        placeSlot = PetPlace(lift = 8.dp)
        val raised = petNode().fetchSemanticsNode().boundsInRoot
        placeSlot = PetPlace(lift = (-4).dp)
        val lowered = petNode().fetchSemanticsNode().boundsInRoot

        val dp = compose.density.density
        assertEquals(usual.bottom - 8 * dp, raised.bottom, 0.5f)
        assertEquals(usual.bottom + 4 * dp, lowered.bottom, 0.5f)
        assertEquals(usual.left, raised.left, 0.5f)
    }

    @Test
    fun `edges set by hand let it walk only between them`() {
        compose.mainClock.autoAdvance = false
        val dp = compose.density.density
        show(favorites = favorites, pet = walkingPet(from = 10_000), gestures = Gestures(searchButton = false))
        compose.mainClock.advanceTimeByFrame()

        fun bounds(place: PetPlace) =
            run {
                Snapshot.withMutableSnapshot { placeSlot = place }
                compose.mainClock.advanceTimeByFrame()
                petNode().fetchSemanticsNode().boundsInRoot
            }
        // As usual first, standing at the far end of its lane.
        val usual = bounds(PetPlace())
        // There: as far from the row's end as the edge says, in whole pixels of its own.
        val forty = bounds(PetPlace(endEdge = 40.dp))
        val eighty = bounds(PetPlace(endEdge = 80.dp))
        assertEquals(40 * dp, forty.right - eighty.right, compose.density.petPixel().toFloat(), "$usual $forty $eighty")
        // At its start: right at the edge.
        petSpot.intValue = 0
        assertEquals(60 * dp, bounds(PetPlace(startEdge = 60.dp, endEdge = 80.dp)).left, 1f)
    }

    @Test
    fun `screenshot the pet on a walk, facing left`() {
        compose.mainClock.autoAdvance = false
        show(favorites = favorites, pet = walkingPet(from = 10_000))
        compose.mainClock.advanceTimeByFrame()
        // Its blink, then three steps of its walk back towards the start.
        compose.mainClock.advanceTimeBy(1_650 + 2 * PetAnimation.HAPPY_PACE + 50)

        compose.onRoot().captureRoboImage("HomeScreen_pet_walking.png")
    }

    // One test per mood: a changed picture doesn't hide the ones after it.
    @Test
    fun `screenshot the pet happy on home`() = screenshotPet(PetMood.Happy, PetSkin.Ember, "happy")

    @Test
    fun `screenshot the pet sleepy on home`() = screenshotPet(PetMood.Sleepy, PetSkin.Plum, "sleepy")

    @Test
    fun `screenshot the pet resting on home`() = screenshotPet(PetMood.Resting, PetSkin.Mint, "resting")

    @Test
    fun `screenshot the pet tired on home`() = screenshotPet(PetMood.Tired, PetSkin.Snow, "tired")

    @Test
    fun `screenshot the pet charging on home`() = screenshotPet(PetMood.Charging, PetSkin.Ember, "charging")

    private fun screenshotPet(
        mood: PetMood,
        skin: PetSkin,
        name: String,
    ) {
        show(favorites = favorites)
        petSlot = pet(mood, skin)
        compose.onRoot().captureRoboImage("HomeScreen_pet_$name.png")
    }

    @Test
    fun `what the pet found lies at the end of its lane, before Search, and a tap picks it up`() {
        var picked = 0
        show(favorites = favorites)
        petSlot = { lane, paused ->
            PetFind(FindKind.Shell, lane, onPickUp = { picked++ })
            HomePet(PetMood.Happy, PetSkin.Ember.petColors(), "Pixel", still = true, lane = lane, paused = paused)
        }
        val find = compose.onNodeWithContentDescription("Found: Shell")
        val label = compose.onNodeWithText("▲ SEARCH", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val bounds = find.fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.right <= label.left, "$bounds, $label")
        assertTrue(bounds.left > petNode().fetchSemanticsNode().boundsInRoot.right)
        compose.onRoot().captureRoboImage("HomeScreen_pet_find.png")

        find.performClick()
        assertEquals(1, picked)
    }

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    @Suppress("unused")
    class FakeStatusBar {
        fun expandNotificationsPanel() = Unit
    }

    @Suppress("unused")
    class FailingStatusBar {
        fun expandNotificationsPanel(): Unit = throw SecurityException("no EXPAND_STATUS_BAR")
    }

    @Suppress("unused")
    class FakeQuickSettings(
        private val fails: Boolean = false,
    ) {
        val pulled = mutableListOf<String>()

        fun expandNotificationsPanel() {
            pulled += "shade"
        }

        fun expandSettingsPanel() {
            if (fails) throw SecurityException("no EXPAND_STATUS_BAR")
            pulled += "settings"
        }
    }

    /** Maps, which can't be opened: removed while home showed it. */
    private fun failingSource() =
        FakeAppSource(listOf(launcherApp("Maps"))).apply { startFailure = ActivityNotFoundException("removed") }

    /** Maps and Signal; records how they were started. */
    private fun twoApps() = FakeAppSource(listOf(launcherApp("Maps"), launcherApp("Signal")))

    @Test
    fun `a pull ends when another finger opens the list of all apps on the rail`() {
        show(favorites = favorites)
        holdPull(400f)
        assertEquals(1, compose.onAllNodes(hasSetTextAction(), useUnmergedTree = true).fetchSemanticsNodes().size)

        val rail = railBounds()
        compose.onRoot().performTouchInput { down(1, rail.center) }
        compose.waitForIdle()
        compose.onRoot().performTouchInput {
            up(1)
            up(0)
        }

        backButton().assertExists()
        compose.onAllNodes(hasSetTextAction(), useUnmergedTree = true).assertCountEquals(0)
        backButton().performClick()
        assertEquals(1, iconsShown("Signal"))
    }
}

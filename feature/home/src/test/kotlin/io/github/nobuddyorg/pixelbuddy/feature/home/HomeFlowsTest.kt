package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.espresso.Espresso
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeFavorite
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.ListItem
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSlot
import io.github.nobuddyorg.pixelbuddy.core.data.lock.ScreenLock
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.rail.GroupsOnRail
import io.github.nobuddyorg.pixelbuddy.core.rail.Rail
import io.github.nobuddyorg.pixelbuddy.core.rail.RailEntry
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppSource
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppUsage
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.flowLabel
import io.github.nobuddyorg.pixelbuddy.core.testing.releasedText
import io.github.nobuddyorg.pixelbuddy.core.testing.shortcutsOf
import io.github.nobuddyorg.pixelbuddy.core.weather.HttpGet
import io.github.nobuddyorg.pixelbuddy.core.weather.OpenMeteoClient
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherCache
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import kotlin.test.fail

/**
 * Home's main flows under real settings (#295): each flow runs once per [FlowProfile], driving [HomeRoute] with the
 * profile's settings in the settings store (a released file read as the app reads it) and the shared fakes. Most of home's tests show one thing with the
 * default settings; a mix of settings and a touch that changes the view while the finger is still down is what broke
 * the rail in v1.15.0 (a sideways swipe set, the letters only while touched), so these flows run every interaction
 * with every profile. A flow that has nothing to do in a profile (no sideways swipe set, say) is skipped there and
 * says why. Every failure names the profile, in the test's name and in its message.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = S24)
class HomeFlowsTest(
    profileName: String,
) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun profiles(): List<Array<Any>> = FlowProfiles.names.map { arrayOf(it) }
    }

    private val profile = FlowProfiles.named(profileName)

    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private lateinit var settings: SettingsRepository
    private lateinit var repository: AppRepository
    private lateinit var source: FakeAppSource

    /** The settings pages opened, in order: null for the settings themselves, else the page asked for. */
    private val settingsOpened = mutableListOf<HomeSettingsPage?>()
    private val screenLock = FakeScreenLock()
    private var media: FakeMedia? = null

    /** Home as the profile sets it up, once it shows the favorites. */
    private fun show() {
        // A released file is read as the app reads it, by the settings store; other settings are stored through it.
        val file = File(folder.root, "settings.json")
        profile.file?.let { file.writeText(releasedText(it)) }
        settings = SettingsRepository.create(file, TestIo + storeJob)
        profile.settings?.let { profileSettings -> runBlocking { settings.update { profileSettings } } }
        // Shortcuts for the favorite shortcut of "everything on" (#265); the other profiles pin none.
        source = FakeAppSource(profile.apps).apply { shortcuts = shortcutsOf(flowLabel(6), "new" to "New message") }
        repository = AppRepository(source, settings, dispatcher = TestIo)
        // Offline: the weather comes from a canned answer, never the network.
        val weather =
            WeatherRepository(
                settings.weather,
                OpenMeteoClient(HttpGet { """{"current":{"temperature_2m":4.4,"weather_code":3,"is_day":1}}""" }),
                WeatherCache(File(folder.root, "weather.json")),
                { null },
                io = TestIo,
            )
        val clock = MutableClock(FlowNow)
        val usage = FakeAppUsage(used = mapOf("com.example.app4" to Duration.ofMinutes(10)))
        media = profile.song?.let(::FakeMedia)
        val cartridgeSlot = CartridgeSlot(settings, clock = clock)
        compose.setContent {
            val density = LocalDensity.current
            // The stored look, as the app passes it; the theme made from it (colours, font, the sky) is the app
            // module's and not part of these flows.
            val appearance by settings.appearance.collectAsState(initial = null)
            val look = appearance ?: return@setContent
            CompositionLocalProvider(
                LocalLayoutDirection provides if (profile.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                LocalDensity provides Density(density.density, profile.fontScale),
            ) {
                HomeRoute(
                    repository,
                    settings,
                    icons,
                    onOpenSettings = { settingsOpened += null },
                    onOpenSettingsAt = { settingsOpened += it },
                    weather = weather,
                    appearance = look,
                    screenLock = screenLock,
                    mediaPlayback = media,
                    appUsage = usage,
                    cartridgeSlot = cartridgeSlot,
                    clock = clock,
                )
            }
        }
        compose.waitForIdle()
        expect(!settings.replacedUnreadable) { "home couldn't read the settings file" }
        // What the profile sets up shows, so a flow never passes for want of it.
        val missing = home.favoriteItems.map { it.label }.filterNot { shows(it, substring = true) }
        expect(onFavorites() && missing.isEmpty()) { "home doesn't show the favorites $missing" }
        expect(!stored.pet.shownIn(stored.world) || shows("your pixel pet", substring = true)) { "no pet" }
        expect(profile.song == null || shows(profile.song.title, substring = true)) { "no music controls" }
    }

    // What home stores and shows, read as the flows go.

    private val stored: Settings get() = runBlocking { settings.settings.first() }

    private val home: HomeApps get() = runBlocking { repository.home.first() }

    /** Fails with the profile and [what] unless [condition]. */
    private fun expect(
        condition: Boolean,
        what: () -> String,
    ) {
        if (!condition) fail("[$profile] ${what()}")
    }

    /** Skips the flow in this profile, saying [why]. */
    private fun skipUnless(
        condition: Boolean,
        why: String,
    ) = assumeTrue("[$profile] $why", condition)

    private fun shows(
        description: String,
        substring: Boolean = false,
    ) = compose.onAllNodes(hasContentDescription(description, substring)).fetchSemanticsNodes().isNotEmpty()

    private fun rail() = compose.onNodeWithContentDescription("Alphabet")

    /** What the rail marks: "Favorites" on the favorites, a section in the list of all apps, nothing in the search. */
    private fun railState(): String? {
        compose.waitForIdle()
        val nodes = compose.onAllNodes(hasContentDescription("Alphabet")).fetchSemanticsNodes()
        return nodes.singleOrNull()?.config?.getOrNull(SemanticsProperties.StateDescription)
    }

    private fun onFavorites() = railState() == "Favorites"

    private fun inAllApps() = railState().let { it != null && it != "Favorites" && it.isNotEmpty() }

    private fun searchOpen(): Boolean {
        compose.waitForIdle()
        return compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
    }

    // The rail, from the sections home shows.

    private fun railEntries(): List<RailEntry> {
        val sections = home.sections.map { it.key }
        return Rail.entries(sections.toSet(), stored.appearance.railOnlyLettersWithApps, GroupsOnRail.of(sections))
    }

    /** The rail's letters (and #) with apps, top to bottom. */
    private fun letters() = railEntries().filter { it.active && it.key != Rail.FAVORITES && it.key != Rail.GROUPS }

    /** The middle of [key]'s cell, in the rail's coordinates. */
    private fun TouchInjectionScope.railY(
        key: String,
        entries: List<RailEntry>,
    ) = (entries.indexOfFirst { it.key == key } + 0.5f) * height / entries.size

    // Apps the flows can open: in the main profile, not hidden, paused by a focus, limited or waiting before opening.

    private fun plain(app: LauncherApp): Boolean {
        val s = stored
        return app.isMainProfile && app.key !in s.hidden && app.key !in s.focus.apps &&
            app.key !in s.timeLimits.apps && app.key !in s.launchPause.apps
    }

    private fun plainFavorite(): LauncherApp? =
        home.favoriteItems
            .filterIsInstance<HomeFavorite.App>()
            .map { it.app }
            .firstOrNull(::plain)

    /** The label the fake source has for [key], which it records when it starts the app: not the user's own (#99). */
    private fun installedLabel(key: AppKey): String? = profile.apps.firstOrNull { it.key == key }?.label

    /** Empty sky above the clock: only home's own taps and presses are there. */
    private fun TouchInjectionScope.sky() = Offset(centerX, 12 * density)

    /** The floating button (#382): the one button that has a swipe up or a long press of its own there. */
    private fun button() = compose.onNodeWithTag(FLOATING_BUTTON_TAG)

    // A gesture and what it did.

    private fun perform(gesture: Gesture) {
        when (gesture) {
            Gesture.SwipeUp -> {
                compose.onRoot().performTouchInput { swipeUp(startY = height * 0.2f, endY = height * 0.05f) }
            }

            Gesture.SwipeDown -> {
                compose.onRoot().performTouchInput { swipeDown(startY = height * 0.1f, endY = height * 0.4f) }
            }

            // Across the first favorite: a swipe there is the swipe, not a tap (#96).
            Gesture.SwipeLeft, Gesture.SwipeRight -> {
                val first = home.favoriteItems.first().label
                compose.onAllNodes(hasContentDescription(first))[0].performTouchInput {
                    val from = Offset(width * 0.8f, centerY)
                    val to = Offset(width * 0.2f, centerY)
                    if (gesture == Gesture.SwipeLeft) swipe(from, to, 300) else swipe(to, from, 300)
                }
            }

            Gesture.LongPress -> {
                compose.onRoot().performTouchInput { longClick(sky()) }
            }

            Gesture.DoubleTap -> {
                compose.onRoot().performTouchInput { doubleClick(sky()) }
                // With a triple tap set, two taps count once no third comes.
                compose.mainClock.advanceTimeBy(1_000)
            }

            Gesture.TripleTap -> {
                compose.onRoot().performTouchInput {
                    click(sky())
                    advanceEventTime(100)
                    click(sky())
                    advanceEventTime(100)
                    click(sky())
                }
            }

            Gesture.ButtonTap -> {
                button().performTouchInput { click() }
            }

            Gesture.ButtonSwipeUp -> {
                button().performTouchInput { swipeUp(startY = centerY, endY = centerY - 2 * height) }
            }

            Gesture.ButtonLongPress -> {
                button().performTouchInput { longClick() }
            }
        }
        compose.waitForIdle()
    }

    /** Performs [gesture], checks it did what the profile's settings say, and goes back to the favorites. */
    private fun performAndCheck(gesture: Gesture) {
        val gestures = stored.gestures
        val action = gestures.action(gesture)
        val started = source.started.size
        val opened = settingsOpened.size
        val locks = screenLock.locks
        val powerMenus = screenLock.powerMenus
        val screenshots = screenLock.screenshots
        val recents = screenLock.recents
        perform(gesture)
        val what = "$gesture set to $action"
        when (action) {
            GestureAction.Nothing -> {
                expect(onFavorites() && source.started.size == started && settingsOpened.size == opened) {
                    "$what changed something"
                }
            }

            GestureAction.Search -> {
                expect(searchOpen()) { "$what didn't open the search" }
            }

            GestureAction.AllApps -> {
                expect(inAllApps()) { "$what didn't show the list of all apps" }
            }

            // Robolectric's status bar service takes the pull: home stays as it is (without one, the search opens).
            GestureAction.Notifications -> {
                expect(onFavorites() && !searchOpen() && source.started.size == started) {
                    "$what didn't leave home to the shade"
                }
            }

            // Likewise the quick settings (#382).
            GestureAction.QuickSettings -> {
                expect(onFavorites() && !searchOpen() && source.started.size == started) {
                    "$what didn't leave home to the quick settings"
                }
            }

            GestureAction.Settings -> {
                expect(settingsOpened.size == opened + 1) { "$what didn't open the settings" }
            }

            GestureAction.Lock -> {
                expect(screenLock.locks == locks + 1) { "$what didn't lock the screen" }
            }

            GestureAction.PowerMenu -> {
                expect(screenLock.powerMenus == powerMenus + 1) { "$what didn't open the power menu" }
            }

            GestureAction.Screenshot -> {
                expect(screenLock.screenshots == screenshots + 1) { "$what didn't take a screenshot" }
            }

            GestureAction.Recents -> {
                expect(screenLock.recents == recents + 1) { "$what didn't show the recent apps" }
            }

            // No profile has one of these; PhoneActionsTest shows what each does.
            GestureAction.Focus,
            GestureAction.NextCartridge,
            GestureAction.Flashlight,
            GestureAction.PlayPause,
            GestureAction.NextTrack,
            GestureAction.Volume,
            GestureAction.Internet,
            GestureAction.Camera,
            GestureAction.Alarms,
            GestureAction.Timers,
            GestureAction.Assistant,
            -> {
                fail("$what isn't checked here")
            }

            GestureAction.Cartridges -> {
                if (stored.cartridges.cartridges.isEmpty()) {
                    expect(settingsOpened.lastOrNull() == HomeSettingsPage.Cartridges) {
                        "$what without cartridges didn't open their settings"
                    }
                } else {
                    expect(paneShows("Cartridges")) { "$what didn't list the cartridges" }
                }
            }

            // These flows show no world (#303): the surprise has none to play, and home stays as it is (#332).
            GestureAction.Surprise -> {
                expect(onFavorites() && source.started.size == started && settingsOpened.size == opened) {
                    "$what changed something without a world"
                }
            }

            GestureAction.Group -> {
                val name = gestures.group(gesture)?.let { id -> stored.groups.group(id)?.name } ?: "Groups"
                expect(paneShows(name)) { "$what didn't open $name" }
                Espresso.pressBack()
                expect(!paneShows(name)) { "$name stayed open after Back" }
            }

            GestureAction.App -> {
                val app = gestures.app(gesture)?.let(::installedLabel)
                expect(app != null && source.started.drop(started) == listOf(app)) {
                    "$what didn't open $app: ${source.started.drop(started)}"
                }
            }
        }
        backToFavorites()
    }

    private fun paneShows(title: String) =
        compose
            .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title))
            .fetchSemanticsNodes()
            .isNotEmpty()

    /** Back until home shows the favorites again, as after a gesture: the search, the list, a popup over home. */
    private fun backToFavorites() {
        repeat(3) {
            if (onFavorites() && !paneShows("Cartridges")) return
            Espresso.pressBack()
        }
        expect(onFavorites()) { "Back doesn't lead to the favorites" }
    }

    // The flows.

    @Test
    fun `a drag along the rail from the favorites goes on through several letters`() {
        show()
        val letters = letters().map { it.key }
        skipUnless(letters.size >= 3, "fewer than three letters with apps")
        val entries = railEntries()
        val (first, middle, last) = Triple(letters.first(), letters[letters.size / 2], letters.last())

        // The first letter opens the list of all apps under the finger (#295); the drag goes on from there.
        rail().performTouchInput {
            down(Offset(centerX, railY(first, entries)))
            moveTo(Offset(centerX, railY(middle, entries)))
        }
        expect(railState() == middle) { "the drag didn't reach $middle: ${railState()}" }
        rail().performTouchInput {
            moveTo(Offset(centerX, railY(last, entries)))
            up()
        }

        expect(railState() == last) { "the drag stopped at ${railState()} instead of going on to $last" }
        expect(compose.onAllNodes(hasText(last) and isHeading()).fetchSemanticsNodes().isNotEmpty()) {
            "the list of all apps doesn't show $last"
        }
    }

    @Test
    fun `a tap on a rail letter shows its apps, and Back the favorites`() {
        show()
        val letter = letters().firstOrNull()?.key
        skipUnless(letter != null, "no letter with apps")
        val entries = railEntries()

        rail().performTouchInput { click(Offset(centerX, railY(letter!!, entries))) }
        expect(inAllApps() && railState() == letter) { "the list of all apps doesn't show $letter: ${railState()}" }

        Espresso.pressBack()
        expect(onFavorites()) { "Back didn't lead to the favorites" }
    }

    @Test
    fun `a swipe up does what the settings say`() {
        show()
        performAndCheck(Gesture.SwipeUp)
    }

    @Test
    fun `a swipe down does what the settings say`() {
        show()
        performAndCheck(Gesture.SwipeDown)
    }

    @Test
    fun `a pull towards the search ends as another finger shows the list of all apps on the rail`() {
        show()
        skipUnless(stored.gestures.swipeUp == GestureAction.Search, "a swipe up doesn't open the search")
        val letter = letters().firstOrNull()?.key
        skipUnless(letter != null, "no letter with apps")
        val entries = railEntries()
        val cells = rail().fetchSemanticsNode().boundsInRoot
        val cell = cells.height / entries.size
        val onLetter = Offset(cells.center.x, cells.top + (entries.indexOfFirst { it.key == letter } + 0.5f) * cell)
        // A pull shows the search before it opens, but not to TalkBack yet.
        val field = { compose.onAllNodes(hasSetTextAction(), useUnmergedTree = true).fetchSemanticsNodes().size }

        compose.onRoot().performTouchInput {
            down(0, Offset(centerX, height * 0.2f))
            repeat(10) { moveBy(0, Offset(0f, -height * 0.015f)) }
        }
        compose.waitForIdle()
        expect(field() == 1) { "the pull doesn't show the search" }
        compose.onRoot().performTouchInput { down(1, onLetter) }
        compose.waitForIdle()
        compose.onRoot().performTouchInput {
            up(1)
            up(0)
        }

        expect(inAllApps() && field() == 0) { "home stays half under the search in the list of all apps" }
        backToFavorites()
    }

    @Test
    fun `sideways swipes do what the settings say`() {
        show()
        val gestures = stored.gestures
        skipUnless(
            gestures.swipeLeft != GestureAction.Nothing || gestures.swipeRight != GestureAction.Nothing,
            "no sideways swipe set: sideways drags across apps stay taps",
        )
        performAndCheck(Gesture.SwipeLeft)
        performAndCheck(Gesture.SwipeRight)
    }

    @Test
    fun `a long press, a double and a triple tap on the sky do what the settings say`() {
        show()
        performAndCheck(Gesture.LongPress)
        // Unset, they are a tap or two on the sky, which only leads back to the favorites.
        if (stored.gestures.doubleTap != GestureAction.Nothing) performAndCheck(Gesture.DoubleTap)
        if (stored.gestures.tripleTap != GestureAction.Nothing) performAndCheck(Gesture.TripleTap)
    }

    @Test
    fun `a tap, a swipe up and a long press on the floating button do what the settings say (#382)`() {
        show()
        skipUnless(stored.gestures.button.enabled, "no floating button")
        performAndCheck(Gesture.ButtonTap)
        performAndCheck(Gesture.ButtonSwipeUp)
        performAndCheck(Gesture.ButtonLongPress)
    }

    @Test
    fun `a long press on a favorite opens its menu, and its grip moves it in the reordered favorites`() {
        show()
        val favorites = home.favoriteItems
        skipUnless(favorites.size >= 3, "fewer than three favorites")
        val moved = favorites.first()
        skipUnless(moved is HomeFavorite.App, "the first favorite is a shortcut")
        val app = (moved as HomeFavorite.App).app

        compose.onAllNodes(hasContentDescription(app.label))[0].performTouchInput { longClick() }
        val reorder = hasText("Reorder favorites", substring = true)
        expect(
            compose.onAllNodes(reorder).fetchSemanticsNodes().isNotEmpty(),
        ) { "the menu of ${app.label} didn't open" }
        compose.onNode(reorder).performClick()
        val grip = compose.onNodeWithContentDescription("Move ${app.label}")
        val next = compose.onNodeWithContentDescription("Move ${favorites[1].label}")
        val row = next.fetchSemanticsNode().boundsInRoot.top - grip.fetchSemanticsNode().boundsInRoot.top

        // Two rows down in one drag: the rows swap under the finger as it goes.
        grip.performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, row * 2.2f / 10)) }
            up()
        }
        compose.onNodeWithText("► DONE").performClick()

        val order = stored.favoriteOrder
        expect(order.indexOf(FavoriteRef.App(app.key)) == 2) { "${app.label} isn't two places further down: $order" }
        expect(onFavorites() && shows(app.label)) { "Done didn't lead back to the favorites" }
    }

    @Test
    fun `the list of all apps scrolls to its end`() {
        show()
        val letter = letters().firstOrNull()?.key
        skipUnless(letter != null, "no letter with apps")
        val last =
            home.sections
                .last()
                .items
                .filterIsInstance<ListItem.App>()
                .lastOrNull()
                ?.entry
                ?.app
        skipUnless(last != null, "the last section has no apps")
        val entries = railEntries()
        rail().performTouchInput { click(Offset(centerX, railY(letter!!, entries))) }

        val list = compose.onNode(hasScrollToIndexAction())
        var swipes = 0
        while (!atEnd(list) && swipes++ < 30) list.performTouchInput { swipeUp() }

        expect(atEnd(list)) { "the list didn't get to its end in 30 swipes" }
        expect(inAllApps() && shows(last!!.label)) { "the end of the list doesn't show ${last?.label}" }
    }

    @Test
    fun `the music controls swipe aside and nothing else`() {
        show()
        val song = profile.song
        skipUnless(song != null, "no music playing")
        val track = "${song!!.title}, ${song.artist}"
        expect(shows(track)) { "the music controls don't show" }

        // Leftwards, the way a sideways swipe may open an app: the controls take it first (#103).
        compose.onNode(hasContentDescription(track)).performTouchInput {
            swipe(Offset(right - 1f, centerY), Offset(right - 500f, centerY), 300)
        }

        compose.waitForIdle()
        expect(media?.calls == listOf("hide") && !shows(track)) { "the controls didn't go: ${media?.calls}" }
        expect(source.started.isEmpty() && onFavorites()) { "the swipe did more than hide them: ${source.started}" }
    }

    private fun atEnd(list: SemanticsNodeInteraction): Boolean {
        compose.waitForIdle()
        val range = list.fetchSemanticsNode().config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
        return range == null || range.value() >= range.maxValue()
    }

    @Test
    fun `a tap on a favorite opens it`() {
        show()
        val app = plainFavorite()
        skipUnless(app != null, "no favorite that opens at once")

        compose.onAllNodes(hasContentDescription(app!!.label))[0].performClick()

        val opened = installedLabel(app.key)
        expect(source.started == listOf(opened)) { "${app.label} didn't open: ${source.started}" }
    }

    @Test
    fun `the search finds an app as it is typed and opens it`() {
        show()
        val gestures = stored.gestures
        skipUnless(
            gestures.showsSearchButton || gestures.swipeUp == GestureAction.Search,
            "the search opens only by TalkBack's action",
        )
        val app = home.apps.map { it.app }.lastOrNull { plain(it) && it.key !in stored.groups.apps }
        skipUnless(app != null, "no app that opens at once")

        if (gestures.showsSearchButton) compose.onNodeWithText("▲ SEARCH").performClick() else perform(Gesture.SwipeUp)
        expect(searchOpen()) { "the search didn't open" }
        compose.onNode(hasSetTextAction()).performTextInput(app!!.label)
        compose.onAllNodes(hasContentDescription(app.label))[0].performClick()

        val opened = installedLabel(app.key)
        expect(source.started == listOf(opened)) { "${app.label} didn't open from the search: ${source.started}" }
        expect(!searchOpen() && onFavorites()) { "the search stayed open after the app started" }
    }

    /** A lock service that is on and counts what it did. */
    private class FakeScreenLock : ScreenLock {
        var locks = 0
        var powerMenus = 0
        var screenshots = 0
        var recents = 0
        override val available = MutableStateFlow(true)

        override fun lock(): Boolean {
            locks++
            return true
        }

        override fun openPowerMenu(): Boolean {
            powerMenus++
            return true
        }

        override fun takeScreenshot(): Boolean {
            screenshots++
            return true
        }

        override fun openRecents(): Boolean {
            recents++
            return true
        }

        override fun settingsIntent() = android.content.Intent("test.LOCK_SETTINGS")
    }
}

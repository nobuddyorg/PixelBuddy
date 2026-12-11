package io.github.nobuddyorg.pixelbuddy

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppLabel
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.flowApp
import io.github.nobuddyorg.pixelbuddy.core.testing.flowKey
import io.github.nobuddyorg.pixelbuddy.core.testing.flowLabel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

/**
 * Cartridges across screens (#102, #295): made and changed in the settings, put in and taken out on home, with the
 * app's own wiring; home must show each cartridge, and the usual setup exactly as it was once it is out.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = FlowApp::class, qualifiers = S24)
class CartridgeFlowsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow = AppFlow(compose)

    /** The usual setup: five favorites, a group, a renamed app, the weather and a 24-hour clock, no sideways swipe. */
    private val usual =
        Settings(
            setup = SetupStep.Done,
            weather =
                WeatherSettings(
                    enabled = true,
                    place = WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41),
                ),
            favorites = (1..5).map(::flowKey),
            groups = GroupSettings(listOf(AppGroup("chats", "Chats", GroupIcon.Chat, (7..9).map(::flowKey)))),
            labels = listOf(AppLabel(flowKey(10), "Zebra Notes")),
        ).let { it.copy(appearance = it.appearance.copy(clockFormat = ClockFormat.TwentyFourHour)) }

    private fun favorites() = (1..10).map(::flowLabel).filter { flow.shows(it) }

    private fun weatherShows() = flow.shows("Cloudy", substring = true)

    private fun clock12h() = flow.showsText("AM") || flow.showsText("PM")

    /** A swipe to the left across the first favorite, as in home's own flows (#96). */
    private fun swipeLeft() {
        val first = flowApp(flow.stored.favorites.first()).label
        compose.onAllNodes(hasContentDescription(first))[0].performTouchInput {
            swipe(Offset(width * 0.8f, centerY), Offset(width * 0.2f, centerY), 300)
        }
        compose.waitForIdle()
    }

    /** On the gestures page: [gesture] opens [app], picked as the settings offer it. */
    private fun pickApp(
        gesture: String,
        app: String,
    ) {
        // Nothing, the search, the list of all apps, ...: the gesture's row goes round until the app picker opens.
        repeat(8) { if (!flow.showsText("OPEN AN APP")) flow.tap(gesture) }
        flow.waitFor("the app picker") { flow.showsText("OPEN AN APP") }
        // A long list: scrolled to the app first.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(app))
        flow.tap(app)
    }

    /** Taps the slot under the date and [choice] in its list ("Eject" or a cartridge's name). */
    private fun slot(choice: String) {
        val loaded = flow.stored.cartridges.current
        compose.onNodeWithContentDescription(loaded?.let { "Cartridge: ${it.label}" } ?: "No cartridge").performClick()
        compose.onNodeWithText("► $choice").performClick()
    }

    /** The settings, but for the cartridges' own bookkeeping and the apps waiting for their install. */
    private fun Settings.withoutCartridges() = copy(cartridges = CartridgeSettings())

    @Test
    fun `a cartridge made in the settings changes home while it is in, and out brings the usual setup back exactly`() {
        flow.store { usual }
        flow.openHome()
        assertEquals((1..5).map(::flowLabel), favorites())
        flow.waitFor("the weather") { weatherShows() }
        val before = flow.stored

        // A new cartridge, named Work, that also changes the gestures and everything else: it goes in at once, home looks as it did.
        flow.openSettings()
        flow.tap("Cartridges")
        flow.tap("► New cartridge")
        compose.onNode(hasSetTextAction()).performTextReplacement("Work")
        flow.tap("Gestures and search")
        flow.tap("Everything else")
        // While it is in, what is changed of its parts is kept in it: a favorite less, a 12-hour clock, swipe left.
        flow.closeSettings()
        flow.waitFor("Work in the slot") { flow.shows("Cartridge: Work") }
        assertEquals((1..5).map(::flowLabel), favorites())

        flow.openSettings()
        flow.tap("Favorites & hidden apps")
        compose.onNodeWithContentDescription("Remove ${flowLabel(5)} from favorites").performClick()
        flow.closeSettings()
        flow.openSettings()
        flow.tap("Clock & typography")
        flow.tap("Clock format")
        flow.closeSettings()
        flow.openSettings()
        flow.tap("Gestures")
        pickApp("Swipe left", flowLabel(11))
        flow.closeSettings()
        // The weather is one of everything else.
        flow.openSettings()
        flow.tap("Weather")
        flow.tap("Weather on home")
        flow.closeSettings()

        flow.waitFor("Work's changes on home") { favorites() == (1..4).map(::flowLabel) && !weatherShows() }
        flow.waitFor("a 12-hour clock") { clock12h() }
        swipeLeft()
        assertEquals(listOf(flowLabel(11)), flow.app.apps.started)

        // Out: the usual setup, exactly.
        slot("Eject")
        flow.waitFor("the slot empty") { flow.shows("No cartridge") }
        flow.waitFor("the usual favorites and the weather") { favorites() == (1..5).map(::flowLabel) && weatherShows() }
        assertEquals(false, clock12h())
        // Swipe left does nothing again: the drag across the first favorite is a tap on it.
        swipeLeft()
        assertEquals(listOf(flowLabel(11), flowLabel(1)), flow.app.apps.started)
        assertEquals(before.withoutCartridges(), flow.stored.withoutCartridges())

        // In again: as it was left.
        slot("Work")
        flow.waitFor("Work again") { favorites() == (1..4).map(::flowLabel) && clock12h() && !weatherShows() }
        swipeLeft()
        assertEquals(listOf(flowLabel(11), flowLabel(1), flowLabel(11)), flow.app.apps.started)
    }

    // Work changes the favorites and the gestures, Night only the look: a 12-hour clock.
    private val work =
        Cartridge(
            "00000000000000a1",
            "Work",
            CartridgeContent(
                apps = CartridgeApps(favorites = (6..8).map(::flowKey)),
                gestures = Gestures(swipeLeft = GestureAction.App, swipeLeftApp = flowKey(11)),
            ),
        )
    private val night =
        Cartridge(
            "00000000000000b2",
            "Night",
            CartridgeContent(
                look = CartridgeLook.of(usual.appearance.copy(clockFormat = ClockFormat.TwelveHour)),
            ),
        )

    @Test
    fun `switching from one cartridge to another, and what is changed meanwhile goes where the settings say`() {
        flow.store { usual.copy(cartridges = CartridgeSettings(list = listOf(work, night))) }
        flow.openHome()
        val before = flow.stored

        slot("Work")
        flow.waitFor("Work's favorites") { flow.shows("Cartridge: Work") && favorites() == (6..8).map(::flowLabel) }
        // Straight to Night: Work's favorites and gestures go, Night's look comes.
        slot("Night")
        flow.waitFor("Night in") { flow.shows("Cartridge: Night") && clock12h() }
        assertEquals((1..5).map(::flowLabel), favorites())
        assertEquals(before.gestures, flow.stored.gestures)

        // The slot's long press opens its settings, which say what is in and what Night changes.
        compose.onNodeWithContentDescription("Cartridge: Night").performTouchInput { longClick() }
        flow.openSettings(checkNotNull(flow.startedFromHome()))
        flow.waitFor("the cartridges' page") { flow.showsText("Night · in") }
        flow.tap("Night · in")
        flow.waitFor("Night's editor") { flow.showsText("It's in the slot.") }
        assertEquals(
            listOf(false, true, false, false),
            listOf("Favorites and hidden apps", "Look", "Gestures and search", "Everything else").map(::isOn),
        )
        // While Night is in: a 24-hour clock is the look, Night's part; swipe left is no part of it.
        flow.closeSettings()
        flow.openSettings()
        flow.tap("Clock & typography")
        while (flow.stored.appearance.clockFormat != ClockFormat.TwentyFourHour) flow.tap("Clock format")
        flow.closeSettings()
        flow.openSettings()
        flow.tap("Gestures")
        pickApp("Swipe left", flowLabel(12))
        flow.closeSettings()
        flow.waitFor("a 24-hour clock") { !clock12h() }
        swipeLeft()
        assertEquals(listOf(flowLabel(12)), flow.app.apps.started)

        // Out: Night keeps its 24-hour clock, the usual setup keeps swipe left.
        slot("Eject")
        flow.waitFor("the usual setup") { flow.shows("No cartridge") }
        swipeLeft()
        assertEquals(listOf(flowLabel(12), flowLabel(12)), flow.app.apps.started)
        assertEquals(
            before.copy(gestures = flow.stored.gestures).withoutCartridges(),
            flow.stored.withoutCartridges(),
        )
        slot("Work")
        flow.waitFor("Work again") { favorites() == (6..8).map(::flowLabel) }
        swipeLeft()
        assertEquals(listOf(flowLabel(12), flowLabel(12), flowLabel(11)), flow.app.apps.started)
        slot("Night")
        flow.waitFor("Night again") { flow.shows("Cartridge: Night") }
        assertEquals(false, clock12h())
        swipeLeft()
        assertEquals(
            flowLabel(12),
            flow.app.apps.started
                .last(),
        )
    }

    /** The toggle [title] in the settings is on. */
    private fun isOn(title: String): Boolean {
        val node = compose.onNodeWithText(title).performScrollTo().fetchSemanticsNode()
        return node.config.getOrNull(SemanticsProperties.ToggleableState) == ToggleableState.On
    }
}

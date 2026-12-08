package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSlot
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlaceFix
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlaceSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.WifiReading
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.WifiSource
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.LineSpace
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.headerLineSpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The cartridge slot under the date (#102): what is in, and the list to put another one in or eject it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class CartridgeTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    private val choices =
        listOf(CartridgeChoice("a", "Work"), CartridgeChoice("b", "Night"), CartridgeChoice("c", "Travel"))

    private val inserted = mutableListOf<String>()
    private var ejected = 0
    private var edited = 0

    /** The cartridge in the slot; changed by a test, as a switch would. */
    private var loaded by mutableStateOf<String?>("a")

    /** Where the letters stand in a line of the header's touch target, as the slot measured it. */
    private lateinit var lineSpace: LineSpace

    private fun showLine(
        align: Alignment.Horizontal = Alignment.Start,
        spaceAbove: Dp? = null,
        spaceBelow: Dp? = null,
        lineBelow: Boolean = false,
    ) = compose.setContent {
        lineSpace = headerLineSpace(PixelText.small)
        HeaderLines(Modifier.background(PixelBuddyColors.Navy).padding(32.dp), horizontalAlignment = align) {
            HomeHeader(
                LocalDateTime.of(2026, 11, 30, 10, 18),
                true,
                BatteryState(58, charging = false),
                {},
                {},
                align = align,
            )
            CartridgeLine(
                choices = choices,
                loaded = loaded,
                onInsert = { inserted += it },
                onEject = { ejected++ },
                onEdit = { edited++ },
                align = align,
                spaceAbove = spaceAbove,
                spaceBelow = spaceBelow,
            )
            // A line like the next event's.
            if (lineBelow) {
                Box(Modifier.heightIn(min = 48.dp).testTag(NEXT), contentAlignment = Alignment.CenterStart) {
                    BasicText("Dentist", style = PixelText.small.copy(color = PixelBuddyColors.Text))
                }
            }
        }
    }

    private fun pickerShows() = compose.onAllNodes(hasPaneTitle("Cartridges")).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `the name of the cartridge in shows, an empty slot says so, and each reads as one button`() {
        showLine()

        val node = compose.onNodeWithContentDescription("Cartridge: Work").fetchSemanticsNode().config
        assertEquals("Switch cartridge", node[SemanticsActions.OnClick].label)
        assertEquals("Open its settings", node[SemanticsActions.OnLongClick].label)

        loaded = null
        compose.onNodeWithContentDescription("No cartridge").assertIsDisplayed()
    }

    @Test
    fun `a tap lists every cartridge, the one in marked, and picking one puts it in and closes the list`() {
        showLine()

        compose.onNodeWithContentDescription("Cartridge: Work").performClick()
        compose.onNode(hasPaneTitle("Cartridges")).assertIsDisplayed()
        compose.onNodeWithText("► Work · in").assertIsDisplayed()
        compose.onNodeWithText("► Night").assertIsDisplayed()
        compose.onNodeWithText("► Travel").performClick()

        assertEquals(listOf("c"), inserted)
        assertEquals(false, pickerShows())
    }

    @Test
    fun `eject is offered while one is in, edit always, and Back closes the list`() {
        showLine()

        compose.onNodeWithContentDescription("Cartridge: Work").performClick()
        compose.onNodeWithText("► Eject").performClick()
        assertEquals(1, ejected)
        compose.onNodeWithContentDescription("Cartridge: Work").performClick()
        compose.onNode(hasPaneTitle("Cartridges")).assertIsDisplayed()
        Espresso.pressBack()
        compose.waitUntil(5_000) { !pickerShows() }
        compose.onNodeWithContentDescription("Cartridge: Work").performClick()
        compose.onNodeWithText("► Edit cartridges").performClick()
        assertEquals(1, edited)

        loaded = null
        compose.onNodeWithContentDescription("No cartridge").performClick()
        compose.onNodeWithText("► Eject").assertDoesNotExist()
        compose.onNodeWithText("► Edit cartridges").assertIsDisplayed()
        assertEquals(emptyList(), inserted)
    }

    @Test
    fun `a long press opens their settings`() {
        showLine()

        compose.onNodeWithContentDescription("Cartridge: Work").performTouchInput { longClick() }

        assertEquals(1, edited)
        assertEquals(false, pickerShows())
    }

    @Test
    fun `the slot and its list are accessible`() {
        showLine()
        compose.assertAccessible(48 * compose.density.density)
        compose.onNodeWithContentDescription("Cartridge: Work").performClick()
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `the space above and below the slot counts from the letters, as it shows`() {
        showLine(spaceAbove = 12.dp, spaceBelow = 20.dp, lineBelow = true)

        val slot = compose.onNodeWithContentDescription("Cartridge: Work").getBoundsInRoot()
        // Its touch target stays 48 dp, its letters centred in it like the date's.
        assertAbout(48.dp, slot.bottom - slot.top)
        assertAbout(12.dp, slot.top + lineSpace.aboveLetters - dateBaseline())
        val next = compose.onNodeWithTag(NEXT).getBoundsInRoot()
        assertAbout(20.dp, (next.top + lineSpace.aboveLetters) - (slot.bottom - lineSpace.belowLetters))
    }

    @Test
    fun `at 0 the slot touches the lines around it, and its touch target still takes a tap at its edge`() {
        showLine(spaceAbove = 0.dp, spaceBelow = 0.dp, lineBelow = true)

        val slot = compose.onNodeWithContentDescription("Cartridge: Work")
        val bounds = slot.getBoundsInRoot()
        assertAbout(0.dp, bounds.top + lineSpace.aboveLetters - dateBaseline())
        val next = compose.onNodeWithTag(NEXT).getBoundsInRoot()
        assertAbout(0.dp, (next.top + lineSpace.aboveLetters) - (bounds.bottom - lineSpace.belowLetters))
        slot.performTouchInput { click(Offset(centerX, height - 2f)) }
        compose.onNode(hasPaneTitle("Cartridges")).assertIsDisplayed()
    }

    @Test
    fun `screenshot the slot close to the date and the line below`() {
        showLine(spaceAbove = 4.dp, spaceBelow = 4.dp, lineBelow = true)
        compose.onRoot().captureRoboImage("HomeHeader_cartridge_spaced.png")
    }

    /** Where the date's letters stand, in the root. */
    private fun dateBaseline(): Dp {
        val date =
            compose.onNodeWithText(HeaderFormat.date(LocalDate.of(2026, 11, 30), Locale.US), useUnmergedTree = true)
        val results = mutableListOf<TextLayoutResult>()
        date
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return date.getBoundsInRoot().top + with(compose.density) { results.single().lastBaseline.toDp() }
    }

    /** Within a screen pixel: bounds are whole pixels. */
    private fun assertAbout(
        expected: Dp,
        actual: Dp,
    ) = assertTrue(abs((expected - actual).value) < 1f, "$actual instead of $expected")

    @Test
    fun `screenshot the slot`() {
        showLine()
        compose.onRoot().captureRoboImage("HomeHeader_cartridge.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the empty slot in German, centred`() {
        loaded = null
        showLine(align = Alignment.CenterHorizontally)
        compose.onNodeWithContentDescription("Keine Kassette").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeHeader_cartridge_empty_de.png")
    }

    // Robolectric doesn't draw popup windows where they are, so the list is captured on its own.
    private fun showPicker(content: @Composable () -> Unit) =
        compose.setContent { Box(Modifier.background(PixelBuddyColors.Navy).padding(16.dp)) { content() } }

    @Test
    fun `screenshot the list`() {
        showPicker { CartridgePickerContent(choices, loaded = "a", onInsert = {}, onEject = {}, onEdit = {}) }
        compose.onNode(hasPaneTitle("Cartridges")).captureRoboImage("CartridgePicker.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the list in German, with and without one in`() {
        showPicker {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                CartridgePickerContent(choices, loaded = "b", onInsert = {}, onEject = {}, onEdit = {})
                CartridgePickerContent(choices, loaded = null, onInsert = {}, onEject = {}, onEdit = {})
            }
        }
        compose.onNodeWithText("► Night · steckt").assertIsDisplayed()
        compose.onRoot().captureRoboImage("CartridgePicker_de.png")
    }

    // On home, with the stored settings and the real slot.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private val maps = app("Maps")
    private val signal = app("Signal")

    private val work =
        Cartridge("00000000000000a1", "Work", CartridgeContent(apps = CartridgeApps(favorites = listOf(signal.key))))
    private val night = Cartridge("00000000000000b2", "Night")

    private var resetKey by mutableIntStateOf(0)

    // Monday 30 November 2026, 10:00 in UTC.
    private val clock = MutableClock(Instant.parse("2026-11-30T10:00:00Z"))

    private fun showRoute(
        cartridges: CartridgeSettings = CartridgeSettings(list = listOf(work, night)),
        onSettingsAt: (HomeSettingsPage) -> Unit = {},
        lifecycle: LifecycleOwner? = null,
        wifi: WifiSource? = null,
        places: PlaceSource? = null,
    ): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), Dispatchers.IO + storeJob)
        runBlocking { settings.update { it.copy(favorites = listOf(maps.key), cartridges = cartridges) } }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides (lifecycle ?: LocalLifecycleOwner.current)) {
                HomeRoute(
                    AppRepository(TwoApps(), settings),
                    settings,
                    icons,
                    onOpenSettings = {},
                    resetKey = resetKey,
                    appearance = Appearance(clockFormat = ClockFormat.TwentyFourHour),
                    onOpenSettingsAt = onSettingsAt,
                    cartridgeSlot = CartridgeSlot(settings, clock = clock, wifi = wifi, places = places),
                    clock = clock,
                )
            }
        }
        compose.waitUntil { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        return settings
    }

    private fun shows(description: String) =
        compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()

    private fun hasContentDescription(description: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(description))

    @Test
    fun `a cartridge from the slot changes the favorites on home, and ejecting brings them back`() {
        val settings = showRoute()

        compose.waitUntil { shows("No cartridge") }
        assertEquals(true, shows("Maps"))
        compose.onNodeWithContentDescription("No cartridge").performClick()
        compose.onNodeWithText("► Work").performClick()

        compose.waitUntil { shows("Cartridge: Work") }
        compose.waitUntil { shows("Signal") && !shows("Maps") }
        assertEquals(listOf(signal.key), runBlocking { settings.settings.first().favorites })

        compose.onNodeWithContentDescription("Cartridge: Work").performClick()
        compose.onNodeWithText("► Work · in").assertIsDisplayed()
        compose.onNodeWithText("► Eject").performClick()

        compose.waitUntil { shows("No cartridge") && shows("Maps") }
        assertEquals(listOf(maps.key), runBlocking { settings.settings.first().favorites })
    }

    @Test
    fun `without cartridges home shows no slot`() {
        showRoute(CartridgeSettings())

        compose.onNodeWithContentDescription("Maps").assertIsDisplayed()
        assertEquals(false, shows("No cartridge"))
    }

    @Test
    fun `with the slot turned off home shows none either`() {
        showRoute(CartridgeSettings(list = listOf(work), showOnHome = false))

        compose.onNodeWithContentDescription("Maps").assertIsDisplayed()
        assertEquals(false, shows("No cartridge"))
    }

    @Test
    fun `a long press and Edit cartridges open the cartridges' settings, Home closes the list`() {
        val opened = mutableListOf<HomeSettingsPage>()
        showRoute(onSettingsAt = { opened += it })
        compose.waitUntil { shows("No cartridge") }

        compose.onNodeWithContentDescription("No cartridge").performTouchInput { longClick() }
        compose.onNodeWithContentDescription("No cartridge").performClick()
        compose.onNodeWithText("► Edit cartridges").performClick()
        assertEquals(listOf(HomeSettingsPage.Cartridges, HomeSettingsPage.Cartridges), opened)

        compose.onNodeWithContentDescription("No cartridge").performClick()
        compose.onNode(hasPaneTitle("Cartridges")).assertIsDisplayed()
        resetKey++
        compose.waitUntil { !pickerShows() }
    }

    @Test
    fun `a focus that started and ended while home was away lets the cartridge's focus in once home shows`() {
        val study =
            Cartridge("00000000000000c3", "Study", CartridgeContent(focus = FocusSettings(apps = setOf(signal.key))))
        val owner = TestLifecycle()
        val settings = showRoute(CartridgeSettings(list = listOf(work, study)), lifecycle = owner)
        compose.waitUntil { shows("No cartridge") }

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        // In Settings: a focus on Maps for 25 minutes, then Study, whose focus on Signal waits for it to end.
        runBlocking {
            settings.updateFocus { FocusMode.start(it.copy(apps = setOf(maps.key)), clock.instant(), 25) }
            CartridgeSlot(settings, clock = clock).insert(study.id)
        }
        assertEquals(emptySet(), stored(settings).cartridges.applied)
        clock.instant = clock.instant.plusSeconds(30 * 60)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }

        compose.waitUntil { stored(settings).focus.apps == setOf(signal.key) }
        assertEquals(setOf("Focus"), stored(settings).cartridges.applied)
    }

    @Test
    fun `while home is on screen, a cartridge's Wi-Fi puts it in, and out of sight nothing follows the Wi-Fi`() {
        val wifi = FakeWifi(WifiReading.Connected("Office"))
        val owner = TestLifecycle()
        val settings =
            showRoute(
                CartridgeSettings(list = listOf(work.copy(wifi = listOf("Office")), night)),
                lifecycle = owner,
                wifi = wifi,
            )

        compose.waitUntil { shows("Cartridge: Work") && shows("Signal") && !shows("Maps") }
        assertEquals(CartridgeCause.Wifi, stored(settings).cartridges.cause)

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.waitUntil { wifi.now.subscriptionCount.value == 0 }
        // Left the office while home was away: home takes Work out as it shows again.
        wifi.now.value = WifiReading.NotConnected
        assertEquals(work.id, stored(settings).cartridges.loaded)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }

        compose.waitUntil { shows("No cartridge") && shows("Maps") }
        assertEquals(null, stored(settings).cartridges.loaded)
    }

    @Test
    fun `as home comes on screen, a cartridge's place puts it in, and leaving takes it out the next time`() {
        val office = GeoPoint(52.52, 13.405)
        val here = FakePlace(office)
        val owner = TestLifecycle()
        val settings =
            showRoute(
                CartridgeSettings(list = listOf(work.copy(place = CartridgePlace(52.52, 13.405)), night)),
                lifecycle = owner,
                places = here,
            )

        compose.waitUntil { shows("Cartridge: Work") && shows("Signal") && !shows("Maps") }
        assertEquals(CartridgeCause.Place, stored(settings).cartridges.cause)

        // Left while home was away: Work comes out as home shows again.
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        here.at = GeoPoint(52.53, 13.405)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }

        compose.waitUntil { shows("No cartridge") && shows("Maps") }
        assertEquals(null, stored(settings).cartridges.loaded)
    }

    private fun stored(settings: SettingsRepository) = runBlocking { settings.settings.first() }

    /** Where the phone is, as a test sets it: a location Android remembers, never a new fix. */
    private class FakePlace(
        var at: GeoPoint,
    ) : PlaceSource {
        override fun canRead() = true

        override fun remembered() = PlaceFix(at, 30f)

        override suspend fun fresh(): PlaceFix? = null
    }

    /** The Wi-Fi the phone is on, as a test sets it; who follows it shows in its subscribers. */
    private class FakeWifi(
        first: WifiReading,
    ) : WifiSource {
        val now = MutableStateFlow(first)

        override fun readings(): Flow<WifiReading> = now
    }

    private class TestLifecycle : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }

    /** Maps and Signal. */
    private class TwoApps : AppSource {
        override fun loadApps() = listOf(app("Maps"), app("Signal"))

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

        override fun shortcuts(app: LauncherApp): AppShortcuts = AppShortcuts.Available(emptyList())

        override fun startShortcut(
            shortcut: AppShortcut,
            sourceBounds: Rect?,
        ) = Unit
    }

    private companion object {
        const val NEXT = "next-line"
    }
}

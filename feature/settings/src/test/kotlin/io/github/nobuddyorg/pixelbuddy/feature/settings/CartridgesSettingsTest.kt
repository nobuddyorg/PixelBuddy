package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePart
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings → Cartridges (#102). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class CartridgesSettingsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private fun key(name: String) = AppKey("pkg.$name", "pkg.$name.Main", 0)

    private val maps = key("maps")
    private val chat = key("chat")

    private val work =
        Cartridge(
            "00000000000000a1",
            "Work",
            CartridgeContent(
                apps = CartridgeApps(favorites = listOf(chat)),
                look = CartridgeLook(accent = Accent.Cyan, sky = Sky.Ocean),
            ),
        )
    private val night = Cartridge("00000000000000b2", "Night", CartridgeContent(look = CartridgeLook(sky = Sky.Night)))

    private val usual =
        Settings(
            favorites = listOf(maps),
            appearance = Appearance(accent = Accent.Orange, clockFormat = ClockFormat.TwentyFourHour),
        )

    private val settings = MutableStateFlow(usual)

    // Monday 30 November 2026, 10:00 in UTC.
    private val clock = Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneOffset.UTC)

    private var iconsChanged = 0

    private fun showRoute(
        startPage: SettingsPage = SettingsPage.Main,
        setContent: (@Composable () -> Unit) -> Unit = compose::setContent,
    ) = setContent {
        SettingsRoute(
            store = CrashReportStore(folder.root),
            appVersion = "1.2.3",
            settings = settings,
            onUpdate = { change -> settings.value = change(settings.value) },
            ioDispatcher = Dispatchers.Unconfined,
            startPage = startPage,
            onIconsChanged = { iconsChanged++ },
            clock = clock,
        )
    }

    /** Work and Night, Work in the slot. */
    private fun withWorkIn() {
        settings.value =
            usual.copy(cartridges = CartridgeSettings(list = listOf(work, night))).let {
                CartridgeSwitch.insert(it, work.id, clock.instant(), ZoneOffset.UTC)
            }
    }

    private fun open(title: String) = compose.onNodeWithText(title).performScrollTo().performClick()

    private val cartridges get() = settings.value.cartridges

    /** The main page's row for the cartridges says [summary]. */
    private fun assertRow(summary: String) {
        compose.onNodeWithText("Cartridges").performScrollTo()
        assertEquals(
            listOf("Cartridges", summary),
            compose
                .onNode(hasText("Cartridges") and hasClickAction())
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .map { it.text },
        )
    }

    @Test
    fun `cartridges are under behaviour, none yet, and nothing changes until one is made`() {
        showRoute()

        assertRow("None yet")
        open("Cartridges")
        compose.onNodeWithText("No cartridge: your usual setup").assertIsDisplayed()
        compose.onNodeWithText("No cartridges yet.").assertIsDisplayed()
        compose.onNodeWithText("► Eject").assertDoesNotExist()

        assertEquals(usual, settings.value)
    }

    @Test
    fun `save complete state makes a cartridge with every part, from home as it is`() {
        showRoute(SettingsPage.Cartridges)

        compose.onNodeWithText("► Save complete state").performScrollTo().performClick()

        val made = cartridges.current!!
        assertEquals("Cartridge 1", made.name)
        assertEquals(CartridgePart.entries.toSet(), made.parts)
        assertEquals(usual, settings.value.copy(cartridges = CartridgeSettings()))
        compose.onNodeWithText("It's in the slot.").assertIsDisplayed()
        compose.onNodeWithText("Everything else").performScrollTo().assertIsOn()
    }

    @Test
    fun `a new cartridge is a copy of home as it is, goes in at once, and its name can be changed`() {
        showRoute(SettingsPage.Cartridges)

        compose.onNodeWithText("► New cartridge").performScrollTo().performClick()

        val made = cartridges.current!!
        assertEquals("Cartridge 1", made.name)
        assertEquals(setOf(CartridgePart.Apps, CartridgePart.Look), made.parts)
        assertEquals(usual, settings.value.copy(cartridges = CartridgeSettings()))
        compose.onNodeWithText("It's in the slot.").assertIsDisplayed()
        // Its name takes the keyboard, selected: typing replaces it.
        compose.onNode(hasSetTextAction()).assertIsFocused()
        compose.mainClock.autoAdvance = false
        compose.onNode(hasSetTextAction()).performTextReplacement("Office")
        compose.mainClock.advanceTimeBy(100)
        // Not a write per letter.
        assertEquals("Cartridge 1", cartridges.current?.name)
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals("Office", cartridges.current?.name)
        // A blank name keeps the one it has.
        compose.onNode(hasSetTextAction()).performTextReplacement("  ")
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals("Office", cartridges.current?.name)
        // Done stores it at once, and so does leaving the page.
        compose.onNode(hasSetTextAction()).performTextReplacement("Lab")
        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals("Lab", cartridges.current?.name)
        compose.onNode(hasSetTextAction()).performTextReplacement("Office 2")
        compose.onNodeWithText("◄ Back").performClick()
        compose.mainClock.advanceTimeBy(100)
        assertEquals("Office 2", cartridges.current?.name)
        compose.mainClock.autoAdvance = true

        compose.onNodeWithText("Office 2 · in").assertIsDisplayed()
        compose.onNodeWithText("Favorites, Look").assertIsDisplayed()
        // The first number no cartridge is called by.
        compose.onNodeWithText("► New cartridge").performScrollTo().performClick()
        assertEquals("Cartridge 1", cartridges.current?.name)
        compose.onNodeWithText("◄ Back").performClick()
        compose.onNodeWithText("► New cartridge").performScrollTo().performClick()
        assertEquals(listOf("Office 2", "Cartridge 1", "Cartridge 2"), cartridges.list.map { it.name })
    }

    @Test
    fun `what a cartridge changes is switched on and off, the cartridge in changing home at once`() {
        withWorkIn()
        showRoute(SettingsPage.Cartridges)
        open("Work · in")

        compose.onNodeWithText("Look").performScrollTo().assertIsOn()
        compose.onNodeWithText("Icon style").performScrollTo().assertIsOff()
        compose.onNodeWithText("Look").performClick()
        assertEquals(Accent.Orange, settings.value.appearance.accent)
        assertEquals(listOf(chat), settings.value.favorites)
        assertEquals(setOf(CartridgePart.Apps), cartridges.current?.parts)

        settings.value = settings.value.copy(iconStyle = IconStyleSetting.of(IconPreset.Mono))
        compose.onNodeWithText("Icon style").performScrollTo().performClick()
        assertEquals(IconStyleSetting.of(IconPreset.Mono), cartridges.current?.content?.iconStyle)
        assertEquals(setOf(CartridgePart.Apps, CartridgePart.Icons), cartridges.appliedParts)
        // The style didn't change: nothing to render again.
        assertEquals(0, iconsChanged)

        listOf("Gestures and search", "Focus mode", "Time limits and waits").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsOff()
        }
    }

    @Test
    fun `a cartridge is put in and ejected from both pages, the icons render again for another style`() {
        withWorkIn()
        settings.value =
            settings.value.withCartridges { slot ->
                slot.withCartridge(
                    night.copy(content = night.content.copy(iconStyle = IconStyleSetting.of(IconPreset.Mono))),
                )
            }
        showRoute(SettingsPage.Cartridges)

        compose.onNodeWithText("Work").assertIsDisplayed()
        compose.onNodeWithText("► Eject").performClick()
        assertNull(cartridges.loaded)
        assertEquals(usual.favorites, settings.value.favorites)
        compose.onNodeWithText("No cartridge: your usual setup").assertIsDisplayed()

        open("Night")
        compose.onNodeWithText("► Put it in").performScrollTo().performClick()
        assertEquals(night.id, cartridges.loaded)
        assertEquals(Sky.Night, settings.value.appearance.sky)
        assertEquals(1, iconsChanged)
        compose.onNodeWithText("It's in the slot.").assertIsDisplayed()
        compose.onNodeWithText("► Eject").performScrollTo().performClick()
        assertNull(cartridges.loaded)
        assertEquals(2, iconsChanged)
        compose.onNodeWithText("► Put it in").assertIsDisplayed()
    }

    @Test
    fun `a cartridge's editor and its delete question survive a rotation (#250)`() {
        withWorkIn()
        val restoration = StateRestorationTester(compose)
        showRoute(SettingsPage.Cartridges, setContent = restoration::setContent)
        open("Work · in")

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("It's in the slot.").assertIsDisplayed()
        compose.onNodeWithText("► Delete cartridge").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Delete Work?").assertIsDisplayed()
        compose.onNodeWithText("► Keep").performClick()
        assertEquals(2, cartridges.list.size)
    }

    @Test
    fun `deleting asks first, Keep and Back keep it, Delete ejects it and goes back to the list`() {
        withWorkIn()
        showRoute(SettingsPage.Cartridges)
        open("Work · in")
        val delete = { compose.onNodeWithText("► Delete cartridge").performScrollTo().performClick() }

        delete()
        compose.onNodeWithText("Delete Work?").assertIsDisplayed()
        compose.onNodeWithText("► Keep").performClick()
        compose.onNodeWithText("Delete Work?").assertDoesNotExist()
        delete()
        Espresso.pressBack()
        compose.onNodeWithText("Delete Work?").assertDoesNotExist()
        // Still on the editor.
        compose.onNodeWithText("It's in the slot.").performScrollTo().assertIsDisplayed()
        assertEquals(2, cartridges.list.size)

        delete()
        compose.onNodeWithText("► Delete").performClick()

        assertEquals(listOf(night), cartridges.list)
        assertEquals(usual.copy(cartridges = CartridgeSettings(list = listOf(night))), settings.value)
        compose.onNodeWithText("YOUR CARTRIDGES").assertIsDisplayed()
    }

    @Test
    fun `opened from home it starts at the cartridges page, and the main page says which is in`() {
        withWorkIn()
        showRoute(SettingsPage.Cartridges)

        compose.onNodeWithText("IN THE SLOT").assertIsDisplayed()
        Espresso.pressBack()
        assertRow("Work is in · 2 cartridges")
        settings.value = settings.value.withCartridges { it.copy(loaded = null, applied = emptySet()) }
        assertRow("None in · 2 cartridges")
    }

    @Test
    fun `the slot on home can be turned off`() {
        withWorkIn()
        showRoute(SettingsPage.Cartridges)

        compose
            .onNodeWithText("Slot on home")
            .performScrollTo()
            .assertIsOn()
            .performClick()

        assertEquals(false, cartridges.showOnHome)
        compose.onNodeWithText("Slot on home").assertIsOff()
    }

    @Test
    fun `at eight no more can be made`() {
        settings.value =
            usual.copy(
                cartridges =
                    CartridgeSettings(
                        list =
                            (1..CartridgeSettings.MAX_CARTRIDGES).map {
                                Cartridge(
                                    it.toString().padStart(16, '0'),
                                    "C$it",
                                )
                            },
                    ),
            )
        showRoute(SettingsPage.Cartridges)

        compose.onNodeWithText("► New cartridge").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("► Save complete state").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("That's the most cartridges PixelBuddy keeps (8).").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `while a focus is on, a cartridge's focus part waits for it`() {
        val study = Cartridge("00000000000000c3", "Study", CartridgeContent(focus = FocusSettings(apps = setOf(chat))))
        settings.value =
            usual.copy(
                focus = FocusMode.start(FocusSettings(apps = setOf(maps)), clock.instant(), 60),
                cartridges = CartridgeSettings(list = listOf(study)),
            )
        showRoute(SettingsPage.Cartridges)
        open("Study")
        compose.onNodeWithText("► Put it in").performScrollTo().performClick()

        assertEquals(setOf(maps), settings.value.focus.apps)
        compose
            .onNodeWithText("Focus mode is on until 11:00: this cartridge's focus settings come in once it ends.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `the cartridge pages are accessible`() {
        withWorkIn()
        showRoute(SettingsPage.Cartridges)
        compose.assertAccessible(48 * compose.density.density)
        open("Work · in")
        compose.assertAccessible(48 * compose.density.density)
        compose.onNodeWithText("► Delete cartridge").performScrollTo().performClick()
        compose.assertAccessible(48 * compose.density.density)
    }

    // Screenshots

    private val sample =
        SettingsState(
            appVersion = "1.2.3",
            settings =
                usual.copy(
                    cartridges =
                        CartridgeSettings(
                            list =
                                listOf(
                                    work,
                                    night.copy(content = night.content.copy(iconStyle = IconStyleSetting())),
                                ),
                            loaded = work.id,
                            applied = setOf("Apps", "Look"),
                        ),
                ),
            openCartridge = work,
        )

    private var page by mutableStateOf(SettingsPage.Cartridges)

    private fun showPage(target: SettingsPage) {
        page = target
        compose.setContent { SettingsScreen(page, sample, onAction = {}, zone = ZoneOffset.UTC) }
    }

    @Test
    fun `screenshot cartridges`() {
        showPage(SettingsPage.Cartridges)
        compose.onRoot().captureRoboImage("SettingsScreen_cartridges.png")
    }

    @Test
    fun `screenshot a cartridge's editor`() {
        showPage(SettingsPage.CartridgeEditor)
        assertTrue(sample.settings.cartridges.current == work)
        compose.onRoot().captureRoboImage("SettingsScreen_cartridge_editor.png")
    }
}

package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onParent
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AdvancedLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SizeStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TextColour
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Settings → Advanced (#110): exact sizes, spacing and colours, each automatic until set. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class AdvancedSettingsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val settings = MutableStateFlow(Settings())

    private val advanced get() = settings.value.appearance.advanced

    private fun showRoute(startPage: SettingsPage = SettingsPage.Main) =
        compose.setContent {
            SettingsRoute(
                store = CrashReportStore(folder.root),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                startPage = startPage,
                ioDispatcher = Dispatchers.Unconfined,
            )
        }

    private fun open(page: String) {
        compose.onNodeWithText(page).performScrollTo().performClick()
    }

    private fun tap(description: String) {
        compose.onNodeWithContentDescription(description).performScrollTo().performClick()
    }

    @Test
    fun `the page is in the look section and off until a value is set, then the main page counts them`() {
        showRoute()
        val icons =
            compose
                .onNodeWithText("App icons")
                .fetchSemanticsNode()
                .positionInRoot.y
        val row =
            compose
                .onNodeWithText("Advanced")
                .performScrollTo()
                .fetchSemanticsNode()
                .positionInRoot.y
        val home =
            compose
                .onNodeWithText("HOME SCREEN")
                .fetchSemanticsNode()
                .positionInRoot.y
        assertEquals(listOf(icons, row, home), listOf(icons, row, home).sorted())

        open("Advanced")
        compose.onAllNodesWithText("Automatic: Medium")[0].assertExists()
        tap("Clock size: more")
        tap("Space between apps: more")
        Espresso.pressBack()

        compose.onNodeWithText("2 exact values").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `minus and plus go one visible step, ✕ makes a value automatic again`() {
        showRoute(SettingsPage.Advanced)

        // From the 72 dp of the medium size, one glyph pixel more on this screen (3 dp at 2.625).
        tap("Clock size: more")
        assertEquals(75, advanced.clockHeightDp)
        compose.onNodeWithText("75 dp").assertIsDisplayed()
        tap("Clock size: less")
        tap("Clock size: less")
        assertEquals(69, advanced.clockHeightDp)
        // The font's next sharp size: 21 sp (5 × 11 px) is the medium 20 sp as drawn, then 25 sp.
        tap("Text size on home: more")
        assertEquals(25, advanced.textSp)
        // Spacing goes by 1 dp.
        tap("Margin left and right: less")
        assertEquals(31, advanced.sideMarginDp)

        tap("Clock size: back to automatic")
        assertNull(advanced.clockHeightDp)
        assertEquals(AdvancedLook(textSp = 25, sideMarginDp = 31), advanced)
    }

    @Test
    fun `the sliders set a value directly and stay in range`() {
        showRoute(SettingsPage.Advanced)

        compose
            .onNodeWithContentDescription("Icon size on home")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(20f) }
        assertEquals(44, advanced.iconDp)
        compose
            .onNodeWithContentDescription("Space above the clock")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(500f) }
        assertEquals(AdvancedLook.HEADER_TOP_DP.last, advanced.headerTopDp)
        // Automatic until set; 0 brings the date's letters right up to the clock.
        compose
            .onNodeWithContentDescription("Space below the clock")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        assertEquals(0, advanced.clockGapDp)
        // So do the cartridge's spaces, from its letters.
        compose
            .onNodeWithContentDescription("Space above the cartridge")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(6f) }
        assertEquals(6, advanced.cartridgeGapTopDp)
        compose
            .onNodeWithContentDescription("Space below the cartridge")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(500f) }
        assertEquals(AdvancedLook.CARTRIDGE_GAP_DP.last, advanced.cartridgeGapBottomDp)
        // Below the smallest there is nothing to go to.
        compose
            .onNodeWithContentDescription("Space between apps")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        tap("Space between apps: less")
        assertEquals(0, advanced.rowGapDp)
    }

    @Test
    fun `colours are chosen from the readable ones, their defaults are automatic`() {
        showRoute(SettingsPage.Advanced)

        // The text, the second text and the clock each have the palette; each swatch says which colour it sets.
        tap("Text colour: Cyan")
        assertEquals(TextColour.Cyan, advanced.textColour)
        tap("Second text colour: Pink")
        assertEquals(TextColour.Pink, advanced.secondaryColour)
        // The clock is like the text until it gets its own colour.
        compose.onNodeWithContentDescription("Clock colour: Like the text").performScrollTo().assertIsSelected()
        tap("Clock colour: Yellow")
        assertEquals(TextColour.Yellow, advanced.clockColour)

        tap("Text colour: White")
        tap("Second text colour: Grey")
        tap("Clock colour: Like the text")
        assertEquals(AdvancedLook(), advanced)
        // Each palette is one group for TalkBack.
        compose
            .onNodeWithContentDescription("Clock colour: Like the text")
            .onParent()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
    }

    @Test
    fun `reset asks first, then every value is automatic again`() {
        settings.value =
            Settings(appearance = Appearance(advanced = AdvancedLook(iconDp = 60, textColour = TextColour.Cream)))
        showRoute(SettingsPage.Advanced)

        compose.onNodeWithText("► Reset all advanced values").performScrollTo().performClick()
        compose.onNodeWithText("Reset all advanced values?").assertIsDisplayed()
        // Back is Cancel, and keeps the page.
        Espresso.pressBack()
        compose.onNodeWithText("Reset all advanced values?").assertDoesNotExist()
        assertEquals(60, advanced.iconDp)
        compose.onNodeWithText("Margin left and right").assertExists()

        compose.onNodeWithText("► Reset all advanced values").performScrollTo().performClick()
        compose.onNodeWithText("► Cancel").performClick()
        assertEquals(60, advanced.iconDp)

        compose.onNodeWithText("► Reset all advanced values").performScrollTo().performClick()
        compose.onNodeWithText("► Reset").performClick()
        assertEquals(AdvancedLook(), advanced)
        // Nothing left to reset.
        compose.onNodeWithText("► Reset all advanced values").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `the steps on Clock & typography say when an exact value replaces them`() {
        settings.value =
            Settings(
                appearance =
                    Appearance(
                        clockSize = SizeStep.Large,
                        advanced = AdvancedLook(clockHeightDp = 81, iconDp = 60, railSp = 14, infoSp = 4),
                    ),
            )
        showRoute(SettingsPage.Clock)

        compose.onNodeWithText("Exactly 81 dp (Advanced)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Exactly 60 dp (Advanced)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Exactly 14 sp (Advanced)").performScrollTo().assertIsDisplayed()
        // Brought into range, as home draws it.
        compose.onNodeWithText("Exactly 8 sp (Advanced)").performScrollTo().assertIsDisplayed()
        // The steps without one name their size.
        compose.onNodeWithText("Medium · On top of the phone's font size").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a tap on a step an exact value replaces opens Advanced and leaves the step alone`() {
        settings.value =
            Settings(appearance = Appearance(clockSize = SizeStep.Large, advanced = AdvancedLook(clockHeightDp = 81)))
        showRoute(SettingsPage.Clock)

        // A step without one still changes.
        open("Text size on home")
        assertEquals(SizeStep.Large, settings.value.appearance.textSize)

        open("Clock size")
        compose.onNodeWithText("Margin left and right").performScrollTo().assertIsDisplayed()
        assertEquals(SizeStep.Large, settings.value.appearance.clockSize)
        assertEquals(81, advanced.clockHeightDp)
    }

    @Test
    fun `the search finds the page by its words and its settings`() {
        showRoute()

        compose.onNode(hasSetTextAction()).performTextInput("margin")
        compose.onNodeWithText("Look · Advanced").assertIsDisplayed()
        compose.onNodeWithText("Margin left and right").performClick()

        compose.onNodeWithText("Space between icon and name").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the page is accessible with exact values set`() {
        settings.value =
            Settings(
                appearance =
                    Appearance(
                        advanced =
                            AdvancedLook(
                                clockHeightDp = 90,
                                textSp = 13,
                                iconDp = 40,
                                rowGapDp = 2,
                                clockColour = TextColour.Peach,
                            ),
                    ),
            )
        showRoute(SettingsPage.Advanced)

        compose.assertAccessible(48 * compose.density.density)
    }

    // Screenshots

    private val exact =
        AdvancedLook(
            clockHeightDp = 90,
            textSp = 25,
            iconDp = 40,
            sideMarginDp = 20,
            rowGapDp = 16,
            iconGapDp = 10,
            textColour = TextColour.Cream,
            secondaryColour = TextColour.Pink,
            clockColour = TextColour.Cyan,
        )

    private fun showExact() {
        settings.value = Settings(appearance = Appearance(advanced = exact))
        showRoute(SettingsPage.Advanced)
    }

    // One capture a test: a check stops at the first picture that differs.
    @Test
    fun `screenshot the advanced page`() {
        showExact()
        compose.onRoot().captureRoboImage("SettingsScreen_advanced.png")
    }

    @Test
    fun `screenshot the advanced page's spacing`() {
        showExact()
        compose.onNodeWithText("Space above the favorites").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_advanced_spacing.png")
    }

    @Test
    fun `screenshot the advanced page's colours`() {
        showExact()
        compose.onNodeWithText("► Reset all advanced values").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_advanced_colours.png")
    }

    @Test
    fun `screenshot the preview with the cartridge's spaces`() {
        settings.value =
            Settings(appearance = Appearance(advanced = exact.copy(cartridgeGapTopDp = 4, cartridgeGapBottomDp = 8)))
        showRoute(SettingsPage.Advanced)
        compose.onRoot().captureRoboImage("SettingsScreen_advanced_cartridge.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the advanced page in German`() {
        showExact()
        compose.onRoot().captureRoboImage("Settings_de_Advanced_exact.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the advanced page's spacing in German`() {
        showExact()
        compose.onNodeWithText("Abstand über den Favoriten").performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_Advanced_spacing.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the advanced page's colours in German`() {
        showExact()
        compose.onNodeWithText("► Alle erweiterten Werte zurücksetzen").performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_Advanced_colours.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the advanced page reset in German`() {
        showExact()
        compose.onNodeWithText("► Alle erweiterten Werte zurücksetzen").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("Settings_de_Advanced_reset.png")
    }

    @Test
    fun `screenshot the reset question`() {
        showExact()
        compose.onNodeWithText("► Reset all advanced values").performScrollTo().performClick()
        compose.onRoot().captureRoboImage("SettingsScreen_advanced_reset.png")
    }

    @Test
    fun `screenshot clock and typography with exact values`() {
        settings.value = Settings(appearance = Appearance(advanced = exact.copy(infoSp = 17, railSp = 15)))
        showRoute(SettingsPage.Clock)
        compose.onNodeWithText("Alphabet letters on the side").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_clock_exact.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot clock and typography with exact values in German`() {
        settings.value = Settings(appearance = Appearance(advanced = exact.copy(infoSp = 17, railSp = 15)))
        showRoute(SettingsPage.Clock)
        compose.onNodeWithText("Buchstaben am Rand").performScrollTo()
        compose.onRoot().captureRoboImage("Settings_de_Clock_exact.png")
    }
}

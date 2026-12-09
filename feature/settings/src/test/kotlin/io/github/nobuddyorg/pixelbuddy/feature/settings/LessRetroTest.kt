package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppFont
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundPicture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockStyle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Corners
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RetroLevel
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RetroPalette
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SymbolStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Less retro, as each one wants: the phone's font, and a picture of their own instead of the sky. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class LessRetroTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val settings = MutableStateFlow(Settings())
    private val appearance get() = settings.value.appearance
    private val background get() = appearance.background

    private fun showRoute(backgrounds: BackgroundStore? = null) =
        compose.setContent {
            SettingsRoute(
                store = CrashReportStore(folder.newFolder("crashes")),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                favoriteApps = flowOf(emptyList()),
                apps = flowOf(emptyList()),
                ioDispatcher = Dispatchers.Unconfined,
                backgrounds = backgrounds,
            )
        }

    private fun open(vararg rows: String) = rows.forEach { compose.onNodeWithText(it).performScrollTo().performClick() }

    /** A sunset of its own: an orange to violet gradient with a dark band, no photo in the tests. */
    private fun sunset(): ImageBitmap {
        val bitmap = createBitmap(90, 200)
        for (y in 0 until 200) {
            val t = y / 199f
            val r = (255 * (1 - t) + 70 * t).toInt()
            val g = (150 * (1 - t) + 30 * t).toInt()
            val b = (60 * (1 - t) + 120 * t).toInt()
            for (x in 0 until 90) {
                val hill = y > 150 - 20 * kotlin.math.sin(x / 14f)
                bitmap.setPixel(x, y, if (hill) 0xFF1B1030.toInt() else (0xFF shl 24) or (r shl 16) or (g shl 8) or b)
            }
        }
        return bitmap.asImageBitmap()
    }

    // Font

    @Test
    fun `the pixel font until the phone's is chosen`() {
        showRoute()
        open("Clock & typography")
        compose.onNodeWithText("Pixel font").assertIsSelected()

        compose.onNodeWithText("Phone's font").performClick()

        assertEquals(AppFont.Phone, appearance.font)
        compose.onNodeWithText("Phone's font").assertIsSelected()
    }

    @Test
    fun `screenshot the clock page in the phone's font`() {
        val state =
            SettingsState(appVersion = "1.2.3", settings = Settings(appearance = Appearance(font = AppFont.Phone)))
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(pixelFont = false)) {
                SettingsScreen(SettingsPage.Clock, state, onAction = {}, zone = ZoneOffset.UTC)
            }
        }
        compose.onRoot().captureRoboImage("SettingsScreen_clock_phone_font.png")
    }

    // Clock style

    @Test
    fun `the clock is pixels until slim or analog is chosen`() {
        showRoute()
        open("Clock & typography")
        compose.onNodeWithText("Pixel").assertIsSelected()

        compose.onNodeWithText("Analog").performClick()
        assertEquals(ClockStyle.Analog, appearance.clockStyle)
        compose.onNodeWithText("Slim").performClick()
        assertEquals(ClockStyle.Slim, appearance.clockStyle)
    }

    @Test
    fun `screenshot the analog clock`() {
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings = Settings(appearance = Appearance(clockStyle = ClockStyle.Analog)),
            )
        compose.setContent { SettingsScreen(SettingsPage.Clock, state, onAction = {}, zone = ZoneOffset.UTC) }
        compose.onRoot().captureRoboImage("SettingsScreen_clock_analog.png")
    }

    // Battery and weather symbols

    @Test
    fun `battery and weather are pixel art until smooth is chosen`() {
        showRoute()
        open("Clock & typography")
        compose.onNodeWithText("Pixel art").performScrollTo().assertIsSelected()

        compose.onNodeWithText("Smooth").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(SymbolStyle.Smooth, appearance.symbols)
        compose.onNodeWithText("Smooth").assertIsSelected()
    }

    // Corners

    @Test
    fun `corners are square until round is chosen`() {
        showRoute()
        open("Clock & typography")
        // The first "Square": the last app's outline further down has one too.
        compose.onAllNodesWithText("Square")[0].performScrollTo().assertIsSelected()

        compose.onNodeWithText("Round").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(Corners.Round, appearance.corners)
        compose.onNodeWithText("Round").assertIsSelected()
    }

    @Test
    fun `screenshot the clock page with round corners`() {
        val clean = RetroLevel.Clean.applyTo(Settings())
        val state = SettingsState(appVersion = "1.2.3", settings = clean)
        compose.setContent {
            PixelBuddyTheme(
                PixelBuddyStyle(pixelFont = false, dithering = false, smoothSymbols = true, roundCorners = true),
            ) {
                SettingsScreen(SettingsPage.Clock, state, onAction = {}, zone = ZoneOffset.UTC)
            }
        }
        compose.onNodeWithText("Round").performScrollTo()
        compose.onRoot().captureRoboImage("SettingsScreen_clock_round.png")
    }

    // How retro?

    @Test
    fun `how retro sets the whole look at once and says when it is an own mix`() {
        showRoute()
        compose.onNodeWithText("Retro").assertIsSelected()
        compose.onNodeWithText("Now your own mix", substring = true).assertDoesNotExist()

        compose.onNodeWithText("Clean").performClick()
        assertEquals(RetroLevel.Clean, RetroLevel.of(settings.value))
        assertEquals(ClockStyle.Slim, appearance.clockStyle)
        assertTrue(settings.value.iconStyle.style.original)
        compose.onNodeWithText("Clean").assertIsSelected()

        settings.value = settings.value.copy(appearance = appearance.copy(clockStyle = ClockStyle.Analog))
        compose.onNodeWithText("Now your own mix", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Mixed").performClick()
        assertEquals(RetroLevel.Mixed, RetroLevel.of(settings.value))
    }

    // Background picture
    // Background picture

    @Test
    fun `without a picture store there is only the sky`() {
        showRoute()
        open("Sky & wallpaper")

        compose.onNodeWithText("Home's background").assertDoesNotExist()
    }

    @Test
    fun `the sky until a picture is chosen, which asks the photo picker`() {
        val actions = mutableListOf<SettingsAction>()
        compose.setContent {
            SettingsScreen(
                SettingsPage.Wallpaper,
                SettingsState(appVersion = "1.2.3", settings = Settings(), background = BackgroundUi(available = true)),
                onAction = { actions += it },
                zone = ZoneOffset.UTC,
            )
        }
        compose.onNodeWithText("Sky").assertIsSelected()
        compose.onNodeWithText("Make it retro").assertDoesNotExist()

        compose.onNodeWithText("Your picture").performClick()

        assertEquals(listOf<SettingsAction>(SettingsAction.PickBackground), actions)
    }

    @Test
    fun `a chosen picture can be darker, retro in its pixels and colours, and go back to the sky`() {
        settings.value = Settings(appearance = Appearance(background = BackgroundPicture(image = "a".repeat(64))))
        showRoute(BackgroundStore(folder.newFolder("backgrounds")))
        open("Sky & wallpaper")
        compose.onNodeWithText("Your picture").assertIsSelected()
        compose.onNodeWithText("Home shows your picture", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pixels across").assertDoesNotExist()

        compose.onNodeWithText("Make it retro").performScrollTo().performClick()
        assertTrue(background.retro)
        compose.onNodeWithText("Make it retro").assertIsOn()
        compose.onNodeWithText("144").performScrollTo().performClick()
        assertEquals(144, background.width)
        compose.onNodeWithText("Pocket").performScrollTo().performClick()
        assertEquals(RetroPalette.Pocket, background.retroPalette)
        compose.onNodeWithText("Mixes the few colours", substring = true).performScrollTo().performClick()
        assertEquals(false, background.retroDithering)

        compose.onNodeWithText("Sky").performScrollTo().performClick()
        assertNull(background.image)
        compose.onNodeWithText("Make it retro").assertDoesNotExist()
    }

    @Test
    fun `a picture that is too large is explained`() {
        compose.setContent {
            SettingsScreen(
                SettingsPage.Wallpaper,
                SettingsState(
                    appVersion = "1.2.3",
                    settings = Settings(),
                    background = BackgroundUi(available = true, problem = R.string.background_too_large),
                ),
                onAction = {},
                zone = ZoneOffset.UTC,
            )
        }
        compose.onNodeWithText("This picture is too large. Choose a smaller one.").assertIsDisplayed()
    }

    private fun screenshotBackground(
        picture: BackgroundPicture,
        name: String,
    ) {
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings = Settings(appearance = Appearance(background = picture)),
                background = BackgroundUi(available = true),
            )
        val look = BackgroundLook(sunset(), retro = picture.retro, dim = picture.dim / 100f)
        compose.setContent {
            PixelBuddyTheme(PixelBuddyStyle(background = look)) {
                SettingsScreen(SettingsPage.Wallpaper, state, onAction = {}, zone = ZoneOffset.UTC)
            }
        }
        compose.onRoot().captureRoboImage("SettingsScreen_background_$name.png")
    }

    @Test
    fun `screenshot the background picture`() =
        screenshotBackground(BackgroundPicture(image = "a".repeat(64)), "picture")

    @Test
    fun `screenshot the retro background picture`() =
        screenshotBackground(BackgroundPicture(image = "a".repeat(64), retro = true, dimPercent = 10), "retro")

    @Test
    fun `the font and background settings are accessible`() {
        compose.setContent {
            SettingsScreen(
                SettingsPage.Wallpaper,
                SettingsState(
                    appVersion = "1.2.3",
                    settings =
                        Settings(appearance = Appearance(background = BackgroundPicture("a".repeat(64), retro = true))),
                    background = BackgroundUi(available = true),
                ),
                onAction = {},
                zone = ZoneOffset.UTC,
            )
        }
        compose.assertAccessible(48 * compose.density.density)
    }
}

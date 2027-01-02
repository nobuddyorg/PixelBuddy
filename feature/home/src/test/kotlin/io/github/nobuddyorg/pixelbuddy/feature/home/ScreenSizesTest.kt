package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.rail.Rail
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.util.Locale
import kotlin.test.assertTrue

/**
 * Home on the screens most people have, not only on the S24 the other tests use: nothing runs off the screen, the
 * letters sit between the clock and ▲ Search, and no app name runs under them. Each screen also leaves a screenshot
 * of home and of the list of all apps, to look at side by side.
 *
 * The sizes are the most common Android ones (StatCounter, mobile screen resolution, autumn 2026: 360 × 800 and
 * 384 × 832 dp lead, 393 × 873 follows), plus a foldable's inner screen and a tablet (#184).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenSizesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    // Real names of common apps, some of them long; enough to fill the list of all apps.
    private val apps =
        AppSorter(Locale.GERMANY).sort(
            listOf(
                "Firefox",
                "Signal",
                "Spotify",
                "Proton Mail",
                "Maps",
                "DB Navigator",
                "Telefon",
                "Kamera",
                "Kalender",
                "WhatsApp",
                "YouTube",
                "Google Play Store",
                "Microsoft Authenticator",
                "Galerie",
                "Uhr",
                "Rechner",
                "Einstellungen",
                "Nachrichten",
            ).map { launcherApp(it) },
        )

    private val favorites =
        listOf("Telefon", "WhatsApp", "Kamera", "Microsoft Authenticator", "Spotify").map { label ->
            apps.first { it.app.label == label }.app
        }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `360 x 800 dp, the most common Android screen, e g a Galaxy A with an HD+ screen`() = home("360x800")

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `360 x 800 dp, the most common Android screen, e g a Galaxy A with an HD+ screen, all apps`() =
        allApps("360x800")

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 1.3f)
    fun `360 x 800 dp with a larger font`() = home("360x800_font_1.3")

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 1.3f)
    fun `360 x 800 dp with a larger font, all apps`() = allApps("360x800_font_1.3")

    @Test
    @Config(qualifiers = "w384dp-h832dp-450dpi")
    fun `384 x 832 dp, Samsung's Full HD+ phones at the default screen zoom`() = home("384x832")

    @Test
    @Config(qualifiers = "w384dp-h832dp-450dpi")
    fun `384 x 832 dp, Samsung's Full HD+ phones at the default screen zoom, all apps`() = allApps("384x832")

    @Test
    @Config(qualifiers = "w393dp-h873dp-440dpi")
    fun `393 x 873 dp, e g Xiaomi, Redmi and Pixel phones`() = home("393x873")

    @Test
    @Config(qualifiers = "w393dp-h873dp-440dpi")
    fun `393 x 873 dp, e g Xiaomi, Redmi and Pixel phones, all apps`() = allApps("393x873")

    @Test
    @Config(qualifiers = "w750dp-h832dp-420dpi")
    fun `750 x 832 dp, a foldable's inner screen`() = home("foldable_inner")

    @Test
    @Config(qualifiers = "w750dp-h832dp-420dpi")
    fun `750 x 832 dp, a foldable's inner screen, all apps`() = allApps("foldable_inner")

    @Test
    @Config(qualifiers = "w800dp-h1280dp-hdpi")
    fun `800 x 1280 dp, a tablet`() = home("tablet")

    @Test
    @Config(qualifiers = "w800dp-h1280dp-hdpi")
    fun `800 x 1280 dp, a tablet, all apps`() = allApps("tablet")

    // One picture per test (#247), so a changed one doesn't hide the other.
    private fun home(name: String) {
        show()

        assertHomeFits()
        compose.onRoot().captureRoboImage("ScreenSize_${name}_home.png")
    }

    private fun allApps(name: String) {
        show()

        tapRail("S")
        assertListFits()
        compose.onRoot().captureRoboImage("ScreenSize_${name}_all_apps.png")
    }

    private fun show() =
        compose.setContent {
            PixelBuddyTheme {
                HomeScreen(
                    home = HomeApps(favorites, apps, emptyList()),
                    onAppClick = { _, _ -> },
                    onAppAction = {},
                    onOpenSettings = {},
                    header = {
                        Column {
                            HomeHeader(LocalDateTime.of(2026, 11, 6, 21, 45), true, BatteryState(58, false), {}, {})
                        }
                    },
                    icon = { app -> AppIcon(app, icons, IconPreset.Default.style) },
                )
            }
        }

    private val density get() = compose.density.density

    private fun screen(): Rect {
        val size = compose.onRoot().fetchSemanticsNode().size
        return Rect(0f, 0f, size.width.toFloat(), size.height.toFloat())
    }

    private fun rail() = compose.onNodeWithContentDescription("Alphabet").fetchSemanticsNode().boundsInRoot

    private fun tapRail(key: String) {
        compose.onNodeWithContentDescription("Alphabet").performTouchInput {
            click(Offset(centerX, (Rail.KEYS.indexOf(key) + 0.5f) * height / Rail.KEYS.size))
        }
        compose.waitForIdle()
    }

    /** Where [text] is drawn: the text itself, not the whole row it belongs to. */
    private fun textBounds(text: String) =
        compose
            .onAllNodesWithText(text, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it.boundsInRoot }

    private fun assertInside(
        what: String,
        bounds: Rect,
    ) {
        val screen = screen()
        assertTrue(
            bounds.left >= screen.left - 1 && bounds.top >= screen.top - 1 &&
                bounds.right <= screen.right + 1 && bounds.bottom <= screen.bottom + 1,
            "$what at $bounds runs off the screen $screen",
        )
    }

    private fun assertHomeFits() {
        val clock = compose.onNodeWithContentDescription("21:45").fetchSemanticsNode().boundsInRoot
        val search =
            compose
                .onNodeWithText("▲ SEARCH")
                .assertIsDisplayed()
                .fetchSemanticsNode()
                .boundsInRoot
        val rail = rail()

        assertInside("The clock", clock)
        assertInside("▲ Search", search)
        assertInside("The letters", rail)
        assertTrue(rail.top > clock.bottom, "★ at ${rail.top}, the clock ends at ${clock.bottom}")
        assertTrue(rail.bottom <= screen().bottom - 8 * density + 1, "# ends at ${rail.bottom}")
        // Above ▲ Search, or beside it in a column of their own.
        assertTrue(
            rail.bottom <= search.top || search.right <= rail.left + 4 * density + 1,
            "the letters ($rail) cover ▲ Search ($search)",
        )
        favorites.forEach { app ->
            textBounds(app.label).forEach { label ->
                assertInside(app.label, label)
                assertTrue(
                    label.right <= rail.left || label.bottom <= rail.top || label.top >= rail.bottom,
                    "${app.label} ($label) runs under the letters ($rail)",
                )
            }
        }
        compose.assertAccessible(48 * density)
    }

    private fun assertListFits() {
        val rail = rail()
        assertInside("The letters", rail)
        val shown = apps.map { it.app.label }.flatMap { label -> textBounds(label).map { label to it } }
        assertTrue(shown.isNotEmpty(), "the list shows no app")
        shown
            .filter { (_, bounds) -> bounds.bottom > 0 && bounds.top < screen().bottom }
            .forEach { (label, bounds) ->
                assertTrue(bounds.left >= -1, "$label ($bounds) starts off the screen")
                assertTrue(bounds.right <= rail.left + 1, "$label ($bounds) runs under the letters ($rail)")
            }
        compose.assertAccessible(48 * density)
    }
}

package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TimeLimitSettings
import io.github.nobuddyorg.pixelbuddy.core.rail.Rail
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Home's alphabet beside the settings' long lists of apps (#385). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class AppIndexTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    /** Two or three apps for most letters, none under J, Q or X, and one outside the alphabet. */
    private val names =
        "Amazon,Audible,Banking,Bring,Calculator,Camera,Chess,Clock,Deezer,Drive,Duolingo,eBay,Files,Firefox,Gallery," +
            "Gmail,Home,Instagram,Keep,Kindle,Lidl,Maps,Mastodon,Netflix,Notes,Outlook,Phone,Podcasts,Reddit,Signal," +
            "Spotify,Teams,Telegram,Uber,Vinted,Weather,YouTube,Zoom,1Password"
    private val apps = AppSorter(Locale.ENGLISH).sort(names.split(",").map { launcherApp(it) }).map { it.app }
    private val settings = MutableStateFlow(Settings())

    private fun keyOf(name: String) = apps.single { it.label == name }.key

    private fun show(
        page: SettingsPage,
        apps: List<LauncherApp> = this.apps,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                SettingsRoute(
                    store = CrashReportStore(folder.root),
                    appVersion = "1.2.3",
                    settings = settings,
                    onUpdate = { change -> settings.value = change(settings.value) },
                    apps = flowOf(apps),
                    ioDispatcher = Dispatchers.Unconfined,
                    startPage = page,
                )
            }
        }
        compose.waitForIdle()
    }

    private fun rail() = compose.onNodeWithContentDescription("Alphabet")

    private fun marked() = rail().fetchSemanticsNode().config[SemanticsProperties.StateDescription]

    /** The middle of [letter] on the alphabet, which has every letter here and no ★. */
    private fun at(
        letter: String,
        rail: Rect,
    ): Offset {
        val letters = Rail.KEYS - Rail.FAVORITES
        return Offset(rail.width / 2, (letters.indexOf(letter) + 0.5f) * rail.height / letters.size)
    }

    private fun tap(letter: String) {
        val bounds = rail().fetchSemanticsNode().boundsInRoot
        rail().performTouchInput {
            down(at(letter, bounds))
            up()
        }
        compose.waitForIdle()
    }

    private fun row(name: String): Rect = compose.onNodeWithText(name).fetchSemanticsNode().boundsInRoot

    private fun groupApps() {
        settings.value =
            Settings(
                groups = GroupSettings(listOf(AppGroup("g", "Chats", apps = listOf(keyOf("Signal"), keyOf("Zoom"))))),
            )
        show(SettingsPage.Groups)
        compose.onNodeWithText("Chats").performClick()
        compose.onNodeWithText("► Add or remove apps").performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test
    fun `a letter goes to its apps as apps are added to a group, which keeps its own first`() {
        groupApps()
        // Nothing is marked before the apps A to Z begin.
        assertEquals("", marked())

        tap("K")
        compose.onNodeWithText("Keep").assertIsDisplayed()
        assertEquals("K", marked())
        assertTrue(row("Keep").top in 0f..compose.density.density * 60, "${row("Keep")} at the top")
        // Its row takes touches as before, and ends before the letters.
        assertTrue(row("Keep").right <= rail().fetchSemanticsNode().boundsInRoot.left + 1)
        compose.onNodeWithText("Keep").performClick()
        assertEquals(
            setOf(keyOf("Signal"), keyOf("Zoom"), keyOf("Keep")),
            settings.value.groups.groups
                .single()
                .apps
                .toSet(),
        )

        // Spotify isn't in the group: S leads there, not to Signal at the top. Only Zoom has Z: there.
        tap("S")
        compose.onNodeWithText("Spotify").assertIsDisplayed()
        tap("Z")
        assertTrue(row("Zoom").top >= 0f)
        compose.onNodeWithText("Zoom").assertIsDisplayed()
        // No app under J: the nearest letter with one.
        tap("J")
        assertEquals("I", marked())
    }

    @Test
    fun `a drag along the letters goes through the list, and scrolling it marks its letter`() {
        groupApps()
        val bounds = rail().fetchSemanticsNode().boundsInRoot
        val seen = mutableListOf<String>()
        rail().performTouchInput { down(at("B", bounds)) }
        listOf("D", "F", "M", "P").forEach { letter ->
            rail().performTouchInput { moveTo(at(letter, bounds)) }
            compose.waitForIdle()
            seen += marked()
        }
        rail().performTouchInput { up() }
        assertEquals(listOf("D", "F", "M", "P"), seen)
        compose.onNodeWithText("Phone").assertIsDisplayed()

        // By hand, back up past M: what is at the top is marked.
        compose.onNodeWithText("Chess").performScrollTo()
        compose.waitForIdle()
        assertEquals("C", marked())
    }

    @Test
    fun `the other pages with every app have it too, a short list doesn't`() {
        settings.value = Settings(timeLimits = TimeLimitSettings(enabled = true))
        val offered = MutableStateFlow(apps)
        val pages =
            listOf(SettingsPage.Icons, SettingsPage.LaunchPause, SettingsPage.FocusApps, SettingsPage.TimeLimits)
        var page by mutableStateOf(pages.first())
        compose.setContent {
            key(page) {
                SettingsRoute(
                    store = CrashReportStore(folder.root),
                    appVersion = "1.2.3",
                    settings = settings,
                    onUpdate = {},
                    apps = offered,
                    ioDispatcher = Dispatchers.Unconfined,
                    startPage = page,
                )
            }
        }
        pages.forEach { next ->
            page = next
            offered.value = apps
            compose.waitForIdle()
            tap("N")
            compose.onNodeWithText("Netflix").assertIsDisplayed()
            assertEquals("N", marked(), next.name)
            compose.assertAccessible(48 * compose.density.density)

            offered.value = apps.take(MIN_INDEXED_APPS - 1)
            compose.waitForIdle()
            rail().assertDoesNotExist()
        }

        // Nor one that isn't there: the time limits are off.
        offered.value = apps
        settings.value = Settings()
        compose.waitForIdle()
        rail().assertDoesNotExist()
    }

    @Test
    fun `it also leads to the app a gesture or a tap on the weather opens, below the other choices`() {
        show(SettingsPage.Gestures)
        compose.onNodeWithText("Swipe left").performClick()
        tap("V")
        assertEquals("V", marked())
        compose.onNodeWithText("Vinted").performClick()
        assertEquals(keyOf("Vinted"), settings.value.gestures.app(Gesture.SwipeLeft))
    }

    @Test
    fun `it leads to the favorites to pick in the setup`() {
        settings.value = Settings(setup = SetupStep.Favorites)
        compose.setContent {
            SetupScreen(
                step = SetupStep.Favorites,
                steps = listOf(SetupStep.Favorites, SetupStep.Look),
                isDefaultHome = true,
                homeNotYet = false,
                apps = apps,
                favorites = emptyList(),
                locationDenied = false,
                onAction = {},
            )
        }
        compose.waitForIdle()
        tap("M")
        assertEquals("M", marked())
        compose.onNodeWithText("Maps").assertIsDisplayed()
        assertTrue(row("Maps").right <= rail().fetchSemanticsNode().boundsInRoot.left + 1)
        // "Next" stays below the list, the letters above it.
        assertTrue(rail().fetchSemanticsNode().boundsInRoot.bottom <= row("► Next").top)
    }

    @Test
    fun `it is as the settings have it on home, but always shown`() {
        settings.value = Settings(appearance = Appearance(railOnlyLettersWithApps = true, railOnlyWhileTouched = true))
        show(SettingsPage.LaunchPause)
        val actions = rail().fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        // TalkBack offers each letter with apps; no favorites to go to here.
        assertEquals(24, actions.size)
        assertTrue("Apps with #" in actions && "Favorites" !in actions && "Apps with J" !in actions, "$actions")
        compose.onRoot().captureRoboImage("SettingsScreen_alphabet_letters_with_apps.png")
    }

    @Test
    fun `screenshot adding apps to a group with the alphabet`() {
        groupApps()
        val bounds = rail().fetchSemanticsNode().boundsInRoot
        rail().performTouchInput { down(at("N", bounds)) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("SettingsScreen_group_apps_alphabet.png")
        rail().performTouchInput { up() }
    }

    @Test
    fun `right to left it is on the left, beside the list`() {
        show(SettingsPage.LaunchPause, direction = LayoutDirection.Rtl)
        tap("N")
        val bounds = rail().fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.left >= 0f && row("Netflix").left >= bounds.right - 1, "$bounds ${row("Netflix")}")
        compose.onRoot().captureRoboImage("SettingsScreen_alphabet_rtl.png")
    }

    @Test
    @Config(qualifiers = "w320dp-h480dp", fontScale = 2f)
    fun `on a small screen with the largest font it covers no switch`() {
        show(SettingsPage.LaunchPause)
        tap("S")
        compose.onNode(hasText("Signal") and isToggleable()).assertIsDisplayed()
        assertTrue(row("Signal").right <= rail().fetchSemanticsNode().boundsInRoot.left + 1)
    }
}

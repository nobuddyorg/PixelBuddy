package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppLabel
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Job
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
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Giving apps a name of their own (#99). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class RenameTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val actions = mutableListOf<AppAction>()

    private val firefox = launcherApp("Firefox")
    private val browser = firefox.copy(label = "Browser")

    private fun show(vararg apps: LauncherApp) {
        val sorted = AppSorter(Locale.GERMANY).sort(apps.toList())
        compose.setContent {
            HomeScreenHost(HomeApps(favorites = apps.toList(), apps = sorted), icons, onAppAction = { actions += it })
        }
    }

    private fun openMenu(label: String) {
        compose.onAllNodesWithContentDescription(label)[0].performTouchInput { longClick() }
    }

    private fun rename(label: String) {
        openMenu(label)
        compose.onNodeWithText("► Rename").performClick()
    }

    private fun nameField() = compose.onNode(hasSetTextAction() and hasContentDescription("New name"))

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    @Test
    fun `the menu renames an app`() {
        show(firefox, launcherApp("Maps"))

        rename("Firefox")

        compose.onNode(hasPaneTitle("Rename Firefox")).assertIsDisplayed()
        // The name it has now, selected: typing replaces it.
        nameField()
            .assertIsFocused()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(0, 7)))
        // Not renamed yet: nothing to go back to.
        compose.onNodeWithText("Original name", substring = true).assertDoesNotExist()
        nameField().performTextReplacement("  Browser ")
        compose.onNodeWithText("► Save").performClick()

        assertEquals(listOf<AppAction>(AppAction.SetLabel(firefox, "Browser")), actions)
        compose.onNode(hasPaneTitle("Rename Firefox")).assertDoesNotExist()
    }

    @Test
    fun `Enter on the keyboard saves too`() {
        show(firefox)

        rename("Firefox")
        nameField().performTextReplacement("Fox")
        nameField().performImeAction()

        assertEquals(listOf<AppAction>(AppAction.SetLabel(firefox, "Fox")), actions)
    }

    @Test
    fun `a renamed app gets its own name back by the button, a blank name or its original one`() {
        show(browser)

        rename("Browser")
        compose.onNodeWithText("► Original name").assertIsDisplayed()
        compose.onNodeWithText("Firefox").assertIsDisplayed()
        compose.onNodeWithText("► Original name").performClick()
        rename("Browser")
        nameField().performTextClearance()
        // The empty field shows what saving gives, as "Original name" does.
        assertEquals(2, compose.onAllNodesWithText("Firefox").fetchSemanticsNodes().size)
        compose.onNodeWithText("► Save").performClick()
        rename("Browser")
        nameField().performTextReplacement("Firefox")
        compose.onNodeWithText("► Save").performClick()

        assertEquals(List<AppAction>(3) { AppAction.SetLabel(browser, null) }, actions)
    }

    @Test
    fun `Cancel changes nothing`() {
        show(firefox)

        rename("Firefox")
        nameField().performTextReplacement("Fox")
        compose.onNodeWithText("► Cancel").performClick()

        compose.onNode(hasPaneTitle("Rename Firefox")).assertDoesNotExist()
        assertEquals(emptyList(), actions)
        // Opened again, it starts from the name the app has.
        rename("Firefox")
        nameField().assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("Firefox")))
    }

    @Test
    fun `names are cut to the longest one home shows`() {
        show(firefox)

        rename("Firefox")
        nameField().performTextClearance()
        nameField().performTextInput("x".repeat(AppLabel.MAX_LENGTH + 10))
        compose.onNodeWithText("► Save").performClick()

        assertEquals(listOf<AppAction>(AppAction.SetLabel(firefox, "x".repeat(AppLabel.MAX_LENGTH))), actions)
    }

    @Test
    fun `an emoji the field cuts in half isn't stored`() {
        show(firefox)

        rename("Firefox")
        nameField().performTextClearance()
        nameField().performTextInput("x".repeat(AppLabel.MAX_LENGTH - 1))
        // Two characters: the field keeps only the first.
        nameField().performTextInput("🚆")
        compose.onNodeWithText("► Save").performClick()

        assertEquals(listOf<AppAction>(AppAction.SetLabel(firefox, "x".repeat(AppLabel.MAX_LENGTH - 1))), actions)
    }

    @Test
    fun `a long name saved as it is stays the app's own`() {
        val long = launcherApp("Sparkasse Banking-App für Privat- und Firmenkunden")
        show(long)

        rename(long.label)
        // Already cut as it would be stored, so typing at the end works.
        val cut = AnnotatedString(long.label.take(AppLabel.MAX_LENGTH))
        nameField().assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, cut))
        compose.onNodeWithText("► Save").performClick()

        assertEquals(listOf<AppAction>(AppAction.SetLabel(long, null)), actions)
    }

    @Test
    fun `what is stored for a name`() {
        assertEquals("Browser", labelToStore(firefox, " Browser "))
        assertNull(labelToStore(firefox, "Firefox"))
        assertNull(labelToStore(firefox, " \n "))
        assertNull(labelToStore(browser, "Firefox"))
        assertEquals("Fox", labelToStore(browser, "Fox"))
        // Its own name as it is cut: still its own, not a new one.
        val long = launcherApp("x".repeat(AppLabel.MAX_LENGTH + 10))
        assertNull(labelToStore(long, long.label))
        assertNull(labelToStore(launcherApp("Two\nlines"), "Two lines"))
    }

    @Test
    fun `the rename dialog is accessible`() {
        show(browser)

        rename("Browser")

        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `screenshot rename dialog`() {
        show(browser)

        rename("Browser")
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage("RenameDialog.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot rename dialog German`() {
        show(browser)

        openMenu("Browser")
        compose.onNodeWithText("► Umbenennen").performClick()
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage("RenameDialog_de.png")
    }

    // With the stored settings: home, the list of all apps and the search use the new name.

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private fun showRoute(): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        val repository =
            AppRepository(
                Source(listOf(launcherApp("Maps"), launcherApp("Signal"), launcherApp("Zug"))),
                settings,
                dispatcher = TestIo,
            )
        compose.setContent { HomeRoute(repository, settings, icons, onOpenSettings = {}) }
        compose.waitUntil { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        return settings
    }

    private fun hasApp(label: String) =
        compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()

    private fun searchFor(query: String) {
        val field = compose.onNode(hasSetTextAction() and hasContentDescription("Search apps"))
        field.performTextClearance()
        field.performTextInput(query)
    }

    @Test
    fun `a new name is stored and shown everywhere, and the search finds both names`() {
        val settings = showRoute()
        compose.onNodeWithText("▲ SEARCH").performClick()
        compose.waitUntil { hasApp("Maps") }

        rename("Maps")
        nameField().performTextReplacement("Karten")
        compose.onNodeWithText("► Save").performClick()
        compose.waitUntil { hasApp("Karten") }

        assertEquals(mapOf(launcherApp("Maps").key to "Karten"), runBlocking { settings.labels.first() })
        // Filed under K now; TalkBack reads the new name.
        assertEquals(listOf("K", "S", "Z"), sectionLabels())
        assertEquals(false, hasApp("Maps"))
        searchFor("kar")
        compose.onNodeWithContentDescription("Karten").assertIsDisplayed()
        // Found by its own name, too.
        searchFor("maps")
        compose.onNodeWithContentDescription("Karten").assertIsDisplayed()

        rename("Karten")
        compose.onNodeWithText("► Original name").performClick()
        compose.waitUntil { runBlocking { settings.labels.first() }.isEmpty() }
        compose.waitUntil { hasApp("Maps") }
    }

    private fun sectionLabels(): List<String> =
        listOf("K", "M", "S", "Z").filter { letter ->
            compose.onAllNodesWithText(letter).fetchSemanticsNodes().isNotEmpty()
        }

    private class Source(
        private val apps: List<LauncherApp>,
    ) : AppSource {
        override fun loadApps() = apps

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
    }
}

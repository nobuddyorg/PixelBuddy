package io.github.nobuddyorg.pixelbuddy

import android.app.WallpaperManager
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.core.graphics.createBitmap
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import io.github.nobuddyorg.pixelbuddy.core.testing.flowApp
import io.github.nobuddyorg.pixelbuddy.core.testing.flowKey
import io.github.nobuddyorg.pixelbuddy.core.testing.flowLabel
import io.github.nobuddyorg.pixelbuddy.core.testing.releasedText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * What is changed in the settings arrives on home (#295), through the app's own wiring: the stored settings, the
 * theme made from them and home's own reading of them. With the defaults, and on the phone of v1.15.0 (#249).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = FlowApp::class, qualifiers = S24)
class SettingsToHomeFlowsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val flow = AppFlow(compose)

    private fun rail() = compose.onNodeWithContentDescription("Alphabet")

    /** How many pixels of the rail's ★ are in [accent]: selected, it is. */
    private fun railPixels(accent: Accent): Int {
        compose.waitForIdle()
        val image = rail().captureToImage()
        val pixels = IntArray(image.width * image.height).also { image.readPixels(it) }
        // The ★ only, at the top: the sky low behind the rail has the orange too.
        return pixels.take(image.width * image.height / 20).count { it == accent.argb }
    }

    private fun railHeight() = rail().fetchSemanticsNode().boundsInRoot.height

    /** What the rail marks; null while it doesn't show, as in the search. */
    private fun railState() =
        compose
            .onAllNodes(hasContentDescription("Alphabet"))
            .fetchSemanticsNodes()
            .singleOrNull()
            ?.config
            ?.getOrNull(SemanticsProperties.StateDescription)

    /** The pixels of the first favorite: its icon and name. */
    private fun firstFavorite(): IntArray {
        compose.waitForIdle()
        val image = compose.onAllNodes(hasContentDescription(flowLabel(1)))[0].captureToImage()
        return IntArray(image.width * image.height).also { image.readPixels(it) }
    }

    @Test
    fun `the accent, the alphabet and the icon style chosen in the settings are home's`() {
        flow.store { Settings(setup = SetupStep.Done, favorites = (1..5).map(::flowKey)) }
        flow.openHome()
        assertTrue(railPixels(Accent.Orange) > 0, "the ★ isn't in the default accent")
        val height = railHeight()
        val icon = firstFavorite()

        flow.openSettings()
        flow.tap("Colors & effects")
        compose.onNodeWithContentDescription("Cyan").performScrollTo().performClick()
        flow.closeSettings()
        flow.waitFor("the ★ in cyan") { railPixels(Accent.Cyan) > 0 && railPixels(Accent.Orange) == 0 }

        flow.openSettings()
        flow.tap("Clock & typography")
        flow.tap("Alphabet letters on the side")
        flow.closeSettings()
        flow.waitFor("larger letters") { railHeight() > height }

        flow.openSettings()
        flow.tap("Clock & typography")
        flow.tap("Alphabet only while touched")
        flow.closeSettings()
        flow.waitFor("the letters hidden until touched") { railPixels(Accent.Cyan) == 0 }
        // Still there to touch.
        assertEquals("Favorites", railState())

        flow.openSettings()
        flow.tap("App icons")
        flow.tap("Style of all icons")
        compose.onNodeWithContentDescription("8-bit").performScrollTo().performClick()
        flow.tap("► Apply")
        flow.closeSettings()
        assertEquals(IconPreset.EightBit.name, flow.stored.iconStyle.preset)
        flow.waitFor("the favorites in 8-bit") { !firstFavorite().contentEquals(icon) }
    }

    // The phone of v1.15.0: Retro is in with all its parts; swipe up searches, swipe left opens an app.

    private fun released() {
        flow.storeFile(releasedText())
        flow.openHome()
    }

    /** Swipes up from the sky, the released phone's search, and types [text]. */
    private fun search(text: String) {
        compose.onRoot().performTouchInput { swipeUp(startY = height * 0.2f, endY = height * 0.05f) }
        flow.waitFor("the search") { searchOpen() }
        compose.onNode(hasSetTextAction()).performTextInput(text)
        compose.waitForIdle()
    }

    private fun searchOpen() = compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()

    /** Back to the favorites, from the search or the list. */
    private fun backToFavorites() {
        repeat(3) { if (railState() != "Favorites") Espresso.pressBack() }
        flow.waitFor("the favorites") { railState() == "Favorites" && !searchOpen() }
    }

    private fun railActions() = rail().fetchSemanticsNode().config[SemanticsActions.CustomActions]

    /** The list of all apps at [letter], through the rail's action for it. */
    private fun allAppsAt(letter: String) {
        val action = railActions().single { it.label == "Apps with $letter" }
        compose.runOnUiThread { action.action() }
        flow.waitFor("the list at $letter") { railState() == letter }
    }

    @Test
    fun `on the phone of v1_15_0, swipe left set in the settings opens that app`() {
        released()
        val first = flowApp(flow.stored.favorites.first()).label

        flow.openSettings()
        flow.tap("Gestures")
        repeat(9) { if (!flow.showsText("OPEN AN APP")) flow.tap("Swipe left") }
        flow.waitFor("the app picker") { flow.showsText("OPEN AN APP") }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(flowLabel(20)))
        flow.tap(flowLabel(20))
        flow.closeSettings()

        compose.onAllNodes(hasContentDescription(first))[0].performTouchInput {
            swipe(Offset(width * 0.8f, centerY), Offset(width * 0.2f, centerY), 300)
        }
        compose.waitForIdle()
        assertEquals(listOf(flowLabel(20)), flow.app.apps.started)
    }

    @Test
    fun `on the phone of v1_15_0, an app shown again, renamed and grouped is so in the list and the search`() {
        released()
        // App 9 is hidden, the only app under its letter: the rail has no apps there.
        val hidden = flowLabel(9)
        val letter = hidden.take(1)
        assertTrue(railActions().none { it.label == "Apps with $letter" })

        flow.openSettings()
        flow.tap("Favorites & hidden apps")
        flow.tap(hidden)
        flow.closeSettings()
        allAppsAt(letter)
        flow.waitFor("$hidden in the list") { flow.shows(hidden) }

        // Renamed from its menu in the list: the search finds the new name, the settings give the old one back.
        compose.onAllNodes(hasContentDescription(hidden))[0].performTouchInput { longClick() }
        compose.onNode(hasText("Rename", substring = true)).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Quokka")
        compose.onNode(hasText("Save", substring = true)).performClick()
        flow.waitFor("the new name in the list") { flow.shows("Quokka") }
        backToFavorites()
        search("Quokka")
        assertTrue(flow.shows("Quokka"))
        backToFavorites()

        flow.openSettings()
        flow.tap("Favorites & hidden apps")
        flow.tap("Tap to name it $hidden again")
        flow.closeSettings()
        search("Quokka")
        assertFalse(flow.shows("Quokka"))
        backToFavorites()

        // A new group from its menu: the settings open at it, and the list shows it.
        allAppsAt(letter)
        compose.onAllNodes(hasContentDescription(hidden))[0].performTouchInput { longClick() }
        compose.onNode(hasText("Add to group", substring = true)).performClick()
        compose.onNode(hasText("New group", substring = true)).performClick()
        flow.openSettings(checkNotNull(flow.startedFromHome()))
        compose.onNode(hasSetTextAction() and hasContentDescription("Group name")).performTextReplacement("Burrow")
        flow.closeSettings()
        assertEquals(
            listOf(flowKey(9)),
            flow.stored.groups.groups
                .single { it.name == "Burrow" }
                .apps,
        )
        backToFavorites()
        val groups = railActions().single { it.label == "Groups" }
        compose.runOnUiThread { groups.action() }
        flow.waitFor("the group on home") { flow.shows("Burrow", substring = true) }
    }

    private val wallpapers get() = WallpaperManager.getInstance(flow.app)

    private fun lockScreen() = shadowOf(wallpapers).getBitmap(WallpaperManager.FLAG_LOCK)

    /** Home with a sky that never changes by itself, on the lock screen too, and the settings in front of it. */
    private fun syncThenOpenSettings(): Settings {
        val synced = Settings(setup = SetupStep.Done, appearance = Appearance(wallpaperSync = WallpaperSync.Lock))
        flow.store { synced }
        flow.openHome()
        flow.waitFor("the sky on the lock screen") { lockScreen() != null }
        flow.openSettings()
        return synced
    }

    /** Syncing switched off, until the sky set last is forgotten, then a photo of the user's on the lock screen. */
    private fun ownPhotoInstead(synced: Settings): Bitmap {
        flow.store { synced.copy(appearance = synced.appearance.copy(wallpaperSync = WallpaperSync.Off)) }
        val marker = File(flow.app.noBackupFilesDir, "wallpaper-synced")
        flow.waitFor("the sky to be forgotten") { !marker.exists() }
        wallpapers.setBitmap(createBitmap(8, 8), null, true, WallpaperManager.FLAG_LOCK)
        return checkNotNull(lockScreen())
    }

    @Test
    fun `the wallpaper set after syncing was switched off stays when home comes back`() {
        val photo = ownPhotoInstead(syncThenOpenSettings())

        flow.closeSettings()
        // Time for home's work in the background, if there were any.
        repeat(20) {
            Thread.sleep(50)
            compose.waitForIdle()
        }

        assertSame(photo, lockScreen())
    }

    @Test
    fun `syncing switched off and on again sets the same sky once home comes back`() {
        val synced = syncThenOpenSettings()
        val photo = ownPhotoInstead(synced)
        flow.store { synced }

        flow.closeSettings()

        flow.waitFor("the sky on the lock screen again") { lockScreen() !== photo }
    }
}

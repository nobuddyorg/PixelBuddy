package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import android.content.Intent
import android.content.pm.LauncherApps
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Another app asks home to add one of its shortcuts (#265), e.g. a browser's "Add to home screen". */
@RunWith(AndroidJUnit4::class)
class PinShortcutActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val platform = PinShortcutActivity.readRequest

    @After
    fun restore() {
        PinShortcutActivity.readRequest = platform
    }

    /** A request as Android would hand it over; counts the times it was accepted. */
    private class FakeRequest(
        override val label: String = "Chat with Anna",
        private val stillAsked: Boolean = true,
        override val favorite: FavoriteShortcut? =
            FavoriteShortcut(AppKey("org.chat", "org.chat.Main", 0), "anna", label),
    ) : PinShortcutRequest {
        override val icon: ImageBitmap? = null
        var accepted = 0

        override fun accept(): Boolean {
            accepted++
            return stillAsked
        }
    }

    private fun ask(request: PinShortcutRequest?): PinShortcutActivity {
        PinShortcutActivity.readRequest = { _, _ -> request }
        val intent = Intent(LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT).setClass(app, PinShortcutActivity::class.java)
        val activity = Robolectric.buildActivity(PinShortcutActivity::class.java, intent).setup().get()
        // Shown once the stored appearance is read.
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Add to home?").fetchSemanticsNodes().isNotEmpty() }
        return activity
    }

    @Test
    fun `home takes shortcut pins, but not widget pins yet`() {
        fun handlers(action: String) =
            app.packageManager
                .queryIntentActivities(Intent(action).setPackage(app.packageName), 0)
                .map { it.activityInfo }

        val shortcut = handlers(LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT).single()
        assertEquals(PinShortcutActivity::class.java.name, shortcut.name)
        assertTrue(shortcut.exported)
        assertEquals(emptyList(), handlers(LauncherApps.ACTION_CONFIRM_PIN_APPWIDGET))
    }

    @Test
    fun `Add pins the shortcut and closes`() {
        val request = FakeRequest()
        val activity = ask(request)

        compose.onNodeWithText("Chat with Anna").assertExists()
        compose.onNodeWithText("► Add").performClick()

        assertEquals(1, request.accepted)
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `Cancel pins nothing and closes`() {
        val request = FakeRequest()
        val activity = ask(request)

        compose.onNodeWithText("► Cancel").performClick()

        assertEquals(0, request.accepted)
        assertTrue(activity.isFinishing)
        assertEquals(emptyList(), favoriteShortcuts())
    }

    @Test
    fun `a pinned shortcut joins the favorites at their end (#265)`() {
        val request = FakeRequest()
        ask(request)

        compose.onNodeWithText("► Add").performClick()

        // The first place: there are no favorites yet.
        assertEquals(listOfNotNull(request.favorite?.copy(position = 0)), favoriteShortcuts())
    }

    @Test
    fun `a request the app took back doesn't become a favorite (#265)`() {
        ask(FakeRequest(stillAsked = false))

        compose.onNodeWithText("► Add").performClick()

        assertEquals(emptyList(), favoriteShortcuts())
    }

    /** The favorite shortcuts stored, once the changes made on the screen are. */
    private fun favoriteShortcuts(): List<FavoriteShortcut> =
        runBlocking {
            app.appContainer.lastSettingsUpdate?.join()
            app.appContainer.settings.settings
                .first()
                .favoriteShortcuts
        }

    @Test
    fun `a request the app took back meanwhile just closes`() {
        val request = FakeRequest(stillAsked = false)
        val activity = ask(request)

        compose.onNodeWithText("► Add").performClick()

        assertEquals(1, request.accepted)
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `without a request there is nothing to show`() {
        PinShortcutActivity.readRequest = { _, _ -> null }

        val activity = Robolectric.buildActivity(PinShortcutActivity::class.java).setup().get()

        assertTrue(activity.isFinishing)
    }

    @Test
    fun `an intent without Android's request reads as none`() {
        assertEquals(null, platform(app, Intent(LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT)))
    }
}

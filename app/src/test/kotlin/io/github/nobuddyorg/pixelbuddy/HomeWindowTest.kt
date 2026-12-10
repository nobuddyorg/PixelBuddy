package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundPicture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Home's window with the phone's wallpaper behind it (#266), switched without recreating the activity. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "notnight")
class HomeWindowTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    private fun phoneWallpaper(on: Boolean) =
        runBlocking {
            app.appContainer.settings.update {
                it.copy(
                    setup = SetupStep.Done,
                    appearance = it.appearance.copy(background = BackgroundPicture(phoneWallpaper = on)),
                )
            }
        }

    @Test
    fun `home is opaque navy until the phone's wallpaper is chosen`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        compose.waitForIdle()

        assertFalse(activity.window.showsWallpaper)
    }

    @Test
    fun `chosen, the wallpaper shows through a transparent window, and goes again, in the same activity`() {
        phoneWallpaper(true)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val window = activity.window

        compose.waitUntil(TIMEOUT_MS) { window.showsWallpaper }
        assertEquals(PixelFormat.TRANSLUCENT, window.attributes.format)
        assertEquals(Color.TRANSPARENT, assertIs<ColorDrawable>(window.decorView.background).color)
        // The bar icons stay light: home stays dark, the wallpaper is darkened.
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        assertFalse(bars.isAppearanceLightStatusBars)
        assertFalse(bars.isAppearanceLightNavigationBars)

        phoneWallpaper(false)
        compose.waitUntil(TIMEOUT_MS) { !window.showsWallpaper }
        assertEquals(PixelFormat.OPAQUE, window.attributes.format)
        assertFalse(activity.isFinishing)
    }

    @Test
    fun `nothing changes on a window that already is as asked`() {
        val window =
            Robolectric
                .buildActivity(MainActivity::class.java)
                .setup()
                .get()
                .window
        val format = window.attributes.format

        window.showWallpaper(false)

        assertEquals(format, window.attributes.format)
        window.showWallpaper(true)
        window.showWallpaper(true)
        assertTrue(window.showsWallpaper)
    }

    private companion object {
        // Generous: the first activity of a run can take a while to read the settings under a busy CI.
        const val TIMEOUT_MS = 15_000L
    }
}

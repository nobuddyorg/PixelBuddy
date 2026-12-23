package io.github.nobuddyorg.pixelbuddy

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which changes of the phone's configuration make home check its icons again. */
@RunWith(AndroidJUnit4::class)
class ConfigurationChangeTest {
    private val app = ApplicationProvider.getApplicationContext<PixelBuddyApp>()

    private fun generation() = app.container.iconRepository.generation.value

    /** [change] on the configuration the app has now, as Android tells it. */
    private fun configure(change: Configuration.() -> Unit) {
        config = Configuration(config).apply(change)
        app.onConfigurationChanged(config)
    }

    private var config = Configuration(app.resources.configuration)

    @Test
    fun `turning the screen leaves the icons alone, another density checks them again`() {
        val start = generation()

        // A video in landscape over home, and back.
        repeat(2) {
            configure {
                orientation = Configuration.ORIENTATION_LANDSCAPE + Configuration.ORIENTATION_PORTRAIT - orientation
                screenWidthDp = screenHeightDp.also { screenHeightDp = screenWidthDp }
            }
        }
        assertEquals(start, generation())

        configure { densityDpi += 40 }
        assertEquals(start + 1, generation())

        // A change in landscape counts too, and isn't counted again on the way back.
        configure {
            orientation = Configuration.ORIENTATION_LANDSCAPE
            fontScale += 0.1f
        }
        assertEquals(start + 2, generation())
        configure { orientation = Configuration.ORIENTATION_PORTRAIT }
        assertEquals(start + 2, generation())
    }

    @Test
    fun `without a change the app can see, the icons are checked again, as for an icon theme`() {
        val start = generation()

        configure {}

        assertEquals(start + 1, generation())
    }

    @Test
    fun `only changes known to leave icons alone do`() {
        // With the window's bounds and rotation, which come along on every phone.
        val rotation = ActivityInfo.CONFIG_ORIENTATION or ActivityInfo.CONFIG_SCREEN_SIZE or 0x20000000
        assertTrue(onlyLayoutChanged(rotation))
        assertTrue(onlyLayoutChanged(ActivityInfo.CONFIG_KEYBOARD or ActivityInfo.CONFIG_KEYBOARD_HIDDEN))
        assertFalse(onlyLayoutChanged(0))
        // The last two: resource overlays such as icon themes, and a bit no Android has today.
        listOf(ActivityInfo.CONFIG_DENSITY, ActivityInfo.CONFIG_UI_MODE, 1 shl 31, 1 shl 20).forEach {
            assertFalse(onlyLayoutChanged(it), "$it")
            assertFalse(onlyLayoutChanged(it or rotation), "$it")
        }
    }
}

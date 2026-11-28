package io.github.nobuddyorg.pixelbuddy

import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import kotlin.test.assertFalse

/** Light system bar icons on PixelBuddy's dark screens, also with the phone in light mode (#74). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "notnight")
class SystemBarsTest {
    @Test
    fun `home has light bar icons in light mode`() {
        assertLightIcons(Robolectric.buildActivity(MainActivity::class.java).setup().get())
    }

    @Test
    fun `settings have light bar icons in light mode`() {
        assertLightIcons(Robolectric.buildActivity(SettingsActivity::class.java).setup().get())
    }

    // "Appearance light" means dark icons, for a light background.
    private fun assertLightIcons(activity: Activity) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        assertFalse(bars.isAppearanceLightStatusBars, "dark status bar icons")
        assertFalse(bars.isAppearanceLightNavigationBars, "dark navigation bar icons")
    }
}

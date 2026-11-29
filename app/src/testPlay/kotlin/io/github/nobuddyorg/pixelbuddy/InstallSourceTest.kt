package io.github.nobuddyorg.pixelbuddy

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Robolectric: the settings activity's class needs Android.
@RunWith(AndroidJUnit4::class)
class InstallSourceTest {
    @Test
    fun `the build from Google Play never has restricted settings`() {
        assertTrue(installedFromStore())
        assertFalse(SettingsActivity.hasRestrictedSettings(Build.VERSION_CODES.TIRAMISU))
        assertFalse(SettingsActivity.hasRestrictedSettings(37))
    }
}

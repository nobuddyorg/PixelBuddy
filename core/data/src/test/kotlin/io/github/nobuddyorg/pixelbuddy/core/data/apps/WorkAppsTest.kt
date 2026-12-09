package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.content.Context
import android.os.UserHandle
import android.os.UserManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Work apps off and on again from home (#268), through Android's quiet mode. */
@RunWith(AndroidJUnit4::class)
class WorkAppsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val userManager = context.getSystemService(UserManager::class.java)

    // User 10: UserHandle.of is hidden, the uid form is public.
    private val work = UserHandle.getUserHandleForUid(WORK * 100_000)
    private val workApps = PlatformWorkApps(context)

    private fun addProfile(flags: Int = FLAG_MANAGED_PROFILE) = shadowOf(userManager).addProfile(0, WORK, "Work", flags)

    @Test
    fun `work apps go off and on again`() {
        addProfile()

        assertEquals(WorkAppsSwitch.Done, workApps.setPaused(work, paused = true))
        assertTrue(userManager.isQuietModeEnabled(work))
        assertEquals(WorkAppsSwitch.Done, workApps.setPaused(work, paused = false))
        assertFalse(userManager.isQuietModeEnabled(work))
    }

    @Test
    fun `a profile to unlock first is pending, Android asks for it`() {
        addProfile(FLAG_MANAGED_PROFILE or FLAG_QUIET_MODE)
        shadowOf(userManager).setProfileIsLocked(work, true)

        assertEquals(WorkAppsSwitch.Pending, workApps.setPaused(work, paused = false))
        assertTrue(userManager.isQuietModeEnabled(work))
    }

    @Test
    fun `without Android's leave, or for a profile that can't pause, nothing changes and nothing throws`() {
        addProfile(0)
        assertEquals(WorkAppsSwitch.Refused, workApps.setPaused(work, paused = true))

        shadowOf(userManager).enforcePermissionChecks(true)
        assertEquals(WorkAppsSwitch.Refused, workApps.setPaused(work, paused = true))
        assertFalse(userManager.isQuietModeEnabled(work))
    }

    private companion object {
        const val WORK = 10

        /** UserInfo.FLAG_MANAGED_PROFILE and FLAG_QUIET_MODE, hidden in the SDK. */
        const val FLAG_MANAGED_PROFILE = 0x20
        const val FLAG_QUIET_MODE = 0x80
    }
}

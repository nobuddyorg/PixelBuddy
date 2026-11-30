package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Process
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowRoleManager
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** PixelBuddy in the phone's app list: where it leads, and how home behaves when opened from there. */
@RunWith(AndroidJUnit4::class)
class EntryActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    /** Makes the home role available; an empty holder name means nobody holds it. */
    private fun homeRoleHeldBy(packageName: String) =
        ShadowRoleManager.addRoleHolder(RoleManager.ROLE_HOME, packageName, Process.myUserHandle())

    @Test
    fun `PixelBuddy is in the phone's app list, so the installer's Open works`() {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(app.packageName)

        // Debug builds also list LeakCanary's "Leaks" (#56).
        val resolved =
            app.packageManager
                .queryIntentActivities(launcher, 0)
                .filterNot { it.activityInfo.name.startsWith("leakcanary.") }

        assertEquals(listOf(EntryActivity::class.java.name), resolved.map { it.activityInfo.name })
        assertTrue(resolved.single().activityInfo.exported)
        assertEquals("PixelBuddy", resolved.single().loadLabel(app.packageManager).toString())
        val open = assertNotNull(app.packageManager.getLaunchIntentForPackage(app.packageName))
        assertEquals(EntryActivity::class.java.name, open.component?.className)
    }

    @Test
    fun `home stays the home screen it was`() {
        val home = app.packageManager.getActivityInfo(ComponentName(app, MainActivity::class.java), 0)

        assertEquals(ActivityInfo.LAUNCH_SINGLE_TASK, home.launchMode)
        assertTrue(home.flags and ActivityInfo.FLAG_CLEAR_TASK_ON_LAUNCH != 0)
        assertTrue(home.flags and ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS != 0)
        assertTrue(home.flags and ActivityInfo.FLAG_STATE_NOT_NEEDED != 0)
        assertTrue(home.taskAffinity.isNullOrEmpty())
    }

    @Test
    fun `while PixelBuddy isn't the home app, the app list opens home and is gone`() {
        homeRoleHeldBy("")

        val entry = Robolectric.buildActivity(EntryActivity::class.java).create().get()

        assertEquals(MainActivity::class.java.name, shadowOf(entry).nextStartedActivity.component?.className)
        assertTrue(entry.isFinishing)
    }

    // Robolectric starts every test with no roles available: whether PixelBuddy is the home app can't be told then.
    @Test
    fun `without the home role at all, it opens home too`() {
        val entry = Robolectric.buildActivity(EntryActivity::class.java).create().get()

        assertEquals(MainActivity::class.java.name, shadowOf(entry).nextStartedActivity.component?.className)
    }

    @Test
    fun `as the home app, its own row in its own list opens the settings`() {
        homeRoleHeldBy(app.packageName)

        val entry = Robolectric.buildActivity(EntryActivity::class.java).create().get()

        assertEquals(SettingsActivity::class.java.name, shadowOf(entry).nextStartedActivity.component?.className)
        assertTrue(entry.isFinishing)
    }

    // Home opened like an app.

    private fun setupDone() = runBlocking { app.appContainer.settings.update { it.copy(setup = SetupStep.Done) } }

    /** Home as the app list opens it, with the setup done. */
    private fun openFromAppList(): ActivityController<MainActivity> {
        setupDone()
        return Robolectric.buildActivity(MainActivity::class.java, EntryActivity.destination(app)).setup()
    }

    private val offer = "► Make PixelBuddy your home app"

    private fun offered() = compose.onAllNodesWithText(offer).fetchSemanticsNodes().isNotEmpty()

    private fun homeShows() =
        compose
            .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Home screen"))
            .fetchSemanticsNodes()
            .isNotEmpty()

    @Test
    fun `opened from the app list, Back leaves home like any app`() {
        homeRoleHeldBy("")
        val home = openFromAppList().get()

        home.onBackPressedDispatcher.onBackPressed()

        assertTrue(home.isFinishing)
    }

    @Test
    fun `once PixelBuddy is the home app, Back on it does nothing again`() {
        homeRoleHeldBy("")
        val home = openFromAppList().get()
        homeRoleHeldBy(app.packageName)

        home.onBackPressedDispatcher.onBackPressed()

        assertFalse(home.isFinishing)
    }

    @Test
    fun `while another app is the home app, home opened from the app list stays for the next time`() {
        homeRoleHeldBy("")
        val controller = openFromAppList()

        controller.pause().stop()

        assertFalse(controller.get().isFinishing)
    }

    // The Home button now opens a home of its own: Android keeps it apart from one opened like an app.
    @Test
    fun `once PixelBuddy is the home app, home opened from the app list goes once out of sight`() {
        homeRoleHeldBy("")
        val controller = openFromAppList()
        homeRoleHeldBy(app.packageName)

        controller.pause().stop()

        assertTrue(controller.get().isFinishing)
    }

    @Test
    fun `the home screen the Home button opens stays when out of sight`() {
        homeRoleHeldBy(app.packageName)
        setupDone()
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val controller = Robolectric.buildActivity(MainActivity::class.java, home).setup()

        controller.pause().stop()

        assertFalse(controller.get().isFinishing)
    }

    @Test
    fun `opened from the app list, home offers to become the home app and asks Android`() {
        homeRoleHeldBy("")
        val home = openFromAppList().get()
        compose.waitUntil(TIMEOUT_MS) { offered() }

        compose.onNodeWithText(offer).performClick()

        val request = shadowOf(home).nextStartedActivityForResult
        assertEquals(RoleHomeAppAccess(app).requestIntents().first().action, request.intent.action)
    }

    @Test
    fun `back as the home app, the offer is gone`() {
        homeRoleHeldBy("")
        val controller = openFromAppList()
        compose.waitUntil(TIMEOUT_MS) { offered() }

        homeRoleHeldBy(app.packageName)
        controller.pause().resume()

        compose.waitUntil(TIMEOUT_MS) { !offered() }
        assertTrue(homeShows())
    }

    @Test
    fun `Not now hides the offer until PixelBuddy is opened from the app list again`() {
        homeRoleHeldBy("")
        val controller = openFromAppList()
        compose.waitUntil(TIMEOUT_MS) { offered() }

        compose.onNodeWithText("Not now").performClick()
        compose.waitUntil(TIMEOUT_MS) { !offered() }
        // The same home, opened again from the app list.
        controller.newIntent(EntryActivity.destination(app))

        compose.waitUntil(TIMEOUT_MS) { offered() }
    }

    @Test
    fun `as the home app, home offers nothing`() {
        homeRoleHeldBy(app.packageName)
        setupDone()
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        Robolectric.buildActivity(MainActivity::class.java, home).setup()

        compose.waitUntil(TIMEOUT_MS) { homeShows() }
        assertFalse(offered())
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}

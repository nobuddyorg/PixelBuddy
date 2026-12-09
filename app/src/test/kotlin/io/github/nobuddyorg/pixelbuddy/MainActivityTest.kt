package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.FeatureInfo
import android.content.pm.PackageManager
import android.os.Process
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowRoleManager
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    /** Makes the home role available; an empty holder name means nobody holds it. */
    private fun homeRoleHeldBy(packageName: String) =
        ShadowRoleManager.addRoleHolder(RoleManager.ROLE_HOME, packageName, Process.myUserHandle())

    @Test
    fun `manifest exposes MainActivity as home screen`() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(app.packageName)

        val resolved = app.packageManager.queryIntentActivities(home, 0)

        assertEquals(listOf(MainActivity::class.java.name), resolved.map { it.activityInfo.name })
        assertTrue(resolved.single().activityInfo.exported)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `home stays upright on a phone (#271)`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun `home asks for no orientation on a large screen, where Android would ignore it (#271)`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
    }

    @Test
    fun `role available and not held requests the home role`() {
        homeRoleHeldBy("")

        val action = HomeRole.nextAction(app)

        assertIs<HomeRoleAction.RequestRole>(action)
    }

    @Test
    fun `role already held needs no action`() {
        homeRoleHeldBy(app.packageName)

        assertEquals(HomeRoleAction.None, HomeRole.nextAction(app))
    }

    // Robolectric starts every test with no roles available.
    @Test
    fun `role unavailable falls back to default apps settings`() {
        val action = HomeRole.nextAction(app)

        assertIs<HomeRoleAction.OpenDefaultAppsSettings>(action)
        assertEquals(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, action.intent.action)
    }

    @Test
    fun `the setup sees whether PixelBuddy is the home app`() {
        homeRoleHeldBy(app.packageName)

        val access = RoleHomeAppAccess(app)

        assertTrue(access.isDefault())
        assertEquals(emptyList(), access.requestIntents())
    }

    @Test
    fun `the setup asks with the role dialog, then the default apps screen`() {
        homeRoleHeldBy("")

        val intents = RoleHomeAppAccess(app).requestIntents()

        assertFalse(RoleHomeAppAccess(app).isDefault())
        assertEquals(2, intents.size)
        assertEquals(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, intents[1].action)
    }

    // Robolectric starts every test with no roles available.
    @Test
    fun `without the role the setup opens the home settings`() {
        val intents = RoleHomeAppAccess(app).requestIntents()

        assertEquals(
            listOf(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, Settings.ACTION_HOME_SETTINGS),
            intents.map { it.action },
        )
    }

    @Test
    fun `nothing is started on its own at the first start`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun `back on home does nothing`() {
        homeRoleHeldBy(app.packageName)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val activity = Robolectric.buildActivity(MainActivity::class.java, home).setup().get()

        activity.onBackPressedDispatcher.onBackPressed()

        assertFalse(activity.isFinishing)
    }

    @Test
    fun `back on home does nothing also when picked as home just once`() {
        homeRoleHeldBy("")
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val activity = Robolectric.buildActivity(MainActivity::class.java, home).setup().get()

        activity.onBackPressedDispatcher.onBackPressed()

        assertFalse(activity.isFinishing)
    }

    @Test
    fun `app list works without the broad package visibility permission`() {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)

        assertFalse(info.requestedPermissions.orEmpty().contains("android.permission.QUERY_ALL_PACKAGES"))
    }

    @Test
    fun `a cartridge's Wi-Fi or place needs precise location, never background location, no Wi-Fi to install (#102)`() {
        val info =
            app.packageManager.getPackageInfo(
                app.packageName,
                PackageManager.GET_PERMISSIONS or PackageManager.GET_CONFIGURATIONS,
            )
        val requested = info.requestedPermissions.orEmpty().toList()

        assertTrue("android.permission.ACCESS_FINE_LOCATION" in requested)
        assertTrue("android.permission.ACCESS_COARSE_LOCATION" in requested)
        assertTrue("android.permission.ACCESS_NETWORK_STATE" in requested)
        assertFalse("android.permission.ACCESS_BACKGROUND_LOCATION" in requested)
        val wifi = info.reqFeatures.orEmpty().single { it.name == PackageManager.FEATURE_WIFI }
        assertEquals(0, wifi.flags and FeatureInfo.FLAG_REQUIRED)
    }

    @Test
    fun `home intent is recognised`() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

        assertTrue(MainActivity.isHomeIntent(home))
        assertFalse(MainActivity.isHomeIntent(Intent(Intent.ACTION_VIEW)))
    }
}

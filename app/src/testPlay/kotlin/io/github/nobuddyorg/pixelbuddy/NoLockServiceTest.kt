package io.github.nobuddyorg.pixelbuddy

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertContains
import kotlin.test.assertFalse
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class NoLockServiceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the build from Google Play has no accessibility service, which Play wants a declaration for`() {
        val services =
            context.packageManager
                .getPackageInfo(context.packageName, PackageManager.GET_SERVICES)
                .services
                .orEmpty()
        val permissions = services.map { it.permission }

        // The other service bound from Android's settings is there, so the list is the real one.
        assertContains(permissions, Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE)
        assertFalse(Manifest.permission.BIND_ACCESSIBILITY_SERVICE in permissions)
        assertNull(flavorScreenLock())
    }
}

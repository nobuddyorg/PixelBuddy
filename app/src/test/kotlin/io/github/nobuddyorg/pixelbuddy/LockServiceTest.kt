package io.github.nobuddyorg.pixelbuddy

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeButton
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class LockServiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val controller = Robolectric.buildService(LockService::class.java)

    @After
    fun tearDown() {
        controller.destroy()
    }

    private fun useGestures(gestures: Gestures) =
        runBlocking { app.appContainer.settings.update { it.copy(gestures = gestures) } }

    /** Runs main-thread work until [done], while the settings are read on other threads. */
    private fun idleUntil(done: () -> Boolean) {
        val until = System.currentTimeMillis() + 5_000
        while (!done() && System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test
    fun `the manifest declares a protected accessibility service with its configuration`() {
        val info =
            app.packageManager.getServiceInfo(
                ComponentName(app, LockService::class.java),
                PackageManager.GET_META_DATA,
            )

        assertEquals("android.permission.BIND_ACCESSIBILITY_SERVICE", info.permission)
        assertTrue(info.metaData.containsKey("android.accessibilityservice"))
    }

    @Test
    fun `while connected and a gesture locks, locking performs the lock action`() {
        useGestures(Gestures(doubleTap = GestureAction.Lock))
        assertFalse(LockService.lock())

        val service = controller.create().get()
        service.onServiceConnected()
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(LockService.available.value)
        assertTrue(LockService.lock())
        assertEquals(listOf(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN), shadowOf(service).globalActionsPerformed)
    }

    @Test
    fun `the floating button's power menu, screenshots and recent apps go through the service too (#382)`() {
        val button = HomeButton(enabled = true)
        useGestures(Gestures(button = button).with(Gesture.ButtonTap, GestureAction.PowerMenu))
        assertFalse(LockService.openPowerMenu() || LockService.takeScreenshot() || LockService.openRecents())

        val service = controller.create().get()
        service.onServiceConnected()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(LockService.available.value)

        assertTrue(LockService.openPowerMenu())
        assertTrue(LockService.takeScreenshot())
        assertTrue(LockService.openRecents())
        assertEquals(
            listOf(
                AccessibilityService.GLOBAL_ACTION_POWER_DIALOG,
                AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT,
                AccessibilityService.GLOBAL_ACTION_RECENTS,
            ),
            shadowOf(service).globalActionsPerformed,
        )

        // Turned off, the button asks for nothing any more.
        useGestures(Gestures(button = button.copy(enabled = false)))
        idleUntil { !LockService.available.value }
        assertFalse(LockService.available.value)
    }

    @Test
    fun `once no gesture locks, the service turns itself off`() {
        useGestures(Gestures(doubleTap = GestureAction.Lock))
        controller.create().get().onServiceConnected()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(LockService.available.value)

        useGestures(Gestures())
        idleUntil { !LockService.available.value }

        assertFalse(LockService.available.value)
        assertFalse(LockService.lock())
    }

    @Test
    fun `a cartridge whose gestures lock keeps the service while it is out, and the usual one while it is in (#102)`() {
        val locks =
            Cartridge(
                "00000000000000a1",
                "Night",
                CartridgeContent(gestures = Gestures(doubleTap = GestureAction.Lock)),
            )
        val now = Instant.parse("2026-11-30T10:00:00Z")
        runBlocking {
            app.appContainer.settings.update {
                it.copy(gestures = Gestures(), cartridges = CartridgeSettings(list = listOf(locks)))
            }
        }
        controller.create().get().onServiceConnected()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(LockService.available.value)

        // In, its gesture locks; out again, the usual gestures don't, but the cartridge still does.
        runBlocking { app.appContainer.settings.update { CartridgeSwitch.insert(it, locks.id, now, ZoneOffset.UTC) } }
        runBlocking { app.appContainer.settings.update { CartridgeSwitch.eject(it, now, ZoneOffset.UTC) } }
        idleUntil { !LockService.available.value }
        assertTrue(LockService.available.value)

        // Deleted, nothing locks any more: it turns itself off.
        runBlocking { app.appContainer.settings.update { CartridgeSwitch.delete(it, locks.id, now, ZoneOffset.UTC) } }
        idleUntil { !LockService.available.value }
        assertFalse(LockService.available.value)
    }

    @Test
    fun `unbinding ends locking`() {
        useGestures(Gestures(swipeDown = GestureAction.Lock))
        controller.create().get().onServiceConnected()
        shadowOf(Looper.getMainLooper()).idle()

        controller.unbind()

        assertFalse(LockService.available.value)
    }

    @Test
    fun `the settings intent opens the accessibility settings`() {
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, LockService.settingsIntent().action)
    }
}

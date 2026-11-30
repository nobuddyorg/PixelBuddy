package io.github.nobuddyorg.pixelbuddy

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.FeatureInfo
import android.content.pm.PackageManager
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTag
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTriggers
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast
import java.time.Instant
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A cartridge's NFC tag held to the phone (#102): Android starts PixelBuddy's activity for it. */
@RunWith(AndroidJUnit4::class)
class CartridgeTagActivityTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    private val maps = AppKey("pkg.maps", "pkg.maps.Main", 0)
    private val chat = AppKey("pkg.chat", "pkg.chat.Main", 0)

    private val work =
        Cartridge(
            "00000000000000a1",
            "Work",
            CartridgeContent(apps = CartridgeApps(favorites = listOf(chat)), focus = FocusSettings(apps = setOf(chat))),
        )

    private fun stored(): Settings =
        runBlocking {
            app.appContainer.settings.settings
                .first()
        }

    private fun store(change: (Settings) -> Settings) = runBlocking { app.appContainer.settings.update(change) }

    /** Maps on home, and Work to put in. */
    private fun withWork() =
        store { it.copy(favorites = listOf(maps), cartridges = CartridgeSettings(list = listOf(work))) }

    /** What Android hands over for a tag with [messages]. */
    private fun tag(vararg messages: NdefMessage) =
        Intent(NfcAdapter.ACTION_NDEF_DISCOVERED)
            .setType(CartridgeTag.MIME_TYPE)
            .putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, messages)

    private fun tagOf(id: String) = tag(CartridgeTag.message(id, app.packageName))

    private fun hold(intent: Intent) =
        Robolectric.buildActivity(CartridgeTagActivity::class.java, intent).create().get()

    /** Runs main-thread work until a toast shows, while the settings are written on other threads. */
    private fun toast(): String? {
        val until = System.currentTimeMillis() + 5_000
        while (ShadowToast.getTextOfLatestToast() == null && System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        return ShadowToast.getTextOfLatestToast()
    }

    @Test
    fun `only Android's NFC service can start it, for PixelBuddy's own tags, and it stays out of Recents`() {
        val found =
            app.packageManager.queryIntentActivities(
                Intent(NfcAdapter.ACTION_NDEF_DISCOVERED).setType(CartridgeTag.MIME_TYPE).setPackage(app.packageName),
                0,
            )

        assertEquals(listOf(CartridgeTagActivity::class.java.name), found.map { it.activityInfo.name })
        val info = found.single().activityInfo
        assertTrue(info.exported)
        assertEquals("android.permission.DISPATCH_NFC_MESSAGE", info.permission)
        assertTrue(info.flags and ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS != 0)
        assertTrue(info.flags and ActivityInfo.FLAG_NO_HISTORY != 0)
    }

    @Test
    fun `NFC is asked for, but a phone without it can install PixelBuddy too`() {
        val info =
            app.packageManager.getPackageInfo(
                app.packageName,
                PackageManager.GET_PERMISSIONS or PackageManager.GET_CONFIGURATIONS,
            )

        assertTrue(Manifest.permission.NFC in info.requestedPermissions.orEmpty())
        val nfc = info.reqFeatures.orEmpty().single { it.name == PackageManager.FEATURE_NFC }
        assertEquals(0, nfc.flags and FeatureInfo.FLAG_REQUIRED)
    }

    @Test
    fun `a cartridge's tag puts it in, says so and is gone at once`() {
        withWork()

        val activity = hold(tagOf(work.id))

        assertTrue(activity.isFinishing)
        assertEquals("Work is in", toast())
        assertEquals(work.id, stored().cartridges.loaded)
        assertEquals(listOf(chat), stored().favorites)
    }

    @Test
    fun `like a tap on the slot, a focus that is on stays as it is`() {
        withWork()
        store { it.copy(focus = FocusMode.start(FocusSettings(apps = setOf(maps)), Instant.now(), 60)) }

        hold(tagOf(work.id))

        assertEquals("Work is in", toast())
        assertEquals(setOf(maps), stored().focus.apps)
        assertEquals(listOf(chat), stored().favorites)
    }

    @Test
    fun `held to the tag of the cartridge its Wi-Fi put in, it counts as picked by hand and stays as the Wi-Fi goes`() {
        store {
            val office =
                it.copy(
                    favorites = listOf(maps),
                    cartridges = CartridgeSettings(list = listOf(work.copy(wifi = listOf("Office")))),
                )
            CartridgeTriggers.onWifi(office, "Office", Instant.now(), ZoneId.systemDefault())
        }
        assertEquals(CartridgeCause.Wifi, stored().cartridges.cause)

        hold(tagOf(work.id))

        assertEquals("Work is in", toast())
        assertEquals(CartridgeCause.Manual, stored().cartridges.cause)
        runBlocking { app.appContainer.cartridgeSlot.onWifi(null) }
        assertEquals(work.id, stored().cartridges.loaded)
        assertEquals(listOf(chat), stored().favorites)
    }

    @Test
    fun `a tag of a cartridge that isn't on this phone, deleted or from another one, changes nothing and says so`() {
        withWork()
        val before = stored()

        val activity = hold(tagOf("ffffffffffffffff"))

        assertTrue(activity.isFinishing)
        assertEquals("This tag's cartridge isn't on this phone", toast())
        assertEquals(before, stored())
    }

    @Test
    fun `a damaged tag says so too`() {
        withWork()
        val damaged = NdefMessage(NdefRecord.createMime(CartridgeTag.MIME_TYPE, "?".toByteArray()))

        hold(tag(damaged))

        assertEquals("This tag's cartridge isn't on this phone", toast())
        assertNull(stored().cartridges.loaded)
    }

    @Test
    fun `started without a tag it is just gone`() {
        withWork()

        val activity = hold(Intent(NfcAdapter.ACTION_NDEF_DISCOVERED).setType(CartridgeTag.MIME_TYPE))
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(activity.isFinishing)
        assertEquals(0, ShadowToast.shownToastCount())
    }
}

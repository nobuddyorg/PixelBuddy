package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNfcAdapter
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The phone's NFC for cartridge tags (#102), on Robolectric's NFC adapter. */
@RunWith(AndroidJUnit4::class)
class PlatformCartridgeTagsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    // A phone with NFC; Robolectric's has none.
    @Before
    fun withNfc() = shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC, true)

    private val adapter get() = shadowOf(NfcAdapter.getDefaultAdapter(app))

    /** As on Android 15, before Android could stop an app reacting to tags. */
    private fun tags(sdk: Int = Build.VERSION_CODES.VANILLA_ICE_CREAM) =
        assertNotNull(PlatformCartridgeTags.of(app, sdk))

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun `a phone without NFC offers no tags`() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC, false)

        assertNull(PlatformCartridgeTags.of(app))
    }

    @Test
    fun `tags work while NFC is on`() {
        val tags = tags()

        adapter.setEnabled(false)
        assertEquals(NfcState.Off, tags.state())
        adapter.setEnabled(true)
        assertEquals(NfcState.On, tags.state())
    }

    // Robolectric's NFC never blocks an app: only that asking works is seen here, what a block means is tried below.
    @Test
    fun `on Android 16 and newer, NFC that is on works while Android lets PixelBuddy react to tags`() {
        adapter.setEnabled(true)

        assertEquals(NfcState.On, tags(Build.VERSION.SDK_INT).state())
    }

    @Test
    fun `tags blocked by Android do nothing while NFC is on, and with NFC off Android isn't asked`() {
        assertEquals(NfcState.On, nfcState(enabled = true) { true })
        assertEquals(NfcState.Blocked, nfcState(enabled = true) { false })
        assertEquals(NfcState.Off, nfcState(enabled = false) { error("Asked although NFC is off") })
    }

    @Test
    fun `a phone that says it has no NFC after all blocks nothing`() {
        assertEquals(NfcState.On, nfcState(enabled = true) { throw UnsupportedOperationException() })
    }

    @Test
    fun `NFC turned on and off is followed while collected`() =
        runTest {
            val tags = tags()
            adapter.setEnabled(false)

            tags.states.test {
                assertEquals(NfcState.Off, awaitItem())
                adapter.setEnabled(true)
                app.sendBroadcast(Intent(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED))
                idle()
                assertEquals(NfcState.On, awaitItem())
                // Turning on takes more than one step: only a change counts.
                app.sendBroadcast(Intent(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED))
                idle()
                expectNoEvents()
                adapter.setEnabled(false)
                app.sendBroadcast(Intent(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED))
                idle()
                assertEquals(NfcState.Off, awaitItem())
            }
        }

    @Test
    fun `writing listens only between start and stop, and says how each tag went on the main thread`() {
        val tags = tags()
        adapter.setEnabled(true)
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val results = mutableListOf<TagWriteResult>()

        tags.startWriting(activity, "0123456789abcdef") { results += it }
        assertTrue(adapter.isInReaderMode)
        // A tag of no kind that holds NDEF, like a bank card.
        adapter.dispatchTagDiscovered(ShadowNfcAdapter.createMockTag())
        assertEquals(emptyList(), results)
        idle()
        assertEquals(listOf(TagWriteResult.Unsupported), results)

        tags.stopWriting(activity)
        assertFalse(adapter.isInReaderMode)
    }

    @Test
    fun `NFC's own settings turn it on, and only Android 16 and newer can block tags`() {
        assertEquals(Settings.ACTION_NFC_SETTINGS, tags().settingsIntent().action)
        assertNull(tags().allowIntent())
        assertEquals(
            NfcAdapter.ACTION_CHANGE_TAG_INTENT_PREFERENCE,
            tags(Build.VERSION_CODES.BAKLAVA).allowIntent()?.action,
        )
    }
}

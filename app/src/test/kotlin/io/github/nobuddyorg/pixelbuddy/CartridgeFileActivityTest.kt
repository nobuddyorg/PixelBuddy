package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeArchive
import io.github.nobuddyorg.pixelbuddy.feature.settings.SettingsPage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A cartridge someone shared (#336), opened with PixelBuddy: what Android offers it for, and where it leads. */
@RunWith(AndroidJUnit4::class)
class CartridgeFileActivityTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    private val file = Uri.parse("content://com.example.chat.files/attachments/PixelBuddy-cartridge-Cozy.zip")

    private fun view(
        uri: Uri,
        type: String,
    ) = Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    private fun handlers(intent: Intent) =
        app.packageManager
            .queryIntentActivities(intent.setPackage(app.packageName), 0)
            .map { it.activityInfo.name }

    @Test
    fun `PixelBuddy opens its own cartridge files, and not every zip`() {
        val opens = handlers(view(file, CartridgeArchive.MIME_TYPE))

        assertEquals(listOf(CartridgeFileActivity::class.java.name), opens)
        assertEquals(emptyList(), handlers(view(file, "application/zip")))
        // Only what another app gives it to read: no web pages, no paths.
        assertEquals(emptyList(), handlers(view(Uri.parse("https://example.com/c.zip"), CartridgeArchive.MIME_TYPE)))
        assertEquals(emptyList(), handlers(view(Uri.parse("file:///sdcard/c.zip"), CartridgeArchive.MIME_TYPE)))
    }

    @Test
    fun `it hands the file to the settings' cartridges, with the permission to read it, and is gone`() {
        val activity =
            Robolectric
                .buildActivity(
                    CartridgeFileActivity::class.java,
                    view(file, CartridgeArchive.MIME_TYPE),
                ).create()
                .get()

        val started = shadowOf(activity).nextStartedActivity
        assertEquals(SettingsActivity::class.java.name, started.component?.className)
        assertEquals(file, started.data)
        assertTrue(started.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(SettingsPage.Cartridges.name, started.getStringExtra(SettingsActivity.EXTRA_PAGE))
        // Nothing else of what the other app sent.
        assertEquals(setOf(SettingsActivity.EXTRA_PAGE), started.extras?.keySet())
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `anything else starts nothing`() {
        val intents =
            listOf(
                Intent(Intent.ACTION_SEND).setDataAndType(file, CartridgeArchive.MIME_TYPE),
                view(Uri.parse("file:///sdcard/c.zip"), CartridgeArchive.MIME_TYPE),
                Intent(Intent.ACTION_VIEW),
            )

        for (intent in intents) {
            val activity = Robolectric.buildActivity(CartridgeFileActivity::class.java, intent).create().get()

            assertNull(shadowOf(activity).nextStartedActivity)
            assertTrue(activity.isFinishing)
        }
    }
}

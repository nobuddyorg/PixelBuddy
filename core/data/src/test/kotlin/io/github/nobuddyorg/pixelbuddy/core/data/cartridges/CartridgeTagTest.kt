package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import android.content.Intent
import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.TagLostException
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a cartridge's NFC tag holds, and writing it (#102). Robolectric: NDEF messages are Android's own code. */
@RunWith(AndroidJUnit4::class)
class CartridgeTagTest {
    private val id = "0123456789abcdef"
    private val release = "io.github.nobuddyorg.pixelbuddy"

    private fun discovered(vararg messages: NdefMessage) =
        Intent(NfcAdapter.ACTION_NDEF_DISCOVERED).putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, messages)

    @Test
    fun `the cartridge's record comes first, Android dispatches by it, then the app record`() {
        val records = CartridgeTag.message(id, release).records

        assertEquals(2, records.size)
        assertEquals(NdefRecord.TNF_MIME_MEDIA, records[0].tnf)
        assertEquals("application/vnd.pixelbuddy.cartridge", records[0].toMimeType())
        assertContentEquals(id.toByteArray(Charsets.US_ASCII), records[0].payload)
        assertEquals(NdefRecord.createApplicationRecord(release), records[1])
    }

    @Test
    fun `the id is read back from what Android hands over`() {
        assertEquals(id, CartridgeTag.idFrom(discovered(CartridgeTag.message(id, release))))
        // The first of several messages that is a cartridge's.
        val text = NdefMessage(NdefRecord.createTextRecord("en", "hello"))
        assertEquals(id, CartridgeTag.idFrom(discovered(text, CartridgeTag.message(id, release))))
    }

    @Test
    fun `other tags, other intents and a missing message give nothing`() {
        val uri = NdefMessage(NdefRecord.createUri("https://example.com"))
        val other = NdefMessage(NdefRecord.createMime("application/vnd.example", id.toByteArray()))
        // The app record alone, or first: Android would dispatch by it, not by the cartridge's type.
        val appFirst =
            NdefMessage(
                NdefRecord.createApplicationRecord(release),
                NdefRecord.createMime(CartridgeTag.MIME_TYPE, id.toByteArray()),
            )

        assertNull(CartridgeTag.idFrom(discovered(uri)))
        assertNull(CartridgeTag.idFrom(discovered(other)))
        assertNull(CartridgeTag.idFrom(discovered(appFirst)))
        assertNull(CartridgeTag.idFrom(discovered()))
        assertNull(CartridgeTag.idFrom(Intent(NfcAdapter.ACTION_NDEF_DISCOVERED)))
        assertNull(CartridgeTag.idFrom(Intent(NfcAdapter.ACTION_TECH_DISCOVERED)))
        assertNull(CartridgeTag.idFrom(Intent(Intent.ACTION_MAIN)))
    }

    @Test
    fun `a damaged tag's text comes through, to say it isn't known here`() {
        val damaged = NdefMessage(NdefRecord.createMime(CartridgeTag.MIME_TYPE, "not an id".toByteArray()))

        assertEquals("not an id", CartridgeTag.idFrom(discovered(damaged)))
    }

    @Test
    fun `it fits the smallest common sticker, also for the debug build's own tags`() {
        // An NTAG213 takes an NDEF message of up to 137 bytes.
        assertTrue(CartridgeTag.message(id, release).byteArrayLength <= 137)
        assertTrue(CartridgeTag.message(id, "$release.debug").byteArrayLength <= 137)
    }

    // Writing

    private val message = CartridgeTag.message(id, release)

    /** A tag that holds [maxSize] bytes, or fails as told. */
    private class FakeTarget(
        override val writable: Boolean = true,
        override val maxSize: Int = 137,
        val failure: Exception? = null,
    ) : TagTarget {
        var written: NdefMessage? = null
        var closed = false

        override fun connect() {
            failure?.let { throw it }
        }

        override fun write(message: NdefMessage) {
            written = message
        }

        override fun close() {
            closed = true
        }
    }

    @Test
    fun `a tag is written and let go`() {
        val tag = FakeTarget()

        assertEquals(TagWriteResult.Written, write(tag, message))

        assertEquals(message, tag.written)
        assertTrue(tag.closed)
    }

    @Test
    fun `a locked tag, one too small and one of another kind say so, and nothing is written`() {
        val locked = FakeTarget(writable = false)
        val small = FakeTarget(maxSize = 48)

        assertEquals(TagWriteResult.ReadOnly, write(locked, message))
        assertEquals(TagWriteResult.TooSmall, write(small, message))
        assertEquals(TagWriteResult.Unsupported, write(null, message))
        assertNull(locked.written)
        assertNull(small.written)
        assertTrue(locked.closed && small.closed)
    }

    @Test
    fun `a tag moved away too soon or refusing it fails, and is let go`() {
        listOf(
            TagLostException(),
            IOException(),
            FormatException(),
            SecurityException("Tag is out of date"),
            IllegalStateException(),
        ).forEach { failure ->
            val tag = FakeTarget(failure = failure)

            assertEquals(TagWriteResult.Failed, write(tag, message), failure.toString())
            assertTrue(tag.closed)
        }
    }

    @Test
    fun `a tag that is gone before it is let go was still written`() {
        val tag =
            object : TagTarget by FakeTarget() {
                override fun close() = throw IOException("gone")
            }

        assertEquals(TagWriteResult.Written, write(tag, message))
    }
}

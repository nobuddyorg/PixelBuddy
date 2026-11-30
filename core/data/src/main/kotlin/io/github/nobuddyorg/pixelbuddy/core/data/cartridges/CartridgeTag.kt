package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import androidx.core.content.IntentCompat

/**
 * What a cartridge's NFC tag holds (#102): the cartridge's random id, nothing about the cartridge or its owner, so a
 * renamed cartridge keeps its tags and a tag says nothing to whoever reads it. Android hands a tag to the app that
 * asks for the type of its first record: PixelBuddy asks for [MIME_TYPE]. The app record after it makes Android pick
 * PixelBuddy even if another app asks for that type too, and offers PixelBuddy on a phone without it.
 */
object CartridgeTag {
    /** PixelBuddy's own type. Lowercase: Android writes MIME types in lowercase and matches them exactly. */
    const val MIME_TYPE: String = "application/vnd.pixelbuddy.cartridge"

    /**
     * The tag of cartridge [id], for the app [packageName]: the MIME record first, which Android looks at, then the
     * app record. About 104 bytes, so it fits the smallest common stickers (NTAG213, 137 bytes).
     */
    fun message(
        id: String,
        packageName: String,
    ): NdefMessage =
        NdefMessage(
            NdefRecord.createMime(MIME_TYPE, id.toByteArray(Charsets.US_ASCII)),
            NdefRecord.createApplicationRecord(packageName),
        )

    /**
     * The cartridge id in a tag that Android handed over ([NfcAdapter.ACTION_NDEF_DISCOVERED]); null if [intent] holds
     * no tag of PixelBuddy's. Not checked: a tag of a cartridge that isn't on this phone, or a damaged one, is said so
     * when it isn't found.
     */
    fun idFrom(intent: Intent): String? {
        if (intent.action != NfcAdapter.ACTION_NDEF_DISCOVERED) return null
        val messages =
            IntentCompat.getParcelableArrayExtra(intent, NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
                ?: return null
        return idFrom(messages.filterIsInstance<NdefMessage>())
    }

    /** The id in the first of [messages] whose first record is of PixelBuddy's type. */
    internal fun idFrom(messages: List<NdefMessage>): String? =
        messages.firstNotNullOfOrNull { message ->
            message.records
                .firstOrNull()
                ?.takeIf { it.toMimeType() == MIME_TYPE }
                ?.payload
                ?.toString(Charsets.US_ASCII)
        }
}

package io.github.nobuddyorg.pixelbuddy.core.data.cartridges

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.Closeable
import java.io.IOException

/** How the phone's NFC stands for cartridge tags (#102). */
enum class NfcState {
    /** Tags put cartridges in, and can be written. */
    On,

    /** NFC is off: tags do nothing, and none can be written. */
    Off,

    /**
     * Android 16+: the user stopped PixelBuddy reacting to tags (Android asks after the first one). Tags do nothing
     * until it is allowed again; they can still be written.
     */
    Blocked,
}

/** How writing a tag went (#102). */
enum class TagWriteResult {
    Written,

    /** Locked for good: nothing can be written on it. */
    ReadOnly,

    TooSmall,

    /** Neither NDEF nor ready to be made one, e.g. a bank card. */
    Unsupported,

    /** Moved away too soon, or the tag refused it. */
    Failed,
}

/**
 * The phone's NFC for cartridge tags (#102): whether tags work, and writing one while the write page is in front.
 * Reading needs nothing here: Android starts PixelBuddy for its own tags. Only on phones with NFC
 * ([PlatformCartridgeTags.of]).
 */
interface CartridgeTags {
    /** How NFC stands now. */
    fun state(): NfcState

    /** [state] at once, and again whenever NFC is turned on or off, e.g. in the quick settings; only while collected. */
    val states: Flow<NfcState>

    /**
     * Writes cartridge [id]'s tag on every tag held to the phone, from now until [stopWriting], with [activity] in
     * front: no other app gets those tags meanwhile. Each outcome goes to [onResult], on the main thread.
     */
    fun startWriting(
        activity: Activity,
        id: String,
        onResult: (TagWriteResult) -> Unit,
    )

    fun stopWriting(activity: Activity)

    /** Android's NFC settings, to turn it on. */
    fun settingsIntent(): Intent

    /** Android 16+: Android's page that lets PixelBuddy react to tags again; null before. */
    fun allowIntent(): Intent?
}

/**
 * [CartridgeTags] on Android's NFC adapter. Writing uses reader mode, which only works for the activity in front and
 * ends with it, so nothing listens once the write page is gone. [sdk] is Android's version, so tests can take the way
 * of older ones.
 */
class PlatformCartridgeTags private constructor(
    private val context: Context,
    private val adapter: NfcAdapter,
    private val sdk: Int,
) : CartridgeTags {
    override fun state(): NfcState =
        nfcState(adapter.isEnabled) {
            // Android 16+ lets the user stop an app reacting to tags; before, every app may.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && sdk >= Build.VERSION_CODES.BAKLAVA) {
                adapter.isTagIntentAllowed
            } else {
                true
            }
        }

    override val states: Flow<NfcState> =
        callbackFlow {
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        context: Context,
                        intent: Intent,
                    ) {
                        trySend(state())
                    }
                }
            // Exported: the NFC service sends it from its own app, not from the system. Only it can, as Android
            // protects the broadcast.
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
            send(state())
            awaitClose { context.unregisterReceiver(receiver) }
        }.distinctUntilChanged()

    override fun startWriting(
        activity: Activity,
        id: String,
        onResult: (TagWriteResult) -> Unit,
    ) {
        val message = CartridgeTag.message(id, context.packageName)
        val main = ContextCompat.getMainExecutor(context)
        // Called on NFC's own thread, where talking to the tag may block.
        adapter.enableReaderMode(
            activity,
            { tag ->
                val result = write(target(tag), message)
                main.execute { onResult(result) }
            },
            READER_FLAGS,
            null,
        )
    }

    override fun stopWriting(activity: Activity) = adapter.disableReaderMode(activity)

    override fun settingsIntent(): Intent = Intent(Settings.ACTION_NFC_SETTINGS)

    override fun allowIntent(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && sdk >= Build.VERSION_CODES.BAKLAVA) {
            Intent(NfcAdapter.ACTION_CHANGE_TAG_INTENT_PREFERENCE)
        } else {
            null
        }

    companion object {
        /** Every kind of tag stickers come as; not the barcode kind, which can't be written. */
        private const val READER_FLAGS =
            NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or
                NfcAdapter.FLAG_READER_NFC_V

        /** NFC for cartridge tags on this phone; null without NFC, where tags aren't offered. */
        fun of(
            context: Context,
            sdk: Int = Build.VERSION.SDK_INT,
        ): PlatformCartridgeTags? =
            NfcAdapter.getDefaultAdapter(context)?.let { PlatformCartridgeTags(context.applicationContext, it, sdk) }
    }
}

/**
 * How NFC stands (#102): off unless [enabled], else blocked if Android doesn't let PixelBuddy react to tags
 * ([tagsAllowed], only asked while NFC is on). Apart from the adapter, as Robolectric's never blocks an app.
 */
internal fun nfcState(
    enabled: Boolean,
    tagsAllowed: () -> Boolean,
): NfcState {
    if (!enabled) return NfcState.Off
    val allowed =
        try {
            tagsAllowed()
        } catch (_: UnsupportedOperationException) {
            // No NFC after all: nothing to block.
            true
        }
    return if (allowed) NfcState.On else NfcState.Blocked
}

/** A tag as writing sees it (#102), so [write] can be tried without one. */
internal interface TagTarget : Closeable {
    fun connect()

    /** Whether it can be written, once connected. */
    val writable: Boolean

    /** How many bytes it takes, once connected. */
    val maxSize: Int

    fun write(message: NdefMessage)
}

/** [tag] to write on: an NDEF tag, or an empty one that writing formats; null for any other kind. */
internal fun target(tag: Tag): TagTarget? =
    Ndef.get(tag)?.let(::NdefTarget) ?: NdefFormatable.get(tag)?.let(::FormatableTarget)

/** Writes [message] on [target]: what it held before is replaced. The tag is never locked. */
internal fun write(
    target: TagTarget?,
    message: NdefMessage,
): TagWriteResult {
    if (target == null) return TagWriteResult.Unsupported
    return try {
        target.connect()
        when {
            !target.writable -> {
                TagWriteResult.ReadOnly
            }

            target.maxSize < message.byteArrayLength -> {
                TagWriteResult.TooSmall
            }

            else -> {
                target.write(message)
                TagWriteResult.Written
            }
        }
    } catch (_: IOException) {
        // Also a tag that moved away (TagLostException).
        TagWriteResult.Failed
    } catch (_: FormatException) {
        TagWriteResult.Failed
    } catch (_: SecurityException) {
        // A tag Android no longer knows: it went and came back.
        TagWriteResult.Failed
    } catch (_: IllegalStateException) {
        TagWriteResult.Failed
    } finally {
        try {
            target.close()
        } catch (_: IOException) {
            // Gone already: nothing to close.
        }
    }
}

private class NdefTarget(
    private val ndef: Ndef,
) : TagTarget {
    override fun connect() = ndef.connect()

    override val writable: Boolean get() = ndef.isWritable

    override val maxSize: Int get() = ndef.maxSize

    override fun write(message: NdefMessage) = ndef.writeNdefMessage(message)

    override fun close() = ndef.close()
}

/** An empty tag that isn't NDEF yet: formatting it writes the message. Whether it is big enough shows only then. */
private class FormatableTarget(
    private val tag: NdefFormatable,
) : TagTarget {
    override fun connect() = tag.connect()

    override val writable: Boolean get() = true

    override val maxSize: Int get() = Int.MAX_VALUE

    override fun write(message: NdefMessage) = tag.format(message)

    override fun close() = tag.close()
}

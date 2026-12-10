package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTags
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.NfcState
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.TagWriteResult
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings

/**
 * Writing a cartridge onto an NFC tag (#102), out of the settings route (#255): NFC's state ([nfc]) and how the last
 * tag held to the phone went ([written]); a tag written is noted on its cartridge through [onUpdate]. Nothing to keep
 * across a recreation: NFC is asked anew, and each visit of the write page waits for a tag again.
 */
internal class CartridgeTagWriting(
    private val onUpdate: ((Settings) -> Settings) -> Unit,
    nfc: NfcState?,
) {
    /** NFC's state; null on a phone without NFC. */
    var nfc by mutableStateOf(nfc)
        private set

    /** How the last tag on the write page went; null while it waits for one. */
    var written by mutableStateOf<TagWriteResult?>(null)
        private set

    /** What a cartridge's pages show of NFC; none without it. */
    val ui: CartridgeNfcUi? get() = nfc?.let { CartridgeNfcUi(it, written) }

    /** The cartridge [id] whose write page is in front ([onTagPage]), while NFC can write; null for none. */
    fun writing(
        id: String?,
        onTagPage: Boolean,
    ): String? = id?.takeIf { onTagPage && nfc != null && nfc != NfcState.Off }

    /** NFC changed, e.g. switched in the quick settings. */
    fun nfcChanged(state: NfcState) {
        nfc = state
    }

    /** A tag was held to the phone for the cartridge [id]: written, it is noted on the cartridge. */
    fun tagHeld(
        id: String,
        result: TagWriteResult,
    ) {
        written = result
        if (result == TagWriteResult.Written) onUpdate { it.withCartridges { c -> c.withNfcTag(id) } }
    }

    /** Another page or cartridge: the next visit of the write page waits for a tag again. */
    fun newVisit() {
        written = null
    }
}

/**
 * The [CartridgeTagWriting] of the settings on [page], with its effects. NFC is asked anew while a cartridge's page
 * is in front, e.g. back from Android's NFC settings or switched in the quick settings meanwhile. Only while the write
 * page of the cartridge [open] (stored; [chosen] is the one picked) is in front, every tag held to the phone gets that
 * cartridge and no other app gets it; off once the page is left or the settings go out of sight, so nothing listens
 * for tags after. Each page or cartridge shown waits for a tag again.
 */
@Composable
internal fun rememberCartridgeTagWriting(
    tags: CartridgeTags?,
    onUpdate: ((Settings) -> Settings) -> Unit,
    page: SettingsPage,
    chosen: String?,
    open: String?,
): CartridgeTagWriting {
    val writing = remember(tags) { CartridgeTagWriting(onUpdate, tags?.state()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val onCartridgePage = page == SettingsPage.CartridgeEditor || page == SettingsPage.CartridgeTag
    LaunchedEffect(tags, onCartridgePage, lifecycle) {
        if (tags != null && onCartridgePage) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { tags.states.collect(writing::nfcChanged) }
        }
    }
    LaunchedEffect(writing, page, chosen) { writing.newVisit() }
    val activity = LocalActivity.current
    val id = writing.writing(open, onTagPage = page == SettingsPage.CartridgeTag)
    if (id != null && activity != null && tags != null) {
        LifecycleResumeEffect(tags, activity, id) {
            tags.startWriting(activity, id) { result -> writing.tagHeld(id, result) }
            onPauseOrDispose { tags.stopWriting(activity) }
        }
    }
    return writing
}

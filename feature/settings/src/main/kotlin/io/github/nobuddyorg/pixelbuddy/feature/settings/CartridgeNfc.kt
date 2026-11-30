package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.NfcState
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.TagWriteResult
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme

/** NFC for the cartridges' tags as the settings show it (#102). */
data class CartridgeNfcUi(
    val state: NfcState = NfcState.On,
    /** How the last tag held to the phone on the write page went; null while it waits for one. */
    val written: TagWriteResult? = null,
)

/**
 * A cartridge's NFC tag in its editor (#102): what a tag does and holds, and the way to write one. Only a cartridge that
 * has a tag says why it does nothing now (NFC off, or blocked by Android): the others don't use NFC yet.
 */
@Composable
internal fun CartridgeNfcSection(
    cartridge: Cartridge,
    state: NfcState,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        BasicText(stringResource(R.string.cartridge_nfc), style = BodyStyle, modifier = Modifier.padding(top = 8.dp))
        BasicText(stringResource(R.string.cartridge_nfc_text), style = MutedStyle)
        if (cartridge.nfcTag) NfcHint(state, onAction)
        TextButton(
            stringResource(
                if (cartridge.nfcTag) R.string.cartridge_nfc_write_another else R.string.cartridge_nfc_write,
            ),
            { onAction(SettingsAction.Navigate(SettingsPage.CartridgeTag)) },
        )
    }
}

/** For the list of cartridges (#102): "NFC tag" if a tag was written for [cartridge], else null. */
@Composable
internal fun cartridgeNfcSummary(cartridge: Cartridge): String? =
    if (cartridge.nfcTag) stringResource(R.string.cartridge_nfc_short) else null

/**
 * Writing a cartridge's NFC tag (#102): while this page is in front, every tag held to the phone gets the cartridge's
 * id, and the page says how it went. With NFC off it offers Android's NFC settings instead.
 */
@Composable
internal fun CartridgeTagPage(
    cartridge: Cartridge,
    nfc: CartridgeNfcUi,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(
            stringResource(R.string.cartridge_nfc_for, cartridge.label),
            style = BodyStyle.copy(color = PixelBuddyTheme.style.accent),
        )
        Spacer(Modifier.height(8.dp))
        if (nfc.state != NfcState.Off) {
            BasicText(
                when (nfc.written) {
                    null -> stringResource(R.string.cartridge_nfc_hold)
                    TagWriteResult.Written -> stringResource(R.string.cartridge_nfc_written, cartridge.label)
                    TagWriteResult.ReadOnly -> stringResource(R.string.cartridge_nfc_read_only)
                    TagWriteResult.TooSmall -> stringResource(R.string.cartridge_nfc_too_small)
                    TagWriteResult.Unsupported -> stringResource(R.string.cartridge_nfc_unsupported)
                    TagWriteResult.Failed -> stringResource(R.string.cartridge_nfc_failed)
                },
                style = BodyStyle,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        NfcHint(nfc.state, onAction)
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.cartridge_nfc_replaces), style = MutedStyle)
    }
}

/** Why tags do nothing now, and the way to change it: NFC is off, or Android doesn't let PixelBuddy react to tags. */
@Composable
private fun NfcHint(
    state: NfcState,
    onAction: (SettingsAction) -> Unit,
) {
    if (state == NfcState.On) return
    val off = state == NfcState.Off
    Column {
        BasicText(
            stringResource(if (off) R.string.cartridge_nfc_off else R.string.cartridge_nfc_blocked),
            style = BodyStyle,
            modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        TextButton(
            stringResource(if (off) R.string.cartridge_nfc_turn_on else R.string.cartridge_nfc_allow),
            { onAction(if (off) SettingsAction.OpenNfcSettings else SettingsAction.AllowNfcTags) },
        )
    }
}

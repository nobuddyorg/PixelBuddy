package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeCause
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePart
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelFieldFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Changes the cartridges (#102) alone. */
internal typealias CartridgesUpdate = ((CartridgeSettings) -> CartridgeSettings) -> Unit

/** This update, for the cartridges (#102) alone. */
internal fun (((Settings) -> Settings) -> Unit).cartridges(): CartridgesUpdate =
    { change -> this { it.withCartridges(change) } }

/** The main page's line for cartridges (#102): none yet, else the one in the slot and how many there are. */
@Composable
internal fun cartridgesSummary(cartridges: CartridgeSettings): String {
    val count = cartridges.cartridges.size
    val current = cartridges.current
    return when {
        count == 0 -> stringResource(R.string.cartridges_summary_none)
        current != null -> pluralStringResource(R.plurals.cartridges_summary_in, count, current.label, count)
        else -> pluralStringResource(R.plurals.cartridges_summary_out, count, count)
    }
}

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val cartridgesEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.Cartridges,
        section = SettingsSection.Behaviour,
        keywords = R.string.keywords_cartridges,
        settings =
            listOf(
                R.string.cartridges_new,
                R.string.cartridges_export_all,
                R.string.cartridges_import,
                R.string.cartridges_on_home,
            ),
    ) { state -> cartridgesSummary(state.settings.cartridges) }

/**
 * Cartridges (#102): what they are, the one in the slot with "Eject", every cartridge in its order (a tap opens its
 * editor), making a new one, at most [CartridgeSettings.MAX_CARTRIDGES], all of them as a file and an import of one
 * (#335), with what the last said ([fileMessage]), and whether home shows the slot.
 */
@Composable
internal fun CartridgesPage(
    cartridges: CartridgeSettings,
    update: CartridgesUpdate,
    onAction: (SettingsAction) -> Unit,
    fileMessage: CartridgeFileMessage? = null,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.cartridges_text), style = MutedStyle)
        SectionHeader(stringResource(R.string.cartridges_slot))
        val current = cartridges.current
        BasicText(
            current?.label ?: stringResource(R.string.cartridges_slot_empty),
            style = if (current != null) BodyStyle.copy(color = PixelBuddyTheme.style.accent) else BodyStyle,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (current != null && cartridges.cause == CartridgeCause.Wifi) {
            BasicText(stringResource(R.string.cartridge_wifi_put_in), style = MutedStyle)
        }
        if (current != null && cartridges.cause == CartridgeCause.Place) {
            BasicText(stringResource(R.string.cartridge_place_put_in), style = MutedStyle)
        }
        if (current != null) {
            TextButton(stringResource(R.string.cartridges_eject), { onAction(SettingsAction.EjectCartridge) })
        }
        SectionHeader(stringResource(R.string.cartridges_yours))
        val list = cartridges.cartridges
        if (list.isEmpty()) BasicText(stringResource(R.string.cartridges_empty), style = BodyStyle)
        list.forEach { cartridge ->
            key(cartridge.id) {
                ListRow(
                    title =
                        if (cartridge.id == current?.id) {
                            stringResource(R.string.cartridges_title_in, cartridge.label)
                        } else {
                            cartridge.label
                        },
                    subtitle =
                        listOfNotNull(
                            partsSummary(cartridge.parts),
                            cartridgeNfcSummary(cartridge),
                            cartridgeWifiSummary(cartridge),
                            cartridgePlaceSummary(cartridge),
                        ).joinToString(" · "),
                    onClick = { onAction(SettingsAction.OpenCartridge(cartridge.id)) },
                    onClickLabel = openLabel(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            stringResource(R.string.cartridges_new),
            { onAction(SettingsAction.NewCartridge) },
            enabled = !cartridges.isFull,
        )
        TextButton(
            stringResource(R.string.cartridges_save_complete),
            { onAction(SettingsAction.SaveCompleteState) },
            enabled = !cartridges.isFull,
        )
        BasicText(
            if (cartridges.isFull) {
                stringResource(R.string.cartridges_full, CartridgeSettings.MAX_CARTRIDGES)
            } else {
                stringResource(R.string.cartridges_new_hint)
            },
            style = MutedStyle,
        )
        // As files (#335): all of them at once here, one from its own page.
        SectionHeader(stringResource(R.string.cartridges_files))
        BasicText(stringResource(R.string.cartridges_files_text), style = MutedStyle)
        TextButton(
            stringResource(R.string.cartridges_export_all),
            { onAction(SettingsAction.ExportAllCartridges) },
            enabled = list.isNotEmpty(),
        )
        TextButton(
            stringResource(R.string.cartridges_import),
            { onAction(SettingsAction.ImportCartridges) },
            enabled = !cartridges.isFull,
        )
        if (fileMessage != null) FileMessage(fileMessage)
        SectionHeader(stringResource(R.string.cartridges_home))
        ToggleRow(
            title = stringResource(R.string.cartridges_on_home),
            subtitle = stringResource(R.string.cartridges_on_home_summary),
            checked = cartridges.showOnHome,
            onChange = { on -> update { it.copy(showOnHome = on) } },
        )
        Spacer(Modifier.height(8.dp))
        BasicText(stringResource(R.string.cartridges_backup), style = MutedStyle)
    }
}

/**
 * One cartridge's editor (#102): its name, putting it in or ejecting it, the parts it changes, what else puts it in
 * and deleting it, which asks first. What else is one section: its NFC tag, where the phone has [nfc], the Wi-Fi
 * networks, where Wi-Fi is offered ([wifi]), and its place, where places are offered ([place]); none without any. The
 * name is stored once typing pauses, on Done and when the page is left; a blank one keeps the name it has. A new
 * cartridge's name ([focusName]) takes the keyboard at once, selected, so typing replaces it. While a focus is on until
 * [focusUntil] (#95), the page says the cartridge's focus part waits for it. "Share cartridge" gives it to someone
 * else (#336); "Export cartridge" saves it as a file of its own (#335), with what that said ([fileMessage]).
 */
@Composable
internal fun CartridgeEditorPage(
    cartridge: Cartridge,
    cartridges: CartridgeSettings,
    focusName: Boolean,
    focusUntil: String?,
    update: CartridgesUpdate,
    onAction: (SettingsAction) -> Unit,
    nfc: CartridgeNfcUi? = null,
    wifi: CartridgeWifiUi? = null,
    place: CartridgePlaceUi? = null,
    fileMessage: CartridgeFileMessage? = null,
) {
    val inSlot = cartridges.loaded == cartridge.id
    Column {
        SectionHeader(stringResource(R.string.cartridge_name))
        // A new field per cartridge, so it starts with its name.
        key(cartridge.id) { CartridgeNameField(cartridge, focusName, update) }
        Spacer(Modifier.height(8.dp))
        if (inSlot) {
            BasicText(
                stringResource(R.string.cartridge_is_in),
                style = BodyStyle.copy(color = PixelBuddyTheme.style.accent),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(stringResource(R.string.cartridges_eject), { onAction(SettingsAction.EjectCartridge) })
        } else {
            TextButton(
                stringResource(R.string.cartridge_insert),
                { onAction(SettingsAction.InsertCartridge(cartridge.id)) },
            )
        }
        SectionHeader(stringResource(R.string.cartridge_parts))
        BasicText(stringResource(R.string.cartridge_parts_text), style = MutedStyle)
        val parts = cartridge.parts
        CartridgePart.entries.forEach { part ->
            ToggleRow(
                title = stringResource(part.title),
                subtitle = stringResource(part.summary),
                checked = part in parts,
                onChange = { on ->
                    onAction(SettingsAction.SetCartridgeParts(cartridge.id, if (on) parts + part else parts - part))
                },
            )
        }
        val waits = CartridgePart.Focus in parts && CartridgePart.Focus !in cartridges.appliedParts
        if (inSlot && waits && focusUntil != null) {
            BasicText(stringResource(R.string.cartridge_focus_waits, focusUntil), style = MutedStyle)
        }
        // Besides by hand, in one section: a tag, where the phone has NFC, its Wi-Fi and its place, where offered.
        if (nfc != null || wifi != null || place != null) {
            SectionHeader(stringResource(R.string.cartridge_triggers))
            BasicText(stringResource(R.string.cartridge_triggers_text), style = MutedStyle)
            if (nfc != null) CartridgeNfcSection(cartridge, nfc.state, onAction)
            if (wifi != null) CartridgeWifiSection(cartridge, wifi, update, onAction)
            if (place != null) CartridgePlaceSection(cartridge, place, update, onAction)
        }
        Spacer(Modifier.height(16.dp))
        // With a friend (#336), through the share sheet, after a list of what goes along.
        TextButton(stringResource(R.string.cartridge_share), { onAction(SettingsAction.ShareCartridge(cartridge.id)) })
        TextButton(
            stringResource(R.string.cartridge_export),
            { onAction(SettingsAction.ExportCartridge(cartridge.id)) },
        )
        if (fileMessage != null) FileMessage(fileMessage)
        TextButton(
            stringResource(R.string.cartridge_delete),
            { onAction(SettingsAction.DeleteCartridge(cartridge.id)) },
        )
    }
}

/** What the last cartridge export or import said (#335), read out as it changes. */
@Composable
private fun FileMessage(message: CartridgeFileMessage) {
    BasicText(
        message.resolve(),
        style = BodyStyle,
        modifier = Modifier.padding(vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** The cartridge's name as a field; what is typed is stored once typing pauses, on Done and when it goes. */
@Composable
private fun CartridgeNameField(
    cartridge: Cartridge,
    focus: Boolean,
    update: CartridgesUpdate,
) {
    val name = Cartridge.clean(cartridge.name).orEmpty()
    val state = rememberTextFieldState(name, if (focus) TextRange(0, name.length) else TextRange(name.length))
    val stored by rememberUpdatedState(cartridge.name)
    val change by rememberUpdatedState(update)
    // Only a name that differs: no write while nothing was typed, none for a blank one.
    val save: (String) -> Unit = { text ->
        val clean = Cartridge.clean(text)
        if (clean != null && clean != stored) change { it.renamed(cartridge.id, clean) }
    }
    LaunchedEffect(state) {
        // Once typing pauses: not a write per letter.
        snapshotFlow { state.text.toString() }.collectLatest { text ->
            delay(NAME_DELAY_MILLIS)
            save(text)
        }
    }
    DisposableEffect(state) { onDispose { save(state.text.toString()) } }
    val focusRequester = remember { FocusRequester() }
    if (focus) LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    val hint = stringResource(R.string.cartridge_name_hint)
    BasicTextField(
        state = state,
        inputTransformation = InputTransformation.maxLengthTrim(Cartridge.MAX_NAME),
        textStyle = BodyStyle,
        cursorBrush = SolidColor(PixelBuddyTheme.style.accent),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        onKeyboardAction = { done ->
            save(state.text.toString())
            done()
        },
        modifier =
            Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .semantics { contentDescription = hint },
        decorator = { field ->
            PixelFieldFrame(field) { if (state.text.isEmpty()) BasicText(hint, style = MutedStyle) }
        },
    )
}

/** What a cartridge changes, in short and in the settings' order, e.g. "Favorites, Look"; or that it changes nothing. */
@Composable
internal fun partsSummary(parts: Set<CartridgePart>): String {
    val labels = CartridgePart.entries.filter { it in parts }.map { stringResource(it.short) }
    return if (labels.isEmpty()) stringResource(R.string.cartridge_parts_none) else labels.joinToString(", ")
}

private val CartridgePart.title: Int
    get() =
        when (this) {
            CartridgePart.Apps -> R.string.cartridge_part_apps
            CartridgePart.Look -> R.string.cartridge_part_look
            CartridgePart.Icons -> R.string.cartridge_part_icons
            CartridgePart.Gestures -> R.string.cartridge_part_gestures
            CartridgePart.Focus -> R.string.cartridge_part_focus
            CartridgePart.Limits -> R.string.cartridge_part_limits
            CartridgePart.Rest -> R.string.cartridge_part_rest
        }

private val CartridgePart.summary: Int
    get() =
        when (this) {
            CartridgePart.Apps -> R.string.cartridge_part_apps_summary
            CartridgePart.Look -> R.string.cartridge_part_look_summary
            CartridgePart.Icons -> R.string.cartridge_part_icons_summary
            CartridgePart.Gestures -> R.string.cartridge_part_gestures_summary
            CartridgePart.Focus -> R.string.cartridge_part_focus_summary
            CartridgePart.Limits -> R.string.cartridge_part_limits_summary
            CartridgePart.Rest -> R.string.cartridge_part_rest_summary
        }

private val CartridgePart.short: Int
    get() =
        when (this) {
            CartridgePart.Apps -> R.string.cartridge_short_apps
            CartridgePart.Look -> R.string.cartridge_short_look
            CartridgePart.Icons -> R.string.cartridge_short_icons
            CartridgePart.Gestures -> R.string.cartridge_short_gestures
            CartridgePart.Focus -> R.string.cartridge_short_focus
            CartridgePart.Limits -> R.string.cartridge_short_limits
            CartridgePart.Rest -> R.string.cartridge_short_rest
        }

/** Long enough for a pause in typing, short enough that leaving at once rarely needs the save on the way out. */
private const val NAME_DELAY_MILLIS = 400L

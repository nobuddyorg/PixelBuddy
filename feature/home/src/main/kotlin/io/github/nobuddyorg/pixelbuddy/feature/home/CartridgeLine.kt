package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.headerLineSpace
import io.github.nobuddyorg.pixelbuddy.core.designsystem.pixelPanel
import io.github.nobuddyorg.pixelbuddy.core.designsystem.spaced
import kotlin.math.max

/** A cartridge the slot can put in (#102): its id and the name it shows. */
internal data class CartridgeChoice(
    val id: String,
    val name: String,
)

/**
 * The cartridge slot under the date (#102): a small pixel cartridge and the name of the one in, or a quiet "No
 * cartridge". A tap lists the cartridges to put another one in or eject it ([CartridgePicker]), a long press
 * [onEdit]: their settings. Calm: no animation, the line just says what is in. TalkBack reads it as one button.
 *
 * [spaceAbove] and [spaceBelow] are the space around it as it shows, from the date's letters to its letters, and from
 * its letters to what follows; its touch target then reaches past it without taking space. [below] is what shows as
 * empty under it but belongs to what follows: null for another line of the header, else the space down to the first
 * icon.
 */
@Composable
internal fun CartridgeLine(
    choices: List<CartridgeChoice>,
    /** The id of the cartridge in the slot; null for none. */
    loaded: String?,
    onInsert: (String) -> Unit,
    onEject: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    /** Where the line sits, like the clock above it. */
    align: Alignment.Horizontal = Alignment.Start,
    /** Changes whenever Home is pressed: that closes the list, like any other view. */
    resetKey: Int = 0,
    /** Null: its touch target right under the date. */
    spaceAbove: Dp? = null,
    /** Null: its touch target right above what follows. */
    spaceBelow: Dp? = null,
    below: Dp? = null,
) {
    var open by remember(resetKey) { mutableStateOf(false) }
    val name = choices.firstOrNull { it.id == loaded }?.name
    val none = stringResource(R.string.home_cartridge_none)
    val description = name?.let { stringResource(R.string.home_cartridge_description, it) } ?: none
    val switchLabel = stringResource(R.string.home_cartridge_switch)
    val settingsLabel = stringResource(R.string.home_open_its_settings)
    val colour = if (name != null) PixelBuddyTheme.style.text else PixelBuddyTheme.style.textMuted
    // Its letters sit in its touch target like those of the header's other lines.
    val lineSpace = headerLineSpace(PixelText.small)
    Box(
        contentAlignment =
            when (align) {
                Alignment.CenterHorizontally -> Alignment.Center
                Alignment.End -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            },
        modifier =
            modifier
                .fillMaxWidth()
                .spaced(
                    top = spaceAbove?.let { it - lineSpace.belowLetters - lineSpace.aboveLetters } ?: 0.dp,
                    bottom =
                        spaceBelow?.let {
                            it - lineSpace.belowLetters - (below ?: lineSpace.aboveLetters)
                        } ?: 0.dp,
                    end = LineEnd,
                ).heightIn(min = 48.dp)
                .combinedClickable(onLongClick = onEdit, onClick = { open = true })
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick(label = switchLabel) {
                        open = true
                        true
                    }
                    onLongClick(label = settingsLabel) {
                        onEdit()
                        true
                    }
                },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CartridgeGlyph(colour)
            BasicText(
                name ?: none,
                style = PixelText.small.copy(color = colour),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (open) {
            CartridgePicker(
                choices = choices,
                loaded = loaded,
                onInsert = onInsert,
                onEject = onEject,
                onEdit = onEdit,
                onDismiss = { open = false },
            )
        }
    }
}

/**
 * The cartridges to put in (#102), in the look of an app's menu, below the slot or above it, or where [position]
 * puts it: each by its name, the one in marked; then "Eject" while one is in and "Edit cartridges". Picking one closes
 * it; so do Back and a tap outside ([onDismiss]).
 */
@Composable
internal fun CartridgePicker(
    choices: List<CartridgeChoice>,
    loaded: String?,
    onInsert: (String) -> Unit,
    onEject: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    position: PopupPositionProvider = BelowOrAboveAnchor,
) {
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        CartridgePickerContent(
            choices = choices,
            loaded = loaded,
            onInsert = { id ->
                onDismiss()
                onInsert(id)
            },
            onEject = {
                onDismiss()
                onEject()
            },
            onEdit = {
                onDismiss()
                onEdit()
            },
        )
    }
}

/** In the middle of the window: for the list a gesture opens, wherever home is (#102). */
internal object CentredInWindow : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset =
        IntOffset(
            ((windowSize.width - popupContentSize.width) / 2).coerceAtLeast(0),
            ((windowSize.height - popupContentSize.height) / 2).coerceAtLeast(0),
        )
}

/** What [CartridgePicker] shows. Where it is taller than the screen, e.g. with the largest font, it scrolls. */
@Composable
internal fun CartridgePickerContent(
    choices: List<CartridgeChoice>,
    loaded: String?,
    onInsert: (String) -> Unit,
    onEject: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.home_cartridge_title)
    val text = PixelBuddyTheme.style.text
    Column(
        modifier
            .pixelPanel(PixelShapes.large)
            .semantics { paneTitle = title }
            .widthIn(min = 220.dp)
            .width(IntrinsicSize.Max)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
    ) {
        BasicText(
            title,
            style = PixelText.small,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        choices.forEach { choice ->
            if (choice.id == loaded) {
                // In already: a tap only closes the list.
                MenuItem(stringResource(R.string.home_cartridge_in, choice.name), color = text) { onInsert(choice.id) }
            } else {
                MenuItem(choice.name) { onInsert(choice.id) }
            }
        }
        MenuDivider()
        if (loaded != null) MenuItem(stringResource(R.string.home_cartridge_eject), onClick = onEject)
        MenuItem(stringResource(R.string.home_cartridge_edit), color = text, onClick = onEdit)
    }
}

/**
 * A small pixel cartridge in [colour], like the battery's HP bar: in whole screen pixels, [CartridgeSymbol] rows of
 * them, about as high as the text next to it.
 */
@Composable
internal fun CartridgeGlyph(
    colour: Color,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val rows = CartridgeSymbol.size
    val columns = CartridgeSymbol.maxOf { it.length }
    val cell = max(1, (with(density) { GlyphHeight.toPx() } / rows).toInt())
    Canvas(modifier.size(with(density) { (columns * cell).toDp() }, with(density) { (rows * cell).toDp() })) {
        val px = cell.toFloat()
        CartridgeSymbol.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == 'X') drawRect(colour, Offset(x * px, y * px), Size(px, px))
            }
        }
    }
}

/** A game cartridge seen from the front: the cut corner, the label and the contacts at the bottom. */
internal val CartridgeSymbol =
    listOf(
        "XXXXXXX.",
        "X.....XX",
        "X.XXXX.X",
        "X.XXXX.X",
        "X.XXXX.X",
        "X......X",
        "XXXXXXXX",
        ".X.X.X.X",
    )

private val GlyphHeight = 14.dp

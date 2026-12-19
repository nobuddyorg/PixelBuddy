package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundSource
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropCrop
import io.github.nobuddyorg.pixelbuddy.core.designsystem.DitheredSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.HomeBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.clipRound

/**
 * The worlds over the sky as cards (#337), two or more side by side as the width allows, each with its name under a
 * still picture of its landmark: None first, then the worlds, and your own picture last where one can be picked
 * ([background]). The world home has is marked. A tap on a world opens its full preview ([SettingsAction.PreviewWorld]),
 * where it is chosen; TalkBack can also choose it right away. None and your own picture are chosen with a tap.
 */
@Composable
internal fun WorldPicker(
    appearance: Appearance,
    background: BackgroundUi,
    update: Update,
    onAction: (SettingsAction) -> Unit,
) {
    val picture = appearance.background
    // The worlds, and null for your own picture where one can be picked.
    val cards: List<Backdrop?> = Backdrop.entries + if (background.available) listOf(null) else emptyList()
    CardGrid(cards) { backdrop, modifier ->
        if (backdrop == null) {
            WorldCard(
                name = stringResource(R.string.world_card_own_picture),
                current = picture.source == BackgroundSource.Picture,
                onClick = {
                    // The picture comes first, as with the background's own choice above.
                    if (picture.image == null) {
                        onAction(SettingsAction.PickBackground)
                    } else {
                        update.appearance { it.withBackgroundSource(BackgroundSource.Picture) }
                    }
                },
                onClickLabel = stringResource(R.string.world_card_choose),
                modifier = modifier,
            ) {
                if (picture.image != null) {
                    HomeBackground(Modifier.matchParentSize())
                } else {
                    DitheredSky(Modifier.matchParentSize())
                    BasicText("+", style = TitleStyle, modifier = Modifier.align(Alignment.Center))
                }
            }
        } else {
            val none = backdrop == Backdrop.None
            val choose = { update.appearance { it.copy(backdrop = backdrop) } }
            WorldCard(
                name = stringResource(backdrop.label),
                current = backdrop == appearance.backdrop,
                onClick = if (none) choose else ({ onAction(SettingsAction.PreviewWorld(backdrop)) }),
                onClickLabel = stringResource(if (none) R.string.world_card_choose else R.string.preview),
                // Straight from the card, without the preview: for TalkBack and Switch Access.
                onChoose = choose.takeIf { !none },
                modifier = modifier,
            ) { WorldCardPicture(backdrop, appearance) }
        }
    }
}

/**
 * The worlds of the world of the day (#329) as cards (#337), each with a checkbox before its name: whether it takes part.
 * The last one taking part can't be left out.
 */
@Composable
internal fun WorldOfTheDayCards(
    appearance: Appearance,
    update: Update,
) {
    val taking = appearance.backdropsOfTheDay
    CardGrid(Backdrop.worlds) { world, modifier ->
        WorldCheckCard(
            name = stringResource(world.label),
            checked = world in taking,
            // The last world taking part can't be left out: at least one stays.
            enabled = taking != listOf(world),
            onChange = { on -> update.appearance { it.withBackdropOfTheDay(world, on) } },
            modifier = modifier,
        ) { WorldCardPicture(world, appearance) }
    }
}

/** [backdrop]'s picture on a card: its landmark over the sky as home has it now, or only the sky for None. */
@Composable
internal fun WorldCardPicture(
    backdrop: Backdrop,
    appearance: Appearance,
) {
    val world = backdrop.world
    if (world == null) {
        DitheredSky(Modifier.fillMaxWidth().aspectRatio(CARD_ASPECT))
    } else {
        BackdropCrop(world, Modifier.fillMaxWidth().aspectRatio(CARD_ASPECT), dithering = appearance.dithering)
    }
}

/** A [card] for each of [items], in rows of two, or more where each still gets [MIN_CARD_WIDTH]. */
@Composable
private fun <T> CardGrid(
    items: List<T>,
    card: @Composable (T, Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val columns = maxOf(2, ((maxWidth + CARD_GAP) / (MIN_CARD_WIDTH + CARD_GAP)).toInt())
        Column(verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
            items.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                    row.forEach { item -> card(item, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * A card: [picture] in a frame, and [name] under it; the [current] one framed and named in the accent with the
 * press cursor. TalkBack reads it as one button: its name, "Chosen" if it is, what a tap does ([onClickLabel]) and,
 * with [onChoose], an action that chooses it right away.
 */
@Composable
private fun WorldCard(
    name: String,
    current: Boolean,
    onClick: () -> Unit,
    onClickLabel: String,
    modifier: Modifier = Modifier,
    onChoose: (() -> Unit)? = null,
    picture: @Composable BoxScope.() -> Unit,
) {
    val accent = PixelBuddyTheme.style.accent
    val chosen = stringResource(R.string.world_card_chosen)
    val chooseLabel = stringResource(R.string.world_card_choose)
    Column(
        modifier
            .clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = name
                selected = current
                if (current) stateDescription = chosen
                if (onChoose != null && !current) {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(chooseLabel) {
                                onChoose()
                                true
                            },
                        )
                }
            },
    ) {
        CardFrame(current, picture)
        CardName(if (current) "► $name" else name, if (current) accent else TextColor)
    }
}

/** A card with a checkbox (#329, #337): whether the world takes part in the world of the day. */
@Composable
private fun WorldCheckCard(
    name: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    picture: @Composable BoxScope.() -> Unit,
) {
    val accent = PixelBuddyTheme.style.accent
    Column(
        modifier
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            // Its name only: TalkBack says the checkbox's state itself.
            .clearAndSetSemantics { contentDescription = name },
    ) {
        CardFrame(checked, picture)
        Row {
            BasicText(
                if (checked) "[x]" else "[ ]",
                style = BodyStyle.copy(color = if (checked) accent else MutedTextColor),
                modifier = Modifier.padding(top = 4.dp, end = 8.dp),
            )
            CardName(name, TextColor)
        }
    }
}

/** The card's [picture], rounded, in a frame: thick and in the accent where [marked]. */
@Composable
private fun CardFrame(
    marked: Boolean,
    picture: @Composable BoxScope.() -> Unit,
) {
    val accent = PixelBuddyTheme.style.accent
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(CARD_ASPECT)
            .clipRound(PixelShapes.large)
            .border(if (marked) 3.dp else 2.dp, if (marked) accent else MutedTextColor, PixelShapes.large),
    ) { picture() }
}

@Composable
private fun CardName(
    name: String,
    color: Color,
) = BasicText(
    name,
    style = BodyStyle.copy(color = color),
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.padding(top = 4.dp),
)

/** Cards are a little wider than tall: the landmarks stand broader than high. */
internal const val CARD_ASPECT = 1.25f
private val CARD_GAP = 12.dp
private val MIN_CARD_WIDTH = 140.dp

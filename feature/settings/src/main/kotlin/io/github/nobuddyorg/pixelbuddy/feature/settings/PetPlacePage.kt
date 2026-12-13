package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetScale
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSide
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelPet
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.clipRound

/**
 * Where the pixel pet stands on home and how big it is (#94), for whoever wants it elsewhere: the side of the bottom
 * row it stands at and walks from, its size in three steps of whole pixels, raised or lowered a few dp, and the edges
 * of its lane, each automatic until set, as on Advanced (#110). A preview shows the bottom row with it; "Reset position
 * and size" makes it all usual again. Left and right are the screen's: right to left they swap with the row.
 */
@Composable
internal fun PetPlacePage(
    pet: PetSettings,
    change: ((PetSettings) -> PetSettings) -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // The row's start is on the left, unless right to left.
    val leftSide = if (rtl) PetSide.End else PetSide.Start
    val edges = (0..PetSettings.MAX_EDGE step PetSettings.EDGE_STEP).toList()
    val auto = stringResource(R.string.advanced_auto)
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.pet_place_intro), style = MutedStyle)
        SectionHeader(stringResource(R.string.preview))
        PetPlacePreview(pet)
        ChoiceRow(
            label = stringResource(R.string.pet_side),
            options = listOf(leftSide, if (rtl) PetSide.Start else PetSide.End),
            selected = pet.side,
            text = { side ->
                stringResource(
                    if (side ==
                        leftSide
                    ) {
                        R.string.pet_side_left
                    } else {
                        R.string.pet_side_right
                    },
                )
            },
            onSelect = { side -> change { it.copy(side = side) } },
        )
        ChoiceRow(
            label = stringResource(R.string.pet_size),
            options = PetScale.entries,
            selected = pet.size,
            text = { stringResource(it.label) },
            onSelect = { size -> change { it.copy(size = size) } },
        )
        val step = PetSettings.LIFT_STEP
        PixelSlider(
            label = stringResource(R.string.pet_lift),
            value = pet.lift / step,
            range = PetSettings.MIN_LIFT / step..PetSettings.MAX_LIFT / step,
            valueText = liftText(pet.lift),
            onChange = { steps -> change { it.copy(liftDp = steps * step) } },
        )
        BasicText(stringResource(R.string.pet_lift_summary), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        // In the screen's order: left, then right; each the row's start or its end.
        listOf(!rtl, rtl).forEach { start ->
            val edge = if (start) pet.startEdge else pet.endEdge
            // Its own side's edge is the side margin as usual, the other a little before ▲ Search.
            val ownSide = (pet.side == PetSide.Start) == start
            val title = stringResource(if (start != rtl) R.string.pet_edge_left else R.string.pet_edge_right)
            ExactValueRow(
                title = title,
                values = edges,
                value = edge ?: 0,
                exact = edge != null,
                unit = "dp",
                auto = stringResource(if (ownSide) R.string.pet_edge_margin else R.string.pet_edge_search),
                valueText = if (edge != null) "$edge dp" else auto,
                onSet = { dp -> change { if (start) it.copy(startEdgeDp = dp) else it.copy(endEdgeDp = dp) } },
                onClear = { change { if (start) it.copy(startEdgeDp = null) else it.copy(endEdgeDp = null) } },
            )
        }
        if (pet.placed) {
            Spacer(Modifier.height(8.dp))
            TextButton(stringResource(R.string.pet_place_reset), onClick = { change { it.withUsualPlace() } })
        }
    }
}

/**
 * Home's bottom row, about: "▲ Search" in the middle and the pet where it stands, as big as it is and raised as chosen,
 * with the edges of its lane that were set. Only a picture for TalkBack: the rows below say it all.
 */
@Composable
private fun PetPlacePreview(pet: PetSettings) {
    val size = pet.size.dp.dp
    val accent = PixelBuddyTheme.style.accent
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(PREVIEW_HEIGHT.dp + size)
            .clipRound(PixelShapes.large)
            .border(2.dp, MutedTextColor, PixelShapes.large)
            .clearAndSetSemantics {},
    ) {
        val margin = PREVIEW_MARGIN.dp
        val start = pet.startEdge?.dp ?: if (pet.side == PetSide.Start) margin else null
        val end = pet.endEdge?.dp ?: if (pet.side == PetSide.End) margin else null
        BasicText(
            "▲ " + stringResource(R.string.pet_place_search),
            style = MutedStyle,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
        )
        pet.startEdge?.let { Edge(it.dp.coerceAtMost(maxWidth), accent) }
        pet.endEdge?.let { Edge((maxWidth - it.dp).coerceAtLeast(0.dp), accent) }
        val x = if (pet.side == PetSide.Start) start ?: margin else maxWidth - (end ?: margin) - size
        PixelPet(
            frame = { PetFrame.Rest },
            colors = PetColors(pet.skin.body, pet.skin.shade),
            mirrored = { pet.side == PetSide.End },
            size = size,
            look = pet.kind.look,
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = x.coerceIn(0.dp, (maxWidth - size).coerceAtLeast(0.dp)), y = -(4 + pet.lift).dp),
        )
    }
}

/** A thin line where an edge of the pet's lane was set, [x] from the row's start. */
@Composable
private fun Edge(
    x: Dp,
    color: Color,
) {
    Box(
        Modifier
            .offset(x = x)
            .width(2.dp)
            .fillMaxHeight()
            .background(color.copy(alpha = 0.6f)),
    )
}

/** The pet raised ("raised 4 dp"), lowered or neither ("0 dp"). */
@Composable
internal fun liftText(lift: Int): String =
    when {
        lift > 0 -> stringResource(R.string.pet_lift_up, lift)
        lift < 0 -> stringResource(R.string.pet_lift_down, -lift)
        else -> "0 dp"
    }

/** What the pet's settings say about where it stands: "As usual: …", or what was changed. */
@Composable
internal fun petPlaceSummary(pet: PetSettings): String {
    if (!pet.placed) return stringResource(R.string.pet_place_usual)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val left = (pet.side == PetSide.Start) != rtl
    return listOfNotNull(
        stringResource(if (left) R.string.pet_side_left else R.string.pet_side_right),
        stringResource(pet.size.label),
        liftText(pet.lift).takeIf { pet.lift != 0 },
        stringResource(R.string.pet_edges).takeIf { pet.startEdgeDp != null || pet.endEdgeDp != null },
    ).joinToString(" · ")
}

private val PetScale.label: Int
    get() =
        when (this) {
            PetScale.Small -> R.string.pet_size_small
            PetScale.Normal -> R.string.pet_size_normal
            PetScale.Large -> R.string.pet_size_large
        }

/** Room above and below the pet in the preview, dp. */
private const val PREVIEW_HEIGHT = 56

/** The side margin in the preview, about home's, dp. */
private const val PREVIEW_MARGIN = 16

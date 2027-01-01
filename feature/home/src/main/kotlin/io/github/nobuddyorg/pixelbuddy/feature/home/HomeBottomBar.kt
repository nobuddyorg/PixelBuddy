package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText

/**
 * The row under home's list (#254): "► Done" while the favorites are reordered (#69); else "◄ Back" in the list of
 * all apps and "▲ Search", unless [showsSearchButton] is off (#90): Back goes with it, the row stays empty, and Android's
 * Back or ★ on the rail return. "▲ Search" says to let go once the pull is [armed], and rises by [lift] px as it pulls
 * the search in (#86); [armed] and [lift] are read here, so a pull doesn't recompose all of home.
 * On the favorites, not while they are reordered, the [pet] (#94) stands on the ground under the icons, over the row:
 * a tap on it is the pet's, and "▲ Search" stays centred where it is. It walks in its lane before the label, as wide as
 * the label's longer text, or the whole row without the button ([PetLane]); [petPaused] holds it still while
 * something covers home (#166). Without the button, the row is as high as the pet.
 */
@Composable
internal fun HomeBottomBar(
    view: HomeView,
    reordering: Boolean,
    showsSearchButton: Boolean,
    armed: State<Boolean>,
    lift: () -> Float,
    onReorderDone: () -> Unit,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    sideMargin: Dp,
    modifier: Modifier = Modifier,
    pet: (@Composable (lane: (Int) -> PetLane.Span, paused: Boolean) -> Unit)? = null,
    petPaused: Boolean = false,
    petPlace: PetPlace = PetPlace(),
    /** Where the floating button is (#382), null without one: the pet keeps off it. */
    button: ButtonSpot? = null,
) {
    val petLane = rememberPetLane(showsSearchButton, sideMargin, petPlace, button)
    Box(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            if (reordering && view == HomeView.Favorites) {
                BottomButton(
                    "►",
                    stringResource(R.string.home_reorder_done),
                    Modifier.weight(1f),
                    onClick = onReorderDone,
                )
                return@Row
            }
            if (view == HomeView.AllApps && showsSearchButton) {
                BottomButton(
                    "◄",
                    stringResource(R.string.home_back),
                    Modifier.weight(1f),
                    onClick = onBack,
                )
            }
            // Hidden as chosen while a gesture opens the search (#90); the row then takes no height on the favorites.
            if (showsSearchButton) {
                BottomButton(
                    "▲",
                    stringResource(
                        if (armed.value) R.string.home_search_release else R.string.home_search,
                    ),
                    // The button rises with an upward swipe once it pulls the search in, and stays there while the
                    // search takes over.
                    Modifier.weight(1f).graphicsLayer { translationY = -lift() / 2 },
                    color = if (armed.value) PixelBuddyTheme.style.accent else PixelBuddyTheme.style.text,
                    onClick = onSearch,
                )
            }
        }
        if (pet != null && view == HomeView.Favorites && !reordering) {
            // Across the row, so the pet can walk in its lane; only the pet itself takes taps. Raised or lowered as
            // chosen, without moving the row.
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .offset { IntOffset(0, -petPlace.lift.roundToPx()) },
            ) {
                pet(petLane, petPaused)
            }
        }
    }
}

/** The pet's lane (#94): before "▲ Search", as wide as its longer label, or the whole row without the button. */
@Composable
private fun rememberPetLane(
    showsSearchButton: Boolean,
    sideMargin: Dp,
    petPlace: PetPlace,
    button: ButtonSpot?,
): (Int) -> PetLane.Span {
    val density = LocalDensity.current
    val petLabel = searchLabelWidth(showsSearchButton)
    val petMargin = with(density) { sideMargin.roundToPx() }
    val petGap = with(density) { PetLane.GAP.roundToPx() }
    val petStartEdge = petPlace.startEdge?.let { with(density) { it.roundToPx() } }
    val petEndEdge = petPlace.endEdge?.let { with(density) { it.roundToPx() } }
    return remember(petLabel, petMargin, petGap, petPlace.fromEnd, petStartEdge, petEndEdge, button) {
        { row ->
            val lane = PetLane.span(row, petMargin, petLabel, petGap, petPlace.fromEnd, petStartEdge, petEndEdge)
            button?.beside(lane) ?: lane
        }
    }
}

/**
 * "[glyph] [label]" in capitals, e.g. "▲ SEARCH". TalkBack says only the [label] (#157): depending on the voice, the
 * glyph would be read as "black up-pointing triangle".
 */
@Composable
private fun BottomButton(
    glyph: String,
    label: String,
    modifier: Modifier = Modifier,
    color: Color = PixelBuddyTheme.style.text,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
    ) {
        BasicText("$glyph ${label.uppercase()}", style = PixelText.small.copy(color = color))
    }
}

/** How wide "▲ Search" is at its widest, also while it says to let go; null without the button. */
@Composable
internal fun searchLabelWidth(shown: Boolean): Int? {
    if (!shown) return null
    val measurer = rememberTextMeasurer()
    val labels =
        listOf(R.string.home_search, R.string.home_search_release).map { "▲ " + stringResource(it).uppercase() }
    val style = PixelText.small
    return remember(labels, style, measurer) { labels.maxOf { measurer.measure(it, style).size.width } }
}

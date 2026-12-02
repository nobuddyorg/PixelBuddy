package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.world.FindKind
import io.github.nobuddyorg.pixelbuddy.core.designsystem.FindLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelFind
import io.github.nobuddyorg.pixelbuddy.core.designsystem.findName

/**
 * The pet's shelf (#200): what it found and was picked up, each kind once, in the order first found, with its name. No
 * count, no empty places for what is still to find, nothing that could be lost. TalkBack reads the shelf as a whole.
 */
@Composable
internal fun PetShelf(shelf: List<FindKind>) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        BasicText(stringResource(R.string.pet_finds_shelf), style = BodyStyle)
        if (shelf.isEmpty()) {
            BasicText(
                stringResource(R.string.pet_finds_empty),
                style = MutedStyle,
                modifier = Modifier.padding(top = 4.dp),
            )
            return@Column
        }
        val names = shelf.map { stringResource(findName(FindLook.valueOf(it.name))) }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clearAndSetSemantics { contentDescription = names.joinToString(", ") },
        ) {
            shelf.zip(names).forEach { (kind, name) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.widthIn(min = ShelfWidth),
                ) {
                    PixelFind(FindLook.valueOf(kind.name))
                    // As wide as its name, so no word breaks; the row wraps instead.
                    BasicText(
                        name,
                        style = MutedStyle.copy(textAlign = TextAlign.Center),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

/** Each find's room on the shelf at least, wider for a longer name. */
private val ShelfWidth = 72.dp

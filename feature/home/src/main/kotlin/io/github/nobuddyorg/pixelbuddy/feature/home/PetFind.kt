package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.world.FindKind
import io.github.nobuddyorg.pixelbuddy.core.designsystem.FindLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelFind
import io.github.nobuddyorg.pixelbuddy.core.designsystem.findName

/**
 * What the pixel pet found after a calm night (#200), lying at the far end of its [lane] (before "▲ Search", as
 * usual), the start if the pet stands at the end ([fromEnd]), at the pet's scale: a tap picks it up ([onPickUp]) and it goes on the shelf in the pet's settings. Nothing asks for it: it
 * waits there, quietly, until it is picked up. TalkBack reads what it is and can pick it up.
 */
@Composable
internal fun PetFind(
    kind: FindKind,
    lane: (Int) -> PetLane.Span,
    onPickUp: () -> Unit,
    modifier: Modifier = Modifier,
    fromEnd: Boolean = false,
) {
    val description = stringResource(R.string.home_pet_find, stringResource(findName(kind.look)))
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier =
            modifier
                .layout { measurable, constraints ->
                    val find = measurable.measure(Constraints())
                    val row = if (constraints.hasBoundedWidth) constraints.maxWidth else find.width
                    val span = if (constraints.hasBoundedWidth) lane(row) else PetLane.Span(0, find.width)
                    // At the lane's far end, or its near end where the lane is narrower than the find.
                    val far = if (fromEnd) span.start else span.end - find.width
                    val near = if (fromEnd) span.end - find.width else span.start
                    val x =
                        (if (span.width >= find.width) far else near).coerceAtMost(row - find.width).coerceAtLeast(0)
                    layout((x + find.width).coerceAtMost(constraints.maxWidth), find.height) {
                        find.placeRelative(x, 0)
                    }
                }.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.home_pet_find_pick),
                    onClick = onPickUp,
                ).semantics { contentDescription = description },
    ) {
        PixelFind(kind.look)
    }
}

/** How [this] kind is drawn: the picture of the same name. */
internal val FindKind.look: FindLook get() = FindLook.valueOf(name)

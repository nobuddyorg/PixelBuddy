package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import kotlin.math.roundToInt

/**
 * A row's [name] and its [badges] after it on one line, e.g. "Teams  Work  Last used" (#114). The badges always show:
 * a name that doesn't fit ends in "…" before them. Neither wraps, so "Proton Authenticator" isn't cut down to
 * "Proton" with the badges gone on a second line, and a long word like "Unternehmensportal" ends in "…" instead of
 * stopping in the middle. Only when both don't fit do the badges take at most [badgesShare] of the width, so a name
 * always keeps some room; past that they end in "…" too. A short name leaves them all the room it doesn't need.
 */
@Composable
internal fun NameWithBadges(
    name: AnnotatedString,
    badges: AnnotatedString,
    modifier: Modifier = Modifier,
    badgesShare: Float = BADGES_SHARE,
) {
    val style = PixelText.body
    Layout(
        content = {
            BasicText(name, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            if (badges.isNotEmpty()) {
                BasicText(badges, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val free = constraints.copy(minWidth = 0, minHeight = 0)
        // The badges first, by how wide the name really is: as wide as the name leaves them, at least their share.
        val badgesPlaced =
            measurables.getOrNull(1)?.let { badgesText ->
                val room =
                    if (constraints.hasBoundedWidth) {
                        val nameWidth = measurables[0].maxIntrinsicWidth(Constraints.Infinity)
                        maxOf((width * badgesShare).roundToInt(), width - nameWidth).coerceIn(0, width)
                    } else {
                        Constraints.Infinity
                    }
                badgesText.measure(free.copy(maxWidth = room))
            }
        val badgesWidth = badgesPlaced?.width ?: 0
        val nameRoom = if (constraints.hasBoundedWidth) width - badgesWidth else Constraints.Infinity
        val namePlaced = measurables[0].measure(free.copy(maxWidth = nameRoom))
        // On one baseline, as a Row aligned by it would.
        val top = maxOf(namePlaced.baseline(), badgesPlaced?.baseline() ?: 0)
        val nameY = top - namePlaced.baseline()
        val badgesY = badgesPlaced?.let { top - it.baseline() } ?: 0
        val height = maxOf(nameY + namePlaced.height, badgesY + (badgesPlaced?.height ?: 0))
        layout(
            (namePlaced.width + badgesWidth).coerceIn(constraints.minWidth, width),
            height.coerceIn(constraints.minHeight, constraints.maxHeight),
        ) {
            namePlaced.placeRelative(0, nameY)
            badgesPlaced?.placeRelative(namePlaced.width, badgesY)
        }
    }
}

/** Where a text's first line sits, from its top; 0 if it has none. */
private fun Placeable.baseline(): Int = this[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: 0

/**
 * The most of a row's width the badges take by default: "Work", "Hidden" and "Last used" are short, even together
 * and in German they fit, and a name keeps a third.
 */
internal const val BADGES_SHARE = 0.7f

/**
 * The most of a row's width badges take that hold a name too, e.g. a shortcut's app (#114) or an app's group (#91):
 * half. Such a name can be as long as the row's own, which would end in "…" after a few letters with [BADGES_SHARE].
 */
internal const val NAME_BADGES_SHARE = 0.5f

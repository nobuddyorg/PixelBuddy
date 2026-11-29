package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import kotlin.math.roundToInt

/**
 * A row's [name] and its [badges] after it on one line, e.g. "Teams  Work  Last used" (#114). The badges always show:
 * a name that doesn't fit ends in "…" before them. Neither wraps, so "Proton Authenticator" isn't cut down to
 * "Proton" with the badges gone on a second line, and a long word like "Unternehmensportal" ends in "…" instead of
 * stopping in the middle. The badges take at most [badgesShare] of the width, so a name always keeps some room; past
 * that they end in "…" too.
 */
@Composable
internal fun NameWithBadges(
    name: AnnotatedString,
    badges: AnnotatedString,
    modifier: Modifier = Modifier,
    badgesShare: Float = BADGES_SHARE,
) {
    val style = PixelText.body
    // A Row measures the badges first, as they have no weight: the name gets the rest.
    Row(modifier) {
        BasicText(
            name,
            style = style,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
        )
        if (badges.isNotEmpty()) {
            BasicText(
                badges,
                style = style,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier.alignByBaseline().layout { measurable, constraints ->
                        val max = constraints.maxWidth
                        val share = if (constraints.hasBoundedWidth) (max * badgesShare).roundToInt() else max
                        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = share))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    },
            )
        }
    }
}

/**
 * The most of a row's width the badges take by default: "Work", "Hidden" and "Last used" are short, even together
 * and in German they fit, and a name keeps a third.
 */
private const val BADGES_SHARE = 0.7f

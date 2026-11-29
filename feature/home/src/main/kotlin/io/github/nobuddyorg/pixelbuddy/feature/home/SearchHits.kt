package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText

/** What else the search finds besides apps, each under its own heading, in this order. */
enum class HitKind(
    @param:StringRes val heading: Int,
) {
    Shortcut(R.string.home_search_shortcuts),
    Contact(R.string.home_search_contacts),
    Setting(R.string.home_search_settings),
}

/**
 * A search result that isn't an app: an app shortcut, a contact or a settings page. [detail] follows the label
 * (e.g. the shortcut's app), [highlight] are the label's matched characters, [open] starts it.
 */
data class SearchHit(
    val key: String,
    val kind: HitKind,
    val label: String,
    val detail: String? = null,
    val highlight: List<IntRange> = emptyList(),
    val icon: @Composable () -> Unit = {},
    val open: () -> Unit,
)

/** One [SearchHit]: icon, label (matches in the accent colour) and its detail, like an app row (#114). */
@Composable
internal fun SearchHitRow(
    hit: SearchHit,
    onOpen: () -> Unit,
    top: Boolean = false,
    /** The gaps of the app rows around it (#110). */
    layout: HomeLayout = HomeLayout(),
) {
    val accent = PixelBuddyTheme.style.accent
    val description = listOfNotNull(hit.label, hit.detail).joinToString(", ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(layout.iconGap),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onOpen)
                .semantics(mergeDescendants = true) { contentDescription = description }
                .then(if (top) Modifier.background(accent.copy(alpha = 0.16f)) else Modifier)
                .padding(vertical = layout.rowGap / 2),
    ) {
        hit.icon()
        val badge = SpanStyle(color = accent, fontSize = PixelText.small.fontSize)
        val matched = SpanStyle(color = accent)
        // A long label ends in "…" before its detail, which always shows (#114). The detail is a name too (the
        // shortcut's app): when both don't fit, the detail gets at most half.
        NameWithBadges(
            name =
                buildAnnotatedString {
                    append(hit.label)
                    hit.highlight.forEach { addStyle(matched, it.first, it.last + 1) }
                },
            badges = buildAnnotatedString { hit.detail?.let { withStyle(badge) { append("  $it") } } },
            modifier = Modifier.weight(1f, fill = false),
            badgesShare = 0.5f,
        )
    }
}

/** An 8 × 8 pixel picture on a dark plate, for results without an icon of their own. */
@Composable
internal fun PixelSymbol(
    rows: List<String>,
    size: Dp,
) {
    val accent = PixelBuddyTheme.style.accent
    Box(
        Modifier
            .size(size)
            .background(PixelBuddyColors.Navy)
            .border(2.dp, accent)
            .drawBehind {
                val cell = this.size.width / (rows.size + 4)
                rows.forEachIndexed { y, row ->
                    row.forEachIndexed { x, c ->
                        if (c == 'X') {
                            drawRect(accent, Offset((x + 2) * cell, (y + 2) * cell), Size(cell, cell))
                        }
                    }
                }
            },
    )
}

internal val GearSymbol =
    listOf(
        "..X..X..",
        ".XXXXXX.",
        "XXX..XXX",
        ".X....X.",
        ".X....X.",
        "XXX..XXX",
        ".XXXXXX.",
        "..X..X..",
    )

internal val PersonSymbol =
    listOf(
        "..XXXX..",
        "..XXXX..",
        "..XXXX..",
        "...XX...",
        ".XXXXXX.",
        "XXXXXXXX",
        "XXXXXXXX",
        "XXXXXXXX",
    )

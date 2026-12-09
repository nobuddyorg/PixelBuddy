package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import io.github.nobuddyorg.pixelbuddy.core.data.apps.Profile
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors

/** The pixel symbol on the icons of [profile]'s apps (#268); null for the main profile and unknown ones. */
internal fun profileSymbol(profile: Profile): List<String>? =
    when (profile) {
        Profile.Work -> WorkSymbol
        Profile.Clone -> CloneSymbol
        Profile.Main, Profile.Other -> null
    }

/**
 * Marks the icon of an app from a work or clone profile (#268) with a small pixel symbol in [color] in its bottom end
 * corner, on the dark plate the notification dot sits on, so a favorite without its name is told apart from its
 * personal twin. Its pixels are whole screen pixels, about a 24th of the icon, at least one. The text after the name
 * and TalkBack still say which profile it is.
 */
internal fun Modifier.profileMark(
    profile: Profile,
    color: Color,
): Modifier {
    val symbol = profileSymbol(profile) ?: return this
    return drawWithContent {
        drawContent()
        val cell = maxOf(1, (size.minDimension / CELLS_PER_ICON).toInt()).toFloat()
        val side = cell * (symbol.size + 2)
        val left = if (layoutDirection == LayoutDirection.Ltr) size.width - side else 0f
        val top = size.height - side
        drawRect(PixelBuddyColors.Shadow, Offset(left, top), Size(side, side))
        symbol.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == 'X') drawRect(color, Offset(left + (x + 1) * cell, top + (y + 1) * cell), Size(cell, cell))
            }
        }
    }
}

/** How many of the mark's pixels an icon is wide: 8 of them make the mark, a third of the icon. */
private const val CELLS_PER_ICON = 24f

/** A briefcase, like Android's own work badge. */
internal val WorkSymbol =
    listOf(
        "..XX..",
        ".X..X.",
        "XXXXXX",
        "XX..XX",
        "XXXXXX",
        "XXXXXX",
    )

/** Two squares, one behind the other: a copy. */
internal val CloneSymbol =
    listOf(
        "XXXX..",
        "X..X..",
        "X.XXXX",
        "XXX..X",
        "..X..X",
        "..XXXX",
    )

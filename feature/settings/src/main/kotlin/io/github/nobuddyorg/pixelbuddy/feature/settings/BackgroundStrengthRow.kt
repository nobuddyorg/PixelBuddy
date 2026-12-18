package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundSource
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundVeil
import io.github.nobuddyorg.pixelbuddy.core.designsystem.HomeBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.clipRound
import kotlin.math.roundToInt

/**
 * How strongly home's whole background shows (#346), from full down to faint, next to a preview of home's background
 * at that strength: the picture where home shows one, else the sky with [shown]'s world. The phone's wallpaper can't
 * be shown here; the sky stands in for it, as the wallpaper set from it follows too.
 */
@Composable
internal fun BackgroundStrengthRow(
    appearance: Appearance,
    shown: Backdrop,
    update: Update,
) {
    val strength = appearance.backgroundShare
    val percent = (strength * 100).roundToInt()
    val step = Appearance.STRENGTH_STEP
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        val preview =
            Modifier
                .size(width = 48.dp, height = 104.dp)
                .clipRound(PixelShapes.small)
                .border(2.dp, PixelBuddyColors.TextMuted, PixelShapes.small)
        if (appearance.background.source == BackgroundSource.Picture) {
            Box(preview.clearAndSetSemantics {}) {
                HomeBackground(Modifier.matchParentSize())
                BackgroundVeil(Modifier.matchParentSize(), strength)
            }
        } else {
            SkyPreview(shown, preview.clearAndSetSemantics {}, strength)
        }
        Column(Modifier.padding(start = 16.dp).weight(1f)) {
            PixelSlider(
                label = stringResource(R.string.background_strength),
                value = percent / step,
                range = Appearance.BACKGROUND_STRENGTH.first / step..Appearance.BACKGROUND_STRENGTH.last / step,
                valueText = "$percent %",
                onChange = { steps -> update.appearance { it.copy(backgroundStrength = steps * step) } },
            )
            BasicText(stringResource(R.string.background_strength_summary), style = MutedStyle)
        }
    }
}

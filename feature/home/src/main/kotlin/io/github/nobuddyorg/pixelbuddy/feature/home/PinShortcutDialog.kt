package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelDialog
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText

/**
 * Another app asks to add one of its shortcuts to home (#265), e.g. a browser's "Add to home screen": [label] with its
 * [icon], added with [onAdd]. "Cancel", Back and a tap beside it call [onCancel].
 */
@Composable
fun PinShortcutDialog(
    label: String,
    icon: ImageBitmap?,
    onAdd: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PixelDialog(stringResource(R.string.home_pin_title), onCancel, modifier, titleMaxLines = 2) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(40.dp))
            BasicText(label, style = PixelText.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        BasicText(
            text = stringResource(R.string.home_pin_text),
            style = PixelText.small,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        )
        MenuItem(stringResource(R.string.home_pin_add), maxLines = 2, onClick = onAdd)
        MenuItem(
            stringResource(R.string.home_pin_cancel),
            color = PixelBuddyColors.Text,
            maxLines = 2,
            onClick = onCancel,
        )
    }
}

package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** The dark of menus, dialogs and fields on home (#264). */
val PanelBackground = Color(0xFF0D0F24)

/** How far a panel's hard shadow falls to the bottom right. */
val PanelShadowOffset = 4.dp

/**
 * The look of menus and dialogs: dark, a light frame and a hard shadow at its bottom right, all in [shape] (see
 * [PixelShapes.large]). The shadow's room is kept free at the end and bottom.
 */
fun Modifier.pixelPanel(shape: Shape): Modifier =
    padding(end = PanelShadowOffset, bottom = PanelShadowOffset)
        .hardShadow(shape, PixelBuddyColors.Shadow, PanelShadowOffset)
        .background(PanelBackground, shape)
        .border(3.dp, PixelBuddyColors.Text, shape)

/**
 * A dialog of PixelBuddy's own (#264): a [pixelPanel] as wide as the screen less 32 dp each side, named [title] for
 * TalkBack, with [title] on top in [titleStyle] and [content] below. It scrolls when it doesn't fit, at the largest
 * font and display size. Back and a tap beside it call [onDismiss].
 */
@Composable
fun PixelDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = PixelText.body,
    titleMaxLines: Int = Int.MAX_VALUE,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier =
                modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .pixelPanel(PixelShapes.large)
                    .semantics { paneTitle = title }
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
        ) {
            BasicText(
                text = title,
                style = titleStyle,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            content()
        }
    }
}

/**
 * The frame of a text field (#264), as a text field's decorator: 3 dp in the text colour around [field], at least
 * 48 dp high, on [background]. [hint] shows under the field, e.g. while it is empty.
 */
@Composable
fun PixelFieldFrame(
    field: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Color.Transparent,
    hint: @Composable () -> Unit = {},
) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier =
            modifier
                .background(background, PixelShapes.small)
                .border(3.dp, PixelBuddyColors.Text, PixelShapes.small)
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp),
    ) {
        hint()
        field()
    }
}

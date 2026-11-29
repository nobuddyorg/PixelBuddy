package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppLabel
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText

/**
 * Asks for a name of [app]'s own (#99), in the look of its menu: a field with the name it has now, selected, so
 * typing replaces it. [onSave] gets the name to store, null for the app's own: after a blank name, the original
 * one, or "Original name", which is only offered while the app has another. The empty field shows the original
 * name, so clearing it says what saving does. Back, a tap outside or Cancel change nothing.
 */
@Composable
internal fun RenameDialog(
    app: LauncherApp,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    // As it would be stored: an app's own name can be longer than the field takes, and typing at its end would
    // only cut it.
    val name = AppLabel.clean(app.label).orEmpty()
    val state = rememberTextFieldState(name, TextRange(0, name.length))
    val focus = remember { FocusRequester() }
    val title = stringResource(R.string.home_rename_title, app.label)
    val fieldLabel = stringResource(R.string.home_rename_field)
    val save = { onSave(labelToStore(app, state.text.toString())) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Once the dialog's window is there, so the keyboard comes up with it.
        LaunchedEffect(Unit) { focus.requestFocus() }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .padding(end = ShadowOffset, bottom = ShadowOffset)
                    .drawBehind {
                        val offset = ShadowOffset.toPx()
                        drawRect(PixelBuddyColors.Shadow, topLeft = Offset(offset, offset), size = size)
                    }.background(MenuBackground)
                    .border(3.dp, PixelBuddyColors.Text)
                    .semantics { paneTitle = title }
                    .padding(vertical = 8.dp),
        ) {
            BasicText(
                text = title,
                style = PixelText.small,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            BasicTextField(
                state = state,
                inputTransformation = InputTransformation.maxLengthTrim(AppLabel.MAX_LENGTH),
                textStyle = PixelText.body,
                cursorBrush = SolidColor(PixelBuddyTheme.style.accent),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                onKeyboardAction = { save() },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .focusRequester(focus)
                        .semantics { contentDescription = fieldLabel },
                decorator = { field ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier =
                            Modifier
                                .background(PixelBuddyColors.Navy)
                                .border(3.dp, PixelBuddyColors.Text)
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 12.dp),
                    ) {
                        if (state.text.isEmpty()) {
                            BasicText(
                                app.originalLabel,
                                style = PixelText.body.copy(color = PixelBuddyTheme.style.textMuted),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        field()
                    }
                },
            )
            MenuItem(stringResource(R.string.home_rename_save), onClick = save)
            if (app.isRenamed) {
                MenuItem(stringResource(R.string.home_rename_original), detail = app.originalLabel) { onSave(null) }
            }
            MenuItem(
                stringResource(R.string.home_rename_cancel),
                color = PixelBuddyTheme.style.text,
                onClick = onDismiss,
            )
        }
    }
}

/**
 * What to store when [app] is to be called [name]: null (its own name) for a blank name or its original one, also
 * as cut to fit: saving a long name of its own unchanged doesn't rename the app.
 */
internal fun labelToStore(
    app: LauncherApp,
    name: String,
): String? = AppLabel.clean(name)?.takeUnless { it == AppLabel.clean(app.originalLabel) }

package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.pixelPanel

/**
 * A group open over home (#91), or all groups, in the look of a dialog: its [title], then its rows, [content], as in the
 * list. It scrolls where they don't fit. A tap beside it calls [onDismiss], Back calls [onBack]: from a group opened
 * from all groups it goes back to those. Drawn on home itself, not in a window of its own: its apps' menus open at their
 * rows and the apps out of their icons, as everywhere on home.
 */
@Composable
internal fun GroupPopUp(
    title: String,
    onDismiss: () -> Unit,
    onBack: () -> Unit = onDismiss,
    content: LazyListScope.() -> Unit,
) {
    val dismiss by rememberUpdatedState(onDismiss)
    val back by rememberUpdatedState(onBack)
    BackHandler { back() }
    // Over the search: its keyboard would take half the room.
    val focus = LocalFocusManager.current
    LaunchedEffect(focus) { focus.clearFocus() }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .fillMaxSize()
                .background(PopUpScrim)
                // Home below takes no swipes either: over the favorites, one would open the search.
                .pointerInput(Unit) { detectDragGestures { change, _ -> change.consume() } }
                .pointerInput(Unit) { detectTapGestures { dismiss() } }
                .safeDrawingPadding()
                .padding(horizontal = 32.dp, vertical = 16.dp),
    ) {
        Column(
            Modifier
                .widthIn(max = PopUpMaxWidth)
                .fillMaxWidth()
                .pixelPanel(PixelShapes.large)
                // A tap on the panel, between its apps, isn't one beside it.
                .pointerInput(Unit) { detectTapGestures {} }
                .semantics {
                    paneTitle = title
                    dismiss {
                        dismiss()
                        true
                    }
                }.padding(vertical = 8.dp),
        ) {
            BasicText(
                title,
                style = PixelText.body,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics { heading() },
            )
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                content = content,
            )
        }
    }
}

/** Dims home behind the group, as Android does behind a dialog. */
private val PopUpScrim = PixelBuddyColors.Navy.copy(alpha = 0.6f)

/** No wider on a tablet or in landscape: the apps stay close together. */
private val PopUpMaxWidth = 420.dp

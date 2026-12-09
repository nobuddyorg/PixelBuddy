package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes

/**
 * The main page's search (#105) over [entries] and [actions]: it finds pages by their title and a few keywords and the
 * settings on them by their title, forgiving like the search on home. While something is typed, what it finds takes
 * the place of the [sections]; a tap, or Enter for the first, opens that page, or does what the main page's row does
 * ([onOpen]). Back or "✕" empty it. It starts with [initial], what was typed before a page it found was opened, and
 * tells [onQuery] every change. No keyboard until it is tapped: most visits are for a row below it.
 */
@Composable
internal fun SettingsSearch(
    initial: String,
    entries: List<SettingsEntry>,
    onQuery: (String) -> Unit,
    onOpen: (SettingsAction) -> Unit,
    actions: List<MainPageAction> = emptyList(),
    sections: @Composable () -> Unit,
) {
    val field = rememberTextFieldState(initial)
    val query = field.text.toString()
    val report by rememberUpdatedState(onQuery)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { report(it) } }
    BackHandler(enabled = query.isNotEmpty()) { field.clearText() }
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val items =
        remember(resources, locale, entries, actions) { searchItems(entries, resources, actions, mainPageSettings) }
    val found = remember(items, query) { searchSettings(items, query) }
    val keyboard = LocalSoftwareKeyboardController.current
    val open: (SettingsSearchItem) -> Unit = { item ->
        keyboard?.hide()
        onOpen(item.action)
    }
    val hint = stringResource(R.string.settings_search_hint)

    // The field, and below it the sections or what was found, as one block of the page.
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
                    .border(3.dp, TextColor, PixelShapes.small),
        ) {
            BasicTextField(
                state = field,
                textStyle = BodyStyle,
                cursorBrush = SolidColor(PixelBuddyTheme.style.accent),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { found.firstOrNull()?.let(open) },
                // A hint, not a description: TalkBack reads what is typed, and the hint while nothing is.
                modifier = Modifier.weight(1f).semantics { hintText = hint },
                decorator = { input ->
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp),
                    ) {
                        if (field.text.isEmpty()) {
                            BasicText(
                                hint,
                                style = MutedStyle,
                                modifier = Modifier.clearAndSetSemantics {},
                            )
                        }
                        input()
                    }
                },
            )
            if (query.isNotEmpty()) {
                IconButton("✕", stringResource(R.string.settings_search_clear)) { field.clearText() }
            }
        }
        if (query.isBlank()) {
            sections()
            return@Column
        }
        Spacer(Modifier.height(16.dp))
        if (found.isEmpty()) {
            BasicText(
                stringResource(R.string.settings_search_empty),
                style = MutedStyle,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        found.forEach { item -> ListRow(item.label, item.path, { open(item) }, onClickLabel = openLabel()) }
    }
}

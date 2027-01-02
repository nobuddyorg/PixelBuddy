package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.ThemeFont
import kotlin.math.abs
import kotlin.math.roundToInt

// Settings building blocks in the theme's font: the pixel font, or the phone's own. Accent-coloured parts follow
// the user's accent at once.

internal val TextColor = PixelBuddyColors.Text
internal val MutedTextColor = PixelBuddyColors.TextMuted

internal val TitleStyle: TextStyle
    @Composable @ReadOnlyComposable
    get() = TextStyle(color = TextColor, fontSize = 24.sp, fontFamily = ThemeFont)

internal val SectionStyle: TextStyle
    @Composable @ReadOnlyComposable
    get() = TextStyle(color = PixelBuddyColors.Orange, fontSize = 14.sp, fontFamily = ThemeFont)

internal val BodyStyle: TextStyle
    @Composable @ReadOnlyComposable
    get() = TextStyle(color = TextColor, fontSize = 16.sp, fontFamily = ThemeFont)

internal val MutedStyle: TextStyle
    @Composable @ReadOnlyComposable
    get() = TextStyle(color = MutedTextColor, fontSize = 14.sp, fontFamily = ThemeFont)

/**
 * The title of a setting's row (#258): only for tests, which check that the settings search finds every row the pages
 * draw. TalkBack doesn't read it.
 */
internal val SettingTitle = SemanticsPropertyKey<String>("SettingTitle")
internal var SemanticsPropertyReceiver.settingTitle by SettingTitle

@Composable
internal fun Title(
    text: String,
    modifier: Modifier = Modifier,
) {
    BasicText(text, style = TitleStyle, modifier = modifier.semantics { heading() })
}

@Composable
internal fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    BasicText(
        text.uppercase(),
        style = SectionStyle.copy(color = PixelBuddyTheme.style.accent),
        modifier = modifier.padding(top = 24.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** Text button with at least a 48 dp touch target, in the accent colour unless [color] is given; muted if not [enabled]. */
@Composable
internal fun TextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = PixelBuddyTheme.style.accent,
    enabled: Boolean = true,
    /** ◄ for back buttons, ► (the press cursor) for everything else; both are in the pixel font. */
    pointer: String = "►",
) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                // Without the pointer, which TalkBack might read as "black right-pointing pointer" (#157).
                .semantics { contentDescription = text }
                .padding(end = 16.dp),
    ) {
        BasicText(
            "$pointer $text",
            style = BodyStyle.copy(color = if (enabled) color else MutedTextColor.copy(alpha = 0.6f)),
        )
    }
}

/**
 * A full-width button row with a title and a muted second line. [onClickLabel] says what a tap does (#277): [openLabel]
 * for a row that opens a page, [changeLabel] for one that changes its value in place.
 */
@Composable
internal fun ListRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .semantics { settingTitle = title }
                .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
                .padding(vertical = 8.dp),
    ) {
        Column {
            BasicText(title, style = BodyStyle)
            if (subtitle.isNotEmpty()) BasicText(subtitle, style = MutedStyle)
        }
    }
}

/** TalkBack's word for a row that opens a page (#277). */
@Composable
internal fun openLabel(): String = stringResource(R.string.settings_row_open)

/** TalkBack's word for a row that changes its value in place, e.g. the next size (#277). */
@Composable
internal fun changeLabel(): String = stringResource(R.string.settings_row_change)

/**
 * Choosing one of [apps] on a page of its own, below the rows [first] adds (e.g. one for no app): the app a tap on the
 * weather or a gesture (#96) opens. With [chosen], the one it is now is marked, like the options above it. A list that
 * loads lazily, so the settings route draws it outside the scrolling page.
 */
@Composable
internal fun AppPickerContent(
    title: String,
    apps: List<LauncherApp>,
    appearance: Appearance,
    onPick: (LauncherApp) -> Unit,
    onBack: () -> Unit,
    chosen: ((LauncherApp) -> Boolean)? = null,
    first: LazyListScope.() -> Unit = {},
) {
    BackHandler(onBack = onBack)
    Column {
        Title(title)
        TextButton(stringResource(R.string.action_back), onBack, color = TextColor, pointer = "◄")
        IndexedAppList(apps, appearance, first = first) {
            items(apps, key = { it.key.id }) { app ->
                if (chosen != null) {
                    OptionRow(title = app.displayLabel(), selected = chosen(app), onClick = { onPick(app) })
                } else {
                    ListRow(title = app.displayLabel(), subtitle = "", onClick = { onPick(app) })
                }
            }
        }
    }
}

/** A switch as a row: [title], the state as "ON"/"OFF" in the phone's language and an optional [subtitle]. */
@Composable
internal fun ToggleRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "",
) {
    val on = stringResource(R.string.toggle_on)
    val off = stringResource(R.string.toggle_off)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .semantics { settingTitle = title }
                .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
                .padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = BodyStyle)
            if (subtitle.isNotEmpty()) BasicText(subtitle, style = MutedStyle)
        }
        // Shown only: TalkBack says the switch's state itself, so it isn't said twice (#157).
        BasicText(
            if (checked) "[$on]" else "[$off]",
            style = BodyStyle.copy(color = if (checked) PixelBuddyTheme.style.accent else MutedTextColor),
            modifier = Modifier.padding(start = 16.dp).clearAndSetSemantics {},
        )
    }
}

/** One of several options as a row; [selected] shows the "►" cursor. */
@Composable
internal fun OptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "",
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(vertical = 8.dp),
    ) {
        // Shown only: TalkBack says that the row is selected, and might read the pointer out (#157).
        BasicText(
            if (selected) "►" else " ",
            style = BodyStyle.copy(color = PixelBuddyTheme.style.accent),
            modifier = Modifier.padding(end = 12.dp).clearAndSetSemantics {},
        )
        Column {
            BasicText(title, style = if (selected) BodyStyle.copy(color = PixelBuddyTheme.style.accent) else BodyStyle)
            if (subtitle.isNotEmpty()) BasicText(subtitle, style = MutedStyle)
        }
    }
}

/** A row of square colour choices, one group for TalkBack; [label] names each. */
@Composable
internal fun <T> SwatchRow(
    options: List<T>,
    selected: T,
    color: (T) -> Color,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    swatch: @Composable (T) -> Unit = { option ->
        Box(Modifier.size(32.dp).background(color(option), PixelShapes.small))
    },
) {
    // In more lines when they don't fit in one, like the text colours (#110).
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.padding(vertical = 8.dp).selectableGroup(),
    ) {
        options.forEach { option ->
            val description = label(option)
            val isSelected = option == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                        .semantics { contentDescription = description }
                        .border(2.dp, if (isSelected) TextColor else Color.Transparent, PixelShapes.small)
                        .padding(6.dp),
            ) { swatch(option) }
        }
    }
}

/** A row of chips, one of which is [selected]; scrolls sideways when they don't fit. */
@Composable
internal fun <T> ChoiceRow(
    label: String,
    options: List<T>,
    selected: T,
    text: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.semantics { settingTitle = label }.padding(vertical = 8.dp)) {
        BasicText(label, style = BodyStyle)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState()).selectableGroup(),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val color = if (isSelected) PixelBuddyTheme.style.accent else MutedTextColor
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .heightIn(min = 48.dp)
                            .widthIn(min = 48.dp)
                            .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                            .border(2.dp, color, PixelShapes.small)
                            .padding(horizontal = 12.dp),
                ) {
                    BasicText(text(option), style = BodyStyle.copy(color = if (isSelected) color else TextColor))
                }
            }
        }
    }
}

/**
 * A slider of whole steps in [range], drawn as pixel blocks: tap or drag to set it. TalkBack reads [label] and
 * [valueText] and can set it directly.
 */
@Composable
internal fun PixelSlider(
    label: String,
    value: Int,
    range: IntRange,
    valueText: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.semantics { settingTitle = label }.padding(vertical = 8.dp)) {
        Row {
            BasicText(label, style = BodyStyle, modifier = Modifier.weight(1f))
            BasicText(valueText, style = BodyStyle.copy(color = PixelBuddyTheme.style.accent))
        }
        PixelSliderBar(label, value, range, valueText, onChange, Modifier.fillMaxWidth())
    }
}

/** The bar of a [PixelSlider], 48 dp high; in [filled] colour up to the [value]. */
@Composable
internal fun PixelSliderBar(
    label: String,
    value: Int,
    range: IntRange,
    valueText: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    filled: Color = PixelBuddyTheme.style.accent,
) {
    val change by rememberUpdatedState(onChange)
    val steps = range.last - range.first
    val round = PixelBuddyTheme.style.roundCorners
    Box(
        modifier =
            modifier
                .height(48.dp)
                .pointerInput(range) {
                    fun set(x: Float) {
                        change(range.first + (x / size.width * steps).roundToInt().coerceIn(0, steps))
                    }
                    detectTapGestures { set(it.x) }
                }.pointerInput(range) {
                    // Each step once, not again with every move within it: a change reads the settings file. Compared
                    // with this drag's last step, not the value: an automatic value becomes exact on its own step.
                    var last: Int? = null
                    detectHorizontalDragGestures(onDragStart = { last = null }) { pointer, _ ->
                        val step =
                            range.first + (pointer.position.x / size.width * steps).roundToInt().coerceIn(0, steps)
                        if (step != last) {
                            last = step
                            change(step)
                        }
                    }
                }.semantics {
                    contentDescription = label
                    stateDescription = valueText
                    progressBarRangeInfo =
                        ProgressBarRangeInfo(
                            value.toFloat(),
                            range.first.toFloat()..range.last.toFloat(),
                            steps = maxOf(0, steps - 1),
                        )
                    setProgress { target ->
                        change(target.roundToInt().coerceIn(range))
                        true
                    }
                }.drawBehind {
                    val block = 4.dp.toPx()
                    val top = (size.height - block * 2) / 2
                    val share = if (steps == 0) 1f else (value - range.first).toFloat() / steps
                    if (round) {
                        // A pill of a track and a round thumb, like the phone's own sliders.
                        val radius = CornerRadius(block)
                        drawRoundRect(
                            MutedTextColor.copy(alpha = 0.4f),
                            Offset(0f, top),
                            Size(size.width, block * 2),
                            radius,
                        )
                        drawRoundRect(filled, Offset(0f, top), Size(size.width * share, block * 2), radius)
                        val thumb = (size.width - block * 4) * share
                        drawCircle(TextColor, block * 2, Offset(thumb + block * 2, top + block))
                    } else {
                        drawRect(MutedTextColor.copy(alpha = 0.4f), Offset(0f, top), Size(size.width, block * 2))
                        drawRect(filled, Offset(0f, top), Size(size.width * share, block * 2))
                        val thumb = (size.width - block * 3) * share
                        drawRect(TextColor, Offset(thumb, top - block), Size(block * 3, block * 4))
                    }
                },
    )
}

/**
 * One exact value (#110): [title], the [value] home has now in [unit], and a slider through the [values] that can be
 * set, with − and + for one step at a time. While it isn't [exact], [auto] says what it follows instead, in muted
 * colours; setting it makes it exact. ✕ makes it automatic again.
 */
@Composable
internal fun ExactValueRow(
    title: String,
    values: List<Int>,
    value: Int,
    exact: Boolean,
    unit: String,
    auto: String,
    onSet: (Int) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    /** What it shows for the [value]; while it isn't [exact], e.g. "Automatic" where home has no single value. */
    valueText: String = "$value $unit",
) {
    val accent = PixelBuddyTheme.style.accent
    // The step home shows now; an automatic value may lie between two of them.
    val index = values.indices.minBy { abs(values[it] - value) }
    val state = if (exact) valueText else "$valueText, $auto"
    val set: (Int) -> Unit = { step -> onSet(values[step.coerceIn(values.indices)]) }
    Column(modifier.semantics { settingTitle = title }.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Column(Modifier.weight(1f)) {
                BasicText(title, style = BodyStyle)
                if (!exact) BasicText(auto, style = MutedStyle)
            }
            BasicText(
                valueText,
                style = BodyStyle.copy(color = if (exact) accent else MutedTextColor),
                modifier = Modifier.padding(start = 8.dp),
            )
            // Its place stays while there is nothing to clear, so the values line up.
            if (exact) {
                IconButton("✕", stringResource(R.string.advanced_clear, title), onClear)
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton("-", stringResource(R.string.advanced_less, title)) { set(index - 1) }
            PixelSliderBar(
                label = title,
                value = index,
                range = values.indices,
                valueText = state,
                onChange = set,
                modifier = Modifier.weight(1f),
                filled = if (exact) accent else MutedTextColor,
            )
            IconButton("+", stringResource(R.string.advanced_more, title)) { set(index + 1) }
        }
    }
}

/**
 * A question over the screen: [onConfirm] or [onCancel]; a tap outside cancels. It scrolls when it doesn't fit, e.g.
 * a long explanation at a large font (#75).
 */
@Composable
internal fun ConfirmDialog(
    title: String,
    confirm: String,
    cancel: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
) {
    // Back is "cancel" for every question, before it reaches the page under it (#256).
    BackHandler(onBack = onCancel)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .fillMaxSize()
                .background(PixelBuddyColors.Shadow.copy(alpha = 0.8f))
                .pointerInput(Unit) { detectTapGestures { onCancel() } },
    ) {
        Column(
            modifier =
                Modifier
                    .padding(32.dp)
                    // A tap on the question itself, e.g. while reading it, isn't a tap outside.
                    .pointerInput(Unit) { detectTapGestures {} }
                    .background(PixelBuddyColors.Navy, PixelShapes.large)
                    .border(3.dp, TextColor, PixelShapes.large)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
                    .semantics { paneTitle = title },
        ) {
            BasicText(title, style = TitleStyle)
            if (text != null) {
                Spacer(Modifier.height(12.dp))
                BasicText(text, style = BodyStyle)
            }
            Spacer(Modifier.height(16.dp))
            TextButton(confirm, onConfirm)
            TextButton(cancel, onCancel, color = TextColor)
        }
    }
}

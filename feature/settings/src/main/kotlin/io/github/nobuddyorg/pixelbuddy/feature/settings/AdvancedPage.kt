package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AdvancedLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockStyle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TextColour
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundVeil
import io.github.nobuddyorg.pixelbuddy.core.designsystem.HomeBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelClock
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.crispClockHeights
import io.github.nobuddyorg.pixelbuddy.core.designsystem.crispTextSizes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.headerLineSpace
import io.github.nobuddyorg.pixelbuddy.core.designsystem.spaced
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val advancedEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.Advanced,
        section = SettingsSection.Look,
        keywords = R.string.keywords_advanced,
        // The sizes have the titles of their steps on Clock & typography: the search finds them there, and this
        // page by its keywords.
        settings =
            listOf(
                R.string.advanced_side_margin,
                R.string.advanced_row_gap,
                R.string.advanced_icon_gap,
                R.string.advanced_header_top,
                R.string.advanced_clock_gap,
                R.string.advanced_cartridge_gap_top,
                R.string.advanced_cartridge_gap_bottom,
                R.string.advanced_header_bottom,
                R.string.advanced_text_colour,
                R.string.advanced_secondary_colour,
                R.string.advanced_clock_colour,
                R.string.advanced_reset,
            ),
    ) { state ->
        val count = state.settings.appearance.advanced.count
        if (count == 0) {
            stringResource(R.string.advanced_summary_off)
        } else {
            pluralStringResource(R.plurals.advanced_summary, count, count)
        }
    }

/**
 * Exact sizes, spacing and colours for home (#110), for whoever wants more than the steps on Clock & typography.
 * Every value is automatic until it is set, and then follows its step or home's default: nothing changes for anyone
 * who never comes here. The sizes of the pixel font and of the clock go in the steps this screen shows them sharp
 * at, so every step changes something. A preview shows the top of home with these values. "Reset all advanced
 * values" asks first ([SettingsAction.ResetAdvanced]).
 */
@Composable
internal fun AdvancedPage(
    appearance: Appearance,
    systemIs24Hour: Boolean,
    update: ((Settings) -> Settings) -> Unit,
    onAction: (SettingsAction) -> Unit,
) {
    val advanced = appearance.advanced
    val look = appearance.look
    val density = LocalDensity.current
    val edit: ((AdvancedLook) -> AdvancedLook) -> Unit = { change ->
        update { it.copy(appearance = it.appearance.copy(advanced = change(it.appearance.advanced))) }
    }
    val auto = stringResource(R.string.advanced_auto)

    @Composable
    fun autoStep(step: Int) = stringResource(R.string.advanced_auto_step, stringResource(step))

    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.advanced_intro), style = MutedStyle)
        SectionHeader(stringResource(R.string.preview))
        AdvancedPreview(appearance, systemIs24Hour)

        SectionHeader(stringResource(R.string.advanced_sizes))
        BasicText(stringResource(R.string.advanced_crisp), style = MutedStyle)
        ExactValueRow(
            title = stringResource(R.string.clock_size),
            values = crispClockHeights(AdvancedLook.CLOCK_HEIGHT_DP, density.density),
            value = look.clockHeightDp,
            exact = advanced.clockHeightDp != null,
            unit = DP,
            auto = autoStep(appearance.clockSize.label),
            onSet = { dp -> edit { it.copy(clockHeightDp = dp) } },
            onClear = { edit { it.copy(clockHeightDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.text_size),
            values = crispTextSizes(AdvancedLook.TEXT_SP, density.density, density.fontScale),
            value = look.textSp,
            exact = advanced.textSp != null,
            unit = SP,
            auto = autoStep(appearance.textSize.label),
            onSet = { sp -> edit { it.copy(textSp = sp) } },
            onClear = { edit { it.copy(textSp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.info_size),
            values = crispTextSizes(AdvancedLook.INFO_SP, density.density, density.fontScale),
            value = look.infoSp,
            exact = advanced.infoSp != null,
            unit = SP,
            auto = autoStep(appearance.infoSize.label),
            onSet = { sp -> edit { it.copy(infoSp = sp) } },
            onClear = { edit { it.copy(infoSp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.icon_size),
            // Every dp: pixel icons snap to their own grid, which differs between styles; neon icons don't snap.
            values = AdvancedLook.ICON_DP.toList(),
            value = look.iconDp,
            exact = advanced.iconDp != null,
            unit = DP,
            auto = autoStep(appearance.iconSize.label),
            onSet = { dp -> edit { it.copy(iconDp = dp) } },
            onClear = { edit { it.copy(iconDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.rail_size),
            values = crispTextSizes(AdvancedLook.RAIL_SP, density.density, density.fontScale),
            value = look.railSp.roundToInt(),
            exact = advanced.railSp != null,
            unit = SP,
            auto = autoStep(appearance.railSize.label),
            onSet = { sp -> edit { it.copy(railSp = sp) } },
            onClear = { edit { it.copy(railSp = null) } },
        )

        SectionHeader(stringResource(R.string.advanced_spacing))
        ExactValueRow(
            title = stringResource(R.string.advanced_side_margin),
            values = AdvancedLook.SIDE_MARGIN_DP.toList(),
            value = look.sideMarginDp,
            exact = advanced.sideMarginDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(sideMarginDp = dp) } },
            onClear = { edit { it.copy(sideMarginDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.advanced_row_gap),
            values = AdvancedLook.ROW_GAP_DP.toList(),
            value = look.rowGapDp,
            exact = advanced.rowGapDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(rowGapDp = dp) } },
            onClear = { edit { it.copy(rowGapDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.advanced_icon_gap),
            values = AdvancedLook.ICON_GAP_DP.toList(),
            value = look.iconGapDp,
            exact = advanced.iconGapDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(iconGapDp = dp) } },
            onClear = { edit { it.copy(iconGapDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.advanced_header_top),
            values = AdvancedLook.HEADER_TOP_DP.toList(),
            value = look.headerTopDp,
            exact = advanced.headerTopDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(headerTopDp = dp) } },
            onClear = { edit { it.copy(headerTopDp = null) } },
        )
        // Automatic: the date's touch target right under the clock, so its letters show about this far below it.
        val automaticClockGap = headerLineSpace(infoLine(look)).aboveLetters.value.roundToInt()
        ExactValueRow(
            title = stringResource(R.string.advanced_clock_gap),
            values = AdvancedLook.CLOCK_GAP_DP.toList(),
            value = look.clockGapDp ?: automaticClockGap,
            exact = advanced.clockGapDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(clockGapDp = dp) } },
            onClear = { edit { it.copy(clockGapDp = null) } },
        )
        // Automatic: the cartridge's touch target right under the date and above the line below it, both lines' letters
        // centred in theirs.
        val automaticCartridgeGap = automaticLineGap(infoLine(look))
        ExactValueRow(
            title = stringResource(R.string.advanced_cartridge_gap_top),
            values = AdvancedLook.CARTRIDGE_GAP_DP.toList(),
            value = look.cartridgeGapTopDp ?: automaticCartridgeGap,
            exact = advanced.cartridgeGapTopDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(cartridgeGapTopDp = dp) } },
            onClear = { edit { it.copy(cartridgeGapTopDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.advanced_cartridge_gap_bottom),
            values = AdvancedLook.CARTRIDGE_GAP_DP.toList(),
            value = look.cartridgeGapBottomDp ?: automaticCartridgeGap,
            exact = advanced.cartridgeGapBottomDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(cartridgeGapBottomDp = dp) } },
            onClear = { edit { it.copy(cartridgeGapBottomDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.advanced_header_bottom),
            values = AdvancedLook.HEADER_BOTTOM_DP.toList(),
            value = look.headerBottomDp,
            exact = advanced.headerBottomDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(headerBottomDp = dp) } },
            onClear = { edit { it.copy(headerBottomDp = null) } },
        )

        SectionHeader(stringResource(R.string.advanced_colours))
        // The default colour is automatic: choosing it again leaves nothing set.
        ColourChoice(
            title = stringResource(R.string.advanced_text_colour),
            options = TextColour.entries,
            selected = advanced.textColour ?: TextColour.White,
            onSelect = { colour -> edit { it.copy(textColour = colour.takeUnless { it == TextColour.White }) } },
        )
        ColourChoice(
            title = stringResource(R.string.advanced_secondary_colour),
            subtitle = stringResource(R.string.advanced_secondary_colour_summary),
            options = TextColour.entries,
            selected = advanced.secondaryColour ?: TextColour.Grey,
            onSelect = { colour -> edit { it.copy(secondaryColour = colour.takeUnless { it == TextColour.Grey }) } },
        )
        ColourChoice(
            title = stringResource(R.string.advanced_clock_colour),
            options = listOf(null) + TextColour.entries,
            selected = advanced.clockColour,
            onSelect = { colour -> edit { it.copy(clockColour = colour) } },
            likeText = Color(look.textArgb),
        )
        Spacer(Modifier.height(8.dp))
        TextButton(
            stringResource(R.string.advanced_reset),
            { onAction(SettingsAction.ResetAdvanced) },
            enabled = advanced.count > 0,
        )
    }
}

/**
 * One of the [TextColour]s, all readable on every sky (#110); null, offered with [likeText], is the colour of the
 * text, as a hollow square of it. Each swatch is named with the [title]: the palettes look alike, and TalkBack would
 * only say "Cyan" without it.
 */
@Composable
private fun ColourChoice(
    title: String,
    options: List<TextColour?>,
    selected: TextColour?,
    onSelect: (TextColour?) -> Unit,
    subtitle: String = "",
    likeText: Color = PixelBuddyColors.Text,
) {
    Column(Modifier.padding(top = 8.dp)) {
        BasicText(title, style = BodyStyle)
        if (subtitle.isNotEmpty()) BasicText(subtitle, style = MutedStyle)
        SwatchRow(
            options = options,
            selected = selected,
            color = { it?.let { colour -> Color(colour.argb) } ?: likeText },
            label = { option ->
                val name = stringResource(option?.label ?: R.string.advanced_clock_like_text)
                stringResource(R.string.advanced_colour_choice, title, name)
            },
            onSelect = onSelect,
            swatch = { option ->
                if (option == null) {
                    Box(Modifier.size(32.dp).border(4.dp, likeText, PixelShapes.small))
                } else {
                    Box(Modifier.size(32.dp).background(Color(option.argb), PixelShapes.small))
                }
            },
        )
    }
}

/**
 * The top of home with these values, on the sky: the clock, the date and the battery under it and two apps. As tall
 * as it is; what doesn't fit is cut off at the bottom, like the rest of home below it.
 */
@Composable
private fun AdvancedPreview(
    appearance: Appearance,
    systemIs24Hour: Boolean,
) {
    val look = appearance.look
    val is24Hour = appearance.clockFormat.is24Hour(systemIs24Hour)
    val locale = LocalConfiguration.current.locales[0]
    // In the phone's language, like home's info line.
    val date = remember(locale) { PreviewDay.format(DateTimeFormatter.ofPattern("EEE d MMM", locale)) }
    val amPm = remember(locale) { PreviewTime.format(DateTimeFormatter.ofPattern("a", locale)) }
    val battery = remember(locale) { NumberFormat.getPercentInstance(locale).format(PREVIEW_BATTERY) }
    val style =
        PixelBuddyTheme.style.copy(
            textScale = look.textScale,
            text = Color(look.textArgb),
            textMuted = Color(look.secondaryArgb),
            clock = Color(look.clockArgb),
        )
    Box(
        Modifier
            .fillMaxWidth()
            .height(PreviewHeight)
            .clip(PixelShapes.large)
            .border(2.dp, PixelBuddyColors.TextMuted, PixelShapes.large)
            // Only a picture: TalkBack reads the values in the rows below.
            .clearAndSetSemantics {},
    ) {
        HomeBackground(Modifier.matchParentSize())
        BackgroundVeil(Modifier.matchParentSize())
        PixelBuddyTheme(style) {
            Column(Modifier.padding(horizontal = look.sideMarginDp.dp)) {
                Spacer(Modifier.height(look.headerTopDp.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    PixelClock(
                        text = if (is24Hour) "21:09" else "9:09",
                        contentDescription = "",
                        height = look.clockHeightDp.dp,
                        shadow = if (appearance.clockShadow) PixelBuddyColors.Shadow else null,
                        modifier = Modifier.weight(1f, fill = false),
                        time = PreviewTime,
                        face = appearance.clockStyle.face,
                    )
                    if (!is24Hour && appearance.clockStyle != ClockStyle.Analog) {
                        Spacer(Modifier.width(8.dp))
                        PixelBuddyTheme(style.copy(textScale = look.infoScale)) {
                            BasicText(amPm, style = PixelText.small)
                        }
                    }
                }
                PixelBuddyTheme(style.copy(textScale = look.infoScale)) {
                    val lineSpace = headerLineSpace(PixelText.small)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier =
                            Modifier
                                .then(
                                    look.clockGapDp?.let { gap ->
                                        Modifier.spaced(top = gap.dp - lineSpace.aboveLetters)
                                    }
                                        ?: Modifier,
                                ).heightIn(min = 48.dp),
                    ) {
                        BasicText(date, style = PixelText.small.copy(color = style.text))
                        BasicText(battery, style = PixelText.small.copy(color = style.text))
                    }
                    // The cartridge slot, once its space is set: from the date's letters, to the first app's icon.
                    if (look.cartridgeGapTopDp != null || look.cartridgeGapBottomDp != null) {
                        val lines = lineSpace.belowLetters + lineSpace.aboveLetters
                        val firstIcon = look.headerBottomDp.dp + look.rowGapDp.dp / 2 + ((48 - look.iconDp).dp / 2)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier =
                                Modifier
                                    .spaced(
                                        top = look.cartridgeGapTopDp?.let { it.dp - lines } ?: 0.dp,
                                        bottom =
                                            look.cartridgeGapBottomDp?.let {
                                                it.dp - lineSpace.belowLetters - firstIcon.coerceAtLeast(0.dp)
                                            } ?: 0.dp,
                                    ).heightIn(min = 48.dp),
                        ) {
                            Box(Modifier.size(12.dp).border(2.dp, style.text))
                            BasicText(PREVIEW_CARTRIDGE, style = PixelText.small.copy(color = style.text))
                        }
                    }
                }
                Spacer(Modifier.height(look.headerBottomDp.dp))
                PreviewApps.forEach { (name, plate) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(look.iconGapDp.dp),
                        modifier = Modifier.heightIn(min = 48.dp).padding(vertical = look.rowGapDp.dp / 2),
                    ) {
                        Box(
                            Modifier
                                .size(look.iconDp.dp)
                                .background(plate, PixelShapes.small)
                                .border(2.dp, PixelBuddyColors.Shadow, PixelShapes.small),
                        )
                        BasicText(name, style = PixelText.body, maxLines = 1)
                    }
                }
            }
        }
    }
}

private const val DP = "dp"
private const val SP = "sp"

private val PreviewHeight = 280.dp
private val PreviewDay: LocalDate = LocalDate.of(2026, 11, 6)
private val PreviewTime: LocalTime = LocalTime.of(21, 9)
private const val PREVIEW_BATTERY = 0.58

/** The preview's cartridge: a name the same in every language. */
private const val PREVIEW_CARTRIDGE = "Pixel"

/** Apps of the preview, with their icons' colour: names that are the same in every language. */
private val PreviewApps = listOf("Maps" to Color(0xFF3E6B3F), "Signal" to Color(0xFF3D5AA8))

internal val TextColour.label: Int
    get() =
        when (this) {
            TextColour.White -> R.string.text_colour_white
            TextColour.Grey -> R.string.text_colour_grey
            TextColour.Cream -> R.string.text_colour_cream
            TextColour.Yellow -> R.string.text_colour_yellow
            TextColour.Peach -> R.string.text_colour_peach
            TextColour.Pink -> R.string.text_colour_pink
            TextColour.Lavender -> R.string.text_colour_lavender
            TextColour.Cyan -> R.string.text_colour_cyan
            TextColour.Green -> R.string.text_colour_green
        }

/** From one line of the header's letters to the next one's, their touch targets one under the other. */
@Composable
private fun automaticLineGap(style: TextStyle): Int =
    headerLineSpace(style).let { (it.belowLetters + it.aboveLetters).value.roundToInt() }

/** The lines under the clock in [look]'s size, as home draws them. */
@Composable
private fun infoLine(look: HomeLook): TextStyle =
    PixelText.style(HomeLook.SMALL_SP * look.infoScale, PixelBuddyTheme.style.textMuted, scaled = false)

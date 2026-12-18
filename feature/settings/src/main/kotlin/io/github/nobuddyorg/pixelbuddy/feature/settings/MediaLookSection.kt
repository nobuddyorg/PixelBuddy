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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MediaLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundVeil
import io.github.nobuddyorg.pixelbuddy.core.designsystem.HomeBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MediaGlyph
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MediaGlyphs
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.crispTextSizes
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Size and spacing of the media controls on home (#25): the album art, the buttons, title and artist, and the space
 * above and below them, each automatic until set (see [MediaLook]). A preview shows the controls between the lines
 * above them and the favorites, as home has them with the [appearance]. "Reset" clears only these values.
 */
@Composable
internal fun MediaLookSection(
    media: MediaLook,
    appearance: Appearance,
    update: ((Settings) -> Settings) -> Unit,
) {
    val density = LocalDensity.current
    val edit: ((MediaLook) -> MediaLook) -> Unit = { change ->
        update { it.copy(notifications = it.notifications.copy(mediaLook = change(it.notifications.mediaLook))) }
    }
    val auto = stringResource(R.string.advanced_auto)
    Column {
        SectionHeader(stringResource(R.string.media_look))
        MediaPreview(media, appearance)
        ExactValueRow(
            title = stringResource(R.string.media_art_size),
            values = MediaLook.ART_DP.step(4).toList(),
            value = media.art,
            exact = media.artDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(artDp = dp) } },
            onClear = { edit { it.copy(artDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.media_button_size),
            values = MediaLook.BUTTON_DP.step(3).toList(),
            value = media.button,
            exact = media.buttonDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(buttonDp = dp) } },
            onClear = { edit { it.copy(buttonDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.media_text_size),
            values = crispTextSizes(MediaLook.TEXT_SP, density.density, density.fontScale),
            value = media.text ?: appearance.look.infoSp,
            exact = media.textSp != null,
            unit = SP,
            auto = stringResource(R.string.media_text_size_auto),
            onSet = { sp -> edit { it.copy(textSp = sp) } },
            onClear = { edit { it.copy(textSp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.media_gap_top),
            values = MediaLook.GAP_TOP_DP.step(2).toList(),
            value = media.gapTop,
            exact = media.gapTopDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(gapTopDp = dp) } },
            onClear = { edit { it.copy(gapTopDp = null) } },
        )
        ExactValueRow(
            title = stringResource(R.string.media_gap_bottom),
            values = MediaLook.GAP_BOTTOM_DP.step(2).toList(),
            value = media.gapBottom,
            exact = media.gapBottomDp != null,
            unit = DP,
            auto = auto,
            onSet = { dp -> edit { it.copy(gapBottomDp = dp) } },
            onClear = { edit { it.copy(gapBottomDp = null) } },
        )
        TextButton(
            stringResource(R.string.media_look_reset),
            { edit { MediaLook() } },
            enabled = media.count > 0,
        )
    }
}

/**
 * The media controls on the sky with these values: the date line above them, the space above, the controls, the
 * space below and the first favorite, the spaces as they show on home. Only a picture: TalkBack reads the values in
 * the rows below.
 */
@Composable
private fun MediaPreview(
    media: MediaLook,
    appearance: Appearance,
) {
    val look = appearance.look
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(locale) { PreviewDay.format(DateTimeFormatter.ofPattern("EEE d MMM", locale)) }
    val style =
        PixelBuddyTheme.style.copy(
            textScale = look.infoScale,
            text = Color(look.textArgb),
            textMuted = Color(look.secondaryArgb),
        )
    val mediaStyle = media.text?.let { sp -> style.copy(textScale = sp / HomeLook.SMALL_SP) } ?: style
    Box(
        Modifier
            .fillMaxWidth()
            .clip(PixelShapes.large)
            .border(2.dp, PixelBuddyColors.TextMuted, PixelShapes.large)
            .clearAndSetSemantics {},
    ) {
        HomeBackground(Modifier.matchParentSize())
        BackgroundVeil(Modifier.matchParentSize())
        PixelBuddyTheme(style) {
            Column(Modifier.padding(horizontal = look.sideMarginDp.dp, vertical = 16.dp)) {
                // The space above counts from the letters' baseline, as on home.
                var underLetters by remember { mutableStateOf(0.dp) }
                val density = LocalDensity.current
                BasicText(
                    date,
                    style = PixelText.small.copy(color = style.text),
                    onTextLayout = { line ->
                        underLetters = with(density) { (line.size.height - line.lastBaseline).toDp() }
                    },
                )
                Spacer(Modifier.height((media.gapTop.dp - underLetters).coerceAtLeast(0.dp)))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        Modifier
                            .size(media.art.dp)
                            .background(ArtColour, PixelShapes.small)
                            .border(2.dp, PixelBuddyColors.Shadow, PixelShapes.small),
                    )
                    PixelBuddyTheme(mediaStyle) {
                        // As on home: no taller than the cover, the lines' own space reaching past it.
                        Column(Modifier.weight(1f).heightIn(max = media.art.dp).wrapContentHeight(unbounded = true)) {
                            BasicText(
                                PREVIEW_TITLE,
                                style = PixelText.small.copy(color = mediaStyle.text),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            BasicText(
                                PREVIEW_ARTIST,
                                style = PixelText.small,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    listOf(MediaGlyphs.PREVIOUS, MediaGlyphs.PAUSE, MediaGlyphs.NEXT).forEach { glyph ->
                        Box(
                            Modifier.width(maxOf(48.dp, media.button.dp + 12.dp)).height(media.button.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            MediaGlyph(glyph, media.button.dp)
                        }
                    }
                }
                Spacer(Modifier.height(media.gapBottom.dp))
                PixelBuddyTheme(style.copy(textScale = look.textScale)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(look.iconGapDp.dp),
                    ) {
                        Box(
                            Modifier
                                .size(look.iconDp.dp)
                                .background(AppColour, PixelShapes.small)
                                .border(2.dp, PixelBuddyColors.Shadow, PixelShapes.small),
                        )
                        BasicText(PREVIEW_APP, style = PixelText.body, maxLines = 1)
                    }
                }
            }
        }
    }
}

private const val DP = "dp"
private const val SP = "sp"

/** Names that are the same in every language. */
private const val PREVIEW_TITLE = "Pixel Dreams"
private const val PREVIEW_ARTIST = "8-Bit Club"
private const val PREVIEW_APP = "Maps"
private val PreviewDay: LocalDate = LocalDate.of(2026, 11, 6)
private val ArtColour = Color(0xFFB0457A)
private val AppColour = Color(0xFF3E6B3F)

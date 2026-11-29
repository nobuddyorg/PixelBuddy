package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySpeed
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.designsystem.DitheredSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MovingSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime

/**
 * The moving sky on home (#81): off until chosen, then calm or lively, with a preview of a night and a day that
 * moves like home, its speed and, folded away, which elements show. [change] edits the stored settings. A block of
 * its own, so it can move to another page as it is.
 */
@Composable
internal fun MovingSkySection(
    appearance: Appearance,
    change: ((MovingSkySettings) -> MovingSkySettings) -> Unit,
) {
    val sky = appearance.movingSky
    Column {
        SectionHeader(stringResource(R.string.moving_sky_title))
        BasicText(stringResource(R.string.moving_sky_text), style = MutedStyle)
        ChoiceRow(
            label = stringResource(R.string.moving_sky_mode),
            options = MovingSkyMode.entries,
            selected = sky.mode,
            text = { stringResource(it.label) },
            onSelect = { mode -> change { it.copy(mode = mode) } },
        )
        BasicText(stringResource(sky.mode.summary), style = MutedStyle)
        if (sky.mode == MovingSkyMode.Off) return@Column
        MovingSkyPreview(appearance)
        ChoiceRow(
            label = stringResource(R.string.moving_sky_speed),
            options = MovingSkySpeed.entries,
            selected = sky.speed,
            text = { stringResource(it.label) },
            onSelect = { speed -> change { it.copy(speed = speed) } },
        )
        var elementsOpen by rememberSaveable { mutableStateOf(false) }
        ListRow(
            title = stringResource(R.string.moving_sky_elements),
            subtitle =
                stringResource(
                    if (elementsOpen) R.string.moving_sky_elements_hide else R.string.moving_sky_elements_show,
                ),
            onClick = { elementsOpen = !elementsOpen },
        )
        if (elementsOpen) {
            ToggleRow(
                title = stringResource(R.string.moving_sky_clouds),
                subtitle = stringResource(R.string.moving_sky_clouds_summary),
                checked = sky.clouds,
                onChange = { on -> change { it.copy(clouds = on) } },
                on = stringResource(R.string.toggle_on),
                off = stringResource(R.string.toggle_off),
            )
            ToggleRow(
                title = stringResource(R.string.moving_sky_night),
                subtitle =
                    stringResource(
                        if (sky.mode == MovingSkyMode.Lively) {
                            R.string.moving_sky_night_summary_lively
                        } else {
                            R.string.moving_sky_night_summary
                        },
                    ),
                checked = sky.nightSky,
                onChange = { on -> change { it.copy(nightSky = on) } },
                on = stringResource(R.string.toggle_on),
                off = stringResource(R.string.toggle_off),
            )
        }
        BasicText(
            stringResource(R.string.moving_sky_pauses),
            style = MutedStyle,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/**
 * A night and a day of the moving sky (#81) as home shows them, moving there too, so a change shows at once. The
 * moon is the theme's, in its real phase; the weather is left out. Only a picture for TalkBack, like the phase strip.
 */
@Composable
private fun MovingSkyPreview(appearance: Appearance) {
    val sky = appearance.movingSky
    val scene =
        (PixelBuddyTheme.style.movingSky ?: SkyScene()).copy(
            weather = null,
            lively = sky.mode == MovingSkyMode.Lively,
            slow = sky.speed == MovingSkySpeed.Slow,
            clouds = sky.clouds,
            nightSky = sky.nightSky,
        )
    val themeSky = PixelBuddyTheme.style.sky
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clearAndSetSemantics {},
    ) {
        listOf(
            Triple(SkyTime.Night, SkyPhase.Night, R.string.moving_sky_preview_night),
            Triple(SkyTime.Day, SkyPhase.Day, R.string.moving_sky_preview_day),
        ).forEach { (time, phase, label) ->
            // A sky that follows the sun shows that time's colours, a fixed one its own.
            val colors =
                if (appearance.skyFollowsSun) {
                    phase
                        .stops(
                            appearance.darkNights,
                        ).map { Color(it) }
                } else {
                    themeSky
                }
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().height(PreviewHeight).border(2.dp, MutedTextColor)) {
                    DitheredSky(
                        modifier = Modifier.matchParentSize(),
                        colors = colors,
                        dithering = appearance.dithering,
                        scanlines = appearance.scanlines,
                    )
                    MovingSky(
                        scene = scene.copy(time = time),
                        modifier = Modifier.matchParentSize(),
                        moonBand = PreviewMoonBand,
                        colors = colors,
                        scanlines = appearance.scanlines,
                    )
                }
                BasicText(stringResource(label), style = MutedStyle, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

private val PreviewHeight = 96.dp
private val PreviewMoonBand = 24.dp

private val MovingSkyMode.label: Int
    get() =
        when (this) {
            MovingSkyMode.Off -> R.string.moving_sky_off
            MovingSkyMode.Calm -> R.string.moving_sky_calm
            MovingSkyMode.Lively -> R.string.moving_sky_lively
        }

private val MovingSkyMode.summary: Int
    get() =
        when (this) {
            MovingSkyMode.Off -> R.string.moving_sky_off_summary
            MovingSkyMode.Calm -> R.string.moving_sky_calm_summary
            MovingSkyMode.Lively -> R.string.moving_sky_lively_summary
        }

private val MovingSkySpeed.label: Int
    get() =
        when (this) {
            MovingSkySpeed.Slow -> R.string.moving_sky_speed_slow
            MovingSkySpeed.Normal -> R.string.moving_sky_speed_normal
        }

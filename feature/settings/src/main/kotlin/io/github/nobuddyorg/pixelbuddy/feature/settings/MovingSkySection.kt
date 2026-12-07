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
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.clipRound

/**
 * The moving sky on home (#81): off until chosen, then calm or lively, with a preview of a night and a day that
 * moves like home, its speed and, folded away, which elements show: lively has more of them. [weatherOn] tells
 * whether home has the weather, which the weather element needs. [change] edits the stored settings. A block of its
 * own, so it can move to another page as it is.
 */
@Composable
internal fun MovingSkySection(
    appearance: Appearance,
    weatherOn: Boolean,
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
            // Only lively shows these: calm stays clouds, stars and the moon.
            if (sky.mode == MovingSkyMode.Lively) LivelyElements(sky, weatherOn, change)
        }
        BasicText(
            stringResource(R.string.moving_sky_pauses),
            style = MutedStyle,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/**
 * The switches for the groups only the lively sky shows (#81): birds and passers-by, the UFO, weather, seasons. While
 * home has no weather ([weatherOn] false), the weather element says it waits for it instead of what it shows.
 */
@Composable
private fun LivelyElements(
    sky: MovingSkySettings,
    weatherOn: Boolean,
    change: ((MovingSkySettings) -> MovingSkySettings) -> Unit,
) {
    ElementToggle(R.string.moving_sky_birds, R.string.moving_sky_birds_summary, sky.birds) { on ->
        change { it.copy(birds = on) }
    }
    ElementToggle(R.string.moving_sky_ufo, R.string.moving_sky_ufo_summary, sky.ufo) { on ->
        change { it.copy(ufo = on) }
    }
    val weatherSummary = if (weatherOn) R.string.moving_sky_weather_summary else R.string.moving_sky_weather_needs
    ElementToggle(R.string.moving_sky_weather, weatherSummary, sky.weatherEffects) { on ->
        change { it.copy(weatherEffects = on) }
    }
    ElementToggle(R.string.moving_sky_seasons, R.string.moving_sky_seasons_summary, sky.seasons) { on ->
        change { it.copy(seasons = on) }
    }
}

@Composable
private fun ElementToggle(
    title: Int,
    summary: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    ToggleRow(
        title = stringResource(title),
        subtitle = stringResource(summary),
        checked = checked,
        onChange = onChange,
        on = stringResource(R.string.toggle_on),
        off = stringResource(R.string.toggle_off),
    )
}

/**
 * A night and a day of the moving sky (#81) as home shows them, moving there too, so a change shows at once. The
 * moon is the theme's, in its real phase; the day has the weather now, the night none. Only a picture for TalkBack,
 * like the phase strip.
 */
@Composable
private fun MovingSkyPreview(appearance: Appearance) {
    val sky = appearance.movingSky
    val scene =
        (PixelBuddyTheme.style.movingSky ?: SkyScene()).copy(
            lively = sky.mode == MovingSkyMode.Lively,
            slow = sky.speed == MovingSkySpeed.Slow,
            clouds = sky.clouds,
            nightSky = sky.nightSky,
            birds = sky.birds,
            ufo = sky.ufo,
            weatherEffects = sky.weatherEffects,
            seasons = sky.seasons,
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
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(PreviewHeight)
                        .clipRound(PixelShapes.large)
                        .border(2.dp, MutedTextColor, PixelShapes.large),
                ) {
                    DitheredSky(
                        modifier = Modifier.matchParentSize(),
                        colors = colors,
                        dithering = appearance.dithering,
                        scanlines = appearance.scanlines,
                    )
                    MovingSky(
                        scene = if (time == SkyTime.Day) scene.copy(time = time) else scene.copy(time, weather = null),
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

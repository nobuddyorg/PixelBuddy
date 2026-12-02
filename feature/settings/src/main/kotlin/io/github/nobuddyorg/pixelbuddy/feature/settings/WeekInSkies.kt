package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.background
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.data.world.DaySky
import io.github.nobuddyorg.pixelbuddy.core.data.world.WeekDay
import io.github.nobuddyorg.pixelbuddy.core.designsystem.DitheredSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MovingSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyHabit
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import kotlinx.coroutines.launch
import java.time.format.TextStyle as DateTextStyle

/**
 * The week in skies (#199): seven small skies, one per day, the oldest first and today last, drawn as home draws the
 * day: a day sky with its clouds, or a night sky with stars after a calm evening. A day home was never looked at is an
 * empty frame. Under each only its weekday's letter: no numbers, no totals, no best day. TalkBack reads the week as a
 * whole, a day after the other. [onShare] gets the strip as a picture, as it shows here.
 */
@Composable
internal fun WeekInSkies(
    week: List<WeekDay>,
    appearance: Appearance,
    onShare: (ImageBitmap) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val names = week.map { it.date.dayOfWeek.getDisplayName(DateTextStyle.FULL, locale) }
    val looks = week.map { stringResource(it.sky.lookText()) }
    val spoken = names.zip(looks) { name, look -> "$name: $look" }.joinToString(". ")
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    // Recorded as drawn, for the picture that is shared: with its own background, so it isn't clear.
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }.background(PixelBuddyColors.Shadow)
                    .padding(6.dp)
                    .clearAndSetSemantics { contentDescription = spoken },
        ) {
            week.forEach { day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    DaySkyPicture(day.sky, appearance)
                    BasicText(
                        day.date.dayOfWeek.getDisplayName(DateTextStyle.NARROW, locale),
                        style = MutedStyle.copy(textAlign = TextAlign.Center),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        }
        TextButton(
            text = stringResource(R.string.world_week_share),
            onClick = { scope.launch { onShare(layer.toImageBitmap()) } },
        )
    }
}

/** One day's small sky, still; an empty frame without one. A sky that follows the sun shows that time's colours. */
@Composable
private fun DaySkyPicture(
    sky: DaySky?,
    appearance: Appearance,
) {
    val frame = Modifier.fillMaxWidth().height(DayHeight).border(2.dp, MutedTextColor)
    if (sky == null) {
        Box(frame)
        return
    }
    val time = if (sky.starry) SkyTime.Night else SkyTime.Day
    val phase = if (sky.starry) SkyPhase.Night else SkyPhase.Day
    val colors =
        if (appearance.skyFollowsSun) {
            phase.stops(appearance.darkNights).map { Color(it) }
        } else {
            PixelBuddyTheme.style.sky
        }
    // Each day its own seed, so seven cloudy days don't look the same.
    val scene =
        SkyScene(
            time = time,
            clouds = false,
            nightSky = false,
            seed = sky.date.toEpochDay().toInt(),
            habit = SkyHabit(sky.clouds, starry = sky.starry),
            still = true,
        )
    Box(frame) {
        DitheredSky(
            modifier = Modifier.matchParentSize(),
            colors = colors,
            dithering = appearance.dithering,
            scanlines = appearance.scanlines,
        )
        MovingSky(
            scene = scene,
            modifier = Modifier.matchParentSize(),
            paused = true,
            moonBand = DayMoonBand,
            colors = colors,
            scanlines = appearance.scanlines,
        )
    }
}

/** What a day's sky looks like, in words, for TalkBack. */
private fun DaySky?.lookText(): Int =
    when {
        this == null -> R.string.world_week_none
        starry && clouds == 0 -> R.string.world_week_starry
        starry -> R.string.world_week_starry_clouds
        clouds == 0 -> R.string.world_week_clear
        clouds == 1 -> R.string.world_week_few
        clouds == 2 -> R.string.world_week_cloudy
        else -> R.string.world_week_overcast
    }

private val DayHeight = 72.dp
private val DayMoonBand = 12.dp

package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.data.usage.startOfDay
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import java.time.Duration
import java.time.ZoneId

/**
 * "Your day" (#101): the numbers the calm world's sky is drawn from, for those who chose the details on tap; by default
 * the sky is the only feedback. Nothing new is read or kept for it: it is the last read of the phone's use home already
 * has, and the state the sky shows. A number that wasn't read yet is null and left out.
 */
internal data class YourDay(
    /** In apps other than PixelBuddy since midnight. */
    val today: Duration?,
    /** In apps in the last hour. */
    val lastHour: Duration?,
    /** Unlocks since midnight. */
    val unlocks: Int?,
    /** The daily goal; null without the usage access, where the sky can't follow it. */
    val goal: Duration?,
    /** What the sky says about the day; null before the first read. */
    val line: DayLine?,
) {
    companion object {
        val LAST_HOUR: Duration = Duration.ofHours(1)

        /**
         * The day from the last read [use] and the [state] the sky shows, judged when [use] was read; midnight in
         * [zone]. Without the usage access ([accessMissing]) only that it is missing. The sentence is the sky's: a
         * storm before all, then a [focus], then the stars where the sky can show them ([stars]: not by day, not under
         * overcast weather), then the clouds.
         */
        fun of(
            use: PhoneUse?,
            state: WorldState?,
            goal: Duration,
            focus: Boolean,
            stars: Boolean,
            accessMissing: Boolean,
            zone: ZoneId,
        ): YourDay {
            if (accessMissing) return YourDay(null, null, null, null, DayLine.NoAccess)
            if (use == null) return YourDay(null, null, null, goal, null)
            val midnight = startOfDay(use.to, zone)
            val sky = state ?: WorldState()
            val line =
                when {
                    sky.storm -> DayLine.Storm
                    focus -> DayLine.Focus
                    stars && sky.starry -> DayLine.Starry
                    sky.clouds <= 0 -> DayLine.Clear
                    sky.clouds == 1 -> DayLine.Few
                    sky.clouds == 2 -> DayLine.Cloudy
                    else -> DayLine.Overcast
                }
            return YourDay(
                today = use.inApps(midnight, use.to),
                lastHour = use.inApps(use.to.minus(LAST_HOUR), use.to),
                unlocks = use.unlocksBetween(midnight, use.to),
                goal = goal,
                line = line,
            )
        }
    }
}

/** One calm sentence about the sky in "Your day" (#101). */
internal enum class DayLine(
    @param:StringRes val text: Int,
) {
    Clear(R.string.home_day_clear),
    Few(R.string.home_day_few),
    Cloudy(R.string.home_day_cloudy),
    Overcast(R.string.home_day_overcast),
    Storm(R.string.home_day_storm),
    Starry(R.string.home_day_starry),
    Focus(R.string.home_day_focus),
    NoAccess(R.string.home_day_no_access),
}

/**
 * "Your day" over home (#101), in the look of the question before an app whose time is up (#97): what the sky says,
 * then today's time in apps, the last hour, the unlocks and the goal, each only once it was read. "► Settings" opens
 * the pixel world's page ([onOpenSettings]). Back, a tap outside, "► Close" and leaving home end it with [onDismiss]:
 * the numbers aren't kept up to date while nobody looks.
 */
@Composable
internal fun YourDayDialog(
    day: YourDay,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(R.string.home_your_day)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onDismiss() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
                    .pixelPanel(PixelShapes.large)
                    .semantics { paneTitle = title }
                    // With the largest font and display size it may not fit: it scrolls, nothing is cut off.
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
        ) {
            BasicText(
                text = title,
                style = PixelText.body,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            val numbers =
                listOfNotNull(
                    day.today?.let { stringResource(R.string.home_day_in_apps, durationText(it)) },
                    day.lastHour?.let { stringResource(R.string.home_day_last_hour, durationText(it)) },
                    day.unlocks?.let { stringResource(R.string.home_day_unlocks, it) },
                    day.goal?.let { stringResource(R.string.home_day_goal, durationText(it)) },
                )
            day.line?.let { line ->
                BasicText(
                    text = stringResource(line.text),
                    style = PixelText.small,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
            if (numbers.isNotEmpty()) {
                // The numbers asked for, brighter than the sentence; one text, so TalkBack reads them in one go.
                BasicText(
                    text = numbers.joinToString("\n"),
                    style = PixelText.style(SMALL_SP),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
            MenuItem(stringResource(R.string.home_day_settings), maxLines = 2, onClick = onOpenSettings)
            MenuItem(
                stringResource(R.string.home_day_close),
                color = PixelBuddyColors.Text,
                maxLines = 2,
                onClick = onDismiss,
            )
        }
    }
}

/** As large as [PixelText.small], in the text's colour. */
private const val SMALL_SP = 14f

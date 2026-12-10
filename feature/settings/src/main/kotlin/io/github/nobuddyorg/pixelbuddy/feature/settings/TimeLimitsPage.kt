package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppLimit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TimeLimitSettings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import java.time.Duration

/**
 * "Off" while time limits are off (#97); on, that the usage access is missing, if it is (said here as well as on the
 * page and home, #100), or how many apps have a limit.
 */
@Composable
internal fun timeLimitsSummary(
    limits: TimeLimitSettings,
    access: Boolean,
): String {
    val count = limits.apps.size
    return when {
        !limits.enabled -> stringResource(R.string.time_limits_summary_off)
        !access -> stringResource(R.string.time_limits_summary_no_access)
        count == 0 -> stringResource(R.string.time_limits_summary_none)
        else -> pluralStringResource(R.plurals.time_limits_summary_on, count, count)
    }
}

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val timeLimitsEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.TimeLimits,
        section = SettingsSection.Behaviour,
        keywords = R.string.keywords_time_limits,
        settings = listOf(R.string.time_limits_enabled, R.string.time_limits_at_limit, R.string.usage_access_title),
        offered = { it.usageAccess != null },
    ) { state -> timeLimitsSummary(state.settings.timeLimits, state.usageAccess == true) }

/**
 * Daily time limits for single apps (#97). Off until turned on, and then only soft: the icon on home shows the time
 * running low and greys out once it is up, and opening it from home asks first unless only the grey icon is chosen.
 * The page says what a launcher can't stop and when the day starts again, explains the usage access ([access]) and
 * what is read of it, by the pixel world too while it reads it ([worldReads], #101), and, while it isn't allowed, how
 * to allow it, with the steps for [restrictedSettings] (#100). Turned off with the access still allowed, it says where
 * to take it back, or that the pixel world uses it. Then every app of the main profile, hidden ones too, with its
 * limit and [usageToday]; those with a limit when the page opens come first, and a change doesn't move a row. A tap on
 * an app shows the slider for its limit, whose start is no limit. Work apps can't get one: Android keeps their use
 * apart.
 */
@Composable
internal fun TimeLimitsPage(
    limits: TimeLimitSettings,
    apps: List<LauncherApp>,
    access: Boolean?,
    usageToday: Map<String, Duration>?,
    restrictedSettings: Boolean,
    update: ((Settings) -> Settings) -> Unit,
    onAction: (SettingsAction) -> Unit,
    worldReads: Boolean = false,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        ToggleRow(
            title = stringResource(R.string.time_limits_enabled),
            subtitle = stringResource(R.string.time_limits_enabled_summary),
            checked = limits.enabled,
            onChange = { on -> onAction(SettingsAction.SetTimeLimits(on)) },
        )
        if (!limits.enabled) {
            // PixelBuddy can't give the access back itself: say where that is.
            if (access == true) {
                Spacer(Modifier.height(8.dp))
                // Not "nothing is read" while the pixel world reads it (#101).
                val stillOn = if (worldReads) R.string.usage_access_still_on_world else R.string.usage_access_still_on
                BasicText(stringResource(stillOn), style = MutedStyle)
                TextButton(stringResource(R.string.usage_access_open), { onAction(SettingsAction.OpenUsageAccess) })
            }
            return@Column
        }
        if (access != null) {
            // Not "only today's time" while the pixel world reads more of it (#101).
            val explanation =
                if (worldReads) R.string.usage_access_explanation_world else R.string.usage_access_explanation
            UsageAccessInfo(access, restrictedSettings, onAction, explanation = explanation)
        }
        Spacer(Modifier.height(8.dp))
        ChoiceRow(
            label = stringResource(R.string.time_limits_at_limit),
            options = LimitAction.entries,
            selected = limits.atLimit,
            text = { action ->
                stringResource(
                    when (action) {
                        LimitAction.Mark -> R.string.time_limits_at_limit_mark
                        LimitAction.Ask -> R.string.time_limits_at_limit_ask
                    },
                )
            },
            onSelect = { action -> update { it.copy(timeLimits = it.timeLimits.copy(atLimit = action)) } },
        )
        BasicText(stringResource(R.string.time_limits_only_home), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        BasicText(stringResource(R.string.time_limits_midnight), style = MutedStyle)
        SectionHeader(stringResource(R.string.time_limits_apps))
        BasicText(stringResource(R.string.time_limits_apps_text), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        LimitedApps(limits, apps, usageToday, update)
        if (apps.any { !it.isMainProfile }) {
            Spacer(Modifier.height(8.dp))
            BasicText(stringResource(R.string.time_limits_work_apps), style = MutedStyle)
        }
    }
}

/** Every app of the main profile with its limit and today's use; a tap shows or hides its slider. */
@Composable
private fun LimitedApps(
    limits: TimeLimitSettings,
    apps: List<LauncherApp>,
    usageToday: Map<String, Duration>?,
    update: ((Settings) -> Settings) -> Unit,
) {
    // Fixed once per visit, also across a rotation: apps given a limit only move up the next time.
    val limitedFirst = rememberSaveable { ArrayList(limits.apps.map { it.id }) }
    val locale = LocalConfiguration.current.locales[0]
    val sorted =
        remember(apps, locale, limitedFirst) {
            val first = limitedFirst.toSet()
            AppSorter(locale)
                .sort(apps.filter { it.isMainProfile })
                .map { it.app }
                .sortedBy { it.key.id !in first }
        }
    // The app (key id) whose slider shows.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    sorted.forEach { app ->
        key(app.key) {
            val limit = limits.limits.firstOrNull { it.app == app.key }
            // Read, an app missing from it wasn't used today.
            val today = usageToday?.let { it[app.key.packageName] ?: Duration.ZERO }
            ListRow(
                title = app.label,
                subtitle = appLimitSummary(limit, today),
                onClick = { open = if (open == app.key.id) null else app.key.id },
            )
            if (open == app.key.id) {
                val step = limit?.let { stepOf(it.minutes.coerceAtLeast(1)) } ?: 0
                PixelSlider(
                    label = stringResource(R.string.time_limits_daily, app.label),
                    value = step,
                    range = 0..LIMIT_STEPS.lastIndex,
                    // As stored, also a length from a file that isn't one of the steps.
                    valueText =
                        limit?.let { limitDuration(it.limit) } ?: stringResource(R.string.time_limits_none),
                    onChange = { index ->
                        update { it.withTimeLimit(app.key, LIMIT_STEPS[index].takeIf { minutes -> minutes > 0 }) }
                    },
                )
            }
        }
    }
}

/** "30 min a day · 12 min today", or "No limit · 12 min today"; without today's use, the limit alone. */
@Composable
private fun appLimitSummary(
    limit: AppLimit?,
    today: Duration?,
): String {
    val day = limit?.let { stringResource(R.string.time_limits_per_day, limitDuration(it.limit)) }
    val none = stringResource(R.string.time_limits_none)
    return when {
        today == null -> day ?: none
        else -> stringResource(R.string.time_limits_app_summary, day ?: none, limitDuration(today))
    }
}

/**
 * The usage access (#97): allowed or not, what it lets an app see and what PixelBuddy reads of it ([explanation], the
 * time limits' or the pixel world's, #101), and while it isn't allowed the way to allow it ([allow]); for
 * [restrictedSettings], also the way through App info (#100).
 */
@Composable
internal fun UsageAccessInfo(
    access: Boolean,
    restrictedSettings: Boolean,
    onAction: (SettingsAction) -> Unit,
    explanation: Int = R.string.usage_access_explanation,
    allow: SettingsAction = SettingsAction.OpenUsageAccess,
) {
    Column {
        SectionHeader(stringResource(R.string.usage_access_title))
        BasicText(
            stringResource(if (access) R.string.usage_access_on else R.string.usage_access_off),
            style = BodyStyle.copy(color = if (access) PixelBuddyTheme.style.accent else BodyStyle.color),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(Modifier.height(8.dp))
        BasicText(stringResource(explanation), style = MutedStyle)
        if (!access) {
            Spacer(Modifier.height(8.dp))
            TextButton(stringResource(R.string.usage_access_allow), { onAction(allow) })
            // Only where Android may restrict it: an APK install on Android 13+ (#100).
            if (restrictedSettings) {
                BasicText(stringResource(R.string.notification_access_restricted), style = MutedStyle)
                TextButton(
                    stringResource(R.string.notification_access_app_info),
                    { onAction(SettingsAction.OpenAppInfo) },
                )
            }
        }
    }
}

/** A short duration: "45 min", "2 h", "1 h 30 min", in whole minutes. */
@Composable
internal fun limitDuration(duration: Duration): String {
    val minutes = duration.toMinutes().coerceAtLeast(0).toInt()
    val hours = minutes / 60
    return when {
        hours == 0 -> stringResource(R.string.limit_minutes, minutes)
        minutes % 60 == 0 -> stringResource(R.string.limit_hours, hours)
        else -> stringResource(R.string.limit_hours_minutes, hours, minutes % 60)
    }
}

/** The slider's step for a limit of [minutes]: the first that is at least as long, the last for longer ones. */
internal fun stepOf(minutes: Int): Int =
    LIMIT_STEPS.indexOfFirst { it >= minutes }.takeIf { it >= 0 } ?: LIMIT_STEPS.lastIndex

/** The limits the slider offers, in minutes; 0 is none. Fine steps where limits are short, coarser later. */
internal val LIMIT_STEPS = listOf(0, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240)

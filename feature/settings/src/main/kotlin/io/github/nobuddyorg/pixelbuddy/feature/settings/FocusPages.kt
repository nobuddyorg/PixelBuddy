package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusText
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSchedule
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** Changes the focus settings (#95) alone. */
internal typealias FocusUpdate = ((FocusSettings) -> FocusSettings) -> Unit

/** This update, for the focus settings (#95) alone. */
internal fun (((Settings) -> Settings) -> Unit).focus(): FocusUpdate =
    { change -> this { it.copy(focus = change(it.focus)) } }

/** The main page's line for focus mode (#95): until when one is on, else off without apps, else what is set. */
@Composable
internal fun focusSummary(
    focus: FocusSettings,
    until: String?,
): String =
    when {
        until != null -> stringResource(R.string.focus_summary_on, until)
        focus.apps.isEmpty() -> stringResource(R.string.focus_summary_off)
        else -> stringResource(R.string.focus_summary, focus.apps.size, focus.schedules.count { it.enabled })
    }

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val focusEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.Focus,
        section = SettingsSection.Behaviour,
        keywords = R.string.keywords_focus,
        settings =
            listOf(
                R.string.focus_apps_choose,
                R.string.focus_duration,
                R.string.focus_behavior,
                R.string.focus_start,
            ),
        subPages = listOf(SettingsPage.FocusApps, SettingsPage.FocusSchedules),
    ) { state -> focusSummary(state.settings.focus, state.focusUntil) }

/**
 * Focus mode (#95): what it does, the apps it pauses and how, starting one now and its schedules, then where it can't
 * reach. While a focus is on ([until]) its settings stay as they are, so ending it takes the wait on home: the page
 * says until when it is on and how to end it.
 */
@Composable
internal fun FocusPage(
    focus: FocusSettings,
    until: String?,
    is24Hour: Boolean,
    update: FocusUpdate,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(stringResource(R.string.focus_text), style = MutedStyle)
        if (until != null) {
            FocusLocked(until)
            FocusLimits()
            return@Column
        }
        SectionHeader(stringResource(R.string.focus_apps_title))
        ListRow(
            onClickLabel = openLabel(),
            title = stringResource(R.string.focus_apps_choose),
            subtitle =
                if (focus.apps.isEmpty()) {
                    stringResource(R.string.focus_apps_none)
                } else {
                    stringResource(R.string.focus_apps_chosen, focus.apps.size)
                },
            onClick = { onAction(SettingsAction.Navigate(SettingsPage.FocusApps)) },
        )
        SectionHeader(stringResource(R.string.focus_behavior))
        Column(Modifier.selectableGroup()) {
            FocusBehavior.entries.forEach { behavior ->
                OptionRow(
                    title = stringResource(behavior.label),
                    subtitle = stringResource(behavior.summary),
                    selected = behavior == focus.behavior,
                    onClick = { update { it.copy(behavior = behavior) } },
                )
            }
        }
        SectionHeader(stringResource(R.string.focus_start_title))
        val minutes = FocusMode.duration(focus.minutes)
        ChoiceRow(
            label = stringResource(R.string.focus_duration),
            options = FocusMode.DURATIONS,
            selected = minutes,
            text = { durationLabel(it) },
            onSelect = { chosen -> update { it.copy(minutes = chosen) } },
        )
        TextButton(
            stringResource(R.string.focus_start),
            { onAction(SettingsAction.StartFocus(minutes)) },
            enabled = focus.apps.isNotEmpty(),
        )
        if (focus.apps.isEmpty()) BasicText(stringResource(R.string.focus_start_needs_apps), style = MutedStyle)
        SectionHeader(stringResource(R.string.focus_schedules))
        ListRow(
            onClickLabel = openLabel(),
            title = stringResource(R.string.focus_schedules),
            subtitle = schedulesSummary(focus.schedules, is24Hour),
            onClick = { onAction(SettingsAction.Navigate(SettingsPage.FocusSchedules)) },
        )
        FocusLimits()
    }
}

/**
 * The apps a focus pauses (#95), every one of [apps] as a switch, hidden ones too. Those chosen when the page opens
 * come first; a switch doesn't move its row, so the next tap lands where the finger is. Locked while one is on as the
 * page opens: one that choosing an app here starts doesn't lock it before the next app is chosen.
 */
@Composable
internal fun FocusAppsPage(
    focus: FocusSettings,
    until: String?,
    apps: List<LauncherApp>,
    update: FocusUpdate,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        if (until != null) {
            FocusLocked(until)
            return@Column
        }
        BasicText(stringResource(R.string.focus_apps_text), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        // Fixed once per visit, also across a rotation: chosen apps only move up the next time.
        val chosenFirst = rememberSaveable { ArrayList(focus.apps.map { it.id }) }
        val locale = LocalConfiguration.current.locales[0]
        val sorted =
            remember(apps, locale, chosenFirst) {
                val first = chosenFirst.toSet()
                AppSorter(locale).sort(apps).map { it.app }.sortedBy { it.key.id !in first }
            }
        sorted.forEach { app ->
            key(app.key) {
                ToggleRow(
                    title = app.displayLabel(),
                    checked = app.key in focus.apps,
                    onChange = { on -> update { it.withApp(app.key, on) } },
                )
            }
        }
    }
}

/**
 * The times a focus starts and ends by itself (#95), at most [FocusMode.MAX_SCHEDULES]: each with a switch, its days
 * and its start and end in steps of [FocusMode.STEP_MINUTES]; an end at or before the start is the next day. A new
 * one is off until switched on: set first, it can't start a focus the moment it is added. Locked while a focus is on
 * as the page opens: one that a switch here starts doesn't lock it, so a mistaken switch can be undone.
 */
@Composable
internal fun FocusSchedulesPage(
    focus: FocusSettings,
    until: String?,
    is24Hour: Boolean,
    update: FocusUpdate,
) {
    Column {
        Spacer(Modifier.height(16.dp))
        if (until != null) {
            FocusLocked(until)
            return@Column
        }
        BasicText(stringResource(R.string.focus_schedules_text), style = MutedStyle)
        val locale = LocalConfiguration.current.locales[0]
        val steps = 0 until 24 * 60 / FocusMode.STEP_MINUTES

        fun change(
            index: Int,
            edit: (FocusSchedule) -> FocusSchedule,
        ) = update { settings ->
            settings.copy(schedules = settings.schedules.mapIndexed { i, it -> if (i == index) edit(it) else it })
        }
        focus.schedules.forEachIndexed { index, schedule ->
            val start = focusTime(schedule.start, is24Hour, locale)
            val end = focusTime(schedule.end, is24Hour, locale)
            Spacer(Modifier.height(16.dp))
            ToggleRow(
                title = stringResource(R.string.focus_schedule, index + 1),
                subtitle = scheduleSummary(schedule, is24Hour, locale),
                checked = schedule.enabled,
                onChange = { on -> change(index) { it.copy(enabled = on) } },
            )
            BasicText(
                stringResource(R.string.focus_schedule_days),
                style = BodyStyle,
                modifier = Modifier.padding(top = 8.dp),
            )
            DayChips(schedule.days, locale) { day, on ->
                change(index) { it.copy(days = if (on) it.days + day else it.days - day) }
            }
            PixelSlider(
                label = stringResource(R.string.focus_schedule_start),
                value = (schedule.start / FocusMode.STEP_MINUTES).coerceIn(steps),
                range = steps,
                valueText = start,
                onChange = { step -> change(index) { it.copy(start = step * FocusMode.STEP_MINUTES) } },
            )
            PixelSlider(
                label = stringResource(R.string.focus_schedule_end),
                value = (schedule.end / FocusMode.STEP_MINUTES).coerceIn(steps),
                range = steps,
                // At or before the start, it ends the next day.
                valueText =
                    if (schedule.end <= schedule.start) stringResource(R.string.focus_schedule_next_day, end) else end,
                onChange = { step -> change(index) { it.copy(end = step * FocusMode.STEP_MINUTES) } },
            )
            TextButton(
                stringResource(R.string.focus_schedule_remove),
                { update { it.copy(schedules = it.schedules.filterIndexed { i, _ -> i != index }) } },
                color = TextColor,
            )
        }
        if (focus.schedules.size < FocusMode.MAX_SCHEDULES) {
            Spacer(Modifier.height(16.dp))
            TextButton(
                stringResource(R.string.focus_schedule_add),
                {
                    val added = FocusSchedule(enabled = false)
                    update { it.copy(schedules = (it.schedules + added).take(FocusMode.MAX_SCHEDULES)) }
                },
            )
        }
    }
}

/** A focus is on until [until] (#95): its settings stay as they are, and how to end it early. */
@Composable
private fun FocusLocked(until: String) {
    Column {
        Spacer(Modifier.height(16.dp))
        BasicText(
            stringResource(R.string.focus_on, until),
            style = BodyStyle.copy(color = PixelBuddyTheme.style.accent),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(Modifier.height(8.dp))
        BasicText(stringResource(R.string.focus_locked), style = MutedStyle)
    }
}

/** What a launcher can't pause, and that nothing leaves the phone (#95). */
@Composable
private fun FocusLimits() {
    Column {
        SectionHeader(stringResource(R.string.focus_limits_title))
        BasicText(stringResource(R.string.focus_limits), style = MutedStyle)
    }
}

/**
 * The seven days as chips, from the first day of the week where the phone is; each says its whole name to TalkBack and
 * can be switched on and off. They wrap onto a second line where they don't fit, e.g. with the largest font.
 */
@Composable
private fun DayChips(
    days: Set<Int>,
    locale: Locale,
    onToggle: (day: Int, on: Boolean) -> Unit,
) {
    val first = WeekFields.of(locale).firstDayOfWeek
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        (0L until 7L).map { first.plus(it) }.forEach { day ->
            val on = day.value in days
            val color = if (on) PixelBuddyTheme.style.accent else MutedTextColor
            val name = day.getDisplayName(TextStyle.FULL, locale)
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(day.value, it) })
                        .semantics { contentDescription = name }
                        .border(2.dp, color, PixelShapes.small)
                        .padding(horizontal = 6.dp),
            ) {
                BasicText(
                    day.getDisplayName(TextStyle.SHORT, locale),
                    style = BodyStyle.copy(color = if (on) color else TextColor),
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

/** The schedules on the focus page: none, all off, or when each one that is on is. */
@Composable
private fun schedulesSummary(
    schedules: List<FocusSchedule>,
    is24Hour: Boolean,
): String {
    val on = schedules.filter { it.enabled }
    if (schedules.isEmpty()) return stringResource(R.string.focus_schedules_none)
    if (on.isEmpty()) return stringResource(R.string.focus_schedules_all_off)
    val locale = LocalConfiguration.current.locales[0]
    return on.map { scheduleSummary(it, is24Hour, locale) }.joinToString(" · ")
}

/** A length offered for a focus: `25 min`, `1 h`. */
@Composable
private fun durationLabel(minutes: Int): String =
    if (minutes < 60) {
        stringResource(R.string.focus_minutes, minutes)
    } else {
        stringResource(R.string.focus_hours, minutes / 60)
    }

/** One schedule's days and times, like "Mon–Fri 09:00–17:00". */
@Composable
private fun scheduleSummary(
    schedule: FocusSchedule,
    is24Hour: Boolean,
    locale: Locale,
): String {
    val days = dayRuns(schedule.days, locale).ifEmpty { stringResource(R.string.focus_schedule_no_days) }
    return "$days " + focusTime(schedule.start, is24Hour, locale) + "–" + focusTime(schedule.end, is24Hour, locale)
}

/** [minutes] after midnight like home's clock (#95): `09:00`, or `9:00 AM` on the 12-hour clock. */
internal fun focusTime(
    minutes: Int,
    is24Hour: Boolean,
    locale: Locale,
): String {
    val time = minutes.coerceIn(0, 24 * 60 - 1)
    return FocusText.time(LocalTime.of(time / 60, time % 60), is24Hour, locale)
}

/**
 * [days] (ISO, 1 is Monday) in the week's order where [locale] is, short: three or more days in a row as one run
 * (`Mon–Fri`), others one by one (`Sat, Sun`). A run goes on over the end of the week, so a weekend reads the same
 * where the week starts on Sunday, and a long one as `Fri–Mon`. Empty for no days.
 */
internal fun dayRuns(
    days: Set<Int>,
    locale: Locale,
): String {
    val first = WeekFields.of(locale).firstDayOfWeek
    val week = (0L until 7L).map { first.plus(it) }
    val runs = mutableListOf<MutableList<DayOfWeek>>()
    week.forEachIndexed { index, day ->
        if (day.value !in days) return@forEachIndexed
        val last = runs.lastOrNull()
        if (last != null && week.indexOf(last.last()) == index - 1) last += day else runs += mutableListOf(day)
    }
    // The end of the week runs on into its start.
    if (runs.size > 1 && runs.first().first() == week.first() && runs.last().last() == week.last()) {
        runs.last() += runs.removeAt(0)
    }

    fun DayOfWeek.short() = getDisplayName(TextStyle.SHORT, locale)
    return runs
        .flatMap { run ->
            if (run.size >= 3) listOf(run.first().short() + "–" + run.last().short()) else run.map { it.short() }
        }.joinToString(", ")
}

private val FocusBehavior.label: Int
    get() =
        when (this) {
            FocusBehavior.Hide -> R.string.focus_behavior_hide
            FocusBehavior.GreyOut -> R.string.focus_behavior_grey
            FocusBehavior.Ask -> R.string.focus_behavior_ask
        }

private val FocusBehavior.summary: Int
    get() =
        when (this) {
            FocusBehavior.Hide -> R.string.focus_behavior_hide_summary
            FocusBehavior.GreyOut -> R.string.focus_behavior_grey_summary
            FocusBehavior.Ask -> R.string.focus_behavior_ask_summary
        }

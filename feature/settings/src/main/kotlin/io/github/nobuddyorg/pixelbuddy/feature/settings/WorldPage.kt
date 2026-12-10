package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.data.world.FindKind
import io.github.nobuddyorg.pixelbuddy.core.data.world.WeekDay
import io.github.nobuddyorg.pixelbuddy.core.designsystem.DitheredSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MovingSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyHabit
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.clipRound
import io.github.nobuddyorg.pixelbuddy.core.designsystem.shortDuration

/**
 * The pixel world's row on the main page (#101): "Off", or what of it is on, or that nothing is yet; while the sky
 * reacts to the day without the usage access ([usageAccess] false), also that the access is missing, so it is never
 * silent. The reaction only counts where the usage access is offered at all.
 */
@Composable
internal fun worldSummary(
    settings: Settings,
    usageAccess: Boolean?,
): String {
    val world = settings.world
    if (!world.enabled) return stringResource(R.string.world_summary_off)
    val reacts = world.habits && usageAccess != null
    val moving = settings.appearance.movingSky.mode != MovingSkyMode.Off
    val parts =
        listOfNotNull(
            stringResource(R.string.moving_sky_title).takeIf { moving },
            stringResource(R.string.pet_title).takeIf { settings.pet.enabled },
            stringResource(R.string.world_summary_habits).takeIf { reacts },
        ).ifEmpty { listOf(stringResource(R.string.world_summary_empty)) }
    val missing = stringResource(R.string.world_summary_no_access).takeIf { reacts && usageAccess == false }
    return (parts + listOfNotNull(missing)).joinToString(" · ")
}

/** The main page's row for this page, and what the settings search finds on it (#105, #257). */
internal val worldEntry: SettingsEntry =
    SettingsEntry(
        page = SettingsPage.World,
        section = SettingsSection.Look,
        keywords = R.string.keywords_world,
        settings =
            listOf(
                R.string.moving_sky_title,
                R.string.world_enabled,
                R.string.moving_sky_mode,
                R.string.moving_sky_clouds,
                R.string.moving_sky_night,
                R.string.pet_show,
                R.string.world_habits,
                R.string.world_goal,
                R.string.world_details,
                R.string.world_week,
                R.string.pet_finds,
                R.string.pet_dizzy,
                R.string.pet_dizzy_after,
                R.string.pet_place,
                R.string.pet_side,
                R.string.pet_size,
                R.string.pet_lift,
                R.string.pet_edge_left,
                R.string.pet_edge_right,
                R.string.world_notifications,
            ),
    ) { state -> worldSummary(state.settings, state.usageAccess) }

/**
 * The calm pixel world (#101): one switch for all that lives on home, then the moving sky (#81), moved here as it was,
 * the pixel pet (#94) and how the sky and the pet react to the day. Off, the parts hide and keep their settings, and
 * the page says that the tools (focus mode, time limits, the pause before opening) keep working. The reaction is off
 * until chosen; switched on without the usage access ([usageAccess] false), the access is explained first
 * ([SettingsAction.SetWorldHabits]). On, it offers the daily goal, "Your day" on a tap on the sky, the week in skies
 * (#199) with its seven skies once it is on and read ([week]), the opt-in count of
 * notifications and the access with the steps for [restrictedSettings] (#100). Without the usage stats at all
 * ([usageAccess] null), there is no reaction to offer.
 */
@Composable
internal fun WorldPage(
    settings: Settings,
    usageAccess: Boolean?,
    restrictedSettings: Boolean,
    update: ((Settings) -> Settings) -> Unit,
    onAction: (SettingsAction) -> Unit,
    /** The week in skies (#199) while it is on and read; null otherwise. */
    week: List<WeekDay>? = null,
    /** The pet's shelf (#200) while its finds are on and read; null otherwise. */
    shelf: List<FindKind>? = null,
) {
    val world = settings.world
    Column {
        Spacer(Modifier.height(16.dp))
        ToggleRow(
            title = stringResource(R.string.world_enabled),
            subtitle = stringResource(R.string.world_enabled_summary),
            checked = world.enabled,
            onChange = { on -> update { it.copy(world = it.world.copy(enabled = on)) } },
        )
        if (!world.enabled) {
            Spacer(Modifier.height(8.dp))
            BasicText(stringResource(R.string.world_off_text), style = MutedStyle)
            return@Column
        }
        MovingSkySection(settings.appearance, settings.weather.enabled) { edit ->
            update { it.copy(appearance = it.appearance.copy(movingSky = edit(it.appearance.movingSky))) }
        }
        PetSection(
            settings.pet,
            dayOffered = usageAccess != null,
            reacts = world.reacts,
            shelf = shelf,
            onOpenPlace = { onAction(SettingsAction.Navigate(SettingsPage.PetPlace)) },
        ) { edit ->
            update { it.copy(pet = edit(it.pet)) }
        }
        if (usageAccess == null) return@Column
        SectionHeader(stringResource(R.string.world_day_title))
        BasicText(stringResource(R.string.world_day_text), style = MutedStyle)
        WorldPreview(settings.appearance)
        ToggleRow(
            title = stringResource(R.string.world_habits),
            subtitle = stringResource(R.string.world_habits_summary),
            checked = world.habits,
            onChange = { on -> onAction(SettingsAction.SetWorldHabits(on)) },
        )
        if (!world.habits) return@Column
        // In half hours, from the goal as home uses it: a value out of range from a file shows where it counts.
        val half = WorldSettings.GOAL_STEP
        PixelSlider(
            label = stringResource(R.string.world_goal),
            value = world.goal.toMinutes().toInt() / half,
            range = WorldSettings.MIN_GOAL / half..WorldSettings.MAX_GOAL / half,
            valueText = shortDuration(world.goal),
            onChange = { steps -> update { it.copy(world = it.world.copy(goalMinutes = steps * half)) } },
        )
        BasicText(stringResource(R.string.world_goal_summary), style = MutedStyle)
        Spacer(Modifier.height(8.dp))
        // No numbers unless chosen: then a tap on empty sky shows what the sky is drawn from.
        ToggleRow(
            title = stringResource(R.string.world_details),
            subtitle = stringResource(R.string.world_details_summary),
            checked = world.details,
            onChange = { on -> update { it.copy(world = it.world.copy(details = on)) } },
        )
        // A look back without numbers (#199): kept on the phone for a week only while it is on.
        ToggleRow(
            title = stringResource(R.string.world_week),
            subtitle = stringResource(R.string.world_week_summary),
            checked = world.week,
            onChange = { on -> update { it.copy(world = it.world.copy(week = on)) } },
        )
        if (world.week && week != null) {
            WeekInSkies(week, settings.appearance, onShare = { onAction(SettingsAction.ShareWeek(it)) })
            BasicText(stringResource(R.string.world_week_text), style = MutedStyle)
            Spacer(Modifier.height(8.dp))
        }
        ToggleRow(
            title = stringResource(R.string.world_notifications),
            // Stored either way; home counts them only while the dots are on.
            subtitle =
                stringResource(
                    if (settings.notifications.dots) {
                        R.string.world_notifications_summary
                    } else {
                        R.string.world_notifications_needs
                    },
                ),
            checked = world.notifications,
            onChange = { on -> update { it.copy(world = it.world.copy(notifications = on)) } },
        )
        Spacer(Modifier.height(8.dp))
        BasicText(stringResource(R.string.world_feeds), style = MutedStyle)
        UsageAccessInfo(
            usageAccess,
            restrictedSettings,
            onAction,
            explanation = R.string.world_usage_explanation,
            allow = SettingsAction.OpenWorldUsageAccess,
        )
    }
}

/**
 * Four small skies as home draws the day on them (#101): a calm day, a busy one, a limit near and a calm evening, each
 * one still picture. A sky that follows the sun shows that time's colours, a fixed one its own, like the moving sky's
 * preview. Only a picture for TalkBack; the labels under it say what each is.
 */
@Composable
private fun WorldPreview(appearance: Appearance) {
    val themeSky = PixelBuddyTheme.style.sky
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clearAndSetSemantics {},
    ) {
        listOf(
            Triple(SkyTime.Day, SkyHabit(0), R.string.world_preview_calm),
            Triple(SkyTime.Day, SkyHabit(3), R.string.world_preview_busy),
            Triple(SkyTime.Day, SkyHabit(1, storm = true), R.string.world_preview_limit),
            Triple(SkyTime.Night, SkyHabit(0, starry = true), R.string.world_preview_evening),
        ).forEach { (time, habit, label) ->
            val phase = if (time == SkyTime.Night) SkyPhase.Night else SkyPhase.Day
            val colors =
                if (appearance.skyFollowsSun) {
                    phase
                        .stops(
                            appearance.darkNights,
                        ).map { Color(it) }
                } else {
                    themeSky
                }
            val scene =
                SkyScene(time = time, clouds = false, nightSky = false, seed = 1, habit = habit, still = true)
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
                        scene = scene,
                        modifier = Modifier.matchParentSize(),
                        paused = true,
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
private val PreviewMoonBand = 16.dp

package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.cleanName
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.NeonStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.OriginalShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palette
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palettes
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline.OutlineColours
import kotlinx.serialization.Serializable
import java.time.Duration
import kotlin.math.roundToInt

// The pause before opening (#98), time limits (#97) and focus mode (#95) (#257).

/**
 * A short pause before the chosen [apps] open from home (#98), to think twice. It only applies to apps opened from
 * PixelBuddy: notifications, other apps and other launchers open them as always.
 */
@Serializable
data class LaunchPauseSettings(
    val apps: Set<AppKey> = emptySet(),
    val length: PauseLength = PauseLength.Five,
)

/**
 * Daily time limits for single apps (#97). Off by default; the usage access is only asked for once they are turned
 * on. The [limits] are kept while they are off, so turning them on again brings them back. A list, not a map: a
 * limit for a group of apps (#91) can sit next to it later.
 */
@Serializable
data class TimeLimitSettings(
    val enabled: Boolean = false,
    /** What opening an app from home does once its time is up: soft options only, a launcher can't block apps. */
    val atLimit: LimitAction = LimitAction.Ask,
    val limits: List<AppLimit> = emptyList(),
) {
    /** The apps with a limit, e.g. to clean up after uninstalls. */
    val apps: Set<AppKey> get() = limits.mapTo(HashSet()) { it.app }

    /** Without [apps] (they were uninstalled). */
    fun without(apps: Set<AppKey>): TimeLimitSettings =
        if (limits.none { it.app in apps }) this else copy(limits = limits.filterNot { it.app in apps })
}

/** One app's daily limit (#97), in [minutes]. Its use is counted per package: all of the app's screens share it. */
@Serializable
data class AppLimit(
    val app: AppKey,
    val minutes: Int = 30,
) {
    /** The limit, brought into 1 minute to 24 hours, so a damaged file can't break home. */
    val limit: Duration get() = Duration.ofMinutes(minutes.coerceIn(MIN_MINUTES, MAX_MINUTES).toLong())

    companion object {
        const val MIN_MINUTES: Int = 1
        const val MAX_MINUTES: Int = 24 * 60
    }
}

/** What happens when an app's time is up (#97). Stored in the settings: don't rename. */
@Serializable
enum class LimitAction {
    /** Its icon on home is greyed out, nothing more. */
    Mark,

    /** Also "Time's up. Open anyway?" before it opens from home. */
    Ask,
}

/** How long the pause before opening an app lasts (#98). Stored in the settings: don't rename. */
@Serializable
enum class PauseLength(
    val seconds: Int,
) {
    Three(3),
    Five(5),
    Ten(10),
    Fifteen(15),
}

/**
 * Focus mode (#95): the chosen [apps] pause for a while or at set times, as [behavior] says. Whether a focus is on is
 * worked out from these and the time whenever home looks ([FocusMode.at]); nothing runs in between. Like the pause
 * before opening, it only applies to apps opened from PixelBuddy.
 */
@Serializable
data class FocusSettings(
    /** The apps that pause while a focus is on; while there are none, no focus starts. */
    val apps: Set<AppKey> = emptySet(),
    val behavior: FocusBehavior = FocusBehavior.GreyOut,
    /** Weekly times a focus starts and ends by itself, at most [FocusMode.MAX_SCHEDULES]. */
    val schedules: List<FocusSchedule> = emptyList(),
    /** How long the last focus started by hand was, offered first the next time; see [FocusMode.DURATIONS]. */
    val minutes: Int = FocusMode.DEFAULT_MINUTES,
    /** The focus started by hand, if there was one; one that is over is just ignored. */
    val session: FocusSession? = null,
    /** Epoch milliseconds: no schedule starts a focus before this, set when a focus was ended early. */
    val scheduleOffUntil: Long? = null,
) {
    /** [app] pauses during a focus from now on, or no longer if not [on]. */
    fun withApp(
        app: AppKey,
        on: Boolean,
    ): FocusSettings = copy(apps = if (on) apps + app else apps - app)

    /**
     * These settings with the focus that is on on [phone]: its focus started by hand and its schedules' rest. An import
     * (#21) brings the apps and the schedules, but neither starts nor ends a focus.
     */
    fun withRunning(phone: FocusSettings): FocusSettings =
        copy(session = phone.session, scheduleOffUntil = phone.scheduleOffUntil)
}

/** What a paused app does on home while a focus is on (#95). Stored in the settings: don't rename. */
@Serializable
enum class FocusBehavior {
    /** Gone from home, the list of all apps and the search. */
    Hide,

    /** In its place, grey and marked; a tap only says until when it is paused. */
    GreyOut,

    /** Like [GreyOut], but a tap asks whether to open it anyway. */
    Ask,
}

/**
 * A weekly focus time (#95) in the phone's local time: on each of [days] from [start] until [end]. An [end] at or
 * before [start] is on the next day, so a night runs from the evening it starts. Values out of range, from a damaged
 * file, are ignored or brought into range by [FocusMode].
 */
@Serializable
data class FocusSchedule(
    /** ISO weekdays the focus starts on: 1 is Monday, 7 Sunday. */
    val days: Set<Int> = setOf(1, 2, 3, 4, 5),
    /** Minutes after midnight. */
    val start: Int = 9 * 60,
    /** Minutes after midnight. */
    val end: Int = 17 * 60,
    val enabled: Boolean = true,
)

/** A focus started by hand (#95), in epoch milliseconds: absolute, so moving to another time zone doesn't change it. */
@Serializable
data class FocusSession(
    val startedAt: Long,
    val endsAt: Long,
)

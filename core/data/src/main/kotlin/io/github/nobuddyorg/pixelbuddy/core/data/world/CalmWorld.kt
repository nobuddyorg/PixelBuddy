package io.github.nobuddyorg.pixelbuddy.core.data.world

import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.data.usage.startOfDay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** What feeds the calm world (#101). Every signal is optional: one that is missing changes nothing. */
data class WorldSignals(
    /** Recent use of the phone; null without the usage access or while the sky doesn't react to the day. */
    val use: PhoneUse? = null,
    /** A focus is on (#95). */
    val focus: Boolean = false,
    /** Some daily limit has a quarter or less left and isn't reached yet (#97). */
    val limitNear: Boolean = false,
    /** When an app was last let go at the pause before opening (#98); in memory only. */
    val mindfulAt: Instant? = null,
    /** How many notifications have a dot, if they were chosen to count (#24); null otherwise. */
    val notifications: Int? = null,
)

/**
 * The one state the calm world is drawn from (#101): the sky reads it, and so does the pet (#94), so the two never
 * disagree. Worked out anew at each read; nothing of it is stored.
 */
data class WorldState(
    /** How busy the last half hour was: 0 clear, 1 a few clouds, 2 cloudy, 3 overcast. */
    val clouds: Int = 0,
    /** A daily limit is near: a storm cloud hints at it. */
    val storm: Boolean = false,
    /** The last three hours were calm: at night the stars come out. */
    val starry: Boolean = false,
    /** The pet's mood from the same state (#94); null without the usage, so it can follow its own rules. */
    val mood: WorldMood? = null,
    /**
     * How dizzy a pet that may be dizzy is (#94): 0 not at all, 1 a little, 2 dizzy, 3 very. It follows the time in
     * apps in the last half hour, from where it was chosen to start, so it gets better bit by bit by itself once the
     * phone is put down.
     */
    val dizziness: Int = 0,
)

/** The pet's mood from the world (#94, #101): the busier the phone, the livelier the pet. Never sad, never punished. */
enum class WorldMood { Sleeping, Resting, Lively }

/**
 * How the day turns into the calm world (#101). The world mirrors the phone and is never sad: a busy phone makes a
 * busy sky, a calm one a quiet sky. No points, no streaks, nothing to lose; floors are never added up.
 */
object CalmWorld {
    /** The clouds follow this last half hour, so the sky clears within it once the phone is put down. */
    val RECENT: Duration = Duration.ofMinutes(30)

    /** An evening is calm with less than [CALM_EVENING] in apps in these last three hours. */
    val EVENING: Duration = Duration.ofHours(3)
    val CALM_EVENING: Duration = Duration.ofMinutes(20)

    /** Letting an app go at the pause before opening clears the sky a little for this long. */
    val MINDFUL: Duration = Duration.ofMinutes(15)

    /** How often home reads the usage again while it stays visible. */
    val REFRESH: Duration = Duration.ofMinutes(5)

    /** In apps in the last half hour: from 5 minutes a few clouds, from 12 cloudy, from 20 overcast. */
    private val FEW: Duration = Duration.ofMinutes(5)
    private val CLOUDY: Duration = Duration.ofMinutes(12)
    private val OVERCAST: Duration = Duration.ofMinutes(20)

    /**
     * In apps for this long, with hardly a break: a little dizzy, unless chosen otherwise (#94). It looks back half as
     * long again as that, at least the clouds' half hour; dizzy and very dizzy follow a third and two thirds of the
     * way from there to the whole of it. From 20 minutes that is 23:20 and 26:40 of the last 30, from an hour 70 and
     * 80 minutes of the last 90.
     */
    val DIZZY_AFTER: Duration = Duration.ofMinutes(PetSettings.DEFAULT_DIZZY_AFTER.toLong())

    /** The levels after the first: the rest of the time looked back at in this many parts, the last very dizzy. */
    private const val DIZZY_PARTS = 3L

    /** Unlocks in the last half hour: from 4 at least a few clouds, from 8 at least cloudy. */
    private const val SOME_UNLOCKS = 4
    private const val MANY_UNLOCKS = 8

    /** Notifications with a dot: from 5 at least a few clouds, from 10 at least cloudy. */
    private const val SOME_NOTIFICATIONS = 5
    private const val MANY_NOTIFICATIONS = 10

    /** Where a read starts: local midnight or three hours ago, whichever is earlier, so an evening spans midnight. */
    fun queryFrom(
        now: Instant,
        zone: ZoneId,
    ): Instant = minOf(startOfDay(now, zone), now.minus(EVENING))

    /**
     * The world at [now] from [signals]; past the daily [goal] one light cloud stays until midnight in [zone]. Without
     * the usage nothing reacts, not even to a limit, which needs the same access. The clouds are the most of: the last
     * half hour's time in apps (under 5 minutes clear, under 12 a few clouds, under 20 cloudy, else overcast), the
     * unlocks in it (4 and 8), the goal (1) and the counted notifications (5 and 10). A focus keeps them at a few
     * clouds at most, and an app let go at the pause in the last 15 minutes clears one level. A storm hints at a limit
     * that is near; once it is reached the storm passes, so nothing lingers all day. The night is starry after less
     * than 20 minutes in apps in the last three hours. The pet sleeps under a clear sky, rests under a few clouds and
     * is lively when it is busier or a storm is near. Where it may be dizzy, it is a little from [dizzyAfter] in apps
     * (10 minutes to an hour) in the time looked back at, half as long again and at least the half hour, dizzy a
     * third of the way from there to the whole of it and very from two thirds (from 20 minutes: 23:20 and 26:40 of the
     * last 30); never during a focus, and an app let go at the pause in the last 15 minutes makes it a level less.
     */
    fun state(
        signals: WorldSignals,
        goal: Duration,
        now: Instant,
        zone: ZoneId,
        dizzyAfter: Duration = DIZZY_AFTER,
    ): WorldState {
        val use = signals.use ?: return WorldState()
        val recent = use.inApps(now.minus(RECENT), now)
        val busy =
            when {
                recent < FEW -> 0
                recent < CLOUDY -> 1
                recent < OVERCAST -> 2
                else -> 3
            }
        val unlocks = use.unlocksBetween(now.minus(RECENT), now)
        val pickedUp =
            when {
                unlocks >= MANY_UNLOCKS -> 2
                unlocks >= SOME_UNLOCKS -> 1
                else -> 0
            }
        val pastGoal = if (use.inApps(startOfDay(now, zone), now) >= goal) 1 else 0
        val notified =
            when {
                signals.notifications == null -> 0
                signals.notifications >= MANY_NOTIFICATIONS -> 2
                signals.notifications >= SOME_NOTIFICATIONS -> 1
                else -> 0
            }
        var clouds = maxOf(busy, pickedUp, pastGoal, notified)
        // Each level a third further into what is left of the time looked back at.
        val little =
            dizzyAfter.coerceIn(
                Duration.ofMinutes(PetSettings.MIN_DIZZY_AFTER.toLong()),
                Duration.ofMinutes(PetSettings.MAX_DIZZY_AFTER.toLong()),
            )
        val back = maxOf(RECENT, little.multipliedBy(DIZZY_PARTS).dividedBy(2))
        val busyFor = use.inApps(now.minus(back), now)
        val further = back.minus(little).dividedBy(DIZZY_PARTS)
        var dizziness =
            when {
                busyFor < little -> 0
                busyFor < little.plus(further) -> 1
                busyFor < little.plus(further.multipliedBy(2)) -> 2
                else -> 3
            }
        if (signals.focus) {
            clouds = minOf(clouds, 1)
            dizziness = 0
        }
        val mindful = signals.mindfulAt
        if (mindful != null && !mindful.isAfter(now) && !mindful.isBefore(now.minus(MINDFUL))) {
            clouds = maxOf(0, clouds - 1)
            dizziness = maxOf(0, dizziness - 1)
        }
        val storm = signals.limitNear
        return WorldState(
            clouds = clouds,
            storm = storm,
            starry = use.inApps(now.minus(EVENING), now) < CALM_EVENING,
            mood =
                when {
                    storm || clouds >= 2 -> WorldMood.Lively
                    clouds == 1 -> WorldMood.Resting
                    else -> WorldMood.Sleeping
                },
            dizziness = dizziness,
        )
    }
}

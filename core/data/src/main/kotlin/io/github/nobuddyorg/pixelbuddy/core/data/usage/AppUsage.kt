package io.github.nobuddyorg.pixelbuddy.core.data.usage

import android.content.Intent
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TimeLimitSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * How long apps were used today, through Android's opt-in usage access (#97). Read on demand, only while home or the
 * time limits page is visible; nothing is stored.
 */
interface AppUsage {
    /** Whether the user allowed PixelBuddy the usage access in Android's settings. */
    fun hasAccess(): Boolean

    /**
     * How long each of [packages] was in the foreground today: from the local midnight of [now] in [zone] until
     * [now]. Packages not used today are missing. Null without the access, or while the phone is still locked after a
     * restart (Android hands out no usage then).
     */
    suspend fun usageToday(
        packages: Set<String>,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Map<String, Duration>?

    /**
     * When apps other than PixelBuddy were at the front and when the phone was unlocked, from [from] until [now], for
     * the calm world (#101). Null without the access, or while the phone is still locked after a restart (Android
     * hands out no usage then).
     */
    suspend fun phoneUse(
        from: Instant,
        now: Instant = Instant.now(),
    ): PhoneUse?

    /** Android's usage access page for PixelBuddy; some phones only have the list of all apps. */
    fun settingsIntent(): Intent
}

/** One of Android's usage events, as far as the time in the foreground needs it. */
data class UsageEvent(
    /** When it happened, in milliseconds since the epoch. */
    val time: Long,
    val packageName: String,
    /** The app's screen (activity) it is about; an app is in the foreground while one of them is. */
    val className: String?,
    val kind: Kind,
) {
    enum class Kind {
        /** A screen of the app came to the front. */
        Resumed,

        /** One left the front, paused or stopped. */
        Paused,

        /** The phone was shut down: whatever was open is closed now. */
        Shutdown,

        /** The phone started: an app still open before was cut off without its pause, so its end is unknown. */
        Startup,

        /** The screen went off (#101): whatever was open is closed now. */
        ScreenOff,

        /** The phone was unlocked (#101). */
        Unlocked,
    }
}

/** Start of the local day that [now] is in. Where a clock change skips midnight, the day starts at its first hour. */
fun startOfDay(
    now: Instant,
    zone: ZoneId,
): Instant =
    now
        .atZone(zone)
        .toLocalDate()
        .atStartOfDay(zone)
        .toInstant()

/** How long until the next local day starts after [now], at least a second; 23 or 25 hours on clock change days. */
fun untilNextDay(
    now: Instant,
    zone: ZoneId,
): Duration {
    val next =
        now
            .atZone(zone)
            .toLocalDate()
            .plusDays(1)
            .atStartOfDay(zone)
            .toInstant()
    return Duration.between(now, next).coerceAtLeast(Duration.ofSeconds(1))
}

/**
 * How long each of [packages] was in the foreground between [from] and [to], from Android's usage [events] in their
 * order. An app counts while at least one of its screens is at the front, two at once count once. An app whose first
 * event is a pause was already open at [from]; one still open at the end counts until [to]. A shutdown ends every open
 * app there; after a startup, an app still open from before counts no further, as the phone may have been off for
 * hours. Every interval is brought into [from] to [to], so a clock set back never gives negative time. Apps without
 * time are missing.
 */
fun foregroundTime(
    events: Sequence<UsageEvent>,
    packages: Set<String>,
    from: Instant,
    to: Instant,
): Map<String, Duration> {
    val start = from.toEpochMilli()
    val end = to.toEpochMilli()
    if (end <= start) return emptyMap()
    val sessions = HashMap<String, Session>()
    val total = HashMap<String, Long>()
    // An app whose first event is a pause was open since then: the start, or the phone's last restart.
    var openSince = start

    fun count(
        packageName: String,
        begin: Long,
        until: Long,
    ) {
        val millis = until.coerceIn(start, end) - begin.coerceIn(start, end)
        if (millis > 0) total[packageName] = (total[packageName] ?: 0) + millis
    }
    events.forEach { event ->
        when (event.kind) {
            UsageEvent.Kind.Shutdown, UsageEvent.Kind.Startup -> {
                sessions.forEach { (packageName, session) ->
                    val since = session.since
                    if (since != null && event.kind == UsageEvent.Kind.Shutdown) count(packageName, since, event.time)
                    session.close()
                }
                openSince = event.time
            }

            // Only the calm world (#101) asks for these; with the screen off the apps at the front pause anyway.
            UsageEvent.Kind.ScreenOff, UsageEvent.Kind.Unlocked -> {}

            UsageEvent.Kind.Resumed -> {
                if (event.packageName in packages) {
                    val session = sessions.getOrPut(event.packageName) { Session() }
                    if (session.screens.isEmpty()) session.since = event.time
                    session.screens += event.className
                }
            }

            UsageEvent.Kind.Paused -> {
                if (event.packageName in packages) {
                    val session = sessions.getOrPut(event.packageName) { Session(since = openSince, opened = false) }
                    // Open before the first event: this screen was at the front all along.
                    if (!session.opened) session.screens += event.className
                    session.opened = true
                    if (session.screens.remove(event.className) && session.screens.isEmpty()) {
                        session.since?.let { count(event.packageName, it, event.time) }
                        session.since = null
                    }
                }
            }
        }
    }
    sessions.forEach { (packageName, session) -> session.since?.let { count(packageName, it, end) } }
    return total.mapValues { Duration.ofMillis(it.value) }
}

/** One app while [foregroundTime] or [PhoneUse.of] go through the events: its [screens] at the front, since when. */
internal class Session(
    var since: Long? = null,
    /** False until its first event is seen, which may be a pause of a screen opened before. */
    var opened: Boolean = true,
) {
    val screens = HashSet<String?>()

    fun close() {
        screens.clear()
        since = null
        opened = true
    }
}

/** Where an app stands against its daily limit (#97): [used] of [limit] today. */
data class LimitState(
    val used: Duration,
    val limit: Duration,
) {
    /** Share of the limit still left: 1 (all of it) to 0 (used up). */
    val left: Float
        get() {
            if (limit <= Duration.ZERO) return 0f
            return (1 - used.toMillis().toDouble() / limit.toMillis()).coerceIn(0.0, 1.0).toFloat()
        }

    /** The time is up: the icon is greyed out and, if so chosen, opening it asks first. */
    val reached: Boolean get() = used >= limit

    /** Home marks the icon only from half the limit on, so most of the day it looks as always. */
    val shown: Boolean get() = used.multipliedBy(2) >= limit

    /** The last quarter: the bar turns red. */
    val low: Boolean get() = used.multipliedBy(4) >= limit.multipliedBy(3)

    /** What is left of the limit today, never less than nothing. */
    val remaining: Duration get() = (limit - used).coerceAtLeast(Duration.ZERO)
}

/**
 * The [LimitState] of every app with a limit, from today's [usage] by package (an app not used today has used
 * nothing); empty while time limits are off. An app listed twice in a damaged file keeps its first limit.
 */
fun TimeLimitSettings.states(usage: Map<String, Duration>): Map<AppKey, LimitState> {
    if (!enabled) return emptyMap()
    return limits.distinctBy { it.app }.associate { limit ->
        limit.app to LimitState(usage[limit.app.packageName] ?: Duration.ZERO, limit.limit)
    }
}

/**
 * Emits at once, again at every following local midnight and whenever [changes] emits (the time or the time zone was
 * set); a change starts the wait anew, so a new time zone gets its own midnight. Cold: it only waits while collected,
 * so nothing runs while home isn't visible.
 */
fun todayTicks(
    changes: Flow<Unit>,
    now: () -> Instant = Instant::now,
    zone: () -> ZoneId = ZoneId::systemDefault,
): Flow<Unit> =
    channelFlow {
        changes.onStart { emit(Unit) }.collectLatest {
            while (true) {
                send(Unit)
                delay(untilNextDay(now(), zone()).toMillis())
            }
        }
    }

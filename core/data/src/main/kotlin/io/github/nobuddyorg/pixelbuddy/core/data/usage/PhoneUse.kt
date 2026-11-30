package io.github.nobuddyorg.pixelbuddy.core.data.usage

import java.time.Duration
import java.time.Instant

/** A stretch of time in which some app other than PixelBuddy was at the front (#101). */
data class UseSpan(
    val start: Instant,
    val end: Instant,
)

/**
 * How the phone was used from [from] until [to], for the calm world (#101): the [spans] in which any app other than
 * PixelBuddy was at the front, merged, so two apps side by side count once, and when it was unlocked. Worked out from
 * Android's usage events at each read and kept in memory only; app names don't stay in it.
 */
data class PhoneUse(
    val from: Instant,
    val to: Instant,
    val spans: List<UseSpan> = emptyList(),
    val unlocks: List<Instant> = emptyList(),
) {
    /** The time in apps from [start] until [end]; outside [from] to [to] there is none. */
    fun inApps(
        start: Instant,
        end: Instant = to,
    ): Duration =
        spans.fold(Duration.ZERO) { sum, span ->
            val begin = maxOf(span.start, start)
            val until = minOf(span.end, end)
            if (until.isAfter(begin)) sum + Duration.between(begin, until) else sum
        }

    /** How often the phone was unlocked from [start] until [end]. */
    fun unlocksBetween(
        start: Instant,
        end: Instant = to,
    ): Int = unlocks.count { !it.isBefore(start) && !it.isAfter(end) }

    companion object {
        /**
         * The [PhoneUse] from Android's usage [events] in their order. An app is in use while one of its screens is at
         * the front; packages in [ignore] (PixelBuddy itself) never count, so looking at the pixel world doesn't cloud
         * it. The screen going off ends every app at that time, and an app that pauses later without having been seen
         * counts nothing: it can't have been in use meanwhile. Like [foregroundTime], an app whose first event is a
         * pause was open since [from] or the last restart, a shutdown ends every app and after a startup an app still
         * open from before counts no further. Every stretch is brought into [from] to [to], so a clock set back never
         * gives negative time.
         */
        fun of(
            events: Sequence<UsageEvent>,
            ignore: Set<String>,
            from: Instant,
            to: Instant,
        ): PhoneUse {
            val start = from.toEpochMilli()
            val end = to.toEpochMilli()
            if (end <= start) return PhoneUse(from, to)
            val sessions = HashMap<String, Session>()
            val stretches = ArrayList<LongArray>()
            val unlocks = ArrayList<Instant>()
            // Since when an app whose first event is a pause was open: the start or the last restart; after the screen
            // went off, not at all.
            var openSince: Long? = start

            fun count(
                begin: Long,
                until: Long,
            ) {
                val first = begin.coerceIn(start, end)
                val last = until.coerceIn(start, end)
                if (last > first) stretches += longArrayOf(first, last)
            }
            events.forEach { event ->
                when (event.kind) {
                    UsageEvent.Kind.Shutdown, UsageEvent.Kind.Startup, UsageEvent.Kind.ScreenOff -> {
                        sessions.values.forEach { session ->
                            val since = session.since
                            if (since != null && event.kind != UsageEvent.Kind.Startup) count(since, event.time)
                            session.close()
                        }
                        openSince = if (event.kind == UsageEvent.Kind.ScreenOff) null else event.time
                    }

                    UsageEvent.Kind.Unlocked -> {
                        if (event.time in start..end) unlocks += Instant.ofEpochMilli(event.time)
                    }

                    UsageEvent.Kind.Resumed -> {
                        if (event.packageName !in ignore) {
                            val session = sessions.getOrPut(event.packageName) { Session() }
                            if (session.screens.isEmpty()) session.since = event.time
                            session.screens += event.className
                        }
                    }

                    UsageEvent.Kind.Paused -> {
                        if (event.packageName !in ignore) {
                            val session =
                                sessions.getOrPut(event.packageName) { Session(since = openSince, opened = false) }
                            // Open before the first event: this screen was at the front all along.
                            if (!session.opened) session.screens += event.className
                            session.opened = true
                            if (session.screens.remove(event.className) && session.screens.isEmpty()) {
                                session.since?.let { count(it, event.time) }
                                session.since = null
                            }
                        }
                    }
                }
            }
            sessions.values.forEach { session -> session.since?.let { count(it, end) } }
            return PhoneUse(from, to, merged(stretches), unlocks.sorted())
        }

        /** The [stretches] as spans, overlapping and touching ones merged into one. */
        private fun merged(stretches: List<LongArray>): List<UseSpan> {
            val spans = ArrayList<UseSpan>()
            var current: LongArray? = null
            stretches.sortedBy { it[0] }.forEach { stretch ->
                val open = current
                if (open != null && stretch[0] <= open[1]) {
                    open[1] = maxOf(open[1], stretch[1])
                } else {
                    open?.let { spans += UseSpan(Instant.ofEpochMilli(it[0]), Instant.ofEpochMilli(it[1])) }
                    current = stretch.copyOf()
                }
            }
            current?.let { spans += UseSpan(Instant.ofEpochMilli(it[0]), Instant.ofEpochMilli(it[1])) }
            return spans
        }
    }
}

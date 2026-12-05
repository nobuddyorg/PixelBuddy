package io.github.nobuddyorg.pixelbuddy.core.data.world

import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.data.usage.UseSpan
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** How the day turns into the calm world (#101): the rules, each with its numbers. */
class CalmWorldTest {
    private val utc: ZoneId = ZoneOffset.UTC

    /** 15:00 in UTC: midnight is far, the last three hours are all of today. */
    private val now = Instant.parse("2026-11-30T15:00:00Z")
    private val goal = WorldSettings().goal

    private fun ago(duration: Duration): Instant = now.minus(duration)

    private fun minutes(minutes: Long): Duration = Duration.ofMinutes(minutes)

    private fun seconds(seconds: Long): Duration = Duration.ofSeconds(seconds)

    /** Use read from midnight until [now]: in apps for each of [spans] (how long ago it began and how long it took). */
    private fun use(
        vararg spans: Pair<Duration, Duration>,
        unlocks: List<Duration> = emptyList(),
    ) = PhoneUse(
        from = CalmWorld.queryFrom(now, utc),
        to = now,
        spans = spans.map { (ago, length) -> UseSpan(ago(ago), ago(ago).plus(length)) }.sortedBy { it.start },
        unlocks = unlocks.map(::ago).sorted(),
    )

    /** In apps for [length] up to now. */
    private fun lately(length: Duration) = use(length to length)

    private fun state(
        use: PhoneUse?,
        focus: Boolean = false,
        limitNear: Boolean = false,
        mindfulAt: Instant? = null,
        notifications: Int? = null,
        goal: Duration = this.goal,
        now: Instant = this.now,
        dizzyAfter: Duration = CalmWorld.DIZZY_AFTER,
    ) = CalmWorld.state(WorldSignals(use, focus, limitNear, mindfulAt, notifications), goal, now, utc, dizzyAfter)

    @Test
    fun `without the usage nothing reacts and the pet keeps its own mood`() {
        assertEquals(WorldState(), state(null, focus = true, limitNear = true, notifications = 20))
        assertNull(state(null).mood)
        assertEquals(0, state(null).clouds)
        assertFalse(state(null).storm)
    }

    @Test
    fun `the clouds follow the last half hour`() {
        val levels =
            listOf(
                Duration.ZERO to 0,
                minutes(5).minus(seconds(1)) to 0,
                minutes(5) to 1,
                minutes(12).minus(seconds(1)) to 1,
                minutes(12) to 2,
                minutes(20).minus(seconds(1)) to 2,
                minutes(20) to 3,
                minutes(30) to 3,
            )
        levels.forEach { (used, clouds) -> assertEquals(clouds, state(lately(used)).clouds, "$used in apps") }
    }

    @Test
    fun `use before the last half hour doesn't cloud the sky - it clears once the phone is put down`() {
        // 40 minutes in apps that ended 31 minutes ago.
        assertEquals(0, state(use(minutes(71) to minutes(40))).clouds)
        // Ended 20 minutes ago: 10 of them are still in the half hour.
        assertEquals(1, state(use(minutes(60) to minutes(40))).clouds)
    }

    @Test
    fun `many unlocks bring clouds, and floors never add up`() {
        fun unlocked(count: Int) = List(count) { minutes(it.toLong() + 1) }
        assertEquals(0, state(use(unlocks = unlocked(3))).clouds)
        assertEquals(1, state(use(unlocks = unlocked(4))).clouds)
        assertEquals(2, state(use(unlocks = unlocked(8))).clouds)
        // Unlocks before the half hour don't count.
        assertEquals(0, state(use(unlocks = List(8) { minutes(31L + it) })).clouds)
        // A few clouds from the time in apps and a few from the unlocks are still a few.
        assertEquals(1, state(use(minutes(6) to minutes(6), unlocks = unlocked(4))).clouds)
    }

    @Test
    fun `past the daily goal one light cloud stays, no more`() {
        // 2 h 1 min today, the last half hour calm.
        val busyDay = use(minutes(6 * 60) to minutes(121))
        assertEquals(1, state(busyDay).clouds)
        assertEquals(0, state(use(minutes(6 * 60) to minutes(119))).clouds)
        // A shorter goal is reached sooner; a busy half hour stays busy.
        assertEquals(1, state(use(minutes(6 * 60) to minutes(30)), goal = minutes(30)).clouds)
        assertEquals(3, state(use(minutes(6 * 60) to minutes(121), minutes(25) to minutes(25))).clouds)
    }

    @Test
    fun `counted notifications bring clouds, only when they are counted`() {
        val calm = lately(Duration.ZERO)
        assertEquals(0, state(calm, notifications = null).clouds)
        assertEquals(0, state(calm, notifications = 4).clouds)
        assertEquals(1, state(calm, notifications = 5).clouds)
        assertEquals(2, state(calm, notifications = 10).clouds)
    }

    @Test
    fun `focus keeps the sky calm`() {
        assertEquals(1, state(lately(minutes(25)), focus = true).clouds)
        assertEquals(0, state(lately(Duration.ZERO), focus = true).clouds)
    }

    @Test
    fun `an app let go at the pause clears one level for 15 minutes`() {
        val busy = lately(minutes(25))
        assertEquals(2, state(busy, mindfulAt = ago(minutes(15).minus(seconds(1)))).clouds)
        assertEquals(2, state(busy, mindfulAt = now).clouds)
        assertEquals(3, state(busy, mindfulAt = ago(minutes(15).plus(seconds(1)))).clouds)
        // Never below clear, and not from a moment yet to come (a clock set back).
        assertEquals(0, state(lately(Duration.ZERO), mindfulAt = now).clouds)
        assertEquals(3, state(busy, mindfulAt = now.plusSeconds(60)).clouds)
        // Together with focus: a few clouds at most, then one level less.
        assertEquals(0, state(busy, focus = true, mindfulAt = now).clouds)
    }

    @Test
    fun `a limit that is near brings a storm`() {
        assertTrue(state(lately(Duration.ZERO), limitNear = true).storm)
        assertFalse(state(lately(Duration.ZERO)).storm)
    }

    @Test
    fun `a calm evening is starry`() {
        assertTrue(state(use(minutes(100) to minutes(19))).starry)
        assertFalse(state(use(minutes(100) to minutes(20))).starry)
        // Use before the three hours doesn't count.
        assertTrue(state(use(minutes(5 * 60) to minutes(60))).starry)
    }

    @Test
    fun `the pet's mood comes from the same state`() {
        assertEquals(WorldMood.Sleeping, state(lately(Duration.ZERO)).mood)
        assertEquals(WorldMood.Resting, state(lately(minutes(6))).mood)
        assertEquals(WorldMood.Lively, state(lately(minutes(13))).mood)
        assertEquals(WorldMood.Lively, state(lately(minutes(25))).mood)
        assertEquals(WorldMood.Lively, state(lately(Duration.ZERO), limitNear = true).mood)
    }

    @Test
    fun `a read starts at midnight or three hours ago, whichever is earlier`() {
        assertEquals(
            Instant.parse("2026-11-29T22:30:00Z"),
            CalmWorld.queryFrom(Instant.parse("2026-11-30T01:30:00Z"), utc),
        )
        assertEquals(Instant.parse("2026-11-30T00:00:00Z"), CalmWorld.queryFrom(now, utc))
        // In Berlin, on the day the clocks go back: midnight was still summer time, 22:00 UTC the day before. At 3:30
        // in the morning that is four and a half hours ago.
        val berlin = ZoneId.of("Europe/Berlin")
        assertEquals(
            Instant.parse("2026-10-24T22:00:00Z"),
            CalmWorld.queryFrom(Instant.parse("2026-10-25T12:00:00Z"), berlin),
        )
        assertEquals(
            Instant.parse("2026-10-24T22:00:00Z"),
            CalmWorld.queryFrom(Instant.parse("2026-10-25T02:30:00Z"), berlin),
        )
        // At 1:30 in the morning, three hours ago was the evening before.
        assertEquals(
            Instant.parse("2026-10-24T20:30:00Z"),
            CalmWorld.queryFrom(Instant.parse("2026-10-24T23:30:00Z"), berlin),
        )
    }

    @Test
    fun `dizziness grows with the last half hour in apps and goes down bit by bit as it calms`() {
        // From 20 minutes, then a third and two thirds of the way to the whole half hour: 23:20 and 26:40.
        assertEquals(0, state(lately(minutes(19))).dizziness)
        assertEquals(1, state(lately(minutes(20))).dizziness)
        assertEquals(1, state(lately(minutes(23))).dizziness)
        assertEquals(2, state(lately(minutes(24))).dizziness)
        assertEquals(2, state(lately(minutes(26))).dizziness)
        assertEquals(3, state(lately(minutes(27))).dizziness)
        assertEquals(3, state(lately(minutes(30))).dizziness)
        // 28 minutes in apps, put down 3, 6 and 9 minutes ago: 27, 24 and 21 of them in the last half hour.
        assertEquals(3, state(use(minutes(31) to minutes(28))).dizziness)
        assertEquals(2, state(use(minutes(34) to minutes(28))).dizziness)
        assertEquals(1, state(use(minutes(37) to minutes(28))).dizziness)
        assertEquals(0, state(use(minutes(40) to minutes(28))).dizziness)
    }

    @Test
    fun `it gets dizzy sooner or later as chosen, looking back half as long again, at least the half hour`() {
        fun levels(after: Long) = (0L..100L).map { state(lately(minutes(it)), dizzyAfter = minutes(after)).dizziness }

        // Up to 20 minutes within the half hour. From 10: 16:40 and 23:20. From 15: 20 and 25.
        assertEquals(listOf(10, 17, 24), (1..3).map { levels(10).indexOf(it) })
        assertEquals(listOf(15, 20, 25), (1..3).map { levels(15).indexOf(it) })
        // Later it looks back further. From 25: 29:10 and 33:20 of 37:30. From 45: 52:30 and 60 of 67:30.
        assertEquals(listOf(25, 30, 34), (1..3).map { levels(25).indexOf(it) })
        assertEquals(listOf(30, 35, 40), (1..3).map { levels(30).indexOf(it) })
        assertEquals(listOf(45, 53, 60), (1..3).map { levels(45).indexOf(it) })
        assertEquals(listOf(60, 70, 80), (1..3).map { levels(60).indexOf(it) })
        // Never less dizzy for more time in apps, and never more than very.
        listOf(10L, 15L, 20L, 25L, 30L, 45L, 60L).forEach { after ->
            assertEquals(levels(after).sorted(), levels(after))
            assertEquals(3, levels(after).last())
        }
        // One out of range counts as the nearest that can be: ten minutes and an hour.
        assertEquals(levels(60), levels(300))
        assertEquals(levels(10), levels(-5))
    }

    @Test
    fun `chosen later it gets better as slowly, bit by bit, once the phone is put down`() {
        // 85 minutes in apps, dizzy from an hour: of the last 90 it has 85, 75, 65 and 55 as the minutes pass.
        fun after(rest: Long) = state(use(minutes(85 + rest) to minutes(85)), dizzyAfter = minutes(60)).dizziness

        assertEquals(listOf(3, 2, 1, 0), listOf(5L, 15L, 25L, 35L).map(::after))
        // An hour of on and off over two hours is no hour with hardly a break; its last 20 minutes still count.
        val onAndOff = use(minutes(120) to minutes(20), minutes(80) to minutes(20), minutes(30) to minutes(20))
        assertEquals(0, state(onAndOff, dizzyAfter = minutes(60)).dizziness)
        assertEquals(1, state(onAndOff, dizzyAfter = minutes(20)).dizziness)
    }

    @Test
    fun `only time in apps makes it dizzy - a focus stops it, an app let go makes it a level less`() {
        assertEquals(0, state(use(unlocks = List(20) { seconds(it * 60L) }), notifications = 30).dizziness)
        assertEquals(0, state(lately(minutes(28)), focus = true).dizziness)
        assertEquals(2, state(lately(minutes(28)), mindfulAt = ago(minutes(5))).dizziness)
        assertEquals(0, state(null).dizziness)
    }
}

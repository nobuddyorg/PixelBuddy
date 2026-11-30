package io.github.nobuddyorg.pixelbuddy.core.data.apps

import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** The most used apps' ranking: launches that halve every week (frecency). */
class LaunchCountsTest {
    private val maps = key("maps")
    private val signal = key("signal")
    private val spotify = key("spotify")

    private fun key(name: String) = AppKey("pkg.$name", "pkg.$name.Main", 0)

    private val monday = Instant.parse("2026-11-30T09:00:00Z")

    private fun daysLater(days: Long) = monday.plus(Duration.ofDays(days))

    private fun LaunchCounts.opened(
        app: AppKey,
        at: Instant,
        times: Int,
    ) = (1..times).fold(this) { counts, _ -> counts.opened(app, at) }

    @Test
    fun `nothing counted ranks nothing`() {
        assertEquals(emptyList(), LaunchCounts().ranked(monday))
    }

    @Test
    fun `the app opened most comes first`() {
        val counts =
            LaunchCounts()
                .opened(maps, monday, times = 2)
                .opened(signal, monday, times = 5)
                .opened(spotify, monday, times = 1)

        assertEquals(listOf(signal, maps, spotify), counts.ranked(monday))
    }

    @Test
    fun `every launch adds one, and a score halves every week`() {
        val once = LaunchCounts().opened(maps, monday)
        assertEquals(1.0, once.apps.single().score)
        assertEquals(0.5, once.apps.single().scoreAt(daysLater(7)), 1e-9)
        assertEquals(0.25, once.apps.single().scoreAt(daysLater(14)), 1e-9)

        // Opened again a week later: half of the first launch, plus one. Stored with that time.
        val again = once.opened(maps, daysLater(7)).apps.single()
        assertEquals(1.5, again.score, 1e-9)
        assertEquals(daysLater(7).toEpochMilli(), again.lastMillis)
    }

    @Test
    fun `an app opened a lot weeks ago drops below one opened now and then lately`() {
        val counts =
            LaunchCounts()
                .opened(maps, monday, times = 6)
                .opened(signal, daysLater(20), times = 1)
                .opened(signal, daysLater(21), times = 1)

        // Maps: 6 halved three times is 0.75; Signal: a little under 2.
        assertEquals(listOf(signal, maps), counts.ranked(daysLater(21)))
    }

    @Test
    fun `the order only changes with a launch, not as time goes by`() {
        val counts =
            LaunchCounts()
                .opened(maps, monday, times = 3)
                .opened(signal, daysLater(3), times = 2)
                .opened(spotify, daysLater(5), times = 1)
        val order = counts.ranked(daysLater(5))

        // Maps about 1.8, Signal about 1.6, Spotify 1.
        assertEquals(listOf(maps, signal, spotify), order)
        assertEquals(order, counts.ranked(daysLater(60)))
    }

    @Test
    fun `equal scores go by the last launch`() {
        // Signal twice two weeks ago is worth once a week ago, like Maps; Maps was opened later.
        val tied =
            LaunchCounts(
                listOf(
                    AppLaunches(signal, 2.0, monday.minus(Duration.ofDays(14)).toEpochMilli()),
                    AppLaunches(maps, 1.0, monday.minus(Duration.ofDays(7)).toEpochMilli()),
                ),
            )

        assertEquals(tied.apps[0].scoreAt(monday), tied.apps[1].scoreAt(monday))
        assertEquals(listOf(maps, signal), tied.ranked(monday))
    }

    @Test
    fun `a clock set back doesn't make a score grow`() {
        val once = LaunchCounts().opened(maps, daysLater(3)).apps.single()

        assertEquals(1.0, once.scoreAt(monday))
    }

    @Test
    fun `at most 50 apps are kept, the lowest scores go but never the app just opened`() {
        val many = (0 until LaunchCounts.MAX_APPS).map { key("app$it") }
        // Each app as often as its number, plus one: app0 has the lowest score.
        val full = many.foldIndexed(LaunchCounts()) { i, counts, app -> counts.opened(app, monday, times = i + 1) }
        assertEquals(LaunchCounts.MAX_APPS, full.apps.size)

        val withNew = full.opened(maps, monday)

        assertEquals(LaunchCounts.MAX_APPS, withNew.apps.size)
        // Maps scores 1 like app0 did, but it was just opened: app0 goes.
        assertEquals(setOf(maps) + many.drop(1), withNew.apps.map { it.app }.toSet())
        // Opening one that is kept again drops nothing.
        assertEquals(
            withNew.apps.map { it.app }.toSet(),
            withNew
                .opened(maps, monday)
                .apps
                .map { it.app }
                .toSet(),
        )
    }

    @Test
    fun `uninstalled apps are forgotten, nothing else changes`() {
        val counts = LaunchCounts().opened(maps, monday).opened(signal, monday, times = 2)

        assertEquals(listOf(signal), counts.without(setOf(maps, spotify)).ranked(monday))
        assertSame(counts, counts.without(setOf(spotify)))
    }
}

package io.github.nobuddyorg.pixelbuddy.core.data.world

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The week in skies (#199): a small sky per day, from what home read, kept for a week only. */
@RunWith(AndroidJUnit4::class)
class SkyWeekTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file: File by lazy { File(folder.root, SkyWeek.FILE_NAME) }
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 12, 2)

    private fun at(
        date: LocalDate,
        hour: Int,
        minute: Int = 0,
    ) = LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(zone).toInstant()

    private fun SkyDays.reads(
        date: LocalDate,
        vararg clouds: Int,
        hour: Int = 10,
    ): SkyDays = clouds.fold(this) { days, level -> days.read(WorldState(clouds = level), at(date, hour), zone) }

    private fun TestScope.open(job: Job): SkyWeek = SkyWeek.create(file, StandardTestDispatcher(testScheduler) + job)

    @Test
    fun `a day's sky is the cloud level most of its reads found`() {
        val days = SkyDays().reads(today, 0, 2, 2, 3, 2, 0)

        assertEquals(DaySky(today, clouds = 2, starry = false), days.week(today).last().sky)
    }

    @Test
    fun `a tie goes to the calmer sky`() {
        val days = SkyDays().reads(today, 3, 1, 3, 1)

        assertEquals(
            1,
            days
                .week(today)
                .last()
                .sky
                ?.clouds,
        )
    }

    @Test
    fun `the last read of the evening says whether it was starry`() {
        val day = today.minusDays(1)
        // A starry read in the afternoon doesn't count: the evening hadn't been yet.
        var days = SkyDays().read(WorldState(starry = true), at(day, 17, 59), zone)
        assertFalse(days.week(today)[5].sky!!.starry)

        days = days.read(WorldState(starry = false), at(day, 18, 0), zone)
        days = days.read(WorldState(starry = true), at(day, 22, 30), zone)
        assertTrue(days.week(today)[5].sky!!.starry)

        // A busy end of the evening takes the stars away again.
        days = days.read(WorldState(clouds = 2, starry = false), at(day, 23, 40), zone)
        assertFalse(days.week(today)[5].sky!!.starry)
    }

    @Test
    fun `the week is seven days up to today, and a day without reads has no sky`() {
        val days = SkyDays().reads(today.minusDays(6), 1).reads(today.minusDays(2), 3).reads(today, 0)

        val week = days.week(today)

        assertEquals((6 downTo 0).map { today.minusDays(it.toLong()) }, week.map { it.date })
        assertEquals(listOf(1, null, null, null, 3, null, 0), week.map { it.sky?.clouds })
    }

    @Test
    fun `only the seven latest days are kept`() {
        val days = (10 downTo 0).fold(SkyDays()) { all, back -> all.reads(today.minusDays(back.toLong()), 1) }

        assertEquals(SkyDays.DAYS, days.days.size)
        assertEquals(today.minusDays(6).toString(), days.days.first().date)
        assertEquals(today.toString(), days.days.last().date)
    }

    @Test
    fun `a read after more than a week away keeps only today (#243)`() {
        val before = (6 downTo 0).fold(SkyDays()) { all, back -> all.reads(today.minusDays(10 + back.toLong()), 1) }

        val days = before.reads(today, 2)

        assertEquals(listOf(today.toString()), days.days.map { it.date })
    }

    @Test
    fun `days read while the clock was ahead don't push out today's (#243)`() {
        val ahead = (1..7).fold(SkyDays()) { all, forward -> all.reads(today.plusDays(forward.toLong()), 3) }

        val days = ahead.reads(today.minusDays(1), 1).reads(today, 2)

        assertEquals(listOf(today.minusDays(1).toString(), today.toString()), days.days.map { it.date })
        assertEquals(2, days.week(today)[6].sky?.clouds)
    }

    @Test
    fun `a level out of range counts as the nearest one`() {
        // Read in the order of the days: a read of an earlier day drops the later ones as read ahead of time (#243).
        val days = SkyDays().reads(today.minusDays(1), -2).reads(today, 7)

        assertEquals(3, days.week(today)[6].sky?.clouds)
        assertEquals(0, days.week(today)[5].sky?.clouds)
    }

    @Test
    fun `a damaged entry shows no sky instead of breaking the week`() {
        val days =
            SkyDays(
                listOf(
                    SkyDayReads("not a date", listOf(3, 0, 0, 0)),
                    SkyDayReads(today.toString(), listOf(0, 0)),
                    SkyDayReads(today.minusDays(1).toString(), listOf(-5, 2)),
                ),
            )

        assertEquals(listOf(null, null, null, null, null, 1, null), days.week(today).map { it.sky?.clouds })
    }

    @Test
    fun `the days are kept in their own file and read back`() =
        runTest {
            val job = Job()
            val store = open(job)
            assertEquals(SkyDays(), store.days.first())

            store.record(WorldState(clouds = 2), at(today, 9), zone)
            store.record(WorldState(clouds = 0, starry = true), at(today, 21), zone)
            job.cancel()

            val again = Job()
            val week = open(again).days.first().week(today)
            assertEquals(DaySky(today, clouds = 0, starry = true), week.last().sky)
            // No times in apps, no unlocks: only the day, the reads per level and the stars.
            assertEquals("""{"days":[{"date":"2026-12-02","reads":[1,0,1,0],"starry":true}]}""", file.readText())
            again.cancel()
        }

    @Test
    fun `an unreadable file starts over empty`() =
        runTest {
            file.writeText("{ not json")
            val job = Job()

            assertEquals(SkyDays(), open(job).days.first())
            job.cancel()
        }

    @Test
    fun `turning it off deletes every day at once`() =
        runTest {
            val job = Job()
            val store = open(job)
            store.record(WorldState(clouds = 1), at(today, 9), zone)

            store.clearWhileOff(flowOf(true)) { today }
            assertEquals(
                1,
                store.days
                    .first()
                    .days.size,
            )
            store.clearWhileOff(flowOf(true, false)) { today }
            assertEquals(SkyDays(), store.days.first())
            assertFalse(today.toString() in file.readText())
            job.cancel()
        }

    @Test
    fun `on, the days older than a week go when PixelBuddy starts, without a read (#243)`() =
        runTest {
            val job = Job()
            val store = open(job)
            store.record(WorldState(clouds = 1), at(today.minusDays(9), 9), zone)
            store.record(WorldState(clouds = 2), at(today.minusDays(2), 9), zone)

            store.clearWhileOff(flowOf(true)) { today }

            assertEquals(
                listOf(today.minusDays(2).toString()),
                store.days
                    .first()
                    .days
                    .map { it.date },
            )
            assertFalse(today.minusDays(9).toString() in file.readText())
            job.cancel()
        }

    @Test
    fun `clearing nothing writes nothing`() =
        runTest {
            val job = Job()
            open(job).clear()

            assertFalse(file.exists())
            job.cancel()
        }
}

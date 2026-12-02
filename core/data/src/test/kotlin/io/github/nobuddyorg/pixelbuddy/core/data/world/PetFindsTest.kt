package io.github.nobuddyorg.pixelbuddy.core.data.world

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.sky.MoonPhase
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.data.usage.UseSpan
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The pixel pet's finds (#200): something after a calm night, now and then, kept on a shelf, never taken away. */
@RunWith(AndroidJUnit4::class)
class PetFindsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val zone = ZoneId.of("Europe/Berlin")

    /** A morning that finds something after a calm night, not near a full moon. */
    private val day: LocalDate = mornings(LocalDate.of(2026, 12, 2)).first { !fullMoon(it) }

    /** The mornings from [first] on that find something after a calm night. */
    private fun mornings(first: LocalDate) = generateSequence(first) { it.plusDays(1) }.filter { Finds.findsOn(it) }

    private fun fullMoon(today: LocalDate): Boolean {
        val (start, end) = Finds.nightBefore(today, zone)
        val middle = start.plus(Duration.between(start, end).dividedBy(2))
        return abs(MoonPhase.at(middle) - 0.5) < 1 / 29.5
    }

    private fun at(
        date: LocalDate,
        hour: Int,
        minute: Int = 0,
    ): Instant = date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant()

    /** The night before [today], read from 22:00 until 06:00, with [minutes] in apps around midnight. */
    private fun night(
        today: LocalDate,
        minutes: Long,
    ): PhoneUse {
        val (start, end) = Finds.nightBefore(today, zone)
        val midnight = today.atStartOfDay(zone).toInstant()
        val spans = if (minutes == 0L) emptyList() else listOf(UseSpan(midnight, midnight.plusSeconds(minutes * 60)))
        return PhoneUse(start, end, spans)
    }

    @Test
    fun `a calm night finds something, a busy one nothing, and each morning is looked at once`() {
        val calm = Finds().morning(day, zone, night(day, 19), snows = false)
        assertNotNull(calm.waitingKind)
        assertFalse(calm.waitingKind!!.rare)
        assertEquals(day.toString(), calm.decided)

        val busy = Finds().morning(day, zone, night(day, 20), snows = false)
        assertNull(busy.waiting)
        assertEquals(day.toString(), busy.decided)
        assertFalse(busy.due(day.atTime(9, 0).atZone(zone)))
        assertTrue(busy.due(day.plusDays(1).atTime(6, 0).atZone(zone)))
    }

    @Test
    fun `the night is looked at from six in the morning, and not while a find is waiting`() {
        assertFalse(Finds().due(day.atTime(5, 59).atZone(zone)))
        assertTrue(Finds().due(day.atTime(6, 0).atZone(zone)))
        assertFalse(Finds(waiting = FindKind.Leaf.name).due(day.plusDays(3).atTime(9, 0).atZone(zone)))

        // At most one at a time: a calm night while one waits finds nothing more.
        val waiting = Finds(waiting = FindKind.Leaf.name).morning(day, zone, night(day, 0), snows = false)
        assertEquals(FindKind.Leaf, waiting.waitingKind)
        assertEquals(emptyList(), waiting.found)
    }

    @Test
    fun `without the night's use, or one that doesn't reach back to its start, nothing is found`() {
        assertNull(Finds().morning(day, zone, null, snows = false).waiting)
        val late = PhoneUse(at(day, 1), at(day, 6))
        assertNull(Finds().morning(day, zone, late, snows = false).waiting)
    }

    @Test
    fun `not every calm night finds something`() {
        val days = (0L until 30L).map { LocalDate.of(2026, 12, 1).plusDays(it) }
        val finding = days.count { Finds.findsOn(it) }

        assertTrue(finding in 15..25, "$finding of 30")
        val quiet = days.first { !Finds.findsOn(it) }
        assertNull(Finds().morning(quiet, zone, night(quiet, 0), snows = false).waiting)
    }

    @Test
    fun `common things come one it hasn't found yet first, and any once it has them all`() {
        var finds = Finds()
        val mornings = mornings(day).filter { !fullMoon(it) }
        mornings.take(FindKind.COMMON.size).forEach { morning ->
            finds = finds.morning(morning, zone, night(morning, 0), snows = false).pickedUp()
        }
        assertEquals(FindKind.COMMON.toSet(), finds.shelf.toSet())
        assertEquals(FindKind.COMMON.size, finds.found.size)

        val next = mornings.drop(FindKind.COMMON.size).first()
        val again = finds.morning(next, zone, night(next, 0), snows = false)
        assertTrue(again.waitingKind in FindKind.COMMON)
        // Picked up again, it is on the shelf once: nothing is counted.
        assertEquals(finds.found, again.pickedUp().found)
    }

    @Test
    fun `rare things come after a night of the full moon, or while it snows, once each`() {
        val snow = Finds().morning(day, zone, night(day, 0), snows = true)
        assertEquals(FindKind.SnowCrystal, snow.waitingKind)
        // Once found, it is the common things again, also while it snows.
        val next = mornings(day.plusDays(1)).first { !fullMoon(it) }
        val twice = snow.pickedUp().morning(next, zone, night(next, 0), snows = true)
        assertFalse(assertNotNull(twice.waitingKind).rare)

        // The full moon comes first, then the snow.
        val moon = mornings(LocalDate.of(2026, 12, 1)).first { fullMoon(it) }
        assertEquals(FindKind.MoonStone, Finds().morning(moon, zone, night(moon, 0), snows = true).waitingKind)
        val moonFound = Finds(found = listOf(FindKind.MoonStone.name))
        assertEquals(FindKind.SnowCrystal, moonFound.morning(moon, zone, night(moon, 0), snows = true).waitingKind)
    }

    @Test
    fun `picking up puts it on the shelf, and nothing ever comes off`() {
        val finds = Finds(found = listOf("Leaf"), waiting = "Shell").pickedUp()
        assertEquals(listOf(FindKind.Leaf, FindKind.Shell), finds.shelf)
        assertNull(finds.waiting)
        assertEquals(finds, finds.pickedUp())
        // A busy morning leaves the shelf as it is.
        assertEquals(finds.found, finds.morning(day, zone, night(day, 90), snows = false).found)
    }

    @Test
    fun `kinds of a newer version are kept, and one waiting goes on the shelf`() {
        val newer = Finds(found = listOf("Leaf", "Comet"), waiting = "Rainbow")
        assertEquals(listOf(FindKind.Leaf), newer.shelf)
        assertNull(newer.waitingKind)
        assertTrue(newer.due(day.atTime(7, 0).atZone(zone)))

        val looked = newer.morning(day, zone, night(day, 90), snows = false)
        assertEquals(listOf("Leaf", "Comet", "Rainbow"), looked.found)
        assertNull(looked.waiting)
    }

    private fun TestScope.open(job: Job): PetFinds =
        PetFinds.create(File(folder.root, PetFinds.FILE_NAME), StandardTestDispatcher(testScheduler) + job)

    @Test
    fun `home looks at the night once a morning, keeps the finds in their own file and reads them back`() =
        runTest {
            val job = Job()
            val store = open(job)
            var reads = 0
            val read: suspend (Instant, Instant) -> PhoneUse? = { from, until ->
                reads++
                assertEquals(Finds.nightBefore(day, zone), from to until)
                night(day, 0)
            }

            store.lookAtNight(day.atTime(5, 0).atZone(zone), snows = false, read)
            assertEquals(0, reads)
            store.lookAtNight(day.atTime(7, 0).atZone(zone), snows = false, read)
            store.lookAtNight(day.atTime(8, 0).atZone(zone), snows = false, read)
            assertEquals(1, reads)
            val found = assertNotNull(store.finds.first().waitingKind)

            store.pickUp()
            job.cancel()

            val again = Job()
            val finds = open(again).finds.first()
            assertEquals(listOf(found), finds.shelf)
            // Only the kinds and the last morning: no times in apps, no dates of finds.
            assertEquals(
                """{"found":["${found.name}"],"decided":"$day"}""",
                File(folder.root, PetFinds.FILE_NAME).readText(),
            )
            again.cancel()
        }

    @Test
    fun `an unreadable file starts over empty`() =
        runTest {
            File(folder.root, PetFinds.FILE_NAME).writeText("{ not json")
            val job = Job()

            assertEquals(Finds(), open(job).finds.first())
            job.cancel()
        }
}

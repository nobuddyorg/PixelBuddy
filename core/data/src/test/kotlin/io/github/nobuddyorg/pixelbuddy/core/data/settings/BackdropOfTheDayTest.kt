package io.github.nobuddyorg.pixelbuddy.core.data.settings

import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** World of the day (#329): which world a date shows, which worlds take part, and how it is kept. */
class BackdropOfTheDayTest {
    private val today = LocalDate.of(2026, 12, 14)

    private fun days(
        from: LocalDate,
        count: Long,
    ): List<LocalDate> = (0 until count).map { from.plusDays(it) }

    @Test
    fun `a date always has the same world, also after a restart`() {
        val appearance = Appearance(backdropOfTheDay = true)

        // Pinned: a changed order would change the world of a day in the middle of it after an update.
        assertEquals(Backdrop.MushroomLand, appearance.backdropOn(today))
        assertEquals(Backdrop.NoirCity, appearance.backdropOn(today.plusDays(1)))
        assertEquals(appearance.backdropOn(today), Appearance(backdropOfTheDay = true).backdropOn(today))
    }

    @Test
    fun `each round goes through every world once, and none shows twice in a row`() {
        for (count in 3..Backdrop.worlds.size) {
            val worlds = Backdrop.worlds.take(count)
            // From a round's first day, also before 1970, where the epoch day is negative.
            for (start in listOf(LocalDate.ofEpochDay(-count * 40L), LocalDate.ofEpochDay(0))) {
                val shown = days(start, count * 80L).map { Backdrop.ofTheDay(it, worlds) }
                shown.chunked(count).forEach { round -> assertEquals(worlds.toSet(), round.toSet(), "$count worlds") }
                shown.zipWithNext().forEach { (day, next) -> assertNotEquals(day, next, "$count worlds") }
            }
        }
    }

    @Test
    fun `the rounds don't all go in the same order`() {
        val worlds = Backdrop.worlds
        val start = LocalDate.ofEpochDay(0)
        val rounds = days(start, worlds.size * 10L).map { Backdrop.ofTheDay(it, worlds) }.chunked(worlds.size)

        assertTrue(rounds.toSet().size > 5, "$rounds")
    }

    @Test
    fun `two worlds take turns, and one is shown every day`() {
        val two = listOf(Backdrop.Space, Backdrop.Desert)
        val shown = days(today, 10).map { Backdrop.ofTheDay(it, two) }

        shown.zipWithNext().forEach { (day, next) -> assertNotEquals(day, next) }
        assertEquals(two.toSet(), shown.toSet())
        assertEquals(
            listOf(Backdrop.Mine),
            days(today, 5).map { Backdrop.ofTheDay(it, listOf(Backdrop.Mine)) }.distinct(),
        )
    }

    @Test
    fun `the world changes at midnight, not before`() {
        val appearance = Appearance(backdropOfTheDay = true)
        val evening = today.atTime(23, 59, 59)

        assertEquals(appearance.backdropOn(today), appearance.backdropOn(evening.toLocalDate()))
        assertNotEquals(appearance.backdropOn(today), appearance.backdropOn(evening.plusSeconds(1).toLocalDate()))
    }

    @Test
    fun `while it is off the chosen world shows, whatever the date`() {
        val appearance = Appearance(backdrop = Backdrop.NoirCity, backdropsLeftOut = listOf("NoirCity"))

        assertEquals(listOf(Backdrop.NoirCity), days(today, 30).map(appearance::backdropOn).distinct())
        assertEquals(Backdrop.None, Appearance().backdropOn(today))
    }

    @Test
    fun `every world takes part at first, never none`() {
        val appearance = Appearance()

        assertFalse(appearance.backdropOfTheDay)
        assertEquals(Backdrop.entries - Backdrop.None, appearance.backdropsOfTheDay)
        assertFalse(Backdrop.None in Backdrop.worlds)
    }

    @Test
    fun `only the checked worlds take part`() {
        val leftOut = Backdrop.worlds.drop(3).map { it.name }
        val appearance = Appearance(backdropOfTheDay = true, backdropsLeftOut = leftOut)

        assertEquals(Backdrop.worlds.take(3), appearance.backdropsOfTheDay)
        assertEquals(Backdrop.worlds.take(3).toSet(), days(today, 30).map(appearance::backdropOn).toSet())
    }

    @Test
    fun `a world of a newer version left out is ignored here, and a file leaving out all of them leaves out none`() {
        val newer = Appearance(backdropsLeftOut = listOf("Space", "MoonBase"))
        assertEquals(Backdrop.worlds - Backdrop.Space, newer.backdropsOfTheDay)

        val all = Appearance(backdropsLeftOut = Backdrop.worlds.map { it.name })
        assertEquals(Backdrop.worlds, all.backdropsOfTheDay)
    }

    @Test
    fun `worlds are left out and taken back, and the last one stays`() {
        val appearance = Appearance(backdropsLeftOut = listOf("MoonBase"))

        val withoutSpace = appearance.withBackdropOfTheDay(Backdrop.Space, takesPart = false)
        assertEquals(listOf("MoonBase", "Space"), withoutSpace.backdropsLeftOut)
        assertEquals(withoutSpace, withoutSpace.withBackdropOfTheDay(Backdrop.Space, takesPart = false))
        assertEquals(
            listOf("MoonBase"),
            withoutSpace.withBackdropOfTheDay(Backdrop.Space, takesPart = true).backdropsLeftOut,
        )

        val onlyMine =
            Backdrop.worlds
                .filter { it != Backdrop.Mine }
                .fold(appearance) { look, world -> look.withBackdropOfTheDay(world, takesPart = false) }
        assertEquals(listOf(Backdrop.Mine), onlyMine.backdropsOfTheDay)
        assertSame(onlyMine, onlyMine.withBackdropOfTheDay(Backdrop.Mine, takesPart = false))
    }

    @Test
    fun `the choice and the checked worlds are kept in the settings file`() {
        val settings =
            Settings(
                appearance =
                    Appearance(backdrop = Backdrop.Forest, backdropOfTheDay = true, backdropsLeftOut = listOf("Mine")),
            )
        val serializer = SettingsSerializer()

        val file = ByteArrayOutputStream().also { runBlocking { serializer.writeTo(settings, it) } }.toByteArray()
        val read = runBlocking { serializer.readFrom(file.inputStream()) }

        assertEquals(settings.appearance, read.appearance)
        assertTrue("\"backdropOfTheDay\":true" in file.decodeToString())
    }

    @Test
    fun `an older file reads as before, without the world of the day, every world checked`() {
        val file = """{"version": 1, "appearance": {"backdrop": "PirateIsland"}}"""

        val read = runBlocking { SettingsSerializer().readFrom(file.byteInputStream()) }.appearance

        assertFalse(read.backdropOfTheDay)
        assertEquals(Backdrop.worlds, read.backdropsOfTheDay)
        assertEquals(Backdrop.PirateIsland, read.backdropOn(today))
    }

    @Test
    fun `a world of a newer version left out is kept as it is`() {
        val file = """{"version": 1, "appearance": {"backdropOfTheDay": true, "backdropsLeftOut": ["MoonBase"]}}"""
        val serializer = SettingsSerializer()

        val read = runBlocking { serializer.readFrom(file.byteInputStream()) }
        val again = ByteArrayOutputStream().also { runBlocking { serializer.writeTo(read, it) } }.toByteArray()

        assertEquals(listOf("MoonBase"), read.appearance.backdropsLeftOut)
        assertTrue("\"backdropsLeftOut\":[\"MoonBase\"]" in again.decodeToString())
    }
}

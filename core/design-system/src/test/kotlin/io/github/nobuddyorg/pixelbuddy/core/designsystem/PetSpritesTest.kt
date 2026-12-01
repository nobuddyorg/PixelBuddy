package io.github.nobuddyorg.pixelbuddy.core.designsystem

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PetSpritesTest {
    private val rest = PetSprites.rows(PetFrame.Rest)

    @Test
    fun `every frame is 16 by 16 pixels of the known characters`() {
        PetFrame.entries.forEach { frame ->
            val rows = PetSprites.rows(frame)
            assertEquals(PetSprites.SIZE, rows.size, "$frame")
            rows.forEach { row ->
                assertEquals(PetSprites.SIZE, row.length, "$frame: $row")
                assertTrue(row.all { it in PetSprites.PIXELS }, "$frame: $row")
            }
        }
    }

    @Test
    fun `every frame is a picture of its own`() {
        val pictures = PetFrame.entries.map(PetSprites::rows)

        assertEquals(pictures.size, pictures.toSet().size)
    }

    @Test
    fun `a hop lifts the pet two rows off the ground`() {
        val hop = PetSprites.rows(PetFrame.Hop)

        assertEquals(rest.drop(2), hop.take(PetSprites.SIZE - 2))
        // Below it only the paws' outline, then nothing.
        assertTrue(hop[PetSprites.SIZE - 2].all { it == '.' || it == 'o' })
        assertTrue(hop.last().all { it == '.' })
    }

    @Test
    fun `a blink only closes the eyes`() {
        val blink = PetSprites.rows(PetFrame.Blink)

        val changed = rest.indices.filter { rest[it] != blink[it] }
        assertEquals(listOf(7), changed)
        assertTrue('w' !in blink[7] && 'e' !in blink[7])
    }

    @Test
    fun `the pet stands on the ground, the top rows free for a hop`() {
        PetFrame.entries.filter { it != PetFrame.Hop }.forEach { frame ->
            val rows = PetSprites.rows(frame)
            assertTrue(rows.last().any { it == 'o' }, "$frame stands")
        }
        // Only the light "z" floats up there, never the pet itself unless it hops.
        PetFrame.entries.filter { it != PetFrame.Hop }.forEach { frame ->
            PetSprites.rows(frame).take(2).forEach { row -> assertTrue(row.all { it == '.' || it == 'z' }, "$frame") }
        }
    }

    @Test
    fun `the pet has a dark outline against the sky everywhere`() {
        // Body, shade and eyes never touch the sky: on any sky and in any colour the pet keeps its shape.
        PetFrame.entries.forEach { frame ->
            val rows = PetSprites.rows(frame)
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, c ->
                    if (c in "bsew") {
                        listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { (nx, ny) ->
                            val next = rows.getOrNull(ny)?.getOrNull(nx)
                            assertTrue(next == null || next !in ".z", "$frame: ($x, $y) touches the sky")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `the critter is symmetric but for its tail, with an eye on each side`() {
        // Columns 1 to 12 mirror each other; the tail lies right of them and joins the body at the bottom.
        rest.subList(2, PetSprites.SIZE - 2).forEach { row ->
            val critter = row.substring(1, 13)
            assertEquals(critter.replace('w', 'e'), critter.reversed().replace('w', 'e'), row)
        }
    }

    @Test
    fun `snacking it holds the bolt by its cheek, eyes closed happily, and bites it shorter`() {
        val bite = PetSprites.rows(PetFrame.Charging)
        val chew = PetSprites.rows(PetFrame.Chew)
        listOf(bite, chew).forEach { rows ->
            // No shine: the eyes are closed. The bolt is on the sky by its head, the tail where it always is.
            assertTrue(rows.none { 'w' in it })
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, c -> if (c == 'z') assertTrue(x >= 13 && y in 4..8, "bolt at ($x, $y)") }
            }
            (11..15).forEach { y -> assertEquals(rest[y].substring(12), rows[y].substring(12)) }
        }
        // Biting, the mouth is wide open; chewing, it is closed and the bolt's top is gone.
        assertEquals("eeee", bite[11].substring(5, 9))
        assertEquals(rest[11], chew[11])
        assertTrue(bite.sumOf { row -> row.count { it == 'z' } } > chew.sumOf { row -> row.count { it == 'z' } })
    }

    @Test
    fun `walking it looks the way it goes, one paw tucked up and then the other`() {
        val walk = PetSprites.rows(PetFrame.Walk)
        val step = PetSprites.rows(PetFrame.WalkStep)

        // Only the eyes and the paws change.
        assertEquals(listOf(7, 8, 15), rest.indices.filter { rest[it] != walk[it] })
        assertEquals(listOf(15), walk.indices.filter { walk[it] != step[it] })
        // The eyes a pixel to the right, the way the picture walks.
        listOf(7, 8).forEach { y -> assertEquals(rest[y].substring(2, 11), walk[y].substring(3, 12)) }
        assertTrue(rest.last()[3] == 'b' && walk.last()[3] == 'o' && step.last()[3] == 'b')
        assertTrue(rest.last()[10] == 'b' && walk.last()[10] == 'b' && step.last()[10] == 'o')
    }

    @Test
    fun `looking around it only moves its eyes, resting it breathes with its head`() {
        val look = PetSprites.rows(PetFrame.Look)
        assertEquals(listOf(7, 8), rest.indices.filter { rest[it] != look[it] })
        assertEquals(PetSprites.rows(PetFrame.Walk).take(PetSprites.SIZE - 1), look.take(PetSprites.SIZE - 1))

        val drowsy = PetSprites.rows(PetFrame.Drowsy)
        val breath = PetSprites.rows(PetFrame.DrowsyBreath)
        // The head a row lower, the body and paws where they were.
        assertEquals(drowsy.subList(2, 9), breath.subList(3, 10))
        assertEquals(drowsy.drop(10), breath.drop(10))
    }

    @Test
    fun `the heart in the bubble is a mirrored picture`() {
        PetSprites.HEART.forEach { row -> assertEquals(row, row.reversed()) }
    }

    @Test
    fun `angry it frowns the same on both sides, and stomps with one paw and then the other`() {
        val angry = PetSprites.rows(PetFrame.Angry)
        angry.subList(2, PetSprites.SIZE - 2).forEach { row ->
            val critter = row.substring(1, 13)
            assertEquals(critter, critter.reversed(), row)
        }
        val stomp = PetSprites.rows(PetFrame.Stomp)
        val other = PetSprites.rows(PetFrame.StompOther)
        assertEquals(listOf(15), angry.indices.filter { angry[it] != stomp[it] })
        assertTrue(stomp.last()[3] == 'o' && other.last()[10] == 'o')
    }
}

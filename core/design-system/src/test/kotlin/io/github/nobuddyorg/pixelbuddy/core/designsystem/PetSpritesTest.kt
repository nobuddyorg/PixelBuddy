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
    fun `snacking it takes the bolt from its side to its mouth, then chews with it gone`() {
        val frames = listOf(PetFrame.Charging, PetFrame.Take, PetFrame.Bite, PetFrame.Chew, PetFrame.ChewOther)
        val (waiting, taken, biting, chew, chewOther) = frames.map { PetSprites.rows(it) }

        fun bolt(rows: List<String>) =
            rows.flatMapIndexed { y, row -> row.indices.filter { row[it] == 'z' }.map { x -> x to y } }.toSet()
        frames.map { PetSprites.rows(it) }.forEach { rows ->
            // No shine: the eyes are closed. The ears, the feet and the tail stay as they are.
            assertTrue(rows.none { 'w' in it })
            (0..5).forEach { y -> assertEquals(rest[y], rows[y]) }
            (13..15).forEach { y -> assertEquals(rest[y], rows[y]) }
            (11..12).forEach { y -> assertEquals(rest[y].substring(12), rows[y].substring(12)) }
        }
        // By its side on the sky, then at its cheek, then in front of its mouth: always closer, never back.
        assertTrue(bolt(waiting).all { (x, y) -> x >= 13 && y in 6..10 })
        assertTrue(bolt(taken).all { (x, y) -> x in 11..12 && y in 8..10 })
        assertTrue(bolt(biting).all { (x, y) -> x in 7..8 && y in 9..11 })
        assertTrue(bolt(taken).size < bolt(waiting).size)
        // Over the body it has a dark outline, so it shows on a light skin.
        listOf(taken, biting).forEach { rows ->
            bolt(rows).forEach { (x, y) ->
                listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { (nx, ny) ->
                    assertTrue(rows[ny][nx] in "oz", "next to the bolt at ($nx, $ny)")
                }
            }
        }
        // Eaten: no bolt while it chews; the mouth a pixel wider, then as it was.
        assertTrue(bolt(chew).isEmpty() && bolt(chewOther).isEmpty())
        assertEquals("eeee", chew[10].substring(5, 9))
        assertEquals(rest[10], chewOther[10])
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

    private fun light(rows: List<String>) =
        rows.flatMapIndexed { y, row -> row.indices.filter { row[it] == 'z' }.map { x -> x to y } }.toSet()

    @Test
    fun `fed it looks at the treat by its side, then has a smaller one at its mouth`() {
        val treat = PetSprites.rows(PetFrame.Treat)
        val bite = PetSprites.rows(PetFrame.TreatBite)

        // Looking the way the treat is: the eyes like looking around, the treat on the sky right of it.
        assertEquals(PetSprites.rows(PetFrame.Look).take(6), treat.take(6))
        assertTrue(light(treat).all { (x, y) -> x >= 13 && y in 6..9 })
        // At its mouth with its eyes closed happily, smaller and outlined, so it shows on a light skin.
        assertTrue(bite.none { 'w' in it })
        assertTrue(light(bite).all { (x, y) -> x in 6..7 && y == 10 })
        assertTrue(light(bite).size < light(treat).size)
        light(bite).forEach { (x, y) ->
            listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { (nx, ny) ->
                assertTrue(bite[ny][nx] in "oz", "next to the treat at ($nx, $ny)")
            }
        }
    }

    @Test
    fun `petted a brush strokes over its ears, and it leans its head into it with happy eyes`() {
        val happy = PetSprites.rows(PetFrame.Happy)
        val brush = PetSprites.rows(PetFrame.Brush)
        val purr = PetSprites.rows(PetFrame.Purr)

        // Looking up happily, the brush on the sky above its left ear, bristles down on it.
        assertEquals(happy.drop(2), brush.drop(2))
        assertTrue(light(brush).isNotEmpty() && light(brush).all { (x, y) -> x <= 7 && y <= 1 })
        assertEquals("oooo", brush[2].substring(1, 5))
        assertTrue(light(brush).count { (x, y) -> y == 1 && x in 1..4 } >= 2)
        // Then over its right ear, as it leans its head a row down into it.
        assertEquals(happy.subList(2, 9), purr.subList(3, 10))
        assertEquals(happy.drop(10), purr.drop(10))
        assertTrue(light(purr).all { (x, y) -> x >= 9 && y in 1..2 })
        assertEquals(light(brush).size, light(purr).size)
    }

    @Test
    fun `playing it watches the ball by its side, high up and lower down`() {
        val up = PetSprites.rows(PetFrame.BallUp)
        val down = PetSprites.rows(PetFrame.BallDown)
        val look = PetSprites.rows(PetFrame.Look)

        assertTrue(light(up).isNotEmpty() && light(up).all { (x, _) -> x >= 13 })
        assertEquals(light(up).size, light(down).size)
        assertTrue(light(up).maxOf { it.second } < light(down).minOf { it.second })
        // The pet itself only looks: nothing but the ball differs from looking around.
        listOf(up, down).forEach { rows ->
            rows.indices.forEach { y -> assertEquals(look[y].take(13), rows[y].take(13)) }
        }
    }

    private val spinning =
        listOf(PetFrame.Dizzy, PetFrame.DizzyQuarter, PetFrame.DizzyHalf, PetFrame.DizzyThreeQuarters)

    @Test
    fun `dizzy its spiral eyes turn a quarter each frame, both the same way, with stars above and its body as it is`() {
        val frames = spinning.map(PetSprites::rows)

        fun eye(
            rows: List<String>,
            x: Int,
        ) = (6..8).map { rows[it].substring(x, x + 3) }

        fun turned(eye: List<String>) =
            eye.indices.map { x ->
                eye.indices
                    .reversed()
                    .map { eye[it][x] }
                    .joinToString("")
            }
        frames.forEach { rows ->
            // Only the eyes, the mouth and the stars on the free top rows differ from resting.
            assertTrue(listOf(0, 1, 6, 7, 8, 10).containsAll(rest.indices.filter { rest[it] != rows[it] }))
            // A spiral: seven dark pixels of nine, the shine gone, both eyes alike.
            assertEquals(7, eye(rows, 3).sumOf { row -> row.count { it == 'e' } })
            assertEquals(eye(rows, 3), eye(rows, 8))
            assertTrue(rows.none { 'w' in it })
            assertTrue(rows.take(2).all { row -> row.count { it == 'z' } == 1 })
            assertEquals(2, rows[10].count { it == 'e' })
        }
        frames.zipWithNext { a, b -> assertEquals(turned(eye(a, 3)), eye(b, 3)) }
        assertEquals(turned(eye(frames.last(), 3)), eye(frames.first(), 3))
        // The stars go round and the mouth wobbles from one frame to the next.
        frames.zipWithNext { a, b -> assertTrue(a[0] != b[0] && a[10] != b[10]) }
    }
}

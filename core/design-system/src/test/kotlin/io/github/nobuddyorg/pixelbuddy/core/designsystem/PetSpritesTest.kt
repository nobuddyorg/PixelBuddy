package io.github.nobuddyorg.pixelbuddy.core.designsystem

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PetSpritesTest {
    /** Where each eye starts, in every kind. */
    private val eyeSpots = listOf(3, 9)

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
    fun `looking up it only moves its eyes a row up`() {
        listOf(PetFrame.LookUp to PetFrame.Look, PetFrame.LookAbove to PetFrame.Rest).forEach { (up, level) ->
            val rows = PetSprites.rows(up)
            val before = PetSprites.rows(level)
            assertEquals(listOf(6, 7, 8), rows.indices.filter { rows[it] != before[it] }, "$up")
            // The eyes' two rows as they were, a row higher, and only its face where they were.
            assertEquals(before.subList(7, 9), rows.subList(6, 8), "$up")
            assertEquals(before[6], rows[8], "$up")
        }
    }

    @Test
    fun `petted it leans its head into the brush with happy eyes`() {
        val happy = PetSprites.rows(PetFrame.Happy)
        val purr = PetSprites.rows(PetFrame.Purr)

        assertEquals(happy.subList(2, 9), purr.subList(3, 10))
        assertEquals(happy.drop(10), purr.drop(10))
    }

    @Test
    fun `washed it squeezes its eyes shut, both alike, and nothing else changes`() {
        val squint = PetSprites.rows(PetFrame.Squint)

        assertEquals(listOf(6, 7, 8), rest.indices.filter { rest[it] != squint[it] })
        assertTrue(squint.none { 'w' in it })
        squint.subList(6, 9).forEach { row ->
            val critter = row.substring(1, 13)
            assertEquals(critter, critter.reversed(), row)
        }
    }

    @Test
    fun `brushing its teeth it grins, showing a row of light teeth, the same on both sides`() {
        val happy = PetSprites.rows(PetFrame.Happy)
        val grin = PetSprites.rows(PetFrame.Grin)

        assertEquals(listOf(10, 11), happy.indices.filter { happy[it] != grin[it] })
        assertEquals("wwww", grin[10].substring(5, 9))
        grin.subList(10, 12).forEach { row ->
            val critter = row.substring(1, 13)
            assertEquals(critter, critter.reversed(), row)
        }
    }

    // Every kind (#323).

    private val kinds = PetLook.entries

    @Test
    fun `every kind has every frame, 16 by 16 pixels of the known characters, each a picture of its own`() {
        kinds.forEach { look ->
            val pictures =
                PetFrame.entries.map { frame ->
                    PetSprites.rows(look, frame).also { rows ->
                        assertEquals(PetSprites.SIZE, rows.size, "$look $frame")
                        rows.forEach { row ->
                            assertEquals(PetSprites.SIZE, row.length, "$look $frame: $row")
                            assertTrue(row.all { it in PetSprites.PIXELS }, "$look $frame: $row")
                        }
                    }
                }
            assertEquals(pictures.size, pictures.toSet().size, "$look")
        }
        // The critter is the one it always was.
        PetFrame.entries.forEach { assertEquals(PetSprites.rows(it), PetSprites.rows(PetLook.Critter, it)) }
        // Each kind its own silhouette.
        assertEquals(kinds.size, kinds.map { PetSprites.rows(it, PetFrame.Rest) }.toSet().size)
    }

    @Test
    fun `every kind has a dark outline against the sky everywhere, in every frame`() {
        kinds.forEach { look ->
            PetFrame.entries.forEach { frame ->
                val rows = PetSprites.rows(look, frame)
                rows.forEachIndexed { y, row ->
                    row.forEachIndexed { x, c ->
                        if (c in "bsew") {
                            listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { (nx, ny) ->
                                val next = rows.getOrNull(ny)?.getOrNull(nx)
                                assertTrue(next == null || next !in ".z", "$look $frame: ($x, $y) touches the sky")
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `every kind stands on the ground with the top rows free, and hops two rows up`() {
        kinds.forEach { look ->
            val rest = PetSprites.rows(look, PetFrame.Rest)
            // Up in the air: a hop, and the bunny's steps, which are hops too.
            val up = PetFrame.entries.filter { PetSprites.rows(look, it).last().none { c -> c == 'o' } }
            assertEquals(PetFrame.Hop, up.first(), "$look: $up")
            val hops = look in setOf(PetLook.Bunny, PetLook.Frog)
            assertTrue(up.size == 1 || (hops && up == listOf(PetFrame.Hop, PetFrame.Walk)), "$look")
            (PetFrame.entries - up.toSet()).forEach { frame ->
                PetSprites.rows(look, frame).take(2).forEach { row ->
                    assertTrue(row.all { it == '.' || it == 'z' }, "$look $frame")
                }
            }
            val hop = PetSprites.rows(look, PetFrame.Hop)
            assertEquals(rest.drop(2), hop.take(PetSprites.SIZE - 2), "$look")
            assertTrue(hop[PetSprites.SIZE - 2].all { it == '.' || it == 'o' }, "$look")
        }
    }

    @Test
    fun `every kind has its face in the same place, the same on both sides of its head`() {
        // Only the bunny's is lower, by a row, under its long ears.
        assertEquals(kinds.map { if (it == PetLook.Bunny) 1 else 0 }, kinds.map(PetSprites::faceDrop))
        kinds.forEach { look ->
            val rest = PetSprites.rows(look, PetFrame.Rest)
            val face = PetSprites.faceDrop(look)
            eyeSpots.forEach { x ->
                assertEquals("we", rest[7 + face].substring(x, x + 2), "$look")
                assertEquals("ee", rest[8 + face].substring(x, x + 2), "$look")
            }
            assertEquals("bbeebb", rest[10 + face].substring(4, 10).replace('s', 'b'), "$look: the mouth")

            // Right of its head only the sky, for the bolt and the "z"; its head's shape mirrors about the middle (the
            // slime's shine is only on one side, the bunny's ears may bend).
            fun shape(row: String) = row.replace('w', 'e').replace('s', 'b')
            rest.subList(5 + face, 11 + face).forEach { row ->
                val head = row.substring(0, 14)
                assertEquals(shape(head), shape(head.reversed()), "$look: $row")
                assertEquals("..", row.substring(14), "$look: $row")
            }
            // The bolt by its side and the sleeping "z" lie on the sky.
            listOf(PetFrame.Charging, PetFrame.Sleep, PetFrame.Angry).forEach { frame ->
                val rows = PetSprites.rows(look, frame)
                assertTrue(rows.any { 'z' in it.substring(13) }, "$look $frame")
            }
        }
    }

    @Test
    fun `on every kind, what is on its head lies on it, and what it eats is at its mouth`() {
        kinds.forEach { look ->
            val rest = PetSprites.rows(look, PetFrame.Rest)
            // What it carries in its mouth and what lies by its side lean on its head or its tail, never in the sky.
            assertTrue(rest.subList(10, 14).any { row -> row[12] != '.' || row[13] != '.' }, "$look")
            // Eating, its mouth opens where the critter's does, its face as much lower as what comes to its mouth.
            val face = PetSprites.faceDrop(look)
            val munch = PetSprites.rows(look, PetFrame.Munch)
            assertTrue(munch.subList(10 + face, 12 + face).all { it.substring(5, 9) == "eeee" }, "$look")

            fun drop(
                prop: PetProp,
                frame: PetFrame = PetFrame.Rest,
                onHead: Boolean = false,
            ) = PetSprites.propDrop(look, frame, PetPropAt(prop, 0, 0, onHead))
            listOf(PetProp.DrumstickHeld, PetProp.BallHeld, PetProp.Toothbrush, PetProp.Froth, PetProp.Glass).forEach {
                assertEquals(face, drop(it), "$look $it")
            }
            // Carried along, the ball bobs with its head: the bunny and the frog up in a hop and down in a crouch, the
            // slime down as it squishes and up as it stretches.
            val bob =
                when (look) {
                    PetLook.Bunny, PetLook.Frog -> -2 to 1
                    PetLook.Slime -> 1 to -1
                    else -> 0 to 0
                }
            assertEquals(face + bob.first, drop(PetProp.BallHeld, PetFrame.Walk), "$look")
            assertEquals(face + bob.second, drop(PetProp.BallHeld, PetFrame.WalkStep), "$look")
            // What lies on its head sits on it, also where its top is lower; the foam over its ears where they are.
            val head =
                when (look) {
                    PetLook.Owl -> 2
                    PetLook.Slime, PetLook.BabyDragon, PetLook.Frog, PetLook.Penguin, PetLook.Hamster -> 1
                    else -> 0
                }
            listOf(PetProp.Ball, PetProp.BallFlat, PetProp.Brush).forEach {
                assertEquals(head, drop(it, onHead = true), "$look $it")
            }
            // The ball on its head (columns 4 to 9, its bottom in row 1 plus that) lies on it or floats a row at most.
            val top = rest.indexOfFirst { row -> row.substring(4, 10).any { it != '.' } }
            assertTrue(top - head in 2..3, "$look: its head starts in row $top")
            val foam =
                when (look) {
                    PetLook.Bunny -> 2
                    PetLook.Robot, PetLook.Slime, PetLook.Penguin, PetLook.Crab -> 1
                    else -> 0
                }
            listOf(PetProp.Foam, PetProp.FoamOther, PetProp.FoamLittle).forEach {
                assertEquals(foam, drop(it), "$look $it")
            }
            // What is by its side or on the ground stays where its script puts it.
            listOf(PetProp.Ball, PetProp.Drumstick, PetProp.Blanket, PetProp.Drop).forEach { prop ->
                assertEquals(0, drop(prop, PetFrame.Walk), "$look $prop")
            }
        }
        // The critter's are all where its scripts put them.
        PetProp.entries.forEach { prop ->
            PetFrame.entries.forEach { frame ->
                assertEquals(0, PetSprites.propDrop(PetLook.Critter, frame, PetPropAt(prop, 0, 0, onHead = true)))
            }
        }
    }

    @Test
    fun `each kind has its little quirks`() {
        fun rows(
            look: PetLook,
            frame: PetFrame,
        ) = PetSprites.rows(look, frame)

        fun changed(
            a: List<String>,
            b: List<String>,
        ) = a.indices.filter { a[it] != b[it] }
        // The pup wags its tail with happy eyes: only the eyes and its tail change.
        val pupHappy = changed(rows(PetLook.Pup, PetFrame.Rest), rows(PetLook.Pup, PetFrame.Happy))
        assertEquals(listOf(7, 8, 10, 11, 12), pupHappy)
        // The bunny hops instead of walking, and bends its ears over when tired, the tips hanging at its sides.
        val look = rows(PetLook.Bunny, PetFrame.Look)
        assertEquals(look.drop(2), rows(PetLook.Bunny, PetFrame.Walk).take(PetSprites.SIZE - 2))
        val tired = rows(PetLook.Bunny, PetFrame.Tired)
        assertTrue(tired[2].all { it == '.' })
        assertTrue(tired[4].first() == 'o' && tired[4][13] == 'o')
        // Its ears are long: five rows above its head, each two pixels wide inside its outline.
        val bunny = rows(PetLook.Bunny, PetFrame.Rest)
        assertTrue(bunny.subList(3, 7).all { row -> row.count { it == 'b' || it == 's' } == 4 })
        // The slime squishes and stretches as it goes: its head a row lower, then a row higher.
        val slime = rows(PetLook.Slime, PetFrame.Look)
        assertEquals(slime.subList(3, 9), rows(PetLook.Slime, PetFrame.Walk).subList(4, 10))
        assertEquals(slime.subList(3, 10), rows(PetLook.Slime, PetFrame.WalkStep).subList(2, 9))
        // The robot's antenna light blinks as it snacks on a bolt, and is off asleep and tired.
        val lit = listOf(PetFrame.Rest, PetFrame.Charging, PetFrame.Bite, PetFrame.ChewOther)
        lit.forEach { assertEquals("zz", rows(PetLook.Robot, it)[3].substring(6, 8), "$it") }
        listOf(PetFrame.Take, PetFrame.Chew).forEach { assertEquals("ss", rows(PetLook.Robot, it)[3].substring(6, 8)) }
        listOf(PetFrame.Sleep, PetFrame.Tired).forEach { frame ->
            assertTrue(rows(PetLook.Robot, frame).subList(2, 5).none { 'z' in it.substring(0, 13) }, "$frame")
        }
    }

    @Test
    fun `the kinds that came later have their little quirks too (#325)`() {
        fun rows(
            look: PetLook,
            frame: PetFrame,
        ) = PetSprites.rows(look, frame)

        fun changed(
            look: PetLook,
            a: PetFrame,
            b: PetFrame,
        ) = rows(look, a).indices.filter { rows(look, a)[it] != rows(look, b)[it] }

        // The baby dragon flaps its wings as it walks, and puffs smoke as it stomps in a huff, not as it eats or drinks.
        assertTrue(changed(PetLook.BabyDragon, PetFrame.Look, PetFrame.Walk).containsAll(listOf(8, 9, 10, 12, 13, 14)))
        assertEquals(listOf(15), changed(PetLook.BabyDragon, PetFrame.Look, PetFrame.WalkStep))
        assertTrue(rows(PetLook.BabyDragon, PetFrame.StompOther).subList(6, 9).any { 'z' in it.substring(13) })
        listOf(PetFrame.Chew, PetFrame.ChewOther).forEach { frame ->
            assertTrue(rows(PetLook.BabyDragon, frame).none { 'z' in it }, "$frame")
        }
        // The ghost has no feet: going along, only its hem wavers, both notches one way and then the other.
        listOf(PetFrame.Walk, PetFrame.WalkStep).forEach { frame ->
            assertEquals(listOf(14, 15), changed(PetLook.Ghost, PetFrame.Look, frame), "$frame")
        }

        fun notches(frame: PetFrame) = (2..13).filter { x -> rows(PetLook.Ghost, frame)[15][x] == '.' }
        assertEquals(listOf(5, 8), notches(PetFrame.Rest))
        assertEquals(listOf(4, 7), notches(PetFrame.Walk))
        assertEquals(listOf(6, 9), notches(PetFrame.WalkStep))
        // The frog hops like the bunny, and its throat puffs up with happy eyes.
        val frog = rows(PetLook.Frog, PetFrame.Look)
        assertEquals(frog.drop(2), rows(PetLook.Frog, PetFrame.Walk).take(PetSprites.SIZE - 2))
        assertEquals(listOf(7, 8, 11, 12), changed(PetLook.Frog, PetFrame.Rest, PetFrame.Happy))
        // The penguin waddles from one foot to the other, a flipper up on one side and then the other.
        listOf(PetFrame.Walk, PetFrame.WalkStep).forEach { frame ->
            assertEquals(listOf(11, 13, 15), changed(PetLook.Penguin, PetFrame.Look, frame), "$frame")
        }
        assertEquals('b', rows(PetLook.Penguin, PetFrame.Walk)[11][1])
        assertEquals('b', rows(PetLook.Penguin, PetFrame.WalkStep)[11][12])
        // The hamster's cheeks bulge as it snacks.
        listOf(10, 11).forEach { y ->
            assertEquals('.', rows(PetLook.Hamster, PetFrame.Rest)[y].first())
            listOf(PetFrame.Chew, PetFrame.ChewOther, PetFrame.Munch).forEach { frame ->
                assertEquals('o', rows(PetLook.Hamster, frame)[y].first(), "$frame")
                assertEquals('o', rows(PetLook.Hamster, frame)[y][13], "$frame")
            }
        }
        // The crab scuttles sideways, still facing on, its legs moving and its claws clicking.
        val crab = rows(PetLook.Crab, PetFrame.Rest)
        assertEquals(listOf(2, 3, 14, 15), changed(PetLook.Crab, PetFrame.Rest, PetFrame.Walk))
        assertEquals(listOf(14, 15), changed(PetLook.Crab, PetFrame.Rest, PetFrame.WalkStep))
        assertEquals(crab.subList(7, 9), rows(PetLook.Crab, PetFrame.Walk).subList(7, 9))
        // The octopus's arms ripple as it goes.
        listOf(PetFrame.Walk, PetFrame.WalkStep).forEach { frame ->
            assertEquals(listOf(14, 15), changed(PetLook.Octopus, PetFrame.Look, frame), "$frame")
        }
    }

    @Test
    fun `every kind mirrors about the middle of its head, but for its tail and the like (#325)`() {
        // The rows that may differ on its two sides: the tails, the bunny's bent ear, the robot's foot, the slime's
        // shine and the ghost's wisp.
        val free =
            mapOf(
                PetLook.Critter to (11..15).toSet(),
                PetLook.Pup to (12..15).toSet(),
                PetLook.Bunny to ((2..3) + (12..15)).toSet(),
                PetLook.Robot to setOf(15),
                PetLook.Slime to setOf(4, 5),
                PetLook.BabyDragon to setOf(14, 15),
                PetLook.Ghost to (12..15).toSet(),
            )

        fun shape(row: String) = row.substring(0, 14).replace('w', 'e').replace('s', 'b')
        kinds.forEach { look ->
            // At rest and with its ears down.
            listOf(PetFrame.Rest, PetFrame.TiredBlink).forEach { frame ->
                val rows = PetSprites.rows(look, frame)
                (rows.indices - free[look].orEmpty()).forEach { y ->
                    assertEquals(shape(rows[y]), shape(rows[y]).reversed(), "$look $frame: ${rows[y]}")
                }
            }
        }
    }

    @Test
    fun `every kind is all of a piece in every frame, not a pixel astray (#325)`() {
        kinds.forEach { look ->
            PetFrame.entries.forEach { frame ->
                val rows = PetSprites.rows(look, frame)
                val pixels =
                    rows.indices
                        .flatMap { y -> rows[y].indices.filter { x -> rows[y][x] !in ".z" }.map { x -> x to y } }
                        .toSet()
                // All that is not the sky, from any one pixel through its neighbors, the corners too.
                val reached = mutableSetOf(pixels.first())
                val next = ArrayDeque(reached)
                while (next.isNotEmpty()) {
                    val (x, y) = next.removeFirst()
                    (-1..1).forEach { dx ->
                        (-1..1).forEach { dy ->
                            (x + dx to y + dy).takeIf { it in pixels && reached.add(it) }?.let(next::add)
                        }
                    }
                }
                assertEquals(emptySet(), pixels - reached, "$look $frame")
            }
        }
    }

    @Test
    fun `every paw it tucks up shows, its outline and its eyes being the same colour (#325)`() {
        // Stomping it tucks up one paw and then the other; the slime squishes instead.
        fun shown(
            look: PetLook,
            frame: PetFrame,
        ) = PetSprites.rows(look, frame).drop(9).map { it.replace('e', 'o') }
        (kinds - PetLook.Slime).forEach { look ->
            listOf(PetFrame.Stomp, PetFrame.StompOther).forEach { frame ->
                assertTrue(shown(look, PetFrame.Angry) != shown(look, frame), "$look $frame")
            }
        }
    }

    @Test
    fun `above its eyes every kind is free of the dark a frown or a look up draws there (#325)`() {
        kinds.forEach { look ->
            val row = PetSprites.rows(look, PetFrame.Rest)[6 + PetSprites.faceDrop(look)]
            assertTrue('e' !in row.substring(3, 11), "$look: $row")
        }
    }

    // What a care brings.

    private val balls = listOf(PetProp.Ball, PetProp.BallQuarter, PetProp.BallHalf, PetProp.BallThreeQuarters)
    private val treats = listOf(PetProp.Drumstick, PetProp.DrumstickHeld, PetProp.DrumstickBitten)
    private val bones = listOf(PetProp.Bone, PetProp.BoneTurned)

    @Test
    fun `every prop is a picture of its own, in rows as long, of the known characters, the ball held the ball`() {
        PetProp.entries.forEach { prop ->
            val rows = PetSprites.rows(prop)
            assertTrue(rows.isNotEmpty() && rows.all { it.length == rows.first().length }, "$prop")
            assertTrue(rows.all { row -> row.all { it in PetSprites.PROP_PIXELS } }, "$prop")
            assertTrue(rows.any { row -> row.any { it != '.' } }, "$prop")
        }
        assertEquals(PetSprites.rows(PetProp.Ball), PetSprites.rows(PetProp.BallHeld))
        val others = PetProp.entries - PetProp.BallHeld
        assertEquals(others.size, others.map(PetSprites::rows).toSet().size)
    }

    @Test
    fun `the ball, the treat and the bone have a dark outline everywhere, so they show on the pet too`() {
        (balls + PetProp.BallFlat + treats + bones).forEach { prop ->
            val rows = PetSprites.rows(prop)
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, c ->
                    if (c !in ".o") {
                        listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { (nx, ny) ->
                            val next = rows.getOrNull(ny)?.getOrNull(nx)
                            assertTrue(next != null && next != '.', "$prop: ($x, $y) touches the sky")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `the wash, the nap and the teeth have a dark outline everywhere, the water in its own colour`() {
        val washing =
            listOf(
                PetProp.Drop,
                PetProp.Bottle,
                PetProp.BottleSqueezed,
                PetProp.Blob,
                PetProp.Foam,
                PetProp.FoamOther,
                PetProp.FoamLittle,
                PetProp.Splash,
                PetProp.SplashOther,
                PetProp.Blanket,
                PetProp.Toothbrush,
                PetProp.Froth,
                PetProp.Glass,
            )
        washing.forEach { prop ->
            val rows = PetSprites.rows(prop)
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, c ->
                    if (c !in ".o") {
                        listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { (nx, ny) ->
                            val next = rows.getOrNull(ny)?.getOrNull(nx)
                            assertTrue(next != null && next != '.', "$prop: ($x, $y) touches the sky")
                        }
                    }
                }
            }
        }
        listOf(PetProp.Drop, PetProp.Splash, PetProp.SplashOther).forEach { prop ->
            assertTrue(PetSprites.rows(prop).any { 'a' in it }, "$prop")
        }
        // Squeezed, the bottle is as large, so one takes the other's place.
        val bottle = PetSprites.rows(PetProp.Bottle)
        val squeezed = PetSprites.rows(PetProp.BottleSqueezed)
        assertEquals(bottle.size to bottle.first().length, squeezed.size to squeezed.first().length)
        // The splash's drops fly off both sides, past the pet, which stands in its middle.
        listOf(PetProp.Splash, PetProp.SplashOther).forEach { prop ->
            val columns = PetSprites.rows(prop).flatMap { row -> row.indices.filter { row[it] == 'a' } }
            assertTrue(columns.any { it < 4 } && columns.any { it >= 4 + PetSprites.SIZE - 1 }, "$prop: $columns")
            assertTrue(columns.none { it in 4..18 }, "$prop: $columns")
        }
    }

    @Test
    fun `the ball turns in four pictures as large, the same ball each, and lands flat and wide`() {
        val pictures = balls.map(PetSprites::rows)
        val outline = pictures.map { rows -> rows.map { row -> row.map { it == '.' || it == 'o' } } }

        assertEquals(1, outline.toSet().size)
        // Its band, in a colour of its own, lies another way in each.
        assertTrue(pictures.all { rows -> rows.any { 'm' in it } && rows.any { 'z' in it } })
        val flat = PetSprites.rows(PetProp.BallFlat)
        assertTrue(flat.size < pictures.first().size && flat.first().length > pictures.first().first().length)
    }

    @Test
    fun `the treat it holds gets smaller with a bite, in a picture as large, down to the bone`() {
        val (lying, held, bitten) = treats.map(PetSprites::rows)

        fun meat(rows: List<String>) = rows.sumOf { row -> row.count { it == 'm' } }
        // Held to its mouth, the meat is first and the bone behind; a bite takes the meat from the front.
        assertTrue(meat(lying) > 0 && meat(held) > meat(bitten) && meat(bitten) > 0)
        assertEquals(held.size to held.first().length, bitten.size to bitten.first().length)
        assertTrue(
            held.all { row ->
                row.indexOf('m').let {
                    it < 0 ||
                        it < row.indexOf('z').let { z -> if (z < 0) 99 else z }
                }
            },
        )
        assertEquals(held.map { it.substring(5) }, bitten.map { it.substring(5) })
        // The bone has no meat on it, and thrown it turns: the same bone, upright.
        val (bone, turned) = bones.map(PetSprites::rows)
        assertEquals(0, meat(bone))
        assertTrue(bone.any { 'z' in it })
        assertEquals(bone.first().indices.map { x -> bone.map { it[x] }.joinToString("") }, turned)
    }

    @Test
    fun `eating it opens its mouth wide, and biting down its whole head comes down a row`() {
        val snack = PetSprites.rows(PetFrame.ChewOther)
        val open = PetSprites.rows(PetFrame.Munch)
        val shut = PetSprites.rows(PetFrame.MunchDown)

        // Open: only the mouth differs, two rows of it.
        assertEquals(listOf(10, 11), snack.indices.filter { snack[it] != open[it] })
        assertTrue(open.subList(10, 12).all { "eeee" in it })
        // Shut: the eyes a row lower, right above the mouth, the body and paws where they were.
        assertEquals(snack.subList(2, 9), shut.subList(3, 10))
        assertTrue("eeee" in shut[10] && "eeee" !in shut[11])
        assertEquals(open.drop(11).map { it.replace("eeee", "ssss") }, shut.drop(11))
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

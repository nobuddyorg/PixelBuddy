package io.github.nobuddyorg.pixelbuddy.core.designsystem

import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The pet plays with a find from its shelf now and then (#200). */
class PetPlaysTest {
    // Which find, and when.

    @Test
    fun `it plays only with what is on its shelf, never with an empty one`() {
        val shelf = listOf(FindLook.Leaf, FindLook.Key, FindLook.MoonStone)
        repeat(200) { seed ->
            val random = Random(seed)
            assertTrue(PetPlays.pick(shelf, last = null, random) in shelf)
            assertTrue(PetPlays.pick(shelf, last = FindLook.Leaf, random) in shelf)
        }
        assertNull(PetPlays.pick(emptyList(), last = null))
        assertNull(PetPlays.pick(emptyList(), last = FindLook.Shell))
        // A find from the shelf of a newer version, played with last, doesn't count.
        assertEquals(FindLook.Leaf, PetPlays.pick(listOf(FindLook.Leaf), last = FindLook.Acorn))
    }

    @Test
    fun `never the same find twice in a row, unless it is all it has, and all of them now and then`() {
        val shelf = FindLook.entries.toList()
        val random = Random(7)
        var last: FindLook? = null
        val played = mutableListOf<FindLook>()
        repeat(500) {
            val next = assertNotNull(PetPlays.pick(shelf, last, random))
            assertNotEquals(last, next)
            played += next
            last = next
        }
        assertEquals(shelf.toSet(), played.toSet())
        // Two kinds take turns.
        val two = listOf(FindLook.Shell, FindLook.Pebble)
        var previous: FindLook = FindLook.Shell
        repeat(20) {
            val next = assertNotNull(PetPlays.pick(two, previous, random))
            assertNotEquals(previous, next)
            previous = next
        }
        // One kind, again and again.
        assertEquals(FindLook.Feather, PetPlays.pick(listOf(FindLook.Feather), FindLook.Feather, random))
    }

    @Test
    fun `about one idle moment in nine is a play`() {
        val random = Random(3)
        val plays = (1..9_000).count { PetPlays.due(random) }
        assertTrue(plays in 800..1_200, "$plays")
        assertTrue((1..50).all { PetPlays.due(random, chance = 1) })
    }

    private val shelf = listOf(FindLook.Shell)

    @Test
    fun `it plays awake or resting, with something on its shelf and nothing else going on`() {
        assertTrue(PetPlays.allowed(PetMood.Happy, still = false, busy = false, waiting = false, shelf = shelf))
        assertTrue(PetPlays.allowed(PetMood.Resting, still = false, busy = false, waiting = false, shelf = shelf))
        // Not asleep, tired, snacking or dizzy.
        listOf(PetMood.Sleepy, PetMood.Tired, PetMood.Charging, PetMood.Dizzy).forEach { mood ->
            assertFalse(PetPlays.allowed(mood, still = false, busy = false, waiting = false, shelf = shelf), "$mood")
        }
        // Not still (no animations, the battery saver), not while cared for or angry, not while a find waits.
        assertFalse(PetPlays.allowed(PetMood.Happy, still = true, busy = false, waiting = false, shelf = shelf))
        assertFalse(PetPlays.allowed(PetMood.Happy, still = false, busy = true, waiting = false, shelf = shelf))
        assertFalse(PetPlays.allowed(PetMood.Happy, still = false, busy = false, waiting = true, shelf = shelf))
        // Nothing on its shelf, or finds off.
        assertFalse(PetPlays.allowed(PetMood.Happy, still = false, busy = false, waiting = false, emptyList()))
    }

    // The plays.

    /** Where it stands in its lane, how far the lane goes, and how far the row goes on past it either way. */
    private data class Place(
        val from: Int,
        val reach: Int,
        val beyond: Int = 0,
        val before: Int = 0,
        val walks: Boolean = true,
    )

    private val places =
        listOf(
            // A wide lane, from its start, its middle and its end.
            Place(0, 60, beyond = 20, before = 4),
            Place(30, 60, beyond = 20, before = 34),
            Place(60, 60, beyond = 0, before = 64),
            // A lane just wide enough, and one where only the row has room.
            Place(0, PetPlays.MARGIN),
            Place(0, 4, beyond = 30, walks = false),
            Place(4, 4, before = 30, walks = false),
            // In the middle of a narrow lane it plays, but doesn't run.
            Place(10, 20, walks = false),
        )

    private val moods = listOf(PetMood.Happy, PetMood.Resting)

    private fun plays(): List<Triple<String, Place, List<PetStep>>> =
        FindLook.entries.flatMap { find ->
            moods.flatMap { mood ->
                places.flatMap { place ->
                    listOf(false, true).flatMap { dark ->
                        (0..3).map { seed ->
                            val script =
                                PetPlays.play(
                                    find,
                                    mood,
                                    place.from,
                                    place.reach,
                                    place.beyond,
                                    place.before,
                                    place.walks,
                                    dark,
                                    Random(seed),
                                )
                            Triple("$find, $mood, $place, dark $dark, seed $seed", place, assertNotNull(script))
                        }
                    }
                }
            }
        }

    @Test
    fun `each play lasts a few seconds, steadily, and ends on its still frame with nothing by its side`() {
        plays().forEach { (what, _, script) ->
            val millis = script.sumOf { it.millis }
            assertTrue(millis in PetPlays.MIN_MILLIS..PetPlays.MAX_MILLIS, "$what: $millis")
            assertTrue(script.all { it.millis >= PetAnimation.MIN_STEP_MILLIS }, what)
            assertTrue(script.none { it.hello || it.shout || it.heart }, what)
            val last = script.last()
            val mood = if ("Resting" in what) PetMood.Resting else PetMood.Happy
            assertEquals(PetStep(PetAnimation.rest(mood), last.millis), last, what)
            // The find shows through the play, and it comes back to where it stood.
            assertTrue(script.count { it.find != null } >= script.size / 3, what)
            assertEquals(0, script.sumOf { it.move }, what)
        }
    }

    /** The columns of [rows] something is drawn in, from [x]. */
    private fun columns(
        rows: List<String>,
        x: Int,
    ): List<Int> = rows.flatMap { row -> row.indices.filter { row[it] != '.' } }.distinct().map { it + x }

    private fun PetFindAt.columns(): List<Int> = columns(FindSprites.rows(look, turn).take(FindSprites.SIZE - sunk), x)

    @Test
    fun `the find and what comes with it stay by its side, in its lane, or in the row where only that has room`() {
        plays().forEach { (what, place, script) ->
            var spot = place.from
            // Like the ball (#347): in its lane where that has room for it on one side, else in the row.
            val inLane = place.reach - place.from >= PetPlays.MARGIN || place.from >= PetPlays.MARGIN
            val first = if (inLane) -2 else place.from - place.before - 2
            val end = if (inLane) place.reach + PetSprites.SIZE - 1 else place.from + PetSprites.SIZE - 1 + place.beyond
            script.forEach { step ->
                spot += step.move
                assertTrue(spot in 0..place.reach, "$what: stands at $spot")
                val way = if (step.move != 0) step.move else step.face
                val drawn =
                    step.find?.columns().orEmpty() + step.props.flatMap { columns(PetSprites.rows(it.prop), it.x) }
                // Turned around, it is mirrored about its middle, as the picture is.
                val inRow = drawn.map { x -> if (way < 0) spot + 13 - x else spot + x }
                assertTrue(
                    inRow.all { it in first..end },
                    "$what: ${step.frame} at $spot draws in $inRow, not $first..$end",
                )
                // Next to it: never further than its own width away.
                assertTrue(drawn.all { it in -PetSprites.SIZE..PetSprites.SIZE + PetPlays.MARGIN }, "$what: $drawn")
            }
        }
    }

    @Test
    fun `without room for the find on either side, there is no play`() {
        FindLook.entries.forEach { find ->
            assertNull(PetPlays.play(find, PetMood.Happy, from = 0, reach = 0))
            assertNull(PetPlays.play(find, PetMood.Happy, from = 3, reach = 6, beyond = 5, before = 5))
        }
    }

    @Test
    fun `the find lies on the side it faces, or with room on the other, and it turns to it`() {
        FindLook.entries.forEach { find ->
            val ahead = assertNotNull(PetPlays.play(find, PetMood.Happy, from = 0, reach = 40))
            assertTrue(ahead.dropLast(1).filter { it.move == 0 }.all { it.face == 1 }, "$find")
            val behind = assertNotNull(PetPlays.play(find, PetMood.Happy, from = 40, reach = 40))
            assertTrue(behind.dropLast(1).filter { it.move == 0 }.all { it.face == -1 }, "$find")
        }
    }

    @Test
    fun `it appears lying by its side and is put down there again before it is gone`() {
        FindLook.entries.forEach { find ->
            val script = assertNotNull(PetPlays.play(find, PetMood.Happy, from = 0, reach = 40))
            val lying = PetFindAt(find, 14, 6)
            assertEquals(lying, script.first().find, "$find")
            assertEquals(lying, script[script.lastIndex - 1].find, "$find")
            assertNull(script.last().find, "$find")
        }
    }

    @Test
    fun `lively it hops for joy, resting it plays calmly`() {
        FindLook.entries.forEach { find ->
            val lively = assertNotNull(PetPlays.play(find, PetMood.Happy, from = 0, reach = 40))
            // All but the moonstone, which it gazes at quietly.
            assertEquals(find != FindLook.MoonStone, lively.any { it.frame == PetFrame.Hop }, "$find")
            val calm = assertNotNull(PetPlays.play(find, PetMood.Resting, from = 0, reach = 40))
            assertTrue(calm.none { it.frame == PetFrame.Hop }, "$find")
            assertEquals(PetFrame.Drowsy, calm.last().frame)
        }
    }

    private fun play(
        find: FindLook,
        from: Int = 0,
        reach: Int = 40,
        walks: Boolean = true,
        dark: Boolean = false,
        seed: Int = 0,
    ) = assertNotNull(
        PetPlays.play(find, PetMood.Happy, from, reach, walks = walks, dark = dark, random = Random(seed)),
    )

    private fun List<PetStep>.props() = flatMap { step -> step.props.map { it.prop } }

    @Test
    fun `the shell - held to its ear, it listens, little waves floating up`() {
        val script = play(FindLook.Shell)
        assertTrue(script.any { it.find?.hold == FindHold.Face && it.frame == PetFrame.Happy })
        assertTrue(script.count { step -> step.props.any { it.prop == PetProp.Wave } } >= 4)
        // They rise.
        val heights = script.mapNotNull { step -> step.props.filter { it.prop == PetProp.Wave }.minOfOrNull { it.y } }
        assertTrue(heights.distinct().size >= 3, "$heights")
    }

    @Test
    fun `the leaf - tossed up, it zigzags down, and it catches it or wears it as a hat`() {
        val ends =
            (0..20).map { seed ->
                val script = play(FindLook.Leaf, seed = seed)
                val leaf = script.mapNotNull { it.find }
                // Up over its head, then down from side to side, turning.
                assertTrue(leaf.any { it.y <= -12 })
                val falling = script.filter { it.frame == PetFrame.LookAbove }.mapNotNull { it.find }
                assertTrue(falling.zipWithNext().count { (a, b) -> a.x != b.x && a.turn != b.turn } >= 3)
                leaf.any { it.hold == FindHold.Head }
            }
        assertTrue(true in ends && false in ends, "$ends")
    }

    @Test
    fun `the star piece - on its nose, it spins, twinkling`() {
        val script = play(FindLook.StarPiece)
        val spinning = script.filter { it.find?.hold == FindHold.Head && it.frame == PetFrame.LookAbove }
        assertEquals(setOf(0, 1, 2, 3), spinning.mapNotNull { it.find?.turn }.toSet())
        assertTrue(PetProp.Sparkle in script.props() && PetProp.SparkleOther in script.props())
    }

    @Test
    fun `the cartridge - it blows into it, then a beep and happy pixels`() {
        val script = play(FindLook.Cartridge)
        assertEquals(
            3,
            script.count { step ->
                step.frame == PetFrame.Blink &&
                    step.props.any { it.prop == PetProp.Puff }
            },
        )
        val beep = script.indexOfFirst { step -> step.props.any { it.prop == PetProp.Note } }
        assertTrue(beep > script.indexOfLast { step -> step.props.any { it.prop == PetProp.Puff } })
        assertTrue(PetProp.Pixels in script.props())
    }

    @Test
    fun `the pebble - kicked, it runs after it and brings it back, where it has room`() {
        val script = play(FindLook.Pebble)
        val there = script.filter { it.move == 1 }
        val back = script.filter { it.move == -1 }
        assertTrue(there.isNotEmpty() && there.size == back.size)
        // It runs only after the pebble has landed, and carries it back in its mouth.
        assertTrue(back.all { it.find?.hold == FindHold.Face })
        // Without room to run, or where it may not walk, it kicks it up and it lands where it lay.
        listOf(play(FindLook.Pebble, reach = PetPlays.MARGIN), play(FindLook.Pebble, walks = false)).forEach { still ->
            assertTrue(still.none { it.move != 0 })
            assertTrue(still.any { (it.find?.y ?: 6) < 3 })
        }
        // At the end of its lane it kicks it the other way, and runs that way.
        assertTrue(play(FindLook.Pebble, from = 40).any { it.move == -1 })
    }

    @Test
    fun `the feather - it tickles itself, grinning, and sneezes`() {
        val script = play(FindLook.Feather)
        assertTrue(script.count { it.frame == PetFrame.Grin } >= 3)
        val sneeze = script.indexOfFirst { step -> step.props.any { it.prop == PetProp.Sneeze } }
        assertEquals(PetFrame.Squint, script[sneeze - 1].frame)
    }

    @Test
    fun `the acorn - it nibbles it, buries it and digs it up again`() {
        val script = play(FindLook.Acorn)
        assertTrue(script.count { it.frame == PetFrame.Munch || it.frame == PetFrame.MunchDown } >= 4)
        val sunk = script.map { it.find?.sunk }
        val buried = sunk.indexOfFirst { it == null }
        assertTrue(sunk.subList(0, buried).any { it == FindSprites.SIZE })
        assertTrue(sunk.drop(buried).any { it != null && it > 0 })
        assertTrue(script.drop(buried).any { step -> step.props.any { it.prop == PetProp.Mound } })
        assertEquals(0, script[script.lastIndex - 1].find?.sunk)
    }

    @Test
    fun `the key - it turns it in the air, the lock clicks open and a heart pops up`() {
        val script = play(FindLook.Key)
        assertEquals(setOf(0, 1, 2, 3), script.mapNotNull { it.find?.turn }.toSet())
        val open = script.indexOfFirst { step -> step.props.any { it.prop == PetProp.LockOpen } }
        assertTrue(open > script.indexOfFirst { step -> step.props.any { it.prop == PetProp.Lock } })
        assertTrue(script.drop(open).any { step -> step.props.any { it.prop == PetProp.Heart } })
    }

    @Test
    fun `the moonstone - it gazes at it as it glows softly, brighter at night`() {
        val day = play(FindLook.MoonStone).props()
        val night = play(FindLook.MoonStone, dark = true).props()
        assertTrue(PetProp.Glow in day && PetProp.GlowBright !in day)
        assertTrue(PetProp.GlowBright in night)
        assertTrue(night.count { it == PetProp.Glow || it == PetProp.GlowBright } > day.count { it == PetProp.Glow })
    }

    @Test
    fun `the snow crystal - it melts in its paws, it blows on it, and snowflakes fall`() {
        val script = play(FindLook.SnowCrystal)
        val melted = script.indexOfFirst { step -> step.props.any { it.prop == PetProp.Melted } }
        val blown = script.indexOfFirst { step -> step.props.any { it.prop == PetProp.Puff } }
        val flakes = script.indexOfFirst { step -> step.props.any { it.prop == PetProp.Flake } }
        assertTrue(melted in 0 until blown && blown < flakes, "$melted, $blown, $flakes")
        // Whole again as the flakes fall, and they fall.
        assertNotNull(script[flakes].find)
        val snow = setOf(PetProp.Flake, PetProp.FlakeOther)
        val falling = script.mapNotNull { step -> step.props.filter { it.prop in snow }.maxOfOrNull { it.y } }
        assertTrue(falling.zipWithNext().all { (a, b) -> b > a }, "$falling")
    }
}

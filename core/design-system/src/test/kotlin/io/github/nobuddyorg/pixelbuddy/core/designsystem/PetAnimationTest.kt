package io.github.nobuddyorg.pixelbuddy.core.designsystem

import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PetAnimationTest {
    private val scripts =
        PetMood.entries.flatMap { mood -> listOf(true, false).map { hello -> Triple(mood, hello, true) } }

    @Test
    fun `every script ends within seconds, and no frame flickers`() {
        scripts.forEach { (mood, hello, motion) ->
            val script = PetAnimation.script(mood, hello, motion)

            assertTrue(script.isNotEmpty(), "$mood")
            assertTrue(script.sumOf { it.millis } <= PetAnimation.MAX_SCRIPT_MILLIS, "$mood, hello $hello")
            assertTrue(script.all { it.millis >= PetAnimation.MIN_STEP_MILLIS }, "$mood, hello $hello")
        }
    }

    @Test
    fun `without motion the pet holds still, and a hello is one picture`() {
        PetMood.entries.forEach { mood ->
            assertEquals(emptyList(), PetAnimation.script(mood, hello = false, motion = false))
        }
        assertEquals(
            listOf(PetStep(PetFrame.Happy, PetAnimation.HELLO_MILLIS, hello = true)),
            PetAnimation.script(PetMood.Happy, hello = true, motion = false),
        )
        assertEquals(
            listOf(PetStep(PetFrame.Peek, PetAnimation.HELLO_MILLIS, hello = true)),
            PetAnimation.script(PetMood.Sleepy, hello = true, motion = false),
        )
    }

    @Test
    fun `awake it hops twice to say hello, then shows happy eyes`() {
        val hello = PetAnimation.script(PetMood.Happy, hello = true, motion = true).takeWhile { it.hello }

        assertEquals(listOf(PetFrame.Hop, PetFrame.Rest, PetFrame.Hop, PetFrame.Happy), hello.map { it.frame })
        assertEquals(hello.map { it.frame }, charging.takeWhile { it.hello }.map { it.frame })
    }

    private val charging = PetAnimation.script(PetMood.Charging, hello = true, motion = true)

    @Test
    fun `asleep, tired or resting it doesn't hop for a hello`() {
        listOf(PetMood.Sleepy, PetMood.Tired, PetMood.Resting, PetMood.Dizzy).forEach { mood ->
            val hello = PetAnimation.script(mood, hello = true, motion = true).takeWhile { it.hello }
            assertTrue(hello.none { it.frame == PetFrame.Hop }, "$mood")
        }
        val sleepy = PetAnimation.script(PetMood.Sleepy, hello = true, motion = true)
        assertEquals(PetFrame.Peek, sleepy.first().frame)
        // Asleep it sleeps on: never happy eyes or a hop.
        assertTrue(sleepy.none { it.frame == PetFrame.Happy || it.frame == PetFrame.Hop })
    }

    @Test
    fun `only the hello shows the bubble, and it comes first`() {
        scripts.forEach { (mood, hello, motion) ->
            val script = PetAnimation.script(mood, hello, motion)
            val greeting = script.takeWhile { it.hello }
            assertEquals(hello, greeting.isNotEmpty(), "$mood")
            assertTrue(script.drop(greeting.size).none { it.hello }, "$mood")
        }
    }

    @Test
    fun `each mood rests on its own picture, which its script shows too`() {
        assertEquals(PetFrame.Rest, PetAnimation.rest(PetMood.Happy))
        assertEquals(PetFrame.Sleep, PetAnimation.rest(PetMood.Sleepy))
        assertEquals(PetFrame.Drowsy, PetAnimation.rest(PetMood.Resting))
        assertEquals(PetFrame.Tired, PetAnimation.rest(PetMood.Tired))
        assertEquals(PetFrame.Charging, PetAnimation.rest(PetMood.Charging))
        PetMood.entries.forEach { mood ->
            val script = PetAnimation.script(mood, hello = false, motion = true)
            assertTrue(script.any { it.frame == PetAnimation.rest(mood) }, "$mood")
            assertFalse(script.any { it.hello }, "$mood")
        }
    }

    // Walks (#94)

    private fun walk(
        mood: PetMood = PetMood.Happy,
        from: Int = 0,
        reach: Int = 100,
        seed: Int = 1,
    ) = PetAnimation.walk(mood, from, reach, Random(seed))

    /** Where a walk from [from] ends, and every spot on the way. */
    private fun spots(
        from: Int,
        steps: List<PetStep>,
    ) = steps.runningFold(from) { at, step -> at + step.move }

    @Test
    fun `scripts with the longest walk still end within seconds, and no step flickers`() {
        PetMood.entries.forEach { mood ->
            listOf(true, false).forEach { hello ->
                repeat(20) { seed ->
                    // Far from both ends, so it may walk as far as it ever does.
                    val script = PetAnimation.script(mood, hello, true, from = 500, reach = 1_000, Random(seed))
                    assertTrue(script.sumOf { it.millis } <= PetAnimation.MAX_SCRIPT_MILLIS, "$mood, hello $hello")
                    assertTrue(script.all { it.millis >= PetAnimation.MIN_STEP_MILLIS }, "$mood, hello $hello")
                }
            }
        }
    }

    @Test
    fun `awake it walks a few pixels to a new spot in its lane, one pixel a step, then stands`() {
        repeat(50) { seed ->
            listOf(0, 7, 40).forEach { from ->
                val steps = walk(from = from, reach = 40, seed = seed)
                val path = spots(from, steps)
                val distance = kotlin.math.abs(path.last() - from)

                assertTrue(distance in PetAnimation.MIN_WALK..PetAnimation.HAPPY_WALK, "$from: $distance")
                assertTrue(path.all { it in 0..40 }, "$path")
                assertTrue(steps.all { kotlin.math.abs(it.move) == 1 && it.millis == PetAnimation.HAPPY_PACE })
                // One way only, its paws taking turns.
                assertEquals(1, steps.map { it.move }.toSet().size)
                steps.forEachIndexed { i, step ->
                    assertEquals(if (i % 2 == 0) PetFrame.Walk else PetFrame.WalkStep, step.frame)
                }
            }
        }
        // At an end of its lane it can only walk back.
        assertTrue(walk(from = 40, reach = 40).all { it.move == -1 })
        assertTrue(walk(from = 0, reach = 40).all { it.move == 1 })
    }

    @Test
    fun `a spot beyond a lane that got narrower counts as its end`() {
        val steps = walk(from = 300, reach = 40)

        assertTrue(spots(40, steps).all { it in 0..40 })
        assertTrue(steps.all { it.move == -1 })
    }

    @Test
    fun `without room for a walk it stays put`() {
        assertEquals(emptyList(), walk(reach = 0))
        assertEquals(emptyList(), walk(reach = PetAnimation.MIN_WALK - 1))
        assertTrue(walk(reach = PetAnimation.MIN_WALK).isNotEmpty())
    }

    @Test
    fun `asleep, tired or snacking it stays put, resting it only strolls a little, slowly`() {
        listOf(PetMood.Sleepy, PetMood.Tired, PetMood.Charging, PetMood.Dizzy).forEach { mood ->
            assertEquals(emptyList(), walk(mood, from = 50), "$mood")
            val script = PetAnimation.script(mood, hello = true, motion = true, from = 50, reach = 100)
            assertTrue(script.all { it.move == 0 }, "$mood")
        }
        repeat(20) { seed ->
            val stroll = walk(PetMood.Resting, from = 50, seed = seed)
            assertTrue(stroll.size in PetAnimation.MIN_WALK..4, "${stroll.size}")
            assertTrue(stroll.all { it.millis > PetAnimation.HAPPY_PACE })
        }
    }

    @Test
    fun `it walks in its own script, never in the hello, and never without motion`() {
        PetMood.entries.forEach { mood ->
            listOf(true, false).forEach { hello ->
                val script = PetAnimation.script(mood, hello, motion = true, from = 50, reach = 100)
                assertTrue(script.filter { it.hello }.all { it.move == 0 }, "$mood")
                // It ends standing on its mood's still picture.
                assertEquals(0, script.last().move, "$mood")
                assertTrue(
                    PetAnimation.script(mood, hello, motion = false, from = 50, reach = 100).all { it.move == 0 },
                )
            }
        }
        assertTrue(
            PetAnimation.script(PetMood.Happy, hello = false, motion = true, from = 0, reach = 100).any {
                it.move !=
                    0
            },
        )
    }

    // Every few seconds while home is on screen

    @Test
    fun `between scripts it rests 2 to 5 seconds`() {
        val pauses = (0 until 500).map { PetAnimation.pause(Random(it)) }

        assertTrue(pauses.all { it in 2_000L..5_000L }, "${pauses.min()}..${pauses.max()}")
        // Not always the same.
        assertTrue(pauses.toSet().size > 100)
    }

    private fun idles(
        mood: PetMood,
        from: Int = 50,
        reach: Int = 100,
    ) = (0 until 300).map { PetAnimation.idle(mood, from, reach, Random(it)) }

    @Test
    fun `each idle script is short, steady and ends on something other than the still frame`() {
        PetMood.entries.forEach { mood ->
            idles(mood).forEach { script ->
                assertTrue(script.isNotEmpty(), "$mood")
                assertTrue(script.sumOf { it.millis } <= PetAnimation.MAX_SCRIPT_MILLIS, "$mood")
                assertTrue(script.all { it.millis >= PetAnimation.MIN_STEP_MILLIS }, "$mood")
                assertTrue(script.none { it.hello }, "$mood")
                // So the pause after it is all the still time there is.
                val last = script.last()
                assertTrue(last.frame != PetAnimation.rest(mood) || last.turned, "$mood: $script")
            }
        }
    }

    @Test
    fun `the still frame never shows longer than the longest pause`() {
        PetMood.entries.forEach { mood ->
            listOf(true, false).forEach { hello ->
                val scripts = idles(mood) + listOf(PetAnimation.script(mood, hello, true, from = 50, reach = 100))
                scripts.forEach { script ->
                    script.filter { it.frame == PetAnimation.rest(mood) && !it.turned }.forEach {
                        assertTrue(it.millis <= PetAnimation.MAX_PAUSE_MILLIS, "$mood: $it")
                    }
                }
            }
        }
        PetMood.entries.forEach { mood ->
            val last = PetAnimation.script(mood, hello = false, motion = true).last()
            assertTrue(last.frame != PetAnimation.rest(mood), "$mood")
        }
    }

    @Test
    fun `awake it sometimes walks, but not every time, and blinks, looks around and hops otherwise`() {
        val happy = idles(PetMood.Happy)
        val walks = happy.count { script -> script.any { it.move != 0 } }

        assertTrue(walks in 60..140, "$walks of ${happy.size}")
        val frames = happy.flatten().map { it.frame }.toSet()
        assertTrue(setOf(PetFrame.Blink, PetFrame.Look, PetFrame.Hop, PetFrame.Walk).all { it in frames }, "$frames")
        // It looks both ways.
        assertTrue(happy.flatten().any { it.frame == PetFrame.Look && it.turned })
        assertTrue(happy.flatten().any { it.frame == PetFrame.Look && !it.turned })
        // Its walks stay in its lane.
        happy.forEach { script -> assertTrue(spots(50, script).all { it in 0..100 }) }
    }

    @Test
    fun `asleep, tired or snacking it never walks in an idle script either`() {
        listOf(PetMood.Sleepy, PetMood.Tired, PetMood.Charging, PetMood.Dizzy).forEach { mood ->
            assertTrue(idles(mood).flatten().all { it.move == 0 }, "$mood")
        }
        // Resting it strolls now and then, slowly and only a little.
        val strolls = idles(PetMood.Resting).filter { script -> script.any { it.move != 0 } }
        assertTrue(strolls.isNotEmpty() && strolls.size < 150, "${strolls.size}")
        assertTrue(strolls.all { it.size <= 4 })
    }

    @Test
    fun `asleep it breathes, now and then turns over or peeks, resting it breathes and blinks`() {
        val sleepy = idles(PetMood.Sleepy).flatten()
        assertTrue(sleepy.any { it.frame == PetFrame.SleepBreath })
        assertTrue(sleepy.any { it.turned })
        assertTrue(sleepy.any { it.frame == PetFrame.Peek })
        assertTrue(sleepy.none { it.frame == PetFrame.Happy || it.frame == PetFrame.Hop })

        val resting = idles(PetMood.Resting).flatten().map { it.frame }.toSet()
        assertTrue(PetFrame.DrowsyBreath in resting && PetFrame.Blink in resting)
        assertTrue(idles(PetMood.Tired).flatten().none { it.frame == PetFrame.Walk })
        assertTrue(idles(PetMood.Charging).all { script -> script.any { it.frame == PetFrame.Chew } })
    }

    @Test
    fun `snacking it takes a bolt to its mouth, chews slowly and takes the next, most of the time it is shown`() {
        val snack = setOf(PetFrame.Charging, PetFrame.Take, PetFrame.Bite, PetFrame.Chew, PetFrame.ChewOther)
        val awake = charging.dropWhile { it.hello }
        val idle = PetAnimation.idle(PetMood.Charging)
        listOf(awake, idle).forEach { steps ->
            assertTrue(steps.all { it.frame in snack && it.move == 0 }, "$steps")
            // Never quick: a calm munch, not a flicker.
            assertTrue(steps.all { it.millis >= 300 }, "$steps")
            assertEquals(PetFrame.Take, steps.first().frame)
            // Ends chewing: the pause after it, a fresh bolt waiting, is the only still time.
            assertEquals(PetFrame.ChewOther, steps.last().frame)
        }
        assertEquals(3, awake.count { it.frame == PetFrame.Bite })
        assertEquals(2, idle.count { it.frame == PetFrame.Bite })
        // Each bolt goes to its cheek, then its mouth, and is chewed twice, the mouth wider and back.
        val bolt = listOf(PetFrame.Take, PetFrame.Bite, PetFrame.Chew, PetFrame.ChewOther, PetFrame.Chew)
        assertEquals(bolt + PetFrame.ChewOther, idle.take(6).map { it.frame })
        // An idle munch lasts longer than the longest pause between them.
        assertTrue(idle.sumOf { it.millis } >= 4_000, "${idle.sumOf { it.millis }}")
    }

    // Shaken, it gets angry

    @Test
    fun `shaken it stomps one way and back, shouting, then glares`() {
        val angry = PetAnimation.angry(motion = true, from = 0, reach = 20)

        assertTrue(angry.all { it.shout && !it.hello })
        assertEquals(PetFrame.Angry, angry.last().frame)
        val stomps = angry.dropLast(1)
        assertEquals(
            List(PetAnimation.STOMPS) {
                listOf(PetFrame.Stomp, PetFrame.StompOther)
            }.flatten(),
            stomps.map { it.frame },
        )
        // Room on the right: there and back to where it stood.
        assertEquals(List(PetAnimation.STOMPS) { 1 } + List(PetAnimation.STOMPS) { -1 }, stomps.map { it.move })
        assertEquals(0, angry.sumOf { it.move })
        assertTrue(angry.sumOf { it.millis } <= PetAnimation.MAX_SCRIPT_MILLIS)
        assertTrue(angry.all { it.millis >= PetAnimation.MIN_STEP_MILLIS })
    }

    @Test
    fun `at the end of its lane it stomps back first, without room on the spot`() {
        val atEnd = PetAnimation.angry(motion = true, from = 20, reach = 20)
        assertEquals(-1, atEnd.first().move)

        val noRoom = PetAnimation.angry(motion = true, from = 0, reach = 0)
        assertTrue(noRoom.all { it.move == 0 })
        // It turns about while stomping on the spot.
        assertTrue(noRoom.any { it.turned } && noRoom.any { !it.turned })
    }

    @Test
    fun `without motion it is only angry, with its word`() {
        val still = PetAnimation.angry(motion = false)

        assertEquals(listOf(PetFrame.Angry), still.map { it.frame })
        assertTrue(still.single().shout)
    }

    // Cared for

    private val cares =
        PetCare.entries.flatMap { care ->
            PetMood.entries.flatMap { mood -> listOf(true, false).map { motion -> Triple(care, mood, motion) } }
        }

    @Test
    fun `every care ends within seconds on a heart, and no frame flickers`() {
        cares.forEach { (care, mood, motion) ->
            listOf(0 to 0, 0 to 40, 40 to 40, 20 to 40).forEach { (from, reach) ->
                val script = PetAnimation.care(care, mood, motion, from, reach)

                val what = "$care, $mood, motion $motion, from $from of $reach"
                assertTrue(script.isNotEmpty(), what)
                assertTrue(script.sumOf { it.millis } <= PetAnimation.MAX_SCRIPT_MILLIS, what)
                assertTrue(script.all { it.millis >= PetAnimation.MIN_STEP_MILLIS }, what)
                assertTrue(script.last().heart, what)
                assertTrue(script.none { it.hello || it.shout }, what)
            }
        }
    }

    @Test
    fun `without motion a care is one picture with a heart`() {
        PetCare.entries.forEach { care ->
            assertEquals(
                listOf(PetStep(PetFrame.Happy, PetAnimation.HELLO_MILLIS, heart = true)),
                PetAnimation.care(care, PetMood.Happy, motion = false, from = 0, reach = 40),
            )
            assertEquals(
                listOf(PetStep(PetFrame.Peek, PetAnimation.HELLO_MILLIS, heart = true)),
                PetAnimation.care(care, PetMood.Sleepy, motion = false),
            )
        }
    }

    @Test
    fun `fed it looks at the treat, hops, takes it to its mouth and chews`() {
        val frames = PetAnimation.care(PetCare.Feed, PetMood.Happy, motion = true).map { it.frame }

        assertEquals(
            listOf(PetFrame.Treat, PetFrame.Hop, PetFrame.Rest, PetFrame.Hop, PetFrame.TreatBite, PetFrame.Chew),
            frames.take(6),
        )
        assertEquals(PetFrame.Happy, frames.last())
    }

    @Test
    fun `petted a brush strokes it, again and again, as it purrs, with a heart all along`() {
        val script = PetAnimation.care(PetCare.Pet, PetMood.Happy, motion = true)

        assertTrue(script.all { it.heart })
        val strokes = script.dropLast(1).map { it.frame }
        assertTrue(strokes.count { it == PetFrame.Purr } >= 2)
        assertEquals(strokes.size / 2, strokes.count { it == PetFrame.Brush })
        assertTrue(strokes.zipWithNext().all { (a, b) -> a != b })
        assertEquals(PetFrame.Happy, script.last().frame)
    }

    @Test
    fun `playing it watches the ball bounce, then dashes after it and comes back`() {
        val script = PetAnimation.care(PetCare.Play, PetMood.Happy, motion = true, from = 10, reach = 40)

        assertEquals(PetFrame.BallUp, script.first().frame)
        assertTrue(PetFrame.BallDown in script.map { it.frame })
        val dash = script.filter { it.move != 0 }
        assertEquals(2 * PetAnimation.DASH, dash.size)
        // Towards the side with more room, and back to where it was.
        assertEquals(1, dash.first().move)
        assertEquals(0, dash.sumOf { it.move })
        assertTrue(dash.all { it.millis == PetAnimation.MIN_STEP_MILLIS })
    }

    @Test
    fun `at the end of its lane it dashes back first, a short lane only as far as there is room`() {
        val back = PetAnimation.care(PetCare.Play, PetMood.Happy, motion = true, from = 40, reach = 40)
        assertEquals(-1, back.first { it.move != 0 }.move)

        val short = PetAnimation.care(PetCare.Play, PetMood.Happy, motion = true, from = 0, reach = 5)
        assertEquals(10, short.count { it.move != 0 })
        assertTrue(PetAnimation.care(PetCare.Play, PetMood.Happy, motion = true, reach = 2).none { it.move != 0 })
    }

    @Test
    fun `resting or tired it is cared for calmly - no hops and no dash`() {
        listOf(PetMood.Resting, PetMood.Tired, PetMood.Dizzy).forEach { mood ->
            PetCare.entries.forEach { care ->
                val script = PetAnimation.care(care, mood, motion = true, from = 0, reach = 40)
                assertTrue(script.none { it.frame == PetFrame.Hop || it.move != 0 }, "$care, $mood")
            }
        }
        assertTrue(PetAnimation.care(PetCare.Feed, PetMood.Charging, motion = true).any { it.frame == PetFrame.Hop })
    }

    @Test
    fun `asleep a care wakes it for a moment - cared for calmly, it grows drowsy again`() {
        val shows =
            mapOf(
                PetCare.Feed to PetFrame.Treat,
                PetCare.Pet to PetFrame.Brush,
                PetCare.Play to PetFrame.BallUp,
            )
        PetCare.entries.forEach { care ->
            val script = PetAnimation.care(care, PetMood.Sleepy, motion = true, from = 0, reach = 40)
            val frames = script.map { it.frame }

            // It peeks, opens its eyes, and the treat, the brush or the ball shows.
            assertEquals(listOf(PetFrame.Peek, PetFrame.Rest), frames.take(2), "$care")
            assertTrue(shows.getValue(care) in frames, "$care: $frames")
            // Calmly: no hops and no dash.
            assertTrue(script.none { it.frame == PetFrame.Hop || it.move != 0 }, "$care")
            // A heart, then drowsy again, so it sleeps on.
            assertTrue(script.any { it.heart && it.frame == PetFrame.Happy }, "$care")
            assertEquals(PetFrame.Drowsy, frames.last(), "$care")
        }
    }

    // Dizzy

    private val spinning = setOf(PetFrame.Dizzy, PetFrame.DizzyQuarter, PetFrame.DizzyHalf, PetFrame.DizzyThreeQuarters)

    private fun dizzyScripts(dizziness: Int) =
        listOf(PetAnimation.script(PetMood.Dizzy, false, true, from = 10, reach = 40, dizziness = dizziness)) +
            List(60) { PetAnimation.idle(PetMood.Dizzy, 10, 40, Random(it), dizziness) }

    @Test
    fun `dizzy it wobbles from side to side where it stands, its spiral eyes turning, upright at the end`() {
        assertEquals(PetFrame.Dizzy, PetAnimation.rest(PetMood.Dizzy))
        (1..PetAnimation.MAX_DIZZINESS).forEach { dizziness ->
            dizzyScripts(dizziness).forEach { script ->
                assertTrue(script.all { it.frame in spinning && it.move == 0 }, "$dizziness: $script")
                assertTrue(script.sumOf { it.millis } <= PetAnimation.MAX_SCRIPT_MILLIS, "$dizziness")
                assertTrue(script.all { it.millis >= PetAnimation.MIN_STEP_MILLIS }, "$dizziness")
                assertTrue(script.last().frame != PetFrame.Dizzy, "$dizziness: $script")
                // A pixel a step, never further than how dizzy it is, back where it stood at the end.
                val shifts = listOf(0) + script.map { it.shift } + 0
                assertTrue(shifts.zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) <= 1 }, "$shifts")
                assertTrue(shifts.all { kotlin.math.abs(it) <= dizziness }, "$dizziness: $shifts")
                assertTrue(shifts.any { it > 0 } && shifts.any { it < 0 }, "$dizziness: $shifts")
                // Leaning the way it tips.
                assertTrue(script.all { it.turned == it.shift < 0 }, "$script")
            }
        }
    }

    @Test
    fun `its wobble is unsteady, and the dizzier the further and the faster`() {
        val wobble = PetAnimation.wobble(dizziness = 3, swings = 6, random = Random(7))
        // Not a beat: its steps take different times, and its swings go different ways and lengths.
        assertTrue(wobble.map { it.millis }.distinct().size > wobble.size / 2, "$wobble")
        val furthest = (1..PetAnimation.MAX_DIZZINESS).map { d -> List(30) { PetAnimation.wobble(d, 4, Random(it)) } }
        assertEquals(listOf(1, 2, 3), furthest.map { w -> w.flatten().maxOf { kotlin.math.abs(it.shift) } })
        assertTrue(furthest[2].any { w -> w.map { kotlin.math.abs(it.shift) }.toSet().containsAll(listOf(1, 3)) })
        assertTrue(PetAnimation.wobblePace(1) > PetAnimation.wobblePace(2))
        assertTrue(PetAnimation.wobblePace(2) > PetAnimation.wobblePace(3))

        fun average(dizziness: Int) = furthest[dizziness - 1].flatten().map { it.millis }.average()
        assertTrue(average(1) > average(2) && average(2) > average(3))
    }

    @Test
    fun `a dizziness out of range counts as the nearest one`() {
        assertEquals(
            PetAnimation.idle(PetMood.Dizzy, random = Random(1), dizziness = PetAnimation.MAX_DIZZINESS),
            PetAnimation.idle(PetMood.Dizzy, random = Random(1), dizziness = 9),
        )
        assertEquals(
            PetAnimation.idle(PetMood.Dizzy, random = Random(1), dizziness = 1),
            PetAnimation.idle(PetMood.Dizzy, random = Random(1), dizziness = 0),
        )
    }
}

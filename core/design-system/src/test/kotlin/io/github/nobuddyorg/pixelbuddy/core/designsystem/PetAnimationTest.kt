package io.github.nobuddyorg.pixelbuddy.core.designsystem

import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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

    private fun PetStep.has(prop: PetProp) = props.any { it.prop == prop }

    private val balls = setOf(PetProp.Ball, PetProp.BallQuarter, PetProp.BallHalf, PetProp.BallThreeQuarters)

    private fun PetStep.ball() =
        props.singleOrNull { it.prop in balls || it.prop == PetProp.BallFlat || it.prop == PetProp.BallHeld }

    @Test
    fun `fed a drumstick drops by its side - it takes it to its mouth, bites and chews, twice, down to the bone`() {
        val script = PetAnimation.care(PetCare.Feed, PetMood.Happy, motion = true)

        // It falls, and its eyes follow it down.
        val falling = script.takeWhile { it.frame == PetFrame.LookUp }
        assertTrue(falling.size >= 3 && falling.all { it.has(PetProp.Drumstick) })
        assertEquals(falling.map { it.props.single().y }.sorted(), falling.map { it.props.single().y })
        assertEquals(2, script.count { it.frame == PetFrame.Hop && it.has(PetProp.Drumstick) })
        // One thing at a time: the drumstick, then less of it, then the bone.
        assertTrue(script.all { it.props.size <= 1 })
        val shown = script.mapNotNull { it.props.singleOrNull()?.prop }.filter { it != PetProp.BoneTurned }
        assertEquals(
            listOf(PetProp.Drumstick, PetProp.DrumstickHeld, PetProp.DrumstickBitten, PetProp.Bone),
            shown.distinct(),
        )
        // A bite: mouth wide open with the meat in it, then down on it, the drumstick going down with its head.
        val eating = script.filter { it.frame == PetFrame.Munch || it.frame == PetFrame.MunchDown }
        val atMouth = eating.minOf { it.props.single().x }
        val bites =
            eating.zipWithNext().filter { (a, b) ->
                a.frame == PetFrame.Munch && b.frame == PetFrame.MunchDown && a.props.single().x <= atMouth + 1 &&
                    b.props.single() == a.props.single().copy(y = a.props.single().y + 1)
            }
        assertEquals(
            listOf(PetProp.DrumstickHeld, PetProp.DrumstickBitten),
            bites.map {
                it.first.props
                    .single()
                    .prop
            },
        )
        // Then it chews, mouth open and shut, what is left held away from its mouth.
        val chewing = eating.filter { it.props.single().x > atMouth + 1 }
        assertEquals(2 * 2 * PetAnimation.CHEWS, chewing.size)
        assertTrue(chewing.zipWithNext().count { (a, b) -> a.frame != b.frame } >= chewing.size - 2)
        assertEquals(setOf(PetProp.DrumstickBitten, PetProp.Bone), chewing.map { it.props.single().prop }.toSet())
        assertEquals(PetStep(PetFrame.Happy, PetAnimation.HELLO_MILLIS, heart = true, face = 1), script.last())
    }

    @Test
    fun `what it throws or kicks away flies off the screen, however far its edge is`() {
        listOf(0, 10, 60, 140, 400).forEach { edge ->
            val fed = PetAnimation.care(PetCare.Feed, PetMood.Happy, motion = true, beyond = edge)
            val headed = PetAnimation.care(PetCare.Play, PetMood.Resting, motion = true, beyond = edge)
            val kicked =
                PetAnimation.care(PetCare.Play, PetMood.Happy, motion = true, from = 0, reach = 40, beyond = edge)
            val back =
                PetAnimation.care(PetCare.Play, PetMood.Happy, motion = true, from = 40, reach = 40, before = edge)
            listOf(fed, headed, kicked, back).forEach { script ->
                val flying = script.filter { it.props.isNotEmpty() }.takeLast(6)
                val places = flying.map { it.props.single() }
                // Away and up, step by step, the pet looking after it, and gone past the edge at the end.
                assertTrue(places.zipWithNext().all { (a, b) -> b.x > a.x && b.y <= a.y }, "$edge: $places")
                assertTrue(places.last().x >= PetSprites.SIZE + edge + PetAnimation.KICK_MARGIN, "$edge: $places")
                assertTrue(flying.all { it.face != 0 && it.move == 0 }, "$edge")
                // Nothing is left for the heart.
                assertTrue(script.last().heart && script.last().props.isEmpty(), "$edge")
                assertTrue(script.sumOf { it.millis } <= PetAnimation.MAX_SCRIPT_MILLIS, "$edge")
            }
            // The bone turns over and over as it flies.
            val bone = fed.filter { it.has(PetProp.BoneTurned) || it.has(PetProp.Bone) }.takeLast(6)
            assertTrue(bone.zipWithNext().all { (a, b) -> a.props.single().prop != b.props.single().prop }, "$edge")
        }
    }

    @Test
    fun `petted a brush sweeps over its ears, stroke after stroke, as it leans into it - then it shines`() {
        val script = PetAnimation.care(PetCare.Pet, PetMood.Happy, motion = true)

        val brushing = script.takeWhile { it.has(PetProp.Brush) }
        // Under the brush it purrs, its head down; each stroke goes on over its head, and there are a few of them.
        val strokes =
            brushing
                .fold(mutableListOf<MutableList<Int>>()) { all, step ->
                    if (step.frame == PetFrame.Purr) {
                        if (all.isEmpty() || all.last().isEmpty()) all += mutableListOf<Int>()
                        all.last() += step.props.single().x
                    } else if (all.isNotEmpty() && all.last().isNotEmpty()) {
                        all += mutableListOf<Int>()
                    }
                    all
                }.filter { it.isNotEmpty() }
        assertEquals(PetAnimation.STROKES, strokes.size)
        assertTrue(strokes.all { it.size >= 4 && it == it.sorted() && it.toSet().size == it.size }, "$strokes")
        assertTrue(brushing.all { it.frame == PetFrame.Purr || it.frame == PetFrame.Happy })
        assertTrue(brushing.none { it.heart })
        // On its head, wherever that is on its kind (#323).
        assertTrue(brushing.all { it.props.single().onHead })
        // Brushed, it twinkles, with its heart; the last picture is only happy.
        val after = script.drop(brushing.size)
        assertTrue(after.all { it.heart })
        assertTrue(after.any { it.has(PetProp.Sparkle) } && after.any { it.has(PetProp.SparkleOther) })
        assertEquals(PetStep(PetFrame.Happy, PetAnimation.HELLO_MILLIS, heart = true), script.last())
    }

    @Test
    fun `playing the ball lands right by its side and bounces there, lower each time - it fetches it at once (#347)`() {
        val script = PetAnimation.care(PetCare.Play, PetMood.Happy, motion = true, from = 10, reach = 40)

        // The ball is there all along, one ball, turning as it flies, until it is kicked away.
        assertTrue(script.dropLast(1).all { it.ball() != null })
        // It stays where it stands all along, on the side it faces, and faces the ball.
        assertTrue(script.none { it.move != 0 })
        assertTrue(script.all { it.face == 1 })
        val landing = script.takeWhile { it.frame != PetFrame.Hop }
        assertTrue(landing.mapNotNull { step -> step.ball()?.prop }.toSet().containsAll(balls))
        // It lands, flat for a step, a few times, each time on the same spot right by its side and never further
        // away, and the bounces between get lower.
        val landings = landing.indices.filter { landing[it].has(PetProp.BallFlat) }
        assertTrue(landings.size >= 4, "$landings")
        val spot = landings.map { landing[it].ball()!!.x }.toSet().single()
        assertTrue(spot in PetSprites.SIZE - 2..PetSprites.SIZE, "$spot")
        assertTrue(landing.all { it.ball()!!.x <= PetSprites.SIZE }, "$landing")
        val heights = landings.zipWithNext { a, b -> landing.subList(a + 1, b).minOf { it.ball()!!.y } }
        assertEquals(heights.sorted(), heights)
        assertTrue(heights.toSet().size == heights.size, "$heights")
        assertTrue(landing.any { it.frame == PetFrame.LookUp } && landing.any { it.frame == PetFrame.Look })
        // It hops for joy and takes it in its mouth from where it lies, at the mouth of every kind (#323).
        val joy = script.drop(landing.size).takeWhile { it.ball()!!.prop != PetProp.BallHeld }
        assertEquals(2, joy.count { it.frame == PetFrame.Hop })
        val held = script.filter { it.has(PetProp.BallHeld) }
        assertTrue(held.isNotEmpty() && held.all { it.frame == PetFrame.Look })
        assertTrue(held.all { it.ball()!!.x in 0 until PetSprites.SIZE })
        // It drops it by its side, on the same spot, hops, and kicks it away with a paw up.
        val home = script.drop(script.indexOfLast { it.has(PetProp.BallHeld) } + 1)
        assertEquals(2, home.count { it.frame == PetFrame.Hop })
        assertEquals(1, home.count { it.frame == PetFrame.WalkStep })
        val dropped = home.takeWhile { it.frame != PetFrame.WalkStep }.mapNotNull { it.ball() }
        val flat = dropped.filter { it.prop == PetProp.BallFlat }
        assertTrue(flat.isNotEmpty() && flat.all { it.x == spot }, "$dropped")
        assertTrue(dropped.all { it.x in 4..PetSprites.SIZE }, "$dropped")
        assertTrue(script.last().heart && script.last().ball() == null)
    }

    /** Where the ball first lands flat in [script], and which way the pet faces then; null if it lands on its head. */
    private fun landing(script: List<PetStep>): Pair<PetPropAt, Int>? {
        val step = script.first { it.has(PetProp.BallFlat) }
        val ball = step.ball()!!
        return if (ball.onHead) null else ball to step.face
    }

    /** The columns [ball] covers around the picture, as drawn facing right and turned around. */
    private fun columns(ball: PetPropAt): List<IntRange> {
        val width = PetSprites.rows(ball.prop).first().length
        // Turned around, the picture turns about the critter's middle, column 7.
        return listOf(ball.x until ball.x + width, 14 - ball.x - width until 14 - ball.x)
    }

    @Test
    fun `the ball lands by its side wherever it stands, on any screen - on the side it faces or with room (#347)`() {
        val lively = listOf(PetMood.Happy, PetMood.Charging)
        // Lanes of a small phone with large fonts up to a tablet's, and the row's margin past the lane.
        listOf(0, 4, 8, 12, 15, 20, 24, 40, 90, 150, 400).forEach { reach ->
            listOf(0, 1, 4, 7, 8, reach / 2, reach - 8, reach - 7, reach - 1, reach)
                .filter { it in 0..reach }
                .distinct()
                .forEach { from ->
                    listOf(0, 5).forEach { margin ->
                        val beyond = reach - from + margin
                        val before = from + margin
                        PetMood.entries.filter { it != PetMood.Sleepy }.forEach { mood ->
                            val what = "$mood from $from of $reach, margin $margin"
                            val script =
                                PetAnimation.care(PetCare.Play, mood, true, from, reach, beyond, before)
                            val ahead = reach - from
                            val landed = landing(script)
                            assertTrue(script.none { it.move != 0 }, what)
                            assertEquals(mood in lively, script.any { it.frame == PetFrame.Hop }, what)
                            if (landed == null) {
                                // Only where there's no room for it on either side, it lands on its head instead.
                                assertTrue(ahead < PetAnimation.BALL_MARGIN && from < PetAnimation.BALL_MARGIN, what)
                                assertTrue(maxOf(beyond, before) < PetAnimation.BALL_MARGIN, what)
                                return@forEach
                            }
                            val (ball, way) = landed
                            // On the side it faces where its lane has room, else the other.
                            when {
                                ahead >= PetAnimation.BALL_MARGIN -> assertEquals(1, way, what)
                                from >= PetAnimation.BALL_MARGIN -> assertEquals(-1, way, what)
                            }
                            // Right by its side, whichever way it faces.
                            assertTrue(ball.x in PetSprites.SIZE - 2..PetSprites.SIZE, "$what: $ball")
                            // Every time it lands, and until it is kicked, it lies there.
                            val kick = script.indexOfFirst { it.frame == PetFrame.WalkStep }
                            val lying = script.take(kick).filter { it.has(PetProp.BallFlat) }
                            assertTrue(lying.all { it.ball() == ball && it.face == way }, what)
                            // In its lane where that has room; and always on the screen, however it is turned.
                            val lane = if (way > 0) ahead else from
                            val room = maxOf(lane, if (way > 0) beyond else before)
                            columns(ball).forEach { cols ->
                                assertTrue(cols.first >= -room && cols.last < PetSprites.SIZE + room, "$what: $cols")
                                if (lane >= PetAnimation.BALL_MARGIN) {
                                    assertTrue(cols.first >= -lane && cols.last < PetSprites.SIZE + lane, what)
                                }
                            }
                        }
                    }
                }
        }
    }

    @Test
    fun `at either end of its lane, on a wide screen as on a narrow one, the ball lands right by its side (#347)`() {
        fun landed(
            from: Int,
            reach: Int,
        ) = landing(PetAnimation.care(PetCare.Play, PetMood.Happy, motion = true, from = from, reach = reach))!!
        val usual = landed(0, 24)
        assertEquals(1, usual.second)
        // However wide the lane, it lands on the same spot by its side: it doesn't bounce off along a long lane.
        listOf(40, 150, 400).forEach { reach ->
            assertEquals(usual, landed(0, reach))
            assertEquals(usual, landed(reach / 2, reach))
            // At the end of its lane, where there's no room ahead, it lands on the other side, the pet turned to it.
            assertEquals(usual.first to -1, landed(reach, reach))
            assertEquals(usual.first to -1, landed(reach - PetAnimation.BALL_MARGIN + 1, reach))
            // Just enough room ahead is enough.
            assertEquals(usual, landed(reach - PetAnimation.BALL_MARGIN, reach))
        }
    }

    @Test
    fun `asleep the ball still comes down on its head, as before, and it only watches it (#347)`() {
        // The calm scene of a pet without room by its side: on its head.
        val calm = PetAnimation.care(PetCare.Play, PetMood.Resting, motion = true, beyond = 5, before = 5)
        assertTrue(calm.mapNotNull { it.ball() }.all { it.onHead })
        listOf(0 to 0, 0 to 40, 20 to 40, 40 to 40, 0 to 400).forEach { (from, reach) ->
            val what = "$from of $reach"
            // However much room it has, between a peek and growing drowsy again.
            val asleep = PetAnimation.care(PetCare.Play, PetMood.Sleepy, true, from, reach, beyond = 5, before = 5)
            assertEquals(calm, asleep.drop(2).dropLast(1), what)
            val roomy = PetAnimation.care(PetCare.Play, PetMood.Sleepy, true, from, reach, beyond = 50, before = 50)
            assertNull(landing(roomy), what)
            assertTrue(roomy.mapNotNull { it.ball() }.all { it.onHead }, what)
            assertTrue(roomy.none { it.frame == PetFrame.Hop || it.move != 0 }, what)
        }
    }

    @Test
    fun `without room it keeps the ball up on its head, bounce after bounce, and heads it away`() {
        val script = PetAnimation.care(PetCare.Play, PetMood.Happy, motion = true)

        assertTrue(script.none { it.move != 0 })
        // It ducks as the ball lands on its head, and looks up at it in between.
        val landings = script.indices.filter { script[it].has(PetProp.BallFlat) }
        assertTrue(landings.size >= 6, "$landings")
        assertTrue(landings.all { script[it].frame == PetFrame.Purr })
        assertTrue(script.count { it.frame == PetFrame.LookAbove } > landings.size)
        // On its head all along, wherever that is on its kind (#323), until it is gone.
        assertTrue(script.mapNotNull { it.ball() }.all { it.onHead })
        // Lively, it hops and flicks it up again, twice, and jumps as it heads it away.
        assertEquals(3, script.count { it.frame == PetFrame.Hop })
        val calm = PetAnimation.care(PetCare.Play, PetMood.Resting, motion = true)
        assertTrue(calm.none { it.frame == PetFrame.Hop || it.move != 0 })
        assertTrue(calm.any { it.frame == PetFrame.LookAbove })
        // At the end it ducks under the ball and heads it away, looking after it.
        val away = script.dropLast(1).takeLastWhile { it.face == 1 }
        assertEquals(listOf(PetFrame.Purr, PetFrame.Hop), away.take(2).map { it.frame })
        assertTrue(away.drop(2).all { it.frame == PetFrame.LookUp })
    }

    @Test
    fun `washed it is watered, shampooed, scrubbed into foam, rinsed, and shakes itself dry`() {
        val script = PetAnimation.care(PetCare.Wash, PetMood.Happy, motion = true)

        fun PetStep.foam() = props.any { it.prop in setOf(PetProp.Foam, PetProp.FoamOther, PetProp.FoamLittle) }

        fun PetStep.splash() = has(PetProp.Splash) || has(PetProp.SplashOther)
        val water = script.indices.filter { script[it].has(PetProp.Drop) }
        val shampoo = script.indices.filter { script[it].has(PetProp.Blob) }
        val foam = script.indices.filter { script[it].foam() }
        val shaking = script.indices.filter { script[it].splash() }
        // Water, then the shampoo, then the foam, water again over the foam, and then it shakes itself dry.
        assertTrue(water.isNotEmpty() && shampoo.isNotEmpty() && foam.isNotEmpty() && shaking.isNotEmpty())
        val (first, rinse) = water.partition { it < shampoo.first() }
        assertTrue(first.isNotEmpty() && rinse.isNotEmpty(), "$water")
        assertTrue(shampoo.last() < foam.first() && foam.first() < rinse.first(), "$shampoo $foam $rinse")
        assertTrue(rinse.last() < shaking.first())
        // The shampoo comes out of a squeezed bottle, upside down over its head, and falls onto it.
        assertTrue(script.any { it.has(PetProp.BottleSqueezed) && it.has(PetProp.Blob) })
        val blob = shampoo.map { i -> script[i].props.single { it.prop == PetProp.Blob }.y }
        assertEquals(blob.sorted(), blob)
        // Drops only fall, and under them its eyes are squeezed shut once the water is on it.
        assertTrue(water.all { i -> script[i].props.filter { it.prop == PetProp.Drop }.all { it.y <= 0 } })
        assertTrue(water.count { script[it].frame == PetFrame.Squint } >= water.size - 2)
        // Scrubbed: the foam bubbles one way and the other, and a bubble rises from it.
        val scrub = script.filter { it.has(PetProp.Bubble) }
        assertEquals(PetAnimation.SCRUBS, scrub.size)
        assertTrue(scrub.all { it.has(PetProp.Foam) || it.has(PetProp.FoamOther) })
        assertTrue(scrub.zipWithNext().all { (a, b) -> a.props.first().prop != b.props.first().prop })
        // Rinsed, less and less of it, until it is gone.
        val rinsed = rinse.map { i -> script[i] }
        assertTrue(rinsed.any { it.has(PetProp.FoamLittle) } && !rinsed.last().foam())
        // Shaking, it sways from side to side, never further than a pixel, and stays where it is.
        val shake = shaking.map { script[it] }
        assertEquals(PetAnimation.SHAKES, shake.size)
        assertTrue(shake.any { it.shift < 0 } && shake.any { it.shift > 0 } && shake.all { abs(it.shift) <= 1 })
        assertTrue(shake.zipWithNext().all { (a, b) -> a.props.single().prop != b.props.single().prop })
        // Clean, it hops for joy and ends on its heart, with nothing left on it.
        assertEquals(2, script.count { it.frame == PetFrame.Hop })
        assertEquals(PetStep(PetFrame.Happy, PetAnimation.HELLO_MILLIS, heart = true), script.last())
        assertTrue(script.none { it.move != 0 })
    }

    @Test
    fun `tucked in a blanket drops over it - it falls asleep under it, breathes, wakes and pushes it off`() {
        val script = PetAnimation.care(PetCare.TuckIn, PetMood.Happy, motion = true)

        fun PetStep.blanket() = props.singleOrNull { it.prop == PetProp.Blanket }
        val covered = script.takeWhile { it.blanket() != null }
        // It falls onto it, its eyes following it, and settles over its body.
        val falling = covered.takeWhile { it.frame == PetFrame.LookAbove }.map { it.blanket()!!.y }
        assertTrue(falling.size >= 3 && falling == falling.sorted(), "$falling")
        // Under it, it grows drowsy and sleeps, breathing, the blanket lying still over its body.
        val lying =
            covered.filter { it.blanket()!!.x == 0 && it.frame != PetFrame.LookAbove && it.frame != PetFrame.Look }
        assertEquals(1, lying.map { it.blanket() }.toSet().size)
        val sleeping = lying.filter { it.frame == PetFrame.Sleep || it.frame == PetFrame.SleepBreath }
        assertEquals(PetAnimation.NAP_BREATHS, sleeping.size)
        assertTrue(sleeping.zipWithNext().all { (a, b) -> a.frame != b.frame })
        assertTrue(lying.map { it.frame }.containsAll(listOf(PetFrame.Drowsy, PetFrame.Peek, PetFrame.Rest)))
        // Awake again, it pushes it off to its side, and it is gone for the heart.
        val off = covered.takeLastWhile { it.blanket()!!.x > 0 }.map { it.blanket()!!.x }
        assertTrue(off.size >= 3 && off == off.sorted() && off.last() >= PetSprites.SIZE - 4, "$off")
        assertEquals(2, script.count { it.frame == PetFrame.Hop })
        assertEquals(PetStep(PetFrame.Happy, PetAnimation.HELLO_MILLIS, heart = true), script.last())
        assertTrue(script.none { it.move != 0 || it.shift != 0 })
    }

    @Test
    fun `its teeth brushed it grins as the brush goes to and fro - then it gargles, and its teeth shine`() {
        val script = PetAnimation.care(PetCare.Teeth, PetMood.Happy, motion = true)

        fun PetStep.at(prop: PetProp) = props.singleOrNull { it.prop == prop }
        val brushing = script.filter { it.at(PetProp.Toothbrush) != null && it.frame == PetFrame.Grin }
        // To and fro at its mouth, grinning, with froth and a bubble rising.
        assertEquals(PetAnimation.TEETH_STROKES, brushing.size)
        val strokes = brushing.map { it.at(PetProp.Toothbrush)!!.x }
        assertTrue(strokes.zipWithNext().all { (a, b) -> a != b }, "$strokes")
        assertTrue(brushing.all { it.at(PetProp.Froth) != null && it.at(PetProp.Bubble) != null })
        // Then the glass comes to its mouth and it gargles, after the brush is gone.
        val glass = script.indices.filter { script[it].at(PetProp.Glass) != null }
        assertTrue(glass.isNotEmpty() && glass.first() > script.indexOfLast { it.at(PetProp.Toothbrush) != null })
        val gargling = glass.map { script[it].frame }.filter { it == PetFrame.Chew || it == PetFrame.ChewOther }
        assertTrue(gargling.size >= 4 && gargling.zipWithNext().all { (a, b) -> a != b }, "$gargling")
        // Its teeth shine, with its heart, and it hops.
        val after = script.drop(glass.last() + 1)
        assertTrue(after.any { it.frame == PetFrame.Grin && it.heart && it.at(PetProp.Sparkle) != null })
        assertEquals(2, script.count { it.frame == PetFrame.Hop })
        assertEquals(PetStep(PetFrame.Happy, PetAnimation.HELLO_MILLIS, heart = true), script.last())
    }

    @Test
    fun `resting or tired it is cared for calmly - no hops, and where it stands`() {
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
                PetCare.Feed to PetProp.DrumstickBitten,
                PetCare.Pet to PetProp.Brush,
                PetCare.Play to PetProp.Ball,
                PetCare.Wash to PetProp.Foam,
                PetCare.TuckIn to PetProp.Blanket,
                PetCare.Teeth to PetProp.Toothbrush,
            )
        PetCare.entries.forEach { care ->
            val script = PetAnimation.care(care, PetMood.Sleepy, motion = true, from = 0, reach = 40)
            val frames = script.map { it.frame }

            // It peeks, opens its eyes, and the treat, the brush or the ball shows.
            assertEquals(listOf(PetFrame.Peek, PetFrame.Rest), frames.take(2), "$care")
            assertTrue(script.take(2).all { it.props.isEmpty() }, "$care")
            assertTrue(script.any { it.has(shows.getValue(care)) }, "$care")
            // Calmly: no hops, and where it stands.
            assertTrue(script.none { it.frame == PetFrame.Hop || it.move != 0 }, "$care")
            // A heart, then drowsy again, so it sleeps on.
            assertTrue(script.any { it.heart && it.frame == PetFrame.Happy }, "$care")
            assertEquals(PetFrame.Drowsy, frames.last(), "$care")
        }
    }

    @Test
    fun `a care is a little scene - seconds long, in many pictures, nothing leaping about`() {
        PetCare.entries.forEach { care ->
            val script = PetAnimation.care(care, PetMood.Happy, motion = true, from = 0, reach = 40)

            assertTrue(script.sumOf { it.millis } >= 6_000, "$care: ${script.sumOf { it.millis }}")
            // What it shows, picture and props, changes with nearly every step.
            val pictures = script.map { it.frame to it.props }.toSet()
            assertTrue(pictures.size >= 12, "$care: ${pictures.size}")
            // A prop that stays goes on from where it was, half the pet's width a step at most across.
            script.zipWithNext().forEach { (a, b) ->
                a.props.forEach { before ->
                    b.props.filter { it.prop == before.prop }.forEach { after ->
                        assertTrue(abs(after.x - before.x) <= 6, "$care: $before to $after")
                    }
                }
            }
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

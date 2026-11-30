package io.github.nobuddyorg.pixelbuddy.core.designsystem

import org.junit.Test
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
        listOf(PetMood.Sleepy, PetMood.Tired, PetMood.Resting).forEach { mood ->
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
}

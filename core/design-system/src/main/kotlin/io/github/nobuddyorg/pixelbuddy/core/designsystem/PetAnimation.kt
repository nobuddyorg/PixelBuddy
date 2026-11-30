package io.github.nobuddyorg.pixelbuddy.core.designsystem

import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

/**
 * One frame of a pet's script and how long it shows; while [hello], the bubble above the pet shows too. As it shows,
 * the pet steps [move] of its own pixels towards the end of its row (towards the start if negative) and faces that way.
 */
data class PetStep(
    val frame: PetFrame,
    val millis: Long,
    val hello: Boolean = false,
    val move: Int = 0,
)

/**
 * How the pet moves (#94): short scripts that end, never a loop. One plays when home shows, when the mood changes and
 * after a tap; then the pet holds its mood's still frame, so nothing is drawn while home just sits there.
 */
object PetAnimation {
    /** No frame shows shorter: at most about 8 changes a second, mostly one or two. */
    const val MIN_STEP_MILLIS: Long = 120

    /** No script runs longer, a hello included. */
    const val MAX_SCRIPT_MILLIS: Long = 12_000

    /** How long the hello's last frame stays, still or moving. */
    const val HELLO_MILLIS: Long = 1_500

    /** The still frame each mood rests on. */
    fun rest(mood: PetMood): PetFrame =
        when (mood) {
            PetMood.Happy -> PetFrame.Rest
            PetMood.Sleepy -> PetFrame.Sleep
            PetMood.Resting -> PetFrame.Drowsy
            PetMood.Tired -> PetFrame.Tired
            PetMood.Charging -> PetFrame.Charging
        }

    /** A walk goes at least this many of the pet's pixels, so it is a walk and not a twitch. */
    const val MIN_WALK: Int = 3

    /**
     * What plays for [mood], a [hello] first after a tap. Awake, the hello is two hops and happy eyes; resting or tired
     * only the happy eyes, as it is calm or low on battery; asleep it peeks with one eye and sleeps on. Without
     * [motion] (animations removed, battery saver) only the hello's last frame, and only for a hello: a picture that
     * changes once, not motion, and no walk. After the script the pet rests on [rest].
     *
     * Standing [from] pixels along its row, which it may walk on up to [reach] pixels from the start, it takes a
     * little walk in its own script ([walk]): a few steps to a spot [random] picks, then it stands there.
     */
    fun script(
        mood: PetMood,
        hello: Boolean,
        motion: Boolean,
        from: Int = 0,
        reach: Int = 0,
        random: Random = Random.Default,
    ): List<PetStep> {
        val greeting = if (hello) greeting(mood, motion) else emptyList()
        return if (motion) greeting + awake(mood, walk(mood, from, reach, random)) else greeting
    }

    /**
     * A little walk along the row from [from] to a spot [random] picks between 0 and [reach], one of the pet's pixels
     * a step, the paws taking turns. Awake it walks up to [HAPPY_WALK] pixels at [HAPPY_PACE]; resting it strolls a
     * few, slowly; asleep, tired or snacking it stays put. Nothing when there is no room for [MIN_WALK] pixels.
     */
    fun walk(
        mood: PetMood,
        from: Int,
        reach: Int,
        random: Random = Random.Default,
    ): List<PetStep> {
        val (pace, most) =
            when (mood) {
                PetMood.Happy -> HAPPY_PACE to HAPPY_WALK
                PetMood.Resting -> RESTING_PACE to RESTING_WALK
                else -> return emptyList()
            }
        if (reach < MIN_WALK) return emptyList()
        val start = from.coerceIn(0, reach)
        val spots = (maxOf(0, start - most)..minOf(reach, start + most)).filter { abs(it - start) >= MIN_WALK }
        if (spots.isEmpty()) return emptyList()
        val way = spots.random(random) - start
        return List(abs(way)) { i ->
            PetStep(if (i % 2 == 0) PetFrame.Walk else PetFrame.WalkStep, pace, move = way.sign)
        }
    }

    /** Awake, a step a pixel along every so often. */
    const val HAPPY_PACE: Long = 150

    /** Awake, it walks up to this many pixels: about one and a half of itself. */
    const val HAPPY_WALK: Int = 24

    private const val RESTING_PACE: Long = 300
    private const val RESTING_WALK: Int = 4

    private fun greeting(
        mood: PetMood,
        motion: Boolean,
    ): List<PetStep> {
        val last = if (mood == PetMood.Sleepy) PetFrame.Peek else PetFrame.Happy
        val hops = motion && (mood == PetMood.Happy || mood == PetMood.Charging)
        val jump =
            if (hops) {
                listOf(PetFrame.Hop to 160L, PetFrame.Rest to 120L, PetFrame.Hop to 160L)
            } else {
                emptyList()
            }
        return (jump + (last to HELLO_MILLIS)).map { (frame, millis) -> PetStep(frame, millis, hello = true) }
    }

    /**
     * What each mood does on its own for a few seconds: blinks, a [walk] and a hop, breaths, slow blinks and a stroll,
     * bites.
     */
    private fun awake(
        mood: PetMood,
        walk: List<PetStep>,
    ): List<PetStep> =
        when (mood) {
            PetMood.Happy -> {
                steps(PetFrame.Rest to 1_500, PetFrame.Blink to 150) + walk +
                    steps(
                        PetFrame.Rest to 1_500,
                        PetFrame.Hop to 180,
                        PetFrame.Rest to 180,
                        PetFrame.Hop to 180,
                        PetFrame.Rest to 2_000,
                        PetFrame.Blink to 150,
                    )
            }

            PetMood.Sleepy -> {
                List(4) { steps(PetFrame.Sleep to 1_200, PetFrame.SleepBreath to 1_200) }.flatten()
            }

            PetMood.Resting -> {
                steps(PetFrame.Drowsy to 3_000, PetFrame.Blink to 600) + walk +
                    steps(PetFrame.Drowsy to 3_500, PetFrame.Blink to 600)
            }

            PetMood.Tired -> {
                steps(
                    PetFrame.Tired to 2_500,
                    PetFrame.TiredBlink to 700,
                    PetFrame.Tired to 3_500,
                    PetFrame.TiredBlink to 700,
                )
            }

            PetMood.Charging -> {
                List(8) { steps(PetFrame.Charging to 400, PetFrame.Chew to 400) }.flatten()
            }
        }

    private fun steps(vararg steps: Pair<PetFrame, Int>): List<PetStep> =
        steps.map { (frame, millis) -> PetStep(frame, millis.toLong()) }
}

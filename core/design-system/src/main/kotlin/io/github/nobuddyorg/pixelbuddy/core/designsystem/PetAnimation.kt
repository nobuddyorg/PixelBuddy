package io.github.nobuddyorg.pixelbuddy.core.designsystem

/** One frame of a pet's script and how long it shows; while [hello], the bubble above the pet shows too. */
data class PetStep(
    val frame: PetFrame,
    val millis: Long,
    val hello: Boolean = false,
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

    /**
     * What plays for [mood], a [hello] first after a tap. Awake, the hello is two hops and happy eyes; resting or tired
     * only the happy eyes, as it is calm or low on battery; asleep it peeks with one eye and sleeps on. Without
     * [motion] (animations removed, battery saver) only the hello's last frame, and only for a hello: a picture that
     * changes once, not motion. After the script the pet rests on [rest].
     */
    fun script(
        mood: PetMood,
        hello: Boolean,
        motion: Boolean,
    ): List<PetStep> {
        val greeting = if (hello) greeting(mood, motion) else emptyList()
        return if (motion) greeting + awake(mood) else greeting
    }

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

    /** What each mood does on its own for a few seconds: blinks and a hop, breaths, slow blinks, bites. */
    private fun awake(mood: PetMood): List<PetStep> =
        when (mood) {
            PetMood.Happy -> {
                steps(
                    PetFrame.Rest to 2_000,
                    PetFrame.Blink to 150,
                    PetFrame.Rest to 2_500,
                    PetFrame.Hop to 180,
                    PetFrame.Rest to 180,
                    PetFrame.Hop to 180,
                    PetFrame.Rest to 3_000,
                    PetFrame.Blink to 150,
                )
            }

            PetMood.Sleepy -> {
                List(4) { steps(PetFrame.Sleep to 1_200, PetFrame.SleepBreath to 1_200) }.flatten()
            }

            PetMood.Resting -> {
                steps(PetFrame.Drowsy to 3_000, PetFrame.Blink to 600, PetFrame.Drowsy to 4_000, PetFrame.Blink to 600)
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

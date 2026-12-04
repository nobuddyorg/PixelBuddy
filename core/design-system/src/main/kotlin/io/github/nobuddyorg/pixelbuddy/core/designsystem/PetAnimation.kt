package io.github.nobuddyorg.pixelbuddy.core.designsystem

import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

/**
 * One frame of a pet's script and how long it shows; while [hello], the bubble above the pet shows too, while [shout]
 * a bubble with an angry word, while [heart] a bubble with only a heart, in any mood (a care, [PetCare]). As it shows,
 * the pet steps [move] of its own pixels towards the end of its row (towards the start if negative) and faces that
 * way. Standing, [turned] shows the picture mirrored: looking the other way, or
 * turned over in its sleep.
 */
data class PetStep(
    val frame: PetFrame,
    val millis: Long,
    val hello: Boolean = false,
    val move: Int = 0,
    val turned: Boolean = false,
    val shout: Boolean = false,
    val heart: Boolean = false,
)

/**
 * What a long press on the pet can do for it (#94): give it a treat, pet it or play ball with it. Only ever a little
 * joy: nothing is counted or kept, and nothing goes down when it is never done.
 */
enum class PetCare {
    Feed,
    Pet,
    Play,
}

/**
 * How the pet moves (#94): short scripts that end. One plays when home shows, when the mood changes and after a tap
 * ([script]); then, while home stays on screen, the pet rests on its mood's still frame for a [pause] of 2 to 5 seconds
 * and plays a little [idle] script, again and again, so it never stands still for long. Between the steps nothing is
 * drawn; behind an app, without animations or in the battery saver nothing plays at all.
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
            PetMood.Dizzy -> PetFrame.Dizzy
        }

    /** The shortest rest between two scripts. */
    const val MIN_PAUSE_MILLIS: Long = 2_000

    /** The longest rest between two scripts: it never stands still for longer while home is on screen. */
    const val MAX_PAUSE_MILLIS: Long = 5_000

    /** How long it rests on its still frame before the next [idle] script: 2 to 5 seconds, as [random] picks. */
    fun pause(random: Random = Random.Default): Long = random.nextLong(MIN_PAUSE_MILLIS, MAX_PAUSE_MILLIS + 1)

    /**
     * A little something for [mood] after a [pause], as [random] picks: awake a blink, a look around, a hop, or now
     * and then ([WALK_CHANCE]) a little [walk] from [from] in its lane of [reach]; resting a slow blink, a breath or
     * now and then a short stroll; tired a slow blink; snacking a few bites; asleep a breath, now and then turning
     * over or a sleepy peek; dizzy its eyes spin, a little dizzy slowly and in place, more dizzy faster and swaying
     * ([dizziness], 1 to [MAX_DIZZINESS]). Never a walk asleep, tired, snacking or dizzy. Each ends on something
     * other than the still frame, so the pause after it is the only still time.
     */
    fun idle(
        mood: PetMood,
        from: Int = 0,
        reach: Int = 0,
        random: Random = Random.Default,
        dizziness: Int = 1,
    ): List<PetStep> {
        val walk = if (random.nextInt(WALK_CHANCE) == 0) walk(mood, from, reach, random) else emptyList()
        if (walk.isNotEmpty()) return walk
        val pick = random.nextInt(IDLE_CHOICES)
        return when (mood) {
            PetMood.Happy -> {
                when (pick) {
                    0 -> steps(PetFrame.Blink to 150)
                    1 -> look(random.nextBoolean())
                    else -> steps(PetFrame.Hop to 180, PetFrame.Rest to 180, PetFrame.Hop to 180)
                }
            }

            PetMood.Resting -> {
                if (pick == 0) {
                    steps(PetFrame.Blink to 600)
                } else {
                    steps(PetFrame.DrowsyBreath to 900, PetFrame.Drowsy to 900, PetFrame.DrowsyBreath to 900)
                }
            }

            PetMood.Tired -> {
                if (pick == 0) {
                    steps(PetFrame.TiredBlink to 700)
                } else {
                    steps(PetFrame.TiredBlink to 700, PetFrame.Tired to 500, PetFrame.TiredBlink to 700)
                }
            }

            PetMood.Charging -> {
                snacking(2)
            }

            PetMood.Dizzy -> {
                when (dizziness.coerceIn(1, MAX_DIZZINESS)) {
                    // A little dizzy: the eyes spin once, slowly, in place; now and then a sway.
                    1 -> if (pick == 0) spin(6, 400, sway = true) else spin(3, 400, sway = false)

                    2 -> spin(if (pick == 0) 10 else 6, 350, sway = true)

                    else -> spin(if (pick == 0) 14 else 10, 250, sway = true)
                }
            }

            PetMood.Sleepy -> {
                when (pick) {
                    0 -> {
                        // Turns over for a while, then back.
                        listOf(PetFrame.Sleep to 1_500L, PetFrame.SleepBreath to 1_200L, PetFrame.Sleep to 1_500L)
                            .map { (frame, millis) -> PetStep(frame, millis, turned = true) }
                    }

                    1 -> {
                        steps(PetFrame.SleepBreath to 1_000, PetFrame.Peek to 600, PetFrame.SleepBreath to 1_000)
                    }

                    else -> {
                        steps(PetFrame.SleepBreath to 1_200, PetFrame.Sleep to 1_200, PetFrame.SleepBreath to 1_200)
                    }
                }
            }
        }
    }

    /**
     * Shaken, it gets angry (whatever its mood, even asleep) and shouts a word in a bubble: it stomps around, a few
     * stomps one way and back, then stands glaring. In a lane of [reach] pixels from [from] it stomps the way it has
     * room; without room it stomps on the spot. Without [motion] only the angry picture, with its word.
     */
    fun angry(
        motion: Boolean,
        from: Int = 0,
        reach: Int = 0,
    ): List<PetStep> {
        if (!motion) return listOf(PetStep(PetFrame.Angry, ANGRY_MILLIS + STOMPS * 2 * STOMP_MILLIS, shout = true))
        // Towards the side with more room, then back; on the spot without room to stomp in.
        val way = if (reach - from >= from) 1 else -1
        val walks = reach >= STOMPS
        val stomps =
            List(2 * STOMPS) { i ->
                val move =
                    if (!walks) {
                        0
                    } else if (i < STOMPS) {
                        way
                    } else {
                        -way
                    }
                PetStep(
                    if (i % 2 == 0) PetFrame.Stomp else PetFrame.StompOther,
                    STOMP_MILLIS,
                    move = move,
                    shout = true,
                    turned = !walks && i % 4 >= 2,
                )
            }
        return stomps + PetStep(PetFrame.Angry, ANGRY_MILLIS, shout = true)
    }

    /** A stomp, as fast as the frames go: an angry pet doesn't dawdle. */
    const val STOMP_MILLIS: Long = 180

    /** Stomps each way. */
    const val STOMPS: Int = 4

    /** How long it glares after stomping, with its word still up. */
    const val ANGRY_MILLIS: Long = 1_200

    /** Looks one way, then the other: [rightFirst] or left first. */
    private fun look(rightFirst: Boolean): List<PetStep> =
        listOf(rightFirst, !rightFirst).map { right -> PetStep(PetFrame.Look, 700, turned = !right) }

    /** About one idle script in [WALK_CHANCE] is a walk, where the mood walks at all. */
    const val WALK_CHANCE: Int = 3

    private const val IDLE_CHOICES = 3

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
        /** How dizzy, while it is ([PetMood.Dizzy]): 1 to [MAX_DIZZINESS]. */
        dizziness: Int = 1,
    ): List<PetStep> {
        val greeting = if (hello) greeting(mood, motion) else emptyList()
        return if (motion) greeting + awake(mood, walk(mood, from, reach, random), dizziness) else greeting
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
     * bites, spiral eyes spinning as [dizziness] has them.
     */
    private fun awake(
        mood: PetMood,
        walk: List<PetStep>,
        dizziness: Int,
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
                snacking(3)
            }

            PetMood.Dizzy -> {
                steps(PetFrame.Dizzy to 1_500) +
                    when (dizziness.coerceIn(1, MAX_DIZZINESS)) {
                        1 -> spin(7, 400, sway = false)
                        2 -> spin(10, 350, sway = true)
                        else -> spin(14, 250, sway = true)
                    }
            }
        }

    /** Dizzy from a little (1) to very (this): the busier the last half hour was, the more. */
    const val MAX_DIZZINESS: Int = 3

    /** The spiral eyes' four turns, the first of them the dizzy pet's still frame. */
    private val SPIN = listOf(PetFrame.Dizzy, PetFrame.DizzyQuarter, PetFrame.DizzyHalf, PetFrame.DizzyThreeQuarters)

    /**
     * Dizzy, its spiral eyes turn [quarters] quarter turns, [millis] each, the stars circling; with [sway] it leans to
     * one side for two of them and to the other for the next two. Starts a quarter on from the still frame; [quarters]
     * that aren't whole turns end elsewhere too.
     */
    private fun spin(
        quarters: Int,
        millis: Long,
        sway: Boolean,
    ): List<PetStep> =
        List(quarters) { i -> PetStep(SPIN[(i + 1) % SPIN.size], millis, turned = sway && (i / 2) % 2 == 1) }

    /**
     * [bites] bolts eaten: it takes the bolt by its side to its cheek, then into its mouth, and chews slowly once it
     * is gone; a fresh bolt waits by its side for a moment before the next (the phone is charging). Calm on purpose:
     * the mouth moves only a little and no frame is short, so it reads as munching, not flickering. Ends on chewing,
     * so the pause after it, with a bolt waiting, is the only still time.
     */
    private fun snacking(bites: Int): List<PetStep> {
        val bite =
            steps(
                PetFrame.Take to 300,
                PetFrame.Bite to 450,
                PetFrame.Chew to 450,
                PetFrame.ChewOther to 450,
                PetFrame.Chew to 450,
                PetFrame.ChewOther to 450,
            )
        return List(bites) { bite }.reduce { all, next -> all + steps(PetFrame.Charging to 700) + next }
    }

    /**
     * What plays for [care] in [mood]; each ends on a heart in a bubble. A treat: it looks at it by its side, takes it
     * to its mouth and chews. Petted: happy eyes, purring as it leans its head into the hand and back. Ball: it
     * watches the ball bounce by its side, then dashes a few pixels after it and back, if its lane from [from] up to
     * [reach] has room. Hops and the dash only while it is awake and lively or snacking, like the hello's hops;
     * resting or tired it is fed and petted as calmly and only watches the ball. Asleep it never wakes for a care: it
     * peeks and purrs in its sleep. Without [motion] only the last picture, with its heart, and no dash.
     */
    fun care(
        care: PetCare,
        mood: PetMood,
        motion: Boolean,
        from: Int = 0,
        reach: Int = 0,
    ): List<PetStep> {
        val sleepy = mood == PetMood.Sleepy
        val last = PetStep(if (sleepy) PetFrame.Peek else PetFrame.Happy, HELLO_MILLIS, heart = true)
        if (!motion) return listOf(last)
        if (sleepy) {
            return steps(PetFrame.Peek to 600) +
                listOf(PetFrame.SleepBreath, PetFrame.Sleep, PetFrame.SleepBreath).map {
                    PetStep(it, 1_200, heart = true)
                }
        }
        val lively = mood == PetMood.Happy || mood == PetMood.Charging
        val hops = if (lively) steps(PetFrame.Hop to 180, PetFrame.Rest to 160, PetFrame.Hop to 180) else emptyList()
        val playing =
            when (care) {
                PetCare.Feed -> {
                    steps(PetFrame.Treat to 700) + hops +
                        steps(
                            PetFrame.TreatBite to 450,
                            PetFrame.Chew to 450,
                            PetFrame.ChewOther to 450,
                            PetFrame.Chew to 450,
                            PetFrame.ChewOther to 450,
                        )
                }

                PetCare.Pet -> {
                    List(2 * PURRS) { i ->
                        PetStep(if (i % 2 == 0) PetFrame.Happy else PetFrame.Purr, PURR_MILLIS, heart = true)
                    }
                }

                PetCare.Play -> {
                    val watch = List(2) { steps(PetFrame.BallUp to 400, PetFrame.BallDown to 300) }.flatten()
                    if (lively) watch + hops + dash(from, reach) else watch
                }
            }
        return playing + last
    }

    /** How often it leans into the hand while it is petted, and how long each lean and each look up shows. */
    private const val PURRS = 3
    private const val PURR_MILLIS: Long = 500

    /** A dash after the ball goes this many of its pixels, then back. */
    const val DASH: Int = 8

    /**
     * After the ball: as fast as frames go, up to [DASH] pixels from [from] towards the side with more room in a lane
     * of [reach], then back to where it was. Nothing without room for [MIN_WALK] pixels.
     */
    private fun dash(
        from: Int,
        reach: Int,
    ): List<PetStep> {
        val start = from.coerceIn(0, reach)
        val way = if (reach - start >= start) 1 else -1
        val length = minOf(DASH, if (way > 0) reach - start else start)
        if (length < MIN_WALK) return emptyList()
        return List(2 * length) { i ->
            PetStep(
                if (i % 2 == 0) PetFrame.Walk else PetFrame.WalkStep,
                MIN_STEP_MILLIS,
                move = if (i < length) way else -way,
            )
        }
    }

    private fun steps(vararg steps: Pair<PetFrame, Int>): List<PetStep> =
        steps.map { (frame, millis) -> PetStep(frame, millis.toLong()) }
}

package io.github.nobuddyorg.pixelbuddy.core.designsystem

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.random.Random

/**
 * One frame of a pet's script and how long it shows; while [hello], the bubble above the pet shows too, while [shout]
 * a bubble with an angry word, while [heart] a bubble with only a heart, in any mood (a care, [PetCare]). As it shows,
 * the pet steps [move] of its own pixels towards the end of its row (towards the start if negative) and faces that
 * way. Standing, [turned] shows the picture mirrored: looking the other way, or
 * turned over in its sleep. [shift] leans it that many of its own pixels towards the row's end (the start if
 * negative) for this step only, without leaving its spot: the dizzy pet wobbling. Standing, [face] turns it to look
 * towards the row's end (1) or its start (-1), the way a step that [move]s does; 0 leaves it as it stands. [props] are
 * the things drawn with it in this step, a ball or a brush, each where it is by now; [find] the find it plays with
 * ([PetPlays]), if any.
 */
data class PetStep(
    val frame: PetFrame,
    val millis: Long,
    val hello: Boolean = false,
    val move: Int = 0,
    val turned: Boolean = false,
    val shout: Boolean = false,
    val heart: Boolean = false,
    val shift: Int = 0,
    val face: Int = 0,
    val props: List<PetPropAt> = emptyList(),
    val find: PetFindAt? = null,
)

/**
 * What a long press on the pet can do for it (#94): give it a treat, pet it, play ball with it, wash it, tuck it in for
 * a nap or brush its teeth. Only ever a little joy: nothing is counted or kept, and nothing goes down when it is never
 * done.
 */
enum class PetCare {
    Feed,
    Pet,
    Play,
    Wash,
    TuckIn,
    Teeth,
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
     * over or a sleepy peek; dizzy it wobbles from side to side, unsteadily, its spiral eyes turning: the dizzier
     * ([dizziness], 1 to [MAX_DIZZINESS]), the further and the faster ([wobble]). Never a walk asleep, tired, snacking
     * or dizzy. Each ends on something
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
                wobble(dizziness, swings = if (pick == 0) 4 else 2, random)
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
        return if (motion) greeting + awake(mood, walk(mood, from, reach, random), dizziness, random) else greeting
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
     * bites, a dizzy wobble as [dizziness] has it.
     */
    private fun awake(
        mood: PetMood,
        walk: List<PetStep>,
        dizziness: Int,
        random: Random,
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
                steps(PetFrame.Dizzy to 1_500) + wobble(dizziness, swings = 5, random)
            }
        }

    /** Dizzy from a little (1) to very (this): the busier the last half hour was, the more. */
    const val MAX_DIZZINESS: Int = 3

    /** How much a [wobble]'s steps differ from their pace, either way: what makes it unsteady. */
    private const val WOBBLE_JITTER = 0.35

    /** The spiral eyes' four turns, the first of them the dizzy pet's still frame. */
    private val SPIN = listOf(PetFrame.Dizzy, PetFrame.DizzyQuarter, PetFrame.DizzyHalf, PetFrame.DizzyThreeQuarters)

    /**
     * Dizzy, it wobbles from side to side on the spot, unsteadily: [swings] swings, each to a side and back, as far as
     * [random] picks up to [dizziness] of its own pixels, one pixel a step, each step a little quicker or slower than
     * the last; a little dizzy it barely sways, very dizzy it sways further and faster ([wobblePace]). It leans the
     * way it tips, its spiral eyes turning a quarter each step, and ends upright, on the spot it stood on.
     */
    fun wobble(
        dizziness: Int,
        swings: Int,
        random: Random = Random.Default,
    ): List<PetStep> {
        val level = dizziness.coerceIn(1, MAX_DIZZINESS)
        val pace = wobblePace(level)
        val shifts = mutableListOf<Int>()
        var side = if (random.nextBoolean()) 1 else -1
        repeat(swings.coerceAtLeast(1)) {
            val far = side * random.nextInt(1, level + 1)
            (1..abs(far)).forEach { shifts += it * side }
            (abs(far) - 1 downTo 0).forEach { shifts += it * side }
            side = -side
        }
        // Not on its still frame at the end: the pause after it is the only still time.
        if (shifts.size % SPIN.size == 0) shifts += 0
        return shifts.mapIndexed { i, shift ->
            val wobbly = (pace * random.nextDouble(1 - WOBBLE_JITTER, 1 + WOBBLE_JITTER)).toLong()
            PetStep(SPIN[(i + 1) % SPIN.size], wobbly.coerceAtLeast(MIN_STEP_MILLIS), turned = shift < 0, shift = shift)
        }
    }

    /** How long a step of the dizzy [wobble] takes on average, by how dizzy it is: the dizzier, the quicker. */
    fun wobblePace(dizziness: Int): Long =
        when (dizziness.coerceIn(1, MAX_DIZZINESS)) {
            1 -> 380
            2 -> 290
            else -> 210
        }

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
     * What plays for [care] in [mood]: a little scene with what the care brings ([PetProp]), ending on a heart in a
     * bubble.
     *
     * A treat ([fed]): a drumstick drops by its side; it takes it to its mouth, bites and chews, and again, and throws
     * the bone away. Petted ([brushed]): a brush sweeps over its ears, stroke after stroke, as it leans its head into
     * it; then it shines. Ball ([fetched]): a ball drops in right by its side, on the side it faces where its lane,
     * from [from] up to [reach], has room for it, and bounces there; it takes it in its mouth at once, drops it by its
     * side again and kicks it away. Without room for the ball on either side, and asleep, it keeps the ball up on its
     * head instead and heads it away ([juggled]).
     *
     * What it throws or kicks away flies off the screen: that ends [beyond] of its pixels past its picture towards
     * the row's end, [before] pixels before it towards the start; 0 where that isn't known.
     *
     * Hops only while it is awake and lively or snacking, like the hello's hops; resting or tired it is cared for as
     * calmly. Asleep a care wakes it for a moment: it peeks, opens its eyes, is cared for as calmly and, its heart
     * still showing, grows drowsy again, then sleeps on. Without [motion] only the last picture, with its heart:
     * asleep a peek.
     */
    fun care(
        care: PetCare,
        mood: PetMood,
        motion: Boolean,
        from: Int = 0,
        reach: Int = 0,
        beyond: Int = 0,
        before: Int = 0,
    ): List<PetStep> {
        val sleepy = mood == PetMood.Sleepy
        if (!motion) return listOf(PetStep(if (sleepy) PetFrame.Peek else PetFrame.Happy, HELLO_MILLIS, heart = true))
        val lively = mood == PetMood.Happy || mood == PetMood.Charging
        val scene =
            when (care) {
                PetCare.Feed -> {
                    fed(lively, beyond)
                }

                PetCare.Pet -> {
                    brushed(lively)
                }

                PetCare.Play -> {
                    // Awake it lands right by its side (#347); asleep it comes down on its head, as it always has.
                    val bySide = if (sleepy) null else fetched(lively, from, reach, beyond, before)
                    bySide ?: juggled(lively, beyond)
                }

                PetCare.Wash -> {
                    washed(lively)
                }

                PetCare.TuckIn -> {
                    napped(lively)
                }

                PetCare.Teeth -> {
                    brushedTeeth(lively)
                }
            }
        if (!sleepy) return scene
        // What lies by its side stays there as its eyes grow heavy.
        val drowsy = PetStep(PetFrame.Drowsy, 700, heart = true, face = scene.last().face, props = scene.last().props)
        return steps(PetFrame.Peek to 600, PetFrame.Rest to 400) + scene + drowsy
    }

    /**
     * The ball lands by its side only where its lane, or else the row, goes on at least this many pixels past its
     * picture that way: so all of it stays there as it lands, whichever way the picture is turned (#347).
     */
    const val BALL_MARGIN: Int = 8

    /** How many strokes the brush makes. */
    const val STROKES: Int = 3

    /** The ball as it turns, a quarter a step. */
    private val BALLS = listOf(PetProp.Ball, PetProp.BallQuarter, PetProp.BallHalf, PetProp.BallThreeQuarters)

    /** On the ground in front of it, just past its picture: the column, and the row of the ball's top as it lies. */
    private const val AHEAD = 15
    private const val ON_GROUND = 10

    /** On its head, between its ears: the column, and the row of the ball's top as it lies there. */
    private const val ON_HEAD_X = 4
    private const val ON_HEAD = -4

    /** Where it holds the ball in its mouth. */
    private val HELD = PetPropAt(PetProp.BallHeld, 4, 8)

    /**
     * Thrown or kicked away, a thing flies this many pixels past the edge of the screen, so all of it is gone, also
     * where the row is narrower than the screen; a step takes it about [KICK_SPEED] pixels on, rising [KICK_RISE] rows
     * on its way. Where the edge isn't known, it is taken to be [FAR] pixels away.
     */
    const val KICK_MARGIN: Int = 24
    private const val KICK_SPEED = 12
    private const val KICK_RISE = 14
    private const val FAR = 64

    /**
     * The way of a thing sent flying from column [x] and row [y] off the screen, which ends [edge] pixels past the
     * pet's picture: fast and rising, slower as it gets higher, a place a step; the last lies past the edge.
     */
    private fun flight(
        x: Int,
        y: Int,
        edge: Int,
    ): List<Pair<Int, Int>> {
        val to = PetSprites.SIZE + (if (edge > 0) edge else FAR) + KICK_MARGIN
        val steps = ((to - x) / KICK_SPEED).coerceIn(6, 12)
        return (1..steps).map { i ->
            val t = i.toDouble() / steps
            x + ((to - x) * t).roundToInt() to y - (KICK_RISE * t * (2 - t)).roundToInt()
        }
    }

    /** Above this row it looks up at what flies there. */
    private const val EYES_UP = 4

    /** A step that only shows [frame] and its [props]. */
    private fun shows(
        frame: PetFrame,
        millis: Long,
        face: Int = 0,
        vararg props: PetPropAt,
    ) = PetStep(frame, millis, face = face, props = props.toList())

    /** Two little hops of joy; [props] says what is with it up in the air and down again. */
    private fun hops(
        face: Int = 0,
        props: (up: Boolean) -> List<PetPropAt> = { emptyList() },
    ): List<PetStep> =
        listOf(PetFrame.Hop to 180L, PetFrame.Rest to 160L, PetFrame.Hop to 180L).map { (frame, millis) ->
            PetStep(frame, millis, face = face, props = props(frame == PetFrame.Hop))
        }

    /** The last picture of a care: happy eyes and the heart, with what is still by its side. */
    private fun loved(
        face: Int = 0,
        vararg props: PetPropAt,
    ) = PetStep(PetFrame.Happy, HELLO_MILLIS, heart = true, face = face, props = props.toList())

    /**
     * A ball's way through one bounce: from column [x] to [toX], up to [height] rows above [floor] (the row of its top
     * as it lies) and down again, a place a step; the last is where it lands.
     */
    private fun arc(
        x: Int,
        toX: Int,
        floor: Int,
        height: Int,
    ): List<Pair<Int, Int>> {
        val steps =
            maxOf(
                abs(toX - x),
                when {
                    height >= 7 -> 6
                    height >= 3 -> 4
                    else -> 2
                },
            )
        return (1..steps).map { i ->
            val up = (4.0 * height * i * (steps - i) / (steps * steps)).roundToInt()
            x + ((toX - x) * i.toDouble() / steps).roundToInt() to floor - up
        }
    }

    /**
     * The ball at [x], [y], turned as far as [turn] says; landing, squashed flat and wide on its floor instead.
     * [onHead], it is kept up on its head.
     */
    private fun ball(
        x: Int,
        y: Int,
        turn: Int = 0,
        landing: Boolean = false,
        onHead: Boolean = false,
    ) = if (landing) {
        PetPropAt(PetProp.BallFlat, x - 1, y + 2, onHead)
    } else {
        PetPropAt(BALLS[turn.mod(BALLS.size)], x, y, onHead)
    }

    /**
     * A treat: a drumstick drops onto its curled tail and it looks at it. It takes it to its mouth, the meat first,
     * opens wide and bites down on it, its head coming down; then it chews, its face working, the rest of the
     * drumstick by its cheek. Another bite, and only the bone is left, which it throws away: turning over and over, it
     * flies off the screen, [edge] pixels past its picture. [lively], it hops for joy when the treat lands and when
     * it is gone.
     */
    private fun fed(
        lively: Boolean,
        edge: Int,
    ): List<PetStep> {
        fun lying(lift: Int = 0) = PetPropAt(PetProp.Drumstick, TREAT_X, TREAT_Y - lift)

        fun held(prop: PetProp) = PetPropAt(prop, HOLD_X, HOLD_Y)

        // At its mouth, [x] far in; then what is [left] by its cheek while it chews.
        fun bite(
            prop: PetProp,
            x: Int,
            left: PetProp,
        ) = listOf(
            shows(PetFrame.Munch, 220, 0, PetPropAt(prop, x, BITE_Y)),
            shows(PetFrame.MunchDown, 200, 0, PetPropAt(prop, x, BITE_Y + 1)),
        ) +
            List(2 * CHEWS) { i ->
                shows(if (i % 2 == 0) PetFrame.Munch else PetFrame.MunchDown, CHEW_MILLIS, 0, held(left))
            }
        val falling =
            listOf(-14, -8, -2).map { y ->
                shows(PetFrame.LookUp, MIN_STEP_MILLIS, 0, PetPropAt(PetProp.Drumstick, TREAT_X, y))
            }
        val landing =
            listOf(
                shows(PetFrame.Look, MIN_STEP_MILLIS, 0, lying()),
                shows(PetFrame.Look, MIN_STEP_MILLIS, 0, lying(lift = 1)),
                shows(PetFrame.Look, 400, 0, lying()),
            )
        // With the tail it lies on, the treat goes up with a hop.
        val joy = if (lively) hops { up -> listOf(lying(lift = if (up) 2 else 0)) } else emptyList()
        val taken = shows(PetFrame.Look, 160, 0, held(PetProp.DrumstickHeld))
        val gulp = shows(PetFrame.ChewOther, 300, 0, held(PetProp.Bone))
        // Facing the way the bone goes, as it does when it walks there.
        val thrown =
            flight(HOLD_X, HOLD_Y - 4, edge).mapIndexed { i, (x, y) ->
                val bone = if (i % 2 == 0) PetProp.BoneTurned else PetProp.Bone
                shows(if (i < 2) PetFrame.LookUp else PetFrame.Happy, MIN_STEP_MILLIS, 1, PetPropAt(bone, x, y))
            }
        val cheer = if (lively) hops(1) else emptyList()
        return falling + landing + joy + taken +
            bite(PetProp.DrumstickHeld, BITE_X, PetProp.DrumstickBitten) +
            bite(PetProp.DrumstickBitten, BITE_X - 1, PetProp.Bone) +
            gulp + thrown + cheer + loved(1)
    }

    /** How often it chews on a bite, mouth open and shut, and how long each shows. */
    const val CHEWS: Int = 3
    private const val CHEW_MILLIS: Long = 150

    /** Where the drumstick is as it bites, its meat in its mouth, and where it holds what is left, by its cheek. */
    private const val BITE_X = 4
    private const val BITE_Y = 9
    private const val HOLD_X = 8
    private const val HOLD_Y = 9

    /** Where the treat lies on its curled tail, two pixels past its picture. */
    private const val TREAT_X = 11
    private const val TREAT_Y = 3

    /**
     * Petted: a brush comes down on one ear, sweeps over its head to the other as it leans into it, purring, lifts and
     * swings back, [STROKES] times; then it shines, twinkles by its ears, and [lively] hops.
     */
    private fun brushed(lively: Boolean): List<PetStep> {
        fun brush(
            frame: PetFrame,
            x: Int,
            y: Int,
        ) = shows(frame, BRUSH_MILLIS, 0, PetPropAt(PetProp.Brush, x, y, onHead = true))
        val stroke =
            listOf(brush(PetFrame.Happy, 0, -5), brush(PetFrame.Happy, 0, -1)) +
                listOf(1, 3, 5, 7).map { x -> brush(PetFrame.Purr, x, 0) } +
                listOf(brush(PetFrame.Happy, 8, -2), brush(PetFrame.Happy, 5, -5), brush(PetFrame.Happy, 2, -6))
        val away = brush(PetFrame.Happy, 0, -9)
        val shine =
            List(4) { i ->
                val twinkle = if (i % 2 == 0) PetProp.Sparkle else PetProp.SparkleOther
                PetStep(PetFrame.Happy, 260, heart = true, props = listOf(PetPropAt(twinkle, 1, -1)))
            }
        val cheer = if (lively) hops().map { it.copy(heart = true) } else emptyList()
        return List(STROKES) { stroke }.flatten() + away + shine + cheer + loved()
    }

    /** How long the brush is in each place of a stroke. */
    private const val BRUSH_MILLIS: Long = 130

    /**
     * Washed: water rains on its head, its eyes squeezed shut. A shampoo bottle comes down, upside down, is squeezed,
     * and a blob of shampoo drops on its head; it is scrubbed into foam, [SCRUBS] times, bubbles rising, as it enjoys
     * it. Water again rinses the foam away, less and less of it; then it shakes itself dry, drops flying off both sides,
     * and [lively] hops.
     */
    private fun washed(lively: Boolean): List<PetStep> {
        fun foam(prop: PetProp?) = listOfNotNull(prop?.let { PetPropAt(it, 0, FOAM_Y) })

        // The drops of a shower, a few columns apart over its head, each falling [DROP_FALL] rows a step until it
        // reaches its head; [first] says how it looks the first steps, before the water is on it.
        fun shower(
            first: PetFrame,
            foamOn: (Int) -> PetProp?,
        ) = List(SHOWER_STEPS) { i ->
            val drops =
                SHOWER.mapNotNull { (x, start) ->
                    (start + DROP_FALL * i).takeIf { it in DROP_FROM..0 }?.let { y -> PetPropAt(PetProp.Drop, x, y) }
                }
            PetStep(if (i < 2) first else PetFrame.Squint, SHOWER_MILLIS, props = foam(foamOn(i)) + drops)
        }
        val wet = shower(PetFrame.LookAbove) { null }

        fun bottle(
            prop: PetProp,
            y: Int,
            frame: PetFrame = PetFrame.LookAbove,
            vararg more: PetPropAt,
        ) = PetStep(frame, 160, props = listOf(PetPropAt(prop, BOTTLE_X, y)) + more)
        val shampoo =
            listOf(-24, -20, -15).map { y -> bottle(PetProp.Bottle, y) } +
                bottle(PetProp.BottleSqueezed, -15, more = arrayOf(PetPropAt(PetProp.Blob, BLOB_X, -6))) +
                bottle(PetProp.Bottle, -17, more = arrayOf(PetPropAt(PetProp.Blob, BLOB_X, -3))) +
                bottle(PetProp.Bottle, -21, PetFrame.Squint, PetPropAt(PetProp.Blob, BLOB_X, 0))
        // Scrubbed: the foam bubbles up one way and the other, and bubbles rise from it, one at a time.
        val scrub =
            List(SCRUBS) { i ->
                val bubble = PetPropAt(PetProp.Bubble, if (i / 4 % 2 == 0) 3 else 8, -2 - 3 * (i % 4))
                PetStep(
                    if (i % 2 == 0) PetFrame.Happy else PetFrame.Squint,
                    180,
                    props = foam(if (i % 2 == 0) PetProp.Foam else PetProp.FoamOther) + bubble,
                )
            }
        val rinse =
            shower(PetFrame.Squint) { i ->
                when {
                    i < 3 -> PetProp.Foam
                    i < 6 -> PetProp.FoamLittle
                    else -> null
                }
            }
        // It shakes itself dry, side to side, the drops flying off it.
        val shake =
            List(SHAKES) { i ->
                PetStep(
                    if (i % 2 == 0) PetFrame.Squint else PetFrame.Blink,
                    SHOWER_MILLIS,
                    shift = listOf(-1, 0, 1, 0)[i % 4],
                    props = listOf(PetPropAt(if (i % 2 == 0) PetProp.Splash else PetProp.SplashOther, SPLASH_X, 2)),
                )
            }
        val cheer = if (lively) hops() else emptyList()
        return wet + shampoo + scrub + rinse + shake + cheer + loved()
    }

    /** How often it is scrubbed, and how often it shakes itself. */
    const val SCRUBS: Int = 8
    const val SHAKES: Int = 6

    /** The drops of a shower: their column and the row each starts in, a few rows apart so they fall one by one. */
    private val SHOWER = listOf(2 to -12, 5 to -18, 8 to -15, 3 to -24, 7 to -30, 6 to -27)
    private const val SHOWER_STEPS = 8
    private const val SHOWER_MILLIS: Long = 130
    private const val DROP_FALL = 4
    private const val DROP_FROM = -12

    /** The foam on its head, over its ears; the bottle above it, its cap over the middle of its head. */
    private const val FOAM_Y = 0
    private const val BOTTLE_X = 3
    private const val BLOB_X = 5

    /** The splash is wider than the pet: its drops fly off both sides. */
    private const val SPLASH_X = -4

    /**
     * Tucked in: a blanket drops onto it and settles over its body; its eyes grow heavy, it falls asleep and breathes
     * under it, [NAP_BREATHS] times, "z"s rising. Then it peeks, opens its eyes, pushes the blanket off to its side and
     * [lively] hops, refreshed.
     */
    private fun napped(lively: Boolean): List<PetStep> {
        fun blanket(
            frame: PetFrame,
            millis: Long,
            x: Int = 0,
            y: Int = BLANKET_Y,
        ) = shows(frame, millis, 0, PetPropAt(PetProp.Blanket, x, y))
        val falling = listOf(-14, -8, -2).map { y -> blanket(PetFrame.LookAbove, 140, y = y) }
        val settling = listOf(blanket(PetFrame.Look, 140, y = BLANKET_Y - 1), blanket(PetFrame.Look, 140))
        val heavy = listOf(blanket(PetFrame.Drowsy, 400), blanket(PetFrame.TiredBlink, 400))
        val asleep =
            List(NAP_BREATHS) { i -> blanket(if (i % 2 == 0) PetFrame.Sleep else PetFrame.SleepBreath, 900) }
        val awake = listOf(blanket(PetFrame.Peek, 500), blanket(PetFrame.Rest, 400))
        val off = listOf(4, 8, 12).map { x -> blanket(PetFrame.Happy, 140, x = x) }
        val cheer = if (lively) hops() else emptyList()
        return falling + settling + heavy + asleep + awake + off + cheer + loved()
    }

    /** How often it breathes asleep under the blanket. */
    const val NAP_BREATHS: Int = 4

    /** The blanket over its body, from its mouth to the ground, so its closed eyes show. */
    private const val BLANKET_Y = 10

    /**
     * Its teeth brushed: a toothbrush comes to its mouth, and it grins as it is brushed, to and fro, [TEETH_STROKES]
     * times, froth at the corner of its mouth and bubbles rising. A glass of water comes, it gargles, and it grins,
     * its teeth shining; [lively], it hops.
     */
    private fun brushedTeeth(lively: Boolean): List<PetStep> {
        fun brush(
            frame: PetFrame,
            x: Int,
            vararg more: PetPropAt,
        ) = PetStep(frame, 140, props = listOf(PetPropAt(PetProp.Toothbrush, x, TOOTHBRUSH_Y)) + more)
        val coming = listOf(-12, -8, -4).map { x -> brush(PetFrame.Look, x) }
        val brushing =
            List(TEETH_STROKES) { i ->
                val bubble = PetPropAt(PetProp.Bubble, if (i / 3 % 2 == 0) 12 else 14, 7 - 3 * (i % 3))
                val froth = PetPropAt(PetProp.Froth, FROTH_X, FROTH_Y)
                brush(PetFrame.Grin, if (i % 2 == 0) -3 else 0, froth, bubble)
            }
        val going = listOf(-4, -10).map { x -> brush(PetFrame.Happy, x) }

        fun glass(
            frame: PetFrame,
            x: Int,
            millis: Long = 140,
        ) = shows(frame, millis, 0, PetPropAt(PetProp.Glass, x, GLASS_Y))
        val drinking =
            listOf(14, 10, 7).map { x -> glass(PetFrame.Look, x) } +
                List(4) { i -> glass(if (i % 2 == 0) PetFrame.Chew else PetFrame.ChewOther, 7, 160) } +
                listOf(10, 14).map { x -> glass(PetFrame.Happy, x) }
        val shine =
            List(4) { i ->
                val twinkle = if (i % 2 == 0) PetProp.Sparkle else PetProp.SparkleOther
                PetStep(PetFrame.Grin, 260, heart = true, props = listOf(PetPropAt(twinkle, 1, 7)))
            }
        val cheer = if (lively) hops().map { it.copy(heart = true) } else emptyList()
        return coming + brushing + going + drinking + shine + cheer + loved()
    }

    /** How often the toothbrush goes to and fro. */
    const val TEETH_STROKES: Int = 12

    /** The toothbrush's bristles at its mouth; the froth at the corner of its mouth; the glass at its mouth. */
    private const val TOOTHBRUSH_Y = 9
    private const val FROTH_X = 9
    private const val FROTH_Y = 9
    private const val GLASS_Y = 8

    /**
     * Ball, where it stands: the ball drops onto its head and it keeps it up there, bounce after bounce, lower each
     * time, looking up at it and ducking as it lands, until it lies still between its ears. [lively], it hops and
     * flicks it up again, twice. Then it ducks and heads the ball away, [lively] with a jump: it flies off the screen, [edge] pixels
     * past its picture towards the row's end.
     */
    private fun juggled(
        lively: Boolean,
        edge: Int,
    ): List<PetStep> {
        var turn = 0

        // The ball on its head, wherever that is on its kind (#323).
        fun top(
            x: Int,
            y: Int,
            turned: Int = 0,
            landing: Boolean = false,
        ) = ball(x, y, turned, landing, onHead = true)

        fun up(y: Int) = shows(PetFrame.LookAbove, MIN_STEP_MILLIS, 0, top(ON_HEAD_X, y, turn++))

        // It ducks under the ball as it lands: its head a row down, and the ball with it.
        fun lands() = shows(PetFrame.Purr, MIN_STEP_MILLIS, 0, top(ON_HEAD_X, ON_HEAD + 1, landing = true))

        fun bounce(height: Int) =
            arc(ON_HEAD_X, ON_HEAD_X, ON_HEAD, height).dropLast(1).map { (_, y) -> up(y) } + lands()
        val lying = top(ON_HEAD_X, ON_HEAD)
        val drop = listOf(-20, -14, -9).map(::up) + lands()
        val bounces = listOf(9, 6, 3).flatMap(::bounce)
        val flicks =
            if (lively) {
                List(2) { listOf(shows(PetFrame.Hop, 180, 0, top(ON_HEAD_X, ON_HEAD - 2))) + bounce(10) }.flatten()
            } else {
                emptyList()
            }
        // Facing the way the ball goes, as it does when it walks there.
        val away =
            listOf(lands().copy(face = 1)) +
                flight(ON_HEAD_X, ON_HEAD - 2, edge).mapIndexed { i, (x, y) ->
                    shows(
                        if (i == 0 &&
                            lively
                        ) {
                            PetFrame.Hop
                        } else {
                            PetFrame.LookUp
                        },
                        MIN_STEP_MILLIS,
                        1,
                        top(x, y, turn++),
                    )
                }
        return drop + bounces + shows(PetFrame.Happy, 500, 0, lying) + flicks + shows(PetFrame.Happy, 300, 0, lying) +
            away + loved(1)
    }

    /**
     * Ball, by its side (#347): thrown in from above, the ball lands right next to it, just past its picture, on the
     * side it faces, or where its lane of [reach] from [from] has no room for the ball there, on the other side, and it
     * turns to it. Where its lane is that short on both sides, on the side with more of it, if the row goes on far
     * enough past its picture there that the ball stays on the screen: the row ends [beyond] pixels past its picture
     * towards its end and [before] pixels towards its start. The ball bounces there a few times, turning, lower each
     * time and never away, as its eyes follow it, and lies still; [lively], it hops for joy. It takes the ball in its
     * mouth at once, holds it a moment, drops it by its side again, [lively] hops, and kicks it away: the ball flies
     * off the screen. It stays where it stands all along, however wide its lane. Null without [BALL_MARGIN] pixels of
     * room for the ball on either side.
     */
    private fun fetched(
        lively: Boolean,
        from: Int,
        reach: Int,
        beyond: Int,
        before: Int,
    ): List<PetStep>? {
        val start = from.coerceIn(0, reach)
        val way =
            when {
                reach - start >= BALL_MARGIN -> 1
                start >= BALL_MARGIN -> -1
                reach - start >= start -> if (beyond >= BALL_MARGIN) 1 else return null
                else -> if (before >= BALL_MARGIN) -1 else return null
            }
        var turn = 0

        fun bouncing(places: List<Pair<Int, Int>>) =
            places.mapIndexed { i, (x, y) ->
                val frame = if (y < EYES_UP) PetFrame.LookUp else PetFrame.Look
                shows(frame, MIN_STEP_MILLIS, way, ball(x, y, turn++, landing = i == places.lastIndex))
            }
        // Thrown in from above: it lands right in front of the pet and bounces there, lower each time.
        val landing =
            bouncing(listOf(AHEAD - 3 to -16, AHEAD - 2 to -9, AHEAD - 1 to -1, AHEAD to ON_GROUND)) +
                listOf(8, 5, 2).flatMap { height -> bouncing(arc(AHEAD, AHEAD, ON_GROUND, height)) } +
                shows(PetFrame.Look, 250, way, ball(AHEAD, ON_GROUND, turn))
        val lying = ball(AHEAD, ON_GROUND, turn)
        val joy = if (lively) hops(way) { listOf(lying) } else emptyList()
        // Up to its mouth, and out of it again: half the way in a step.
        val between = HELD.copy(x = (HELD.x + AHEAD) / 2 + 1, y = HELD.y - 1)
        val taken = listOf(shows(PetFrame.Look, MIN_STEP_MILLIS, way, between), shows(PetFrame.Look, 600, way, HELD))
        val dropped =
            listOf(
                shows(PetFrame.Look, MIN_STEP_MILLIS, way, between),
                shows(PetFrame.Look, MIN_STEP_MILLIS, way, ball(AHEAD, ON_GROUND - 4, 1)),
                shows(PetFrame.Look, MIN_STEP_MILLIS, way, ball(AHEAD, ON_GROUND, landing = true)),
                shows(PetFrame.Look, MIN_STEP_MILLIS, way, ball(AHEAD, ON_GROUND - 2, 2)),
                shows(PetFrame.Look, MIN_STEP_MILLIS, way, ball(AHEAD, ON_GROUND, landing = true)),
            )
        val home = ball(AHEAD, ON_GROUND, 3)
        val cheer = if (lively) hops(way) { listOf(home) } else emptyList()
        // A paw up, and off it goes, as it looks after it.
        val kicked =
            flight(AHEAD, ON_GROUND, if (way > 0) beyond else before).mapIndexed { i, (x, y) ->
                shows(if (i == 0) PetFrame.WalkStep else PetFrame.LookUp, MIN_STEP_MILLIS, way, ball(x, y, turn++))
            }
        return landing + joy + taken + dropped + cheer + shows(PetFrame.Look, 200, way, home) + kicked + loved(way)
    }

    private fun steps(vararg steps: Pair<PetFrame, Int>): List<PetStep> =
        steps.map { (frame, millis) -> PetStep(frame, millis.toLong()) }
}

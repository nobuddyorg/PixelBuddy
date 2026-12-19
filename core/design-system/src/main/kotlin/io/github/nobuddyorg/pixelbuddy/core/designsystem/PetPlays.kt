package io.github.nobuddyorg.pixelbuddy.core.designsystem

import kotlin.math.roundToInt
import kotlin.random.Random

/** What a find in a play moves with on each kind of pet ([PetSprites.findDrop]). */
enum class FindHold {
    /** Where its play places it: on the ground by its side, in its paws, up in the air. */
    Free,

    /** At its face, by its mouth or its ear: lower where its face is lower, and bobbing with it as it runs. */
    Face,

    /** On its head, also where that is lower. */
    Head,
}

/**
 * A find (#200) as a play shows it ([PetPlays]): [look] with its top left pixel [x] of the pet's pixels right of the
 * picture's left edge and [y] below its top, like a [PetPropAt]; turned [turn] quarter turns clockwise, and sunk [sunk]
 * rows into the ground, which hides them. Like a prop, it turns around with the pet; [hold] says what it moves with.
 */
data class PetFindAt(
    val look: FindLook,
    val x: Int,
    val y: Int,
    val turn: Int = 0,
    val sunk: Int = 0,
    val hold: FindHold = FindHold.Free,
)

/**
 * Now and then the pet takes one of its finds (#200) from its shelf and plays with it for a few seconds, by its side,
 * at its own pixel scale: it listens to the shell, tosses the leaf, spins the star piece on its nose, blows into the
 * cartridge, kicks the pebble, tickles itself with the feather, buries the acorn, turns the key, gazes at the moonstone
 * and blows on the melting snow crystal. Then the find goes back to the shelf: it is gone, and the pet stands as
 * usual. Only a little joy, like the cares: nothing is counted or kept.
 *
 * A play takes the place of about one idle moment in [CHANCE] ([PetAnimation.idle]), and only where the pet may
 * ([allowed]); which find, [pick] decides.
 */
object PetPlays {
    /** About one idle moment in this many is a play, where the pet may play. */
    const val CHANCE: Int = 9

    /**
     * A play needs this many of its pixels past its picture on one side, in its lane or else in the row, as the ball
     * does by its side (#347): so the find stays there as it lies, flies and lands, whichever way the pet looks.
     */
    const val MARGIN: Int = 10

    /** A play lasts at least this long, and no longer than [MAX_MILLIS]. */
    const val MIN_MILLIS: Long = 2_000
    const val MAX_MILLIS: Long = 4_500

    /**
     * Whether the pet may play now: in its lively or calm moods ([PetMood.Happy], [PetMood.Resting]), not asleep,
     * tired, snacking or dizzy; with motion ([still] false); not while it is cared for or angry ([busy]), nor while a
     * find waits to be picked up ([waiting]); and only with something on its [shelf].
     */
    fun allowed(
        mood: PetMood,
        still: Boolean,
        busy: Boolean,
        waiting: Boolean,
        shelf: List<FindLook>,
    ): Boolean = !still && !busy && !waiting && shelf.isNotEmpty() && (mood == PetMood.Happy || mood == PetMood.Resting)

    /** Whether this idle moment is one for a play: about one in [chance], as [random] says. */
    fun due(
        random: Random = Random.Default,
        chance: Int = CHANCE,
    ): Boolean = random.nextInt(chance.coerceAtLeast(1)) == 0

    /**
     * Which find of its [shelf] it plays with, as [random] picks: never the one it played with [last], unless that is
     * all it has. Null with an empty shelf.
     */
    fun pick(
        shelf: List<FindLook>,
        last: FindLook?,
        random: Random = Random.Default,
    ): FindLook? {
        val kinds = shelf.distinct()
        if (kinds.isEmpty()) return null
        return kinds.filter { it != last }.ifEmpty { kinds }.random(random)
    }

    /**
     * The play with [find] in [mood], [MIN_MILLIS] to [MAX_MILLIS] long. The find appears by its side, on the side it
     * faces where its lane, from [from] up to [reach], has [MARGIN] pixels of room past its picture, or else on the
     * other; where its lane is that short on both sides, on the side with more of it, if the row goes on far enough
     * past its picture there: [beyond] pixels towards its end, [before] towards its start. It turns to it, plays, puts it
     * down and the find is gone; the last step is its still frame, facing as usual, without anything by its side.
     * Only the pebble makes it run, after the pebble and back to where it stood, and only where it [walks] and its lane
     * has room for that. Lively it hops for joy now and then; resting it plays as calmly. [dark], the moonstone glows
     * brighter. Null without room for the find on either side.
     */
    fun play(
        find: FindLook,
        mood: PetMood,
        from: Int = 0,
        reach: Int = 0,
        beyond: Int = 0,
        before: Int = 0,
        walks: Boolean = true,
        dark: Boolean = false,
        random: Random = Random.Default,
    ): List<PetStep>? {
        val start = from.coerceIn(0, reach.coerceAtLeast(0))
        val way =
            when {
                reach - start >= MARGIN -> 1
                start >= MARGIN -> -1
                reach - start >= start -> if (beyond >= MARGIN) 1 else return null
                else -> if (before >= MARGIN) -1 else return null
            }
        val room = (if (way > 0) reach - start else start) - MARGIN
        val play = Play(find, way, lively = mood == PetMood.Happy)
        play.show(PetFrame.Look, 400, play.lying())
        when (find) {
            FindLook.Shell -> play.listened()
            FindLook.Leaf -> play.tossed(hat = random.nextBoolean())
            FindLook.StarPiece -> play.spun()
            FindLook.Cartridge -> play.blown()
            FindLook.Pebble -> play.kicked(run = if (walks) room.coerceIn(0, PEBBLE_RUN) else 0)
            FindLook.Feather -> play.tickled()
            FindLook.Acorn -> play.buried()
            FindLook.Key -> play.unlocked()
            FindLook.MoonStone -> play.gazed(dark)
            FindLook.SnowCrystal -> play.melted()
        }
        // Put down by its side, and back on the shelf: it stands as usual.
        play.show(PetFrame.Look, 240, play.lying())
        return play.steps + PetStep(PetAnimation.rest(mood), END_MILLIS)
    }

    /** How long it stands at the end, as usual, before the pause after a script. */
    private const val END_MILLIS: Long = 300

    /** The pebble flies at most this many pixels on before it lands, and it runs after it as far. */
    private const val PEBBLE_RUN = 5

    /** On the ground by its side, just past its picture. */
    private const val GROUND_X = 14
    private const val GROUND_Y = 6

    /** In its paws by its side. */
    private const val HELD_X = 11
    private const val HELD_Y = 4

    /** A play being written: its steps so far, with [look] on the side [way], facing it. */
    private class Play(
        val look: FindLook,
        val way: Int,
        val lively: Boolean,
    ) {
        val steps = mutableListOf<PetStep>()

        /** Up for joy where it is lively; happy eyes where it is calm. */
        val joy: PetFrame get() = if (lively) PetFrame.Hop else PetFrame.Happy

        fun show(
            frame: PetFrame,
            millis: Long,
            find: PetFindAt?,
            vararg props: PetPropAt,
            move: Int = 0,
        ) {
            // Up in a hop, what it holds goes up with it; what lies on the ground stays there.
            val lifted =
                if (frame == PetFrame.Hop && find != null &&
                    find != lying()
                ) {
                    find.copy(y = find.y - 2)
                } else {
                    find
                }
            steps += PetStep(frame, millis, move = move, face = way, props = props.toList(), find = lifted)
        }

        fun at(
            x: Int,
            y: Int,
            turn: Int = 0,
            hold: FindHold = FindHold.Free,
            sunk: Int = 0,
        ) = PetFindAt(look, x, y, turn, sunk, hold)

        fun lying() = at(GROUND_X, GROUND_Y)

        fun held() = at(HELD_X, HELD_Y)

        /** Taken up from the ground into its paws. */
        fun take() = show(PetFrame.Look, 160, held())

        /** The shell: held to its ear, it listens with its eyes shut, little "~" floating up. */
        fun listened() {
            take()
            val ear = at(11, 0, hold = FindHold.Face)
            repeat(6) { i ->
                val wave = { lift: Int -> PetPropAt(PetProp.Wave, if (lift % 2 == 0) 14 else 15, -1 - 3 * lift) }
                show(if (i % 3 == 2) PetFrame.Blink else PetFrame.Happy, 300, ear, wave(i % 3), wave(i % 3 + 3))
            }
            show(joy, 240, held())
        }

        /**
         * The leaf: tossed up over its head, it zigzags down, turning as it goes, as the pet looks up after it; it
         * lands on its head and stays there for a moment as a hat ([hat]), or it catches it in its paws.
         */
        fun tossed(hat: Boolean) {
            take()
            show(joy, 160, at(9, -3))
            show(PetFrame.LookAbove, 120, at(6, -9))
            show(PetFrame.LookAbove, 160, at(4, -13))
            listOf(0 to -11, 6 to -9, 1 to -7, 6 to -5).forEachIndexed { i, (x, y) ->
                show(PetFrame.LookAbove, 200, at(x, y, turn = (i + 1) % 2))
            }
            if (hat) {
                val worn = at(3, -6, turn = 1, hold = FindHold.Head)
                show(PetFrame.Happy, 500, worn)
                show(joy, 200, worn)
                show(PetFrame.Happy, 300, worn)
                // It slides off to its side.
                show(PetFrame.Look, 140, at(9, -2))
                show(PetFrame.Look, 140, at(13, 3))
            } else {
                show(PetFrame.Look, 160, at(9, 0))
                show(PetFrame.Happy, 500, held())
                show(joy, 200, held())
            }
        }

        /** The star piece: up on its nose, it spins there, a quarter a step, twinkling, then drops into its paws. */
        fun spun() {
            take()
            show(joy, 160, at(5, -4, hold = FindHold.Head))
            show(PetFrame.LookAbove, 160, at(3, -8, hold = FindHold.Head))
            repeat(8) { i ->
                val twinkle = if (i % 2 == 0) PetProp.Sparkle else PetProp.SparkleOther
                show(PetFrame.LookAbove, 140, at(3, -8, turn = i % 4, hold = FindHold.Head), PetPropAt(twinkle, 1, -5))
            }
            show(PetFrame.Look, 120, at(8, -1))
            show(PetFrame.Happy, 400, held())
        }

        /**
         * The cartridge: turned with its contacts to its mouth, it blows into it, three times; then a little "beep"
         * of a note rises from it, happy pixels popping around.
         */
        fun blown() {
            take()
            val toMouth = at(9, 6, turn = 1, hold = FindHold.Face)
            repeat(3) {
                // The dust puffs out at its other end.
                show(PetFrame.Blink, 240, toMouth, PetPropAt(PetProp.Puff, 18, 8))
                show(PetFrame.Look, 160, toMouth)
            }
            show(PetFrame.Happy, 300, held(), PetPropAt(PetProp.Note, 15, -1))
            show(joy, 300, held(), PetPropAt(PetProp.Note, 15, -4), PetPropAt(PetProp.Pixels, 2, -4))
            show(PetFrame.Happy, 300, held(), PetPropAt(PetProp.Note, 15, -7), PetPropAt(PetProp.PixelsOther, 2, -5))
        }

        /**
         * The pebble: kicked like a little ball, it flies [run] pixels on, rolling, and lands by its side; it runs
         * after it, takes it in its mouth and brings it back to where it stood, and drops it by its side again.
         * Without room to run it kicks it up, and the pebble comes down where it lay.
         */
        fun kicked(run: Int) {
            show(PetFrame.WalkStep, 160, lying())
            val flight = arc(GROUND_X, GROUND_X + run, GROUND_Y, height = if (run > 0) 4 else 6)
            flight.forEachIndexed { i, (x, y) ->
                show(if (y < GROUND_Y - 2) PetFrame.LookUp else PetFrame.Look, 120, at(x, y, turn = i + 1))
            }
            if (run > 0) {
                // After it, a pixel a step, until it lies by its side again.
                repeat(run) { i ->
                    val frame = if (i % 2 == 0) PetFrame.Walk else PetFrame.WalkStep
                    show(frame, 130, at(GROUND_X + run - i - 1, GROUND_Y), move = way)
                }
            }
            val carried = at(3, 6, hold = FindHold.Face)
            show(PetFrame.Look, 160, at(9, 4))
            show(PetFrame.Happy, 200, carried)
            repeat(run) { i ->
                val frame = if (i % 2 == 0) PetFrame.Walk else PetFrame.WalkStep
                steps += PetStep(frame, 130, move = -way, find = carried)
            }
            show(PetFrame.Look, 160, at(9, 4))
            show(joy, 240, lying())
        }

        /** The feather: it tickles itself under its chin and on its belly, giggling, until it sneezes. */
        fun tickled() {
            take()
            repeat(6) { i ->
                val (x, y) = if (i % 2 == 0) 6 to 4 else 7 to 2
                show(if (i % 2 == 0) PetFrame.Grin else PetFrame.Happy, 170, at(x, y))
            }
            // Ah... ah...
            show(PetFrame.Squint, 240, at(5, 1))
            show(PetFrame.Squint, 240, at(5, 0))
            // ...choo! The feather flies off and floats down by its side.
            show(joy, 300, at(10, -4), PetPropAt(PetProp.Sneeze, 9, 7))
            show(PetFrame.LookUp, 180, at(13, -2))
            show(PetFrame.LookUp, 180, at(12, 2))
        }

        /** The acorn: it nibbles it by its cheek, buries it by its side, waits a moment and digs it up again. */
        fun buried() {
            take()
            val cheek = at(9, 6, hold = FindHold.Face)
            listOf(PetFrame.Munch, PetFrame.MunchDown, PetFrame.Munch, PetFrame.MunchDown).forEach { frame ->
                show(frame, 200, cheek)
            }
            show(PetFrame.Look, 160, lying())
            // Down it goes, the soil heaping up over it, clods flying.
            val down = listOf(3 to PetProp.MoundLow, 6 to PetProp.Mound, FindSprites.SIZE to PetProp.Mound)
            down.forEachIndexed { i, (sunk, heap) ->
                val frame = if (i % 2 == 0) PetFrame.WalkStep else PetFrame.Walk
                show(frame, 180, at(GROUND_X, GROUND_Y, sunk = sunk), mound(heap), PetPropAt(PetProp.Clods, 15, 6))
            }
            show(PetFrame.Look, 360, null, mound(PetProp.Mound))
            show(PetFrame.Blink, 160, null, mound(PetProp.Mound))
            // And up again.
            listOf(6 to PetProp.Mound, 3 to PetProp.MoundLow).forEachIndexed { i, (sunk, heap) ->
                val frame = if (i % 2 == 0) PetFrame.WalkStep else PetFrame.Walk
                show(frame, 180, at(GROUND_X, GROUND_Y, sunk = sunk), mound(heap), PetPropAt(PetProp.Clods, 15, 5))
            }
            show(joy, 300, lying())
        }

        private fun mound(prop: PetProp) = PetPropAt(prop, 15, 12)

        /**
         * The key: it turns it in the air, a quarter a step, by a little padlock; in the lock it turns once more, the
         * lock clicks open and a heart pops up.
         */
        fun unlocked() {
            take()
            val lock = PetPropAt(PetProp.Lock, 16, -1)
            repeat(4) { i -> show(PetFrame.LookUp, 180, at(8, -3, turn = i), lock) }
            show(PetFrame.Look, 200, at(7, 2, turn = 3), lock)
            show(PetFrame.Look, 160, at(7, 2, turn = 0), lock)
            val open = PetPropAt(PetProp.LockOpen, 16, -1)
            show(PetFrame.Happy, 300, at(7, 2, turn = 0), open, PetPropAt(PetProp.Heart, 16, -8))
            show(joy, 300, at(7, 2, turn = 0), open, PetPropAt(PetProp.Heart, 16, -11))
        }

        /** The moonstone: held up, it gazes at it as it glows softly, brighter at night ([dark]). */
        fun gazed(dark: Boolean) {
            take()
            val up = at(11, 1)

            fun glow(prop: PetProp?) = listOfNotNull(prop?.let { PetPropAt(it, 9, -1) }).toTypedArray()
            val soft = if (dark) PetProp.Glow else null
            val bright = if (dark) PetProp.GlowBright else PetProp.Glow
            listOf(soft, bright, soft, bright, soft, bright).forEachIndexed { i, prop ->
                show(if (i < 4) PetFrame.Look else PetFrame.Happy, 320, up, *glow(prop))
            }
        }

        /**
         * The snow crystal: it melts in its paws, smaller and smaller, dripping; the pet blows on it, and it is whole
         * again as a few snowflakes fall around it.
         */
        fun melted() {
            take()
            val drip = PetPropAt(PetProp.Drop, 15, 12)
            show(PetFrame.Look, 300, null, PetPropAt(PetProp.Melting, 12, 6), drip)
            show(PetFrame.LookUp, 300, null, PetPropAt(PetProp.Melted, 14, 8), drip.copy(y = 13))
            repeat(2) {
                show(PetFrame.Blink, 260, null, PetPropAt(PetProp.Melted, 14, 8), PetPropAt(PetProp.Puff, 10, 8))
                show(PetFrame.Look, 160, null, PetPropAt(PetProp.Melting, 12, 6))
            }
            listOf(0, 3, 6).forEachIndexed { i, fall ->
                val flake = if (i % 2 == 0) PetProp.Flake else PetProp.FlakeOther
                val other = if (i % 2 == 0) PetProp.FlakeOther else PetProp.Flake
                show(
                    if (i == 1) joy else PetFrame.Happy,
                    260,
                    held(),
                    PetPropAt(flake, 0, -8 + fall),
                    PetPropAt(other, 8, -11 + fall),
                    PetPropAt(flake, 17, -6 + fall),
                )
            }
        }

        /**
         * A short hop from column [x] to [toX], up to [height] rows above [floor] and down again, a place a step; the
         * last is where it lands.
         */
        private fun arc(
            x: Int,
            toX: Int,
            floor: Int,
            height: Int,
        ): List<Pair<Int, Int>> {
            val count = maxOf(toX - x, 4)
            return (1..count).map { i ->
                val up = (4.0 * height * i * (count - i) / (count * count)).roundToInt()
                x + ((toX - x) * i.toDouble() / count).roundToInt() to floor - up
            }
        }
    }
}

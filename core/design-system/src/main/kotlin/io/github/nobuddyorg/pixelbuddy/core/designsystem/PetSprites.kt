package io.github.nobuddyorg.pixelbuddy.core.designsystem

/**
 * The pixel pet's moods (#94). What decides them is home's: the time, the battery and the pixel world (#101). None of
 * them is sad: tired only mirrors a low battery, resting a busy phone.
 */
enum class PetMood {
    /** Awake and lively: by day, or when the phone was busy lately (#101). */
    Happy,

    /** Asleep at night, or after a calm half hour (#101). */
    Sleepy,

    /** Calm, with heavy eyes: a few clouds on the day's sky (#101). */
    Resting,

    /** Ears down, eyes heavy: the battery is low, like the red HP bar. */
    Tired,

    /** Snacking on a bolt while the phone charges. */
    Charging,
}

/** Every picture the pet has: each mood's still frame and the few it moves through. */
enum class PetFrame {
    Rest,
    Blink,
    Hop,

    /** A step to the right, looking that way, the left paw tucked up; mirrored while it walks left. */
    Walk,

    /** The next step: the right paw tucked up. */
    WalkStep,

    /** Standing, looking right; mirrored, it looks left. */
    Look,

    /** Happy eyes, for a hello. */
    Happy,
    Sleep,
    SleepBreath,

    /** One eye open while asleep, for a hello. */
    Peek,
    Drowsy,

    /** Resting, breathing out: the head a row lower. */
    DrowsyBreath,
    Tired,
    TiredBlink,

    /** Snacking: holding its bolt, eyes closed happily, mouth shut; also the still frame while the phone charges. */
    Charging,

    /** Taking a bite: the mouth a little open, the whole bolt still there. */
    Bite,

    /** Chewing, the bolt's top bitten off: the mouth a little wider, then [ChewOther] as it is. */
    Chew,
    ChewOther,

    /** Shaken: brows down, mouth open, a spark of anger above its ear. */
    Angry,

    /** Stomping while angry: the left paw up, then [StompOther] the right. */
    Stomp,
    StompOther,
}

/**
 * The pet, "Buddy" (#94): a small cat-like critter with square ears and a curled tail, an original design, as rows of
 * [SIZE] × [SIZE] pixels. The critter stands on the bottom row, its left edge one pixel in, so it lines up with the
 * icons above it; the top two rows stay free for a hop, the columns right of it for its tail, the bolt and the "z".
 * Every pixel of it that borders the sky has a dark outline next to it, so it shows on every sky and in every colour.
 *
 * Characters: `.` clear, `o` outline, `b` body, `s` shade (ears, belly), `e` eye, `w` the eyes' shine, `z` light (the
 * sleeping "z" and the bolt, which float on the sky like home's text).
 */
object PetSprites {
    const val SIZE: Int = 16

    /** The characters a frame is drawn with. */
    const val PIXELS: String = ".obsewz"

    private val REST =
        listOf(
            "................",
            "................",
            ".oooo....oooo...",
            ".obso....osbo...",
            ".obsoooooosbo...",
            ".obbbbbbbbbbo...",
            ".obbbbbbbbbbo...",
            ".obwebbbbwebo...",
            ".obeebbbbeebo...",
            ".obbbbbbbbbbo...",
            "..obbbeebbbo....",
            "..obssssssbo.o..",
            ".obbssssssbbobo.",
            ".obbssssssbbobo.",
            ".obbbbbbbbbbbo..",
            "..obooooooboo...",
        )

    /** The eyes' two rows and where each eye starts. */
    private const val EYES = 7
    private val EYE_COLUMNS = listOf(3, 9)

    private fun List<String>.eyes(
        top: String,
        bottom: String,
    ): List<String> = EYE_COLUMNS.fold(this) { rows, x -> rows.with(EYES, x, top).with(EYES + 1, x, bottom) }

    /** Closed: a line where the eyes were. */
    private val BLINK = REST.eyes("bb", "ee")

    /** Asleep: eyes closed, ears let down by a row. */
    private val ASLEEP =
        BLINK.patch(2, 0, "................", ".oooo....oooo...", ".obsoooooosbo...")

    private val SLEEP = ASLEEP.patch(0, 13, "zzz", "..z", ".z.", "zzz")

    /** Heavy eyes: a dark lid over the lower half. */
    private val DROWSY = REST.eyes("oo", "we")

    /** Looking right, the way it walks: the eyes a pixel over. */
    private val LOOKING = REST.patch(EYES, 3, "bwe   bwe", "bee   bee")

    /**
     * Snacking while the phone charges: eyes closed in two little happy arches (^ ^) over the eyes' columns, nothing
     * else of the face changed. The bolt stays on the sky next to its cheek, light like home's text: drawn on the body
     * it would be a dark blob, and vanish on a light skin. It stays in one place; only the bites take its top off.
     */
    private val SNACKING = REST.patch(EYES, 3, "beb  beb", "ebe  ebe")

    /** The bolt by its cheek, bottom on row 10 above the tail, top first; a bite takes its top [BITE_ROWS] off. */
    private val BOLT = listOf("..z", ".zz", "zzz", ".z.", "z..")
    private const val BOLT_X = 13
    private const val BOLT_BOTTOM = 10
    private const val BITE_ROWS = 2

    private fun List<String>.bolt(bitten: Boolean): List<String> {
        val bolt = if (bitten) BOLT.drop(BITE_ROWS) else BOLT
        return patch(BOLT_BOTTOM + 1 - bolt.size, BOLT_X, *bolt.toTypedArray())
    }

    /** Angry: brows slanting down to the middle over the eyes, the mouth wide open, a spark by its right ear. */
    private val ANGRY =
        REST
            .with(6, 3, "e")
            .with(6, 10, "e")
            .with(EYES, 3, "be")
            .with(EYES, 9, "eb")
            .with(10, 5, "eeee")
            .patch(0, 13, "z.z", ".z.", "z.z")

    private val FRAMES: Map<PetFrame, List<String>> =
        mapOf(
            PetFrame.Rest to REST,
            PetFrame.Blink to BLINK,
            // Two rows up, off the ground, the paws outlined below too.
            PetFrame.Hop to REST.drop(2) + "...o......o....." + ".".repeat(SIZE),
            // One paw tucked up under the outline, then the other.
            PetFrame.Walk to LOOKING.with(SIZE - 1, 3, "o"),
            PetFrame.WalkStep to LOOKING.with(SIZE - 1, 10, "o"),
            PetFrame.Look to LOOKING,
            // Eyes as two little arches.
            PetFrame.Happy to REST.patch(EYES, 2, "beeb  beeb", "ebbe  ebbe"),
            PetFrame.Sleep to SLEEP,
            // Breathing: the head a row lower, a smaller "z" drifting up.
            PetFrame.SleepBreath to
                (ASLEEP.take(3) + ASLEEP.drop(2).take(7) + ASLEEP.drop(10)).patch(0, 14, "zz", ".z", "z.", "zz"),
            PetFrame.Peek to SLEEP.with(EYES, 3, "we"),
            PetFrame.Drowsy to DROWSY,
            PetFrame.DrowsyBreath to DROWSY.take(2) + ".".repeat(SIZE) + DROWSY.drop(2).take(7) + DROWSY.drop(10),
            // Ears down like asleep, eyes heavy.
            PetFrame.Tired to DROWSY.patch(2, 0, "................", ".oooo....oooo...", ".obsoooooosbo..."),
            PetFrame.TiredBlink to ASLEEP,
            // Mouth wide open, the whole bolt by its cheek.
            PetFrame.Charging to SNACKING.bolt(bitten = false),
            // The mouth two pixels high, not a wide hole.
            PetFrame.Bite to SNACKING.patch(10, 6, "ee", "ee").bolt(bitten = false),
            // Chewing is small: the mouth a pixel wider each side, then as it was.
            PetFrame.Chew to SNACKING.with(10, 5, "eeee").bolt(bitten = true),
            PetFrame.ChewOther to SNACKING.bolt(bitten = true),
            PetFrame.Angry to ANGRY,
            // A paw up under the outline, like walking, but facing on.
            PetFrame.Stomp to ANGRY.with(SIZE - 1, 3, "o"),
            PetFrame.StompOther to ANGRY.with(SIZE - 1, 10, "o"),
        )

    /** The heart a hello shows in the bubble above the pet, `X` for a pixel. */
    val HEART: List<String> =
        listOf(
            ".XX.XX.",
            "XXXXXXX",
            "XXXXXXX",
            ".XXXXX.",
            "..XXX..",
            "...X...",
        )

    /** The rows of [frame], top to bottom, each [SIZE] characters of [PIXELS]. */
    fun rows(frame: PetFrame): List<String> = FRAMES.getValue(frame)

    /** [this] with [text] written into row [y] from column [x]; a space keeps what is there. */
    private fun List<String>.with(
        y: Int,
        x: Int,
        text: String,
    ): List<String> =
        mapIndexed { row, line ->
            if (row != y) {
                line
            } else {
                buildString {
                    line.forEachIndexed { column, c -> append(text.getOrNull(column - x)?.takeIf { it != ' ' } ?: c) }
                }
            }
        }

    /** [this] with the [rows] written in from row [y] and column [x]. */
    private fun List<String>.patch(
        y: Int,
        x: Int,
        vararg rows: String,
    ): List<String> = rows.foldIndexed(this) { i, frame, text -> frame.with(y + i, x, text) }
}

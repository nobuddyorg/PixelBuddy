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

    /**
     * Dizzy after a busy half hour on the phone (opt-in), more the busier it was: swirly eyes and little stars. It gets
     * better by itself, bit by bit, once the phone is put down; nothing is needed and nothing goes down.
     */
    Dizzy,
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

    /** Snacking: a bolt by its side, eyes closed happily; also the still frame while the phone charges. */
    Charging,

    /** Taking the bolt in: a smaller bolt at its cheek. */
    Take,

    /** The bolt at its mouth, going in. */
    Bite,

    /** Chewing, the bolt gone: the mouth a pixel wider, then [ChewOther] as it is. */
    Chew,
    ChewOther,

    /** Shaken: brows down, mouth open, a spark of anger above its ear. */
    Angry,

    /** Stomping while angry: the left paw up, then [StompOther] the right. */
    Stomp,
    StompOther,

    /** Fed: a treat, a drumstick, waits by its side, and it looks at it. */
    Treat,

    /** The treat at its mouth, eyes closed happily; then it chews like a bolt ([Chew], [ChewOther]). */
    TreatBite,

    /** Petted: a brush on its left ear, happy eyes; then [Purr]. */
    Brush,

    /** The brush over its right ear, the head leaning a row down into it, purring. */
    Purr,

    /** Playing: a round ball high up by its side, and it looks at it. */
    BallUp,

    /** The ball lower, bouncing by its side. */
    BallDown,

    /** Dizzy: spiral eyes, the mouth a pixel off to one side, little stars above its head. */
    Dizzy,

    /** The spirals a quarter turn on, the mouth the other way, the stars further round; then [DizzyHalf]... */
    DizzyQuarter,
    DizzyHalf,
    DizzyThreeQuarters,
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
     * Snacking while the phone charges: eyes closed in two little happy arches (^ ^) over the eyes' columns. A bolt
     * waits on the sky by its side, light like home's text; it takes a smaller one to its cheek, then to its mouth,
     * and chews once it is gone. Over the body the bolt has a dark outline, so it shows on a light skin too.
     */
    private val SNACKING = REST.patch(EYES, 3, "beb  beb", "ebe  ebe")

    /** The bolt waiting by its side, rows 6 to 10 right of the body, above the tail. */
    private val WAITING = SNACKING.patch(6, 13, "..z", ".zz", "zzz", ".z.", "z..")

    /** A small bolt (`.z`, `zz`, `z.`) at its right cheek, outlined; a space keeps what is there. */
    private val TAKEN = SNACKING.patch(8, 10, " ozo", "ozzo", "ozo")

    /** The small bolt in front of its mouth, going in, outlined. */
    private val BITING = SNACKING.patch(8, 6, "  o", " ozo", "ozzo", "ozo", " o")

    /** Angry: brows slanting down to the middle over the eyes, the mouth wide open, a spark by its right ear. */
    private val ANGRY =
        REST
            .with(6, 3, "e")
            .with(6, 10, "e")
            .with(EYES, 3, "be")
            .with(EYES, 9, "eb")
            .with(10, 5, "eeee")
            .patch(0, 13, "z.z", ".z.", "z.z")

    /** Happy eyes, as two little arches. */
    private val HAPPY = REST.patch(EYES, 2, "beeb  beeb", "ebbe  ebbe")

    /**
     * A treat (#94), light like the bolt, waits by its side at the height of its eyes, which look at it: a drumstick,
     * the meat up and the bone sticking out below. Then a smaller bite is at its mouth, outlined, so it shows on a light
     * skin too.
     */
    private val TREAT = LOOKING.patch(6, 13, ".zz", "zzz", "zz.", "z..")
    private val TREAT_BITE = SNACKING.patch(9, 5, "oooo", "ozzo", "oooo")

    /**
     * Petted: a little brush, light like the "z", its bristles down and its handle to the right. In the free top rows
     * it strokes over the left ear while the pet looks up happily, then over the right one as it leans its head a row
     * down into it ([PURR]).
     */
    private val BRUSH = listOf("zzzzzzz", "z.z.z..")
    private val PURR = HAPPY.take(2) + ".".repeat(SIZE) + HAPPY.drop(2).take(7) + HAPPY.drop(10)

    /** A round ball by its side, high up and lower down, and it looks at it. */
    private val BALL = listOf(".z.", "zzz", ".z.")
    private val BALL_UP = LOOKING.patch(0, 13, *BALL.toTypedArray())
    private val BALL_DOWN = LOOKING.patch(8, 13, *BALL.toTypedArray())

    /**
     * Dizzy: each eye a little spiral, three by three where the eyes are, a pixel in from the face's outline, both
     * turning the same way a quarter turn a frame, like a cartoon's dizzy spell. The mouth goes a pixel off to one side
     * and then the other, and two little stars, light like the "z", circle above its head in the free top rows.
     */
    private val SPIRAL = listOf("eeb", "ebe", "eee")

    /** [SPIRAL] turned [quarters] quarter turns clockwise. */
    private fun spiral(quarters: Int): List<String> =
        (0 until quarters).fold(SPIRAL) { rows, _ ->
            rows.indices.map { x ->
                rows.indices
                    .reversed()
                    .map { y -> rows[y][x] }
                    .joinToString("")
            }
        }

    /** Where the two stars are in each frame, in the top two rows: going round its head. */
    private val STARS =
        listOf(
            listOf(2 to 0, 10 to 1),
            listOf(5 to 1, 13 to 0),
            listOf(9 to 0, 1 to 1),
            listOf(12 to 1, 6 to 0),
        )

    private fun dizzy(quarters: Int): List<String> {
        val eye = spiral(quarters)
        val mouth = if (quarters % 2 == 0) REST.with(10, 5, "eeb") else REST.with(10, 6, "bee")
        val eyes = mouth.patch(6, 3, *eye.toTypedArray()).patch(6, 8, *eye.toTypedArray())
        return STARS[quarters].fold(eyes) { rows, (x, y) -> rows.with(y, x, "z") }
    }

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
            PetFrame.Happy to HAPPY,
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
            PetFrame.Charging to WAITING,
            PetFrame.Take to TAKEN,
            PetFrame.Bite to BITING,
            // Chewing is small: the mouth a pixel wider each side, then as it was.
            PetFrame.Chew to SNACKING.with(10, 5, "eeee"),
            PetFrame.ChewOther to SNACKING,
            PetFrame.Angry to ANGRY,
            // A paw up under the outline, like walking, but facing on.
            PetFrame.Stomp to ANGRY.with(SIZE - 1, 3, "o"),
            PetFrame.StompOther to ANGRY.with(SIZE - 1, 10, "o"),
            PetFrame.Treat to TREAT,
            PetFrame.TreatBite to TREAT_BITE,
            PetFrame.Brush to HAPPY.patch(0, 1, *BRUSH.toTypedArray()),
            // The head a row lower, like resting's breath, the body and paws where they were; the brush follows it.
            PetFrame.Purr to PURR.patch(1, 9, *BRUSH.toTypedArray()),
            PetFrame.BallUp to BALL_UP,
            PetFrame.BallDown to BALL_DOWN,
            PetFrame.Dizzy to dizzy(0),
            PetFrame.DizzyQuarter to dizzy(1),
            PetFrame.DizzyHalf to dizzy(2),
            PetFrame.DizzyThreeQuarters to dizzy(3),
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

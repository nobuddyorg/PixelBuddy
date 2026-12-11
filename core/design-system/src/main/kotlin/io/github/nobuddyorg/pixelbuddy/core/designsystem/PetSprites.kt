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

    /** Eating its treat: the mouth wide open, eyes closed happily. */
    Munch,

    /** Biting down on it: the mouth shut and the whole head a row down; with [Munch] it chews, its face working. */
    MunchDown,

    /** Shaken: brows down, mouth open, a spark of anger above its ear. */
    Angry,

    /** Stomping while angry: the left paw up, then [StompOther] the right. */
    Stomp,
    StompOther,

    /** Looking up to the right, at what falls or bounces there: the eyes a row up and a pixel over. */
    LookUp,

    /** Looking straight up, at what is above its head: the eyes a row up. */
    LookAbove,

    /** Petted: happy eyes, the head leaning a row down into the brush, purring. */
    Purr,

    /** Dizzy: spiral eyes, the mouth a pixel off to one side, little stars above its head. */
    Dizzy,

    /** The spirals a quarter turn on, the mouth the other way, the stars further round; then [DizzyHalf]... */
    DizzyQuarter,
    DizzyHalf,
    DizzyThreeQuarters,

    /** Eyes squeezed shut (> <), as water runs over its head. */
    Squint,

    /** A wide grin showing its teeth, as they are brushed. */
    Grin,
}

/**
 * What a care brings along (#94, [PetCare]): little pictures of their own, drawn with the pet and moved around it by
 * its script ([PetPropAt]), so a ball can bounce away and a brush can sweep over its ears.
 */
enum class PetProp {
    /** A ball with a band around it: the next three are the same ball, turned on a bit each. */
    Ball,
    BallQuarter,
    BallHalf,
    BallThreeQuarters,

    /** The ball as it lands: squashed flat and wide for a moment. */
    BallFlat,

    /** A treat: a drumstick as it drops and lies by its side, the meat up and the bone sticking out below. */
    Drumstick,

    /** The drumstick as it holds it to its mouth: lying, the meat first and the bone behind. */
    DrumstickHeld,

    /** After the first bite: half the meat is gone. */
    DrumstickBitten,

    /** After the second: only the bone, lying. */
    Bone,

    /** The bone upright: thrown away, it turns over and over. */
    BoneTurned,

    /** A brush: its back and handle, the bristles down. */
    Brush,

    /** A big twinkle and a small one: brushed, it shines. */
    Sparkle,

    /** The twinkles the other way round. */
    SparkleOther,

    /** A drop of water, falling on its head. */
    Drop,

    /** A shampoo bottle upside down, its cap down, and the same squeezed, a blob of shampoo coming out. */
    Bottle,
    BottleSqueezed,

    /** A blob of shampoo. */
    Blob,

    /** Foam on its head, over its ears, bubbling one way and the other; then, rinsed, a little of it. */
    Foam,
    FoamOther,
    FoamLittle,

    /** A bubble rising from the foam. */
    Bubble,

    /** Drops flying off both its sides as it shakes itself dry, wider than it; then the drops further on. */
    Splash,
    SplashOther,

    /** A blanket with a pattern, over its body from its mouth to the ground. */
    Blanket,

    /** A toothbrush lying, the bristles up at its right end. */
    Toothbrush,

    /** Toothpaste froth at the corner of its mouth. */
    Froth,

    /** A glass of water. */
    Glass,
}

/**
 * [prop] with its top left pixel [x] of the pet's pixels right of the picture's left edge and [y] below its top; both
 * may lie outside the picture. Like the picture, it turns around with the pet: right is the way the pet looks.
 */
data class PetPropAt(
    val prop: PetProp,
    val x: Int,
    val y: Int,
)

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

    /** Looking up to the right: the eyes a row higher than [LOOKING]. */
    private val LOOKING_UP = REST.patch(6, 3, "bwe   bwe", "bee   bee", "bbb   bbb")

    /** Looking straight up: the eyes a row higher than at [REST]. */
    private val LOOKING_ABOVE = REST.patch(6, 3, "we    we", "ee    ee", "bb    bb")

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
            // Open two rows high; shut, the head comes down a row onto the mouth, like purring.
            PetFrame.Munch to SNACKING.patch(10, 5, "eeee", "eeee"),
            PetFrame.MunchDown to SNACKING.with(10, 5, "eeee").headDown(),
            PetFrame.Angry to ANGRY,
            // A paw up under the outline, like walking, but facing on.
            PetFrame.Stomp to ANGRY.with(SIZE - 1, 3, "o"),
            PetFrame.StompOther to ANGRY.with(SIZE - 1, 10, "o"),
            PetFrame.LookUp to LOOKING_UP,
            PetFrame.LookAbove to LOOKING_ABOVE,
            // The head a row lower, like resting's breath, the body and paws where they were.
            PetFrame.Purr to HAPPY.headDown(),
            PetFrame.Dizzy to dizzy(0),
            PetFrame.DizzyQuarter to dizzy(1),
            PetFrame.DizzyHalf to dizzy(2),
            PetFrame.DizzyThreeQuarters to dizzy(3),
            // Each eye a little arrow pointing to the middle: > <.
            PetFrame.Squint to REST.patch(6, 3, "ebb  bbe", "beb  beb", "ebb  bbe"),
            // The mouth wide, a row of light teeth in it.
            PetFrame.Grin to HAPPY.patch(10, 4, "ewwwwe", " eeee"),
        )

    /**
     * The characters a prop is drawn with: the picture's, `m` for a treat's meat, the ball's band and the shampoo, and
     * `a` for water.
     */
    const val PROP_PIXELS: String = PIXELS + "ma"

    /**
     * The props, in [PROP_PIXELS]. The ball, the drumstick and the bone have the pet's dark outline, so they show on
     * every sky and on the pet itself: the ball light with a band that turns with it, the band and the meat in a colour
     * of their own, the same for every pet, the bone light. The brush and the twinkles float on the sky like the "z". The four
     * balls are as high and wide each, and so are the drumstick it holds and what is left of it after a bite, so one
     * takes the other's place.
     */
    private val PROPS: Map<PetProp, List<String>> =
        mapOf(
            PetProp.Ball to listOf("..oo..", ".ommo.", "ozmmzo", "ozmmzo", ".ommo.", "..oo.."),
            PetProp.BallQuarter to listOf("..oo..", ".ozmo.", "ozzmmo", "ommzzo", ".omzo.", "..oo.."),
            PetProp.BallHalf to listOf("..oo..", ".ozzo.", "ommmmo", "ommmmo", ".ozzo.", "..oo.."),
            PetProp.BallThreeQuarters to listOf("..oo..", ".omzo.", "ommzzo", "ozzmmo", ".ozmo.", "..oo.."),
            PetProp.BallFlat to listOf(".oooooo.", "ozzmmzzo", "ozzmmzzo", ".oooooo."),
            PetProp.Drumstick to
                listOf("..oooo.", ".ommmmo", ".ommmmo", ".ommmmo", "..ommmo", ".ozooo.", "ozzo...", ".oo...."),
            PetProp.DrumstickHeld to listOf(".oooo....", "ommmmooo.", "ommmmzzzo", "ommmmooo.", ".oooo...."),
            PetProp.DrumstickBitten to listOf("...oo....", "..ommooo.", "..ommzzzo", "..ommooo.", "...oo...."),
            PetProp.Bone to listOf(".o....o.", "ozoooozo", ".ozzzzo.", "ozoooozo", ".o....o."),
            PetProp.BoneTurned to
                listOf(".o.o.", "ozozo", ".ozo.", ".ozo.", ".ozo.", ".ozo.", "ozozo", ".o.o."),
            PetProp.Brush to listOf("zzzzzzzz", "zzzzz...", "z.z.z..."),
            PetProp.Sparkle to listOf(".z..........", "zzz.......z.", ".z.........."),
            PetProp.SparkleOther to listOf("..........z.", ".z.......zzz", "..........z."),
            PetProp.Drop to listOf(".o.", "oao", "oao", ".o."),
            PetProp.Bottle to
                listOf(
                    ".ooooo.",
                    "ommmmmo",
                    "omzzzmo",
                    "omzzzmo",
                    "ommmmmo",
                    "ommmmmo",
                    ".ooooo.",
                    "..ozo..",
                    "..ooo..",
                ),
            PetProp.BottleSqueezed to
                listOf(
                    ".ooooo.",
                    "ommmmmo",
                    ".omzmo.",
                    ".omzmo.",
                    ".omzmo.",
                    "ommmmmo",
                    ".ooooo.",
                    "..ozo..",
                    "..ooo..",
                ),
            PetProp.Blob to listOf(".o.", "omo", ".o."),
            PetProp.Foam to listOf("...oo....oo..", "..ozzo..ozzo.", ".ozzzzoozzzzo", ".ozzzzzzzzzzo", "..oooooooooo."),
            PetProp.FoamOther to
                listOf("....oo....oo.", "...ozzo..ozzo", ".oozzzzoozzzo", ".ozzzzzzzzzzo", "..oooooooooo."),
            PetProp.FoamLittle to
                listOf(".............", ".............", "..oo.....oo..", ".ozzo...ozzo.", "..oooooooooo."),
            PetProp.Bubble to listOf(".z.", "z.z", ".z."),
            PetProp.Splash to drops(1 to 0, 0 to 5, 20 to 1, 21 to 6),
            PetProp.SplashOther to drops(0 to 2, 2 to 7, 21 to 0, 20 to 4),
            PetProp.Blanket to
                listOf(
                    ".oooooooooooo.",
                    "omzmzmzmzmzmzo",
                    "ommmmmmmmmmmmo",
                    "omzmzmzmzmzmzo",
                    "ommmmmmmmmmmmo",
                    "oooooooooooooo",
                ),
            PetProp.Toothbrush to listOf(".......ooo.", "ooooooozzzo", "ommmmmmooo.", "ooooooo...."),
            PetProp.Froth to listOf(".oo.", "ozzo", ".oo."),
            PetProp.Glass to listOf("ooooo", "oaaao", "oaaao", "oaaao", "ooooo"),
        )

    /** Drops of water flying, each a little cross with its outline, at [at] in a picture [SPLASH_WIDTH] wide. */
    private fun drops(vararg at: Pair<Int, Int>): List<String> {
        val drop = listOf(".o.", "oao", ".o.")
        val empty = List(at.maxOf { it.second } + drop.size) { ".".repeat(SPLASH_WIDTH) }
        return at.fold(empty) { rows, (x, y) ->
            drop.foldIndexed(rows) { i, all, line ->
                all.with(y + i, x, line.replace('.', ' '))
            }
        }
    }

    /** As wide as the pet with room for a drop on either side. */
    private const val SPLASH_WIDTH = 24

    /** The rows of [prop], top to bottom, all as long, of [PROP_PIXELS]. */
    fun rows(prop: PetProp): List<String> = PROPS.getValue(prop)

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

    /** [this] with the head a row lower: the row under its eyes gone, the body and paws where they were. */
    private fun List<String>.headDown(): List<String> = take(2) + ".".repeat(SIZE) + drop(2).take(7) + drop(10)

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

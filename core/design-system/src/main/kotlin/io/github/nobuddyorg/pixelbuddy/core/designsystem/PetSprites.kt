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

    /**
     * A step to the right, looking that way, the left paw tucked up; mirrored while it walks left. The bunny is up in a
     * hop instead, the slime squished down (#323).
     */
    Walk,

    /** The next step: the right paw tucked up; the bunny landing in a crouch, the slime stretched up. */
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

    /** The ball as it carries it in its mouth, so it comes to the mouth of every kind (#323). */
    BallHeld,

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

    /** A little "~" floating up from the shell it listens to (#200, [PetPlays]). */
    Wave,

    /** A puff of air: dust blown out of the cartridge, or its breath on the snow crystal. */
    Puff,

    /** The burst of a sneeze, in front of its mouth. */
    Sneeze,

    /** A little pixel note, the cartridge's "beep". */
    Note,

    /** Happy pixels popping around it; then the same, the other way round. */
    Pixels,
    PixelsOther,

    /** A mound of soil over the buried acorn; a lower one as it is dug up; clods flying as it digs. */
    Mound,
    MoundLow,
    Clods,

    /** A small padlock, shut, and the same clicked open. */
    Lock,
    LockOpen,

    /** A little heart popping up. */
    Heart,

    /** The moonstone's soft glow around it, and its brighter one at night. */
    Glow,
    GlowBright,

    /** A snowflake falling, and the same twinkling. */
    Flake,
    FlakeOther,

    /** The snow crystal melting in its paws, and nearly melted. */
    Melting,
    Melted,
}

/**
 * [prop] with its top left pixel [x] of the pet's pixels right of the picture's left edge and [y] below its top; both
 * may lie outside the picture. Like the picture, it turns around with the pet: right is the way the pet looks.
 * [onHead], it lies on the critter's head or goes there, so on a kind whose head is lower it is lower too (#323).
 */
data class PetPropAt(
    val prop: PetProp,
    val x: Int,
    val y: Int,
    val onHead: Boolean = false,
)

/**
 * What kind of pet it is (#323, #325), each its own silhouette with the same face, moods and scenes: the cat-like
 * critter "Buddy" (#94), a pup with floppy ears and a wagging tail, a bunny with long ears that droop when it is tired,
 * a robot with an antenna light, a slime, a round blob without ears, and a baby dragon, a ghost, an owl, a frog, a
 * penguin, a hamster, a crab and an octopus. Named as the settings store the kind.
 */
enum class PetLook {
    Critter,
    Pup,
    Bunny,
    Robot,
    Slime,
    BabyDragon,
    Ghost,
    Owl,
    Frog,
    Penguin,
    Hamster,
    Crab,
    Octopus,
}

/**
 * The pet, "Buddy" (#94): a small critter, an original design, as rows of [SIZE] × [SIZE] pixels, in each of its
 * kinds ([PetLook], #323). It stands on the bottom row, its left edge one pixel in, so it lines up with the icons above
 * it; the top two rows stay free for a hop, the columns right of it for its tail, the bolt and the "z". Every pixel of
 * it that borders the sky has a dark outline next to it, so it shows on every sky and in every colour. Every kind has
 * its face in the same place (the bunny's a row lower, under its long ears), so the eyes, the mouth, the spirals and
 * the stars are drawn the same way on each.
 *
 * Characters: `.` clear, `o` outline, `b` body, `s` shade (ears, belly), `e` eye, `w` the eyes' shine, `z` light (the
 * sleeping "z" and the bolt, which float on the sky like home's text).
 */
object PetSprites {
    const val SIZE: Int = 16

    /** The characters a frame is drawn with. */
    const val PIXELS: String = ".obsewz"

    /** The eyes' two rows and where each eye starts, the same in every kind. */
    private const val EYES = 7
    private val EYE_COLUMNS = listOf(3, 9)

    /**
     * How a kind steps along: on its paws, hopping (up two rows, then down in a crouch), squishing and stretching, or
     * scuttling sideways on its paws, still facing on (#325); and how many rows lower than at rest its head is in
     * [PetFrame.Walk] ([walk]) and [PetFrame.WalkStep] ([step]).
     */
    private enum class Gait(
        val walk: Int,
        val step: Int,
    ) {
        Paws(0, 0),
        Hops(-2, 1),
        Squishes(1, -1),
        Scuttles(0, 0),
    }

    /** [rows] written in from row [y] and column [x]: a space keeps what is there. */
    private class Patch(
        val y: Int,
        val x: Int,
        vararg val rows: String,
    )

    /**
     * What makes a kind (#323): its picture at [rest], its face [face] rows lower than the critter's (the bunny's, under
     * its long ears); the rows from row 2 down as it lets its ears down, asleep and tired ([earsDown]); how it steps
     * ([gait]) and, on its paws, which pixels of the bottom row tuck up for the left and the right paw ([paws]); the
     * colour around its mouth ([muzzle]); what changes with happy eyes ([wag]) and for a moment while it snacks on a
     * bolt ([blink]), if anything; how many rows lower than on the critter what lies on its head sits ([head]), and the
     * foam over its ears ([foam]); and what else is drawn over a frame of its own, its little quirks ([quirks], #325).
     */
    private class PetBody(
        val rest: List<String>,
        val earsDown: List<String>,
        val face: Int = 0,
        val gait: Gait = Gait.Paws,
        val paws: List<Patch> = listOf(Patch(SIZE - 1, 3, "o"), Patch(SIZE - 1, 10, "o")),
        val muzzle: Char = 'b',
        val wag: Patch? = null,
        val blink: Patch? = null,
        val head: Int = 0,
        val foam: Int = head,
        val quirks: Map<PetFrame, List<Patch>> = emptyMap(),
    )

    /** A small cat-like critter with square ears and a curled tail (#94). */
    private val CRITTER =
        PetBody(
            rest =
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
                ),
            // Let down by a row.
            earsDown = listOf("................", ".oooo....oooo...", ".obsoooooosbo..."),
        )

    /**
     * A pup (#323): a round head with floppy ears hanging from its crown at its sides, a light snout around its nose
     * and a short tail that wags up with happy eyes.
     */
    private val PUP =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    "....oooooo......",
                    ".ooobbbbbbooo...",
                    "ossobbbbbbosso..",
                    "ossobbbbbbosso..",
                    "osobbbbbbbboso..",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    ".obbbssssbbbo...",
                    "..obsseessbo....",
                    "..obbbbbbbbo..o.",
                    ".obbssssssbbooso",
                    ".obbssssssbbbbo.",
                    ".obbbbbbbbbbbo..",
                    "..obooooooboo...",
                ),
            // The head a row lower, the ears shorter.
            earsDown = listOf("................", "....oooooo......", ".ooobbbbbbooo..."),
            muzzle = 's',
            wag = Patch(10, 12, ".o..", "oso.", "obo."),
        )

    /**
     * A bunny (#323): two long ears, one bent at its tip, over a round head a row lower than the critter's, a squat
     * body with big feet and a puff of a tail at its lower back. Tired, its ears bend over, the tips hanging at its
     * sides; it hops instead of walking.
     */
    private val BUNNY =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    "...oo.....oo....",
                    "..obso...osbo...",
                    "..obso..osbo....",
                    "..obso..osbo....",
                    "..obsoooosbo....",
                    ".obbbbbbbbbbo...",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    ".obbbbbbbbbbo...",
                    "..obbbeebbbo....",
                    ".obbssssssbboo..",
                    ".obbssssssbbsso.",
                    ".obbssssssbbsso.",
                    "..obboooobbooo..",
                ),
            face = 1,
            // Bent over, the tips hanging at its sides.
            earsDown =
                listOf(
                    "................",
                    ".ooooo..ooooo...",
                    "obbbso..osbbbo..",
                    "obobso..osbobo..",
                    ".oobsoooosboo...",
                ),
            foam = 2,
            gait = Gait.Hops,
            paws = listOf(Patch(SIZE - 1, 3, "oo"), Patch(SIZE - 1, 9, "oo")),
        )

    /**
     * A robot (#323): a square head with bolts on its cheeks and an antenna with a light on top, a small body with a
     * panel and little arms. Asleep and tired its antenna is down and its light off; snacking on a bolt, the light
     * blinks.
     */
    private val ROBOT =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    "......oo........",
                    ".....ozzo.......",
                    "......oo........",
                    "..oooooooooo....",
                    ".obbbbbbbbbbo...",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    ".obbbbbbbbbbo...",
                    ".osbbbeebbbso...",
                    ".obbbbbbbbbbo...",
                    "..oooooooooo....",
                    ".oobssssssboo...",
                    "obobsbbbbsbobo..",
                    ".ooboooooobooo..",
                ),
            earsDown = listOf("................", "......oo........", ".....osso......."),
            blink = Patch(3, 6, "ss"),
            foam = 1,
        )

    /**
     * A slime (#323): a round blob, wider at the bottom, without ears or paws, with a gloss and a shine down its side,
     * its top a row lower than the critter's ears. It squishes and stretches instead of stepping; tired and asleep it
     * sags a little.
     */
    private val SLIME =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    "................",
                    "....oooooo......",
                    "...owbbbbbo.....",
                    "..osbbbbbbbo....",
                    ".obbbbbbbbbbo...",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    ".obbbbbbbbbbo...",
                    ".obbbbeebbbbo...",
                    "obbbbbbbbbbbbo..",
                    "obbbbbbbbbbbbo..",
                    "obsbbbbbbbbbbo..",
                    ".osbbbbbbbbbo...",
                    "..oooooooooo....",
                ),
            earsDown = listOf("................", "................", "...oooooooo.....", "..owbbbbbbbo...."),
            gait = Gait.Squishes,
            head = 1,
        )

    /**
     * A baby dragon (#325): two horns with two spikes between them, bat wings raised at its sides and a tail
     * with an arrow at its tip. Walking, it flaps its wings; stomping in a huff, it puffs a little cloud of smoke.
     */
    private val BABY_DRAGON =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    ".o..........o...",
                    "oso..o..o..oso..",
                    ".osooooooooso...",
                    ".obbbbbbbbbbo...",
                    ".obbbbbbbbbbo...",
                    ".obwebbbbwebo...",
                    "oobeebbbbeeboo..",
                    "osobbbbbbbboso..",
                    "oosobbeebbosoo..",
                    "osssobssbossso..",
                    "ooooobssboooooo.",
                    "o.o.obssbo.o.oso",
                    "...obbbbbbo..oso",
                    "...oboooobooooo.",
                ),
            // Its horns down to its sides.
            earsDown =
                listOf(
                    "................",
                    "oo...o..o...oo..",
                    "osooooooooooso..",
                ),
            paws = listOf(Patch(15, 4, "o"), Patch(15, 9, "o")),
            head = 1,
            foam = 0,
            quirks =
                mapOf(
                    PetFrame.Walk to
                        listOf(
                            Patch(8, 0, ".", "ooo", "osso", "   ", " sss", "oooo", "o.o"),
                            Patch(8, 10, "   .", " ooo", "osso", "    ", "sss ", "oooo", " o"),
                        ),
                    PetFrame.StompOther to listOf(Patch(6, 13, " zz", "zzz", " z ")),
                ),
        )

    /**
     * A ghost (#325): a round sheet with stubby arms and a wavy hem instead of feet, a wisp trailing to its side.
     * Floating along, its hem wavers from side to side.
     */
    private val GHOST =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    "....oooooo......",
                    "..oobbbbbboo....",
                    ".obbbbbbbbbbo...",
                    ".obbbbbbbbbbo...",
                    ".obbbbbbbbbbo...",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    ".obbbbbbbbbbo...",
                    ".obbbbeebbbbo...",
                    "obbbbbbbbbbbbo..",
                    ".obbbbbbbbbbbo..",
                    ".obbbbbbbbbbbso.",
                    ".obbbobbobbbsso.",
                    "..ooo.oo.oooooo.",
                ),
            // Its head a row lower.
            earsDown =
                listOf(
                    "................",
                    "....oooooo......",
                    "..oobbbbbboo....",
                ),
            paws =
                listOf(
                    Patch(14, 1, "obbobbobbbbsso", ".oo.oo.ooooooo"),
                    Patch(14, 1, "obbbbobbobbsso", ".oooo.oo.ooooo"),
                ),
        )

    /**
     * An owl (#325): ear tufts, a V of feathers over its eyes, a light chest, folded wings and little talons.
     */
    private val OWL =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    ".o..........o...",
                    ".oo........oo...",
                    ".oboooooooobo...",
                    ".obbbsbbsbbbo...",
                    ".obbbbssbbbbo...",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    ".obbbbssbbbbo...",
                    ".osbbbeebbbso...",
                    ".ossbbbbbbsso...",
                    ".osssbbbbssso...",
                    ".ossbsbbsbsso...",
                    "..osbbbbbbso....",
                    "...osooooso.....",
                ),
            // Its tufts down.
            earsDown =
                listOf(
                    "................",
                    "................",
                    ".oooooooooooo...",
                ),
            paws = listOf(Patch(15, 4, "o"), Patch(15, 9, "o")),
            muzzle = 's',
            head = 2,
            foam = 0,
        )

    /**
     * A frog (#325): its eyes on two bumps, a wide smile, a light belly and bent legs. It hops instead of walking,
     * and its throat puffs up with happy eyes.
     */
    private val FROG =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    "................",
                    "..ooo....ooo....",
                    ".obbbo..obbbo...",
                    ".obbbboobbbbo...",
                    ".obbbbbbbbbbo...",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    ".obbbebbebbbo...",
                    ".obbbbeebbbbo...",
                    "obbbbssssbbbbo..",
                    "obbbssssssbbbo..",
                    "obsbbssssbbsbo..",
                    "osbbbbbbbbbbso..",
                    ".oboooooooobo...",
                ),
            // Its eyes down in its head.
            earsDown =
                listOf(
                    "................",
                    "................",
                    ".oooooooooooo...",
                ),
            gait = Gait.Hops,
            paws = listOf(Patch(15, 2, "o"), Patch(15, 11, "o")),
            head = 1,
            foam = 0,
            quirks =
                mapOf(
                    PetFrame.Happy to listOf(Patch(11, 4, "swwwws", " swws ")),
                ),
        )

    /**
     * A penguin (#325): a dark back and sides, a light stripe from between its eyes down to its light belly,
     * flippers at its sides and broad feet. Walking, it waddles, a flipper up on one side and then the other.
     */
    private val PENGUIN =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    "................",
                    "....oooooo......",
                    "...obbbbbbo.....",
                    "..obbbbbbbbo....",
                    ".obbbbssbbbbo...",
                    ".obwebssbwebo...",
                    ".obeebssbeebo...",
                    ".obsssbbsssbo...",
                    ".obssseesssbo...",
                    "oobssssssssboo..",
                    "obobssssssbobo..",
                    "obobssssssbobo..",
                    ".oobssssssboo...",
                    "..obboooobbo....",
                ),
            // Its head a row flatter.
            earsDown =
                listOf(
                    "................",
                    "................",
                    "...oooooooo.....",
                ),
            paws = listOf(Patch(15, 3, "oo"), Patch(15, 9, "oo")),
            muzzle = 's',
            head = 1,
            quirks =
                mapOf(
                    PetFrame.Walk to listOf(Patch(11, 0, "obo", "obo", "ooo")),
                    PetFrame.WalkStep to listOf(Patch(11, 11, "obo", "obo", "ooo")),
                ),
        )

    /**
     * A hamster (#325): tiny ears, plump cheeks and a round body with little feet. Snacking, its cheeks bulge.
     */
    private val HAMSTER =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    "................",
                    "..oo......oo....",
                    ".osooooooooso...",
                    ".obbbbbbbbbbo...",
                    ".obbbbbbbbbbo...",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    "obssbbbbbbssbo..",
                    ".ossbbeebbsso...",
                    ".obbssssssbbo...",
                    ".obssssssssbo...",
                    ".obssssssssbo...",
                    "..obssssssbo....",
                    "...oboooobo.....",
                ),
            // Its ears tucked away.
            earsDown =
                listOf(
                    "................",
                    "................",
                    ".oooooooooooo...",
                ),
            paws = listOf(Patch(15, 4, "o"), Patch(15, 9, "o")),
            head = 1,
            foam = 0,
            // Its cheeks out to both sides as it chews.
            quirks =
                listOf(PetFrame.Chew, PetFrame.ChewOther, PetFrame.Munch).associateWith {
                    listOf(Patch(10, 0, "oss"), Patch(11, 0, "oss"), Patch(10, 11, "sso"), Patch(11, 11, "sso"))
                },
        )

    /**
     * A crab (#325): a wide shell, two claws raised above it and thin legs. It scuttles sideways, still facing
     * on, clicking its claws.
     */
    private val CRAB =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    ".oo.o....o.oo...",
                    "obboso..osobbo..",
                    "obbbo....obbbo..",
                    ".oooooooooooo...",
                    ".obbbbbbbbbbo...",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    ".obbbbbbbbbbo...",
                    ".obbbbeebbbbo...",
                    ".obssssssssbo...",
                    "oobbbbbbbbbboo..",
                    "o.oooooooooo.o..",
                    "o.o.o....o.o.o..",
                    "..o.o....o.o....",
                ),
            // Its claws let down.
            earsDown =
                listOf(
                    "................",
                    ".oo........oo...",
                    "obbo......obbo..",
                ),
            gait = Gait.Scuttles,
            paws =
                listOf(
                    Patch(13, 0, "o.oooooooooo.o", "..o.o....o.o.o", ".o.o....o.o..."),
                    Patch(13, 0, "o.oooooooooo.o", "o.o.o....o.o..", "...o.o....o.o."),
                ),
            foam = 1,
            quirks =
                mapOf(
                    PetFrame.Walk to
                        listOf(Patch(2, 0, ".ooo..", "obbbo.", "obbbo"), Patch(2, 8, "..ooo.", ".obbbo", " obbbo")),
                ),
        )

    /**
     * An octopus (#325): a round head with a few spots and three curling arms below, which ripple as it goes.
     */
    private val OCTOPUS =
        PetBody(
            rest =
                listOf(
                    "................",
                    "................",
                    "....oooooo......",
                    "..oobbbbbboo....",
                    ".obbbsbbbbbbo...",
                    ".obbsbbbbbbbo...",
                    ".obbbbbbbbbbo...",
                    ".obwebbbbwebo...",
                    ".obeebbbbeebo...",
                    ".obbbbbbbbbbo...",
                    ".obbbbeebbbbo...",
                    "..obbbbbbbbo....",
                    ".obbobbbbobbo...",
                    "obbo.obbo.obbo..",
                    "obo..obbo..obo..",
                    ".o....oo....o...",
                ),
            // Its head a row lower.
            earsDown =
                listOf(
                    "................",
                    "....oooooo......",
                    "..oobbbbbboo....",
                ),
            paws =
                listOf(
                    Patch(13, 0, "obbo.obbo.obbo", ".obo.obbo.obo.", "..o...oo...o.."),
                    Patch(13, 0, "obbo.obbo.obbo", "obo.obbo...obo", ".o...oo.....o."),
                ),
        )
    private val BODIES: Map<PetLook, PetBody> =
        mapOf(
            PetLook.Critter to CRITTER,
            PetLook.Pup to PUP,
            PetLook.Bunny to BUNNY,
            PetLook.Robot to ROBOT,
            PetLook.Slime to SLIME,
            PetLook.BabyDragon to BABY_DRAGON,
            PetLook.Ghost to GHOST,
            PetLook.Owl to OWL,
            PetLook.Frog to FROG,
            PetLook.Penguin to PENGUIN,
            PetLook.Hamster to HAMSTER,
            PetLook.Crab to CRAB,
            PetLook.Octopus to OCTOPUS,
        )

    /** [this] with both eyes' rows, from row [y], written over. */
    private fun List<String>.eyes(
        top: String,
        bottom: String,
        y: Int = EYES,
    ): List<String> = EYE_COLUMNS.fold(this) { rows, x -> rows.with(y, x, top).with(y + 1, x, bottom) }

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

    /** Every frame of [body]. */
    private fun frames(body: PetBody): Map<PetFrame, List<String>> {
        val rest = body.rest
        // The face's rows as on the critter, [face] lower: the brows, the eyes, the mouth and the bolt it takes there.
        val face = body.face
        val eyeRow = EYES + face
        val mouthRow = eyeRow + 3

        fun List<String>.earsDown() = patch(2, 0, *body.earsDown.toTypedArray())

        fun List<String>.with(patch: Patch?) = if (patch == null) this else patch(patch.y, patch.x, *patch.rows)

        // Closed: a line where the eyes were.
        val blink = rest.eyes("bb", "ee", eyeRow)
        // Asleep: eyes closed, ears let down.
        val asleep = blink.earsDown()
        val sleep = asleep.patch(0, 13, "zzz", "..z", ".z.", "zzz")
        // Heavy eyes: a dark lid over the lower half.
        val drowsy = rest.eyes("oo", "we", eyeRow)
        // Looking right, the way it walks: the eyes a pixel over.
        val looking = rest.patch(eyeRow, 3, "bwe   bwe", "bee   bee")
        // Snacking while the phone charges: eyes closed in two little happy arches (^ ^) over the eyes' columns. A bolt
        // waits on the sky by its side, light like home's text; it takes a smaller one to its cheek, then to its mouth,
        // and chews once it is gone. Over the body the bolt has a dark outline, so it shows on a light skin too.
        val snacking = rest.patch(eyeRow, 3, "beb  beb", "ebe  ebe")
        // The bolt waiting by its side, rows 6 to 10 right of the body, above the tail.
        val waiting = snacking.patch(6, 13, "  z", " zz", "zzz", " z ", "z  ")
        // A small bolt (`.z`, `zz`, `z.`) at its right cheek, outlined; a space keeps what is there.
        val taken = snacking.patch(8 + face, 10, " ozo", "ozzo", "ozo", " o").with(body.blink)
        // The small bolt in front of its mouth, going in, outlined.
        val biting = snacking.patch(8 + face, 6, "  o", " ozo", "ozzo", "ozo", " o")
        // Angry: brows slanting down to the middle over the eyes, the mouth wide open, a spark by its right ear.
        val frown =
            rest
                .with(eyeRow - 1, 3, "e")
                .with(eyeRow - 1, 10, "e")
                .with(eyeRow, 3, "be")
                .with(eyeRow, 9, "eb")
                .with(mouthRow, 5, "eeee")

        fun List<String>.spark() = patch(0, 13, "z.z", ".z.", "z.z")
        val angry = frown.spark()
        // Happy eyes, as two little arches.
        val happy = rest.patch(eyeRow, 2, "beeb  beeb", "ebbe  ebbe").with(body.wag)
        // Looking up to the right: the eyes a row higher than looking right.
        val lookingUp = rest.patch(eyeRow - 1, 3, "bwe   bwe", "bee   bee", "bbb   bbb")
        // Looking straight up: the eyes a row higher than at rest.
        val lookingAbove = rest.patch(eyeRow - 1, 3, "we    we", "ee    ee", "bb    bb")
        val muzzle = body.muzzle

        fun dizzy(quarters: Int): List<String> {
            val eye = spiral(quarters)
            val mouth =
                if (quarters % 2 ==
                    0
                ) {
                    rest.with(mouthRow, 5, "ee$muzzle")
                } else {
                    rest.with(mouthRow, 6, "${muzzle}ee")
                }
            val spirals = mouth.patch(eyeRow - 1, 3, *eye.toTypedArray()).patch(eyeRow - 1, 8, *eye.toTypedArray())
            return STARS[quarters].fold(spirals) { rows, (x, y) -> rows.with(y, x, "z") }
        }

        fun List<String>.paw(side: Int) = with(body.paws[side])
        val (walk, walkStep) =
            when (body.gait) {
                // One paw tucked up under the outline, then the other.
                Gait.Paws -> looking.paw(0) to looking.paw(1)

                // Up in a hop, then down in a crouch.
                Gait.Hops -> looking.hop() to looking.headDown(face)

                // Squished down, then stretched up.
                Gait.Squishes -> looking.headDown(face) to looking.headUp(face)

                // Sideways, so still facing on, one set of legs and then the other.
                Gait.Scuttles -> rest.paw(0) to rest.paw(1)
            }
        val (stomp, stompOther) =
            when (body.gait) {
                // A paw up under the outline, like walking, but facing on.
                Gait.Paws, Gait.Hops, Gait.Scuttles -> angry.paw(0) to angry.paw(1)

                Gait.Squishes -> frown.headDown(face).spark() to frown.headUp(face).spark()
            }
        return mapOf(
            PetFrame.Rest to rest,
            PetFrame.Blink to blink,
            // Two rows up, off the ground, the paws outlined below too.
            PetFrame.Hop to rest.hop(),
            PetFrame.Walk to walk,
            PetFrame.WalkStep to walkStep,
            PetFrame.Look to looking,
            PetFrame.Happy to happy,
            PetFrame.Sleep to sleep,
            // Breathing: the head a row lower, a smaller "z" drifting up.
            PetFrame.SleepBreath to asleep.headDown(face).patch(0, 14, "zz", ".z", "z.", "zz"),
            PetFrame.Peek to sleep.with(eyeRow, 3, "we"),
            PetFrame.Drowsy to drowsy,
            PetFrame.DrowsyBreath to drowsy.headDown(face),
            // Ears down like asleep, eyes heavy.
            PetFrame.Tired to drowsy.earsDown(),
            PetFrame.TiredBlink to asleep,
            // Mouth wide open, the whole bolt by its cheek.
            PetFrame.Charging to waiting,
            PetFrame.Take to taken,
            PetFrame.Bite to biting,
            // Chewing is small: the mouth a pixel wider each side, then as it was.
            PetFrame.Chew to snacking.with(mouthRow, 5, "eeee").with(body.blink),
            PetFrame.ChewOther to snacking,
            // Open two rows high; shut, the head comes down a row onto the mouth, like purring.
            PetFrame.Munch to snacking.patch(mouthRow, 5, "eeee", "eeee"),
            PetFrame.MunchDown to snacking.with(mouthRow, 5, "eeee").headDown(face),
            PetFrame.Angry to angry,
            PetFrame.Stomp to stomp,
            PetFrame.StompOther to stompOther,
            PetFrame.LookUp to lookingUp,
            PetFrame.LookAbove to lookingAbove,
            // The head a row lower, like resting's breath, the body and paws where they were.
            PetFrame.Purr to happy.headDown(face),
            PetFrame.Dizzy to dizzy(0),
            PetFrame.DizzyQuarter to dizzy(1),
            PetFrame.DizzyHalf to dizzy(2),
            PetFrame.DizzyThreeQuarters to dizzy(3),
            // Each eye a little arrow pointing to the middle: > <.
            PetFrame.Squint to rest.patch(eyeRow - 1, 3, "ebb  bbe", "beb  beb", "ebb  bbe"),
            // The mouth wide, a row of light teeth in it.
            PetFrame.Grin to happy.patch(mouthRow, 4, "ewwwwe", " eeee"),
        ).mapValues { (frame, rows) -> body.quirks[frame].orEmpty().fold(rows) { all, quirk -> all.with(quirk) } }
    }

    private val FRAMES: Map<PetLook, Map<PetFrame, List<String>>> = BODIES.mapValues { (_, body) -> frames(body) }

    /**
     * The characters a prop is drawn with: the picture's, `m` for a treat's meat, the ball's band and the shampoo, `a`
     * for water, `d` for soil and `h` for a heart.
     */
    const val PROP_PIXELS: String = PIXELS + "madh"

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
            PetProp.BallHeld to listOf("..oo..", ".ommo.", "ozmmzo", "ozmmzo", ".ommo.", "..oo.."),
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
            PetProp.Wave to listOf(".zz..", "z..zz"),
            PetProp.Puff to listOf(".zz.z", "z..z.", ".zz.z"),
            PetProp.Sneeze to listOf("z.z.z", ".zzz.", "zz.zz", ".zzz.", "z.z.z"),
            PetProp.Note to listOf("..zz.", "..z.z", "..z..", "zzz..", "zzz.."),
            PetProp.Pixels to listOf("z......h", "...a....", ".h....z.", "....m..."),
            PetProp.PixelsOther to listOf("...h....", "a.....z.", "....z...", ".m....a."),
            PetProp.Mound to listOf("..oooo..", ".oddddo.", "oddddddo", "oooooooo"),
            PetProp.MoundLow to listOf("........", "..oooo..", ".oddddo.", "oooooooo"),
            PetProp.Clods to listOf(".o....o.", "odo..odo", ".o....o."),
            PetProp.Lock to
                listOf(
                    ".......",
                    ".......",
                    "..ooo..",
                    ".ozzzo.",
                    ".ozozo.",
                    "ooooooo",
                    "ozzzzzo",
                    "ozzozzo",
                    "ozzozzo",
                    "ozzzzzo",
                    "ooooooo",
                ),
            PetProp.LockOpen to
                listOf(
                    "..ooo..",
                    ".ozzzo.",
                    ".ozozo.",
                    ".ozo.o.",
                    ".ozo...",
                    "ooooooo",
                    "ozzzzzo",
                    "ozzozzo",
                    "ozzozzo",
                    "ozzzzzo",
                    "ooooooo",
                ),
            PetProp.Heart to listOf(".oo.oo.", "ohhohho", "ohhhhho", ".ohhho.", "..oho..", "...o..."),
            PetProp.Glow to
                listOf(
                    "..............",
                    "......a.......",
                    "..a........a..",
                    "..............",
                    "..............",
                    "..............",
                    ".a..........a.",
                    "..............",
                    "..............",
                    "..............",
                    "..............",
                    "..a........a..",
                    ".......a......",
                    "..............",
                ),
            PetProp.GlowBright to
                listOf(
                    "......z.......",
                    ".....zaz......",
                    ".za...z....az.",
                    ".a..........a.",
                    "..............",
                    "z............z",
                    "za..........az",
                    "z............z",
                    "..............",
                    "..............",
                    ".a..........a.",
                    ".za...z....az.",
                    "......zaz.....",
                    ".......z......",
                ),
            PetProp.Flake to listOf("z.z", ".z.", "z.z"),
            PetProp.FlakeOther to listOf(".z.", "zzz", ".z."),
            PetProp.Melting to
                listOf("...oo...", "..ozzo..", ".ozzzzo.", "ozzaazzo", ".ozaazo.", "..oaao..", "...oo..."),
            PetProp.Melted to listOf(".oo.", "ozzo", "oaao", "oaao", ".oo."),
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

    /** How many rows lower than the critter's [look]'s face is (#323): the bunny's sits under its long ears. */
    fun faceDrop(look: PetLook): Int = BODIES.getValue(look).face

    /**
     * How many rows lower than its script places it [at] is drawn with [look] in [frame] (#323): what it eats, drinks,
     * carries and brushes its teeth with comes to its mouth, also where its face is lower or its head bobs as it hops
     * or squishes along; the foam and what lies on its head sit on its head, also where that is lower.
     */
    fun propDrop(
        look: PetLook,
        frame: PetFrame,
        at: PetPropAt,
    ): Int {
        val body = BODIES.getValue(look)
        val bob =
            when (frame) {
                PetFrame.Walk -> body.gait.walk
                PetFrame.WalkStep -> body.gait.step
                else -> 0
            }
        return when {
            at.prop in AT_MOUTH -> body.face + bob
            at.prop in FOAM -> body.foam
            at.onHead -> body.head
            else -> 0
        }
    }

    /**
     * How many rows lower than its play places it [at] is drawn with [look] in [frame] ([PetPlays]): what it holds to
     * its face, at its mouth or its ear, comes there also where its face is lower; what it balances on its head lies
     * on it, also where that is lower.
     */
    fun findDrop(
        look: PetLook,
        frame: PetFrame,
        at: PetFindAt,
    ): Int {
        val body = BODIES.getValue(look)
        val bob =
            when (frame) {
                PetFrame.Walk -> body.gait.walk
                PetFrame.WalkStep -> body.gait.step
                else -> 0
            }
        return when (at.hold) {
            FindHold.Face -> body.face + bob
            FindHold.Head -> body.head
            FindHold.Free -> 0
        }
    }

    /** What a care brings to its mouth. */
    private val AT_MOUTH =
        setOf(
            PetProp.DrumstickHeld,
            PetProp.DrumstickBitten,
            PetProp.BallHeld,
            PetProp.Toothbrush,
            PetProp.Froth,
            PetProp.Glass,
            PetProp.Sneeze,
        )

    /** The foam over its ears. */
    private val FOAM = setOf(PetProp.Foam, PetProp.FoamOther, PetProp.FoamLittle)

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

    /** The rows of [frame] of [look], top to bottom, each [SIZE] characters of [PIXELS]. */
    fun rows(
        look: PetLook,
        frame: PetFrame,
    ): List<String> = FRAMES.getValue(look).getValue(frame)

    /** The rows of the critter's [frame]. */
    fun rows(frame: PetFrame): List<String> = rows(PetLook.Critter, frame)

    /**
     * [this] with the head a row lower: the row under its eyes gone, the body and paws where they were; its face [face]
     * rows lower than the critter's.
     */
    private fun List<String>.headDown(face: Int = 0): List<String> =
        take(2) + ".".repeat(SIZE) + drop(2).take(7 + face) + drop(10 + face)

    /** [this] with the head a row higher, stretched: the row under its eyes twice, the body and paws where they were. */
    private fun List<String>.headUp(face: Int = 0): List<String> = take(2) + drop(3).take(7 + face) + drop(9 + face)

    /** [this] two rows up, off the ground, an outline below whatever of it stood on the bottom row. */
    private fun List<String>.hop(): List<String> =
        drop(2) + last().map { if (it == '.' || it == 'o') '.' else 'o' }.joinToString("") + ".".repeat(SIZE)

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

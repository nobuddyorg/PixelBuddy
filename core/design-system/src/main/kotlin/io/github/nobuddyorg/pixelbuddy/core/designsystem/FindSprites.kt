package io.github.nobuddyorg.pixelbuddy.core.designsystem

/**
 * The small things the pixel pet finds after a calm night (#200), as rows of [SIZE] × [SIZE] pixels, drawn with the
 * pet's pixels so they sit next to it at its scale. Original drawings. Each stands on the bottom row and has a dark
 * outline where it borders the sky, like the pet, so it shows on every sky.
 *
 * Characters: `.` clear, `o` outline, `a` the main colour, `b` a lighter one, `c` a darker one or a detail, `w` a shine.
 */
object FindSprites {
    const val SIZE: Int = 10

    /** The characters a find is drawn with. */
    const val PIXELS: String = ".oabcw"

    /** The rows of [kind]'s picture, top first. */
    fun rows(kind: FindLook): List<String> = kind.rows

    /**
     * The rows of [kind]'s picture turned [quarters] quarter turns clockwise, top first: as the pet spins or turns it
     * in a play ([PetPlays]).
     */
    fun rows(
        kind: FindLook,
        quarters: Int,
    ): List<String> =
        (0 until quarters.mod(4)).fold(kind.rows) { rows, _ ->
            rows.indices.map { x ->
                rows.indices
                    .reversed()
                    .map { y -> rows[y][x] }
                    .joinToString("")
            }
        }

    /** The colour of [pixel] in [kind]; null for a clear one. */
    fun color(
        kind: FindLook,
        pixel: Char,
    ): Long? =
        when (pixel) {
            'o' -> OUTLINE
            'a' -> kind.main
            'b' -> kind.light
            'c' -> kind.dark
            'w' -> SHINE
            else -> null
        }

    private const val OUTLINE: Long = 0xFF07081A
    private const val SHINE: Long = 0xFFF2EEFF
}

/** What each find looks like (#200): its picture and its three colours, ARGB. */
enum class FindLook(
    val rows: List<String>,
    val main: Long,
    val light: Long,
    val dark: Long,
) {
    Shell(
        listOf(
            "..........",
            "..........",
            "...oooo...",
            "..oabaao..",
            ".oabaabao.",
            ".oacacaco.",
            ".oacacaco.",
            "..oaaaao..",
            "...ocoo...",
            "....oo....",
        ),
        main = 0xFFFFB3A7,
        light = 0xFFFFE1D6,
        dark = 0xFFD9707A,
    ),
    Leaf(
        listOf(
            "..........",
            "......ooo.",
            "....ooabo.",
            "...oabaao.",
            "..oabacao.",
            "..oaacaao.",
            "..oacaao..",
            ".ocoaoo...",
            "oco.oo....",
            "oo........",
        ),
        main = 0xFF7CE38B,
        light = 0xFFC4F5C9,
        dark = 0xFF3E8F5A,
    ),
    StarPiece(
        listOf(
            "..........",
            "....oo....",
            "...owao...",
            "ooooabaoo.",
            "oaabaaaaao",
            ".oaaaaaco.",
            "..oaaaco..",
            "..oacoaco.",
            ".oaco.oco.",
            ".ooo...oo.",
        ),
        main = 0xFFFFD84D,
        light = 0xFFFFF4B8,
        dark = 0xFFE0A030,
    ),
    Cartridge(
        listOf(
            "..........",
            "..oooooo..",
            "..oaaaao..",
            "..obbbbo..",
            "..obcbbo..",
            "..obbbbo..",
            "..oaaaao..",
            "..oaaaao..",
            "..ocococ..",
            "..oooooo..",
        ),
        main = 0xFF8A86A6,
        light = 0xFFFF8A3D,
        dark = 0xFFFFD84D,
    ),
    Pebble(
        listOf(
            "..........",
            "..........",
            "..........",
            "...oooo...",
            "..obwaao..",
            ".obaaaaao.",
            ".oaaaaaco.",
            ".oaaaacco.",
            "..occcco..",
            "...oooo...",
        ),
        main = 0xFF9C98B8,
        light = 0xFFC9C5DE,
        dark = 0xFF5E5A7A,
    ),
    Feather(
        listOf(
            ".......oo.",
            "......obo.",
            ".....obao.",
            "....obaao.",
            "...obaaoo.",
            "..obaaoo..",
            "..oaaco...",
            ".oacoo....",
            "oco.......",
            "oo........",
        ),
        main = 0xFF7FD8FF,
        light = 0xFFD2F2FF,
        dark = 0xFF3D8FC0,
    ),
    Acorn(
        listOf(
            "..........",
            "....oo....",
            "...ocoo...",
            "..occcco..",
            ".occcccco.",
            ".oaaaaaao.",
            ".obaaaaco.",
            "..oaaaco..",
            "...oaco...",
            "....oo....",
        ),
        main = 0xFFC98A4B,
        light = 0xFFE8B880,
        dark = 0xFF6E4A2A,
    ),
    Key(
        listOf(
            "..........",
            "..oooo....",
            ".oabbao...",
            ".oaooao...",
            ".oabbao...",
            "..oaaoo...",
            "...oao....",
            "...oaoo...",
            "...oaaao..",
            "...ooooo..",
        ),
        main = 0xFFFFC94D,
        light = 0xFFFFF0B0,
        dark = 0xFFB07A20,
    ),

    /** Rare: after a night of the full moon. */
    MoonStone(
        listOf(
            "..........",
            "...oooo...",
            "..obwbao..",
            ".obwbaaao.",
            ".obbaaaao.",
            ".oaaaaaco.",
            ".oaaaacco.",
            "..oaccco..",
            "...oooo...",
            "..........",
        ),
        main = 0xFFE0DCFF,
        light = 0xFFFFFFFF,
        dark = 0xFFA79FE0,
    ),

    /** Rare: while it snows. */
    SnowCrystal(
        listOf(
            "....oo....",
            "..oooaooo.",
            "..oaoaoao.",
            "ooooaaaooo",
            "oaaaawaaao",
            "ooooaaaooo",
            "..oaoaoao.",
            "..oooaooo.",
            "....oao...",
            "....ooo...",
        ),
        main = 0xFFD2F2FF,
        light = 0xFFFFFFFF,
        dark = 0xFF7FD8FF,
    ),
}

/** The name of [look], as a string resource: for TalkBack on home and under it on the shelf. */
fun findName(look: FindLook): Int =
    when (look) {
        FindLook.Shell -> R.string.find_shell
        FindLook.Leaf -> R.string.find_leaf
        FindLook.StarPiece -> R.string.find_star_piece
        FindLook.Cartridge -> R.string.find_cartridge
        FindLook.Pebble -> R.string.find_pebble
        FindLook.Feather -> R.string.find_feather
        FindLook.Acorn -> R.string.find_acorn
        FindLook.Key -> R.string.find_key
        FindLook.MoonStone -> R.string.find_moon_stone
        FindLook.SnowCrystal -> R.string.find_snow_crystal
    }

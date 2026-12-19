package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The pirate island (#304), as the bays of classic point-and-click adventures have them: a calm sea up to the horizon
 * with a hazy mountain island and thin clouds above it, a ship at anchor in the bay and the sky's light on the water,
 * and in front a sandy hill with palms and a tavern on stilts, its jetty with lanterns, cargo and a rowboat tied at its
 * end. The hill rises at the right, so the left, behind home's app names, stays open sea. Calm, the light on the water
 * shimmers, the lanterns flicker softly at night, the ship's masts sway, the rowboat bobs and the foam laps the beach;
 * lively, gulls cross by day and at dusk, now and then on a dark night a skiff is rowed slowly across the bay with its
 * lantern lit, the flags wave and the clouds drift, and very rarely a three-headed monkey peeks over a bush on the
 * hill, looks about and ducks away. The ripples stand still. Our own drawing: no game's characters, places or art.
 */
internal class PirateIsland(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the ship in the bay and the tavern on its jetty. */
    override val focus: BackdropFocus = BackdropFocus(0.3f, 0.7f, 0.8f, 0.88f)

    private val width = area.width
    private val height = area.height

    /** The first row of the sea. */
    val horizon: Int = height - max(MIN_SEA, (height * SEA_SHARE).roundToInt())
    private val sea = height - horizon

    // ---- Colours ----

    /** The sea from the horizon to the shore: hazy with the sky's colour far away, deep and dark near. */
    private val seaBands =
        tones.scenery(0xFF2C3488, SEA_HAZE).let { far ->
            val near = tones.scenery(0xFF0A1830)
            List(SEA_BANDS) { blend(far, near, it / (SEA_BANDS - 1f)) }
        }

    /** A ripple's light crest in each band: partway to the band above, so it shows but stays quiet. */
    private val crests = seaBands.indices.map { blend(seaBands[it], seaBands[max(0, it - 1)], RIPPLE_LIGHT) }

    /** The shade under a near ripple's crest: the next band's darker colour. */
    private val troughs = seaBands.indices.map { seaBands[min(SEA_BANDS - 1, it + 1)] }
    private val skyLight = tones.scenery(0xFFF4E6C8, LIGHT_HAZE)
    private val skyLightDim = tones.scenery(0xFFB8B4C8, LIGHT_HAZE)
    private val sunGlint = tones.scenery(0xFFFFFFFF, SUN_HAZE)
    private val sunGlintDim = tones.scenery(0xFFC4D4EA, SUN_HAZE)
    private val farLand = tones.scenery(0xFF34506A, FAR)
    private val farLandLit = tones.scenery(0xFF4E6A7E, FAR)
    private val farLight = tones.lamp(0xFFB06A34, 0xFF34506A)
    private val cloud = tones.scenery(0xFF5A4A78, CLOUD_HAZE)
    private val cloudLit = tones.scenery(0xFF9A82A8, CLOUD_HAZE)
    private val sand = tones.scenery(0xFF846848)
    private val sandLit = tones.scenery(0xFFBC9462)
    private val sandMid = tones.scenery(0xFF66503A)
    private val sandDark = tones.scenery(0xFF4E3C2C)
    private val grass = tones.scenery(0xFF3E6A3A)
    private val grassDark = tones.scenery(0xFF24452A)
    private val rock = tones.scenery(0xFF4A4650)
    private val rockDark = tones.scenery(0xFF2A2830)
    private val foam = tones.scenery(0xFF8C9CB4, MIDDLE)
    private val leaf = tones.scenery(0xFF3E7E44)
    private val leafLit = tones.scenery(0xFF6AA45A)
    private val leafDark = tones.scenery(0xFF1E4A2C)
    private val trunk = tones.scenery(0xFF8C6844)
    private val trunkLit = tones.scenery(0xFFA8845A)
    private val trunkDark = tones.scenery(0xFF4E3826)
    private val nut = tones.scenery(0xFF3A2A1C)
    private val wood = tones.scenery(0xFF56402C)
    private val woodLit = tones.scenery(0xFF86643E)
    private val woodDark = tones.scenery(0xFF2C1E16)
    private val plankLit = tones.lamp(0xFF9A5A2E, 0xFF86643E)
    private val thatch = tones.scenery(0xFF967846)
    private val thatchLit = tones.scenery(0xFFBC9A5C)
    private val thatchDark = tones.scenery(0xFF5A4428)
    private val cloth = tones.scenery(0xFFA8343A)
    private val window = tones.lamp(0xFFFFB24C, 0xFF2C1E14)
    private val windowGlow = tones.lamp(0xFFC8662A, 0xFF3E2818)
    private val lampOnWater = tones.lamp(0xFF7A4228, 0xFF16284E)
    private val hull = tones.scenery(0xFF5A3A28, MIDDLE)
    private val hullLit = tones.scenery(0xFF8A6038, MIDDLE)
    private val hullDark = tones.scenery(0xFF2E1E18, MIDDLE)
    private val sail = tones.scenery(0xFFE0D4B8, MIDDLE)
    private val sailShade = tones.scenery(0xFF9A8C74, MIDDLE)
    private val mast = tones.scenery(0xFF3A281C, MIDDLE)
    private val rope = tones.scenery(0xFF6A5A48, MIDDLE)
    private val flag = tones.scenery(0xFF16141C, MIDDLE)
    private val flagMark = tones.scenery(0xFFE4E4E4, MIDDLE)
    private val porthole = tones.lamp(0xFFFFB24C, 0xFF2E1E18)
    private val shipShadow = tones.scenery(0xFF101830, MIDDLE)
    private val gull = tones.scenery(0xFFD8D8E0, MIDDLE)
    private val skiffWood = tones.scenery(0xFF3A2A20, MIDDLE)
    private val rower = tones.scenery(0xFF1C1820, MIDDLE)

    /**
     * The monkey's colours: by day as the world's light makes them, at dusk and at night as the tavern's lanterns light
     * it, so it reads against the dark sea, never brighter than text allows; its dark outline.
     */
    private fun monkeyLit(argb: Long): Int =
        if (tones.night) SkySprites.textSafe(Color(argb)).toArgb() else tones.scenery(argb)

    private val fur = monkeyLit(0xFF8A6040)
    private val furDark = monkeyLit(0xFF5C3E28)
    private val muzzle = monkeyLit(0xFFE0B890)
    private val monkeyEye = tones.scenery(0xFF100A06)
    private val monkeyOutline = tones.scenery(0xFF140C08)

    // ---- Pictures, made once ----

    private val bigCrown =
        picture(
            mapOf('H' to leafLit, 'L' to leaf, 'l' to leafDark, 'c' to nut),
            "..........HHH.HHH........",
            "......HHHHLLLHLLLHHHH....",
            "...HHHLLLLLLlLLLLLLLLHH..",
            ".HHLLLLLll.lLLLl.llLLLLH.",
            "HLLLLll...HLLlLLH...llLLH",
            "LLLl.....HLLl.lLLH....lLL",
            "LLl.....HLLl.c.lLLH....lL",
            "Ll.....HLl..ccc..lLH....l",
            "l.....HLl.........lLH....",
            ".....HLl...........lL....",
            ".....Ll.............l....",
            ".....l...................",
        )

    /** A small crown for small screens, such as the settings' previews. */
    private val smallCrown =
        picture(
            mapOf('H' to leafLit, 'L' to leaf, 'l' to leafDark),
            "...HHLHH...",
            ".HHLLLLLHH.",
            "HLLl.l.lLLH",
            "Ll.......lL",
            "l.........l",
        )

    /** A younger palm's crown, for the short one. */
    private val youngCrown =
        picture(
            mapOf('H' to leafLit, 'L' to leaf, 'l' to leafDark, 'c' to nut),
            "......HHH.HH.......",
            "...HHHLLLHLLLHH....",
            ".HHLLLllLLlLLLLHH..",
            "HLLl...HLLlLH..lLLH",
            "Ll....HLl.c.lLH..lL",
            "l....HLl.ccc..lLH..",
            ".....Ll........lL..",
            ".....l..........l..",
        )

    private val small = sea < BIG_CROWN_SEA

    /**
     * A palm with [crown] [crownTop] rows above the top of its trunk, [trunkHeight] tall, the crown [lean] pixels to
     * the right of its foot, which is in column [foot] of the crown. Its trunk bends more towards the foot.
     */
    private fun palm(
        crown: Picture,
        crownTop: Int,
        trunkHeight: Int,
        lean: Int,
    ): Picture {
        val out = Picture(crown.width + lean, crownTop + trunkHeight)
        var above = foot(crown) + lean
        for (r in 0 until trunkHeight) {
            val t = r.toFloat() / max(1, trunkHeight - 1)
            val x = foot(crown) + lean - (lean * t * t).roundToInt()
            val y = crownTop + r
            // Two pixels wide, lit on the left and ringed, and joined to the row above where the trunk bends.
            for (column in min(x, above)..max(x, above)) {
                out[column, y] = if (r % RING == RING - 1) trunk else trunkLit
            }
            out[max(x, above) + 1, y] = trunkDark
            if (r >= trunkHeight - 2) out[x - 1, y] = trunkDark
            above = x
        }
        out.draw(crown, lean, 0)
        return out
    }

    /** The column of the trunk's top under [crown], and of the foot in its palm's picture. */
    private fun foot(crown: Picture): Int = crown.width / 2 - 1

    private val tallCrown = if (small) smallCrown else bigCrown
    private val shortCrown = if (small) smallCrown else youngCrown
    private val tallTrunk = min(TALL_TRUNK, (sea * TALL_SHARE).roundToInt())
    private val tallPalm =
        palm(
            tallCrown,
            if (small) SMALL_CROWN_TOP else BIG_CROWN_TOP,
            tallTrunk,
            min(TALL_LEAN, tallTrunk / LEAN_SHARE),
        )
    private val shortPalm =
        palm(
            shortCrown,
            if (small) SMALL_CROWN_TOP else YOUNG_CROWN_TOP,
            tallTrunk * SHORT_SHARE / SHARES,
            SHORT_LEAN,
        ).mirrored()

    private val tavern =
        picture(
            mapOf(
                'R' to thatchDark,
                'r' to thatch,
                'h' to thatchLit,
                'w' to wood,
                'W' to woodDark,
                'k' to woodLit,
                'y' to window,
                'o' to windowGlow,
            ),
            ".............W..............",
            ".............W..............",
            ".............W..............",
            "..........RRhhrrRR..........",
            "........RRhhhrrrrrRR........",
            "......RRhhhrrrrrrrrrRR......",
            "....RRhhhhrrrrrRrrrrrrRR....",
            "..RRhhhhrrrRrrrrrrrrRrrrRR..",
            "RRhhhhrrrrrrrRrrrrrrrrrRrrRR",
            "RrRRrRRrRRrRRrRRrRRrRRrRRrRR",
            ".RWWWWWWWWWWWWWWWWWWWWWWWWR.",
            "..WkwwwwwwwwwwwwwwwwwwwwwW..",
            "..WkWWWWWWWwWWWWWwWWWWWWWW..",
            "..WkWyyWyyWwWwyyWwWyyWyyWW..",
            "..WkWyyWyyWwWwyyWwWyyWyyWW..",
            "..WkWWWWWWWwWwyyWwWWWWWWWW..",
            "..WkWoyWoyWwWwyyWwWoyWoyWW..",
            "..WkWkkkkkWwWwyyWwWkkkkkWW..",
            "..WkwwwwwwwwWwyyWwwwwwwwwW..",
            "..WkwwwwwwwwWwooWwwwwwwwwW..",
            "..WWWWWWWWWWWWWWWWWWWWWWWW..",
        )

    private val sign =
        picture(
            mapOf('W' to woodDark, 'k' to woodLit),
            "WWWWWW",
            "..W..W",
            "..kkkk",
            "..kkkk",
            "..kkkk",
        )

    private val barrel =
        picture(mapOf('w' to wood, 'k' to woodLit, 'W' to woodDark), ".kwW.", "WWWWW", "kwwwW", "WWWWW", ".kwW.")
    private val crate =
        picture(mapOf('w' to wood, 'k' to woodLit, 'W' to woodDark), "kkkkkW", "kWwwWW", "kwWWwW", "kWwwWW", "WWWWWW")
    private val bush =
        picture(
            mapOf('H' to leafLit, 'L' to leaf, 'l' to leafDark),
            "..HL....",
            ".HLLlHL.",
            "HLLlLLLl",
            "lLllllLl",
        )
    private val rocks =
        picture(
            mapOf('r' to rock, 'R' to rockDark, 'f' to foam),
            "...rr.....",
            "..rrRR.rR.",
            ".rrrRRrrRR",
            "frrRRRrRRf",
        )
    private val stone = picture(mapOf('r' to rock, 'R' to rockDark), ".rr.", "rrRR")
    private val pebble = picture(mapOf('r' to rock, 'R' to rockDark), "rR")
    private val boat =
        picture(
            mapOf('w' to wood, 'k' to woodLit, 'W' to woodDark, 's' to shipShadow),
            "kW.........Wk",
            ".kkkkkkkkkkk.",
            ".WwwwwwwwwwW.",
            "..WWWWWWWWW..",
            "...sssssss...",
        )

    /** The ship below its flag's row: square sails bellied by the wind, a gaff sail aft, stays and a bowsprit. */
    private val shipRows =
        listOf(
            "............rrrm..............",
            "........mrrr...mr......m......",
            "......sssSs..sssSsr....m......",
            "......ssssS..ssssS.r...ms.....",
            ".....r.sSs....sSs...r..msS....",
            "....r...m......m.....rrmssS...",
            "...r.sssSss.sssSss.....msssS..",
            "..r..ssssSs.ssssSs.....msssS..",
            ".r...ssssSs.ssssSs.....mssssS.",
            "m.....sssS...sssS......mmmmmm.",
            ".m......m......m.......m.HHHH.",
            "..mm.....................HkkH.",
            "...kkkkkkkkkkkkkkkkkkkkkkkkkkH",
            "....hHHHHHHHHHHHHHHHHHHHHHoHoH",
            ".....hhhhohhhhohhhhohhhhhhhhH.",
            "......hhhhhhhhhhhhhhhhhhhhhH..",
        )

    /**
     * The ship with its flag [up] or blowing out, and its masts' tips [swaying] a pixel to the right, as it rolls a
     * little at anchor.
     */
    private fun ship(
        up: Boolean,
        swaying: Boolean,
    ): Picture {
        val flagRow = if (up) "...............fFf............" else "...............ff............."
        val rows = listOf(flagRow) + shipRows
        val tip = if (up) rows else listOf(flagRow, rows[1].replaceRange(FLAG_X, FLAG_X + 2, "fF")) + rows.drop(2)
        val swayed = tip.mapIndexed { i, row -> if (swaying && i < SWAY_ROWS) "." + row.dropLast(1) else row }
        return picture(
            mapOf(
                's' to sail,
                'S' to sailShade,
                'm' to mast,
                'r' to rope,
                'f' to flag,
                'F' to flagMark,
                'h' to hull,
                'k' to hullLit,
                'H' to hullDark,
                'o' to porthole,
            ),
            *swayed.toTypedArray(),
        )
    }

    /** The ship by flag (up, blowing) and masts (still, swaying). */
    private val ships = listOf(false, true).flatMap { blowing -> listOf(false, true).map { ship(!blowing, it) } }
    private val shipStill = ships.first()

    private fun lantern(
        core: Int,
        glow: Int,
    ): Picture = picture(mapOf('p' to woodDark, 'g' to glow, 'G' to core), "ppp", "gGg", "GGG", "gGg", ".p.")

    private val lanternBright = lantern(window, windowGlow)
    private val lanternDim = lantern(window, tones.lamp(0xFFA4502A, 0xFF3E2818))
    private val pennant = picture(mapOf('f' to cloth), ".ff", "fff")
    private val pennantWaving = picture(mapOf('f' to cloth), "fff", ".ff")
    private val gullUp = picture(mapOf('g' to gull), ".g.g.", "g.g.g")
    private val gullDown = picture(mapOf('g' to gull), "gg.gg", "..g..")

    /**
     * A little skiff far out on the bay at night, going right: a lantern on a pole at its stern lighting its gunwale
     * and the water under it, and someone rowing, leaning forward and pulling back. Going left it is mirrored.
     */
    private val skiffRight =
        SKIFF_LOOKS.map { rows ->
            picture(
                mapOf(
                    'y' to window,
                    'p' to skiffWood,
                    'k' to plankLit,
                    'h' to skiffWood,
                    'r' to rower,
                    'g' to lampOnWater,
                    'f' to foam,
                ),
                *rows.toTypedArray(),
            )
        }
    private val skiffLeft = skiffRight.map { it.mirrored() }
    val skiffLooks: List<Picture> = skiffRight + skiffLeft

    // ---- Where things are ----

    /**
     * The island reaches in from the right edge, highest there, so the open sea lies behind home's app names on the
     * left. It is drawn from the left edge and turned round: [flip] is where a picture at a column of the drawing lies.
     */
    private val islandWidth = min((width * ISLAND_SHARE).roundToInt(), MAX_ISLAND)
    private val peak = min(MAX_PEAK, max(2, (sea * PEAK_SHARE).roundToInt()))

    /** The island's height above the bottom at column [x]: a round hill sloping down into the sea. */
    private fun islandHeight(x: Int): Int {
        if (x >= islandWidth) return 0
        val t = max(0, x).toFloat() / islandWidth
        return (peak * (1 - t.pow(HILL_POWER))).roundToInt() + 1
    }

    /** The first sand row at column [x]. */
    private fun surface(x: Int): Int = height - islandHeight(x)

    /** The tavern stands where the hill meets the water, if there is room for it; its jetty runs out into the bay. */
    private val hasTavern = islandWidth >= tavern.width
    private val plank = height - max(MIN_PLANK, sea / PLANK_SHARE)
    private val tavernX = islandWidth - tavern.width / 2
    private val tavernY = plank - tavern.height + 1
    private val jettyStart = tavernX + tavern.width - 2
    private val jettyEnd = min(width - 2, jettyStart + min(MAX_JETTY, (width * JETTY_SHARE).roundToInt()))

    /** The jetty's posts, [POST_GAP] apart, and one at its end, never two close together. */
    private val posts =
        if (hasTavern) {
            (jettyStart + POST_GAP until jettyEnd - POST_GAP / 2 step POST_GAP).toList() + (jettyEnd - 1)
        } else {
            emptyList()
        }

    /** The rowboat is tied off at the jetty's end, or in its last gap if there is no room past it. */
    private val boatX = min(jettyEnd + 1, width - boat.width)
    private val lanterns = listOfNotNull(posts.firstOrNull(), posts.lastOrNull()?.takeIf { posts.size > 1 })

    /** The ship lies at anchor out in the bay, where it is clear of the island's palms. */
    private val shipX = (width * SHIP_AT).roundToInt() - shipStill.width / 2
    private val waterline = horizon + min(SHIP_WATERLINE, sea / 4)
    private val shipY = waterline - shipStill.height
    private val hasShip = shipX >= 0 && shipX + shipStill.width <= width - islandWidth / 2

    /** Where a picture [wide] columns wide at column [x] of the island as drawn lies, turned round to the right. */
    private fun flip(
        x: Int,
        wide: Int,
    ): Int = width - x - wide

    /**
     * A three-headed monkey, a scruffy one, as it peeks over a bush: in a look for each turn of its heads, each head
     * looking its own way, pale-faced and outlined dark so it reads at a glance. The first is how it comes up and ducks
     * away.
     */
    val monkeyLooks: List<Picture> =
        MONKEY_TURNS.map { turn ->
            val heads = turn.map { MONKEY_HEADS.getValue(it) }
            val rows = List(MONKEY_HEAD_ROWS) { r -> heads.joinToString(".") { it[r] } } + MONKEY_BODY
            picture(mapOf('f' to fur, 'F' to furDark, 'd' to muzzle, 'e' to monkeyEye), *rows.toTypedArray())
                .outlined(monkeyOutline)
        }

    /** The bush the monkey peeks over: the first on the hill, between the palms; its left column and top row. */
    private val monkeyBush =
        (islandWidth * BUSHES[0]).roundToInt().let { x -> x to surface(x + bush.width / 2) - bush.height + 2 }

    /**
     * Where the monkey is when it is all the way up: a little downhill of the bush, its shoulders and hands just over
     * the bush's top; and how many rows it comes up, from all of it below the hill.
     */
    private val monkeyX = monkeyBush.first + bush.width / 2 - monkeyLooks[0].width / 2 + MONKEY_DOWNHILL
    private val monkeyTop = monkeyBush.second - MONKEY_HEAD_ROWS - 1 - MONKEY_LIFT
    private val monkeyRise =
        (monkeyX until monkeyX + monkeyLooks[0].width).maxOf { surface(it.coerceIn(0, islandWidth - 1)) } -
            monkeyTop - 1

    /** How long the monkey's visit lasts: up a row at a time, its heads' glances, and down a row a step. */
    private val monkeySteps = monkeyRise * MONKEY_RISE_STEPS + MONKEY_GLANCES.size * MONKEY_GLANCE_STEPS + monkeyRise

    /** The skiff's top: further out than the ship, which it passes behind. */
    private val skiffY = horizon + max(2, (waterline - horizon) / 2) - SKIFF_LOOKS[0].size + 2
    private val skiffPeriod = max(SKIFF_PERIOD, (width + SKIFF_MARGIN * 2) * SKIFF_SLOW + SKIFF_REST)

    /** The sky's light on the water: a column of glitter below the moon's column, widening towards the shore. */
    private val pathX = (width * PATH_AT).roundToInt()
    private val pathWidth = max(2, min(PATH_WIDTH, width / PATH_SHARE))

    /** The tall palm's foot: up on the hill. */
    private val tallFoot = min(TALL_PALM_FOOT, islandWidth / 3)

    /** Where the foreground's picture starts: high enough for the tall palm. */
    private val foregroundTop = min(horizon, surface(tallFoot) - tallPalm.height)

    /** The far land's height: lower over a small sea, so it stays far away. */
    private val farHeight = min(FAR_HEIGHT, sea / 2)

    /** The clouds' rows, above the far land. */
    private val cloudRows = min(CLOUD_ROWS, sea / 2)

    override val layers: List<BackdropLayer> =
        listOf(
            BackdropLayer(horizon - farHeight, farLand().mirrored()),
            BackdropLayer(horizon, seaPicture()),
            BackdropLayer(horizon - farHeight - CLOUD_GAP - cloudRows, clouds(), drift = CLOUD_DRIFT),
            BackdropLayer(foregroundTop, foreground().mirrored()),
        )

    /** The ripples: they stand still, as on a calm bay. */
    val rippling: Picture = ripples()

    /** [from] with [amount] of [to] mixed in. */
    private fun blend(
        from: Int,
        to: Int,
        amount: Float,
    ): Int = Dither.interpolate(intArrayOf(from, to), amount)

    /** A mountain far away, a low ridge beside it, and a cape at the right; at night a few lights at its foot. */
    private fun farLand(): Picture {
        val out = Picture(width, farHeight)

        fun ridge(
            center: Float,
            half: Float,
            top: Float,
            sharp: Float,
        ) {
            for (x in (center - half).toInt()..(center + half).toInt()) {
                val d = abs(x - center) / half
                val rise = (top * (1 - d.pow(sharp)) + BUMPS * (sin(x * BUMP_WAVE) + sin(x * BUMP_SWELL))).roundToInt()
                for (y in max(0, farHeight - rise) until farHeight) {
                    out[x, y] = if (x < center && y < farHeight - rise + 2) farLandLit else farLand
                }
            }
        }
        ridge(width * RIDGE_AT, width * RIDGE_HALF, farHeight * RIDGE_TOP, RIDGE_SHARP)
        ridge(width * MOUNTAIN_AT, width * MOUNTAIN_HALF, farHeight - 1f, MOUNTAIN_SHARP)
        ridge(width * CAPE_AT, width * CAPE_HALF, farHeight * CAPE_TOP, CAPE_SHARP)
        if (tones.night && hasTavern) {
            // A village on the mountain's foot, its lights only where there is land around them.
            FAR_LIGHTS.forEach {
                val x = (width * (MOUNTAIN_AT + MOUNTAIN_HALF * it)).roundToInt()
                val y = farHeight - 2
                if (out[x, y - 1] != 0) out[x, y] = farLight
            }
        }
        return out
    }

    /** The band of the sea at its row [row]: thin near the horizon, wide near the shore, as far water looks. */
    private fun bandAt(row: Int): Float {
        val t = row.toFloat() / max(1, sea - 1)
        return t.pow(BAND_CURVE) * (SEA_BANDS - 1)
    }

    /** The sea in bands, each flat with a dithered seam to the next (else smooth), the sky's light on its edge. */
    private fun seaPicture(): Picture =
        Picture(width, sea).also { out ->
            for (y in 0 until sea) {
                val band = bandAt(y)
                val index = band.toInt().coerceAtMost(SEA_BANDS - 2)
                val within = band - index
                for (x in 0 until width) {
                    out[x, y] =
                        if (tones.dithering) {
                            val seam = ((within - (1 - SEAM)) / SEAM).coerceIn(0f, 1f)
                            if (seam > threshold(x, y)) seaBands[index + 1] else seaBands[index]
                        } else {
                            blend(seaBands[index], seaBands[index + 1], within)
                        }
                }
            }
            for (x in 0 until width) out[x, 0] = skyLightDim
        }

    /**
     * A few long thin clouds over the far land, lit along their tops. They come round the width without a seam, as
     * they drift while lively.
     */
    private fun clouds(): Picture {
        val out = Picture(width, max(1, cloudRows))
        if (cloudRows < 2 || width < CLOUD_SPACE) return out
        repeat(width / CLOUD_SPACE) { i ->
            val y = 1 + hash(cloudRows - 1, i.toLong(), 1)
            val length = min(width / 2, CLOUD_LENGTH + hash(CLOUD_LENGTH, i.toLong(), 2))
            val start = hash(width, i.toLong(), 3)
            for (k in 0 until length) {
                val x = (start + k) % width
                out[x, y] = cloud
                if (k in CLOUD_TAPER until length - CLOUD_TAPER * 2) out[x, y - 1] = cloudLit
            }
        }
        return out
    }

    /** Long thin ripples, few and short far away, longer near the shore and there with a shade under them. */
    private fun ripples(): Picture {
        val out = Picture(width, sea)
        for (row in 2 until sea) {
            if (hash(RIPPLE_ROWS, row.toLong()) == 0) continue
            val band = bandAt(row).toInt()
            val near = row.toFloat() / sea
            val gap = (FAR_RIPPLE_GAP - (FAR_RIPPLE_GAP - NEAR_RIPPLE_GAP) * near).roundToInt()
            var x = hash(gap, row.toLong(), 1)
            while (x < width) {
                val length = 1 + (near * MAX_RIPPLE).roundToInt() + hash(2, x.toLong(), row.toLong())
                repeat(length) { out[x + it, row] = crests[band] }
                if (near > TROUGH_FROM) repeat(length - 1) { out[x + 1 + it, row + 1] = troughs[band] }
                x += length + gap / 2 + hash(gap, x.toLong(), row.toLong(), 2)
            }
        }
        return out
    }

    private fun foreground(): Picture {
        val out = Picture(width, height - foregroundTop)
        val top = foregroundTop
        if (hasTavern) jetty(out, top)
        // The hill: lit along its top, then flat strata of sand, darker deeper down, and grass on its crown.
        for (x in 0 until islandWidth) {
            val first = surface(x)
            val grassy = x < islandWidth * GRASS_SHARE
            val wave = (sin(x * STRATA_WAVE) * STRATA_SWAY).roundToInt()
            for (y in first until height) {
                val depth = y - first
                out[x, y - top] =
                    when {
                        grassy && depth == 0 -> grass
                        grassy && depth == 1 && hash(2, x.toLong()) == 0 -> grassDark
                        depth == 0 -> sandLit
                        depth < SAND_DEPTH + wave -> sand
                        depth < SAND_DEPTH * 2 + wave * 2 -> sandMid
                        else -> sandDark
                    }
            }
            if (grassy && hash(TUFTS, x.toLong()) == 0) out[x, first - 1 - top] = grass
        }
        if (!small) {
            STONES.forEach { (along, down) ->
                val x = (islandWidth * along).roundToInt()
                val y = surface(x) + down
                out.draw(if (down > SAND_DEPTH * 2) stone else pebble, x, min(y, height - stone.height) - top)
            }
        }
        // Rocks where the beach runs into the water, a little above the bottom so they show.
        val rocksY = height - rocks.height - ROCKS_UP
        val shore = (0 until islandWidth).lastOrNull { surface(it) <= rocksY + rocks.height - 1 } ?: islandWidth
        out.draw(rocks, shore - rocks.width / 2, rocksY - top)
        if (!small) {
            BUSHES.forEach {
                val x = (islandWidth * it).roundToInt()
                out.draw(bush, x, surface(x + bush.width / 2) - bush.height + 2 - top)
            }
        }
        // The palms: a young one beside the tavern, a tall one up on the hill leaning out over the bay.
        if (hasTavern) {
            val foot = tavernX - SHORT_PALM_BEFORE
            out.draw(shortPalm, foot - (shortPalm.width - 1 - foot(shortCrown)), surface(foot) - shortPalm.height - top)
            out.draw(tavern, tavernX, tavernY - top)
            out.draw(sign, tavernX + tavern.width - 1, tavernY + SIGN_DOWN - top)
        }
        out.draw(tallPalm, tallFoot - foot(tallCrown), surface(tallFoot) - tallPalm.height + 1 - top)
        return out
    }

    /** The jetty's planks and posts, the tavern's stilts, the rope between the lanterns and the cargo. */
    private fun jetty(
        out: Picture,
        top: Int,
    ) {
        for (x in jettyStart until jettyEnd) {
            val lit = lanterns.any { abs(it - x) <= LANTERN_REACH }
            out[x, plank - top] = if (lit) plankLit else woodLit
            out[x, plank + 1 - top] = woodDark
        }
        val stilts = (tavernX + STILT_GAP / 2 until jettyStart step STILT_GAP)
        (posts + stilts).forEach { x ->
            for (y in plank + 2 until height) out[x, y - top] = woodDark
        }
        lanterns.forEach { x ->
            for (y in plank - LANTERN_POST until plank) out[x, y - top] = woodDark
        }
        if (lanterns.size == 2) {
            val (a, b) = lanterns
            for (x in a + 1 until b) {
                val t = (x - a).toFloat() / (b - a)
                out[x, plank - LANTERN_POST + 1 + (ROPE_SAG * 4 * t * (1 - t)).roundToInt() - top] = trunkDark
            }
        }
        // The rowboat's line, from the last post down to its bow.
        if (posts.isNotEmpty()) {
            val from = posts.last()
            val to = boatX
            for (x in from + 1..to) {
                val t = (x - from).toFloat() / max(1, to - from)
                out[x, plank + 2 + (t * (BOAT_DOWN - 2)).roundToInt() - top] = trunkDark
            }
        }
        val cargo = (lanterns.firstOrNull() ?: jettyStart) + CARGO_AFTER
        out.draw(crate, cargo, plank - crate.height - top)
        out.draw(barrel, cargo + crate.width + 1, plank - barrel.height - top)
    }

    /** The ordered dithering's threshold at [x], [y], as the sky has it. */
    private fun threshold(
        x: Int,
        y: Int,
    ): Float = (BAYER[y and 3][x and 3] + 0.5f) / BAYER_CELLS

    // ---- What moves ----

    /**
     * The sky's light on the water, in [PATH_LOOKS] looks to shimmer through: at night the moon's long column, at dusk
     * a shorter warm glint near the horizon, and by day the sun's pale glitter, broader and more broken up.
     */
    val paths: List<Picture> =
        List(PATH_LOOKS) { look ->
            when {
                tones.dark -> glitter(look, reach = 1f)
                tones.warm -> glitter(look, reach = DUSK_REACH)
                else -> glitter(look, DAY_REACH, sunGlint, sunGlintDim, DAY_FLICKER)
            }
        }

    /**
     * The glitter in its [look], down a [reach] of the sea: dashes on every other row, wider apart and fewer towards
     * its end, [bright] in the middle, else [dim]; each look moves every row's dashes a pixel or not and drops one in
     * [flicker], so the light shimmers in place.
     */
    private fun glitter(
        look: Int,
        reach: Float,
        bright: Int = skyLight,
        dim: Int = skyLightDim,
        flicker: Int = GLITTER_FLICKER,
    ): Picture {
        val out = Picture(pathWidth, sea)
        val rows = (sea * reach).roundToInt()
        for (row in 1 until rows step 2) {
            val near = row.toFloat() / rows
            val half = 1 + (near * reach * (pathWidth / 2 - 1)).roundToInt()
            val shift = hash(3, row.toLong(), look.toLong()) - 1
            var x = pathWidth / 2 - half + hash(2, row.toLong())
            while (x <= pathWidth / 2 + half) {
                val length = 1 + hash(2 + (near * MAX_GLITTER).toInt(), x.toLong(), row.toLong())
                val shown = hash(PERCENT, x.toLong(), row.toLong()) >= near * PATH_FADE
                val gone = hash(flicker, x.toLong(), row.toLong(), look.toLong()) == 0
                if (row == 1 || (shown && !gone)) {
                    val centre = abs(x - pathWidth / 2).toFloat() / (half + 1)
                    val color = if (centre < 0.5f - near / 2) bright else dim
                    repeat(length) { out[x + shift + it, row] = color }
                }
                x += length + 1 + hash(2, x.toLong(), row.toLong(), 3)
            }
        }
        return out
    }

    /** The ship's dark reflection under its hull, broken by the ripples. */
    private val shipShades =
        List(2) { look ->
            Picture(shipStill.width, SHADE_ROWS).also { out ->
                for (row in 0 until SHADE_ROWS) {
                    var x = SHADE_START + row * 2 + hash(2, row.toLong(), look.toLong())
                    while (x < shipStill.width - 2 - row * 2) {
                        val length = 2 + hash(SHADE_DASH, x.toLong(), row.toLong(), look.toLong())
                        repeat(length) { out[x + it, row] = seaBands[SHADE_BAND] }
                        x += length + 1 + row
                    }
                }
            }
        }

    /** Foam where the beach meets the water, in bits that reach out a little farther or not in each look. */
    private val foams =
        List(2) { look ->
            Picture(width, height - plank)
                .also { out ->
                    for (y in plank until height) {
                        val edge = (0 until islandWidth).lastOrNull { surface(it) <= y } ?: continue
                        val reach = hash(FOAM_REACH, y.toLong(), look.toLong())
                        repeat(reach) { out[edge + 1 + it, y - plank] = foam }
                    }
                }.mirrored()
        }

    /** The warm light of the lanterns and the tavern on the water below them at night, in two looks. */
    private val lampLights =
        List(2) { look ->
            Picture(LAMP_LIGHT_WIDTH, LAMP_LIGHT_ROWS * 2).also { out ->
                for (dash in 0 until LAMP_LIGHT_ROWS) {
                    val offset = (dash + look) % 2
                    val length = LAMP_LIGHT_WIDTH - dash - offset
                    repeat(length) { out[(LAMP_LIGHT_WIDTH - length + offset) / 2 + it, dash * 2] = lampOnWater }
                }
            }
        }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
        surprise: BackdropSurprise?,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            val look = if (calm) (step / PATH_STEPS % PATH_LOOKS).toInt() else 0
            val shimmer = if (calm) (step / LAMP_STEPS % 2).toInt() else 0
            add(PlacedPicture(rippling, 0, horizon, SEA))
            add(PlacedPicture(paths[look], pathX - pathWidth / 2, horizon, SEA))
            add(PlacedPicture(foams[if (calm) (step / FOAM_STEPS % 2).toInt() else 0], 0, plank, SEA))
            if (lively && tones.dark && hasShip) skiff(step)
            if (hasShip) {
                val blowing = if (lively && step / FLAG_STEPS % 2 == 1L) 2 else 0
                val swaying = if (calm && step / SWAY_STEPS % 2 == 1L) 1 else 0
                add(PlacedPicture(shipShades[shimmer], shipX, waterline, SEA))
                add(PlacedPicture(ships[blowing + swaying], shipX, shipY, SEA))
            }
            if (hasTavern && tones.night) {
                (lanterns + (tavernX + tavern.width / 2)).forEach { x ->
                    val lightX = flip(x - LAMP_LIGHT_WIDTH / 2, LAMP_LIGHT_WIDTH)
                    add(PlacedPicture(lampLights[shimmer], lightX, plank + 3, SEA))
                }
            }
            if (hasTavern) {
                lanterns.forEachIndexed { i, x ->
                    val dim = calm && tones.night && hash(FLICKER, i.toLong(), step / FLICKER_STEPS) == 0
                    val lantern = if (dim) lanternDim else lanternBright
                    add(PlacedPicture(lantern, flip(x - 1, lantern.width), plank - LANTERN_POST - 1, FRONT))
                }
                val waving = lively && step / FLAG_STEPS % 2 == 0L
                val flag = if (waving) pennantWaving else pennant
                add(PlacedPicture(flag, flip(tavernX + PENNANT_AT, flag.width), tavernY, FRONT))
                val bob = if (calm && step / BOB_STEPS % 2 == 1L) 1 else 0
                add(PlacedPicture(boat, flip(boatX, boat.width), plank + BOAT_DOWN + bob, FRONT))
            }
            if (lively && !tones.dark) gulls(step)
            when {
                surprise != null -> monkey(surprise.age(MONKEY, step))
                lively && !small -> monkey(monkeySince(step))
            }
        }

    /** The surprises (#332): the three-headed monkey, but not on small screens, where the hill has no bushes. */
    override val surprises: Int get() = if (small) 0 else 1

    override fun surpriseSteps(index: Int): Int = monkeySteps.toInt()

    /** How many steps ago the monkey last came up on its own at [step], while lively: once in [MONKEY_PERIOD] or so. */
    private fun monkeySince(step: Long): Long {
        val cycle = step / MONKEY_PERIOD
        return step % MONKEY_PERIOD - hash((MONKEY_PERIOD - monkeySteps).toInt(), cycle, 5)
    }

    /**
     * Very rarely a three-headed monkey peeks up from behind the bush between the palms, a row at a time, its heads
     * look about, each its own way, and it ducks away again, quicker: [t] steps after it started. Behind the hill,
     * which hides it below its bush.
     */
    private fun MutableList<PlacedPicture>.monkey(t: Long) {
        if (t !in 0 until monkeySteps) return
        val looking = monkeyRise * MONKEY_RISE_STEPS
        val ducking = monkeySteps - monkeyRise
        val up =
            when {
                t < looking -> t / MONKEY_RISE_STEPS + 1
                t >= ducking -> monkeySteps - t
                else -> monkeyRise.toLong()
            }.toInt()
        val glance =
            if (t < looking || t >= ducking) 0 else MONKEY_GLANCES[((t - looking) / MONKEY_GLANCE_STEPS).toInt()]
        val look = monkeyLooks[glance]
        add(PlacedPicture(look, flip(monkeyX, look.width), monkeyTop + monkeyRise - up, CLOUDS))
    }

    /** Now and then a flock of three gulls crosses low over the far land, from either side; not at night. */
    private fun MutableList<PlacedPicture>.gulls(step: Long) {
        val cycle = step / GULL_PERIOD
        val along = (step % GULL_PERIOD).toInt()
        val span = width + GULL_MARGIN * 2
        if (along >= span) return
        val leftToRight = cycle % 2 == 0L
        val lead = if (leftToRight) along - GULL_MARGIN else width + GULL_MARGIN - along
        val y = max(2, horizon - GULL_HEIGHT - hash(GULL_SPREAD, cycle))
        FLOCK.forEachIndexed { i, (back, down) ->
            val x = if (leftToRight) lead - back else lead + back
            val up = (step / 2 + i) % 2 == 0L
            add(PlacedPicture(if (up) gullUp else gullDown, x, y + down, FRONT))
        }
    }

    /** Now and then at night a skiff is rowed slowly across the bay, its lantern lit, one way or the other. */
    private fun MutableList<PlacedPicture>.skiff(step: Long) {
        val cycle = step / skiffPeriod
        val along = ((step % skiffPeriod) / SKIFF_SLOW).toInt()
        val look = skiffRight[0]
        if (along >= width + SKIFF_MARGIN * 2) return
        val stroke = (step / SKIFF_STROKE % skiffRight.size).toInt()
        if (cycle % 2 == 0L) {
            add(PlacedPicture(skiffRight[stroke], along - SKIFF_MARGIN - look.width / 2, skiffY, SEA))
        } else {
            add(PlacedPicture(skiffLeft[stroke], width + SKIFF_MARGIN - along - look.width / 2, skiffY, SEA))
        }
    }

    private companion object {
        const val SEA_SHARE = 0.26f
        const val MIN_SEA = 12
        const val SEA_BANDS = 6
        const val SEA_HAZE = 0.3f
        const val LIGHT_HAZE = 0.55f

        /** How the sea's bands widen towards the shore: below 1, the far ones are thinner. */
        const val BAND_CURVE = 0.6f

        /** The part of each band that is its dithered seam to the next. */
        const val SEAM = 0.3f
        const val BAYER_CELLS = 16f
        val BAYER = Dither.bayerMatrix(4)

        const val ISLAND_SHARE = 0.36f
        const val MAX_ISLAND = 120
        const val MAX_PEAK = 40
        const val PEAK_SHARE = 0.45f
        const val HILL_POWER = 1.6f
        const val SAND_DEPTH = 4

        /** The strata's gentle waves along the hill: how often and how far. */
        const val STRATA_WAVE = 0.45f
        const val STRATA_SWAY = 1.2f

        /** Stones on the hill: across its width, and how deep below its surface. */
        val STONES = listOf(0.12f to 12, 0.3f to 5, 0.45f to 14, 0.68f to 6)
        const val ROCKS_UP = 2
        const val GRASS_SHARE = 0.55f
        const val TUFTS = 3

        /** Where the bushes on the hill are, across its width. */
        val BUSHES = listOf(0.3f, 0.58f)

        const val FAR_HEIGHT = 12

        /** The far land's gentle bumps: their height and two waves along it, short and long. */
        const val BUMPS = 0.6f
        const val BUMP_WAVE = 0.9f
        const val BUMP_SWELL = 0.37f
        const val RIDGE_AT = 0.62f
        const val RIDGE_HALF = 0.16f
        const val RIDGE_TOP = 0.35f
        const val RIDGE_SHARP = 1.4f
        const val MOUNTAIN_AT = 0.38f
        const val MOUNTAIN_HALF = 0.18f
        const val MOUNTAIN_SHARP = 0.9f
        const val CAPE_AT = 1.02f
        const val CAPE_HALF = 0.1f
        const val CAPE_TOP = 0.3f
        const val CAPE_SHARP = 2f

        /** Where a far village's lights are on the mountain's foot, in its half-widths right of its top. */
        val FAR_LIGHTS = listOf(0.45f, 0.6f, 0.75f)

        /** The clouds: rows, gap above the far land, one per this many columns, length, tapered ends and drift. */
        const val CLOUD_ROWS = 10
        const val CLOUD_GAP = 3
        const val CLOUD_SPACE = 30
        const val CLOUD_LENGTH = 12
        const val CLOUD_TAPER = 2
        const val CLOUD_DRIFT = 16
        const val CLOUD_HAZE = 0.6f

        const val RIPPLE_ROWS = 3
        const val FAR_RIPPLE_GAP = 18f
        const val NEAR_RIPPLE_GAP = 8f
        const val MAX_RIPPLE = 6
        const val RIPPLE_LIGHT = 0.6f

        /** How far towards the shore (0 to 1) the ripples have a shade under them. */
        const val TROUGH_FROM = 0.45f

        /** The palms' crowns' rows above the top of the trunk, and below which sea the small crown is enough. */
        const val BIG_CROWN_TOP = 7
        const val YOUNG_CROWN_TOP = 5
        const val SMALL_CROWN_TOP = 3
        const val BIG_CROWN_SEA = 40
        const val RING = 3
        const val TALL_TRUNK = 42
        const val TALL_SHARE = 0.44f
        const val TALL_LEAN = 9
        const val TALL_PALM_FOOT = 6

        /** A palm leans at most a pixel for this many of its trunk. */
        const val LEAN_SHARE = 4

        /** The short palm is this many [SHARES] of the tall one. */
        const val SHORT_SHARE = 3
        const val SHARES = 5
        const val SHORT_LEAN = 4
        const val SHORT_PALM_BEFORE = 2

        const val MIN_PLANK = 5
        const val PLANK_SHARE = 3
        const val JETTY_SHARE = 0.26f
        const val MAX_JETTY = 44
        const val POST_GAP = 9
        const val STILT_GAP = 8
        const val LANTERN_POST = 5

        /** How far along the planks a lantern lights them at night. */
        const val LANTERN_REACH = 2
        const val ROPE_SAG = 3
        const val SIGN_DOWN = 11
        const val PENNANT_AT = 14
        const val CARGO_AFTER = 3
        const val BOAT_DOWN = 8

        const val SHIP_AT = 0.6f

        /** How far the ship's waterline lies below the horizon: out in the bay, not on the horizon. */
        const val SHIP_WATERLINE = 15

        /** The ship's flag's column, and its rows that sway as it rolls. */
        const val FLAG_X = 16
        const val SWAY_ROWS = 3
        const val SWAY_STEPS = 20
        const val SHADE_ROWS = 3
        const val SHADE_START = 4
        const val SHADE_DASH = 4

        /** The sea's band the ship's reflection has: a few darker than the water around it. */
        const val SHADE_BAND = 3

        /** The moon's column on the sky (see the moving sky), so its light lies on the water below it. */
        const val PATH_AT = 0.84f

        /** How far down the sea the warm glint of dusk reaches, and the sun's glitter by day. */
        const val DUSK_REACH = 0.45f
        const val DAY_REACH = 0.7f

        /** The sun's glitter: a touch of the sky's haze, and one dash in this many gone in each look. */
        const val SUN_HAZE = 0.2f
        const val DAY_FLICKER = 4
        const val PATH_WIDTH = 24

        /** The glitter at the shore is no wider than the width divided by this. */
        const val PATH_SHARE = 4
        const val PATH_LOOKS = 3
        const val PATH_STEPS = 6
        const val MAX_GLITTER = 3
        const val PERCENT = 100

        /** One dash in this many is gone in each look of the glitter. */
        const val GLITTER_FLICKER = 6

        /** How much of the glitter is gone at the shore, in percent. */
        const val PATH_FADE = 70f
        const val LAMP_LIGHT_WIDTH = 5
        const val LAMP_LIGHT_ROWS = 4
        const val LAMP_STEPS = 5
        const val FOAM_STEPS = 9

        /** Foam reaches out up to a pixel less than this from the beach: none at all in some rows. */
        const val FOAM_REACH = 3
        const val BOB_STEPS = 12
        const val FLAG_STEPS = 4
        const val FLICKER = 5
        const val FLICKER_STEPS = 6
        const val GULL_PERIOD = 400L
        const val GULL_MARGIN = 20
        const val GULL_HEIGHT = 16
        const val GULL_SPREAD = 8

        /** The layers the moving pictures lie on: the sea (the ripples, the ship, the light on it) and the front. */
        const val SEA = 1
        const val CLOUDS = 2
        const val FRONT = 3

        /** The surprise the monkey is (#332). */
        const val MONKEY = 0

        /**
         * The three-headed monkey: once in so many steps, at a time of its own; it comes up a row every so many
         * steps, then its heads turn every so many steps, and it ducks a row a step; how far downhill of its bush's
         * middle it is and how far over the bush its shoulders come, so neither the hill nor a palm hides its heads.
         */
        const val MONKEY_PERIOD = 2_400L
        const val MONKEY_RISE_STEPS = 2L
        const val MONKEY_GLANCE_STEPS = 10L
        const val MONKEY_DOWNHILL = 1
        const val MONKEY_LIFT = 2
        val MONKEY_GLANCES = listOf(0, 1, 2, 1, 3, 0)

        /** Its heads: looking left, ahead, right; a tuft of fur on top, a pale face with the eyes, the muzzle. */
        val MONKEY_HEADS =
            mapOf(
                'L' to listOf(".FfF.", "fffff", "edeff", "dddff", ".dfF."),
                'F' to listOf(".FfF.", "fffff", "fedef", "fdddf", ".fdf."),
                'R' to listOf(".FfF.", "fffff", "ffede", "ffddd", ".Ffd."),
            )
        const val MONKEY_HEAD_ROWS = 5

        /** Which way each of its heads looks, in each look: never two the same way. */
        val MONKEY_TURNS = listOf("LFR", "RFL", "FLR", "LRF")

        /** Its shoulders, its hands on the bush, and its scruffy body, mostly behind the bush. */
        val MONKEY_BODY =
            listOf(
                ".FfFfFFfFfFFfFfF.",
                "dFFfFFFFFFFFFfFFd",
                "..FFFFFFFFFFFFF..",
                "...FFFFFFFFFFF...",
            )

        /** The skiff: how often it comes, a pixel every how many steps, how long a stroke of its oars lasts. */
        const val SKIFF_PERIOD = 1_600L
        const val SKIFF_MARGIN = 10
        const val SKIFF_SLOW = 4
        const val SKIFF_REST = 400L
        const val SKIFF_STROKE = 8

        /** The skiff leaning forward and pulling back; its lantern's light on the water under its stern. */
        val SKIFF_LOOKS =
            listOf(
                listOf("y.........", "p......r..", "p.....rr..", "pkkkkkkkkk", ".hhhhhhhh.", "g........."),
                listOf("y.........", "p.....r...", "p.....rr..", "pkkkkkkkkk", ".hhhhhhhhf", "gg........"),
            )

        /** The flock: how far behind the lead each gull flies, and how much lower. */
        val FLOCK = listOf(0 to 0, 7 to 3, 13 to -1)
    }
}

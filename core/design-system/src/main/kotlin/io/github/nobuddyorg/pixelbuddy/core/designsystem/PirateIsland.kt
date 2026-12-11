package io.github.nobuddyorg.pixelbuddy.core.designsystem

import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The pirate island (#304), as the bays of classic point-and-click adventures have them: the sea up to the horizon
 * with far islands, a ship at anchor, and in front a sandy island with palms, a tavern on stilts and a jetty with
 * lanterns. Calm, the water glints, the lanterns flicker and the ship rocks; lively, gulls cross, the flag waves and
 * the waves drift, the near ones faster. Our own drawing: no game's characters, places or art.
 */
internal class PirateIsland(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    private val width = area.width
    private val height = area.height

    /** The first row of the sea. */
    val horizon: Int = height - max(MIN_SEA, (height * SEA_SHARE).roundToInt())
    private val sea = height - horizon

    /** The island reaches in from the left edge, highest there. */
    private val islandWidth = min((width * ISLAND_SHARE).roundToInt(), MAX_ISLAND)
    private val peak = min(MAX_PEAK, max(2, sea * 2 / 5))

    private val shine = tones.scenery(0xFF9CC4E4, FAR)
    private val seaTop = tones.scenery(0xFF1E5482, MIDDLE)
    private val seaDeep = tones.scenery(0xFF0A1E38)
    private val wave = tones.scenery(0xFF5C94C4, MIDDLE)
    private val farLand = tones.scenery(0xFF3E6448, FAR)
    private val farLandShade = tones.scenery(0xFF2A4634, FAR)
    private val sand = tones.scenery(0xFFD2AE72)
    private val sandDark = tones.scenery(0xFF7C5E38)
    private val leaf = tones.scenery(0xFF48924E)
    private val leafDark = tones.scenery(0xFF2A6232)
    private val trunk = tones.scenery(0xFF8A6040)
    private val trunkDark = tones.scenery(0xFF553A24)
    private val wood = tones.scenery(0xFF74502E)
    private val woodDark = tones.scenery(0xFF43291A)
    private val thatch = tones.scenery(0xFFB08A48)
    private val thatchDark = tones.scenery(0xFF76592E)
    private val window = tones.lamp(0xFFFFB24C, 0xFF2C1E14)
    private val hull = tones.scenery(0xFF6A4026, MIDDLE)
    private val hullDark = tones.scenery(0xFF3E2416, MIDDLE)
    private val sail = tones.scenery(0xFFEEE2C6, MIDDLE)
    private val sailShade = tones.scenery(0xFFB8A988, MIDDLE)
    private val mast = tones.scenery(0xFF3C2618, MIDDLE)
    private val flag = tones.scenery(0xFF1E1E28, MIDDLE)
    private val flagMark = tones.scenery(0xFFE4E4E4, MIDDLE)
    private val porthole = tones.lamp(0xFFFFB24C, 0xFF3E2416)
    private val gull = tones.scenery(0xFFF4F4F8)
    private val gullShade = tones.scenery(0xFFA4A4B2)
    private val glint = tones.scenery(0xFFE2F0FF, MIDDLE)

    private val palm =
        picture(
            mapOf('L' to leaf, 'l' to leafDark, 't' to trunk, 'T' to trunkDark),
            ".....Ll...lL....",
            "...LLLLl.lLLLL..",
            "..LLl.LLLLL.lLL.",
            ".Ll..LLLLLLL..lL",
            ".l..Ll.tT.lL...l",
            "...Ll..tT..lL...",
            "...l...tT...l...",
            "........tT......",
            "........tT......",
            ".........tT.....",
            ".........tT.....",
            ".........tT.....",
            "..........tT....",
            "..........tT....",
            "..........tT....",
            "..........tT....",
            "...........tT...",
            "...........tT...",
            "...........tT...",
            "...........tT...",
            "...........tT...",
            "...........tT...",
        )

    private val tavern =
        picture(
            mapOf('r' to thatch, 'R' to thatchDark, 'w' to wood, 'W' to woodDark, 'y' to window, 'o' to window),
            "......RrrrrrrrrrrR......",
            "....RrrrrrrrrrrrrrrR....",
            "..RrrrrrrrrrrrrrrrrrrR..",
            "RRRRRRRRRRRRRRRRRRRRRRRR",
            "..wwwwwwwwwwwwwwwwwwww..",
            "..wWyyWwwwwwwwwwwWyyWw..",
            "..wWyyWwwwWWWWwwwWyyWw..",
            "..wwwwwwwwWooWwwwwwwww..",
            "..WWWWWWWWWooWWWWWWWWW..",
            "..wwwwwwwwWooWwwwwwwww..",
            "..wwwwwwwwWooWwwwwwwww..",
            "..WWWWWWWWWWWWWWWWWWWW..",
            "..W..................W..",
            "..W..................W..",
        )

    private fun ship(flagUp: Boolean): Picture =
        picture(
            mapOf(
                's' to sail,
                'S' to sailShade,
                'm' to mast,
                'f' to flag,
                'F' to flagMark,
                'h' to hull,
                'H' to hullDark,
                'o' to porthole,
            ),
            if (flagUp) ".........fFf.........." else ".........ff...........",
            if (flagUp) ".........m............" else ".........mFf..........",
            "...ss....m.......ss...",
            "..sSss..sss.....sSss..",
            "..sSss.sSsss....sSss..",
            "..sSss.sSsss....sSss..",
            "...m...sSsss.....m....",
            "..sss..sSsss....sss...",
            "..sSs...m.......sSs...",
            "...m....m........m....",
            "hh.m....m........m..hh",
            "hhhhhhhhhhhhhhhhhhhhhh",
            ".hHoHhHoHhHoHhHoHhHhh.",
            "..hhhhhhhhhhhhhhhhhh..",
            "...hhhhhhhhhhhhhhhh...",
        )

    private val shipStill = ship(flagUp = true)
    private val shipWaving = ship(flagUp = false)

    private fun lantern(
        core: Int,
        glow: Int,
    ): Picture = picture(mapOf('p' to woodDark, 'g' to glow, 'G' to core), ".p.", "gGg", "GGG", "gGg", ".p.")

    private val lanternBright = lantern(tones.lamp(0xFFFFE08A, 0xFF4A4A40), tones.lamp(0xFFE89A40, 0xFF34342C))
    private val lanternDim = lantern(tones.lamp(0xFFE89A40, 0xFF4A4A40), tones.lamp(0xFFB0602A, 0xFF34342C))
    private val gullUp = picture(mapOf('g' to gull, 'G' to gullShade), "G...G", ".ggg.")
    private val gullDown = picture(mapOf('g' to gull, 'G' to gullShade), ".ggg.", "G...G")
    private val glintSmall = picture(mapOf('w' to glint), "w")
    private val glintWide = picture(mapOf('w' to glint), "ww")

    /** The island's height above the bottom at column [x]: highest at the left edge, down to the sea. */
    private fun islandHeight(x: Int): Int {
        if (x >= islandWidth) return 0
        val t = x.toFloat() / islandWidth
        return (peak * (1 - t * t)).roundToInt() + 1
    }

    /** The first sand row at column [x]. */
    private fun surface(x: Int): Int = height - islandHeight(x)

    /** The jetty's planks and where its lanterns stand. */
    private val plank = height - max(MIN_PLANK, sea / PLANK_SHARE)
    private val jettyStart = max(0, islandWidth - JETTY_OVERLAP)
    private val jettyEnd = min(width - 2, jettyStart + (width * JETTY_SHARE).roundToInt())
    private val posts = (jettyStart + POST_GAP until jettyEnd step POST_GAP).toList() + jettyEnd - 1
    private val lanterns = listOfNotNull(posts.firstOrNull(), posts.last().takeIf { posts.size > 1 })

    /** Where the foreground's picture starts: high enough for the palms on the island. */
    private val foregroundTop = min(horizon, height - peak - 1 - palm.height - 1)

    override val layers: List<BackdropLayer> =
        listOf(
            BackdropLayer(horizon - FAR_HEIGHT, farIslands()),
            BackdropLayer(horizon, seaPicture()),
            BackdropLayer(horizon, waves(0 until sea / 2), drift = FAR_DRIFT),
            BackdropLayer(horizon, waves(sea / 2 until sea), drift = NEAR_DRIFT),
            BackdropLayer(foregroundTop, foreground()),
        )

    private fun farIslands(): Picture {
        val out = Picture(width, FAR_HEIGHT)

        fun hump(
            center: Float,
            half: Float,
            top: Int,
        ) {
            for (x in (center - half).toInt()..(center + half).toInt()) {
                val d = (x - center) / half
                val rise = (top * (1 - d * d) + if (x % 5 == 0) 1 else 0).roundToInt()
                if (rise > 0) out.gradient(x, FAR_HEIGHT - rise, FAR_HEIGHT, farLand, farLandShade, false)
            }
        }
        hump(width * FIRST_ISLAND, width * FIRST_ISLAND_HALF, FAR_HEIGHT / 2)
        hump(width * SECOND_ISLAND, width * SECOND_ISLAND_HALF, FAR_HEIGHT - 2)
        return out
    }

    /** The sea, darker towards the shore, with the sky's light on it along the horizon. */
    private fun seaPicture(): Picture =
        Picture(width, sea).also { out ->
            for (x in 0 until width) {
                out.gradient(x, 0, sea, seaTop, seaDeep, tones.dithering)
                out[x, 0] = shine
                if (x % 2 == 0) out[x, 1] = shine
            }
        }

    /** Short wave crests in every third of the [rows], more and longer nearer the shore. */
    private fun waves(rows: IntRange): Picture {
        val out = Picture(width, sea)
        for (row in rows) {
            if (row < 2 || row % WAVE_ROWS != 2) continue
            val near = row * 2 > sea
            var x = 0
            while (x < width) {
                if (hash(if (near) NEAR_WAVES else FAR_WAVES, x.toLong(), row.toLong()) == 0) {
                    val length = 1 + hash(if (near) 4 else 2, x.toLong(), row.toLong(), 1)
                    repeat(length) { out[x + it, row] = wave }
                    x += length + 1
                } else {
                    x++
                }
            }
        }
        return out
    }

    private fun foreground(): Picture {
        val out = Picture(width, height - foregroundTop)
        val top = foregroundTop
        // The jetty first: it runs from the island's slope.
        for (x in jettyStart until jettyEnd) {
            out[x, plank - top] = wood
            out[x, plank + 1 - top] = woodDark
        }
        posts.forEach { x ->
            for (y in plank + 2 until height) {
                out[x, y - top] = woodDark
            }
        }
        for (x in 0 until islandWidth) {
            val first = surface(x)
            out.gradient(x, first - top, height - top, sand, sandDark, tones.dithering)
            out[x, first - top] = sand
        }
        val tavernX = (islandWidth * TAVERN_AT).roundToInt()
        out.draw(tavern, tavernX, surface(tavernX + tavern.width / 2) - tavern.height + 1 - top)
        val farPalm = (islandWidth * PALM_AT).roundToInt()
        out.draw(palm, farPalm, surface(farPalm + PALM_FOOT) - palm.height + 1 - top)
        // A second one at the edge, the other way round, its foot just inside.
        val nearFoot = palm.width - 1 - PALM_FOOT
        out.draw(palm.mirrored(), EDGE_PALM - nearFoot, surface(EDGE_PALM) - palm.height + 1 - top)
        return out
    }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
    ): List<PlacedPicture> =
        buildList {
            val calm = motion != BackdropMotion.Still
            val lively = motion == BackdropMotion.Lively
            val rocking = if (calm && step / ROCK_STEPS % 2 == 1L) 1 else 0
            val ship = if (lively && step / FLAG_STEPS % 2 == 1L) shipWaving else shipStill
            add(PlacedPicture(ship, (width * SHIP_AT).roundToInt(), horizon - SHIP_DRAFT + rocking, WAVES_LAYER))
            if (calm) {
                repeat(max(MIN_GLINTS, width / GLINT_SPACE)) { i ->
                    if (hash(GLINT_CHANCE, i.toLong(), step / GLINT_STEPS) != 0) return@repeat
                    val x = hash(width, i.toLong(), 1)
                    val y = horizon + 2 + hash(max(1, sea - 3), i.toLong(), 2)
                    add(PlacedPicture(if (lively) glintWide else glintSmall, x, y, WAVES_LAYER))
                }
            }
            lanterns.forEachIndexed { i, x ->
                val dim = calm && hash(FLICKER, i.toLong(), step / FLICKER_STEPS) == 0
                add(PlacedPicture(if (dim) lanternDim else lanternBright, x - 1, plank - lanternBright.height, FRONT))
            }
            if (lively) gulls(step)
        }

    /** Now and then a flock of three gulls crosses, from either side. */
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

    private companion object {
        const val SEA_SHARE = 0.3f
        const val MIN_SEA = 12
        const val ISLAND_SHARE = 0.5f
        const val MAX_ISLAND = 170
        const val MAX_PEAK = 30
        const val FAR_HEIGHT = 12
        const val FIRST_ISLAND = 0.22f
        const val FIRST_ISLAND_HALF = 0.14f
        const val SECOND_ISLAND = 0.86f
        const val SECOND_ISLAND_HALF = 0.2f
        const val WAVE_ROWS = 4
        const val FAR_WAVES = 19
        const val NEAR_WAVES = 11
        const val FAR_DRIFT = 12
        const val NEAR_DRIFT = 5
        const val MIN_PLANK = 5
        const val PLANK_SHARE = 4
        const val JETTY_OVERLAP = 8
        const val JETTY_SHARE = 0.22f
        const val POST_GAP = 9
        const val TAVERN_AT = 0.1f
        const val PALM_AT = 0.48f

        /** The column of the palm's trunk at its foot. */
        const val PALM_FOOT = 11
        const val EDGE_PALM = 3
        const val SHIP_AT = 0.56f

        /** How deep the hull lies in the water, from its flag down. */
        const val SHIP_DRAFT = 12
        const val ROCK_STEPS = 16
        const val FLAG_STEPS = 4
        const val MIN_GLINTS = 3
        const val GLINT_SPACE = 14
        const val GLINT_CHANCE = 3
        const val GLINT_STEPS = 3
        const val FLICKER = 4
        const val FLICKER_STEPS = 2
        const val GULL_PERIOD = 400L
        const val GULL_MARGIN = 20
        const val GULL_HEIGHT = 34
        const val GULL_SPREAD = 24

        /** The layers the moving pictures lie on: the waves (the ship and the glints) and the foreground. */
        const val WAVES_LAYER = 3
        const val FRONT = 4

        /** The flock: how far behind the lead each gull flies, and how much lower. */
        val FLOCK = listOf(0 to 0, 7 to 3, 13 to -1)
    }
}

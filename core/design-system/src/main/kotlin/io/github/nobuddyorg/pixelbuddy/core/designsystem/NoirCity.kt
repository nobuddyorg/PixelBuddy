package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The noir city (#306), as the rainy rooftops of classic detective adventures have them: a far skyline of towers with
 * tiny lit windows, a row of buildings across the street with water tanks, chimneys and antennas on their roofs and a
 * neon HOTEL sign on the hotel, a street lamp on the wet sidewalk, and in front, on the right, a brick office building
 * with a water tank and an antenna on its roof, a fire escape down its face and a top-floor office window whose
 * venetian blinds stripe its warm light, someone's shadow on them; our own roof's plain parapet runs along the bottom.
 * The office, the hotel and the lamp stand on the right, so the left, behind home's app names, is only far towers and
 * plain fronts. Calm, a thin rain falls and the street lamp flickers now and then; lively, lightning flashes far off
 * over the skyline, smoke curls from a chimney across the street and now and then a car's headlights sweep along the
 * street. The skyline stands still. Rarely, not on small screens, a surprise (#332): a flying car glides in between the
 * towers with its headlights on and back out, or a skeleton in a fedora and a trench coat strolls in along the
 * sidewalk, tips its hat and strolls back; both keep to the right, away from home's app names. Our own drawing: no
 * game's or film's characters, places, cars or art.
 */
internal class NoirCity(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    /** Its landmark for the world picker's cards (#337): the hotel's sign and the office window. */
    override val focus: BackdropFocus = BackdropFocus(0.48f, 0.63f, 0.98f, 0.82f)

    private val width = area.width
    private val height = area.height

    /** The smallest previews get a few shapes only; the settings' larger ones a simpler office and no fire escape. */
    private val tiny = width < TINY_WIDTH || height < TINY_HEIGHT
    private val small = !tiny && (width < SMALL_WIDTH || height < SMALL_HEIGHT)

    // ---- Rows ----

    /** The first row of our own roof's parapet: the plain wall below it keeps the bottom quiet for the app list. */
    private val parapet: Int = height - max(MIN_QUIET, (height * QUIET_SHARE).roundToInt())
    private val road = (height * ROAD_SHARE).roundToInt().coerceIn(MIN_ROAD, ROAD)

    /** The sidewalk's first row: the buildings across the street stand on it. */
    private val street: Int = parapet - road - SIDEWALK
    private val farRise = min(FAR_RISE, (height * FAR_SHARE).roundToInt())
    private val midRise = min(MID_RISE, (height * MID_SHARE).roundToInt())
    private val officeRoof = street - min(OFFICE_RISE, (height * OFFICE_SHARE).roundToInt())

    // ---- Colours ----

    private val outline = tones.scenery(0xFF15131C)
    private val farTower = tones.scenery(0xFF484C6C, FAR)
    private val farTowerBack = tones.scenery(0xFF5A5C7C, FAR_BACK)
    private val farWindow = tones.lamp(0xFF9C7A48, 0xFF484C6C)
    private val cloud = tones.scenery(0xFF74748C, FAR)
    private val cloudLit = tones.scenery(0xFF9090A8, FAR)
    private val farFlash = tones.lamp(0xFF5E5C8C, 0xFF7A7CA0)
    private val boltLight = tones.lamp(0xFFC8DCFF, 0xFFB0B0D0)
    private val wall = tones.scenery(0xFF3A3E56, MIDDLE)
    private val wallOther = tones.scenery(0xFF443C52, MIDDLE)
    private val wallLit = tones.scenery(0xFF54586E, MIDDLE)
    private val wallShade = tones.scenery(0xFF282A3C, MIDDLE)
    private val hotelWall = tones.scenery(0xFF4A3448, MIDDLE)
    private val awning = tones.scenery(0xFF6E2A3C, MIDDLE)
    private val awningLit = tones.scenery(0xFF9A4A58, MIDDLE)
    private val cornice = tones.scenery(0xFF666A82, MIDDLE)
    private val pane = tones.scenery(0xFF1E2034, MIDDLE)
    private val paneLit = tones.lamp(0xFFC89048, 0xFF1E2034)
    private val paneWarm = tones.lamp(0xFFA86838, 0xFF1E2034)
    private val midIron = tones.scenery(0xFF1E1D28, MIDDLE)
    private val midTank = tones.scenery(0xFF4E4036, MIDDLE)
    private val midTankLit = tones.scenery(0xFF6A5644, MIDDLE)
    private val board = tones.scenery(0xFF1A1822, MIDDLE)
    private val neon = tones.lamp(0xFFFF4A8C, 0xFF5A5462)
    private val neonGlow = tones.lamp(0xFF7A2850, 0xFF2C2A36)
    private val sidewalk = tones.scenery(0xFF46444F)
    private val curb = tones.scenery(0xFF686672)
    private val asphalt = tones.scenery(0xFF22212B)
    private val asphaltSheen = tones.scenery(0xFF2E2D39)
    private val lane = tones.scenery(0xFF5C5A64)
    private val pool = tones.lamp(0xFF7C6C52, 0xFF46444F)
    private val glint = tones.lamp(0xFF8A7252, 0xFF2E2D39)
    private val neonGlint = tones.lamp(0xFF7A2C4C, 0xFF2E2D39)
    private val brick = tones.scenery(0xFF4A322F)
    private val brickLit = tones.scenery(0xFF5E423C)
    private val brickShade = tones.scenery(0xFF2E201E)
    private val midBrick = tones.scenery(0xFF56382F, MIDDLE)
    private val midBrickLit = tones.scenery(0xFF6A4A3E, MIDDLE)
    private val midBrickShade = tones.scenery(0xFF34241F, MIDDLE)
    private val stone = tones.scenery(0xFF6A6672)
    private val stoneLit = tones.scenery(0xFF8C8894)
    private val stoneShade = tones.scenery(0xFF45424E)
    private val glass = tones.scenery(0xFF1C1E2E)
    private val slat = tones.lamp(0xFFFFC870, 0xFF5A5866)
    private val slatEdge = tones.lamp(0xFFD08A40, 0xFF4A4856)
    private val slatGap = tones.lamp(0xFF7A4422, 0xFF2A2834)
    private val shade = tones.lamp(0xFF3C2216, 0xFF2A2834)
    private val iron = tones.scenery(0xFF201E28)
    private val ironLit = tones.scenery(0xFF4C4A58)
    private val wood = tones.scenery(0xFF5C4838)
    private val woodLit = tones.scenery(0xFF7A6248)
    private val tar = tones.scenery(0xFF3A3642)
    private val tarLit = tones.scenery(0xFF56505E)
    private val parapetWall = tones.scenery(0xFF34323E, PARAPET_HAZE)
    private val lampLight = tones.lamp(0xFFFFE8B0, 0xFF4C4A58)
    private val lampLow = tones.lamp(0xFF7A6040, 0xFF3A3846)
    private val lampCore = tones.lamp(0xFFFFF6E0, 0xFF4C4A58)
    private val carBody = tones.lamp(0xFF282A3A, 0xFF1E2030)
    private val carRim = tones.lamp(0xFF5E6480, 0xFF4E5470)
    private val carGlass = tones.lamp(0xFF3A4058, 0xFF34384C)
    private val headlight = tones.lamp(0xFFFFF0C0, 0xFF4E5470)
    private val tailLight = tones.lamp(0xFFE02828, 0xFF3A2026)
    private val beam = tones.lamp(0xFF6E6656, 0xFF22212B)
    private val beamFar = tones.lamp(0xFF4A4640, 0xFF22212B)
    private val rain = tones.lamp(0xFF5E6888, 0xFF9AA6C8)
    private val rainLit = tones.lamp(0xFFE0D0A8, 0xFF9AA6C8)
    private val smoke = tones.lamp(0xFF76727E, 0xFFC4C0CC)
    private val smokeShade = tones.lamp(0xFF5A5664, 0xFF9C98A8)

    // ---- Pictures, made once ----

    /** The hotel's sign on its roof: HOTEL in pink neon tubes on a dark board, on a frame of struts. */
    private val sign: Picture =
        run {
            val letters = listOf(LETTER_H, LETTER_O, LETTER_T, LETTER_E, LETTER_L)
            val boardWidth = letters.size * (LETTER_WIDTH + 1) + 3
            val boardHeight = LETTER_HEIGHT + 4
            val out = Picture(boardWidth, boardHeight + STRUTS)
            for (x in 0 until boardWidth) {
                for (y in 0 until boardHeight) {
                    val edge = x == 0 || y == 0 || x == boardWidth - 1 || y == boardHeight - 1
                    out[x, y] = if (edge) midIron else board
                }
            }
            // A thin glowing tube round the board, inside its frame.
            if (tones.night) {
                for (x in 1 until boardWidth - 1) {
                    out[x, 1] = neonGlow
                    out[x, boardHeight - 2] = neonGlow
                }
            }
            letters.forEachIndexed { n, rows ->
                rows.forEachIndexed { y, row ->
                    row.forEachIndexed { x, c -> if (c == 'x') out[2 + n * (LETTER_WIDTH + 1) + x, 2 + y] = neon }
                }
            }
            // The struts: legs at the ends and the middle, braced crosswise.
            val legs = listOf(2, boardWidth / 2, boardWidth - 3)
            for (y in boardHeight until boardHeight + STRUTS) legs.forEach { out[it, y] = midIron }
            legs.zipWithNext().forEach { (a, b) ->
                for (k in 1 until STRUTS) {
                    out[a + k, boardHeight + k] = midIron
                    out[b - k, boardHeight + k] = midIron
                }
            }
            out
        }

    /** A water tank on a roof across the street. */
    private val smallTank =
        picture(
            mapOf('k' to midIron, 'R' to midTankLit, 'r' to midTank),
            "..k..",
            ".kRk.",
            "kRrrk",
            "kRrrk",
            "kkkkk",
            "kRrrk",
            "kkkkk",
            ".k.k.",
            ".k.k.",
        )

    /** The big water tank on the office's roof: wooden staves in iron hoops under a pointed roof, on a braced stand. */
    private val tank =
        picture(
            mapOf('k' to iron, 'R' to tarLit, 'r' to tar, 'W' to woodLit, 'w' to wood),
            ".....k.....",
            "....kRk....",
            "...kRRrk...",
            "..kRRrrrk..",
            ".kRRrrrrrk.",
            ".kWWwwwwwk.",
            ".kkkkkkkkk.",
            ".kWwwwwwwk.",
            ".kWwwwwwwk.",
            ".kkkkkkkkk.",
            ".kWwwwwwwk.",
            ".kkkkkkkkk.",
            "kkkkkkkkkkk",
            ".kk.....kk.",
            ".k.k...k.k.",
            ".k..k.k..k.",
            ".k...k...k.",
        )

    /** The office's water tank on a small screen. */
    private val smallTankNear =
        picture(
            mapOf('k' to iron, 'R' to tarLit, 'r' to tar, 'W' to woodLit, 'w' to wood),
            "..k..",
            ".kRk.",
            "kRrrk",
            "kWwwk",
            "kkkkk",
            "kWwwk",
            "kkkkk",
            ".k.k.",
        )

    /**
     * The office's window: venetian blinds down over it, their slats striping the warm light inside, brighter in the
     * middle; at night someone's shadow, head and shoulders, lies across them.
     */
    private val blinds: Picture =
        Picture(WINDOW_WIDTH, WINDOW_HEIGHT).also { out ->
            for (x in 0 until WINDOW_WIDTH) {
                for (y in 0 until WINDOW_HEIGHT) {
                    val frame = x == 0 || y == 0 || x == WINDOW_WIDTH - 1 || y == WINDOW_HEIGHT - 1
                    val middle = x in WINDOW_WIDTH / 4 until WINDOW_WIDTH - WINDOW_WIDTH / 4
                    out[x, y] =
                        when {
                            frame -> outline
                            y == 1 || y == WINDOW_HEIGHT - 2 -> iron
                            y % 2 == 1 -> slatGap
                            middle -> slat
                            else -> slatEdge
                        }
                }
            }
            if (tones.night) {
                FIGURE.forEachIndexed { dy, row ->
                    row.forEachIndexed { dx, c ->
                        if (c == 's') out[FIGURE_X + dx, WINDOW_HEIGHT - 2 - FIGURE.size + dy] = shade
                    }
                }
            }
        }

    /** The office's window on a small screen: a few lit slats. */
    private val smallWindow: Picture =
        Picture(SMALL_WINDOW_WIDTH, SMALL_WINDOW_HEIGHT).also { out ->
            for (x in 0 until SMALL_WINDOW_WIDTH) {
                for (y in 0 until SMALL_WINDOW_HEIGHT) {
                    val frame = x == 0 || y == 0 || x == SMALL_WINDOW_WIDTH - 1 || y == SMALL_WINDOW_HEIGHT - 1
                    out[x, y] =
                        when {
                            frame -> outline
                            y % 2 == 0 -> slatGap
                            x in 2 until SMALL_WINDOW_WIDTH - 2 -> slat
                            else -> slatEdge
                        }
                }
            }
        }

    /** The office's window on the smallest screens: two lit slats. */
    private val tinyWindow =
        picture(mapOf('o' to outline, 'y' to slat, 'g' to slatGap), "ooooo", "oyyyo", "ogggo", "oyyyo", "ooooo")

    // ---- Where things are ----

    private val officeWidth =
        when {
            tiny -> TINY_OFFICE
            small -> SMALL_OFFICE
            else -> OFFICE_WIDTH
        }

    /**
     * The office's left column: it stands at the right edge, away from home's app names. It is drawn from the left
     * edge and turned round, so [flip] is where a column of the office as drawn lies.
     */
    private val officeX = width - officeWidth

    private fun flip(
        x: Int,
        wide: Int = 1,
    ): Int = width - x - wide

    /** The street lamps' posts: one before the office, and on a wide screen more along the sidewalk. */
    private val lampXs: List<Int> =
        if (tiny) {
            emptyList()
        } else {
            val first = officeX - if (small) SMALL_LAMP_AFTER else LAMP_AFTER
            (first downTo LAMP_MARGIN step LAMP_GAP).toList()
        }
    private val lampTop = street - if (small) SMALL_LAMP else LAMP

    /** The hotel's left column, width and top row, if there is room for it and its sign, all in the lower half. */
    private val hotelWidth = sign.width + 3
    private val hotelTop = max(street - midRise - HOTEL_TALLER, height / 2 + 1 + sign.height)
    private val hotelX: Int? =
        if (tiny || officeX < hotelWidth + 2 || street - hotelTop < MIN_HOTEL) {
            null
        } else {
            val middle = (officeX * HOTEL_AT).roundToInt()
            (middle - hotelWidth / 2).coerceIn(1, officeX - hotelWidth - 1)
        }

    /** A building across the street: its columns, top row, wall colour and whether it is the hotel. */
    private class Building(
        val x: Int,
        val width: Int,
        val top: Int,
        val wall: Int,
        val hotel: Boolean,
    )

    private val buildings: List<Building> = buildings()

    /**
     * The building across the street whose brick chimney smokes: the one nearest [STACK_AT] of the way across that is
     * not the hotel, is wide enough and stands all in sight; none on the smallest screens.
     */
    private val stackBuilding: Int? =
        if (tiny) {
            null
        } else {
            buildings.indices
                .filter { b ->
                    val it = buildings[b]
                    !it.hotel && it.width >= STACK_WIDTH + 4 && it.x >= 1 && it.x + it.width <= officeX
                }.minByOrNull { abs(buildings[it].x + buildings[it].width / 2 - width * STACK_AT) }
        }
    private val stackWidth = if (small) SMALL_STACK_WIDTH else STACK_WIDTH

    /** The chimney's left column, and the row its smoke comes out at: over its pots. */
    private val stackX: Int = stackBuilding?.let { buildings[it].x + buildings[it].width - stackWidth - 2 } ?: 0
    private val stackTop: Int = stackBuilding?.let { buildings[it].top - if (small) SMALL_STACK else STACK } ?: 0
    private val smokeFrom = stackTop - if (small) 0 else POT

    /** What stands on each building's roof, never the same on two side by side: 0 to [ROOF_KINDS] - 1. */
    private val roofKinds: IntArray =
        IntArray(buildings.size).also { kinds ->
            for (i in kinds.indices) {
                val kind = hash(ROOF_KINDS, i.toLong(), 15)
                kinds[i] = if (i > 0 && kind == kinds[i - 1]) (kind + 1) % ROOF_KINDS else kind
            }
        }

    /** How a building's windows sit: [width] × [height], one every [bay] columns and every [floor] rows. */
    private enum class WindowStyle(
        val width: Int,
        val height: Int,
        val bay: Int,
        val floor: Int,
    ) {
        Square(2, 2, 4, 5),
        Narrow(1, 2, 3, 4),
        Bands(3, 1, 4, 3),
    }

    // ---- The layers ----

    /** The far skyline's first row. */
    private val farY: Int
    override val layers: List<BackdropLayer>

    /** The far skyline as the lightning lights it: its towers' shape in one pale colour. */
    private val flashed: Picture

    init {
        val clouds = cloudBank()
        val (farTop, far) = farSkyline(clouds).cropped()
        // The flash lights the clouds behind the towers, so the towers stand dark against it.
        flashed =
            Picture(
                width,
                far.height,
                IntArray(far.pixels.size) { i ->
                    val cloudy = clouds.pixels[farTop * width + i]
                    if (cloudy != 0 && far.pixels[i] == cloudy) farFlash else 0
                },
            )
        val (streetTop, streetPicture) = streetScene().cropped()
        val (frontTop, front) = foreground().mirrored().cropped()
        farY = farTop
        layers =
            listOf(
                BackdropLayer(farTop, far),
                BackdropLayer(streetTop, streetPicture),
                BackdropLayer(frontTop, front),
            )
    }

    // -- The far skyline --

    /**
     * A low bank of rain clouds behind the far skyline: round lumps side by side along it, their tops a little lit.
     * Like the skyline it comes round the width without a seam.
     */
    private fun cloudBank(): Picture {
        val out = Picture(width, height)
        if (tiny) return out
        val middle = street - (farRise * CLOUD_AT).roundToInt()
        val most = max(2, (farRise * CLOUD_LUMP).roundToInt())
        var x = 0
        var i = 0
        while (x < width) {
            val r = most / 2 + hash(most / 2 + 1, i.toLong(), 21)
            val low = middle + hash(max(1, r / 2), i.toLong(), 22)
            for (dx in -2 * r..2 * r) {
                val rise = (sqrt(1f - (dx / (2f * r + 1)).let { it * it }) * r).roundToInt()
                for (y in max(low - rise, height / 2 + 1) until street) out[Math.floorMod(x + dx, width), y] = cloud
            }
            x += 2 * r + hash(r + 1, i.toLong(), 23)
            i++
        }
        for (column in 0 until width) {
            val top = (height / 2 + 1 until street).firstOrNull { out[column, it] != 0 } ?: continue
            out[column, top] = cloudLit
        }
        return out
    }

    /**
     * Towers far away, side by side in two hazy rows, some stepped back near the top, some with a spire or a mast;
     * at night a few of their tiny windows are lit. They come round the width without a seam, so nothing in them
     * is dithered.
     */
    private fun farSkyline(clouds: Picture): Picture {
        val out = Picture(width, height, clouds.pixels.copyOf())

        fun put(
            x: Int,
            y: Int,
            color: Int,
        ) {
            out[Math.floorMod(x, width), y] = color
        }
        // The back row: lower, hazier, a gentle line of roofs to fill the gaps.
        var x = 0
        var i = 0
        while (x < width) {
            val w = BACK_MIN + hash(BACK_SPREAD, i.toLong(), 11)
            val top = street - (farRise * (BACK_LOW + hash(BACK_HIGH, i.toLong(), 12) / PERCENT)).roundToInt()
            for (c in x until x + w) for (y in top until street) put(c, y, farTowerBack)
            x += w
            i++
        }
        // The front row: towers with gaps between them.
        x = hash(TOWER_GAP, 1)
        i = 0
        while (x < width - 2) {
            val w = if (tiny) 3 + hash(3, i.toLong()) else TOWER_MIN + hash(TOWER_SPREAD, i.toLong())
            val tall = (TOWER_LOW + hash(TOWER_HIGH, i.toLong(), 1)) / PERCENT
            val top = street - max(3, (farRise * tall).roundToInt())
            val stepped = w >= STEP_MIN && hash(3, i.toLong(), 2) == 0
            for (c in x until x + w) {
                val inner = c > x && c < x + w - 1
                val crown = if (stepped && !inner) STEP_ROWS else 0
                for (y in top + crown until street) put(c, y, farTower)
            }
            // A spire or a mast on some of the taller ones.
            val middle = x + w / 2
            when {
                tiny -> {}

                tall > SPIRE_FROM && hash(3, i.toLong(), 3) == 0 -> {
                    for (k in 1..SPIRE) put(middle, top - k, farTower)
                    if (w % 2 == 0) put(middle - 1, top - 1, farTower)
                }

                hash(3, i.toLong(), 4) == 0 -> {
                    for (k in 1..MAST) put(middle, top - k, farTower)
                }
            }
            if (tones.night && !tiny) {
                for (row in top + 2 until street step FAR_FLOOR) {
                    for (column in x + 1 until x + w - 1 step 2) {
                        if (hash(PERCENT.toInt(), column.toLong(), row.toLong(), 5) <
                            FAR_LIT
                        ) {
                            put(column, row, farWindow)
                        }
                    }
                }
            }
            x += w + hash(TOWER_GAP, i.toLong(), 6)
            i++
        }
        return out
    }

    // -- Across the street --

    /** The buildings across the street, side by side from the left edge to behind the office, the hotel among them. */
    private fun buildings(): List<Building> {
        val out = mutableListOf<Building>()
        var x = 0
        var i = 0
        while (x < officeX + BEHIND_OFFICE) {
            val hotel = hotelX
            if (hotel != null && x + MID_MIN_WIDTH > hotel && x < hotel + hotelWidth) {
                // The hotel stands a little taller than the rest.
                out.add(Building(hotel, hotelWidth, hotelTop, hotelWall, true))
                x = hotel + hotelWidth + hash(2, i.toLong(), 7)
                i++
                continue
            }
            var w = MID_MIN_WIDTH + hash(MID_SPREAD, i.toLong(), 8)
            if (hotel != null && x < hotel && x + w > hotel) w = hotel - x
            if (tiny) w = min(w, TINY_BUILDING)
            val tall = MID_LOW + hash(MID_HIGH, i.toLong(), 9) / PERCENT
            val top = street - max(2, (midRise * tall).roundToInt())
            if (w >= 3) out.add(Building(x, w, top, if (i % 2 == 0) wall else wallOther, false))
            x += w + if (hash(3, i.toLong(), 10) == 0) 1 + hash(2, i.toLong()) else 0
            i++
        }
        return out
    }

    /**
     * The buildings across the street, with cornices, windows and things on their roofs; the hotel with its sign; then
     * the sidewalk and the wet road, the sign's light lying on it at night.
     */
    private fun streetScene(): Picture {
        val out = Picture(width, height)
        buildings.forEachIndexed { i, building -> building(out, building, i) }
        // The sidewalk and its curb, then the road, a little sheen on the wet asphalt near the curb.
        for (x in 0 until width) {
            out[x, street] = curb
            for (y in street + 1 until street + SIDEWALK) out[x, y] = sidewalk
            out[x, street + SIDEWALK] = asphaltSheen
            for (y in street + SIDEWALK + 1 until parapet + 2) out[x, y] = asphalt
            // The lane line down the middle of a wide enough road, in dashes.
            if (road >= LANE_ROAD && x % LANE_DASH < LANE_DASH / 2) out[x, street + SIDEWALK + road / 2] = lane
        }
        if (tones.night) hotelX?.let { reflection(out, it + hotelWidth / 2, street + SIDEWALK, neonGlint, NEON_GLINT) }
        return out
    }

    private fun building(
        out: Picture,
        building: Building,
        i: Int,
    ) {
        val left = building.x
        val right = building.x + building.width - 1
        for (x in left..right) {
            for (y in building.top until street) {
                out[x, y] =
                    when (x) {
                        left -> wallLit
                        right -> wallShade
                        else -> building.wall
                    }
            }
        }
        if (tiny) {
            if (tones.night && hash(2, i.toLong()) == 0) out[left + 1, building.top + 2] = paneLit
            return
        }
        // The cornice: a lit ledge reaching out a pixel each side, a shadow under it.
        for (x in left - 1..right + 1) out[x, building.top] = cornice
        for (x in left..right) out[x, building.top + 1] = wallShade
        // Windows in rows, each building's own way: square, narrow or in long bands; a few lit at night, the hotel's
        // more of them.
        val style = if (building.hotel || small) WindowStyle.Square else WindowStyle.entries[hash(3, i.toLong(), 19)]
        val lit = if (building.hotel) HOTEL_LIT else MID_LIT_LOW + hash(MID_LIT_SPREAD, i.toLong(), 20)
        val firstRow = building.top + if (small) 3 else 4
        val hasDoor = building.hotel && !small
        val lastRow = street - if (hasDoor) HOTEL_DOOR + 3 else 3
        for (row in firstRow until lastRow step style.floor) {
            for (column in left + 2 until right - style.width step style.bay) {
                val on = tones.night && hash(PERCENT.toInt(), column.toLong(), row.toLong(), 13) < lit
                val color =
                    if (!on) {
                        pane
                    } else if (hash(3, column.toLong(), row.toLong()) == 0) {
                        paneWarm
                    } else {
                        paneLit
                    }
                for (dx in 0 until if (small) 1 else style.width) {
                    for (dy in 0 until style.height) out[column + dx, row + dy] = color
                }
            }
        }
        when {
            building.hotel -> {
                out.draw(sign, left + (building.width - sign.width) / 2, building.top - sign.height)
                if (hasDoor) hotelDoor(out, left + (building.width - DOOR_WIDTH) / 2)
            }

            i == stackBuilding -> {
                stack(out, building.top)
            }

            else -> {
                roofThings(out, building, i)
            }
        }
    }

    /**
     * The hotel's way in at [door]: a lit glass door in the wall, a transom over it and a striped awning over that,
     * reaching out a pixel each side and throwing its shadow on the wall.
     */
    private fun hotelDoor(
        out: Picture,
        door: Int,
    ) {
        val top = street - HOTEL_DOOR
        val glassColor = if (tones.night) paneLit else pane
        for (x in door until door + DOOR_WIDTH) {
            for (y in top until street) {
                out[x, y] =
                    if (x == door + DOOR_WIDTH / 2 || y == top + 1) midIron else glassColor
            }
        }
        for (x in door - 2..door + DOOR_WIDTH + 1) out[x, top - 2] = if ((x - door) % 2 == 0) awningLit else awning
        for (x in door - 1..door + DOOR_WIDTH) out[x, top - 1] = wallShade
    }

    /**
     * The smoking chimney on a roof across the street, its foot on the roof behind the cornice at row [roof]: brick in
     * courses under a stone cap, and two pots on a big screen.
     */
    private fun stack(
        out: Picture,
        roof: Int,
    ) {
        val right = stackX + stackWidth - 1
        for (y in stackTop until roof) {
            for (x in stackX..right) {
                out[x, y] =
                    when {
                        x == right -> midBrickShade
                        (y - stackTop) % CHIMNEY_COURSE == CHIMNEY_COURSE - 1 -> midBrickShade
                        x == stackX -> midBrickLit
                        else -> midBrick
                    }
            }
        }
        for (x in stackX - 1..right + 1) out[x, stackTop] = cornice
        if (!small) {
            listOf(stackX + 1, right - 1).forEach { x -> for (y in smokeFrom until stackTop) out[x, y] = midIron }
        }
    }

    /** A building's roof: a small water tank, a chimney or an antenna, or nothing, as its number has it. */
    private fun roofThings(
        out: Picture,
        building: Building,
        i: Int,
    ) {
        val roof = building.top - 1
        val at = building.x + 1 + hash(max(1, building.width - smallTank.width - 1), i.toLong(), 14)
        when (roofKinds[i]) {
            0 -> {
                if (!small && building.width >= smallTank.width + 2) {
                    out.draw(smallTank, at, roof - smallTank.height + 1)
                }
            }

            1 -> {
                // A chimney with a cap, two pixels wide.
                val rows = 2 + hash(3, i.toLong(), 16)
                for (y in roof - rows + 1..roof) {
                    out[at, y] = wallLit
                    out[at + 1, y] = wallShade
                }
                for (x in at - 1..at + 2) out[x, roof - rows] = cornice
            }

            2 -> {
                // An antenna: a mast with crossbars.
                val rows = ANTENNA_MIN + hash(ANTENNA_SPREAD, i.toLong(), 17)
                for (y in roof - rows + 1..roof) out[at + 1, y] = midIron
                for (x in at - 1..at + 3) out[x, roof - rows + 2] = midIron
                for (x in at..at + 2) out[x, roof - rows + 4] = midIron
            }

            else -> {}
        }
    }

    /**
     * A light's shine on the wet road below [x], from its row [top] near the curb: a broken smear [half] pixels each
     * way, and a shorter one or two rows further out.
     */
    private fun reflection(
        out: Picture,
        x: Int,
        top: Int,
        color: Int,
        half: Int,
    ) {
        for (dx in -half..half) {
            if (hash(STREAK_BREAKS, (x + dx).toLong(), 18) != 0) out[x + dx, top] = color
            if (abs(dx) < half / 2 && road > 3 && hash(2, (x + dx).toLong(), 19) == 0) out[x + dx, top + 2] = color
        }
    }

    // -- In front --

    /** The office building on the left, our own roof's plain parapet along the bottom. */
    private fun foreground(): Picture {
        val out = Picture(width, height)
        // The parapet: a lit coping, then the plain wall.
        for (x in 0 until width) {
            out[x, parapet] = stoneLit
            out[x, parapet + 1] = stoneShade
            for (y in parapet + 2 until height) out[x, y] = parapetWall
        }
        office(out)
        return out
    }

    /** The office's roof antenna standing on row [foot]: a mast with crossbars, shorter ones higher up. */
    private fun antenna(
        out: Picture,
        x: Int,
        foot: Int,
    ) {
        val rows = ANTENNA
        for (y in foot - rows + 1..foot) out[x, y] = iron
        ANTENNA_BARS.forEach { (down, half) ->
            for (dx in -half..half) out[x + dx, foot - rows + 1 + down] = iron
            out[x - half, foot - rows + down] = iron
            out[x + half, foot - rows + down] = iron
        }
    }

    /** The office building: brick with a stone cornice, a water tank on its roof, its windows and fire escape. */
    private fun office(out: Picture) {
        val right = officeWidth - 1
        for (x in 0..right) {
            for (y in officeRoof until height) {
                out[x, y] =
                    when (x) {
                        right -> outline
                        right - 1 -> brickShade
                        else -> brick
                    }
            }
        }
        // A few bricks showing here and there.
        if (!tiny) {
            for (y in officeRoof + 3 until parapet step BRICK_ROWS) {
                for (x in 1 until right - 1) {
                    if (hash(BRICKS, x.toLong(), y.toLong()) == 0) {
                        out[x, y] = brickLit
                        out[x + 1, y] = brickLit
                    }
                }
            }
        }
        // The cornice: a lit stone ledge reaching out over the street, its shadow and a row of dentils.
        for (x in 0..right + 1) {
            out[x, officeRoof] = stoneLit
            out[x, officeRoof + 1] = stone
            if (!tiny) out[x, officeRoof + 2] = if (x % 2 == 0) stoneShade else brickShade
        }
        when {
            tiny -> {
                out.draw(tinyWindow, 1, officeRoof + 3)
            }

            small -> {
                out.draw(smallWindow, 2, officeRoof + SMALL_WINDOW_DOWN)
                out.draw(smallTankNear, 3, officeRoof - smallTankNear.height)
            }

            else -> {
                officeWindows(out)
                fireEscape(out)
                out.draw(tank, TANK_AT, officeRoof - tank.height)
                antenna(out, OFFICE_ANTENNA_AT, officeRoof - 1)
            }
        }
    }

    /** The office's windows: the lit one with blinds on the top floor, plain dark ones below. */
    private fun officeWindows(out: Picture) {
        val top = officeRoof + WINDOW_DOWN
        out.draw(blinds, WINDOW_X, top)
        sill(out, WINDOW_X, top, blinds.width, blinds.height)
        for (floor in 1 until FLOORS) {
            val y = top + floor * FLOOR
            if (y + blinds.height > parapet) break
            listOf(WINDOW_X, WINDOW_X + WINDOW_WIDTH - PANE_WIDTH).forEach { x ->
                plainWindow(out, x, y, PANE_WIDTH, blinds.height, lit = false)
                sill(out, x, y, PANE_WIDTH, blinds.height)
            }
        }
        for (floor in 0 until FLOORS) {
            val y = top + floor * FLOOR + 1
            if (y + ESCAPE_WINDOW_HEIGHT > parapet) break
            plainWindow(out, ESCAPE_WINDOW_X, y, ESCAPE_WINDOW_WIDTH, ESCAPE_WINDOW_HEIGHT, floor == 1 && tones.night)
        }
    }

    /** A stone lintel over a window at [x], [y] ([w] × [h]) and a lit sill under it. */
    private fun sill(
        out: Picture,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
    ) {
        for (column in x - 1..x + w) {
            out[column, y - 1] = stoneShade
            out[column, y + h] = stoneLit
        }
    }

    /** A plain window: dark glass in its frame, a glint in its corner; [lit], a drawn shade glowing. */
    private fun plainWindow(
        out: Picture,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        lit: Boolean,
    ) {
        for (column in x until x + w) {
            for (row in y until y + h) {
                val frame = column == x || row == y || column == x + w - 1 || row == y + h - 1
                out[column, row] =
                    when {
                        frame || row == y + h / 2 -> outline
                        lit -> slatEdge
                        column == x + 1 && row < y + h / 2 -> tarLit
                        else -> glass
                    }
            }
        }
    }

    /**
     * The fire escape down the office's face: a landing with a railing under each of the narrow windows, like a
     * balcony; stairs zigzagging down the brick beside the windows from one landing to the next, and a drop ladder at
     * the bottom.
     */
    private fun fireEscape(out: Picture) {
        val left = ESCAPE_X
        val right = officeWidth - 2
        var landing = officeRoof + WINDOW_DOWN + ESCAPE_WINDOW_HEIGHT + 3
        var floor = 0
        while (landing < parapet) {
            for (x in left..right) {
                out[x, landing] = ironLit
                if ((x - left) % 3 == 0) out[x, landing + 1] = iron
                out[x, landing - RAIL] = ironLit
                if ((x - left) % 2 == 0) for (y in landing - RAIL + 1 until landing) out[x, y] = iron
            }
            val next = landing + FLOOR
            val fromRight = floor % 2 == 0
            if (next < parapet) {
                // The stairs down to the next landing, over the brick between the windows, one way then the other.
                for (k in 2 until FLOOR) {
                    val along = (k.toFloat() / FLOOR * (STAIRS - 1)).roundToInt()
                    val x = if (fromRight) left + STAIRS - along else left + 1 + along
                    out[x, landing + k] = iron
                    if (k % 2 == 0) out[x + if (fromRight) 1 else -1, landing + k] = ironLit
                }
            } else {
                // The drop ladder, hanging from the last landing at the stairs' foot.
                val foot = if (fromRight) left + STAIRS - 2 else left + 1
                for (y in landing + 2 until min(parapet, landing + LADDER)) {
                    out[foot, y] = iron
                    out[foot + 2, y] = iron
                    if (y % 2 == 0) out[foot + 1, y] = iron
                }
            }
            landing = next
            floor++
        }
    }

    // ---- What moves ----

    /** A street lamp: a lantern on a post, its light on the sidewalk and on the road; [lit] or flickering low. */
    private fun lamp(lit: Boolean): Picture {
        val post = street - lampTop
        val out = Picture(LAMP_WIDTH, post + SIDEWALK + road)
        val middle = LAMP_WIDTH / 2
        val glass = if (lit) lampLight else lampLow
        val lantern = if (small) SMALL_LANTERN else LANTERN
        lantern.forEachIndexed { y, row ->
            row.forEachIndexed { dx, c ->
                val color =
                    when (c) {
                        'k' -> iron
                        'y' -> glass
                        'Y' -> if (lit) lampCore else glass
                        else -> 0
                    }
                if (color != 0) out[middle - lantern[0].length / 2 + dx, y] = color
            }
        }
        for (y in lantern.size until post) out[middle, y] = iron
        for (dx in -1..1) {
            out[middle + dx, post - 1] = iron
            out[middle + dx, post - 2] = iron
        }
        if (lit && tones.night) {
            // The light on the sidewalk round its foot, fading out, and dashes of it on the wet road.
            for (dx in -POOL..POOL) if (abs(dx) < POOL || hash(2, dx.toLong()) == 0) out[middle + dx, post + 1] = pool
            reflection(out, middle, post + SIDEWALK, glint, LAMP_GLINT)
        }
        return out
    }

    private val lamps = listOf(lamp(true), lamp(false))

    /** The car, driving to the right, and to the left; its headlights' beam on the road ahead at night. */
    private val cars: List<Picture> =
        run {
            val body =
                picture(
                    mapOf(
                        'k' to carBody,
                        'c' to carRim,
                        'g' to carGlass,
                        'H' to headlight,
                        't' to tailLight,
                        'w' to outline,
                    ),
                    ".......cccccc.......",
                    "......kgggkgggk.....",
                    "...cccckkkkkkkkcccc.",
                    "..kkkkkkkkkkkkkkkkkk",
                    ".tkkkkkkkkkkkkkkkkkH",
                    "..kkwwwkkkkkkkwwwkk.",
                    "....www.......www...",
                )
            val out = Picture(body.width + BEAM, body.height)
            out.draw(body, 0, 0)
            if (tones.night) {
                // A glare by the headlight, then its light on the road ahead, widening and fading.
                for (dx in 1..GLARE) out[body.width - 1 + dx, HEADLIGHT_ROW] = beam
                for (dx in 2..BEAM) {
                    val rows = if (dx < BEAM_SPREAD) 1 else 2
                    for (y in body.height - rows until body.height) {
                        out[body.width - 1 + dx, y] = if (dx > BEAM * 2 / 3) beamFar else beam
                    }
                }
            }
            listOf(out, out.mirrored())
        }

    /** A puff of smoke as it grows, round and lit on top, then thins out and breaks up. */
    private val puffs =
        listOf(
            listOf(".s.", "ssS", ".S."),
            listOf(".ss.", "sssS", ".SS."),
            listOf(".sss.", "sssss", "sssSS", ".SSS."),
            listOf("..ss..", ".ssss.", "sssssS", "ssSSSS", ".SSSS."),
            listOf("..sss..", ".sssss.", "sssssss", "sssSSSS", ".SSSSS.", "..SS..."),
            listOf("..s.s..", ".sss.s.", "s.sss.s", ".SS.S.S", "..S.S.."),
            listOf("...s...", ".s...s.", "..S..S.", "S...S.."),
        ).map { picture(mapOf('s' to smoke, 'S' to smokeShade), *it.toTypedArray()) }
    private val puffHeight = puffs.maxOf { it.height }

    /** How long a puff lives: as long as it may rise, its top in the lower half. */
    private val puffLife = min(PUFF_LIFE, (smokeFrom - puffHeight - height / 2 - 1) * PUFF_CLIMB)

    private val drop = picture(mapOf('r' to rain), ".r", ".r", ".r", "r.", "r.", "r.")
    private val dropLit = picture(mapOf('r' to rainLit), ".r", ".r", ".r", "r.", "r.", "r.")
    private val splash = picture(mapOf('r' to rain), "r.r")

    /**
     * The lightning bolts, a few jagged ones from inside the clouds down into the far towers, in front of them and
     * behind the buildings across the street: two pixels thick, long steep runs with a sharp sideways jog between them
     * and a thin fork off the upper part.
     */
    private val boltTop =
        max(height / 2 + 2, street - (farRise * (CLOUD_AT + CLOUD_LUMP / 2)).roundToInt())
    private val bolts =
        List(BOLTS) { n ->
            val rows = max(1, street - midRise / 2 - boltTop)
            val out = Picture(BOLT_WIDTH, rows)

            // A stroke [thick] pixels wide from column [start] on row [from], [length] rows, leaning [lean]; its
            // columns, row by row.
            fun stroke(
                start: Int,
                from: Int,
                length: Int,
                lean: Int,
                thick: Int,
            ): IntArray {
                val columns = IntArray(max(0, min(rows, from + length) - from))
                var x = start
                var y = from
                var kink = 0
                while (y - from < columns.size) {
                    val run = BOLT_RUN + hash(BOLT_RUN, n.toLong(), from.toLong(), kink.toLong())
                    for (k in 0 until run) {
                        if (y - from >= columns.size) break
                        for (t in 0 until thick) out[x + t, y] = boltLight
                        columns[y - from] = x
                        if (k % 2 == 1) x = (x + lean).coerceIn(0, BOLT_WIDTH - thick)
                        y++
                    }
                    // The kink: a flat jog back the other way, on the run's last row.
                    repeat(BOLT_JOG + hash(2, n.toLong(), from.toLong(), kink.toLong(), 1)) {
                        x = (x - lean).coerceIn(0, BOLT_WIDTH - thick)
                        for (t in 0 until thick) out[x + t, y - 1] = boltLight
                    }
                    kink++
                }
                return columns
            }
            val lean = if (hash(2, n.toLong(), 1) == 0) -1 else 1
            val main = stroke(BOLT_WIDTH / 2 - 1, 0, rows, lean, 2)
            if (main.size >
                rows / 3 + 1
            ) {
                stroke(main[rows / 3] + if (lean > 0) 0 else 1, rows / 3 + 1, BOLT_FORK, -lean, 1)
            }
            out
        }

    /** Where a bolt may come down: anywhere it is clear of the office, the hotel's sign and the chimney's smoke. */
    private val boltXs: List<Int> =
        (0..width - BOLT_WIDTH)
            .filter { x ->
                x + BOLT_WIDTH <= officeX &&
                    hotelX.let { it == null || x + BOLT_WIDTH < it || x > it + hotelWidth } &&
                    (
                        stackBuilding == null || x + BOLT_WIDTH < stackX - SMOKE_REACH ||
                            x > stackX + stackWidth + SMOKE_REACH
                    )
            }.ifEmpty { listOf(0) }

    /** Where the rain falls: from the clouds down to our parapet. */
    private val rainTop = max(height / 2 + 1, layers.minOf { it.y })
    private val rainRows = parapet - rainTop
    private val drops = if (tiny) TINY_DROPS else max(MIN_DROPS, width * rainRows / RAIN_AREA)

    /** The boxes in which drops catch the light at night: round each lamp and in front of the office window. */
    private val lights: List<IntArray> =
        if (!tones.night) {
            emptyList()
        } else {
            lampXs.map { intArrayOf(it - LIGHT_REACH, lampTop - 1, it + LIGHT_REACH, street) } +
                if (small || tiny) {
                    emptyList()
                } else {
                    val top = officeRoof + WINDOW_DOWN
                    listOf(intArrayOf(flip(WINDOW_X + WINDOW_WIDTH), top, flip(WINDOW_X), top + WINDOW_HEIGHT))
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
            if (lively && tones.night) lightning(step)
            lampXs.forEachIndexed { i, x ->
                val low = calm && tones.night && flickering(step, i)
                add(PlacedPicture(lamps[if (low) 1 else 0], x - LAMP_WIDTH / 2, lampTop, STREET))
            }
            if (lively) car(step)
            if (lively) smoke(step)
            if (calm) rain(step)
            val playing = surpriseAt(step, surprise, lively, SURPRISE_PERIOD, SURPRISE_SEED)
            if (playing != null) {
                flyingCar(playing.age(FLYING_CAR, step))
                skeleton(playing.age(SKELETON, step))
            }
        }

    // ---- The surprises (#332) ----

    /** Its surprises, not on small screens: the flying car and the skeleton. */
    override val surprises: Int get() = if (tiny || small) 0 else 2

    override fun surpriseSteps(index: Int): Int = if (index == FLYING_CAR) flightSteps else strollSteps

    private val flyerBody = tones.lamp(0xFF62789A, 0xFF3E5064)
    private val flyerChrome = tones.lamp(0xFFC0C8DC, 0xFF7A8298)
    private val flyerBeam = tones.lamp(0xFF4C4A48, 0xFF22212B)
    private val flyerBeamFar = tones.lamp(0xFF3A3940, 0xFF22212B)
    private val flyerGlass = tones.lamp(0xFF6A84A8, 0xFF566C88)
    private val flyerGlassLit = tones.lamp(0xFFA8C4E0, 0xFF7890B0)
    private val flyerPod = tones.lamp(0xFF22242E, 0xFF2A2C38)
    private val flyerHeadlight = SkySprites.textSafe(Color(0xFFFFF0C0)).toArgb()
    private val jet = tones.lamp(0xFFE0904A, 0xFF8A7060)
    private val jetLow = tones.lamp(0xFF9A5A3A, 0xFF6A5A54)

    /**
     * A flying car of the old future, our own: a long rounded body with a fin at the back, a bubble canopy, a chrome
     * stripe and two jet pods under it, its headlight on, lighting the rain ahead at night. To the right and to the
     * left, each with its jets bright and low.
     */
    val flyingCarLooks: List<Picture> =
        run {
            val looks =
                listOf(jet, jetLow).map { flame ->
                    val body =
                        picture(
                            mapOf(
                                'k' to flyerBody,
                                'c' to flyerChrome,
                                'g' to flyerGlass,
                                'G' to flyerGlassLit,
                                'i' to flyerPod,
                                'H' to flyerHeadlight,
                                't' to tailLight,
                                'j' to flame,
                            ),
                            *FLYING_CAR_ROWS.toTypedArray(),
                        )
                    Picture(body.width + FLYER_BEAM, body.height).also { out ->
                        out.draw(body, 0, 0)
                        if (tones.night) {
                            for (dx in 1..FLYER_BEAM) {
                                val spread = if (dx < BEAM_SPREAD) 0 else 1
                                for (dy in -spread..spread) {
                                    out[body.width - 1 + dx, FLYER_LIGHT_ROW + dy] =
                                        if (dx > FLYER_BEAM * 2 / 3) flyerBeamFar else flyerBeam
                                }
                            }
                        }
                    }
                }
            looks + looks.map { it.mirrored() }
        }

    /**
     * How far in the flying car glides from the right edge before it turns back, how long that takes, and the row it
     * glides along: over the roofs across the street, and over the hotel's sign where the hotel stands, so it shows
     * between the office and the hotel's neighbours.
     */
    private val flightReach = width - (width * TURN_AT).roundToInt()
    private val flightSteps = (flightReach * 2 + flyingCarLooks[0].width) * FLYER_SLOW
    private val flightY =
        max(
            height / 2 + 2,
            if (hotelX == null) {
                street - midRise - FLYER_ABOVE
            } else {
                hotelTop - sign.height - flyingCarLooks[0].height - FLYER_ABOVE
            },
        )

    /**
     * The flying car [t] steps after it set out, if it did: it glides in from the right between the far towers, in
     * front of them and behind the buildings across the street, bobbing gently, its jets flickering, turns short of the
     * middle and glides back out to the right: never over home's app names on the left.
     */
    private fun MutableList<PlacedPicture>.flyingCar(t: Long) {
        if (t !in 0 until flightSteps) return
        val along = (t / FLYER_SLOW).toInt()
        val flame = ((t / JET_STEPS) % 2).toInt()
        val bob = (sin(2 * PI * t / FLYER_BOB) * FLYER_BOBS).roundToInt()
        if (along < flightReach) {
            add(PlacedPicture(flyingCarLooks[2 + flame], width - along, flightY + bob, FAR_LAYER))
        } else {
            add(PlacedPicture(flyingCarLooks[flame], width - flightReach * 2 + along, flightY + bob, FAR_LAYER))
        }
    }

    private val bone = tones.lamp(0xFFE0DCCC, 0xFFE4E0D2)
    private val boneShade = tones.lamp(0xFF8E8878, 0xFF9E9888)
    private val fedora = tones.lamp(0xFF4A4038, 0xFF54483E)
    private val fedoraBand = tones.lamp(0xFF201A16, 0xFF2A2420)
    private val trench = tones.lamp(0xFF5E5040, 0xFF6A5A48)
    private val trenchLit = tones.lamp(0xFF7A6A52, 0xFF847458)

    private fun skeletonLook(vararg parts: List<String>): Picture =
        picture(
            mapOf(
                'h' to fedora,
                'b' to fedoraBand,
                's' to bone,
                'S' to boneShade,
                'e' to outline,
                'c' to trench,
                'C' to trenchLit,
                'k' to outline,
            ),
            *parts.flatMap { it }.toTypedArray(),
        )

    /**
     * A skeleton in a fedora and a trench coat, the collar up, a generic one of our own: walking to the left, two
     * strides, then facing us, tipping its hat, and walking back to the right, two strides.
     */
    val skeletonLooks: List<Picture> =
        listOf(
            skeletonLook(HAT_SIDE, SKULL_SIDE, COAT_SIDE, STRIDE_OPEN),
            skeletonLook(HAT_SIDE, SKULL_SIDE, COAT_SIDE, STRIDE_SHUT),
            skeletonLook(HAT_FRONT, SKULL_FRONT, COAT_FRONT, STANDING),
            skeletonLook(TIPPING, STANDING),
        ).let { it + it.take(2).map { look -> look.mirrored() } }

    /**
     * Where it walks: in from the right edge along the sidewalk to where it stops, under a lamp in the right half if
     * there is one, else right of the middle, away from home's app names on the left; and back.
     */
    private val strollFrom = width + 1
    private val pauseX =
        (lampXs.firstOrNull { it >= width / 2 } ?: (width * PAUSE_AT).roundToInt()) - skeletonLooks[0].width / 2
    private val strollIn = max(0, strollFrom - pauseX)
    private val strollSteps = strollIn * 2 * STROLL_SLOW + PAUSE_STEPS

    /**
     * The skeleton [t] steps after it set out, if it did: it walks in along the sidewalk from the right, stops, turns
     * to us and tips its hat, then turns and walks back off to the right.
     */
    private fun MutableList<PlacedPicture>.skeleton(t: Long) {
        if (t !in 0 until strollSteps) return
        val walkIn = strollIn * STROLL_SLOW.toLong()
        val look: Picture
        val x: Int
        when {
            t < walkIn -> {
                look = skeletonLooks[((t / STRIDE_STEPS) % 2).toInt()]
                x = strollFrom - (t / STROLL_SLOW).toInt()
            }

            t < walkIn + PAUSE_STEPS -> {
                look =
                    if (t - walkIn in TIP_FROM until TIP_TO) skeletonLooks[TIPPING_LOOK] else skeletonLooks[FRONT_LOOK]
                x = pauseX
            }

            else -> {
                val back = t - walkIn - PAUSE_STEPS
                look = skeletonLooks[BACK_LOOKS + ((back / STRIDE_STEPS) % 2).toInt()]
                x = pauseX + (back / STROLL_SLOW).toInt()
            }
        }
        add(PlacedPicture(look, x, street + SIDEWALK - look.height, STREET))
    }

    /** Whether lamp [i] flickers low at [step]: now and then a short stutter, off and on. */
    private fun flickering(
        step: Long,
        i: Int,
    ): Boolean {
        val cycle = step / FLICKER_PERIOD
        if (hash(FLICKER_CHANCE, i.toLong(), cycle) != 0) return false
        val start = hash(FLICKER_PERIOD.toInt() - FLICKER.length, i.toLong(), cycle, 1)
        val at = (step % FLICKER_PERIOD).toInt() - start
        return at in FLICKER.indices && FLICKER[at] == '0'
    }

    /** Now and then lightning far off: the clouds behind the skyline light up twice, a bolt in front of them. */
    private fun MutableList<PlacedPicture>.lightning(step: Long) {
        val cycle = step / STRIKE_PERIOD
        val at = (step % STRIKE_PERIOD).toInt() - hash(STRIKE_PERIOD.toInt() - STRIKE.length, cycle)
        if (at !in STRIKE.indices || STRIKE[at] == '.') return
        add(PlacedPicture(flashed, 0, farY, FAR_LAYER))
        if (STRIKE[at] == 'B' && tones.dark) {
            val x = boltXs[hash(boltXs.size, cycle, 1)]
            add(PlacedPicture(bolts[hash(BOLTS, cycle, 2)], x, boltTop, FAR_LAYER))
        }
    }

    /** Now and then a car drives along the street, one way or the other, its headlights sweeping the road ahead. */
    private fun MutableList<PlacedPicture>.car(step: Long) {
        if (road < MIN_CAR_ROAD) return
        val cycle = step / CAR_PERIOD
        val along = (step % CAR_PERIOD).toInt() * CAR_SPEED
        val car = cars[0]
        if (along >= width + car.width) return
        val y = parapet - car.height
        if (cycle % 2 == 0L) {
            add(PlacedPicture(cars[0], along - car.width, y, STREET))
        } else {
            add(PlacedPicture(cars[1], width - along, y, STREET))
        }
    }

    /** Puffs of smoke curling up from the chimney across the street, swaying side to side as they rise and drift. */
    private fun MutableList<PlacedPicture>.smoke(step: Long) {
        if (stackBuilding == null || puffLife < puffs.size) return
        repeat((puffLife + PUFF_EVERY - 1) / PUFF_EVERY) { n ->
            val age = (step % PUFF_EVERY + n * PUFF_EVERY).toInt()
            if (age >= puffLife || age > step) return@repeat
            val picture = puffs[age * puffs.size / puffLife]
            val curl = (sin(2 * PI * age / PUFF_CURL) * (1 + age / PUFF_WIDEN)).roundToInt()
            val x = stackX + stackWidth / 2 + age / PUFF_DRIFT + curl - picture.width / 2
            val y = smokeFrom - picture.height - age / PUFF_CLIMB
            add(PlacedPicture(picture, x, y, STREET))
        }
    }

    /**
     * Thin streaks of rain falling slantwise from the clouds right down to our parapet, catching the light by the lamps
     * and the office window; they splash on the parapet. Each drop falls, waits a while out of sight, then falls again
     * somewhere else.
     */
    private fun MutableList<PlacedPicture>.rain(step: Long) {
        val fall = rainRows - drop.height
        if (fall < drop.height * 2) return
        val span = fall + fall * RAIN_WAIT / PERCENT.toInt()
        repeat(drops) { k ->
            val t = step * FALL + hash(span, k.toLong())
            val cycle = t / span
            val along = (t % span).toInt()
            val x = hash(width + fall / SLANT, k.toLong(), cycle, 3) - along / SLANT
            when {
                along <= fall -> {
                    val y = rainTop + along
                    val lit = lights.any { x in it[0]..it[2] && y in it[1]..it[3] }
                    add(PlacedPicture(if (lit) dropLit else drop, x, y, FRONT_LAYER))
                }

                along - fall <= FALL && x < officeX -> {
                    add(PlacedPicture(splash, x - 1, parapet - 1, FRONT_LAYER))
                }

                else -> {}
            }
        }
    }

    private companion object {
        const val TINY_WIDTH = 30
        const val TINY_HEIGHT = 60
        const val SMALL_WIDTH = 90
        const val SMALL_HEIGHT = 180

        const val QUIET_SHARE = 0.12f

        /** Our parapet's plain wall lies a little in the horizon's haze, so it stays behind the app list. */
        const val PARAPET_HAZE = 0.14f
        const val MIN_QUIET = 3
        const val ROAD_SHARE = 0.03f
        const val ROAD = 9
        const val MIN_ROAD = 2
        const val SIDEWALK = 2
        const val FAR_RISE = 56
        const val FAR_SHARE = 0.19f
        const val MID_RISE = 40
        const val MID_SHARE = 0.135f
        const val OFFICE_RISE = 50
        const val OFFICE_SHARE = 0.17f
        const val PERCENT = 100f

        const val FAR_BACK = 0.5f
        const val BACK_MIN = 6
        const val BACK_SPREAD = 8
        const val BACK_LOW = 0.3f
        const val BACK_HIGH = 30
        const val TOWER_MIN = 5
        const val TOWER_SPREAD = 8
        const val TOWER_GAP = 4
        const val TOWER_LOW = 45
        const val TOWER_HIGH = 56
        const val STEP_MIN = 7
        const val STEP_ROWS = 3
        const val SPIRE_FROM = 0.75f
        const val SPIRE = 6
        const val MAST = 4
        const val FAR_FLOOR = 3
        const val FAR_LIT = 18
        const val CLOUD_AT = 0.8f
        const val CLOUD_LUMP = 0.25f

        const val BEHIND_OFFICE = 6
        const val MID_MIN_WIDTH = 12
        const val MID_SPREAD = 12
        const val MID_LOW = 0.55f
        const val MID_HIGH = 45
        const val TINY_BUILDING = 6
        const val HOTEL_TALLER = 2
        const val MIN_HOTEL = 5
        const val HOTEL_AT = 0.84f
        const val MID_LIT_LOW = 10
        const val MID_LIT_SPREAD = 20
        const val HOTEL_LIT = 45
        const val HOTEL_DOOR = 5
        const val DOOR_WIDTH = 5
        const val ROOF_KINDS = 4
        const val ANTENNA_MIN = 6
        const val ANTENNA_SPREAD = 4
        const val NEON_GLINT = 7
        const val LANE_ROAD = 6
        const val LANE_DASH = 8
        const val STREAK_BREAKS = 4

        const val LETTER_WIDTH = 3
        const val LETTER_HEIGHT = 5
        const val STRUTS = 3
        val LETTER_H = listOf("x.x", "x.x", "xxx", "x.x", "x.x")
        val LETTER_O = listOf("xxx", "x.x", "x.x", "x.x", "xxx")
        val LETTER_T = listOf("xxx", ".x.", ".x.", ".x.", ".x.")
        val LETTER_E = listOf("xxx", "x..", "xx.", "x..", "xxx")
        val LETTER_L = listOf("x..", "x..", "x..", "x..", "xxx")

        const val OFFICE_WIDTH = 44
        const val SMALL_OFFICE = 20
        const val TINY_OFFICE = 7
        const val BRICK_ROWS = 4
        const val BRICKS = 40
        const val WINDOW_X = 4
        const val WINDOW_DOWN = 6
        const val WINDOW_WIDTH = 20
        const val WINDOW_HEIGHT = 15
        const val PANE_WIDTH = 8
        const val FLOOR = 18
        const val FLOORS = 4
        const val ESCAPE_X = 25
        const val STAIRS = 8
        const val ESCAPE_WINDOW_X = 34
        const val ESCAPE_WINDOW_WIDTH = 7
        const val ESCAPE_WINDOW_HEIGHT = 11
        const val RAIL = 3
        const val LADDER = 8
        const val TANK_AT = 8
        const val OFFICE_ANTENNA_AT = 33
        const val SMALL_WINDOW_DOWN = 4
        const val SMALL_WINDOW_WIDTH = 10
        const val SMALL_WINDOW_HEIGHT = 7

        /** The shadow on the blinds: someone's head and shoulders, from the window's sill up. */
        val FIGURE =
            listOf(
                "...ssss...",
                "..ssssss..",
                "..ssssss..",
                "...ssss...",
                "....ss....",
                ".ssssssss.",
                "ssssssssss",
                "ssssssssss",
                "ssssssssss",
            )
        const val FIGURE_X = 9

        const val STACK_AT = 0.85f
        const val STACK = 10
        const val SMALL_STACK = 5
        const val STACK_WIDTH = 5
        const val SMALL_STACK_WIDTH = 3
        const val CHIMNEY_COURSE = 3
        const val POT = 2
        const val ANTENNA = 16

        /** The antenna's crossbars: how far down its mast, and how far out each way. */
        val ANTENNA_BARS = listOf(1 to 4, 4 to 3, 7 to 2)

        const val LAMP_AFTER = 5
        const val SMALL_LAMP_AFTER = 4
        const val LAMP_MARGIN = 6
        const val LAMP_GAP = 120
        const val LAMP = 24
        const val SMALL_LAMP = 12
        const val LAMP_WIDTH = 13
        const val POOL = 6
        const val LAMP_GLINT = 4
        const val LIGHT_REACH = 6
        val SMALL_LANTERN = listOf(".k.", "kkk", "yYy", ".k.")
        val LANTERN = listOf("...k...", "..kkk..", ".kkkkk.", ".kyYyk.", ".kyYyk.", "..kyk..", "...k...")

        const val FLICKER_PERIOD = 96L
        const val FLICKER_CHANCE = 3
        const val FLICKER = "0100110"

        const val STRIKE_PERIOD = 400L
        const val STRIKE = "BB.F"
        const val BOLTS = 3
        const val BOLT_WIDTH = 11
        const val BOLT_RUN = 6
        const val BOLT_JOG = 2
        const val BOLT_FORK = 7
        const val SMOKE_REACH = 4

        const val CAR_PERIOD = 600L
        const val CAR_SPEED = 3
        const val MIN_CAR_ROAD = 6
        const val BEAM = 15
        const val BEAM_SPREAD = 5
        const val GLARE = 3
        const val HEADLIGHT_ROW = 4

        const val PUFF_LIFE = 56
        const val PUFF_EVERY = 8
        const val PUFF_CURL = 24.0
        const val PUFF_WIDEN = 16
        const val PUFF_DRIFT = 8
        const val PUFF_CLIMB = 2

        const val RAIN_AREA = 600
        const val MIN_DROPS = 3
        const val TINY_DROPS = 2

        /** After a drop lands it waits, out of sight, this share of its fall before it falls again. */
        const val RAIN_WAIT = 50
        const val FALL = 6
        const val SLANT = 3

        /**
         * The surprises (#332): their indices, how often one comes while lively, each in turn (a few times an hour),
         * and when in that time.
         */
        const val FLYING_CAR = 0
        const val SKELETON = 1
        const val SURPRISE_PERIOD = 3_600L
        const val SURPRISE_SEED = 44L

        /**
         * How far left the surprises come, in parts of the width: they keep to the right, away from home's app names
         * on the left.
         */
        const val TURN_AT = 0.45f
        const val PAUSE_AT = 0.62f

        /**
         * The flying car: how slow it glides, steps a pixel; how far over the roofs across the street; its bob and how
         * often its jets flicker; its headlight's row and beam.
         */
        const val FLYER_SLOW = 2
        const val FLYER_ABOVE = 4
        const val FLYER_BOB = 40.0
        const val FLYER_BOBS = 1.2
        const val JET_STEPS = 2L
        const val FLYER_LIGHT_ROW = 3
        const val FLYER_BEAM = 8

        /** A flying car of the old future, facing right: a fin, the canopy, a chrome stripe, the jet pods and flames. */
        val FLYING_CAR_ROWS =
            listOf(
                "......gGgg.......",
                ".....gGggggg.....",
                "cc..ccccccccc....",
                "tkkkkkkkkkkkkkkkH",
                ".kkkkkkkkkkkkkkk.",
                "..iii......iii...",
                "..jj.......jj....",
            )

        /**
         * The skeleton: steps a pixel as it walks, steps a stride, how long it stops, tipping its hat; its looks facing
         * us, tipping the hat, and walking back.
         */
        const val STROLL_SLOW = 2
        const val STRIDE_STEPS = 4L
        const val PAUSE_STEPS = 32
        const val TIP_FROM = 8L
        const val TIP_TO = 20L
        const val FRONT_LOOK = 2
        const val TIPPING_LOOK = 3
        const val BACK_LOOKS = 4

        /** The skeleton's parts: its fedora, skull, coat and legs, to the left and to us; the hat lifted off. */
        val HAT_SIDE = listOf("..hhhh.", "..bbbb.", "hhhhhhh")
        val SKULL_SIDE = listOf(".ssss..", ".esss..", ".sSss..", "..SsS..")
        val COAT_SIDE = listOf("..CcC..", ".Cccccc", "sCccccc", ".Cbbbcc", ".Cccccc", ".Ccccc.")
        val STRIDE_OPEN = listOf(".s...s.", "kk...kk")
        val STRIDE_SHUT = listOf("..s.s..", ".kk.kk.")
        val HAT_FRONT = listOf("..hhh..", "..bbb..", ".hhhhh.")
        val SKULL_FRONT = listOf("..sss..", "..ese..", "..sSs..", "..SsS..")
        val COAT_FRONT = listOf(".CcCcc.", "Ccccccc", "sCccccs", "cCbbbcc", ".Ccccc.", ".Cc.cc.")

        /** Tipping its hat: held up off the skull, the arm bent up to it, the other hand at its side. */
        val TIPPING =
            listOf(
                "..hhh..",
                "..bbb..",
                ".hhhhh.",
                ".....s.",
                "..sss.s",
                "..ese.s",
                "..sSs.s",
                "..SsSs.",
                ".CcCcc.",
                "Ccccccc",
                "sCccccc",
                "cCbbbcc",
                ".Ccccc.",
                ".Cc.cc.",
            )
        val STANDING = listOf("..s.s..", ".kk.kk.")

        /** The layers the moving pictures lie on. */
        const val FAR_LAYER = 0
        const val STREET = 1
        const val FRONT_LAYER = 2
    }
}

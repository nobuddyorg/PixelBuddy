package io.github.nobuddyorg.pixelbuddy.core.designsystem

import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.FAR
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropTones.Companion.MIDDLE
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The tentacle cartoon (#305), as the crooked lands of cartoon adventures have them: purple hills, three leaning
 * houses with odd chimneys and a green meadow. Calm, a tentacle peeks out from behind a house or the meadow now and
 * then, sways and hides again, somewhere else each time; lively, it waves, smoke puffs from the chimneys and the hills
 * drift. Our own drawing: the tentacle has no face, and nothing is taken from a game.
 */
internal class TentacleCartoon(
    area: BackdropArea,
    private val tones: BackdropTones,
) : WorldArt(area) {
    private val width = area.width
    private val height = area.height

    /** Where the hills begin to rise. */
    val horizon: Int = height - max(MIN_LAND, (height * LAND_SHARE).roundToInt())
    private val land = height - horizon

    /** The meadow's first row, under the houses. */
    private val meadow = height - max(MIN_MEADOW, land / MEADOW_SHARE)

    private val farHillTop = tones.scenery(0xFFB08AE0, FAR)
    private val farHill = tones.scenery(0xFF8058BE, FAR)
    private val farHillShade = tones.scenery(0xFF5E3C94, FAR)
    private val hillTop = tones.scenery(0xFF8A5CC8, MIDDLE)
    private val hill = tones.scenery(0xFF5C3696, MIDDLE)
    private val hillShade = tones.scenery(0xFF3A2066, MIDDLE)
    private val bush = tones.scenery(0xFF2C5E3A, MIDDLE)
    private val grass = tones.scenery(0xFF62B44C)
    private val grassDark = tones.scenery(0xFF3A7A2E)
    private val grassLight = tones.scenery(0xFF96D872)
    private val flower = tones.scenery(0xFFFFE27A)
    private val flowerOther = tones.scenery(0xFFFF8AD0)
    private val roof = tones.scenery(0xFF432C6C, MIDDLE)
    private val roofOther = tones.scenery(0xFF2E5C4C, MIDDLE)
    private val window = tones.lamp(0xFFFFE27A, 0xFF2A2042)
    private val door = tones.scenery(0xFF2A1E3A, MIDDLE)
    private val body = tones.scenery(0xFFC070FF)
    private val bodyShade = tones.scenery(0xFF8040C0)
    private val sucker = tones.scenery(0xFFFFD0FF)
    private val smoke = tones.scenery(0xFFDCCCF4, MIDDLE)
    private val smokeShade = tones.scenery(0xFFA898CC, MIDDLE)

    /** A house: its picture, its column on the meadow, and its chimney's column and top in the picture. */
    private class House(
        val picture: Picture,
        val x: Int,
        val chimneyX: Int,
        val chimneyY: Int,
    )

    private val houses: List<House> =
        listOf(
            house(HOUSES[0], tones.scenery(0xFFC09AE8, MIDDLE), tones.scenery(0xFF8C68B8, MIDDLE), roof),
            house(HOUSES[1], tones.scenery(0xFF8AD8B8, MIDDLE), tones.scenery(0xFF589C80, MIDDLE), roofOther),
            house(HOUSES[2], tones.scenery(0xFFECC878, MIDDLE), tones.scenery(0xFFB08C48, MIDDLE), roof),
        )

    private val housesTop = meadow + HOUSE_SINK - houses.maxOf { it.picture.height }

    /** How long the tentacle is when all out: shorter where there is less room. */
    private val reach = (land * REACH_SHARE).roundToInt().coerceIn(MIN_REACH, MAX_REACH)

    /** Where it can come out: behind each house, and from the meadow between them. */
    private val spots: List<Int> =
        houses.map { it.x + it.picture.width / 2 } +
            houses.zipWithNext { a, b -> (a.x + a.picture.width + b.x) / 2 }

    private val tentacles = HashMap<Pair<Int, Boolean>, Picture>()

    private fun tentacle(
        sway: Int,
        wave: Boolean,
    ): Picture = tentacles.getOrPut(sway to wave) { drawTentacle(sway, wave) }

    private val puff = picture(mapOf('s' to smoke, 'S' to smokeShade), ".s.", "ssS", ".S.")
    private val puffSmall = picture(mapOf('s' to smoke, 'S' to smokeShade), "s", "S")

    override val layers: List<BackdropLayer> =
        listOf(
            BackdropLayer(
                horizon - HILLS,
                hills(HILLS, FAR_HILL_RIPPLES, 0.0, farHillTop, farHill, farHillShade),
                FAR_DRIFT,
            ),
            BackdropLayer(
                horizon,
                hills(NEAR_HILLS, NEAR_HILL_RIPPLES, 2.1, hillTop, hill, hillShade, bushes = true),
                NEAR_DRIFT,
            ),
            BackdropLayer(housesTop, housesPicture()),
            BackdropLayer(meadow - MEADOW_EDGE, meadowPicture()),
        )

    /**
     * Rolling hills up to [rise] rows high, round again across the width, down to the bottom: a light edge on top,
     * then [body] going over into [shade]; the near ones with round bushes on them.
     */
    private fun hills(
        rise: Int,
        ripples: Int,
        phase: Double,
        light: Int,
        body: Int,
        shade: Int,
        bushes: Boolean = false,
    ): Picture {
        val rows = height - horizon + rise
        val out = Picture(width, rows)
        for (x in 0 until width) {
            val turn = 2 * PI * x / width
            val wave = HILL_WAVE * sin(2 * turn + phase) + HILL_RIPPLE * sin(ripples * turn + 1.3 + phase)
            val top = (rise / 2 - wave).roundToInt().coerceIn(1, rise)
            out.gradient(x, top + 1, min(rows, top + 1 + HILL_FADE), body, shade, tones.dithering)
            for (y in top + 1 + HILL_FADE until rows) out[x, y] = shade
            out[x, top] = light
        }
        if (bushes) {
            repeat(width / BUSH_SPACE) { i ->
                val x = hash(width, i.toLong(), 3)
                val y = rise + hash(max(1, rows - rise - BUSH_ROOM), i.toLong(), 4)
                BUSH.forEachIndexed { row, line ->
                    line.forEachIndexed { column, c -> if (c == '#') out[x + column, y + row] = bush }
                }
            }
        }
        return out
    }

    private fun housesPicture(): Picture =
        Picture(width, height - housesTop).also { out ->
            houses.forEach { out.draw(it.picture, it.x, meadow + HOUSE_SINK - it.picture.height - housesTop) }
        }

    /** The meadow with a wavy edge and curly tufts on it. */
    private fun meadowPicture(): Picture {
        val rows = height - meadow + MEADOW_EDGE
        val out = Picture(width, rows)
        for (x in 0 until width) {
            val edge = (MEADOW_EDGE - 1 + sin(2 * PI * MEADOW_WAVES * x / width)).roundToInt().coerceIn(1, rows - 1)
            out.gradient(x, edge, rows, grass, grassDark, tones.dithering)
            if (hash(TUFTS, x.toLong()) == 0) {
                out[x, edge - 1] = grassLight
                out[x + 1, edge - 2] = grassLight
            }
            if (hash(FLOWERS, x.toLong(), 1) == 0) {
                out[x, edge + 2 + hash(max(1, rows - edge - 3), x.toLong(), 2)] =
                    if (x % 2 == 0) flower else flowerOther
            }
        }
        return out
    }

    /**
     * A leaning house of [shape]: its walls in [wall] with a [shade] on the right, windows lit at night, a door and a
     * crooked roof with a chimney.
     */
    private fun house(
        shape: HouseShape,
        wall: Int,
        shade: Int,
        roof: Int,
    ): House {
        val lean = abs(shape.lean)
        // Room for the walls' lean and the roof's tip, which leans further.
        val pictureWidth = shape.width + 4 * lean + 2 * ROOF_OVERHANG + 2
        val pictureHeight = CHIMNEY + shape.roof + shape.walls
        val out = Picture(pictureWidth, pictureHeight)
        val wallTop = CHIMNEY + shape.roof

        fun shift(row: Int): Int {
            val up = shape.walls - 1 - row
            val leaning = (shape.lean.toFloat() * up / shape.walls).roundToInt()
            return ROOF_OVERHANG + 2 * lean + leaning
        }
        for (row in 0 until shape.walls) {
            val left = shift(row)
            for (x in 0 until shape.width) out[left + x, wallTop + row] = if (x >= shape.width - 2) shade else wall
            // Two windows in the upper half, upright in the leaning wall; a door at the bottom.
            listOf(shape.width / 4 - 1, shape.width * 3 / 4 - 2).forEach { at ->
                if (row in WINDOW_ROWS) {
                    out[shift(WINDOW_ROWS.first) + at, wallTop + row] = window
                    out[shift(WINDOW_ROWS.first) + at + 1, wallTop + row] = window
                }
            }
            if (row >= shape.walls - DOOR) {
                out[left + shape.width / 2 - 1, wallTop + row] = door
                out[left + shape.width / 2, wallTop + row] = door
            }
        }
        // The roof, its tip pushed further than the walls lean.
        val left = shift(0)
        val tip = left + shape.width / 2 + shape.lean / 2
        for (row in 0 until shape.roof) {
            val half = (shape.width / 2 + ROOF_OVERHANG) * (row + 1) / shape.roof
            for (x in tip - half..tip + half) out[x, CHIMNEY + row] = roof
        }
        val chimneyX = (tip + shape.width / 4).coerceAtMost(pictureWidth - 3)
        val chimneyY = shape.roof / 2
        for (y in chimneyY until CHIMNEY + shape.roof / 2 + 1) {
            out[chimneyX, y] = shade
            out[chimneyX + 1, y] = shade
        }
        out[chimneyX - 1, chimneyY] = shade
        out[chimneyX + 2, chimneyY] = shade
        val x = (width * shape.at).roundToInt() - pictureWidth / 2
        return House(out, x, x + chimneyX, chimneyY)
    }

    /**
     * The tentacle, [reach] rows from its foot to its tip: thick at the foot, thin at the tip, curving the way it
     * sways (-1 left, 0 up, 1 right), its tip curled over when it waves. Suckers down its left side.
     */
    private fun drawTentacle(
        sway: Int,
        wave: Boolean,
    ): Picture {
        val out = Picture(TENTACLE_WIDTH, reach)
        val middle = TENTACLE_WIDTH / 2
        for (up in 0 until reach) {
            val t = up.toFloat() / (reach - 1)
            val half = TENTACLE_FOOT - (TENTACLE_FOOT - TENTACLE_TIP) * t
            var center = middle + sway * TENTACLE_BEND * t.pow(TENTACLE_CURVE)
            if (wave && t > CURL_FROM) center += (if (sway < 0) -1 else 1) * CURL * (t - CURL_FROM) / (1 - CURL_FROM)
            val left = (center - half).roundToInt()
            val right = (center + half).roundToInt() - 1
            val y = reach - 1 - up
            for (x in left..right) out[x, y] = if (x == right && right > left) bodyShade else body
            if (up % SUCKER_ROWS == 2 && right - left >= 2 && t < CURL_FROM) out[left + 1, y] = sucker
        }
        return out
    }

    override fun moving(
        step: Long,
        motion: BackdropMotion,
    ): List<PlacedPicture> =
        buildList {
            if (motion == BackdropMotion.Still) {
                // The world's picture: the tentacle half out between the first two houses.
                val picture = tentacle(sway = 1, wave = false)
                add(placed(picture, spots[houses.size], reach * STILL_OUT / 4))
                return@buildList
            }
            val lively = motion == BackdropMotion.Lively
            peeking(step, lively)?.let(::add)
            if (lively) smoke(step)
        }

    /** The tentacle of a cycle: hidden, rising, swaying (lively also waving), sinking, hidden again. */
    private fun peeking(
        step: Long,
        lively: Boolean,
    ): PlacedPicture? {
        val period = if (lively) LIVELY_PERIOD else CALM_PERIOD
        val cycle = step / period
        val along = (step % period).toInt()
        val sinkFrom = period - HIDDEN - RISE
        val out =
            when {
                along < HIDDEN -> return null
                along < HIDDEN + RISE -> reach * (along - HIDDEN + 1) / RISE
                along < sinkFrom -> reach
                along < period - HIDDEN -> reach * (period - HIDDEN - along) / RISE
                else -> return null
            }
        val swaying = along >= HIDDEN + RISE && along < sinkFrom
        val sway = if (swaying) SWAY[(along / SWAY_STEPS) % SWAY.size] else 0
        val waving = lively && swaying && (along - HIDDEN - RISE) / WAVE_STEPS % 2 == 1
        val spot = spots[hash(spots.size, cycle)]
        return placed(tentacle(if (waving && sway == 0) 1 else sway, waving), spot, out)
    }

    /** [picture] with its foot at column [x], [out] rows of it above the meadow's edge. */
    private fun placed(
        picture: Picture,
        x: Int,
        out: Int,
    ) = PlacedPicture(picture, x - picture.width / 2, meadow + 1 - out, HILLS_LAYER)

    /** Puffs of smoke rising from each chimney, drifting to the right and getting smaller. */
    private fun MutableList<PlacedPicture>.smoke(step: Long) {
        houses.forEachIndexed { i, house ->
            val since = step + i * PUFF_OFFSET
            repeat((PUFF_LIFE + PUFF_EVERY - 1) / PUFF_EVERY) { n ->
                val age = (since % PUFF_EVERY + n * PUFF_EVERY).toInt()
                if (age >= PUFF_LIFE || age > since) return@repeat
                val x = house.chimneyX + age / PUFF_DRIFT
                val y = meadow + HOUSE_SINK - house.picture.height + house.chimneyY - PUFF_RISE - age / PUFF_CLIMB
                add(PlacedPicture(if (age < PUFF_LIFE / 2) puff else puffSmall, x, y, HOUSES_LAYER))
            }
        }
    }

    /** A house's [width] and the rows of its [walls] and [roof]; its top leans by [lean]; it stands at [at]. */
    private class HouseShape(
        val at: Float,
        val width: Int,
        val walls: Int,
        val roof: Int,
        val lean: Int,
    )

    private companion object {
        const val LAND_SHARE = 0.26f
        const val MIN_LAND = 14
        const val MEADOW_SHARE = 4
        const val MIN_MEADOW = 6
        const val MEADOW_EDGE = 3
        const val MEADOW_WAVES = 3
        const val TUFTS = 9
        const val HILLS = 22
        const val NEAR_HILLS = 16
        const val HILL_WAVE = 5.0
        const val HILL_RIPPLE = 3.0
        const val FAR_HILL_RIPPLES = 5
        const val NEAR_HILL_RIPPLES = 3
        const val HILL_FADE = 10
        const val FAR_DRIFT = 14
        const val NEAR_DRIFT = 7
        const val BUSH_SPACE = 22
        const val BUSH_ROOM = 6
        const val FLOWERS = 6
        const val HOUSE_SINK = 2
        const val ROOF_OVERHANG = 2
        const val CHIMNEY = 4
        const val DOOR = 4
        const val TENTACLE_WIDTH = 20
        const val TENTACLE_FOOT = 4.2f
        const val TENTACLE_TIP = 1.3f
        const val TENTACLE_BEND = 5f
        const val TENTACLE_CURVE = 1.6f
        const val CURL_FROM = 0.78f
        const val CURL = 4f
        const val SUCKER_ROWS = 4
        const val REACH_SHARE = 0.6f
        const val MIN_REACH = 12
        const val MAX_REACH = 34
        const val STILL_OUT = 3
        const val CALM_PERIOD = 200
        const val LIVELY_PERIOD = 128
        const val HIDDEN = 24
        const val RISE = 12
        const val SWAY_STEPS = 6
        const val WAVE_STEPS = 8
        const val PUFF_EVERY = 20
        const val PUFF_LIFE = 36
        const val PUFF_OFFSET = 7
        const val PUFF_DRIFT = 6
        const val PUFF_CLIMB = 3
        const val PUFF_RISE = 3

        /** The tentacle rises behind the houses: over the hills, under the houses and the meadow. */
        const val HILLS_LAYER = 1
        const val HOUSES_LAYER = 2

        val SWAY = listOf(-1, 0, 1, 0)
        val WINDOW_ROWS = 2..4

        /** A round bush on the near hills. */
        val BUSH = listOf(".##.", "####", ".##.")
        val HOUSES =
            listOf(
                HouseShape(at = 0.17f, width = 16, walls = 15, roof = 7, lean = 2),
                HouseShape(at = 0.52f, width = 20, walls = 19, roof = 8, lean = -3),
                HouseShape(at = 0.85f, width = 14, walls = 13, roof = 6, lean = 2),
            )
    }
}

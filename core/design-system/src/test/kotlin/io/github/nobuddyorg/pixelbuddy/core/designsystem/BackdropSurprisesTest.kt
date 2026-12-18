package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Test
import java.util.IdentityHashMap
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The worlds' rare surprises (#332) as plain pixels: each comes only while lively, a few times an hour at most, and
 * not on small screens; asked for, one plays at once, whatever the motion, and ends by itself.
 */
class BackdropSurprisesTest {
    /** A phone's screen in world pixels: 411 × 891 dp at 1.5 dp a sky pixel, two sky pixels a world pixel. */
    private val phone = BackdropArea.of(274, 594)

    private fun art(
        world: BackdropWorld,
        sky: List<Color> = NightSky,
        area: BackdropArea = phone,
    ) = BackdropWorlds.art(world, area, BackdropTones(sky, dithering = true))

    /** A surprise: its world, its index there, and the pictures that show it is on. */
    private class Case(
        val world: BackdropWorld,
        val index: Int,
        val looks: (WorldArt) -> Collection<Picture>,
    ) {
        override fun toString() = "$world #$index"
    }

    /** The surprises the worlds had before (#332), now to be asked for too. */
    private val older =
        listOf(
            Case(BackdropWorld.PirateIsland, 0) { (it as PirateIsland).monkeyLooks },
            Case(BackdropWorld.Forest, 0) { (it as Forest).adventurerLooks },
            Case(BackdropWorld.MushroomLand, 0) { (it as MushroomLand).coinLooks + it.heroLooks },
            Case(BackdropWorld.ArabianNights, 0) { (it as ArabianNights).genieLooks },
        )

    /** The new surprises (#332). */
    private val added =
        listOf(
            Case(BackdropWorld.TentacleCartoon, 0) {
                (it as TentacleCartoon).toiletFlashLooks + it.toiletLook + it.toiletBolt
            },
            Case(BackdropWorld.NoirCity, 0) { (it as NoirCity).flyingCarLooks },
            Case(BackdropWorld.NoirCity, 1) { (it as NoirCity).skeletonLooks },
            Case(BackdropWorld.HauntedMansion, 0) { (it as HauntedMansion).meteorFlashLooks + it.meteorLook },
            Case(BackdropWorld.Mine, 0) { (it as Mine).critterLooks },
            Case(BackdropWorld.Mine, 1) { (it as Mine).dwarfLooks },
            Case(BackdropWorld.LavaCastle, 0) { (it as LavaCastle).princessLooks },
        )

    /** Whether [frame] shows any of [looks]. */
    private fun shows(
        frame: BackdropFrame,
        looks: Collection<Picture>,
    ) = frame.pictures.any { placed -> looks.any { it === placed.picture } }

    /** The frames of [case]'s surprise asked for at [START] in [art], with [motion]. */
    private fun played(
        art: WorldArt,
        case: Case,
        motion: BackdropMotion,
    ) = (0 until art.surpriseSteps(case.index)).map {
        art.frame(START + it, motion, BackdropSurprise(case.index, START))
    }

    @Test
    fun `the worlds with surprises have them on a phone, and the others none`() {
        val counts = (older + added).groupingBy { it.world }.eachCount()
        BackdropWorld.entries.forEach { world ->
            val art = art(world)
            assertEquals(counts[world] ?: 0, art.surprises, "$world")
            repeat(art.surprises) { assertTrue(art.surpriseSteps(it) > 0, "$world #$it") }
        }
    }

    @Test
    fun `asked for, a surprise plays at once whatever the motion, and ends by itself`() {
        (older + added).forEach { case ->
            val art = art(case.world)
            val looks = case.looks(art)
            BackdropMotion.entries.forEach { motion ->
                val frames = played(art, case, motion)
                // At once: within its first second.
                assertTrue(frames.take(STEPS_A_SECOND).any { shows(it, looks) }, "$case $motion")
                assertTrue(frames.count { shows(it, looks) } > frames.size / 2, "$case $motion")
                // Over, it is gone even if still asked for; the world's own surprise does not come while still.
                if (motion == BackdropMotion.Still) {
                    val after = START + art.surpriseSteps(case.index)
                    (after until after + STEPS_A_SECOND).forEach {
                        assertTrue(!shows(art.frame(it, motion, BackdropSurprise(case.index, START)), looks))
                    }
                }
            }
        }
    }

    @Test
    fun `a world without surprises, or asked for one it does not have, shows its frame as it is`() {
        BackdropWorld.entries.forEach { world ->
            val art = art(world)
            listOf(BackdropSurprise(art.surprises, START), BackdropSurprise(-1, START)).forEach { surprise ->
                listOf(START, START + 40).forEach { step ->
                    val plain = art.frame(step, BackdropMotion.Still)
                    val asked = art.frame(step, BackdropMotion.Still, surprise)
                    assertEquals(placed(plain), placed(asked), "$world at $step")
                }
            }
        }
    }

    @Test
    fun `the new surprises come only while lively, a few times an hour, briefly`() {
        added.forEach { case ->
            val art = art(case.world)
            val looks = case.looks(art)
            listOf(BackdropMotion.Still, BackdropMotion.Calm).forEach { motion ->
                assertTrue(RARE_STEPS.step(QUIET_EVERY).none { shows(art.frame(it, motion), looks) }, "$case $motion")
            }
            val seen = RARE_STEPS.map { shows(art.frame(it, BackdropMotion.Lively), looks) }
            val visits = seen.zipWithNext().count { (a, b) -> !a && b }
            assertTrue(visits in SURPRISE_VISITS, "$case: $visits visits")
            assertTrue(seen.count { it } < seen.size / RARE_SHARE, "$case: ${seen.count { it }} steps")
        }
    }

    @Test
    fun `the new surprises never come on small screens, not even asked for`() {
        listOf(BackdropArea(48, 104), BackdropArea(75, 90), BackdropArea(89, 104)).forEach { area ->
            added.map { it.world }.toSet().forEach { world ->
                val art = art(world, area = area)
                assertEquals(0, art.surprises, "$world on $area")
            }
            added.forEach { case ->
                val art = art(case.world, area = area)
                val looks = case.looks(art)
                assertTrue(RARE_STEPS.step(QUIET_EVERY).none { shows(art.frame(it, BackdropMotion.Lively), looks) })
                (0L until STEPS_A_MINUTE).forEach {
                    val frame = art.frame(START + it, BackdropMotion.Lively, BackdropSurprise(case.index, START))
                    assertTrue(!shows(frame, looks), "$case on $area")
                }
            }
        }
    }

    @Test
    fun `the new surprises stay in the lower half, over the quiet bottom, on any big screen`() {
        listOf(phone, BackdropArea.of(270, 585), BackdropArea(400, 300), BackdropArea(297, 137), BackdropArea(200, 180))
            .forEach { area ->
                added.forEach { case ->
                    val art = art(case.world, area = area)
                    val quiet = area.height - area.height * QUIET_PERCENT / 100
                    played(art, case, BackdropMotion.Lively).forEachIndexed { t, frame ->
                        frame.pictures.forEach {
                            val top = it.y + firstRow(it.picture)
                            assertTrue(top > area.height / 2, "$case on $area at $t: a picture reaches row $top")
                            assertTrue(it.y + it.picture.height <= quiet, "$case on $area at $t: ${it.y}")
                        }
                    }
                }
            }
    }

    @Test
    fun `each new surprise is drawn once and only placed, as dark as home's text needs under any sky`() {
        added.forEach { case ->
            listOf(NightSky, DaySky, PixelBuddyColors.Sky, MonoSky).forEach { sky ->
                val art = art(case.world, sky)
                val pictures = IdentityHashMap<Picture, Unit>()
                played(art, case, BackdropMotion.Lively).forEach { frame ->
                    frame.pictures.forEach { pictures[it.picture] = Unit }
                }
                val again = IdentityHashMap<Picture, Unit>()
                played(art, case, BackdropMotion.Lively).forEach { frame ->
                    frame.pictures.forEach { again[it.picture] = Unit }
                }
                assertEquals(pictures.keys, again.keys, "$case")
                val looks = case.looks(art)
                assertTrue(looks.size <= MAX_LOOKS, "$case: ${looks.size} looks")
                case.looks(art).flatMap { it.colors }.toSet().forEach { argb ->
                    assertTrue(
                        Color(argb).luminance() <= SkySprites.TEXT_SAFE_LUMINANCE + EPSILON,
                        "$case: ${Integer.toHexString(argb)}",
                    )
                }
            }
        }
    }

    @Test
    fun `the new surprises keep to the right, away from home's app names on the left`() {
        listOf(phone, BackdropArea.of(270, 585), BackdropArea(200, 180)).forEach { area ->
            added.forEach { case ->
                val art = art(case.world, area = area)
                val looks = case.looks(art)
                val middles =
                    played(art, case, BackdropMotion.Lively).flatMap { frame ->
                        frame.pictures
                            .filter { placed -> looks.any { it === placed.picture } }
                            .map { it.x + it.picture.width / 2 }
                    }
                val right = middles.count { it >= area.width * RIGHT_FROM }
                assertTrue(right >= middles.size * RIGHT_SHARE, "$case on $area: $right of ${middles.size}")
            }
        }
    }

    @Test
    fun `the toilet takes the tentacle's place, popping in and out with a flash`() {
        val art = art(BackdropWorld.TentacleCartoon) as TentacleCartoon
        val case = added.first { it.world == BackdropWorld.TentacleCartoon }
        val frames = played(art, case, BackdropMotion.Lively)
        val tentacles = art.frame(0, BackdropMotion.Still).pictures.size
        assertTrue(frames.first().pictures.any { it.picture === art.toiletBolt })
        assertTrue(frames.any { frame -> frame.pictures.any { it.picture === art.toiletLook } })
        // A flash as it comes and as it goes.
        val flashes = frames.map { frame -> frame.pictures.any { it.picture in art.toiletFlashLooks } }
        assertTrue(flashes.first() || flashes[1])
        assertTrue(flashes.takeLast(frames.size / 2).any { it })
        // It ends gone again.
        assertTrue(frames.last().pictures.none { it.picture === art.toiletLook })
        assertTrue(tentacles > 0)
    }

    @Test
    fun `in the noir city the flying car glides behind the towers and the skeleton strolls in and tips its hat`() {
        val art = art(BackdropWorld.NoirCity) as NoirCity
        val car =
            played(art, added.first { it.world == BackdropWorld.NoirCity && it.index == 0 }, BackdropMotion.Lively)
                .mapNotNull { frame -> frame.pictures.firstOrNull { it.picture in art.flyingCarLooks } }
        // In from the right and back out, behind the skyline's towers.
        assertTrue(car.map { it.x }.toSet().size > phone.width / 3)
        assertTrue(car.first().x >= phone.width - 2 && car.last().x >= phone.width - 2)
        assertTrue(car.all { it.after == NOIR_FAR })
        val skeleton =
            played(art, added.first { it.world == BackdropWorld.NoirCity && it.index == 1 }, BackdropMotion.Lively)
                .mapNotNull { frame -> frame.pictures.firstOrNull { it.picture in art.skeletonLooks } }
        assertTrue(skeleton.all { it.after == NOIR_STREET })
        assertTrue(skeleton.map { it.x }.toSet().size > phone.width / 3)
        // It stops a while, and tips its hat.
        val longest =
            skeleton
                .groupingBy { it.x }
                .eachCount()
                .values
                .max()
        assertTrue(longest >= STEPS_A_SECOND * 2, "$longest")
        assertTrue(skeleton.any { it.picture === art.skeletonLooks[3] })
    }

    @Test
    fun `the meteor falls behind the haunted mansion and flashes there`() {
        val art = art(BackdropWorld.HauntedMansion) as HauntedMansion
        val frames = played(art, added.first { it.world == BackdropWorld.HauntedMansion }, BackdropMotion.Lively)
        val meteor = frames.mapNotNull { frame -> frame.pictures.firstOrNull { it.picture === art.meteorLook } }
        assertTrue(meteor.size > 2)
        // Down and to the left, behind the hill and the mansion.
        assertTrue(meteor.zipWithNext().all { (a, b) -> b.y >= a.y && b.x <= a.x })
        assertTrue(meteor.last().y > meteor.first().y)
        assertTrue(meteor.all { it.after == HAUNTED_FAR })
        assertTrue(frames.any { frame -> frame.pictures.any { it.picture in art.meteorFlashLooks } })
    }

    @Test
    fun `in the mine the last critter floats down under its umbrella, and the dwarf walks out of the tunnel`() {
        val art = art(BackdropWorld.Mine) as Mine
        val critters =
            played(art, added.first { it.world == BackdropWorld.Mine && it.index == 0 }, BackdropMotion.Lively)
        val floating = critters.filter { frame -> frame.pictures.any { it.picture === art.critterLooks.last() } }
        assertTrue(floating.size > STEPS_A_SECOND)
        assertTrue(critters.any { frame -> frame.pictures.count { it.picture in art.critterLooks } >= 3 })
        val dwarf =
            played(art, added.first { it.world == BackdropWorld.Mine && it.index == 1 }, BackdropMotion.Lively)
                .mapNotNull { frame -> frame.pictures.firstOrNull { it.picture in art.dwarfLooks } }
        assertTrue(dwarf.map { it.x }.zipWithNext().all { (a, b) -> b >= a })
        assertTrue(dwarf.map { it.x }.toSet().size > phone.width / 3)
        // Dim in the tunnel first, then out in the open, raising his pick.
        val dim = art.dwarfLooks.drop(art.dwarfLooks.size / 2)
        assertTrue(dwarf.first().picture in dim && dwarf.last().picture !in dim)
        assertTrue(dwarf.any { it.picture === art.dwarfLooks[2] })
    }

    @Test
    fun `the princess waves from the lava castle's tower window`() {
        val art = art(BackdropWorld.LavaCastle) as LavaCastle
        val frames = played(art, added.first { it.world == BackdropWorld.LavaCastle }, BackdropMotion.Still)
        val (castleX, castleY) = art.castleAt
        val window = frames.map { frame -> frame.pictures.first { it.picture in art.princessLooks } }
        window.forEach {
            assertTrue(it.x in castleX until castleX + art.castlePicture.width)
            assertTrue(it.y in castleY until castleY + art.castlePicture.height)
        }
        // Her arm goes up and down a few times.
        val waves =
            window.zipWithNext().count { (a, b) ->
                a.picture !== b.picture && b.picture === art.princessLooks[2]
            }
        assertTrue(waves >= 3, "$waves")
    }

    /** Where [frame]'s pictures lie, each by itself. */
    private fun placed(frame: BackdropFrame) =
        frame.pictures.map { listOf(System.identityHashCode(it.picture), it.x, it.y, it.after) }

    private fun firstRow(picture: Picture) =
        picture.pixels.indexOfFirst { it != 0 }.let { if (it < 0) picture.height else it / picture.width }

    private companion object {
        val NightSky = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))
        val DaySky = listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF))
        val MonoSky = listOf(Color(0xFF101014), Color(0xFF26262E), Color(0xFF44444F), Color(0xFF6A6A78))

        /** When a surprise is asked for in these tests. */
        const val START = 1_000L

        /** An hour of a world, at eight steps a second; each surprise comes a few times in it, briefly. */
        val RARE_STEPS = 0L until 28_800L
        val SURPRISE_VISITS = 2..8
        const val RARE_SHARE = 20
        const val QUIET_EVERY = 7L
        const val STEPS_A_SECOND = 8
        const val STEPS_A_MINUTE = 480L

        /** The most looks one surprise is drawn in. */
        const val MAX_LOOKS = 16

        const val QUIET_PERCENT = 12

        /** The surprises keep to the right of this part of the width most of the time, away from the app names. */
        const val RIGHT_FROM = 0.4f
        const val RIGHT_SHARE = 0.75f
        const val EPSILON = 0.0005f

        /** The noir city's layers: the far skyline and the street; the haunted mansion's far hills. */
        const val NOIR_FAR = 0
        const val NOIR_STREET = 1
        const val HAUNTED_FAR = 0
    }
}

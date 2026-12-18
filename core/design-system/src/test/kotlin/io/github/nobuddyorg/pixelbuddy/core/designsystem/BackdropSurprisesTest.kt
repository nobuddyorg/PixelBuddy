package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Test
import java.util.IdentityHashMap
import kotlin.math.max
import kotlin.math.min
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
            Case(BackdropWorld.LavaCastle, 0) { (it as LavaCastle).landingLooks + it.fireLooks },
            Case(BackdropWorld.LavaCastle, 1) { (it as LavaCastle).princessLooks },
            Case(BackdropWorld.LavaCastle, 2) { (it as LavaCastle).leapLooks },
            Case(BackdropWorld.SunkenCity, 0) { (it as SunkenCity).diverLooks },
            Case(BackdropWorld.SunkenCity, 1) { (it as SunkenCity).chestLooks + it.glintLooks + it.gushLooks },
            Case(BackdropWorld.Desert, 0) { (it as Desert).mummyLooks },
            Case(BackdropWorld.Desert, 1) { (it as Desert).camelLooks },
            Case(BackdropWorld.SynthwaveHighway, 0) { (it as SynthwaveHighway).sportsCarLooks + it.lineLooks },
            Case(BackdropWorld.Space, 0) {
                (it as Space).shipLooks + it.boltLook + it.targetLook + it.pieceLooks + it.burstLooks
            },
            Case(BackdropWorld.Space, 1) { (it as Space).astronautLooks },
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
        // But the caravan: crossing the desert is the point of it, and it is rare, low under the names and dark.
        val crossing = added.filterNot { it.world == BackdropWorld.Desert && it.index == 1 }
        listOf(phone, BackdropArea.of(270, 585), BackdropArea(200, 180)).forEach { area ->
            crossing.forEach { case ->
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
    fun `in the mine every critter but the last is seen all the way down into the bucket, not gone in mid-air`() {
        val art = art(BackdropWorld.Mine) as Mine
        val falling = art.critterLooks[CRITTER_FALLING]
        val frames =
            played(art, added.first { it.world == BackdropWorld.Mine && it.index == 0 }, BackdropMotion.Lively)
        // Each step, the falling critters' rows and how many of their pixels show in the frame as drawn.
        val drops =
            frames.map { frame ->
                val whole = art.compose(frame)
                frame.pictures.filter { it.picture === falling }.associate { placed ->
                    val without = art.compose(BackdropFrame(frame.shifts, frame.pictures.filter { it !== placed }))
                    var shown = 0
                    for (y in 0 until placed.picture.height) {
                        for (x in 0 until placed.picture.width) {
                            if (whole[placed.x + x, placed.y + y] != without[placed.x + x, placed.y + y]) shown++
                        }
                    }
                    placed.y to shown
                }
            }
        // Follow each critter down: it stays on its row or drops one a step, and shows till it is gone behind the
        // bucket's front; only then is it no longer drawn.
        var falls = 0
        val lasting = mutableMapOf<Int, Int>()
        drops.forEachIndexed { t, now ->
            val next = drops.getOrElse(t + 1) { emptyMap() }
            now.forEach { (y, shown) ->
                val before = drops.getOrElse(t - 1) { emptyMap() }
                val since =
                    when {
                        y in before -> lasting.getValue(y)
                        y - 1 in before -> lasting.getValue(y - 1)
                        else -> 0
                    }
                if (since == 0) falls++
                lasting[y] = since + 1
                val goesOn = y in next || y + 1 in next
                if (goesOn) {
                    assertTrue(shown > 0, "a critter hidden at step $t on row $y before it reached the bucket")
                } else {
                    assertEquals(0, shown, "a critter gone at step $t on row $y while still in sight")
                    assertTrue(since + 1 > STEPS_A_SECOND, "a critter's drop lasts ${since + 1} steps")
                }
            }
        }
        assertEquals(CRITTERS - 1, falls)
    }

    @Test
    fun `the dragon flies in from the right, lands on the lava castle's tower, breathes fire and flies off`() {
        val case = added.first { it.world == BackdropWorld.LavaCastle && it.index == 0 }
        val art = art(BackdropWorld.LavaCastle) as LavaCastle
        val (castleX, castleY) = art.castleAt
        val frames = played(art, case, BackdropMotion.Still)
        val dragon = frames.map { frame -> frame.pictures.single { it.picture in art.landingLooks } }
        // In at the right edge and off at it again.
        assertTrue(dragon.first().x >= phone.width - 2 && dragon.last().x >= phone.width - 2)
        // Perched a while on the tower: its feet on the battlements, the tower's stone under them.
        val flying = LANDING_FLYING
        val perched = listOf(art.landingLooks[flying], art.landingLooks[flying * 2 + 1])
        val sitting = dragon.filter { it.picture in perched }
        assertTrue(sitting.size >= STEPS_A_SECOND * 3, "${sitting.size}")
        sitting.forEach {
            val feet = it.y + it.picture.height - 1
            assertEquals(castleY + TOWER_TOP, feet)
            val stone =
                (0 until it.picture.width).count { x ->
                    val under = art.castlePicture[it.x + x - castleX, feet + 1 - castleY]
                    it.picture[x, it.picture.height - 1] != 0 && under != 0
                }
            assertTrue(stone >= 2, "$stone")
        }
        // About as wide as the tower, its tail and head over the sides.
        assertTrue(perched[0].width in TOWER_WIDE..TOWER_WIDE * 3, "${perched[0].width}")
        // Its fire: a short burst out to the right of its snout, while it sits facing right.
        val fires =
            frames.indices.mapNotNull { i ->
                frames[i].pictures.firstOrNull { it.picture in art.fireLooks }?.let { i to it }
            }
        assertTrue(fires.size in STEPS_A_SECOND..STEPS_A_SECOND * 3, "${fires.size}")
        fires.forEach { (i, fire) ->
            assertTrue(dragon[i].picture === perched[0] && fire.x >= dragon[i].x + dragon[i].picture.width - 1)
        }
        assertTrue(
            art.fireLooks
                .flatMap { it.colors }
                .toSet()
                .size >= 3,
        )
        // Dark at its edge, so it reads against the sky by day and by night.
        listOf(NightSky, DaySky, PixelBuddyColors.Sky).forEach { sky ->
            val lit = art(BackdropWorld.LavaCastle, sky) as LavaCastle
            val stops = sky.map { it.toArgb() }.toIntArray()
            played(lit, case, BackdropMotion.Still).forEach { frame ->
                val placed = frame.pictures.single { it.picture in lit.landingLooks }
                val look = placed.picture
                val edges =
                    (0 until look.height).flatMap { y -> (0 until look.width).map { x -> x to y } }.filter { (x, y) ->
                        look[x, y] != 0 &&
                            EDGES.any { (dx, dy) ->
                                val inside = x + dx in 0 until look.width && y + dy in 0 until look.height
                                inside && look[x + dx, y + dy] == 0
                            }
                    }
                edges.forEach { (x, y) ->
                    val behind = Dither.interpolate(stops, (placed.y + y).toFloat() / phone.height)
                    assertTrue(lightness(behind) - lightness(look[x, y]) >= SKY_CONTRAST, "$sky: $x, $y")
                }
            }
        }
    }

    @Test
    fun `the lava castle's tiny princess comes up onto the tower, waves and goes down again`() {
        val art = art(BackdropWorld.LavaCastle) as LavaCastle
        val (castleX, castleY) = art.castleAt
        val case = added.first { it.world == BackdropWorld.LavaCastle && it.index == 1 }
        val frames = played(art, case, BackdropMotion.Still)
        val princess = frames.map { frame -> frame.pictures.single { it.picture in art.princessLooks } }
        // On the tower's battlements, all the way.
        princess.forEach {
            assertEquals(castleY + TOWER_TOP, it.y + it.picture.height - 1)
            assertTrue(it.x >= castleX + TOWER_LEFT && it.x + it.picture.width <= castleX + TOWER_LEFT + TOWER_WIDE + 1)
        }
        // Small, to the castle's scale: no taller than the tower's top above its window.
        assertTrue(art.princessLooks.all { it.height <= PRINCESS_TALLEST })
        // Up a row at a time, down the same way.
        val tall = princess.map { it.picture.height }
        assertTrue(tall.first() == 1 && tall.last() == 1)
        assertTrue(tall.take(tall.indexOf(tall.max()) + 1).zipWithNext().all { (a, b) -> b >= a })
        // Her arm goes up and out many times.
        val waves =
            princess.zipWithNext().count { (a, b) -> a.picture !== b.picture && b.picture === art.princessLooks[1] }
        assertTrue(waves >= 5, "$waves")
    }

    @Test
    fun `a blob of lava leaps out of the lake in an arc and splashes back, low and on the right`() {
        val art = art(BackdropWorld.LavaCastle) as LavaCastle
        val case = added.first { it.world == BackdropWorld.LavaCastle && it.index == 2 }
        val frames = played(art, case, BackdropMotion.Still)
        val blob = frames.map { frame -> frame.pictures.single { it.picture in art.leapLooks } }
        val feet = blob.map { it.y + it.picture.height - 1 }
        // Out of the lake and back into it, further right; up and down again, never into the names' rows.
        assertTrue(feet.first() == feet.last() && feet.first() in art.lake)
        assertTrue(blob.last().x > blob.first().x)
        val top = blob.minOf { it.y }
        assertTrue(top < feet.first() - LEAP_LEAST && top > phone.height * NAMES_END, "$top")
        assertTrue(blob.all { it.x >= phone.width * RIGHT_FROM })
        // Seen as it leaps, in front of the crag: most of it shows in the frame.
        val shown = art.compose(frames[frames.size / 2])
        val middle = blob[blob.size / 2]
        val look = middle.picture
        val pixels = (0 until look.height).flatMap { y -> (0 until look.width).map { x -> x to y } }
        val seen = pixels.count { (x, y) -> look[x, y] != 0 && shown[middle.x + x, middle.y + y] == look[x, y] }
        assertTrue(seen > look.pixels.count { it != 0 } / 2, "$seen")
    }

    @Test
    fun `in the sunken city the diver walks in on the sand, turns to us and back, and the chest lets out bubbles`() {
        val art = art(BackdropWorld.SunkenCity) as SunkenCity
        val diver =
            played(art, added.first { it.world == BackdropWorld.SunkenCity && it.index == 0 }, BackdropMotion.Lively)
                .mapNotNull { frame -> frame.pictures.firstOrNull { it.picture in art.diverLooks } }
        // In from the right and back out, its boots on the sand all the way.
        assertTrue(diver.first().x >= phone.width - 2 && diver.last().x >= phone.width - 2)
        assertTrue(diver.map { it.x }.toSet().size > phone.width / 4)
        diver.forEach { placed ->
            val feet = placed.y + placed.picture.height - 1
            val sand =
                (placed.x + 1 until placed.x + placed.picture.width - 1).mapNotNull {
                    art.floorTop.getOrNull(
                        it,
                    )
                }
            if (sand.isNotEmpty()) assertTrue(feet in sand.min()..sand.max(), "${placed.x}: $feet")
        }
        // It stops a while, facing us.
        val facing = diver.filter { it.picture === art.diverLooks[2] }
        assertTrue(facing.size >= STEPS_A_SECOND * 2 && facing.map { it.x }.toSet().size == 1)
        val (chestX, chestY) = art.chestAt!!
        val chest =
            played(art, added.first { it.world == BackdropWorld.SunkenCity && it.index == 1 }, BackdropMotion.Still)
        val lid = chest.mapNotNull { frame -> frame.pictures.firstOrNull { it.picture in art.chestLooks } }
        assertTrue(lid.all { it.x == chestX && it.y <= chestY } && lid.size == chest.size)
        // Its lid lifts, the gold glints, bubbles rise to the surface; at last the lid is shut, the bubbles gone.
        assertTrue(lid.count { it.y < chestY } > chest.size / 3)
        assertTrue(chest.any { frame -> frame.pictures.any { it.picture in art.glintLooks } })
        assertTrue(chest.any { frame -> frame.pictures.count { it.picture in art.gushLooks } >= 5 })
        assertTrue(chest.flatMap { it.pictures }.filter { it.picture in art.gushLooks }.all { it.y > art.surface })
        assertTrue(
            lid.last().picture === art.chestLooks[0] && chest.last().pictures.none { it.picture in art.gushLooks },
        )
    }

    @Test
    fun `in the desert the mummy peeks out of the big pyramid and waves`() {
        val art = art(BackdropWorld.Desert) as Desert
        val big = art.pyramids.indices.maxBy { art.pyramids[it].height }
        val (bigX, bigY) = art.pyramidsAt[big]
        val mummy =
            played(art, added.first { it.world == BackdropWorld.Desert && it.index == 0 }, BackdropMotion.Still)
                .map { frame -> frame.pictures.first { it.picture in art.mummyLooks } }
        // Its doorway on the big pyramid's face, over the ridge; it opens, the mummy waves, and it shuts again.
        mummy.forEach {
            assertTrue(it.x in bigX until bigX + art.pyramids[big].width && it.y in bigY until art.horizon)
            assertTrue(it.after == DESERT_FAR)
        }
        assertTrue(mummy.first().picture === art.mummyLooks[0] && mummy.last().picture === art.mummyLooks[0])
        assertTrue(mummy.count { it.picture === art.mummyLooks[6] } >= STEPS_A_SECOND)
    }

    @Test
    fun `the desert's caravan walks steadily across the whole width on the nearest sand, and off the left edge`() {
        val art = art(BackdropWorld.Desert) as Desert
        val case = added.first { it.world == BackdropWorld.Desert && it.index == 1 }
        val frames = played(art, case, BackdropMotion.Lively)
        val camels = frames.map { frame -> frame.pictures.filter { it.picture in art.camelLooks } }
        // Low, on the flat sand at the foot of all the dunes, over the quiet bottom.
        assertTrue(art.camelFeet in art.ground until art.quiet, "${art.camelFeet}")
        assertTrue(art.camelFeet > art.horizon + (art.quiet - art.horizon) * 3 / 4)
        assertTrue((0 until phone.width).all { art.nearLand[it, art.camelFeet + 1] != 0 })
        camels.flatten().forEach { assertEquals(art.camelFeet, it.y + it.picture.height - 1) }
        // Each camel drawn on every step from the right edge until it is wholly past the left one: followed step by
        // step, it moves a column left or none, comes in at the right edge and is last seen just inside the left.
        val tracks = mutableListOf<MutableList<Pair<Int, PlacedPicture>>>()
        camels.forEachIndexed { t, now ->
            now.forEach { camel ->
                val track = tracks.firstOrNull { it.last().first == t - 1 && it.last().second.x - camel.x in 0..1 }
                if (track == null) {
                    assertTrue(camel.x >= phone.width - 1, "a camel shows up at ${camel.x}, step $t")
                    tracks += mutableListOf(t to camel)
                } else {
                    track += t to camel
                }
            }
        }
        assertEquals(CAMELS, tracks.size)
        tracks.forEach { track ->
            val last = track.last().second
            assertTrue(last.x + last.picture.width - 1 <= 0, "gone at ${last.x}")
            // Steadily: a column every so many steps, its legs changing as it steps and only then.
            val moves = track.zipWithNext().filter { (a, b) -> b.second.x < a.second.x }.map { it.second.first }
            assertEquals(
                1,
                moves
                    .zipWithNext()
                    .map { (a, b) -> b - a }
                    .toSet()
                    .size,
            )
            track.zipWithNext().forEach { (a, b) ->
                if (a.second.picture !== b.second.picture) assertTrue(b.second.x < a.second.x)
            }
            assertTrue(track.map { it.second.picture }.toSet().size == 2)
        }
        // Evenly apart.
        camels.filter { it.size > 1 }.forEach { now ->
            val gaps =
                now
                    .map { it.x }
                    .sorted()
                    .zipWithNext()
                    .map { (a, b) -> b - a }
                    .toSet()
            assertTrue(gaps.size == 1 && gaps.single() > art.camelLooks[0].width, "$gaps")
        }
        // The nearest of all: on the last layer, nothing placed over it, so no nearer sand could hide it; all of a
        // camel in sight shows in the frame.
        frames.forEachIndexed { t, frame ->
            camels[t].forEach { camel ->
                assertEquals(art.layers.size - 1, camel.after)
                val later = frame.pictures.drop(frame.pictures.indexOf(camel) + 1)
                assertTrue(later.none { it.after >= camel.after && overlap(it, camel) })
            }
            val shown = art.compose(frame)
            camels[t].forEach { camel ->
                for (y in 0 until camel.picture.height) {
                    for (x in 0 until camel.picture.width) {
                        val sx = camel.x + x
                        if (camel.picture[x, y] != 0 && sx in 0 until phone.width) {
                            assertEquals(camel.picture[x, y], shown[sx, camel.y + y])
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `on the synthwave highway the sports car races off up the right lane, its light line fading from its tail`() {
        val art = art(BackdropWorld.SynthwaveHighway) as SynthwaveHighway
        val frames = played(art, added.first { it.world == BackdropWorld.SynthwaveHighway }, BackdropMotion.Lively)
        val car = frames.map { frame -> frame.pictures.firstOrNull { it.picture in art.sportsCarLooks } }
        val raced = car.filterNotNull()
        // Its doors swung up first, then smaller and smaller up the right lane, towards the horizon.
        assertTrue(
            raced.first().picture === art.sportsCarLooks[0] && raced.any { it.picture === art.sportsCarLooks[1] },
        )
        val driving = raced.dropWhile { it.picture === art.sportsCarLooks[0] || it.picture === art.sportsCarLooks[1] }
        assertTrue(
            driving.zipWithNext().all { (a, b) ->
                b.y + b.picture.height <= a.y + a.picture.height && b.picture.width <= a.picture.width
            },
        )
        assertTrue(raced.all { it.after == HIGHWAY_NEAR && it.x + it.picture.width / 2 >= art.vanish })
        assertTrue(raced.last().y + raced.last().picture.height <= art.horizon + phone.height / 20)
        // Its line: on the road behind it, hanging after the car is gone, then shortening from the near end.
        val lines = frames.map { frame -> frame.pictures.filter { it.picture in art.lineLooks } }
        assertTrue(lines.flatten().all { it.after == HIGHWAY_NEAR && it.x >= art.vanish })
        val gone = car.indexOfLast { it != null } + 1
        assertTrue(lines[gone].isNotEmpty())
        val ends = lines.drop(gone).filter { it.isNotEmpty() }.map { line -> line.maxOf { it.y + it.picture.height } }
        assertTrue(ends.zipWithNext().all { (a, b) -> b <= a } && ends.last() < ends.first())
        assertTrue(lines.last().isEmpty() && car.last() == null)
        // The line's light is as dark as home's text needs, by day too.
        val day = art(BackdropWorld.SynthwaveHighway, DaySky) as SynthwaveHighway
        day.lineLooks.flatMap { it.colors }.forEach {
            assertTrue(Color(it).luminance() <= SkySprites.TEXT_SAFE_LUMINANCE + EPSILON)
        }
    }

    @Test
    fun `in space the ship shoots the rock to pieces and turns back, and the astronaut floats round the planet`() {
        val art = art(BackdropWorld.Space) as Space
        val frames =
            played(art, added.first { it.world == BackdropWorld.Space && it.index == 0 }, BackdropMotion.Lively)
        val ship = frames.mapNotNull { frame -> frame.pictures.firstOrNull { it.picture in art.shipLooks } }
        // In from the right facing left, holding, then back out to the right facing right.
        assertTrue(ship.first().picture in art.shipLooks.take(2) && ship.last().picture in art.shipLooks.drop(2))
        assertTrue(ship.first().x >= phone.width * 3 / 4 && ship.last().x >= phone.width - art.shipLooks[0].width)
        assertTrue(frames.count { frame -> frame.pictures.any { it.picture === art.boltLook } } >= 3)
        // The rock, then its burst and pieces, and no rock any more.
        val broken = frames.indexOfFirst { frame -> frame.pictures.any { it.picture in art.burstLooks } }
        assertTrue(
            broken > 0 && frames.take(broken).all { frame -> frame.pictures.any { it.picture === art.targetLook } },
        )
        assertTrue(frames.drop(broken).none { frame -> frame.pictures.any { it.picture === art.targetLook } })
        assertTrue(frames[broken + 2].pictures.count { it.picture in art.pieceLooks } >= 4)
        val astronaut =
            played(art, added.first { it.world == BackdropWorld.Space && it.index == 1 }, BackdropMotion.Lively)
                .map { frame -> frame.pictures.first { it.picture in art.astronautLooks } }
        // Tumbling through all its looks; in front of the planet and behind it, from behind it and back.
        assertEquals(art.astronautLooks.size, astronaut.map { it.picture }.toSet().size)
        assertTrue(astronaut.any { it.after == SPACE_PLANET } && astronaut.any { it.after == SPACE_STARS })
        assertTrue(astronaut.first().after == SPACE_STARS && astronaut.last().after == SPACE_STARS)
    }

    /** Where [frame]'s pictures lie, each by itself. */
    private fun placed(frame: BackdropFrame) =
        frame.pictures.map { listOf(System.identityHashCode(it.picture), it.x, it.y, it.after) }

    /** The lightness (CIE L*, 0 to 100) of [argb], as the eye sees it. */
    private fun lightness(argb: Int): Float {
        val y = Color(argb).luminance()
        return if (y > LSTAR_KNEE) 116f * Math.cbrt(y.toDouble()).toFloat() - 16f else LSTAR_SLOPE * y
    }

    /** Whether [a] and [b] cover a pixel in common. */
    private fun overlap(
        a: PlacedPicture,
        b: PlacedPicture,
    ): Boolean {
        val xs = max(a.x, b.x) until min(a.x + a.picture.width, b.x + b.picture.width)
        val ys = max(a.y, b.y) until min(a.y + a.picture.height, b.y + b.picture.height)
        return xs.any { x -> ys.any { y -> a.picture[x - a.x, y - a.y] != 0 && b.picture[x - b.x, y - b.y] != 0 } }
    }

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

        /** The most looks one surprise is drawn in: the highway's light line has a look for each run of rows. */
        const val MAX_LOOKS = 32

        const val QUIET_PERCENT = 12

        /** The mine's critters: how many march, and the look of one dropping; the desert's camels. */
        const val CRITTERS = 4
        const val CRITTER_FALLING = 2
        const val CAMELS = 4

        /**
         * The lava castle: its dragon's looks flying one way; its tower's battlements row, left column and width; its
         * princess's height at most; how many rows its lava leaps at least; how far down home's app names reach; how
         * much darker (L*) the dragon's edge is than the sky; the neighbours of a pixel; how L* is worked out.
         */
        const val LANDING_FLYING = 3
        const val TOWER_TOP = 4
        const val TOWER_LEFT = 21
        const val TOWER_WIDE = 7
        const val PRINCESS_TALLEST = 5
        const val LEAP_LEAST = 6
        const val NAMES_END = 0.78f
        const val SKY_CONTRAST = 12f
        val EDGES = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)
        const val LSTAR_KNEE = 0.008856f
        const val LSTAR_SLOPE = 903.3f

        /** The surprises keep to the right of this part of the width most of the time, away from the app names. */
        const val RIGHT_FROM = 0.4f
        const val RIGHT_SHARE = 0.75f
        const val EPSILON = 0.0005f

        /** The noir city's layers: the far skyline and the street; the haunted mansion's far hills. */
        const val NOIR_FAR = 0
        const val NOIR_STREET = 1
        const val HAUNTED_FAR = 0

        /** The desert's far land; the highway's near land with the road; space's stars and its planet. */
        const val DESERT_FAR = 0
        const val HIGHWAY_NEAR = 1
        const val SPACE_STARS = 1
        const val SPACE_PLANET = 2
    }
}

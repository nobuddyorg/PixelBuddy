package io.github.nobuddyorg.pixelbuddy.core.designsystem

import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Which sprites the moving sky (#81) shows, and where: without drawing. */
class SkyMotionTest {
    /** An S24 in sky pixels: 1080 × 2340 screen pixels in blocks of 4, the status bar's 14 rows kept free. */
    private val area = SkyArea(width = 270, height = 585, top = 14, moonBand = 21)
    private val night = SkyScene(time = SkyTime.Night, seed = 7)

    private fun frame(
        scene: SkyScene,
        step: Long = 0,
        still: Boolean = false,
    ) = SkyMotion.frame(scene, step, area, still).sprites

    /** Every kind of sprite [scene] shows in [steps]. */
    private fun seen(
        scene: SkyScene,
        steps: LongProgression = 0L until 50_000L,
    ): Set<SkySprite> = steps.flatMapTo(HashSet()) { step -> frame(scene, step).map { it.sprite } }

    private val clouds = setOf(SkySprite.LargeCloud, SkySprite.MediumCloud, SkySprite.SmallCloud)

    /** The groups only a lively sky shows, switched off: what the first step of #81 showed. */
    private fun SkyScene.firstGroups() = copy(birds = false, ufo = false, weatherEffects = false, seasons = false)

    /** The night sky's own lively sprites. */
    private val nightSprites =
        setOf(SkySprite.Star, SkySprite.Moon, SkySprite.ShootingStar, SkySprite.Satellite) + clouds

    @Test
    fun `calm shows clouds, stars and the moon, never a shooting star or a satellite`() {
        assertEquals(setOf(SkyElement.Clouds, SkyElement.Stars, SkyElement.Moon), SkyMotion.elements(night))
        assertEquals(
            setOf(SkySprite.Star, SkySprite.Moon, SkySprite.LargeCloud, SkySprite.MediumCloud),
            seen(night),
        )
    }

    @Test
    fun `lively adds a third cloud and, at night, shooting stars and a satellite`() {
        val lively = night.copy(lively = true).firstGroups()

        assertEquals(
            setOf(SkyElement.Clouds, SkyElement.Stars, SkyElement.Moon, SkyElement.ShootingStar, SkyElement.Satellite),
            SkyMotion.elements(lively),
        )
        assertEquals(nightSprites, seen(lively, 0L until 100_000L))
        assertEquals(3, frame(lively).count { it.sprite in clouds })
        // Not by day.
        assertEquals(setOf(SkyElement.Clouds), SkyMotion.elements(lively.copy(time = SkyTime.Day)))
    }

    @Test
    fun `no stars or moon by day, only a few dim stars at dawn and dusk`() {
        assertEquals(clouds - SkySprite.SmallCloud, seen(night.copy(time = SkyTime.Day), 0L until 2_000L))
        listOf(SkyTime.Dawn, SkyTime.Dusk).forEach { time ->
            val twilight = night.copy(time = time, lively = true).firstGroups()
            assertEquals(setOf(SkyElement.Clouds, SkyElement.Stars), SkyMotion.elements(twilight))
            (0L until 200L).forEach { step ->
                val stars = frame(twilight, step).filter { it.sprite == SkySprite.Star }
                assertTrue(stars.size in 1..8, "$time: ${stars.size} stars")
                assertTrue(stars.all { it.level == 0 }, "$time: twinkling")
            }
        }
    }

    @Test
    fun `turned off groups leave their sprites out`() {
        assertEquals(setOf(SkySprite.Star, SkySprite.Moon), seen(night.copy(clouds = false), 0L until 2_000L))
        val noNightSky = night.copy(nightSky = false, lively = true).firstGroups()
        assertEquals(setOf(SkyElement.Clouds), SkyMotion.elements(noNightSky))
        assertEquals(setOf(SkySprite.LargeCloud, SkySprite.MediumCloud, SkySprite.SmallCloud), seen(noNightSky))
        assertEquals(emptyList(), frame(night.copy(clouds = false, nightSky = false)))
    }

    @Test
    fun `overcast weather hides the stars and the moon and brings more, greyer clouds`() {
        listOf(SkyWeather.Cloudy, SkyWeather.Fog, SkyWeather.Rain, SkyWeather.Snow, SkyWeather.Thunder).forEach {
            val overcast = night.copy(weather = it, lively = true)
            assertTrue(overcast.overcast)
            assertEquals(setOf(SkyElement.Clouds), SkyMotion.elements(overcast.firstGroups()), "$it")
            assertEquals(4, frame(night.copy(weather = it)).size, "$it, calm")
            assertEquals(5, frame(overcast).count { sprite -> sprite.sprite in clouds }, "$it, lively: at most 5")
        }
        // Sun and showers is no overcast sky: a cloud more, like partly cloudy.
        listOf(
            null,
            SkyWeather.Clear,
            SkyWeather.PartlyCloudy,
            SkyWeather.Showers,
        ).forEach { assertTrue(!night.copy(weather = it).overcast) }
        assertEquals(3, frame(night.copy(time = SkyTime.Day, weather = SkyWeather.Showers)).size)
    }

    @Test
    fun `partly cloudy halves the stars and adds a cloud`() {
        val clear = frame(night.copy(weather = SkyWeather.Clear))
        val partly = frame(night.copy(weather = SkyWeather.PartlyCloudy))

        assertEquals(24, clear.count { it.sprite == SkySprite.Star })
        assertEquals(12, partly.count { it.sprite == SkySprite.Star })
        assertEquals(40, frame(night.copy(lively = true)).count { it.sprite == SkySprite.Star })
        assertEquals(2, clear.count { it.sprite in clouds })
        assertEquals(3, partly.count { it.sprite in clouds })
        assertTrue(partly.any { it.sprite == SkySprite.Moon })
    }

    @Test
    fun `clouds move at most one sky pixel a step, the larger ones faster`() {
        val scene = night.copy(lively = true)
        val moved = HashMap<SkySprite, Int>()
        (0L until 600L).forEach { step ->
            val before = frame(scene, step).filter { it.sprite in clouds }
            val after = frame(scene, step + 1).filter { it.sprite in clouds }
            before.zip(after).forEach { (a, b) ->
                assertEquals(a.sprite, b.sprite)
                assertEquals(a.y, b.y, "clouds keep their row")
                // In on the left again once they left on the right.
                val dx = (b.x - a.x).mod(area.width + a.sprite.width)
                assertTrue(dx in 0..1, "${a.sprite} moved $dx at step $step")
                moved[a.sprite] = (moved[a.sprite] ?: 0) + dx
            }
        }
        assertEquals(200, moved[SkySprite.LargeCloud])
        assertEquals(120, moved[SkySprite.MediumCloud])
        assertEquals(75, moved[SkySprite.SmallCloud])
    }

    @Test
    fun `frames are the same for the same scene and step, other seeds start the clouds elsewhere`() {
        assertEquals(frame(night, 1234), frame(night, 1234))
        val other = frame(night.copy(seed = 8), 1234)
        assertNotEquals(frame(night, 1234).filter { it.sprite in clouds }, other.filter { it.sprite in clouds })
        // The stars stand in the same places every night.
        assertEquals(
            frame(night, 1234).filter { it.sprite == SkySprite.Star }.map { it.x to it.y },
            other.filter { it.sprite == SkySprite.Star }.map { it.x to it.y },
        )
    }

    @Test
    fun `nothing is drawn above the top, clouds stay in the upper 35 percent and stars in the upper half`() {
        val scenes =
            listOf(
                night.copy(lively = true, weather = SkyWeather.PartlyCloudy),
                night.copy(lively = true, time = SkyTime.Day, season = SkySeason.Autumn),
                night.copy(lively = true, time = SkyTime.Dusk, weather = SkyWeather.Thunder),
                night.copy(lively = true, season = SkySeason.Winter),
                night.copy(lively = true, time = SkyTime.Day, weather = SkyWeather.Snow),
            )
        scenes.forEach { scene ->
            (0L until 30_000L step 3).forEach { step ->
                frame(scene, step).forEach {
                    assertTrue(it.y >= area.top, "$it above the top")
                    val bottom = it.y + it.sprite.height
                    when (it.sprite) {
                        in clouds -> assertTrue(bottom <= area.height * 0.35f, "$it")
                        SkySprite.Star -> assertTrue(it.y < area.height / 2, "$it")
                        SkySprite.ShootingStar, SkySprite.Satellite -> assertTrue(it.y < area.height * 0.4f, "$it")
                        SkySprite.Bird -> assertTrue(bottom <= area.height * 0.4f, "$it")
                        SkySprite.Ufo, SkySprite.Beam -> assertTrue(bottom <= area.height * 0.3f, "$it")
                        SkySprite.Firefly -> assertTrue(it.y >= area.height / 2 && bottom <= area.height, "$it")
                        else -> assertTrue(bottom <= area.height + 1, "$it")
                    }
                    assertTrue(it.x + it.sprite.width >= 0 && it.x < area.width, "$it outside")
                }
            }
        }
    }

    @Test
    fun `the moon lies low in its strip at 84 percent of the width, in the look of its phase`() {
        val moon = frame(night.copy(moonPhase = 0.3f)).single { it.sprite == SkySprite.Moon }

        assertTrue(moon.y >= area.top && moon.y + SkySprites.MOON_SIZE <= area.top + area.moonBand, "$moon")
        assertEquals((area.width * 0.84f).roundToInt(), moon.x + SkySprites.MOON_SIZE / 2)
        assertEquals(area.top + (area.moonBand - SkySprites.MOON_SIZE) * 3 / 4, moon.y)
        assertEquals(5, moon.level)
        assertEquals(0, frame(night.copy(moonPhase = 0.99f)).single { it.sprite == SkySprite.Moon }.level)
        assertEquals(8, frame(night.copy(moonPhase = 0.5f)).single { it.sprite == SkySprite.Moon }.level)
    }

    @Test
    fun `in a narrow sky the moon keeps out of the column cut off at the right edge`() {
        // 40 dp at 420 dpi: 105 screen pixels, 26 whole sky pixels of 4 and a quarter of one.
        val narrow = SkyArea(width = 27, height = 27, moonBand = 27, visibleWidth = 26)

        fun moon(area: SkyArea) = SkyMotion.frame(night, 0, area).sprites.single { it.sprite == SkySprite.Moon }

        assertEquals(26, moon(narrow).x + SkySprites.MOON_SIZE)
        // A sky narrower than the moon doesn't push it off the left edge.
        assertEquals(0, moon(narrow.copy(width = 8, visibleWidth = 7)).x)
    }

    @Test
    fun `a still sky has only the moon and dim stars, the same at every step`() {
        val scene = night.copy(lively = true, weather = SkyWeather.PartlyCloudy)
        val still = frame(scene, 0, still = true)

        assertEquals(setOf(SkySprite.Star, SkySprite.Moon), still.map { it.sprite }.toSet())
        assertTrue(still.filter { it.sprite == SkySprite.Star }.all { it.level == 0 })
        (1L..20_000L step 97).forEach { assertEquals(still, frame(scene, it, still = true)) }
        // By day it is empty.
        assertEquals(emptyList(), frame(scene.copy(time = SkyTime.Day), 0, still = true))
    }

    @Test
    fun `at most one shooting star per window, flying for 12 steps from the upper sky`() {
        val scene = night.copy(lively = true)
        var shown = 0
        (0 until 40).forEach { window ->
            val steps =
                (window * 960L until (window + 1) * 960L).filter { step ->
                    frame(scene, step).any { it.sprite == SkySprite.ShootingStar && it.level == 0 }
                }
            if (steps.isNotEmpty()) {
                shown++
                assertEquals(SkyMotion.SHOOTING_STEPS, steps.size, "window $window")
                assertEquals((steps.first()..steps.last()).toList(), steps)
            }
        }
        assertTrue(shown in 10..30, "$shown shooting stars in 40 windows")
    }

    @Test
    fun `a shooting star has a head and a fading tail behind it`() {
        val scene = night.copy(lively = true)
        val step = (0L until 100_000L).first { s -> frame(scene, s).count { it.sprite == SkySprite.ShootingStar } == 5 }
        val star = frame(scene, step).filter { it.sprite == SkySprite.ShootingStar }

        assertEquals((0..SkyMotion.TAIL).toList(), star.map { it.level })
        // Neighbouring pixels: no gaps in the tail.
        star.zipWithNext().forEach { (a, b) -> assertEquals(1, kotlin.math.abs(a.x - b.x)) }
        val next = frame(scene, step + 1).filter { it.sprite == SkySprite.ShootingStar }
        assertEquals(3, kotlin.math.abs(next.first().x - star.first().x))
    }

    @Test
    fun `stars twinkle, each changing at most every 4 steps, and lively ones are bright for longer`() {
        fun levels(scene: SkyScene) =
            (0L until 400L).map { step -> frame(scene, step).filter { it.sprite == SkySprite.Star }.map { it.level } }

        val calm = levels(night)
        val lively = levels(night.copy(lively = true))
        listOf(calm, lively).forEach { frames ->
            frames.first().indices.forEach { star ->
                val changes = frames.indices.drop(1).filter { frames[it][star] != frames[it - 1][star] }
                changes.zipWithNext().forEach { (a, b) -> assertTrue(b - a >= 4, "star $star: steps $a and $b") }
            }
        }
        assertTrue(calm.flatten().toSet() == setOf(0, 1, 2))

        fun brightShare(frames: List<List<Int>>) = frames.flatten().count { it > 0 }.toFloat() / frames.flatten().size
        assertTrue(brightShare(lively) > brightShare(calm))
    }

    @Test
    fun `seasons are the meteorological ones, the other way round south of the equator`() {
        assertEquals(
            listOf(
                SkySeason.Winter,
                SkySeason.Winter,
                SkySeason.Spring,
                SkySeason.Spring,
                SkySeason.Spring,
                SkySeason.Summer,
                SkySeason.Summer,
                SkySeason.Summer,
                SkySeason.Autumn,
                SkySeason.Autumn,
                SkySeason.Autumn,
                SkySeason.Winter,
            ),
            (1..12).map { SkySeason.of(it, southern = false) },
        )
        assertEquals(SkySeason.Summer, SkySeason.of(1, southern = true))
        assertEquals(SkySeason.Autumn, SkySeason.of(4, southern = true))
        assertEquals(SkySeason.Winter, SkySeason.of(7, southern = true))
        assertEquals(SkySeason.Spring, SkySeason.of(10, southern = true))
        assertFailsWith<IllegalArgumentException> { SkySeason.of(13, southern = false) }
    }

    @Test
    fun `a step takes 125 ms, 250 ms when slow`() {
        assertEquals(125, SkyScene().stepMillis)
        assertEquals(250, SkyScene(slow = true).stepMillis)
    }

    @Test
    fun `a tiny sky still works`() {
        val tiny = SkyArea(width = 1, height = 1)
        val scene = night.copy(lively = true)

        (0L until 3_000L).forEach { SkyMotion.frame(scene, it, tiny) }
        assertTrue(SkyMotion.frame(scene, 0, tiny).sprites.isNotEmpty())
        // Every element, in a sky of a pixel and in one of a single row.
        listOf(tiny, SkyArea(width = 40, height = 1), SkyArea(width = 1, height = 40, top = 39)).forEach { area ->
            everyScene().forEach { lively ->
                (0L until 20_000L step 13).forEach { SkyMotion.frame(lively, it, area, ufoZip = it / 2) }
            }
        }
    }

    // Step 2: birds, passers-by, the saucer, the aurora, the weather and the seasons (#81)

    /** Every time of day, weather and season, lively, with the rain just stopped or not. */
    private fun everyScene(): List<SkyScene> =
        SkyTime.entries.flatMap { time ->
            (SkyWeather.entries + null).flatMap { weather ->
                SkySeason.entries.flatMap { season ->
                    listOf(false, true).map { stopped ->
                        SkyScene(time, weather = weather, season = season, lively = true, rainJustStopped = stopped)
                    }
                }
            }
        }

    private val firstStep =
        setOf(SkyElement.Clouds, SkyElement.Stars, SkyElement.Moon, SkyElement.ShootingStar, SkyElement.Satellite)

    @Test
    fun `calm never shows the groups only a lively sky has`() {
        everyScene().forEach { lively ->
            val calm = lively.copy(lively = false)
            assertTrue(firstStep.containsAll(SkyMotion.elements(calm)), "$calm")
        }
    }

    @Test
    fun `each lively group shows only with its switch, and at its time of day`() {
        val day = SkyScene(SkyTime.Day, lively = true, season = SkySeason.Spring, seed = 1)
        assertEquals(setOf(SkyElement.Clouds, SkyElement.Birds, SkyElement.PasserBy), SkyMotion.elements(day))
        assertEquals(setOf(SkyElement.Clouds), SkyMotion.elements(day.copy(birds = false)))
        listOf(SkyTime.Dawn, SkyTime.Dusk).forEach { time ->
            assertEquals(
                setOf(SkyElement.Clouds, SkyElement.Stars, SkyElement.Birds),
                SkyMotion.elements(day.copy(time = time)),
                "$time: birds, no passers-by",
            )
        }
        val spring = SkyScene(SkyTime.Night, lively = true, season = SkySeason.Spring, seed = 1)
        assertTrue(SkyElement.Ufo in SkyMotion.elements(spring))
        assertTrue(SkyElement.Ufo !in SkyMotion.elements(spring.copy(ufo = false)))
        assertTrue(SkyElement.Birds !in SkyMotion.elements(spring))
        // The saucer only at night.
        SkyTime.entries.filter { it != SkyTime.Night }.forEach {
            assertTrue(SkyElement.Ufo !in SkyMotion.elements(spring.copy(time = it)), "$it")
        }
        val rain = day.copy(weather = SkyWeather.Rain)
        assertTrue(SkyElement.Rain in SkyMotion.elements(rain))
        assertTrue(SkyElement.Rain !in SkyMotion.elements(rain.copy(weatherEffects = false)))
        val autumn = day.copy(season = SkySeason.Autumn)
        assertTrue(SkyElement.Leaves in SkyMotion.elements(autumn))
        assertTrue(SkyElement.Leaves !in SkyMotion.elements(autumn.copy(seasons = false)))
        val aurora = spring.copy(season = SkySeason.Winter, seed = (0..100).first { auroraNight(it) })
        assertTrue(SkyElement.Aurora in SkyMotion.elements(aurora))
        assertTrue(SkyElement.Aurora !in SkyMotion.elements(aurora.copy(nightSky = false)))
        assertTrue(SkyElement.Aurora !in SkyMotion.elements(aurora.copy(lively = false)))
        assertTrue(SkyElement.Aurora !in SkyMotion.elements(aurora.copy(weather = SkyWeather.Cloudy)))
    }

    private fun auroraNight(seed: Int) =
        SkyMotion.auroraNight(SkyScene(SkyTime.Night, lively = true, season = SkySeason.Winter, seed = seed))

    @Test
    fun `an aurora shows on a third of the winter nights and now and then on others`() {
        val winter = (0 until 3_000).count { auroraNight(it) }
        val summer =
            (0 until 3_000).count {
                SkyMotion.auroraNight(SkyScene(SkyTime.Night, season = SkySeason.Summer, seed = it))
            }

        assertTrue(winter in 900..1_100, "$winter winter nights of 3000")
        assertTrue(summer in 100..200, "$summer summer nights of 3000")
    }

    @Test
    fun `the aurora and the fog drift slowly round`() {
        val aurora = night.copy(lively = true, season = SkySeason.Winter, seed = (0..100).first { auroraNight(it) })
        val shifts = (0L until 3_000L).map { SkyMotion.frame(aurora, it, area).aurora!! }
        assertTrue(shifts.zipWithNext().all { (a, b) -> b == a || b == (a + 1) % area.width })
        assertEquals(3_000 / 16, shifts.zipWithNext().count { (a, b) -> a != b })
        val fog = night.copy(time = SkyTime.Day, lively = true, weather = SkyWeather.Fog)
        assertEquals(10, SkyMotion.frame(fog, 80, area).fog)
        assertEquals(null, SkyMotion.frame(fog.copy(weatherEffects = false), 80, area).fog)
        assertEquals(null, SkyMotion.frame(fog, 80, area, still = true).fog)
    }

    @Test
    fun `birds and passers-by keep out of rain and snow`() {
        listOf(SkyWeather.Rain, SkyWeather.Showers, SkyWeather.Thunder, SkyWeather.Snow).forEach { weather ->
            SkyTime.entries.forEach { time ->
                val wet = SkyMotion.elements(SkyScene(time, weather = weather, lively = true))
                assertTrue(SkyElement.Birds !in wet && SkyElement.PasserBy !in wet, "$time, $weather")
                assertTrue(SkyElement.Ufo !in wet && SkyElement.Leaves !in wet, "$time, $weather")
                assertTrue(SkyElement.Fireflies !in wet, "$time, $weather")
            }
        }
        // Fog and clouds don't keep them away.
        listOf(SkyWeather.Fog, SkyWeather.Cloudy).forEach {
            assertTrue(SkyElement.Birds in SkyMotion.elements(SkyScene(SkyTime.Day, weather = it, lively = true)))
        }
    }

    private val passersBy = setOf(SkySprite.Balloon, SkySprite.Blimp, SkySprite.PaperPlane)

    @Test
    fun `now and then a balloon, a blimp or a paper plane passes by day, never two at once`() {
        val day = SkyScene(SkyTime.Day, lively = true, seed = 4)
        val kinds = HashSet<SkySprite>()
        var passing = 0
        (0L until 400_000L step 5).forEach { step ->
            val shown = frame(day, step).filter { it.sprite in passersBy }
            assertTrue(shown.size <= 1, "step $step: $shown")
            shown.forEach { kinds += it.sprite }
            passing += shown.size
        }
        assertEquals(passersBy, kinds)
        // Rare: a few minutes in every quarter of an hour or so.
        assertTrue(passing in 2_000..30_000, "$passing of 80000 frames")
    }

    @Test
    fun `a balloon drifts a pixel every 6 steps and bobs, a paper plane is faster than a blimp`() {
        val day = SkyScene(SkyTime.Day, lively = true, seed = 4)

        fun moves(kind: SkySprite): List<Pair<Int, Int>> {
            val start = (0L until 1_000_000L step 5).first { s -> frame(day, s).any { it.sprite == kind } }
            return (start..start + 96)
                .map { step -> frame(day, step).single { it.sprite == kind } }
                .map { it.x to it.y }
        }
        val balloon = moves(SkySprite.Balloon)
        assertEquals(16, kotlin.math.abs(balloon.last().first - balloon.first().first))
        assertEquals(2, balloon.map { it.second }.toSet().size, "it bobs a pixel")
        assertEquals(24, kotlin.math.abs(moves(SkySprite.Blimp).let { it.last().first - it.first().first }))
        assertEquals(48, kotlin.math.abs(moves(SkySprite.PaperPlane).let { it.last().first - it.first().first }))
    }

    @Test
    fun `a flock of 3 to 5 birds flies a pixel a step, flapping every 2 steps`() {
        val day = SkyScene(SkyTime.Day, lively = true, seed = 9)
        val start = (0L until 100_000L).first { s -> frame(day, s).count { it.sprite == SkySprite.Bird } >= 3 } + 10
        val flock = frame(day, start).filter { it.sprite == SkySprite.Bird }
        val next = frame(day, start + 1).filter { it.sprite == SkySprite.Bird }

        assertTrue(flock.size in 3..5, "${flock.size} birds")
        flock.zip(next).forEach { (a, b) ->
            assertEquals(1, kotlin.math.abs(b.x - a.x))
            assertEquals(a.y, b.y)
        }
        val wings = (start until start + 9).map { s -> frame(day, s).first { it.sprite == SkySprite.Bird }.level }
        val flaps = wings.zipWithNext().map { (a, b) -> a != b }
        assertTrue(flaps.zipWithNext().none { (a, b) -> a && b }, "$wings: a flap lasts 2 steps")
        assertEquals(4, flaps.count { it }, "$wings")
    }

    @Test
    fun `the rainbow needs the sun and rain - sun and showers, or just after the rain`() {
        everyScene().forEach { scene ->
            val afterRain =
                scene.rainJustStopped && (scene.weather == SkyWeather.Clear || scene.weather == SkyWeather.PartlyCloudy)
            val expected = scene.time == SkyTime.Day && (scene.weather == SkyWeather.Showers || afterRain)
            assertEquals(expected, SkyElement.Rainbow in SkyMotion.elements(scene), "$scene")
        }
        // Never with a clear sky alone, never at night, never calm, never without its switch.
        val clear = SkyScene(SkyTime.Day, weather = SkyWeather.Clear, lively = true)
        assertTrue(SkyElement.Rainbow !in SkyMotion.elements(clear))
        val stopped = clear.copy(rainJustStopped = true)
        assertTrue(SkyElement.Rainbow in SkyMotion.elements(stopped))
        assertTrue(SkyElement.Rainbow !in SkyMotion.elements(stopped.copy(time = SkyTime.Night)))
        assertTrue(SkyElement.Rainbow !in SkyMotion.elements(stopped.copy(lively = false)))
        assertTrue(SkyElement.Rainbow !in SkyMotion.elements(stopped.copy(weatherEffects = false)))
        assertEquals(SkyMotion.RAINBOW_LEVELS, SkyMotion.frame(stopped, 500, area).rainbow)
        assertEquals(0, SkyMotion.frame(clear, 500, area).rainbow)
    }

    @Test
    fun `the rainbow fades in and out over 40 steps and turns back without a jump`() {
        val levels = (100L..140L).map { SkyMotion.rainbowLevel(on = true, since = 100, step = it) }
        assertEquals(0, levels.first())
        assertEquals(SkyMotion.RAINBOW_LEVELS, levels.last())
        assertEquals(levels.sorted(), levels)
        // It doesn't move: the same at every step once in.
        assertEquals(SkyMotion.RAINBOW_LEVELS, SkyMotion.rainbowLevel(on = true, since = 100, step = 9_000))
        assertEquals(0, SkyMotion.rainbowLevel(on = false, since = 100, step = 140))

        // Gone again half way in: it fades out from where it was.
        val turned = SkyMotion.rainbowTurn(since = 100, step = 120)
        assertEquals(
            SkyMotion.rainbowLevel(on = true, since = 100, step = 120),
            SkyMotion.rainbowLevel(on = false, since = turned, step = 120),
        )
        assertEquals(0, SkyMotion.rainbowLevel(on = false, since = turned, step = 140))
        // Each level lasts 5 steps: brightness changes slowly.
        val fade = (0L..40L).map { SkyMotion.rainbowLevel(on = true, since = 0, step = it) }
        assertTrue(fade.zipWithNext().count { (a, b) -> a != b } == SkyMotion.RAINBOW_LEVELS)
    }

    @Test
    fun `the sky remembers when the rainbow's weather came and went`() {
        val state = MovingSkyState()
        val rainbow = SkyScene(SkyTime.Day, weather = SkyWeather.Showers, lively = true)
        val none = rainbow.copy(weather = SkyWeather.Cloudy)

        assertEquals(SkyMotion.LONG_AGO, state.rainbowSince(none, 50))
        assertEquals(500, state.rainbowSince(rainbow, 500))
        assertEquals(500, state.rainbowSince(rainbow, 520))
        val since = state.rainbowSince(none, 520)
        assertEquals(SkyMotion.RAINBOW_LEVELS / 2, SkyMotion.rainbowLevel(on = false, since = since, step = 520))
    }

    @Test
    fun `rain falls 2 pixels a step on a slant, snow a pixel every 2 steps`() {
        val rain = SkyScene(SkyTime.Day, weather = SkyWeather.Rain, lively = true)
        val drops = frame(rain, 1_000).filter { it.sprite == SkySprite.Raindrop }
        val later = frame(rain, 1_004).filter { it.sprite == SkySprite.Raindrop }
        assertEquals(SkyMotion.RAIN_DROPS, drops.size)
        drops.zip(later).filter { (a, b) -> b.y > a.y }.forEach { (a, b) ->
            assertEquals(8, b.y - a.y)
            assertEquals(2, (b.x - a.x).mod(area.width), "a pixel across for 4 down")
        }
        val snow = SkyScene(SkyTime.Day, weather = SkyWeather.Snow, lively = true)
        val flakes = frame(snow, 1_000).filter { it.sprite == SkySprite.Snowflake }
        assertEquals(SkyMotion.WEATHER_FLAKES, flakes.size)
        frame(snow, 1_002).filter { it.sprite == SkySprite.Snowflake }.zip(flakes).forEach { (b, a) ->
            assertTrue(b.y - a.y in 0..1 || b.y < a.y, "$a to $b")
            assertTrue(kotlin.math.abs(b.x - a.x) <= 1 || b.y < a.y, "$a to $b: sways a pixel")
        }
        // Thunder brings rain too.
        assertEquals(
            SkyMotion.RAIN_DROPS,
            frame(rain.copy(weather = SkyWeather.Thunder), 5).count { it.sprite == SkySprite.Raindrop },
        )
    }

    @Test
    fun `seasonal snow only while the sky knows no weather, leaves in autumn by day, fireflies on summer evenings`() {
        val winter = SkyScene(SkyTime.Night, season = SkySeason.Winter, lively = true)
        assertEquals(SkyMotion.SEASON_FLAKES, frame(winter, 10).count { it.sprite == SkySprite.Snowflake })
        // The real weather wins: none with clear weather, the weather's own with snow.
        assertEquals(0, frame(winter.copy(weather = SkyWeather.Clear), 10).count { it.sprite == SkySprite.Snowflake })
        assertEquals(
            SkyMotion.WEATHER_FLAKES,
            frame(winter.copy(weather = SkyWeather.Snow), 10).count { it.sprite == SkySprite.Snowflake },
        )

        SkyTime.entries.forEach { time ->
            val autumn = SkyMotion.elements(SkyScene(time, season = SkySeason.Autumn, lively = true))
            assertEquals(time != SkyTime.Night, SkyElement.Leaves in autumn, "$time")
            val summer = SkyMotion.elements(SkyScene(time, season = SkySeason.Summer, lively = true))
            assertEquals(time == SkyTime.Dusk || time == SkyTime.Night, SkyElement.Fireflies in summer, "$time")
            SkySeason.entries.filter { it != SkySeason.Summer }.forEach { season ->
                assertTrue(SkyElement.Fireflies !in SkyMotion.elements(SkyScene(time, season = season, lively = true)))
            }
        }
        val leaves = frame(SkyScene(SkyTime.Day, season = SkySeason.Autumn, lively = true), 100)
        assertTrue(leaves.count { it.sprite == SkySprite.Leaf } in 3..5)
    }

    @Test
    fun `fireflies glow up and down again over 4 steps each, in the lower half`() {
        val summer = SkyScene(SkyTime.Dusk, season = SkySeason.Summer, lively = true, seed = 3)
        val glows = (0L until 400L).map { step -> frame(summer, step).filter { it.sprite == SkySprite.Firefly } }
        assertTrue(glows.all { it.size <= 10 })
        assertTrue(glows.any { flies -> flies.any { it.level == 2 } })
        // A firefly is dim before and after it is bright: never from dark to bright at once.
        glows.zipWithNext().forEach { (before, after) ->
            after.filter { it.level == 2 }.forEach { bright ->
                assertTrue(
                    before.any { kotlin.math.abs(it.x - bright.x) <= 1 && kotlin.math.abs(it.y - bright.y) <= 1 },
                )
            }
        }
    }

    @Test
    fun `lightning flashes for 2 steps, at least 64 steps apart, never more than 2 changes a second`() {
        val storm = SkyScene(SkyTime.Night, weather = SkyWeather.Thunder, lively = true, seed = 11)
        val flashes = (0L until 100_000L).map { SkyMotion.frame(storm, it, area).flash }
        val starts = flashes.indices.filter { flashes[it] && (it == 0 || !flashes[it - 1]) && it < flashes.size - 3 }

        assertTrue(starts.size in 300..800, "${starts.size} flashes")
        starts.forEach { assertEquals(listOf(true, true, false), flashes.subList(it, it + 3)) }
        starts.zipWithNext().forEach { (a, b) -> assertTrue(b - a >= 64, "flashes at $a and $b") }
        // 8 steps are a second at the normal speed, 2 seconds when slow.
        val changes = flashes.zipWithNext().map { (a, b) -> a != b }
        changes.windowed(8).forEach { assertTrue(it.count { change -> change } <= 2) }
        assertTrue(SkySprites.FLASH_ALPHA <= 0.12f)
        // Only in a thunderstorm, with its switch, and never in a still sky.
        assertTrue((0L until 10_000L).none { SkyMotion.frame(storm.copy(weather = SkyWeather.Rain), it, area).flash })
        assertTrue((0L until 10_000L).none { SkyMotion.frame(storm.copy(weatherEffects = false), it, area).flash })
        assertTrue(starts.none { SkyMotion.frame(storm, it.toLong(), area, still = true).flash })
    }

    private val ufoNight = SkyScene(SkyTime.Night, lively = true, season = SkySeason.Spring, seed = 6)

    /** The first step at which the saucer is there and [condition] holds. */
    private fun saucerAt(condition: (Saucer) -> Boolean = { true }): Long =
        (0L until 2_000_000L).first { step -> SkyMotion.saucer(ufoNight, step, area)?.let(condition) == true }

    @Test
    fun `rarely at night a saucer glides across, hovers and its beam fades in and out`() {
        val start = saucerAt()
        val pass =
            generateSequence(start) { it + 1 }
                .map { SkyMotion.saucer(ufoNight, it, area) }
                .takeWhile { it != null }
                .map { it!! }
                .toList()
        // Across the whole sky, a pixel every 2 steps, plus its hover.
        assertEquals((area.width + 9) * 2 + 36, pass.size)
        pass.zipWithNext().forEach { (a, b) ->
            assertTrue(kotlin.math.abs(b.x - a.x) <= 1 && kotlin.math.abs(b.y - a.y) <= 1, "$a to $b")
        }
        val beam = pass.map { it.beam }.filter { it > 0 }
        assertEquals(listOf(1, 1, 2, 2) + List(28) { 3 } + listOf(2, 2, 1, 1), beam)
        assertTrue(pass.all { it.y >= area.top + area.moonBand && it.y + 4 + 8 <= area.height * 0.3f })
        // The lights take turns every 4 steps.
        assertEquals(setOf(0, 1), pass.map { it.lights }.toSet())
        // Rare: in about a third of the windows of 15 minutes.
        val passes =
            (0 until 300).count { k ->
                (0L until 7_200L step 100).any { SkyMotion.saucer(ufoNight, k * 7_200L + it, area) != null }
            }
        assertTrue(passes in 70..130, "$passes passes")
    }

    @Test
    fun `tapped, the saucer zips away up and across and is gone`() {
        val tapped = saucerAt { !it.zipping && it.beam == 0 && it.x in 20..100 }
        val before = SkyMotion.saucer(ufoNight, tapped, area)!!
        val zip =
            generateSequence(tapped) { it + 1 }
                .map { SkyMotion.saucer(ufoNight, it, area, zip = tapped) }
                .takeWhile { it != null }
                .map { it!! }
                .toList()

        assertTrue(zip.all { it.zipping && it.beam == 0 })
        assertEquals(before.x to before.y, zip.first().x to zip.first().y)
        zip.zipWithNext().forEach { (a, b) ->
            assertEquals(SkyMotion.ZIP_ACROSS, kotlin.math.abs(b.x - a.x))
            assertEquals(-SkyMotion.ZIP_UP, b.y - a.y)
        }
        assertTrue(zip.size < 40, "gone after ${zip.size} steps")
        assertTrue(zip.all { it.y >= area.top })
        // It doesn't come back in this pass, and a tap long before doesn't send it away.
        assertEquals(null, SkyMotion.saucer(ufoNight, tapped + zip.size + 100, area, zip = tapped))
        assertEquals(before, SkyMotion.saucer(ufoNight, tapped, area, zip = tapped - 100_000))
        assertEquals(
            listOf(SkySprite.Ufo),
            SkyMotion
                .frame(ufoNight, tapped + 1, area, ufoZip = tapped)
                .sprites
                .map { it.sprite }
                .filter { it == SkySprite.Ufo || it == SkySprite.Beam },
        )
    }

    @Test
    fun `a still sky has none of the lively groups`() {
        everyScene().forEach { scene ->
            val still = SkyMotion.frame(scene, 1_234, area, still = true)
            assertTrue(still.sprites.all { it.sprite == SkySprite.Star || it.sprite == SkySprite.Moon }, "$scene")
            assertEquals(SkyFrame(still.sprites), still)
        }
    }

    // The day on the sky (#101)

    private val day = SkyScene(time = SkyTime.Day, seed = 7)

    private fun cloudsOf(
        scene: SkyScene,
        step: Long = 0,
        still: Boolean = false,
    ) = frame(scene, step, still).filter { it.sprite in clouds }

    /** The scene of home with only "Reacts to your day" on: no clouds or night sky of its own. */
    private fun habitOnly(
        habit: SkyHabit,
        time: SkyTime = SkyTime.Day,
    ) = SkyScene(time = time, clouds = false, nightSky = false, still = true, seed = 7, habit = habit)

    @Test
    fun `the day's clouds take the place of the moving sky's own, the busier the more and greyer`() {
        listOf(false, true).forEach { lively ->
            val scene = day.copy(lively = lively)
            assertEquals(listOf(0, 2, 3, 5), (0..3).map { cloudsOf(scene.copy(habit = SkyHabit(it))).size }, "$lively")
        }
        assertTrue(SkyElement.Clouds !in SkyMotion.elements(day.copy(lively = true, habit = SkyHabit(0))))
        assertEquals(listOf(0, 0, 1, 2), (0..3).map { SkyMotion.cloudShade(day.copy(habit = SkyHabit(it))) })
        // Out of range, as from a newer version: as clear or as overcast as it gets.
        assertEquals(0, cloudsOf(day.copy(habit = SkyHabit(-1))).size)
        assertEquals(5, cloudsOf(day.copy(habit = SkyHabit(7))).size)
        // Without the day, the weather alone makes them grey.
        assertEquals(0, SkyMotion.cloudShade(day))
        assertEquals(1, SkyMotion.cloudShade(day.copy(weather = SkyWeather.Cloudy)))
        assertEquals(1, SkyMotion.cloudShade(day.copy(weather = SkyWeather.Cloudy, habit = SkyHabit(1))))
    }

    @Test
    fun `fresh weather still adds its clouds to the day's, at most five`() {
        assertEquals(2, cloudsOf(day.copy(weather = SkyWeather.Cloudy, habit = SkyHabit(0))).size)
        assertEquals(1, cloudsOf(day.copy(weather = SkyWeather.PartlyCloudy, habit = SkyHabit(0))).size)
        assertEquals(5, cloudsOf(day.copy(weather = SkyWeather.Rain, habit = SkyHabit(2))).size)
        assertEquals(5, cloudsOf(day.copy(weather = SkyWeather.Rain, habit = SkyHabit(3))).size)
    }

    @Test
    fun `the day's clouds show also with the clouds turned off, without the weather's`() {
        val off = day.copy(clouds = false, weather = SkyWeather.Cloudy)

        assertEquals(0, cloudsOf(off).size)
        assertEquals(3, cloudsOf(off.copy(habit = SkyHabit(2))).size)
        assertEquals(0, cloudsOf(off.copy(habit = SkyHabit(0))).size)
    }

    @Test
    fun `a storm cloud only with a storm, below the moon's strip, raining in the rain and never flashing`() {
        assertTrue(SkyElement.StormCloud !in SkyMotion.elements(day.copy(habit = SkyHabit(3))))
        val stormy = day.copy(habit = SkyHabit(1, storm = true), weather = SkyWeather.Rain)
        assertTrue(SkyElement.StormCloud in SkyMotion.elements(stormy))
        // Without the day on the sky there is none.
        assertTrue(SkyElement.StormCloud !in SkyMotion.elements(day))

        (0L until 4_000L step 7).forEach { step ->
            val shown = SkyMotion.frame(stormy, step, area)
            val cloud = shown.sprites.single { it.sprite == SkySprite.StormCloud }
            assertTrue(cloud.y >= area.top + area.moonBand, "$cloud in the moon's strip")
            assertTrue(cloud.y + cloud.sprite.height <= area.height * 0.3f, "$cloud")
            val drops = shown.sprites.filter { it.sprite == SkySprite.Raindrop }
            assertEquals(6, drops.size)
            drops.forEach { drop ->
                assertTrue(drop.x in cloud.x + 2 until cloud.x + cloud.sprite.width - 2, "$drop under $cloud")
                assertTrue(drop.y in cloud.y + cloud.sprite.height + 1..cloud.y + cloud.sprite.height + 10, "$drop")
            }
            assertFalse(shown.flash)
            // In front of the clouds, its rain in front of it.
            val index = shown.sprites.indexOf(cloud)
            assertTrue(shown.sprites.take(index).none { it.sprite == SkySprite.Raindrop })
            assertTrue(shown.sprites.drop(index + 1).none { it.sprite in clouds })
        }
    }

    @Test
    fun `from the storm cloud falls rain, snow or nothing, as the weather has it`() {
        val stormy = day.copy(habit = SkyHabit(1, storm = true))
        assertEquals(StormFall.Nothing, SkyMotion.stormFall(stormy))
        assertEquals(StormFall.Nothing, SkyMotion.stormFall(stormy.copy(weather = SkyWeather.Cloudy)))
        assertEquals(StormFall.Rain, SkyMotion.stormFall(stormy.copy(weather = SkyWeather.Showers)))
        assertEquals(StormFall.Rain, SkyMotion.stormFall(stormy.copy(weather = SkyWeather.Thunder)))
        val snowy = stormy.copy(weather = SkyWeather.Snow)
        assertEquals(StormFall.Snow, SkyMotion.stormFall(snowy))

        (0L until 2_000L step 13).forEach { step ->
            val dry = SkyMotion.frame(stormy, step, area).sprites
            assertTrue(dry.none { it.sprite == SkySprite.Raindrop || it.sprite == SkySprite.Snowflake })
            val shown = SkyMotion.frame(snowy, step, area).sprites
            val cloud = shown.single { it.sprite == SkySprite.StormCloud }
            assertTrue(shown.none { it.sprite == SkySprite.Raindrop })
            val bottom = cloud.y + cloud.sprite.height
            val under =
                shown.filter {
                    it.sprite == SkySprite.Snowflake && it.y in bottom + 1..bottom + 10 &&
                        it.x in cloud.x + 1 until cloud.x + cloud.sprite.width - 1
                }
            assertTrue(under.size >= 6, "flakes under $cloud at $step")
        }
    }

    @Test
    fun `the storm cloud drifts a pixel every 8 steps and its rain falls a pixel a step`() {
        val stormy = day.copy(habit = SkyHabit(0, storm = true), weather = SkyWeather.Rain)

        fun cloud(step: Long) = frame(stormy, step).single { it.sprite == SkySprite.StormCloud }
        val start = (0L until 1_000L).first { cloud(it).x in 10..area.width - 40 && it % 8 == 0L }

        assertEquals(cloud(start).x, cloud(start + 7).x)
        assertEquals(cloud(start).x + 1, cloud(start + 8).x)
        assertEquals(cloud(start).y, cloud(start + 500).y)
        val drops = frame(stormy, start).filter { it.sprite == SkySprite.Raindrop }
        val next = frame(stormy, start + 1).filter { it.sprite == SkySprite.Raindrop }
        drops.zip(next).forEach { (now, then) ->
            assertEquals(now.x, then.x)
            assertTrue(then.y == now.y + 1 || then.y < now.y, "$now then $then")
        }
    }

    @Test
    fun `a starry night has every star twinkling, a busy one only a few dim ones`() {
        val starry = night.copy(habit = SkyHabit(0, starry = true))
        val busy = night.copy(habit = SkyHabit(0, starry = false))

        assertEquals(40, frame(starry).count { it.sprite == SkySprite.Star })
        assertTrue(
            (0L until 200L).any { step ->
                frame(starry, step).any { it.sprite == SkySprite.Star && it.level > 0 }
            },
        )
        assertEquals(8, frame(busy).count { it.sprite == SkySprite.Star })
        assertTrue(
            (0L until 200L).all { step ->
                frame(busy, step).all { it.sprite != SkySprite.Star || it.level == 0 }
            },
        )
        // The moon shows either way; overcast weather still hides the stars, the day's clouds don't.
        assertTrue(frame(busy).any { it.sprite == SkySprite.Moon })
        assertTrue(SkyElement.Stars in SkyMotion.elements(night.copy(habit = SkyHabit(3, starry = true))))
        assertTrue(SkyElement.Stars !in SkyMotion.elements(starry.copy(weather = SkyWeather.Cloudy)))
        // By day no stars, at dawn and dusk a few.
        assertTrue(SkyElement.Stars !in SkyMotion.elements(starry.copy(time = SkyTime.Day)))
        assertEquals(6, frame(starry.copy(time = SkyTime.Dusk)).count { it.sprite == SkySprite.Star })
        // "Your day" asks the same, so it never says the stars are out where none are drawn (#101).
        assertTrue(starry.starsCanShow && starry.copy(time = SkyTime.Dusk).starsCanShow)
        assertFalse(starry.copy(weather = SkyWeather.Cloudy).starsCanShow)
        assertFalse(starry.copy(time = SkyTime.Day).starsCanShow)
    }

    @Test
    fun `a still scene never moves and has no moon, its stars only after a calm evening`() {
        val starry = habitOnly(SkyHabit(3, storm = true, starry = true), SkyTime.Night)
        val still = frame(starry, 0, still = true)

        assertEquals(
            // Without weather nothing falls from the storm cloud.
            setOf(SkySprite.Star, SkySprite.StormCloud) + clouds,
            still.map { it.sprite }.toSet(),
        )
        assertTrue(still.filter { it.sprite == SkySprite.Star }.all { it.level == 0 })
        assertEquals(5, still.count { it.sprite in clouds })
        (1L..20_000L step 997).forEach { assertEquals(still, frame(starry, it, still = true)) }
        // After a busy evening, no stars at all without the night sky of its own.
        assertTrue(frame(starry.copy(habit = SkyHabit(3)), 0, still = true).none { it.sprite == SkySprite.Star })
        assertTrue(SkyMotion.elements(starry).none { it in setOf(SkyElement.Moon, SkyElement.ShootingStar) })
    }

    @Test
    fun `a still calm day draws nothing`() {
        assertEquals(emptyList(), frame(habitOnly(SkyHabit(0)), 0, still = true))
        assertEquals(emptyList(), frame(habitOnly(SkyHabit(0, starry = true)), 0, still = true))
        assertEquals(emptyList(), frame(habitOnly(SkyHabit(0, starry = true), SkyTime.Night).copy(habit = null)))
    }

    @Test
    fun `in a still sky the day's clouds and the storm stand wholly in it`() {
        (0..30).forEach { seed ->
            val scene = habitOnly(SkyHabit(3, storm = true)).copy(seed = seed)
            frame(scene, 0, still = true).filter { it.sprite != SkySprite.Raindrop }.forEach {
                assertTrue(it.x >= 0 && it.x + it.sprite.width <= area.visibleWidth, "$it, seed $seed")
            }
        }
        // Animations off over the moving sky: the day's clouds stay too, standing.
        val moving = day.copy(habit = SkyHabit(2))
        assertEquals(3, cloudsOf(moving, 0, still = true).size)
        assertEquals(cloudsOf(moving, 0, still = true), cloudsOf(moving, 5_000, still = true))
    }
}

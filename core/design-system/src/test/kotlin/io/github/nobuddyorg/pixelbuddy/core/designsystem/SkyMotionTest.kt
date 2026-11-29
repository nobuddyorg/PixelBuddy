package io.github.nobuddyorg.pixelbuddy.core.designsystem

import org.junit.Test
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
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
        val lively = night.copy(lively = true)

        assertEquals(SkyElement.entries.toSet(), SkyMotion.elements(lively))
        assertEquals(SkySprite.entries.toSet(), seen(lively, 0L until 100_000L))
        assertEquals(3, frame(lively).count { it.sprite in clouds })
        // Not by day.
        assertEquals(setOf(SkyElement.Clouds), SkyMotion.elements(lively.copy(time = SkyTime.Day)))
    }

    @Test
    fun `no stars or moon by day, only a few dim stars at dawn and dusk`() {
        assertEquals(clouds - SkySprite.SmallCloud, seen(night.copy(time = SkyTime.Day), 0L until 2_000L))
        listOf(SkyTime.Dawn, SkyTime.Dusk).forEach { time ->
            val twilight = night.copy(time = time, lively = true)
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
        val noNightSky = night.copy(nightSky = false, lively = true)
        assertEquals(setOf(SkyElement.Clouds), SkyMotion.elements(noNightSky))
        assertEquals(setOf(SkySprite.LargeCloud, SkySprite.MediumCloud, SkySprite.SmallCloud), seen(noNightSky))
        assertEquals(emptyList(), frame(night.copy(clouds = false, nightSky = false)))
    }

    @Test
    fun `overcast weather hides the stars and the moon and brings more, greyer clouds`() {
        listOf(SkyWeather.Cloudy, SkyWeather.Fog, SkyWeather.Rain, SkyWeather.Snow, SkyWeather.Thunder).forEach {
            val overcast = night.copy(weather = it, lively = true)
            assertTrue(overcast.overcast)
            assertEquals(setOf(SkyElement.Clouds), SkyMotion.elements(overcast), "$it")
            assertEquals(4, frame(night.copy(weather = it)).size, "$it, calm")
            assertEquals(5, frame(overcast).size, "$it, lively: at most 5")
        }
        listOf(
            null,
            SkyWeather.Clear,
            SkyWeather.PartlyCloudy,
        ).forEach { assertTrue(!night.copy(weather = it).overcast) }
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
        val scene = night.copy(lively = true, weather = SkyWeather.PartlyCloudy)
        (0L until 30_000L step 3).forEach { step ->
            frame(scene, step).forEach {
                assertTrue(it.y >= area.top, "$it above the top")
                when (it.sprite) {
                    in clouds -> assertTrue(it.y + it.sprite.height <= area.height * 0.35f, "$it")
                    SkySprite.Star -> assertTrue(it.y < area.height / 2, "$it")
                    else -> assertTrue(it.y < area.height * 0.4f, "$it")
                }
                assertTrue(it.x + it.sprite.width >= 0 && it.x < area.width, "$it outside")
            }
        }
    }

    @Test
    fun `the moon lies in its strip at 78 percent of the width, in the look of its phase`() {
        val moon = frame(night.copy(moonPhase = 0.3f)).single { it.sprite == SkySprite.Moon }

        assertTrue(moon.y >= area.top && moon.y + SkySprites.MOON_SIZE <= area.top + area.moonBand, "$moon")
        assertEquals((area.width * 0.78f).roundToInt(), moon.x + SkySprites.MOON_SIZE / 2)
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
    }
}

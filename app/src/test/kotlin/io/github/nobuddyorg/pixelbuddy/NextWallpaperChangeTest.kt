package io.github.nobuddyorg.pixelbuddy

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SkySteps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.weather.Coordinates
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherReport
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * When the wallpaper kept in sync next changes by the clock, for its alarm while home is out of sight. With
 * Robolectric only because the date's helpers live next to Android's broadcasts for it.
 */
@RunWith(AndroidJUnit4::class)
class NextWallpaperChangeTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private val berlinPlace = WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41)
    private val weather = WeatherSettings(place = berlinPlace)
    private val daily = Appearance(backdropOfTheDay = true)
    private val sun = Appearance(skyFollowsSun = true)

    private fun at(
        time: String,
        zone: ZoneId = berlin,
    ): ZonedDateTime = LocalDateTime.parse(time).atZone(zone)

    private fun Appearance.next(
        time: ZonedDateTime,
        settings: WeatherSettings = weather,
        report: WeatherReport? = null,
    ): Instant? = nextWallpaperChange(time.toInstant(), time.zone, settings, report)

    @Test
    fun `nothing changes by the clock without the world of the day or a sky that follows the sun`() {
        assertNull(Appearance().next(at("2026-12-19T15:00")))
        assertNull(Appearance(backdropOfTheDay = false, skyFollowsSun = false).next(at("2026-12-19T23:59:59")))
    }

    @Test
    fun `the world of the day changes at the next local midnight`() {
        assertEquals(at("2026-12-20T00:00").toInstant(), daily.next(at("2026-12-19T15:00")))
        assertEquals(at("2026-12-20T00:00").toInstant(), daily.next(at("2026-12-19T00:00")))
        // Just before midnight, and in another time zone its own midnight.
        assertEquals(at("2026-12-20T00:00").toInstant(), daily.next(at("2026-12-19T23:59:59")))
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertEquals(at("2026-12-20T00:00", tokyo).toInstant(), daily.next(at("2026-12-19T15:00", tokyo)))
    }

    @Test
    fun `around a change of the clocks it is still local midnight, on a day of 23 or 25 hours`() {
        // Spring forward in Berlin on 29 March 2026 at 2:00: that day is 23 hours long.
        assertEquals(at("2026-03-29T00:00").toInstant(), daily.next(at("2026-03-28T22:00")))
        val spring = assertNotNull(daily.next(at("2026-03-29T00:00")))
        assertEquals(at("2026-03-30T00:00").toInstant(), spring)
        assertEquals(Duration.ofHours(23), Duration.between(at("2026-03-29T00:00").toInstant(), spring))
        // Fall back on 25 October 2026 at 3:00: 25 hours.
        val autumn = assertNotNull(daily.next(at("2026-10-25T00:00")))
        assertEquals(at("2026-10-26T00:00").toInstant(), autumn)
        assertEquals(Duration.ofHours(25), Duration.between(at("2026-10-25T00:00").toInstant(), autumn))
    }

    @Test
    fun `where a change of the clocks skips midnight, the new day starts at its first moment`() {
        // In Chile the clocks go from 24:00 on 5 September 2026 straight to 1:00 on the 6th.
        val santiago = ZoneId.of("America/Santiago")
        val next = assertNotNull(daily.next(at("2026-09-05T20:00", santiago)))
        assertEquals(LocalDateTime.parse("2026-09-06T01:00"), next.atZone(santiago).toLocalDateTime())
        assertEquals(Duration.ofHours(4), Duration.between(at("2026-09-05T20:00", santiago).toInstant(), next))
    }

    @Test
    fun `a sky that follows the sun changes at its next phase, where the weather's place is`() {
        val noon = at("2026-12-19T12:00")
        val place = GeoPoint(berlinPlace.latitude, berlinPlace.longitude)
        val evening = assertNotNull(SkyPhase.nextChange(noon.toInstant(), place))
        assertEquals(evening, sun.next(noon))
        assertTrue(evening.atZone(berlin).hour in 12..17, "$evening")
        // With four looks a day, only when one of those changes: after sunrise the dawn lasts until the day.
        val sunrise = at("2026-12-19T08:30")
        val morning = assertNotNull(SkyPhase.nextChange(sunrise.toInstant(), place))
        val day = assertNotNull(SkyPhase.nextChange(sunrise.toInstant(), place, fourSteps = true))
        assertEquals(morning, sun.next(sunrise))
        assertEquals(day, sun.copy(skySteps = SkySteps.Four).next(sunrise))
        assertTrue(day > morning, "$day, $morning")
    }

    @Test
    fun `for the approximate location, the sun is where the last report was for`() {
        val noon = at("2026-12-19T12:00")
        val madrid = Coordinates(40.42, -3.70)
        val report = WeatherReport(12.0, 0, true, madrid, noon.toInstant())
        val approximate = WeatherSettings(approximateLocation = true)

        val expected = SkyPhase.nextChange(noon.toInstant(), GeoPoint(madrid.latitude, madrid.longitude))
        assertEquals(expected, sun.next(noon, approximate, report))
        assertTrue(expected != sun.next(noon), "Madrid's sun sets later than Berlin's")
    }

    @Test
    fun `with both, whichever comes first`() {
        // Late in the evening the next phase is in the morning: midnight comes first.
        assertEquals(at("2026-12-20T00:00").toInstant(), sun.copy(backdropOfTheDay = true).next(at("2026-12-19T22:00")))
        // At noon, the evening's phase.
        val noon = at("2026-12-19T12:00")
        assertEquals(sun.next(noon), sun.copy(backdropOfTheDay = true).next(noon))
    }

    @Test
    fun `where the sun doesn't change the sky within a day, the next midnight looks again`() {
        // Svalbard in the polar night: the sun stays far below the horizon all day.
        val svalbard = WeatherSettings(place = WeatherPlace("Longyearbyen", latitude = 78.22, longitude = 15.65))
        val zone = ZoneId.of("Arctic/Longyearbyen")
        val noon = at("2026-12-19T12:00", zone)
        assertNull(SkyPhase.nextChange(noon.toInstant(), GeoPoint(78.22, 15.65)))
        assertEquals(at("2026-12-20T00:00", zone).toInstant(), sun.next(noon, svalbard))
    }
}

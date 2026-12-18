package io.github.nobuddyorg.pixelbuddy

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AdvancedLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundPicture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkyMode
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.MovingSkySpeed
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SizeStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TextColour
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import io.github.nobuddyorg.pixelbuddy.core.data.sky.MoonPhase
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropMotion
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropWorld
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkySeason
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyWeather
import io.github.nobuddyorg.pixelbuddy.core.weather.Coordinates
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherReport
import io.github.nobuddyorg.pixelbuddy.feature.settings.world
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppearanceStyleTest {
    @Test
    fun `the defaults are the design system's defaults`() {
        assertEquals(PixelBuddyStyle(), Appearance().toStyle())
    }

    @Test
    fun `every appearance setting reaches the style`() {
        val style =
            Appearance(
                accent = Accent.Green,
                scanlines = true,
                sky = Sky.Night,
                dithering = false,
                textSize = SizeStep.Large,
            ).toStyle()

        assertEquals(Color(0xFF7CE38B), style.accent)
        assertEquals(true, style.scanlines)
        assertEquals(Color(0xFF0B0E24), style.sky.first())
        assertEquals(false, style.dithering)
        assertEquals(1.2f, style.textScale)
    }

    @Test
    fun `a world over the sky moves as the moving sky does, while the pixel world is on (#303)`() {
        val pirate = Appearance(backdrop = Backdrop.PirateIsland)
        val calm = pirate.copy(movingSky = MovingSkySettings(MovingSkyMode.Calm, MovingSkySpeed.Slow))
        val lively = pirate.copy(movingSky = MovingSkySettings(MovingSkyMode.Lively))

        assertNull(Appearance().toStyle(worldOn = true).backdrop)
        assertEquals(BackdropScene(BackdropWorld.PirateIsland), pirate.toStyle(worldOn = true).backdrop)
        assertEquals(
            BackdropScene(BackdropWorld.PirateIsland, BackdropMotion.Calm, slow = true),
            calm.toStyle(worldOn = true).backdrop,
        )
        assertEquals(BackdropMotion.Lively, lively.toStyle(worldOn = true).backdrop?.motion)
        // The pixel world off (or not read yet) holds everything on home still, the world too.
        assertEquals(BackdropMotion.Still, lively.toStyle(worldOn = false).backdrop?.motion)
        assertEquals(
            BackdropWorld.TentacleCartoon,
            Appearance(backdrop = Backdrop.TentacleCartoon).toStyle().backdrop?.world,
        )
    }

    @Test
    fun `with the world of the day the style has that day's world (#329)`() {
        val daily = Appearance(backdrop = Backdrop.None, backdropOfTheDay = true)
        val day = LocalDate.of(2026, 12, 14)

        assertEquals(daily.backdropOn(day).world, daily.toStyle(today = day).backdrop?.world)
        assertEquals(daily.backdropOn(day.plusDays(1)).world, daily.toStyle(today = day.plusDays(1)).backdrop?.world)
        assertNotEquals(daily.toStyle(today = day).backdrop, daily.toStyle(today = day.plusDays(1)).backdrop)
    }

    @Test
    fun `the style has the background's strength, full by default and never below the faintest step (#346)`() {
        assertEquals(1f, Appearance().toStyle().backgroundStrength)
        assertEquals(0.5f, Appearance(backgroundStrength = 50).toStyle().backgroundStrength, 0.001f)
        assertEquals(0.25f, Appearance(backgroundStrength = 25).toStyle().backgroundStrength, 0.001f)
        assertEquals(0.25f, Appearance(backgroundStrength = 3).toStyle().backgroundStrength, 0.001f)
    }

    @Test
    fun `every world has its look in the design system`() {
        Backdrop.entries.forEach { backdrop ->
            assertEquals(backdrop == Backdrop.None, backdrop.world == null, "$backdrop")
        }
        assertEquals(
            Backdrop.entries.size - 1,
            Backdrop.entries
                .mapNotNull { it.world }
                .toSet()
                .size,
        )
    }

    @Test
    fun `the phone's wallpaper reaches the style as dimming only, never less than its least (#266)`() {
        val picture = BackgroundPicture(image = "a".repeat(64), dimPercent = 0, phoneWallpaper = true)

        val background = assertNotNull(Appearance(background = picture, scanlines = true).toStyle().background)

        assertNull(background.image)
        assertEquals(BackgroundPicture.WALLPAPER_DIM.first / 100f, background.dim)
        assertNull(Appearance().toStyle().background, "the sky by default")
    }

    @Test
    fun `a sky that follows the sun takes the phase's colours`() {
        val style = Appearance(sky = Sky.Forest, skyFollowsSun = true).toStyle(SkyPhase.Day)

        assertEquals(SkyPhase.Day.stops.map { Color(it) }, style.sky)
    }

    @Test
    fun `dark nights darken the night sky that follows the sun`() {
        val dark = Appearance(skyFollowsSun = true, darkNights = true).toStyle(SkyPhase.Night)
        assertEquals(SkyPhase.Night.stops(darkNight = true).map { Color(it) }, dark.sky)
        val day = Appearance(skyFollowsSun = true, darkNights = true).toStyle(SkyPhase.Day)
        assertEquals(SkyPhase.Day.stops.map { Color(it) }, day.sky)
    }

    @Test
    fun `the sun follows the weather's city, or its last approximate location`() {
        val berlin = WeatherPlace("Berlin", latitude = 52.52, longitude = 13.41)
        val report = WeatherReport(10.0, 0, true, Coordinates(48.1, 11.6), Instant.EPOCH)

        assertEquals(GeoPoint(52.52, 13.41), weatherPlace(WeatherSettings(place = berlin), report))
        assertEquals(
            GeoPoint(48.1, 11.6),
            weatherPlace(WeatherSettings(place = berlin, approximateLocation = true), report),
        )
        assertNull(weatherPlace(WeatherSettings(approximateLocation = true), null))
        assertNull(weatherPlace(WeatherSettings(), report))
    }

    // The moving sky (#81)

    private val berlin = GeoPoint(52.52, 13.41)
    private val sydney = GeoPoint(-33.87, 151.21)
    private val evening = Instant.parse("2026-07-01T08:00:00Z")

    private fun report(
        code: Int,
        age: Duration = Duration.ofMinutes(20),
        isDay: Boolean = true,
    ) = WeatherReport(12.0, code, isDay, Coordinates(-33.87, 151.21), evening.minus(age))

    @Test
    fun `off, the moving sky gives no scene and the style has none`() {
        assertNull(MovingSkySettings().scene(SkyPhase.Night, berlin, evening, ZoneId.of("Europe/Berlin"), null))
        assertNull(Appearance().toStyle().movingSky)
        assertNull(Appearance(movingSky = MovingSkySettings(MovingSkyMode.Off)).toStyle(SkyPhase.Night).movingSky)
    }

    @Test
    fun `the moving sky takes the time of day, the moon, the season and fresh weather`() {
        val scene =
            MovingSkySettings(MovingSkyMode.Lively)
                .scene(SkyPhase.LateDusk, sydney, evening, ZoneId.of("Australia/Sydney"), report(RAIN))

        assertEquals(
            SkyScene(
                time = SkyTime.Dusk,
                moonPhase = SkyScene.moonPhaseOf(MoonPhase.at(evening)),
                southern = true,
                weather = SkyWeather.Rain,
                season = SkySeason.Winter,
                lively = true,
                seed = LocalDate.of(2026, 7, 1).toEpochDay().toInt(),
            ),
            scene,
        )
        assertEquals(scene, Appearance().toStyle(movingSky = scene).movingSky)
    }

    @Test
    fun `scenes built a few minutes apart are the same scene (#164)`() {
        val settings = MovingSkySettings(MovingSkyMode.Lively)
        val zone = ZoneId.of("Australia/Sydney")

        val first = settings.scene(SkyPhase.LateDusk, sydney, evening, zone, null)
        val later = settings.scene(SkyPhase.LateDusk, sydney, evening.plus(Duration.ofMinutes(7)), zone, null)

        assertEquals(first, later)
    }

    @Test
    fun `the moon's phase is one of its looks`() {
        assertEquals(0f, SkyScene.moonPhaseOf(0.01))
        assertEquals(0.5f, SkyScene.moonPhaseOf(0.49))
        assertEquals(0f, SkyScene.moonPhaseOf(0.99))
        assertEquals(0.25f, SkyScene.moonPhaseOf(0.26))
    }

    // The pixel world (#101)

    /** The layer over the sky in Berlin one summer morning. */
    private fun layer(
        appearance: Appearance,
        world: WorldSettings,
        phase: SkyPhase = SkyPhase.Night,
        report: WeatherReport? = null,
    ) = skyScene(appearance, world, phase, berlin, evening, ZoneId.of("Europe/Berlin"), report)

    private val lively = Appearance(movingSky = MovingSkySettings(MovingSkyMode.Lively))

    @Test
    fun `a world that is off has no layer over the sky, whatever is on`() {
        assertNull(layer(lively, WorldSettings(enabled = false)))
        assertNull(layer(lively, WorldSettings(enabled = false, habits = true)))
        assertNull(layer(Appearance(), WorldSettings(enabled = false, habits = true)))
    }

    @Test
    fun `nothing on, no layer, and the style is the design system's`() {
        assertNull(layer(Appearance(), WorldSettings()))
        assertEquals(PixelBuddyStyle(), Appearance().toStyle(movingSky = layer(Appearance(), WorldSettings())))
    }

    @Test
    fun `the moving sky's scene moves on, the world's only switch`() {
        val scene = layer(lively, WorldSettings(habits = true), report = report(RAIN))

        assertEquals(
            MovingSkySettings(MovingSkyMode.Lively)
                .scene(SkyPhase.Night, berlin, evening, ZoneId.of("Europe/Berlin"), report(RAIN)),
            scene,
        )
        assertFalse(scene!!.still)
        assertEquals(scene, layer(lively, WorldSettings(), report = report(RAIN)))
    }

    @Test
    fun `only reacting to the day gives a still scene without moon, clouds or weather of its own`() {
        val scene = layer(Appearance(), WorldSettings(habits = true), SkyPhase.Dusk, report(RAIN))!!

        assertTrue(scene.still)
        assertFalse(scene.clouds || scene.nightSky || scene.lively)
        assertNull(scene.weather)
        assertNull(scene.habit)
        assertEquals(SkyTime.Dusk, scene.time)
        assertEquals(LocalDate.of(2026, 7, 1).toEpochDay().toInt(), scene.seed)
    }

    @Test
    fun `every phase of the sun gives one of four times of day, north of the equator in summer`() {
        val calm = MovingSkySettings(MovingSkyMode.Calm)
        val times =
            SkyPhase.entries.map { phase ->
                calm.scene(phase, berlin, evening, ZoneId.of("Europe/Berlin"), null)!!.time
            }

        assertEquals(
            listOf(
                SkyTime.Night,
                SkyTime.Dawn,
                SkyTime.Dawn,
                SkyTime.Day,
                SkyTime.Day,
                SkyTime.Day,
                SkyTime.Dusk,
                SkyTime.Dusk,
            ),
            times,
        )
        val scene = calm.scene(SkyPhase.Night, berlin, evening, ZoneId.of("Europe/Berlin"), null)!!
        assertEquals(SkySeason.Summer, scene.season)
        assertFalse(scene.southern || scene.lively)
    }

    @Test
    fun `with the sun 4 degrees up it is day, so no stars show in the morning and the evening`() {
        val calm = MovingSkySettings(MovingSkyMode.Calm)
        // Stockholm at noon in December: the sun only climbs to about 6°, the morning look, all day.
        val stockholm = GeoPoint(59.33, 18.07)
        val noon = Instant.parse("2026-12-21T10:30:00Z")
        assertEquals(SkyPhase.Morning, SkyPhase.at(noon, stockholm))

        listOf(SkyPhase.Morning, SkyPhase.Evening).forEach { phase ->
            // A day has no stars and no moon (SkyMotionTest); dawn and dusk have dim ones.
            assertEquals(SkyTime.Day, calm.scene(phase, stockholm, noon, ZoneId.of("Europe/Stockholm"), null)?.time)
        }
    }

    @Test
    fun `old weather doesn't reach the sky`() {
        val zone = ZoneId.of("Australia/Sydney")
        val calm = MovingSkySettings(MovingSkyMode.Calm)

        assertEquals(SkyWeather.Rain, calm.scene(SkyPhase.Day, sydney, evening, zone, report(RAIN))?.weather)
        assertNull(calm.scene(SkyPhase.Day, sydney, evening, zone, report(RAIN, Duration.ofHours(4)))?.weather)
        assertNull(calm.scene(SkyPhase.Day, sydney, evening, zone, null)?.weather)
    }

    @Test
    fun `speed and turned off groups reach the scene`() {
        val scene =
            MovingSkySettings(MovingSkyMode.Calm, MovingSkySpeed.Slow, clouds = false, nightSky = false)
                .scene(SkyPhase.Night, berlin, evening, ZoneId.of("Europe/Berlin"), null)!!

        assertTrue(scene.slow)
        assertFalse(scene.clouds || scene.nightSky)
        assertEquals(250, scene.stepMillis)
        // The lively groups are on until turned off, each on its own.
        assertTrue(scene.birds && scene.ufo && scene.weatherEffects && scene.seasons)
        val off =
            MovingSkySettings(MovingSkyMode.Lively, birds = false, ufo = false, weatherEffects = false, seasons = false)
                .scene(SkyPhase.Night, berlin, evening, ZoneId.of("Europe/Berlin"), null)!!
        assertFalse(off.birds || off.ufo || off.weatherEffects || off.seasons)
        assertTrue(off.lively && off.clouds && off.nightSky)
    }

    @Test
    fun `the rain just stopped when an earlier report had rain and a fresh one within the hour has none`() {
        val now = evening

        fun at(
            code: Int,
            age: Duration,
        ) = report(code, age)
        val rain = at(RAIN, Duration.ofMinutes(90))
        val clear = at(CLEAR, Duration.ofMinutes(20))

        assertTrue(rainJustStopped(rain, clear, now))
        assertTrue(rainJustStopped(at(SHOWERS, Duration.ofMinutes(90)), at(PARTLY_CLOUDY, Duration.ZERO), now))
        assertTrue(rainJustStopped(at(THUNDER, Duration.ofMinutes(90)), clear, now))
        // More than an hour ago, it isn't "just" any more.
        assertFalse(rainJustStopped(rain, at(CLEAR, Duration.ofMinutes(61)), now))
        // Still raining, still cloudy, never rained, or nothing to compare with.
        assertFalse(rainJustStopped(rain, at(RAIN, Duration.ofMinutes(20)), now))
        assertFalse(rainJustStopped(rain, at(CLOUDY, Duration.ofMinutes(20)), now))
        assertFalse(rainJustStopped(at(CLOUDY, Duration.ofMinutes(90)), clear, now))
        assertFalse(rainJustStopped(null, clear, now))
        assertFalse(rainJustStopped(rain, null, now))
        // The rain report is too old to count.
        assertFalse(rainJustStopped(at(RAIN, Duration.ofHours(4)), clear, now))
    }

    @Test
    fun `a rain that just stopped reaches the scene, for a rainbow`() {
        val zone = ZoneId.of("Australia/Sydney")
        val lively = MovingSkySettings(MovingSkyMode.Lively)
        val rain = report(RAIN, Duration.ofMinutes(90))
        val clear = report(CLEAR)

        assertTrue(lively.scene(SkyPhase.Day, sydney, evening, zone, clear, earlier = rain)!!.rainJustStopped)
        assertFalse(lively.scene(SkyPhase.Day, sydney, evening, zone, clear)!!.rainJustStopped)
        assertFalse(lively.scene(SkyPhase.Day, sydney, evening, zone, rain, earlier = clear)!!.rainJustStopped)
    }

    @Test
    fun `the report's weather is the sky's weather`() {
        assertEquals(
            listOf(
                SkyWeather.Clear,
                SkyWeather.Clear,
                SkyWeather.PartlyCloudy,
                SkyWeather.Cloudy,
                SkyWeather.Fog,
                SkyWeather.Rain,
                SkyWeather.Showers,
                SkyWeather.Showers,
                SkyWeather.Rain,
                SkyWeather.Rain,
                SkyWeather.Snow,
                SkyWeather.Thunder,
            ),
            listOf(
                0 to true,
                0 to false,
                2 to true,
                3 to true,
                45 to true,
                61 to true,
                80 to true,
                81 to true,
                // Violent showers, or showers at night: rain, no rainbow.
                82 to true,
                80 to false,
                71 to true,
                95 to true,
            ).map { (code, day) -> report(code, isDay = day).skyWeather() },
        )
    }

    private companion object {
        /** WMO codes: clear, partly cloudy, overcast, moderate rain, slight rain showers, thunderstorm. */
        const val CLEAR = 0
        const val PARTLY_CLOUDY = 2
        const val CLOUDY = 3
        const val RAIN = 63
        const val SHOWERS = 80
        const val THUNDER = 95
    }

    // Exact values (#110)

    @Test
    fun `exact text sizes and colours reach the style, the clock in the text's colour`() {
        val style =
            Appearance(
                textSize = SizeStep.Small,
                advanced = AdvancedLook(textSp = 25, textColour = TextColour.Cyan, secondaryColour = TextColour.Pink),
            ).toStyle()

        assertEquals(1.25f, style.textScale)
        assertEquals(Color(TextColour.Cyan.argb), style.text)
        assertEquals(Color(TextColour.Pink.argb), style.textMuted)
        assertEquals(Color(TextColour.Cyan.argb), style.clock)
        val ownClock = Appearance(advanced = AdvancedLook(clockColour = TextColour.Yellow)).toStyle()
        assertEquals(Color(TextColour.Yellow.argb), ownClock.clock)
        assertEquals(PixelBuddyColors.Text, ownClock.text)
    }

    @Test
    fun `the automatic text colours are the design system's`() {
        assertEquals(PixelBuddyColors.Text, Color(TextColour.White.argb))
        assertEquals(PixelBuddyColors.TextMuted, Color(TextColour.Grey.argb))
    }

    @Test
    fun `every text colour is readable on every sky, as text and as the clock`() {
        // The rule of the design system's contrast test (#15): 4.5:1 on the dark sky and on the text's own drop
        // shadow, which keeps it readable on the bright end of a sky. The clock and the lines under it sit at the top
        // of the sky, which is dark in every gradient and every phase of the sun.
        val tops =
            Sky.entries.map { Color(it.stops.first()) } +
                SkyPhase.entries.flatMap { phase -> listOf(false, true).map { Color(phase.stops(it).first()) } }
        TextColour.entries.forEach { colour ->
            val text = Color(colour.argb)
            assertReadable(text, PixelBuddyColors.Navy, "$colour on the sky")
            assertReadable(text, PixelBuddyColors.Shadow, "$colour on its shadow")
            tops.forEach { assertReadable(text, it, "$colour on the top of the sky $it") }
        }
    }

    @Test
    fun `every text colour is clearly apart from every accent, so the highlights in the accent still show`() {
        // The rail's letter under the finger, the armed search and the matched letters in the search differ from the
        // text only by the accent's colour. 20 is a difference seen at a glance (CIE76 in Lab).
        TextColour.entries.forEach { text ->
            Accent.entries.forEach { accent ->
                val difference = difference(Color(text.argb), Color(accent.argb))
                assertTrue(difference >= 20f, "$text text, $accent accent: difference $difference is below 20")
            }
        }
    }

    private fun difference(
        one: Color,
        other: Color,
    ): Float {
        val (l1, a1, b1) = one.convert(ColorSpaces.CieLab)
        val (l2, a2, b2) = other.convert(ColorSpaces.CieLab)
        return sqrt((l1 - l2).pow(2) + (a1 - a2).pow(2) + (b1 - b2).pow(2))
    }

    private fun assertReadable(
        text: Color,
        background: Color,
        name: String,
    ) {
        val (light, dark) = listOf(text.luminance(), background.luminance()).sortedDescending()
        val ratio = (light + 0.05f) / (dark + 0.05f)
        assertTrue(ratio >= 4.5f, "$name: contrast $ratio is below 4.5")
    }
}

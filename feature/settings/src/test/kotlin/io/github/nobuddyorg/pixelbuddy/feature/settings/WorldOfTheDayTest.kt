package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Application
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.designsystem.LocalBackdropBuilds
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** World of the day (#329): its choice on the sky's page, today's world there, and the day that changes at midnight. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = S24)
class WorldOfTheDayTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private val settings = MutableStateFlow(Settings())
    private val appearance get() = settings.value.appearance

    private val day = LocalDate.of(2026, 12, 14)

    /** A clock that stands still at [instant] until a test moves it. */
    private class MutableClock(
        var instant: Instant,
    ) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = instant
    }

    private val clock = MutableClock(day.atTime(12, 0).toInstant(ZoneOffset.UTC))

    private fun showRoute() =
        compose.setContent {
            CompositionLocalProvider(LocalBackdropBuilds provides BackdropBuilds.Now) {
                SettingsRoute(
                    store = CrashReportStore(folder.newFolder("crashes")),
                    appVersion = "1.2.3",
                    settings = settings,
                    onUpdate = { change -> settings.value = change(settings.value) },
                    favoriteApps = flowOf(emptyList()),
                    apps = flowOf(emptyList()),
                    ioDispatcher = Dispatchers.Unconfined,
                    startPage = SettingsPage.Wallpaper,
                    clock = clock,
                )
            }
        }

    /** What the page says today's world is on [date]. */
    private fun todayText(date: LocalDate): String =
        app.getString(R.string.backdrop_today, app.getString(appearance.backdropOn(date).label))

    @Test
    fun `world of the day is a choice next to the single world, off at first`() {
        showRoute()
        compose.onNodeWithText("World of the day").performScrollTo().assertIsOff()
        compose
            .onNodeWithContentDescription(
                "Pirate island",
            ).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState))

        compose.onNodeWithText("World of the day").performClick()

        assertTrue(appearance.backdropOfTheDay)
        compose.onNodeWithText("World of the day").assertIsOn()
        // The single world isn't picked while it is on: the checked worlds take turns instead, each card a checkbox.
        compose
            .onNodeWithContentDescription(
                "Pirate island",
            ).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState))
        compose.onNodeWithText(todayText(day)).performScrollTo().assertIsDisplayed()
        Backdrop.worlds.forEach { world ->
            compose.onNodeWithContentDescription(app.getString(world.label)).performScrollTo().assertIsOn()
        }
    }

    @Test
    fun `only the checked worlds take part, and the last one stays checked`() {
        settings.value = Settings(appearance = Appearance(backdropOfTheDay = true))
        showRoute()

        compose.onNodeWithContentDescription("Pirate island").performScrollTo().performClick()

        assertEquals(listOf("PirateIsland"), appearance.backdropsLeftOut)
        compose.onNodeWithContentDescription("Pirate island").assertIsOff()
        compose.onNodeWithContentDescription("Pirate island").performClick()
        assertEquals(emptyList(), appearance.backdropsLeftOut)

        settings.value =
            Settings(
                appearance = appearance.copy(backdropsLeftOut = (Backdrop.worlds - Backdrop.Space).map { it.name }),
            )
        compose
            .onNodeWithContentDescription("Space")
            .performScrollTo()
            .assertIsOn()
            .assertIsNotEnabled()
        compose.onNodeWithText("At least one world stays checked.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Today: Space").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `today's world changes with the date, also when it is set`() {
        settings.value = Settings(appearance = Appearance(backdropOfTheDay = true))
        showRoute()
        compose.onNodeWithText(todayText(day)).performScrollTo().assertIsDisplayed()

        clock.instant = clock.instant.plus(Duration.ofDays(1))
        app.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
        compose.waitForIdle()

        compose.onNodeWithText(todayText(day.plusDays(1))).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(todayText(day)).assertDoesNotExist()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `the next day comes at local midnight, while nothing else happens`() =
        runTest {
            val zone = ZoneId.of("Europe/Berlin")
            val start = ZonedDateTime.of(2026, 12, 14, 23, 0, 0, 0, zone)

            localDays(emptyFlow()) { start.plus(Duration.ofMillis(testScheduler.currentTime)) }.test {
                assertEquals(day, awaitItem())
                advanceTimeBy(Duration.ofMinutes(59).toMillis())
                runCurrent()
                expectNoEvents()
                advanceTimeBy(Duration.ofMinutes(1).plusSeconds(1).toMillis())
                runCurrent()
                assertEquals(day.plusDays(1), awaitItem())
                // The day after that a day later, and nothing in between: the same date isn't told again.
                advanceTimeBy(Duration.ofHours(23).toMillis())
                runCurrent()
                expectNoEvents()
                advanceTimeBy(Duration.ofHours(1).toMillis())
                runCurrent()
                assertEquals(day.plusDays(2), awaitItem())
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a new time zone or date counts at once`() =
        runTest {
            var zone = ZoneId.of("Europe/Berlin")
            val instant = ZonedDateTime.of(2026, 12, 14, 22, 0, 0, 0, zone).toInstant()
            val changes = MutableSharedFlow<Unit>()

            localDays(changes) { instant.plusMillis(testScheduler.currentTime).atZone(zone) }.test {
                assertEquals(day, awaitItem())
                runCurrent()
                // Six in the morning of the next day in Tokyo.
                zone = ZoneId.of("Asia/Tokyo")
                changes.emit(Unit)
                runCurrent()
                assertEquals(day.plusDays(1), awaitItem())
            }
        }

    @Test
    fun `midnight is the start of the next local day, also where the clocks skip it`() {
        val berlin = ZoneId.of("Europe/Berlin")
        assertEquals(
            ZonedDateTime.of(2026, 12, 15, 0, 0, 0, 0, berlin),
            nextMidnight(ZonedDateTime.of(2026, 12, 14, 23, 59, 59, 0, berlin)),
        )
        // Chile's clocks went from midnight straight to one o'clock on 11 September 2022.
        val santiago = ZoneId.of("America/Santiago")
        val start = nextMidnight(ZonedDateTime.of(2022, 9, 10, 20, 0, 0, 0, santiago))
        assertEquals(LocalDate.of(2022, 9, 11), start.toLocalDate())
        assertEquals(1, start.hour)
        assertFalse(start.isAfter(ZonedDateTime.of(2022, 9, 11, 1, 0, 0, 0, santiago)))
    }

    private fun showChecked(
        leftOut: List<Backdrop>,
        scrollTo: String,
    ) {
        val state =
            SettingsState(
                appVersion = "1.2.3",
                settings =
                    Settings(
                        appearance = Appearance(backdropOfTheDay = true, backdropsLeftOut = leftOut.map { it.name }),
                    ),
                today = day,
            )
        compose.setContent {
            CompositionLocalProvider(LocalBackdropBuilds provides BackdropBuilds.Now) {
                SettingsScreen(SettingsPage.Wallpaper, state, onAction = {}, zone = ZoneOffset.UTC)
            }
        }
        // A world's card by its name (#337), anything else by its text.
        compose.onNode(hasText(scrollTo) or hasContentDescription(scrollTo)).performScrollTo()
    }

    @Test
    fun `screenshot the world of the day`() {
        showChecked(listOf(Backdrop.NoirCity, Backdrop.HauntedMansion), scrollTo = "Old woods")
        compose.onRoot().captureRoboImage("SettingsScreen_wallpaper_world_of_the_day.png")
    }

    @Test
    fun `screenshot the world of the day's last worlds and the preview`() {
        showChecked(listOf(Backdrop.NoirCity, Backdrop.HauntedMansion), scrollTo = "Keep in sync")
        compose.onRoot().captureRoboImage("SettingsScreen_wallpaper_world_of_the_day_preview.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot the world of the day in German`() {
        showChecked(listOf(Backdrop.NoirCity, Backdrop.HauntedMansion), scrollTo = "Alter Wald")
        compose.onRoot().captureRoboImage("Settings_de_wallpaper_world_of_the_day.png")
    }
}

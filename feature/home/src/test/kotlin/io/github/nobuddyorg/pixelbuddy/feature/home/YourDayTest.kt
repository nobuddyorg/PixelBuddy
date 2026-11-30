package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSorter
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.data.usage.UseSpan
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyHabit
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.assertEquals

/** "Your day" (#101): the numbers the sky is drawn from, and how they show on a tap on the sky. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class YourDayTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val utc: ZoneId = ZoneOffset.UTC

    /** Monday 30 November 2026, 01:30 in UTC: the read reaches back into Sunday evening. */
    private val now = Instant.parse("2026-11-30T01:30:00Z")

    private fun ago(minutes: Long): Instant = now.minus(Duration.ofMinutes(minutes))

    private fun minutes(minutes: Long): Duration = Duration.ofMinutes(minutes)

    /**
     * Read at 01:30, from 22:30 the day before: 40 minutes in apps before midnight, 20 just after it and 25 until now;
     * unlocked twice before midnight and three times since.
     */
    private val use =
        PhoneUse(
            from = ago(180),
            to = now,
            spans = listOf(UseSpan(ago(140), ago(100)), UseSpan(ago(90), ago(70)), UseSpan(ago(25), now)),
            unlocks = listOf(ago(150), ago(95), ago(85), ago(60), ago(20)),
        )

    private fun day(
        state: WorldState? = WorldState(),
        focus: Boolean = false,
        stars: Boolean = false,
        accessMissing: Boolean = false,
        use: PhoneUse? = this.use,
    ) = YourDay.of(use, state, Duration.ofHours(2), focus, stars, accessMissing, utc)

    @Test
    fun `the numbers are today's, from midnight, and the last hour's, from the read`() {
        val day = day()

        assertEquals(minutes(45), day.today)
        assertEquals(minutes(25), day.lastHour)
        assertEquals(3, day.unlocks)
        assertEquals(Duration.ofHours(2), day.goal)
    }

    @Test
    fun `the sentence is the sky's, a storm before all, then focus, then the stars, then the clouds`() {
        assertEquals(DayLine.Clear, day(WorldState(clouds = 0)).line)
        assertEquals(DayLine.Few, day(WorldState(clouds = 1)).line)
        assertEquals(DayLine.Cloudy, day(WorldState(clouds = 2)).line)
        assertEquals(DayLine.Overcast, day(WorldState(clouds = 3)).line)
        // The stars only where the sky shows them: not by day, not under overcast weather.
        assertEquals(DayLine.Clear, day(WorldState(starry = true)).line)
        assertEquals(DayLine.Starry, day(WorldState(clouds = 1, starry = true), stars = true).line)
        assertEquals(DayLine.Focus, day(WorldState(starry = true), focus = true, stars = true).line)
        assertEquals(DayLine.Storm, day(WorldState(clouds = 1, storm = true), focus = true, stars = true).line)
        // Not judged yet: the clouds say nothing then.
        assertEquals(DayLine.Clear, day(state = null).line)
    }

    @Test
    fun `without the usage access it only says so, before the first read only the goal shows`() {
        assertEquals(YourDay(null, null, null, null, DayLine.NoAccess), day(accessMissing = true))
        assertEquals(YourDay(null, null, null, Duration.ofHours(2), null), day(use = null))
    }

    // The dialog.

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    private val busy = YourDay(minutes(85), minutes(25), 14, Duration.ofHours(2), DayLine.Cloudy)

    /** Over home with a cloudy sky, as it shows after a tap on it. */
    private fun showDialog(
        day: YourDay = busy,
        onOpenSettings: () -> Unit = {},
        onDismiss: () -> Unit = {},
    ) = compose.setContent {
        val sky = SkyScene(time = SkyTime.Day, clouds = false, nightSky = false, still = true, seed = 3)
        PixelBuddyTheme(PixelBuddyStyle(movingSky = sky)) {
            Box {
                val maps = app("Maps")
                HomeScreen(
                    home = HomeApps(listOf(maps), AppSorter(Locale.GERMANY).sort(listOf(maps))),
                    onAppClick = { _, _ -> },
                    onAppAction = {},
                    onOpenSettings = {},
                    icon = { AppIcon(it, icons, IconPreset.Default.style) },
                    skyHabit = SkyHabit(2),
                )
                YourDayDialog(day, onOpenSettings, onDismiss)
            }
        }
    }

    @Test
    fun `it shows the sky's sentence and the numbers, and its buttons do what they say`() {
        var settings = 0
        var closed = 0
        showDialog(onOpenSettings = { settings++ }, onDismiss = { closed++ })

        compose.onNode(hasPaneTitle("Your day")).assertIsDisplayed()
        compose.onNodeWithText("Clouds are gathering. They clear when the phone rests.").assertIsDisplayed()
        compose
            .onNodeWithText(
                "In apps today: 1 h 25 min\nIn the last hour: 25 min\nUnlocks today: 14\nYour daily goal: 2 h",
            ).assertIsDisplayed()

        compose.onNodeWithText("► Settings").performClick()
        assertEquals(1, settings)
        compose.onNodeWithText("► Close").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun `without the usage access only that shows, and the way to the settings`() {
        showDialog(YourDay(null, null, null, null, DayLine.NoAccess))

        compose.onNodeWithText("Usage access is missing, so the sky can't see your day.").assertIsDisplayed()
        compose.onNodeWithText("In apps today", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Your daily goal", substring = true).assertDoesNotExist()
        compose.onNodeWithText("► Settings").assertIsDisplayed()
    }

    @Test
    fun `screenshot Your day`() {
        showDialog()
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage("YourDayDialog.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot Your day in German`() {
        showDialog(busy.copy(line = DayLine.Overcast))

        compose.onNode(hasPaneTitle("Dein Tag")).assertIsDisplayed()
        compose.onNodeWithText("► Einstellungen").assertIsDisplayed()
        compose.onNodeWithText("► Schließen").assertIsDisplayed()
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage("YourDayDialog_de.png")
    }

    @Test
    @Config(qualifiers = "w320dp-h693dp-560dpi", fontScale = 2f)
    fun `Your day fits a small screen with the largest font and display size`() {
        showDialog()

        compose.onNodeWithText("► Settings").assertIsDisplayed()
        compose.onNodeWithText("► Close").assertIsDisplayed()
        compose.assertAccessible(48 * compose.density.density)
        compose.waitForIdle()
        compose.onNode(isDialog()).captureRoboImage("YourDayDialog_font_2x.png")
    }
}

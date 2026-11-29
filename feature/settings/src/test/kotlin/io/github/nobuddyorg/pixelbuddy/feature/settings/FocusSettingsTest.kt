package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.ComponentName
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSchedule
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSession
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNull

private fun launcherApp(
    label: String,
    work: Boolean = false,
): LauncherApp {
    val pkg = "pkg." + label.lowercase()
    return LauncherApp(
        key = AppKey(pkg, "$pkg.Main", if (work) 10 else 0),
        label = label,
        component = ComponentName(pkg, "$pkg.Main"),
        user = Process.myUserHandle(),
        isMainProfile = !work,
    )
}

/** Settings → Focus mode (#95). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class FocusSettingsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val folder = TemporaryFolder()

    private val maps = launcherApp("Maps")
    private val signal = launcherApp("Signal")
    private val teams = launcherApp("Teams", work = true)

    private val settings =
        MutableStateFlow(Settings(appearance = Settings().appearance.copy(clockFormat = ClockFormat.TwentyFourHour)))

    private fun focus(change: (FocusSettings) -> FocusSettings) {
        settings.value = settings.value.copy(focus = change(settings.value.focus))
    }

    // Monday 30 November 2026, 10:03:27 in UTC.
    private val clock = Clock.fixed(Instant.parse("2026-11-30T10:03:27Z"), ZoneOffset.UTC)

    private fun showRoute(startPage: SettingsPage = SettingsPage.Main) =
        compose.setContent {
            SettingsRoute(
                store = CrashReportStore(folder.root),
                appVersion = "1.2.3",
                settings = settings,
                onUpdate = { change -> settings.value = change(settings.value) },
                hiddenApps = flowOf(listOf(launcherApp("Bloat"))),
                apps = flowOf(listOf(maps, signal, teams)),
                ioDispatcher = Dispatchers.Unconfined,
                startPage = startPage,
                clock = clock,
            )
        }

    private fun open(title: String) = compose.onNodeWithText(title).performScrollTo().performClick()

    /** The main page's row for focus mode says [summary]. */
    private fun assertRow(summary: String) {
        compose.onNodeWithText("Focus mode").performScrollTo()
        assertEquals(
            listOf("Focus mode", summary),
            compose
                .onNode(hasText("Focus mode") and hasClickAction())
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .map { it.text },
        )
    }

    @Test
    fun `focus mode is off until apps are chosen, and starting needs them`() {
        showRoute()

        assertRow("Off")
        open("Focus mode")
        compose.onNodeWithText("► Start focus").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Choose the apps to pause first.").assertIsDisplayed()

        assertNull(settings.value.focus.session)
    }

    @Test
    fun `the apps to pause are chosen on a page of their own, hidden and work apps too`() {
        showRoute()
        open("Focus mode")

        compose.onNodeWithText("None yet").assertIsDisplayed()
        open("Choose apps")
        compose.onNodeWithText("These apps pause while a focus is on.").assertIsDisplayed()
        compose.onNodeWithText("Signal").performClick()
        compose.onNodeWithText("Teams (work)").performScrollTo().performClick()
        compose.onNodeWithText("Bloat").performScrollTo().performClick()
        compose.onNodeWithText("Bloat").performClick()

        assertEquals(setOf(signal.key, teams.key), settings.value.focus.apps)
        compose.onNodeWithText("Signal").assertIsOn()
        Espresso.pressBack()
        compose.onNodeWithText("Chosen: 2").assertIsDisplayed()
        Espresso.pressBack()
        assertRow("Apps: 2 · Schedules: 0")
    }

    @Test
    fun `how paused apps behave and how long a focus lasts are chosen, then it starts`() {
        focus { it.withApp(signal.key, on = true) }
        showRoute(startPage = SettingsPage.Focus)

        compose.onNodeWithText("Grey out").assertIsSelected()
        compose.onNodeWithText("Gone from home, the list and the search").assertIsDisplayed()
        compose.onNodeWithText("Hide").performClick()
        assertEquals(FocusBehavior.Hide, settings.value.focus.behavior)
        compose.onNodeWithText("1 h").performScrollTo().assertIsSelected()
        compose.onNodeWithText("2 h").performClick()
        assertEquals(120, settings.value.focus.minutes)
        compose.onNodeWithText("► Start focus").performScrollTo().performClick()

        // Two hours from 10:03:27, ending on the minute.
        assertEquals(
            FocusSession(clock.millis(), Instant.parse("2026-11-30T12:03:00Z").toEpochMilli()),
            settings.value.focus.session,
        )
        compose.onNodeWithText("Focus is on until 12:03.").assertIsDisplayed()
        compose.onNodeWithText("► Start focus").assertDoesNotExist()
        Espresso.pressBack()
        assertRow("On until 12:03")
    }

    @Test
    fun `while a focus is on its settings stay as they are and say how to end it`() {
        focus {
            FocusSettings(
                apps = setOf(signal.key),
                schedules = listOf(FocusSchedule()),
                session = FocusSession(clock.millis(), Instant.parse("2026-12-01T07:00:00Z").toEpochMilli()),
            )
        }
        showRoute(startPage = SettingsPage.Focus)

        compose.onNodeWithText("Focus is on until Tue 07:00.").assertIsDisplayed()
        compose.onNodeWithText("tap the countdown under the date on home", substring = true).assertIsDisplayed()
        listOf("► Start focus", "Choose apps", "Hide").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithText("GOOD TO KNOW").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the apps to pause are locked during a focus too`() {
        focus { FocusSettings(apps = setOf(signal.key), schedules = listOf(FocusSchedule(days = setOf(1)))) }
        // Monday 9:00 to 17:00: on at 10:03.
        showRoute(startPage = SettingsPage.FocusApps)

        compose.onNodeWithText("Focus is on until 17:00.").assertIsDisplayed()
        compose.onNodeWithText("Signal").assertDoesNotExist()
        Espresso.pressBack()
        compose.onNodeWithText("Focus is on until 17:00.").assertIsDisplayed()
    }

    @Test
    fun `apps chosen in a schedule's time don't lock their page before the next one is chosen`() {
        // Monday 9:00 to 17:00: on at 10:03 once an app is chosen.
        focus { FocusSettings(schedules = listOf(FocusSchedule(days = setOf(1)))) }
        showRoute()
        assertRow("Off")
        open("Focus mode")
        open("Choose apps")

        compose.onNodeWithText("Signal").performClick()
        compose.onNodeWithText("Maps").performClick()

        assertEquals(setOf(signal.key, maps.key), settings.value.focus.apps)
        compose.onNodeWithText("Focus is on until 17:00.").assertDoesNotExist()
        compose.onNodeWithText("Maps").assertIsOn()
        // Elsewhere it is on at once.
        Espresso.pressBack()
        compose.onNodeWithText("Focus is on until 17:00.").assertIsDisplayed()
        Espresso.pressBack()
        assertRow("On until 17:00")
    }

    @Test
    fun `the schedules are locked during a focus too`() {
        showPage(SettingsPage.FocusSchedules, sample.copy(focusUntil = "17:00"))

        compose.onNodeWithText("Focus is on until 17:00.").assertIsDisplayed()
        compose.onNodeWithText("Schedule 1").assertDoesNotExist()
        compose.onNodeWithText("► Add schedule").assertDoesNotExist()
    }

    /** The slider [label] of the [index]th schedule. */
    private fun slider(
        label: String,
        index: Int = 0,
    ) = compose.onAllNodes(
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(label)),
    )[index]

    @Test
    fun `schedules are added off, changed, switched on and removed, at most three`() {
        focus { it.withApp(signal.key, on = true) }
        showRoute(startPage = SettingsPage.Focus)
        open("None: a focus starts only when you start it")

        // Off at first: Monday to Friday, 9 to 5, would start a focus right now (10:03 on a Monday).
        compose.onNodeWithText("► Add schedule").performClick()
        assertEquals(listOf(FocusSchedule(enabled = false)), settings.value.focus.schedules)
        compose.onNodeWithText("Mon–Fri 09:00–17:00").assertIsDisplayed().assertIsOff()
        compose.onNodeWithContentDescription("Saturday").performClick()
        assertEquals(
            (1..6).toSet(),
            settings.value.focus.schedules
                .single()
                .days,
        )
        compose.onNodeWithContentDescription("Monday").assertIsOn()
        compose.onNodeWithContentDescription("Sunday").assertIsOff()
        slider("Starts").performSemanticsAction(SemanticsActions.SetProgress) { it(36f) }
        slider("Ends").performSemanticsAction(SemanticsActions.SetProgress) { it(42f) }
        compose.onNodeWithText("Schedule 1").performClick()
        assertEquals(
            FocusSchedule(days = (1..6).toSet(), start = 18 * 60, end = 21 * 60),
            settings.value.focus.schedules
                .single(),
        )

        compose.onNodeWithText("► Add schedule").performScrollTo().performClick()
        compose.onNodeWithText("► Add schedule").performScrollTo().performClick()
        assertEquals(3, settings.value.focus.schedules.size)
        compose.onNodeWithText("► Add schedule").assertDoesNotExist()
        compose.onNodeWithText("Schedule 1").performScrollTo()
        compose.onAllNodes(hasText("► Remove schedule"))[0].performClick()
        assertEquals(List(2) { FocusSchedule(enabled = false) }, settings.value.focus.schedules)
        compose.onNodeWithText("► Add schedule").performScrollTo().assertIsDisplayed()

        // Switched on during its time, it starts a focus at once; the page stays, so a mistaken switch can be undone.
        compose.onNodeWithText("Schedule 1").performScrollTo().performClick()
        compose.onNodeWithText("Focus is on until 17:00.").assertDoesNotExist()
        compose.onNodeWithText("Schedule 1").assertIsOn().performClick()
        assertEquals(List(2) { FocusSchedule(enabled = false) }, settings.value.focus.schedules)
        compose.onNodeWithText("Schedule 1").performClick()
        Espresso.pressBack()
        compose.onNodeWithText("Focus is on until 17:00.").assertIsDisplayed()
    }

    @Test
    fun `the focus page sums up the schedules that are on`() {
        focus {
            FocusSettings(
                schedules =
                    listOf(
                        FocusSchedule(),
                        FocusSchedule(enabled = false),
                        FocusSchedule(days = setOf(1, 2, 3), start = 18 * 60, end = 20 * 60),
                    ),
            )
        }
        showRoute(startPage = SettingsPage.Focus)

        compose.onNodeWithText("Mon–Fri 09:00–17:00 · Mon–Wed 18:00–20:00").performScrollTo().assertIsDisplayed()
        focus { it.copy(schedules = it.schedules.map { schedule -> schedule.copy(enabled = false) }) }
        compose.onNodeWithText("All off").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a schedule that ends before it starts runs into the next day`() {
        focus { FocusSettings(schedules = listOf(FocusSchedule(days = setOf(1, 2, 3), start = 22 * 60, end = 7 * 60))) }
        showRoute(startPage = SettingsPage.FocusSchedules)

        compose.onNodeWithText("Mon–Wed 22:00–07:00").assertIsDisplayed()
        compose.onNodeWithText("07:00 (next day)").assertIsDisplayed()
    }

    @Test
    fun `days read in the week's order where the phone is, runs of three or more as one`() {
        assertEquals("Mon–Fri", dayRuns((1..5).toSet(), Locale.UK))
        assertEquals("Sat, Sun", dayRuns(setOf(6, 7), Locale.UK))
        assertEquals("Mon, Wed, Fri", dayRuns(setOf(1, 3, 5), Locale.UK))
        assertEquals("Mon–Sun", dayRuns((1..7).toSet(), Locale.UK))
        // Over the end of the week.
        assertEquals("Wed, Sat–Mon", dayRuns(setOf(6, 7, 1, 3), Locale.UK))
        // In the US the week starts on Sunday: a weekend reads the same.
        assertEquals("Sat, Sun", dayRuns(setOf(6, 7), Locale.US))
        assertEquals("Sat–Tue", dayRuns(setOf(7, 1, 2, 6), Locale.US))
        assertEquals("Sun–Sat", dayRuns((1..7).toSet(), Locale.US))
        assertEquals("Mo.–Fr.", dayRuns((1..5).toSet(), Locale.GERMANY))
        assertEquals("", dayRuns(emptySet(), Locale.UK))
    }

    @Test
    fun `times read like home's clock`() {
        assertEquals("09:00", focusTime(9 * 60, is24Hour = true, Locale.UK))
        assertEquals("10:30 PM", focusTime(22 * 60 + 30, is24Hour = false, Locale.US))
        assertEquals("23:59", focusTime(2000, is24Hour = true, Locale.UK))
    }

    // Screenshots

    private val sample =
        SettingsState(
            appVersion = "1.2.3",
            settings =
                Settings(
                    focus =
                        FocusSettings(
                            apps = setOf(signal.key, teams.key),
                            behavior = FocusBehavior.Ask,
                            schedules =
                                listOf(
                                    FocusSchedule(),
                                    FocusSchedule(days = setOf(6, 7), start = 22 * 60, end = 7 * 60, enabled = false),
                                ),
                            minutes = 25,
                        ),
                ),
            apps = listOf(maps, signal, teams),
        )

    private fun showPage(
        page: SettingsPage,
        state: SettingsState = sample,
    ) = compose.setContent { SettingsScreen(page, state, onAction = {}, zone = ZoneOffset.UTC) }

    @Test
    fun `the focus pages are accessible, also while a focus is on`() {
        var page by mutableStateOf(SettingsPage.Focus)
        var until by mutableStateOf<String?>(null)
        compose.setContent { SettingsScreen(page, sample.copy(focusUntil = until), onAction = {}) }
        listOf(null, "17:30").forEach { on ->
            until = on
            listOf(SettingsPage.Focus, SettingsPage.FocusApps, SettingsPage.FocusSchedules).forEach {
                page = it
                compose.waitForIdle()
                compose.assertAccessible(48 * compose.density.density)
            }
        }
    }

    @Test
    fun `screenshot focus mode`() {
        showPage(SettingsPage.Focus)
        compose.onRoot().captureRoboImage("SettingsScreen_focus.png")
    }

    @Test
    fun `screenshot focus schedules`() {
        showPage(SettingsPage.FocusSchedules)
        compose.onRoot().captureRoboImage("SettingsScreen_focus_schedules.png")
    }

    @Test
    fun `screenshot focus mode while it is on`() {
        showPage(SettingsPage.Focus, sample.copy(focusUntil = "17:30"))
        compose.onNodeWithText("Focus is on until 17:30.").assertIsDisplayed()
        compose.onRoot().captureRoboImage("SettingsScreen_focus_on.png")
    }
}

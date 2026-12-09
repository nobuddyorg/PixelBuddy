package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.focus.RunningFocus
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.usage.LimitState
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals

/** The launch gate (#178): focus first, then the time limit, then the pause; one question is enough. */
@RunWith(AndroidJUnit4::class)
class LaunchGateTest {
    private val signal = launcherApp("Signal")
    private val teams = launcherApp("Teams", work = true)
    private val end = Instant.parse("2026-11-30T11:00:00Z")
    private val focus = RunningFocus(Instant.parse("2026-11-30T10:00:00Z"), end)
    private val upToday = LimitState(used = Duration.ofMinutes(31), limit = Duration.ofMinutes(30))
    private val timeLeft = LimitState(used = Duration.ofMinutes(10), limit = Duration.ofMinutes(30))

    private fun decide(
        app: LauncherApp = signal,
        focus: RunningFocus? = null,
        focusApps: Set<AppKey> = setOf(signal.key, teams.key),
        behavior: FocusBehavior = FocusBehavior.GreyOut,
        limit: LimitState? = null,
        atLimit: LimitAction = LimitAction.Ask,
        pauseApps: Set<AppKey> = emptySet(),
        answered: Boolean = false,
    ) = LaunchGate.decide(app, focus, focusApps, behavior, limit, atLimit, pauseApps, answered)

    @Test
    fun `without a focus, a limit or a pause the app opens`() {
        assertEquals(GateStep.Open, decide())
        assertEquals(GateStep.Open, decide(limit = timeLeft))
    }

    @Test
    fun `a focus keeps its apps shut, or asks first, and says until when`() {
        assertEquals(GateStep.Blocked(end), decide(focus = focus))
        assertEquals(GateStep.Blocked(end), decide(focus = focus, behavior = FocusBehavior.Hide))
        assertEquals(GateStep.AskFocus(end), decide(focus = focus, behavior = FocusBehavior.Ask))
        // Other apps aren't paused.
        assertEquals(GateStep.Open, decide(focus = focus, focusApps = setOf(teams.key)))
    }

    @Test
    fun `the focus comes before the time limit`() {
        assertEquals(GateStep.AskFocus(end), decide(focus = focus, behavior = FocusBehavior.Ask, limit = upToday))
    }

    @Test
    fun `an app whose time is up asks first if so chosen, else opens marked`() {
        assertEquals(GateStep.AskLimit(upToday), decide(limit = upToday))
        assertEquals(GateStep.Open, decide(limit = upToday, atLimit = LimitAction.Mark))
    }

    @Test
    fun `work apps have no limit`() {
        assertEquals(GateStep.Open, decide(app = teams, limit = upToday))
    }

    @Test
    fun `the pause comes last`() {
        assertEquals(GateStep.Pause, decide(pauseApps = setOf(signal.key)))
        assertEquals(
            GateStep.AskLimit(upToday),
            decide(limit = upToday, pauseApps = setOf(signal.key)),
        )
    }

    @Test
    fun `one question is enough - opened anyway, only the pause is left`() {
        val answered = decide(focus = focus, behavior = FocusBehavior.Ask, limit = upToday, answered = true)
        assertEquals(GateStep.Open, answered)
        assertEquals(GateStep.Pause, decide(limit = upToday, pauseApps = setOf(signal.key), answered = true))
    }
}

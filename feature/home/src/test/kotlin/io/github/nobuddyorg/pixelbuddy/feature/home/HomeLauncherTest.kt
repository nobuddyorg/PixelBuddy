package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.unit.IntRect
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LaunchResult
import io.github.nobuddyorg.pixelbuddy.core.data.focus.RunningFocus
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.usage.LimitState
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Home's launch pipeline without Compose (#253): what each step of the gate does, "Open anyway" through the gate again,
 * counting only what really opened, and Home ending the pause and the questions.
 */
@RunWith(AndroidJUnit4::class)
class HomeLauncherTest {
    private val signal = launcherApp("Signal")
    private val maps = launcherApp("Maps")
    private val now = Instant.parse("2026-11-30T10:30:00Z")
    private val end = Instant.parse("2026-11-30T11:00:00Z")
    private val focus = RunningFocus(Instant.parse("2026-11-30T10:00:00Z"), end)
    private val upToday = LimitState(used = Duration.ofMinutes(31), limit = Duration.ofMinutes(30))

    private var inputs = GateInputs()
    private var countsOn = true
    private val messages = mutableListOf<LaunchMessage>()
    private val counted = mutableListOf<Pair<AppKey, Instant>>()

    /** Where each launch opened from, in order; whether it opens is up to [opens]. */
    private val launches = mutableListOf<LaunchFrom?>()
    private var opens = true

    private val launcher =
        HomeLauncher(
            // Unconfined: the count is stored before open returns.
            scope = CoroutineScope(Dispatchers.Unconfined),
            inputs = { inputs },
            untilText = { "until $it" },
            onMessage = { messages += it },
            launchShortcut = { if (opens) LaunchResult.Launched else LaunchResult.Failed(IllegalStateException()) },
            record = { app, at -> counted += app to at },
            countsOn = { countsOn },
            now = { now },
        )

    private val tapped = LaunchFrom(IntRect(0, 0, 48, 48))

    private fun open(from: LaunchFrom? = tapped) =
        launcher.open(signal, from) { at ->
            launches += at
            opens
        }

    @Test
    fun `without a focus, a limit or a pause the app opens at once from where it was tapped, and counts`() {
        open()

        assertEquals(listOf<LaunchFrom?>(tapped), launches)
        assertEquals(listOf(signal.key to now), counted)
        assertFalse(launcher.covers)
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `a launch that failed doesn't count`() {
        opens = false
        open()

        assertEquals(1, launches.size)
        assertTrue(counted.isEmpty())
    }

    @Test
    fun `an app that failed to start is said by its name, and doesn't count`() {
        launcher.openApp(signal) { LaunchResult.Failed(IllegalStateException()) }
        assertEquals(listOf<LaunchMessage>(LaunchMessage.Failed("Signal")), messages)
        assertTrue(counted.isEmpty())

        launcher.openApp(signal) { LaunchResult.Launched }
        assertEquals(listOf(signal.key to now), counted)
        assertEquals(1, messages.size)
    }

    @Test
    fun `a shortcut is said by its own name when it fails, and counts for its app when it opens`() {
        val shortcut = AppShortcut(signal, "chat", "New chat")
        opens = false
        launcher.openShortcut(shortcut)
        assertEquals(listOf<LaunchMessage>(LaunchMessage.Failed("New chat")), messages)
        assertTrue(counted.isEmpty())

        opens = true
        launcher.openShortcut(shortcut)
        assertEquals(listOf(signal.key to now), counted)
    }

    @Test
    fun `while the most used apps are off, nothing counts`() {
        countsOn = false
        open()

        assertEquals(1, launches.size)
        assertTrue(counted.isEmpty())
    }

    @Test
    fun `a focus that keeps the app shut says until when, and nothing opens`() {
        inputs = GateInputs(focus = focus, focusApps = setOf(signal.key), focusBehavior = FocusBehavior.GreyOut)
        open()

        assertEquals(listOf<LaunchMessage>(LaunchMessage.FocusPaused(signal, end)), messages)
        assertTrue(launches.isEmpty())
        assertFalse(launcher.covers)
    }

    @Test
    fun `a focus that asks first asks, and Open anyway opens through the gate again`() {
        inputs = GateInputs(focus = focus, focusApps = setOf(signal.key), focusBehavior = FocusBehavior.Ask)
        open()

        val question = assertNotNull(launcher.asking)
        assertEquals(signal, question.app)
        assertEquals("until $end", question.until)
        assertTrue(launcher.covers)
        assertTrue(launches.isEmpty())

        launcher.openPastFocus()
        assertNull(launcher.asking)
        assertEquals(listOf<LaunchFrom?>(tapped), launches)
        assertEquals(listOf(signal.key to now), counted)
    }

    @Test
    fun `keeping the app shut at the focus's question opens nothing`() {
        inputs = GateInputs(focus = focus, focusApps = setOf(signal.key), focusBehavior = FocusBehavior.Ask)
        open()
        launcher.keepShut()

        assertNull(launcher.asking)
        assertTrue(launches.isEmpty())
        assertTrue(counted.isEmpty())
    }

    @Test
    fun `an app whose time is up asks first, and Open anyway opens it`() {
        inputs = GateInputs(limits = mapOf(signal.key to upToday), atLimit = LimitAction.Ask)
        open()

        val limit = assertNotNull(launcher.limitAsking)
        assertEquals(signal, limit.app)
        assertEquals(upToday, limit.state)
        assertTrue(launches.isEmpty())

        launcher.openPastLimit()
        assertNull(launcher.limitAsking)
        assertEquals(1, launches.size)
        assertEquals(1, counted.size)
    }

    @Test
    fun `Not now at the time limit opens nothing`() {
        inputs = GateInputs(limits = mapOf(signal.key to upToday), atLimit = LimitAction.Ask)
        open()
        launcher.dismissLimit()

        assertNull(launcher.limitAsking)
        assertTrue(launches.isEmpty())
    }

    @Test
    fun `an app with a pause opens after it, out of the pause's icon, and only then counts`() {
        inputs = GateInputs(pauseApps = setOf(signal.key))
        open()

        val pause = assertNotNull(launcher.pending)
        assertEquals(signal, pause.app)
        assertTrue(launches.isEmpty())
        assertTrue(counted.isEmpty())

        val icon = LaunchFrom(IntRect(100, 200, 148, 248))
        launcher.openAfterPause(icon)
        assertNull(launcher.pending)
        assertEquals(listOf<LaunchFrom?>(icon), launches)
        assertEquals(1, counted.size)
    }

    @Test
    fun `a pause ended without the app opens nothing`() {
        inputs = GateInputs(pauseApps = setOf(signal.key))
        open()
        launcher.endPause()

        assertNull(launcher.pending)
        assertTrue(launches.isEmpty())
        assertTrue(counted.isEmpty())
    }

    @Test
    fun `Open anyway still leaves the pause, but no second question`() {
        inputs =
            GateInputs(
                focus = focus,
                focusApps = setOf(signal.key),
                focusBehavior = FocusBehavior.Ask,
                limits = mapOf(signal.key to upToday),
                pauseApps = setOf(signal.key),
            )
        open()
        launcher.openPastFocus()

        assertNull(launcher.limitAsking)
        assertNotNull(launcher.pending)
        assertTrue(launches.isEmpty())
    }

    @Test
    fun `the gate reads home as it is at each tap`() {
        inputs = GateInputs(pauseApps = setOf(signal.key))
        open()
        launcher.endPause()

        inputs = GateInputs()
        open()
        assertEquals(1, launches.size)
    }

    @Test
    fun `Home (a new reset key) ends the pause and the questions`() {
        inputs = GateInputs(pauseApps = setOf(signal.key))
        open()
        inputs = GateInputs(focus = focus, focusApps = setOf(maps.key), focusBehavior = FocusBehavior.Ask)
        launcher.open(maps) { true }
        inputs = GateInputs(limits = mapOf(signal.key to upToday))
        open()
        assertNotNull(launcher.pending)
        assertNotNull(launcher.asking)
        assertNotNull(launcher.limitAsking)

        // The same key, as each composition passes it, keeps them.
        launcher.at(0)
        assertNotNull(launcher.pending)
        assertNotNull(launcher.asking)
        assertNotNull(launcher.limitAsking)

        launcher.at(1)

        assertNull(launcher.pending)
        assertNull(launcher.asking)
        assertNull(launcher.limitAsking)
        assertFalse(launcher.covers)
        // Nothing is left to answer: the old answers open nothing.
        launcher.openAfterPause(null)
        launcher.openPastFocus()
        launcher.openPastLimit()
        assertTrue(launches.isEmpty())
        assertTrue(counted.isEmpty())
    }
}

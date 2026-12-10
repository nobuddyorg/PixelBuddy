package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LaunchResult
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.focus.RunningFocus
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.usage.LimitState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * What the launch gate ([LaunchGate], #178) reads, as home has it when an app is opened: the running [focus] and the
 * apps it pauses (#95), today's [limits] and what happens at one (#97), the apps with a pause before them (#98).
 */
internal data class GateInputs(
    val focus: RunningFocus? = null,
    val focusApps: Set<AppKey> = emptySet(),
    val focusBehavior: FocusBehavior? = null,
    val limits: Map<AppKey, LimitState> = emptyMap(),
    val atLimit: LimitAction = LimitAction.Ask,
    val pauseApps: Set<AppKey> = emptySet(),
)

/** What [HomeLauncher] has to say (#253); home words it and shows it as a toast. */
internal sealed interface LaunchMessage {
    /** A focus keeps [app] shut until [until] (#95). */
    data class FocusPaused(
        val app: LauncherApp,
        val until: Instant,
    ) : LaunchMessage

    /** What is called [label] couldn't be opened: removed, disabled, its profile off. */
    data class Failed(
        val label: String,
    ) : LaunchMessage
}

/**
 * Home's launch pipeline (#253): every app home opens goes through [open], which asks [LaunchGate] and acts on its
 * step: says a focus keeps it shut, asks the focus's or the time limit's question ([asking], [limitAsking]), shows the
 * pause before it ([pending]) or opens it. "Open anyway" goes through the gate again, answered, so only the pause is
 * left. An app counts for the most used apps ([record], while [countsOn]) only once it really opened, at the very end.
 *
 * A plain class, one per home (a second home next to the one the Home button opens asks its own questions), made by
 * HomeRoute. It reads nothing itself: the gate's [inputs] come from HomeRoute at the moment of the tap, so nothing is
 * read while home is stopped, and [onMessage] leaves the words and the toast to it. [untilText] words when a focus ends
 * for its question, as it is when asked.
 */
internal class HomeLauncher(
    private val scope: CoroutineScope,
    private val inputs: () -> GateInputs,
    private val untilText: (Instant) -> String,
    private val onMessage: (LaunchMessage) -> Unit,
    private val launchShortcut: (AppShortcut) -> LaunchResult,
    /** Counts a launch for the most used apps; null while there are none. */
    private val record: (suspend (AppKey, Instant) -> Unit)? = null,
    /** Whether the most used apps are on, as stored now, not a default while reading. */
    private val countsOn: suspend () -> Boolean = { true },
    private val now: () -> Instant = Instant::now,
    /** Home's reset key the launcher starts at; see [at]. */
    resetKey: Int = 0,
) {
    /** The reset key of the last composition; not state: nothing is drawn from it. */
    private var resetKey = resetKey

    /** The pause before an app opens (#98) and what opens after it. */
    var pending: PendingLaunch? by mutableStateOf(null)
        private set

    /** A paused app's question, with "Ask first" (#95). */
    var asking: FocusQuestion? by mutableStateOf(null)
        private set

    /** The question before an app whose time is up opens (#97). */
    var limitAsking: PendingLimit? by mutableStateOf(null)
        private set

    /** Whether the pause or a question lies over home. */
    val covers: Boolean
        get() = pending != null || asking != null || limitAsking != null

    /**
     * Opens [app] through the gate. [launch] opens it from [from], or from the pause's icon, and says whether it opened:
     * only then it counts for the most used apps.
     */
    fun open(
        app: LauncherApp,
        from: LaunchFrom? = null,
        launch: (LaunchFrom?) -> Boolean,
    ) = open(app, from, answered = false, launch)

    /** Opens [app] through the gate with [start], which says how it went; a failure is said. */
    fun openApp(
        app: LauncherApp,
        from: LaunchFrom? = null,
        start: (LaunchFrom?) -> LaunchResult,
    ) = open(app, from) { at -> said(start(at), app.label) }

    /** Starts [shortcut] through its app's gate, or says it couldn't; it counts for its app among the most used. */
    fun openShortcut(shortcut: AppShortcut) = open(shortcut.app) { said(launchShortcut(shortcut), shortcut.label) }

    /** One more launch of [app] for the most used apps, if they are on. */
    fun counted(app: LauncherApp) {
        val count = record ?: return
        val at = now()
        scope.launch { if (countsOn()) count(app.key, at) }
    }

    /** "► Open" at the end of the pause: the app opens out of the pause's icon at [from]. */
    fun openAfterPause(from: LaunchFrom?) {
        val launch = pending ?: return
        pending = null
        launch.launch(from)
    }

    /** The pause ends without the app: let go, or home left. */
    fun endPause() {
        pending = null
    }

    /** "Open anyway" at the focus's question: through the gate again, answered. */
    fun openPastFocus() {
        val question = asking ?: return
        asking = null
        question.open()
    }

    /** The focus's question ends with the app kept shut. */
    fun keepShut() {
        asking = null
    }

    /** "Open anyway" at the time limit's question: through the gate again, answered. */
    fun openPastLimit() {
        val limit = limitAsking ?: return
        limitAsking = null
        limit.open()
    }

    /** The time limit's question ends without the app. */
    fun dismissLimit() {
        limitAsking = null
    }

    /**
     * The launcher at Home's [resetKey]: a new one (Home was pressed) ends the pause and the questions, like any other
     * view, before anything reads them, so they are gone in the same frame. Called by HomeRoute as it composes.
     */
    fun at(resetKey: Int): HomeLauncher {
        if (resetKey != this.resetKey) {
            this.resetKey = resetKey
            pending = null
            asking = null
            limitAsking = null
        }
        return this
    }

    private fun open(
        app: LauncherApp,
        from: LaunchFrom?,
        answered: Boolean,
        launch: (LaunchFrom?) -> Boolean,
    ) {
        val gate = inputs()
        val step =
            LaunchGate.decide(
                app = app,
                focus = gate.focus,
                focusApps = gate.focusApps,
                focusBehavior = gate.focusBehavior,
                limit = gate.limits[app.key],
                atLimit = gate.atLimit,
                pauseApps = gate.pauseApps,
                answered = answered,
            )
        val again = { open(app, from, answered = true, launch) }
        val opened: (LaunchFrom?) -> Unit = { at -> if (launch(at)) counted(app) }
        when (step) {
            is GateStep.Blocked -> onMessage(LaunchMessage.FocusPaused(app, step.until))
            is GateStep.AskFocus -> asking = FocusQuestion(app, untilText(step.until), again)
            is GateStep.AskLimit -> limitAsking = PendingLimit(app, step.state, again)
            GateStep.Pause -> pending = PendingLaunch(app, opened)
            GateStep.Open -> opened(from)
        }
    }

    private fun said(
        result: LaunchResult,
        label: String,
    ): Boolean {
        if (result is LaunchResult.Failed) onMessage(LaunchMessage.Failed(label))
        return result is LaunchResult.Launched
    }
}

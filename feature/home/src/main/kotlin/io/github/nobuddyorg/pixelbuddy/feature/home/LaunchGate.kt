package io.github.nobuddyorg.pixelbuddy.feature.home

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.focus.RunningFocus
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.usage.LimitState
import java.time.Instant

/** What the launch gate does with an app home is about to open (#178); home turns each step into what it shows. */
internal sealed interface GateStep {
    /** A focus pauses it (#95): it stays shut, and home says until when. */
    data class Blocked(
        val until: Instant,
    ) : GateStep

    /** A focus pauses it and asks first (#95): open it anyway until [until]? */
    data class AskFocus(
        val until: Instant,
    ) : GateStep

    /** Its daily time is up and the limits ask first (#97). */
    data class AskLimit(
        val state: LimitState,
    ) : GateStep

    /** It has a pause before it opens (#98). */
    data object Pause : GateStep

    /** It opens at once. */
    data object Open : GateStep
}

/**
 * The one way home opens an app, also one a gesture opens (#96), its shortcuts (#17), its notification from its
 * menu (#92) and a search handed to it (#231), as a pure decision (#178): an app a [focus] pauses ([focusApps], #95) stays shut, or asks first with
 * [FocusBehavior.Ask]; then an app whose daily time is up asks first, if [atLimit] says so (#97); then it opens, after
 * its pause if it has one ([pauseApps], #98). One question is enough: once one was [answered] ("Open anyway"), only the
 * pause is left. Work apps have no limit: Android keeps their use apart.
 */
internal object LaunchGate {
    fun decide(
        app: LauncherApp,
        focus: RunningFocus?,
        focusApps: Set<AppKey>,
        focusBehavior: FocusBehavior?,
        limit: LimitState?,
        atLimit: LimitAction,
        pauseApps: Set<AppKey>,
        answered: Boolean = false,
    ): GateStep {
        if (!answered && focus != null && app.key in focusApps) {
            return if (focusBehavior == FocusBehavior.Ask) GateStep.AskFocus(focus.end) else GateStep.Blocked(focus.end)
        }
        if (!answered && app.isMainProfile && limit?.reached == true && atLimit == LimitAction.Ask) {
            return GateStep.AskLimit(limit)
        }
        return if (app.key in pauseApps) GateStep.Pause else GateStep.Open
    }
}

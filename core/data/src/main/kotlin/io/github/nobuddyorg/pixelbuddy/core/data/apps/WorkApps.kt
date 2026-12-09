package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.content.Context
import android.os.UserHandle
import android.os.UserManager

/** What asking to turn work apps on or off gave (#268). */
enum class WorkAppsSwitch {
    /** Android turned them on or off; home reloads the apps as the profile changes. */
    Done,

    /**
     * Not yet: Android shows its own screen first, e.g. to unlock the work profile, or does nothing. Nothing to say:
     * home follows once the profile changes.
     */
    Pending,

    /** Android doesn't allow it: only the default home app may, while it is on screen, or the profile can't pause. */
    Refused,
}

/**
 * Turns the apps of a work profile off and on again (#268), like Android's own "Work apps" switch: a seam over
 * [UserManager.requestQuietModeEnabled], so home can be tested with a fake. Whether a profile is paused now comes with
 * the apps ([AppState.ProfilePaused]), read by [UserManager.isQuietModeEnabled] at every load.
 */
fun interface WorkApps {
    /** Asks Android to pause ([paused]) or resume the apps of [user]'s profile. Never throws. */
    fun setPaused(
        user: UserHandle,
        paused: Boolean,
    ): WorkAppsSwitch
}

/** [WorkApps] through [UserManager]; Android allows it only for the default home app while it is on screen. */
class PlatformWorkApps(
    context: Context,
) : WorkApps {
    private val userManager = context.getSystemService(UserManager::class.java)

    override fun setPaused(
        user: UserHandle,
        paused: Boolean,
    ): WorkAppsSwitch =
        try {
            if (userManager.requestQuietModeEnabled(paused, user)) WorkAppsSwitch.Done else WorkAppsSwitch.Pending
        } catch (_: SecurityException) {
            // Not the default home app in front.
            WorkAppsSwitch.Refused
        } catch (_: IllegalArgumentException) {
            // Not a profile that can be paused, e.g. a clone.
            WorkAppsSwitch.Refused
        }
}

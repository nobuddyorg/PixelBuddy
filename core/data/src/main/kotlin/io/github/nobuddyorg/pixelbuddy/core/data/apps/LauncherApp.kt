package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.content.ComponentName
import android.os.UserHandle
import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * Stable identity of a launchable activity. [userSerial] is the user's serial number, which, unlike the user id,
 * survives reboots, so keys can be stored (favorites, hidden apps, overrides). The property names are part of the
 * settings file format: don't rename them.
 */
@Serializable
data class AppKey(
    val packageName: String,
    val activityName: String,
    val userSerial: Long,
) {
    /** The key as one string, e.g. for list keys that must fit into a Bundle. */
    val id: String get() = "$packageName/$activityName/$userSerial"
}

/** A launchable activity of a visible profile (main or work profile). */
data class LauncherApp(
    val key: AppKey,
    /** The name shown and read by TalkBack: the one the user gave the app (#99), or else its own. */
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    /** False for apps in a work profile. */
    val isMainProfile: Boolean,
    /** Which profile it is from (#268); before Android 15 every other one is [Profile.Work]. */
    val profile: Profile = if (isMainProfile) Profile.Main else Profile.Work,
    /** False for system apps, which can only be disabled. */
    val canUninstall: Boolean = true,
    /** The app's own name, also while the user calls it something else (#99); the search finds both. */
    val originalLabel: String = label,
    /** What the app says it is, for suggested groups (#91); most apps say nothing. */
    val category: AppCategory = AppCategory.None,
    /** Whether it can be used right now, or why not (#270). */
    val state: AppState = AppState.Normal,
    /** Until when the app is marked as new (#270); null for one that was there before, or came with a restore. */
    val newUntil: Instant? = null,
) {
    /** Whether the user gave the app a name of its own (#99). */
    val isRenamed: Boolean get() = label != originalLabel
}

/** What kind of profile an app is from (#268), so a clone isn't called a work app. */
enum class Profile {
    Main,
    Work,
    Clone,

    /** A profile type home doesn't know, named neutrally. */
    Other,
}

/** Whether an app can be used right now (#270). Each but [Normal] is drawn greyed, with a word after the name. */
enum class AppState {
    Normal,

    /** Archived by Android (15+) to free space; a tap asks to restore it. */
    Archived,

    /** Paused by the phone, e.g. by an app timer of Digital Wellbeing or a device admin. */
    Suspended,

    /** In a work profile that is paused. */
    ProfilePaused,
}

/** A [LauncherApp] with its alphabet-rail section: `A`–`Z` or [AppSorter.OTHER_SECTION]. */
data class AppListEntry(
    val app: LauncherApp,
    val section: String,
)

sealed interface LaunchResult {
    data object Launched : LaunchResult

    /** The app was removed, disabled or its profile is unavailable. */
    data class Failed(
        val reason: Throwable,
    ) : LaunchResult
}

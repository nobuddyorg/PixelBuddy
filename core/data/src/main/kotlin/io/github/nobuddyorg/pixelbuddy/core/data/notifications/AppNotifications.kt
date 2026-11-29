package io.github.nobuddyorg.pixelbuddy.core.data.notifications

import android.content.Intent
import android.os.UserHandle
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.time.Duration

/**
 * One notification an app shows (#24), as far as home needs it. Held in memory only: never stored, logged or put
 * into crash reports.
 */
data class AppNotification(
    /** The system's key, to open or dismiss it. */
    val key: String,
    val packageName: String,
    val user: UserHandle,
    val title: String,
    val text: String,
    val postedAt: Long,
    /** The user may dismiss it (not ongoing). */
    val clearable: Boolean,
    /** Android shows it as silent: low or min importance (#92). */
    val silent: Boolean = false,
)

/** Notifications of the apps on home, through the opt-in notification access (#24). */
interface AppNotifications {
    /** Whether the notification access is granted and connected. */
    val connected: StateFlow<Boolean>

    /** Every notification that would show a badge, newest first. Empty while not [connected]. */
    val active: StateFlow<List<AppNotification>>

    /** Opens the notification like the shade does; false if it can't (gone, no action). */
    fun open(key: String): Boolean

    fun dismiss(key: String)

    /** Opens the system screen where the notification access is granted. */
    fun settingsIntent(): Intent

    /** Whether the user granted the access in Android's settings (#100); it can be granted and not [connected] yet. */
    fun isGranted(): Boolean = connected.value

    /**
     * Asks Android to connect the listener again (#92); nothing while connected. That brings back a listener PixelBuddy
     * let go of itself; one Android dropped by itself needs [forceReconnect].
     */
    fun reconnect() {}

    /**
     * Makes Android connect a listener it dropped by itself, which [reconnect] can't bring back (#92); nothing while
     * connected or not granted. Only from a screen that shows, at most once each time it comes back ([connectAgain]).
     */
    fun forceReconnect() {}
}

/** How far the notification access is (#100): media controls need it granted, the dots also connected. */
enum class NotificationAccess { NotGranted, Disconnected, Connected }

/** The access as it is right now; asks Android for the grant, so only when a screen shows (#100). */
fun AppNotifications.access(): NotificationAccess =
    when {
        connected.value -> NotificationAccess.Connected
        isGranted() -> NotificationAccess.Disconnected
        else -> NotificationAccess.NotGranted
    }

/** How long Android has to connect a granted listener again before PixelBuddy tries harder, or says so (#92, #100). */
val ReconnectGrace: Duration = Duration.ofSeconds(5)

/**
 * For a screen that shows while the access is granted but the listener isn't connected (#92): asks Android at once
 * ([AppNotifications.reconnect]) and, if it still isn't connected after [ReconnectGrace], forces it
 * ([AppNotifications.forceReconnect]) if [mayForce]. The screen allows that once each time it comes back, so it never
 * runs in a loop or in the background. True if it forced.
 */
suspend fun AppNotifications.connectAgain(mayForce: Boolean): Boolean {
    reconnect()
    delay(ReconnectGrace.toMillis())
    if (!mayForce || access() != NotificationAccess.Disconnected) return false
    forceReconnect()
    return true
}

/** The notifications of [app]'s package and profile, newest first. */
fun List<AppNotification>.of(app: LauncherApp): List<AppNotification> =
    filter { it.packageName == app.component.packageName && it.user == app.user }

/** The notifications that get a dot with [settings]: silent ones left out if chosen (#92). */
fun List<AppNotification>.forDots(settings: NotificationSettings): List<AppNotification> =
    if (settings.ignoreSilent) filterNot { it.silent } else this

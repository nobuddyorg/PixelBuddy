package io.github.nobuddyorg.pixelbuddy.core.testing

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.home.HomeAppAccess
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * The notification access as Android has it (#252): [granted] in its settings and [connected] by Android, with the
 * [notifications] that show. Records which ones are opened, and counts the reconnects.
 */
class FakeAppNotifications(
    var granted: Boolean = true,
    connected: Boolean = granted,
    notifications: List<AppNotification> = emptyList(),
) : AppNotifications {
    override val connected = MutableStateFlow(connected)
    override val active = MutableStateFlow(notifications)

    /** The keys of the notifications opened, in order. */
    val opened = mutableListOf<String>()
    var reconnects = 0
    var forced = 0

    override fun open(key: String): Boolean {
        opened += key
        return true
    }

    override fun dismiss(key: String) = Unit

    // The app's own page, as the real access opens it from Android 11 on; tests name it whatever SDK they run at.
    @SuppressLint("InlinedApi")
    override fun settingsIntent() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)

    override fun isGranted() = granted

    override fun reconnect() {
        reconnects++
    }

    override fun forceReconnect() {
        forced++
    }
}

/**
 * The usage access as Android has it (#252): [granted] or not, today's [used] time by package and the phone's [use].
 * Counts the checks and both kinds of reads.
 */
class FakeAppUsage(
    var granted: Boolean = true,
    var used: Map<String, Duration> = emptyMap(),
    var use: PhoneUse? = null,
) : AppUsage {
    /** How often the access was checked. */
    var checks = 0

    /** How often today's use of apps was read, and the packages asked for last. */
    var reads = 0
    var packages = emptySet<String>()

    /** How often the phone's use was read. */
    var phoneReads = 0

    override fun hasAccess(): Boolean {
        checks++
        return granted
    }

    override suspend fun usageToday(
        packages: Set<String>,
        now: Instant,
        zone: ZoneId,
    ): Map<String, Duration>? {
        reads++
        this.packages = packages
        return if (granted) used.filterKeys { it in packages } else null
    }

    override suspend fun phoneUse(
        from: Instant,
        now: Instant,
    ): PhoneUse? {
        phoneReads++
        return use.takeIf { granted }
    }

    override fun settingsIntent() =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", "pkg.self", null))
}

/**
 * Whether PixelBuddy [isHome], the phone's home app (#252), and the screens to make it one: Android's role [dialog],
 * then its [settings]. Choosing another home app opens the settings.
 */
class FakeHomeAppAccess(
    var isHome: Boolean = false,
) : HomeAppAccess {
    val dialog = Intent("test.REQUEST_HOME_ROLE")
    val settings = Intent("test.DEFAULT_APPS_SETTINGS")

    /** What [requestIntents] gives, best first. */
    var requests: List<Intent> = listOf(dialog, settings)

    /** What [changeIntents] gives, best first. */
    var changes: List<Intent> = listOf(settings)

    override fun isDefault() = isHome

    override fun requestIntents() = requests

    override fun changeIntents() = changes
}

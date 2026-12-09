package io.github.nobuddyorg.pixelbuddy

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.session.MediaSession
import android.os.BadParcelableException
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.os.BundleCompat
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

/**
 * The opt-in notification access (#24, #25). Runs only while the user has granted it and a feature that needs it
 * is on; otherwise it lets go of the connection (requestUnbind), and connects again with requestRebind once one is
 * on. A listener Android dropped by itself is brought back by switching it off and on ([forceReconnect], #92).
 * Notifications are held in memory only, as long as they are shown: nothing is stored, logged or put into crash
 * reports.
 */
class NotificationService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * The notifications that may get a dot, by key, with their content intents; in memory only. Kept up to date from
     * each callback's own notification (#161): no full re-read for every update. Empty while the dots are off, so
     * with only the media controls on nothing but each notification's media session is read.
     */
    private var entries: Map<String, Entry> = emptyMap()

    /** Android's last ranking: which channels show badges and which notifications are silent. */
    private var ranking: RankingMap? = null

    /** Whether the dots are on, as the settings say; only then are notifications read (#161). */
    private var dots = false

    /**
     * The media sessions with a media notification, by notification key; in memory only. Only while the media
     * controls are on, and only the session of each is read, nothing else of the notification.
     */
    private var mediaEntries: Map<String, MediaSession.Token> = emptyMap()

    /** Whether the media controls are on, as the settings say; only then are media notifications read. */
    private var media = false

    private class Entry(
        val notification: AppNotification,
        val intent: PendingIntent?,
        val autoCancel: Boolean,
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        current = WeakReference(this)
        connectedState.value = true
        scope.launch {
            appContainer.settings.notifications
                .map { it.dots }
                .distinctUntilChanged()
                .collect { on ->
                    dots = on
                    // Read all once when the dots come on; dropped when they go.
                    if (on) readAll() else forget()
                }
        }
        scope.launch {
            appContainer.settings.notifications
                .map { it.media }
                .distinctUntilChanged()
                .collect { on ->
                    media = on
                    if (on) readMedia() else forgetMedia()
                }
        }
        // Not needed any more once no feature uses it: let go, so nothing keeps listening.
        scope.launch {
            appContainer.settings.notifications.first { !it.needsAccess }
            release()
            requestUnbind()
        }
    }

    override fun onListenerDisconnected() {
        release()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    override fun onNotificationPosted(
        sbn: StatusBarNotification?,
        rankingMap: RankingMap?,
    ) {
        if (sbn == null) return
        if (listeningForMedia()) mediaPosted(sbn)
        if (!listening()) return
        rankingMap?.let { ranking = it }
        if (sbn.mayShowBadge()) {
            entries = entries + (sbn.key to sbn.toEntry())
        } else if (sbn.key in entries) {
            // E.g. it became ongoing: no dot any more.
            entries = entries - sbn.key
        } else {
            // An ongoing one (a timer, navigation, a download) or a group summary, updated maybe every second:
            // nothing to do (#161).
            return
        }
        publish()
    }

    override fun onNotificationRemoved(
        sbn: StatusBarNotification?,
        rankingMap: RankingMap?,
    ) {
        if (sbn == null) return
        if (listeningForMedia() && sbn.key in mediaEntries) {
            mediaEntries = mediaEntries - sbn.key
            publishMedia()
        }
        if (!listening()) return
        rankingMap?.let { ranking = it }
        if (sbn.key !in entries) return
        entries = entries - sbn.key
        publish()
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) {
        if (!listening()) return
        ranking = rankingMap ?: ranking
        publish()
    }

    private fun listening() = dots && current?.get() === this

    private fun listeningForMedia() = media && current?.get() === this

    /** A media notification posted, updated, or no longer one: only its session is read. */
    private fun mediaPosted(sbn: StatusBarNotification) {
        val token = sbn.mediaSession()
        if (token == mediaEntries[sbn.key]) return
        mediaEntries = if (token != null) mediaEntries + (sbn.key to token) else mediaEntries - sbn.key
        publishMedia()
    }

    /** Every media notification, read once: when the media controls come on. */
    private fun readMedia() {
        if (current?.get() !== this) return
        val notifications =
            try {
                activeNotifications.orEmpty().toList()
            } catch (_: SecurityException) {
                emptyList()
            }
        mediaEntries =
            notifications
                .mapNotNull { sbn -> sbn.mediaSession()?.let { sbn.key to it } }
                .toMap()
        publishMedia()
    }

    private fun forgetMedia() {
        mediaEntries = emptyMap()
        mediaState.value = null
    }

    private fun publishMedia() {
        mediaState.value = mediaEntries.values.toSet()
    }

    /** The session a media notification shows (MediaStyle's), as Android's own media controls take it. */
    private fun StatusBarNotification.mediaSession(): MediaSession.Token? = mediaSessionIn(notification.extras)

    /** Every active notification, read once: when the dots come on. */
    private fun readAll() {
        if (current?.get() !== this) return
        val notifications =
            try {
                activeNotifications.orEmpty().toList()
            } catch (_: SecurityException) {
                // The access was just taken away.
                emptyList()
            }
        ranking = runCatching { currentRanking }.getOrNull()
        entries = notifications.filter { it.mayShowBadge() }.associate { it.key to it.toEntry() }
        publish()
    }

    private fun forget() {
        entries = emptyMap()
        ranking = null
        activeState.value = emptyList()
    }

    /** The notifications with a dot, newest first, as Android's ranking has them. */
    private fun publish() {
        val ranking = ranking
        activeState.value =
            entries.values
                .filter { canShowBadge(it.notification.key, ranking) }
                .map { it.notification.copy(silent = isSilent(it.notification.key, ranking)) }
                .sortedByDescending { it.postedAt }
    }

    /**
     * Like Android's own launcher: no badge for ongoing ones or group summaries, nor for notifications with neither
     * title nor text, which would give an empty preview (#92). Channels without badges: see [canShowBadge].
     */
    private fun StatusBarNotification.mayShowBadge(): Boolean {
        if (isOngoing || notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
        return title().isNotBlank() || text().isNotBlank()
    }

    private fun canShowBadge(
        key: String,
        rankingMap: RankingMap?,
    ): Boolean {
        val ranking = Ranking()
        return rankingMap == null || !rankingMap.getRanking(key, ranking) || ranking.canShowBadge()
    }

    private fun isSilent(
        key: String,
        rankingMap: RankingMap?,
    ): Boolean {
        val ranking = Ranking()
        return rankingMap != null && rankingMap.getRanking(key, ranking) && isSilentImportance(ranking.importance)
    }

    private fun StatusBarNotification.toEntry() =
        Entry(
            toAppNotification(),
            notification.contentIntent,
            notification.flags and Notification.FLAG_AUTO_CANCEL != 0,
        )

    private fun StatusBarNotification.toAppNotification(): AppNotification =
        AppNotification(
            key = key,
            packageName = packageName,
            user = user,
            title = title(),
            text = text(),
            postedAt = postTime,
            clearable = isClearable,
            silent = false,
        )

    private fun StatusBarNotification.title(): String =
        notification.extras
            .getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()
            .orEmpty()

    private fun StatusBarNotification.text(): String =
        notification.extras
            .getCharSequence(Notification.EXTRA_TEXT)
            ?.toString()
            .orEmpty()

    private fun open(key: String): Boolean {
        val entry = entries[key] ?: return false
        val intent = entry.intent ?: return false
        try {
            intent.send(this, 0, null, null, null, null, launchOptions())
        } catch (_: PendingIntent.CanceledException) {
            return false
        }
        // Like the shade: a notification meant to go away when opened goes away.
        if (entry.autoCancel) cancelNotification(key)
        return true
    }

    private fun release() {
        scope.cancel()
        if (current?.get() === this) {
            current = null
            dots = false
            media = false
            forget()
            forgetMedia()
            connectedState.value = false
        }
    }

    internal companion object : AppNotifications {
        // Only touched on the main thread: the system calls the listener there (API 24+), and home acts from taps.
        private var current: WeakReference<NotificationService>? = null
        private val connectedState = MutableStateFlow(false)
        private val activeState = MutableStateFlow(emptyList<AppNotification>())
        private val mediaState = MutableStateFlow<Set<MediaSession.Token>?>(null)

        /**
         * The media sessions that have a media notification now, as Android's own media controls show them; null
         * while not known: the listener isn't connected or the media controls are off.
         */
        val mediaSessions: StateFlow<Set<MediaSession.Token>?> = mediaState.asStateFlow()

        override val connected: StateFlow<Boolean> = connectedState.asStateFlow()
        override val active: StateFlow<List<AppNotification>> = activeState.asStateFlow()

        override fun open(key: String): Boolean = current?.get()?.open(key) == true

        override fun dismiss(key: String) {
            current?.get()?.cancelNotification(key)
        }

        /** This app's listener (the debug build has another package). Set once at start, see [attach]. */
        private var component: ComponentName? = null

        /** Asks whether the access is granted (#100); the application's, set once at start. */
        private var manager: NotificationManager? = null

        /** Switches the listener off and on ([forceReconnect]); the application's, set once at start. */
        private var packages: PackageManager? = null

        /** Called by the application at start. */
        fun attach(context: Context) {
            component = ComponentName(context, NotificationService::class.java)
            manager = context.getSystemService(NotificationManager::class.java)
            packages = context.packageManager
        }

        /** Granted in Android's settings, also while Android hasn't connected the listener (yet, or again). */
        override fun isGranted(): Boolean {
            val listener = component ?: return false
            return manager?.isNotificationListenerAccessGranted(listener) == true
        }

        override fun settingsIntent(): Intent {
            val listener = component
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && listener != null) {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString())
            } else {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            }
        }

        /**
         * A feature was turned on, or a screen shows, while the access is granted but the listener isn't connected
         * (#92): requestRebind. Android honours it only after the listener let go of it itself (requestUnbind), and
         * ignores it without the grant; a listener Android dropped needs [forceReconnect].
         */
        override fun reconnect() {
            val listener = component ?: return
            if (!connectedState.value) requestRebind(listener)
        }

        /**
         * Brings back a listener Android dropped by itself (#92), which requestRebind can't: switching this app's own
         * listener off and on makes Android bind it anew. Needs no permission and leaves the app running. Only while
         * the access is granted and the listener isn't connected; home and the settings call it at most once each
         * time they show, after [reconnect] didn't work, never in the background.
         */
        override fun forceReconnect() {
            val listener = component ?: return
            val packageManager = packages ?: return
            if (connectedState.value || !isGranted()) return
            packageManager.setComponentEnabledSetting(
                listener,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
            packageManager.setComponentEnabledSetting(
                listener,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }

        /** Home is visible when the user taps, so the app may open its screen from there. */
        private fun launchOptions() =
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA -> {
                    ActivityOptions
                        .makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE,
                        ).toBundle()
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                    @Suppress("DEPRECATION") // The only mode before API 36; replaced by ALLOW_IF_VISIBLE above.
                    ActivityOptions
                        .makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                        ).toBundle()
                }

                else -> {
                    null
                }
            }
    }
}

/** Android shows notifications of low or min importance as silent: no sound, in the shade's "Silent" part (#92). */
internal fun isSilentImportance(importance: Int): Boolean =
    importance == NotificationManager.IMPORTANCE_LOW || importance == NotificationManager.IMPORTANCE_MIN

/**
 * The media session in a notification's [extras], or null. A value under that key that can't be read (a class only
 * its app has, put there on purpose) means none: since Android 13 a bundle reads each value only when asked, and that
 * read throws here, in the launcher's process (#229).
 */
internal fun mediaSessionIn(extras: Bundle?): MediaSession.Token? =
    try {
        extras?.let { BundleCompat.getParcelable(it, Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java) }
    } catch (_: BadParcelableException) {
        null
    }

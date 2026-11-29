package io.github.nobuddyorg.pixelbuddy

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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

    /** Content intents by key, to open a notification; in memory only. */
    private var intents: Map<String, Pair<PendingIntent, Boolean>> = emptyMap()

    override fun onListenerConnected() {
        super.onListenerConnected()
        current = WeakReference(this)
        connectedState.value = true
        refresh()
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
    ) = refresh(rankingMap)

    override fun onNotificationRemoved(
        sbn: StatusBarNotification?,
        rankingMap: RankingMap?,
    ) = refresh(rankingMap)

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = refresh(rankingMap)

    private fun refresh(rankingMap: RankingMap? = null) {
        if (current?.get() !== this) return
        val notifications =
            try {
                activeNotifications.orEmpty().toList()
            } catch (_: SecurityException) {
                // The access was just taken away.
                emptyList()
            }
        val ranking = rankingMap ?: runCatching { currentRanking }.getOrNull()
        val shown = notifications.filter { it.showsBadge(ranking) }
        intents =
            shown
                .mapNotNull { sbn ->
                    sbn.notification.contentIntent?.let {
                        sbn.key to (it to (sbn.notification.flags and Notification.FLAG_AUTO_CANCEL != 0))
                    }
                }.toMap()
        activeState.value = shown.map { it.toAppNotification(ranking) }.sortedByDescending { it.postedAt }
    }

    /**
     * Like Android's own launcher: no badge for ongoing ones, group summaries or channels without badges, nor for
     * notifications with neither title nor text, which would give an empty preview (#92).
     */
    private fun StatusBarNotification.showsBadge(rankingMap: RankingMap?): Boolean {
        if (isOngoing || notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
        if (title().isBlank() && text().isBlank()) return false
        val ranking = Ranking()
        return rankingMap == null || !rankingMap.getRanking(key, ranking) || ranking.canShowBadge()
    }

    private fun StatusBarNotification.toAppNotification(rankingMap: RankingMap?): AppNotification =
        AppNotification(
            key = key,
            packageName = packageName,
            user = user,
            title = title(),
            text = text(),
            postedAt = postTime,
            clearable = isClearable,
            silent =
                rankingMap?.let { map ->
                    val ranking = Ranking()
                    map.getRanking(key, ranking) && isSilentImportance(ranking.importance)
                } == true,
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
        val (intent, autoCancel) = intents[key] ?: return false
        try {
            intent.send(this, 0, null, null, null, null, launchOptions())
        } catch (_: PendingIntent.CanceledException) {
            return false
        }
        // Like the shade: a notification meant to go away when opened goes away.
        if (autoCancel) cancelNotification(key)
        return true
    }

    private fun release() {
        scope.cancel()
        if (current?.get() === this) {
            current = null
            intents = emptyMap()
            connectedState.value = false
            activeState.value = emptyList()
        }
    }

    internal companion object : AppNotifications {
        // Only touched on the main thread: the system calls the listener there (API 24+), and home acts from taps.
        private var current: WeakReference<NotificationService>? = null
        private val connectedState = MutableStateFlow(false)
        private val activeState = MutableStateFlow(emptyList<AppNotification>())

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

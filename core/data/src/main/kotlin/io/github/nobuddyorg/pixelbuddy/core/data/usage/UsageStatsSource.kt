package io.github.nobuddyorg.pixelbuddy.core.data.usage

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageEventsQuery
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * [AppUsage] on Android's UsageStatsManager (#97). Reads today's usage events only when asked; nothing is stored,
 * logged or sent. Events, not the daily totals: Android widens a query for totals to whole days, which would count
 * yesterday too. [sdk] is Android's version, so tests can take the way of older ones.
 */
class UsageStatsSource(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val sdk: Int = Build.VERSION.SDK_INT,
) : AppUsage {
    private val manager: UsageStatsManager? by lazy { context.getSystemService(UsageStatsManager::class.java) }
    private val appOps: AppOpsManager? by lazy { context.getSystemService(AppOpsManager::class.java) }

    override fun hasAccess(): Boolean {
        // Not "unsafe…", which Android 17 deprecates; it is the same check on older versions.
        val mode =
            appOps?.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
                ?: return false
        // Not set either way: then the permission decides, as for Android itself.
        if (mode == AppOpsManager.MODE_DEFAULT) {
            return context.checkSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    override suspend fun usageToday(
        packages: Set<String>,
        now: Instant,
        zone: ZoneId,
    ): Map<String, Duration>? =
        withContext(dispatcher) {
            if (!hasAccess()) return@withContext null
            if (packages.isEmpty()) return@withContext emptyMap()
            val from = startOfDay(now, zone)
            val events =
                try {
                    query(from.toEpochMilli(), now.toEpochMilli())
                } catch (_: SecurityException) {
                    // Taken back just now.
                    null
                } ?: return@withContext null
            foregroundTime(events.read(packages), packages, from, now)
        }

    /** Android 15 and newer hand over only the kinds of events needed, far fewer than all of a day's. */
    private fun query(
        begin: Long,
        end: Long,
    ): UsageEvents? {
        val manager = manager ?: return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
            sdk >= Build.VERSION_CODES.VANILLA_ICE_CREAM
        ) {
            manager.queryEvents(UsageEventsQuery.Builder(begin, end).setEventTypes(*EVENT_TYPES).build())
        } else {
            manager.queryEvents(begin, end)
        }
    }

    /** PixelBuddy's own page in Android's usage access, where phones have one (it takes the app as `package:`). */
    override fun settingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", context.packageName, null))

    private companion object {
        val EVENT_TYPES =
            intArrayOf(
                UsageEvents.Event.ACTIVITY_RESUMED,
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED,
                UsageEvents.Event.DEVICE_SHUTDOWN,
                UsageEvents.Event.DEVICE_STARTUP,
            )
    }
}

/**
 * The events [foregroundTime] needs, of [packages] and the phone's restarts, read one by one into the same object.
 * A restart is the system's event, not one of the apps'.
 */
private fun UsageEvents.read(packages: Set<String>): Sequence<UsageEvent> =
    sequence {
        val event = UsageEvents.Event()
        while (hasNextEvent() && getNextEvent(event)) {
            val kind =
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> UsageEvent.Kind.Resumed
                    UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> UsageEvent.Kind.Paused
                    UsageEvents.Event.DEVICE_SHUTDOWN -> UsageEvent.Kind.Shutdown
                    UsageEvents.Event.DEVICE_STARTUP -> UsageEvent.Kind.Startup
                    else -> null
                }
            val ofApp = kind == UsageEvent.Kind.Resumed || kind == UsageEvent.Kind.Paused
            if (kind != null && (!ofApp || event.packageName in packages)) {
                yield(UsageEvent(event.timeStamp, event.packageName, event.className, kind))
            }
        }
    }

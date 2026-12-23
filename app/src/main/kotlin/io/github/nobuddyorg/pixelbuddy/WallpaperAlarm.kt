package io.github.nobuddyorg.pixelbuddy

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SkySteps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.sky.SkyPhase
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherReport
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherRepository
import io.github.nobuddyorg.pixelbuddy.feature.settings.forgetSyncedWallpaper
import io.github.nobuddyorg.pixelbuddy.feature.settings.nextMidnight
import io.github.nobuddyorg.pixelbuddy.feature.settings.syncWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

// The wallpaper kept in sync with the sky, also while home is out of sight: home sets it again whenever its sky
// changes, but only while it is drawn, so the lock screen kept yesterday's world (#329) and the sky's last phase (#28)
// until the phone was unlocked. One inexact alarm at the wallpaper's next change sets it from the same style home
// would draw (styleAt) and sets the next one. No exact alarm, no service, nothing while syncing is off.

/**
 * The next moment after [time] at which [styleAt] gives the wallpaper another look by the clock alone, in [zone]: the
 * next local midnight with the world of the day (#329), the sky's next phase while it follows the sun (#28), with four
 * looks a day or eight, where the [weather] or its last [report] is. Null when neither changes it. Where the sun
 * doesn't change the phase within a day (polar day or night), the next midnight looks again.
 */
internal fun Appearance.nextWallpaperChange(
    time: Instant,
    zone: ZoneId,
    weather: WeatherSettings,
    report: WeatherReport?,
): Instant? {
    val midnight = nextMidnight(time.atZone(zone)).toInstant()
    val nextWorld = midnight.takeIf { backdropOfTheDay }
    val nextSky =
        if (skyFollowsSun) {
            val place = skyPlace(weather, report, zone, time)
            SkyPhase.nextChange(time, place, fourSteps = skySteps == SkySteps.Four) ?: midnight
        } else {
            null
        }
    return listOfNotNull(nextWorld, nextSky).minOrNull()
}

/**
 * What the alarm did: the [style] it set the wallpaper from (none with syncing off), whether that [changed] the
 * wallpaper, and when the [next] alarm rings.
 */
internal data class WallpaperUpdate(
    val style: PixelBuddyStyle?,
    val changed: Boolean,
    val next: Instant?,
)

/** The alarm that keeps the synced wallpaper up to date while home is out of sight, and what it does. */
internal object WallpaperAlarm {
    /** The alarm's action, only ever sent to [WallpaperSyncReceiver] by name. */
    const val ACTION: String = "io.github.nobuddyorg.pixelbuddy.action.UPDATE_WALLPAPER"

    /**
     * Sets the alarm while the wallpaper is kept in sync, and again whenever a setting that decides when it changes
     * does; cancels it and forgets the wallpaper set last while syncing is off. For as long as the app's process lives,
     * from its start: for a home app, right after the phone starts. Android forgets alarms on a restart, so nothing
     * needs to listen for one.
     */
    suspend fun follow(
        context: Context,
        settings: SettingsRepository,
        weather: WeatherRepository,
    ) {
        settings.settings
            .distinctUntilChangedBy { it.changesBy }
            .collect {
                // The user may set another wallpaper meanwhile: syncing switched on again must set the sky again.
                if (it.wallpaperSync == WallpaperSync.Off) {
                    withContext(Dispatchers.IO) { forgetSyncedWallpaper(context) }
                }
                schedule(context, it, weather)
            }
    }

    /**
     * What the alarm does at [now] in [zone], and home when its sky changes or it comes back: sets the next alarm for
     * the stored settings, then the wallpaper from the style home would draw at that moment ([styleAt]), unless it is
     * set already. With syncing off, the alarm is cancelled and nothing is drawn. Blocking while it draws: call it off
     * the main thread.
     */
    suspend fun update(
        context: Context,
        settings: SettingsRepository,
        weather: WeatherRepository,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): WallpaperUpdate {
        val stored = settings.settings.first()
        // First the next alarm, so a wallpaper that can't be set doesn't end the chain.
        val next = schedule(context, stored, weather, now, zone)
        val sync = stored.wallpaperSync
        if (sync == WallpaperSync.Off) return WallpaperUpdate(null, changed = false, next = null)
        val report = lastReport(weather)
        val style =
            stored.appearance.styleAt(now, zone, stored.world, stored.weather, report, weather.earlier.value)
        return WallpaperUpdate(style, syncWallpaper(context, style, sync), next)
    }

    /** Sets the alarm at the wallpaper's next change after [now], or cancels it; returns when it rings. */
    private suspend fun schedule(
        context: Context,
        stored: Settings,
        weather: WeatherRepository,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Instant? {
        val appearance = stored.appearance
        val next =
            if (stored.wallpaperSync == WallpaperSync.Off) {
                null
            } else {
                // The last report only places a sky that follows the sun for the approximate location.
                val report = if (appearance.skyFollowsSun) lastReport(weather) else null
                appearance.nextWallpaperChange(now, zone, stored.weather, report)?.coerceAtLeast(now.plus(MIN_WAIT))
            }
        // Without a next change, only an alarm set before is looked for: none (syncing never on, the usual case at a
        // start) leaves Android's alarms alone.
        val keep = if (next == null) PendingIntent.FLAG_NO_CREATE else PendingIntent.FLAG_UPDATE_CURRENT
        val alarm =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, WallpaperSyncReceiver::class.java).setAction(ACTION),
                PendingIntent.FLAG_IMMUTABLE or keep,
            ) ?: return null
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return null
        if (next == null) {
            alarms.cancel(alarm)
            alarm.cancel()
        } else {
            // Inexact, so it needs no permission, and Android may bundle it with other wake-ups; it rings no earlier.
            // Allowed while the phone dozes, so the lock screen has the new world before the phone is picked up.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), alarm)
        }
        return next
    }

    /** The weather's last report, from the disk after a restart; never waits for a request under way. */
    private suspend fun lastReport(weather: WeatherRepository): WeatherReport? =
        withTimeoutOrNull(REPORT_WAIT) { weather.lastReport() } ?: weather.report.value

    /** No sooner than this: a change a moment away is set a little later rather than ringing again at once. */
    private val MIN_WAIT = Duration.ofMinutes(1)

    /** Milliseconds to wait for the weather's report to be read. */
    private const val REPORT_WAIT = 2_000L
}

/** The wallpaper sync that runs: only after the setup, as on home, and never onto a wallpaper home shows (#266). */
private val Settings.wallpaperSync: WallpaperSync
    get() = if (setup == SetupStep.Done) appearance.allowedWallpaperSync else WallpaperSync.Off

/** What decides when the synced wallpaper changes by the clock; the alarm is set again only when this does. */
private val Settings.changesBy: List<Any?>
    get() =
        listOf(
            wallpaperSync,
            appearance.backdropOfTheDay,
            appearance.skyFollowsSun,
            appearance.skySteps,
            weather.approximateLocation,
            weather.place,
        )

/**
 * Sets the wallpaper kept in sync while home is out of sight ([WallpaperAlarm]): at its alarm, and when the time or
 * the time zone is set, which moves midnight and the sun. Works in the background for a few seconds at most: one
 * picture at the screen's size, then the next alarm.
 */
class WallpaperSyncReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action !in ACTIONS) return
        // Before the first unlock after a restart the settings can't be read (credential-encrypted storage); Android
        // doesn't start PixelBuddy then anyway, and home sets the wallpaper and the alarm once it starts.
        if (context.getSystemService(UserManager::class.java)?.isUserUnlocked == false) return
        val container = context.appContainer
        val app = context.applicationContext
        val result = goAsync()
        container.appScope.launch(Dispatchers.IO) {
            try {
                withTimeoutOrNull(BUDGET_MS) {
                    WallpaperAlarm.update(app, container.settings, container.weatherRepository)
                }
            } finally {
                result.finish()
            }
        }
    }

    private companion object {
        val ACTIONS = setOf(WallpaperAlarm.ACTION, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)

        /** Within the 10 seconds Android gives a receiver that went asynchronous. */
        const val BUDGET_MS = 8_000L
    }
}

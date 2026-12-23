package io.github.nobuddyorg.pixelbuddy

import android.app.AlarmManager
import android.app.Application
import android.app.WallpaperManager
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.feature.settings.nextMidnight
import io.github.nobuddyorg.pixelbuddy.feature.settings.world
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The wallpaper kept in sync while home is out of sight: its alarm, what the alarm sets, and the receiver. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WallpaperAlarmTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val container get() = app.appContainer
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val wallpapers get() = shadowOf(WallpaperManager.getInstance(app))
    private val zone = ZoneId.systemDefault()

    /** The world of the day, kept in sync on the lock screen. */
    private val daily = Appearance(backdropOfTheDay = true, wallpaperSync = WallpaperSync.Lock)

    private fun store(
        appearance: Appearance,
        setup: SetupStep = SetupStep.Done,
    ) {
        runBlocking { container.settings.update { Settings(appearance = appearance, setup = setup) } }
    }

    private val alarm: ScheduledAlarm? get() = alarms.scheduledAlarms.singleOrNull()

    /** Waits for [condition], letting the main thread deliver broadcasts meanwhile. */
    private fun waitFor(
        what: String,
        condition: () -> Boolean,
    ) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out waiting for $what" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    /** The next local midnight from now, either side of a midnight the test may run across. */
    private fun nextMidnights(): Set<Long> {
        val now = ZonedDateTime.now(zone)
        return setOf(nextMidnight(now), nextMidnight(now.plusSeconds(5))).map { it.toInstant().toEpochMilli() }.toSet()
    }

    @Test
    fun `the alarm is set while syncing is on and something changes by the clock, cancelled otherwise`() {
        val before = nextMidnights()
        store(daily)
        waitFor("the alarm") { alarm != null }
        val set = assertNotNull(alarm)
        // Inexact (no permission), wakes the phone, also while it dozes: at the next local midnight.
        assertEquals(AlarmManager.RTC_WAKEUP, set.getType())
        assertTrue(set.isAllowWhileIdle)
        assertTrue(set.getTriggerAtMs() in before + nextMidnights(), "${Instant.ofEpochMilli(set.getTriggerAtMs())}")

        // Kept in sync, but nothing changes by the clock: no alarm.
        store(daily.copy(backdropOfTheDay = false))
        waitFor("no alarm") { alarm == null }

        store(daily)
        waitFor("the alarm") { alarm != null }
        store(daily.copy(wallpaperSync = WallpaperSync.Off))
        waitFor("no alarm") { alarm == null }
    }

    @Test
    fun `at midnight the alarm sets the new day's world on the lock screen, and the next alarm`() {
        store(daily)
        waitFor("the alarm") { alarm != null }
        val day = LocalDate.of(2026, 12, 19)
        val tomorrow = day.plusDays(1)
        assertNotEquals(daily.backdropOn(day), daily.backdropOn(tomorrow))

        fun update(at: Instant) =
            runBlocking { WallpaperAlarm.update(app, container.settings, container.weatherRepository, at, zone) }
        val evening = update(day.atTime(23, 0).atZone(zone).toInstant())
        assertEquals(daily.backdropOn(day).world, evening.style?.backdrop?.world)
        assertTrue(evening.changed)
        assertEquals(tomorrow.atStartOfDay(zone).toInstant(), evening.next)
        val yesterdays = assertNotNull(wallpapers.getBitmap(WallpaperManager.FLAG_LOCK))

        val midnight = tomorrow.atStartOfDay(zone).toInstant().plusSeconds(30)
        val update = update(midnight)
        assertEquals(daily.backdropOn(tomorrow).world, update.style?.backdrop?.world)
        assertTrue(update.changed)
        assertNotSame(yesterdays, wallpapers.getBitmap(WallpaperManager.FLAG_LOCK))
        // Only the lock screen, as chosen.
        assertNull(wallpapers.getBitmap(WallpaperManager.FLAG_SYSTEM))
        // The next one at the next midnight, as the only alarm.
        val next = tomorrow.plusDays(1).atStartOfDay(zone).toInstant()
        assertEquals(next, update.next)
        assertEquals(next.toEpochMilli(), alarm?.getTriggerAtMs())
        // Exactly the style home has at that moment.
        assertEquals(daily.styleAt(midnight, zone, WorldSettings()), update.style)

        // Later that day: the same wallpaper, nothing is drawn again.
        assertFalse(update(midnight.plusSeconds(3_600)).changed)
    }

    @Test
    fun `with syncing off, or before the setup is done, nothing is drawn and the alarm is cancelled`() {
        store(daily)
        waitFor("the alarm") { alarm != null }
        store(daily, setup = SetupStep.Look)
        waitFor("no alarm") { alarm == null }
        assertEquals(WallpaperUpdate(null, changed = false, next = null), update())

        store(daily)
        waitFor("the alarm") { alarm != null }
        store(daily.copy(wallpaperSync = WallpaperSync.Off))
        waitFor("no alarm") { alarm == null }
        assertEquals(WallpaperUpdate(null, changed = false, next = null), update())

        assertNull(wallpapers.getBitmap(WallpaperManager.FLAG_LOCK))
        assertNull(wallpapers.getBitmap(WallpaperManager.FLAG_SYSTEM))
        assertNull(alarm)
    }

    private fun update() = runBlocking { WallpaperAlarm.update(app, container.settings, container.weatherRepository) }

    @Test
    fun `syncing switched off and on again sets the same sky again`() {
        // A sky that never changes by itself; the user may have set a photo in between.
        val fixed = Appearance(wallpaperSync = WallpaperSync.Lock)
        val marker = File(app.noBackupFilesDir, "wallpaper-synced")
        store(fixed)
        assertTrue(update().changed)
        assertFalse(update().changed)
        assertTrue(marker.isFile)

        store(fixed.copy(wallpaperSync = WallpaperSync.Off))
        waitFor("the wallpaper set last to be forgotten") { !marker.exists() }
        store(fixed)

        assertTrue(update().changed)
    }

    @Test
    fun `the receiver sets the wallpaper when its alarm rings`() {
        store(daily)
        waitFor("the alarm") { alarm != null }

        app.sendBroadcast(Intent(app, WallpaperSyncReceiver::class.java).setAction(WallpaperAlarm.ACTION))

        waitFor("the lock screen's wallpaper") { wallpapers.getBitmap(WallpaperManager.FLAG_LOCK) != null }
        assertNull(wallpapers.getBitmap(WallpaperManager.FLAG_SYSTEM))
        assertNotNull(alarm)
    }

    @Test
    fun `the receiver sets the wallpaper again when the time zone is set, which moves midnight`() {
        store(daily.copy(wallpaperSync = WallpaperSync.Both))
        waitFor("the alarm") { alarm != null }

        app.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))

        waitFor("the wallpaper") { wallpapers.getBitmap(WallpaperManager.FLAG_SYSTEM) != null }
        assertNotNull(wallpapers.getBitmap(WallpaperManager.FLAG_LOCK))
    }

    @Test
    fun `the receiver ignores anything but its alarm and the clock`() {
        store(daily)
        waitFor("the alarm") { alarm != null }

        app.sendBroadcast(Intent(app, WallpaperSyncReceiver::class.java).setAction("something.else"))
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(200)

        assertNull(wallpapers.getBitmap(WallpaperManager.FLAG_LOCK))
    }
}

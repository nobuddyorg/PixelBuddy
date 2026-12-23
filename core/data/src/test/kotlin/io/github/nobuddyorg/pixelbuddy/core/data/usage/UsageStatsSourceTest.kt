package io.github.nobuddyorg.pixelbuddy.core.data.usage

import android.Manifest
import android.app.AppOpsManager
import android.app.Application
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowUsageStatsManager
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Today's usage from Android, only with the usage access (#97). */
@RunWith(AndroidJUnit4::class)
class UsageStatsSourceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val berlin = ZoneId.of("Europe/Berlin")
    private val midnight = Instant.parse("2026-11-28T23:00:00Z")
    private val now = midnight.plus(Duration.ofHours(9))

    private fun source(sdk: Int = Build.VERSION.SDK_INT) = UsageStatsSource(app, Dispatchers.Unconfined, sdk)

    private fun allow(mode: Int = AppOpsManager.MODE_ALLOWED) =
        shadowOf(app.getSystemService(AppOpsManager::class.java))
            .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, mode)

    private fun event(
        packageName: String,
        type: Int,
        at: Instant,
    ) = shadowOf(app.getSystemService(UsageStatsManager::class.java)).addEvent(
        ShadowUsageStatsManager.EventBuilder
            .buildEvent()
            .setPackage(packageName)
            .setClass("$packageName.Main")
            .setTimeStamp(at.toEpochMilli())
            .setEventType(type)
            .build(),
    )

    /** Maps from 8:00 to 8:20 and from 22:50 yesterday until 0:10; a game, an hour. */
    private fun day() {
        event("pkg.maps", UsageEvents.Event.ACTIVITY_RESUMED, midnight.minus(Duration.ofMinutes(10)))
        event("pkg.maps", UsageEvents.Event.ACTIVITY_PAUSED, midnight.plus(Duration.ofMinutes(10)))
        event("pkg.maps", UsageEvents.Event.ACTIVITY_RESUMED, midnight.plus(Duration.ofHours(8)))
        event("pkg.maps", UsageEvents.Event.ACTIVITY_PAUSED, midnight.plus(Duration.ofMinutes(8 * 60 + 20)))
        event("pkg.maps", UsageEvents.Event.ACTIVITY_STOPPED, midnight.plus(Duration.ofMinutes(8 * 60 + 21)))
        event("pkg.game", UsageEvents.Event.ACTIVITY_RESUMED, midnight.plus(Duration.ofHours(1)))
        event("pkg.game", UsageEvents.Event.ACTIVITY_PAUSED, midnight.plus(Duration.ofHours(2)))
    }

    @Test
    fun `without the usage access nothing is read`() =
        runTest {
            allow(AppOpsManager.MODE_IGNORED)
            day()

            assertFalse(source().hasAccess())
            assertNull(source().usageToday(setOf("pkg.maps"), now, berlin))
            allow(AppOpsManager.MODE_ERRORED)
            assertNull(source().usageToday(setOf("pkg.maps"), now, berlin))
        }

    @Test
    fun `with the access today's time of the apps asked for comes from Android's events`() =
        runTest {
            allow()
            day()

            val used = source().usageToday(setOf("pkg.maps", "pkg.chat"), now, berlin)

            // Since midnight only: yesterday's ten minutes don't count.
            assertEquals(mapOf("pkg.maps" to Duration.ofMinutes(30)), used)
            assertTrue(source().hasAccess())
            assertEquals(emptyMap(), source().usageToday(emptySet(), now, berlin))
        }

    @Test
    fun `an app that opens the same kind of screen again counts on, for the limits and the calm world`() =
        runTest {
            allow()
            val eight = midnight.plus(Duration.ofHours(8))
            event("pkg.maps", UsageEvents.Event.ACTIVITY_RESUMED, eight)
            event("pkg.maps", UsageEvents.Event.ACTIVITY_PAUSED, eight.plusSeconds(60))
            event("pkg.maps", UsageEvents.Event.ACTIVITY_RESUMED, eight.plusSeconds(60))
            // The first screen's, a moment after the second one of the same class came to the front.
            event("pkg.maps", UsageEvents.Event.ACTIVITY_STOPPED, eight.plusSeconds(61))
            event("pkg.maps", UsageEvents.Event.ACTIVITY_PAUSED, eight.plusSeconds(31 * 60))

            val minutes = Duration.ofMinutes(31)
            assertEquals(mapOf("pkg.maps" to minutes), source().usageToday(setOf("pkg.maps"), now, berlin))
            assertEquals(minutes, source().phoneUse(midnight, now)?.inApps(midnight))
        }

    @Test
    fun `before Android 15 all of the day's events are read`() =
        runTest {
            allow()
            day()

            val used = source(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE).usageToday(setOf("pkg.game"), now, berlin)

            assertEquals(mapOf("pkg.game" to Duration.ofHours(1)), used)
        }

    @Test
    fun `a phone shut down ends the app that was open`() =
        runTest {
            allow()
            event("pkg.maps", UsageEvents.Event.ACTIVITY_RESUMED, midnight.plus(Duration.ofHours(7)))
            event("android", UsageEvents.Event.DEVICE_SHUTDOWN, midnight.plus(Duration.ofMinutes(7 * 60 + 5)))
            event("android", UsageEvents.Event.DEVICE_STARTUP, midnight.plus(Duration.ofHours(8)))

            assertEquals(
                mapOf("pkg.maps" to Duration.ofMinutes(5)),
                source().usageToday(setOf("pkg.maps"), now, berlin),
            )
        }

    /** The phone at 7:00 and 7:30: Maps, then the chat beside it, PixelBuddy itself, an unlock, the screen off. */
    private fun morning() {
        event("android", UsageEvents.Event.KEYGUARD_HIDDEN, midnight.plus(Duration.ofMinutes(7 * 60 - 1)))
        event("pkg.maps", UsageEvents.Event.ACTIVITY_RESUMED, midnight.plus(Duration.ofHours(7)))
        event("pkg.chat", UsageEvents.Event.ACTIVITY_RESUMED, midnight.plus(Duration.ofMinutes(7 * 60 + 5)))
        event("pkg.maps", UsageEvents.Event.ACTIVITY_PAUSED, midnight.plus(Duration.ofMinutes(7 * 60 + 10)))
        event("android", UsageEvents.Event.SCREEN_NON_INTERACTIVE, midnight.plus(Duration.ofMinutes(7 * 60 + 15)))
        event("pkg.chat", UsageEvents.Event.ACTIVITY_PAUSED, midnight.plus(Duration.ofMinutes(7 * 60 + 16)))
        event(app.packageName, UsageEvents.Event.ACTIVITY_RESUMED, midnight.plus(Duration.ofMinutes(7 * 60 + 30)))
        event(app.packageName, UsageEvents.Event.ACTIVITY_PAUSED, midnight.plus(Duration.ofMinutes(7 * 60 + 50)))
    }

    @Test
    fun `phone use comes from every app but PixelBuddy, with the unlocks (#101)`() =
        runTest {
            allow()
            morning()

            val use = source().phoneUse(midnight, now)

            // Maps and the chat side by side count once, until the screen went off; PixelBuddy's own time not at all.
            assertEquals(
                listOf(
                    UseSpan(midnight.plus(Duration.ofHours(7)), midnight.plus(Duration.ofMinutes(7 * 60 + 15))),
                ),
                use?.spans,
            )
            assertEquals(listOf(midnight.plus(Duration.ofMinutes(7 * 60 - 1))), use?.unlocks)
            assertEquals(Duration.ofMinutes(15), use?.inApps(midnight))
        }

    @Test
    fun `before Android 15 phone use comes from all of the events too`() =
        runTest {
            allow()
            morning()

            val use = source(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE).phoneUse(midnight, now)

            assertEquals(Duration.ofMinutes(15), use?.inApps(midnight))
            assertEquals(1, use?.unlocksBetween(midnight))
        }

    @Test
    fun `without the usage access or with an empty window no phone use is read`() =
        runTest {
            allow(AppOpsManager.MODE_IGNORED)
            morning()
            assertNull(source().phoneUse(midnight, now))

            allow()
            // Android's query would throw unless it starts before it ends.
            assertNull(source().phoneUse(now, now))
            assertNull(source().phoneUse(now, midnight))
        }

    @Test
    fun `not set either way, the permission decides`() {
        allow(AppOpsManager.MODE_DEFAULT)
        assertFalse(source().hasAccess())

        shadowOf(app).grantPermissions(Manifest.permission.PACKAGE_USAGE_STATS)

        assertTrue(source().hasAccess())
    }

    @Test
    fun `the settings open PixelBuddy's usage access`() {
        val intent = source().settingsIntent()

        assertEquals(Settings.ACTION_USAGE_ACCESS_SETTINGS, intent.action)
        assertEquals("package:${app.packageName}", intent.dataString)
    }
}

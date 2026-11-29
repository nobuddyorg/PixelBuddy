package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.Application
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.assertEquals

private const val S24 = "w411dp-h891dp-420dpi"
private val FRIDAY_EVENING = LocalDateTime.of(2026, 11, 6, 21, 45)
private val DATE_EN = HeaderFormat.date(FRIDAY_EVENING.toLocalDate(), Locale.US)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = S24)
class HomeHeaderTest {
    @get:Rule
    val compose = createComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    private fun show(
        battery: BatteryState? = BatteryState(58, charging = false),
        is24Hour: Boolean = true,
        onClockClick: () -> Unit = {},
        onDateClick: () -> Unit = {},
        onBatteryClick: (() -> Unit)? = null,
        onClockLongClick: (() -> Unit)? = null,
    ) = compose.setContent {
        Box(Modifier.background(PixelBuddyColors.Navy).padding(24.dp)) {
            HomeHeader(
                FRIDAY_EVENING,
                is24Hour,
                battery,
                onClockClick,
                onDateClick,
                onBatteryClick = onBatteryClick,
                onClockLongClick = onClockLongClick,
            )
        }
    }

    @Test
    fun `shows clock, date and battery`() {
        show()

        compose.onNodeWithContentDescription("21:45").assertIsDisplayed()
        compose.onNodeWithText(DATE_EN).assertIsDisplayed()
        compose.onNodeWithContentDescription("Battery 58%").assertIsDisplayed()
    }

    @Test
    fun `clock opens alarms and date opens calendar`() {
        var clock = 0
        var date = 0
        show(onClockClick = { clock++ }, onDateClick = { date++ })

        compose.onNodeWithContentDescription("21:45").performClick()
        compose.onNodeWithText(DATE_EN).performClick()

        assertEquals(1, clock)
        assertEquals(1, date)
    }

    @Test
    fun `a long press on the clock opens its settings, also for TalkBack`() {
        var clock = 0
        var settings = 0
        show(onClockClick = { clock++ }, onClockLongClick = { settings++ })

        val node = compose.onNodeWithContentDescription("21:45")
        node.performTouchInput { longClick() }

        assertEquals(0, clock)
        assertEquals(1, settings)
        node.assert(
            SemanticsMatcher("opens its settings") {
                it.config.getOrNull(SemanticsActions.OnLongClick)?.label == "Open its settings"
            },
        )
    }

    @Test
    fun `without a long press action the clock has none`() {
        show()

        compose
            .onNodeWithContentDescription("21:45")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
    }

    @Test
    fun `the battery opens its usage`() {
        var opened = 0
        show(onBatteryClick = { opened++ })

        val battery = compose.onNodeWithContentDescription("Battery 58%")
        battery.performClick()

        assertEquals(1, opened)
        battery.assert(
            SemanticsMatcher("opens the battery usage") {
                it.config.getOrNull(SemanticsActions.OnClick)?.label == "Open battery usage"
            },
        )
    }

    @Test
    fun `without a tap action the battery is only read out`() {
        show()

        compose
            .onNodeWithContentDescription("Battery 58%")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun `the header is accessible`() {
        show(onBatteryClick = {})

        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `battery usage intent, or the settings`() {
        app.openBatteryUsage()
        assertEquals(Intent.ACTION_POWER_USAGE_SUMMARY, shadowOf(app).nextStartedActivity.action)

        val noBatteryPage =
            object : ContextWrapper(app) {
                override fun startActivity(intent: Intent) {
                    if (intent.action == Intent.ACTION_POWER_USAGE_SUMMARY) throw ActivityNotFoundException()
                    super.startActivity(intent)
                }
            }
        noBatteryPage.openBatteryUsage()
        assertEquals(Settings.ACTION_SETTINGS, shadowOf(app).nextStartedActivity.action)
    }

    @Test
    fun `alarm and calendar intents`() {
        app.openAlarms()
        assertEquals(AlarmClock.ACTION_SHOW_ALARMS, shadowOf(app).nextStartedActivity.action)

        app.openCalendar()
        val calendar = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, calendar.action)
        assertEquals("content://com.android.calendar/time", calendar.data.toString().substringBeforeLast('/'))
    }

    @Test
    fun `web search goes to the search app, or else to the browser`() {
        app.searchWeb("pixel art")
        val search = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_WEB_SEARCH, search.action)
        assertEquals("pixel art", search.getStringExtra(SearchManager.QUERY))

        val noSearchApp =
            object : ContextWrapper(app) {
                override fun startActivity(intent: Intent) {
                    if (intent.action == Intent.ACTION_WEB_SEARCH) throw ActivityNotFoundException()
                    super.startActivity(intent)
                }
            }
        noSearchApp.searchWeb("pixel & art")
        val browser = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, browser.action)
        assertEquals("https://www.google.com/search?q=pixel%20%26%20art", browser.dataString)
    }

    @Test
    fun `a clock app that guards its alarms page opens itself instead`() {
        // Like Samsung's clock: the alarms page needs a permission PixelBuddy doesn't have.
        val clock = "com.example.clock"
        val packages = shadowOf(app.packageManager)
        val alarms = ComponentName(clock, "$clock.Alarms")
        val main = ComponentName(clock, "$clock.Main")
        packages.addActivityIfNotPresent(alarms)
        packages.addIntentFilterForActivity(
            alarms,
            IntentFilter(AlarmClock.ACTION_SHOW_ALARMS).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
            },
        )
        packages.addActivityIfNotPresent(main)
        packages.addIntentFilterForActivity(
            main,
            IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            },
        )
        val guarded =
            object : ContextWrapper(app) {
                override fun startActivity(intent: Intent) {
                    if (intent.action == AlarmClock.ACTION_SHOW_ALARMS) throw SecurityException("needs SET_ALARM")
                    super.startActivity(intent)
                }
            }

        guarded.openAlarms()

        val started = shadowOf(app).nextStartedActivity
        assertEquals(clock, started.component?.packageName ?: started.`package`)
        assertEquals(Intent.ACTION_MAIN, started.action)
    }

    /** A calendar app that takes the calendar provider's links, with a start screen of its own. */
    private fun installCalendar(pkg: String) {
        val packages = shadowOf(app.packageManager)
        val view = ComponentName(pkg, "$pkg.View")
        val main = ComponentName(pkg, "$pkg.Main")
        packages.addActivityIfNotPresent(view)
        packages.addIntentFilterForActivity(
            view,
            IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("content")
                addDataAuthority("com.android.calendar", null)
            },
        )
        packages.addActivityIfNotPresent(main)
        packages.addIntentFilterForActivity(
            main,
            IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            },
        )
    }

    private val eventLink = Intent(Intent.ACTION_VIEW, "content://com.android.calendar/events/7".toUri())

    @Test
    fun `a calendar app known to open dates gets the date`() {
        installCalendar("com.google.android.calendar")

        app.openCalendar()

        val started = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals("content://com.android.calendar/time", started.data.toString().substringBeforeLast('/'))
    }

    @Test
    fun `other calendar apps open at their start screen, without a link they may not understand`() {
        // Proton Calendar takes the link but says "Invalid link to the event" (#88).
        val proton = "me.proton.android.calendar"
        installCalendar(proton)

        app.openCalendar()

        val started = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_MAIN, started.action)
        assertEquals(proton, started.component?.packageName ?: started.`package`)
        assertEquals(null, started.data)
    }

    @Test
    fun `the next event opens the same way`() {
        val proton = "me.proton.android.calendar"
        installCalendar(proton)

        app.openInCalendar(eventLink)

        val started = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_MAIN, started.action)
        assertEquals(proton, started.component?.packageName ?: started.`package`)
    }

    @Test
    fun `a known calendar app gets the event itself`() {
        installCalendar("com.samsung.android.calendar")

        app.openInCalendar(eventLink)

        val started = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(eventLink.data, started.data)
    }

    @Test
    fun `without any calendar app the link goes out, or else to any calendar app`() {
        val noLinkApp =
            object : ContextWrapper(app) {
                override fun startActivity(intent: Intent) {
                    if (intent.action == Intent.ACTION_VIEW) throw ActivityNotFoundException()
                    super.startActivity(intent)
                }
            }

        noLinkApp.openInCalendar(eventLink)

        val started = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_MAIN, started.action)
        assertEquals(setOf(Intent.CATEGORY_APP_CALENDAR), started.selector?.categories)
    }

    @Test
    fun `battery comes from the sticky broadcast`() {
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(
            Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_LEVEL, 42)
                .putExtra(BatteryManager.EXTRA_SCALE, 100)
                .putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_CHARGING)
                .putExtra(BatteryManager.EXTRA_PLUGGED, BatteryManager.BATTERY_PLUGGED_AC),
        )
        compose.setContent {
            val battery by rememberBatteryState()
            HomeHeader(FRIDAY_EVENING, true, battery, {}, {})
        }

        compose.onNodeWithContentDescription("Battery 42%, charging").assertIsDisplayed()
    }

    @Test
    fun `plugging in and out updates the battery while visible`() {
        fun battery(
            level: Int,
            plugged: Int,
        ) = Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_LEVEL, level)
            .putExtra(BatteryManager.EXTRA_SCALE, 100)
            .putExtra(BatteryManager.EXTRA_PLUGGED, plugged)
        compose.setContent {
            val state by rememberBatteryState()
            HomeHeader(FRIDAY_EVENING, true, state, {}, {})
        }

        app.sendBroadcast(battery(70, plugged = 0))
        compose.onNodeWithContentDescription("Battery 70%").assertIsDisplayed()

        app.sendBroadcast(battery(70, plugged = BatteryManager.BATTERY_PLUGGED_USB))
        compose.onNodeWithContentDescription("Battery 70%, charging").assertIsDisplayed()

        app.sendBroadcast(battery(71, plugged = 0))
        compose.onNodeWithContentDescription("Battery 71%").assertIsDisplayed()
    }

    @Test
    fun `time tick updates the clock`() {
        val clock = MutableClock(Instant.parse("2026-11-06T21:45:00Z"))
        compose.setContent {
            val now by rememberCurrentTime(clock)
            HomeHeader(now, true, null, {}, {})
        }
        compose.onNodeWithContentDescription("21:45").assertIsDisplayed()

        clock.instant = Instant.parse("2026-11-06T21:46:00Z")
        app.sendBroadcast(Intent(Intent.ACTION_TIME_TICK))

        compose.onNodeWithContentDescription("21:46").assertIsDisplayed()
    }

    private class MutableClock(
        var instant: Instant,
    ) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = instant
    }

    @Test
    fun `screenshot normal`() {
        show()
        compose.onRoot().captureRoboImage("HomeHeader_normal.png")
    }

    @Test
    fun `screenshot charging`() {
        show(battery = BatteryState(40, charging = true))
        compose.onNodeWithContentDescription("Battery 40%, charging").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeHeader_charging.png")
    }

    @Test
    fun `screenshot full`() {
        show(battery = BatteryState(100, charging = false, full = true))
        compose.onNodeWithContentDescription("Battery full").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeHeader_full.png")
    }

    @Test
    fun `screenshot low battery`() {
        show(battery = BatteryState(9, charging = false))
        compose.onRoot().captureRoboImage("HomeHeader_low.png")
    }

    @Test
    fun `screenshot 12 hour clock`() {
        show(is24Hour = false)
        compose.onNodeWithContentDescription("9:45").assertIsDisplayed()
        compose.onNodeWithText("PM").assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeHeader_12h.png")
    }

    @Test
    @Config(fontScale = 1.3f)
    fun `screenshot large font`() {
        show()
        compose.onRoot().captureRoboImage("HomeHeader_large_font.png")
    }

    @Test
    @Config(qualifiers = "+notnight")
    fun `screenshot system light mode`() {
        show()
        compose.onRoot().captureRoboImage("HomeHeader_light.png")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `screenshot system dark mode`() {
        show()
        compose.onRoot().captureRoboImage("HomeHeader_dark.png")
    }

    @Test
    @Config(qualifiers = "+de")
    fun `screenshot German`() {
        show()
        compose.onNodeWithText("Fr., 06. Nov.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Akku " + HeaderFormat.percent(58, Locale.GERMANY)).assertIsDisplayed()
        compose.onRoot().captureRoboImage("HomeHeader_de.png")
    }
}

package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class AlarmLineTest {
    @get:Rule
    val compose = createComposeRule()

    private val berlin = ZoneId.of("Europe/Berlin")

    // Friday 27 Nov 2026, 18:30 in Berlin.
    private val now = Instant.parse("2026-11-27T17:30:00Z")

    // Saturday 06:30 in Berlin.
    private val alarm = Instant.parse("2026-11-28T05:30:00Z")

    @Test
    fun `an alarm shows from 12 hours before it rings, in the clock's format (#272)`() {
        assertEquals("06:30", AlarmTime.of(alarm, now, berlin, is24Hour = true))
        assertEquals("6:30", AlarmTime.of(alarm, now, berlin, is24Hour = false))
        assertEquals("06:30", AlarmTime.of(alarm, alarm, berlin, is24Hour = true))
    }

    @Test
    fun `no alarm, one further off or one past shows nothing (#272)`() {
        assertNull(AlarmTime.of(null, now, berlin, is24Hour = true))
        assertNull(AlarmTime.of(alarm, now.minusSeconds(60), berlin, is24Hour = true))
        assertNull(AlarmTime.of(alarm, alarm.plusSeconds(1), berlin, is24Hour = true))
    }

    @Test
    fun `the next alarm comes from Android, set by any app (#272)`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNull(context.nextAlarm())

        val at = Instant.now().plus(Duration.ofHours(3)).toEpochMilli()
        val show = PendingIntent.getBroadcast(context, 0, Intent("show"), PendingIntent.FLAG_IMMUTABLE)
        context
            .getSystemService(AlarmManager::class.java)
            .setAlarmClock(AlarmManager.AlarmClockInfo(at, show), show)

        assertEquals(Instant.ofEpochMilli(at), context.nextAlarm())
    }

    @Test
    fun `the line opens the alarms, a long press the clock's settings, also for TalkBack (#272)`() {
        var opened = 0
        var settings = 0
        compose.setContent { AlarmLine("06:30", onClick = { opened++ }, onLongClick = { settings++ }) }

        val line = compose.onNodeWithText("► Alarm 06:30")
        line.performClick()
        line.performTouchInput { longClick() }

        assertEquals(1, opened)
        assertEquals(1, settings)
        assertEquals("Open the alarms", line.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        assertEquals("Open its settings", line.fetchSemanticsNode().config[SemanticsActions.OnLongClick].label)
        compose.assertAccessible(48 * compose.density.density)
    }
}

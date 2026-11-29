package io.github.nobuddyorg.pixelbuddy.core.data.focus

import org.junit.Test
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.assertEquals

/** How a focus's times read (#95). */
class FocusTextTest {
    // Monday 30 November 2026, 10:00.
    private val now = Instant.parse("2026-11-30T10:00:00Z")

    private fun until(
        end: String,
        is24Hour: Boolean = true,
        locale: Locale = Locale.UK,
    ) = FocusText.until(Instant.parse(end), now, ZoneOffset.UTC, is24Hour, locale)

    @Test
    fun `times read like home's clock`() {
        assertEquals("09:00", FocusText.time(LocalTime.of(9, 0), is24Hour = true, Locale.UK))
        assertEquals("5:30 PM", FocusText.time(LocalTime.of(17, 30), is24Hour = false, Locale.US))
        assertEquals("12:00 AM", FocusText.time(LocalTime.MIDNIGHT, is24Hour = false, Locale.US))
    }

    @Test
    fun `the end is a time today, with the weekday within a week, else with the date`() {
        assertEquals("17:30", until("2026-11-30T17:30:00Z"))
        assertEquals("5:30 PM", until("2026-11-30T17:30:00Z", is24Hour = false, Locale.US))
        assertEquals("Tue 07:00", until("2026-12-01T07:00:00Z"))
        assertEquals("Di. 07:00", until("2026-12-01T07:00:00Z", locale = Locale.GERMANY))
        assertEquals("Sun 23:00", until("2026-12-06T23:00:00Z"))
        assertEquals("08/12/2026 00:00", until("2026-12-08T00:00:00Z"))
    }

    @Test
    fun `the countdown is hours and minutes`() {
        assertEquals("0:42", FocusText.countdown(42))
        assertEquals("1:05", FocusText.countdown(65))
        assertEquals("12:00", FocusText.countdown(720))
        assertEquals("0:00", FocusText.countdown(-3))
    }
}

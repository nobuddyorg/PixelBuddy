package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import kotlin.test.assertEquals

/** The one short duration of focus mode, time limits and home (#279). */
@RunWith(AndroidJUnit4::class)
class ShortDurationTest {
    @get:Rule
    val compose = createComposeRule()

    private fun texts(vararg minutes: Int): List<String> {
        var out = emptyList<String>()
        compose.setContent { out = minutes.map { shortDuration(it) } }
        compose.waitForIdle()
        return out
    }

    @Test
    fun `minutes, hours and both, nothing below zero`() {
        assertEquals(listOf("25 min", "1 h", "1 h 30 min", "4 h", "0 min", "0 min"), texts(25, 60, 90, 240, 0, -5))
    }

    @Test
    @Config(qualifiers = "+de")
    fun `German has one set of units, Min and Std, for every screen`() {
        assertEquals(listOf("25 Min.", "2 Std.", "1 Std. 30 Min."), texts(25, 120, 90))
    }

    @Test
    fun `a duration counts whole minutes, down unless rounded up`() {
        val left = Duration.ofSeconds(61)
        assertEquals(1, wholeMinutes(left))
        assertEquals(2, wholeMinutes(left, roundUp = true))
        assertEquals(1, wholeMinutes(Duration.ofMinutes(1), roundUp = true))
        assertEquals(0, wholeMinutes(Duration.ofSeconds(-30), roundUp = true))
    }

    @Test
    fun `a Duration reads like its minutes`() {
        var out = ""
        compose.setContent { out = shortDuration(Duration.ofSeconds(59), roundUp = true) }
        compose.waitForIdle()
        assertEquals("1 min", out)
    }
}

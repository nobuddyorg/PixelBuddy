package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Daily time limits in the settings (#97). */
class TimeLimitSettingsTest {
    private val feed = AppKey("pkg.feed", "pkg.feed.Main", 0)
    private val chat = AppKey("pkg.chat", "pkg.chat.Main", 0)

    @Test
    fun `apps get a limit, a new one in its place, and lose it again`() {
        val limited = Settings().withTimeLimit(feed, 30).withTimeLimit(chat, 60)

        assertEquals(listOf(AppLimit(feed, 30), AppLimit(chat, 60)), limited.timeLimits.limits)
        assertEquals(AppLimit(chat, 60), limited.timeLimitFor(chat))
        // Changed in place, so the list keeps its order.
        assertEquals(
            listOf(AppLimit(feed, 45), AppLimit(chat, 60)),
            limited.withTimeLimit(feed, 45).timeLimits.limits,
        )
        assertEquals(listOf(AppLimit(chat, 60)), limited.withTimeLimit(feed, null).timeLimits.limits)
        assertNull(limited.withTimeLimit(feed, null).timeLimitFor(feed))
        assertEquals(Settings(), Settings().withTimeLimit(feed, null))
    }

    @Test
    fun `apps with a limit count as stored, so they are cleaned up and wait for an import`() {
        val settings = Settings().withTimeLimit(feed, 30)

        assertEquals(setOf(feed), settings.appKeys)
        assertEquals(TimeLimitSettings(), settings.timeLimits.without(setOf(feed)))
        assertEquals(settings.timeLimits, settings.timeLimits.without(setOf(chat)))
    }

    @Test
    fun `turned off, the limits are kept for later`() {
        val settings = Settings().withTimeLimit(feed, 30)
        val off = settings.copy(timeLimits = settings.timeLimits.copy(enabled = false))

        assertEquals(listOf(AppLimit(feed, 30)), off.timeLimits.limits)
    }
}

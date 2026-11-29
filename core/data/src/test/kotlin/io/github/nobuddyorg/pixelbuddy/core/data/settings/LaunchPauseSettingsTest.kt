package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import org.junit.Test
import kotlin.test.assertEquals

class LaunchPauseSettingsTest {
    private val feed = AppKey("pkg.feed", "pkg.feed.Main", 0)
    private val chat = AppKey("pkg.chat", "pkg.chat.Main", 10)

    @Test
    fun `apps get a pause before opening one by one and lose it again`() {
        val paused = Settings().withLaunchPause(feed, on = true).withLaunchPause(chat, on = true)

        assertEquals(setOf(feed, chat), paused.launchPause.apps)
        assertEquals(paused, paused.withLaunchPause(feed, on = true))
        assertEquals(setOf(chat), paused.withLaunchPause(feed, on = false).launchPause.apps)
        assertEquals(Settings(), Settings().withLaunchPause(feed, on = false))
    }

    @Test
    fun `apps with a pause count as stored, so they are cleaned up and wait for an import`() {
        val settings = Settings().withLaunchPause(feed, on = true)

        assertEquals(setOf(feed), settings.appKeys)
    }

    @Test
    fun `the pause lengths`() {
        assertEquals(listOf(3, 5, 10, 15), PauseLength.entries.map { it.seconds })
    }
}

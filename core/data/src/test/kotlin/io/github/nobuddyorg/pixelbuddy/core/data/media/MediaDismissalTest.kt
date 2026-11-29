package io.github.nobuddyorg.pixelbuddy.core.data.media

import org.junit.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MediaDismissalTest {
    private val song =
        NowPlaying(
            packageName = "org.example.music",
            title = "Chiptune Sunrise",
            artist = "The Pixels",
            playing = true,
            canSkipPrevious = true,
            canSkipNext = true,
            art = null,
        )

    private val swiped = MediaDismissal.of(song)

    @Test
    fun `right after the swipe the song may still report playing, it stays hidden`() {
        assertNotNull(swiped.after(song))
        assertNotNull(swiped.after(song)?.after(song))
    }

    @Test
    fun `a player that only pauses on stop stays hidden while paused`() {
        val paused = song.copy(playing = false)

        assertNotNull(swiped.after(song)?.after(paused)?.after(paused))
    }

    @Test
    fun `the swiped song playing again after a pause, a stop or its end shows again`() {
        assertNull(swiped.after(song.copy(playing = false))?.after(song))
        assertNull(swiped.after(null)?.after(song))
    }

    @Test
    fun `another track or another app playing shows at once`() {
        assertNull(swiped.after(song.copy(title = "Next Level")))
        assertNull(swiped.after(song.copy(artist = "Someone else")))
        assertNull(swiped.after(song.copy(packageName = "org.example.podcast", title = "Episode 12")))
    }

    @Test
    fun `another app's paused session stays hidden until something plays`() {
        val podcast = song.copy(packageName = "org.example.podcast", title = "Episode 12", playing = false)

        val hidden = assertNotNull(swiped.after(podcast))
        assertNull(hidden.after(podcast.copy(playing = true)))
    }
}

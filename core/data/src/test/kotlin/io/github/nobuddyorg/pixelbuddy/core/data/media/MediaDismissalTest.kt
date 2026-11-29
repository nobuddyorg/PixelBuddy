package io.github.nobuddyorg.pixelbuddy.core.data.media

import org.junit.Test
import kotlin.test.assertEquals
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

    private val hidden = MediaDismissal.of(song)

    @Test
    fun `the hidden song stays hidden while it plays on, pauses and resumes`() {
        val paused = song.copy(playing = false)

        assertEquals(hidden, hidden.after(song))
        assertEquals(hidden, hidden.after(paused)?.after(paused)?.after(song))
    }

    @Test
    fun `the next track or another app playing shows at once`() {
        assertNull(hidden.after(song.copy(title = "Next Level")))
        assertNull(hidden.after(song.copy(artist = "Someone else")))
        assertNull(hidden.after(song.copy(packageName = "org.example.podcast", title = "Episode 12")))
    }

    @Test
    fun `another paused card doesn't take its place, it shows once it plays`() {
        val podcast = song.copy(packageName = "org.example.podcast", title = "Episode 12", playing = false)
        val nextTrackPaused = song.copy(title = "Next Level", playing = false)

        assertEquals(hidden, hidden.after(podcast))
        assertEquals(hidden, hidden.after(nextTrackPaused))
        assertNull(hidden.after(podcast)?.after(podcast.copy(playing = true)))
    }

    @Test
    fun `once nothing is left to show, the same song playing again is new`() {
        assertNull(hidden.after(null))
    }
}

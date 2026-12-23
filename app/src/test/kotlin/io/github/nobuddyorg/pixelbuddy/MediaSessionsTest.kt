package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaAction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowMediaSessionManager
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class MediaSessionsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(MediaSessionManager::class.java)
    private val sessions = mutableListOf<MediaSession>()
    private val recorder = RecordingPlayer()

    /** The sessions with a media notification; unknown (every session counts) unless a test says. */
    private val notified = MutableStateFlow<Set<MediaSession.Token>?>(null)
    private val media = MediaSessions(app, notified) { recorder }

    @After
    fun tearDown() {
        sessions.forEach { it.release() }
        ShadowMediaSessionManager.reset()
    }

    /** A playback state as players build it: timed now on the elapsed-realtime clock, unless [updateTime] says. */
    private fun state(
        state: Int,
        actions: Long = 0,
        updateTime: Long = SystemClock.elapsedRealtime(),
        position: Long = 0,
    ) = PlaybackState
        .Builder()
        .setState(state, position, 1f, updateTime)
        .setActions(actions)
        .build()

    private fun metadata(title: String) =
        MediaMetadata
            .Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "The Pixels")

    private fun player(
        packageName: String,
        title: String?,
        state: Int,
        actions: Long = 0,
        art: Bitmap? = null,
    ): MediaController {
        val session = MediaSession(app, packageName).also { sessions += it }
        val controller = MediaController(app, session.sessionToken)
        shadowOf(controller).setPackageName(packageName)
        shadowOf(controller).setPlaybackState(state(state, actions))
        if (title != null) {
            shadowOf(controller).setMetadata(
                metadata(title).apply { if (art != null) putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art) }.build(),
            )
        }
        shadowOf(manager).addController(controller)
        return controller
    }

    /** Runs what is due on the main looper, after moving its clock (and [SystemClock]) on by [duration]. */
    private fun idle(duration: Duration = Duration.ZERO) {
        val looper = shadowOf(Looper.getMainLooper())
        if (duration.isZero) looper.idle() else looper.idleFor(duration)
    }

    private fun MediaController.changeState(playback: PlaybackState) {
        shadowOf(this).setPlaybackState(playback)
        shadowOf(this).executeOnPlaybackStateChanged(playback)
        idle()
    }

    private fun MediaController.changeState(state: Int) = changeState(state(state))

    private fun MediaController.changeTrack(title: String) {
        val track = metadata(title).build()
        shadowOf(this).setMetadata(track)
        shadowOf(this).executeOnMetadataChanged(track)
        idle()
    }

    /** A player that writes down what it was asked to do. */
    private class RecordingPlayer : Player {
        val calls = mutableListOf<String>()

        override fun play() {
            calls += "play"
        }

        override fun pause() {
            calls += "pause"
        }

        override fun previous() {
            calls += "previous"
        }

        override fun next() {
            calls += "next"
        }
    }

    @Test
    fun `nothing plays, nothing shows`() =
        runTest {
            media.nowPlaying().test { assertNull(awaitItem()) }
        }

    @Test
    fun `the playing session wins over a paused one`() =
        runTest {
            player("org.example.paused", "Paused song", PlaybackState.STATE_PAUSED)
            val art = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
            player(
                "org.example.music",
                "Chiptune",
                PlaybackState.STATE_PLAYING,
                actions = PlaybackState.ACTION_SKIP_TO_NEXT,
                art = art,
            )

            media.nowPlaying().test {
                val playing = assertNotNull(awaitItem())
                assertEquals("Chiptune", playing.title)
                assertEquals("The Pixels", playing.artist)
                assertEquals("org.example.music", playing.packageName)
                assertTrue(playing.playing)
                assertTrue(playing.canSkipNext)
                assertFalse(playing.canSkipPrevious)
                assertNotNull(playing.art)
            }
        }

    @Test
    fun `a paused session shows so it can be resumed, one without a title doesn't`() =
        runTest {
            player("org.example.podcast", null, PlaybackState.STATE_PLAYING)
            player("org.example.paused", "Episode 12", PlaybackState.STATE_PAUSED)

            media.nowPlaying().test {
                val paused = assertNotNull(awaitItem())
                assertEquals("Episode 12", paused.title)
                assertFalse(paused.playing)
            }
        }

    @Test
    fun `changes of the session show up live`() =
        runTest {
            val controller = player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)

            media.nowPlaying().test {
                assertTrue(assertNotNull(awaitItem()).playing)
                controller.changeState(PlaybackState.STATE_PAUSED)
                assertFalse(assertNotNull(awaitItem()).playing)
            }
        }

    @Test
    fun `album art that arrives after the title shows (#150)`() =
        runTest {
            val controller = player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)

            media.nowPlaying().test {
                assertNull(assertNotNull(awaitItem()).art)
                val art = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
                val track = metadata("Chiptune").putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art).build()
                shadowOf(controller).setMetadata(track)
                shadowOf(controller).executeOnMetadataChanged(track)
                idle()
                assertEquals(art, assertNotNull(awaitItem()).art)
            }
        }

    @Test
    fun `state updates keep the metadata the session handed over, so they aren't a new track (#150)`() =
        runTest {
            val art = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
            val controller =
                player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING, actions = 0, art = art)

            media.nowPlaying().test {
                assertEquals(art, assertNotNull(awaitItem()).art)
                // Android unparcels the metadata anew, with a new bitmap, each time a controller is asked for it.
                val copy = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
                shadowOf(controller).setMetadata(
                    metadata("Chiptune").putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, copy).build(),
                )
                controller.changeState(state(PlaybackState.STATE_PLAYING, updateTime = SystemClock.elapsedRealtime()))
                controller.changeState(state(PlaybackState.STATE_BUFFERING))
                expectNoEvents()
            }
        }

    @Test
    fun `stopped, empty and failed sessions don't show`() =
        runTest {
            player("org.example.stopped", "Chiptune", PlaybackState.STATE_STOPPED)
            player("org.example.none", "Episode 12", PlaybackState.STATE_NONE)
            player("org.example.error", "Radio", PlaybackState.STATE_ERROR)

            media.nowPlaying().test { assertNull(awaitItem()) }
        }

    @Test
    fun `the controls go when the player stops, and come back when it plays`() =
        runTest {
            val controller = player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)

            media.nowPlaying().test {
                assertNotNull(awaitItem())
                controller.changeState(PlaybackState.STATE_STOPPED)
                assertNull(awaitItem())
                controller.changeState(PlaybackState.STATE_ERROR)
                expectNoEvents()
                controller.changeState(PlaybackState.STATE_PLAYING)
                assertTrue(assertNotNull(awaitItem()).playing)
            }
        }

    @Test
    fun `buffering, skipping and seeking count as playing, the controls don't blink away`() =
        runTest {
            val controller = player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)

            media.nowPlaying().test {
                assertTrue(assertNotNull(awaitItem()).playing)
                listOf(
                    PlaybackState.STATE_SKIPPING_TO_NEXT,
                    PlaybackState.STATE_BUFFERING,
                    PlaybackState.STATE_FAST_FORWARDING,
                    PlaybackState.STATE_CONNECTING,
                ).forEach { controller.changeState(it) }
                expectNoEvents()
            }
        }

    @Test
    fun `a session that is destroyed goes at once, before the list of sessions changes`() =
        runTest {
            val podcast = player("org.example.podcast", "Episode 12", PlaybackState.STATE_PAUSED)
            val music = player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)

            media.nowPlaying().test {
                assertEquals("Chiptune", assertNotNull(awaitItem()).title)
                // Its app was closed: Android releases the session, which still says it plays.
                shadowOf(music).executeOnSessionDestroyed()
                idle()
                assertEquals("Episode 12", assertNotNull(awaitItem()).title)
                shadowOf(podcast).executeOnSessionDestroyed()
                idle()
                assertNull(awaitItem())
            }
        }

    @Test
    fun `a paused session shows for five minutes after the pause, then goes, and comes back when it plays`() =
        runTest {
            val controller = player("org.example.podcast", "Episode 12", PlaybackState.STATE_PLAYING)

            media.nowPlaying().test {
                assertTrue(assertNotNull(awaitItem()).playing)
                idle(Duration.ofMinutes(10))
                // Playing never runs out; the five minutes start with the pause.
                controller.changeState(PlaybackState.STATE_PAUSED)
                assertFalse(assertNotNull(awaitItem()).playing)
                idle(Duration.ofMinutes(5).minusMillis(1))
                expectNoEvents()
                idle(Duration.ofMillis(1))
                assertNull(awaitItem())

                controller.changeState(PlaybackState.STATE_PLAYING)
                assertTrue(assertNotNull(awaitItem()).playing)
                // Paused again: the five minutes start over.
                controller.changeState(PlaybackState.STATE_PAUSED)
                assertFalse(assertNotNull(awaitItem()).playing)
                idle(Duration.ofMinutes(4))
                expectNoEvents()
                idle(Duration.ofMinutes(1))
                assertNull(awaitItem())
            }
        }

    @Test
    fun `resumed before the time is up, the pause timer is dropped`() =
        runTest {
            val controller = player("org.example.podcast", "Episode 12", PlaybackState.STATE_PAUSED)

            media.nowPlaying().test {
                assertFalse(assertNotNull(awaitItem()).playing)
                idle(Duration.ofMinutes(4))
                controller.changeState(PlaybackState.STATE_PLAYING)
                assertTrue(assertNotNull(awaitItem()).playing)
                idle(Duration.ofMinutes(10))
                expectNoEvents()
            }
        }

    @Test
    fun `away from home nothing runs, and back on home an old pause is already gone`() =
        runTest {
            player("org.example.podcast", "Episode 12", PlaybackState.STATE_PAUSED)

            media.nowPlaying().test {
                assertFalse(assertNotNull(awaitItem()).playing)
            }
            // Home left: no timer is left behind.
            assertEquals(Duration.ZERO, shadowOf(Looper.getMainLooper()).nextScheduledTaskTime)
            idle(Duration.ofMinutes(6))

            media.nowPlaying().test { assertNull(awaitItem()) }
        }

    @Test
    fun `the pause of a player that doesn't say when it paused counts from when home saw it`() =
        runTest {
            val controller = player("org.example.podcast", "Episode 12", PlaybackState.STATE_PLAYING)
            controller.changeState(state(PlaybackState.STATE_PAUSED, updateTime = 0))

            media.nowPlaying().test {
                assertFalse(assertNotNull(awaitItem()).playing)
                idle(Duration.ofMinutes(3))
                // Still the same pause, now with a time on another clock: still counted from when home saw it.
                controller.changeState(state(PlaybackState.STATE_PAUSED, updateTime = Long.MAX_VALUE))
                expectNoEvents()
                idle(Duration.ofMinutes(2))
                assertNull(awaitItem())
            }
        }

    @Test
    fun `a player that doesn't say when it paused, paused anew while home was away, still shows`() =
        runTest {
            val controller = player("org.example.podcast", "Episode 12", PlaybackState.STATE_PLAYING)
            controller.changeState(state(PlaybackState.STATE_PAUSED, updateTime = 0))
            val flow = media.nowPlaying()

            flow.test { assertFalse(assertNotNull(awaitItem()).playing) }
            // Away from home: played on for 20 minutes in the player app, then paused again, further on.
            controller.changeState(state(PlaybackState.STATE_PLAYING, updateTime = 0))
            idle(Duration.ofMinutes(20))
            controller.changeState(
                state(PlaybackState.STATE_PAUSED, updateTime = 0, position = Duration.ofMinutes(20).toMillis()),
            )

            flow.test {
                assertFalse(assertNotNull(awaitItem()).playing)
                idle(Duration.ofMinutes(5))
                assertNull(awaitItem())
            }
        }

    @Test
    fun `an old pause of a player that doesn't say when it paused doesn't come back each time home does`() =
        runTest {
            val controller = player("org.example.podcast", "Episode 12", PlaybackState.STATE_PLAYING)
            controller.changeState(state(PlaybackState.STATE_PAUSED, updateTime = 0))
            val flow = media.nowPlaying()

            flow.test { assertFalse(assertNotNull(awaitItem()).playing) }
            idle(Duration.ofMinutes(6))

            flow.test { assertNull(awaitItem()) }
            idle(Duration.ofHours(2))
            flow.test { assertNull(awaitItem()) }
        }

    @Test
    fun `the same pause told again with a new time doesn't show anew`() =
        runTest {
            val controller = player("org.example.music", "Chiptune", PlaybackState.STATE_PAUSED)
            val flow = media.nowPlaying()

            flow.test {
                assertFalse(assertNotNull(awaitItem()).playing)
                idle(Duration.ofMinutes(3))
                // E.g. on reconnecting: the player tells its pause again, timed now.
                controller.changeState(PlaybackState.STATE_PAUSED)
                expectNoEvents()
                idle(Duration.ofMinutes(2))
                assertNull(awaitItem())
            }
            idle(Duration.ofHours(1))
            controller.changeState(PlaybackState.STATE_PAUSED)

            flow.test { assertNull(awaitItem()) }
        }

    @Test
    fun `only sessions with a media notification show, like in Android's own media controls`() =
        runTest {
            // E.g. a muted video in a feed: a session that "plays", but no media notification.
            val feed = player("org.example.feed", "Clip", PlaybackState.STATE_PLAYING)
            val music = player("org.example.music", "Chiptune", PlaybackState.STATE_PAUSED)
            notified.value = setOf(music.sessionToken)

            media.nowPlaying().test {
                assertEquals("Chiptune", assertNotNull(awaitItem()).title)
                // The music's notification goes: so do the controls.
                notified.value = emptySet()
                assertNull(awaitItem())
                notified.value = setOf(feed.sessionToken)
                assertEquals("Clip", assertNotNull(awaitItem()).title)
            }
        }

    @Test
    fun `the controls don't reach a session without a media notification`() =
        runTest {
            player("org.example.feed", "Clip", PlaybackState.STATE_PLAYING)
            notified.value = emptySet()

            media.nowPlaying().test {
                assertNull(awaitItem())
                media.control(MediaAction.PlayPause)
                assertEquals(emptyList<String>(), recorder.calls)
            }
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class) // Virtual time (runCurrent) is still experimental.
    fun `the controls still work once a second home has taken over and the first one stops`() =
        runTest {
            player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)
            val first = media.nowPlaying().launchIn(backgroundScope)
            runCurrent()

            media.nowPlaying().test {
                assertNotNull(awaitItem())
                first.cancelAndJoin()

                media.control(MediaAction.PlayPause)
                assertEquals(listOf("pause"), recorder.calls)
                media.hide()
                assertNull(awaitItem())
            }
            // No home any more: nothing is held or controlled.
            media.control(MediaAction.PlayPause)
            assertEquals(listOf("pause"), recorder.calls)
        }

    @Test
    fun `play and pause toggle, skips skip`() {
        perform(MediaAction.PlayPause, playing = true, recorder)
        perform(MediaAction.PlayPause, playing = false, recorder)
        perform(MediaAction.Next, playing = true, recorder)
        perform(MediaAction.Previous, playing = true, recorder)

        assertEquals(listOf("pause", "play", "next", "previous"), recorder.calls)
    }

    @Test
    fun `hidden, the controls go at once and the music plays on untouched`() =
        runTest {
            player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)

            media.nowPlaying().test {
                assertNotNull(awaitItem())
                media.hide()
                assertNull(awaitItem())
                // Hidden controls don't reach it.
                media.control(MediaAction.PlayPause)
                idle(Duration.ofMinutes(10))

                assertEquals(emptyList<String>(), recorder.calls)
                expectNoEvents()
            }
        }

    @Test
    fun `hidden, a pause and a resume of the same song keep it hidden, the next track shows`() =
        runTest {
            val controller = player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)

            media.nowPlaying().test {
                assertNotNull(awaitItem())
                media.hide()
                assertNull(awaitItem())
                controller.changeState(PlaybackState.STATE_PAUSED)
                controller.changeState(PlaybackState.STATE_PLAYING)
                expectNoEvents()

                controller.changeTrack("Next Level")
                val next = assertNotNull(awaitItem())
                assertEquals("Next Level", next.title)
                assertTrue(next.playing)
            }
        }

    @Test
    fun `hidden, another paused card doesn't take its place, another app that plays shows`() =
        runTest {
            val music = player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)
            val podcast = player("org.example.podcast", "Episode 12", PlaybackState.STATE_PAUSED)

            media.nowPlaying().test {
                assertEquals("Chiptune", assertNotNull(awaitItem()).title)
                media.hide()
                assertNull(awaitItem())
                music.changeState(PlaybackState.STATE_PAUSED)
                expectNoEvents()

                podcast.changeState(PlaybackState.STATE_PLAYING)
                assertEquals("Episode 12", assertNotNull(awaitItem()).title)
                // Shown again, the controls reach it.
                media.control(MediaAction.PlayPause)
                assertEquals(listOf("pause"), recorder.calls)
            }
        }

    @Test
    fun `hidden, once the song stopped or its pause ran out, playing it again is new`() =
        runTest {
            val controller = player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)

            media.nowPlaying().test {
                assertNotNull(awaitItem())
                media.hide()
                assertNull(awaitItem())
                controller.changeState(PlaybackState.STATE_STOPPED)
                controller.changeState(PlaybackState.STATE_PLAYING)
                assertEquals("Chiptune", assertNotNull(awaitItem()).title)

                media.hide()
                assertNull(awaitItem())
                controller.changeState(PlaybackState.STATE_PAUSED)
                idle(Duration.ofMinutes(5))
                controller.changeState(PlaybackState.STATE_PLAYING)
                assertEquals("Chiptune", assertNotNull(awaitItem()).title)
            }
        }

    @Test
    fun `hidden stays hidden when home comes back`() =
        runTest {
            player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)
            // Home collects the same flow each time it comes back.
            val flow = media.nowPlaying()

            flow.test {
                assertNotNull(awaitItem())
                media.hide()
                assertNull(awaitItem())
            }

            flow.test { assertNull(awaitItem()) }
        }

    @Test
    fun `hidden, the controls switched on again show it again, on home and right away`() =
        runTest {
            player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)
            val flow = media.nowPlaying()

            flow.test {
                assertNotNull(awaitItem())
                media.hide()
                assertNull(awaitItem())
            }
            // Switched off and on in the settings while home is away.
            media.show()
            flow.test {
                assertEquals("Chiptune", assertNotNull(awaitItem()).title)
                media.hide()
                assertNull(awaitItem())
                media.show()
                assertEquals("Chiptune", assertNotNull(awaitItem()).title)
            }
        }

    @Test
    fun `controls and hiding without a shown session do nothing`() {
        media.control(MediaAction.PlayPause)
        media.hide()

        assertEquals(emptyList<String>(), recorder.calls)
    }

    @Test
    fun `the controls reach the shown session through its transport controls`() =
        runTest {
            val real = MediaSessions(app)
            player("org.example.music", "Chiptune", PlaybackState.STATE_PLAYING)

            real.nowPlaying().test {
                awaitItem()
                MediaAction.entries.forEach(real::control)
                cancelAndIgnoreRemainingEvents()
            }
        }
}

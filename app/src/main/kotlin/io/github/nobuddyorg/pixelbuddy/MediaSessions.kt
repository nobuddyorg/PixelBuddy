package io.github.nobuddyorg.pixelbuddy

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaAction
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaDismissal
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaPlayback
import io.github.nobuddyorg.pixelbuddy.core.data.media.NowPlaying
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.Duration

/**
 * The playing media (#25) through the media sessions Android lets a granted notification listener see. Listens
 * only while [nowPlaying] is collected (home visible); nothing is stored. The controls act on a session through
 * [playerOf].
 */
class MediaSessions internal constructor(
    context: Context,
    private val playerOf: (MediaController) -> Player,
) : MediaPlayback {
    constructor(context: Context) : this(context, { it.transportControls.asPlayer() })

    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(context, NotificationService::class.java)
    private val main = Handler(Looper.getMainLooper())

    /** The session shown, for the controls; only touched on the main thread. */
    private var shown: MediaController? = null

    /**
     * The controls swiped aside (#103), until something new plays or they are switched on again ([show]); in memory
     * only, at most while the app runs. Coming back to home keeps it. Only touched on the main thread.
     */
    private var dismissal: MediaDismissal? = null

    /**
     * When home first saw a session paused, for players that don't say when they paused (#104); kept while it stays
     * paused and home stays visible. Away from home a resume and a new pause go unseen, so home coming back counts
     * afresh: shown a bit longer rather than gone at once. Only touched on the main thread.
     */
    private val firstSeenPaused = mutableMapOf<MediaSession.Token, Long>()

    /** Picks again and sends the result while [nowPlaying] is collected. */
    private var refresh: () -> Unit = {}

    override fun nowPlaying(): Flow<NowPlaying?> =
        callbackFlow {
            // Each session with its own callback, so the one that ends is known (#104).
            var watched = emptyMap<MediaController, MediaController.Callback>()
            val pauseTimer = Any()

            fun update() {
                main.removeCallbacksAndMessages(pauseTimer)
                val now = SystemClock.elapsedRealtime()
                val pick = pick(watched.keys.toList(), now)
                trySend(pick.nowPlaying)
                // The paused session shown runs out while home is visible: picked again right then (#104). Only
                // while collected; coming back to home picks again anyway.
                pick.pauseEnds?.let { main.postDelayed({ update() }, pauseTimer, it - now) }
            }

            fun callbackFor(controller: MediaController) =
                object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) = update()

                    override fun onMetadataChanged(metadata: MediaMetadata?) = update()

                    override fun onSessionDestroyed() {
                        // Gone, also when its app was closed or died: Android releases its sessions (#104). The list
                        // of active sessions may only follow later.
                        controller.unregisterCallback(this)
                        watched = watched - controller
                        update()
                    }
                }

            fun watch(sessions: List<MediaController>?) {
                watched.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
                watched = sessions.orEmpty().associateWith(::callbackFor)
                watched.forEach { (controller, callback) -> controller.registerCallback(callback, main) }
                update()
            }
            val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener(::watch)
            refresh = ::update
            try {
                watch(manager.getActiveSessions(listener))
                manager.addOnActiveSessionsChangedListener(sessionsChanged, listener, main)
            } catch (_: SecurityException) {
                // No notification access (yet): nothing to show.
                trySend(null)
            }
            awaitClose {
                manager.removeOnActiveSessionsChangedListener(sessionsChanged)
                watched.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
                main.removeCallbacksAndMessages(pauseTimer)
                // Away from home a new pause can't be told from the old one (#104).
                firstSeenPaused.clear()
                shown = null
                refresh = {}
            }
        }.conflate().distinctUntilChanged()

    /** What [pick] shows, and when that runs out on its own if it is a paused session (#104). */
    private data class Pick(
        val nowPlaying: NowPlaying?,
        val pauseEnds: Long?,
    )

    /**
     * The first session that plays, else the first one paused less than [PAUSED_TIMEOUT] before [now] (#104), so it
     * can still be resumed. Stopped, failed and empty sessions never show, nor ones without a title; nothing shows
     * while the controls are hidden (#103).
     */
    private fun pick(
        controllers: List<MediaController>,
        now: Long,
    ): Pick {
        val candidates = controllers.filter { it.metadata?.title() != null }
        val paused = candidates.filter { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        firstSeenPaused.keys.retainAll(paused.map { it.sessionToken }.toSet())
        val pauseEnds = paused.associateWith { it.pausedSince(now) + PAUSED_TIMEOUT.toMillis() }
        val controller =
            candidates.firstOrNull { it.isPlaying } ?: paused.firstOrNull { pauseEnds.getValue(it) > now }
        val nowPlaying = controller?.nowPlaying()
        dismissal = dismissal?.after(nowPlaying)
        // Hidden controls don't reach the session either.
        shown = controller?.takeIf { dismissal == null }
        return Pick(nowPlaying?.takeIf { dismissal == null }, controller?.let(pauseEnds::get))
    }

    /**
     * When this session paused, on the clock its state is timed with ([SystemClock.elapsedRealtime]): the state's
     * update time. A player that leaves it out (0) or uses another clock (later than [now]) counts from when home
     * first saw it paused (since home came back, see [firstSeenPaused]).
     */
    private fun MediaController.pausedSince(now: Long): Long =
        playbackState?.lastPositionUpdateTime?.takeIf { it in 1..now }
            ?: firstSeenPaused.getOrPut(sessionToken) { now }

    private fun MediaController.nowPlaying(): NowPlaying? {
        val metadata = metadata ?: return null
        val actions = playbackState?.actions ?: 0L
        return NowPlaying(
            packageName = packageName,
            title = metadata.title().orEmpty(),
            artist = metadata.artist().orEmpty(),
            playing = isPlaying,
            canSkipPrevious = actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
            canSkipNext = actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
            art = metadata.art(),
        )
    }

    override fun control(action: MediaAction) {
        val controller = shown ?: return
        perform(action, playing = controller.isPlaying, playerOf(controller))
    }

    override fun hide() {
        dismissal = shown?.nowPlaying()?.let(MediaDismissal::of) ?: return
        // Gone at once; the player is left alone.
        refresh()
    }

    override fun show() {
        dismissal = null
        refresh()
    }

    private val MediaController.isPlaying: Boolean get() = playbackState?.state in PLAYING

    private fun MediaMetadata.title(): String? =
        (getText(MediaMetadata.METADATA_KEY_TITLE) ?: getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE))
            ?.toString()
            ?.takeIf { it.isNotBlank() }

    private fun MediaMetadata.artist(): String? =
        (getText(MediaMetadata.METADATA_KEY_ARTIST) ?: getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE))
            ?.toString()

    private fun MediaMetadata.art(): Bitmap? =
        getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

    private companion object {
        /**
         * Shown as playing: the states [PlaybackState.isActive] counts (API 31, so listed here). Buffering, a skip
         * or a seek keeps the controls, they don't blink away (#104).
         */
        val PLAYING =
            setOf(
                PlaybackState.STATE_PLAYING,
                PlaybackState.STATE_BUFFERING,
                PlaybackState.STATE_CONNECTING,
                PlaybackState.STATE_FAST_FORWARDING,
                PlaybackState.STATE_REWINDING,
                PlaybackState.STATE_SKIPPING_TO_NEXT,
                PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
                PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
            )

        /** How long a paused session still shows, so it can be resumed; then the controls go (#104). */
        val PAUSED_TIMEOUT: Duration = Duration.ofMinutes(5)
    }
}

/** What the controls do to a player. */
internal interface Player {
    fun play()

    fun pause()

    fun previous()

    fun next()
}

private fun MediaController.TransportControls.asPlayer() =
    object : Player {
        override fun play() = this@asPlayer.play()

        override fun pause() = this@asPlayer.pause()

        override fun previous() = skipToPrevious()

        override fun next() = skipToNext()
    }

/** Carries out [action] on [player]; play/pause toggles by whether it is [playing]. */
internal fun perform(
    action: MediaAction,
    playing: Boolean,
    player: Player,
) {
    when (action) {
        MediaAction.PlayPause -> if (playing) player.pause() else player.play()
        MediaAction.Previous -> player.previous()
        MediaAction.Next -> player.next()
    }
}

package io.github.nobuddyorg.pixelbuddy.core.data.media

/**
 * The media controls swiped aside (#103). They stay hidden until something starts playing: another app, another
 * track, or the swiped one again after it was seen not playing. Right after the swipe a player may still report
 * playing for a moment; that doesn't bring them back. A paused session of another app stays hidden too: the swipe
 * cleared the controls, it shouldn't swap in the next card. Held in memory only, never in the settings.
 */
data class MediaDismissal(
    private val packageName: String,
    private val title: String,
    private val artist: String,
    /** Seen not playing since the swipe: playing now is a new start. */
    private val quiet: Boolean = false,
) {
    /** This dismissal once [now] is what plays (null: nothing); null when it ends and [now] shows again. */
    fun after(now: NowPlaying?): MediaDismissal? =
        when {
            // Only the first playing session is ever shown: when none shows playing, the swiped one doesn't play.
            now == null || !now.playing -> copy(quiet = true)

            now.packageName != packageName || now.title != title || now.artist != artist -> null

            quiet -> null

            else -> this
        }

    companion object {
        /** [nowPlaying], swiped aside. */
        fun of(nowPlaying: NowPlaying): MediaDismissal =
            MediaDismissal(nowPlaying.packageName, nowPlaying.title, nowPlaying.artist)
    }
}

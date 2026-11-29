package io.github.nobuddyorg.pixelbuddy.core.data.media

/**
 * The media controls swiped aside (#103): this track of this app is hidden until something new plays. Another track
 * or another app that plays shows at once. A pause and a resume of the hidden track is the same playback, so it
 * stays hidden; another paused card doesn't take its place either, the swipe cleared the controls. Once nothing is
 * left to show (the player stopped, went away or paused too long, #104), whatever plays next is new, even the same
 * track again. Switching the controls off and on in the settings ends it too ([MediaPlayback.show]). Held in memory
 * only, never in the settings.
 */
data class MediaDismissal(
    private val packageName: String,
    private val title: String,
    private val artist: String,
) {
    /** This dismissal once [now] is what would show (null: nothing); null when it ends and [now] shows again. */
    fun after(now: NowPlaying?): MediaDismissal? =
        when {
            now == null -> null
            now.packageName == packageName && now.title == title && now.artist == artist -> this
            now.playing -> null
            else -> this
        }

    companion object {
        /** [nowPlaying], swiped aside. */
        fun of(nowPlaying: NowPlaying): MediaDismissal =
            MediaDismissal(nowPlaying.packageName, nowPlaying.title, nowPlaying.artist)
    }
}

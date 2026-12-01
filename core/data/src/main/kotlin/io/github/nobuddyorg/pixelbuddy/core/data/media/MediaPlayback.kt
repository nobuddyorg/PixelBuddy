package io.github.nobuddyorg.pixelbuddy.core.data.media

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow

/** What is playing (#25): the active media session that plays, or was paused a few minutes ago at most (#104). */
data class NowPlaying(
    /** The player app, e.g. to open it. */
    val packageName: String,
    val title: String,
    val artist: String,
    val playing: Boolean,
    val canSkipPrevious: Boolean,
    val canSkipNext: Boolean,
    /**
     * The album art as the app provides it; home pixelates it. Compared by identity: the same metadata keeps the same
     * bitmap, so a play or pause is no new track (#150).
     */
    val art: Bitmap?,
)

enum class MediaAction { PlayPause, Previous, Next }

/** The playing media, through the opt-in notification access (#24, #25). */
interface MediaPlayback {
    /**
     * What is playing now, updated live while collected; null when nothing plays or the access isn't granted, once
     * the player stopped, went away or paused a while ago (#104), and while the controls are hidden (#103).
     */
    fun nowPlaying(): Flow<NowPlaying?>

    /** Controls the session [nowPlaying] last showed. */
    fun control(action: MediaAction)

    /**
     * Hides what [nowPlaying] shows until something new plays (#103, see [MediaDismissal]). The playback isn't
     * touched: an accidental swipe must not cut the music.
     */
    fun hide()

    /**
     * Ends [hide]: [nowPlaying] shows what plays again, the hidden track too. For the controls switched on again in
     * the settings, the way back that doesn't wait for something new to play (#103).
     */
    fun show()
}

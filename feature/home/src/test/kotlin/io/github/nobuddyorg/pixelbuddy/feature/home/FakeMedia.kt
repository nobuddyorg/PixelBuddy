package io.github.nobuddyorg.pixelbuddy.feature.home

import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaAction
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaPlayback
import io.github.nobuddyorg.pixelbuddy.core.data.media.NowPlaying
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Media for the route (#25): shows [song] until hidden, and writes down what it was asked to do. */
internal class FakeMedia(
    song: NowPlaying,
) : MediaPlayback {
    val playing = MutableStateFlow<NowPlaying?>(song)
    val calls = mutableListOf<String>()

    override fun nowPlaying(): Flow<NowPlaying?> = playing

    override fun control(action: MediaAction) {
        calls += action.name
    }

    override fun hide() {
        calls += "hide"
        playing.value = null
    }

    override fun show() {
        calls += "show"
    }
}

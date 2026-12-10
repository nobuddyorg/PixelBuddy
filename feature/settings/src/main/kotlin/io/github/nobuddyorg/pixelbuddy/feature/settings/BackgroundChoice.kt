package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream

/**
 * Home's background of your own and the sky as the phone's wallpaper, out of the settings route (#255): a picture
 * picked is kept in [store] on [io] and chosen through [onUpdate], or what went wrong is said ([problem]); the sky is
 * set as wallpaper one at a time ([wallpaper]). The photo picker and the wallpaper itself stay the route's. The route
 * creates it with [saver], so a problem is still said after a recreation.
 */
internal class BackgroundChoice(
    private val store: BackgroundStore?,
    private val io: CoroutineDispatcher,
    private val onUpdate: ((Settings) -> Settings) -> Unit,
    problem: Int? = null,
) {
    /** What went wrong with the last picture picked, as a string resource; null if nothing did. */
    var problem by mutableStateOf(problem)
        private set

    /** How setting the wallpaper goes. */
    var wallpaper by mutableStateOf(WallpaperStatus.Idle)
        private set

    /** What the background section shows: none to pick without a [store]. */
    val ui: BackgroundUi get() = BackgroundUi(available = store != null, problem = problem)

    /** The picker opens: the last problem isn't said any more. */
    fun picking() {
        problem = null
    }

    /** Keeps the picture [open] reads, once, as home's background; anything that goes wrong means unreadable. */
    suspend fun import(open: () -> InputStream?) {
        val store = store ?: return
        val result =
            withContext(io) {
                try {
                    open()?.use(store::import)
                } catch (_: IOException) {
                    null
                } ?: BackgroundStore.ImportResult.Unreadable
            }
        problem =
            when (result) {
                is BackgroundStore.ImportResult.Imported -> {
                    onUpdate { it.copy(appearance = it.appearance.withBackground(result.name)) }
                    null
                }

                BackgroundStore.ImportResult.TooLarge -> {
                    R.string.background_too_large
                }

                BackgroundStore.ImportResult.Unreadable -> {
                    R.string.background_unreadable
                }
            }
    }

    /** Sets the wallpaper with [set] on [io], in [scope]; a tap while one is being set does nothing. */
    fun setWallpaper(
        scope: CoroutineScope,
        set: () -> WallpaperStatus,
    ) {
        if (wallpaper == WallpaperStatus.Working) return
        wallpaper = WallpaperStatus.Working
        scope.launch { wallpaper = withContext(io) { set() } }
    }

    /** Another page opens: how the last wallpaper went isn't said there. */
    fun leave() {
        wallpaper = WallpaperStatus.Idle
    }

    companion object {
        /** Keeps the problem; the wallpaper starts idle again. */
        fun saver(
            store: BackgroundStore?,
            io: CoroutineDispatcher,
            onUpdate: ((Settings) -> Settings) -> Unit,
        ): Saver<BackgroundChoice, Int> =
            Saver(save = { it.problem }, restore = { BackgroundChoice(store, io, onUpdate, it) })
    }
}

package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Keeps the system wallpaper equal to the sky while [sync] is on: when the sky, its dithering, the scanlines, its
 * world or the background's strength (#346) change, also a sky that follows the sun moving on to the next phase and
 * the world of the day the next world at midnight (#329), [update] sets the wallpaper again. Call it on home, inside
 * the theme; it works while home is shown, and looks again each time home comes back: syncing may have been off
 * meanwhile ([forgetSyncedWallpaper]). [update] must go by the settings and the time as they are then, not by this
 * theme: as home comes back, that is still the one it left with, and its old sky would replace a newer one or, with
 * syncing off by now, a wallpaper of the user's. It runs off the main thread; while home is out of sight, the app's
 * alarm does the same.
 */
@Composable
fun KeepWallpaperInSync(
    sync: WallpaperSync,
    update: suspend () -> Unit,
) {
    val target = sync.target ?: return
    val currentUpdate by rememberUpdatedState(update)
    val style = PixelBuddyTheme.style
    val world = style.backdrop?.world
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, target, style.sky, style.dithering, style.scanlines, world, style.backgroundStrength) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.IO) { currentUpdate() }
        }
    }
}

/**
 * Sets the sky in [style] as the wallpaper [sync] names, unless exactly this one was set last: for the wallpaper kept
 * in sync, on home ([KeepWallpaperInSync]) and while home is out of sight, e.g. the lock screen at midnight. Blocking:
 * call it off the main thread. True if it was set now; false with [sync] off.
 */
fun syncWallpaper(
    context: Context,
    style: PixelBuddyStyle,
    sync: WallpaperSync,
): Boolean = sync.target?.let { SkyWallpaper.syncIfChanged(context, style, it) } ?: false

/**
 * Forgets which wallpaper was set last, while syncing is off: the user may set another one, and syncing switched on
 * again then sets even the same sky. Blocking: call it off the main thread.
 */
fun forgetSyncedWallpaper(context: Context) = SkyWallpaper.forget(context)

internal val WallpaperSync.target: WallpaperTarget?
    get() =
        when (this) {
            WallpaperSync.Off -> null
            WallpaperSync.Home -> WallpaperTarget.Home
            WallpaperSync.Lock -> WallpaperTarget.Lock
            WallpaperSync.Both -> WallpaperTarget.Both
        }

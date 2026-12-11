package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyImage
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

/** Where "Set as wallpaper" puts the sky. */
enum class WallpaperTarget(
    internal val flags: Int,
) {
    Home(WallpaperManager.FLAG_SYSTEM),
    Lock(WallpaperManager.FLAG_LOCK),
    Both(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

/** How the last "Set as wallpaper" went. */
enum class WallpaperStatus { Idle, Working, Done, Failed, NotAllowed }

/** Sets the launcher's sky as the system wallpaper. */
internal object SkyWallpaper {
    /**
     * Renders the sky in [style] at the exact screen size (portrait) and sets it for [target]. Blocking: call it
     * off the main thread. [context] should be an activity, which knows the screen it is on.
     */
    fun set(
        context: Context,
        style: PixelBuddyStyle,
        target: WallpaperTarget,
    ): WallpaperStatus {
        // The app's context, not the activity: Android keeps the manager after setBitmap (its completion callback is
        // held from native code), and with it the closed settings screen (found by the monkey test, #295).
        val manager = WallpaperManager.getInstance(context.applicationContext)
        if (!manager.isWallpaperSupported || !manager.isSetWallpaperAllowed) return WallpaperStatus.NotAllowed
        val size = context.screenSize()
        val bitmap =
            SkyImage.render(
                width = size.width,
                height = size.height,
                density = context.resources.displayMetrics.density,
                colors = style.sky,
                dithering = style.dithering,
                scanlines = style.scanlines,
                backdrop = style.backdrop?.world,
            )
        return try {
            // Only the home app tells Android the wallpaper size it wants. Without it Android keeps a wider size
            // (for scrolling home screens) and scales the sky up with smoothing, which blurs the dithering. PixelBuddy
            // doesn't scroll: the screen size, and the whole image visible.
            try {
                manager.suggestDesiredDimensions(size.width, size.height)
            } catch (_: SecurityException) {
                // Not the home app or no hint permission: the wallpaper is still set, maybe scaled.
            }
            val wholeImage = Rect(0, 0, size.width, size.height)
            if (manager.setBitmap(bitmap, wholeImage, true, target.flags) !=
                0
            ) {
                WallpaperStatus.Done
            } else {
                WallpaperStatus.Failed
            }
        } catch (_: IOException) {
            WallpaperStatus.Failed
        } catch (_: SecurityException) {
            WallpaperStatus.Failed
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Sets the sky for [target] unless exactly this wallpaper was set last, which a small file in the app's
     * no-backup storage remembers, so restarts and recompositions don't set it again. True if it was set now.
     */
    fun syncIfChanged(
        context: Context,
        style: PixelBuddyStyle,
        target: WallpaperTarget,
    ): Boolean {
        val size = context.screenSize()
        // Only a world (#303) adds to the key, so a sky set before there were worlds is not set again.
        val world = listOfNotNull(style.backdrop?.world?.name)
        val key =
            (
                listOf(
                    target.name,
                    style.sky.joinToString(",") { Integer.toHexString(it.toArgb()) },
                    style.dithering,
                    style.scanlines,
                    "${size.width}x${size.height}",
                ) + world
            ).joinToString("|")
        val last = File(context.noBackupFilesDir, LAST_SYNCED)
        // A marker that can't be read counts as not synced, one that can't be written is tried again next time: full
        // storage must not end home (#227).
        val synced =
            try {
                last.isFile && last.readText() == key
            } catch (_: IOException) {
                false
            }
        if (synced) return false
        val status = set(context, style, target)
        if (status == WallpaperStatus.Done) {
            try {
                last.writeText(key)
            } catch (_: IOException) {
                // Set again at the next start, when the marker may fit.
            }
        }
        return status == WallpaperStatus.Done
    }

    private const val LAST_SYNCED = "wallpaper-synced"

    /** The whole screen in pixels, system bars included, as portrait (width ≤ height). */
    internal fun Context.screenSize(): IntSize {
        val windows = getSystemService(WindowManager::class.java)
        val (width, height) =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                windows.maximumWindowMetrics.bounds.let { it.width() to it.height() }
            } else {
                // The way to read the full screen size before WindowMetrics (Android 11).
                @Suppress("DEPRECATION")
                val point = Point().also { windows.defaultDisplay.getRealSize(it) }
                point.x to point.y
            }
        return IntSize(max(1, min(width, height)), max(1, max(width, height)))
    }
}

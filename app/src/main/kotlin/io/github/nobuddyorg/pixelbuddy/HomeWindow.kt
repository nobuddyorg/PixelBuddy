package io.github.nobuddyorg.pixelbuddy

import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.core.graphics.drawable.toDrawable

/**
 * Shows the phone's wallpaper behind home while [on] (#266), else home's navy window. Set when the settings are read,
 * not in the theme before `onCreate`: picking a theme first would need a blocking read at every cold start. So a cold
 * start with the wallpaper on can show navy for its first frames.
 */
@Composable
internal fun ShowWallpaperBehind(
    window: Window,
    on: Boolean,
) {
    LaunchedEffect(window, on) { window.showWallpaper(on) }
}

/**
 * The phone's wallpaper behind this window while [on], without recreating the activity.
 * [WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER] only puts the wallpaper behind the window; it shows where the window
 * is translucent, so the background goes transparent and the window's pixel format translucent too. Off again, the
 * theme's navy and an opaque window are back.
 */
internal fun Window.showWallpaper(on: Boolean) {
    // Most start with it off, as the theme has it: nothing to change then, no extra layout pass at start.
    if (on == showsWallpaper) return
    if (on) {
        setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
        setFormat(PixelFormat.TRANSLUCENT)
        addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    } else {
        clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        setBackgroundDrawableResource(R.color.navy)
        setFormat(PixelFormat.OPAQUE)
    }
}

/** Whether this window shows the phone's wallpaper behind it (#266). */
internal val Window.showsWallpaper: Boolean
    get() = attributes.flags and WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER != 0

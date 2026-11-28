package io.github.nobuddyorg.pixelbuddy

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge

/**
 * Edge to edge with light system bar icons, also when the phone is in light mode (#74): PixelBuddy is dark in both
 * modes, and every sky is dark at the top for the clock.
 */
internal fun ComponentActivity.enableEdgeToEdgeOnDark() {
    val style = SystemBarStyle.dark(Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}

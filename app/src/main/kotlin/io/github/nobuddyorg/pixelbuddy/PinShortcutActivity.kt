package io.github.nobuddyorg.pixelbuddy

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.feature.home.PinShortcutDialog

/** What [PinShortcutActivity] needs of Android's request to pin a shortcut (#265). */
internal interface PinShortcutRequest {
    val label: String
    val icon: ImageBitmap?

    /** Pins the shortcut; false if the asking app took the request back meanwhile. */
    fun accept(): Boolean
}

/**
 * Another app asks home to add one of its shortcuts (#265), e.g. a browser's "Add to home screen" or a chat app's
 * conversation. Android starts this only in the default home app. It shows the shortcut's label and icon over the app
 * that asked, and pins it on "Add"; then it shows in its app's menu and in the search, where its ✕ removes it again.
 * Nothing but the request is read; "Cancel", Back or a tap beside it leave everything as it was.
 */
class PinShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = readRequest(this, intent)
        if (request == null) {
            finish()
            return
        }
        val settings = appContainer.settings
        setContent {
            // In the user's accent; nothing shows until it is read, so no other colour flashes up.
            val appearance by settings.appearance.collectAsStateWithLifecycle(initialValue = null)
            val current = appearance ?: return@setContent
            PixelBuddyTheme(current.toStyle()) {
                PinShortcutDialog(
                    label = request.label,
                    icon = request.icon,
                    onAdd = {
                        // A request taken back meanwhile simply isn't pinned.
                        runCatching { request.accept() }
                        finish()
                    },
                    onCancel = ::finish,
                )
            }
        }
    }

    internal companion object {
        /** Reads the request from Android's intent; a seam, as tests can't make a real one. */
        var readRequest: (Context, Intent) -> PinShortcutRequest? = ::platformRequest
    }
}

private fun platformRequest(
    context: Context,
    intent: Intent,
): PinShortcutRequest? {
    val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return null
    val request = runCatching { launcherApps.getPinItemRequest(intent) }.getOrNull() ?: return null
    if (request.requestType != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT || !request.isValid) return null
    val info = request.shortcutInfo ?: return null
    val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim().orEmpty()
    if (label.isEmpty()) return null
    val density = context.resources.displayMetrics.densityDpi
    val icon =
        runCatching { launcherApps.getShortcutIconDrawable(info, density)?.toBitmap()?.asImageBitmap() }.getOrNull()
    return object : PinShortcutRequest {
        override val label = label
        override val icon = icon

        override fun accept() = request.accept()
    }
}

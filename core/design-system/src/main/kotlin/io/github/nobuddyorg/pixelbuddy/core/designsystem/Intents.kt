package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher

/**
 * Starts the first of [intents] that works; true if one did. One that no app handles, or that its app guards with a
 * permission (SecurityException), is skipped (#181). [newTask]: in a task of its own, as a launcher starts other apps.
 */
fun Context.startFirstAvailable(
    vararg intents: Intent,
    newTask: Boolean = false,
): Boolean {
    for (intent in intents) {
        try {
            startActivity(if (newTask) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) else intent)
            return true
        } catch (_: ActivityNotFoundException) {
            // Nothing can open it: try the next one.
        } catch (_: SecurityException) {
            // The app guards this page with a permission: try the next one.
        }
    }
    return false
}

/**
 * Launches the first of [intents] that works, for a result; true if one did. Skips the same as [startFirstAvailable]:
 * one place for both lists, so they don't drift apart again (#181, #242).
 */
fun ActivityResultLauncher<Intent>.launchFirst(intents: List<Intent>): Boolean {
    for (intent in intents) {
        try {
            launch(intent)
            return true
        } catch (_: ActivityNotFoundException) {
            // This phone hasn't got that screen: try the next one.
        } catch (_: SecurityException) {
            // Guarded by a permission: try the next one.
        }
    }
    return false
}

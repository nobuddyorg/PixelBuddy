package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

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

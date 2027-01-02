package io.github.nobuddyorg.pixelbuddy.feature.home

import android.annotation.SuppressLint
import android.content.Context

/**
 * Pulls down the notification shade like the system launcher does. There is no public API for it: this calls the
 * non-public `StatusBarManager.expandNotificationsPanel()` (needs `EXPAND_STATUS_BAR`). Returns false where that
 * isn't possible, so home can fall back to search.
 */
internal fun Context.expandNotificationShade(): Boolean = expandNotificationShade(statusBar())

/** Pulls down the quick settings (#382) the same way, with `expandSettingsPanel()`; where that fails, the shade. */
internal fun Context.expandQuickSettings(): Boolean = expandQuickSettings(statusBar())

// "statusbar" is the hidden Context.STATUS_BAR_SERVICE constant.
@SuppressLint("WrongConstant")
private fun Context.statusBar(): Any? = getSystemService("statusbar")

internal fun expandNotificationShade(service: Any?): Boolean = expand(service, "expandNotificationsPanel")

internal fun expandQuickSettings(service: Any?): Boolean =
    expand(service, "expandSettingsPanel") || expandNotificationShade(service)

private fun expand(
    service: Any?,
    method: String,
): Boolean {
    if (service == null) return false
    return try {
        service.javaClass.getMethod(method).invoke(service)
        true
    } catch (_: ReflectiveOperationException) {
        // Missing, blocked by the hidden-API policy, or failed inside.
        false
    } catch (_: SecurityException) {
        false
    }
}

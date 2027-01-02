package io.github.nobuddyorg.pixelbuddy.core.data.lock

import android.content.Intent
import kotlinx.coroutines.flow.StateFlow

/**
 * Locks the screen (#16). Android only lets an accessibility service do that without Device Admin (which would
 * turn off biometric unlock), so locking works while the user has turned PixelBuddy's lock service on. The same goes for
 * the power menu, screenshots and the recent apps (#382).
 */
interface ScreenLock {
    /** Whether the lock service is on, so the actions here work. */
    val available: StateFlow<Boolean>

    /** Locks the screen; false if the service is off or the system refused. */
    fun lock(): Boolean

    /** Opens Android's power menu (#382); false like [lock]. */
    fun openPowerMenu(): Boolean

    /** Has Android take a screenshot (#382), which it keeps like one from the buttons; false like [lock]. */
    fun takeScreenshot(): Boolean

    /** Shows Android's recent apps (#382); false like [lock]. */
    fun openRecents(): Boolean

    /** Opens the system screen where the service is turned on. */
    fun settingsIntent(): Intent
}

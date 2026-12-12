package io.github.nobuddyorg.pixelbuddy

import android.app.Instrumentation
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** How long the emulator tests wait for something to show. */
internal const val TIMEOUT_MS = 10_000L

/**
 * Clicks what [selector] finds once it shows, within [TIMEOUT_MS]; false if it never does. A list that is still
 * changing, like the search narrowing as it is typed, may draw that row anew between finding and clicking it: then it is
 * found again, a few times at most.
 */
internal fun UiDevice.clickWhenShown(selector: BySelector): Boolean = whenShown(selector) { it.click() }

/** Long-presses what [selector] finds once it shows, as [clickWhenShown] clicks it. */
internal fun UiDevice.longClickWhenShown(selector: BySelector): Boolean = whenShown(selector) { it.longClick() }

private fun UiDevice.whenShown(
    selector: BySelector,
    press: (UiObject2) -> Unit,
): Boolean {
    repeat(STALE_TRIES) {
        val found = wait(Until.findObject(selector), TIMEOUT_MS) ?: return false
        try {
            press(found)
            return true
        } catch (_: StaleObjectException) {
            // Drawn anew: find it again.
        }
    }
    return false
}

private const val STALE_TRIES = 3

/** Makes PixelBuddy ([pkg]) the home app and shows home, past the setup of a fresh install. */
internal fun UiDevice.becomeHome(pkg: String) {
    // The role on Android 10+; the shell may grant it, as a person would in the system dialog.
    executeShellCommand("cmd role add-role-holder --user 0 android.app.role.HOME $pkg")
    pressHome()
    assertTrue(wait(Until.hasObject(By.pkg(pkg).depth(0)), TIMEOUT_MS), "PixelBuddy isn't home")
    // A fresh install starts with the setup; skipping it shows home.
    wait(Until.findObject(By.textContains("Skip setup")), SHORT_MS)?.click()
    assertNotNull(wait(Until.findObject(By.textContains("SEARCH")), TIMEOUT_MS), "home didn't show")
}

/**
 * One touch event of a finger that went down at [downTime], at [x], [y] on the screen, injected as the touchscreen's
 * own: it goes through Android's input pipeline to whatever window is there, like a finger's, unlike Compose's test
 * input. Waits until it is dispatched.
 */
internal fun Instrumentation.touch(
    downTime: Long,
    action: Int,
    x: Float,
    y: Float,
) {
    val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
    event.source = InputDevice.SOURCE_TOUCHSCREEN
    uiAutomation.injectInputEvent(event, true)
    event.recycle()
}

private const val SHORT_MS = 3_000L

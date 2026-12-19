package io.github.nobuddyorg.pixelbuddy.baselineprofile

import android.content.ComponentName
import android.content.Intent
import android.graphics.Point
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/** The release app the benchmarks run against (no `.debug` suffix). */
internal const val PACKAGE = "io.github.nobuddyorg.pixelbuddy"

private const val TIMEOUT_MS = 10_000L

/**
 * The benchmark build's switch to 300 synthetic apps instead of the installed ones (#261), as :app's BenchmarkApp
 * names it. Release builds ignore it: they don't contain the synthetic apps.
 */
private const val EXTRA_SYNTHETIC_APPS = "$PACKAGE.benchmark.SYNTHETIC_APPS"

/**
 * Home as Android starts it for the Home button: the HOME intent, explicit to PixelBuddy. Its row in the app list would
 * open the settings or home depending on which app is the home app. With [manyApps], home lists 300 synthetic apps
 * (#261); without, the installed ones, also if an earlier test left home open with the synthetic apps.
 */
internal fun homeIntent(manyApps: Boolean = false): Intent =
    Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_HOME)
        .setComponent(ComponentName(PACKAGE, "$PACKAGE.MainActivity"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .putExtra(EXTRA_SYNTHETIC_APPS, manyApps)

/**
 * Starts home and waits until it is drawn, with 300 synthetic apps if [manyApps] (#261); skips the first-start setup,
 * so home itself is measured.
 */
internal fun MacrobenchmarkScope.startHome(manyApps: Boolean = false) {
    startActivityAndWait(homeIntent(manyApps))
    skipSetup()
}

/**
 * Starts home cold, for a startup benchmark, and waits until it shows its apps: home's bottom bar comes with them. Home
 * reports itself fully drawn then, and the trace must hold that frame for the time to full display; the start would
 * otherwise be over at its first frame, which is only the theme's background.
 */
internal fun MacrobenchmarkScope.startHomeCold() {
    startActivityAndWait(homeIntent())
    device.wait(Until.hasObject(By.textContains("SEARCH")), TIMEOUT_MS)
}

/** The first-start setup shows on a fresh install; skipping it is stored, so it shows only once. */
internal fun MacrobenchmarkScope.skipSetup() {
    device.wait(Until.findObject(By.textContains("Skip setup")), 2_000L)?.click()
    device.wait(Until.hasObject(By.textContains("SEARCH")), TIMEOUT_MS)
}

/**
 * Opens the search and waits for its field. Nothing typed, it shows the most used apps, none on a fresh install: the
 * list of every app is [openAllApps].
 */
internal fun MacrobenchmarkScope.openSearch() {
    device.findObject(By.textContains("SEARCH")).click()
    device.wait(Until.hasObject(By.focused(true)), TIMEOUT_MS)
}

/** Opens the list of every app with a tap on the rail's middle, at the letter there, and waits for it. */
internal fun MacrobenchmarkScope.openAllApps() {
    device.findObject(By.desc("Alphabet")).click()
    device.wait(Until.hasObject(By.textContains("BACK")), TIMEOUT_MS)
}

/** What people do on home: the search, the rail and the list of all apps it opens. */
internal fun MacrobenchmarkScope.useHome() {
    device.findObject(By.textContains("SEARCH"))?.click()
    // A letter typed: the search ranks every app.
    device.wait(Until.findObject(By.focused(true)), TIMEOUT_MS)?.text = "s"
    device.waitForIdle()
    device.findObject(By.scrollable(true))?.fling(Direction.DOWN)
    // The keyboard, then the search; on home Back does nothing.
    device.pressBack()
    device.pressBack()
    device.findObject(By.desc("Alphabet"))?.let { rail ->
        rail.drag(rail.visibleCenter)
    }
    // Lifted, the rail leaves the list of all apps open at its letter.
    device.waitForIdle()
    device.findObject(By.scrollable(true))?.fling(Direction.DOWN)
    device.pressBack()
}

private const val ANIMATOR_SCALE = "animator_duration_scale"

/**
 * Turns Android's animations on, which CI's emulators run without: the moving sky and the worlds stand still without
 * them. Returns the scale before, for [restoreAnimations].
 */
internal fun UiDevice.animationsOn(): String =
    executeShellCommand("settings get global $ANIMATOR_SCALE").trim().also {
        executeShellCommand("settings put global $ANIMATOR_SCALE 1")
    }

/** Puts the animation scale back to [previous], from [animationsOn]. */
internal fun UiDevice.restoreAnimations(previous: String) {
    executeShellCommand("settings put global $ANIMATOR_SCALE ${previous.takeIf { it.toFloatOrNull() != null } ?: "1"}")
}

/** Swipe steps of about 5 ms each, standing still: a long press. */
private const val LONG_PRESS_STEPS = 200

/** Long enough for a settings page to open. */
private const val PAGE_MS = 2_000L

/**
 * Changes a setting from home like a person would: a long press on empty space opens the settings, then their [page]
 * and the option that [option] finds, scrolled to if need be, and [confirm] on what that opens, if given; back to home
 * afterwards.
 */
private fun UiDevice.chooseSetting(
    page: String,
    option: BySelector,
    confirm: BySelector? = null,
) {
    val x = displayWidth * 3 / 5
    val y = displayHeight * 4 / 5
    swipe(x, y, x, y, LONG_PRESS_STEPS)
    checkNotNull(wait(Until.findObject(By.text(page)), TIMEOUT_MS)) { "the settings didn't open" }.click()
    // The page opens with a short animation; then the option is on screen or further down.
    val choice = wait(Until.findObject(option), PAGE_MS) ?: scrollDownTo(option)
    checkNotNull(choice) { "no $option on the settings page $page" }.click()
    if (confirm != null) {
        val confirmation = checkNotNull(wait(Until.findObject(confirm), TIMEOUT_MS)) { "no $confirm after $option" }
        // Already chosen: nothing to confirm, and Back closes what it opened.
        if (confirmation.isEnabled) confirmation.click() else pressBack()
    }
    waitForIdle()
    // Back to the settings' first page, and home.
    pressBack()
    pressBack()
    wait(Until.hasObject(By.textContains("SEARCH")), TIMEOUT_MS)
}

/**
 * Scrolls the page down by swipes, like a finger, until [option] shows; null if it doesn't within [MAX_SCROLLS]. Not by
 * a scrollable object: the first one may be a row of swatches, and a page that sends no scroll events looks to
 * UiAutomator's scrolling as if it were at its end.
 */
private fun UiDevice.scrollDownTo(option: BySelector): UiObject2? {
    val x = displayWidth / 2
    repeat(MAX_SCROLLS) {
        // Held still at the end before letting go, so the page stops there instead of flinging past the option.
        val end = Point(x, displayHeight / 4)
        swipe(arrayOf(Point(x, displayHeight * 3 / 4), end, end), SCROLL_STEPS)
        waitForIdle()
        wait(Until.findObject(option), SCROLL_SETTLE_MS)?.let { return it }
    }
    return null
}

/** Swipes of half a screen each, in steps of about 5 ms: as many as the longest settings page needs. */
private const val MAX_SCROLLS = 12
private const val SCROLL_STEPS = 40
private const val SCROLL_SETTLE_MS = 500L

/** Sets the moving sky to [mode]; it lives with the pixel world (#101). */
internal fun UiDevice.chooseMovingSky(mode: String) = chooseSetting("Pixel world", By.text(mode))

/**
 * Puts the world [name] over the sky (#303), or none with "None": its card on the sky's page. A world's card opens its
 * full preview, whose Choose picks it and closes the preview; None is picked at once (#337).
 */
internal fun UiDevice.chooseWorld(name: String) =
    chooseSetting("Sky & wallpaper", By.desc(name), CHOOSE.takeIf { name != "None" })

/**
 * The preview's Choose, or its Chosen when the world already is: by description, as the text has the pointer before
 * it ("► Choose").
 */
private val CHOOSE = By.desc(Pattern.compile("Choose|Chosen"))

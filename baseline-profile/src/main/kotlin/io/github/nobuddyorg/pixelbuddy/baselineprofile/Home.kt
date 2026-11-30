package io.github.nobuddyorg.pixelbuddy.baselineprofile

import android.content.ComponentName
import android.content.Intent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until

/** The release app the benchmarks run against (no `.debug` suffix). */
internal const val PACKAGE = "io.github.nobuddyorg.pixelbuddy"

private const val TIMEOUT_MS = 10_000L

/**
 * Home as Android starts it for the Home button: the HOME intent, explicit to PixelBuddy. Its row in the app list would
 * open the settings or home depending on which app is the home app.
 */
internal fun homeIntent(): Intent =
    Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_HOME)
        .setComponent(ComponentName(PACKAGE, "$PACKAGE.MainActivity"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Starts home and waits until it is drawn; skips the first-start setup, so home itself is measured. */
internal fun MacrobenchmarkScope.startHome() {
    startActivityAndWait(homeIntent())
    skipSetup()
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

package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.test.junit4.ComposeTestRule
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppSource
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import io.github.nobuddyorg.pixelbuddy.core.testing.shortcutsOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlin.test.assertTrue

/**
 * Where home's route tests run their stores and repositories (#248): settings, most used apps, the week in skies, the
 * pet's finds, the app list and the weather. Unconfined, so their work happens on the thread that asks for it, which
 * Compose's idle sync covers, instead of on IO or Default threads the tests would have to poll for. A store's file is
 * still written and read back as in the app.
 */
internal val TestIo: CoroutineDispatcher = Dispatchers.Unconfined

/**
 * A [FakeAppSource] with [apps], Maps and Signal unless a test needs others; Signal has one shortcut, "New message"
 * (#17), so a test can start a shortcut as well as an app.
 */
internal fun signalShortcutSource(
    apps: List<LauncherApp> = listOf(launcherApp("Maps"), launcherApp("Signal")),
): FakeAppSource = FakeAppSource(apps).apply { shortcuts = shortcutsOf("Signal", "new" to "New message") }

/**
 * Checks [condition] once Compose is idle (#248), instead of polling for it with `waitUntil`: for what home shows or
 * stores once the stores and repositories on [TestIo] did their work, which happens on the threads Compose's idle sync
 * waits for. What is timed (a delay, an animation) or runs on a thread the test doesn't control still needs waiting.
 */
internal fun ComposeTestRule.assertWhenIdle(condition: () -> Boolean) {
    waitForIdle()
    assertTrue(condition(), "Not so once idle")
}

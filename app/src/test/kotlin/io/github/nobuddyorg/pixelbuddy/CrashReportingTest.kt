package io.github.nobuddyorg.pixelbuddy

import android.content.ComponentName
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashHandler
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class CrashReportingTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app: PixelBuddyApp = ApplicationProvider.getApplicationContext()

    @Test
    fun `application installs the crash handler`() {
        assertIs<CrashHandler>(Thread.getDefaultUncaughtExceptionHandler())
    }

    @Test
    fun `uncaught crash is written to app-private storage`() {
        // A handler without a previous one, so the test runner doesn't see the simulated crash.
        CrashHandler(app.container.crashReports, app.container.deviceInfo, previous = null)
            .uncaughtException(Thread.currentThread(), IllegalStateException("forced crash"))

        val report =
            app.container.crashReports
                .list()
                .single()
        assertContains(report.summary, "forced crash")
        assertTrue(
            app.filesDir
                .resolve(AppContainer.CRASH_REPORTS_DIR)
                .resolve(report.id)
                .isFile,
        )
    }

    @Test
    fun `a crash while the container is built is written to the crash log`() {
        val original = Thread.getDefaultUncaughtExceptionHandler()
        val handedOn = mutableListOf<Throwable>()
        // Stands in for Android's handler, which would end the process.
        Thread.setDefaultUncaughtExceptionHandler { _, e -> handedOn += e }
        try {
            val crash =
                assertFailsWith<IllegalStateException> {
                    withCrashLog(app) { _, _ -> error("container failed") }
                }
            // What the main thread does with an exception out of Application.onCreate.
            Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), crash)

            assertContains(
                app.container.crashReports
                    .list()
                    .single()
                    .summary,
                "container failed",
            )
            assertEquals(listOf<Throwable>(crash), handedOn)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(original)
        }
    }

    @Test
    fun `a new install shows the setup and skipping it shows home`() {
        compose.waitUntil(
            START_MILLIS,
        ) { compose.onAllNodesWithText("► Skip setup").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("► Skip setup").performClick()

        val home = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Home screen")
        compose.waitUntil(START_MILLIS) { compose.onAllNodes(home).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `long press on home opens the settings`() {
        compose.waitUntil(
            START_MILLIS,
        ) { compose.onAllNodesWithText("► Skip setup").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("► Skip setup").performClick()
        // Home shows once the setup is stored as done.
        val home = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Home screen")
        compose.waitUntil(START_MILLIS) { compose.onAllNodes(home).fetchSemanticsNodes().isNotEmpty() }
        compose.onRoot().performTouchInput { longClick() }

        val started = generateSequence { shadowOf(app).nextStartedActivity }.toList()
        assertTrue(started.any { it.component == ComponentName(app, SettingsActivity::class.java) })
    }

    @Test
    fun `settings activity is private to the app`() {
        val info = app.packageManager.getActivityInfo(ComponentName(app, SettingsActivity::class.java), 0)

        assertTrue(!info.exported)
        assertTrue(Intent(app, SettingsActivity::class.java).resolveActivity(app.packageManager) != null)
    }
}

/**
 * How long the app may take to show its first screen: each test class starts in a fresh JVM, and on a busy CI runner
 * the first Robolectric activity took longer than 5 s now and then.
 */
private const val START_MILLIS = 20_000L

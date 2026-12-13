package io.github.nobuddyorg.pixelbuddy

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.crash.DeviceInfo
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLoader
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppSource
import io.github.nobuddyorg.pixelbuddy.core.testing.flowApps
import io.github.nobuddyorg.pixelbuddy.core.testing.releasedApps
import io.github.nobuddyorg.pixelbuddy.core.weather.HttpGet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * PixelBuddy as the flows across screens see it (#295): the app's own wiring ([AppContainer], the activities, the
 * stored settings), on a phone with 30 numbered apps and every app the settings file of v1.15.0 names, and a weather
 * service that answers offline. Set as the application with `@Config(application = FlowApp::class)`.
 */
class FlowApp : PixelBuddyApp() {
    /** The installed apps; what was started is recorded here. */
    val apps = FakeAppSource((flowApps(30) + releasedApps()).distinctBy { it.key })

    override fun createContainer(
        reports: CrashReportStore,
        device: DeviceInfo,
    ): AppContainer =
        AppContainer(
            this,
            reports,
            device,
            appSource = apps,
            iconLoader = { PlainIcons },
            // Offline: Berlin for every place searched, cloudy at 4 °C wherever asked; never the network.
            weatherHttp =
                HttpGet { url ->
                    if (url.host.startsWith("geocoding")) {
                        """{"results":[{"name":"Berlin","admin1":"Land Berlin","country":"Deutschland",""" +
                            """"latitude":52.52,"longitude":13.41}]}"""
                    } else {
                        """{"current":{"temperature_2m":4.4,"weather_code":3,"is_day":1}}"""
                    }
                },
        )

    /**
     * Robolectric ends each test here, while Android still runs: the app's background work stops first and is waited
     * for, so none of it runs on into the next test, where Android is torn down. An icon still loading from a style's
     * prewarm would fail there and fail that test instead.
     */
    override fun onTerminate() {
        val work = container.appScope.coroutineContext.job
        work.cancel()
        // Called on the main thread: it keeps running what the work waits for there while waiting.
        val until = System.currentTimeMillis() + TERMINATE_MILLIS
        while (!work.isCompleted && System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(TERMINATE_POLL_MILLIS)
        }
        super.onTerminate()
    }

    private companion object {
        const val TERMINATE_MILLIS = 10_000L
        const val TERMINATE_POLL_MILLIS = 5L
    }
}

/** Plain synthetic icons: the flows look at what home shows, not at the icons (no brand icons in tests). */
private object PlainIcons : IconLoader {
    override fun load(
        app: LauncherApp,
        densityDpi: Int,
    ): Drawable = AdaptiveIconDrawable(ColorDrawable(Color.DKGRAY), InsetDrawable(ColorDrawable(Color.WHITE), 0.38f))

    override fun version(app: LauncherApp) = 1L
}

/**
 * A user going through the app (#295): home ([MainActivity]) and the settings ([SettingsActivity]) as Android starts
 * and stops them, one in front at a time, with the settings stored as the app stores them. What the screens show is
 * waited for, as the settings are written on the app's own threads.
 */
internal class AppFlow(
    private val compose: ComposeTestRule,
) {
    val app: FlowApp = ApplicationProvider.getApplicationContext()

    val container: AppContainer get() = app.container

    /** The stored settings now. */
    val stored: Settings get() = runBlocking { container.settings.settings.first() }

    /** Changes the stored settings, as an earlier session left them. */
    fun store(change: (Settings) -> Settings) {
        await("the settings stored") { container.settings.update(change) }
    }

    /** The settings change the screens made last, stored. */
    private fun awaitSettingsUpdate() = await("the settings change stored") { container.lastSettingsUpdate?.join() }

    /**
     * Runs [block] off the main thread and waits for it with the main thread going on: a settings change waits for
     * the ones before it, and DataStore runs a change of home's on the main thread, where it was made.
     */
    private fun await(
        what: String,
        block: suspend () -> Unit,
    ) {
        val done = CoroutineScope(Dispatchers.IO).async { block() }
        waitFor(what) { done.isCompleted }
        runBlocking { done.await() }
    }

    /** The settings file [text], read by a settings store as the app reads its file, with the setup done. */
    fun storeFile(text: String) {
        val file = File.createTempFile("released", ".json", app.cacheDir).apply { writeText(text) }
        val job = Job()
        val read = runBlocking { SettingsRepository.create(file, Dispatchers.IO + job).settings.first() }
        job.cancel()
        store { read.copy(setup = SetupStep.Done) }
    }

    private var home: ActivityController<MainActivity>? = null
    private var settings: ActivityController<SettingsActivity>? = null

    /** Home as the Home button shows it, once it is on screen; the setup instead, while it isn't done. */
    fun openHome() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val setupDone = stored.setup == SetupStep.Done
        home = Robolectric.buildActivity(MainActivity::class.java, intent).setup()
        if (setupDone) waitFor("home") { paneShows("Home screen") } else compose.waitForIdle()
    }

    /** Answers what home started for a result last, such as Android's question for the home app, with [resultCode]. */
    fun answerHome(resultCode: Int) {
        val screen = shadowOf(checkNotNull(home) { "home isn't open" }.get())
        val request = checkNotNull(screen.nextStartedActivityForResult) { "home asked nothing" }
        compose.runOnUiThread { screen.receiveResult(request.intent, resultCode, null) }
        compose.waitForIdle()
    }

    /** The activity home started last, e.g. the settings from a long press; null for none. */
    fun startedFromHome(): Intent? = home?.let { shadowOf(it.get()).nextStartedActivity }

    /**
     * The settings in front of home, opened with [intent]: what home started, or as from PixelBuddy's row in the
     * phone's app list.
     */
    fun openSettings(intent: Intent = Intent(app, SettingsActivity::class.java)) {
        assertEquals(SettingsActivity::class.java.name, intent.component?.className)
        home?.pause()?.stop()
        settings = Robolectric.buildActivity(SettingsActivity::class.java, intent).setup()
        compose.waitForIdle()
    }

    /** Back in the settings until they close, then home again, as it comes back to the front. */
    fun closeSettings() {
        val screen = checkNotNull(settings) { "the settings aren't open" }
        // What was typed last reaches the screen first, as it does between a key and Back.
        compose.waitForIdle()
        repeat(MAX_PAGES) {
            if (screen.get().isFinishing) return@repeat
            compose.runOnUiThread { screen.get().onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
        }
        if (!screen.get().isFinishing) fail("Back didn't close the settings")
        screen.pause().stop().destroy()
        settings = null
        awaitSettingsUpdate()
        home?.restart()?.resume()
        compose.waitForIdle()
    }

    /** Answers the file picker the settings opened last with [file], as if the user picked it there. */
    fun pick(file: File) {
        val screen = shadowOf(checkNotNull(settings) { "the settings aren't open" }.get())
        val request = checkNotNull(screen.nextStartedActivityForResult) { "no file picker opened" }
        compose.runOnUiThread {
            screen.receiveResult(request.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        }
        compose.waitForIdle()
    }

    /** A row, toggle or button of the settings with [text], scrolled to and tapped; what it changed is stored. */
    fun tap(text: String) {
        val node = compose.onNodeWithText(text)
        // Buttons fixed under a page, like Apply, are in nothing that scrolls.
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
        awaitSettingsUpdate()
    }

    /** Waits until [condition], at most 5 s; else fails, naming [what] was waited for. */
    fun waitFor(
        what: String,
        condition: () -> Boolean,
    ) {
        try {
            compose.waitUntil(TIMEOUT_MILLIS, condition)
        } catch (_: ComposeTimeoutException) {
            fail("Waited in vain for $what")
        }
    }

    /** Something on screen is described as [description]. */
    fun shows(
        description: String,
        substring: Boolean = false,
    ) = compose.onAllNodes(hasContentDescription(description, substring)).fetchSemanticsNodes().isNotEmpty()

    /** Some text on screen is [text]. */
    fun showsText(
        text: String,
        substring: Boolean = false,
    ) = compose.onAllNodes(hasText(text, substring)).fetchSemanticsNodes().isNotEmpty()

    /** A pane titled [title] shows: home's "Home screen", a list over it. */
    fun paneShows(title: String) =
        compose
            .onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title))
            .fetchSemanticsNodes()
            .isNotEmpty()

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L

        /** More pages deep than any in the settings. */
        const val MAX_PAGES = 6
    }
}

package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LaunchCounts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.MostUsedApps
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.time.Instant
import kotlin.test.assertEquals

/**
 * The most used apps in the search, on the route: counted at the end of home's launch gate, never hidden apps or apps a
 * focus hides, forgotten once uninstalled, and on by default.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class MostUsedTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val storeJob = Job()

    @After
    fun closeStores() = storeJob.cancel()

    private val maps = launcherApp("Maps")
    private val signal = launcherApp("Signal")
    private val spotify = launcherApp("Spotify")
    private val secret = launcherApp("Secret")
    private val gone = launcherApp("Gone")

    // Monday 30 November 2026, 10:00 in UTC.
    private val clock = MutableClock(Instant.parse("2026-11-30T10:00:00Z"))

    private val source = RecordingSource(listOf(maps, signal, spotify, secret, gone))

    private val mostUsed by lazy {
        MostUsedApps.create(File(folder.root, MostUsedApps.FILE_NAME), TestIo + storeJob)
    }

    private val notifications = FakeNotifications()

    private fun showRoute(change: (Settings) -> Settings = { it }): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        runBlocking { settings.update { change(it.copy(favorites = listOf(maps.key, signal.key))) } }
        val repository = AppRepository(source, settings, appData = listOf(mostUsed), dispatcher = TestIo)
        compose.setContent {
            HomeRoute(
                repository,
                settings,
                icons,
                onOpenSettings = {},
                appearance = Appearance(clockFormat = ClockFormat.TwentyFourHour),
                appNotifications = notifications,
                clock = clock,
                mostUsed = mostUsed,
            )
        }
        compose.waitUntil { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        return settings
    }

    /** [apps] opened in that order before home shows; the first one most. */
    private fun counted(vararg apps: LauncherApp) =
        runBlocking {
            apps.forEachIndexed {
                i,
                app,
                ->
                repeat(apps.size - i) { mostUsed.record(app.key, clock.instant) }
            }
        }

    private fun counts(): LaunchCounts = runBlocking { mostUsed.counts.first() }

    private fun countsOf(): Map<String, Int> =
        counts().apps.associate { launches -> labelOf(launches.app) to launches.score.toInt() }

    private fun labelOf(key: AppKey) = source.apps.single { it.key == key }.label

    private fun openSearch() = compose.onNodeWithText("▲ SEARCH").performClick()

    /** The apps in the search's rows, in order; home under it is hidden from TalkBack while it shows. */
    private fun searchRows(): List<String> {
        val labels = source.apps.map { it.label }.toSet()
        return compose
            .onAllNodesWithContentDescription("", substring = true)
            .fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.single() }
            .map { it.substringBefore(",") }
            .filter { it in labels }
    }

    @Test
    fun `on by default, the empty search shows the apps opened from home, most used first`() {
        assertEquals(true, Gestures().searchMostUsed)
        showRoute()

        openSearch()
        compose.onNodeWithText("Apps you open often show up here.").assertIsDisplayed()
        Espresso.pressBack()
        compose.onNodeWithContentDescription("Signal").performClick()
        compose.onNodeWithContentDescription("Signal").performClick()
        compose.onNodeWithContentDescription("Maps").performClick()
        compose.waitUntil { countsOf() == mapOf("Signal" to 2, "Maps" to 1) }
        // From the search too, typed.
        openSearch()
        compose.onNode(hasSetTextAction()).performTextInput("spot")
        compose.onNodeWithContentDescription("Spotify").performClick()
        compose.waitUntil { countsOf()["Spotify"] == 1 }

        openSearch()
        compose.waitUntil { searchRows() == listOf("Signal", "Maps", "Spotify") }
        compose.onNodeWithText("MOST USED").assertIsDisplayed()
        assertEquals(listOf("Signal", "Signal", "Maps", "Spotify"), source.started)
    }

    @Test
    fun `an app kept shut by a focus or called off at its pause doesn't count, one that opens after it does`() {
        showRoute {
            it
                .withLaunchPause(maps.key, on = true)
                .copy(
                    focus =
                        FocusMode.start(
                            FocusSettings(apps = setOf(signal.key), behavior = FocusBehavior.GreyOut),
                            clock.instant,
                            60,
                        ),
                )
        }

        compose.onNodeWithContentDescription("Signal, paused for focus").performClick()
        compose.waitUntil { ShadowToast.getTextOfLatestToast() == "Signal is paused until 11:00" }
        compose.onNodeWithContentDescription("Maps").performClick()
        compose.waitUntil { compose.onAllNodesWithText("◄ Cancel").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("◄ Cancel").performClick()
        compose.waitForIdle()
        assertEquals(emptyList(), source.started)
        assertEquals(LaunchCounts(), counts())

        compose.onNodeWithContentDescription("Maps").performClick()
        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("► Open Maps").performClick()

        compose.waitUntil { countsOf() == mapOf("Maps" to 1) }
        assertEquals(listOf("Maps"), source.started)
    }

    @Test
    fun `a shortcut and the notification in an app's menu count for their app, a failed launch doesn't`() {
        showRoute { it.copy(notifications = NotificationSettings(dots = true)) }

        compose.onNodeWithContentDescription("Signal, 1 notification").performTouchInput { longClick() }
        compose.waitUntil { compose.onAllNodesWithText("New message").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("New message").performClick()
        compose.waitUntil { countsOf() == mapOf("Signal" to 1) }

        compose.onNodeWithContentDescription("Signal, 1 notification").performTouchInput { longClick() }
        compose.waitUntil { compose.onAllNodesWithText("Ada").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Ada").performClick()
        compose.waitUntil { countsOf() == mapOf("Signal" to 2) }
        assertEquals(listOf("signal/ada"), notifications.opened)

        source.failing = true
        compose.onNodeWithContentDescription("Maps").performClick()
        compose.waitUntil { ShadowToast.getTextOfLatestToast() == "Couldn't open Maps" }
        compose.waitForIdle()
        assertEquals(mapOf("Signal" to 2), countsOf())
    }

    @Test
    fun `hidden apps never show among them, nor apps a focus hides while it runs`() {
        counted(secret, signal, maps)
        showRoute {
            it.withHidden(secret.key).copy(
                focus =
                    FocusMode.start(
                        FocusSettings(apps = setOf(signal.key), behavior = FocusBehavior.Hide),
                        clock.instant,
                        60,
                    ),
            )
        }

        openSearch()
        compose.waitUntil { searchRows() == listOf("Maps") }
        // Typed, the hidden app is found as always.
        compose.onNode(hasSetTextAction()).performTextInput("sec")
        compose.waitUntil { searchRows() == listOf("Secret") }
    }

    @Test
    fun `an app a focus only greys out shows among them, paused`() {
        counted(signal, maps)
        showRoute {
            it.copy(
                focus =
                    FocusMode.start(
                        FocusSettings(apps = setOf(signal.key), behavior = FocusBehavior.GreyOut),
                        clock.instant,
                        60,
                    ),
            )
        }

        openSearch()
        compose.waitUntil { searchRows() == listOf("Signal", "Maps") }
        compose.onNodeWithContentDescription("Signal, paused for focus").assertIsDisplayed()
    }

    @Test
    fun `an uninstalled app is gone from them and forgotten`() {
        counted(gone, maps)
        showRoute()
        openSearch()
        compose.waitUntil { searchRows() == listOf("Gone", "Maps") }

        source.uninstall(gone)

        compose.waitUntil { searchRows() == listOf("Maps") }
        compose.waitUntil { counts().apps.map { it.app } == listOf(maps.key) }
    }

    @Test
    fun `turned off, the empty search lists every app again and nothing is counted`() {
        counted(maps)
        val settings = showRoute { it.copy(gestures = Gestures(searchMostUsed = false)) }

        compose.onNodeWithContentDescription("Signal").performClick()
        openSearch()
        compose.waitUntil { searchRows() == listOf("Gone", "Maps", "Secret", "Signal", "Spotify") }
        compose.onNodeWithText("MOST USED").assertDoesNotExist()
        compose.waitForIdle()
        assertEquals(mapOf("Maps" to 1), countsOf())

        // Back on: what was counted shows again (the app deletes it when turned off, see MostUsedApps).
        runBlocking { settings.update { it.copy(gestures = Gestures()) } }
        compose.waitUntil { searchRows() == listOf("Maps") }
    }

    /** Records the apps and shortcuts started; Signal has a shortcut. Apps can be uninstalled. */
    private class RecordingSource(
        var apps: List<LauncherApp>,
    ) : AppSource {
        val started = mutableListOf<String>()
        val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
        private val removed = mutableSetOf<AppKey>()
        var failing = false

        fun uninstall(app: LauncherApp) {
            apps = apps - app
            removed += app.key
            changes.tryEmit(Unit)
        }

        override fun loadApps() = apps

        override fun changes() = changes

        override fun start(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
            options: Bundle?,
        ) {
            if (failing) throw SecurityException("disabled")
            started += apps.single { it.component == component }.label
        }

        override fun showDetails(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
        ) = Unit

        override fun uninstall(
            packageName: String,
            user: UserHandle,
        ) = Unit

        override fun isRemoved(key: AppKey) = key in removed

        override fun shortcuts(app: LauncherApp): AppShortcuts =
            if (app.label == "Signal") {
                AppShortcuts.Available(listOf(AppShortcut(app, "new", "New message")))
            } else {
                AppShortcuts.Available(emptyList())
            }

        override fun startShortcut(
            shortcut: AppShortcut,
            sourceBounds: Rect?,
        ) = Unit
    }

    /** One notification of Signal's, "Ada". */
    private inner class FakeNotifications : AppNotifications {
        val opened = mutableListOf<String>()
        override val connected = MutableStateFlow(true)
        override val active =
            MutableStateFlow(
                listOf(
                    AppNotification(
                        key = "signal/ada",
                        packageName = signal.component.packageName,
                        user = signal.user,
                        title = "Ada",
                        text = "",
                        postedAt = 0,
                        clearable = true,
                    ),
                ),
            )

        override fun open(key: String): Boolean {
            opened += key
            return true
        }

        override fun dismiss(key: String) = Unit

        override fun settingsIntent() = Intent()
    }
}

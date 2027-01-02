package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSlot
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.lock.ScreenLock
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockFormat
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureTarget
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeButton
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppSource
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowCameraCharacteristics
import org.robolectric.shadows.ShadowCameraManager
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a gesture or the floating button does with the phone, a focus and the cartridges (#382). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi", shadows = [PhoneActionsTest.TellingCameras::class])
class PhoneActionsTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    // Monday 30 November 2026, 10:00 in UTC.
    private val clock = MutableClock(Instant.parse("2026-11-30T10:00:00Z"))
    private val maps = launcherApp("Maps")
    private val camera = launcherApp("Camera")
    private val opened = mutableListOf<HomeSettingsPage>()

    /** Home with [action] on a tap on the floating button, tapped once. */
    private fun tapFor(
        action: GestureAction,
        lock: ScreenLock? = null,
        focus: FocusSettings = FocusSettings(),
        cartridges: CartridgeSettings = CartridgeSettings(),
    ): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), TestIo + storeJob)
        val gestures = Gestures(button = HomeButton(enabled = true, tap = GestureTarget(action)))
        runBlocking {
            settings.update {
                it.copy(favorites = listOf(maps.key), gestures = gestures, focus = focus, cartridges = cartridges)
            }
        }
        compose.setContent {
            HomeRoute(
                AppRepository(FakeAppSource(listOf(maps, camera)), settings, dispatcher = TestIo),
                settings,
                FakeIcons.repository(folder.root),
                onOpenSettings = {},
                appearance = Appearance(clockFormat = ClockFormat.TwentyFourHour),
                screenLock = lock,
                onOpenSettingsAt = { opened += it },
                cartridgeSlot = CartridgeSlot(settings, clock = clock),
                clock = clock,
            )
        }
        compose.assertWhenIdle {
            compose.onAllNodes(hasTag(FLOATING_BUTTON_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
        tap()
        return settings
    }

    private fun hasTag(tag: String) = SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag)

    private fun tap() {
        compose.onNodeWithTag(FLOATING_BUTTON_TAG).performTouchInput { click() }
        compose.waitForIdle()
    }

    private fun mediaKeys() =
        shadowOf(
            app.getSystemService(AudioManager::class.java),
        ).dispatchedMediaKeyEvents.map { it.action to it.keyCode }

    private fun shown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    /** An app that opens [action]. */
    private fun install(
        component: ComponentName,
        action: String,
    ) = shadowOf(app.packageManager).run {
        addActivityIfNotPresent(component)
        addIntentFilterForActivity(component, IntentFilter(action).apply { addCategory(Intent.CATEGORY_DEFAULT) })
    }

    // The phone

    @Test
    fun `play or pause and the next track press the media buttons`() {
        tapFor(GestureAction.PlayPause)
        app.pressMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)

        val (play, next) = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to KeyEvent.KEYCODE_MEDIA_NEXT
        val (down, up) = KeyEvent.ACTION_DOWN to KeyEvent.ACTION_UP
        assertEquals(listOf(down to play, up to play, down to next, up to next), mediaKeys())
    }

    @Test
    fun `showing the volume leaves it as it is`() {
        val audio = app.getSystemService(AudioManager::class.java)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, 3, 0)

        tapFor(GestureAction.Volume)

        assertEquals(3, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    @Test
    fun `the internet panel opens over home`() {
        tapFor(GestureAction.Internet)

        assertEquals(Settings.Panel.ACTION_INTERNET_CONNECTIVITY, shadowOf(app).nextStartedActivity.action)
    }

    @Test
    fun `the flashlight goes on and off, also once it was switched elsewhere`() {
        val cameras = lights("0" to false, "1" to true)
        tapFor(GestureAction.Flashlight)
        assertTrue(cameras.getTorchMode("1"))

        tap()
        assertFalse(cameras.getTorchMode("1"))

        app.getSystemService(CameraManager::class.java).setTorchMode("1", true)
        tap()
        assertFalse(cameras.getTorchMode("1"))
        assertEquals(0, ShadowToast.shownToastCount())
    }

    @Test
    fun `a flashlight the camera holds, or none, is said`() {
        val cameras = lights("0" to true)
        cameras.busy = true
        tapFor(GestureAction.Flashlight)
        assertEquals("No flashlight right now", ShadowToast.getTextOfLatestToast())

        cameras.removeCamera("0")
        ShadowToast.reset()
        tap()
        assertEquals("No flashlight right now", ShadowToast.getTextOfLatestToast())
    }

    /** The phone's cameras by id, each with a light or without. */
    private fun lights(vararg cameras: Pair<String, Boolean>): TellingCameras {
        val manager = Shadow.extract<TellingCameras>(app.getSystemService(CameraManager::class.java))
        cameras.forEach { (id, light) ->
            val characteristics = ShadowCameraCharacteristics.newCameraCharacteristics()
            shadowOf(characteristics).set(CameraCharacteristics.FLASH_INFO_AVAILABLE, light)
            manager.addCamera(id, characteristics)
            if (light) app.getSystemService(CameraManager::class.java).setTorchMode(id, false)
        }
        return manager
    }

    /** As Android does, and Robolectric's cameras don't: a new callback hears at once how each light is. */
    @Implements(CameraManager::class)
    class TellingCameras : ShadowCameraManager() {
        var busy = false

        @Implementation
        override fun registerTorchCallback(
            callback: CameraManager.TorchCallback,
            handler: Handler?,
        ) {
            super.registerTorchCallback(callback, handler)
            val lit =
                cameraIdList.filter {
                    getCameraCharacteristics(it)[CameraCharacteristics.FLASH_INFO_AVAILABLE] ==
                        true
                }
            Handler(Looper.getMainLooper()).post {
                lit.forEach {
                    if (busy) callback.onTorchModeUnavailable(it) else callback.onTorchModeChanged(it, getTorchMode(it))
                }
            }
        }
    }

    // The lock service

    /** A lock service that is on or not and counts the recent apps it showed. */
    private class Recents(
        on: Boolean,
    ) : ScreenLock {
        var shown = 0
        override val available = MutableStateFlow(on)

        override fun lock() = false

        override fun openPowerMenu() = false

        override fun takeScreenshot() = false

        override fun openRecents(): Boolean {
            if (available.value) shown++
            return available.value
        }

        override fun settingsIntent() = Intent("test.LOCK_SETTINGS")
    }

    @Test
    fun `the recent apps show through the lock service, off it says what to turn on`() {
        val service = Recents(on = true)
        tapFor(GestureAction.Recents, lock = service)
        assertEquals(1, service.shown)
        assertEquals(0, ShadowToast.shownToastCount())

        service.available.value = false
        tap()
        assertEquals(1, service.shown)
        assertTrue(
            ShadowToast.getTextOfLatestToast().startsWith("To show the recent apps, turn on PixelBuddy's lock service"),
        )
    }

    // Apps

    @Test
    fun `the camera, the alarms, the timers and the assistant open at their page`() {
        install(camera.component, MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        tapFor(GestureAction.Camera)
        assertEquals(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA, shadowOf(app).nextStartedActivity.action)

        assertEquals(AlarmClock.ACTION_SHOW_ALARMS, app.appIntents(GestureAction.Alarms).first().action)
        assertEquals(AlarmClock.ACTION_SHOW_TIMERS, app.appIntents(GestureAction.Timers).first().action)
        val assistant = listOf(Intent.ACTION_VOICE_COMMAND, Intent.ACTION_ASSIST)
        assertEquals(assistant, app.appIntents(GestureAction.Assistant).map { it.action })
        assertEquals(emptyList(), app.appIntents(GestureAction.Lock))
    }

    @Test
    fun `a clock app without a page for timers opens itself`() {
        val clockApp = ComponentName("com.example.clock", "com.example.clock.Main")
        install(clockApp, AlarmClock.ACTION_SHOW_ALARMS)
        val launcher = IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        shadowOf(app.packageManager).addIntentFilterForActivity(clockApp, launcher)

        val (page, itself) = app.appIntents(GestureAction.Timers)

        assertEquals(AlarmClock.ACTION_SHOW_TIMERS, page.action)
        assertEquals(clockApp, itself.component)
    }

    @Test
    fun `without an app for it, it says so`() {
        shadowOf(app).checkActivities(true)

        tapFor(GestureAction.Assistant)

        assertEquals("No app on this phone does that", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `a camera a focus pauses stays shut`() {
        install(camera.component, MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        val focus = FocusSettings(apps = setOf(camera.key), behavior = FocusBehavior.GreyOut)

        tapFor(GestureAction.Camera, focus = FocusMode.start(focus, clock.instant(), 60))

        compose.assertWhenIdle { ShadowToast.getTextOfLatestToast() == "Camera is paused until 11:00" }
        assertNull(shadowOf(app).nextStartedActivity)
    }

    // Focus

    @Test
    fun `a focus starts as long as the last one, and ends early only once asked`() {
        val settings = tapFor(GestureAction.Focus, focus = FocusSettings(apps = setOf(camera.key), minutes = 25))

        fun running() = runBlocking { FocusMode.at(settings.settings.first().focus, clock.instant(), clock.zone) }
        compose.assertWhenIdle { running() != null }
        assertEquals(Instant.parse("2026-11-30T10:25:00Z"), running()?.end)
        assertFalse(shown("► Keep focusing"))

        tap()
        compose.onNodeWithText("► End focus").assertIsDisplayed()
        compose.onNodeWithText("► Keep focusing").performClick()
        assertFalse(shown("► Keep focusing"))
        assertTrue(running() != null)
    }

    @Test
    fun `without apps to pause, the focus opens its settings`() {
        tapFor(GestureAction.Focus)

        assertEquals(listOf(HomeSettingsPage.Focus), opened)
    }

    // Cartridges

    private val work = Cartridge("00000000000000a1", "Work")
    private val night = Cartridge("00000000000000b2", "Night")

    private fun SettingsRepository.loaded() =
        runBlocking {
            settings
                .first()
                .cartridges.current
                ?.name
        }

    @Test
    fun `the next cartridge goes in, and after the last one the usual setup is back`() {
        val settings =
            tapFor(GestureAction.NextCartridge, cartridges = CartridgeSettings(listOf(work, night), showOnHome = false))

        // Said, as the slot that would show it is off.
        compose.assertWhenIdle { settings.loaded() == "Work" && ShadowToast.getTextOfLatestToast() == "Work is in" }
        tap()
        compose.assertWhenIdle { settings.loaded() == "Night" && ShadowToast.getTextOfLatestToast() == "Night is in" }
        tap()
        compose.assertWhenIdle { settings.loaded() == null && ShadowToast.getTextOfLatestToast() == "Usual setup" }
    }

    @Test
    fun `where the slot shows, the next cartridge needs no words`() {
        val settings = tapFor(GestureAction.NextCartridge, cartridges = CartridgeSettings(listOf(work, night)))

        compose.assertWhenIdle { settings.loaded() == "Work" }
        assertEquals(0, ShadowToast.shownToastCount())
    }

    @Test
    fun `without cartridges, the next one opens their settings`() {
        tapFor(GestureAction.NextCartridge)

        assertEquals(listOf(HomeSettingsPage.Cartridges), opened)
    }
}

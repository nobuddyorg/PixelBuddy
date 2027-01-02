package io.github.nobuddyorg.pixelbuddy

import android.app.KeyguardManager
import android.app.UiAutomation
import android.content.pm.LauncherApps
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeButton
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.util.regex.Pattern
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The video Play Console's accessibility declaration asks for (#75, docs/PLAY.md): from home to PixelBuddy's question
 * about the lock service, a "no", the question again, a "yes", Android's settings, and what it is for: the power menu from
 * the floating button (#382) and the lock gesture. Only
 * runs when asked (`-Pandroid.testInstrumentationRunnerArguments.declarationVideo=true`, see
 * .github/workflows/declaration-video.yml). It leaves accessibility.mp4, the plain screen recording, and
 * accessibility.tsv, what to say and where the finger was at which moment, in [OUTPUT_DIR];
 * scripts/caption-video.py draws the second next to the first.
 */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class DeclarationVideo {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    // Without the flag Android turns every accessibility service off for the test, the lock service too.
    private val automation: UiAutomation by lazy { instrumentation.getUiAutomation(KEEP_SERVICES) }
    private val device: UiDevice by lazy {
        Configurator.getInstance().uiAutomationFlags = KEEP_SERVICES
        UiDevice.getInstance(instrumentation)
    }
    private val context = instrumentation.targetContext
    private val pkg = context.packageName

    private val marks = StringBuilder()
    private var startedAt = 0L

    @Before
    fun prepare() {
        assumeTrue("Declaration video only on request", asked())
        shell("mkdir -p $OUTPUT_DIR")
        shell("wm size 1080x2340")
        shell("wm density $DENSITY")
        shell("settings put global heads_up_notifications_enabled 0")
        // An emulator has no screen lock of its own: it would come back to home, as if nothing had been locked.
        shell("locksettings set-pin $PIN")
    }

    @After
    fun restore() {
        if (!asked()) return
        shell("settings delete secure enabled_accessibility_services")
        shell("settings put global heads_up_notifications_enabled 1")
        shell("locksettings clear --old $PIN")
        shell("wm density reset")
        shell("wm size reset")
    }

    @Test
    fun lockService() {
        start {
            val gestures = it.gestures.copy(button = HomeButton(enabled = true))
            it.copy(gestures = gestures.with(Gesture.ButtonTap, GestureAction.PowerMenu))
        }
        record("accessibility") {
            say("PixelBuddy is a home screen app. This is its home screen.", READ_MS)
            say("The user opens the settings with a long press, then Gestures.")
            openSettings("Gestures")
            say("The user chooses what a double tap does: lock the screen.")
            tap(scrollTo(By.text("Double tap on empty space")))
            tap(scrollTo(By.text("Lock screen")))
            say(
                "Android allows that only through an accessibility service. Right away, PixelBuddy shows this disclosure.",
            )
            readQuestion()
            say("The user declines: nothing opens, the service stays off.")
            tap(By.desc(DECLINE))
            pause(READ_MS)
            say("The page still offers it. Asked again, the same disclosure shows again.")
            tap(scrollTo(By.desc(LOCK_TURN_ON)))
            pause(READ_MS)
            say("The user agrees. Only now Android's accessibility settings open.")
            tap(By.desc("Agree and open settings"))
            pause(READ_MS)
            say("The user turns on PixelBuddy lock there. Android asks for its own confirmation.")
            tap(scrollTo(By.text("PixelBuddy lock")))
            pause(SHORT_MS)
            tap(By.text(Pattern.compile("Use PixelBuddy lock", Pattern.CASE_INSENSITIVE)))
            pause(READ_MS)
            tap(shown(ALLOW))
            pause(SHORT_MS)
            say("Back in PixelBuddy, the lock service is on.")
            backTo(By.textStartsWith("On: "))
            pause(READ_MS)
            say("The feature: the round button on home opens Android's power menu, as the user chose.")
            device.pressHome()
            pause(READ_MS)
            tap(By.desc("Power menu"))
            pause(READ_MS)
            device.pressBack()
            pause(SHORT_MS)
            say("And a double tap on the home screen locks the phone.")
            doubleTapEmptySpace()
            waitFor("the screen to lock") { !device.isScreenOn }
            pause(SHORT_MS)
            device.wakeUp()
            val keyguard = context.getSystemService(KeyguardManager::class.java)
            waitFor("the lock screen") { keyguard.isDeviceLocked }
            pause(SHORT_MS)
            say("The phone is locked. The service gets no accessibility events and can't read the screen.", READ_MS)
        }
    }

    /** PixelBuddy as home with [change] made to its settings, past the setup. */
    private fun start(change: (Settings) -> Settings) {
        runBlocking {
            context.appContainer.settings.update { change(it.copy(setup = SetupStep.Done, favorites = favorites())) }
        }
        device.wakeUp()
        shell("wm dismiss-keyguard")
        keepingFailure("home") { device.becomeHome(pkg) }
        // Home never stands quite still: without this, every look at the screen first waits 10 s for that. Not sooner:
        // a freshly started emulator needs that time to bring PixelBuddy up.
        Configurator.getInstance().waitForIdleTimeout = IDLE_MS
        pause(SHORT_MS)
    }

    /** Runs [step]; what went wrong leaves a picture and the screen's contents as [name]. */
    private fun keepingFailure(
        name: String,
        step: () -> Unit,
    ) {
        try {
            step()
        } catch (failure: Throwable) {
            shell("mkdir -p $OUTPUT_DIR")
            shell("screencap -p $OUTPUT_DIR/$name-failed.png")
            val contents = ByteArrayOutputStream().also { device.dumpWindowHierarchy(it) }
            write("$OUTPUT_DIR/$name-failed.xml", contents.toString())
            throw failure
        }
    }

    /** A few well-known apps of the system image, so home looks like a home screen. */
    private fun favorites(): List<AppKey> {
        val user = Process.myUserHandle()
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(user)
        val launcher = context.getSystemService(LauncherApps::class.java)
        return FAVORITES.mapNotNull { launcher.getActivityList(it, user).firstOrNull()?.componentName }.map {
            AppKey(it.packageName, it.className, serial)
        }
    }

    /** Records the screen while [scene] runs. */
    private fun record(
        name: String,
        scene: () -> Unit,
    ) {
        val recorder = automation.executeShellCommand("screenrecord --bit-rate 12000000 $OUTPUT_DIR/$name.mp4")
        startedAt = SystemClock.uptimeMillis()
        try {
            keepingFailure(name, scene)
            mark("end")
            val length = SystemClock.uptimeMillis() - startedAt
            assertTrue(length < MAX_MS, "$length ms: the recording stops at 3 minutes, and Google Play takes no more")
        } finally {
            // Interrupted, it finishes the file; its output ends once it has.
            shell("pkill -INT screenrecord")
            ParcelFileDescriptor.AutoCloseInputStream(recorder).use { it.readBytes() }
            write("$OUTPUT_DIR/$name.tsv", marks.toString())
        }
    }

    /** From now on the video says [text]; waits [thenWait] for it to be read. */
    private fun say(
        text: String,
        thenWait: Long = SAY_MS,
    ) {
        mark("say", text)
        pause(thenWait)
    }

    private fun mark(vararg what: Any) {
        marks.append(SystemClock.uptimeMillis() - startedAt)
        what.forEach { marks.append('\t').append(it) }
        marks.append('\n')
        Log.i(TAG, what.joinToString(" "))
    }

    private fun shown(selector: BySelector): UiObject2 =
        assertNotNull(device.wait(Until.findObject(selector), TIMEOUT_MS), "$selector didn't show")

    private fun tap(selector: BySelector) = tap(shown(selector))

    private fun tap(target: UiObject2) {
        val at = target.visibleCenter
        mark("tap", at.x, at.y)
        device.click(at.x, at.y)
        pause(SHORT_MS)
    }

    /** Drags up like a reading finger until [selector] shows, clear of the screen's edges. */
    private fun scrollTo(selector: BySelector): UiObject2 {
        repeat(MAX_SCROLLS) {
            val found = device.findObject(selector)
            if (found != null && found.visibleCenter.y in device.displayHeight / 10..device.displayHeight * 19 / 20) {
                return found
            }
            drag(from = device.displayHeight * 7 / 10, to = device.displayHeight * 4 / 10)
        }
        return shown(selector)
    }

    private fun drag(
        from: Int,
        to: Int,
    ) {
        val x = device.displayWidth / 2
        mark("drag", x, from, x, to)
        device.swipe(x, from, x, to, DRAG_STEPS)
        pause(SETTLE_MS)
    }

    /** The whole question, long enough to read; slowly down to its answers if it is longer than the screen. */
    private fun readQuestion() {
        shown(By.textEndsWith("?"))
        pause(QUESTION_MS)
        scrollTo(By.desc(DECLINE))
    }

    private fun openSettings(page: String) {
        val x = device.displayWidth / 2
        val y = device.displayHeight * 4 / 5
        mark("tap", x, y)
        device.swipe(x, y, x, y, LONG_PRESS_STEPS)
        shown(By.text("Settings"))
        pause(SHORT_MS)
        tap(scrollTo(By.text(page)))
        pause(SHORT_MS)
    }

    private fun backTo(selector: BySelector) {
        repeat(MAX_BACKS) {
            if (device.wait(Until.hasObject(selector), SETTLE_MS)) return
            device.pressBack()
        }
        shown(selector)
    }

    /** Two taps as fast as a finger's: UiAutomator's own clicks can be too far apart for one double tap. */
    private fun doubleTapEmptySpace() {
        val x = device.displayWidth / 2
        val y = device.displayHeight * 4 / 5
        repeat(2) {
            mark("tap", x, y)
            val down = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x.toFloat(), y.toFloat(), 0)
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                automation.injectInputEvent(event, true)
                event.recycle()
                SystemClock.sleep(TAP_MS)
            }
        }
    }

    private fun waitFor(
        what: String,
        done: () -> Boolean,
    ) {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
        while (!done()) {
            assertTrue(SystemClock.uptimeMillis() < deadline, "waited in vain for $what")
            SystemClock.sleep(TAP_MS)
        }
    }

    /** Writes [text] where only the shell may: the app can't, and its own files go with it after the run. */
    private fun write(
        path: String,
        text: String,
    ) {
        val (output, input) = automation.executeShellCommandRw("tee $path")
        ParcelFileDescriptor.AutoCloseOutputStream(input).use { it.write(text.toByteArray()) }
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private fun asked() = InstrumentationRegistry.getArguments().getString(ARGUMENT) == "true"

    private fun pause(millis: Long) = SystemClock.sleep(millis)

    private fun shell(command: String): String = device.executeShellCommand(command)

    private companion object {
        const val TAG = "DeclarationVideo"
        const val ARGUMENT = "declarationVideo"
        const val OUTPUT_DIR = "/data/local/tmp/declaration-video"
        const val KEEP_SERVICES = UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        const val DENSITY = 450
        val FAVORITES =
            listOf(
                "com.android.chrome",
                "com.google.android.apps.maps",
                "com.google.android.youtube",
                "com.google.android.dialer",
                "com.google.android.apps.messaging",
            )

        const val LOCK_TURN_ON = "Turn on in accessibility settings"
        const val DECLINE = "No, thanks"
        val ALLOW: BySelector = By.text(Pattern.compile("Allow", Pattern.CASE_INSENSITIVE)).clickable(true)

        const val TAP_MS = 50L
        const val IDLE_MS = 500L
        const val SETTLE_MS = 700L
        const val SHORT_MS = 1_200L
        const val PIN = "1234"
        const val SAY_MS = 2_000L
        const val READ_MS = 3_000L

        /** For the longest question at a calm reading speed. */
        const val QUESTION_MS = 12_000L

        const val MAX_MS = 170_000L

        /** Steps of about 5 ms: a drag of about half a second, and a long press. */
        const val DRAG_STEPS = 100
        const val LONG_PRESS_STEPS = 200
        const val MAX_SCROLLS = 20
        const val MAX_BACKS = 5
    }
}

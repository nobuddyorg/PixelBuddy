package io.github.nobuddyorg.pixelbuddy

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Rect
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.regex.Pattern
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Home's layout on a real Android, with its real status bar, navigation bar and display cutout: the clock, the
 * letters and ▲ Search are inside the part of the screen the system leaves free, and don't overlap. CI runs it at
 * the most common screen sizes (see the emulator matrix in ci.yml); the local tests check many more sizes, but
 * without the system's bars.
 *
 * It also saves a screenshot of home to the test's additional output, which Gradle copies off the device.
 */
@RunWith(AndroidJUnit4::class)
class ScreenLayoutTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val pkg = instrumentation.targetContext.packageName

    @get:Rule
    val leaks = DetectLeaksAfterTestSuccess()

    @Before
    fun becomeHome() = device.becomeHome(pkg)

    @Test
    fun homeFitsTheScreenBetweenTheSystemBars() {
        device.waitForIdle()
        val clock = bounds("the clock", By.desc(Pattern.compile("\\d{1,2}:\\d{2}")))
        val rail = bounds("the letters", By.desc("Alphabet"))
        val search = bounds("▲ Search", By.textContains("SEARCH"))
        val free = freeArea()
        val screen = "${device.displayWidth} × ${device.displayHeight} px"

        listOf("the clock" to clock, "the letters" to rail, "▲ Search" to search).forEach { (what, bounds) ->
            assertTrue(free.contains(bounds), "$what at $bounds is outside the free area $free on $screen")
        }
        assertTrue(rail.top >= clock.bottom, "the letters ($rail) start above the clock's end ($clock) on $screen")
        assertTrue(!Rect.intersects(rail, search), "the letters ($rail) cover ▲ Search ($search) on $screen")

        saveScreenshot()
    }

    private fun bounds(
        what: String,
        selector: BySelector,
    ): Rect {
        val found = device.wait(Until.findObject(selector), TIMEOUT_MS)
        assertNotNull(found, "$what isn't on home")
        return found.visibleBounds
    }

    /** The part of the screen home's window has without the system bars and the display cutout, on the screen. */
    private fun freeArea(): Rect {
        var free: Rect? = null
        instrumentation.runOnMainSync {
            val home: Activity? =
                ActivityLifecycleMonitorRegistry
                    .getInstance()
                    .getActivitiesInStage(Stage.RESUMED)
                    .firstOrNull { it is MainActivity }
            val view = checkNotNull(home) { "home isn't resumed" }.window.decorView
            val insets =
                WindowInsetsCompat
                    .toWindowInsetsCompat(view.rootWindowInsets, view)
                    .getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val origin = IntArray(2).also(view::getLocationOnScreen)
            free =
                Rect(
                    origin[0] + insets.left,
                    origin[1] + insets.top,
                    origin[0] + view.width - insets.right,
                    origin[1] + view.height - insets.bottom,
                )
        }
        return checkNotNull(free)
    }

    /**
     * Home as the screen shows it, named after the screen's size, for a person to look at. Only a help: without the
     * output directory (e.g. run from Android Studio on some devices) there is no screenshot, and the test still counts.
     */
    private fun saveScreenshot() {
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        val metrics = instrumentation.targetContext.resources.displayMetrics
        val name = "home-${device.displayWidth}x${device.displayHeight}-${metrics.densityDpi}dpi.png"
        runCatching {
            val shot = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            File(dir).mkdirs()
            File(dir, name).outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}

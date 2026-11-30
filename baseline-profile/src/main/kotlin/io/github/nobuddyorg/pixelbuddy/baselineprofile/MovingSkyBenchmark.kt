package io.github.nobuddyorg.pixelbuddy.baselineprofile

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Frame timing with the moving sky on (#81): home left alone while the sky moves, and dragging the rail over it. The
 * sky stands still without Android's animations, as CI's emulators run, so these tests turn them on and back to how
 * they were. The app runs in a process of its own, so the sky is turned on in its settings, like a person would.
 * CI reports both tests next to [FrameBenchmark]'s; their budgets come after the first runs.
 */
@RunWith(AndroidJUnit4::class)
class MovingSkyBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    /** The animation scale before the test, to put back. */
    private var animations = ""

    /** The sky is turned on once per test, not per iteration: it stays on. */
    private var skyOn = false

    @Before
    fun animationsOn() {
        animations = device.executeShellCommand("settings get global $ANIMATOR_SCALE").trim()
        device.executeShellCommand("settings put global $ANIMATOR_SCALE 1")
    }

    @After
    fun skyOffAgain() {
        if (skyOn) {
            InstrumentationRegistry.getInstrumentation().context.startActivity(homeIntent())
            device.wait(Until.hasObject(By.textContains("SEARCH")), TIMEOUT_MS)
            chooseMovingSky("Off")
        }
        val previous = animations.takeIf { it.toFloatOrNull() != null } ?: "1"
        device.executeShellCommand("settings put global $ANIMATOR_SCALE $previous")
    }

    /** Measures [action] on home with the moving sky on and lively. */
    private fun measure(action: MacrobenchmarkScope.() -> Unit) =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            iterations = ITERATIONS,
            setupBlock = {
                pressHome()
                startHome()
                if (!skyOn) {
                    chooseMovingSky("Lively")
                    skyOn = true
                }
            },
            measureBlock = action,
        )

    @Test
    fun idleMovingSky() =
        measure {
            // Nothing happens but the sky.
            SystemClock.sleep(IDLE_MS)
        }

    @Test
    fun dragRailMovingSky() =
        measure {
            val rail = device.findObject(By.desc("Alphabet")).visibleBounds
            device.drag(rail.centerX(), rail.top + EDGE_PX, rail.centerX(), rail.bottom - EDGE_PX, DRAG_STEPS)
            device.waitForIdle()
        }

    /** Sets the moving sky to [mode] in the settings, from home and back to it: a long press on empty space opens them. */
    private fun chooseMovingSky(mode: String) {
        val x = device.displayWidth * 3 / 5
        val y = device.displayHeight * 4 / 5
        device.swipe(x, y, x, y, LONG_PRESS_STEPS)
        // The moving sky lives with the pixel world (#101).
        checkNotNull(device.wait(Until.findObject(By.text("Pixel world")), TIMEOUT_MS)) {
            "the settings didn't open"
        }.click()
        device.wait(Until.hasObject(By.text("Movement")), TIMEOUT_MS)
        val choice =
            device.findObject(By.text(mode))
                ?: device.findObject(By.scrollable(true))?.scrollUntil(Direction.DOWN, Until.findObject(By.text(mode)))
        checkNotNull(choice) { "no \"$mode\" for the moving sky in the settings" }.click()
        device.waitForIdle()
        // Back to the settings' first page, and home.
        device.pressBack()
        device.pressBack()
        device.wait(Until.hasObject(By.textContains("SEARCH")), TIMEOUT_MS)
    }

    private companion object {
        const val ITERATIONS = 5
        const val TIMEOUT_MS = 10_000L
        const val ANIMATOR_SCALE = "animator_duration_scale"

        /** Five seconds of home: forty steps of the sky. */
        const val IDLE_MS = 5_000L

        /** Swipe steps of about 5 ms each, standing still: a long press. */
        const val LONG_PRESS_STEPS = 200

        /** Like [FrameBenchmark]'s drag: inside the rail, a 0.5 s drag over all letters. */
        const val EDGE_PX = 8
        const val DRAG_STEPS = 100
    }
}

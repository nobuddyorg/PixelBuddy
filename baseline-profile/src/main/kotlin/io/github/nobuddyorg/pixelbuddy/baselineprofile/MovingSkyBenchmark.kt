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
 * CI reports both tests next to [FrameBenchmark]'s; `.github/frame-budget.json` has their budgets.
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
        animations = device.animationsOn()
    }

    @After
    fun skyOffAgain() {
        if (skyOn) {
            InstrumentationRegistry.getInstrumentation().context.startActivity(homeIntent())
            device.wait(Until.hasObject(By.textContains("SEARCH")), TIMEOUT_MS)
            device.chooseMovingSky("Off")
        }
        device.restoreAnimations(animations)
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
                    device.chooseMovingSky("Lively")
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

    private companion object {
        const val ITERATIONS = 5
        const val TIMEOUT_MS = 10_000L

        /** Five seconds of home: forty steps of the sky. */
        const val IDLE_MS = 5_000L

        /** Like [FrameBenchmark]'s drag: inside the rail, a 0.5 s drag over all letters. */
        const val EDGE_PX = 8
        const val DRAG_STEPS = 100
    }
}

package io.github.nobuddyorg.pixelbuddy.baselineprofile

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.Metric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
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
 * Home with a world over the sky (#303), the tentacle cartoon, lively: its cold startup, and its frames from a cold
 * start while the world fades in and the tentacle peeks. The world's pictures are built off the main thread, so these
 * should be close to [StartupBenchmark]'s and [MovingSkyBenchmark]'s. As there, the world and the moving sky are
 * chosen in the settings like a person would, once per test, with Android's animations on, and put back afterwards.
 * CI reports both tests; their budgets come after the first runs.
 */
@RunWith(AndroidJUnit4::class)
class WorldBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    /** The animation scale before the test, to put back. */
    private var animations = ""

    /** The world is chosen once per test, not per iteration: it stays. */
    private var worldOn = false

    @Before
    fun animationsOn() {
        animations = device.animationsOn()
    }

    @After
    fun worldOffAgain() {
        if (worldOn) {
            InstrumentationRegistry.getInstrumentation().context.startActivity(homeIntent())
            device.wait(Until.hasObject(By.textContains("SEARCH")), TIMEOUT_MS)
            device.chooseWorld("None")
            device.chooseMovingSky("Off")
        }
        device.restoreAnimations(animations)
    }

    /** Measures [metric] over [iterations] cold starts of home with the world, and [after] each start. */
    private fun measure(
        metric: Metric,
        iterations: Int,
        after: () -> Unit = {},
    ) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(metric),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = StartupMode.COLD,
        iterations = iterations,
        setupBlock = {
            pressHome()
            startHome()
            if (!worldOn) chooseWorld()
            pressHome()
        },
    ) {
        startActivityAndWait(homeIntent())
        after()
    }

    private fun MacrobenchmarkScope.chooseWorld() {
        device.chooseWorld(WORLD)
        device.chooseMovingSky("Lively")
        worldOn = true
    }

    @Test
    fun coldStartupWorld() = measure(StartupTimingMetric(), STARTUP_ITERATIONS)

    @Test
    fun idleWorld() =
        measure(FrameTimingMetric(), FRAME_ITERATIONS) {
            // Nothing happens but the world and the sky.
            SystemClock.sleep(IDLE_MS)
        }

    private companion object {
        const val WORLD = "Tentacle cartoon"

        /** As many as [StartupBenchmark]'s, to compare. */
        const val STARTUP_ITERATIONS = 10
        const val FRAME_ITERATIONS = 5
        const val TIMEOUT_MS = 10_000L

        /** Five seconds of home: forty steps, enough for the tentacle to peek. */
        const val IDLE_MS = 5_000L
    }
}

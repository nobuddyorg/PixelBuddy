package io.github.nobuddyorg.pixelbuddy.baselineprofile

import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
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
 * Home with a world over the sky (#303), the tentacle cartoon, lively: its cold startup, and its frames once home is
 * up and the world has faded in, while the tentacle peeks, measured as [MovingSkyBenchmark.idleMovingSky] measures the
 * sky alone, so the two compare. The world's pictures are built off the main thread, so these should be close to
 * [StartupBenchmark]'s and [MovingSkyBenchmark]'s. As there, the world and the moving sky are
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

    /** Cold starts of home with the world. */
    @Test
    fun coldStartupWorld() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            startupMode = StartupMode.COLD,
            iterations = STARTUP_ITERATIONS,
            setupBlock = {
                pressHome()
                startHome()
                if (!worldOn) chooseWorld()
                pressHome()
            },
        ) {
            startActivityAndWait(homeIntent())
        }

    /** Frames of home with the world, once it is up: a cold start's frames would outweigh forty steps'. */
    @Test
    fun idleWorld() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            iterations = FRAME_ITERATIONS,
            setupBlock = {
                pressHome()
                startHome()
                if (!worldOn) chooseWorld()
                // Built and faded in before the measuring starts.
                SystemClock.sleep(SETTLE_MS)
            },
        ) {
            // Nothing happens but the world and the sky.
            SystemClock.sleep(IDLE_MS)
        }

    private fun MacrobenchmarkScope.chooseWorld() {
        device.chooseWorld(WORLD)
        device.chooseMovingSky("Lively")
        worldOn = true
    }

    private companion object {
        const val WORLD = "Tentacle cartoon"

        /** As many as [StartupBenchmark]'s, to compare. */
        const val STARTUP_ITERATIONS = 10
        const val FRAME_ITERATIONS = 5
        const val TIMEOUT_MS = 10_000L

        /** Five seconds of home: forty steps, enough for the tentacle to peek. */
        const val IDLE_MS = 5_000L

        /** Long enough for the world to be built and to fade in. */
        const val SETTLE_MS = 1_500L
    }
}

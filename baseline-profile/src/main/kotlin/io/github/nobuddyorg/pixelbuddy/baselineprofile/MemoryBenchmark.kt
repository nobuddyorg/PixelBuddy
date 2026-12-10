package io.github.nobuddyorg.pixelbuddy.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Memory of home (#56): the most heap and anonymous RSS while it starts and every app's icon is shown in the list.
 * CI reports it and checks it against .github/memory-budget.json. [homeMemoryManyApps] does the same with 300 synthetic
 * apps (#261), the benchmark build's, instead of the few the emulator has.
 */
@RunWith(AndroidJUnit4::class)
class MemoryBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun homeMemory() =
        measure(manyApps = false) { list ->
            // Down to the last app and back: every icon is loaded once.
            repeat(FLINGS) { list.fling(Direction.DOWN) }
            repeat(FLINGS) { list.fling(Direction.UP) }
        }

    @Test
    fun homeMemoryManyApps() =
        measure(manyApps = true) { list ->
            // A long list takes more flings to its end; fling returns false there.
            flingToEnd(list, Direction.DOWN)
            flingToEnd(list, Direction.UP)
        }

    /** Starts home cold, with 300 synthetic apps if [manyApps], opens the list of all apps and [scroll]s through it. */
    @OptIn(ExperimentalMetricApi::class)
    private fun measure(
        manyApps: Boolean,
        scroll: (UiObject2) -> Unit,
    ) = rule.measureRepeated(
        packageName = PACKAGE,
        metrics =
            listOf(
                MemoryUsageMetric(
                    MemoryUsageMetric.Mode.Max,
                    listOf(MemoryUsageMetric.SubMetric.HeapSize, MemoryUsageMetric.SubMetric.RssAnon),
                ),
            ),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = StartupMode.COLD,
        iterations = ITERATIONS,
        setupBlock = { pressHome() },
    ) {
        startHome(manyApps)
        openAllApps()
        scroll(device.findObject(By.scrollable(true)))
        device.waitForIdle()
    }

    /** Flings [list] towards [direction] until it is at its end, at most [MAX_FLINGS] times. */
    private fun flingToEnd(
        list: UiObject2,
        direction: Direction,
    ) {
        repeat(MAX_FLINGS) { if (!list.fling(direction)) return }
    }

    private companion object {
        const val ITERATIONS = 3
        const val FLINGS = 3

        /** 300 apps are about 25 screens of the list; a fling moves several. */
        const val MAX_FLINGS = 30
    }
}

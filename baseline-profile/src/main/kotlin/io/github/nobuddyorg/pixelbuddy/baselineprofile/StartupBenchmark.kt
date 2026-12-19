package io.github.nobuddyorg.pixelbuddy.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start of home with the baseline profile, as after installing a release from Google Play; CI checks it against a
 * budget. And without any profile, as after installing an APK from GitHub Releases: Android compiles that one with
 * the profile only in its background dexopt, often overnight, so until then home starts interpreted and JIT-compiled.
 * The startup profile's DEX layout helps there too (R8 puts the startup classes first). CI reports that one only.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun coldStartup() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
            startupMode = StartupMode.COLD,
            iterations = ITERATIONS,
            setupBlock = {
                // Once, so the measured starts show home and not the first-start setup.
                pressHome()
                startHome()
                pressHome()
            },
        ) {
            startActivityAndWait(homeIntent())
        }

    /** Cold start of home with nothing compiled ahead of time, as a sideloaded update before background dexopt. */
    @Test
    fun coldStartupNoProfile() =
        rule.measureRepeated(
            packageName = PACKAGE,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = CompilationMode.None(),
            startupMode = StartupMode.COLD,
            iterations = ITERATIONS,
            setupBlock = {
                pressHome()
                startHome()
                pressHome()
            },
        ) {
            startActivityAndWait(homeIntent())
        }

    private companion object {
        const val ITERATIONS = 10
    }
}

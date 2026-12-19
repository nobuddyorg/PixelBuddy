package io.github.nobuddyorg.pixelbuddy.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the code home uses at startup and when used, so it is compiled ahead of time on install: the baseline
 * profile, both tests together. Only the start goes into the startup profile, which R8 uses to put the classes the
 * start needs first in the APK's DEX files, helping also before anything is compiled (a sideloaded update). Kept to
 * the start alone: a startup profile with more than the start can make it slower.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    /** Home starting until it is drawn: baseline and startup profile. */
    @Test
    fun startup() =
        rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
            pressHome()
            startHome()
        }

    /** What people do on home once it is up: the search, the rail, the list of all apps. Baseline profile only. */
    @Test
    fun homeInUse() =
        rule.collect(packageName = PACKAGE) {
            pressHome()
            startHome()
            useHome()
        }
}

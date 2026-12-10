package io.github.nobuddyorg.pixelbuddy

import android.app.Activity
import android.os.Bundle
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherAppsSource
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.crash.DeviceInfo
import io.github.nobuddyorg.pixelbuddy.core.data.icons.LauncherIconLoader

/**
 * The benchmark build's app (#261): home lists the phone's apps, or [SyntheticApps] while the intent that last started
 * or resumed it had [EXTRA_SYNTHETIC_APPS] set, to measure scrolling, the rail, the search and memory with a few hundred
 * apps. Startup and the baseline profile never set it, so they run on the installed apps.
 */
class BenchmarkApp : PixelBuddyApp() {
    private lateinit var apps: SyntheticAppSource

    override fun createContainer(
        reports: CrashReportStore,
        device: DeviceInfo,
    ): AppContainer {
        apps = SyntheticAppSource(LauncherAppsSource(this))
        return AppContainer(
            this,
            reports,
            device,
            appSource = apps,
            iconLoader = { packs -> SyntheticIconLoader(LauncherIconLoader(this, packs)) },
        )
    }

    override fun onCreate() {
        super.onCreate()
        // Before the activity draws home, from the intent that creates it; or, as home stays open between a benchmark's
        // runs, from the one it gets as it comes back (MainActivity keeps the latest).
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityCreated(
                    activity: Activity,
                    savedInstanceState: Bundle?,
                ) = follow(activity)

                override fun onActivityStarted(activity: Activity) = Unit

                override fun onActivityResumed(activity: Activity) = follow(activity)

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivityStopped(activity: Activity) = Unit

                override fun onActivitySaveInstanceState(
                    activity: Activity,
                    outState: Bundle,
                ) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }

    private fun follow(activity: Activity) {
        val intent = activity.intent ?: return
        if (intent.hasExtra(EXTRA_SYNTHETIC_APPS)) apps.show(intent.getBooleanExtra(EXTRA_SYNTHETIC_APPS, false))
    }

    companion object {
        /** The benchmarks' intent extra for the synthetic apps; :baseline-profile's Home.kt names the same. */
        const val EXTRA_SYNTHETIC_APPS = "io.github.nobuddyorg.pixelbuddy.benchmark.SYNTHETIC_APPS"
    }
}

package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashHandler
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.crash.DeviceInfo
import io.github.nobuddyorg.pixelbuddy.core.designsystem.preloadPixelFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/** Open for the benchmark build's app (#261), which lists synthetic apps; no other build extends it. */
open class PixelBuddyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = withCrashLog(this) { reports, device -> createContainer(reports, device) }
        NotificationService.attach(this)
        // Meanwhile the main thread starts home, whose first text then needn't read the font itself.
        container.appScope.launch(Dispatchers.IO) { preloadPixelFont(this@PixelBuddyApp) }
    }

    /** The process's container, with the phone's apps; the benchmark build's app swaps in its own here (#261). */
    protected open fun createContainer(
        reports: CrashReportStore,
        device: DeviceInfo,
    ): AppContainer = AppContainer(this, reports, device)

    /** Home is in the background and Android needs memory: give most decoded icons back (#56). */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) container.iconRepository.trimMemory()
    }

    /** Density or icon theme (e.g. Galaxy Themes) may have changed: re-check icons. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        container.iconRepository.onConfigurationChanged()
    }
}

/**
 * Installs the crash handler (#22: a local crash log only, nothing is ever sent), then runs [build] with its store: a
 * crash while the container is built, at every start of the process, is logged too (#225). One store per directory,
 * so the settings list what the handler writes and both share its lock.
 */
internal inline fun <T> withCrashLog(
    context: Context,
    build: (CrashReportStore, DeviceInfo) -> T,
): T {
    val reports = CrashReportStore(File(context.filesDir, AppContainer.CRASH_REPORTS_DIR))
    val device = DeviceInfo.from(context)
    CrashHandler.install(reports, device)
    return build(reports, device)
}

val Context.appContainer: AppContainer
    get() = (applicationContext as PixelBuddyApp).container

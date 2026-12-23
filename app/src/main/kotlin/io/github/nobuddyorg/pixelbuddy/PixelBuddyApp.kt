package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import android.content.Context
import android.content.pm.ActivityInfo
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

    /** The configuration the icons were last checked for, to tell what a new one changes. */
    private lateinit var lastConfig: Configuration

    override fun onCreate() {
        super.onCreate()
        // A copy: Android updates its own in place.
        lastConfig = Configuration(resources.configuration)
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

    /**
     * Density or icon theme (e.g. Galaxy Themes) may have changed: re-check icons. Not when only the screen's layout
     * did: also a video or a game in landscape over home turns home's configuration, there and back.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!onlyLayoutChanged(lastConfig.updateFrom(newConfig))) container.iconRepository.onConfigurationChanged()
    }
}

/**
 * Whether [changes] (the `ActivityInfo.CONFIG_…` bits of [Configuration.updateFrom]) leave app icons as they are: only
 * the screen's orientation or size, or a keyboard. Anything else counts, also bits not known here and none at all: a
 * phone's icon theme may tell nothing more.
 */
internal fun onlyLayoutChanged(changes: Int): Boolean = changes != 0 && changes and LAYOUT_CHANGES.inv() == 0

/**
 * `ActivityInfo.CONFIG_WINDOW_CONFIGURATION`, which isn't in the SDK: the window's bounds and rotation, so it comes with
 * every rotation. The same since Android 10.
 */
private const val CONFIG_WINDOW_CONFIGURATION = 0x20000000

private const val LAYOUT_CHANGES =
    ActivityInfo.CONFIG_ORIENTATION or
        ActivityInfo.CONFIG_SCREEN_SIZE or
        ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or
        ActivityInfo.CONFIG_SCREEN_LAYOUT or
        ActivityInfo.CONFIG_KEYBOARD or
        ActivityInfo.CONFIG_KEYBOARD_HIDDEN or
        ActivityInfo.CONFIG_NAVIGATION or
        ActivityInfo.CONFIG_TOUCHSCREEN or
        CONFIG_WINDOW_CONFIGURATION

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

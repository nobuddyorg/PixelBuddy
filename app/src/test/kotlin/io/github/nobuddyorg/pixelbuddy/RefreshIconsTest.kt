package io.github.nobuddyorg.pixelbuddy

import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.crash.DeviceInfo
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLoader
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeContent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyleSetting
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.FakeAppSource
import io.github.nobuddyorg.pixelbuddy.core.testing.flowApps
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertTrue

/** PixelBuddy on a phone with eight apps, whose icons load only while [loading] lets them. */
class SlowIconsApp : PixelBuddyApp() {
    val installed = flowApps(8)

    /** The loads so far. */
    val loads = AtomicInteger()

    /** Loads from the third on wait for it. */
    val loading = CountDownLatch(1)

    override fun createContainer(
        reports: CrashReportStore,
        device: DeviceInfo,
    ): AppContainer =
        AppContainer(this, reports, device, appSource = FakeAppSource(installed), iconLoader = { SlowIcons() })

    private inner class SlowIcons : IconLoader {
        override fun load(
            app: LauncherApp,
            densityDpi: Int,
        ): Drawable {
            if (loads.incrementAndGet() > 2) loading.await(10, TimeUnit.SECONDS)
            return AdaptiveIconDrawable(ColorDrawable(Color.RED), InsetDrawable(ColorDrawable(Color.WHITE), 1f / 3))
        }

        override fun version(app: LauncherApp) = 1L
    }
}

/** Icons drawn ahead after a style change, and which cached ones stay. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = SlowIconsApp::class)
class RefreshIconsTest {
    private val app = ApplicationProvider.getApplicationContext<SlowIconsApp>()
    private val container get() = app.container

    @After
    fun tearDown() {
        app.loading.countDown()
        runBlocking {
            container.appScope.coroutineContext.job
                .cancelAndJoin()
        }
    }

    private fun store(change: (Settings) -> Settings) {
        runBlocking { container.settings.update(change) }
    }

    /** The apps whose icon is cached in [preset]. */
    private fun cached(preset: IconPreset) =
        app.installed.count { container.iconRepository.peek(it, IconLook(preset.style), DENSITY) != null }

    private fun waitFor(
        what: String,
        condition: () -> Boolean,
    ) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out waiting for $what" }
            Thread.sleep(10)
        }
    }

    @Test
    fun `a style applied while the one before is still drawn ends up cached for every app`() {
        store { it.copy(iconStyle = IconStyleSetting.of(IconPreset.Mono)) }
        container.refreshIcons(DENSITY)
        waitFor("the third icon to load") { app.loads.get() == 3 }

        store { it.copy(iconStyle = IconStyleSetting.of(IconPreset.Pocket)) }
        container.refreshIcons(DENSITY)
        app.loading.countDown()

        waitFor("every icon in the last style") { cached(IconPreset.Pocket) == app.installed.size }
        waitFor("the other style's icons to go") { cached(IconPreset.Mono) == 0 }
        assertTrue(app.loads.get() < 2 * app.installed.size, "the first run goes on: ${app.loads.get()} icons loaded")
    }

    @Test
    fun `a cartridge with another icon style leaves the usual style's icons cached`() {
        app.loading.countDown()
        val work =
            Cartridge(
                "0123456789abcdef",
                "Work",
                CartridgeContent(iconStyle = IconStyleSetting.of(IconPreset.Pocket)),
            )
        store {
            it.copy(
                iconStyle = IconStyleSetting.of(IconPreset.Mono),
                cartridges = CartridgeSettings(list = listOf(work)),
            )
        }
        runBlocking { container.iconRepository.icon(app.installed.first(), IconPreset.EightBit.style, DENSITY) }
        container.refreshIcons(DENSITY)
        waitFor("the usual icons") {
            cached(IconPreset.Mono) == app.installed.size && cached(IconPreset.EightBit) == 0
        }

        store { CartridgeSwitch.insert(it, work.id, Instant.EPOCH, ZoneOffset.UTC) }
        runBlocking { container.iconRepository.icon(app.installed.first(), IconPreset.EightBit.style, DENSITY) }
        container.refreshIcons(DENSITY)

        // The style no one uses goes last, once the cartridge's icons are drawn.
        waitFor("the cartridge's icons") {
            cached(IconPreset.Pocket) == app.installed.size && cached(IconPreset.EightBit) == 0
        }
        assertTrue(cached(IconPreset.Mono) == app.installed.size, "${cached(IconPreset.Mono)} usual icons left")
    }

    private companion object {
        const val DENSITY = 420
    }
}

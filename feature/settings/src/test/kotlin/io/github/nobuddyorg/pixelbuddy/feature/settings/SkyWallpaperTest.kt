package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.app.Application
import android.app.WallpaperManager
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WallpaperSync
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropMotion
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropWorld
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.Veil
import io.github.nobuddyorg.pixelbuddy.core.testing.TestLifecycle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SkyWallpaperTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dusk = PixelBuddyStyle()
    private val night = PixelBuddyStyle(sky = listOf(Color(0xFF05061A), Color(0xFF141833)))

    @Test
    fun `syncing sets the wallpaper only when the sky changed`() {
        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Both))
        assertNotNull(shadowOf(WallpaperManager.getInstance(app)).getBitmap(WallpaperManager.FLAG_SYSTEM))

        // Same sky (a restart, a recomposition): nothing to do.
        assertFalse(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Both))

        // The sky moved on (a new phase of the day), scanlines or another target: set again.
        assertTrue(SkyWallpaper.syncIfChanged(app, night, WallpaperTarget.Both))
        assertTrue(SkyWallpaper.syncIfChanged(app, night.copy(scanlines = !night.scanlines), WallpaperTarget.Both))
        assertTrue(SkyWallpaper.syncIfChanged(app, night, WallpaperTarget.Home))
    }

    @Test
    fun `forgotten, or replaced by hand, the same sky is set again`() {
        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Lock))
        SkyWallpaper.forget(app)
        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Lock))

        // Home never saw the other sky, set with the button in the settings.
        assertEquals(WallpaperStatus.Done, SkyWallpaper.set(app, night, WallpaperTarget.Lock))
        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Lock))
        assertFalse(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Lock))
    }

    @Test
    fun `home updates the wallpaper when its sky changes and each time it comes back, while syncing is on`() {
        val home = TestLifecycle()
        var style by mutableStateOf(dusk)
        var sync by mutableStateOf(WallpaperSync.Lock)
        val updates = AtomicInteger()
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides home) {
                PixelBuddyTheme(style) { KeepWallpaperInSync(sync) { updates.incrementAndGet() } }
            }
        }
        compose.waitUntil(5_000) { updates.get() == 1 }

        style = night
        compose.waitForIdle()
        compose.waitUntil(5_000) { updates.get() == 2 }

        compose.runOnUiThread { home.registry.currentState = Lifecycle.State.CREATED }
        style = dusk
        compose.waitForIdle()
        assertEquals(2, updates.get())
        compose.runOnUiThread { home.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil(5_000) { updates.get() == 3 }

        sync = WallpaperSync.Off
        style = night
        compose.waitForIdle()
        assertEquals(3, updates.get())
    }

    @Test
    fun `a world over the sky sets the wallpaper again, its motion doesn't (#303)`() {
        val pirate = dusk.copy(backdrop = BackdropScene(BackdropWorld.PirateIsland, BackdropMotion.Lively))
        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Lock))

        assertTrue(SkyWallpaper.syncIfChanged(app, pirate, WallpaperTarget.Lock))
        // The wallpaper is its still picture: how it moves on home changes nothing there.
        assertFalse(
            SkyWallpaper.syncIfChanged(
                app,
                pirate.copy(backdrop = BackdropScene(BackdropWorld.PirateIsland)),
                WallpaperTarget.Lock,
            ),
        )
        assertTrue(SkyWallpaper.syncIfChanged(app, pirate.copy(backdrop = null), WallpaperTarget.Lock))
    }

    @Test
    fun `the wallpaper follows the background's strength, as home shows it (#346)`() {
        val faint = dusk.copy(backgroundStrength = 0.25f)
        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Lock))

        // Another strength sets it again, the same one doesn't, and back at full it is set as before.
        assertTrue(SkyWallpaper.syncIfChanged(app, faint, WallpaperTarget.Lock))
        assertFalse(SkyWallpaper.syncIfChanged(app, faint, WallpaperTarget.Lock))
        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Lock))

        // The sky at full strength, faded toward its darkest color as home's veil fades it.
        val full = SkyWallpaper.render(app, dusk).pixels()
        assertTrue(
            full.copyOf().also { Veil.blend(it, Veil.colorOf(dusk.sky), 0.25f) }.contentEquals(
                SkyWallpaper.render(app, faint).pixels(),
            ),
        )
    }

    private fun Bitmap.pixels(): IntArray =
        IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    @Test
    fun `after an update the same sky is set again once, as the worlds may be drawn differently`() {
        val palace = dusk.copy(backdrop = BackdropScene(BackdropWorld.ArabianNights))
        assertTrue(SkyWallpaper.syncIfChanged(app, palace, WallpaperTarget.Lock))
        assertFalse(SkyWallpaper.syncIfChanged(app, palace, WallpaperTarget.Lock))

        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).longVersionCode = 1_023_000
        assertTrue(SkyWallpaper.syncIfChanged(app, palace, WallpaperTarget.Lock))
        assertFalse(SkyWallpaper.syncIfChanged(app, palace, WallpaperTarget.Lock))
    }

    @Test
    fun `a key from a version that didn't remember its version is set again`() {
        // As 1.22.0 wrote it: everything but the version.
        val old = SkyWallpaper.key(app, dusk, WallpaperTarget.Lock).substringBeforeLast("|version")
        File(app.noBackupFilesDir, "wallpaper-synced").writeText(old)

        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Lock))
        assertFalse(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Lock))
    }

    @Test
    fun `a wallpaper that couldn't be set is tried again`() {
        shadowOf(WallpaperManager.getInstance(app)).setIsSetWallpaperAllowed(false)
        assertFalse(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Home))

        shadowOf(WallpaperManager.getInstance(app)).setIsSetWallpaperAllowed(true)
        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Home))
    }

    @Test
    fun `a marker that can't be written doesn't end home, the sky is set again next time (#227)`() {
        // A directory in the marker's place: writing it fails like on full storage.
        File(app.noBackupFilesDir, "wallpaper-synced").mkdirs()

        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Home))
        assertTrue(SkyWallpaper.syncIfChanged(app, dusk, WallpaperTarget.Home))
    }

    @Test
    fun `sync choices map to wallpaper targets`() {
        assertNull(WallpaperSync.Off.target)
        assertEquals(WallpaperTarget.Home, WallpaperSync.Home.target)
        assertEquals(WallpaperTarget.Lock, WallpaperSync.Lock.target)
        assertEquals(WallpaperTarget.Both, WallpaperSync.Both.target)
    }
}

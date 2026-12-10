package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.graphics.Bitmap
import androidx.compose.runtime.saveable.SaverScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Home's background of your own and the sky as wallpaper, without Compose (#255). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackgroundChoiceTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var settings = Settings()
    private val update: ((Settings) -> Settings) -> Unit = { settings = it(settings) }
    private val store by lazy { BackgroundStore(folder.root) }

    private fun png(): ByteArray {
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF336699.toInt()) }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    @Test
    fun `a picture picked becomes home's background`() =
        runTest {
            val background = BackgroundChoice(store, Dispatchers.Unconfined, update)

            background.import { ByteArrayInputStream(png()) }

            assertNull(background.problem)
            assertNotNull(settings.appearance.background.image)
        }

    @Test
    fun `one that can't be read is said, until the picker opens again`() =
        runTest {
            val background = BackgroundChoice(store, Dispatchers.Unconfined, update)

            background.import { ByteArrayInputStream(byteArrayOf(1, 2, 3)) }
            assertEquals(R.string.background_unreadable, background.problem)
            background.picking()
            assertNull(background.problem)

            background.import { throw IOException("gone") }
            assertEquals(R.string.background_unreadable, background.ui.problem)
            background.import { null }
            assertEquals(R.string.background_unreadable, background.problem)
            assertNull(settings.appearance.background.image)
        }

    @Test
    fun `without a store none can be picked`() =
        runTest {
            val background = BackgroundChoice(null, Dispatchers.Unconfined, update)

            background.import { ByteArrayInputStream(png()) }

            assertEquals(BackgroundUi(available = false), background.ui)
            assertEquals(Settings(), settings)
        }

    @Test
    fun `the wallpaper is set one at a time, and another page forgets how it went`() {
        val scope = TestScope(StandardTestDispatcher())
        val background = BackgroundChoice(store, Dispatchers.Unconfined, update)
        var sets = 0

        background.setWallpaper(scope) {
            sets++
            WallpaperStatus.Done
        }
        assertEquals(WallpaperStatus.Working, background.wallpaper)
        // A second tap while it works does nothing.
        background.setWallpaper(scope) { WallpaperStatus.Failed }
        scope.testScheduler.advanceUntilIdle()

        assertEquals(1, sets)
        assertEquals(WallpaperStatus.Done, background.wallpaper)
        background.leave()
        assertEquals(WallpaperStatus.Idle, background.wallpaper)
    }

    @Test
    fun `a recreation keeps the problem`() =
        runTest {
            val background = BackgroundChoice(store, Dispatchers.Unconfined, update)
            background.import { null }

            val saver = BackgroundChoice.saver(store, Dispatchers.Unconfined, update)
            val saved = assertNotNull(with(saver) { SaverScope { true }.save(background) })

            assertEquals(R.string.background_unreadable, saver.restore(saved)?.problem)
        }
}

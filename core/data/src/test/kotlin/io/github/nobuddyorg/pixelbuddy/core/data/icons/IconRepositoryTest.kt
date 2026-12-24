package io.github.nobuddyorg.pixelbuddy.core.data.icons

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.os.Process
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyles
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palette
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IconRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class FakeLoader : IconLoader {
        var drawable: Drawable? = icon(Color.RED)
        var version = 1L
        var loads = 0

        override fun load(
            app: LauncherApp,
            densityDpi: Int,
        ): Drawable? {
            loads++
            return drawable
        }

        override fun version(app: LauncherApp) = version

        var shortcutDrawable: Drawable? = icon(Color.BLUE)
        var shortcutLoads = 0

        override fun loadShortcut(
            shortcut: AppShortcut,
            densityDpi: Int,
        ): Drawable? {
            shortcutLoads++
            return shortcutDrawable
        }

        /** Installed icon packs (#267) with their version, and the icon each gives the app (null: its own). */
        val packs = mutableMapOf<String, Long>()
        val packIcons = mutableMapOf<String, Drawable?>()

        override fun packVersion(pack: String) = packs[pack]

        override fun loadFromPack(
            app: LauncherApp,
            densityDpi: Int,
            pack: String,
            version: Long,
        ): Drawable? = packIcons[pack]
    }

    private val loader = FakeLoader()
    private val app =
        LauncherApp(
            key = AppKey("org.example", "org.example.Main", 0),
            label = "Example",
            component = ComponentName("org.example", "org.example.Main"),
            user = Process.myUserHandle(),
            isMainProfile = true,
        )
    private val style = IconPreset.SixteenBit.style

    private fun repository(background: CoroutineDispatcher = Dispatchers.Unconfined) =
        IconRepository(loader, IconCache(folder.root), Dispatchers.Unconfined, background)

    @Test
    fun `icon is rendered at the grid size`() =
        runTest {
            val bitmap = repository().icon(app, style, densityDpi = 420)!!

            assertEquals(style.grid, bitmap.width)
            assertEquals(style.grid, bitmap.height)
            // Masked: the corner is cut off, the middle has the colour.
            assertEquals(0, bitmap.getPixel(0, 0))
        }

    @Test
    fun `repeated requests are served from memory without loading the icon again`() =
        runTest {
            val repository = repository()
            repository.icon(app, style, 420)
            repository.icon(app, style, 420)

            assertEquals(1, repository.renderCount)
            assertEquals(1, loader.loads)
        }

    @Test
    fun `after a re-check an unchanged icon comes from the cache`() =
        runTest {
            val repository = repository()
            repository.icon(app, style, 420)

            repository.recheck()
            repository.icon(app, style, 420)

            assertEquals(1, repository.renderCount)
            assertEquals(2, loader.loads)
        }

    @Test
    fun `an app update renders again`() =
        runTest {
            val repository = repository()
            repository.icon(app, style, 420)

            loader.version = 2
            repository.recheck()
            repository.icon(app, style, 420)

            assertEquals(2, repository.renderCount)
        }

    @Test
    fun `an updated app's old icon doesn't come back with the next re-check`() =
        runTest {
            val repository = repository()
            val old = repository.icon(app, style, 420)!!
            loader.drawable = icon(Color.GREEN)
            loader.version = 2
            repository.recheck()
            // Shows the old icon and checks it again; then the new one is there.
            repository.icon(app, style, 420)
            val new = repository.icon(app, style, 420)!!
            assertEquals(false, new.sameAs(old))

            // Another app changed.
            repository.recheck()

            assertEquals(true, repository.icon(app, style, 420)!!.sameAs(new))
        }

    @Test
    fun `an app update with the same icon doesn't make icons on screen reload`() =
        runTest {
            val repository = repository()
            repository.icon(app, style, 420)
            loader.version = 2
            repository.recheck()
            val generation = repository.generation.value

            repository.icon(app, style, 420)

            assertEquals(2, repository.renderCount)
            assertEquals(generation, repository.generation.value)
        }

    @Test
    fun `icons an older renderer drew show at once and are drawn again`() =
        runTest {
            // As an older version cached it: no renderer version in the base.
            val fingerprint = IconSourceRenderer.fingerprint(loader.drawable!!)
            val old = createBitmap(style.grid, style.grid).apply { eraseColor(Color.GREEN) }
            IconCache(folder.root).put(app.key.id, "1|$fingerprint|420", "$style|${IconLayer.Full}", old)
            val repository = repository()
            val generation = repository.generation.value

            assertEquals(true, repository.icon(app, style, 420)!!.sameAs(old))

            assertEquals(1, repository.renderCount)
            assertEquals(generation + 1, repository.generation.value)
            assertEquals(false, repository.icon(app, style, 420)!!.sameAs(old))
        }

    @Test
    fun `an icon theme change is caught by the fingerprint`() =
        runTest {
            val repository = repository()
            val before = repository.icon(app, style, 420)!!

            loader.drawable = icon(Color.GREEN)
            repository.onConfigurationChanged()
            // The first call shows the cached icon and checks it again; the next one has the new icon.
            repository.icon(app, style, 420)
            val after = repository.icon(app, style, 420)!!

            assertEquals(2, repository.renderCount)
            assertEquals(false, before.sameAs(after))
        }

    @Test
    fun `other styles and densities are rendered separately`() =
        runTest {
            val repository = repository()
            repository.icon(app, style, 420)
            repository.icon(app, IconPreset.Pocket.style, 420)
            repository.icon(app, style, 560)

            assertEquals(3, repository.renderCount)
        }

    @Test
    fun `rendered icons survive a restart on disk`() =
        runTest {
            repository().icon(app, style, 420)

            val restarted = repository()
            restarted.icon(app, style, 420)

            assertEquals(0, restarted.renderCount)
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class) // Virtual time (advanceUntilIdle) is still experimental.
    fun `after a restart the cached icon shows at once and is checked in the background (#260)`() =
        runTest {
            repository().icon(app, style, 420)
            loader.loads = 0

            val background = StandardTestDispatcher(testScheduler)
            val restarted = repository(background)
            val generation = restarted.generation.value
            loader.drawable = icon(Color.GREEN)
            val shown = restarted.icon(app, style, 420)

            assertNotNull(shown)
            assertEquals(0, loader.loads)
            assertNull(restarted.peek(app, IconLook(style), 420))

            advanceUntilIdle()
            assertEquals(1, loader.loads)
            assertEquals(1, restarted.renderCount)
            assertEquals(generation + 1, restarted.generation.value)
            assertEquals(false, shown.sameAs(restarted.peek(app, IconLook(style), 420)))
        }

    @Test
    fun `an unchanged icon checked after a restart is not drawn again (#260)`() =
        runTest {
            repository().icon(app, style, 420)
            val restarted = repository()
            val generation = restarted.generation.value

            restarted.icon(app, style, 420)

            assertEquals(0, restarted.renderCount)
            assertEquals(generation, restarted.generation.value)
            assertNotNull(restarted.peek(app, IconLook(style), 420))
        }

    @Test
    fun `an app whose icon is gone loses its cached one after the check (#260)`() =
        runTest {
            repository().icon(app, style, 420)
            loader.drawable = null
            val restarted = repository()

            restarted.icon(app, style, 420)

            assertNull(restarted.icon(app, style, 420))
        }

    @Test
    fun `apps without an icon give null`() =
        runTest {
            loader.drawable = null

            assertNull(repository().icon(app, style, 420))
        }

    @Test
    fun `previews draw the source once per session and write nothing to disk`() =
        runTest {
            val repository = repository()

            val first = repository.preview(app, style, 420)!!
            repository.preview(app, style.copy(dithering = true, palette = Palette.Original), 420)
            assertEquals(1, loader.loads)
            assertEquals(style.grid, first.width)
            assertEquals(
                emptyList(),
                folder.root
                    .walk()
                    .filter { it.isFile }
                    .toList(),
            )

            // Another grid needs a source of another size.
            repository.preview(app, IconPreset.EightBit.style, 420)
            assertEquals(2, loader.loads)
            repository.endPreview()
            repository.preview(app, style, 420)
            assertEquals(3, loader.loads)
        }

    @Test
    fun `the original icon is drawn at the asked size`() =
        runTest {
            val original = repository().original(app, sizePx = 100, densityDpi = 420)!!

            assertEquals(100, original.width)
            // The plate at the edge, the white glyph in the middle.
            assertEquals(Color.RED, original.getPixel(2, 50))
            assertEquals(Color.WHITE, original.getPixel(50, 50))
            loader.drawable = null
            assertNull(repository().original(app, 100, 420))
            assertNull(repository().preview(app, style, 420))
        }

    @Test
    fun `prewarming renders every app and drops other styles from the cache`() =
        runTest {
            val repository = repository()
            val old = IconPreset.Neon.style
            repository.icon(app, old, 420)
            val other = app.copy(key = AppKey("org.other", "org.other.Main", 0), label = "Other")

            repository.prewarm(listOf(app, other), IconStyles(style), 420)

            assertEquals(3, repository.renderCount)
            val files =
                folder.root
                    .walk()
                    .filter { it.isFile }
                    .toList()
            assertEquals(2, files.size)
            // The kept style is served without rendering again.
            repository.icon(other, style, 420)
            assertEquals(3, repository.renderCount)
        }

    @Test
    fun `prewarming keeps the cached icons of styles a cartridge can bring back, and their sizes`() =
        runTest {
            val repository = repository()
            val usual = IconStyles(IconPreset.Neon.style)
            val other = IconPreset.Pocket.style
            repository.prewarm(listOf(app), usual, 420, iconDp = 60)
            repository.icon(app, other, 420)
            assertEquals(2, repository.renderCount)

            repository.prewarm(listOf(app), IconStyles(style), 420, keep = listOf(usual to 60))

            // Kept, not drawn: only the new style was.
            assertEquals(3, repository.renderCount)
            repository.icon(app, usual.lookFor(app.key), 420, IconRepository.iconPx(420, 60))
            assertEquals(3, repository.renderCount)
            // Any other style is gone.
            repository.icon(app, other, 420)
            assertEquals(4, repository.renderCount)
        }

    @Test
    fun `an app's own picture is drawn instead of its icon, and the icon comes back without it`() =
        runTest {
            val images = CustomIconStore(folder.newFolder("images"))
            val png =
                ByteArrayOutputStream().also {
                    createBitmap(64, 64).apply { eraseColor(Color.BLUE) }.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            val name =
                (
                    images.import(
                        ByteArrayInputStream(png.toByteArray()),
                    ) as CustomIconStore.ImportResult.Imported
                ).name
            val repository =
                IconRepository(loader, IconCache(folder.newFolder("cache")), Dispatchers.Unconfined, images = images)
            val look = IconLook(IconPreset.EightBit.style.copy(palette = Palette.Original), image = name)

            val picture = repository.icon(app, look, 420)!!
            assertEquals(Color.BLUE, picture.getPixel(6, 6))
            assertEquals(0, loader.loads)
            assertEquals(Color.BLUE, repository.preview(app, look, 420)!!.getPixel(6, 6))

            images.retain(emptySet())
            val fallback = repository.icon(app, look.copy(image = "e".repeat(64)), 420)!!
            assertEquals(Color.RED, fallback.getPixel(2, 6))
        }

    @Test
    fun `another layer of the icon is another icon`() =
        runTest {
            val repository = repository()

            val full = repository.icon(app, IconLook(style), 420)!!
            val foreground = repository.icon(app, IconLook(style, IconLayer.Foreground), 420)!!

            assertEquals(2, repository.renderCount)
            // Without the red plate, only the white glyph is left.
            assertEquals(0, foreground.getPixel(4, 12))
            assertEquals(true, full.getPixel(4, 12) != 0)
        }

    @Test
    fun `generation increases on every re-check`() {
        val repository = repository()
        val start = repository.generation.value

        repository.recheck()
        repository.onConfigurationChanged()

        assertEquals(start + 2, repository.generation.value)
    }

    // Neon outline icons (#29)

    private val neon = IconPreset.NeonLines.style

    @Test
    fun `smooth neon icons are drawn at home's icon size and cached per size`() =
        runTest {
            val repository = repository()
            val bitmap = repository.icon(app, IconLook(neon), densityDpi = 420)!!

            assertEquals(IconRepository.iconPx(420), bitmap.width)
            assertEquals(126, IconRepository.iconPx(420))
            assertEquals(95, IconRepository.iconPx(420, iconDp = 36))
            // transparent inside the strokes' padding
            assertEquals(0, bitmap.getPixel(0, 0))
            repository.icon(app, IconLook(neon), densityDpi = 420)
            assertEquals(1, repository.renderCount)

            val small = repository.icon(app, IconLook(neon), densityDpi = 420, sizePx = 64)!!
            assertEquals(64, small.width)
            assertEquals(2, repository.renderCount)
            // cached icons aren't timed again
            assertEquals(2, repository.timings.summary(neonStyle = true)!!.count)
            assertNull(repository.timings.summary(neonStyle = false))
        }

    @Test
    fun `pixelated neon icons are drawn at the grid size`() =
        runTest {
            val style = neon.copy(grid = 16, neon = neon.neon!!.copy(pixelated = true))
            val bitmap = repository().icon(app, IconLook(style), densityDpi = 420)!!

            assertEquals(16, bitmap.width)
        }

    @Test
    fun `neon previews, shortcuts and pictures`() =
        runTest {
            val repository = repository()
            assertEquals(90, repository.preview(app, IconLook(neon), densityDpi = 420, sizePx = 90)!!.width)
            assertEquals(
                40,
                repository
                    .shortcutIcon(
                        AppShortcut(app, "compose", "New message"),
                        neon,
                        densityDpi = 420,
                        sizePx = 40,
                    )!!
                    .width,
            )
            // album art stays pixel art
            val art = createBitmap(64, 64).apply { eraseColor(Color.GREEN) }
            assertEquals(neon.grid, repository.pixelate(art, neon).width)
        }

    // Icon packs (#267)

    @Test
    @OptIn(ExperimentalCoroutinesApi::class) // Virtual time is still experimental.
    fun `switching icon packs, or back to the apps' own icons, never shows the other pack's icon`() =
        runTest {
            // Background checks wait, so an icon that is only shown until it is checked would stay.
            val repository = repository(StandardTestDispatcher(testScheduler))
            loader.packs += mapOf("org.example.one" to 1L, "org.example.two" to 1L)
            loader.packIcons += mapOf("org.example.one" to icon(Color.GREEN), "org.example.two" to icon(Color.BLUE))
            val own = repository.icon(app, IconLook(style), 420)!!

            val one = repository.icon(app, IconLook(style, pack = "org.example.one"), 420)!!
            val two = repository.icon(app, IconLook(style, pack = "org.example.two"), 420)!!
            val ownAgain = repository.icon(app, IconLook(style), 420)!!

            assertEquals(false, one.sameAs(own))
            assertEquals(false, two.sameAs(one))
            assertEquals(true, ownAgain.sameAs(own))
            assertEquals(true, repository.icon(app, IconLook(style, pack = "org.example.one"), 420)!!.sameAs(one))
            assertEquals(3, repository.renderCount)
            assertEquals(
                true,
                repository.peek(app, IconLook(style, pack = "org.example.two"), 420)!!.sameAs(two),
                "the pack's icon is checked in this process",
            )
        }

    @Test
    fun `an updated icon pack draws its icons again, one that is gone gives the apps' own`() =
        runTest {
            val repository = repository()
            val look = IconLook(style, pack = "org.example.one")
            loader.packs["org.example.one"] = 1
            loader.packIcons["org.example.one"] = icon(Color.GREEN)
            val own = repository.icon(app, IconLook(style), 420)!!
            val before = repository.icon(app, look, 420)!!

            loader.packs["org.example.one"] = 2
            loader.packIcons["org.example.one"] = icon(Color.BLUE)
            repository.recheck()
            // Shown at once and checked again (#260): the next request has the new version's icon.
            repository.icon(app, look, 420)
            val updated = repository.icon(app, look, 420)!!
            assertEquals(false, updated.sameAs(before))

            loader.packs.clear()
            repository.recheck()
            assertEquals(true, repository.icon(app, look, 420)!!.sameAs(own))
        }

    @Test
    fun `an app the pack has no icon for keeps its own`() =
        runTest {
            val repository = repository()
            loader.packs["org.example.one"] = 1
            val own = repository.icon(app, IconLook(style), 420)!!

            assertEquals(true, repository.icon(app, IconLook(style, pack = "org.example.one"), 420)!!.sameAs(own))
        }

    @Test
    fun `the editor's preview draws from the pack`() =
        runTest {
            val repository = repository()
            loader.packs["org.example.one"] = 1
            loader.packIcons["org.example.one"] = icon(Color.GREEN)

            val own = repository.preview(app, IconLook(style), 420)!!
            val packed = repository.preview(app, IconLook(style, pack = "org.example.one"), 420)!!

            assertEquals(false, packed.sameAs(own))
            assertEquals(true, packed.sameAs(repository.icon(app, IconLook(style, pack = "org.example.one"), 420)))
        }

    private companion object {
        fun icon(color: Int): Drawable =
            AdaptiveIconDrawable(
                ColorDrawable(color),
                InsetDrawable(
                    ColorDrawable(Color.WHITE),
                    1f / 3,
                ),
            )
    }

    // Shortcut icons (#17)

    @Test
    fun `shortcut icons are pixelated like app icons and kept in memory until a recheck`() =
        runTest {
            val repository = repository()
            val shortcut = AppShortcut(app, "compose", "New message")

            val bitmap = repository.shortcutIcon(shortcut, style, densityDpi = 420)!!
            repository.shortcutIcon(shortcut, style, densityDpi = 420)

            assertEquals(style.grid, bitmap.width)
            assertEquals(1, loader.shortcutLoads)
            repository.recheck()
            repository.shortcutIcon(shortcut, style, densityDpi = 420)
            assertEquals(2, loader.shortcutLoads)
        }

    @Test
    fun `a shortcut without an icon has none`() =
        runTest {
            loader.shortcutDrawable = null

            assertNull(repository().shortcutIcon(AppShortcut(app, "compose", "New message"), style, 420))
        }

    @Test
    fun `pictures like album art are pixelated to the style's grid, not cached`() =
        runTest {
            val picture = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }

            val art = repository().pixelate(picture, style)

            assertEquals(style.grid, art.width)
            assertEquals(style.grid, art.height)
            assertEquals(
                emptyList(),
                folder.root
                    .walk()
                    .filter { it.isFile }
                    .toList(),
            )
        }
}

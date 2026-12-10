package io.github.nobuddyorg.pixelbuddy.core.data.icons

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.util.Xml
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import org.xmlpull.v1.XmlPullParser
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Icon packs (#267): their `appfilter.xml` read from a fake pack, and the icons it gives the apps. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IconPackSourceTest {
    /** A pack whose files are test resources in `iconpack/`, and whose drawables are plain colours. */
    private class FakePack(
        var appFilter: String? = "appfilter.xml",
        var drawableList: String? = "drawable.xml",
    ) : IconPackHost {
        var version: Long? = 1
        var reads = 0
        val drawables =
            mutableMapOf<String, () -> Drawable>(
                "mail" to { ColorDrawable(Color.RED) },
                "maps" to { ColorDrawable(Color.GREEN) },
                "camera" to { ColorDrawable(Color.MAGENTA) },
                "back_a" to { ColorDrawable(Color.BLUE) },
                "back_b" to { ColorDrawable(Color.BLUE) },
                "mask" to { topHalf() },
            )

        override fun packs() = listOf(IconPack(PACK, "Pixel pack"))

        override fun version(pack: String) = version.takeIf { pack == PACK }

        override fun <T> readXml(
            pack: String,
            name: String,
            read: (XmlPullParser) -> T,
        ): T? {
            val file = (if (name == "appfilter") appFilter else drawableList) ?: return null
            if (name == "appfilter") reads++
            val stream = checkNotNull(javaClass.classLoader?.getResourceAsStream("iconpack/$file")) { "no $file" }
            return stream.use { read(Xml.newPullParser().apply { setInput(it, null) }) }
        }

        override fun drawable(
            pack: String,
            name: String,
            densityDpi: Int,
        ): Drawable? = drawables[name]?.invoke()

        /** Opaque in its top half only: the mask cuts the top half of an app's icon away. */
        private fun topHalf(): Drawable {
            val size = IconPackSource.DECORATED_SIZE
            val bitmap = createBitmap(size, size)
            for (y in 0 until size / 2) for (x in 0 until size) bitmap.setPixel(x, y, Color.BLACK)
            return BitmapDrawable(null, bitmap)
        }
    }

    private val pack = FakePack()
    private val source = IconPackSource(pack)
    private val mail = ComponentName("org.example.mail", "org.example.mail.Inbox")
    private val camera = ComponentName("org.example.camera", "org.example.camera.Main")

    private fun Drawable.colour(): Int = assertIs<ColorDrawable>(this).color

    @Test
    fun `appfilter is read with its components, backs, mask, front and scale`() {
        val filter = source.filter(PACK, 1)

        assertEquals(
            mapOf(
                "org.example.mail/org.example.mail.Inbox" to "mail",
                "org.example.maps/org.example.maps.Main" to "maps",
            ),
            filter.components,
            "the first line for a component wins; a class starting with a dot is in its package; broken lines go",
        )
        assertEquals(listOf("back_a", "back_b"), filter.backs)
        assertEquals("mask", filter.mask)
        assertEquals("upon", filter.upon)
        assertEquals(0.5f, filter.scale)
    }

    @Test
    fun `component names are read as packs write them`() {
        assertEquals("a.b/a.b.C", AppFilter.componentKey("ComponentInfo{a.b/a.b.C}"))
        assertEquals("a.b/a.b.C", AppFilter.componentKey(" ComponentInfo{a.b/.C} "))
        assertNull(AppFilter.componentKey("ComponentInfo{a.b}"))
        assertNull(AppFilter.componentKey("ComponentInfo{/a.b.C}"))
        assertNull(AppFilter.componentKey(null))
    }

    @Test
    fun `an app the pack draws gets the pack's icon, also when its main activity was renamed`() {
        assertEquals(Color.RED, source.icon(PACK, 1, mail, 420) { null }?.colour())
        val renamed = ComponentName("org.example.mail", "org.example.mail.NewInbox")
        assertEquals(Color.RED, source.icon(PACK, 1, renamed, 420) { null }?.colour())
    }

    @Test
    fun `an app the pack doesn't draw gets its own icon on the pack's back, cut by its mask`() {
        val icon = source.icon(PACK, 1, camera, 420) { ColorDrawable(Color.YELLOW) }

        val bitmap = assertIs<BitmapDrawable>(icon).bitmap
        val size = IconPackSource.DECORATED_SIZE
        assertEquals(size, bitmap.width)
        assertEquals(Color.BLUE, bitmap.getPixel(4, 4), "the back, all around the icon at half the size")
        assertEquals(Color.YELLOW, bitmap.getPixel(size / 2, size * 2 / 3), "the icon, below the mask's cut")
        assertEquals(Color.BLUE, bitmap.getPixel(size / 2, size / 3), "the mask cut the icon, not the back")
    }

    @Test
    fun `without a back or mask, an app the pack doesn't draw keeps its own icon as it is`() {
        pack.appFilter = "plain.xml"
        var asked = false

        assertNull(source.icon(PACK, 1, camera, 420) { ColorDrawable(Color.YELLOW).also { asked = true } })
        assertEquals(false, asked, "its own icon isn't even loaded")
        assertEquals(Color.RED, source.icon(PACK, 1, mail, 420) { null }?.colour())
    }

    @Test
    fun `appfilter is read once per pack version`() {
        source.filter(PACK, 1)
        source.icon(PACK, 1, mail, 420) { null }
        assertEquals(1, pack.reads)

        pack.appFilter = "plain.xml"
        val updated = source.filter(PACK, 2)

        assertEquals(2, pack.reads)
        assertTrue(updated.backs.isEmpty(), "the updated pack's file")
    }

    @Test
    fun `a pack without an appfilter or with a broken one gives every app its own icon`() {
        pack.appFilter = null
        assertNull(source.icon(PACK, 1, mail, 420) { ColorDrawable(Color.YELLOW) })

        pack.appFilter = "broken.xml"
        assertEquals(AppFilter(), source.filter(PACK, 3))
    }

    @Test
    fun `the icons to pick from list the app's own first, then all the pack has`() {
        assertEquals(listOf("mail", "camera", "maps"), source.drawables(PACK, 1, mail))
        assertEquals(listOf("camera", "mail", "maps"), source.drawables(PACK, 1, camera))
        // Without a drawable.xml, the icons of its appfilter.xml.
        pack.drawableList = null
        assertEquals(listOf("mail", "maps"), source.drawables(PACK, 1))
    }

    @Test
    fun `a picked icon is drawn at the size asked for`() {
        val picture = assertNotNull(source.picture(PACK, "maps", 420, 64))

        assertEquals(64, picture.width)
        assertEquals(Bitmap.Config.ARGB_8888, picture.config)
        assertEquals(Color.GREEN, picture.getPixel(32, 32))
        assertNull(source.picture(PACK, "gone", 420, 64))
    }

    @Test
    fun `installed packs and their version come from the host`() {
        assertEquals(listOf(IconPack(PACK, "Pixel pack")), source.installed())
        assertEquals(1L, source.version(PACK))
        assertNull(source.version("org.example.not.installed"))
    }

    private companion object {
        const val PACK = "org.example.pack"
    }
}

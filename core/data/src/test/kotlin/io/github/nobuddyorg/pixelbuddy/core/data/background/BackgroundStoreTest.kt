package io.github.nobuddyorg.pixelbuddy.core.data.background

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.ExifInterface
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundPicture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RetroPalette
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palette
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackgroundStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val store by lazy { BackgroundStore(folder.root) }

    /** Left half red, right half blue: shows where a crop took its middle from. */
    private fun picture(
        width: Int,
        height: Int,
    ): InputStream {
        val bitmap = createBitmap(width, height).apply { eraseColor(Color.RED) }
        Canvas(bitmap).drawRect(width / 2f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.BLUE })
        val bytes = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        return ByteArrayInputStream(bytes)
    }

    private fun imported(input: InputStream): String =
        assertIs<BackgroundStore.ImportResult.Imported>(store.import(input)).name

    @Test
    fun `a picture is kept as a jpeg of at most 2400 px, once under its hash`() {
        val name = imported(picture(4800, 1200))

        val stored = BitmapFactory.decodeFile(store.file(name).path)
        assertEquals(2400 to 600, stored.width to stored.height)
        assertTrue(BackgroundStore.isValidName(name))
        assertTrue(store.has(name))
        assertEquals(name, imported(picture(4800, 1200)))
        assertEquals(1, folder.root.listFiles()!!.size)
    }

    @Test
    fun `a photo taken in portrait is kept upright (#237)`() {
        // Landscape pixels that say they are to be turned a quarter clockwise.
        val photo = jpegWithOrientation(halfRedHalfBlue(80, 40), ExifInterface.ORIENTATION_ROTATE_90)

        val stored = BitmapFactory.decodeFile(store.file(imported(ByteArrayInputStream(photo))).path)

        assertEquals(40 to 80, stored.width to stored.height)
        assertTrue(isAbout(Color.RED, stored.getPixel(20, 10)))
        assertTrue(isAbout(Color.BLUE, stored.getPixel(20, 70)))
    }

    @Test
    fun `a small picture keeps its size`() {
        val name = imported(picture(300, 200))

        val stored = BitmapFactory.decodeFile(store.file(name).path)
        assertEquals(300 to 200, stored.width to stored.height)
    }

    @Test
    fun `what isn't a picture is unreadable and what is too big is refused`() {
        assertEquals(BackgroundStore.ImportResult.Unreadable, store.import(ByteArrayInputStream(ByteArray(100))))
        val huge =
            object : InputStream() {
                private var left = BackgroundStore.MAX_BYTES.toLong() + 1

                override fun read(): Int = if (left-- > 0) 0 else -1

                override fun read(
                    b: ByteArray,
                    off: Int,
                    len: Int,
                ): Int {
                    if (left <= 0) return -1
                    val n = minOf(len.toLong(), left).toInt()
                    left -= n
                    return n
                }
            }
        assertEquals(BackgroundStore.ImportResult.TooLarge, store.import(huge))
        assertEquals(
            0,
            folder.root
                .listFiles()
                .orEmpty()
                .size,
        )
    }

    @Test
    fun `a file's pictures may be smaller than picked ones`() {
        assertEquals(BackgroundStore.ImportResult.TooLarge, store.import(picture(101, 8), maxSide = 100))
        assertEquals(BackgroundStore.ImportResult.TooLarge, store.import(picture(8, 101), maxSide = 100))
        assertIs<BackgroundStore.ImportResult.Imported>(store.import(picture(100, 100), maxSide = 100))
    }

    @Test
    fun `a picture that can't be written is refused, like on full storage (#227)`() {
        // A file where the directory should be fails every write in it.
        val blocked = BackgroundStore(folder.newFile("backgrounds"))

        assertEquals(BackgroundStore.ImportResult.Unreadable, blocked.import(picture(50, 50)))
    }

    @Test
    fun `names that aren't a hash point nowhere`() {
        assertFalse(store.has("../settings"))
        assertFalse(store.has("a".repeat(64)))
        assertNull(store.render(BackgroundPicture(image = "../../x"), 100, 200))
        assertNull(store.render(BackgroundPicture(image = "a".repeat(64)), 100, 200))
        assertNull(store.render(BackgroundPicture(), 100, 200))
    }

    @Test
    fun `a picture is cropped to the middle in the screen's shape`() {
        val name = imported(picture(400, 200))

        val shown = assertNotNull(store.render(BackgroundPicture(image = name), 100, 200))

        assertEquals(100 to 200, shown.width to shown.height)
        // A tall middle of a wide picture: red on the left, blue on the right.
        assertEquals(Color.RED, shown.getPixel(10, 100).nearest())
        assertEquals(Color.BLUE, shown.getPixel(90, 100).nearest())
    }

    @Test
    fun `a retro picture has its chosen pixels across, in its palette`() {
        val name = imported(picture(400, 800))
        val retro = BackgroundPicture(image = name, retro = true, retroWidth = 48, retroPalette = RetroPalette.Pocket)

        val shown = assertNotNull(store.render(retro, 1080, 2160))

        assertEquals(48 to 96, shown.width to shown.height)
        val pocket = RetroPalette.Pocket.palette as Palette.Fixed
        val colours = IntArray(48 * 96).also { shown.getPixels(it, 0, 48, 0, 0, 48, 96) }.toSet()
        assertTrue(colours.all { it in pocket.colors.map { c -> c or (0xFF shl 24) } }, "$colours")
    }

    @Test
    fun `the last render is kept for the same values only`() {
        val name = imported(picture(400, 800))
        val picture = BackgroundPicture(image = name)
        assertNull(store.rendered(picture, 100, 200))

        val first = assertNotNull(store.render(picture, 100, 200))

        assertSame(first, store.rendered(picture, 100, 200))
        assertSame(first, store.render(picture, 100, 200))
        assertNull(store.rendered(picture.copy(retro = true), 100, 200))
        assertNull(store.rendered(picture, 200, 100))
    }

    @Test
    fun `only the picture in use is kept`() {
        val old = imported(picture(300, 200))
        val new = imported(picture(200, 300))
        store.render(BackgroundPicture(image = new), 100, 200)

        store.retain(new)

        assertFalse(store.has(old))
        assertTrue(store.has(new))
        assertNotNull(store.rendered(BackgroundPicture(image = new), 100, 200))

        store.retain(null)

        assertFalse(store.has(new))
        assertNull(store.rendered(BackgroundPicture(image = new), 100, 200))
    }

    @Test
    fun `pictures cartridges use are kept too`() {
        val home = imported(picture(300, 200))
        val cartridge = imported(picture(200, 300))

        store.retain(null, kept = setOf(cartridge))

        assertFalse(store.has(home))
        assertTrue(store.has(cartridge))
    }

    @Test
    fun `the choices of a file stay in their ranges`() {
        assertEquals(80, BackgroundPicture(dimPercent = 300).dim)
        assertEquals(0, BackgroundPicture(dimPercent = -5).dim)
        assertEquals(96, BackgroundPicture(retroWidth = 13).width)
        assertEquals(144, BackgroundPicture(retroWidth = 144).width)
    }

    /** JPEG blurs colours a little: red or blue, whichever is closer. */
    private fun Int.nearest(): Int = if (Color.red(this) > Color.blue(this)) Color.RED else Color.BLUE
}

package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppLabelTest {
    private val maps = AppKey("pkg.maps", "pkg.maps.Main", 0)
    private val bahn = AppKey("pkg.bahn", "pkg.bahn.Main", 0)

    @Test
    fun `names are kept on one line, trimmed and cut to the longest one home shows`() {
        assertEquals("Karten", AppLabel.clean("  Karten  "))
        assertEquals("Two lines", AppLabel.clean("Two\nlines"))
        assertEquals("Tab and bell", AppLabel.clean("Tab\tand\u0007bell"))
        assertEquals("a b", AppLabel.clean("a\r\n b"))
        assertEquals("x".repeat(AppLabel.MAX_LENGTH), AppLabel.clean("x".repeat(AppLabel.MAX_LENGTH + 5)))
        // Cut where it would end in a space: no space at the end.
        assertEquals("x".repeat(10), AppLabel.clean("x".repeat(10) + " ".repeat(AppLabel.MAX_LENGTH) + "y"))
        assertEquals("Café ☕", AppLabel.clean("Café ☕"))
    }

    @Test
    fun `an emoji at the cut isn't split in half`() {
        val name = "x".repeat(AppLabel.MAX_LENGTH - 1) + "🚆"

        val clean = AppLabel.clean(name)!!

        assertEquals("x".repeat(AppLabel.MAX_LENGTH - 1), clean)
        assertTrue(clean.none(Char::isSurrogate))
        assertEquals(
            "x".repeat(AppLabel.MAX_LENGTH - 2) + "🚆",
            AppLabel.clean("x".repeat(AppLabel.MAX_LENGTH - 2) + "🚆z"),
        )
    }

    @Test
    fun `half an emoji is dropped, also where nothing is cut`() {
        // 39 characters and an emoji: a field that keeps 40 keeps only its first half.
        val half = "x".repeat(AppLabel.MAX_LENGTH - 1) + "\uD83D"

        assertEquals("x".repeat(AppLabel.MAX_LENGTH - 1), AppLabel.clean(half))
        assertEquals("ab", AppLabel.clean("a\uD83Db"))
        assertEquals("Zug", AppLabel.clean("\uDE86 Zug \uD83D"))
        assertEquals("Zug 🚆", AppLabel.clean("Zug 🚆"))
    }

    @Test
    fun `blank names are none`() {
        assertNull(AppLabel.clean(""))
        assertNull(AppLabel.clean(" \n\t "))
    }

    @Test
    fun `an app gets one name, replaced by a new one and removed by a blank one`() {
        val renamed = Settings().withLabel(maps, " Karten ").withLabel(bahn, "Zug").withLabel(maps, "Navi")

        assertEquals(listOf(AppLabel(bahn, "Zug"), AppLabel(maps, "Navi")), renamed.labels)
        assertEquals(setOf(maps, bahn), renamed.appKeys)
        assertEquals(listOf(AppLabel(bahn, "Zug")), renamed.withLabel(maps, null).labels)
        assertEquals(listOf(AppLabel(bahn, "Zug")), renamed.withLabel(maps, "  ").labels)
        assertEquals(Settings(), Settings().withLabel(maps, null))
    }
}

package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.unit.dp
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailCurve
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailSize
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RailTest {
    private val entries = Rail.entries(setOf("A", "B", "M", "S", "#"))

    @Test
    fun `the rail has favorites, A to Z and other`() {
        assertEquals(28, Rail.KEYS.size)
        assertEquals(listOf("★", "A", "B"), Rail.KEYS.take(3))
        assertEquals(listOf("Z", "#"), Rail.KEYS.takeLast(2))
    }

    @Test
    fun `only letters with apps are active, favorites always`() {
        assertEquals(listOf("★", "A", "B", "M", "S", "#"), entries.filter { it.active }.map { it.key })
    }

    @Test
    fun `only letters with apps can be left out, # too while every app starts with a letter`() {
        val only = Rail.entries(setOf("A", "B", "M", "S", "#"), onlyWithApps = true)
        assertEquals(listOf("★", "A", "B", "M", "S", "#"), only.map { it.key })
        assertTrue(only.all { it.active })

        // No app outside A–Z, no #; ★ always stays, also without any app.
        assertEquals(listOf("★", "A", "S"), Rail.entries(setOf("A", "S"), onlyWithApps = true).map { it.key })
        assertEquals(listOf("★"), Rail.entries(emptySet(), onlyWithApps = true).map { it.key })
        // Off, every letter shows.
        assertEquals(Rail.KEYS, Rail.entries(setOf("A", "S")).map { it.key })
    }

    @Test
    fun `the groups get a square right below ★ or after #, where the list has them, never faded (#91)`() {
        assertEquals(GroupsOnRail.Top, GroupsOnRail.of(listOf("■", "A", "B")))
        assertEquals(GroupsOnRail.Bottom, GroupsOnRail.of(listOf("A", "B", "■")))
        // Sorted A–Z among the apps they have no section of their own; nor without groups or apps.
        assertEquals(GroupsOnRail.None, GroupsOnRail.of(listOf("A", "C", "S")))
        assertEquals(GroupsOnRail.None, GroupsOnRail.of(emptyList()))
        // Only groups, no other app: at the top.
        assertEquals(GroupsOnRail.Top, GroupsOnRail.of(listOf("■")))

        assertEquals(Rail.KEYS, Rail.keys())
        assertEquals(listOf("★", "■", "A"), Rail.keys(GroupsOnRail.Top).take(3))
        assertEquals(Rail.KEYS + "■", Rail.keys(GroupsOnRail.Bottom))
        val top = Rail.entries(setOf("■", "A"), groups = GroupsOnRail.Top)
        assertEquals(29, top.size)
        assertEquals(listOf("★", "■", "A"), top.filter { it.active }.map { it.key })
        // Also with only letters with apps, and whatever the sections say.
        assertEquals(
            listOf("★", "A", "■"),
            Rail.entries(setOf("A"), onlyWithApps = true, groups = GroupsOnRail.Bottom).map { it.key },
        )
        assertEquals(Rail.KEYS, Rail.entries(setOf("■", "A")).map { it.key })
    }

    @Test
    fun `positions map to equal cells and are clamped`() {
        // 28 cells of 10 px.
        assertEquals(0, Rail.indexAt(0f, 280f, 28))
        assertEquals(0, Rail.indexAt(9.9f, 280f, 28))
        assertEquals(1, Rail.indexAt(10f, 280f, 28))
        assertEquals(19, Rail.indexAt(195f, 280f, 28))
        assertEquals(27, Rail.indexAt(279f, 280f, 28))
        assertEquals(0, Rail.indexAt(-50f, 280f, 28))
        assertEquals(27, Rail.indexAt(5000f, 280f, 28))
        assertEquals(0, Rail.indexAt(10f, 0f, 28))
        assertEquals(0, Rail.indexAt(10f, 280f, 0))
    }

    @Test
    fun `inactive letters are skipped to the nearest active one`() {
        fun key(letter: String) = entries[Rail.nearestActive(Rail.KEYS.indexOf(letter), entries)!!].key

        assertEquals("S", key("S"))
        assertEquals("S", key("R"))
        assertEquals("S", key("T"))
        assertEquals("M", key("N"))
        // P is 3 from M and 3 from S: the one above wins.
        assertEquals("M", key("P"))
        assertEquals("#", key("Y"))
        assertEquals("B", key("C"))
    }

    @Test
    fun `without any active entry nothing is selected`() {
        val none = Rail.KEYS.map { RailEntry(it, active = false) }

        assertNull(Rail.nearestActive(5, none))
        assertNull(Rail.nearestActive(0, emptyList()))
    }

    @Test
    fun `the wave is stepped and flat with reduced motion`() {
        assertEquals(2f, Rail.waveScale(0))
        assertEquals(1.5f, Rail.waveScale(1))
        assertEquals(1.5f, Rail.waveScale(-1))
        assertEquals(1.25f, Rail.waveScale(-2))
        assertEquals(1f, Rail.waveScale(3))
        assertEquals(1f, Rail.waveScale(-20))
        assertTrue((-10..10).all { Rail.waveScale(it, reducedMotion = true) == 1f })
    }

    @Test
    fun `wherever the finger is, only the selected letter is at the largest size`() {
        // 28 cells of 10 px; the finger at every tenth of a cell, also on letters without apps (#113).
        (0 until 2800).map { it / 10f }.forEach { y ->
            val selected = Rail.nearestActive(Rail.indexAt(y, 280f, entries.size), entries)!!
            val scales = entries.indices.map { Rail.waveScale(it - selected) }

            assertEquals(1, scales.count { it == scales.max() }, "at $y: $scales")
            assertEquals(selected, scales.indexOf(scales.max()), "at $y")
            // Its neighbours step down from it, the same above and below.
            if (selected in 2 until entries.size - 2) {
                assertEquals(scales[selected - 1], scales[selected + 1])
                assertTrue(scales[selected - 2] < scales[selected - 1])
            }
        }
    }

    @Test
    fun `the letters reach half into the back strip, their centres at least 30 dp from the edge`() {
        // 3-button navigation: no strip, the letters' centres 30 dp from the edge, like Niagara's.
        assertEquals(10.dp, Rail.lettersInset(0.dp))
        assertEquals(10.dp, Rail.lettersInset(20.dp))
        assertEquals(30.dp, Rail.lettersInset(0.dp) + Rail.WIDTH / 2)
        // Gesture navigation: the letters' centres on the strip's inner edge (#112).
        assertEquals(10.dp, Rail.lettersInset(30.dp))
        assertEquals(28.dp, Rail.lettersInset(48.dp))
        assertEquals(Rail.WIDTH / 2, 48.dp - Rail.lettersInset(48.dp))
    }

    // The block of letters, low on the rail

    /**
     * A rail 1872 px tall, as on the S24 below the header: 1683 px for the block between gaps of 8 dp and 64 dp, 1830
     * px with the bottom gap down to 8 dp too. The letters are at least 33 px, Small.
     */
    private fun block(
        count: Int = 28,
        letterPx: Int = 55,
        height: Int = 1872,
    ) = Rail.block(height = height, count = count, letterPx = letterPx, minLetterPx = 33, topGap = 21, bottomGap = 168)

    @Test
    fun `the entries sit one letter size apart, so the capitals nearly touch`() {
        // 5 px per font pixel: capitals 40 px tall, 55 px apart.
        val block = block()

        assertEquals(RailBlock(top = 1872 - 168 - 28 * 55, pitch = 55, count = 28, letterPx = 55), block)
        assertEquals(28 * 55, block.height)
        // Fewer entries keep the pitch: the block is only shorter.
        assertEquals(55, block(count = 12).pitch)
        assertEquals(1872 - 168 - 12 * 55, block(count = 12).top)
    }

    @Test
    fun `the block ends a gap above the rail's end, wherever its top is`() {
        listOf(1, 6, 20, 28).forEach { count ->
            val block = block(count = count)
            assertEquals(1872 - 168, block.top + block.height, "$count entries")
        }
        // The space above is free: on a tall rail the block doesn't stretch.
        val tall = block(height = 4000)
        assertEquals(55, tall.pitch)
        assertEquals(4000 - 168, tall.top + tall.height)
    }

    @Test
    fun `a block too tall for its place first moves its entries closer, down to touching`() {
        // 6 px per font pixel: 28 entries of 66 px would be 1848 px; 1683 px leave 60 px each, more than touching (a
        // capital and its shadow, 54 px). The block still ends 168 px above the rail's end.
        val closer = block(letterPx = 66)

        assertEquals(RailBlock(top = 1872 - 168 - 28 * 60, pitch = 60, count = 28, letterPx = 66), closer)
        assertEquals(1872 - 168, closer.top + closer.height)
    }

    @Test
    fun `then it moves down into the bottom gap, and only then the letters shrink`() {
        // 7 px per font pixel: touching (63 px) is 1764 px, too tall for 1683 px but not for 1830; the block starts
        // at the top gap and ends 87 px above the rail's end, its letters as big as asked.
        val lower = block(letterPx = 77)

        assertEquals(RailBlock(top = 21, pitch = 63, count = 28, letterPx = 77), lower)
        assertEquals(1872 - 87, lower.top + lower.height)
        // 8 px per font pixel: touching (72 px) is 2016 px, too tall even so; the letters shrink to 7 px per pixel.
        assertEquals(RailBlock(top = 21, pitch = 63, count = 28, letterPx = 77), block(letterPx = 88))
    }

    @Test
    fun `below the clock on the S24 every size step keeps a size of its own`() {
        // Small, Medium, Large and Extra large: 3, 5, 6 and 7 px per font pixel.
        val sizes = RailSize.entries.map { Rail.letterPx(it.sp, 2.625f, 1f) }

        assertEquals(listOf(33, 55, 66, 77), sizes)
        assertEquals(sizes, sizes.map { block(letterPx = it).letterPx })
    }

    @Test
    fun `each size step snaps to a size of its own from 400 to 640 dpi`() {
        listOf(2.5f, 2.625f, 2.75f, 3f, 3.5f, 4f).forEach { density ->
            val sizes = RailSize.entries.map { Rail.letterPx(it.sp, density, 1f) }
            assertEquals(sizes.distinct(), sizes, "at $density")
        }
    }

    @Test
    fun `on a short rail the letters keep a readable size and overlap a little instead`() {
        // The S24 held sideways: 613 px below the header, 571 px between the top gap and as much at the end. 20 px
        // apart, the letters stay at 33 px (Small, the old rail's size) and overlap by a few px, like on the old rail.
        assertEquals(RailBlock(top = 21, pitch = 20, count = 28, letterPx = 33), block(height = 613))
        assertEquals(RailBlock(top = 21, pitch = 20, count = 28, letterPx = 33), block(height = 613, letterPx = 77))
        // Letters asked for smaller stay as small as asked.
        assertEquals(22, block(height = 613, letterPx = 22).letterPx)
        // Never past the top gap: on a tiny rail the entries are as close as it takes, at least a px apart.
        val tiny = block(height = 42 + 28 * 5)
        assertEquals(33, tiny.letterPx)
        assertEquals(5, tiny.pitch)
        assertEquals(21, tiny.top)
        assertEquals(1, block(height = 0).pitch)
        assertEquals(0, block(height = 0).top)
    }

    @Test
    fun `the groups' square is an entry like a letter, also where the block must fit (#91)`() {
        // On the S24 it adds one pitch to the block, which still ends above ▲ Search.
        assertEquals(RailBlock(top = 1872 - 168 - 29 * 55, pitch = 55, count = 29, letterPx = 55), block(count = 29))
        // Held sideways, the entries move a px closer than the 28 letters; the letters keep their readable size.
        assertEquals(RailBlock(top = 21, pitch = 19, count = 29, letterPx = 33), block(count = 29, height = 613))
    }

    @Test
    fun `without entries the block is empty`() {
        val empty = block(count = 0)

        assertEquals(0, empty.height)
        assertEquals(1872 - 168, empty.top)
    }

    @Test
    fun `the letters are as big as other pixel text of their size, on the font's grid`() {
        // The S24: 20 sp are 52.5 px, 55 on the grid; 12 sp (Small, the old Medium) 33.
        assertEquals(55, Rail.letterPx(20f, 2.625f, 1f))
        assertEquals(33, Rail.letterPx(12f, 2.625f, 1f))
        assertEquals(110, Rail.letterPx(20f, 2.625f, 2f))
        assertEquals(11, Rail.letterPx(1f, 2.625f, 1f))
    }

    @Test
    fun `a drag past the block stays on its first or last entry`() {
        val block = block()

        assertEquals(0, Rail.indexAt(-300f, block.height.toFloat(), block.count))
        assertEquals(0, Rail.indexAt(54f, block.height.toFloat(), block.count))
        assertEquals(1, Rail.indexAt(55f, block.height.toFloat(), block.count))
        assertEquals(27, Rail.indexAt(block.height + 300f, block.height.toFloat(), block.count))
    }

    @Test
    fun `each step of the wave moves the letters one and a half letters left`() {
        assertEquals(82.5f, Rail.waveShift(55))
        assertEquals(49.5f, Rail.waveShift(33))
    }

    @Test
    fun `the rail bends towards the finger in a smooth curve of whole steps`() {
        assertEquals(60f, Rail.bend(0f, pull = 60f, step = 2f))
        // Less further away, the same above and below, nothing from 6 letters on.
        val curve = (0..6).map { Rail.bend(it.toFloat(), pull = 60f, step = 2f) }
        assertEquals(curve.sortedDescending(), curve)
        assertEquals(curve, (0..6).map { Rail.bend(-it.toFloat(), pull = 60f, step = 2f) })
        assertEquals(0f, Rail.bend(6f, pull = 60f, step = 2f))
        assertTrue(curve.all { it % 2f == 0f })
        // No pull, no bend; without a step it isn't rounded.
        assertEquals(0f, Rail.bend(0f, pull = 0f, step = 2f))
        assertEquals(45f, Rail.bend(2f, pull = 60f, step = 0f), 0.01f)
    }

    @Test
    fun `a stronger curve takes fewer letters along, and none bends without one (#386)`() {
        fun bends(curve: RailCurve) = (0..12).map { Rail.bend(it.toFloat(), pull = 60f, step = 2f, curve.cells) }

        assertEquals((0..12).map { Rail.bend(it.toFloat(), pull = 60f, step = 2f) }, bends(RailCurve.Medium))
        // As far at the finger, whatever the curve.
        assertEquals(listOf(60f, 60f, 60f), (RailCurve.entries - RailCurve.Off).map { bends(it)[0] })
        assertEquals(listOf(9, 6, 4), (RailCurve.entries - RailCurve.Off).map { c -> bends(c).count { it > 0f } })
        assertTrue(bends(RailCurve.Off).all { it == 0f })
    }

    @Test
    fun `a touch beside the letters is a scrub once it moves up or down, sideways goes to Back`() {
        fun move(
            dx: Float,
            dy: Float,
        ) = Rail.edgeMove(dx, dy, slop = 8f)

        // Within the slop it hasn't decided.
        assertNull(move(0f, 5f))
        assertNull(move(3f, 3f))
        assertNull(move(-8f, 8f))
        assertEquals(EdgeMove.Scrub, move(0f, 9f))
        assertEquals(EdgeMove.Scrub, move(0f, -9f))
        assertEquals(EdgeMove.Sideways, move(9f, 0f))
        assertEquals(EdgeMove.Sideways, move(-9f, 3f))
        assertEquals(EdgeMove.Sideways, move(-20f, 12f))
        // A tie counts as up or down: the rail wins it.
        assertEquals(EdgeMove.Scrub, move(9f, 9f))
        assertEquals(EdgeMove.Scrub, move(-12f, -20f))
    }

    @Test
    fun `the rail marks the letter picked while its section is on screen, else the section at the top (#254)`() {
        val starts = linkedMapOf("A" to 0, "B" to 5, "M" to 9, "S" to 20)
        // Picked and on screen: it stays, even with B's start further up.
        assertEquals("M", Rail.visibleSection(starts, "M", { 6 }) { it in 6..12 })
        // Scrolled away: the last section starting at or above the top row.
        assertEquals("B", Rail.visibleSection(starts, "M", { 6 }) { it in 6..8 })
        assertEquals("S", Rail.visibleSection(starts, "A", { 22 }) { it in 22..30 })
        // Above every section, nothing to mark but the letter picked.
        assertEquals("★", Rail.visibleSection(mapOf("A" to 3), "★", { 0 }) { it in 0..2 })
    }

    @Test
    fun `each view selects its rail entry, the search none (#254)`() {
        assertEquals(Rail.FAVORITES, HomeView.Favorites.railSelection { error("not read on the favorites") })
        assertEquals("M", HomeView.AllApps.railSelection { "M" })
        assertEquals("", HomeView.Search.railSelection { error("not read in the search") })
    }
}

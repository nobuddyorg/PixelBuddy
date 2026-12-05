package io.github.nobuddyorg.pixelbuddy.core.data.settings

import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PetSettingsTest {
    @Test
    fun `the name shows on one line, trimmed and cut to fit the bubble`() {
        assertEquals("Pixel", PetSettings(name = "  Pixel ").displayName)
        assertEquals("Mo Mo", PetSettings(name = "Mo\nMo").displayName)
        assertEquals("Tab bell", PetSettings(name = "Tab\t\u0007bell").displayName)
        assertEquals("x".repeat(PetSettings.MAX_NAME), PetSettings(name = "x".repeat(20)).displayName)
        assertEquals("Café ☕", PetSettings(name = "Café ☕").displayName)
    }

    @Test
    fun `an emoji at the cut isn't split in half`() {
        val name = "x".repeat(PetSettings.MAX_NAME - 1) + "🐱"

        assertEquals("x".repeat(PetSettings.MAX_NAME - 1), PetSettings(name = name).displayName)
        assertEquals("x".repeat(PetSettings.MAX_NAME - 2) + "🐱", PetSettings.clean("x".repeat(10) + "🐱z"))
    }

    @Test
    fun `no name, or only spaces, is none`() {
        assertNull(PetSettings().displayName)
        assertNull(PetSettings(name = " \n\t ").displayName)
    }

    @Test
    fun `the pet shows only while the pixel world is on too`() {
        assertFalse(PetSettings().shownIn(WorldSettings()))
        assertTrue(PetSettings(enabled = true).shownIn(WorldSettings()))
        // The world's one switch hides it, and keeps it on for when the world comes back (#101).
        assertFalse(PetSettings(enabled = true).shownIn(WorldSettings(enabled = false)))
    }

    @Test
    fun `where it stands and how big it is are as always until changed, and reset together`() {
        val usual = PetSettings()
        assertEquals(PetSide.Start, usual.side)
        assertEquals(PetScale.Normal, usual.size)
        assertEquals(48, usual.size.dp)
        assertFalse(usual.placed)
        assertNull(usual.startEdge)
        assertNull(usual.endEdge)

        val placed =
            usual.copy(
                side = PetSide.End,
                size = PetScale.Large,
                liftDp = 6,
                startEdgeDp = 40,
                endEdgeDp = 8,
                name = "Mo",
            )
        assertTrue(placed.placed)
        listOf(
            usual.copy(side = PetSide.End),
            usual.copy(size = PetScale.Small),
            usual.copy(liftDp = -2),
            usual.copy(startEdgeDp = 0),
            usual.copy(endEdgeDp = 0),
        ).forEach { assertTrue(it.placed, "$it") }
        // Only where it stands and its size: its name stays.
        assertEquals(usual.copy(name = "Mo"), placed.withUsualPlace())
    }

    @Test
    fun `values out of range from a file count as the nearest`() {
        val wild = PetSettings(liftDp = 500, startEdgeDp = -3, endEdgeDp = 9_000)
        assertEquals(PetSettings.MAX_LIFT, wild.lift)
        assertEquals(PetSettings.MIN_LIFT, PetSettings(liftDp = -500).lift)
        assertEquals(0, wild.startEdge)
        assertEquals(PetSettings.MAX_EDGE, wild.endEdge)
        // Dizzy from 20 minutes unless chosen otherwise, 10 minutes to an hour.
        assertEquals(Duration.ofMinutes(20), PetSettings().dizzyAfter)
        assertEquals(Duration.ofMinutes(10), PetSettings(dizzyAfterMinutes = 0).dizzyAfter)
        assertEquals(Duration.ofHours(1), PetSettings(dizzyAfterMinutes = 300).dizzyAfter)
        // The sizes grow in whole steps.
        assertEquals(listOf(36, 48, 72), PetScale.entries.map { it.dp })
    }
}

package io.github.nobuddyorg.pixelbuddy.core.data.settings

import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How strongly home's background shows (#346): full until chosen, never gone, and kept in the settings file. */
class BackgroundStrengthTest {
    private val serializer = SettingsSerializer()

    @Test
    fun `full strength by default, as before`() {
        assertEquals(100, Appearance().backgroundStrength)
        assertEquals(1f, Appearance().backgroundShare)
    }

    @Test
    fun `an older file reads at full strength`() {
        val file = """{"version": 1, "appearance": {"sky": "Forest", "backdrop": "PirateIsland"}}"""

        val read = runBlocking { serializer.readFrom(file.byteInputStream()) }.appearance

        assertEquals(Appearance.FULL_STRENGTH, read.backgroundStrength)
        assertEquals(1f, read.backgroundShare)
    }

    @Test
    fun `the share follows the slider from full down to a quarter`() {
        assertEquals(1f, Appearance(backgroundStrength = 100).backgroundShare)
        assertEquals(0.75f, Appearance(backgroundStrength = 75).backgroundShare, 0.001f)
        assertEquals(0.5f, Appearance(backgroundStrength = 50).backgroundShare, 0.001f)
        assertEquals(0.25f, Appearance(backgroundStrength = 25).backgroundShare, 0.001f)
        // Steps of 5 %: 16 of them, the faintest still a quarter of the background.
        val steps = Appearance.BACKGROUND_STRENGTH step Appearance.STRENGTH_STEP
        assertEquals(16, steps.count())
        assertEquals(25, steps.first())
    }

    @Test
    fun `a damaged or hand-edited file can't make the background vanish or stronger than full`() {
        assertEquals(0.25f, Appearance(backgroundStrength = 0).backgroundShare, 0.001f)
        assertEquals(0.25f, Appearance(backgroundStrength = -40).backgroundShare, 0.001f)
        assertEquals(1f, Appearance(backgroundStrength = 250).backgroundShare)
    }

    @Test
    fun `the strength is kept in the settings file`() {
        val settings = Settings(appearance = Appearance(backgroundStrength = 40))

        val file = ByteArrayOutputStream().also { runBlocking { serializer.writeTo(settings, it) } }.toByteArray()
        val read = runBlocking { serializer.readFrom(file.inputStream()) }

        assertEquals(settings.appearance, read.appearance)
        assertTrue("\"backgroundStrength\":40" in file.decodeToString())
    }
}

package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RetroLevelTest {
    @Test
    fun `a new phone is retro`() {
        assertEquals(RetroLevel.Retro, RetroLevel.of(Settings()))
        // The scanlines are an extra the retro level leaves as they are.
        assertEquals(
            RetroLevel.Retro,
            RetroLevel.of(Settings(appearance = Appearance(scanlines = true))),
        )
    }

    @Test
    fun `clean turns everything retro off, also the moving sky and the pet`() {
        val busy =
            Settings(
                appearance =
                    Appearance(
                        scanlines = true,
                        movingSky = MovingSkySettings(MovingSkyMode.Lively),
                        background = BackgroundPicture(image = "a".repeat(64), retro = true),
                    ),
                iconStyle = IconStyleSetting.of(IconPreset.Pocket),
                pet = PetSettings(enabled = true, name = "Pixel"),
            )

        val clean = RetroLevel.Clean.applyTo(busy)

        with(clean.appearance) {
            assertEquals(AppFont.Phone, font)
            assertEquals(ClockStyle.Slim, clockStyle)
            assertEquals(SymbolStyle.Smooth, symbols)
            assertEquals(Corners.Round, corners)
            assertFalse(dithering)
            assertFalse(scanlines)
            assertFalse(background.retro)
            assertEquals("a".repeat(64), background.image)
            assertEquals(MovingSkyMode.Off, movingSky.mode)
        }
        assertTrue(clean.iconStyle.style.original)
        assertEquals(PetSettings(enabled = false, name = "Pixel"), clean.pet)
        assertEquals(RetroLevel.Clean, RetroLevel.of(clean))
    }

    @Test
    fun `mixed keeps pixel icons and clock with the phone's font`() {
        val mixed = RetroLevel.Mixed.applyTo(RetroLevel.Clean.applyTo(Settings()))

        assertEquals(AppFont.Phone, mixed.appearance.font)
        assertEquals(ClockStyle.Pixel, mixed.appearance.clockStyle)
        assertEquals(SymbolStyle.Pixel, mixed.appearance.symbols)
        assertEquals(Corners.Square, mixed.appearance.corners)
        assertTrue(mixed.appearance.dithering)
        assertEquals(IconStyleSetting(), mixed.iconStyle)
        assertEquals(RetroLevel.Mixed, RetroLevel.of(mixed))
    }

    @Test
    fun `retro keeps a pixel or neon style of its own and makes a picture retro`() {
        val neon = IconStyleSetting.of(IconPreset.NeonLines)
        val settings =
            Settings(
                appearance = Appearance(font = AppFont.Phone, background = BackgroundPicture(image = "b".repeat(64))),
                iconStyle = neon,
            )

        val retro = RetroLevel.Retro.applyTo(settings)

        assertEquals(neon, retro.iconStyle)
        assertEquals(AppFont.Pixel, retro.appearance.font)
        assertTrue(retro.appearance.background.retro)
    }

    @Test
    fun `a change of its own after a level is an own mix`() {
        val clean = RetroLevel.Clean.applyTo(Settings())

        assertNull(RetroLevel.of(clean.copy(appearance = clean.appearance.copy(clockStyle = ClockStyle.Analog))))
        // Settings no level touches don't matter.
        assertEquals(
            RetroLevel.Clean,
            RetroLevel.of(clean.copy(appearance = clean.appearance.copy(accent = Accent.Pink))),
        )
    }
}

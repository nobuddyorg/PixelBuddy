package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The icon pack is where icons come from, not how they look (#267): changing the look keeps it. */
class IconPackSettingsTest {
    private val pack = "org.example.pack"
    private val app = AppKey("org.example", "org.example.Main", 0)

    @Test
    fun `none until chosen`() {
        assertNull(Settings().iconStyle.iconPack)
        assertNull(IconStyles().lookFor(app).pack)
    }

    @Test
    fun `another preset or an edited style keeps the pack`() {
        val style = IconStyleSetting.of(IconPreset.Pocket).copy(iconPack = pack)

        assertEquals(pack, style.withPreset(IconPreset.NeonLines).iconPack)
        assertEquals(IconPreset.NeonLines.name, style.withPreset(IconPreset.NeonLines).preset)
        assertEquals(pack, style.edited { it.copy(grid = 16) }.iconPack)
    }

    @Test
    fun `how retro keeps the pack`() {
        val settings = Settings(iconStyle = IconStyleSetting.of(IconPreset.Pocket).copy(iconPack = pack))

        RetroLevel.entries.forEach { level -> assertEquals(pack, level.applyTo(settings).iconStyle.iconPack, "$level") }
        assertEquals(RetroLevel.Clean, RetroLevel.of(RetroLevel.Clean.applyTo(settings)))
    }

    @Test
    fun `icons look for the pack of all icons, an app's own icon for its own`() {
        val own = IconOverride(app, IconStyleSetting.of(IconPreset.Mono).copy(iconPack = "org.example.other"))
        val styles = IconStyles(IconPreset.Pocket.style, mapOf(app to own.look), pack)

        assertEquals("org.example.other", styles.lookFor(app).pack)
        assertEquals(pack, styles.lookFor(AppKey("org.example.b", "org.example.b.Main", 0)).pack)
    }
}

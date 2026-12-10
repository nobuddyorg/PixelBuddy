package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset

/**
 * "How retro?": one tap for the whole look. Each level sets the font, the clock, the battery and weather symbols, the icons, the sky's dithering, the
 * scanlines and how an own background picture shows; [Clean] also stops the moving sky and the pet. Every choice can
 * be changed afterwards on its own page, and then no level matches any more ([of] is null): an own mix. Not stored:
 * the settings it sets are.
 */
enum class RetroLevel {
    /** All pixels: the pixel font and clock, pixel icons, dithering, a retro background picture. */
    Retro,

    /** Pixel clock, symbols and icons, the rest smooth: the phone's font, no scanlines, the background picture as it is. */
    Mixed,

    /**
     * Nothing retro: the phone's font, a slim clock, smooth symbols, round corners, the original icons, smooth
     * gradients, a still sky, no pet.
     */
    Clean,
    ;

    /** [settings] at this level. Per-app icons stay; a pixel or neon style of all icons stays unless [Clean]. */
    fun applyTo(settings: Settings): Settings {
        val appearance = settings.appearance
        val picture = appearance.background
        val keepsPixels = this != Clean
        val icons =
            when {
                // The icon pack stays (#267): it is where the icons come from, not how retro they look.
                keepsPixels && settings.iconStyle.style.original -> settings.iconStyle.withPreset(IconPreset.Default)

                !keepsPixels && !settings.iconStyle.style.original -> settings.iconStyle.withPreset(IconPreset.Original)

                else -> settings.iconStyle
            }
        val changed =
            appearance.copy(
                font = if (this == Retro) AppFont.Pixel else AppFont.Phone,
                clockStyle = if (keepsPixels) ClockStyle.Pixel else ClockStyle.Slim,
                symbols = if (keepsPixels) SymbolStyle.Pixel else SymbolStyle.Smooth,
                corners = if (keepsPixels) Corners.Square else Corners.Round,
                dithering = keepsPixels,
                // Retro leaves the scanlines as they are: an extra, off on a new phone.
                scanlines = if (this == Retro) appearance.scanlines else false,
                background = if (picture.image != null) picture.copy(retro = this == Retro) else picture,
                movingSky =
                    if (keepsPixels) {
                        appearance.movingSky
                    } else {
                        appearance.movingSky.copy(
                            mode = MovingSkyMode.Off,
                        )
                    },
            )
        return settings.copy(
            appearance = changed,
            iconStyle = icons,
            pet = if (keepsPixels) settings.pet else settings.pet.copy(enabled = false),
        )
    }

    companion object {
        /** The level [settings] are at, or null for an own mix. A new phone is [Retro]. */
        fun of(settings: Settings): RetroLevel? = entries.firstOrNull { it.applyTo(settings) == settings }
    }
}

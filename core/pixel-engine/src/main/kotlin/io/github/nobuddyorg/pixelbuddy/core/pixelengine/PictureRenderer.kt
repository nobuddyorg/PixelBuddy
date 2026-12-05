package io.github.nobuddyorg.pixelbuddy.core.pixelengine

/**
 * Makes a picture retro, e.g. a background of the user's own: few colours from a [Palette], with ordered dithering if
 * wanted. The picture comes already scaled down to its pixels, so each one is a big pixel on screen. Deterministic and
 * side-effect free, like the [PixelEngine].
 */
public object PictureRenderer {
    /** [small] in [palette], dithered if [dithering]; transparency is dropped, a background is opaque. */
    public fun render(
        small: PixelImage,
        palette: Palette,
        dithering: Boolean,
    ): PixelImage {
        val opaque =
            PixelImage(small.width, small.height, IntArray(small.pixels.size) { Argb.opaque(small.pixels[it]) })
        return PixelEngine.applyPalette(opaque, IconStyle(palette = palette, dithering = dithering))
    }
}

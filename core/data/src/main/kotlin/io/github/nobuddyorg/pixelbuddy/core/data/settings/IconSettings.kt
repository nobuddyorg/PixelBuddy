package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.cleanName
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.NeonStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.OriginalShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palette
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palettes
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline.OutlineColours
import kotlinx.serialization.Serializable
import java.time.Duration
import kotlin.math.roundToInt

// Icon styles, their own pictures and the icons of single apps (#257).

/**
 * An icon style: a [preset], or the user's own [custom] style made from one in the editor (#13), shown as
 * "Custom (based on [preset])"; drawn from the icons of an [iconPack] if one is chosen (#267).
 */
@Serializable
data class IconStyleSetting(
    /** [IconPreset] name. Unknown names (from a newer version) fall back to the default. */
    val preset: String = IconPreset.Default.name,
    val custom: CustomIconStyle? = null,
    /**
     * The package of an installed icon pack whose icons are drawn in this style instead of the apps' own (#267); null
     * for the apps' own icons, as before. A pack that isn't installed (any more) also gives the apps' own icons.
     */
    val iconPack: String? = null,
) {
    /** The preset, or the one the custom style is based on. */
    val basePreset: IconPreset
        get() = IconPreset.entries.firstOrNull { it.name == preset } ?: IconPreset.Default

    val style: IconStyle
        get() = custom?.toStyle() ?: basePreset.style

    /** This style changed by [change]; a preset becomes a custom style based on it. The icon pack stays. */
    fun edited(change: (CustomIconStyle) -> CustomIconStyle): IconStyleSetting =
        copy(preset = basePreset.name, custom = change(custom ?: CustomIconStyle.from(style)))

    /** [preset] instead of this style; the icon pack stays, as it is where the icons come from, not how they look. */
    fun withPreset(preset: IconPreset): IconStyleSetting = of(preset).copy(iconPack = iconPack)

    companion object {
        fun of(preset: IconPreset): IconStyleSetting = IconStyleSetting(preset.name)
    }
}

/**
 * Every parameter the icon editor offers. Values from a damaged or newer file are brought into range by
 * [toStyle], so they can never stop icons from rendering.
 */
@Serializable
data class CustomIconStyle(
    val grid: Int = 24,
    val palette: PaletteChoice = PaletteChoice.Adaptive,
    /** Colours of an adaptive palette, shades of the mono one; see [PaletteChoice.colorRange]. */
    val colors: Int = 16,
    /** 0 keeps the averaged original colours, 1 uses the palette's. */
    val intensity: Float = 1f,
    val dithering: Boolean = false,
    val outline: Boolean = false,
    val outlineColor: Int = IconStyle.DEFAULT_OUTLINE,
    /** On a rounded square plate (masked) or free-standing. */
    val masked: Boolean = true,
    /** Neon outlines (#29) instead of pixel art; the pixel values above are kept for switching back. */
    val neon: NeonSetting? = null,
    /** The app's own icon as it is, instead of pixel art or neon; their values are kept for switching back. */
    val original: Boolean = false,
    /** The outline of the original icons. */
    val originalShape: OriginalIconShape = OriginalIconShape.Phone,
    /** Original icons in one colour, like Android's themed icons. */
    val originalThemed: Boolean = false,
) {
    fun toStyle(): IconStyle =
        IconStyle(
            grid = grid.takeIf { it in IconStyle.GRIDS } ?: IconStyle().grid,
            palette = palette.toPalette(colors),
            intensity = intensity.takeUnless { it.isNaN() }?.coerceIn(0f, 1f) ?: 1f,
            dithering = dithering,
            outline = outline,
            outlineColor = outlineColor or OPAQUE,
            shape = if (masked) IconShape.Masked else IconShape.FreeStanding,
            neon = neon?.toStyle(),
            original = original,
            originalShape = originalShape.shape,
            themed = originalThemed,
        )

    companion object {
        private const val OPAQUE = 0xFF shl 24

        /** The editor's view of [style]; palettes the editor doesn't offer become adaptive ones. */
        fun from(style: IconStyle): CustomIconStyle {
            val (choice, colors) =
                when (val palette = style.palette) {
                    is Palette.Adaptive -> {
                        PaletteChoice.Adaptive to palette.colors
                    }

                    Palette.Original -> {
                        PaletteChoice.Original to 16
                    }

                    is Palette.MonochromeTint -> {
                        PaletteChoice.Mono to palette.shades
                    }

                    is Palette.Fixed -> {
                        (
                            PaletteChoice.entries.firstOrNull { it.fixed == palette }
                                ?: PaletteChoice.Adaptive
                        ) to
                            16
                    }
                }
            return CustomIconStyle(
                grid = style.grid,
                palette = choice,
                colors = colors,
                intensity = style.intensity,
                dithering = style.dithering,
                outline = style.outline,
                outlineColor = style.outlineColor,
                masked = style.shape == IconShape.Masked,
                neon = style.neon?.let(NeonSetting::from),
                original = style.original,
                originalShape = OriginalIconShape.entries.first { it.shape == style.originalShape },
                originalThemed = style.themed,
            )
        }
    }
}

/** The editor's neon outline options (#29). */
@Serializable
data class NeonSetting(
    val colours: NeonColours = NeonColours.Sampled,
    val glow: Boolean = true,
    val pixelated: Boolean = false,
) {
    fun toStyle(): NeonStyle = NeonStyle(colours.mode, glow, pixelated)

    companion object {
        fun from(style: NeonStyle): NeonSetting =
            NeonSetting(NeonColours.entries.first { it.mode == style.colours }, style.glow, style.pixelated)
    }
}

/** The outline of original icons. Stored in the settings: don't rename. */
@Serializable
enum class OriginalIconShape(
    internal val shape: OriginalShape,
) {
    Phone(OriginalShape.Phone),
    Circle(OriginalShape.Circle),
    Squircle(OriginalShape.Squircle),
    Rounded(OriginalShape.Rounded),
    Square(OriginalShape.Square),
}

/** Where neon strokes get their colours. Stored in the settings: don't rename. */
@Serializable
enum class NeonColours(
    internal val mode: OutlineColours,
) {
    /** Taken from the icon along each stroke. */
    Sampled(OutlineColours.Sampled),

    /** A sweep through the icon's main colours. */
    Sweep(OutlineColours.Sweep),

    /** The icon's dominant colour. */
    Single(OutlineColours.Single),
}

/** The palettes the icon editor offers. */
@Serializable
enum class PaletteChoice(
    internal val fixed: Palette.Fixed? = null,
    /** How many colours can be chosen, or null if the palette has fixed colours. */
    val colorRange: IntRange? = null,
) {
    Adaptive(colorRange = 2..32),
    Original,
    Retro16(Palettes.Retro16),
    Pocket(Palettes.Pocket),
    Neon(Palettes.Neon),
    Mono(colorRange = 2..16),
    ;

    fun toPalette(colors: Int): Palette =
        when (this) {
            Adaptive -> Palette.Adaptive(colors.coerceIn(colorRange!!))
            Original -> Palette.Original
            Mono -> Palette.MonochromeTint(MONO_TINT, colors.coerceIn(colorRange!!))
            else -> fixed!!
        }

    private companion object {
        /** The light text colour, like the Mono preset. */
        const val MONO_TINT = 0xFFF2EEFF.toInt()
    }
}

/**
 * What an icon looks like, apart from the app: a style and where the picture comes from. For all icons (#13) only
 * the [style] counts; an app's own icon (#14) can also use another [layer] or an imported [image].
 */
@Serializable
data class IconChoice(
    val style: IconStyleSetting = IconStyleSetting(),
    /** Part of the app's icon to draw; not used with an [image]. */
    val layer: IconLayer = IconLayer.Full,
    /** An imported picture drawn instead of the app's icon, by its SHA-256 (see [CustomIconStore]). */
    val image: String? = null,
)

/** One app's own icon (#14); everything else uses [Settings.iconStyle]. */
@Serializable
data class IconOverride(
    val app: AppKey,
    val style: IconStyleSetting = IconStyleSetting(),
    val layer: IconLayer = IconLayer.Full,
    val image: String? = null,
) {
    val choice: IconChoice get() = IconChoice(style, layer, image)

    /** How the icon is drawn; an image that isn't a valid file name is ignored. */
    val look: IconLook
        get() = IconLook(style.style, layer, image?.takeIf(CustomIconStore::isValidName), style.iconPack)

    companion object {
        fun of(
            app: AppKey,
            choice: IconChoice,
        ): IconOverride = IconOverride(app, choice.style, choice.layer, choice.image)
    }
}

/**
 * How one icon is drawn: the pixel [style], from the app icon's [layer] or an imported [image]; the icon comes from
 * the icon [pack] (#267, its package) where it has one, unless there is an [image].
 */
data class IconLook(
    val style: IconStyle,
    val layer: IconLayer = IconLayer.Full,
    val image: String? = null,
    val pack: String? = null,
)

/** The icons these settings draw. */
val Settings.iconStyles: IconStyles
    get() = IconStyles(iconStyle.style, iconOverrides.associate { it.app to it.look }, iconStyle.iconPack)

/** Icons to draw: the global style and icon [pack] (#267), and per-app overrides, which win. */
data class IconStyles(
    val default: IconStyle = IconPreset.Default.style,
    val overrides: Map<AppKey, IconLook> = emptyMap(),
    val pack: String? = null,
) {
    fun lookFor(app: AppKey): IconLook = overrides[app] ?: IconLook(default, pack = pack)

    fun styleFor(app: AppKey): IconStyle = lookFor(app).style
}

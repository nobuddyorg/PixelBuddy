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
import java.time.LocalDate
import kotlin.math.roundToInt

// How home looks: the appearance, its advanced sizes, the sky, the clock and the background picture (#257).

/** Home look (#12). Colours are ARGB values, so this module needs no UI library. */
@Serializable
data class Appearance(
    val clockFormat: ClockFormat = ClockFormat.System,
    /** 1-pixel drop shadow under the clock. */
    val clockShadow: Boolean = true,
    /** The next alarm under the date, from 12 hours before it rings (#272); off until chosen. */
    val nextAlarm: Boolean = false,
    /** Where the clock and the lines under it sit: left, centred or right. */
    val clockPosition: ClockPosition = ClockPosition.Start,
    val clockSize: SizeStep = SizeStep.Medium,
    /** Size of the text on home (app names, info line), on top of the system font size. */
    val textSize: SizeStep = SizeStep.Medium,
    /** Size of the app icons on home. */
    val iconSize: IconSize = IconSize.Medium,
    /** Size of the lines under the clock (date, battery, weather, next event, media), apart from the text size. */
    val infoSize: SizeStep = SizeStep.Medium,
    /** Names next to the favorites on home; without them only the icons show. */
    val favoriteLabels: Boolean = true,
    /** Where the last started app shows with the favorites (#69), unless it is one; off until chosen. */
    val lastApp: LastAppPlacement = LastAppPlacement.Off,
    /**
     * The outline around the last started app's icon on home, also when it is a favorite, and the colour of its
     * "Last used" mark (#93); only while [lastApp] isn't off. Red by default, as it is easy to spot.
     */
    val lastAppOutline: LastAppOutline = LastAppOutline.Red,
    /** The outline's corners: rounded like the pixel icons' plate, or square (#112). */
    val lastAppOutlineShape: LastAppOutlineShape = LastAppOutlineShape.Rounded,
    /** Size of the letters on the alphabet rail, apart from the text size. */
    val railSize: RailSize = RailSize.Medium,
    /** The alphabet rail's letters show only while it is touched. */
    val railOnlyWhileTouched: Boolean = false,
    /** The alphabet rail leaves out letters without apps, like Niagara's; off: they show faded, as before. */
    val railOnlyLettersWithApps: Boolean = false,
    /** How the alphabet rail's letters bow out around the finger (#386). */
    val railCurve: RailCurve = RailCurve.Medium,
    /** How far the letters keep from the finger on the rail, in dp (#386); read it through [look]. */
    val railDistanceDp: Int = HomeLook.RAIL_DISTANCE_DP,
    val accent: Accent = Accent.Orange,
    /** Faint CRT scanlines over the sky. */
    val scanlines: Boolean = false,
    val sky: Sky = Sky.Dusk,
    /** The sky follows the sun instead (#28): night, dawn, day and dusk from local sunrise and sunset. */
    val skyFollowsSun: Boolean = false,
    /** While it follows the sun: four changes a day (night, dawn, day, dusk) or eight, with blends between. */
    val skySteps: SkySteps = SkySteps.Eight,
    /** While it follows the sun: an almost black night. */
    val darkNights: Boolean = false,
    /** Dithered bands (pixel look) or a smooth gradient. */
    val dithering: Boolean = true,
    /** Sets the sky as wallpaper again whenever it changes; off until chosen. */
    val wallpaperSync: WallpaperSync = WallpaperSync.Off,
    /** Pixel clouds, stars, the moon and more moving over the sky on home (#81); off until chosen. Never the wallpaper. */
    val movingSky: MovingSkySettings = MovingSkySettings(),
    /** The font on home and in the settings: the pixel font, or the phone's own for a less retro look. */
    val font: AppFont = AppFont.Pixel,
    /** A picture of your own instead of the sky on home, as it is or made retro; none until chosen. */
    val background: BackgroundPicture = BackgroundPicture(),
    /**
     * How strongly home's whole background shows, in percent (#346): the sky, its world, the moving sky, a picture or
     * the phone's wallpaper, faded below 100 toward the sky's darkest color; the wallpaper set from the sky too. Full
     * until chosen. Only read through [backgroundShare], which keeps it in [BACKGROUND_STRENGTH].
     */
    val backgroundStrength: Int = FULL_STRENGTH,
    /**
     * A retro world over the sky (#303), moving as the moving sky does; none until chosen. Part of the sky: on home
     * while it shows the sky, and on the wallpaper.
     */
    val backdrop: Backdrop = Backdrop.None,
    /**
     * World of the day (#329): instead of [backdrop], home and the wallpaper show another of the worlds each day,
     * switching at local midnight ([backdropOn]); off until chosen.
     */
    val backdropOfTheDay: Boolean = false,
    /**
     * The worlds left out of the world of the day (#329), by name: the ones left out rather than the ones taking part,
     * so a world a newer version adds takes part by itself. Names, not [Backdrop]s: a world from a newer version must
     * not make the whole file unreadable, and is kept as it is. See [backdropsOfTheDay].
     */
    val backdropsLeftOut: List<String> = emptyList(),
    /** How home's big clock looks: pixel digits, slim digits in the phone's font, or analog. */
    val clockStyle: ClockStyle = ClockStyle.Pixel,
    /** How home's battery and weather symbols look: whole pixels or smooth. */
    val symbols: SymbolStyle = SymbolStyle.Pixel,
    /** Square corners (pixel look) or round ones, on menus, dialogs, fields, buttons, dots and frames. */
    val corners: Corners = Corners.Square,
    /** Exact sizes, spacing and colours (#110); none set until chosen, so the steps above decide. */
    val advanced: AdvancedLook = AdvancedLook(),
) {
    /**
     * The worlds taking part in the world of the day (#329): every world but those [backdropsLeftOut], in their order;
     * all of them if a file left every one out, as at least one always takes part.
     */
    val backdropsOfTheDay: List<Backdrop>
        get() = Backdrop.worlds.filter { it.name !in backdropsLeftOut }.ifEmpty { Backdrop.worlds }

    /** The world home shows on [day] (#329): [backdrop], or with [backdropOfTheDay] that day's of [backdropsOfTheDay]. */
    fun backdropOn(day: LocalDate): Backdrop =
        if (backdropOfTheDay) Backdrop.ofTheDay(day, backdropsOfTheDay) else backdrop

    /**
     * With [world] taking part in the world of the day or left out (#329). The last world taking part stays: then
     * this is returned as it is.
     */
    fun withBackdropOfTheDay(
        world: Backdrop,
        takesPart: Boolean,
    ): Appearance {
        val others = backdropsLeftOut.filter { it != world.name }
        val leftOut = if (takesPart) others else others + world.name
        return if (Backdrop.worlds.all { it.name in leftOut }) this else copy(backdropsLeftOut = leftOut)
    }

    /** With the picture [image] as home's background, its other choices kept from the one before. */
    fun withBackground(image: String): Appearance =
        copy(background = background.copy(image = image, phoneWallpaper = false))

    /**
     * With home's background from [source] (#266). The phone's wallpaper drops a picture (it is deleted once nothing
     * names it) and the [wallpaperSync] onto the home screen, which would replace the wallpaper home shows. A
     * [BackgroundSource.Picture] is chosen with [withBackground] once there is one.
     */
    fun withBackgroundSource(source: BackgroundSource): Appearance =
        when (source) {
            BackgroundSource.Sky -> copy(background = background.copy(image = null, phoneWallpaper = false))
            BackgroundSource.Picture -> copy(background = background.copy(phoneWallpaper = false))
            BackgroundSource.PhoneWallpaper -> copy(background = background.copy(image = null, phoneWallpaper = true))
        }.withAllowedSync()

    /**
     * [wallpaperSync] as it may run with this background (#266): while home shows the phone's wallpaper, never onto
     * the home screen, so [WallpaperSync.Home] is off and [WallpaperSync.Both] only the lock screen.
     */
    val allowedWallpaperSync: WallpaperSync get() = wallpaperSync.allowedWith(background)

    /** This with [wallpaperSync] as [allowedWallpaperSync] says. */
    fun withAllowedSync(): Appearance = copy(wallpaperSync = allowedWallpaperSync)

    /**
     * The share of home's background that shows (#346), from 1 (full, as before) down to the faintest step: a damaged
     * or hand-edited file can't make the background vanish.
     */
    val backgroundShare: Float
        get() = backgroundStrength.coerceIn(BACKGROUND_STRENGTH) / 100f

    /** What home is drawn with: the [advanced] values where set, else the steps and defaults. */
    val look: HomeLook
        get() =
            HomeLook(
                clockHeightDp = advanced.clockHeightDp.within(AdvancedLook.CLOCK_HEIGHT_DP) ?: clockSize.clockHeightDp,
                textScale =
                    advanced.textSp.within(AdvancedLook.TEXT_SP)?.let { it / HomeLook.BODY_SP } ?: textSize.scale,
                infoScale =
                    advanced.infoSp.within(AdvancedLook.INFO_SP)?.let { it / HomeLook.SMALL_SP } ?: infoSize.scale,
                iconDp = advanced.iconDp.within(AdvancedLook.ICON_DP) ?: iconSize.dp,
                railSp = advanced.railSp.within(AdvancedLook.RAIL_SP)?.toFloat() ?: railSize.sp,
                railDistanceDp = railDistanceDp.coerceIn(HomeLook.RAIL_DISTANCE),
                sideMarginDp = advanced.sideMarginDp.within(AdvancedLook.SIDE_MARGIN_DP) ?: HomeLook.SIDE_MARGIN_DP,
                rowGapDp = advanced.rowGapDp.within(AdvancedLook.ROW_GAP_DP) ?: HomeLook.ROW_GAP_DP,
                iconGapDp = advanced.iconGapDp.within(AdvancedLook.ICON_GAP_DP) ?: HomeLook.ICON_GAP_DP,
                headerTopDp = advanced.headerTopDp.within(AdvancedLook.HEADER_TOP_DP) ?: HomeLook.HEADER_TOP_DP,
                headerBottomDp =
                    advanced.headerBottomDp.within(AdvancedLook.HEADER_BOTTOM_DP) ?: HomeLook.HEADER_BOTTOM_DP,
                textArgb = (advanced.textColour ?: TextColour.White).argb,
                secondaryArgb = (advanced.secondaryColour ?: TextColour.Grey).argb,
                clockArgb = (advanced.clockColour ?: advanced.textColour ?: TextColour.White).argb,
                clockGapDp = advanced.clockGapDp.within(AdvancedLook.CLOCK_GAP_DP),
                cartridgeGapTopDp = advanced.cartridgeGapTopDp.within(AdvancedLook.CARTRIDGE_GAP_DP),
                cartridgeGapBottomDp = advanced.cartridgeGapBottomDp.within(AdvancedLook.CARTRIDGE_GAP_DP),
            )

    companion object {
        /** The background at full strength, as before #346. */
        const val FULL_STRENGTH: Int = 100

        /**
         * The background's strength in percent (#346): from full down to a quarter, where the sky's gradient and a
         * world still show, so the background never vanishes.
         */
        val BACKGROUND_STRENGTH: IntRange = 25..FULL_STRENGTH

        /** The background strength slider's step in percent. */
        const val STRENGTH_STEP: Int = 5
    }
}

/** A value from the file, brought into [range]: a damaged or hand-edited file can't make home unusable. */
internal fun Int?.within(range: IntRange): Int? = this?.coerceIn(range)

/**
 * Exact values for whoever wants more than the steps (#110), on Settings → Advanced. Each one replaces its size step
 * or default; null follows them, so nothing changes until a value is set. Sizes are what they say: [textSp] is the
 * size of the app names (other text on home in proportion), [infoSp] that of the lines under the clock. Only read
 * through [Appearance.look], which keeps every value in its range: touch targets stay 48 dp, nothing goes off
 * screen. One property per value, not a map: a value a newer version adds is just ignored here.
 */
@Serializable
data class AdvancedLook(
    val clockHeightDp: Int? = null,
    val textSp: Int? = null,
    val infoSp: Int? = null,
    val iconDp: Int? = null,
    val railSp: Int? = null,
    /** Space at the left and right of home, the search and the list of all apps. */
    val sideMarginDp: Int? = null,
    /** Space between two app rows. */
    val rowGapDp: Int? = null,
    /** Space between an icon and its name. */
    val iconGapDp: Int? = null,
    /** Space above the clock, below the status bar; the moving sky's moon lives there (#81). */
    val headerTopDp: Int? = null,
    /** Space between the lines under the clock and the favorites. */
    val headerBottomDp: Int? = null,
    val textColour: TextColour? = null,
    /** The colour of the quieter text: artists, hints, AM/PM. */
    val secondaryColour: TextColour? = null,
    /** Null: the clock has the [textColour]. */
    val clockColour: TextColour? = null,
    /**
     * Space between the clock and the date as it shows: from the clock's bottom to the top of the date's letters.
     * Null: the date's touch target right under the clock.
     */
    val clockGapDp: Int? = null,
    /**
     * Space above the cartridge slot (#102) as it shows: from the date's letters to the cartridge. Null: its touch
     * target right under the date.
     */
    val cartridgeGapTopDp: Int? = null,
    /**
     * Space below the cartridge slot as it shows: from the cartridge to the letters of the line below it, or to the
     * favorites. The media controls keep their own space above. Null: its touch target right above them.
     */
    val cartridgeGapBottomDp: Int? = null,
) {
    /** How many values are set, for the settings' summary. */
    val count: Int
        get() =
            listOf(
                clockHeightDp,
                textSp,
                infoSp,
                iconDp,
                railSp,
                sideMarginDp,
                rowGapDp,
                iconGapDp,
                headerTopDp,
                headerBottomDp,
                textColour,
                secondaryColour,
                clockColour,
                clockGapDp,
                cartridgeGapTopDp,
                cartridgeGapBottomDp,
            ).count { it != null }

    companion object {
        /** Up to where the clock still fits a phone's width; wider, its pixels shrink to fit. */
        val CLOCK_HEIGHT_DP: IntRange = 32..128

        /** Names stay on one line next to their icon, and the badges after them still fit. */
        val TEXT_SP: IntRange = 12..32
        val INFO_SP: IntRange = 8..24

        /** Sizes the icon pipeline draws crisply; rows stay 48 dp touch targets with the smallest. */
        val ICON_DP: IntRange = 24..80

        /**
         * Up to letters larger than the largest step. The rail always fits: where its letters don't, they move lower,
         * closer together and then shrink.
         */
        val RAIL_SP: IntRange = 8..32

        /** Never at the very edge (where gesture navigation's Back starts), never squeezing the names. */
        val SIDE_MARGIN_DP: IntRange = 8..64
        val ROW_GAP_DP: IntRange = 0..32
        val ICON_GAP_DP: IntRange = 4..40

        /** At least the moon's 11 sky pixels (1.5 dp each, rounded up to whole pixels), so it never covers the clock. */
        val HEADER_TOP_DP: IntRange = 24..120
        val HEADER_BOTTOM_DP: IntRange = 0..64
        val CLOCK_GAP_DP: IntRange = 0..64
        val CARTRIDGE_GAP_DP: IntRange = 0..64
    }
}

/**
 * Colours for the text on home (#110). Light enough to be readable on the dark sky and on the text's drop shadow
 * (4.5:1), like the defaults [White] (text) and [Grey] (the quieter text). Paler than the [Accent] of the same name:
 * the rail's letter under the finger, the armed search and the matched letters show only in the accent, so they would
 * vanish in text of the same colour. Stored in the settings by name: don't rename, the values may change.
 */
@Serializable
enum class TextColour(
    val argb: Int,
) {
    White(0xFFF2EEFF.toInt()),
    Grey(0xFFB4ADCF.toInt()),
    Cream(0xFFFFF1C9.toInt()),
    Yellow(0xFFFFE680.toInt()),
    Peach(0xFFFFB38A.toInt()),
    Pink(0xFFFF9FCB.toInt()),
    Lavender(0xFFCFC0FF.toInt()),
    Cyan(0xFFA5F0E6.toInt()),
    Green(0xFFB4F4BC.toInt()),
}

/**
 * What home is drawn with (#110): the exact values where set, else the size steps and the defaults. Not stored; see
 * [Appearance.look].
 */
data class HomeLook(
    val clockHeightDp: Int = SizeStep.Medium.clockHeightDp,
    /** Factor for the text on home, on top of the phone's font size. */
    val textScale: Float = SizeStep.Medium.scale,
    /** Factor for the lines under the clock, apart from [textScale]. */
    val infoScale: Float = SizeStep.Medium.scale,
    val iconDp: Int = IconSize.Medium.dp,
    val railSp: Float = RailSize.Medium.sp,
    val railDistanceDp: Int = RAIL_DISTANCE_DP,
    val sideMarginDp: Int = SIDE_MARGIN_DP,
    val rowGapDp: Int = ROW_GAP_DP,
    val iconGapDp: Int = ICON_GAP_DP,
    val headerTopDp: Int = HEADER_TOP_DP,
    val headerBottomDp: Int = HEADER_BOTTOM_DP,
    val textArgb: Int = TextColour.White.argb,
    val secondaryArgb: Int = TextColour.Grey.argb,
    val clockArgb: Int = TextColour.White.argb,
    /** From the clock to the date's letters, as it shows; null: the date's touch target right under the clock. */
    val clockGapDp: Int? = null,
    /** From the date's letters to the cartridge slot, as it shows; null: its touch target right under the date. */
    val cartridgeGapTopDp: Int? = null,
    /** From the cartridge slot to what follows, as it shows; null: its touch target right above it. */
    val cartridgeGapBottomDp: Int? = null,
) {
    /** The size of the app names in sp, before the phone's font size; the other text on home is in proportion. */
    val textSp: Int get() = (textScale * BODY_SP).roundToInt()

    /** The size of the lines under the clock in sp, before the phone's font size. */
    val infoSp: Int get() = (infoScale * SMALL_SP).roundToInt()

    companion object {
        /** How far the rail's letters keep from the finger (#386), as before there was a choice. */
        const val RAIL_DISTANCE_DP: Int = 12

        /** Up to as far as the letters go anyway when the finger moves into the list: there the bubble still fits. */
        val RAIL_DISTANCE: IntRange = 0..72

        /** The size of the app names and of the lines under the clock at 100 %, as in the design system's PixelText. */
        const val BODY_SP: Float = 20f
        const val SMALL_SP: Float = 14f

        /** Home's spacing without exact values, in dp. */
        const val SIDE_MARGIN_DP: Int = 32
        const val ROW_GAP_DP: Int = 8
        const val ICON_GAP_DP: Int = 16
        const val HEADER_TOP_DP: Int = 32
        const val HEADER_BOTTOM_DP: Int = 16
    }
}

/**
 * The retro worlds over the sky (#303), each inspired by the levels of a classic game genre, none a copy of a game.
 * Stored in the settings by name: don't rename. A world a newer version adds reads as [None] here.
 */
@Serializable
enum class Backdrop {
    /** Only the sky and its gradient, as before. */
    None,

    /** A bay at night with palms, a tavern, a jetty and a ship (#304). */
    PirateIsland,

    /** A crooked cartoon land where a tentacle peeks out (#305). */
    TentacleCartoon,

    /** Rooftops on a rainy night with a detective's office window and a neon sign (#306). */
    NoirCity,

    /** A mansion on a hill with bare trees, gravestones and fog (#307). */
    HauntedMansion,

    /** Layers of trees as in a jump-and-run's first level: vines, a big moon or the sun through the leaves (#308). */
    Forest,

    /** A rock face as in a cave level: a gate, rails with a mine cart, lanterns on posts and a forge (#309). */
    Mine,

    /** A castle ruin as in a last level: jagged peaks over a glowing lava lake, embers and a far dragon (#310). */
    LavaCastle,

    /** A sunken city as in an underwater level: pillars, arches, seaweed, light shafts, bubbles and fish (#311). */
    SunkenCity,

    /** Dunes as in a desert level: curved crests, three pyramids, a camp fire, heat haze, blowing sand and a sandworm (#312). */
    Desert,

    /** A road to the horizon as in a retro racer: a glowing grid, a striped sun, palms and mountains, tail lights (#313). */
    SynthwaveHighway,

    /** Deep space as in a space shooter: layers of stars, a ringed planet, asteroids, a nebula and a passing saucer (#314). */
    Space,

    /** A walled city of the old tales: houses, a palace with onion domes, lanterns and a genie's lamp (#328). */
    ArabianNights,

    /** A mushroom land as in a bright platformer: round hills, giant spotted toadstools, a golden block (#327). */
    MushroomLand,
    ;

    companion object {
        /** Every world, without [None]: what the world of the day goes through (#329). */
        val worlds: List<Backdrop> = entries - None

        /**
         * The world of [day] among [worlds] (#329), from the local date alone: the same all day, also after a
         * restart. The days go in rounds of as many days as there are worlds, each round through every one of them
         * once in its own shuffled order, so none is skipped; where a round would start with the world the round
         * before ended with, its first two swap, so none shows twice in a row. With two worlds they take turns.
         */
        fun <T> ofTheDay(
            day: LocalDate,
            worlds: List<T>,
        ): T {
            require(worlds.isNotEmpty()) { "no worlds" }
            val count = worlds.size.toLong()
            val epochDay = day.toEpochDay()
            val place = epochDay.mod(count).toInt()
            if (worlds.size <= 2) return worlds[place]
            val round = epochDay.floorDiv(count)
            val order = shuffled(worlds, round)
            if (order.first() == shuffled(worlds, round - 1).last()) {
                order[0] = order[1].also { order[1] = order[0] }
            }
            return order[place]
        }

        /**
         * [worlds] in the order of [round]: a Fisher-Yates shuffle with SplitMix64 seeded by the round. Its own
         * generator, not kotlin.random's, whose sequence may change with a Kotlin update and with it the day's world.
         */
        private fun <T> shuffled(
            worlds: List<T>,
            round: Long,
        ): MutableList<T> {
            val order = worlds.toMutableList()
            var state = round
            for (i in order.lastIndex downTo 1) {
                state += GOLDEN_GAMMA
                var z = state
                z = (z xor (z ushr 30)) * MIX_1
                z = (z xor (z ushr 27)) * MIX_2
                z = z xor (z ushr 31)
                val j = z.mod((i + 1).toLong()).toInt()
                order[i] = order[j].also { order[j] = order[i] }
            }
            return order
        }

        // SplitMix64's constants (Steele, Lea and Flood, 2014), as in java.util.SplittableRandom.
        private const val GOLDEN_GAMMA: Long = -0x61c8864680b583ebL
        private const val MIX_1: Long = -0x40a7b892e31b1a47L
        private const val MIX_2: Long = -0x6b2fb644ecceee15L
    }
}

/** How often a sky that follows the sun changes a day. Stored in the settings: don't rename. */
@Serializable
enum class SkySteps { Four, Eight }

/**
 * The moving sky on home (#81). One switch per group of elements, not a set: a group a newer version adds would make
 * a set unreadable here, an unknown property is just ignored. The groups are on, so the [mode] alone decides what
 * shows until some are turned off.
 */
@Serializable
data class MovingSkySettings(
    val mode: MovingSkyMode = MovingSkyMode.Off,
    val speed: MovingSkySpeed = MovingSkySpeed.Normal,
    /** Drifting clouds; more and greyer when the weather is cloudy. */
    val clouds: Boolean = true,
    /**
     * The moon in its phase and twinkling stars; while [MovingSkyMode.Lively], also shooting stars, a satellite and
     * now and then an aurora.
     */
    val nightSky: Boolean = true,
    /** While [MovingSkyMode.Lively]: a flock of birds by day, and now and then a balloon, a blimp or a paper plane. */
    val birds: Boolean = true,
    /** While [MovingSkyMode.Lively]: a rare saucer at night. */
    val ufo: Boolean = true,
    /** While [MovingSkyMode.Lively]: rain, snow, lightning, fog and a rainbow, from the weather on home if it is on. */
    val weatherEffects: Boolean = true,
    /** While [MovingSkyMode.Lively]: leaves in autumn, snowflakes in winter, fireflies on summer evenings. */
    val seasons: Boolean = true,
)

/** How much moves in the sky on home (#81). Stored in the settings: don't rename. */
@Serializable
enum class MovingSkyMode {
    Off,

    /** Clouds, stars and the moon only. */
    Calm,

    /** More clouds, livelier stars, shooting stars and a satellite, and only here birds, a UFO, weather and seasons. */
    Lively,
}

/** How fast the moving sky moves (#81): a step takes twice as long when [Slow]. Stored in the settings: don't rename. */
@Serializable
enum class MovingSkySpeed { Slow, Normal }

/** Where the sky is kept as wallpaper. Stored in the settings: don't rename. */
@Serializable
enum class WallpaperSync { Off, Home, Lock, Both }

/**
 * This sync as it may run with [background] (#266): while home shows the phone's wallpaper, the sky never goes onto
 * the home screen, or PixelBuddy would replace the wallpaper it is meant to show. The lock screen can stay.
 */
fun WallpaperSync.allowedWith(background: BackgroundPicture): WallpaperSync =
    when {
        !background.phoneWallpaper -> this
        this == WallpaperSync.Home -> WallpaperSync.Off
        this == WallpaperSync.Both -> WallpaperSync.Lock
        else -> this
    }

@Serializable
enum class ClockFormat {
    System,
    TwelveHour,
    TwentyFourHour,
    ;

    /** Whether the clock shows 24 hours with this format, [system] being the phone's choice. */
    fun is24Hour(system: Boolean): Boolean =
        when (this) {
            System -> system
            TwelveHour -> false
            TwentyFourHour -> true
        }
}

/** Where the clock sits on home. Stored in the settings: don't rename. */
@Serializable
enum class ClockPosition { Start, Center, End }

@Serializable
enum class SizeStep(
    /** Factor for text sizes. */
    val scale: Float,
    /** Height of the big clock in dp. */
    val clockHeightDp: Int,
) {
    ExtraSmall(0.7f, 48),
    Small(0.85f, 56),
    Medium(1f, 72),
    Large(1.2f, 96),
}

/** Size of the app icons on home. Stored in the settings: don't rename. */
@Serializable
enum class IconSize(
    val dp: Int,
) {
    Small(36),
    Medium(48),
    Large(56),
}

/** Where the last started app shows on home. Stored in the settings: don't rename. */
@Serializable
enum class LastAppPlacement { Off, Top, Bottom }

/**
 * Colours of the outline that marks the last started app (#93); with [Off] only the words "Last used" mark it, in the
 * accent colour. All are readable on the dark sky and on the text shadow. Stored in the settings: don't rename.
 */
@Serializable
enum class LastAppOutline(
    /** ARGB, or null for no outline. */
    val argb: Int?,
) {
    Off(null),
    Red(0xFFFF4D5E.toInt()),
    Yellow(0xFFFFD23F.toInt()),
    Cyan(0xFF4FD6E8.toInt()),
    White(0xFFF2EEFF.toInt()),
}

/**
 * The corners of the last started app's outline (#112): [Rounded] runs parallel to the pixel-rounded plate of the
 * icons, [Square] is the plain frame of #93. Stored in the settings: don't rename.
 */
@Serializable
enum class LastAppOutlineShape { Rounded, Square }

/**
 * Size of the alphabet rail's letters, in sp. [Medium] is about as big as Niagara's letters: capitals of about 15 dp in
 * the pixel font (8 of its 11 pixels); [Small] is what [Medium] was before. From 400 to 640 dpi the steps are at
 * least a font pixel apart, so each looks different once snapped to the font's grid, and [ExtraLarge] still fits the
 * 28 letters below the clock on a Galaxy S24. Stored in the settings by name: don't rename, the values may change.
 */
@Serializable
enum class RailSize(
    val sp: Float,
) {
    Small(12f),
    Medium(20f),
    Large(25f),
    ExtraLarge(30f),
}

/**
 * How the alphabet rail's letters bow out around the finger (#386): up to [cells] letters above and below it make room,
 * so with fewer the bow is tighter. [Medium] is what it was before there was a choice; with [Off] the letters only
 * grow. Stored in the settings by name: don't rename, the values may change.
 */
@Serializable
enum class RailCurve(
    val cells: Float,
) {
    Off(0f),
    Gentle(9f),
    Medium(6f),
    Strong(3.5f),
}

/** Accent colours: section letters, highlights, buttons. All readable on the dark sky. */
@Serializable
enum class Accent(
    val argb: Int,
) {
    Orange(0xFFFF8A3D.toInt()),
    Pink(0xFFFF6FAE.toInt()),
    Yellow(0xFFFFD23F.toInt()),
    Green(0xFF7CE38B.toInt()),
    Cyan(0xFF4FD6E8.toInt()),
    Lavender(0xFFB69CFF.toInt()),
}

/**
 * Sky gradients, top to bottom. The top stays dark for the clock; the bottom is no brighter than the default's
 * orange, so the light text stays readable.
 */
@Serializable
enum class Sky(
    vararg val stops: Int,
) {
    Dusk(0xFF141833.toInt(), 0xFF3D2A6B.toInt(), 0xFFB4506A.toInt(), 0xFFFF8A3D.toInt()),
    Night(0xFF0B0E24.toInt(), 0xFF1B2150.toInt(), 0xFF2E3A7A.toInt(), 0xFF4A5BA8.toInt()),
    Dawn(0xFF1E2A5A.toInt(), 0xFF5B4B8A.toInt(), 0xFFC46A8A.toInt(), 0xFFE8865A.toInt()),
    Forest(0xFF0E1A14.toInt(), 0xFF1F3B2A.toInt(), 0xFF3E6B3F.toInt(), 0xFF6E9A4A.toInt()),
    Ocean(0xFF08142B.toInt(), 0xFF0F3057.toInt(), 0xFF1F6F8B.toInt(), 0xFF3FA0A0.toInt()),
    Mono(0xFF101014.toInt(), 0xFF26262E.toInt(), 0xFF44444F.toInt(), 0xFF6A6A78.toInt()),
}

/** How home's big clock looks. Stored in the settings: don't rename. */
@Serializable
enum class ClockStyle {
    /** Digits of whole pixels. */
    Pixel,

    /** Slim digits in the phone's own font. */
    Slim,

    /** A minimal analog clock. */
    Analog,
}

/** How home's battery and weather symbols look. Stored in the settings: don't rename. */
@Serializable
enum class SymbolStyle {
    /** Pixel art: an HP bar and pixel weather. */
    Pixel,

    /** Smooth shapes, like the phone's own. */
    Smooth,
}

/** The corners of menus, dialogs, fields, buttons, dots and frames. Stored in the settings: don't rename. */
@Serializable
enum class Corners {
    /** Square, as pixel art has them. */
    Square,

    /** Round, for a less retro look. */
    Round,
}

/** The font of PixelBuddy's text. */
@Serializable
enum class AppFont {
    /** Departure Mono, crisp on the pixel grid. */
    Pixel,

    /** The phone's own font, smooth. */
    Phone,
}

/**
 * A picture of the user's own as home's background, instead of the sky. [image] is its name in the background store:
 * it stays on this phone, never in a backup or an export, so another phone shows its sky. Drawn [dim] percent darker,
 * so the text on it stays readable, and, made [retro], with [width] big pixels across in [palette]'s few colours.
 * With [phoneWallpaper] (#266) home shows the phone's own wallpaper instead, live ones too, also darkened.
 */
@Serializable
data class BackgroundPicture(
    val image: String? = null,
    val dimPercent: Int = DEFAULT_DIM,
    val retro: Boolean = false,
    val retroWidth: Int = DEFAULT_WIDTH,
    val retroPalette: RetroPalette = RetroPalette.Own,
    val retroDithering: Boolean = true,
    /**
     * Home shows the phone's wallpaper behind its window (#266); off until chosen. It wins over an [image]. PixelBuddy
     * can't read the wallpaper's pixels, so it can't be made retro: only darkened, and the scanlines go over it.
     */
    val phoneWallpaper: Boolean = false,
) {
    /** Where home's background comes from. */
    val source: BackgroundSource
        get() =
            when {
                phoneWallpaper -> BackgroundSource.PhoneWallpaper
                image != null -> BackgroundSource.Picture
                else -> BackgroundSource.Sky
            }

    /**
     * [dimPercent] within [DIM]: a file can hold anything. The phone's wallpaper is always a little darker
     * ([WALLPAPER_DIM]): the text and the system bars' icons on home are light, and a wallpaper can be white.
     */
    val dim: Int get() = dimPercent.coerceIn(if (phoneWallpaper) WALLPAPER_DIM else DIM)

    /** [retroWidth] if it is one of [WIDTHS], else the default. */
    val width: Int get() = retroWidth.takeIf { it in WIDTHS } ?: DEFAULT_WIDTH

    companion object {
        val DIM: IntRange = 0..80

        /** How much darker the phone's wallpaper is drawn (#266): never not at all. */
        val WALLPAPER_DIM: IntRange = 20..80
        const val DEFAULT_DIM: Int = 30
        val WIDTHS: List<Int> = listOf(48, 72, 96, 144, 192)
        const val DEFAULT_WIDTH: Int = 96
    }
}

/** Where home's background comes from (#266). Not stored: [BackgroundPicture] holds it. */
enum class BackgroundSource {
    /** The dithered sky, PixelBuddy's own look. */
    Sky,

    /** A picture of the user's own, kept in the background store. */
    Picture,

    /** The phone's wallpaper, shown through home's window. */
    PhoneWallpaper,
}

/** The colours of a retro background picture. */
@Serializable
enum class RetroPalette(
    val palette: Palette,
) {
    /** 16 colours picked from the picture itself. */
    Own(Palette.Adaptive(16)),

    /** PixelBuddy's 16-colour retro palette. */
    Retro16(Palettes.Retro16),

    /** Four greens, like an old handheld screen. */
    Pocket(Palettes.Pocket),

    /** Bright neon colours. */
    Neon(Palettes.Neon),

    /** Five shades of grey. */
    Mono(Palette.MonochromeTint(0xFFE8E8F0.toInt(), shades = 5)),
}

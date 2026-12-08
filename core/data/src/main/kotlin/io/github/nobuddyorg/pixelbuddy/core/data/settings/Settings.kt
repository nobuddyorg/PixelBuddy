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

/**
 * Everything the user sets, stored as one versioned JSON file (see [SettingsSerializer]).
 *
 * Compatibility rules: every property has a default, so a field added later reads from older files without a
 * migration. Renaming or removing a property or an enum constant, or changing its type or meaning, needs a
 * [SettingsSchema] step and a new [SettingsSchema.CURRENT_VERSION]: the names are the file's keys and values, and the
 * file ignores unknown keys and coerces unknown values, so a plain rename silently resets users' settings.
 * SettingsFormatTest enforces this (#175) against fixtures in core/data/src/test/resources/settings: append a new
 * property or constant to `schema-v1.txt` (never change a line there), and never edit `v1.json`.
 */
@Serializable
data class Settings(
    val version: Int = SettingsSchema.CURRENT_VERSION,
    /** Favorites on home, in the user's order. */
    val favorites: List<AppKey> = emptyList(),
    val hidden: Set<AppKey> = emptySet(),
    /** App groups (#91) and where they show; none until the user makes one. */
    val groups: GroupSettings = GroupSettings(),
    val appearance: Appearance = Appearance(),
    /** Style for all icons. */
    val iconStyle: IconStyleSetting = IconStyleSetting(),
    /** Per-app styles that replace [iconStyle] (#14). */
    val iconOverrides: List<IconOverride> = emptyList(),
    /** Names the user gave apps (#99), shown instead of their own. */
    val labels: List<AppLabel> = emptyList(),
    val weather: WeatherSettings = WeatherSettings(),
    val gestures: Gestures = Gestures(),
    /** What home shows from notifications (#24, #25); everything off until the user opts in. */
    val notifications: NotificationSettings = NotificationSettings(),
    /** The next calendar event under the date (#27); off until the user opts in. */
    val calendar: CalendarSettings = CalendarSettings(),
    /** The one widget on home (#26). */
    val widget: WidgetSettings = WidgetSettings(),
    /** A short pause before chosen apps open from home (#98); off until an app is chosen. */
    val launchPause: LaunchPauseSettings = LaunchPauseSettings(),
    /** Daily time limits for single apps (#97); off until the user turns them on and allows the usage access. */
    val timeLimits: TimeLimitSettings = TimeLimitSettings(),
    /** Focus mode (#95): which apps pause, how and when; nothing changes until apps are chosen. */
    val focus: FocusSettings = FocusSettings(),
    /** Cartridges (#102): saved setups that change parts of home at once; none until the user makes one. */
    val cartridges: CartridgeSettings = CartridgeSettings(),
    /** The calm pixel world (#101): one switch for the moving sky (#81), and whether the sky reacts to the day. */
    val world: WorldSettings = WorldSettings(),
    /** The pixel pet on home (#94), part of the pixel world: it shows only while that is on too. Off until chosen. */
    val pet: PetSettings = PetSettings(),
    /** Where the first-start setup is (#20); [SetupStep.Done] once it was finished or skipped. */
    val setup: SetupStep = SetupStep.HomeApp,
    /**
     * Apps an import (#21) refers to that weren't installed yet: their entries are kept until they are, instead of
     * being cleaned up like uninstalled apps.
     */
    val waitingApps: Set<AppKey> = emptySet(),
) {
    /** Every app this file refers to, e.g. to clean up after uninstalls. */
    val appKeys: Set<AppKey>
        get() =
            favorites.toSet() + hidden + groups.apps + iconOverrides.map { it.app } + labels.map { it.app } +
                listOfNotNull(weather.tapApp) + gestures.appKeys + launchPause.apps + timeLimits.apps + focus.apps +
                cartridges.appKeys

    /**
     * Whether a gesture locks the screen now, or will once a cartridge goes in or out (#102): the lock service (#16)
     * stays on while one does.
     */
    val mayLock: Boolean get() = gestures.usesLock || cartridges.usesLock

    /** The cartridges changed by [change] (#102). */
    fun withCartridges(change: (CartridgeSettings) -> CartridgeSettings): Settings =
        copy(cartridges = change(cartridges))

    /** Adds [app] at the end of the favorites; unchanged if it is one already. */
    fun withFavorite(app: AppKey): Settings = if (app in favorites) this else copy(favorites = favorites + app)

    fun withoutFavorite(app: AppKey): Settings = copy(favorites = favorites - app)

    /**
     * Moves favorite [app] by [offset] places (negative: up), clamped to the list, counted in the favorites [shown]
     * (#148): the stored list can hold apps home doesn't show (not installed yet, disabled, hidden by a focus), so
     * [app] goes right before (up) or after (down) the shown favorite it moves past.
     */
    fun withFavoriteMoved(
        app: AppKey,
        offset: Int,
        shown: List<AppKey> = favorites,
    ): Settings {
        if (app !in favorites) return this
        val from = shown.indexOf(app)
        if (from < 0) return this
        val to = (from + offset).coerceIn(0, shown.lastIndex)
        val neighbour = shown[to]
        if (to == from || neighbour !in favorites) return this
        val moved = favorites - app
        val at = moved.indexOf(neighbour) + if (to > from) 1 else 0
        return copy(favorites = moved.toMutableList().apply { add(at, app) })
    }

    /** Hides [app] from home; a hidden app is no favorite, but keeps its group (#91), for when it shows again. */
    fun withHidden(app: AppKey): Settings = copy(hidden = hidden + app, favorites = favorites - app)

    fun withShown(app: AppKey): Settings = copy(hidden = hidden - app)

    /** The groups changed by [change] (#91). */
    fun withGroups(change: (GroupSettings) -> GroupSettings): Settings = copy(groups = change(groups))

    fun iconOverrideFor(app: AppKey): IconOverride? = iconOverrides.firstOrNull { it.app == app }

    /** Gives [app] its own icon, replacing an earlier one. */
    fun withIconOverride(
        app: AppKey,
        choice: IconChoice,
    ): Settings = copy(iconOverrides = iconOverrides.filterNot { it.app == app } + IconOverride.of(app, choice))

    /** [app] goes back to the style of all icons. */
    fun withoutIconOverride(app: AppKey): Settings = copy(iconOverrides = iconOverrides.filterNot { it.app == app })

    /** Imported images the overrides use, also those of cartridges (#102), so others can be deleted. */
    val iconImages: Set<String> get() = iconOverrides.mapNotNullTo(HashSet()) { it.image } + cartridges.iconImages

    /**
     * Gives [app] its own name (#99), cleaned up by [AppLabel.clean] and replacing an earlier one; null or a blank
     * name goes back to the app's own.
     */
    fun withLabel(
        app: AppKey,
        label: String?,
    ): Settings {
        val others = labels.filterNot { it.app == app }
        val clean = label?.let(AppLabel::clean) ?: return copy(labels = others)
        return copy(labels = others + AppLabel(app, clean))
    }

    /** [app] opens from home only after the pause from now on (#98), or again at once if not [on]. */
    fun withLaunchPause(
        app: AppKey,
        on: Boolean,
    ): Settings =
        copy(launchPause = launchPause.copy(apps = if (on) launchPause.apps + app else launchPause.apps - app))

    /** [app]'s daily limit (#97), if it has one. */
    fun timeLimitFor(app: AppKey): AppLimit? = timeLimits.limits.firstOrNull { it.app == app }

    /** Gives [app] a daily limit of [minutes] (#97), in place of an earlier one; null takes it away. */
    fun withTimeLimit(
        app: AppKey,
        minutes: Int?,
    ): Settings {
        val limits = timeLimits.limits
        val changed =
            when {
                minutes == null -> limits.filterNot { it.app == app }
                limits.any { it.app == app } -> limits.map { if (it.app == app) it.copy(minutes = minutes) else it }
                else -> limits + AppLimit(app, minutes)
            }
        return copy(timeLimits = timeLimits.copy(limits = changed))
    }
}

/** A name the user gave an app (#99): home, the search and TalkBack use it instead of the app's own. */
@Serializable
data class AppLabel(
    val app: AppKey,
    val label: String,
) {
    companion object {
        /** Longer names are cut: home shows a name on one line. */
        const val MAX_LENGTH: Int = 40

        /**
         * [name] as stored: on one line, without spaces around it, without half emojis and at most [MAX_LENGTH]
         * characters; null if nothing is left. Also for names from a file (#21), which may come from anywhere.
         */
        fun clean(name: String): String? = cleanName(name, MAX_LENGTH)
    }
}

/** Home look (#12). Colours are ARGB values, so this module needs no UI library. */
@Serializable
data class Appearance(
    val clockFormat: ClockFormat = ClockFormat.System,
    /** 1-pixel drop shadow under the clock. */
    val clockShadow: Boolean = true,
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
    /** How home's big clock looks: pixel digits, slim digits in the phone's font, or analog. */
    val clockStyle: ClockStyle = ClockStyle.Pixel,
    /** How home's battery and weather symbols look: whole pixels or smooth. */
    val symbols: SymbolStyle = SymbolStyle.Pixel,
    /** Square corners (pixel look) or round ones, on menus, dialogs, fields, buttons, dots and frames. */
    val corners: Corners = Corners.Square,
    /** Exact sizes, spacing and colours (#110); none set until chosen, so the steps above decide. */
    val advanced: AdvancedLook = AdvancedLook(),
) {
    /** With the picture [image] as home's background, its other choices kept from the one before. */
    fun withBackground(image: String): Appearance = copy(background = background.copy(image = image))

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
}

/** A value from the file, brought into [range]: a damaged or hand-edited file can't make home unusable. */
private fun Int?.within(range: IntRange): Int? = this?.coerceIn(range)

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
 */
@Serializable
data class BackgroundPicture(
    val image: String? = null,
    val dimPercent: Int = DEFAULT_DIM,
    val retro: Boolean = false,
    val retroWidth: Int = DEFAULT_WIDTH,
    val retroPalette: RetroPalette = RetroPalette.Own,
    val retroDithering: Boolean = true,
) {
    /** [dimPercent] within [DIM]: a file can hold anything. */
    val dim: Int get() = dimPercent.coerceIn(DIM)

    /** [retroWidth] if it is one of [WIDTHS], else the default. */
    val width: Int get() = retroWidth.takeIf { it in WIDTHS } ?: DEFAULT_WIDTH

    companion object {
        val DIM: IntRange = 0..80
        const val DEFAULT_DIM: Int = 30
        val WIDTHS: List<Int> = listOf(48, 72, 96, 144, 192)
        const val DEFAULT_WIDTH: Int = 96
    }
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

/**
 * Steps of the first-start setup, in order. Stored, so the setup goes on where it was after the process was
 * killed (e.g. while the system's home-app dialog was open).
 */
@Serializable
enum class SetupStep {
    HomeApp,
    Favorites,

    /** "How retro?" ([RetroLevel]). */
    Look,
    Weather,
    Done,
    ;

    /** The step after this one. */
    val next: SetupStep get() = entries[minOf(ordinal + 1, entries.lastIndex)]

    /** The step before this one, or this one if it is the first. */
    val previous: SetupStep get() = entries[maxOf(ordinal - 1, 0)]
}

/** The widget slot on home (#26). */
@Serializable
data class WidgetSettings(
    /** Android's id of the widget in the slot; null for none. Only valid on this phone. */
    val id: Int? = null,
    /** Below the favorites instead of above them. */
    val below: Boolean = false,
    /** Chosen height in dp; null for the widget's own. */
    val heightDp: Int? = null,
)

/**
 * A short pause before the chosen [apps] open from home (#98), to think twice. It only applies to apps opened from
 * PixelBuddy: notifications, other apps and other launchers open them as always.
 */
@Serializable
data class LaunchPauseSettings(
    val apps: Set<AppKey> = emptySet(),
    val length: PauseLength = PauseLength.Five,
)

/**
 * Daily time limits for single apps (#97). Off by default; the usage access is only asked for once they are turned
 * on. The [limits] are kept while they are off, so turning them on again brings them back. A list, not a map: a
 * limit for a group of apps (#91) can sit next to it later.
 */
@Serializable
data class TimeLimitSettings(
    val enabled: Boolean = false,
    /** What opening an app from home does once its time is up: soft options only, a launcher can't block apps. */
    val atLimit: LimitAction = LimitAction.Ask,
    val limits: List<AppLimit> = emptyList(),
) {
    /** The apps with a limit, e.g. to clean up after uninstalls. */
    val apps: Set<AppKey> get() = limits.mapTo(HashSet()) { it.app }

    /** Without [apps] (they were uninstalled). */
    fun without(apps: Set<AppKey>): TimeLimitSettings =
        if (limits.none { it.app in apps }) this else copy(limits = limits.filterNot { it.app in apps })
}

/** One app's daily limit (#97), in [minutes]. Its use is counted per package: all of the app's screens share it. */
@Serializable
data class AppLimit(
    val app: AppKey,
    val minutes: Int = 30,
) {
    /** The limit, brought into 1 minute to 24 hours, so a damaged file can't break home. */
    val limit: Duration get() = Duration.ofMinutes(minutes.coerceIn(MIN_MINUTES, MAX_MINUTES).toLong())

    companion object {
        const val MIN_MINUTES: Int = 1
        const val MAX_MINUTES: Int = 24 * 60
    }
}

/** What happens when an app's time is up (#97). Stored in the settings: don't rename. */
@Serializable
enum class LimitAction {
    /** Its icon on home is greyed out, nothing more. */
    Mark,

    /** Also "Time's up. Open anyway?" before it opens from home. */
    Ask,
}

/** How long the pause before opening an app lasts (#98). Stored in the settings: don't rename. */
@Serializable
enum class PauseLength(
    val seconds: Int,
) {
    Three(3),
    Five(5),
    Ten(10),
    Fifteen(15),
}

/**
 * Focus mode (#95): the chosen [apps] pause for a while or at set times, as [behavior] says. Whether a focus is on is
 * worked out from these and the time whenever home looks ([FocusMode.at]); nothing runs in between. Like the pause
 * before opening, it only applies to apps opened from PixelBuddy.
 */
@Serializable
data class FocusSettings(
    /** The apps that pause while a focus is on; while there are none, no focus starts. */
    val apps: Set<AppKey> = emptySet(),
    val behavior: FocusBehavior = FocusBehavior.GreyOut,
    /** Weekly times a focus starts and ends by itself, at most [FocusMode.MAX_SCHEDULES]. */
    val schedules: List<FocusSchedule> = emptyList(),
    /** How long the last focus started by hand was, offered first the next time; see [FocusMode.DURATIONS]. */
    val minutes: Int = FocusMode.DEFAULT_MINUTES,
    /** The focus started by hand, if there was one; one that is over is just ignored. */
    val session: FocusSession? = null,
    /** Epoch milliseconds: no schedule starts a focus before this, set when a focus was ended early. */
    val scheduleOffUntil: Long? = null,
) {
    /** [app] pauses during a focus from now on, or no longer if not [on]. */
    fun withApp(
        app: AppKey,
        on: Boolean,
    ): FocusSettings = copy(apps = if (on) apps + app else apps - app)

    /**
     * These settings with the focus that is on on [phone]: its focus started by hand and its schedules' rest. An import
     * (#21) brings the apps and the schedules, but neither starts nor ends a focus.
     */
    fun withRunning(phone: FocusSettings): FocusSettings =
        copy(session = phone.session, scheduleOffUntil = phone.scheduleOffUntil)
}

/** What a paused app does on home while a focus is on (#95). Stored in the settings: don't rename. */
@Serializable
enum class FocusBehavior {
    /** Gone from home, the list of all apps and the search. */
    Hide,

    /** In its place, grey and marked; a tap only says until when it is paused. */
    GreyOut,

    /** Like [GreyOut], but a tap asks whether to open it anyway. */
    Ask,
}

/**
 * A weekly focus time (#95) in the phone's local time: on each of [days] from [start] until [end]. An [end] at or
 * before [start] is on the next day, so a night runs from the evening it starts. Values out of range, from a damaged
 * file, are ignored or brought into range by [FocusMode].
 */
@Serializable
data class FocusSchedule(
    /** ISO weekdays the focus starts on: 1 is Monday, 7 Sunday. */
    val days: Set<Int> = setOf(1, 2, 3, 4, 5),
    /** Minutes after midnight. */
    val start: Int = 9 * 60,
    /** Minutes after midnight. */
    val end: Int = 17 * 60,
    val enabled: Boolean = true,
)

/** A focus started by hand (#95), in epoch milliseconds: absolute, so moving to another time zone doesn't change it. */
@Serializable
data class FocusSession(
    val startedAt: Long,
    val endsAt: Long,
)

/** The next calendar event on home (#27). */
@Serializable
data class CalendarSettings(
    val enabled: Boolean = false,
    /** Calendar ids to show; null means every calendar Android shows. */
    val calendars: Set<Long>? = null,
    /** Show all-day events too (birthdays, holidays). */
    val allDay: Boolean = false,
)

/**
 * Features that need the notification access (#24, #25). Both are off by default; the access is only asked for
 * when one is turned on, and the listener lets go of it when both are off.
 */
@Serializable
data class NotificationSettings(
    /** A dot on the icon of apps with notifications; the newest shows in the app's long-press menu (#24, #92). */
    val dots: Boolean = false,
    /** Play/pause and track for the playing media on home. */
    val media: Boolean = false,
    /** No dot for notifications Android shows as silent (low or min importance), e.g. a paused player (#92). */
    val ignoreSilent: Boolean = false,
    /** Exact sizes and spacing of the media controls; automatic until set. */
    val mediaLook: MediaLook = MediaLook(),
) {
    val needsAccess: Boolean get() = dots || media
}

/**
 * Exact sizes and spacing of the media controls on home (#25), on Settings → Notifications & media, like the advanced
 * values for the rest of home (#110). Each is automatic until it is set; home reads them through the getters, which
 * keep every value in its range, so a damaged file can't break home. The buttons stay 48 dp touch targets.
 */
@Serializable
data class MediaLook(
    /** The album art, square. */
    val artDp: Int? = null,
    /** The height of the play, pause and skip symbols; their touch targets stay at least 48 dp. */
    val buttonDp: Int? = null,
    /** Title and artist. Null: the size of the lines under the clock. */
    val textSp: Int? = null,
    /**
     * Space between the line above and the media controls as it shows: from the bottom of its text to the top of the
     * cover (or the text or symbols, if taller). 0: they touch; the touch targets may then overlap.
     */
    val gapTopDp: Int? = null,
    /**
     * Space below the media controls as it shows, to what follows: the text of a hint, or the first favorite's icon.
     * 0: they touch; the touch targets may then overlap.
     */
    val gapBottomDp: Int? = null,
) {
    val art: Int get() = artDp.within(ART_DP) ?: DEFAULT_ART_DP
    val button: Int get() = buttonDp.within(BUTTON_DP) ?: DEFAULT_BUTTON_DP
    val text: Int? get() = textSp.within(TEXT_SP)
    val gapTop: Int get() = gapTopDp.within(GAP_TOP_DP) ?: DEFAULT_GAP_TOP_DP
    val gapBottom: Int get() = gapBottomDp.within(GAP_BOTTOM_DP) ?: DEFAULT_GAP_BOTTOM_DP

    /** How many values are set. */
    val count: Int get() = listOf(artDp, buttonDp, textSp, gapTopDp, gapBottomDp).count { it != null }

    companion object {
        val ART_DP: IntRange = 24..96
        const val DEFAULT_ART_DP: Int = 40

        /** The symbols are 9 pixels high: from 1⅓ dp a pixel up to 4, so the widest (skip) still fits 48 dp. */
        val BUTTON_DP: IntRange = 12..36
        const val DEFAULT_BUTTON_DP: Int = 18

        /** Like the lines under the clock (see [AdvancedLook.INFO_SP]). */
        val TEXT_SP: IntRange = AdvancedLook.INFO_SP
        val GAP_TOP_DP: IntRange = 0..64
        const val DEFAULT_GAP_TOP_DP: Int = 24
        val GAP_BOTTOM_DP: IntRange = 0..64
        const val DEFAULT_GAP_BOTTOM_DP: Int = 24
    }
}

/**
 * The calm pixel world on home (#101). [enabled] is the one switch for all that lives there: off hides the moving sky
 * (#81) and the sky's reaction to the day at once and stops every read for them, while each part keeps its own
 * settings. It is on by default because it only gates: every part is off until chosen. Focus mode, time limits and
 * the pause before opening are tools, not part of the world: they keep working.
 */
@Serializable
data class WorldSettings(
    val enabled: Boolean = true,
    /** The sky follows how much apps were used lately; needs the usage access (#97). Off until chosen. */
    val habits: Boolean = false,
    /** A daily goal for the time in apps, in minutes: past it one light cloud stays until midnight. */
    val goalMinutes: Int = DEFAULT_GOAL,
    /** Notifications with a dot bring clouds too; counted only while the dots are on (#24). Off until chosen. */
    val notifications: Boolean = false,
    /**
     * A tap on empty sky on home shows "Your day": the numbers the sky is drawn from. Off until chosen: by default the
     * sky is the only feedback, no numbers.
     */
    val details: Boolean = false,
    /**
     * The week in skies (#199): seven small skies, one per day, kept on the phone for a week (outside exports, cartridges
     * and backups) and shared only by hand, as a picture. Off until chosen.
     */
    val week: Boolean = false,
) {
    /** The goal, brought into [MIN_GOAL] to [MAX_GOAL] minutes, so a damaged file can't break home. */
    val goal: Duration get() = Duration.ofMinutes(goalMinutes.coerceIn(MIN_GOAL, MAX_GOAL).toLong())

    /** The sky reacts to the day right now: the world is on and so is its reaction. */
    val reacts: Boolean get() = enabled && habits

    /** A tap on empty sky shows "Your day" right now: only while the sky reacts, since it shows what that reads. */
    val showsDetails: Boolean get() = reacts && details

    /** The days of the week in skies are kept right now: only while the sky reacts, since they are what it read. */
    val keepsWeek: Boolean get() = reacts && week

    companion object {
        const val DEFAULT_GOAL: Int = 120
        const val MIN_GOAL: Int = 30
        const val MAX_GOAL: Int = 8 * 60
        const val GOAL_STEP: Int = 30
    }
}

/**
 * The pixel pet on home (#94): a small critter next to the search, part of the pixel world (#101), so its one switch
 * hides it too. Off until chosen. Its mood comes from the time, the battery and the world's state, worked out while
 * home shows; nothing of it is kept, only these choices.
 */
@Serializable
data class PetSettings(
    val enabled: Boolean = false,
    val skin: PetSkin = PetSkin.Ember,
    /** Shown in a bubble when the pet is tapped and read out by TalkBack; empty for none. */
    val name: String = "",
    /**
     * Shaking the phone makes it angry: it stomps around and shouts a word. The accelerometer is read only while home
     * shows the pet; on until chosen otherwise.
     */
    val angryWhenShaken: Boolean = true,
    /**
     * After a calm night it may have found a small thing by morning (#200): a tap on home picks it up for its shelf,
     * kept on the phone only. Needs the sky to react to the day, which tells a calm night. Off until chosen.
     */
    val finds: Boolean = false,
    /**
     * After a busy half hour on the phone it is dizzy for a while, the busier the more, wobbling from side to side, and
     * gets better by itself as the phone rests: nothing to do, nothing that goes down. Needs the sky to react to the
     * day. Off until chosen.
     */
    val dizzy: Boolean = false,
    /**
     * How long in apps, with hardly a break, until it starts to get dizzy, in minutes, [MIN_DIZZY_AFTER] to
     * [MAX_DIZZY_AFTER]: the later, the slower it gets dizzy.
     */
    val dizzyAfterMinutes: Int = DEFAULT_DIZZY_AFTER,
    /** Which side of home's bottom row it stands at, and walks from: the start (left) as always, or the end. */
    val side: PetSide = PetSide.Start,
    /** How big it is on home, in whole pixels of its own. */
    val size: PetScale = PetScale.Normal,
    /** Raised (positive) or lowered (negative) from where it stands, in dp, [MIN_LIFT] to [MAX_LIFT]. */
    val liftDp: Int = 0,
    /**
     * Where its lane on home's bottom row starts and ends, in dp from the row's start and from its end, up to
     * [MAX_EDGE]: it never walks past them. Null for the usual: the side margin at its own side and a little before
     * "▲ Search" at the other.
     */
    val startEdgeDp: Int? = null,
    val endEdgeDp: Int? = null,
) {
    /** Shows on home: on, and the pixel world it lives in too. */
    fun shownIn(world: WorldSettings): Boolean = enabled && world.enabled

    /** Can be dizzy right now: it shows, dizzy is on and the sky reacts to the day, which tells a busy half hour. */
    fun dizzyIn(world: WorldSettings): Boolean = shownIn(world) && dizzy && world.reacts

    /** [dizzyAfterMinutes] as home uses it, also one out of range from a file. */
    val dizzyAfter: Duration
        get() = Duration.ofMinutes(dizzyAfterMinutes.coerceIn(MIN_DIZZY_AFTER, MAX_DIZZY_AFTER).toLong())

    /** Finds things right now: it shows, finds are on and the sky reacts to the day, which tells a calm night. */
    fun findsIn(world: WorldSettings): Boolean = shownIn(world) && finds && world.reacts

    /** The [name] as shown, cleaned like an app's own (#99), also one from a file (#21); null for none. */
    val displayName: String? get() = clean(name)

    /** [liftDp] as home uses it, also one out of range from a file. */
    val lift: Int get() = liftDp.coerceIn(MIN_LIFT, MAX_LIFT)

    /** [startEdgeDp] as home uses it; null for the usual. */
    val startEdge: Int? get() = startEdgeDp?.coerceIn(0, MAX_EDGE)

    /** [endEdgeDp] as home uses it; null for the usual. */
    val endEdge: Int? get() = endEdgeDp?.coerceIn(0, MAX_EDGE)

    /** Whether any of where it stands and how big it is was changed. */
    val placed: Boolean
        get() =
            side != PetSide.Start || size != PetScale.Normal || liftDp != 0 || startEdgeDp != null ||
                endEdgeDp != null

    /** Where it stands and how big it is, back to the usual. */
    fun withUsualPlace(): PetSettings =
        copy(side = PetSide.Start, size = PetScale.Normal, liftDp = 0, startEdgeDp = null, endEdgeDp = null)

    companion object {
        /** Longer names are cut: the bubble shows the name on one line, above the pet. */
        const val MAX_NAME: Int = 12

        /** How far it can be lowered and raised, dp: a little into the bottom margin, or up to about its own height. */
        const val MIN_LIFT: Int = -16
        const val MAX_LIFT: Int = 48

        /** The steps it is raised or lowered in, dp. */
        const val LIFT_STEP: Int = 2

        /** How far in from the row's ends its lane's edges can be set, dp. */
        const val MAX_EDGE: Int = 240

        /** The steps the edges are set in, dp. */
        const val EDGE_STEP: Int = 4

        /** From how many minutes in apps it starts to get dizzy, up to an hour, and the steps it is set in. */
        const val DEFAULT_DIZZY_AFTER: Int = 20
        const val MIN_DIZZY_AFTER: Int = 10
        const val MAX_DIZZY_AFTER: Int = 60
        const val DIZZY_AFTER_STEP: Int = 5

        fun clean(name: String): String? = cleanName(name, MAX_NAME)
    }
}

/** Which side of home's bottom row the pet stands at (#94): its start, left to right, or its end. Stored by name. */
@Serializable
enum class PetSide {
    Start,
    End,
}

/** How big the pet is on home (#94), [dp] wide and high, in whole pixels of its own. Stored by name. */
@Serializable
enum class PetScale(
    val dp: Int,
) {
    Small(36),
    Normal(48),
    Large(72),
}

/** The pet's colours, ARGB: its [body] and a lighter [shade] for the belly and the ears. Stored by name. */
@Serializable
enum class PetSkin(
    val body: Int,
    val shade: Int,
) {
    Ember(0xFFFF8A3D.toInt(), 0xFFFFC27A.toInt()),
    Mint(0xFF7CE38B.toInt(), 0xFFC4F5C9.toInt()),
    Plum(0xFFB69CFF.toInt(), 0xFFE0D4FF.toInt()),
    Snow(0xFFF2EEFF.toInt(), 0xFFB4ADCF.toInt()),
}

/** What the gestures on home do (#12). */
@Serializable
data class Gestures(
    val swipeUp: GestureAction = GestureAction.Search,
    val swipeDown: GestureAction = GestureAction.Notifications,
    val longPress: GestureAction = GestureAction.Settings,
    /** Double tap on empty space (#16); off by default, so a single tap isn't delayed. */
    val doubleTap: GestureAction = GestureAction.Nothing,
    /** Triple tap on empty space; off by default, so a double tap isn't delayed while home waits for a third. */
    val tripleTap: GestureAction = GestureAction.Nothing,
    /** Sideways swipes on the favorites (#96); off by default, so sideways drags stay as they were. */
    val swipeLeft: GestureAction = GestureAction.Nothing,
    val swipeRight: GestureAction = GestureAction.Nothing,
    /** "▲ Search" at the bottom of home (#90). Hidden only while a gesture opens the search, see [showsSearchButton]. */
    val searchButton: Boolean = true,
    /**
     * The search offers searching the web for what was typed. Nothing leaves the phone until that line is tapped,
     * and then the text goes to the phone's web search app, not from PixelBuddy.
     */
    val webSearch: Boolean = true,
    /**
     * The search offers searching the map, the Play Store, YouTube and Spotify for what was typed, each only while an
     * app for it is installed. Like [webSearch], nothing leaves the phone until that line is tapped, and then from that
     * app.
     */
    val searchMaps: Boolean = true,
    val searchPlayStore: Boolean = true,
    val searchYouTube: Boolean = true,
    val searchSpotify: Boolean = true,
    /** The search also finds the apps' shortcuts (#69); needs PixelBuddy to be the home app. */
    val searchShortcuts: Boolean = true,
    /** The search also finds pages of the phone's settings (#69). */
    val searchSettings: Boolean = true,
    /** The search also finds contacts (#69); off until chosen, as it needs the contacts permission. */
    val searchContacts: Boolean = false,
    /**
     * The search shows the most used apps while nothing is typed, instead of every app, as counted on this phone from
     * the apps PixelBuddy opens. Turned off, the counts are deleted.
     */
    val searchMostUsed: Boolean = true,
    /**
     * One short click, like a key press, once an upward swipe is far enough to open the search, or a quick flick opens
     * it. Off, only the click goes: the swipe still has to get that far.
     */
    val searchVibration: Boolean = true,
    /**
     * The app each gesture opens with [GestureAction.App] (#96). One property per gesture, not a map: a gesture a
     * newer version adds would make a map unreadable here, an unknown property is just ignored. Null for none, also
     * once the app was uninstalled; home then says so.
     */
    val swipeUpApp: AppKey? = null,
    val swipeDownApp: AppKey? = null,
    val swipeLeftApp: AppKey? = null,
    val swipeRightApp: AppKey? = null,
    val doubleTapApp: AppKey? = null,
    val longPressApp: AppKey? = null,
    val tripleTapApp: AppKey? = null,
) {
    /** What the four swipes do. */
    private val swipes: List<GestureAction> get() = listOf(swipeUp, swipeDown, swipeLeft, swipeRight)

    /** What every gesture does, as used. */
    private val used: List<GestureAction> get() = swipes + effectiveLongPress + doubleTap + tripleTap

    /** Whether a gesture locks the screen, which needs the lock service. */
    val usesLock: Boolean
        get() = GestureAction.Lock in used

    /**
     * Whether a gesture on the favorites opens the search. A swipe down that falls back to it (no notification
     * shade) doesn't count: that fallback isn't sure on every phone.
     */
    val opensSearch: Boolean
        get() = GestureAction.Search in used

    /**
     * Whether home shows "▲ Search": as chosen, but always while no gesture opens the search, so the search can
     * always be reached (#90).
     */
    val showsSearchButton: Boolean get() = searchButton || !opensSearch

    /**
     * The long press on empty space, as used: it opens the settings whenever no swipe does, so the settings can
     * always be reached.
     */
    val effectiveLongPress: GestureAction
        get() = if (GestureAction.Settings !in swipes) GestureAction.Settings else longPress

    /** What [gesture] does, as used: the long press opens the settings while no swipe does. */
    fun action(gesture: Gesture): GestureAction =
        when (gesture) {
            Gesture.SwipeUp -> swipeUp
            Gesture.SwipeDown -> swipeDown
            Gesture.SwipeLeft -> swipeLeft
            Gesture.SwipeRight -> swipeRight
            Gesture.DoubleTap -> doubleTap
            Gesture.TripleTap -> tripleTap
            Gesture.LongPress -> effectiveLongPress
        }

    /** The app [gesture] opens (#96); null if it opens none or its app is gone. */
    fun app(gesture: Gesture): AppKey? {
        if (action(gesture) != GestureAction.App) return null
        return when (gesture) {
            Gesture.SwipeUp -> swipeUpApp
            Gesture.SwipeDown -> swipeDownApp
            Gesture.SwipeLeft -> swipeLeftApp
            Gesture.SwipeRight -> swipeRightApp
            Gesture.DoubleTap -> doubleTapApp
            Gesture.TripleTap -> tripleTapApp
            Gesture.LongPress -> longPressApp
        }
    }

    /** [gesture] does [action]; [app] is kept only with [GestureAction.App], so no other action holds on to an app. */
    fun with(
        gesture: Gesture,
        action: GestureAction,
        app: AppKey? = null,
    ): Gestures {
        val key = app.takeIf { action == GestureAction.App }
        return when (gesture) {
            Gesture.SwipeUp -> copy(swipeUp = action, swipeUpApp = key)
            Gesture.SwipeDown -> copy(swipeDown = action, swipeDownApp = key)
            Gesture.SwipeLeft -> copy(swipeLeft = action, swipeLeftApp = key)
            Gesture.SwipeRight -> copy(swipeRight = action, swipeRightApp = key)
            Gesture.DoubleTap -> copy(doubleTap = action, doubleTapApp = key)
            Gesture.TripleTap -> copy(tripleTap = action, tripleTapApp = key)
            Gesture.LongPress -> copy(longPress = action, longPressApp = key)
        }
    }

    /** Every app a gesture opens, e.g. to clean up after uninstalls. */
    val appKeys: Set<AppKey>
        get() =
            setOfNotNull(
                swipeUpApp,
                swipeDownApp,
                swipeLeftApp,
                swipeRightApp,
                doubleTapApp,
                tripleTapApp,
                longPressApp,
            )

    /** Without [apps] (they were uninstalled): those gestures still open an app, but none, which home says. */
    fun without(apps: Set<AppKey>): Gestures {
        if (appKeys.none { it in apps }) return this

        fun AppKey?.kept() = this?.takeUnless { it in apps }
        return copy(
            swipeUpApp = swipeUpApp.kept(),
            swipeDownApp = swipeDownApp.kept(),
            swipeLeftApp = swipeLeftApp.kept(),
            swipeRightApp = swipeRightApp.kept(),
            doubleTapApp = doubleTapApp.kept(),
            tripleTapApp = tripleTapApp.kept(),
            longPressApp = longPressApp.kept(),
        )
    }
}

/** The gestures on home, to read and change what each does. Not stored: [Gestures] has a property for each. */
enum class Gesture { SwipeUp, SwipeDown, SwipeLeft, SwipeRight, DoubleTap, TripleTap, LongPress }

/** What a gesture does, in the order Settings → Gestures goes through them. Stored in the settings: don't rename. */
@Serializable
enum class GestureAction {
    Nothing,
    Search,

    /**
     * Opens the list of all apps, A to Z, at the top, like a letter on the rail does (#117). Not the search: the ▲
     * Search button stays while no gesture opens that.
     */
    AllApps,
    Notifications,
    Settings,

    /** Locks the screen through the opt-in lock service (#16). */
    Lock,

    /** Lists the cartridges to put one in or eject it, like a tap on the slot (#102); none yet: their settings. */
    Cartridges,

    /** Opens the app chosen for the gesture (#96), see [Gestures.app]. */
    App,
}

/**
 * An icon style: a [preset], or the user's own [custom] style made from one in the editor (#13), shown as
 * "Custom (based on [preset])".
 */
@Serializable
data class IconStyleSetting(
    /** [IconPreset] name. Unknown names (from a newer version) fall back to the default. */
    val preset: String = IconPreset.Default.name,
    val custom: CustomIconStyle? = null,
) {
    /** The preset, or the one the custom style is based on. */
    val basePreset: IconPreset
        get() = IconPreset.entries.firstOrNull { it.name == preset } ?: IconPreset.Default

    val style: IconStyle
        get() = custom?.toStyle() ?: basePreset.style

    /** This style changed by [change]; a preset becomes a custom style based on it. */
    fun edited(change: (CustomIconStyle) -> CustomIconStyle): IconStyleSetting =
        IconStyleSetting(basePreset.name, change(custom ?: CustomIconStyle.from(style)))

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
    val look: IconLook get() = IconLook(style.style, layer, image?.takeIf(CustomIconStore::isValidName))

    companion object {
        fun of(
            app: AppKey,
            choice: IconChoice,
        ): IconOverride = IconOverride(app, choice.style, choice.layer, choice.image)
    }
}

/** How one icon is drawn: the pixel [style], from the app icon's [layer] or an imported [image]. */
data class IconLook(
    val style: IconStyle,
    val layer: IconLayer = IconLayer.Full,
    val image: String? = null,
)

/** Weather on home (#11). Off until the user turns it on: no network requests before that (PRIVACY.md). */
@Serializable
data class WeatherSettings(
    val enabled: Boolean = false,
    val unit: TemperatureUnit = TemperatureUnit.System,
    /** The fixed place, chosen by name or saved where the phone was; used unless [approximateLocation] is on. */
    val place: WeatherPlace? = null,
    /**
     * Dynamic: follow the phone's approximate location instead of the fixed [place] (needs the coarse location
     * permission).
     */
    val approximateLocation: Boolean = false,
    /** App opened by tapping the weather; null refreshes it. */
    val tapApp: AppKey? = null,
) {
    /** True once there is somewhere to get the weather for. */
    val hasLocation: Boolean get() = approximateLocation || place != null
}

/**
 * A fixed place for the weather: picked from the name search, or saved where the phone was ([fromLocation]: no name,
 * as nothing is asked about where that is).
 */
@Serializable
data class WeatherPlace(
    val name: String,
    val region: String? = null,
    val country: String? = null,
    val latitude: Double,
    val longitude: Double,
) {
    /** Saved where the phone was, not found by name. */
    val fromLocation: Boolean get() = name.isBlank()

    companion object {
        /** Where the phone was, already rounded as the weather sends it. */
        fun here(
            latitude: Double,
            longitude: Double,
        ): WeatherPlace = WeatherPlace(name = "", latitude = latitude, longitude = longitude)
    }
}

@Serializable
enum class TemperatureUnit { System, Celsius, Fahrenheit }

/** Icons to draw: the global style and per-app overrides, which win. */
data class IconStyles(
    val default: IconStyle = IconPreset.Default.style,
    val overrides: Map<AppKey, IconLook> = emptyMap(),
) {
    fun lookFor(app: AppKey): IconLook = overrides[app] ?: IconLook(default)

    fun styleFor(app: AppKey): IconStyle = lookFor(app).style
}

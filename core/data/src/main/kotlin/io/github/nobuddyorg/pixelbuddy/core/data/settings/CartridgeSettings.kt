package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.StoredFavorites
import io.github.nobuddyorg.pixelbuddy.core.data.sky.GeoPoint
import kotlinx.serialization.Serializable
import java.security.SecureRandom
import java.util.Random
import kotlin.math.abs
import kotlin.math.round

/**
 * What a cartridge can change (#102), in the order the settings list them. Stored by name in
 * [CartridgeSettings.applied]: don't rename.
 */
enum class CartridgePart {
    /** The favorites, in their order, also the shortcuts among them (#265), and the hidden apps. */
    Apps,

    /** The complete look: sky, colours, clock, font, sizes and spaces, see [CartridgeLook]. */
    Look,

    /** The style of all icons; apps with their own icon (#14) keep it. */
    Icons,

    /** What the gestures on home do and what the search finds, see [CartridgeContent.applyTo]. */
    Gestures,

    /** Focus mode's apps, behaviour and schedules (#95), never a focus that is on. */
    Focus,

    /** Time limits (#97) and the pause before opening (#98). */
    Limits,

    /**
     * Everything the other parts leave: the background picture, the pixel world and the pet, what home shows under the
     * clock, the widget's place, the groups, the apps' own names and icons; see [CartridgeRest]. With all parts a
     * cartridge holds the complete state.
     */
    Rest,
}

/**
 * Cartridges (#102): saved setups, like a game save, that change parts of home at once. Putting one in writes its
 * parts into the settings, so everything else reads the settings as always; what they replaced is kept as the [usual]
 * setup and comes back when it is ejected. What changes of its parts while it is in is saved into it when it comes out.
 * None until the user makes one, so nothing changes before. Holding the phone to a cartridge's NFC tag puts it in
 * too, and its Wi-Fi or its place puts it in by itself while home looks ([seenWifi], [seenPlace]).
 */
@Serializable
data class CartridgeSettings(
    /** In the user's order, at most [MAX_CARTRIDGES]. */
    val list: List<Cartridge> = emptyList(),
    /** The id of the cartridge in the slot; null for none: the usual setup. */
    val loaded: String? = null,
    /**
     * Names of the parts the cartridge in the slot really put in: a focus that is on keeps its part out until it has
     * ended (#95). Names, not the enum: a part a newer version adds would make a set of enums unreadable here.
     */
    val applied: Set<String> = emptySet(),
    /** The usual values the cartridge in the slot replaced, back when it comes out; also one a focus holds back. */
    val usual: CartridgeContent = CartridgeContent(),
    /** The slot under the date on home, while there is a cartridge. */
    val showOnHome: Boolean = true,
    /** How the cartridge in the slot got there: one its Wi-Fi or its place put in comes out when the phone leaves. */
    val cause: CartridgeCause = CartridgeCause.Manual,
    /**
     * The cartridge whose Wi-Fi the phone was on when home last looked; null for none. Only a change puts one in or
     * takes one out, so a cartridge picked by hand stays until the Wi-Fi or the place changes. An id, never the Wi-Fi's
     * name. It belongs to this phone: an import keeps it.
     */
    val seenWifi: String? = null,
    /**
     * The cartridge whose place the phone was at when home last looked; null for none. Like [seenWifi]: only a change
     * acts, and it belongs to this phone. An id, never where the phone was.
     */
    val seenPlace: String? = null,
) {
    /** The cartridges to show and switch: one per id, none with an empty id (only in a damaged file). */
    val cartridges: List<Cartridge> get() = list.filter { it.id.isNotEmpty() }.distinctBy { it.id }

    /** The cartridge [id], or null if there is none. */
    fun cartridge(id: String): Cartridge? = list.firstOrNull { it.id == id && id.isNotEmpty() }

    /**
     * The usual setup's shortcuts among the favorites (#265) while the cartridge in the slot brought its apps and put
     * them aside; null while home shows the usual favorites itself.
     */
    val usualShortcuts: List<FavoriteShortcut>?
        get() = if (CartridgePart.Apps in appliedParts) usual.apps?.shortcuts else null

    /** The cartridge in the slot, or null for the usual setup. */
    val current: Cartridge? get() = loaded?.let(::cartridge)

    /** The parts the cartridge in the slot put in; unknown names from a newer version are left out. */
    val appliedParts: Set<CartridgePart> get() = CartridgePart.entries.filterTo(HashSet()) { it.name in applied }

    /** No more cartridges can be made. */
    val isFull: Boolean get() = cartridges.size >= MAX_CARTRIDGES

    /** Home shows the slot under the date: while it is on and there is a cartridge to put in. */
    val showsSlot: Boolean get() = showOnHome && cartridges.isNotEmpty()

    /** A cartridge has a Wi-Fi that puts it in: home follows the Wi-Fi while it shows, and only then. */
    val watchesWifi: Boolean get() = cartridges.any { it.wifi.isNotEmpty() }

    /** A cartridge has a place that puts it in: home looks where the phone is as it comes on screen, and only then. */
    val watchesPlace: Boolean get() = cartridges.any { it.place != null }

    /** Every app a cartridge or the usual setup refers to, e.g. to clean up after uninstalls. */
    val appKeys: Set<AppKey> get() = list.flatMapTo(HashSet()) { it.content.appKeys } + usual.appKeys

    private val contents: List<CartridgeContent> get() = list.map { it.content } + usual

    /** The pictures of the apps' own icons a cartridge or the usual setup uses, so they are kept. */
    val iconImages: Set<String> get() = contents.flatMapTo(HashSet()) { it.rest?.iconImages.orEmpty() }

    /** The background pictures a cartridge or the usual setup uses, so they are kept. */
    val backgroundImages: Set<String> get() = contents.mapNotNullTo(HashSet()) { it.rest?.background?.image }

    /** With the icon pictures named anew by [rename]; one it gives no name goes back to the app's icon. */
    fun withIconImages(rename: (String) -> String?): CartridgeSettings =
        copy(
            list = list.map { it.copy(content = it.content.withIconImages(rename)) },
            usual = usual.withIconImages(rename),
        )

    /** Without background pictures: they stay on this phone, also out of the settings' export (#21). */
    fun withoutBackgroundPictures(): CartridgeSettings =
        copy(
            list = list.map { it.copy(content = it.content.withoutBackgroundPicture()) },
            usual = usual.withoutBackgroundPicture(),
        )

    /**
     * Without the shortcuts [refs] among the favorites (#265), null for all: like the widget, they exist only on the
     * phone they were pinned on, and only while they are pinned.
     */
    fun withoutFavoriteShortcuts(refs: Set<FavoriteRef.Shortcut>? = null): CartridgeSettings =
        copy(
            list = list.map { it.copy(content = it.content.withoutFavoriteShortcuts(refs)) },
            usual = usual.withoutFavoriteShortcuts(refs),
        )

    /**
     * Whether a gesture of a cartridge or of the usual setup needs the lock service (#16): it stays on for it,
     * so switching doesn't turn it off.
     */
    val needsLockService: Boolean
        get() = (list.map { it.content } + usual).any { it.gestures?.needsLockService == true }

    /** The cartridge [id] with [name], cleaned up by [Cartridge.clean]; unchanged for a blank one. */
    fun renamed(
        id: String,
        name: String,
    ): CartridgeSettings {
        val clean = Cartridge.clean(name) ?: return this
        return copy(list = list.map { if (it.id == id) it.copy(name = clean) else it })
    }

    /** [cartridge] in place of the one with its id. */
    fun withCartridge(cartridge: Cartridge): CartridgeSettings =
        copy(list = list.map { if (it.id == cartridge.id) cartridge else it })

    /** The cartridge [id] has an NFC tag now. */
    fun withNfcTag(id: String): CartridgeSettings =
        copy(list = list.map { if (it.id == id && id.isNotEmpty()) it.copy(nfcTag = true) else it })

    /**
     * The Wi-Fi [ssid] puts the cartridge [id] in too, at most [Cartridge.MAX_WIFI]. A Wi-Fi puts in one cartridge
     * only, so it moves from any other. Unchanged for an empty name, one it has, or once it has the most.
     */
    fun withWifi(
        id: String,
        ssid: String,
    ): CartridgeSettings {
        val cartridge = cartridge(id) ?: return this
        if (ssid.isEmpty() || ssid in cartridge.wifi || cartridge.wifi.size >= Cartridge.MAX_WIFI) return this
        // Out of any other cartridge first: one Wi-Fi, one cartridge.
        val freed = list.map { it.copy(wifi = it.wifi - ssid) }
        return copy(list = freed.map { if (it.id == id) it.copy(wifi = it.wifi + ssid) else it })
    }

    /**
     * The Wi-Fi [ssid] no longer puts the cartridge [id] in. Once it has no Wi-Fi left, that the phone was on its Wi-Fi
     * ([seenWifi]) is forgotten: nothing follows the Wi-Fi for it any more, and it would keep places out.
     */
    fun withoutWifi(
        id: String,
        ssid: String,
    ): CartridgeSettings {
        val updated = copy(list = list.map { if (it.id == id) it.copy(wifi = it.wifi - ssid) else it })
        val left = updated.cartridge(id)?.wifi.orEmpty()
        return if (seenWifi == id && left.isEmpty()) updated.copy(seenWifi = null) else updated
    }

    /**
     * The cartridge [id] goes in at [place], or at none (null). Kept to 4 decimals, about 11 m: enough for a place,
     * no more of where the phone was than that. The radius is one of [CartridgePlace.RADII]. With none, that the phone
     * was at its place ([seenPlace]) is forgotten, so leaving a Wi-Fi doesn't put it back in there.
     */
    fun withPlace(
        id: String,
        place: CartridgePlace?,
    ): CartridgeSettings =
        copy(
            list = list.map { if (it.id == id && id.isNotEmpty()) it.copy(place = place?.clean()) else it },
            seenPlace = seenPlace.takeUnless { place == null && it == id },
        )

    /** The cartridge [id]'s place reaches [meters] around it, the nearest of [CartridgePlace.RADII]; none: unchanged. */
    fun withPlaceRadius(
        id: String,
        meters: Int,
    ): CartridgeSettings = withPlace(id, cartridge(id)?.place?.copy(radiusMeters = meters) ?: return this)

    /** Without [apps] (they were uninstalled), in every cartridge and in the usual setup. */
    fun withoutApps(apps: Set<AppKey>): CartridgeSettings {
        if (appKeys.none { it in apps }) return this
        return copy(
            list = list.map { it.copy(content = it.content.withoutApps(apps)) },
            usual = usual.withoutApps(apps),
        )
    }

    companion object {
        /** Enough for work, home, night and travel and a few more; the slot's list on home stays short. */
        const val MAX_CARTRIDGES: Int = 8
    }
}

/**
 * The settings as putting a cartridge in or out (#102) would make them: the usual setup's, and with each cartridge. The
 * one in the slot is as it was saved, so without what changed since it went in.
 */
fun Settings.switchable(): List<Settings> {
    val usual = cartridges.usual.applyTo(this)
    return listOf(usual) + cartridges.cartridges.map { it.content.applyTo(usual) }
}

/** One saved setup (#102): its [name], what it puts in, and what puts it in by itself. */
@Serializable
data class Cartridge(
    /** [ID_LENGTH] random hex characters, all its NFC tags hold of it. Empty only in a damaged file. */
    val id: String = "",
    val name: String = "",
    val content: CartridgeContent = CartridgeContent(),
    /**
     * An NFC tag was written for it, so the settings can say so. Reading one doesn't need it: any tag with its id puts
     * it in, also one written on another phone before an import.
     */
    val nfcTag: Boolean = false,
    /** The names of the Wi-Fi networks that put it in, as Android tells them, at most [MAX_WIFI]. */
    val wifi: List<String> = emptyList(),
    /** Where it goes in by itself; null for nowhere. */
    val place: CartridgePlace? = null,
) {
    /** What it changes. */
    val parts: Set<CartridgePart> get() = content.parts

    /** The name to show: a blank one from a damaged file shows as a question mark. */
    val label: String get() = clean(name) ?: "?"

    companion object {
        /** Fits the slot's line on home next to the time and the battery. */
        const val MAX_NAME: Int = 24

        const val ID_LENGTH: Int = 16

        /** Home, the office and a few more: the editor's list stays short. */
        const val MAX_WIFI: Int = 4

        /** A new random id: 8 bytes, so two cartridges anywhere practically never share one. */
        fun newId(random: Random = SecureRandom()): String =
            ByteArray(ID_LENGTH / 2).also(random::nextBytes).joinToString("") {
                (it.toInt() and 0xFF).toString(16).padStart(2, '0')
            }

        fun isValidId(id: String): Boolean = id.length == ID_LENGTH && id.all { it in '0'..'9' || it in 'a'..'f' }

        /**
         * [name] as stored: on one line, without spaces around it, without half emojis and at most [MAX_NAME]
         * characters; null if nothing is left. Also for names from a file (#21), which may come from anywhere.
         */
        fun clean(name: String): String? {
            // A text field that cuts at the limit can keep half an emoji, wherever the cursor was.
            val line = name.replace(LONE_HALVES, "").replace(LINE_BREAKS_AND_CONTROLS, " ").trim()
            // Nor cut between the two halves of one here.
            val end = MAX_NAME - if (line.length > MAX_NAME && line[MAX_NAME - 1].isHighSurrogate()) 1 else 0
            return line.take(end).trimEnd().ifEmpty { null }
        }

        private val LINE_BREAKS_AND_CONTROLS = Regex("[\\p{Cc}\\p{Zl}\\p{Zp}]+")

        /** Halves of a character without the other one (an emoji is two `Char`s); a pair is one code point. */
        private val LONE_HALVES = Regex("\\p{Cs}")
    }
}

/** How the cartridge in the slot got there (#102). Stored in the settings by name: don't rename. */
@Serializable
enum class CartridgeCause {
    /**
     * Picked by hand, on home or in the settings, or with one of its NFC tags, just as deliberate: it stays until a
     * trigger changes.
     */
    Manual,

    /** The phone joined one of its Wi-Fi networks: it comes out when the phone leaves that Wi-Fi. */
    Wifi,

    /** The phone arrived at its place: it comes out when the phone leaves it. */
    Place,
}

/**
 * Where a cartridge goes in by itself (#102): within [radiusMeters] of the point the user saved there. Never where the
 * phone is now: that is compared and dropped.
 */
@Serializable
data class CartridgePlace(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Int = DEFAULT_RADIUS,
) {
    val point: GeoPoint get() = GeoPoint(latitude, longitude)

    /**
     * Kept to 4 decimals, about 11 m, with the nearest radius of [RADII]: as it is saved, and as it is read, since one
     * from a file (#21) may come from anywhere.
     */
    fun clean(): CartridgePlace =
        CartridgePlace(
            round(latitude * DECIMALS) / DECIMALS,
            round(longitude * DECIMALS) / DECIMALS,
            RADII.minBy { abs(it - radiusMeters) },
        )

    companion object {
        /** A house and its street: a fix indoors is often 50 to 100 m off. */
        const val DEFAULT_RADIUS: Int = 250

        /** From one building to a part of town. */
        val RADII: List<Int> = listOf(100, DEFAULT_RADIUS, 500, 1000)

        private const val DECIMALS = 10_000.0
    }
}

/**
 * What a cartridge saved, or the usual values it replaced (#102): each part that isn't null replaces the one in the
 * settings while it is in, the others stay as they are. One property per part, not a map: a part a newer version
 * adds is just ignored here, so on an older version it isn't put in.
 */
@Serializable
data class CartridgeContent(
    val apps: CartridgeApps? = null,
    val look: CartridgeLook? = null,
    val iconStyle: IconStyleSetting? = null,
    val gestures: Gestures? = null,
    /** Focus mode's apps, behaviour and schedules (#95), without a focus that is on. */
    val focus: FocusSettings? = null,
    val limits: CartridgeLimits? = null,
    /** Everything else; null in a cartridge an older version saved. */
    val rest: CartridgeRest? = null,
) {
    /** The parts it has. */
    val parts: Set<CartridgePart>
        get() =
            CartridgePart.entries.filterTo(HashSet()) { part ->
                when (part) {
                    CartridgePart.Apps -> apps != null
                    CartridgePart.Look -> look != null
                    CartridgePart.Icons -> iconStyle != null
                    CartridgePart.Gestures -> gestures != null
                    CartridgePart.Focus -> focus != null
                    CartridgePart.Limits -> limits != null
                    CartridgePart.Rest -> rest != null
                }
            }

    /** Every app it refers to. */
    val appKeys: Set<AppKey>
        get() =
            buildSet {
                apps?.let { addAll(it.favorites + it.hidden + it.shortcuts.map { shortcut -> shortcut.app }) }
                gestures?.let { addAll(it.appKeys) }
                focus?.let { addAll(it.apps) }
                limits?.let { addAll(it.timeLimits.apps + it.launchPause.apps) }
                rest?.let { addAll(it.appKeys) }
            }

    /** Only [parts] of it. */
    fun only(parts: Set<CartridgePart>): CartridgeContent =
        CartridgeContent(
            apps = apps.takeIf { CartridgePart.Apps in parts },
            look = look.takeIf { CartridgePart.Look in parts },
            iconStyle = iconStyle.takeIf { CartridgePart.Icons in parts },
            gestures = gestures.takeIf { CartridgePart.Gestures in parts },
            focus = focus.takeIf { CartridgePart.Focus in parts },
            limits = limits.takeIf { CartridgePart.Limits in parts },
            rest = rest.takeIf { CartridgePart.Rest in parts },
        )

    /** This content with each part of [other] in place of its own. */
    fun with(other: CartridgeContent): CartridgeContent =
        CartridgeContent(
            apps = other.apps ?: apps,
            look = other.look ?: look,
            iconStyle = other.iconStyle ?: iconStyle,
            gestures = other.gestures ?: gestures,
            focus = other.focus ?: focus,
            limits = other.limits ?: limits,
            rest = other.rest ?: rest,
        )

    /**
     * [settings] with the parts of it that are in [parts] written in. A focus keeps what is on: its focus started by
     * hand and its schedules' rest. The gestures keep whether the most used apps are counted: switched off, their
     * counts would be deleted at every switch.
     */
    fun applyTo(
        settings: Settings,
        parts: Set<CartridgePart> = this.parts,
    ): Settings {
        var s = settings
        if (CartridgePart.Apps in parts && apps != null) {
            s =
                s.copy(
                    favorites = apps.favorites,
                    favoriteShortcuts = apps.shortcuts,
                    favoriteGroups = apps.groups,
                    hidden = apps.hidden,
                )
        }
        if (CartridgePart.Look in parts && look != null) s = look.applyTo(s)
        if (CartridgePart.Icons in parts && iconStyle != null) s = s.copy(iconStyle = iconStyle)
        if (CartridgePart.Gestures in parts && gestures != null) {
            s = s.copy(gestures = gestures.copy(searchMostUsed = s.gestures.searchMostUsed))
        }
        if (CartridgePart.Focus in parts && focus != null) s = s.copy(focus = focus.withRunning(s.focus))
        if (CartridgePart.Limits in parts && limits != null) {
            s = s.copy(timeLimits = limits.timeLimits, launchPause = limits.launchPause)
        }
        // After the look: it keeps the background picture, this brings it.
        if (CartridgePart.Rest in parts && rest != null) s = rest.applyTo(s)
        return s
    }

    /** Without [apps] (they were uninstalled). */
    fun withoutApps(apps: Set<AppKey>): CartridgeContent =
        copy(
            apps = this.apps?.withoutApps(apps),
            gestures = gestures?.without(apps),
            focus = focus?.let { it.copy(apps = it.apps - apps) },
            limits =
                limits?.let {
                    CartridgeLimits(it.timeLimits.without(apps), it.launchPause.copy(apps = it.launchPause.apps - apps))
                },
            rest = rest?.withoutApps(apps),
        )

    /** Without the shortcuts [refs] among the favorites (#265), null for all. */
    fun withoutFavoriteShortcuts(refs: Set<FavoriteRef.Shortcut>? = null): CartridgeContent {
        val apps = apps ?: return this
        val left = StoredFavorites(apps.favorites, apps.shortcuts, apps.groups).withoutShortcuts(refs)
        return copy(apps = apps.copy(favorites = left.apps, shortcuts = left.shortcuts, groups = left.groups))
    }

    /** With the icon pictures named anew by [rename]. */
    fun withIconImages(rename: (String) -> String?): CartridgeContent =
        rest?.let { copy(rest = it.withIconImages(rename)) } ?: this

    /** Without the background picture. */
    fun withoutBackgroundPicture(): CartridgeContent =
        rest?.let { copy(rest = it.copy(background = it.background.copy(image = null))) } ?: this

    companion object {
        /** What [settings] have now of [parts]: a focus without what is on, which belongs to the moment. */
        fun of(
            settings: Settings,
            parts: Set<CartridgePart>,
        ): CartridgeContent =
            CartridgeContent(
                apps =
                    CartridgeApps(
                        settings.favorites,
                        settings.hidden,
                        settings.favoriteShortcuts,
                        settings.favoriteGroups,
                    ).takeIf { CartridgePart.Apps in parts },
                look = CartridgeLook.of(settings).takeIf { CartridgePart.Look in parts },
                iconStyle = settings.iconStyle.takeIf { CartridgePart.Icons in parts },
                gestures = settings.gestures.takeIf { CartridgePart.Gestures in parts },
                focus =
                    settings.focus
                        .copy(session = null, scheduleOffUntil = null)
                        .takeIf { CartridgePart.Focus in parts },
                limits =
                    CartridgeLimits(settings.timeLimits, settings.launchPause).takeIf { CartridgePart.Limits in parts },
                rest = CartridgeRest.of(settings).takeIf { CartridgePart.Rest in parts },
            )
    }
}

/** The apps part of a cartridge (#102): the favorites in their order, and the hidden apps. */
@Serializable
data class CartridgeApps(
    val favorites: List<AppKey> = emptyList(),
    val hidden: Set<AppKey> = emptySet(),
    /** The shortcuts among the favorites (#265), as in [Settings.favoriteShortcuts]; none in older cartridges. */
    val shortcuts: List<FavoriteShortcut> = emptyList(),
    /**
     * The groups among the favorites (#91), as in [Settings.favoriteGroups]; none in older cartridges. The groups
     * themselves are in [CartridgeRest]: with others on home, one that isn't there doesn't show.
     */
    val groups: List<FavoriteGroup> = emptyList(),
) {
    /** Without [apps] (they were uninstalled), also their shortcuts; the others keep their order. */
    fun withoutApps(apps: Set<AppKey>): CartridgeApps {
        val favorites = StoredFavorites(favorites, shortcuts, groups).withoutApps(apps)
        return CartridgeApps(favorites.apps, hidden - apps, favorites.shortcuts, favorites.groups)
    }
}

/**
 * The look a cartridge brings (#102): the complete look, so switching cartridges switches between whole looks.
 * [appearance] is all of it: the sky and its effects, the colours, the clock, the font, the sizes and the exact values
 * and spaces (#110); [media] the media controls' sizes and spaces (#25). Only the phone's own stay: the wallpaper it
 * sets and a background picture of the user's, which is kept only while it is in use.
 *
 * The other properties are the look of older versions, which kept only the sky, its effects and the colours: a
 * cartridge saved by one has no [appearance] and brings just those, until it is saved again. They are still written,
 * so an older version can read the file.
 */
@Serializable
data class CartridgeLook(
    val accent: Accent = Accent.Orange,
    val scanlines: Boolean = false,
    val sky: Sky = Sky.Dusk,
    val skyFollowsSun: Boolean = false,
    val skySteps: SkySteps = SkySteps.Eight,
    val darkNights: Boolean = false,
    val dithering: Boolean = true,
    val movingSky: MovingSkySettings = MovingSkySettings(),
    val textColour: TextColour? = null,
    val secondaryColour: TextColour? = null,
    val clockColour: TextColour? = null,
    /** The whole look; null in a cartridge an older version saved. */
    val appearance: Appearance? = null,
    /** The media controls' look; null in a cartridge an older version saved. */
    val media: MediaLook? = null,
) {
    /** [settings] with this look; everything else stays, also the phone's wallpaper and background picture. */
    fun applyTo(settings: Settings): Settings =
        settings.copy(
            appearance = applyTo(settings.appearance),
            notifications = media?.let { settings.notifications.copy(mediaLook = it) } ?: settings.notifications,
        )

    /** [appearance] with this look; everything else stays. */
    fun applyTo(appearance: Appearance): Appearance =
        this.appearance?.copy(wallpaperSync = appearance.wallpaperSync, background = appearance.background)
            ?: appearance.copy(
                accent = accent,
                scanlines = scanlines,
                sky = sky,
                skyFollowsSun = skyFollowsSun,
                skySteps = skySteps,
                darkNights = darkNights,
                dithering = dithering,
                movingSky = movingSky,
                advanced =
                    appearance.advanced.copy(
                        textColour = textColour,
                        secondaryColour = secondaryColour,
                        clockColour = clockColour,
                    ),
            )

    companion object {
        /** The look [settings] have now. */
        fun of(settings: Settings): CartridgeLook =
            of(settings.appearance).copy(media = settings.notifications.mediaLook)

        /** The look of [appearance], without the media controls'. */
        fun of(appearance: Appearance): CartridgeLook =
            CartridgeLook(
                accent = appearance.accent,
                scanlines = appearance.scanlines,
                sky = appearance.sky,
                skyFollowsSun = appearance.skyFollowsSun,
                skySteps = appearance.skySteps,
                darkNights = appearance.darkNights,
                dithering = appearance.dithering,
                movingSky = appearance.movingSky,
                textColour = appearance.advanced.textColour,
                secondaryColour = appearance.advanced.secondaryColour,
                clockColour = appearance.advanced.clockColour,
                // The phone's own are no part of it.
                appearance = appearance.copy(wallpaperSync = WallpaperSync.Off, background = BackgroundPicture()),
            )
    }
}

/** The limits part of a cartridge (#102): the time limits (#97) and the pause before opening (#98). */
@Serializable
data class CartridgeLimits(
    val timeLimits: TimeLimitSettings = TimeLimitSettings(),
    val launchPause: LaunchPauseSettings = LaunchPauseSettings(),
)

/**
 * The rest of a cartridge (#102): every setting the other parts leave, so a cartridge with all parts holds the
 * complete state. Not the cartridges themselves, the first-start setup, the widget that was added (it exists only on
 * this phone; its place and height switch) and what the phone saw last. A background picture of the user's stays on
 * the phone, kept while a cartridge uses it: it is in no settings export, only in a cartridge's own file (#335).
 */
@Serializable
data class CartridgeRest(
    val groups: GroupSettings = GroupSettings(),
    val labels: List<AppLabel> = emptyList(),
    val iconOverrides: List<IconOverride> = emptyList(),
    val background: BackgroundPicture = BackgroundPicture(),
    val wallpaperSync: WallpaperSync = WallpaperSync.Off,
    val weather: WeatherSettings = WeatherSettings(),
    /** Whether the dots and the media controls show; their look belongs to [CartridgeLook]. */
    val notifications: NotificationSettings = NotificationSettings(),
    val calendar: CalendarSettings = CalendarSettings(),
    val widgetBelow: Boolean = false,
    val widgetHeightDp: Int? = null,
    val world: WorldSettings = WorldSettings(),
    val pet: PetSettings = PetSettings(),
) {
    /** Every app it refers to. */
    val appKeys: Set<AppKey>
        get() = groups.apps + iconOverrides.map { it.app } + labels.map { it.app } + listOfNotNull(weather.tapApp)

    /** The pictures of the apps' own icons. */
    val iconImages: Set<String> get() = iconOverrides.mapNotNullTo(HashSet()) { it.image }

    /** [settings] with all of it; the media controls' look and the widget that was added stay. */
    fun applyTo(settings: Settings): Settings =
        settings.copy(
            groups = groups,
            labels = labels,
            iconOverrides = iconOverrides,
            appearance = settings.appearance.copy(background = background, wallpaperSync = wallpaperSync),
            weather = weather,
            notifications = notifications.copy(mediaLook = settings.notifications.mediaLook),
            calendar = calendar,
            widget = settings.widget.copy(below = widgetBelow, heightDp = widgetHeightDp),
            // The week in skies stays as it is (#228): a cartridge saved without it would delete its days, and taking
            // the cartridge out brings back the switch, not the days. Like the most used apps' counts in Gestures.
            world = world.copy(week = settings.world.week),
            pet = pet,
        )

    /** Without [apps] (they were uninstalled). */
    fun withoutApps(apps: Set<AppKey>): CartridgeRest =
        copy(
            groups = groups.withoutApps(apps),
            labels = labels.filterNot { it.app in apps },
            iconOverrides = iconOverrides.filterNot { it.app in apps },
            weather = if (weather.tapApp in apps) weather.copy(tapApp = null) else weather,
        )

    /** With the icon pictures named anew by [rename]. */
    fun withIconImages(rename: (String) -> String?): CartridgeRest =
        copy(iconOverrides = iconOverrides.map { it.copy(image = it.image?.let(rename)) })

    companion object {
        /** What [settings] have now. */
        fun of(settings: Settings): CartridgeRest =
            CartridgeRest(
                groups = settings.groups,
                labels = settings.labels,
                iconOverrides = settings.iconOverrides,
                background = settings.appearance.background,
                wallpaperSync = settings.appearance.wallpaperSync,
                weather = settings.weather,
                // The look of the media controls is the look's.
                notifications = settings.notifications.copy(mediaLook = MediaLook()),
                calendar = settings.calendar,
                widgetBelow = settings.widget.below,
                widgetHeightDp = settings.widget.heightDp,
                world = settings.world,
                pet = settings.pet,
            )
    }
}

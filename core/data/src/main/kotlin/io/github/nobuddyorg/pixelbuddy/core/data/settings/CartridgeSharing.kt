package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * What a cartridge given to someone else can bring (#336), in the order the list before sharing shows them. The first
 * ones are how home looks and plays and go along at first; the [personal] ones stay out until they are chosen. Stored
 * by name in a shared file ([CartridgeArchive]): don't rename.
 *
 * Never among them: the triggers (NFC tag, Wi-Fi, place, the cartridge's id), which belong to one phone; the shortcuts
 * among the favorites (#265), which open only on the phone they were pinned on; the weather's place and whether it
 * follows where the phone is, the calendars to show (#27) and whether the search finds contacts (#69), which are the
 * friend's own. PixelBuddy keeps no contacts, so no contacts can go along.
 */
enum class ShareItem(
    val personal: Boolean,
) {
    /** The complete look ([CartridgeContent.look]): sky, colours, clock, font, sizes and the world over the sky. */
    Look(false),

    /** The style of all icons and the icon pack ([CartridgeContent.iconStyle]). */
    Icons(false),

    /** What the gestures do and what the search finds ([CartridgeContent.gestures]). */
    Gestures(false),

    /** The pixel world's switches ([CartridgeRest.world]). */
    World(false),

    /** The pet, its kind, name and place ([CartridgeRest.pet]). */
    Pet(false),

    /**
     * What home shows besides: the weather (not its place), the next event (not which calendars), the notification
     * dots and media controls, the widget's place and the wallpaper kept in sync ([CartridgeRest]).
     */
    Home(false),

    /** The favorites, in their order ([CartridgeApps.favorites]). */
    Favorites(true),

    /** The hidden apps ([CartridgeApps.hidden]). */
    Hidden(true),

    /** The groups and where they show ([CartridgeRest.groups]). */
    Groups(true),

    /** Focus mode's apps, behaviour and schedules ([CartridgeContent.focus]). */
    Focus(true),

    /** The time limits and the pause before opening ([CartridgeContent.limits]). */
    Limits(true),

    /**
     * The user's own pictures and names: the background picture, the apps' own icons, pictures or not, and the names
     * given to apps ([CartridgeRest.background], [CartridgeRest.iconOverrides], [CartridgeRest.labels]).
     */
    Pictures(true),
    ;

    companion object {
        /** The items named in [names]; a name a newer version wrote is left out. */
        fun of(names: Collection<String>): Set<ShareItem> = entries.filterTo(HashSet()) { it.name in names }
    }
}

/**
 * Giving a cartridge to someone else (#336): what it holds of each [ShareItem], the cartridge with only the chosen ones,
 * and on the other phone the cartridge made whole with what that phone has itself. The file is the one of #335 with the
 * items that were left out ([CartridgeArchive.Archive.leftOut]).
 */
object CartridgeSharing {
    /** The items [content] has something of, in the list's order: only those are offered, the others stay out. */
    fun available(content: CartridgeContent): List<ShareItem> {
        val apps = content.apps
        val rest = content.rest
        return ShareItem.entries.filter { item ->
            when (item) {
                ShareItem.Look -> content.look != null
                ShareItem.Icons -> content.iconStyle != null
                ShareItem.Gestures -> content.gestures != null
                ShareItem.World, ShareItem.Pet, ShareItem.Home -> rest != null
                ShareItem.Favorites -> apps != null && (apps.favorites.isNotEmpty() || apps.groups.isNotEmpty())
                ShareItem.Hidden -> !apps?.hidden.isNullOrEmpty()
                ShareItem.Groups -> !rest?.groups?.groups.isNullOrEmpty()
                ShareItem.Focus -> content.focus != null
                ShareItem.Limits -> content.limits != null
                ShareItem.Pictures -> rest != null && rest.hasOwnPictures
            }
        }
    }

    /** The items chosen at first: all that [content] has but the personal ones. */
    fun defaults(content: CartridgeContent): Set<ShareItem> = available(content).filterTo(HashSet()) { !it.personal }

    /**
     * [content] with only [items], as it goes to someone else: a part none of whose items is chosen is left out, so it
     * changes nothing there; within a part, what isn't chosen is emptied, and [complete] fills it with the other phone's
     * own. What is never shared is emptied too (see [ShareItem]).
     */
    fun only(
        content: CartridgeContent,
        items: Set<ShareItem>,
    ): CartridgeContent {
        val chosen = items.intersect(available(content).toSet())
        val apps =
            content.apps?.let { apps ->
                CartridgeApps(
                    favorites = if (ShareItem.Favorites in chosen) apps.favorites else emptyList(),
                    hidden = if (ShareItem.Hidden in chosen) apps.hidden else emptySet(),
                    // Only with the groups themselves: alone, they would name none over there.
                    groups =
                        if (chosen.containsAll(
                                setOf(ShareItem.Favorites, ShareItem.Groups),
                            )
                        ) {
                            apps.groups
                        } else {
                            emptyList()
                        },
                )
            }
        val rest =
            content.rest?.let { rest ->
                val home = ShareItem.Home in chosen
                val pictures = ShareItem.Pictures in chosen
                CartridgeRest(
                    groups = if (ShareItem.Groups in chosen) rest.groups else GroupSettings(),
                    labels = if (pictures) rest.labels else emptyList(),
                    iconOverrides = if (pictures) rest.iconOverrides else emptyList(),
                    background = if (pictures) rest.background else BackgroundPicture(),
                    wallpaperSync = if (home) rest.wallpaperSync else WallpaperSync.Off,
                    weather = if (home) rest.weather.withoutPlace() else WeatherSettings(),
                    notifications = if (home) rest.notifications else NotificationSettings(),
                    calendar = if (home) rest.calendar.copy(calendars = null) else CalendarSettings(),
                    widgetBelow = home && rest.widgetBelow,
                    widgetHeightDp = rest.widgetHeightDp.takeIf { home },
                    world = if (ShareItem.World in chosen) rest.world else WorldSettings(),
                    pet = if (ShareItem.Pet in chosen) rest.pet else PetSettings(),
                )
            }
        return CartridgeContent(
            apps = apps.takeIf { ShareItem.Favorites in chosen || ShareItem.Hidden in chosen },
            look = content.look.takeIf { ShareItem.Look in chosen },
            iconStyle = content.iconStyle.takeIf { ShareItem.Icons in chosen },
            gestures = content.gestures?.copy(searchContacts = false)?.takeIf { ShareItem.Gestures in chosen },
            focus = content.focus.takeIf { ShareItem.Focus in chosen },
            limits = content.limits.takeIf { ShareItem.Limits in chosen },
            rest = rest.takeIf { REST_ITEMS.any { it in chosen } },
        )
    }

    /** The items that stay with the one who shares [content] with only [items]: the others, also those it hasn't. */
    fun leftOut(
        content: CartridgeContent,
        items: Set<ShareItem>,
    ): List<ShareItem> {
        val available = available(content).toSet()
        return ShareItem.entries.filterNot { it in items && it in available }
    }

    /**
     * What a cartridge from a file brings, for its preview: the items it has something of, without the [leftOut] ones,
     * which stay as they are on this phone.
     */
    fun brings(
        content: CartridgeContent,
        leftOut: Set<ShareItem>,
    ): List<ShareItem> {
        val available = available(content)
        // A part that is there brings its items also while they are empty: home then shows none of them.
        val within =
            ShareItem.entries.filter { item ->
                when (item) {
                    ShareItem.Favorites, ShareItem.Hidden -> content.apps != null
                    ShareItem.Groups, ShareItem.Pictures -> content.rest != null
                    else -> item in available
                }
            }
        return within.filterNot { it in leftOut }
    }

    /**
     * What this phone has itself of every part, where a cartridge in the slot doesn't count: the usual values it put
     * aside. What [complete] fills a cartridge from someone else with.
     */
    fun own(settings: Settings): CartridgeContent {
        val slot = settings.cartridges
        return CartridgeContent
            .of(settings, CartridgePart.entries.toSet())
            .with(slot.usual.only(slot.appliedParts))
    }

    /**
     * A shared cartridge's [content] made whole for this phone: [matched] to its apps, then [filled] with what was
     * [leftOut] from this phone's [own]. In two steps when its pictures are kept between them
     * ([CartridgeArchive.withPictures]): this phone's own pictures are no part of the file.
     */
    fun complete(
        content: CartridgeContent,
        leftOut: Set<ShareItem>,
        own: CartridgeContent,
        installed: Collection<LauncherApp>,
    ): CartridgeContent = filled(matched(content, own, installed), leftOut, own)

    /**
     * A shared cartridge's [content] with this phone's apps: each one matches an [installed] one by its package name,
     * so another launcher activity or another profile's copy of the same app is still that app. The ones this phone
     * doesn't have are left out, quietly, rather than waiting for their install as after moving your own cartridges
     * (#335): they are someone else's apps, and may never come. The apps of this phone's [own] setup stay as they are.
     */
    fun matched(
        content: CartridgeContent,
        own: CartridgeContent,
        installed: Collection<LauncherApp>,
    ): CartridgeContent {
        val ownKeys = own.appKeys
        val matched = content.withAppsMatched(installed, keep = ownKeys)
        return matched.withoutApps(matched.appKeys - installed.mapTo(HashSet()) { it.key } - ownKeys)
    }

    /**
     * A shared cartridge's [content] with what was [leftOut] within a part it brings, and what is never shared, from
     * this phone's [own]: a part they left out is null and changes nothing here anyway, but a part they shared only
     * some of would otherwise empty the rest of it here, e.g. the groups next to their world.
     */
    fun filled(
        content: CartridgeContent,
        leftOut: Set<ShareItem>,
        own: CartridgeContent,
    ): CartridgeContent {
        val ownApps = own.apps ?: CartridgeApps()
        val ownRest = own.rest ?: CartridgeRest()
        val apps =
            content.apps?.let { apps ->
                CartridgeApps(
                    favorites = if (ShareItem.Favorites in leftOut) ownApps.favorites else apps.favorites,
                    hidden = if (ShareItem.Hidden in leftOut) ownApps.hidden else apps.hidden,
                    // This phone's shortcuts stay among its own favorites; someone else's are never in a file.
                    shortcuts = if (ShareItem.Favorites in leftOut) ownApps.shortcuts else emptyList(),
                    groups = if (ShareItem.Favorites in leftOut) ownApps.groups else apps.groups,
                )
            }
        val rest =
            content.rest?.let { rest ->
                val home = ShareItem.Home !in leftOut
                val pictures = ShareItem.Pictures !in leftOut
                val weather = if (home) rest.weather else ownRest.weather
                CartridgeRest(
                    groups = if (ShareItem.Groups in leftOut) ownRest.groups else rest.groups,
                    labels = if (pictures) rest.labels else ownRest.labels,
                    iconOverrides = if (pictures) rest.iconOverrides else ownRest.iconOverrides,
                    background = if (pictures) rest.background else ownRest.background,
                    wallpaperSync = if (home) rest.wallpaperSync else ownRest.wallpaperSync,
                    // Where the weather is, is this phone's own, whatever else it shows.
                    weather =
                        weather.copy(
                            place = ownRest.weather.place,
                            approximateLocation = ownRest.weather.approximateLocation,
                        ),
                    notifications = if (home) rest.notifications else ownRest.notifications,
                    calendar =
                        (if (home) rest.calendar else ownRest.calendar).copy(calendars = ownRest.calendar.calendars),
                    widgetBelow = if (home) rest.widgetBelow else ownRest.widgetBelow,
                    widgetHeightDp = if (home) rest.widgetHeightDp else ownRest.widgetHeightDp,
                    world = if (ShareItem.World in leftOut) ownRest.world else rest.world,
                    pet = if (ShareItem.Pet in leftOut) ownRest.pet else rest.pet,
                )
            }
        val gestures = content.gestures?.copy(searchContacts = own.gestures?.searchContacts ?: false)
        return content.copy(apps = apps, gestures = gestures, rest = rest)
    }

    private val REST_ITEMS =
        setOf(ShareItem.World, ShareItem.Pet, ShareItem.Home, ShareItem.Groups, ShareItem.Pictures)

    private val CartridgeRest.hasOwnPictures: Boolean
        get() = background.image != null || iconOverrides.isNotEmpty() || labels.isNotEmpty()

    /** Without where the weather is: a place picked by name says where someone lives. */
    private fun WeatherSettings.withoutPlace(): WeatherSettings = copy(place = null, approximateLocation = false)

    /**
     * With each app this phone doesn't have by its exact key, but has by its package, as this phone has it: another
     * phone's work profile or a launcher activity of another name is still the same app. The apps in [keep] stay as
     * they are. Apps that end up twice in a list stay only once, the first time.
     */
    private fun CartridgeContent.withAppsMatched(
        installed: Collection<LauncherApp>,
        keep: Set<AppKey>,
    ): CartridgeContent {
        val keys = installed.mapTo(HashSet()) { it.key }
        val byPackage = installed.groupBy { it.key.packageName }
        val match = { key: AppKey ->
            if (key in keys || key in keep) {
                key
            } else {
                byPackage[key.packageName]
                    ?.sortedWith(
                        compareByDescending<LauncherApp> { it.key.activityName == key.activityName }
                            .thenByDescending { it.isMainProfile },
                    )?.firstOrNull()
                    ?.key ?: key
            }
        }
        if (appKeys.all { match(it) == it }) return this
        // Every place a cartridge keeps an app has its key in the same three properties: one walk changes them all.
        val json = SettingsSerializer.json
        val tree = json.encodeToJsonElement(CartridgeContent.serializer(), this)
        return json.decodeFromJsonElement(CartridgeContent.serializer(), tree.withKeys(match))
    }

    private fun JsonElement.withKeys(match: (AppKey) -> AppKey): JsonElement =
        when (this) {
            is JsonObject -> {
                appKey()?.let { key -> appKeyJson(match(key)) }
                    ?: JsonObject(mapValues { (_, value) -> value.withKeys(match) })
            }

            is JsonArray -> {
                // An app that is twice in one list once matched stays once: a favorite, a group's app, an own icon.
                // Only what matching made twice: two shortcuts of one app are two favorites (#265).
                val seen = HashMap<AppKey, Boolean>()
                JsonArray(
                    mapNotNull { element ->
                        val before = element.listedApp()
                        val after = element.withKeys(match)
                        val key = after.listedApp() ?: return@mapNotNull after
                        val matched = key != before
                        val twice = seen[key]?.let { earlierMatched -> matched || earlierMatched } == true
                        if (twice) null else after.also { if (key !in seen) seen[key] = matched }
                    },
                )
            }

            else -> {
                this
            }
        }

    /** The app an element of a list stands for: an app's key itself, or the `app` of an own icon, name or limit. */
    private fun JsonElement.listedApp(): AppKey? = appKey() ?: (this as? JsonObject)?.get("app")?.appKey()

    /** This element as an app's key, if it is one. */
    private fun JsonElement.appKey(): AppKey? {
        if (this !is JsonObject || keys != APP_KEY_PROPERTIES) return null
        return try {
            SettingsSerializer.json.decodeFromJsonElement(AppKey.serializer(), this)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun appKeyJson(key: AppKey): JsonElement =
        SettingsSerializer.json.encodeToJsonElement(AppKey.serializer(), key)

    private val APP_KEY_PROPERTIES = setOf("packageName", "activityName", "userSerial")
}

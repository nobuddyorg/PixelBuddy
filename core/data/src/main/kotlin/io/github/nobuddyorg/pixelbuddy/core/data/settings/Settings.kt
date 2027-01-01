package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.StoredFavorites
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
    /**
     * Shortcuts pinned to home that are favorites too (#265), each with its place among [favorites]; see
     * [FavoriteShortcut]. Valid only on this phone, like the widget's id.
     */
    val favoriteShortcuts: List<FavoriteShortcut> = emptyList(),
    /** Groups among the favorites (#91), and the entry with all of them, each with its place; see [FavoriteGroup]. */
    val favoriteGroups: List<FavoriteGroup> = emptyList(),
) {
    /** Every app this file refers to, e.g. to clean up after uninstalls. */
    val appKeys: Set<AppKey>
        get() =
            favorites.toSet() + favoriteShortcuts.map { it.app } + hidden + groups.apps + iconOverrides.map { it.app } +
                labels.map { it.app } + listOfNotNull(weather.tapApp) + gestures.appKeys + launchPause.apps +
                timeLimits.apps + focus.apps + cartridges.appKeys

    /**
     * Whether a gesture locks the screen now, or will once a cartridge goes in or out (#102): the lock service (#16)
     * stays on while one does.
     */
    val mayLock: Boolean get() = gestures.usesLock || cartridges.usesLock

    /** The cartridges changed by [change] (#102). */
    fun withCartridges(change: (CartridgeSettings) -> CartridgeSettings): Settings =
        copy(cartridges = change(cartridges))

    /** The favorites with the shortcuts (#265) and groups among them, as stored. */
    val storedFavorites: StoredFavorites get() = StoredFavorites(favorites, favoriteShortcuts, favoriteGroups)

    /** All favorites, apps, shortcuts (#265) and groups, in the user's order. */
    val favoriteOrder: List<FavoriteRef> get() = storedFavorites.order

    /** The favorites in [order] (#265); [added] are shortcuts it names that aren't favorites yet. */
    private fun withFavoriteOrder(
        order: List<FavoriteRef>,
        added: List<FavoriteShortcut> = emptyList(),
    ): Settings {
        val stored = storedFavorites.withOrder(order, added)
        return copy(favorites = stored.apps, favoriteShortcuts = stored.shortcuts, favoriteGroups = stored.groups)
    }

    /** Adds [app] at the end of the favorites; unchanged if it is one already. */
    fun withFavorite(app: AppKey): Settings =
        if (app in favorites) this else withFavoriteOrder(favoriteOrder + FavoriteRef.App(app))

    fun withoutFavorite(app: AppKey): Settings = without(FavoriteRef.App(app))

    /**
     * Adds [shortcut], pinned to home, at the end of the favorites (#265); one that is a favorite already keeps its
     * place and gets [shortcut]'s name.
     */
    fun withFavoriteShortcut(shortcut: FavoriteShortcut): Settings {
        val ref = shortcut.ref
        val order = favoriteOrder
        if (ref in order) {
            val renamed = favoriteShortcuts.map { if (it.ref == ref) it.copy(label = shortcut.label) else it }
            return copy(favoriteShortcuts = renamed)
        }
        return withFavoriteOrder(order + ref, listOf(shortcut))
    }

    /** Whether the group [id] is a favorite (#91), or for null the entry with all groups. */
    fun isFavoriteGroup(id: String?): Boolean = favoriteGroups.any { it.id == id }

    /** Adds the group [id] (#91), null for all groups, at the end of the favorites, or takes it off if not [on]. */
    fun withFavoriteGroup(
        id: String?,
        on: Boolean = true,
    ): Settings =
        when {
            !on -> without(FavoriteRef.Group(id))
            isFavoriteGroup(id) -> this
            else -> withFavoriteOrder(favoriteOrder + FavoriteRef.Group(id))
        }

    /** Without the favorite [ref] (#265); unchanged if it is none. */
    fun without(ref: FavoriteRef): Settings {
        val order = favoriteOrder
        return if (ref in order) withFavoriteOrder(order - ref) else this
    }

    /**
     * Without the shortcuts [refs] among the favorites (#265), null for all, also in the cartridges: they are no
     * longer pinned to home, or the settings came from another phone, where they were pinned.
     */
    fun withoutFavoriteShortcuts(refs: Set<FavoriteRef.Shortcut>? = null): Settings {
        val left = storedFavorites.withoutShortcuts(refs)
        return copy(
            favorites = left.apps,
            favoriteShortcuts = left.shortcuts,
            favoriteGroups = left.groups,
            cartridges = cartridges.withoutFavoriteShortcuts(refs),
        )
    }

    /**
     * Moves favorite [app] by [offset] places (negative: up), clamped to the list, counted in the favorites [shown]
     * (#148): the stored list can hold apps home doesn't show (not installed yet, disabled, hidden by a focus), so
     * [app] goes right before (up) or after (down) the shown favorite it moves past.
     */
    fun withFavoriteMoved(
        app: AppKey,
        offset: Int,
        shown: List<AppKey> = favorites,
    ): Settings = withFavoriteMoved(FavoriteRef.App(app), offset, shown.map(FavoriteRef::App))

    /** Moves favorite [ref], an app, a shortcut (#265) or a group, like an app above, counted in the favorites [shown]. */
    fun withFavoriteMoved(
        ref: FavoriteRef,
        offset: Int,
        shown: List<FavoriteRef>,
    ): Settings {
        val order = favoriteOrder
        if (ref !in order) return this
        val from = shown.indexOf(ref)
        if (from < 0) return this
        val to = (from + offset).coerceIn(0, shown.lastIndex)
        val neighbour = shown[to]
        if (to == from || neighbour !in order) return this
        val moved = order - ref
        val at = moved.indexOf(neighbour) + if (to > from) 1 else 0
        return withFavoriteOrder(moved.toMutableList().apply { add(at, ref) })
    }

    /** Hides [app] from home; a hidden app is no favorite, but keeps its group (#91), for when it shows again. */
    fun withHidden(app: AppKey): Settings = withoutFavorite(app).copy(hidden = hidden + app)

    fun withShown(app: AppKey): Settings = copy(hidden = hidden - app)

    /** The groups changed by [change] (#91); one deleted by it is no favorite any more. */
    fun withGroups(change: (GroupSettings) -> GroupSettings): Settings {
        val changed = change(groups)
        val gone = groups.groups.map { it.id } - changed.groups.mapTo(HashSet()) { it.id }
        return gone.fold(copy(groups = changed)) { settings, id -> settings.without(FavoriteRef.Group(id)) }
    }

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

    /** The gestures that find everything on home, after the weather (#276). */
    HowItWorks,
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

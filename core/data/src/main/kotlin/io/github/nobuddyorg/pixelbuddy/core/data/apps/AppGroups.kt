package io.github.nobuddyorg.pixelbuddy.core.data.apps

import kotlinx.serialization.Serializable
import java.util.UUID

/** Where groups show in the list of all apps (#91). Stored in the settings: don't rename. */
@Serializable
enum class GroupPlacement {
    /** All together above the letters. */
    Top,

    /** All together below the letters. */
    Bottom,

    /** Each under the letter of its name, among the apps. */
    Sorted,
}

/** How a tap opens a group in the list of all apps (#91). Stored in the settings: don't rename. */
@Serializable
enum class GroupOpening {
    /** Its apps unfold under it, until another tap. */
    InList,

    /** Its apps pop up over the list, until one starts, Back or a tap beside them. */
    PopUp,
}

/** How groups, or the apps in one, are sorted (#91). Stored in the settings: don't rename. */
@Serializable
enum class GroupOrder {
    /** By name, like the list of all apps. */
    Name,

    /** As they were added, or as the user moved them since. */
    Custom,
}

/**
 * A group of apps (#91), like Games or Chats: [apps] in the user's own order, at first as they were added; they show
 * in it only with [GroupOrder.Custom]. An app is in one group at most, so
 * the list of all apps never shows it twice in groups and its menu can say "Change group".
 */
@Serializable
data class AppGroup(
    /** Stable and never shown (a UUID), as names can repeat. Blank only in a damaged file: such a group is left out. */
    val id: String = "",
    val name: String = "",
    val icon: GroupIcon = GroupIcon.Folder,
    val apps: List<AppKey> = emptyList(),
    /** How its apps are sorted; null as for every group, by [GroupSettings.appOrder]. */
    val appOrder: GroupOrder? = null,
) {
    /** The name to show: cleaned up like a stored one, or [ListSection.GROUPS] where a damaged file left none. */
    val shownName: String get() = clean(name) ?: ListSection.GROUPS

    /** Without [keys]; this one if it has none of them. */
    internal fun without(keys: Set<AppKey>): AppGroup =
        if (apps.none { it in keys }) this else copy(apps = apps.filterNot { it in keys })

    companion object {
        /** Longer names are cut: a group's row shows its name on one line, with its count after it. */
        const val MAX_NAME: Int = 30

        fun newId(): String = UUID.randomUUID().toString()

        /** [name] as stored, cleaned like an app's own name (#99); null if nothing is left. */
        fun clean(name: String): String? = cleanName(name, MAX_NAME)
    }
}

/**
 * The user's app groups (#91), in their own order, and how they show in the list of all apps: no groups until the user
 * makes one. Placement, visibility and how they open are the same for every group, so there is one place to look for
 * them; only the order of its apps a group can have for itself.
 */
@Serializable
data class GroupSettings(
    val groups: List<AppGroup> = emptyList(),
    val placement: GroupPlacement = GroupPlacement.Top,
    /** Grouped apps also keep their place among the letters; off: they show only inside their group. */
    val appsInList: Boolean = false,
    val opening: GroupOpening = GroupOpening.InList,
    /** How the groups themselves are sorted; among the apps ([GroupPlacement.Sorted]) always by name. */
    val order: GroupOrder = GroupOrder.Name,
    /** How the apps in a group are sorted that has no [AppGroup.appOrder] of its own. */
    val appOrder: GroupOrder = GroupOrder.Name,
) {
    /** Every app in a group, e.g. to clean up after uninstalls. */
    val apps: Set<AppKey> get() = groups.flatMapTo(HashSet()) { it.apps }

    /** The group of each app: the first that lists it (a damaged file may list one twice), never one without an id. */
    val groupOf: Map<AppKey, AppGroup>
        get() =
            buildMap {
                groups.filter { it.id.isNotBlank() }.forEach { group -> group.apps.forEach { putIfAbsent(it, group) } }
            }

    /** The group with [id], if there is one. */
    fun group(id: String): AppGroup? = if (id.isBlank()) null else groups.firstOrNull { it.id == id }

    /** Adds [group], or puts it in place of the one with its id; its apps leave every other group. */
    fun withGroup(group: AppGroup): GroupSettings {
        val added = group.copy(apps = group.apps.distinct())
        val moved = added.apps.toSet()
        val others = groups.map { if (it.id == added.id) added else it.without(moved) }
        return copy(groups = if (groups.any { it.id == added.id }) others else others + added)
    }

    /**
     * Puts [app] at the end of group [id], out of any other; null takes it out of its group. An unknown [id] changes
     * nothing: the group may have been deleted meanwhile.
     */
    fun withApp(
        app: AppKey,
        id: String?,
    ): GroupSettings {
        if (id != null && group(id) == null) return this
        return copy(
            groups =
                groups.map { group ->
                    when {
                        group.id == id -> if (app in group.apps) group else group.copy(apps = group.apps + app)
                        else -> group.without(setOf(app))
                    }
                },
        )
    }

    /** Group [id] called [name], cleaned up by [AppGroup.clean]; a blank name keeps the one it has. */
    fun renamed(
        id: String,
        name: String,
    ): GroupSettings {
        val clean = AppGroup.clean(name) ?: return this
        return copy(groups = groups.map { if (it.id == id) it.copy(name = clean) else it })
    }

    fun withIcon(
        id: String,
        icon: GroupIcon,
    ): GroupSettings = copy(groups = groups.map { if (it.id == id) it.copy(icon = icon) else it })

    /** Group [id] with its apps sorted by [order]; null as for every group. */
    fun withAppOrder(
        id: String,
        order: GroupOrder?,
    ): GroupSettings = copy(groups = groups.map { if (it.id == id) it.copy(appOrder = order) else it })

    /** The groups as they are sorted, by [order]. */
    fun sortedGroups(sorter: AppSorter): List<AppGroup> =
        when (order) {
            GroupOrder.Name -> groups.sortedWith(compareBy(sorter.labelOrder) { it.shownName })
            GroupOrder.Custom -> groups
        }

    /** How the apps of [group] are sorted: by its own order, or the one for every group. */
    fun appOrderOf(group: AppGroup): GroupOrder = group.appOrder ?: appOrder

    /** [apps], those of [group] by name, as they are sorted in it. */
    fun sortedApps(
        group: AppGroup,
        apps: List<LauncherApp>,
    ): List<LauncherApp> =
        when (appOrderOf(group)) {
            GroupOrder.Name -> {
                apps
            }

            GroupOrder.Custom -> {
                val places = group.apps.withIndex().associate { (index, key) -> key to index }
                apps.sortedBy { places[it.key] ?: Int.MAX_VALUE }
            }
        }

    /** Moves group [id] by [offset] places in the user's own order, counted in the groups [shown] (see [moved]). */
    fun withGroupMoved(
        id: String,
        offset: Int,
        shown: List<String>,
    ): GroupSettings {
        val ids = groups.map { it.id }.moved(id, offset, shown)
        return copy(groups = groups.sortedBy { ids.indexOf(it.id) })
    }

    /** Moves [app] by [offset] places in the own order of group [id], counted in its apps [shown] (see [moved]). */
    fun withAppMoved(
        id: String,
        app: AppKey,
        offset: Int,
        shown: List<AppKey>,
    ): GroupSettings =
        copy(groups = groups.map { if (it.id == id) it.copy(apps = it.apps.moved(app, offset, shown)) else it })

    /** Without group [id]; its apps go back to the list, none is uninstalled. */
    fun without(id: String): GroupSettings = copy(groups = groups.filterNot { it.id == id })

    /** Without [apps] in any group (they were uninstalled); the groups stay, also when nothing is left in them. */
    fun withoutApps(apps: Set<AppKey>): GroupSettings =
        if (groups.none { group -> group.apps.any { it in apps } }) {
            this
        } else {
            copy(groups = groups.map { it.without(apps) })
        }
}

/**
 * This list with [item] moved by [offset] places (negative: up), clamped to the list, counted in the items [shown]
 * (#148): a stored list can hold some that don't show (an app not installed yet, disabled, hidden by a focus), so
 * [item] goes right before (up) or after (down) the shown one it moves past. Unchanged if there is nowhere to go.
 */
internal fun <T> List<T>.moved(
    item: T,
    offset: Int,
    shown: List<T>,
): List<T> {
    val from = shown.indexOf(item)
    if (from < 0 || item !in this) return this
    val to = (from + offset).coerceIn(0, shown.lastIndex)
    val neighbour = shown[to]
    if (to == from || neighbour !in this) return this
    val rest = this - item
    val at = rest.indexOf(neighbour) + if (to > from) 1 else 0
    return rest.toMutableList().apply { add(at, item) }
}

/**
 * The pixel symbols a group can show (#91), drawn like the search's settings gear: 8 × 8 [pixels], `X` for a pixel.
 * Pictures, not letters, as the pixel font has none of these. Stored in the settings by name: don't rename.
 */
@Serializable
enum class GroupIcon(
    val pixels: List<String>,
) {
    Folder(
        listOf(
            "........",
            "XXX.....",
            "X..XXXXX",
            "X......X",
            "X......X",
            "X......X",
            "XXXXXXXX",
            "........",
        ),
    ),
    Games(
        listOf(
            "........",
            ".XXXXXX.",
            "XX.XXXXX",
            "X...XX.X",
            "XX.XX.XX",
            "XXXXXXXX",
            "XXX..XXX",
            "........",
        ),
    ),
    Chat(
        listOf(
            ".XXXXXX.",
            "X......X",
            "X.X..X.X",
            "X......X",
            ".XXXXXX.",
            ".XX.....",
            ".X......",
            "........",
        ),
    ),
    Work(
        listOf(
            "........",
            "..XXXX..",
            "..X..X..",
            "XXXXXXXX",
            "X......X",
            "XXX..XXX",
            "X......X",
            "XXXXXXXX",
        ),
    ),
    Media(
        listOf(
            "XXXXXXXX",
            "X......X",
            "X.XX...X",
            "X.XXXX.X",
            "X.XXXX.X",
            "X.XX...X",
            "X......X",
            "XXXXXXXX",
        ),
    ),
    Music(
        listOf(
            "..XXXXXX",
            "..XXXXXX",
            "..X....X",
            "..X....X",
            ".XX...XX",
            "XXX..XXX",
            "XXX..XXX",
            ".X....X.",
        ),
    ),
    Photos(
        listOf(
            "........",
            "..XXX...",
            "XXXXXXXX",
            "X..XX..X",
            "X.X..X.X",
            "X..XX..X",
            "XXXXXXXX",
            "........",
        ),
    ),
    Tools(
        listOf(
            ".....X.X",
            ".....X.X",
            "....XXXX",
            "...XXX..",
            "..XXX...",
            ".XXX....",
            "XXX.....",
            ".X......",
        ),
    ),
    Social(
        listOf(
            "........",
            ".XX..XX.",
            ".XX..XX.",
            "........",
            ".XX..XX.",
            "XXXXXXXX",
            "XXXXXXXX",
            "........",
        ),
    ),
    Shopping(
        listOf(
            "..XXXX..",
            ".X....X.",
            "XXXXXXXX",
            "X......X",
            "X......X",
            "X......X",
            "X......X",
            "XXXXXXXX",
        ),
    ),
    Finance(
        listOf(
            "........",
            "XXXXXXXX",
            "X......X",
            "X..XX..X",
            "X..XX..X",
            "X......X",
            "XXXXXXXX",
            "........",
        ),
    ),
    Travel(
        listOf(
            "...XX...",
            "...XX...",
            ".XXXXXX.",
            "XXXXXXXX",
            "...XX...",
            "...XX...",
            "..XXXX..",
            "........",
        ),
    ),
    News(
        listOf(
            "XXXXXXX.",
            "X.....XX",
            "X.XXX.XX",
            "X.....XX",
            "X.XXX.XX",
            "X.XXX.XX",
            "X.....XX",
            "XXXXXXX.",
        ),
    ),
    Health(
        listOf(
            "........",
            ".XX..XX.",
            "XXXXXXXX",
            "XXXXXXXX",
            ".XXXXXX.",
            "..XXXX..",
            "...XX...",
            "........",
        ),
    ),
    Books(
        listOf(
            "........",
            "XXXXXX..",
            "X....X..",
            "XXXXXXX.",
            ".X....X.",
            "XXXXXXXX",
            "X......X",
            "XXXXXXXX",
        ),
    ),
    Learning(
        listOf(
            "..XXXX..",
            ".X....X.",
            "X......X",
            "X......X",
            ".X....X.",
            "..XXXX..",
            "..XXXX..",
            "...XX...",
        ),
    ),
    Food(
        listOf(
            ".X.X..X.",
            ".X.X.XX.",
            ".X.X.XX.",
            ".XXX.XX.",
            "..X..XX.",
            "..X...X.",
            "..X...X.",
            "..X...X.",
        ),
    ),
    Sport(
        listOf(
            "........",
            ".X....X.",
            "XX....XX",
            "XXXXXXXX",
            "XXXXXXXX",
            "XX....XX",
            ".X....X.",
            "........",
        ),
    ),
    Home(
        listOf(
            "...XX...",
            "..XXXX..",
            ".XXXXXX.",
            "XXXXXXXX",
            ".X....X.",
            ".X.XX.X.",
            ".X.XX.X.",
            ".XXXXXX.",
        ),
    ),
    System(
        listOf(
            "..X..X..",
            ".XXXXXX.",
            "XXX..XXX",
            ".X....X.",
            ".X....X.",
            "XXX..XXX",
            ".XXXXXX.",
            "..X..X..",
        ),
    ),
    Star(
        listOf(
            "...XX...",
            "...XX...",
            "XXXXXXXX",
            ".XXXXXX.",
            "..XXXX..",
            ".XX..XX.",
            ".X....X.",
            "........",
        ),
    ),
}

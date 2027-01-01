package io.github.nobuddyorg.pixelbuddy.core.data.apps

import kotlinx.serialization.Serializable

/**
 * A shortcut pinned to home that is one of the favorites (#265), e.g. a browser's page or a chat. Stored in a list of
 * its own next to the favorite apps, not as a second kind of favorite: a version that doesn't know it reads the file
 * as before and shows the apps, in their order. [position] is its place among all favorites, apps and shortcuts.
 * Like the widget's id, a pinned shortcut is valid only on the phone it was pinned on: a file from another phone brings
 * none (see SettingsArchive.fromAnotherPhone). The property names are part of the settings file format: don't rename.
 */
@Serializable
data class FavoriteShortcut(
    /** The app the shortcut belongs to; it goes with the app's other entries once the app is uninstalled. */
    val app: AppKey,
    /** The app's own id of the shortcut. */
    val id: String,
    /** Its name when it was added, shown on home without asking the app each time. */
    val label: String = "",
    val position: Int = Int.MAX_VALUE,
) {
    val ref: FavoriteRef.Shortcut get() = FavoriteRef.Shortcut(app, id)
}

/**
 * An app group (#91) that is one of the favorites, or, without an [id], the one entry that holds every group. Stored
 * like a [FavoriteShortcut], in a list of its own with its place among all favorites, so a version that doesn't know it
 * still shows the others in their order. A group that is gone, or not in the cartridge's groups, just doesn't show.
 * The property names are part of the settings file format: don't rename.
 */
@Serializable
data class FavoriteGroup(
    /** The group's id; null for all groups. */
    val id: String? = null,
    val position: Int = Int.MAX_VALUE,
) {
    val ref: FavoriteRef.Group get() = FavoriteRef.Group(id)
}

/**
 * One favorite (#265), as home orders, moves and removes them: an app, a shortcut pinned to home, or a group. Never
 * stored.
 */
sealed interface FavoriteRef {
    /** The app it is or belongs to; null for a group. */
    val app: AppKey?

    data class App(
        override val app: AppKey,
    ) : FavoriteRef

    data class Shortcut(
        override val app: AppKey,
        val id: String,
    ) : FavoriteRef

    /** The group [id], or all groups for null. */
    data class Group(
        val id: String?,
    ) : FavoriteRef {
        override val app: AppKey? get() = null
    }
}

/**
 * The favorites as the settings store them (#265): [apps] in their order, as always, and [shortcuts] and [groups], each
 * with its place among all of them. Every change goes through [order] and [withOrder], so the places stay right.
 */
data class StoredFavorites(
    val apps: List<AppKey>,
    val shortcuts: List<FavoriteShortcut>,
    val groups: List<FavoriteGroup> = emptyList(),
) {
    /**
     * All favorites in the user's order: the apps, each once, and every shortcut and group put in at its place, from
     * the first place on. A place past the end (a version without shortcuts removed apps meanwhile) is the end.
     */
    val order: List<FavoriteRef>
        get() {
            val all: MutableList<FavoriteRef> = apps.distinct().mapTo(ArrayList(), FavoriteRef::App)
            val placed = shortcuts.map { it.ref to it.position } + groups.map { it.ref to it.position }
            placed
                .distinctBy { (ref, _) -> ref }
                .sortedBy { (_, position) -> position }
                .forEach { (ref, position) -> all.add(position.coerceIn(0, all.size), ref) }
            return all
        }

    /** The shortcut behind [ref], if it is one of these. */
    fun shortcut(ref: FavoriteRef.Shortcut): FavoriteShortcut? = shortcuts.firstOrNull { it.ref == ref }

    /**
     * The favorites in [order], which holds some of [order]'s own and new ones: the apps in that order, and each
     * shortcut and group with its place in it. [added] are shortcuts [order] may name that aren't stored yet.
     */
    fun withOrder(
        order: List<FavoriteRef>,
        added: List<FavoriteShortcut> = emptyList(),
    ): StoredFavorites {
        val known = (shortcuts + added).associateBy { it.ref }
        val unique = order.distinct()
        return StoredFavorites(
            apps = unique.filterIsInstance<FavoriteRef.App>().map { it.app },
            shortcuts =
                unique.mapIndexedNotNull { index, ref ->
                    (ref as? FavoriteRef.Shortcut)?.let(known::get)?.copy(position = index)
                },
            groups =
                unique.mapIndexedNotNull { index, ref ->
                    (ref as? FavoriteRef.Group)?.let { FavoriteGroup(it.id, index) }
                },
        )
    }

    /** Without the apps [keys] and their shortcuts (they were uninstalled); unchanged if it has none of them. */
    fun withoutApps(keys: Set<AppKey>): StoredFavorites =
        if (apps.none { it in keys } && shortcuts.none { it.app in keys }) {
            this
        } else {
            withOrder(order.filterNot { it.app in keys })
        }

    /** Without the shortcuts [refs], null for all; the others keep their order. Unchanged if it has none of them. */
    fun withoutShortcuts(refs: Set<FavoriteRef.Shortcut>? = null): StoredFavorites =
        if (shortcuts.none { refs == null || it.ref in refs }) {
            this
        } else {
            withOrder(order.filterNot { it is FavoriteRef.Shortcut && (refs == null || it in refs) })
        }

    /** Every app the favorites refer to, also through a shortcut. */
    val appKeys: Set<AppKey> get() = apps.toSet() + shortcuts.map { it.app }
}

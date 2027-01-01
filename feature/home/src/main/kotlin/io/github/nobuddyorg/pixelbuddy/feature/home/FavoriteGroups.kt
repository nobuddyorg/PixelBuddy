package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeFavorite
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp

/** Row ids of the favorites start with this. */
internal const val FAVORITE_ROW = "favorite/"

/** Row ids of the apps in a group open among the favorites start with this: they are no favorites themselves. */
internal const val FAVORITE_GROUP_ROW = "favoritegroup/"

/**
 * One row of the favorites: an app or a shortcut, a group (#91) or the entry with all groups, or what one of those
 * holds while it is open in place, [depth] steps in from the favorites. [key] is the row's key in the lazy list and the
 * row id of its menu; a group is open by its key, as one can be a favorite and among all groups too.
 */
internal sealed interface FavoriteRow {
    val key: String
    val depth: Int get() = 0

    data class App(
        override val key: String,
        val app: LauncherApp,
        override val depth: Int = 0,
    ) : FavoriteRow

    data class Shortcut(
        override val key: String,
        val favorite: HomeFavorite.Shortcut,
    ) : FavoriteRow

    /** A group's header; [favorite] if it is one itself, null among all groups. */
    data class Group(
        override val key: String,
        val group: HomeGroup,
        val open: Boolean,
        val favorite: HomeFavorite.Group?,
        override val depth: Int = 0,
    ) : FavoriteRow

    data class AllGroups(
        override val key: String,
        val favorite: HomeFavorite.AllGroups,
        val open: Boolean,
    ) : FavoriteRow
}

/** The rows of [favorites], in their order; the groups in [open], by their row's key, with what they hold. */
internal fun favoriteRows(
    favorites: List<HomeFavorite>,
    open: Set<String>,
): List<FavoriteRow> =
    buildList {
        fun addGroup(row: FavoriteRow.Group) {
            add(row)
            if (!row.open) return
            row.group.apps.forEach { app ->
                add(FavoriteRow.App(FAVORITE_GROUP_ROW + row.key + "/" + app.key.id, app, row.depth + 1))
            }
        }
        favorites.forEach { favorite ->
            val key = FAVORITE_ROW + favorite.id
            when (favorite) {
                is HomeFavorite.App -> {
                    add(FavoriteRow.App(key, favorite.app))
                }

                is HomeFavorite.Shortcut -> {
                    add(FavoriteRow.Shortcut(key, favorite))
                }

                is HomeFavorite.Group -> {
                    addGroup(FavoriteRow.Group(key, favorite.group, key in open, favorite))
                }

                is HomeFavorite.AllGroups -> {
                    add(FavoriteRow.AllGroups(key, favorite, key in open))
                    if (key in open) {
                        favorite.groups.forEach { group ->
                            val inside = key + "/" + group.id
                            addGroup(FavoriteRow.Group(inside, group, inside in open, favorite = null, depth = 1))
                        }
                    }
                }
            }
        }
    }

/** The name home shows for this favorite: the one with all groups is named like their section in the list. */
@Composable
internal fun HomeFavorite.shownLabel(): String =
    if (this is HomeFavorite.AllGroups) stringResource(R.string.home_groups) else label

/** The symbol of the entry with all groups: four tiles, unlike any group's own. */
internal val AllGroupsPixels: List<String> =
    listOf(
        "XXX..XXX",
        "XXX..XXX",
        "XXX..XXX",
        "........",
        "........",
        "XXX..XXX",
        "XXX..XXX",
        "XXX..XXX",
    )

/**
 * The long-press menu of a group among the favorites, or of the entry with all groups, called [title]: it moves among
 * the favorites ([favorite] is its place), leaves them, which deletes nothing, or is edited ([editLabel]).
 */
@Composable
internal fun FavoriteGroupMenu(
    title: String,
    favorite: FavoritePosition,
    editLabel: String,
    onMove: (Int) -> Unit,
    onReorder: () -> Unit,
    onRemove: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    FavoriteMenu(title, favorite, onMove, onReorder, onDismiss) { pick ->
        MenuItem(stringResource(R.string.home_menu_remove_favorite)) { pick(onRemove) }
        MenuItem(editLabel) { pick(onEdit) }
    }
}

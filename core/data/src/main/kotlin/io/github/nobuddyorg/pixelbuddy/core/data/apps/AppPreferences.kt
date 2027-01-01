package io.github.nobuddyorg.pixelbuddy.core.data.apps

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Something stored per app that goes once the app is uninstalled: the settings' entries, and the launch counts behind
 * the most used apps in the search ([MostUsedApps]). [AppRepository] cleans them up after every load.
 */
interface PerAppData {
    /** Every app with something stored here. */
    suspend fun storedApps(): Set<AppKey>

    /** Removes all stored entries of [apps] (they were uninstalled). */
    suspend fun forget(apps: Set<AppKey>)
}

/**
 * The stored choices [AppRepository] needs: favorites (also shortcuts, #265, and groups), hidden apps, names, groups and the
 * cleanup after uninstalls.
 */
interface AppPreferences : PerAppData {
    /** Favorites in the user's order. */
    val favorites: Flow<List<AppKey>>

    /** Shortcuts pinned to home among the favorites (#265), each with its place among them. */
    val favoriteShortcuts: Flow<List<FavoriteShortcut>> get() = flowOf(emptyList())

    /** The groups among the favorites (#91), each with its place among them. */
    val favoriteGroups: Flow<List<FavoriteGroup>> get() = flowOf(emptyList())

    val hidden: Flow<Set<AppKey>>

    /** Names the user gave apps (#99), shown instead of their own. */
    val labels: Flow<Map<AppKey, String>> get() = flowOf(emptyMap())

    /** The app groups (#91) and where they show. */
    val groups: Flow<GroupSettings> get() = flowOf(GroupSettings())

    /** Every app the stored settings refer to, except apps still waiting to be installed. */
    override suspend fun storedApps(): Set<AppKey>

    /** [apps] are installed now; apps waiting for their install (see [storedApps]) stop waiting. */
    suspend fun installed(apps: Set<AppKey>) = Unit

    /** [shortcuts] among the favorites are no longer pinned to home (#265): they go, also from the cartridges. */
    suspend fun forgetShortcuts(shortcuts: Set<FavoriteRef.Shortcut>) = Unit
}

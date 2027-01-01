package io.github.nobuddyorg.pixelbuddy.core.data.apps

import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [AppPreferences]. */
internal class FakeAppPreferences : AppPreferences {
    override val favorites = MutableStateFlow(emptyList<AppKey>())
    override val hidden = MutableStateFlow(emptySet<AppKey>())
    override val labels = MutableStateFlow(emptyMap<AppKey, String>())
    override val groups = MutableStateFlow(GroupSettings())
    override val favoriteShortcuts = MutableStateFlow(emptyList<FavoriteShortcut>())
    override val favoriteGroups = MutableStateFlow(emptyList<FavoriteGroup>())
    val forgotten = mutableListOf<Set<AppKey>>()

    override suspend fun forgetShortcuts(shortcuts: Set<FavoriteRef.Shortcut>) {
        favoriteShortcuts.value = favoriteShortcuts.value.filterNot { it.ref in shortcuts }
    }

    override suspend fun storedApps(): Set<AppKey> = favorites.value.toSet() + hidden.value + groups.value.apps

    override suspend fun forget(apps: Set<AppKey>) {
        if (apps.isEmpty()) return
        forgotten += apps
        favorites.value -= apps
        hidden.value -= apps
        groups.value = groups.value.withoutApps(apps)
    }
}

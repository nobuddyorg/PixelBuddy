package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.content.ActivityNotFoundException
import android.graphics.Rect
import android.os.Bundle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * What home shows: favorites in the user's order and all apps sorted, both without hidden apps. The [hidden] ones
 * are only found by the search. The list of all apps is [sections], with the groups (#91); [apps] are every app home
 * shows, also those only in a group, for the search and the settings.
 */
data class HomeApps(
    val favorites: List<LauncherApp> = emptyList(),
    val apps: List<AppListEntry> = emptyList(),
    val hidden: List<AppListEntry> = emptyList(),
    /** The last app started (#69), unless it is hidden or gone. */
    val last: LauncherApp? = null,
    /** Every group (#91), by name, with the apps it shows; empty ones too, for the long-press menu's group picker. */
    val groups: List<HomeGroup> = emptyList(),
    /** The list of all apps (#91): its sections in order, with their apps and groups. */
    val sections: List<ListSection> = ListSection.of(apps),
    /**
     * What home shows as favorites, in the user's order: the [favorites], and the shortcuts pinned to home (#265) and
     * the groups among them. Only shortcuts of apps home shows, and groups with such apps.
     */
    val favoriteItems: List<HomeFavorite> = favorites.map(HomeFavorite::App),
    /** How a tap opens a group (#91). */
    val groupOpening: GroupOpening = GroupOpening.InList,
) {
    /**
     * Home without [apps]: not among the favorites, the list, the hidden ones, in a group or as the last app (#95). A
     * group without any app left isn't shown, as if it had none.
     */
    fun without(apps: Set<AppKey>): HomeApps {
        if (apps.isEmpty()) return this
        return HomeApps(
            favorites = favorites.filterNot { it.key in apps },
            apps = this.apps.filterNot { it.app.key in apps },
            hidden = hidden.filterNot { it.app.key in apps },
            last = last?.takeUnless { it.key in apps },
            groups = groups.map { it.without(apps) },
            sections = sections.mapNotNull { it.without(apps) },
            favoriteItems = favoriteItems.mapNotNull { it.without(apps) },
            groupOpening = groupOpening,
        )
    }
}

/**
 * One of home's favorites (#265): an app, a shortcut pinned to home, which belongs to its [app], a group, or the one
 * entry that holds every group.
 */
sealed interface HomeFavorite {
    /** Null for a group. */
    val app: LauncherApp?

    /** What the settings know it by. */
    val ref: FavoriteRef

    /** Unique among the favorites, e.g. for list keys. */
    val id: String

    /** The name home shows; for all groups only their mark, [ListSection.GROUPS], as home names them in its language. */
    val label: String

    /** Without the apps [keys], e.g. those a focus hides (#95); null if nothing is left of it. */
    fun without(keys: Set<AppKey>): HomeFavorite? = takeUnless { app?.key in keys }

    data class App(
        override val app: LauncherApp,
    ) : HomeFavorite {
        override val ref: FavoriteRef get() = FavoriteRef.App(app.key)
        override val id: String get() = app.key.id
        override val label: String get() = app.label
    }

    data class Shortcut(
        val shortcut: AppShortcut,
    ) : HomeFavorite {
        override val app: LauncherApp get() = shortcut.app
        override val ref: FavoriteRef get() = FavoriteRef.Shortcut(app.key, shortcut.id)
        override val id: String get() = shortcut.key
        override val label: String get() = shortcut.label
    }

    data class Group(
        val group: HomeGroup,
    ) : HomeFavorite {
        override val app: LauncherApp? get() = null
        override val ref: FavoriteRef get() = FavoriteRef.Group(group.id)
        override val id: String get() = "group/" + group.id
        override val label: String get() = group.name

        override fun without(keys: Set<AppKey>): HomeFavorite? =
            group.without(keys).takeIf { it.apps.isNotEmpty() }?.let(::Group)
    }

    /** Every one of the [groups] that has apps, in their order. */
    data class AllGroups(
        val groups: List<HomeGroup>,
    ) : HomeFavorite {
        override val app: LauncherApp? get() = null
        override val ref: FavoriteRef get() = FavoriteRef.Group(null)
        override val id: String get() = "groups"
        override val label: String get() = ListSection.GROUPS

        override fun without(keys: Set<AppKey>): HomeFavorite? = of(groups.map { it.without(keys) })

        companion object {
            /** All of [groups] that have apps; null if none has. */
            fun of(groups: List<HomeGroup>): AllGroups? =
                groups.filter { it.apps.isNotEmpty() }.takeIf { it.isNotEmpty() }?.let(::AllGroups)
        }
    }
}

/**
 * All launchable apps, sorted and live-updated, combined with the user's favorites, hidden apps, groups (#91) and the
 * names the user gave apps (#99): everything that gets an app from here (home, the search, the settings) shows those
 * names and sorts by them, in groups too.
 */
class AppRepository(
    private val source: AppSource,
    private val preferences: AppPreferences,
    private val locale: () -> Locale = Locale::getDefault,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** Called before every (re)load, e.g. to let the icon cache re-check icons. */
    private val onReload: () -> Unit = {},
    /** Called with every installed app after each load, e.g. to drop cached icons of removed apps. */
    private val onLoaded: (List<LauncherApp>) -> Unit = {},
    /** Remembers the last app started, for home (#69). */
    private val history: LaunchHistory = InMemoryLaunchHistory(),
    /** More stores with entries per app, cleaned up after uninstalls like the settings: the most used apps. */
    private val appData: List<PerAppData> = emptyList(),
    /**
     * Lives as long as the app's process: package and profile changes are counted in it also while nothing collects,
     * so home coming back after no change gets the apps it had without loading them again, and without [onReload]
     * (#163). Counting is all it does meanwhile. Null: every new collector loads them anew (tests).
     */
    private val watch: CoroutineScope? = null,
) {
    /** Package and profile changes seen since the start, while [watch] lives. */
    private val changeCount = MutableStateFlow(0)

    /** The last load and the [changeCount] it was for; only touched under [loading]. */
    private var lastLoad: Pair<Int, List<LauncherApp>>? = null
    private val loading = Mutex()

    init {
        watch?.launch { source.changes().collect { changeCount.update { it + 1 } } }
    }

    /**
     * Loads the apps ahead of home, in [watch], so a cold start loads them while the settings are still read instead of
     * only once home is composed after that; home then gets them from this load, as from any earlier one (#163). Does
     * nothing more without [watch], or once they are loaded and nothing changed. If it fails, home loads them itself.
     */
    fun preload() {
        watch?.launch(dispatcher) {
            try {
                appsAt(changeCount.value)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Home's own load tries again and reports what goes wrong.
            }
        }
    }

    /** Every installed app, loaded again only after a change since the last load (#163), once for every collector. */
    private suspend fun appsAt(changes: Int): List<LauncherApp> =
        loading.withLock {
            lastLoad?.takeIf { it.first == changes }?.second ?: load().also { lastLoad = changes to it }
        }

    private suspend fun load(): List<LauncherApp> {
        onReload()
        return source.loadApps().also { apps ->
            forgetRemoved(apps)
            forgetUnpinned(apps)
            onLoaded(apps)
        }
    }

    /**
     * Drops favorite shortcuts (#265) that are no longer pinned to home or can't be started any more, e.g. a chat that
     * was deleted. Only where that can be known: not in a paused profile, and only while PixelBuddy is the home app.
     */
    private suspend fun forgetUnpinned(apps: List<LauncherApp>) {
        val stored = preferences.favoriteShortcuts.first()
        if (stored.isEmpty()) return
        val byKey = apps.associateBy { it.key }
        // One question per package and profile: pins belong to a package.
        val pinned = HashMap<Pair<String, Long>, Set<String>?>()
        val gone =
            stored
                .filter { favorite ->
                    val app = byKey[favorite.app]?.takeIf { it.state != AppState.ProfilePaused } ?: return@filter false
                    val ids =
                        pinned.getOrPut(app.key.packageName to app.key.userSerial) {
                            source.pinnedShortcutIds(app)
                        }
                    ids != null && favorite.id !in ids
                }.mapTo(HashSet()) { it.ref }
        preferences.forgetShortcuts(gone)
    }

    /**
     * Every installed app, hidden ones included, under the name the user gave it; reloads on every package or
     * profile change and when the phone's language changes, which changes the apps' own names (#238). A new name
     * given here only sorts the list again: no reload, no cleanup.
     */
    private val installed: Flow<List<AppListEntry>> =
        if (watch != null) {
            changeCount.map(::appsAt)
        } else {
            source
                .changes()
                .onStart { emit(Unit) }
                .conflate()
                .map { load() }
        }.combine(preferences.labels) { apps, labels ->
            AppSorter(locale()).sort(apps.map { app -> labels[app.key]?.let { app.copy(label = it) } ?: app })
        }.flowOn(dispatcher)

    /** Home content. Collect only while home is visible. */
    val home: Flow<HomeApps> =
        combine(
            installed,
            combine(
                preferences.favorites,
                preferences.favoriteShortcuts,
                preferences.favoriteGroups,
                ::StoredFavorites,
            ),
            preferences.hidden,
            history.last,
            preferences.groups,
        ) { apps, stored, hidden, last, groupSettings ->
            val (hiddenApps, visible) = apps.partition { it.app.key in hidden }
            val byKey = visible.associateBy { it.app.key }
            // A hidden app keeps its group but isn't shown in it, like everywhere else on home.
            val sorter = AppSorter(locale())
            val groups = HomeList.groups(visible, groupSettings, sorter)
            // Each once, whatever the preferences hold: home keys its rows by app (#226), and by shortcut (#265).
            val favoriteItems =
                stored.order.mapNotNull { ref ->
                    when (ref) {
                        is FavoriteRef.App -> {
                            byKey[ref.app]?.app?.let(HomeFavorite::App)
                        }

                        is FavoriteRef.Group -> {
                            if (ref.id == null) {
                                HomeFavorite.AllGroups.of(groups)
                            } else {
                                groups.firstOrNull { it.id == ref.id && it.apps.isNotEmpty() }?.let(HomeFavorite::Group)
                            }
                        }

                        is FavoriteRef.Shortcut -> {
                            val app = byKey[ref.app]?.app ?: return@mapNotNull null
                            stored.shortcut(ref)?.let { shortcut ->
                                val label = shortcut.label.ifBlank { app.label }
                                HomeFavorite.Shortcut(AppShortcut(app, shortcut.id, label, pinned = true))
                            }
                        }
                    }
                }
            HomeApps(
                favorites = favoriteItems.filterIsInstance<HomeFavorite.App>().map { it.app },
                apps = visible,
                hidden = hiddenApps,
                last = last?.let { byKey[it]?.app },
                groups = groups,
                sections = HomeList.arrange(visible, groups, groupSettings, sorter),
                favoriteItems = favoriteItems,
                groupOpening = groupSettings.opening,
            )
        }.distinctUntilChanged()
            // Grouping, arranging and comparing every app is no work for the main thread, which collects this: at a
            // cold start it is busy drawing home.
            .flowOn(dispatcher)

    /** Hidden apps that are installed, in list order, e.g. to show them again from the settings. */
    val hiddenApps: Flow<List<LauncherApp>> =
        combine(installed, preferences.hidden) { apps, hidden ->
            apps.map { it.app }.filter { it.key in hidden }
        }.distinctUntilChanged()

    /**
     * Drops stored entries (favorites, hidden apps, groups, overrides, names, launch counts) of uninstalled apps. Only
     * apps that are really gone count: not ones on a paused work profile, still being restored, or on unmounted
     * storage.
     */
    private suspend fun forgetRemoved(apps: List<LauncherApp>) {
        val present = apps.mapTo(HashSet()) { it.key }
        preferences.installed(present)
        (listOf(preferences) + appData).forEach { data ->
            val stored = data.storedApps()
            if (stored.isNotEmpty()) data.forget(stored.filterTo(HashSet()) { it !in present && source.isRemoved(it) })
        }
    }

    /** Starts [app]. Never throws: a removed, disabled or unavailable app gives [LaunchResult.Failed]. */
    fun launch(
        app: LauncherApp,
        sourceBounds: Rect? = null,
        options: Bundle? = null,
    ): LaunchResult =
        attempt { source.start(app.component, app.user, sourceBounds, options) }.also { result ->
            if (result is LaunchResult.Launched && keepsLastApp) history.record(app.key)
        }

    /** Whether home shows the last app, so it is kept (#160); see [keepLastAppWhile]. */
    @Volatile
    private var keepsLastApp = true

    /**
     * Keeps the last started app only while [shown] says home shows it, and forgets it whenever [shown] turns false,
     * however that happens (the settings, an import), so nothing is written to the phone for an option that is off
     * (#160). Runs as long as [shown] does.
     */
    suspend fun keepLastAppWhile(shown: Flow<Boolean>) {
        shown.distinctUntilChanged().collect { on ->
            keepsLastApp = on
            if (!on) history.clear()
        }
    }

    /** Opens the system's app info screen for [app]. */
    fun openDetails(
        app: LauncherApp,
        sourceBounds: Rect? = null,
    ): LaunchResult = attempt { source.showDetails(app.component, app.user, sourceBounds) }

    /** The shortcuts of all [apps], for the search (#69), read off the main thread. */
    suspend fun allShortcuts(apps: List<LauncherApp>): AppShortcuts =
        withContext(dispatcher) { source.allShortcuts(apps) }

    /** [app]'s shortcuts for its long-press menu (#17), read off the main thread. */
    suspend fun shortcuts(app: LauncherApp): AppShortcuts = withContext(dispatcher) { source.shortcuts(app) }

    /** Removes [shortcut] from home (#265), off the main thread. Never throws: it gives [LaunchResult.Failed]. */
    suspend fun unpin(shortcut: AppShortcut): LaunchResult =
        withContext(dispatcher) { attempt { source.unpinShortcut(shortcut) } }

    /** Starts [shortcut]. Never throws: a removed or disabled shortcut gives [LaunchResult.Failed]. */
    fun launch(
        shortcut: AppShortcut,
        sourceBounds: Rect? = null,
    ): LaunchResult = attempt { source.startShortcut(shortcut, sourceBounds) }

    /** Asks the system to uninstall [app]; the system shows its own confirmation. */
    fun uninstall(app: LauncherApp): LaunchResult = attempt { source.uninstall(app.key.packageName, app.user) }

    private inline fun attempt(action: () -> Unit): LaunchResult =
        try {
            action()
            LaunchResult.Launched
        } catch (e: ActivityNotFoundException) {
            LaunchResult.Failed(e)
        } catch (e: SecurityException) {
            LaunchResult.Failed(e)
        } catch (e: IllegalStateException) {
            LaunchResult.Failed(e)
        } catch (e: IllegalArgumentException) {
            LaunchResult.Failed(e)
        }
}

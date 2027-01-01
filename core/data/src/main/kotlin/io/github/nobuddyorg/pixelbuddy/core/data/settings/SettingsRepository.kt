package io.github.nobuddyorg.pixelbuddy.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.FileStorage
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppPreferences
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.store.updateOrSkip
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext

/** The single settings store. All changes are atomic read-modify-write updates of the whole file. */
class SettingsRepository(
    private val store: DataStore<Settings>,
    private val replaced: AtomicBoolean = AtomicBoolean(false),
) : AppPreferences {
    /**
     * True once this process replaced an unreadable settings file with defaults (#228). Defaults name no pictures: the
     * cleanups of unused pictures skip this process, so the `.corrupt` copy still finds the pictures it names.
     */
    val replacedUnreadable: Boolean get() = replaced.get()

    val settings: Flow<Settings> = store.data

    /** Each once: home keys its rows by app (#226). */
    override val favorites: Flow<List<AppKey>> = settings.map { it.favorites.distinct() }.distinctUntilChanged()

    /** Each once, like the favorite apps (#265). */
    override val favoriteShortcuts: Flow<List<FavoriteShortcut>> =
        settings.map { s -> s.favoriteShortcuts.distinctBy { it.ref } }.distinctUntilChanged()

    override val favoriteGroups: Flow<List<FavoriteGroup>> =
        settings.map { s -> s.favoriteGroups.distinctBy { it.ref } }.distinctUntilChanged()

    override val hidden: Flow<Set<AppKey>> = settings.map { it.hidden }.distinctUntilChanged()

    override val groups: Flow<GroupSettings> = settings.map { it.groups }.distinctUntilChanged()

    /** Cleaned again, so names from an imported file (#21) can't break home. */
    override val labels: Flow<Map<AppKey, String>> =
        settings
            .map { s -> s.labels.mapNotNull { entry -> AppLabel.clean(entry.label)?.let { entry.app to it } }.toMap() }
            .distinctUntilChanged()

    val iconStyles: Flow<IconStyles> = settings.map { it.iconStyles }.distinctUntilChanged()

    val weather: Flow<WeatherSettings> = settings.map { it.weather }.distinctUntilChanged()

    val appearance: Flow<Appearance> = settings.map { it.appearance }.distinctUntilChanged()

    val gestures: Flow<Gestures> = settings.map { it.gestures }.distinctUntilChanged()

    val notifications: Flow<NotificationSettings> = settings.map { it.notifications }.distinctUntilChanged()

    val calendar: Flow<CalendarSettings> = settings.map { it.calendar }.distinctUntilChanged()

    val widget: Flow<WidgetSettings> = settings.map { it.widget }.distinctUntilChanged()

    val launchPause: Flow<LaunchPauseSettings> = settings.map { it.launchPause }.distinctUntilChanged()

    val timeLimits: Flow<TimeLimitSettings> = settings.map { it.timeLimits }.distinctUntilChanged()

    val focus: Flow<FocusSettings> = settings.map { it.focus }.distinctUntilChanged()

    /** Cartridges (#102): the slot on home and what it can put in. */
    val cartridges: Flow<CartridgeSettings> = settings.map { it.cartridges }.distinctUntilChanged()
    val world: Flow<WorldSettings> = settings.map { it.world }.distinctUntilChanged()

    /** The pixel pet (#94). */
    val pet: Flow<PetSettings> = settings.map { it.pet }.distinctUntilChanged()

    val setupStep: Flow<SetupStep> = settings.map { it.setup }.distinctUntilChanged()

    private val failedWrite = MutableStateFlow(false)

    /**
     * True once a change couldn't be stored, above all on full storage (#227), until one could again: home says so in
     * one line. The change is lost then, nothing else.
     */
    val writeFailed: StateFlow<Boolean> = failedWrite.asStateFlow()

    /**
     * Stores [transform] of the settings and returns them; if that fails ([writeFailed]), the settings as they are, so a
     * full storage never ends the launcher's process.
     */
    suspend fun update(transform: (Settings) -> Settings): Settings {
        val stored = store.updateOrSkip { transform(it) }
        failedWrite.value = stored == null
        return stored ?: settings.first()
    }

    suspend fun updateWeather(transform: (WeatherSettings) -> WeatherSettings) {
        update { it.copy(weather = transform(it.weather)) }
    }

    /** Focus mode (#95): started, ended early or set up. */
    suspend fun updateFocus(transform: (FocusSettings) -> FocusSettings) {
        update { it.copy(focus = transform(it.focus)) }
    }

    suspend fun addFavorite(app: AppKey) {
        update { it.withFavorite(app) }
    }

    suspend fun removeFavorite(app: AppKey) {
        update { it.withoutFavorite(app) }
    }

    /** See [Settings.withFavoriteMoved]; [shown] are the favorites home shows, null for all of them. */
    suspend fun moveFavorite(
        app: AppKey,
        offset: Int,
        shown: List<AppKey>? = null,
    ) {
        update { it.withFavoriteMoved(app, offset, shown ?: it.favorites) }
    }

    /** Moves the favorite [ref], an app, a shortcut (#265) or a group, by [offset] among the favorites home [shows]. */
    suspend fun moveFavorite(
        ref: FavoriteRef,
        offset: Int,
        shows: List<FavoriteRef>,
    ) {
        update { it.withFavoriteMoved(ref, offset, shows) }
    }

    /** Adds [shortcut], pinned to home, to the end of the favorites (#265). */
    suspend fun addFavoriteShortcut(shortcut: FavoriteShortcut) {
        update { it.withFavoriteShortcut(shortcut) }
    }

    /** Takes the favorite [ref] off the favorites (#265); a shortcut stays pinned to home. */
    suspend fun removeFavorite(ref: FavoriteRef) {
        update { it.without(ref) }
    }

    suspend fun hide(app: AppKey) {
        update { it.withHidden(app) }
    }

    suspend fun unhide(app: AppKey) {
        update { it.withShown(app) }
    }

    /** Puts [app] into group [id] (#91), out of any other; null takes it out of its group. */
    suspend fun setGroup(
        app: AppKey,
        id: String?,
    ) {
        update { it.withGroups { groups -> groups.withApp(app, id) } }
    }

    /** Gives [app] its own name (#99); null goes back to the app's own. */
    suspend fun rename(
        app: AppKey,
        label: String?,
    ) {
        update { it.withLabel(app, label) }
    }

    /** [app] opens from home only after a short pause (#98), or again at once if not [on]. */
    suspend fun setLaunchPause(
        app: AppKey,
        on: Boolean,
    ) {
        update { it.withLaunchPause(app, on) }
    }

    override suspend fun storedApps(): Set<AppKey> = settings.first().let { it.appKeys - it.waitingApps }

    override suspend fun installed(apps: Set<AppKey>) {
        if (settings.first().waitingApps.none { it in apps }) return
        update { s -> s.copy(waitingApps = s.waitingApps - apps) }
    }

    override suspend fun forgetShortcuts(shortcuts: Set<FavoriteRef.Shortcut>) {
        if (shortcuts.isEmpty()) return
        update { s -> s.withoutFavoriteShortcuts(shortcuts) }
    }

    override suspend fun forget(apps: Set<AppKey>) {
        if (apps.isEmpty()) return
        update { s ->
            val favorites = s.storedFavorites.withoutApps(apps)
            s.copy(
                favorites = favorites.apps,
                favoriteShortcuts = favorites.shortcuts,
                favoriteGroups = favorites.groups,
                hidden = s.hidden - apps,
                groups = s.groups.withoutApps(apps),
                iconOverrides = s.iconOverrides.filterNot { it.app in apps },
                labels = s.labels.filterNot { it.app in apps },
                weather = if (s.weather.tapApp in apps) s.weather.copy(tapApp = null) else s.weather,
                gestures = s.gestures.without(apps),
                launchPause = s.launchPause.copy(apps = s.launchPause.apps - apps),
                timeLimits = s.timeLimits.without(apps),
                focus = s.focus.copy(apps = s.focus.apps - apps),
                cartridges = s.cartridges.withoutApps(apps),
                waitingApps = s.waitingApps - apps,
            )
        }
    }

    companion object {
        /** Next to the settings file, the copy of one that couldn't be read. */
        private const val CORRUPT_SUFFIX = ".corrupt"

        /** File name inside the files directory; the backup rules include it. */
        const val FILE_PATH: String = "datastore/settings.json"

        /**
         * Opens the store at [file]. [context] must be application-wide and contain a Job (e.g.
         * `Dispatchers.IO + SupervisorJob()`); only one store per file may exist in a process.
         *
         * A file that can't be read is replaced with defaults, after keeping a copy next to it (`.corrupt`), so a
         * broken file never stops home from starting. The copy lasts only until the next start (#278): nothing reads
         * it, and settings shouldn't stay on the phone after being replaced.
         */
        fun create(
            file: File,
            context: CoroutineContext,
            serializer: SettingsSerializer = SettingsSerializer(),
        ): SettingsRepository {
            runCatching { File(file.path + CORRUPT_SUFFIX).delete() }
            val replaced = AtomicBoolean(false)
            val store =
                DataStore
                    .Builder(FileStorage(serializer) { file }, context)
                    .setCorruptionHandler(
                        ReplaceFileCorruptionHandler {
                            runCatching { file.copyTo(File(file.path + CORRUPT_SUFFIX), overwrite = true) }
                            replaced.set(true)
                            serializer.defaultValue
                        },
                    ).build()
            return SettingsRepository(store, replaced)
        }
    }
}

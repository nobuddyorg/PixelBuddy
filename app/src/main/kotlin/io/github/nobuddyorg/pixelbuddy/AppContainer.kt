package io.github.nobuddyorg.pixelbuddy

import android.content.Context
import android.content.pm.PackageManager
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherAppsSource
import io.github.nobuddyorg.pixelbuddy.core.data.apps.MostUsedApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.PlatformWorkApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.StoredLaunchHistory
import io.github.nobuddyorg.pixelbuddy.core.data.apps.WorkApps
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarProviderSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSlot
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTags
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlaceSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlatformCartridgeTags
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlatformPlaceSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlatformWifiSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.WifiSource
import io.github.nobuddyorg.pixelbuddy.core.data.contacts.ContactsProviderSource
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.crash.DeviceInfo
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconCache
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLoader
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconPackSource
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconRepository
import io.github.nobuddyorg.pixelbuddy.core.data.icons.LauncherIconLoader
import io.github.nobuddyorg.pixelbuddy.core.data.icons.PlatformIconPackHost
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PictureCleanup
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RestoredBackup
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.iconStyles
import io.github.nobuddyorg.pixelbuddy.core.data.settings.switchable
import io.github.nobuddyorg.pixelbuddy.core.data.usage.UsageStatsSource
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.HomeWidgets
import io.github.nobuddyorg.pixelbuddy.core.data.world.PetFinds
import io.github.nobuddyorg.pixelbuddy.core.data.world.SkyWeek
import io.github.nobuddyorg.pixelbuddy.core.weather.HttpGet
import io.github.nobuddyorg.pixelbuddy.core.weather.OpenMeteoClient
import io.github.nobuddyorg.pixelbuddy.core.weather.PlatformLocationSource
import io.github.nobuddyorg.pixelbuddy.core.weather.UrlConnectionHttpGet
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherCache
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** Manual dependency wiring (no DI framework, see docs/PLAN.md). One instance per process. */
class AppContainer(
    context: Context,
    /** Excluded from backups, see res/xml/backup_rules.xml and data_extraction_rules.xml. Made before the container. */
    val crashReports: CrashReportStore,
    val deviceInfo: DeviceInfo,
    /** The installed apps; the benchmark build can list synthetic ones instead (#261). */
    appSource: AppSource = LauncherAppsSource(context),
    /** Loads app icons, also from icon [packs][IconPackSource]; the benchmark build draws the synthetic apps' (#261). */
    iconLoader: (IconPackSource) -> IconLoader = { packs -> LauncherIconLoader(context, packs) },
    /** The weather's only way out to the network (#11); tests that run the app's wiring answer offline (#295). */
    weatherHttp: HttpGet = UrlConnectionHttpGet(),
) {
    /** Favorites, hidden apps and all other settings in one file; included in backups (#8). */
    val settings: SettingsRepository =
        SettingsRepository.create(
            File(context.filesDir, SettingsRepository.FILE_PATH),
            Dispatchers.IO + SupervisorJob(),
        )

    /**
     * Settings Android restored from a backup or another phone are adopted before anything reads the app list, which
     * would forget the apps that aren't installed yet (#224). Once after a restore, so it may wait.
     */
    val restoredBackup: RestoredBackup = RestoredBackup(File(context.noBackupFilesDir, RestoredBackup.FILE_NAME))

    init {
        if (restoredBackup.isMarked) runBlocking { restoredBackup.adopt(settings) }
    }

    /** Pictures imported as app icons (#14); included in backups with the settings that use them. */
    val customIcons: CustomIconStore = CustomIconStore(File(context.filesDir, CUSTOM_ICONS_DIR))

    /** The picture chosen as home's background; it stays on this phone (not in backup_rules.xml, not exported). */
    val backgrounds: BackgroundStore = BackgroundStore(File(context.filesDir, BACKGROUND_DIR))

    /** Deletes the pictures no setting names any more. */
    private val pictures = PictureCleanup(settings, customIcons, backgrounds)

    /** Installed icon packs (#267), for icons from a pack and for picking one of its icons for an app. */
    val iconPacks: IconPackSource = IconPackSource(PlatformIconPackHost(context))

    /** Pixelated icons, cached in memory and in the cache directory (#7). */
    val iconRepository: IconRepository =
        IconRepository(
            loader = iconLoader(iconPacks),
            cache = IconCache(File(context.cacheDir, "icons")),
            images = customIcons,
        )

    /**
     * How much apps were opened from home, for the most used apps in the search. Outside backups and the settings
     * export: counted on this phone only.
     */
    val mostUsed: MostUsedApps =
        MostUsedApps.create(File(context.noBackupFilesDir, MostUsedApps.FILE_NAME), Dispatchers.IO + SupervisorJob())

    /**
     * The week in skies (#199): a small sky per day, from the reads home makes while the sky reacts. Outside backups,
     * the settings export and cartridges: kept on this phone, for a week, and deleted while it is off.
     */
    val skyWeek: SkyWeek =
        SkyWeek.create(File(context.noBackupFilesDir, SkyWeek.FILE_NAME), Dispatchers.IO + SupervisorJob())

    /**
     * What the pixel pet found after calm nights (#200): outside backups, the settings export and cartridges, on this
     * phone only. Kept while finds are off: they only hide, nothing is taken away.
     */
    val petFinds: PetFinds =
        PetFinds.create(File(context.noBackupFilesDir, PetFinds.FILE_NAME), Dispatchers.IO + SupervisorJob())

    /** Turns work apps off and on from home (#268). */
    val workApps: WorkApps = PlatformWorkApps(context)

    /** Work that should finish even if the screen that started it closes; lives as long as the process. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The last settings change from a screen, see [updateSettings]. */
    var lastSettingsUpdate: Job? = null
        private set

    /**
     * Stores a settings change made on a screen (#259), after the one before it, also once that screen is gone: a
     * rotation or Done right after a change would otherwise cancel the changes still waiting. One chain for all screens,
     * so a recreated settings screen waits for the old one's changes too. Called on the main thread; undispatched, so
     * each change reaches the store in the order it was made.
     */
    fun updateSettings(change: (Settings) -> Settings): Job {
        val previous = lastSettingsUpdate
        return appScope
            .launch(start = CoroutineStart.UNDISPATCHED) {
                previous?.join()
                settings.update(change)
            }.also { lastSettingsUpdate = it }
    }

    /**
     * Every app list reload also re-checks icons, so updates and icon themes show up, and drops removed apps' icons
     * (on the disk, so in the background). It reloads only after a package or profile change (#163): coming back to
     * home is no reason.
     */
    val appRepository: AppRepository =
        AppRepository(
            appSource,
            settings,
            onReload = iconRepository::recheck,
            onLoaded = { apps -> appScope.launch(Dispatchers.IO) { iconRepository.retainApps(apps) } },
            history = StoredLaunchHistory(context),
            appData = listOf(mostUsed),
            watch = appScope,
        )

    /** The phone's approximate location for the weather: a dynamic location, or a fixed place saved where it is. */
    private val weatherLocation = PlatformLocationSource(context)

    /** Weather (#11): the only network access, and only while weather is on. Cached outside backups. */
    val weatherRepository: WeatherRepository =
        WeatherRepository(
            settings = settings.weather,
            client = OpenMeteoClient(weatherHttp),
            cache = WeatherCache(File(context.noBackupFilesDir, "weather.json")),
            location = weatherLocation,
        )

    /** The widget slot on home (#26); null on a phone without the widget service (#230), like [wifi] without Wi-Fi. */
    val widgets: HomeWidgets? = HomeWidgets.of(context)

    /** The phone's calendar for the next event (#27); only with the calendar permission. */
    val calendar: CalendarProviderSource = CalendarProviderSource(context)

    /** Contacts for the search (#69); only with the contacts permission. */
    val contacts: ContactsProviderSource = ContactsProviderSource(context)

    /** The playing media for the controls on home (#25); only with the notification access. */
    val mediaPlayback: MediaSessions = MediaSessions(context)

    /** Today's use of the apps for the time limits (#97); only with the usage access, read only while they are on. */
    val appUsage: UsageStatsSource = UsageStatsSource(context)

    /**
     * The Wi-Fi the phone is on, for cartridges that it puts in (#102); only read while home is on screen, or while a
     * Wi-Fi is added. Null on a phone without Wi-Fi.
     */
    val wifi: WifiSource? =
        PlatformWifiSource(context).takeIf { context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI) }

    /**
     * Where the phone is, for cartridges with a place (#102); only read as home comes on screen, or while a place is
     * saved.
     */
    val places: PlaceSource = PlatformPlaceSource(context)

    /**
     * The cartridge slot on home (#102): cartridges put in and out there, or by their Wi-Fi or place while home is on
     * screen. One that brings another icon style renders the other icons ahead, like a style chosen in the settings.
     */
    val cartridgeSlot: CartridgeSlot =
        CartridgeSlot(
            settings,
            onIconStyleChanged = { refreshIcons(context.resources.configuration.densityDpi) },
            wifi = wifi,
            places = places,
        )

    /** NFC for the cartridges' tags (#102), written in the settings; null on a phone without NFC. */
    val cartridgeTags: CartridgeTags? by lazy { PlatformCartridgeTags.of(context) }

    /** The last [refreshIcons]. */
    private var refreshingIcons: Job? = null

    /**
     * After an icon style change: renders all apps in the styles now in use, in the background, and removes cached
     * icons of other styles, except those a cartridge brings back (#102). Home renders the icons on screen itself,
     * first. At the size home draws with, the exact one where set (#110): smooth neon icons are cached per size, so any
     * other size would drop the ones home shows. One at a time, the newest: an older one would remove the newer style's
     * icons when it ends.
     */
    @Synchronized
    fun refreshIcons(densityDpi: Int) {
        refreshingIcons?.cancel()
        refreshingIcons =
            appScope.launch {
                pictures.icons()
                val apps =
                    appRepository.home
                        .first()
                        .apps
                        .map { it.app }
                val stored = settings.settings.first()
                iconRepository.prewarm(
                    apps,
                    stored.iconStyles,
                    densityDpi,
                    iconDp = stored.appearance.look.iconDp,
                    keep = stored.switchable().map { it.iconStyles to it.appearance.look.iconDp },
                )
            }
    }

    init {
        // Turning on a feature that needs the notification access connects the listener again (#24); it lets go by
        // itself when none does. Cheap: it only reacts to settings changes.
        appScope.launch {
            settings.notifications
                .map { it.needsAccess }
                .distinctUntilChanged()
                .collect { needed -> if (needed) withContext(Dispatchers.Main) { NotificationService.reconnect() } }
        }
        // Pictures of overrides that are gone (reset, app uninstalled, older import) are deleted on start, and only the
        // background pictures in use are kept; neither after an unreadable settings file (#228).
        appScope.launch { pictures.icons() }
        appScope.launch(Dispatchers.IO) { pictures.backgroundsWhileRunning() }
        // Turning the most used apps off deletes their counts at once, in the settings or by an import; it only reacts
        // to settings changes too.
        appScope.launch { mostUsed.clearWhileOff(settings.gestures.map { it.searchMostUsed }) }
        // Likewise the week in skies, with the pixel world, its reaction to the day or the week itself (#199).
        appScope.launch { skyWeek.clearWhileOff(settings.world.map { it.keepsWeek }) }
        // Likewise the last started app is kept only while home shows it (#160).
        appScope.launch {
            appRepository.keepLastAppWhile(
                settings.appearance.map { it.lastApp != LastAppPlacement.Off },
            )
        }
        // The wallpaper kept in sync changes at midnight with the world of the day (#329) and with a sky that follows
        // the sun (#28) also while home is out of sight: one alarm at its next change, while syncing is on, set again
        // when a setting that decides it changes. Cheap: it only reacts to settings changes.
        appScope.launch { WallpaperAlarm.follow(context.applicationContext, settings, weatherRepository) }
    }

    /** Places by name, for the weather (network: only while the user searches). */
    suspend fun searchPlaces(name: String): List<WeatherPlace> =
        weatherRepository.searchPlaces(name, Locale.getDefault().language).map {
            WeatherPlace(it.name, it.region, it.country, it.coordinates.latitude, it.coordinates.longitude)
        }

    /**
     * Where the phone is now, as a fixed weather place, rounded like every weather request; null without the location
     * permission or a fix. Read once, only when the user asks for it: nothing is sent.
     */
    suspend fun locateHere(): WeatherPlace? =
        weatherLocation.approximate(mayAskForFix = true)?.let { WeatherPlace.here(it.latitude, it.longitude) }

    companion object {
        const val CRASH_REPORTS_DIR = "crash-reports"
        const val CUSTOM_ICONS_DIR = "icon-images"
        const val BACKGROUND_DIR = "background"
    }
}

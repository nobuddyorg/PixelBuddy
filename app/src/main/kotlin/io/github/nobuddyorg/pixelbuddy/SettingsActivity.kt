package io.github.nobuddyorg.pixelbuddy

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.feature.settings.SettingsPage
import io.github.nobuddyorg.pixelbuddy.feature.settings.SettingsRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SettingsActivity : ComponentActivity() {
    /** The last settings change, so work that reads the settings can wait for it. */
    private var lastUpdate: Job? = null

    /** "Buy me a coffee" (#77): the browser page (GitHub build) or Google Play (Play build). */
    private var donations: Donations? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdgeOnDark()
        super.onCreate(savedInstanceState)
        val container = appContainer
        val home = container.appRepository.home
        val launchableApps = home.map { apps -> apps.apps.map { it.app } }
        val favoriteApps = home.map { it.favorites }
        val donations = storeDonations(this).also { this.donations = it }
        val homeApp = RoleHomeAppAccess(this)
        setContent {
            // The accent and sky apply here too, as soon as they change.
            StoredAppearanceTheme(
                settings = container.settings,
                weatherReport = container.weatherRepository.report,
                earlierReport = container.weatherRepository.earlier,
                backgrounds = container.backgrounds,
            ) {
                SettingsRoute(
                    store = container.crashReports,
                    appVersion = container.deviceInfo.appVersionName,
                    settings = container.settings.settings,
                    onUpdate = { change ->
                        val previous = lastUpdate
                        lastUpdate =
                            lifecycleScope.launch {
                                previous?.join()
                                container.settings.update(change)
                            }
                    },
                    favoriteApps = favoriteApps,
                    hiddenApps = container.appRepository.hiddenApps,
                    apps = launchableApps,
                    searchPlaces = container::searchPlaces,
                    locateHere = container::locateHere,
                    icons = container.iconRepository,
                    customIcons = container.customIcons,
                    backgrounds = container.backgrounds,
                    onIconsChanged = {
                        val stored = lastUpdate
                        lifecycleScope.launch {
                            // Once stored, so the background renders use the new icons.
                            stored?.join()
                            container.refreshIcons(resources.configuration.densityDpi)
                        }
                    },
                    editIconOf = intent.getStringExtra(EXTRA_EDIT_ICON),
                    editGroupOf = intent.getStringExtra(EXTRA_EDIT_GROUP),
                    newGroupWith = intent.getStringExtra(EXTRA_NEW_GROUP_WITH),
                    onDone = ::finish,
                    startPage = startPage(intent),
                    screenLock = LockService,
                    appNotifications = NotificationService,
                    restrictedSettings = hasRestrictedSettings(),
                    mediaPlayback = container.mediaPlayback,
                    calendarSource = container.calendar,
                    homeWidgets = container.widgets,
                    donations = donations,
                    appUsage = container.appUsage,
                    homeApp = homeApp,
                    cartridgeTags = container.cartridgeTags,
                    wifiSource = container.wifi,
                    placeSource = container.places,
                    skyWeek = container.skyWeek,
                    petFinds = container.petFinds,
                    onRunSetup = {
                        lifecycleScope.launch {
                            // Stored first, then home shows the setup.
                            container.settings.update { it.copy(setup = SetupStep.HomeApp) }
                            finish()
                        }
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        (donations as? Donations.Shop)?.close()
        super.onDestroy()
    }

    companion object {
        /** Key id of an app whose icon editor opens right away (from home's long-press menu). */
        const val EXTRA_EDIT_ICON = "io.github.nobuddyorg.pixelbuddy.EDIT_ICON"

        /** Id of a group whose editor opens right away (#91): a long press on it on home. */
        const val EXTRA_EDIT_GROUP = "io.github.nobuddyorg.pixelbuddy.EDIT_GROUP"

        /** Key id of an app that a new group holds, whose editor opens right away (#91): from the app's menu. */
        const val EXTRA_NEW_GROUP_WITH = "io.github.nobuddyorg.pixelbuddy.NEW_GROUP_WITH"

        /**
         * The [SettingsPage] (by name) to open at: the page of what was long-pressed on home (#105), or the page of
         * the feature whose access home says is missing (#100, #97).
         */
        const val EXTRA_PAGE = "io.github.nobuddyorg.pixelbuddy.PAGE"

        /** The page [intent] asks for; the main page if none or an unknown one. */
        internal fun startPage(intent: Intent): SettingsPage =
            intent.getStringExtra(EXTRA_PAGE)?.let { name -> SettingsPage.entries.firstOrNull { it.name == name } }
                ?: SettingsPage.Main

        /**
         * Android 13+ restricts the notification access of apps installed from an APK until the user allows it in
         * App info ("restricted settings"), newer versions maybe the usage access too; the settings then explain how
         * (#100, #97). Not for a store install.
         */
        internal fun hasRestrictedSettings(sdk: Int = Build.VERSION.SDK_INT): Boolean =
            !installedFromStore() && sdk >= Build.VERSION_CODES.TIRAMISU
    }
}

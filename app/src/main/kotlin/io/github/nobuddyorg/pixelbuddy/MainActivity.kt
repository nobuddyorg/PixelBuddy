package io.github.nobuddyorg.pixelbuddy

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SetupStep
import io.github.nobuddyorg.pixelbuddy.feature.home.HomeRoute
import io.github.nobuddyorg.pixelbuddy.feature.home.HomeSettingsPage
import io.github.nobuddyorg.pixelbuddy.feature.settings.KeepWallpaperInSync
import io.github.nobuddyorg.pixelbuddy.feature.settings.SettingsPage
import io.github.nobuddyorg.pixelbuddy.feature.settings.SetupRoute
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    /** Counts Home presses while home is shown; each one resets home to the favorites. */
    private var homePresses by mutableIntStateOf(0)

    private val homeApp = RoleHomeAppAccess(this)

    // Home is laid out for a phone held upright: in landscape its header would leave the favorites a strip (#271). On
    // large screens Android ignores the request anyway, so it is only made on phones; apps opened from home still turn.
    @SuppressLint("SourceLockedOrientationActivity")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdgeOnDark()
        super.onCreate(savedInstanceState)
        if (resources.configuration.smallestScreenWidthDp < LARGE_SCREEN_DP) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        // Back on home does nothing, like on any launcher. Opened like an app from the phone's app list while another
        // app is the home app, Back leaves like in any app (the Home button goes to that other one anyway).
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!isHomeIntent(intent) && !homeApp.isDefault()) finish()
                }
            },
        )

        val container = appContainer
        // Home (or the setup's favorites) needs the apps right after the settings: loaded meanwhile, not after them.
        container.appRepository.preload()
        val launchableApps = container.appRepository.home.map { home -> home.apps.map { it.app } }
        setContent {
            StoredAppearanceTheme(
                settings = container.settings,
                weatherReport = container.weatherRepository.report,
                earlierReport = container.weatherRepository.earlier,
                backgrounds = container.backgrounds,
            ) { appearance ->
                ShowWallpaperBehind(window, appearance.background.phoneWallpaper)
                val setup by container.settings.setupStep.collectAsStateWithLifecycle(initialValue = null)
                when (setup) {
                    // Still reading: the theme's plain background shows.
                    null -> {}

                    SetupStep.Done -> {
                        // Never onto the home screen while home shows the phone's wallpaper (#266).
                        KeepWallpaperInSync(appearance.allowedWallpaperSync) {
                            WallpaperAlarm.update(this, container.settings, container.weatherRepository)
                        }
                        HomeRoute(
                            repository = container.appRepository,
                            settings = container.settings,
                            icons = container.iconRepository,
                            onOpenSettings = ::openSettings,
                            resetKey = homePresses,
                            weather = container.weatherRepository,
                            appearance = appearance,
                            onEditIcon = { app -> openSettings(editIconOf = app.key.id) },
                            onEditGroup = { id -> openSettings(editIconOf = null, editGroupOf = id) },
                            onNewGroup = { app -> openSettings(editIconOf = null, newGroupWith = app.key.id) },
                            screenLock = flavorScreenLock(),
                            appNotifications = NotificationService,
                            onOpenSettingsAt = { at -> openSettings(editIconOf = null, page = at.page) },
                            mediaPlayback = container.mediaPlayback,
                            calendarSource = container.calendar,
                            homeWidgets = container.widgets,
                            contactSource = container.contacts,
                            appUsage = container.appUsage,
                            mostUsed = container.mostUsed,
                            homeApp = homeApp,
                            cartridgeSlot = container.cartridgeSlot,
                            skyWeek = container.skyWeek,
                            petFinds = container.petFinds,
                            workApps = container.workApps,
                        )
                    }

                    else -> {
                        SetupRoute(
                            settings = container.settings.settings,
                            // Kept, and in order, if the activity goes (#259).
                            onUpdate = { change -> container.updateSettings(change) },
                            homeApp = homeApp,
                            apps = launchableApps,
                            searchPlaces = container::searchPlaces,
                            locateHere = container::locateHere,
                        )
                    }
                }
            }
        }
    }

    // The widget updates only while home is visible.
    override fun onStart() {
        super.onStart()
        appContainer.widgets?.startListening()
    }

    // A coffee left open is consumed when home comes to the front (#241); nothing on the GitHub build.
    override fun onResume() {
        super.onResume()
        settleDonations(this)
    }

    override fun onStop() {
        appContainer.widgets?.stopListening()
        super.onStop()
        // Opened from the phone's app list, this is a second home next to the one the Home button opens: Android keeps
        // the two apart. Once PixelBuddy is the home app, nothing leads back here (the app list opens the settings
        // then), so it goes once out of sight. The setup is stored at every step and goes on in the other one.
        if (!isHomeIntent(intent) && !isChangingConfigurations && homeApp.isDefault()) finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Home pressed, or opened again from the phone's app list (EntryActivity): back to the favorites.
        onHomePressed()
    }

    private fun openSettings() = openSettings(editIconOf = null)

    /**
     * The settings; at [page] if given, e.g. from a long press on the clock (#105) or an access hint (#100, #97); at a
     * group's editor (#91) for [editGroupOf], or a new one with the app [newGroupWith].
     */
    private fun openSettings(
        editIconOf: String?,
        page: SettingsPage? = null,
        editGroupOf: String? = null,
        newGroupWith: String? = null,
    ) {
        startActivity(
            Intent(this, SettingsActivity::class.java).apply {
                if (editIconOf != null) putExtra(SettingsActivity.EXTRA_EDIT_ICON, editIconOf)
                if (page != null) putExtra(SettingsActivity.EXTRA_PAGE, page.name)
                if (editGroupOf != null) putExtra(SettingsActivity.EXTRA_EDIT_GROUP, editGroupOf)
                if (newGroupWith != null) putExtra(SettingsActivity.EXTRA_NEW_GROUP_WITH, newGroupWith)
            },
        )
    }

    /**
     * Home pressed (also when coming back from an app), or opened again from the app list: show the favorites again,
     * and the offer to become the home app, if "Not now" hid it.
     */
    private fun onHomePressed() {
        homePresses++
    }

    companion object {
        /** From this smallest width on, Android ignores orientation requests: tablets and unfolded foldables. */
        private const val LARGE_SCREEN_DP = 600

        internal fun isHomeIntent(intent: Intent): Boolean =
            intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)

        /** The settings page home asks for (#105). */
        internal val HomeSettingsPage.page: SettingsPage
            get() =
                when (this) {
                    HomeSettingsPage.Clock -> SettingsPage.Clock
                    HomeSettingsPage.Weather -> SettingsPage.Weather
                    HomeSettingsPage.NextEvent -> SettingsPage.Calendar
                    HomeSettingsPage.Notifications -> SettingsPage.Notifications
                    HomeSettingsPage.TimeLimits -> SettingsPage.TimeLimits
                    HomeSettingsPage.Focus -> SettingsPage.Focus
                    HomeSettingsPage.Cartridges -> SettingsPage.Cartridges
                    HomeSettingsPage.World -> SettingsPage.World
                    HomeSettingsPage.Groups -> SettingsPage.Groups
                }
    }
}

package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.Composable
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconRepository
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyHabit
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset

/**
 * [HomeScreen] as the tests show it (#179): [home] with the default icons from [icons] (none without), and nothing
 * happening on taps unless given. A test sets only what it is about, so a new parameter of home doesn't touch every
 * test class; one that needs more calls [HomeScreen] itself.
 */
@Composable
internal fun HomeScreenHost(
    home: HomeApps,
    icons: IconRepository? = null,
    onAppClick: (LauncherApp, LaunchFrom?) -> Unit = { _, _ -> },
    onAppAction: (AppAction) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    icon: @Composable (LauncherApp) -> Unit = { app ->
        if (icons !=
            null
        ) {
            AppIcon(app, icons, IconPreset.Default.style)
        }
    },
    marks: AppMarks = AppMarks(),
    notifications: List<AppNotification> = emptyList(),
    skyHabit: SkyHabit? = null,
) {
    HomeScreen(
        home = home,
        onAppClick = onAppClick,
        onAppAction = onAppAction,
        onOpenSettings = onOpenSettings,
        icon = icon,
        marks = marks,
        notifications = notifications,
        skyHabit = skyHabit,
    )
}

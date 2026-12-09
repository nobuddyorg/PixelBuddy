package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Thin wrapper around [LauncherApps], so the repository can be tested with a fake. */
interface AppSource {
    /** Launchable activities of all visible profiles. */
    fun loadApps(): List<LauncherApp>

    /** Emits whenever apps or profiles may have changed, or the language their names are in (#238). */
    fun changes(): Flow<Unit>

    /** [sourceBounds] are the tapped icon's on screen; [options] e.g. the opening animation from there. */
    fun start(
        component: ComponentName,
        user: UserHandle,
        sourceBounds: Rect?,
        options: Bundle? = null,
    )

    /** Opens the system's app info screen. */
    fun showDetails(
        component: ComponentName,
        user: UserHandle,
        sourceBounds: Rect?,
    )

    /** Starts the system's uninstall confirmation. */
    fun uninstall(
        packageName: String,
        user: UserHandle,
    )

    /**
     * True only if [key]'s app is certainly gone: its profile was removed, or its package is uninstalled and not
     * waiting to be (re)installed. Unknown states (locked or paused profile) give false.
     */
    fun isRemoved(key: AppKey): Boolean

    /** [app]'s shortcuts for its menu (#17). */
    fun shortcuts(app: LauncherApp): AppShortcuts = AppShortcuts.None

    /** The shortcuts of all [apps] at once, for the search (#69); by default one app after the other. */
    fun allShortcuts(apps: List<LauncherApp>): AppShortcuts {
        val all = mutableListOf<AppShortcut>()
        for (app in apps) {
            when (val found = shortcuts(app)) {
                AppShortcuts.NeedsHomeApp -> return found
                is AppShortcuts.Available -> all += found.shortcuts
            }
        }
        return AppShortcuts.Available(all)
    }

    /** Starts [shortcut]; throws like [start] if it is gone or disabled. */
    fun startShortcut(
        shortcut: AppShortcut,
        sourceBounds: Rect?,
    ): Unit = throw ActivityNotFoundException(shortcut.id)
}

/** What [selectShortcuts] needs of a platform shortcut. */
internal data class ShortcutCandidate(
    val id: String,
    val label: String,
    val fromManifest: Boolean,
    val rank: Int,
    val enabled: Boolean,
)

/**
 * The shortcuts a menu shows, as Android's shortcut guide describes launchers: enabled ones with a label, the app's
 * manifest (static) shortcuts first, then its dynamic ones, each by rank; at most [AppShortcuts.MAX], half of each
 * kind unless one kind has fewer.
 */
internal fun selectShortcuts(candidates: List<ShortcutCandidate>): List<ShortcutCandidate> {
    val usable = candidates.filter { it.enabled && it.label.isNotBlank() }.distinctBy { it.id }
    val (static, dynamic) = usable.sortedBy { it.rank }.partition { it.fromManifest }
    val staticCount = minOf(static.size, maxOf(AppShortcuts.MAX / 2, AppShortcuts.MAX - dynamic.size))
    return static.take(staticCount) + dynamic.take(AppShortcuts.MAX - staticCount)
}

class LauncherAppsSource(
    private val context: Context,
    /** Packages with a pending install in a profile; by default from all install sessions the launcher sees. */
    private val pendingInstalls: ((UserHandle) -> Set<String>)? = null,
    /** Reads shortcuts; by default from [LauncherApps] (a seam: Robolectric can't query manifest shortcuts). */
    private val queryShortcuts: ((LauncherApps.ShortcutQuery, UserHandle) -> List<ShortcutInfo>?)? = null,
) : AppSource {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    override fun loadApps(): List<LauncherApp> =
        visibleProfiles().flatMap { user ->
            val serial = userManager.getSerialNumberForUser(user)
            launcherApps.getActivityList(null, user).map { it.toLauncherApp(serial) }
        }

    /** Main and work profile. Private Space is never shown (and Samsung's Secure Folder isn't a profile here). */
    private fun visibleProfiles(): List<UserHandle> = launcherApps.profiles.filterNot(::isPrivateProfile)

    private fun isPrivateProfile(user: UserHandle): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return false
        return launcherApps.getLauncherUserInfo(user)?.userType == UserManager.USER_TYPE_PROFILE_PRIVATE
    }

    private fun LauncherActivityInfo.toLauncherApp(userSerial: Long) =
        LauncherApp(
            key = AppKey(componentName.packageName, componentName.className, userSerial),
            label = label.toString().trim(),
            component = componentName,
            user = user,
            isMainProfile = user == Process.myUserHandle(),
            canUninstall = applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0,
            category = AppCategory.of(applicationInfo),
        )

    override fun changes(): Flow<Unit> =
        callbackFlow {
            val callback =
                object : LauncherApps.Callback() {
                    override fun onPackageAdded(
                        packageName: String,
                        user: UserHandle,
                    ) {
                        trySend(Unit)
                    }

                    override fun onPackageRemoved(
                        packageName: String,
                        user: UserHandle,
                    ) {
                        trySend(Unit)
                    }

                    override fun onPackageChanged(
                        packageName: String,
                        user: UserHandle,
                    ) {
                        trySend(Unit)
                    }

                    override fun onPackagesAvailable(
                        packageNames: Array<out String>,
                        user: UserHandle,
                        replacing: Boolean,
                    ) {
                        trySend(Unit)
                    }

                    override fun onPackagesUnavailable(
                        packageNames: Array<out String>,
                        user: UserHandle,
                        replacing: Boolean,
                    ) {
                        trySend(Unit)
                    }

                    override fun onPackagesSuspended(
                        packageNames: Array<out String>,
                        user: UserHandle,
                    ) {
                        trySend(Unit)
                    }

                    override fun onPackagesUnsuspended(
                        packageNames: Array<out String>,
                        user: UserHandle,
                    ) {
                        trySend(Unit)
                    }
                }
            // Work profile added, removed, paused or resumed; or the phone's language changed, and with it the apps'
            // names (#238).
            val profileReceiver =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        context: Context,
                        intent: Intent,
                    ) {
                        trySend(Unit)
                    }
                }
            val profileEvents =
                IntentFilter().apply {
                    addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
                    addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
                    addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
                    addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
                    addAction(Intent.ACTION_LOCALE_CHANGED)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                        addAction(Intent.ACTION_PROFILE_AVAILABLE)
                        addAction(Intent.ACTION_PROFILE_UNAVAILABLE)
                    }
                }
            launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
            ContextCompat.registerReceiver(context, profileReceiver, profileEvents, ContextCompat.RECEIVER_NOT_EXPORTED)
            awaitClose {
                launcherApps.unregisterCallback(callback)
                context.unregisterReceiver(profileReceiver)
            }
        }

    override fun start(
        component: ComponentName,
        user: UserHandle,
        sourceBounds: Rect?,
        options: Bundle?,
    ) {
        launcherApps.startMainActivity(component, user, sourceBounds, options)
    }

    override fun showDetails(
        component: ComponentName,
        user: UserHandle,
        sourceBounds: Rect?,
    ) {
        launcherApps.startAppDetailsActivity(component, user, sourceBounds, null)
    }

    override fun uninstall(
        packageName: String,
        user: UserHandle,
    ) {
        val intent =
            Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null))
                .putExtra(Intent.EXTRA_USER, user)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        context.startActivity(intent)
    }

    override fun shortcuts(app: LauncherApp): AppShortcuts {
        val query =
            LauncherApps
                .ShortcutQuery()
                .setPackage(app.component.packageName)
                .setActivity(app.component)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC,
                )
        val infos =
            try {
                // Only the default home app may read shortcuts.
                if (!launcherApps.hasShortcutHostPermission()) return AppShortcuts.NeedsHomeApp
                (queryShortcuts ?: launcherApps::getShortcuts).invoke(query, app.user).orEmpty()
            } catch (_: SecurityException) {
                return AppShortcuts.NeedsHomeApp
            } catch (_: IllegalStateException) {
                // The profile is locked or paused: nothing to show now.
                return AppShortcuts.None
            }
        val chosen = selectShortcuts(infos.map { it.candidate() })
        return AppShortcuts.Available(chosen.map { AppShortcut(app, it.id, it.label) })
    }

    /** One query per profile for every app's shortcuts, instead of one per app. */
    override fun allShortcuts(apps: List<LauncherApp>): AppShortcuts {
        val all = mutableListOf<AppShortcut>()
        try {
            if (!launcherApps.hasShortcutHostPermission()) return AppShortcuts.NeedsHomeApp
            for ((user, profileApps) in apps.groupBy { it.user }) {
                val byActivity = profileApps.associateBy { it.component }
                val byPackage = profileApps.groupBy { it.component.packageName }
                val query =
                    LauncherApps.ShortcutQuery().setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC,
                    )
                val infos =
                    try {
                        (queryShortcuts ?: launcherApps::getShortcuts).invoke(query, user).orEmpty()
                    } catch (_: IllegalStateException) {
                        // This profile is locked or paused: its shortcuts can't be read now.
                        continue
                    }
                // Each shortcut belongs to its activity's app, or to the package's only app.
                infos
                    .groupBy { info ->
                        info.activity?.let(byActivity::get) ?: byPackage[info.`package`]?.singleOrNull()
                    }.forEach { (app, group) ->
                        if (app == null) return@forEach
                        selectShortcuts(
                            group.map { it.candidate() },
                        ).forEach { all += AppShortcut(app, it.id, it.label) }
                    }
            }
        } catch (_: SecurityException) {
            return AppShortcuts.NeedsHomeApp
        }
        return AppShortcuts.Available(all)
    }

    override fun startShortcut(
        shortcut: AppShortcut,
        sourceBounds: Rect?,
    ) {
        launcherApps.startShortcut(
            shortcut.app.component.packageName,
            shortcut.id,
            sourceBounds,
            null,
            shortcut.app.user,
        )
    }

    override fun isRemoved(key: AppKey): Boolean {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return true
        if (!userManager.isUserUnlocked(user) || userManager.isQuietModeEnabled(user)) return false
        val installed =
            try {
                val info =
                    launcherApps.getApplicationInfo(
                        key.packageName,
                        PackageManager.MATCH_UNINSTALLED_PACKAGES,
                        user,
                    )
                info != null && info.flags and ApplicationInfo.FLAG_INSTALLED != 0
            } catch (_: PackageManager.NameNotFoundException) {
                false
            } catch (_: SecurityException) {
                return false
            }
        return !installed && !isBeingInstalled(key.packageName, user)
    }

    /** Pending installs, e.g. apps restored from a backup that are still downloading. */
    private fun isBeingInstalled(
        packageName: String,
        user: UserHandle,
    ): Boolean =
        try {
            val pending =
                pendingInstalls?.invoke(user)
                    ?: launcherApps.allPackageInstallerSessions
                        .filter {
                            it.user == user
                        }.mapNotNull { it.appPackageName }
            packageName in pending
        } catch (_: SecurityException) {
            // Only the default home app may list sessions; without them, keep the entry.
            true
        }
}

private fun ShortcutInfo.candidate() =
    ShortcutCandidate(
        id = id,
        label = (shortLabel ?: longLabel)?.toString()?.trim().orEmpty(),
        fromManifest = isDeclaredInManifest,
        rank = rank,
        enabled = isEnabled,
    )

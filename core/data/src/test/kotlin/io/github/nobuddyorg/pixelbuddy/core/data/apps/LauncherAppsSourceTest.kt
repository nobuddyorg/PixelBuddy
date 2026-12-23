package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ApplicationInfo.CATEGORY_GAME
import android.content.pm.ApplicationInfo.CATEGORY_SOCIAL
import android.content.pm.ApplicationInfo.FLAG_SUSPENDED
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageInfo
import android.content.pm.ShortcutInfo
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowUserManager
import org.robolectric.shadows.ShadowUserManager.UserState
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter.from
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
// LauncherActivityInfo.getLabel() checks that the label has visible glyphs, which needs native graphics.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherAppsSourceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val installing = mutableSetOf<String>()

    // Robolectric doesn't support listing install sessions.
    private val source = LauncherAppsSource(context, pendingInstalls = { installing })

    private val userManager = context.getSystemService(UserManager::class.java)

    @Before
    fun unlockUser() {
        shadowOf(userManager).setUserState(Process.myUserHandle(), UserState.STATE_RUNNING_UNLOCKED)
    }

    /** Builds a real [LauncherActivityInfo] (it has no public constructor). */
    private fun launcherActivity(
        packageName: String,
        activityName: String,
        label: String,
        user: UserHandle = Process.myUserHandle(),
        flags: Int = 0,
        category: Int = ApplicationInfo.CATEGORY_UNDEFINED,
        archived: Boolean = false,
    ): LauncherActivityInfo {
        val activityInfo =
            ActivityInfo().apply {
                this.packageName = packageName
                name = activityName
                nonLocalizedLabel = label
                applicationInfo =
                    ApplicationInfo().apply {
                        this.packageName = packageName
                        this.flags = flags
                        this.category = category
                        if (archived) isArchived = true
                    }
            }
        val internalClass = Class.forName("android.content.pm.LauncherActivityInfoInternal")
        // Its constructor differs between Android versions: the activity, its user, false and null for the rest.
        val constructor =
            internalClass.declaredConstructors.first { it.parameterTypes.firstOrNull() == ActivityInfo::class.java }
        constructor.isAccessible = true
        val internal =
            constructor.newInstance(
                *constructor.parameterTypes
                    .map { type ->
                        when (type) {
                            ActivityInfo::class.java -> activityInfo
                            UserHandle::class.java -> user
                            Boolean::class.javaPrimitiveType -> false
                            else -> null
                        }
                    }.toTypedArray(),
            )
        return ReflectionHelpers.callConstructor(
            LauncherActivityInfo::class.java,
            from(Context::class.java, context),
            from(internalClass, internal),
        )
    }

    @Test
    fun `launcher activities are mapped to apps with a stable key`() {
        val user = Process.myUserHandle()
        shadowOf(
            launcherApps,
        ).addActivity(user, launcherActivity("org.mozilla.firefox", "org.mozilla.App", " Firefox "))
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(user)

        val app = source.loadApps().single()

        assertEquals(AppKey("org.mozilla.firefox", "org.mozilla.App", serial), app.key)
        assertEquals("Firefox", app.label)
        assertEquals("org.mozilla.App", app.component.className)
        assertEquals(user, app.user)
        assertTrue(app.isMainProfile)
        assertTrue(app.canUninstall)
    }

    @Test
    fun `a suspended app is marked as such, others as normal (#270)`() {
        val user = Process.myUserHandle()
        shadowOf(launcherApps).addActivity(user, launcherActivity("a.timer", "a.App", "Timed", flags = FLAG_SUSPENDED))
        shadowOf(launcherApps).addActivity(user, launcherActivity("b.fine", "b.App", "Fine"))

        assertEquals(listOf(AppState.Suspended, AppState.Normal), source.loadApps().map { it.state })
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.VANILLA_ICE_CREAM])
    fun `an archived app is marked as such on Android 15 (#270)`() {
        val user = Process.myUserHandle()
        shadowOf(launcherApps).addActivity(user, launcherActivity("a.cloud", "a.App", "Cloudy", archived = true))

        assertEquals(AppState.Archived, source.loadApps().single().state)
    }

    @Test
    fun `apps of a paused work profile are marked as such (#270)`() {
        // A managed profile in quiet mode: UserInfo.FLAG_MANAGED_PROFILE | UserInfo.FLAG_QUIET_MODE.
        shadowOf(userManager).addProfile(0, 10, "Work", 0x20 or 0x80)
        // User 10: UserHandle.of is hidden, the uid form is public.
        val work = UserHandle.getUserHandleForUid(10 * 100_000)
        shadowOf(launcherApps).addActivity(work, launcherActivity("a.mail", "a.App", "Mail", user = work))

        val app = source.loadApps().single { it.user == work }

        assertEquals(AppState.ProfilePaused, app.state)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.VANILLA_ICE_CREAM])
    fun `from Android 15 a profile is named by its type, so a clone isn't work (#268)`() {
        shadowOf(userManager).addProfile(0, 10, "Clone", 0)
        val clone = UserHandle.getUserHandleForUid(10 * 100_000)
        shadowOf(launcherApps).addActivity(clone, launcherActivity("a.chat", "a.App", "Chat", user = clone))
        shadowOf(launcherApps).addActivity(
            Process.myUserHandle(),
            launcherActivity("a.chat", "a.App", "Chat"),
        )
        val types = mutableMapOf<UserHandle, String?>(clone to "android.os.usertype.profile.CLONE")
        val typed = LauncherAppsSource(context, pendingInstalls = { installing }, userType = { types[it] })

        fun profileOfClone() = typed.loadApps().single { it.user == clone }.profile

        assertEquals(Profile.Clone, profileOfClone())
        assertEquals(Profile.Main, typed.loadApps().single { it.user == Process.myUserHandle() }.profile)
        types[clone] = "android.os.usertype.profile.MANAGED"
        assertEquals(Profile.Work, profileOfClone())
        types[clone] = "com.example.usertype.SOMETHING"
        assertEquals(Profile.Other, profileOfClone())
        types[clone] = null
        assertEquals(Profile.Work, profileOfClone())
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
    fun `before Android 15 any other profile is work (#268)`() {
        shadowOf(userManager).addProfile(0, 10, "Clone", 0)
        val clone = UserHandle.getUserHandleForUid(10 * 100_000)
        shadowOf(launcherApps).addActivity(clone, launcherActivity("a.chat", "a.App", "Chat", user = clone))
        val typed =
            LauncherAppsSource(
                context,
                pendingInstalls = { installing },
                userType = { "android.os.usertype.profile.CLONE" },
            )

        val app = typed.loadApps().single { it.user == clone }

        assertEquals(Profile.Work, app.profile)
        assertEquals(false, app.isMainProfile)
    }

    @Test
    fun `an app installed after PixelBuddy is new for a few days, one that came with it not (#270)`() {
        val packages = shadowOf(context.packageManager)
        val own = Instant.parse("2026-11-01T10:00:00Z")
        packages.getInternalMutablePackageInfo(context.packageName).firstInstallTime = own.toEpochMilli()
        val later = own.plus(Duration.ofDays(20))
        listOf("a.restored" to own.plus(Duration.ofHours(5)), "b.fresh" to later).forEach { (name, at) ->
            packages.installPackage(
                PackageInfo().apply {
                    packageName = name
                    firstInstallTime = at.toEpochMilli()
                    applicationInfo = ApplicationInfo().apply { packageName = name }
                },
            )
            shadowOf(launcherApps).addActivity(Process.myUserHandle(), launcherActivity(name, "$name.App", name))
        }

        val apps = source.loadApps().associate { it.key.packageName to it.newUntil }

        assertEquals(null, apps["a.restored"])
        assertEquals(later.plus(LauncherAppsSource.NEW_FOR), apps["b.fresh"])
    }

    @Test
    fun `system apps can't be uninstalled`() {
        shadowOf(launcherApps).addActivity(
            Process.myUserHandle(),
            launcherActivity(
                "com.android.settings",
                "com.android.Settings",
                "Settings",
                flags = ApplicationInfo.FLAG_SYSTEM,
            ),
        )

        assertFalse(source.loadApps().single().canUninstall)
    }

    @Test
    fun `an app's category comes along, for suggested groups (#91)`() {
        val user = Process.myUserHandle()
        shadowOf(launcherApps).addActivity(
            user,
            launcherActivity("org.example.chess", "org.example.Chess", "Chess", category = CATEGORY_GAME),
        )
        shadowOf(launcherApps).addActivity(
            user,
            launcherActivity("org.example.chat", "org.example.Chat", "Chat", category = CATEGORY_SOCIAL),
        )
        shadowOf(launcherApps).addActivity(user, launcherActivity("org.example.notes", "org.example.Notes", "Notes"))

        assertEquals(
            mapOf("Chess" to AppCategory.Games, "Chat" to AppCategory.Social, "Notes" to AppCategory.None),
            source.loadApps().associate { it.label to it.category },
        )
    }

    private val mainSerial: Long
        get() = context.getSystemService(UserManager::class.java).getSerialNumberForUser(Process.myUserHandle())

    @Test
    fun `an app that is no longer installed is removed`() {
        assertTrue(source.isRemoved(AppKey("org.example.gone", "org.example.Main", mainSerial)))
    }

    @Test
    fun `an app that is being installed or restored is not removed`() {
        installing += "org.example.restoring"

        assertFalse(source.isRemoved(AppKey("org.example.restoring", "org.example.Main", mainSerial)))
    }

    @Test
    fun `an app uninstalled with its data kept is removed`() {
        val info = ApplicationInfo().apply { packageName = "org.example.kept" }
        shadowOf(launcherApps).addApplicationInfo(Process.myUserHandle(), "org.example.kept", info)

        assertTrue(source.isRemoved(AppKey("org.example.kept", "org.example.Main", mainSerial)))
    }

    @Test
    fun `an installed app is not removed, even without a launcher activity`() {
        val info =
            ApplicationInfo().apply {
                packageName = "org.example.there"
                flags = ApplicationInfo.FLAG_INSTALLED
            }
        shadowOf(launcherApps).addApplicationInfo(Process.myUserHandle(), "org.example.there", info)

        assertFalse(source.isRemoved(AppKey("org.example.there", "org.example.Main", mainSerial)))
    }

    @Test
    fun `apps of a removed profile are removed`() {
        assertTrue(source.isRemoved(AppKey("org.example.app", "org.example.Main", 4711)))
    }

    @Test
    fun `nothing counts as removed while the profile is locked`() {
        shadowOf(userManager).setUserState(Process.myUserHandle(), UserState.STATE_RUNNING_LOCKED)

        assertFalse(source.isRemoved(AppKey("org.example.gone", "org.example.Main", mainSerial)))
    }

    @Test
    @Config(shadows = [RefusingUserManager::class])
    fun `nothing counts as removed in a profile that isn't this user's`() {
        assertFalse(source.isRemoved(AppKey("org.example.gone", "org.example.Main", mainSerial)))
    }

    @Test
    fun `uninstall opens the system confirmation for the app's profile`() {
        source.uninstall("org.example.app", Process.myUserHandle())

        val intent = shadowOf(context as Application).nextStartedActivity
        assertEquals(Intent.ACTION_DELETE, intent.action)
        assertEquals("package:org.example.app", intent.dataString)
        assertEquals(
            Process.myUserHandle(),
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_USER, UserHandle::class.java),
        )
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }

    @Test
    fun `package events trigger a reload`() =
        runTest {
            source.changes().test {
                shadowOf(launcherApps).notifyPackageAdded("org.example.new")
                ShadowLooper.idleMainLooper()
                assertEquals(Unit, awaitItem())

                shadowOf(launcherApps).notifyPackageRemoved("org.example.new")
                ShadowLooper.idleMainLooper()
                assertEquals(Unit, awaitItem())
            }
        }

    @Test
    fun `a new language triggers a reload, for the apps' names in it (#238)`() =
        runTest {
            source.changes().test {
                context.sendBroadcast(Intent(Intent.ACTION_LOCALE_CHANGED))
                ShadowLooper.idleMainLooper()
                assertEquals(Unit, awaitItem())
            }
        }

    @Test
    @Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
    fun `from Android 14 any profile that comes or goes triggers a reload, also a clone's`() =
        runTest {
            source.changes().test {
                // Only a work profile's removal is also announced as a managed one's.
                listOf(Intent.ACTION_PROFILE_ADDED, Intent.ACTION_PROFILE_REMOVED).forEach {
                    context.sendBroadcast(Intent(it))
                    ShadowLooper.idleMainLooper()
                    assertEquals(Unit, awaitItem(), it)
                }
            }
        }

    // Shortcuts (#17)

    private val firefox = launcherApp("Firefox", pkg = "org.mozilla.firefox")
    private var published = listOf<ShortcutInfo>()
    private var queryFailure: RuntimeException? = null
    private val pinnedSets = mutableListOf<Triple<String, List<String>, UserHandle>>()
    private val shortcutSource =
        LauncherAppsSource(
            context,
            pendingInstalls = { installing },
            queryShortcuts = { _, _ ->
                queryFailure?.let { throw it }
                published
            },
            pinShortcuts = { pkg, ids, user -> pinnedSets += Triple(pkg, ids, user) },
        )

    /** Like Android's own: only home's pins carry the flag; the builder can't set it. */
    private fun ShortcutInfo.pinned(): ShortcutInfo =
        apply {
            ReflectionHelpers.callInstanceMethod<Unit>(
                this,
                "addFlags",
                ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType, FLAG_PINNED),
            )
        }

    private fun shortcut(
        id: String,
        label: String,
        rank: Int,
    ): ShortcutInfo =
        ShortcutInfo
            .Builder(context, id)
            .setShortLabel(label)
            .setActivity(firefox.component)
            .setIntent(Intent(Intent.ACTION_VIEW))
            .setRank(rank)
            .build()

    @Test
    fun `without being the home app there are no shortcuts`() {
        published = listOf(shortcut("tab", "New tab", 0))
        shadowOf(launcherApps).setHasShortcutHostPermission(false)

        assertEquals(AppShortcuts.NeedsHomeApp, shortcutSource.shortcuts(firefox))
    }

    @Test
    fun `the home app gets the app's shortcuts by rank`() {
        shadowOf(launcherApps).setHasShortcutHostPermission(true)
        published = listOf(shortcut("private", "New private tab", 1), shortcut("tab", " New tab ", 0))

        assertEquals(
            AppShortcuts.Available(
                listOf(AppShortcut(firefox, "tab", "New tab"), AppShortcut(firefox, "private", "New private tab")),
            ),
            shortcutSource.shortcuts(firefox),
        )
    }

    @Test
    fun `a locked profile has no shortcuts for now and a refusal needs the home app`() {
        shadowOf(launcherApps).setHasShortcutHostPermission(true)

        queryFailure = IllegalStateException("user locked")
        assertEquals(AppShortcuts.None, shortcutSource.shortcuts(firefox))
        queryFailure = SecurityException("not the launcher")
        assertEquals(AppShortcuts.NeedsHomeApp, shortcutSource.shortcuts(firefox))
    }

    @Test
    fun `the search reads all apps' shortcuts in one query per profile`() {
        shadowOf(launcherApps).setHasShortcutHostPermission(true)
        val elsewhere =
            ShortcutInfo
                .Builder(context, "other")
                .setShortLabel("Of an app not on the list")
                .setActivity(ComponentName("com.example.gone", "com.example.gone.Main"))
                .setIntent(Intent(Intent.ACTION_VIEW))
                .build()
        published = listOf(shortcut("private", "New private tab", 1), shortcut("tab", "New tab", 0), elsewhere)

        assertEquals(
            AppShortcuts.Available(
                listOf(AppShortcut(firefox, "tab", "New tab"), AppShortcut(firefox, "private", "New private tab")),
            ),
            shortcutSource.allShortcuts(listOf(firefox)),
        )
    }

    @Test
    fun `the search's shortcuts need the home app, and a locked profile is skipped`() {
        published = listOf(shortcut("tab", "New tab", 0))
        shadowOf(launcherApps).setHasShortcutHostPermission(false)
        assertEquals(AppShortcuts.NeedsHomeApp, shortcutSource.allShortcuts(listOf(firefox)))

        shadowOf(launcherApps).setHasShortcutHostPermission(true)
        queryFailure = IllegalStateException("user locked")
        assertEquals(AppShortcuts.None, shortcutSource.allShortcuts(listOf(firefox)))
        queryFailure = SecurityException("not the launcher")
        assertEquals(AppShortcuts.NeedsHomeApp, shortcutSource.allShortcuts(listOf(firefox)))
    }

    @Test
    fun `shortcuts pinned to home show past the four and are marked (#265)`() {
        shadowOf(launcherApps).setHasShortcutHostPermission(true)
        published = (0..4).map { shortcut("s$it", "Shortcut $it", it) } + shortcut("chat", "Chat with Anna", 0).pinned()

        val shown = (shortcutSource.shortcuts(firefox) as AppShortcuts.Available).shortcuts
        val searched = (shortcutSource.allShortcuts(listOf(firefox)) as AppShortcuts.Available).shortcuts

        assertEquals(listOf("s0", "s1", "s2", "s3", "chat"), shown.map { it.id })
        assertEquals(AppShortcut(firefox, "chat", "Chat with Anna", pinned = true), shown.last())
        assertEquals(shown, searched)
    }

    @Test
    fun `removing a pinned shortcut keeps the app's other pins (#265)`() {
        shadowOf(launcherApps).setHasShortcutHostPermission(true)
        published =
            listOf(
                shortcut("anna", "Chat with Anna", 0).pinned(),
                shortcut("ben", "Chat with Ben", 1).pinned(),
                shortcut("tab", "New tab", 0),
            )

        shortcutSource.unpinShortcut(AppShortcut(firefox, "anna", "Chat with Anna", pinned = true))

        assertEquals(listOf(Triple("org.mozilla.firefox", listOf("ben"), firefox.user)), pinnedSets)
    }

    @Test
    fun `the favorites learn which pinned shortcuts are still there, where that can be known (#265)`() {
        shadowOf(launcherApps).setHasShortcutHostPermission(true)
        val deleted =
            shortcut("ben", "Chat with Ben", 1).pinned().apply {
                ReflectionHelpers.callInstanceMethod<Unit>(
                    this,
                    "addFlags",
                    ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType, FLAG_DISABLED),
                )
            }
        published = listOf(shortcut("anna", "Chat with Anna", 0).pinned(), deleted, shortcut("tab", "New tab", 0))

        assertEquals(setOf("anna"), shortcutSource.pinnedShortcutIds(firefox))

        // A locked profile, a paused one or not being the home app say nothing.
        queryFailure = IllegalStateException("user locked")
        assertEquals(null, shortcutSource.pinnedShortcutIds(firefox))
        queryFailure = null
        shadowOf(userManager).addProfile(0, 10, "Work", 0x20 or 0x80)
        val work = firefox.copy(user = UserHandle.getUserHandleForUid(10 * 100_000))
        assertEquals(null, shortcutSource.pinnedShortcutIds(work))
        shadowOf(launcherApps).setHasShortcutHostPermission(false)
        assertEquals(null, shortcutSource.pinnedShortcutIds(firefox))
    }
}

/** Android's answer about a user that isn't one of this user's profiles, or is just being removed: a refusal. */
@Implements(UserManager::class)
class RefusingUserManager : ShadowUserManager() {
    @Implementation
    override fun isUserUnlocked(user: UserHandle): Boolean = throw SecurityException("not a profile of yours")
}

/** ShortcutInfo.FLAG_PINNED, hidden in the SDK. */
private const val FLAG_PINNED = 1 shl 1

/** ShortcutInfo.FLAG_DISABLED, hidden in the SDK: a pin the app took back, e.g. of a deleted chat. */
private const val FLAG_DISABLED = 1 shl 6

package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.os.Process
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupIcon
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.media.NowPlaying
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AppLabel
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import java.time.Instant

/**
 * A phone's setup for [HomeFlowsTest]: the [apps] it has and its settings, a file home reads as it is ([file]) or
 * [settings] stored through the settings store; with the layout direction ([rtl]), the font scale and what plays
 * ([song], for the media controls). Named in every test's name.
 */
internal class FlowProfile(
    private val name: String,
    val apps: List<LauncherApp>,
    val file: String? = null,
    val settings: Settings? = null,
    val rtl: Boolean = false,
    val fontScale: Float = 1f,
    val song: NowPlaying? = null,
) {
    override fun toString() = name
}

/** The time the flows run at: Monday 30 November 2026, 10:00 UTC, for focus mode and the time limits. */
internal val FlowNow: Instant = Instant.parse("2026-11-30T10:00:00Z")

/**
 * The label of the app `com.example.appN`, as the released settings file names apps (#249): its first letter steps
 * through the alphabet by five, so 26 apps in a row start with every letter and the favorites aren't all under one.
 */
internal fun flowLabel(n: Int): String = "${'A' + (n * 5) % 26} App $n"

/** The app [key], labelled by its number ([flowLabel]); in the work profile unless its user serial is 0. */
internal fun flowApp(key: AppKey): LauncherApp {
    val n = key.packageName.substringAfterLast("app").toInt()
    return LauncherApp(
        key = key,
        label = flowLabel(n),
        component = ComponentName(key.packageName, key.activityName),
        user = Process.myUserHandle(),
        isMainProfile = key.userSerial == 0L,
    )
}

/** `com.example.appN` in the main profile, as the anonymized settings file names it. */
internal fun flowKey(n: Int): AppKey = AppKey("com.example.app$n", "com.example.app$n.Main", 0L)

/** Apps 1 to [count], all in the main profile. */
private fun flowApps(count: Int): List<LauncherApp> = (1..count).map { flowApp(flowKey(it)) }

/** The settings file exported from v1.15.0 on a phone (#249), anonymized; also a test resource of `:core:data`. */
private const val RELEASED_FILE = "v1.15.0.json"

/** The text of [name], a file from `settings/released` (feature/home's build.gradle.kts). */
internal fun releasedText(name: String): String =
    checkNotNull(FlowProfile::class.java.classLoader?.getResource(name)) { "$name not on the classpath" }.readText()

/** Every app the released file names, in any profile: the phone had them all. */
private fun releasedApps(): List<LauncherApp> =
    Regex(""""packageName"\s*:\s*"([^"]+)"\s*,\s*"activityName"\s*:\s*"([^"]+)"\s*,\s*"userSerial"\s*:\s*(\d+)""")
        .findAll(releasedText(RELEASED_FILE))
        .map { AppKey(it.groupValues[1], it.groupValues[2], it.groupValues[3].toLong()) }
        .distinct()
        .map(::flowApp)
        .toList()

/** The song the media controls show in the profiles that have them (#25). */
private val FlowSong =
    NowPlaying(
        packageName = "org.example.music",
        title = "Chiptune Sunrise",
        artist = "The Pixels",
        playing = true,
        canSkipPrevious = true,
        canSkipNext = true,
        art = null,
    )

/**
 * The profiles every flow runs under (#295), by name: the test runner reads the names outside Robolectric, where no
 * Android class can be made, so each profile is only made by [named], in the test.
 */
internal object FlowProfiles {
    val names: List<String> = listOf(DEFAULTS, RELEASED, EVERYTHING, RTL_LARGE)

    fun named(name: String): FlowProfile =
        when (name) {
            DEFAULTS -> defaults()
            RELEASED -> released()
            EVERYTHING -> everything()
            RTL_LARGE -> rtlLarge()
            else -> error("No profile $name")
        }

    /** The defaults, with five favorites: without any most flows have nothing to touch. */
    private fun defaults() =
        FlowProfile(
            DEFAULTS,
            apps = flowApps(30),
            settings = Settings(favorites = (1..5).map(::flowKey)),
        )

    /**
     * The real phone's file from v1.15.0 (#249), read as the app reads it: swipe left opens an app, a triple tap the
     * cartridges, the rail's letters show only while touched, a cartridge is in, pet, world and weather are on.
     */
    private fun released() =
        FlowProfile(
            RELEASED,
            apps = releasedApps(),
            file = RELEASED_FILE,
        )

    /**
     * Every gesture does something; the rail shows only letters with apps and only while touched; the pet, the
     * music controls, a focus that greys out a favorite, a time limit, a group, an app's own name, a favorite
     * shortcut and the last used app's row are on.
     */
    private fun everything() =
        FlowProfile(
            EVERYTHING,
            apps = flowApps(30),
            settings =
                Settings(
                    favorites = (1..5).map(::flowKey),
                    groups =
                        GroupSettings(
                            listOf(AppGroup("chats", "Chats", GroupIcon.Chat, (7..9).map(::flowKey))),
                        ),
                    labels = listOf(AppLabel(flowKey(10), "Zebra Notes")),
                    gestures =
                        Gestures(
                            swipeUp = GestureAction.Search,
                            swipeDown = GestureAction.AllApps,
                            longPress = GestureAction.Lock,
                            doubleTap = GestureAction.App,
                            tripleTap = GestureAction.Cartridges,
                            swipeLeft = GestureAction.App,
                            swipeRight = GestureAction.Settings,
                            searchButton = false,
                            doubleTapApp = flowKey(12),
                            swipeLeftApp = flowKey(11),
                        ),
                    notifications = NotificationSettings(media = true),
                    focus =
                        FocusMode.start(
                            FocusSettings(apps = setOf(flowKey(3)), behavior = FocusBehavior.GreyOut),
                            FlowNow,
                            60,
                        ),
                    world = WorldSettings(enabled = true),
                    pet = PetSettings(enabled = true, name = "Pixi"),
                ).let { s ->
                    val limited = s.withTimeLimit(flowKey(4), 30)
                    limited
                        .copy(
                            timeLimits = limited.timeLimits.copy(enabled = true, atLimit = LimitAction.Mark),
                            appearance =
                                s.appearance.copy(
                                    railOnlyWhileTouched = true,
                                    railOnlyLettersWithApps = true,
                                    lastApp = LastAppPlacement.Top,
                                ),
                        ).withFavoriteShortcut(FavoriteShortcut(flowKey(6), "new", "New message"))
                },
            song = FlowSong,
        )

    /**
     * Right to left at a large font: sideways swipes (left opens an app, right the list of all apps) and the rail's
     * letters only while touched, as on the phone the rail broke on (#295).
     */
    private fun rtlLarge() =
        FlowProfile(
            RTL_LARGE,
            apps = flowApps(30),
            settings =
                Settings(
                    favorites = (1..5).map(::flowKey),
                    gestures =
                        Gestures(
                            swipeLeft = GestureAction.App,
                            swipeRight = GestureAction.AllApps,
                            swipeLeftApp = flowKey(11),
                        ),
                ).let { s -> s.copy(appearance = s.appearance.copy(railOnlyWhileTouched = true)) },
            rtl = true,
            fontScale = 1.6f,
        )
}

private const val DEFAULTS = "default settings"
private const val RELEASED = "released v1.15.0"
private const val EVERYTHING = "everything on"
private const val RTL_LARGE = "right to left, large font"

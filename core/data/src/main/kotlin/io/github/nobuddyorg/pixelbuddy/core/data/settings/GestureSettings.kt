package io.github.nobuddyorg.pixelbuddy.core.data.settings

import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSettings
import io.github.nobuddyorg.pixelbuddy.core.data.apps.cleanName
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconLayer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.NeonStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.OriginalShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palette
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.Palettes
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.outline.OutlineColours
import kotlinx.serialization.Serializable
import java.time.Duration
import kotlin.math.roundToInt

// Gestures and the search (#257).

/** What the gestures on home do (#12). */
@Serializable
data class Gestures(
    val swipeUp: GestureAction = GestureAction.Search,
    val swipeDown: GestureAction = GestureAction.Notifications,
    val longPress: GestureAction = GestureAction.Settings,
    /** Double tap on empty space (#16); off by default, so a single tap isn't delayed. */
    val doubleTap: GestureAction = GestureAction.Nothing,
    /** Triple tap on empty space; off by default, so a double tap isn't delayed while home waits for a third. */
    val tripleTap: GestureAction = GestureAction.Nothing,
    /** Sideways swipes on the favorites (#96); off by default, so sideways drags stay as they were. */
    val swipeLeft: GestureAction = GestureAction.Nothing,
    val swipeRight: GestureAction = GestureAction.Nothing,
    /** "▲ Search" at the bottom of home (#90). Hidden only while a gesture opens the search, see [showsSearchButton]. */
    val searchButton: Boolean = true,
    /**
     * The search offers searching the web for what was typed. Nothing leaves the phone until that line is tapped,
     * and then the text goes to the phone's web search app, not from PixelBuddy.
     */
    val webSearch: Boolean = true,
    /**
     * The search offers searching the map, the Play Store, YouTube and Spotify for what was typed, each only while an
     * app for it is installed. Like [webSearch], nothing leaves the phone until that line is tapped, and then from that
     * app.
     */
    val searchMaps: Boolean = true,
    val searchPlayStore: Boolean = true,
    val searchYouTube: Boolean = true,
    val searchSpotify: Boolean = true,
    /** The search also finds the apps' shortcuts (#69); needs PixelBuddy to be the home app. */
    val searchShortcuts: Boolean = true,
    /** The search also finds pages of the phone's settings (#69). */
    val searchSettings: Boolean = true,
    /** The search also finds contacts (#69); off until chosen, as it needs the contacts permission. */
    val searchContacts: Boolean = false,
    /**
     * The search shows the most used apps while nothing is typed, instead of every app, as counted on this phone from
     * the apps PixelBuddy opens. Turned off, the counts are deleted.
     */
    val searchMostUsed: Boolean = true,
    /**
     * One short click, like a key press, once an upward swipe is far enough to open the search, or a quick flick opens
     * it. Off, only the click goes: the swipe still has to get that far.
     */
    val searchVibration: Boolean = true,
    /**
     * The search also finds hidden apps, marked as such (#274). Off, a hidden app shows only on the settings' page of
     * favorites and hidden apps, for a phone someone else types into too. Not a lock: Android's own settings still list
     * it. A gesture set to a hidden app still opens it.
     */
    val searchHidden: Boolean = true,
    /**
     * The app each gesture opens with [GestureAction.App] (#96). One property per gesture, not a map: a gesture a
     * newer version adds would make a map unreadable here, an unknown property is just ignored. Null for none, also
     * once the app was uninstalled; home then says so.
     */
    val swipeUpApp: AppKey? = null,
    val swipeDownApp: AppKey? = null,
    val swipeLeftApp: AppKey? = null,
    val swipeRightApp: AppKey? = null,
    val doubleTapApp: AppKey? = null,
    val longPressApp: AppKey? = null,
    val tripleTapApp: AppKey? = null,
    /** The group each gesture opens as a pop-up with [GestureAction.Group] (#382), by id; null for all groups. */
    val swipeUpGroup: String? = null,
    val swipeDownGroup: String? = null,
    val swipeLeftGroup: String? = null,
    val swipeRightGroup: String? = null,
    val doubleTapGroup: String? = null,
    val longPressGroup: String? = null,
    val tripleTapGroup: String? = null,
    /** The round floating button (#382), whose tap, swipe up and long press are gestures too. */
    val button: HomeButton = HomeButton(),
) {
    /** What the four swipes do. */
    private val swipes: List<GestureAction> get() = listOf(swipeUp, swipeDown, swipeLeft, swipeRight)

    /** What every gesture does, as used. */
    private val used: List<GestureAction> get() = Gesture.entries.map(::action)

    /** Whether a gesture locks the screen. */
    val usesLock: Boolean get() = GestureAction.Lock in used

    /** Whether a gesture needs the lock service, to lock or for what else only that can do (#382). */
    val needsLockService: Boolean get() = used.any { it.needsLockService }

    /**
     * Whether a gesture on the favorites opens the search. A swipe down that falls back to it (no notification
     * shade) doesn't count: that fallback isn't sure on every phone.
     */
    val opensSearch: Boolean
        get() = GestureAction.Search in used

    /**
     * Whether home shows "▲ Search": as chosen, but always while no gesture opens the search, so the search can
     * always be reached (#90).
     */
    val showsSearchButton: Boolean get() = searchButton || !opensSearch

    /**
     * The long press on empty space, as used: it opens the settings whenever no swipe does, so the settings can
     * always be reached.
     */
    val effectiveLongPress: GestureAction
        get() = if (GestureAction.Settings !in swipes) GestureAction.Settings else longPress

    /** What [gesture] is set to, as stored. */
    private fun stored(gesture: Gesture): GestureTarget =
        when (gesture) {
            Gesture.SwipeUp -> GestureTarget(swipeUp, swipeUpApp, swipeUpGroup)
            Gesture.SwipeDown -> GestureTarget(swipeDown, swipeDownApp, swipeDownGroup)
            Gesture.SwipeLeft -> GestureTarget(swipeLeft, swipeLeftApp, swipeLeftGroup)
            Gesture.SwipeRight -> GestureTarget(swipeRight, swipeRightApp, swipeRightGroup)
            Gesture.DoubleTap -> GestureTarget(doubleTap, doubleTapApp, doubleTapGroup)
            Gesture.TripleTap -> GestureTarget(tripleTap, tripleTapApp, tripleTapGroup)
            Gesture.LongPress -> GestureTarget(longPress, longPressApp, longPressGroup)
            Gesture.ButtonTap -> button.tap
            Gesture.ButtonSwipeUp -> button.swipeUp
            Gesture.ButtonLongPress -> button.longPress
        }

    /**
     * What [gesture] does, as used: the long press opens the settings while no swipe does, and the floating button's do
     * nothing while it is off.
     */
    fun action(gesture: Gesture): GestureAction =
        when {
            gesture == Gesture.LongPress -> effectiveLongPress
            gesture.onButton && !button.enabled -> GestureAction.Nothing
            else -> stored(gesture).action
        }

    /** The app [gesture] opens (#96); null if it opens none or its app is gone. */
    fun app(gesture: Gesture): AppKey? = stored(gesture).app.takeIf { action(gesture) == GestureAction.App }

    /** The id of the group [gesture] opens with [GestureAction.Group] (#382); null for all groups. */
    fun group(gesture: Gesture): String? = stored(gesture).group.takeIf { action(gesture) == GestureAction.Group }

    /**
     * [gesture] does [action]; [app] is kept only with [GestureAction.App] and [group] with [GestureAction.Group], so no
     * other action holds on to one.
     */
    fun with(
        gesture: Gesture,
        action: GestureAction,
        app: AppKey? = null,
        group: String? = null,
    ): Gestures {
        val key = app.takeIf { action == GestureAction.App }
        val id = group.takeIf { action == GestureAction.Group }
        val target = GestureTarget(action, key, id)
        return when (gesture) {
            Gesture.SwipeUp -> copy(swipeUp = action, swipeUpApp = key, swipeUpGroup = id)
            Gesture.SwipeDown -> copy(swipeDown = action, swipeDownApp = key, swipeDownGroup = id)
            Gesture.SwipeLeft -> copy(swipeLeft = action, swipeLeftApp = key, swipeLeftGroup = id)
            Gesture.SwipeRight -> copy(swipeRight = action, swipeRightApp = key, swipeRightGroup = id)
            Gesture.DoubleTap -> copy(doubleTap = action, doubleTapApp = key, doubleTapGroup = id)
            Gesture.TripleTap -> copy(tripleTap = action, tripleTapApp = key, tripleTapGroup = id)
            Gesture.LongPress -> copy(longPress = action, longPressApp = key, longPressGroup = id)
            Gesture.ButtonTap -> copy(button = button.copy(tap = target))
            Gesture.ButtonSwipeUp -> copy(button = button.copy(swipeUp = target))
            Gesture.ButtonLongPress -> copy(button = button.copy(longPress = target))
        }
    }

    /** With nothing where a gesture needs the lock service: for a build without it, with settings from one with it. */
    fun withoutLockService(): Gestures =
        Gesture.entries
            .filter { stored(it).action.needsLockService }
            .fold(this) { gestures, gesture -> gestures.with(gesture, GestureAction.Nothing) }

    /** Every app a gesture opens, e.g. to clean up after uninstalls. */
    val appKeys: Set<AppKey> get() = Gesture.entries.mapNotNullTo(HashSet()) { stored(it).app }

    /** Without [apps] (they were uninstalled): those gestures still open an app, but none, which home says. */
    fun without(apps: Set<AppKey>): Gestures =
        Gesture.entries
            .filter { stored(it).app in apps }
            .fold(this) { gestures, gesture -> gestures.with(gesture, stored(gesture).action) }
}

/** What one of the floating button's gestures does (#382), with the app or the group it opens, if it does that. */
@Serializable
data class GestureTarget(
    val action: GestureAction = GestureAction.Nothing,
    val app: AppKey? = null,
    /** The group's id; null for all groups. */
    val group: String? = null,
)

/**
 * The floating button on home (#382), the one round thing there: what its gestures do, its [icon] and where it is. Off
 * until chosen. What it does then needs no lock service, so switching it on asks for nothing.
 */
@Serializable
data class HomeButton(
    val enabled: Boolean = false,
    val tap: GestureTarget = GestureTarget(GestureAction.AllApps),
    val swipeUp: GestureTarget = GestureTarget(GestureAction.QuickSettings),
    val longPress: GestureTarget = GestureTarget(GestureAction.Settings),
    /** Null for the one of what a tap does. */
    val icon: ButtonIcon? = null,
    val side: ButtonSide = ButtonSide.End,
    /** From that side: from the letters at the end, from the screen's edge at the start. */
    val sideDp: Int = SIDE_DP,
    /** From the bottom of home, above the navigation bar: 0 is beside "▲ Search". */
    val bottomDp: Int = 0,
) {
    /** The icon it shows. */
    val shownIcon: ButtonIcon get() = icon ?: ButtonIcon.of(tap.action)

    companion object {
        const val SIDE_DP: Int = 8
        const val MAX_SIDE_DP: Int = 200
        const val MAX_BOTTOM_DP: Int = 400
    }
}

/** The side of home the floating button is on (#382); the letters are at the end. Stored: don't rename. */
@Serializable
enum class ButtonSide { Start, End }

/** The gestures on home, to read and change what each does. Not stored: [Gestures] has a property for each. */
enum class Gesture {
    SwipeUp,
    SwipeDown,
    SwipeLeft,
    SwipeRight,
    DoubleTap,
    TripleTap,
    LongPress,
    ButtonTap,
    ButtonSwipeUp,
    ButtonLongPress,
    ;

    /** Whether it is one on the floating button (#382), not on home itself. */
    val onButton: Boolean get() = this == ButtonTap || this == ButtonSwipeUp || this == ButtonLongPress
}

/**
 * What a gesture does, in the order Settings → Gestures lists them: home's own, then the phone's, then what opens an app.
 * Stored in the settings: don't rename.
 */
@Serializable
enum class GestureAction {
    Nothing,
    Search,

    /**
     * Opens the list of all apps, A to Z, at the top, like a letter on the rail does (#117). Not the search: the ▲
     * Search button stays while no gesture opens that.
     */
    AllApps,
    Settings,

    /**
     * Starts a focus (#95) as long as the last one; while one is on, asks whether to end it early, like a tap on its
     * countdown. Without apps to pause: its settings.
     */
    Focus,

    /** Lists the cartridges to put one in or eject it, like a tap on the slot (#102); none yet: their settings. */
    Cartridges,

    /** Puts the next cartridge in without the list (#382), after the last one the usual setup; none yet: their settings. */
    NextCartridge,

    /**
     * Plays one of the world's rare surprises at once (#332), whatever the motion, unless Android's animations are off;
     * nothing without a world.
     */
    Surprise,
    Notifications,

    /** Pulls down the quick settings (#382), as a swipe with two fingers does. */
    QuickSettings,

    /** Locks the screen through the opt-in lock service (#16). */
    Lock,

    /** Opens Android's own power menu (#382), to restart or turn off: an app can't do that itself. */
    PowerMenu,

    /** Takes a screenshot of home (#382), as Android's own buttons do: PixelBuddy never gets it. */
    Screenshot,

    /** Shows Android's recent apps (#382), as the system's own button or swipe does. */
    Recents,

    /** Switches the flashlight on or off (#382). */
    Flashlight,

    /** Presses a headset's play button (#382): pauses what plays, or plays on. */
    PlayPause,

    /** Presses a headset's button for the next track (#382). */
    NextTrack,

    /** Shows Android's volume slider (#382). */
    Volume,

    /** Opens Android's panel for Wi-Fi and mobile data (#382); an app can't switch them itself. */
    Internet,

    /** Opens the camera (#382). */
    Camera,

    /** Opens the clock app at its alarms (#382). */
    Alarms,

    /** Opens the clock app at its timers (#382). */
    Timers,

    /** Opens the phone's assistant, listening (#382). */
    Assistant,

    /** Opens a group over home (#382), or all groups, see [Gestures.group]; always as a pop-up. */
    Group,

    /** Opens the app chosen for the gesture (#96), see [Gestures.app]. */
    App,
    ;

    /** Whether only the lock service can do it: Android lets no other part of an app (#16, #382). */
    val needsLockService: Boolean
        get() = this == Lock || this == PowerMenu || this == Screenshot || this == Recents
}

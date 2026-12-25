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
) {
    /** What the four swipes do. */
    private val swipes: List<GestureAction> get() = listOf(swipeUp, swipeDown, swipeLeft, swipeRight)

    /** What every gesture does, as used. */
    private val used: List<GestureAction> get() = swipes + effectiveLongPress + doubleTap + tripleTap

    /** Whether a gesture locks the screen, which needs the lock service. */
    val usesLock: Boolean
        get() = GestureAction.Lock in used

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

    /** What [gesture] does, as used: the long press opens the settings while no swipe does. */
    fun action(gesture: Gesture): GestureAction =
        when (gesture) {
            Gesture.SwipeUp -> swipeUp
            Gesture.SwipeDown -> swipeDown
            Gesture.SwipeLeft -> swipeLeft
            Gesture.SwipeRight -> swipeRight
            Gesture.DoubleTap -> doubleTap
            Gesture.TripleTap -> tripleTap
            Gesture.LongPress -> effectiveLongPress
        }

    /** The app [gesture] opens (#96); null if it opens none or its app is gone. */
    fun app(gesture: Gesture): AppKey? {
        if (action(gesture) != GestureAction.App) return null
        return when (gesture) {
            Gesture.SwipeUp -> swipeUpApp
            Gesture.SwipeDown -> swipeDownApp
            Gesture.SwipeLeft -> swipeLeftApp
            Gesture.SwipeRight -> swipeRightApp
            Gesture.DoubleTap -> doubleTapApp
            Gesture.TripleTap -> tripleTapApp
            Gesture.LongPress -> longPressApp
        }
    }

    /** [gesture] does [action]; [app] is kept only with [GestureAction.App], so no other action holds on to an app. */
    fun with(
        gesture: Gesture,
        action: GestureAction,
        app: AppKey? = null,
    ): Gestures {
        val key = app.takeIf { action == GestureAction.App }
        return when (gesture) {
            Gesture.SwipeUp -> copy(swipeUp = action, swipeUpApp = key)
            Gesture.SwipeDown -> copy(swipeDown = action, swipeDownApp = key)
            Gesture.SwipeLeft -> copy(swipeLeft = action, swipeLeftApp = key)
            Gesture.SwipeRight -> copy(swipeRight = action, swipeRightApp = key)
            Gesture.DoubleTap -> copy(doubleTap = action, doubleTapApp = key)
            Gesture.TripleTap -> copy(tripleTap = action, tripleTapApp = key)
            Gesture.LongPress -> copy(longPress = action, longPressApp = key)
        }
    }

    /** With nothing where a gesture locks: for a build that can't, with settings from one that can. */
    fun withoutLock(): Gestures {
        fun GestureAction.kept() = if (this == GestureAction.Lock) GestureAction.Nothing else this
        return copy(
            swipeUp = swipeUp.kept(),
            swipeDown = swipeDown.kept(),
            swipeLeft = swipeLeft.kept(),
            swipeRight = swipeRight.kept(),
            doubleTap = doubleTap.kept(),
            tripleTap = tripleTap.kept(),
            longPress = longPress.kept(),
        )
    }

    /** Every app a gesture opens, e.g. to clean up after uninstalls. */
    val appKeys: Set<AppKey>
        get() =
            setOfNotNull(
                swipeUpApp,
                swipeDownApp,
                swipeLeftApp,
                swipeRightApp,
                doubleTapApp,
                tripleTapApp,
                longPressApp,
            )

    /** Without [apps] (they were uninstalled): those gestures still open an app, but none, which home says. */
    fun without(apps: Set<AppKey>): Gestures {
        if (appKeys.none { it in apps }) return this

        fun AppKey?.kept() = this?.takeUnless { it in apps }
        return copy(
            swipeUpApp = swipeUpApp.kept(),
            swipeDownApp = swipeDownApp.kept(),
            swipeLeftApp = swipeLeftApp.kept(),
            swipeRightApp = swipeRightApp.kept(),
            doubleTapApp = doubleTapApp.kept(),
            tripleTapApp = tripleTapApp.kept(),
            longPressApp = longPressApp.kept(),
        )
    }
}

/** The gestures on home, to read and change what each does. Not stored: [Gestures] has a property for each. */
enum class Gesture { SwipeUp, SwipeDown, SwipeLeft, SwipeRight, DoubleTap, TripleTap, LongPress }

/** What a gesture does, in the order Settings → Gestures goes through them. Stored in the settings: don't rename. */
@Serializable
enum class GestureAction {
    Nothing,
    Search,

    /**
     * Opens the list of all apps, A to Z, at the top, like a letter on the rail does (#117). Not the search: the ▲
     * Search button stays while no gesture opens that.
     */
    AllApps,
    Notifications,
    Settings,

    /** Locks the screen through the opt-in lock service (#16). */
    Lock,

    /** Lists the cartridges to put one in or eject it, like a tap on the slot (#102); none yet: their settings. */
    Cartridges,

    /**
     * Plays one of the world's rare surprises at once (#332), whatever the motion, unless Android's animations are off;
     * nothing without a world. Before [App], so cycling through the actions in the settings reaches it.
     */
    Surprise,

    /** Opens the app chosen for the gesture (#96), see [Gestures.app]. */
    App,
}

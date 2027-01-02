package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppShortcuts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppState
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupOpening
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeFavorite
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.ListItem
import io.github.nobuddyorg.pixelbuddy.core.data.apps.Profile
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.of
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ButtonSide
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeButton
import io.github.nobuddyorg.pixelbuddy.core.data.settings.HomeLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppOutlineShape
import io.github.nobuddyorg.pixelbuddy.core.data.settings.RailCurve
import io.github.nobuddyorg.pixelbuddy.core.data.usage.LimitState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackdropState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BackgroundVeil
import io.github.nobuddyorg.pixelbuddy.core.designsystem.HomeBackground
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MovingSky
import io.github.nobuddyorg.pixelbuddy.core.designsystem.MovingSkyState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelShapes
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelSymbol
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelText
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyHabit
import io.github.nobuddyorg.pixelbuddy.core.designsystem.endAt
import io.github.nobuddyorg.pixelbuddy.core.designsystem.rememberBackdropState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.rememberMovingSkyState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.rememberReducedMotion
import io.github.nobuddyorg.pixelbuddy.core.rail.GroupsOnRail
import io.github.nobuddyorg.pixelbuddy.core.rail.Rail
import io.github.nobuddyorg.pixelbuddy.core.rail.RailOptions
import io.github.nobuddyorg.pixelbuddy.core.rail.SectionPlate
import io.github.nobuddyorg.pixelbuddy.core.search.AppSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.Instant

/** Which of home's views shows (#254); Home (a new resetKey) and Back go to [Favorites]. */
internal enum class HomeView {
    /** The favorites under the clock. */
    Favorites,

    /** Every app, A to Z with section labels, and the groups (#91); the rail jumps between the sections. */
    AllApps,

    /** The search field; without a query it shows the most used apps, or every app while they are off. */
    Search,
}

/** The row id of the last started app on home. */
private const val LAST_ROW = "last/"

/**
 * What marks apps on home (#179), passed together: the [lastApp] started (#69), shown with the favorites (above them
 * if [lastAppOnTop]) unless it is one; its outline [lastAppOutline] (#93, null: none, the "Last used" mark in the
 * accent colour) with [lastAppOutlineShape]'s corners (#112); apps with a pause before they open ([launchPauses],
 * #98) and their daily [limits] (#97, empty while time limits are off); apps a focus [paused] (#95, shown grey and
 * marked; empty while none is or it hides them), and whether it hides every favorite ([favoritesPaused]).
 */
@Immutable
data class AppMarks(
    val lastApp: LauncherApp? = null,
    val lastAppOnTop: Boolean = true,
    val lastAppOutline: Color? = null,
    val lastAppOutlineShape: LastAppOutlineShape = LastAppOutlineShape.Rounded,
    val launchPauses: Set<AppKey> = emptySet(),
    val limits: Map<AppKey, LimitState> = emptyMap(),
    val paused: Set<AppKey> = emptySet(),
    val favoritesPaused: Boolean = false,
)

/**
 * Home screen: the dithered sky, the [header] (clock and info line), the app list and the [AlphabetRail].
 *
 * The list shows the favorites. A rail letter shows every app, scrolled to that letter, with a back button; there
 * the list scrolls freely and swipes do nothing, until ★, the back button, a tap on empty space, Back or Home
 * ([resetKey] changes) go back to the favorites; a gesture can open that list too, at the top (#117). "Search" opens
 * the search with the keyboard, unless [Gestures.showsSearchButton] hides it (#90); TalkBack then has a Search action.
 * On the favorites, swipes up and down and a long press on empty space do what [gestures] say; a swipe follows the
 * finger and acts on release. An upward swipe changes nothing for its first stretch, the swipe distance, so a short
 * one leaves home as it is; from there it slides the search in with the finger as it fades home out (#86, #112),
 * with one short click like a key press as letting go now opens it (unless [Gestures.searchVibration] is off), and
 * with it home gives a little and the bottom glows, coming in quickly (#352). While
 * nothing is typed the search shows the [mostUsed] apps. Sideways swipes (#96) count only once [gestures] give
 * them an action, and only on the favorites, away from the screen edges' Back strips, the rail and the music
 * controls (which swipe aside themselves, #103).
 * [onOpenNotifications] opens the notification shade and returns false if it can't, then the search opens
 * instead. A double tap does nothing unless [gestures] give it an action, so single
 * taps aren't delayed. [onLock] locks the screen (#16), [onPowerMenu] and [onScreenshot] are the lock service's too
 * (#382); [onAction] does what else isn't home's own view. The round floating button ([Gestures.button]), on the favorites while they aren't reordered, has gestures of
 * its own; it keeps off the letters, "▲ Search" and the pet, and the favorites scroll out from under it ([ButtonSpot]).
 * A gesture that opens a group shows it as a pop-up, or calls [onMissingGroup] if it isn't there. One that opens an app (#96) starts it like a tap
 * ([onAppClick], so also after its pause, #98), or calls [onMissingApp] if it isn't there. Tapping an app starts it,
 * a long press opens its menu ([AppMenu]) with its newest notification at the top (#92); its "Rename" asks for the
 * new name here ([RenameDialog], #99), which goes to [onAppAction] as [AppAction.SetLabel]. The menu of an app in
 * [launchPauses] takes its pause before opening away again (#98); the pause itself is the caller's, like opening the
 * app. Apps in [limits] show how far they are into their daily time (#97): the icon's colour drains with it, grey once
 * it is up; asking before they open is the caller's too. TalkBack always offers opening the
 * settings, and locking when a gesture locks. The theme's moving sky (#81) moves over the sky while home shows the
 * favorites and stops while the search, the list of all apps, a menu or something else ([covered]) lies over it.
 * The one touch it takes is a tap on its rare saucer, which zips away; any other tap does what it always did. Apps
 * [paused] by a focus (#95) stay where they are, grey and marked, without their notification dot; a tap on one goes to
 * [onAppClick] like any other, which keeps it shut, so the search stays open, until a new [closeSearch] says it was
 * opened anyway. While a focus hides every favorite, [favoritesPaused] says so in their place.
 * The list of all apps has the user's groups (#91) where [HomeApps.sections] puts them, each with its [groupIcon]; so
 * does the search while it lists every app. A tap opens or closes a group in place, and it stays open while
 * PixelBuddy runs, also after Home; or, as [HomeApps.groupOpening] says, it opens over the list ([GroupPopUp]) until
 * one of its apps starts, Back, a tap beside it or Home. A long press edits it ([onEditGroup]). Its apps show in it
 * like anywhere else, with their marks, limits and focus looks; closed, it has a dot for their notifications. An app's
 * menu puts it into a group or starts a new one with it ([AppAction.SetGroup], [AppAction.NewGroup]). While the groups
 * sit above or below the letters, the rail has ■ for them. A typed search finds them by name, before the shortcuts,
 * and opens one in the list of all apps, or over the search if groups pop up; the apps it finds say which group they
 * are in. A group can be a favorite too, and so can one entry with all groups: they open right there, in place until
 * Home or as a pop-up, and a long press opens their menu ([onMoveFavorite], [onRemoveFavorite], [onEditGroups]).
 * The day on the sky ([skyHabit], #101) decides the clouds, the stars and a storm cloud of the theme's moving sky,
 * or of its still layer when only the day is on the sky. With [onSkyTap], a tap on empty sky on the favorites opens
 * "Your day" (not while they are reordered or something lies over home; the saucer still takes its tap first), and
 * TalkBack offers it as an action; elsewhere such a tap goes back to the favorites, as always. The [pet] (#94) sits at
 * the start of the row with "▲ Search", under the favorites' icons, and the button stays centred where it is; only on
 * the favorites, not while they are reordered. It may walk along the row, before the label ([PetLane]).
 */
@Composable
fun HomeScreen(
    home: HomeApps,
    onAppClick: (LauncherApp, LaunchFrom?) -> Unit,
    onAppAction: (AppAction) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Int = 0,
    gestures: Gestures = Gestures(),
    onOpenNotifications: () -> Boolean = { false },
    /** Pulls down the quick settings (#382); false if it can't, then the search opens, as for the notifications. */
    onOpenQuickSettings: () -> Boolean = { false },
    onLock: () -> Unit = {},
    onPowerMenu: () -> Unit = {},
    onScreenshot: () -> Unit = {},
    /** A gesture with an action that isn't home's own view (#382), e.g. the flashlight or the next cartridge. */
    onAction: (GestureAction) -> Unit = {},
    /** A gesture that lists the cartridges (#102). */
    onCartridges: () -> Unit = {},
    /**
     * The app a gesture opens (#96) isn't there: uninstalled, disabled, not installed yet after an import, or hidden
     * by a focus (#95). Its key, if the gesture has one.
     */
    onMissingApp: (AppKey?) -> Unit = {},
    /** The group a gesture opens (#382) was deleted or has no apps to show. */
    onMissingGroup: () -> Unit = {},
    header: @Composable () -> Unit = {},
    icon: @Composable (LauncherApp) -> Unit = {},
    /** An app's icon on the floating button (#382), which opens it. */
    buttonIcon: @Composable (LauncherApp) -> Unit = icon,
    /** An app's shortcuts for its menu (#17), read when the menu opens. */
    shortcuts: suspend (LauncherApp) -> AppShortcuts = { AppShortcuts.None },
    shortcutIcon: @Composable (AppShortcut) -> Unit = {},
    /** A shortcut's icon among the favorites (#265), as large as the app icons so the names line up. */
    favoriteShortcutIcon: @Composable (AppShortcut) -> Unit = shortcutIcon,
    /** Notifications for the dots on the icons and the menus (#24, #92); empty without the opt-in access. */
    notifications: List<AppNotification> = emptyList(),
    /** Opening one names the app whose menu it is in, for its pause (#98), which is the caller's like the app's. */
    onNotification: (NotificationAction) -> Unit = {},
    /** The widget in the slot with the favorites (#26), if there is one. */
    widget: (@Composable () -> Unit)? = null,
    widgetBelow: Boolean = false,
    /** Searches the web for a query typed in the search; null leaves that out. */
    onWebSearch: ((String) -> Unit)? = null,
    /** Whether a focus pauses the app that takes the web search (#231): the search then stays, as for app rows. */
    webSearchPaused: () -> Boolean = { false },
    /** Apps whose own search the search offers below the web search, e.g. YouTube. */
    searchIn: List<SearchIn> = emptyList(),
    onSearchIn: (SearchIn, String) -> Unit = { _, _ -> },
    /** Names next to the favorites; without them only the icons show. */
    favoriteLabels: Boolean = true,
    /** The alphabet rail's letter size and when its letters show (#179). */
    rail: RailOptions = RailOptions(),
    /** What else the search finds for a query: shortcuts, contacts, settings pages (#69). */
    moreResults: @Composable (String) -> List<SearchHit> = { emptyList() },
    /** What marks apps: the last one, pauses, time limits and focus (#179). */
    marks: AppMarks = AppMarks(),
    /** Something lies over home, like the pause before an app opens (#98): the moving sky stops (#81). */
    covered: Boolean = false,
    /** Where the moving sky is (#81); for tests. */
    movingSkyState: MovingSkyState = rememberMovingSkyState(),
    /** Where the world is (#303), which the gesture "Show a surprise" asks for one of its surprises (#332); for tests. */
    backdropState: BackdropState = rememberBackdropState(),
    /** Margins and gaps (#110), the same for the favorites, the list of all apps and the search. */
    layout: HomeLayout = HomeLayout(),
    /** A new value ends the search, as when an app starts: a paused app was opened anyway after its question (#95). */
    closeSearch: Int = 0,
    /**
     * The most used apps, shown in the search while nothing is typed, most used first; empty while none was counted
     * yet. Null while they are off: the search then lists every app.
     */
    mostUsed: List<LauncherApp>? = null,
    /** A group's symbol (#91), as large as the app icons so the names line up. */
    groupIcon: @Composable (HomeGroup) -> Unit = { PixelSymbol(it.icon.pixels, 48.dp) },
    /** A long press on a group in the list (#91): its editor in the settings. */
    onEditGroup: (HomeGroup) -> Unit = {},
    /** The symbol of the favorite with all groups, as large as [groupIcon]. */
    allGroupsIcon: @Composable () -> Unit = { PixelSymbol(AllGroupsPixels, 48.dp) },
    /** The settings of all groups, from that favorite's menu. */
    onEditGroups: () -> Unit = {},
    /** Moves a favorite that is a group, or all groups, by some places among the favorites; negative is up. */
    onMoveFavorite: (FavoriteRef, Int) -> Unit = { _, _ -> },
    /** Takes such a favorite off the favorites. */
    onRemoveFavorite: (FavoriteRef) -> Unit = {},
    /** The day on the sky (#101); null leaves the sky as the moving sky draws it. */
    skyHabit: SkyHabit? = null,
    /**
     * The pixel pet (#94); null for none. It gets its lane along the row (#94): given the row's width, where in it the
     * lane is, read while laying out. [petPlace] says where the user wants it.
     */
    pet: (@Composable (lane: (Int) -> PetLane.Span, paused: Boolean) -> Unit)? = null,
    petPlace: PetPlace = PetPlace(),
    /** Opens "Your day" (#101); null: a tap on empty sky does what it always did. */
    onSkyTap: (() -> Unit)? = null,
) {
    val lastApp = marks.lastApp
    val lastAppOnTop = marks.lastAppOnTop
    val lastAppOutline = marks.lastAppOutline
    val lastAppOutlineShape = marks.lastAppOutlineShape
    val launchPauses = marks.launchPauses
    val limits = marks.limits
    val paused = marks.paused
    val favoritesPaused = marks.favoritesPaused
    val railOnlyLettersWithApps = rail.onlyLettersWithApps
    val title = stringResource(R.string.home_screen_title)
    val openSettingsLabel = stringResource(R.string.home_open_settings)
    val lockLabel = stringResource(R.string.home_lock_screen)
    val searchLabel = stringResource(R.string.home_search)
    val dayLabel = stringResource(R.string.home_your_day)
    val openSettings by rememberUpdatedState(onOpenSettings)
    // Home (a new resetKey) goes back to the favorites. An enum is Serializable, so it is saved as it is.
    var view by rememberSaveable(resetKey) { mutableStateOf(HomeView.Favorites) }
    // Reordering the favorites by dragging (#69); Home ends it like any other view.
    var reordering by rememberSaveable(resetKey) { mutableStateOf(false) }
    // Saved, so a rotation keeps where the list was scrolled to, like the view and the rail's letter (#233).
    val allApps = rememberSaveable(resetKey, saver = LazyListState.Saver) { LazyListState() }
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    // How far an upward swipe has pulled the search in, in pixels; it opens on release past the threshold. Up to the
    // threshold nothing changes: the search only shows from there.
    val pull = remember { Animatable(0f) }
    val threshold = with(LocalDensity.current) { SwipeDistance.toPx() }
    // Pulled far enough: letting go opens the search. Read only by the bottom bar.
    val armed = remember { derivedStateOf { pull.value >= threshold } }
    // One click like a key press as the pull gets there: "▲ LET GO" is under the thumb, the finger feels it instead
    // (#112). Once per pull, however the finger trembles about the threshold; a new one after the finger lifts.
    val haptics = LocalHapticFeedback.current
    val pullClick = remember { PullClick() }
    val click = { if (pullClick.click() && gestures.searchVibration) haptics.performHapticFeedback(KeyPress) }
    // A pull past the threshold shows the search fading in, before it opens (#86).
    val pulling by remember { derivedStateOf { pull.value > threshold } }
    // How fast the finger went up when it let go of a swipe that opens the search, px/s (#87).
    val releaseSpeed = remember { mutableFloatStateOf(0f) }
    // The ▲ button's lift when the search takes over from the pull; it stays there while home fades out.
    val heldLift = remember { mutableFloatStateOf(0f) }
    // How the search rises, fitting the look (#352).
    val look = PixelBuddyTheme.style
    val rise = SearchRise.of(look.pixelFont, look.dithering, look.smoothSymbols, look.roundCorners, reducedMotion)
    // Home's lead, 0 to 1 (#352): none while a pull is short of the threshold, so home looks as at rest until the
    // click. Then its nudge and the glow along the bottom come in over a short ease-out instead of jumping; back
    // below the threshold they settle back like the pull's own spring-back. With animations turned off it just
    // switches, like the reveal.
    val leadIn = remember { Animatable(0f) }
    val reducedMotionNow by rememberUpdatedState(reducedMotion)
    LaunchedEffect(threshold) {
        snapshotFlow { SearchTransition.leadTarget(pull.value, threshold) }.collectLatest { target ->
            when {
                reducedMotionNow -> leadIn.snapTo(target)
                target > 0f -> leadIn.animateTo(target, tween(SearchTransition.LEAD_MILLIS, easing = LeadEasing))
                else -> leadIn.animateTo(target)
            }
        }
    }
    // How far home's lead had come in when the pull opened the search: home stays lifted that much (#352).
    val heldLead = remember { mutableFloatStateOf(0f) }
    val searching = view == HomeView.Search
    // Read by home's cover over the search as each touch comes, not a key of it: a long press set to open the search
    // opens it while the finger is still down, and a detector re-keyed then restarts in the middle of that touch.
    val searchingNow by rememberUpdatedState(searching)
    // With gesture navigation, a swipe in from the right edge goes back. The letters reach half into that strip, by
    // the edge (#112); a touch there scrubs once it moves up or down, so the finger can then move left freely (#69).
    // Their touch area reaches the screen edge (#84). Only the part of the strip over home counts: home keeps off the
    // system bars and the cutout, and with 3-button navigation the strip is the navigation bar itself, at the side in
    // landscape.
    val homeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val gestureEdge =
        WindowInsets.systemGestures
            .exclude(homeInsets)
            .asPaddingValues()
            .calculateEndPadding(LocalLayoutDirection.current)
    val railInset = Rail.lettersInset(gestureEdge)
    // The status bar and a cutout: the moving sky leaves them free (#81).
    val barsTop = homeInsets.asPaddingValues().calculateTopPadding()
    // Once the search opens, the blocks finish rising from where the pull left them.
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(searching) {
        if (searching) {
            val from = if (reducedMotion) 1f else SearchTransition.pullProgress(pull.value, threshold)
            heldLift.floatValue = SearchTransition.pastThreshold(pull.value, threshold)
            heldLead.floatValue = leadIn.value
            reveal.snapTo(from)
            pull.snapTo(0f)
            // The blocks carry on at the finger's speed (#87).
            val speed = releaseSpeed.floatValue / (threshold * SearchTransition.PULL_SPAN)
            releaseSpeed.floatValue = 0f
            reveal.animateTo(1f, tween(SearchTransition.revealMillis(from, speed), easing = LinearEasing))
        } else {
            heldLift.floatValue = 0f
            heldLead.floatValue = 0f
            reveal.snapTo(0f)
        }
    }
    // How far the search covers home, 0 to 1. The larger of both, so the hand-over from the pull doesn't flicker.
    val cover = { maxOf(SearchTransition.pullProgress(pull.value, threshold), if (searching) reveal.value else 0f) }
    // Home's lead, 0 to 1: nothing before the threshold, then it comes in, and it stays while the search opens (#352).
    val lead = { maxOf(leadIn.value, if (searching) heldLead.floatValue else 0f) }
    // Home stays until it has faded out under the search.
    val homeShown by remember(searching) { derivedStateOf { !searching || reveal.value < 1f } }
    // The row whose menu is open; an app can have two rows (favorite and in the list). Not saved: a menu is drawn
    // inside its row, which a rotation may leave uncomposed, and an open menu nobody sees holds the sky still (#233).
    var menuRow by remember(resetKey) { mutableStateOf<String?>(null) }
    // The app (key id) the rename dialog is open for (#99); closes on a rotation like the menu it came from (#233).
    var renaming by remember(resetKey) { mutableStateOf<String?>(null) }
    // The list's sections, also the groups' (#91): ■ on the rail while they sit above or below the letters.
    val sections = remember(home.sections) { home.sections.mapTo(LinkedHashSet()) { it.key } }
    val groupsOnRail = remember(home.sections) { GroupsOnRail.of(home.sections.map { it.key }) }
    // Built once for the letters, the touches and TalkBack, so they always agree on what is where.
    val railEntries =
        remember(sections, railOnlyLettersWithApps, groupsOnRail) {
            Rail.entries(sections, railOnlyLettersWithApps, groupsOnRail)
        }
    // The groups open in the list of all apps (#91): while PixelBuddy runs, not reset by Home, never stored.
    var openGroups by rememberSaveable(stateSaver = OpenGroupsSaver) { mutableStateOf(emptySet<String>()) }
    val groupsPopUp = home.groupOpening == GroupOpening.PopUp
    val unfolded = if (groupsPopUp) emptySet() else openGroups
    val rows = remember(home.sections, unfolded) { listRows(home.sections, unfolded) }
    // Those open among the favorites, by their row; Home closes them, so the favorites are as they were.
    var openFavorites by rememberSaveable(resetKey, stateSaver = OpenGroupsSaver) { mutableStateOf(emptySet<String>()) }
    val favoriteRows =
        remember(home.favoriteItems, openFavorites, groupsPopUp) {
            favoriteRows(home.favoriteItems, if (groupsPopUp) emptySet() else openFavorites)
        }
    // The group open over home instead, by id, and whether all groups are, under it; Home closes both.
    var poppedUp by rememberSaveable(resetKey) { mutableStateOf<String?>(null) }
    var allPoppedUp by rememberSaveable(resetKey) { mutableStateOf(false) }
    // Opened by a gesture (#382), a group is always over home, wherever a tap on it opens it.
    var gesturePopUp by rememberSaveable(resetKey) { mutableStateOf(false) }
    val popUp = home.groups.firstOrNull { (groupsPopUp || gesturePopUp) && it.id == poppedUp && it.apps.isNotEmpty() }
    val allGroups = remember(home.groups) { HomeFavorite.AllGroups.of(home.groups) }
    val allPopUp = allGroups?.takeIf { (groupsPopUp || gesturePopUp) && allPoppedUp }
    val poppingUp = popUp != null || allPopUp != null
    val closePopUps = {
        poppedUp = null
        allPoppedUp = false
        gesturePopUp = false
    }
    // Gone with its last app or the setting: it doesn't come back with them. Not before the apps are loaded, after the
    // process was recreated.
    LaunchedEffect(popUp == null, allPopUp == null, home.apps.isEmpty()) {
        if (home.apps.isNotEmpty()) {
            if (popUp == null) poppedUp = null
            if (allPopUp == null) allPoppedUp = false
        }
    }
    // Where each section starts in the list of all apps: its label, then its apps and groups.
    val sectionStarts = remember(rows) { sectionStarts(rows) }
    // The letter picked on the rail; it stays marked while its section is on screen.
    var railLetter by rememberSaveable(resetKey) { mutableStateOf(Rail.FAVORITES) }
    // Otherwise the rail marks the section at the top of the list as it scrolls. Home makes a new list state and
    // letter (#149): read those, not the first ones. Read only by the rail (#254).
    val visibleSection =
        remember(sectionStarts, allApps, resetKey) {
            derivedStateOf {
                Rail.visibleSection(sectionStarts, railLetter, { allApps.firstVisibleItemIndex }) { start ->
                    allApps.layoutInfo.visibleItemsInfo.any { it.index == start }
                }
            }
        }
    // Back goes to the favorites, and there ends reordering (#233). Reordering survives a visit to the list (a rail
    // letter tapped while reordering shows it), so Back there first returns to the favorites, still reordering.
    BackHandler(enabled = view != HomeView.Favorites || reordering) {
        if (view != HomeView.Favorites) view = HomeView.Favorites else reordering = false
    }
    // A paused app opened anyway ends the search (#95) and closes the group it was in. Only a new value does: the first
    // one, also after a rotation, leaves them as they are.
    var searchClosed by remember { mutableIntStateOf(closeSearch) }
    LaunchedEffect(closeSearch) {
        if (closeSearch != searchClosed) {
            searchClosed = closeSearch
            closePopUps()
            if (view == HomeView.Search) view = HomeView.Favorites
        }
    }
    val showSection: (String) -> Unit = { key ->
        railLetter = key
        if (key == Rail.FAVORITES) {
            view = HomeView.Favorites
        } else {
            view = HomeView.AllApps
            sectionStarts[key]?.let { index -> scope.launch { allApps.scrollToItem(index) } }
        }
    }
    // A group found by the search (#91): open in the list of all apps, at its header, under its section on the rail.
    val unfoldGroup: (HomeGroup) -> Unit = { group ->
        val open = openGroups + group.id
        openGroups = open
        home.sections
            .firstOrNull { section -> section.items.any { (it as? ListItem.Group)?.group?.id == group.id } }
            ?.let { railLetter = it.key }
        view = HomeView.AllApps
        val header = listRows(home.sections, open).indexOfFirst { it is ListRow.Group && it.group.id == group.id }
        if (header >= 0) scope.launch { allApps.scrollToItem(header) }
    }
    val openApp: (AppKey?) -> Unit = { key ->
        // Hidden apps too: the gesture was set up for that app on purpose.
        val app = key?.let { wanted -> (home.apps + home.hidden).firstOrNull { it.app.key == wanted }?.app }
        if (app == null) onMissingApp(key) else onAppClick(app, null)
    }
    val openGroup: (String?) -> Unit = { id ->
        if (id == null && allGroups != null) {
            allPoppedUp = true
            gesturePopUp = true
        } else if (id != null && home.groups.any { it.id == id && it.apps.isNotEmpty() }) {
            poppedUp = id
            gesturePopUp = true
        } else {
            onMissingGroup()
        }
    }
    val perform: (Gesture) -> Unit = { gesture ->
        when (val action = gestures.action(gesture)) {
            GestureAction.Nothing -> Unit

            GestureAction.Search -> view = HomeView.Search

            GestureAction.AllApps -> sectionStarts.keys.firstOrNull()?.let(showSection)

            GestureAction.Notifications -> if (!onOpenNotifications()) view = HomeView.Search

            GestureAction.QuickSettings -> if (!onOpenQuickSettings()) view = HomeView.Search

            GestureAction.Settings -> openSettings()

            GestureAction.Lock -> onLock()

            GestureAction.PowerMenu -> onPowerMenu()

            GestureAction.Screenshot -> onScreenshot()

            GestureAction.Cartridges -> onCartridges()

            GestureAction.Focus,
            GestureAction.NextCartridge,
            GestureAction.Recents,
            GestureAction.Flashlight,
            GestureAction.PlayPause,
            GestureAction.NextTrack,
            GestureAction.Volume,
            GestureAction.Internet,
            GestureAction.Camera,
            GestureAction.Alarms,
            GestureAction.Timers,
            GestureAction.Assistant,
            -> onAction(action)

            // One of the world's surprises at once (#332); nothing without a world or with Android's animations off.
            GestureAction.Surprise -> backdropState.surprise()

            GestureAction.Group -> openGroup(gestures.group(gesture))

            GestureAction.App -> openApp(gestures.app(gesture))
        }
    }
    val pullsSearch = view == HomeView.Favorites && gestures.swipeUp == GestureAction.Search
    // The rail, under another finger, opens the list of all apps in the middle of a pull: the favorites' list is gone
    // then and never says how the pull ended, and home would stay half faded under the search.
    LaunchedEffect(view == HomeView.AllApps) {
        if (view == HomeView.AllApps && pull.value != 0f) {
            pullClick.rearm()
            scope.springBack(pull)
        }
    }
    val swipes by rememberUpdatedState(
        VerticalSwipes(
            // Only on the favorites: in the search and the list of all apps, swipes move the list.
            onUp = { speed ->
                if (view == HomeView.Favorites) {
                    if (pullsSearch) {
                        releaseSpeed.floatValue = speed
                        // A quick flick opens it before the pull got that far (#87): the click comes now.
                        click()
                    }
                    perform(Gesture.SwipeUp)
                }
                pullClick.rearm()
            },
            onDown = {
                pullClick.rearm()
                if (view == HomeView.Favorites) perform(Gesture.SwipeDown)
            },
            // In the same frame as the finger, not one behind (#87).
            onPull = { px ->
                if (pullsSearch) {
                    scope.launch(start = CoroutineStart.UNDISPATCHED) { pull.snapTo(px.coerceAtLeast(0f)) }
                    if (px >= threshold) click()
                }
            },
            onRelease = {
                pullClick.rearm()
                scope.springBack(pull)
            },
        ),
    )
    val longPress by rememberUpdatedState { perform(Gesture.LongPress) }
    val doubleTap by rememberUpdatedState { perform(Gesture.DoubleTap) }
    val hasDoubleTap = gestures.doubleTap != GestureAction.Nothing
    val tripleTap by rememberUpdatedState { perform(Gesture.TripleTap) }
    val hasTripleTap = gestures.tripleTap != GestureAction.Nothing
    // Sideways swipes (#96) only once one has an action: until then sideways drags on home stay as they were. Only on
    // the favorites, like up and down; not while reordering them. Whether they act is read as a swipe starts: the
    // detector stays on home while the view changes, as taking it off ends every touch on home, also a drag along the
    // rail that has just opened the list of all apps.
    val sideways = gestures.swipeLeft != GestureAction.Nothing || gestures.swipeRight != GestureAction.Nothing
    val swipesAside by rememberUpdatedState(view == HomeView.Favorites && !reordering)
    val sideSwipe by rememberUpdatedState<(SideSwipe) -> Unit> { swipe ->
        when (swipe) {
            SideSwipe.Left -> perform(Gesture.SwipeLeft)
            SideSwipe.Right -> perform(Gesture.SwipeRight)
            SideSwipe.None -> Unit
        }
    }
    // The strips by the left and right screen edge where gesture navigation's Back starts, px.
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val backStrips by rememberUpdatedState(
        systemGestures.getLeft(density, layoutDirection).toFloat() to
            systemGestures.getRight(density, layoutDirection).toFloat(),
    )

    val hiddenKeys = remember(home.hidden) { home.hidden.mapTo(HashSet()) { it.app.key } }
    // The group of each app (#91), for its menu.
    val groupOf = remember(home.groups) { home.groups.flatMap { g -> g.apps.map { it.key to g } }.toMap() }
    // Which shortcuts pinned to home are favorites (#265): their app's menu offers the others.
    val favoriteShortcuts =
        remember(home.favoriteItems) {
            home.favoriteItems.mapNotNullTo(HashSet()) { (it as? HomeFavorite.Shortcut)?.shortcut?.key }
        }
    val isFavorite: (AppShortcut) -> Boolean = { it.key in favoriteShortcuts }
    val reorder = {
        closePopUps()
        view = HomeView.Favorites
        reordering = true
    }
    val entry: SearchEntry = { rowId, app, highlight, top ->
        val lastRow = rowId.startsWith(LAST_ROW)
        val isPaused = app.key in paused
        // A search result says which group the app is in (#91): that is where it is in the list.
        val groupNote = if (rowId.startsWith(RESULT_ROW)) groupOf[app.key]?.name else null
        AppEntry(
            app = app,
            home = home,
            layout = layout,
            hidden = app.key in hiddenKeys,
            note = if (lastRow) stringResource(R.string.home_last_app) else groupNote,
            noteIsName = !lastRow && groupNote != null,
            // A favorite that was started last has no row of its own: its icon gets the outline instead (#93).
            outline =
                lastAppOutline?.takeIf {
                    lastRow || (rowId.startsWith(FAVORITE_ROW) && app.key == lastApp?.key)
                },
            roundOutline = lastAppOutlineShape == LastAppOutlineShape.Rounded,
            showLabel =
                favoriteLabels || !(rowId.startsWith(FAVORITE_ROW) || rowId.startsWith(FAVORITE_GROUP_ROW)),
            menuOpen = rowId == menuRow,
            icon = icon,
            onAppClick = { app, from ->
                onAppClick(app, from)
                // A search is done once an app starts, and so is the group open over it or over the list; a paused one
                // doesn't (#95), so what was typed stays.
                if (!isPaused) closePopUps()
                if (view == HomeView.Search && !isPaused) view = HomeView.Favorites
            },
            onAppAction = { action ->
                when (action) {
                    is AppAction.ReorderFavorites -> {
                        reorder()
                    }

                    is AppAction.Rename -> {
                        renaming = action.app.key.id
                    }

                    // Like an app, a shortcut ends the search; also when a pause shows before it (#98), not while a
                    // focus keeps its app shut (#95).
                    is AppAction.OpenShortcut -> {
                        onAppAction(action)
                        if (!isPaused) closePopUps()
                        if (view == HomeView.Search && !isPaused) view = HomeView.Favorites
                    }

                    else -> {
                        onAppAction(action)
                    }
                }
            },
            onMenu = { menuRow = it?.let { rowId } },
            highlight = highlight,
            top = top,
            shortcuts = shortcuts,
            shortcutIcon = shortcutIcon,
            // A paused app's dot and newest notification would only call it back, or open it past the focus (#95).
            notifications = if (isPaused) emptyList() else notifications.of(app),
            pause = app.key in launchPauses,
            onNotification = onNotification,
            // Android keeps a work app's use apart: it has no limit (#97).
            limit = limits[app.key]?.takeIf { app.isMainProfile },
            paused = isPaused,
            groups = home.groups,
            group = groupOf[app.key],
            isFavorite = isFavorite,
        )
    }
    // A shortcut among the favorites (#265): opens like one from its app's menu, through its app's gate.
    val shortcutEntry: @Composable (String, AppShortcut) -> Unit = { rowId, shortcut ->
        val app = shortcut.app
        val index = home.favoriteItems.indexOfFirst { it.id == shortcut.key }
        FavoriteShortcutRow(
            shortcut = shortcut,
            layout = layout,
            icon = { favoriteShortcutIcon(shortcut) },
            showLabel = favoriteLabels,
            paused = app.key in paused,
            onClick = { onAppAction(AppAction.OpenShortcut(shortcut)) },
            onLongClick = { menuRow = rowId },
        )
        if (rowId == menuRow && index >= 0) {
            FavoriteShortcutMenu(
                shortcut = shortcut,
                favorite = FavoritePosition(index, home.favoriteItems.size),
                onAction = { action ->
                    if (action is AppAction.ReorderFavorites) reorder() else onAppAction(action)
                },
                onDismiss = { menuRow = null },
            )
        }
    }
    // What a closed group's dot counts: its apps' notifications, not those of apps a focus pauses (#95).
    val notificationsIn: (List<LauncherApp>) -> Int = { apps ->
        if (notifications.isEmpty()) {
            0
        } else {
            // Each one once: a notification is a package's, and two of its activities can be in one group.
            val shown = apps.filterNot { it.key in paused }
            notifications.count { n -> shown.any { it.component.packageName == n.packageName && it.user == n.user } }
        }
    }
    val editLabel = stringResource(R.string.home_group_edit)
    val groupMenuLabel = stringResource(R.string.home_group_options)
    // A group's header: a long press edits it, or opens its menu as a favorite, with the row id of that.
    val groupHeader: @Composable (HomeGroup, Boolean, String?, Boolean, () -> Unit) -> Unit =
        { group, open, favoriteRow, showLabel, toggle ->
            val count = group.apps.size
            GroupRow(
                name = group.name,
                count = count,
                summary = pluralStringResource(R.plurals.home_group_description, count, group.name, count),
                open = open,
                icon = { groupIcon(group) },
                onToggle = { if (groupsPopUp || poppingUp) poppedUp = group.id else toggle() },
                longClickLabel = if (favoriteRow == null) editLabel else groupMenuLabel,
                onLongClick = { if (favoriteRow == null) onEditGroup(group) else menuRow = favoriteRow },
                layout = layout,
                showLabel = showLabel,
                // Open, the apps show their own.
                notifications = if (open) 0 else notificationsIn(group.apps),
            )
        }
    // In the list of all apps and in the search's list of every app (#91).
    val groupRow: @Composable (ListRow.Group) -> Unit = { row ->
        val id = row.group.id
        groupHeader(row.group, row.open, null, true) { openGroups = if (row.open) openGroups - id else openGroups + id }
    }
    // The menu of a group among the favorites, or of the one with all groups, while it is open.
    val favoriteGroupMenu: @Composable (String, HomeFavorite, String, () -> Unit) -> Unit =
        { rowId, favorite, edit, onEdit ->
            val index = home.favoriteItems.indexOfFirst { it.id == favorite.id }
            if (rowId == menuRow && index >= 0) {
                FavoriteGroupMenu(
                    title = favorite.shownLabel(),
                    favorite = FavoritePosition(index, home.favoriteItems.size),
                    editLabel = edit,
                    onMove = { offset -> onMoveFavorite(favorite.ref, offset) },
                    onReorder = reorder,
                    onRemove = { onRemoveFavorite(favorite.ref) },
                    onEdit = onEdit,
                    onDismiss = { menuRow = null },
                )
            }
        }
    // One row of the favorites. What an open group holds sits in from it, without names where the favorites have none.
    val favoriteRow: @Composable (FavoriteRow) -> Unit = { row ->
        val toggle = {
            openFavorites =
                if (row.key in openFavorites) openFavorites - row.key else openFavorites + row.key
        }
        // Always a box of its own, also without an indent: a menu opens at it, as at an app's row.
        Box(Modifier.padding(start = GroupIndent * row.depth)) {
            when (row) {
                is FavoriteRow.App -> {
                    entry(row.key, row.app, emptyList(), false)
                }

                is FavoriteRow.Shortcut -> {
                    shortcutEntry(row.key, row.favorite.shortcut)
                }

                is FavoriteRow.Group -> {
                    val favorite = row.favorite
                    groupHeader(row.group, row.open, row.key.takeIf { favorite != null }, favoriteLabels, toggle)
                    if (favorite != null) {
                        favoriteGroupMenu(row.key, favorite, editLabel) { onEditGroup(row.group) }
                    }
                }

                is FavoriteRow.AllGroups -> {
                    val groups = row.favorite.groups
                    val name = row.favorite.shownLabel()
                    GroupRow(
                        name = name,
                        count = groups.size,
                        summary =
                            pluralStringResource(
                                R.plurals.home_groups_description,
                                groups.size,
                                name,
                                groups.size,
                            ),
                        open = row.open,
                        icon = allGroupsIcon,
                        onToggle = { if (groupsPopUp) allPoppedUp = true else toggle() },
                        longClickLabel = groupMenuLabel,
                        onLongClick = { menuRow = row.key },
                        layout = layout,
                        showLabel = favoriteLabels,
                        notifications = if (row.open) 0 else notificationsIn(groups.flatMap { it.apps }),
                    )
                    favoriteGroupMenu(row.key, row.favorite, stringResource(R.string.home_groups_edit), onEditGroups)
                }
            }
        }
    }
    // Groups found by their name (#91), above the shortcuts, contacts and settings: closest to the apps. Only those
    // home shows, i.e. with apps. Enter opens the best one while no app matches.
    val resources = LocalResources.current
    val groupHits: (String) -> List<SearchHit> = { query ->
        AppSearch.search(home.groups.filter { it.apps.isNotEmpty() }, query) { it.name }.map { result ->
            val group = result.item
            SearchHit(
                key = "group/" + group.id,
                kind = HitKind.Group,
                label = group.name,
                detail = resources.getQuantityString(R.plurals.home_group_apps, group.apps.size, group.apps.size),
                highlight = result.match.ranges,
                icon = { groupIcon(group) },
                open = { if (groupsPopUp) poppedUp = group.id else unfoldGroup(group) },
            )
        }
    }
    // A tap on empty sky: "Your day" on the favorites, if chosen (#101), not while they are reordered or a menu, a
    // dialog or the pause lies over home; otherwise back to the favorites, as always.
    val skyTap by rememberUpdatedState {
        val day = onSkyTap
        val free = view == HomeView.Favorites && !reordering && !covered && menuRow == null && renaming == null
        if (day != null && free) day() else view = HomeView.Favorites
    }

    // The floating button (#382) on the favorites. Where it is depends on the row below them, known once that is laid
    // out: until then it isn't there, so it never jumps.
    val button = gestures.button
    var barSize by remember { mutableStateOf(IntSize.Zero) }
    val searchLabelWidth = searchLabelWidth(button.enabled && gestures.showsSearchButton)
    val atEnd = button.side == ButtonSide.End
    val buttonSpot =
        if (!button.enabled || barSize.width == 0 || view == HomeView.AllApps || reordering) {
            null
        } else {
            with(density) {
                ButtonSpot.of(
                    row = barSize.width,
                    bar = barSize.height,
                    label = searchLabelWidth,
                    petAtEnd = pet?.let { petPlace.fromEnd },
                    size = ButtonSize.roundToPx(),
                    atEnd = atEnd,
                    // The row reaches a little under the letters' touch area, the button doesn't.
                    side = (button.sideDp.dp + if (atEnd) RailOverlap else 0.dp).roundToPx(),
                    bottom =
                        button.bottomDp
                            .coerceIn(0, HomeButton.MAX_BOTTOM_DP)
                            .dp
                            .roundToPx(),
                    gap = PetLane.GAP.roundToPx(),
                    rowHeight = ButtonRowRoom.roundToPx(),
                )
            }
        }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(PixelBuddyColors.Navy)
                .pointerInput(hasDoubleTap, hasTripleTap, movingSkyState) {
                    // The moving sky's saucer is the one thing in the sky a tap can catch (#81).
                    val tap: (Offset) -> Unit = { if (!movingSkyState.tap(it)) skyTap() }
                    if (hasTripleTap) {
                        detectTaps(
                            onTap = tap,
                            onDoubleTap = if (hasDoubleTap) ({ doubleTap() }) else null,
                            onTripleTap = { tripleTap() },
                            onLongPress = { longPress() },
                        )
                    } else {
                        detectTapGestures(
                            onTap = tap,
                            onDoubleTap = if (hasDoubleTap) ({ doubleTap() }) else null,
                            onLongPress = { longPress() },
                        )
                    }
                }.verticalSwipes { swipes }
                .then(
                    if (sideways) {
                        Modifier.sidewaysSwipes(
                            { swipesAside },
                            { backStrips },
                        ) { sideSwipe(it) }
                    } else {
                        Modifier
                    },
                ).semantics {
                    paneTitle = title
                    onLongClick(label = openSettingsLabel) {
                        openSettings()
                        true
                    }
                    val actions =
                        buildList {
                            if (gestures.usesLock) {
                                add(
                                    CustomAccessibilityAction(lockLabel) {
                                        onLock()
                                        true
                                    },
                                )
                            }
                            // Without "▲ Search" a swipe opens the search, which is hard with TalkBack (#90).
                            if (!gestures.showsSearchButton) {
                                add(
                                    CustomAccessibilityAction(searchLabel) {
                                        view = HomeView.Search
                                        true
                                    },
                                )
                            }
                            // Empty sky can't be found with TalkBack (#101).
                            if (onSkyTap != null) {
                                add(
                                    CustomAccessibilityAction(dayLabel) {
                                        onSkyTap()
                                        true
                                    },
                                )
                            }
                        }
                    if (actions.isNotEmpty()) customActions = actions
                },
    ) {
        HomeBackground(Modifier.fillMaxSize())
        // Still while something covers the sky: the search (also while a pull shows it), the list of all apps, a
        // menu, the rename dialog, an open group (#91), the pause before an app opens.
        val skyPaused =
            view != HomeView.Favorites || pulling || menuRow != null || renaming != null || covered || poppingUp
        PixelBuddyTheme.style.movingSky?.let { theme ->
            // Changes every few minutes at most, so the sky's input stays the same in between.
            val scene = remember(theme, skyHabit) { if (skyHabit != null) theme.copy(habit = skyHabit) else theme }
            MovingSky(
                scene = scene,
                modifier = Modifier.fillMaxSize(),
                paused = skyPaused,
                topInset = barsTop,
                // The moon stays in the strip above the header, where there is no text.
                moonBand = layout.headerTop,
                state = movingSkyState,
            )
        }
        // The world over the sky (#303), in front of the moving sky; not over a picture or the phone's wallpaper.
        val skyStyle = PixelBuddyTheme.style
        skyStyle.backdrop?.takeIf { skyStyle.background == null }?.let { backdrop ->
            Backdrop(backdrop, Modifier.fillMaxSize(), paused = skyPaused, state = backdropState)
        }
        // The whole background further back as chosen (#346), under the names, the clock and the pet.
        BackgroundVeil(Modifier.fillMaxSize())
        // The search's backdrop rises behind home, its edge lit; home fades out while the search fades in, mirrored,
        // both following the pull and then the rise. Read while drawing only, so a pull doesn't recompose home.
        Box(Modifier.fillMaxSize().searchWall(rise, cover, lead, SearchScrim, look.accent))
        // Under home: a pull already shows it, inactive, so all that's left on release is the focus (#86, #87).
        if (searching || pulling) {
            SearchPanel(
                apps = home.apps,
                // Kept out while the switch is off (#274); a gesture still opens a hidden app, see above.
                hidden = if (gestures.searchHidden) home.hidden else emptyList(),
                mostUsed = mostUsed,
                moreResults = { query -> groupHits(query) + moreResults(query) },
                // A group opens in the list of all apps or over the search instead (#91). A shortcut of an app a focus
                // pauses asks or says so first: the search stays, as for app rows (#95).
                onHitOpened = { hit ->
                    if (hit.kind != HitKind.Group && hit.app !in paused) view = HomeView.Favorites
                },
                onLaunch = { app ->
                    // Enter in the search: no icon was tapped.
                    onAppClick(app, null)
                    if (app.key !in paused) view = HomeView.Favorites
                },
                entry = entry,
                browse = { appList(rows, { rowId, app -> entry(rowId, app, emptyList(), false) }, groupRow) },
                layout = layout,
                modifier =
                    Modifier
                        .safeDrawingPadding()
                        .graphicsLayer {
                            // The panel rises with the finger and fades in as home lifts and fades out, mirrored
                            // (#112).
                            val covered = cover()
                            alpha = SearchTransition.searchAlpha(covered)
                            // With animations turned off it only fades in.
                            if (rise.moves) {
                                translationY =
                                    SearchTransition.panelOffset(covered, threshold * SearchTransition.PULL_SPAN)
                            }
                        }
                        // Only shown by a pull: not there for TalkBack until it opens, nor under an open group (#91).
                        .then(if (searching && !poppingUp) Modifier else Modifier.clearAndSetSemantics {}),
                onWebSearch =
                    onWebSearch?.let { search ->
                        { query ->
                            val stays = webSearchPaused()
                            search(query)
                            if (!stays) view = HomeView.Favorites
                        }
                    },
                searchIn = searchIn,
                onSearchIn = { target, query ->
                    onSearchIn(target, query)
                    // Its app paused by a focus asks or says so first: the search stays, as for app rows (#231).
                    val targetPaused =
                        (home.apps + home.hidden).any {
                            it.app.isMainProfile && it.app.key.packageName == target.packageName && it.app.key in paused
                        }
                    if (!targetPaused) view = HomeView.Favorites
                },
                active = searching,
            )
        }
        renaming
            ?.let { id -> (home.apps + home.hidden).firstOrNull { it.app.key.id == id }?.app }
            ?.let { app ->
                RenameDialog(
                    app = app,
                    onSave = { label ->
                        renaming = null
                        onAppAction(AppAction.SetLabel(app, label))
                    },
                    onDismiss = { renaming = null },
                )
            }
        if (homeShown) {
            Column(
                Modifier
                    .fillMaxSize()
                    // Home has no text field: it ignores the keyboard, so it doesn't squeeze and stretch while the
                    // search's keyboard slides in and out (#85).
                    .windowInsetsPadding(homeInsets)
                    .coversSearch { searchingNow }
                    .graphicsLayer {
                        // Not at all short of the threshold; from there a little, like a rubber band, then more as the
                        // search rises (#352); in steps of the pixel grid in the pixel look, shrinking in the clean one.
                        val covered = cover()
                        translationY =
                            -SearchTransition.homeLift(
                                rise,
                                lead(),
                                covered,
                                HomeNudge.toPx(),
                                HomeLift.toPx(),
                                PixelGrid.toPx(),
                            )
                        val scale = SearchTransition.homeScale(rise, covered)
                        scaleX = scale
                        scaleY = scale
                        alpha = SearchTransition.homeAlpha(covered)
                    }
                    // Fading out under the search, or under an open group (#91): only those are there for TalkBack.
                    .then(if (searching || poppingUp) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                // Full width, so the header can sit left, centred or right.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = layout.sideMargin,
                            end = layout.sideMargin,
                            top = layout.headerTop,
                            bottom = layout.headerBottom,
                        ).endAt(HeaderEnd),
                ) { header() }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    // Up to the letters; the rows' own end padding keeps them off the letters.
                    Column(Modifier.fillMaxSize().padding(end = railInset + Rail.WIDTH - RailOverlap)) {
                        if (view == HomeView.AllApps) {
                            AllApps(
                                rows = rows,
                                state = allApps,
                                sideMargin = layout.sideMargin,
                                entry = { rowId, app -> entry(rowId, app, emptyList(), false) },
                                group = groupRow,
                                modifier = Modifier.weight(1f),
                            )
                        } else if (reordering) {
                            ReorderFavorites(
                                favorites = home.favoriteItems,
                                icon = { favorite ->
                                    val profile = favorite.app?.profile
                                    val accent = PixelBuddyTheme.style.accent
                                    Box(if (profile == null) Modifier else Modifier.profileMark(profile, accent)) {
                                        when (favorite) {
                                            is HomeFavorite.App -> icon(favorite.app)
                                            is HomeFavorite.Shortcut -> favoriteShortcutIcon(favorite.shortcut)
                                            is HomeFavorite.Group -> groupIcon(favorite.group)
                                            is HomeFavorite.AllGroups -> allGroupsIcon()
                                        }
                                    }
                                },
                                layout = layout,
                                onMove = { favorite, offset ->
                                    when (favorite) {
                                        is HomeFavorite.App -> {
                                            onAppAction(AppAction.MoveFavorite(favorite.app, offset))
                                        }

                                        is HomeFavorite.Shortcut -> {
                                            onAppAction(AppAction.MoveFavoriteShortcut(favorite.shortcut, offset))
                                        }

                                        is HomeFavorite.Group, is HomeFavorite.AllGroups -> {
                                            onMoveFavorite(favorite.ref, offset)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Favorites(
                                home = home,
                                sideMargin = layout.sideMargin,
                                lastApp = lastApp?.takeIf { last -> home.favorites.none { it.key == last.key } },
                                lastAppOnTop = lastAppOnTop,
                                swipes = { swipes },
                                entry = { rowId, app -> entry(rowId, app, emptyList(), false) },
                                rows = favoriteRows,
                                row = favoriteRow,
                                modifier = Modifier.weight(1f),
                                widget = widget,
                                widgetBelow = widgetBelow,
                                favoritesPaused = favoritesPaused,
                                clear = with(density) { (buttonSpot?.clear ?: 0).toDp() },
                            )
                        }
                        if (home.apps.isNotEmpty()) {
                            HomeBottomBar(
                                view = view,
                                reordering = reordering,
                                showsSearchButton = gestures.showsSearchButton,
                                armed = armed,
                                lift = {
                                    val held = if (searching) heldLift.floatValue else 0f
                                    SearchTransition.pastThreshold(pull.value, threshold) + held
                                },
                                onReorderDone = { reordering = false },
                                onBack = { view = HomeView.Favorites },
                                onSearch = { view = HomeView.Search },
                                sideMargin = layout.sideMargin,
                                pet = pet,
                                // Still while something covers home, like the sky (#166).
                                petPaused = pulling || menuRow != null || renaming != null || covered || poppingUp,
                                petPlace = petPlace,
                                button = buttonSpot,
                                modifier = Modifier.onSizeChanged { barSize = it },
                            )
                        }
                    }
                    RailHost(
                        entries = railEntries,
                        view = view,
                        visibleSection = visibleSection,
                        onSelect = showSection,
                        options = rail,
                        edgeTouch = railInset,
                        backStrip = gestureEdge,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                    if (buttonSpot != null) {
                        val tapApp =
                            gestures.app(Gesture.ButtonTap)?.takeIf { button.icon == null }?.let { key ->
                                (home.apps + home.hidden).firstOrNull { it.app.key == key }?.app
                            }
                        val tapGroup =
                            gestures.group(Gesture.ButtonTap)?.takeIf { button.icon == null }?.let { id ->
                                home.groups.firstOrNull { it.id == id }
                            }
                        val action: @Composable (Gesture) -> ButtonAction? = { gesture ->
                            gestures.actionLabel(gesture, home)?.let { label ->
                                ButtonAction(label) { perform(gesture) }
                            }
                        }
                        FloatingButton(
                            spot = buttonSpot,
                            name = stringResource(R.string.home_button),
                            pixels = tapGroup?.icon?.pixels ?: button.shownIcon.pixels,
                            tap = action(Gesture.ButtonTap),
                            swipeUp = action(Gesture.ButtonSwipeUp),
                            longPress = action(Gesture.ButtonLongPress),
                            appIcon = tapApp?.let { app -> ({ buttonIcon(app) }) },
                            modifier = Modifier.padding(end = railInset + Rail.WIDTH - RailOverlap),
                        )
                    }
                }
            }
        }
        if (popUp != null) {
            GroupPopUp(
                title = popUp.name,
                onDismiss = closePopUps,
                onBack = { poppedUp = null },
            ) {
                items(popUp.apps, key = { it.key.id }) { app ->
                    entry(ListRow.GroupApp(popUp, app).key, app, emptyList(), false)
                }
            }
        } else if (allPopUp != null) {
            GroupPopUp(title = allPopUp.shownLabel(), onDismiss = closePopUps) {
                items(allPopUp.groups, key = { it.id }) { group -> groupHeader(group, false, null, true) {} }
            }
        }
    }
}

/**
 * The click as a pull gets far enough to open the search: [click] says whether this is the first time in the pull,
 * [rearm] starts the next pull once the finger lifts. Not state: nothing on screen depends on it.
 */
private class PullClick {
    private var clicked = false

    fun click(): Boolean {
        if (clicked) return false
        clicked = true
        return true
    }

    fun rearm() {
        clicked = false
    }
}

/**
 * A single key press: a short, crisp click, not a buzz. Like every haptic it follows the phone's touch feedback
 * setting, and needs no permission.
 */
private val KeyPress = HapticFeedbackType.VirtualKey

/** How home's lead comes in at the threshold (#352): an ease-out, quick at the click, then settling. */
private val LeadEasing = LinearOutSlowInEasing

/** Animates [pull] back to rest when a swipe ends without acting. */
private fun CoroutineScope.springBack(pull: Animatable<Float, *>) {
    launch { pull.animateTo(0f) }
}

/**
 * Home lies over the search while both show: every touch lands on home, none on the half-faded search below (#86).
 * While the search opens ([searching], read at each touch event), home takes the touches and ignores them.
 *
 * Like every gesture detector on home (#295): it is not added, removed or re-keyed by state a gesture itself changes;
 * it stays attached and reads the condition as it goes. Taking a pointer-input modifier off home ends every touch on
 * home.
 */
private fun Modifier.coversSearch(searching: () -> Boolean): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (searching()) event.changes.forEach { it.consume() }
            }
        }
    }

/** Every app with a label per section, and the groups (#91) among them. It scrolls freely: no swipes. */
@Composable
private fun AllApps(
    rows: List<ListRow>,
    state: LazyListState,
    sideMargin: Dp,
    entry: @Composable (rowId: String, app: LauncherApp) -> Unit,
    group: @Composable (ListRow.Group) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = state,
        contentPadding = PaddingValues(start = sideMargin, end = 8.dp, top = ListTop, bottom = 8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        appList(rows, entry, group)
    }
}

/** The favorites (and the widget); dragging past either end is a swipe. */
@Composable
private fun Favorites(
    home: HomeApps,
    sideMargin: Dp,
    swipes: () -> VerticalSwipes,
    entry: @Composable (rowId: String, app: LauncherApp) -> Unit,
    rows: List<FavoriteRow>,
    row: @Composable (FavoriteRow) -> Unit,
    modifier: Modifier = Modifier,
    widget: (@Composable () -> Unit)? = null,
    widgetBelow: Boolean = false,
    lastApp: LauncherApp? = null,
    lastAppOnTop: Boolean = true,
    favoritesPaused: Boolean = false,
    /** Kept free below the last one (#382), so it scrolls out from under the floating button. */
    clear: Dp = 0.dp,
) {
    val overscroll = rememberOverscrollSwipes(swipes)
    LazyColumn(
        contentPadding = PaddingValues(start = sideMargin, end = 8.dp, top = ListTop, bottom = 8.dp + clear),
        modifier = modifier.fillMaxWidth().nestedScroll(overscroll),
    ) {
        if (widget != null && !widgetBelow) item(key = "widget") { widget() }
        if (lastApp != null && lastAppOnTop) item(key = LAST_ROW) { entry(LAST_ROW + lastApp.key.id, lastApp) }
        // Apps, shortcuts pinned to home (#265) and groups (#91), in the user's order.
        items(rows, key = { it.key }) { row(it) }
        if (lastApp != null && !lastAppOnTop) item(key = LAST_ROW) { entry(LAST_ROW + lastApp.key.id, lastApp) }
        // No apps yet means they are still loading; the hint would only flash.
        if (home.favoriteItems.isEmpty() && home.apps.isNotEmpty()) {
            item(key = "favorites-hint") {
                BasicText(
                    stringResource(
                        if (favoritesPaused) R.string.home_focus_favorites_paused else R.string.home_favorites_hint,
                    ),
                    style = PixelText.small,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        if (widget != null && widgetBelow) item(key = "widget") { widget() }
    }
}

/**
 * What vertical swipes on home do: [onUp] and [onDown] on release past the swipe distance, or after a quick flick
 * ([SearchTransition.swipeEnd]). [onUp] gets the finger's upward speed (px/s, at least 0). [onPull] follows an upward
 * drag (pixels, finger up is positive) and [onRelease] ends one that didn't act.
 */
internal class VerticalSwipes(
    val onUp: (speed: Float) -> Unit,
    val onDown: () -> Unit,
    val onPull: (Float) -> Unit = {},
    val onRelease: () -> Unit = {},
)

/**
 * Swipes on parts of home that don't scroll (header, empty space). Only drags that start away from the screen
 * edges reach an app, so system gesture navigation keeps working. A quick flick acts like a long swipe, as on the
 * favorites (#87). Always on home: what a swipe does, and in which view, is read from [swipes] as it goes.
 *
 * A gesture detector is not added, removed or re-keyed by state the gesture itself changes (#295); it stays attached
 * and reads the condition when a gesture starts. Taking a pointer-input modifier off home ends every touch on home.
 */
private fun Modifier.verticalSwipes(swipes: () -> VerticalSwipes): Modifier =
    pointerInput(Unit) {
        var total = 0f
        val threshold = SwipeDistance.toPx()
        val tracker = VelocityTracker()
        val minVelocity = SwipeVelocity.toPx()
        // The tracker gets the down and the up too, as on the favorites: a finger that rests before it lifts has no
        // speed left. Without the up, it kept the speed of its last moves and a short flick held still acted (#87).
        detectDragGestures(
            orientationLock = Orientation.Vertical,
            onDragStart = { down, _, _ ->
                total = 0f
                tracker.resetTracking()
                tracker.addPointerInputChange(down)
            },
            onDragEnd = { up ->
                tracker.addPointerInputChange(up)
                val velocity = tracker.calculateVelocity().y
                when (SearchTransition.swipeEnd(total, velocity, threshold, minVelocity)) {
                    SwipeEnd.Up -> swipes().onUp((-velocity).coerceAtLeast(0f))
                    SwipeEnd.Down -> swipes().onDown()
                    SwipeEnd.None -> swipes().onRelease()
                }
            },
            onDragCancel = { swipes().onRelease() },
        ) { change, dragAmount ->
            change.consume()
            tracker.addPointerInputChange(change)
            total += dragAmount.y
            swipes().onPull(-total)
        }
    }

/**
 * Sideways swipes on home (#96): [onSwipe] on release past the swipe distance or after a quick flick, as up and down.
 * Only a swipe that starts while [enabled] acts. A swipe that starts in a strip by the left or right screen edge
 * ([backStrips], px) is the system's Back and does nothing here. The rail and the music controls take their own
 * sideways drags first, so a swipe on them never gets here: the controls keep their swipe aside (#103).
 *
 * A gesture detector is not added, removed or re-keyed by state the gesture itself changes (#295); it stays attached
 * and reads the condition when a gesture starts. Taking a pointer-input modifier off home ends every touch on home:
 * this one came off as a drag along the rail opened the list of all apps, and ended that drag.
 */
private fun Modifier.sidewaysSwipes(
    enabled: () -> Boolean,
    backStrips: () -> Pair<Float, Float>,
    onSwipe: (SideSwipe) -> Unit,
): Modifier =
    pointerInput(Unit) {
        var total = 0f
        var fromEdge = false
        var acts = false
        val threshold = SwipeDistance.toPx()
        val tracker = VelocityTracker()
        val minVelocity = SwipeVelocity.toPx()
        detectDragGestures(
            orientationLock = Orientation.Horizontal,
            onDragStart = { down, _, _ ->
                total = 0f
                acts = enabled()
                val (left, right) = backStrips()
                fromEdge = SideSwipes.fromEdge(down.position.x, size.width.toFloat(), left, right)
                tracker.resetTracking()
                tracker.addPointerInputChange(down)
            },
            onDragEnd = { up ->
                tracker.addPointerInputChange(up)
                if (acts && !fromEdge) {
                    onSwipe(SideSwipes.end(total, tracker.calculateVelocity().x, threshold, minVelocity))
                }
            },
        ) { change, dragAmount ->
            if (!acts) return@detectDragGestures
            change.consume()
            tracker.addPointerInputChange(change)
            total += dragAmount.x
        }
    }

/**
 * Dragging past the end of the list (up) or its top (down) is a swipe: it follows the finger and acts on release,
 * as does a fling there. Only a gesture that starts at the end counts: one that scrolled the list never opens
 * anything, so scrolling down a long list of favorites doesn't open the search on the way (#69).
 */
@Composable
private fun rememberOverscrollSwipes(swipes: () -> VerticalSwipes): NestedScrollConnection {
    val current by rememberUpdatedState(swipes)
    val threshold = with(LocalDensity.current) { SwipeDistance.toPx() }
    val minVelocity = with(LocalDensity.current) { SwipeVelocity.toPx() }
    return remember(threshold, minVelocity) {
        object : NestedScrollConnection {
            // How far the finger went past the end of the list in this gesture, net (finger up = negative y). A
            // held finger trembles in both directions; resetting on every turn made the pull snap back.
            private var pulled = 0f

            // Whether this gesture scrolled the list: then it is a scroll, not a swipe.
            private var scrolled = false

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (consumed.y != 0f && !scrolled) {
                    scrolled = true
                    if (pulled != 0f) current().onRelease()
                    pulled = 0f
                }
                if (scrolled || available.y == 0f) return Offset.Zero
                pulled += available.y
                current().onPull(-pulled)
                return Offset.Zero
            }

            // Called when the finger lifts, before any fling.
            override suspend fun onPreFling(available: Velocity): Velocity {
                val end =
                    if (scrolled) {
                        SwipeEnd.None
                    } else {
                        SearchTransition.swipeEnd(pulled, available.y, threshold, minVelocity)
                    }
                when (end) {
                    SwipeEnd.Up -> current().onUp((-available.y).coerceAtLeast(0f))
                    SwipeEnd.Down -> current().onDown()
                    SwipeEnd.None -> if (!scrolled) current().onRelease()
                }
                pulled = 0f
                scrolled = false
                // A swipe that acted takes the fling: the list doesn't also fling and bounce while home fades (#87).
                return if (end == SwipeEnd.None) Velocity.Zero else available
            }
        }
    }
}

/**
 * A section's letter as a small dark pixel tab: in the accent colour on the sky alone it vanished where the sky
 * has the same colour (orange letters on the orange bottom).
 */
@Composable
internal fun SectionLabel(section: String) {
    Box(Modifier.padding(top = 16.dp, bottom = 4.dp)) {
        BasicText(
            section,
            style = PixelText.body.copy(color = PixelBuddyTheme.style.accent),
            modifier =
                Modifier
                    .background(SectionPlate, PixelShapes.small)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .semantics { heading() },
        )
    }
}

private val SwipeDistance = 64.dp

/** How far the lists reach into the letters' touch area: their rows' own end padding keeps them off the letters. */
private val RailOverlap = 4.dp

/** With about an app's row of room below the floating button (#382), the last favorite shows there. */
private val ButtonRowRoom = 64.dp

/**
 * A swipe let go quicker than this per second acts like a long one: on home (#87) and on the media row (#103). In dp,
 * so it is the same on every screen; it was 1500 px/s, about 570 dp/s on the S24 and 750 dp/s on a 2x screen (#112).
 */
internal val SwipeVelocity = 500.dp

/** Home lifts by this much as the search rises over it (#86). */
private val HomeLift = 24.dp

/** Home gives this much at most once a pull reaches the threshold, like a rubber band (#352). */
private val HomeNudge = 16.dp

/** The pixel look's grid, a third of the wall's blocks: home lifts in steps of it (#352). */
private val PixelGrid = 4.dp

/** The search's backdrop, which the wall rises in (#86, #352). */
private val SearchScrim = PixelBuddyColors.Navy.copy(alpha = 0.82f)

/**
 * An app row with its menu while [menuOpen]; [onMenu] gets the app to open the menu, null to close it. Both in a box of
 * their own: the menu opens at what it is composed in, which would be the whole list otherwise.
 */
@Composable
private fun AppEntry(
    app: LauncherApp,
    home: HomeApps,
    layout: HomeLayout,
    menuOpen: Boolean,
    icon: @Composable (LauncherApp) -> Unit,
    onAppClick: (LauncherApp, LaunchFrom?) -> Unit,
    onAppAction: (AppAction) -> Unit,
    onMenu: (LauncherApp?) -> Unit,
    highlight: List<IntRange> = emptyList(),
    top: Boolean = false,
    shortcuts: suspend (LauncherApp) -> AppShortcuts = { AppShortcuts.None },
    shortcutIcon: @Composable (AppShortcut) -> Unit = {},
    notifications: List<AppNotification> = emptyList(),
    onNotification: (NotificationAction) -> Unit = {},
    showLabel: Boolean = true,
    hidden: Boolean = false,
    note: String? = null,
    noteIsName: Boolean = false,
    outline: Color? = null,
    roundOutline: Boolean = true,
    pause: Boolean = false,
    limit: LimitState? = null,
    paused: Boolean = false,
    groups: List<HomeGroup> = emptyList(),
    group: HomeGroup? = null,
    isFavorite: (AppShortcut) -> Boolean = { false },
) {
    Box {
        AppRow(
            app = app,
            layout = layout,
            showLabel = showLabel,
            hidden = hidden,
            note = note,
            noteIsName = noteIsName,
            outline = outline,
            roundOutline = roundOutline,
            limit = limit,
            icon = { icon(app) },
            onClick = { from -> onAppClick(app, from) },
            onLongClick = { onMenu(app) },
            highlight = highlight,
            top = top,
            notifications = notifications.size,
            paused = paused,
        )
        if (menuOpen) {
            val appShortcuts by produceState<AppShortcuts?>(null, app) { value = shortcuts(app) }
            AppMenu(
                app = app,
                favorite = home.favoritePosition(app),
                onAction = onAppAction,
                onDismiss = { onMenu(null) },
                shortcuts = appShortcuts,
                shortcutIcon = shortcutIcon,
                hidden = hidden,
                pause = pause,
                notifications = notifications,
                onNotification = onNotification,
                groups = groups,
                group = group,
                isFavorite = isFavorite,
            )
        }
    }
}

/** Where [app] stands among the favorites, shortcuts (#265) counted too; null for none. */
private fun HomeApps.favoritePosition(app: LauncherApp): FavoritePosition? {
    val index = favoriteItems.indexOfFirst { it is HomeFavorite.App && it.app.key == app.key }
    return if (index < 0) null else FavoritePosition(index, favoriteItems.size)
}

/**
 * A shortcut pinned to home among the favorites (#265): its icon and name like an app's row, the name left out with
 * the favorites' names off. TalkBack says whose shortcut it is. Greyed while a focus pauses its app (#95), or its work
 * profile is off (#268).
 */
@Composable
private fun FavoriteShortcutRow(
    shortcut: AppShortcut,
    layout: HomeLayout,
    icon: @Composable () -> Unit,
    showLabel: Boolean,
    paused: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val app = shortcut.app
    val greyed = paused || app.state != AppState.Normal
    // Why it is grey, like an app's row (#270): seen, it is only grey.
    val stateLabel = app.state.label()
    val description = stringResource(R.string.home_shortcut_description, shortcut.label, app.label)
    val pausedLabel = stringResource(R.string.home_focus_paused)
    val optionsLabel = stringResource(R.string.home_app_options)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(layout.iconGap),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = optionsLabel,
                    onLongClick = onLongClick,
                    onClick = onClick,
                ).semantics(mergeDescendants = true) {
                    contentDescription =
                        listOfNotNull(description, pausedLabel.takeIf { paused }, stateLabel).joinToString(", ")
                }.padding(vertical = layout.rowGap / 2),
    ) {
        Box(
            Modifier
                .then(if (greyed) Modifier.pausedLook() else Modifier)
                .profileMark(app.profile, PixelBuddyTheme.style.accent),
        ) { icon() }
        if (showLabel) {
            BasicText(
                shortcut.label,
                style =
                    PixelText.body.copy(
                        color = if (greyed) PixelBuddyTheme.style.textMuted else PixelBuddyTheme.style.text,
                    ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/** The word for an app that isn't usable right now (#270); null for one that is. */
@Composable
private fun AppState.label(): String? =
    when (this) {
        AppState.Normal -> null
        AppState.Archived -> stringResource(R.string.home_app_archived)
        AppState.Suspended -> stringResource(R.string.home_app_suspended)
        AppState.ProfilePaused -> stringResource(R.string.home_app_profile_paused)
    }

@Composable
private fun AppRow(
    app: LauncherApp,
    layout: HomeLayout,
    icon: @Composable () -> Unit,
    onClick: (LaunchFrom?) -> Unit,
    onLongClick: () -> Unit,
    highlight: List<IntRange> = emptyList(),
    top: Boolean = false,
    /** How many notifications the app has: a dot on its icon if any (#92). */
    notifications: Int = 0,
    /** Without the name only the icon shows; TalkBack still reads the name. */
    showLabel: Boolean = true,
    /** A hidden app found by the search: marked as such. */
    hidden: Boolean = false,
    /** A small mark after the name, e.g. "Last used". */
    note: String? = null,
    /** The [note] is a name too, a group's (#91): when both don't fit, each gets half, like a search hit's (#114). */
    noteIsName: Boolean = false,
    /** A frame around the icon in this colour, also for the [note] (#93); null for none. */
    outline: Color? = null,
    /** The frame's corners are rounded like the icon's plate (#112), else square. */
    roundOutline: Boolean = true,
    /** How far the app is into its daily limit (#97): the icon's colour drains with it, grey once it is up. */
    limit: LimitState? = null,
    /** Paused by a focus (#95): grey, marked and read as such; its menu still opens. */
    paused: Boolean = false,
) {
    // Where the icon is, so the app can open out of it.
    var iconBounds by remember { mutableStateOf<IntRect?>(null) }
    val profileLabel =
        when (app.profile) {
            Profile.Main -> null
            Profile.Work -> stringResource(R.string.home_work_app)
            Profile.Clone -> stringResource(R.string.home_clone_app)
            Profile.Other -> stringResource(R.string.home_other_profile_app)
        }
    val hiddenLabel = stringResource(R.string.home_hidden_app)
    val pausedLabel = stringResource(R.string.home_focus_paused)
    val optionsLabel = stringResource(R.string.home_app_options)
    // Not usable right now (#270): greyed like a paused one, with its own word, which TalkBack reads too.
    val stateLabel = app.state.label()
    val newLabel = stringResource(R.string.home_app_new).takeIf { app.newUntil?.let { Instant.now() < it } == true }
    val greyed = paused || stateLabel != null
    val profileName =
        when (app.profile) {
            Profile.Main -> app.label
            Profile.Work -> stringResource(R.string.home_work_app_description, app.label)
            Profile.Clone -> stringResource(R.string.home_clone_app_description, app.label)
            Profile.Other -> stringResource(R.string.home_other_profile_app_description, app.label)
        }
    val name = if (paused) stringResource(R.string.home_focus_paused_app, profileName) else profileName
    // The dot is only drawn; TalkBack says it with the name, e.g. "Firefox, 2 notifications".
    val withDots =
        if (notifications > 0) {
            pluralStringResource(R.plurals.home_app_notifications, notifications, name, notifications)
        } else {
            name
        }
    // The description replaces the row's text for TalkBack, so it says the badges too (#154): "Hidden", "Last used"
    // or the group of a search result.
    val description =
        listOfNotNull(withDots, stateLabel, newLabel, hiddenLabel.takeIf { hidden }, note).joinToString(", ")
    // So is the fading icon: TalkBack says how much time is left, e.g. "8 min of 30 min left today" (#97).
    val limitText = limit?.let { limitDescription(it) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(layout.iconGap),
        modifier =
            Modifier
                .fillMaxWidth()
                // A touch target at least, whatever the icon size and the gap (#110); the icon and the gap set the
                // height (56 dp with 48 dp icons).
                .heightIn(min = 48.dp)
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = optionsLabel,
                    onLongClick = onLongClick,
                    onClick = { onClick(iconBounds?.let(::LaunchFrom)) },
                ).semantics(mergeDescendants = true) {
                    contentDescription = description
                    if (limitText != null) stateDescription = limitText
                }
                // The top search result is what Enter opens.
                .then(
                    if (top) {
                        Modifier.background(
                            PixelBuddyTheme.style.accent.copy(alpha = 0.16f),
                            PixelShapes.small,
                        )
                    } else {
                        Modifier
                    },
                ).padding(vertical = layout.rowGap / 2),
    ) {
        Box(
            Modifier
                .onGloballyPositioned { iconBounds = it.boundsInWindow().roundToIntRect() }
                .then(if (outline != null) Modifier.pixelOutline(outline, roundOutline) else Modifier)
                // Inside the outline: that still marks the last app (#93).
                .then(if (greyed) Modifier.pausedLook() else Modifier)
                // A work or clone app's mark (#268), also without its name; it doesn't fade with a limit.
                .profileMark(app.profile, PixelBuddyTheme.style.accent),
        ) {
            // Only the icon fades as its time goes (#97); the outline and the dot keep their colours. A paused one is
            // grey already (#95): once is enough.
            Box(if (limit != null && !greyed && IconFade.fades(limit)) Modifier.fadedBy(limit) else Modifier) { icon() }
            // On the icon's top-right corner (#92), inside the last app's outline if it has one (#93): that frame
            // is 2 dp further out, so the dot sits in its corner. A rounded one curves away there: the dot sits on
            // the curve instead, 2 dp further out (#112). Still within the row's padding.
            val dotOut = if (outline != null && roundOutline) 4.dp else 2.dp
            if (notifications > 0) NotificationDot(Modifier.align(Alignment.TopEnd).offset(x = dotOut, y = -dotOut))
        }
        val badge = SpanStyle(color = PixelBuddyTheme.style.accent, fontSize = PixelText.small.fontSize)
        val matched = SpanStyle(color = PixelBuddyTheme.style.accent)
        if (showLabel) {
            NameWithBadges(
                name =
                    buildAnnotatedString {
                        append(app.label)
                        if (greyed) addStyle(SpanStyle(color = PixelBuddyTheme.style.textMuted), 0, length)
                        highlight.forEach { addStyle(matched, it.first, it.last + 1) }
                    },
                badges =
                    buildAnnotatedString {
                        profileLabel?.let { withStyle(badge) { append("  $it") } }
                        if (hidden) {
                            withStyle(badge) { append("  $hiddenLabel") }
                        }
                        if (paused) {
                            withStyle(badge) { append("  $pausedLabel") }
                        }
                        stateLabel?.let { withStyle(badge) { append("  $it") } }
                        newLabel?.let { withStyle(badge) { append("  $it") } }
                        note?.let { withStyle(badge.copy(color = outline ?: badge.color)) { append("  $it") } }
                    },
                modifier = Modifier.weight(1f, fill = false),
                badgesShare = if (noteIsName) NAME_BADGES_SHARE else BADGES_SHARE,
            )
        }
    }
}

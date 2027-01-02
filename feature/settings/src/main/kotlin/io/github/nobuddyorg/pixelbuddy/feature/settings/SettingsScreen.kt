package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSuggestion
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarInfo
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReport
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Coffee
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeShop
import io.github.nobuddyorg.pixelbuddy.core.data.icons.RenderTimings
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.NotificationAccess
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePart
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ShareItem
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetHeights
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetProvider
import io.github.nobuddyorg.pixelbuddy.core.data.world.FindKind
import io.github.nobuddyorg.pixelbuddy.core.data.world.WeekDay
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/** A crash report opened for reading. */
data class OpenCrashReport(
    val id: String,
    val text: String,
)

/**
 * The pages of the settings; [parent] is where Back goes. The main page lists them in sections ([SettingsMenu],
 * #105); the others open from a page.
 */
enum class SettingsPage {
    Main,
    Appearance,
    Wallpaper,

    /** The calm pixel world (#101): one switch, the moving sky (#81) and how the sky reacts to the day. */
    World,
    Clock,

    /** All app icons: the style of all and the apps with their own (#105). */
    Icons,

    /** The editor of the style of all icons. */
    IconStyle,
    AppIconEditor,

    /** Exact sizes, spacing and colours for home (#110). */
    Advanced,

    /** Where the pixel pet stands on home and how big it is (#94). */
    PetPlace,
    Apps,

    /** App groups (#91): every group and where they show; from there one group's editor, and from that its apps. */
    Groups,
    GroupEditor,
    GroupApps,
    Widget,
    WidgetPicker,
    Weather,
    WeatherPlace,
    WeatherTap,
    Calendar,
    Notifications,
    Gestures,

    /** What a gesture does, all there is to choose from, for the gesture in the settings' state (#96, #382). */
    GestureChoice,

    /** The round floating button on home (#382): its gestures, icon and place. */
    FloatingButton,

    /** What the search on home finds, and its ▲ Search button (#105: out of the gestures). */
    Search,
    LaunchPause,

    /** Focus mode (#95), and from it the apps it pauses and its schedules. */
    Focus,
    FocusApps,
    FocusSchedules,

    /** Daily time limits for single apps (#97). */
    TimeLimits,

    /** Cartridges (#102): every cartridge and the slot; from there one cartridge's editor, from that its NFC tag. */
    Cartridges,
    CartridgeEditor,

    /** Writing an NFC tag for the cartridge whose editor is open (#102). */
    CartridgeTag,

    /** What goes along when the cartridge whose editor is open is shared (#336), before the share sheet. */
    CartridgeShare,

    /** A cartridge file opened or picked to import (#336): what it brings, before it is added. */
    CartridgePreview,
    Backup,
    About,
    Licenses,
    CrashReports,
    Coffee,
    ;

    val parent: SettingsPage
        get() =
            when (this) {
                Main -> Main
                IconStyle, AppIconEditor -> Icons
                WidgetPicker -> Widget
                WeatherPlace, WeatherTap -> Weather
                GestureChoice, FloatingButton -> Gestures
                FocusApps, FocusSchedules -> Focus
                GroupEditor -> Groups
                GroupApps -> GroupEditor
                CartridgeEditor -> Cartridges
                CartridgeTag, CartridgeShare -> CartridgeEditor
                CartridgePreview -> Cartridges
                Licenses, CrashReports, Coffee -> About
                PetPlace -> World
                else -> Main
            }
}

/** Everything the settings show. [systemIs24Hour] is the phone's clock format, for "Like the phone". */
data class SettingsState(
    val appVersion: String,
    val settings: Settings = Settings(),
    val favorites: List<LauncherApp> = emptyList(),
    val hiddenApps: List<LauncherApp> = emptyList(),
    val weather: WeatherOptions = WeatherOptions(settings.weather),
    val reports: List<CrashReport> = emptyList(),
    val openReport: OpenCrashReport? = null,
    val wallpaper: WallpaperStatus = WallpaperStatus.Idle,
    /** The background picture of your own: whether one can be chosen, and why the last one couldn't be used. */
    val background: BackgroundUi = BackgroundUi(),
    val systemIs24Hour: Boolean = true,
    /** The font licence, read from the app's assets. */
    val fontLicense: String? = null,
    /** Whether "Run setup again" is offered. */
    val canRunSetup: Boolean = true,
    /**
     * Every app, for choosing one to give its own icon; with [hiddenApps] also the ones renamed (#99) and those to
     * pause before (#98).
     */
    val apps: List<LauncherApp> = emptyList(),
    /** The outcome of the last export or import, as a message. */
    val backupMessage: Int? = null,
    /** Whether the Google Drive app is installed, for "Export to Google Drive" (#80). */
    val hasGoogleDrive: Boolean = false,
    /** Whether the lock service is on (#16); null if locking isn't offered at all. */
    val lockServiceOn: Boolean? = null,
    /** How far the notification access is (#24, #100); null if the notification features aren't offered. */
    val notificationAccess: NotificationAccess? = null,
    /** Android 13+ may restrict the access of this build (an APK): explain how to allow it (#100, #97). */
    val restrictedSettings: Boolean = false,
    /** Whether the usage access for the time limits is allowed (#97); null if time limits aren't offered. */
    val usageAccess: Boolean? = null,
    /**
     * Today's time of each app by package, while the time limits page shows (#97); an app not used today is missing.
     * Null while not read.
     */
    val usageToday: Map<String, Duration>? = null,
    /** The phone's calendars to choose from (#27); null if the next event isn't offered. */
    val calendars: List<CalendarInfo>? = null,
    /** The user said no to the calendar permission. */
    val calendarDenied: Boolean = false,
    /**
     * Whether the calendar permission is there (#105). Android's settings can take it back, and an imported backup
     * can turn the next event on without it: then home shows no event, so the row and the page say so.
     */
    val calendarAccess: Boolean = true,
    /** The user said no to the contacts permission for the search (#235). */
    val contactsDenied: Boolean = false,
    /** Whether the contacts permission is there; the search finds no contacts without it (#235). */
    val contactsAccess: Boolean = true,
    /** The widget slot (#26); null if widgets aren't offered. */
    val widget: WidgetUi? = null,
    /** How long neon and pixel icons took to render on this phone (#29); null where none were rendered. */
    val neonTimings: RenderTimings.Summary? = null,
    val pixelTimings: RenderTimings.Summary? = null,
    /** "Buy me a coffee" (#77); null where it isn't offered. */
    val coffee: CoffeeUi? = null,
    /**
     * What was typed in the main page's search (#105), where the search starts: kept while a page it found is open,
     * so Back returns to what it found.
     */
    val query: String = "",
    /**
     * When the focus that is on ends (#95), as the settings say it; null while none is. Its settings stay as they are
     * until then; the apps and schedules pages take it as it was when they opened.
     */
    val focusUntil: String? = null,
    /**
     * Whether PixelBuddy is the home app; null where that isn't asked. While it isn't, the main page offers to make it
     * one first ([mainPageActions]).
     */
    val isDefaultHome: Boolean? = null,
    /** The group whose editor or apps are open (#91). */
    val openGroup: AppGroup? = null,
    /** A new group: its name takes the keyboard, selected, so typing replaces it (#91). */
    val focusGroupName: Boolean = false,
    /** The cartridge whose editor is open (#102). */
    val openCartridge: Cartridge? = null,
    /** A new cartridge: its name takes the keyboard, selected, so typing replaces it (#102). */
    val focusCartridgeName: Boolean = false,
    /** What the last cartridge export or import said (#335), for the page it was done on; null for nothing. */
    val cartridgeFileMessage: CartridgeFileMessage? = null,
    /** What goes along when the open cartridge is shared (#336); null while it isn't being shared. */
    val cartridgeShare: CartridgeShareUi? = null,
    /** The cartridge file shown before it is added (#336); null while none is, or while it is read. */
    val cartridgePreview: CartridgePreviewUi? = null,
    /** NFC for the cartridges' tags (#102); null on a phone without NFC, where tags aren't offered. */
    val cartridgeNfc: CartridgeNfcUi? = null,
    /** A cartridge's Wi-Fi in its editor (#102); null if Wi-Fi isn't offered. */
    val cartridgeWifi: CartridgeWifiUi? = null,
    /** A cartridge's place in its editor (#102); null if places aren't offered. */
    val cartridgePlace: CartridgePlaceUi? = null,
    /** Groups to suggest from the apps' categories (#91), most apps first; only added with a tap. */
    val groupSuggestions: List<GroupSuggestion> = emptyList(),
    /** The week in skies (#199), the oldest day first; null while it is off, not offered or not read yet. */
    val week: List<WeekDay>? = null,
    /** The pet's shelf (#200), in the order found; null while its finds are off or not read yet. */
    val shelf: List<FindKind>? = null,
    /** Today, for the world of the day (#329), the next from midnight; null for the phone's date. */
    val today: LocalDate? = null,
    /** The world shown full size over the sky (#337), from its card; null while none is. */
    val worldPreview: Backdrop? = null,
)

/** How a coffee is bought (#77): a page in the browser (GitHub build) or Google Play (Play build). */
sealed interface CoffeeUi {
    data class Link(
        /** The page's address without the scheme. */
        val label: String,
    ) : CoffeeUi

    data class Shop(
        val shop: CoffeeShop,
    ) : CoffeeUi
}

/** The widget slot as the settings show it (#26). */
data class WidgetUi(
    /** The widget's name; null if there is none or its app is gone. */
    val label: String? = null,
    val heights: WidgetHeights? = null,
    /** Widgets to choose from, read when the picker opens. */
    val providers: List<WidgetProvider> = emptyList(),
    /** Why the last widget couldn't be added, if it couldn't. */
    val message: Int? = null,
    /** The placed widget has a setup that can run again (#269). */
    val canSetUpAgain: Boolean = false,
)

/** Something the user did in the settings. */
sealed interface SettingsAction {
    data class Navigate(
        val page: SettingsPage,
    ) : SettingsAction

    /** Changes the stored settings; applies on home at once. */
    class Update(
        val change: (Settings) -> Settings,
    ) : SettingsAction

    data class SetWallpaper(
        val target: WallpaperTarget,
    ) : SettingsAction

    /** Opens the photo picker for a background picture of your own. */
    data object PickBackground : SettingsAction

    /** Shows [backdrop]'s world full size over the sky (#337), from its card; null closes it again. */
    data class PreviewWorld(
        val backdrop: Backdrop?,
    ) : SettingsAction

    data class Weather(
        val action: WeatherAction,
    ) : SettingsAction

    /** The settings search's text changed (#105), to keep it while a page it found is open. */
    data class Search(
        val query: String,
    ) : SettingsAction

    data object OpenSource : SettingsAction

    /** The privacy policy, PRIVACY.md, in the browser (#105; #75: Google Play wants it linked in the app). */
    data object OpenPrivacy : SettingsAction

    /** Who is behind PixelBuddy: nobuddy.org's legal notice, in the browser. */
    data object OpenLegalNotice : SettingsAction

    /** "Buy me a coffee": the browser page, or the coffee page with Google Play's coffees (#77). */
    data object OpenCoffee : SettingsAction

    data class BuyCoffee(
        val coffee: Coffee,
    ) : SettingsAction

    /** Starts the first-start setup again, on home. */
    data object RunSetup : SettingsAction

    /** Asks Android to make PixelBuddy the home app, with its dialog or its settings. */
    data object MakeHomeApp : SettingsAction

    /** Opens Android's choice of the home app while PixelBuddy is it, to go back to another one (#276). */
    data object UseAnotherHomeApp : SettingsAction

    /** Asks first, then sets every exact value back to automatic (#110). */
    data object ResetAdvanced : SettingsAction

    /** Makes a new cartridge from how home is now, puts it in and opens its editor, for its name (#102). */
    data object NewCartridge : SettingsAction

    /** Like [NewCartridge], with every part: the complete state as it is now (#102). */
    data object SaveCompleteState : SettingsAction

    /** Opens the editor of the cartridge [id] (#102). */
    data class OpenCartridge(
        val id: String,
    ) : SettingsAction

    /** Puts the cartridge [id] in; the one in before is saved and ejected first (#102). */
    data class InsertCartridge(
        val id: String,
    ) : SettingsAction

    /** Ejects the cartridge in the slot: the usual setup comes back (#102). */
    data object EjectCartridge : SettingsAction

    /** The cartridge [id] changes [parts] from now on (#102). */
    data class SetCartridgeParts(
        val id: String,
        val parts: Set<CartridgePart>,
    ) : SettingsAction

    /** Asks first, then deletes the cartridge [id], ejected first if it is in (#102). */
    data class DeleteCartridge(
        val id: String,
    ) : SettingsAction

    /** Saves the cartridge [id] as a file of its own, through the file picker (#335). */
    data class ExportCartridge(
        val id: String,
    ) : SettingsAction

    /** Saves all cartridges in one file, through the file picker (#335). */
    data object ExportAllCartridges : SettingsAction

    /** Opens a file with the file picker, to add its cartridges next to the ones there are after a preview (#335). */
    data object ImportCartridges : SettingsAction

    /** The list of what goes along before the cartridge [id] is shared (#336). */
    data class ShareCartridge(
        val id: String,
    ) : SettingsAction

    /** Ticks [item] for the cartridge to share, or not (#336). */
    data class SetShareItem(
        val item: ShareItem,
        val on: Boolean,
    ) : SettingsAction

    /** Hands the cartridge with what is ticked to the share sheet (#336). */
    data object SendCartridge : SettingsAction

    /** Adds the cartridges of the file in the preview (#336). */
    data object AddPreviewedCartridges : SettingsAction

    /** Closes the preview of a cartridge file, adding nothing (#336). */
    data object CancelCartridgePreview : SettingsAction

    /** Android's NFC settings, to turn NFC on for the cartridges' tags (#102). */
    data object OpenNfcSettings : SettingsAction

    /** Android 16+: Android's page that lets PixelBuddy react to NFC tags again (#102). */
    data object AllowNfcTags : SettingsAction

    /**
     * Adds the Wi-Fi the phone is on to the cartridge [id] (#102). Without precise location, a dialog says why it is
     * needed first, then Android asks (#75).
     */
    data class AddCartridgeWifi(
        val id: String,
    ) : SettingsAction

    /** Asks for precise location for a cartridge's Wi-Fi (#102), after saying why, like [AddCartridgeWifi]. */
    data object AllowCartridgeWifi : SettingsAction

    /** Android's location settings, to turn location on for a cartridge's Wi-Fi or place (#102). */
    data object OpenLocationSettings : SettingsAction

    /**
     * Saves where the phone is as the place of the cartridge [id] (#102). Without precise location, it is asked like
     * for [AddCartridgeWifi].
     */
    data class SetCartridgePlace(
        val id: String,
    ) : SettingsAction

    /** Starts a focus of [minutes] now (#95). */
    data class StartFocus(
        val minutes: Int,
    ) : SettingsAction

    /** Makes a new group (#91) and opens its editor, for its name. */
    data object NewGroup : SettingsAction

    /** Opens the editor of the group [id] (#91). */
    data class OpenGroup(
        val id: String,
    ) : SettingsAction

    /** The name typed for the group [id] (#91): stored once typing pauses, and when its editor is left. */
    data class GroupName(
        val id: String,
        val name: String,
    ) : SettingsAction

    /** Asks first, then deletes the group [id] (#91); its apps stay installed. */
    data class DeleteGroup(
        val id: String,
    ) : SettingsAction

    data object ExportSettings : SettingsAction

    data object ImportSettings : SettingsAction

    /** Export and import through the file picker, opened where the last file in Google Drive is (#80). */
    data object ExportToDrive : SettingsAction

    data object ImportFromDrive : SettingsAction

    /** Asks first ([Disclosure], #75), then opens the system screen to turn the lock service on (#16). */
    data object TurnOnLockService : SettingsAction

    /** Opens the page with everything [gesture] can do (#96, #382). */
    data class ChooseGesture(
        val gesture: Gesture,
    ) : SettingsAction

    /**
     * Opens the system screen to grant the notification access (#24); while it isn't granted, only after asking
     * ([Disclosure], #75).
     */
    data object AllowNotificationAccess : SettingsAction

    /** Android's App info of PixelBuddy, for "Allow restricted settings" (#100) or precise location (#102). */
    data object OpenAppInfo : SettingsAction

    /**
     * Turns the notification dots on or off (#24, #92). Switched on without the notification access, a dialog
     * explains it and, if the user agrees, opens Android's page for it (#100, #75).
     */
    data class SetNotificationDots(
        val on: Boolean,
    ) : SettingsAction

    /**
     * Turns the media controls on or off (#25); switched on, a track swiped aside on home shows again (#103), and
     * without the notification access a dialog explains it like for [SetNotificationDots] (#100).
     */
    data class SetMediaControls(
        val on: Boolean,
    ) : SettingsAction

    /**
     * Turns the time limits on or off (#97). Switched on without the usage access, a dialog explains it and, if the
     * user agrees, opens Android's page for it, like the notification access (#100, #75).
     */
    data class SetTimeLimits(
        val on: Boolean,
    ) : SettingsAction

    /**
     * Opens Android's usage access for PixelBuddy (#97), to allow it (after asking, [Disclosure], #75) or take it
     * back.
     */
    data object OpenUsageAccess : SettingsAction

    /**
     * Turns the sky's reaction to the day on or off (#101). Switched on without the usage access, a dialog explains
     * what the pixel world reads and, if the user agrees, opens Android's page for it, like the time limits (#97, #75).
     */
    data class SetWorldHabits(
        val on: Boolean,
    ) : SettingsAction

    /** Opens Android's usage access for the pixel world (#101): while it isn't allowed, only after asking (#75). */
    data object OpenWorldUsageAccess : SettingsAction

    /** Hands the week in skies (#199), as a [picture], to Android's share sheet: only from the user's tap. */
    class ShareWeek(
        val picture: ImageBitmap,
    ) : SettingsAction

    /** Turns the next calendar event on, asking for the calendar permission first (#27). */
    data object EnableCalendar : SettingsAction

    /** Turns contacts in the search on, asking for the contacts permission first (#69). */
    data object EnableContactSearch : SettingsAction

    /** Puts [provider]'s widget into the slot, through Android's bind and setup screens (#26). */
    data class AddWidget(
        val provider: WidgetProvider,
    ) : SettingsAction

    data object RemoveWidget : SettingsAction

    /** The placed widget's own setup, again (#269). */
    data object SetUpWidgetAgain : SettingsAction

    /** Opens the editor for one app's own icon. */
    data class EditAppIcon(
        val app: LauncherApp,
    ) : SettingsAction

    data class OpenReport(
        val id: String,
    ) : SettingsAction

    data object CloseReport : SettingsAction

    data class ShareReport(
        val report: OpenCrashReport,
    ) : SettingsAction

    data class DeleteReport(
        val id: String,
    ) : SettingsAction

    data object DeleteAllReports : SettingsAction
}

/**
 * Settings (#12): a main page with the pages in sections and a search (#105), each opening its page. Stateless:
 * [SettingsRoute] holds the state and carries out the [SettingsAction]s.
 */
@Composable
fun SettingsScreen(
    page: SettingsPage,
    state: SettingsState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
    zone: ZoneId = ZoneId.systemDefault(),
    pages: SaveableStateHolder = rememberSaveableStateHolder(),
) {
    val report = state.openReport
    // One handler for every page, so Back always goes to the page around this one. (On the main page, the search
    // has its own: Back empties it first.)
    BackHandler(enabled = report != null || page != SettingsPage.Main) {
        onAction(if (report != null) SettingsAction.CloseReport else SettingsAction.Navigate(page.parent))
    }
    // A world's full preview (#337) covers the whole screen, edge to edge; the page under it keeps its place.
    state.worldPreview?.takeIf { report == null }?.let { backdrop ->
        WorldPreview(backdrop, state.settings, onAction, modifier)
        return
    }
    SettingsFrame(modifier) {
        if (report != null) {
            CrashReportContent(report, onAction)
            return@SettingsFrame
        }
        // Each page keeps its own state, its scroll position above all, so Back finds the page as it was (#256). Only
        // the pages on the way back keep theirs: a page opened forwards starts at its top.
        val last = remember { arrayOf(page) }
        if (page != last[0]) {
            val back = last[0].isBelow(page)
            SettingsPage.entries.forEach { other ->
                if (!page.isBelow(other) && !(back && other == page)) pages.removeState(other.name)
            }
            last[0] = page
        }
        pages.SaveableStateProvider(page.name) {
            IndexedPage(
                state.appsOn(page) >= MIN_INDEXED_APPS,
                state.settings.appearance,
                rememberScrollState(),
            ) { index ->
                if (page != SettingsPage.Main) {
                    TextButton(
                        stringResource(R.string.action_back),
                        { onAction(SettingsAction.Navigate(page.parent)) },
                        color = TextColor,
                        pointer = "◄",
                    )
                }
                Title(stringResource(page.title))
                PageContent(page, state, index, onAction, zone)
            }
        }
    }
}

/** How many apps the list on [page] has (#385); 0 for a page without one, or that doesn't show it now. */
private fun SettingsState.appsOn(page: SettingsPage): Int =
    when (page) {
        SettingsPage.Icons -> apps.size
        SettingsPage.GroupApps, SettingsPage.LaunchPause -> apps.size + hiddenApps.size
        SettingsPage.FocusApps -> if (focusUntil == null) apps.size + hiddenApps.size else 0
        SettingsPage.TimeLimits -> if (settings.timeLimits.enabled) apps.count { it.isMainProfile } else 0
        else -> 0
    }

/** Whether [ancestor] is on this page's way back to the main page. */
private fun SettingsPage.isBelow(ancestor: SettingsPage): Boolean =
    generateSequence(this) { page -> page.parent.takeIf { it != page } }.drop(1).any { it == ancestor }

/** Between the settings and the screen's sides. */
internal val FramePadding = 24.dp

/** The frame of every settings page: background and system bar insets. */
@Composable
internal fun SettingsFrame(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(PixelBuddyColors.Navy)
                .safeDrawingPadding()
                .padding(horizontal = FramePadding, vertical = 16.dp),
    ) { content() }
}

@Composable
private fun PageContent(
    page: SettingsPage,
    state: SettingsState,
    index: AppIndex,
    onAction: (SettingsAction) -> Unit,
    zone: ZoneId,
) {
    val update: ((Settings) -> Settings) -> Unit = { onAction(SettingsAction.Update(it)) }
    val ownPackage = LocalContext.current.packageName
    when (page) {
        SettingsPage.Main -> {
            MainPage(state, onAction)
        }

        SettingsPage.Appearance -> {
            AppearancePage(state.settings.appearance, update)
        }

        SettingsPage.World -> {
            WorldPage(
                state.settings,
                state.usageAccess,
                state.restrictedSettings,
                update,
                onAction,
                state.week,
                state.shelf,
            )
        }

        SettingsPage.Clock -> {
            ClockPage(state.settings.appearance, state.systemIs24Hour, update, onAction)
        }

        SettingsPage.Icons -> {
            IconsPage(state.apps, index, state.settings, onAction)
        }

        SettingsPage.Advanced -> {
            AdvancedPage(state.settings.appearance, state.systemIs24Hour, update, onAction)
        }

        SettingsPage.PetPlace -> {
            PetPlacePage(state.settings.pet) { edit -> update { it.copy(pet = edit(it.pet)) } }
        }

        SettingsPage.Apps -> {
            AppsPage(
                state.favorites,
                state.hiddenApps,
                update,
                renamed = (state.apps + state.hiddenApps).filter { it.isRenamed },
            )
        }

        SettingsPage.Groups -> {
            GroupsPage(
                groups = state.settings.groups,
                apps = (state.apps + state.hiddenApps).distinctBy { it.key },
                update = update.groups(),
                onAction = onAction,
                suggestions = state.groupSuggestions,
                allFavorite = state.settings.isFavoriteGroup(null),
                onAllFavorite = { on -> update { it.withFavoriteGroup(null, on) } },
            )
        }

        SettingsPage.GroupEditor -> {
            state.openGroup?.let { group ->
                GroupEditorPage(
                    group = group,
                    groups = state.settings.groups,
                    focusName = state.focusGroupName,
                    apps = (state.apps + state.hiddenApps).distinctBy { it.key },
                    update = update.groups(),
                    onAction = onAction,
                    favorite = state.settings.isFavoriteGroup(group.id),
                    onFavorite = { on -> update { it.withFavoriteGroup(group.id, on) } },
                )
            }
        }

        SettingsPage.GroupApps -> {
            state.openGroup?.let { group ->
                GroupAppsPage(
                    group = group,
                    groups = state.settings.groups,
                    apps = (state.apps + state.hiddenApps).distinctBy { it.key },
                    index = index,
                    update = update.groups(),
                )
            }
        }

        SettingsPage.Widget -> {
            WidgetPage(state.settings.widget, state.widget ?: WidgetUi(), update, onAction)
        }

        SettingsPage.WidgetPicker -> {
            WidgetPickerPage(state.widget?.providers.orEmpty(), onAction)
        }

        SettingsPage.Calendar -> {
            CalendarPage(
                state.settings.calendar,
                state.calendars.orEmpty(),
                state.calendarDenied,
                state.calendarAccess,
                update,
                onAction,
            )
        }

        SettingsPage.Notifications -> {
            NotificationsPage(
                state.settings.notifications,
                state.notificationAccess,
                state.restrictedSettings,
                update,
                onAction,
                state.settings.appearance,
            )
        }

        SettingsPage.Gestures -> {
            val stored = state.settings.gestures
            val gestures = if (state.lockServiceOn != null) stored else stored.withoutLockService()
            GesturesPage(
                gestures,
                state.lockServiceOn,
                state.apps + state.hiddenApps,
                state.settings.groups,
                update,
                onAction,
            )
        }

        SettingsPage.FloatingButton -> {
            val stored = state.settings.gestures
            FloatingButtonPage(
                if (state.lockServiceOn != null) stored else stored.withoutLockService(),
                state.lockServiceOn,
                state.apps + state.hiddenApps,
                state.settings.groups,
                update,
                onAction,
            )
        }

        SettingsPage.Search -> {
            SearchPage(state.settings.gestures, state.contactsDenied, state.contactsAccess, update, onAction)
        }

        SettingsPage.LaunchPause -> {
            LaunchPausePage(
                state.settings.launchPause,
                (state.apps + state.hiddenApps).distinctBy { it.key },
                index,
                update,
            )
        }

        SettingsPage.Focus -> {
            FocusPage(
                state.settings.focus,
                state.focusUntil,
                state.settings.appearance.clockFormat
                    .is24Hour(state.systemIs24Hour),
                update.focus(),
                onAction,
            )
        }

        SettingsPage.FocusApps -> {
            FocusAppsPage(
                state.settings.focus,
                state.focusUntil,
                state.gatedApps(ownPackage),
                index,
                update.focus(),
            )
        }

        SettingsPage.FocusSchedules -> {
            FocusSchedulesPage(
                state.settings.focus,
                state.focusUntil,
                state.settings.appearance.clockFormat
                    .is24Hour(state.systemIs24Hour),
                update.focus(),
            )
        }

        SettingsPage.TimeLimits -> {
            TimeLimitsPage(
                limits = state.settings.timeLimits,
                apps = state.gatedApps(ownPackage),
                index = index,
                access = state.usageAccess,
                usageToday = state.usageToday,
                restrictedSettings = state.restrictedSettings,
                update = update,
                onAction = onAction,
                worldReads = state.settings.world.reacts,
            )
        }

        SettingsPage.Cartridges -> {
            CartridgesPage(state.settings.cartridges, update.cartridges(), onAction, state.cartridgeFileMessage)
        }

        SettingsPage.CartridgeEditor -> {
            state.openCartridge?.let { cartridge ->
                CartridgeEditorPage(
                    cartridge = cartridge,
                    cartridges = state.settings.cartridges,
                    focusName = state.focusCartridgeName,
                    focusUntil = state.focusUntil,
                    update = update.cartridges(),
                    onAction = onAction,
                    nfc = state.cartridgeNfc,
                    wifi = state.cartridgeWifi,
                    place = state.cartridgePlace,
                    fileMessage = state.cartridgeFileMessage,
                )
            }
        }

        SettingsPage.CartridgeTag -> {
            val cartridge = state.openCartridge
            val nfc = state.cartridgeNfc
            if (cartridge != null && nfc != null) CartridgeTagPage(cartridge, nfc, onAction)
        }

        SettingsPage.CartridgeShare -> {
            val cartridge = state.openCartridge
            val share = state.cartridgeShare
            if (cartridge != null && share != null) CartridgeSharePage(cartridge, state.settings, share, onAction)
        }

        SettingsPage.CartridgePreview -> {
            state.cartridgePreview?.let { CartridgePreviewPage(it, state.systemIs24Hour, onAction) }
        }

        SettingsPage.Wallpaper -> {
            WallpaperPage(
                appearance = state.settings.appearance,
                status = state.wallpaper,
                update = update,
                onAction = onAction,
                hasWeatherPlace = state.settings.weather.hasLocation,
                background = state.background,
                today = state.today,
            )
        }

        SettingsPage.Weather -> {
            WeatherSection(state.weather) { onAction(SettingsAction.Weather(it)) }
        }

        SettingsPage.Backup -> {
            BackupPage(state.backupMessage, state.hasGoogleDrive, onAction)
        }

        SettingsPage.About -> {
            AboutPage(state, onAction)
        }

        SettingsPage.Licenses -> {
            LicensesPage(state.fontLicense)
        }

        SettingsPage.CrashReports -> {
            CrashReportsPage(state.reports, zone, onAction)
        }

        SettingsPage.Coffee -> {
            (state.coffee as? CoffeeUi.Shop)?.let { CoffeePage(it.shop, onAction) }
        }

        // Shown by SettingsRoute, which holds their state.
        SettingsPage.IconStyle,
        SettingsPage.AppIconEditor,
        SettingsPage.WeatherPlace,
        SettingsPage.WeatherTap,
        SettingsPage.GestureChoice,
        -> {}
    }
}

/**
 * The apps focus mode (#95) and the time limits (#97) can be set for, hidden ones too: all but PixelBuddy's own row in
 * the app list. That row opens these settings, so neither should stand in its way, and its time would be the time on
 * home.
 */
private fun SettingsState.gatedApps(ownPackage: String): List<LauncherApp> =
    (apps + hiddenApps).distinctBy { it.key }.filterNot { it.key.packageName == ownPackage }

/** The page's title, also its row on the main page and in the search (#105). */
internal val SettingsPage.title: Int
    get() =
        when (this) {
            SettingsPage.Main -> R.string.settings_title
            SettingsPage.Appearance -> R.string.settings_appearance
            SettingsPage.Wallpaper -> R.string.settings_wallpaper
            SettingsPage.World -> R.string.settings_world
            SettingsPage.Clock -> R.string.settings_clock
            SettingsPage.Icons, SettingsPage.IconStyle, SettingsPage.AppIconEditor -> R.string.settings_icons
            SettingsPage.Advanced -> R.string.settings_advanced
            SettingsPage.PetPlace -> R.string.settings_pet_place
            SettingsPage.Apps -> R.string.settings_apps
            SettingsPage.Groups -> R.string.settings_groups
            SettingsPage.GroupEditor -> R.string.group_edit_title
            SettingsPage.GroupApps -> R.string.group_apps_title
            SettingsPage.Widget -> R.string.settings_widget
            SettingsPage.WidgetPicker -> R.string.widget_pick
            SettingsPage.Weather, SettingsPage.WeatherPlace, SettingsPage.WeatherTap -> R.string.weather_title
            SettingsPage.Calendar -> R.string.settings_calendar
            SettingsPage.Notifications -> R.string.settings_notifications
            SettingsPage.Gestures, SettingsPage.GestureChoice -> R.string.settings_gestures
            SettingsPage.FloatingButton -> R.string.settings_button
            SettingsPage.Search -> R.string.settings_home_search
            SettingsPage.LaunchPause -> R.string.settings_launch_pause
            SettingsPage.Focus -> R.string.settings_focus
            SettingsPage.FocusApps -> R.string.focus_apps_title
            SettingsPage.FocusSchedules -> R.string.focus_schedules
            SettingsPage.TimeLimits -> R.string.settings_time_limits
            SettingsPage.Cartridges -> R.string.settings_cartridges
            SettingsPage.CartridgeEditor -> R.string.cartridge_title
            SettingsPage.CartridgeTag -> R.string.cartridge_nfc_page
            SettingsPage.CartridgeShare -> R.string.cartridge_share_page
            SettingsPage.CartridgePreview -> R.string.cartridge_preview_page
            SettingsPage.Backup -> R.string.backup_title
            SettingsPage.About -> R.string.settings_about
            SettingsPage.Licenses -> R.string.licenses
            SettingsPage.CrashReports -> R.string.crash_reports_title
            SettingsPage.Coffee -> R.string.coffee_title
        }

@Composable
private fun CrashReportContent(
    report: OpenCrashReport,
    onAction: (SettingsAction) -> Unit,
) {
    Column {
        Title(stringResource(R.string.crash_report_title))
        Row {
            TextButton(
                stringResource(R.string.action_back),
                { onAction(SettingsAction.CloseReport) },
                color = TextColor,
                pointer = "◄",
            )
            TextButton(stringResource(R.string.crash_report_share), { onAction(SettingsAction.ShareReport(report)) })
            TextButton(
                stringResource(R.string.crash_report_delete),
                { onAction(SettingsAction.DeleteReport(report.id)) },
            )
        }
        BasicText(
            text = report.text,
            style = BodyStyle.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp),
            softWrap = false,
            modifier =
                Modifier
                    .padding(top = 8.dp)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState()),
        )
    }
}

package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppGroup
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSuggestions
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarInfo
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTags
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.NfcState
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlaceSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.TagWriteResult
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.WifiSource
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReport
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.donations.CoffeeShop
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusText
import io.github.nobuddyorg.pixelbuddy.core.data.home.HomeAppAccess
import io.github.nobuddyorg.pixelbuddy.core.data.home.nextRequests
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconRepository
import io.github.nobuddyorg.pixelbuddy.core.data.lock.ScreenLock
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaPlayback
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.NotificationAccess
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.connectAgain
import io.github.nobuddyorg.pixelbuddy.core.data.settings.AdvancedLook
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconChoice
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TemperatureUnit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.HomeWidgets
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetBinding
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.weather.isFahrenheit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import android.provider.Settings as AndroidSettings

/**
 * Settings with state. [settings] are changed through [onUpdate] and apply on home at once. [favoriteApps] and
 * [hiddenApps] are the apps behind those settings, [apps] every app (to open with a tap on the weather or a gesture,
 * #96). Crash reports are loaded from [store] off the main thread; places are found with [searchPlaces] (network,
 * only while the user searches). "Set as wallpaper" renders the sky of the current [PixelBuddyTheme].
 */
@Composable
fun SettingsRoute(
    store: CrashReportStore,
    appVersion: String,
    settings: Flow<Settings>,
    onUpdate: ((Settings) -> Settings) -> Unit,
    modifier: Modifier = Modifier,
    favoriteApps: Flow<List<LauncherApp>> = flowOf(emptyList()),
    hiddenApps: Flow<List<LauncherApp>> = flowOf(emptyList()),
    apps: Flow<List<LauncherApp>> = flowOf(emptyList()),
    searchPlaces: suspend (String) -> List<WeatherPlace> = { emptyList() },
    /** Runs the setup again (it shows on home); null leaves the entry out. */
    onRunSetup: (() -> Unit)? = null,
    /** Renders the icon editor's previews; none without it. */
    icons: IconRepository? = null,
    /** Keeps pictures picked as app icons (#14); none can be picked without it. */
    customIcons: CustomIconStore? = null,
    /** Icons changed (style applied, app icon set or reset), e.g. to render the remaining icons ahead. */
    onIconsChanged: () -> Unit = {},
    /** Opens the editor for this app's own icon (key id) right away, e.g. from home's long-press menu. */
    editIconOf: String? = null,
    /** Opens the editor of this group (#91, its id) right away: a long press on it on home. */
    editGroupOf: String? = null,
    /** Makes a new group holding this app (key id, #91) and opens its editor for the name: from the app's menu. */
    newGroupWith: String? = null,
    /** Leaving the editor opened with [editIconOf], [editGroupOf] or [newGroupWith] ends the settings. */
    onDone: () -> Unit = {},
    /** The page to open at: the one of what was long-pressed on home (#105), or notifications from its hint (#100). */
    startPage: SettingsPage = SettingsPage.Main,
    /** Locks the screen (#16); without it, no gesture can be set to lock. */
    screenLock: ScreenLock? = null,
    /** The notification access (#24); without it, the notification features aren't offered. */
    appNotifications: AppNotifications? = null,
    /**
     * Android 13+ restricts the notification access of this build at first (an APK, #100), and maybe its usage access
     * (#97): explain the way.
     */
    restrictedSettings: Boolean = false,
    /** The media controls on home (#25), to show a track swiped aside again once they are switched on (#103). */
    mediaPlayback: MediaPlayback? = null,
    /** The phone's calendars (#27); without it, the next event isn't offered. */
    calendarSource: CalendarSource? = null,
    /** The widget slot (#26); without it, widgets aren't offered. */
    homeWidgets: HomeWidgets? = null,
    /** "Buy me a coffee" (#77); without it, the row is left out. */
    donations: Donations? = null,
    /** How long apps were used today, for the time limits (#97); without it, they aren't offered. */
    appUsage: AppUsage? = null,
    /** Whether PixelBuddy is the home app, and the way to make it one; without it, that isn't offered. */
    homeApp: HomeAppAccess? = null,
    /** NFC for the cartridges' tags (#102); without it (a phone without NFC), tags aren't offered. */
    cartridgeTags: CartridgeTags? = null,
    /** The Wi-Fi the phone is on, to add to a cartridge (#102); without it, Wi-Fi isn't offered. */
    wifiSource: WifiSource? = null,
    /** Where the phone is, to save as a cartridge's place (#102); without it, places aren't offered. */
    placeSource: PlaceSource? = null,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** The time and its zone, for tests; null for the phone's. */
    clock: Clock? = null,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val style = PixelBuddyTheme.style
    // Null until read, so the stored values never flash up as defaults first.
    val stored by settings.collectAsStateWithLifecycle(initialValue = null)
    val favorites by favoriteApps.collectAsStateWithLifecycle(initialValue = emptyList())
    val hidden by hiddenApps.collectAsStateWithLifecycle(initialValue = emptyList())
    val allApps by apps.collectAsStateWithLifecycle(initialValue = emptyList())
    val lockFlow = remember(screenLock) { screenLock?.available ?: MutableStateFlow(false) }
    val lockServiceOn by lockFlow.collectAsStateWithLifecycle()
    val accessFlow = remember(appNotifications) { appNotifications?.connected ?: MutableStateFlow(false) }
    val notificationConnected by accessFlow.collectAsStateWithLifecycle()
    // Granted is not the same as connected: Android may not have connected the listener yet, or let it go (#100).
    // Asked whenever the settings show, e.g. back from Android's page, and whenever the connection changes.
    var notificationGranted by remember { mutableStateOf(appNotifications?.isGranted() == true) }
    val dotsOn = remember(settings) { settings.map { it.notifications.dots }.distinctUntilChanged() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(appNotifications, dotsOn, lifecycle) {
        val access = appNotifications ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // The dots need the listener: one that isn't connected is asked to connect again, and once each time the
            // settings show also by force (#92).
            var forced = false
            access.connected.combine(dotsOn, ::Pair).collectLatest { (connected, dots) ->
                notificationGranted = access.isGranted()
                if (dots && notificationGranted && !connected && access.connectAgain(mayForce = !forced)) forced = true
            }
        }
    }
    val notificationAccess =
        when {
            appNotifications == null -> null
            notificationConnected -> NotificationAccess.Connected
            notificationGranted -> NotificationAccess.Disconnected
            else -> NotificationAccess.NotGranted
        }
    // An access Android gives in its own settings is explained and asked for first (#75): when a feature that needs it
    // is turned on without it (#100, #97), and from the button that allows it. Android's settings open only on "Agree".
    var disclosure by rememberSaveable { mutableStateOf<Disclosure?>(null) }
    // A cartridge's place (#102): where the phone is, saved once found.
    val cartridgePlace =
        rememberCartridgePlace(placeSource) { id, point ->
            onUpdate { settings ->
                settings.withCartridges {
                    val radius = it.cartridge(id)?.place?.radiusMeters ?: CartridgePlace.DEFAULT_RADIUS
                    it.withPlace(id, CartridgePlace(point.latitude, point.longitude, radius))
                }
            }
        }
    // A cartridge's Wi-Fi (#102): precise location is asked the same way, before Android's own question; a place needs
    // it too and is asked for the same way.
    val cartridgeWifi =
        rememberCartridgeWifi(
            source = wifiSource,
            onAdd = { id, ssid ->
                // One the cartridge has already changes nothing: the editor says so instead.
                val new =
                    stored
                        ?.cartridges
                        ?.cartridge(id)
                        ?.wifi
                        ?.contains(ssid) != true
                if (new) onUpdate { it.withCartridges { cartridges -> cartridges.withWifi(id, ssid) } }
                new
            },
            onAskFirst = { disclosure = Disclosure.CartridgeWifi },
            onPlaceAllowed = { id -> cartridgePlace?.find(id) },
        )
    // "Reset all advanced values" asks first (#110): they may have taken a while to get right.
    var confirmingReset by rememberSaveable { mutableStateOf(false) }
    // Android's settings can take the calendar and location permissions back while PixelBuddy is away: then the next
    // event or the weather at the approximate location is missing on home, so the settings say so (#105). Asked
    // whenever they show, e.g. back from Android's settings.
    var calendarAccess by remember { mutableStateOf(calendarSource?.hasAccess() != false) }
    var locationAccess by remember { mutableStateOf(context.hasCoarseLocation()) }
    // The usage access too (#97): e.g. back from allowing it.
    var usageAccess by remember { mutableStateOf(appUsage?.hasAccess() == true) }
    // And whether PixelBuddy is the home app: e.g. back from Android's settings, where that can change too.
    var isDefaultHome by remember { mutableStateOf(homeApp?.isDefault()) }
    LaunchedEffect(calendarSource, appUsage, homeApp, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            calendarAccess = calendarSource?.hasAccess() != false
            locationAccess = context.hasCoarseLocation()
            usageAccess = appUsage?.hasAccess() == true
            isDefaultHome = homeApp?.isDefault()
        }
    }
    // Android's dialog came back without PixelBuddy as the home app: the next request opens its settings instead.
    var homeRefused by remember { mutableStateOf(false) }
    val homeRequest =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            isDefaultHome = homeApp?.isDefault()
            homeRefused = isDefaultHome == false
        }
    // Whether a focus is on (#95) is judged anew whenever the settings show, besides each change and page.
    var shows by remember { mutableIntStateOf(0) }
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { shows++ } }

    // Allowed meanwhile, e.g. straight in Android's settings: nothing left to ask.
    val allowed =
        when (disclosure) {
            Disclosure.LockService -> lockServiceOn
            Disclosure.NotificationAccess -> notificationAccess != NotificationAccess.NotGranted
            Disclosure.UsageAccess, Disclosure.WorldUsageAccess -> usageAccess
            Disclosure.CartridgeWifi -> cartridgeWifi.ui.precise
            null -> false
        }
    if (allowed) LaunchedEffect(Unit) { disclosure = null }
    var calendarDenied by remember { mutableStateOf(false) }
    var calendarReload by remember { mutableIntStateOf(0) }
    val enableCalendar =
        rememberCalendarAccess(
            onGranted = {
                calendarAccess = true
                calendarDenied = false
                onUpdate { it.copy(calendar = it.calendar.copy(enabled = true)) }
                calendarReload++
            },
            onDenied = { calendarDenied = true },
        )
    val enableContactSearch =
        rememberPermissionAccess(
            Manifest.permission.READ_CONTACTS,
            onGranted = { onUpdate { it.copy(gestures = it.gestures.copy(searchContacts = true)) } },
            onDenied = {},
        )
    // A group's editor opened from home (#91) goes back there, like the icon editor.
    val groupFromHome = editGroupOf != null || newGroupWith != null
    var page by rememberSaveable {
        mutableStateOf(
            when {
                editIconOf != null -> SettingsPage.AppIconEditor
                groupFromHome -> SettingsPage.GroupEditor
                else -> startPage
            },
        )
    }
    var iconApp by rememberSaveable { mutableStateOf(editIconOf) }
    // The group whose editor or apps are open (#91), and the one made here: until it is stored it shows as made.
    var groupId by rememberSaveable { mutableStateOf(editGroupOf) }
    var madeGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var newGroup by remember { mutableStateOf<AppGroup?>(null) }
    var focusGroupName by rememberSaveable { mutableStateOf(false) }
    // The name typed in the editor, stored once typing pauses or the editor is left; the group to delete, asking.
    var groupName by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingGroup by rememberSaveable { mutableStateOf<String?>(null) }
    // What was typed in the main page's search (#105), kept while a page it found is open.
    var query by rememberSaveable { mutableStateOf("") }
    // The gesture whose app is being picked (#96), by name.
    var gestureApp by rememberSaveable { mutableStateOf<String?>(null) }
    var locationDenied by remember { mutableStateOf(false) }
    // The cartridge whose editor is open (#102), whether its name takes the keyboard (a new one), and the one to delete,
    // asking.
    var cartridgeId by rememberSaveable { mutableStateOf<String?>(null) }
    var focusCartridgeName by rememberSaveable { mutableStateOf(false) }
    var deletingCartridge by rememberSaveable { mutableStateOf<String?>(null) }
    // One made here, until it is stored: its editor waits for it instead of leaving.
    var madeCartridge by remember { mutableStateOf<String?>(null) }
    val resources = LocalResources.current
    val coffeeShop = donations as? Donations.Shop
    val shopFlow = remember(coffeeShop) { coffeeShop?.state ?: MutableStateFlow(CoffeeShop()) }
    val shopState by shopFlow.collectAsStateWithLifecycle()
    if (page == SettingsPage.Coffee && coffeeShop != null) {
        // Google Play is asked only once someone opens the coffee page.
        LaunchedEffect(coffeeShop) { coffeeShop.open() }
    }
    var wallpaper by remember { mutableStateOf(WallpaperStatus.Idle) }
    var fontLicense by remember { mutableStateOf<String?>(null) }
    var backupMessage by remember { mutableStateOf<Int?>(null) }
    // A read archive waiting for "Replace"; a configuration change forgets it, so it is picked again.
    var pendingImport by remember { mutableStateOf<SettingsArchive.Archive?>(null) }
    val hasGoogleDrive = remember(context) { GoogleDrive.isInstalled(context) }
    val driveLocation = remember(context) { DriveLocation(context) }
    val exporter =
        rememberLauncherForActivityResult(SaveSettingsFile()) { uri ->
            val settingsNow = stored
            if (uri != null && settingsNow != null && customIcons != null) {
                scope.launch {
                    val written = withContext(ioDispatcher) { context.exportTo(uri, settingsNow, customIcons) }
                    if (written) driveLocation.remember(uri)
                    backupMessage = if (written) R.string.backup_exported else R.string.backup_export_failed
                }
            }
        }
    val importer =
        rememberLauncherForActivityResult(OpenSettingsFile()) { uri ->
            if (uri != null) {
                scope.launch {
                    when (val result = withContext(ioDispatcher) { context.readArchive(uri) }) {
                        is SettingsArchive.ReadResult.Read -> {
                            driveLocation.remember(uri)
                            backupMessage = null
                            pendingImport = result.archive
                        }

                        is SettingsArchive.ReadResult.Refused -> {
                            backupMessage = result.problem.message
                        }
                    }
                }
            }
        }
    val systemIs24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    val updateWeather: ((WeatherSettings) -> WeatherSettings) -> Unit = { change ->
        onUpdate { it.copy(weather = change(it.weather)) }
    }
    val useApproximate =
        rememberApproximateLocation(
            onGranted = {
                locationAccess = true
                updateWeather { it.copy(enabled = true, approximateLocation = true) }
                page = SettingsPage.Weather
            },
            onDenied = { locationDenied = true },
        )

    var reports by remember { mutableStateOf(emptyList<CrashReport>()) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var openReport by remember { mutableStateOf<OpenCrashReport?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) {
        reports = withContext(ioDispatcher) { store.list() }
    }
    LaunchedEffect(openId) {
        val id = openId
        openReport = id?.let { withContext(ioDispatcher) { store.read(it) } }?.let { OpenCrashReport(id, it) }
        if (openReport == null) openId = null
    }
    if (page == SettingsPage.Licenses) {
        LaunchedEffect(Unit) {
            fontLicense = withContext(ioDispatcher) { context.readAsset(FONT_LICENSE_ASSET) }
        }
    }

    val current = stored
    if (current == null) {
        SettingsFrame(modifier) {}
        return
    }
    val newGroupName = stringResource(R.string.groups_new_name)
    val openGroup = groupId?.let { id -> current.groups.group(id) ?: newGroup?.takeIf { it.id == id } }
    val saveGroupName = {
        val id = groupId
        val name = groupName
        if (id != null && name != null) onUpdate { it.withGroups { groups -> groups.renamed(id, name) } }
        groupName = null
    }
    val makeGroup: (List<LauncherApp>) -> Unit = { apps ->
        saveGroupName()
        val group = AppGroup(AppGroup.newId(), newGroupName, apps = apps.map { it.key })
        onUpdate { it.withGroups { groups -> groups.withGroup(group) } }
        newGroup = group
        madeGroup = group.id
        groupId = group.id
        focusGroupName = true
        page = SettingsPage.GroupEditor
    }
    val leaveGroup = { if (groupFromHome) onDone() else page = SettingsPage.Groups }
    // From the app's menu on home: once the apps are there, a new group with that app (once, also across a rotation).
    if (newGroupWith != null && madeGroup == null && allApps.isNotEmpty()) {
        LaunchedEffect(Unit) {
            val app = allApps.firstOrNull { it.key.id == newGroupWith }
            if (app == null) onDone() else makeGroup(listOf(app))
        }
    }
    // Gone meanwhile, e.g. deleted: nothing to edit. Not one made here that isn't stored yet, nor one still to make.
    val waitingForGroup = groupId == madeGroup && (groupId != null || newGroupWith != null)
    val onGroupPage = page == SettingsPage.GroupEditor || page == SettingsPage.GroupApps
    if (onGroupPage && openGroup == null && !waitingForGroup) LaunchedEffect(Unit) { leaveGroup() }
    // Once typing pauses: not a write per letter.
    LaunchedEffect(groupName) {
        if (groupName != null) {
            delay(GROUP_NAME_DELAY_MILLIS)
            saveGroupName()
        }
    }
    // From the apps home shows, hidden ones left out like everywhere on home (#91).
    val categoryNames = categoryNames()
    val groupSuggestions =
        remember(allApps, current.groups, categoryNames) {
            GroupSuggestions.of(allApps, current.groups) { categoryNames[it].orEmpty() }
        }
    val weather = current.weather
    val locale = LocalConfiguration.current.locales[0]
    // No ticking while the settings show: a focus that ends meanwhile unlocks with the next change, page or visit.
    // The apps and schedules pages judge it once per visit: a focus that a change there starts (an app chosen, or a
    // schedule switched on, in a schedule's time) doesn't lock them mid-edit, so the next app or a mistaken switch can
    // still be set. The focus page and the main page lock at once.
    val editsFocus = page == SettingsPage.FocusApps || page == SettingsPage.FocusSchedules
    val focusUntil =
        remember(current.focus.takeUnless { editsFocus }, current.appearance.clockFormat, page, shows, locale) {
            val now = clock?.instant() ?: Instant.now()
            val zone = clock?.zone ?: ZoneId.systemDefault()
            FocusMode.at(current.focus, now, zone)?.let { running ->
                val is24Hour = current.appearance.clockFormat.is24Hour(systemIs24Hour)
                FocusText.until(running.end, now, zone, is24Hour, locale)
            }
        }
    val openCartridge = cartridgeId?.let(current.cartridges::cartridge)
    if (madeCartridge != null && openCartridge?.id == madeCartridge) LaunchedEffect(Unit) { madeCartridge = null }
    // Gone meanwhile, e.g. deleted or replaced by an import: nothing to edit.
    val onCartridgePage = page == SettingsPage.CartridgeEditor || page == SettingsPage.CartridgeTag
    if (onCartridgePage && openCartridge == null && cartridgeId != madeCartridge) {
        LaunchedEffect(Unit) { page = SettingsPage.Cartridges }
    }
    // NFC for the cartridges' tags (#102), asked anew while a cartridge's page is in front: e.g. back from Android's
    // NFC settings, or switched in the quick settings meanwhile.
    var nfcState by remember(cartridgeTags) { mutableStateOf(cartridgeTags?.state()) }
    LaunchedEffect(cartridgeTags, onCartridgePage, lifecycle) {
        val tags = cartridgeTags
        if (tags != null && onCartridgePage) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                tags.states.collect { nfcState = it }
            }
        }
    }
    // How the last tag on the write page went; each visit waits for a tag again.
    var tagWritten by remember(page, cartridgeId) { mutableStateOf<TagWriteResult?>(null) }
    val writing =
        openCartridge?.id?.takeIf { page == SettingsPage.CartridgeTag && nfcState != null && nfcState != NfcState.Off }
    if (writing != null && activity != null && cartridgeTags != null) {
        // Only while the write page is in front: every tag held to the phone then gets the cartridge, and no other app
        // gets it. Off once the page is left or the settings go out of sight, so nothing listens for tags after.
        LifecycleResumeEffect(cartridgeTags, activity, writing) {
            cartridgeTags.startWriting(activity, writing) { result ->
                tagWritten = result
                if (result == TagWriteResult.Written) onUpdate { it.withCartridges { c -> c.withNfcTag(writing) } }
            }
            onPauseOrDispose { cartridgeTags.stopWriting(activity) }
        }
    }

    /**
     * A cartridge switch (#102) at the time now, as one change of the settings; once stored, the other icons render
     * ahead if it brings another icon style, like a style chosen here.
     */
    fun switchCartridge(change: (Settings, Instant, ZoneId) -> Settings) {
        val now = clock?.instant() ?: Instant.now()
        val zone = clock?.zone ?: ZoneId.systemDefault()
        val newStyle = change(current, now, zone).iconStyle != current.iconStyle
        onUpdate { change(it, now, zone) }
        if (newStyle) onIconsChanged()
    }

    when (page) {
        SettingsPage.WeatherPlace -> {
            SettingsFrame(modifier) {
                WeatherPlaceContent(
                    search = searchPlaces,
                    onPick = { place ->
                        updateWeather { it.copy(enabled = true, place = place, approximateLocation = false) }
                        page = SettingsPage.Weather
                    },
                    onApproximate = useApproximate,
                    onBack = { page = SettingsPage.Weather },
                    message = if (locationDenied) stringResource(R.string.weather_location_denied) else null,
                )
            }
            return
        }

        SettingsPage.IconStyle -> {
            val favoriteKeys = favorites.mapTo(HashSet()) { it.key }
            IconEditorRoute(
                saved = IconChoice(current.iconStyle),
                icons = icons,
                apps = (favorites + allApps.filterNot { it.key in favoriteKeys }).take(PREVIEW_APPS),
                onApply = { choice ->
                    onUpdate { it.copy(iconStyle = choice.style) }
                    onIconsChanged()
                },
                onLeave = { page = SettingsPage.IconStyle.parent },
                modifier = modifier,
            )
            return
        }

        SettingsPage.AppIconEditor -> {
            val leave = {
                if (editIconOf != null && iconApp == editIconOf) onDone() else page = SettingsPage.AppIconEditor.parent
            }
            val app = allApps.firstOrNull { it.key.id == iconApp }
            if (app == null) {
                // Still loading, or the app is gone.
                if (allApps.isNotEmpty()) LaunchedEffect(Unit) { leave() }
                SettingsFrame(modifier) {}
                return
            }
            val override = current.iconOverrideFor(app.key)
            // A new key per app, so the editor starts afresh for each.
            key(app.key.id) {
                IconEditorRoute(
                    saved = override?.choice ?: IconChoice(current.iconStyle),
                    icons = icons,
                    apps = listOf(app),
                    onApply = { choice ->
                        onUpdate { it.withIconOverride(app.key, choice) }
                        onIconsChanged()
                    },
                    onLeave = leave,
                    modifier = modifier,
                    forApp =
                        AppIconContext(
                            app = app,
                            global = current.iconStyle.style,
                            hasOverride = override != null,
                            importImage = { uri ->
                                withContext(ioDispatcher) { context.importIcon(customIcons, uri) }
                            },
                            onResetToGlobal = {
                                onUpdate { it.withoutIconOverride(app.key) }
                                onIconsChanged()
                            },
                        ),
                )
            }
            return
        }

        SettingsPage.GestureApp -> {
            val gesture = Gesture.entries.firstOrNull { it.name == gestureApp }
            if (gesture == null) LaunchedEffect(Unit) { page = SettingsPage.Gestures }
            SettingsFrame(modifier) {
                if (gesture != null) {
                    GestureAppContent(
                        gesture = gesture,
                        apps = allApps,
                        onPick = { app ->
                            onUpdate {
                                val action = if (app == null) GestureAction.Nothing else GestureAction.App
                                it.copy(gestures = it.gestures.with(gesture, action, app?.key))
                            }
                            page = SettingsPage.Gestures
                        },
                        onBack = { page = SettingsPage.Gestures },
                    )
                }
            }
            return
        }

        SettingsPage.WeatherTap -> {
            SettingsFrame(modifier) {
                WeatherTapAppContent(
                    apps = allApps,
                    onPick = { app ->
                        updateWeather { it.copy(tapApp = app?.key) }
                        page = SettingsPage.Weather
                    },
                    onBack = { page = SettingsPage.Weather },
                )
            }
            return
        }

        else -> {}
    }

    val onWeather: (WeatherAction) -> Unit = { action ->
        when (action) {
            WeatherAction.Toggle -> {
                val enable = !weather.enabled
                updateWeather { it.copy(enabled = enable) }
                // Weather needs a place first.
                if (enable && !weather.hasLocation) page = SettingsPage.WeatherPlace
            }

            WeatherAction.ChoosePlace -> {
                locationDenied = false
                page = SettingsPage.WeatherPlace
            }

            WeatherAction.CycleUnit -> {
                updateWeather {
                    it.copy(unit = TemperatureUnit.entries[(it.unit.ordinal + 1) % TemperatureUnit.entries.size])
                }
            }

            WeatherAction.ChooseTapApp -> {
                page = SettingsPage.WeatherTap
            }

            WeatherAction.AllowLocation -> {
                locationDenied = false
                useApproximate()
            }

            WeatherAction.OpenAttribution -> {
                context.openWebPage(OPEN_METEO_URL)
            }
        }
    }

    val calendars by produceState(emptyList<CalendarInfo>(), calendarSource, page, calendarReload) {
        if (calendarSource != null && page == SettingsPage.Calendar) value = calendarSource.calendars()
    }

    // Today's time of every app, so limits can be chosen by it (#97): read only while the time limits page shows,
    // they are on and the access is there, again each time the settings show; only on screen, never stored.
    val limitsShown = page == SettingsPage.TimeLimits && current.timeLimits.enabled && usageAccess
    val usagePackages =
        remember(allApps, hidden) {
            (allApps + hidden).filter { it.isMainProfile }.mapTo(HashSet()) { it.key.packageName }
        }
    val usageToday by produceState<Map<String, Duration>?>(null, appUsage, limitsShown, usagePackages, lifecycle) {
        val source = appUsage
        if (source == null || !limitsShown) {
            value = null
            return@produceState
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { value = source.usageToday(usagePackages) }
    }

    // Adding a widget: Android's bind screen if needed, then the widget's own setup, then it goes into the slot.
    var widgetGeneration by remember { mutableIntStateOf(0) }
    var widgetMessage by remember { mutableStateOf<Int?>(null) }
    var pendingWidget by rememberSaveable { mutableStateOf<Int?>(null) }
    val placeWidget: (Int) -> Unit = { id ->
        val old = current.widget.id
        onUpdate { it.copy(widget = it.widget.copy(id = id, heightDp = null)) }
        if (old != null && old != id) homeWidgets?.remove(old)
        widgetGeneration++
        page = SettingsPage.Widget
    }
    val dropWidget: (Int, Int) -> Unit = { id, message ->
        homeWidgets?.remove(id)
        widgetMessage = message
        page = SettingsPage.Widget
    }
    val configureWidget =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val id = pendingWidget ?: return@rememberLauncherForActivityResult
            pendingWidget = null
            if (result.resultCode ==
                Activity.RESULT_OK
            ) {
                placeWidget(id)
            } else {
                dropWidget(id, R.string.widget_setup_cancelled)
            }
        }
    val afterBind: (Int) -> Unit = { id ->
        val setup = homeWidgets?.configureIntent(id)
        if (setup == null) {
            placeWidget(id)
        } else {
            pendingWidget = id
            try {
                configureWidget.launch(setup)
            } catch (_: ActivityNotFoundException) {
                pendingWidget = null
                dropWidget(id, R.string.widget_setup_unavailable)
            } catch (_: SecurityException) {
                pendingWidget = null
                dropWidget(id, R.string.widget_setup_unavailable)
            }
        }
    }
    val bindWidget =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val id = pendingWidget ?: return@rememberLauncherForActivityResult
            pendingWidget = null
            if (result.resultCode == Activity.RESULT_OK) afterBind(id) else dropWidget(id, R.string.widget_not_allowed)
        }
    val widgetUi =
        homeWidgets?.let { widgets ->
            val id = current.widget.id
            val providers =
                remember(widgets, page == SettingsPage.WidgetPicker) {
                    if (page == SettingsPage.WidgetPicker) widgets.providers() else emptyList()
                }
            remember(widgets, id, widgetGeneration, providers, widgetMessage) {
                WidgetUi(
                    label = id?.let(widgets::label),
                    heights = id?.let(widgets::heights),
                    providers = providers,
                    message = widgetMessage,
                )
            }
        }

    val state =
        SettingsState(
            appVersion = appVersion,
            settings = current,
            favorites = favorites,
            hiddenApps = hidden,
            weather =
                WeatherOptions(
                    settings = weather,
                    tapAppLabel = weather.tapApp?.let { key -> allApps.firstOrNull { it.key == key }?.label },
                    systemFahrenheit = TemperatureUnit.System.isFahrenheit(locale),
                    locationAccess = locationAccess,
                    locationDenied = locationDenied,
                ),
            reports = reports,
            openReport = openReport,
            wallpaper = wallpaper,
            systemIs24Hour = systemIs24Hour,
            fontLicense = fontLicense,
            canRunSetup = onRunSetup != null,
            apps = allApps,
            backupMessage = backupMessage,
            hasGoogleDrive = hasGoogleDrive,
            lockServiceOn = if (screenLock != null) lockServiceOn else null,
            neonTimings = if (page == SettingsPage.About) icons?.timings?.summary(neonStyle = true) else null,
            pixelTimings = if (page == SettingsPage.About) icons?.timings?.summary(neonStyle = false) else null,
            notificationAccess = notificationAccess,
            restrictedSettings = restrictedSettings,
            usageAccess = if (appUsage != null) usageAccess else null,
            usageToday = usageToday,
            calendars = if (calendarSource != null) calendars else null,
            calendarDenied = calendarDenied,
            calendarAccess = calendarAccess,
            widget = widgetUi,
            coffee =
                when (donations) {
                    is Donations.Link -> CoffeeUi.Link(donations.label)
                    is Donations.Shop -> CoffeeUi.Shop(shopState)
                    null -> null
                },
            query = query,
            focusUntil = focusUntil,
            isDefaultHome = isDefaultHome,
            openGroup = openGroup,
            focusGroupName = focusGroupName,
            openCartridge = openCartridge,
            focusCartridgeName = focusCartridgeName,
            cartridgeNfc = nfcState?.let { CartridgeNfcUi(it, tagWritten) },
            cartridgeWifi = cartridgeWifi.ui.takeIf { wifiSource != null },
            cartridgePlace = cartridgePlace?.ui?.copy(location = cartridgeWifi.ui),
            groupSuggestions = groupSuggestions,
        )

    Box(modifier) {
        SettingsScreen(
            page = page,
            state = state,
            onAction = { action ->
                when (action) {
                    is SettingsAction.Navigate -> {
                        if (disclosure != null) {
                            // Back while an access is explained is "No, thanks": the page under it stays and
                            // nothing opens (#100, #75).
                            disclosure = null
                        } else if (deletingCartridge != null) {
                            // And "Keep" while deleting a cartridge asks (#102).
                            deletingCartridge = null
                        } else if (confirmingReset) {
                            // Back while the reset asks is "Cancel" (#110).
                            confirmingReset = false
                        } else if (deletingGroup != null) {
                            // And "Keep" while deleting a group asks (#91).
                            deletingGroup = null
                        } else if (page == SettingsPage.GroupEditor) {
                            // Leaving the editor stores the name typed last; back from one opened on home goes there.
                            saveGroupName()
                            focusGroupName = false
                            if (groupFromHome && action.page == SettingsPage.GroupEditor.parent) {
                                onDone()
                            } else {
                                page = action.page
                            }
                        } else {
                            // A new cartridge's name takes the keyboard only once: not again back from its tag's page.
                            if (page == SettingsPage.CartridgeEditor) focusCartridgeName = false
                            page = action.page
                            wallpaper = WallpaperStatus.Idle
                        }
                    }

                    is SettingsAction.Search -> {
                        query = action.query
                    }

                    is SettingsAction.EditAppIcon -> {
                        iconApp = action.app.key.id
                        page = SettingsPage.AppIconEditor
                    }

                    is SettingsAction.ChooseGestureApp -> {
                        gestureApp = action.gesture.name
                        page = SettingsPage.GestureApp
                    }

                    is SettingsAction.Update -> {
                        onUpdate(action.change)
                    }

                    is SettingsAction.SetWallpaper -> {
                        if (wallpaper != WallpaperStatus.Working) {
                            wallpaper = WallpaperStatus.Working
                            scope.launch {
                                wallpaper =
                                    withContext(ioDispatcher) { SkyWallpaper.set(context, style, action.target) }
                            }
                        }
                    }

                    is SettingsAction.Weather -> {
                        onWeather(action.action)
                    }

                    SettingsAction.OpenSource -> {
                        context.openWebPage(SOURCE_URL)
                    }

                    SettingsAction.OpenPrivacy -> {
                        context.openWebPage(PRIVACY_URL)
                    }

                    SettingsAction.OpenCoffee -> {
                        when (donations) {
                            is Donations.Link -> {
                                context.openWebPage(donations.url)
                            }

                            is Donations.Shop -> {
                                page = SettingsPage.Coffee
                            }

                            null -> {}
                        }
                    }

                    is SettingsAction.BuyCoffee -> {
                        if (coffeeShop != null && activity != null) coffeeShop.buy(activity, action.coffee)
                    }

                    SettingsAction.ExportSettings -> {
                        backupMessage = null
                        exporter.launchSafely(SaveSettingsFile.Input(settingsFileName()))
                    }

                    SettingsAction.ImportSettings -> {
                        backupMessage = null
                        importer.launchSafely(OpenSettingsFile.Input())
                    }

                    SettingsAction.ExportToDrive -> {
                        backupMessage = null
                        exporter.launchSafely(SaveSettingsFile.Input(settingsFileName(), at = driveLocation.last))
                    }

                    SettingsAction.ImportFromDrive -> {
                        backupMessage = null
                        importer.launchSafely(OpenSettingsFile.Input(at = driveLocation.last))
                    }

                    is SettingsAction.AddWidget -> {
                        widgetMessage = null
                        homeWidgets?.let { widgets ->
                            when (val binding = widgets.add(action.provider)) {
                                is WidgetBinding.Bound -> {
                                    afterBind(binding.id)
                                }

                                is WidgetBinding.NeedsPermission -> {
                                    pendingWidget = binding.id
                                    bindWidget.launch(binding.intent)
                                }
                            }
                        }
                    }

                    SettingsAction.RemoveWidget -> {
                        current.widget.id?.let { homeWidgets?.remove(it) }
                        onUpdate { it.copy(widget = it.widget.copy(id = null, heightDp = null)) }
                        widgetMessage = null
                        widgetGeneration++
                    }

                    SettingsAction.EnableCalendar -> {
                        enableCalendar()
                    }

                    SettingsAction.EnableContactSearch -> {
                        enableContactSearch()
                    }

                    SettingsAction.AllowNotificationAccess -> {
                        // Granted but not connected: allowed already, so Android's page opens without asking.
                        if (notificationAccess == NotificationAccess.NotGranted) {
                            disclosure = Disclosure.NotificationAccess
                        } else {
                            appNotifications?.let { context.openNotificationAccess(it) }
                        }
                    }

                    SettingsAction.OpenAppInfo -> {
                        context.startSafely(
                            Intent(
                                AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    }

                    is SettingsAction.SetNotificationDots -> {
                        onUpdate { it.copy(notifications = it.notifications.copy(dots = action.on)) }
                        if (action.on && notificationAccess == NotificationAccess.NotGranted) {
                            disclosure = Disclosure.NotificationAccess
                        }
                    }

                    is SettingsAction.SetMediaControls -> {
                        onUpdate { it.copy(notifications = it.notifications.copy(media = action.on)) }
                        // Off and on again is the way back for controls swiped aside by accident (#103).
                        if (action.on) mediaPlayback?.show()
                        if (action.on && notificationAccess == NotificationAccess.NotGranted) {
                            disclosure = Disclosure.NotificationAccess
                        }
                    }

                    is SettingsAction.SetTimeLimits -> {
                        onUpdate { it.copy(timeLimits = it.timeLimits.copy(enabled = action.on)) }
                        if (action.on && appUsage != null && !usageAccess) disclosure = Disclosure.UsageAccess
                    }

                    SettingsAction.OpenUsageAccess -> {
                        // Allowed already, to take it back: nothing to ask.
                        if (usageAccess) {
                            appUsage?.let { context.openUsageAccess(it) }
                        } else if (appUsage != null) {
                            disclosure = Disclosure.UsageAccess
                        }
                    }

                    // The pixel world (#101) asks with what it reads itself, the rest is the time limits' way.
                    is SettingsAction.SetWorldHabits -> {
                        onUpdate { it.copy(world = it.world.copy(habits = action.on)) }
                        if (action.on && appUsage != null && !usageAccess) disclosure = Disclosure.WorldUsageAccess
                    }

                    SettingsAction.OpenWorldUsageAccess -> {
                        if (usageAccess) {
                            appUsage?.let { context.openUsageAccess(it) }
                        } else if (appUsage != null) {
                            disclosure = Disclosure.WorldUsageAccess
                        }
                    }

                    SettingsAction.TurnOnLockService -> {
                        if (screenLock != null) disclosure = Disclosure.LockService
                    }

                    SettingsAction.RunSetup -> {
                        onRunSetup?.invoke()
                    }

                    SettingsAction.MakeHomeApp -> {
                        homeApp?.let { homeRequest.launchFirst(it.nextRequests(homeRefused)) }
                    }

                    SettingsAction.ResetAdvanced -> {
                        confirmingReset = true
                    }

                    SettingsAction.NewCartridge -> {
                        // "Cartridge 1", or the first number no cartridge is called by yet.
                        val names = current.cartridges.cartridges.mapTo(HashSet()) { it.label }
                        val name =
                            (1..CartridgeSettings.MAX_CARTRIDGES + 1)
                                .map { resources.getString(R.string.cartridges_new_name, it) }
                                .first { it !in names }
                        val id = Cartridge.newId()
                        switchCartridge { s, now, zone ->
                            CartridgeSwitch.create(s, id, name, CartridgeSwitch.NEW_PARTS, now, zone)
                        }
                        madeCartridge = id
                        cartridgeId = id
                        focusCartridgeName = true
                        page = SettingsPage.CartridgeEditor
                    }

                    is SettingsAction.OpenCartridge -> {
                        cartridgeId = action.id
                        focusCartridgeName = false
                        page = SettingsPage.CartridgeEditor
                    }

                    is SettingsAction.InsertCartridge -> {
                        switchCartridge { s, now, zone -> CartridgeSwitch.insert(s, action.id, now, zone) }
                    }

                    SettingsAction.EjectCartridge -> {
                        switchCartridge(CartridgeSwitch::eject)
                    }

                    is SettingsAction.SetCartridgeParts -> {
                        switchCartridge { s, now, zone ->
                            CartridgeSwitch.withParts(s, action.id, action.parts, now, zone)
                        }
                    }

                    is SettingsAction.DeleteCartridge -> {
                        deletingCartridge = action.id
                    }

                    SettingsAction.OpenNfcSettings -> {
                        // Some phones have no page of NFC's own: then the one it is on.
                        cartridgeTags?.let {
                            context.startSafely(it.settingsIntent(), Intent(AndroidSettings.ACTION_WIRELESS_SETTINGS))
                        }
                    }

                    SettingsAction.AllowNfcTags -> {
                        // Some phones have no page for it: then NFC's own, or the one NFC is on.
                        cartridgeTags?.let { tags ->
                            tags.allowIntent()?.let {
                                context.startSafely(
                                    it,
                                    tags.settingsIntent(),
                                    Intent(AndroidSettings.ACTION_WIRELESS_SETTINGS),
                                )
                            }
                        }
                    }

                    is SettingsAction.AddCartridgeWifi -> {
                        cartridgeWifi.add(action.id)
                    }

                    SettingsAction.AllowCartridgeWifi -> {
                        cartridgeWifi.allow()
                    }

                    is SettingsAction.SetCartridgePlace -> {
                        cartridgePlace?.let { place ->
                            place.start(action.id)
                            if (cartridgeWifi.askForPlace(action.id)) place.find(action.id)
                        }
                    }

                    SettingsAction.OpenLocationSettings -> {
                        context.startSafely(Intent(AndroidSettings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }

                    is SettingsAction.StartFocus -> {
                        val now = clock?.instant() ?: Instant.now()
                        onUpdate { it.copy(focus = FocusMode.start(it.focus, now, action.minutes)) }
                    }

                    SettingsAction.NewGroup -> {
                        makeGroup(emptyList())
                    }

                    is SettingsAction.OpenGroup -> {
                        saveGroupName()
                        groupId = action.id
                        focusGroupName = false
                        page = SettingsPage.GroupEditor
                    }

                    is SettingsAction.GroupName -> {
                        if (action.id == groupId) groupName = action.name
                    }

                    is SettingsAction.DeleteGroup -> {
                        deletingGroup = action.id
                    }

                    is SettingsAction.OpenReport -> {
                        openId = action.id
                    }

                    SettingsAction.CloseReport -> {
                        openId = null
                    }

                    is SettingsAction.ShareReport -> {
                        context.shareCrashReport(action.report.text)
                    }

                    is SettingsAction.DeleteReport -> {
                        scope.launch {
                            withContext(ioDispatcher) { store.delete(action.id) }
                            openId = null
                            reload++
                        }
                    }

                    SettingsAction.DeleteAllReports -> {
                        scope.launch {
                            withContext(ioDispatcher) { store.deleteAll() }
                            reload++
                        }
                    }
                }
            },
        )
        disclosure?.let { shown ->
            // A feature switched on stays on either way: with "No, thanks", home and its page show how to allow the
            // access later, and its button asks again.
            DisclosureDialog(
                disclosure = shown,
                onAgree = {
                    disclosure = null
                    when (shown) {
                        Disclosure.LockService -> screenLock?.let { context.startSafely(it.settingsIntent()) }
                        Disclosure.NotificationAccess -> appNotifications?.let { context.openNotificationAccess(it) }
                        Disclosure.UsageAccess, Disclosure.WorldUsageAccess -> appUsage?.let(context::openUsageAccess)
                        Disclosure.CartridgeWifi -> cartridgeWifi.agreed()
                    }
                },
                onDecline = { disclosure = null },
            )
        }
        deletingCartridge?.let(current.cartridges::cartridge)?.let { cartridge ->
            ConfirmDialog(
                title = stringResource(R.string.cartridge_delete_title, cartridge.label),
                text = stringResource(R.string.cartridge_delete_text),
                confirm = stringResource(R.string.cartridge_delete_confirm),
                cancel = stringResource(R.string.cartridge_delete_cancel),
                onConfirm = {
                    deletingCartridge = null
                    switchCartridge { s, now, zone -> CartridgeSwitch.delete(s, cartridge.id, now, zone) }
                    page = SettingsPage.Cartridges
                },
                onCancel = { deletingCartridge = null },
            )
        }
        if (confirmingReset) {
            ConfirmDialog(
                title = stringResource(R.string.advanced_reset_title),
                text = stringResource(R.string.advanced_reset_text),
                confirm = stringResource(R.string.advanced_reset_confirm),
                cancel = stringResource(R.string.advanced_reset_cancel),
                onConfirm = {
                    confirmingReset = false
                    onUpdate { it.copy(appearance = it.appearance.copy(advanced = AdvancedLook())) }
                },
                onCancel = { confirmingReset = false },
            )
        }
        deletingGroup?.let { id -> current.groups.group(id) }?.let { group ->
            ConfirmDialog(
                title = stringResource(R.string.group_delete_title, group.shownName),
                text = stringResource(R.string.group_delete_text),
                confirm = stringResource(R.string.group_delete_confirm),
                cancel = stringResource(R.string.group_delete_cancel),
                onConfirm = {
                    deletingGroup = null
                    groupName = null
                    newGroup = null
                    onUpdate { it.withGroups { groups -> groups.without(group.id) } }
                    leaveGroup()
                },
                onCancel = { deletingGroup = null },
            )
        }
        pendingImport?.let { archive ->
            val imported = archive.settings
            ConfirmDialog(
                title = stringResource(R.string.backup_confirm_title),
                text =
                    stringResource(
                        R.string.backup_confirm_text,
                        imported.favorites.size,
                        imported.hidden.size,
                        imported.iconOverrides.size,
                        imported.groups.groups.size,
                    ),
                confirm = stringResource(R.string.backup_replace),
                cancel = stringResource(R.string.backup_cancel),
                onConfirm = {
                    pendingImport = null
                    scope.launch {
                        val restored =
                            withContext(ioDispatcher) {
                                customIcons?.let { SettingsArchive.restore(archive, current, it) }
                                    ?: archive.settings.copy(
                                        iconOverrides = archive.settings.iconOverrides.map { it.copy(image = null) },
                                        setup = current.setup,
                                        waitingApps = archive.settings.appKeys,
                                        focus = archive.settings.focus.withRunning(current.focus),
                                        cartridges =
                                            archive.settings.cartridges.copy(
                                                seenWifi = current.cartridges.seenWifi,
                                                seenPlace = current.cartridges.seenPlace,
                                            ),
                                    )
                            }
                        onUpdate { now -> restored.copy(setup = now.setup) }
                        onIconsChanged()
                        backupMessage = R.string.backup_imported
                    }
                },
                onCancel = { pendingImport = null },
            )
        }
    }
}

/** How long typing a group's name pauses before it is stored (#91). */
private const val GROUP_NAME_DELAY_MILLIS = 400L

private const val OPEN_METEO_URL = "https://open-meteo.com/"
private const val SOURCE_URL = "https://github.com/nobuddyorg/PixelBuddy"
private const val PRIVACY_URL = "$SOURCE_URL/blob/main/PRIVACY.md"

/** Bundled by the design system together with the font. */
private const val FONT_LICENSE_ASSET = "licenses/departure_mono_OFL.txt"

private val SettingsArchive.Problem.message: Int
    get() =
        when (this) {
            SettingsArchive.Problem.NotAnArchive,
            SettingsArchive.Problem.NoSettings,
            -> R.string.backup_problem_not_archive

            SettingsArchive.Problem.NewerVersion -> R.string.backup_problem_newer

            SettingsArchive.Problem.TooLarge -> R.string.backup_problem_too_large

            SettingsArchive.Problem.UnsafeEntry -> R.string.backup_problem_unsafe

            SettingsArchive.Problem.Unreadable -> R.string.backup_problem_unreadable
        }

/** Starts a document picker; phones without one get nothing instead of a crash. */
private fun <I> ActivityResultLauncher<I>.launchSafely(input: I) {
    try {
        launch(input)
    } catch (_: ActivityNotFoundException) {
        // No document picker on this phone.
    }
}

/** Starts the first of [intents] that something can open; false if none can. */
internal fun ActivityResultLauncher<Intent>.launchFirst(intents: List<Intent>): Boolean =
    intents.any { intent ->
        try {
            launch(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

/** Writes the archive to [uri]; false if that failed. */
private fun Context.exportTo(
    uri: Uri,
    settings: Settings,
    images: CustomIconStore,
): Boolean =
    try {
        contentResolver.openOutputStream(uri, "wt")?.use { SettingsArchive.write(settings, images, it) } != null
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

/** Reads the archive at [uri]; a file that can't be opened counts as no archive. */
private suspend fun Context.readArchive(uri: Uri): SettingsArchive.ReadResult =
    try {
        contentResolver.openInputStream(uri)?.use { SettingsArchive.read(it) }
            ?: SettingsArchive.ReadResult.Refused(SettingsArchive.Problem.NotAnArchive)
    } catch (_: IOException) {
        SettingsArchive.ReadResult.Refused(SettingsArchive.Problem.NotAnArchive)
    } catch (_: SecurityException) {
        SettingsArchive.ReadResult.Refused(SettingsArchive.Problem.NotAnArchive)
    }

/** Imports the picture at [uri] into [store], reading it once; anything that goes wrong means unreadable. */
private fun Context.importIcon(
    store: CustomIconStore?,
    uri: Uri,
): CustomIconStore.ImportResult {
    if (store == null) return CustomIconStore.ImportResult.Unreadable
    return try {
        contentResolver.openInputStream(uri)?.use(store::import) ?: CustomIconStore.ImportResult.Unreadable
    } catch (_: IOException) {
        CustomIconStore.ImportResult.Unreadable
    } catch (_: SecurityException) {
        CustomIconStore.ImportResult.Unreadable
    }
}

private fun Context.readAsset(path: String): String? =
    try {
        assets.open(path).bufferedReader().use { it.readText() }
    } catch (_: IOException) {
        null
    }

private fun Context.openWebPage(url: String) {
    // No browser: nothing to open.
    startSafely(Intent(Intent.ACTION_VIEW, url.toUri()))
}

/** Starts the first of [intents] that something can open; nothing if none can. */
private fun Context.startSafely(vararg intents: Intent) {
    for (intent in intents) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Nothing can open it: try the next one.
        }
    }
}

/** Android's page for PixelBuddy's notification access, or else the list of all apps with it (some phones, #100). */
private fun Context.openNotificationAccess(notifications: AppNotifications) =
    startSafely(
        notifications.settingsIntent(),
        Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
    )

/** Android's usage access page for PixelBuddy, or else the list of all apps with it (#97, like #100). */
private fun Context.openUsageAccess(usage: AppUsage) =
    startSafely(usage.settingsIntent(), Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS))

/** Opens the system share sheet. Only ever called from the user's tap on "Share". */
private fun Context.shareCrashReport(text: String) {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.crash_report_title))
            .putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, getString(R.string.crash_report_share_title)))
}

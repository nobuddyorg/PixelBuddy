package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.text.format.DateFormat
import android.util.DisplayMetrics
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.apps.GroupSuggestions
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.background.BackgroundStore
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarInfo
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeTags
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.PlaceSource
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.WifiSource
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReport
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import io.github.nobuddyorg.pixelbuddy.core.data.donations.Donations
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusText
import io.github.nobuddyorg.pixelbuddy.core.data.home.HomeAppAccess
import io.github.nobuddyorg.pixelbuddy.core.data.home.nextRequests
import io.github.nobuddyorg.pixelbuddy.core.data.icons.CustomIconStore
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconPackSource
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconRepository
import io.github.nobuddyorg.pixelbuddy.core.data.lock.ScreenLock
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaPlayback
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.NotificationAccess
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.connectAgain
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Backdrop
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Cartridge
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePart
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgePlace
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconChoice
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsArchive
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TemperatureUnit
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherPlace
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.HomeWidgets
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.WidgetBinding
import io.github.nobuddyorg.pixelbuddy.core.data.world.PetFinds
import io.github.nobuddyorg.pixelbuddy.core.data.world.SkyWeek
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.launchFirst
import io.github.nobuddyorg.pixelbuddy.core.designsystem.startFirstAvailable
import io.github.nobuddyorg.pixelbuddy.core.weather.isFahrenheit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import android.provider.Settings as AndroidSettings

/**
 * Settings with state. [settings] are changed through [onUpdate] and apply on home at once. [favoriteApps] and
 * [hiddenApps] are the apps behind those settings, [apps] every app (to open with a tap on the weather or a gesture,
 * #96). Crash reports are loaded from [store] off the main thread; places are found with [searchPlaces] (network,
 * only while the user searches) or saved where the phone is with [locateHere]. "Set as wallpaper" renders the sky of
 * the current [PixelBuddyTheme].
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
    /** Where the phone is now, as a fixed weather place; null if Android can't tell. */
    locateHere: suspend () -> WeatherPlace? = { null },
    /** Runs the setup again (it shows on home); null leaves the entry out. */
    onRunSetup: (() -> Unit)? = null,
    /** Renders the icon editor's previews; none without it. */
    icons: IconRepository? = null,
    /** Keeps pictures picked as app icons (#14); none can be picked without it. */
    customIcons: CustomIconStore? = null,
    /** The installed icon packs (#267); none are offered without it. */
    iconPacks: IconPackSource? = null,
    /** Keeps the picture chosen as home's background; none can be chosen without it. */
    backgrounds: BackgroundStore? = null,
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
    /** A cartridge file opened with PixelBuddy (#336): its preview shows once, before anything is added. */
    cartridgeFile: Uri? = null,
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
    /** The days of the week in skies (#199), read while the pixel world's page shows them; none without it. */
    skyWeek: SkyWeek? = null,
    /** The pet's finds (#200), read for its shelf while the pixel world's page shows it; none without it. */
    petFinds: PetFinds? = null,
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
    // The holders below are made once and outlive a recreation: they hand their changes to the latest onUpdate.
    val currentUpdate = rememberUpdatedState(onUpdate)
    val update: ((Settings) -> Settings) -> Unit = remember { { change -> currentUpdate.value(change) } }
    // An access Android gives in its own settings is explained and asked for first (#75): when a feature that needs it
    // is turned on without it (#100, #97), and from the button that allows it. Android's settings open only on "Agree".
    val access = rememberSaveable(saver = AccessQuestion.saver(update)) { AccessQuestion(update) }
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
            onAskFirst = { access.ask(Disclosure.CartridgeWifi) },
            onPlaceAllowed = { id -> cartridgePlace?.find(id) },
        )
    val advancedReset = rememberSaveable(saver = AdvancedReset.saver(update)) { AdvancedReset(update) }
    // Android's settings can take the calendar, contacts and location permissions back while PixelBuddy is away: then
    // the next event, the contacts in the search or the weather at the approximate location are missing on home, so
    // the settings say so (#105). Asked whenever they show, e.g. back from Android's settings.
    val hasCalendar = { calendarSource?.hasAccess() != false }
    val calendarAndContacts =
        rememberSaveable(saver = CalendarAndContacts.saver(update, hasCalendar, context::hasContactsAccess)) {
            CalendarAndContacts(update, hasCalendar(), context.hasContactsAccess())
        }
    val weatherEditing =
        rememberSaveable(saver = WeatherEditing.saver(update, context::hasCoarseLocation)) {
            WeatherEditing(update, context.hasCoarseLocation())
        }
    // The usage access too (#97): e.g. back from allowing it.
    var usageAccess by remember { mutableStateOf(appUsage?.hasAccess() == true) }
    // And whether PixelBuddy is the home app: e.g. back from Android's settings, where that can change too.
    var isDefaultHome by remember { mutableStateOf(homeApp?.isDefault()) }
    LaunchedEffect(calendarSource, appUsage, homeApp, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            calendarAndContacts.recheck(hasCalendar(), context.hasContactsAccess())
            weatherEditing.recheck(context.hasCoarseLocation())
            usageAccess = appUsage?.hasAccess() == true
            isDefaultHome = homeApp?.isDefault()
        }
    }
    // Android's dialog came back without PixelBuddy as the home app: the next request opens its settings instead.
    var homeRefused by rememberSaveable { mutableStateOf(false) }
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
        when (access.disclosure) {
            Disclosure.LockService -> lockServiceOn
            Disclosure.NotificationAccess -> notificationAccess != NotificationAccess.NotGranted
            Disclosure.UsageAccess, Disclosure.WorldUsageAccess -> usageAccess
            Disclosure.CartridgeWifi -> cartridgeWifi.ui.precise
            null -> false
        }
    if (allowed) LaunchedEffect(Unit) { access.answer(agreed = true) }
    val enableCalendar =
        rememberCalendarAccess(calendarAndContacts::calendarGranted, calendarAndContacts::calendarRefused)
    val enableContactSearch =
        rememberPermissionAccess(
            Manifest.permission.READ_CONTACTS,
            calendarAndContacts::contactsGranted,
            calendarAndContacts::contactsRefused,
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
    // The state of the pages on the way back (#256), here because the pages drawn below leave SettingsScreen.
    val pages = rememberSaveableStateHolder()
    var iconApp by rememberSaveable { mutableStateOf(editIconOf) }
    // The group whose editor or apps are open (#91), and the one made here: until it is stored it shows as made.
    val groupEditing =
        rememberSaveable(saver = GroupEditing.saver(update)) { GroupEditing(update, groupId = editGroupOf) }
    // What was typed in the main page's search (#105), kept while a page it found is open.
    var query by rememberSaveable { mutableStateOf("") }
    // The gesture whose action is being chosen (#96, #382), by name.
    var chosenGesture by rememberSaveable { mutableStateOf<String?>(null) }
    // The world shown full size from its card (#337), by name.
    var worldPreview by rememberSaveable { mutableStateOf<String?>(null) }
    // The cartridge whose editor is open (#102), whether its name takes the keyboard (a new one), the one to delete,
    // asking, and one made here, until it is stored: its editor waits for it instead of leaving.
    val cartridgeEditing = rememberSaveable(saver = CartridgeEditing.saver) { CartridgeEditing() }
    val resources = LocalResources.current
    val coffee = remember(donations) { CoffeeSupport(donations) }
    val shopState by coffee.shopState.collectAsStateWithLifecycle()
    // Google Play is asked only once someone opens the coffee page.
    if (page == SettingsPage.Coffee) LaunchedEffect(coffee) { coffee.shopShown() }
    val background =
        rememberSaveable(saver = BackgroundChoice.saver(backgrounds, ioDispatcher, update)) {
            BackgroundChoice(backgrounds, ioDispatcher, update)
        }
    // The system photo picker for a background of your own: no permission, only the picked picture, read once.
    val backgroundPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    // To the end, also when a rotation or Back takes the screen away: the picture was picked.
                    withContext(NonCancellable) {
                        background.import { context.contentResolver.openForeignInput(uri) }
                    }
                }
            }
        }
    var fontLicense by remember { mutableStateOf<String?>(null) }
    val backup = rememberSettingsBackup(settings, customIcons, ioDispatcher)
    // A cartridge file before it is added (#336), and what goes along when one is shared.
    val cartridgePreview = rememberCartridgePreview()
    val cartridgeFiles =
        rememberCartridgeFiles(settings, customIcons, backgrounds, ioDispatcher, cartridgePreview) { shown ->
            page = if (shown) SettingsPage.CartridgePreview else SettingsPage.Cartridges
        }
    val shareChoice = rememberSaveable(saver = CartridgeShareChoice.saver) { CartridgeShareChoice() }
    // Once, also across a recreation: the file opened with PixelBuddy.
    var cartridgeFileOpened by rememberSaveable { mutableStateOf(false) }
    if (cartridgeFile != null && !cartridgeFileOpened) {
        LaunchedEffect(Unit) {
            cartridgeFileOpened = true
            cartridgeFiles.open(cartridgeFile)
        }
    }
    // The preview after a recreation reads its file again: its contents aren't kept, its pictures may be large.
    if (page == SettingsPage.CartridgePreview && cartridgePreview.archive == null) {
        LaunchedEffect(Unit) {
            val uri = cartridgePreview.uri
            if (uri == null) page = SettingsPage.Cartridges else cartridgeFiles.open(uri)
        }
    }
    // Cartridges shared a while ago (#336) have been read by now.
    LaunchedEffect(Unit) { withContext(ioDispatcher) { context.cleanCartridgeShares() } }
    val systemIs24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    val useApproximate =
        rememberApproximateLocation(
            onGranted = {
                weatherEditing.locationGranted()
                page = SettingsPage.Weather
            },
            onDenied = weatherEditing::locationRefused,
        )

    val crashReports =
        rememberSaveable(saver = CrashReports.saver(store, ioDispatcher)) { CrashReports(store, ioDispatcher) }
    LaunchedEffect(crashReports) { crashReports.reload() }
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
    val openGroup = groupEditing.openGroup(current.groups)
    val makeGroup: (List<LauncherApp>) -> Unit = { apps ->
        groupEditing.make(apps, newGroupName)
        page = SettingsPage.GroupEditor
    }
    val leaveGroup = { if (groupFromHome) onDone() else page = SettingsPage.Groups }
    // From the app's menu on home: once the apps are there, a new group with that app (once, also across a rotation).
    if (newGroupWith != null && groupEditing.madeGroup == null && allApps.isNotEmpty()) {
        LaunchedEffect(Unit) {
            val app = allApps.firstOrNull { it.key.id == newGroupWith }
            if (app == null) onDone() else makeGroup(listOf(app))
        }
    }
    // Gone meanwhile, e.g. deleted: nothing to edit. Not one made here that isn't stored yet, nor one still to make.
    val waitingForGroup = groupEditing.waiting(newGroupWith)
    val onGroupPage = page == SettingsPage.GroupEditor || page == SettingsPage.GroupApps
    if (onGroupPage && openGroup == null && !waitingForGroup) LaunchedEffect(Unit) { leaveGroup() }
    // Once typing pauses: not a write per letter.
    LaunchedEffect(groupEditing.name) {
        if (groupEditing.name != null) {
            delay(GROUP_NAME_DELAY_MILLIS)
            groupEditing.saveName()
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
    val openCartridge = cartridgeEditing.openCartridge(current.cartridges)
    val madeCartridge = cartridgeEditing.madeCartridge
    if (madeCartridge != null && openCartridge?.id == madeCartridge) LaunchedEffect(Unit) { cartridgeEditing.stored() }
    // Gone meanwhile, e.g. deleted or replaced by an import: nothing to edit.
    val onCartridgePage =
        page == SettingsPage.CartridgeEditor || page == SettingsPage.CartridgeTag || page == SettingsPage.CartridgeShare
    if (onCartridgePage && openCartridge == null && !cartridgeEditing.waiting) {
        LaunchedEffect(Unit) { page = SettingsPage.Cartridges }
    }
    // NFC for the cartridges' tags (#102), and writing one while a cartridge's tag page is in front.
    val tagWriting =
        rememberCartridgeTagWriting(cartridgeTags, update, page, cartridgeEditing.cartridgeId, openCartridge?.id)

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
                        weatherEditing.pick(place)
                        page = SettingsPage.Weather
                    },
                    onApproximate = useApproximate,
                    onBack = { page = SettingsPage.Weather },
                    message =
                        if (weatherEditing.locationDenied) {
                            stringResource(R.string.weather_location_dynamic_denied)
                        } else {
                            null
                        },
                    locateHere = locateHere,
                    current = current.weather,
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
                packs = iconPacks,
                ioDispatcher = ioDispatcher,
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
                            globalPack = current.iconStyle.iconPack,
                            importPackIcon = { pack, drawable ->
                                withContext(ioDispatcher) { importPackIcon(iconPacks, customIcons, pack, drawable) }
                            },
                        ),
                    packs = iconPacks,
                    ioDispatcher = ioDispatcher,
                )
            }
            return
        }

        SettingsPage.GestureChoice -> {
            val gesture = Gesture.entries.firstOrNull { it.name == chosenGesture }
            val from = if (gesture?.onButton == true) SettingsPage.FloatingButton else SettingsPage.Gestures
            if (gesture == null) LaunchedEffect(Unit) { page = from }
            SettingsFrame(modifier) {
                if (gesture != null) {
                    GestureChoiceContent(
                        gesture = gesture,
                        gestures = current.gestures.let { if (screenLock != null) it else it.withoutLockService() },
                        canLock = screenLock != null,
                        groups = current.groups,
                        apps = allApps,
                        appearance = current.appearance,
                        onPick = { action, app, group ->
                            onUpdate { it.copy(gestures = it.gestures.with(gesture, action, app, group)) }
                            page = from
                            // Asked right away what it needs, not only once its button on the page is found.
                            if (action.needsLockService && !lockServiceOn) access.ask(Disclosure.LockService)
                        },
                        onBack = { page = from },
                    )
                }
            }
            return
        }

        SettingsPage.WeatherTap -> {
            SettingsFrame(modifier) {
                WeatherTapAppContent(
                    apps = allApps,
                    appearance = current.appearance,
                    onPick = { app ->
                        weatherEditing.pickTapApp(app?.key)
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
                // Weather needs a place first.
                if (weatherEditing.toggle(weather)) page = SettingsPage.WeatherPlace
            }

            WeatherAction.ChoosePlace -> {
                weatherEditing.askAgain()
                page = SettingsPage.WeatherPlace
            }

            WeatherAction.CycleUnit -> {
                weatherEditing.cycleUnit()
            }

            WeatherAction.ChooseTapApp -> {
                page = SettingsPage.WeatherTap
            }

            WeatherAction.AllowLocation -> {
                weatherEditing.askAgain()
                useApproximate()
            }

            WeatherAction.OpenAttribution -> {
                context.openWebPage(OPEN_METEO_URL)
            }
        }
    }

    val calendars by produceState(emptyList<CalendarInfo>(), calendarSource, page, calendarAndContacts.calendarReads) {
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
    val widgetSlot =
        homeWidgets?.let { widgets ->
            rememberWidgetBinding(
                widgets = widgets,
                placed = current.widget.id,
                pickerOpen = page == SettingsPage.WidgetPicker,
                onUpdate = onUpdate,
                showWidgetPage = { page = SettingsPage.Widget },
            )
        }

    // The week in skies (#199): read only while the pixel world's page shows it, and only while it is kept.
    val weekShown = page == SettingsPage.World && current.world.keepsWeek
    val weekDays = remember(skyWeek, weekShown) { skyWeek?.days?.takeIf { weekShown } ?: flowOf(null) }
    val skyDays by weekDays.collectAsStateWithLifecycle(initialValue = null)
    val week = skyDays?.week(LocalDate.now(clock ?: Clock.systemDefaultZone()))
    // The pet's shelf (#200): read only while the pixel world's page shows it with finds on.
    val shelfShown = page == SettingsPage.World && current.pet.finds
    val shelfFinds = remember(petFinds, shelfShown) { petFinds?.finds?.takeIf { shelfShown } ?: flowOf(null) }
    val finds by shelfFinds.collectAsStateWithLifecycle(initialValue = null)
    // Today's world (#329) for the previews, the next from midnight; only with the world of the day.
    val today = if (current.appearance.backdropOfTheDay) rememberToday(clock) else null

    val installedApps = remember(allApps, hidden) { (allApps + hidden).distinctBy { it.key } }
    val previewArchive = cartridgePreview.archive
    val previewUi =
        remember(previewArchive, current, installedApps, favorites, icons) {
            previewArchive?.let { cartridgePreviewUi(it, current, installedApps, favorites, icons) }
        }

    val state =
        SettingsState(
            appVersion = appVersion,
            settings = current,
            favorites = favorites,
            hiddenApps = hidden,
            weather =
                weatherEditing.options(
                    weather,
                    tapAppLabel = weather.tapApp?.let { key -> allApps.firstOrNull { it.key == key }?.label },
                    systemFahrenheit = TemperatureUnit.System.isFahrenheit(locale),
                ),
            reports = crashReports.reports,
            openReport = crashReports.open,
            wallpaper = background.wallpaper,
            background = background.ui,
            systemIs24Hour = systemIs24Hour,
            fontLicense = fontLicense,
            canRunSetup = onRunSetup != null,
            apps = allApps,
            backupMessage = backup.message,
            hasGoogleDrive = backup.hasGoogleDrive,
            lockServiceOn = if (screenLock != null) lockServiceOn else null,
            neonTimings = if (page == SettingsPage.About) icons?.timings?.summary(neonStyle = true) else null,
            pixelTimings = if (page == SettingsPage.About) icons?.timings?.summary(neonStyle = false) else null,
            notificationAccess = notificationAccess,
            restrictedSettings = restrictedSettings,
            usageAccess = if (appUsage != null) usageAccess else null,
            usageToday = usageToday,
            calendars = if (calendarSource != null) calendars else null,
            calendarDenied = calendarAndContacts.calendarDenied,
            calendarAccess = calendarAndContacts.calendarAccess,
            contactsDenied = calendarAndContacts.contactsDenied,
            contactsAccess = calendarAndContacts.contactsAccess,
            widget = widgetSlot?.ui,
            coffee = coffee.ui(shopState),
            query = query,
            focusUntil = focusUntil,
            isDefaultHome = isDefaultHome,
            openGroup = openGroup,
            focusGroupName = groupEditing.focusName,
            openCartridge = openCartridge,
            focusCartridgeName = cartridgeEditing.focusName,
            cartridgeFileMessage = cartridgeFiles.message,
            cartridgeShare = shareChoice.ui(openCartridge?.id),
            cartridgePreview = previewUi,
            cartridgeNfc = tagWriting.ui,
            cartridgeWifi = cartridgeWifi.ui.takeIf { wifiSource != null },
            cartridgePlace = cartridgePlace?.ui?.copy(location = cartridgeWifi.ui),
            groupSuggestions = groupSuggestions,
            week = week,
            shelf = finds?.shelf,
            today = today,
            worldPreview = worldPreview?.let { name -> Backdrop.entries.firstOrNull { it.name == name } },
        )

    val asking =
        access.disclosure != null || cartridgeEditing.deleting != null || advancedReset.asking ||
            groupEditing.deleting != null || backup.pending != null
    Box(modifier) {
        SettingsScreen(
            page = page,
            state = state,
            pages = pages,
            onAction = { action ->
                when (action) {
                    is SettingsAction.Navigate -> {
                        if (access.disclosure != null) {
                            // Back while an access is explained is "No, thanks": the page under it stays and
                            // nothing opens (#100, #75).
                            access.answer(agreed = false)
                        } else if (cartridgeEditing.deleting != null) {
                            // And "Keep" while deleting a cartridge asks (#102).
                            cartridgeEditing.keep()
                        } else if (advancedReset.asking) {
                            // Back while the reset asks is "Cancel" (#110).
                            advancedReset.cancel()
                        } else if (groupEditing.deleting != null) {
                            // And "Keep" while deleting a group asks (#91).
                            groupEditing.keep()
                        } else if (page == SettingsPage.GroupEditor) {
                            // Leaving the editor stores the name typed last; back from one opened on home goes there.
                            groupEditing.leaveEditor()
                            if (groupFromHome && action.page == SettingsPage.GroupEditor.parent) {
                                onDone()
                            } else {
                                page = action.page
                            }
                        } else {
                            // A new cartridge's name takes the keyboard only once: not again back from its tag's page.
                            if (page == SettingsPage.CartridgeEditor) cartridgeEditing.leaveEditor()
                            // What an export or import said belongs to the page it was done on (#335).
                            cartridgeFiles.message = null
                            // Back from a cartridge file's preview adds nothing (#336).
                            if (page == SettingsPage.CartridgePreview) cartridgePreview.close()
                            page = action.page
                            background.leave()
                            worldPreview = null
                        }
                    }

                    is SettingsAction.Search -> {
                        query = action.query
                    }

                    is SettingsAction.PreviewWorld -> {
                        worldPreview = action.backdrop?.name
                    }

                    is SettingsAction.EditAppIcon -> {
                        iconApp = action.app.key.id
                        page = SettingsPage.AppIconEditor
                    }

                    is SettingsAction.ChooseGesture -> {
                        chosenGesture = action.gesture.name
                        page = SettingsPage.GestureChoice
                    }

                    is SettingsAction.Update -> {
                        onUpdate(action.change)
                    }

                    SettingsAction.PickBackground -> {
                        background.picking()
                        backgroundPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }

                    is SettingsAction.SetWallpaper -> {
                        background.setWallpaper(scope) { SkyWallpaper.set(context, style, action.target) }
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

                    SettingsAction.OpenLegalNotice -> {
                        context.openWebPage(LEGAL_NOTICE_URL)
                    }

                    SettingsAction.OpenCoffee -> {
                        coffee.open(context::openWebPage) { page = SettingsPage.Coffee }
                    }

                    is SettingsAction.BuyCoffee -> {
                        coffee.buy(activity, action.coffee)
                    }

                    SettingsAction.ExportSettings -> {
                        backup.export()
                    }

                    SettingsAction.ImportSettings -> {
                        backup.import()
                    }

                    SettingsAction.ExportToDrive -> {
                        backup.export(toDrive = true)
                    }

                    SettingsAction.ImportFromDrive -> {
                        backup.import(fromDrive = true)
                    }

                    is SettingsAction.AddWidget -> {
                        widgetSlot?.add(action.provider)
                    }

                    SettingsAction.SetUpWidgetAgain -> {
                        widgetSlot?.setUpAgain()
                    }

                    SettingsAction.RemoveWidget -> {
                        widgetSlot?.remove()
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
                            access.ask(Disclosure.NotificationAccess)
                        } else {
                            appNotifications?.let { context.openNotificationAccess(it) }
                        }
                    }

                    SettingsAction.OpenAppInfo -> {
                        context.startFirstAvailable(
                            Intent(
                                AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    }

                    is SettingsAction.SetNotificationDots -> {
                        onUpdate { it.copy(notifications = it.notifications.copy(dots = action.on)) }
                        if (action.on && notificationAccess == NotificationAccess.NotGranted) {
                            access.ask(Disclosure.NotificationAccess, by = AccessSwitch.NotificationDots)
                        }
                    }

                    is SettingsAction.SetMediaControls -> {
                        onUpdate { it.copy(notifications = it.notifications.copy(media = action.on)) }
                        // Off and on again is the way back for controls swiped aside by accident (#103).
                        if (action.on) mediaPlayback?.show()
                        if (action.on && notificationAccess == NotificationAccess.NotGranted) {
                            access.ask(Disclosure.NotificationAccess, by = AccessSwitch.MediaControls)
                        }
                    }

                    is SettingsAction.SetTimeLimits -> {
                        onUpdate { it.copy(timeLimits = it.timeLimits.copy(enabled = action.on)) }
                        if (action.on && appUsage != null && !usageAccess) {
                            access.ask(Disclosure.UsageAccess, by = AccessSwitch.TimeLimits)
                        }
                    }

                    SettingsAction.OpenUsageAccess -> {
                        // Allowed already, to take it back: nothing to ask.
                        if (usageAccess) {
                            appUsage?.let { context.openUsageAccess(it) }
                        } else if (appUsage != null) {
                            access.ask(Disclosure.UsageAccess)
                        }
                    }

                    // The pixel world (#101) asks with what it reads itself, the rest is the time limits' way.
                    is SettingsAction.SetWorldHabits -> {
                        onUpdate { it.copy(world = it.world.copy(habits = action.on)) }
                        if (action.on && appUsage != null && !usageAccess) {
                            access.ask(Disclosure.WorldUsageAccess, by = AccessSwitch.WorldHabits)
                        }
                    }

                    SettingsAction.OpenWorldUsageAccess -> {
                        if (usageAccess) {
                            appUsage?.let { context.openUsageAccess(it) }
                        } else if (appUsage != null) {
                            access.ask(Disclosure.WorldUsageAccess)
                        }
                    }

                    SettingsAction.TurnOnLockService -> {
                        if (screenLock != null) access.ask(Disclosure.LockService)
                    }

                    SettingsAction.RunSetup -> {
                        onRunSetup?.invoke()
                    }

                    SettingsAction.MakeHomeApp -> {
                        homeApp?.let { homeRequest.launchFirst(it.nextRequests(homeRefused)) }
                    }

                    // Back here, the page shows which home app it is now.
                    SettingsAction.UseAnotherHomeApp -> {
                        homeApp?.let { homeRequest.launchFirst(it.changeIntents()) }
                    }

                    SettingsAction.ResetAdvanced -> {
                        advancedReset.ask()
                    }

                    SettingsAction.NewCartridge, SettingsAction.SaveCompleteState -> {
                        // "Cartridge 1", or the first number no cartridge is called by yet.
                        val name =
                            CartridgeEditing.newName(current.cartridges) {
                                resources.getString(R.string.cartridges_new_name, it)
                            }
                        val id = Cartridge.newId()
                        val parts =
                            if (action == SettingsAction.SaveCompleteState) {
                                CartridgePart.entries.toSet()
                            } else {
                                CartridgeSwitch.NEW_PARTS
                            }
                        switchCartridge { s, now, zone -> CartridgeSwitch.create(s, id, name, parts, now, zone) }
                        cartridgeEditing.made(id)
                        page = SettingsPage.CartridgeEditor
                    }

                    is SettingsAction.OpenCartridge -> {
                        cartridgeFiles.message = null
                        cartridgeEditing.open(action.id)
                        page = SettingsPage.CartridgeEditor
                    }

                    is SettingsAction.ExportCartridge -> {
                        current.cartridges.cartridge(action.id)?.let(cartridgeFiles::export)
                    }

                    SettingsAction.ExportAllCartridges -> {
                        cartridgeFiles.export(null)
                    }

                    SettingsAction.ImportCartridges -> {
                        cartridgeFiles.import()
                    }

                    is SettingsAction.ShareCartridge -> {
                        cartridgeFiles.message = null
                        shareChoice.start(current, action.id)
                        page = SettingsPage.CartridgeShare
                    }

                    is SettingsAction.SetShareItem -> {
                        shareChoice.set(action.item, action.on)
                    }

                    SettingsAction.SendCartridge -> {
                        shareChoice.cartridgeId?.let { id ->
                            val items = shareChoice.items
                            scope.launch {
                                // As it is now, like an export (#234).
                                val now = settings.first()
                                val shared =
                                    context.shareCartridge(now, id, items, customIcons, backgrounds, ioDispatcher)
                                if (!shared) shareChoice.failed = true
                            }
                        }
                    }

                    SettingsAction.AddPreviewedCartridges -> {
                        cartridgePreview.archive?.let { archive ->
                            // Closed at once: a second tap adds nothing more.
                            cartridgePreview.close()
                            page = SettingsPage.Cartridges
                            scope.launch {
                                // To the end, also when a rotation or Back takes the screen away meanwhile.
                                withContext(NonCancellable) {
                                    cartridgeFiles.message =
                                        addCartridges(
                                            archive,
                                            settings,
                                            installedApps,
                                            customIcons,
                                            backgrounds,
                                            ioDispatcher,
                                            onUpdate,
                                        )
                                }
                            }
                        }
                    }

                    SettingsAction.CancelCartridgePreview -> {
                        cartridgePreview.close()
                        page = SettingsPage.Cartridges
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
                        cartridgeEditing.askDelete(action.id)
                    }

                    SettingsAction.OpenNfcSettings -> {
                        // Some phones have no page of NFC's own: then the one it is on.
                        cartridgeTags?.let {
                            context.startFirstAvailable(
                                it.settingsIntent(),
                                Intent(AndroidSettings.ACTION_WIRELESS_SETTINGS),
                            )
                        }
                    }

                    SettingsAction.AllowNfcTags -> {
                        // Some phones have no page for it: then NFC's own, or the one NFC is on.
                        cartridgeTags?.let { tags ->
                            tags.allowIntent()?.let {
                                context.startFirstAvailable(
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
                        context.startFirstAvailable(Intent(AndroidSettings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }

                    is SettingsAction.StartFocus -> {
                        val now = clock?.instant() ?: Instant.now()
                        onUpdate { it.copy(focus = FocusMode.start(it.focus, now, action.minutes)) }
                    }

                    SettingsAction.NewGroup -> {
                        makeGroup(emptyList())
                    }

                    is SettingsAction.OpenGroup -> {
                        groupEditing.open(action.id)
                        page = SettingsPage.GroupEditor
                    }

                    is SettingsAction.GroupName -> {
                        groupEditing.type(action.id, action.name)
                    }

                    is SettingsAction.DeleteGroup -> {
                        groupEditing.askDelete(action.id)
                    }

                    is SettingsAction.OpenReport -> {
                        scope.launch { crashReports.open(action.id) }
                    }

                    SettingsAction.CloseReport -> {
                        crashReports.close()
                    }

                    is SettingsAction.ShareWeek -> {
                        scope.launch { context.shareWeek(action.picture, ioDispatcher) }
                    }

                    is SettingsAction.ShareReport -> {
                        context.shareCrashReport(action.report.text)
                    }

                    is SettingsAction.DeleteReport -> {
                        scope.launch { crashReports.delete(action.id) }
                    }

                    SettingsAction.DeleteAllReports -> {
                        scope.launch { crashReports.deleteAll() }
                    }
                }
            },
            // While a question shows, it is all TalkBack and Switch Access find: the page is only its backdrop (#277).
            modifier = if (asking) Modifier.clearAndSetSemantics {} else Modifier,
        )
        access.disclosure?.let { shown ->
            // "Agree" keeps a feature switched on: if Android then refuses (a restricted setting), home and its page
            // show how to allow the access later. "No, thanks" turns it off again (#240).
            DisclosureDialog(
                disclosure = shown,
                onAgree = {
                    access.answer(agreed = true)
                    when (shown) {
                        Disclosure.LockService -> screenLock?.let { context.startFirstAvailable(it.settingsIntent()) }
                        Disclosure.NotificationAccess -> appNotifications?.let { context.openNotificationAccess(it) }
                        Disclosure.UsageAccess, Disclosure.WorldUsageAccess -> appUsage?.let(context::openUsageAccess)
                        Disclosure.CartridgeWifi -> cartridgeWifi.agreed()
                    }
                },
                onDecline = { access.answer(agreed = false) },
            )
        }
        cartridgeEditing.deleting?.let(current.cartridges::cartridge)?.let { cartridge ->
            ConfirmDialog(
                title = stringResource(R.string.cartridge_delete_title, cartridge.label),
                text = stringResource(R.string.cartridge_delete_text),
                confirm = stringResource(R.string.cartridge_delete_confirm),
                cancel = stringResource(R.string.cartridge_delete_cancel),
                onConfirm = {
                    cartridgeEditing.keep()
                    switchCartridge { s, now, zone -> CartridgeSwitch.delete(s, cartridge.id, now, zone) }
                    page = SettingsPage.Cartridges
                },
                onCancel = cartridgeEditing::keep,
            )
        }
        if (advancedReset.asking) {
            ConfirmDialog(
                title = stringResource(R.string.advanced_reset_title),
                text = stringResource(R.string.advanced_reset_text),
                confirm = stringResource(R.string.advanced_reset_confirm),
                cancel = stringResource(R.string.advanced_reset_cancel),
                onConfirm = advancedReset::confirm,
                onCancel = advancedReset::cancel,
            )
        }
        groupEditing.deleting?.let { id -> current.groups.group(id) }?.let { group ->
            ConfirmDialog(
                title = stringResource(R.string.group_delete_title, group.shownName),
                text = stringResource(R.string.group_delete_text),
                confirm = stringResource(R.string.group_delete_confirm),
                cancel = stringResource(R.string.group_delete_cancel),
                onConfirm = {
                    groupEditing.delete(group)
                    leaveGroup()
                },
                onCancel = groupEditing::keep,
            )
        }
        ImportConfirmDialog(backup, current, customIcons, ioDispatcher, onUpdate, onIconsChanged)
    }
}

/** How long typing a group's name pauses before it is stored (#91). */
private const val GROUP_NAME_DELAY_MILLIS = 400L

private const val OPEN_METEO_URL = "https://open-meteo.com/"
private const val SOURCE_URL = "https://github.com/nobuddyorg/PixelBuddy"
private const val PRIVACY_URL = "$SOURCE_URL/blob/main/PRIVACY.md"
private const val LEGAL_NOTICE_URL = "https://nobuddy.org/about"

/** Bundled by the design system together with the font. */
private const val FONT_LICENSE_ASSET = "licenses/departure_mono_OFL.txt"

/** Imports the picture at [uri] into [store], reading it once; anything that goes wrong means unreadable. */
private fun Context.importIcon(
    store: CustomIconStore?,
    uri: Uri,
): CustomIconStore.ImportResult {
    if (store == null) return CustomIconStore.ImportResult.Unreadable
    return try {
        contentResolver.openForeignInput(uri)?.use(store::import) ?: CustomIconStore.ImportResult.Unreadable
    } catch (_: IOException) {
        CustomIconStore.ImportResult.Unreadable
    }
}

/**
 * The drawable [name] of the icon [pack] kept like a picked picture (#267), so it stays the app's icon whatever
 * happens to the pack. Drawn for the densest screens: the store keeps it at its own size.
 */
private fun importPackIcon(
    packs: IconPackSource?,
    store: CustomIconStore?,
    pack: String,
    name: String,
): CustomIconStore.ImportResult {
    if (packs == null || store == null) return CustomIconStore.ImportResult.Unreadable
    val picture =
        packs.picture(pack, name, DisplayMetrics.DENSITY_XXXHIGH, CustomIconStore.SIZE)
            ?: return CustomIconStore.ImportResult.Unreadable
    return store.import(picture).also { picture.recycle() }
}

private fun Context.readAsset(path: String): String? =
    try {
        assets.open(path).bufferedReader().use { it.readText() }
    } catch (_: IOException) {
        null
    }

private fun Context.openWebPage(url: String) {
    // No browser: nothing to open.
    startFirstAvailable(Intent(Intent.ACTION_VIEW, url.toUri()))
}

/** Android's page for PixelBuddy's notification access, or else the list of all apps with it (some phones, #100). */
private fun Context.openNotificationAccess(notifications: AppNotifications) =
    startFirstAvailable(
        notifications.settingsIntent(),
        Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
    )

/** Android's usage access page for PixelBuddy, or else the list of all apps with it (#97, like #100). */
private fun Context.openUsageAccess(usage: AppUsage) =
    startFirstAvailable(usage.settingsIntent(), Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS))

/** Opens the system share sheet. Only ever called from the user's tap on "Share". */
private fun Context.shareCrashReport(text: String) {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.crash_report_title))
            .putExtra(Intent.EXTRA_TEXT, text)
    startFirstAvailable(Intent.createChooser(send, getString(R.string.crash_report_share_title)))
}

/**
 * Hands the week in skies (#199) to Android's share sheet as a PNG: written into the cache's shared folder, which only
 * the app the user picks may read, and replaced by the next one. Only ever called from the user's tap on "Share".
 */
private suspend fun Context.shareWeek(
    picture: ImageBitmap,
    ioDispatcher: CoroutineDispatcher,
) {
    val file =
        withContext(ioDispatcher) {
            val bitmap = picture.asAndroidBitmap()
            // A picture drawn by the GPU can't be read pixel by pixel: a copy in memory can.
            val readable =
                if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
            try {
                File(cacheDir, SHARED_DIR).apply { mkdirs() }.resolve(WEEK_PICTURE).also { file ->
                    file.outputStream().use { readable.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
                }
            } catch (_: IOException) {
                // E.g. the storage is full: nothing to share (#242).
                null
            }
        } ?: return
    val uri = FileProvider.getUriForFile(this, "$packageName$SHARE_AUTHORITY", file)
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // So the share sheet's preview may read it too.
    send.clipData = ClipData.newRawUri(null, uri)
    startFirstAvailable(Intent.createChooser(send, getString(R.string.world_week_share_title)))
}

/** The cache folder the app's FileProvider shares from (res/xml/share_paths.xml, with the provider in this module's manifest), and its authority. */
internal const val SHARED_DIR = "shared"
internal const val SHARE_AUTHORITY = ".share"
private const val WEEK_PICTURE = "week-in-skies.png"

/** Ignored for PNG, which is lossless. */
private const val PNG_QUALITY = 100

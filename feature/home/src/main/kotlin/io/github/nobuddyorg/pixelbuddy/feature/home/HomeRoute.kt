package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteRef
import io.github.nobuddyorg.pixelbuddy.core.data.apps.FavoriteShortcut
import io.github.nobuddyorg.pixelbuddy.core.data.apps.HomeApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LaunchResult
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LauncherApp
import io.github.nobuddyorg.pixelbuddy.core.data.apps.MostUsedApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.WorkApps
import io.github.nobuddyorg.pixelbuddy.core.data.apps.WorkAppsSwitch
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarEvent
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.CalendarSource
import io.github.nobuddyorg.pixelbuddy.core.data.calendar.nextEvent
import io.github.nobuddyorg.pixelbuddy.core.data.cartridges.CartridgeSlot
import io.github.nobuddyorg.pixelbuddy.core.data.contacts.ContactSource
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusMode
import io.github.nobuddyorg.pixelbuddy.core.data.focus.FocusText
import io.github.nobuddyorg.pixelbuddy.core.data.home.HomeAppAccess
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconRepository
import io.github.nobuddyorg.pixelbuddy.core.data.lock.ScreenLock
import io.github.nobuddyorg.pixelbuddy.core.data.media.MediaPlayback
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotification
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.AppNotifications
import io.github.nobuddyorg.pixelbuddy.core.data.notifications.forDots
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Appearance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CalendarSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.CartridgeSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.ClockPosition
import io.github.nobuddyorg.pixelbuddy.core.data.settings.FocusBehavior
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconStyles
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LastAppPlacement
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LaunchPauseSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.LimitAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSide
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.TimeLimitSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WeatherSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WidgetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.widgets.HomeWidgets
import io.github.nobuddyorg.pixelbuddy.core.data.world.Finds
import io.github.nobuddyorg.pixelbuddy.core.data.world.PetFinds
import io.github.nobuddyorg.pixelbuddy.core.data.world.SkyWeek
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelSymbol
import io.github.nobuddyorg.pixelbuddy.core.rail.railOptions
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherCondition
import io.github.nobuddyorg.pixelbuddy.core.weather.WeatherRepository
import io.github.nobuddyorg.pixelbuddy.core.weather.isFahrenheit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.startFirstAvailable as startFirstThatWorks

/**
 * Home with state. Apps, settings, time and battery are only observed while home is visible (no background
 * work). Menu actions change the [settings] or open system screens. Every app home opens goes through one gate
 * ([HomeLauncher], #253): focus mode (#95) keeps the apps it pauses shut or asks first, then an app whose daily time
 * is up asks first, if so chosen (#97), then the pause shows before apps that have one (#98); also its shortcuts, its
 * notification opened from its menu, and a search handed to it from the search (its "Search … for" line, the web search: #231). Taps on the
 * clock, the date, the next event and the battery, the map search and contact hits open whatever app takes them, which
 * need not be one of home's, so they aren't gated. Notifications opened in Android's notification shade don't pass through home, so they open at once.
 * Whether a focus is on is worked out from its settings at every minute tick while home shows, nothing runs in
 * between. An app that really opened at the end of the gate counts for the most used apps in the search, if they are
 * on; one kept shut or called off at a question or the pause doesn't. While the pixel world reacts to the day (#101),
 * home reads the recent use of the phone when it shows and every few minutes while it does, and turns it, a focus, a
 * limit that is near, an app let go at the pause and, if chosen, the notifications with a dot into the day on the sky,
 * and into the mood of the pixel pet (#94), which lives in the pixel world and shows only while that is on. If chosen,
 * a tap on empty sky shows "Your day", the numbers of that same read, nothing more.
 */
@Composable
fun HomeRoute(
    repository: AppRepository,
    settings: SettingsRepository,
    icons: IconRepository,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** Changes whenever Home is pressed on home: back to the favorites. */
    resetKey: Int = 0,
    /** Weather for the info line; null leaves it out. */
    weather: WeatherRepository? = null,
    /** Clock, sizes and gaps (#110); colours and text size come from the theme. */
    appearance: Appearance = Appearance(),
    /** Opens the editor for an app's own icon (#14). */
    onEditIcon: (LauncherApp) -> Unit = {},
    /** Opens the editor of a group (#91), by its id: a long press on it in the list. */
    onEditGroup: (String) -> Unit = {},
    /** Opens the editor of a new group that holds [LauncherApp] (#91), from its menu: there it gets its name. */
    onNewGroup: (LauncherApp) -> Unit = {},
    /** Locks the screen for the lock gesture (#16); without it, that gesture does nothing. */
    screenLock: ScreenLock? = null,
    /**
     * Notifications for the dots (#24), only read while they are turned on; also whether the access is there, for
     * the hint under the date while a feature needs it (#100).
     */
    appNotifications: AppNotifications? = null,
    /**
     * Opens the settings at a page: the one of what was long-pressed (the clock, the weather, the next event, the
     * media controls, #105), or the page of the feature whose access the hint says is missing (#100, #97).
     */
    onOpenSettingsAt: (HomeSettingsPage) -> Unit = { onOpenSettings() },
    /** The playing media (#25), only read while the controls are turned on. */
    mediaPlayback: MediaPlayback? = null,
    /** The phone's calendar for the next event (#27), only read while it is turned on. */
    calendarSource: CalendarSource? = null,
    /** The widget slot (#26). */
    homeWidgets: HomeWidgets? = null,
    /** Contacts for the search (#69), only read while that is turned on. */
    contactSource: ContactSource? = null,
    /**
     * How long apps were used today, for the time limits (#97), and the recent use of the phone for the pixel world
     * (#101); each only read while it is on.
     */
    appUsage: AppUsage? = null,
    /**
     * Counts the apps home opens, for the most used apps in the search while nothing is typed; only while they are on.
     * Null leaves them out: the search then lists every app.
     */
    mostUsed: MostUsedApps? = null,
    /** Whether PixelBuddy is the home app; while it isn't, home offers to become it ([rememberHomeAppOffer]). */
    homeApp: HomeAppAccess? = null,
    /**
     * Cartridges (#102): the slot under the date while there are any, to put one in or eject it; also what a focus held
     * back goes in once it has ended, and, while home is on screen, the Wi-Fi or a place puts cartridges in. Null leaves
     * them out.
     */
    cartridgeSlot: CartridgeSlot? = null,
    /**
     * The week in skies (#199): each read of the day while the sky reacts counts for today's small sky, if it is on.
     * Null leaves it out.
     */
    skyWeek: SkyWeek? = null,
    /**
     * What the pixel pet found after calm nights (#200): once a morning while home shows the pet, the night before is
     * looked at, and a find waits next to it until it is tapped. Null leaves them out.
     */
    petFinds: PetFinds? = null,
    /** Turns work apps off and on from a work app's menu (#268); null leaves that out. */
    workApps: WorkApps? = null,
    /** The time and its zone, for tests; null for the phone's, read anew at every minute tick. */
    clock: Clock? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val home by repository.home.collectAsStateWithLifecycle(initialValue = HomeApps())
    val iconStyles by settings.iconStyles.collectAsStateWithLifecycle(initialValue = IconStyles())
    val storedGestures by settings.gestures.collectAsStateWithLifecycle(initialValue = Gestures())
    val gestures = if (screenLock != null) storedGestures else storedGestures.withoutLockService()
    val notificationSettings by settings.notifications.collectAsStateWithLifecycle(
        initialValue = NotificationSettings(),
    )
    val noNotifications = remember { MutableStateFlow(emptyList<AppNotification>()) }
    val notificationSource = appNotifications?.active?.takeIf { notificationSettings.dots } ?: noNotifications
    val activeNotifications by notificationSource.collectAsStateWithLifecycle()
    val notifications =
        remember(activeNotifications, notificationSettings) { activeNotifications.forDots(notificationSettings) }
    val accessHint by rememberAccessHint(appNotifications, notificationSettings)
    val writeFailed by settings.writeFailed.collectAsStateWithLifecycle()
    val mediaSource =
        remember(mediaPlayback, notificationSettings.media) {
            mediaPlayback?.takeIf { notificationSettings.media }?.nowPlaying() ?: flowOf(null)
        }
    val nowPlaying by mediaSource.collectAsStateWithLifecycle(initialValue = null)
    val calendarSettings by settings.calendar.collectAsStateWithLifecycle(initialValue = CalendarSettings())
    val events by rememberCalendarEvents(calendarSource?.takeIf { calendarSettings.enabled })
    val widgetSettings by settings.widget.collectAsStateWithLifecycle(initialValue = WidgetSettings())
    val widgetChanges = remember(homeWidgets) { homeWidgets?.changes ?: MutableStateFlow(0) }
    val widgetGeneration by widgetChanges.collectAsStateWithLifecycle()
    val widgetId = widgetSettings.id
    // Hidden while the widget's app is gone (uninstalled, disabled); it comes back when the app does.
    val widgetHeights =
        remember(homeWidgets, widgetId, widgetGeneration) { widgetId?.let { homeWidgets?.heights(it) } }
    val artStyle = iconStyles.default
    // Pixelated again for new art, also when it arrives after the title or another app plays the same song (#150),
    // not for a play or pause: the same metadata keeps the same bitmap.
    val picture = nowPlaying?.art
    val art by produceState<ImageBitmap?>(null, nowPlaying?.packageName, picture, artStyle) {
        value = picture?.let { icons.pixelate(it, artStyle).asImageBitmap() }
    }

    // Null until the stored settings are read, so no request goes out for the defaults first.
    val storedWeather by settings.weather.collectAsStateWithLifecycle(initialValue = null)
    val weatherSettings = storedWeather ?: WeatherSettings()
    val reports = remember(weather) { weather?.report ?: MutableStateFlow(null) }
    val report by reports.collectAsStateWithLifecycle()
    if (weather != null && storedWeather != null) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        // Whenever home becomes visible, or weather is switched on or moved; the repository decides if it's due.
        LaunchedEffect(
            weather,
            lifecycle,
            weatherSettings.enabled,
            weatherSettings.place,
            weatherSettings.approximateLocation,
        ) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { weather.refreshIfStale() }
        }
    }
    val tapApp = weatherSettings.tapApp?.let { key -> home.apps.firstOrNull { it.app.key == key }?.app }
    val launchPause by settings.launchPause.collectAsStateWithLifecycle(initialValue = LaunchPauseSettings())
    val limitSettings by settings.timeLimits.collectAsStateWithLifecycle(initialValue = TimeLimitSettings())
    val limits by rememberLimits(appUsage, limitSettings)

    // The minute, for the header and focus mode (#95): only read there, so a new minute doesn't recompose home.
    val now = rememberCurrentTime(clock)
    val zone = { clock?.zone ?: ZoneId.systemDefault() }
    val system24Hour by rememberIs24Hour()
    val is24Hour = appearance.clockFormat.is24Hour(system24Hour)
    val locale = LocalConfiguration.current.locales[0]
    // Null until they are read, so apps a focus pauses never flash up first.
    val focusSettings by settings.focus.collectAsStateWithLifecycle(initialValue = null)
    // Changes only when a focus starts or ends, not every minute.
    val focus by remember(now, clock) {
        derivedStateOf { focusSettings?.let { FocusMode.at(it, now.value.toInstant(), zone()) } }
    }
    val focusApps = focusSettings?.apps.orEmpty()
    val hides = focus != null && focusSettings?.behavior == FocusBehavior.Hide
    // Hidden by a focus, they are nowhere on home; greyed out or asking first, they stay in place.
    val shown =
        remember(home, hides, focusApps, focusSettings == null) {
            when {
                focusSettings == null -> HomeApps()
                hides -> home.without(focusApps)
                else -> home
            }
        }
    // Home is up once it shows the apps: Android and the startup benchmark take this as the start's end (its time to
    // full display), as the first frame is only the theme's background while the settings are read.
    ReportDrawnWhen { shown.apps.isNotEmpty() }
    val paused = if (focus != null && !hides) focusApps else emptySet()
    // What the gate reads and how its words are put, as of this composition, for the launcher made only once below.
    val gateInputs =
        rememberUpdatedState(
            GateInputs(
                focus,
                focusApps,
                focusSettings?.behavior,
                limits.states,
                limitSettings.atLimit,
                launchPause.apps,
            ),
        )
    val untilText =
        rememberUpdatedState { until: Instant ->
            FocusText.until(until, now.value.toInstant(), zone(), is24Hour, locale)
        }
    val say =
        rememberUpdatedState { message: LaunchMessage ->
            val text =
                when (message) {
                    is LaunchMessage.FocusPaused -> {
                        val until = untilText.value(message.until)
                        resources.getString(R.string.home_focus_paused_toast, message.app.label, until)
                    }

                    is LaunchMessage.Failed -> {
                        resources.getString(R.string.home_launch_failed, message.label)
                    }
                }
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    // Every app home opens goes through it (#253): the pause, the focus's and the time limit's questions. Home (a new
    // resetKey) starts a new one, so they end like any other view, in the same frame.
    val launcher =
        remember(scope, repository, settings, mostUsed, clock, resetKey) {
            HomeLauncher(
                scope = scope,
                inputs = { gateInputs.value },
                untilText = { untilText.value(it) },
                onMessage = { say.value(it) },
                launchShortcut = { repository.launch(it) },
                record = mostUsed?.let { counts -> counts::record },
                countsOn = { settings.gestures.first().searchMostUsed },
                now = { clock?.instant() ?: Instant.now() },
            )
        }
    // Opened anyway from the search, the app ends it like any other that starts.
    var closeSearch by remember { mutableIntStateOf(0) }
    // Here, not in the header, which leaves while the search covers home: "Not now" outlasts a search.
    val homeAppOffer = homeApp?.let { rememberHomeAppOffer(it, resetKey) }
    val cartridges by settings.cartridges.collectAsStateWithLifecycle(initialValue = CartridgeSettings())
    val cartridgeChoices =
        remember(cartridges.list) { cartridges.cartridges.map { CartridgeChoice(it.id, it.label) } }
    // The list a gesture opens (#102); Home closes it, like any other view.
    var cartridgeList by remember(resetKey) { mutableStateOf(false) }
    if (cartridgeSlot != null) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        // Each time home shows, and once a focus has ended while it does (#95): what it held back of a cartridge goes
        // in, or the usual comes back. Not only when home sees a focus end: one can start and end while it is away.
        // And only while it shows, a cartridge's Wi-Fi or place puts it in: nothing follows the Wi-Fi once home is away,
        // and where the phone is is looked at once, as home shows.
        LaunchedEffect(cartridgeSlot, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { cartridgeSlot.watch() }
                snapshotFlow { focus == null }.filter { it }.collect { cartridgeSlot.settle() }
            }
        }
    }

    // The calm world (#101): one state for the sky and the pet, from the recent use while home is visible.
    val world by settings.world.collectAsStateWithLifecycle(initialValue = null)
    val pet by settings.pet.collectAsStateWithLifecycle(initialValue = PetSettings())
    val phoneUse by rememberPhoneUse(appUsage, world?.reacts == true, clock)
    // An app let go at the pause (#98) clears the sky a little for a while; in memory only.
    var mindfulAt by remember { mutableStateOf<Instant?>(null) }
    val limitNear = limits.states.values.any { it.low && !it.reached }
    val dots = notifications.size.takeIf { notificationSettings.dots }
    // A new minute moves the half hour along, but only a new state recomposes home.
    val dizzyAfter = pet.dizzyAfter
    val worldState by remember(world, phoneUse, focus != null, limitNear, mindfulAt, dots, clock, dizzyAfter) {
        derivedStateOf {
            val tick = now.value.toInstant()
            homeWorld(world, phoneUse, tick, focus != null, limitNear, mindfulAt, dots, zone(), dizzyAfter)
        }
    }
    // The week in skies (#199): each new read counts once for today's small sky, as the world was at that read.
    val keepsWeek = world?.keepsWeek == true
    if (skyWeek != null && keepsWeek) {
        val read = phoneUse
        LaunchedEffect(skyWeek, read) {
            val use = read ?: return@LaunchedEffect
            val state = homeWorld(world, use, use.to, focus != null, limitNear, mindfulAt, dots, zone())
            if (state != null) skyWeek.record(state, use.to, zone())
        }
    }
    // The pet's finds (#200): from six in the morning, the night before is looked at once, while home shows the pet.
    val finding = petFinds != null && world?.let(pet::findsIn) == true
    val finds by remember(petFinds, finding) { petFinds?.finds?.takeIf { finding } ?: flowOf(null) }
        .collectAsStateWithLifecycle(initialValue = null)
    if (petFinds != null && finding) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val morning by remember(clock) {
            derivedStateOf { now.value.let { it.toLocalDate() to !it.toLocalTime().isBefore(Finds.MORNING) } }
        }
        val snows = weatherSettings.enabled && report?.condition == WeatherCondition.Snow
        LaunchedEffect(petFinds, lifecycle, morning, snows) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                petFinds.lookAtNight(now.value.withZoneSameInstant(zone()), snows) { from, until ->
                    appUsage?.phoneUse(from, until)
                }
            }
        }
    }
    val waitingFind = finds?.waitingKind
    // "Your day" on a tap on empty sky, if chosen (#101): what the sky is drawn from; Home ends it.
    var dayOpen by remember(resetKey) { mutableStateOf(false) }
    val details = world?.takeIf { it.showsDetails }

    /**
     * The app of home's list in the main profile with [packageName], to gate a search handed to it (#231); of several
     * (an app with more than one icon), one the gate would hold, a paused one first. Also one a focus hides (#95): it
     * stays shut too, and home says until when. Null for none, or no package.
     */
    fun gatedApp(packageName: String?): LauncherApp? {
        if (packageName == null) return null
        val candidates =
            (home.apps + home.hidden).map { it.app }.filter { it.isMainProfile && it.key.packageName == packageName }
        return candidates.firstOrNull { it.key in focusApps || it.key in launchPause.apps || it.key in limits.states }
            ?: candidates.firstOrNull()
    }

    fun toast(
        message: Int,
        app: LauncherApp,
        vararg more: Any,
    ) = Toast.makeText(context, resources.getString(message, app.label, *more), Toast.LENGTH_SHORT).show()

    val endFocus: () -> Unit = {
        scope.launch {
            val ended = clock?.instant() ?: Instant.now()
            settings.updateFocus { FocusMode.endEarly(it, ended, zone()) }
        }
    }
    // A gesture's focus (#382) asks before it ends one, like the countdown; Home closes that.
    var endingFocus by remember(resetKey) { mutableStateOf(false) }

    fun tell(
        message: Int,
        vararg args: Any,
    ) = Toast.makeText(context, resources.getString(message, *args), Toast.LENGTH_LONG).show()
    val act: (GestureAction) -> Unit = { action ->
        when (action) {
            GestureAction.Recents -> {
                if (screenLock?.openRecents() != true) tell(R.string.home_recents_needs_service)
            }

            GestureAction.Flashlight -> {
                context.toggleFlashlight { tell(R.string.home_flashlight_unavailable) }
            }

            GestureAction.PlayPause -> {
                context.pressMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }

            GestureAction.NextTrack -> {
                context.pressMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            }

            GestureAction.Volume -> {
                context.showVolume()
            }

            GestureAction.Internet -> {
                context.openInternetPanel()
            }

            GestureAction.Focus -> {
                when {
                    focus != null -> {
                        endingFocus = true
                    }

                    // Nothing to pause yet: where the apps are chosen.
                    focusApps.isEmpty() -> {
                        onOpenSettingsAt(HomeSettingsPage.Focus)
                    }

                    else -> {
                        scope.launch {
                            val start = clock?.instant() ?: Instant.now()
                            settings.updateFocus { FocusMode.start(it, start, it.minutes) }
                        }
                    }
                }
            }

            GestureAction.NextCartridge -> {
                if (cartridges.cartridges.isEmpty()) {
                    onOpenSettingsAt(HomeSettingsPage.Cartridges)
                } else if (cartridgeSlot != null) {
                    scope.launch {
                        val loaded = cartridgeSlot.next()
                        when {
                            // The slot says it itself where it shows.
                            cartridges.showsSlot -> Unit

                            loaded != null -> tell(R.string.home_cartridge_now, loaded.label)

                            else -> tell(R.string.home_cartridge_now_none)
                        }
                    }
                }
            }

            // An app: through its gate, like one a gesture was set to (#231).
            else -> {
                val intents = context.appIntents(action).toTypedArray()
                val open = {
                    context.startFirstThatWorks(*intents, newTask = true).also { opened ->
                        if (!opened) tell(R.string.home_action_no_app)
                    }
                }
                val app = gatedApp(intents.firstOrNull()?.resolveActivity(context.packageManager)?.packageName)
                if (app == null) open() else launcher.open(app) { open() }
            }
        }
    }
    val pausing = launcher.pending
    // The exact sizes and gaps where set (#110), else the steps.
    val look = appearance.look
    val iconSize = look.iconDp.dp
    val openApp: (LauncherApp, LaunchFrom?) -> Unit = { app, tapped ->
        launcher.openApp(app, tapped) { from ->
            // The app opens out of the icon on screen: the tapped one, or the pause's after it.
            val animation = from?.let { launchAnimation(view, it) }
            repository.launch(app, animation?.sourceBounds, animation?.options)
        }
    }
    val launchCounts by remember(mostUsed) { mostUsed?.counts ?: flowOf(null) }
        .collectAsStateWithLifecycle(initialValue = null)
    // The most used apps for the search, among those home shows: never hidden ones, nor ones a focus hides (#95).
    val usedApps =
        remember(mostUsed, gestures.searchMostUsed, launchCounts, shown) {
            if (mostUsed == null || !gestures.searchMostUsed) {
                null
            } else {
                val byKey = shown.apps.associateBy { it.app.key }
                launchCounts
                    ?.ranked(clock?.instant() ?: Instant.now())
                    .orEmpty()
                    .mapNotNull { byKey[it]?.app }
                    .take(MOST_USED)
            }
        }
    Box(modifier) {
        HomeScreen(
            home = shown,
            onAppClick = openApp,
            onAppAction = { action ->
                val app = action.app
                when (action) {
                    is AppAction.AddFavorite -> {
                        scope.launch { settings.addFavorite(app.key) }
                    }

                    is AppAction.RemoveFavorite -> {
                        scope.launch { settings.removeFavorite(app.key) }
                    }

                    is AppAction.MoveFavorite -> {
                        // Counted in the favorites home shows (#148), shortcuts too (#265).
                        val refs = shown.favoriteItems.map { it.ref }
                        scope.launch { settings.moveFavorite(FavoriteRef.App(app.key), action.offset, refs) }
                    }

                    is AppAction.MoveFavoriteShortcut -> {
                        val refs = shown.favoriteItems.map { it.ref }
                        val ref = FavoriteRef.Shortcut(app.key, action.shortcut.id)
                        scope.launch { settings.moveFavorite(ref, action.offset, refs) }
                    }

                    is AppAction.AddFavoriteShortcut -> {
                        val shortcut = action.shortcut
                        val favorite = FavoriteShortcut(app.key, shortcut.id, shortcut.label)
                        scope.launch { settings.addFavoriteShortcut(favorite) }
                    }

                    is AppAction.RemoveFavoriteShortcut -> {
                        scope.launch { settings.removeFavorite(FavoriteRef.Shortcut(app.key, action.shortcut.id)) }
                    }

                    is AppAction.SetWorkAppsPaused -> {
                        // Home follows once Android says the profile changed; it may ask to unlock the profile first.
                        if (workApps?.setPaused(app.user, action.paused) == WorkAppsSwitch.Refused) {
                            Toast.makeText(context, R.string.home_work_apps_need_home, Toast.LENGTH_LONG).show()
                        }
                    }

                    is AppAction.EditIcon -> {
                        onEditIcon(app)
                    }

                    // Home itself asks for the new name first.
                    is AppAction.Rename -> {}

                    is AppAction.SetLabel -> {
                        scope.launch { settings.rename(app.key, action.label) }
                    }

                    is AppAction.Hide -> {
                        scope.launch { settings.hide(app.key) }
                        // Names the way back that is left (#274).
                        val hiddenText =
                            if (gestures.searchHidden) R.string.home_app_hidden else R.string.home_app_hidden_unsearched
                        toast(hiddenText, app)
                    }

                    is AppAction.Unhide -> {
                        scope.launch { settings.unhide(app.key) }
                    }

                    is AppAction.SetLaunchPause -> {
                        scope.launch { settings.setLaunchPause(app.key, action.on) }
                    }

                    // Into a group, it may leave its letter: the toast says where it is now.
                    is AppAction.SetGroup -> {
                        scope.launch { settings.setGroup(app.key, action.groupId) }
                        home.groups
                            .firstOrNull { it.id == action.groupId }
                            ?.let { toast(R.string.home_app_grouped, app, it.name) }
                    }

                    is AppAction.NewGroup -> {
                        onNewGroup(app)
                    }

                    // Home itself switches to reordering; nothing to store yet.
                    is AppAction.ReorderFavorites -> {}

                    is AppAction.AppInfo -> {
                        val result = repository.openDetails(app)
                        if (result is LaunchResult.Failed) toast(R.string.home_action_failed, app)
                    }

                    is AppAction.Uninstall -> {
                        val result = repository.uninstall(app)
                        if (result is LaunchResult.Failed) toast(R.string.home_action_failed, app)
                    }

                    is AppAction.RemoveShortcut -> {
                        scope.launch {
                            if (repository.unpin(action.shortcut) is LaunchResult.Failed) {
                                toast(R.string.home_action_failed, app)
                            } else {
                                // Off home means off the favorites too (#265).
                                settings.removeFavorite(FavoriteRef.Shortcut(app.key, action.shortcut.id))
                            }
                        }
                    }

                    // It counts for its app among the most used.
                    is AppAction.OpenShortcut -> {
                        launcher.openShortcut(action.shortcut)
                    }
                }
            },
            onOpenSettings = onOpenSettings,
            // While the pause shows, it is all TalkBack finds: home below is only its backdrop.
            modifier = if (pausing != null) Modifier.clearAndSetSemantics {} else Modifier,
            resetKey = resetKey,
            gestures = gestures,
            // Through the gate as the app that takes it, if home lists it (#231): a focus, a time limit and the pause
            // before opening hold the search like the app itself, and it counts for the most used apps.
            onWebSearch =
                if (gestures.webSearch) {
                    { query ->
                        val app = gatedApp(context.webSearchPackage())
                        if (app == null) {
                            context.searchWeb(query)
                        } else {
                            launcher.open(app) {
                                context.searchWeb(query)
                                true
                            }
                        }
                    }
                } else {
                    null
                },
            webSearchPaused = {
                focus != null && gatedApp(context.webSearchPackage())?.key in focusApps
            },
            // Read again when the apps change, so a maps app installed or removed shows at once. From the apps home
            // shows: a focus that hides an app hides its line too (#231).
            searchIn =
                remember(gestures, shown) {
                    SearchIn.offered(gestures, shown.apps + shown.hidden, mapsApp = context.hasMapsApp())
                },
            onSearchIn = { target, query ->
                val app = gatedApp(target.packageName)
                if (app == null) {
                    context.searchIn(target, query)
                } else {
                    launcher.open(app) {
                        context.searchIn(target, query)
                        true
                    }
                }
            },
            rail =
                appearance.railOptions,
            layout = look.layout(),
            favoriteLabels = appearance.favoriteLabels,
            marks =
                AppMarks(
                    lastApp = shown.last.takeIf { appearance.lastApp != LastAppPlacement.Off },
                    lastAppOnTop = appearance.lastApp == LastAppPlacement.Top,
                    lastAppOutline = appearance.lastAppOutline.argb?.let(::Color),
                    lastAppOutlineShape = appearance.lastAppOutlineShape,
                    launchPauses = launchPause.apps,
                    limits = limits.states,
                    paused = paused,
                    favoritesPaused = hides && shown.favoriteItems.isEmpty() && home.favoriteItems.isNotEmpty(),
                ),
            onOpenNotifications = context::expandNotificationShade,
            onOpenQuickSettings = context::expandQuickSettings,
            onAction = act,
            onCartridges = {
                when {
                    cartridgeSlot == null -> Unit

                    // None yet: where they are made.
                    cartridges.cartridges.isEmpty() -> onOpenSettingsAt(HomeSettingsPage.Cartridges)

                    else -> cartridgeList = true
                }
            },
            onLock = {
                if (screenLock?.lock() != true) {
                    Toast.makeText(context, R.string.home_lock_needs_service, Toast.LENGTH_LONG).show()
                }
            },
            onPowerMenu = {
                if (screenLock?.openPowerMenu() != true) {
                    Toast.makeText(context, R.string.home_power_needs_service, Toast.LENGTH_LONG).show()
                }
            },
            onScreenshot = {
                if (screenLock?.takeScreenshot() != true) {
                    Toast.makeText(context, R.string.home_screenshot_needs_service, Toast.LENGTH_LONG).show()
                }
            },
            onMissingGroup = {
                Toast.makeText(context, R.string.home_gesture_group_gone, Toast.LENGTH_LONG).show()
            },
            onMissingApp = { key ->
                // Hidden by a focus (#95) isn't missing: it says until when, like a tap on it.
                val hidden = key?.let { wanted -> (home.apps + home.hidden).firstOrNull { it.app.key == wanted }?.app }
                if (hidden != null) {
                    openApp(hidden, null)
                } else {
                    Toast.makeText(context, R.string.home_gesture_app_gone, Toast.LENGTH_LONG).show()
                }
            },
            header = {
                LiveHomeHeader(
                    now = now,
                    is24Hour = is24Hour,
                    appearance = appearance,
                    onClockClick = context::openAlarms,
                    onClockLongClick = { onOpenSettingsAt(HomeSettingsPage.Clock) },
                    onDateClick = context::openCalendar,
                    onBatteryClick = context::openBatteryUsage,
                    below = { time ->
                        val instant = time.toInstant()
                        val event =
                            if (calendarSource !=
                                null
                            ) {
                                nextEvent(events, instant, calendarSettings, zone())
                            } else {
                                null
                            }
                        // Read again with each minute and whenever home shows (#272).
                        val alarm =
                            if (appearance.nextAlarm) {
                                val next = remember(time) { context.nextAlarm() }
                                AlarmTime.of(next, instant, zone(), is24Hour)
                            } else {
                                null
                            }
                        // A hint below is a line of the header; else the favorites follow.
                        val hintBelow =
                            accessHint != null || limits.accessMissing || homeAppOffer != null || writeFailed
                        val belowHeader = if (hintBelow) null else look.layout().aboveFirstIcon(iconSize)
                        // First, so the lines that come and go below it don't move it.
                        if (cartridgeSlot != null && cartridges.showsSlot) {
                            val lineBelow = focus != null || alarm != null || event != null
                            // The media controls right below keep their own space above.
                            val mediaBelow = !lineBelow && nowPlaying != null
                            CartridgeLine(
                                choices = cartridgeChoices,
                                loaded = cartridges.current?.id,
                                onInsert = { id -> scope.launch { cartridgeSlot.insert(id) } },
                                onEject = { scope.launch { cartridgeSlot.eject() } },
                                onEdit = { onOpenSettingsAt(HomeSettingsPage.Cartridges) },
                                align = appearance.clockPosition.alignment,
                                resetKey = resetKey,
                                spaceAbove = look.cartridgeGapTopDp?.dp,
                                spaceBelow = look.cartridgeGapBottomDp?.dp.takeUnless { mediaBelow },
                                below = if (lineBelow) null else belowHeader,
                            )
                        }
                        focus?.let { running ->
                            FocusLine(
                                focus = running,
                                now = instant,
                                until = FocusText.until(running.end, instant, zone(), is24Hour, locale),
                                pausedApps = (home.apps + home.hidden).count { it.app.key in focusApps },
                                onEnd = endFocus,
                                align = appearance.clockPosition.alignment,
                                onLongClick = { onOpenSettingsAt(HomeSettingsPage.Focus) },
                                resetKey = resetKey,
                            )
                        }
                        alarm?.let { at ->
                            AlarmLine(
                                time = at,
                                onClick = context::openAlarms,
                                onLongClick = { onOpenSettingsAt(HomeSettingsPage.Clock) },
                                align = appearance.clockPosition.alignment,
                            )
                        }
                        if (calendarSource != null && event != null) {
                            EventLine(
                                event = event,
                                time = EventTime.of(event, instant, zone(), is24Hour, locale),
                                onClick = { context.openInCalendar(calendarSource.openIntent(event)) },
                                align = appearance.clockPosition.alignment,
                                onLongClick = { onOpenSettingsAt(HomeSettingsPage.NextEvent) },
                            )
                        }
                        nowPlaying?.let { playing ->
                            MediaRow(
                                playing,
                                art,
                                onAction = { action -> mediaPlayback?.control(action) },
                                onHide = { mediaPlayback?.hide() },
                                onLongClick = { onOpenSettingsAt(HomeSettingsPage.Notifications) },
                                look = notificationSettings.mediaLook,
                                below = belowHeader,
                            )
                        }
                        // A feature on without the access says so, where the media controls would be (#100).
                        accessHint?.let { hint ->
                            AccessHintLine(
                                hint,
                                { onOpenSettingsAt(HomeSettingsPage.Notifications) },
                                align = appearance.clockPosition.alignment,
                            )
                        }
                        // Time limits too, without the usage access (#97).
                        if (limits.accessMissing) {
                            AccessHintLine(
                                AccessHint.UsageMissing,
                                { onOpenSettingsAt(HomeSettingsPage.TimeLimits) },
                                align = appearance.clockPosition.alignment,
                            )
                        }
                        // A change that couldn't be stored, on full storage (#227): said once, not at every tap.
                        if (writeFailed) {
                            AccessHintLine(
                                AccessHint.StorageFull,
                                context::openStorageSettings,
                                align = appearance.clockPosition.alignment,
                            )
                        }
                        // Not the home app, e.g. opened from the phone's app list: the offer to become it.
                        homeAppOffer?.let { offer ->
                            HomeAppHintLine(
                                onMake = offer.onMake,
                                onNotNow = offer.onNotNow,
                                align = appearance.clockPosition.alignment,
                            )
                        }
                    },
                ) { now ->
                    val current = report
                    if (weather != null && weatherSettings.enabled && current != null) {
                        WeatherInfo(
                            report = current,
                            fahrenheit = weatherSettings.unit.isFahrenheit(LocalConfiguration.current.locales[0]),
                            now = now,
                            onClickLabel =
                                if (tapApp == null) {
                                    stringResource(R.string.home_weather_refresh)
                                } else {
                                    stringResource(R.string.home_weather_open_app, tapApp.label)
                                },
                            onClick = {
                                if (tapApp == null) {
                                    scope.launch { weather.refreshIfStale(force = true) }
                                } else {
                                    launcher.openApp(tapApp) { repository.launch(tapApp) }
                                }
                            },
                            onLongClick = { onOpenSettingsAt(HomeSettingsPage.Weather) },
                        )
                    }
                }
            },
            icon = { app -> AppIcon(app, icons, iconStyles.lookFor(app.key), size = iconSize) },
            buttonIcon = { app -> AppIcon(app, icons, iconStyles.lookFor(app.key), size = ButtonIconSize) },
            widget =
                if (homeWidgets != null && widgetId != null && widgetHeights != null) {
                    { WidgetSlot(homeWidgets, widgetId, widgetHeights.of(widgetSettings.heightDp)) }
                } else {
                    null
                },
            widgetBelow = widgetSettings.below,
            notifications = notifications,
            onNotification = { action ->
                when (action) {
                    is NotificationAction.Open -> {
                        // From the app's menu, like its shortcuts there: after its pause, if it has one (#98).
                        launcher.open(action.app) {
                            val opened = appNotifications?.open(action.key) == true
                            if (!opened) {
                                Toast.makeText(context, R.string.home_notification_gone, Toast.LENGTH_SHORT).show()
                            }
                            opened
                        }
                    }

                    is NotificationAction.Dismiss -> {
                        appNotifications?.dismiss(action.key)
                    }
                }
            },
            shortcuts = repository::shortcuts,
            shortcutIcon = { shortcut -> ShortcutIcon(shortcut, icons, iconStyles.lookFor(shortcut.app.key).style) },
            favoriteShortcutIcon = { shortcut ->
                ShortcutIcon(shortcut, icons, iconStyles.lookFor(shortcut.app.key).style, size = iconSize)
            },
            moreResults = { query ->
                val sources =
                    SearchSources(
                        gestures = gestures,
                        apps = shown.apps.map { it.app },
                        loadShortcuts = repository::allShortcuts,
                        openShortcut = launcher::openShortcut,
                        contacts = contactSource,
                        openIntent = { intent -> context.startFirstAvailable(intent) },
                        onOpenSettings = onOpenSettings,
                        iconSize = iconSize,
                        appIcon = { app -> AppIcon(app, icons, iconStyles.lookFor(app.key), size = iconSize) },
                        shortcutIcon = { shortcut ->
                            ShortcutIcon(shortcut, icons, iconStyles.lookFor(shortcut.app.key).style, size = iconSize)
                        },
                    )
                moreSearchResults(query, sources)
            },
            // Like the questions, "Your day" lies over home (#101): the sky holds still behind it.
            covered = launcher.covers || (dayOpen && details != null),
            closeSearch = closeSearch,
            mostUsed = usedApps,
            groupIcon = { group -> PixelSymbol(group.icon.pixels, iconSize) },
            onEditGroup = { group -> onEditGroup(group.id) },
            allGroupsIcon = { PixelSymbol(AllGroupsPixels, iconSize) },
            onEditGroups = { onOpenSettingsAt(HomeSettingsPage.Groups) },
            onMoveFavorite = { ref, offset ->
                val refs = shown.favoriteItems.map { it.ref }
                scope.launch { settings.moveFavorite(ref, offset, refs) }
            },
            onRemoveFavorite = { ref -> scope.launch { settings.removeFavorite(ref) } },
            skyHabit = worldState?.skyHabit(phoneUse),
            // Hidden until the world is read, so a pet the world's switch hides never shows for a moment (#101).
            pet =
                if (world?.let(pet::shownIn) == true) {
                    // As wide as the icons above it, so it stands in the middle under them.
                    { lane, paused ->
                        // Under the pet, so it walks over what it found.
                        if (petFinds != null && waitingFind != null) {
                            PetFind(
                                waitingFind,
                                lane,
                                onPickUp = { scope.launch { petFinds.pickUp() } },
                                fromEnd = pet.side == PetSide.End,
                            )
                        }
                        LivePixelPet(
                            pet = pet,
                            now = now,
                            world = worldState?.mood,
                            modifier = Modifier.widthIn(min = iconSize),
                            lane = lane,
                            paused = paused,
                            // Opt-in, after a busy half hour; better bit by bit as the phone rests (#94).
                            dizziness = if (world?.let(pet::dizzyIn) == true) worldState?.dizziness ?: 0 else 0,
                            // Now and then it plays with a find from its shelf (#200).
                            finds = finds,
                            resetKey = resetKey,
                        )
                    }
                } else {
                    null
                },
            petPlace = PetPlace.of(pet),
            onSkyTap = if (details != null) ({ dayOpen = true }) else null,
        )
        focus?.takeIf { endingFocus }?.let { running ->
            FocusPanel(
                until = FocusText.until(running.end, now.value.toInstant(), zone(), is24Hour, locale),
                pausedApps = (home.apps + home.hidden).count { it.app.key in focusApps },
                onEnd = endFocus,
                onDismiss = { endingFocus = false },
                position = CentredInWindow,
            )
        }
        if (cartridgeList && cartridgeSlot != null) {
            CartridgePicker(
                choices = cartridgeChoices,
                loaded = cartridges.current?.id,
                onInsert = { id -> scope.launch { cartridgeSlot.insert(id) } },
                onEject = { scope.launch { cartridgeSlot.eject() } },
                onEdit = { onOpenSettingsAt(HomeSettingsPage.Cartridges) },
                onDismiss = { cartridgeList = false },
                position = CentredInWindow,
            )
        }
        pausing?.let { launch ->
            LaunchPause(
                app = launch.app,
                seconds = launchPause.length.seconds,
                icon = {
                    AppIcon(launch.app, icons, iconStyles.lookFor(launch.app.key), size = iconSize)
                },
                onOpen = launcher::openAfterPause,
                // Only letting the app go clears the sky a little (#101): leaving home with the pause open isn't that.
                onCancel = {
                    launcher.endPause()
                    mindfulAt = clock?.instant() ?: Instant.now()
                },
                onLeave = launcher::endPause,
            )
        }
        launcher.asking?.let { question ->
            FocusAsk(
                question = question,
                onOpen = {
                    closeSearch++
                    launcher.openPastFocus()
                },
                onKeep = launcher::keepShut,
            )
        }
        launcher.limitAsking?.let { limit ->
            LimitDialog(
                app = limit.app,
                state = limit.state,
                onOpen = launcher::openPastLimit,
                onDismiss = launcher::dismissLimit,
            )
        }
        if (dayOpen && details != null) {
            // The stars only where the sky draws them: not by day, not under overcast weather.
            val stars = PixelBuddyTheme.style.movingSky?.starsCanShow == true
            // Asked once as it opens, so a missing access is said; nothing is read for it.
            val accessMissing = remember { appUsage?.hasAccess() == false }
            YourDayDialog(
                day = YourDay.of(phoneUse, worldState, details.goal, focus != null, stars, accessMissing, zone()),
                onOpenSettings = {
                    dayOpen = false
                    onOpenSettingsAt(HomeSettingsPage.World)
                },
                onDismiss = { dayOpen = false },
            )
        }
    }
}

/** Reads [now] and the battery itself, so a new minute only recomposes the header, not the app list. */
@Composable
private fun LiveHomeHeader(
    now: State<ZonedDateTime>,
    is24Hour: Boolean,
    appearance: Appearance,
    onClockClick: () -> Unit,
    onClockLongClick: () -> Unit,
    onDateClick: () -> Unit,
    onBatteryClick: () -> Unit,
    /**
     * Under the info line: the cartridge slot (#102), the focus countdown (#95), the next event (#27), the media controls
     * (#25) or the access hint (#100).
     */
    below: @Composable (now: ZonedDateTime) -> Unit = {},
    weather: @Composable (now: Instant) -> Unit,
) {
    val time by now
    val battery by rememberBatteryState()
    val align = appearance.clockPosition.alignment
    val look = appearance.look
    // The lines under the clock have a size of their own.
    PixelBuddyTheme(PixelBuddyTheme.style.copy(textScale = look.infoScale)) {
        HeaderLines(Modifier.fillMaxWidth(), horizontalAlignment = align) {
            HomeHeader(
                now = time.toLocalDateTime(),
                is24Hour = is24Hour,
                battery = battery,
                onClockClick = onClockClick,
                onDateClick = onDateClick,
                clockHeight = look.clockHeightDp.dp,
                clockShadow = appearance.clockShadow,
                align = align,
                onBatteryClick = onBatteryClick,
                onClockLongClick = onClockLongClick,
                clockGap = look.clockGapDp?.dp,
            ) {
                weather(time.toInstant())
            }
            below(time)
        }
    }
}

/**
 * The calendar's events from now on, while home is visible: read when it shows, when the calendar changes and every
 * half hour (so the 24 h window moves along). Empty without a [source].
 */
@Composable
private fun rememberCalendarEvents(source: CalendarSource?): State<List<CalendarEvent>> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(emptyList(), source, lifecycle) {
        if (source == null) {
            value = emptyList()
            return@produceState
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            merge(source.changes(), every(CALENDAR_REFRESH)).collect { value = source.events(Instant.now()) }
        }
    }
}

/** Emits now and then every [period]. */
private fun every(period: Duration) =
    flow {
        while (true) {
            emit(Unit)
            delay(period.toMillis())
        }
    }

private val CALENDAR_REFRESH = Duration.ofMinutes(30)

/** The search shows this many most used apps at most: one look, no scrolling. */
private const val MOST_USED = 8

/** The clock app at its alarms; where it guards that page, the clock app itself. */
internal fun Context.openAlarms() = startFirstAvailable(*clockIntents(AlarmClock.ACTION_SHOW_ALARMS).toTypedArray())

/** The calendar at today, see [openInCalendar]. */
internal fun Context.openCalendar() {
    val today = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
    ContentUris.appendId(today, System.currentTimeMillis())
    openInCalendar(Intent(Intent.ACTION_VIEW, today.build()))
}

/**
 * Opens the calendar provider's [link] (a date, an event) in the calendar app that takes it, if that app is known to
 * understand it. Other apps may take such links without understanding them (Proton Calendar says "Invalid link to
 * the event", #88), and PixelBuddy can't tell: they open at their start screen instead, which shows today. With no
 * app or no default for the link, it goes out as it is, or else to any calendar app.
 */
internal fun Context.openInCalendar(link: Intent) {
    val handler = link.resolveActivity(packageManager)?.packageName
    val startScreen =
        handler?.takeUnless { it in CALENDAR_LINK_APPS }?.let(packageManager::getLaunchIntentForPackage)
    startFirstAvailable(
        startScreen ?: link,
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
    )
}

/**
 * Calendar apps known to open the calendar provider's links as documented: Google's and Samsung's, AOSP's (also
 * the base of many phones' own) and Etar and Fossify, which declare them in their manifests (#88).
 */
private val CALENDAR_LINK_APPS =
    setOf(
        "com.google.android.calendar",
        "com.samsung.android.calendar",
        "com.android.calendar",
        "ws.xsoh.etar",
        "org.fossify.calendar",
    )

/** The app that takes a web search ([searchWeb]), if one does; e.g. to gate it like that app (#231). */
internal fun Context.webSearchPackage(): String? =
    Intent(Intent.ACTION_WEB_SEARCH).resolveActivity(packageManager)?.packageName

/** The phone's storage (#227), or else its settings. */
internal fun Context.openStorageSettings() =
    startFirstAvailable(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS), Intent(Settings.ACTION_SETTINGS))

/** The phone's battery usage (#89), or else its settings. */
internal fun Context.openBatteryUsage() =
    startFirstAvailable(Intent(Intent.ACTION_POWER_USAGE_SUMMARY), Intent(Settings.ACTION_SETTINGS))

/**
 * Hands [query] to the phone's web search app (ACTION_WEB_SEARCH: a URL opens the site, other text is searched), or
 * else to the browser.
 */
internal fun Context.searchWeb(query: String) {
    startFirstAvailable(
        Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query),
        Intent(Intent.ACTION_VIEW, ("https://www.google.com/search?q=" + Uri.encode(query)).toUri()),
    )
}

/**
 * The first of [intents] that works, in a task of its own, as other apps open from a launcher; with no clock or
 * calendar app, nothing happens. One copy of the rules for all screens (#181), in the design system.
 */
internal fun Context.startFirstAvailable(vararg intents: Intent) {
    startFirstThatWorks(*intents, newTask = true)
}

/** The clock's place as a layout alignment. */
internal val ClockPosition.alignment: Alignment.Horizontal
    get() =
        when (this) {
            ClockPosition.Start -> Alignment.Start
            ClockPosition.Center -> Alignment.CenterHorizontally
            ClockPosition.End -> Alignment.End
        }

package io.github.nobuddyorg.pixelbuddy.feature.home

import android.content.ComponentName
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.Looper
import android.os.UserHandle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppRepository
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppSource
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gesture
import io.github.nobuddyorg.pixelbuddy.core.data.settings.GestureAction
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Gestures
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.WorldSettings
import io.github.nobuddyorg.pixelbuddy.core.data.usage.AppUsage
import io.github.nobuddyorg.pixelbuddy.core.data.usage.PhoneUse
import io.github.nobuddyorg.pixelbuddy.core.data.usage.UseSpan
import io.github.nobuddyorg.pixelbuddy.core.data.world.CalmWorld
import io.github.nobuddyorg.pixelbuddy.core.data.world.DaySky
import io.github.nobuddyorg.pixelbuddy.core.data.world.Finds
import io.github.nobuddyorg.pixelbuddy.core.data.world.PetFinds
import io.github.nobuddyorg.pixelbuddy.core.data.world.SkyDayReads
import io.github.nobuddyorg.pixelbuddy.core.data.world.SkyWeek
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldMood
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyHabit
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyWeather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The calm world on home (#101): when it reads the use of the phone, and what the sky makes of it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class WorldTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val icons by lazy { FakeIcons.repository(folder.root) }

    private val storeJob = Job()

    @After
    fun closeSettings() = storeJob.cancel()

    private val utc: ZoneId = ZoneOffset.UTC

    /** Monday 30 November 2026, 15:00 in UTC. */
    private val clock = MutableClock(Instant.parse("2026-11-30T15:00:00Z"))
    private val now: Instant get() = clock.instant()

    private fun ago(minutes: Long): Instant = now.minus(Duration.ofMinutes(minutes))

    /** In apps for the last [minutes], as read now. */
    private fun lately(minutes: Long) = PhoneUse(ago(180), now, listOf(UseSpan(ago(minutes), now)))

    private val reacting = WorldSettings(habits = true)

    // The state home works out.

    @Test
    fun `nothing reacts until the world reacts to the day`() {
        assertNull(homeWorld(null, lately(25), now, focus = false, limitNear = true, null, dots = 10, zone = utc))
        assertNull(homeWorld(WorldSettings(), lately(25), now, false, true, null, 10, utc))
        assertNull(
            homeWorld(WorldSettings(enabled = false, habits = true), lately(25), now, false, true, null, 10, utc),
        )
    }

    @Test
    fun `without the usage the sky stays as it is and the pet keeps its own mood`() {
        val state = homeWorld(reacting, null, now, focus = true, limitNear = true, null, 10, utc)

        assertEquals(WorldState(), state)
        assertNull(state?.skyHabit(null))
    }

    @Test
    fun `a busy half hour clouds the sky, a calm one keeps it clear`() {
        val busy = homeWorld(reacting, lately(25), now, false, false, null, null, utc)
        val calm = homeWorld(reacting, lately(0), now, false, false, null, null, utc)

        assertEquals(SkyHabit(3), busy?.skyHabit(lately(25)))
        assertEquals(WorldMood.Lively, busy?.mood)
        assertEquals(SkyHabit(0, starry = true), calm?.skyHabit(lately(0)))
        assertEquals(WorldMood.Sleeping, calm?.mood)
    }

    @Test
    fun `notifications with a dot count only when chosen, and only while the dots are on`() {
        val calm = lately(0)

        assertEquals(0, homeWorld(reacting, calm, now, false, false, null, dots = 10, zone = utc)?.clouds)
        val counting = reacting.copy(notifications = true)
        assertEquals(2, homeWorld(counting, calm, now, false, false, null, dots = 10, zone = utc)?.clouds)
        assertEquals(1, homeWorld(counting, calm, now, false, false, null, dots = 5, zone = utc)?.clouds)
        // Dots off: nothing to count.
        assertEquals(0, homeWorld(counting, calm, now, false, false, null, dots = null, zone = utc)?.clouds)
    }

    @Test
    fun `focus, a limit near and an app let go at the pause reach the state`() {
        val busy = lately(25)

        assertEquals(1, homeWorld(reacting, busy, now, focus = true, false, null, null, utc)?.clouds)
        assertEquals(true, homeWorld(reacting, busy, now, false, limitNear = true, null, null, utc)?.storm)
        assertEquals(2, homeWorld(reacting, busy, now, false, false, mindfulAt = now, null, utc)?.clouds)
    }

    @Test
    fun `the state is judged at the minute, not before the read and not after the next one is due`() {
        val busy = lately(25)
        // The last minute tick was before the read: the read's time counts, so the half hour is the read's.
        assertEquals(3, homeWorld(reacting, busy, ago(1), false, false, null, null, utc)?.clouds)
        // Let go after the read and the tick, it still counts at once.
        assertEquals(2, homeWorld(reacting, busy, ago(1), false, false, now.plusSeconds(20), null, utc)?.clouds)
        // 12 minutes in apps until 18 minutes ago: the minutes move the half hour on until the next read is due.
        val earlier = PhoneUse(ago(180), now, listOf(UseSpan(ago(30), ago(18))))
        assertEquals(2, homeWorld(reacting, earlier, now, false, false, null, null, utc)?.clouds)
        val due = now.plus(CalmWorld.REFRESH)
        assertEquals(1, homeWorld(reacting, earlier, due, false, false, null, null, utc)?.clouds)
        assertEquals(1, homeWorld(reacting, earlier, due.plusSeconds(60), false, false, null, null, utc)?.clouds)
    }

    @Test
    fun `a read from before home was hidden keeps its state until the fresh one is there`() {
        // Read as home was left; the time in apps since is missing from it.
        val left = lately(25)
        val back = now.plus(Duration.ofMinutes(31))

        assertEquals(
            WorldState(clouds = 3, mood = WorldMood.Lively, dizziness = 2),
            homeWorld(reacting, left, back, false, false, null, null, utc),
        )
        // The pet is as dizzy as chosen for it: sooner, it is very dizzy by then.
        val sooner = homeWorld(reacting, left, back, false, false, null, null, utc, Duration.ofMinutes(15))
        assertEquals(3, sooner?.dizziness)
        // Nor does an app let go since judge it later: it clears one level, not the whole sky.
        assertEquals(2, homeWorld(reacting, left, back, false, false, mindfulAt = back, null, utc)?.clouds)
    }

    // On home, with the stored settings.

    /** The usage access as Android has it, and the use it gives; counts the reads of the phone's use. */
    private class FakeUsage(
        var use: PhoneUse?,
        var granted: Boolean = true,
        private val used: Map<String, Duration> = emptyMap(),
    ) : AppUsage {
        var reads = 0

        override fun hasAccess() = granted

        override suspend fun usageToday(
            packages: Set<String>,
            now: Instant,
            zone: ZoneId,
        ): Map<String, Duration>? = if (granted) used.filterKeys { it in packages } else null

        override suspend fun phoneUse(
            from: Instant,
            now: Instant,
        ): PhoneUse? {
            reads++
            return use.takeIf { granted }
        }

        override fun settingsIntent() = Intent()
    }

    private class TestLifecycle : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }

    /** Maps and Signal, which start without a word. */
    private object Apps : AppSource {
        override fun loadApps() = listOf(app("Maps"), app("Signal"))

        override fun changes() = emptyFlow<Unit>()

        override fun start(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
            options: Bundle?,
        ) = Unit

        override fun showDetails(
            component: ComponentName,
            user: UserHandle,
            sourceBounds: Rect?,
        ) = Unit

        override fun uninstall(
            packageName: String,
            user: UserHandle,
        ) = Unit

        override fun isRemoved(key: AppKey) = false
    }

    /** Changes when Home is pressed. */
    private var resetKey by mutableIntStateOf(0)

    /** The settings pages home opened. */
    private val settingsPages = mutableListOf<HomeSettingsPage>()

    /** Home with only "Reacts to your day" on, as the theme gives it: a still layer over a day sky. */
    private val stillDay = SkyScene(time = SkyTime.Day, clouds = false, nightSky = false, still = true, seed = 3)

    /** The sky the theme gives home; a test can change it while home shows. */
    private var sky by mutableStateOf(stillDay)

    private fun showRoute(
        world: WorldSettings,
        usage: FakeUsage,
        lifecycle: LifecycleOwner? = null,
        /** Signal with a pause before opening (#98), opened with a swipe to the left (#96). */
        pause: Boolean = false,
        /** Signal with a daily limit of 30 minutes (#97). */
        limit: Boolean = false,
        /** The pixel pet (#94). */
        pet: PetSettings = PetSettings(),
        /** The week in skies (#199). */
        skyWeek: SkyWeek? = null,
        /** The pet's finds (#200). */
        petFinds: PetFinds? = null,
    ): SettingsRepository {
        val settings = SettingsRepository.create(File(folder.root, "settings.json"), Dispatchers.IO + storeJob)
        val signal = app("Signal")
        runBlocking {
            settings.update { s ->
                val limited = if (limit) s.withTimeLimit(signal.key, 30) else s
                limited.copy(
                    world = world,
                    pet = pet,
                    // No favorites: their icons come in their own time, the sky alone changes.
                    gestures =
                        if (pause) {
                            Gestures().with(
                                Gesture.SwipeLeft,
                                GestureAction.App,
                                signal.key,
                            )
                        } else {
                            s.gestures
                        },
                    timeLimits = limited.timeLimits.copy(enabled = limit),
                )
            }
            if (pause) settings.setLaunchPause(signal.key, on = true)
        }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides (lifecycle ?: LocalLifecycleOwner.current)) {
                PixelBuddyTheme(PixelBuddyStyle(movingSky = sky)) {
                    HomeRoute(
                        AppRepository(Apps, settings),
                        settings,
                        icons,
                        onOpenSettings = {},
                        resetKey = resetKey,
                        onOpenSettingsAt = { settingsPages += it },
                        appUsage = usage,
                        skyWeek = skyWeek,
                        petFinds = petFinds,
                        clock = clock,
                    )
                }
            }
        }
        compose.waitUntil { compose.onAllNodesWithText("▲ SEARCH").fetchSemanticsNodes().isNotEmpty() }
        return settings
    }

    /** Lets Android's and home's clocks run on by [minutes]. */
    private fun passMinutes(minutes: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(minutes))
        compose.mainClock.advanceTimeBy(minutes * 60_000)
    }

    /** The upper sky, where the clouds and the storm are. */
    private fun upperSky(): List<Int> {
        compose.waitForIdle()
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        return pixels.buffer.copyOfRange(0, pixels.width * (pixels.height * 35 / 100)).toList()
    }

    @Test
    fun `home reads nothing until the sky reacts to the day, nor while the world is off`() {
        val usage = FakeUsage(lately(25))
        val settings = showRoute(WorldSettings(), usage)
        passMinutes(10)
        assertEquals(0, usage.reads)

        runBlocking { settings.update { it.copy(world = WorldSettings(enabled = false, habits = true)) } }
        passMinutes(10)
        assertEquals(0, usage.reads)

        runBlocking { settings.update { it.copy(world = reacting) } }
        compose.waitUntil { usage.reads == 1 }
    }

    @Test
    fun `home reads when it shows and every five minutes while it stays, never while it is hidden`() {
        val usage = FakeUsage(lately(0))
        val owner = TestLifecycle()
        showRoute(reacting, usage, owner)
        compose.waitUntil { usage.reads == 1 }

        passMinutes(5)
        compose.waitUntil { usage.reads == 2 }

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        passMinutes(30)
        assertEquals(2, usage.reads)

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil { usage.reads == 3 }
    }

    @Test
    fun `with the week in skies on, each read counts once for today's small sky, and none while it is off`() {
        val week = SkyWeek.create(File(folder.root, SkyWeek.FILE_NAME), Dispatchers.IO + storeJob)
        val days = { runBlocking { week.days.first() }.days }
        val usage = FakeUsage(lately(25))
        val owner = TestLifecycle()
        val settings = showRoute(reacting, usage, owner, skyWeek = week)
        compose.waitUntil { usage.reads == 1 }
        compose.waitForIdle()
        assertEquals(emptyList(), days())

        // Turned on, the read on screen counts at once: an overcast half hour.
        runBlocking { settings.update { it.copy(world = reacting.copy(week = true)) } }
        compose.waitUntil { days().isNotEmpty() }
        assertEquals(listOf(SkyDayReads("2026-11-30", listOf(0, 0, 0, 1))), days())

        // Each new read counts once; showing home again reads anew.
        usage.use = lately(0)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil { usage.reads == 2 }
        compose.waitUntil { days().single().reads.sum() == 2 }
        assertEquals(listOf(1, 0, 0, 1), days().single().reads)
        assertEquals(DaySky(LocalDate.of(2026, 11, 30), clouds = 0, starry = false), days().single().sky)

        // Off again: nothing more is kept.
        runBlocking { settings.update { it.copy(world = reacting) } }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil { usage.reads == 3 }
        compose.waitForIdle()
        assertEquals(2, days().single().reads.sum())
    }

    @Test
    fun `a busy half hour clouds the sky on home, and it clears once the phone was put down`() {
        val usage = FakeUsage(lately(25))
        val owner = TestLifecycle()
        showRoute(reacting, usage, owner)
        compose.waitUntil { usage.reads == 1 }
        val busy = upperSky()

        usage.use = lately(0)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil { usage.reads == 2 }
        val calm = upperSky()

        assertNotEquals(busy, calm)
        // A calm half hour by day: nothing in the sky, as without the usage access.
        usage.granted = false
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil { usage.reads == 3 }
        assertEquals(calm, upperSky())
    }

    @Test
    fun `a limit that is near brings a storm, which passes when the limits are off`() {
        // Signal has 5 of its 30 minutes left.
        val usage = FakeUsage(lately(0), used = mapOf("pkg.signal" to Duration.ofMinutes(25)))
        val settings = showRoute(reacting, usage, limit = true)
        runBlocking { settings.update { it.copy(timeLimits = it.timeLimits.copy(enabled = false)) } }
        compose.waitUntil { usage.reads >= 1 }
        val calm = upperSky()

        runBlocking { settings.update { it.copy(timeLimits = it.timeLimits.copy(enabled = true)) } }
        compose.waitUntil { upperSky() != calm }

        runBlocking { settings.update { it.copy(timeLimits = it.timeLimits.copy(enabled = false)) } }
        compose.waitUntil { upperSky() == calm }
    }

    @Test
    fun `an app let go at the pause clears the sky a little`() {
        val usage = FakeUsage(lately(25))
        showRoute(reacting, usage, pause = true)
        compose.waitUntil { usage.reads == 1 }
        val busy = upperSky()

        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }
        compose.waitUntil { compose.onAllNodesWithText("Take a breath.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("◄ Cancel").performClick()

        compose.waitUntil { compose.onAllNodesWithText("Take a breath.").fetchSemanticsNodes().isEmpty() }
        assertNotEquals(busy, upperSky())
    }

    @Test
    fun `leaving home while the pause shows isn't letting the app go`() {
        val usage = FakeUsage(lately(25))
        val owner = TestLifecycle()
        showRoute(reacting, usage, owner, pause = true)
        compose.waitUntil { usage.reads == 1 }
        val busy = upperSky()

        compose.onRoot().performTouchInput { swipeLeft(startX = width * 0.7f, endX = width * 0.2f) }
        compose.waitUntil { compose.onAllNodesWithText("Take a breath.").fetchSemanticsNodes().isNotEmpty() }
        // E.g. the screen goes off, then on again.
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil { usage.reads == 2 }

        compose.onNodeWithText("Take a breath.").assertDoesNotExist()
        assertEquals(busy, upperSky())
    }

    // The pixel pet (#94) in the same world.

    private val petShown get() = compose.onAllNodesWithContentDescription("Your pixel pet").fetchSemanticsNodes()

    private fun petMood() = petShown.single().config[SemanticsProperties.StateDescription]

    @Test
    fun `the pet shows once it is turned on, and the pixel world's one switch hides it`() {
        val settings = showRoute(WorldSettings(), FakeUsage(null))
        assertEquals(0, petShown.size)

        runBlocking { settings.update { it.copy(pet = PetSettings(enabled = true)) } }
        compose.waitUntil { petShown.size == 1 }

        runBlocking { settings.update { it.copy(world = WorldSettings(enabled = false)) } }
        compose.waitUntil { petShown.isEmpty() }
        // Its own switch stays on, for when the world comes back.
        runBlocking { settings.update { it.copy(world = WorldSettings()) } }
        compose.waitUntil { petShown.size == 1 }
    }

    @Test
    fun `the pet sleeps after a calm half hour and is lively after a busy one, like the sky`() {
        val usage = FakeUsage(lately(0))
        val owner = TestLifecycle()
        showRoute(reacting, usage, owner, pet = PetSettings(enabled = true))
        compose.waitUntil { usage.reads == 1 }
        compose.waitUntil { petShown.size == 1 }
        // By day, at three in the afternoon: asleep only because the phone was put down.
        assertEquals("Sleeping", petMood())

        usage.use = lately(25)
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil { usage.reads == 2 }
        compose.waitUntil { petMood() == "Wide awake" }

        // Without the usage access it follows its own day again.
        usage.granted = false
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil { usage.reads == 3 }
        assertEquals("Wide awake", petMood())
    }

    // The pet's finds (#200): after a calm night, now and then, something small next to it until it is tapped.

    private val findShown get() =
        compose
            .onAllNodesWithContentDescription(
                "Found:",
                substring = true,
            ).fetchSemanticsNodes()

    @Test
    fun `after a calm night the pet has found something by morning, and a tap puts it on its shelf`() {
        // The first of December finds something after a calm night, far from the full moon.
        clock.instant = Instant.parse("2026-12-01T09:00:00Z")
        val finds = PetFinds.create(File(folder.root, PetFinds.FILE_NAME), Dispatchers.IO + storeJob)
        val stored = { runBlocking { finds.finds.first() } }
        val (start, end) = Finds.nightBefore(LocalDate.of(2026, 12, 1), ZoneOffset.UTC)
        val usage = FakeUsage(PhoneUse(start, end))
        showRoute(reacting, usage, pet = PetSettings(enabled = true, finds = true), petFinds = finds)

        compose.waitUntil { findShown.isNotEmpty() }
        val found = assertNotNull(stored().waitingKind)
        assertFalse(found.rare)
        assertEquals("2026-12-01", stored().decided)

        val pick = compose.onAllNodesWithContentDescription("Found:", substring = true)[0]
        val label = pick.fetchSemanticsNode().config[SemanticsActions.OnClick].label
        assertEquals("pick up", label)
        pick.performClick()
        compose.waitUntil { findShown.isEmpty() }
        assertEquals(listOf(found), stored().shelf)
        // Looked at once this morning: nothing more today.
        assertNull(stored().waiting)
    }

    @Test
    fun `without the sky reacting to the day, the pet finds nothing and the night isn't looked at`() {
        clock.instant = Instant.parse("2026-12-01T09:00:00Z")
        val finds = PetFinds.create(File(folder.root, PetFinds.FILE_NAME), Dispatchers.IO + storeJob)
        val (start, end) = Finds.nightBefore(LocalDate.of(2026, 12, 1), ZoneOffset.UTC)
        showRoute(
            WorldSettings(),
            FakeUsage(PhoneUse(start, end)),
            pet = PetSettings(enabled = true, finds = true),
            petFinds = finds,
        )
        compose.waitUntil { petShown.size == 1 }
        compose.waitForIdle()

        assertEquals(0, findShown.size)
        assertEquals(Finds(), runBlocking { finds.finds.first() })
    }

    // "Your day" (#101): the numbers of the last read, on a tap on empty sky, only once chosen.

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    private fun dayShows() = compose.onAllNodes(hasPaneTitle("Your day")).fetchSemanticsNodes().isNotEmpty()

    private val home get() = compose.onNode(hasPaneTitle("Home screen"))

    /** TalkBack's action for it is there once home knows it was chosen. */
    private fun offersDay() =
        home
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty()
            .any { it.label == "Your day" }

    /** Empty sky, under the clock. */
    private fun tapSky() = home.performTouchInput { click(Offset(width * 0.5f, height * 0.6f)) }

    /** 25 minutes in apps until now, unlocked three times today. */
    private val busyDay = PhoneUse(ago(180), now, listOf(UseSpan(ago(25), now)), listOf(ago(100), ago(20), ago(5)))

    private val details = reacting.copy(details = true)

    @Test
    fun `a tap on the sky shows Your day only once chosen, with the numbers of the last read`() {
        val usage = FakeUsage(busyDay)
        val settings = showRoute(reacting, usage)
        compose.waitUntil { usage.reads == 1 }

        tapSky()
        compose.waitForIdle()
        assertFalse(dayShows())

        runBlocking { settings.update { it.copy(world = details) } }
        compose.waitUntil { offersDay() }
        tapSky()
        compose.waitUntil { dayShows() }
        compose.onNodeWithText("A busy half hour. The sky clears when the phone rests.").assertIsDisplayed()
        compose
            .onNodeWithText("In apps today: 25 min\nIn the last hour: 25 min\nUnlocks today: 3\nYour daily goal: 2 h")
            .assertIsDisplayed()
        // Nothing more was read for it.
        assertEquals(1, usage.reads)

        compose.onNodeWithText("► Close").performClick()
        compose.waitUntil { !dayShows() }
        // Home ends it, like any other view.
        tapSky()
        compose.waitUntil { dayShows() }
        resetKey++
        compose.waitUntil { !dayShows() }
        tapSky()
        compose.waitUntil { dayShows() }
        compose.onNodeWithText("► Settings").performClick()
        compose.waitUntil { !dayShows() }
        assertEquals(listOf(HomeSettingsPage.World), settingsPages)
    }

    @Test
    fun `no Your day while the sky doesn't react, even if chosen`() {
        val usage = FakeUsage(busyDay)
        val settings = showRoute(WorldSettings(details = true), usage)

        tapSky()
        compose.waitForIdle()
        assertFalse(dayShows())
        runBlocking {
            settings.update {
                it.copy(
                    world = WorldSettings(enabled = false, habits = true, details = true),
                )
            }
        }
        compose.waitForIdle()
        tapSky()
        compose.waitForIdle()
        assertFalse(dayShows())
        assertEquals(0, usage.reads)
    }

    @Test
    fun `TalkBack opens Your day, which says when the usage access is missing`() {
        val usage = FakeUsage(busyDay, granted = false)
        showRoute(details, usage)
        compose.waitUntil { usage.reads == 1 }

        compose.waitUntil { offersDay() }
        val action =
            home
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .single { it.label == "Your day" }
        compose.runOnIdle { action.action() }

        compose.waitUntil { dayShows() }
        compose.onNodeWithText("Usage access is missing, so the sky can't see your day.").assertIsDisplayed()
        compose.onNodeWithText("In apps today", substring = true).assertDoesNotExist()
    }

    @Test
    fun `leaving home closes Your day`() {
        val usage = FakeUsage(busyDay)
        val owner = TestLifecycle()
        showRoute(details, usage, owner)
        compose.waitUntil { usage.reads == 1 }
        tapSky()
        compose.waitUntil { dayShows() }

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }

        compose.waitUntil { !dayShows() }
    }

    /** The calm moving sky at night, its stars twinkling. */
    private val movingNight = SkyScene(time = SkyTime.Night, lively = true, moonPhase = 0.3f, seed = 5)

    /** Home as drawn, also while "Your day" lies over it in a window of its own. */
    private fun homePixels(): List<Int> =
        home
            .captureToImage()
            .toPixelMap()
            .buffer
            .toList()

    /** Whether the moving sky goes on for three seconds now. */
    private fun skyMoves(): Boolean {
        // With the clock moved by hand, a change made between frames (a tap) is only sent on here.
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(300)
        val before = homePixels()
        compose.mainClock.advanceTimeBy(3_000)
        return homePixels() != before
    }

    @Test
    fun `the moving sky holds still while Your day is open, and goes on after it`() {
        sky = movingNight
        val usage = FakeUsage(busyDay)
        val owner = TestLifecycle()
        showRoute(details, usage, owner)
        compose.waitUntil { usage.reads == 1 }
        compose.waitUntil { offersDay() }
        // The sky's frame loop runs on the test's clock only when it starts after this, as home shows again.
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        assertTrue(skyMoves(), "on home")

        tapSky()
        compose.mainClock.advanceTimeBy(300)
        assertTrue(dayShows())
        assertFalse(skyMoves(), "under Your day")

        compose.onNodeWithText("► Close").performClick()
        compose.mainClock.advanceTimeBy(300)
        assertFalse(dayShows())
        assertTrue(skyMoves(), "after Your day")
    }

    @Test
    fun `Your day says the stars are out only where the sky shows them`() {
        sky = movingNight
        // Six minutes in apps: a few clouds, and still a calm evening.
        val usage = FakeUsage(lately(6))
        showRoute(details, usage)
        compose.waitUntil { usage.reads == 1 }
        compose.waitUntil { offersDay() }
        tapSky()
        compose.waitUntil { dayShows() }
        compose.onNodeWithText("Calm for three hours: the stars are out.").assertIsDisplayed()

        // Overcast weather hides the stars, so it says what the clouds say.
        sky = movingNight.copy(weather = SkyWeather.Cloudy)
        compose.waitUntil { compose.onAllNodesWithText("A few light clouds.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Calm for three hours: the stars are out.").assertDoesNotExist()

        // By day there are none either.
        compose.onNodeWithText("► Close").performClick()
        sky = movingNight.copy(time = SkyTime.Day)
        tapSky()
        compose.waitUntil { dayShows() }
        compose.onNodeWithText("A few light clouds.").assertIsDisplayed()
    }
}

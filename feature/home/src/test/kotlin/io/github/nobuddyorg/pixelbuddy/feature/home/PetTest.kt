package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.Application
import android.content.Intent
import android.os.BatteryManager
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetKind
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSkin
import io.github.nobuddyorg.pixelbuddy.core.data.world.Finds
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.FindLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetAnimation
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetCare
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetLook
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetPlays
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetSize
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetSprites
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.petPixel
import io.github.nobuddyorg.pixelbuddy.core.designsystem.rememberMotionAllowed
import io.github.nobuddyorg.pixelbuddy.core.testing.TestLifecycle
import io.github.nobuddyorg.pixelbuddy.core.testing.assertAccessible
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.Collections
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The pixel pet on home (#94): its mood, its scripts and its hello. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class PetTest {
    @get:Rule
    val compose = createComposeRule()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    // The mood, worked out from what home knows.

    private val noon = LocalTime.NOON
    private val halfFull = BatteryState(50, charging = false)

    private fun mood(
        time: LocalTime = noon,
        battery: BatteryState? = halfFull,
        world: WorldMood? = null,
        dizzy: Boolean = false,
    ) = PetMoods.of(time, battery, world, dizzy)

    @Test
    fun `by the clock it sleeps from ten at night until seven`() {
        assertEquals(PetMood.Happy, mood(LocalTime.of(21, 59)))
        assertEquals(PetMood.Sleepy, mood(LocalTime.of(22, 0)))
        assertEquals(PetMood.Sleepy, mood(LocalTime.of(6, 59)))
        assertEquals(PetMood.Happy, mood(LocalTime.of(7, 0)))
    }

    @Test
    fun `plugged in it snacks, but at night it sleeps on, and a full battery is no snack`() {
        assertEquals(PetMood.Charging, mood(battery = BatteryState(40, charging = true)))
        assertEquals(PetMood.Sleepy, mood(LocalTime.of(23, 0), BatteryState(40, charging = true)))
        assertEquals(PetMood.Happy, mood(battery = BatteryState(100, charging = false, full = true)))
    }

    @Test
    fun `a low battery makes it tired, like the red HP bar`() {
        assertEquals(PetMood.Tired, mood(battery = BatteryState(14, charging = false)))
        assertEquals(PetMood.Happy, mood(battery = BatteryState(15, charging = false)))
        assertEquals(PetMood.Sleepy, mood(LocalTime.of(23, 0), BatteryState(14, charging = false)))
        // Without a reading: awake by day, asleep at night.
        assertEquals(PetMood.Happy, mood(battery = null))
        assertEquals(PetMood.Sleepy, mood(LocalTime.of(2, 0), battery = null))
    }

    @Test
    fun `it follows the pixel world's day - asleep when calm, resting under a few clouds, lively when busy`() {
        assertEquals(PetMood.Sleepy, mood(world = WorldMood.Sleeping))
        assertEquals(PetMood.Resting, mood(world = WorldMood.Resting))
        assertEquals(PetMood.Happy, mood(world = WorldMood.Lively))
    }

    @Test
    fun `the night and the battery win over the world's day`() {
        assertEquals(PetMood.Sleepy, mood(LocalTime.of(23, 0), world = WorldMood.Lively))
        assertEquals(PetMood.Tired, mood(battery = BatteryState(10, charging = false), world = WorldMood.Sleeping))
        assertEquals(PetMood.Charging, mood(battery = BatteryState(40, charging = true), world = WorldMood.Resting))
    }

    // The pet on screen.

    private val frames = mutableListOf<PetFrame>()
    private val frameTimes = mutableListOf<Long>()
    private val pauses = mutableListOf<Long>()

    private var shownMood by mutableStateOf(PetMood.Happy)
    private var covered by mutableStateOf(false)
    private var shakes by mutableIntStateOf(0)
    private var dizziness by mutableIntStateOf(1)
    private var homePresses by mutableIntStateOf(0)

    private fun show(
        mood: PetMood = PetMood.Happy,
        name: String? = "Pixel",
        lifecycle: LifecycleOwner? = null,
    ) {
        shownMood = mood
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides (lifecycle ?: LocalLifecycleOwner.current)) {
                HomePet(
                    mood = shownMood,
                    colors = PetSkin.Ember.petColors(),
                    name = name,
                    still = !rememberMotionAllowed(),
                    paused = covered,
                    shakes = shakes,
                    dizziness = dizziness,
                    onFrame = {
                        frames += it
                        frameTimes += compose.mainClock.currentTime
                    },
                    onPause = { pauses += compose.mainClock.currentTime },
                    resetKey = homePresses,
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private val pet get() = compose.onNodeWithContentDescription("Pixel, your pixel pet")

    private fun bubbleShows() =
        compose
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.TestTag), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .any { it.config[SemanticsProperties.TestTag] == PET_BUBBLE }

    @Test
    fun `TalkBack reads its name and mood, and can say hello`() {
        show(PetMood.Sleepy)

        pet
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Sleeping"))
            .assert(
                SemanticsMatcher("can say hello") {
                    it.config.getOrNull(SemanticsActions.OnClick)?.label == "Say hello"
                },
            )
        compose.assertAccessible(48 * compose.density.density)
    }

    @Test
    fun `without a name it is just your pixel pet`() {
        show(name = null)

        compose.onNodeWithContentDescription("Your pixel pet").assertExists()
    }

    @Test
    fun `a tap says hello - two hops and happy eyes with its name in a bubble, then it rests`() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        frames.clear()
        assertFalse(bubbleShows())

        pet.performClick()
        compose.mainClock.advanceTimeBy(1_000)

        // The idle script it was in may show one more frame as the tap comes in (CI saw [Hop, Hop, Rest, Hop]); the
        // hello follows right after it.
        val hello = listOf(PetFrame.Hop, PetFrame.Rest, PetFrame.Hop, PetFrame.Happy)
        assertTrue(Collections.indexOfSubList(frames.take(hello.size + 2), hello) >= 0, "$frames")
        assertTrue(bubbleShows())
        compose.mainClock.advanceTimeBy(2_000)
        assertFalse(bubbleShows())
        // Then its own short script.
        compose.mainClock.advanceTimeBy(15_000)
        assertTrue(PetFrame.Blink in frames)
    }

    @Test
    fun `asleep it only peeks for a hello, and no heart`() {
        compose.mainClock.autoAdvance = false
        show(PetMood.Sleepy, name = null)
        compose.mainClock.advanceTimeBy(15_000)
        frames.clear()

        compose.onNodeWithContentDescription("Your pixel pet").performClick()
        compose.mainClock.advanceTimeBy(500)

        // Like awake: the sleep script it was in may show one more frame as the tap comes in (a local run saw
        // SleepBreath first); the peek follows right after it.
        assertTrue(PetFrame.Peek in frames.take(2), "$frames")
        // No name and asleep: nothing to say in a bubble.
        assertFalse(bubbleShows())
    }

    /** For each rest between scripts as it started, how long until the next script showed its first frame. */
    private fun restsUntilNextScript(): List<Long> =
        pauses.mapNotNull { rest -> frameTimes.firstOrNull { it > rest }?.minus(rest) }

    @Test
    fun `while home is on screen it does a little something again 2 to 5 seconds after each script`() {
        PetMood.entries.forEach { mood ->
            compose.mainClock.autoAdvance = false
            shownMood = mood
            if (mood == PetMood.Happy) show() else compose.waitForIdle()
            // The frame that brings the new mood can still end the old mood's step with a rest, just before the
            // new script starts: count only what comes after it.
            compose.mainClock.advanceTimeByFrame()
            frames.clear()
            frameTimes.clear()
            pauses.clear()

            compose.mainClock.advanceTimeBy(60_000)

            val rests = restsUntilNextScript()
            assertTrue(rests.size >= 5, "$mood: $rests")
            assertTrue(rests.all { it in 2_000L..5_000L }, "$mood: $rests")
        }
    }

    @Test
    fun `a tap in a rest says hello at once`() {
        compose.mainClock.autoAdvance = false
        show()
        // Until it rests after a script.
        while (pauses.isEmpty() || pauses.last() < frameTimes.last()) compose.mainClock.advanceTimeBy(100)
        frames.clear()

        pet.performClick()
        // A frame or two: no waiting for the rest to end.
        compose.mainClock.advanceTimeBy(50)

        assertEquals(PetFrame.Hop, frames.firstOrNull())
    }

    @Test
    fun `nothing plays while home isn't resumed, and it plays again when it is`() {
        compose.mainClock.autoAdvance = false
        val owner = TestLifecycle(Lifecycle.State.STARTED)
        show(lifecycle = owner)
        compose.mainClock.advanceTimeBy(15_000)
        assertEquals(emptyList(), frames)

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeBy(15_000)
        assertTrue(frames.isNotEmpty())

        // Behind an app nothing plays, also no rests and idle scripts.
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        val played = frames.size
        compose.mainClock.advanceTimeBy(60_000)
        assertEquals(played, frames.size)

        // Back home, e.g. after an app: the script plays once more, without a hello.
        frames.clear()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeBy(15_000)
        assertEquals(PetFrame.Rest, frames.first())
        assertTrue(PetFrame.Happy !in frames)
    }

    @Test
    fun `nothing plays while something covers home, and it plays again once it is gone (#166)`() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        assertTrue(frames.isNotEmpty())

        Snapshot.withMutableSnapshot { covered = true }
        compose.mainClock.advanceTimeByFrame()
        val played = frames.size
        compose.mainClock.advanceTimeBy(60_000)
        assertEquals(played, frames.size)

        Snapshot.withMutableSnapshot { covered = false }
        compose.mainClock.advanceTimeBy(15_000)
        assertTrue(frames.size > played)
    }

    @Test
    fun `a new mood plays its own script`() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        frames.clear()

        shownMood = PetMood.Sleepy
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(3_000)

        // A step of the happy idle script that was due in the very frame of the change may still show first: at most
        // one, as its little script is cut short; then the sleepy script from its start.
        val sleepy = frames.indexOf(PetFrame.Sleep)
        assertTrue(sleepy in 0..1, "$frames")
        assertEquals(listOf(PetFrame.Sleep, PetFrame.SleepBreath, PetFrame.Sleep), frames.drop(sleepy).take(3))
    }

    @Test
    fun `with animations removed it holds still, and a tap shows happy eyes for a moment`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        assertEquals(emptyList(), frames)

        pet.performClick()
        compose.mainClock.advanceTimeBy(60_000)

        // One picture for the hello, and no idle scripts.
        assertEquals(listOf(PetFrame.Happy), frames)
        assertEquals(emptyList(), pauses)
    }

    @Test
    fun `the battery saver stills it, and it plays again once that is off`() {
        val power = shadowOf(app.getSystemService(PowerManager::class.java))
        power.setIsPowerSaveMode(true)
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        assertEquals(emptyList(), frames)

        power.setIsPowerSaveMode(false)
        app.sendBroadcast(Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        shadowOf(Looper.getMainLooper()).idle()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(15_000)

        assertTrue(frames.isNotEmpty())
    }

    // The pet with what it reads itself.

    private fun battery(
        level: Int,
        plugged: Int = 0,
    ) = Intent(Intent.ACTION_BATTERY_CHANGED)
        .putExtra(BatteryManager.EXTRA_LEVEL, level)
        .putExtra(BatteryManager.EXTRA_SCALE, 100)
        .putExtra(BatteryManager.EXTRA_PLUGGED, plugged)

    private fun showLive(
        at: LocalDateTime = LocalDateTime.of(2026, 11, 30, 12, 0),
        world: WorldMood? = null,
        sky: SkyScene? = null,
    ) = compose.setContent {
        PixelBuddyTheme(PixelBuddyStyle(movingSky = sky)) {
            LivePixelPet(
                PetSettings(enabled = true, name = "Pixel"),
                remember { mutableStateOf(at.atZone(ZoneOffset.UTC)) },
                world,
            )
        }
    }

    private fun assertMood(text: String) {
        pet.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text))
    }

    @Test
    fun `plugging in makes it snack, a low battery makes it tired`() {
        showLive()
        app.sendBroadcast(battery(60))
        assertMood("Wide awake")

        app.sendBroadcast(battery(60, BatteryManager.BATTERY_PLUGGED_USB))
        assertMood("Snacking while the phone charges")

        app.sendBroadcast(battery(9))
        assertMood("Tired, the battery is low")
    }

    @Test
    fun `under the sky's early winter night it stays awake, so the world's mood shows in the evening`() {
        showLive(
            at = LocalDateTime.of(2026, 12, 15, 17, 30),
            world = WorldMood.Lively,
            sky = SkyScene(time = SkyTime.Night),
        )
        assertMood("Wide awake")
    }

    @Test
    fun `under a light summer sky it still goes to bed at ten`() {
        showLive(at = LocalDateTime.of(2026, 6, 30, 22, 30), sky = SkyScene(time = SkyTime.Dusk))
        assertMood("Sleeping")
    }

    @Test
    fun `under a few clouds of the day it rests`() {
        showLive(world = WorldMood.Resting)
        assertMood("Resting")
    }

    @Test
    fun `right to left the hello's bubble grows from the pet towards the middle and stays on screen`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                // At the start of the row as on home, which right to left is near the screen's right edge.
                Box(contentAlignment = Alignment.BottomStart, modifier = Modifier.fillMaxSize()) {
                    HomePet(
                        mood = PetMood.Happy,
                        colors = PetSkin.Ember.petColors(),
                        name = "Pixel",
                        still = false,
                        modifier = Modifier.padding(start = 16.dp),
                    )
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        pet.performClick()
        compose.mainClock.advanceTimeBy(1_000)

        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot
        val bubble = compose.onNodeWithTag(PET_BUBBLE, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(bubble.left >= screen.left && bubble.right <= screen.right, "$bubble on $screen")
        // It ends where the pet starts, as it starts there left to right.
        assertEquals(pet.fetchSemanticsNode().boundsInRoot.right, bubble.right, absoluteTolerance = 0.5f)
    }

    // Its walks along the row (#94)

    private val spot = mutableIntStateOf(0)

    /** The pet at the bottom of the screen, free to walk across it, standing [from] its pixels in. */
    private fun showWalking(
        mood: PetMood = PetMood.Happy,
        from: Int = 0,
        lane: (Int) -> PetLane.Span = { PetLane.Span(0, it) },
        lifecycle: LifecycleOwner? = null,
        direction: LayoutDirection = LayoutDirection.Ltr,
        fromEnd: Boolean = false,
        size: Dp = PetSize,
        dizziness: Int = 1,
    ) {
        spot.intValue = from
        shownMood = mood
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(
                LocalLifecycleOwner provides (lifecycle ?: LocalLifecycleOwner.current),
                LocalLayoutDirection provides direction,
            ) {
                Box(contentAlignment = Alignment.BottomStart, modifier = Modifier.fillMaxSize()) {
                    HomePet(
                        mood = shownMood,
                        colors = PetSkin.Ember.petColors(),
                        name = "Pixel",
                        still = !rememberMotionAllowed(),
                        lane = lane,
                        fromEnd = fromEnd,
                        size = size,
                        spot = spot,
                        dizziness = dizziness,
                        onFrame = { frames += it },
                    )
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun petBounds() = pet.fetchSemanticsNode().boundsInRoot

    private val screen get() = compose.onRoot().fetchSemanticsNode().boundsInRoot

    private val pixel get() = compose.density.petPixel()

    @Test
    fun `awake it walks along the row in whole pixels of its own, and stays on it`() {
        showWalking()
        val before = petBounds()

        compose.mainClock.advanceTimeBy(8_000)

        val after = petBounds()
        assertTrue(spot.intValue >= PetAnimation.MIN_WALK, "${spot.intValue}")
        assertEquals(before.left + spot.intValue * pixel, after.left, absoluteTolerance = 0.5f)
        assertTrue(after.right <= screen.right, "$after on $screen")
        assertTrue(PetFrame.Walk in frames && PetFrame.WalkStep in frames)
        // Then it goes on with a little something every few seconds, and stays on the row.
        repeat(30) {
            compose.mainClock.advanceTimeBy(2_000)
            val now = petBounds()
            assertTrue(now.left >= screen.left && now.right <= screen.right, "$now on $screen")
        }
    }

    @Test
    fun `from the end of its lane it walks back, and never past either end`() {
        // Its lane ends 300 dp in; it stood further, where a wider lane once let it.
        val lane = (300 * compose.density.density).toInt()
        showWalking(from = 10_000, lane = { PetLane.Span(0, lane) })
        val end = petBounds()
        assertTrue(end.right <= lane, "$end in $lane")
        assertTrue(end.right > lane - pixel, "$end in $lane")

        compose.mainClock.advanceTimeBy(8_000)

        val after = petBounds()
        assertTrue(after.left < end.left && after.left >= 0f, "$after")
    }

    @Test
    fun `at the end of its lane it stands at the end, walks towards the start, and never past either end`() {
        val density = compose.density.density
        val start = (40 * density).toInt()
        val end = (340 * density).toInt()
        showWalking(lane = { PetLane.Span(start, end - start) }, fromEnd = true)
        val first = petBounds()
        assertTrue(first.right <= end + 0.5f && first.right > end - pixel, "$first, $start to $end")

        compose.mainClock.advanceTimeBy(8_000)

        val after = petBounds()
        assertTrue(spot.intValue >= PetAnimation.MIN_WALK, "${spot.intValue}")
        assertEquals(first.left - spot.intValue * pixel, after.left, absoluteTolerance = 0.5f)
        repeat(30) {
            compose.mainClock.advanceTimeBy(2_000)
            val now = petBounds()
            assertTrue(now.left >= start - 0.5f && now.right <= end + 0.5f, "$now, $start to $end")
        }
    }

    @Test
    fun `its size is drawn in whole pixels of its own, bigger pixels for a bigger pet`() {
        showWalking(size = 72.dp)
        val big = petBounds()

        assertEquals(compose.density.petPixel(72.dp) * PetSprites.SIZE.toFloat(), big.width, 0.5f)
        assertTrue(compose.density.petPixel(72.dp) > compose.density.petPixel())
    }

    @Test
    fun `dizzy it wobbles from side to side, a few pixels, and stays on its spot`() {
        showWalking(PetMood.Dizzy, from = 5, dizziness = PetAnimation.MAX_DIZZINESS)
        val still = petBounds().left
        val lefts = mutableSetOf<Float>()
        repeat(300) {
            compose.mainClock.advanceTimeBy(50)
            lefts += petBounds().left
        }

        assertEquals(5, spot.intValue)
        assertTrue(lefts.size >= 3, "$lefts")
        assertTrue(lefts.any { it < still } && lefts.any { it > still }, "$lefts from $still")
        val far = PetAnimation.MAX_DIZZINESS * pixel + 0.5f
        assertTrue(lefts.all { kotlin.math.abs(it - still) <= far }, "$lefts from $still")
    }

    @Test
    fun `in a lane narrower than two of it, it stays put`() {
        showWalking(lane = { PetLane.Span(0, (90 * compose.density.density).toInt()) })

        compose.mainClock.advanceTimeBy(15_000)

        assertEquals(0, spot.intValue)
        assertTrue(PetFrame.Walk !in frames)
    }

    @Test
    fun `asleep, tired or snacking it stays where it is`() {
        showWalking(PetMood.Sleepy, from = 5)
        val before = petBounds()
        listOf(PetMood.Sleepy, PetMood.Tired, PetMood.Charging).forEach { mood ->
            shownMood = mood
            compose.waitForIdle()

            compose.mainClock.advanceTimeBy(15_000)

            assertEquals(5, spot.intValue, "$mood")
            assertEquals(before, petBounds(), "$mood")
        }
        assertTrue(PetFrame.Walk !in frames && PetFrame.WalkStep !in frames)
    }

    @Test
    fun `it doesn't walk while home isn't resumed, and walks on from its spot when it is again`() {
        val owner = TestLifecycle(Lifecycle.State.STARTED)
        showWalking(from = 5, lifecycle = owner)
        compose.mainClock.advanceTimeBy(15_000)
        assertEquals(5, spot.intValue)

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeBy(8_000)
        val walked = spot.intValue
        assertTrue(walked != 5)

        // Behind an app it holds still, and back home it goes on from there.
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.mainClock.advanceTimeBy(15_000)
        assertEquals(walked, spot.intValue)
        frames.clear()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(walked, spot.intValue)
    }

    @Test
    fun `with animations removed it doesn't walk`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        showWalking(from = 5)
        val before = petBounds()

        compose.mainClock.advanceTimeBy(15_000)
        pet.performClick()
        compose.mainClock.advanceTimeBy(15_000)

        assertEquals(5, spot.intValue)
        assertEquals(before, petBounds())
    }

    @Test
    fun `right to left it walks from the right towards the left`() {
        showWalking(direction = LayoutDirection.Rtl)
        val before = petBounds()
        assertEquals(screen.right, before.right, absoluteTolerance = 0.5f)

        compose.mainClock.advanceTimeBy(8_000)

        val after = petBounds()
        assertEquals(before.right - spot.intValue * pixel, after.right, absoluteTolerance = 0.5f)
        assertTrue(after.left >= screen.left)
    }

    /** Taps the pet where it stands now and returns the hello's bubble. */
    private fun sayHello(): androidx.compose.ui.geometry.Rect {
        pet.performClick()
        compose.mainClock.advanceTimeBy(1_000)
        return compose.onNodeWithTag(PET_BUBBLE, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    }

    /** At the far end of the row, a tap says hello there; the bubble grows back towards the middle, on screen. */
    private fun helloAtTheFarEnd(direction: LayoutDirection) {
        showWalking(from = 10_000, direction = direction)
        val at = petBounds()

        val bubble = sayHello()

        assertEquals(at, petBounds())
        assertTrue(bubble.left >= screen.left && bubble.right <= screen.right, "$bubble on $screen")
        assertTrue(bubble.bottom <= at.top)
        // From the pet's outer side back towards the middle.
        if (direction == LayoutDirection.Ltr) {
            assertEquals(at.right, bubble.right, absoluteTolerance = 0.5f)
        } else {
            assertEquals(at.left, bubble.left, absoluteTolerance = 0.5f)
        }
    }

    @Test
    fun `a tap at the far end says hello there, the bubble growing back on screen`() =
        helloAtTheFarEnd(LayoutDirection.Ltr)

    @Test
    fun `right to left a tap at the far end says hello there, the bubble growing back on screen`() =
        helloAtTheFarEnd(LayoutDirection.Rtl)

    @Test
    fun `after a walk a tap says hello where it went`() {
        showWalking()
        compose.mainClock.advanceTimeBy(8_000)
        val at = petBounds()
        assertTrue(at.left > 0f)

        val bubble = sayHello()

        assertEquals(at.left, bubble.left, absoluteTolerance = 0.5f)
        assertTrue(bubble.right <= screen.right)
    }

    private fun screenshotHello(
        file: String,
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                // Room above for the bubble, on the orange of the sky's lower end, where the pet sits on home.
                Box(
                    contentAlignment = Alignment.BottomStart,
                    modifier = Modifier.background(PixelBuddyColors.Orange).size(200.dp, 120.dp).padding(16.dp),
                ) {
                    HomePet(PetMood.Happy, PetSkin.Mint.petColors(), "Pixel", still = false)
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithContentDescription("Pixel, your pixel pet").performClick()
        // Past the hops, on the happy eyes.
        compose.mainClock.advanceTimeBy(1_000)

        compose.onRoot().captureRoboImage(file)
    }

    @Test
    fun `screenshot a hello with its name`() = screenshotHello("HomePet_hello.png")

    @Test
    fun `screenshot a hello with its name, right to left`() =
        screenshotHello("HomePet_hello_rtl.png", LayoutDirection.Rtl)

    // Its kind (#323)

    @Test
    fun `each kind of pet is drawn as the design system's look of the same name`() {
        assertEquals(PetKind.entries.map { it.name }, PetLook.entries.map { it.name })
        PetKind.entries.forEach { kind -> assertEquals(kind.name, kind.look.name) }
    }

    @Test
    fun `screenshot each kind on home, as chosen in its settings`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.background(PixelBuddyColors.Orange).padding(16.dp),
            ) {
                PetKind.entries.take(5).forEach { kind -> HomeKind(kind) }
            }
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithContentDescription("Bunny, your pixel pet").assertExists()
        compose.onRoot().captureRoboImage("HomePet_kinds.png")
    }

    @Test
    fun `screenshot the eight kinds that came later on home (#325)`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.background(PixelBuddyColors.Orange).padding(16.dp),
            ) {
                PetKind.entries.drop(5).chunked(4).forEach { kinds ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        kinds.forEach { kind -> HomeKind(kind) }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithContentDescription("Octopus, your pixel pet").assertExists()
        compose.onRoot().captureRoboImage("HomePet_kinds_more.png")
    }

    /** A mint pet of [kind] on home, named after it, at noon. */
    @Composable
    private fun HomeKind(kind: PetKind) =
        LivePixelPet(
            PetSettings(enabled = true, skin = PetSkin.Mint, kind = kind, name = kind.name),
            remember { mutableStateOf(LocalDateTime.of(2026, 11, 30, 12, 0).atZone(ZoneOffset.UTC)) },
            world = null,
        )

    // Shaken, it gets angry

    private val shouts =
        listOf(
            "GRRR!",
            "HEY!",
            "#@%&!",
            "ARGH!",
            "STOP IT!",
            "HMPF!",
            "RAWR!",
            "NOPE!",
            "BAH!",
            "OI!",
            "QUIT IT!",
            "KA-BOOM!",
        )

    private fun shake() {
        Snapshot.withMutableSnapshot { shakes++ }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun shoutShown(): String? =
        compose
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.TestTag), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .firstOrNull { it.config[SemanticsProperties.TestTag] == PET_BUBBLE }
            ?.let { bubble ->
                compose
                    .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
                    .fetchSemanticsNodes()
                    .map { it.config[SemanticsProperties.Text].joinToString() }
                    .firstOrNull { it in shouts }
                    ?: bubble.id.toString()
            }

    @Test
    fun `shaken it stomps around shouting a word, then goes on in its mood`() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        frames.clear()

        shake()
        // A few different words while it stomps, one after the other.
        compose.mainClock.advanceTimeBy(100)
        pet.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Angry, you shook it"))
        val words = mutableListOf<String?>()
        repeat(16) {
            compose.mainClock.advanceTimeBy(150)
            words += shoutShown()
        }
        assertTrue(words.first() in shouts, "$words")
        assertTrue(words.filterNotNull().distinct().size >= 3, "$words")
        compose.mainClock.advanceTimeBy(2_000)

        assertTrue(PetFrame.Stomp in frames && PetFrame.StompOther in frames && PetFrame.Angry in frames, "$frames")
        assertEquals(null, shoutShown())
        pet.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Wide awake"))
    }

    @Test
    fun `asleep it wakes up angry when shaken, and sleeps on`() {
        compose.mainClock.autoAdvance = false
        show(PetMood.Sleepy)
        compose.mainClock.advanceTimeBy(15_000)
        frames.clear()

        shake()
        // A step of its sleep that was due in the shake's frame still shows then; the tantrum starts with the next.
        val shaken = frames.size
        compose.mainClock.advanceTimeBy(5_000)

        val after = frames.drop(shaken)
        assertTrue(shaken <= 1, "$frames")
        assertEquals(PetFrame.Stomp, after.first(), "$frames")
        assertTrue(PetFrame.Sleep in after.dropWhile { it != PetFrame.Angry })
    }

    @Test
    fun `without animations it only glares, with its word`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(1_000)
        frames.clear()

        shake()
        compose.mainClock.advanceTimeBy(300)

        assertEquals(listOf(PetFrame.Angry), frames)
        assertTrue(shoutShown() in shouts)
    }

    @Test
    fun `screenshot angry, shouting`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(
                contentAlignment = Alignment.BottomStart,
                modifier = Modifier.background(PixelBuddyColors.Orange).size(200.dp, 120.dp).padding(16.dp),
            ) {
                HomePet(PetMood.Happy, PetSkin.Mint.petColors(), "Pixel", still = false, shakes = shakes)
            }
        }
        compose.mainClock.advanceTimeByFrame()
        shake()
        // On the glare after the stomps.
        compose.mainClock.advanceTimeBy(PetAnimation.STOMPS * 2 * PetAnimation.STOMP_MILLIS + 300)

        compose.onRoot().captureRoboImage("HomePet_angry.png")
    }

    // Cared for: a long press opens its menu, TalkBack has the cares as actions.

    private fun hasPaneTitle(title: String) = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, title)

    private fun menuShows() = compose.onAllNodes(hasPaneTitle("Pixel")).fetchSemanticsNodes().isNotEmpty()

    private fun care(label: String) {
        pet.performTouchInput { longClick() }
        compose.mainClock.advanceTimeBy(500)
        assertTrue(menuShows())
        compose.onNodeWithText("► $label").performClick()
        compose.mainClock.advanceTimeByFrame()
        assertFalse(menuShows())
    }

    @Test
    fun `a long press opens its menu, and a treat makes it eat, with a heart at the end`() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        frames.clear()

        care("Give a treat")
        // It watches the treat drop by its side and hops for joy.
        compose.mainClock.advanceTimeBy(1_500)
        assertTrue(PetFrame.LookUp in frames && PetFrame.Hop in frames, "$frames")
        assertFalse(bubbleShows())
        // Then it eats, bite by bite, chewing with its mouth open and shut.
        compose.mainClock.advanceTimeBy(2_500)
        assertTrue(
            frames.count { it == PetFrame.Munch } >= 4 && frames.count { it == PetFrame.MunchDown } >= 4,
            "$frames",
        )
        compose.mainClock.advanceTimeBy(3_000)

        assertEquals(PetFrame.Happy, frames.last())
        assertTrue(bubbleShows())
        // Then it rests and goes on in its mood.
        compose.mainClock.advanceTimeBy(2_000)
        assertFalse(bubbleShows())
        compose.mainClock.advanceTimeBy(15_000)
        assertTrue(frames.takeLast(5).none { it == PetFrame.LookUp || it == PetFrame.Munch }, "$frames")
    }

    @Test
    fun `petted it purrs under the brush and shines with a heart, and a ball lands by its side without a lane`() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        frames.clear()

        care("Pet")
        compose.mainClock.advanceTimeBy(1_500)
        assertTrue(frames.count { it == PetFrame.Purr } >= 4, "$frames")
        assertFalse(bubbleShows())
        compose.mainClock.advanceTimeBy(3_000)
        assertTrue(bubbleShows())
        compose.mainClock.advanceTimeBy(6_000)
        frames.clear()

        // It has no lane here, so it plays where it stands; the row has room for the ball by its side (#347).
        care("Play ball")
        compose.mainClock.advanceTimeBy(5_000)
        assertTrue(PetFrame.LookUp in frames && PetFrame.Hop in frames, "$frames")
        assertTrue(frames.none { it == PetFrame.Walk || it == PetFrame.LookAbove }, "$frames")
    }

    @Test
    fun `with room the ball lands by its side and it fetches it where it stands (#347)`() {
        showWalking(from = 5)
        frames.clear()

        care("Play ball")
        // The ball lands by its side and bounces there, and it looks at it.
        compose.mainClock.advanceTimeBy(2_000)
        assertTrue(PetFrame.LookUp in frames && PetFrame.Look in frames, "$frames")
        // It hops, takes it in its mouth, drops it, hops and kicks it away; a heart at the end.
        compose.mainClock.advanceTimeBy(3_000)
        assertTrue(PetFrame.Hop in frames && PetFrame.WalkStep in frames, "$frames")
        assertFalse(bubbleShows())
        compose.mainClock.advanceTimeBy(1_500)
        assertEquals(PetFrame.Happy, frames.last())
        assertTrue(bubbleShows())
        // All where it stood, and never with the ball on its head.
        assertEquals(5, spot.intValue)
        assertTrue(frames.none { it == PetFrame.Walk || it == PetFrame.LookAbove }, "$frames")
    }

    @Test
    fun `in a lane too short to walk, the ball still lands by its side (#347)`() {
        showWalking(lane = { PetLane.Span(0, (90 * compose.density.density).toInt()) })
        frames.clear()

        care("Play ball")
        compose.mainClock.advanceTimeBy(6_500)

        assertTrue(PetFrame.Hop in frames && PetFrame.WalkStep in frames, "$frames")
        assertTrue(frames.none { it == PetFrame.Walk || it == PetFrame.LookAbove }, "$frames")
        assertEquals(0, spot.intValue)
        assertTrue(bubbleShows())
    }

    @Test
    fun `Home closes its menu, like any other on home`() {
        compose.mainClock.autoAdvance = false
        show()
        pet.performTouchInput { longClick() }
        compose.mainClock.advanceTimeBy(500)
        assertTrue(menuShows())

        homePresses++
        compose.mainClock.advanceTimeBy(100)

        assertFalse(menuShows())
    }

    @Test
    fun `Back or a tap outside closes the menu, and nothing plays for it`() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)

        pet.performTouchInput { longClick() }
        compose.mainClock.advanceTimeBy(500)
        assertTrue(menuShows())
        compose.onNodeWithText("► Pet").assertExists()
        compose.onNodeWithText("► Play ball").assertExists()
        compose.onNodeWithText("► Wash").assertExists()
        compose.onNodeWithText("► Tuck in").assertExists()
        compose.onNodeWithText("► Brush teeth").assertExists()
        Espresso.pressBack()
        compose.mainClock.advanceTimeByFrame()
        assertFalse(menuShows())
        frames.clear()
        compose.mainClock.advanceTimeBy(10_000)

        assertTrue(frames.none { it == PetFrame.LookUp || it == PetFrame.Purr || it == PetFrame.LookAbove }, "$frames")
    }

    @Test
    fun `TalkBack can open its menu and has each care as an action of its own`() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        frames.clear()

        val node = pet.fetchSemanticsNode().config
        assertEquals("Care for it", node[SemanticsActions.OnLongClick].label)
        val actions = node[SemanticsActions.CustomActions]
        assertEquals(
            listOf("Give a treat", "Pet", "Play ball", "Wash", "Tuck in", "Brush teeth"),
            actions.map { it.label },
        )

        Snapshot.withMutableSnapshot { actions.first { it.label == "Pet" }.action() }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(1_500)

        assertTrue(PetFrame.Purr in frames, "$frames")
        assertFalse(menuShows())
    }

    @Test
    fun `asleep a care wakes it for a moment - it watches the ball, shows its heart and sleeps on`() {
        compose.mainClock.autoAdvance = false
        show(PetMood.Sleepy)
        compose.mainClock.advanceTimeBy(15_000)
        frames.clear()

        care("Play ball")
        compose.mainClock.advanceTimeBy(1_500)

        assertTrue(PetFrame.Peek in frames.take(2), "$frames")
        assertTrue(PetFrame.LookAbove in frames, "$frames")
        compose.mainClock.advanceTimeBy(4_500)
        assertTrue(bubbleShows())

        // Drowsy again, then it rests asleep, without a bubble.
        compose.mainClock.advanceTimeBy(1_800)
        assertEquals(PetFrame.Drowsy, frames.last(), "$frames")
        assertTrue(frames.none { it == PetFrame.Hop || it == PetFrame.Walk }, "$frames")
        assertFalse(bubbleShows())
    }

    @Test
    fun `with animations removed a care shows happy eyes and a heart for a moment`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(1_000)
        frames.clear()

        care("Give a treat")
        compose.mainClock.advanceTimeBy(300)

        assertEquals(listOf(PetFrame.Happy), frames)
        assertTrue(bubbleShows())
        compose.mainClock.advanceTimeBy(PetAnimation.HELLO_MILLIS)
        assertFalse(bubbleShows())
    }

    @Test
    fun `screenshot its menu`() {
        compose.setContent {
            Box(Modifier.background(PixelBuddyColors.Navy).padding(16.dp)) {
                PetMenuContent("Pixel", onCare = {})
            }
        }
        compose.onNode(hasPaneTitle("Pixel")).captureRoboImage("PetMenu.png")
    }

    /** The pet in a little piece of home, [care] picked [millis] ago; with a [lane] it has room to run. */
    private fun captureCare(
        care: String,
        millis: Long,
        file: String,
        lane: Boolean = false,
        at: Int = 0,
        mood: PetMood = PetMood.Happy,
    ) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(
                contentAlignment = Alignment.BottomStart,
                modifier = Modifier.background(PixelBuddyColors.Purple).size(240.dp, 140.dp).padding(16.dp),
            ) {
                HomePet(
                    mood,
                    PetSkin.Ember.petColors(),
                    "Pixel",
                    still = false,
                    lane = { if (lane) PetLane.Span(0, it) else PetLane.Span(0, 0) },
                    spot = remember { mutableIntStateOf(at) },
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        val pet = compose.onNodeWithContentDescription("Pixel, your pixel pet").fetchSemanticsNode().config
        Snapshot.withMutableSnapshot { pet[SemanticsActions.CustomActions].first { it.label == care }.action() }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(millis)

        compose.onRoot().captureRoboImage(file)
    }

    @Test
    fun `screenshot petted, the brush on its head`() {
        // In the second stroke, leaning into it.
        captureCare("Pet", 1_700, "HomePet_petted.png")
    }

    @Test
    fun `screenshot fed, biting into the drumstick at its mouth`() {
        captureCare("Give a treat", 1_750, "HomePet_fed_bite.png")
    }

    @Test
    fun `screenshot fed, chewing with the bitten drumstick by its cheek`() {
        captureCare("Give a treat", 2_300, "HomePet_fed.png")
    }

    @Test
    fun `screenshot playing, the ball bouncing right by its side`() {
        captureCare("Play ball", 900, "HomePet_ball.png", lane = true)
    }

    @Test
    fun `screenshot playing at the end of its lane, the ball by its other side`() {
        // Where its lane ends ahead of it, the ball lands on the side with room, and it turns to it (#347).
        captureCare("Play ball", 2_000, "HomePet_ball_end.png", lane = true, at = Int.MAX_VALUE)
    }

    @Test
    fun `screenshot playing, the ball fetched in its mouth`() {
        captureCare("Play ball", 3_000, "HomePet_ball_fetched.png", lane = true)
    }

    @Test
    fun `screenshot playing, the ball kicked away at the end`() {
        captureCare("Play ball", 4_950, "HomePet_ball_kicked.png", lane = true)
    }

    @Test
    fun `screenshot playing while it sleeps, the ball up above its head`() {
        // Asleep it doesn't fetch it: the ball comes down on its head, as it always has (#347).
        captureCare("Play ball", 1_900, "HomePet_ball_juggled.png", mood = PetMood.Sleepy)
    }

    @Test
    fun `screenshot washed, the shampoo bottle squeezed over its head`() {
        captureCare("Wash", 1_600, "HomePet_washed_shampoo.png")
    }

    @Test
    fun `screenshot washed, scrubbed into foam`() {
        captureCare("Wash", 2_700, "HomePet_washed_foam.png")
    }

    @Test
    fun `screenshot washed, shaking itself dry`() {
        captureCare("Wash", 4_600, "HomePet_washed_shake.png")
    }

    @Test
    fun `screenshot tucked in, asleep under its blanket`() {
        captureCare("Tuck in", 2_500, "HomePet_tucked_in.png")
    }

    @Test
    fun `screenshot its teeth brushed, grinning with froth`() {
        captureCare("Brush teeth", 1_100, "HomePet_teeth_brushed.png")
    }

    @Test
    fun `screenshot its teeth brushed, a gargle from the glass`() {
        captureCare("Brush teeth", 2_600, "HomePet_teeth_gargle.png")
    }

    // Now and then it plays with a find from its shelf (#200).

    private var playShelf by mutableStateOf(listOf(FindLook.Shell))
    private var playWaiting by mutableStateOf(false)

    /** The pet on home in [mood], playing in every idle moment it may, in a row with room by its side. */
    private fun showPlaying(mood: PetMood = PetMood.Happy) {
        shownMood = mood
        compose.mainClock.autoAdvance = false
        compose.setContent {
            HomePet(
                mood = shownMood,
                colors = PetSkin.Ember.petColors(),
                name = "Pixel",
                still = !rememberMotionAllowed(),
                shelf = playShelf,
                findWaiting = playWaiting,
                playChance = 1,
                onFrame = { frames += it },
            )
        }
        compose.mainClock.advanceTimeByFrame()
    }

    /** What TalkBack says it is doing, each time that changes over the next [millis]. */
    private fun statesFor(millis: Long): List<String> {
        val states = mutableListOf<String>()
        repeat((millis / 100).toInt()) {
            compose.mainClock.advanceTimeBy(100)
            val state =
                pet
                    .fetchSemanticsNode()
                    .config
                    .getOrNull(SemanticsProperties.StateDescription)
                    .orEmpty()
            if (states.lastOrNull() != state) states += state
        }
        return states
    }

    private fun List<String>.plays() = filter { it.startsWith("Plays with") }

    /** Changes what it has with [change], once a play still going has ended. */
    private fun then(change: () -> Unit) {
        Snapshot.withMutableSnapshot(change)
        compose.mainClock.advanceTimeBy(PetPlays.MAX_MILLIS)
    }

    @Test
    fun `now and then it plays with a find from its shelf, TalkBack says so, and it goes on as usual`() {
        showPlaying()

        val states = statesFor(30_000)

        assertTrue("Plays with its shell" in states, "$states")
        // Back to its mood after each play.
        val play = states.indexOf("Plays with its shell")
        assertEquals("Wide awake", states[play + 1], "$states")
    }

    @Test
    fun `never the same find twice in a row`() {
        playShelf = listOf(FindLook.Shell, FindLook.Leaf, FindLook.Key)
        showPlaying()

        val plays = statesFor(90_000).plays()

        assertTrue(plays.size >= 4, "$plays")
        assertTrue(plays.zipWithNext().none { (a, b) -> a == b }, "$plays")
    }

    @Test
    fun `nothing to play with on an empty shelf, nor while a find waits to be picked up`() {
        playShelf = emptyList()
        showPlaying()
        assertEquals(emptyList(), statesFor(30_000).plays())

        then {
            playShelf = listOf(FindLook.Shell)
            playWaiting = true
        }
        assertEquals(emptyList(), statesFor(30_000).plays())

        // Picked up, it plays again.
        then { playWaiting = false }
        assertTrue("Plays with its shell" in statesFor(30_000))
    }

    @Test
    fun `asleep, tired, snacking or dizzy it doesn't play`() {
        showPlaying(PetMood.Sleepy)
        listOf(PetMood.Sleepy, PetMood.Tired, PetMood.Charging, PetMood.Dizzy).forEach { mood ->
            then { shownMood = mood }
            assertEquals(emptyList(), statesFor(30_000).plays(), "$mood")
        }
    }

    @Test
    fun `resting it plays calmly`() {
        showPlaying(PetMood.Resting)
        frames.clear()

        val states = statesFor(30_000)

        assertTrue("Plays with its shell" in states, "$states")
        assertTrue(PetFrame.Hop !in frames, "$frames")
    }

    @Test
    fun `with animations removed it doesn't play`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        showPlaying()

        assertEquals(emptyList(), statesFor(30_000).plays())
    }

    @Test
    fun `a care isn't a play, and none starts while it is cared for`() {
        showPlaying()
        care("Give a treat")

        val millis = PetAnimation.care(PetCare.Feed, PetMood.Happy, motion = true).sumOf { it.millis }
        assertEquals(emptyList(), statesFor(millis - 200).plays())
        assertTrue(PetFrame.Munch in frames, "$frames")
    }

    private var findsOn by mutableStateOf(true)
    private var finds by mutableStateOf(Finds(found = listOf("Shell")))

    @Test
    fun `it plays only while finds are on, and with what this version knows`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            LivePixelPet(
                PetSettings(enabled = true, name = "Pixel", finds = findsOn),
                remember { mutableStateOf(LocalDateTime.of(2026, 11, 30, 12, 0).atZone(ZoneOffset.UTC)) },
                world = null,
                finds = finds,
                playChance = 1,
            )
        }
        compose.mainClock.advanceTimeByFrame()
        assertTrue("Plays with its shell" in statesFor(30_000))

        then { findsOn = false }
        assertEquals(emptyList(), statesFor(30_000).plays())

        // A find of a newer version stays on the shelf, but isn't played with; nor is anything while one waits.
        then {
            findsOn = true
            finds = Finds(found = listOf("YoYo"))
        }
        assertEquals(emptyList(), statesFor(30_000).plays())
        then { finds = Finds(found = listOf("Shell"), waiting = "Leaf") }
        assertEquals(emptyList(), statesFor(30_000).plays())
    }

    @Test
    fun `screenshot playing with its shell on home, at its ear`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(
                contentAlignment = Alignment.BottomStart,
                modifier = Modifier.background(PixelBuddyColors.Purple).size(240.dp, 140.dp).padding(16.dp),
            ) {
                HomePet(
                    PetMood.Happy,
                    PetSkin.Ember.petColors(),
                    "Pixel",
                    still = false,
                    // Too short to walk in, so it stands where it is, with room for the shell by its side.
                    lane = { PetLane.Span(0, (84 * compose.density.density).toInt()) },
                    shelf = listOf(FindLook.Shell),
                    playChance = 1,
                )
            }
        }
        compose.mainClock.advanceTimeByFrame()
        // From the first frame of its play.
        while (pet.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription) !=
            "Plays with its shell"
        ) {
            compose.mainClock.advanceTimeByFrame()
        }
        compose.mainClock.advanceTimeBy(1_200)

        compose.onRoot().captureRoboImage("HomePet_play_shell.png")
    }

    // Dizzy after a busy half hour (opt-in), better by itself as the sky clears.

    @Test
    fun `dizzy where chosen under the overcast sky - the night still wins, the battery and the world don't`() {
        assertEquals(PetMood.Dizzy, mood(dizzy = true))
        assertEquals(PetMood.Dizzy, mood(world = WorldMood.Lively, dizzy = true))
        assertEquals(PetMood.Dizzy, mood(battery = BatteryState(10, charging = false), dizzy = true))
        assertEquals(PetMood.Dizzy, mood(battery = BatteryState(40, charging = true), dizzy = true))
        assertEquals(PetMood.Sleepy, mood(LocalTime.of(23, 0), dizzy = true))
        // The sky cleared: in its mood again at once.
        assertEquals(PetMood.Happy, mood(world = WorldMood.Lively, dizzy = false))
    }

    private val spinning = setOf(PetFrame.Dizzy, PetFrame.DizzyQuarter, PetFrame.DizzyHalf, PetFrame.DizzyThreeQuarters)

    private fun stateIs(text: String) =
        pet.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text))

    @Test
    fun `dizzy its spiral eyes spin where it stands, and TalkBack says how dizzy and that it gets better`() {
        compose.mainClock.autoAdvance = false
        show(PetMood.Dizzy)
        compose.mainClock.advanceTimeBy(20_000)

        stateIs("A little dizzy from the busy phone, better as you put it down")
        assertTrue(PetFrame.DizzyQuarter in frames && PetFrame.DizzyHalf in frames, "$frames")
        assertTrue(frames.all { it in spinning }, "$frames")

        Snapshot.withMutableSnapshot { dizziness = 3 }
        compose.mainClock.advanceTimeBy(1_000)
        stateIs("Very dizzy from the busy phone, better bit by bit as you put it down")
    }

    @Test
    fun `very dizzy its eyes spin faster than a little dizzy`() {
        compose.mainClock.autoAdvance = false
        show(PetMood.Dizzy)
        compose.mainClock.advanceTimeBy(1_000)
        frames.clear()
        compose.mainClock.advanceTimeBy(30_000)
        val little = frames.size

        Snapshot.withMutableSnapshot { dizziness = 3 }
        compose.mainClock.advanceTimeByFrame()
        frames.clear()
        compose.mainClock.advanceTimeBy(30_000)

        assertTrue(frames.size > little, "$little, ${frames.size}")
    }

    @Test
    fun `less and less dizzy it calms bit by bit, and once well it goes on in its mood`() {
        compose.mainClock.autoAdvance = false
        dizziness = 3
        show(PetMood.Dizzy)
        compose.mainClock.advanceTimeBy(5_000)

        Snapshot.withMutableSnapshot { dizziness = 2 }
        compose.mainClock.advanceTimeBy(1_000)
        stateIs("Dizzy from the busy phone, better bit by bit as you put it down")
        frames.clear()

        Snapshot.withMutableSnapshot { shownMood = PetMood.Happy }
        compose.mainClock.advanceTimeBy(5_000)

        stateIs("Wide awake")
        assertTrue(frames.dropWhile { it in spinning }.none { it in spinning }, "$frames")
    }

    @Test
    fun `screenshot dizzy`() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(
                contentAlignment = Alignment.BottomStart,
                modifier = Modifier.background(PixelBuddyColors.Navy).size(200.dp, 120.dp).padding(16.dp),
            ) {
                HomePet(PetMood.Dizzy, PetSkin.Mint.petColors(), "Pixel", still = true)
            }
        }
        compose.mainClock.advanceTimeByFrame()

        compose.onRoot().captureRoboImage("HomePet_dizzy.png")
    }
}

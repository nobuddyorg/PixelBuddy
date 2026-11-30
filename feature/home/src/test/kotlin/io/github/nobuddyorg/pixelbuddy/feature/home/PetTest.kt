package io.github.nobuddyorg.pixelbuddy.feature.home

import android.app.Application
import android.content.Intent
import android.os.BatteryManager
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSettings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.PetSkin
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.BatteryState
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetFrame
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PetMood
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyColors
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyStyle
import io.github.nobuddyorg.pixelbuddy.core.designsystem.PixelBuddyTheme
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyScene
import io.github.nobuddyorg.pixelbuddy.core.designsystem.SkyTime
import io.github.nobuddyorg.pixelbuddy.core.designsystem.rememberMotionAllowed
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.LocalTime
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
    ) = PetMoods.of(time, battery, world)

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

    private var shownMood by mutableStateOf(PetMood.Happy)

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
                    onFrame = { frames += it },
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

        assertEquals(listOf(PetFrame.Hop, PetFrame.Rest, PetFrame.Hop, PetFrame.Happy), frames.take(4))
        assertTrue(bubbleShows())
        compose.mainClock.advanceTimeBy(2_000)
        assertFalse(bubbleShows())
        // Then its own short script, and a still pet.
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

        assertEquals(PetFrame.Peek, frames.first())
        // No name and asleep: nothing to say in a bubble.
        assertFalse(bubbleShows())
    }

    @Test
    fun `it stops on its own - nothing is drawn while home just sits there`() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        val played = frames.size
        assertTrue(played > 0)

        compose.mainClock.advanceTimeBy(10 * 60_000L)

        assertEquals(played, frames.size)
    }

    private class TestLifecycle : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.STARTED }
        override val lifecycle: Lifecycle get() = registry
    }

    @Test
    fun `nothing plays while home isn't resumed, and it plays again when it is`() {
        compose.mainClock.autoAdvance = false
        val owner = TestLifecycle()
        show(lifecycle = owner)
        compose.mainClock.advanceTimeBy(15_000)
        assertEquals(emptyList(), frames)

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeBy(15_000)
        assertTrue(frames.isNotEmpty())

        // Back home, e.g. after an app: the script plays once more, without a hello.
        frames.clear()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeBy(15_000)
        assertEquals(PetFrame.Rest, frames.first())
        assertTrue(PetFrame.Happy !in frames)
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

        assertEquals(listOf(PetFrame.Sleep, PetFrame.SleepBreath, PetFrame.Sleep), frames.take(3))
    }

    @Test
    fun `with animations removed it holds still, and a tap shows happy eyes for a moment`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(15_000)
        assertEquals(emptyList(), frames)

        pet.performClick()
        compose.mainClock.advanceTimeBy(15_000)

        assertEquals(listOf(PetFrame.Happy), frames)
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
            LivePixelPet(PetSettings(enabled = true, name = "Pixel"), remember { mutableStateOf(at) }, world)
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
}

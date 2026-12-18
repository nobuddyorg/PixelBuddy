package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Asking a world for one of its surprises (#332): it plays at once, whatever the motion, and ends by itself. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class BackdropStateTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    /** The world shown, or none, as home without a world. */
    private var scene: BackdropScene? by mutableStateOf(BackdropScene(BackdropWorld.PirateIsland))

    /** How big it is shown: the whole phone screen, or a small one, where the worlds play no surprises. */
    private var size: DpSize by mutableStateOf(DpSize(411.dp, 891.dp))

    /** Shows the world with the clock moved by hand, built in the first frame. */
    private fun show(
        state: BackdropState,
        paused: Boolean = false,
    ) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalBackdropBuilds provides BackdropBuilds.Now) {
                scene?.let {
                    Backdrop(
                        it,
                        Modifier.size(size),
                        paused = paused,
                        scanlines = false,
                        state = state,
                    )
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    /** Asks for a surprise as a gesture would, on the main thread, and draws the next frame. */
    private fun ask(state: BackdropState): Boolean {
        var asked = false
        compose.runOnUiThread { asked = Snapshot.withMutableSnapshot { state.surprise() } }
        compose.mainClock.advanceTimeByFrame()
        return asked
    }

    private fun animations(on: Boolean) =
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 1f else 0f)

    @After
    fun animationsBackOn() {
        animations(true)
    }

    @Test
    fun `a still world plays its surprise at once when asked, stepping on until it is over`() {
        val state = BackdropState()
        show(state)
        // Still: no steps of its own.
        compose.mainClock.advanceTimeBy(2_000)
        assertEquals(0L, state.step)
        assertTrue(ask(state))
        assertTrue(state.surprising)
        compose.mainClock.advanceTimeBy(2_000)
        assertTrue(state.step in 14L..17L, "${state.step} steps")
        assertTrue(state.surprising)
        // The monkey's visit is over within a minute, and the world stands still again.
        compose.mainClock.advanceTimeBy(60_000)
        assertFalse(state.surprising)
        val over = state.step
        compose.mainClock.advanceTimeBy(2_000)
        assertEquals(over, state.step)
    }

    @Test
    fun `with animations off, or without a world, nothing plays`() {
        animations(false)
        val state = BackdropState()
        show(state)
        assertFalse(ask(state))
        assertFalse(state.surprising)
        animations(true)
        Snapshot.withMutableSnapshot { scene = null }
        compose.mainClock.advanceTimeByFrame()
        assertFalse(ask(state))
        assertFalse(state.surprising)
    }

    @Test
    fun `a world without surprises plays nothing, and one that has them takes turns`() {
        // Every world has surprises now (#332), but none on a small screen.
        scene = BackdropScene(BackdropWorld.Space)
        size = DpSize(SMALL_WIDTH, SMALL_HEIGHT)
        val state = BackdropState()
        show(state)
        assertFalse(ask(state))
        Snapshot.withMutableSnapshot {
            scene = BackdropScene(BackdropWorld.NoirCity)
            size = DpSize(411.dp, 891.dp)
        }
        // Drawn: the world it asks is the one it drew last.
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        assertTrue(ask(state))
        val first = state.surprise
        assertTrue(ask(state))
        val second = state.surprise
        assertEquals(setOf(0, 1), setOf(first?.index, second?.index))
    }

    @Test
    fun `a surprise asked for is let go when the world changes`() {
        val state = BackdropState()
        show(state)
        assertTrue(ask(state))
        Snapshot.withMutableSnapshot { scene = BackdropScene(BackdropWorld.Forest) }
        compose.mainClock.advanceTimeByFrame()
        assertFalse(state.surprising)
    }

    private companion object {
        /** A small screen: some 48 × 104 world pixels, too small for a surprise. */
        val SMALL_WIDTH = 146.dp
        val SMALL_HEIGHT = 317.dp
    }
}

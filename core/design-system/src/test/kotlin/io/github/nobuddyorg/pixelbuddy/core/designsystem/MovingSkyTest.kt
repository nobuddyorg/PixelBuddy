package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The moving sky's frame loop (#81): when it moves and when it doesn't. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class MovingSkyTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val scene = SkyScene(time = SkyTime.Night, lively = true, seed = 3)

    private var paused by mutableStateOf(false)

    /** Shows the sky with the clock moved by hand: only then do infinite animations run in tests. */
    private fun show(
        state: MovingSkyState,
        scene: SkyScene = this.scene,
        lifecycle: LifecycleOwner? = null,
    ) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides (lifecycle ?: LocalLifecycleOwner.current)) {
                MovingSky(scene, Modifier.size(200.dp, 300.dp), paused = paused, state = state)
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    /** Pauses the sky, or lets it go on, and draws the next frame. */
    private fun pause(on: Boolean) {
        // Applied at once: with the clock moved by hand, nothing else sends the change on while the sky is still.
        Snapshot.withMutableSnapshot { paused = on }
        compose.mainClock.advanceTimeByFrame()
    }

    /** Takes [owner] from resumed to started and back, like leaving home for an app and coming back. */
    private fun leaveAndComeBack(owner: TestLifecycle) {
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnUiThread {
            owner.registry.currentState = Lifecycle.State.RESUMED
            // What the sky read on resuming, sent on at once: with the clock moved by hand, nothing else does while
            // the sky is still.
            Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun animations(on: Boolean) =
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 1f else 0f)

    private fun pixels(): List<Int> {
        compose.mainClock.advanceTimeByFrame()
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        return IntArray(image.width * image.height)
            .also { image.getPixels(it, 0, image.width, 0, 0, image.width, image.height) }
            .toList()
    }

    @Test
    fun `the sky steps 8 times a second, 4 when slow`() {
        val normal = MovingSkyState()
        show(normal)
        compose.mainClock.advanceTimeBy(10_000)
        assertTrue(normal.step in 79L..80L, "${normal.step} steps")
    }

    @Test
    fun `slow, the sky steps 4 times a second`() {
        val slow = MovingSkyState()
        show(slow, scene.copy(slow = true))
        compose.mainClock.advanceTimeBy(10_000)
        assertTrue(slow.step in 39L..40L, "${slow.step} steps")
    }

    @Test
    fun `paused, it keeps its step and its picture, and goes on from there`() {
        val state = MovingSkyState(initialStep = 1_000)
        show(state)
        compose.mainClock.advanceTimeBy(1_000)
        pause(true)
        val step = state.step
        val picture = pixels()

        compose.mainClock.advanceTimeBy(5_000)

        assertEquals(step, state.step)
        assertEquals(picture, pixels())
        pause(false)
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(state.step - step in 7L..9L, "from $step to ${state.step}: no jump")
    }

    @Test
    fun `a step changes what is drawn`() {
        val state = MovingSkyState(initialStep = 600)
        show(state)
        val before = pixels()

        compose.mainClock.advanceTimeBy(3_000)

        assertTrue(before != pixels())
    }

    @Test
    fun `it stops once the screen is no longer resumed`() {
        val owner = TestLifecycle()
        val state = MovingSkyState()
        show(state, lifecycle = owner)
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(state.step > 0)

        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.mainClock.advanceTimeByFrame()
        val step = state.step
        compose.mainClock.advanceTimeBy(5_000)
        assertEquals(step, state.step)

        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(state.step > step)
    }

    @Test
    fun `it stops while its window has no focus, under the notification shade or a dialog`() {
        var focused by mutableStateOf(true)
        val window =
            object : WindowInfo {
                override val isWindowFocused: Boolean get() = focused
            }
        val state = MovingSkyState()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalWindowInfo provides window) {
                MovingSky(scene, Modifier.size(200.dp, 300.dp), state = state)
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(state.step > 0)

        Snapshot.withMutableSnapshot { focused = false }
        compose.mainClock.advanceTimeByFrame()
        val step = state.step
        compose.mainClock.advanceTimeBy(5_000)
        assertEquals(step, state.step)

        Snapshot.withMutableSnapshot { focused = true }
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(state.step > step)
    }

    @Test
    fun `with animations off it shows the still sky and doesn't step`() {
        animations(on = false)
        val state = MovingSkyState(initialStep = 600)
        show(state)
        val picture = pixels()

        compose.mainClock.advanceTimeBy(5_000)

        assertEquals(600, state.step)
        assertEquals(picture, pixels())
    }

    @Test
    fun `a still scene of the day runs no frame loop and stays as it is (#101)`() {
        val state = MovingSkyState()
        val still =
            SkyScene(
                time = SkyTime.Night,
                clouds = false,
                nightSky = false,
                still = true,
                seed = 3,
                habit = SkyHabit(3, storm = true, starry = true),
            )
        show(state, still)
        val picture = pixels()

        compose.mainClock.advanceTimeBy(5_000)

        assertEquals(0, state.step)
        assertEquals(picture, pixels())
        // Not even a saucer to catch.
        assertFalse(state.tap(Offset(10f, 10f)))
    }

    @Test
    fun `it reads Android's animations again whenever the screen is resumed`() {
        animations(on = true)
        val owner = TestLifecycle()
        val state = MovingSkyState(initialStep = 600)
        show(state, lifecycle = owner)
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(state.step > 600)

        // Android doesn't announce it: it shows once home is resumed again.
        animations(on = false)
        leaveAndComeBack(owner)
        val step = state.step
        val still = pixels()
        compose.mainClock.advanceTimeBy(5_000)
        assertEquals(step, state.step)
        // The still sky, without clouds or twinkling: the same at any step.
        Snapshot.withMutableSnapshot { state.step += 300 }
        assertEquals(still, pixels())

        animations(on = true)
        leaveAndComeBack(owner)
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(state.step > step + 300, "${state.step} steps")
    }

    @Test
    fun `reduced motion is read again whenever the screen is resumed, without recreating it (#155)`() {
        animations(on = true)
        val owner = TestLifecycle()
        var reduced: Boolean? = null
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                reduced = rememberReducedMotion()
            }
        }
        compose.waitForIdle()
        assertEquals(false, reduced)

        animations(on = false)
        leaveAndComeBack(owner)
        compose.waitForIdle()
        assertEquals(true, reduced)

        animations(on = true)
        leaveAndComeBack(owner)
        compose.waitForIdle()
        assertEquals(false, reduced)
    }

    @Test
    fun `with scanlines every other row of its sprites is darker, like the sky behind them`() {
        val state = MovingSkyState(initialStep = 600)
        compose.setContent {
            Row(Modifier.background(Color.Black)) {
                listOf(false, true).forEach { lines ->
                    MovingSky(scene, Modifier.size(200.dp, 300.dp), paused = true, scanlines = lines, state = state)
                }
            }
        }
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        val half = image.width / 2
        // 1.5 dp at 420 dpi: a sky pixel is 4 screen pixels; the sky's lines are on its even rows.
        val block = 4
        val black = Color.Black.toArgb()
        val scanline = SkyImage.Scanline.toArgb()
        var lined = 0
        var plain = 0
        for (y in 0 until image.height) {
            for (x in 0 until half) {
                val sprite = image.getPixel(x, y)
                if (sprite == black) continue
                val even = y / block % 2 == 0
                assertEquals(if (even) Dither.blend(sprite, scanline) else sprite, image.getPixel(half + x, y))
                if (even) lined++ else plain++
            }
        }
        assertTrue(lined > 0 && plain > 0, "$lined lined, $plain plain")
    }

    @Test
    fun `the battery saver stops it, and it moves again once that is off`() {
        val power = shadowOf(context.getSystemService(PowerManager::class.java))
        val state = MovingSkyState()
        show(state)
        compose.mainClock.advanceTimeBy(1_000)
        val moving = state.step
        assertTrue(moving > 0)

        power.setIsPowerSaveMode(true)
        context.sendBroadcast(Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(5_000)
        val still = state.step
        assertTrue(still - moving <= 1, "kept moving: $moving to $still")

        power.setIsPowerSaveMode(false)
        context.sendBroadcast(Intent(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(state.step > still)
    }

    @Test
    fun `tests that don't move the clock by hand see one still frame`() {
        val state = MovingSkyState(initialStep = 42)
        compose.setContent { MovingSky(scene, Modifier.size(200.dp, 300.dp), state = state) }

        compose.waitForIdle()

        assertEquals(42, state.step)
    }

    @Test
    fun `it is decorative, nothing for TalkBack, also with a saucer`() {
        compose.setContent { MovingSky(ufoNight, Modifier.size(200.dp, 300.dp), state = MovingSkyState(ufoStep)) }

        // No text, no description, no action: only the shape its layer is cut to, which TalkBack doesn't read.
        fun properties(node: SemanticsNode): List<String> =
            node.config.map { it.key.name } + node.children.flatMap(::properties)
        assertEquals(
            emptyList(),
            properties(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode()) - "Shape",
        )
    }

    // Step 2: the saucer's tap and the lightning (#81)

    private val ufoNight = SkyScene(time = SkyTime.Night, season = SkySeason.Spring, lively = true, seed = 6)

    /** The sky of 200 × 300 dp at 420 dpi in sky pixels of 4 screen pixels, the moon in the top 32 dp. */
    private val area = SkyArea(width = 132, height = 197, top = 0, moonBand = 21, visibleWidth = 131)
    private val block = 4f

    /** A step at which the saucer glides along in the middle of the sky, without its beam. */
    private val ufoStep =
        (0L until 2_000_000L).first { step ->
            SkyMotion.saucer(ufoNight, step, area)?.let { it.beam == 0 && it.x in 20..100 } == true
        }

    private fun saucerNow(state: MovingSkyState) = SkyMotion.saucer(ufoNight, state.step, area, state.ufoZip)

    @Test
    fun `a tap on the saucer sends it away, a tap anywhere else doesn't`() {
        val state = MovingSkyState(initialStep = ufoStep)
        show(state, ufoNight)
        assertEquals(area, state.drawn?.area)
        val ufo = saucerNow(state)!!
        val middle = Offset((ufo.x + 4.5f) * block, (ufo.y + 2f) * block)
        val slop = 8 * compose.density.density
        assertEquals(Rect(ufo.x * block, ufo.y * block, (ufo.x + 9) * block, (ufo.y + 4) * block), state.saucerAt())

        assertFalse(state.tap(middle + Offset(0f, 100f)), "below it")
        assertFalse(state.tap(Offset(ufo.x * block - slop - 8, middle.y)), "beside it")
        assertEquals(SkyMotion.NO_ZIP, state.ufoZip)
        // A little beside it still catches it: it is small and moving.
        assertTrue(state.tap(Offset(ufo.x * block - slop + 4, middle.y)))
        assertEquals(state.step, state.ufoZip)
        assertTrue(saucerNow(state)!!.zipping)
        assertNull(state.saucerAt(), "nothing to catch any more")
        // On its way, it is caught no more; soon it is gone.
        assertFalse(state.tap(middle))
        compose.mainClock.advanceTimeBy(6_000)
        assertNull(saucerNow(state))
        assertFalse(state.tap(middle))
    }

    @Test
    fun `a paused or still sky catches no tap`() {
        val state = MovingSkyState(initialStep = ufoStep)
        Snapshot.withMutableSnapshot { paused = true }
        show(state, ufoNight)
        val ufo = saucerNow(state)!!
        val middle = Offset((ufo.x + 4.5f) * block, (ufo.y + 2f) * block)
        assertFalse(state.tap(middle), "paused")

        pause(false)
        assertTrue(state.tap(middle), "moving")
    }

    @Test
    fun `without animations the saucer can't be caught, it isn't there`() {
        animations(on = false)
        val state = MovingSkyState(initialStep = ufoStep)
        show(state, ufoNight)
        val ufo = SkyMotion.saucer(ufoNight, ufoStep, area)!!

        assertFalse(state.tap(Offset((ufo.x + 4.5f) * block, (ufo.y + 2f) * block)))
        assertEquals(SkyMotion.NO_ZIP, state.ufoZip)
    }

    @Test
    fun `a sky that isn't drawn yet catches no tap`() {
        assertFalse(MovingSkyState().tap(Offset.Zero))
    }

    @Test
    fun `a lightning flash faintly lights only the upper sky`() {
        val storm =
            SkyScene(time = SkyTime.Night, weather = SkyWeather.Thunder, lively = true, clouds = false, seed = 11)
        val colors = listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8))
        val flash = (0L until 100_000L).first { SkyMotion.frame(storm, it, area).flash }
        val state = MovingSkyState(initialStep = flash)
        compose.setContent {
            Box(Modifier.size(200.dp, 300.dp)) {
                DitheredSky(Modifier.fillMaxSize(), colors = colors, scanlines = false)
                MovingSky(
                    storm,
                    Modifier.fillMaxSize(),
                    paused = true,
                    colors = colors,
                    scanlines = false,
                    state = state,
                )
            }
        }
        val lit = image()
        // Two steps later the flash is over; only the rain moved.
        Snapshot.withMutableSnapshot { state.step = flash + 2 }
        val dark = image()

        fun changed(rows: IntRange) =
            rows
                .sumOf { y -> (0 until lit.width).count { x -> lit.getPixel(x, y) != dark.getPixel(x, y) } }
                .toFloat() / (rows.count() * lit.width)
        val band = (lit.height * 0.35f).toInt()
        assertTrue(changed(0 until band * 9 / 10) > 0.8f, "upper sky: ${changed(0 until band)}")
        assertTrue(changed(band + 8 until lit.height) < 0.02f, "lower sky: ${changed(band + 8 until lit.height)}")

        // Faint: at the top, the sky is about 12 % of the way to white.
        fun green(pixel: Int) = pixel shr 8 and 0xFF
        val brighter =
            (0 until lit.height / 20).flatMap { y ->
                (0 until lit.width).map { x -> green(lit.getPixel(x, y)) - green(dark.getPixel(x, y)) }
            }
        assertTrue(brighter.average() in 15.0..35.0, "${brighter.average()}")
    }

    private fun image(): android.graphics.Bitmap {
        compose.mainClock.advanceTimeByFrame()
        return compose.onRoot().captureToImage().asAndroidBitmap()
    }

    private class TestLifecycle : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }
}

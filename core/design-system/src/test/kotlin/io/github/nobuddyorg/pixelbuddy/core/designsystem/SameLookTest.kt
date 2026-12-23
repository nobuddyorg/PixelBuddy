package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.runtime.State
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A step that looks like the last one draws neither a world nor the moving sky again. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SameLookTest {
    private val world =
        BackdropBuilds.Now.build(
            BackdropKey(
                BackdropWorld.PirateIsland,
                BackdropArea(137, 297),
                block = 1,
                colors = listOf(Color(0xFF3A6EA5), Color(0xFFBFE3FF)),
                dithering = true,
                scanline = null,
            ),
        )

    private fun frame(step: Long) = world.art.frame(step, BackdropMotion.Calm)

    /** How often what draws [frames] would draw again over [STEPS] steps, each set by [stepTo]. */
    private fun <T> redraws(
        frames: State<T>,
        stepTo: (Long) -> Unit,
    ): Int {
        val observer = SnapshotStateObserver { it() }
        var count = 0
        lateinit var draw: () -> Unit
        val changed: (Unit) -> Unit = {
            count++
            draw()
        }
        draw = { observer.observeReads(Unit, changed) { frames.value } }
        observer.start()
        draw()
        for (step in 1 until STEPS) Snapshot.withMutableSnapshot { stepTo(step) }
        observer.stop()
        observer.clear()
        return count
    }

    @Test
    fun `frames look the same only while every picture and layer stays in place`() {
        val pictures = (0 until STEPS).map { world.art.compose(frame(it)).pixels }
        val same = (1 until STEPS).filter { SameLook.equivalent(frame(it - 1), frame(it)) }

        assertTrue(same.size in 50 until STEPS.toInt() - 1, "${same.size}")
        same.forEach { assertTrue(pictures[it.toInt() - 1].contentEquals(pictures[it.toInt()]), "at $it") }
    }

    @Test
    fun `a world is only drawn again at a step that looks different`() {
        val state = BackdropState()
        val different = (1 until STEPS).count { !SameLook.equivalent(frame(it - 1), frame(it)) }

        assertEquals(different, redraws(world.frames(state, BackdropMotion.Calm, animationsOn = true), state::stepTo))
    }

    @Test
    fun `the moving sky is only drawn again at a step that looks different`() {
        val state = MovingSkyState()
        val scene = SkyScene(time = SkyTime.Day, seed = 3)
        val area = SkyArea(width = 137, height = 297, top = 8, moonBand = 10, visibleWidth = 137)
        val looks = (0 until STEPS).map { SkyMotion.frame(scene, it, area) }
        val different = looks.zipWithNext().count { (one, next) -> one != next }

        assertTrue(different in 1 until STEPS.toInt() - 1, "$different")
        assertEquals(different, redraws(state.frames(scene, area, still = false)) { state.step = it })
    }

    @Test
    fun `without animations a surprise that still plays isn't in the frame`() {
        val state = BackdropState()
        val still = world.frames(state, BackdropMotion.Still, animationsOn = false).value
        state.art = world.art
        assertTrue(state.surprise())
        val steps = 1 until world.art.surpriseSteps(0)

        fun plays(animationsOn: Boolean): Boolean {
            val frames = world.frames(state, BackdropMotion.Still, animationsOn)
            return steps.any {
                state.step = it.toLong()
                !SameLook.equivalent(still, frames.value)
            }
        }
        assertTrue(plays(animationsOn = true))
        assertFalse(plays(animationsOn = false))
    }

    private companion object {
        const val STEPS = 200L
    }
}

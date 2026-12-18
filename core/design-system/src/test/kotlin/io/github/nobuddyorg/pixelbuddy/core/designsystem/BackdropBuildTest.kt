package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.os.Looper
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.asCoroutineDispatcher
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** How [Backdrop] builds its worlds (#303): off the main thread, once per key, the stale builds cancelled. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackdropBuildTest {
    @get:Rule
    val compose = createComposeRule()

    private val worker = Executors.newSingleThreadExecutor { Thread(it, WORKER) }

    /** Each build waits here for a permit, so a test decides when it is done. */
    private val gate = Semaphore(0)

    @After
    fun stopWorker() {
        // A build still waiting for its gate lets go.
        gate.release(PERMITS)
        worker.shutdownNow()
    }

    /** Every world built, in order; each fills its area with the next of [COLORS]. */
    private val made = CopyOnWriteArrayList<FakeArt>()

    /** Builds started: counted before each waits at the [gate]. */
    private val started = AtomicInteger()

    private val builds =
        BackdropBuilds(worker.asCoroutineDispatcher()) { _, area, _ ->
            started.incrementAndGet()
            check(gate.tryAcquire(TIMEOUT_MS, TimeUnit.MILLISECONDS)) { "no permit" }
            FakeArt(area, COLORS[made.size % COLORS.size]).also { made += it }
        }

    private var scene by mutableStateOf(BackdropScene(BackdropWorld.Forest))
    private var colors by mutableStateOf(PixelBuddyColors.Sky)
    private var size by mutableStateOf(120.dp)
    private var paused by mutableStateOf(true)

    private fun show() =
        compose.setContent {
            CompositionLocalProvider(LocalBackdropBuilds provides builds) {
                Backdrop(scene, Modifier.size(size), paused = paused, colors = colors, scanlines = false)
            }
        }

    /** Applies [block]'s changes at once, so the backdrop recomposes with them. */
    private fun change(block: () -> Unit) = Snapshot.withMutableSnapshot(block)

    /** The colour in the middle of the backdrop, transparent where no world is drawn. */
    private fun middle(): Int {
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        return image.getPixel(image.width / 2, image.height / 2)
    }

    /** Waits until the backdrop shows [color], faded in all the way. */
    private fun awaitShown(color: Color) = compose.waitUntil(TIMEOUT_MS) { middle() == color.toArgb() }

    private fun awaitStarted(count: Int) = compose.waitUntil(TIMEOUT_MS) { started.get() == count }

    @Test
    fun `the world is built and prepared off the main thread, nothing shows until it is ready`() {
        scene = BackdropScene(BackdropWorld.TentacleCartoon, BackdropMotion.Calm)
        show()
        awaitStarted(1)
        compose.waitForIdle()
        assertNotEquals(COLORS[0].toArgb(), middle(), "no world before it is built")

        gate.release()
        awaitShown(COLORS[0])
        val art = made.single()
        assertEquals(WORKER, art.madeOn.name)
        assertNotEquals(Looper.getMainLooper().thread, art.madeOn)
        assertEquals(listOf(BackdropMotion.Calm to WORKER), art.preparedOn())
        assertTrue(art.drawnOnMain.get() > 0)
    }

    @Test
    fun `it builds once per key, and keeps the old world while new colours are built`() {
        show()
        gate.release()
        awaitShown(COLORS[0])

        // Not part of the key: nothing is built again.
        change { paused = false }
        compose.waitForIdle()
        change { paused = true }
        compose.waitForIdle()
        assertEquals(1, started.get())

        change { colors = OTHER_SKY }
        awaitStarted(2)
        compose.waitForIdle()
        assertEquals(COLORS[0].toArgb(), middle(), "the old world until the new one is ready")
        gate.release()
        awaitShown(COLORS[1])
        assertEquals(2, made.size)

        // Back to colours already built for, but no longer shown: built again, once.
        change { colors = PixelBuddyColors.Sky }
        gate.release()
        awaitShown(COLORS[2])
        assertEquals(3, started.get())
    }

    @Test
    fun `a new size shows nothing until its world is built`() {
        show()
        gate.release()
        awaitShown(COLORS[0])

        change { size = 160.dp }
        awaitStarted(2)
        compose.waitForIdle()
        assertTrue(middle() !in COLORS.map { it.toArgb() }, "the old world doesn't fit the new size")
        gate.release()
        awaitShown(COLORS[1])
    }

    @Test
    fun `a build that is no longer wanted stops and never shows`() {
        scene = BackdropScene(BackdropWorld.Forest, BackdropMotion.Lively)
        show()
        awaitStarted(1)

        change { colors = OTHER_SKY }
        compose.waitForIdle()
        gate.release(2)
        awaitShown(COLORS[1])
        compose.waitForIdle()

        val (stale, wanted) = made
        assertTrue(stale.prepared.isEmpty(), "the stale build stops before preparing")
        assertEquals(0, stale.drawnOnMain.get())
        assertEquals(listOf(BackdropMotion.Lively), wanted.prepared.map { it.first })
    }

    @Test
    fun `a still world isn't prepared, a moving one is, also once it starts moving`() {
        show()
        gate.release()
        awaitShown(COLORS[0])
        val art = made.single()
        assertTrue(art.prepared.isEmpty())

        change { scene = BackdropScene(BackdropWorld.Forest, BackdropMotion.Lively) }
        compose.waitUntil(TIMEOUT_MS) { art.prepared.isNotEmpty() }
        compose.waitForIdle()
        assertEquals(listOf(BackdropMotion.Lively to WORKER), art.preparedOn())
        assertEquals(1, started.get(), "the same world, only prepared")
    }

    @Test
    fun `now builds while drawing, so the first frame has the world`() {
        val now = BackdropBuilds(null) { _, area, _ -> FakeArt(area, COLORS[0]).also { made += it } }
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalBackdropBuilds provides now) {
                Backdrop(scene, Modifier.size(size), paused = true, scanlines = false)
            }
        }
        assertEquals(COLORS[0].toArgb(), middle())
        assertEquals(Looper.getMainLooper().thread, made.single().madeOn)
    }

    /** A world of one [color] that records where it was made, prepared and drawn. */
    private class FakeArt(
        area: BackdropArea,
        color: Color,
    ) : WorldArt(area) {
        val madeOn: Thread = Thread.currentThread()
        val prepared = CopyOnWriteArrayList<Pair<BackdropMotion, Thread>>()
        val drawnOnMain = AtomicInteger()

        /** What it was prepared for, and the name of the thread it was prepared on. */
        fun preparedOn() = prepared.map { (motion, thread) -> motion to thread.name }

        override val layers =
            listOf(
                BackdropLayer(
                    0,
                    Picture(area.width, area.height, IntArray(area.width * area.height) { color.toArgb() }),
                ),
            )

        override fun prepare(motion: BackdropMotion) {
            prepared += motion to Thread.currentThread()
        }

        override fun moving(
            step: Long,
            motion: BackdropMotion,
            surprise: BackdropSurprise?,
        ): List<PlacedPicture> {
            if (Looper.myLooper() == Looper.getMainLooper()) drawnOnMain.incrementAndGet()
            return emptyList()
        }
    }

    private companion object {
        const val WORKER = "backdrop-build"
        const val TIMEOUT_MS = 5_000L
        const val PERMITS = 10
        val OTHER_SKY = listOf(Color(0xFF101830), Color(0xFF283048))
        val COLORS = listOf(Color(0xFF802020), Color(0xFF204080), Color(0xFF208040))
    }
}

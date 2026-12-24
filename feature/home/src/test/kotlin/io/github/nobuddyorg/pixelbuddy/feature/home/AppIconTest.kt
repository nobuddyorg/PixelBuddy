package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconCache
import io.github.nobuddyorg.pixelbuddy.core.data.icons.IconRepository
import io.github.nobuddyorg.pixelbuddy.core.data.settings.IconLook
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconPreset
import io.github.nobuddyorg.pixelbuddy.core.testing.launcherApp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppIconTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val app = launcherApp("Example")
    private val style = IconPreset.Default.style

    @Test
    fun `an icon already in memory is drawn in the first frame, without waiting for the loader (#260)`() {
        // Icons are drawn on a dispatcher that only runs when told: while the icon shows, nothing loads.
        val scheduler = TestCoroutineScheduler()
        val icons = IconRepository(FakeIcons, IconCache(folder.root), StandardTestDispatcher(scheduler))
        var show by mutableStateOf(false)
        var densityDpi = 0
        var sidePx = 0
        compose.setContent {
            densityDpi = LocalConfiguration.current.densityDpi
            sidePx = iconSidePx(with(LocalDensity.current) { 48.dp.toPx() }, style)
            if (show) AppIcon(app, icons, style, modifier = Modifier.testTag("icon"))
        }
        compose.waitForIdle()
        runBlocking {
            val drawn =
                async(start = CoroutineStart.UNDISPATCHED) { icons.icon(app, IconLook(style), densityDpi, sidePx) }
            scheduler.advanceUntilIdle()
            drawn.await()
        }

        show = true

        val pixels = compose.onNodeWithTag("icon").captureToImage().toPixelMap()
        val opaque =
            (0 until pixels.width).sumOf { x -> (0 until pixels.height).count { y -> pixels[x, y].alpha > 0f } }
        assertTrue(opaque > 0, "the cached icon is on screen")
    }

    @Test
    fun `an icon already in memory is composed once, not again when the loader brings the same one`() {
        val icons = FakeIcons.repository(folder.root)
        var show by mutableStateOf(false)
        var densityDpi = 0
        var sidePx = 0
        compose.setContent {
            densityDpi = LocalConfiguration.current.densityDpi
            sidePx = iconSidePx(with(LocalDensity.current) { 48.dp.toPx() }, style)
            if (show) AppIcon(app, icons, style)
        }
        compose.waitForIdle()
        runBlocking { icons.icon(app, IconLook(style), densityDpi, sidePx) }

        val before = recompositions()
        show = true
        compose.waitForIdle()

        assertEquals(1, recompositions() - before)
    }

    /** How often anything was recomposed so far. */
    private fun recompositions(): Long = Recomposer.runningRecomposers.value.sumOf { it.changeCount }
}

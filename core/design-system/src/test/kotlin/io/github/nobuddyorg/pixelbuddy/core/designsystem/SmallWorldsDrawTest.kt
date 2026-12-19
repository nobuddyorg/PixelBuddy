package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

/**
 * Every world draws on the screen at small sizes (#337), as a world over the sky and as a card's picture: a preview
 * smaller than about 48 dp once crashed the mine's drawing.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmallWorldsDrawTest {
    @get:Rule
    val compose = createComposeRule()

    private fun drawAll(density: String) {
        compose.setContent {
            CompositionLocalProvider(LocalBackdropBuilds provides BackdropBuilds.Now) {
                Column {
                    BackdropWorld.entries.forEach { world ->
                        Row {
                            SIZES.forEach { (width, height) ->
                                Backdrop(BackdropScene(world), Modifier.size(width.dp, height.dp), scanlines = true)
                                BackdropCrop(world, Modifier.size(width.dp, height.dp))
                            }
                        }
                    }
                }
            }
        }
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue(image.width > 0 && image.height > 0, density)
    }

    @Test
    fun `every world draws at 16, 24, 32 and 48 dp and at odd sizes`() = drawAll("default")

    @Test
    @Config(qualifiers = "ldpi")
    fun `every world draws at small sizes on a low density screen`() = drawAll("ldpi")

    @Test
    @Config(qualifiers = "xxxhdpi")
    fun `every world draws at small sizes on a very dense screen`() = drawAll("xxxhdpi")

    private companion object {
        val SIZES =
            listOf(
                16 to 16,
                24 to 24,
                32 to 32,
                48 to 48,
                16 to 35,
                24 to 52,
                48 to 104,
                13 to 29,
                37 to 21,
                47 to 47,
                1 to 1,
                5 to 9,
            )
    }
}

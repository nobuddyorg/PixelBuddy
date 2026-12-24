package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** Dragging a slider: each step it passes is set once, as every change reads the settings file. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class PixelSliderTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val set = mutableListOf<Int>()

    /** Drags over the slider [LABEL], from the first of [shares] of its width through the others. */
    private fun drag(vararg shares: Float) {
        compose.onNodeWithContentDescription(LABEL).performTouchInput {
            down(Offset(shares.first() * width, centerY))
            shares.drop(1).forEach { moveTo(Offset(it * width, centerY)) }
            up()
        }
        compose.waitForIdle()
    }

    /** Steps 0 to 4: each is a quarter of the width from the next. */
    private fun showSlider() =
        compose.setContent {
            PixelSliderBar(
                LABEL,
                value = 0,
                range = 0..4,
                valueText = "0",
                onChange = { set += it },
                Modifier.width(400.dp),
            )
        }

    @Test
    fun `moves within a step set it once, and again in the next drag`() {
        showSlider()

        drag(0.5f, 0.57f, 0.58f, 0.59f, 0.58f)
        assertEquals(listOf(2), set)

        drag(0.5f, 0.57f, 0.58f)
        assertEquals(listOf(2, 2), set)
    }

    @Test
    fun `a drag sets every step it passes, in order`() {
        showSlider()

        drag(0.5f, 0.57f, 0.6f, 0.7f, 0.75f, 0.8f, 0.95f, 1f, 0.75f)

        assertEquals(listOf(2, 3, 4, 3), set)
    }

    @Test
    fun `an automatic value dragged on its own step becomes exact`() {
        compose.setContent {
            ExactValueRow(
                title = LABEL,
                values = listOf(10, 20, 30),
                value = 20,
                exact = false,
                unit = "dp",
                auto = "Automatic",
                onSet = { set += it },
                onClear = {},
            )
        }

        drag(0.5f, 0.6f, 0.61f, 0.62f)

        assertEquals(listOf(20), set)
    }

    private companion object {
        const val LABEL = "Size"
    }
}

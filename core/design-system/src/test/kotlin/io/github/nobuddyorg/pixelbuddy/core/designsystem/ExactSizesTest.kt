package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.testing.S24
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Exact sizes and text colours (#110): steps that all show, a clock that stays on the screen, the theme's colours. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class ExactSizesTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `text sizes step through every crisp size of the font, one each`() {
        listOf(1f, 2f, 2.625f, 3f, 4f).forEach { density ->
            listOf(1f, 1.3f, 2f).forEach { fontScale ->
                val range = 8..32
                val sizes = crispTextSizes(range, density, fontScale)
                val snapped = sizes.map { snapToPixelGrid(it.toFloat(), density, fontScale) }

                assertTrue(sizes.all { it in range }, "$sizes")
                assertEquals(sizes.sorted(), sizes)
                // Every step is another size ...
                assertEquals(snapped.distinct(), snapped, "density $density, scale $fontScale")
                // ... and no size in the range is missing.
                assertEquals(range.map { snapToPixelGrid(it.toFloat(), density, fontScale) }.distinct(), snapped)
            }
        }
    }

    @Test
    fun `on the S24 the text sizes are the font's 11 px steps, each the whole sp nearest to it`() {
        // 11 px are 4.19 sp at 2.625.
        assertEquals(listOf(13, 17, 21, 25, 29, 32), crispTextSizes(12..32, 2.625f, 1f))
        sizesNearTheirCrispSize(12..32, 2.625f, 1f)
    }

    private fun sizesNearTheirCrispSize(
        range: IntRange,
        density: Float,
        fontScale: Float,
    ) = crispTextSizes(range, density, fontScale).forEach { sp ->
        val crisp = snapToPixelGrid(sp.toFloat(), density, fontScale)
        val nearest = range.filter { snapToPixelGrid(it.toFloat(), density, fontScale) == crisp }
        assertEquals(nearest.minBy { abs(it - crisp) }, sp)
    }

    @Test
    fun `clock heights step through every glyph pixel size, one each`() {
        listOf(1f, 2f, 2.625f, 3f, 4f).forEach { density ->
            val range = 32..128
            val heights = crispClockHeights(range, density)
            val cells = heights.map { (it * density / 8).toInt() }

            assertTrue(heights.all { it in range })
            assertEquals(cells.distinct(), cells, "density $density")
            assertEquals(range.map { (it * density / 8).toInt() }.distinct(), cells)
        }
        // At 2.625 a glyph pixel more is 3 dp more; the default 72 dp is one of the steps.
        val s24 = crispClockHeights(64..80, 2.625f)
        assertEquals(listOf(66, 69, 72, 75, 78, 80), s24)
    }

    @Test
    fun `a clock that is too wide gets smaller pixels and stays within its width`() {
        compose.setContent {
            Row {
                Box(Modifier.width(120.dp)) { PixelClock("21:45", height = 128.dp, contentDescription = "narrow") }
                PixelClock("21:46", height = 32.dp, contentDescription = "free")
            }
        }

        val narrow = compose.onNodeWithContentDescription("narrow").fetchSemanticsNode().size
        val free = compose.onNodeWithContentDescription("free").fetchSemanticsNode().size
        val density = compose.density.density
        assertTrue(narrow.width <= 120 * density, "${narrow.width}")
        // Whole glyph pixels still: 26 columns and 8 rows of the same size.
        assertEquals(0, narrow.width % 26)
        assertEquals(narrow.width / 26, narrow.height / 8)
        // A clock that fits keeps its height: 32 dp is 84 px, so 10 px a glyph pixel.
        assertEquals(80, free.height)
    }

    @Test
    fun `text and the clock take the theme's colours`() {
        val style = PixelBuddyStyle(text = Color(0xFFFFD23F), textMuted = Color(0xFFFF9FCB), clock = Color(0xFF7FE3F0))
        var clock = Color.Unspecified
        compose.setContent {
            PixelBuddyTheme(style) {
                Row {
                    BasicText("body", style = PixelText.body)
                    BasicText("small", style = PixelText.small)
                    BasicText("own", style = PixelText.style(14f, Color.Red))
                }
                clock = PixelBuddyTheme.style.clock
            }
        }

        assertEquals(Color(0xFFFFD23F), colorOf("body"))
        assertEquals(Color(0xFFFF9FCB), colorOf("small"))
        assertEquals(Color.Red, colorOf("own"))
        assertEquals(Color(0xFF7FE3F0), clock)
    }

    @Test
    fun `without a style of its own text has the design system's colours`() {
        compose.setContent { BasicText("plain", style = PixelText.small) }

        assertEquals(PixelBuddyColors.TextMuted, colorOf("plain"))
        assertEquals(PixelBuddyColors.Text, PixelBuddyStyle().text)
        assertEquals(PixelBuddyColors.Text, PixelBuddyStyle().clock)
    }

    private fun colorOf(text: String): Color {
        val results = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action
            ?.invoke(results)
        return results
            .single()
            .layoutInput.style.color
    }
}

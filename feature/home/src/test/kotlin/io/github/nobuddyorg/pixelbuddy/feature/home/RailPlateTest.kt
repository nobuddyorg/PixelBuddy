package io.github.nobuddyorg.pixelbuddy.feature.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Accent
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Sky
import io.github.nobuddyorg.pixelbuddy.core.rail.SectionPlate
import org.junit.Test
import kotlin.test.assertTrue

/** The rail's selected letter on its plate (#153): readable in every accent on any sky, even a white one. */
class RailPlateTest {
    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun `every accent has at least 3 to 1 against the plate, whatever the sky behind it`() {
        val skies = Sky.entries.flatMap { sky -> sky.stops.map(::Color) } + Color.White
        for (accent in Accent.entries) {
            for (sky in skies) {
                val plate = SectionPlate.compositeOver(sky)
                val ratio = contrast(Color(accent.argb), plate)
                assertTrue(ratio >= 3f, "$accent on the plate over $sky: $ratio")
            }
        }
    }
}

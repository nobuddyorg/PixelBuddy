package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * A find of the pixel pet (#200) as [FindSprites] draws it, in the pet's whole pixels ([petSize] is the pet's size, so
 * it stands at the pet's scale next to it). Only a picture: TalkBack learns what it is from the caller.
 */
@Composable
fun PixelFind(
    look: FindLook,
    modifier: Modifier = Modifier,
    petSize: Dp = PetSize,
) {
    val density = LocalDensity.current
    val cell = density.petPixel(petSize)
    Spacer(
        modifier
            .size(with(density) { (cell * FindSprites.SIZE).toDp() })
            .drawWithCache {
                val pixel = cell.toFloat()
                val runs =
                    buildList {
                        FindSprites.rows(look).forEachIndexed { y, row ->
                            var x = 0
                            while (x < row.length) {
                                val c = row[x]
                                var end = x + 1
                                while (end < row.length && row[end] == c) end++
                                FindSprites.color(look, c)?.let { add(Triple(Color(it), x, y) to end - x) }
                                x = end
                            }
                        }
                    }
                onDrawBehind {
                    runs.forEach { (run, length) ->
                        val (color, x, y) = run
                        drawRect(color, Offset(x * pixel, y * pixel), Size(length * pixel, pixel))
                    }
                }
            },
    )
}

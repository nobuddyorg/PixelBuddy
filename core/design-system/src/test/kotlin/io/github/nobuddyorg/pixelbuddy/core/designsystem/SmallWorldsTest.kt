package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Test
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.test.assertEquals

/**
 * Every world draws at any small size (#337): a preview of a few dp, such as a swatch or a card on a small phone, once
 * crashed the mine's drawing, and the synthwave highway's never finished. Each world is built, still, calm and lively,
 * with each of its surprises, at every tiny area and at the areas a few common preview sizes take at common densities:
 * as it is from [BackdropWorlds.MIN_WIDTH] × [BackdropWorlds.MIN_HEIGHT] on, shrunk from a bigger one below.
 */
class SmallWorldsTest {
    private val skies =
        listOf(
            PixelBuddyColors.Sky,
            listOf(Color(0xFF0B0E24), Color(0xFF1B2150), Color(0xFF2E3A7A), Color(0xFF4A5BA8)),
            listOf(Color(0xFF14275C), Color(0xFF24508F), Color(0xFF3572A8), Color(0xFF4F8FBF)),
        )

    /** Every area up to [TINY] world pixels each way, and a few odd ones beyond. */
    private val areas: List<BackdropArea> =
        ((1..TINY) + ODD).flatMap { width -> ((1..TINY) + ODD).map { height -> BackdropArea(width, height) } }

    /** The areas of previews [PREVIEW_DPS] dp across and tall, and twice as tall, at the common densities. */
    private val previews: List<BackdropArea> =
        DENSITIES
            .flatMap { density ->
                val block = SkyImage.blockPx(SkyImage.PixelSize.value * density)
                PREVIEW_DPS.flatMap { width ->
                    PREVIEW_DPS.flatMap { height ->
                        listOf(height, height * 2).map { tall ->
                            BackdropArea.of(sky(width, density, block), sky(tall, density, block))
                        }
                    }
                }
            }.distinct()

    private fun sky(
        dp: Int,
        density: Float,
        block: Int,
    ): Int = ceil((dp * density).roundToInt().toFloat() / block).toInt()

    private fun draw(
        world: BackdropWorld,
        area: BackdropArea,
        sky: List<Color>,
    ) {
        val art =
            try {
                BackdropWorlds.art(world, area, BackdropTones(sky, dithering = true))
            } catch (e: RuntimeException) {
                throw AssertionError("$world at $area could not be built", e)
            }
        val fits = area.width >= BackdropWorlds.MIN_WIDTH && area.height >= BackdropWorlds.MIN_HEIGHT
        assertEquals(fits, art !is ShrunkWorld, "$world at $area")
        assertEquals(area, art.area)
        try {
            BackdropMotion.entries.forEach { motion ->
                art.prepare(motion)
                STEPS.forEach { step -> art.compose(art.frame(step, motion)) }
            }
            val still = art.compose(art.frame(0, BackdropMotion.Still))
            assertEquals(area.width * area.height, still.pixels.size, "$world at $area")
            repeat(art.surprises) { index ->
                val surprise = BackdropSurprise(index, 0)
                (0L until art.surpriseSteps(index).toLong() step SURPRISE_STEP).forEach { step ->
                    art.compose(art.frame(step, BackdropMotion.Still, surprise))
                }
            }
        } catch (e: RuntimeException) {
            throw AssertionError("$world at $area could not be drawn", e)
        }
    }

    @Test(timeout = TIMEOUT_MS)
    fun `every world draws at every tiny size`() {
        BackdropWorld.entries.forEach { world -> areas.forEach { area -> draw(world, area, PixelBuddyColors.Sky) } }
    }

    @Test(timeout = TIMEOUT_MS)
    fun `every world draws at small previews' sizes under every sky`() {
        BackdropWorld.entries.forEach { world ->
            skies.forEach { sky -> previews.forEach { area -> draw(world, area, sky) } }
        }
    }

    private companion object {
        const val TINY = 30
        val ODD = listOf(27, 31, 37, 45, 53, 61, 77, 104)
        val PREVIEW_DPS = listOf(8, 13, 16, 24, 32, 37, 48, 64)
        val DENSITIES = listOf(0.75f, 1f, 1.5f, 2f, 2.625f, 3f, 3.5f, 4f)
        val STEPS = listOf(0L, 1L, 7L, 64L, 999L)
        const val SURPRISE_STEP = 5L

        /** Far longer than they take: a world that never finishes building fails instead of hanging the build. */
        const val TIMEOUT_MS = 300_000L
    }
}

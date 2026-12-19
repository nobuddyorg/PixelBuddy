package io.github.nobuddyorg.pixelbuddy.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The pet's plays with its finds (#200), as they look, and on every kind. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PetPlaysScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val ember = PetColors(Color(0xFFFF8A3D), Color(0xFFFFC27A))

    /** [find]'s play, as it plays awake in a wide lane; [hat], the leaf ends up on its head. */
    private fun script(
        find: FindLook,
        hat: Boolean = true,
        dark: Boolean = false,
    ): List<PetStep> {
        // A seed whose leaf is worn as a hat, or caught.
        val seed = (0..20).first { Random(it).nextBoolean() == hat }
        return assertNotNull(
            PetPlays.play(find, PetMood.Happy, from = 0, reach = 40, dark = dark, random = Random(seed)),
        )
    }

    /** One step, the pet at its scale ([size]) in a piece of sky with room for what flies above it and by its side. */
    @Composable
    private fun Step(
        step: PetStep,
        look: PetLook = PetLook.Critter,
        size: Dp = PetSize,
        sky: Color = PixelBuddyColors.Navy,
    ) {
        val pixel = size / PetSprites.SIZE
        Box(Modifier.background(sky).size(pixel * CELL_WIDTH, pixel * CELL_HEIGHT)) {
            PixelPet(
                frame = { step.frame },
                colors = ember,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = pixel * CELL_START),
                size = size,
                mirrored = { (if (step.move != 0) step.move else step.face) < 0 },
                props = { step.props },
                look = look,
                find = { step.find },
            )
        }
    }

    /** The steps of [script] that tell its story: from the first, evenly, up to it putting the find down. */
    private fun keyFrames(
        script: List<PetStep>,
        count: Int,
    ): List<PetStep> {
        val story = script.dropLast(1)
        return List(count) { i -> story[i * story.lastIndex / (count - 1)] }
    }

    @Test
    @Config(qualifiers = "w600dp-h1150dp-xhdpi")
    fun `screenshot each play's key frames, with the critter`() {
        compose.setContent {
            Column(Modifier.background(PixelBuddyColors.Shadow).padding(2.dp)) {
                FindLook.entries.forEach { find ->
                    Row { keyFrames(script(find), KEY_FRAMES).forEach { Step(it) } }
                }
            }
        }
        compose.onRoot().captureRoboImage("PetPlays.png")
    }

    @Test
    @Config(qualifiers = "w600dp-h700dp-xhdpi")
    fun `screenshot a few plays with other kinds, on the orange sky and in the dark`() {
        val kinds = listOf(PetLook.Bunny, PetLook.Robot, PetLook.Owl, PetLook.Crab, PetLook.Octopus, PetLook.Slime)
        val moments =
            listOf(
                // The shell at its ear, the star on its nose, the leaf as its hat, the acorn at its cheek, the pebble
                // carried in its mouth, the moonstone glowing at night.
                script(FindLook.Shell).first { it.find?.hold == FindHold.Face },
                script(FindLook.StarPiece).first { it.find?.hold == FindHold.Head && it.props.isNotEmpty() },
                script(FindLook.Leaf, hat = true).first { it.find?.hold == FindHold.Head },
                script(FindLook.Acorn).first { it.frame == PetFrame.Munch },
                script(FindLook.Pebble).first { it.find?.hold == FindHold.Face },
                script(FindLook.MoonStone, dark = true).first { step ->
                    step.props.any { it.prop == PetProp.GlowBright }
                },
            )
        compose.setContent {
            Column(Modifier.background(PixelBuddyColors.Shadow).padding(2.dp)) {
                kinds.forEachIndexed { i, look ->
                    val sky = if (i % 2 == 0) PixelBuddyColors.Orange else PixelBuddyColors.Navy
                    Row { moments.forEach { Step(it, look, sky = sky) } }
                }
            }
        }
        compose.onRoot().captureRoboImage("PetPlays_kinds.png")
    }

    @Test
    @Config(qualifiers = "w1000dp-h1000dp-mdpi")
    fun `every kind plays with every find, each step drawn`() {
        var look by mutableStateOf(PetLook.Critter)
        compose.setContent {
            Column {
                FindLook.entries.forEach { find ->
                    Row { script(find).forEach { Step(it, look, size = 16.dp) } }
                }
            }
        }
        PetLook.entries.forEach { kind ->
            look = kind
            val image = compose.onRoot().captureToImage().toPixelMap()
            // Drawn: the pet and its finds on the sky, not only the sky.
            val colors =
                (0 until 340).flatMap { y -> (0 until image.width step 2).map { x -> image[x, y] } }.toSet()
            assertTrue(colors.size > 4, "$kind: ${colors.size}")
        }
    }
}

/** How wide and high a step's piece of sky is, in the pet's pixels, and how far in from its start the pet stands. */
private const val CELL_WIDTH = 30
private const val CELL_HEIGHT = 34
private const val CELL_START = 3

/** How many steps of each play the contact sheet shows. */
private const val KEY_FRAMES = 6

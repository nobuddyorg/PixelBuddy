package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.ceil

/**
 * A retro world behind home (#303): a place as the levels of a classic game genre have it, drawn over the sky. Each is
 * an original design in a few colours; none copies a game's characters, places or art.
 */
enum class BackdropWorld {
    /** A bay at night as in a point-and-click adventure: palms, a tavern, a jetty with lanterns and a ship (#304). */
    PirateIsland,

    /** A crooked cartoon land at dusk: a low sun, streaky clouds, houses on a knoll; a tentacle peeks out (#305). */
    TentacleCartoon,

    /** Rooftops on a rainy night as in a detective adventure: an office window with blinds, a lamp, a neon sign (#306). */
    NoirCity,

    /** A mansion on a hill as in a horror adventure: bare trees, a crooked fence, gravestones and fog (#307). */
    HauntedMansion,

    /** Layers of trees as in a jump-and-run's first level: vines, a big moon or the sun through the leaves (#308). */
    Forest,

    /** A rock face as in a cave level: a gate, rails with a mine cart, lanterns on posts and a forge (#309). */
    Mine,
}

/** How much moves in a world (#303): the moving sky's setting (#81) decides it, so one choice rules both. */
enum class BackdropMotion {
    /** One picture: no frame loop. */
    Still,

    /** The world's own small motions. */
    Calm,

    /** Its extras too, and its far layers drift like a side-scroller's. */
    Lively,
}

/**
 * What [Backdrop] draws: the [world], how much of it moves and whether at half the speed ([slow]), like the moving
 * sky. It changes only with the settings, never per step.
 */
@Immutable
data class BackdropScene(
    val world: BackdropWorld,
    val motion: BackdropMotion = BackdropMotion.Still,
    val slow: Boolean = false,
) {
    /** How long one step takes: the moving sky's steps, so both move together. */
    val stepMillis: Long get() = if (slow) SkyScene.SLOW_STEP_MILLIS else SkyScene.STEP_MILLIS
}

/**
 * The [scene]'s world over the sky (#303), in whole sky pixels like [DitheredSky], tinted by the sky's [colors]: a
 * dusk sky makes it warm, a night sky dark, and its windows and lanterns light up at night. It lies over the moving
 * sky (#81) and below home's text, so every colour in it is [SkySprites.textSafe].
 *
 * It moves as [MovingSky] does: only while the screen is resumed, its window has the focus and nothing covers home
 * ([paused]), with Android's animations on and the battery saver off; else the last frame stays, or without motion
 * the still picture. A step redraws its own layer only. Decorative: TalkBack doesn't see it, and it takes no touches.
 */
@Composable
fun Backdrop(
    scene: BackdropScene,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    colors: List<Color> = PixelBuddyTheme.style.sky,
    scanlines: Boolean = PixelBuddyTheme.style.scanlines,
    dithering: Boolean = PixelBuddyTheme.style.dithering,
    pixelSize: Dp = SkyImage.PixelSize,
    /** The step it starts from: a preview or a test can show a moment of it. */
    startStep: Long = 0L,
) {
    val moving = scene.motion != BackdropMotion.Still && rememberMotionAllowed()
    val running = moving && !paused && LocalWindowInfo.current.isWindowFocused
    var step by remember { mutableLongStateOf(startStep) }
    val stepMillis = scene.stepMillis
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(running, stepMillis, lifecycle) {
        if (running) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { countSteps(step, stepMillis) { step = it } }
        }
    }
    val motion = if (moving) scene.motion else BackdropMotion.Still
    Spacer(
        modifier =
            modifier.graphicsLayer { clip = true }.drawWithCache {
                val block = SkyImage.blockPx(pixelSize.toPx())
                val area = BackdropArea.of(ceil(size.width / block).toInt(), ceil(size.height / block).toInt())
                val art = BackdropWorlds.art(scene.world, area, BackdropTones(colors, dithering))
                val painter = BackdropPainter(art, block, if (scanlines) SkyImage.Scanline.toArgb() else null)
                onDrawBehind { painter.draw(this, art.frame(step, motion)) }
            },
    )
}

/**
 * Draws a [WorldArt]'s frames, each of its pixels [BackdropArea.SCALE] sky pixels across and each sky pixel [block]
 * screen pixels. The layers are bitmaps made once in sky pixels, so the [scanline] darkens every other row of sky
 * pixels as [DitheredSky] does; the moving pictures once per picture (and row parity, with scanlines), keeping only
 * the [MAX_IMAGES] used last: a world with many poses doesn't hold a bitmap of each.
 */
private class BackdropPainter(
    private val art: WorldArt,
    private val block: Int,
    private val scanline: Int?,
) {
    private val layers = art.layers.map { bitmap(it.picture, it.y) }
    private val images =
        object : LinkedHashMap<Pair<Picture, Int>, ImageBitmap>(MAX_IMAGES, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Picture, Int>, ImageBitmap>?) =
                size > MAX_IMAGES
        }

    fun draw(
        scope: DrawScope,
        frame: BackdropFrame,
    ) {
        pictures(scope, frame, BackdropLayer.BEFORE_ALL)
        art.layers.forEachIndexed { index, layer ->
            val image = layers[index]
            val shift = frame.shifts[index]
            image(scope, image, shift, layer.y, layer.picture)
            if (shift != 0) image(scope, image, shift - art.area.width, layer.y, layer.picture)
            pictures(scope, frame, index)
        }
    }

    private fun pictures(
        scope: DrawScope,
        frame: BackdropFrame,
        after: Int,
    ) = frame.pictures.forEach { placed ->
        if (placed.after != after) return@forEach
        // Without scanlines a picture looks the same on every row.
        val parity = if (scanline != null) placed.y and 1 else 0
        val image = images.getOrPut(placed.picture to parity) { bitmap(placed.picture, placed.y) }
        image(scope, image, placed.x, placed.y, placed.picture)
    }

    private val unit = block * BackdropArea.SCALE

    private fun image(
        scope: DrawScope,
        image: ImageBitmap,
        x: Int,
        y: Int,
        picture: Picture,
    ) = scope.drawImage(
        image,
        dstOffset = IntOffset(x * unit, y * unit),
        dstSize = IntSize(picture.width * unit, picture.height * unit),
        filterQuality = FilterQuality.None,
    )

    /** [picture] as a bitmap in sky pixels with its top on the world's row [y], for the scanlines. */
    private fun bitmap(
        picture: Picture,
        y: Int,
    ): ImageBitmap {
        val scale = BackdropArea.SCALE
        val width = picture.width * scale
        val height = picture.height * scale
        val pixels =
            IntArray(width * height) { i ->
                val row = i / width
                lined(picture[i % width / scale, row / scale], y * scale + row, scanline)
            }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private companion object {
        /** Enough for every moving picture of a frame or two, so a step never makes its bitmaps again. */
        const val MAX_IMAGES = 96
        const val LOAD_FACTOR = 0.75f
    }
}

/** [argb] on sky row [y], under the [scanline] on the even rows; clear pixels stay clear. */
private fun lined(
    argb: Int,
    y: Int,
    scanline: Int?,
): Int = if (scanline != null && y % 2 == 0 && argb != 0) Dither.blend(argb, scanline) else argb

/** The worlds as one full-size image over the sky, for the wallpaper: pixel for pixel what home shows still. */
internal object BackdropImage {
    /**
     * Paints [world]'s still picture over [pixels], [width] × [height] screen pixels of the sky [colors] with one sky
     * pixel per [block] × [block], as [Dither.skyPixels] makes them, with the [scanline] on every other row of them.
     */
    fun paint(
        pixels: IntArray,
        width: Int,
        height: Int,
        block: Int,
        world: BackdropWorld,
        colors: List<Color>,
        dithering: Boolean,
        scanline: Int?,
    ) {
        val area = BackdropArea.of((width + block - 1) / block, (height + block - 1) / block)
        val art = BackdropWorlds.art(world, area, BackdropTones(colors, dithering))
        val still = art.compose(art.frame(0, BackdropMotion.Still))
        val unit = block * BackdropArea.SCALE
        for (y in 0 until height) {
            for (x in 0 until width) {
                val argb = still[x / unit, y / unit]
                if (argb != 0) pixels[y * width + x] = lined(argb, y / block, scanline)
            }
        }
    }
}

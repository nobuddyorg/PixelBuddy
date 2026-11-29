package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * Where the moving sky is (#81): its [step], which counts only while the sky moves, so nothing jumps when it goes on
 * after a pause. Read while drawing only: a new step redraws the sky's own layer and recomposes nothing.
 */
@Stable
class MovingSkyState(
    initialStep: Long = 0,
) {
    var step: Long by mutableLongStateOf(initialStep)
        internal set

    /** The step the saucer was tapped at, and zipped away from. */
    internal var ufoZip: Long by mutableLongStateOf(SkyMotion.NO_ZIP)

    /** The sky as last drawn and whether it moves, for [tap]: set by [MovingSky], never read while composing. */
    internal var drawn: DrawnSky? = null
    internal var moving: Boolean = false

    /** Whether the rainbow's weather was there at the last frame, and the step its fade began (#81). */
    private var rainbowOn = false
    private var rainbowSince = SkyMotion.LONG_AGO

    /**
     * A tap at [position], in pixels of the sky: true if it hit the saucer (8 dp around it count too), which then
     * zips away. That is the only touch the sky takes; it is false for anything else, so the tap does what it always
     * does. Only while the sky moves: a paused or still sky has nothing to catch.
     */
    fun tap(position: Offset): Boolean {
        val sky = drawn ?: return false
        if (!moving || SkyElement.Ufo !in SkyMotion.elements(sky.scene)) return false
        val ufo = SkyMotion.saucer(sky.scene, step, sky.area, ufoZip) ?: return false
        if (ufo.zipping) return false
        val left = ufo.x * sky.block - sky.slop
        val top = ufo.y * sky.block - sky.slop
        val right = (ufo.x + SkySprite.Ufo.width) * sky.block + sky.slop
        val bottom = (ufo.y + SkySprite.Ufo.height) * sky.block + sky.slop
        if (position.x !in left..right || position.y !in top..bottom) return false
        ufoZip = step
        return true
    }

    /** The rainbow's fade for [scene] at [step]: it turns where it is when its weather comes or goes. */
    internal fun rainbowSince(
        scene: SkyScene,
        step: Long,
    ): Long {
        val on = SkyElement.Rainbow in SkyMotion.elements(scene)
        if (on != rainbowOn) {
            rainbowOn = on
            rainbowSince = SkyMotion.rainbowTurn(rainbowSince, step)
        }
        return rainbowSince
    }
}

/** What [MovingSkyState.tap] needs of the sky as drawn: its scene and area, and the size of a sky pixel and the slop. */
internal class DrawnSky(
    val scene: SkyScene,
    val area: SkyArea,
    val block: Int,
    val slop: Float,
)

@Composable
fun rememberMovingSkyState(): MovingSkyState = remember { MovingSkyState() }

/**
 * Pixel sprites over [DitheredSky] (#81): the clouds, stars and moon of the [scene] and, lively, birds, a balloon,
 * the saucer, an aurora, the weather and the season, in whole sky pixels and a few steps a second, like the
 * background of an old game. They move only while the screen is resumed, its window has the focus (no notification
 * shade or dialog over it) and nothing else covers the sky ([paused]), with Android's animations on and the battery
 * saver off. Paused, the last frame stays; without animations or in the battery saver, a still sky shows: the moon
 * and stars that don't twinkle.
 *
 * Drawn in a layer of its own while drawing only: a step redraws this layer, nothing recomposes. Nothing is drawn
 * above [topInset] (the status bar), and the moon, the one bright sprite, stays in the [moonBand] below it, where
 * home has no text. With [scanlines] the sprites get the sky's lines too, so they are in the sky, not on the glass;
 * the balloon wears the [accent]. Decorative: TalkBack doesn't see it, and it takes no touches of its own; the screen
 * it is on may pass a tap to [MovingSkyState.tap], which only the saucer answers.
 */
@Composable
fun MovingSky(
    scene: SkyScene,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    topInset: Dp = 0.dp,
    moonBand: Dp = 32.dp,
    colors: List<Color> = PixelBuddyTheme.style.sky,
    scanlines: Boolean = PixelBuddyTheme.style.scanlines,
    accent: Color = PixelBuddyTheme.style.accent,
    state: MovingSkyState = rememberMovingSkyState(),
    pixelSize: Dp = SkyImage.PixelSize,
) {
    val moving = rememberMotionAllowed()
    val running = moving && !paused && LocalWindowInfo.current.isWindowFocused
    val stepMillis = scene.stepMillis
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(running, stepMillis, lifecycle, state) {
        if (running) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { move(state, stepMillis) }
    }
    SideEffect { state.moving = running }
    // A layer of its own, cut to its bounds: clouds come in from beyond the edges.
    Spacer(
        modifier =
            modifier.graphicsLayer { clip = true }.drawWithCache {
                val block = SkyImage.blockPx(pixelSize.toPx())
                // Whole sky pixels: the first row below the status bar, the last row of the moon's strip above home.
                val top = ceil(topInset.toPx() / block).toInt()
                val area =
                    SkyArea(
                        width = max(1, ceil(size.width / block).toInt()),
                        height = max(1, ceil(size.height / block).toInt()),
                        top = top,
                        moonBand = max(0, floor((topInset + moonBand).toPx() / block).toInt() - top),
                        visibleWidth = floor(size.width / block).toInt(),
                    )
                val painter = SkyPainter(scene, colors, scanlines, accent, area, block)
                state.drawn = DrawnSky(scene, area, block, UfoSlop.toPx())
                onDrawBehind {
                    val step = state.step
                    val frame =
                        SkyMotion.frame(
                            scene,
                            step,
                            area,
                            still = !moving,
                            ufoZip = state.ufoZip,
                            rainbowSince = state.rainbowSince(scene, step),
                        )
                    painter.draw(this, frame)
                }
            },
    )
}

/** A tap this close to the saucer still catches it: it is small and moving. */
private val UfoSlop = 8.dp

/**
 * Counts [MovingSkyState.step] up every [stepMillis] by the frame clock, until cancelled. An infinite animation, so
 * Compose tests leave the sky still unless they move the clock by hand.
 */
private suspend fun move(
    state: MovingSkyState,
    stepMillis: Long,
) {
    val first = state.step
    val start = withInfiniteAnimationFrameMillis { it }
    while (true) {
        val elapsed = withInfiniteAnimationFrameMillis { it } - start
        state.step = first + elapsed / stepMillis
        // Sleeps until the next step instead of asking for every frame.
        delay(stepMillis - elapsed % stepMillis)
    }
}

/**
 * Whether the sky may move: Android's animations are on and the battery saver is off. Re-read whenever the screen
 * is resumed, as Android doesn't announce a change of the animation scale; the battery saver is followed while it
 * is resumed.
 */
@Composable
internal fun rememberMotionAllowed(): Boolean {
    val context = LocalContext.current
    var allowed by remember(context) { mutableStateOf(motionAllowed(context)) }
    LifecycleResumeEffect(context) {
        allowed = motionAllowed(context)
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    allowed = motionAllowed(context)
                }
            }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onPauseOrDispose { context.unregisterReceiver(receiver) }
    }
    return allowed
}

private fun motionAllowed(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f &&
        context.getSystemService<PowerManager>()?.isPowerSaveMode != true

/**
 * Draws the sprites of a [SkyFrame] in [area], each sky pixel [block] screen pixels. The clouds and moon are tiny
 * bitmaps made once per scene and size; stars and the other single pixels are rects. With [scanlines] every even
 * row of sprite pixels is darkened like [DitheredSky] darkens the sky there; darker stays readable behind text.
 */
private class SkyPainter(
    private val scene: SkyScene,
    colors: List<Color>,
    scanlines: Boolean,
    private val area: SkyArea,
    private val block: Int,
) {
    /** The sky's colour per row, smooth, for the clouds' tints. */
    private val rows =
        Dither.verticalGradient(1, area.height, colors.map { it.toArgb() }.toIntArray(), dithered = false)
    private val images = HashMap<Long, ImageBitmap>()
    private val pixel = Size(block.toFloat(), block.toFloat())
    private val scanline = if (scanlines) SkyImage.Scanline.toArgb() else null

    fun draw(
        scope: DrawScope,
        frame: SkyFrame,
    ) {
        frame.sprites.forEach { sprite ->
            when (sprite.sprite) {
                SkySprite.Star -> star(scope, sprite)
                SkySprite.ShootingStar -> dot(scope, sprite.x, sprite.y, tail(sprite.level))
                SkySprite.Satellite -> dot(scope, sprite.x, sprite.y, SkySprites.StarBright)
                else -> image(scope, sprite)
            }
        }
    }

    private fun star(
        scope: DrawScope,
        star: PlacedSprite,
    ) {
        if (star.level == 0) {
            dot(scope, star.x, star.y, SkySprites.StarDim)
            return
        }
        dot(scope, star.x, star.y, SkySprites.StarBright)
        if (star.level < 2) return
        // A sparkle: a small cross around it, never above the free rows.
        dot(scope, star.x - 1, star.y, SkySprites.StarDim)
        dot(scope, star.x + 1, star.y, SkySprites.StarDim)
        if (star.y > area.top) dot(scope, star.x, star.y - 1, SkySprites.StarDim)
        dot(scope, star.x, star.y + 1, SkySprites.StarDim)
    }

    private fun tail(level: Int) = if (level == 0) SkySprites.StarBright else SkySprites.Tail[level - 1]

    private fun dot(
        scope: DrawScope,
        x: Int,
        y: Int,
        color: Color,
    ) {
        val shown = if (scanline == null) color else Color(lined(color.toArgb(), y))
        scope.drawRect(shown, Offset(x * block.toFloat(), y * block.toFloat()), pixel)
    }

    /** A sprite's pixel [argb] on sky row [y], under a scanline on the even rows; clear pixels stay clear. */
    private fun lined(
        argb: Int,
        y: Int,
    ): Int = if (scanline != null && y % 2 == 0 && argb != 0) Dither.blend(argb, scanline) else argb

    private fun image(
        scope: DrawScope,
        sprite: PlacedSprite,
    ) {
        val kind = sprite.sprite
        // A cloud's colour depends on its row, the moon's look on its level, the scanlines on the row of both.
        val key = (kind.ordinal.toLong() shl KIND_SHIFT) or (sprite.level.toLong() shl LEVEL_SHIFT) or sprite.y.toLong()
        val image = images.getOrPut(key) { render(sprite) }
        scope.drawImage(
            image,
            dstOffset = IntOffset(sprite.x * block, sprite.y * block),
            dstSize = IntSize(kind.width * block, kind.height * block),
            filterQuality = FilterQuality.None,
        )
    }

    private fun render(sprite: PlacedSprite): ImageBitmap {
        val kind = sprite.sprite
        val pixels =
            if (kind == SkySprite.Moon) {
                val phase = sprite.level.toFloat() / SkySprites.MOON_LOOKS
                val palette = intArrayOf(0, SkySprites.MoonShade.toArgb(), SkySprites.MoonLit.toArgb())
                val disc = SkySprites.moonPixels(phase, scene.southern)
                IntArray(disc.size) { i -> lined(palette[disc[i]], sprite.y + i / kind.width) }
            } else {
                val sky = Color(rows[(sprite.y + kind.height / 2).coerceIn(0, rows.lastIndex)])
                val (body, shade) = SkySprites.cloudColors(sky, scene.time, scene.overcast)
                val palette = intArrayOf(0, body.toArgb(), shade.toArgb())
                val shape = SkySprites.cloudPixels(kind)
                // Mirrored at level 1, so two clouds of a size don't look alike.
                IntArray(shape.size) { i ->
                    val x = i % kind.width
                    val column = if (sprite.level == 1) kind.width - 1 - x else x
                    lined(palette[shape[i - x + column]], sprite.y + i / kind.width)
                }
            }
        return Bitmap.createBitmap(pixels, kind.width, kind.height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private companion object {
        const val KIND_SHIFT = 48
        const val LEVEL_SHIFT = 32
    }
}

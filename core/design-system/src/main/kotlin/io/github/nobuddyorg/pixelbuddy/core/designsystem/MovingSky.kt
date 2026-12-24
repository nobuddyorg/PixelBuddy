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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import kotlin.math.min

/**
 * Where the moving sky is (#81): its [step], which counts only while the sky moves, so nothing jumps when it goes on
 * after a pause. Read while drawing only: a new step redraws at most the sky's own layer and recomposes nothing.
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
        if (!moving) return false
        val saucer = saucerAt() ?: return false
        if (!saucer.inflate(drawn?.slop ?: 0f).contains(position)) return false
        ufoZip = step
        return true
    }

    /**
     * Where the saucer is at [step], in pixels of the sky as last drawn; null while there is none to catch, also
     * once it zips away. Read it outside of composing, like [tap]; tests use it to find the saucer.
     */
    fun saucerAt(step: Long = this.step): Rect? {
        val sky = drawn ?: return null
        if (SkyElement.Ufo !in SkyMotion.elements(sky.scene)) return null
        val ufo = SkyMotion.saucer(sky.scene, step, sky.area, ufoZip)?.takeIf { !it.zipping } ?: return null
        val block = sky.block.toFloat()
        return Rect(
            left = ufo.x * block,
            top = ufo.y * block,
            right = (ufo.x + SkySprite.Ufo.width) * block,
            bottom = (ufo.y + SkySprite.Ufo.height) * block,
        )
    }

    /**
     * The sky's frame at its step for [scene] in [area], [still] or not. A step whose frame equals the last one doesn't
     * change it, so what draws it isn't drawn again.
     */
    internal fun frames(
        scene: SkyScene,
        area: SkyArea,
        still: Boolean,
    ): State<SkyFrame> =
        derivedStateOf {
            val step = step
            SkyMotion.frame(scene, step, area, still, ufoZip = ufoZip, rainbowSince = rainbowSince(scene, step))
        }

    /**
     * The rainbow's fade for [scene] at [step]: it turns where it is when its weather comes or goes. Asked again for
     * the same, it answers the same, as [frames] needs.
     */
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

/** What [MovingSkyState.tap] needs of the sky as drawn: its scene, its area, a sky pixel's size and the slop. */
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
 * and stars that don't twinkle. The day on the sky (#101, [SkyScene.habit]) decides its clouds, its stars and a storm
 * cloud, and stays in a still sky too; a [SkyScene.still] scene is only that, one picture without a frame loop.
 *
 * Drawn in a layer of its own while drawing only: a step redraws this layer, nothing recomposes, and a step that looks
 * like the last one, as about every other by day, redraws nothing either. Nothing is drawn above [topInset] (the
 * status bar), and the moon, the one bright sprite, stays in the [moonBand] below it, where home has no text. With
 * [scanlines] the sprites get the sky's lines too, so they are in the sky, not on the glass; the balloon wears the
 * [accent]. Decorative: TalkBack doesn't see it, and it takes no touches of its own; the screen it is on may pass a tap
 * to [MovingSkyState.tap], which only the saucer answers.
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
    // A still scene (#101) is one picture: it never starts the frame loop.
    val running = moving && !paused && !scene.still && LocalWindowInfo.current.isWindowFocused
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
                val frame by state.frames(scene, area, still = !moving || scene.still)
                onDrawBehind { painter.draw(this, frame) }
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
) = countSteps(state.step, stepMillis) { state.step = it }

/**
 * Counts on from [first], one step every [stepMillis] by the frame clock, handing each to [onStep], until cancelled.
 * Shared by the moving sky and the worlds behind home (#303), so they step together.
 */
internal suspend fun countSteps(
    first: Long,
    stepMillis: Long,
    onStep: (Long) -> Unit,
) {
    val start = withInfiniteAnimationFrameMillis { it }
    while (true) {
        val elapsed = withInfiniteAnimationFrameMillis { it } - start
        onStep(first + elapsed / stepMillis)
        // Sleeps until the next step instead of asking for every frame.
        delay(stepMillis - elapsed % stepMillis)
    }
}

/**
 * Whether the sky may move, and the pixel pet (#94): Android's animations are on and the battery saver is off. Re-read
 * whenever the screen is resumed, as Android doesn't announce a change of the animation scale; the battery saver is
 * followed while it is resumed.
 */
@Composable
fun rememberMotionAllowed(): Boolean =
    rememberReadOnResume(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED, read = ::motionAllowed)

/**
 * True if the user turned animations off (developer options or accessibility "Remove animations"), for movement that
 * still has a still form: the rail's wave, the search's pull, the launch pause's breathing. Re-read whenever the
 * screen is resumed, like [rememberMotionAllowed] (#155): home lives for days, and a change of the scale is no
 * configuration change.
 */
@Composable
fun rememberReducedMotion(): Boolean = rememberReadOnResume(read = ::animationsOff)

/** [read] from the context, again whenever the screen is resumed and, while it is, on each of the [broadcasts]. */
@Composable
private fun rememberReadOnResume(
    vararg broadcasts: String,
    read: (Context) -> Boolean,
): Boolean {
    val context = LocalContext.current
    var value by remember(context) { mutableStateOf(read(context)) }
    LifecycleResumeEffect(context) {
        value = read(context)
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    value = read(context)
                }
            }
        if (broadcasts.isNotEmpty()) {
            val filter = IntentFilter().apply { broadcasts.forEach(::addAction) }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        onPauseOrDispose { if (broadcasts.isNotEmpty()) context.unregisterReceiver(receiver) }
    }
    return value
}

private fun animationsOff(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

private fun motionAllowed(context: Context): Boolean =
    !animationsOff(context) && context.getSystemService<PowerManager>()?.isPowerSaveMode != true

/**
 * Draws a [SkyFrame] in [area], each sky pixel [block] screen pixels. The clouds, the moon and the other sprites of
 * more than a pixel are tiny bitmaps made once per scene and size; the aurora, the fog, the rainbow and the
 * lightning's veil are bitmaps made once when they first show, then only moved or faded; stars, drops and the other
 * single pixels are rects. With [scanlines] every even row of sprite pixels is darkened like [DitheredSky] darkens
 * the sky there; darker stays readable behind text.
 */
private class SkyPainter(
    private val scene: SkyScene,
    colors: List<Color>,
    scanlines: Boolean,
    private val accent: Color,
    private val area: SkyArea,
    private val block: Int,
) {
    /** How grey the clouds are, the same for all of them in a scene (#101). */
    private val cloudShade = SkyMotion.cloudShade(scene)

    /** The sky's colour per row, smooth, for the clouds' tints and the veils over the sky. */
    private val rows =
        Dither.verticalGradient(1, area.height, colors.map { it.toArgb() }.toIntArray(), dithered = false)
    private val images = HashMap<Long, ImageBitmap>()
    private val pixel = Size(block.toFloat(), block.toFloat())
    private val scanline = if (scanlines) SkyImage.Scanline.toArgb() else null
    private val auroraImage by lazy { aurora() }
    private val fogImage by lazy { fog() }
    private val rainbowArc by lazy { SkySprites.rainbow(area) }
    private val rainbowImage by lazy { rainbow(rainbowArc) }
    private val flashImage by lazy { flash() }

    fun draw(
        scope: DrawScope,
        frame: SkyFrame,
    ) {
        // The flash lights the sky, so everything in it stands dark against it.
        if (frame.flash) {
            flashImage?.let { (image, height) -> stretch(scope, image, 0, area.top, area.width, height) }
        }
        frame.aurora?.let { shift ->
            auroraImage?.let { (image, height) -> round(scope, image, shift, area.top, height) }
        }
        frame.sprites.forEach { sprite ->
            when (sprite.sprite) {
                SkySprite.Star -> star(scope, sprite)
                SkySprite.ShootingStar -> dot(scope, sprite.x, sprite.y, tail(sprite.level))
                SkySprite.Satellite -> dot(scope, sprite.x, sprite.y, SkySprites.StarBright)
                SkySprite.Raindrop -> drop(scope, sprite)
                SkySprite.Snowflake -> dot(scope, sprite.x, sprite.y, snow(sprite.y))
                SkySprite.Leaf -> leaf(scope, sprite)
                SkySprite.Firefly -> dot(scope, sprite.x, sprite.y, firefly(sprite.level, sprite.y))
                else -> image(scope, sprite)
            }
        }
        frame.fog?.let { shift -> fogImage?.let { (image, top) -> round(scope, image, shift, top, image.height) } }
        if (frame.rainbow > 0) {
            rainbowImage?.let { image ->
                scope.drawImage(
                    image,
                    dstOffset = IntOffset(rainbowArc.x * block, rainbowArc.y * block),
                    dstSize = IntSize(rainbowArc.width * block, rainbowArc.height * block),
                    alpha = frame.rainbow.toFloat() / SkyMotion.RAINBOW_LEVELS,
                    filterQuality = FilterQuality.None,
                )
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

    private fun drop(
        scope: DrawScope,
        drop: PlacedSprite,
    ) {
        dot(scope, drop.x, drop.y, SkySprites.Raindrop)
        dot(scope, drop.x, drop.y + 1, SkySprites.Raindrop)
    }

    /** Four pixels on a slant, which flips as it tumbles. */
    private fun leaf(
        scope: DrawScope,
        leaf: PlacedSprite,
    ) {
        val color = SkySprites.Leaves[leaf.level shr 1]
        val flipped = leaf.level and 1
        dot(scope, leaf.x + 1 - flipped, leaf.y, color)
        dot(scope, leaf.x + 2 - flipped, leaf.y, color)
        dot(scope, leaf.x + flipped, leaf.y + 1, color)
        dot(scope, leaf.x + 1 + flipped, leaf.y + 1, color)
    }

    /** Snow and fireflies take the sky's colour where they are into account: worked out once per row. */
    private val snowRows = arrayOfNulls<Color>(area.height)
    private val fireflyRows = Array(2) { arrayOfNulls<Color>(area.height) }

    private fun snow(y: Int): Color {
        val row = y.coerceIn(0, area.height - 1)
        return snowRows[row] ?: SkySprites.snowColor(Color(rows[row])).also { snowRows[row] = it }
    }

    private fun firefly(
        level: Int,
        y: Int,
    ): Color {
        val row = y.coerceIn(0, area.height - 1)
        val colors = fireflyRows[level - 1]
        return colors[row] ?: SkySprites.fireflyColor(level, Color(rows[row])).also { colors[row] = it }
    }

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
        // A cloud's colour depends on its row, so does every sprite's scanlines; the others only need the row's
        // evenness, which keeps the moving ones to a few bitmaps.
        val row = if (kind in CLOUDS || kind == SkySprite.Moon) sprite.y else sprite.y and 1
        // The beam looks the same at every level, only fainter.
        val level = if (kind == SkySprite.Beam) 0 else sprite.level
        val key = (kind.ordinal.toLong() shl KIND_SHIFT) or (level.toLong() shl LEVEL_SHIFT) or row.toLong()
        val image = images.getOrPut(key) { render(sprite) }
        scope.drawImage(
            image,
            dstOffset = IntOffset(sprite.x * block, sprite.y * block),
            dstSize = IntSize(kind.width * block, kind.height * block),
            // The beam is a faint veil that fades in and out.
            alpha = if (kind == SkySprite.Beam) sprite.level * SkySprites.BEAM_ALPHA else 1f,
            filterQuality = FilterQuality.None,
        )
    }

    private fun render(sprite: PlacedSprite): ImageBitmap {
        val kind = sprite.sprite
        val pixels =
            when (kind) {
                SkySprite.Moon -> {
                    val phase = sprite.level.toFloat() / SkySprites.MOON_LOOKS
                    val palette = intArrayOf(0, SkySprites.MoonShade.toArgb(), SkySprites.MoonLit.toArgb())
                    val disc = SkySprites.moonPixels(phase, scene.southern)
                    IntArray(disc.size) { i -> lined(palette[disc[i]], sprite.y + i / kind.width) }
                }

                in CLOUDS -> {
                    val sky = Color(rows[(sprite.y + kind.height / 2).coerceIn(0, rows.lastIndex)])
                    val (body, shade) =
                        SkySprites.cloudColors(sky, scene.time, overcast = cloudShade >= 1, dark = cloudShade >= 2)
                    shaped(SkySprites.cloudPixels(kind), listOf(body, shade), sprite, mirrored = sprite.level == 1)
                }

                else -> {
                    val palette = SkySprites.palette(kind, sprite.level, accent)
                    // The blimp and the paper plane head the way they go.
                    val mirrored = sprite.level == 1 && (kind == SkySprite.Blimp || kind == SkySprite.PaperPlane)
                    shaped(SkySprites.pixels(kind, sprite.level), palette, sprite, mirrored)
                }
            }
        return bitmap(pixels, kind.width, kind.height)
    }

    /** [shape]'s pixels in [colors] (from index 1), mirrored if asked, with the scanlines of [sprite]'s rows. */
    private fun shaped(
        shape: IntArray,
        colors: List<Color>,
        sprite: PlacedSprite,
        mirrored: Boolean,
    ): IntArray {
        val width = sprite.sprite.width
        val palette = IntArray(colors.size + 1) { if (it == 0) 0 else colors[it - 1].toArgb() }
        return IntArray(shape.size) { i ->
            val x = i % width
            val column = if (mirrored) width - 1 - x else x
            lined(palette[shape[i - x + column]], sprite.y + i / width)
        }
    }

    private fun bitmap(
        pixels: IntArray,
        width: Int,
        height: Int,
    ): ImageBitmap = Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()

    /** [image] across the whole width, moved [shift] pixels to the right and round again, from row [y]. */
    private fun round(
        scope: DrawScope,
        image: ImageBitmap,
        shift: Int,
        y: Int,
        height: Int,
    ) {
        stretch(scope, image, shift - area.width, y, area.width, height)
        stretch(scope, image, shift, y, area.width, height)
    }

    private fun stretch(
        scope: DrawScope,
        image: ImageBitmap,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
    ) = scope.drawImage(
        image,
        dstOffset = IntOffset(x * block, y * block),
        dstSize = IntSize(width * block, height * block),
        filterQuality = FilterQuality.None,
    )

    /** The aurora in the upper quarter of the sky, and how many rows it has; null if there is no room. */
    private fun aurora(): Pair<ImageBitmap, Int>? {
        val height = (area.height * AURORA_BAND).toInt() - area.top
        if (height <= 0) return null
        val shape = SkySprites.auroraPixels(area.width, height)
        val palette = intArrayOf(0) + SkySprites.Aurora.map { it.toArgb() }
        val pixels = IntArray(shape.size) { i -> lined(palette[shape[i]], area.top + i / area.width) }
        return bitmap(pixels, area.width, height) to height
    }

    /** The fog over the lower half of the sky, and its first row; null if there is no room. */
    private fun fog(): Pair<ImageBitmap, Int>? {
        val top = max(area.top, (area.height * FOG_TOP).toInt())
        val height = (area.height * FOG_BOTTOM).toInt() - top
        if (height <= 0) return null
        val shape = SkySprites.fogPixels(area.width, height)
        val colors = IntArray(height) { SkySprites.fogColor(Color(rows[top + it])).toArgb() }
        val pixels =
            IntArray(shape.size) { i ->
                val y = i / area.width
                if (shape[i] == SkySprites.CLEAR) 0 else lined(colors[y], top + y)
            }
        return bitmap(pixels, area.width, height) to top
    }

    /** The rainbow's arc, its colours from the sky behind each row; null if none of it is in the sky. */
    private fun rainbow(arc: SkySprites.Arc): ImageBitmap? {
        if (arc.width <= 0 || arc.height <= 0) return null
        val bands = SkySprites.RainbowBands.size
        val colors =
            IntArray(arc.height * bands) {
                SkySprites.rainbowColor(it % bands, Color(rows[arc.y + it / bands])).toArgb()
            }
        val pixels =
            IntArray(arc.pixels.size) { i ->
                val y = i / arc.width
                val band = arc.pixels[i]
                if (band == SkySprites.CLEAR) 0 else lined(colors[y * bands + band - 1], arc.y + y)
            }
        return bitmap(pixels, arc.width, arc.height)
    }

    /**
     * The lightning's white veil over the upper sky, fading out downwards, as a column of one pixel to stretch
     * across; each row no brighter than [SkySprites.flashAlpha] allows over the sky there. With its rows.
     */
    private fun flash(): Pair<ImageBitmap, Int>? {
        val height = (area.height * FLASH_BAND).toInt() - area.top
        if (height <= 0) return null
        val pixels =
            IntArray(height) { y ->
                val fade = 1f - y.toFloat() / height
                val alpha = min(SkySprites.FLASH_ALPHA * fade, SkySprites.flashAlpha(Color(rows[area.top + y])))
                Color.White.copy(alpha = alpha).toArgb()
            }
        return bitmap(pixels, 1, height) to height
    }

    private companion object {
        const val KIND_SHIFT = 48
        const val LEVEL_SHIFT = 32
        val CLOUDS = setOf(SkySprite.LargeCloud, SkySprite.MediumCloud, SkySprite.SmallCloud)

        /** The aurora in the upper quarter, the fog from 35 % to 95 % down, the flash in the upper 35 %. */
        const val AURORA_BAND = 0.25f
        const val FOG_TOP = 0.35f
        const val FOG_BOTTOM = 0.95f
        const val FLASH_BAND = 0.35f
    }
}

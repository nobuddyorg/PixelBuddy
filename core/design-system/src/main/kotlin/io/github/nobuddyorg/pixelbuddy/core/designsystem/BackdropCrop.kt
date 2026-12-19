package io.github.nobuddyorg.pixelbuddy.core.designsystem

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A card's picture of [world] (#337): the world over the sky as home draws it on this phone's screen, still, cut to
 * where its landmark stands ([WorldArt.focus]) and enlarged by a whole number of times, so its pixels stay sharp. The
 * same art as home, the sky's [colors], [dithering] and [scanlines] included: no picture of it is shipped.
 *
 * Built off the main thread as [LocalBackdropBuilds] has it, then faded in; until then nothing is drawn. A built card
 * is kept for a while, so scrolling back or opening the picker again shows it at once. Decorative: TalkBack doesn't see
 * it, and it takes no touches.
 */
@Composable
fun BackdropCrop(
    world: BackdropWorld,
    modifier: Modifier = Modifier,
    colors: List<Color> = PixelBuddyTheme.style.sky,
    scanlines: Boolean = PixelBuddyTheme.style.scanlines,
    dithering: Boolean = PixelBuddyTheme.style.dithering,
    pixelSize: Dp = SkyImage.PixelSize,
) {
    val block = SkyImage.blockPx(with(LocalDensity.current) { pixelSize.toPx() })
    val window = LocalWindowInfo.current.containerSize
    // Home's screen in sky pixels; a window not laid out yet is taken as a phone's.
    val screen =
        if (window.width > 0 && window.height > 0) {
            IntSize(ceil(window.width / block.toFloat()).toInt(), ceil(window.height / block.toFloat()).toInt())
        } else {
            IntSize(PHONE_WIDTH, PHONE_HEIGHT)
        }
    val scanline = if (scanlines) SkyImage.Scanline.toArgb() else null
    val builds = if (LocalInspectionMode.current) BackdropBuilds.Now else LocalBackdropBuilds.current
    val context = builds.context
    if (context == null) {
        Spacer(
            modifier.drawWithCache {
                val card = IntSize(size.width.roundToInt(), size.height.roundToInt())
                val crop = BackdropCrops.get(CropKey(world, screen, card, colors, dithering, scanline))
                onDrawBehind { crop?.draw(this) }
            },
        )
        return
    }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val key = CropKey(world, screen, size, colors, dithering, scanline).takeIf { size.width > 0 && size.height > 0 }
    val built by produceState(key?.let(BackdropCrops::cached), key) {
        if (key != null && value?.key != key) value = withContext(context) { BackdropCrops.get(key) }
    }
    val shown = built?.takeIf { it.key == key }
    val fade = remember { Animatable(if (shown != null) 1f else 0f) }
    val reducedMotion = rememberReducedMotion()
    LaunchedEffect(shown != null) {
        when {
            shown == null -> fade.snapTo(0f)
            reducedMotion -> fade.snapTo(1f)
            else -> fade.animateTo(1f, tween(FADE_MILLIS))
        }
    }
    Spacer(
        modifier
            .onSizeChanged { size = it }
            .graphicsLayer {
                clip = true
                alpha = fade.value
            }.drawBehind { shown?.draw(this) },
    )
}

/** All a card's picture depends on: the [world], home's [screen] in sky pixels, the [card]'s size and the sky's look. */
internal data class CropKey(
    val world: BackdropWorld,
    val screen: IntSize,
    val card: IntSize,
    val colors: List<Color>,
    val dithering: Boolean,
    val scanline: Int?,
)

/**
 * Which part of a screen [screen] sky pixels big a card [card] screen pixels big shows of a world's [focus] on [area]:
 * the sky pixels from [x], [y] on, [width] × [height] of them, each [zoom] × [zoom] screen pixels. The zoom is the
 * largest whole number that still shows all of the focus, at least 1; the part is centred on the focus and kept on the
 * screen.
 */
internal data class CropFrame(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val zoom: Int,
) {
    companion object {
        fun of(
            focus: BackdropFocus,
            area: BackdropArea,
            screen: IntSize,
            card: IntSize,
        ): CropFrame {
            val scale = BackdropArea.SCALE
            // The focus in sky pixels, at least one each way.
            val left = focus.left * area.width * scale
            val top = focus.top * area.height * scale
            val wide = max(1f, (focus.right - focus.left) * area.width * scale)
            val tall = max(1f, (focus.bottom - focus.top) * area.height * scale)
            val zoom = max(1, min(card.width / wide, card.height / tall).toInt())
            val width = min(screen.width, max(1, ceil(card.width / zoom.toFloat()).toInt()))
            val height = min(screen.height, max(1, ceil(card.height / zoom.toFloat()).toInt()))
            val x = (left + wide / 2 - width / 2f).roundToInt().coerceIn(0, max(0, screen.width - width))
            val y = (top + tall / 2 - height / 2f).roundToInt().coerceIn(0, max(0, screen.height - height))
            return CropFrame(x, y, width, height, zoom)
        }
    }
}

/** A card's picture for [key]: [image] in sky pixels, drawn [zoom] times as big and centred on the card. */
internal class BuiltCrop(
    val key: CropKey,
    private val image: ImageBitmap,
    private val zoom: Int,
) {
    fun draw(scope: DrawScope) {
        val wide = image.width * zoom
        val tall = image.height * zoom
        scope.drawImage(
            image,
            dstOffset = IntOffset((key.card.width - wide) / 2, (key.card.height - tall) / 2),
            dstSize = IntSize(wide, tall),
            filterQuality = FilterQuality.None,
        )
    }
}

/** The cards' pictures, made and kept: the last [KEPT] of them, enough for every world in the picker twice. */
internal object BackdropCrops {
    private val kept =
        object : LinkedHashMap<CropKey, BuiltCrop>(KEPT, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CropKey, BuiltCrop>?) = size > KEPT
        }

    /** [key]'s picture if it was made before. */
    fun cached(key: CropKey): BuiltCrop? = synchronized(kept) { kept[key] }

    /** [key]'s picture, made now unless made before; null for a card of no size. Blocking. */
    fun get(key: CropKey): BuiltCrop? {
        if (key.card.width <= 0 || key.card.height <= 0) return null
        cached(key)?.let { return it }
        val built = build(key)
        synchronized(kept) { kept[key] = built }
        return built
    }

    /**
     * The worlds' still pictures on a whole screen with their focus, by world, screen and sky: the last [STILLS] of
     * them, so cards of other sizes, as on another screen or in another layout, are only cut anew.
     */
    private val stills =
        object : LinkedHashMap<CropKey, Pair<Picture, BackdropFocus>>(STILLS, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CropKey, Pair<Picture, BackdropFocus>>?) =
                size > STILLS
        }

    private fun still(key: CropKey): Pair<Picture, BackdropFocus> {
        val whole = key.copy(card = IntSize.Zero)
        synchronized(stills) { stills[whole] }?.let { return it }
        val area = BackdropArea.of(key.screen.width, key.screen.height)
        val art = BackdropWorlds.art(key.world, area, BackdropTones(key.colors, key.dithering))
        val still = art.compose(art.frame(0, BackdropMotion.Still)) to art.focus
        synchronized(stills) { stills[whole] = still }
        return still
    }

    private fun build(key: CropKey): BuiltCrop {
        val screen = key.screen
        val (still, focus) = still(key)
        val frame = CropFrame.of(focus, BackdropArea.of(screen.width, screen.height), screen, key.card)
        val pixels = cropPixels(still, frame, key, screen)
        val bitmap = Bitmap.createBitmap(pixels, frame.width, frame.height, Bitmap.Config.ARGB_8888)
        return BuiltCrop(key, bitmap.asImageBitmap().apply { prepareToDraw() }, frame.zoom)
    }

    /** The [frame]'s sky pixels of the [still] world over the sky of a [screen], as [DitheredSky] has the sky. */
    fun cropPixels(
        still: Picture,
        frame: CropFrame,
        key: CropKey,
        screen: IntSize,
    ): IntArray {
        val sky =
            Dither.verticalGradient(
                screen.width,
                screen.height,
                key.colors.map { it.toArgb() }.toIntArray(),
                dithered = key.dithering,
            )
        val scale = BackdropArea.SCALE
        return IntArray(frame.width * frame.height) { i ->
            val x = frame.x + i % frame.width
            val y = frame.y + i / frame.width
            val world = still[x / scale, y / scale]
            val under = if (world != 0) world else sky[y * screen.width + x]
            if (key.scanline != null && y % 2 == 0) Dither.blend(under, key.scanline) else under
        }
    }

    private const val KEPT = 40
    private const val STILLS = 16
    private const val LOAD_FACTOR = 0.75f
}

/** How long a card's picture takes to fade in once it is ready. */
private const val FADE_MILLIS = 200

/** A phone's screen in sky pixels: 411 × 891 dp at 1.5 dp a sky pixel. */
private const val PHONE_WIDTH = 274
private const val PHONE_HEIGHT = 594

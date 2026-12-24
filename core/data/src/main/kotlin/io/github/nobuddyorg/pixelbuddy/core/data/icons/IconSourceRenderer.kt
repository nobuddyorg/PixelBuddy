package io.github.nobuddyorg.pixelbuddy.core.data.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.createBitmap
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.IconStyle
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.OriginalShape
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.PixelImage
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Which part of an adaptive icon is the source. Stored in the settings (#14): don't rename. */
@Serializable
enum class IconLayer {
    /** Background and foreground. */
    Full,

    /** Foreground only. */
    Foreground,

    /** The usable monochrome layer (Android 13+) in [IconSourceRenderer.MONOCHROME_TINT], else the foreground. */
    Monochrome,
}

/**
 * Draws an app's icon into an ARGB buffer for the pixel engine. Adaptive icons are drawn layer by layer, without
 * the system mask, so Samsung's frames and squircles never appear; the engine applies PixelBuddy's own mask.
 */
object IconSourceRenderer {
    /** White, so palettes and tints can colour it. */
    const val MONOCHROME_TINT: Int = 0xFFFFFFFF.toInt()

    /**
     * Adaptive layers are 108 dp with the visible icon in the middle 72 dp; this scale makes those 72 dp fill the
     * output.
     */
    private const val ADAPTIVE_SCALE = 108f / 72f

    fun isAdaptive(drawable: Drawable): Boolean = drawable is AdaptiveIconDrawable

    /** The shape to use for [drawable]: legacy icons have their own outline, so they are never masked. */
    fun shapeFor(
        drawable: Drawable,
        preferred: IconShape,
    ): IconShape = if (isAdaptive(drawable)) preferred else IconShape.FreeStanding

    fun render(
        drawable: Drawable,
        size: Int,
        layer: IconLayer = IconLayer.Full,
        shape: IconShape = IconShape.Masked,
    ): PixelImage {
        if (drawable !is AdaptiveIconDrawable) return paint(size) { draw(it, drawable, 0, size) }
        if (layer == IconLayer.Monochrome && hasMonochrome(drawable)) return renderMonochrome(drawable, size)
        return paint(size) { drawAdaptive(it, drawable, size, layer, shape) }
    }

    /** What [draw] paints on a transparent square of [size]. */
    private inline fun paint(
        size: Int,
        draw: (Canvas) -> Unit,
    ): PixelImage {
        val bitmap = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap))
        val pixels = IntArray(size * size)
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
        bitmap.recycle()
        return PixelImage(size, size, pixels)
    }

    /**
     * [drawable] as the phone shows it, for the original icons: an adaptive icon in [shape] (the system's own by
     * default), a layer of it ([layer]) free-standing. [themed] draws its themed (monochrome) icon in
     * [IconStyle.THEMED_INK] on an [IconStyle.THEMED_PLATE] plate, if it has one; other icons keep their colours.
     * Legacy icons have their own outline and are drawn as they are.
     */
    fun renderShown(
        drawable: Drawable,
        size: Int,
        layer: IconLayer = IconLayer.Full,
        shape: OriginalShape = OriginalShape.Phone,
        themed: Boolean = false,
    ): PixelImage {
        val theme = themed && hasMonochrome(drawable)
        if (layer != IconLayer.Full && drawable is AdaptiveIconDrawable && !theme) {
            return render(drawable, size, layer, IconShape.FreeStanding)
        }
        val bitmap = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (drawable is AdaptiveIconDrawable && (shape != OriginalShape.Phone || theme)) {
            // The shape first, then the icon only where it is: smooth edges, unlike a clip.
            canvas.drawPath(shapePath(drawable, shape, size), Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.saveLayer(null, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) })
            val full = (size * ADAPTIVE_SCALE).toInt()
            val offset = (size - full) / 2
            if (theme) {
                canvas.drawColor(IconStyle.THEMED_PLATE)
                drawMonochrome(canvas, drawable, IconStyle.THEMED_INK, offset, full)
            } else {
                drawable.background?.let { draw(canvas, it, offset, full) }
                drawable.foreground?.let { draw(canvas, it, offset, full) }
            }
            canvas.restore()
        } else {
            draw(canvas, drawable, 0, size)
        }
        val pixels = IntArray(size * size)
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
        bitmap.recycle()
        return PixelImage(size, size, pixels)
    }

    /** [shape] filling [size] × [size]; the phone's own from [icon], or a squircle if it has none. */
    internal fun shapePath(
        icon: AdaptiveIconDrawable,
        shape: OriginalShape,
        size: Int,
    ): Path {
        val s = size.toFloat()
        return when (shape) {
            OriginalShape.Phone -> {
                val old = icon.copyBounds()
                icon.setBounds(0, 0, size, size)
                val mask = Path(icon.iconMask)
                icon.bounds = old
                val box = RectF().also { mask.computeBounds(it, true) }
                if (box.width() > 0 && box.height() > 0) mask else shapePath(icon, OriginalShape.Squircle, size)
            }

            OriginalShape.Circle -> {
                Path().apply { addCircle(s / 2, s / 2, s / 2, Path.Direction.CW) }
            }

            OriginalShape.Rounded -> {
                Path().apply { addRoundRect(0f, 0f, s, s, s * ROUNDED, s * ROUNDED, Path.Direction.CW) }
            }

            OriginalShape.Square -> {
                Path().apply { addRect(0f, 0f, s, s, Path.Direction.CW) }
            }

            OriginalShape.Squircle -> {
                Path().apply {
                    val r = s / 2
                    for (i in 0 until SQUIRCLE_POINTS) {
                        val t = 2 * PI * i / SQUIRCLE_POINTS
                        val c = cos(t)
                        val n = sin(t)
                        val x = r + r * sign(c) * abs(c).pow(SQUIRCLE_POWER)
                        val y = r + r * sign(n) * abs(n).pow(SQUIRCLE_POWER)
                        if (i == 0) moveTo(x.toFloat(), y.toFloat()) else lineTo(x.toFloat(), y.toFloat())
                    }
                    close()
                }
            }
        }
    }

    /** The corner radius of [OriginalShape.Rounded] in its side. */
    private const val ROUNDED = 0.22f

    /** A superellipse of degree 4: |x|⁴ + |y|⁴ = 1, drawn with this many points. */
    private const val SQUIRCLE_POINTS = 96
    private const val SQUIRCLE_POWER = 0.5

    private fun drawAdaptive(
        canvas: Canvas,
        icon: AdaptiveIconDrawable,
        size: Int,
        layer: IconLayer,
        shape: IconShape,
    ) {
        val full = (size * ADAPTIVE_SCALE).toInt()
        val offset = (size - full) / 2
        if (layer == IconLayer.Full && shape == IconShape.Masked) {
            icon.background?.let { draw(canvas, it, offset, full) }
        }
        icon.foreground?.let { draw(canvas, it, offset, full) }
    }

    /** The visible part of [icon]'s monochrome layer in [MONOCHROME_TINT]; it must have one. */
    private fun renderMonochrome(
        icon: AdaptiveIconDrawable,
        size: Int,
    ): PixelImage {
        val full = (size * ADAPTIVE_SCALE).toInt()
        return paint(size) { drawMonochrome(it, icon, MONOCHROME_TINT, (size - full) / 2, full) }
    }

    /** [icon]'s monochrome layer in [tint]; it must have one. Leaves the layer as it was. */
    private fun drawMonochrome(
        canvas: Canvas,
        icon: AdaptiveIconDrawable,
        tint: Int,
        offset: Int,
        size: Int,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val monochrome = icon.monochrome ?: return
        val old = monochrome.colorFilter
        monochrome.colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN)
        draw(canvas, monochrome, offset, size)
        monochrome.colorFilter = old
    }

    private fun draw(
        canvas: Canvas,
        drawable: Drawable,
        offset: Int,
        size: Int,
    ) {
        val old = drawable.copyBounds()
        drawable.setBounds(offset, offset, offset + size, offset + size)
        drawable.draw(canvas)
        drawable.bounds = old
    }

    /**
     * The icon has a usable themed-icon monochrome layer (Android 13+). Some apps ship an empty one, or an opaque
     * picture that is one solid square in a single colour; their icons go without it. Draws the layer once, small.
     */
    fun hasMonochrome(drawable: Drawable): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val icon = drawable as? AdaptiveIconDrawable ?: return false
        if (icon.monochrome == null) return false
        val pixels = renderMonochrome(icon, MONOCHROME_PROBE).pixels
        // Thin or translucent lines are a shape too, so little opacity is enough for not being empty.
        return pixels.count { (it ushr 24) >= VISIBLE } >= pixels.size / MIN_FOREGROUND_SHARE &&
            pixels.count { (it ushr 24) >= OPAQUE_ENOUGH } <= pixels.size * MAX_MONOCHROME_SHARE
    }

    /** The side the monochrome layer is drawn at to look at it: hairlines still show. */
    private const val MONOCHROME_PROBE = 96

    /** A monochrome layer covering more of the icon than this has no shape left. */
    private const val MAX_MONOCHROME_SHARE = 0.95f

    /** The least alpha that counts as painted at all. */
    private const val VISIBLE = 16

    /**
     * For neon outlines (#29): the picture to trace and, if different, the one to take the colours from. An adaptive
     * icon is traced from its monochrome layer (clean shapes, made for one colour) if it has a usable one
     * ([hasMonochrome]), unless [layer] asks for the foreground, else from its foreground: the background layer is the
     * plate, so it is left out exactly instead of being guessed. The colours come from the full icon, plate included,
     * so a light glyph on a plate is outlined in the plate colour. Only an icon with an empty foreground is traced
     * whole.
     */
    fun neonSources(
        drawable: Drawable,
        size: Int,
        layer: IconLayer,
    ): Pair<PixelImage, PixelImage?> {
        if (drawable !is AdaptiveIconDrawable) return render(drawable, size) to null
        val full = render(drawable, size, IconLayer.Full, IconShape.Masked)
        if (layer != IconLayer.Foreground && hasMonochrome(drawable)) {
            return renderMonochrome(drawable, size) to full
        }
        val foreground = render(drawable, size, IconLayer.Foreground, IconShape.FreeStanding)
        val painted = foreground.pixels.count { (it ushr 24) >= OPAQUE_ENOUGH }
        return if (painted >= foreground.pixels.size / MIN_FOREGROUND_SHARE) foreground to full else full to null
    }

    /** A foreground covering less than 1/[MIN_FOREGROUND_SHARE] of the icon is treated as empty. */
    private const val MIN_FOREGROUND_SHARE = 200
    private const val OPAQUE_ENOUGH = 128

    /**
     * A cheap fingerprint of how [drawable] looks (16 × 16 render), to notice icon changes without a package update,
     * e.g. from Galaxy Themes.
     */
    fun fingerprint(drawable: Drawable): Long {
        val pixels = render(drawable, FINGERPRINT_SIZE, IconLayer.Full, IconShape.Masked).pixels
        var hash = FNV_OFFSET
        for (p in pixels) {
            hash = (hash xor p.toLong()) * FNV_PRIME
        }
        return hash
    }

    private const val FINGERPRINT_SIZE = 16
    private const val FNV_OFFSET = -0x340d631b7bdddcdbL
    private const val FNV_PRIME = 0x100000001b3L
}

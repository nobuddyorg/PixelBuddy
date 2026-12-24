package io.github.nobuddyorg.pixelbuddy.core.data.background

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import io.github.nobuddyorg.pixelbuddy.core.data.settings.BackgroundPicture
import io.github.nobuddyorg.pixelbuddy.core.data.store.writeOnceOrSkip
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.PictureRenderer
import io.github.nobuddyorg.pixelbuddy.core.pixelengine.PixelImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The picture the user chose as home's background. It is decoded once with size limits, scaled to at most [MAX_PX]
 * on its longer side and kept as a JPEG in [directory], named after its SHA-256: nothing refers to the original
 * picture afterwards (no persisted URI grant). Only the ones in use are kept ([retain]). The directory is in no backup
 * and no settings export; only a cartridge exported on its own takes its picture along ([bytes], #335).
 */
class BackgroundStore(
    private val directory: File,
) {
    /** How an import went. */
    sealed interface ImportResult {
        data class Imported(
            val name: String,
        ) : ImportResult

        /** Bigger than [MAX_BYTES] or the pixels allowed on a side. */
        data object TooLarge : ImportResult

        /** Not an image this phone can decode, or it couldn't be kept, above all on full storage. */
        data object Unreadable : ImportResult
    }

    /** The last [render], kept so home shows the picture at once when it comes back. */
    @Volatile
    private var last: Rendered? = null

    private class Rendered(
        val key: String,
        val bitmap: Bitmap,
    )

    /**
     * Imports the picture in [input] unless it has more than [maxSide] pixels on a side; blocking, call it off the main
     * thread. The caller closes [input].
     */
    fun import(
        input: InputStream,
        maxSide: Int = MAX_SIDE,
    ): ImportResult {
        val bytes = input.readAtMost(MAX_BYTES) ?: return ImportResult.TooLarge
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return ImportResult.Unreadable
        if (width > maxSide || height > maxSide) return ImportResult.TooLarge
        val decoded = decodeAtMost(MAX_PX, width, height) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, it) }
        decoded ?: return ImportResult.Unreadable
        val fitting = scaledToFit(decoded, MAX_PX)
        if (fitting !== decoded) decoded.recycle()
        // Turned after scaling down: the extra bitmap stays small (#237).
        val scaled = upright(fitting, bytes)
        if (scaled !== fitting) fitting.recycle()
        val jpeg = ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        scaled.recycle()
        val data = jpeg.toByteArray()
        val name = sha256(data)
        return if (file(name).writeOnceOrSkip(data)) ImportResult.Imported(name) else ImportResult.Unreadable
    }

    /**
     * The stored JPEG of [name], for a cartridge exported on its own (#335), or null if it is gone or [name] isn't one
     * of ours.
     */
    fun bytes(name: String): ByteArray? = if (isValidName(name)) file(name).takeIf { it.isFile }?.readBytes() else null

    /** Whether the picture [name] is here: a settings file from a backup may name one this phone doesn't have. */
    fun has(name: String): Boolean = isValidName(name) && file(name).isFile

    /**
     * [picture] for a screen of [width] × [height] pixels, or null without a picture or if it is gone: cropped to the
     * screen's shape, and made retro if chosen, then with [BackgroundPicture.width] pixels across, each a big pixel
     * on screen (drawn without smoothing). Blocking and costly: call it off the main thread.
     */
    fun render(
        picture: BackgroundPicture,
        width: Int,
        height: Int,
    ): Bitmap? {
        val name = picture.image ?: return null
        if (!isValidName(name) || width <= 0 || height <= 0) return null
        val key = key(picture, width, height)
        last?.takeIf { it.key == key }?.let { return it.bitmap }
        val path = file(name).path
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val longest = max(width, height)
        val stored = decodeAtMost(longest, bounds.outWidth, bounds.outHeight) { BitmapFactory.decodeFile(path, it) }
        stored ?: return null
        val fullWidth = minOf(width, stored.width)
        val cropped = cropped(stored, fullWidth, max(1, (fullWidth.toFloat() * height / width).roundToInt()))
        stored.recycle()
        val result =
            if (picture.retro) {
                val outWidth = picture.width
                val outHeight = max(1, (outWidth.toFloat() * height / width).roundToInt())
                val small = shrunk(cropped, outWidth, outHeight)
                val pixels =
                    IntArray(outWidth * outHeight).also {
                        small.getPixels(it, 0, outWidth, 0, 0, outWidth, outHeight)
                    }
                small.recycle()
                val retro =
                    PictureRenderer.render(
                        PixelImage(outWidth, outHeight, pixels),
                        picture.retroPalette.palette,
                        picture.retroDithering,
                    )
                Bitmap.createBitmap(retro.pixels, outWidth, outHeight, Bitmap.Config.ARGB_8888)
            } else {
                cropped
            }
        last = Rendered(key, result)
        return result
    }

    /** The last [render] for exactly these values, or null: to show it without waiting when home comes back. */
    fun rendered(
        picture: BackgroundPicture,
        width: Int,
        height: Int,
    ): Bitmap? = last?.takeIf { it.key == key(picture, width, height) }?.bitmap

    /**
     * Deletes every stored picture but home's [name] (none for null) and those cartridges keep ([kept]), e.g. after
     * another one was chosen.
     */
    fun retain(
        name: String?,
        kept: Set<String> = emptySet(),
    ) {
        val keep = (kept + listOfNotNull(name)).mapTo(HashSet()) { "$it.jpg" }
        directory
            .listFiles()
            .orEmpty()
            .filter { it.name !in keep }
            .forEach { it.delete() }
        if (name == null) last = null
    }

    internal fun file(name: String): File {
        require(isValidName(name)) { "not a picture name: $name" }
        return File(directory, "$name.jpg")
    }

    private fun key(
        picture: BackgroundPicture,
        width: Int,
        height: Int,
    ): String =
        listOf(
            picture.image,
            picture.retro,
            picture.width,
            picture.retroPalette,
            picture.retroDithering,
            width,
            height,
        ).joinToString("|")

    companion object {
        /** The stored picture's longer side: sharp on today's phone screens, small on the disk. */
        const val MAX_PX: Int = 2400

        const val MAX_BYTES: Int = 40 * 1024 * 1024

        /** The most pixels on a side of a picture the user picks, e.g. a photo. */
        const val MAX_SIDE: Int = 16_384

        private const val JPEG_QUALITY = 90

        private val NAME = Regex("[0-9a-f]{64}")

        /** True for names [import] gives: a settings file can't point anywhere else. */
        fun isValidName(name: String): Boolean = NAME.matches(name)

        /** Decodes with the biggest power-of-two sample that still leaves at least [target] on the longer side. */
        private fun decodeAtMost(
            target: Int,
            width: Int,
            height: Int,
            decode: (BitmapFactory.Options) -> Bitmap?,
        ): Bitmap? {
            var sample = 1
            while (max(width, height) / (sample * 2) >= target) sample *= 2
            val options =
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
            return decode(options)
        }

        /** [source] with its longer side at most [size], or [source] itself if it already fits. */
        private fun scaledToFit(
            source: Bitmap,
            size: Int,
        ): Bitmap {
            val longest = max(source.width, source.height)
            if (longest <= size) return source
            val scale = size.toFloat() / longest
            val w = max(1, (source.width * scale).roundToInt())
            val h = max(1, (source.height * scale).roundToInt())
            return source.scale(w, h)
        }

        /** The middle of [source] in the shape of [width] × [height], scaled to that size. */
        internal fun cropped(
            source: Bitmap,
            width: Int,
            height: Int,
        ): Bitmap {
            val sourceRatio = source.width.toFloat() / source.height
            val targetRatio = width.toFloat() / height
            val crop =
                if (sourceRatio > targetRatio) {
                    val w = (source.height * targetRatio).roundToInt().coerceIn(1, source.width)
                    val left = (source.width - w) / 2
                    Rect(left, 0, left + w, source.height)
                } else {
                    val h = (source.width / targetRatio).roundToInt().coerceIn(1, source.height)
                    val top = (source.height - h) / 2
                    Rect(0, top, source.width, top + h)
                }
            val out = createBitmap(width, height)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            Canvas(out).drawBitmap(source, crop, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
            return out
        }

        /**
         * [source] scaled down to [width] × [height] in halving steps, each averaging four pixels, so a big picture
         * becomes few big pixels without flickering stray ones. Recycles [source].
         */
        private fun shrunk(
            source: Bitmap,
            width: Int,
            height: Int,
        ): Bitmap {
            var current = source
            while (current.width / 2 >= width && current.height / 2 >= height) {
                val half = current.scale(current.width / 2, current.height / 2)
                current.recycle()
                current = half
            }
            if (current.width == width && current.height == height) return current
            val out = current.scale(width, height)
            current.recycle()
            return out
        }

        private fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        /** All of the stream, or null if it is longer than [limit] bytes. */
        private fun InputStream.readAtMost(limit: Int): ByteArray? {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = read(buffer)
                if (read < 0) return out.toByteArray()
                if (out.size() + read > limit) return null
                out.write(buffer, 0, read)
            }
        }
    }
}

// Android's own ExifInterface: the fixes AndroidX's copy carries are for versions before Android 10, PixelBuddy's
// minimum, and it would add to the APK.
@file:SuppressLint("ExifInterface")

package io.github.nobuddyorg.pixelbuddy.core.data.background

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.IOException

/**
 * [bitmap] turned the way the photo in [bytes] says it is meant to be seen (#237). Many cameras store a portrait
 * photo as landscape pixels plus an EXIF orientation tag, which `BitmapFactory` ignores; the stored copy has no tag,
 * so it is applied here, once. Returns [bitmap] itself if there is nothing to turn, else a new bitmap: the caller
 * recycles [bitmap] then.
 */
internal fun upright(
    bitmap: Bitmap,
    bytes: ByteArray,
): Bitmap {
    val matrix = orientationOf(bytes) ?: return bitmap
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

/** How to turn the photo in [bytes] upright, or null if it already is or says nothing. */
internal fun orientationOf(bytes: ByteArray): Matrix? {
    val orientation =
        try {
            ExifInterface(ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (_: IOException) {
            return null
        }
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
            matrix.setScale(-1f, 1f)
        }

        ExifInterface.ORIENTATION_ROTATE_180 -> {
            matrix.setRotate(180f)
        }

        ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
            matrix.setScale(1f, -1f)
        }

        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postScale(-1f, 1f)
        }

        ExifInterface.ORIENTATION_ROTATE_90 -> {
            matrix.setRotate(90f)
        }

        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(-90f)
            matrix.postScale(-1f, 1f)
        }

        ExifInterface.ORIENTATION_ROTATE_270 -> {
            matrix.setRotate(-90f)
        }

        else -> {
            return null
        }
    }
    return matrix
}

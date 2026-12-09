package io.github.nobuddyorg.pixelbuddy.core.data.background

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.abs

/** [width] × [height] pixels, left half red, right half blue: shows which way a picture was turned. */
internal fun halfRedHalfBlue(
    width: Int,
    height: Int,
): Bitmap =
    createBitmap(width, height).apply {
        eraseColor(Color.RED)
        Canvas(this).drawRect(width / 2f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.BLUE })
    }

/**
 * A JPEG of [bitmap] that says, in an EXIF orientation tag, it is to be shown turned by [orientation]: how many
 * phone cameras save a portrait photo (#237). The tag is written by hand, a minimal APP1 segment after the start.
 */
internal fun jpegWithOrientation(
    bitmap: Bitmap,
    orientation: Int,
): ByteArray {
    val jpeg = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }.toByteArray()
    val tiff =
        ByteBuffer
            .allocate(26)
            // Big-endian TIFF header, the first directory right after it.
            .put('M'.code.toByte())
            .put('M'.code.toByte())
            .putShort(42)
            .putInt(8)
            // One entry: the orientation, a SHORT, its value in the first two of four bytes; no next directory.
            .putShort(1)
            .putShort(0x0112)
            .putShort(3)
            .putInt(1)
            .putShort(orientation.toShort())
            .putShort(0)
            .putInt(0)
            .array()
    val exif = "Exif\u0000\u0000".toByteArray(Charsets.ISO_8859_1) + tiff
    val app1 =
        byteArrayOf(0xFF.toByte(), 0xE1.toByte()) + ByteBuffer.allocate(2).putShort((exif.size + 2).toShort()).array()
    return jpeg.copyOfRange(0, 2) + app1 + exif + jpeg.copyOfRange(2, jpeg.size)
}

/** Whether [pixel] is about [color]: a JPEG doesn't keep colours exactly. */
internal fun isAbout(
    color: Int,
    pixel: Int,
): Boolean =
    Color.alpha(pixel) == 255 &&
        listOf(Color::red, Color::green, Color::blue).all { channel -> abs(channel(color) - channel(pixel)) < 60 }

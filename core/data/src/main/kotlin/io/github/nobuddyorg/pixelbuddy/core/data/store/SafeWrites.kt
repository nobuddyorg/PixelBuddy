package io.github.nobuddyorg.pixelbuddy.core.data.store

import androidx.datastore.core.DataStore
import java.io.File
import java.io.IOException

/**
 * [DataStore.updateData], but a write that fails, above all on full storage, is dropped instead of ending the
 * launcher's process (#227): null then, and the stored data stays as it was. Reads are left alone: a read that gave
 * defaults would look like a reset to everything that reacts to the data.
 */
suspend fun <T> DataStore<T>.updateOrSkip(transform: suspend (T) -> T): T? =
    try {
        updateData(transform)
    } catch (_: IOException) {
        null
    }

/**
 * Writes [bytes] to this file unless it is there already, through a temporary file next to it, so a write cut off
 * halfway never passes for the whole. False if that failed, above all on full storage (#227); nothing is left then.
 */
internal fun File.writeOnceOrSkip(bytes: ByteArray): Boolean {
    if (isFile) return true
    val temp = File(parentFile, "$name.tmp")
    val written =
        try {
            parentFile?.mkdirs()
            temp.writeBytes(bytes)
            // Another write of the same file may have come first.
            temp.renameTo(this) || isFile
        } catch (_: IOException) {
            false
        }
    if (!written) temp.delete()
    return written
}

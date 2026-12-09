package io.github.nobuddyorg.pixelbuddy.core.data.store

import androidx.datastore.core.DataStore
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

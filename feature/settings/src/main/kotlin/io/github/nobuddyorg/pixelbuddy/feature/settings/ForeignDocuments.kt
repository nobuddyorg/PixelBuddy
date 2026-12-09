package io.github.nobuddyorg.pixelbuddy.feature.settings

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * The document at [uri], picked by the user and served by another app, opened for reading; null if it can't be
 * opened. Its documents provider runs in its own process and may pass back any exception a Parcel carries
 * (#242): all of them mean "can't be opened" here. Only the opening is caught this wide, so a bug in reading it still
 * shows.
 */
internal fun ContentResolver.openForeignInput(uri: Uri): InputStream? = opened { openInputStream(uri) }

/** The document at [uri] opened for writing in [mode], like [openForeignInput]. */
internal fun ContentResolver.openForeignOutput(
    uri: Uri,
    mode: String,
): OutputStream? = opened { openOutputStream(uri, mode) }

private inline fun <T> opened(open: () -> T?): T? =
    try {
        open()
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    } catch (_: UnsupportedOperationException) {
        null
    } catch (_: NullPointerException) {
        null
    }

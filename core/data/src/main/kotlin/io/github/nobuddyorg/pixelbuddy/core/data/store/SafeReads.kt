package io.github.nobuddyorg.pixelbuddy.core.data.store

import android.database.SQLException

/**
 * What [read] gets from one of Android's content providers, or an empty list if the provider fails it: an exception on
 * its side is thrown again here, and nothing above would catch it before it ends the launcher's process. Full storage
 * (#227) gets here too, as reading the calendar's events makes the provider write the ones of a new time range first.
 * [read] is the query and its cursor, whose later rows also come from the provider. Not inline: [read] can't suspend,
 * so no cancellation, which is an [IllegalStateException] as well, is lost here.
 */
internal fun <T> readOrEmpty(read: () -> List<T>): List<T> =
    try {
        read()
    } catch (_: SecurityException) {
        // Access was taken away meanwhile.
        emptyList()
    } catch (_: SQLException) {
        emptyList()
    } catch (_: IllegalArgumentException) {
        emptyList()
    } catch (_: IllegalStateException) {
        emptyList()
    } catch (_: UnsupportedOperationException) {
        emptyList()
    }

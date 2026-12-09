package io.github.nobuddyorg.pixelbuddy.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReport
import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * The crash reports page (#255): the reports in [store] and the one open, read on [io]. The settings route creates it
 * with [saver], so the open report stays open across a recreation, and hands it the page's actions.
 */
internal class CrashReports(
    private val store: CrashReportStore,
    private val io: CoroutineDispatcher,
    openId: String? = null,
) {
    /** The reports on this phone, newest first; empty until [reload]. */
    var reports by mutableStateOf(emptyList<CrashReport>())
        private set

    /** The id of the report to show, also while it is being read. */
    var openId by mutableStateOf(openId)
        private set

    /** The report shown, once read; null while none is open or it is gone. */
    var open by mutableStateOf<OpenCrashReport?>(null)
        private set

    /** Reads the list again, and the open report if there is one (at the start, and after a recreation). */
    suspend fun reload() {
        reports = withContext(io) { store.list() }
        openId?.let { open(it) }
    }

    /** Opens the report [id]; one that is gone closes instead. */
    suspend fun open(id: String) {
        openId = id
        val text = withContext(io) { store.read(id) }
        if (openId != id) return
        open = text?.let { OpenCrashReport(id, it) }
        if (text == null) openId = null
    }

    fun close() {
        openId = null
        open = null
    }

    suspend fun delete(id: String) {
        withContext(io) { store.delete(id) }
        close()
        reload()
    }

    suspend fun deleteAll() {
        withContext(io) { store.deleteAll() }
        close()
        reload()
    }

    companion object {
        /** Keeps the open report's id; the reports are read again. */
        fun saver(
            store: CrashReportStore,
            io: CoroutineDispatcher,
        ): Saver<CrashReports, String> = Saver(save = { it.openId }, restore = { CrashReports(store, io, it) })
    }
}

package io.github.nobuddyorg.pixelbuddy.feature.settings

import io.github.nobuddyorg.pixelbuddy.core.data.crash.CrashReportStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The crash reports page's state (#255), without Compose. */
class CrashReportsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val store by lazy { CrashReportStore(folder.root) }

    private fun report(
        seconds: Long,
        summary: String,
    ) = store.save(Instant.ofEpochSecond(seconds), "header\n\n$summary\n\tat somewhere")

    @Test
    fun `the reports load newest first, and one opens and closes`() =
        runTest {
            val older = report(1, "java.lang.IllegalStateException: one")
            val newer = report(2, "java.lang.NullPointerException: two")
            val reports = CrashReports(store, Dispatchers.Unconfined)

            reports.reload()
            assertEquals(listOf(newer, older), reports.reports.map { it.id })

            reports.open(older)
            assertEquals(older, reports.open?.id)
            assertEquals(true, reports.open?.text?.contains("one"))

            reports.close()
            assertNull(reports.open)
            assertNull(reports.openId)
        }

    @Test
    fun `a report that is gone doesn't open`() =
        runTest {
            val id = report(1, "boom")
            val reports = CrashReports(store, Dispatchers.Unconfined)
            store.delete(id)

            reports.open(id)

            assertNull(reports.open)
            assertNull(reports.openId)
        }

    @Test
    fun `deleting one closes it and lists the others, deleting all leaves none`() =
        runTest {
            val first = report(1, "one")
            val second = report(2, "two")
            val reports = CrashReports(store, Dispatchers.Unconfined)
            reports.reload()
            reports.open(first)

            reports.delete(first)
            assertNull(reports.open)
            assertEquals(listOf(second), reports.reports.map { it.id })

            reports.deleteAll()
            assertEquals(emptyList(), reports.reports)
        }

    @Test
    fun `after a recreation the open report is read again`() =
        runTest {
            val id = report(1, "one")
            val before = CrashReports(store, Dispatchers.Unconfined)
            before.open(id)

            val after = CrashReports(store, Dispatchers.Unconfined, openId = before.openId)
            after.reload()

            assertEquals(id, after.open?.id)
            assertEquals(listOf(id), after.reports.map { it.id })
        }
}

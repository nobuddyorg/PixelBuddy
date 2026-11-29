package io.github.nobuddyorg.pixelbuddy.core.data.apps

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The launch counts' own small file: kept on the phone, read back, cleaned up. */
@RunWith(AndroidJUnit4::class)
class MostUsedAppsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file: File by lazy { File(folder.root, MostUsedApps.FILE_NAME) }

    private val maps = AppKey("pkg.maps", "pkg.maps.Main", 0)
    private val teams = AppKey("pkg.teams", "pkg.teams.Main", 10)
    private val now = Instant.parse("2026-11-30T09:00:00Z")

    /** A store that lives until [job] is cancelled, like one per app process. */
    private fun TestScope.open(job: Job): MostUsedApps =
        MostUsedApps.create(
            file,
            StandardTestDispatcher(testScheduler) + job,
        )

    @Test
    fun `launches are kept in their file and read back, work apps apart`() =
        runTest {
            val job = Job()
            val store = open(job)
            assertEquals(LaunchCounts(), store.counts.first())

            store.record(maps, now)
            store.record(teams, now)
            store.record(teams, now)
            job.cancel()

            val again = Job()
            val counts = open(again).counts.first()
            assertEquals(listOf(teams, maps), counts.ranked(now))
            assertTrue(""""lastMillis":${now.toEpochMilli()}""" in file.readText(), file.readText())
            again.cancel()
        }

    @Test
    fun `an unreadable file starts over empty`() =
        runTest {
            file.writeText("{ not json")
            val job = Job()

            assertEquals(LaunchCounts(), open(job).counts.first())
            job.cancel()
        }

    @Test
    fun `uninstalled apps are forgotten`() =
        runTest {
            val job = Job()
            val store = open(job)
            store.record(maps, now)
            store.record(teams, now)
            assertEquals(setOf(maps, teams), store.storedApps())

            store.forget(emptySet())
            store.forget(setOf(teams))

            assertEquals(setOf(maps), store.storedApps())
            job.cancel()
        }

    @Test
    fun `turned off, every count is deleted at once, and again whenever it is turned off`() =
        runTest {
            val job = Job()
            val store = open(job)
            store.record(maps, now)

            store.clearWhileOff(flowOf(true))
            assertEquals(setOf(maps), store.storedApps())
            store.clearWhileOff(flowOf(true, false))
            assertEquals(LaunchCounts(), store.counts.first())
            assertFalse("pkg.maps" in file.readText())

            store.record(teams, now)
            store.clearWhileOff(flowOf(false, false))
            assertEquals(emptySet(), store.storedApps())
            job.cancel()
        }

    @Test
    fun `clearing nothing writes nothing`() =
        runTest {
            val job = Job()
            open(job).clear()

            assertFalse(file.exists())
            job.cancel()
        }
}

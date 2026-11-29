package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.MostUsedApps
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The most used apps' counts in the app: outside the backed-up files, and deleted as soon as they are turned off. */
@RunWith(AndroidJUnit4::class)
class MostUsedWiringTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    private val maps = AppKey("pkg.maps", "pkg.maps.Main", 0)

    @Test
    fun `the counts live in the no-backup files and go at once when the most used apps are turned off`() {
        val container = app.appContainer
        runBlocking { container.mostUsed.record(maps, Instant.now()) }
        assertEquals(setOf(maps), runBlocking { container.mostUsed.storedApps() })
        assertTrue(File(app.noBackupFilesDir, MostUsedApps.FILE_NAME).isFile)

        runBlocking { container.settings.update { it.copy(gestures = it.gestures.copy(searchMostUsed = false)) } }

        runBlocking { withTimeout(5_000) { container.mostUsed.counts.first { it.apps.isEmpty() } } }
    }
}

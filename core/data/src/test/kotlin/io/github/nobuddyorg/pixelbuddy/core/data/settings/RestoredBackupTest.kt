package io.github.nobuddyorg.pixelbuddy.core.data.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings Android restored from a backup or another phone (#224). */
@RunWith(AndroidJUnit4::class)
class RestoredBackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val maps = AppKey("org.maps", "org.maps.Main", 0)
    private val work = AppKey("org.mail", "org.mail.Main", 10)

    private val oldPhone =
        Settings(
            favorites = listOf(maps, work),
            setup = SetupStep.Done,
            widget = WidgetSettings(id = 7, below = true),
            appearance = Appearance(background = BackgroundPicture(image = "a".repeat(64))),
            focus = FocusSettings(apps = setOf(maps), session = FocusSession(1_000, 2_000)),
        )

    private val marker by lazy { File(folder.root, RestoredBackup.FILE_NAME) }

    private suspend fun TestScope.open(
        settings: Settings,
        job: Job,
    ): SettingsRepository {
        val file = File(folder.root, SettingsRepository.FILE_PATH)
        file.parentFile!!.mkdirs()
        file.outputStream().use { SettingsSerializer().writeTo(settings, it) }
        return SettingsRepository.create(file, StandardTestDispatcher(testScheduler) + job)
    }

    @Test
    fun `after a restore the apps wait for their install, and the old phone's widget and pictures stay behind`() =
        runTest {
            val job = Job()
            val settings = open(oldPhone, job)
            val restored = RestoredBackup(marker)
            restored.mark()

            assertTrue(restored.adopt(settings))

            val adopted = settings.settings.first()
            assertEquals(oldPhone.appKeys, adopted.waitingApps)
            // The first app list load forgets only stored apps that don't wait: none.
            assertEquals(emptySet(), settings.storedApps())
            assertNull(adopted.widget.id)
            assertTrue(adopted.widget.below)
            assertNull(adopted.appearance.background.image)
            assertEquals(oldPhone.favorites, adopted.favorites)
            assertEquals(oldPhone.focus, adopted.focus)
            assertFalse(restored.isMarked)
            // Once only.
            assertFalse(restored.adopt(settings))
            job.cancel()
        }

    @Test
    fun `an install that was only updated keeps its setup, widget, background and focus`() =
        runTest {
            val job = Job()
            val settings = open(oldPhone, job)

            assertFalse(RestoredBackup(marker).adopt(settings))

            assertEquals(oldPhone, settings.settings.first())
            job.cancel()
        }
}

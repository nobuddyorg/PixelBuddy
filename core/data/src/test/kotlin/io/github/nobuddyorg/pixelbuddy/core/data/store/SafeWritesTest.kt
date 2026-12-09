package io.github.nobuddyorg.pixelbuddy.core.data.store

import androidx.datastore.core.DataStore
import io.github.nobuddyorg.pixelbuddy.core.data.apps.AppKey
import io.github.nobuddyorg.pixelbuddy.core.data.apps.LaunchCounts
import io.github.nobuddyorg.pixelbuddy.core.data.apps.MostUsedApps
import io.github.nobuddyorg.pixelbuddy.core.data.settings.Settings
import io.github.nobuddyorg.pixelbuddy.core.data.settings.SettingsRepository
import io.github.nobuddyorg.pixelbuddy.core.data.world.FindKind
import io.github.nobuddyorg.pixelbuddy.core.data.world.Finds
import io.github.nobuddyorg.pixelbuddy.core.data.world.PetFinds
import io.github.nobuddyorg.pixelbuddy.core.data.world.SkyDays
import io.github.nobuddyorg.pixelbuddy.core.data.world.SkyWeek
import io.github.nobuddyorg.pixelbuddy.core.data.world.WorldState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Full storage (#227): a write that fails is dropped, the launcher's process goes on. */
class SafeWritesTest {
    /** Reads [initial]; every write fails like on a full data partition, until [full] is false. */
    private class FullStore<T>(
        initial: T,
    ) : DataStore<T> {
        var full = true
        override val data = MutableStateFlow(initial)

        override suspend fun updateData(transform: suspend (t: T) -> T): T {
            if (full) throw IOException("No space left on device")
            return transform(data.value).also { data.value = it }
        }
    }

    private val maps = AppKey("org.maps", "org.maps.Main", 0)

    @Test
    fun `a settings change that can't be stored returns the settings as they are and says so until one can`() =
        runTest {
            val usual = Settings(favorites = listOf(maps))
            val store = FullStore(usual)
            val settings = SettingsRepository(store)

            assertEquals(usual, settings.update { it.copy(favorites = emptyList()) })
            assertTrue(settings.writeFailed.value)
            assertEquals(usual, settings.settings.first())

            store.full = false
            assertEquals(emptyList(), settings.update { it.copy(favorites = emptyList()) }.favorites)
            assertFalse(settings.writeFailed.value)
        }

    @Test
    fun `counts, the week in skies and the pet's finds lose a write, nothing more`() =
        runTest {
            val counts = FullStore(LaunchCounts())
            MostUsedApps(counts).record(maps, Instant.EPOCH)
            assertEquals(LaunchCounts(), counts.data.value)

            val days = FullStore(SkyDays())
            SkyWeek(days).record(WorldState(), Instant.EPOCH, ZoneOffset.UTC)
            assertEquals(SkyDays(), days.data.value)

            val waiting = Finds(waiting = FindKind.Leaf.name)
            val finds = FullStore(waiting)
            PetFinds(finds).pickUp()
            assertEquals(waiting, finds.data.value)
        }
}

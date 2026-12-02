package io.github.nobuddyorg.pixelbuddy.core.data.apps

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class LaunchHistoryTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val maps = AppKey("com.example.maps", "com.example.maps.Main", 0)

    @Test
    fun `the last started app is kept on the phone`() {
        assertNull(StoredLaunchHistory(context).last.value)

        StoredLaunchHistory(context).record(maps)
        StoredLaunchHistory(context).record(maps)

        assertEquals(maps, StoredLaunchHistory(context).last.value)
    }

    @Test
    fun `cleared, it is gone from the phone too (#160)`() {
        StoredLaunchHistory(context).record(maps)

        StoredLaunchHistory(context).clear()

        assertNull(StoredLaunchHistory(context).last.value)
    }

    @Test
    fun `in memory it lasts as long as the app`() {
        val history = InMemoryLaunchHistory()
        history.record(maps)
        assertEquals(maps, history.last.value)
    }
}

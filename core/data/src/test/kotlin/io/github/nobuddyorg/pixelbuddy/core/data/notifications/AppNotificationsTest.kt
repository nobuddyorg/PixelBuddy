package io.github.nobuddyorg.pixelbuddy.core.data.notifications

import android.content.Intent
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Robolectric for the UserHandle of each notification.
@RunWith(AndroidJUnit4::class)
class AppNotificationsTest {
    private fun notification(
        title: String,
        silent: Boolean = false,
    ) = AppNotification(
        key = title,
        packageName = "org.example.chat",
        user = Process.myUserHandle(),
        title = title,
        text = "",
        postedAt = 0,
        clearable = true,
        silent = silent,
    )

    /** Only what [access] reads; [granted] null keeps the interface's own grant check. Counts the reconnects. */
    private class FakeNotifications(
        connected: Boolean,
        private val granted: Boolean? = null,
    ) : AppNotifications {
        override val connected = MutableStateFlow(connected)
        override val active = MutableStateFlow(emptyList<AppNotification>())
        var reconnects = 0
        var forced = 0

        override fun open(key: String) = false

        override fun dismiss(key: String) = Unit

        override fun settingsIntent() = Intent()

        override fun isGranted() = granted ?: super.isGranted()

        override fun reconnect() {
            reconnects++
        }

        override fun forceReconnect() {
            forced++
        }
    }

    @Test
    fun `silent notifications keep their dot unless ignored`() {
        val notifications = listOf(notification("Ada"), notification("Update", silent = true))

        assertEquals(notifications, notifications.forDots(NotificationSettings(dots = true)))
        assertEquals(
            listOf("Ada"),
            notifications.forDots(NotificationSettings(dots = true, ignoreSilent = true)).map { it.title },
        )
    }

    @Test
    fun `access is connected, granted but disconnected, or not granted`() {
        assertEquals(NotificationAccess.Connected, FakeNotifications(connected = true, granted = true).access())
        assertEquals(NotificationAccess.Disconnected, FakeNotifications(connected = false, granted = true).access())
        assertEquals(NotificationAccess.NotGranted, FakeNotifications(connected = false, granted = false).access())
    }

    @Test
    fun `the default grant check follows the connection`() {
        val notifications = FakeNotifications(connected = false)
        assertFalse(notifications.isGranted())

        notifications.connected.value = true

        assertTrue(notifications.isGranted())
        assertEquals(NotificationAccess.Connected, notifications.access())
    }

    @Test
    fun `by default there is nothing to connect again`() {
        val notifications =
            object : AppNotifications {
                override val connected = MutableStateFlow(true)
                override val active = MutableStateFlow(emptyList<AppNotification>())

                override fun open(key: String) = false

                override fun dismiss(key: String) = Unit

                override fun settingsIntent() = Intent()
            }

        notifications.reconnect()
        notifications.forceReconnect()

        assertEquals(NotificationAccess.Connected, notifications.access())
    }

    @Test
    fun `connecting again asks at once and forces only if that didn't work after the grace`() =
        runTest {
            val notifications = FakeNotifications(connected = false, granted = true)

            val forcing = async { notifications.connectAgain(mayForce = true) }
            yield()
            assertEquals(1, notifications.reconnects)
            // Virtual time: just before the grace is over, it hasn't forced yet.
            delay(ReconnectGrace.toMillis() - 1)
            assertEquals(0, notifications.forced)

            assertTrue(forcing.await())
            assertEquals(1, notifications.forced)
        }

    @Test
    fun `connected within the grace, or not allowed to, it doesn't force`() =
        runTest {
            val connecting = FakeNotifications(connected = false, granted = true)
            val waiting = async { connecting.connectAgain(mayForce = true) }
            yield()
            connecting.connected.value = true
            assertFalse(waiting.await())
            assertEquals(0, connecting.forced)

            val forcedAlready = FakeNotifications(connected = false, granted = true)
            assertFalse(forcedAlready.connectAgain(mayForce = false))
            assertEquals(1, forcedAlready.reconnects)
            assertEquals(0, forcedAlready.forced)

            // Taken away meanwhile: nothing to force.
            assertFalse(FakeNotifications(connected = false, granted = false).connectAgain(mayForce = true))
        }
}

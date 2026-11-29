package io.github.nobuddyorg.pixelbuddy.core.data.notifications

import android.content.Intent
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import kotlinx.coroutines.flow.MutableStateFlow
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

    /** Only what [access] reads; [granted] null keeps the interface's own grant check. */
    private class FakeNotifications(
        connected: Boolean,
        private val granted: Boolean? = null,
    ) : AppNotifications {
        override val connected = MutableStateFlow(connected)
        override val active = MutableStateFlow(emptyList<AppNotification>())

        override fun open(key: String) = false

        override fun dismiss(key: String) = Unit

        override fun settingsIntent() = Intent()

        override fun isGranted() = granted ?: super.isGranted()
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
        // Nothing to reconnect by default.
        notifications.reconnect()
        assertEquals(NotificationAccess.Connected, notifications.access())
    }
}

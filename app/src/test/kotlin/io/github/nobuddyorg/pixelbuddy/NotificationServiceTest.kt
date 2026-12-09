package io.github.nobuddyorg.pixelbuddy

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.session.MediaSession
import android.os.BadParcelableException
import android.os.Bundle
import android.os.Looper
import android.os.Parcel
import android.os.Parcelable
import android.provider.Settings
import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.NotificationListenerService.RankingMap
import androidx.core.os.BundleCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.nobuddyorg.pixelbuddy.core.data.settings.NotificationSettings
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowApplicationPackageManager
import org.robolectric.shadows.ShadowNotificationListenerService
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class NotificationServiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val controller = Robolectric.buildService(NotificationService::class.java)

    @Before
    fun dotsOn() {
        useNotifications(NotificationSettings(dots = true))
    }

    @After
    fun tearDown() {
        controller.destroy()
        ShadowNotificationListenerService.reset()
    }

    private fun useNotifications(notifications: NotificationSettings) {
        runBlocking { app.appContainer.settings.update { it.copy(notifications = notifications) } }
    }

    private fun notification(
        title: String,
        text: String = "",
        configure: Notification.Builder.() -> Unit = {},
    ): Notification =
        Notification
            .Builder(app, "chat")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .apply(configure)
            .build()

    private fun connect(): NotificationService =
        controller.create().get().also {
            it.onListenerConnected()
            shadowOf(Looper.getMainLooper()).idle()
        }

    /** Runs main-thread work until [done], while the settings are read on other threads. */
    private fun idleUntil(done: () -> Boolean) {
        val until = System.currentTimeMillis() + 5_000
        while (!done() && System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    @Test
    fun `the manifest declares a protected notification listener`() {
        val info = app.packageManager.getServiceInfo(ComponentName(app, NotificationService::class.java), 0)

        assertEquals("android.permission.BIND_NOTIFICATION_LISTENER_SERVICE", info.permission)
    }

    @Test
    fun `connected, it lists notifications with a badge, newest first`() {
        val service = controller.create().get()
        val shadow = shadowOf(service)
        shadow.addActiveNotification("org.example.chat", 1, notification("Ada", "Hi!") { setWhen(1) })
        shadow.addActiveNotification("org.example.music", 2, notification("Playing") { setOngoing(true) })
        shadow.addActiveNotification(
            "org.example.chat",
            3,
            notification("Group") { setGroupSummary(true).setGroup("g") },
        )

        service.onListenerConnected()
        // The dots are read from the settings first.
        idleUntil { NotificationService.active.value.isNotEmpty() }

        assertTrue(NotificationService.connected.value)
        val active = NotificationService.active.value
        assertEquals(listOf("Ada"), active.map { it.title })
        assertEquals("Hi!", active.single().text)
        assertEquals("org.example.chat", active.single().packageName)
        assertTrue(active.single().clearable)
    }

    @Test
    fun `with only the media controls on, no notification is read for dots (#161)`() {
        useNotifications(NotificationSettings(media = true))
        val service = controller.create().get()
        val shadow = shadowOf(service)
        shadow.addActiveNotification("org.example.chat", 1, notification("Ada", "Hi!"))
        service.onListenerConnected()
        // Time for the settings to be read: still nothing.
        idleUntil { false }

        val key = shadow.addActiveNotification("org.example.chat", 2, notification("Ada", "Are you there?"))
        service.onNotificationPosted(service.activeNotifications.first { it.key == key }, null)

        assertTrue(NotificationService.active.value.isEmpty())
    }

    @Test
    fun `with the media controls on, it knows which media sessions have a media notification`() {
        useNotifications(NotificationSettings(media = true))
        val session = MediaSession(app, "music")
        val other = MediaSession(app, "podcast")
        try {
            val service = controller.create().get()
            val shadow = shadowOf(service)
            shadow.addActiveNotification("org.example.chat", 1, notification("Ada", "Hi!"))
            shadow.addActiveNotification(
                "org.example.music",
                2,
                notification("Chiptune") { setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken)) },
            )
            service.onListenerConnected()
            idleUntil { NotificationService.mediaSessions.value != null }
            assertEquals(setOf(session.sessionToken), NotificationService.mediaSessions.value)

            val key =
                shadow.addActiveNotification(
                    "org.example.podcast",
                    3,
                    notification("Episode 12") {
                        setStyle(Notification.MediaStyle().setMediaSession(other.sessionToken))
                    },
                )
            val posted = service.activeNotifications.first { it.key == key }
            service.onNotificationPosted(posted, null)
            assertEquals(setOf(session.sessionToken, other.sessionToken), NotificationService.mediaSessions.value)

            service.onNotificationRemoved(posted, null)
            assertEquals(setOf(session.sessionToken), NotificationService.mediaSessions.value)
            // Still no dots: the chat isn't read.
            assertTrue(NotificationService.active.value.isEmpty())

            useNotifications(NotificationSettings(media = false, dots = true))
            idleUntil { NotificationService.mediaSessions.value == null }
            assertNull(NotificationService.mediaSessions.value)
        } finally {
            session.release()
            other.release()
        }
    }

    @Test
    fun `a media session extra that can't be read is no session, and the others are still found (#229)`() {
        // Reading it throws, as the bundle reads the value only when asked.
        assertFailsWith<BadParcelableException> {
            BundleCompat.getParcelable(unreadable(), Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        }
        assertNull(mediaSessionIn(unreadable()))
        assertNull(mediaSessionIn(null))

        useNotifications(NotificationSettings(media = true))
        val session = MediaSession(app, "music")
        try {
            val service = controller.create().get()
            val shadow = shadowOf(service)
            shadow.addActiveNotification(
                "org.example.music",
                1,
                notification("Chiptune") { setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken)) },
            )
            service.onListenerConnected()
            idleUntil { NotificationService.mediaSessions.value != null }

            val key = shadow.addActiveNotification("org.example.odd", 2, notification("Odd"))
            val odd = service.activeNotifications.first { it.key == key }
            odd.notification.extras = unreadable()
            service.onNotificationPosted(odd, null)

            assertEquals(setOf(session.sessionToken), NotificationService.mediaSessions.value)
        } finally {
            session.release()
        }
    }

    @Test
    fun `updates come from each notification, without reading them all again (#161)`() {
        val service = controller.create().get()
        val shadow = shadowOf(service)
        shadow.addActiveNotification("org.example.chat", 1, notification("Ada", "Hi!") { setWhen(1) })
        service.onListenerConnected()
        idleUntil { NotificationService.active.value.isNotEmpty() }
        // Android would announce this one; left unannounced, it shows only if everything were read again.
        shadow.addActiveNotification("org.example.mail", 2, notification("Unannounced"))

        val timer = shadow.addActiveNotification("org.example.clock", 3, notification("Timer") { setOngoing(true) })
        service.onNotificationPosted(service.activeNotifications.first { it.key == timer }, null)
        assertEquals(listOf("Ada"), NotificationService.active.value.map { it.title })

        val message = shadow.addActiveNotification("org.example.chat", 4, notification("Bob", "Hey") { setWhen(2) })
        val posted = service.activeNotifications.first { it.key == message }
        service.onNotificationPosted(posted, null)
        assertEquals(listOf("Bob", "Ada"), NotificationService.active.value.map { it.title })

        service.onNotificationRemoved(posted, null)
        assertEquals(listOf("Ada"), NotificationService.active.value.map { it.title })
    }

    @Test
    fun `turning the dots off forgets the notifications at once (#161)`() {
        val service = controller.create().get()
        shadowOf(service).addActiveNotification("org.example.chat", 1, notification("Ada", "Hi!"))
        service.onListenerConnected()
        idleUntil { NotificationService.active.value.isNotEmpty() }

        useNotifications(NotificationSettings(media = true))
        idleUntil { NotificationService.active.value.isEmpty() }

        assertTrue(NotificationService.active.value.isEmpty())
        assertTrue(NotificationService.connected.value)
    }

    @Test
    fun `notifications without title and text get no dot`() {
        val service = controller.create().get()
        val shadow = shadowOf(service)
        shadow.addActiveNotification("org.example.sync", 1, notification(""))
        shadow.addActiveNotification("org.example.chat", 2, notification("", "Hi!"))

        service.onListenerConnected()
        // The dots are read from the settings first.
        idleUntil { NotificationService.active.value.isNotEmpty() }

        assertEquals(listOf("org.example.chat"), NotificationService.active.value.map { it.packageName })
    }

    /** Android's ranking, as the listener gets it: [importance] by key; badges allowed. */
    private fun ranking(vararg importance: Pair<String, Int>): RankingMap {
        val rankings =
            importance.map { (key, value) ->
                Ranking().also {
                    ReflectionHelpers.setField(it, "mKey", key)
                    ReflectionHelpers.setField(it, "mImportance", value)
                    ReflectionHelpers.setField(it, "mShowBadge", true)
                }
            }
        return ReflectionHelpers.callConstructor(
            RankingMap::class.java,
            ClassParameter.from(Array<Ranking>::class.java, rankings.toTypedArray()),
        )
    }

    @Test
    fun `notifications Android shows as silent are marked as such`() {
        val service = controller.create().get()
        val shadow = shadowOf(service)
        val chat = shadow.addActiveNotification("org.example.chat", 1, notification("Ada", "Hi!"))
        val store = shadow.addActiveNotification("org.example.store", 2, notification("3 apps updated"))
        service.onListenerConnected()
        // The dots are read from the settings first.
        idleUntil { NotificationService.active.value.isNotEmpty() }
        // Without a ranking nothing counts as silent.
        assertFalse(NotificationService.active.value.any { it.silent })

        service.onNotificationRankingUpdate(
            ranking(chat to NotificationManager.IMPORTANCE_DEFAULT, store to NotificationManager.IMPORTANCE_LOW),
        )

        val silent = NotificationService.active.value.associate { it.packageName to it.silent }
        assertEquals(mapOf("org.example.chat" to false, "org.example.store" to true), silent)
    }

    @Test
    fun `low and min importance are silent, default and high are not`() {
        assertTrue(isSilentImportance(NotificationManager.IMPORTANCE_LOW))
        assertTrue(isSilentImportance(NotificationManager.IMPORTANCE_MIN))
        assertFalse(isSilentImportance(NotificationManager.IMPORTANCE_DEFAULT))
        assertFalse(isSilentImportance(NotificationManager.IMPORTANCE_HIGH))
    }

    @Test
    fun `the grant follows Android's notification access, connected or not`() {
        val manager = shadowOf(app.getSystemService(NotificationManager::class.java))
        val listener = ComponentName(app, NotificationService::class.java)

        manager.setNotificationListenerAccessGranted(listener, true)
        assertTrue(NotificationService.isGranted())
        assertFalse(NotificationService.connected.value)

        manager.setNotificationListenerAccessGranted(listener, false)
        assertFalse(NotificationService.isGranted())
    }

    @Test
    fun `opening sends the notification's intent and removes it if it cancels itself`() {
        val service = controller.create().get()
        val intent =
            PendingIntent.getActivity(
                app,
                0,
                Intent(Intent.ACTION_VIEW).setPackage("org.example.chat"),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val key =
            shadowOf(service).addActiveNotification(
                "org.example.chat",
                1,
                notification("Ada") {
                    setContentIntent(intent)
                    setAutoCancel(true)
                },
            )
        service.onListenerConnected()
        // The dots are read from the settings first.
        idleUntil { NotificationService.active.value.isNotEmpty() }

        assertTrue(NotificationService.open(key))

        assertEquals(Intent.ACTION_VIEW, shadowOf(app).nextStartedActivity.action)
        assertTrue(service.activeNotifications.isEmpty())
    }

    @Test
    fun `a notification without an action can't be opened, but dismissed`() {
        val service = controller.create().get()
        val key = shadowOf(service).addActiveNotification("org.example.chat", 1, notification("Ada"))
        service.onListenerConnected()
        // The dots are read from the settings first.
        idleUntil { NotificationService.active.value.isNotEmpty() }

        assertFalse(NotificationService.open(key))
        NotificationService.dismiss(key)

        assertTrue(service.activeNotifications.isEmpty())
    }

    @Test
    fun `when no feature needs it any more, it lets go of the access`() {
        val service = connect()
        assertTrue(NotificationService.connected.value)

        useNotifications(NotificationSettings())
        idleUntil { !NotificationService.connected.value }

        assertFalse(NotificationService.connected.value)
        assertEquals(1, shadowOf(service).unbindRequestCount)
        assertTrue(NotificationService.active.value.isEmpty())
    }

    @Test
    fun `turning a feature on again connects again`() {
        NotificationService.reconnect()

        assertEquals(1, ShadowNotificationListenerService.getRebindRequestCount())
    }

    @Test
    fun `while connected nothing is asked to reconnect`() {
        connect()
        // Turning the dots on before may have asked already.
        val before = ShadowNotificationListenerService.getRebindRequestCount()

        NotificationService.reconnect()

        assertEquals(before, ShadowNotificationListenerService.getRebindRequestCount())
    }

    // A listener Android dropped by itself: requestRebind can't bring it back (#92).

    private val listener get() = ComponentName(app, NotificationService::class.java)

    private fun grant(granted: Boolean) =
        shadowOf(app.getSystemService(NotificationManager::class.java))
            .setNotificationListenerAccessGranted(listener, granted)

    /** What the app does with its components from now on; Robolectric enables them at start itself. */
    private fun watchComponents() =
        Shadow.extract<RecordingPackageManager>(app.packageManager).changes.apply { clear() }

    @Test
    @Config(shadows = [RecordingPackageManager::class])
    fun `granted but not connected, forcing switches the listener off and on, so Android binds it anew`() {
        grant(true)
        val changes = watchComponents()

        NotificationService.forceReconnect()

        assertEquals(
            listOf(
                Triple(listener, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP),
                Triple(listener, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP),
            ),
            changes,
        )
        // Left on.
        assertEquals(
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            app.packageManager.getComponentEnabledSetting(listener),
        )
    }

    @Test
    @Config(shadows = [RecordingPackageManager::class])
    fun `forcing switches nothing without the grant or while connected`() {
        val changes = watchComponents()
        NotificationService.forceReconnect()
        assertEquals(emptyList(), changes)

        grant(true)
        connect()
        NotificationService.forceReconnect()

        assertEquals(emptyList(), changes)
    }

    @Test
    @Config(shadows = [RecordingPackageManager::class])
    fun `asking to reconnect only asks Android, it switches nothing`() {
        grant(true)
        val changes = watchComponents()

        NotificationService.reconnect()

        assertTrue(ShadowNotificationListenerService.getRebindRequestCount() >= 1)
        assertEquals(emptyList(), changes)
    }

    @Test
    fun `the settings intent opens this app's notification access page`() {
        val intent = NotificationService.settingsIntent()

        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS, intent.action)
        assertEquals(
            ComponentName(app, NotificationService::class.java).flattenToString(),
            intent.getStringExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME),
        )
    }

    @Test
    fun `disconnecting clears everything`() {
        val service = controller.create().get()
        shadowOf(service).addActiveNotification("org.example.chat", 1, notification("Ada"))
        service.onListenerConnected()
        // The dots are read from the settings first.
        idleUntil { NotificationService.active.value.isNotEmpty() }

        service.onListenerDisconnected()

        assertFalse(NotificationService.connected.value)
        assertTrue(NotificationService.active.value.isEmpty())
    }
}

/** Records the states the app gives its own components, in order (#92). */
@Implements(className = "android.app.ApplicationPackageManager", isInAndroidSdk = false)
class RecordingPackageManager : ShadowApplicationPackageManager() {
    val changes = mutableListOf<Triple<ComponentName, Int, Int>>()

    @Implementation
    override fun setComponentEnabledSetting(
        componentName: ComponentName,
        newState: Int,
        flags: Int,
    ) {
        changes += Triple(componentName, newState, flags)
        super.setComponentEnabledSetting(componentName, newState, flags)
    }
}

/** A notification's extras as another app sent them: [Unloadable] under the media session's key. */
private fun unreadable(): Bundle {
    val parcel = Parcel.obtain()
    try {
        parcel.writeBundle(
            Bundle().apply {
                putParcelable(Notification.EXTRA_MEDIA_SESSION, Unloadable())
                putCharSequence(Notification.EXTRA_TITLE, "Odd")
            },
        )
        parcel.setDataPosition(0)
        return parcel.readBundle(WithoutUnloadable)!!
    } finally {
        parcel.recycle()
    }
}

/** Written by another app: the launcher's class loader can't find its class. */
private class Unloadable : Parcelable {
    override fun describeContents(): Int = 0

    override fun writeToParcel(
        dest: Parcel,
        flags: Int,
    ) = Unit

    companion object {
        @JvmField
        val CREATOR =
            object : Parcelable.Creator<Unloadable> {
                override fun createFromParcel(source: Parcel): Unloadable = Unloadable()

                override fun newArray(size: Int): Array<Unloadable?> = arrayOfNulls(size)
            }
    }
}

/** Loads everything the test loads, except [Unloadable]. */
private object WithoutUnloadable : ClassLoader(Unloadable::class.java.classLoader) {
    override fun loadClass(
        name: String,
        resolve: Boolean,
    ): Class<*> =
        if (name == Unloadable::class.java.name) throw ClassNotFoundException(name) else super.loadClass(name, resolve)
}

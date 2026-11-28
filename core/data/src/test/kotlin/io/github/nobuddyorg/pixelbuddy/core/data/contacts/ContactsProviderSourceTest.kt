package io.github.nobuddyorg.pixelbuddy.core.data.contacts

import android.Manifest
import android.app.Application
import android.content.Intent
import android.provider.ContactsContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class ContactsProviderSourceTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `without the permission nothing is read`() =
        runTest {
            val source = ContactsProviderSource(app, StandardTestDispatcher(testScheduler))

            assertFalse(source.hasAccess())
            assertEquals(emptyList(), source.search("ann"))
        }

    @Test
    fun `with the permission a blank query finds nothing`() =
        runTest {
            shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
            val source = ContactsProviderSource(app, StandardTestDispatcher(testScheduler))

            assertTrue(source.hasAccess())
            assertEquals(emptyList(), source.search("  "))
        }

    @Test
    fun `a contact opens by its lookup key`() {
        val intent = ContactsProviderSource(app).openIntent(Contact(7, "abc", "Anna"))

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(ContactsContract.Contacts.getLookupUri(7, "abc"), intent.data)
    }
}

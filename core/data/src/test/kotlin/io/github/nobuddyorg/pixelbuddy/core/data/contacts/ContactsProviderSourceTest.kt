package io.github.nobuddyorg.pixelbuddy.core.data.contacts

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.database.sqlite.SQLiteDiskIOException
import android.net.Uri
import android.provider.ContactsContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class ContactsProviderSourceTest {
    /** A contacts provider that finds [names], in their order; remembers the order asked for. */
    class FakeContacts : ContentProvider() {
        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor {
            failure?.let { throw it }
            lastSortOrder = sortOrder
            return MatrixCursor(projection).apply {
                names.forEachIndexed { id, name -> addRow(arrayOf<Any>(id.toLong(), "key$id", name)) }
            }
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0

        companion object {
            var names = listOf<String>()
            var failure: RuntimeException? = null
            var lastSortOrder: String? = null
        }
    }

    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Before
    fun provider() {
        Robolectric.setupContentProvider(FakeContacts::class.java, ContactsContract.AUTHORITY)
        FakeContacts.names = emptyList()
        FakeContacts.failure = null
        FakeContacts.lastSortOrder = null
    }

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
    fun `enough contacts for the search to rank are read, sorted by name`() =
        runTest {
            shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
            val source = ContactsProviderSource(app, StandardTestDispatcher(testScheduler))
            FakeContacts.names = (1..60).map { "Max $it" }

            val found = source.search("max")

            assertEquals((1..ContactSource.DEFAULT_LIMIT).map { "Max $it" }, found.map { it.name })
            assertEquals(Contact(0, "key0", "Max 1"), found.first())
            assertEquals("sort_key", FakeContacts.lastSortOrder)
            assertEquals(3, source.search("max", limit = 3).size)
        }

    @Test
    fun `a provider that fails finds nothing (#227)`() =
        runTest {
            shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
            val source = ContactsProviderSource(app, StandardTestDispatcher(testScheduler))
            FakeContacts.names = listOf("Anna")

            // Every kind of failure Android hands over from the provider's side.
            listOf(
                SecurityException("taken away"),
                SQLiteDiskIOException("disk I/O error"),
                IllegalArgumentException("unknown URI"),
                IllegalStateException("couldn't read a row"),
                UnsupportedOperationException("no such query"),
            ).forEach {
                FakeContacts.failure = it
                assertEquals(emptyList(), source.search("ann"), "$it")
            }
        }

    @Test
    fun `a contact opens by its lookup key`() {
        val intent = ContactsProviderSource(app).openIntent(Contact(7, "abc", "Anna"))

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(ContactsContract.Contacts.getLookupUri(7, "abc"), intent.data)
    }
}

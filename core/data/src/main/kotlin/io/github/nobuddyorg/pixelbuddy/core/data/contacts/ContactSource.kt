package io.github.nobuddyorg.pixelbuddy.core.data.contacts

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A contact the search found (#69): its [name] and what it takes to open it. */
data class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
)

/** Contacts for the search; opt-in, read only, nothing is stored. */
interface ContactSource {
    fun hasAccess(): Boolean

    /** Up to [limit] contacts whose name matches [query]; empty without access. */
    suspend fun search(
        query: String,
        limit: Int = DEFAULT_LIMIT,
    ): List<Contact>

    /** Opens [contact] in the contacts app. */
    fun openIntent(contact: Contact): Intent

    companion object {
        const val DEFAULT_LIMIT: Int = 5
    }
}

/** [ContactSource] on Android's contacts provider, with its own "type-to-filter" name matching. */
class ContactsProviderSource(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ContactSource {
    override fun hasAccess(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun search(
        query: String,
        limit: Int,
    ): List<Contact> =
        withContext(dispatcher) {
            if (query.isBlank() || !hasAccess()) return@withContext emptyList()
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(query.trim()))
            val found = mutableListOf<Contact>()
            try {
                context.contentResolver
                    .query(
                        uri,
                        arrayOf(
                            ContactsContract.Contacts._ID,
                            ContactsContract.Contacts.LOOKUP_KEY,
                            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                        ),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        while (found.size < limit && cursor.moveToNext()) {
                            val name = cursor.getString(2) ?: continue
                            found += Contact(cursor.getLong(0), cursor.getString(1).orEmpty(), name)
                        }
                    }
            } catch (_: SecurityException) {
                // Access was taken away meanwhile.
            }
            found
        }

    override fun openIntent(contact: Contact): Intent =
        Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey))
}

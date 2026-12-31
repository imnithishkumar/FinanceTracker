// app/src/main/java/com/nerdants/financetracker/data/device/AndroidDeviceContactsSource.kt   (NEW)
package com.nerdants.financetracker.data.device

import android.Manifest
import android.content.Context
import android.content.ContentUris
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.core.content.ContextCompat
import com.nerdants.financetracker.domain.model.DeviceContact
import com.nerdants.financetracker.domain.repository.DeviceContactsSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the phone's contacts. Every call is a no-op (empty or null) when READ_CONTACTS is not granted. */
class AndroidDeviceContactsSource(private val context: Context) : DeviceContactsSource {

    private val resolver get() = context.contentResolver

    override fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    override suspend fun search(query: String, limit: Int): List<DeviceContact> = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext emptyList()
        val uri = if (query.isBlank()) Phone.CONTENT_URI
        else Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(query.trim()))
        val projection = arrayOf(Phone.CONTACT_ID, Phone.LOOKUP_KEY, Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER)
        val found = LinkedHashMap<Long, DeviceContact>()
        runCatching {
            resolver.query(uri, projection, null, null, "${Phone.DISPLAY_NAME_PRIMARY} ASC")?.use { c ->
                while (c.moveToNext() && found.size < limit) {
                    val id = c.getLong(0)
                    if (id !in found) {
                        found[id] = DeviceContact(id, c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getString(3).orEmpty(), null)
                    }
                }
            }
        }
        found.values.toList()
    }

    override suspend fun load(contactId: Long): DeviceContact? = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext null
        runCatching {
            var name = ""
            var key = ""
            val found = resolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
                "${ContactsContract.Contacts._ID} = ?", arrayOf(contactId.toString()), null
            )?.use { c ->
                if (c.moveToFirst()) { key = c.getString(0).orEmpty(); name = c.getString(1).orEmpty(); true } else false
            } ?: false
            if (!found) return@runCatching null

            val phone = resolver.query(
                Phone.CONTENT_URI, arrayOf(Phone.NUMBER),
                "${Phone.CONTACT_ID} = ?", arrayOf(contactId.toString()), null
            )?.use { c -> if (c.moveToFirst()) c.getString(0).orEmpty() else "" }.orEmpty()

            val email = resolver.query(
                Email.CONTENT_URI, arrayOf(Email.ADDRESS),
                "${Email.CONTACT_ID} = ?", arrayOf(contactId.toString()), null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

            DeviceContact(contactId, key, name, phone, email)
        }.getOrNull()
    }

    /** Looks the contact up by its LOOKUP_KEY, which still resolves when the numeric id has changed. */
    override suspend fun lookup(lookupKey: String, lastKnownId: Long?): DeviceContact? = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext null
        val resolved = runCatching {
            ContactsContract.Contacts.lookupContact(
                resolver, Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_LOOKUP_URI, Uri.encode(lookupKey))
            )
        }.getOrNull() ?: return@withContext null
        load(ContentUris.parseId(resolved))
    }
}

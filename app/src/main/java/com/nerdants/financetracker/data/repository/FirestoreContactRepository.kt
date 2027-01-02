// app/src/main/java/com/nerdants/financetracker/data/repository/FirestoreContactRepository.kt
package com.nerdants.financetracker.data.repository

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.ContactSource
import com.nerdants.financetracker.domain.repository.CloudContactRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** users/{uid}/people/{id}. The link to the phone's own contact list is left out: it means nothing on another phone. */
class FirestoreContactRepository(
    private val uid: () -> String,
    private val db: FirebaseFirestore = appFirestore
) : CloudContactRepository {

    private fun col() = db.collection("users").document(uid()).collection("people")

    override fun observeContacts(): Flow<List<Contact>> = callbackFlow {
        val reg = col().addSnapshotListener { snap, err ->
            if (err != null) close(err) else if (snap != null) trySend(snap.documents.map { it.toContact() })
        }
        awaitClose { reg.remove() }
    }

    override fun save(contact: Contact) = col().document(contact.id).set(contact.toMap()).queued(::log)
    override fun delete(id: String) = col().document(id).delete().queued(::log)

    override suspend fun upload(contacts: List<Contact>) {
        if (contacts.isEmpty()) { col().limit(1).get(com.google.firebase.firestore.Source.SERVER).await(); return }     // still proves the server lets us in
        contacts.chunked(450).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { b.set(col().document(it.id), it.toMap()) }
            b.commit().await()
        }
    }

    private fun log(e: Throwable) { Log.w("People", "Write failed", e) }

    private fun Contact.toMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(40).ifEmpty { "No name" }, "phone" to phone.take(20), "email" to email.orEmpty().take(120), "createdAt" to createdAt, "updatedAt" to updatedAt
    )

    private fun DocumentSnapshot.toContact() = Contact(
        id = id, name = getString("name").orEmpty(), phone = getString("phone").orEmpty(), email = getString("email")?.ifBlank { null },
        deviceContactId = null, deviceLookupKey = null, source = ContactSource.MANUAL, deviceMissing = false,
        createdAt = getLong("createdAt") ?: 0, updatedAt = getLong("updatedAt") ?: 0
    )
}

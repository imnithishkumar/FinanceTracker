// app/src/main/java/com/nerdants/financetracker/data/repository/SyncedContactRepository.kt
package com.nerdants.financetracker.data.repository

import com.nerdants.financetracker.domain.contacts.phoneKey
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.repository.CloudContactRepository
import com.nerdants.financetracker.domain.repository.ContactRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * People used to live only on one phone. They stay [local] until [moveToCloud] has copied every one of them and the server
 * has confirmed it. From then on the account decides who is in the list, and this phone keeps adding what only it knows:
 * which entry of the phone's own contact list a person is linked to. If the copy fails (offline, rules not deployed yet)
 * nothing changes and it is tried again later.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SyncedContactRepository(
    private val local: ContactRepository,
    private val cloud: CloudContactRepository,
    private val isMoved: () -> Boolean,                 // per signed-in user
    private val markMoved: () -> Unit
) : ContactRepository {

    private val switched = MutableStateFlow(0)
    private val writes = Mutex()
    private val moving = Mutex()

    suspend fun moveToCloud() = moving.withLock {
        var uploaded = emptyList<Contact>()
        while (!isMoved()) {
            val people = local.observeContacts().first()
            cloud.upload(people)
            (uploaded.map { it.id } - people.map { it.id }.toSet()).forEach { cloud.delete(it) }
            uploaded = people
            writes.withLock {                            // a change made during the upload means: once more
                if (local.observeContacts().first() == people) { markMoved(); switched.value++ }
            }
        }
    }

    private fun merged(): Flow<List<Contact>> = combine(cloud.observeContacts(), local.observeContacts()) { account, phone ->
        val here = phone.associateBy { it.id }
        account.map { c ->
            val p = here[c.id]
            if (p?.deviceLookupKey == null) c
            else c.copy(deviceContactId = p.deviceContactId, deviceLookupKey = p.deviceLookupKey, source = p.source, deviceMissing = p.deviceMissing)
        }.sortedBy { it.name.lowercase() }
    }

    override fun observeContacts(): Flow<List<Contact>> = switched.flatMapLatest { if (isMoved()) merged() else local.observeContacts() }
    override fun observeContact(id: String): Flow<Contact?> = observeContacts().map { l -> l.firstOrNull { it.id == id } }
    override suspend fun getContact(id: String) = observeContact(id).first()
    override suspend fun findByPhoneKey(phoneKey: String, excludeId: String) =
        observeContacts().first().firstOrNull { it.id != excludeId && phoneKey(it.phone) == phoneKey }
    override suspend fun findByName(name: String) = observeContacts().first().firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }
    override suspend fun deviceLinked() = observeContacts().first().filter { it.deviceLookupKey != null }

    override suspend fun upsert(contact: Contact) = writes.withLock {
        local.upsert(contact)
        if (isMoved()) cloud.save(contact)
    }
    override suspend fun delete(id: String) = writes.withLock {
        local.delete(id)
        if (isMoved()) cloud.delete(id)
    }
    /** Only about this phone, so it is not sent to the account. */
    override suspend fun setDeviceMissing(id: String, missing: Boolean, now: Long) = writes.withLock { local.setDeviceMissing(id, missing, now) }
}

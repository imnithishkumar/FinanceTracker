// app/src/main/java/com/nerdants/financetracker/domain/usecase/ContactUseCases.kt   (NEW)
package com.nerdants.financetracker.domain.usecase

import com.nerdants.financetracker.domain.contacts.ContactErrors
import com.nerdants.financetracker.domain.contacts.normalizePhone
import com.nerdants.financetracker.domain.contacts.phoneKey
import com.nerdants.financetracker.domain.contacts.summarizeContacts
import com.nerdants.financetracker.domain.contacts.validateContact
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.ContactDebt
import com.nerdants.financetracker.domain.model.ContactSource
import com.nerdants.financetracker.domain.model.ContactSummary
import com.nerdants.financetracker.domain.repository.ContactRepository
import com.nerdants.financetracker.domain.repository.DebtLinkRepository
import com.nerdants.financetracker.domain.repository.DeviceContactsSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

data class ContactDraft(
    val id: String?,                    // null = new contact
    val name: String,
    val phone: String,
    val email: String,
    val deviceContactId: Long? = null,
    val deviceLookupKey: String? = null
)

class SaveContactUseCase(
    private val contacts: ContactRepository,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {
    sealed interface Result {
        data class Saved(val contact: Contact) : Result
        data class Invalid(val errors: ContactErrors) : Result
        /** Same phone number as another contact. Nothing was saved. */
        data class Duplicate(val existing: Contact) : Result
    }

    suspend operator fun invoke(draft: ContactDraft): Result {
        val errors = validateContact(draft.name, draft.phone, draft.email)
        if (errors.hasErrors) return Result.Invalid(errors)

        val key = phoneKey(draft.phone)
        if (key.isNotEmpty()) {
            contacts.findByPhoneKey(key, excludeId = draft.id.orEmpty())?.let { return Result.Duplicate(it) }
        }

        val old = draft.id?.let { contacts.getContact(it) }
        val t = now()
        val linked = draft.deviceLookupKey != null
        val saved = Contact(
            id = old?.id ?: draft.id ?: newId(),
            name = draft.name.trim(),
            phone = normalizePhone(draft.phone),
            email = draft.email.trim().ifEmpty { null },
            deviceContactId = draft.deviceContactId,
            deviceLookupKey = draft.deviceLookupKey,
            source = if (linked) ContactSource.DEVICE else ContactSource.MANUAL,
            deviceMissing = if (linked) old?.deviceMissing ?: false else false,
            createdAt = old?.createdAt ?: t,
            updatedAt = t
        )
        contacts.upsert(saved)
        return Result.Saved(saved)
    }
}

/**
 * Deleting a contact never deletes money records: the debts keep their name snapshot and are
 * simply unlinked, so totals elsewhere in the app do not change.
 */
class DeleteContactUseCase(
    private val contacts: ContactRepository,
    private val debtLinks: DebtLinkRepository
) {
    suspend operator fun invoke(contactId: String) {
        debtLinks.unlinkContact(contactId)
        contacts.delete(contactId)
    }
}

class ObserveContactSummariesUseCase(private val contacts: ContactRepository) {
    operator fun invoke(debts: Flow<List<ContactDebt>>): Flow<List<ContactSummary>> =
        combine(contacts.observeContacts(), debts) { c, d -> summarizeContacts(c, d) }
}

/**
 * Handles "the linked contact was deleted from the phone". Needs READ_CONTACTS; without it nothing
 * can be checked, so nothing changes. Our own copy of name and phone is kept either way, so every
 * debt stays readable. Returns how many linked contacts are missing on the device now.
 */
class SyncDeviceContactsUseCase(
    private val contacts: ContactRepository,
    private val device: DeviceContactsSource,
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(): Int {
        if (!device.hasPermission()) return 0
        var missing = 0
        for (c in contacts.deviceLinked()) {
            val found = device.lookup(c.deviceLookupKey!!, c.deviceContactId)
            if (found == null) {
                missing++
                if (!c.deviceMissing) contacts.setDeviceMissing(c.id, true, now())
            } else {
                if (c.deviceMissing || found.contactId != c.deviceContactId) {
                    contacts.upsert(c.copy(deviceContactId = found.contactId, deviceMissing = false, updatedAt = now()))
                }
            }
        }
        return missing
    }
}

/** Keeps a phone-linked contact but forgets the device link (after the phone contact was deleted). */
class DetachFromDeviceUseCase(
    private val contacts: ContactRepository,
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    suspend operator fun invoke(contactId: String) {
        val c = contacts.getContact(contactId) ?: return
        contacts.upsert(
            c.copy(deviceContactId = null, deviceLookupKey = null, source = ContactSource.MANUAL, deviceMissing = false, updatedAt = now())
        )
    }
}

/**
 * One-time migration of debts created before contacts existed: they only have a name. Debts with
 * the same name (ignoring case and spacing) become one contact. Nothing is deleted or renamed.
 */
class LinkLegacyDebtsUseCase(
    private val contacts: ContactRepository,
    private val debtLinks: DebtLinkRepository,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {
    data class Result(val contactsCreated: Int, val debtsLinked: Int)

    suspend operator fun invoke(): Result {
        val legacy = debtLinks.legacyDebts().filter { it.counterparty.isNotBlank() }
        if (legacy.isEmpty()) return Result(0, 0)

        val links = mutableMapOf<String, String>()
        var created = 0
        for ((_, group) in legacy.groupBy { it.counterparty.trim().lowercase().replace(Regex("\\s+"), " ") }) {
            val name = group.first().counterparty.trim()
            val contactId = contacts.findByName(name)?.id ?: run {
                val t = now()
                val c = Contact(newId(), name.take(40), "", null, null, null, ContactSource.MANUAL, false, t, t)
                contacts.upsert(c)
                created++
                c.id
            }
            group.forEach { links[it.debtId] = contactId }
        }
        debtLinks.linkDebts(links)
        return Result(created, links.size)
    }
}

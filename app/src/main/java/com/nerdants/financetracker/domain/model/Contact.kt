// app/src/main/java/com/nerdants/financetracker/domain/model/Contact.kt   (NEW)
package com.nerdants.financetracker.domain.model

import java.time.LocalDate

enum class ContactSource { MANUAL, DEVICE }

data class Contact(
    val id: String,                     // local UUID: this is what a debt stores as contactId
    val name: String,
    val phone: String,                  // as entered, may be empty
    val email: String?,
    val deviceContactId: Long?,         // ContactsContract.Contacts._ID (can change on the device)
    val deviceLookupKey: String?,       // ContactsContract LOOKUP_KEY (survives most re-syncs)
    val source: ContactSource,
    val deviceMissing: Boolean,         // linked phone contact no longer exists
    val createdAt: Long,
    val updatedAt: Long
)

enum class Direction { LENT, BORROWED }

data class ContactPayment(val id: String, val amount: Double, val date: LocalDate, val note: String)

/** What the contact screens need from a debt (mapped from the Firestore-backed DebtUi). */
data class ContactDebt(
    val debtId: String,
    val contactId: String,
    val direction: Direction,
    val amount: Double,
    val paid: Double,
    val settled: Boolean,
    val overdue: Boolean,
    val date: LocalDate,
    val dueDate: LocalDate,
    val note: String,
    val payments: List<ContactPayment>
) {
    val remaining: Double get() = (amount - paid).coerceAtLeast(0.0)
}

data class ContactSummary(
    val contact: Contact,
    val totalLent: Double,              // gross, all time
    val totalBorrowed: Double,          // gross, all time
    val receivable: Double,             // still owed to me
    val payable: Double,                // still owed by me
    val debts: List<ContactDebt>
) {
    /** Above 0: this person owes you. Below 0: you owe them. */
    val net: Double get() = receivable - payable
    val openCount: Int get() = debts.count { !it.settled }
}

data class DeviceContact(val contactId: Long, val lookupKey: String, val name: String, val phone: String, val email: String?)

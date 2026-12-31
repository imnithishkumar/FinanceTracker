// app/src/main/java/com/nerdants/financetracker/domain/contacts/ContactLogic.kt   (NEW)
package com.nerdants.financetracker.domain.contacts

import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.ContactDebt
import com.nerdants.financetracker.domain.model.ContactSummary
import com.nerdants.financetracker.domain.model.Direction
import kotlin.math.abs

/**
 * Key used to spot the same person twice: the last 10 digits, so "+91 98765 43210", "098765-43210"
 * and "9876543210" match. Returns "" when there are too few digits. (A heuristic: it avoids adding a
 * phone-number library; for exact E.164 handling use libphonenumber.)
 */
fun phoneKey(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return if (digits.length < 6) "" else digits.takeLast(10)
}

data class ContactErrors(val name: String? = null, val phone: String? = null, val email: String? = null) {
    val hasErrors: Boolean get() = name != null || phone != null || email != null
}

private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
private val PHONE_CHARS = Regex("^[0-9+\\-().\\s]+$")

fun validateContact(name: String, phone: String, email: String): ContactErrors {
    val n = name.trim()
    val p = phone.trim()
    val e = email.trim()
    return ContactErrors(
        name = when {
            n.isEmpty() -> "Enter a name"
            n.length > 40 -> "Use 40 characters or fewer"
            else -> null
        },
        phone = if (p.isEmpty()) null
        else if (!PHONE_CHARS.matches(p) || p.count { it.isDigit() } !in 6..15) "Enter a valid phone number" else null,
        email = if (e.isEmpty() || EMAIL.matches(e)) null else "Enter a valid email address"
    )
}

fun summarizeContacts(contacts: List<Contact>, debts: List<ContactDebt>): List<ContactSummary> {
    val byContact = debts.groupBy { it.contactId }
    return contacts.map { c ->
        val mine = byContact[c.id].orEmpty()
        ContactSummary(
            contact = c,
            totalLent = mine.filter { it.direction == Direction.LENT }.sumOf { it.amount },
            totalBorrowed = mine.filter { it.direction == Direction.BORROWED }.sumOf { it.amount },
            receivable = mine.filter { it.direction == Direction.LENT && !it.settled }.sumOf { it.remaining },
            payable = mine.filter { it.direction == Direction.BORROWED && !it.settled }.sumOf { it.remaining },
            debts = mine.sortedByDescending { it.date }
        )
    }.sortedWith(compareByDescending<ContactSummary> { abs(it.net) }.thenBy { it.contact.name.lowercase() })
}

/** Keeps a leading + and the digits; drops spaces, dashes and brackets. */
fun normalizePhone(raw: String): String {
    val s = raw.trim()
    return (if (s.startsWith("+")) "+" else "") + s.filter { it.isDigit() }
}

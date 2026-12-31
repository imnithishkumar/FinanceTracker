// app/src/test/java/com/nerdants/financetracker/domain/ContactLogicTest.kt   (NEW)
package com.nerdants.financetracker.domain

import com.nerdants.financetracker.domain.contacts.phoneKey
import com.nerdants.financetracker.domain.contacts.summarizeContacts
import com.nerdants.financetracker.domain.contacts.validateContact
import com.nerdants.financetracker.domain.model.ContactDebt
import com.nerdants.financetracker.domain.model.Direction
import com.nerdants.financetracker.testutil.testContact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ContactLogicTest {
    private val day = LocalDate.of(2026, 12, 20)
    private fun debt(id: String, contact: String, dir: Direction, amount: Double, paid: Double, settled: Boolean = false) =
        ContactDebt(id, contact, dir, amount, paid, settled, false, day, day.plusDays(10), "", emptyList())

    @Test fun differentWritingsOfTheSameNumberMatch() {
        assertEquals(1, listOf("+91 98765 43210", "098765-43210", "9876543210").map(::phoneKey).toSet().size)
        assertEquals("", phoneKey("123"))
    }

    @Test fun validation() {
        assertNotNull(validateContact("  ", "", "").name)
        assertNotNull(validateContact("A", "abc", "").phone)
        assertNull(validateContact("A", "+91 98765-43210", "").phone)
        assertNotNull(validateContact("A", "", "x@y").email)
        assertFalse(validateContact("Asha", "9876543210", "a@b.co").hasErrors)
    }

    @Test fun summariesSeparateGrossFromOutstanding() {
        val summaries = summarizeContacts(
            listOf(testContact("c1", "Asha"), testContact("c2", "Ben")),
            listOf(
                debt("1", "c1", Direction.LENT, 1000.0, 200.0), debt("2", "c1", Direction.LENT, 500.0, 0.0),
                debt("3", "c1", Direction.BORROWED, 300.0, 0.0), debt("4", "c2", Direction.BORROWED, 100.0, 100.0, settled = true)
            )
        )
        val asha = summaries.first { it.contact.id == "c1" }
        assertEquals(1500.0, asha.totalLent, 0.001); assertEquals(300.0, asha.totalBorrowed, 0.001)
        assertEquals(1300.0, asha.receivable, 0.001); assertEquals(300.0, asha.payable, 0.001); assertEquals(1000.0, asha.net, 0.001)
        val ben = summaries.first { it.contact.id == "c2" }
        assertEquals(0.0, ben.net, 0.001); assertEquals(100.0, ben.totalBorrowed, 0.001)
        assertEquals("c1", summaries.first().contact.id)                  // largest balance first
    }

    @Test fun contactWithNoDebtsHasZeroBalance() {
        val s = summarizeContacts(listOf(testContact("c1", "Asha")), emptyList()).single()
        assertEquals(0.0, s.net, 0.0); assertEquals(0, s.openCount)
    }
}

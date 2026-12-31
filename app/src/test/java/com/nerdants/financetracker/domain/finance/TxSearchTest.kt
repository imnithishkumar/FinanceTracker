// app/src/test/java/com/nerdants/financetracker/domain/finance/TxSearchTest.kt   (NEW)
package com.nerdants.financetracker.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TxSearchTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val rows = listOf(
        TxRow("1", 15000.0, "EXPENSE", "Rent", "March rent", d("2025-03-01"), "hdfc"),
        TxRow("2", 250.0, "EXPENSE", "Food", "Swiggy dinner", d("2025-03-05"), "cash"),
        TxRow("3", 1200.0, "EXPENSE", "Food", "groceries big basket", d("2025-03-09"), "hdfc"),
        TxRow("4", 50000.0, "INCOME", "Salary", "March salary", d("2025-03-31"), "hdfc"),
        TxRow("5", 500.0, "DEBT_OUT", "Debt", "Lent to Ravi", d("2025-03-10"), "cash")
    )
    private fun ids(q: TxQuery, names: (String) -> String = { it }) = TxSearch.filter(rows, q, names).map { it.id }.toSet()

    @Test fun textMatchesNoteAndCategoryCaseInsensitively() {
        assertEquals(setOf("2"), ids(TxQuery(text = "SWIGGY")))
        assertEquals(setOf("2", "3"), ids(TxQuery(text = "food")))
        assertEquals(setOf("1", "4"), ids(TxQuery(text = "march")))
    }

    @Test fun everyWordMustMatch() {
        assertEquals(setOf("2"), ids(TxQuery(text = "food swiggy")))
        assertEquals(emptySet<String>(), ids(TxQuery(text = "food salary")))
    }

    @Test fun quotedPhraseStaysTogether() {
        assertEquals(setOf("3"), ids(TxQuery(text = "\"big basket\"")))
        assertEquals(emptySet<String>(), ids(TxQuery(text = "\"basket big\"")))
    }

    @Test fun numberMatchesExactAmount() {
        assertEquals(setOf("2"), ids(TxQuery(text = "250")))
        assertEquals(setOf("3"), ids(TxQuery(text = "1,200")))
        assertEquals(setOf("3"), ids(TxQuery(text = "₹1200")))
        assertEquals(emptySet<String>(), ids(TxQuery(text = "25")))      // 25 is not 250
    }

    @Test fun comparisonsAndRanges() {
        assertEquals(setOf("1", "3", "4"), ids(TxQuery(text = ">1000")))
        assertEquals(setOf("2", "5"), ids(TxQuery(text = "<=500")))
        assertEquals(setOf("2", "5"), ids(TxQuery(text = "100-500")))
        assertEquals(setOf("2", "5"), ids(TxQuery(text = "500-100")))     // reversed range is fine
        assertEquals(setOf("5"), ids(TxQuery(text = "=500")))
        assertEquals(setOf("3"), ids(TxQuery(text = "food >1000")))
    }

    @Test fun accountNameIsSearchable() {
        val names = mapOf("hdfc" to "HDFC Savings", "cash" to "Cash")
        assertEquals(setOf("1", "3", "4"), ids(TxQuery(text = "savings"), { names.getValue(it) }))
    }

    @Test fun structuredFiltersCombine() {
        assertEquals(setOf("2", "3"), ids(TxQuery(types = setOf("EXPENSE"), category = "food")))
        assertEquals(setOf("3"), ids(TxQuery(category = "FOOD", accountId = "hdfc")))
        assertEquals(setOf("2", "3", "5"), ids(TxQuery(from = d("2025-03-05"), to = d("2025-03-10"))))   // inclusive both ends
        assertEquals(setOf("5"), ids(TxQuery(types = setOf("DEBT_OUT", "DEBT_IN"))))
    }

    @Test fun sorting() {
        assertEquals(listOf("4", "5", "3", "2", "1"), TxSearch.filter(rows, TxQuery()).map { it.id })
        assertEquals(listOf("4", "1", "3", "5", "2"), TxSearch.filter(rows, TxQuery(sort = SortOrder.AMOUNT_DESC)).map { it.id })
        assertEquals("1", TxSearch.filter(rows, TxQuery(sort = SortOrder.DATE_ASC)).first().id)
    }

    @Test fun totalsIgnoreDebtTypes() {
        val t = TxSearch.totals(rows)
        assertEquals(50000.0, t.income, 0.001)
        assertEquals(16450.0, t.expense, 0.001)
        assertEquals(5, t.count)
    }

    @Test fun emptyQueryReturnsEverythingAndIsInactive() {
        assertEquals(5, TxSearch.filter(rows, TxQuery()).size)
        assertEquals(false, TxQuery().isActive)
        assertEquals(true, TxQuery(text = "x").isActive)
    }

    @Test fun parseNumber() {
        assertEquals(1234.5, TxSearch.parseNumber("Rs.1,234.50")!!, 0.0001)
        assertNull(TxSearch.parseNumber("12a"))
        assertNull(TxSearch.parseNumber("1.2.3"))
    }
}

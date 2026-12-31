package com.nerdants.financetracker.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class QuickCategoriesTest {
    private val all = listOf("Food", "Transport", "Rent", "Utilities", "Shopping", "Health", "Entertainment", "Salary", "Savings", "Other", "Pets")
    private var n = 0
    private fun row(category: String, type: String = "EXPENSE", automatic: Boolean = false) = TxRow(
        id = "${n++}", amount = 10.0, type = type, category = category, note = "", date = LocalDate.of(2026, 12, 1).plusDays(n.toLong()),
        accountId = "default", goalId = "", automatic = automatic, debtLinked = false
    )

    @Test fun aNewUserGetsCommonCategories() {
        assertEquals(listOf("Food", "Transport", "Shopping", "Utilities", "Rent", "Health"), quickCategories(emptyList(), all, isIncome = false))
        assertEquals(listOf("Salary", "Savings", "Other"), quickCategories(emptyList(), all, isIncome = true))
    }

    @Test fun mostUsedComeFirst() {
        val rows = listOf(row("Pets"), row("Pets"), row("rent"))
        assertEquals(listOf("Pets", "Rent", "Food"), quickCategories(rows, all, isIncome = false, n = 3))
    }

    @Test fun recurringEntriesAndTheOtherKindDoNotCount() {
        val rows = listOf(row("Rent", automatic = true), row("Pets", type = "INCOME"))
        assertEquals("Food", quickCategories(rows, all, isIncome = false).first())
    }

    @Test fun deletedCategoriesAreNotOffered() =
        assertEquals("Food", quickCategories(listOf(row("Gone")), all, isIncome = false).first())
}

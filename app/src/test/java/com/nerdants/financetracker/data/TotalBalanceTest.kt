package com.nerdants.financetracker.data

import com.nerdants.financetracker.data.model.Account
import com.nerdants.financetracker.data.model.AccountSummary
import com.nerdants.financetracker.data.model.AccountType
import com.nerdants.financetracker.data.model.accountType
import com.nerdants.financetracker.data.model.ownMoney
import com.nerdants.financetracker.data.model.owedOnCards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TotalBalanceTest {
    private fun account(type: String, opening: Double, spent: Double = 0.0) =
        AccountSummary(Account(type, type, type, opening, if (type == "CREDIT_CARD") 50000.0 else null), 0.0, spent, 0.0, 0)

    @Test fun creditCardsAreNotPartOfTheTotal() {
        val all = listOf(account("CASH", 600.0), account("BANK", 14537.33, spent = 37.33), account("CREDIT_CARD", -36350.39, spent = 100.0))
        assertEquals(15100.0, all.ownMoney(), 0.001)
        assertEquals(36450.39, all.owedOnCards(), 0.001)
    }

    @Test fun anOldDebitCardBecomesABankAccountAndStillCounts() {
        val old = account("DEBIT_CARD", 500.0)
        assertEquals(AccountType.BANK, old.account.accountType)
        assertEquals(500.0, listOf(old).ownMoney(), 0.0)
        assertFalse(AccountType.entries.any { it.label.contains("Debit") })
    }
}

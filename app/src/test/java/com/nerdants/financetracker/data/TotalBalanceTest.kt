package com.nerdants.financetracker.data

import com.nerdants.financetracker.data.model.Account
import com.nerdants.financetracker.data.model.AccountSummary
import com.nerdants.financetracker.data.model.AccountType
import com.nerdants.financetracker.data.model.Totals
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.data.model.TxType
import com.nerdants.financetracker.data.model.accountType
import com.nerdants.financetracker.data.model.ownMoney
import com.nerdants.financetracker.data.model.owedOnCards
import com.nerdants.financetracker.data.model.summarize
import com.nerdants.financetracker.data.model.toRow
import com.nerdants.financetracker.domain.finance.TxQuery
import com.nerdants.financetracker.domain.finance.TxSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.YearMonth

class TotalBalanceTest {
    private fun account(type: String, opening: Double, spent: Double = 0.0) =
        AccountSummary(Account(type, type, type, opening, if (type == "CREDIT_CARD") 50000.0 else null), 0.0, spent, 0.0, 0)

    @Test fun creditCardsAreNotPartOfTheTotal() {
        val all = listOf(account("CASH", 600.0), account("BANK", 14537.33, spent = 37.33), account("CREDIT_CARD", -36350.39, spent = 100.0))
        assertEquals(15100.0, all.ownMoney(), 0.001)
        assertEquals(36450.39, all.owedOnCards(), 0.001)
    }

    private fun tx(type: TxType, amount: Double, from: String, to: String = "") =
        Transaction(id = "$type$amount", amount = amount, type = type.name, category = "x", accountId = from, toAccountId = to)

    @Test fun payingTheBillMovesMoneyAndIsNotSpending() {
        val accounts = listOf(Account("default", "Cash"), Account("sbi", "SBI", "BANK", 40000.0), Account("icici", "ICICI", "CREDIT_CARD", -36350.39, 50000.0))
        val list = listOf(tx(TxType.EXPENSE, 100.0, "icici"), tx(TxType.TRANSFER, 10000.0, "sbi", "icici"))
        val s = summarize(accounts, list, YearMonth.now()).associateBy { it.account.id }
        assertEquals(30000.0, s.getValue("sbi").balance, 0.001)
        assertEquals(-26450.39, s.getValue("icici").balance, 0.001)
        assertEquals(23549.61, s.getValue("icici").available!!, 0.001)
        assertEquals("only the purchase is spending", 100.0, Totals.of(list).expense, 0.0)
        assertEquals(0.0, s.getValue("sbi").spent, 0.0)
        assertEquals(0.0, Totals.of(list).income, 0.0)
        assertEquals(30000.0, s.values.toList().ownMoney(), 0.001)
    }

    @Test fun aPaymentIsFoundUnderBothAccounts() {
        val rows = listOf(tx(TxType.TRANSFER, 10000.0, "sbi", "icici").toRow())
        for (id in listOf("sbi", "icici")) assertEquals(1, TxSearch.filter(rows, TxQuery(accountId = id)).size)
        assertEquals(0, TxSearch.filter(rows, TxQuery(accountId = "cash")).size)
        assertEquals(1, TxSearch.filter(rows, TxQuery(text = "icici")).size)
        assertEquals(0.0, TxSearch.totals(rows).expense, 0.0)
    }

    @Test fun anOldDebitCardBecomesABankAccountAndStillCounts() {
        val old = account("DEBIT_CARD", 500.0)
        assertEquals(AccountType.BANK, old.account.accountType)
        assertEquals(500.0, listOf(old).ownMoney(), 0.0)
        assertFalse(AccountType.entries.any { it.label.contains("Debit") })
    }
}

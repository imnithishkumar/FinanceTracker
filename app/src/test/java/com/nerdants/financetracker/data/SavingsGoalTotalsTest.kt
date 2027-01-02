package com.nerdants.financetracker.data

import com.nerdants.financetracker.data.model.Account
import com.nerdants.financetracker.data.model.Totals
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.data.model.TxType
import com.nerdants.financetracker.data.model.summarize
import com.nerdants.financetracker.data.model.toRow
import com.nerdants.financetracker.domain.finance.Goals
import com.nerdants.financetracker.domain.finance.MoneyHabits
import com.nerdants.financetracker.domain.finance.Trends
import com.nerdants.financetracker.domain.finance.TxQuery
import com.nerdants.financetracker.domain.finance.TxSearch
import com.nerdants.financetracker.util.plural
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

/** Money in a savings goal is still yours: it leaves the account, but is neither spending nor income. */
class SavingsGoalTotalsTest {
    private fun tx(id: String, type: TxType, amount: Double, category: String, goal: String = "") =
        Transaction(id = id, amount = amount, type = type.name, category = category, accountId = "bank", goalId = goal)

    private val list = listOf(
        tx("pay", TxType.INCOME, 62000.0, "Salary"), tx("food", TxType.EXPENSE, 40.0, "Food"),
        tx("in", TxType.EXPENSE, 12000.0, "Savings", "ps5"), tx("out", TxType.INCOME, 2000.0, "Savings", "ps5"),
        tx("plain", TxType.EXPENSE, 500.0, "Savings")                     // not tagged to a goal: ordinary spending
    )
    private val rows = list.map { it.toRow() }

    @Test fun totalsKeepSavingsApart() = assertEquals(Totals(income = 62000.0, expense = 540.0, saved = 10000.0), Totals.of(list))

    @Test fun theAccountBalanceStillGoesDownAndUp() {
        val s = summarize(listOf(Account("default", "Cash"), Account("bank", "Bank", "BANK", 1000.0)), list, YearMonth.now()).last()
        assertEquals(1000.0 + 62000 - 40 - 12000 + 2000 - 500, s.balance, 0.001)
        assertEquals(540.0, s.spent, 0.0); assertEquals(540.0, s.spentThisMonth, 0.0)
        assertEquals(62000.0, s.income, 0.0); assertEquals(10000.0, s.toGoals, 0.0)
        assertEquals(10000.0, Goals.saved(rows, "ps5"), 0.0)
    }

    @Test fun trendsAndNoSpendDaysIgnoreGoals() {
        val now = YearMonth.from(rows.first().date)
        assertEquals(540.0, Trends.monthlyTotals(rows, now, 1).single().expense, 0.0)
        assertEquals(62000.0, Trends.monthlyTotals(rows, now, 1).single().income, 0.0)
        assertEquals(500.0, Trends.categoryTrend(rows, "Savings", now, 1).single().amount, 0.0)
        val day = rows.first().date
        assertEquals(setOf(day), MoneyHabits.noSpendDays(rows.filter { it.goalId == "ps5" }, setOf(day)))
    }

    @Test fun searchHasAPlaceForSavings() {
        assertEquals(setOf("in", "out"), TxSearch.filter(rows, TxQuery(types = setOf("GOAL"))).map { it.id }.toSet())
        assertEquals(setOf("food", "plain"), TxSearch.filter(rows, TxQuery(types = setOf("EXPENSE"))).map { it.id }.toSet())
        assertEquals(10000.0, TxSearch.totals(rows).saved, 0.0)
    }

    @Test fun oneIsNotPlural() {
        assertEquals("1 day", plural(1L, "day")); assertEquals("5 days", plural(5L, "day")); assertEquals("0 entries", plural(0, "entry", "entries"))
    }
}

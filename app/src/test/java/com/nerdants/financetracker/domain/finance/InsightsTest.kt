// app/src/test/java/com/nerdants/financetracker/domain/finance/InsightsTest.kt   (NEW)
package com.nerdants.financetracker.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class InsightsTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun tx(id: String, amt: Double, type: String, cat: String, date: String, goal: String = "", auto: Boolean = false) =
        TxRow(id, amt, type, cat, "", d(date), goalId = goal, automatic = auto)

    // ------------------------------------------------------------------ trends
    private val rows = listOf(
        tx("a", 1000.0, "INCOME", "Salary", "2025-11-05"),
        tx("b", 300.0, "EXPENSE", "Food", "2025-11-10"),
        tx("c", 200.0, "EXPENSE", "Rent", "2025-12-02"),
        tx("d", 500.0, "EXPENSE", "food", "2025-12-20"),
        tx("e", 2000.0, "INCOME", "Salary", "2026-01-05"),
        tx("f", 100.0, "EXPENSE", "Food", "2026-01-09"),
        tx("g", 9999.0, "DEBT_OUT", "Debt", "2026-01-09")
    )

    @Test fun monthlyTotalsAreZeroFilledAndCrossTheYearBoundary() {
        val t = Trends.monthlyTotals(rows, YearMonth.of(2026, 1), 4)
        assertEquals(listOf(YearMonth.of(2025, 10), YearMonth.of(2025, 11), YearMonth.of(2025, 12), YearMonth.of(2026, 1)), t.map { it.month })
        assertEquals(0.0, t[0].income + t[0].expense, 0.0)
        assertEquals(300.0, t[1].expense, 0.001)
        assertEquals(700.0, t[2].expense, 0.001)
        assertEquals(100.0, t[3].expense, 0.001)      // the 9999 debt movement is ignored
    }

    @Test fun categoryTrendIsCaseInsensitive() {
        val p = Trends.categoryTrend(rows, "FOOD", YearMonth.of(2026, 1), 3)
        assertEquals(listOf(300.0, 500.0, 100.0), p.map { it.amount })
    }

    @Test fun topCategoriesRankBySpend() {
        assertEquals(listOf("Food", "Rent"), Trends.topCategories(rows, YearMonth.of(2026, 1), 3, 5))
        assertEquals(listOf("Food"), Trends.topCategories(rows, YearMonth.of(2026, 1), 3, 1))
    }

    @Test fun summaryAveragesIgnoreEmptyMonthsAndComputeChange() {
        val s = Trends.summary(Trends.monthlyTotals(rows, YearMonth.of(2026, 1), 4))
        assertEquals((300.0 + 700.0 + 100.0) / 3, s.avgExpense, 0.001)
        assertEquals((1000.0 + 2000.0) / 3, s.avgIncome, 0.001)
        assertEquals((100.0 - 700.0) / 700.0 * 100, s.expenseChangePct!!, 0.001)
        assertEquals(YearMonth.of(2026, 1), s.bestMonth!!.month)
        assertEquals(YearMonth.of(2025, 12), s.worstMonth!!.month)
    }

    @Test fun summaryChangeIsNullWhenPreviousMonthHadNoSpending() {
        assertNull(Trends.summary(Trends.monthlyTotals(rows, YearMonth.of(2025, 11), 2)).expenseChangePct)
        assertNull(Trends.summary(emptyList()).bestMonth)
    }

    // ------------------------------------------------------------------ goals
    @Test fun savedIsContributionsMinusWithdrawalsNeverNegative() {
        val r = listOf(tx("1", 500.0, "EXPENSE", "Savings", "2026-01-01", "g1"), tx("2", 200.0, "INCOME", "Savings", "2026-01-02", "g1"),
            tx("3", 900.0, "EXPENSE", "Savings", "2026-01-02", "g2"))
        assertEquals(300.0, Goals.saved(r, "g1"), 0.001)
        assertEquals(0.0, Goals.saved(listOf(tx("4", 50.0, "INCOME", "x", "2026-01-01", "g3")), "g3"), 0.001)
    }

    @Test fun goalOnTrackVersusBehind() {
        val created = d("2026-01-01"); val deadline = d("2026-12-31"); val today = d("2026-07-01")
        val ok = Goals.progress(12000.0, 6000.0, created, deadline, today)
        assertEquals(GoalStatus.ON_TRACK, ok.status)
        assertEquals(0.5f, ok.fraction, 0.001f)
        assertEquals(183L, ok.daysLeft)
        assertEquals(6000.0 / (183 / 30.4375), ok.perMonthNeeded!!, 0.5)
        assertEquals(GoalStatus.BEHIND, Goals.progress(12000.0, 3000.0, created, deadline, today).status)
    }

    @Test fun goalAchievedMissedAndOpen() {
        val created = d("2026-01-01")
        val done = Goals.progress(1000.0, 1500.0, created, d("2026-12-31"), d("2026-03-01"))
        assertEquals(GoalStatus.ACHIEVED, done.status); assertEquals(1f, done.fraction, 0f); assertEquals(0.0, done.remaining, 0.0); assertNull(done.perMonthNeeded)
        assertEquals(GoalStatus.MISSED, Goals.progress(1000.0, 100.0, created, d("2026-02-01"), d("2026-03-01")).status)
        val open = Goals.progress(1000.0, 100.0, created, null, d("2026-03-01"))
        assertEquals(GoalStatus.OPEN, open.status); assertNull(open.daysLeft); assertNull(open.perMonthNeeded)
    }

    @Test fun lastDaysNeedTheWholeRemainderAtOnce() {
        val p = Goals.progress(1000.0, 400.0, d("2026-01-01"), d("2026-03-10"), d("2026-03-05"))
        assertEquals(600.0, p.perMonthNeeded!!, 0.001)       // < 1 month left: not divided into fractions of a month
        assertTrue(p.perWeekNeeded!! <= 600.0 && p.perWeekNeeded!! > 0)
    }

    // ------------------------------------------------------------------ money habits
    @Test fun automaticEntriesDoNotCountAsLogging() {
        val r = listOf(tx("1", 10.0, "EXPENSE", "Food", "2026-12-28"), tx("2", 15000.0, "EXPENSE", "Rent", "2026-12-29", auto = true))
        val days = MoneyHabits.loggedDays(r, emptySet())
        assertEquals(setOf(d("2026-12-28")), days)
    }

    @Test fun noSpendNeedsAMarkAndNoTypedExpense() {
        val marks = setOf(d("2026-12-27"), d("2026-12-28"), d("2026-12-29"))
        val r = listOf(tx("1", 10.0, "EXPENSE", "Food", "2026-12-28"),               // typed expense cancels the mark
            tx("2", 999.0, "EXPENSE", "Rent", "2026-12-29", auto = true),              // generated rent does not
            tx("3", 500.0, "INCOME", "Salary", "2026-12-27"))
        assertEquals(setOf(d("2026-12-27"), d("2026-12-29")), MoneyHabits.noSpendDays(r, marks))
    }

    @Test fun streaksCountBackFromYesterdayWhileTodayIsOpen() {
        val days = setOf(d("2026-12-26"), d("2026-12-27"), d("2026-12-28"), d("2026-12-29"))
        assertEquals(4, MoneyHabits.currentStreak(days, d("2026-12-30")))                // today not done yet: streak alive
        assertEquals(5, MoneyHabits.currentStreak(days + d("2026-12-30"), d("2026-12-30")))
        assertEquals(0, MoneyHabits.currentStreak(days, d("2027-01-02")))               // two empty days: broken
    }

    @Test fun longestStreakFindsTheBestRun() {
        val days = setOf(d("2026-01-01"), d("2026-01-02"), d("2026-01-05"), d("2026-01-06"), d("2026-01-07"))
        assertEquals(3, MoneyHabits.longestStreak(days))
        assertEquals(0, MoneyHabits.longestStreak(emptySet()))
    }

    @Test fun statsSummary() {
        val today = d("2026-12-30")
        val marks = setOf(d("2026-12-29"), d("2026-12-30"))
        val s = MoneyHabits.stats(listOf(tx("1", 5.0, "EXPENSE", "Food", "2026-12-28")), marks, today)
        assertEquals(3, s.loggingCurrent); assertEquals(2, s.noSpendCurrent)
        assertEquals(2, s.noSpendThisMonth)
        assertTrue(s.loggedToday && s.noSpendToday)
        assertEquals(14, s.recent.size); assertEquals(today, s.recent.last().date)
    }

    // ------------------------------------------------------------------ reminders
    private val rent = BillLite("r1", "Rent", 15000.0, RecurringSpec(d("2025-01-05"), Frequency.MONTHLY), active = true, remind = true, isExpense = true)

    @Test fun billIsRemindedTheDayBefore() {
        val items = Reminders.compute(listOf(rent), emptyList(), d("2026-12-04"), 1)
        assertEquals(1, items.size)
        assertEquals(1, items[0].daysAway)
        assertEquals("bill:r1:2026-12-05", items[0].key)
        assertTrue(Reminders.compute(listOf(rent), emptyList(), d("2026-12-03"), 1).isEmpty())
    }

    @Test fun billWindowCanIncludeTodayAndKeyIsStable() {
        val a = Reminders.compute(listOf(rent), emptyList(), d("2026-12-05"), 1)
        assertEquals(0, a[0].daysAway)
        assertEquals(a[0].key, Reminders.compute(listOf(rent), emptyList(), d("2026-12-04"), 1)[0].key)   // same occurrence, same key
    }

    @Test fun inactiveMutedAndIncomeRulesAreNotReminded() {
        val list = listOf(rent.copy(id = "a", active = false), rent.copy(id = "b", remind = false), rent.copy(id = "c", isExpense = false))
        assertTrue(Reminders.compute(list, emptyList(), d("2026-12-04"), 1).isEmpty())
    }

    @Test fun debtsDueSoonAndOverdue() {
        val debts = listOf(
            DebtLite("d1", "Ravi", owe = true, remaining = 500.0, due = d("2026-12-31")),
            DebtLite("d2", "Asha", owe = false, remaining = 800.0, due = d("2026-12-20")),
            DebtLite("d3", "Settled", owe = true, remaining = 0.0, due = d("2026-12-20")),
            DebtLite("d4", "Later", owe = true, remaining = 10.0, due = d("2027-02-01"))
        )
        val items = Reminders.compute(emptyList(), debts, d("2026-12-30"), 1)
        assertEquals(listOf("Asha", "Ravi"), items.map { it.title })
        assertEquals(ReminderKind.DEBT_OVERDUE, items[0].kind)
        assertEquals("debt:d2:overdue:2026-12-30", items[0].key)
        assertEquals("debt:d1:due:2026-12-31", items[1].key)
    }

    @Test fun longerLeadTimeFindsMoreAndWeeklyBillsRepeat() {
        val weekly = rent.copy(id = "w", spec = RecurringSpec(d("2026-12-01"), Frequency.WEEKLY))
        assertEquals(2, Reminders.compute(listOf(weekly), emptyList(), d("2026-12-01"), 7).size)   // Dec 1 and Dec 8
    }

    @Test fun describeWordsTheNotification() {
        val item = Reminders.compute(listOf(rent), emptyList(), d("2026-12-04"), 1)[0]
        val (title, text) = Reminders.describe(item, false) { "Rs " + it.toLong() }
        assertEquals("Bill due tomorrow: Rent", title); assertEquals("Rs 15000", text)
        val od = Reminders.compute(emptyList(), listOf(DebtLite("x", "Asha", false, 800.0, d("2026-12-20"))), d("2026-12-30"), 1)[0]
        assertEquals("Overdue: Asha owes you", Reminders.describe(od, false) { "Rs " + it.toLong() }.first)
        assertNotNull(Reminders.LEAD_OPTIONS)
    }
}

// app/src/test/java/com/nerdants/financetracker/domain/finance/ReviewFixesTest.kt
package com.nerdants.financetracker.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

private fun d(s: String) = LocalDate.parse(s)

class CreditCardTest {
    @Test fun theLimitLeftIsNotMoneyYouHave() {
        assertEquals(36350.39, CreditCard.owed(50000.0, 13649.61), 0.0)
        val balance = CreditCard.openingBalance(36350.39, movement = 0.0)
        assertEquals(-36350.39, balance, 0.0)
        assertEquals(13649.61, CreditCard.available(50000.0, balance)!!, 0.0)
    }

    @Test fun entriesAlreadyOnTheCardAreNotCountedTwice() {
        val movement = -500.0                                  // one 500 purchase recorded in the app
        val opening = CreditCard.openingBalance(36350.39, movement)
        assertEquals(-36350.39, opening + movement, 0.001)     // the card owes what the bank says, today
    }

    @Test fun onlyAnOldCardWithoutALimitIsFlagged() {
        assertTrue(CreditCard.needsLimit(null, 13649.61))
        assertFalse(CreditCard.needsLimit(50000.0, 200.0))     // overpaid card with a known limit
        assertFalse(CreditCard.needsLimit(null, -10.0))
        assertNull(CreditCard.available(null, -10.0))
    }
}

class MarketDayRuleTest {
    private val jan = RecurringSpec(d("2027-01-22"), Frequency.DAILY)    // a Friday; Tue 26 Jan is a holiday
    private val to = d("2027-01-28")
    private fun days(s: RecurringSpec) = Recurrence.occurrencesIn(s, s.start, to).map { it.dayOfMonth }

    @Test fun everyDayMonToFriAndMarketDays() {
        assertEquals(listOf(22, 23, 24, 25, 26, 27, 28), days(jan))
        assertEquals(listOf(22, 25, 26, 27, 28), days(jan.copy(frequency = Frequency.WEEKDAYS)))
        assertEquals(listOf(22, 25, 27, 28), days(jan.copy(frequency = Frequency.WEEKDAYS, marketDays = true)))
    }

    @Test fun chosenDaysOnly() {
        val monThu = (1 shl (DayOfWeek.MONDAY.value - 1)) or (1 shl (DayOfWeek.THURSDAY.value - 1))
        assertEquals(listOf(25, 28), days(jan.copy(frequency = Frequency.CUSTOM_DAYS, daysMask = monThu)))
    }

    @Test fun aMonthlySipMovesToTheNextWorkingDayAndDoesNotDrift() {
        val sip = RecurringSpec(d("2027-01-16"), Frequency.MONTHLY, marketDays = true)           // Saturday
        assertEquals(listOf(d("2027-01-18"), d("2027-02-16"), d("2027-03-16")), Recurrence.due(sip, d("2027-03-31")))
        val holiday = RecurringSpec(d("2027-01-26"), Frequency.MONTHLY, marketDays = true)
        assertEquals(d("2027-01-27"), Recurrence.next(holiday))
    }

    @Test fun nothingIsAddedBeforeTheMovedDate() {
        val sip = RecurringSpec(d("2027-01-16"), Frequency.MONTHLY, marketDays = true)
        assertTrue(Recurrence.due(sip, d("2027-01-17")).isEmpty())
        assertEquals(1, Recurrence.due(sip, d("2027-01-18")).size)
    }

    @Test fun switchingToMarketDaysDoesNotAddTheSameMonthTwice() {
        val old = RecurringSpec(d("2027-01-16"), Frequency.MONTHLY, lastGenerated = d("2027-01-16"))
        val new = old.copy(marketDays = true)
        val saved = new.copy(lastGenerated = Recurrence.lastGeneratedAfterEdit(old, new, d("2027-01-16")))
        assertTrue(Recurrence.due(saved, d("2027-02-10")).isEmpty())
    }

    @Test fun changingTheDaysAddsNoPastEntries() {
        val old = RecurringSpec(d("2027-01-04"), Frequency.CUSTOM_DAYS, lastGenerated = d("2027-01-18"), daysMask = 1)
        val new = old.copy(daysMask = MON_TO_FRI)
        val saved = new.copy(lastGenerated = Recurrence.lastGeneratedAfterEdit(old, new, d("2027-01-21")))
        assertEquals(listOf(d("2027-01-21")), Recurrence.due(saved, d("2027-01-21")))
    }

    @Test fun theOfficialListHasTenWeekdayHolidays() {
        val closed = generateSequence(d("2027-01-01")) { it.plusDays(1) }.takeWhile { it.year == 2027 }
            .filter { it.dayOfWeek.value <= 5 && !MarketCalendar.isOpen(it) }.count()
        assertEquals(10, closed)
        assertFalse(MarketCalendar.hasHolidayList(2029))
    }
}

class EntryDraftsTest {
    @Test fun aHalfTypedEntrySurvivesAnEdit() {
        val s = EntryDrafts()
        s.change(EntryForm(amount = "45", category = "Food"))
        s.startEdit(EntryForm(amount = "5023", category = "EMI"))
        s.startEdit(EntryForm(amount = "17"))                  // another entry, without leaving the first edit
        s.endEdit()
        assertEquals(EntryForm(amount = "45", category = "Food"), s.form.value)
    }

    @Test fun addAfterALeftEditStartsEmpty() {
        val s = EntryDrafts()
        s.startEdit(EntryForm(amount = "5023")); s.endEdit()
        assertEquals(EntryForm(), s.form.value)
        s.endEdit()                                            // leaving the tab without an edit changes nothing
        assertEquals(EntryForm(), s.form.value)
    }

    private fun tx(id: String, acc: String, day: String, auto: Boolean = false) =
        TxRow(id, 1.0, "EXPENSE", "Food", "", d(day), acc, "", auto, false)

    @Test fun startsWithTheAccountUsedLast() {
        val rows = listOf(tx("1", "sbi", "2027-01-02"), tx("2", "sbi", "2027-01-02"), tx("3", "cash", "2027-01-01"), tx("4", "x", "2027-01-02", auto = true))
        val known = setOf("default", "sbi", "cash", "x")
        assertEquals("cash", startAccount("cash", rows, known, "default"))
        assertEquals("sbi", startAccount(null, rows, known, "default"))
        assertEquals("sbi", startAccount("deleted", rows, known, "default"))
        assertEquals("default", startAccount(null, emptyList(), known, "default"))
    }
}

class CategoryListTest {
    private val builtIn = listOf("Food", "Rent", "Savings", "Other")

    @Test fun hiddenBuiltInsDisappearAndOwnOnesAreAdded() =
        assertEquals(listOf("Rent", "Savings", "Other", "Meals"), visibleCategories(builtIn, listOf(CategoryEntry("Food", true), CategoryEntry("Meals"))))

    @Test fun aRenameThatOnlyChangesCapitalsWorks() =
        assertEquals(listOf("FOOD", "Rent", "Savings", "Other"), visibleCategories(builtIn, listOf(CategoryEntry("FOOD"))))

    @Test fun fixedCategoriesCannotBeHidden() =
        assertEquals(builtIn, visibleCategories(builtIn, listOf(CategoryEntry("Savings", true), CategoryEntry("Other", true))))
}

class NewGoalTest {
    private fun status(saved: Double, today: String) =
        Goals.progress(100000.0, saved, d("2026-12-31"), d("2028-01-01"), d(today)).status

    @Test fun aNewGoalIsNotBehindInItsFirstMonth() {
        assertEquals(GoalStatus.STARTING, status(0.0, "2027-01-02"))
        assertEquals(GoalStatus.BEHIND, status(0.0, "2027-02-15"))
        assertEquals(GoalStatus.ON_TRACK, status(90000.0, "2027-01-02"))
    }
}

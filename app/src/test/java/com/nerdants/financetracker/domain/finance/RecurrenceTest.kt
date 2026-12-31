// app/src/test/java/com/nerdants/financetracker/domain/finance/RecurrenceTest.kt   (NEW)
package com.nerdants.financetracker.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecurrenceTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun monthlyOn31stClampsButDoesNotDrift() {
        val start = d("2025-01-31")
        assertEquals(d("2025-02-28"), Frequency.MONTHLY.nth(start, 1))
        assertEquals(d("2025-03-31"), Frequency.MONTHLY.nth(start, 2))   // not Mar 28
        assertEquals(d("2025-04-30"), Frequency.MONTHLY.nth(start, 3))
        assertEquals(d("2026-02-28"), Frequency.MONTHLY.nth(start, 13))
    }

    @Test fun yearlyOnLeapDay() {
        val start = d("2024-02-29")
        assertEquals(d("2025-02-28"), Frequency.YEARLY.nth(start, 1))
        assertEquals(d("2028-02-29"), Frequency.YEARLY.nth(start, 4))
    }

    @Test fun quarterlyAndBiweekly() {
        assertEquals(d("2025-07-10"), Frequency.QUARTERLY.nth(d("2025-01-10"), 2))
        assertEquals(d("2025-01-29"), Frequency.BIWEEKLY.nth(d("2025-01-01"), 2))
    }

    @Test fun dueCatchesUpEveryMissedMonth() {
        val spec = RecurringSpec(d("2025-01-15"), Frequency.MONTHLY)
        assertEquals(listOf(d("2025-01-15"), d("2025-02-15"), d("2025-03-15")), Recurrence.due(spec, d("2025-03-20")))
    }

    @Test fun dueSkipsWhatWasAlreadyGenerated() {
        val spec = RecurringSpec(d("2025-01-15"), Frequency.MONTHLY, lastGenerated = d("2025-02-15"))
        assertEquals(listOf(d("2025-03-15")), Recurrence.due(spec, d("2025-03-20")))
        assertTrue(Recurrence.due(spec, d("2025-03-14")).isEmpty())
    }

    @Test fun dueIncludesTodayAndExcludesFuture() {
        val spec = RecurringSpec(d("2025-03-20"), Frequency.WEEKLY)
        assertEquals(listOf(d("2025-03-20")), Recurrence.due(spec, d("2025-03-20")))
        assertTrue(Recurrence.due(spec, d("2025-03-19")).isEmpty())
    }

    @Test fun futureStartGeneratesNothing() {
        assertTrue(Recurrence.due(RecurringSpec(d("2026-01-01"), Frequency.MONTHLY), d("2025-12-30")).isEmpty())
    }

    @Test fun endDateStopsGeneration() {
        val spec = RecurringSpec(d("2025-01-15"), Frequency.MONTHLY, end = d("2025-02-20"))
        assertEquals(listOf(d("2025-01-15"), d("2025-02-15")), Recurrence.due(spec, d("2025-08-01")))
        assertNull(Recurrence.next(spec.copy(lastGenerated = d("2025-02-15"))))
    }

    @Test fun veryOldRuleIsCappedToNewestEntries() {
        val spec = RecurringSpec(d("2015-01-01"), Frequency.WEEKLY)
        val due = Recurrence.due(spec, d("2026-12-30"))
        assertEquals(Recurrence.MAX_CATCH_UP, due.size)
        assertTrue(due.last() <= d("2026-12-30") && due.last().plusDays(7) > d("2026-12-30"))
    }

    @Test fun nextIsFirstUngeneratedOccurrence() {
        val spec = RecurringSpec(d("2025-01-15"), Frequency.MONTHLY)
        assertEquals(d("2025-01-15"), Recurrence.next(spec))
        assertEquals(d("2025-03-15"), Recurrence.next(spec.copy(lastGenerated = d("2025-02-15"))))
    }

    @Test fun occurrencesInWindow() {
        val spec = RecurringSpec(d("2025-01-01"), Frequency.WEEKLY)
        assertEquals(listOf(d("2025-01-08"), d("2025-01-15")), Recurrence.occurrencesIn(spec, d("2025-01-08"), d("2025-01-20")))
    }

    @Test fun transactionIdIsDeterministic() {
        assertEquals("rec_abc_20250315", Recurrence.transactionId("abc", d("2025-03-15")))
        assertEquals(Recurrence.transactionId("abc", d("2025-03-15")), Recurrence.transactionId("abc", d("2025-03-15")))
    }

    @Test fun frequencyParseFallsBackToMonthly() {
        assertEquals(Frequency.MONTHLY, Frequency.parse("nonsense"))
        assertEquals(Frequency.YEARLY, Frequency.parse("YEARLY"))
    }
}

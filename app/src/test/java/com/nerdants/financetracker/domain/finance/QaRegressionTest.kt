package com.nerdants.financetracker.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private fun d(s: String): LocalDate = LocalDate.parse(s)

/** Editing a recurring rule must never add its past entries a second time. */
class RecurringEditTest {
    private val today = d("2026-12-31")
    private val rent = RecurringSpec(d("2026-10-01"), Frequency.MONTHLY, lastGenerated = d("2026-12-01"))

    private fun dueAfterEdit(old: RecurringSpec, start: LocalDate, f: Frequency, on: LocalDate = today) =
        old.copy(start = start, frequency = f).let { new -> Recurrence.due(new.copy(lastGenerated = Recurrence.lastGeneratedAfterEdit(old, new, on)), on) }

    @Test fun changingTheFirstDateAddsNoPastEntries() =
        assertTrue(dueAfterEdit(rent, d("2026-10-05"), Frequency.MONTHLY).isEmpty())

    @Test fun changingTheFrequencyAddsNoPastEntries() =
        assertTrue(dueAfterEdit(rent, rent.start, Frequency.BIWEEKLY).isEmpty())

    @Test fun theNewScheduleContinuesInTheFuture() {
        val last = Recurrence.lastGeneratedAfterEdit(rent, rent.copy(start = d("2026-10-05")), today)
        assertEquals(d("2027-01-05"), Recurrence.next(RecurringSpec(d("2026-10-05"), Frequency.MONTHLY, lastGenerated = last)))
    }

    @Test fun anEntryDueTodayIsStillAdded() =
        assertEquals(listOf(today), dueAfterEdit(rent, today, Frequency.MONTHLY))

    @Test fun anEntryAlreadyAddedTodayIsNotAddedAgain() {
        val addedToday = RecurringSpec(today, Frequency.MONTHLY, lastGenerated = today)
        assertTrue(dueAfterEdit(addedToday, d("2026-10-31"), Frequency.MONTHLY).isEmpty())
    }

    @Test fun editingOnlyOtherFieldsKeepsMissedEntries() {
        val behind = rent.copy(lastGenerated = d("2026-10-01"))
        assertEquals(listOf(d("2026-11-01"), d("2026-12-01")), dueAfterEdit(behind, behind.start, behind.frequency))
    }

    @Test fun aRuleThatNeverAddedAnythingBehavesLikeANewRule() {
        val future = RecurringSpec(d("2027-02-01"), Frequency.MONTHLY)
        assertNull(Recurrence.lastGeneratedAfterEdit(future, future.copy(start = d("2026-11-01")), today))
        assertEquals(2, dueAfterEdit(future, d("2026-11-01"), Frequency.MONTHLY).size)
    }
}

class CsvImportRegressionTest {
    private fun isExpense(csv: String, invert: Boolean = false): List<Boolean> {
        val rows = CsvParser.parse(csv)
        return StatementImport.parseRows(rows, StatementImport.detectLayout(rows)!!, invert).rows.map { it.isExpense }
    }

    @Test fun aFileWithoutAHeaderKeepsItsFirstTransaction() {
        val rows = CsvParser.parse("01/12/2026,Swiggy,250\n15/12/2026,Uber,120\n20/12/2026,Netflix,649\n")
        assertNull(StatementImport.detectLayout(rows))
        val manual = Layout(StatementImport.NO_HEADER, rows[0], ColumnMap(date = 0, description = 1, amount = 2), DateOrder.DAY_FIRST, false)
        val res = StatementImport.parseRows(rows, manual)
        assertEquals(listOf("Swiggy", "Uber", "Netflix"), res.rows.map { it.description })
        assertEquals(listOf(1, 2, 3), res.rows.map { it.line })
    }

    @Test fun paymentInAnUnsignedBankFileIsAnExpense() =
        assertEquals(listOf(true, false), isExpense("Date,Description,Type,Amount\n13/12/2026,Paid to shop,Payment,500\n14/12/2026,Ravi,Received,20\n"))

    @Test fun paymentOnACardStatementPaysTheCardOff() {
        assertEquals(listOf(true, false), isExpense("Date,Description,Type,Amount\n13/12/2026,Shop,Sale,-500\n14/12/2026,Thank you,Payment,500\n"))
        assertEquals(listOf(true, false), isExpense("Date,Description,Type,Amount\n13/12/2026,Shop,Purchase,500\n14/12/2026,Thank you,Payment,500\n"))
    }

    @Test fun paymentFollowsTheSignWhenTheFileUsesSigns() =
        assertEquals(listOf(true, false), isExpense("Date,Description,Type,Amount\n13/12/2026,Shop,Payment,-500\n14/12/2026,Ravi,Payment,20\n"))
}

class CalendarDateTest {
    private val zones = listOf("Asia/Kolkata", "Asia/Dubai", "Europe/London", "America/New_York", "America/Los_Angeles", "Asia/Tokyo", "Pacific/Pago_Pago", "UTC")
    private val dates = listOf("2026-12-31", "2027-01-01", "2026-03-08", "2026-07-15", "2028-02-29").map(::d)

    @Test fun aSavedDateReadsBackUnchanged() = dates.forEach { assertEquals(it, CalendarDate.fromInstant(CalendarDate.toInstant(it))) }

    @Test fun entriesSavedByOlderVersionsKeepTheirDateWhereverTheyWereSaved() {
        for (z in zones) for (date in dates)
            assertEquals("$date saved in $z", date, CalendarDate.fromInstant(date.atStartOfDay(ZoneId.of(z)).toInstant()))
    }

    @Test fun newYearInIndiaIsNotMovedToTheOldYear() =
        assertEquals(d("2027-01-01"), CalendarDate.fromInstant(Instant.parse("2026-12-31T18:30:00Z")))
}

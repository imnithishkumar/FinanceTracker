// app/src/test/java/com/nerdants/financetracker/domain/finance/StatementImportTest.kt   (NEW)
package com.nerdants.financetracker.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The statements below are SYNTHETIC samples that imitate common layouts. They are not exports from a real bank. */
class StatementImportTest {
    private fun d(s: String) = LocalDate.parse(s)

    private val withdrawalDepositLayout = """
Account Statement,,,,,,
Account No: XXXX1234,,,,,,
,,,,,,
Date,Narration,Chq./Ref.No.,Value Dt,Withdrawal Amt.,Deposit Amt.,Closing Balance
01/04/25,"UPI-SWIGGY-ORDER 123, BLR",0000123,01/04/25,"1,250.00",,"48,750.00"
15/04/25,SALARY APRIL ACME LTD,0000124,15/04/25,,"1,00,000.00","1,48,750.00"
20/04/25,"RENT, APRIL",0000125,20/04/25,"25,000.00",,"1,23,750.00"
,Opening balance,,,,,
STATEMENT SUMMARY,,,,,,
""".trim()

    private fun parseAll(text: String, invert: Boolean = false): Pair<Layout, ParseResult> {
        val rows = CsvParser.parse(text)
        val layout = StatementImport.detectLayout(rows)
        assertNotNull(layout)
        return layout!! to StatementImport.parseRows(rows, layout, invert)
    }

    // ------------------------------------------------------------------ csv
    @Test fun csvHandlesQuotesCommasNewlinesAndBom() {
        val rows = CsvParser.parse("\uFEFFa,b\r\n\"x, y\",\"he said \"\"hi\"\"\"\r\n\r\n\"line1\nline2\",z\r\n")
        assertEquals(listOf(listOf("a", "b"), listOf("x, y", "he said \"hi\""), listOf("line1\nline2", "z")), rows)
    }

    @Test fun delimiterIsDetected() {
        assertEquals(';', CsvParser.detectDelimiter("Date;Desc;Amount\n01-01-2025;Tea;10,5\n"))
        assertEquals('\t', CsvParser.detectDelimiter("Date\tDesc\tAmount\n1\t2\t3\n"))
        assertEquals(',', CsvParser.detectDelimiter("\"a;b;c\",d\n\"e;f\",g\n"))     // semicolons inside quotes ignored
        assertEquals(',', CsvParser.detectDelimiter("nothing"))
    }

    // ------------------------------------------------------------------ layout + rows
    @Test fun withdrawalDepositStatementWithPreamble() {
        val (layout, res) = parseAll(withdrawalDepositLayout)
        assertEquals(3, layout.headerRow)
        assertEquals(DateOrder.DAY_FIRST, layout.dateOrder)
        assertEquals(3, res.rows.size)
        assertTrue(res.errors.isEmpty())
        assertEquals(ParsedRow(5, d("2025-04-01"), 1250.0, true, "UPI-SWIGGY-ORDER 123, BLR"), res.rows[0])
        assertEquals(100000.0, res.rows[1].amount, 0.001); assertFalse(res.rows[1].isExpense)
        assertEquals("RENT, APRIL", res.rows[2].description)
    }

    @Test fun valueDateIsNotPreferredOverTransactionDate() {
        val map = StatementImport.mapColumns(listOf("Value Date", "Txn Date", "Description", "Amount"))
        assertEquals(1, map.date)
    }

    @Test fun signedAmountColumn() {
        val (layout, res) = parseAll("Date,Description,Amount\n2025-01-05,Coffee,-120.50\n2025-01-06,Refund,300\n2025-01-07,Zero,0\n")
        assertEquals(DateOrder.DAY_FIRST, layout.dateOrder)
        assertEquals(2, res.rows.size)
        assertTrue(res.rows[0].isExpense); assertEquals(120.5, res.rows[0].amount, 0.001)
        assertFalse(res.rows[1].isExpense)
    }

    @Test fun invertSignForCreditCardStatements() {
        val (_, res) = parseAll("Date,Description,Amount\n2025-01-05,Amazon,2500\n2025-01-09,Payment received,-2500\n", invert = true)
        assertTrue(res.rows[0].isExpense); assertFalse(res.rows[1].isExpense)
    }

    @Test fun drCrSuffixAndTypeColumn() {
        val (_, a) = parseAll("Date,Narration,Amount\n05-Jan-2025,Shop,\"1,000.00 Dr\"\n06-Jan-2025,Pay,\"2,000.00 Cr\"\n")
        assertEquals(listOf(true, false), a.rows.map { it.isExpense })
        val (_, b) = parseAll("Date,Details,Amount,Type\n2025-01-05,A,100,Debit\n2025-01-06,B,200,CR\n2025-01-07,C,300,D\n")
        assertEquals(listOf(true, false, true), b.rows.map { it.isExpense })
    }

    @Test fun semicolonFileWithQuotedMultilineDescription() {
        val (_, res) = parseAll("Date;Description;Debit;Credit\n05.01.2025;\"Line one\nline two\";12,5;\n")
        // "12,5" is a European decimal, which is NOT supported: it must be reported, not silently mis-read as 125
        assertTrue(res.rows.isEmpty())
        assertEquals(1, res.errors.size)
    }

    @Test fun unreadableDatesAreReportedButFootersAreSkipped() {
        val (_, res) = parseAll("Date,Description,Amount\n2025-01-05,Ok,-10\n31/02/2025,Bad date,-20\n,Total,-30\nClosing balance,,\n")
        assertEquals(1, res.rows.size)
        assertEquals(1, res.errors.size)
        assertEquals(3, res.errors[0].line)
    }

    @Test fun bothDebitAndCreditIsAnError() {
        val (_, res) = parseAll("Date,Description,Debit,Credit\n2025-01-05,Odd,10,20\n")
        assertTrue(res.rows.isEmpty()); assertEquals(1, res.errors.size)
    }

    @Test fun noRecognisableHeaderGivesNull() {
        assertNull(StatementImport.detectLayout(CsvParser.parse("foo,bar\n1,2\n")))
    }

    // ------------------------------------------------------------------ dates
    @Test fun dateOrderDetection() {
        assertEquals(DateOrder.DAY_FIRST to false, StatementImport.detectDateOrder(listOf("25/12/2025", "01/02/2025")))
        assertEquals(DateOrder.MONTH_FIRST to false, StatementImport.detectDateOrder(listOf("12/25/2025", "01/02/2025")))
        assertEquals(DateOrder.DAY_FIRST to true, StatementImport.detectDateOrder(listOf("01/02/2025", "03/04/2025")))   // ambiguous: default + warn
        assertEquals(DateOrder.DAY_FIRST to false, StatementImport.detectDateOrder(listOf("2025-01-02", "5 Jan 2025")))
    }

    @Test fun dateFormats() {
        val o = DateOrder.DAY_FIRST
        assertEquals(d("2025-01-05"), StatementImport.parseDate("5-Jan-2025", o))
        assertEquals(d("2025-01-05"), StatementImport.parseDate("05 January 25", o))
        assertEquals(d("2025-01-05"), StatementImport.parseDate("Jan 5, 2025", o))
        assertEquals(d("2025-01-05"), StatementImport.parseDate("2025-01-05 10:22:33", o))
        assertEquals(d("2025-01-05"), StatementImport.parseDate("2025/1/5", o))
        assertEquals(d("2025-01-13"), StatementImport.parseDate("01/13/2025", DateOrder.MONTH_FIRST))
        assertEquals(d("2025-02-01"), StatementImport.parseDate("01/02/2025", DateOrder.DAY_FIRST))
        assertEquals(d("1999-12-31"), StatementImport.parseDate("31/12/99", o))
        assertNull(StatementImport.parseDate("31/02/2025", o)); assertNull(StatementImport.parseDate("hello", o)); assertNull(StatementImport.parseDate("", o))
    }

    // ------------------------------------------------------------------ amounts
    @Test fun amountFormats() {
        assertEquals(StatementImport.Amt(123456.78, true, null), StatementImport.parseAmount("(1,23,456.78)"))
        assertEquals(StatementImport.Amt(500.0, false, null), StatementImport.parseAmount("₹ 500"))
        assertEquals(StatementImport.Amt(1000.5, false, null), StatementImport.parseAmount("Rs. 1,000.50"))
        assertEquals(StatementImport.Amt(75.0, true, null), StatementImport.parseAmount("−75"))
        assertEquals(StatementImport.Amt(10.0, false, 'D'), StatementImport.parseAmount("10.00 Dr"))
        assertEquals(StatementImport.Amt(10.0, false, 'C'), StatementImport.parseAmount("Cr 10"))
        assertNull(StatementImport.parseAmount("abc")); assertNull(StatementImport.parseAmount("1.2.3")); assertNull(StatementImport.parseAmount(""))
        assertNull(StatementImport.parseAmount("12,5x"))
    }

    // ------------------------------------------------------------------ categories
    @Test fun categorizeMatchesWholeWords() {
        assertEquals("Food", StatementImport.categorize("UPI/123/SWIGGY/ORDER", true))
        assertEquals("Transport", StatementImport.categorize("OLA CABS", true))
        assertEquals("Other", StatementImport.categorize("COCA COLA STORE", true))      // "ola" inside "cola" must not match
        assertEquals("Utilities", StatementImport.categorize("Water Bill BWSSB", true))   // multi-word keyword
        assertEquals("Salary", StatementImport.categorize("SALARY APR", false))
        assertEquals("Other", StatementImport.categorize("SALARY APR", true))             // an expense is never "Salary"
        assertEquals("Other", StatementImport.categorize("SWIGGY REFUND", false))         // income rows only use income categories
    }

    // ------------------------------------------------------------------ ids and duplicates
    @Test fun idsAreStableAndIdenticalRowsStayDistinct() {
        val (_, res) = parseAll("Date,Description,Amount\n2025-01-05,Coffee,-50\n2025-01-05,Coffee,-50\n2025-01-06,Tea,-20\n")
        val a = StatementImport.candidates(res.rows, "acc1", emptyList())
        val b = StatementImport.candidates(res.rows, "acc1", emptyList())
        assertEquals(a.map { it.id }, b.map { it.id })
        assertEquals(3, a.map { it.id }.toSet().size)
        assertTrue(a.all { Regex("^imp_[0-9a-f]{16}$").matches(it.id) })
        assertTrue(StatementImport.candidates(res.rows, "acc2", emptyList()).map { it.id }.intersect(a.map { it.id }.toSet()).isEmpty())
    }

    @Test fun reImportingTheSameFileIsRecognised() {
        val (_, res) = parseAll("Date,Description,Amount\n2025-01-05,Coffee,-50\n2025-01-06,Tea,-20\n")
        val first = StatementImport.candidates(res.rows, "acc1", emptyList())
        val existing = first.map { TxRow(it.id, it.row.amount, "EXPENSE", it.category, it.row.description, it.row.date) }
        val second = StatementImport.candidates(res.rows, "acc1", existing)
        assertTrue(second.all { it.alreadyImported })
        assertTrue(first.none { it.alreadyImported })
    }

    @Test fun handTypedEntryWithSameDayAmountIsFlaggedAsPossibleDuplicate() {
        val (_, res) = parseAll("Date,Description,Amount\n2025-01-05,Coffee,-50\n2025-01-06,Tea,-20\n")
        val manual = listOf(TxRow("m1", 50.0, "EXPENSE", "Food", "coffee", d("2025-01-05")))
        val c = StatementImport.candidates(res.rows, "acc1", manual)
        assertTrue(c[0].possibleDuplicate); assertFalse(c[1].possibleDuplicate)
        assertFalse(c[0].alreadyImported)
    }

    @Test fun categoriesAreAssignedToCandidates() {
        val (_, res) = parseAll(withdrawalDepositLayout)
        val c = StatementImport.candidates(res.rows, "acc", emptyList())
        assertEquals(listOf("Food", "Salary", "Rent"), c.map { it.category })
    }
}

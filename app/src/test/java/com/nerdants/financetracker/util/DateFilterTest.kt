package com.nerdants.financetracker.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DateFilterTest {
    private val today = LocalDate.of(2027, 1, 15)
    private fun DateFilter.has(s: String) = contains(LocalDate.parse(s), today)

    @Test fun thisMonthIncludesItsFirstAndLastDayOnly() {
        val f = DateFilter(RangePreset.THIS_MONTH)
        assertEquals(listOf(false, true, true, false), listOf("2026-12-31", "2027-01-01", "2027-01-31", "2027-02-01").map { f.has(it) })
    }

    @Test fun lastMonthCrossesTheYear() {
        val f = DateFilter(RangePreset.LAST_MONTH)
        assertEquals(listOf(false, true, true, false), listOf("2026-11-30", "2026-12-01", "2026-12-31", "2027-01-01").map { f.has(it) })
    }

    @Test fun customRangeIncludesBothEnds() {
        val f = DateFilter(RangePreset.CUSTOM, LocalDate.of(2027, 1, 3), LocalDate.of(2027, 1, 5))
        assertEquals(listOf(false, true, true, false), listOf("2027-01-02", "2027-01-03", "2027-01-05", "2027-01-06").map { f.has(it) })
    }
}

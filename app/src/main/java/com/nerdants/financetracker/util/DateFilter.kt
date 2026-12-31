// app/src/main/java/com/example/financetracker/util/DateFilter.kt
package com.nerdants.financetracker.util

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

enum class RangePreset(val label: String) {
    THIS_MONTH("This month"), LAST_MONTH("Last month"), CUSTOM("Custom")
}

data class DateFilter(
    val preset: RangePreset = RangePreset.THIS_MONTH,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null
) {
    /** Inclusive start and end dates. */
    fun dates(today: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> = when (preset) {
        RangePreset.THIS_MONTH -> YearMonth.from(today).let { it.atDay(1) to it.atEndOfMonth() }
        RangePreset.LAST_MONTH -> YearMonth.from(today).minusMonths(1).let { it.atDay(1) to it.atEndOfMonth() }
        RangePreset.CUSTOM -> (customStart ?: today) to (customEnd ?: customStart ?: today)
    }

    /** Is [date] inside the range (both ends included)? */
    fun contains(date: LocalDate, today: LocalDate = LocalDate.now()): Boolean {
        val (s, e) = dates(today)
        return !date.isBefore(s) && !date.isAfter(e)
    }

    fun label(): String {
        val (s, e) = dates()
        val f = DateTimeFormatter.ofPattern("d MMM yyyy")
        return "${s.format(f)} – ${e.format(f)}"
    }
}

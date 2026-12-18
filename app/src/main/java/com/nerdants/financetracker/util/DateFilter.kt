// app/src/main/java/com/example/financetracker/util/DateFilter.kt
package com.nerdants.financetracker.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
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

    /** [start, end) as instants in the device time zone. */
    fun bounds(zone: ZoneId = ZoneId.systemDefault()): Pair<Instant, Instant> {
        val (s, e) = dates()
        return s.atStartOfDay(zone).toInstant() to e.plusDays(1).atStartOfDay(zone).toInstant()
    }

    fun label(): String {
        val (s, e) = dates()
        val f = DateTimeFormatter.ofPattern("d MMM yyyy")
        return "${s.format(f)} – ${e.format(f)}"
    }
}

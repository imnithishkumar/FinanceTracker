// app/src/main/java/com/nerdants/financetracker/domain/finance/MarketCalendar.kt   (pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Days on which Indian stock markets are open, for SIPs and other market-day debits.
 * Source: NSE circular CMTR78111 (trading holidays 2027; holidays on a weekend are not listed).
 * NSE publishes the next year's list in December: add it here. Years without a list only skip Saturdays and Sundays.
 */
object MarketCalendar {
    private val HOLIDAYS: Set<LocalDate> = listOf(
        "2027-01-26", "2027-03-10", "2027-03-22", "2027-03-26", "2027-04-14",
        "2027-04-15", "2027-04-19", "2027-05-17", "2027-06-16", "2027-10-29"
    ).map(LocalDate::parse).toSet()

    fun hasHolidayList(year: Int): Boolean = HOLIDAYS.any { it.year == year }

    fun isOpen(d: LocalDate): Boolean =
        d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY && d !in HOLIDAYS

    /** [d] itself when the market is open, otherwise the next open day. */
    fun onOrAfter(d: LocalDate): LocalDate = generateSequence(d) { it.plusDays(1) }.first(::isOpen)
}

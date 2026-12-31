// app/src/main/java/com/nerdants/financetracker/domain/finance/CalendarDate.kt   (pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Entries have a calendar date, not a moment in time, but Firestore stores them as timestamps.
 * Written as midnight UTC and read back as the NEAREST midnight UTC, so the phone's time zone never matters.
 *
 * Older versions wrote midnight in the phone's own time zone. For any zone from UTC-11 to UTC+12 that moment is
 * nearest to midnight UTC of the same calendar date, so existing entries read correctly without a migration.
 */
object CalendarDate {
    private val HALF_DAY: Duration = Duration.ofHours(12)

    fun toInstant(date: LocalDate): Instant = date.atStartOfDay(ZoneOffset.UTC).toInstant()

    fun fromInstant(instant: Instant): LocalDate = instant.plus(HALF_DAY).atZone(ZoneOffset.UTC).toLocalDate()
}

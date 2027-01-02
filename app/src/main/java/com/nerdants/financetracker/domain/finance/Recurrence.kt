// app/src/main/java/com/nerdants/financetracker/domain/finance/Recurrence.kt   (NEW, pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.LocalDate

/** Monday to Friday as a day mask: bit 0 = Monday ... bit 6 = Sunday. */
const val MON_TO_FRI = 0b0011111

enum class Frequency(val label: String, private val months: Int, private val days: Int) {
    DAILY("Every day", 0, 1),
    WEEKDAYS("Monday to Friday", 0, 1),
    CUSTOM_DAYS("Chosen days of the week", 0, 1),
    WEEKLY("Weekly", 0, 7),
    BIWEEKLY("Every 2 weeks", 0, 14),
    MONTHLY("Monthly", 1, 0),
    QUARTERLY("Every 3 months", 3, 0),
    YEARLY("Yearly", 12, 0);

    /**
     * The n-th occurrence (0 = the start date), always counted from the START date, never from the previous
     * occurrence. That keeps "the 31st" correct: Jan 31, Feb 28, Mar 31 (not Mar 28).
     */
    fun nth(start: LocalDate, n: Long): LocalDate =
        if (months > 0) start.plusMonths(months * n) else start.plusDays(days * n)

    /** Repeats by day, so a closed day is skipped. The others happen once per period, so a closed day is moved. */
    val isDaily: Boolean get() = this == DAILY || this == WEEKDAYS || this == CUSTOM_DAYS

    companion object {
        fun parse(s: String): Frequency = entries.firstOrNull { it.name == s } ?: MONTHLY
    }
}

data class RecurringSpec(
    val start: LocalDate,
    val frequency: Frequency,
    val end: LocalDate? = null,              // last date an entry may be generated (inclusive)
    val lastGenerated: LocalDate? = null,    // newest occurrence already turned into a transaction
    val daysMask: Int = MON_TO_FRI,          // only used by CUSTOM_DAYS
    /** Only on market working days: daily rules skip closed days, the others move to the next working day. */
    val marketDays: Boolean = false
) {
    /** All dates of the rule, oldest first. */
    internal fun dates(): Sequence<LocalDate> {
        val mask = when (frequency) { Frequency.WEEKDAYS -> MON_TO_FRI; Frequency.CUSTOM_DAYS -> daysMask; else -> ALL_DAYS }
        return (0L until MAX_STEPS).asSequence().map { frequency.nth(start, it) }.mapNotNull { d ->
            when {
                !frequency.isDaily -> if (marketDays) MarketCalendar.onOrAfter(d) else d
                (mask shr (d.dayOfWeek.value - 1)) and 1 == 0 -> null
                marketDays && !MarketCalendar.isOpen(d) -> null
                else -> d
            }
        }
    }

    private companion object {
        const val ALL_DAYS = 0b1111111
        const val MAX_STEPS = 20_000L
    }
}

object Recurrence {
    /** Safety valve: a rule that starts years ago adds at most this many past entries in one run. */
    const val MAX_CATCH_UP = 366

    /**
     * Occurrences that should exist by [today] but have not been generated yet:
     * after [RecurringSpec.lastGenerated], on/after the start date, on/before the end date.
     * Missed runs (app not opened for months) are caught up. If more than [MAX_CATCH_UP] are due, only the newest are kept.
     */
    fun due(spec: RecurringSpec, today: LocalDate): List<LocalDate> {
        val limit = spec.end?.let { if (it.isBefore(today)) it else today } ?: today
        val out = spec.dates().takeWhile { !it.isAfter(limit) }
            .filter { spec.lastGenerated == null || it.isAfter(spec.lastGenerated) }.toList()
        return if (out.size > MAX_CATCH_UP) out.takeLast(MAX_CATCH_UP) else out
    }

    /** First occurrence after [RecurringSpec.lastGenerated] (or the start date), null once the end date has passed. */
    fun next(spec: RecurringSpec): LocalDate? =
        spec.dates().firstOrNull { spec.lastGenerated == null || it.isAfter(spec.lastGenerated) }
            ?.takeIf { spec.end == null || !it.isAfter(spec.end) }

    /** All occurrences within [from, to] regardless of what was generated (used for reminders and previews). */
    fun occurrencesIn(spec: RecurringSpec, from: LocalDate, to: LocalDate): List<LocalDate> {
        val limit = if (spec.end != null && spec.end.isBefore(to)) spec.end else to
        return spec.dates().takeWhile { !it.isAfter(limit) }.filter { !it.isBefore(from) }.toList()
    }

    /**
     * What to store as "last generated" when the user edits a rule.
     * Changing the start date, frequency or days re-bases the schedule. A rule that already added entries keeps them, so
     * the new schedule may only add entries from [today] on: catching up the past again would count it twice.
     */
    fun lastGeneratedAfterEdit(old: RecurringSpec, new: RecurringSpec, today: LocalDate): LocalDate? {
        val last = old.lastGenerated ?: return null            // nothing added yet: behaves like a new rule
        val sameSchedule = old.start == new.start && old.frequency == new.frequency &&
            (new.frequency != Frequency.CUSTOM_DAYS || old.daysMask == new.daysMask)
        return when {
            !sameSchedule -> maxOf(last, today.minusDays(1))
            // The entry of a Saturday would come back as Monday's entry: count it as done.
            new.marketDays && !old.marketDays && !new.frequency.isDaily -> MarketCalendar.onOrAfter(last)
            else -> last
        }
    }

    /** Deterministic transaction id: generating the same occurrence twice (two phones, a retry) overwrites, never duplicates. */
    fun transactionId(ruleId: String, date: LocalDate): String =
        "rec_${ruleId}_${date.toString().replace("-", "")}"
}

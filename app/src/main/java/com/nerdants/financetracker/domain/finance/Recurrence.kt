// app/src/main/java/com/nerdants/financetracker/domain/finance/Recurrence.kt   (NEW, pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.LocalDate

enum class Frequency(val label: String, private val months: Int, private val days: Int) {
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

    companion object {
        fun parse(s: String): Frequency = entries.firstOrNull { it.name == s } ?: MONTHLY
    }
}

data class RecurringSpec(
    val start: LocalDate,
    val frequency: Frequency,
    val end: LocalDate? = null,              // last date an entry may be generated (inclusive)
    val lastGenerated: LocalDate? = null     // newest occurrence already turned into a transaction
)

object Recurrence {
    /** Safety valve: a rule that starts years ago adds at most this many past entries in one run. */
    const val MAX_CATCH_UP = 366
    private const val MAX_STEPS = 20_000L

    /**
     * Occurrences that should exist by [today] but have not been generated yet:
     * after [RecurringSpec.lastGenerated], on/after the start date, on/before the end date.
     * Missed runs (app not opened for months) are caught up. If more than [MAX_CATCH_UP] are due, only the newest are kept.
     */
    fun due(spec: RecurringSpec, today: LocalDate): List<LocalDate> {
        val limit = spec.end?.let { if (it.isBefore(today)) it else today } ?: today
        val out = ArrayList<LocalDate>()
        var n = 0L
        while (n < MAX_STEPS) {
            val d = spec.frequency.nth(spec.start, n)
            if (d.isAfter(limit)) break
            if (spec.lastGenerated == null || d.isAfter(spec.lastGenerated)) out += d
            n++
        }
        return if (out.size > MAX_CATCH_UP) out.takeLast(MAX_CATCH_UP) else out
    }

    /** First occurrence after [RecurringSpec.lastGenerated] (or the start date), null once the end date has passed. */
    fun next(spec: RecurringSpec): LocalDate? {
        var n = 0L
        while (n < MAX_STEPS) {
            val d = spec.frequency.nth(spec.start, n)
            if (spec.end != null && d.isAfter(spec.end)) return null
            if (spec.lastGenerated == null || d.isAfter(spec.lastGenerated)) return d
            n++
        }
        return null
    }

    /** All occurrences within [from, to] regardless of what was generated (used for reminders and previews). */
    fun occurrencesIn(spec: RecurringSpec, from: LocalDate, to: LocalDate): List<LocalDate> {
        val out = ArrayList<LocalDate>()
        var n = 0L
        while (n < MAX_STEPS) {
            val d = spec.frequency.nth(spec.start, n)
            if (d.isAfter(to) || (spec.end != null && d.isAfter(spec.end))) break
            if (!d.isBefore(from)) out += d
            n++
        }
        return out
    }

    /**
     * What to store as "last generated" when the user edits a rule.
     * Changing the start date or frequency re-bases the schedule. A rule that already added entries keeps them, so
     * the new schedule may only add entries from [today] on: catching up the past again would count it twice.
     */
    fun lastGeneratedAfterEdit(old: RecurringSpec, newStart: LocalDate, newFrequency: Frequency, today: LocalDate): LocalDate? {
        val last = old.lastGenerated ?: return null            // nothing added yet: behaves like a new rule
        if (old.start == newStart && old.frequency == newFrequency) return last
        return maxOf(last, today.minusDays(1))
    }

    /** Deterministic transaction id: generating the same occurrence twice (two phones, a retry) overwrites, never duplicates. */
    fun transactionId(ruleId: String, date: LocalDate): String =
        "rec_${ruleId}_${date.toString().replace("-", "")}"
}

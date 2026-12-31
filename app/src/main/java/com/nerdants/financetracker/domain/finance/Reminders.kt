// app/src/main/java/com/nerdants/financetracker/domain/finance/Reminders.kt   (NEW, pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ReminderKind { BILL, DEBT_DUE, DEBT_OVERDUE }

/**
 * [key] is the de-duplication key: a reminder with the same key is shown at most once.
 * Bills and debt due dates are keyed by their DUE DATE, so one occurrence is announced once, however many times the check runs.
 */
data class ReminderItem(
    val key: String, val kind: ReminderKind, val title: String,
    val amount: Double, val dueDate: LocalDate, val daysAway: Int
)

data class BillLite(
    val id: String, val title: String, val amount: Double, val spec: RecurringSpec,
    val active: Boolean, val remind: Boolean, val isExpense: Boolean
)

data class DebtLite(val id: String, val counterparty: String, val owe: Boolean, val remaining: Double, val due: LocalDate)

object Reminders {
    /** Lead times the user can choose in Settings. */
    val LEAD_OPTIONS = listOf(0, 1, 2, 3, 7)

    /**
     * Everything that deserves a notification right now.
     * - recurring EXPENSE rules (active, "remind" on): occurrences from today to today + [leadDays]
     * - unsettled debts due in that window, and unsettled debts already overdue
     */
    fun compute(bills: List<BillLite>, debts: List<DebtLite>, today: LocalDate, leadDays: Int): List<ReminderItem> {
        val lead = leadDays.coerceIn(0, 30)
        val horizon = today.plusDays(lead.toLong())
        val out = ArrayList<ReminderItem>()
        for (b in bills) {
            if (!b.active || !b.remind || !b.isExpense) continue
            for (d in Recurrence.occurrencesIn(b.spec, today, horizon)) {
                out += ReminderItem(
                    "bill:${b.id}:$d", ReminderKind.BILL, b.title, b.amount, d,
                    ChronoUnit.DAYS.between(today, d).toInt()
                )
            }
        }
        for (d in debts) {
            if (d.remaining <= 0.005) continue
            val days = ChronoUnit.DAYS.between(today, d.due).toInt()
            when {
                days < 0 -> out += ReminderItem("debt:${d.id}:overdue:$today", ReminderKind.DEBT_OVERDUE, d.counterparty, d.remaining, d.due, days)
                days <= lead -> out += ReminderItem("debt:${d.id}:due:${d.due}", ReminderKind.DEBT_DUE, d.counterparty, d.remaining, d.due, days)
            }
        }
        return out.sortedWith(compareBy({ it.dueDate }, { it.kind.ordinal }, { it.title.lowercase() }))
    }

    private fun whenText(days: Int) = when (days) {
        0 -> "today"; 1 -> "tomorrow"; else -> "in $days days"
    }

    /** (title, text) for the notification. [owe] is only used for debts and is looked up by the caller's map. */
    fun describe(item: ReminderItem, owe: Boolean, money: (Double) -> String): Pair<String, String> = when (item.kind) {
        ReminderKind.BILL -> "Bill due ${whenText(item.daysAway)}: ${item.title}" to money(item.amount)
        ReminderKind.DEBT_DUE ->
            (if (owe) "Payment due ${whenText(item.daysAway)}: you owe ${item.title}" else "Due ${whenText(item.daysAway)}: ${item.title} owes you") to money(item.amount)
        ReminderKind.DEBT_OVERDUE ->
            (if (owe) "Overdue: you owe ${item.title}" else "Overdue: ${item.title} owes you") to "${money(item.amount)} was due ${-item.daysAway} day(s) ago"
    }
}

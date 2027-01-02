// app/src/main/java/com/nerdants/financetracker/domain/finance/Goals.kt   (NEW, pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class GoalStatus(val label: String) {
    ACHIEVED("Achieved"), ON_TRACK("On track"), BEHIND("Behind"), MISSED("Deadline passed"), OPEN("No deadline"), STARTING("Just started")
}

data class GoalProgress(
    val saved: Double, val target: Double, val remaining: Double,
    val fraction: Float,                  // 0..1, for the progress bar
    val status: GoalStatus,
    val daysLeft: Long?,                  // null when there is no deadline
    val perMonthNeeded: Double?,          // null when achieved or no deadline
    val perWeekNeeded: Double?,
    val expectedByNow: Double?            // straight-line plan between createdOn and the deadline
)

object Goals {
    /** A new goal is not called "Behind" in its first month (or first quarter, for a short goal). */
    private const val GRACE_DAYS = 30L

    /**
     * Money tagged to a goal: tagged EXPENSE = money put in, tagged INCOME = money taken back out. Never below zero.
     * (Saving is an outflow from the account in this app, so it is recorded as an expense in the "Savings" category.)
     */
    fun saved(rows: List<TxRow>, goalId: String): Double {
        val tagged = rows.filter { it.goalId == goalId }
        val net = tagged.filter { it.isExpense }.sumOf { it.amount } - tagged.filter { it.isIncome }.sumOf { it.amount }
        return net.coerceAtLeast(0.0)
    }

    fun progress(target: Double, saved: Double, createdOn: LocalDate, deadline: LocalDate?, today: LocalDate): GoalProgress {
        val remaining = (target - saved).coerceAtLeast(0.0)
        val fraction = if (target <= 0) 0f else (saved / target).coerceIn(0.0, 1.0).toFloat()
        val achieved = remaining <= 0.005
        val daysLeft = deadline?.let { ChronoUnit.DAYS.between(today, it) }
        val expected = deadline?.let {
            val total = ChronoUnit.DAYS.between(createdOn, it).coerceAtLeast(1)
            val elapsed = ChronoUnit.DAYS.between(createdOn, today).coerceIn(0, total)
            target * elapsed / total
        }
        val status = when {
            achieved -> GoalStatus.ACHIEVED
            deadline == null -> GoalStatus.OPEN
            daysLeft!! < 0 -> GoalStatus.MISSED
            saved + 0.005 >= expected!! -> GoalStatus.ON_TRACK
            inGrace(createdOn, deadline, today) -> GoalStatus.STARTING
            else -> GoalStatus.BEHIND
        }
        val canPlan = !achieved && daysLeft != null && daysLeft >= 0
        return GoalProgress(
            saved = saved, target = target, remaining = remaining, fraction = fraction, status = status, daysLeft = daysLeft,
            perMonthNeeded = if (canPlan) remaining / (daysLeft!! / 30.4375).coerceAtLeast(1.0) else null,
            perWeekNeeded = if (canPlan) remaining / (daysLeft!! / 7.0).coerceAtLeast(1.0) else null,
            expectedByNow = expected
        )
    }

    private fun inGrace(createdOn: LocalDate, deadline: LocalDate, today: LocalDate): Boolean {
        val total = ChronoUnit.DAYS.between(createdOn, deadline)
        return ChronoUnit.DAYS.between(createdOn, today) <= minOf(GRACE_DAYS, total / 4)
    }
}

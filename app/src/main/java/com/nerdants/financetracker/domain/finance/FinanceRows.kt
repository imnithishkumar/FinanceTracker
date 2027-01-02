// app/src/main/java/com/nerdants/financetracker/domain/finance/FinanceRows.kt   (NEW, pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.LocalDate

/** Plain, framework-free view of a transaction. All the new finance logic works on this, so it is unit-testable on the JVM. */
data class TxRow(
    val id: String,
    val amount: Double,
    val type: String,                 // INCOME / EXPENSE / DEBT_IN / DEBT_OUT / TRANSFER
    val category: String,
    val note: String,
    val date: LocalDate,
    val accountId: String = "default",
    val goalId: String = "",
    /** Created by a recurring rule or a CSV import, not typed by the user. Does not count as "logging". */
    val automatic: Boolean = false,
    val debtLinked: Boolean = false,
    /** Card bill payments only: the card that is paid. */
    val toAccountId: String = ""
) {
    val isIncome: Boolean get() = type == "INCOME"
    val isExpense: Boolean get() = type == "EXPENSE"
    val isTransfer: Boolean get() = type == "TRANSFER"
    /** Put into a savings goal (EXPENSE) or taken back out (INCOME): still your money, so neither spending nor earnings. */
    val isGoalMove: Boolean get() = goalId.isNotBlank() && (isExpense || isIncome)
    val isSpending: Boolean get() = isExpense && !isGoalMove
    val isEarning: Boolean get() = isIncome && !isGoalMove
}

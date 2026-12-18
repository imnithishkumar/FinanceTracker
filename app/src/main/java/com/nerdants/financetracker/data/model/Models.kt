// app/src/main/java/com/example/financetracker/data/model/Models.kt
package com.nerdants.financetracker.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

enum class TxType { INCOME, EXPENSE }

/** users/{uid}/transactions/{id} */
data class Transaction(
    @DocumentId val id: String = "",
    val amount: Double = 0.0,
    val type: String = TxType.EXPENSE.name,
    val category: String = "",
    val date: Timestamp = Timestamp.now(),
    val note: String = ""
)

val Transaction.isExpense: Boolean get() = type == TxType.EXPENSE.name
val Transaction.isIncome: Boolean get() = type == TxType.INCOME.name

/** users/{uid}/budgets/{id}. category == "" means the overall (all categories) budget. */
data class Budget(
    @DocumentId val id: String = "",
    val category: String = "",
    val limit: Double = 0.0
)

/** Derived (never stored). */
data class BudgetStatus(val id: String, val label: String, val limit: Double, val spent: Double) {
    val exceeded: Boolean get() = spent > limit
    val fraction: Float get() = if (limit <= 0) 0f else (spent / limit).toFloat()
}

data class CategorySpend(val category: String, val amount: Double)

data class Totals(val income: Double = 0.0, val expense: Double = 0.0) {
    val balance: Double get() = income - expense

    companion object {
        fun of(list: List<Transaction>) = Totals(
            income = list.filter { it.isIncome }.sumOf { it.amount },
            expense = list.filter { it.isExpense }.sumOf { it.amount }
        )
    }
}

val DEFAULT_CATEGORIES = listOf(
    "Food", "Transport", "Rent", "Utilities", "Shopping",
    "Health", "Entertainment", "Salary", "Other"
)

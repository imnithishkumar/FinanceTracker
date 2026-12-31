// app/src/main/java/com/nerdants/financetracker/domain/finance/QuickCategories.kt   (pure Kotlin)
package com.nerdants.financetracker.domain.finance

private const val LOOK_BACK = 60
private val EXPENSE_START = listOf("Food", "Transport", "Shopping", "Utilities", "Rent", "Health")
private val INCOME_START = listOf("Salary", "Savings", "Other")

/**
 * Categories offered as one-tap chips: the ones used most in the latest hand-typed entries of the same kind,
 * filled up with common ones for a new user. Only names that exist in [all] are returned.
 */
fun quickCategories(rows: List<TxRow>, all: List<String>, isIncome: Boolean, n: Int = 6): List<String> {
    val byKey = all.associateBy { it.lowercase() }
    val used = rows.filter { !it.automatic && if (isIncome) it.isIncome else it.isExpense }
        .sortedByDescending { it.date }.take(LOOK_BACK)
        .groupingBy { it.category.lowercase() }.eachCount()
        .entries.sortedByDescending { it.value }.map { it.key }
    val start = (if (isIncome) INCOME_START else EXPENSE_START).map { it.lowercase() }
    return (used + start).distinct().mapNotNull { byKey[it] }.take(n)
}

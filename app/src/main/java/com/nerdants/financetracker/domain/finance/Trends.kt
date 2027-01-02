// app/src/main/java/com/nerdants/financetracker/domain/finance/Trends.kt   (NEW, pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.YearMonth

data class MonthTotal(val month: YearMonth, val income: Double, val expense: Double) {
    val net: Double get() = income - expense
}

data class CategoryPoint(val month: YearMonth, val amount: Double)

data class TrendSummary(
    val avgIncome: Double, val avgExpense: Double,
    val bestMonth: MonthTotal?, val worstMonth: MonthTotal?,
    /** Expense change of [endMonth] vs the month before, in percent. null when the earlier month had no spending. */
    val expenseChangePct: Double?
)

/** Only real income and spending count. Debt movements and savings goals, like everywhere else in the app, are neither. */
object Trends {
    fun monthlyTotals(rows: List<TxRow>, endMonth: YearMonth, months: Int): List<MonthTotal> {
        require(months in 1..60)
        val byMonth = rows.filter { it.isEarning || it.isSpending }.groupBy { YearMonth.from(it.date) }
        return (months - 1 downTo 0).map { back ->
            val m = endMonth.minusMonths(back.toLong())
            val list = byMonth[m].orEmpty()
            MonthTotal(m, list.filter { it.isEarning }.sumOf { it.amount }, list.filter { it.isSpending }.sumOf { it.amount })
        }
    }

    /** Monthly spending in one category (case-insensitive), zero-filled. */
    fun categoryTrend(rows: List<TxRow>, category: String, endMonth: YearMonth, months: Int): List<CategoryPoint> {
        require(months in 1..60)
        val list = rows.filter { it.isSpending && it.category.equals(category, ignoreCase = true) }
        val by = list.groupBy { YearMonth.from(it.date) }
        return (months - 1 downTo 0).map { back ->
            val m = endMonth.minusMonths(back.toLong())
            CategoryPoint(m, by[m].orEmpty().sumOf { it.amount })
        }
    }

    /** Biggest spending categories over the window (display name taken from the first spelling seen). */
    fun topCategories(rows: List<TxRow>, endMonth: YearMonth, months: Int, n: Int): List<String> {
        val start = endMonth.minusMonths((months - 1).toLong())
        return rows.filter { it.isSpending && YearMonth.from(it.date) >= start && YearMonth.from(it.date) <= endMonth }
            .groupBy { it.category.lowercase() }
            .map { (_, v) -> v.first().category to v.sumOf { it.amount } }
            .sortedByDescending { it.second }
            .take(n).map { it.first }
    }

    fun summary(totals: List<MonthTotal>): TrendSummary {
        if (totals.isEmpty()) return TrendSummary(0.0, 0.0, null, null, null)
        // Months with no activity at all are ignored in the averages so a new user is not dragged down by empty months.
        val active = totals.filter { it.income > 0 || it.expense > 0 }
        val denom = active.size.coerceAtLeast(1)
        val last = totals.last()
        val prev = totals.getOrNull(totals.size - 2)
        return TrendSummary(
            avgIncome = active.sumOf { it.income } / denom,
            avgExpense = active.sumOf { it.expense } / denom,
            bestMonth = active.maxByOrNull { it.net },
            worstMonth = active.minByOrNull { it.net },
            expenseChangePct = if (prev != null && prev.expense > 0.005) (last.expense - prev.expense) / prev.expense * 100.0 else null
        )
    }
}

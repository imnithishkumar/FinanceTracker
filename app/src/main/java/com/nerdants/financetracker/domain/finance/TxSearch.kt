// app/src/main/java/com/nerdants/financetracker/domain/finance/TxSearch.kt   (NEW, pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.LocalDate
import kotlin.math.abs

enum class SortOrder(val label: String) {
    DATE_DESC("Newest"), DATE_ASC("Oldest"), AMOUNT_DESC("Largest"), AMOUNT_ASC("Smallest")
}

data class TxQuery(
    val text: String = "",
    val types: Set<String> = emptySet(),        // empty = all (INCOME / EXPENSE / GOAL / DEBT_IN / DEBT_OUT)
    val category: String? = null,
    val accountId: String? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val sort: SortOrder = SortOrder.DATE_DESC
) {
    val isActive: Boolean get() = text.isNotBlank() || types.isNotEmpty() || category != null || accountId != null || from != null || to != null
}

object TxSearch {
    private const val EPS = 0.005

    /**
     * Free-text rules. Every word must match (AND):
     *  - plain word: found in the note, the category or the account name (case-insensitive)
     *  - number (500, 1,200, ₹500): equals the amount, OR appears in the note/category
     *  - >500  >=500  <200  <=200  =500: amount comparison
     *  - 100-500: amount range
     *  - "quoted phrase": kept together
     */
    fun filter(rows: List<TxRow>, q: TxQuery, accountName: (String) -> String = { it }): List<TxRow> {
        val tokens = tokenize(q.text)
        val matchers = tokens.map { matcher(it) }
        val out = rows.filter { r ->
            (q.types.isEmpty() || (if (r.isGoalMove) "GOAL" else r.type) in q.types) &&
                (q.category == null || r.category.equals(q.category, ignoreCase = true)) &&
                (q.accountId == null || r.accountId == q.accountId || (r.isTransfer && r.toAccountId == q.accountId)) &&
                (q.from == null || !r.date.isBefore(q.from)) &&
                (q.to == null || !r.date.isAfter(q.to)) &&
                matchers.all { it(r, accountName(r.accountId) + if (r.isTransfer) " " + accountName(r.toAccountId) else "") }
        }
        return when (q.sort) {
            SortOrder.DATE_DESC -> out.sortedByDescending { it.date }
            SortOrder.DATE_ASC -> out.sortedBy { it.date }
            SortOrder.AMOUNT_DESC -> out.sortedByDescending { it.amount }
            SortOrder.AMOUNT_ASC -> out.sortedBy { it.amount }
        }
    }

    fun tokenize(text: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQuote = false
        for (ch in text) {
            when {
                ch == '"' -> {
                    inQuote = !inQuote
                    if (!inQuote && sb.isNotEmpty()) { out += "\"" + sb.toString(); sb.clear() }
                }
                ch.isWhitespace() && !inQuote -> if (sb.isNotEmpty()) { out += sb.toString(); sb.clear() }
                else -> sb.append(ch)
            }
        }
        if (sb.isNotEmpty()) out += if (inQuote) "\"" + sb.toString() else sb.toString()
        return out
    }

    /** Parses "1,200", "₹1200.50", "Rs.500" -> number, otherwise null. */
    fun parseNumber(raw: String): Double? {
        val cleaned = raw.trim().removePrefix("₹").removePrefix("$").removePrefix("Rs.").removePrefix("Rs").replace(",", "").trim()
        if (cleaned.isEmpty() || !cleaned.all { it.isDigit() || it == '.' } || cleaned.count { it == '.' } > 1) return null
        return cleaned.toDoubleOrNull()
    }

    private fun matcher(token: String): (TxRow, String) -> Boolean {
        if (token.startsWith("\"")) {
            val phrase = token.drop(1).lowercase()
            return { r, acc -> textHit(r, acc, phrase) }
        }
        val ops = listOf(">=", "<=", ">", "<", "=")
        for (op in ops) {
            if (token.startsWith(op)) {
                val n = parseNumber(token.removePrefix(op)) ?: break
                return { r, _ ->
                    when (op) {
                        ">=" -> r.amount >= n - EPS
                        "<=" -> r.amount <= n + EPS
                        ">" -> r.amount > n + EPS
                        "<" -> r.amount < n - EPS
                        else -> abs(r.amount - n) < EPS
                    }
                }
            }
        }
        val dash = token.indexOf('-', 1)
        if (dash > 0) {
            val lo = parseNumber(token.substring(0, dash))
            val hi = parseNumber(token.substring(dash + 1))
            if (lo != null && hi != null) {
                val (a, b) = if (lo <= hi) lo to hi else hi to lo
                return { r, _ -> r.amount >= a - EPS && r.amount <= b + EPS }
            }
        }
        val num = parseNumber(token)
        val lower = token.lowercase()
        return if (num != null) { r, acc -> abs(r.amount - num) < EPS || textHit(r, acc, lower) }
        else { r, acc -> textHit(r, acc, lower) }
    }

    private fun textHit(r: TxRow, account: String, needle: String): Boolean =
        r.note.lowercase().contains(needle) || r.category.lowercase().contains(needle) || account.lowercase().contains(needle)

    data class Totals(val income: Double, val expense: Double, val count: Int, val saved: Double = 0.0)

    fun totals(rows: List<TxRow>) = Totals(
        income = rows.filter { it.isEarning }.sumOf { it.amount },
        expense = rows.filter { it.isSpending }.sumOf { it.amount },
        count = rows.size,
        saved = rows.filter { it.isGoalMove }.sumOf { if (it.isExpense) it.amount else -it.amount }
    )
}

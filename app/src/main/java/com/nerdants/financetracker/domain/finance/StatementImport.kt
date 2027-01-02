// app/src/main/java/com/nerdants/financetracker/domain/finance/StatementImport.kt   (NEW, pure Kotlin)
package com.nerdants.financetracker.domain.finance

import java.time.LocalDate

/** Parses bank / card statement CSV exports. No Android or Firebase types, so it is fully unit-testable. */
object CsvParser {
    /** RFC 4180: quoted fields, "" escapes, commas / newlines inside quotes. Strips a UTF-8 BOM. */
    fun parse(textIn: String, delimiter: Char = detectDelimiter(textIn)): List<List<String>> {
        val text = textIn.removePrefix("\uFEFF")
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        fun endField() { row.add(field.toString()); field.clear() }
        fun endRow() {
            endField()
            if (!(row.size == 1 && row[0].isBlank())) rows.add(row)   // skip empty lines
            row = ArrayList()
        }
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> when {
                    ch == '"' && i + 1 < text.length && text[i + 1] == '"' -> { field.append('"'); i++ }
                    ch == '"' -> inQuotes = false
                    else -> field.append(ch)
                }
                ch == '"' && field.isEmpty() -> inQuotes = true
                ch == delimiter -> endField()
                ch == '\r' -> { if (i + 1 < text.length && text[i + 1] == '\n') i++; endRow() }
                ch == '\n' -> endRow()
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows.map { r -> r.map { it.trim() } }
    }

    /** Picks the delimiter that appears most (outside quotes) on the first lines. */
    fun detectDelimiter(text: String): Char {
        val candidates = listOf(',', ';', '\t', '|')
        val counts = candidates.associateWith { 0 }.toMutableMap()
        var lines = 0
        var inQuotes = false
        for (ch in text.removePrefix("\uFEFF")) {
            if (ch == '"') inQuotes = !inQuotes
            if (!inQuotes) {
                if (ch == '\n') { lines++; if (lines >= 12) break }
                if (ch in counts) counts[ch] = counts.getValue(ch) + 1
            }
        }
        return counts.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key ?: ','
    }
}

enum class DateOrder { DAY_FIRST, MONTH_FIRST }

/** Column indexes (0-based) into each row; null = not present. */
data class ColumnMap(
    val date: Int? = null, val description: Int? = null,
    val debit: Int? = null, val credit: Int? = null,
    val amount: Int? = null, val type: Int? = null
) {
    val hasAmountSource: Boolean get() = debit != null || credit != null || amount != null
    val isUsable: Boolean get() = date != null && hasAmountSource
}

data class Layout(
    val headerRow: Int, val headers: List<String>, val map: ColumnMap,
    val dateOrder: DateOrder, val ambiguousDates: Boolean
)

data class ParsedRow(
    val line: Int,                      // 1-based line number in the file (for error messages)
    val date: LocalDate, val amount: Double, val isExpense: Boolean, val description: String
)
data class RowError(val line: Int, val reason: String)
data class ParseResult(val rows: List<ParsedRow>, val errors: List<RowError>)

/** What gets written. [id] is stable across imports of the same file. */
data class ImportCandidate(
    val id: String, val row: ParsedRow, val category: String,
    val alreadyImported: Boolean, val possibleDuplicate: Boolean
)

object StatementImport {
    /** Header index for a file without a header row: data starts on the very first line. */
    const val NO_HEADER = -1

    private val DATE_HEADERS = listOf("transaction date", "txn date", "trans date", "posting date", "post date", "date", "value date", "value dt", "tran date")
    private val DESC_HEADERS = listOf("narration", "description", "particulars", "details", "transaction remarks", "remarks", "memo", "payee", "transaction details", "merchant")
    private val DEBIT_HEADERS = listOf("withdrawal amt", "withdrawal amount", "withdrawals", "withdrawal", "debit amount", "debit", "debits", "dr amount", "dr", "paid out", "money out")
    private val CREDIT_HEADERS = listOf("deposit amt", "deposit amount", "deposits", "deposit", "credit amount", "credit", "credits", "cr amount", "cr", "paid in", "money in")
    private val AMOUNT_HEADERS = listOf("amount", "transaction amount", "amt", "txn amount", "value")
    private val TYPE_HEADERS = listOf("dr/cr", "cr/dr", "type", "transaction type", "txn type", "debit/credit")

    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9/ ]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun findCol(headers: List<String>, names: List<String>, exclude: Set<Int> = emptySet()): Int? {
        val n = headers.map { norm(it) }
        // exact match wins, in the order of preference given
        for (name in names) n.indexOfFirst { it == name }.let { if (it >= 0 && it !in exclude) return it }
        // Whole-word match only: "cr" must not match "des-cr-iption".
        for (name in names) n.indexOfFirst { h ->
            if (name.contains(' ')) h.contains(name) else h.split(' ', '/').contains(name)
        }.let { if (it >= 0 && it !in exclude) return it }
        return null
    }

    fun mapColumns(headers: List<String>): ColumnMap {
        val date = findCol(headers, DATE_HEADERS)
        val used = mutableSetOf<Int>().apply { date?.let(::add) }
        val debit = findCol(headers, DEBIT_HEADERS, used)?.also(used::add)
        val credit = findCol(headers, CREDIT_HEADERS, used)?.also(used::add)
        val desc = findCol(headers, DESC_HEADERS, used)?.also(used::add)
        // A single "Amount" column is only used when there is no debit/credit pair.
        val amount = if (debit == null && credit == null) findCol(headers, AMOUNT_HEADERS, used)?.also(used::add) else null
        val type = if (amount != null || debit == null || credit == null) findCol(headers, TYPE_HEADERS, used) else null
        return ColumnMap(date, desc, debit, credit, amount, type)
    }

    /**
     * Banks put account details above the table, so the header is searched in the first 40 rows:
     * the first row that yields a date column AND an amount column.
     */
    fun detectLayout(rows: List<List<String>>): Layout? {
        for (i in 0 until minOf(rows.size, 40)) {
            val map = mapColumns(rows[i])
            if (map.isUsable && map.date != null) {
                val (order, ambiguous) = detectDateOrder(rows.drop(i + 1).mapNotNull { it.getOrNull(map.date) })
                return Layout(i, rows[i], map, order, ambiguous)
            }
        }
        return null
    }

    // ------------------------------------------------------------------ dates
    private val NUMERIC_DATE = Regex("^(\\d{1,2})[-/. ](\\d{1,2})[-/. ](\\d{2,4})")
    private val ISO_DATE = Regex("^(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})")
    private val DAY_MONTHNAME = Regex("^(\\d{1,2})[-/. ]+([A-Za-z]{3,9})[-/. ,]+(\\d{2,4})")
    private val MONTHNAME_DAY = Regex("^([A-Za-z]{3,9})\\.?[ ]+(\\d{1,2})(?:st|nd|rd|th)?,?[ ]+(\\d{2,4})")
    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    private fun year(y: Int, len: Int) = if (len <= 2) (if (y < 70) 2000 + y else 1900 + y) else y
    private fun monthOf(name: String): Int? = MONTHS.indexOf(name.lowercase().take(3)).takeIf { it >= 0 }?.plus(1)
    private fun safeDate(y: Int, m: Int, d: Int): LocalDate? = try { LocalDate.of(y, m, d) } catch (e: Exception) { null }

    /** All-numeric dates like 03/04/2025 are ambiguous. If any value has a first part > 12 it is day-first; second part > 12 means month-first. */
    fun detectDateOrder(samples: List<String>): Pair<DateOrder, Boolean> {
        var dayFirstEvidence = false; var monthFirstEvidence = false; var numeric = 0
        for (s in samples.take(200)) {
            val m = NUMERIC_DATE.find(s.trim()) ?: continue
            if (ISO_DATE.containsMatchIn(s.trim())) continue
            numeric++
            val a = m.groupValues[1].toInt(); val b = m.groupValues[2].toInt()
            if (a > 12) dayFirstEvidence = true
            if (b > 12) monthFirstEvidence = true
        }
        return when {
            dayFirstEvidence && !monthFirstEvidence -> DateOrder.DAY_FIRST to false
            monthFirstEvidence && !dayFirstEvidence -> DateOrder.MONTH_FIRST to false
            numeric == 0 -> DateOrder.DAY_FIRST to false
            else -> DateOrder.DAY_FIRST to true       // default for India, but warn the user
        }
    }

    fun parseDate(raw: String, order: DateOrder): LocalDate? {
        val s = raw.trim().trim('"')
        if (s.isEmpty()) return null
        ISO_DATE.find(s)?.let { return safeDate(it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3].toInt()) }
        DAY_MONTHNAME.find(s)?.let { m ->
            val mo = monthOf(m.groupValues[2]) ?: return null
            return safeDate(year(m.groupValues[3].toInt(), m.groupValues[3].length), mo, m.groupValues[1].toInt())
        }
        MONTHNAME_DAY.find(s)?.let { m ->
            val mo = monthOf(m.groupValues[1]) ?: return null
            return safeDate(year(m.groupValues[3].toInt(), m.groupValues[3].length), mo, m.groupValues[2].toInt())
        }
        NUMERIC_DATE.find(s)?.let { m ->
            val a = m.groupValues[1].toInt(); val b = m.groupValues[2].toInt()
            val y = year(m.groupValues[3].toInt(), m.groupValues[3].length)
            return if (order == DateOrder.DAY_FIRST) safeDate(y, b, a) else safeDate(y, a, b)
        }
        return null
    }

    // ------------------------------------------------------------------ amounts
    /** Signed amount and an optional explicit Dr/Cr hint found in the text. Handles 1,23,456.78 / (500) / -500 / 500 Dr / ₹ / Rs. */
    data class Amt(val value: Double, val negative: Boolean, val crdr: Char?)   // crdr: 'D' or 'C' when the text said so

    fun parseAmount(raw: String): Amt? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        var neg = false
        var crdr: Char? = null
        if (s.startsWith("(") && s.endsWith(")")) { neg = true; s = s.substring(1, s.length - 1) }
        s = s.replace("−", "-").replace("–", "-")
        Regex("(?i)\\s*(dr|cr)\\.?$").find(s)?.let { crdr = if (it.groupValues[1].lowercase() == "dr") 'D' else 'C'; s = s.removeRange(it.range) }
        Regex("(?i)^(dr|cr)\\.?\\s*").find(s)?.let { crdr = if (it.groupValues[1].lowercase() == "dr") 'D' else 'C'; s = s.removeRange(it.range) }
        s = s.replace(Regex("(?i)(inr|rs\\.?|₹|\\$|usd|eur|€|£)"), "").replace(" ", "")
        // Thousands separators must be well formed (1,234.50 or 1,23,456.78). "12,5" is a European decimal: refuse it
        // instead of silently reading it as 125.
        if (s.contains(',')) {
            val body = s.removePrefix("-").removePrefix("+")
            val western = Regex("^\\d{1,3}(,\\d{3})*(\\.\\d+)?$")
            val indian = Regex("^\\d{1,2}(,\\d{2})*,\\d{3}(\\.\\d+)?$")
            if (!western.matches(body) && !indian.matches(body)) return null
            s = s.replace(",", "")
        }
        if (s.startsWith("-")) { neg = true; s = s.substring(1) }
        if (s.startsWith("+")) s = s.substring(1)
        if (s.isEmpty() || !s.all { it.isDigit() || it == '.' } || s.count { it == '.' } > 1) return null
        val v = s.toDoubleOrNull() ?: return null
        if (!v.isFinite()) return null
        return Amt(v, neg, crdr)
    }

    private fun isDebitWord(s: String) = norm(s).let { it in setOf("dr", "debit", "d", "withdrawal", "debited", "paid", "purchase", "sale") }
    private fun isCreditWord(s: String) = norm(s).let { it in setOf("cr", "credit", "c", "deposit", "credited", "received", "refund") }

    private fun isPaymentWord(s: String) = norm(s) == "payment"

    /**
     * Turns raw rows into entries. Rules for expense vs income:
     *  1. Separate Debit and Credit columns: whichever has a value wins (debit = expense).
     *  2. A Dr/Cr or Type column, or "Dr"/"Cr" written after the amount.
     *     "Payment" depends on the file: on a card statement it pays the card off (income side); in a bank or wallet
     *     export that has no signs it is money paid out (expense). When the file uses signs, the sign decides.
     *  3. Otherwise the sign: negative = expense, positive = income.
     * [invertSign] flips rule 3 for credit-card statements that list purchases as positive numbers.
     * Rows that are blank, have no date (opening / closing balance lines), or a zero amount are skipped; unreadable rows are reported.
     */
    fun parseRows(rows: List<List<String>>, layout: Layout, invertSign: Boolean = false): ParseResult {
        val m = layout.map
        val out = ArrayList<ParsedRow>()
        val errors = ArrayList<RowError>()
        val data = rows.drop(layout.headerRow + 1)
        val cardStatement = invertSign || m.type?.let { t -> data.any { norm(it.getOrNull(t).orEmpty()) in setOf("purchase", "sale") } } == true
        val usesSigns = m.amount?.let { a -> data.any { r -> r.getOrNull(a)?.let(::parseAmount)?.negative == true } } == true
        for (i in layout.headerRow + 1 until rows.size) {
            val r = rows[i]
            val line = i + 1
            if (r.all { it.isBlank() }) continue
            val dateText = m.date?.let { r.getOrNull(it) }.orEmpty()
            if (dateText.isBlank()) continue                       // totals, notes, balance lines
            val date = parseDate(dateText, layout.dateOrder)
            if (date == null) {
                // Footer / summary lines sometimes sit under the table; only complain if the row has an amount.
                if (listOfNotNull(m.debit, m.credit, m.amount).any { r.getOrNull(it)?.isNotBlank() == true })
                    errors += RowError(line, "Unreadable date \"$dateText\"")
                continue
            }
            val desc = m.description?.let { r.getOrNull(it) }.orEmpty().replace(Regex("\\s+"), " ").trim()
            var amount: Double
            var expense: Boolean
            val debitAmt = m.debit?.let { r.getOrNull(it) }?.let(::parseAmount)
            val creditAmt = m.credit?.let { r.getOrNull(it) }?.let(::parseAmount)
            if (m.debit != null || m.credit != null) {
                val d = debitAmt?.value ?: 0.0
                val c = creditAmt?.value ?: 0.0
                when {
                    d > 0.0 && c > 0.0 -> { errors += RowError(line, "Both debit and credit have a value"); continue }
                    d > 0.0 -> { amount = d; expense = true }
                    c > 0.0 -> { amount = c; expense = false }
                    else -> {
                        val raw = listOfNotNull(m.debit, m.credit).map { r.getOrNull(it).orEmpty() }
                        if (raw.any { it.isNotBlank() && parseAmount(it) == null }) errors += RowError(line, "Unreadable amount")
                        continue                                    // zero / empty amount
                    }
                }
            } else {
                val a = r.getOrNull(m.amount!!)?.let(::parseAmount)
                if (a == null) { if (r.getOrNull(m.amount).orEmpty().isNotBlank()) errors += RowError(line, "Unreadable amount \"${r[m.amount]}\""); continue }
                if (a.value <= 0.0) continue
                amount = a.value
                val typeText = m.type?.let { r.getOrNull(it) }.orEmpty()
                expense = when {
                    a.crdr != null -> a.crdr == 'D'
                    typeText.isNotBlank() && isDebitWord(typeText) -> true
                    typeText.isNotBlank() && isCreditWord(typeText) -> false
                    isPaymentWord(typeText) && cardStatement -> false
                    isPaymentWord(typeText) && !usesSigns -> true
                    else -> if (invertSign) !a.negative else a.negative
                }
            }
            if (amount >= 1e12) { errors += RowError(line, "Amount too large"); continue }
            out += ParsedRow(line, date, Math.round(amount * 100) / 100.0, expense, desc)
        }
        return ParseResult(out, errors)
    }

    // ------------------------------------------------------------------ categories
    val DEFAULT_KEYWORDS: Map<String, List<String>> = linkedMapOf(
        "Salary" to listOf("salary", "payroll", "stipend"),
        "Rent" to listOf("rent", "landlord"),
        "Food" to listOf("swiggy", "zomato", "restaurant", "cafe", "dominos", "mcdonalds", "kfc", "starbucks", "bigbasket", "blinkit", "zepto", "grocery", "groceries", "supermarket", "dmart", "bakery", "pizza"),
        "Transport" to listOf("uber", "ola", "rapido", "irctc", "redbus", "petrol", "diesel", "fuel", "hpcl", "iocl", "bpcl", "metro", "fastag", "toll", "cab"),
        "Utilities" to listOf("electricity", "bescom", "airtel", "jio", "bsnl", "broadband", "recharge", "postpaid", "prepaid", "water bill", "gas bill", "lpg", "dth", "tneb"),
        "Shopping" to listOf("amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "decathlon", "ikea"),
        "Entertainment" to listOf("netflix", "spotify", "hotstar", "bookmyshow", "youtube", "inox", "pvr", "gaming", "steam"),
        "Health" to listOf("pharmacy", "apollo", "medplus", "hospital", "clinic", "pharmeasy", "1mg", "diagnostic", "dental", "doctor")
    )

    private fun tokens(desc: String): List<String> = desc.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    /** Matches whole words (so "ola" does not match "cola"). Income rows only match Salary; everything else is "Other". */
    fun categorize(desc: String, isExpense: Boolean, rules: Map<String, List<String>> = DEFAULT_KEYWORDS): String {
        val toks = tokens(desc)
        val joined = " " + toks.joinToString(" ") + " "
        for ((cat, words) in rules) {
            if (!isExpense && cat != "Salary") continue
            if (isExpense && cat == "Salary") continue
            for (w in words) {
                val hit = if (w.contains(' ')) joined.contains(" $w ") else w in toks
                if (hit) return cat
            }
        }
        return "Other"
    }

    // ------------------------------------------------------------------ ids and duplicates
    /** FNV-1a 64-bit, stable across devices and app versions (String.hashCode would also be, but is only 32 bits). */
    private fun fnv(s: String): String {
        var h = -0x340d631b7bdddcdbL   // 0xcbf29ce484222325
        for (b in s.toByteArray(Charsets.UTF_8)) { h = h xor (b.toLong() and 0xff); h *= 0x100000001b3L }
        return java.lang.Long.toHexString(h).padStart(16, '0')
    }

    /**
     * Stable ids so importing the same statement twice cannot create duplicates.
     * Identical rows inside one file (two coffees, same day and price) get an occurrence number so both are kept.
     */
    fun candidates(
        parsed: List<ParsedRow>, accountId: String, existing: List<TxRow>,
        rules: Map<String, List<String>> = DEFAULT_KEYWORDS
    ): List<ImportCandidate> {
        val existingIds = existing.map { it.id }.toHashSet()
        val seen = HashMap<String, Int>()
        // "possible duplicate": an entry the user typed by hand with the same day, amount and direction
        val manual = existing.filter { !it.id.startsWith("imp_") && (it.isIncome || it.isExpense || it.isTransfer) }
            // A card bill is money out of the bank and money into the card.
            .flatMap { if (it.isTransfer) listOf(it.copy(type = "EXPENSE"), it.copy(type = "INCOME")) else listOf(it) }
            .groupBy { Triple(it.date, Math.round(it.amount * 100), it.isExpense) }
        return parsed.map { r ->
            val base = "$accountId|${r.date}|${Math.round(r.amount * 100)}|${if (r.isExpense) "E" else "I"}|${r.description.lowercase()}"
            val n = seen.merge(base, 1, Int::plus)!!
            val id = "imp_" + fnv("$base|$n")
            ImportCandidate(
                id = id, row = r, category = categorize(r.description, r.isExpense, rules),
                alreadyImported = id in existingIds,
                possibleDuplicate = manual.containsKey(Triple(r.date, Math.round(r.amount * 100), r.isExpense))
            )
        }
    }
}

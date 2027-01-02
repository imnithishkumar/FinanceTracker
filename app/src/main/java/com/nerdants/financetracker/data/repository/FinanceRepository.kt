// app/src/main/java/com/nerdants/financetracker/data/repository/FinanceRepository.kt   (REPLACE)
// Includes the earlier contacts edit (saveDebt contactId, setDebtContacts) plus recurring, goals, day marks and CSV import.
package com.nerdants.financetracker.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.nerdants.financetracker.data.model.*
import com.nerdants.financetracker.domain.finance.CalendarDate
import com.nerdants.financetracker.domain.finance.CategoryEntry
import com.nerdants.financetracker.domain.finance.Frequency
import com.nerdants.financetracker.domain.finance.RecurringSpec
import com.nerdants.financetracker.domain.finance.Recurrence
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.LocalDate
import java.util.Date

class FinanceRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    private fun user(uid: String) = db.collection("users").document(uid)
    private fun col(uid: String, name: String): CollectionReference = user(uid).collection(name)

    private fun <T> Query.asFlow(map: (QuerySnapshot) -> T): Flow<T> = callbackFlow {
        val reg = addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            if (snap != null) trySend(map(snap))
        }
        awaitClose { reg.remove() }
    }

    // ================================================================ Streams
    fun transactions(uid: String): Flow<List<Transaction>> =
        col(uid, "transactions").orderBy("date", Query.Direction.DESCENDING)
            .asFlow { it.toObjects(Transaction::class.java) }

    fun categories(uid: String): Flow<List<CategoryEntry>> =
        col(uid, "categories").asFlow { s ->
            s.documents.mapNotNull { d -> d.getString("name")?.let { CategoryEntry(it, d.getBoolean("hidden") == true) } }
        }

    fun budgets(uid: String): Flow<List<Budget>> =
        col(uid, "budgets").asFlow { it.toObjects(Budget::class.java) }

    fun accounts(uid: String): Flow<List<Account>> =
        col(uid, "accounts").asFlow { it.toObjects(Account::class.java) }

    fun debts(uid: String): Flow<List<Debt>> =
        col(uid, "debts").asFlow { it.toObjects(Debt::class.java) }

    fun debtPayments(uid: String): Flow<List<DebtPayment>> =
        col(uid, "debtPayments").asFlow { it.toObjects(DebtPayment::class.java) }

    fun recurringRules(uid: String): Flow<List<RecurringRule>> =
        col(uid, "recurring").asFlow { it.toObjects(RecurringRule::class.java) }

    fun goals(uid: String): Flow<List<Goal>> =
        col(uid, "goals").asFlow { it.toObjects(Goal::class.java) }

    /** Only marks on/after [sinceIso]. */
    fun dayMarks(uid: String, sinceIso: String): Flow<List<DayMark>> =
        col(uid, "dayMarks").whereGreaterThanOrEqualTo("date", sinceIso)
            .asFlow { it.toObjects(DayMark::class.java) }

    fun habits(uid: String): Flow<List<Habit>> =
        col(uid, "habits").orderBy("createdAt").asFlow { it.toObjects(Habit::class.java) }

    /** Only logs on/after [sinceIso] (yyyy-MM-dd strings sort chronologically). */
    fun habitLogs(uid: String, sinceIso: String): Flow<List<HabitLog>> =
        col(uid, "habitLogs").whereGreaterThanOrEqualTo("date", sinceIso)
            .asFlow { it.toObjects(HabitLog::class.java) }

    // ================================================================ Transactions
    // Writes are fire-and-forget so the UI never blocks while offline (see SETUP.md).
    private fun txMap(
        amount: Double, type: TxType, category: String,
        date: LocalDate, note: String, accountId: String, link: String = "",
        recurringId: String = "", goalId: String = ""
    ): Map<String, Any> {
        val m = mutableMapOf<String, Any>(
            "amount" to amount,
            "type" to type.name,
            "category" to category,
            "date" to ts(date),
            "note" to note,
            "accountId" to accountId
        )
        if (link.isNotBlank()) m["link"] = link
        if (recurringId.isNotBlank()) m["recurringId"] = recurringId
        if (goalId.isNotBlank()) m["goalId"] = goalId
        return m
    }

    /** Calendar dates are stored independently of the time zone (see CalendarDate). */
    private fun ts(d: LocalDate) = Timestamp(Date.from(CalendarDate.toInstant(d)))

    fun addTransaction(
        uid: String, amount: Double, type: TxType, category: String,
        date: LocalDate, note: String, accountId: String, onError: (Throwable) -> Unit,
        goalId: String = ""
    ) {
        col(uid, "transactions").document()
            .set(txMap(amount, type, category, date, note, accountId, goalId = goalId))
            .addOnFailureListener(onError)
    }

    /** Full replace of the document (validated by the rules). Balances are derived, so they self-correct. */
    fun updateTransaction(
        uid: String, id: String, amount: Double, type: TxType, category: String,
        date: LocalDate, note: String, accountId: String, onError: (Throwable) -> Unit,
        goalId: String = "", recurringId: String = ""
    ) {
        // recurringId is carried over so editing a generated entry keeps it recognisable as "automatic".
        col(uid, "transactions").document(id)
            .set(txMap(amount, type, category, date, note, accountId, recurringId = recurringId, goalId = goalId))
            .addOnFailureListener(onError)
    }

    /** One document moves the money, so the bank and the card can never disagree. */
    fun saveCardPayment(
        uid: String, id: String?, fromId: String, cardId: String, amount: Double, date: LocalDate, note: String, onError: (Throwable) -> Unit
    ) {
        col(uid, "transactions").let { if (id != null) it.document(id) else it.document() }
            .set(txMap(amount, TxType.TRANSFER, CARD_BILL, date, note, fromId) + ("toAccountId" to cardId))
            .addOnFailureListener(onError)
    }

    fun deleteTransaction(uid: String, id: String, onError: (Throwable) -> Unit) {
        col(uid, "transactions").document(id).delete().addOnFailureListener(onError)
    }

    // ================================================================ Categories & budgets
    fun addCategory(uid: String, name: String, onError: (Throwable) -> Unit) {
        col(uid, "categories").document(name.trim().lowercase())
            .set(mapOf("name" to name.trim())).addOnFailureListener(onError)
    }

    /**
     * Renames [from] to [to], or deletes [from] after moving its entries to the existing category [to].
     * Entries and rules move first and the category itself changes in the last batch, so a failure never hides entries.
     * A built-in category cannot be deleted, so it is stored as hidden.
     */
    fun replaceCategory(
        uid: String, from: String, to: String, builtIn: Boolean, rename: Boolean,
        txIds: List<String>, ruleIds: List<String>, budget: Budget?, onError: (Throwable) -> Unit
    ) {
        val refs = ruleIds.map { col(uid, "recurring").document(it) } + txIds.map { col(uid, "transactions").document(it) }
        val chunks = refs.chunked(450).ifEmpty { listOf(emptyList()) }
        val oldId = from.trim().lowercase(); val newId = to.trim().lowercase()
        chunks.forEachIndexed { i, chunk ->
            val b = db.batch()
            chunk.forEach { b.update(it, "category", to) }
            if (i == chunks.lastIndex) {
                if (newId != oldId) {
                    val old = col(uid, "categories").document(oldId)
                    if (builtIn) b.set(old, mapOf("name" to from, "hidden" to true)) else b.delete(old)
                }
                if (rename) b.set(col(uid, "categories").document(newId), mapOf("name" to to))
                if (budget != null) {
                    if (newId != oldId) b.delete(col(uid, "budgets").document(oldId))
                    if (rename) b.set(col(uid, "budgets").document(newId), mapOf("category" to to, "limit" to budget.limit))
                }
            }
            b.commit().addOnFailureListener(onError)
        }
    }

    /** category == null -> overall budget. */
    fun setBudget(uid: String, category: String?, limit: Double, onError: (Throwable) -> Unit) {
        val id = category?.trim()?.lowercase() ?: OVERALL_ID
        col(uid, "budgets").document(id)
            .set(mapOf("category" to (category?.trim() ?: ""), "limit" to limit))
            .addOnFailureListener(onError)
    }

    fun deleteBudget(uid: String, id: String, onError: (Throwable) -> Unit) {
        col(uid, "budgets").document(id).delete().addOnFailureListener(onError)
    }

    // ================================================================ Accounts
    /** id == null creates a new account. Passing DEFAULT_ACCOUNT_ID materialises/edits the default one. */
    fun saveAccount(
        uid: String, id: String?, name: String, type: AccountType,
        openingBalance: Double, creditLimit: Double?, onError: (Throwable) -> Unit
    ) {
        val ref = col(uid, "accounts").let { if (id != null) it.document(id) else it.document() }
        val data = mutableMapOf<String, Any>("name" to name, "type" to type.name, "openingBalance" to openingBalance)
        if (type.isCredit && creditLimit != null) data["creditLimit"] = creditLimit
        ref.set(data)
            .addOnFailureListener(onError)
    }

    /**
     * Moves every transaction and recurring rule of [accountId] to [moveToId], then deletes the account.
     * Firestore batches hold max 500 writes, so we chunk; the delete rides in the last batch.
     * If a chunk ever failed, leftovers fall back to the default account (see MainViewModel).
     */
    fun deleteAccountAndMove(
        uid: String, accountId: String, moveToId: String,
        txIds: List<String>, ruleIds: List<String>, billIds: List<String>, onError: (Throwable) -> Unit
    ) {
        val accRef = col(uid, "accounts").document(accountId)
        val refs = ruleIds.map { col(uid, "recurring").document(it) to "accountId" } +
            txIds.map { col(uid, "transactions").document(it) to "accountId" } +
            billIds.map { col(uid, "transactions").document(it) to "toAccountId" }
        val chunks = refs.chunked(450).ifEmpty { listOf(emptyList()) }
        chunks.forEachIndexed { i, chunk ->
            val batch = db.batch()
            chunk.forEach { (ref, field) -> batch.update(ref, field, moveToId) }
            if (i == chunks.lastIndex) batch.delete(accRef)
            batch.commit().addOnFailureListener(onError)
        }
    }

    // ================================================================ Debts
    // Every write that touches money is ONE atomic batch: the debt/payment document and its linked
    // transaction ("debt_{id}" / "pay_{id}") succeed or fail together. Balances are derived from
    // transactions, so editing or deleting the linked transaction reverses the balance automatically.

    /** id == null creates a new debt. accountId == null means the source is Cash (no balance effect). */
    fun saveDebt(
        uid: String, id: String?, type: DebtType, counterparty: String, amount: Double,
        date: LocalDate, due: LocalDate, note: String, accountId: String?, contactId: String,
        onError: (Throwable) -> Unit
    ) {
        val debtId = id ?: col(uid, "debts").document().id
        val b = db.batch()
        b.set(
            col(uid, "debts").document(debtId),
            mapOf(
                "type" to type.name, "counterparty" to counterparty, "amount" to amount,
                "date" to ts(date), "dueDate" to ts(due), "note" to note,
                "source" to if (accountId == null) DebtSource.CASH.name else DebtSource.ACCOUNT.name,
                "contactId" to contactId
            )
        )
        val txRef = col(uid, "transactions").document("debt_$debtId")
        if (accountId != null) {
            // Borrowed: money comes in. Lent: money goes out.
            val txType = if (type == DebtType.BORROWED) TxType.DEBT_IN else TxType.DEBT_OUT
            val label = if (type == DebtType.BORROWED) "Borrowed from $counterparty" else "Lent to $counterparty"
            b.set(txRef, txMap(amount, txType, "Debt", date, label.take(200), accountId, link = "debt:$debtId"))
        } else {
            b.delete(txRef)     // switching to Cash (or already Cash): remove any linked entry -> balance reversed
        }
        b.commit().addOnFailureListener(onError)
    }

    fun setDebtContacts(uid: String, debtToContact: Map<String, String>, onError: (Throwable) -> Unit) {
        debtToContact.entries.chunked(450).forEach { chunk ->           // Firestore batches hold 500 writes
            val b = db.batch()
            chunk.forEach { (debtId, contactId) -> b.update(col(uid, "debts").document(debtId), "contactId", contactId) }
            b.commit().addOnFailureListener(onError)
        }
    }

    fun addDebtPayment(
        uid: String, debt: Debt, amount: Double, date: LocalDate, note: String,
        accountId: String?, onError: (Throwable) -> Unit
    ) {
        val ref = col(uid, "debtPayments").document()
        val b = db.batch()
        b.set(
            ref,
            mapOf(
                "debtId" to debt.id, "amount" to amount, "date" to ts(date), "note" to note,
                "source" to if (accountId == null) DebtSource.CASH.name else DebtSource.ACCOUNT.name
            )
        )
        if (accountId != null) {
            // Repaying a borrowed debt: money goes out. Receiving a repayment on a lent debt: money comes in.
            val lent = debt.debtType == DebtType.LENT
            val txType = if (lent) TxType.DEBT_IN else TxType.DEBT_OUT
            val label = if (lent) "Repayment from ${debt.counterparty}" else "Repayment to ${debt.counterparty}"
            b.set(
                col(uid, "transactions").document("pay_${ref.id}"),
                txMap(amount, txType, "Debt", date, label.take(200), accountId, link = "pay:${ref.id}")
            )
        }
        b.commit().addOnFailureListener(onError)
    }

    fun deleteDebtPayment(uid: String, paymentId: String, onError: (Throwable) -> Unit) {
        val b = db.batch()
        b.delete(col(uid, "debtPayments").document(paymentId))
        b.delete(col(uid, "transactions").document("pay_$paymentId"))
        b.commit().addOnFailureListener(onError)
    }

    /** Deletes the debt, all its repayments and every linked transaction (balances revert). */
    fun deleteDebt(uid: String, debtId: String, paymentIds: List<String>, onError: (Throwable) -> Unit) {
        val refs = mutableListOf(
            col(uid, "debts").document(debtId),
            col(uid, "transactions").document("debt_$debtId")
        )
        paymentIds.forEach {
            refs += col(uid, "debtPayments").document(it)
            refs += col(uid, "transactions").document("pay_$it")
        }
        refs.chunked(450).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { b.delete(it) }
            b.commit().addOnFailureListener(onError)
        }
    }

    // ================================================================ Recurring rules
    /** id == null creates a rule. The rule's own fields only; generated entries are never touched by an edit. */
    fun saveRecurring(
        uid: String, id: String?, title: String, amount: Double, type: TxType, category: String,
        accountId: String, note: String, spec: RecurringSpec, active: Boolean, remind: Boolean, onError: (Throwable) -> Unit
    ) {
        val ref = col(uid, "recurring").let { if (id != null) it.document(id) else it.document() }
        val days = mutableMapOf<String, Any>()
        if (spec.frequency == Frequency.CUSTOM_DAYS) days["daysMask"] = spec.daysMask
        if (spec.marketDays) days["marketDays"] = true
        ref.set(
            days + mapOf(
                "title" to title, "amount" to amount, "type" to type.name, "category" to category,
                "accountId" to accountId, "note" to note, "frequency" to spec.frequency.name,
                "startDate" to spec.start.toString(), "endDate" to (spec.end?.toString() ?: ""),
                "lastGenerated" to (spec.lastGenerated?.toString() ?: ""),
                "active" to active, "remind" to remind
            )
        ).addOnFailureListener(onError)
    }

    fun setRecurringFlags(uid: String, id: String, active: Boolean?, remind: Boolean?, onError: (Throwable) -> Unit) {
        val m = mutableMapOf<String, Any>()
        active?.let { m["active"] = it }
        remind?.let { m["remind"] = it }
        if (m.isNotEmpty()) col(uid, "recurring").document(id).update(m).addOnFailureListener(onError)
    }

    /** Entries already generated stay (they are real history). */
    fun deleteRecurring(uid: String, id: String, onError: (Throwable) -> Unit) {
        col(uid, "recurring").document(id).delete().addOnFailureListener(onError)
    }

    /**
     * Turns the due occurrences into transactions and advances the rule, in ONE atomic batch.
     * Entry ids are deterministic (see Recurrence.transactionId): a second device or a retry overwrites the same
     * documents instead of duplicating them. Returns the commit task (workers may await it with a timeout).
     */
    fun generateRecurring(
        uid: String, rule: RecurringRule, dates: List<LocalDate>, onError: (Throwable) -> Unit
    ): com.google.android.gms.tasks.Task<Void>? {
        if (dates.isEmpty()) return null
        val type = if (rule.type == TxType.INCOME.name) TxType.INCOME else TxType.EXPENSE
        val b = db.batch()
        dates.forEach { d ->
            b.set(
                col(uid, "transactions").document(Recurrence.transactionId(rule.id, d)),
                txMap(rule.amount, type, rule.category, d, rule.note.ifBlank { rule.title }.take(200),
                    rule.accountId, recurringId = rule.id)
            )
        }
        b.update(col(uid, "recurring").document(rule.id), "lastGenerated", dates.max().toString())
        return b.commit().also { it.addOnFailureListener(onError) }
    }

    /** One-shot read for background work: server first, local cache if offline. */
    suspend fun recurringRulesOnce(uid: String): List<RecurringRule> = readOnce(col(uid, "recurring")) { it.toObjects(RecurringRule::class.java) }
    suspend fun debtsOnce(uid: String): List<Debt> = readOnce(col(uid, "debts")) { it.toObjects(Debt::class.java) }
    suspend fun debtPaymentsOnce(uid: String): List<DebtPayment> = readOnce(col(uid, "debtPayments")) { it.toObjects(DebtPayment::class.java) }

    private suspend fun <T> readOnce(q: Query, map: (QuerySnapshot) -> T): T {
        val snap = try {
            kotlinx.coroutines.withTimeout(12_000) { q.get(Source.SERVER).await() }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            q.get(Source.CACHE).await()
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            q.get(Source.CACHE).await()
        }
        return map(snap)
    }

    // ================================================================ Savings goals
    fun saveGoal(uid: String, id: String?, name: String, target: Double, deadline: LocalDate?, createdOn: LocalDate, onError: (Throwable) -> Unit) {
        val ref = col(uid, "goals").let { if (id != null) it.document(id) else it.document() }
        ref.set(
            mapOf("name" to name, "target" to target, "deadline" to (deadline?.toString() ?: ""), "createdOn" to createdOn.toString())
        ).addOnFailureListener(onError)
    }

    /** Deletes the goal and removes the tag from its entries (they stay as ordinary "Savings" expenses). */
    fun deleteGoal(uid: String, goalId: String, taggedTxIds: List<String>, onError: (Throwable) -> Unit) {
        taggedTxIds.chunked(450).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { b.update(col(uid, "transactions").document(it), "goalId", FieldValue.delete()) }
            b.commit().addOnFailureListener(onError)
        }
        col(uid, "goals").document(goalId).delete().addOnFailureListener(onError)
    }

    // ================================================================ No-spend marks
    fun setNoSpend(uid: String, date: LocalDate, on: Boolean, onError: (Throwable) -> Unit) {
        val ref = col(uid, "dayMarks").document(date.toString())
        if (on) ref.set(mapOf("kind" to "NO_SPEND", "date" to date.toString())).addOnFailureListener(onError)
        else ref.delete().addOnFailureListener(onError)
    }

    // ================================================================ CSV import
    class ImportEntry(val id: String, val amount: Double, val type: TxType, val category: String, val date: LocalDate, val note: String)

    /**
     * Queues the imported entries in atomic chunks of 450 and returns the commit tasks. All chunks are queued
     * locally at once, so they survive even if the caller stops waiting (for example while offline).
     * Ids are stable (see StatementImport), so importing a file twice overwrites instead of duplicating.
     */
    fun importTransactions(uid: String, accountId: String, entries: List<ImportEntry>): List<com.google.android.gms.tasks.Task<Void>> =
        entries.chunked(450).map { chunk ->
            val b = db.batch()
            chunk.forEach { e ->
                b.set(col(uid, "transactions").document(e.id), txMap(e.amount, e.type, e.category, e.date, e.note.take(200), accountId))
            }
            b.commit()
        }

    // ================================================================ Habits (legacy Firestore habits, read by the one-time import)
    fun addHabit(uid: String, name: String, onError: (Throwable) -> Unit) {
        col(uid, "habits").document()
            .set(mapOf("name" to name.trim(), "createdAt" to Timestamp.now()))
            .addOnFailureListener(onError)
    }

    /** Doc id = habitId_date, so ticking twice can never create duplicates. */
    fun setHabitDone(uid: String, habitId: String, date: LocalDate, done: Boolean, onError: (Throwable) -> Unit) {
        val ref = col(uid, "habitLogs").document("${habitId}_$date")
        if (done) ref.set(mapOf("habitId" to habitId, "date" to date.toString())).addOnFailureListener(onError)
        else ref.delete().addOnFailureListener(onError)
    }

    fun deleteHabit(uid: String, habitId: String, onError: (Throwable) -> Unit) {
        col(uid, "habits").document(habitId).delete().addOnFailureListener(onError)
        col(uid, "habitLogs").whereEqualTo("habitId", habitId).get()
            .addOnSuccessListener { snap ->
                snap.documents.chunked(450).forEach { chunk ->
                    val b = db.batch()
                    chunk.forEach { b.delete(it.reference) }
                    b.commit().addOnFailureListener(onError)
                }
            }
            .addOnFailureListener(onError)
    }

    companion object {
        // Category names cannot contain "_" (see Validators), so this id can never collide.
        const val OVERALL_ID = "_overall"
    }
}

// app/src/main/java/com/example/financetracker/ui/main/MainViewModel.kt
package com.nerdants.financetracker.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nerdants.financetracker.data.model.*
import com.nerdants.financetracker.data.repository.FinanceRepository
import com.nerdants.financetracker.util.DateFilter
import com.nerdants.financetracker.util.NotificationHelper
import com.nerdants.financetracker.util.toFriendlyMessage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** One ViewModel shared by the top bar, Dashboard and Capture screens. */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = FinanceRepository()
    private val functions = FirebaseFunctions.getInstance()
    private val uid: String = requireNotNull(FirebaseAuth.getInstance().currentUser?.uid) { "Not signed in" }

    private val _filter = MutableStateFlow(DateFilter())
    val filter: StateFlow<DateFilter> = _filter.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private fun <T> Flow<T>.share(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    // ---- Source streams (Firestore, real-time, offline-aware) ----
    val transactions: StateFlow<List<Transaction>> = repo.transactions(uid)
        .catch { _message.value = it.toFriendlyMessage(); emit(emptyList()) }
        .share(emptyList())

    val categories: StateFlow<List<String>> = repo.categories(uid)
        .catch { emit(emptyList()) }
        .map { custom -> (DEFAULT_CATEGORIES + custom).distinctBy { it.lowercase() } }
        .share(DEFAULT_CATEGORIES)

    val budgets: StateFlow<List<Budget>> = repo.budgets(uid)
        .catch { emit(emptyList()) }
        .share(emptyList())

    // ---- Derived state ----
    /** Pinned top-bar totals: all-time. */
    val allTotals: StateFlow<Totals> = transactions.map { Totals.of(it) }.share(Totals())

    private val rangeTx = combine(transactions, _filter) { list, f ->
        val (start, end) = f.bounds()
        list.filter { val t = it.date.toDate().toInstant(); !t.isBefore(start) && t.isBefore(end) }
    }
    val rangeTransactions: StateFlow<List<Transaction>> = rangeTx.share(emptyList())
    val rangeTotals: StateFlow<Totals> = rangeTx.map { Totals.of(it) }.share(Totals())

    val breakdown: StateFlow<List<CategorySpend>> = rangeTx.map { list ->
        list.filter { it.isExpense }
            .groupBy { it.category }
            .map { (cat, items) -> CategorySpend(cat, items.sumOf { it.amount }) }
            .sortedByDescending { it.amount }
    }.share(emptyList())

    /** Budgets are always evaluated against the CURRENT calendar month. */
    val budgetStatuses: StateFlow<List<BudgetStatus>> = combine(transactions, budgets) { tx, budgets ->
        val zone = ZoneId.systemDefault()
        val thisMonth = YearMonth.now()
        val monthExpenses = tx.filter {
            it.isExpense && YearMonth.from(it.date.toDate().toInstant().atZone(zone)) == thisMonth
        }
        budgets.map { b ->
            val overall = b.category.isBlank()
            val spent = monthExpenses
                .filter { overall || it.category.equals(b.category, ignoreCase = true) }
                .sumOf { it.amount }
            BudgetStatus(b.id, if (overall) "Overall" else b.category, b.limit, spent)
        }.sortedBy { it.label }
    }.share(emptyList())

    init {
        // Local notification when a budget threshold is crossed.
        viewModelScope.launch {
            budgetStatuses.collect { list ->
                list.filter { it.exceeded }.forEach { NotificationHelper.notifyBudgetExceeded(getApplication(), it) }
            }
        }
    }

    // ---- Actions ----
    fun setFilter(f: DateFilter) { _filter.value = f }
    fun postMessage(m: String) { _message.value = m }
    fun clearMessage() { _message.value = null }
    private val onError: (Throwable) -> Unit = { _message.value = it.toFriendlyMessage() }

    fun addTransaction(amount: Double, type: TxType, category: String, date: LocalDate, note: String) {
        repo.addTransaction(uid, amount, type, category.trim(), date, note.trim(), onError)
        _message.value = "Saved"
    }

    fun deleteTransaction(id: String) = repo.deleteTransaction(uid, id, onError)
    fun addCategory(name: String) = repo.addCategory(uid, name, onError)
    fun setBudget(category: String?, limit: Double) = repo.setBudget(uid, category, limit, onError)
    fun deleteBudget(id: String) = repo.deleteBudget(uid, id, onError)

    /** Needs the Cloud Function (Blaze). Emails a summary for the current month so far. */
    fun sendMonthlyReport() {
        viewModelScope.launch {
            _message.value = "Requesting report…"
            try {
                functions.getHttpsCallable("sendMonthlyReportNow").call(mapOf("period" to "current")).await()
                _message.value = "Report requested. Check your inbox shortly."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = e.toFriendlyMessage()
            }
        }
    }
}

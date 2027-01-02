// app/src/main/java/com/nerdants/financetracker/ui/main/MainViewModel.kt   (REPLACE)
// Includes the earlier contacts edit (saveDebt contactId). Debt/bill reminders moved to PlannerViewModel.
package com.nerdants.financetracker.ui.main

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.nerdants.financetracker.data.model.*
import com.nerdants.financetracker.data.repository.FinanceRepository
import com.nerdants.financetracker.domain.finance.EntryDrafts
import com.nerdants.financetracker.domain.finance.EntryForm
import com.nerdants.financetracker.domain.finance.TxRow
import com.nerdants.financetracker.domain.finance.isFixedCategory
import com.nerdants.financetracker.domain.finance.startAccount
import com.nerdants.financetracker.domain.finance.visibleCategories
import com.nerdants.financetracker.util.DateFilter
import com.nerdants.financetracker.util.LiveLoads
import com.nerdants.financetracker.util.LoadState
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.NotificationHelper
import com.nerdants.financetracker.util.toFriendlyMessage
import com.nerdants.financetracker.util.toInputString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Shared by the top bar, Dashboard, Add/Edit and Accounts screens. */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = FinanceRepository()
    private val functions = FirebaseFunctions.getInstance()
    private val uid: String = requireNotNull(FirebaseAuth.getInstance().currentUser?.uid) { "Not signed in" }

    private val _filter = MutableStateFlow(DateFilter())
    val filter: StateFlow<DateFilter> = _filter.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** What is typed in the Add tab: a new entry, or the one being edited. */
    private val drafts = EntryDrafts()
    val form: StateFlow<EntryForm> = drafts.form
    fun changeForm(f: EntryForm) = drafts.change(f)

    /** Transaction currently being edited in the Add tab (null = adding a new one). */
    private val _editing = MutableStateFlow<Transaction?>(null)
    val editing: StateFlow<Transaction?> = _editing.asStateFlow()

    private fun <T> Flow<T>.share(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    // ---- Source streams (Firestore, real-time, offline-aware) ----
    private val loads = LiveLoads(setOf("transactions", "accounts")) { _message.value = it.toFriendlyMessage() }
    /** READY once transactions and accounts have arrived. Until then no amounts may be shown. */
    val loadState: StateFlow<LoadState> = loads.state.share(LoadState.LOADING)
    fun retryLoad() = loads.retry()

    val transactions: StateFlow<List<Transaction>> = loads.watch("transactions") { repo.transactions(uid) }
        .share(emptyList())

    /** Framework-free copy of the transactions for search, trends, goals and streaks. */
    val rows: StateFlow<List<TxRow>> = transactions.map { list -> list.map { it.toRow() } }.share(emptyList())

    val categories: StateFlow<List<String>> = repo.categories(uid)
        .catch { emit(emptyList()) }
        .map { stored -> visibleCategories(DEFAULT_CATEGORIES, stored) }
        .share(DEFAULT_CATEGORIES)

    val budgets: StateFlow<List<Budget>> = repo.budgets(uid)
        .catch { emit(emptyList()) }
        .share(emptyList())

    /** Stored accounts, plus the virtual default account until the user edits it (then it is stored). */
    val accounts: StateFlow<List<Account>> = loads.watch("accounts") { repo.accounts(uid) }
        .map { stored ->
            val withDefault = if (stored.any { it.id == DEFAULT_ACCOUNT_ID }) stored else listOf(DEFAULT_ACCOUNT) + stored
            withDefault.sortedWith(compareBy({ it.id != DEFAULT_ACCOUNT_ID }, { it.name.lowercase() }))
        }
        .share(listOf(DEFAULT_ACCOUNT))

    // ---- Derived state ----
    /** Balances are DERIVED (opening + income - spent), so add/edit/delete can never leave them stale. */
    val accountSummaries: StateFlow<List<AccountSummary>> = combine(accounts, transactions) { accs, tx ->
        val known = accs.map { it.id }.toSet()
        val month = YearMonth.now()
        // Transactions pointing at a deleted/unknown account are shown under the default account.
        val byAccount = tx.groupBy { it.effectiveAccountId.takeIf { id -> id in known } ?: DEFAULT_ACCOUNT_ID }
        accs.map { a ->
            val list = byAccount[a.id].orEmpty()
            AccountSummary(
                account = a,
                income = list.filter { it.isIncome }.sumOf { it.amount },
                spent = list.filter { it.isExpense }.sumOf { it.amount },
                spentThisMonth = list.filter {
                    it.isExpense && YearMonth.from(it.date.toCalendarDate()) == month
                }.sumOf { it.amount },
                txCount = list.size,
                debtIn = list.filter { it.isDebtIn }.sumOf { it.amount },
                debtOut = list.filter { it.isDebtOut }.sumOf { it.amount }
            )
        }
    }.share(emptyList())

    /** Pinned top-bar totals (all-time). Balance includes opening balances = sum of account balances. */
    val allTotals: StateFlow<Totals> = combine(transactions, accounts) { tx, accs ->
        Totals.of(tx).copy(
            opening = accs.sumOf { it.openingBalance },
            debtNet = tx.filter { it.isDebtIn }.sumOf { it.amount } - tx.filter { it.isDebtOut }.sumOf { it.amount }
        )
    }.share(Totals())

    private val rangeTx = combine(transactions, _filter) { list, f ->
        list.filter { f.contains(it.date.toCalendarDate()) }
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
        val thisMonth = YearMonth.now()
        val monthExpenses = tx.filter {
            it.isExpense && YearMonth.from(it.date.toCalendarDate()) == thisMonth
        }
        budgets.map { b ->
            val overall = b.category.isBlank()
            val spent = monthExpenses
                .filter { overall || it.category.equals(b.category, ignoreCase = true) }
                .sumOf { it.amount }
            BudgetStatus(b.id, if (overall) "Overall" else b.category, b.limit, spent)
        }.sortedBy { it.label }
    }.share(emptyList())

    // ---- Debts ----
    private val _today = MutableStateFlow(LocalDate.now())
    private val _debtFilter = MutableStateFlow(DebtFilter.ALL)
    val debtFilter: StateFlow<DebtFilter> = _debtFilter.asStateFlow()

    private val debts: StateFlow<List<Debt>> = repo.debts(uid)
        .catch { _message.value = it.toFriendlyMessage(); emit(emptyList()) }
        .share(emptyList())
    private val debtPayments: StateFlow<List<DebtPayment>> = repo.debtPayments(uid)
        .catch { emit(emptyList()) }
        .share(emptyList())

    /** Only needed to move rules when their account is deleted. */
    private val recurringRules: StateFlow<List<RecurringRule>> = repo.recurringRules(uid)
        .catch { emit(emptyList()) }
        .share(emptyList())

    /** Status, paid/remaining and account are all derived here; nothing is stored redundantly. */
    val debtItems: StateFlow<List<DebtUi>> = combine(debts, debtPayments, transactions, _today) { ds, ps, tx, today ->
        val txById = tx.associateBy { it.id }
        val paymentsByDebt = ps.groupBy { it.debtId }
        fun accountOf(source: String, txId: String): String? =
            if (source == DebtSource.ACCOUNT.name) txById[txId]?.accountId?.ifBlank { DEFAULT_ACCOUNT_ID } ?: DEFAULT_ACCOUNT_ID
            else null
        ds.map { d ->
            val pays = paymentsByDebt[d.id].orEmpty().sortedBy { it.date.seconds }
            val paid = pays.sumOf { it.amount }
            val due = d.dueDate.toCalendarDate()
            DebtUi(
                debt = d,
                payments = pays,
                paid = paid,
                status = debtStatus(d.amount, paid, due, today),
                daysToDue = ChronoUnit.DAYS.between(today, due),
                accountId = accountOf(d.source, "debt_${d.id}"),
                paymentAccountIds = pays.associate { it.id to accountOf(it.source, "pay_${it.id}") }
            )
        }.sortedWith(compareBy<DebtUi>({ it.status == DebtStatus.SETTLED }, { it.debt.dueDate.seconds }))
    }.share(emptyList())

    val visibleDebts: StateFlow<List<DebtUi>> = combine(debtItems, _debtFilter) { items, f ->
        when (f) {
            DebtFilter.ALL -> items
            DebtFilter.BORROWED -> items.filter { it.type == DebtType.BORROWED }
            DebtFilter.LENT -> items.filter { it.type == DebtType.LENT }
            DebtFilter.SETTLED -> items.filter { it.status == DebtStatus.SETTLED }
            DebtFilter.OVERDUE -> items.filter { it.status == DebtStatus.OVERDUE }
        }
    }.share(emptyList())

    /** Totals count what is still unpaid (settled debts contribute nothing). */
    val debtSummary: StateFlow<DebtSummary> = debtItems.map { items ->
        val open = items.filter { it.status != DebtStatus.SETTLED }
        DebtSummary(
            owed = open.filter { it.type == DebtType.BORROWED }.sumOf { it.remaining },
            receivable = open.filter { it.type == DebtType.LENT }.sumOf { it.remaining }
        )
    }.share(DebtSummary())

    private val prefs = app.getSharedPreferences("entry", Context.MODE_PRIVATE)
    private val lastAccount = MutableStateFlow(prefs.getString("last_account_$uid", null))
    /** Account a new entry starts with: the one used last. */
    val startAccountId: StateFlow<String> = combine(lastAccount, rows, accounts) { last, r, accs ->
        startAccount(last, r, accs.map { it.id }.toSet(), DEFAULT_ACCOUNT_ID)
    }.share(DEFAULT_ACCOUNT_ID)

    init {
        // Re-evaluate "today" (status / overdue) while the app stays open past midnight.
        viewModelScope.launch { while (true) { delay(60_000); refreshToday() } }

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

    fun addTransaction(
        amount: Double, type: TxType, category: String, date: LocalDate, note: String, accountId: String,
        goalId: String = ""
    ) {
        repo.addTransaction(uid, amount, type, category.trim(), date, note.trim(), accountId, onError, goalId)
        prefs.edit().putString("last_account_$uid", accountId).apply()
        lastAccount.value = accountId
        drafts.clear()
        _message.value = "Saved"
    }

    fun startEdit(t: Transaction) {
        drafts.startEdit(
            EntryForm(t.amount.toInputString(), t.isIncome, t.category, t.effectiveAccountId, t.goalId, t.date.toCalendarDate(), t.note)
        )
        _editing.value = t
    }
    /** Also called when the Add tab is left, so an old entry is never open there by surprise. */
    fun endEdit() { _editing.value = null; drafts.endEdit() }

    fun updateTransaction(
        id: String, amount: Double, type: TxType, category: String, date: LocalDate, note: String, accountId: String,
        goalId: String = ""
    ) {
        val recurringId = transactions.value.firstOrNull { it.id == id }?.recurringId.orEmpty()
        repo.updateTransaction(uid, id, amount, type, category.trim(), date, note.trim(), accountId, onError, goalId, recurringId)
        endEdit()
        _message.value = "Updated"
    }

    fun deleteTransaction(id: String) {
        if (transactions.value.firstOrNull { it.id == id }?.isDebtLinked == true) {
            _message.value = "Delete this entry from the Debts tab so balances stay in sync"
            return
        }
        if (_editing.value?.id == id) endEdit()
        repo.deleteTransaction(uid, id, onError)
        _message.value = "Entry deleted"
    }

    fun addCategory(name: String) = repo.addCategory(uid, name, onError)

    fun categoryUses(name: String): Int = entriesIn(name).size
    private fun entriesIn(name: String) =
        transactions.value.filter { (it.isExpense || it.isIncome) && it.category.equals(name, ignoreCase = true) }

    /** Entries, recurring rules and the budget follow the new name. */
    fun renameCategory(from: String, to: String) { changeCategory(from, to.trim(), rename = true); _message.value = "Category renamed" }

    /** Entries and recurring rules move to [moveTo]; the category's own budget is removed. */
    fun deleteCategory(name: String, moveTo: String) { changeCategory(name, moveTo, rename = false); _message.value = "Category deleted" }

    private fun changeCategory(from: String, to: String, rename: Boolean) {
        if (isFixedCategory(from)) return
        repo.replaceCategory(
            uid, from, to, builtIn = DEFAULT_CATEGORIES.any { it.equals(from, ignoreCase = true) }, rename = rename,
            txIds = entriesIn(from).map { it.id },
            ruleIds = recurringRules.value.filter { it.category.equals(from, ignoreCase = true) }.map { it.id },
            budget = budgets.value.firstOrNull { it.category.equals(from, ignoreCase = true) }, onError = onError
        )
        if (form.value.category.equals(from, ignoreCase = true)) changeForm(form.value.copy(category = to))
    }
    fun setBudget(category: String?, limit: Double) = repo.setBudget(uid, category, limit, onError)

    /** The budget just deleted, offered for Undo. */
    private val _deletedBudget = MutableStateFlow<Budget?>(null)
    val deletedBudget: StateFlow<Budget?> = _deletedBudget.asStateFlow()
    fun deleteBudget(id: String) {
        _deletedBudget.value = budgets.value.firstOrNull { it.id == id }
        repo.deleteBudget(uid, id, onError)
    }
    fun undoDeleteBudget(b: Budget) = setBudget(b.category.ifBlank { null }, b.limit)
    fun clearDeletedBudget(b: Budget) { _deletedBudget.compareAndSet(b, null) }

    fun saveAccount(id: String?, name: String, type: AccountType, openingBalance: Double, creditLimit: Double?) =
        repo.saveAccount(uid, id, name.trim(), type, openingBalance, creditLimit, onError)

    /** Moves the account's transactions and recurring rules to [moveToId] and deletes it. The default account can't be deleted. */
    fun deleteAccount(accountId: String, moveToId: String) {
        if (accountId == DEFAULT_ACCOUNT_ID) { _message.value = "The default account can't be deleted"; return }
        if (accountId == moveToId) return
        val ids = transactions.value.filter { it.accountId == accountId }.map { it.id }
        val ruleIds = recurringRules.value.filter { it.accountId == accountId }.map { it.id }
        repo.deleteAccountAndMove(uid, accountId, moveToId, ids, ruleIds, onError)
        _message.value = "Account deleted"
    }

    // ---- Debt actions ----
    fun refreshToday() {
        val t = LocalDate.now()
        if (t != _today.value) _today.value = t
    }

    fun setDebtFilter(f: DebtFilter) { _debtFilter.value = f }

    /** accountId == null means the source is Cash: the debt is recorded and NO balance changes. */
    fun saveDebt(
        existingId: String?, type: DebtType, counterparty: String, amount: Double,
        date: LocalDate, due: LocalDate, note: String, accountId: String?, contactId: String = ""
    ) {
        val existing = existingId?.let { id -> debtItems.value.firstOrNull { it.debt.id == id } }
        if (existing != null) {
            if (existing.payments.isNotEmpty() && type != existing.type) {
                _message.value = "The type can't change once repayments exist"; return
            }
            if (amount < existing.paid - 0.005) {
                _message.value = "Amount can't be less than the ${Money.format(existing.paid)} already repaid"; return
            }
        }
        repo.saveDebt(uid, existingId, type, counterparty.trim(), amount, date, due, note.trim(), accountId, contactId, onError)
        _message.value = if (existing == null) "Debt saved" else "Debt updated"
    }

    fun deleteDebt(id: String) {
        val ids = debtItems.value.firstOrNull { it.debt.id == id }?.payments?.map { it.id }.orEmpty()
        repo.deleteDebt(uid, id, ids, onError)
        _message.value = "Debt deleted"
    }

    fun addDebtPayment(debtId: String, amount: Double, date: LocalDate, note: String, accountId: String?) {
        val d = debtItems.value.firstOrNull { it.debt.id == debtId } ?: return
        if (amount > d.remaining + 0.005) {
            _message.value = "Repayment can't exceed the remaining ${Money.format(d.remaining)}"; return
        }
        repo.addDebtPayment(uid, d.debt, amount, date, note.trim(), accountId, onError)
        _message.value = "Repayment recorded"
    }

    fun deleteDebtPayment(paymentId: String) {
        repo.deleteDebtPayment(uid, paymentId, onError)
        _message.value = "Repayment removed"
    }

    /** Needs the Cloud Function (Blaze). */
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

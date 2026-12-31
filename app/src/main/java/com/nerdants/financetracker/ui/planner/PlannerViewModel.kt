// app/src/main/java/com/nerdants/financetracker/ui/planner/PlannerViewModel.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.nerdants.financetracker.data.model.*
import com.nerdants.financetracker.data.repository.FinanceRepository
import com.nerdants.financetracker.domain.finance.DebtLite
import com.nerdants.financetracker.domain.finance.Frequency
import com.nerdants.financetracker.domain.finance.Recurrence
import com.nerdants.financetracker.domain.finance.TxRow
import com.nerdants.financetracker.util.toFriendlyMessage
import com.nerdants.financetracker.work.ReminderRunner
import com.nerdants.financetracker.work.toSpec
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Recurring rules, savings goals and no-spend marks (all Firestore, offline-aware), plus the in-app trigger
 * for recurring generation and reminders. [debts] is MainViewModel.debtItems mapped to plain values.
 */
class PlannerViewModel(
    app: Application,
    debts: Flow<List<DebtLite>>
) : AndroidViewModel(app) {

    private val repo = FinanceRepository()
    private val uid: String = requireNotNull(FirebaseAuth.getInstance().currentUser?.uid) { "Not signed in" }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }
    private val onError: (Throwable) -> Unit = { _message.value = it.toFriendlyMessage() }

    private fun <T> Flow<T>.share(initial: T): StateFlow<T> = stateIn(viewModelScope, SharingStarted.Eagerly, initial)

    val rules: StateFlow<List<RecurringRule>> = repo.recurringRules(uid)
        .catch { _message.value = it.toFriendlyMessage(); emit(emptyList()) }
        .map { list -> list.sortedWith(compareBy({ !it.active }, { it.title.lowercase() })) }
        .share(emptyList())

    val goals: StateFlow<List<Goal>> = repo.goals(uid)
        .catch { _message.value = it.toFriendlyMessage(); emit(emptyList()) }
        .map { list -> list.sortedBy { it.createdOn } }
        .share(emptyList())

    /** Marks from the last 400 days: enough for streaks, small enough to stay cheap. */
    val noSpendDays: StateFlow<Set<LocalDate>> = repo.dayMarks(uid, LocalDate.now().minusDays(400).toString())
        .catch { emit(emptyList()) }
        .map { list -> list.filter { it.kind == "NO_SPEND" }.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.toSet() }
        .share(emptySet())

    /** Rule+date combinations already tried this session, so a rejected write can never loop. */
    private val attempted = HashSet<String>()

    init {
        // 1) Add recurring entries that came due (also catches up months missed while the app was closed).
        viewModelScope.launch {
            rules.collect { list ->
                val today = LocalDate.now()
                for (rule in list.filter { it.active }) {
                    val spec = rule.toSpec() ?: continue
                    val due = Recurrence.due(spec, today)
                    if (due.isEmpty()) continue
                    if (!attempted.add(attemptKey(rule, due.last()))) continue
                    repo.generateRecurring(uid, rule, due, onError)
                    if (due.size > 1) _message.value = "Added ${due.size} entries for \"${rule.title}\""
                }
            }
        }
        // 2) Bill and debt reminders whenever the data changes (each one is shown once, see NotificationHelper.notifyOnce).
        viewModelScope.launch {
            combine(rules, debts) { r, d -> r to d }.collect { (r, d) ->
                ReminderRunner.run(getApplication(), r, d)
            }
        }
        // 3) Keep "today" fresh if the app stays open past midnight.
        viewModelScope.launch {
            var day = LocalDate.now()
            while (true) {
                delay(60_000)
                val now = LocalDate.now()
                if (now != day) { day = now; attempted.clear(); triggerRegeneration() }
            }
        }
    }

    private fun attemptKey(rule: RecurringRule, last: LocalDate) =
        "${rule.id}|${rule.startDate}|${rule.frequency}|${rule.lastGenerated}|$last"

    private fun triggerRegeneration() {
        val today = LocalDate.now()
        for (rule in rules.value.filter { it.active }) {
            val spec = rule.toSpec() ?: continue
            val due = Recurrence.due(spec, today)
            if (due.isNotEmpty() && attempted.add(attemptKey(rule, due.last()))) repo.generateRecurring(uid, rule, due, onError)
        }
    }

    // ------------------------------------------------------------------ recurring
    fun saveRule(
        existing: RecurringRule?, title: String, amount: Double, type: TxType, category: String, accountId: String,
        note: String, frequency: Frequency, start: LocalDate, end: LocalDate?, remind: Boolean
    ) {
        if (end != null && end.isBefore(start)) { _message.value = "The end date can't be before the start date"; return }
        // Changing the start date or frequency re-bases the schedule: forget what was generated so nothing is skipped or doubled.
        val rebased = existing != null && (existing.startDate != start.toString() || existing.frequency != frequency.name)
        val last = if (existing == null || rebased) null else existing.toSpec()?.lastGenerated
        repo.saveRecurring(
            uid, existing?.id, title.trim(), amount, type, category.trim(), accountId, note.trim(), frequency.name,
            start, end, last, existing?.active ?: true, remind, onError
        )
        _message.value = if (existing == null) "Recurring rule saved" else "Recurring rule updated"
    }

    fun setRuleActive(rule: RecurringRule, active: Boolean) = repo.setRecurringFlags(uid, rule.id, active, null, onError)
    fun setRuleRemind(rule: RecurringRule, remind: Boolean) = repo.setRecurringFlags(uid, rule.id, null, remind, onError)

    fun deleteRule(rule: RecurringRule) {
        repo.deleteRecurring(uid, rule.id, onError)
        _message.value = "Rule deleted. Entries already added stay in your history"
    }

    // ------------------------------------------------------------------ goals
    fun saveGoal(existing: Goal?, name: String, target: Double, deadline: LocalDate?) {
        if (deadline != null && existing == null && deadline.isBefore(LocalDate.now())) {
            _message.value = "The deadline can't be in the past"; return
        }
        val created = existing?.createdOn?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
        repo.saveGoal(uid, existing?.id, name.trim(), target, deadline, created, onError)
        _message.value = if (existing == null) "Goal saved" else "Goal updated"
    }

    fun deleteGoal(goal: Goal, taggedTxIds: List<String>) {
        repo.deleteGoal(uid, goal.id, taggedTxIds, onError)
        _message.value = "Goal deleted. Its entries stay as ordinary savings"
    }

    /** Putting money in = a "Savings" expense tagged to the goal; taking it back = an income entry tagged to it. */
    fun addToGoal(goal: Goal, amount: Double, withdraw: Boolean, accountId: String, date: LocalDate) {
        repo.addTransaction(
            uid, amount, if (withdraw) TxType.INCOME else TxType.EXPENSE, "Savings", date,
            (if (withdraw) "Withdrawn from goal: " else "Saved for goal: ") + goal.name.take(40), accountId, onError, goal.id
        )
        _message.value = if (withdraw) "Withdrawal recorded" else "Saved"
    }

    // ------------------------------------------------------------------ money habits
    fun setNoSpend(date: LocalDate, on: Boolean) {
        if (date.isAfter(LocalDate.now())) return
        repo.setNoSpend(uid, date, on, onError)
    }
}

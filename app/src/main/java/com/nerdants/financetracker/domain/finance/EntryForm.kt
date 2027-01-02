// app/src/main/java/com/nerdants/financetracker/domain/finance/EntryForm.kt   (pure Kotlin)
package com.nerdants.financetracker.domain.finance

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** What is typed in the Add screen. Empty [accountId] = the account used last; null [date] = today. */
data class EntryForm(
    val amount: String = "", val isIncome: Boolean = false, val category: String = "", val accountId: String = "",
    val goalId: String = "", val date: LocalDate? = null, val note: String = "", val submitted: Boolean = false
)

/**
 * Keeps a half-typed NEW entry while the user looks at other tabs, and keeps it apart from an entry being EDITED.
 * Leaving an edit always ends it, so "Add" can never overwrite an old entry.
 */
class EntryDrafts {
    private val _form = MutableStateFlow(EntryForm())
    val form: StateFlow<EntryForm> = _form.asStateFlow()
    private var draft: EntryForm? = null             // the new entry, set aside during an edit

    fun change(f: EntryForm) { _form.value = f }

    fun startEdit(f: EntryForm) {
        if (draft == null) draft = _form.value
        _form.value = f
    }

    fun endEdit() {
        draft?.let { _form.value = it }
        draft = null
    }

    /** After saving a new entry. */
    fun clear() { _form.value = EntryForm(isIncome = _form.value.isIncome) }
}

/** The account to start with: the one used last, else the one most of the latest typed entries use. */
fun startAccount(lastUsed: String?, rows: List<TxRow>, known: Set<String>, default: String): String =
    lastUsed?.takeIf { it in known }
        ?: rows.filter { (it.isExpense || it.isIncome) && !it.automatic && !it.debtLinked && it.accountId in known }.sortedByDescending { it.date }.take(10)
            .groupingBy { it.accountId }.eachCount().maxByOrNull { it.value }?.key
        ?: default

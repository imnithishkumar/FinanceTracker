// app/src/main/java/com/nerdants/financetracker/ui/planner/TransactionsScreen.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.domain.finance.SortOrder
import com.nerdants.financetracker.domain.finance.TxQuery
import com.nerdants.financetracker.domain.finance.TxRow
import com.nerdants.financetracker.domain.finance.TxSearch
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.components.TransactionRow
import com.nerdants.financetracker.ui.components.goalNote
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.plural
import java.time.LocalDate

private const val ALL = "All"

private enum class DatePreset(val label: String) { ALL_TIME("All time"), THIS_MONTH("This month"), LAST_3("Last 3 months"), THIS_YEAR("This year") }

/** Search and filter over ALL transactions (not only the dashboard's date range). Tap a row to edit it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(vm: MainViewModel, onEdit: (Transaction) -> Unit) {
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }

    var text by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("ALL") }          // ALL / INCOME / EXPENSE / GOAL / DEBT
    var category by rememberSaveable { mutableStateOf(ALL) }
    var accountId by rememberSaveable { mutableStateOf(ALL) }
    var preset by rememberSaveable { mutableStateOf(DatePreset.ALL_TIME) }
    var sort by rememberSaveable { mutableStateOf(SortOrder.DATE_DESC) }
    var showFilters by rememberSaveable { mutableStateOf(false) }

    val today = LocalDate.now()
    val query = TxQuery(
        text = text,
        types = when (type) { "INCOME" -> setOf("INCOME"); "EXPENSE" -> setOf("EXPENSE"); "GOAL" -> setOf("GOAL"); "DEBT" -> setOf("DEBT_IN", "DEBT_OUT"); else -> emptySet() },
        category = category.takeIf { it != ALL },
        accountId = accountId.takeIf { it != ALL },
        from = when (preset) {
            DatePreset.ALL_TIME -> null
            DatePreset.THIS_MONTH -> today.withDayOfMonth(1)
            DatePreset.LAST_3 -> today.minusMonths(2).withDayOfMonth(1)
            DatePreset.THIS_YEAR -> today.withDayOfYear(1)
        },
        to = null,
        sort = sort
    )
    val results: List<TxRow> = remember(rows, query, accountNames) { TxSearch.filter(rows, query) { accountNames[it] ?: "Default account" } }
    val totals = remember(results) { TxSearch.totals(results) }
    val byId = remember(transactions) { transactions.associateBy { it.id } }

    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            AppTextField(
                value = text, onValueChange = { text = it.take(80) }, singleLine = true,
                label = { Text("Search note, category, amount") },
                trailingIcon = {
                    if (text.isNotEmpty()) IconButton(onClick = { text = "" }) { Icon(Icons.Default.Close, "Clear search") }
                    else Icon(Icons.Default.Search, null)
                },
                supportingText = { Text("Try: swiggy · 1200 · >500 · 100-500 · \"big basket\"") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All", "EXPENSE" to "Expenses", "INCOME" to "Income", "GOAL" to "Savings", "DEBT" to "Debts").forEach { (k, l) ->
                    AppFilterChip(selected = type == k, onClick = { type = k }, label = { Text(l) })
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppOutlinedButton(onClick = { showFilters = !showFilters }) { Text(if (showFilters) "Hide filters" else "More filters") }
                if (query.isActive) AppOutlinedButton(onClick = {
                    text = ""; type = "ALL"; category = ALL; accountId = ALL; preset = DatePreset.ALL_TIME
                }) { Text("Reset") }
            }
        }
        if (showFilters) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DropdownField("Category", category, listOf(ALL) + categories, { category = it })
                        DropdownField("Account / card", if (accountId == ALL) ALL else accountNames[accountId].orEmpty(),
                            listOf(ALL) + accounts.map { it.name },
                            { name -> accountId = accounts.firstOrNull { it.name == name }?.id ?: ALL })
                        DropdownField("Period", preset.label, DatePreset.entries.map { it.label },
                            { l -> preset = DatePreset.entries.first { it.label == l } })
                        DropdownField("Sort by", sort.label, SortOrder.entries.map { it.label },
                            { l -> sort = SortOrder.entries.first { it.label == l } })
                    }
                }
            }
        }
        item {
            Text(
                plural(totals.count, "entry", "entries") + " · In ${Money.format(totals.income)} · Out ${Money.format(totals.expense)}" +
                    if (totals.saved != 0.0) " · Saved ${Money.format(totals.saved)}" else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (transactions.isEmpty()) {
            item { EmptyState("No transactions yet", "Add one from the Add tab, or import a bank statement from Accounts > Import.") }
        } else if (results.isEmpty()) {
            item { EmptyState("No matches", "Nothing matches your search and filters. Try fewer words or tap Reset.") }
        }
        items(results, key = { it.id }) { r ->
            val t = byId[r.id]
            TransactionRow(
                r.category,
                listOfNotNull(r.date.pretty(), (accountNames[r.accountId] ?: "Default account") + if (r.isTransfer) " → " + (accountNames[r.toAccountId] ?: "card") else "", goalNote(r.isGoalMove, r.isExpense), r.note.ifBlank { null }).joinToString(" · "),
                r.amount, inflow = if (r.isTransfer || r.isGoalMove) null else r.isIncome || r.type == "DEBT_IN", onClick = t?.let { { onEdit(it) } }
            )
        }
    }
}

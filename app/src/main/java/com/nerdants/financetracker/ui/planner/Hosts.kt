// app/src/main/java/com/nerdants/financetracker/ui/planner/Hosts.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.ui.accounts.AccountsScreen
import com.nerdants.financetracker.ui.dashboard.DashboardScreen
import com.nerdants.financetracker.ui.main.MainViewModel

private enum class DashSection(val label: String) { OVERVIEW("Overview"), TRANSACTIONS("Search"), TRENDS("Trends") }
private enum class MoneySection(val label: String) { ACCOUNTS("Accounts"), GOALS("Goals"), RECURRING("Recurring"), IMPORT("Import") }

/** Dashboard tab: the existing overview plus a searchable list and the trends charts. */
@Composable
fun DashboardHost(vm: MainViewModel, onEdit: (Transaction) -> Unit) {
    var section by rememberSaveable { mutableStateOf(DashSection.OVERVIEW) }
    Column(Modifier.fillMaxSize()) {
        ChipRow(DashSection.entries, section, { it.label }, { section = it })
        Box(Modifier.weight(1f)) {
            when (section) {
                DashSection.OVERVIEW -> DashboardScreen(vm, onEdit)
                DashSection.TRANSACTIONS -> TransactionsScreen(vm, onEdit)
                DashSection.TRENDS -> TrendsScreen(vm)
            }
        }
    }
}

/** Accounts tab: accounts and cards, savings goals, recurring entries and CSV import. */
@Composable
fun MoneyHost(vm: MainViewModel, planner: PlannerViewModel) {
    var section by rememberSaveable { mutableStateOf(MoneySection.ACCOUNTS) }
    val importVm: ImportViewModel = viewModel(factory = importViewModelFactory(vm))
    Column(Modifier.fillMaxSize()) {
        ChipRow(MoneySection.entries, section, { it.label }, { section = it })
        Box(Modifier.weight(1f)) {
            when (section) {
                MoneySection.ACCOUNTS -> AccountsScreen(vm)
                MoneySection.GOALS -> GoalsScreen(vm, planner)
                MoneySection.RECURRING -> RecurringScreen(vm, planner)
                MoneySection.IMPORT -> ImportScreen(vm, importVm, onFinished = { section = MoneySection.ACCOUNTS })
            }
        }
    }
}

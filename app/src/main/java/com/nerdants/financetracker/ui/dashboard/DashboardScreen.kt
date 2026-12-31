// app/src/main/java/com/example/financetracker/ui/dashboard/DashboardScreen.kt
package com.nerdants.financetracker.ui.dashboard

import com.nerdants.financetracker.ui.design.*

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.BudgetStatus
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.data.model.effectiveAccountId
import com.nerdants.financetracker.data.model.isDebtLinked
import com.nerdants.financetracker.data.model.isInflow
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.*
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private const val OVERALL_LABEL = "Overall (all categories)"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(vm: MainViewModel, onEdit: (Transaction) -> Unit) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val rangeTotals by vm.rangeTotals.collectAsStateWithLifecycle()
    val breakdown by vm.breakdown.collectAsStateWithLifecycle()
    val rangeTx by vm.rangeTransactions.collectAsStateWithLifecycle()
    val statuses by vm.budgetStatuses.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val ctx = LocalContext.current

    var showRangePicker by remember { mutableStateOf(false) }
    var showBudget by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Transaction?>(null) }

    val exceeded = statuses.filter { it.exceeded }
    val totalSpent = breakdown.sumOf { it.amount }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ---- Date range filter ----
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RangePreset.entries.forEach { p ->
                        AppFilterChip(
                            selected = filter.preset == p,
                            onClick = { if (p == RangePreset.CUSTOM) showRangePicker = true else vm.setFilter(DateFilter(p)) },
                            label = { Text(p.label) }
                        )
                    }
                }
                Text(filter.label(), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // ---- Range totals ----
        item {
            AppCard {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    LabeledAmount("Income (range)", rangeTotals.income)
                    LabeledAmount("Expenses (range)", rangeTotals.expense)
                    LabeledAmount("Net (range)", rangeTotals.balance)
                }
            }
        }

        // ---- Budget warnings ----
        if (exceeded.isNotEmpty()) {
            item {
                AppCard(tint = MaterialTheme.colorScheme.error) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error)
                            Text("Budget exceeded this month", fontWeight = FontWeight.Bold)
                        }
                        exceeded.forEach {
                            Text("${it.label}: ${Money.format(it.spent)} of ${Money.format(it.limit)}")
                        }
                    }
                }
            }
        }

        // ---- Budgets ----
        item {
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Monthly budgets", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showBudget = true }) { Text("Set budget") }
                    }
                    if (statuses.isEmpty()) Text("No budgets yet.", style = MaterialTheme.typography.bodySmall)
                    statuses.forEach { s -> BudgetRow(s, onDelete = { vm.deleteBudget(s.id) }) }
                }
            }
        }

        // ---- Expense breakdown ----
        item {
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Expenses by category", style = MaterialTheme.typography.titleMedium)
                    if (breakdown.isEmpty()) {
                        Text("No expenses in this range.")
                    } else {
                        val top = breakdown.first()
                        AppCard(tint = MaterialTheme.colorScheme.tertiary) {
                            Text(
                                "Highest spending: ${top.category} — ${Money.format(top.amount)} (${(top.amount / totalSpent * 100).toInt()}%)",
                                Modifier.padding(12.dp), fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            DonutChart(breakdown, Modifier.size(180.dp))
                        }
                        breakdown.forEachIndexed { i, c ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(ChartPalette[i % ChartPalette.size]))
                                Text(c.category + if (i == 0) "  ▲ highest" else "", Modifier.weight(1f),
                                    fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal)
                                Text(Money.format(c.amount), fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
        }

        // ---- Export ----
        item {
            AppCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Export (current range)", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppOutlinedButton(enabled = rangeTx.isNotEmpty(), onClick = {
                            CsvExporter.share(ctx, CsvExporter.build(rangeTx))
                        }) { Text("Share CSV") }
                        AppOutlinedButton(enabled = rangeTx.isNotEmpty(), onClick = {
                            val csv = CsvExporter.build(rangeTx)
                            if (CsvExporter.saveToDownloads(ctx, csv)) vm.postMessage("Saved to Downloads")
                            else CsvExporter.share(ctx, csv)   // Android 7-9: use share sheet
                        }) { Text("Save to Downloads") }
                    }
                }
            }
        }

        // ---- Transactions ----
        item { Text("Transactions", style = MaterialTheme.typography.titleMedium) }
        if (rangeTx.isEmpty()) item { Text("Nothing here yet. Use the Add tab.") }
        items(rangeTx, key = { it.id }) { t ->
            TxRow(
                t,
                accountName = accountNames[t.effectiveAccountId] ?: "Default account",
                onEdit = { onEdit(t) },
                onDelete = { deleteTarget = t }
            )
        }
    }

    // ---- Dialogs ----
    if (showRangePicker) {
        val st = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(
                    enabled = st.selectedStartDateMillis != null,
                    onClick = {
                        val s = st.selectedStartDateMillis!!
                        val e = st.selectedEndDateMillis ?: s
                        fun ld(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.setFilter(DateFilter(RangePreset.CUSTOM, ld(s), ld(e)))
                        showRangePicker = false
                    }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showRangePicker = false }) { Text("Cancel") } }
        ) { DateRangePicker(state = st, modifier = Modifier.height(480.dp)) }
    }

    if (showBudget) {
        BudgetDialog(
            categories = categories,
            onDismiss = { showBudget = false },
            onSave = { cat, limit -> vm.setBudget(cat, limit); showBudget = false }
        )
    }

    deleteTarget?.let { t ->
        AppAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete transaction?") },
            text = { Text("${t.category} · ${Money.format(t.amount)}") },
            confirmButton = { TextButton(onClick = { vm.deleteTransaction(t.id); deleteTarget = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LabeledAmount(label: String, value: Double) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(Money.formatWhole(value), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BudgetRow(s: BudgetStatus, onDelete: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text("${Money.formatWhole(s.spent)} / ${Money.formatWhole(s.limit)}",
                color = if (s.exceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Remove budget") }
        }
        LinearProgressIndicator(
            progress = { s.fraction.coerceIn(0f, 1f) },
            color = if (s.exceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun TxRow(t: Transaction, accountName: String, onEdit: () -> Unit, onDelete: () -> Unit) {
    val date = t.date.toDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofPattern("d MMM"))
    AppCard(Modifier.fillMaxWidth()) {
        ListItem(
            modifier = Modifier.clickable(onClick = onEdit),
            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
            headlineContent = { Text(t.category) },
            supportingContent = {
                Text(listOfNotNull(date, accountName, t.note.ifBlank { null }).joinToString(" · "), maxLines = 1)
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (if (t.isInflow) "+" else "−") + Money.format(t.amount),
                        color = if (t.isInflow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                    // entries owned by a debt are removed from the Debts tab (keeps balances consistent)
                    if (!t.isDebtLinked) IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Delete") }
                }
            }
        )
    }
}

@Composable
private fun BudgetDialog(categories: List<String>, onDismiss: () -> Unit, onSave: (String?, Double) -> Unit) {
    var target by remember { mutableStateOf(OVERALL_LABEL) }
    var limit by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    val parsed = Validators.amountOrNull(limit)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set monthly budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DropdownField("Applies to", target, listOf(OVERALL_LABEL) + categories, { target = it })
                AppTextField(
                    value = limit,
                    onValueChange = { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) limit = v },
                    label = { Text("Limit") }, singleLine = true,
                    isError = submitted && parsed == null,
                    supportingText = { if (submitted && parsed == null) Text("Enter an amount greater than 0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (parsed != null) onSave(if (target == OVERALL_LABEL) null else target, parsed)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

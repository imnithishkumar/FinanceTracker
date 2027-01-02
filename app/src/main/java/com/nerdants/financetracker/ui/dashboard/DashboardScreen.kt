// app/src/main/java/com/example/financetracker/ui/dashboard/DashboardScreen.kt
package com.nerdants.financetracker.ui.dashboard

import com.nerdants.financetracker.ui.design.*

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.toCalendarDate
import com.nerdants.financetracker.data.model.BudgetStatus
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.data.model.effectiveAccountId
import com.nerdants.financetracker.data.model.isExpense
import com.nerdants.financetracker.data.model.isGoalMove
import com.nerdants.financetracker.data.model.isInflow
import com.nerdants.financetracker.data.model.isTransfer
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.components.TransactionRow
import com.nerdants.financetracker.ui.components.goalNote
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.*
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private const val RECENT = 5
private val DAY_FMT = DateTimeFormatter.ofPattern("d MMM")
private const val OVERALL_LABEL = "Overall (all categories)"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    var showRangePicker by remember { mutableStateOf(false) }
    var showBudget by remember { mutableStateOf(false) }
    var editBudget by remember { mutableStateOf<BudgetStatus?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }

    val exceeded = statuses.filter { it.exceeded }
    val totalSpent = breakdown.sumOf { it.amount }

    LazyColumn(
        contentPadding = screenPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ---- Date range filter ----
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            AppCard(Modifier.fillMaxWidth()) {
                AmountRow(Modifier.fillMaxWidth().padding(16.dp)) {
                    LabeledAmount("Income", rangeTotals.income, AppDesign.colors.income)
                    LabeledAmount("Expenses", rangeTotals.expense, AppDesign.colors.expense)
                    if (rangeTotals.saved != 0.0) LabeledAmount("Saved", rangeTotals.saved)
                    LabeledAmount("Net", rangeTotals.balance)
                }
            }
        }

        // ---- Latest transactions ----
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Latest transactions", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (rangeTx.size > RECENT) TextButton(onClick = { showAll = !showAll }) {
                    Text(if (showAll) "Show less" else "Show all (${rangeTx.size})")
                }
            }
        }
        if (rangeTx.isEmpty()) item { Text("No entries in this period. Tap Add to record one.") }
        items(if (showAll) rangeTx else rangeTx.take(RECENT), key = { it.id }) { t ->
            TransactionRow(
                t.category,
                listOfNotNull(t.date.toCalendarDate().format(DAY_FMT), (accountNames[t.effectiveAccountId] ?: "Default account") + if (t.isTransfer) " → " + (accountNames[t.toAccountId] ?: "card") else "", goalNote(t.isGoalMove, t.isExpense), t.note.ifBlank { null }).joinToString(" · "),
                t.amount, if (t.isTransfer || t.isGoalMove) null else t.isInflow, onClick = { onEdit(t) }
            )
        }

        // ---- Budget warnings ----
        if (exceeded.isNotEmpty()) {
            item {
                AppCard(Modifier.fillMaxWidth(), tint = MaterialTheme.colorScheme.error) {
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
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SideOrBelow(Modifier.fillMaxWidth(), side = { TextButton(onClick = { showBudget = true }) { Text("Set budget") } }) {
                        Text("Monthly budgets", style = MaterialTheme.typography.titleMedium)
                    }
                    if (statuses.isEmpty()) Text("No budgets yet.", style = MaterialTheme.typography.bodySmall)
                    statuses.forEach { s -> BudgetRow(s, onEdit = { editBudget = s }) }
                }
            }
        }

        // ---- Expense breakdown ----
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Expenses by category", style = MaterialTheme.typography.titleMedium)
                    if (breakdown.isEmpty()) {
                        Text("No expenses in this range.")
                    } else {
                        val top = breakdown.first()
                        AppCard(Modifier.fillMaxWidth(), tint = MaterialTheme.colorScheme.tertiary) {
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

    if (showBudget || editBudget != null) {
        val close = { showBudget = false; editBudget = null }
        BudgetDialog(
            categories = categories, existing = editBudget, onDismiss = close,
            onSave = { cat, limit -> vm.setBudget(cat, limit); close() },
            onRemove = { vm.deleteBudget(it.id); close() }
        )
    }
}

@Composable
private fun LabeledAmount(label: String, value: Double, color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(Money.formatWhole(value), fontWeight = FontWeight.Bold, color = color)
    }
}

/** A tap opens the budget, where its limit can be changed or the budget removed. */
@Composable
internal fun BudgetRow(s: BudgetStatus, onEdit: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Edit budget", role = Role.Button, onClick = onEdit).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SideOrBelow(Modifier.fillMaxWidth(), side = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${Money.formatWhole(s.spent)} / ${Money.formatWhole(s.limit)}", color = if (s.exceeded) cs.error else cs.onSurface)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
            }
        }) { Text(s.label, fontWeight = FontWeight.Medium) }
        LinearProgressIndicator(
            progress = { s.fraction.coerceIn(0f, 1f) },
            color = if (s.exceeded) cs.error else cs.primary,
            trackColor = cs.onSurface.copy(alpha = 0.14f),
            drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** [existing]: change its limit or remove it. What it applies to stays fixed. */
@Composable
internal fun BudgetDialog(
    categories: List<String>, existing: BudgetStatus? = null, onDismiss: () -> Unit,
    onSave: (String?, Double) -> Unit, onRemove: (BudgetStatus) -> Unit = {}
) {
    val overall = existing?.label == "Overall"
    var target by remember { mutableStateOf(if (existing == null || overall) OVERALL_LABEL else existing.label) }
    var limit by remember { mutableStateOf(existing?.limit?.toInputString().orEmpty()) }
    var submitted by remember { mutableStateOf(false) }
    val parsed = Validators.amountOrNull(limit)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Set monthly budget" else if (overall) "Overall budget" else "${existing.label} budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (existing == null) DropdownField("Applies to", target, listOf(OVERALL_LABEL) + categories, { target = it })
                AppTextField(
                    value = limit,
                    onValueChange = { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) limit = v },
                    label = { Text("Limit per month") }, singleLine = true,
                    isError = submitted && parsed == null,
                    supportingText = if (submitted && parsed == null) { { Text("Enter an amount greater than 0") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                if (existing != null) TextButton(onClick = { onRemove(existing) }) { Text("Remove budget", color = MaterialTheme.colorScheme.error) }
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

// app/src/main/java/com/nerdants/financetracker/ui/planner/GoalsScreen.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.DEFAULT_ACCOUNT_ID
import com.nerdants.financetracker.data.model.Goal
import com.nerdants.financetracker.domain.finance.GoalProgress
import com.nerdants.financetracker.domain.finance.GoalStatus
import com.nerdants.financetracker.domain.finance.Goals
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.Validators
import com.nerdants.financetracker.util.plural
import com.nerdants.financetracker.util.toInputString
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalsScreen(vm: MainViewModel, planner: PlannerViewModel) {
    val goals by planner.goals.collectAsStateWithLifecycle()
    val rows by vm.rows.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    var editor by remember { mutableStateOf<Goal?>(null) }
    var creating by remember { mutableStateOf(false) }
    var contribute by remember { mutableStateOf<Goal?>(null) }
    var delete by remember { mutableStateOf<Goal?>(null) }
    val today = LocalDate.now()
    val c = AppDesign.colors

    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            AppButton(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("New savings goal") }
        }
        if (goals.isEmpty()) item {
            EmptyState("No goals yet", "Set a target and a deadline, then add money to the goal. Entries you tag to a goal count towards it.")
        }
        items(goals, key = { it.id }) { g ->
            val saved = remember(rows, g.id) { Goals.saved(rows, g.id) }
            val p = Goals.progress(
                g.target, saved, runCatching { LocalDate.parse(g.createdOn) }.getOrDefault(today),
                g.deadline.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, today
            )
            val statusColor = when (p.status) {
                GoalStatus.ACHIEVED, GoalStatus.ON_TRACK -> c.income
                GoalStatus.BEHIND -> c.warning
                GoalStatus.MISSED -> c.expense
                GoalStatus.OPEN, GoalStatus.STARTING -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SideOrBelow(Modifier.fillMaxWidth(), side = { Text(p.status.label, color = statusColor, fontWeight = FontWeight.SemiBold) }) {
                        Text(g.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    SolidProgress(p.fraction, if (p.status == GoalStatus.MISSED) c.expense else c.income)
                    Text("${Money.format(p.saved)} of ${Money.format(p.target)}  (${(p.fraction * 100).toInt()}%)")
                    GoalDetails(p)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AppOutlinedButton(onClick = { contribute = g }) { Text("Add money") }
                        TextButton(onClick = { editor = g }) { Text("Edit") }
                        TextButton(onClick = { delete = g }) { Text("Delete") }
                    }
                }
            }
        }
    }

    if (creating || editor != null) {
        GoalDialog(editor, onDismiss = { creating = false; editor = null }) { name, target, deadline ->
            planner.saveGoal(editor, name, target, deadline); creating = false; editor = null
        }
    }
    contribute?.let { g ->
        ContributeDialog(g, vm, onDismiss = { contribute = null }) { amount, withdraw, accountId, date ->
            planner.addToGoal(g, amount, withdraw, accountId, date); contribute = null
        }
    }
    delete?.let { g ->
        AppAlertDialog(
            onDismissRequest = { delete = null },
            title = { Text("Delete goal?") },
            text = { Text("\"${g.name}\" will be removed. Money you already put in stays in your history. Without the goal it counts as spending.") },
            confirmButton = {
                TextButton(onClick = {
                    planner.deleteGoal(g, vm.transactions.value.filter { it.goalId == g.id }.map { it.id }); delete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { delete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun GoalDetails(p: GoalProgress) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when (p.status) {
        GoalStatus.ACHIEVED -> Text("Goal reached. Well done!", color = muted)
        GoalStatus.OPEN -> Text("${Money.format(p.remaining)} to go · no deadline", color = muted)
        GoalStatus.MISSED -> Text("${Money.format(p.remaining)} still to go. The deadline has passed; edit the goal to set a new one.", color = muted)
        else -> {
            Text("${Money.format(p.remaining)} to go · ${plural(p.daysLeft ?: 0, "day")} left", color = muted)
            p.perMonthNeeded?.let { Text("Needs about ${Money.format(it)} a month (${Money.format(p.perWeekNeeded ?: 0.0)} a week)", color = muted) }
            if (p.status == GoalStatus.BEHIND && p.expectedByNow != null)
                Text("By now the plan expects ${Money.format(p.expectedByNow)}", color = muted)
        }
    }
}

@Composable
private fun GoalDialog(existing: Goal?, onDismiss: () -> Unit, onSave: (String, Double, LocalDate?) -> Unit) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var target by remember { mutableStateOf(existing?.target?.toInputString().orEmpty()) }
    var deadline by remember { mutableStateOf(existing?.deadline?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }) }
    var submitted by remember { mutableStateOf(false) }
    val amount = Validators.amountOrNull(target)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New goal" else "Edit goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(name, { name = it.take(40) }, singleLine = true, label = { Text("Goal name") },
                    isError = submitted && name.isBlank(), supportingText = if (submitted && name.isBlank()) { { Text("Required") } } else null)
                AppTextField(target, { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) target = v },
                    singleLine = true, label = { Text("Target amount") }, isError = submitted && amount == null,
                    supportingText = if (submitted && amount == null) { { Text("Enter an amount greater than 0") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                DateField("Deadline (optional)", deadline, { deadline = it }, allowClear = true, placeholder = "No deadline")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (name.isNotBlank() && amount != null) onSave(name, amount, deadline)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContributeDialog(goal: Goal, vm: MainViewModel, onDismiss: () -> Unit, onSave: (Double, Boolean, String, LocalDate) -> Unit) {
    val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
    var amount by remember { mutableStateOf("") }
    var withdraw by remember { mutableStateOf(false) }
    var accountId by remember { mutableStateOf(DEFAULT_ACCOUNT_ID) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var submitted by remember { mutableStateOf(false) }
    val parsed = Validators.amountOrNull(amount)
    val selected = summaries.firstOrNull { it.account.id == accountId } ?: summaries.firstOrNull()
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(goal.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterChip(!withdraw, { withdraw = false }, { Text("Add money") })
                    AppFilterChip(withdraw, { withdraw = true }, { Text("Take money back") })
                }
                AppTextField(amount, { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) amount = v },
                    singleLine = true, label = { Text("Amount") }, isError = submitted && parsed == null,
                    supportingText = if (submitted && parsed == null) { { Text("Enter an amount greater than 0") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                DropdownField(if (withdraw) "Put it into" else "Take it from", selected?.account?.name.orEmpty(),
                    summaries.map { it.account.name }, { n -> summaries.firstOrNull { it.account.name == n }?.let { accountId = it.account.id } })
                DateField("Date", date, { it?.let { d -> date = d } })
                Text(
                    if (withdraw) "Your account balance goes up. This does not count as income."
                    else "This leaves your account balance and counts as saved, not as spending.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (parsed != null) onSave(parsed, withdraw, selected?.account?.id ?: DEFAULT_ACCOUNT_ID, date)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

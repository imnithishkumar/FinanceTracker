// app/src/main/java/com/nerdants/financetracker/ui/planner/RecurringScreen.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import com.nerdants.financetracker.data.model.RecurringRule
import com.nerdants.financetracker.data.model.TxType
import com.nerdants.financetracker.domain.finance.Frequency
import com.nerdants.financetracker.domain.finance.Recurrence
import com.nerdants.financetracker.domain.finance.RecurringSpec
import com.nerdants.financetracker.ui.components.AddCategoryDialog
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.Validators
import com.nerdants.financetracker.util.toInputString
import com.nerdants.financetracker.work.toSpec
import java.time.LocalDate

@Composable
fun RecurringScreen(vm: MainViewModel, planner: PlannerViewModel) {
    val rules by planner.rules.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    var editor by remember { mutableStateOf<RecurringRule?>(null) }
    var creating by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf<RecurringRule?>(null) }
    val c = AppDesign.colors

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { AppButton(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("New recurring entry") } }
        item {
            Text(
                "Rent, salary, subscriptions, SIPs: set the rule once and the entries are added on their dates. " +
                    "If the app was closed, missed entries are added when it opens.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (rules.isEmpty()) item { EmptyState("No recurring entries", "Tap \"New recurring entry\" to add your first one.") }
        items(rules, key = { it.id }) { r ->
            val income = r.type == TxType.INCOME.name
            val next = r.toSpec()?.let { Recurrence.next(it) }
            AppCard(Modifier.fillMaxWidth(), tint = if (r.active) null else MaterialTheme.colorScheme.outline) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(r.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text((if (income) "+" else "−") + Money.format(r.amount), color = if (income) c.income else c.expense, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        listOf(Frequency.parse(r.frequency).label, r.category, accountNames[r.accountId.ifBlank { DEFAULT_ACCOUNT_ID }] ?: "Default account").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        when {
                            !r.active -> "Paused"
                            next == null -> "Finished"
                            else -> "Next: ${next.pretty()}"
                        }, fontWeight = FontWeight.SemiBold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(r.active, { planner.setRuleActive(r, it) }); Text("Active")
                        if (!income) { Spacer(Modifier.width(8.dp)); Switch(r.remind, { planner.setRuleRemind(r, it) }); Text("Remind me") }
                    }
                    Row { TextButton(onClick = { editor = r }) { Text("Edit") }; TextButton(onClick = { delete = r }) { Text("Delete") } }
                }
            }
        }
    }

    if (creating || editor != null) {
        RuleDialog(editor, vm, onDismiss = { creating = false; editor = null }) { args ->
            planner.saveRule(editor, args.title, args.amount, args.type, args.category, args.accountId, args.note, args.frequency, args.start, args.end, args.remind)
            creating = false; editor = null
        }
    }
    delete?.let { r ->
        AppAlertDialog(
            onDismissRequest = { delete = null },
            title = { Text("Delete rule?") },
            text = { Text("\"${r.title}\" will stop. Entries it already added stay in your history.") },
            confirmButton = { TextButton(onClick = { planner.deleteRule(r); delete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { delete = null }) { Text("Cancel") } }
        )
    }
}

private class RuleArgs(
    val title: String, val amount: Double, val type: TxType, val category: String, val accountId: String,
    val note: String, val frequency: Frequency, val start: LocalDate, val end: LocalDate?, val remind: Boolean
)

@Composable
private fun RuleDialog(existing: RecurringRule?, vm: MainViewModel, onDismiss: () -> Unit, onSave: (RuleArgs) -> Unit) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var amount by remember { mutableStateOf(existing?.amount?.toInputString().orEmpty()) }
    var income by remember { mutableStateOf(existing?.type == TxType.INCOME.name) }
    var category by remember { mutableStateOf(existing?.category.orEmpty()) }
    var accountId by remember { mutableStateOf(existing?.accountId?.ifBlank { DEFAULT_ACCOUNT_ID } ?: DEFAULT_ACCOUNT_ID) }
    var frequency by remember { mutableStateOf(existing?.let { Frequency.parse(it.frequency) } ?: Frequency.MONTHLY) }
    var start by remember { mutableStateOf(existing?.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()) }
    var end by remember { mutableStateOf(existing?.endDate?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }) }
    var remind by remember { mutableStateOf(existing?.remind ?: true) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var submitted by remember { mutableStateOf(false) }
    var showNewCat by remember { mutableStateOf(false) }

    val parsed = Validators.amountOrNull(amount)
    val selected = summaries.firstOrNull { it.account.id == accountId } ?: summaries.firstOrNull()
    val endBeforeStart = end != null && end!!.isBefore(start)
    val tooOld = start.isBefore(LocalDate.now().minusYears(10))
    // Tell the user up front how many past entries a back-dated start date will create.
    val pastCount = remember(start, frequency, end) { Recurrence.due(RecurringSpec(start, frequency, end, null), LocalDate.now()).size }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New recurring entry" else "Edit recurring entry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterChip(!income, { income = false }, { Text("Expense") })
                    AppFilterChip(income, { income = true }, { Text("Income") })
                }
                AppTextField(title, { title = it.take(40) }, singleLine = true, label = { Text("Name (e.g. Rent, Netflix, SIP)") },
                    isError = submitted && title.isBlank(), supportingText = { if (submitted && title.isBlank()) Text("Required") })
                AppTextField(amount, { v -> if (v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1) amount = v },
                    singleLine = true, label = { Text("Amount") }, isError = submitted && parsed == null,
                    supportingText = { if (submitted && parsed == null) Text("Enter an amount greater than 0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                DropdownField("Category", category, categories, { category = it }, isError = submitted && category.isBlank(), onAddNew = { showNewCat = true })
                DropdownField("Account / card", selected?.account?.name.orEmpty(), summaries.map { it.account.name },
                    { n -> summaries.firstOrNull { it.account.name == n }?.let { accountId = it.account.id } })
                DropdownField("Repeats", frequency.label, Frequency.entries.map { it.label }, { l -> frequency = Frequency.entries.first { it.label == l } })
                DateField("First date", start, { it?.let { d -> start = d } })
                if (frequency == Frequency.MONTHLY && start.dayOfMonth > 28)
                    Text("On months without a ${start.dayOfMonth}th the entry is added on the last day of the month.", style = MaterialTheme.typography.bodySmall)
                DateField("Ends on (optional)", end, { end = it }, allowClear = true, placeholder = "Never ends")
                if (endBeforeStart) Text("The end date can't be before the first date.", color = MaterialTheme.colorScheme.error)
                if (tooOld) Text("Choose a first date within the last 10 years.", color = MaterialTheme.colorScheme.error)
                if (existing == null && pastCount > 0 && !tooOld)
                    Text("$pastCount entr${if (pastCount == 1) "y" else "ies"} dated up to today will be added right away.", style = MaterialTheme.typography.bodySmall)
                if (existing != null)
                    Text("Entries already added are kept. If you change the first date or the repeat, the new schedule applies from today.", style = MaterialTheme.typography.bodySmall)
                if (!income) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(remind, { remind = it }); Text("Remind me before it's due")
                }
                AppTextField(note, { note = it.take(200) }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (title.isNotBlank() && parsed != null && category.isNotBlank() && !endBeforeStart && !tooOld) {
                    onSave(RuleArgs(title, parsed, if (income) TxType.INCOME else TxType.EXPENSE, category, selected?.account?.id ?: DEFAULT_ACCOUNT_ID, note, frequency, start, end, remind && !income))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
    if (showNewCat) AddCategoryDialog(categories, { showNewCat = false }, { name -> vm.addCategory(name); category = name; showNewCat = false })
}

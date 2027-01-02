// app/src/main/java/com/nerdants/financetracker/ui/planner/RecurringScreen.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import com.nerdants.financetracker.domain.finance.MarketCalendar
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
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
                        listOfNotNull(repeatLabel(r), if (r.marketDays) "market days" else null, r.category, accountNames[r.accountId.ifBlank { DEFAULT_ACCOUNT_ID }] ?: "Default account").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        when {
                            !r.active -> "Paused"
                            next == null -> "Finished"
                            else -> "Next: ${next.pretty()}"
                        }, fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Labelled("Active") { Switch(r.active, { planner.setRuleActive(r, it) }) }
                        if (!income) Labelled("Remind me") { Switch(r.remind, { planner.setRuleRemind(r, it) }) }
                    }
                    Row { TextButton(onClick = { editor = r }) { Text("Edit") }; TextButton(onClick = { delete = r }) { Text("Delete") } }
                }
            }
        }
    }

    if (creating || editor != null) {
        RuleDialog(editor, vm, onDismiss = { creating = false; editor = null }) { args ->
            planner.saveRule(editor, args.title, args.amount, args.type, args.category, args.accountId, args.note, args.spec, args.remind)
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

@Composable
private fun Labelled(text: String, control: @Composable () -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { control(); Text(text) }

private class RuleArgs(
    val title: String, val amount: Double, val type: TxType, val category: String, val accountId: String,
    val note: String, val spec: RecurringSpec, val remind: Boolean
)

private val DAY_NAMES = DayOfWeek.entries.map { it.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) }

private fun repeatLabel(r: RecurringRule): String {
    val f = Frequency.parse(r.frequency)
    return if (f == Frequency.CUSTOM_DAYS) DAY_NAMES.filterIndexed { i, _ -> (r.daysMask shr i) and 1 == 1 }.joinToString(", ") else f.label
}

/** Repeat, weekdays and market days: what makes a SIP land on the day the money really leaves. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RepeatPicker(spec: RecurringSpec, onChange: (RecurringSpec) -> Unit, showError: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DropdownField("Repeats", spec.frequency.label, Frequency.entries.map { it.label },
            { l -> onChange(spec.copy(frequency = Frequency.entries.first { it.label == l })) })
        if (spec.frequency == Frequency.CUSTOM_DAYS) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DAY_NAMES.forEachIndexed { i, name ->
                    val bit = 1 shl i
                    val on = spec.daysMask and bit != 0
                    FilterChip(selected = on, onClick = { onChange(spec.copy(daysMask = spec.daysMask xor bit)) }, label = { Text(name) },
                        leadingIcon = if (on) { { Icon(Icons.Default.Check, null, Modifier.size(FilterChipDefaults.IconSize)) } } else null)
                }
            }
            if (showError && spec.daysMask == 0) Text("Choose at least one day", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(spec.marketDays, { onChange(spec.copy(marketDays = it)) })
            Column {
                Text("Market working days only")
                Text(
                    if (spec.frequency.isDaily) "For mutual funds: skips Saturdays, Sundays and market holidays."
                    else "For SIPs: if the date is a weekend or market holiday, the entry is added on the next working day.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (spec.marketDays && !MarketCalendar.hasHolidayList(LocalDate.now().year))
                    Text("This year's market holidays are not in the app yet, so only weekends are skipped.",
                        style = MaterialTheme.typography.bodySmall, color = AppDesign.colors.warning)
            }
        }
    }
}

@Composable
private fun RuleDialog(existing: RecurringRule?, vm: MainViewModel, onDismiss: () -> Unit, onSave: (RuleArgs) -> Unit) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var amount by remember { mutableStateOf(existing?.amount?.toInputString().orEmpty()) }
    var income by remember { mutableStateOf(existing?.type == TxType.INCOME.name) }
    var category by remember { mutableStateOf(existing?.category.orEmpty()) }
    var accountId by remember { mutableStateOf(existing?.accountId?.ifBlank { DEFAULT_ACCOUNT_ID } ?: vm.startAccountId.value) }
    var spec by remember { mutableStateOf(existing?.toSpec() ?: RecurringSpec(LocalDate.now(), Frequency.MONTHLY)) }
    val frequency = spec.frequency; val start = spec.start; val end = spec.end
    val noDay = frequency == Frequency.CUSTOM_DAYS && spec.daysMask == 0
    var remind by remember { mutableStateOf(existing?.remind ?: true) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var submitted by remember { mutableStateOf(false) }
    var showNewCat by remember { mutableStateOf(false) }

    val parsed = Validators.amountOrNull(amount)
    val selected = summaries.firstOrNull { it.account.id == accountId } ?: summaries.firstOrNull()
    val endBeforeStart = end != null && end.isBefore(start)
    val tooOld = start.isBefore(LocalDate.now().minusYears(10))
    // Tell the user up front how many past entries a back-dated start date will create.
    val pastCount = remember(spec) { Recurrence.due(spec.copy(lastGenerated = null), LocalDate.now()).size }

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
                RepeatPicker(spec, { new ->
                    if (new.frequency.isDaily && !spec.frequency.isDaily) remind = false       // a reminder every day is noise
                    spec = new
                }, showError = submitted)
                DateField("First date", start, { it?.let { d -> spec = spec.copy(start = d) } })
                if (spec.marketDays && !noDay) Recurrence.next(spec.copy(lastGenerated = null))?.takeIf { it != start }?.let {
                    Text("The first entry will be on ${it.pretty()}.", style = MaterialTheme.typography.bodySmall)
                }
                if (frequency == Frequency.MONTHLY && start.dayOfMonth > 28)
                    Text("On months without a ${start.dayOfMonth}th the entry is added on the last day of the month.", style = MaterialTheme.typography.bodySmall)
                DateField("Ends on (optional)", end, { spec = spec.copy(end = it) }, allowClear = true, placeholder = "Never ends")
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
                if (title.isNotBlank() && parsed != null && category.isNotBlank() && !endBeforeStart && !tooOld && !noDay) {
                    onSave(RuleArgs(title, parsed, if (income) TxType.INCOME else TxType.EXPENSE, category, selected?.account?.id ?: DEFAULT_ACCOUNT_ID, note, spec, remind && !income))
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
    if (showNewCat) AddCategoryDialog(categories, { showNewCat = false }, { name -> vm.addCategory(name); category = name; showNewCat = false })
}

// app/src/main/java/com/nerdants/financetracker/ui/debts/DebtsScreen.kt   (REPLACE: your existing file plus contact linking)
package com.nerdants.financetracker.ui.debts

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.Timestamp
import com.nerdants.financetracker.data.model.*
import com.nerdants.financetracker.ui.components.ClickableField
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.components.LARGE_TEXT
import com.nerdants.financetracker.ui.contacts.ContactFormDialog
import com.nerdants.financetracker.ui.contacts.ContactsUiState
import com.nerdants.financetracker.ui.contacts.ContactsViewModel
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.Validators
import com.nerdants.financetracker.util.plural
import com.nerdants.financetracker.util.toInputString
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val DATE_FMT = DateTimeFormatter.ofPattern("d MMM yyyy")
private fun Timestamp.toLocalDate(): LocalDate = toCalendarDate()
private val NAME_REGEX = Regex("^[\\p{L}\\p{N} .,&'\\-]{1,40}$")

@Composable
fun DebtsScreen(
    vm: MainViewModel,
    contactsVm: ContactsViewModel,
    presetContactId: String? = null,
    onPresetConsumed: () -> Unit = {}
) {
    val items by vm.visibleDebts.collectAsStateWithLifecycle()
    val allItems by vm.debtItems.collectAsStateWithLifecycle()
    val summary by vm.debtSummary.collectAsStateWithLifecycle()
    val filter by vm.debtFilter.collectAsStateWithLifecycle()
    val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
    val accountNames = remember(summaries) { summaries.associate { it.account.id to it.account.name } }
    val c = AppDesign.colors

    var showNew by remember(presetContactId) { mutableStateOf(presetContactId != null) }
    var editTarget by remember { mutableStateOf<DebtUi?>(null) }
    var repayTarget by remember { mutableStateOf<DebtUi?>(null) }
    var historyId by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<DebtUi?>(null) }

    // status (overdue) depends on today's date; refresh after the app was in the background
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshToday() }

    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Debts", style = MaterialTheme.typography.titleLarge)
                AppButton(onClick = { showNew = true }) { Text("Add debt") }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val net = summary.net
                val tiles: @Composable (Modifier) -> Unit = { m ->
                    SummaryTile("I owe", summary.owed, c.expense, m)
                    SummaryTile("Owed to me", summary.receivable, c.income, m)
                    SummaryTile(
                        "Net position", abs(net), if (net >= 0) c.income else c.expense, m,
                        prefix = if (net > 0.005) "+" else if (net < -0.005) "−" else ""
                    )
                }
                if (LocalDensity.current.fontScale >= LARGE_TEXT) tiles(Modifier.fillMaxWidth())
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { tiles(Modifier.weight(1f)) }
                Text(
                    when {
                        summary.net > 0.005 -> "Overall, others owe you ${Money.format(summary.net)}."
                        summary.net < -0.005 -> "Overall, you owe ${Money.format(-summary.net)}."
                        else -> "You're all square."
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DebtFilter.entries.forEach { f ->
                    AppFilterChip(selected = filter == f, onClick = { vm.setDebtFilter(f) }, label = { Text(f.label) })
                }
            }
        }
        if (items.isEmpty()) {
            item {
                Text(
                    if (allItems.isEmpty()) "No debts yet. Tap “Add debt” to record money you borrowed or lent."
                    else "No debts match this filter."
                )
            }
        }
        items(items, key = { it.debt.id }) { d ->
            DebtCard(
                d = d,
                accountName = d.accountId?.let { accountNames[it] ?: "Default account" },
                onRepay = { repayTarget = d },
                onHistory = { historyId = d.debt.id },
                onEdit = { editTarget = d },
                onDelete = { deleteTarget = d }
            )
        }
    }

    if (showNew || editTarget != null) {
        val editing = editTarget
        DebtDialog(
            existing = editing, summaries = summaries, contactsVm = contactsVm,
            presetContactId = if (editing == null) presetContactId else null,
            onDismiss = { showNew = false; editTarget = null; onPresetConsumed() },
            onSave = { type, name, amount, date, due, note, accountId, contactId ->
                vm.saveDebt(editing?.debt?.id, type, name, amount, date, due, note, accountId, contactId)
                showNew = false; editTarget = null; onPresetConsumed()
            }
        )
    }

    repayTarget?.let { d ->
        RepaymentDialog(
            d = d, summaries = summaries,
            onDismiss = { repayTarget = null },
            onSave = { amount, date, note, accountId ->
                vm.addDebtPayment(d.debt.id, amount, date, note, accountId)
                repayTarget = null
            }
        )
    }

    allItems.firstOrNull { it.debt.id == historyId }?.let { d ->
        HistoryDialog(d, accountNames, onDismiss = { historyId = null }, onDeletePayment = { vm.deleteDebtPayment(it) })
    }

    deleteTarget?.let { d ->
        val linked = (if (d.accountId != null) 1 else 0) + d.paymentAccountIds.values.count { it != null }
        AppAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete debt with ${d.debt.counterparty}?") },
            text = {
                Text(
                    buildString {
                        append("This removes the debt")
                        if (d.payments.isNotEmpty()) append(" and its ${plural(d.payments.size, "repayment")}")
                        append(".")
                        if (linked > 0) append(" The $linked linked account entr${if (linked == 1) "y" else "ies"} will be deleted and the account balances restored.")
                    }
                )
            },
            confirmButton = { TextButton(onClick = { vm.deleteDebt(d.debt.id); deleteTarget = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SummaryTile(label: String, value: Double, valueColor: androidx.compose.ui.graphics.Color, modifier: Modifier, prefix: String = "") {
    AppCard(modifier, tint = valueColor) {
        Column(Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(prefix + Money.formatWhole(value), fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1, softWrap = false)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebtCard(
    d: DebtUi, accountName: String?,
    onRepay: () -> Unit, onHistory: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit
) {
    val c = AppDesign.colors
    val cs = MaterialTheme.colorScheme
    val borrowed = d.type == DebtType.BORROWED
    val overdue = d.status == DebtStatus.OVERDUE
    // Shown instead of "Pending" when there are 3 days or fewer left.
    val dueSoon = when {
        d.status == DebtStatus.SETTLED || d.daysToDue !in 0..3 -> null
        d.daysToDue == 0L -> "Due today"
        d.daysToDue == 1L -> "Due tomorrow"
        else -> "Due in ${d.daysToDue} days"
    }
    val statusColor = if (dueSoon != null) c.warning else when (d.status) {
        DebtStatus.OVERDUE -> c.expense
        DebtStatus.SETTLED -> c.accentText
        DebtStatus.PARTIALLY_PAID -> c.warning
        DebtStatus.PENDING -> cs.onSurfaceVariant
    }
    val due = d.debt.dueDate.toLocalDate().format(DATE_FMT)
    val dueText = when {
        d.status == DebtStatus.SETTLED -> "Due $due"
        d.daysToDue < 0 -> "Due $due · ${plural(-d.daysToDue, "day")} overdue"
        d.daysToDue == 0L -> "Due today"
        d.daysToDue == 1L -> "Due tomorrow"
        else -> "Due $due · in ${d.daysToDue} days"
    }

    AppCard(Modifier.fillMaxWidth(), tint = if (overdue) cs.error else null) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SideOrBelow(Modifier.fillMaxWidth(), side = { Text(dueSoon ?: d.status.label, color = statusColor, fontWeight = FontWeight.SemiBold) }) {
                Column {
                    Text(d.debt.counterparty, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (borrowed) "You borrowed" else "You lent",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                    )
                }
            }
            AmountRow(Modifier.fillMaxWidth()) {
                Stat("Total", d.debt.amount)
                Stat("Paid", d.paid)
                Stat(if (borrowed) "Left to pay" else "Left to receive", d.remaining)
            }
            LinearProgressIndicator(
                progress = { (d.paid / d.debt.amount).toFloat().coerceIn(0f, 1f) },
                color = cs.primary,
                trackColor = cs.onSurface.copy(alpha = 0.14f),
                drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "${if (borrowed) "Borrowed" else "Lent"} on ${d.debt.date.toLocalDate().format(DATE_FMT)} · $dueText",
                style = MaterialTheme.typography.bodySmall,
                color = if (overdue) c.expense else cs.onSurfaceVariant,
                fontWeight = if (overdue) FontWeight.SemiBold else FontWeight.Normal
            )
            Text(
                if (accountName != null) "Account: $accountName" else "Cash (no account affected)",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
            )
            if (d.debt.note.isNotBlank()) Text(d.debt.note, style = MaterialTheme.typography.bodySmall)

            if (d.status != DebtStatus.SETTLED) {
                AppOutlinedButton(onClick = onRepay) { Text(if (borrowed) "Record repayment" else "Record payment received") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (d.payments.isNotEmpty()) TextButton(onClick = onHistory) { Text("History (${d.payments.size})") }
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Double) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(Money.formatWhole(value), fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, epochDay: Long, onChange: (Long) -> Unit, error: String? = null) {
    var show by remember { mutableStateOf(false) }
    Column {
        ClickableField(label, LocalDate.ofEpochDay(epochDay).format(DATE_FMT), { show = true })
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
    if (show) {
        val st = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    st.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay())
                    }
                    show = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } }
        ) { DatePicker(state = st) }
    }
}

private fun amountField(v: String) = v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1

/** Cash / Bank-or-Card selector shared by the debt and repayment dialogs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourcePicker(
    useAccount: Boolean, onUseAccount: (Boolean) -> Unit,
    accountId: String, onAccount: (String) -> Unit,
    summaries: List<AccountSummary>,
    inflow: Boolean, amount: Double?, warnOverdraw: Boolean
) {
    val selected = summaries.firstOrNull { it.account.id == accountId } ?: summaries.firstOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Source of funds", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppFilterChip(selected = !useAccount, onClick = { onUseAccount(false) }, label = { Text("Cash") })
            AppFilterChip(selected = useAccount, onClick = { onUseAccount(true) }, label = { Text("Bank / Card") })
        }
        if (!useAccount) {
            Text(
                "Cash: only the debt is recorded. No account or card balance changes.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (selected != null) {
            DropdownField(
                label = "Account / card", value = selected.account.name,
                options = summaries.map { it.account.name },
                onSelect = { n -> summaries.firstOrNull { it.account.name == n }?.let { onAccount(it.account.id) } }
            )
            if (amount != null) {
                Text(
                    "${selected.account.name} balance will ${if (inflow) "increase" else "decrease"} by ${Money.format(amount)}.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val after = selected.balance + if (inflow) amount else -amount
                if (warnOverdraw && !inflow && after < 0 && !selected.account.accountType.isCredit) {
                    Text(
                        "This will overdraw ${selected.account.name} (balance after: ${Money.format(after)}).",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DebtDialog(
    existing: DebtUi?,
    summaries: List<AccountSummary>,
    contactsVm: ContactsViewModel,
    presetContactId: String?,
    onDismiss: () -> Unit,
    onSave: (DebtType, String, Double, LocalDate, LocalDate, String, String?, String) -> Unit
) {
    val today = LocalDate.now()
    val contactsState by contactsVm.uiState.collectAsStateWithLifecycle()
    val contacts = (contactsState as? ContactsUiState.Content)?.allContacts.orEmpty()

    var type by remember { mutableStateOf(existing?.type ?: DebtType.BORROWED) }
    var name by remember { mutableStateOf(existing?.debt?.counterparty.orEmpty()) }
    var contactId by remember { mutableStateOf(existing?.debt?.contactId ?: presetContactId.orEmpty()) }
    var showNewContact by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf(existing?.debt?.amount?.toInputString() ?: "") }
    var dateDay by remember { mutableLongStateOf((existing?.debt?.date?.toLocalDate() ?: today).toEpochDay()) }
    var dueDay by remember { mutableLongStateOf((existing?.debt?.dueDate?.toLocalDate() ?: today.plusDays(30)).toEpochDay()) }
    var note by remember { mutableStateOf(existing?.debt?.note.orEmpty()) }
    var useAccount by remember { mutableStateOf(existing?.accountId != null) }
    var accountId by remember { mutableStateOf(existing?.accountId ?: DEFAULT_ACCOUNT_ID) }
    var submitted by remember { mutableStateOf(false) }

    val linked = contacts.firstOrNull { it.id == contactId }
    // a contact id that is not in this device's local database (for example linked on another phone)
    val linkedElsewhere = contactId.isNotBlank() && linked == null && contactsState is ContactsUiState.Content
    val effectiveName = linked?.name ?: name

    val typeLocked = existing != null && existing.payments.isNotEmpty()
    val parsed = Validators.amountOrNull(amount)
    val nameErr = if (submitted && !NAME_REGEX.matches(effectiveName.trim())) "Enter a name (1-40 letters, numbers or . , & ' -)" else null
    val amountErr = when {
        !submitted -> null
        parsed == null -> "Enter an amount greater than 0"
        existing != null && parsed < existing.paid - 0.005 -> "Can't be less than the ${Money.format(existing.paid)} already repaid"
        else -> null
    }
    val dueErr = if (submitted && dueDay < dateDay) "Due date can't be before the date of the transaction" else null
    val inflow = type == DebtType.BORROWED       // borrowed: money comes in; lent: money goes out

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New debt" else "Edit debt") },
        fullHeight = true,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebtType.entries.forEach { t ->
                        AppFilterChip(
                            selected = type == t,
                            onClick = { if (!typeLocked) type = t },
                            label = { Text(if (t == DebtType.BORROWED) "Borrowed (I owe)" else "Lent (owed to me)") }
                        )
                    }
                }
                if (typeLocked) {
                    Text("The type is locked because repayments exist.", style = MaterialTheme.typography.bodySmall)
                }

                DropdownField(
                    label = "Person (optional)",
                    value = linked?.name ?: if (linkedElsewhere) "Linked on another device" else "Not linked",
                    options = listOf("Not linked") + contacts.map { it.name },
                    onSelect = { n -> contactId = contacts.firstOrNull { it.name == n }?.id.orEmpty() },
                    onAddNew = { showNewContact = true },
                    addNewLabel = "+ New person…"
                )
                AppTextField(
                    value = effectiveName, onValueChange = { if (it.length <= 40) name = it }, singleLine = true,
                    readOnly = linked != null,
                    label = { Text(if (type == DebtType.BORROWED) "Borrowed from" else "Lent to") },
                    isError = nameErr != null, supportingText = nameErr?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
                    value = amount, onValueChange = { if (amountField(it)) amount = it }, singleLine = true,
                    label = { Text("Amount") }, isError = amountErr != null,
                    supportingText = amountErr?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                DateField("Date of transaction", dateDay, { dateDay = it })
                DateField("Promised due date", dueDay, { dueDay = it }, error = dueErr)
                AppTextField(
                    value = note, onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("Notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth()
                )
                SourcePicker(
                    useAccount, { useAccount = it }, accountId, { accountId = it }, summaries,
                    inflow = inflow, amount = parsed, warnOverdraw = existing == null
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                val ok = NAME_REGEX.matches(effectiveName.trim()) && parsed != null && dueDay >= dateDay &&
                    (existing == null || parsed >= existing.paid - 0.005)
                if (ok) {
                    val acc = if (useAccount) (summaries.firstOrNull { it.account.id == accountId }?.account?.id ?: DEFAULT_ACCOUNT_ID) else null
                    onSave(
                        type, effectiveName.trim(), parsed!!, LocalDate.ofEpochDay(dateDay), LocalDate.ofEpochDay(dueDay),
                        note, acc, contactId
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showNewContact) {
        ContactFormDialog(
            vm = contactsVm, initial = null,
            onDismiss = { showNewContact = false },
            onSaved = { c -> contactId = c.id; showNewContact = false }
        )
    }
}

@Composable
private fun RepaymentDialog(
    d: DebtUi,
    summaries: List<AccountSummary>,
    onDismiss: () -> Unit,
    onSave: (Double, LocalDate, String, String?) -> Unit
) {
    val borrowed = d.type == DebtType.BORROWED
    var amount by remember { mutableStateOf(d.remaining.toInputString()) }
    var dateDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var note by remember { mutableStateOf("") }
    var useAccount by remember { mutableStateOf(d.accountId != null) }
    var accountId by remember { mutableStateOf(d.accountId ?: DEFAULT_ACCOUNT_ID) }
    var submitted by remember { mutableStateOf(false) }

    val parsed = Validators.amountOrNull(amount)
    val amountErr = when {
        !submitted -> null
        parsed == null -> "Enter an amount greater than 0"
        parsed > d.remaining + 0.005 -> "Can't exceed the remaining ${Money.format(d.remaining)}"
        else -> null
    }
    // repaying what I borrowed: money goes out; receiving payment on what I lent: money comes in
    val inflow = !borrowed

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (borrowed) "Repay ${d.debt.counterparty}" else "Payment from ${d.debt.counterparty}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Remaining: ${Money.format(d.remaining)}", fontWeight = FontWeight.Medium)
                AppTextField(
                    value = amount, onValueChange = { if (amountField(it)) amount = it }, singleLine = true,
                    label = { Text("Amount") }, isError = amountErr != null,
                    supportingText = amountErr?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { amount = d.remaining.toInputString() }) { Text("Settle in full") }
                DateField("Date", dateDay, { dateDay = it })
                AppTextField(
                    value = note, onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth()
                )
                SourcePicker(
                    useAccount, { useAccount = it }, accountId, { accountId = it }, summaries,
                    inflow = inflow, amount = parsed?.takeIf { it <= d.remaining + 0.005 }, warnOverdraw = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (parsed != null && parsed <= d.remaining + 0.005) {
                    val acc = if (useAccount) (summaries.firstOrNull { it.account.id == accountId }?.account?.id ?: DEFAULT_ACCOUNT_ID) else null
                    onSave(parsed, LocalDate.ofEpochDay(dateDay), note, acc)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun HistoryDialog(
    d: DebtUi,
    accountNames: Map<String, String>,
    onDismiss: () -> Unit,
    onDeletePayment: (String) -> Unit
) {
    var confirm by remember { mutableStateOf<DebtPayment?>(null) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Repayments") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(d.debt.counterparty, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Paid ${Money.format(d.paid)} of ${Money.format(d.debt.amount)} · left ${Money.format(d.remaining)}",
                    fontWeight = FontWeight.Medium
                )
                if (d.payments.isEmpty()) Text("No repayments yet.")
                d.payments.forEach { p ->
                    val acc = d.paymentAccountIds[p.id]
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${Money.format(p.amount)} · ${p.date.toLocalDate().format(DATE_FMT)}")
                            Text(
                                (if (acc != null) "Account: ${accountNames[acc] ?: "Default account"}" else "Cash") +
                                    if (p.note.isNotBlank()) " · ${p.note}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { confirm = p }) { Icon(Icons.Default.Delete, "Delete repayment") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
    confirm?.let { p ->
        AppAlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Remove this repayment?") },
            text = {
                Text(
                    "${Money.format(p.amount)} will be added back to what is still owed" +
                        if (d.paymentAccountIds[p.id] != null) ", and the account balance will be restored." else "."
                )
            },
            confirmButton = { TextButton(onClick = { onDeletePayment(p.id); confirm = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }
}

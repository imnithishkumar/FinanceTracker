// app/src/main/java/com/nerdants/financetracker/ui/accounts/AccountsScreen.kt   (NEW)
package com.nerdants.financetracker.ui.accounts

import com.nerdants.financetracker.ui.design.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.data.model.*
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money
import com.nerdants.financetracker.util.plural
import com.nerdants.financetracker.util.toInputString
import com.nerdants.financetracker.domain.finance.CreditCard
import com.nerdants.financetracker.util.Validators
import kotlin.math.abs

@Composable
fun AccountsScreen(vm: MainViewModel) {
    val summaries by vm.accountSummaries.collectAsStateWithLifecycle()
    var editTarget by remember { mutableStateOf<AccountSummary?>(null) }
    var payTarget by remember { mutableStateOf<AccountSummary?>(null) }
    val startAccountId by vm.startAccountId.collectAsStateWithLifecycle()
    var showNew by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<AccountSummary?>(null) }

    LazyColumn(
        contentPadding = screenPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Accounts & cards", style = MaterialTheme.typography.titleLarge)
                AppButton(onClick = { showNew = true }) { Text("Add") }
            }
        }
        if (summaries.any { it.account.accountType.isCredit }) item {
            Text("Credit cards are not part of your total balance. You owe ${Money.format(summaries.owedOnCards())} on cards.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(summaries, key = { it.account.id }) { s ->
            AccountCard(s, onEdit = { editTarget = s }, onDelete = { deleteTarget = s },
                onPay = { payTarget = s })
        }
    }

    if (showNew || editTarget != null) {
        val editing = editTarget
        AccountDialog(
            existing = editing,
            otherNames = summaries.map { it.account }.filter { it.id != editing?.account?.id }.map { it.name },
            onDismiss = { showNew = false; editTarget = null },
            onSave = { name, type, opening, limit ->
                vm.saveAccount(editing?.account?.id, name, type, opening, limit)
                showNew = false; editTarget = null
            }
        )
    }

    payTarget?.let { card ->
        PayCardDialog(card, summaries, startAccountId, existing = null, onDismiss = { payTarget = null }, onSave = { amount, fromId, date, note ->
            vm.saveCardPayment(null, card.account.id, fromId, amount, date, note); payTarget = null
        })
    }

    deleteTarget?.let { s ->
        DeleteAccountDialog(
            s = s,
            others = summaries.map { it.account }.filter { it.id != s.account.id },
            onDismiss = { deleteTarget = null },
            onConfirm = { moveTo -> vm.deleteAccount(s.account.id, moveTo); deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountCard(s: AccountSummary, onEdit: () -> Unit, onDelete: () -> Unit, onPay: () -> Unit = {}) {
    val type = s.account.accountType
    val negative = s.balance < 0
    val owed = type.isCredit && negative          // credit card: negative balance = amount owed

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SideOrBelow(Modifier.fillMaxWidth(), side = {
                Column {
                    Text(if (owed) "Owed" else "Balance", style = MaterialTheme.typography.labelSmall)
                    Text(
                        Money.format(if (owed) -s.balance else s.balance),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        color = if (negative && !owed) MaterialTheme.colorScheme.error else Color.Unspecified
                    )
                }
            }) {
                Column {
                    Text(s.account.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(type.label, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            s.available?.let { CardLimit(s, it) }
            if (s.needsLimit) {
                Text("Tap Edit and add the credit limit to see what you owe on this card.",
                    color = AppDesign.colors.warning, style = MaterialTheme.typography.bodySmall)
            }
            if (negative && !owed) {
                Text("Overdrawn", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
            }
            if (owed) AppOutlinedButton(onClick = onPay) { Text("Pay bill") }
            AmountRow(Modifier.fillMaxWidth()) {
                Stat("Total spent", s.spent)
                Stat("Spent this month", s.spentThisMonth)
                if (type.isCredit) Stat("Paid", s.paidOff + s.income) else Stat("Received", s.income)
                if (s.toGoals != 0.0) Stat("To goals", s.toGoals)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onEdit) { Text("Edit") }
                if (s.account.id != DEFAULT_ACCOUNT_ID) TextButton(onClick = onDelete) { Text("Delete") }
                Spacer(Modifier.weight(1f))
                Text(plural(s.txCount, "transaction"), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** How much of the limit is used, and what is left. */
@Composable
private fun CardLimit(s: AccountSummary, available: Double) {
    val limit = s.account.creditLimit ?: return
    val over = available < -0.005
    LinearProgressIndicator(
        progress = { (-s.balance / limit).toFloat().coerceIn(0f, 1f) },
        color = if (over) AppDesign.colors.warning else MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
        drawStopIndicator = {}, modifier = Modifier.fillMaxWidth()
    )
    if (over) Text("Over limit by ${Money.format(-available)} (limit ${Money.format(limit)})", style = MaterialTheme.typography.bodyMedium,
        color = AppDesign.colors.warning, fontWeight = FontWeight.SemiBold)
    else Text("${Money.format(available)} available of ${Money.format(limit)}", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Stat(label: String, value: Double) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(Money.formatWhole(value), fontWeight = FontWeight.SemiBold)
    }
}

private val NAME_REGEX = Regex("^[\\p{L}\\p{N} &'\\-]{1,30}$")

private fun accountNameError(name: String, others: List<String>): String? {
    val n = name.trim()
    return when {
        n.isEmpty() -> "Name is required"
        !NAME_REGEX.matches(n) -> "Use 1-30 letters, numbers, spaces, & ' or -"
        others.any { it.equals(n, ignoreCase = true) } -> "You already have an account with this name"
        else -> null
    }
}

private fun amountText(v: String) = v.length <= 14 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1

@Composable
private fun AmountField(label: String, value: String, onChange: (String) -> Unit, error: String?) = AppTextField(
    value = value, onValueChange = { if (amountText(it)) onChange(it) },
    label = { Text(label) }, singleLine = true, isError = error != null, supportingText = error?.let { { Text(it) } },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AccountDialog(
    existing: AccountSummary?,
    otherNames: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, AccountType, Double, Double?) -> Unit
) {
    val account = existing?.account
    val movement = existing?.movement ?: 0.0
    var name by remember { mutableStateOf(account?.name.orEmpty()) }
    var type by remember { mutableStateOf(account?.accountType ?: AccountType.BANK) }
    var submitted by remember { mutableStateOf(false) }

    // ---- cash, bank, wallet: the opening balance
    var opening by remember { mutableStateOf(account?.openingBalance?.let { abs(it).toInputString() } ?: "") }
    var overdrawn by remember { mutableStateOf((account?.openingBalance ?: 0.0) < 0) }
    val openingAbs = if (opening.isBlank()) 0.0 else opening.toDoubleOrNull()?.takeIf { it < 1e12 }

    // ---- credit card: what the bank shows TODAY. A card saved without a limit most likely holds the available amount.
    val balance = existing?.balance ?: 0.0
    var limitText by remember { mutableStateOf(account?.creditLimit?.toInputString().orEmpty()) }
    var knowsAvailable by remember { mutableStateOf(existing == null || account?.creditLimit != null || existing.needsLimit) }
    var availableText by remember { mutableStateOf((existing?.available ?: balance.takeIf { existing?.needsLimit == true })?.coerceAtLeast(0.0)?.toInputString().orEmpty()) }
    var owedText by remember { mutableStateOf(if (existing != null && balance < 0) (-balance).toInputString() else "") }
    val limit = Validators.amountOrNull(limitText)
    val available = availableText.toDoubleOrNull()
    val owedNow: Double? = if (knowsAvailable) { if (limit != null && available != null) CreditCard.owed(limit, available) else null }
        else if (owedText.isBlank()) 0.0 else owedText.toDoubleOrNull()?.takeIf { it < 1e12 }
    val card = type.isCredit
    val limitMissing = limit == null && (knowsAvailable || limitText.isNotBlank())

    val nameErr = if (submitted) accountNameError(name, otherNames) else null

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New account / card" else "Edit account / card") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text("Name (e.g. HDFC Credit Card)") }, isError = nameErr != null,
                    supportingText = nameErr?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth()
                )
                DropdownField(
                    label = "Type", value = type.label,
                    options = AccountType.entries.map { it.label },
                    onSelect = { l -> type = AccountType.entries.first { it.label == l } }
                )
                if (card) {
                    AmountField("Credit limit", limitText, { limitText = it }, if (submitted && limitMissing) "Enter the card's total limit" else null)
                    Text("What does your bank app show now?", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppFilterChip(selected = knowsAvailable, onClick = { knowsAvailable = true }, label = { Text("Available limit") })
                        AppFilterChip(selected = !knowsAvailable, onClick = { knowsAvailable = false }, label = { Text("Amount I owe") })
                    }
                    if (knowsAvailable) AmountField("Available limit now", availableText, { availableText = it },
                        if (submitted && available == null) "Enter what is left of the limit" else null)
                    else AmountField("Amount I owe now", owedText, { owedText = it }, if (submitted && owedNow == null) "Enter a valid amount" else null)
                    owedNow?.let {
                        Text(
                            when {
                                it > 0.005 -> "You owe ${Money.format(it)} on this card."
                                it < -0.005 -> "You paid ${Money.format(-it)} too much, so the card owes you."
                                else -> "You owe nothing on this card."
                            }, fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    AmountField("Opening balance", opening, { opening = it }, if (submitted && openingAbs == null) "Enter a valid amount" else null)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = overdrawn, onCheckedChange = { overdrawn = it })
                        Text("This account was overdrawn (below zero)")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                val nameOk = accountNameError(name, otherNames) == null
                if (card) {
                    if (nameOk && owedNow != null && !limitMissing) onSave(name.trim(), type, CreditCard.openingBalance(owedNow, movement), limit)
                } else if (nameOk && openingAbs != null) {
                    onSave(name.trim(), type, if (overdrawn) -openingAbs else openingAbs, null)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DeleteAccountDialog(
    s: AccountSummary,
    others: List<Account>,                       // never empty: the default account is always present
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var moveTo by remember { mutableStateOf(others.firstOrNull { it.id == DEFAULT_ACCOUNT_ID }?.id ?: others.first().id) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete ${s.account.name}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.txCount == 0) {
                    Text("This account has no transactions.")
                } else {
                    Text("It has ${plural(s.txCount, "transaction")}. Moving them keeps your income and spending history intact.")
                    DropdownField(
                        label = "Move transactions to",
                        value = others.first { it.id == moveTo }.name,
                        options = others.map { it.name },
                        onSelect = { n -> moveTo = others.first { it.name == n }.id }
                    )
                }
                if (s.account.openingBalance != 0.0 && !s.account.accountType.isCredit) {
                    Text(
                        "Its opening balance (${Money.format(s.account.openingBalance)}) will no longer count towards your total balance.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(moveTo) }) { Text(if (s.txCount == 0) "Delete" else "Move & delete") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
